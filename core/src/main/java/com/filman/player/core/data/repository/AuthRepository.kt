package com.filman.player.core.data.repository

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import com.filman.player.core.data.api.AuthApi
import com.filman.player.core.data.api.SessionState
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.model.auth.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

class AuthRepository(
    private val authApi: AuthApi,
    private val tokenManager: TokenManager,
    private val json: Json,
    private val context: Context
) {

    private val deviceMetadata by lazy { resolveDeviceMetadata(context) }

    suspend fun login(
        username: String,
        password: String,
        takeOver: Boolean = false
    ): Result<Unit> {
        return try {
            val input = LoginInput(
                username = username,
                password = password,
                deviceName = deviceMetadata.deviceName,
                devicePlatform = deviceMetadata.devicePlatform,
                deviceType = deviceMetadata.deviceType,
                appVersion = deviceMetadata.appVersion,
                takeOver = takeOver.takeIf { it }
            )
            val response = authApi.login(input)
            tokenManager.saveSession(
                authToken = response.token,
                refreshToken = response.refreshToken,
                refreshTokenExpiration = response.refreshTokenExpiration,
                deviceCode = response.deviceCode?.takeIf(String::isNotBlank)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = e.toAuthDomainFailure(json)
            Result.failure(failure)
        }
    }

    suspend fun createDeviceAuthorization(input: DeviceAuthorizationCreateInput): Result<DeviceAuthorizationStartView> {
        return try {
            Result.success(authApi.createDeviceAuthorization(input))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exchangeDeviceToken(deviceCode: String): DeviceTokenPollResult {
        return try {
            val response = authApi.exchangeDeviceToken(DeviceTokenInput(deviceCode))
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return DeviceTokenPollResult.Failure("Pusta odpowiedz serwera podczas logowania TV")
                tokenManager.saveSession(
                    authToken = body.token,
                    refreshToken = body.refreshToken,
                    refreshTokenExpiration = body.refreshTokenExpiration,
                    deviceCode = body.deviceCode?.takeIf(String::isNotBlank) ?: deviceCode
                )
                DeviceTokenPollResult.Success
            } else {
                when (response.code()) {
                    400 -> if (parseBackendError(response.errorBody()?.string()) == "authorization_pending") {
                        DeviceTokenPollResult.Pending
                    } else {
                        DeviceTokenPollResult.Failure("Nie udalo sie potwierdzic logowania TV")
                    }

                    403 -> DeviceTokenPollResult.AccessDenied
                    409 -> DeviceTokenPollResult.AuthorizationConsumed
                    410 -> DeviceTokenPollResult.ExpiredToken
                    429 -> DeviceTokenPollResult.SlowDown
                    else -> DeviceTokenPollResult.Failure("Serwer nie potwierdzil logowania urzadzenia")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            DeviceTokenPollResult.NetworkError("Sprawdz polaczenie z internetem i sprobuj ponownie")
        } catch (e: HttpException) {
            DeviceTokenPollResult.Failure("Serwer odrzucil logowanie urzadzenia")
        } catch (e: Exception) {
            DeviceTokenPollResult.Failure(e.message ?: "Wystapil nieoczekiwany blad")
        }
    }

    suspend fun refreshToken(): Result<Unit> {
        val currentRefreshToken = tokenManager.refreshToken ?: return Result.failure(Exception("No refresh token available"))
        return try {
            val input = TokenRefreshInput(refreshToken = currentRefreshToken)
            val response = authApi.refreshToken(input)
            tokenManager.updateAccessToken(response.token)
            tokenManager.updateRefreshSession(
                refreshToken = currentRefreshToken,
                refreshTokenExpiration = tokenManager.refreshTokenExpiration,
                deviceCode = response.deviceCode?.takeIf(String::isNotBlank) ?: tokenManager.deviceCode
            )
            Result.success(Unit)
        } catch (e: HttpException) {
            val failure = if (e.isPremiumRequired(json)) {
                tokenManager.markPremiumBlocked()
                PremiumRequiredException()
            } else {
                e.clearSessionIfAuthorizationFailed(tokenManager)
                e
            }
            Result.failure(failure)
        } catch (e: Exception) {
            e.clearSessionIfAuthorizationFailed(tokenManager)
            Result.failure(e)
        }
    }

    suspend fun getMe(): Result<MeView> {
        return try {
            Result.success(authApi.getMe())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.clearSessionIfAuthorizationFailed(tokenManager)
            Result.failure(e)
        }
    }

    suspend fun logout() {
        try {
            val deviceCode = tokenManager.deviceCode
            if (deviceCode.isNullOrBlank()) {
                authApi.logout()
            } else {
                authApi.logout(LogoutInput(deviceCode = deviceCode))
            }
        } catch (e: Exception) {
            // Handle error
        }
        tokenManager.clear()
    }

    fun isUserLoggedIn(): Boolean {
        return tokenManager.currentSessionState != SessionState.LoggedOut
    }

    suspend fun resolveDeviceAuthorizationByDeviceCode(deviceCode: String): Result<DeviceAuthorizationView> =
        runCatchingAuthorizedCall {
            authApi.resolveDeviceAuthorizationByDeviceCode(
                DeviceAuthorizationResolveByDeviceCodeInput(deviceCode)
            )
        }

    suspend fun resolveDeviceAuthorizationByUserCode(userCode: String): Result<DeviceAuthorizationView> =
        runCatchingAuthorizedCall {
            authApi.resolveDeviceAuthorizationByUserCode(
                DeviceAuthorizationResolveByUserCodeInput(userCode)
            )
        }

    suspend fun approveDeviceAuthorization(deviceCode: String): Result<Unit> =
        approveDeviceAuthorization(deviceCode, takeOver = false)

    suspend fun approveDeviceAuthorization(
        deviceCode: String,
        takeOver: Boolean
    ): Result<Unit> =
        runCatchingAuthorizedCall {
            val response = authApi.approveDeviceAuthorization(
                DeviceAuthorizationDecisionInput(
                    deviceCode = deviceCode,
                    takeOver = takeOver.takeIf { it }
                )
            )
            if (response.isSuccessful) {
                Unit
            } else {
                throw HttpException(response)
            }
        }

    suspend fun rejectDeviceAuthorization(deviceCode: String): Result<Unit> =
        runCatchingAuthorizedCall {
            val response = authApi.rejectDeviceAuthorization(
                DeviceAuthorizationDecisionInput(deviceCode)
            )
            if (response.isSuccessful) {
                Unit
            } else {
                throw HttpException(response)
            }
        }

    private suspend fun <T> runCatchingAuthorizedCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.clearSessionIfAuthorizationFailed(tokenManager)
            Result.failure(e.toAuthDomainFailure(json))
        }
    }

    private fun parseBackendError(rawBody: String?): String? {
        val body = rawBody?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            json.decodeFromString(AuthErrorView.serializer(), body).error
        }.getOrNull()
    }
}

private data class AuthDeviceMetadata(
    val deviceName: String? = null,
    val devicePlatform: String,
    val deviceType: String,
    val appVersion: String? = null
)

private fun resolveDeviceMetadata(context: Context): AuthDeviceMetadata {
    val packageManager = context.packageManager
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        context.packageName.endsWith(".tv")

    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val deviceName = listOf(manufacturer, model)
        .filter(String::isNotBlank)
        .distinct()
        .joinToString(" ")
        .ifBlank { null }

    val appVersion = runCatching {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()

    return AuthDeviceMetadata(
        deviceName = deviceName,
        devicePlatform = if (isTelevision) "android_tv" else "android",
        deviceType = if (isTelevision) "tv" else "mobile",
        appVersion = appVersion
    )
}
