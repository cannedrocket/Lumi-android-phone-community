package com.lumi.app.presentation.browse

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import com.lumi.app.R
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.data.remote.dto.MediaLibraryDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.FilterPanel
import com.lumi.app.presentation.common.FilterState
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.MediaCard
import com.lumi.app.presentation.common.MediaType
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

// ============================================================
// ============================================================

@Composable
fun MoviesScreen(
    onNavigateBack: () -> Unit,
    onMovieClick: (String) -> Unit,
    onNavigateToCollections: () -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    viewModel: MoviesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    MediaGridScreen(
        title = stringResource(R.string.movies),
        state = state,
        mediaType = MediaType.MOVIE,
        onNavigateBack = onNavigateBack,
        onItemClick = onMovieClick,
        onLoadMore = viewModel::loadMore,
        onRetry = viewModel::refresh,
        getPosterUrl = viewModel::getPosterUrl,
        getFanartUrl = viewModel::getFanartUrl,
        showResolutionFilter = true,
        onSelectLibrary = viewModel::selectLibrary,
        onSearchClick = onSearchClick,
        onSettingsClick = onSettingsClick,
        navItems = buildList {
            add(NavItem(stringResource(R.string.collections), onNavigateToCollections))
            add(NavItem(stringResource(R.string.favorites), onNavigateToFavorites))
        },
        onApplyFilters = { filterState ->
            viewModel.updateFilters(
                genre = filterState.genre,
                decade = filterState.decade,
                region = filterState.region,
                watchStatus = filterState.watchStatus,
                resolution = filterState.resolution,
                audioLanguage = filterState.audioLanguage,
                subtitleLanguage = filterState.subtitleLanguage,
            )
            viewModel.updateSort(filterState.sortBy, filterState.sortOrder)
        },
        onClearFilters = viewModel::clearFilters,
    )
}

// ============================================================
// ============================================================

@Composable
fun TvShowsScreen(
    onNavigateBack: () -> Unit,
    onTvShowClick: (String) -> Unit,
    onNavigateToFavorites: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    viewModel: TvShowsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    MediaGridScreen(
        title = stringResource(R.string.tv_shows),
        state = state,
        mediaType = MediaType.TV_SHOW,
        onNavigateBack = onNavigateBack,
        onItemClick = onTvShowClick,
        onLoadMore = viewModel::loadMore,
        onRetry = viewModel::refresh,
        getPosterUrl = viewModel::getPosterUrl,
        getFanartUrl = viewModel::getFanartUrl,
        showResolutionFilter = false,
        onSelectLibrary = viewModel::selectLibrary,
        onSearchClick = onSearchClick,
        onSettingsClick = onSettingsClick,
        navItems = buildList {
            add(NavItem(stringResource(R.string.favorites), onNavigateToFavorites))
        },
        onApplyFilters = { filterState ->
            viewModel.updateFilters(
                genre = filterState.genre,
                decade = filterState.decade,
                region = filterState.region,
                watchStatus = filterState.watchStatus,
                audioLanguage = filterState.audioLanguage,
                subtitleLanguage = filterState.subtitleLanguage,
            )
            viewModel.updateSort(filterState.sortBy, filterState.sortOrder)
        },
        onClearFilters = viewModel::clearFilters,
    )
}

private data class NavItem(
    val label: String,
    val onClick: () -> Unit,
)

// ============================================================
// ============================================================

