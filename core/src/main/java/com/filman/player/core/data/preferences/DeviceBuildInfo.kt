package com.filman.player.core.data.preferences

import android.os.Build

/**
 * Sygnaly z `android.os.Build` uzywane do rozpoznania emulatora.
 *
 * Prawdziwy telewizor nigdy nie pasuje do tych wzorcow, wiec zawsze zajmuje
 * slot `tv` tak jak dotychczas.
 */
internal data class DeviceBuildInfo(
    val fingerprint: String,
    val model: String,
    val product: String,
    val hardware: String,
    val brand: String,
    val device: String
) {
    companion object {
        fun current(): DeviceBuildInfo = DeviceBuildInfo(
            fingerprint = Build.FINGERPRINT.orEmpty(),
            model = Build.MODEL.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            device = Build.DEVICE.orEmpty()
        )
    }
}

/**
 * Rozpoznaje emulator/AVD (takze z obrazem Android TV).
 */
internal fun DeviceBuildInfo.isEmulatorDevice(): Boolean {
    return fingerprint.startsWith("generic", ignoreCase = true) ||
        fingerprint.contains("vbox", ignoreCase = true) ||
        fingerprint.contains("emulator", ignoreCase = true) ||
        model.contains("Emulator", ignoreCase = true) ||
        model.contains("Android SDK built for", ignoreCase = true) ||
        model.contains("tv_emulator", ignoreCase = true) ||
        model.contains("AOSP on", ignoreCase = true) ||
        product.contains("sdk_gphone", ignoreCase = true) ||
        product.contains("sdk_x86", ignoreCase = true) ||
        product.contains("cutf", ignoreCase = true) ||
        product.contains("tv_720p", ignoreCase = true) ||
        hardware.contains("ranchu", ignoreCase = true) ||
        hardware.contains("goldfish", ignoreCase = true) ||
        hardware.contains("vbox", ignoreCase = true) ||
        brand.equals("genymotion", ignoreCase = true)
}
