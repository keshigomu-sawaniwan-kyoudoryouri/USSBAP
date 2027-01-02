package com.jin.bitperfect

import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata as ExoMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.google.common.util.concurrent.MoreExecutors
import ussbapkit.module.ArtworkCacheShared
import ussbapkit.module.LyricsResult
import ussbapkit.module.LyricsState
import ussbapkit.module.PlaylistImportRequest
import ussbapkit.module.PlaylistSummary
import ussbapkit.module.DownloadInfo
import ussbapkit.module.PlayerBridge
import ussbapkit.module.PlayerModel
import ussbapkit.module.StreamQuality
import ussbapkit.module.Track
import ussbapkit.module.YouTubePlaylist
import ussbapkit.module.YouTubeVideo
import ussbapkit.module.registerPlayerBridge
import com.jin.bitperfect.innertube.YouTube
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.recommend.RecommendationEngine
import com.jin.bitperfect.recommend.RecTrack
import com.jin.bitperfect.recommend.RecommendationSeeds
import ussbapkit.module.AccountMix
import ussbapkit.module.YouTubeAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Kotlin-side [PlayerBridge] implementation. It adapts the transpiled SwiftUI
 * UI (USSBAPKit) to the existing Android playback engine: MediaController →
 * AudioPlaybackService, LibraryDB, PlaylistStore, YtStreamHelper,
 * YtSearchHelper, SecureDownloadManager and LyricsFetcher.
 * The playback service owns the direct USB audio stream.
 */
class USSBAPPlayerBridge private constructor(private val context: Context) : PlayerBridge() {

    companion object {
        @Volatile private var instance: USSBAPPlayerBridge? = null

        fun get(context: Context): USSBAPPlayerBridge =
            instance ?: synchronized(this) {
                instance ?: USSBAPPlayerBridge(context.applicationContext).also { instance = it }
            }

        /** Set by MainActivity to open the SAF folder picker for 音乐を追加. */
        @Volatile var folderPickerHandler: (() -> Unit)? = null
        var checkUpdatesHandler: (() -> Unit)? = null
        var exportBackupHandler: (() -> Unit)? = null
        var importBackupHandler: (() -> Unit)? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newCachedThreadPool { r -> Thread(r, "USSBAPBridge").apply { isDaemon = true } }

    /** Pre-downloaded stream artwork lives here; the deck loads it synchronously. */
    private val artDir: java.io.File by lazy {
        java.io.File(context.filesDir, "artwork-v2").apply { mkdirs() }
    }

    /** Cache key for an http thumbnail: the videoId when parseable, else a stable URL hash. */
    private fun httpThumbKey(thumb: Uri): String {
        val vid = thumb.path?.let { p -> Regex("/vi/([\\w-]{11})/").find(p)?.groupValues?.get(1) }
        return vid ?: Integer.toHexString(thumb.toString().hashCode())
    }

    private val artworkExecutor = Executors.newFixedThreadPool(3)
    private val artworkInFlight = ConcurrentHashMap.newKeySet<String>()

    private fun artworkFile(key: String, quality: String = artworkQuality()) =
        java.io.File(artDir, "$key-$quality.jpg")

    fun cachedArtworkUri(videoId: String): Uri? {
        if (videoId.isBlank()) return null
        val file = artworkFile(videoId)
        return file.takeIf { it.exists() && it.length() > 512L }?.let { Uri.fromFile(it) }
    }

    /** Fetch artwork to local storage; http URLs cannot be decoded on the main thread. */
    fun prefetchArtwork(videoId: String, url: String?) {
        if (!videoId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) return
        val quality = artworkQuality()
        val target = artworkFile(videoId, quality)
        if (target.isFile || !artworkInFlight.add(target.name)) return
        val supplied = url?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val canonical = videoId.length == 11
        val ytThumbnail = canonical && (supplied == null || Uri.parse(supplied).host?.endsWith(".ytimg.com") == true)
        val urls = if (ytThumbnail) {
            val variants = when (quality) {
                "low" -> listOf("mqdefault", "hqdefault")
                "standard" -> listOf("hqdefault", "mqdefault")
                else -> listOf("maxresdefault", "sddefault", "hqdefault")
            }
            variants.map { "https://i.ytimg.com/vi/$videoId/$it.jpg" } + listOfNotNull(supplied)
        } else listOfNotNull(supplied)
        artworkExecutor.execute {
            try {
                for (source in urls.distinct()) {
                    val bytes = runCatching {
                        val connection = java.net.URL(source).openConnection().apply {
                            connectTimeout = 4_000
                            readTimeout = 5_000
                        }
                        connection.getInputStream().use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (output.size() <= 8 * 1024 * 1024) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                    }.getOrNull() ?: continue
                    if (bytes.size !in 513..(8 * 1024 * 1024)) continue
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val minimum = if (source.endsWith("/maxresdefault.jpg")) 720 else 1
                    if (bounds.outWidth < minimum || bounds.outHeight < 1) continue
                    val temp = java.io.File.createTempFile("thumbnail-", ".tmp", artDir)
                    try {
                        temp.writeBytes(bytes)
                        if (temp.renameTo(target)) break
                    } finally {
                        temp.delete()
                    }
                }
            } catch (failure: Exception) {
                AppLogger.w("BRIDGE", "Artwork prefetch failed for $videoId", failure)
            } finally {
                artworkInFlight.remove(target.name)
            }
        }
    }
    private val trackIndex = ConcurrentHashMap<String, MusicItem>()
    private val db by lazy { LibraryDB(context) }

    /** In-memory mirror of PlaylistStore for the UI. */
    private val playlists = mutableListOf<Playlist>()
    private var currentContextSongs: List<MusicItem> = emptyList()

    private val LOCAL_AUDIO_EXTENSIONS = listOf(".flac", ".wav", ".aac", ".m4a", ".mp3", ".dsf", ".dff", ".dsdiff")
    private val DSD_EXTENSIONS = setOf("dsf", "dff", "dsdiff")
    private val localCodecCache = ConcurrentHashMap<String, String>()

    private var controller: MediaController? = null
    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var positionTicker: Runnable? = null

    /** Artwork source URI for a UI track (album art or YT thumbnail). */
    /** The track's playable content URI for local files (artwork extraction). */
    fun localContentUri(forTrack: Track): Uri? {
        val item = itemFor(forTrack) ?: return null
        if (item.format == "YT_STREAM") return null
        val scheme = item.contentUri.scheme ?: return null
        return if (scheme == "content" || scheme == "file") item.contentUri else null
    }

    fun artworkUri(forTrack: Track): Uri? {
        val item = itemFor(forTrack)
        if (item != null) {
            // Prefer the pre-downloaded artwork; plain http URIs cannot be
            // decoded on the main thread (NetworkOnMainThreadException).
            // This applies to secure downloads too: their stored thumbnail is
            // a YouTube CDN URL, which the notification can fetch but the
            // in-app artwork cache cannot decode synchronously.
            val thumb = item.albumArtUri
            val thumbIsHttp = thumb != null && (thumb.scheme == "http" || thumb.scheme == "https")
            val videoId = item.videoIdOrNull()
                ?: thumb?.takeIf { thumbIsHttp }?.let { httpThumbKey(it) }
            if (item.format == "YT_STREAM" || item.format == "SECURE_AUDIO" || item.format == "SECURE_VIDEO") {
                videoId?.let { videoId2 -> cachedArtworkUri(videoId2)?.let { return it } }
            }
            if (thumb != null && thumbIsHttp) {
                videoId?.let { videoId2 -> prefetchArtwork(videoId2, thumb.toString()) }
                // Wait for the prefetch instead of handing out an http URI the
                // UI cannot decode; the next composition picks up the file.
                return null
            }
            if (thumb != null) return thumb
            // YouTube stream results without a thumbnail still have the
            // standard CDN artwork; without this the deck shows only the
            // placeholder gradient.
            return if (item.format == "YT_STREAM") item.videoIdOrNull()
                ?.takeIf { it.length == 11 }
                ?.let { prefetchArtwork(it, null); cachedArtworkUri(it) }
            else null
        }
        if (item == null && forTrack.isDownloaded) {
            SecureDownloadManager.list(context).firstOrNull {
                "m${"secure-download://${it.id}".toUri().toString().hashCode()}" == forTrack.id
            }?.let { entry ->
                val thumb = entry.thumbnail.takeIf { t -> t.isNotEmpty() } ?: return null
                val key = httpThumbKey(thumb.toUri())
                cachedArtworkUri(key)?.let { return it }
                prefetchArtwork(key, thumb)
                return null
            }
        }
        return null
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    /** Bind to [AudioPlaybackService] through a [MediaController]. */
    fun attach(activity: Context, onConnected: () -> Unit) {
        if (controller != null) {
            onConnected()
            return
        }
        val token = SessionToken(activity, android.content.ComponentName(activity, AudioPlaybackService::class.java))
        val future = MediaController.Builder(activity, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(playerListener)
                startTicker()
                refreshQueuedSources()
                pushOutputInfo()
                pushUSBPreference()
                pushPlayerState(force = true)
                onConnected()
            } catch (t: Throwable) {
                AppLogger.w("BRIDGE", "MediaController connect failed", t)
            }
        }, MoreExecutors.directExecutor())
    }

