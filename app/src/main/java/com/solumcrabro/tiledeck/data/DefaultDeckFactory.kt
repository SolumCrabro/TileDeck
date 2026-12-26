package com.solumcrabro.tiledeck.data

object DefaultDeckFactory {

    fun create(): TileDeckState {
        val tiles = listOf(
            TileItem(
                id = "tile_wifi",
                title = "Wi-Fi",
                subtitle = "Долгое нажатие → сети",
                actionType = TileActionType.WIFI,
                categoryId = "cat_connectivity",
                isLarge = true
            ),
            TileItem(
                id = "tile_mobile_data",
                title = "Мобильный интернет",
                subtitle = "Передача данных",
                actionType = TileActionType.MOBILE_DATA,
                categoryId = "cat_connectivity",
                isLarge = true
            ),
            TileItem(
                id = "tile_bluetooth",
                title = "Bluetooth",
                subtitle = "Долгое нажатие → устройства",
                actionType = TileActionType.BLUETOOTH,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_dns",
                title = "Private DNS",
                subtitle = "Выкл / Авто / Свой хост",
                actionType = TileActionType.PRIVATE_DNS,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_wifi_direct",
                title = "Wi-Fi Direct",
                subtitle = "Прямое подключение",
                actionType = TileActionType.WIFI_DIRECT,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_hotspot",
                title = "Точка доступа",
                subtitle = "Раздача Wi-Fi",
                actionType = TileActionType.HOTSPOT,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_flashlight",
                title = "Фонарик",
                subtitle = "Вспышка камеры",
                actionType = TileActionType.FLASHLIGHT,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_screenshot",
                title = "Снимок экрана",
                subtitle = "Быстрый скриншот",
                actionType = TileActionType.SCREENSHOT,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_sound",
                title = "Без звука",
                subtitle = "Звук / Вибро / Тихо",
                actionType = TileActionType.SOUND_MODE,
                categoryId = "cat_media_sound"
            ),
            TileItem(
                id = "tile_vibrate",
                title = "Вибрация",
                subtitle = "Режим вибрации",
                actionType = TileActionType.VIBRATE,
                categoryId = "cat_media_sound"
            ),
            TileItem(
                id = "tile_media",
                title = "Плеер",
                subtitle = "Пауза / Воспр.",
                actionType = TileActionType.MEDIA_PLAYER,
                categoryId = "cat_media_sound"
            ),
            TileItem(
                id = "tile_auto_brightness",
                title = "Автояркость",
                subtitle = "Адаптивный экран",
                actionType = TileActionType.AUTO_BRIGHTNESS,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_reading_mode",
                title = "Режим чтения",
                subtitle = "Фильтр синего",
                actionType = TileActionType.READING_MODE,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_battery_saver",
                title = "Экономия энергии",
                subtitle = "Настройки батареи",
                actionType = TileActionType.BATTERY_SAVER,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_screen_record",
                title = "Запись экрана",
                subtitle = "Быстрый запуск",
                actionType = TileActionType.SCREEN_RECORD,
                categoryId = "cat_screen_power"
            ),
            TileItem(
                id = "tile_nfc",
                title = "Модуль NFC",
                subtitle = "Бесконтактная оплата",
                actionType = TileActionType.NFC,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_airplane",
                title = "Режим полёта",
                subtitle = "Отключить радиомодули",
                actionType = TileActionType.AIRPLANE,
                categoryId = "cat_connectivity"
            ),
            TileItem(
                id = "tile_auto_rotate",
                title = "Автоповорот",
                subtitle = "Ориентация экрана",
                actionType = TileActionType.AUTO_ROTATE,
                categoryId = "cat_screen_power"
            )
        )

        val categories = listOf(
            TileCategory(
                id = "cat_connectivity",
                name = "Связь",
                tileIds = listOf(
                    "tile_wifi",
                    "tile_mobile_data",
                    "tile_bluetooth",
                    "tile_dns",
                    "tile_wifi_direct",
                    "tile_hotspot",
                    "tile_nfc",
                    "tile_airplane"
                )
            ),
            TileCategory(
                id = "cat_media_sound",
                name = "Медиа и звук",
                tileIds = listOf("tile_media", "tile_sound", "tile_vibrate")
            ),
            TileCategory(
                id = "cat_screen_power",
                name = "Экран и питание",
                tileIds = listOf(
                    "tile_flashlight",
                    "tile_auto_brightness",
                    "tile_reading_mode",
                    "tile_battery_saver",
                    "tile_screenshot",
                    "tile_screen_record",
                    "tile_auto_rotate"
                )
            )
        )

        val innerActive = listOf(
            "tile_wifi",
            "tile_mobile_data",
            "tile_bluetooth",
            "tile_dns",
            "tile_wifi_direct",
            "tile_flashlight",
            "tile_hotspot",
            "tile_screenshot"
        )
        val innerHidden = tiles.map { it.id }.filterNot { it in innerActive }

        val coverActive = listOf(
            "tile_wifi",
            "tile_mobile_data",
            "tile_bluetooth",
            "tile_dns",
            "tile_wifi_direct",
            "tile_sound",
            "tile_flashlight",
            "tile_battery_saver",
            "tile_auto_rotate"
        )
        val coverHidden = tiles.map { it.id }.filterNot { it in coverActive }

        return TileDeckState(
            tiles = tiles,
            categories = categories,
            innerConfig = ScreenLayoutConfig(
                activeTileIds = innerActive,
                hiddenTileIds = innerHidden,
                showSliders = true,
                compactMode = false,
                gridColumns = 4,
                showSmartHub = false
            ),
            coverConfig = ScreenLayoutConfig(
                activeTileIds = coverActive,
                hiddenTileIds = coverHidden,
                showSliders = true,
                compactMode = true,
                gridColumns = 4,
                showSmartHub = false
            )
        )
    }
}
