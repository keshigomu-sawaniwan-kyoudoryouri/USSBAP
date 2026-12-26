package com.jin.bitperfect

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.Base64

/** Use the USB endpoint model name because Android route IDs and ALSA card addresses can change. */
internal object UsbOutputPreferences {
    var resumeOnSystemOutput: (() -> Unit)? = null
    const val PREFIX = "usb_profile_"
    private const val DEFAULT = "usb_bit_perfect"

    fun connectedDevice(context: Context): AudioDeviceInfo? =
        context.getSystemService(AudioManager::class.java)
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }

    private fun key(device: AudioDeviceInfo): String {
        val identity = "${device.type}:${device.productName.toString().trim().lowercase(java.util.Locale.ROOT)}"
        return PREFIX + Base64.encodeToString(identity.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
    }

    fun isEnabled(context: Context, device: AudioDeviceInfo?): Boolean {
        val prefs = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
        val default = prefs.getBoolean(DEFAULT, false)
        return if (device == null) default else prefs.getBoolean(key(device), default)
    }

    fun setEnabled(context: Context, device: AudioDeviceInfo?, enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).edit()
            .putBoolean(if (device == null) DEFAULT else key(device), enabled).apply()
    }
}
