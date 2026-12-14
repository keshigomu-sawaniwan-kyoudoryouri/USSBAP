// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
// Two-layer recommendation engine.
//  Layer 1 (default, no login): expand local-history seeds into YT Music
//  radios (RDAMVM) and curate the pool.
//  Layer 2 (opt-in, login): InnerTube browse(FEmusic_home) personalized feed.
// Stream URL resolution is NOT done here - videoId/title/artist/thumbnail
// lists only; playback keeps going through YtStreamHelper (yt-dlp).
package com.jin.bitperfect.recommend

import android.content.Context
import com.jin.bitperfect.SearchRecommendationStore
import com.jin.bitperfect.innertube.YouTube
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A recommended track, expressed only in YouTube Music terms. */
data class RecTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSeconds: Int,
)

object RecommendationEngine {

    /** Max tracks per single artist inside one generated list (SMusic rule). */
    private const val MAX_PER_ARTIST = 3

    /** Video ids returned by the previous run of each mode, so "reload" prefers unheard picks. */
    private val lastIdsByMode = mutableMapOf<String, Set<String>>()

    /**
     * Final curation for a run: shuffle the pool, put tracks the user has not
     * seen in the previous run of this mode first, dedupe, cap artist
     * concentration, and remember the picks for the next reload.
     */
    private fun pickFresh(pool: List<RecTrack>, modeKey: String, count: Int): List<RecTrack> {
        val exclude = lastIdsByMode[modeKey].orEmpty()
        val fresh = pool.filter { it.videoId !in exclude }
        val carryover = pool.filter { it.videoId in exclude }
        val picked = precheck((fresh + carryover).distinctBy { it.videoId }.shuffled()).take(count)
        lastIdsByMode[modeKey] = picked.map { it.videoId }.toSet()
        return picked
    }

    /** Radio items with a random half kept, so repeated runs vary. */
    private suspend fun radioSample(songVideoId: String): List<RecTrack> {
        val items = radio(songVideoId)
        return items.shuffled().take(maxOf(1, items.size / 2)).map(::toRecTrack)
    }

    fun precheck(tracks: List<RecTrack>): List<RecTrack> {
        val seen = mutableSetOf<String>()
        val artistCount = mutableMapOf<String, Int>()
        val result = mutableListOf<RecTrack>()
        for (track in tracks) {
            if (track.videoId.isBlank() || !seen.add(track.videoId)) continue
            val primaryArtist = track.artist.lowercase().trim().ifBlank { "unknown" }
            val count = artistCount.getOrDefault(primaryArtist, 0)
            if (count < MAX_PER_ARTIST) {
                artistCount[primaryArtist] = count + 1
                result.add(track)
            }
        }
        return result
    }

    fun toRecTrack(song: SongItem): RecTrack = RecTrack(
        videoId = song.id,
        title = song.title,
        artist = song.artists.firstOrNull()?.name ?: song.artists.joinToString(", ") { it.name },
        thumbnailUrl = song.thumbnail,
        durationSeconds = song.duration ?: 0,
    )

    /** Expand one videoId into its YT Music radio (RDAMVM playlist). */
    private suspend fun radio(songVideoId: String): List<SongItem> =
        YouTube.next(WatchEndpoint(videoId = songVideoId, playlistId = radioPlaylistId(songVideoId)))
            .getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()

    /** Radio playlist id for a seed video (exposed for unit tests). */
    internal fun radioPlaylistId(videoId: String): String = "RDAMVM$videoId"

