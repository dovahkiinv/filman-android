package com.filman.player.core.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TokenManagerTest {

    @Test
    fun `normalizeRefreshTokenExpiration keeps epoch seconds unchanged`() {
        val nowEpochSeconds = 1_710_000_000L
        val absoluteExpiration = 1_710_003_600L

        val normalized = TokenManager.normalizeRefreshTokenExpiration(
            rawExpiration = absoluteExpiration,
            nowEpochSeconds = nowEpochSeconds
        )

        assertEquals(absoluteExpiration, normalized)
    }

    @Test
    fun `normalizeRefreshTokenExpiration converts epoch millis to seconds`() {
        val nowEpochSeconds = 1_710_000_000L
        val absoluteExpirationMillis = 1_710_003_600_000L

        val normalized = TokenManager.normalizeRefreshTokenExpiration(
            rawExpiration = absoluteExpirationMillis,
            nowEpochSeconds = nowEpochSeconds
        )

        assertEquals(1_710_003_600L, normalized)
    }

    @Test
    fun `normalizeRefreshTokenExpiration converts relative ttl to absolute epoch seconds`() {
        val nowEpochSeconds = 1_710_000_000L
        val relativeExpiration = 604_800L

        val normalized = TokenManager.normalizeRefreshTokenExpiration(
            rawExpiration = relativeExpiration,
            nowEpochSeconds = nowEpochSeconds
        )

        assertEquals(nowEpochSeconds + relativeExpiration, normalized)
    }

    @Test
    fun `normalizeRefreshTokenExpiration keeps null value`() {
        val normalized = TokenManager.normalizeRefreshTokenExpiration(
            rawExpiration = null,
            nowEpochSeconds = 1_710_000_000L
        )

        assertNull(normalized)
    }

    @Test
    fun `resolveInitialSessionState prefers stored premium blocked state`() {
        val resolved = TokenManager.resolveInitialSessionState(
            storedStateName = SessionState.PremiumBlocked.storageName,
            hasAuthToken = true,
            hasRefreshToken = true
        )

        assertEquals(SessionState.PremiumBlocked, resolved)
    }

    @Test
    fun `resolveInitialSessionState falls back to authenticated when access token exists`() {
        val resolved = TokenManager.resolveInitialSessionState(
            storedStateName = null,
            hasAuthToken = true,
            hasRefreshToken = true
        )

        assertEquals(SessionState.Authenticated, resolved)
    }

    @Test
    fun `resolveInitialSessionState falls back to premium blocked when only refresh token exists`() {
        val resolved = TokenManager.resolveInitialSessionState(
            storedStateName = null,
            hasAuthToken = false,
            hasRefreshToken = true
        )

        assertEquals(SessionState.PremiumBlocked, resolved)
    }
}
