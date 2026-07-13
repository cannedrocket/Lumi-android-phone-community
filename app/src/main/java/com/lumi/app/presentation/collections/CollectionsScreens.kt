package com.lumi.app.presentation.collections

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.CollectionDto
import com.lumi.app.data.remote.dto.CollectionMovieDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun CollectionsScreen(
    onNavigateBack: () -> Unit,
    onCollectionClick: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "collections_list" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.collections),
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
            )
        }

        when {
            state.isLoading -> LoadingScreen()
            state.errorMessage != null -> ErrorScreen(
                message = state.errorMessage!!,
                onRetry = viewModel::loadCollections,
            )
            state.collections.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Collections,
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
            }
            else -> {
                val gridState = rememberLazyGridState()

                LaunchedEffect(Unit) {
                    snapshotFlow {
                        val totalItems = gridState.layoutInfo.totalItemsCount
                        val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        totalItems > 0 && lastVisible >= totalItems - 8
                    }.collect { shouldLoad ->
                        if (shouldLoad) viewModel.loadMore()
                    }
                }

                TvScrollOptimized(gridState) { gridModifier ->
                    val hPad = ResponsiveGrid.horizontalPadding
                    LazyVerticalGrid(
                        columns = ResponsiveGrid.collectionColumns,
                        state = gridState,
                        contentPadding = PaddingValues(horizontal = hPad, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = gridModifier.fillMaxSize(),
                    ) {
                        items(state.collections, key = { it.id }) { collection ->
                            CollectionCard(
                                collection = collection,
                                onClick = { onCollectionClick(collection.id) },
                                buildImageUrl = viewModel::buildImageUrl,
                            )
                        }

                        if (state.isLoadingMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = LumiPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionCard(
    collection: CollectionDto,
    onClick: () -> Unit,
    buildImageUrl: (String?) -> String?,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "collection-card-scale",
    )
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (isFocused) LumiCardBorderFocused else Color.Transparent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = shape,
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .semantics { contentDescription = collection.name }
            .clickable(onClick = onClick)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick()
                    true
                } else false
            },
    ) {
        val backdropUrl = buildImageUrl(collection.fanartPath ?: collection.posterPath)
        LumiImage(
            model = backdropUrl,
            contentDescription = collection.name,
            placeholderKind = LumiImagePlaceholderKind.COLLECTION,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            backgroundColor = LumiSurfaceVariant,
            iconSize = 48.dp,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, LumiBackground.copy(alpha = 0.85f)),
                        startY = 100f,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        ) {
            Text(
                text = collection.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            collection.movieCount?.let {
                Text(
                    text = "$it ${if (it == 1) "movie" else "movies"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    onNavigateBack: () -> Unit,
    onMovieClick: (String) -> Unit,
    viewModel: CollectionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading -> LoadingScreen()
        state.errorMessage != null -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = viewModel::loadDetail,
        )
        state.collection != null -> {
            val collection = state.collection!!

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LumiBackground)
                    .semantics { contentDescription = "CollectionDetail" },
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                    ) {
                        val bannerUrl = viewModel.buildImageUrl(collection.fanartPath ?: collection.posterPath)
                        LumiImage(
                            model = bannerUrl,
                            contentDescription = collection.name,
                            placeholderKind = LumiImagePlaceholderKind.COLLECTION,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            backgroundColor = LumiSurfaceVariant,
                            iconSize = 64.dp,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, LumiBackground),
                                        startY = 150f,
                                    )
                                ),
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 48.dp, vertical = 16.dp),
                        ) {
                            Text(
                                text = collection.name,
                                style = MaterialTheme.typography.displaySmall,
                                color = LumiOnSurface,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = collection.overview?.trim().takeUnless { it.isNullOrEmpty() }
                                    ?: stringResource(R.string.no_plot_available),
                                style = MaterialTheme.typography.bodyLarge,
                                color = LumiOnSurface.copy(alpha = 0.8f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                items(state.movies) { movie ->
                    CollectionMovieItem(
                        movie = movie,
                        posterUrl = viewModel.getMoviePosterUrl(movie),
                        onClick = {
                            movie.mediaItemId?.let { onMovieClick(it) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionMovieItem(
    movie: CollectionMovieDto,
    posterUrl: String?,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "collection-movie-scale",
    )
    val bgColor = if (isFocused) LumiSurfaceHigh.copy(alpha = 0.5f) else Color.Transparent
    val borderMod = if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp)) else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor, RoundedCornerShape(8.dp))
            .then(borderMod)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .semantics { contentDescription = movie.title }
            .clickable(onClick = onClick)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick()
                    true
                } else false
            }
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LumiImage(
            model = posterUrl,
            contentDescription = movie.title,
            placeholderKind = LumiImagePlaceholderKind.POSTER,
            modifier = Modifier
                .width(100.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp)),
            backgroundColor = LumiSurfaceVariant,
            iconSize = 34.dp,
            contentScale = ContentScale.Crop,
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleLarge,
                color = LumiOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                movie.year?.let {
                    Text(it.toString(), style = MaterialTheme.typography.bodyMedium, color = LumiOnSurfaceVariant)
                }
                movie.rating?.takeIf { it > 0 }?.let {
                    Text("⭐ %.1f".format(it), style = MaterialTheme.typography.bodyMedium, color = LumiPrimary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = movie.overview?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: stringResource(R.string.no_plot_available),
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurface.copy(alpha = 0.7f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (movie.mediaItemId != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = LumiSuccess.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = "Available",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiSuccess,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
