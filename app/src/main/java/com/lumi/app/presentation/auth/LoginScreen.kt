package com.lumi.app.presentation.auth

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.R
import com.lumi.app.core.config.AppiumTestOverrides
import com.lumi.app.core.config.DebugDefaults
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.DiscoveredServer
import com.lumi.app.core.network.ServerDiscoveryService
import com.lumi.app.core.network.TrpcException
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.core.util.normalizeUrl
import com.lumi.app.data.repository.AuthRepository
import com.lumi.app.presentation.theme.*
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Login screen.
 *
 * The primary surface focuses on client PIN and QR login. Account/password and
 * manual server entry remain available from the advanced dialog.
 */
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val focusManager = LocalFocusManager.current
    val isTabletLayout = LocalConfiguration.current.screenWidthDp >= 600

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) onLoginSuccess()
    }

    DisposableEffect(Unit) {
        viewModel.startDiscovery()
        onDispose { viewModel.stopDiscovery() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .imePadding()
            .semantics { contentDescription = "login_view" }
            .pointerInput(Unit) {
                detectTapGestures { focusManager.clearFocus() }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isTabletLayout) {
            TabletClientLoginLayout(
                state = state,
                onPinChange = viewModel::updatePin,
                onPinLogin = viewModel::loginWithPin,
                onQrScanner = viewModel::openQrScanner,
                onAdvanced = viewModel::openAdvanced,
            )
        } else {
            PhoneClientLoginLayout(
                state = state,
                onPinChange = viewModel::updatePin,
                onPinLogin = viewModel::loginWithPin,
                onQrScanner = viewModel::openQrScanner,
                onAdvanced = viewModel::openAdvanced,
            )
        }
    }

    if (state.showAdvanced) {
        AdvancedLoginDialog(
            state = state,
            onDismiss = { viewModel.closeAdvanced() },
            onServerUrlChange = { viewModel.updateManualServerUrl(it) },
            onUseManualServer = { viewModel.useManualServer() },
            onSelectServer = { viewModel.useDiscoveredServer(it) },
            onRefreshServers = { viewModel.startDiscovery() },
            onUsernameChange = { viewModel.updateUsername(it) },
            onPasswordChange = { viewModel.updatePassword(it) },
            onPasswordLogin = { viewModel.login() },
            onNavigateToRegister = onNavigateToRegister,
            focusManager = focusManager,
            showUseServerButton = false,
            isTabletLayout = isTabletLayout,
        )
    }

    if (state.showQrScanner) {
        ClientLoginQrScanner(
            onCode = { viewModel.handleQrCode(it) },
            onDismiss = { viewModel.closeQrScanner() },
            onFailure = { viewModel.onQrScanFailure(it) },
        )
    }

    state.pendingQrPayload?.let {
        AlertDialog(
            onDismissRequest = { viewModel.cancelPendingQrPayload() },
            title = { Text(stringResource(R.string.qr_different_server_title)) },
            text = { Text(stringResource(R.string.qr_different_server_message)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmPendingQrPayload() },
                    modifier = Modifier.semantics { contentDescription = "login_qr_different_server_continue" },
                ) {
                    Text(stringResource(R.string.continue_login))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.cancelPendingQrPayload() },
                    modifier = Modifier.semantics { contentDescription = "login_qr_different_server_cancel" },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PhoneClientLoginLayout(
    state: LoginState,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    onQrScanner: () -> Unit,
    onAdvanced: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF050507),
                        Color(0xFF101012),
                        Color(0xFF17120A),
                    ),
                    start = Offset.Zero,
                    end = Offset(900f, 1300f),
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        LumiPrimary.copy(alpha = 0.20f),
                        LumiPrimary.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = Offset(520f, 120f),
                    radius = 520f,
                )
            )
            .semantics { contentDescription = "login_android_phone_layout" },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            ClientLoginHeader(
                horizontalAlignment = Alignment.CenterHorizontally,
                textAlign = TextAlign.Center,
                logoSize = 44.dp,
                titleStyle = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = 5.sp,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            ClientServerStatus(state)
            ClientLoginControls(
                state = state,
                onPinChange = onPinChange,
                onPinLogin = onPinLogin,
                onQrScanner = onQrScanner,
                onAdvanced = onAdvanced,
                usePinCodeBoxes = true,
                hidePinUntilServerSelected = true,
                showPinSubmit = false,
                autoSubmitPin = true,
                showDisabledReason = false,
                showOrDivider = true,
            )
        }
    }
}

