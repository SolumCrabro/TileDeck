package com.solumcrabro.tiledeck.system

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.solumcrabro.tiledeck.data.AutomationActionType
import com.solumcrabro.tiledeck.data.AutomationRule
import com.solumcrabro.tiledeck.data.DnsMode
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

sealed class ActionSnapshot {
    data class Dns(val mode: DnsMode, val hostname: String) : ActionSnapshot()
    data class BoolSetting(val enabled: Boolean) : ActionSnapshot()
    data class Sound(val ringerMode: Int) : ActionSnapshot()
    data class Brightness(val mode: Int, val value: Int) : ActionSnapshot()
}

class AutomationEngine(
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
) {

    private data class ActiveEntry(
        val rule: AutomationRule,
        val previousSnapshot: ActionSnapshot
    )

    private val lock = Any()
    private val activeByAction = mutableMapOf<AutomationActionType, ActiveEntry>()
    private val pendingReverts = mutableMapOf<AutomationActionType, Runnable>()
    private var inGeminiSession = false
    @Volatile
    private var workerUsed = false

    fun onForegroundPackageChanged(
        context: Context,
        packageName: String,
        rules: List<AutomationRule>,
        className: String = ""
    ) {
        if (packageName.isBlank() || isTransientPackage(packageName, context.packageName)) {
            return
        }
        if (worker.isShutdown) return

        val appCtx = context.applicationContext
        val rulesSnapshot = rules.toList()
        workerUsed = true
        runCatching {
            worker.execute {
                runCatching {
                    handleForegroundTransition(appCtx, packageName, className, rulesSnapshot)
                }.onFailure { err ->
                    lastStatus = "Ошибка: ${err.javaClass.simpleName}"
                }
            }
        }
    }

    private fun handleForegroundTransition(
        appCtx: Context,
        packageName: String,
        className: String,
        rules: List<AutomationRule>
    ) {
        val insideGemini = updateGeminiSession(packageName, className)
        val matchingByAction = selectMatchingRules(rules, packageName, className, insideGemini)

        // 1. Activate matching rules (or cancel pending revert if user returned in time)
        matchingByAction.forEach { (actionType, rule) ->
            val existing = synchronized(lock) {
                pendingReverts.remove(actionType)?.let { mainHandler.removeCallbacks(it) }
                activeByAction[actionType]
            }

            if (existing != null && existing.rule.id == rule.id && existing.rule.targetValue == rule.targetValue) {
                return@forEach
            }

            val baselineSnapshot = if (existing != null && existing.rule.restoreOnExit) {
                existing.previousSnapshot
            } else {
                captureSnapshot(appCtx, actionType)
            }
            val appliedDesc = applyTarget(appCtx, actionType, rule.targetValue)
            synchronized(lock) {
                activeByAction[actionType] = ActiveEntry(rule = rule, previousSnapshot = baselineSnapshot)
            }
            lastStatus = "${rule.appLabel} → ${actionType.label}: $appliedDesc"
        }

        // 2. Schedule revert for active rules whose app is no longer in foreground
        val toInspect = synchronized(lock) { activeByAction.entries.toList() }
        toInspect.forEach { (actionType, entry) ->
            if (actionType in matchingByAction) return@forEach

            if (!entry.rule.restoreOnExit) {
                synchronized(lock) { activeByAction.remove(actionType) }
                return@forEach
            }

            val alreadyPending = synchronized(lock) { actionType in pendingReverts }
            if (alreadyPending) {
                return@forEach
            }

            val delayMs = entry.rule.revertDelaySeconds.coerceIn(0, 600) * 1000L
            lateinit var runnable: Runnable
            runnable = Runnable {
                if (worker.isShutdown) return@Runnable
                runCatching {
                    worker.execute {
                        runCatching {
                            val current = synchronized(lock) {
                                if (pendingReverts[actionType] !== runnable) {
                                    return@synchronized null
                                }
                                pendingReverts.remove(actionType)
                                activeByAction.remove(actionType)
                            } ?: return@runCatching
                            restoreSnapshot(appCtx, actionType, current.previousSnapshot)
                            lastStatus = "Откат ${actionType.label} (${current.rule.appLabel})"
                        }.onFailure { err ->
                            lastStatus = "Ошибка отката: ${err.javaClass.simpleName}"
                        }
                    }
                }
            }
            synchronized(lock) {
                pendingReverts[actionType] = runnable
            }
            if (delayMs == 0L) {
                mainHandler.post(runnable)
            } else {
                mainHandler.postDelayed(runnable, delayMs)
            }
        }
    }

    private fun updateGeminiSession(packageName: String, className: String): Boolean {
        synchronized(lock) {
            inGeminiSession = nextGeminiSessionState(inGeminiSession, packageName, className)
            return inGeminiSession
        }
    }

    fun hasActiveRules(): Boolean = synchronized(lock) {
        activeByAction.isNotEmpty() || pendingReverts.isNotEmpty()
    }

    fun cancelAllPending() {
        synchronized(lock) {
            pendingReverts.values.forEach { mainHandler.removeCallbacks(it) }
            pendingReverts.clear()
        }
    }

    fun restoreAndClear(context: Context) {
        val appCtx = context.applicationContext
        cancelAllPending()
        if (workerUsed && !worker.isShutdown) {
            runCatching {
                worker.execute {
                    val entries = synchronized(lock) {
                        pendingReverts.values.forEach { mainHandler.removeCallbacks(it) }
                        pendingReverts.clear()
                        inGeminiSession = false
                        val copy = activeByAction.entries.toList()
                        activeByAction.clear()
                        copy
                    }
                    entries.forEach { (actionType, entry) ->
                        if (entry.rule.restoreOnExit) {
                            runCatching { restoreSnapshot(appCtx, actionType, entry.previousSnapshot) }
                        }
                    }
                }
            }
        } else {
            synchronized(lock) {
                inGeminiSession = false
                activeByAction.clear()
            }
        }
        worker.shutdown()
    }

    companion object {
        const val GEMINI_STUB_PACKAGE = "com.google.android.apps.bard"
        const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

        @Volatile
        var lastStatus: String = "Ожидание запуска приложения"
            private set

        fun isGeminiClassName(className: String): Boolean {
            val lower = className.lowercase()
            return lower.contains("robin") ||
                lower.contains("bard") ||
                lower.contains("gemini")
        }

        fun isGenericOverlayClass(className: String): Boolean {
            if (className.isBlank()) return true
            val lower = className.lowercase()
            return lower.startsWith("android.widget.") ||
                lower.startsWith("android.view.") ||
                lower.startsWith("androidx.") ||
                lower.contains("dialog") ||
                lower.contains("sheet") ||
                lower.contains("popup")
        }

        fun nextGeminiSessionState(
            wasInGemini: Boolean,
            packageName: String,
            className: String
        ): Boolean = when (packageName) {
            GEMINI_STUB_PACKAGE -> true
            GOOGLE_APP_PACKAGE -> when {
                isGeminiClassName(className) -> true
                wasInGemini && isGenericOverlayClass(className) -> true
                else -> false
            }
            else -> false
        }

        fun matchesAppRule(
            ruleAppPackage: String,
            foregroundPackage: String,
            foregroundClass: String,
            inGeminiSession: Boolean
        ): Boolean {
            if (ruleAppPackage == foregroundPackage) return true
            if (ruleAppPackage == GEMINI_STUB_PACKAGE && foregroundPackage == GOOGLE_APP_PACKAGE) {
                return inGeminiSession || isGeminiClassName(foregroundClass)
            }
            return false
        }

        fun selectMatchingRules(
            rules: List<AutomationRule>,
            foregroundPackage: String,
            foregroundClass: String,
            inGeminiSession: Boolean
        ): Map<AutomationActionType, AutomationRule> {
            val geminiSpecific = inGeminiSession || isGeminiClassName(foregroundClass)
            return rules
                .filter { it.enabled && matchesAppRule(it.appPackage, foregroundPackage, foregroundClass, inGeminiSession) }
                .sortedBy { rule ->
                    if (geminiSpecific && rule.appPackage == GEMINI_STUB_PACKAGE) 1 else 0
                }
                .associateBy { it.actionType }
        }

        fun isTransientPackage(pkg: String, ownPackage: String): Boolean {
            val lower = pkg.lowercase()
            return lower == ownPackage.lowercase() ||
                lower == "com.android.systemui" ||
                lower.contains("inputmethod") ||
                lower.contains("keyboard") ||
                lower.contains("swiftkey") ||
                lower.contains("permissioncontroller") ||
                lower == "android"
        }

        fun describeTarget(actionType: AutomationActionType, targetValue: String): String = when (actionType) {
            AutomationActionType.PRIVATE_DNS -> when {
                targetValue == "off" -> "Выкл"
                targetValue == "opportunistic" -> "Авто"
                targetValue.startsWith("hostname:") -> targetValue.removePrefix("hostname:").ifBlank { "Свой DNS" }
                else -> targetValue.ifBlank { "Авто" }
            }
            AutomationActionType.AUTO_ROTATE,
            AutomationActionType.WIFI,
            AutomationActionType.BLUETOOTH -> if (targetValue == "on") "Включить" else "Выключить"
            AutomationActionType.SOUND_MODE -> when (targetValue) {
                "vibrate" -> "Вибрация"
                "silent" -> "Без звука"
                else -> "Звук"
            }
            AutomationActionType.BRIGHTNESS -> "${targetValue.toIntOrNull()?.coerceIn(10, 100) ?: 75}%"
        }

        fun formatDelay(seconds: Int): String = when {
            seconds <= 0 -> "сразу"
            seconds < 60 -> "$seconds сек"
            seconds % 60 == 0 -> "${seconds / 60} мин"
            else -> "${seconds / 60} мин ${seconds % 60} сек"
        }
    }

    private fun captureSnapshot(context: Context, actionType: AutomationActionType): ActionSnapshot {
        return when (actionType) {
            AutomationActionType.PRIVATE_DNS -> {
                val status = PrivateDnsController.readStatus(context)
                ActionSnapshot.Dns(status.mode, status.hostname)
            }
            AutomationActionType.AUTO_ROTATE -> {
                val on = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                }.getOrDefault(false)
                ActionSnapshot.BoolSetting(on)
            }
            AutomationActionType.SOUND_MODE -> {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ActionSnapshot.Sound(audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)
            }
            AutomationActionType.BRIGHTNESS -> {
                val mode = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 1)
                }.getOrDefault(1)
                val value = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                }.getOrDefault(128)
                ActionSnapshot.Brightness(mode, value)
            }
            AutomationActionType.WIFI -> {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ActionSnapshot.BoolSetting(runCatching { wm?.isWifiEnabled == true }.getOrDefault(false))
            }
            AutomationActionType.BLUETOOTH -> {
                val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ActionSnapshot.BoolSetting(runCatching { bm?.adapter?.isEnabled == true }.getOrDefault(false))
            }
        }
    }

    private fun applyTarget(context: Context, actionType: AutomationActionType, targetValue: String): String {
        return when (actionType) {
            AutomationActionType.PRIVATE_DNS -> {
                val res = when {
                    targetValue == "off" -> PrivateDnsController.setDns(context, DnsMode.OFF)
                    targetValue == "opportunistic" -> PrivateDnsController.setDns(context, DnsMode.OPPORTUNISTIC)
                    targetValue.startsWith("hostname:") -> {
                        val host = targetValue.removePrefix("hostname:").trim()
                        PrivateDnsController.setDns(context, DnsMode.HOSTNAME, host)
                    }
                    else -> null
                }
                res?.error ?: describeTarget(actionType, targetValue)
            }
            AutomationActionType.AUTO_ROTATE -> {
                if (Settings.System.canWrite(context)) {
                    runCatching {
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.ACCELEROMETER_ROTATION,
                            if (targetValue == "on") 1 else 0
                        )
                    }
                    describeTarget(actionType, targetValue)
                } else {
                    "нет WRITE_SETTINGS"
                }
            }
            AutomationActionType.SOUND_MODE -> {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    ?: return "нет AudioManager"
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val mode = when (targetValue) {
                    "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
                    "silent" -> if (nm?.isNotificationPolicyAccessGranted == true) {
                        AudioManager.RINGER_MODE_SILENT
                    } else {
                        AudioManager.RINGER_MODE_VIBRATE
                    }
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                runCatching { audio.ringerMode = mode }
                describeTarget(actionType, targetValue)
            }
            AutomationActionType.BRIGHTNESS -> {
                val pct = targetValue.toIntOrNull()?.coerceIn(10, 100) ?: return "неверное значение"
                SystemActionExecutor.setBrightness(context, pct / 100f)
                "$pct%"
            }
            AutomationActionType.WIFI -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (targetValue == "on") "svc wifi enable" else "svc wifi disable"
                    ShizukuHelper.runShellCommand(cmd)
                    describeTarget(actionType, targetValue)
                } else {
                    "нет Shizuku"
                }
            }
            AutomationActionType.BLUETOOTH -> {
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (targetValue == "on") {
                        "cmd bluetooth_manager enable"
                    } else {
                        "cmd bluetooth_manager disable"
                    }
                    ShizukuHelper.runShellCommand(cmd)
                    describeTarget(actionType, targetValue)
                } else {
                    "нет Shizuku"
                }
            }
        }
    }

    private fun restoreSnapshot(context: Context, actionType: AutomationActionType, snapshot: ActionSnapshot) {
        when (actionType) {
            AutomationActionType.PRIVATE_DNS -> {
                val dns = snapshot as? ActionSnapshot.Dns ?: return
                PrivateDnsController.setDns(context, dns.mode, dns.hostname, restoreSpecifier = true)
            }
            AutomationActionType.AUTO_ROTATE -> {
                val bool = snapshot as? ActionSnapshot.BoolSetting ?: return
                if (Settings.System.canWrite(context)) {
                    runCatching {
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.ACCELEROMETER_ROTATION,
                            if (bool.enabled) 1 else 0
                        )
                    }
                }
            }
            AutomationActionType.SOUND_MODE -> {
                val sound = snapshot as? ActionSnapshot.Sound ?: return
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
                runCatching { audio.ringerMode = sound.ringerMode }
            }
            AutomationActionType.BRIGHTNESS -> {
                val b = snapshot as? ActionSnapshot.Brightness ?: return
                val clamped = b.value.coerceIn(0, 255)
                if (Settings.System.canWrite(context)) {
                    runCatching {
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            b.mode
                        )
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS,
                            clamped
                        )
                    }
                } else if (ShizukuHelper.hasPermission()) {
                    ShizukuHelper.runShellCommand(
                        "settings put system screen_brightness_mode ${b.mode} && settings put system screen_brightness $clamped"
                    )
                }
            }
            AutomationActionType.WIFI -> {
                val bool = snapshot as? ActionSnapshot.BoolSetting ?: return
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (bool.enabled) "svc wifi enable" else "svc wifi disable"
                    ShizukuHelper.runShellCommand(cmd)
                }
            }
            AutomationActionType.BLUETOOTH -> {
                val bool = snapshot as? ActionSnapshot.BoolSetting ?: return
                if (ShizukuHelper.hasPermission()) {
                    val cmd = if (bool.enabled) {
                        "cmd bluetooth_manager enable"
                    } else {
                        "cmd bluetooth_manager disable"
                    }
                    ShizukuHelper.runShellCommand(cmd)
                }
            }
        }
    }
}
