package com.jin.bitperfect

import java.time.Instant
import java.time.OffsetDateTime

/**
 * Parser for cookies pasted into the login screen. Accepts:
 *  - raw Cookie header text (`SAPISID=...; __Secure-3PAPISID=...`)
 *  - Cookie-Editor / EditThisCookie JSON exports
 *  - Netscape `cookies.txt`
 *
 * Pure Kotlin so it can be unit tested on the JVM. Expired entries are
 * dropped, duplicates prefer youtube.com over google.com, and a usable
 * auth cookie (__Secure-3PAPISID or SAPISID) is required.
 */
object CookieImport {
    data class ParsedCookies(
        val cookieHeader: String,
        val cookies: Map<String, String>,
        val expiredSkipped: Int,
    )

    class CookieImportException(message: String) : IllegalArgumentException(message)

    private data class Candidate(val value: String, val priority: Int)

    fun parse(raw: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): ParsedCookies {
        val text = raw.trim().removePrefix("\uFEFF").trim()
        if (text.isEmpty()) throw CookieImportException("Cookieが入力されていません")

        val merged = linkedMapOf<String, Candidate>()
        var expiredSkipped = 0

        fun add(name: String, value: String, priority: Int) {
            if (name.isBlank() || value.isBlank() || priority <= 0) return
            val existing = merged[name]
            if (existing == null || priority > existing.priority) {
                merged[name] = Candidate(value, priority)
            }
        }

        if (text.startsWith("[") || text.startsWith("{")) {
            val root = JsonCookieReader(text).parse()
            val entries = mutableListOf<Map<*, *>>()
            collectCookieEntries(root, entries)
            if (entries.isEmpty()) {
                throw CookieImportException("JSONにCookieが見つかりませんでした")
            }
            for (entry in entries) {
                val name = (entry["name"] as? String)?.trim().orEmpty()
                val value = (entry["value"] as? String) ?: continue
                if (name.isEmpty() || value.trim().isEmpty()) continue
                val domain = (entry["domain"] as? String)?.trim().orEmpty()
                val priority = domainPriority(domain)
                if (priority <= 0) continue
                val expiry = readExpirySeconds(entry)
                if (expiry != null && expiry > 0L && expiry <= nowSeconds) {
                    expiredSkipped++
                    continue
                }
                add(name, value.trim(), priority)
            }
        } else if (looksLikeNetscape(text)) {
            for (line in text.lineSequence()) {
                var trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                if (trimmed.startsWith("#HttpOnly_")) {
                    trimmed = trimmed.removePrefix("#HttpOnly_")
                } else if (trimmed.startsWith("#")) {
                    continue
                }
                val fields = if ('\t' in trimmed) trimmed.split('\t') else trimmed.split(Regex("\\s+"), limit = 7)
                if (fields.size < 7) continue
                val domain = fields[0].trim()
                val priority = domainPriority(domain)
                if (priority <= 0) continue
                val expiry = fields[4].trim().toLongOrNull() ?: 0L
                if (expiry > 0L && expiry <= nowSeconds) {
                    expiredSkipped++
                    continue
                }
                val name = fields[5].trim()
                val value = fields[6].trim()
                if (name.isEmpty() || value.isEmpty()) continue
                add(name, value, priority)
            }
        } else {
            // Raw Cookie header. Split on ';' and line breaks so either a
            // single-line header or a pasted multi-line list works.
            val withoutPrefix = text.replaceFirst(Regex("^Cookie\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            for (part in withoutPrefix.split(';', '\n', '\r')) {
                val pair = part.trim()
                if (pair.startsWith("Cookie:", ignoreCase = true)) continue
                val index = pair.indexOf('=')
                if (index <= 0) continue
                val name = pair.substring(0, index).trim()
                val value = pair.substring(index + 1).trim()
                if (name.isEmpty() || value.isEmpty()) continue
                add(name, value, 1)
            }
        }

        val values = merged.mapValues { it.value.value }
        if (values.isEmpty()) {
            val detail = if (expiredSkipped > 0) "（期限切れ ${expiredSkipped} 件を除外）" else ""
            throw CookieImportException("有効なYouTube / Google Cookieが見つかりませんでした$detail")
        }
        if ("SAPISID" !in values && "__Secure-3PAPISID" !in values) {
            val detail = if (expiredSkipped > 0) "（期限切れ ${expiredSkipped} 件）" else ""
            throw CookieImportException("SAPISID / __Secure-3PAPISID を含むCookieを貼り付けてください$detail")
        }
        val header = values.entries.joinToString("; ") { "${it.key}=${it.value}" }
        return ParsedCookies(header, values, expiredSkipped)
    }

    private fun looksLikeNetscape(text: String): Boolean {
        if (text.contains("#HttpOnly_")) return true
        return text.lineSequence().any { line ->
            val trimmed = line.trim()
            !trimmed.startsWith("#") && trimmed.count { it == '\t' } >= 6
        }
    }

    private fun domainPriority(domain: String): Int {
        val d = domain.trim().lowercase().removePrefix("#httponly_")
        if (d.isEmpty()) return 1
        return when {
            d == "youtube.com" || d.endsWith(".youtube.com") -> 3
            d == "google.com" || d.endsWith(".google.com") -> 2
            else -> 0
        }
    }

    private fun readExpirySeconds(entry: Map<*, *>): Long? {
        if (entry["session"] == true) return null
        val raw = entry["expirationDate"] ?: entry["expires"] ?: entry["expiration"] ?: return null
        val seconds = when (raw) {
            is Number -> raw.toDouble()
            is String -> {
                val trimmed = raw.trim()
                trimmed.toDoubleOrNull()
                    ?: runCatching { Instant.parse(trimmed).epochSecond.toDouble() }.getOrNull()
                    ?: runCatching { OffsetDateTime.parse(trimmed).toInstant().epochSecond.toDouble() }.getOrNull()
            }
            else -> null
        } ?: return null
        return if (seconds > 10_000_000_000.0) (seconds / 1000.0).toLong() else seconds.toLong()
    }

    private fun collectCookieEntries(node: Any?, out: MutableList<Map<*, *>>) {
        when (node) {
            is List<*> -> node.forEach { collectCookieEntries(it, out) }
            is Map<*, *> -> {
                if (node["name"] is String && node["value"] is String) {
                    out.add(node)
                } else {
                    val cookies = node["cookies"]
                    if (cookies is List<*>) {
                        cookies.forEach { if (it is Map<*, *>) out.add(it) }
                    } else {
                        node.values.forEach { value ->
                            if (value is List<*>) value.forEach { collectCookieEntries(it, out) }
                        }
                    }
                }
            }
        }
    }

    private class JsonCookieReader(private val text: String) {
        private var pos = 0

        fun parse(): Any? {
            val value = readValue()
            skipWhitespace()
            if (pos != text.length) fail()
            return value
        }

        private fun fail(): Nothing = throw CookieImportException("JSON形式のCookieを読み取れませんでした")

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        private fun readValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) fail()
            return when (text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                else -> readNumber()
            }
        }

