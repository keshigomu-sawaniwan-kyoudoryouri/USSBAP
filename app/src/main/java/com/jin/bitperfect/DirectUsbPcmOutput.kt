package com.jin.bitperfect

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.media.AudioFormat
import com.decent.usbaudio.UsbAudioDevice
import com.decent.usbaudio.UsbAudioStream
import java.util.concurrent.locks.ReentrantLock

/** One playback worker owns the USB file descriptor and isochronous stream. */
internal class DirectUsbPcmOutput private constructor(
    private val driver: UsbAudioDevice,
    private val stream: UsbAudioStream,
    private val encoding: Int,
    private val tailBytes: Int,
) {
    val framesCompleted: Long get() = stream.framesCompleted

    fun write(buffer: ByteArray, offset: Int, count: Int): Int {
        stream.writeRaw(
            if (offset == 0 && count == buffer.size) buffer else buffer.copyOfRange(offset, offset + count),
            encoding,
        )
        check(stream.isAlive) { "USB DACから切断されたか、USB転送に失敗しました。" }
        return count
    }

    fun close(expectedFrames: Long?) {
        try {
            // The driver batches eight packets per URB. Flush the final partial
            // batch with trailing silence so the last source samples are sent.
            if (expectedFrames != null) {
                stream.writeRaw(ByteArray(tailBytes), encoding)
                check(stream.isAlive) { "USBの最終転送に失敗しました。" }
                stream.stop()
                stream.drainUrbs()
                check(stream.framesCompleted >= expectedFrames) { "USBの最終PCMフレームまで転送できませんでした。" }
            }
        } finally {
            release(driver, stream)
        }
    }

    companion object {
        private val owner = ReentrantLock()

        fun open(context: Context, device: UsbDevice, rate: Int, bits: Int): DirectUsbPcmOutput {
            check(owner.tryLock()) { "USB DACは別の再生処理が解放中です。" }
            var openedDriver: UsbAudioDevice? = null
            var stream: UsbAudioStream? = null
            try {
                val driver = UsbAudioDevice.getInstance(context.applicationContext)
                openedDriver = driver
                val info = checkNotNull(driver.openDevice(device)) { "USB DACを占有できませんでした。" }
                check(info.audioProtocol in setOf(0, 0x20)) { "このUSB Audio Classには対応していません。" }
                val (alt, transportBits) = checkNotNull(driver.findAltSetting(rate, bits)) {
                    "音源の ${rate / 1000.0} kHz / $bits bit に対応するUSB形式がありません。"
                }
                val interfaces = (0 until device.interfaceCount).map(device::getInterface)
                val intf = interfaces.first { it.id == info.interfaceId && it.alternateSetting == alt }
                check(hasStereoPcm(info.connection.rawDescriptors, info.interfaceId, alt, info.audioProtocol)) {
                    "選択されたUSB形式はステレオ整数PCMに対応していません。"
                }
                val endpoints = (0 until intf.endpointCount).map(intf::getEndpoint)
                    .filter { it.type == UsbConstants.USB_ENDPOINT_XFER_ISOC }
                val out = endpoints.first { it.direction == UsbConstants.USB_DIR_OUT }
                val rawDescriptors = info.connection.rawDescriptors
                val syncAddress = descriptorsFor(rawDescriptors, info.interfaceId, alt).firstOrNull { d ->
                    d.size >= 9 && d[1] == 5 && d[2] == out.address
                }?.get(8)
                val feedback = endpoints.firstOrNull {
                    it.direction == UsbConstants.USB_DIR_IN &&
                        ((it.attributes and 0x30) == 0x10 || it.address == syncAddress)
                }
                val asynchronous = (out.attributes and 0x0c) == 0x04
                check(!asynchronous || feedback != null) { "このDACの非同期フィードバック方式には対応していません。" }

                val basePacketRate = when (info.usbSpeed) {
                    2 -> 1000
                    3, 5, 6 -> 8000
                    else -> error("USBの接続速度を確認できませんでした。")
                }
                check(out.interval in 1..16) { "USBのパケット間隔が無効です。" }
                val intervals = 1 shl (out.interval - 1)
                check(basePacketRate % intervals == 0) { "このUSBのパケット間隔には対応していません。" }
                val packetRate = basePacketRate / intervals
                val packetBytes = out.maxPacketSize and 0x7ff
                val peakRate = if (asynchronous) rate * 101 / 100 else rate
                val framesPerPacket = (peakRate + packetRate - 1) / packetRate
                val requiredBytes = framesPerPacket * 2 * (transportBits / 8)
                check(requiredBytes <= packetBytes && packetBytes <= 1024 &&
                    (out.maxPacketSize ushr 11) == 0) { "USBパケットの帯域が音源形式に対応していません。" }

                var validateClock: (() -> Unit)? = null
                fun configureClock() {
                    val uac1 = info.audioProtocol == 0
                    val control = interfaces.firstOrNull {
                        it.interfaceClass == UsbConstants.USB_CLASS_AUDIO && it.interfaceSubclass == 1
                    }
                    if (uac1 && uac1FixedRate(rawDescriptors, info.interfaceId, alt) == rate) return
                    val index = if (uac1) out.address else {
                        checkNotNull(control) { "USB AudioControlインターフェースを特定できませんでした。" }
                        val clockId = checkNotNull(uac2ClockId(rawDescriptors, info.interfaceId, alt, control.id)) {
                            "USB DACの再生用クロックを特定できませんでした。"
                        }
                        val clockIndex = (clockId shl 8) or control.id
                        val clock = descriptorsFor(rawDescriptors, control.id, 0).firstOrNull {
                            it.size >= 6 && it[1] == 0x24 && it[2] == 0x0a && it[3] == clockId
                        }
                        if (clock != null && ((clock[5] shr 2) and 1) != 0) {
                            validateClock = {
                                val status = ByteArray(1)
                                val locked = (0 until 8).any {
                                    val bytes = info.connection.controlTransfer(
                                        0xa1, 0x01, 0x0200, clockIndex, status, 1, 70)
                                    val valid = bytes == 1 && status[0].toInt() == 1
                                    if (!valid) Thread.sleep(35)
                                    valid
                                }
                                check(locked) { "USB DACのクロックが安定しませんでした。" }
                            }
                        }
                        clockIndex
                    }
                    val width = if (uac1) 3 else 4
                    val read = ByteArray(width)
                    val readRequest = if (uac1) 0x81 else 0x01
                    val readType = if (uac1) 0xa2 else 0xa1
                    val writeType = if (uac1) 0x22 else 0x21
                    fun readRate(): Int? {
                        if (info.connection.controlTransfer(readType, readRequest, 0x0100, index,
                                read, width, 500) != width) return null
                        return read.indices.sumOf { (read[it].toInt() and 0xff) shl (it * 8) }
                    }
                    if (readRate() == rate) return
                    val data = ByteArray(width) { (rate shr (it * 8)).toByte() }
                    val written = info.connection.controlTransfer(writeType, 0x01, 0x0100, index, data, width, 500)
                    var actual = readRate()
                    repeat(3) {
                        if (actual != rate && !(actual == null && uac1 && written == width)) {
                            Thread.sleep(40)
                            actual = readRate()
                        }
                    }
                    check(actual == rate || (actual == null && uac1 && written == width)) {
                        "USB DACを音源と同じサンプルレートに設定できませんでした。"
                    }
                }

                if (info.audioProtocol == 0x20) configureClock()
                check(driver.setAltSetting(alt)) { "USBのストリーミング設定を有効にできませんでした。" }
                if (info.audioProtocol == 0) configureClock()
                validateClock?.invoke() ?: Thread.sleep(60)
                stream = UsbAudioStream(info.fd, info.interfaceId, out.address, feedback?.address ?: -1,
                    rate, 2, transportBits, packetBytes, packetRate)
                check(stream.isReady && stream.start()) { "USBの等時転送を開始できませんでした。" }
                val encoding = when (bits) {
                    16 -> AudioFormat.ENCODING_PCM_16BIT
                    24 -> AudioFormat.ENCODING_PCM_24BIT_PACKED
                    32 -> AudioFormat.ENCODING_PCM_32BIT
                    else -> error("Unsupported PCM depth")
                }
                return DirectUsbPcmOutput(driver, stream, encoding, 8 * (framesPerPacket + 1) * 2 * (bits / 8))
            } catch (error: Throwable) {
                release(openedDriver, stream)
                throw error
            }
        }

        private fun release(driver: UsbAudioDevice?, stream: UsbAudioStream?) {
            try {
                runCatching { stream?.stop() }
                runCatching { stream?.drainUrbs() }
                runCatching { driver?.setAltSetting(0) }
                runCatching { stream?.release() }
                runCatching { driver?.closeDevice() }
            } finally {
                owner.unlock()
            }
        }

        private fun hasStereoPcm(raw: ByteArray, intf: Int, alt: Int, protocol: Int): Boolean =
            descriptorsFor(raw, intf, alt).any { d ->
                if (protocol == 0) {
                    d.size >= 7 && d[1] == 0x24 && d[2] == 1 && d[5] == 1 && d[6] == 0
                } else {
                    d.size >= 16 && d[1] == 0x24 && d[2] == 1 && d[5] == 1 &&
                        (d[6] and 1) != 0 && d[10] == 2
                }
            } && (protocol != 0 || descriptorsFor(raw, intf, alt).any { d ->
                d.size >= 8 && d[1] == 0x24 && d[2] == 2 && d[3] == 1 && d[4] == 2
            })

        private fun uac2ClockId(raw: ByteArray, intf: Int, alt: Int, control: Int): Int? {
            val terminalId = descriptorsFor(raw, intf, alt)
                .firstOrNull { d -> d.size >= 16 && d[1] == 0x24 && d[2] == 1 }?.get(3)
                ?: return null
            val descriptors = descriptorsFor(raw, control, 0).filter { d -> d.size >= 4 && d[1] == 0x24 }
            val clockId = descriptors.firstNotNullOfOrNull { d ->
                if (d[3] != terminalId) return@firstNotNullOfOrNull null
                when {
                    d[2] == 2 && d.size >= 8 -> d[7] // Input Terminal
                    d[2] == 3 && d.size >= 9 -> d[8] // Output Terminal
                    else -> null
                }
            } ?: return null
            return clockId.takeIf { id -> descriptors.any { it[2] == 0x0a && it[3] == id } }
        }

        private fun uac1FixedRate(raw: ByteArray, intf: Int, alt: Int): Int? {
            val descriptors = descriptorsFor(raw, intf, alt)
            if (descriptors.any { d -> d.size >= 4 && d[1] == 0x25 && d[2] == 1 && (d[3] and 1) != 0 }) {
                return null
            }
            val format = descriptors.firstOrNull { d ->
                d.size >= 11 && d[1] == 0x24 && d[2] == 2 && d[3] == 1 && d[7] == 1
            } ?: return null
            return format[8] or (format[9] shl 8) or (format[10] shl 16)
        }

        private fun descriptorsFor(raw: ByteArray, intf: Int, alt: Int): Sequence<IntArray> = sequence {
            var offset = 0
            var selected = false
            while (offset + 2 <= raw.size) {
                val size = raw[offset].toInt() and 0xff
                if (size < 2 || offset + size > raw.size) break
                val d = IntArray(size) { raw[offset + it].toInt() and 0xff }
                if (d[1] == 4) {
                    selected = d.size >= 9 && d[2] == intf && d[3] == alt
                } else if (selected) {
                    yield(d)
                }
                offset += size
            }
        }
    }
}
