package com.decent.usbaudio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log


/**
 * Manages the lifecycle of a USB Audio Class device for bit-perfect output.
 *
 * Responsibilities:
 * - Discover connected USB audio devices
 * - Request user permission via [UsbManager.requestPermission]
 * - Open the device and extract endpoint/interface info
 * - Provide the file descriptor and endpoint addresses to [UsbAudioStream]
 *
 * This class does NOT perform audio I/O — that's handled by the native layer
 * via [UsbAudioStream].
 *
 * @author DecentPlayer project
 */
class UsbAudioDevice private constructor(private val context: Context) {

    private var usbManager: UsbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private var connection: UsbDeviceConnection? = null
    private var currentDevice: UsbDevice? = null
    private var claimedInterface: UsbInterface? = null
    private var claimedControlInterface: UsbInterface? = null
    private var activeAltSetting: Int = 0

    companion object {
        private const val TAG = "UsbAudioDevice"
        private const val ACTION_USB_PERMISSION_SUFFIX = ".USB_AUDIO_PERMISSION"

        @Volatile
        private var instance: UsbAudioDevice? = null

        /**
         * Get the singleton instance. All callers share the same connection
         * share the same connection and fd, preventing ENODEV from competing opens.
         */
        fun getInstance(context: Context): UsbAudioDevice {
            return instance ?: synchronized(this) {
                instance ?: UsbAudioDevice(context.applicationContext).also { instance = it }
            }
        }
    }


