package com.filman.player.core.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.preferences.SessionSlotStore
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
    private val authRepository: AuthRepository,
    private val tokenManager: TokenManager,
    private val sessionSlotStore: SessionSlotStore
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginState>(LoginState.Idle)
    val uiState: StateFlow<LoginState> = _uiState.asStateFlow()

    /**
     * true = sesja zostala zakonczona zdalnie (zalogowano sie na innym urzadzeniu
     * i przejeto slot), wiec uzytkownik nie zostal wylogowany "bez powodu".
     */
    private val _sessionEndedRemotely = MutableStateFlow(false)
    val sessionEndedRemotely: StateFlow<Boolean> = _sessionEndedRemotely.asStateFlow()

    /**
     * Tryb testowy: logowanie z emulatora/komputera nie zajmuje slotu `tv`,
     * wiec nie wylogowuje prawdziwego telewizora.
     */
    private val _appSlotPreferred = MutableStateFlow(sessionSlotStore.isAppSlotPreferred())
    val appSlotPreferred: StateFlow<Boolean> = _appSlotPreferred.asStateFlow()

    private var pendingCredentials: Pair<String, String>? = null

    init {
        viewModelScope.launch {
            sessionSlotStore.observeAppSlotPreferred().collect { value ->
                _appSlotPreferred.value = value
            }
        }

        viewModelScope.launch {
            tokenManager.sessionEndReason.collect { reason ->
                if (reason != null) {
                    _sessionEndedRemotely.value = true
                    tokenManager.consumeSessionEndReason()
                }
            }
        }
    }

    fun setAppSlotPreferred(enabled: Boolean) {
        sessionSlotStore.setAppSlotPreferred(enabled)
    }

    /**
     * Sesja mogla zostac zdalnie zakonczona jeszcze przed otwarciem ekranu logowania,
     * wiec sprawdzamy tez zapisany powod.
     */
    fun refreshSessionEndReason() {
        if (tokenManager.consumeSessionEndReason() != null) {
            _sessionEndedRemotely.value = true
        }
    }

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
                    _sessionEndedRemotely.value = false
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
