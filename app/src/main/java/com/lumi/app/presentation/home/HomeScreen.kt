package com.lumi.app.presentation.home

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import com.lumi.app.R
import com.lumi.app.data.remote.dto.ContinueWatchingDto
import com.lumi.app.data.remote.dto.HeroItemDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.MediaCard
import com.lumi.app.presentation.common.TvHorizontalScrollContainer
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun HomeScreen(
    onNavigateToMovieDetail: (String) -> Unit,
    onNavigateToTvShowDetail: (String) -> Unit,
    onNavigateToPlayer: (String, String) -> Unit,
    onNavigateToLivePlayer: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val isPhoneLayout = LocalConfiguration.current.screenWidthDp < 600
        val hasAnyHomeContent = state.heroItems.isNotEmpty() ||
            state.continueWatching.isNotEmpty() ||
            state.popular.isNotEmpty() ||
            state.recentlyAdded.isNotEmpty() ||
            state.liveChannels.isNotEmpty()

    val homeContent: @Composable () -> Unit = {
        HomeContent(
            state = state,
            onMediaClick = { item ->
                when (item.type.uppercase()) {
                    "MOVIE" -> onNavigateToMovieDetail(item.id)
                    "TV_SHOW", "SERIES" -> onNavigateToTvShowDetail(item.id)
                }
            },
            onContinueWatchingClick = { item ->
                val type = item.mediaItem?.type?.lowercase() ?: "movie"
                onNavigateToPlayer(type, item.mediaItemId)
            },
            onHeroClick = { item ->
                when (item.type.uppercase()) {
                    "MOVIE" -> onNavigateToMovieDetail(item.id)
                    "TV_SHOW", "SERIES" -> onNavigateToTvShowDetail(item.id)
                }
            },
            onHeroPlay = { item ->
                val type = item.type.lowercase()
                onNavigateToPlayer(type, item.id)
            },
            onNextHero = viewModel::nextHero,
            onPreviousHero = viewModel::previousHero,
            getPosterUrl = viewModel::getPosterUrl,
            getHeroImageUrl = viewModel::getHeroImageUrl,
            getContinueWatchingImageUrl = viewModel::getContinueWatchingImageUrl,
            onLiveChannelClick = onNavigateToLivePlayer,
            getChannelLogoUrl = viewModel::getChannelLogoUrl,
        )
    }

    when {
        state.isLoading && !hasAnyHomeContent -> LoadingScreen()
        state.errorMessage != null && !hasAnyHomeContent -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = { viewModel.refresh() },
        )
        else -> {
            if (isPhoneLayout) {
                @OptIn(ExperimentalMaterial3Api::class)
                PullToRefreshBox(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    homeContent()
                }
            } else {
                homeContent()
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeState,
    onMediaClick: (MediaItemDto) -> Unit,
    onContinueWatchingClick: (ContinueWatchingDto) -> Unit,
    onHeroClick: (HeroItemDto) -> Unit,
    onHeroPlay: (HeroItemDto) -> Unit,
    onNextHero: () -> Unit,
    onPreviousHero: () -> Unit,
    getPosterUrl: (MediaItemDto) -> String?,
    getHeroImageUrl: (HeroItemDto) -> String?,
    getContinueWatchingImageUrl: (ContinueWatchingDto) -> String?,
    onLiveChannelClick: (String) -> Unit,
    getChannelLogoUrl: (LiveTvChannelDto) -> String?,
) {
    TvScrollOptimized(enableRowLevelScroll = false) { scrollModifier ->
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .verticalScroll(scrollState)
            .then(scrollModifier)
            .padding(bottom = 48.dp),
    ) {
        if (state.heroItems.isNotEmpty()) {
            HeroCarousel(
                items = state.heroItems,
                currentIndex = state.currentHeroIndex,
                onClick = onHeroClick,
                onPlay = onHeroPlay,
                onNext = onNextHero,
                onPrevious = onPreviousHero,
                getImageUrl = getHeroImageUrl,
                scrollState = scrollState,
            )
        }

        if (state.continueWatching.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.continue_watching))
            ContinueWatchingRow(
                items = state.continueWatching,
                onItemClick = onContinueWatchingClick,
                getImageUrl = getContinueWatchingImageUrl,
            )
        }

        if (state.popular.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.popular))
            MediaRow(
                items = state.popular,
                onItemClick = onMediaClick,
                getPosterUrl = getPosterUrl,
            )
        }

        if (state.recentlyAdded.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.recently_added))
            MediaRow(
                items = state.recentlyAdded,
                onItemClick = onMediaClick,
                getPosterUrl = getPosterUrl,
            )
        }

        if (state.liveChannels.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.channels))
            LiveChannelRow(
                channels = state.liveChannels,
                onChannelClick = onLiveChannelClick,
                getLogoUrl = getChannelLogoUrl,
            )
        }
    }
    } // TvScrollOptimized
}

// ========================
// ========================