@Composable
private fun TabletClientLoginLayout(
    state: LoginState,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    onQrScanner: () -> Unit,
    onAdvanced: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF050507),
                        Color(0xFF101012),
                        Color(0xFF17120A),
                    ),
                    start = Offset.Zero,
                    end = Offset(1400f, 1600f),
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        LumiPrimary.copy(alpha = 0.22f),
                        LumiPrimary.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                    center = Offset(760f, 120f),
                    radius = 720f,
                )
            )
            .semantics { contentDescription = "login_ipad_layout" },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1120.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 56.dp, vertical = 44.dp)
                .semantics { contentDescription = "login_android_tablet_layout" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ClientLoginHeader(
                horizontalAlignment = Alignment.CenterHorizontally,
                textAlign = TextAlign.Center,
                logoSize = 72.dp,
                titleStyle = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    lineHeight = 58.sp,
                    letterSpacing = 7.sp,
                ),
                subtitleStyle = MaterialTheme.typography.bodyLarge,
            )

            TextButton(
                onClick = onAdvanced,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { contentDescription = "login_advanced_button" },
            ) {
                Text(stringResource(R.string.advanced_settings), color = LumiPrimary)
            }

            Spacer(modifier = Modifier.height(42.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp)
                    .semantics { contentDescription = "login_android_tablet_content" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                TabletPinPanel(
                    state = state,
                    onPinChange = onPinChange,
                    onPinLogin = onPinLogin,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 430.dp),
                )

                TabletVerticalDivider(
                    modifier = Modifier
                        .width(112.dp)
                        .height(236.dp),
                )

                TabletQrPanel(
                    onQrScanner = onQrScanner,
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 430.dp),
                )
            }
        }
    }
}

@Composable
private fun MediumTabletClientLoginLayout(
    state: LoginState,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    onQrScanner: () -> Unit,
    onAdvanced: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 620.dp)
            .padding(horizontal = 48.dp, vertical = 40.dp)
            .semantics { contentDescription = "login_ipad_layout" },
        colors = CardDefaults.cardColors(containerColor = LumiSurfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .padding(36.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ClientLoginHeader(
                horizontalAlignment = Alignment.CenterHorizontally,
                textAlign = TextAlign.Center,
                titleStyle = MaterialTheme.typography.headlineMedium,
                subtitleStyle = MaterialTheme.typography.titleSmall,
            )
            ClientServerStatus(state)
            ClientLoginControls(
                state = state,
                onPinChange = onPinChange,
                onPinLogin = onPinLogin,
                onQrScanner = onQrScanner,
                onAdvanced = onAdvanced,
            )
        }
    }
}

@Composable
private fun TabletPinPanel(
    state: LoginState,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics { contentDescription = "login_ipad_pin_panel" },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ClientServerStatus(state)
        ClientLoginControls(
            state = state,
            onPinChange = onPinChange,
            onPinLogin = onPinLogin,
            onQrScanner = {},
            onAdvanced = {},
            usePinCodeBoxes = true,
            hidePinUntilServerSelected = true,
            showPinSubmit = false,
            autoSubmitPin = true,
            showDisabledReason = false,
            showQrButton = false,
            showAdvancedButton = false,
            pinCodeHeight = 64.dp,
            pinDigitSpacing = 10.dp,
        )
    }
}

@Composable
private fun TabletVerticalDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.semantics { contentDescription = "login_ipad_vertical_divider" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            LumiOnSurface.copy(alpha = 0.14f),
                            LumiPrimary.copy(alpha = 0.28f),
                            LumiOnSurface.copy(alpha = 0.14f),
                            Color.Transparent,
                        )
                    )
                )
        )
    }
}

