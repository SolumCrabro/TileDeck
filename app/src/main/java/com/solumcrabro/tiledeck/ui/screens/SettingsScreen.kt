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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.data.TileDeckState
import com.solumcrabro.tiledeck.data.TileShape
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
    onGrantSecureViaShizuku: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    var showAddDnsDialog by remember { mutableStateOf(false) }
    var newDnsHost by remember { mutableStateOf("") }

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
                    subtitle = "Свободная зона внизу слева под модули камер",
                    checked = state.coverSettings.avoidCameraCutout,
                    onCheckedChange = onSetAvoidCameraCutout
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
