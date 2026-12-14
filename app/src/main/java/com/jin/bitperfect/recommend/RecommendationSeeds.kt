// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
// Seed providers that turn USSBAP's local data (stream history, library,
// preference model) into YouTube Music seeds for the recommendation engine.
package com.jin.bitperfect.recommend

import android.content.Context
import com.jin.bitperfect.LibraryDB
import com.jin.bitperfect.SearchRecommendationStore
import com.jin.bitperfect.StreamHistoryStore
import com.jin.bitperfect.YtMusicSearchHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** A YouTube Music seed track the radio generator can expand from. */
data class Seed(
    val videoId: String,
    val title: String,
    val artist: String,
)

object RecommendationSeeds {

    /**
     * Extract a videoId from a stored history URL. History entries are watch
     * URLs written by the app itself, so a `v=` parameter lookup is enough;
     * kept free of android.net.Uri so it can be unit-tested on the JVM.
     */
    internal fun seedVideoId(url: String): String? {
        val marker = url.indexOf("v=")
        if (marker < 0) return null
        val raw = url.substring(marker + 2)
        val candidate = raw.substringBefore('&').take(11)
        return candidate.takeIf { it.length == 11 && it.matches(Regex("[a-zA-Z0-9_-]{11}")) }
    }

    /** Video ids the user disliked and therefore never wants as a seed. */
    fun dislikedVideoIds(context: Context): Set<String> =
        StreamHistoryStore.load(context)
            .mapNotNull { entry ->
                val id = seedVideoId(entry.url)
                if (id != null && SearchRecommendationStore.isDisliked(context, entry.url)) id else null
            }
            .toSet()

    /**
     * Most recent stream-history seeds (newest first, dislike-filtered).
     * Local library items carry no videoId, so only watched URLs qualify.
     */
    fun historySeeds(context: Context, limit: Int = 30): List<Seed> {
        val disliked = dislikedVideoIds(context)
        val result = mutableListOf<Seed>()
        for (entry in StreamHistoryStore.load(context)) {
            if (result.size >= limit) break
            val videoId = seedVideoId(entry.url) ?: continue
            if (videoId in disliked) continue
            result.add(Seed(videoId, entry.title, entry.uploader))
        }
        return result
    }

    /**
     * Local library tracks are videoId-less; resolve up to [maxResolve] of them
     * through YT Music song search so they can act as radio seeds too.
     * Unresolvable tracks are skipped silently - a failed lookup must never
     * block a recommendation run.
     */
    suspend fun librarySeeds(
        context: Context,
        maxResolve: Int = 8,
        onProgress: (String) -> Unit = {},
    ): List<Seed> = withContext(Dispatchers.IO) {
        val disliked = dislikedVideoIds(context)
        val tracks = LibraryDB(context).loadAll()
            .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
            .shuffled()
            .take(maxResolve)
        val resolved = mutableListOf<Seed>()
        for (track in tracks) {
            onProgress("ローカル曲を照合中: ${track.title}")
            val seed = resolveLocalTrack(context, track.title, track.artist) ?: continue
            if (seed.videoId !in disliked) resolved.add(seed)
        }
        resolved
    }

    private suspend fun resolveLocalTrack(context: Context, title: String, artist: String): Seed? =
        suspendCancellableCoroutine { cont ->
            var done = false
            fun finish(seed: Seed?) {
                if (!done) {
                    done = true
                    cont.resume(seed)
                }
            }
            try {
                YtMusicSearchHelper.search(context, "$title $artist", onResults = { results ->
                    val hit = results.firstOrNull { it.url.substringAfter("v=").length == 11 }
                    finish(hit?.let { Seed(it.url.substringAfter("v="), title, artist) })
                }, onError = { _ -> finish(null) })
            } catch (_: Exception) {
                finish(null)
            }
        }
}
