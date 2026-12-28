package com.filman.player.core.data.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceBuildInfoTest {

    @Test
    fun `generic avd is treated as emulator`() {
        val info = DeviceBuildInfo(
            fingerprint = "generic/x86_64/generic_x86_64:14/UP1A.231005.007/1234:userdebug/test-keys",
            model = "sdk_gphone64_x86_64",
            product = "sdk_gphone64_x86_64",
            hardware = "ranchu",
            brand = "google",
            device = "generic_x86_64"
        )

        assertTrue(info.isEmulatorDevice())
    }

    @Test
    fun `android tv avd is treated as emulator`() {
        val info = DeviceBuildInfo(
            fingerprint = "google/shiba/shiba:14/UD1A.231003.014/112345:user/release-keys",
            model = "Android TV",
            product = "cutf_cvm",
            hardware = "ranchu",
            brand = "google",
            device = "shiba"
        )

        assertTrue(info.isEmulatorDevice())
    }

    @Test
    fun `real television is not treated as emulator`() {
        val info = DeviceBuildInfo(
            fingerprint = "vendor/model/product:13/TP1A.220624.014/abc:user/release-keys",
            model = "BRAVIA 4K",
            product = "bravia",
            hardware = "soc",
            brand = "Sony",
            device = "vendor"
        )

        assertFalse(info.isEmulatorDevice())
    }

    @Test
    fun `empty build info is not treated as emulator`() {
        val info = DeviceBuildInfo(
            fingerprint = "",
            model = "",
            product = "",
            hardware = "",
            brand = "",
            device = ""
        )

        assertFalse(info.isEmulatorDevice())
    }
}
