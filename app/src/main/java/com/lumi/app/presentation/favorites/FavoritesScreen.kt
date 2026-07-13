package com.lumi.app.presentation.favorites

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.FavoriteMediaItemDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun FavoritesScreen(
    onNavigateBack: () -> Unit,
    onItemClick: (String, String) -> Unit, // (type, id)
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    val isCompact = LocalConfiguration.current.screenWidthDp < 600
    val hPadding = if (isCompact) 16.dp else 48.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "Favorites" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPadding, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.favorites),
                style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
            )
        }

        if (isCompact) {
            ScrollableTabRow(
                selectedTabIndex = state.selectedTab.ordinal,
                containerColor = LumiSurface,
                contentColor = LumiPrimary,
                edgePadding = hPadding,
            ) {
                FavoriteTab.entries.forEach { tab ->
                    val label = when (tab) {
                        FavoriteTab.ALL -> stringResource(R.string.all_content)
                        FavoriteTab.MOVIES -> stringResource(R.string.movies)
                        FavoriteTab.TV_SHOWS -> stringResource(R.string.tv_shows)
                        FavoriteTab.LIVE_TV -> stringResource(R.string.live_tv)
                    }
                    val count = when (tab) {
                        FavoriteTab.ALL -> state.movies.size + state.tvShows.size + state.liveTvChannels.size
                        FavoriteTab.MOVIES -> state.movies.size
                        FavoriteTab.TV_SHOWS -> state.tvShows.size
                        FavoriteTab.LIVE_TV -> state.liveTvChannels.size
                    }
                    Tab(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text("$label ($count)", maxLines = 1) },
                        selectedContentColor = LumiPrimary,
                        unselectedContentColor = LumiOnSurfaceVariant,
                    )
                }
            }
        } else {
        TabRow(
            selectedTabIndex = state.selectedTab.ordinal,
            containerColor = LumiSurface,
            contentColor = LumiPrimary,
            modifier = Modifier.padding(horizontal = hPadding),
        ) {
            FavoriteTab.entries.forEach { tab ->
                val label = when (tab) {
                    FavoriteTab.ALL -> stringResource(R.string.all_content)
                    FavoriteTab.MOVIES -> stringResource(R.string.movies)
                    FavoriteTab.TV_SHOWS -> stringResource(R.string.tv_shows)
                    FavoriteTab.LIVE_TV -> stringResource(R.string.live_tv)
                }
                val count = when (tab) {
                    FavoriteTab.ALL -> state.movies.size + state.tvShows.size + state.liveTvChannels.size
                    FavoriteTab.MOVIES -> state.movies.size
                    FavoriteTab.TV_SHOWS -> state.tvShows.size
                    FavoriteTab.LIVE_TV -> state.liveTvChannels.size
                }

                Tab(
                    selected = state.selectedTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    text = {
                        Text("$label ($count)")
                    },
                    selectedContentColor = LumiPrimary,
                    unselectedContentColor = LumiOnSurfaceVariant,
                )
            }
        }
        } // end else (TabRow for tablet)

        Spacer(modifier = Modifier.height(16.dp))

        when {
            state.isLoading -> LoadingScreen()
            state.errorMessage != null -> ErrorScreen(
                message = state.errorMessage!!,
                onRetry = viewModel::loadFavorites,
            )
            else -> {
                val items = when (state.selectedTab) {
                    FavoriteTab.ALL -> state.movies + state.tvShows
                    FavoriteTab.MOVIES -> state.movies
                    FavoriteTab.TV_SHOWS -> state.tvShows
                    FavoriteTab.LIVE_TV -> emptyList()
                }

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = LumiOnSurfaceVariant,
                                modifier = Modifier.size(64.dp),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.empty_list),
                                style = MaterialTheme.typography.titleMedium,
                                color = LumiOnSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    val hPad = ResponsiveGrid.horizontalPadding
                    TvScrollOptimized(gridState) { gridModifier ->
                        LazyVerticalGrid(
                            columns = ResponsiveGrid.posterColumns,
                            state = gridState,
                            contentPadding = PaddingValues(start = hPad, end = hPad, top = 8.dp, bottom = 200.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = gridModifier.fillMaxSize(),
                        ) {
                            items(items, key = { it.id }) { item ->
                                FavoriteMediaCard(
                                    item = item,
                                    posterUrl = viewModel.getPosterUrl(item),
                                    onClick = { onItemClick(item.type ?: "MOVIE", item.id) },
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
private fun FavoriteMediaCard(
    item: FavoriteMediaItemDto,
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
        label = "favorite-card-scale",
    )
    val shape = RoundedCornerShape(8.dp)
    val borderColor = if (isFocused) LumiCardBorderFocused else Color.Transparent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "favorite_item_${item.title}" }
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick()
                    true
                } else false
            },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .border(
                    width = if (isFocused) 3.dp else 0.dp,
                    color = borderColor,
                    shape = shape,
                )
                .background(LumiSurfaceVariant, shape),
        ) {
            LumiImage(
                model = posterUrl,
                contentDescription = item.title,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isFocused) LumiOnSurface else LumiOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.year?.let {
            Text(
                text = it.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}
