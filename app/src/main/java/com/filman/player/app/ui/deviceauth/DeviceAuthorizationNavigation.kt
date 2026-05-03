package com.filman.player.app.ui.deviceauth

import android.net.Uri

const val DEVICE_AUTHORIZATION_ROUTE = "device/confirm"
const val DEVICE_AUTHORIZATION_DEVICE_CODE_ARG = "device_code"
const val DEVICE_AUTHORIZATION_USER_CODE_ARG = "user_code"

fun buildDeviceAuthorizationRoute(
    deviceCode: String? = null,
    userCode: String? = null
): String {
    val queryParameters = buildList {
        if (!deviceCode.isNullOrBlank()) {
            add("$DEVICE_AUTHORIZATION_DEVICE_CODE_ARG=${Uri.encode(deviceCode)}")
        }
        if (!userCode.isNullOrBlank()) {
            add("$DEVICE_AUTHORIZATION_USER_CODE_ARG=${Uri.encode(userCode)}")
        }
    }
    if (queryParameters.isEmpty()) {
        return DEVICE_AUTHORIZATION_ROUTE
    }

    return "$DEVICE_AUTHORIZATION_ROUTE?${queryParameters.joinToString("&")}"
}
