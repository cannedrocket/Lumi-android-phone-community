package com.lumi.app.presentation.anime

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.AnimeCastMemberDto
import com.lumi.app.data.remote.dto.AnimeFranchiseDetailDto
import com.lumi.app.data.remote.dto.AnimeFranchiseDto
import com.lumi.app.data.remote.dto.AnimeIncludedItemDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.theme.*

@Composable
fun AnimeScreen(
    onNavigateBack: () -> Unit,
    onMovieClick: (String) -> Unit,
    onTvShowClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnimeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    BackHandler(enabled = state.selectedDetail != null) {
        viewModel.closeDetail()
    }

    val detail = state.selectedDetail
    when {
        detail != null -> AnimeDetailContent(
            detail = detail,
            buildImageUrl = viewModel::buildImageUrl,
            onNavigateBack = viewModel::closeDetail,
            onMovieClick = onMovieClick,
            onTvShowClick = onTvShowClick,
            modifier = modifier,
        )
        state.isLoading -> LoadingScreen(modifier = modifier.semantics { contentDescription = "anime_view" })
        state.errorMessage != null -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = viewModel::refresh,
        )
        else -> AnimeListContent(
            state = state,
            buildImageUrl = viewModel::buildImageUrl,
            onOpenFranchise = viewModel::openFranchise,
            onLoadMore = viewModel::loadMore,
            modifier = modifier,
        )
    }
}

@Composable
private fun AnimeListContent(
    state: AnimeUiState,
    buildImageUrl: (String?) -> String?,
    onOpenFranchise: (String) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "anime_view" }
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 28.dp),
    ) {
        item {
            AnimeHeader(total = state.items.size)
        }
        item {
            AnimeFilterRail()
        }

        if (state.items.isEmpty()) {
            item { AnimeEmptyPanel() }
        } else {
            items(state.items, key = { it.id }) { franchise ->
                AnimeFranchiseCard(
                    franchise = franchise,
                    posterUrl = buildImageUrl(franchise.posterPath),
                    onClick = { onOpenFranchise(franchise.id) },
                )
            }
        }

        if (state.hasMore && state.items.isNotEmpty()) {
            item {
                Button(
                    onClick = onLoadMore,
                    enabled = !state.isLoadingMore,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isLoadingMore) "Loading..." else "Load more")
                }
            }
        }
    }
}

@Composable
private fun AnimeDetailContent(
    detail: AnimeFranchiseDetailDto,
    buildImageUrl: (String?) -> String?,
    onNavigateBack: () -> Unit,
    onMovieClick: (String) -> Unit,
    onTvShowClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "anime_detail_view" }
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
    ) {
        item {
            TextButton(
                onClick = onNavigateBack,
                modifier = Modifier.semantics { contentDescription = "Back" },
            ) {
                Text(text = stringResource(R.string.back))
            }
        }
        item {
            AnimeDetailHero(
                detail = detail,
                posterUrl = buildImageUrl(detail.posterPath),
            )
        }

        if (!detail.genres.isNullOrEmpty()) {
            item {
                AnimeTagRow(detail.genres)
            }
        }

        if (!detail.overview.isNullOrBlank()) {
            item {
                Text(
                    text = detail.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        item {
            SectionTitle("Included Titles")
        }
        items(detail.items, key = { it.id }) { item ->
            AnimeIncludedItemCard(
                item = item,
                posterUrl = buildImageUrl(item.posterPath),
                onClick = {
                    if (item.type.equals("series", ignoreCase = true)) {
                        onTvShowClick(item.id)
                    } else {
                        onMovieClick(item.id)
                    }
                },
            )
        }

        val cast = collectAnimeCast(detail)
        if (cast.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.anime_characters))
            }
            item {
                AnimeCastList(cast, buildImageUrl)
            }
        }
    }
}

@Composable
private fun AnimeHeader(total: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(LucideIcons.Sparkles, contentDescription = null, tint = LumiPrimary, modifier = Modifier.size(22.dp))
            Text(
                text = stringResource(R.string.anime).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = LumiOnSurfaceVariant,
            )
            if (total > 0) {
                Text(
                    text = "$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiOnSurfaceVariant,
                    modifier = Modifier.semantics { contentDescription = "anime_total" },
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.anime_series),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = LumiOnSurface,
            )
            Text(
                text = "/",
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurfaceVariant,
            )
            Text(
                text = "Movies / OVA",
                style = MaterialTheme.typography.headlineMedium,
                color = LumiOnSurface,
            )
        }
    }
}

@Composable
private fun AnimeFilterRail() {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimeFilterChip(text = stringResource(R.string.anime_all), selected = true)
        AnimeFilterChip(text = stringResource(R.string.anime_series), selected = false)
        AnimeFilterChip(text = "Movies / OVA", selected = false)
    }
}