@Composable
private fun TabletQrPanel(
    onQrScanner: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics { contentDescription = "login_ipad_qr_panel" },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        OutlinedButton(
            onClick = onQrScanner,
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .semantics { contentDescription = "login_qr_scan_button" },
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, LumiOnSurface.copy(alpha = 0.22f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = LumiOnSurfaceVariant.copy(alpha = 0.07f),
                contentColor = LumiOnSurface,
            ),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = stringResource(R.string.scan_qr_code),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun ClientLoginHeader(
    horizontalAlignment: Alignment.Horizontal,
    textAlign: TextAlign,
    logoSize: Dp = 56.dp,
    titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMedium.copy(letterSpacing = 6.sp),
    subtitleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Column(
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LumiLoginLogoMark(size = logoSize)

        Text(
            text = "LUMI",
            style = titleStyle,
            color = LumiOnSurface,
            textAlign = textAlign,
            modifier = Modifier.semantics { contentDescription = "login_logo" },
        )

        Text(
            text = stringResource(R.string.client_login_subtitle),
            style = subtitleStyle,
            color = LumiOnSurfaceVariant,
            textAlign = textAlign,
            modifier = Modifier.semantics { contentDescription = "login_client_login_hint" },
        )
    }
}

@Composable
private fun LumiLoginLogoMark(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
            )
            .semantics { contentDescription = "login_logo_mark" },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ClientLoginControls(
    state: LoginState,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    onQrScanner: () -> Unit,
    onAdvanced: () -> Unit,
    usePinCodeBoxes: Boolean = false,
    hidePinUntilServerSelected: Boolean = false,
    showPinSubmit: Boolean = true,
    autoSubmitPin: Boolean = false,
    showDisabledReason: Boolean = true,
    showOrDivider: Boolean = false,
    showQrButton: Boolean = true,
    showAdvancedButton: Boolean = true,
    pinCodeHeight: Dp = 56.dp,
    pinDigitSpacing: Dp = 7.dp,
) {
    var lastSubmittedPinKey by remember { mutableStateOf<String?>(null) }
    val normalizedPin = ClientLoginQrParser.normalizePin(state.pin)
    val autoSubmitKey = state.selectedServerUrl?.let { serverUrl ->
        normalizedPin?.let { pin -> "$serverUrl|$pin" }
    }

    LaunchedEffect(autoSubmitPin, autoSubmitKey, state.isLoading) {
        if (
            autoSubmitPin &&
            autoSubmitKey != null &&
            !state.isLoading &&
            lastSubmittedPinKey != autoSubmitKey
        ) {
            lastSubmittedPinKey = autoSubmitKey
            onPinLogin()
        }
    }

    LaunchedEffect(state.pin, state.selectedServerUrl) {
        if (normalizedPin == null || state.selectedServerUrl == null) {
            lastSubmittedPinKey = null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AnimatedVisibility(
            visible = !hidePinUntilServerSelected || state.selectedServerUrl != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            if (usePinCodeBoxes) {
                PinCodeLoginInput(
                    pin = state.pin,
                    enabled = state.selectedServerUrl != null && !state.isLoading,
                    onPinChange = onPinChange,
                    onPinLogin = onPinLogin,
                    height = pinCodeHeight,
                    digitSpacing = pinDigitSpacing,
                )
            } else {
                OutlinedTextField(
                    value = state.pin,
                    onValueChange = onPinChange,
                    label = { Text(stringResource(R.string.client_login_pin)) },
                    placeholder = { Text(stringResource(R.string.pin_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "login_pin_input" },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onPinLogin() }),
                    enabled = state.selectedServerUrl != null && !state.isLoading,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LumiPrimary,
                        cursorColor = LumiPrimary,
                    ),
                )
            }
        }

        if (showDisabledReason && state.selectedServerUrl == null) {
            Text(
                text = stringResource(R.string.pin_requires_server),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = "login_pin_disabled_reason" },
            )
        }

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                color = LumiError,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = "login_error_message" },
            )
        }

        if (showPinSubmit) {
            Button(
                onClick = onPinLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "login_pin_submit" },
                enabled = state.canSubmitPin,
                colors = ButtonDefaults.buttonColors(containerColor = LumiPrimary),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = LumiOnPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.sign_in_with_pin))
            }
        }

        if (showOrDivider) {
            OrDivider()
        }

        if (showQrButton) {
            OutlinedButton(
                onClick = onQrScanner,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .semantics { contentDescription = "login_qr_scan_button" },
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, LumiOnSurface.copy(alpha = 0.24f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LumiOnSurfaceVariant.copy(alpha = 0.08f),
                    contentColor = LumiOnSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.scan_qr_code))
            }
        }

        if (showAdvancedButton) {
            TextButton(
                onClick = onAdvanced,
                modifier = Modifier.semantics { contentDescription = "login_advanced_button" },
            ) {
                Text(stringResource(R.string.advanced_settings), color = LumiPrimary)
            }
        }
    }
}

