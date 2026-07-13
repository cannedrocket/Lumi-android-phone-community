package com.lumi.app.presentation.person

import android.view.KeyEvent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.KnownForItemDto
import com.lumi.app.data.remote.dto.LibraryCheckItemDto
import com.lumi.app.data.remote.dto.PersonDto
import com.lumi.app.data.remote.dto.TmdbFilmographyItemDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun PersonDetailScreen(
    onNavigateBack: () -> Unit,
    onMovieClick: (String) -> Unit,
    onTvShowClick: (String) -> Unit,
    viewModel: PersonDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading -> LoadingScreen()
        state.errorMessage != null -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = viewModel::loadPerson,
        )
        else -> PersonDetailContent(
            state = state,
            viewModel = viewModel,
            onMovieClick = onMovieClick,
            onTvShowClick = onTvShowClick,
        )
    }
}

@Composable
private fun PersonDetailContent(
    state: PersonDetailState,
    viewModel: PersonDetailViewModel,
    onMovieClick: (String) -> Unit,
    onTvShowClick: (String) -> Unit,
) {
    val person = state.person ?: return
    val filteredFilmography = remember(
        state.deduplicatedFilmography, state.filmFilter,
        state.sortNewest, state.showOnlyInLibrary, state.libraryMap,
    ) { viewModel.getFilteredFilmography(state) }
    val counts = remember(state.deduplicatedFilmography) {
        viewModel.getFilmographyCounts(state)
    }
    val resolveImageUrl: (String?) -> String? = viewModel::resolveImageUrl

    TvScrollOptimized(enableRowLevelScroll = false) { scrollModifier ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(140.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(LumiBackground)
                .then(scrollModifier),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PersonHeader(person = person, photoUrl = state.photoUrl)
            }

            if (!person.biography.isNullOrBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BiographySection(biography = person.biography!!)
                }
            }

            if (!person.knownFor.isNullOrEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    KnownForSection(
                        items = person.knownFor!!,
                        resolveImageUrl = resolveImageUrl,
                        libraryMap = state.libraryMap,
                        onMovieClick = onMovieClick,
                        onTvShowClick = onTvShowClick,
                    )
                }
            }

            if (state.deduplicatedFilmography.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FilmographyFilterBar(
                        state = state,
                        counts = counts,
                        onFilterChange = viewModel::setFilmFilter,
                        onToggleSort = viewModel::toggleSort,
                        onToggleLibrary = viewModel::toggleShowOnlyInLibrary,
                    )
                }
            }

            if (filteredFilmography.isNotEmpty()) {
                items(filteredFilmography, key = { "${it.type}-${it.id}" }) { item ->
                    val libKey = "${item.type}-${item.id}"
                    val libraryItem = state.libraryMap[libKey]
                    val isInLibrary = libraryItem != null
                    val posterUrl = libraryItem?.posterPath
                        ?.let { resolveImageUrl(it) }
                        ?: resolveImageUrl(item.posterPath)

                    FilmographyCard(
                        item = item,
                        posterUrl = posterUrl,
                        isInLibrary = isInLibrary,
                        onClick = if (isInLibrary) {
                            {
                                val id = libraryItem!!.id
                                if (item.type == "movie") onMovieClick(id)
                                else onTvShowClick(id)
                            }
                        } else null,
                    )
                }
            } else if (state.deduplicatedFilmography.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyFilterState()
                }
            }
        }
    }
}

// ----------------------------------------------------------------
// Header
// ----------------------------------------------------------------

