package com.jin.bitperfect

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager

/**
 * USB Audio Class device detection, app-owned and UsbManager based. The
 * raw UAC2 bit-perfect HAL (decent-libs) was removed; the physical jack and
 * DAC detection stay available through this helper.
 */
object UsbAudioDetect {

    /** True when the device exposes an audio class interface. */
    fun hasAudioInterface(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_AUDIO) return true
        if (device.deviceClass != UsbConstants.USB_CLASS_PER_INTERFACE &&
            device.deviceClass != 0) return false
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_AUDIO) return true
        }
        return false
    }

    fun find(manager: UsbManager): UsbDevice? {
        for (device in manager.deviceList.values) {
            if (hasAudioInterface(device)) return device
        }
        return null
    }

    fun list(manager: UsbManager): List<UsbDevice> {
        return manager.deviceList.values.filter { hasAudioInterface(it) }
    }

    fun describe(device: UsbDevice): String {
        val name = device.productName?.trim().orEmpty()
        val vendor = String.format("%04x", device.vendorId)
        return listOf(name, "VID:$vendor").filter { it.isNotEmpty() }.joinToString(" · ")
    }

    fun isConnected(context: Context): Boolean {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        return find(manager) != null
    }
}
