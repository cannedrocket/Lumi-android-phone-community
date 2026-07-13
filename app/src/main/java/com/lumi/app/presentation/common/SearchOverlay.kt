package com.lumi.app.presentation.common

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.QuickSearchResultDto
import com.lumi.app.presentation.search.SearchViewModel
import com.lumi.app.presentation.theme.*

@Composable
fun SearchOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onItemClick: (type: String, id: String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            initialOffsetY = { it / 3 },
        ),
        exit = fadeOut(tween(150)) + slideOutVertically(
            animationSpec = tween(200),
            targetOffsetY = { it / 4 },
        ),
    ) {
        SearchOverlayContent(
            onDismiss = onDismiss,
            onItemClick = onItemClick,
            viewModel = viewModel,
        )
    }
}

// =============================================
// =============================================

@Composable
private fun SearchOverlayContent(
    onDismiss: () -> Unit,
    onItemClick: (String, String) -> Unit,
    viewModel: SearchViewModel,
) {
    val state by viewModel.state.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "Search" },
    ) {
        SearchBar(
            query = state.query,
            onQueryChange = viewModel::updateQuery,
            onSearch = {
                viewModel.performSearch()
                focusManager.clearFocus()
            },
            onClose = onDismiss,
            focusRequester = focusRequester,
        )

        Spacer(modifier = Modifier.height(8.dp))

        when {
            state.quickResults.isNotEmpty() && state.searchResults.isEmpty() -> {
                QuickSuggestionsSection(
                    results = state.quickResults,
                    onResultClick = { result ->
                        viewModel.updateQuery(result.title)
                        viewModel.performSearch(result.title)
                        focusManager.clearFocus()
                    },
                )
            }

            state.searchResults.isNotEmpty() -> {
                SearchResultsGrid(
                    state = state,
                    viewModel = viewModel,
                    onItemClick = onItemClick,
                )
            }

            state.isSearching -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = LumiPrimary)
                }
            }

            state.query.isNotEmpty() && !state.isSearching && state.searchResults.isEmpty() && state.quickResults.isEmpty() -> {
                EmptyState()
            }

            else -> {
                DefaultContent(
                    state = state,
                    viewModel = viewModel,
                    focusManager = focusManager,
                )
            }
        }
    }
}

// =============================================
// =============================================

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var backFocused by remember { mutableStateOf(false) }
        val backScale by animateFloatAsState(
            targetValue = if (backFocused) 1.15f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "back-scale",
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "search_overlay_close_button" }
                .graphicsLayer { scaleX = backScale; scaleY = backScale }
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (backFocused) LumiSurfaceHigh else LumiSurfaceVariant,
                    RoundedCornerShape(12.dp),
                )
                .onFocusChanged { backFocused = it.isFocused }
                .focusable(),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = if (backFocused) LumiOnSurface else LumiOnSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            placeholder = {
                Text(
                    stringResource(R.string.search_hint),
                    color = LumiOnSurfaceVariant.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = LumiPrimary,
                    modifier = Modifier.size(22.dp),
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = LumiOnSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LumiOnSurface),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LumiPrimary.copy(alpha = 0.6f),
                unfocusedBorderColor = LumiSurfaceHigh,
                cursorColor = LumiPrimary,
                focusedTextColor = LumiOnSurface,
                unfocusedTextColor = LumiOnSurface,
                focusedContainerColor = LumiSurface,
                unfocusedContainerColor = LumiSurface.copy(alpha = 0.8f),
            ),
        )
    }
}

// =============================================
// =============================================

@Composable
private fun QuickSuggestionsSection(
    results: List<QuickSearchResultDto>,
    onResultClick: (QuickSearchResultDto) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(results, key = { "${it.title}_${it.year}" }) { result ->
            QuickSuggestionItem(
                result = result,
                onClick = { onResultClick(result) },
            )
        }
    }
}