@Composable
private fun MediaGridScreen(
    title: String,
    state: MediaListState,
    mediaType: MediaType,
    onNavigateBack: () -> Unit,
    onItemClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    getPosterUrl: (MediaItemDto) -> String?,
    getFanartUrl: (MediaItemDto) -> String?,
    showResolutionFilter: Boolean,
    onSelectLibrary: (String?) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    navItems: List<NavItem> = emptyList(),
    onApplyFilters: (FilterState) -> Unit = {},
    onClearFilters: () -> Unit = {},
) {
    val gridState = rememberLazyGridState()
    var showFilterPanel by remember { mutableStateOf(false) }
    val isPhoneLayout = ResponsiveGrid.isCompactWidth
    
    var currentFilterState by remember {
        mutableStateOf(FilterState(
            sortBy = state.sortBy,
            sortOrder = state.sortOrder,
            genre = state.genre,
            decade = state.decade,
            region = state.region,
            watchStatus = state.watchStatus,
            resolution = state.resolution,
            audioLanguage = state.audioLanguage,
            subtitleLanguage = state.subtitleLanguage,
        ))
    }
    
    LaunchedEffect(state) {
        currentFilterState = FilterState(
            sortBy = state.sortBy,
            sortOrder = state.sortOrder,
            genre = state.genre,
            decade = state.decade,
            region = state.region,
            watchStatus = state.watchStatus,
            resolution = state.resolution,
            audioLanguage = state.audioLanguage,
            subtitleLanguage = state.subtitleLanguage,
        )
    }

    val isLoadingMore by rememberUpdatedState(state.isLoadingMore)
    val hasMore by rememberUpdatedState(state.hasMore)

    LaunchedEffect(Unit) {
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = gridState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 8
        }.collect { shouldLoad ->
            if (shouldLoad && !isLoadingMore && hasMore) {
                onLoadMore()
            }
        }
    }

    BackHandler(enabled = showFilterPanel) {
        showFilterPanel = false
    }

    var focusedFanartUrl by remember { mutableStateOf<String?>(null) }
    var displayedFanartUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.items) {
        if (state.items.isNotEmpty() && focusedFanartUrl == null) {
            val url = getFanartUrl(state.items.first())
            focusedFanartUrl = url
            displayedFanartUrl = url
        }
    }

    LaunchedEffect(focusedFanartUrl) {
        if (focusedFanartUrl != displayedFanartUrl) {
            kotlinx.coroutines.delay(300)
            displayedFanartUrl = focusedFanartUrl
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = displayedFanartUrl,
            animationSpec = tween(durationMillis = 600),
            label = "fanart-crossfade",
        ) { fanartUrl ->
            if (fanartUrl != null) {
                val context = LocalPlatformContext.current
                val fanartRequest = remember(fanartUrl) {
                    ImageRequest.Builder(context)
                        .data(fanartUrl)
                        .size(Size(1280, 720))
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    LumiImage(
                        model = fanartRequest,
                        contentDescription = null,
                        placeholderKind = LumiImagePlaceholderKind.BACKDROP,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        backgroundColor = LumiBackground,
                        iconSize = 72.dp,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        LumiBackground.copy(alpha = 0.95f),
                                        LumiBackground.copy(alpha = 0.7f),
                                        LumiBackground.copy(alpha = 0.4f),
                                    ),
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        LumiBackground.copy(alpha = 0.6f),
                                        LumiBackground,
                                    ),
                                    startY = 300f,
                                )
                            )
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().background(LumiBackground))
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopNavTabRow(
                libraries = state.libraries,
                selectedLibraryId = state.selectedLibraryId,
                onSelectLibrary = onSelectLibrary,
                navItems = navItems,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            TopNavIconButton(
                icon = Icons.Default.Search,
                contentDescription = stringResource(R.string.search),
                onClick = onSearchClick,
            )
            Spacer(modifier = Modifier.width(8.dp))
            TopNavIconButton(
                icon = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings),
                onClick = onSettingsClick,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
            )
            Spacer(modifier = Modifier.weight(1f))
            var filterFocused by remember { mutableStateOf(false) }
            val filterAnimatedScale by animateFloatAsState(
                targetValue = if (filterFocused) 1.15f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "browse-filter-scale",
            )
            val filterBgColor = when {
                filterFocused -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.2f)
                showFilterPanel -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            val filterBorderColor = when {
                filterFocused -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f)
                showFilterPanel -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            val filterIconTint = when {
                filterFocused -> LumiOnSurface
                hasActiveFilters(state) -> LumiPrimary
                showFilterPanel -> LumiOnSurface
                else -> LumiOnSurface.copy(alpha = 0.7f)
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .onFocusChanged { filterFocused = it.isFocused }
                    .focusable()
                    .graphicsLayer { scaleX = filterAnimatedScale; scaleY = filterAnimatedScale }
                    .clip(CircleShape)
                    .background(filterBgColor)
                    .border(width = 1.dp, color = filterBorderColor, shape = CircleShape)
                    .onPreviewKeyEvent {
                        if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER && it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                            showFilterPanel = !showFilterPanel
                            true
                        } else false
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.filter),
                    tint = filterIconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        FilterPanel(
            isVisible = showFilterPanel,
            currentState = currentFilterState,
            mediaType = mediaType,
            showResolutionFilter = showResolutionFilter,
            showLanguageFilters = true,
            onFilterChange = { newState ->
                currentFilterState = newState
                onApplyFilters(newState)
            },
            onClearAll = {
                onClearFilters()
            },
        )

        val content: @Composable () -> Unit = {
            when {
                state.isLoading && state.items.isEmpty() -> LoadingScreen()
                state.errorMessage != null && state.items.isEmpty() -> ErrorScreen(
                    message = state.errorMessage!!,
                    onRetry = onRetry,
                )
                state.items.isEmpty() -> EmptyContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                )
                else -> {
                    TvScrollOptimized(gridState) { gridModifier ->
                        val hPad = ResponsiveGrid.horizontalPadding
                        LazyVerticalGrid(
                            columns = ResponsiveGrid.posterColumns,
                            state = gridState,
                            modifier = Modifier.fillMaxSize().then(gridModifier),
                            contentPadding = PaddingValues(start = hPad, end = hPad, top = 8.dp, bottom = 200.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = state.items,
                                key = { it.id },
                                contentType = { "media_card" },
                            ) { item ->
                                val fanartUrl = remember(item.id) { getFanartUrl(item) }
                                val posterUrl = remember(item.id) { getPosterUrl(item) }
                                MediaCard(
                                    title = item.title,
                                    posterUrl = posterUrl,
                                    year = item.year,
                                    endYear = item.endYear,
                                    progress = item.watchProgress,
                                    isWatched = item.isWatched == true,
                                    testId = "media_card_${item.id}",
                                    onFocused = { focusedFanartUrl = fanartUrl },
                                    onClick = { onItemClick(item.id) },
                                )
                            }

                            if (state.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = LumiPrimary,
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isPhoneLayout) {
            @OptIn(ExperimentalMaterial3Api::class)
            PullToRefreshBox(
                isRefreshing = state.isLoading && !state.isLoadingMore,
                onRefresh = onRetry,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                content()
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                content()
            }
        }
    }
    } // Box
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "empty_state" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.empty_list),
            style = MaterialTheme.typography.bodyLarge,
            color = LumiOnSurfaceVariant,
            modifier = Modifier.semantics { contentDescription = "empty_message" },
        )
    }
}

