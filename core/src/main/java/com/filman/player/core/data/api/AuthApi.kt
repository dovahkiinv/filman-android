package com.filman.player.core.data.api

import com.filman.player.core.data.api.model.auth.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/login")
    suspend fun login(@Body input: LoginInput): LoginView

    @POST("auth/device/authorizations")
    suspend fun createDeviceAuthorization(@Body input: DeviceAuthorizationCreateInput): DeviceAuthorizationStartView

    @POST("auth/device/token")
    suspend fun exchangeDeviceToken(@Body input: DeviceTokenInput): Response<DeviceTokenView>

    @POST("auth/token/refresh")
    suspend fun refreshToken(@Body input: TokenRefreshInput): TokenRefreshView

    @Headers("Content-Type: application/json")
    @POST("auth/logout")
    suspend fun logout(): Response<Unit>

    @Headers("Content-Type: application/json")
    @POST("auth/logout")
    suspend fun logout(@Body input: LogoutInput): Response<Unit>

    @GET("auth/me")
    suspend fun getMe(): MeView

    @POST("auth/device/authorizations/resolve")
    suspend fun resolveDeviceAuthorizationByDeviceCode(
        @Body input: DeviceAuthorizationResolveByDeviceCodeInput
    ): DeviceAuthorizationView

    @POST("auth/device/authorizations/resolve")
    suspend fun resolveDeviceAuthorizationByUserCode(
        @Body input: DeviceAuthorizationResolveByUserCodeInput
    ): DeviceAuthorizationView

    @POST("auth/device/authorizations/approve")
    suspend fun approveDeviceAuthorization(
        @Body input: DeviceAuthorizationDecisionInput
    ): Response<Unit>

    @POST("auth/device/authorizations/reject")
    suspend fun rejectDeviceAuthorization(
        @Body input: DeviceAuthorizationDecisionInput
    ): Response<Unit>
}
