package com.jin.bitperfect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CookieImportTest {
    private val now = 1_800_000_000L

    @Test
    fun parsesRawCookieHeaderAndKeepsEqualsInValues() {
        val parsed = CookieImport.parse(
            "Cookie: SID=abc==; SAPISID=legacy=1; __Secure-3PAPISID=secure3; HSID=xyz",
            now,
        )
        assertEquals("legacy=1", parsed.cookies["SAPISID"])
        assertEquals("secure3", parsed.cookies["__Secure-3PAPISID"])
        assertTrue(parsed.cookieHeader.contains("SAPISID=legacy=1"))
        assertTrue(parsed.cookieHeader.contains("__Secure-3PAPISID=secure3"))
        assertEquals(0, parsed.expiredSkipped)
    }

    @Test
    fun parsesCookieEditorJsonAndPrefersYoutubeDomain() {
        val json = """
            [
              {"domain":".google.com","name":"SAPISID","value":"google-old","expirationDate":1900000000},
              {"domain":".youtube.com","name":"SAPISID","value":"youtube-new","expirationDate":1900000000},
              {"domain":".youtube.com","name":"__Secure-3PAPISID","value":"secure","session":true},
              {"domain":".youtube.com","name":"EXPIRED","value":"old","expirationDate":1700000000},
              {"domain":".example.com","name":"OTHER","value":"skip"}
            ]
        """.trimIndent()
        val parsed = CookieImport.parse(json, now)
        assertEquals("youtube-new", parsed.cookies["SAPISID"])
        assertEquals("secure", parsed.cookies["__Secure-3PAPISID"])
        assertEquals(1, parsed.expiredSkipped)
        assertFalse(parsed.cookies.containsKey("EXPIRED"))
        assertFalse(parsed.cookies.containsKey("OTHER"))
    }

    @Test
    fun parsesEditThisCookieWrapperJson() {
        val json = """
            {"cookies":[
              {"domain":".youtube.com","name":"__Secure-3PAPISID","value":"s3","session":false,"expirationDate":1900000000.5},
              {"domain":".youtube.com","name":"VISITOR_INFO1_LIVE","value":"v","expires":"2030-01-01T00:00:00Z"}
            ]}
        """.trimIndent()
        val parsed = CookieImport.parse(json, now)
        assertEquals("s3", parsed.cookies["__Secure-3PAPISID"])
        assertEquals("v", parsed.cookies["VISITOR_INFO1_LIVE"])
    }

    @Test
    fun parsesNetscapeCookiesTxt() {
        val text = """
            # Netscape HTTP Cookie File
            .youtube.com	TRUE	/	TRUE	1900000000	SAPISID	net-sapisid
            #HttpOnly_.youtube.com	TRUE	/	TRUE	1900000000	__Secure-3PAPISID	secure3
            .youtube.com	TRUE	/	TRUE	1700000000	OLD	expired
            .google.com	TRUE	/	TRUE	0	PREF	f=400
            .example.com	TRUE	/	FALSE	0	OTHER	skip
        """.trimIndent()
        val parsed = CookieImport.parse(text, now)
        assertEquals("net-sapisid", parsed.cookies["SAPISID"])
        assertEquals("secure3", parsed.cookies["__Secure-3PAPISID"])
        assertEquals("f=400", parsed.cookies["PREF"])
        assertEquals(1, parsed.expiredSkipped)
        assertFalse(parsed.cookies.containsKey("OLD"))
        assertFalse(parsed.cookies.containsKey("OTHER"))
        assertTrue(parsed.cookieHeader.contains("PREF=f=400"))
    }

    @Test
    fun rejectsCookieWithoutAuthCookie() {
        try {
            CookieImport.parse("SID=abc; HSID=def; PREF=f=1", now)
            fail("expected CookieImportException")
        } catch (e: CookieImport.CookieImportException) {
            assertTrue(e.message!!.contains("SAPISID"))
        }
    }

    @Test
    fun rejectsExpiredAuthCookie() {
        val json = """
            [{"domain":".youtube.com","name":"SAPISID","value":"old","expirationDate":1700000000}]
        """.trimIndent()
        try {
            CookieImport.parse(json, now)
            fail("expected CookieImportException")
        } catch (e: CookieImport.CookieImportException) {
            assertTrue(e.message!!.contains("期限切れ"))
        }
    }

    @Test
    fun rejectsMalformedJson() {
        try {
            CookieImport.parse("[{\"name\":\"SAPISID\",", now)
            fail("expected CookieImportException")
        } catch (e: CookieImport.CookieImportException) {
            assertTrue(e.message!!.contains("JSON"))
        }
    }
}
