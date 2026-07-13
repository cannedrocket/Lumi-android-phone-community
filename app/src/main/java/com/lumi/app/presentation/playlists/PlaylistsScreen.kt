package com.lumi.app.presentation.playlists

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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.PlaylistDetailDto
import com.lumi.app.data.remote.dto.PlaylistItemDto
import com.lumi.app.data.remote.dto.PlaylistSummaryDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon

@Composable
fun PlaylistsScreen(
    onNavigateBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading && state.myPlaylists.isEmpty() -> LoadingScreen()
        state.errorMessage != null && state.myPlaylists.isEmpty() -> {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadPlaylists,
            )
        }
        else -> {
            val selected = state.selectedPlaylist
            if (selected != null) {
                PlaylistDetailView(
                    playlist = selected,
                    onBack = viewModel::clearSelection,
                    onItemClick = onItemClick,
                    getPosterUrl = viewModel::getPosterUrl,
                )
            } else {
                PlaylistListView(
                    myPlaylists = state.myPlaylists,
                    publicPlaylists = state.publicPlaylists,
                    onSelect = { viewModel.selectPlaylist(it.id) },
                    getCoverUrl = viewModel::getCoverUrl,
                )
            }
        }
    }
}

@Composable
private fun PlaylistListView(
    myPlaylists: List<PlaylistSummaryDto>,
    publicPlaylists: List<PlaylistSummaryDto>,
    onSelect: (PlaylistSummaryDto) -> Unit,
    getCoverUrl: (String?) -> String?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground),
    ) {
        Text(
            text = stringResource(R.string.playlists),
            style = MaterialTheme.typography.headlineMedium,
            color = LumiOnSurface,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (myPlaylists.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.my_playlists),
                        style = MaterialTheme.typography.titleMedium,
                        color = LumiOnSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                item {
                    PlaylistGrid(
                        playlists = myPlaylists,
                        onSelect = onSelect,
                        getCoverUrl = getCoverUrl,
                    )
                }
            }

            if (publicPlaylists.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.public_playlists),
                        style = MaterialTheme.typography.titleMedium,
                        color = LumiOnSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                item {
                    PlaylistGrid(
                        playlists = publicPlaylists,
                        onSelect = onSelect,
                        getCoverUrl = getCoverUrl,
                    )
                }
            }

            if (myPlaylists.isEmpty() && publicPlaylists.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_playlists),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistGrid(
    playlists: List<PlaylistSummaryDto>,
    onSelect: (PlaylistSummaryDto) -> Unit,
    getCoverUrl: (String?) -> String?,
) {
    BoxWithConstraints {
        val columns = maxOf(2, (maxWidth / 200.dp).toInt())
        val rows = (playlists.size + columns - 1) / columns

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until rows) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (col in 0 until columns) {
                        val index = row * columns + col
                        if (index < playlists.size) {
                            Box(modifier = Modifier.weight(1f)) {
                                PlaylistCard(
                                    playlist = playlists[index],
                                    coverUrl = getCoverUrl(playlists[index].coverPath),
                                    onClick = { onSelect(playlists[index]) },
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistSummaryDto,
    coverUrl: String?,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "playlist-card-scale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(8.dp))
            .background(LumiSurfaceVariant, RoundedCornerShape(8.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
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
            model = coverUrl,
            contentDescription = playlist.name,
            placeholderKind = LumiImagePlaceholderKind.PLAYLIST,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            backgroundColor = LumiSurfaceVariant,
            iconTint = LumiOnSurfaceVariant.copy(alpha = 0.3f),
            iconSize = 40.dp,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, LumiBackground.copy(alpha = 0.85f)),
                    )
                )
                .padding(8.dp),
        ) {
            Column {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.playlist_items, playlist.itemCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    playlist: PlaylistDetailDto,
    onBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    getPosterUrl: (String?) -> String?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )

            Text(
                text = stringResource(R.string.playlist_items, playlist.itemCount),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
            )
        }

        playlist.description?.let { desc ->
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        TvScrollOptimized(gridState) { gridModifier ->
            val hPad = ResponsiveGrid.horizontalPadding
            LazyVerticalGrid(
                columns = ResponsiveGrid.posterColumns,
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = hPad, vertical = 12.dp),
                modifier = gridModifier.fillMaxSize(),
            ) {
                items(
                    items = playlist.items,
                    key = { it.id },
                ) { item ->
                    PlaylistMediaCard(
                        item = item,
                        posterUrl = getPosterUrl(item.mediaItem.posterPath),
                        onClick = { onItemClick(item.mediaItem.type, item.mediaItem.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistMediaCard(
    item: PlaylistItemDto,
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
        label = "playlist-media-card-scale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(6.dp))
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
            contentDescription = item.mediaItem.title,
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
                            colors = listOf(Color.Transparent, LumiBackground.copy(alpha = 0.85f)),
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
                    text = item.mediaItem.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                )
                item.mediaItem.year?.let { year ->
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
