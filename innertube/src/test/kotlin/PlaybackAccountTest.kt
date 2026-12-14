// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.utils.playbackPageId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackAccountTest {
    @Test
    fun delegatedPageRequiresAnAuthenticatedBrandAccount() {
        val pageId = "123456789012345678901"
        assertEquals(pageId, playbackPageId("sample-sapisid", pageId))
        assertNull(playbackPageId(null, pageId))
        assertNull(playbackPageId("sample-sapisid", null))
        assertNull(playbackPageId("sample-sapisid", "123||456"))
        assertNull(playbackPageId("sample-sapisid", "123\r\nExample: invalid"))
    }
}