    fun detach() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller?.removeListener(playerListener)
        controller = null
        stopTicker()
    }

    fun onFolderPicked(treeUri: Uri?) {
        if (treeUri == null) return
        // Persist the grant across reboots/process restarts (the ephemeral
        // grant dies as soon as the picker result is consumed).
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            AppLogger.w("BRIDGE", "takePersistableUriPermission failed", e)
        }
        scanFolder(treeUri)
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startRelatedWhenPlaying()
            pushPlayerState()
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            pushPlayerState(force = true)
            mainHandler.post { pushOutputInfo() }
        }
        override fun onPlaybackStateChanged(playbackState: Int) {
            pushPlayerState()
            if (playbackState == Player.STATE_ENDED) enqueueRelatedAtEnd()
        }
        override fun onEvents(player: Player, events: Player.Events) { pushPlayerState() }
    }

    private fun startTicker() {
        if (positionTicker != null) return
        val runnable = object : Runnable {
            override fun run() {
                startRelatedWhenPlaying()
                pushPlayerState()
                mainHandler.postDelayed(this, 500)
            }
        }
        positionTicker = runnable
        mainHandler.postDelayed(runnable, 500)
    }

    private fun stopTicker() {
        positionTicker?.let { mainHandler.removeCallbacks(it) }
        positionTicker = null
    }

    // ------------------------------------------------------------------
    // Track / MusicItem mapping
    // ------------------------------------------------------------------

    private fun register(item: MusicItem): Track {
        val track = toTrack(item)
        trackIndex[track.id] = item
        return track
    }

    private fun toTrack(item: MusicItem): Track {
        val isYt = item.format == "YT_STREAM"
        val videoId = item.videoIdOrNull() ?: ""
        val id = if (isYt && videoId.isNotEmpty()) "yt:$videoId" else "m${item.contentUri.toString().hashCode()}"
        val format = item.format.ifBlank {
            item.contentUri.lastPathSegment?.substringAfterLast('.', "")?.uppercase().orEmpty().ifEmpty { "AUDIO" }
        }
        return Track(
            id = id,
            title = item.title,
            artist = item.artist,
            album = item.album,
            format = if (isYt) "YT" else format,
            bitDepth = specOverrides[id]?.bitDepth ?: 0,
            sampleRate = specOverrides[id]?.sampleRate ?: 0.0,
            bitrate = specOverrides[id]?.bitrate ?: 0,
            duration = item.duration / 1000.0,
            trackNumber = item.trackNumber,
            artworkData = null,
            isDownloaded = item.format.startsWith("SECURE_", ignoreCase = true),
            isStreaming = isYt
        )
    }

    // ------------------------------------------------------------------
    // Track format specs (sample rate / bit depth / bitrate). Probed from
    // the file off the UI thread; UNKNOWN on the SIGNAL DECK was caused by
    // this never being wired to the UI.
    // ------------------------------------------------------------------

    private data class TrackSpec(val bitDepth: Int = 0, val sampleRate: Double = 0.0, val bitrate: Int = 0)

    private val specOverrides = ConcurrentHashMap<String, TrackSpec>()

    private fun trackIdFor(item: MusicItem): String {
        val videoId = item.videoIdOrNull() ?: ""
        return if (videoId.isNotEmpty() && item.format == "YT_STREAM") "yt:$videoId" else "m${item.contentUri.toString().hashCode()}"
    }

    /** Probe format specs off the UI thread and refresh the Track in the UI. */
    private fun probeTrackSpec(item: MusicItem) {
        if (item.format == "YT_STREAM") return
        val id = trackIdFor(item)
        val existing = specOverrides[id]
        if (existing != null && existing.sampleRate > 0) return
        val scheme = item.contentUri.scheme ?: ""
        if (scheme != "content" && scheme != "file") return
        var depth = 0
        var rate = 0.0
        try {
            val extractor = android.media.MediaExtractor()
            extractor.setDataSource(context, item.contentUri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                    rate = fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE).toDouble()
                    if (fmt.containsKey("bits-per-sample")) depth = fmt.getInteger("bits-per-sample")
                    break
                }
            }
            extractor.release()
        } catch (_: Throwable) {}
        var kbps = 0
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, item.contentUri)
            val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toDoubleOrNull() ?: 0.0
            kbps = (br / 1000).toInt()
            retriever.release()
        } catch (_: Throwable) {}
        if (rate <= 0 && kbps <= 0) return
        specOverrides[id] = TrackSpec(depth, rate, kbps)
        val track = register(item)
        mainHandler.post { PlayerModel.shared.didUpdateTrackSpec(track) }
    }

    /** Probe every local file, one at a time, after the library loads. */
    private fun probeAllTrackSpecs() {
        bgExecutor.execute {
            try {
                db.loadAll().forEach { probeTrackSpec(it) }
            } catch (t: Throwable) {
                AppLogger.w("BRIDGE", "spec probe failed", t)
            }
        }
    }

    private fun MusicItem.videoIdOrNull(): String? {
        if (format != "YT_STREAM") return null
        return contentUri.getQueryParameter("v")
            ?: Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(contentUri.toString())?.groupValues?.get(1)
            ?: Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(contentUri.toString())?.groupValues?.get(1)
            ?: contentUri.lastPathSegment?.takeIf { it.length == 11 }
    }

    private fun itemFor(track: Track): MusicItem? {
        trackIndex[track.id]?.let { return it }
        if (track.isStreaming) {
            val videoId = track.videoID ?: return null
            val item = MusicItem(
                id = videoId.hashCode().toLong(),
                title = track.title,
                artist = track.artist,
                album = track.album,
                trackNumber = 0,
                duration = (track.duration * 1000).toLong(),
                contentUri = "https://www.youtube.com/watch?v=$videoId".toUri(),
                albumArtUri = null,
                format = "YT_STREAM"
            )
            trackIndex[track.id] = item
            return item
        }
        // Secure downloads can be resolved from their store.
        if (track.isDownloaded) {
            SecureDownloadManager.list(context).firstOrNull { "m${"secure-download://${it.id}".toUri().toString().hashCode()}" == track.id }?.let { entry ->
                val item = downloadedMusicItem(entry)
                trackIndex[track.id] = item
                return item
            }
        }
        return null
    }

    private fun downloadedMusicItem(entry: SecureDownloadManager.Entry): MusicItem {
        val mb = entry.bytes / 1048576.0
        return MusicItem(
            id = entry.id.hashCode().toLong(),
            title = entry.title,
            artist = "${entry.artist} · ${if (entry.video) "VIDEO" else "AUDIO"} · ${"%.1f".format(mb)} MB",
            album = "ダウンロード",
            trackNumber = 0,
            duration = entry.durationSeconds * 1000L,
            contentUri = "secure-download://${entry.id}".toUri(),
            albumArtUri = entry.thumbnail.takeIf { it.isNotEmpty() }?.toUri(),
            format = if (entry.video) "SECURE_VIDEO" else "SECURE_AUDIO"
        )
    }

    private fun downloadedTrack(entry: SecureDownloadManager.Entry): Track {
        val item = downloadedMusicItem(entry)
        return register(item)
    }

    // ------------------------------------------------------------------
    // Library
    // ------------------------------------------------------------------

    override fun loadSmartPlaylist(rule: String) {
        bgExecutor.execute {
            val local = runCatching { db.loadAll() }.getOrDefault(emptyList())
            val downloads = SecureDownloadManager.list(context).map { downloadedMusicItem(it) }
            val prefs = context.getSharedPreferences("play_counts", Context.MODE_PRIVATE)
            fun key(item: MusicItem): String {
                val uri = item.contentUri
                return if (uri.scheme == "secure-download") "slm://${uri.host ?: uri.lastPathSegment}" else uri.toString()
            }
            fun count(item: MusicItem) = prefs.getInt("count:${key(item)}", 0)
            val selected = when (rule) {
                "lossless" -> local.filter { it.format.equals("flac", true) }
                "unheard" -> (local + downloads).filter { count(it) == 0 }
                "favoriteDownloads" -> downloads.filter { count(it) > 0 }.sortedByDescending(::count)
                "recent", "today", "yesterday" -> {
                    val today = java.time.LocalDate.now()
                    val date = if (rule == "yesterday") today.minusDays(1) else today
                    val zone = java.time.ZoneId.systemDefault()
                    val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
                    val until = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    (local + downloads).filter {
                        val last = prefs.getLong("last:${key(it)}", 0)
                        if (rule == "recent") last > 0 else last in from until until
                    }.sortedByDescending { prefs.getLong("last:${key(it)}", 0) }
                }
                else -> emptyList()
            }
            val tracks = selected.distinctBy { it.contentUri }.map(::register)
            mainHandler.post { PlayerModel.shared.didLoadSmartPlaylist(rule, skip.lib.Array(tracks)) }
        }
    }

    @Volatile private var localPlaybackItems = emptyMap<String, List<MusicItem>>()
    @Volatile private var localDownloadsByVideo = emptyMap<String, SecureDownloadManager.Entry>()

    private fun indexLocalPlayback(local: List<MusicItem>, entries: List<SecureDownloadManager.Entry>) {
        localPlaybackItems = local.groupBy { matchAudioTitle(it.title) }.filterKeys { it.isNotBlank() }
        localDownloadsByVideo = entries
            .sortedWith(compareBy<SecureDownloadManager.Entry> { it.video }.thenBy { it.quality })
            .filter { java.io.File(context.filesDir, "protected_media/${it.id}.slm").isFile }
            .groupBy { YtUrlParser.parse(it.sourceUrl).videoId }
            .mapValues { it.value.first() }
    }

    override fun reloadLibrary() {
        bgExecutor.execute {
            val local = try { db.loadAll() } catch (t: Throwable) { AppLogger.w("BRIDGE", "library load failed", t); emptyList() }
            val entries = SecureDownloadManager.list(context)
            indexLocalPlayback(local, entries)
            val downloads = entries.map { downloadedTrack(it) }
            val tracks = local.map { register(it) } + downloads
            mainHandler.post {
                PlayerModel.shared.didLoadLibrary(skip.lib.Array(tracks))
                refreshQueuedSources()
            }
        }
    }

    override fun reloadRecent() {
        bgExecutor.execute {
            val entries = StreamHistoryStore.load(context).take(24)
            val tracks = entries.map { entry ->
                val videoId = YtUrlParser.parse(entry.url).videoId.ifEmpty { entry.url.substringAfter("v=").take(11) }
                prefetchArtwork(videoId, entry.thumbnailUrl)
                register(
                    MusicItem(
                        id = videoId.hashCode().toLong(),
                        title = entry.title,
                        artist = entry.uploader,
                        album = "YouTube",
                        trackNumber = 0,
                        duration = 0L,
                        contentUri = entry.url.toUri(),
                        albumArtUri = entry.thumbnailUrl.takeIf { it.isNotEmpty() }?.toUri(),
                        format = "YT_STREAM"
                    )
                )
            }
            mainHandler.post { PlayerModel.shared.didLoadRecent(tracks.let { skip.lib.Array(it) }) }
        }
    }

    override fun reloadPlaylists() {
        bgExecutor.execute {
            synchronized(playlists) {
                playlists.clear()
                playlists.addAll(PlaylistStore.load(context))
            }
            mainHandler.post { pushPlaylists() }
        }
    }

    fun restoreBackup(uri: Uri): Int = synchronized(playlists) {
        val count = AppBackup.readAndMerge(context, uri)
        playlists.clear()
        playlists.addAll(PlaylistStore.load(context))
        count
    }

    override fun resumeAlbum(tracks: skip.lib.Array<Track>) {
        val c = controller ?: return
        val items = tracks.mapNotNull(::itemFor)
        val album = items.firstOrNull()?.album?.takeIf { it.isNotBlank() } ?: return
        val prefs = context.getSharedPreferences("album_resume", Context.MODE_PRIVATE)
        val uri = prefs.getString("uri:$album", null)
        val index = items.indexOfFirst { it.contentUri.toString() == uri }
        if (index < 0) {
            toast("このアルバムの途中位置はまだありません")
            return
        }
        val position = prefs.getLong("position:$album", 0L)
        currentContextSongs = items
        c.setMediaItems(items.map(::buildMediaItem), index, position)
        c.prepare()
        c.shuffleModeEnabled = false
        c.play()
    }

    override fun pinPlaylist(id: String, name: String) {
        val shortcuts = context.getSystemService(android.content.pm.ShortcutManager::class.java)
        if (shortcuts?.isRequestPinShortcutSupported != true) {
            toast("このホームアプリはショートカットの追加に対応していません")
            return
        }
        val prefs = context.getSharedPreferences("playlist_shortcuts", Context.MODE_PRIVATE)
        val token = prefs.getString(id, null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString(id, it).apply()
        }
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_PLAY_PLAYLIST)
            .putExtra(MainActivity.EXTRA_PLAYLIST_ID, id)
            .putExtra(MainActivity.EXTRA_SHORTCUT_TOKEN, token)
        val label = name.ifBlank { "プレイリスト" }
        val shortcut = android.content.pm.ShortcutInfo.Builder(context, "playlist-$id")
            .setShortLabel(label.take(24)).setLongLabel(label.take(80)).setIntent(intent).build()
        runCatching { shortcuts.requestPinShortcut(shortcut, null) }.onFailure {
            toast("ホーム画面に追加できませんでした")
        }
    }

    fun playPinnedPlaylist(id: String) {
        bgExecutor.execute {
            val items = PlaylistStore.load(context).firstOrNull { it.id.toString() == id }?.songs.orEmpty()
            val tracks = items.map(::register)
            mainHandler.post {
                if (tracks.isEmpty()) toast("プレイリストが空か、削除されています")
                else play(skip.lib.Array(tracks), 0)
            }
        }
    }

    override fun saveSmartSnapshot(name: String, tracks: skip.lib.Array<Track>) {
        bgExecutor.execute {
            val songs = tracks.mapNotNull(::itemFor).distinctBy { it.contentUri }
            if (songs.isEmpty()) return@execute
            synchronized(playlists) {
                var id = System.currentTimeMillis()
                while (playlists.any { it.id == id }) id++
                playlists.add(Playlist(id, name, songs.toMutableList()))
                savePlaylists()
            }
            mainHandler.post { pushPlaylists(); toast("「$name」を保存しました") }
        }
    }

    override fun editPlaylistTracks(tracks: skip.lib.Array<Track>, sourceID: String, targetID: String?, move: Boolean) {
        bgExecutor.execute {
            val uris = tracks.mapNotNull { itemFor(it)?.contentUri }.toSet()
            val changed = synchronized(playlists) {
                val source = playlists.firstOrNull { it.id.toString() == sourceID } ?: return@synchronized false
                val target = targetID?.let { id -> playlists.firstOrNull { it.id.toString() == id } }
                if (targetID != null && (target == null || target == source)) return@synchronized false
                val selected = source.songs.filter { it.contentUri in uris }.distinctBy { it.contentUri }
                if (selected.isEmpty()) return@synchronized false
                if (target != null) {
                    val existing = target.songs.map { it.contentUri }.toSet()
                    target.songs.addAll(selected.filter { it.contentUri !in existing })
                }
                if (move) source.songs.removeAll { it.contentUri in uris }
                savePlaylists()
                true
            }
            mainHandler.post {
                pushPlaylists()
                toast(if (changed) "プレイリストを更新しました" else "選択した曲を変更できませんでした")
            }
        }
    }

    override fun requestAddMusic() {
        mainHandler.post { folderPickerHandler?.invoke() }
    }

    /** SAF folder scan, mirroring the previous MainActivity scan logic. */
    fun scanFolder(treeUri: Uri) {
        backgroundScan(treeUri)
    }

    fun rescanSavedFolder() {
        val savedUri = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getString("last_folder_uri", null)
        if (savedUri == null) {
            reloadLibrary()
            return
        }
        val uri = savedUri.toUri()
        if (context.contentResolver.persistedUriPermissions.any { it.uri == uri }) {
            backgroundScan(uri, diffOnly = true)
        } else reloadLibrary()
    }

    private fun backgroundScan(treeUri: Uri, diffOnly: Boolean = false) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putString("last_folder_uri", treeUri.toString()).apply()
        val resolver = context.contentResolver
        bgExecutor.execute {
            val foundUris = mutableSetOf<String>()
            val changed = mutableListOf<MusicItem>()
            var accessLost = false
            try {
                androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)?.let { root ->
                    walkForDiff(root, db, foundUris, changed)
                }
                if (foundUris.isEmpty()) {
                    // An empty listing is either an empty folder or a revoked
                    // SAF grant (DocumentFile swallows SecurityException and
                    // returns nothing). Probe one cached file before pruning,
                    // so a lost grant never wipes the library DB.
                    val probe = db.loadAll().firstOrNull()
                    if (probe != null) {
                        try {
                            context.contentResolver.openInputStream(probe.contentUri)?.close()
                        } catch (e: SecurityException) {
                            accessLost = true
                        }
                    }
                }
                if (!accessLost) {
                    val allCached = db.loadAll().map { it.contentUri.toString() }.toSet()
                    (allCached - foundUris).forEach { db.deleteFile(it) }
                }
            } catch (t: Throwable) {
                AppLogger.w("BRIDGE", "folder scan failed", t)
            }
            if (accessLost) {
                AppLogger.w("BRIDGE", "SAF grant lost; library cache kept")
            }
            val local = db.loadAll()
            val downloads = SecureDownloadManager.list(context)
            indexLocalPlayback(local, downloads)
            val tracks = local.map { register(it) } + downloads.map { downloadedTrack(it) }
            mainHandler.post {
                PlayerModel.shared.didLoadLibrary(skip.lib.Array(tracks))
                refreshQueuedSources()
                // The "import finished" dialog belongs to a user-initiated
                // import (or a scan that actually found changes); showing it
                // on every app launch is noise.
                if (accessLost) {
                    PlayerModel.shared.didReceiveImportMessage("音楽フォルダへのアクセス権が失効しました。「音楽を追加」からフォルダを再選択してください")
                } else if (!diffOnly || changed.isNotEmpty()) {
                    PlayerModel.shared.didReceiveImportMessage("ライブラリを読み込みました")
                }
            }
            // Warm the artwork disk cache off the main thread so list rows
            // never decode covers from FLAC files while scrolling.
            (ArtworkCacheShared as? com.jin.bitperfect.USSBAPArtworkCache)?.let { cache ->
                cache.prefetch(db.loadAll().take(160).map { it.contentUri })
            }
            // Secure downloads keep a CDN thumbnail; fetch it once so the
            // playback screen can decode it locally.
            SecureDownloadManager.list(context).forEach { entry ->
                val thumb = entry.thumbnail.takeIf { it.isNotEmpty() } ?: return@forEach
                val key = httpThumbKey(thumb.toUri())
                if (cachedArtworkUri(key) == null) prefetchArtwork(key, thumb)
            }
            // Fill in sample rate / bit depth / bitrate for every local file
            // so the SIGNAL DECK verdict turns from UNKNOWN into a real one.
            probeAllTrackSpecs()
        }
    }

    private fun walkForDiff(
        dir: androidx.documentfile.provider.DocumentFile,
        db: LibraryDB,
        foundUris: MutableSet<String>,
        changed: MutableList<MusicItem>
    ) {
        val resolver = context.contentResolver
        for (f in dir.listFiles()) {
            if (f.isDirectory) { walkForDiff(f, db, foundUris, changed); continue }
            val name = f.name ?: continue
            if (!LOCAL_AUDIO_EXTENSIONS.any { name.endsWith(it, true) }) continue
            val uriStr = f.uri.toString()
            foundUris.add(uriStr)
            val lastMod = f.lastModified()
            val fileSize = f.length()
            val cached = db.getCachedInfo(uriStr)
            if (cached != null && cached.first == lastMod && cached.second == fileSize) continue
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext in DSD_EXTENSIONS) {
                try {
                    val info = resolver.openFileDescriptor(f.uri, "r")?.use { pfd ->
                        java.io.FileInputStream(pfd.fileDescriptor).use { input ->
                            val size = input.channel.size().takeIf { it > 0L } ?: pfd.statSize
                            DsdParser.parse(input.channel, size)
                        }
                    }
                    val item = MusicItem(
                        f.uri.hashCode().toLong(), name.substringBeforeLast('.'), "Unknown",
                        f.parentFile?.name ?: "Unknown Album", 0, info?.durationMs ?: 0L, f.uri, null, ext
                    )
                    db.saveFile(item, lastMod, fileSize)
                    changed.add(item)
                } catch (_: Exception) {}
            } else {
                val r = MediaMetadataRetriever()
                try {
                    resolver.openFileDescriptor(f.uri, "r")?.use { pfd ->
                        r.setDataSource(pfd.fileDescriptor)
                        val title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: name
                        val artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Unknown"
                        val album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: f.parentFile?.name ?: "Unknown Album"
                        val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
                        val trackNum = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.split("/")?.get(0))?.toIntOrNull() ?: 0
                        val item = MusicItem(f.uri.hashCode().toLong(), title, artist, album, trackNum, duration, f.uri, null)
                        db.saveFile(item, lastMod, fileSize)
                        changed.add(item)
                    }
                } catch (_: Exception) {} finally { r.release() }
            }
        }
    }

    // ------------------------------------------------------------------
    // Playback actions
    // ------------------------------------------------------------------

    override fun select(track: Track, contextTracks: skip.lib.Array<Track>?, autoplay: Boolean) {
        selectInternal(track, contextTracks, autoplay)
    }

    override fun select(track: Track, autoplay: Boolean) {
        selectInternal(track, null, autoplay)
    }

    private fun selectInternal(track: Track, contextTracks: skip.lib.Array<Track>?, autoplay: Boolean) {
        val item = itemFor(track) ?: return
        val requested = contextTracks?.mapNotNull { itemFor(it) } ?: emptyList()
        // YouTube streams played without a context keep the fast
        // single-stream path (search results, decks, etc.).
        if (item.format == "YT_STREAM" && requested.size < 2) {
            if (!autoplay) return
            val id = item.videoIdOrNull() ?: return
            startSingleYouTube(YouTubeVideo(id, item.title, item.artist,
                (item.duration / 1000).toInt(), item.albumArtUri?.toString()))
            return
        }
        // Play within a full context queue so that next/previous and
        // shuffle have something to move through. Prefer the context the
        // row was opened from (album / artist / playlist / downloads);
        // fall back to the current context, then to the whole library.
        run {
            val c = controller ?: return
            var context: List<MusicItem> = requested
            if (context.size < 2 || context.none { it.id == item.id }) {
                context = currentContextSongs
            }
            if (context.size < 2 || context.none { it.id == item.id }) {
                val all = db.loadAll().filter { it.format != "YT_STREAM" }
                if (all.size >= 2 && all.any { it.id == item.id }) {
                    context = all
                } else {
                    context = listOf(item)
                }
            }
            currentContextSongs = context
            val mediaItems = context.map(::buildQueueItem)
            val startIndex = context.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
            c.setMediaItems(mediaItems, startIndex, 0)
            c.prepare()
            if (autoplay) c.play()
        }
    }

    private data class PendingRadio(val player: MediaController, val generation: Long, val seed: String, val mix: String?)
    private var pendingRadio: PendingRadio? = null
    private var singleRadioJob: Job? = null
    private var singlePlaybackGeneration = 0L

    private suspend fun fetchMixEntries(seed: String, playlistId: String): List<SongItem> =
        suspendCancellableCoroutine { continuation ->
            YtStreamHelper.fetchMix(seed, playlistId, onSuccess = { response ->
                continuation.resume(response.entries.map { entry ->
                    SongItem(
                        id = entry.videoId,
                        title = entry.title,
                        artists = listOf(com.jin.bitperfect.innertube.models.Artist(entry.artist, null)),
                        album = null,
                        duration = entry.durationSeconds.takeIf { it > 0 }?.toInt(),
                        thumbnail = entry.thumbnailUrl,
                        explicit = false,
                    )
                })
            }, onError = { continuation.resume(emptyList()) })
        }

    private suspend fun findRadio(seedId: String, preferredMix: String? = null): List<SongItem> {
        val playlistIds = listOfNotNull(preferredMix, "RDAMVM$seedId", "RDAMV$seedId").distinct() + listOf<String?>(null)
        for (playlistId in playlistIds) {
            val endpoint = com.jin.bitperfect.innertube.models.WatchEndpoint(videoId = seedId, playlistId = playlistId)
            val related = YouTube.next(endpoint).getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()
                .filter { it.id != seedId && it.id.length == 11 }.distinctBy { it.id }
            if (related.isNotEmpty()) return related
        }
        return fetchMixEntries(seedId, preferredMix ?: "RDAMVM$seedId")
            .filter { it.id != seedId }.distinctBy { it.id }
    }

    private fun startRelatedWhenPlaying() {
        val request = pendingRadio ?: return
        val c = controller ?: return
        if (c !== request.player || !isSingleGeneration(c, request.generation) || c.mediaItemCount != 1) {
            pendingRadio = null
            return
        }
        if (!c.isPlaying || c.playbackState != Player.STATE_READY) return
        pendingRadio = null
        val item = c.currentMediaItem
        val title = item?.mediaMetadata?.title?.toString().orEmpty()
        val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
        val artwork = item?.mediaMetadata?.artworkUri?.toString().orEmpty()
        val url = "https://www.youtube.com/watch?v=${request.seed}"
        StreamHistoryStore.add(context, StreamHistoryStore.Entry(url, title, artist, artwork))
        SearchRecommendationStore.recordPlay(context, title, artist)
        singleRadioJob?.cancel()
        singleRadioJob = accountScope.launch {
            val related = findRadio(request.seed, request.mix).mapNotNull(::accountSongToMusicItem).take(20)
            withContext(Dispatchers.Main) {
                if (related.isEmpty() || c !== controller || !isSingleGeneration(c, request.generation)) return@withContext
                val seen = (0 until c.mediaItemCount).mapNotNull {
                    c.getMediaItemAt(it).localConfiguration?.uri?.takeIf { uri -> uri.scheme == "ytstream" }
                        ?.lastPathSegment
                }.toMutableSet()
                val additions = related.filter { seen.add(it.videoIdOrNull().orEmpty()) }
                if (additions.isEmpty()) return@withContext
                additions.forEach { register(it) }
                val nextIndex = c.mediaItemCount
                val resumeAtNext = c.playbackState == Player.STATE_ENDED && c.playWhenReady
                c.addMediaItems(additions.map(::buildQueuedStreamMediaItem))
                if (resumeAtNext) {
                    c.seekTo(nextIndex, 0)
                    c.prepare()
                    c.play()
                }
            }
        }
    }

    private fun startSingleYouTube(video: YouTubeVideo, preferredMix: String? = null) {
        val c = controller ?: return
        val song = queuedYouTubeItem(video) ?: return
        register(song)
        playSingleMediaItem(c, buildQueuedStreamMediaItem(song), video.id, preferredMix)
    }

    private fun isSingleGeneration(c: MediaController, generation: Long): Boolean =
        c.currentMediaItem?.mediaMetadata?.extras?.getLong("single_playback_generation") == generation

    private fun playSingleMediaItem(c: MediaController, base: MediaItem, seed: String, preferredMix: String? = null) {
        val generation = ++singlePlaybackGeneration
        val metadata = base.mediaMetadata.buildUpon().setExtras(Bundle(base.mediaMetadata.extras ?: Bundle()).apply {
            putLong("single_playback_generation", generation)
        }).build()
        val item = base.buildUpon().setMediaMetadata(metadata).build()
        currentContextSongs = emptyList()
        pendingRadio = null
        singleRadioJob?.cancel()
        c.setMediaItem(item)
        pendingRadio = PendingRadio(c, generation, seed, preferredMix)
        c.prepare()
        c.play()
    }

    private var autoplayJob: Job? = null
    private var autoplayAttemptedQueue: List<MediaItem>? = null

    override fun setAutoplayRelated(enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putBoolean("autoplay_related", enabled).apply()
        autoplayAttemptedQueue = null
        if (!enabled) autoplayJob?.cancel()
    }

    private fun enqueueRelatedAtEnd() {
        val c = controller ?: return
        val prefs = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("autoplay_related", false) || !c.playWhenReady ||
            c.repeatMode != Player.REPEAT_MODE_OFF || autoplayJob?.isActive == true || singleRadioJob?.isActive == true
        ) return
        val seedId = c.currentMediaItem?.localConfiguration?.uri
            ?.takeIf { it.scheme == "ytstream" }?.lastPathSegment ?: return
        val original = (0 until c.mediaItemCount).map(c::getMediaItemAt)
        if (original == autoplayAttemptedQueue) return
        autoplayAttemptedQueue = original
        val seen = original.mapNotNull {
            it.localConfiguration?.uri?.takeIf { uri -> uri.scheme == "ytstream" }?.lastPathSegment
        }.toMutableSet()
        autoplayJob = accountScope.launch {
            val related = YouTube.next(com.jin.bitperfect.innertube.models.WatchEndpoint(
                videoId = seedId, playlistId = "RDAMVM$seedId",
            )).getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()
                .filter { seen.add(it.id) }.mapNotNull(::accountSongToMusicItem).take(12)
            withContext(Dispatchers.Main) {
                if (related.isEmpty() || c !== controller || c.playbackState != Player.STATE_ENDED ||
                    !c.playWhenReady || c.repeatMode != Player.REPEAT_MODE_OFF ||
                    !prefs.getBoolean("autoplay_related", false) || original != (0 until c.mediaItemCount).map(c::getMediaItemAt)
                ) return@withContext
                related.forEach { register(it) }
                c.addMediaItems(related.map(::buildQueuedStreamMediaItem))
                c.seekTo(original.size, 0)
                c.prepare()
                c.play()
                toast("関連曲を${related.size}曲追加しました")
            }
        }
    }

    private data class QueueRemoval(val index: Int, val item: MediaItem, val remaining: List<MediaItem>)
    private var queueRemoval: QueueRemoval? = null
    override fun setSleepTimer(minutes: Int) {
        PlaybackSleepTimer.set(minutes)
        pushPlayerState()
    }

    override fun jumpToQueueItem(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount || index == c.currentMediaItemIndex) return
        val item = c.getMediaItemAt(index)
        val replacement = applyLocalPreference(item)
        if (replacement.localConfiguration?.uri != item.localConfiguration?.uri) c.replaceMediaItem(index, replacement)
        c.seekTo(index, 0)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    override fun moveQueueItem(index: Int, destination: Int) {
        val c = controller ?: return
        val indices = 0 until c.mediaItemCount
        if (index in indices && destination in indices && index != destination) {
            c.moveMediaItem(index, destination)
        }
    }

    override fun removeQueueItem(index: Int) {
        val c = controller ?: return
        if (index !in (c.currentMediaItemIndex + 1) until c.mediaItemCount) return
        val items = (0 until c.mediaItemCount).map(c::getMediaItemAt)
        queueRemoval = QueueRemoval(index, items[index], items.filterIndexed { i, _ -> i != index })
        c.removeMediaItem(index)
    }

    override fun undoQueueRemoval() {
        val c = controller ?: return
        val undo = queueRemoval ?: return
        queueRemoval = null
        if (undo.remaining == (0 until c.mediaItemCount).map(c::getMediaItemAt)) {
            c.addMediaItem(undo.index, undo.item)
        }
        pushPlayerState()
    }

    override fun queueYouTube(video: YouTubeVideo, next: Boolean) {
        val c = controller ?: return
        val item = queuedYouTubeItem(video) ?: return
        register(item)
        val position = if (next && c.mediaItemCount > 0) c.currentMediaItemIndex + 1 else c.mediaItemCount
        c.addMediaItem(position, buildQueuedStreamMediaItem(item))
        toast(if (next) "次に再生: ${video.title}" else "キューに追加: ${video.title}")
    }

    private fun queuedYouTubeItem(video: YouTubeVideo): MusicItem? {
        if (!video.id.matches(Regex("[A-Za-z0-9_-]{11}"))) return null
        val item = MusicItem(
            id = video.id.hashCode().toLong(),
            title = video.title,
            artist = video.channel,
            album = "YouTube",
            trackNumber = 0,
            duration = video.duration * 1000L,
            contentUri = "https://www.youtube.com/watch?v=${video.id}".toUri(),
            albumArtUri = video.thumbnailURL?.toUri(),
            format = "YT_STREAM",
        )
        return item
    }

    override fun saveYouTubeToPlaylist(video: YouTubeVideo, playlist: PlaylistSummary) {
        val item = queuedYouTubeItem(video) ?: return
        add(register(item), playlist.id)
    }

    override fun enqueue(track: Track) {
        val c = controller ?: return
        val item = itemFor(track) ?: return
        c.addMediaItem(buildQueueItem(item))
    }

    override fun playNext(track: Track) {
        val c = controller ?: return
        val item = itemFor(track) ?: return
        c.addMediaItem((c.currentMediaItemIndex + 1).coerceAtLeast(0), buildQueueItem(item))
    }

    private fun buildQueueItem(item: MusicItem): MediaItem =
        if (item.format == "YT_STREAM") buildQueuedStreamMediaItem(item) else buildMediaItem(item)

    private fun applyLocalPreference(stream: MediaItem): MediaItem {
        val uri = stream.localConfiguration?.uri ?: return stream
        val extras = stream.mediaMetadata.extras
        val videoId = if (uri.scheme == "ytstream") uri.lastPathSegment
            else extras?.getString("preferred_local_video_id")
        if (videoId.isNullOrBlank()) return stream
        val originalMetadata = extras?.getBundle("preferred_local_stream_metadata")
            ?.let(ExoMetadata::fromBundle) ?: stream.mediaMetadata
        val original = if (uri.scheme == "ytstream") stream else MediaItem.Builder()
            .setUri("ytstream:///$videoId").setMediaId("YT_STREAM").setMediaMetadata(originalMetadata).build()
        if (!context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
                .getBoolean("prefer_local_playlist_audio", true)) return original

        val entry = localDownloadsByVideo[videoId]
        val local = if (entry != null) buildSecureMediaItem(entry) else {
            val title = matchAudioTitle(originalMetadata.title?.toString().orEmpty())
            val artist = matchAudioArtist(originalMetadata.artist?.toString().orEmpty())
            val duration = originalMetadata.extras?.getLong("duration") ?: 0L
            val candidates = localPlaybackItems[title].orEmpty().filter { song ->
                val sameArtist = artist.isNotEmpty() && matchAudioArtist(song.artist) == artist
                val durationKnown = duration > 0 && song.duration > 0
                val closeDuration = durationKnown && kotlin.math.abs(song.duration - duration) <= 3_000L
                (sameArtist && (!durationKnown || closeDuration)) ||
                    (artist.isEmpty() && closeDuration)
            }
            val matched = if (artist.isEmpty()) candidates.singleOrNull() else candidates.minByOrNull {
                if (duration > 0 && it.duration > 0) kotlin.math.abs(duration - it.duration) else Long.MAX_VALUE
            }
            matched?.let(::buildMediaItem) ?: return original
        }
        return local.buildUpon().setMediaMetadata(local.mediaMetadata.buildUpon().setExtras(
            Bundle(local.mediaMetadata.extras ?: Bundle()).apply {
                putString("preferred_local_video_id", videoId)
                putBundle("preferred_local_stream_metadata", originalMetadata.toBundle())
            }
        ).build()).build()
    }

    private fun matchText(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC).lowercase()
            .filter { it.isLetterOrDigit() }

    private fun matchAudioTitle(title: String): String = matchText(title.replace(
        Regex("""(?i)\s*[\[(（【]\s*(?:official\s*(?:music video|audio|video)|music video|lyrics?|mv|公式mv)\s*[\])）】]\s*$"""), ""))

    private fun matchAudioArtist(artist: String): String {
        val clean = artist.replace(Regex("(?i)\\s*(-\\s*topic|vevo)\\s*$"), "").trim()
        return if (clean.equals("Unknown Artist", ignoreCase = true)) "" else matchText(clean)
    }

    private fun refreshQueuedSources() {
        val c = controller ?: return
        for (index in 0 until c.mediaItemCount) {
            if (index == c.currentMediaItemIndex) continue
            val item = c.getMediaItemAt(index)
            val replacement = applyLocalPreference(item)
            if (replacement.localConfiguration?.uri != item.localConfiguration?.uri) {
                c.replaceMediaItem(index, replacement)
            }
        }
    }

    override fun play(tracks: skip.lib.Array<Track>, startingAt: Int) {
        val c = controller ?: return
        val items = tracks.mapNotNull { itemFor(it) }
        if (items.isEmpty()) return
        currentContextSongs = items
        val mediaItems = items.map(::buildQueueItem)
        c.setMediaItems(mediaItems, startingAt.coerceIn(0, mediaItems.size - 1), 0)
        c.prepare()
        c.shuffleModeEnabled = false
        c.play()
    }

    override fun playShuffled(tracks: skip.lib.Array<Track>) {
        val c = controller ?: return
        // Queue-shuffle style: randomize the queue itself once, then play it
        // sequentially (the player's own shuffle stays off so the visible
        // queue order is the play order).
        val items = tracks.mapNotNull { itemFor(it) }.shuffled()
        if (items.isEmpty()) return
        currentContextSongs = items
        val mediaItems = items.map(::buildQueueItem)
        c.setMediaItems(mediaItems, 0, 0)
        c.prepare()
        c.shuffleModeEnabled = false
        c.play()
    }

    override fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else play()
    }

    override fun play() {
        val c = controller ?: return
        if (c.playbackState == Player.STATE_IDLE) {
            val index = c.currentMediaItemIndex
            c.currentMediaItem?.let { item ->
                val replacement = applyLocalPreference(item)
                if (replacement.localConfiguration?.uri != item.localConfiguration?.uri) {
                    val position = c.currentPosition
                    c.replaceMediaItem(index, replacement)
                    if (position > 0) c.seekTo(index, position)
                }
            }
        }
        c.play()
    }
    override fun pause() { controller?.pause() }
    override fun next() { controller?.seekToNext() }
    override fun previous() { controller?.seekToPrevious() }
    override fun seek(to: Double) { controller?.seekTo((to * 1000).toLong()) }

    override fun setRepeat(enabled: Boolean) {
        controller?.repeatMode = if (enabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
    }

    // ------------------------------------------------------------------
    // YouTube
    // ------------------------------------------------------------------

    private var catalogJob: Job? = null

    override fun searchCatalog(query: String, kind: String) {
        catalogJob?.cancel()
        val filters = when (kind) {
            "song" -> listOf(YouTube.SearchFilter.FILTER_SONG)
            "album" -> listOf(YouTube.SearchFilter.FILTER_ALBUM)
            "playlist" -> listOf(YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
            "all" -> emptyList()
            else -> return
        }
        catalogJob = accountScope.launch {
            val responses = if (kind == "all") {
                listOf(YouTube.searchSummary(query).map { it.summaries.flatMap { shelf -> shelf.items } })
            } else {
                filters.map { YouTube.search(query, it).map { result -> result.items } }
            }
            val results = responses.flatMap { it.getOrNull().orEmpty() }.mapNotNull { item ->
                val (id, subtitle) = when (item) {
                    is SongItem -> "video:${item.id}" to item.artists.joinToString(", ") { it.name }
                    is com.jin.bitperfect.innertube.models.AlbumItem ->
                        item.playlistId to item.artists.orEmpty().joinToString(", ") { it.name }
                    is com.jin.bitperfect.innertube.models.PlaylistItem ->
                        (item.playEndpoint?.playlistId ?: item.id).removePrefix("VL") to item.author?.name.orEmpty()
                    else -> return@mapNotNull null
                }
                if (id.isBlank()) return@mapNotNull null
                AccountMix(id, item.title, subtitle, item.thumbnail.takeIf { it.isNotBlank() }, false, null)
            }.distinctBy { it.id }
            withContext(Dispatchers.Main) {
                PlayerModel.shared.didSearchCatalog(
                    query, kind, skip.lib.Array(results),
                    if (responses.all { it.isFailure }) "検索に失敗しました。もう一度お試しください。" else null,
                )
            }
        }
    }

    override fun searchYouTube(query: String) {
        searchYouTubeInternal(query, mode = "normal")
    }

    override fun searchYouTube(query: String, mode: String) {
        searchYouTubeInternal(query, mode)
    }

    private fun searchYouTubeInternal(query: String, mode: String) {
        val base = { results: List<YtSearchItem> ->
            val filtered = if (mode == "artist") {
                results.filter { it.uploader.contains(query, ignoreCase = true) }
            } else results
            filtered
        }
        YtSearchHelper.search(query, onResults = { results ->
            val videos = base(results).map { item ->
                val videoId = YtUrlParser.parse(item.url).videoId.ifEmpty { item.url.substringAfter("v=").take(11) }
                YouTubeVideo(
                    id = videoId,
                    title = item.title,
                    channel = item.uploader,
                    duration = item.durationSeconds.toInt(),
                    thumbnailURL = item.thumbnailUrl.takeIf { it.isNotEmpty() }
                )
            }
            val error = if (videos.isEmpty() && mode == "artist") "「$query」のチャンネルの動画が見つかりませんでした" else null
            mainHandler.post {
                PlayerModel.shared.didReceiveYouTubeResults(skip.lib.Array(videos), error)
            }
        }, onError = { msg ->
            mainHandler.post { PlayerModel.shared.didReceiveYouTubeResults(skip.lib.Array(emptyList<YouTubeVideo>()), msg) }
        })
    }

    override fun searchYouTubePlaylists(query: String) {
        YtStreamHelper.searchPresentingPlaylists(query, onResults = { cards ->
            val playlists = cards.map { card ->
                YouTubePlaylist(
                    id = card.playlistId,
                    title = card.title,
                    subtitle = card.subtitle,
                    thumbnailURL = card.thumbnailUrl.takeIf { it.isNotBlank() }
                )
            }
            mainHandler.post { PlayerModel.shared.didReceiveYouTubePlaylists(skip.lib.Array(playlists), null) }
        }, onError = { msg ->
            mainHandler.post { PlayerModel.shared.didReceiveYouTubePlaylists(skip.lib.Array(emptyList<YouTubePlaylist>()), msg) }
        })
    }

    override fun streamYouTube(video: YouTubeVideo) {
        startSingleYouTube(video)
    }

    // MARK: Recommendations

    private val recommendScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var recommendJob: Job? = null

    override fun generateRecommendations(mode: String) {
        recommendJob?.cancel()
        recommendJob = recommendScope.launch {
            try {
                val useAccount = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
                    .getBoolean("recommend_use_account", false)
                val count = 40
                val progress = { message: String ->
                    mainHandler.post { PlayerModel.shared.didUpdateRecommendationProgress(message) }
                    Unit
                }
                val pair = when (mode) {
                    "personalized" -> "YTMusicからのおすすめ" to
                        RecommendationEngine.generatePersonalized(context, count, useAccount, progress)
                    "songRadio" -> "この曲のラジオ" to RecommendationEngine.generateSongRadio(context, null, count, progress)
                    "neverHeard" -> "まだ知らない曲" to RecommendationEngine.generateNeverHeard(context, count, progress)
                    "myMix" -> "My Mix" to RecommendationEngine.generateMyMix(context, count, progress)
                    else -> {
                        val tag = mode.removePrefix("tag:").ifBlank { "J-Pop" }
                        "For You: $tag" to RecommendationEngine.generateFromTag(tag, count, progress)
                    }
                }
                val tracks = pair.second
                if (tracks.isEmpty()) {
                    lastRecommendation = null
                    mainHandler.post { PlayerModel.shared.didReceiveRecommendations(skip.lib.Array(emptyList<YouTubeVideo>()), "おすすめを生成できませんでした") }
                    return@launch
                }
                // Results are saved only by explicit user action
                // (saveRecommendationPlaylist), while playback switches to the
                // new list right away so account playback (Liked Music / mix)
                // is replaced when the generation mode changes.
                lastRecommendation = pair.first to tracks
                val videos = tracks.map { track ->
                    YouTubeVideo(
                        id = track.videoId,
                        title = track.title,
                        channel = track.artist,
                        duration = track.durationSeconds,
                        thumbnailURL = track.thumbnailUrl.takeIf { it.isNotEmpty() }
                    )
                }
                val playableItems = tracks.mapNotNull { recTrackToMusicItem(it, pair.first) }
                mainHandler.post {
                    PlayerModel.shared.didReceiveRecommendations(skip.lib.Array(videos), null)
                    if (playableItems.isNotEmpty() && controller != null) {
                        val playableTracks = playableItems.map { register(it) }
                        play(skip.lib.Array(playableTracks), 0)
                    }
                }
            } catch (e: CancellationException) {
                mainHandler.post { PlayerModel.shared.didReceiveRecommendations(skip.lib.Array(emptyList<YouTubeVideo>()), "生成を中断しました") }
            } catch (e: Exception) {
                mainHandler.post { PlayerModel.shared.didReceiveRecommendations(skip.lib.Array(emptyList<YouTubeVideo>()), e.message ?: "生成中にエラーが発生しました") }
            }
        }
    }

    /** Last generated list kept in memory for the explicit save action. */
    @Volatile private var lastRecommendation: Pair<String, List<RecTrack>>? = null

    override fun saveRecommendationPlaylist() {
        val (name, tracks) = lastRecommendation ?: run {
            mainHandler.post { toast("保存できる生成結果がありません") }
            return
        }
        saveTracksAsPlaylist(name, tracks)
    }

    private fun recTrackToMusicItem(track: RecTrack, albumName: String): MusicItem? {
        val videoId = track.videoId.takeIf { it.length == 11 } ?: return null
        return MusicItem(
            id = videoId.hashCode().toLong(),
            title = track.title.ifBlank { videoId },
            artist = track.artist,
            album = albumName,
            trackNumber = 0,
            duration = track.durationSeconds.toLong() * 1000L,
            contentUri = "https://www.youtube.com/watch?v=$videoId".toUri(),
            albumArtUri = track.thumbnailUrl.takeIf { it.isNotEmpty() }?.toUri(),
            format = "YT_STREAM"
        )
    }

    /** Replace-or-create a local playlist named [name] with [tracks]. */
    private fun saveTracksAsPlaylist(name: String, tracks: List<RecTrack>, sourceID: String = "", onDone: (() -> Unit)? = null) {
        bgExecutor.execute {
            val songs = tracks.mapNotNull { recTrackToMusicItem(it, name) }
            synchronized(playlists) {
                val existing = playlists.firstOrNull { it.name == name }
                if (existing != null) {
                    existing.songs.clear()
                    existing.songs.addAll(songs)
                    existing.updatedAt = System.currentTimeMillis() / 1000.0
                    if (sourceID.isNotBlank()) existing.sourceID = sourceID
                } else {
                    playlists.add(0, Playlist(System.currentTimeMillis(), name, songs.toMutableList(), sourceID))
                }
            }
            savePlaylists()
            mainHandler.post {
                pushPlaylists()
                onDone?.invoke()
                toast("「$name」に${songs.size}曲を保存しました")
            }
        }
    }

    override fun cancelRecommendation() {
        recommendJob?.cancel()
    }

    override fun setRecommendationUseAccount(enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putBoolean("recommend_use_account", enabled).apply()
    }

    override fun requestYouTubeLogin() {
        val intent = Intent(context, com.jin.bitperfect.YouTubeLoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    // MARK: YouTube account (cookie login)

    private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var accountCheckJob: Job? = null
    @Volatile private var accountMixesJob: Job? = null
    @Volatile private var accountContentJob: Job? = null
    @Volatile private var likedSaveJob: Job? = null
    @Volatile private var pendingLoadMixes = false

    /**
     * Called by the login screen after it has already verified the account so
     * the shared UI model reflects the new state without a duplicate request.
     */
    fun notifyAccountStatus(loggedIn: Boolean, info: com.jin.bitperfect.innertube.models.AccountInfo?, warning: String?) {
        val account = info?.let {
            YouTubeAccount(
                name = it.name,
                handle = it.channelHandle,
                email = it.email,
                photoURL = it.photoUrl,
            )
        }
        mainHandler.post {
            PlayerModel.shared.didUpdateAccountStatus(loggedIn, account, warning)
        }
    }

    override fun refreshYouTubeAccount(loadMixes: Boolean) {
        if (loadMixes) pendingLoadMixes = true
        accountCheckJob?.cancel()
        accountCheckJob = accountScope.launch {
            val shouldLoadMixes = loadMixes || pendingLoadMixes
            // Never issue an account request when logged out / no auth cookie.
            if (!YtStreamHelper.hasCookies()) {
                pendingLoadMixes = false
                mainHandler.post { PlayerModel.shared.didUpdateAccountStatus(false, null, null) }
                return@launch
            }
            if (!YtStreamHelper.hasAccountSession()) {
                pendingLoadMixes = false
                mainHandler.post {
                    PlayerModel.shared.didUpdateAccountStatus(
                        false,
                        null,
                        "Cookieが無効または期限切れです。SAPISID / __Secure-3PAPISID を含むCookieでログインし直してください。",
                    )
                }
                return@launch
            }
            val result = withContext(Dispatchers.IO) { YouTube.accountInfo() }
            result.fold(
                onSuccess = { info ->
                    val account = YouTubeAccount(
                        name = info.name,
                        handle = info.channelHandle,
                        email = info.email,
                        photoURL = info.photoUrl,
                    )
                    mainHandler.post {
                        PlayerModel.shared.didUpdateAccountStatus(true, account, null)
                        if (shouldLoadMixes) {
                            pendingLoadMixes = false
                            fetchAccountMixes()
                        }
                    }
                },
                onFailure = { error ->
                    pendingLoadMixes = false
                    val detail = error.message?.takeIf { it.isNotBlank() }
                    val warning = "Cookieが無効または期限切れです。再ログインするか、Cookieを貼り付け直してください。" +
                        if (detail != null) " ($detail)" else ""
                    mainHandler.post {
                        PlayerModel.shared.didUpdateAccountStatus(false, null, warning)
                    }
                },
            )
        }
    }

    override fun loadAccountMixes() {
        fetchAccountMixes()
    }

    private fun fetchAccountMixes() {
        accountMixesJob?.cancel()
        if (!YtStreamHelper.hasAccountSession()) {
            mainHandler.post {
                PlayerModel.shared.didUpdateAccountMixes(
                    skip.lib.Array(emptyList<AccountMix>()),
                    "YouTubeアカウントにログインしていません",
                )
            }
            return
        }
        mainHandler.post { PlayerModel.shared.didBeginAccountMixesLoad() }
        accountMixesJob = accountScope.launch {
            val result = withContext(Dispatchers.IO) {
                val library = YouTube.accountLibrary(limit = 40)
                val homeFeed = YouTube.accountHomeFeed()
                if (homeFeed.isFailure) library else library.fold(
                    onSuccess = { Result.success(homeFeed.getOrThrow() + it) },
                    onFailure = { if (homeFeed.getOrThrow().isEmpty()) library else homeFeed },
                )
            }
            result.fold(
                onSuccess = { mixes ->
                    val items = mixes.map { mix ->
                        AccountMix(
                            id = mix.playlistId,
                            title = mix.title,
                            subtitle = mix.subtitle ?: if (mix.fromHomeFeed) "" else "ライブラリ",
                            thumbnailURL = mix.thumbnailUrl.takeIf { it.isNotBlank() },
                            fromHomeFeed = mix.fromHomeFeed,
                            shelfTitle = mix.shelfTitle,
                        )
                    }
                    mainHandler.post {
                        PlayerModel.shared.didUpdateAccountMixes(skip.lib.Array(items), null)
                    }
                },
                onFailure = { error ->
                    mainHandler.post {
                        PlayerModel.shared.didUpdateAccountMixes(
                            skip.lib.Array(emptyList<AccountMix>()),
                            error.message?.takeIf { it.isNotBlank() } ?: "アカウントのライブラリを取得できませんでした",
                        )
                    }
                },
            )
        }
    }

    private var likedMusicJob: Job? = null

    override fun loadLikedMusic() {
        likedMusicJob?.cancel()
        likedMusicJob = accountScope.launch {
            val result = YouTube.likedMusic(limit = 300).map { songs ->
                songs.map(RecommendationEngine::toRecTrack).map { track ->
                    YouTubeVideo(
                        id = track.videoId,
                        title = track.title,
                        channel = track.artist,
                        duration = track.durationSeconds,
                        thumbnailURL = track.thumbnailUrl.takeIf { it.isNotEmpty() },
                    )
                }
            }
            withContext(Dispatchers.Main) {
                PlayerModel.shared.didLoadLikedMusic(
                    skip.lib.Array(result.getOrNull().orEmpty()),
                    result.exceptionOrNull()?.let { "高く評価した曲を取得できませんでした" },
                )
            }
        }
    }

    override fun playLikedMusic() {
        playAccountContent(emptyMessage = "高く評価した曲を取得できませんでした") {
            YouTube.likedMusic(limit = 300).getOrThrow()
        }
    }

    private fun songMixSeed(playlistId: String): String? {
        if (playlistId.length < 11) return null
        val prefix = playlistId.dropLast(11)
        if (prefix != "RDAMVM" && prefix != "RDAMV") return null
        return playlistId.takeLast(11).takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    }

    override fun playAccountMix(mix: AccountMix) {
        val videoId = if (mix.id.startsWith("video:")) mix.id.removePrefix("video:") else songMixSeed(mix.id)
        if (videoId?.matches(Regex("[A-Za-z0-9_-]{11}")) == true) {
            startSingleYouTube(YouTubeVideo(videoId, mix.title, mix.subtitle, 0, mix.thumbnailURL),
                mix.id.takeIf { it.startsWith("RDAMV") })
            PlayerModel.shared.didUpdateAccountContent(null, null)
            return
        }
        playAccountContent(emptyMessage = "「${mix.title}」の曲を取得できませんでした") {
            resolveAccountMix(mix)
        }
    }

    private suspend fun resolveAccountMix(mix: AccountMix, authenticated: Boolean = true): List<SongItem> {
        if (mix.id.startsWith("video:")) {
            val videoId = mix.id.removePrefix("video:")
            return YouTube.queue(videoIds = listOf(videoId), authenticated = authenticated)
                .getOrThrow()
        }

        val seedId = songMixSeed(mix.id)
        if (seedId != null) {
            val radio = findRadio(seedId, mix.id)
            val seed = YouTube.queue(videoIds = listOf(seedId), authenticated = authenticated)
                .getOrNull()?.firstOrNull { it.id == seedId }
            return (listOfNotNull(seed) + radio).distinctBy { it.id }
        }
        val queued = YouTube.queue(playlistId = mix.id, authenticated = authenticated).getOrNull().orEmpty()
        return if (queued.isNotEmpty()) {
            queued
        } else {
            val playlistSongs = YouTube.playlist(mix.id).getOrNull()?.songs.orEmpty()
            if (playlistSongs.isNotEmpty()) return playlistSongs
            val mixSongs = YouTube.next(com.jin.bitperfect.innertube.models.WatchEndpoint(playlistId = mix.id))
                .getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()
            if (mixSongs.isNotEmpty()) return mixSongs
            if (mix.id.startsWith("RD")) return fetchMixEntries("", mix.id)
            YouTube.albumSongs(mix.id).getOrThrow()
        }
    }

    private var previewJob: Job? = null
    private var previewTracks: List<Track> = emptyList()

    override fun loadAccountMixPreview(mix: AccountMix, requireLogin: Boolean) {
        previewJob?.cancel()
        previewTracks = emptyList()
        previewJob = accountScope.launch {
            val result = runCatching {
                check(!requireLogin || YtStreamHelper.hasAccountSession()) { "YouTubeにログインしてください" }
                resolveAccountMix(mix, authenticated = requireLogin).distinctBy { it.id }.mapNotNull(::accountSongToMusicItem)
            }
            withContext(Dispatchers.Main) {
                val items = result.getOrNull().orEmpty()
                previewTracks = items.map(::register)
                PlayerModel.shared.didLoadAccountMixPreview(
                    id = mix.id,
                    videos = skip.lib.Array(items.map {
                        YouTubeVideo(
                            id = it.contentUri.getQueryParameter("v").orEmpty(),
                            title = it.title,
                            channel = it.artist,
                            duration = (it.duration / 1000).toInt(),
                            thumbnailURL = it.albumArtUri?.toString(),
                        )
                    }),
                    error = if (items.isEmpty()) result.exceptionOrNull()?.message ?: "曲が見つかりませんでした" else null,
                )
            }
        }
    }

    override fun playAccountPreview(index: Int) {
        if (index in previewTracks.indices) {
            play(skip.lib.Array(previewTracks), index)
        }
    }

    override fun saveLikedMusicPlaylist() {
        if (!YtStreamHelper.hasAccountSession()) {
            mainHandler.post {
                toast("YouTubeアカウントにログインしていません")
                PlayerModel.shared.didUpdateLikedMusicSave(false)
            }
            return
        }
        likedSaveJob?.cancel()
        likedSaveJob = accountScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { YouTube.likedMusic(limit = 300).getOrThrow() }
            }
            mainHandler.post {
                result.fold(
                    onSuccess = { songs ->
                        val tracks = songs.map { RecommendationEngine.toRecTrack(it) }
                        if (tracks.isEmpty()) {
                            toast("高く評価した曲を取得できませんでした")
                            PlayerModel.shared.didUpdateLikedMusicSave(false)
                        } else {
                            saveTracksAsPlaylist("高く評価した曲", tracks, sourceID = "account:liked") {
                                PlayerModel.shared.didUpdateLikedMusicSave(false)
                            }
                        }
                    },
                    onFailure = { error ->
                        toast(error.message?.takeIf { it.isNotBlank() } ?: "高く評価した曲を取得できませんでした")
                        PlayerModel.shared.didUpdateLikedMusicSave(false)
                    },
                )
            }
        }
    }

    /** Resolve account songs via InnerTube, then play them through the existing queued YT stream path. */
    private fun playAccountContent(emptyMessage: String, fetch: suspend () -> List<SongItem>) {
        if (!YtStreamHelper.hasAccountSession()) {
            mainHandler.post {
                PlayerModel.shared.didUpdateAccountContent(null, "YouTubeアカウントにログインしていません")
            }
            return
        }
        accountContentJob?.cancel()
        accountContentJob = accountScope.launch {
            try {
                val songs = withContext(Dispatchers.IO) { fetch() }
                val items = songs.mapNotNull(::accountSongToMusicItem)
                if (items.isEmpty()) {
                    mainHandler.post {
                        PlayerModel.shared.didUpdateAccountContent(null, emptyMessage)
                    }
                    return@launch
                }
                mainHandler.post {
                    if (controller == null) {
                        PlayerModel.shared.didUpdateAccountContent(null, "再生の準備ができていません")
                        return@post
                    }
                    val tracks = items.map { register(it) }
                    play(skip.lib.Array(tracks), 0)
                    PlayerModel.shared.didUpdateAccountContent(null, null)
                }
            } catch (e: CancellationException) {
                mainHandler.post { PlayerModel.shared.didUpdateAccountContent(null, "読み込みを中断しました") }
            } catch (e: Exception) {
                mainHandler.post {
                    PlayerModel.shared.didUpdateAccountContent(
                        null,
                        e.message?.takeIf { it.isNotBlank() } ?: emptyMessage,
                    )
                }
            }
        }
    }

    private fun accountSongToMusicItem(song: SongItem): MusicItem? {
        val videoId = song.id.takeIf { it.length == 11 } ?: return null
        val artist = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
        val thumb = song.thumbnail.takeIf { it.isNotBlank() }?.toUri()
            ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg".toUri()
        return MusicItem(
            id = videoId.hashCode().toLong(),
            title = song.title.ifBlank { videoId },
            artist = artist,
            album = song.album?.name?.takeIf { it.isNotBlank() } ?: "YouTube Music",
            trackNumber = 0,
            duration = (song.duration ?: 0).toLong() * 1000L,
            contentUri = "https://www.youtube.com/watch?v=$videoId".toUri(),
            albumArtUri = thumb,
            format = "YT_STREAM",
        )
    }

    override fun downloadYouTube(video: YouTubeVideo, autoplay: Boolean, playlistID: String?) {
        val url = "https://www.youtube.com/watch?v=${video.id}"
        val videoId = video.id
        YtStreamHelper.fetchAndPlay(url, onSuccess = { result ->
            val quality = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getInt("download_quality", 0)
            SecureDownloadManager.download(
                context, result, url,
                video = false,
                quality = quality,
                onProgress = { progress ->
                    mainHandler.post { PlayerModel.shared.didUpdateDownloadProgress(videoId, progress / 100.0, null) }
                },
                onDone = { entry ->
                    mainHandler.post {
                        PlayerModel.shared.didUpdateDownloadProgress(videoId, null, null)
                        toast("保存完了: ${entry.title}")
                        reloadLibrary()
                    }
                },
                onError = { msg ->
                    mainHandler.post { PlayerModel.shared.didUpdateDownloadProgress(videoId, null, msg) }
                }
            )
        }, onError = { msg ->
            mainHandler.post {
                PlayerModel.shared.didUpdateDownloadProgress(videoId, null, msg)
                toast(msg)
            }
        }, enrichMetadata = false)
    }

    override fun openInYouTube(track: Track) {
        val item = itemFor(track) ?: return
        val source = item.videoIdOrNull()?.let { "https://www.youtube.com/watch?v=$it" }
            ?: controller?.currentMediaItem?.mediaMetadata?.extras?.getString("source_url")
        val url = source ?: return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            toast("YouTubeを開けません")
        }
    }

    private fun playStreamUrl(url: String) {
        val c = controller ?: return
        YtStreamHelper.fetchAndPlay(url = url, onSuccess = { result ->
            mainHandler.post {
                playSingleMediaItem(c, buildStreamMediaItem(result, url), result.videoId)
                val videoId = result.videoId.ifEmpty { YtUrlParser.parse(url).videoId }
        // YouTube reports the audio sample rate of the selected format in
        // the player response; use it so the verdict chip has a real source.
        val ytRate = Regex("\"audioSampleRate\"\\s*:\\s*(\\d+)").find(result.fullJson)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                prefetchArtwork(videoId, result.thumbnailUrl)
                val track = register(
                    MusicItem(
                        id = videoId.hashCode().toLong(), title = result.title, artist = result.uploader,
                        album = "YouTube", trackNumber = 0, duration = result.durationSeconds * 1000L,
                        contentUri = "https://www.youtube.com/watch?v=$videoId".toUri(),
                        albumArtUri = result.thumbnailUrl.takeIf { it.isNotEmpty() }?.toUri(),
                        format = "YT_STREAM"
                    )
                )
                if (ytRate > 0) specOverrides[track.id] = TrackSpec(0, ytRate.toDouble(), result.bestBitrate / 1000)
        PlayerModel.shared.didUpdatePlayback(track, true, 0.0, result.durationSeconds.toDouble(), false)
                PlayerModel.shared.didUpdateQueue(skip.lib.Array(emptyList<Track>()))
            }
        }, onError = { msg -> mainHandler.post { toast(msg) } })
    }

    // ------------------------------------------------------------------
    // Lyrics
    // ------------------------------------------------------------------

    private var lyricsRequest = 0L

    override fun loadLyrics(title: String, artist: String, album: String, duration: Double, force: Boolean) {
        val mediaItem = controller?.currentMediaItem
        val identity = mediaItem?.localConfiguration?.uri?.toString()
        val request = ++lyricsRequest
        LyricsFetcher.fetch(context, title, artist, album, (duration * 1000).toLong(), identity, force) { result, err ->
            mainHandler.post {
                if (request != lyricsRequest || mediaItem != controller?.currentMediaItem) return@post
                if (result != null) {
                    val lines = result.lines.map { ussbapkit.module.LyricsLine(time = it.timeMs / 1000.0, text = it.text) }
                    PlayerModel.shared.didReceiveLyrics(LyricsResult(result.text, result.source, lines.let { skip.lib.Array(it) }), LyricsState.loaded)
                } else if (err != null) {
                    PlayerModel.shared.didReceiveLyrics(null, LyricsState.failed(err))
                } else {
                    PlayerModel.shared.didReceiveLyrics(null, LyricsState.notFound)
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Playlists
    // ------------------------------------------------------------------

    override fun createPlaylist(named: String, completion: (PlaylistSummary?) -> Unit) {
        bgExecutor.execute {
            val pl = Playlist(System.currentTimeMillis(), named, mutableListOf())
            synchronized(playlists) { playlists.add(0, pl) }
            savePlaylists()
            val summary = PlaylistSummary(id = pl.id.toString(), name = pl.name, trackCount = 0, updatedAt = pl.updatedAt, sourceID = pl.sourceID.takeIf { it.isNotBlank() })
            mainHandler.post {
                pushPlaylists()
                completion(summary)
            }
        }
    }

    override fun renamePlaylist(id: String, to: String) {
        bgExecutor.execute {
            synchronized(playlists) { playlists.firstOrNull { it.id.toString() == id }?.name = to }
            savePlaylists()
            mainHandler.post { pushPlaylists() }
        }
    }

    override fun deletePlaylist(id: String) {
        bgExecutor.execute {
            synchronized(playlists) { playlists.removeAll { it.id.toString() == id } }
            savePlaylists()
            mainHandler.post { pushPlaylists() }
        }
    }

    override fun add(track: Track, to: String) {
        bgExecutor.execute {
            val item = itemFor(track)
            synchronized(playlists) { playlists.firstOrNull { it.id.toString() == to }?.let { pl -> item?.let { pl.songs.add(it) } } }
            savePlaylists()
            YtStreamHelper.prefetch(item?.contentUri?.toString().orEmpty())
            mainHandler.post { pushPlaylists() }
        }
    }

    override fun remove(track: Track, from: String, completion: () -> Unit) {
        bgExecutor.execute {
            val item = itemFor(track)
            synchronized(playlists) { playlists.firstOrNull { it.id.toString() == from }?.let { pl -> item?.let { pl.songs.removeAll { s -> s.contentUri == it.contentUri } } } }
            savePlaylists()
            mainHandler.post { pushPlaylists(); completion() }
        }
    }

    override fun tracks(in_: String, completion: (skip.lib.Array<Track>) -> Unit) {
        bgExecutor.execute {
            val tracks = synchronized(playlists) {
                playlists.firstOrNull { it.id.toString() == in_ }?.songs?.map { register(it) } ?: emptyList()
            }
            mainHandler.post { completion(tracks.let { skip.lib.Array(it) }) }
        }
    }

    private fun savePlaylists() {
        synchronized(playlists) { PlaylistStore.save(context, playlists) }
    }

    private fun pushPlaylists() {
        val summaries = synchronized(playlists) {
            playlists.map { pl ->
                PlaylistSummary(
                    id = pl.id.toString(), name = pl.name, trackCount = pl.songs.size,
                    updatedAt = pl.updatedAt, sourceID = pl.sourceID.takeIf { it.isNotBlank() }
                )
            }
        }
        PlayerModel.shared.didLoadPlaylists(summaries.let { skip.lib.Array(it) })
    }

    /** Replace the saved track list after successfully fetching its source. */
    override fun refreshPlaylist(id: String) {
        bgExecutor.execute {
            val pl = synchronized(playlists) { playlists.firstOrNull { it.id.toString() == id } }
            if (pl == null) {
                mainHandler.post { toast("プレイリストが見つかりません") }
                return@execute
            }
            val source = pl.sourceID.ifBlank {
                if (pl.name == "高く評価した曲") "account:liked" else ""
            }
            fun replace(songs: List<MusicItem>) {
                synchronized(playlists) {
                    val existing = playlists.firstOrNull { it.id == pl.id } ?: return
                    if (existing.sourceID.isNotBlank() && existing.sourceID != source) return
                    existing.songs.clear()
                    existing.songs.addAll(songs)
                    existing.sourceID = source
                    existing.updatedAt = System.currentTimeMillis() / 1000.0
                }
                savePlaylists()
                mainHandler.post { pushPlaylists(); toast("${songs.size}曲に更新しました") }
            }
            fun failed(message: String) { mainHandler.post { toast("更新失敗: $message") } }
            when {
                source.isBlank() -> failed("取得元がありません")
                source == "account:liked" || source.startsWith("account:") || source.startsWith("catalog:") -> {
                    accountScope.launch {
                        val result = runCatching {
                            val authenticated = source.startsWith("account:")
                            check(!authenticated || YtStreamHelper.hasAccountSession()) { "YouTubeにログインしてください" }
                            val songs = if (source == "account:liked") YouTube.likedMusic(limit = 300).getOrThrow()
                                else resolveAccountMix(
                                    AccountMix(id = source.substringAfter(':'), title = pl.name, subtitle = "", thumbnailURL = null),
                                    authenticated = authenticated,
                                )
                            songs.distinctBy { it.id }.mapNotNull(::accountSongToMusicItem)
                        }
                        result.onSuccess(::replace).onFailure { failed(it.message ?: "曲を取得できませんでした") }
                    }
                }
                else -> YtStreamHelper.fetchPlaylist(source, onSuccess = { info ->
                    bgExecutor.execute {
                        val songs = info.entries.map { entry ->
                            val song = YtStreamHelper.resolveSongVersionBlocking(entry.videoId, entry.title, entry.artist) ?: entry
                            MusicItem(
                                id = song.videoId.hashCode().toLong(), title = song.title, artist = song.artist,
                                album = pl.name, trackNumber = 0, duration = song.durationSeconds * 1000L,
                                contentUri = "https://www.youtube.com/watch?v=${song.videoId}".toUri(),
                                albumArtUri = song.thumbnailUrl.takeIf { it.isNotBlank() }?.toUri(), format = "YT_STREAM",
                            )
                        }.distinctBy { it.contentUri }
                        replace(songs)
                    }
                }, onError = ::failed, requireComplete = true)
            }
        }
    }

    // ------------------------------------------------------------------
    // Shared links
    // ------------------------------------------------------------------

    override fun handleSharedLink(url: String): Boolean {
        val parsed = YtUrlParser.parse(url)
        if (parsed.type == YtParsedUrl.Type.UNKNOWN) return false
        val collectionId = parsed.playlistId
        when (parsed.type) {
            YtParsedUrl.Type.WATCH -> {
                // A seedless RD list (Presenting … etc.) is a real playlist.
                if (collectionId.startsWith("RD") && parsed.videoId.length == 11) {
                    preparePlaylistImport(sourceID = collectionId, videoID = parsed.videoId, mix = true)
                } else if (collectionId.isNotEmpty()) {
                    preparePlaylistImport(sourceID = collectionId, videoID = parsed.videoId.takeIf { it.length == 11 }, mix = false)
                } else {
                    mainHandler.post { playStreamUrl("https://www.youtube.com/watch?v=${parsed.videoId}") }
                }
            }
            YtParsedUrl.Type.PLAYLIST -> preparePlaylistImport(sourceID = parsed.playlistId, videoID = null, mix = false)
            YtParsedUrl.Type.MIX -> preparePlaylistImport(sourceID = parsed.playlistId, videoID = parsed.videoId, mix = true)
            YtParsedUrl.Type.BROWSE -> mainHandler.post { playStreamUrl("https://www.youtube.com/watch?v=${parsed.videoId.ifEmpty { parsed.browseId }}") }
            YtParsedUrl.Type.UNKNOWN -> {}
        }
        return true
    }

    override fun preparePlaylistImport(sourceID: String, videoID: String?) {
        // Called from the UI path; treat as a playlist import without seed.
        preparePlaylistImport(sourceID, videoID, mix = false)
    }

    private fun preparePlaylistImport(sourceID: String, videoID: String?, mix: Boolean) {
        val onError = { msg: String ->
            mainHandler.post {
                PlayerModel.shared.didReceivePlaylistImport(null)
                toast("プレイリスト取得失敗: $msg")
            }
            Unit
        }
        if (mix) {
            if (videoID == null || videoID.length != 11) { toast("ミックスの起点曲を特定できませんでした"); return }
            YtStreamHelper.fetchMix(videoID, sourceID, onSuccess = { info ->
                mainHandler.post { deliverPlaylistImport(info) }
            }, onError = onError)
        } else {
            YtStreamHelper.fetchPlaylist(sourceID, onSuccess = { info ->
                mainHandler.post { deliverPlaylistImport(info) }
            }, onError = onError)
        }
    }

    private fun deliverPlaylistImport(info: YtPlaylistInfo) {
        val videos = info.entries.map { entry ->
            YouTubeVideo(
                id = entry.videoId,
                title = entry.title,
                channel = entry.artist,
                duration = entry.durationSeconds.toInt(),
                thumbnailURL = entry.thumbnailUrl.takeIf { it.isNotBlank() }
            )
        }
        if (videos.isEmpty()) {
            toast("曲が見つかりませんでした")
            PlayerModel.shared.didReceivePlaylistImport(null)
            return
        }
        PlayerModel.shared.didReceivePlaylistImport(PlaylistImportRequest(sourceID = info.playlistId, title = info.title, videos = videos.let { skip.lib.Array(it) }))
    }

    override fun confirmPlaylistImport(request: PlaylistImportRequest, download: Boolean) {
        bgExecutor.execute {
            mainHandler.post { PlayerModel.shared.didUpdatePlaylistImportProgress("曲情報を確認しています…") }
            val videos = if (request.sourceID.startsWith("account:") || request.sourceID.startsWith("catalog:"))
                request.videos.toList() else resolveSongVersions(request)
            val songs = videos.map { video ->
                MusicItem(
                    id = video.id.hashCode().toLong(),
                    title = video.title,
                    artist = video.channel,
                    album = request.title,
                    trackNumber = 0,
                    duration = video.duration * 1000L,
                    contentUri = "https://www.youtube.com/watch?v=${video.id}".toUri(),
                    albumArtUri = video.thumbnailURL?.toUri(),
                    format = "YT_STREAM"
                )
            }
            if (songs.size == 0) {
                mainHandler.post { PlayerModel.shared.didReceivePlaylistImport(null) }
                return@execute
            }
            val base = request.title.ifBlank { "YouTube Playlist" }
            val name = synchronized(playlists) {
                var clean = base.trim().ifBlank { "YouTube Playlist" }
                if (playlists.none { it.name == clean }) {
                    clean
                } else {
                    var suffix = 2
                    while (playlists.any { it.name == "$clean ($suffix)" }) suffix++
                    "$clean ($suffix)"
                }
            }
            val pl = Playlist(System.currentTimeMillis(), name, songs.toMutableList(), request.sourceID)
            synchronized(playlists) { playlists.add(0, pl) }
            savePlaylists()
            mainHandler.post { pushPlaylists() }
            if (download) {
                mainHandler.post { PlayerModel.shared.didUpdatePlaylistImportProgress("ダウンロードを開始します…") }
                runBoundedPlaylistDownload(videos, songs, name)
            } else {
                mainHandler.post {
                    PlayerModel.shared.didUpdatePlaylistImportProgress(null)
                    toast("「$name」に${songs.size}曲を追加しました")
                }
            }
        }
    }

    /**
     * Playlist rows usually point at the music video; look each one up in
     * the YouTube Music song catalog so imports get the official audio
     * version (clean titles, square album art, correct durations).
     */
    private fun resolveSongVersions(request: PlaylistImportRequest): List<YouTubeVideo> {
        val total = request.videos.count
        if (total == 0) return emptyList()
        val results = arrayOfNulls<YouTubeVideo>(total)
        val remaining = java.util.concurrent.CountDownLatch(total)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4) { r ->
            Thread(r, "YtSongResolve").apply { isDaemon = true }
        }
        request.videos.forEachIndexed { index, video ->
            pool.execute {
                try {
                    val song = YtStreamHelper.resolveSongVersionBlocking(video.id, video.title, video.channel)
                    results[index] = song?.let {
                        YouTubeVideo(
                            id = it.videoId,
                            title = it.title,
                            channel = it.artist,
                            duration = it.durationSeconds.toInt().takeIf { d -> d > 0 } ?: video.duration,
                            thumbnailURL = it.thumbnailUrl.takeIf { t -> t.isNotBlank() } ?: video.thumbnailURL
                        )
                    } ?: video
                } catch (_: Throwable) {
                    results[index] = video
                } finally {
                    remaining.countDown()
                }
            }
        }
        try {
            remaining.await(120, java.util.concurrent.TimeUnit.SECONDS)
        } catch (_: InterruptedException) {}
        pool.shutdownNow()
        return results.mapIndexed { index, value -> value ?: request.videos[index] }
    }

    /**
     * Download the imported tracks through a small worker pool with an
     * accurate completed-counter. The previous version fired every track at
     * once: failures queued on the single yt-dlp thread (10s each) and the
     * progress counter only ended on the last index, so large imports looked
     * stuck after the first couple of tracks.
     */
    private fun runBoundedPlaylistDownload(videos: List<YouTubeVideo>, songs: List<MusicItem>, name: String) {
        val total = songs.size
        if (total == 0) return
        val quality = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getInt("download_quality", 0)
        val nextIndex = java.util.concurrent.atomic.AtomicInteger(0)
        val finished = java.util.concurrent.atomic.AtomicInteger(0)
        val lanes = 2
        fun reportDone() {
            val done = finished.incrementAndGet()
            mainHandler.post {
                if (done >= total) {
                    PlayerModel.shared.didUpdatePlaylistImportProgress(null)
                    reloadLibrary()
                    toast("「$name」に${total}曲を追加しました")
                } else {
                    PlayerModel.shared.didUpdatePlaylistImportProgress("ダウンロード中 $done/${total}曲…")
                }
            }
        }
        repeat(lanes) {
            bgExecutor.execute {
                while (true) {
                    val index = nextIndex.getAndIncrement()
                    if (index >= total) return@execute
                    val song = songs[index]
                    val video = videos[index]
                    YtStreamHelper.fetchAndPlay(
                        song.contentUri.toString(),
                        onSuccess = { result ->
                            SecureDownloadManager.download(
                                context, result, song.contentUri.toString(), video = false, quality = quality,
                                onProgress = { progress ->
                                    mainHandler.post {
                                        PlayerModel.shared.didUpdateDownloadProgress(video.id, progress / 100.0, null)
                                        PlayerModel.shared.didUpdatePlaylistImportProgress("ダウンロード中 ${finished.get()}/${total}曲…")
                                    }
                                },
                                onDone = { entry ->
                                    mainHandler.post { PlayerModel.shared.didUpdateDownloadProgress(video.id, null, null) }
                                    reportDone()
                                },
                                onError = { msg ->
                                    mainHandler.post {
                                        PlayerModel.shared.didUpdateDownloadProgress(video.id, null, msg)
                                        reportDone()
                                    }
                                }
                            )
                        },
                        onError = { msg ->
                            mainHandler.post {
                                PlayerModel.shared.didUpdateDownloadProgress(video.id, null, msg)
                                reportDone()
                            }
                        },
                        enrichMetadata = false
                    )
                }
            }
        }
    }

    override fun cancelPlaylistImport() {
        PlayerModel.shared.didReceivePlaylistImport(null)
    }

    // ------------------------------------------------------------------
    // Download management
    // ------------------------------------------------------------------

    private fun downloadTrackId(entry: SecureDownloadManager.Entry): String {
        return "m${"secure-download://${entry.id}".toUri().toString().hashCode()}"
    }

    override fun fetchDownloadList() {
        bgExecutor.execute {
            val items = SecureDownloadManager.list(context).map { entry ->
                DownloadInfo(
                    id = downloadTrackId(entry),
                    title = entry.title,
                    artist = entry.artist,
                    bytes = entry.bytes.toDouble(),
                    isVideo = entry.video
                )
            }
            mainHandler.post { PlayerModel.shared.didReceiveDownloadList(skip.lib.Array(items)) }
        }
    }

    override fun deleteDownloadIds(ids: skip.lib.Array<String>) {
        bgExecutor.execute {
            val idSet = ids.map { it }.toHashSet()
            var removed = 0
            SecureDownloadManager.list(context).forEach { entry ->
                if (idSet.contains(downloadTrackId(entry))) {
                    SecureDownloadManager.delete(context, entry)
                    removed++
                }
            }
            if (removed > 0) reloadLibrary()
            mainHandler.post { toast("${removed}件のダウンロードを削除しました") }
        }
    }

    // ------------------------------------------------------------------
    // Audio settings
    // ------------------------------------------------------------------

    override fun setUsbBitPerfectEnabled(enabled: Boolean) {
        val device = UsbOutputPreferences.connectedDevice(context)
        UsbOutputPreferences.setEnabled(context, device, enabled)
        if (enabled) requestUsbDirectPermission()
        else UsbOutputPreferences.resumeOnSystemOutput?.invoke()
        onUsbStateChanged()
    }

    override fun requestUsbDirectPermission() {
        val device = UsbOutputPreferences.connectedDevice(context) ?: return
        UsbOutputPreferences.requestPermission(context, device) { granted ->
            if (!granted) toast("USB DACへのアクセスが許可されていません")
            onUsbStateChanged()
        }
    }

    override fun setUsbHardwareVolumeOnly(enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).edit()
            .putBoolean("usb_hardware_volume_only", enabled).apply()
    }

    override fun setPreferLocalPlaylistAudio(enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).edit()
            .putBoolean("prefer_local_playlist_audio", enabled).apply()
        mainHandler.post { refreshQueuedSources() }
    }

    override fun setGaplessPreferred(enabled: Boolean) {
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putBoolean("gapless_preferred", enabled).apply()
    }

    override fun resumeOnSystemOutput() { UsbOutputPreferences.resumeOnSystemOutput?.invoke() }

    override fun checkAppUpdate() { checkUpdatesHandler?.invoke() }

    override fun exportBackup() { exportBackupHandler?.invoke() }
    override fun importBackup() { importBackupHandler?.invoke() }

    override fun setAIEnabled(enabled: Boolean) {
        DauControl.userEnabled.set(enabled)
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putBoolean("stream_dau_enabled", enabled).apply()
        mainHandler.post { pushDauStatus(controller?.isPlaying == true) }
    }

    override fun setAIStrength(strength: Double) {
        DauControl.strength = strength.toFloat()
        DauControl.autoStrength = false
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putInt("stream_dau_strength", (strength * 100).toInt()).apply()
    }

    override fun setEQEnabled(enabled: Boolean) {
        StreamingDspRuntime.state.enabled = enabled
        StreamingDspRuntime.save(context)
        mainHandler.post { PlayerModel.shared.didUpdateEQ(enabled) }
    }

    override fun setEQPreset(preset: String) {
        val index = when (preset) {
            "bass" -> 1
            "vocal" -> 2
            "bassVocal" -> 3
            "vShape" -> 4
            "clarity" -> 5
            else -> 0
        }
        StreamingDspRuntime.state.applyPreset(index)
        StreamingDspRuntime.save(context)
    }

    override fun setEQGains(gains: skip.lib.Array<Double>) {
        val state = StreamingDspRuntime.state
        for (i in 0..4) {
            state.gains[i] = (if (i < gains.count) gains[i] else 0.0).toFloat()
        }
        StreamingDspRuntime.save(context)
    }

    override fun logDebug(message: String) {
        AppLogger.d("LYRDBG", message)
    }

    override fun setStreamQuality(quality: StreamQuality) {
        val value = when (quality) {
            StreamQuality.high -> 0
            StreamQuality.medium -> 1
            StreamQuality.low -> 2
        }
        context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            .edit().putInt("download_quality", value).apply()
    }

    // ------------------------------------------------------------------
    // State push
    // ------------------------------------------------------------------

    private var queueTimeline: androidx.media3.common.Timeline? = null
    private var queueController: MediaController? = null
    private var cachedQueueItems = emptyList<MediaItem>()
    private var cachedQueue = emptyList<Pair<Int, Track>>()

    fun pushPlayerState(force: Boolean = false) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val track: Track? = item?.let { trackForMediaItem(it) }
        val duration = if (c.duration > 0) c.duration / 1000.0 else track?.duration ?: 0.0
        val timeline = c.currentTimeline
        val queueChanged = force || queueController !== c || queueTimeline !== timeline
        if (queueChanged) {
            queueController = c
            queueTimeline = timeline
            cachedQueueItems = (0 until c.mediaItemCount).map(c::getMediaItemAt)
            cachedQueue = cachedQueueItems.mapIndexedNotNull { index, mediaItem ->
                trackForMediaItem(mediaItem)?.let { index to it }
            }
        }
        val queue = cachedQueue
        if (queueRemoval?.remaining != cachedQueueItems) queueRemoval = null
        val currentIndex = if (cachedQueueItems.isEmpty()) -1 else c.currentMediaItemIndex
        val sleepLabel = PlaybackSleepTimer.label()
        mainHandler.post {
            PlayerModel.shared.didUpdatePlayback(
                current = track,
                isPlaying = c.isPlaying,
                position = if (c.duration > 0) (c.currentPosition / 1000.0).coerceIn(0.0, duration) else 0.0,
                duration = duration,
                isBuffering = c.playbackState == Player.STATE_BUFFERING
            )
            if (queueChanged) PlayerModel.shared.didUpdateQueue(skip.lib.Array(queue.map { it.second }))
            PlayerModel.shared.didUpdateQueueControls(
                indices = skip.lib.Array(queue.map { it.first }),
                currentIndex = currentIndex,
                canUndo = queueRemoval != null,
                sleepTimer = sleepLabel,
            )
            pushDauStatus(c.isPlaying)
            pushOutputInfo()
        }
    }

    private fun pushDauStatus(playing: Boolean) {
        val recentWork = DauControl.lastCompletedAtMs > 0 &&
            android.os.SystemClock.elapsedRealtime() - DauControl.lastCompletedAtMs < 2_000
        val active = playing && DauControl.active && DauControl.inferenceActive && recentWork
        PlayerModel.shared.didUpdateAIRestoration(
            active = active,
            inferenceMs = if (active) DauControl.processingMs.toDouble() else 0.0,
            inferenceCount = if (active && DauControl.modelVersion == DauControl.MODEL_V2)
                DauControl.completedInferenceCount else 0L,
            unavailable = DauControl.userEnabled.get() && DauControl.streamingActive.get() && DauControl.lastError.isNotEmpty(),
        )
    }

    private fun trackForMediaItem(item: MediaItem): Track? {
        val uri = item.localConfiguration?.uri?.toString().orEmpty()
        val videoId = item.mediaMetadata.extras?.getString("source_url")?.let { YtUrlParser.parse(it).videoId }
            ?: Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(uri)?.groupValues?.get(1)
        if (item.mediaId == "YT_STREAM") {
            val vid = videoId ?: uri.substringAfter("ytstream:///").takeIf { it.length == 11 } ?: return null
            return trackIndex["yt:$vid"]?.let { toTrack(it) } ?: YouTubeVideo(
                id = vid,
                title = item.mediaMetadata.title?.toString() ?: "",
                channel = item.mediaMetadata.artist?.toString() ?: "",
                duration = ((item.mediaMetadata.extras?.getLong("duration") ?: 0L) / 1000L).toInt(),
                thumbnailURL = null
            ).let { video ->
                val t = register(
                    MusicItem(
                        id = vid.hashCode().toLong(), title = video.title, artist = video.channel,
                        album = "YouTube", trackNumber = 0, duration = video.duration * 1000L,
                        contentUri = "https://www.youtube.com/watch?v=$vid".toUri(),
                        albumArtUri = null, format = "YT_STREAM"
                    )
                )
                t
            }
        }
        if (item.mediaId == "COMPRESSED_FILE" || item.mediaId == "DOWNLOADED_VIDEO") {
            val entryId = uri.removePrefix("slm://")
            val entry = SecureDownloadManager.list(context).firstOrNull { it.id == entryId } ?: return null
            return trackIndex["m${"secure-download://${entry.id}".toUri().toString().hashCode()}"]?.let { toTrack(it) } ?: downloadedTrack(entry)
        }
        if (uri.startsWith("file:") || uri.startsWith("content:")) {
            return trackIndex["m${uri.hashCode()}"]?.let { toTrack(it) } ?: run {
                val retriever = MediaMetadataRetriever()
                try {
                    context.contentResolver.openFileDescriptor(uri.toUri(), "r")?.use { pfd ->
                        retriever.setDataSource(pfd.fileDescriptor)
                        val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: uri.substringAfterLast('/')
                        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Unknown"
                        val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Unknown"
                        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
                        register(MusicItem(uri.hashCode().toLong(), title, artist, album, 0, duration, uri.toUri(), null, ""))
                    }
                } catch (_: Throwable) { null }
            }
        }
        return null
    }

    private fun pushOutputInfo() {
        val usbOutput = UsbOutputPreferences.connectedDevice(context)
        val deviceName = usbOutput?.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val detail = deviceName ?: if (usbOutput != null) "USB DAC" else "Androidの標準出力"
        val line = when {
            usbOutput != null && BitPerfectStatus.mode.startsWith("USB DIRECT") -> BitPerfectStatus.mode
            else -> "SYSTEM OUTPUT"
        }
        // The DAC's advertised maximum is a capability, not the current rate.
        val rate = BitPerfectStatus.sampleRate.takeIf { it > 0 }?.toDouble() ?: 0.0
        PlayerModel.shared.didUpdateOutput(title = "OUTPUT", detail = detail, line = line, rate = rate, usesPlayerItem = false)
        PlayerModel.shared.didUpdateUSBDiagnostic(BitPerfectStatus.usbDiagnostic)
    }

    private fun pushUSBPreference() {
        val device = UsbOutputPreferences.connectedDevice(context)
        val permissionRequired = device != null && !UsbOutputPreferences.hasPermission(context, device)
        val capability = when {
            device == null -> "USBオーディオ出力機器を接続してください。"
            !permissionRequired -> "USBアクセスは許可済みです。対応形式は再生時に確認します。"
            else -> "USB DACを直接制御するには、アクセスを許可してください。"
        }
        PlayerModel.shared.didUpdateUSBPreference(
            UsbOutputPreferences.isEnabled(context, device), permissionRequired, capability,
        )
    }

    /** Call from USB attach/detach receivers to keep the SIGNAL DECK fresh. */
    fun onUsbStateChanged() {
        mainHandler.post { pushOutputInfo(); pushUSBPreference() }
    }

    /** Push the stored DSP / DAU state into the model once at startup. */
    fun syncModelWithEngine() {
        val dauEnabled = try {
            context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getBoolean("stream_dau_enabled", true)
        } catch (_: Throwable) { true }
        val strength = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getInt("stream_dau_strength", 68) / 100.0
        val eqEnabled = StreamingDspRuntime.state.enabled
        val qualityValue = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE).getInt("download_quality", 0)
        val quality = when (qualityValue) {
            0 -> StreamQuality.high
            1 -> StreamQuality.medium
            else -> StreamQuality.low
        }
        mainHandler.post {
            val display = context.getSharedPreferences("defaults", Context.MODE_PRIVATE)
            PlayerModel.shared.didRestoreDisplaySettings(
                searchYouTube = display.getBoolean("searchStartsOnYouTube", false),
                lyricsSize = Double.fromBits(display.getLong("lyricsFontSize", 15.0.toRawBits())).coerceIn(13.0, 54.0),
            )
            PlayerModel.shared.aiStrength = strength
            PlayerModel.shared.aiRestorationEnabled = dauEnabled
            PlayerModel.shared.didRestoreEqualizer(skip.lib.Array(StreamingDspRuntime.state.gains.map { it.toDouble() }))
            PlayerModel.shared.eqEnabled = eqEnabled
            PlayerModel.shared.streamQuality = quality
            PlayerModel.shared.eqApplied = eqEnabled
            PlayerModel.shared.autoplayRelated = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
                .getBoolean("autoplay_related", false)
            pushUSBPreference()
            val prefs = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
            PlayerModel.shared.usbHardwareVolumeOnly = prefs.getBoolean("usb_hardware_volume_only", true)
            PlayerModel.shared.preferLocalPlaylistAudio = prefs.getBoolean("prefer_local_playlist_audio", true)
            PlayerModel.shared.gaplessPreferred = context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
                .getBoolean("gapless_preferred", false)
            pushDauStatus(controller?.isPlaying == true)
            PlayerModel.shared.didLoadRecommendationUseAccount(
                context.getSharedPreferences("BitPerfectPrefs", Context.MODE_PRIVATE)
                    .getBoolean("recommend_use_account", false)
            )
        }
    }

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    // ------------------------------------------------------------------
    // MediaItem builders (ported from the previous MainActivity)
    // ------------------------------------------------------------------

    fun buildSecureMediaItem(entry: SecureDownloadManager.Entry): MediaItem {
        val meta = ExoMetadata.Builder()
            .setTitle(entry.title)
            .setArtist(entry.artist)
            .setArtworkUri(entry.thumbnail.takeIf { it.isNotEmpty() }?.toUri())
            .setExtras(Bundle().apply {
                putString("source_url", entry.sourceUrl)
                putString("source_format", if (entry.video) "mp4" else "aac")
                putLong("duration", entry.durationSeconds * 1000L)
            })
            .build()
        return MediaItem.Builder()
            .setUri("slm://${entry.id}".toUri())
            .setMediaId(if (entry.video) "DOWNLOADED_VIDEO" else "COMPRESSED_FILE")
            .setMediaMetadata(meta)
            .build()
    }

    fun buildMediaItem(item: MusicItem): MediaItem {
        if (item.format.startsWith("SECURE_", ignoreCase = true)) {
            SecureDownloadManager.list(context).firstOrNull { it.id.hashCode().toLong() == item.id }?.let { return buildSecureMediaItem(it) }
        }
        val ext = item.contentUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val f = item.format.lowercase().ifBlank { detectLocalFormat(item.contentUri, ext) }
        val dsd = f in DSD_EXTENSIONS
        val alac = f == "alac"
        val compressed = f in setOf("mp3", "aac", "opus", "ogg", "vorbis", "wma") || (f == "m4a" && !alac)
        val mid = when {
            dsd -> "DSD_FILE"
            alac -> "ALAC_FILE"
            compressed -> "COMPRESSED_FILE"
            else -> "NORMAL_FILE"
        }
        val extras = Bundle().apply {
            putLong("duration", item.duration)
            putString("source_format", f)
            if (dsd) {
                try {
                    context.contentResolver.openFileDescriptor(item.contentUri, "r")?.use { pfd ->
                        java.io.FileInputStream(pfd.fileDescriptor).use { input ->
                            val fileSize = input.channel.size().takeIf { it > 0L } ?: pfd.statSize
                            DsdParser.parse(input.channel, fileSize)?.let { info ->
                                putInt("dsd_rate", info.sampleRate)
                                putInt("dsd_channels", info.channels)
                                putString("dsd_container", info.container.name)
                                putString("dsd_label", info.dsdLabel)
                                if (item.duration <= 0L) putLong("duration", info.durationMs)
                            }
                        }
                    }
                } catch (_: Throwable) {}
            }
        }
        return MediaItem.Builder().setUri(item.contentUri).setMediaId(mid).setMediaMetadata(
            ExoMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.artist)
                .setAlbumTitle(item.album)
                .setArtworkUri(item.albumArtUri ?: item.contentUri)
                .setExtras(extras)
                .build()
        ).build()
    }

    fun buildStreamMediaItem(result: YtAudioResult, sourceUrl: String = "https://www.youtube.com/watch?v=${result.videoId}"): MediaItem {
        val playbackUrl = result.audioUrl
            .ifEmpty { result.muxedUrl }
            .ifEmpty { result.videoUrl }
        val mime = runCatching { playbackUrl.toUri().getQueryParameter("mime") }.getOrNull().orEmpty()
        val codec = when {
            mime.contains("mp4", true) -> "AAC"
            mime.contains("webm", true) || mime.contains("ogg", true) -> "OPUS"
            mime.contains("mpeg", true) -> "MP3"
            else -> "STREAM"
        }
        val meta = ExoMetadata.Builder().setTitle(result.title).setArtist(result.uploader)
            .setExtras(Bundle().apply {
                putString("source_url", sourceUrl)
                putString("source_format", "stream")
                putString("source_codec", codec)
                putInt("source_bitrate", result.bestBitrate)
                putLong("duration", result.durationSeconds * 1000L)
            })
        if (result.thumbnailUrl.isNotEmpty()) meta.setArtworkUri(result.thumbnailUrl.toUri())
        // Use the ytstream pseudo-URI instead of pinning the resolved googlevideo
        // URL: YouTube revokes pinned CDN URLs within seconds (SABR/PO-token
        // enforcement) and the pinned URL then fails with HTTP 403 mid-stream.
        // With ytstream://, AudioPlaybackService's ResolvingDataSource resolves a
        // fresh URL on every (re)open, so playback survives server-side revokes.
        return applyLocalPreference(MediaItem.Builder().setUri("ytstream:///${result.videoId}").setMediaId("YT_STREAM")
            .setMediaMetadata(meta.build()).build())
    }

    fun buildQueuedStreamMediaItem(song: MusicItem): MediaItem {
        val sourceUrl = song.contentUri.toString()
        val videoId = song.videoIdOrNull().orEmpty()
        val metadata = ExoMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setExtras(Bundle().apply {
                putString("source_url", sourceUrl)
                putString("source_format", "stream")
                putLong("duration", song.duration)
            })
        if (song.albumArtUri != null) metadata.setArtworkUri(song.albumArtUri)
        return applyLocalPreference(MediaItem.Builder()
            .setUri("ytstream:///$videoId")
            .setMediaId("YT_STREAM")
            .setMediaMetadata(metadata.build())
            .build())
    }

    private fun detectLocalFormat(uri: Uri, ext: String): String {
        if (ext != "m4a" && ext != "mp4") return ext
        val key = uri.toString()
        localCodecCache[key]?.let { return it }
        var mime = ""
        try {
            val extractor = android.media.MediaExtractor()
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { extractor.setDataSource(it.fileDescriptor) }
                for (i in 0 until extractor.trackCount) {
                    val trackMime = extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME) ?: continue
                    if (trackMime.startsWith("audio/")) { mime = trackMime.lowercase(); break }
                }
            } finally {
                extractor.release()
            }
        } catch (_: Throwable) {}
        val fourcc = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(1024 * 1024)
                val count = input.read(buffer)
                val text = String(buffer, 0, count.coerceAtLeast(0), Charsets.ISO_8859_1)
                when {
                    text.contains("alac") -> "alac"
                    text.contains("mp4a") -> "aac"
                    else -> ""
                }
            }.orEmpty()
        } catch (_: Throwable) { "" }
        val format = when {
            fourcc == "alac" || mime.contains("alac") -> "alac"
            fourcc == "aac" || mime.contains("mp4a") || mime.contains("aac") -> "aac"
            else -> {
                val codec = try {
                    val parameter = FFmpegKitConfig.getSafParameterForRead(context, uri)
                    FFprobeKit.getMediaInformation(parameter).mediaInformation
                        ?.streams?.firstOrNull { it.type == "audio" }?.codec?.lowercase().orEmpty()
                } catch (_: Throwable) { "" }
                if (codec == "alac") "alac" else if (codec.isNotEmpty()) "aac" else "m4a"
            }
        }
        localCodecCache[key] = format
        return format
    }
}
