// GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.utils.normalizeAuthUser
import com.jin.bitperfect.innertube.utils.parseCookieString
import com.jin.bitperfect.innertube.utils.selectAccountSapisid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AccountAuthTest {
    @Test
    fun prefersSecure3PapisidOverSapisid() {
        val cookie = "SAPISID=legacy; __Secure-3PAPISID=secure3; SID=abc"
        assertEquals("secure3", selectAccountSapisid(cookie))
    }

    @Test
    fun fallsBackToSapisidAndIgnoresBlankValues() {
        assertEquals("legacy", selectAccountSapisid("SID=abc; SAPISID=legacy"))
        assertEquals("legacy", selectAccountSapisid("__Secure-3PAPISID=; SAPISID=legacy"))
        assertNull(selectAccountSapisid("SID=abc; HSID=def"))
        assertNull(selectAccountSapisid(""))
        assertNull(selectAccountSapisid(null))
    }

    @Test
    fun parseCookieStringKeepsEqualsInValuesAndTrims() {
        val parsed = parseCookieString(" SAPISID = abc== ; __Secure-3PAPISID=def=ghi; bad; =empty ")
        assertEquals("abc==", parsed["SAPISID"])
        assertEquals("def=ghi", parsed["__Secure-3PAPISID"])
        assertEquals(2, parsed.size)
    }

    @Test
    fun authUserIsRestrictedToSmallInteger() {
        assertEquals("0", normalizeAuthUser(null))
        assertEquals("2", normalizeAuthUser(" 2 "))
        assertFalse(normalizeAuthUser("2\r\nX-Evil: 1").contains("\n"))
        assertEquals("0", normalizeAuthUser("2\r\nX-Evil: 1"))
        assertEquals("0", normalizeAuthUser("-1"))
        assertEquals("0", normalizeAuthUser("1234"))
    }
}
