package com.lumi.app.presentation.posterwall

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiPrimary
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon

@Composable
fun PosterWallScreen(
    onNavigateBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    viewModel: PosterWallViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading && state.displayedItems.isEmpty() -> LoadingScreen()
        state.errorMessage != null && state.displayedItems.isEmpty() -> {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadMedia,
            )
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LumiBackground)
                    .semantics { contentDescription = "Poster Wall" },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.poster_wall_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = LumiOnSurface,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(modifier = Modifier.width(24.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PosterFilter.entries) { filter ->
                            val label = when (filter) {
                                PosterFilter.ALL -> stringResource(R.string.filter_all)
                                PosterFilter.MOVIES -> stringResource(R.string.filter_movies)
                                PosterFilter.TV_SHOWS -> stringResource(R.string.filter_tv_shows)
                            }
                            FilterChip(
                                label = label,
                                isSelected = state.currentFilter == filter,
                                onClick = { viewModel.setFilter(filter) },
                            )
                        }
                    }
                }

                val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                TvScrollOptimized(gridState) { gridModifier ->
                    LazyVerticalGrid(
                        columns = ResponsiveGrid.posterWallColumns,
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = gridModifier.fillMaxSize(),
                    ) {
                        items(
                            items = state.displayedItems,
                            key = { it.id },
                        ) { item ->
                            PosterCard(
                                item = item,
                                posterUrl = viewModel.getPosterUrl(item),
                                onClick = { onItemClick(item.type, item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "poster-filter-chip-scale",
    )

    val bgColor = when {
        isSelected && isFocused -> SidebarActiveIcon.copy(alpha = 0.3f)
        isSelected -> SidebarActiveIcon.copy(alpha = 0.2f)
        isFocused -> LumiSurfaceHigh
        else -> LumiSurfaceVariant
    }
    val textColor = when {
        isSelected -> SidebarActiveIcon
        isFocused -> LumiOnSurface
        else -> LumiOnSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor, RoundedCornerShape(16.dp))
            .then(
                if (isFocused) Modifier.border(2.dp, LumiPrimary, RoundedCornerShape(16.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "poster_wall_filter_${label.hashCode()}" }
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) { onClick(); true } else false
            }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            fontWeight = if (isSelected || isFocused) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun PosterCard(
    item: MediaItemDto,
    posterUrl: String?,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "poster-card-scale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(4.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(4.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) { onClick(); true } else false
            },
    ) {
        LumiImage(
            model = posterUrl,
            contentDescription = item.title,
            placeholderKind = LumiImagePlaceholderKind.POSTER,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            backgroundColor = LumiSurfaceVariant,
        )

        if (isFocused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                LumiBackground.copy(alpha = 0.85f),
                            ),
                            startY = 200f,
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                )
                item.year?.let { year ->
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
