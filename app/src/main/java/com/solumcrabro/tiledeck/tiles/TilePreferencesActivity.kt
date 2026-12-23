package com.solumcrabro.tiledeck.tiles

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import com.solumcrabro.tiledeck.MainActivity
import com.solumcrabro.tiledeck.system.WifiDirectHelper

class TilePreferencesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val component = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.extras?.get(Intent.EXTRA_COMPONENT_NAME) as? ComponentName
            }
        }.getOrNull()

        val targetClass = component?.className.orEmpty()
        when {
            targetClass.endsWith("PrivateDnsTileService") -> {
                openFirstValid(
                    Intent(Settings.ACTION_WIRELESS_SETTINGS),
                    Intent(Settings.ACTION_SETTINGS)
                )
            }
            targetClass.endsWith("WifiDirectTileService") -> {
                WifiDirectHelper.openWifiDirectSettings(this)
            }
            targetClass.endsWith("WifiSettingsTileService") -> {
                openFirstValid(Intent(Settings.ACTION_WIFI_SETTINGS))
            }
            targetClass.endsWith("BluetoothSettingsTileService") -> {
                openFirstValid(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
            targetClass.endsWith("HotspotTileService") -> {
                openFirstValid(
                    Intent().setComponent(
                        ComponentName("com.android.settings", "com.android.settings.TetherSettings")
                    ),
                    Intent(Settings.ACTION_WIRELESS_SETTINGS)
                )
            }
            targetClass.endsWith("SoundModeTileService") -> {
                openFirstValid(Intent(Settings.ACTION_SOUND_SETTINGS))
            }
            targetClass.endsWith("BrightnessTileService") -> {
                openFirstValid(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }
            else -> {
                openFirstValid(Intent(this, MainActivity::class.java))
            }
        }
        finish()
    }

    private fun openFirstValid(vararg candidates: Intent) {
        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val started = runCatching {
                startActivity(candidate)
                true
            }.getOrDefault(false)
            if (started) return
        }
    }
}
