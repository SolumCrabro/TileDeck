package com.solumcrabro.tiledeck.tiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.DnsMode
import com.solumcrabro.tiledeck.overlay.TileDeckAccessibilityService
import com.solumcrabro.tiledeck.system.PrivateDnsController
import com.solumcrabro.tiledeck.system.SystemActionExecutor
import com.solumcrabro.tiledeck.system.WifiDirectHelper

@SuppressLint("StartActivityAndCollapseDeprecated")
internal fun TileService.launchActivitySafe(intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pending = PendingIntent.getActivity(
            this,
            intent.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        startActivityAndCollapse(pending)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}

class PrivateDnsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val host = TileDeckApp.instance.repository.state.value.dnsConfig.activeHostname
        val result = PrivateDnsController.cycleDns(this, host)
        if (result.error != null) {
            Toast.makeText(this, result.error, Toast.LENGTH_LONG).show()
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = PrivateDnsController.readStatus(this)
        tile.label = "Private DNS"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (status.mode) {
                DnsMode.OFF -> "Выкл"
                DnsMode.OPPORTUNISTIC -> "Авто"
                DnsMode.HOSTNAME -> status.hostname.ifBlank { "Свой" }
            }
        }
        tile.state = if (status.mode == DnsMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }
}

class WifiDirectTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "Wi-Fi Direct"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val directIntent = Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$WifiP2pSettingsActivity"
            )
        }
        val launched = runCatching {
            launchActivitySafe(directIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            WifiDirectHelper.openWifiDirectSettings(this)
        }
    }
}

class OpenDeckTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "TileDeck"
            state = Tile.STATE_ACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val service = TileDeckAccessibilityService.instance
        if (service != null) {
            service.showDeckOverlay(isCover = false)
        } else {
            Toast.makeText(
                this,
                "Включите Спец. возможности для TileDeck",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

class HotspotTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = Intent().setComponent(
            ComponentName("com.android.settings", "com.android.settings.TetherSettings")
        )
        runCatching { launchActivitySafe(intent) }
            .onFailure { launchActivitySafe(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
    }
}

class BrightnessTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val tile = TileDeckApp.instance.repository.state.value.tileById("tile_auto_brightness")
        if (tile != null) {
            SystemActionExecutor.executePrimary(
                this,
                tile.copy(actionType = com.solumcrabro.tiledeck.data.TileActionType.BRIGHTNESS_CYCLE),
                TileDeckApp.instance.repository.state.value.dnsConfig
            )
        }
    }
}

class ScreenshotTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val service = TileDeckAccessibilityService.instance
        if (service != null) {
            service.takeScreenshotAction()
        } else {
            Toast.makeText(this, "Включите Спец. возможности для TileDeck", Toast.LENGTH_SHORT).show()
        }
    }
}

class WifiSettingsTileService : TileService() {
    override fun onClick() {
        super.onClick()
        launchActivitySafe(Intent(Settings.ACTION_WIFI_SETTINGS))
    }
}

class BluetoothSettingsTileService : TileService() {
    override fun onClick() {
        super.onClick()
        launchActivitySafe(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }
}

class SoundModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val audio = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            audio.ringerMode = when (audio.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val audio = getSystemService(AUDIO_SERVICE) as? AudioManager
        val mode = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        tile.label = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> "Без звука"
            AudioManager.RINGER_MODE_VIBRATE -> "Вибрация"
            else -> "Звук"
        }
        tile.state = if (mode == AudioManager.RINGER_MODE_NORMAL) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

abstract class BaseAppSlotTileService(private val slot: Int) : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val assigned = TileDeckApp.instance.repository.state.value.appTileForSlot(slot)
        qsTile?.apply {
            label = assigned?.title ?: "Слот #$slot"
            state = if (assigned != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val assigned = TileDeckApp.instance.repository.state.value.appTileForSlot(slot)
        val pkg = assigned?.packageName
        if (pkg == null) {
            Toast.makeText(this, "Назначьте приложение для слота #$slot в TileDeck", Toast.LENGTH_SHORT).show()
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            launchActivitySafe(launch)
        }
    }
}

class AppSlot1TileService : BaseAppSlotTileService(1)
class AppSlot2TileService : BaseAppSlotTileService(2)
class AppSlot3TileService : BaseAppSlotTileService(3)
class AppSlot4TileService : BaseAppSlotTileService(4)
class AppSlot5TileService : BaseAppSlotTileService(5)
class AppSlot6TileService : BaseAppSlotTileService(6)
