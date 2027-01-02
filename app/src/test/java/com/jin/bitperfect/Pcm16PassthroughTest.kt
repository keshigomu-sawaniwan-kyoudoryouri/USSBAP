package com.jin.bitperfect

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Pcm16PassthroughTest {
    @Test
    fun matchesPreviousShortArrayCopyForAlignedPcm() {
        for (order in listOf(ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN)) {
            for (samples in listOf(1, 2, 511, 512, 513, 4096)) {
                val bytes = Random(samples).nextBytes(samples * 2)
                val input = ByteBuffer.allocateDirect(bytes.size + 6).order(order)
                input.position(3)
                input.put(bytes)
                input.limit(input.position())
                input.position(3)
                val reference = ByteBuffer.allocate(bytes.size).order(ByteOrder.nativeOrder())
                val oldBuffer = ShortArray(samples)
                input.asShortBuffer().get(oldBuffer)
                reference.asShortBuffer().put(oldBuffer)
                val actual = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
                copyPcm16Passthrough(input, actual)
                actual.flip()
                assertEquals(input.limit(), input.position())
                assertArrayEquals(reference.array(), ByteArray(actual.remaining()).also { actual.get(it) })
            }
        }
    }
}
