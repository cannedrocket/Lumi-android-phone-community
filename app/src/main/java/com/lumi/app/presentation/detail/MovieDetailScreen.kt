package com.lumi.app.presentation.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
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
import com.lumi.app.core.util.formatFileSize
import com.lumi.app.data.remote.dto.*
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.MediaCard
import com.lumi.app.presentation.player.CastDeviceDialogContent
import com.lumi.app.presentation.player.CastSessionViewModel
import com.lumi.app.presentation.theme.*

@OptIn(ExperimentalFoundationApi::class)
private val NoOpBringIntoViewResponder = object : BringIntoViewResponder {
    override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
    override suspend fun bringChildIntoView(localRect: () -> Rect?) {
    }
}

@Composable
fun MovieDetailScreen(
    onNavigateBack: () -> Unit,
    onPlayClick: (String, String, String?, Double?, Int?, Int?, Double?, Boolean) -> Unit,
    onPersonClick: (String) -> Unit,
    onSimilarClick: (String) -> Unit,
    onCollectionClick: (String) -> Unit = {},
    onDeleteSuccess: () -> Unit = {},
    viewModel: MovieDetailViewModel = hiltViewModel(),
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
        state.movie != null -> MovieDetailContent(
            movie = state.movie!!,
            similarItems = state.similarItems,
            isFavorite = state.isFavorite,
            isWatched = state.isWatched,
            isDeleting = state.isDeleting,
            isSearchingMetadata = state.isSearchingMetadata,
            metadataSearchResults = state.metadataSearchResults,
            isUpdatingMetadata = state.isUpdatingMetadata,
            metadataUpdateSuccess = state.metadataUpdateSuccess,
            audioTracks = state.audioTracks,
            subtitleTracks = state.subtitleTracks,
            readyConvertTasks = state.readyConvertTasks,
            isCreatingConvert = state.isCreatingConvert,
            onLoadTracksForFile = viewModel::loadTracksForFile,
            onLoadReadyConvertTasks = viewModel::loadReadyConvertTasks,
            onNavigateBack = onNavigateBack,
            onPlayClick = { fileId, position, audioTrack, subtitleTrack, playbackSpeed ->
                onPlayClick("movie", state.movie!!.id, fileId, position, audioTrack, subtitleTrack, playbackSpeed, false)
            },
            onPlayExtraClick = { fileId ->
                onPlayClick("movie", state.movie!!.id, fileId, null, null, null, null, true)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleWatched = viewModel::toggleWatched,
            onCreateConvertTask = viewModel::createConvertTask,
            onDownloadConverted = viewModel::downloadLatestConverted,
            onDelete = viewModel::deleteMediaItem,
            onSearchMetadata = viewModel::searchMetadata,
            onApplyMetadata = viewModel::applyMetadata,
            onClearMetadataSearch = viewModel::clearMetadataSearch,
            onPersonClick = onPersonClick,
            onSimilarClick = onSimilarClick,
            onCollectionClick = onCollectionClick,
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
                    modifier = Modifier.semantics { contentDescription = "movie_delete_error_ok_button" },
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }
}


@Composable
private fun MovieDetailContent(
    movie: MediaItemDto,
    similarItems: List<MediaItemDto>,
    isFavorite: Boolean,
    isWatched: Boolean,
    isDeleting: Boolean,
    isSearchingMetadata: Boolean,
    metadataSearchResults: List<MetadataSearchResultDto>,
    isUpdatingMetadata: Boolean,
    metadataUpdateSuccess: Boolean,
    audioTracks: List<AudioTrackDto>,
    subtitleTracks: List<SubtitleTrackDto>,
    readyConvertTasks: List<ReadyConvertTaskDto>,
    isCreatingConvert: Boolean,
    onLoadTracksForFile: (String) -> Unit,
    onLoadReadyConvertTasks: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onPlayClick: (String?, Double?, Int?, Int?, Double?) -> Unit,
    onPlayExtraClick: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onCreateConvertTask: (String?) -> Unit,
    onDownloadConverted: () -> Unit,
    onDelete: () -> Unit,
    onSearchMetadata: (String, Int?) -> Unit,
    onApplyMetadata: (String) -> Unit,
    onClearMetadataSearch: () -> Unit,
    onPersonClick: (String) -> Unit,
    onSimilarClick: (String) -> Unit,
    onCollectionClick: (String) -> Unit,
    getPosterUrl: (MediaItemDto) -> String?,
    getFanartUrl: (MediaItemDto) -> String?,
    buildImageUrl: (String?) -> String?,
) {
    val context = LocalContext.current
    var selectedFileIndex by remember { mutableIntStateOf(0) }
    val mainFiles = movie.files?.filter { it.filePath != null && it.isExtra != true } ?: emptyList()
    val extraFiles = remember(movie.files, movie.extras) {
        val seen = mutableSetOf<String>()
        (movie.extras.orEmpty() + movie.files.orEmpty().filter { it.isExtra == true })
            .filter { it.filePath != null }
            .filter { seen.add(it.id) }
    }
    val trailerItems = remember(movie.trailers, extraFiles) {
        val items = movie.trailers.orEmpty().toMutableList()
        val seenLocalFileIds = items.mapNotNull { it.fileId }.toMutableSet()
        extraFiles
            .filter { isTrailerExtraType(it.extraType) && seenLocalFileIds.add(it.id) }
            .forEach { file ->
                items += MediaTrailerDto(
                    id = "local:${file.id}",
                    source = "local",
                    title = file.fileName,
                    mediaItemId = file.mediaItemId ?: movie.id,
                    fileId = file.id,
                    url = null,
                    extraType = "trailer",
                    resolution = file.resolution,
                    duration = file.duration?.toInt(),
                )
            }
        items
    }
    val localTrailerFileIds = remember(trailerItems) {
        trailerItems.mapNotNull { it.fileId }.toSet()
    }
    val nonTrailerExtraFiles = remember(extraFiles, localTrailerFileIds) {
        extraFiles.filter { file ->
            file.id !in localTrailerFileIds && !isTrailerExtraType(file.extraType)
        }
    }
    val currentFile = mainFiles.getOrNull(selectedFileIndex) ?: mainFiles.firstOrNull()

    var selectedAudioTrack by remember { mutableStateOf<Int?>(null) }
    var selectedSubtitleTrack by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedFileIndex) {
        selectedAudioTrack = null
        selectedSubtitleTrack = null
        mainFiles.getOrNull(selectedFileIndex)?.id?.let { fileId ->
            onLoadTracksForFile(fileId)
            onLoadReadyConvertTasks(fileId)
        }
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showIdentifyDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val playButtonFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { playButtonFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    LaunchedEffect(metadataUpdateSuccess) {
        if (metadataUpdateSuccess) {
            showIdentifyDialog = false
            onClearMetadataSearch()
        }
    }

    fun playFromDetail(restart: Boolean) {
        val progress = movie.playbackProgress
        val hasProgress = progress != null &&
            !progress.completed &&
            movie.watchProgress != null &&
            movie.watchProgress >= 0.05 &&
            movie.watchProgress <= 0.95
        val isResumingPlay = hasProgress && !restart
        val fileId = if (isResumingPlay) {
            progress?.fileId ?: currentFile?.id
        } else {
            currentFile?.id
        } ?: return
        onPlayClick(
            fileId,
            if (restart) 0.0 else progress?.position?.takeIf { isResumingPlay && it > 0 },
            if (isResumingPlay) progress?.audioTrack ?: selectedAudioTrack else selectedAudioTrack,
            if (isResumingPlay) progress?.subtitleTrack ?: selectedSubtitleTrack else selectedSubtitleTrack,
            progress?.playbackSpeed?.takeIf { isResumingPlay && it > 0 && it != 1.0 },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "movie_detail_view" },
    ) {
        val fanartUrl = getFanartUrl(movie)

        @OptIn(ExperimentalFoundationApi::class)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 0.dp),
        ) {
            item {
                MovieNativeHeroSection(
                    movie = movie,
                    fanartUrl = fanartUrl,
                    currentFile = currentFile,
                    modifier = Modifier.bringIntoViewResponder(NoOpBringIntoViewResponder),
                )
            }

            if (mainFiles.size > 1) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    FileVersionSelector(
                        files = mainFiles,
                        selectedIndex = selectedFileIndex,
                        onSelect = { selectedFileIndex = it },
                    )
                }
            }

            item {
                MovieNativePlaybackSection(
                    movie = movie,
                    currentFile = currentFile,
                    audioTracks = audioTracks,
                    subtitleTracks = subtitleTracks,
                    selectedAudioTrack = selectedAudioTrack,
                    onAudioTrackSelect = { selectedAudioTrack = it },
                    selectedSubtitleTrack = selectedSubtitleTrack,
                    onSubtitleTrackSelect = { selectedSubtitleTrack = it },
                    isFavorite = isFavorite,
                    isWatched = isWatched,
                    readyConvertTasks = readyConvertTasks,
                    isCreatingConvert = isCreatingConvert,
                    onPlayClick = ::playFromDetail,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatched = onToggleWatched,
                    onCreateConvertTask = { onCreateConvertTask(currentFile?.id) },
                    onDownloadConverted = onDownloadConverted,
                    onIdentifyClick = { showIdentifyDialog = true },
                    onDeleteClick = { showDeleteDialog = true },
                    playButtonModifier = Modifier.focusRequester(playButtonFocusRequester),
                )
            }

            if (!movie.overview.isNullOrBlank()) {
                item {
                    NativeOverviewSection(
                        text = movie.overview!!,
                        contentDescription = "movie_overview",
                    )
                }
            }

            if (trailerItems.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.trailers))
                }
                item {
                    TrailerFilesSection(
                        trailers = trailerItems,
                        onPlayTrailerClick = { trailer ->
                            trailer.fileId?.let(onPlayExtraClick)
                                ?: trailer.url?.let { url ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                        },
                    )
                }
            }

            if (nonTrailerExtraFiles.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.extras))
                }
                item {
                    ExtraFilesSection(
                        files = nonTrailerExtraFiles,
                        onPlayExtraClick = onPlayExtraClick,
                    )
                }
            }

            if (!movie.collections.isNullOrEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.collections))
                }
                item {
                    CollectionsRow(
                        collections = movie.collections!!,
                        onCollectionClick = onCollectionClick,
                    )
                }
            }

            val hasCrewData = !movie.directors.isNullOrEmpty() ||
                    !movie.writers.isNullOrEmpty() ||
                    !movie.crew.isNullOrEmpty()
            if (hasCrewData) {
                item {
                    SectionTitle(stringResource(R.string.crew))
                }
                item {
                    CrewSection(
                        directors = movie.directors,
                        writers = movie.writers,
                        crew = movie.crew,
                        onPersonClick = onPersonClick,
                    )
                }
            }

            if (!movie.cast.isNullOrEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.cast))
                }
                item {
                    CastRow(
                        cast = movie.cast!!,
                        onPersonClick = onPersonClick,
                    )
                }
            }

            if (similarItems.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(R.string.similar))
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(similarItems, key = { it.id }) { item ->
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

            if (currentFile != null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier.focusable()) {
                        MediaDetailsSection(file = currentFile)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        if (showDeleteDialog) {
            DeleteConfirmDialog(
                title = movie.title,
                isMovie = true,
                isDeleting = isDeleting,
                onConfirm = onDelete,
                onDismiss = { showDeleteDialog = false },
            )
        }

        if (showIdentifyDialog) {
            IdentifyDialog(
                currentTitle = movie.title,
                currentYear = movie.year,
                isSearching = isSearchingMetadata,
                searchResults = metadataSearchResults,
                isUpdating = isUpdatingMetadata,
                onSearch = onSearchMetadata,
                onSelect = onApplyMetadata,
                onDismiss = {
                    showIdentifyDialog = false
                    onClearMetadataSearch()
                },
                buildImageUrl = buildImageUrl,
            )
        }
    }
}