@Composable
private fun AnimeFilterChip(text: String, selected: Boolean) {
    Surface(
        color = if (selected) LumiPrimary else LumiSurfaceContainer,
        contentColor = if (selected) LumiBackground else LumiOnSurface,
        shape = MaterialTheme.shapes.large,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun AnimeFranchiseCard(
    franchise: AnimeFranchiseDto,
    posterUrl: String?,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "anime_card_${franchise.id}" }
            .focusable()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = LumiSurfaceContainer),
        border = BorderStroke(1.dp, LumiSurfaceHigh),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LumiImage(
                model = posterUrl,
                contentDescription = franchise.displayTitle,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier
                    .width(92.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = franchise.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiOnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimeMetaLine(franchise.year, franchise.endYear, franchise.itemCount, franchise.rating)
                if (!franchise.genres.isNullOrEmpty()) {
                    Text(
                        text = franchise.genres.take(4).joinToString(" / "),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeDetailHero(
    detail: AnimeFranchiseDetailDto,
    posterUrl: String?,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LumiImage(
            model = posterUrl,
            contentDescription = detail.displayTitle,
            placeholderKind = LumiImagePlaceholderKind.POSTER,
            modifier = Modifier
                .width(116.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = detail.displayTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = LumiOnSurface,
                fontWeight = FontWeight.Bold,
            )
            AnimeMetaLine(detail.year, detail.endYear, detail.items.size, detail.rating)
            val sources = buildList {
                detail.studios?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" / ")) }
                detail.networks?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" / ")) }
            }
            if (sources.isNotEmpty()) {
                Text(
                    text = sources.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnimeMetaLine(year: Int?, endYear: Int?, itemCount: Int?, rating: Double?) {
    val parts = buildList {
        if (year != null && endYear != null && endYear != year) add("$year-$endYear") else year?.let { add("$it") }
        itemCount?.let { add("$it titles") }
        rating?.let { add(String.format("%.1f", it)) }
    }
    if (parts.isNotEmpty()) {
        Text(
            text = parts.joinToString("  •  "),
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
        )
    }
}

@Composable
private fun AnimeTagRow(tags: List<String>) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tags.forEach { tag ->
            Surface(
                color = LumiSurfaceContainer,
                contentColor = LumiOnSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, LumiSurfaceHigh),
            ) {
                Text(
                    text = tag,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun AnimeIncludedItemCard(
    item: AnimeIncludedItemDto,
    posterUrl: String?,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "anime_detail_item_${item.id}" }
            .focusable()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = LumiSurfaceContainer),
        border = BorderStroke(1.dp, LumiSurfaceHigh),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumiImage(
                model = posterUrl,
                contentDescription = item.title,
                placeholderKind = LumiImagePlaceholderKind.POSTER,
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiOnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildList {
                        add(if (item.type.equals("series", ignoreCase = true)) "Series" else "Movie / OVA")
                        item.year?.let { add("$it") }
                        item.seasonCount?.let { add("$it seasons") }
                        item.episodeCount?.let { add("$it episodes") }
                    }.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnimeCastList(
    cast: List<AnimeCastMemberDto>,
    buildImageUrl: (String?) -> String?,
) {
    Column(
        modifier = Modifier.semantics { contentDescription = "anime_cast_list" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        cast.take(12).forEachIndexed { index, member ->
            val stableKey = animeCastStableKey(member, index)
            val characterName = firstNonBlank(member.characterName, member.character, member.role, member.name) ?: member.name
            val voiceActorName = firstNonBlank(member.voiceActorName, member.name) ?: member.name
            val voiceActorImage = firstNonBlank(member.voiceActorImage, member.profilePath)
            val characterImage = firstNonBlank(member.characterImage)?.takeUnless { it == voiceActorImage }
            Surface(
                color = LumiSurfaceContainer,
                contentColor = LumiOnSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, LumiSurfaceHigh),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "anime_cast_person_$stableKey" },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimeCastPortrait(
                        imageUrl = buildImageUrl(characterImage),
                        roleLabel = stringResource(R.string.anime_character),
                        name = characterName,
                        widthDp = 74,
                        heightDp = 96,
                    )
                    AnimeCastPortrait(
                        imageUrl = buildImageUrl(voiceActorImage),
                        roleLabel = stringResource(R.string.anime_voice_actor),
                        name = voiceActorName,
                        widthDp = 74,
                        heightDp = 96,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = characterName,
                            style = MaterialTheme.typography.titleSmall,
                            color = LumiOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = voiceActorName,
                            style = MaterialTheme.typography.bodySmall,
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

@Composable
private fun AnimeCastPortrait(
    imageUrl: String?,
    roleLabel: String,
    name: String,
    widthDp: Int,
    heightDp: Int,
) {
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(10.dp)),
    ) {
        LumiImage(
            model = imageUrl,
            contentDescription = "$roleLabel: $name",
            placeholderKind = LumiImagePlaceholderKind.AVATAR,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Surface(
            color = LumiBackground.copy(alpha = 0.72f),
            contentColor = LumiOnSurface,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        ) {
            Text(
                text = roleLabel,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = LumiOnSurface,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun AnimeEmptyPanel() {
    Card(colors = CardDefaults.cardColors(containerColor = LumiSurface), border = BorderStroke(1.dp, LumiSurfaceHigh)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(LucideIcons.Sparkles, contentDescription = null, tint = LumiPrimary, modifier = Modifier.size(34.dp))
            Text(text = stringResource(R.string.anime_no_content), style = MaterialTheme.typography.titleMedium, color = LumiOnSurface)
        }
    }
}

private fun collectAnimeCast(detail: AnimeFranchiseDetailDto): List<AnimeCastMemberDto> {
    val seen = mutableSetOf<String>()
    return (detail.cast.orEmpty() + detail.items.flatMap { it.cast.orEmpty() })
        .filterIndexed { index, member ->
            val key = animeCastStableKey(member, index)
            seen.add(key)
        }
}

private fun firstNonBlank(vararg values: String?): String? {
    return values.firstOrNull { !it.isNullOrBlank() }?.trim()
}

private fun animeCastStableKey(member: AnimeCastMemberDto, fallbackIndex: Int): String {
    val raw = firstNonBlank(
        member.voiceActorId?.toString()?.trim('"'),
        member.characterId?.toString()?.trim('"'),
        member.id?.toString()?.trim('"'),
        member.voiceActorName,
        member.characterName,
        member.character,
        member.name,
    ) ?: fallbackIndex.toString()
    return raw.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifBlank { fallbackIndex.toString() }
}
