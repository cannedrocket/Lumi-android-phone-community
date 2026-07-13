package com.lumi.app.presentation.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material3.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lumi.app.R
import com.lumi.app.core.util.formatDuration
import com.lumi.app.core.util.getEpisodeDisplayTitle
import com.lumi.app.data.remote.dto.*
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.MediaCard
import com.lumi.app.presentation.player.CastDeviceDialogContent
import com.lumi.app.presentation.player.CastSessionViewModel
import com.lumi.app.presentation.theme.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalFoundationApi::class)
private val TvNoOpBringIntoViewResponder = object : BringIntoViewResponder {
    override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
    override suspend fun bringChildIntoView(localRect: () -> Rect?) {
    }
}

private fun EpisodeDto.progressObject(): JsonObject? = watchProgress as? JsonObject

private fun EpisodeDto.progressFileId(): String? =
    progressObject()?.get("fileId")?.jsonPrimitive?.contentOrNull

private fun EpisodeDto.progressPositionSeconds(): Double? =
    progressObject()?.get("position")?.jsonPrimitive?.doubleOrNull

private fun EpisodeDto.progressAudioTrack(): Int? =
    progressObject()?.get("audioTrack")?.jsonPrimitive?.intOrNull

private fun EpisodeDto.progressSubtitleTrack(): Int? =
    progressObject()?.get("subtitleTrack")?.jsonPrimitive?.intOrNull

private fun EpisodeDto.progressPlaybackSpeed(): Double? =
    progressObject()?.get("playbackSpeed")?.jsonPrimitive?.doubleOrNull