@Composable
private fun MovieNativeHeroSection(
    movie: MediaItemDto,
    fanartUrl: String?,
    currentFile: MediaFileDto?,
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
            contentDescription = movie.title,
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

        val progress = movie.watchProgress
        if (progress != null && progress >= 0.05 && progress <= 0.95) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.toFloat())
                    .height(3.dp)
                    .align(Alignment.BottomStart)
                    .background(LumiPrimary),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 39.sp,
                ),
                color = LumiOnSurface,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (movie.originalTitle != null && movie.originalTitle != movie.title) {
                Text(
                    text = movie.originalTitle,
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
                movie.rating?.takeIf { it > 0 }?.let { NativeRatingMeta(it) }
                movie.year?.let { NativeMetaText(it.toString()) }
                movie.runtime?.let { NativeMetaText((it.toLong() * 60L).formatDuration()) }
                movie.certification?.takeIf { it.isNotBlank() }?.let { NativeMetaPill(it) }
                movie.genres?.firstOrNull()?.let { NativeMetaText(it) }
            }
        }
    }
}

@Composable
private fun MovieNativePlaybackSection(
    movie: MediaItemDto,
    currentFile: MediaFileDto?,
    audioTracks: List<AudioTrackDto>,
    subtitleTracks: List<SubtitleTrackDto>,
    selectedAudioTrack: Int?,
    onAudioTrackSelect: (Int) -> Unit,
    selectedSubtitleTrack: Int?,
    onSubtitleTrackSelect: (Int) -> Unit,
    isFavorite: Boolean,
    isWatched: Boolean,
    readyConvertTasks: List<ReadyConvertTaskDto>,
    isCreatingConvert: Boolean,
    onPlayClick: (restart: Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onCreateConvertTask: () -> Unit,
    onDownloadConverted: () -> Unit,
    onIdentifyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    playButtonModifier: Modifier = Modifier,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NativeTechnicalPills(currentFile)

            if (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (audioTracks.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            AudioTrackDropdown(
                                tracks = audioTracks,
                                selectedTrack = selectedAudioTrack,
                                onSelect = onAudioTrackSelect,
                            )
                        }
                    }
                    if (subtitleTracks.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            SubtitleTrackDropdown(
                                tracks = subtitleTracks,
                                selectedTrack = selectedSubtitleTrack,
                                onSelect = onSubtitleTrackSelect,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val progress = movie.playbackProgress
                val hasProgress = progress?.completed == false &&
                    movie.watchProgress != null &&
                    movie.watchProgress >= 0.05 &&
                    movie.watchProgress <= 0.95
                val castStartPosition = progress
                    ?.position
                    ?.takeIf { progress.completed == false && it > 0 }
                    ?: 0.0
                FocusableButton(
                    text = if (hasProgress) {
                        stringResource(R.string.resume_playback, "${(movie.watchProgress!! * 100).toInt()}%")
                    } else {
                        stringResource(R.string.play)
                    },
                    icon = Icons.Default.PlayArrow,
                    onClick = { onPlayClick(false) },
                    isPrimary = true,
                    modifier = playButtonModifier.semantics { contentDescription = "play_button" },
                )
                if (hasProgress) {
                    FocusableIconButton(
                        icon = Icons.Default.Replay,
                        contentDescription = "restart_button",
                        onClick = { onPlayClick(true) },
                    )
                }
                DetailCastIconButton(
                    mediaFileId = currentFile?.id,
                    startPosition = castStartPosition,
                    audioTrack = selectedAudioTrack,
                    subtitleTrack = selectedSubtitleTrack,
                )
                FocusableIconButton(
                    icon = if (isCreatingConvert) Icons.Default.Sync else Icons.Default.Movie,
                    contentDescription = "convert_button",
                    onClick = onCreateConvertTask,
                    tint = if (isCreatingConvert) LumiOnSurfaceVariant else LumiOnSurface,
                    enabled = currentFile != null && !isCreatingConvert,
                )
                FocusableIconButton(
                    icon = Icons.Default.Download,
                    contentDescription = "download_converted_button",
                    onClick = onDownloadConverted,
                    tint = if (readyConvertTasks.isNotEmpty()) LumiSuccess else LumiOnSurfaceVariant,
                    enabled = readyConvertTasks.isNotEmpty(),
                )
                FocusableIconButton(
                    icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "favorite_button",
                    onClick = onToggleFavorite,
                    tint = if (isFavorite) LumiError else LumiOnSurface,
                )
                FocusableIconButton(
                    icon = if (isWatched) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "watched_button",
                    onClick = onToggleWatched,
                    tint = if (isWatched) LumiSuccess else LumiOnSurface,
                )
                FocusableIconButton(
                    icon = Icons.Default.FindReplace,
                    contentDescription = "identify_button",
                    onClick = onIdentifyClick,
                )
                FocusableIconButton(
                    icon = Icons.Default.Delete,
                    contentDescription = "delete_button",
                    onClick = onDeleteClick,
                    tint = LumiError,
                )
            }
        }
    }
}

