package com.lumi.app.presentation.common

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lumi.app.R
import com.lumi.app.presentation.theme.*

// ============================================================
// ============================================================

val SORT_OPTIONS = listOf(
    "addedAt-desc" to R.string.filter_recently_added,
    "addedAt-asc" to R.string.filter_earliest_added,
    "releaseDate-desc" to R.string.filter_newest_release,
    "releaseDate-asc" to R.string.filter_earliest_release,
    "title-asc" to R.string.filter_title_az,
    "title-desc" to R.string.filter_title_za,
    "rating-desc" to R.string.filter_rating_high,
    "rating-asc" to R.string.filter_rating_low,
    "year-desc" to R.string.filter_year_newest,
    "year-asc" to R.string.filter_year_oldest,
)

val WATCH_STATUS_OPTIONS = listOf(
    null to R.string.filter_all_status,
    "unwatched" to R.string.filter_unwatched,
    "in-progress" to R.string.filter_in_progress,
    "watched" to R.string.filter_watched,
)

val DECADE_OPTIONS = listOf(
    null to R.string.filter_all_decades,
    "2020" to R.string.decade_2020s,
    "2010" to R.string.decade_2010s,
    "2000" to R.string.decade_2000s,
    "1990" to R.string.decade_1990s,
    "1980" to R.string.decade_1980s,
    "1970" to R.string.decade_1970s,
    "1960" to R.string.decade_1960s,
    "1950" to R.string.decade_1950s,
    "1940" to R.string.decade_1940s,
    "older" to R.string.decade_older,
)

val RESOLUTION_OPTIONS = listOf(
    null to R.string.filter_all_resolutions,
    "4k" to R.string.resolution_4k,
    "1080p" to R.string.resolution_1080p,
    "720p" to R.string.resolution_720p,
    "480p" to R.string.resolution_480p,
)

val REGION_OPTIONS = listOf(
    null to R.string.filter_all_regions,
    "United States of America" to R.string.region_usa,
    "United Kingdom" to R.string.region_uk,
    "China" to R.string.region_china,
    "Japan" to R.string.region_japan,
    "South Korea" to R.string.region_south_korea,
    "France" to R.string.region_france,
    "Germany" to R.string.region_germany,
    "India" to R.string.region_india,
    "Canada" to R.string.region_canada,
    "Australia" to R.string.region_australia,
    "Hong Kong" to R.string.region_hong_kong,
    "Taiwan" to R.string.region_taiwan,
    "Thailand" to R.string.region_thailand,
    "Spain" to R.string.region_spain,
    "Italy" to R.string.region_italy,
    "Russia" to R.string.region_russia,
)

val LANGUAGE_OPTIONS = listOf(
    null to R.string.filter_all,
    "zh" to R.string.language_zh,
    "en" to R.string.language_en,
    "ja" to R.string.language_ja,
    "ko" to R.string.language_ko,
    "fr" to R.string.language_fr,
    "de" to R.string.language_de,
    "es" to R.string.language_es,
    "ru" to R.string.language_ru,
)

val MOVIE_GENRE_OPTIONS = listOf(
    null to R.string.filter_all_genres,
    "Action" to R.string.genre_action,
    "Adventure" to R.string.genre_adventure,
    "Animation" to R.string.genre_animation,
    "Comedy" to R.string.genre_comedy,
    "Crime" to R.string.genre_crime,
    "Documentary" to R.string.genre_documentary,
    "Drama" to R.string.genre_drama,
    "Family" to R.string.genre_family,
    "Fantasy" to R.string.genre_fantasy,
    "History" to R.string.genre_history,
    "Horror" to R.string.genre_horror,
    "Music" to R.string.genre_music,
    "Mystery" to R.string.genre_mystery,
    "Romance" to R.string.genre_romance,
    "Science Fiction" to R.string.genre_sci_fi,
    "Thriller" to R.string.genre_thriller,
    "War" to R.string.genre_war,
    "Western" to R.string.genre_western,
)