    /**
     * Find the first connected USB audio output device.
     *
     * Scans all USB devices for one with an AudioStreaming interface
     * (class=1, subclass=2) that has an isochronous OUT endpoint.
     *
     * @return The USB device, or null if none found.
     */
    fun findUsbAudioDevice(): UsbDevice? {
        for (device in usbManager.deviceList.values) {
            for (i in 0 until device.interfaceCount) {
                val iface = device.getInterface(i)
                // USB Audio Class: class=1 (Audio), subclass=2 (AudioStreaming)
                if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                    iface.interfaceSubclass == 2) {
                    Log.i(TAG, "Found USB audio device: ${device.productName} " +
                            "(vendor=0x${device.vendorId.toString(16)}, " +
                            "product=0x${device.productId.toString(16)})")
                    return device
                }
            }
        }
        Log.d(TAG, "No USB audio device found")
        return null
    }

    /**
     * Check if we already have permission to access the device.
     */
    fun hasPermission(device: UsbDevice): Boolean {
        return usbManager.hasPermission(device)
    }

    /**
     * Request permission from the user to access the USB device.
     *
     * @param device   The USB device to request access for.
     * @param callback Called with true if permission granted, false otherwise.
     */
    fun requestPermission(device: UsbDevice, callback: (Boolean) -> Unit) {
        if (usbManager.hasPermission(device)) {
            Log.i(TAG, "Permission already granted for ${device.productName}")
            callback(true)
            return
        }

        val intent = Intent(context.packageName + ACTION_USB_PERMISSION_SUFFIX)
        intent.setPackage(context.packageName)
        val permissionIntent = PendingIntent.getBroadcast(
                context, 0,
                intent,
                PendingIntent.FLAG_MUTABLE
        )

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == context.packageName + ACTION_USB_PERMISSION_SUFFIX) {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    Log.i(TAG, "USB permission result: granted=$granted for ${device.productName}")
                    context.unregisterReceiver(this)
                    callback(granted)
                }
            }
        }

        val filter = IntentFilter(context.packageName + ACTION_USB_PERMISSION_SUFFIX)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }

        usbManager.requestPermission(device, permissionIntent)
        Log.i(TAG, "Permission requested for ${device.productName}")
    }

    /**
     * Open the USB device and extract all information needed for audio I/O.
     *
     * Finds the AudioStreaming interface, locates the isochronous OUT and
     * feedback IN endpoints, and returns everything the native layer needs.
     *
     * @param device The USB audio device to open.
     * @return Device info with fd and endpoint addresses, or null on failure.
     */
    /** Cached device info from the last successful openDevice() call. */
    private var cachedDeviceInfo: UsbAudioDeviceInfo? = null

    fun openDevice(device: UsbDevice): UsbAudioDeviceInfo? {
        // Return cached info if already open with valid connection
        val cached = cachedDeviceInfo
        if (cached != null && connection != null) {
            Log.i(TAG, "Device already open, reusing fd=${cached.fd}")
            return cached
        }
        // Close any stale connection before opening new
        closeDevice()
        val conn = usbManager.openDevice(device)
        if (conn == null) {
            Log.e(TAG, "Failed to open device ${device.productName}")
            return null
        }

        connection = conn
        currentDevice = device

        // Find the AudioStreaming interface that has an isochronous OUT
        // endpoint. Composite DACs (e.g. KTMicro Chu2 DSP) expose a capture
        // AudioStreaming interface first; taking the first interface with any
        // endpoint selects capture and then fails the OUT check below.
        var streamingInterface: UsbInterface? = null
        var endpointOut = -1
        var endpointFeedback = -1
        var maxPacketSize = 0
        var altSettingCount = 0

        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass != UsbConstants.USB_CLASS_AUDIO ||
                iface.interfaceSubclass != 2) continue

            var ifaceOut = -1
            var ifaceFeedback = -1
            var ifaceMaxPacket = 0
            for (e in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(e)
                when {
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_ISOC &&
                            ep.direction == UsbConstants.USB_DIR_OUT -> {
                        ifaceOut = ep.address
                        ifaceMaxPacket = ep.maxPacketSize
                    }
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_ISOC &&
                            ep.direction == UsbConstants.USB_DIR_IN -> {
                        ifaceFeedback = ep.address
                    }
                }
            }
            if (ifaceOut >= 0) {
                streamingInterface = iface
                endpointOut = ifaceOut
                endpointFeedback = ifaceFeedback
                maxPacketSize = ifaceMaxPacket
                Log.i(TAG, "Found ISO OUT endpoint: interface=${iface.id} alt=${iface.alternateSetting} " +
                        "address=0x${ifaceOut.toString(16)}, maxPacket=$ifaceMaxPacket")
                if (ifaceFeedback >= 0) {
                    Log.i(TAG, "Found ISO IN (feedback) endpoint: address=0x${ifaceFeedback.toString(16)}")
                }
            }
        }

        val playbackInterfaceId = streamingInterface?.id
        if (playbackInterfaceId != null) {
            for (i in 0 until device.interfaceCount) {
                val iface = device.getInterface(i)
                if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                    iface.interfaceSubclass == 2 && iface.id == playbackInterfaceId) {
                    altSettingCount++
                }
            }
        }

        if (streamingInterface == null || endpointOut < 0) {
            Log.e(TAG, "No suitable AudioStreaming interface/endpoint found")
            closeDevice()
            return null
        }

        // Claim the AudioControl interface (0) with force=true to disconnect kernel driver
        val controlInterface = (0 until device.interfaceCount)
                .map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_AUDIO && it.interfaceSubclass == 1 }

        if (controlInterface != null) {
            val claimed = conn.claimInterface(controlInterface, true)
            if (claimed) claimedControlInterface = controlInterface
            Log.i(TAG, "Claimed AudioControl interface ${controlInterface.id} force=true: $claimed")
        }

        // Claim the AudioStreaming interface with force=true to disconnect kernel driver (snd-usb-audio)
        // NOTE: We claim the zero-bandwidth alt setting (alt=0). The actual streaming alt setting
        // will be activated later via setInterface() which allocates USB bandwidth.
        val claimed = conn.claimInterface(streamingInterface, true)
        Log.i(TAG, "Claimed AudioStreaming interface ${streamingInterface.id} force=true: $claimed " +
                "(alt=${streamingInterface.alternateSetting}, endpoints=${streamingInterface.endpointCount})")
        if (!claimed) {
            Log.e(TAG, "Failed to claim streaming interface — kernel driver may still be active")
            closeDevice()
            return null
        }
        claimedInterface = streamingInterface

        // Force alt=0 to stop any streaming left by kernel driver
        val zeroAlt = (0 until device.interfaceCount)
                .map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                        it.interfaceSubclass == 2 && it.id == streamingInterface.id && it.alternateSetting == 0 }
        if (zeroAlt != null) {
            conn.setInterface(zeroAlt)
            Log.i(TAG, "Reset streaming to alt=0 (zero-bandwidth)")
        }
        Thread.sleep(100)

        // Log all available alt settings for debugging
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO && iface.interfaceSubclass == 2) {
                Log.d(TAG, "  AudioStreaming alt=${iface.alternateSetting}: " +
                        "id=${iface.id}, endpoints=${iface.endpointCount}")
            }
        }

        val fd = conn.fileDescriptor
        val interfaceId = streamingInterface.id

        Log.i(TAG, "Device opened: ${device.productName}, fd=$fd, " +
                "iface=$interfaceId, epOut=0x${endpointOut.toString(16)}, " +
                "epFb=0x${endpointFeedback.toString(16)}, " +
                "maxPacket=$maxPacketSize, altSettings=$altSettingCount")

        // Auto-detect Clock Source ID and best alt setting from USB descriptors
        val clockSourceId = parseClockSourceId(conn)
        val (bestAlt, bestBits) = parseBestAltSetting(conn, streamingInterface.id)
        val selectedEndpoint = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.id == streamingInterface.id && it.alternateSetting == bestAlt }
            ?.let { intf -> (0 until intf.endpointCount).map { intf.getEndpoint(it) }.firstOrNull { it.address == endpointOut } }
        val selectedInterval = selectedEndpoint?.interval ?: 1
        val playbackFormats = altSettingsForInterface(device, streamingInterface.id)
        val classEndpointAttributes = parseClassEndpointAttributes(conn.rawDescriptors, streamingInterface.id, bestAlt)
        val usbSpeed = UsbAudioStream.nativeUsbGetSpeed(fd)
        Log.i(TAG, "Auto-detected: protocol=0x${streamingInterface.interfaceProtocol.toString(16)} speed=$usbSpeed " +
                "interval=$selectedInterval classEpAttr=0x${classEndpointAttributes.toString(16)} " +
                "clockSourceId=0x${clockSourceId.toString(16)} bestAlt=$bestAlt, bestBits=$bestBits")

        val info = UsbAudioDeviceInfo(
                connection = conn,
                fd = fd,
                deviceName = device.productName ?: "USB Audio Device",
                interfaceId = interfaceId,
                endpointOutAddress = endpointOut,
                endpointFeedbackAddress = endpointFeedback,
                maxPacketSize = maxPacketSize,
                altSettingCount = altSettingCount,
                clockSourceId = clockSourceId,
                bestAltSetting = bestAlt,
                bestBitDepth = bestBits,
                audioProtocol = streamingInterface.interfaceProtocol,
                endpointInterval = selectedInterval,
                endpointControlAttributes = classEndpointAttributes,
                usbSpeed = usbSpeed,
                playbackFormats = playbackFormats
        )
        cachedDeviceInfo = info
        return info
    }

    /**
     * Perform a USB device reset via native ioctl, then close and reopen.
     * This clears any stale clock/endpoint state left by the kernel driver.
     * After reset, the DAC reinitializes and will accept our SET_CUR.
     */
    fun resetAndReopen() {
        val conn = connection ?: return
        val fd = conn.fileDescriptor

        Log.i(TAG, "Performing REAL USBDEVFS_RESET on fd=$fd...")

        // Real USB port reset via native ioctl — resets DAC clock state
        val ret = UsbAudioStream.nativeUsbReset(fd)
        Log.i(TAG, "USBDEVFS_RESET result: $ret")

        // Reset releases all interface claims. The fd remains valid.
        // Clear cache so openDevice re-claims, but KEEP the connection
        // so the same fd is reused (native claims are on this fd).
        cachedDeviceInfo = null
        claimedInterface = null
        // DO NOT close connection — the fd from reset+native claim must be reused
        // The next openDevice() will see connection != null and skip re-opening
    }

    /**
     * Parse raw USB descriptors to find the UAC2 Clock Source entity ID.
     * This is the entity that controls the DAC's sample rate.
     *
     * Scans the AudioControl interface descriptors for a CLOCK_SOURCE
     * descriptor (bDescriptorSubtype = 0x0A) and returns its bClockID.
     *
     * @return Clock Source entity ID, or -1 if not found.
     */
    private fun parseClockSourceId(conn: UsbDeviceConnection): Int {
        val raw = conn.rawDescriptors ?: return -1

        var i = 0
        var inAudioControl = false

        while (i + 1 < raw.size) {
            val bLength = raw[i].toInt() and 0xFF
            if (bLength < 2) break
            if (i + bLength > raw.size) break

            val bDescriptorType = raw[i + 1].toInt() and 0xFF

            // Interface descriptor (0x04)
            if (bDescriptorType == 0x04 && bLength >= 9) {
                val bInterfaceClass = raw[i + 5].toInt() and 0xFF
                val bInterfaceSubClass = raw[i + 6].toInt() and 0xFF
                // AudioControl = class 1, subclass 1
                inAudioControl = (bInterfaceClass == 1 && bInterfaceSubClass == 1)
            }

            // CS_INTERFACE descriptor (0x24) inside AudioControl
            if (inAudioControl && bDescriptorType == 0x24 && bLength >= 3) {
                val bDescriptorSubtype = raw[i + 2].toInt() and 0xFF
                // CLOCK_SOURCE = 0x0A
                if (bDescriptorSubtype == 0x0A && bLength >= 5) {
                    val bClockID = raw[i + 3].toInt() and 0xFF
                    Log.i(TAG, "parseClockSourceId: found CLOCK_SOURCE bClockID=0x${bClockID.toString(16)}")
                    return bClockID
                }
            }

            i += bLength
        }

        Log.w(TAG, "parseClockSourceId: no CLOCK_SOURCE descriptor found")
        return -1
    }

    /**
     * Parse raw USB descriptors to find the best (highest bit depth) alt setting
     * for the AudioStreaming interface.
     *
     * Scans AS Format Type I descriptors (CS_INTERFACE 0x02) for bBitResolution
     * and returns the alt setting with the highest value.
     *
     * @return Pair(altSetting, bitDepth), or Pair(1, 16) as default.
     */
    /** Parsed alternate settings, including both valid bits and USB slot width. */
    private var parsedAltSettings: List<UacAltFormat> = emptyList()

    private fun parseBestAltSetting(conn: UsbDeviceConnection, interfaceId: Int): Pair<Int, Int> {
        val altSettings = UacFormatDescriptorParser.parse(conn.rawDescriptors)
                .filter { it.interfaceId == interfaceId }
        parsedAltSettings = altSettings
        altSettings.forEach {
            Log.i(TAG, "parseBestAltSetting: alt=${it.altSetting} subframeSize=${it.subframeSize} " +
                    "bitResolution=${it.bitDepth} transportBits=${it.transportBitDepth}")
        }

        // UsbAudioStream's bitDepth is the endpoint slot width. Using the valid
        // bit count here sends 16-bit samples to a 32-bit slot (or 24-bit
        // samples to a 32-bit slot), which changes the DAC's playback speed.
        val best = altSettings.maxWithOrNull(
            compareBy<UacAltFormat> { it.transportBitDepth }.thenBy { it.bitDepth }
        ) ?: UacAltFormat(altSetting = 1, bitDepth = 16, subframeSize = 2)
        Log.i(TAG, "parseBestAltSetting: best alt=${best.altSetting} " +
                "bits=${best.transportBitDepth}, all=$altSettings")
        return Pair(best.altSetting, best.transportBitDepth)
    }

    /**
     * Infer the isochronous packet period of the active USB configuration.
     *
     * A high-speed DAC advertises max packet sizes sized for 125 us
     * microframes; a full-speed DAC advertises sizes sized for 1 ms frames
     * (e.g. 96 kHz / 24-bit stereo = 576 bytes per frame). Comparing the
     * endpoint's max packet size against the bytes needed per 1 ms and per
     * 125 us at the highest advertised rate distinguishes the two.
     *
     * @return 1000 for full speed, 8000 for high speed.
     */
    fun estimateUsbPacketRate(channelCount: Int = 2): Int {
        val info = cachedDeviceInfo ?: return 8000
        val interval = info.endpointInterval.coerceAtLeast(1)
        return when (info.usbSpeed) {
            1 -> 0 // Low speed is not supported for isochronous audio.
            2 -> (1000 / interval).coerceAtLeast(1) // Full-speed bInterval is frames.
            3, 5, 6 -> { // High/SuperSpeed bInterval is exponential microframes.
                if (interval > 16) return 0
                (8000 / (1 shl (interval - 1))).coerceAtLeast(1)
            }
            else -> 0 // Unknown speed: do not guess packet timing.
        }
    }

    /** Decode the UAC protocol from bInterfaceProtocol, not from descriptor length. */
    val isUac1: Boolean
        get() = cachedDeviceInfo?.audioProtocol == 0

    private fun altSettingsForInterface(device: UsbDevice, interfaceId: Int): List<UsbAudioPlaybackFormat> {
        return (0 until device.interfaceCount).map { device.getInterface(it) }
            .filter { it.id == interfaceId && it.interfaceClass == UsbConstants.USB_CLASS_AUDIO && it.interfaceSubclass == 2 }
            .mapNotNull { intf ->
                val endpoint = (0 until intf.endpointCount).map { intf.getEndpoint(it) }
                    .firstOrNull { it.type == UsbConstants.USB_ENDPOINT_XFER_ISOC && it.direction == UsbConstants.USB_DIR_OUT }
                    ?: return@mapNotNull null
                val transportBits = parsedAltSettings.firstOrNull { it.interfaceId == interfaceId && it.altSetting == intf.alternateSetting }
                    ?.transportBitDepth ?: 0
                UsbAudioPlaybackFormat(intf.alternateSetting, transportBits, endpoint.maxPacketSize, endpoint.interval)
            }
    }

    private fun parseClassEndpointAttributes(raw: ByteArray?, interfaceId: Int, altSetting: Int): Int {
        if (raw == null) return 0
        var offset = 0
        var currentInterface = -1
        var currentAlt = -1
        while (offset + 2 <= raw.size) {
            val length = raw[offset].toInt() and 0xff
            if (length < 2 || offset + length > raw.size) break
            when (raw[offset + 1].toInt() and 0xff) {
                0x04 -> if (length >= 9) {
                    currentInterface = raw[offset + 2].toInt() and 0xff
                    currentAlt = raw[offset + 3].toInt() and 0xff
                }
                0x25 -> if (currentInterface == interfaceId && currentAlt == altSetting && length >= 4 &&
                    (raw[offset + 2].toInt() and 0xff) == 0x01
                ) return raw[offset + 3].toInt() and 0xff
            }
            offset += length
        }
        return 0
    }

    /** Choose an advertised playback format matching both the PCM rate and valid depth. */
    fun findAltSetting(sampleRate: Int, targetBitDepth: Int): Pair<Int, Int>? {
        val info = cachedDeviceInfo ?: return null
        val depthFloor = if (targetBitDepth > 0) targetBitDepth else
            parsedAltSettings.filter { it.interfaceId == info.interfaceId }.maxOfOrNull { it.bitDepth } ?: 16
        val candidates = parsedAltSettings.filter { format ->
            format.interfaceId == info.interfaceId &&
                (format.sampleRates.isEmpty() || sampleRate in format.sampleRates) &&
                format.bitDepth >= depthFloor &&
                format.transportBitDepth in setOf(16, 24, 32) &&
                info.playbackFormats.any { it.altSetting == format.altSetting &&
                    it.transportBitDepth == format.transportBitDepth && it.maxPacketSize > 0 }
        }
        val selected = candidates.minWithOrNull(
            compareBy<UacAltFormat> { it.bitDepth }.thenBy { it.transportBitDepth }
        ) ?: return null
        Log.i(TAG, "findAltSetting(rate=$sampleRate, depth=$targetBitDepth): alt=${selected.altSetting}, " +
            "validBits=${selected.bitDepth}, transportBits=${selected.transportBitDepth}")
        return selected.altSetting to selected.transportBitDepth
    }

    /** Human-readable dump of the parsed playback alt settings for diagnostics. */
    fun altSettingsDebug(): String =
        parsedAltSettings.joinToString("; ") {
            "iface=${it.interfaceId} alt=${it.altSetting} subframe=${it.subframeSize}B bits=${it.bitDepth} rates=${it.sampleRates}"
        }.ifEmpty { "(none)" }

    /**
     * Find the alt setting that matches the given source bit depth exactly.
     * If no exact match, returns the next higher bit depth.
     * Fallback: returns the best (highest) alt setting.
     *
     * @return Pair(altSetting, bitDepth)
     */
    fun findAltSettingForBitDepth(targetBitDepth: Int): Pair<Int, Int> {
        if (parsedAltSettings.isEmpty()) {
            val info = cachedDeviceInfo ?: return Pair(1, 16)
            return Pair(info.bestAltSetting, info.bestBitDepth)
        }
        // Exact valid-bit match. Prefer the narrowest compatible USB slot.
        val exact = parsedAltSettings
                .filter { it.bitDepth == targetBitDepth }
                .minByOrNull { it.transportBitDepth }
        if (exact != null) {
            Log.i(TAG, "findAltSettingForBitDepth($targetBitDepth): exact match " +
                    "alt=${exact.altSetting} transportBits=${exact.transportBitDepth}")
            return Pair(exact.altSetting, exact.transportBitDepth)
        }

        // Next higher valid-bit depth that also has a wide enough USB slot.
        val higher = parsedAltSettings
                .filter { it.bitDepth > targetBitDepth && it.transportBitDepth >= targetBitDepth }
                .minWithOrNull(compareBy<UacAltFormat> { it.bitDepth }.thenBy { it.transportBitDepth })
        if (higher != null) {
            Log.i(TAG, "findAltSettingForBitDepth($targetBitDepth): next higher " +
                    "alt=${higher.altSetting} bits=${higher.transportBitDepth}")
            return Pair(higher.altSetting, higher.transportBitDepth)
        }

        // Fallback to the widest slot.
        val best = parsedAltSettings.maxWithOrNull(
            compareBy<UacAltFormat> { it.transportBitDepth }.thenBy { it.bitDepth }
        ) ?: UacAltFormat(altSetting = 1, bitDepth = 16, subframeSize = 2)
        Log.i(TAG, "findAltSettingForBitDepth($targetBitDepth): fallback to best " +
                "alt=${best.altSetting} bits=${best.transportBitDepth}")
        return Pair(best.altSetting, best.transportBitDepth)
    }

    /**
     * Close the USB device and release all resources.
     */
    fun closeDevice() {
        cachedDeviceInfo = null
        claimedInterface?.let { iface ->
            connection?.releaseInterface(iface)
            claimedInterface = null
        }
        claimedControlInterface?.let { connection?.releaseInterface(it) }
        claimedControlInterface = null
        connection?.close()
        connection = null
        currentDevice = null
        Log.i(TAG, "USB device closed")
    }

    /**
     * Set the sample rate on a UAC2 Clock Source entity via SET_CUR control transfer.
     *
     * Tries multiple common clock source entity IDs since we can't easily read
     * the AudioControl descriptors from userspace on Android.
     *
     * UAC2 SET_CUR format:
     *   bmRequestType = 0x21 (Host-to-Device, Class, Interface)
     *   bRequest = 0x01 (SET_CUR)
     *   wValue = (CS_SAM_FREQ_CONTROL << 8) | 0 = 0x0100
     *   wIndex = (clockSourceEntityId << 8) | audioControlInterfaceNumber
     *   data = 4-byte LE sample rate
     */
    fun setSampleRate(sampleRateHz: Int): Boolean {
        val conn = connection ?: return false

        // UAC1: sampling frequency control lives on the ISO OUT endpoint and
        // carries a 3-byte little-endian value. Writing a UAC2 clock-source
        // request here silently leaves the DAC at its previous rate.
        val ep = cachedDeviceInfo?.endpointOutAddress ?: -1
        if (isUac1 && ep > 0) {
            val controlAttributes = parseClassEndpointAttributes(
                connection?.rawDescriptors,
                cachedDeviceInfo?.interfaceId ?: -1,
                activeAltSetting
            )
            cachedDeviceInfo = cachedDeviceInfo?.copy(endpointControlAttributes = controlAttributes)
            if (controlAttributes and 0x01 == 0) {
                Log.i(TAG, "UAC1 endpoint 0x${ep.toString(16)} has no Sampling Frequency Control; no SET_CUR needed")
                return true
            }
            val data3 = byteArrayOf(
                (sampleRateHz and 0xFF).toByte(),
                ((sampleRateHz shr 8) and 0xFF).toByte(),
                ((sampleRateHz shr 16) and 0xFF).toByte()
            )
            // 0x22 = Host-to-Device, Class, Endpoint
            val ret = conn.controlTransfer(0x22, 0x01, 0x0100, ep, data3, 3, 1000)
            Log.i(TAG, "setSampleRate(UAC1 endpoint 0x${ep.toString(16)}) $sampleRateHz: ret=$ret")
            return ret == 3
        }

        val data = ByteArray(4)
        data[0] = (sampleRateHz and 0xFF).toByte()
        data[1] = ((sampleRateHz shr 8) and 0xFF).toByte()
        data[2] = ((sampleRateHz shr 16) and 0xFF).toByte()
        data[3] = ((sampleRateHz shr 24) and 0xFF).toByte()

        // Use auto-detected clock source ID from USB descriptors.
        // If not available, fall back to brute-force trying common IDs.
        val detectedId = cachedDeviceInfo?.clockSourceId ?: -1
        val clockSourceIds = if (detectedId > 0) {
            intArrayOf(detectedId)  // use the one we parsed from descriptors
        } else {
            intArrayOf(0x05, 0x09, 0x0A, 0x0B, 0x0C, 0x0D,
                    0x28, 0x29, 0x2A, 0x06, 0x07, 0x08,
                    0x10, 0x11, 0x12, 0x20, 0x21, 0x22)
        }

        for (csId in clockSourceIds) {
            val wIndex = (csId shl 8) or 0  // entityId << 8 | audioControlInterface(0)
            val ret = conn.controlTransfer(
                    0x21,    // bmRequestType: Host-to-Device, Class, Interface
                    0x01,    // bRequest: SET_CUR
                    0x0100,  // wValue: CS_SAM_FREQ_CONTROL
                    wIndex,
                    data,
                    data.size,
                    1000     // timeout ms
            )
            if (ret >= 4) {
                Log.i(TAG, "setSampleRate($sampleRateHz Hz): SUCCESS with clockSourceId=0x${csId.toString(16)} (wIndex=0x${wIndex.toString(16)}, ret=$ret)")
                return true
            }
        }

        Log.w(TAG, "setSampleRate($sampleRateHz Hz): all clock source IDs failed, DAC may auto-detect")
        return false
    }

    /**
     * Read the current sample rate from the DAC via UAC2 GET_CUR.
     * This verifies whether our SET_CUR actually took effect.
     */
    fun readSampleRate(): Int {
        val conn = connection ?: return -1

        val ep = cachedDeviceInfo?.endpointOutAddress ?: -1
        if (isUac1 && ep > 0) {
            val data3 = ByteArray(3)
            val ret = conn.controlTransfer(0xA2, 0x81, 0x0100, ep, data3, 3, 1000)
            if (ret == 3) {
                val rate = (data3[0].toInt() and 0xFF) or
                        ((data3[1].toInt() and 0xFF) shl 8) or
                        ((data3[2].toInt() and 0xFF) shl 16)
                Log.i(TAG, "readSampleRate(UAC1 endpoint 0x${ep.toString(16)}): $rate Hz")
                return rate
            }
            Log.w(TAG, "readSampleRate(UAC1): GET_CUR failed ret=$ret")
            return -1
        }

        val data = ByteArray(4)

        val detectedId = cachedDeviceInfo?.clockSourceId ?: -1
        val clockSourceIds = if (detectedId > 0) intArrayOf(detectedId)
                else intArrayOf(0x05, 0x09, 0x0A, 0x0B, 0x0C, 0x28, 0x29)
        for (csId in clockSourceIds) {
            val wIndex = (csId shl 8) or 0
            val ret = conn.controlTransfer(
                    0xA1,    // bmRequestType: Device-to-Host, Class, Interface
                    0x01,    // bRequest: GET_CUR (actually CUR is 0x01 for both)
                    0x0100,  // wValue: CS_SAM_FREQ_CONTROL
                    wIndex,
                    data,
                    data.size,
                    1000
            )
            if (ret >= 4) {
                val rate = (data[0].toInt() and 0xFF) or
                        ((data[1].toInt() and 0xFF) shl 8) or
                        ((data[2].toInt() and 0xFF) shl 16) or
                        ((data[3].toInt() and 0xFF) shl 24)
                Log.i(TAG, "readSampleRate: GET_CUR clockSourceId=0x${csId.toString(16)} " +
                        "returned $rate Hz (raw=${data.joinToString(",") { "0x${(it.toInt() and 0xFF).toString(16)}" }})")
                return rate
            }
        }
        Log.w(TAG, "readSampleRate: all GET_CUR attempts failed")
        return -1
    }

    /**
     * Read the CLOCK_VALID control from the DAC via UAC2 GET_CUR.
     * This checks whether the Clock Source entity's clock is locked and stable
     * after a sample rate change. Standard practice per UAC2 spec: verify clock after SET_CUR before proceeding.
     *
     * UAC2 spec: Clock Source descriptor, CS = 0x02 (CUR_CLOCK_VALID_CONTROL)
     * Returns: true if clock is valid, false if not or on error.
     */
    fun readClockValid(): Boolean {
        // UAC1 has no CLOCK_VALID control; the endpoint GET_CUR readback is
        // the authoritative check there.
        if (isUac1) return readSampleRate() > 0
        val conn = connection ?: return false
        val data = ByteArray(1)

        val detectedId = cachedDeviceInfo?.clockSourceId ?: -1
        val clockSourceIds = if (detectedId > 0) intArrayOf(detectedId)
                else intArrayOf(0x05, 0x09, 0x0A, 0x0B, 0x0C, 0x28, 0x29)
        for (csId in clockSourceIds) {
            val wIndex = (csId shl 8) or 0
            val ret = conn.controlTransfer(
                    0xA1,    // bmRequestType: Device-to-Host, Class, Interface
                    0x01,    // bRequest: GET_CUR
                    0x0200,  // wValue: CS=0x02 (CLOCK_VALID_CONTROL), CN=0x00
                    wIndex,
                    data,
                    data.size,
                    1000
            )
            if (ret >= 1) {
                val valid = data[0].toInt() and 0x01
                Log.i(TAG, "readClockValid: clockSourceId=0x${csId.toString(16)} valid=$valid")
                return valid == 1
            }
        }
        Log.w(TAG, "readClockValid: all GET_CUR attempts failed")
        return false
    }

    /**
     * Set the alternate setting on the streaming interface via Java API.
     * This may properly allocate USB bandwidth, which the native ioctl might not.
     */
    fun setAltSetting(altSetting: Int): Boolean {
        val conn = connection ?: return false
        val device = currentDevice ?: return false

        // Select only the interface whose endpoint is owned by UsbAudioStream.
        // Another AudioStreaming interface may reuse the same alt number.
        val streamingInterfaceId = cachedDeviceInfo?.interfaceId
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                iface.interfaceSubclass == 2 &&
                (streamingInterfaceId == null || iface.id == streamingInterfaceId) &&
                iface.alternateSetting == altSetting) {
                val result = conn.setInterface(iface)
                if (result) activeAltSetting = altSetting
                Log.i(TAG, "setAltSetting($altSetting) via Java API: $result " +
                        "(iface id=${iface.id}, endpoints=${iface.endpointCount})")
                return result
            }
        }

        Log.w(TAG, "setAltSetting($altSetting): no matching UsbInterface found, " +
                "trying all AudioStreaming interfaces...")

        // Fallback: try any AudioStreaming interface with matching alt
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                iface.interfaceSubclass == 2) {
                Log.d(TAG, "  interface $i: id=${iface.id} alt=${iface.alternateSetting} " +
                        "endpoints=${iface.endpointCount}")
            }
        }

        return false
    }

}
