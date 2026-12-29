package com.filman.player.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceMetadataTest {

    @Test
    fun `television uses tv slot by default`() {
        assertEquals(
            "tv",
            resolveDeviceType(isTelevision = true, preferAppSlot = false)
        )
    }

    @Test
    fun `television uses app slot in test mode`() {
        assertEquals(
            "mobile",
            resolveDeviceType(isTelevision = true, preferAppSlot = true)
        )
    }

    @Test
    fun `mobile device always uses app slot`() {
        assertEquals(
            "mobile",
            resolveDeviceType(isTelevision = false, preferAppSlot = false)
        )
        assertEquals(
            "mobile",
            resolveDeviceType(isTelevision = false, preferAppSlot = true)
        )
    }

    @Test
    fun `slot type follows backend mapping`() {
        assertEquals(
            "tv",
            AuthDeviceMetadata(devicePlatform = "android_tv", deviceType = "tv").slotType
        )
        assertEquals(
            "app",
            AuthDeviceMetadata(devicePlatform = "android_tv", deviceType = "mobile").slotType
        )
    }

    @Test
    fun `device platform reflects tv and mobile`() {
        assertEquals("android_tv", resolveDevicePlatform(isTelevision = true))
        assertEquals("android", resolveDevicePlatform(isTelevision = false))
    }
}
