package com.filman.player.core.data.api

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class SessionState(internal val storageName: String) {
    Authenticated("authenticated"),
    PremiumBlocked("premium_blocked"),
    LoggedOut("logged_out");

    companion object {
        internal fun fromStorageName(value: String?): SessionState? {
            return entries.firstOrNull { it.storageName == value }
        }
    }
}

@Singleton
class TokenManager @Inject constructor(
    @ApplicationContext context: Context
) {
    companion object {
        private const val PREFS_NAME = "filman_prefs"
        private const val SESSION_PREFS_NAME = "filman_session"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_REFRESH_TOKEN_EXPIRATION = "refresh_token_expiration"
        private const val KEY_DEVICE_CODE = "device_code"
        private const val KEY_SESSION_STATE = "session_state"
        private const val KEY_SESSION_END_REASON = "session_end_reason"
        private const val MAX_RELATIVE_EXPIRATION_SECONDS = 10L * 365 * 24 * 60 * 60
        private const val EPOCH_MILLIS_THRESHOLD = 10_000_000_000L

        internal fun normalizeRefreshTokenExpiration(
            rawExpiration: Long?,
            nowEpochSeconds: Long = System.currentTimeMillis() / 1000
        ): Long? {
            val expiration = rawExpiration ?: return null
            if (expiration <= 0L) {
                return expiration
            }
            return when {
                expiration >= EPOCH_MILLIS_THRESHOLD -> expiration / 1000
                expiration <= MAX_RELATIVE_EXPIRATION_SECONDS -> nowEpochSeconds + expiration
                else -> expiration
            }
        }

        internal fun resolveInitialSessionState(
            storedStateName: String?,
            hasAuthToken: Boolean,
            hasRefreshToken: Boolean
        ): SessionState {
            return SessionState.fromStorageName(storedStateName)
                ?: when {
                    hasAuthToken -> SessionState.Authenticated
                    hasRefreshToken -> SessionState.PremiumBlocked
                    else -> SessionState.LoggedOut
                }
        }
    }

    private val sessionPrefs: SharedPreferences =
        context.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _sessionState = MutableStateFlow(
        resolveInitialSessionState(
            storedStateName = prefs.getString(KEY_SESSION_STATE, null),
            hasAuthToken = hasAccessToken(),
            hasRefreshToken = prefs.getString(KEY_REFRESH_TOKEN, null) != null
        )
    )
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(_sessionState.value != SessionState.LoggedOut)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    /**
     * Powod zdalnego zakonczenia sesji (np. zalogowanie sie na innym urzadzeniu
     * i przejecie slotu). Przechowywany osobno, zeby `clear()` go nie kasowal.
     */
    private val _sessionEndReason = MutableStateFlow(
        sessionPrefs.getString(KEY_SESSION_END_REASON, null)
    )
    val sessionEndReason: StateFlow<String?> = _sessionEndReason.asStateFlow()
    val currentSessionState: SessionState
        get() = _sessionState.value

    var authToken: String?
        get() = prefs.getString(KEY_AUTH_TOKEN, null)
        set(value) {
            prefs.edit {
                if (value == null) {
                    remove(KEY_AUTH_TOKEN)
                } else {
                    putString(KEY_AUTH_TOKEN, value)
                }
            }
            val nextState = when {
                value != null -> SessionState.Authenticated
                refreshToken != null -> SessionState.PremiumBlocked
                else -> SessionState.LoggedOut
            }
            updateSessionState(nextState)
        }

    var refreshToken: String?
        get() = prefs.getString(KEY_REFRESH_TOKEN, null)
        set(value) = prefs.edit { putString(KEY_REFRESH_TOKEN, value) }

    var refreshTokenExpiration: Long?
        get() = if (prefs.contains(KEY_REFRESH_TOKEN_EXPIRATION)) {
            prefs.getLong(KEY_REFRESH_TOKEN_EXPIRATION, 0L)
        } else {
            null
        }
        set(value) = prefs.edit {
            if (value == null) {
                remove(KEY_REFRESH_TOKEN_EXPIRATION)
            } else {
                putLong(KEY_REFRESH_TOKEN_EXPIRATION, value)
            }
        }

    var deviceCode: String?
        get() = prefs.getString(KEY_DEVICE_CODE, null)
        set(value) = prefs.edit {
            if (value == null) {
                remove(KEY_DEVICE_CODE)
            } else {
                putString(KEY_DEVICE_CODE, value)
            }
        }

    fun saveSession(
        authToken: String,
        refreshToken: String,
        refreshTokenExpiration: Long?,
        deviceCode: String? = null
    ) {
        val normalizedRefreshTokenExpiration = normalizeRefreshTokenExpiration(refreshTokenExpiration)
        prefs.edit {
            putString(KEY_AUTH_TOKEN, authToken)
            putString(KEY_REFRESH_TOKEN, refreshToken)
            if (normalizedRefreshTokenExpiration == null) {
                remove(KEY_REFRESH_TOKEN_EXPIRATION)
            } else {
                putLong(KEY_REFRESH_TOKEN_EXPIRATION, normalizedRefreshTokenExpiration)
            }
            if (deviceCode == null) {
                remove(KEY_DEVICE_CODE)
            } else {
                putString(KEY_DEVICE_CODE, deviceCode)
            }
            putString(KEY_SESSION_STATE, SessionState.Authenticated.storageName)
        }
        updateSessionState(SessionState.Authenticated)
    }

    fun updateAccessToken(authToken: String) {
        prefs.edit { putString(KEY_AUTH_TOKEN, authToken) }
        updateSessionState(SessionState.Authenticated)
    }

    fun updateRefreshSession(
        refreshToken: String? = this.refreshToken,
        refreshTokenExpiration: Long?,
        deviceCode: String? = this.deviceCode
    ) {
        val normalizedRefreshTokenExpiration = normalizeRefreshTokenExpiration(refreshTokenExpiration)
        prefs.edit {
            if (refreshToken == null) {
                remove(KEY_REFRESH_TOKEN)
            } else {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            if (normalizedRefreshTokenExpiration == null) {
                remove(KEY_REFRESH_TOKEN_EXPIRATION)
            } else {
                putLong(KEY_REFRESH_TOKEN_EXPIRATION, normalizedRefreshTokenExpiration)
            }
            if (deviceCode == null) {
                remove(KEY_DEVICE_CODE)
            } else {
                putString(KEY_DEVICE_CODE, deviceCode)
            }
        }
    }

    fun isRefreshTokenExpired(nowEpochSeconds: Long = System.currentTimeMillis() / 1000): Boolean {
        val expiration = refreshTokenExpiration ?: return false
        return expiration <= nowEpochSeconds
    }

    fun markPremiumBlocked() {
        prefs.edit {
            remove(KEY_AUTH_TOKEN)
            putString(KEY_SESSION_STATE, SessionState.PremiumBlocked.storageName)
        }
        updateSessionState(SessionState.PremiumBlocked)
    }

    fun clear() {
        // Kasujemy wylacznie klucze autoryzacji - "filman_prefs" jest dzielone
        // z ustawieniami odtwarzania i wyborem sezona, ktorych nie chcemy tracic.
        prefs.edit {
            remove(KEY_AUTH_TOKEN)
            remove(KEY_REFRESH_TOKEN)
            remove(KEY_REFRESH_TOKEN_EXPIRATION)
            remove(KEY_DEVICE_CODE)
            remove(KEY_SESSION_STATE)
        }
        updateSessionState(SessionState.LoggedOut)
    }

    /**
     * Zapisuje powod zdalnego zakonczenia sesji (np. zalogowanie sie na innym
     * urzadzeniu), zeby ekran logowania mogl to wyjasnic uzytkownikowi.
     */
    fun markSessionEndedRemotely(reason: String) {
        sessionPrefs.edit { putString(KEY_SESSION_END_REASON, reason) }
        _sessionEndReason.value = reason
    }

    fun consumeSessionEndReason(): String? {
        val reason = sessionPrefs.getString(KEY_SESSION_END_REASON, null) ?: return null
        sessionPrefs.edit { remove(KEY_SESSION_END_REASON) }
        _sessionEndReason.value = null
        return reason
    }

    fun hasToken(): Boolean = currentSessionState != SessionState.LoggedOut

    private fun hasAccessToken(): Boolean = prefs.getString(KEY_AUTH_TOKEN, null) != null

    private fun updateSessionState(state: SessionState) {
        if (prefs.getString(KEY_SESSION_STATE, null) != state.storageName) {
            prefs.edit { putString(KEY_SESSION_STATE, state.storageName) }
        }
        _sessionState.value = state
        _isLoggedIn.value = state != SessionState.LoggedOut
    }
}
