package com.solumcrabro.tiledeck.data

enum class ScreenProfile {
    INNER,
    COVER
}

enum class TileActionType {
    WIFI,
    MOBILE_DATA,
    BLUETOOTH,
    HOTSPOT,
    PRIVATE_DNS,
    WIFI_DIRECT,
    FLASHLIGHT,
    AIRPLANE,
    NFC,
    AUTO_BRIGHTNESS,
    BRIGHTNESS_CYCLE,
    SOUND_MODE,
    VIBRATE,
    MEDIA_PLAYER,
    SCREENSHOT,
    SCREEN_RECORD,
    READING_MODE,
    BATTERY_SAVER,
    AUTO_ROTATE,
    APP_LAUNCH
}

enum class TileShape(val label: String) {
    ROUNDED("Скруглённые"),
    CIRCLE("Круги"),
    PILL("Капсулы")
}

enum class AccentPalette(val label: String, val primaryHex: Long, val secondaryHex: Long) {
    HYPER_BLUE("HyperOS Синий", 0xFF1E6BFF, 0xFF4DA3FF),
    EMERALD("Изумруд", 0xFF10B981, 0xFF34D399),
    VIOLET("Ультрафиолет", 0xFF7C3AED, 0xFFA78BFA),
    AMBER("Янтарь", 0xFFF59E0B, 0xFFFBBF24)
}

enum class CoverTriggerMode(val label: String, val description: String) {
    DOUBLE_SWIPE_DOWN(
        "Второй свайп вниз",
        "1-й свайп открывает шторку HyperOS, 2-й выдвигает TileDeck"
    ),
    EDGE_SWIPE_RIGHT(
        "Свайп от правого края",
        "Потяните от правого края внешнего экрана к центру"
    ),
    EDGE_SWIPE_LEFT(
        "Свайп от левого края",
        "Потяните от левого края внешнего экрана к центру"
    ),
    BOTH(
        "Второй свайп + край",
        "Работают оба жеста одновременно (рекомендуется для Mix Flip)"
    )
}

enum class DnsMode(val systemValue: String, val label: String) {
    OFF("off", "Выкл"),
    OPPORTUNISTIC("opportunistic", "Авто"),
    HOSTNAME("hostname", "Свой DNS");

    companion object {
        fun fromSystemValue(value: String?): DnsMode = when (value) {
            "off" -> OFF
            "hostname" -> HOSTNAME
            else -> OPPORTUNISTIC
        }
    }
}

data class TileItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val actionType: TileActionType,
    val packageName: String? = null,
    val categoryId: String = "cat_connectivity",
    val appSlotIndex: Int? = null,
    val isLarge: Boolean = false
)

data class TileCategory(
    val id: String,
    val name: String,
    val tileIds: List<String> = emptyList()
)

data class ScreenLayoutConfig(
    val activeTileIds: List<String>,
    val hiddenTileIds: List<String>,
    val showSliders: Boolean = true,
    val compactMode: Boolean = false,
    val gridColumns: Int = 4,
    val showSmartHub: Boolean = false
)

data class AppearanceSettings(
    val tileShape: TileShape = TileShape.CIRCLE,
    val glassOpacity: Float = 0.88f,
    val accentPalette: AccentPalette = AccentPalette.HYPER_BLUE,
    val darkTheme: Boolean = true,
    val enableAnimations: Boolean = true
)

data class CoverScreenSettings(
    val enabled: Boolean = true,
    val triggerMode: CoverTriggerMode = CoverTriggerMode.BOTH,
    val quickNotifications: Boolean = true,
    val longPressOpensSettings: Boolean = true,
    val avoidCameraCutout: Boolean = true
)

data class DnsConfig(
    val hostnames: List<String> = listOf(
        "dns.adguard-dns.com",
        "one.one.one.one",
        "dns.google"
    ),
    val selectedHostIndex: Int = 0
) {
    val activeHostname: String
        get() = hostnames.getOrElse(selectedHostIndex) { hostnames.firstOrNull() ?: "dns.adguard-dns.com" }
}

enum class AutomationActionType(val label: String) {
    PRIVATE_DNS("Private DNS"),
    AUTO_ROTATE("Автоповорот"),
    SOUND_MODE("Режим звука"),
    BRIGHTNESS("Яркость экрана"),
    WIFI("Wi‑Fi"),
    BLUETOOTH("Bluetooth")
}

data class AutomationRule(
    val id: String,
    val appPackage: String,
    val appLabel: String,
    val actionType: AutomationActionType,
    val targetValue: String,
    val restoreOnExit: Boolean = true,
    val revertDelaySeconds: Int = 30,
    val enabled: Boolean = true
)

data class TileDeckState(
    val tiles: List<TileItem>,
    val categories: List<TileCategory>,
    val innerConfig: ScreenLayoutConfig,
    val coverConfig: ScreenLayoutConfig,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val coverSettings: CoverScreenSettings = CoverScreenSettings(),
    val dnsConfig: DnsConfig = DnsConfig(),
    val enabledNativeTileIds: Set<String> = setOf("tile_dns", "tile_wifi_direct", "tile_open_deck"),
    val automationRules: List<AutomationRule> = emptyList()
) {
    fun configFor(profile: ScreenProfile): ScreenLayoutConfig =
        if (profile == ScreenProfile.INNER) innerConfig else coverConfig

    fun tileById(id: String): TileItem? = tiles.firstOrNull { it.id == id }

    fun appTileForSlot(slot: Int): TileItem? =
        tiles.firstOrNull { it.actionType == TileActionType.APP_LAUNCH && it.appSlotIndex == slot }
}
