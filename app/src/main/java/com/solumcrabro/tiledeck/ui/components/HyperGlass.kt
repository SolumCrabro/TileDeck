package com.solumcrabro.tiledeck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solumcrabro.tiledeck.data.AccentPalette
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.ui.theme.HyperBgBottom
import com.solumcrabro.tiledeck.ui.theme.HyperBgMid
import com.solumcrabro.tiledeck.ui.theme.HyperBgTop
import com.solumcrabro.tiledeck.ui.theme.HyperGlassBorder

@Composable
fun HyperBackground(
    accentPalette: AccentPalette,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = Color(accentPalette.primaryHex)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(HyperBgTop, HyperBgMid, HyperBgBottom))
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(240f, 180f),
                    radius = 700f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x336C5CE7), Color.Transparent),
                    center = Offset(900f, 1500f),
                    radius = 850f
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    opacity: Float = 0.90f,
    content: @Composable ColumnScope.() -> Unit
) {
    val fillAlpha = (0.10f + (1f - opacity) * 0.08f).coerceIn(0.08f, 0.20f)
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = fillAlpha))
            .border(1.dp, HyperGlassBorder, shape)
            .padding(16.dp),
        content = content
    )
}

fun tileIconFor(type: TileActionType): ImageVector = when (type) {
    TileActionType.WIFI -> Icons.Rounded.Wifi
    TileActionType.MOBILE_DATA -> Icons.Rounded.SwapVert
    TileActionType.BLUETOOTH -> Icons.Rounded.Bluetooth
    TileActionType.HOTSPOT -> Icons.Rounded.WifiTethering
    TileActionType.PRIVATE_DNS -> Icons.Rounded.Dns
    TileActionType.WIFI_DIRECT -> Icons.Rounded.WifiTethering
    TileActionType.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    TileActionType.AIRPLANE -> Icons.Rounded.AirplanemodeActive
    TileActionType.NFC -> Icons.Rounded.Nfc
    TileActionType.AUTO_BRIGHTNESS -> Icons.Rounded.BrightnessAuto
    TileActionType.BRIGHTNESS_CYCLE -> Icons.Rounded.BrightnessHigh
    TileActionType.SOUND_MODE -> Icons.Rounded.NotificationsOff
    TileActionType.VIBRATE -> Icons.Rounded.Vibration
    TileActionType.MEDIA_PLAYER -> Icons.Rounded.PlayArrow
    TileActionType.SCREENSHOT -> Icons.Rounded.ContentCut
    TileActionType.SCREEN_RECORD -> Icons.Rounded.Videocam
    TileActionType.READING_MODE -> Icons.Rounded.RemoveRedEye
    TileActionType.BATTERY_SAVER -> Icons.Rounded.BatteryChargingFull
    TileActionType.AUTO_ROTATE -> Icons.Rounded.ScreenRotation
    TileActionType.APP_LAUNCH -> Icons.Rounded.Apps
}

fun tileTintFor(type: TileActionType, accent: Color): Color = when (type) {
    TileActionType.WIFI -> Color(0xFF2979FF)
    TileActionType.MOBILE_DATA -> Color(0xFF22C55E)
    TileActionType.BLUETOOTH -> Color(0xFF3B82F6)
    TileActionType.PRIVATE_DNS -> Color(0xFF8B5CF6)
    TileActionType.WIFI_DIRECT -> Color(0xFF06B6D4)
    TileActionType.HOTSPOT -> accent
    TileActionType.NFC -> Color(0xFF38BDF8)
    TileActionType.BATTERY_SAVER -> Color(0xFF10B981)
    TileActionType.AUTO_BRIGHTNESS -> Color(0xFFF59E0B)
    else -> Color(0xFF334155)
}

@Composable
fun TileIconBadge(
    type: TileActionType,
    accent: Color,
    active: Boolean = true,
    size: Dp = 36.dp
) {
    val bg = if (active) tileTintFor(type, accent) else Color.White.copy(alpha = 0.14f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = tileIconFor(type),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}
