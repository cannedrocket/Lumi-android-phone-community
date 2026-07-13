package com.lumi.app.presentation.theme

import android.view.KeyEvent
import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp


fun Modifier.tvFocusable(
    onClick: () -> Unit,
    focusScale: Float = 1.05f,
    cornerRadius: Dp = 12.dp,
    shadowElevation: Dp = 12.dp,
    shadowColor: Color = LumiFocusGlow,
    onFocusChanged: ((Boolean) -> Unit)? = null,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    val targetScale = when {
        isPressed -> 0.97f
        isFocused -> focusScale
        else -> 1f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "focus-scale",
    )

    val animatedShadowAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "shadow-alpha",
    )

    val shape = RoundedCornerShape(cornerRadius)

    this
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
        .then(
            if (animatedShadowAlpha > 0.01f) {
                Modifier.shadow(
                    elevation = shadowElevation * animatedShadowAlpha,
                    shape = shape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
            } else Modifier
        )
        .border(
            width = 1.dp,
            color = if (isFocused) LumiCardBorderFocused else LumiCardBorder,
            shape = shape,
        )
        .onFocusChanged { state ->
            isFocused = state.isFocused
            onFocusChanged?.invoke(state.isFocused)
        }
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
            when {
                keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) -> {
                    isPressed = true
                    onClick()
                    true
                }
                keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) -> {
                    isPressed = false
                    true
                }
                else -> false
            }
        }
}

fun Modifier.focusScale(
    isFocused: Boolean,
    focusScale: Float = 1.05f,
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "focus-scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
