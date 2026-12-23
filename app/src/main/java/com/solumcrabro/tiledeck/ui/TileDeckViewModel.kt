package com.solumcrabro.tiledeck.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.AccentPalette
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.data.ScreenProfile
import com.solumcrabro.tiledeck.data.TileDeckState
import com.solumcrabro.tiledeck.data.TileShape
import com.solumcrabro.tiledeck.overlay.TileDeckAccessibilityService
import com.solumcrabro.tiledeck.system.InstalledAppInfo
import com.solumcrabro.tiledeck.system.InstalledAppsProvider
import com.solumcrabro.tiledeck.system.LiveSystemStates
import com.solumcrabro.tiledeck.system.PermissionSnapshot
import com.solumcrabro.tiledeck.system.PermissionStatusChecker
import com.solumcrabro.tiledeck.system.PrivateDnsController
import com.solumcrabro.tiledeck.system.ShizukuHelper
import com.solumcrabro.tiledeck.system.SystemActionExecutor
import com.solumcrabro.tiledeck.tiles.NativeTileRegistry
import com.solumcrabro.tiledeck.tiles.NativeTileSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TileDeckViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = TileDeckApp.instance.repository
    val state: StateFlow<TileDeckState> = repo.state

    private val _selectedProfile = MutableStateFlow(ScreenProfile.INNER)
    val selectedProfile: StateFlow<ScreenProfile> = _selectedProfile.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionStatusChecker.check(application))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _liveStates = MutableStateFlow(SystemActionExecutor.readLiveStates(application))
    val liveStates: StateFlow<LiveSystemStates> = _liveStates.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    init {
        loadInstalledApps()
    }

    fun selectProfile(profile: ScreenProfile) {
        _selectedProfile.value = profile
    }

    fun refreshSystemStatus() {
        val ctx = getApplication<Application>()
        _permissions.value = PermissionStatusChecker.check(ctx)
        _liveStates.value = SystemActionExecutor.readLiveStates(ctx)
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = InstalledAppsProvider.loadLaunchableApps(getApplication())
        }
    }

    fun moveTile(profile: ScreenProfile, fromIndex: Int, toIndex: Int) =
        repo.moveActiveTile(profile, fromIndex, toIndex)

    fun hideTile(profile: ScreenProfile, tileId: String) =
        repo.hideTile(profile, tileId)

    fun showTile(profile: ScreenProfile, tileId: String) =
        repo.showTile(profile, tileId)

    fun addAppTile(profile: ScreenProfile, app: InstalledAppInfo) {
        val tile = repo.addOrActivateAppTile(profile, app.packageName, app.label)
        val slot = tile.appSlotIndex
        if (slot != null) {
            NativeTileRegistry.specForAppSlot(slot)?.let { spec ->
                NativeTileRegistry.setTileEnabled(getApplication(), spec, true)
                repo.setNativeTileEnabled(spec.id, true)
            }
        }
    }

    fun setShowSliders(profile: ScreenProfile, show: Boolean) =
        repo.updateLayout(profile) { it.copy(showSliders = show) }

    fun setCompactMode(profile: ScreenProfile, compact: Boolean) =
        repo.updateLayout(profile) { it.copy(compactMode = compact) }

    fun setSmartHub(profile: ScreenProfile, enabled: Boolean) =
        repo.updateLayout(profile) { it.copy(showSmartHub = enabled) }

    fun setGridColumns(profile: ScreenProfile, columns: Int) =
        repo.updateLayout(profile) { it.copy(gridColumns = columns.coerceIn(3, 5)) }

    fun addCategory(name: String) = repo.addCategory(name)

    fun deleteCategory(categoryId: String) = repo.deleteCategory(categoryId)

    fun moveCategory(from: Int, to: Int) = repo.moveCategory(from, to)

    fun assignTileToCategory(tileId: String, categoryId: String) =
        repo.assignTileToCategory(tileId, categoryId)

    fun setTileShape(shape: TileShape) =
        repo.updateState { it.copy(appearance = it.appearance.copy(tileShape = shape)) }

    fun setGlassOpacity(opacity: Float) =
        repo.updateState { it.copy(appearance = it.appearance.copy(glassOpacity = opacity)) }

    fun setAccentPalette(palette: AccentPalette) =
        repo.updateState { it.copy(appearance = it.appearance.copy(accentPalette = palette)) }

    fun setDarkTheme(dark: Boolean) =
        repo.updateState { it.copy(appearance = it.appearance.copy(darkTheme = dark)) }

    fun setCoverEnabled(enabled: Boolean) {
        repo.updateState { it.copy(coverSettings = it.coverSettings.copy(enabled = enabled)) }
        TileDeckAccessibilityService.instance?.refreshTriggers()
    }

    fun setCoverTriggerMode(mode: CoverTriggerMode) {
        repo.updateState { it.copy(coverSettings = it.coverSettings.copy(triggerMode = mode)) }
        TileDeckAccessibilityService.instance?.refreshTriggers()
    }

    fun setLongPressOpensSettings(enabled: Boolean) =
        repo.updateState { it.copy(coverSettings = it.coverSettings.copy(longPressOpensSettings = enabled)) }

    fun setAvoidCameraCutout(enabled: Boolean) =
        repo.updateState { it.copy(coverSettings = it.coverSettings.copy(avoidCameraCutout = enabled)) }

    fun toggleNativeTile(spec: NativeTileSpec, enabled: Boolean) {
        NativeTileRegistry.setTileEnabled(getApplication(), spec, enabled)
        repo.setNativeTileEnabled(spec.id, enabled)
    }

    fun requestAddNativeTile(spec: NativeTileSpec) {
        val label = spec.appSlot?.let { slot -> state.value.appTileForSlot(slot)?.title } ?: spec.title
        NativeTileRegistry.requestAddToSystemShade(getApplication(), spec, label)
        repo.setNativeTileEnabled(spec.id, true)
    }

    fun addDnsHost(host: String) = repo.addDnsHost(host)

    fun selectDnsHost(index: Int) = repo.selectDnsHost(index)

    fun removeDnsHost(host: String) = repo.removeDnsHost(host)

    fun cycleDnsNow() {
        val ctx = getApplication<Application>()
        val res = PrivateDnsController.cycleDns(ctx, state.value.dnsConfig.activeHostname)
        val msg = res.error ?: "Private DNS: ${res.mode.label}"
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        refreshSystemStatus()
    }

    fun grantSecureSettingsViaShizuku() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val res = ShizukuHelper.grantWriteSecureSettings(ctx)
            launch(Dispatchers.Main) {
                val msg = if (res.success) {
                    "WRITE_SECURE_SETTINGS успешно выдано!"
                } else {
                    res.error.ifBlank { "Не удалось выдать права через Shizuku" }
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                refreshSystemStatus()
            }
        }
    }

    fun previewLiveOverlay(profile: ScreenProfile) {
        val ctx = getApplication<Application>()
        val service = TileDeckAccessibilityService.instance
        if (service != null) {
            service.showDeckOverlay(isCover = profile == ScreenProfile.COVER)
        } else {
            Toast.makeText(
                ctx,
                "Включите Спец. возможности для TileDeck в Настройках",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun addAutomationRule(
        appPackage: String,
        appLabel: String,
        actionType: com.solumcrabro.tiledeck.data.AutomationActionType,
        targetValue: String,
        restoreOnExit: Boolean,
        revertDelaySeconds: Int
    ) {
        val id = "rule_${System.currentTimeMillis()}"
        repo.addAutomationRule(
            com.solumcrabro.tiledeck.data.AutomationRule(
                id = id,
                appPackage = appPackage,
                appLabel = appLabel,
                actionType = actionType,
                targetValue = targetValue,
                restoreOnExit = restoreOnExit,
                revertDelaySeconds = revertDelaySeconds.coerceIn(0, 600),
                enabled = true
            )
        )
    }

    fun setAutomationRuleEnabled(ruleId: String, enabled: Boolean) =
        repo.setAutomationRuleEnabled(ruleId, enabled)

    fun deleteAutomationRule(ruleId: String) = repo.deleteAutomationRule(ruleId)

    fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(json: String): Boolean {
        val ok = repo.importBackupJson(json).isSuccess
        val ctx = getApplication<Application>()
        if (ok) {
            NativeTileRegistry.syncEnabledTiles(ctx, repo.state.value.enabledNativeTileIds)
        }
        Toast.makeText(
            ctx,
            if (ok) "Настройки TileDeck восстановлены" else "Неверный формат файла резервной копии",
            Toast.LENGTH_SHORT
        ).show()
        return ok
    }
}
