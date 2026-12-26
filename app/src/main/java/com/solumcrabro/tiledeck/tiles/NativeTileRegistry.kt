package com.solumcrabro.tiledeck.tiles

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.Toast
import com.solumcrabro.tiledeck.R

data class NativeTileSpec(
    val id: String,
    val title: String,
    val description: String,
    val serviceClass: Class<out TileService>,
    val iconRes: Int,
    val appSlot: Int? = null
)

object NativeTileRegistry {

    val allSpecs: List<NativeTileSpec> = listOf(
        NativeTileSpec(
            id = "tile_dns",
            title = "Private DNS",
            description = "Цикл: Выкл → Авто → Свой DNS-хост",
            serviceClass = PrivateDnsTileService::class.java,
            iconRes = R.drawable.ic_tile_dns
        ),
        NativeTileSpec(
            id = "tile_wifi_direct",
            title = "Wi-Fi Direct",
            description = "Прямое открытие системного экрана Wi-Fi Direct",
            serviceClass = WifiDirectTileService::class.java,
            iconRes = R.drawable.ic_tile_wifi_direct
        ),
        NativeTileSpec(
            id = "tile_open_deck",
            title = "Панель TileDeck",
            description = "Открыть расширенную шторку TileDeck",
            serviceClass = OpenDeckTileService::class.java,
            iconRes = R.drawable.ic_tile_deck
        ),
        NativeTileSpec(
            id = "tile_wifi",
            title = "Сеть Wi-Fi (настройки)",
            description = "Открывает список сетей Wi-Fi (полезно для внешнего экрана)",
            serviceClass = WifiSettingsTileService::class.java,
            iconRes = R.drawable.ic_tile_wifi
        ),
        NativeTileSpec(
            id = "tile_bluetooth",
            title = "Bluetooth (устройства)",
            description = "Открывает список Bluetooth-устройств",
            serviceClass = BluetoothSettingsTileService::class.java,
            iconRes = R.drawable.ic_tile_bluetooth
        ),
        NativeTileSpec(
            id = "tile_hotspot",
            title = "Точка доступа",
            description = "Быстрый переход к настройкам точки доступа",
            serviceClass = HotspotTileService::class.java,
            iconRes = R.drawable.ic_tile_hotspot
        ),
        NativeTileSpec(
            id = "tile_brightness",
            title = "Яркость",
            description = "Переключение ступеней яркости 25% / 60% / 100%",
            serviceClass = BrightnessTileService::class.java,
            iconRes = R.drawable.ic_tile_brightness
        ),
        NativeTileSpec(
            id = "tile_screenshot",
            title = "Снимок экрана",
            description = "Скриншот через Спец. возможности",
            serviceClass = ScreenshotTileService::class.java,
            iconRes = R.drawable.ic_tile_screenshot
        ),
        NativeTileSpec(
            id = "tile_sound",
            title = "Режим звука",
            description = "Звук → Вибрация → Без звука",
            serviceClass = SoundModeTileService::class.java,
            iconRes = R.drawable.ic_tile_sound
        ),
        NativeTileSpec(
            id = "app_slot_1",
            title = "Слот приложения #1",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot1TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 1
        ),
        NativeTileSpec(
            id = "app_slot_2",
            title = "Слот приложения #2",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot2TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 2
        ),
        NativeTileSpec(
            id = "app_slot_3",
            title = "Слот приложения #3",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot3TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 3
        ),
        NativeTileSpec(
            id = "app_slot_4",
            title = "Слот приложения #4",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot4TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 4
        ),
        NativeTileSpec(
            id = "app_slot_5",
            title = "Слот приложения #5",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot5TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 5
        ),
        NativeTileSpec(
            id = "app_slot_6",
            title = "Слот приложения #6",
            description = "Нативный ярлык выбранного приложения",
            serviceClass = AppSlot6TileService::class.java,
            iconRes = R.drawable.ic_tile_app,
            appSlot = 6
        )
    )

    fun specForId(id: String): NativeTileSpec? = allSpecs.firstOrNull { it.id == id }

    fun specForAppSlot(slot: Int): NativeTileSpec? = allSpecs.firstOrNull { it.appSlot == slot }

    fun setTileEnabled(context: Context, spec: NativeTileSpec, enabled: Boolean) {
        val cn = ComponentName(context, spec.serviceClass)
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                cn,
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    fun syncEnabledTiles(context: Context, enabledIds: Set<String>) {
        allSpecs.forEach { spec ->
            setTileEnabled(context, spec, spec.id in enabledIds)
        }
    }

    fun requestAddToSystemShade(context: Context, spec: NativeTileSpec, customLabel: String? = null) {
        setTileEnabled(context, spec, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                sbm.requestAddTileService(
                    ComponentName(context, spec.serviceClass),
                    customLabel ?: spec.title,
                    Icon.createWithResource(context, spec.iconRes),
                    context.mainExecutor
                ) { resultCode ->
                    val text = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            "Плитка «${customLabel ?: spec.title}» добавлена в шторку"
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            "Плитка уже есть в шторке"
                        else -> null
                    }
                    if (text != null) {
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
        }
        Toast.makeText(
            context,
            "Плитка включена — откройте редактирование шторки и перетащите её",
            Toast.LENGTH_LONG
        ).show()
    }
}
