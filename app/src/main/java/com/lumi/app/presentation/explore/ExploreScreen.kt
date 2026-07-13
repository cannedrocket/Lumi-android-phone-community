package com.lumi.app.presentation.explore

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.TorrentResultDto
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon

@Composable
fun ExploreScreen(
    onNavigateBack: () -> Unit,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "Explore" },
    ) {
        ExploreHeader(
            isConnected = state.prowlarrStatus?.isConnected == true,
            indexerCount = state.indexers.size,
        )

        SearchBar(
            query = state.searchQuery,
            onQueryChange = viewModel::updateQuery,
            onSearch = viewModel::performSearch,
        )

        CategoryFilter(
            selected = state.selectedCategory,
            onSelect = viewModel::setCategory,
        )

        when {
            state.isSearching -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = SidebarActiveIcon)
                }
            }
            state.errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.errorMessage ?: "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumiOnSurfaceVariant,
                    )
                }
            }
            state.results.isEmpty() && state.searchQuery.isNotEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.explore_no_results),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumiOnSurfaceVariant,
                    )
                }
            }
            state.results.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Default.Explore,
                            contentDescription = null,
                            tint = LumiOnSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(64.dp),
                        )
                        Text(
                            text = stringResource(R.string.explore_search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiOnSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        state.totalResults?.let { total ->
                            Text(
                                text = "$total results",
                                style = MaterialTheme.typography.bodySmall,
                                color = LumiOnSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }

                    items(
                        items = state.results,
                        key = { it.guid },
                    ) { result ->
                        TorrentResultItem(
                            result = result,
                            formatSize = viewModel::formatSize,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreHeader(
    isConnected: Boolean,
    indexerCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.explore),
            style = MaterialTheme.typography.headlineMedium,
            color = LumiOnSurface,
            fontWeight = FontWeight.Bold,
        )

        Spacer(modifier = Modifier.width(16.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(LumiSurfaceVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Default.FiberManualRecord,
                contentDescription = null,
                tint = if (isConnected) Color.Green else Color.Red,
                modifier = Modifier.size(8.dp),
            )
            Text(
                text = if (isConnected) "Prowlarr ($indexerCount indexers)" else "Prowlarr disconnected",
                style = MaterialTheme.typography.labelSmall,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "search-bar-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LumiSurfaceVariant, RoundedCornerShape(12.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(12.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = LumiOnSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))

        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { isFocused = it.isFocused },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LumiOnSurface),
            singleLine = true,
            cursorBrush = SolidColor(SidebarActiveIcon),
            decorationBox = { innerTextField ->
                Box {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.explore_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumiOnSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Composable
private fun CategoryFilter(
    selected: ExploreCategory,
    onSelect: (ExploreCategory) -> Unit,
) {
    LazyRow(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(ExploreCategory.entries) { cat ->
            val label = when (cat) {
                ExploreCategory.ALL -> stringResource(R.string.category_all)
                ExploreCategory.MOVIES -> stringResource(R.string.category_movies)
                ExploreCategory.TV -> stringResource(R.string.category_tv)
                ExploreCategory.ANIME -> stringResource(R.string.category_anime)
                ExploreCategory.MUSIC -> stringResource(R.string.category_music)
            }
            ExploreCategoryChip(
                label = label,
                isSelected = selected == cat,
                onClick = { onSelect(cat) },
            )
        }
    }
}

@Composable
private fun ExploreCategoryChip(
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
        label = "explore-chip-scale",
    )

    val bgColor = when {
        isSelected -> SidebarActiveIcon.copy(alpha = 0.2f)
        isFocused -> LumiSurfaceHigh
        else -> LumiSurfaceVariant
    }
    val textColor = when {
        isSelected -> SidebarActiveIcon
        isFocused -> LumiOnSurface
        else -> LumiOnSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor, RoundedCornerShape(16.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(16.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) { onClick(); true } else false
            }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun TorrentResultItem(
    result: TorrentResultDto,
    formatSize: (Long) -> String,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "torrent-result-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isFocused) LumiSurfaceHigh else LumiSurfaceVariant,
                RoundedCornerShape(8.dp),
            )
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = result.indexerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = SidebarActiveIcon,
                )
                result.resolution?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiOnSurfaceVariant,
                    )
                }
                result.codec?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiOnSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = formatSize(result.size),
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurface,
            fontWeight = FontWeight.Medium,
        )

        Spacer(modifier = Modifier.width(16.dp))

        // Seeders / Leechers
        Column(horizontalAlignment = Alignment.End) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.seeders),
                    tint = Color.Green.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = (result.seeders ?: 0).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Green.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.leechers),
                    tint = Color.Red.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = (result.leechers ?: 0).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Red.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                )
            }
        }
    }
}
