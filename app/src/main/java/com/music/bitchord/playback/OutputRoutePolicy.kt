package com.music.bitchord.playback

import android.media.AudioDeviceInfo

internal data class OutputRouteSnapshot(
    val deviceId: Int,
    val deviceType: Int,
)

/** External media outputs whose removal may leave audio unexpectedly playing on a speaker. */
internal fun isExternalMediaOutputDeviceType(deviceType: Int): Boolean = when (deviceType) {
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_HDMI_ARC,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_DOCK,
    AudioDeviceInfo.TYPE_AUX_LINE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    23, // TYPE_HEARING_AID (API 28)
    26, // TYPE_BLE_HEADSET (API 31)
    27, // TYPE_BLE_SPEAKER (API 31)
    29, // TYPE_HDMI_EARC (API 31)
    30, // TYPE_BLE_BROADCAST (API 33)
    31, // TYPE_DOCK_ANALOG (API 34)
    -> true
    else -> false
}

/**
 * A removed external output always pauses if it disconnects the active route.
 * The preference additionally pauses on intentional connections and switches.
 */
internal fun shouldAutoPauseOnOutputRouteChange(
    castActive: Boolean,
    isPlayingOrPlayWhenReady: Boolean,
    previousRoute: OutputRouteSnapshot?,
    currentRoute: OutputRouteSnapshot?,
    removedExternalMediaDevice: Boolean,
    pauseOnAnyOutputChange: Boolean,
): Boolean {
    if (castActive || !isPlayingOrPlayWhenReady) return false
    if (removedExternalMediaDevice) {
        if (currentRoute == null || !isExternalMediaOutputDeviceType(currentRoute.deviceType)) return true
        if (previousRoute != null && previousRoute != currentRoute) return true
    }
    return pauseOnAnyOutputChange && previousRoute != null && currentRoute != null && previousRoute != currentRoute
}
