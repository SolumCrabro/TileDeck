package com.solumcrabro.tiledeck.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.solumcrabro.tiledeck.data.DnsMode

data class DnsStatus(
    val mode: DnsMode,
    val hostname: String,
    val changed: Boolean = false,
    val error: String? = null
) {
    val shortLabel: String
        get() = when (mode) {
            DnsMode.OFF -> "Выкл"
            DnsMode.OPPORTUNISTIC -> "Авто"
            DnsMode.HOSTNAME -> hostname
                .removePrefix("dns.")
                .substringBefore('.')
                .ifBlank { "Свой" }
        }
}

object PrivateDnsController {

    private const val KEY_MODE = "private_dns_mode"
    private const val KEY_SPECIFIER = "private_dns_specifier"

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    fun readStatus(context: Context): DnsStatus {
        val rawMode = runCatching {
            Settings.Global.getString(context.contentResolver, KEY_MODE)
        }.getOrNull()
        val host = runCatching {
            Settings.Global.getString(context.contentResolver, KEY_SPECIFIER)
        }.getOrNull().orEmpty()
        return DnsStatus(
            mode = DnsMode.fromSystemValue(rawMode),
            hostname = host
        )
    }

    fun nextMode(current: DnsMode): DnsMode = when (current) {
        DnsMode.OFF -> DnsMode.OPPORTUNISTIC
        DnsMode.OPPORTUNISTIC -> DnsMode.HOSTNAME
        DnsMode.HOSTNAME -> DnsMode.OFF
    }

    fun setDns(
        context: Context,
        mode: DnsMode,
        hostname: String? = null,
        restoreSpecifier: Boolean = false
    ): DnsStatus {
        val cleanHost = hostname?.trim().orEmpty()
        val effectiveMode = if (mode == DnsMode.HOSTNAME && cleanHost.isBlank()) {
            DnsMode.OPPORTUNISTIC
        } else {
            mode
        }
        val shouldWriteSpecifier = effectiveMode == DnsMode.HOSTNAME || restoreSpecifier

        if (hasWriteSecureSettings(context)) {
            val ok = runCatching {
                if (shouldWriteSpecifier) {
                    Settings.Global.putString(
                        context.contentResolver,
                        KEY_SPECIFIER,
                        cleanHost.ifEmpty { null }
                    )
                }
                Settings.Global.putString(context.contentResolver, KEY_MODE, effectiveMode.systemValue)
            }.getOrDefault(false)
            if (ok) {
                return DnsStatus(
                    mode = effectiveMode,
                    hostname = if (shouldWriteSpecifier) cleanHost else readStatus(context).hostname,
                    changed = true
                )
            }
        }

        if (ShizukuHelper.hasPermission()) {
            val cmd = buildString {
                if (shouldWriteSpecifier) {
                    if (cleanHost.isNotEmpty()) {
                        append("settings put global $KEY_SPECIFIER '${cleanHost.replace("'", "")}' && ")
                    } else {
                        append("settings delete global $KEY_SPECIFIER && ")
                    }
                }
                append("settings put global $KEY_MODE ${effectiveMode.systemValue}")
            }
            val result = ShizukuHelper.runShellCommand(cmd)
            if (result.success) {
                return DnsStatus(
                    mode = effectiveMode,
                    hostname = if (shouldWriteSpecifier) cleanHost else readStatus(context).hostname,
                    changed = true
                )
            }
            return readStatus(context).copy(error = result.error.ifBlank { "Не удалось применить DNS через Shizuku" })
        }

        return readStatus(context).copy(
            error = "Выдайте WRITE_SECURE_SETTINGS (через Shizuku или ADB)"
        )
    }

    fun cycleDns(context: Context, preferredHostname: String): DnsStatus {
        val current = readStatus(context)
        val target = nextMode(current.mode)
        return setDns(context, target, preferredHostname)
    }
}
