package com.filman.player.core.data.api.interceptor

import okhttp3.Request

internal object AuthRequestPolicy {

    private val excludedPaths = setOf(
        "/auth/login",
        "/auth/device/authorizations",
        "/auth/device/token",
        "/auth/token/refresh"
    )

    fun requiresAccessToken(request: Request): Boolean {
        return request.url.encodedPath !in excludedPaths
    }
}