@Composable
private fun DetailCastIconButton(
    mediaFileId: String?,
    startPosition: Double,
    audioTrack: Int? = null,
    subtitleTrack: Int? = null,
    subtitleDelay: Double? = null,
) {
    val castSession: CastSessionViewModel = hiltViewModel()
    val castState by castSession.state.collectAsState()
    var showCastDialog by remember { mutableStateOf(false) }
    val isCasting = castState.castingDeviceId != null

    FocusableIconButton(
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
            audioTrack = audioTrack,
            subtitleTrack = subtitleTrack,
            subtitleDelay = subtitleDelay,
            onDismiss = { showCastDialog = false },
        )
    }
}

@Composable
private fun NativeTechnicalPills(file: MediaFileDto?) {
    if (file == null) return
    val chips = buildList {
        file.resolution?.takeIf { it.isNotBlank() }?.let { add(it) }
        file.videoCodec?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
        file.audioCodec?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
        file.audioChannels?.let { add("${it}ch") }
        file.fileSize?.let { add(it.formatFileSize()) }
        if (file.isHDR == true) add("HDR")
        if (file.isDolbyVision == true) add("DV")
        file.storageType?.takeIf { it.isNotBlank() && it.lowercase() != "local" }?.let { add(it.uppercase()) }
    }
    if (chips.isEmpty()) return

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { NativeDetailPill(it) }
    }
}