@Composable
fun TvShowDetailScreen(
    onNavigateBack: () -> Unit,
    onPlayEpisode: (String, String, String?, Double?, Int?, Int?, Double?, Boolean) -> Unit,
    onPersonClick: (String) -> Unit,
    onSimilarClick: (String) -> Unit,
    onDeleteSuccess: () -> Unit = {},
    viewModel: TvShowDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    LaunchedEffect(state.deleteSuccess) {
        if (state.deleteSuccess) onDeleteSuccess()
    }

    LaunchedEffect(state.convertMessage) {
        state.convertMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    when {
        state.isLoading -> LoadingScreen()
        state.errorMessage != null -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = viewModel::refresh,
        )
        state.tvShow != null -> TvShowDetailContent(
            state = state,
            onNavigateBack = onNavigateBack,
            onPlayEpisode = onPlayEpisode,
            onSelectSeason = viewModel::selectSeason,
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleWatched = viewModel::toggleWatched,
            onCreateSeriesConvertTasks = viewModel::createSeriesConvertTasks,
            onCreateEpisodeConvertTask = viewModel::createEpisodeConvertTask,
            onDownloadConvertedEpisode = viewModel::downloadConvertedEpisode,
            onDelete = viewModel::deleteMediaItem,
            onSearchMetadata = viewModel::searchMetadata,
            onApplyMetadata = viewModel::applyMetadata,
            onClearMetadataSearch = viewModel::clearMetadataSearch,
            onPersonClick = onPersonClick,
            onSimilarClick = onSimilarClick,
            getPosterUrl = viewModel::getPosterUrl,
            getFanartUrl = viewModel::getFanartUrl,
            buildImageUrl = viewModel::buildImageUrl,
        )
    }

    state.deleteError?.let { deleteError ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteError,
            title = { Text(stringResource(R.string.delete_failed)) },
            text = {
                Text(
                    state.deletePartialFilesDeleted?.let { filesDeleted ->
                        stringResource(R.string.delete_partial_error, filesDeleted, deleteError)
                    } ?: deleteError.ifBlank { stringResource(R.string.delete_failed) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteError,
                    modifier = Modifier.semantics { contentDescription = "tv_show_delete_error_ok_button" },
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun TvShowDetailContent(
    state: TvShowDetailState,
    onNavigateBack: () -> Unit,
    onPlayEpisode: (String, String, String?, Double?, Int?, Int?, Double?, Boolean) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onCreateSeriesConvertTasks: (Int?, Boolean) -> Unit,
    onCreateEpisodeConvertTask: (EpisodeDto) -> Unit,
    onDownloadConvertedEpisode: (EpisodeDto) -> Unit,
    onDelete: () -> Unit,
    onSearchMetadata: (String, Int?) -> Unit,
    onApplyMetadata: (String) -> Unit,
    onClearMetadataSearch: () -> Unit,
    onPersonClick: (String) -> Unit,
    onSimilarClick: (String) -> Unit,
    getPosterUrl: (MediaItemDto) -> String?,
    getFanartUrl: (MediaItemDto) -> String?,
    buildImageUrl: (String?) -> String?,
) {
    val context = LocalContext.current
    val tvShow = state.tvShow!!

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showIdentifyDialog by remember { mutableStateOf(false) }
    var showSeriesConvertDialog by remember { mutableStateOf(false) }
    var showSpoilers by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val playButtonFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { playButtonFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    LaunchedEffect(state.metadataUpdateSuccess) {
        if (state.metadataUpdateSuccess) {
            showIdentifyDialog = false
            onClearMetadataSearch()
        }
    }

    fun playEpisode(episode: EpisodeDto) {
        val progress = episode.computedWatchProgress
        val shouldResume = progress != null && !episode.computedIsWatched && progress > 0.0
        onPlayEpisode(
            "episode",
            episode.id,
            if (shouldResume) episode.progressFileId() ?: episode.bestFile?.id else episode.bestFile?.id,
            if (shouldResume) episode.progressPositionSeconds() else null,
            if (shouldResume) episode.progressAudioTrack() else null,
            if (shouldResume) episode.progressSubtitleTrack() else null,
            if (shouldResume) episode.progressPlaybackSpeed() else null,
            false,
        )
    }

    fun playFromResumeOrFirst() {
        val resumeInfo = state.resumeInfo
        val resumeEpisode = resumeInfo?.episode
        val fallbackEpisode = state.episodes.firstOrNull()
        val episodeId = resumeEpisode?.id ?: fallbackEpisode?.id ?: return
        val useResumeProgress = resumeInfo?.type == "inProgress"
        onPlayEpisode(
            "episode",
            episodeId,
            resumeEpisode?.fileId.takeIf { useResumeProgress },
            resumeEpisode?.position.takeIf { useResumeProgress },
            resumeEpisode?.audioTrack.takeIf { useResumeProgress },
            resumeEpisode?.subtitleTrack.takeIf { useResumeProgress },
            resumeEpisode?.playbackSpeed.takeIf { useResumeProgress },
            false,
        )
    }

    fun playExtra(ownerType: String, ownerId: String?, fileId: String) {
        val safeOwnerId = ownerId ?: tvShow.id
        onPlayEpisode(ownerType, safeOwnerId, fileId, null, null, null, null, true)
    }

    fun openOnlineTrailer(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    val seriesExtraFiles = remember(tvShow.files, tvShow.extras) {
        mergedExtraFiles(tvShow.files, tvShow.extras)
    }
    val seriesTrailerItems = remember(tvShow.trailers, tvShow.trailerUrl, seriesExtraFiles, tvShow.id) {
        buildTrailerItems(tvShow.trailers, tvShow.trailerUrl, seriesExtraFiles, tvShow.id)
    }
    val seriesNonTrailerExtras = remember(seriesExtraFiles, seriesTrailerItems) {
        nonTrailerExtraFiles(seriesExtraFiles, seriesTrailerItems)
    }
    val selectedSeason = state.seasons.firstOrNull { it.seasonNumber == state.selectedSeasonNumber }
    val selectedSeasonExtraFiles = remember(selectedSeason?.extras) {
        mergedExtraFiles(null, selectedSeason?.extras)
    }
    val selectedSeasonTrailerItems = remember(selectedSeason?.trailers, selectedSeason?.trailerUrl, selectedSeasonExtraFiles, selectedSeason?.id) {
        buildTrailerItems(selectedSeason?.trailers, selectedSeason?.trailerUrl, selectedSeasonExtraFiles, selectedSeason?.id)
    }
    val selectedSeasonNonTrailerExtras = remember(selectedSeasonExtraFiles, selectedSeasonTrailerItems) {
        nonTrailerExtraFiles(selectedSeasonExtraFiles, selectedSeasonTrailerItems)
    }
    val episodesWithExtras = remember(state.episodes) {
        state.episodes.filter { episode ->
            val extras = mergedExtraFiles(null, episode.extras)
            val trailers = buildTrailerItems(episode.trailers, episode.trailerUrl, extras, episode.id)
            extras.isNotEmpty() || trailers.isNotEmpty()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "tvshow_detail_view" },
    ) {
        val fanartUrl = getFanartUrl(tvShow)

        @OptIn(ExperimentalFoundationApi::class)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 0.dp),
        ) {
            item {
                TvNativeHeroSection(
                    tvShow = tvShow,
                    fanartUrl = fanartUrl,
                    modifier = Modifier.bringIntoViewResponder(TvNoOpBringIntoViewResponder),
                )
            }

            item {
                TvNativePlaybackSection(
                    state = state,
                    onPlay = ::playFromResumeOrFirst,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatched = onToggleWatched,
                    onConvertClick = { showSeriesConvertDialog = true },
                    onIdentifyClick = { showIdentifyDialog = true },
                    onDeleteClick = { showDeleteDialog = true },
                    playButtonModifier = Modifier.focusRequester(playButtonFocusRequester),
                )
            }

            if (!tvShow.overview.isNullOrBlank()) {
                item {
                    TvNativeOverviewSection(
                        text = tvShow.overview!!,
                        contentDescription = "tvshow_overview",
                    )
                }
            }

            if (!tvShow.cast.isNullOrEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.cast))
                }
                item {
                    CastRow(
                        cast = tvShow.cast!!,
                        onPersonClick = onPersonClick,
                    )
                }
            }

            val hasCrewData = !tvShow.directors.isNullOrEmpty() ||
                    !tvShow.writers.isNullOrEmpty() ||
                    !tvShow.crew.isNullOrEmpty()
            if (hasCrewData) {
                item {
                    SectionTitle(stringResource(R.string.crew))
                }
                item {
                    TvCrewSection(
                        directors = tvShow.directors,
                        writers = tvShow.writers,
                        crew = tvShow.crew,
                        onPersonClick = onPersonClick,
                    )
                }
            }

            if (state.similarItems.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.similar))
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.similarItems, key = { it.id }) { item ->
                            MediaCard(
                                title = item.title,
                                posterUrl = getPosterUrl(item),
                                year = item.year,
                                endYear = item.endYear,
                                modifier = Modifier.width(140.dp),
                                onClick = { onSimilarClick(item.id) },
                            )
                        }
                    }
                }
            }

            if (seriesTrailerItems.isNotEmpty() || seriesNonTrailerExtras.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.extras))
                }
                item {
                    TvExtraMediaSection(
                        ownerType = "series",
                        ownerId = tvShow.id,
                        files = seriesNonTrailerExtras,
                        trailers = seriesTrailerItems,
                        onPlayExtra = ::playExtra,
                        onOpenOnlineTrailer = ::openOnlineTrailer,
                        contentDescriptionPrefix = "tvshow",
                    )
                }
            }

            if (state.seasons.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                    SeasonSelector(
                        seasons = state.seasons,
                        selectedSeason = state.selectedSeasonNumber,
                        onSelectSeason = onSelectSeason,
                    )
                }

                if (selectedSeason != null && (!selectedSeason.posterPath.isNullOrBlank() || !selectedSeason.overview.isNullOrBlank())) {
                    item {
                        TvSeasonInfoPanel(
                            season = selectedSeason,
                            buildImageUrl = buildImageUrl,
                        )
                    }
                }

                if (selectedSeasonTrailerItems.isNotEmpty() || selectedSeasonNonTrailerExtras.isNotEmpty()) {
                    item {
                        SectionTitle(selectedSeason?.name ?: stringResource(R.string.season_number, state.selectedSeasonNumber))
                    }
                    item {
                        TvExtraMediaSection(
                            ownerType = "season",
                            ownerId = selectedSeason?.id,
                            files = selectedSeasonNonTrailerExtras,
                            trailers = selectedSeasonTrailerItems,
                            onPlayExtra = ::playExtra,
                            onOpenOnlineTrailer = ::openOnlineTrailer,
                            contentDescriptionPrefix = "tvshow_season",
                        )
                    }
                }

                item {
                    SpoilerToggleRow(
                        showSpoilers = showSpoilers,
                        onToggle = { showSpoilers = !showSpoilers },
                    )
                }

                if (state.isLoadingEpisodes) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = LumiPrimary)
                        }
                    }
                } else {
                    if (showSpoilers) {
                        item {
                            SpoilerEpisodeCarousel(
                                episodes = state.episodes,
                                showTitle = tvShow.title,
                                stillPathMap = state.episodeStillPathMap,
                                buildImageUrl = buildImageUrl,
                                onPlayEpisode = ::playEpisode,
                            )
                        }
                    } else {
                        item {
                            EpisodeCodeGrid(
                                episodes = state.episodes,
                                onPlayEpisode = ::playEpisode,
                            )
                        }
                    }

                    if (episodesWithExtras.isNotEmpty()) {
                        item {
                            TvEpisodeExtraMediaList(
                                episodes = episodesWithExtras,
                                showTitle = tvShow.title,
                                onPlayExtra = ::playExtra,
                                onOpenOnlineTrailer = ::openOnlineTrailer,
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        if (showDeleteDialog) {
            TvDeleteConfirmDialog(
                title = tvShow.title,
                isDeleting = state.isDeleting,
                onConfirm = onDelete,
                onDismiss = { showDeleteDialog = false },
            )
        }

        if (showIdentifyDialog) {
            TvIdentifyDialog(
                currentTitle = tvShow.title,
                currentYear = tvShow.year,
                isSearching = state.isSearchingMetadata,
                searchResults = state.metadataSearchResults,
                isUpdating = state.isUpdatingMetadata,
                onSearch = onSearchMetadata,
                onSelect = onApplyMetadata,
                onDismiss = {
                    showIdentifyDialog = false
                    onClearMetadataSearch()
                },
                buildImageUrl = buildImageUrl,
            )
        }

        if (showSeriesConvertDialog) {
            SeriesConvertDialog(
                selectedSeasonNumber = state.selectedSeasonNumber,
                isSubmitting = state.isCreatingSeriesConvert,
                onConfirm = { seasonNumber, unwatchedOnly ->
                    onCreateSeriesConvertTasks(seasonNumber, unwatchedOnly)
                    showSeriesConvertDialog = false
                },
                onDismiss = { showSeriesConvertDialog = false },
            )
        }
    }
}

@Composable
private fun TvNativeHeroSection(
    tvShow: MediaItemDto,
    fanartUrl: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(430.dp)
            .then(modifier),
    ) {
        LumiImage(
            model = fanartUrl,
            contentDescription = tvShow.title,
            placeholderKind = LumiImagePlaceholderKind.BACKDROP,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            backgroundColor = LumiSurfaceVariant,
            iconSize = 72.dp,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            LumiBackground.copy(alpha = 0.08f),
                            LumiBackground.copy(alpha = 0.48f),
                            LumiBackground,
                        ),
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LumiBackground.copy(alpha = 0.68f),
                            Color.Transparent,
                            LumiBackground.copy(alpha = 0.30f),
                        ),
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = tvShow.title,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 39.sp,
                ),
                color = LumiOnSurface,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (tvShow.originalTitle != null && tvShow.originalTitle != tvShow.title) {
                Text(
                    text = tvShow.originalTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tvShow.rating?.takeIf { it > 0 }?.let { TvNativeRatingMeta(it) }
                tvShow.year?.let {
                    if (tvShow.endYear != null && tvShow.endYear != it) {
                        TvNativeMetaText("$it - ${tvShow.endYear}")
                    } else {
                        TvNativeMetaText(it.toString())
                    }
                }
                tvShow.seasonCount?.let { TvNativeMetaText("${stringResource(R.string.seasons)} $it") }
                tvShow.certification?.takeIf { it.isNotBlank() }?.let { TvNativeMetaPill(it) }
                tvShow.genres?.firstOrNull()?.let { TvNativeMetaText(it) }
            }
        }
    }
}