val TV_SHOW_GENRE_OPTIONS = listOf(
    null to R.string.filter_all_genres,
    "Action & Adventure" to R.string.genre_action_adventure,
    "Animation" to R.string.genre_animation,
    "Comedy" to R.string.genre_comedy,
    "Crime" to R.string.genre_crime,
    "Documentary" to R.string.genre_documentary,
    "Drama" to R.string.genre_drama,
    "Family" to R.string.genre_family,
    "Kids" to R.string.genre_kids,
    "Mystery" to R.string.genre_mystery,
    "News" to R.string.genre_news,
    "Reality" to R.string.genre_reality,
    "Sci-Fi & Fantasy" to R.string.genre_scifi_fantasy,
    "Soap" to R.string.genre_soap,
    "Talk" to R.string.genre_talk,
    "War & Politics" to R.string.genre_war_politics,
    "Western" to R.string.genre_western,
)

data class FilterState(
    val sortBy: String = "addedAt",
    val sortOrder: String = "desc",
    val genre: String? = null,
    val decade: String? = null,
    val region: String? = null,
    val watchStatus: String? = null,
    val resolution: String? = null,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
)

enum class MediaType {
    MOVIE,
    TV_SHOW,
}

// ============================================================
// ============================================================

data class FilterPanelRow(
    val labelResId: Int,
    val selectedValue: String?,
    val options: List<Pair<String?, Int>>,
    val onSelect: (String?) -> Unit,
)