@Composable
private fun NativeOverviewSection(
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
private fun NativeRatingMeta(rating: Double) {
    Row(
        modifier = Modifier.semantics { contentDescription = "movie_rating" },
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
private fun NativeMetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = LumiOnSurface,
        maxLines = 1,
    )
}

@Composable
private fun NativeMetaPill(text: String) {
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

@Composable
private fun NativeDetailPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = LumiSurfaceHigh.copy(alpha = 0.88f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = LumiOnSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun MainInfoSection(
    movie: MediaItemDto,
    isFavorite: Boolean,
    isWatched: Boolean,
    audioTracks: List<AudioTrackDto>,
    subtitleTracks: List<SubtitleTrackDto>,
    selectedAudioTrack: Int?,
    onAudioTrackSelect: (Int) -> Unit,
    selectedSubtitleTrack: Int?,
    onSubtitleTrackSelect: (Int) -> Unit,
    onPlayClick: (restart: Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onNavigateBack: () -> Unit,
    onDeleteClick: () -> Unit,
    onIdentifyClick: () -> Unit,
    posterUrl: String?,
    playButtonModifier: Modifier = Modifier,
    currentFile: MediaFileDto? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                LumiImage(
                    model = posterUrl,
                    contentDescription = movie.title,
                    placeholderKind = LumiImagePlaceholderKind.POSTER,
                    modifier = Modifier
                        .width(200.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp)),
                    backgroundColor = LumiSurfaceVariant,
                    contentScale = ContentScale.Crop,
                )
                val progress = movie.watchProgress
                if (progress != null && progress >= 0.05 && progress <= 0.95) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    LumiBackground.copy(alpha = 0.5f),
                                    RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.toFloat())
                                .fillMaxHeight()
                                .background(
                                    LumiPrimary,
                                    RoundedCornerShape(bottomStart = 12.dp),
                                ),
                        )
                    }
                }
            }

            if (movie.watchProgress != null && movie.watchProgress >= 0.05 && movie.watchProgress <= 0.95) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${(movie.watchProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(24.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.headlineLarge,
                color = LumiOnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (movie.originalTitle != null && movie.originalTitle != movie.title) {
                Text(
                    text = movie.originalTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiOnSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Tagline
            movie.tagline?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"$it\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                movie.year?.let {
                    MetaChip(text = it.toString())
                }
                movie.runtime?.let {
                    MetaChip(text = it.toLong().formatDuration())
                }
                movie.rating?.let {
                    MetaChip(text = "⭐ %.1f".format(it), color = LumiPrimary)
                }
                movie.certification?.let {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Transparent,
                        modifier = Modifier.border(1.dp, LumiOnSurfaceVariant, RoundedCornerShape(4.dp)),
                    ) {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = LumiOnSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (currentFile != null) {
                val mediaChips = buildList {
                    currentFile.resolution?.let { add(it) }
                    currentFile.videoCodec?.let { add(it) }
                    currentFile.audioChannels?.let { add("${it}ch") }
                    currentFile.fileSize?.let { add(it.formatFileSize()) }
                    currentFile.bitrate?.let { if (it > 0) add("%.1f Mbps".format(it / 1_000_000.0)) }
                    if (currentFile.isHDR == true) add("HDR")
                    if (currentFile.isDolbyVision == true) add("DV")
                }
                if (mediaChips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = mediaChips.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiOnSurfaceVariant,
                    )
                }
            }

            if (!movie.genres.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    movie.genres!!.take(5).forEach { genre ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LumiSurfaceVariant,
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelSmall,
                                color = LumiOnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if (!movie.overview.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = movie.overview!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurface.copy(alpha = 0.85f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val hasProgress = movie.playbackProgress?.completed == false &&
                    movie.watchProgress != null &&
                    movie.watchProgress >= 0.05 &&
                    movie.watchProgress <= 0.95
                FocusableButton(
                    text = if (hasProgress) stringResource(R.string.resume_playback, "${(movie.watchProgress!! * 100).toInt()}%")
                    else stringResource(R.string.play),
                    icon = Icons.Default.PlayArrow,
                    onClick = { onPlayClick(false) },
                    isPrimary = true,
                    modifier = playButtonModifier,
                )
                if (hasProgress) {
                    FocusableIconButton(
                        icon = Icons.Default.Replay,
                        contentDescription = stringResource(R.string.play_from_start),
                        onClick = { onPlayClick(true) },
                    )
                }

                FocusableIconButton(
                    icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) stringResource(R.string.remove_favorite) else stringResource(R.string.add_favorite),
                    onClick = onToggleFavorite,
                    tint = if (isFavorite) LumiError else LumiOnSurface,
                )

                FocusableIconButton(
                    icon = if (isWatched) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (isWatched) stringResource(R.string.mark_unwatched) else stringResource(R.string.mark_watched),
                    onClick = onToggleWatched,
                    tint = if (isWatched) LumiSuccess else LumiOnSurface,
                )

                FocusableIconButton(
                    icon = Icons.Default.FindReplace,
                    contentDescription = stringResource(R.string.identify),
                    onClick = onIdentifyClick,
                )

                FocusableIconButton(
                    icon = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                    onClick = onDeleteClick,
                    tint = LumiError,
                )

            }

            if (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (audioTracks.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            AudioTrackDropdown(
                                tracks = audioTracks,
                                selectedTrack = selectedAudioTrack,
                                onSelect = onAudioTrackSelect,
                            )
                        }
                    }
                    if (subtitleTracks.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            SubtitleTrackDropdown(
                                tracks = subtitleTracks,
                                selectedTrack = selectedSubtitleTrack,
                                onSelect = onSubtitleTrackSelect,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun FileVersionSelector(
    files: List<MediaFileDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 36.dp)) {
        Text(
            text = stringResource(R.string.version),
            style = MaterialTheme.typography.titleMedium,
            color = LumiOnSurface,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(files.size) { index ->
                val file = files[index]
                val isSelected = index == selectedIndex
                val label = buildString {
                    file.resolution?.let { append(it) }
                    file.videoCodec?.let { if (isNotEmpty()) append(" · "); append(it) }
                    file.fileSize?.let { if (isNotEmpty()) append(" · "); append(it.formatFileSize()) }
                    if (file.isHDR == true) { if (isNotEmpty()) append(" · "); append("HDR") }
                    if (file.isDolbyVision == true) { if (isNotEmpty()) append(" · "); append("DV") }
                }
                FocusableButton(
                    text = label.ifEmpty { "File ${index + 1}" },
                    onClick = { onSelect(index) },
                    isPrimary = isSelected,
                    modifier = Modifier.semantics { contentDescription = "movie_file_version_$index" },
                )
            }
        }
    }
}

@Composable
private fun ExtraFilesSection(
    files: List<MediaFileDto>,
    onPlayExtraClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        files.forEach { file ->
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
                    FocusableButton(
                        text = stringResource(R.string.play_extra),
                        icon = Icons.Default.PlayArrow,
                        onClick = { onPlayExtraClick(file.id) },
                        modifier = Modifier.semantics { contentDescription = "movie_extra_file_${file.id}" },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrailerFilesSection(
    trailers: List<MediaTrailerDto>,
    onPlayTrailerClick: (MediaTrailerDto) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        trailers.forEach { trailer ->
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
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            tint = LumiPrimary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp),
                        )
                    }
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
                    FocusableButton(
                        text = stringResource(R.string.play_trailer),
                        icon = Icons.Default.PlayArrow,
                        onClick = { onPlayTrailerClick(trailer) },
                        modifier = Modifier.semantics { contentDescription = "movie_trailer_file_${trailer.id}" },
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AudioTrackDropdown(
    tracks: List<AudioTrackDto>,
    selectedTrack: Int?,
    onSelect: (Int) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = isExpanded) { isExpanded = false }

    val selected = tracks.find { it.index == selectedTrack }
        ?: tracks.find { it.isDefault }
        ?: tracks.firstOrNull()

    Box {
        DropdownTrigger(
            isExpanded = isExpanded,
            onToggle = { isExpanded = !isExpanded },
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            label = selected?.language?.take(3)?.uppercase() ?: stringResource(R.string.default_audio),
            detail = selected?.codec?.uppercase() ?: "",
        )

        if (isExpanded) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wrapContentSize(align = Alignment.BottomEnd, unbounded = true),
            ) {
                Column(
                    modifier = Modifier
                        .offset(y = (-40).dp)
                        .width(180.dp)
                        .focusProperties { exit = { FocusRequester.Cancel } }
                        .focusGroup(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LumiSurface.copy(alpha = 0.97f),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            tracks.forEachIndexed { idx, track ->
                                val isSelected = selectedTrack == track.index ||
                                        (selectedTrack == null && track.isDefault)
                                DropdownOptionItem(
                                    label = track.language
                                        ?: stringResource(R.string.audio_track_num, idx + 1),
                                    detail = buildString {
                                        track.codec?.uppercase()?.let { append(it) }
                                        track.channels?.let { append(" ${it}ch") }
                                    }.trim(),
                                    isSelected = isSelected,
                                    badges = emptyList(),
                                    onClick = {
                                        onSelect(track.index)
                                        isExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SubtitleTrackDropdown(
    tracks: List<SubtitleTrackDto>,
    selectedTrack: Int?,
    onSelect: (Int) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = isExpanded) { isExpanded = false }

    val isClosed = selectedTrack == -1
    val selected = if (isClosed) null else tracks.find { it.index == selectedTrack }
    val isGraphic = selected?.isTextBased == false || isGraphicSubtitleCodec(selected?.codec)
    val embeddedTracks = tracks.withIndex().filter { it.value.isExternal != true }
    val externalTracks = tracks.withIndex().filter { it.value.isExternal == true }

    Box {
        DropdownTrigger(
            isExpanded = isExpanded,
            onToggle = { isExpanded = !isExpanded },
            icon = Icons.Default.Subtitles,
            label = when {
                isClosed -> "OFF"
                selected != null -> subtitleTrackPrimaryLabel(selected, "SUB")
                else -> "SUB"
            },
            detail = when {
                isClosed -> ""
                selected != null -> subtitleCodecBadgeLabel(selected.codec) ?: ""
                else -> ""
            },
            trailingBadges = emptyList(),
            triggerTint = when {
                isGraphic -> LumiWarning.copy(alpha = 0.15f)
                else -> null
            },
        )

        if (isExpanded) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wrapContentSize(align = Alignment.BottomEnd, unbounded = true),
            ) {
                Column(
                    modifier = Modifier
                        .offset(y = (-40).dp)
                        .width(240.dp)
                        .focusProperties { exit = { FocusRequester.Cancel } }
                        .focusGroup(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LumiSurface.copy(alpha = 0.97f),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            DropdownOptionItem(
                                label = stringResource(R.string.close_subtitle),
                                detail = "",
                                isSelected = isClosed,
                                onClick = {
                                    onSelect(-1)
                                    isExpanded = false
                                },
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 2.dp),
                                color = Color.White.copy(alpha = 0.06f),
                            )

                            @Composable
                            fun renderSubtitleSection(title: String, indexedTracks: List<IndexedValue<SubtitleTrackDto>>) {
                                if (indexedTracks.isEmpty()) return
                                DropdownSectionHeader(title)
                                indexedTracks.forEach { indexedTrack ->
                                    val track = indexedTrack.value
                                    val idx = indexedTrack.index
                                    val isSelected = selectedTrack == track.index
                                    val isGraphicTrack = track.isTextBased == false || isGraphicSubtitleCodec(track.codec)
                                    val defaultLabel = stringResource(R.string.default_label)
                                    val forcedLabel = stringResource(R.string.forced_label)
                                    val graphicLabel = stringResource(R.string.subtitle_graphic_label)
                                    val badges = buildList {
                                        subtitleCodecBadgeLabel(track.codec)?.let { add(BadgeInfo(it, LumiOnSurfaceVariant)) }
                                        if (track.isDefault) add(BadgeInfo(defaultLabel, LumiPrimary))
                                        if (track.isForced) add(BadgeInfo(forcedLabel, LumiWarning))
                                        if (isGraphicTrack) add(BadgeInfo(graphicLabel, LumiWarning))
                                    }
                                    DropdownOptionItem(
                                        label = subtitleTrackPrimaryLabel(track, stringResource(R.string.subtitle_track_num, idx + 1)),
                                        detail = track.title?.takeIf { it.isNotBlank() && it != track.language }
                                            ?: stringResource(if (isGraphicTrack) R.string.subtitle_graphic_burn_detail else R.string.subtitle_original_detail),
                                        isSelected = isSelected,
                                        selectedColor = if (isGraphicTrack) LumiWarning else LumiPrimary,
                                        badges = badges,
                                        onClick = {
                                            onSelect(track.index)
                                            isExpanded = false
                                        },
                                    )
                                }
                            }

                            renderSubtitleSection(stringResource(R.string.subtitle_section_embedded), embeddedTracks)
                            renderSubtitleSection(stringResource(R.string.subtitle_section_external), externalTracks)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DropdownSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = LumiOnSurfaceVariant.copy(alpha = 0.75f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
    )
}

private fun subtitleTrackPrimaryLabel(track: SubtitleTrackDto, fallback: String): String {
    return track.language?.takeIf { it.isNotBlank() }
        ?: track.title?.takeIf { it.isNotBlank() }
        ?: fallback
}

private fun subtitleCodecBadgeLabel(codec: String?): String? {
    val normalized = codec?.trim()?.lowercase()?.replace('-', '_') ?: return null
    return when {
        normalized.contains("hdmv_pgs") || normalized == "pgs" -> "PGS"
        normalized.contains("dvd") || normalized.contains("vobsub") -> "DVD"
        normalized.contains("teletext") -> "TTX"
        normalized.contains("dvb") -> "DVB"
        normalized.contains("arib") -> "ARIB"
        normalized.contains("webvtt") || normalized == "vtt" -> "VTT"
        normalized == "subrip" || normalized == "srt" -> "SRT"
        normalized == "ass" || normalized.contains("ssa") -> "ASS"
        normalized.contains("ttml") || normalized.contains("mov_text") -> "TXT"
        normalized.contains("xsub") -> "XSUB"
        else -> codec.trim().uppercase().take(8)
    }
}

private fun isGraphicSubtitleCodec(codec: String?): Boolean {
    val normalized = codec?.trim()?.lowercase()?.replace('-', '_') ?: return false
    return normalized.contains("hdmv_pgs") ||
        normalized == "pgs" ||
        normalized.contains("dvd") ||
        normalized.contains("vobsub") ||
        normalized.contains("dvb") ||
        normalized.contains("teletext") ||
        normalized.contains("xsub") ||
        normalized.contains("arib")
}


private data class BadgeInfo(val text: String, val color: Color)

@Composable
private fun DropdownTrigger(
    isExpanded: Boolean,
    onToggle: () -> Unit,
    icon: ImageVector,
    label: String,
    detail: String,
    trailingBadges: List<BadgeInfo> = emptyList(),
    triggerTint: Color? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dropdown-trigger-scale",
    )
    val shape = RoundedCornerShape(12.dp)
    val bgColor = triggerTint ?: Color.White.copy(alpha = 0.04f)
    val borderColor = when {
        isExpanded -> LumiPrimary.copy(alpha = 0.5f)
        isFocused -> LumiCardBorderFocused
        else -> Color.White.copy(alpha = 0.06f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .clip(shape)
            .background(bgColor, shape)
            .border(
                width = if (isFocused || isExpanded) 2.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = LumiOnSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = LumiOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }

        trailingBadges.forEach { badge ->
            Spacer(modifier = Modifier.width(6.dp))
            TrackBadge(text = badge.text, color = badge.color)
        }

        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = LumiOnSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun DropdownOptionItem(
    label: String,
    detail: String,
    isSelected: Boolean,
    selectedColor: Color = LumiPrimary,
    badges: List<BadgeInfo> = emptyList(),
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor = when {
        isSelected -> selectedColor.copy(alpha = 0.15f)
        isFocused -> Color.White.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val textColor = if (isSelected) selectedColor else LumiOnSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .then(
                if (isFocused) Modifier.border(
                    1.dp, LumiCardBorderFocused,
                    RoundedCornerShape(0.dp),
                ) else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = selectedColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (detail.isNotEmpty()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        badges.forEach { badge ->
            Spacer(modifier = Modifier.width(6.dp))
            TrackBadge(text = badge.text, color = badge.color)
        }
    }
}

@Composable
private fun TrackBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontSize = 10.sp,
        )
    }
}


@Composable
private fun MediaInfoSection(file: MediaFileDto) {
    Column(modifier = Modifier.padding(horizontal = 36.dp)) {
        Text(
            text = stringResource(R.string.media_info),
            style = MaterialTheme.typography.titleMedium,
            color = LumiOnSurface,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            file.resolution?.let {
                InfoChip(label = stringResource(R.string.resolution), value = it, icon = Icons.Default.ScreenRotation)
            }
            file.videoCodec?.let {
                InfoChip(label = stringResource(R.string.codec), value = it, icon = Icons.Default.Movie)
            }
            file.audioChannels?.let {
                InfoChip(label = stringResource(R.string.audio_channels), value = "${it}ch", icon = Icons.Default.SurroundSound)
            }
            file.fileSize?.let {
                InfoChip(label = stringResource(R.string.file_size), value = it.formatFileSize(), icon = Icons.Default.Storage)
            }
            file.bitrate?.let {
                if (it > 0) {
                    val mbps = it / 1_000_000.0
                    InfoChip(label = stringResource(R.string.bitrate), value = "%.1f Mbps".format(mbps), icon = Icons.Default.Speed)
                }
            }
            // HDR
            if (file.isHDR == true) {
                InfoChip(label = "HDR", value = "Yes", icon = Icons.Default.Movie)
            }
            // Dolby Vision
            if (file.isDolbyVision == true) {
                InfoChip(label = "Dolby Vision", value = "Yes", icon = Icons.Default.Movie)
            }
            if (file.storageType != null && file.storageType != "local") {
                InfoChip(label = stringResource(R.string.storage), value = file.storageType!!, icon = Icons.Default.Cloud)
            }
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String, icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = LumiSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = LumiPrimary,
                modifier = Modifier.size(16.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiOnSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiOnSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}


@Composable
private fun CollectionsRow(
    collections: List<CollectionBriefDto>,
    onCollectionClick: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(collections, key = { it.id }) { collection ->
            val isFocused = remember { mutableStateOf(false) }
            val animatedScale by animateFloatAsState(
                targetValue = if (isFocused.value) 1.05f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "collection-card-scale",
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LumiSurfaceVariant,
                modifier = Modifier
                    .width(160.dp)
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                    }
                    .onFocusChanged { isFocused.value = it.isFocused }
                    .focusable()
                    .clickable { onCollectionClick(collection.id) }
                    .then(
                        if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(12.dp))
                        else Modifier
                    ),
            ) {
                Column {
                    LumiImage(
                        model = collection.posterPath,
                        contentDescription = collection.name,
                        placeholderKind = LumiImagePlaceholderKind.COLLECTION,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                        backgroundColor = LumiSurfaceVariant,
                        contentScale = ContentScale.Crop,
                    )
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = collection.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = LumiOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        collection.originalName?.let { origName ->
                            if (origName != collection.name) {
                                Text(
                                    text = origName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LumiOnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
private fun MediaDetailsSection(file: MediaFileDto) {
    Column(modifier = Modifier.padding(horizontal = 36.dp)) {
        SectionTitle(stringResource(R.string.media_details))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DetailCard(
                title = stringResource(R.string.video_info),
                modifier = Modifier.weight(1f),
            ) {
                file.resolution?.let { DetailRow(stringResource(R.string.resolution), it) }
                if (file.width != null && file.height != null) {
                    DetailRow(stringResource(R.string.dimension), "${file.width}×${file.height}")
                }
                file.videoCodec?.let { DetailRow(stringResource(R.string.codec), it) }
                file.bitrate?.let {
                    if (it > 0) {
                        val mbps = it / 1_000_000.0
                        DetailRow(stringResource(R.string.bitrate), "%.1f Mbps".format(mbps))
                    }
                }
                file.container?.let { DetailRow(stringResource(R.string.container_format), it) }
                if (file.isHDR == true) { DetailRow("HDR", "Yes") }
                if (file.isDolbyVision == true) { DetailRow("Dolby Vision", "Yes") }
            }

            run {
                data class AudioRow(val language: String?, val codec: String?, val channels: Int?)
                val rows: List<AudioRow> = when {
                    !file.audioTracks.isNullOrEmpty() -> file.audioTracks!!.map { AudioRow(it.language, it.codec, it.channels) }
                    !file.audioStreams.isNullOrEmpty() -> file.audioStreams!!.map { AudioRow(it.language, it.codec, it.channels) }
                    else -> emptyList()
                }
                if (rows.isNotEmpty()) {
                    DetailCard(
                        title = stringResource(R.string.audio_info),
                        modifier = Modifier.weight(1f),
                    ) {
                        rows.forEachIndexed { idx, track ->
                            val info = buildString {
                                track.language?.let { append(it.uppercase()) }
                                track.codec?.let { if (isNotEmpty()) append(" · "); append(it) }
                                track.channels?.let { if (isNotEmpty()) append(" · "); append("${it}ch") }
                            }
                            DetailRow("#${idx + 1}", info.ifEmpty { "Unknown" })
                        }
                    }
                }
            }

            run {
                data class SubRow(val language: String?, val isForced: Boolean, val isExternal: Boolean)
                val rows: List<SubRow> = when {
                    !file.subtitleTracks.isNullOrEmpty() -> file.subtitleTracks!!.map { SubRow(it.language, it.isForced, it.isExternal) }
                    !file.subtitleStreams.isNullOrEmpty() -> file.subtitleStreams!!.map { SubRow(it.language, it.isForced, it.isExternal) }
                    else -> emptyList()
                }
                if (rows.isNotEmpty()) {
                    DetailCard(
                        title = stringResource(R.string.subtitle_info),
                        modifier = Modifier.weight(1f),
                    ) {
                        rows.forEachIndexed { idx, track ->
                            val flags = buildList {
                                if (track.isForced) add("Forced")
                                if (track.isExternal) add("External")
                            }.joinToString(", ")
                            val info = buildString {
                                track.language?.let { append(it.uppercase()) }
                                if (flags.isNotEmpty()) { if (isNotEmpty()) append(" "); append("[$flags]") }
                            }
                            DetailRow("#${idx + 1}", info.ifEmpty { "Unknown" })
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        DetailCard(title = stringResource(R.string.file_info)) {
            file.fileSize?.let { DetailRow(stringResource(R.string.file_size), it.formatFileSize()) }
            file.duration?.let { DetailRow(stringResource(R.string.duration), it.toLong().formatDuration()) }
            file.fileName?.let { DetailRow(stringResource(R.string.file_name), it) }
            file.storageType?.let { DetailRow(stringResource(R.string.storage), it.uppercase()) }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LumiSurfaceVariant.copy(alpha = 0.6f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            content()
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 300.dp),
        )
    }
}


@Composable
private fun FocusableButton(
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
        label = "focusable-button-scale",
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
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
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
private fun FocusableIconButton(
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
        label = "focusable-icon-button-scale",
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
private fun CrewSection(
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
            CrewCard(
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
private fun CrewCard(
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
        label = "crew-card-scale",
    )

    Column(
        modifier = Modifier
            .width(100.dp)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .semantics { contentDescription = "movie_crew_${member.id ?: member.name.hashCode()}" }
            .clickable(onClick = onClick)
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PersonAvatar(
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
private fun PersonAvatar(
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
private fun MetaChip(text: String, color: Color = LumiOnSurfaceVariant) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
    )
}

@Composable
private fun HeroPill(text: String) {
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
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = LumiOnSurface,
        modifier = Modifier.padding(start = 36.dp, top = 24.dp, bottom = 8.dp),
    )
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
        label = "cast-card-scale",
    )

    Column(
        modifier = Modifier
            .width(100.dp)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .onFocusChanged { isFocused.value = it.isFocused }
            .focusable()
            .semantics { contentDescription = "movie_cast_${member.id ?: member.tmdbId ?: member.name.hashCode()}" }
            .clickable(onClick = onClick)
            .then(
                if (isFocused.value) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PersonAvatar(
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
private fun DeleteConfirmDialog(
    title: String,
    isMovie: Boolean,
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
                    text = if (isMovie) stringResource(R.string.delete_movie_confirm, title)
                    else stringResource(R.string.delete_tvshow_confirm, title),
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
                        FocusableButton(
                            text = stringResource(R.string.cancel),
                            onClick = onDismiss,
                            modifier = Modifier.semantics { contentDescription = "movie_delete_cancel_button" },
                        )
                        FocusableButton(
                            text = stringResource(R.string.delete),
                            icon = Icons.Default.Delete,
                            onClick = onConfirm,
                            isDanger = true,
                            modifier = Modifier.semantics { contentDescription = "movie_delete_confirm_button" },
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun IdentifyDialog(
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

                    FocusableIconButton(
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
                                MetadataResultCard(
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
                    FocusableButton(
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
private fun MetadataResultCard(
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
        label = "metadata-result-scale",
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isFocused.value) LumiSurfaceHigh else LumiSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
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
