package com.lumi.app.presentation.search

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.lumi.app.presentation.common.MediaCard
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun SearchScreen(
    onNavigateBack: () -> Unit,
    onItemClick: (String, String) -> Unit, // (type, id)
    initialQuery: String? = null,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            viewModel.updateQuery(initialQuery)
            viewModel.performSearch(initialQuery)
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "Search" }
            .padding(top = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::updateQuery,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(stringResource(R.string.search_hint), color = LumiOnSurfaceVariant)
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = LumiOnSurfaceVariant)
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = LumiOnSurfaceVariant)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        viewModel.performSearch()
                        focusManager.clearFocus()
                    }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LumiPrimary,
                    unfocusedBorderColor = LumiSurfaceVariant,
                    cursorColor = LumiPrimary,
                    focusedTextColor = LumiOnSurface,
                    unfocusedTextColor = LumiOnSurface,
                ),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.quickResults.isNotEmpty() && state.searchResults.isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
            ) {
                items(state.quickResults) { result ->
                    var isFocused by remember { mutableStateOf(false) }
                    val animatedScale by animateFloatAsState(
                        targetValue = if (isFocused) 1.03f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "search-result-scale",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isFocused) LumiSurfaceVariant else androidx.compose.ui.graphics.Color.Transparent,
                                RoundedCornerShape(8.dp),
                            )
                            .then(
                                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                    viewModel.updateQuery(result.title)
                                    viewModel.performSearch(result.title)
                                    focusManager.clearFocus()
                                    true
                                } else false
                            }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = LumiOnSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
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
                    }
                }
            }
        }
        else if (state.query.isEmpty() && state.searchResults.isEmpty() && state.searchHistory.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_history),
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiOnSurface,
                )
                TextButton(
                    onClick = viewModel::clearHistory,
                    modifier = Modifier.semantics { contentDescription = "search_clear_history_button" },
                ) {
                    Text(stringResource(R.string.clear_history), color = LumiPrimary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.searchHistory) { item ->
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
                                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                    viewModel.searchFromHistory(item.query)
                                    true
                                } else false
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = LumiOnSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.query,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumiOnSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        else if (state.searchResults.isNotEmpty()) {
            val gridState = rememberLazyGridState()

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
                            onClick = { onItemClick(item.type, item.id) },
                        )
                    }
                }
            }
        }
        else if (state.isSearching) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = LumiPrimary)
            }
        }
        else if (state.query.isNotEmpty() && !state.isSearching) {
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
    }
}
