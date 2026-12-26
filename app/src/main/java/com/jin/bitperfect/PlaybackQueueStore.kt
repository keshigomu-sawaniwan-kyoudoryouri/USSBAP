package com.jin.bitperfect

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import android.util.AtomicFile
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import java.io.File

/** The service owns the last queue. This file is private to the app, never imported from a backup. */
@OptIn(UnstableApi::class)
internal class PlaybackQueueStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "playback-queue.bin"))

    data class Snapshot(val items: List<MediaItem>, val index: Int, val positionMs: Long)

    fun load(): Snapshot? = runCatching {
        val bytes = file.readFully()
        require(bytes.size <= 8 * 1024 * 1024)
        val parcel = Parcel.obtain()
        try {
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            val data = parcel.readBundle(javaClass.classLoader) ?: return null
            @Suppress("DEPRECATION")
            val rows = data.getParcelableArrayList<Bundle>("items").orEmpty()
            if (rows.isEmpty()) return null
            val items = rows.mapNotNull { row ->
                val uri = row.getString("uri")?.let(Uri::parse) ?: return@mapNotNull null
                if (uri.scheme !in setOf("file", "content", "slm", "ytstream")) return@mapNotNull null
                MediaItem.Builder().setUri(uri)
                    .setMediaId(row.getString("id").orEmpty())
                    .setMediaMetadata(row.getBundle("metadata")?.let(MediaMetadata::fromBundle) ?: MediaMetadata.EMPTY)
                    .build()
            }
            if (items.size != rows.size) return null
            Snapshot(items, data.getInt("index").coerceIn(items.indices), data.getLong("position").coerceAtLeast(0))
        } finally {
            parcel.recycle()
        }
    }.getOrNull()

    fun save(snapshot: Snapshot) {
        runCatching {
            val rows = ArrayList<Bundle>()
            for (item in snapshot.items) {
                val uri = item.localConfiguration?.uri ?: return
                rows.add(Bundle().apply {
                    putString("uri", uri.toString())
                    putString("id", item.mediaId)
                    putBundle("metadata", item.mediaMetadata.toBundle())
                })
            }
            val data = Bundle().apply {
                putParcelableArrayList("items", rows)
                putInt("index", snapshot.index)
                putLong("position", snapshot.positionMs)
            }
            val parcel = Parcel.obtain()
            val bytes = try {
                parcel.writeBundle(data)
                parcel.marshall()
            } finally {
                parcel.recycle()
            }
            require(bytes.size <= 8 * 1024 * 1024)
            val out = file.startWrite()
            try {
                out.write(bytes)
                file.finishWrite(out)
            } catch (failure: Exception) {
                file.failWrite(out)
                throw failure
            }
        }.onFailure { AppLogger.w("PLAYBACK_QUEUE", "Could not save playback queue", it) }
    }
}