@Composable
private fun QuickSuggestionItem(
    result: QuickSearchResultDto,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "suggestion-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isFocused) LumiSurfaceVariant else Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(10.dp))
                else Modifier
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else false
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = if (isFocused) LumiPrimary else LumiOnSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyLarge,
                color = LumiOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            result.year?.let {
                Text(
                    text = "$it · ${result.type}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = LumiPrimary.copy(alpha = 0.12f),
        ) {
            Text(
                text = result.type.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LumiPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

// =============================================
// =============================================

@Composable
private fun SearchResultsGrid(
    state: com.lumi.app.presentation.search.SearchState,
    viewModel: SearchViewModel,
    onItemClick: (String, String) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val firstItemFocusRequester = remember { FocusRequester() }

    var prevHadResults by remember { mutableStateOf(false) }
    LaunchedEffect(state.searchResults.isNotEmpty()) {
        if (state.searchResults.isNotEmpty() && !prevHadResults) {
            prevHadResults = true
            kotlinx.coroutines.delay(150)
            try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
        } else if (state.searchResults.isEmpty()) {
            prevHadResults = false
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= totalItems - 6
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    val firstResultId = state.searchResults.firstOrNull()?.id

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "${state.searchResults.size} results",
            style = MaterialTheme.typography.titleSmall,
            color = LumiOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp),
        )

        TvScrollOptimized(gridState) { gridModifier ->
            val hPad = ResponsiveGrid.horizontalPadding
            LazyVerticalGrid(
                columns = ResponsiveGrid.posterColumns,
                state = gridState,
                contentPadding = PaddingValues(start = hPad, end = hPad, top = 8.dp, bottom = 200.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = gridModifier.fillMaxSize(),
            ) {
                items(state.searchResults, key = { it.id }) { item ->
                    MediaCard(
                        title = item.title,
                        posterUrl = viewModel.getPosterUrl(item),
                        year = item.year,
                        endYear = item.endYear,
                        testId = "media_card_${item.id}",
                        modifier = if (item.id == firstResultId)
                            Modifier.focusRequester(firstItemFocusRequester)
                        else
                            Modifier,
                        onClick = { onItemClick(item.type, item.id) },
                    )
                }
            }
        }
    }
}

// =============================================
// =============================================

@Composable
private fun DefaultContent(
    state: com.lumi.app.presentation.search.SearchState,
    viewModel: SearchViewModel,
    focusManager: androidx.compose.ui.focus.FocusManager,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        if (state.searchHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.search_history),
                        style = MaterialTheme.typography.titleMedium,
                        color = LumiOnSurface,
                    )
                    var clearFocused by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = viewModel::clearHistory,
                        modifier = Modifier
                            .onFocusChanged { clearFocused = it.isFocused }
                            .focusable()
                            .semantics { contentDescription = "search_overlay_clear_history_button" },
                    ) {
                        Text(
                            stringResource(R.string.clear_history),
                            color = if (clearFocused) LumiPrimary else LumiOnSurfaceVariant,
                        )
                    }
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.searchHistory) { item ->
                        HistoryChip(
                            query = item.query,
                            onClick = {
                                viewModel.searchFromHistory(item.query)
                                focusManager.clearFocus()
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = LumiOnSurfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.size(72.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.search_hint),
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiOnSurfaceVariant.copy(alpha = 0.6f),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Movies, TV Shows, People…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiOnSurfaceVariant.copy(alpha = 0.4f),
                )
            }
        }
    }
}

// =============================================
// =============================================

@Composable
private fun HistoryChip(
    query: String,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "history-chip-scale",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isFocused) LumiSurfaceHigh else LumiSurfaceVariant,
        modifier = Modifier
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(20.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else false
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = if (isFocused) LumiPrimary else LumiOnSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = query,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isFocused) LumiOnSurface else LumiOnSurfaceVariant,
            )
        }
    }
}

// =============================================
// =============================================

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.SearchOff,
                contentDescription = null,
                tint = LumiOnSurfaceVariant,
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.search_empty),
                style = MaterialTheme.typography.titleMedium,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}
