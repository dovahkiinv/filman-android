package com.filman.player.core.data.repository

import kotlinx.serialization.json.Json
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AuthorizationFailureHandlerTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun `deviceSlotConflict should parse occupied device from backend error`() {
        val exception = httpException(
            code = 409,
            body = """
                {
                    "reason": "device_slot_occupied",
                    "message": "An active app device is already using this account.",
                    "slot_type": "app",
                    "can_take_over": true,
                    "occupied_device": {
                        "device_code": "occupied-device",
                        "name": "Pixel 8",
                        "platform": "android",
                        "type": "mobile",
                        "app_version": "1.4.2"
                    }
                }
            """.trimIndent()
        )

        val conflict = exception.deviceSlotConflict(json)

        assertNotNull(conflict)
        assertEquals("app", conflict?.slotType)
        assertTrue(conflict?.canTakeOver == true)
        assertEquals("Pixel 8", conflict?.occupiedDevice?.name)
        assertEquals("1.4.2", conflict?.occupiedDevice?.appVersion)
    }

    @Test
    fun `toAuthDomainFailure should convert cooldown response to dedicated exception`() {
        val exception = httpException(
            code = 409,
            body = """
                {
                    "reason": "device_takeover_cooldown",
                    "retry_after_seconds": 1800
                }
            """.trimIndent()
        )

        val failure = exception.toAuthDomainFailure(json)

        assertTrue(failure is DeviceTakeoverCooldownException)
        assertEquals(1800, (failure as DeviceTakeoverCooldownException).retryAfterSeconds)
    }

    @Test
    fun `toAuthDomainFailure should preserve premium required mapping`() {
        val exception = httpException(
            code = 401,
            body = """
                {
                    "reason": "premium_required",
                    "message": "Premium is required."
                }
            """.trimIndent()
        )

        val failure = exception.toAuthDomainFailure(json)

        assertTrue(failure is PremiumRequiredException)
    }

    @Test
    fun `deviceRevocationReason detects revoked device`() {
        val exception = httpException(
            code = 401,
            body = """
                {
                    "reason": "device_revoked",
                    "message": "Device has been revoked."
                }
            """.trimIndent()
        )

        assertEquals("device_revoked", exception.deviceRevocationReason(json))
    }

    @Test
    fun `deviceRevocationReason detects missing device`() {
        val exception = httpException(
            code = 401,
            body = """
                {
                    "reason": "device_not_found"
                }
            """.trimIndent()
        )

        assertEquals("device_not_found", exception.deviceRevocationReason(json))
    }

    @Test
    fun `deviceRevocationReason ignores other unauthorized reasons`() {
        val exception = httpException(
            code = 401,
            body = """
                {
                    "reason": "premium_required"
                }
            """.trimIndent()
        )

        assertNull(exception.deviceRevocationReason(json))
    }

    @Test
    fun `deviceRevocationReason ignores conflict responses`() {
        val exception = httpException(
            code = 409,
            body = """
                {
                    "reason": "device_revoked"
                }
            """.trimIndent()
        )

        assertNull(exception.deviceRevocationReason(json))
    }

    private fun httpException(code: Int, body: String): HttpException {
        return HttpException(
            Response.error<String>(
                body.toResponseBody("application/json".toMediaType()),
                okhttp3.Response.Builder()
                    .request(
                        Request.Builder()
                            .url("https://api.filman.test/auth/login")
                            .build()
                    )
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("error")
                    .build()
            )
        )
    }
}