        private fun readLiteral(literal: String, value: Any?): Any? {
            if (!text.startsWith(literal, pos)) fail()
            pos += literal.length
            return value
        }

        private fun readObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail()
                val key = readString()
                skipWhitespace()
                expect(':')
                map[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> fail()
                }
            }
        }

        private fun readArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(readValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> fail()
                }
            }
        }

        private fun readString(): String {
            expect('"')
            val builder = StringBuilder()
            while (pos < text.length) {
                val c = text[pos++]
                when (c) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (pos >= text.length) fail()
                        when (val escaped = text[pos++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) fail()
                                val hex = text.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: fail()
                                builder.append(code.toChar())
                                pos += 4
                            }
                            else -> fail()
                        }
                    }
                    else -> {
                        if (c.code < 0x20) fail()
                        builder.append(c)
                    }
                }
            }
            fail()
        }

        private fun readNumber(): Double {
            val start = pos
            while (pos < text.length && (text[pos].isDigit() || text[pos] in "-+.eE")) pos++
            if (pos == start) fail()
            return text.substring(start, pos).toDoubleOrNull() ?: fail()
        }

        private fun peek(): Char? = if (pos < text.length) text[pos] else null

        private fun expect(c: Char) {
            if (peek() != c) fail()
            pos++
        }
    }
}
