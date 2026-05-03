package com.filman.player.core.data.api.interceptor

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenRefreshInterceptor @Inject constructor(
    private val tokenRefreshHandler: TokenRefreshHandler
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        if (!AuthRequestPolicy.requiresAccessToken(request)) {
            return response
        }
        if (response.code != 403) {
            return response
        }
        if (responseCount(response) >= 2) {
            return response
        }

        val refreshedAccessToken = tokenRefreshHandler.refreshAccessToken(
            requestAccessToken = request.bearerToken()
        ) ?: return response

        response.close()

        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $refreshedAccessToken")
                .build()
        )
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