@Composable
private fun PinCodeLoginInput(
    pin: String,
    enabled: Boolean,
    onPinChange: (String) -> Unit,
    onPinLogin: () -> Unit,
    height: Dp = 56.dp,
    digitSpacing: Dp = 7.dp,
) {
    var isFocused by remember { mutableStateOf(false) }
    val digits = remember(pin) { pin.filter { it.isDigit() }.take(6) }
    val activeIndex = minOf(digits.length, 5)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.client_login_pin),
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "login_pin_code_input" },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(digitSpacing),
            ) {
                repeat(6) { index ->
                    PinDigitBox(
                        digit = digits.getOrNull(index)?.toString().orEmpty(),
                        active = enabled && isFocused && index == activeIndex,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            BasicTextField(
                value = pin,
                onValueChange = onPinChange,
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.Transparent),
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onPinLogin() }),
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics { contentDescription = "login_pin_input" },
            )
        }
    }
}

@Composable
private fun PinDigitBox(
    digit: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(LumiOnSurfaceVariant.copy(alpha = if (digit.isNotEmpty()) 0.10f else 0.06f))
            .border(
                width = if (active) 2.dp else 1.2.dp,
                color = if (active) LumiPrimary else LumiOnSurface.copy(alpha = 0.24f),
                shape = RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = digit,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            ),
            color = LumiOnSurface,
        )
    }
}

@Composable
private fun OrDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "login_or_divider" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = LumiOnSurface.copy(alpha = 0.18f),
        )
        Text(
            text = stringResource(R.string.or_divider),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            ),
            color = LumiOnSurfaceVariant,
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = LumiOnSurface.copy(alpha = 0.18f),
        )
    }
}