@Composable
private fun HeroCarousel(
    items: List<HeroItemDto>,
    currentIndex: Int,
    onClick: (HeroItemDto) -> Unit,
    onPlay: (HeroItemDto) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    getImageUrl: (HeroItemDto) -> String?,
    scrollState: androidx.compose.foundation.ScrollState? = null,
) {
    val currentItem = items.getOrNull(currentIndex) ?: return
    val coroutineScope = rememberCoroutineScope()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompact = screenWidthDp < 600

    val heroModifier = if (isCompact) {
        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
    } else {
        Modifier.fillMaxWidth().heightIn(max = 360.dp)
    }

    Box(
        modifier = heroModifier
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onPrevious()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onNext()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val ss = scrollState
                        if (ss != null && ss.value > 0) {
                            coroutineScope.launch { ss.animateScrollTo(0) }
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        AnimatedContent(
            targetState = currentIndex,
            transitionSpec = {
                fadeIn(tween(500)) togetherWith fadeOut(tween(500))
            },
            label = "hero-image",
        ) { index ->
            val item = items.getOrNull(index) ?: return@AnimatedContent
            val imageUrl = getImageUrl(item)

            LumiImage(
                model = imageUrl,
                contentDescription = item.title,
                placeholderKind = LumiImagePlaceholderKind.BACKDROP,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                iconSize = 64.dp,
            )
        }

        if (!isCompact) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LumiBackground,
                                LumiBackground.copy(alpha = 0.7f),
                                Color.Transparent,
                            ),
                            startX = 0f,
                            endX = 1200f,
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isCompact) listOf(
                            Color.Transparent,
                            Color.Transparent,
                            LumiBackground.copy(alpha = 0.6f),
                            LumiBackground,
                        ) else listOf(
                            Color.Transparent,
                            LumiBackground.copy(alpha = 0.3f),
                            LumiBackground,
                        ),
                        startY = if (isCompact) 0f else 200f,
                    )
                )
        )

        AnimatedContent(
            targetState = currentIndex,
            transitionSpec = {
                fadeIn(tween(400, delayMillis = 100)) togetherWith fadeOut(tween(300))
            },
            label = "hero-text",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = if (isCompact) 16.dp else 36.dp,
                    bottom = if (isCompact) 48.dp else 60.dp,
                    end = if (isCompact) 16.dp else 400.dp,
                ),
        ) { index ->
            val item = items.getOrNull(index) ?: return@AnimatedContent

            Column {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = LumiPrimary,
                ) {
                    Text(
                        text = when (item.type.uppercase()) {
                            "TV_SHOW", "SERIES" -> "TV Show"
                            "MOVIE" -> "Movie"
                            else -> item.type
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiOnPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompact) 8.dp else 12.dp))

                Text(
                    text = item.title,
                    style = if (isCompact) {
                        MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 56.sp,
                        )
                    },
                    color = LumiOnSurface,
                    maxLines = if (isCompact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (!isCompact && !item.overview.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = item.overview,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumiOnSurface.copy(alpha = 0.7f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompact) 8.dp else 12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.year?.let {
                        Text(
                            it.toString(),
                            style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                    item.rating?.let { rating ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("★", color = LumiPrimary, fontSize = if (isCompact) 12.sp else 16.sp)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                "%.1f".format(rating),
                                style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                                color = LumiPrimary,
                            )
                        }
                    }
                    item.runtime?.let { runtime ->
                        Text(
                            formatRuntime(runtime),
                            style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                    if (!isCompact) {
                        item.genres?.take(2)?.joinToString(" · ")?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.titleMedium,
                                color = LumiOnSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 16.dp)) {
                    HeroButton(
                        text = stringResource(R.string.play),
                        icon = Icons.Default.PlayArrow,
                        isPrimary = true,
                        onClick = { onPlay(item) },
                        compact = isCompact,
                    )
                    HeroButton(
                        text = stringResource(R.string.more_info),
                        icon = Icons.Default.Info,
                        isPrimary = false,
                        onClick = { onClick(item) },
                        compact = isCompact,
                    )
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isCompact) 8.dp else 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, _ ->
                    val isActive = index == currentIndex
                    Box(
                        modifier = Modifier
                            .width(if (isActive) 24.dp else 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (isActive) LumiPrimary else LumiOnSurface.copy(alpha = 0.3f)
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    val targetScale = when {
        isPressed -> 0.95f
        isFocused -> 1.05f
        else -> 1f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "hero-btn-scale",
    )

    val bgColor = when {
        isPrimary && isFocused -> LumiPrimary
        isPrimary -> LumiPrimary.copy(alpha = 0.9f)
        isFocused -> LumiOnSurface.copy(alpha = 0.15f)
        else -> LumiOnSurface.copy(alpha = 0.08f)
    }
    val textColor = if (isPrimary) LumiOnPrimary else LumiOnSurface
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .then(
                if (isFocused) Modifier.shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = if (isPrimary) LumiFocusGlow else Color.Transparent,
                    spotColor = if (isPrimary) LumiFocusGlow else Color.Transparent,
                ) else Modifier
            )
            .clip(shape)
            .background(bgColor, shape)
            .border(
                width = 1.dp,
                color = if (isFocused) LumiCardBorderFocused else Color.Transparent,
                shape = shape,
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = if (isPrimary) "home_hero_play_button" else "home_hero_detail_button" }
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
            }
            .padding(
                horizontal = if (compact) 16.dp else 24.dp,
                vertical = if (compact) 8.dp else 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(if (compact) 16.dp else 20.dp))
        Text(
            text,
            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// ========================
// ========================

@Composable
private fun SectionHeader(title: String) {
    val hPad = if (LocalConfiguration.current.screenWidthDp < 600) 16.dp else 48.dp
    Row(
        modifier = Modifier.padding(start = hPad, top = 32.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(LumiPrimary),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = LumiOnSurface,
        )
    }
}

@Composable
private fun MediaRow(
    items: List<MediaItemDto>,
    onItemClick: (MediaItemDto) -> Unit,
    getPosterUrl: (MediaItemDto) -> String?,
) {
    val hPad = if (LocalConfiguration.current.screenWidthDp < 600) 16.dp else 48.dp
    val cardWidth = if (LocalConfiguration.current.screenWidthDp < 600) 100.dp else 130.dp
    TvHorizontalScrollContainer {
        LazyRow(
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(if (hPad < 48.dp) 10.dp else 16.dp),
        ) {
            items(items, key = { it.id }) { item ->
                MediaCard(
                    title = item.title,
                    posterUrl = getPosterUrl(item),
                    year = item.year,
                    endYear = item.endYear,
                    progress = item.watchProgress,
                    isWatched = item.isWatched == true,
                    modifier = Modifier.width(cardWidth),
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

// ========================
// ========================

@Composable
private fun ContinueWatchingRow(
    items: List<ContinueWatchingDto>,
    onItemClick: (ContinueWatchingDto) -> Unit,
    getImageUrl: (ContinueWatchingDto) -> String?,
) {
    val hPad = if (LocalConfiguration.current.screenWidthDp < 600) 16.dp else 48.dp
    TvHorizontalScrollContainer {
        LazyRow(
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(if (hPad < 48.dp) 10.dp else 16.dp),
        ) {
            items(items, key = { it.mediaItemId }) { item ->
                ContinueWatchingCard(
                    item = item,
                    imageUrl = getImageUrl(item),
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingDto,
    imageUrl: String?,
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
        label = "cw-card-scale",
    )

    Column(
        modifier = Modifier
            .width(130.dp)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "home_continue_${item.mediaItemId}" }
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
                .aspectRatio(16f / 9f)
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
            LumiImage(
                model = imageUrl,
                contentDescription = item.mediaItem?.title,
                placeholderKind = LumiImagePlaceholderKind.BACKDROP,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                iconSize = 34.dp,
            )

            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LumiBackground.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = LumiPrimary,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(LumiOnSurface.copy(alpha = 0.15f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((item.progress.toFloat() / 100f).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(LumiPrimary),
                )
            }
        }

        val displayTitle = run {
            val mi = item.mediaItem
            if (mi == null) return@run "Unknown"
            if (mi.type == "episode" && mi.seasonNumber != null && mi.episodeNumber != null) {
                val showTitle = mi.showTitle ?: mi.title
                "$showTitle · S${mi.seasonNumber}E${mi.episodeNumber}"
            } else {
                mi.title
            }
        }

        Text(
            text = displayTitle,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        val remainingMinutes = ((item.duration - item.position) / 60).toInt()
        Text(
            text = if (remainingMinutes > 60) {
                "${remainingMinutes / 60}h ${remainingMinutes % 60}m remaining"
            } else {
                "${remainingMinutes}m remaining"
            },
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
        )
    }
}

// ========================
// ========================

@Composable
private fun LiveChannelRow(
    channels: List<LiveTvChannelDto>,
    onChannelClick: (String) -> Unit,
    getLogoUrl: (LiveTvChannelDto) -> String?,
) {
    val hPad = if (LocalConfiguration.current.screenWidthDp < 600) 16.dp else 48.dp
    TvHorizontalScrollContainer {
        LazyRow(
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(if (hPad < 48.dp) 10.dp else 16.dp),
        ) {
            items(channels, key = { it.id }) { channel ->
                LiveChannelCard(
                    channel = channel,
                    logoUrl = getLogoUrl(channel),
                    onClick = { onChannelClick(channel.id) },
                )
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    channel: LiveTvChannelDto,
    logoUrl: String?,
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
        label = "live-channel-scale",
    )

    Column(
        modifier = Modifier
            .width(130.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "home_live_channel_${channel.id}" }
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
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(LumiSurface)
                .then(
                    if (isFocused) Modifier.border(2.dp, LumiPrimary, shape) else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = channel.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = channel.name.take(2).uppercase(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = LumiOnSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(LumiError)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.live_now),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = channel.name,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold,
        )

        channel.currentProgram?.title?.let { programTitle ->
            Text(
                text = programTitle,
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ========================
// ========================

private fun formatRuntime(minutes: Int): String {
    return if (minutes >= 60) {
        "${minutes / 60}h ${minutes % 60}m"
    } else {
        "${minutes}m"
    }
}
