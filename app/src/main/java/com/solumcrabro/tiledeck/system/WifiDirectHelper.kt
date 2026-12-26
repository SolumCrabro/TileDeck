package com.solumcrabro.tiledeck.system

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object WifiDirectHelper {

    fun candidateIntents(): List<Intent> = listOf(
        // Standard AOSP / HyperOS direct Wi-Fi P2P activity
        Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$WifiP2pSettingsActivity"
            )
        },
        // SubSettings fragment fallback (works on many MIUI / HyperOS builds)
        Intent().apply {
            component = ComponentName(
                "com.android.settings",
                "com.android.settings.SubSettings"
            )
            putExtra(":settings:show_fragment", "com.android.settings.wifi.p2p.WifiP2pSettings")
        },
        // Explicit action if registered on OEM build
        Intent("android.settings.WIFI_P2P_SETTINGS"),
        // Final safe fallback: system Wi-Fi settings
        Intent(Settings.ACTION_WIFI_SETTINGS)
    )

    fun resolveWifiDirectIntent(context: Context): Intent {
        val pm = context.packageManager
        for (intent in candidateIntents()) {
            val resolved = runCatching { pm.resolveActivity(intent, 0) }.getOrNull()
            if (resolved != null && resolved.activityInfo?.exported != false) {
                return intent
            }
        }
        return Intent(Settings.ACTION_WIFI_SETTINGS)
    }

    fun openWifiDirectSettings(context: Context, displayId: Int? = null): Boolean {
        for (intent in candidateIntents()) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val started = runCatching {
                startIntentOnDisplay(context, intent, displayId)
                true
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    fun startIntentOnDisplay(context: Context, intent: Intent, displayId: Int?) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (displayId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
            context.startActivity(intent, options.toBundle())
        } else {
            context.startActivity(intent)
        }
    }
}