@Composable
private fun TabletQrHint() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = LumiSurface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.scan_qr_code),
                style = MaterialTheme.typography.titleMedium,
                color = LumiOnSurface,
            )
            Text(
                text = stringResource(R.string.client_login_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ClientServerStatus(state: LoginState) {
    val selectedUrl = state.selectedServerUrl
    val selectedServer = state.discoveredServers.firstOrNull { it.url == selectedUrl }
        ?: state.discoveredServers.singleOrNull()
    val message = when {
        selectedUrl != null -> listOfNotNull(selectedServer?.name, selectedUrl)
            .joinToString(" · ")
        state.discoveredServers.size > 1 -> stringResource(R.string.local_server_status_multiple)
        state.isDiscovering -> stringResource(R.string.local_server_status_scanning)
        else -> stringResource(R.string.local_server_status_none)
    }
    val description = if (selectedUrl != null) "login_selected_server_state" else "login_discovery_state"
    val tint = when {
        selectedUrl != null -> LumiPrimary
        state.discoveredServers.size > 1 -> LumiWarning
        state.isDiscovering -> LumiOnSurfaceVariant
        else -> LumiError
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics { contentDescription = description },
        colors = CardDefaults.cardColors(containerColor = LumiOnSurfaceVariant.copy(alpha = 0.06f)),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Dns,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (selectedUrl != null) LumiOnSurface else LumiOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.isDiscovering && selectedUrl == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = LumiOnSurfaceVariant,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

@Composable
private fun AdvancedLoginDialog(
    state: LoginState,
    onDismiss: () -> Unit,
    onServerUrlChange: (String) -> Unit,
    onUseManualServer: () -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
    onRefreshServers: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    focusManager: androidx.compose.ui.focus.FocusManager,
    showUseServerButton: Boolean,
    isTabletLayout: Boolean,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isTabletLayout) 980.dp else 560.dp)
                .semantics { contentDescription = "login_advanced_sheet" },
            colors = CardDefaults.cardColors(containerColor = LumiSurfaceVariant),
        ) {
            Column(
                modifier = Modifier
                    .padding(if (isTabletLayout) 32.dp else 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.advanced_login),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LumiOnSurface,
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.semantics { contentDescription = "login_advanced_close_button" },
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }

                if (isTabletLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "login_ipad_advanced_layout" },
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            AdvancedServerSection(
                                state = state,
                                onServerUrlChange = onServerUrlChange,
                                onUseManualServer = onUseManualServer,
                                onSelectServer = onSelectServer,
                                onRefreshServers = onRefreshServers,
                                showUseServerButton = showUseServerButton,
                                focusManager = focusManager,
                            )

                            HorizontalDivider(color = LumiOnSurface.copy(alpha = 0.12f))

                            LanLoginContent(
                                state = state,
                                onUsernameChange = onUsernameChange,
                                onPasswordChange = onPasswordChange,
                                onLogin = onPasswordLogin,
                                onNavigateToRegister = onNavigateToRegister,
                                focusManager = focusManager,
                                title = stringResource(R.string.password_login),
                                showRegisterLink = false,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.semantics { contentDescription = "login_compact_advanced_layout" },
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        AdvancedServerSection(
                            state = state,
                            onServerUrlChange = onServerUrlChange,
                            onUseManualServer = onUseManualServer,
                            onSelectServer = onSelectServer,
                            onRefreshServers = onRefreshServers,
                            showUseServerButton = showUseServerButton,
                            focusManager = focusManager,
                        )

                        HorizontalDivider(color = LumiOnSurface.copy(alpha = 0.12f))

                        LanLoginContent(
                            state = state,
                            onUsernameChange = onUsernameChange,
                            onPasswordChange = onPasswordChange,
                            onLogin = onPasswordLogin,
                            onNavigateToRegister = {
                                onDismiss()
                                onNavigateToRegister()
                            },
                            focusManager = focusManager,
                        )

                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedServerSection(
    state: LoginState,
    onServerUrlChange: (String) -> Unit,
    onUseManualServer: () -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
    onRefreshServers: () -> Unit,
    showUseServerButton: Boolean,
    focusManager: androidx.compose.ui.focus.FocusManager,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "login_discovered_servers" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.lan_servers),
                style = MaterialTheme.typography.titleMedium,
                color = LumiOnSurface,
            )
            TextButton(
                onClick = onRefreshServers,
                modifier = Modifier.semantics { contentDescription = "login_refresh_servers_button" },
            ) {
                Text(stringResource(R.string.retry))
            }
        }

        when {
            state.discoveredServers.isEmpty() -> Text(
                text = if (state.isDiscovering) stringResource(R.string.scanning_network) else stringResource(R.string.no_servers_found),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = "login_lan_scanning" },
            )
            else -> state.discoveredServers.forEachIndexed { index, server ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectServer(server) }
                        .semantics { contentDescription = "login_discovered_server_$index" },
                    colors = CardDefaults.cardColors(containerColor = LumiSurface),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumiOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = server.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = LumiOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.manualServerUrl,
            onValueChange = onServerUrlChange,
            label = { Text(stringResource(R.string.server_address)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "login_server_url" },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (showUseServerButton) {
                        onUseManualServer()
                    } else {
                        focusManager.clearFocus()
                    }
                }
            ),
            enabled = !state.isLoading,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LumiPrimary,
                cursorColor = LumiPrimary,
            ),
        )

        if (showUseServerButton) {
            Button(
                onClick = onUseManualServer,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "login_advanced_use_server_button" },
                enabled = state.manualServerUrl.isNotBlank() && !state.isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = LumiPrimary),
            ) {
                Text(stringResource(R.string.use_this_server))
            }
        }
    }
}

