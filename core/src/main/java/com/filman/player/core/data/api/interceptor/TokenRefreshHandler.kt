package com.filman.player.core.data.api.interceptor

import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.TokenRefreshApi
import com.filman.player.core.data.api.model.auth.TokenRefreshInput
import com.filman.player.core.data.repository.clearSessionIfAuthorizationFailed
import com.filman.player.core.data.repository.isPremiumRequired
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenRefreshHandler @Inject constructor(
    private val tokenManager: TokenManager,
    private val tokenRefreshApi: TokenRefreshApi,
    private val json: Json
) {

    private val refreshLock = Any()

    fun refreshAccessToken(requestAccessToken: String?): String? {
        val storedRefreshToken = tokenManager.refreshToken ?: run {
            tokenManager.clear()
            return null
        }
        if (tokenManager.isRefreshTokenExpired()) {
            tokenManager.clear()
            return null
        }

        synchronized(refreshLock) {
            val latestAccessToken = tokenManager.authToken
            if (!latestAccessToken.isNullOrBlank() && latestAccessToken != requestAccessToken) {
                return latestAccessToken
            }

            return try {
                val refreshResponse = runBlocking {
                    tokenRefreshApi.refreshToken(
                        TokenRefreshInput(refreshToken = storedRefreshToken)
                    )
                }

                tokenManager.updateAccessToken(refreshResponse.token)
                tokenManager.updateRefreshSession(
                    refreshToken = storedRefreshToken,
                    refreshTokenExpiration = tokenManager.refreshTokenExpiration,
                    deviceCode = refreshResponse.deviceCode?.takeIf(String::isNotBlank) ?: tokenManager.deviceCode
                )
                refreshResponse.token
            } catch (exception: HttpException) {
                if (exception.isPremiumRequired(json)) {
                    tokenManager.markPremiumBlocked()
                } else {
                    exception.clearSessionIfAuthorizationFailed(tokenManager, json)
                }
                null
            } catch (_: IOException) {
                null
            } catch (_: Exception) {
                null
            }
        }
    }
}
