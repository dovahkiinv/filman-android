package com.filman.player.core.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.auth.MeView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.repository.AuthRepository
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val contentRepository: ContentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileState>(ProfileState.Loading)
    val uiState: StateFlow<ProfileState> = _uiState.asStateFlow()

    init {
        loadProfileData()
    }

    fun loadProfileData(
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) {
        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = ProfileState.Loading
            }
            val meResult = authRepository.getMe()
            val continueWatchingResult = contentRepository.getSeries()

            if (meResult.isSuccess) {
                _uiState.value = ProfileState.Success(
                    user = meResult.getOrThrow(),
                    continueWatching = continueWatchingResult.getOrNull()?.items ?: emptyList()
                )
            } else if (!preserveOnFailure || _uiState.value !is ProfileState.Success) {
                _uiState.value = ProfileState.Error(
                    meResult.exceptionOrNull()?.message?.let(UiText::raw)
                        ?: UiText.key("profile.error.load_failed")
                )
            }
        }
    }

    fun refreshProfileData() {
        loadProfileData(
            showLoading = _uiState.value !is ProfileState.Success,
            preserveOnFailure = true
        )
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

sealed interface ProfileState {
    object Loading : ProfileState
    data class Success(
        val user: MeView,
        val continueWatching: List<SeriesView>
    ) : ProfileState

    data class Error(val message: UiText) : ProfileState
}
