package com.solumcrabro.tiledeck.system

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.view.KeyEvent
import android.widget.Toast
import com.solumcrabro.tiledeck.data.DnsConfig
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.data.TileItem
import com.solumcrabro.tiledeck.overlay.TileDeckAccessibilityService

data class LiveSystemStates(
    val wifiEnabled: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val flashlightEnabled: Boolean = false,
    val autoBrightness: Boolean = false,
    val autoRotate: Boolean = false,
    val silentMode: Boolean = false,
    val vibrateMode: Boolean = false,
    val nfcEnabled: Boolean = false,
    val airplaneMode: Boolean = false,
    val batterySaver: Boolean = false,
    val dnsStatus: DnsStatus = DnsStatus(com.solumcrabro.tiledeck.data.DnsMode.OPPORTUNISTIC, ""),
    val brightnessFraction: Float = 0.5f,
    val volumeFraction: Float = 0.5f
) {
    fun isActive(actionType: TileActionType): Boolean = when (actionType) {
        TileActionType.WIFI -> wifiEnabled
        TileActionType.MOBILE_DATA -> mobileDataEnabled
        TileActionType.BLUETOOTH -> bluetoothEnabled
        TileActionType.FLASHLIGHT -> flashlightEnabled
        TileActionType.AUTO_BRIGHTNESS -> autoBrightness
        TileActionType.AUTO_ROTATE -> autoRotate
        TileActionType.SOUND_MODE -> silentMode
        TileActionType.VIBRATE -> vibrateMode
        TileActionType.NFC -> nfcEnabled
        TileActionType.AIRPLANE -> airplaneMode
        TileActionType.BATTERY_SAVER -> batterySaver
        TileActionType.PRIVATE_DNS -> dnsStatus.mode != com.solumcrabro.tiledeck.data.DnsMode.OFF
        else -> false
    }
}

object SystemActionExecutor {

    @Volatile
    private var torchEnabled = false

    fun readLiveStates(context: Context): LiveSystemStates {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiOn = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)

        val mobileDataOn = runCatching {
            val defaultSubId = SubscriptionManager.getDefaultDataSubscriptionId()
            val perSim = if (defaultSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                Settings.Global.getInt(context.contentResolver, "mobile_data$defaultSubId", -1)
            } else {
                -1
            }
            if (perSim >= 0) perSim == 1
            else Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
        }.getOrDefault(false)

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btOn = runCatching { btManager?.adapter?.isEnabled == true }.getOrDefault(false)

