package com.lumi.app.presentation.common

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import com.lumi.app.R
import com.lumi.app.presentation.theme.*

@Composable
fun MediaCard(
    title: String,
    posterUrl: String?,
    year: Int? = null,
    endYear: Int? = null,
    progress: Double? = null,
    isWatched: Boolean = false,
    modifier: Modifier = Modifier,
    testId: String? = null,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(12.dp)

    val targetScale = when {
        isPressed -> 0.97f
        isFocused -> 1.05f
        else -> 1f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card-scale",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
            }
            .then(
                if (testId != null) Modifier.semantics { contentDescription = testId }
                else Modifier
            )
            .focusable()
            .clickable(onClick = onClick)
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
            },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(
                    if (isFocused) Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = LumiFocusGlow,
                        spotColor = LumiFocusGlow,
                    ) else Modifier
                )
                .clip(shape)
                .border(
                    width = 1.dp,
                    color = if (isFocused) LumiCardBorderFocused else LumiCardBorder,
                    shape = shape,
                )
                .background(LumiSurfaceContainer, shape),
        ) {
            val context = LocalPlatformContext.current
            val imageRequest = remember(posterUrl, context) {
                posterUrl?.let {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(Size(300, 450))
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
            }
            LumiImage(
                model = imageRequest,
                contentDescription = title,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )

            if (isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                        .background(LumiSuccess, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            if (progress != null && progress > 0) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        LumiBackground.copy(alpha = 0.8f),
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(LumiProgressTrack),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress.toFloat().coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(LumiProgressFilled),
                        )
                    }
                }
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = if (isFocused) LumiOnSurface else LumiOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = if (year != null && endYear != null && endYear != year) "$year - $endYear"
                   else year?.toString() ?: "\u00A0",
            style = MaterialTheme.typography.labelSmall,
            color = if (year != null) LumiOnSurfaceVariant else Color.Transparent,
        )
    }
}

@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumiBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator(
                color = LumiPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(R.string.loading),
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}

@Composable
fun ErrorScreen(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumiBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 480.dp).padding(horizontal = 48.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(LumiError.copy(alpha = 0.12f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiError,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = LumiOnSurfaceVariant,
                modifier = Modifier.widthIn(max = 360.dp),
            )

            if (onRetry != null) {
                Spacer(modifier = Modifier.height(8.dp))

                var retryFocused by remember { mutableStateOf(false) }

                Text(
                    text = stringResource(R.string.retry),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (retryFocused) LumiPrimary else LumiOnSurfaceVariant,
                    modifier = Modifier
                        .background(
                            if (retryFocused) LumiPrimary.copy(alpha = 0.1f) else Color.Transparent,
                            RoundedCornerShape(8.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = if (retryFocused) LumiPrimary.copy(alpha = 0.3f) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .onFocusChanged { retryFocused = it.isFocused }
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                 keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                onRetry()
                                true
                            } else false
                        }
                        .focusable()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvScrollOptimized(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState? = null,
    enableRowLevelScroll: Boolean = true,
    content: @Composable (gridModifier: Modifier) -> Unit,
) {
    val isHorizontalNav = remember { mutableStateOf(false) }
    val lastVerticalDirection = remember { mutableIntStateOf(1) }

    val noJitterSpec = remember(enableRowLevelScroll) {
        object : BringIntoViewSpec {
            override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float> =
                spring(
                    stiffness = 3000f,
                    dampingRatio = 1f,
                    visibilityThreshold = 0.5f,
                )

            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float {
                if (isHorizontalNav.value) return 0f

                //
                //
                //
                if (enableRowLevelScroll && size > 0f) {
                    val isDown = lastVerticalDirection.intValue >= 0
                    val margin = containerSize * 0.10f

                    val target = if (isDown) {
                        margin
                    } else {
                        containerSize - size - margin
                    }

                    return offset - target
                }

                val trailingEdge = offset + size
                return when {
                    offset >= 0 && trailingEdge <= containerSize -> 0f
                    offset < 0 && size <= containerSize -> offset
                    abs(offset) < abs(trailingEdge - containerSize) -> offset
                    else -> trailingEdge - containerSize
                }
            }
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides noJitterSpec) {
        content(
            Modifier.onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            isHorizontalNav.value = true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            isHorizontalNav.value = false
                            lastVerticalDirection.intValue = -1
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            isHorizontalNav.value = false
                            lastVerticalDirection.intValue = 1
                        }
                    }
                }
                false
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvHorizontalScrollContainer(content: @Composable () -> Unit) {
    val horizontalSpec = remember {
        object : BringIntoViewSpec {
            override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float> =
                spring(
                    stiffness = 3000f,
                    dampingRatio = 1f,
                    visibilityThreshold = 0.5f,
                )

            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float {
                val trailingEdge = offset + size
                return when {
                    offset >= 0f && trailingEdge <= containerSize -> 0f
                    offset < 0f && size <= containerSize -> offset
                    abs(offset) < abs(trailingEdge - containerSize) -> offset
                    else -> trailingEdge - containerSize
                }
            }
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalSpec) {
        content()
    }
}
