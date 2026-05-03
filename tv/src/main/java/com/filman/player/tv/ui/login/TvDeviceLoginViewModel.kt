package com.filman.player.tv.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.auth.DeviceAuthorizationCreateInput
import com.filman.player.core.data.api.model.auth.DeviceAuthorizationStartView
import com.filman.player.core.data.api.model.auth.DeviceTokenPollResult
import com.filman.player.core.data.repository.AuthRepository
import com.filman.player.core.i18n.UiText
import com.filman.player.tv.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class TvDeviceLoginPhase {
    InitialLoading,
    Ready,
    WaitingForConfirmation,
    Success,
    AccessDenied,
    Expired,
    NetworkError,
    AuthorizationConsumed,
    RateLimited
}

data class TvDeviceLoginUiState(
    val phase: TvDeviceLoginPhase = TvDeviceLoginPhase.InitialLoading,
    val pairing: DeviceAuthorizationStartView? = null,
    val remainingSeconds: Long = 0,
    val isBusy: Boolean = false,
    val error: UiText? = null
) {
    val title: UiText
        get() = when (phase) {
            TvDeviceLoginPhase.InitialLoading -> UiText.key("tv_login.device.title.preparing")
            TvDeviceLoginPhase.Ready -> UiText.key("tv_login.device.title.login_on_other_device")
            TvDeviceLoginPhase.WaitingForConfirmation -> UiText.key("tv_login.device.title.confirm_login")
            TvDeviceLoginPhase.Success -> UiText.key("tv_login.device.title.success")
            TvDeviceLoginPhase.AccessDenied -> UiText.key("tv_login.device.title.access_denied")
            TvDeviceLoginPhase.Expired -> UiText.key("tv_login.device.title.code_expired")
            TvDeviceLoginPhase.NetworkError -> UiText.key("tv_login.device.title.network_error")
            TvDeviceLoginPhase.AuthorizationConsumed -> UiText.key("tv_login.device.title.code_used")
            TvDeviceLoginPhase.RateLimited -> UiText.key("tv_login.device.title.rate_limited")
        }

    val subtitle: UiText
        get() = when (phase) {
            TvDeviceLoginPhase.InitialLoading -> UiText.key("tv_login.device.subtitle.preparing")
            TvDeviceLoginPhase.Ready -> UiText.key("tv_login.device.subtitle.ready")
            TvDeviceLoginPhase.WaitingForConfirmation -> UiText.key("tv_login.device.subtitle.waiting")
            TvDeviceLoginPhase.Success -> UiText.key("tv_login.device.subtitle.success")
            TvDeviceLoginPhase.AccessDenied -> UiText.key("tv_login.device.subtitle.access_denied")
            TvDeviceLoginPhase.Expired -> UiText.key("tv_login.device.subtitle.expired")
            TvDeviceLoginPhase.NetworkError -> error ?: UiText.key("tv_login.device.subtitle.network_error")
            TvDeviceLoginPhase.AuthorizationConsumed -> UiText.key("tv_login.device.subtitle.consumed")
            TvDeviceLoginPhase.RateLimited -> UiText.key("tv_login.device.subtitle.rate_limited")
        }

    val actionLabel: UiText?
        get() = when (phase) {
            TvDeviceLoginPhase.Expired,
            TvDeviceLoginPhase.AccessDenied,
            TvDeviceLoginPhase.NetworkError,
            TvDeviceLoginPhase.AuthorizationConsumed,
            TvDeviceLoginPhase.RateLimited -> UiText.key("common.retry")

            else -> null
        }
}

@HiltViewModel
class TvDeviceLoginViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TvDeviceLoginUiState())
    val uiState: StateFlow<TvDeviceLoginUiState> = _uiState.asStateFlow()

    private var createPairingJob: Job? = null
    private var pollJob: Job? = null
    private var timerJob: Job? = null

    fun start() {
        createPairing()
    }

    fun stop() {
        createPairingJob?.cancel()
        pollJob?.cancel()
        timerJob?.cancel()
    }

    fun onPrimaryAction() {
        createPairing()
    }

    private fun createPairing() {
        if (createPairingJob?.isActive == true) {
            return
        }
        createPairingJob = viewModelScope.launch {
            pollJob?.cancel()
            timerJob?.cancel()
            _uiState.update {
                it.copy(
                    phase = TvDeviceLoginPhase.InitialLoading,
                    pairing = null,
                    remainingSeconds = 0,
                    isBusy = true,
                    error = null
                )
            }
            val deviceName = "Android TV (${android.os.Build.MODEL})"
            val result = authRepository.createDeviceAuthorization(
                DeviceAuthorizationCreateInput(
                    deviceName = deviceName,
                    devicePlatform = "android_tv",
                    deviceType = "tv",
                    appVersion = BuildConfig.VERSION_NAME
                )
            )

            result.onSuccess { pairing ->
                val remainingSeconds = kotlin.math.max(0L, pairing.expiresAt - (System.currentTimeMillis() / 1000))
                _uiState.update {
                    it.copy(
                        phase = TvDeviceLoginPhase.Ready,
                        pairing = pairing,
                        remainingSeconds = remainingSeconds,
                        isBusy = false
                    )
                }
                startPolling(pairing.deviceCode, pairing.interval)
                startTimer(pairing.expiresAt)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        phase = TvDeviceLoginPhase.NetworkError,
                        isBusy = false,
                        error = error.message?.let(UiText::raw)
                    )
                }
            }
        }
    }

    private fun startPolling(deviceCode: String, intervalSeconds: Int) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var intervalMs = (intervalSeconds.coerceAtLeast(1) * 1000).toLong()
            while (isActive) {
                delay(intervalMs)
                when (val result = authRepository.exchangeDeviceToken(deviceCode)) {
                    DeviceTokenPollResult.Success -> {
                        _uiState.update { it.copy(phase = TvDeviceLoginPhase.Success) }
                        timerJob?.cancel()
                        break
                    }

                    DeviceTokenPollResult.Pending -> {
                        _uiState.update { it.copy(phase = TvDeviceLoginPhase.WaitingForConfirmation) }
                    }

                    DeviceTokenPollResult.AccessDenied -> {
                        _uiState.update { it.copy(phase = TvDeviceLoginPhase.AccessDenied) }
                        timerJob?.cancel()
                        break
                    }

                    DeviceTokenPollResult.ExpiredToken -> {
                        timerJob?.cancel()
                        createPairing()
                        break
                    }

                    DeviceTokenPollResult.AuthorizationConsumed -> {
                        _uiState.update { it.copy(phase = TvDeviceLoginPhase.AuthorizationConsumed) }
                        timerJob?.cancel()
                        break
                    }

                    DeviceTokenPollResult.SlowDown -> {
                        intervalMs += 5000L
                    }

                    is DeviceTokenPollResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                phase = TvDeviceLoginPhase.NetworkError,
                                error = result.message?.let(UiText::raw)
                            )
                        }
                        timerJob?.cancel()
                        break
                    }

                    is DeviceTokenPollResult.NetworkError -> {
                        // Keep polling on temporary network issues.
                    }
                }
            }
        }
    }

    private fun startTimer(expiresAt: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val currentTime = System.currentTimeMillis() / 1000
                val remaining = kotlin.math.max(0L, expiresAt - currentTime)
                _uiState.update { state ->
                    state.copy(remainingSeconds = remaining)
                }
                if (remaining <= 0) {
                    pollJob?.cancel()
                    createPairing()
                    break
                }
                delay(1000)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stop()
    }
}
