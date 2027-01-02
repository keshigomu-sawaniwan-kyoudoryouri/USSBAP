package com.jin.bitperfect

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONObject

/** Portable settings and playlist references. Media, cookies and keys stay on this device. */
internal object AppBackup {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val playbackKeys = setOf(
        "usb_hardware_volume_only", "prefer_local_playlist_audio", "usb_bit_perfect", "gapless_preferred", "stream_dau_enabled", "stream_dau_strength",
        "stream_dau_model", "download_quality", "autoplay_related", "recommend_use_account",
    )
    private val dspKeys = setOf("enabled", "preset", "bass", "compressor", "g0", "g1", "g2", "g3", "g4")

    fun write(context: Context, uri: Uri) {
        val playback = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
        val dsp = context.getSharedPreferences("stream_dsp", Context.MODE_PRIVATE)
        val display = context.getSharedPreferences("defaults", Context.MODE_PRIVATE)
        val ui = JSONObject()
            .put("searchStartsOnYouTube", display.getBoolean("searchStartsOnYouTube", false))
            .put("lyricsFontSize", Double.fromBits(display.getLong("lyricsFontSize", 15.0.toRawBits()))
                .takeIf { it.isFinite() } ?: 15.0)
        for (key in listOf("homePinnedShelves", "homeHiddenShelves")) {
            ui.put(key, display.getString(key, "").orEmpty())
        }
        val json = JSONObject()
            .put("display", ui)
            .put("format", "ussbap-settings")
            .put("version", 1)
            .put("playlists", PlaylistStore.encode(PlaylistStore.load(context)))
            .put("playback", exportPrefs(playback, playbackKeys))
            .put("dsp", exportPrefs(dsp, dspKeys))
        val bytes = json.toString(2).toByteArray()
        require(bytes.size <= MAX_BYTES) { "バックアップが大きすぎます" }
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
    }

    fun readAndMerge(context: Context, uri: Uri): Int {
        val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use {
            it.readNBytes(MAX_BYTES + 1)
        }
        require(bytes.size <= MAX_BYTES) { "バックアップが大きすぎます" }
        val json = JSONObject(bytes.toString(Charsets.UTF_8))
        require(json.optString("format") == "ussbap-settings" && json.optInt("version") == 1) {
            "対応していないバックアップです"
        }
        val imported = PlaylistStore.decode(json.getJSONArray("playlists")).map { playlist ->
            playlist.copy(songs = playlist.songs.filter { song ->
                when (song.contentUri.scheme) {
                    "content", "secure-download" -> true
                    "file" -> song.contentUri.path?.startsWith("/storage/") == true
                    "https", "http" -> YtUrlParser.parse(song.contentUri.toString()).videoId.matches(Regex("[A-Za-z0-9_-]{11}"))
                    else -> false
                }
            }.toMutableList())
        }

        val current = PlaylistStore.load(context)
        fun key(playlist: Playlist) = playlist.name to playlist.songs.map { it.contentUri }
        val seen = current.map(::key).toMutableSet()
        var nextId = System.currentTimeMillis()
        val ids = current.map { it.id }.toMutableSet()
        val additions = imported.filter { seen.add(key(it)) }.map { incoming ->
            while (!ids.add(nextId)) nextId++
            incoming.copy(id = nextId++)
        }
        restorePrefs(context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE), json.optJSONObject("playback"), playbackKeys)
        restorePrefs(context.getSharedPreferences("stream_dsp", Context.MODE_PRIVATE), json.optJSONObject("dsp"), dspKeys)
        json.optJSONObject("display")?.let { ui ->
            val edit = context.getSharedPreferences("defaults", Context.MODE_PRIVATE).edit()
            (ui.opt("searchStartsOnYouTube") as? Boolean)?.let { edit.putBoolean("searchStartsOnYouTube", it) }
            val size = ui.optDouble("lyricsFontSize")
            if (size.isFinite()) {
                edit.putLong("lyricsFontSize", size.coerceIn(13.0, 54.0).toRawBits())
                // SkipFoundation stores Double values as raw long bits with this type marker.
                edit.putInt("__unrepresentable__:lyricsFontSize", 1)
            }
            for (key in listOf("homePinnedShelves", "homeHiddenShelves")) {
                (ui.opt(key) as? String)?.let { edit.putString(key, it.take(16_384)) }
            }
            edit.apply()
        }
        PlaylistStore.save(context, current + additions)
        return additions.size
    }

    private fun exportPrefs(prefs: SharedPreferences, keys: Set<String>): JSONObject {
        val json = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (key in keys || (keys === playbackKeys && key.startsWith(UsbOutputPreferences.PREFIX))) {
                json.put(key, value)
            }
        }
        return json
    }

    private fun restorePrefs(prefs: SharedPreferences, json: JSONObject?, keys: Set<String>) {
        if (json == null) return
        val editor = prefs.edit()
        for (key in keys) {
            val value = json.opt(key)
            when (key) {
                "usb_hardware_volume_only", "prefer_local_playlist_audio", "usb_bit_perfect", "gapless_preferred", "stream_dau_enabled",
                "autoplay_related", "recommend_use_account", "enabled" ->
                    if (value is Boolean) editor.putBoolean(key, value)
                "stream_dau_strength" -> if (value is Number) editor.putInt(key, value.toInt().coerceIn(0, 100))
                "stream_dau_model" -> if (value is Number) editor.putInt(key, value.toInt().coerceIn(1, 2))
                "download_quality" -> if (value is Number) editor.putInt(key, value.toInt().coerceIn(0, 2))
                "preset" -> if (value is Number) editor.putInt(key, value.toInt().coerceIn(0, 5))
                "bass", "compressor" -> if (value is Number) editor.putFloat(key, value.toFloat().coerceIn(0f, 1f))
                else -> if (value is Number) editor.putFloat(key, value.toFloat().coerceIn(-12f, 12f))
            }
        }
        if (keys === playbackKeys) {
            json.keys().forEach { key ->
                val value = json.opt(key)
                if (key.startsWith(UsbOutputPreferences.PREFIX) && key.length <= 512 && value is Boolean) {
                    editor.putBoolean(key, value)
                }
            }
        }
        editor.apply()
    }
}