@Composable
fun FilterPanel(
    isVisible: Boolean,
    currentState: FilterState,
    mediaType: MediaType = MediaType.MOVIE,
    showResolutionFilter: Boolean = true,
    showLanguageFilters: Boolean = true,
    onFilterChange: (FilterState) -> Unit,
    onClearAll: () -> Unit,
) {
    val genreOptions = if (mediaType == MediaType.MOVIE) MOVIE_GENRE_OPTIONS else TV_SHOW_GENRE_OPTIONS

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(12.dp),
            color = LumiSurface.copy(alpha = 0.95f),
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterPanelRowItem(
                    labelResId = R.string.filter_sort,
                    options = SORT_OPTIONS,
                    selectedValue = "${currentState.sortBy}-${currentState.sortOrder}",
                    onSelect = { value ->
                        val parts = (value ?: "addedAt-desc").split("-")
                        onFilterChange(currentState.copy(
                            sortBy = parts.getOrNull(0) ?: "addedAt",
                            sortOrder = parts.getOrNull(1) ?: "desc",
                        ))
                    },
                )

                FilterPanelRowItem(
                    labelResId = R.string.filter_status,
                    options = WATCH_STATUS_OPTIONS,
                    selectedValue = currentState.watchStatus,
                    onSelect = { onFilterChange(currentState.copy(watchStatus = it)) },
                )

                FilterPanelRowItem(
                    labelResId = R.string.filter_genre,
                    options = genreOptions,
                    selectedValue = currentState.genre,
                    onSelect = { onFilterChange(currentState.copy(genre = it)) },
                )

                FilterPanelRowItem(
                    labelResId = R.string.filter_decade,
                    options = DECADE_OPTIONS,
                    selectedValue = currentState.decade,
                    onSelect = { onFilterChange(currentState.copy(decade = it)) },
                )

                FilterPanelRowItem(
                    labelResId = R.string.filter_region,
                    options = REGION_OPTIONS,
                    selectedValue = currentState.region,
                    onSelect = { onFilterChange(currentState.copy(region = it)) },
                )

                if (showResolutionFilter && mediaType == MediaType.MOVIE) {
                    FilterPanelRowItem(
                        labelResId = R.string.filter_resolution,
                        options = RESOLUTION_OPTIONS,
                        selectedValue = currentState.resolution,
                        onSelect = { onFilterChange(currentState.copy(resolution = it)) },
                    )
                }

                if (showLanguageFilters) {
                    FilterPanelRowItem(
                        labelResId = R.string.filter_audio_language,
                        options = LANGUAGE_OPTIONS,
                        selectedValue = currentState.audioLanguage,
                        onSelect = { onFilterChange(currentState.copy(audioLanguage = it)) },
                    )

                    FilterPanelRowItem(
                        labelResId = R.string.filter_subtitle_language,
                        options = LANGUAGE_OPTIONS,
                        selectedValue = currentState.subtitleLanguage,
                        onSelect = { onFilterChange(currentState.copy(subtitleLanguage = it)) },
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp),
                    color = LumiSurfaceVariant.copy(alpha = 0.3f),
                )
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.semantics { contentDescription = "filter_clear_all_button" },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = LumiOnSurfaceVariant,
                        ),
                    ) {
                        Text(stringResource(R.string.filter_clear))
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPanelRowItem(
    labelResId: Int,
    options: List<Pair<String?, Int>>,
    selectedValue: String?,
    onSelect: (String?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(labelResId),
            style = MaterialTheme.typography.labelMedium,
            color = LumiPrimary,
            modifier = Modifier.width(80.dp),
        )

        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(options) { (value, labelRes) ->
                val isSelected = selectedValue == value
                PanelFilterChip(
                    label = stringResource(labelRes),
                    contentDescription = "filter_chip_$value",
                    isSelected = isSelected,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@Composable
private fun PanelFilterChip(
    label: String,
    contentDescription: String,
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
        label = "panel-filter-chip-scale",
    )

    val bgColor = when {
        isSelected && isFocused -> LumiPrimary.copy(alpha = 0.85f)
        isSelected -> LumiPrimary
        isFocused -> LumiSurfaceHigh
        else -> Color.Transparent
    }

    val textColor = when {
        isSelected -> LumiOnPrimary
        isFocused -> LumiOnSurface
        else -> LumiOnSurfaceVariant.copy(alpha = 0.8f)
    }

    val chipShape = RoundedCornerShape(6.dp)

    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick)
            .onPreviewKeyEvent {
                if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER && it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    onClick()
                    true
                } else false
            }
            .background(bgColor, chipShape)
            .then(
                if (isFocused) Modifier.border(2.dp, LumiPrimary, chipShape)
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            fontWeight = if (isSelected || isFocused) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

// ============================================================
// ============================================================

@Composable
fun MediaFilterDialog(
    currentState: FilterState,
    mediaType: MediaType = MediaType.MOVIE,
    showResolutionFilter: Boolean = true,
    showLanguageFilters: Boolean = true,
    onDismiss: () -> Unit,
    onApply: (FilterState) -> Unit,
    onClear: () -> Unit,
) {
    var sortKey by remember { mutableStateOf("${currentState.sortBy}-${currentState.sortOrder}") }
    var genre by remember { mutableStateOf(currentState.genre) }
    var decade by remember { mutableStateOf(currentState.decade) }
    var region by remember { mutableStateOf(currentState.region) }
    var watchStatus by remember { mutableStateOf(currentState.watchStatus) }
    var resolution by remember { mutableStateOf(currentState.resolution) }
    var audioLanguage by remember { mutableStateOf(currentState.audioLanguage) }
    var subtitleLanguage by remember { mutableStateOf(currentState.subtitleLanguage) }

    val genreOptions = if (mediaType == MediaType.MOVIE) MOVIE_GENRE_OPTIONS else TV_SHOW_GENRE_OPTIONS

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(16.dp),
            color = LumiSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.filter),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LumiOnSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = LumiOnSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    FilterSection(title = stringResource(R.string.filter_sort)) {
                        FilterChipRow(
                            options = SORT_OPTIONS.map { it.first to stringResource(it.second) },
                            selectedValue = sortKey,
                            onSelect = { sortKey = it ?: "addedAt-desc" },
                        )
                    }

                    FilterSection(title = stringResource(R.string.filter_status)) {
                        FilterChipRow(
                            options = WATCH_STATUS_OPTIONS.map { it.first to stringResource(it.second) },
                            selectedValue = watchStatus,
                            onSelect = { watchStatus = it },
                        )
                    }

                    FilterSection(title = stringResource(R.string.filter_genre)) {
                        FilterChipRow(
                            options = genreOptions.map { it.first to stringResource(it.second) },
                            selectedValue = genre,
                            onSelect = { genre = it },
                        )
                    }

                    FilterSection(title = stringResource(R.string.filter_decade)) {
                        FilterChipRow(
                            options = DECADE_OPTIONS.map { it.first to stringResource(it.second) },
                            selectedValue = decade,
                            onSelect = { decade = it },
                        )
                    }

                    FilterSection(title = stringResource(R.string.filter_region)) {
                        FilterChipRow(
                            options = REGION_OPTIONS.map { it.first to stringResource(it.second) },
                            selectedValue = region,
                            onSelect = { region = it },
                        )
                    }

                    if (showResolutionFilter && mediaType == MediaType.MOVIE) {
                        FilterSection(title = stringResource(R.string.filter_resolution)) {
                            FilterChipRow(
                                options = RESOLUTION_OPTIONS.map { it.first to stringResource(it.second) },
                                selectedValue = resolution,
                                onSelect = { resolution = it },
                            )
                        }
                    }

                    if (showLanguageFilters) {
                        FilterSection(title = stringResource(R.string.filter_audio_language)) {
                            FilterChipRow(
                                options = LANGUAGE_OPTIONS.map { it.first to stringResource(it.second) },
                                selectedValue = audioLanguage,
                                onSelect = { audioLanguage = it },
                            )
                        }

                        FilterSection(title = stringResource(R.string.filter_subtitle_language)) {
                            FilterChipRow(
                                options = LANGUAGE_OPTIONS.map { it.first to stringResource(it.second) },
                                selectedValue = subtitleLanguage,
                                onSelect = { subtitleLanguage = it },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "filter_dialog_clear_button" },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = LumiOnSurface,
                        ),
                    ) {
                        Text(stringResource(R.string.filter_clear))
                    }
                    Button(
                        onClick = {
                            val parts = sortKey.split("-")
                            val newSortBy = parts.getOrNull(0) ?: "addedAt"
                            val newSortOrder = parts.getOrNull(1) ?: "desc"
                            onApply(
                                FilterState(
                                    sortBy = newSortBy,
                                    sortOrder = newSortOrder,
                                    genre = genre,
                                    decade = decade,
                                    region = region,
                                    watchStatus = watchStatus,
                                    resolution = resolution,
                                    audioLanguage = audioLanguage,
                                    subtitleLanguage = subtitleLanguage,
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "filter_dialog_apply_button" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LumiPrimary,
                        ),
                    ) {
                        Text(stringResource(R.string.filter_apply))
                    }
                }
            }
        }
    }
}

// ============================================================
// ============================================================

@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = LumiOnSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun FilterChipRow(
    options: List<Pair<String?, String>>,
    selectedValue: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (value, label) ->
            FilterChip(
                label = label,
                isSelected = selectedValue == value,
                onClick = { onSelect(value) },
            )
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
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "filter-chip-scale",
    )

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isFocused) 1.dp else 1.dp,
                color = when {
                    isFocused -> LumiCardBorderFocused
                    isSelected -> LumiPrimary
                    else -> LumiSurfaceVariant
                },
                shape = RoundedCornerShape(20.dp),
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clickable(onClick = onClick)
            .focusable()
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent {
                if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER && it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    onClick()
                    true
                } else false
            },
        color = if (isSelected) LumiPrimary.copy(alpha = 0.2f) else LumiSurfaceVariant,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = LumiPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isSelected) LumiPrimary else LumiOnSurface,
            )
        }
    }
}
