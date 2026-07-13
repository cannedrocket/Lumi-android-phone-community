package com.lumi.app.presentation.agent

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.AgentMessageDto
import com.lumi.app.data.remote.dto.AgentSessionDto
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon

@Composable
fun AgentScreen(
    onNavigateBack: () -> Unit,
    viewModel: AgentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground),
    ) {
        SessionSidebar(
            sessions = state.sessions,
            activeSessionId = state.activeSessionId,
            onSelectSession = viewModel::selectSession,
            onNewSession = viewModel::createSession,
            onDeleteSession = viewModel::deleteSession,
            isLoading = state.isLoadingSessions,
        )

        ChatArea(
            messages = state.messages,
            inputText = state.inputText,
            isSending = state.isSending,
            isLoadingMessages = state.isLoadingMessages,
            onInputChange = viewModel::updateInput,
            onSend = viewModel::sendMessage,
        )
    }
}

@Composable
private fun SessionSidebar(
    sessions: List<AgentSessionDto>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    isLoading: Boolean,
) {
    Column(
        modifier = Modifier
            .width(240.dp)
            .fillMaxHeight()
            .background(Color(0xFF111111))
            .padding(12.dp),
    ) {
        NewChatButton(onClick = onNewSession)

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = SidebarActiveIcon,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                )
            }
        } else if (sessions.isEmpty()) {
            Text(
                text = stringResource(R.string.no_sessions),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
                modifier = Modifier.padding(8.dp),
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(
                    items = sessions,
                    key = { it.id },
                ) { session ->
                    SessionItem(
                        session = session,
                        isActive = session.id == activeSessionId,
                        onClick = { onSelectSession(session.id) },
                        onDelete = { onDeleteSession(session.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NewChatButton(onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "new-chat-button-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isFocused) SidebarActiveIcon.copy(alpha = 0.2f) else LumiSurfaceVariant,
                RoundedCornerShape(8.dp),
            )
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
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = null,
            tint = if (isFocused) SidebarActiveIcon else LumiOnSurface,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.new_chat),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isFocused) SidebarActiveIcon else LumiOnSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SessionItem(
    session: AgentSessionDto,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "session-item-scale",
    )

    val bgColor = when {
        isActive -> SidebarActiveIcon.copy(alpha = 0.1f)
        isFocused -> LumiSurfaceHigh
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor, RoundedCornerShape(6.dp))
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
            }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.ChatBubbleOutline,
            contentDescription = null,
            tint = if (isActive) SidebarActiveIcon else LumiOnSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = session.title ?: "Chat ${session.id.take(6)}",
            style = MaterialTheme.typography.bodySmall,
            color = if (isActive) LumiOnSurface else LumiOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChatArea(
    messages: List<AgentMessageDto>,
    inputText: String,
    isSending: Boolean,
    isLoadingMessages: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 1.dp)
            .background(LumiBackground),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (isLoadingMessages) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = SidebarActiveIcon)
                }
            } else if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = SidebarActiveIcon.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp),
                        )
                        Text(
                            text = stringResource(R.string.agent_welcome),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                }
            } else {
                val listState = rememberLazyListState()

                LaunchedEffect(messages.size) {
                    if (messages.isNotEmpty()) {
                        listState.animateScrollToItem(messages.size - 1)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = messages,
                        key = { it.id },
                    ) { message ->
                        MessageBubble(message = message)
                    }

                    if (isSending) {
                        item {
                            ThinkingIndicator()
                        }
                    }
                }
            }
        }

        ChatInputBar(
            text = inputText,
            onTextChange = onInputChange,
            onSend = onSend,
            isSending = isSending,
        )
    }
}

@Composable
private fun MessageBubble(message: AgentMessageDto) {
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SidebarActiveIcon.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.SmartToy,
                    contentDescription = null,
                    tint = SidebarActiveIcon,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isUser) SidebarActiveIcon.copy(alpha = 0.15f)
                    else LumiSurfaceVariant,
                )
                .padding(12.dp),
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurface,
                lineHeight = 22.sp,
            )
        }

        if (isUser) {
            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LumiSurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = LumiOnSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ThinkingIndicator() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 40.dp),
    ) {
        CircularProgressIndicator(
            color = SidebarActiveIcon,
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
        )
        Text(
            text = stringResource(R.string.agent_thinking),
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
        )
    }
}

@Composable
private fun ChatInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isSending: Boolean,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chat-input-scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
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
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { isFocused = it.isFocused }
                .semantics { contentDescription = "agent_message_input" },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LumiOnSurface),
            singleLine = false,
            maxLines = 3,
            cursorBrush = SolidColor(SidebarActiveIcon),
            decorationBox = { innerTextField ->
                Box {
                    if (text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.type_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumiOnSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    innerTextField()
                }
            },
        )

        Spacer(modifier = Modifier.width(12.dp))

        var sendFocused by remember { mutableStateOf(false) }
        val sendAnimatedScale by animateFloatAsState(
            targetValue = if (sendFocused) 1.1f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "send-button-scale",
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        isSending -> LumiSurfaceHigh
                        sendFocused -> SidebarActiveIcon
                        text.isNotEmpty() -> SidebarActiveIcon.copy(alpha = 0.8f)
                        else -> LumiSurfaceHigh
                    },
                )
                .graphicsLayer { scaleX = sendAnimatedScale; scaleY = sendAnimatedScale }
                .onFocusChanged { sendFocused = it.isFocused }
                .focusable()
                .clickable { if (!isSending) onSend() }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                        !isSending &&
                        (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                         keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                    ) { onSend(); true } else false
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isSending) Icons.Default.HourglassTop else Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.send_message),
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
