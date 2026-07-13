package com.lumi.app.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.skin.LocalLumiSkin
import com.lumi.app.presentation.skin.SkinPresentationSurfaceConfiguration
import com.lumi.app.presentation.skin.SkinRendererImage
import com.lumi.app.presentation.skin.SkinSurfaceNodeConfiguration
import com.lumi.app.presentation.skin.SkinSurfaceRenderData
import com.lumi.app.presentation.skin.SkinSurfaceRenderMediaItem
import com.lumi.app.presentation.skin.homePresentationSurface
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurface
import com.lumi.app.presentation.theme.LumiSurfaceVariant

@Composable
fun HomeSkinSurface(
    onNavigateToMovieDetail: (String) -> Unit,
    onNavigateToTvShowDetail: (String) -> Unit,
    onNavigateToPlayer: (String, String) -> Unit,
    onNavigateToLivePlayer: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val surface = LocalLumiSkin.current.bundle.homePresentationSurface()
    val hasContent = state.heroItems.isNotEmpty() ||
        state.continueWatching.isNotEmpty() ||
        state.popular.isNotEmpty() ||
        state.recentlyAdded.isNotEmpty() ||
        state.liveChannels.isNotEmpty()

    when {
        surface == null -> ErrorScreen(message = "Skin surface unavailable", onRetry = { viewModel.refresh() })
        state.isLoading && !hasContent -> LoadingScreen()
        state.errorMessage != null && !hasContent -> ErrorScreen(message = state.errorMessage!!, onRetry = { viewModel.refresh() })
        else -> HomeSkinSurfaceContent(
            surface = surface,
            data = remember(state) { state.toSkinSurfaceData(viewModel) },
            state = state,
            onNavigateToMovieDetail = onNavigateToMovieDetail,
            onNavigateToTvShowDetail = onNavigateToTvShowDetail,
            onNavigateToPlayer = onNavigateToPlayer,
            onNavigateToLivePlayer = onNavigateToLivePlayer,
        )
    }
}

@Composable
private fun HomeSkinSurfaceContent(
    surface: SkinPresentationSurfaceConfiguration,
    data: SkinSurfaceRenderData,
    state: HomeState,
    onNavigateToMovieDetail: (String) -> Unit,
    onNavigateToTvShowDetail: (String) -> Unit,
    onNavigateToPlayer: (String, String) -> Unit,
    onNavigateToLivePlayer: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 48.dp),
    ) {
        surface.nodes.forEach { node ->
            when (node.type) {
                "hero" -> SkinHeroNode(
                    item = data.itemsFor(node).firstOrNull(),
                    onClick = {
                        state.currentHeroItem?.let { hero ->
                            when (hero.type.uppercase()) {
                                "MOVIE" -> onNavigateToMovieDetail(hero.id)
                                "TV_SHOW", "SERIES" -> onNavigateToTvShowDetail(hero.id)
                                else -> onNavigateToPlayer(hero.type.lowercase(), hero.id)
                            }
                        }
                    },
                )
                "rail", "grid" -> SkinRailNode(node = node, data = data)
                else -> SkinSectionTitle(title = node.title(data))
            }
        }
    }

    // Keep callbacks part of the atomic surface API even before all node types are interactive.
    remember(onNavigateToLivePlayer) { onNavigateToLivePlayer }
}

@Composable
private fun SkinHeroNode(item: SkinSurfaceRenderMediaItem?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)
            .clickable(enabled = item != null, onClick = onClick),
    ) {
        LumiImage(
            model = item?.backdropImage?.url ?: item?.image?.url,
            contentDescription = item?.title,
            placeholderKind = LumiImagePlaceholderKind.BACKDROP,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            iconSize = 64.dp,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LumiBackground.copy(alpha = 0.62f)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 40.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item?.title ?: "LUMI",
                color = LumiOnSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
            )
            item?.subtitle?.let {
                Text(text = it, color = LumiOnSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SkinRailNode(node: SkinSurfaceNodeConfiguration, data: SkinSurfaceRenderData) {
    val items = data.itemsFor(node)
    if (items.isEmpty()) return

    Column(modifier = Modifier.padding(top = 28.dp)) {
        SkinSectionTitle(title = node.title(data))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(items, key = { it.id }) { item ->
                SkinPosterCard(item = item)
            }
        }
    }
}

@Composable
private fun SkinSectionTitle(title: String) {
    Text(
        text = title,
        color = LumiOnSurface,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
    )
}

@Composable
private fun SkinPosterCard(item: SkinSurfaceRenderMediaItem) {
    Card(
        colors = CardDefaults.cardColors(containerColor = LumiSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(132.dp),
    ) {
        LumiImage(
            model = item.image?.url ?: item.backdropImage?.url,
            contentDescription = item.title,
            placeholderKind = LumiImagePlaceholderKind.POSTER,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
            backgroundColor = LumiSurfaceVariant,
        )
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = item.title, color = LumiOnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.subtitle?.let {
                Spacer(modifier = Modifier.size(2.dp))
                Text(text = it, color = LumiOnSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun SkinSurfaceRenderData.itemsFor(node: SkinSurfaceNodeConfiguration): List<SkinSurfaceRenderMediaItem> {
    val items = node.dataSource?.let { dataSources[it].orEmpty() }.orEmpty()
    return items.take(node.limit ?: items.size)
}

private fun SkinSurfaceNodeConfiguration.title(data: SkinSurfaceRenderData): String =
    titleKey?.let { data.titles[it] } ?: id

private fun HomeState.toSkinSurfaceData(viewModel: HomeViewModel): SkinSurfaceRenderData =
    SkinSurfaceRenderData(
        titles = mapOf(
            "home.continueWatching" to "Continue Watching",
            "home.recentlyAdded" to "Recently Added",
        ),
        dataSources = mapOf(
            "heroItems" to heroItems.map {
                SkinSurfaceRenderMediaItem(
                    id = it.id,
                    title = it.title,
                    subtitle = it.year?.toString(),
                    rating = it.rating,
                    image = viewModel.getHeroImageUrl(it)?.let { url -> SkinRendererImage(url, "backdrop", it.title) },
                    backdropImage = viewModel.getHeroImageUrl(it)?.let { url -> SkinRendererImage(url, "backdrop", it.title) },
                )
            },
            "continueWatching" to continueWatching.mapNotNull { item ->
                val mediaItem = item.mediaItem ?: return@mapNotNull null
                SkinSurfaceRenderMediaItem(
                    id = mediaItem.id,
                    title = mediaItem.title,
                    subtitle = "${item.progress.toInt()}%",
                    progress = item.progress / 100.0,
                    image = viewModel.getContinueWatchingImageUrl(item)?.let { url -> SkinRendererImage(url, "poster", mediaItem.title) },
                )
            },
            "recentlyAdded" to recentlyAdded.map {
                SkinSurfaceRenderMediaItem(
                    id = it.id,
                    title = it.title,
                    subtitle = it.year?.toString(),
                    image = viewModel.getPosterUrl(it)?.let { url -> SkinRendererImage(url, "poster", it.title) },
                    backdropImage = viewModel.getFanartUrl(it)?.let { url -> SkinRendererImage(url, "backdrop", it.title) },
                )
            },
            "popular" to popular.map {
                SkinSurfaceRenderMediaItem(
                    id = it.id,
                    title = it.title,
                    subtitle = it.year?.toString(),
                    image = viewModel.getPosterUrl(it)?.let { url -> SkinRendererImage(url, "poster", it.title) },
                    backdropImage = viewModel.getFanartUrl(it)?.let { url -> SkinRendererImage(url, "backdrop", it.title) },
                )
            },
        ),
    )