@Composable
private fun PersonHeader(person: PersonDto, photoUrl: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(120.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(LumiSurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            LumiImage(
                model = photoUrl,
                contentDescription = person.name,
                placeholderKind = LumiImagePlaceholderKind.AVATAR,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
                iconSize = 56.dp,
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.name ?: "",
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))

            person.knownForDepartment?.let { dept ->
                InfoRow(value = dept)
            }
            person.birthday?.let { birthday ->
                val age = calculateAge(birthday, person.deathday)
                val ageText = if (age != null) {
                    " " + stringResource(R.string.person_age_format, age)
                } else ""
                InfoRow(
                    label = stringResource(R.string.person_born),
                    value = "$birthday$ageText",
                )
            }
            person.deathday?.let { deathday ->
                InfoRow(
                    label = stringResource(R.string.person_died),
                    value = deathday,
                )
            }
            person.placeOfBirth?.let { place ->
                InfoRow(value = place)
            }
            person.alsoKnownAs?.takeIf { it.isNotEmpty() }?.let { names ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = names.take(3).joinToString(" / "),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String? = null, value: String? = null) {
    val text = buildString {
        if (label != null) append(label)
        if (label != null && value != null) append(": ")
        if (value != null) append(value)
    }
    if (text.isNotBlank()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurfaceVariant,
            modifier = Modifier.padding(vertical = 1.dp),
        )
    }
}

// ----------------------------------------------------------------
// Biography
// ----------------------------------------------------------------

@Composable
private fun BiographySection(biography: String) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.person_biography),
            style = MaterialTheme.typography.titleLarge,
            color = LumiOnSurface,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Text(
            text = biography,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurface.copy(alpha = 0.85f),
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.animateContentSize(),
        )
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { contentDescription = "person_biography_toggle_button" },
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(
                text = stringResource(
                    if (expanded) R.string.person_show_less else R.string.person_show_more,
                ),
                color = LumiPrimary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

// ----------------------------------------------------------------
// Known For
// ----------------------------------------------------------------

@Composable
private fun KnownForSection(
    items: List<KnownForItemDto>,
    resolveImageUrl: (String?) -> String?,
    libraryMap: Map<String, LibraryCheckItemDto>,
    onMovieClick: (String) -> Unit,
    onTvShowClick: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.person_known_for),
            style = MaterialTheme.typography.titleLarge,
            color = LumiOnSurface,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { "${it.type}-${it.id}" }) { item ->
                val libKey = "${item.type}-${item.id}"
                val libraryItem = libraryMap[libKey]
                val posterUrl = libraryItem?.posterPath
                    ?.let { resolveImageUrl(it) }
                    ?: resolveImageUrl(item.posterPath)

                KnownForCard(
                    title = item.title ?: "",
                    posterUrl = posterUrl,
                    isInLibrary = libraryItem != null,
                    onClick = libraryItem?.let { lib ->
                        {
                            if (item.type == "movie") onMovieClick(lib.id)
                            else onTvShowClick(lib.id)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun KnownForCard(
    title: String,
    posterUrl: String?,
    isInLibrary: Boolean,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .width(100.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(LumiSurfaceVariant)
                .then(
                    if (isInLibrary) Modifier.border(1.5.dp, LumiPrimary, shape)
                    else Modifier,
                ),
        ) {
            LumiImage(
                model = posterUrl,
                contentDescription = title,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
            )
            if (isInLibrary) {
                LibraryBadge(modifier = Modifier.align(Alignment.TopStart))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ----------------------------------------------------------------
// Filmography Filter Bar
// ----------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilmographyFilterBar(
    state: PersonDetailState,
    counts: Map<String, Int>,
    onFilterChange: (String?) -> Unit,
    onToggleSort: () -> Unit,
    onToggleLibrary: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.person_filmography),
                style = MaterialTheme.typography.titleLarge,
                color = LumiOnSurface,
            )
            TextButton(
                onClick = onToggleSort,
                modifier = Modifier.semantics { contentDescription = "person_filmography_sort_button" },
            ) {
                Text(
                    text = stringResource(
                        if (state.sortNewest) R.string.person_sort_newest
                        else R.string.person_sort_oldest,
                    ),
                    color = LumiPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
        ) {
            FilterChip(
                selected = state.filmFilter == null,
                onClick = { onFilterChange(null) },
                label = {
                    Text("${stringResource(R.string.person_all_types)} (${counts["all"] ?: 0})")
                },
                colors = lumiFilterChipColors(),
            )
            FilterChip(
                selected = state.filmFilter == "movie",
                onClick = { onFilterChange("movie") },
                label = {
                    Text("${stringResource(R.string.person_movies)} (${counts["movie"] ?: 0})")
                },
                colors = lumiFilterChipColors(),
            )
            FilterChip(
                selected = state.filmFilter == "tv",
                onClick = { onFilterChange("tv") },
                label = {
                    Text("${stringResource(R.string.person_tv_shows)} (${counts["tv"] ?: 0})")
                },
                colors = lumiFilterChipColors(),
            )
            FilterChip(
                selected = state.showOnlyInLibrary,
                onClick = onToggleLibrary,
                label = { Text(stringResource(R.string.person_in_library)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LumiSuccess.copy(alpha = 0.2f),
                    selectedLabelColor = LumiSuccess,
                    containerColor = Color.Transparent,
                    labelColor = LumiOnSurfaceVariant,
                ),
            )
        }
    }
}

// ----------------------------------------------------------------
// Filmography Card
// ----------------------------------------------------------------

@Composable
private fun FilmographyCard(
    item: TmdbFilmographyItemDto,
    posterUrl: String?,
    isInLibrary: Boolean,
    onClick: (() -> Unit)?,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "filmography-card-scale",
    )
    val shape = RoundedCornerShape(8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "person_filmography_${item.type}_${item.id}" }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .onPreviewKeyEvent { keyEvent ->
                if (onClick != null &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else false
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .border(
                    width = when {
                        isInLibrary -> 1.5.dp
                        isFocused -> 1.dp
                        else -> 0.dp
                    },
                    color = when {
                        isInLibrary -> LumiPrimary
                        isFocused -> LumiCardBorderFocused
                        else -> Color.Transparent
                    },
                    shape = shape,
                )
                .background(LumiSurfaceVariant),
        ) {
            LumiImage(
                model = posterUrl,
                contentDescription = item.title,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                backgroundColor = LumiSurfaceVariant,
            )
            if (isInLibrary) {
                LibraryBadge(modifier = Modifier.align(Alignment.TopStart))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = if (isFocused) LumiOnSurface else LumiOnSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            extractYear(item.releaseDate)?.let { year ->
                Text(year, style = MaterialTheme.typography.bodySmall, color = LumiOnSurfaceVariant)
            }
            item.voteAverage?.takeIf { it > 0 }?.let { rating ->
                Text(
                    "⭐ %.1f".format(rating),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiPrimary,
                )
            }
        }

        val role = item.character ?: item.job
        if (!role.isNullOrBlank()) {
            Text(
                text = role,
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ----------------------------------------------------------------
// Common Components
// ----------------------------------------------------------------

@Composable
private fun LibraryBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(bottomEnd = 6.dp),
        color = LumiSuccess,
        modifier = modifier,
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = stringResource(R.string.person_in_library),
            tint = Color.White,
            modifier = Modifier.padding(3.dp).size(14.dp),
        )
    }
}

@Composable
private fun EmptyFilterState() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.person_no_matching_works),
            style = MaterialTheme.typography.bodyLarge,
            color = LumiOnSurfaceVariant,
        )
    }
}

@Composable
private fun lumiFilterChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LumiPrimary.copy(alpha = 0.2f),
    selectedLabelColor = LumiPrimary,
    containerColor = Color.Transparent,
    labelColor = LumiOnSurfaceVariant,
)

// ----------------------------------------------------------------
// Helpers
// ----------------------------------------------------------------

private fun extractYear(date: String?): String? {
    if (date.isNullOrBlank()) return null
    return date.split("-").firstOrNull()?.takeIf { it.length == 4 }
}

private fun calculateAge(birthday: String, deathday: String? = null): Int? {
    val parts = birthday.split("-")
    if (parts.size < 3) return null
    val bYear = parts[0].toIntOrNull() ?: return null
    val bMonth = parts[1].toIntOrNull() ?: return null
    val bDay = parts[2].toIntOrNull() ?: return null

    val endParts = deathday?.split("-")
    val eYear: Int; val eMonth: Int; val eDay: Int
    if (endParts != null && endParts.size >= 3) {
        eYear = endParts[0].toIntOrNull() ?: return null
        eMonth = endParts[1].toIntOrNull() ?: return null
        eDay = endParts[2].toIntOrNull() ?: return null
    } else {
        val cal = java.util.Calendar.getInstance()
        eYear = cal.get(java.util.Calendar.YEAR)
        eMonth = cal.get(java.util.Calendar.MONTH) + 1
        eDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
    }

    var age = eYear - bYear
    if (eMonth < bMonth || (eMonth == bMonth && eDay < bDay)) age--
    return if (age >= 0) age else null
}
