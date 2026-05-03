package com.filman.player.core.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.repository.AuthRepository
import com.filman.player.core.data.repository.DeviceSlotOccupiedException
import com.filman.player.core.data.repository.DeviceTakeoverCooldownException
import com.filman.player.core.data.repository.PremiumRequiredException
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginState>(LoginState.Idle)
    val uiState: StateFlow<LoginState> = _uiState.asStateFlow()
    private var pendingCredentials: Pair<String, String>? = null

    fun clearError() {
        if (_uiState.value is LoginState.Error) {
            _uiState.value = LoginState.Idle
        }
    }

    fun dismissPremiumRequired() {
        if (_uiState.value is LoginState.PremiumRequired) {
            _uiState.value = LoginState.Idle
        }
    }

    fun dismissSlotConflict() {
        if (_uiState.value is LoginState.SlotConflict) {
            _uiState.value = LoginState.Idle
        }
    }

    fun confirmSlotTakeOver() {
        val credentials = pendingCredentials ?: return
        login(
            username = credentials.first,
            password = credentials.second,
            takeOver = true
        )
    }

    fun login(
        username: String,
        password: String,
        takeOver: Boolean = false
    ) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.value = LoginState.Error(UiText.key("login.error.empty_credentials"))
            return
        }

        pendingCredentials = username to password
        viewModelScope.launch {
            _uiState.value = LoginState.Loading
            authRepository.login(
                username = username,
                password = password,
                takeOver = takeOver
            )
                .onSuccess {
                    _uiState.value = LoginState.Success
                }
                .onFailure { exception ->
                    if (exception is PremiumRequiredException) {
                        _uiState.value = LoginState.PremiumRequired
                        return@onFailure
                    }

                    if (exception is DeviceSlotOccupiedException) {
                        _uiState.value = if (exception.conflict.canTakeOver) {
                            LoginState.SlotConflict(exception.conflict)
                        } else {
                            LoginState.Error(UiText.key("login.error.takeover_cooldown"))
                        }
                        return@onFailure
                    }

                    val message = when (exception) {
                        is DeviceTakeoverCooldownException -> UiText.key("login.error.takeover_cooldown")
                        is HttpException -> {
                            if (exception.code() == 401 || exception.code() == 403) {
                                UiText.key("login.error.invalid_credentials")
                            } else {
                                UiText.key("login.error.server", exception.code())
                            }
                        }

                        is IOException -> UiText.key("login.error.no_connection")
                        else -> exception.message?.let(UiText::raw) ?: UiText.key("common.error.unexpected")
                    }
                    _uiState.value = LoginState.Error(message)
                }
        }
    }
}

sealed interface LoginState {
    object Idle : LoginState
    object Loading : LoginState
    object Success : LoginState
    object PremiumRequired : LoginState
    data class SlotConflict(
        val conflict: com.filman.player.core.data.api.model.auth.DeviceSlotConflict
    ) : LoginState
    data class Error(val message: UiText) : LoginState
}
