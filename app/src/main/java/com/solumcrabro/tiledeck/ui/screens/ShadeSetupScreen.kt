package com.solumcrabro.tiledeck.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solumcrabro.tiledeck.data.ScreenProfile
import com.solumcrabro.tiledeck.data.TileDeckState
import com.solumcrabro.tiledeck.data.TileItem
import com.solumcrabro.tiledeck.system.LiveSystemStates
import com.solumcrabro.tiledeck.ui.components.GlassCard
import com.solumcrabro.tiledeck.ui.components.TileIconBadge
import com.solumcrabro.tiledeck.ui.components.tileIconFor
import com.solumcrabro.tiledeck.ui.theme.HyperGreen
import com.solumcrabro.tiledeck.ui.theme.HyperTextSecondary

@Composable
fun ShadeSetupScreen(
    state: TileDeckState,
    selectedProfile: ScreenProfile,
    liveStates: LiveSystemStates,
    onSelectProfile: (ScreenProfile) -> Unit,
    onMoveTile: (Int, Int) -> Unit,
    onHideTile: (String) -> Unit,
    onShowTile: (String) -> Unit,
    onToggleSliders: (Boolean) -> Unit,
    onToggleCompact: (Boolean) -> Unit,
    onToggleSmartHub: (Boolean) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenAddTile: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreviewOverlay: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val layout = state.configFor(selectedProfile)
    val activeTiles = layout.activeTileIds.mapNotNull { state.tileById(it) }
    val hiddenTiles = layout.hiddenTileIds.mapNotNull { state.tileById(it) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Настройка шторки",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable { onPreviewOverlay() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Тест", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Segmented pill: Внутренний / Внешний
        item {
            ProfileSegmentedControl(
                selected = selectedProfile,
                onSelect = onSelectProfile
            )
        }

        // Live preview card
        item {
            if (selectedProfile == ScreenProfile.INNER) {
                GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                    Text(
                        text = "Родная шторка HyperOS",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "На внутреннем экране используются нативные плитки (Private DNS, Wi-Fi Direct, приложения) прямо в стандартной шторке HyperOS — оверлей здесь не мешает кнопке «Изменить».",
                        color = HyperTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                InnerShadePreviewCard(
                    activeTiles = activeTiles,
                    showSliders = layout.showSliders,
                    liveStates = liveStates,
                    accent = accent
                )
            } else {
                MixFlipCoverPreviewCard(
                    activeTiles = activeTiles,
                    showSliders = layout.showSliders,
                    compactMode = layout.compactMode,
                    avoidCutout = state.coverSettings.avoidCameraCutout,
                    tileShape = state.appearance.tileShape,
                    liveStates = liveStates,
                    accent = accent
                )
            }
        }

        // Cover screen toggles (matching screenshot 4)
        if (selectedProfile == ScreenProfile.COVER) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                    ToggleRow(
                        title = "Показывать слайдеры",
                        subtitle = "Регулировка яркости и громкости на внешнем экране",
                        checked = layout.showSliders,
                        onCheckedChange = onToggleSliders
                    )
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "Компактный режим",
                        subtitle = "Уменьшенные значки для большего числа плиток",
                        checked = layout.compactMode,
                        onCheckedChange = onToggleCompact
                    )
                }
            }
        }

        // Active tiles list with reorder & hide
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Активные плитки",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${activeTiles.size}/${state.tiles.size}",
                        color = HyperTextSecondary,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                activeTiles.forEachIndexed { index, tile ->
                    ActiveTileRow(
                        tile = tile,
                        accent = accent,
                        canMoveUp = index > 0,
                        canMoveDown = index < activeTiles.lastIndex,
                        onMoveUp = { onMoveTile(index, index - 1) },
                        onMoveDown = { onMoveTile(index, index + 1) },
                        onHide = { onHideTile(tile.id) }
                    )
                    if (index < activeTiles.lastIndex) {
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        // Categories & quick blocks card (on inner screen, matching screenshot 1)
        if (selectedProfile == ScreenProfile.INNER) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                    Text(
                        text = "Категории и блоки",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    NavigationRow(title = "Порядок разделов", onClick = onOpenCategories)
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Xiaomi Smart Hub",
                        subtitle = null,
                        checked = layout.showSmartHub,
                        onCheckedChange = onToggleSmartHub
                    )
                    Spacer(Modifier.height(10.dp))
                    NavigationRow(title = "Стиль индикаторов и плиток", onClick = onOpenSettings)
                }
            }
        }

        // Hidden elements
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                Text(
                    text = if (selectedProfile == ScreenProfile.COVER) {
                        "Скрытые на внешнем экране (${hiddenTiles.size})"
                    } else {
                        "Скрытые элементы (${hiddenTiles.size})"
                    },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                if (hiddenTiles.isEmpty()) {
                    Text("Все плитки активны", color = HyperTextSecondary, fontSize = 13.sp)
                } else if (selectedProfile == ScreenProfile.INNER) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        hiddenTiles.forEach { tile ->
                            HiddenTileChip(tile = tile, onAdd = { onShowTile(tile.id) })
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hiddenTiles.forEach { tile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .clickable { onShowTile(tile.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = tileIconFor(tile.actionType),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = tile.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Добавить",
                                    tint = accent
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom CTA "+ Добавить плитку"
        item {
            Button(
                onClick = onOpenAddTile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Добавить плитку", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ProfileSegmentedControl(
    selected: ScreenProfile,
    onSelect: (ScreenProfile) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .padding(4.dp)
    ) {
        SegmentTab(
            label = "Внутренний",
            selected = selected == ScreenProfile.INNER,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(ScreenProfile.INNER) }
        )
        SegmentTab(
            label = "Внешний",
            selected = selected == ScreenProfile.COVER,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(ScreenProfile.COVER) }
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF111827) else HyperTextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InnerShadePreviewCard(
    activeTiles: List<TileItem>,
    showSliders: Boolean,
    liveStates: LiveSystemStates,
    accent: Color
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Предпросмотр", color = HyperTextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Big HyperOS Wi-Fi card
            Box(
                modifier = Modifier
                    .weight(1.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text("Wi-Fi", color = Color(0xFF111827), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            if (liveStates.wifiEnabled) "Подключено" else "Выключено",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 2x2 circular quick tiles
            val previewTiles = activeTiles.drop(1).take(4)
            Column(
                modifier = Modifier.weight(1.25f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (row in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (col in 0..1) {
                            val tile = previewTiles.getOrNull(row * 2 + col)
                            val isActive = tile != null && (row == 0 && col == 0 || liveStates.isActive(tile.actionType))
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) Color.White else Color.White.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (tile != null) {
                                    Icon(
                                        imageVector = tileIconFor(tile.actionType),
                                        contentDescription = tile.title,
                                        tint = if (isActive) accent else Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Vertical volume & brightness pills
            if (showSliders) {
                VerticalSliderPreview(
                    fraction = liveStates.volumeFraction,
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    modifier = Modifier.weight(0.55f)
                )
                VerticalSliderPreview(
                    fraction = liveStates.brightnessFraction,
                    icon = Icons.Rounded.BrightnessHigh,
                    modifier = Modifier.weight(0.55f)
                )
            }
        }
    }
}

@Composable
private fun MixFlipCoverPreviewCard(
    activeTiles: List<TileItem>,
    showSliders: Boolean,
    compactMode: Boolean,
    avoidCutout: Boolean,
    tileShape: com.solumcrabro.tiledeck.data.TileShape,
    liveStates: LiveSystemStates,
    accent: Color
) {
    val tileCorner = when (tileShape) {
        com.solumcrabro.tiledeck.data.TileShape.CIRCLE -> CircleShape
        com.solumcrabro.tiledeck.data.TileShape.PILL -> RoundedCornerShape(16.dp)
        com.solumcrabro.tiledeck.data.TileShape.ROUNDED -> RoundedCornerShape(12.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Предпросмотр внешнего экрана (стиль HyperOS)", color = HyperTextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))

        // Square Xiaomi Mix Flip cover display bezel (70% left panel + 30% right widget & vertical dual cameras)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(0.95f)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1D2028), Color(0xFF14161C)))
                )
                .border(2.5.dp, Color(0xFF94A3B8).copy(alpha = 0.45f), RoundedCornerShape(32.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left active HyperOS cover panel area
                Column(
                    modifier = Modifier
                        .weight(if (avoidCutout) 0.72f else 1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // HyperOS horizontal pill sliders matching DeckOverlayController
                    if (showSliders) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalPillSliderPreview(
                                fraction = liveStates.brightnessFraction.coerceIn(0.25f, 1f),
                                icon = Icons.Rounded.BrightnessHigh,
                                modifier = Modifier.weight(1f)
                            )
                            HorizontalPillSliderPreview(
                                fraction = liveStates.volumeFraction.coerceIn(0.25f, 1f),
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    // 2 rows of 4 HyperOS circular tiles with labels below
                    val previewTiles = activeTiles.take(8)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0..1) {
                            val rowTiles = previewTiles.drop(row * 4).take(4)
                            if (rowTiles.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    rowTiles.forEachIndexed { col, tile ->
                                        val isActive = liveStates.isActive(tile.actionType) || (row == 0 && col < 2)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (compactMode) 34.dp else 38.dp)
                                                    .clip(tileCorner)
                                                    .background(
                                                        if (isActive) Color(0xFFF2F4F8) else Color(0xFF2C2F37)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = tileIconFor(tile.actionType),
                                                    contentDescription = tile.title,
                                                    tint = if (isActive) accent else Color(0xFFF2F4F8),
                                                    modifier = Modifier.size(if (compactMode) 16.dp else 18.dp)
                                                )
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = tile.title,
                                                color = Color(0xFFE6EBF2),
                                                fontSize = 8.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    repeat(4 - rowTiles.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Bottom pill handle centered in left panel
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                    }
                }

                // Right column: top mini-widget zone + bottom-right vertical dual cameras (Xiaomi Mix Flip)
                if (avoidCutout) {
                    Column(
                        modifier = Modifier
                            .weight(0.28f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "12:00",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CameraLensPreview()
                            Box(contentAlignment = Alignment.BottomCenter) {
                                CameraLensPreview()
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE2E8F0))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalPillSliderPreview(
    fraction: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF2C3038)),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0.3f, 1f))
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF0F3F8))
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF1C2028),
            modifier = Modifier
                .padding(start = 8.dp)
                .size(16.dp)
        )
    }
}

@Composable
private fun CoverWidePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun CameraLensPreview() {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(0xFF0A0D12))
            .border(2.dp, Color(0xFF475569), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(0xFF1E293B))
        )
    }
}

@Composable
private fun VerticalSliderPreview(
    fraction: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction.coerceIn(0.2f, 0.95f))
                .background(Color.White.copy(alpha = 0.92f))
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF1E293B),
            modifier = Modifier
                .padding(bottom = 10.dp)
                .size(18.dp)
        )
    }
}

@Composable
private fun ActiveTileRow(
    tile: TileItem,
    accent: Color,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onHide: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TileIconBadge(type = tile.actionType, accent = accent, size = 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tile.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tile.subtitle.isNotBlank()) {
                Text(
                    text = tile.subtitle,
                    color = HyperTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = "Вверх",
                tint = if (canMoveUp) Color.White else Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = "Вниз",
                tint = if (canMoveDown) Color.White else Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onHide, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Rounded.Remove,
                contentDescription = "Скрыть",
                tint = HyperTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HiddenTileChip(
    tile: TileItem,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .clickable { onAdd() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = tileIconFor(tile.actionType),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(tile.title, color = Color.White, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = HyperTextSecondary, fontSize = 12.sp)
            }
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
private fun NavigationRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = HyperTextSecondary
        )
    }
}
