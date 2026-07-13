package com.lumi.app.presentation.livetv

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import com.lumi.app.presentation.common.ResponsiveGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.lumi.app.R
import com.lumi.app.data.remote.dto.ChannelGroupDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.*

@Composable
fun LiveTvScreen(
    onNavigateBack: () -> Unit,
    onChannelClick: (String) -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    when {
        state.isLoading && state.channels.isEmpty() -> LoadingScreen()
        state.errorMessage != null && state.channels.isEmpty() -> {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadChannels,
            )
        }
        else -> {
            @OptIn(ExperimentalMaterial3Api::class)
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier
                    .fillMaxSize()
                    .background(LumiBackground),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                Text(
                    text = stringResource(R.string.live_tv),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiOnSurface,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (state.groups.isNotEmpty()) {
                    GroupFilterRow(
                        groups = state.groups,
                        selectedGroupId = state.selectedGroupId,
                        onSelectGroup = viewModel::selectGroup,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (state.channels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_channels),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                } else {
                    val gridState = rememberLazyGridState()

                    LaunchedEffect(gridState) {
                        snapshotFlow {
                            val layoutInfo = gridState.layoutInfo
                            val totalItems = layoutInfo.totalItemsCount
                            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            lastVisibleIndex to totalItems
                        }.collect { (lastVisible, total) ->
                            if (total > 0 && lastVisible >= total - 10) {
                                viewModel.loadMore()
                            }
                        }
                    }

                    TvScrollOptimized(gridState) { gridModifier ->
                        LazyVerticalGrid(
                            columns = ResponsiveGrid.channelColumns,
                            state = gridState,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f).then(gridModifier),
                            contentPadding = PaddingValues(bottom = 100.dp),
                        ) {
                            items(
                                items = state.channels,
                                key = { it.id },
                            ) { channel ->
                                ChannelCard(
                                    channel = channel,
                                    logoUrl = viewModel.getLogoUrl(channel.logoUrl),
                                    onClick = { onChannelClick(channel.id) },
                                    onFavoriteClick = { viewModel.toggleFavorite(channel.id) },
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
                                            modifier = Modifier.size(32.dp),
                                            color = LumiOnSurfaceVariant,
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
    }
}

@Composable
private fun GroupFilterRow(
    groups: List<ChannelGroupDto>,
    selectedGroupId: String?,
    onSelectGroup: (String?) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            GroupFilterButton(
                label = stringResource(R.string.all_channels),
                contentDescription = "live_tv_group_all",
                isSelected = selectedGroupId == null,
                onClick = { onSelectGroup(null) },
            )
        }
        items(
            items = groups,
            key = { it.id },
        ) { group ->
            GroupFilterButton(
                label = "${group.name} (${group.channelCount})",
                contentDescription = "live_tv_group_${group.id}",
                isSelected = selectedGroupId == group.id,
                onClick = { onSelectGroup(group.id) },
            )
        }
    }
}

@Composable
private fun GroupFilterButton(
    label: String,
    contentDescription: String,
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
        label = "group-filter-scale",
    )

    val bgColor = when {
        isSelected -> SidebarActiveIcon.copy(alpha = 0.2f)
        isFocused -> SidebarHoverBg
        else -> LumiSurfaceVariant
    }
    val textColor = when {
        isSelected -> SidebarActiveIcon
        isFocused -> LumiOnSurface
        else -> LumiOnSurfaceVariant
    }
    val borderColor = when {
        isFocused -> LumiCardBorderFocused
        isSelected -> SidebarActiveIcon.copy(alpha = 0.4f)
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor, RoundedCornerShape(20.dp))
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else false
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ChannelCard(
    channel: LiveTvChannelDto,
    logoUrl: String?,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "channel-card-scale",
    )

    val borderColor = if (isFocused) LumiCardBorderFocused else LumiCardBorder
    val bgColor = if (isFocused) LumiSurfaceHigh else LumiSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "channel_card_${channel.name}" }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else false
            }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LumiSurfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (logoUrl != null) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier.size(52.dp),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Icon(
                        Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = LumiOnSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        if (channel.isOnline) LumiSuccess else LumiOnSurfaceVariant.copy(alpha = 0.5f)
                    )
                    .border(1.5.dp, bgColor, CircleShape),
            )

            if (channel.isFavorite) {
                Icon(
                    Icons.Default.Favorite,
                    contentDescription = null,
                    tint = SidebarActiveIcon,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(14.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = channel.name,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
            color = LumiOnSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        val subtitle = channel.currentProgram?.title ?: channel.groupName
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LumiOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
