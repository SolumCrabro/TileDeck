package com.solumcrabro.tiledeck.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.tileDeckDataStore: DataStore<Preferences> by preferencesDataStore(name = "tile_deck_prefs")

class TileDeckRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private val stateKey = stringPreferencesKey("tile_deck_state_json")

    @Volatile
    private var hasLocalMutation = false

    private val _state = MutableStateFlow(DefaultDeckFactory.create())
    val state: StateFlow<TileDeckState> = _state.asStateFlow()

    init {
        scope.launch {
            saveMutex.withLock {
                if (hasLocalMutation) return@withLock
                val prefs = context.tileDeckDataStore.data.first()
                val saved = prefs[stateKey]
                if (!saved.isNullOrBlank()) {
                    runCatching { TileDeckJsonCodec.decode(saved) }
                        .onSuccess { decoded ->
                            if (!hasLocalMutation) {
                                _state.value = decoded
                            }
                        }
                }
            }
        }
    }

    fun updateState(transform: (TileDeckState) -> TileDeckState) {
        hasLocalMutation = true
        val next = transform(_state.value)
        _state.value = next
        scope.launch {
            saveMutex.withLock {
                val encoded = TileDeckJsonCodec.encode(_state.value)
                context.tileDeckDataStore.edit { prefs ->
                    prefs[stateKey] = encoded
                }
            }
        }
    }

    fun exportBackupJson(): String = TileDeckJsonCodec.encode(_state.value)

    fun importBackupJson(json: String): Result<Unit> = runCatching {
        val decoded = TileDeckJsonCodec.decode(json, strict = true)
        updateState { decoded }
    }

    fun moveActiveTile(profile: ScreenProfile, fromIndex: Int, toIndex: Int) {
        updateState { current ->
            val cfg = current.configFor(profile)
            if (fromIndex !in cfg.activeTileIds.indices || toIndex !in cfg.activeTileIds.indices) {
                return@updateState current
            }
            val list = cfg.activeTileIds.toMutableList()
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            replaceLayout(current, profile, cfg.copy(activeTileIds = list))
        }
    }

    fun hideTile(profile: ScreenProfile, tileId: String) {
        updateState { current ->
            val cfg = current.configFor(profile)
            if (tileId !in cfg.activeTileIds) return@updateState current
            val nextActive = cfg.activeTileIds.filterNot { it == tileId }
            val nextHidden = (listOf(tileId) + cfg.hiddenTileIds.filterNot { it == tileId })
            replaceLayout(current, profile, cfg.copy(activeTileIds = nextActive, hiddenTileIds = nextHidden))
        }
    }

    fun showTile(profile: ScreenProfile, tileId: String) {
        updateState { current ->
            val cfg = current.configFor(profile)
            if (tileId in cfg.activeTileIds) return@updateState current
            val nextActive = cfg.activeTileIds + tileId
            val nextHidden = cfg.hiddenTileIds.filterNot { it == tileId }
            replaceLayout(current, profile, cfg.copy(activeTileIds = nextActive, hiddenTileIds = nextHidden))
        }
    }

    fun addOrActivateAppTile(
        profile: ScreenProfile,
        packageName: String,
        appName: String
    ): TileItem {
        val existing = _state.value.tiles.firstOrNull {
            it.actionType == TileActionType.APP_LAUNCH && it.packageName == packageName
        }
        if (existing != null) {
            showTile(profile, existing.id)
            return existing
        }

        val usedSlots = _state.value.tiles.mapNotNull { it.appSlotIndex }.toSet()
        val freeSlot = (1..6).firstOrNull { it !in usedSlots }
        val newTile = TileItem(
            id = "tile_app_${packageName.replace('.', '_')}",
            title = appName,
            subtitle = "Запуск приложения",
            actionType = TileActionType.APP_LAUNCH,
            packageName = packageName,
            categoryId = "cat_apps",
            appSlotIndex = freeSlot
        )

        updateState { current ->
            val hasAppsCategory = current.categories.any { it.id == "cat_apps" }
            val nextCategories = if (hasAppsCategory) {
                current.categories.map { cat ->
                    if (cat.id == "cat_apps") cat.copy(tileIds = cat.tileIds + newTile.id) else cat
                }
            } else {
                current.categories + TileCategory(
                    id = "cat_apps",
                    name = "Приложения",
                    tileIds = listOf(newTile.id)
                )
            }
            val cfg = current.configFor(profile)
            val updatedLayout = cfg.copy(
                activeTileIds = cfg.activeTileIds + newTile.id,
                hiddenTileIds = cfg.hiddenTileIds.filterNot { it == newTile.id }
            )
            val otherProfile = if (profile == ScreenProfile.INNER) ScreenProfile.COVER else ScreenProfile.INNER
            val otherCfg = current.configFor(otherProfile)
            val updatedOtherLayout = otherCfg.copy(
                hiddenTileIds = otherCfg.hiddenTileIds + newTile.id
            )
            val withPrimary = replaceLayout(
                current.copy(tiles = current.tiles + newTile, categories = nextCategories),
                profile,
                updatedLayout
            )
            replaceLayout(withPrimary, otherProfile, updatedOtherLayout)
        }
        return newTile
    }

    fun addCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val id = "cat_${System.currentTimeMillis()}"
        updateState { current ->
            current.copy(categories = current.categories + TileCategory(id = id, name = trimmed))
        }
    }

    fun deleteCategory(categoryId: String) {
        updateState { current ->
            if (current.categories.size <= 1) return@updateState current
            val fallbackId = current.categories.first { it.id != categoryId }.id
            val removed = current.categories.firstOrNull { it.id == categoryId } ?: return@updateState current
            val nextCategories = current.categories
                .filterNot { it.id == categoryId }
                .map { cat ->
                    if (cat.id == fallbackId) {
                        cat.copy(tileIds = (cat.tileIds + removed.tileIds).distinct())
                    } else {
                        cat
                    }
                }
            val nextTiles = current.tiles.map { tile ->
                if (tile.categoryId == categoryId) tile.copy(categoryId = fallbackId) else tile
            }
            current.copy(categories = nextCategories, tiles = nextTiles)
        }
    }

    fun moveCategory(fromIndex: Int, toIndex: Int) {
        updateState { current ->
            if (fromIndex !in current.categories.indices || toIndex !in current.categories.indices) {
                return@updateState current
            }
            val list = current.categories.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            current.copy(categories = list)
        }
    }

    fun assignTileToCategory(tileId: String, targetCategoryId: String) {
        updateState { current ->
            val nextCategories = current.categories.map { cat ->
                val cleaned = cat.tileIds.filterNot { it == tileId }
                if (cat.id == targetCategoryId) cat.copy(tileIds = cleaned + tileId)
                else cat.copy(tileIds = cleaned)
            }
            val nextTiles = current.tiles.map { tile ->
                if (tile.id == tileId) tile.copy(categoryId = targetCategoryId) else tile
            }
            current.copy(categories = nextCategories, tiles = nextTiles)
        }
    }

    fun updateLayout(profile: ScreenProfile, transform: (ScreenLayoutConfig) -> ScreenLayoutConfig) {
        updateState { current ->
            replaceLayout(current, profile, transform(current.configFor(profile)))
        }
    }

    fun setNativeTileEnabled(nativeId: String, enabled: Boolean) {
        updateState { current ->
            val next = if (enabled) current.enabledNativeTileIds + nativeId
            else current.enabledNativeTileIds - nativeId
            current.copy(enabledNativeTileIds = next)
        }
    }

    fun addDnsHost(hostname: String) {
        val clean = hostname.trim().lowercase()
        if (clean.isEmpty()) return
        updateState { current ->
            val hosts = (current.dnsConfig.hostnames + clean).distinct()
            current.copy(
                dnsConfig = current.dnsConfig.copy(
                    hostnames = hosts,
                    selectedHostIndex = hosts.indexOf(clean).coerceAtLeast(0)
                )
            )
        }
    }

    fun selectDnsHost(index: Int) {
        updateState { current ->
            if (index !in current.dnsConfig.hostnames.indices) return@updateState current
            current.copy(dnsConfig = current.dnsConfig.copy(selectedHostIndex = index))
        }
    }

    fun removeDnsHost(hostname: String) {
        updateState { current ->
            if (current.dnsConfig.hostnames.size <= 1) return@updateState current
            val hosts = current.dnsConfig.hostnames.filterNot { it == hostname }
            val nextIndex = current.dnsConfig.selectedHostIndex.coerceIn(0, hosts.lastIndex)
            current.copy(dnsConfig = current.dnsConfig.copy(hostnames = hosts, selectedHostIndex = nextIndex))
        }
    }

    fun addAutomationRule(rule: AutomationRule) {
        updateState { current ->
            current.copy(automationRules = current.automationRules + rule)
        }
    }

    fun setAutomationRuleEnabled(ruleId: String, enabled: Boolean) {
        updateState { current ->
            current.copy(
                automationRules = current.automationRules.map {
                    if (it.id == ruleId) it.copy(enabled = enabled) else it
                }
            )
        }
    }

    fun deleteAutomationRule(ruleId: String) {
        updateState { current ->
            current.copy(automationRules = current.automationRules.filterNot { it.id == ruleId })
        }
    }

    private fun replaceLayout(
        state: TileDeckState,
        profile: ScreenProfile,
        layout: ScreenLayoutConfig
    ): TileDeckState = if (profile == ScreenProfile.INNER) {
        state.copy(innerConfig = layout)
    } else {
        state.copy(coverConfig = layout)
    }
}
