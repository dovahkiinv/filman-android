package com.filman.player.core.presentation.deviceauth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.auth.DeviceSlotConflict
import com.filman.player.core.data.api.model.auth.DeviceAuthorizationView
import com.filman.player.core.data.repository.AuthRepository
import com.filman.player.core.data.repository.DeviceSlotOccupiedException
import com.filman.player.core.data.repository.DeviceTakeoverCooldownException
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

enum class DeviceAuthPhase {
    Input,
    Resolving,
    Confirmation,
    Processing,
    Success,
    Error
}

data class DeviceAuthUiState(
    val phase: DeviceAuthPhase = DeviceAuthPhase.Input,
    val deviceView: DeviceAuthorizationView? = null,
    val errorMessage: UiText? = null,
    val slotConflict: DeviceSlotConflict? = null
)

@HiltViewModel
class DeviceAuthorizationConfirmViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeviceAuthUiState())
    val uiState: StateFlow<DeviceAuthUiState> = _uiState.asStateFlow()

    fun reset() {
        _uiState.update { DeviceAuthUiState() }
    }

    fun dismissSlotConflict() {
        _uiState.update { it.copy(slotConflict = null) }
    }

    fun resolveByDeviceCode(deviceCode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = DeviceAuthPhase.Resolving,
                    errorMessage = null,
                    slotConflict = null
                )
            }
            val result = authRepository.resolveDeviceAuthorizationByDeviceCode(deviceCode)
            result.onSuccess { view ->
                _uiState.update { it.copy(phase = DeviceAuthPhase.Confirmation, deviceView = view) }
            }.onFailure { e ->
                _uiState.update { it.copy(phase = DeviceAuthPhase.Error, errorMessage = parseError(e)) }
            }
        }
    }

    fun resolveByUserCode(userCode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = DeviceAuthPhase.Resolving,
                    errorMessage = null,
                    slotConflict = null
                )
            }
            val result = authRepository.resolveDeviceAuthorizationByUserCode(userCode)
            result.onSuccess { view ->
                _uiState.update { it.copy(phase = DeviceAuthPhase.Confirmation, deviceView = view) }
            }.onFailure { e ->
                _uiState.update { it.copy(phase = DeviceAuthPhase.Error, errorMessage = parseError(e)) }
            }
        }
    }

    fun approve() {
        approve(takeOver = false)
    }

    fun confirmSlotTakeOver() {
        approve(takeOver = true)
    }

    private fun approve(takeOver: Boolean) {
        val deviceCode = _uiState.value.deviceView?.deviceCode ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = DeviceAuthPhase.Processing,
                    errorMessage = null,
                    slotConflict = null
                )
            }
            val result = authRepository.approveDeviceAuthorization(deviceCode, takeOver = takeOver)
            result.onSuccess {
                _uiState.update { it.copy(phase = DeviceAuthPhase.Success) }
            }.onFailure { e ->
                if (e is DeviceSlotOccupiedException && e.conflict.canTakeOver) {
                    _uiState.update {
                        it.copy(
                            phase = DeviceAuthPhase.Confirmation,
                            slotConflict = e.conflict,
                            errorMessage = null
                        )
                    }
                } else {
                    _uiState.update { it.copy(phase = DeviceAuthPhase.Error, errorMessage = parseError(e)) }
                }
            }
        }
    }

    fun reject() {
        val deviceCode = _uiState.value.deviceView?.deviceCode ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = DeviceAuthPhase.Processing,
                    errorMessage = null,
                    slotConflict = null
                )
            }
            val result = authRepository.rejectDeviceAuthorization(deviceCode)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        phase = DeviceAuthPhase.Error,
                        errorMessage = UiText.key("device_auth.error.authorization_rejected")
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(phase = DeviceAuthPhase.Error, errorMessage = parseError(e)) }
            }
        }
    }

    private fun parseError(error: Throwable): UiText {
        if (error is DeviceSlotOccupiedException) {
            return UiText.key("device_auth.error.takeover_cooldown")
        }

        if (error is DeviceTakeoverCooldownException) {
            return UiText.key("device_auth.error.takeover_cooldown")
        }

        if (error is HttpException) {
            return when (error.code()) {
                404 -> UiText.key("device_auth.error.invalid_or_expired_code")
                429 -> UiText.key("device_auth.error.rate_limited")
                401 -> UiText.key("device_auth.error.unauthorized")
                409 -> UiText.key("device_auth.error.already_used")
                410 -> UiText.key("device_auth.error.code_expired")
                else -> error.message?.let(UiText::raw) ?: UiText.key("common.error.unexpected")
            }
        }

        return error.message?.let(UiText::raw) ?: UiText.key("common.error.unexpected")
    }
}