private fun hasActiveFilters(state: MediaListState): Boolean {
    return state.genre != null || state.decade != null || state.region != null ||
            state.watchStatus != null || state.resolution != null ||
            state.audioLanguage != null || state.subtitleLanguage != null
}

// ============================================================
// ============================================================

@Composable
private fun TopNavTabRow(
    libraries: List<MediaLibraryDto>,
    selectedLibraryId: String?,
    onSelectLibrary: (String?) -> Unit,
    navItems: List<NavItem>,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        item {
            TopNavTextTab(
                label = stringResource(R.string.all_libraries),
                isSelected = selectedLibraryId == null,
                onClick = { onSelectLibrary(null) },
            )
        }
        items(
            items = libraries,
            key = { it.id },
        ) { library ->
            TopNavTextTab(
                label = library.name,
                isSelected = selectedLibraryId == library.id,
                onClick = { onSelectLibrary(library.id) },
            )
        }

        if (navItems.isNotEmpty()) {
            item {
                Text(
                    text = "|",
                    color = LumiOnSurface.copy(alpha = 0.2f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            items(navItems.size) { index ->
                val item = navItems[index]
                TopNavTextTab(
                    label = item.label,
                    isSelected = false,
                    onClick = item.onClick,
                )
            }
        }
    }
}

@Composable
private fun TopNavTextTab(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "topnav-tab-scale",
    )

    val textColor = when {
        isSelected -> LumiOnSurface
        isFocused -> LumiOnSurface
        else -> LumiOnSurface.copy(alpha = 0.6f)
    }

    val bgColor = when {
        isSelected && isFocused -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)
        isFocused -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.2f)
        isSelected -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)
        else -> androidx.compose.ui.graphics.Color.Transparent
    }
    val borderColor = when {
        isFocused -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f)
        isSelected -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)
        else -> androidx.compose.ui.graphics.Color.Transparent
    }

    Box(
        modifier = Modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp),
            )
            .onPreviewKeyEvent {
                if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                    it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                ) {
                    onClick()
                    true
                } else false
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun TopNavIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "topnav-icon-scale",
    )

    val bgColor = if (isFocused) {
        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.2f)
    } else {
        androidx.compose.ui.graphics.Color.Transparent
    }
    val borderColor = if (isFocused) {
        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f)
    } else {
        androidx.compose.ui.graphics.Color.Transparent
    }

    Box(
        modifier = Modifier
            .size(36.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .onPreviewKeyEvent {
                if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                    it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                ) {
                    onClick()
                    true
                } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) LumiOnSurface else LumiOnSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}
