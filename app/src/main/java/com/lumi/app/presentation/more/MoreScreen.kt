package com.lumi.app.presentation.more

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.R
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.data.repository.AuthRepository
import com.lumi.app.presentation.common.ResponsiveGrid
import com.lumi.app.presentation.common.getMoreMenuItems
import com.lumi.app.presentation.auth.ClientLoginQrParser
import com.lumi.app.presentation.auth.ClientLoginQrScanner
import com.lumi.app.presentation.theme.*
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun MoreScreen(
    onNavigate: (String) -> Unit,
    hasAnime: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: MoreViewModel = hiltViewModel(),
) {
    val hPad = ResponsiveGrid.horizontalPadding
    val menuItems = getMoreMenuItems(hasAnime)
    val state by viewModel.state.collectAsState()
    var showTvLoginScanner by remember { mutableStateOf(false) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 200.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = hPad, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            TvLoginAuthorizationCard(
                isAuthorizing = state.isAuthorizingTvLogin,
                code = state.tvLoginCode,
                message = state.tvLoginMessage,
                error = state.tvLoginError,
                onCodeChange = viewModel::updateTvLoginCode,
                onAuthorizeCode = viewModel::authorizeTvLoginCode,
                onScan = {
                    viewModel.clearTvLoginMessage()
                    showTvLoginScanner = true
                },
            )
        }

        items(menuItems) { item ->
            val label = stringResource(item.labelResId)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.5f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = { onNavigate(item.route) })
                    .clearAndSetSemantics { contentDescription = label },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = LumiSurfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = stringResource(item.labelResId),
                        tint = LumiOnSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(item.labelResId),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = LumiOnSurface,
                    )
                }
            }
        }
    }

    if (showTvLoginScanner) {
        ClientLoginQrScanner(
            onCode = { rawValue ->
                showTvLoginScanner = false
                viewModel.authorizeTvLoginQr(rawValue)
            },
            onDismiss = { showTvLoginScanner = false },
            onFailure = { message ->
                showTvLoginScanner = false
                viewModel.onTvLoginScanFailure(message)
            },
        )
    }
}

@Composable
private fun TvLoginAuthorizationCard(
    isAuthorizing: Boolean,
    code: String,
    message: String?,
    error: String?,
    onCodeChange: (String) -> Unit,
    onAuthorizeCode: () -> Unit,
    onScan: () -> Unit,
) {
    val codeDigits = remember(code) { code.filter { it.isDigit() } }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "more_tv_login_authorization" },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = LumiSurfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = LumiOnSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.scan_tv_login_qr),
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiOnSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = message ?: error ?: stringResource(R.string.scan_tv_login_qr_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            error != null -> LumiError
                            message != null -> LumiSuccess
                            else -> LumiOnSurfaceVariant
                        },
                    )
                }

                FilledTonalButton(
                    onClick = onScan,
                    enabled = !isAuthorizing,
                    modifier = Modifier.semantics { contentDescription = "more_scan_tv_login_qr" },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = LumiPrimary.copy(alpha = 0.12f),
                        contentColor = LumiPrimary,
                    ),
                ) {
                    if (isAuthorizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LumiPrimary,
                        )
                    } else {
                        Text(stringResource(R.string.scan_qr_code))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    label = { Text(stringResource(R.string.tv_login_code)) },
                    placeholder = { Text(stringResource(R.string.tv_login_code_placeholder)) },
                    singleLine = true,
                    enabled = !isAuthorizing,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "more_tv_login_code_input" },
                )

                FilledTonalButton(
                    onClick = onAuthorizeCode,
                    enabled = codeDigits.length == 9 && !isAuthorizing,
                    modifier = Modifier.semantics { contentDescription = "more_authorize_tv_login_code" },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = LumiPrimary.copy(alpha = 0.12f),
                        contentColor = LumiPrimary,
                    ),
                ) {
                    Text(stringResource(R.string.authorize_tv_login_code))
                }
            }
        }
    }
}

// MARK: - ViewModel

data class MoreState(
    val isAuthorizingTvLogin: Boolean = false,
    val tvLoginCode: String = "",
    val tvLoginMessage: String? = null,
    val tvLoginError: String? = null,
)

@HiltViewModel
class MoreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val apiConfig: ApiConfig,
) : ViewModel() {
    private val _state = MutableStateFlow(MoreState())
    val state: StateFlow<MoreState> = _state.asStateFlow()

    fun clearTvLoginMessage() {
        _state.value = _state.value.copy(tvLoginMessage = null, tvLoginError = null)
    }

    fun onTvLoginScanFailure(message: String) {
        _state.value = _state.value.copy(tvLoginMessage = null, tvLoginError = message)
    }

    fun updateTvLoginCode(value: String) {
        _state.value = _state.value.copy(
            tvLoginCode = formatTvLoginCode(value),
            tvLoginMessage = null,
            tvLoginError = null,
        )
    }

    fun authorizeTvLoginCode() {
        val code = normalizeTvLoginCode(_state.value.tvLoginCode)
        if (code.length != 9) {
            _state.value = _state.value.copy(
                tvLoginMessage = null,
                tvLoginError = context.getString(R.string.enter_tv_login_code),
            )
            return
        }

        authorizeTvLogin(fromQrCode = false) { authRepository.authorizeTvLoginSessionByCode(code) }
    }

    fun authorizeTvLoginQr(rawValue: String) {
        val payload = ClientLoginQrParser.parseTvLogin(rawValue).getOrElse {
            _state.value = _state.value.copy(
                tvLoginMessage = null,
                tvLoginError = context.getString(R.string.tv_login_qr_invalid),
            )
            return
        }
        val currentServerUrl = ClientLoginQrParser.normalizeServerUrl(apiConfig.baseUrl.value)
        if (currentServerUrl != payload.serverUrl) {
            _state.value = _state.value.copy(
                tvLoginMessage = null,
                tvLoginError = context.getString(R.string.tv_login_server_mismatch),
            )
            return
        }

        authorizeTvLogin(fromQrCode = true) {
            authRepository.authorizeTvLoginSession(payload.sessionId, payload.secret)
        }
    }

    private fun authorizeTvLogin(
        fromQrCode: Boolean,
        action: suspend () -> com.lumi.app.data.remote.dto.TvLoginAuthorizationResponse,
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isAuthorizingTvLogin = true,
                tvLoginMessage = null,
                tvLoginError = null,
            )
            try {
                val response = action()
                _state.value = if (response.status == "APPROVED") {
                    _state.value.copy(
                        isAuthorizingTvLogin = false,
                        tvLoginCode = "",
                        tvLoginMessage = context.getString(R.string.tv_login_authorized),
                        tvLoginError = null,
                    )
                } else {
                    _state.value.copy(
                        isAuthorizingTvLogin = false,
                        tvLoginMessage = null,
                        tvLoginError = if (fromQrCode) {
                            context.getString(R.string.tv_login_qr_verification_failed)
                        } else {
                            response.status
                        },
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isAuthorizingTvLogin = false,
                    tvLoginMessage = null,
                    tvLoginError = if (fromQrCode) {
                        context.getString(R.string.tv_login_qr_verification_failed)
                    } else {
                        e.message ?: "TV login authorization failed"
                    },
                )
            }
        }
    }

    private fun normalizeTvLoginCode(value: String): String =
        value.filter { it.isDigit() }.take(9)

    private fun formatTvLoginCode(value: String): String {
        val digits = normalizeTvLoginCode(value)
        return digits.chunked(3).joinToString(" ")
    }
}