    /**
     * My Mix: shuffle the seed pool, expand up to 5 seeds into radios,
     * deduplicate + cap artist concentration, return up to [count] tracks.
     */
    suspend fun generateMyMix(
        context: Context,
        count: Int,
        onProgress: (String) -> Unit,
    ): List<RecTrack> = withContext(Dispatchers.IO) {
        onProgress("再生履歴からシードを選んでいます…")
        val history = RecommendationSeeds.historySeeds(context, limit = 30)
        val library = RecommendationSeeds.librarySeeds(context, maxResolve = 8, onProgress = onProgress)
        // Shuffle + wider sample so each reload expands different radios.
        val candidateSeeds = (history + library).shuffled().take(8)
        if (candidateSeeds.isEmpty()) {
            // No usable local data: fall back to a generic song search.
            onProgress("履歴がないので人気曲から探しています…")
            val search = YouTube.search("trending hits", YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val fallback = search?.items?.filterIsInstance<SongItem>()?.take(5)?.map(::toRecTrack).orEmpty()
            return@withContext pickFresh(fallback, "myMix", count)
        }

        val pool = mutableListOf<RecTrack>()
        for (seed in candidateSeeds) {
            if (pool.size >= count + 30) break
            onProgress("「${seed.title}」のラジオを展開中…")
            pool.addAll(radioSample(seed.videoId))
        }
        if (pool.isEmpty()) {
            // Radios came back empty; use the seeds themselves.
            val fallback = candidateSeeds.map { RecTrack(it.videoId, it.title, it.artist, "", 0) }
            return@withContext pickFresh(fallback, "myMix", count)
        }
        pickFresh(pool, "myMix", count)
    }

    /** Song radio for one explicit seed (or a resolved history/local track). */
    suspend fun generateSongRadio(
        context: Context,
        seedVideoId: String?,
        count: Int,
        onProgress: (String) -> Unit,
    ): List<RecTrack> = withContext(Dispatchers.IO) {
        var videoId = seedVideoId
        if (videoId.isNullOrBlank()) {
            val seed = RecommendationSeeds.historySeeds(context, limit = 5).firstOrNull()
                ?: RecommendationSeeds.librarySeeds(context, maxResolve = 3, onProgress = onProgress).firstOrNull()
                ?: throw IllegalStateException("ラジオのシードになる曲が見つかりません")
            videoId = seed.videoId
        }
        onProgress("この曲のラジオを構築しています…")
        val items = radio(videoId).map(::toRecTrack)
        pickFresh(items, "songRadio", count)
    }

    /** Fresh discoveries: radios seeded from generic searches, history excluded. */
    suspend fun generateNeverHeard(
        context: Context,
        count: Int,
        onProgress: (String) -> Unit,
    ): List<RecTrack> = withContext(Dispatchers.IO) {
        onProgress("再生済みの曲を除外リストにしています…")
        val excluded = RecommendationSeeds.historySeeds(context, limit = 200).map { it.videoId }.toSet() +
            RecommendationSeeds.dislikedVideoIds(context)

        onProgress("新曲を探しています…")
        val candidateSeeds = YouTube.search("fresh discoveries songs", YouTube.SearchFilter.FILTER_SONG)
            .getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()

        val pool = mutableListOf<RecTrack>()
        for (seed in candidateSeeds.shuffled().take(4)) {
            if (pool.size >= count + 20) break
            onProgress("「${seed.title}」から新曲を開拓中…")
            for (song in radio(seed.id)) {
                if (song.id !in excluded) pool.add(toRecTrack(song))
            }
        }
        pickFresh(pool, "neverHeard", count)
    }

    /** Curated picks for a genre tag, expanded with a radio for depth. */
    suspend fun generateFromTag(
        tag: String,
        count: Int,
        onProgress: (String) -> Unit,
    ): List<RecTrack> = withContext(Dispatchers.IO) {
        onProgress("「$tag」のベストを集めています…")
        val pool = mutableListOf<RecTrack>()
        YouTube.search("$tag songs mix", YouTube.SearchFilter.FILTER_SONG).getOrNull()
            ?.items?.filterIsInstance<SongItem>()?.map(::toRecTrack)?.let { pool.addAll(it) }
        if (pool.isNotEmpty() && pool.size < count) {
            val seed = pool.first()
            onProgress("「$tag」のラジオを展開中…")
            pool.addAll(radio(seed.videoId).map(::toRecTrack))
        }
        precheck(pool.shuffled()).let { all -> pickFresh(all, "tag:$tag", count) }
    }

    /**
     * Layer 2: the personalized home feed. Only runs account-enabled requests
     * when [useAccount] is true AND cookies exist; otherwise it falls back to
     * layer 1 and reports why through [onProgress].
     *
     * @return generated tracks, or an empty list if even the fallback failed.
     */
    suspend fun generatePersonalized(
        context: Context,
        count: Int,
        useAccount: Boolean,
        onProgress: (String) -> Unit,
    ): List<RecTrack> = withContext(Dispatchers.IO) {
        val loggedIn = com.jin.bitperfect.YtStreamHelper.hasCookies()
        if (!useAccount || !loggedIn) {
            onProgress(if (useAccount) "YouTube未ログインなので端末履歴ベースで生成します…" else "アカウント利用がOFFなので端末履歴ベースで生成します…")
            return@withContext generateMyMix(context, count, onProgress)
        }

        onProgress("YouTubeのおすすめフィードを取得中…")
        try {
            YouTube.useLoginForBrowse = true
            val home = YouTube.home(maxContinuations = 2).getOrNull()
            val pool = home?.sections.orEmpty()
                .flatMap { it.items }
                .filterIsInstance<SongItem>()
                .map(::toRecTrack)
            if (pool.isEmpty()) {
                onProgress("フィードから曲を抽出できず、端末履歴ベースに切り替えます…")
                generateMyMix(context, count, onProgress)
            } else {
                pickFresh(pool, "personalized", count)
            }
        } catch (e: Exception) {
            onProgress("フィード取得に失敗(${e.message ?: "network"})、端末履歴ベースに切り替えます…")
            generateMyMix(context, count, onProgress)
        } finally {
            YouTube.useLoginForBrowse = false
        }
    }

    /** Video ids the user disliked; the UI can use these to filter results. */
    fun isDisliked(context: Context, videoId: String): Boolean =
        SearchRecommendationStore.isDisliked(context, "https://www.youtube.com/watch?v=$videoId")
}
