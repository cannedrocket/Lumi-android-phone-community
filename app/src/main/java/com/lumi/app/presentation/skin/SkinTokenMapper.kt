package com.lumi.app.presentation.skin

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiError
import com.lumi.app.presentation.theme.LumiOnPrimary
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiPrimary
import com.lumi.app.presentation.theme.LumiPrimaryDark
import com.lumi.app.presentation.theme.LumiPrimaryLight
import com.lumi.app.presentation.theme.LumiSurface
import com.lumi.app.presentation.theme.LumiSurfaceContainer
import com.lumi.app.presentation.theme.LumiSurfaceVariant

object SkinTokenMapper {
    fun colorScheme(tokens: SkinTokens): ColorScheme = darkColorScheme(
        primary = tokens.color.accent.toComposeColor(LumiPrimary),
        onPrimary = LumiOnPrimary,
        primaryContainer = LumiPrimaryDark,
        onPrimaryContainer = LumiOnPrimary,
        secondary = LumiPrimaryLight,
        onSecondary = LumiOnPrimary,
        background = tokens.color.background.toComposeColor(LumiBackground),
        onBackground = tokens.color.textPrimary.toComposeColor(LumiOnSurface),
        surface = tokens.color.surface.toComposeColor(LumiSurface),
        onSurface = tokens.color.textPrimary.toComposeColor(LumiOnSurface),
        surfaceVariant = tokens.color.elevatedSurface.toComposeColor(LumiSurfaceVariant),
        onSurfaceVariant = tokens.color.textSecondary.toComposeColor(LumiOnSurfaceVariant),
        error = tokens.color.danger.toComposeColor(LumiError),
        onError = LumiOnPrimary,
        outline = LumiSurfaceContainer,
    )

    fun shapes(tokens: SkinTokens): Shapes = Shapes(
        extraSmall = RoundedCornerShape(tokens.radius.button.dp),
        small = RoundedCornerShape(tokens.radius.card.dp),
        medium = RoundedCornerShape(tokens.radius.sheet.dp),
        large = RoundedCornerShape((tokens.radius.sheet + 4).coerceAtMost(64).dp),
        extraLarge = RoundedCornerShape((tokens.radius.sheet + 8).coerceAtMost(64).dp),
    )

    fun focusScale(tokens: SkinTokens): Float = tokens.motion.focusScale.coerceIn(1.0f, 1.2f)
}

fun String.toComposeColor(fallback: Color): Color {
    val normalized = removePrefix("#")
    if (normalized.length != 6) return fallback
    val rgb = normalized.toLongOrNull(radix = 16) ?: return fallback
    return Color(0xFF000000L or rgb)
}
