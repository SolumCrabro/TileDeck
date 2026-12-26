package com.solumcrabro.tiledeck.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.solumcrabro.tiledeck.data.AccentPalette

val HyperBgTop = Color(0xFF1E2430)
val HyperBgMid = Color(0xFF141821)
val HyperBgBottom = Color(0xFF0D1017)
val HyperGlassFill = Color(0x26FFFFFF)
val HyperGlassBorder = Color(0x2EFFFFFF)
val HyperTextSecondary = Color(0xFFAAB4C8)
val HyperGreen = Color(0xFF22C55E)
val HyperAmber = Color(0xFFF59E0B)
val HyperRed = Color(0xFFEF4444)

@Composable
fun TileDeckTheme(
    accentPalette: AccentPalette = AccentPalette.HYPER_BLUE,
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val primary = Color(accentPalette.primaryHex)
    val secondary = Color(accentPalette.secondaryHex)

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            secondary = secondary,
            background = HyperBgBottom,
            surface = HyperBgMid,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            secondary = secondary,
            background = Color(0xFFF2F5FA),
            surface = Color.White,
            onPrimary = Color.White,
            onBackground = Color(0xFF111827),
            onSurface = Color(0xFF111827)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
