package com.solumcrabro.tiledeck.system

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

data class ShellCommandResult(
    val success: Boolean,
    val output: String = "",
    val error: String = ""
)

object ShizukuHelper {

    const val PERMISSION_REQUEST_CODE = 4041

    fun isBinderAvailable(): Boolean = runCatching {
        Shizuku.pingBinder()
    }.getOrDefault(false)

    fun hasPermission(): Boolean = runCatching {
        if (!isBinderAvailable()) return false
        if (Shizuku.isPreV11()) return false
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestPermission() {
        runCatching {
            if (isBinderAvailable() && !hasPermission()) {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            }
        }
    }

    fun runShellCommand(command: String): ShellCommandResult {
        if (!hasPermission()) {
            return ShellCommandResult(false, error = "Нет разрешения Shizuku")
        }
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as Process

            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val exitCode = process.waitFor()
            ShellCommandResult(
                success = exitCode == 0,
                output = stdout.trim(),
                error = stderr.trim()
            )
        }.getOrElse { e ->
            ShellCommandResult(false, error = e.message ?: "Ошибка выполнения команды Shizuku")
        }
    }

    fun grantWriteSecureSettings(context: Context): ShellCommandResult {
        return runShellCommand(
            "pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
        )
    }

    fun adbGrantCommand(packageName: String): String =
        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
}
