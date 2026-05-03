package com.filman.player.core.presentation.premium

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.repository.AuthRepository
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
class PremiumBlockedViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PremiumBlockedUiState())
    val uiState: StateFlow<PremiumBlockedUiState> = _uiState.asStateFlow()

    fun retryRefresh() {
        if (_uiState.value.isRefreshing || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isRefreshing = true,
                error = null
            )

            authRepository.refreshToken()
                .onSuccess {
                    _uiState.value = PremiumBlockedUiState()
                }
                .onFailure { exception ->
                    val error = when (exception) {
                        is PremiumRequiredException -> null
                        is IOException -> UiText.key("login.error.no_connection")
                        is HttpException -> UiText.key("premium.blocked.retry_failed")
                        else -> UiText.key("common.error.unexpected")
                    }
                    _uiState.value = PremiumBlockedUiState(error = error)
                }
        }
    }

    fun logout() {
        if (_uiState.value.isRefreshing || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoggingOut = true,
                error = null
            )
            authRepository.logout()
            _uiState.value = PremiumBlockedUiState()
        }
    }

    fun clearError() {
        if (_uiState.value.error != null) {
            _uiState.value = _uiState.value.copy(error = null)
        }
    }
}

data class PremiumBlockedUiState(
    val isRefreshing: Boolean = false,
    val isLoggingOut: Boolean = false,
    val error: UiText? = null
)