@Composable
private fun TvNativePlaybackSection(
    state: TvShowDetailState,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onConvertClick: () -> Unit,
    onIdentifyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    playButtonModifier: Modifier = Modifier,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val resumeInfo = state.resumeInfo
            val resumeEpisode = resumeInfo?.episode
            val playLabel = when (resumeInfo?.type) {
                "inProgress" -> stringResource(R.string.continue_episode, resumeInfo.episode?.seasonNumber ?: 0, resumeInfo.episode?.episodeNumber ?: 0)
                "nextEpisode" -> stringResource(R.string.next_episode, resumeInfo.episode?.seasonNumber ?: 0, resumeInfo.episode?.episodeNumber ?: 0)
                "completed" -> stringResource(R.string.play_from_start)
                else -> stringResource(R.string.play)
            }
            TvFocusableButton(
                text = playLabel,
                icon = Icons.Default.PlayArrow,
                onClick = onPlay,
                isPrimary = true,
                modifier = playButtonModifier.semantics { contentDescription = "play_button" },
            )
            TvDetailCastIconButton(
                mediaFileId = resumeEpisode?.fileId ?: state.episodes.firstOrNull()?.bestFile?.id,
                startPosition = resumeEpisode
                    ?.position
                    ?.takeIf { resumeInfo?.type == "inProgress" && it > 0 }
                    ?: 0.0,
            )
            TvFocusableIconButton(
                icon = if (state.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "favorite_button",
                onClick = onToggleFavorite,
                tint = if (state.isFavorite) LumiError else LumiOnSurface,
            )
            TvFocusableIconButton(
                icon = if (state.isCreatingSeriesConvert) Icons.Default.Sync else Icons.Default.Movie,
                contentDescription = "series_convert_button",
                onClick = onConvertClick,
                tint = if (state.isCreatingSeriesConvert) LumiOnSurfaceVariant else LumiOnSurface,
                enabled = !state.isCreatingSeriesConvert,
            )
            TvFocusableIconButton(
                icon = if (state.isWatched) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = "watched_button",
                onClick = onToggleWatched,
                tint = if (state.isWatched) LumiSuccess else LumiOnSurface,
            )
            TvFocusableIconButton(
                icon = Icons.Default.FindReplace,
                contentDescription = "identify_button",
                onClick = onIdentifyClick,
            )
            TvFocusableIconButton(
                icon = Icons.Default.Delete,
                contentDescription = "delete_button",
                onClick = onDeleteClick,
                tint = LumiError,
            )
        }
    }
}