        val autoBrightness = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)

        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(1, 255) / 255f

        val autoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringer = runCatching { audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }
            .getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        val maxVol = runCatching { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }.getOrDefault(15)
        val curVol = runCatching { audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 7 }.getOrDefault(7)

        val nfcOn = runCatching { NfcAdapter.getDefaultAdapter(context)?.isEnabled == true }.getOrDefault(false)
        val airplaneOn = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        }.getOrDefault(false)
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batterySaver = runCatching { power?.isPowerSaveMode == true }.getOrDefault(false)

        return LiveSystemStates(
            wifiEnabled = wifiOn,
            mobileDataEnabled = mobileDataOn,
            bluetoothEnabled = btOn,
            flashlightEnabled = torchEnabled,
            autoBrightness = autoBrightness,
            autoRotate = autoRotate,
            silentMode = ringer == AudioManager.RINGER_MODE_SILENT,
            vibrateMode = ringer == AudioManager.RINGER_MODE_VIBRATE,
            nfcEnabled = nfcOn,
            airplaneMode = airplaneOn,
            batterySaver = batterySaver,
            dnsStatus = PrivateDnsController.readStatus(context),
            brightnessFraction = brightness,
            volumeFraction = if (maxVol > 0) curVol.toFloat() / maxVol else 0.5f
        )
    }

    fun executePrimary(
        context: Context,
        tile: TileItem,
        dnsConfig: DnsConfig,
        displayId: Int? = null
    ): Boolean {
        val current = readLiveStates(context)
        return when (tile.actionType) {
            TileActionType.WIFI -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (current.wifiEnabled) "svc wifi disable" else "svc wifi enable"
                    ShizukuHelper.runShellCommand(cmd).success
                } else {
                    openInternetPanelOrSettings(context, Settings.ACTION_WIFI_SETTINGS, displayId)
                }
            }

            TileActionType.MOBILE_DATA -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (current.mobileDataEnabled) "svc data disable" else "svc data enable"
                    ShizukuHelper.runShellCommand(cmd).success
                } else {
                    openInternetPanelOrSettings(context, Settings.ACTION_DATA_ROAMING_SETTINGS, displayId)
                }
            }

            TileActionType.BLUETOOTH -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (current.bluetoothEnabled) {
                        "cmd bluetooth_manager disable || svc bluetooth disable"
                    } else {
                        "cmd bluetooth_manager enable || svc bluetooth enable"
                    }
                    ShizukuHelper.runShellCommand(cmd).success
                } else {
                    openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS, displayId)
                }
            }

            TileActionType.PRIVATE_DNS -> {
                val res = PrivateDnsController.cycleDns(context, dnsConfig.activeHostname)
                val msg = res.error ?: "Private DNS: ${res.mode.label}" +
                    if (res.mode == com.solumcrabro.tiledeck.data.DnsMode.HOSTNAME) " (${res.hostname})" else ""
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                res.changed
            }

            TileActionType.WIFI_DIRECT -> {
                WifiDirectHelper.openWifiDirectSettings(context, displayId)
            }

            TileActionType.HOTSPOT -> {
                openHotspotSettings(context, displayId)
            }

            TileActionType.FLASHLIGHT -> toggleFlashlight(context)

            TileActionType.SOUND_MODE -> cycleSoundMode(context)

            TileActionType.VIBRATE -> toggleVibrateMode(context)

            TileActionType.MEDIA_PLAYER -> dispatchPlayPause(context)

            TileActionType.AUTO_BRIGHTNESS -> toggleAutoBrightness(context, current.autoBrightness)

            TileActionType.BRIGHTNESS_CYCLE -> cycleBrightness(context)

            TileActionType.SCREENSHOT -> {
                val service = TileDeckAccessibilityService.instance
                if (service != null) {
                    service.takeScreenshotAction()
                    true
                } else {
                    Toast.makeText(
                        context,
                        "Включите Спец. возможности для TileDeck",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }

            TileActionType.SCREEN_RECORD -> openScreenRecorder(context, displayId)

            TileActionType.READING_MODE -> {
                if (ShizukuHelper.hasPermission()) {
                    val cur = runCatching {
                        Settings.Secure.getInt(context.contentResolver, "night_display_activated", 0)
                    }.getOrDefault(0)
                    val next = if (cur == 1) 0 else 1
                    ShizukuHelper.runShellCommand("settings put secure night_display_activated $next").success
                } else {
                    openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS, displayId)
                }
            }

            TileActionType.BATTERY_SAVER -> {
                if (ShizukuHelper.hasPermission()) {
                    val next = if (current.batterySaver) 0 else 1
                    ShizukuHelper.runShellCommand("settings put global low_power $next").success
                } else {
                    openSettingsAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, displayId)
                }
            }

            TileActionType.NFC -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (current.nfcEnabled) "svc nfc disable" else "svc nfc enable"
                    ShizukuHelper.runShellCommand(cmd).success
                } else {
                    openSettingsAction(context, Settings.ACTION_NFC_SETTINGS, displayId)
                }
            }

            TileActionType.AIRPLANE -> {
                if (ShizukuHelper.hasPermission()) {
                    val next = if (current.airplaneMode) "disable" else "enable"
                    ShizukuHelper.runShellCommand("cmd connectivity airplane-mode $next").success
                } else {
                    openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS, displayId)
                }
            }

            TileActionType.AUTO_ROTATE -> toggleAutoRotate(context, current.autoRotate)

            TileActionType.APP_LAUNCH -> {
                val pkg = tile.packageName ?: return false
                launchApp(context, pkg, displayId)
            }
        }
    }

    /**
     * Long-press always opens the underlying system connection/settings screen on the active display
     * (fixes Xiaomi Mix Flip cover screen where standard QS tiles don't open Wi-Fi/BT settings on hold).
     */
    fun executeLongPress(context: Context, tile: TileItem, displayId: Int? = null): Boolean {
        return when (tile.actionType) {
            TileActionType.WIFI -> openSettingsAction(context, Settings.ACTION_WIFI_SETTINGS, displayId)
            TileActionType.MOBILE_DATA -> openSettingsAction(context, Settings.ACTION_DATA_ROAMING_SETTINGS, displayId)
            TileActionType.BLUETOOTH -> openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS, displayId)
            TileActionType.HOTSPOT -> openHotspotSettings(context, displayId)
            TileActionType.WIFI_DIRECT -> WifiDirectHelper.openWifiDirectSettings(context, displayId)
            TileActionType.PRIVATE_DNS -> openSettingsAction(context, Settings.ACTION_WIRELESS_SETTINGS, displayId)
            TileActionType.NFC -> openSettingsAction(context, Settings.ACTION_NFC_SETTINGS, displayId)
            TileActionType.AIRPLANE -> openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS, displayId)
            TileActionType.SOUND_MODE, TileActionType.VIBRATE, TileActionType.MEDIA_PLAYER ->
                openSettingsAction(context, Settings.ACTION_SOUND_SETTINGS, displayId)
            TileActionType.AUTO_BRIGHTNESS, TileActionType.BRIGHTNESS_CYCLE, TileActionType.READING_MODE, TileActionType.AUTO_ROTATE ->
                openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS, displayId)
            TileActionType.BATTERY_SAVER ->
                openSettingsAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, displayId)
            TileActionType.APP_LAUNCH -> {
                val pkg = tile.packageName ?: return false
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$pkg")
                }
                runCatching {
                    WifiDirectHelper.startIntentOnDisplay(context, intent, displayId)
                    true
                }.getOrDefault(false)
            }
            else -> false
        }
    }

    fun setBrightness(context: Context, fraction: Float) {
        val value = (fraction.coerceIn(0.02f, 1f) * 255).toInt().coerceIn(5, 255)
        if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            }
        } else if (ShizukuHelper.hasPermission()) {
            ShizukuHelper.runShellCommand(
                "settings put system screen_brightness_mode 0 && settings put system screen_brightness $value"
            )
        }
    }

    fun setMediaVolume(context: Context, fraction: Float) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
        runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun launchApp(context: Context, packageName: String, displayId: Int? = null): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching {
            WifiDirectHelper.startIntentOnDisplay(context, intent, displayId)
            true
        }.getOrDefault(false)
    }

    private fun openInternetPanelOrSettings(
        context: Context,
        fallbackAction: String,
        displayId: Int?
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panel = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            val ok = runCatching {
                WifiDirectHelper.startIntentOnDisplay(context, panel, displayId)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return openSettingsAction(context, fallbackAction, displayId)
    }

    private fun openSettingsAction(context: Context, action: String, displayId: Int?): Boolean {
        return runCatching {
            WifiDirectHelper.startIntentOnDisplay(context, Intent(action), displayId)
            true
        }.getOrDefault(false)
    }

    private fun openHotspotSettings(context: Context, displayId: Int?): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName("com.android.settings", "com.android.settings.TetherSettings")
            ),
            Intent().setComponent(
                ComponentName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity")
            ),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        for (intent in candidates) {
            val ok = runCatching {
                WifiDirectHelper.startIntentOnDisplay(context, intent, displayId)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    private fun openScreenRecorder(context: Context, displayId: Int?): Boolean {
        val miui = context.packageManager.getLaunchIntentForPackage("com.miui.screenrecorder")
        if (miui != null) {
            return runCatching {
                WifiDirectHelper.startIntentOnDisplay(context, miui, displayId)
                true
            }.getOrDefault(false)
        }
        Toast.makeText(context, "Запись экрана не найдена на устройстве", Toast.LENGTH_SHORT).show()
        return false
    }

    private fun toggleFlashlight(context: Context): Boolean {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        return runCatching {
            val camId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            val next = !torchEnabled
            cameraManager.setTorchMode(camId, next)
            torchEnabled = next
            true
        }.getOrDefault(false)
    }

    fun cycleSoundMode(context: Context): Boolean {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val canUseSilent = nm?.isNotificationPolicyAccessGranted == true
        return runCatching {
            val next = when (audio.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> if (canUseSilent) {
                    AudioManager.RINGER_MODE_SILENT
                } else {
                    AudioManager.RINGER_MODE_NORMAL
                }
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            audio.ringerMode = next
            true
        }.getOrDefault(false)
    }

    private fun toggleVibrateMode(context: Context): Boolean {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching {
            audio.ringerMode = if (audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                AudioManager.RINGER_MODE_NORMAL
            } else {
                AudioManager.RINGER_MODE_VIBRATE
            }
            true
        }.getOrDefault(false)
    }

    private fun dispatchPlayPause(context: Context): Boolean {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            true
        }.getOrDefault(false)
    }

    private fun toggleAutoBrightness(context: Context, currentlyAuto: Boolean): Boolean {
        val next = if (currentlyAuto) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        if (Settings.System.canWrite(context)) {
            return runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, next)
                true
            }.getOrDefault(false)
        }
        if (ShizukuHelper.hasPermission()) {
            return ShizukuHelper.runShellCommand("settings put system screen_brightness_mode $next").success
        }
        openSettingsAction(context, Settings.ACTION_MANAGE_WRITE_SETTINGS, null)
        return false
    }

    private fun cycleBrightness(context: Context): Boolean {
        val cur = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        val nextFraction = when {
            cur < 90 -> 0.6f
            cur < 200 -> 1.0f
            else -> 0.25f
        }
        setBrightness(context, nextFraction)
        return true
    }

    private fun toggleAutoRotate(context: Context, currentlyOn: Boolean): Boolean {
        val next = if (currentlyOn) 0 else 1
        if (Settings.System.canWrite(context)) {
            return runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
                true
            }.getOrDefault(false)
        }
        if (ShizukuHelper.hasPermission()) {
            return ShizukuHelper.runShellCommand("settings put system accelerometer_rotation $next").success
        }
        return false
    }
}
