package com.filman.player.core.data.api

import com.filman.player.core.data.api.model.auth.TokenRefreshInput
import com.filman.player.core.data.api.model.auth.TokenRefreshView
import retrofit2.http.Body
import retrofit2.http.POST

interface TokenRefreshApi {

    @POST("auth/token/refresh")
    suspend fun refreshToken(@Body input: TokenRefreshInput): TokenRefreshView
}