@Composable
private fun TvDetailCastIconButton(
    mediaFileId: String?,
    startPosition: Double,
) {
    val castSession: CastSessionViewModel = hiltViewModel()
    val castState by castSession.state.collectAsState()
    var showCastDialog by remember { mutableStateOf(false) }
    val isCasting = castState.castingDeviceId != null

    TvFocusableIconButton(
        icon = if (isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
        contentDescription = stringResource(R.string.cast_to_device),
        onClick = {
            if (isCasting) {
                castSession.stopCasting()
            } else {
                showCastDialog = true
            }
        },
        tint = if (isCasting) LumiPrimary else LumiOnSurface,
        enabled = mediaFileId != null,
    )

    if (showCastDialog && mediaFileId != null) {
        CastDeviceDialogContent(
            castSession = castSession,
            mediaFileId = mediaFileId,
            startPosition = startPosition,
            onDismiss = { showCastDialog = false },
        )
    }
}

@Composable
private fun SeriesConvertDialog(
    selectedSeasonNumber: Int,
    isSubmitting: Boolean,
    onConfirm: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var range by remember(selectedSeasonNumber) { mutableStateOf("season") }
    var unwatchedOnly by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        title = { Text(stringResource(R.string.create_conversion)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.convert_range),
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiOnSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "series_convert_range_season" }
                        .clickable { range = "season" }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = range == "season",
                        onClick = { range = "season" },
                        modifier = Modifier.semantics { contentDescription = "series_convert_range_season_radio" },
                    )
                    Text(stringResource(R.string.convert_current_season, selectedSeasonNumber))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "series_convert_range_series" }
                        .clickable { range = "series" }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = range == "series",
                        onClick = { range = "series" },
                        modifier = Modifier.semantics { contentDescription = "series_convert_range_series_radio" },
                    )
                    Text(stringResource(R.string.convert_full_series))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "series_convert_unwatched_only_row" }
                        .clickable { unwatchedOnly = !unwatchedOnly }
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = unwatchedOnly,
                        onCheckedChange = { unwatchedOnly = it },
                        modifier = Modifier.semantics { contentDescription = "series_convert_unwatched_only_checkbox" },
                    )
                    Text(stringResource(R.string.convert_unwatched_only))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                modifier = Modifier.semantics { contentDescription = "series_convert_confirm_button" },
                onClick = {
                    onConfirm(
                        if (range == "season") selectedSeasonNumber else null,
                        unwatchedOnly,
                    )
                },
            ) {
                Text(stringResource(R.string.create_conversion))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = onDismiss,
                modifier = Modifier.semantics { contentDescription = "series_convert_cancel_button" },
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun TvNativeOverviewSection(
    text: String,
    contentDescription: String,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 27.sp),
            color = LumiOnSurface.copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

@Composable
private fun TvSeasonInfoPanel(
    season: SeasonDto,
    buildImageUrl: (String?) -> String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 10.dp)
            .background(LumiSurface.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val posterUrl = buildImageUrl(season.posterPath) ?: season.posterPath
        LumiImage(
            model = posterUrl,
            contentDescription = season.name,
            placeholderKind = LumiImagePlaceholderKind.POSTER,
            modifier = Modifier
                .width(86.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
            backgroundColor = LumiSurfaceVariant,
            iconSize = 32.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = season.name ?: stringResource(R.string.season_number, season.seasonNumber),
                style = MaterialTheme.typography.titleMedium,
                color = LumiOnSurface,
                fontWeight = FontWeight.Bold,
            )
            season.episodeCount?.let {
                Text(
                    text = stringResource(R.string.episode_count, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
            if (!season.overview.isNullOrBlank()) {
                Text(
                    text = season.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurface.copy(alpha = 0.82f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SpoilerToggleRow(
    showSpoilers: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 12.dp)
            .background(LumiSurfaceVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .semantics { contentDescription = "show_spoilers_toggle" }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            Icons.Default.Visibility,
            contentDescription = null,
            tint = LumiOnSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(R.string.show_spoilers),
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = showSpoilers,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = LumiPrimary),
        )
    }
}

private fun mergedExtraFiles(
    files: List<MediaFileDto>?,
    extras: List<MediaFileDto>?,
): List<MediaFileDto> {
    val seen = mutableSetOf<String>()
    return (extras.orEmpty() + files.orEmpty().filter { it.isExtra == true })
        .filter { seen.add(it.id) }
}

private fun buildTrailerItems(
    trailers: List<MediaTrailerDto>?,
    trailerUrl: String?,
    extraFiles: List<MediaFileDto>,
    ownerId: String?,
): List<MediaTrailerDto> {
    val items = trailers.orEmpty().toMutableList()
    val seenLocalFileIds = items.mapNotNull { it.fileId }.toMutableSet()
    extraFiles
        .filter { isTrailerExtraType(it.extraType) && seenLocalFileIds.add(it.id) }
        .forEach { file ->
            items += MediaTrailerDto(
                id = "local:${file.id}",
                source = "local",
                title = file.fileName,
                mediaItemId = file.mediaItemId ?: ownerId,
                fileId = file.id,
                url = null,
                extraType = "trailer",
                resolution = file.resolution,
                duration = file.duration?.toInt(),
            )
        }

    val safeTrailerUrl = trailerUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    if (safeTrailerUrl != null && items.none { it.url == safeTrailerUrl }) {
        items += MediaTrailerDto(
            id = "online:$safeTrailerUrl",
            source = "online",
            title = null,
            mediaItemId = ownerId,
            fileId = null,
            url = safeTrailerUrl,
            extraType = "trailer",
            resolution = null,
            duration = null,
        )
    }

    return items
}

private fun nonTrailerExtraFiles(
    files: List<MediaFileDto>,
    trailers: List<MediaTrailerDto>,
): List<MediaFileDto> {
    val trailerFileIds = trailers.mapNotNull { it.fileId }.toSet()
    return files.filter { it.id !in trailerFileIds && !isTrailerExtraType(it.extraType) }
}

@Composable
private fun TvExtraMediaSection(
    ownerType: String,
    ownerId: String?,
    files: List<MediaFileDto>,
    trailers: List<MediaTrailerDto>,
    onPlayExtra: (String, String?, String) -> Unit,
    onOpenOnlineTrailer: (String) -> Unit,
    contentDescriptionPrefix: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp)
            .semantics { contentDescription = "${contentDescriptionPrefix}_extra_section" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        trailers.forEach { trailer ->
            TvTrailerRow(
                trailer = trailer,
                ownerType = ownerType,
                ownerId = ownerId,
                onPlayExtra = onPlayExtra,
                onOpenOnlineTrailer = onOpenOnlineTrailer,
                contentDescriptionPrefix = contentDescriptionPrefix,
            )
        }
        files.forEach { file ->
            TvExtraFileRow(
                file = file,
                ownerType = ownerType,
                ownerId = file.mediaItemId ?: ownerId,
                onPlayExtra = onPlayExtra,
                contentDescriptionPrefix = contentDescriptionPrefix,
            )
        }
    }
}

@Composable
private fun TvEpisodeExtraMediaList(
    episodes: List<EpisodeDto>,
    showTitle: String?,
    onPlayExtra: (String, String?, String) -> Unit,
    onOpenOnlineTrailer: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionTitle(stringResource(R.string.extras))
        episodes.forEach { episode ->
            val extraFiles = mergedExtraFiles(null, episode.extras)
            val trailers = buildTrailerItems(episode.trailers, episode.trailerUrl, extraFiles, episode.id)
            val nonTrailerExtras = nonTrailerExtraFiles(extraFiles, trailers)
            Text(
                text = getEpisodeDisplayTitle(episode.title, episode.seasonNumber, episode.episodeNumber, showTitle),
                style = MaterialTheme.typography.labelLarge,
                color = LumiOnSurfaceVariant,
                modifier = Modifier.padding(horizontal = 36.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TvExtraMediaSection(
                ownerType = "episode",
                ownerId = episode.id,
                files = nonTrailerExtras,
                trailers = trailers,
                onPlayExtra = onPlayExtra,
                onOpenOnlineTrailer = onOpenOnlineTrailer,
                contentDescriptionPrefix = "tvshow_episode_${episode.id}",
            )
        }
    }
}

@Composable
private fun TvTrailerRow(
    trailer: MediaTrailerDto,
    ownerType: String,
    ownerId: String?,
    onPlayExtra: (String, String?, String) -> Unit,
    onOpenOnlineTrailer: (String) -> Unit,
    contentDescriptionPrefix: String,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LumiSurfaceHigh.copy(alpha = 0.82f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.PlayCircle,
                contentDescription = null,
                tint = LumiPrimary,
                modifier = Modifier.size(28.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val detail = listOfNotNull(
                    if (trailer.source == "online") stringResource(R.string.online_trailer) else stringResource(R.string.local_trailer),
                    trailer.resolution?.takeIf { it.isNotBlank() },
                    trailer.duration?.takeIf { it > 0 }?.toLong()?.formatDuration(),
                ).joinToString(" · ")
                Text(
                    text = trailer.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.trailers),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvFocusableButton(
                text = stringResource(R.string.play_trailer),
                icon = Icons.Default.PlayArrow,
                onClick = {
                    trailer.fileId?.let { fileId ->
                        onPlayExtra(ownerType, trailer.mediaItemId ?: ownerId, fileId)
                    } ?: trailer.url?.let(onOpenOnlineTrailer)
                },
                modifier = Modifier.semantics { contentDescription = "${contentDescriptionPrefix}_trailer_${trailer.id}" },
            )
        }
    }
}

@Composable
private fun TvExtraFileRow(
    file: MediaFileDto,
    ownerType: String,
    ownerId: String?,
    onPlayExtra: (String, String?, String) -> Unit,
    contentDescriptionPrefix: String,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LumiSurfaceHigh.copy(alpha = 0.82f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = LumiSurfaceVariant,
            ) {
                Text(
                    text = stringResource(extraTypeStringRes(file.extraType)),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val detail = listOfNotNull(
                    file.resolution?.takeIf { it.isNotBlank() },
                    file.duration?.takeIf { it > 0 }?.toLong()?.formatDuration(),
                ).joinToString(" · ")
                Text(
                    text = detail.ifBlank { file.fileName ?: stringResource(R.string.extras) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                file.fileName?.takeIf { it.isNotBlank() && it != detail }?.let { fileName ->
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TvFocusableButton(
                text = stringResource(R.string.play_extra),
                icon = Icons.Default.PlayArrow,
                onClick = { onPlayExtra(ownerType, ownerId, file.id) },
                modifier = Modifier.semantics { contentDescription = "${contentDescriptionPrefix}_extra_${file.id}" },
            )
        }
    }
}

@Composable
private fun EpisodeCodeGrid(
    episodes: List<EpisodeDto>,
    onPlayEpisode: (EpisodeDto) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp),
    ) {
        val columnCount = if (maxWidth > 720.dp) 8 else 5
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            episodes.chunked(columnCount).forEach { rowEpisodes ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowEpisodes.forEach { episode ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LumiSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clickable { onPlayEpisode(episode) }
                                .semantics { contentDescription = "episode_row_${episode.id}" },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = episodeCode(episode),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LumiOnSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    repeat(columnCount - rowEpisodes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpoilerEpisodeCarousel(
    episodes: List<EpisodeDto>,
    showTitle: String,
    stillPathMap: Map<Int, String>,
    buildImageUrl: (String?) -> String?,
    onPlayEpisode: (EpisodeDto) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        modifier = Modifier.semantics { contentDescription = "episode_spoiler_list" },
    ) {
        items(episodes, key = { it.id }) { episode ->
            SpoilerEpisodeCard(
                episode = episode,
                showTitle = showTitle,
                fallbackImageUrl = stillPathMap[episode.episodeNumber],
                buildImageUrl = buildImageUrl,
                onClick = { onPlayEpisode(episode) },
            )
        }
    }
}

@Composable
private fun SpoilerEpisodeCard(
    episode: EpisodeDto,
    showTitle: String,
    fallbackImageUrl: String?,
    buildImageUrl: (String?) -> String?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(320.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LumiSurface)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "episode_row_${episode.id}" }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val rawImageUrl = episode.thumbnailPath ?: fallbackImageUrl
        val imageUrl = buildImageUrl(rawImageUrl) ?: rawImageUrl
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(LumiSurfaceVariant),
        ) {
            LumiImage(
                model = imageUrl,
                contentDescription = getEpisodeDisplayTitle(episode.title, episode.seasonNumber, episode.episodeNumber, showTitle),
                placeholderKind = LumiImagePlaceholderKind.THUMBNAIL,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
                iconSize = 34.dp,
            )
        }
        Text(
            text = episodeCode(episode),
            style = MaterialTheme.typography.headlineSmall,
            color = LumiOnSurface,
            fontWeight = FontWeight.Bold,
        )
        if (!episode.overview.isNullOrBlank()) {
            Text(
                text = episode.overview,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurface.copy(alpha = 0.84f),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = getEpisodeDisplayTitle(episode.title, episode.seasonNumber, episode.episodeNumber, showTitle),
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvNativeRatingMeta(rating: Double) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Star,
            contentDescription = null,
            tint = LumiPrimary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "%.1f".format(rating),
            style = MaterialTheme.typography.bodyLarge,
            color = LumiOnSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TvNativeMetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = LumiOnSurface,
        maxLines = 1,
    )
}

@Composable
private fun TvNativeMetaPill(text: String) {
    Box(
        modifier = Modifier.border(1.dp, LumiOnSurfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(5.dp)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

private fun episodeCode(episode: EpisodeDto): String {
    return "S${episode.seasonNumber.toString().padStart(2, '0')}E${episode.episodeNumber.toString().padStart(2, '0')}"
}

@Composable
private fun SeasonSelector(
    seasons: List<SeasonDto>,
    selectedSeason: Int,
    onSelectSeason: (Int) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(seasons, key = { it.seasonNumber }) { season ->
            val isSelected = season.seasonNumber == selectedSeason
            val isFocused = remember { mutableStateOf(false) }
            val animatedScale by animateFloatAsState(
                targetValue = if (isFocused.value) 1.05f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "season-chip-scale",
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = when {
                    isSelected -> LumiPrimary
                    isFocused.value -> LumiSurfaceHigh
                    else -> LumiSurfaceVariant
                },
                modifier = Modifier
                    .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
                    .onFocusChanged { isFocused.value = it.isFocused }
                    .focusable()
                    .semantics { contentDescription = "tv_season_${season.seasonNumber}" }
                    .clickable { onSelectSeason(season.seasonNumber) }
                    .then(
                        if (isFocused.value && !isSelected) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(24.dp))
                        else Modifier
                    ),
            ) {
                Text(
                    text = season.name ?: stringResource(R.string.season_number, season.seasonNumber),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) Color.White else LumiOnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: EpisodeDto,
    showTitle: String? = null,
    fallbackImageUrl: String? = null,
    buildImageUrl: (String?) -> String?,
    readyConvertCount: Int = 0,
    isCreatingConvert: Boolean = false,
    onConvert: () -> Unit,
    onDownloadConverted: () -> Unit,
    onClick: () -> Unit,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused.value) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "episode-card-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .semantics { contentDescription = "episode_row_${episode.id}" }
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .background(
                if (isFocused.value) LumiSurfaceHigh.copy(alpha = 0.5f) else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 36.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(LumiSurfaceVariant),
        ) {
            val rawImageUrl = episode.thumbnailPath ?: fallbackImageUrl
            val imageUrl = buildImageUrl(rawImageUrl) ?: rawImageUrl
            LumiImage(
                model = imageUrl,
                contentDescription = getEpisodeDisplayTitle(episode.title, episode.seasonNumber, episode.episodeNumber, showTitle),
                placeholderKind = LumiImagePlaceholderKind.THUMBNAIL,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
                iconSize = 34.dp,
            )

            val epProgress = episode.computedWatchProgress
            if (epProgress != null && epProgress > 0.0 && epProgress < 1.0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(LumiBackground.copy(alpha = 0.5f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(epProgress.toFloat())
                            .fillMaxHeight()
                            .background(LumiPrimary),
                    )
                }
            }

            if (episode.isWatched == true) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = LumiSuccess,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.episode_number, episode.episodeNumber),
                style = MaterialTheme.typography.labelMedium,
                color = LumiOnSurfaceVariant,
            )
            Text(
                text = getEpisodeDisplayTitle(episode.title, episode.seasonNumber, episode.episodeNumber, showTitle),
                style = MaterialTheme.typography.titleMedium,
                color = LumiOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                episode.runtime?.let {
                    Text(
                        text = it.toLong().formatDuration(),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurfaceVariant,
                    )
                }
                episode.rating?.let {
                    Text(
                        text = "⭐ %.1f".format(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiPrimary,
                    )
                }
                if (episode.bestFile?.isHDR == true) {
                    Text(
                        text = "HDR",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFA000),
                        modifier = Modifier
                            .background(Color(0xFFFFA000).copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (episode.bestFile?.isDolbyVision == true) {
                    Text(
                        text = "DV",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9C27B0),
                        modifier = Modifier
                            .background(Color(0xFF9C27B0).copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            if (!episode.overview.isNullOrBlank()) {
                Text(
                    text = episode.overview!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurface.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TvFocusableIconButton(
                icon = if (isCreatingConvert) Icons.Default.Sync else Icons.Default.Movie,
                contentDescription = stringResource(R.string.create_conversion),
                onClick = onConvert,
                tint = if (isCreatingConvert) LumiOnSurfaceVariant else LumiOnSurface,
                enabled = episode.bestFile?.id != null && !isCreatingConvert,
            )
            TvFocusableIconButton(
                icon = Icons.Default.Download,
                contentDescription = stringResource(R.string.download_converted_file),
                onClick = onDownloadConverted,
                tint = if (readyConvertCount > 0) LumiSuccess else LumiOnSurfaceVariant,
                enabled = readyConvertCount > 0,
            )
            Icon(
                Icons.Default.PlayCircleOutline,
                contentDescription = stringResource(R.string.play),
                tint = LumiPrimary,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}


private fun buildQuickCreditsLines(
    directors: List<CrewMemberDto>?,
    writers: List<CrewMemberDto>?,
    cast: List<CastMemberDto>?,
): List<String> = buildList {
    if (!directors.isNullOrEmpty()) {
        val label = if (directors.size == 1) "Director" else "Directors"
        add("$label: ${directors.take(3).joinToString(", ") { it.name }}")
    }
    if (!writers.isNullOrEmpty()) {
        val label = if (writers.size == 1) "Writer" else "Writers"
        add("$label: ${writers.take(3).joinToString(", ") { it.name }}")
    }
    if (!cast.isNullOrEmpty()) {
        add("Stars: ${cast.take(3).joinToString(", ") { it.name }}")
    }
}


@Composable
private fun TvCrewSection(
    directors: List<CrewMemberDto>?,
    writers: List<CrewMemberDto>?,
    crew: List<CrewMemberDto>?,
    onPersonClick: (String) -> Unit,
) {
    val allCrew = buildList {
        directors?.forEach { add(it) }
        writers?.forEach { member ->
            if (none { it.name == member.name }) add(member)
        }
        crew?.let { crewList ->
            val priorityJobs = listOf("Producer", "Executive Producer", "Cinematographer", "Composer", "Editor")
            val existingNames = map { it.name }.toSet()
            crewList.filter { member ->
                member.name !in existingNames &&
                        priorityJobs.any { it.equals(member.job, ignoreCase = true) }
            }.forEach { add(it) }
        }
    }

    if (allCrew.isEmpty()) return

    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(allCrew.take(20), key = { "${it.name}_${it.job}" }) { member ->
            TvCrewCard(
                member = member,
                onClick = {
                    val id = member.id
                    if (id != null) onPersonClick(id)
                },
            )
        }
    }
}

@Composable
private fun TvCrewCard(
    member: CrewMemberDto,
    onClick: () -> Unit,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused.value) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv-crew-card-scale",
    )

    Column(
        modifier = Modifier
            .width(90.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .semantics { contentDescription = "tv_crew_${member.id ?: member.name.hashCode()}" }
            .clickable(onClick = onClick)
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TvPersonAvatar(
            profilePath = member.profilePath,
            name = member.name,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium,
            color = LumiOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        member.job?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = LumiOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


@Composable
private fun TvFocusableButton(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused.value) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv-focusable-button-scale",
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
            isDanger && isFocused.value -> LumiError.copy(alpha = 0.9f)
            isDanger -> LumiError.copy(alpha = 0.7f)
            isPrimary && isFocused.value -> LumiPrimaryLight
            isPrimary -> LumiPrimary
            isFocused.value -> LumiSurfaceHigh
            else -> LumiSurfaceVariant
        },
        modifier = modifier
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .then(
                if (isFocused.value) Modifier.border(1.dp, if (isDanger) LumiError else LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isPrimary || isDanger) LumiOnPrimary else LumiOnSurface,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (isPrimary || isDanger) LumiOnPrimary else LumiOnSurface,
            )
        }
    }
}

@Composable
private fun TvFocusableIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    tint: Color = LumiOnSurface,
    enabled: Boolean = true,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (enabled && isFocused.value) 1.1f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv-focusable-icon-button-scale",
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled && isFocused.value) LumiSurfaceHigh else LumiSurfaceVariant,
        modifier = Modifier
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
                alpha = if (enabled) 1f else 0.45f
            }
            .onFocusChanged { isFocused.value = enabled && it.isFocused }
            .focusable(enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .then(
                if (enabled && isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            ),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .padding(8.dp)
                .size(18.dp),
        )
    }
}


@Composable
private fun TvPersonAvatar(
    profilePath: String?,
    name: String,
    size: Int = 80,
    buildImageUrl: ((String?) -> String?)? = null,
) {
    val imageUrl = profilePath?.let { path ->
        buildImageUrl?.invoke(path) ?: path
    }
    LumiImage(
        model = imageUrl,
        contentDescription = name,
        placeholderKind = LumiImagePlaceholderKind.AVATAR,
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape),
        contentScale = ContentScale.Crop,
        backgroundColor = LumiSurfaceVariant,
        iconSize = (size * 0.5f).dp,
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = LumiOnSurface,
        modifier = Modifier.padding(start = 36.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun TvHeroPill(text: String) {
    Box(
        modifier = Modifier
            .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 0.3.sp,
            ),
            color = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CastRow(
    cast: List<CastMemberDto>,
    onPersonClick: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cast.take(20), key = { it.id ?: it.name }) { member ->
            CastCard(
                member = member,
                onClick = {
                    val id = member.imdbId ?: member.tmdbId?.toString() ?: member.id
                    if (id != null) onPersonClick(id)
                },
            )
        }
    }
}

@Composable
private fun CastCard(
    member: CastMemberDto,
    onClick: () -> Unit,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused.value) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv-cast-card-scale",
    )

    Column(
        modifier = Modifier
            .width(90.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .semantics { contentDescription = "tv_cast_${member.id ?: member.tmdbId ?: member.name.hashCode()}" }
            .clickable(onClick = onClick)
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TvPersonAvatar(
            profilePath = member.profilePath,
            name = member.name,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium,
            color = LumiOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = member.character?.takeIf { it.isNotBlank() } ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = LumiOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


@Composable
private fun TvDeleteConfirmDialog(
    title: String,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LumiSurface,
            modifier = Modifier.widthIn(max = 480.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.delete_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = LumiOnSurface,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.delete_tvshow_confirm, title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumiOnSurface.copy(alpha = 0.85f),
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            color = LumiPrimary,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.deleting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumiOnSurfaceVariant,
                        )
                    } else {
                        TvFocusableButton(
                            text = stringResource(R.string.cancel),
                            onClick = onDismiss,
                        )
                        TvFocusableButton(
                            text = stringResource(R.string.delete),
                            icon = Icons.Default.Delete,
                            onClick = onConfirm,
                            isDanger = true,
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun TvIdentifyDialog(
    currentTitle: String,
    currentYear: Int?,
    isSearching: Boolean,
    searchResults: List<MetadataSearchResultDto>,
    isUpdating: Boolean,
    onSearch: (String, Int?) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    buildImageUrl: (String?) -> String?,
) {
    var searchQuery by remember { mutableStateOf(currentTitle) }

    LaunchedEffect(Unit) {
        onSearch(currentTitle, null)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LumiSurface,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .heightIn(max = 500.dp)
                .semantics { contentDescription = "metadata_identify_dialog" },
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.identify_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = LumiOnSurface,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LumiSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = LumiOnSurface,
                                fontSize = 14.sp,
                            ),
                            cursorBrush = SolidColor(LumiPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "metadata_identify_search_input" }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.identify_search_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LumiOnSurfaceVariant,
                                    )
                                }
                                innerTextField()
                            },
                        )
                    }

                    TvFocusableIconButton(
                        icon = Icons.Default.Search,
                        contentDescription = stringResource(R.string.search),
                        onClick = { onSearch(searchQuery, null) },
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                when {
                    isSearching || isUpdating -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(200.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = LumiPrimary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isUpdating) stringResource(R.string.identify_updating)
                                    else stringResource(R.string.identify_searching),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LumiOnSurfaceVariant,
                                )
                            }
                        }
                    }
                    searchResults.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.identify_no_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumiOnSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            items(searchResults, key = { it.id }) { result ->
                                TvMetadataResultCard(
                                    result = result,
                                    onClick = { onSelect(result.id) },
                                    buildImageUrl = buildImageUrl,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TvFocusableButton(
                        text = stringResource(R.string.cancel),
                        onClick = onDismiss,
                        modifier = Modifier.semantics { contentDescription = "metadata_identify_cancel" },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvMetadataResultCard(
    result: MetadataSearchResultDto,
    onClick: () -> Unit,
    buildImageUrl: (String?) -> String?,
) {
    val isFocused = remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused.value) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv-metadata-result-scale",
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isFocused.value) LumiSurfaceHigh else LumiSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .semantics { contentDescription = "metadata_identify_result_${result.id}" }
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            ),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val posterUrl = result.posterPath?.let { buildImageUrl(it) }
            LumiImage(
                model = posterUrl,
                contentDescription = null,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier
                    .width(50.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(4.dp)),
                backgroundColor = LumiBackground,
                iconSize = 22.dp,
                contentScale = ContentScale.Crop,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                result.displayYear?.let { year ->
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurfaceVariant,
                    )
                }
                result.voteAverage?.let { vote ->
                    Text(
                        text = "⭐ %.1f".format(vote),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiPrimary,
                    )
                }
                result.overview?.let { overview ->
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurface.copy(alpha = 0.7f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
