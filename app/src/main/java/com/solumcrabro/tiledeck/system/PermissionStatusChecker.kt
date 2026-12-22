package com.solumcrabro.tiledeck.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.solumcrabro.tiledeck.overlay.TileDeckAccessibilityService

data class PermissionSnapshot(
    val shizukuRunning: Boolean,
    val shizukuGranted: Boolean,
    val writeSecureSettings: Boolean,
    val accessibilityEnabled: Boolean,
    val overlayAllowed: Boolean,
    val writeSettingsAllowed: Boolean
)

object PermissionStatusChecker {

    fun check(context: Context): PermissionSnapshot {
        val shizukuRunning = ShizukuHelper.isBinderAvailable()
        val shizukuGranted = ShizukuHelper.hasPermission()
        val writeSecure = PrivateDnsController.hasWriteSecureSettings(context)
        val accessibility = isAccessibilityEnabled(context)
        val overlay = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val writeSettings = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

        return PermissionSnapshot(
            shizukuRunning = shizukuRunning,
            shizukuGranted = shizukuGranted,
            writeSecureSettings = writeSecure,
            accessibilityEnabled = accessibility,
            overlayAllowed = overlay,
            writeSettingsAllowed = writeSettings
        )
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        if (TileDeckAccessibilityService.instance != null) return true
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val targetPkg = context.packageName
        return enabled.any { info ->
            info.resolveInfo?.serviceInfo?.packageName == targetPkg
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWriteSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
