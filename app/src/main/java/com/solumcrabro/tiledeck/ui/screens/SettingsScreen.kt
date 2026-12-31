package com.solumcrabro.tiledeck.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solumcrabro.tiledeck.BuildConfig
import com.solumcrabro.tiledeck.data.AccentPalette
import com.solumcrabro.tiledeck.data.AutomationActionType
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.data.TileDeckState
import com.solumcrabro.tiledeck.data.TileShape
import com.solumcrabro.tiledeck.overlay.TileDeckAccessibilityService
import com.solumcrabro.tiledeck.system.AutomationEngine
import com.solumcrabro.tiledeck.system.InstalledAppInfo
import com.solumcrabro.tiledeck.system.LiveSystemStates
import com.solumcrabro.tiledeck.system.PermissionSnapshot
import com.solumcrabro.tiledeck.system.PermissionStatusChecker
import com.solumcrabro.tiledeck.system.ShizukuHelper
import com.solumcrabro.tiledeck.ui.components.GlassCard
import com.solumcrabro.tiledeck.ui.theme.HyperAmber
import com.solumcrabro.tiledeck.ui.theme.HyperGreen
import com.solumcrabro.tiledeck.ui.theme.HyperTextSecondary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: TileDeckState,
    permissions: PermissionSnapshot,
    liveStates: LiveSystemStates,
    installedApps: List<InstalledAppInfo>,
    onSetTileShape: (TileShape) -> Unit,
    onSetGlassOpacity: (Float) -> Unit,
    onSetAccentPalette: (AccentPalette) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetCoverEnabled: (Boolean) -> Unit,
    onSetCoverTriggerMode: (CoverTriggerMode) -> Unit,
    onSetLongPressOpensSettings: (Boolean) -> Unit,
    onSetAvoidCameraCutout: (Boolean) -> Unit,
    onAddDnsHost: (String) -> Unit,
    onSelectDnsHost: (Int) -> Unit,
    onRemoveDnsHost: (String) -> Unit,
    onCycleDnsNow: () -> Unit,
    onAddAutomationRule: (String, String, AutomationActionType, String, Boolean, Int) -> Unit,
    onSetAutomationRuleEnabled: (String, Boolean) -> Unit,
    onDeleteAutomationRule: (String) -> Unit,
    onGrantSecureViaShizuku: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    var showAddDnsDialog by remember { mutableStateOf(false) }
    var newDnsHost by remember { mutableStateOf("") }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Настройки",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Внешний вид панели (внешний экран)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                SectionTitle("Внешний вид панели (внешний экран)")
                Text(
                    text = "Стиль бесшовной HyperOS-панели для внешнего экрана Mix Flip",
                    color = HyperTextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))

                Text("Форма плиток", color = HyperTextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TileShape.entries.forEach { shape ->
                        SelectPill(
                            label = shape.label,
                            selected = state.appearance.tileShape == shape,
                            accent = accent,
                            onClick = { onSetTileShape(shape) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Прозрачность и размытие", color = Color.White, fontSize = 14.sp)
                    Text(
                        "${(state.appearance.glassOpacity * 100).roundToInt()}%",
                        color = HyperTextSecondary,
                        fontSize = 13.sp
                    )
                }
                Slider(
                    value = state.appearance.glassOpacity,
                    onValueChange = onSetGlassOpacity,
                    valueRange = 0.45f..0.96f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )

                Spacer(Modifier.height(8.dp))
                Text("Цветовая палитра", color = HyperTextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentPalette.entries.forEach { palette ->
                        val selected = state.appearance.accentPalette == palette
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = if (selected) 0.16f else 0.06f))
                                .border(
                                    1.dp,
                                    if (selected) Color(palette.primaryHex) else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onSetAccentPalette(palette) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(palette.primaryHex))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(palette.label, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                SettingsSwitchRow(
                    title = "Тёмная тема",
                    subtitle = "В стиле HyperOS по умолчанию",
                    checked = state.appearance.darkTheme,
                    onCheckedChange = onSetDarkTheme
                )
            }
        }

        // 2. Второй экран (Xiaomi Mix Flip)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                SectionTitle("Второй экран (Xiaomi Mix Flip)")
                Text(
                    text = "На внутреннем экране работает родная шторка HyperOS с нативными плитками. Дополнительная панель активна только на внешнем экране.",
                    color = HyperTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Дополнительная шторка TileDeck",
                    subtitle = "Вызов поверх стандартной шторки внешнего экрана",
                    checked = state.coverSettings.enabled,
                    onCheckedChange = onSetCoverEnabled
                )

                Spacer(Modifier.height(12.dp))
                Text("Жест открытия на внешнем экране", color = HyperTextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoverTriggerMode.entries.forEach { mode ->
                        val selected = state.coverSettings.triggerMode == mode
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = if (selected) 0.14f else 0.05f))
                                .border(
                                    1.dp,
                                    if (selected) accent else Color.White.copy(alpha = 0.10f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSetCoverTriggerMode(mode) }
                                .padding(12.dp)
                        ) {
                            Text(mode.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(mode.description, color = HyperTextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                SettingsSwitchRow(
                    title = "Долгое нажатие → настройки подключения",
                    subtitle = "Исправляет Wi‑Fi и Bluetooth на внешнем экране Mix Flip",
                    checked = state.coverSettings.longPressOpensSettings,
                    onCheckedChange = onSetLongPressOpensSettings
                )
                Spacer(Modifier.height(10.dp))
                SettingsSwitchRow(
                    title = "Учитывать блок камер Mix Flip",
                    subtitle = "Вертикальный блок камер справа внизу на внешнем экране",
                    checked = state.coverSettings.avoidCameraCutout,
                    onCheckedChange = onSetAvoidCameraCutout
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Статус: ${TileDeckAccessibilityService.lastDisplaySummary} · ${TileDeckAccessibilityService.lastOverlayStatus}",
                    color = HyperTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        // 3. Private DNS
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("Private DNS")
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .clickable { onCycleDnsNow() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Сейчас: ${liveStates.dnsStatus.mode.label}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                state.dnsConfig.hostnames.forEachIndexed { idx, host ->
                    val selected = idx == state.dnsConfig.selectedHostIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = if (selected) 0.14f else 0.05f))
                            .border(
                                1.dp,
                                if (selected) accent else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectDnsHost(idx) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = if (selected) accent else HyperTextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(host, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (state.dnsConfig.hostnames.size > 1) {
                            IconButton(onClick = { onRemoveDnsHost(host) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = HyperTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                TextButton(onClick = { showAddDnsDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Добавить свой DNS-хост")
                }
            }
        }

        // 3.5. Автоматизация по приложениям
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("Автоматизация")
                    Text(
                        text = "${state.automationRules.size} прав.",
                        color = HyperTextSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Автопереключение DNS, автоповорота, яркости, звука или Wi‑Fi/BT при открытии приложения с задержкой отката (чтобы не моргало при переключении).",
                    color = HyperTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                if (!permissions.accessibilityEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33FF9500))
                            .clickable { PermissionStatusChecker.openAccessibilitySettings(context) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Для работы правил включите «Спец. возможности → TileDeck»",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Открыть",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                if (state.automationRules.isEmpty()) {
                    Text(
                        text = "Правил пока нет — например, можно включать свой DNS при запуске Gemini и возвращать «Авто» через 30 сек после выхода.",
                        color = HyperTextSecondary.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.automationRules.forEach { rule ->
                            val targetDesc = AutomationEngine.describeTarget(rule.actionType, rule.targetValue)
                            val revertDesc = if (rule.restoreOnExit) {
                                "Откат через ${AutomationEngine.formatDelay(rule.revertDelaySeconds)}"
                            } else {
                                "Без отката"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.appLabel,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${rule.actionType.label}: $targetDesc · $revertDesc",
                                        color = HyperTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onSetAutomationRuleEnabled(rule.id, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                                )
                                IconButton(
                                    onClick = { onDeleteAutomationRule(rule.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить правило",
                                        tint = HyperTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showAddRuleDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Добавить правило автоматизации")
                }
                Text(
                    text = "Статус: ${AutomationEngine.lastStatus}",
                    color = HyperTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        // 4. Разрешения и доступ (Shizuku + ADB + Accessibility)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("Разрешения и доступ")
                    Text(
                        text = "Обновить",
                        color = accent,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onRefreshStatus() }
                    )
                }
                Spacer(Modifier.height(10.dp))

                PermissionRow(
                    title = "Shizuku",
                    subtitle = when {
                        permissions.shizukuGranted -> "Подключён — прямые тумблеры Wi‑Fi, BT, 4G, DNS"
                        permissions.shizukuRunning -> "Запущен — нажмите для выдачи доступа"
                        else -> "Запустите службу в приложении Shizuku"
                    },
                    granted = permissions.shizukuGranted,
                    onClick = {
                        ShizukuHelper.requestPermission()
                        onRefreshStatus()
                    }
                )

                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "WRITE_SECURE_SETTINGS (Private DNS)",
                    subtitle = if (permissions.writeSecureSettings) {
                        "Разрешено — DNS переключается мгновенно"
                    } else {
                        "Выдайте через Shizuku в 1 тап или по ADB"
                    },
                    granted = permissions.writeSecureSettings,
                    onClick = {
                        if (permissions.shizukuGranted) {
                            onGrantSecureViaShizuku()
                        } else {
                            copyAdbCommand(context)
                        }
                    }
                )

                if (!permissions.writeSecureSettings) {
                    Spacer(Modifier.height(8.dp))
                    val adbCmd = ShizukuHelper.adbGrantCommand(context.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable { copyAdbCommand(context) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = adbCmd,
                            color = Color(0xFF93C5FD),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (permissions.shizukuGranted) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onGrantSecureViaShizuku,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text("Выдать WRITE_SECURE_SETTINGS через Shizuku")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Спец. возможности",
                    subtitle = "Дополнительная шторка Mix Flip и скриншот",
                    granted = permissions.accessibilityEnabled,
                    onClick = { PermissionStatusChecker.openAccessibilitySettings(context) }
                )

                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Поверх других окон",
                    subtitle = "Отображение элементов шторки",
                    granted = permissions.overlayAllowed,
                    onClick = { PermissionStatusChecker.openOverlaySettings(context) }
                )

                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Системные настройки (яркость / поворот)",
                    subtitle = "Прямая регулировка слайдером яркости",
                    granted = permissions.writeSettingsAllowed,
                    onClick = { PermissionStatusChecker.openWriteSettings(context) }
                )
            }
        }

        // 5. Резервное копирование и О приложении
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                SectionTitle("Система и данные")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Экспорт")
                    }
                    Button(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Импорт")
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("О приложении", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    "TileDeck ${BuildConfig.VERSION_NAME} · HyperOS & Xiaomi Mix Flip",
                    color = HyperTextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showAddDnsDialog) {
        AlertDialog(
            onDismissRequest = { showAddDnsDialog = false },
            title = { Text("Новый DNS-хост (DoT)") },
            text = {
                OutlinedTextField(
                    value = newDnsHost,
                    onValueChange = { newDnsHost = it },
                    placeholder = { Text("dns.adguard-dns.com") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newDnsHost.isNotBlank()) {
                            onAddDnsHost(newDnsHost)
                            newDnsHost = ""
                            showAddDnsDialog = false
                        }
                    }
                ) { Text("Добавить") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDnsDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showAddRuleDialog) {
        AddAutomationRuleDialog(
            installedApps = installedApps,
            dnsHostnames = state.dnsConfig.hostnames,
            accent = accent,
            onDismiss = { showAddRuleDialog = false },
            onSave = { pkg, label, action, target, restore, delaySec ->
                onAddAutomationRule(pkg, label, action, target, restore, delaySec)
                showAddRuleDialog = false
            }
        )
    }
}

@Composable
private fun AddAutomationRuleDialog(
    installedApps: List<InstalledAppInfo>,
    dnsHostnames: List<String>,
    accent: Color,
    onDismiss: () -> Unit,
    onSave: (String, String, AutomationActionType, String, Boolean, Int) -> Unit
) {
    var appQuery by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var selectedAction by remember { mutableStateOf(AutomationActionType.PRIVATE_DNS) }
    var targetValue by remember {
        mutableStateOf(
            dnsHostnames.firstOrNull()?.let { "hostname:$it" } ?: "opportunistic"
        )
    }
    var brightnessPct by remember { mutableStateOf(85f) }
    var restoreOnExit by remember { mutableStateOf(true) }
    var revertDelaySec by remember { mutableStateOf(30) }

    val filteredApps = remember(installedApps, appQuery) {
        val q = appQuery.trim().lowercase()
        val list = if (q.isEmpty()) installedApps else installedApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
        list.take(25)
    }

    val delayPresets = listOf(0, 5, 15, 30, 60, 120, 300)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое правило автоматизации") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Приложение", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    placeholder = { Text("Поиск (например, Gemini)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedApp != null) {
                    Text(
                        text = "Выбрано: ${selectedApp!!.label} (${selectedApp!!.packageName})",
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.Medium
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 120.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filteredApps.forEach { app ->
                        val picked = selectedApp?.packageName == app.packageName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (picked) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f)
                                )
                                .clickable { selectedApp = app }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(app.label, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }

                Text("2. Действие при открытии", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutomationActionType.entries.forEach { action ->
                        SelectPill(
                            label = action.label,
                            selected = selectedAction == action,
                            accent = accent,
                            onClick = {
                                selectedAction = action
                                targetValue = when (action) {
                                    AutomationActionType.PRIVATE_DNS ->
                                        dnsHostnames.firstOrNull()?.let { "hostname:$it" } ?: "opportunistic"
                                    AutomationActionType.AUTO_ROTATE,
                                    AutomationActionType.WIFI,
                                    AutomationActionType.BLUETOOTH -> "on"
                                    AutomationActionType.SOUND_MODE -> "vibrate"
                                    AutomationActionType.BRIGHTNESS -> brightnessPct.roundToInt().toString()
                                }
                            }
                        )
                    }
                }

                Text("3. Значение", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                when (selectedAction) {
                    AutomationActionType.PRIVATE_DNS -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dnsHostnames.forEach { host ->
                                val key = "hostname:$host"
                                SelectPill(
                                    label = host,
                                    selected = targetValue == key,
                                    accent = accent,
                                    onClick = { targetValue = key }
                                )
                            }
                            SelectPill(
                                label = "Авто",
                                selected = targetValue == "opportunistic",
                                accent = accent,
                                onClick = { targetValue = "opportunistic" }
                            )
                            SelectPill(
                                label = "Выкл",
                                selected = targetValue == "off",
                                accent = accent,
                                onClick = { targetValue = "off" }
                            )
                        }
                    }

                    AutomationActionType.AUTO_ROTATE,
                    AutomationActionType.WIFI,
                    AutomationActionType.BLUETOOTH -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectPill("Включить", targetValue == "on", accent) { targetValue = "on" }
                            SelectPill("Выключить", targetValue == "off", accent) { targetValue = "off" }
                        }
                    }

                    AutomationActionType.SOUND_MODE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SelectPill("Звук", targetValue == "normal", accent) { targetValue = "normal" }
                            SelectPill("Вибрация", targetValue == "vibrate", accent) { targetValue = "vibrate" }
                            SelectPill("Без звука", targetValue == "silent", accent) { targetValue = "silent" }
                        }
                    }

                    AutomationActionType.BRIGHTNESS -> {
                        Column {
                            Text("Уровень: ${brightnessPct.roundToInt()}%", fontSize = 12.sp)
                            Slider(
                                value = brightnessPct,
                                onValueChange = {
                                    brightnessPct = it
                                    targetValue = it.roundToInt().toString()
                                },
                                valueRange = 10f..100f
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Вернуть прежний режим при выходе", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Восстановит исходное состояние после закрытия приложения",
                            fontSize = 11.sp,
                            color = HyperTextSecondary
                        )
                    }
                    Switch(
                        checked = restoreOnExit,
                        onCheckedChange = { restoreOnExit = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = accent)
                    )
                }

                if (restoreOnExit) {
                    Text(
                        "4. Задержка отката (чтобы не моргало при переключении)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        delayPresets.forEach { sec ->
                            SelectPill(
                                label = AutomationEngine.formatDelay(sec),
                                selected = revertDelaySec == sec,
                                accent = accent,
                                onClick = { revertDelaySec = sec }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedApp != null,
                onClick = {
                    val app = selectedApp ?: return@TextButton
                    onSave(
                        app.packageName,
                        app.label,
                        selectedAction,
                        targetValue,
                        restoreOnExit,
                        revertDelaySec
                    )
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

private fun copyAdbCommand(context: Context) {
    val cmd = ShizukuHelper.adbGrantCommand(context.packageName)
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("ADB command", cmd))
    Toast.makeText(context, "ADB-команда скопирована", Toast.LENGTH_SHORT).show()
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SelectPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent else Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = HyperTextSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = HyperTextSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background((if (granted) HyperGreen else HyperAmber).copy(alpha = 0.22f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (granted) "Активно" else "Настроить",
                color = if (granted) HyperGreen else HyperAmber,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
