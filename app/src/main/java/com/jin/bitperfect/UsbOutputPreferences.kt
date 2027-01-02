package com.jin.bitperfect

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.util.Base64
import java.util.Locale

internal object UsbOutputPreferences {
    var resumeOnSystemOutput: (() -> Unit)? = null
    const val PREFIX = "usb_profile_"
    private const val DEFAULT = "usb_bit_perfect"
    private var pendingDeviceId: Int? = null

    fun isUsbAudio(device: AudioDeviceInfo): Boolean =
        device.isSink && (device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            device.type == AudioDeviceInfo.TYPE_USB_HEADSET)

    fun connectedDevice(context: Context): UsbDevice? =
        context.getSystemService(UsbManager::class.java)?.deviceList?.values
            ?.sortedBy { it.deviceName }?.firstOrNull { device ->
                (0 until device.interfaceCount).any { index ->
                    val intf = device.getInterface(index)
                    intf.interfaceClass == UsbConstants.USB_CLASS_AUDIO && intf.interfaceSubclass == 2 &&
                        (0 until intf.endpointCount).any { endpointIndex ->
                            val endpoint = intf.getEndpoint(endpointIndex)
                            endpoint.type == UsbConstants.USB_ENDPOINT_XFER_ISOC &&
                                endpoint.direction == UsbConstants.USB_DIR_OUT
                        }
                }
            }

    fun hasPermission(context: Context, device: UsbDevice): Boolean =
        context.getSystemService(UsbManager::class.java)?.hasPermission(device) == true

    // Called on the main thread from the settings UI.
    fun requestPermission(context: Context, device: UsbDevice, onResult: (Boolean) -> Unit) {
        val app = context.applicationContext
        val manager = app.getSystemService(UsbManager::class.java) ?: return onResult(false)
        if (manager.hasPermission(device)) return onResult(true)
        if (pendingDeviceId != null) return
        val action = "${app.packageName}.USB_DIRECT_PERMISSION"
        val intent = Intent(action).setPackage(app.packageName)
        val reply = PendingIntent.getBroadcast(app, device.deviceId, intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_ONE_SHOT)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != action) return
                val resultDevice = androidx.core.content.IntentCompat.getParcelableExtra(intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                val granted = resultDevice?.deviceId == device.deviceId &&
                    intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false) &&
                    manager.hasPermission(device)
                app.unregisterReceiver(this)
                pendingDeviceId = null
                onResult(granted)
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(app, receiver, IntentFilter(action),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        pendingDeviceId = device.deviceId
        try {
            manager.requestPermission(device, reply)
        } catch (e: RuntimeException) {
            app.unregisterReceiver(receiver)
            pendingDeviceId = null
            reply.cancel()
            AppLogger.w("USB", "USB Host permission request failed", e)
            onResult(false)
        }
    }

    private fun key(device: UsbDevice) = "${PREFIX}host_${device.vendorId}_${device.productId}"

    fun isEnabled(context: Context, device: UsbDevice?): Boolean {
        val prefs = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
        val default = prefs.getBoolean(DEFAULT, false)
        if (device == null) return default
        if (prefs.contains(key(device))) return prefs.getBoolean(key(device), default)
        val name = device.productName?.trim()?.lowercase(Locale.ROOT) ?: return default
        for (type in listOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET)) {
            val identity = "$type:$name"
            val legacyKey = PREFIX + Base64.encodeToString(identity.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
            if (prefs.contains(legacyKey)) return prefs.getBoolean(legacyKey, default)
        }
        return default
    }

    fun setEnabled(context: Context, device: UsbDevice?, enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).edit()
            .putBoolean(if (device == null) DEFAULT else key(device), enabled).apply()
    }
}
