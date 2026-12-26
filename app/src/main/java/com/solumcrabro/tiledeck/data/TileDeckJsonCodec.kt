package com.solumcrabro.tiledeck.data

import org.json.JSONArray
import org.json.JSONObject

object TileDeckJsonCodec {

    private const val SCHEMA_VERSION = 1

    fun encode(state: TileDeckState): String {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)

        val tilesArr = JSONArray()
        state.tiles.forEach { t ->
            tilesArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("subtitle", t.subtitle)
                    put("actionType", t.actionType.name)
                    if (t.packageName != null) put("packageName", t.packageName)
                    put("categoryId", t.categoryId)
                    if (t.appSlotIndex != null) put("appSlotIndex", t.appSlotIndex)
                    put("isLarge", t.isLarge)
                }
            )
        }
        root.put("tiles", tilesArr)

        val catsArr = JSONArray()
        state.categories.forEach { c ->
            catsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("tileIds", JSONArray(c.tileIds))
                }
            )
        }
        root.put("categories", catsArr)

        root.put("innerConfig", encodeLayout(state.innerConfig))
        root.put("coverConfig", encodeLayout(state.coverConfig))

        root.put(
            "appearance",
            JSONObject().apply {
                put("tileShape", state.appearance.tileShape.name)
                put("glassOpacity", state.appearance.glassOpacity.toDouble())
                put("accentPalette", state.appearance.accentPalette.name)
                put("darkTheme", state.appearance.darkTheme)
                put("enableAnimations", state.appearance.enableAnimations)
            }
        )

        root.put(
            "coverSettings",
            JSONObject().apply {
                put("enabled", state.coverSettings.enabled)
                put("triggerMode", state.coverSettings.triggerMode.name)
                put("quickNotifications", state.coverSettings.quickNotifications)
                put("longPressOpensSettings", state.coverSettings.longPressOpensSettings)
                put("avoidCameraCutout", state.coverSettings.avoidCameraCutout)
            }
        )

        root.put(
            "dnsConfig",
            JSONObject().apply {
                put("hostnames", JSONArray(state.dnsConfig.hostnames))
                put("selectedHostIndex", state.dnsConfig.selectedHostIndex)
            }
        )

        root.put("enabledNativeTileIds", JSONArray(state.enabledNativeTileIds.toList()))
        val rulesArr = JSONArray()
        state.automationRules.forEach { rule ->
            rulesArr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("appPackage", rule.appPackage)
                    put("appLabel", rule.appLabel)
                    put("actionType", rule.actionType.name)
                    put("targetValue", rule.targetValue)
                    put("restoreOnExit", rule.restoreOnExit)
                    put("revertDelaySeconds", rule.revertDelaySeconds)
                    put("enabled", rule.enabled)
                }
            )
        }
        root.put("automationRules", rulesArr)
        return root.toString(2)
    }

    fun decode(json: String, strict: Boolean = false): TileDeckState {
        val fallback = DefaultDeckFactory.create()
        val root = JSONObject(json)

        if (strict) {
            require(root.has("version") && root.has("tiles") && root.has("innerConfig")) {
                "Файл не является резервной копией TileDeck"
            }
        }

        val tiles = mutableListOf<TileItem>()
        val tilesArr = root.optJSONArray("tiles")
        if (tilesArr != null) {
            for (i in 0 until tilesArr.length()) {
                val o = tilesArr.optJSONObject(i) ?: continue
                val action = runCatching {
                    TileActionType.valueOf(o.getString("actionType"))
                }.getOrNull() ?: continue
                tiles.add(
                    TileItem(
                        id = o.getString("id"),
                        title = o.optString("title", action.name),
                        subtitle = o.optString("subtitle", ""),
                        actionType = action,
                        packageName = o.optString("packageName").takeIf { it.isNotBlank() },
                        categoryId = o.optString("categoryId", "cat_connectivity"),
                        appSlotIndex = if (o.has("appSlotIndex") && !o.isNull("appSlotIndex")) {
                            o.optInt("appSlotIndex")
                        } else {
                            null
                        },
                        isLarge = o.optBoolean("isLarge", false)
                    )
                )
            }
        }
        if (strict) {
            require(tiles.isNotEmpty()) { "В резервной копии отсутствуют плитки TileDeck" }
        }
        val finalTiles = tiles.ifEmpty { fallback.tiles }

        val categories = mutableListOf<TileCategory>()
        val catsArr = root.optJSONArray("categories")
        if (catsArr != null) {
            for (i in 0 until catsArr.length()) {
                val o = catsArr.optJSONObject(i) ?: continue
                categories.add(
                    TileCategory(
                        id = o.getString("id"),
                        name = o.optString("name", "Категория"),
                        tileIds = decodeStringList(o.optJSONArray("tileIds"))
                    )
                )
            }
        }
        val finalCategories = categories.ifEmpty { fallback.categories }

        val innerConfig = root.optJSONObject("innerConfig")?.let(::decodeLayout) ?: fallback.innerConfig
        val coverConfig = root.optJSONObject("coverConfig")?.let(::decodeLayout) ?: fallback.coverConfig

        val appearance = root.optJSONObject("appearance")?.let { o ->
            AppearanceSettings(
                tileShape = runCatching {
                    TileShape.valueOf(o.optString("tileShape", TileShape.ROUNDED.name))
                }.getOrDefault(TileShape.ROUNDED),
                glassOpacity = o.optDouble("glassOpacity", 0.90).toFloat().coerceIn(0.4f, 1f),
                accentPalette = runCatching {
                    AccentPalette.valueOf(o.optString("accentPalette", AccentPalette.HYPER_BLUE.name))
                }.getOrDefault(AccentPalette.HYPER_BLUE),
                darkTheme = o.optBoolean("darkTheme", true),
                enableAnimations = o.optBoolean("enableAnimations", true)
            )
        } ?: fallback.appearance

        val coverSettings = root.optJSONObject("coverSettings")?.let { o ->
            CoverScreenSettings(
                enabled = o.optBoolean("enabled", true),
                triggerMode = runCatching {
                    CoverTriggerMode.valueOf(o.optString("triggerMode", CoverTriggerMode.BOTH.name))
                }.getOrDefault(CoverTriggerMode.BOTH),
                quickNotifications = o.optBoolean("quickNotifications", true),
                longPressOpensSettings = o.optBoolean("longPressOpensSettings", true),
                avoidCameraCutout = o.optBoolean("avoidCameraCutout", true)
            )
        } ?: fallback.coverSettings

        val dnsConfig = root.optJSONObject("dnsConfig")?.let { o ->
            val hosts = decodeStringList(o.optJSONArray("hostnames"))
                .ifEmpty { fallback.dnsConfig.hostnames }
            val idx = o.optInt("selectedHostIndex", 0).coerceIn(0, hosts.lastIndex)
            DnsConfig(hostnames = hosts, selectedHostIndex = idx)
        } ?: fallback.dnsConfig

        val enabledNative = root.optJSONArray("enabledNativeTileIds")
            ?.let { decodeStringList(it).toSet() }
            ?: fallback.enabledNativeTileIds

        val automationRules = mutableListOf<AutomationRule>()
        val rulesArr = root.optJSONArray("automationRules")
        if (rulesArr != null) {
            for (i in 0 until rulesArr.length()) {
                val o = rulesArr.optJSONObject(i) ?: continue
                val action = runCatching {
                    AutomationActionType.valueOf(o.getString("actionType"))
                }.getOrNull() ?: continue
                val pkg = o.optString("appPackage").trim()
                if (pkg.isEmpty()) continue
                automationRules.add(
                    AutomationRule(
                        id = o.optString("id", "rule_$i"),
                        appPackage = pkg,
                        appLabel = o.optString("appLabel", pkg),
                        actionType = action,
                        targetValue = o.optString("targetValue", ""),
                        restoreOnExit = o.optBoolean("restoreOnExit", true),
                        revertDelaySeconds = o.optInt("revertDelaySeconds", 30).coerceIn(0, 600),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        }

        return TileDeckState(
            tiles = finalTiles,
            categories = finalCategories,
            innerConfig = innerConfig,
            coverConfig = coverConfig,
            appearance = appearance,
            coverSettings = coverSettings,
            dnsConfig = dnsConfig,
            enabledNativeTileIds = enabledNative,
            automationRules = automationRules
        )
    }

    private fun encodeLayout(layout: ScreenLayoutConfig): JSONObject = JSONObject().apply {
        put("activeTileIds", JSONArray(layout.activeTileIds))
        put("hiddenTileIds", JSONArray(layout.hiddenTileIds))
        put("showSliders", layout.showSliders)
        put("compactMode", layout.compactMode)
        put("gridColumns", layout.gridColumns)
        put("showSmartHub", layout.showSmartHub)
    }

    private fun decodeLayout(o: JSONObject): ScreenLayoutConfig = ScreenLayoutConfig(
        activeTileIds = decodeStringList(o.optJSONArray("activeTileIds")),
        hiddenTileIds = decodeStringList(o.optJSONArray("hiddenTileIds")),
        showSliders = o.optBoolean("showSliders", true),
        compactMode = o.optBoolean("compactMode", false),
        gridColumns = o.optInt("gridColumns", 4).coerceIn(3, 5),
        showSmartHub = o.optBoolean("showSmartHub", false)
    )

    private fun decodeStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i)
                if (value.isNotBlank()) add(value)
            }
        }
    }
}