/** Local account login form. */
@Composable
private fun LanLoginContent(
    state: LoginState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    focusManager: androidx.compose.ui.focus.FocusManager,
    title: String? = null,
    showRegisterLink: Boolean = true,
) {
    Text(
        text = title ?: stringResource(R.string.login),
        style = MaterialTheme.typography.headlineMedium,
        color = LumiOnSurface,
    )

    // Username input.
    OutlinedTextField(
        value = state.username,
        onValueChange = onUsernameChange,
        label = { Text(stringResource(R.string.username)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "login_username" },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) },
        ),
        enabled = !state.isLoading,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LumiPrimary,
            cursorColor = LumiPrimary,
        ),
    )

    // Password input.
    OutlinedTextField(
        value = state.password,
        onValueChange = onPasswordChange,
        label = { Text(stringResource(R.string.password)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "login_password" },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onLogin() }),
        enabled = !state.isLoading,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LumiPrimary,
            cursorColor = LumiPrimary,
        ),
    )

    // Error message.
    if (state.errorMessage != null) {
        Text(
            text = state.errorMessage!!,
            color = LumiError,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { contentDescription = "login_error_message" },
        )
    }

    val canSubmitLogin = state.username.isNotBlank() && state.password.isNotBlank() && !state.isLoading

    Button(
        onClick = onLogin,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (canSubmitLogin) {
                    "login_button"
                } else {
                    "login_button_disabled_state"
                }
            },
        enabled = canSubmitLogin,
        colors = ButtonDefaults.buttonColors(containerColor = LumiPrimary),
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = LumiOnPrimary,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(stringResource(R.string.login))
    }

    if (showRegisterLink) {
        RegisterLink(onNavigateToRegister)
    }
}

@Composable
private fun RegisterLink(onNavigateToRegister: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.no_account),
            style = MaterialTheme.typography.bodyMedium,
            color = LumiOnSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.register),
            style = MaterialTheme.typography.bodyMedium,
            color = LumiPrimary,
            modifier = Modifier
                .clickable(onClick = onNavigateToRegister)
                .semantics { contentDescription = "login_switch_to_register" },
        )
    }
}

// State and ViewModel.

