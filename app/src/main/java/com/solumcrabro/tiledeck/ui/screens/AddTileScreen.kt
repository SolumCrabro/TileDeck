package com.solumcrabro.tiledeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solumcrabro.tiledeck.data.ScreenProfile
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.data.TileDeckState
import com.solumcrabro.tiledeck.system.InstalledAppInfo
import com.solumcrabro.tiledeck.tiles.NativeTileRegistry
import com.solumcrabro.tiledeck.tiles.NativeTileSpec
import com.solumcrabro.tiledeck.ui.components.GlassCard
import com.solumcrabro.tiledeck.ui.components.TileIconBadge
import com.solumcrabro.tiledeck.ui.theme.HyperGreen
import com.solumcrabro.tiledeck.ui.theme.HyperTextSecondary

@Composable
fun AddTileScreen(
    state: TileDeckState,
    selectedProfile: ScreenProfile,
    installedApps: List<InstalledAppInfo>,
    onShowTile: (String) -> Unit,
    onAddAppTile: (InstalledAppInfo) -> Unit,
    onRequestAddNativeTile: (NativeTileSpec) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary
    val activeIds = state.configFor(selectedProfile).activeTileIds.toSet()

    val systemTiles = remember(state.tiles, query) {
        state.tiles
            .filter { it.actionType != TileActionType.APP_LAUNCH }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
    }
    val nativeSpecs = remember(query) {
        NativeTileRegistry.allSpecs
            .filter { it.appSlot == null }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
    }
    val filteredApps = remember(installedApps, query) {
        installedApps
            .filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
            .take(40)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Добавить плитку",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (selectedProfile == ScreenProfile.COVER) {
                    "Профиль: Внешний экран Mix Flip"
                } else {
                    "Профиль: Внутренний экран"
                },
                color = HyperTextSecondary,
                fontSize = 13.sp
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Поиск действий и приложений...", color = HyperTextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = HyperTextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Native HyperOS System Shade tiles (Private DNS, Wi-Fi Direct, etc.)
        if (nativeSpecs.isNotEmpty()) {
            item {
                Text(
                    text = "В СИСТЕМНУЮ ШТОРКУ HYPEROS (НАТИВНЫЕ)",
                    color = HyperTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), opacity = state.appearance.glassOpacity) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        nativeSpecs.forEach { spec ->
                            val enabled = spec.id in state.enabledNativeTileIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spec.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(spec.description, color = HyperTextSecondary, fontSize = 11.sp)
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (enabled) HyperGreen.copy(alpha = 0.22f) else accent.copy(alpha = 0.25f))
                                        .border(
                                            1.dp,
                                            if (enabled) HyperGreen.copy(alpha = 0.6f) else accent.copy(alpha = 0.6f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onRequestAddNativeTile(spec) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (enabled) "В шторку ✓" else "+ В шторку",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // System tiles 2-column grid (matching screenshot 2)
        item {
            Text(
                text = "СИСТЕМНЫЕ",
                color = HyperTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                systemTiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { tile ->
                            val isAdded = tile.id in activeIds
                            TileAddPill(
                                title = tile.title,
                                added = isAdded,
                                accent = accent,
                                icon = { TileIconBadge(type = tile.actionType, accent = accent, size = 34.dp) },
                                onClick = { onShowTile(tile.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Installed apps 2-column grid
        item {
            Text(
                text = "ЗАПУСК ПРИЛОЖЕНИЙ",
                color = HyperTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        item {
            if (filteredApps.isEmpty()) {
                Text("Приложения не найдены", color = HyperTextSecondary, fontSize = 13.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredApps.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { app ->
                                val tileId = "tile_app_${app.packageName.replace('.', '_')}"
                                val isAdded = tileId in activeIds
                                TileAddPill(
                                    title = app.label,
                                    added = isAdded,
                                    accent = accent,
                                    icon = {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Apps,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = { onAddAppTile(app) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun TileAddPill(
    title: String,
    added: Boolean,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(
                1.dp,
                if (added) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                RoundedCornerShape(22.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .border(1.5.dp, if (added) HyperGreen else accent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (added) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                tint = if (added) HyperGreen else accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
