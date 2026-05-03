package com.filman.player.core.data.api.interceptor

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenRefreshHandler: TokenRefreshHandler
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val failedRequest = response.request
        if (!AuthRequestPolicy.requiresAccessToken(failedRequest)) {
            return null
        }
        if (responseCount(response) >= 2) {
            return null
        }

        val refreshedAccessToken = tokenRefreshHandler.refreshAccessToken(
            requestAccessToken = failedRequest.bearerToken()
        ) ?: return null

        return failedRequest.newBuilder()
            .header("Authorization", "Bearer $refreshedAccessToken")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var priorResponse = response.priorResponse
        while (priorResponse != null) {
            result++
            priorResponse = priorResponse.priorResponse
        }
        return result
    }

    private fun Request.bearerToken(): String? {
        val authorization = header("Authorization") ?: return null
        if (!authorization.startsWith("Bearer ")) {
            return null
        }
        return authorization.removePrefix("Bearer ").trim()
    }
}
