package com.filman.player.tv.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.filman.player.core.data.api.model.auth.DeviceSlotConflict
import com.filman.player.core.presentation.login.LoginState
import com.filman.player.core.presentation.login.LoginViewModel
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.theme.FilmanDarkGrey
import com.filman.player.core.presentation.theme.FilmanGrey
import com.filman.player.core.presentation.theme.FilmanPrimary
import com.filman.player.tv.ui.premium.TvLoginPremiumRequiredScreen

private val QrCodeSize = 150.dp
private val QrCodeFramePadding = 8.dp
private const val DeviceAuthorizationQrScheme = "filman"
private const val DeviceAuthorizationQrHost = "auth"
private const val DeviceAuthorizationQrPath = "device/confirm"
private const val DeviceAuthorizationDeviceCodeParam = "device_code"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvLoginScreen(
    viewModel: LoginViewModel,
    deviceLoginViewModel: TvDeviceLoginViewModel,
    onLoginSuccess: () -> Unit
) {
    val loginUiState by viewModel.uiState.collectAsState()
    val deviceUiState by deviceLoginViewModel.uiState.collectAsState()
    val sessionEndedRemotely by viewModel.sessionEndedRemotely.collectAsState()
    val appSlotPreferred by viewModel.appSlotPreferred.collectAsState()
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val usernameFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val loginFocusRequester = remember { FocusRequester() }
    val isManualLoading = loginUiState is LoginState.Loading

    LaunchedEffect(Unit) {
        usernameFocusRequester.requestFocus()
        viewModel.refreshSessionEndReason()
    }

    // Parowanie zawsze zajmuje slot "tv" po stronie backendu, wiec w trybie
    // testowym celowo go nie uruchamiamy - inaczej test na komputerze
    // wylogowalby aplikacje TV na prawdziwym telewizorze.
    LaunchedEffect(appSlotPreferred) {
        if (appSlotPreferred) {
            deviceLoginViewModel.stop()
        } else {
            deviceLoginViewModel.start()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            deviceLoginViewModel.stop()
        }
    }

    LaunchedEffect(loginUiState) {
        if (loginUiState is LoginState.Success) {
            onLoginSuccess()
        }
    }

    LaunchedEffect(deviceUiState.phase) {
        if (deviceUiState.phase == TvDeviceLoginPhase.Success) {
            onLoginSuccess()
        }
    }

    fun submitLogin() {
        viewModel.login(username.trim(), password)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF05080C),
                        Color(0xFF09131C),
                        Color.Black
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FilmanPrimary.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 52.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (sessionEndedRemotely) {
                TvSessionEndedBanner()
                Spacer(modifier = Modifier.height(20.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!appSlotPreferred) {
                    DeviceLoginPanel(
                        modifier = Modifier.weight(1.15f),
                        uiState = deviceUiState,
                        onPrimaryAction = deviceLoginViewModel::onPrimaryAction
                    )
                } else {
                    TvTestModeNotice(modifier = Modifier.weight(1.15f))
                }

                ManualLoginPanel(
                    modifier = if (appSlotPreferred) Modifier.fillMaxWidth() else Modifier.weight(0.85f),
                    uiState = loginUiState,
                    username = username,
                    password = password,
                    isLoading = isManualLoading,
                    usernameFocusRequester = usernameFocusRequester,
                    passwordFocusRequester = passwordFocusRequester,
                    loginFocusRequester = loginFocusRequester,
                    appSlotPreferred = appSlotPreferred,
                    onAppSlotPreferredChange = viewModel::setAppSlotPreferred,
                    onUsernameChange = {
                        username = it
                        viewModel.clearError()
                    },
                    onPasswordChange = {
                        password = it
                        viewModel.clearError()
                    },
                    onSubmit = ::submitLogin
                )
            }
        }
    }

    val slotConflict = (loginUiState as? LoginState.SlotConflict)?.conflict
    if (slotConflict != null) {
        TvSlotConflictDialog(
            conflict = slotConflict,
            onConfirm = viewModel::confirmSlotTakeOver,
            onDismiss = viewModel::dismissSlotConflict
        )
    }

    if (loginUiState is LoginState.PremiumRequired) {
        TvLoginPremiumRequiredScreen(
            onBackToLogin = viewModel::dismissPremiumRequired
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DeviceLoginPanel(
    modifier: Modifier = Modifier,
    uiState: TvDeviceLoginUiState,
    onPrimaryAction: () -> Unit
) {
    val pairing = uiState.pairing
    val qrUrl = pairing?.let { buildDeviceAuthorizationQrUrl(it.deviceCode) }
    
    val qrBitmap: ImageBitmap? = remember(qrUrl) {
        qrUrl?.let { url ->
            runCatching { generateQrCodeBitmap(url) }.getOrNull()
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = Color(0xDD12181F)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    color = FilmanPrimary.copy(alpha = 0.18f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = FilmanPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = t("device_auth.input.title"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = t("device_auth.input.subtitle"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            if (pairing != null || uiState.isBusy) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(QrCodeSize + (QrCodeFramePadding * 2))
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            qrBitmap != null -> {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = t("device_auth.qr.content_description"),
                                    modifier = Modifier.requiredSize(QrCodeSize),
                                    contentScale = ContentScale.FillBounds
                                )
                            }

                            uiState.isBusy -> {
                                CircularProgressIndicator(
                                    color = FilmanPrimary,
                                    modifier = Modifier.size(42.dp)
                                )
                            }

                            else -> {
                                Text(
                                    text = t("device_auth.qr.unavailable"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Black.copy(alpha = 0.68f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.height(QrCodeSize + (QrCodeFramePadding * 2)),
                        verticalArrangement = Arrangement.Center
                    ) {
                        AuthorizationCodeDisplay(pairing?.userCode)

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (pairing != null) uiState.remainingSeconds.formatAsTimer() else "--:--",
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            StatusBadge(
                label = when (uiState.phase) {
                    TvDeviceLoginPhase.InitialLoading -> t("tv_login.device.status.preparing")
                    TvDeviceLoginPhase.Ready -> t("tv_login.device.status.ready")
                    TvDeviceLoginPhase.WaitingForConfirmation -> t("tv_login.device.status.waiting")
                    TvDeviceLoginPhase.AccessDenied -> t("tv_login.device.status.denied")
                    TvDeviceLoginPhase.Expired -> t("tv_login.device.status.expired")
                    TvDeviceLoginPhase.NetworkError -> t("tv_login.device.status.network_error")
                    TvDeviceLoginPhase.AuthorizationConsumed -> t("tv_login.device.status.consumed")
                    TvDeviceLoginPhase.RateLimited -> t("tv_login.device.status.rate_limited")
                    TvDeviceLoginPhase.Success -> t("tv_login.device.status.success")
                },
                backgroundColor = when (uiState.phase) {
                    TvDeviceLoginPhase.AccessDenied,
                    TvDeviceLoginPhase.NetworkError,
                    TvDeviceLoginPhase.AuthorizationConsumed,
                    TvDeviceLoginPhase.RateLimited -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    TvDeviceLoginPhase.Success -> FilmanPrimary.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                contentColor = when (uiState.phase) {
                    TvDeviceLoginPhase.AccessDenied,
                    TvDeviceLoginPhase.NetworkError,
                    TvDeviceLoginPhase.AuthorizationConsumed,
                    TvDeviceLoginPhase.RateLimited -> MaterialTheme.colorScheme.error
                    TvDeviceLoginPhase.Success -> FilmanPrimary
                    else -> Color.White
                }
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = resolveUiText(uiState.title).orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = resolveUiText(uiState.subtitle).orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.76f),
                lineHeight = 24.sp
            )

            val actionLabel = uiState.actionLabel
            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.colors(
                        containerColor = FilmanPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = resolveUiText(actionLabel).orEmpty())
                }
            }
        }
    }
}

@Composable
private fun AuthorizationCodeDisplay(userCode: String?) {
    val chunks = userCode.toAuthorizationCodeChunks()

    Text(
        text = t("device_auth.input.code_label"),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.72f)
    )
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        chunks.forEach { chunk ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF161D24)
            ) {
                Text(
                    text = chunk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ManualLoginPanel(
    modifier: Modifier = Modifier,
    uiState: LoginState,
    username: String,
    password: String,
    isLoading: Boolean,
    usernameFocusRequester: FocusRequester,
    passwordFocusRequester: FocusRequester,
    loginFocusRequester: FocusRequester,
    appSlotPreferred: Boolean,
    onAppSlotPreferredChange: (Boolean) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = Color(0xE6151B22)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp, vertical = 32.dp)
        ) {
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text(t("login.username.label")) },
                placeholder = { Text(t("login.username.placeholder")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(usernameFocusRequester)
                    .focusProperties {
                        down = passwordFocusRequester
                    },
                enabled = !isLoading,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { passwordFocusRequester.requestFocus() }
                ),
                colors = loginTextFieldColors()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text(t("login.password.label")) },
                placeholder = { Text(t("login.password.placeholder")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocusRequester)
                    .focusProperties {
                        up = usernameFocusRequester
                        down = loginFocusRequester
                    },
                enabled = !isLoading,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmit() }
                ),
                colors = loginTextFieldColors(),
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f)
                    )
                }
            )

            if (uiState is LoginState.Error) {
                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = resolveUiText(uiState.message).orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(loginFocusRequester)
                    .focusProperties {
                        up = passwordFocusRequester
                    },
                enabled = !isLoading,
                colors = ButtonDefaults.colors(
                    containerColor = FilmanPrimary,
                    contentColor = Color.White
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = t("login.submit"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = appSlotPreferred,
                    onCheckedChange = onAppSlotPreferredChange
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = t("login.test_mode.app_slot"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = t("login.test_mode.app_slot.hint"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TvTestModeNotice(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = Color(0xDD12181F)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = Color(0xFFFFB020),
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = t("login.test_mode.app_slot"),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = t("login.test_mode.pairing_disabled"),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun TvSessionEndedBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0x33FFB020)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = Color(0xFFFFB020),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = t("login.session.ended_remotely"),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    backgroundColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun loginTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = Color.White.copy(alpha = 0.6f),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
    focusedTrailingIconColor = Color.White,
    unfocusedTrailingIconColor = Color.White.copy(alpha = 0.7f),
    focusedBorderColor = FilmanPrimary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    disabledBorderColor = FilmanDarkGrey,
    focusedContainerColor = Color.White.copy(alpha = 0.04f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
    disabledContainerColor = Color.White.copy(alpha = 0.02f),
    errorBorderColor = MaterialTheme.colorScheme.error,
    errorSupportingTextColor = MaterialTheme.colorScheme.error
)

private fun String?.toAuthorizationCodeChunks(): List<String> {
    val normalized = this?.trim().orEmpty()
    if (normalized.isBlank()) {
        return listOf("---", "---")
    }
    return normalized
        .chunked(3)
        .take(2)
        .let { chunks ->
            if (chunks.size == 1) chunks + "---" else chunks
        }
}

private fun Long.formatAsTimer(): String {
    val minutes = this / 60
    val seconds = this % 60
    return "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun Long.formatAsTimerLabel(): String {
    return t("tv_login.device.code_valid_until", formatAsTimer())
}

private fun buildDeviceAuthorizationQrUrl(deviceCode: String): String {
    return "$DeviceAuthorizationQrScheme://$DeviceAuthorizationQrHost/$DeviceAuthorizationQrPath?$DeviceAuthorizationDeviceCodeParam=${
        java.net.URLEncoder.encode(deviceCode, "UTF-8")
    }"
}

@Composable
private fun TvSlotConflictDialog(
    conflict: DeviceSlotConflict,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (conflict.slotType) {
                    "tv" -> t("slot_conflict.title.tv")
                    else -> t("slot_conflict.title.app")
                },
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = t("slot_conflict.message"),
                    color = Color.White
                )
                conflict.occupiedDevice?.let { device ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.06f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = t("slot_conflict.current_device"),
                                color = FilmanPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            TvSlotConflictInfoRow(
                                label = t("slot_conflict.device_name"),
                                value = device.name?.takeIf(String::isNotBlank)
                                    ?: t("slot_conflict.device_unknown")
                            )
                            device.platform?.takeIf(String::isNotBlank)?.let {
                                TvSlotConflictInfoRow(
                                    label = t("slot_conflict.device_platform"),
                                    value = it.toTvDisplayLabel()
                                )
                            }
                            device.type?.takeIf(String::isNotBlank)?.let {
                                TvSlotConflictInfoRow(
                                    label = t("slot_conflict.device_type"),
                                    value = it.toTvDisplayLabel()
                                )
                            }
                            device.appVersion?.takeIf(String::isNotBlank)?.let {
                                TvSlotConflictInfoRow(
                                    label = t("slot_conflict.device_version"),
                                    value = it
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(t("slot_conflict.action.login"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(t("common.cancel"))
            }
        },
        containerColor = Color(0xFF161616),
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}

@Composable
private fun TvSlotConflictInfoRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = value,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun String.toTvDisplayLabel(): String {
    return split('_', '-', ' ')
        .filter(String::isNotBlank)
        .joinToString(" ") { part ->
            part.replaceFirstChar { char -> char.uppercase() }
        }
}