data class LoginState(
    val username: String = DebugDefaults.username,
    val password: String = DebugDefaults.password,
    val pin: String = "",
    val manualServerUrl: String = DebugDefaults.serverUrl,
    val configuredServerUrl: String? = null,
    val selectedManualServerUrl: String? = null,
    val discoveredServers: List<DiscoveredServer> = emptyList(),
    val isDiscovering: Boolean = false,
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
    val showAdvanced: Boolean = false,
    val showQrScanner: Boolean = false,
    val pendingQrPayload: ClientLoginQrPayload? = null,
) {
    val selectedServerUrl: String?
        get() = selectedManualServerUrl
            ?: discoveredServers.singleOrNull()?.url

    val canSubmitPin: Boolean
        get() = selectedServerUrl != null
            && ClientLoginQrParser.normalizePin(pin) != null
            && !isLoading
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val userPreferences: UserPreferences,
    private val apiConfig: ApiConfig,
    private val discoveryService: ServerDiscoveryService,
) : ViewModel() {

    private val _state = MutableStateFlow(initialLoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            userPreferences.serverUrl.collect { savedServerUrl ->
                val url = DebugDefaults.serverUrlOrDefault(savedServerUrl)?.trimEnd('/')
                _state.update { state ->
                    state.copy(
                        configuredServerUrl = url,
                        manualServerUrl = state.manualServerUrl.ifBlank { url.orEmpty() },
                    )
                }
            }
        }
        viewModelScope.launch {
            discoveryService.discoveredServers.collect { servers ->
                _state.update { it.copy(discoveredServers = servers) }
            }
        }
        viewModelScope.launch {
            discoveryService.isDiscovering.collect { isDiscovering ->
                _state.update { it.copy(isDiscovering = isDiscovering) }
            }
        }
    }

    fun startDiscovery() {
        discoveryService.startDiscovery()
    }

    private fun initialLoginState(): LoginState {
        val appiumConfig = AppiumTestOverrides.current
        return LoginState(
            username = appiumConfig.initialUsername ?: DebugDefaults.username,
            password = appiumConfig.initialPassword ?: DebugDefaults.password,
            manualServerUrl = appiumConfig.initialServerUrl ?: DebugDefaults.serverUrl,
        )
    }

    fun stopDiscovery() {
        discoveryService.stopDiscovery()
    }

    fun openAdvanced() {
        _state.update { state ->
            state.copy(
                showAdvanced = true,
                errorMessage = null,
                manualServerUrl = state.selectedServerUrl ?: state.manualServerUrl.ifBlank { DebugDefaults.serverUrl },
            )
        }
    }

    fun closeAdvanced() {
        syncManualServerSelection(showInvalidError = false, closeAdvanced = false)
        _state.update { it.copy(showAdvanced = false) }
    }

    fun openQrScanner() {
        _state.update { it.copy(showQrScanner = true, errorMessage = null) }
    }

    fun closeQrScanner() {
        _state.update { it.copy(showQrScanner = false) }
    }

    fun updateUsername(value: String) {
        _state.update { it.copy(username = value, errorMessage = null) }
    }

    fun updatePassword(value: String) {
        _state.update { it.copy(password = value, errorMessage = null) }
    }

    fun updatePin(value: String) {
        _state.update { it.copy(pin = ClientLoginQrParser.formatPin(value), errorMessage = null) }
    }

    fun updateManualServerUrl(value: String) {
        _state.update { it.copy(manualServerUrl = value, errorMessage = null) }
    }

    fun useManualServer() {
        syncManualServerSelection(showInvalidError = true, closeAdvanced = true)
    }

    fun useDiscoveredServer(server: DiscoveredServer) {
        _state.update {
            it.copy(
                manualServerUrl = server.url,
                errorMessage = null,
            )
        }
    }

    private fun syncManualServerSelection(showInvalidError: Boolean, closeAdvanced: Boolean): Boolean {
        val normalized = ClientLoginQrParser.normalizeServerUrl(_state.value.manualServerUrl.normalizeUrl())
        if (normalized == null) {
            if (showInvalidError) {
                _state.update { it.copy(errorMessage = context.getString(R.string.invalid_url)) }
            }
            return false
        }
        selectClientLoginServer(normalized, closeAdvanced = closeAdvanced)
        return true
    }

    private fun selectClientLoginServer(serverUrl: String, closeAdvanced: Boolean) {
        viewModelScope.launch {
            apiConfig.updateBaseUrl(serverUrl)
            userPreferences.saveServerUrl(serverUrl)
            _state.update {
                it.copy(
                    selectedManualServerUrl = serverUrl,
                    configuredServerUrl = serverUrl,
                    manualServerUrl = serverUrl,
                    showAdvanced = if (closeAdvanced) false else it.showAdvanced,
                    errorMessage = null,
                )
            }
        }
    }

    fun loginWithPin() {
        loginWithPin(fromQrCode = false)
    }

    private fun loginWithPin(fromQrCode: Boolean) {
        val s = _state.value
        val serverUrl = s.selectedServerUrl
        val normalizedPin = ClientLoginQrParser.normalizePin(s.pin)
        if (serverUrl == null) {
            _state.update { it.copy(errorMessage = context.getString(R.string.pin_requires_server)) }
            return
        }
        if (normalizedPin == null) {
            _state.update { it.copy(errorMessage = context.getString(R.string.enter_client_pin)) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                apiConfig.updateBaseUrl(serverUrl)
                userPreferences.saveServerUrl(serverUrl)
                authRepository.loginWithClientPin(normalizedPin)
                _state.update { it.copy(isLoading = false, isSuccess = true) }
            } catch (e: TrpcException) {
                val errorMsg = when {
                    e.isForbidden -> context.getString(R.string.account_sign_in_denied)
                    e.isUnauthorized && fromQrCode -> context.getString(R.string.qr_login_verification_failed)
                    e.isUnauthorized -> context.getString(R.string.invalid_client_pin)
                    fromQrCode -> context.getString(R.string.qr_login_verification_failed)
                    else -> e.message
                }
                _state.update { it.copy(isLoading = false, errorMessage = errorMsg) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (fromQrCode) {
                            context.getString(R.string.qr_login_verification_failed)
                        } else {
                            "${context.getString(R.string.login_failed)}: ${e.message?.take(100)}"
                        }
                    )
                }
            }
        }
    }

    fun handleQrCode(rawValue: String) {
        closeQrScanner()
        val payload = ClientLoginQrParser.parse(rawValue).getOrElse {
            _state.update { state -> state.copy(errorMessage = context.getString(R.string.qr_invalid)) }
            return
        }
        val currentServerUrl = _state.value.selectedServerUrl
        if (currentServerUrl != null && currentServerUrl.trimEnd('/') != payload.serverUrl) {
            _state.update { it.copy(pendingQrPayload = payload) }
            return
        }
        loginWithQrPayload(payload)
    }

    fun onQrScanFailure(message: String) {
        _state.update { it.copy(showQrScanner = false, errorMessage = message) }
    }

    fun confirmPendingQrPayload() {
        val payload = _state.value.pendingQrPayload ?: return
        _state.update { it.copy(pendingQrPayload = null) }
        loginWithQrPayload(payload)
    }

    fun cancelPendingQrPayload() {
        _state.update { it.copy(pendingQrPayload = null) }
    }

    private fun loginWithQrPayload(payload: ClientLoginQrPayload) {
        _state.update {
            it.copy(
                selectedManualServerUrl = payload.serverUrl,
                configuredServerUrl = payload.serverUrl,
                manualServerUrl = payload.serverUrl,
                pin = ClientLoginQrParser.formatPin(payload.pin),
            )
        }
        loginWithPin(fromQrCode = true)
    }

    /** Logs in with username/password against the configured server URL. */
    fun login() {
        val s = _state.value
        if (s.username.isBlank() || s.password.isBlank()) return
        val normalizedServerUrl = ClientLoginQrParser.normalizeServerUrl(s.manualServerUrl.normalizeUrl())
        if (normalizedServerUrl == null) {
            _state.update { it.copy(errorMessage = context.getString(R.string.invalid_url)) }
            return
        }

        viewModelScope.launch {
            _state.value = s.copy(isLoading = true, errorMessage = null)
            try {
                apiConfig.updateBaseUrl(normalizedServerUrl)
                userPreferences.saveServerUrl(normalizedServerUrl)
                authRepository.login(s.username, s.password)
                _state.value = _state.value.copy(
                    isLoading = false,
                    isSuccess = true,
                    selectedManualServerUrl = normalizedServerUrl,
                    configuredServerUrl = normalizedServerUrl,
                    manualServerUrl = normalizedServerUrl,
                )
            } catch (e: TrpcException) {
                val errorMsg = when {
                    e.isForbidden -> context.getString(R.string.account_sign_in_denied)
                    e.isUnauthorized -> context.getString(R.string.invalid_credentials)
                    e.isNotFound -> context.getString(R.string.user_not_found)
                    else -> e.message
                }
                _state.value = _state.value.copy(isLoading = false, errorMessage = errorMsg)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "${context.getString(R.string.login_failed)}: ${e.message?.take(100)}"
                )
            }
        }
    }

}
