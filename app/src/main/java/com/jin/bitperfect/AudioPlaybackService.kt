package com.jin.bitperfect

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFprobeKit
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/** Main-thread state shared by the service and its in-process UI bridge. */
internal object PlaybackSleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private var deadline = 0L
    private var stopAtTrackEnd = false
    var pausePlayback: (() -> Unit)? = null
    private val expire = Runnable {
        deadline = 0L
        stopAtTrackEnd = false
        pausePlayback?.invoke()
    }

    fun set(minutes: Int) {
        handler.removeCallbacks(expire)
        deadline = 0L
        stopAtTrackEnd = minutes == -1
        if (minutes in setOf(15, 30, 60)) {
            val delay = minutes * 60_000L
            deadline = android.os.SystemClock.elapsedRealtime() + delay
            handler.postDelayed(expire, delay)
        }
    }

    fun onTrackEnded(): Boolean {
        if (!stopAtTrackEnd) return false
        expire.run()
        return true
    }

    fun label(): String? {
        if (stopAtTrackEnd) return "この曲の終わり"
        if (deadline == 0L) return null
        val milliseconds = (deadline - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0)
        val seconds = (milliseconds + 999) / 1000
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }
}

enum class PlaybackBackend { NONE, EXOPLAYER, FFMPEG }

enum class AlacPlaybackState {
    IDLE,
    PREPARING,
    PLAYING,
    PAUSED,
    STOPPING,
    ERROR
}

@UnstableApi
class AudioPlaybackService : MediaSessionService() {
    companion object {
        const val ACTION_REFRESH_USB_DETECTION = "com.jin.bitperfect.REFRESH_USB_DETECTION"
    }
    private val streamingDsp = StreamingDspController()
    @Volatile private var mainIsPlaying = false
    private var highResAnalyzerThread: Thread? = null
    @Volatile private var highResAnalyzerStop = false
    private var highResAnalyzerSession = 0L
    /** Auto-retry budget per YT_STREAM media item, reset on item transition. */
    private val ytRetryAttempts = mutableMapOf<String, Int>()
    private var retryMediaItem: MediaItem? = null
    private lateinit var systemAudioManager: AudioManager
    @Volatile private var resumeAfterTransientFocusLoss = false
    private val usbAudioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (addedDevices.any(UsbOutputPreferences::isUsbAudio)) refreshUsbDeviceDetection()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            if (removedDevices.any(UsbOutputPreferences::isUsbAudio)) refreshUsbDeviceDetection()
        }
    }

    private data class PcmSpec(val sampleRate: Int, val bitDepth: Int, val channels: Int, val exact: Boolean = false)

    private fun probePcmSpec(inputPath: String): PcmSpec = try {
        val info = FFprobeKit.getMediaInformation(inputPath).mediaInformation
        val stream = info?.streams?.firstOrNull { it.type == "audio" }
        val rate = stream?.sampleRate?.toIntOrNull()?.takeIf { it in 8000..768000 }
        val codec = stream?.codec.orEmpty()
        fun positiveInt(key: String): Int? =
            (stream?.getStringProperty(key)?.toIntOrNull() ?: stream?.getNumberProperty(key)?.toInt())
                ?.takeIf { it > 0 }
        val rawBits = positiveInt("bits_per_raw_sample") ?: positiveInt("bits_per_sample")
            ?: Regex("^pcm_s(16|24|32)(le|be)$").matchEntire(codec)?.groupValues?.get(1)?.toIntOrNull()
        val bits = when (rawBits) { 24 -> 24; 32 -> 32; else -> 16 }
        val channels = positiveInt("channels")
        val lossless = codec in setOf("flac", "alac") || codec.startsWith("pcm_s")
        PcmSpec(rate ?: 44100, bits, channels ?: 2,
            lossless && rawBits in setOf(16, 24, 32) && rate != null && channels != null)
    } catch (t: Throwable) {
        AppLogger.w("FORMAT", "Probe failed; using 44.1k/16", t)
        PcmSpec(44100, 16, 2)
    }

    private var dauProcessor: TemporalDauAudioProcessor? = null
    private var exoPlayer: ExoPlayer? = null
    private var ownsExoTransport = false
    private var mediaSession: MediaSession? = null
    @Volatile private var currentBackend = PlaybackBackend.NONE
    
    // ALAC専用状態管理
    @Volatile private var alacState = AlacPlaybackState.IDLE
    @Volatile private var alacStopRequested = false
    @Volatile private var alacPaused = false
    @Volatile private var currentAlacSessionId = 0L
    
    private var alacPlaybackThread: Thread? = null
    private var bypassAllowsUsb = true
    @Volatile private var ffmpegPositionMs = 0L
    @Volatile private var ffmpegDurationMs = 0L
    private var currentAlacItem: MediaItem? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    // MediaSession は ExoPlayer イベント経由で状態をミラーする。ALAC 状態変化時に手動通知するため保持する。
    private val forwardingListeners = CopyOnWriteArrayList<Player.Listener>()

    override fun onCreate() {
        super.onCreate()
        AppLogger.i("SYSTEM", "Service Created. Independent ALAC State Engine.")
        cleanupTransientCache()
        try {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            listOf(9990, 9991, 9992, 9993, 9994, 9998, 9999).forEach { manager.cancel(it) }
            listOf("bitperfect_debug", "bitperfect_spectrum_diag", "bitperfect_tap_diag", "bitperfect_player_error")
                .forEach { manager.deleteNotificationChannel(it) }
        } catch (_: Throwable) {}
        StreamingDspRuntime.load(this)
        try { YtStreamHelper.init(applicationContext) } catch (t: Throwable) { AppLogger.w("YT", "init in service failed", t) }
        StreamingDspRuntime.controller = streamingDsp
        systemAudioManager = getSystemService(AudioManager::class.java)
        systemAudioManager.registerAudioDeviceCallback(usbAudioCallback, mainHandler)
        refreshUsbDeviceDetection()

        val prefs = getSharedPreferences("BitPerfectPrefs", MODE_PRIVATE)
        DauControl.userEnabled.set(prefs.getBoolean("stream_dau_enabled", true))
        DauControl.strength = prefs.getInt("stream_dau_strength", 68) / 100f
        DauControl.modelVersion = prefs.getInt("stream_dau_model", DauControl.MODEL_V2).coerceIn(DauControl.MODEL_V1, DauControl.MODEL_V2)
        val dauProcessor = TemporalDauAudioProcessor(applicationContext).also { this.dauProcessor = it }

        val factory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                // DAU runs on the standard Android output path.
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dauProcessor))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        
        val routingDataSource = RoutingDataSourceFactory(this)
        val resolvingDataSource = ResolvingDataSource.Factory(routingDataSource) { dataSpec ->
            if (dataSpec.uri.scheme == "ytstream") {
                val videoId = dataSpec.uri.lastPathSegment ?: dataSpec.uri.host.orEmpty()
                val result = try {
                    YtStreamHelper.resolveBlocking(videoId)
                } catch (error: IllegalStateException) {
                    throw java.io.IOException("YouTubeの音声を取得できませんでした", error)
                }
                val url = result.audioUrl
                    .ifEmpty { result.muxedUrl }
                    .ifEmpty { result.videoUrl }
                if (url.isBlank()) throw IllegalStateException("No playable stream URL for $videoId")
                dataSpec.withUri(Uri.parse(url))
            } else {
                dataSpec
            }
        }
        val defaultMediaSourceFactory =
            DefaultMediaSourceFactory(this).setDataSourceFactory(resolvingDataSource)
        val mediaSourceFactory = object : MediaSource.Factory {
            override fun setDrmSessionManagerProvider(
                provider: DrmSessionManagerProvider
            ): MediaSource.Factory {
                defaultMediaSourceFactory.setDrmSessionManagerProvider(provider)
                return this
            }

            override fun setLoadErrorHandlingPolicy(
                policy: LoadErrorHandlingPolicy
            ): MediaSource.Factory {
                defaultMediaSourceFactory.setLoadErrorHandlingPolicy(policy)
                return this
            }

            override fun getSupportedTypes(): IntArray = defaultMediaSourceFactory.supportedTypes

            override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                if (mediaItem.mediaId == "DSD_FILE") {
                    val durationMs = mediaItem.mediaMetadata.extras?.getLong("duration") ?: 0L
                    return DsdMediaSource(mediaItem, durationMs * 1000L)
                }
                return defaultMediaSourceFactory.createMediaSource(mediaItem)
            }
        }
        val basePlayer = ExoPlayer.Builder(this, factory)
            .setMediaSourceFactory(mediaSourceFactory)
            // Hold the CPU and Wi-Fi radio only while ExoPlayer is actively
            // expected to play. This is essential for remote media on devices
            // with aggressive lock-screen/task-switch power management.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(Media3AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(), false)
            .build()
            
        // YouTube/MV video is intentionally unsupported. Disabling the video
        // track keeps muxed MP4 fallbacks audio-only and avoids waking a video
        // decoder in the background.
        basePlayer.trackSelectionParameters = basePlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .build()
        exoPlayer = basePlayer

        val playerWrapper = object : ForwardingPlayer(basePlayer) {
            override fun addListener(listener: Player.Listener) {
                forwardingListeners.add(listener)
                super.addListener(listener)
            }

            override fun removeListener(listener: Player.Listener) {
                forwardingListeners.remove(listener)
                super.removeListener(listener)
            }

            override fun getPlaybackState(): Int {
                return if (currentBackend == PlaybackBackend.FFMPEG) {
                    when(alacState) {
                        AlacPlaybackState.IDLE -> Player.STATE_IDLE
                        AlacPlaybackState.PREPARING -> Player.STATE_BUFFERING
                        AlacPlaybackState.STOPPING -> Player.STATE_ENDED
                        else -> Player.STATE_READY
                    }
                } else super.getPlaybackState()
            }

            override fun getPlayWhenReady(): Boolean {
                return if (currentBackend == PlaybackBackend.FFMPEG) {
                    when (alacState) {
                        AlacPlaybackState.PLAYING, AlacPlaybackState.PREPARING -> !alacPaused
                        else -> false
                    }
                } else super.getPlayWhenReady()
            }

            override fun isPlaying(): Boolean {
                return if (currentBackend == PlaybackBackend.FFMPEG) {
                    alacState == AlacPlaybackState.PLAYING
                } else {
                    super.isPlaying()
                }
            }

            override fun getCurrentPosition(): Long {
                return if (currentBackend == PlaybackBackend.FFMPEG) ffmpegPositionMs else super.getCurrentPosition()
            }

            override fun getDuration(): Long {
                return if (currentBackend == PlaybackBackend.FFMPEG) ffmpegDurationMs else super.getDuration()
            }

            override fun getPlayerError(): PlaybackException? {
                // DSF/DFF are intentionally handled outside ExoPlayer. The
                // platform parser may raise UnrecognizedInputFormatException
                // even though the native DSD engine is playing normally.
                return if (currentBackend == PlaybackBackend.FFMPEG) null else super.getPlayerError()
            }

            override fun play() {
                if (restoredQueuePending) {
                    restoredQueuePending = false
                    configurePlaybackItem(basePlayer.currentMediaItem, basePlayer.currentPosition)
                    if (currentBackend == PlaybackBackend.EXOPLAYER) {
                        basePlayer.prepare()
                        basePlayer.play()
                    }
                    return
                }
                if (currentBackend == PlaybackBackend.FFMPEG) {
                    resumeAlacPlayback()
                } else {
                    super.play()
                }
            }

            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (currentBackend == PlaybackBackend.FFMPEG || restoredQueuePending) {
                    if (playWhenReady) play() else pause()
                } else {
                    super.setPlayWhenReady(playWhenReady)
                }
            }

            override fun pause() {
                if (currentBackend == PlaybackBackend.FFMPEG) {
                    pauseAlacPlayback()
                } else {
                    super.pause()
                }
            }

            override fun seekTo(positionMs: Long) {
                if (currentBackend == PlaybackBackend.FFMPEG) {
                    seekAlacPlayback(positionMs)
                } else {
                    super.seekTo(positionMs)
                }
            }

            override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
                if (currentBackend == PlaybackBackend.FFMPEG) {
                    if (mediaItemIndex != currentMediaItemIndex) {
                        stopBypass()
                        super.seekTo(mediaItemIndex, positionMs)
                    } else {
                        seekAlacPlayback(positionMs)
                    }
                } else {
                    super.seekTo(mediaItemIndex, positionMs)
                }
            }

            override fun seekToNext() {
                if (currentBackend == PlaybackBackend.FFMPEG) stopBypass()
                super.seekToNext()
            }

            override fun seekToPrevious() {
                if (currentBackend == PlaybackBackend.FFMPEG) stopBypass()
                super.seekToPrevious()
            }

            override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) {
                restoredQueuePending = false
                val shuffleBefore = basePlayer.shuffleModeEnabled
                val repeatBefore = basePlayer.repeatMode
                val hasAlac = mediaItems.any { it.mediaId == "ALAC_FILE" }
                val hasDsd = mediaItems.any { it.mediaId == "DSD_FILE" }
                if (hasDsd || hasAlac) {
                    currentBackend = PlaybackBackend.FFMPEG
                }
                super.setMediaItems(mediaItems, startIndex, startPositionMs)
                if (repeatBefore != Player.REPEAT_MODE_OFF) super.setRepeatMode(repeatBefore)
                if (shuffleBefore) {
                    super.setShuffleModeEnabled(true)
                    if (mediaItems.isNotEmpty()) {
                        super.seekTo(startIndex.coerceIn(0, mediaItems.size - 1), startPositionMs)
                    }
                }
            }
        }

        // The system media card uses MediaSession's sessionActivity for a tap
        // on the card body. Without it some OEM SystemUI implementations leave
        // the card non-clickable even though transport buttons still work.
        val openPlayerIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPlayer = PendingIntent.getActivity(
            this,
            1001,
            openPlayerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mediaSession = MediaSession.Builder(this, playerWrapper)
            .setSessionActivity(openPlayer)
            .build()
        PlaybackSleepTimer.pausePlayback = { mediaSession?.player?.pause() }
        UsbOutputPreferences.resumeOnSystemOutput = {
            val item = currentAlacItem
            if (currentBackend == PlaybackBackend.FFMPEG && item != null && bypassAllowsUsb) {
                startBypassPlayback(item, ffmpegPositionMs, alacPaused,
                    if (item.mediaId == "DSD_FILE") 176_400 else null, allowUsb = false)
            }
        }
        setupListeners(basePlayer)
        queueStore.load()?.let { snapshot ->
            restoredQueuePending = true
            basePlayer.setMediaItems(snapshot.items, snapshot.index, snapshot.positionMs)
        }
    }

    private fun configurePlaybackItem(m: MediaItem?, startPositionMs: Long = 0L) {
        stopHighResAnalyzer()
        if (m != retryMediaItem) {
            ytRetryAttempts.clear()
            retryMediaItem = m
        }
        BitPerfectStatus.usbDiagnostic = ""
        val previouslyOwnedTransport = ownsExoTransport
        val wasPaused = previouslyOwnedTransport && alacPaused
        if (m == null) {
            ownsExoTransport = false
            if (previouslyOwnedTransport) exoPlayer?.let { player ->
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
            }
            DauControl.streamingActive.set(false)
            streamingDsp.setStreaming(false)
            stopBypass()
            return
        }

        // Local lossless can use the USB PCM path. Keep compressed
        // playback in Media3 so DAU and the session DSP can run.
        val isAlac = m.mediaId == "ALAC_FILE"
        val isDsd = m.mediaId == "DSD_FILE"
        val isYtStream = m.mediaId == "YT_STREAM"
        val isCompressed = m.mediaId == "COMPRESSED_FILE" || m.mediaId == "DOWNLOADED_VIDEO"
        val isDauEligible = isYtStream || isCompressed
        DauControl.sourceProfile = m.mediaMetadata.extras?.getString("source_format") ?: if(isYtStream)"stream" else "aac"
        DauControl.inferenceActive = false
        DauControl.lastCompletedAtMs = 0L
        DauControl.streamingActive.set(isDauEligible)
        streamingDsp.setStreaming(isDauEligible)
        val usb = UsbOutputPreferences.connectedDevice(this)
        val usbConnected = usb != null
        val localUriText = m.localConfiguration?.uri?.toString()?.lowercase().orEmpty()
        val isLocal = m.localConfiguration?.uri?.scheme in setOf("file", "content")
        val format = m.mediaMetadata.extras?.getString("source_format")?.lowercase()
        val isFlacLocal = isLocal && (format == "flac" || localUriText.endsWith(".flac"))
        val losslessLocal = isLocal && (isFlacLocal || format == "wav" || localUriText.endsWith(".wav") || isAlac)
        val usbEnabled = usb != null && UsbOutputPreferences.isEnabled(this, usb)
        val usbAuthorized = usb != null && UsbOutputPreferences.hasPermission(this, usb)
        val requestUsb = usbEnabled && usbAuthorized && losslessLocal
        BitPerfectStatus.usbDiagnostic = when {
            usbEnabled && !usbAuthorized -> "再生設定でUSB DACへのアクセスを許可してください。"
            usbEnabled && !losslessLocal -> "USB直接出力にはステレオのFLAC・WAV・ALACが必要です。"
            requestUsb -> "音源とDACの形式を確認中です。"
            else -> ""
        }
        val useBypass = isDsd || isAlac || requestUsb ||
            (isFlacLocal && !gaplessEnabled() && isHighResLocal(m.localConfiguration?.uri))
        AppLogger.i("PLAYER", ">>> Transition: ${m.mediaMetadata.title} (ALAC=$isAlac DSD=$isDsd YT=$isYtStream COMPRESSED=$isCompressed USB=$usbConnected bypass=$useBypass)")

        ownsExoTransport = useBypass
        exoPlayer?.let { player ->
            if (ownsExoTransport) player.pause()
            if (ownsExoTransport != previouslyOwnedTransport) {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, ownsExoTransport).build()
            }
        }

        if (isDsd) {
            // DSD is PCM-conversion only: FFmpeg decodes DSF/DFF to
            // 176.4kHz PCM (direct DoP/Native output was removed).
            currentBackend = PlaybackBackend.FFMPEG
            ffmpegDurationMs = m.mediaMetadata.extras?.getLong("duration") ?: 0L
            startBypassPlayback(m, startPositionMs = startPositionMs, startPaused = wasPaused, forcePcmRate = 176_400)
        } else if (useBypass) {
            currentBackend = PlaybackBackend.FFMPEG
            ffmpegDurationMs = m.mediaMetadata.extras?.getLong("duration") ?: 180000
            startBypassPlayback(m, startPositionMs = startPositionMs, startPaused = wasPaused, allowUsb = requestUsb)
        } else {
            currentBackend = PlaybackBackend.EXOPLAYER
            currentAlacItem = null
            BitPerfectStatus.isActive = false
            stopBypass()
            if (previouslyOwnedTransport && !wasPaused) {
                exoPlayer?.prepare()
                exoPlayer?.play()
            }
        }
    }

    private var restoredQueuePending = false
    private val queueStore by lazy { PlaybackQueueStore(this) }
    private val queueFileWorker = Executors.newSingleThreadExecutor()
    private var lastSavedQueue: PlaybackQueueStore.Snapshot? = null
    private val queueSaveRunnable = Runnable { saveQueue() }
    private val queueTicker = object : Runnable {
        override fun run() {
            if (mediaSession?.player?.isPlaying != true) return
            saveQueue()
            mainHandler.postDelayed(this, 5_000)
        }
    }

    private fun updateQueueTicker(playing: Boolean) {
        if (playing) {
            if (!mainHandler.hasCallbacks(queueTicker)) mainHandler.postDelayed(queueTicker, 5_000)
        } else {
            mainHandler.removeCallbacks(queueTicker)
            scheduleQueueSave()
        }
    }

    private var savedQueueTimeline: androidx.media3.common.Timeline? = null
    private var savedQueueStart = -1
    private var savedQueueEntries = emptyList<MediaItem>()

    private fun saveQueue() {
        val player = mediaSession?.player ?: return
        val count = player.mediaItemCount
        val index = player.currentMediaItemIndex.coerceAtLeast(0)
        val start = (index - 100).coerceAtLeast(0)
        val item = player.currentMediaItem
        val album = item?.mediaMetadata?.albumTitle?.toString().orEmpty()
        val uri = item?.localConfiguration?.uri
        val duration = player.duration
        if (!restoredQueuePending && album.isNotBlank() && uri != null && uri.scheme in setOf("file", "content")) {
            val position = player.currentPosition
            if (position >= 2_000 && (duration <= 0 || position < duration - 1_000)) {
                getSharedPreferences("album_resume", MODE_PRIVATE).edit()
                    .putString("uri:$album", uri.toString()).putLong("position:$album", position).apply()
            }
        }
        val timeline = player.currentTimeline
        if (savedQueueTimeline !== timeline || savedQueueStart != start) {
            savedQueueTimeline = timeline
            savedQueueStart = start
            savedQueueEntries = (start until minOf(count, start + 400)).map(player::getMediaItemAt)
        }
        val snapshot = PlaybackQueueStore.Snapshot(
            savedQueueEntries,
            index - start,
            player.currentPosition.coerceAtLeast(0),
        )
        if (lastSavedQueue == snapshot) return
        lastSavedQueue = snapshot
        queueFileWorker.execute { queueStore.save(snapshot) }
    }

    private fun scheduleQueueSave() {
        if (queueFileWorker.isShutdown) return
        mainHandler.removeCallbacks(queueSaveRunnable)
        mainHandler.postDelayed(queueSaveRunnable, 200)
    }

    private fun gaplessEnabled(): Boolean =
        getSharedPreferences("BitPerfectPrefs", MODE_PRIVATE).getBoolean("gapless_preferred", false)

    private var countedIndex = -1
    private var countedUri: String? = null

    private fun recordPlayback(player: Player) {
        val uri = player.currentMediaItem?.localConfiguration?.uri?.toString() ?: return
        val index = player.currentMediaItemIndex
        if (index == countedIndex && uri == countedUri) return
        countedIndex = index
        countedUri = uri
        val prefs = getSharedPreferences("play_counts", MODE_PRIVATE)
        prefs.edit()
            .putInt("count:$uri", (prefs.getInt("count:$uri", 0) + 1).coerceAtMost(1_000_000))
            .putLong("last:$uri", System.currentTimeMillis()).apply()
    }

    private fun configureLocalPreload(p: ExoPlayer) {
        fun isLocalStandard(item: MediaItem?): Boolean {
            if (item == null || item.mediaId == "ALAC_FILE" || item.mediaId == "DSD_FILE") return false
            return item.localConfiguration?.uri?.scheme in setOf("file", "content", "slm")
        }
        val next = p.nextMediaItemIndex.takeIf { it in 0 until p.mediaItemCount }?.let(p::getMediaItemAt)
        val usesUsb = UsbOutputPreferences.connectedDevice(this)?.let {
            UsbOutputPreferences.isEnabled(this, it)
        } == true
        val config = if (gaplessEnabled() && !usesUsb && isLocalStandard(p.currentMediaItem) && isLocalStandard(next)) {
            ExoPlayer.PreloadConfiguration(2_000_000L)
        } else ExoPlayer.PreloadConfiguration.DEFAULT
        if (p.preloadConfiguration.targetPreloadDurationUs != config.targetPreloadDurationUs) {
            p.preloadConfiguration = config
        }
    }

    private fun setupListeners(p: ExoPlayer) {
        p.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                scheduleQueueSave()
                configureLocalPreload(p)
            }
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                scheduleQueueSave()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                mainIsPlaying = isPlaying
                if (currentBackend != PlaybackBackend.FFMPEG) updateQueueTicker(isPlaying)
                if (isPlaying) {
                    recordPlayback(p)
                    mediaSession?.player?.let(::requestStandardAudioFocus)
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && currentBackend != PlaybackBackend.FFMPEG) {
                    PlaybackSleepTimer.onTrackEnded()
                }
            }
            override fun onMediaItemTransition(m: MediaItem?, r: Int) {
                if (r == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || r == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                    PlaybackSleepTimer.onTrackEnded()
                }
                countedIndex = -1
                countedUri = null
                if (!restoredQueuePending) configurePlaybackItem(m, p.currentPosition.coerceAtLeast(0))
                if (p.isPlaying && currentBackend == PlaybackBackend.EXOPLAYER) recordPlayback(p)
                configureLocalPreload(p)
                scheduleQueueSave()
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { streamingDsp.attach(audioSessionId) }
            override fun onPlayerError(error: PlaybackException) {
                val current = p.currentMediaItem
                if (current?.mediaId == "DSD_FILE") {
                    // DSF/DFF have no platform extractor. The actual audio is
                    // produced by the PCM-conversion bypass, so an ExoPlayer
                    // parser error for this media item must not surface as a
                    // user facing playback failure.
                    AppLogger.w("DSD", "ExoPlayer parser error ignored for DSD bypass: ${error.message}")
                    return
                }
                AppLogger.e("PLAYER", "Playback error ${error.errorCodeName}: ${error.message}", error)
                if (current?.mediaId == "YT_STREAM") {
                    val videoId = current.localConfiguration?.uri?.lastPathSegment.orEmpty()
                    if (videoId.isNotEmpty()) {
                        val retryable = error.errorCode in intArrayOf(
                            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                        )
                        val attempts = ytRetryAttempts[videoId] ?: 0
                        if (retryable && p.playWhenReady && attempts < 1) {
                            ytRetryAttempts[videoId] = attempts + 1
                            StreamUrlCache.remove(this@AudioPlaybackService, videoId)
                            val index = p.currentMediaItemIndex
                            val position = p.currentPosition
                            mainHandler.post {
                                if (p.currentMediaItem == current && p.currentMediaItemIndex == index &&
                                    p.playWhenReady && p.playerError === error
                                ) {
                                    p.seekTo(index, position)
                                    p.prepare()
                                }
                            }
                            return
                        }
                    }
                }
                mainHandler.post {
                    val message = if (current?.mediaId == "YT_STREAM") {
                        "この動画の音声を再生できませんでした。もう一度お試しください。"
                    } else error.message ?: "再生できませんでした"
                    android.widget.Toast.makeText(this@AudioPlaybackService, message,
                        android.widget.Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    /**
     * Single reusable AudioFocusRequest. Re-building the request on every
     * track change made each new request steal focus from our own previous
     * request; the stale listener then received AUDIOFOCUS_LOSS and paused
     * the player right after the track change (pausing at ~0 position).
     * Re-requesting the SAME instance while holding focus is a no-op.
     */
    private var focusRequest: AudioFocusRequest? = null

    private fun requestStandardAudioFocus(player: Player) {
        if (Build.VERSION.SDK_INT < 26) return
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(PlatformAudioAttributes.Builder().setUsage(PlatformAudioAttributes.USAGE_MEDIA).setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { change ->
                mainHandler.post {
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS -> player.pause()
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            resumeAfterTransientFocusLoss = player.playWhenReady
                            player.pause()
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> {
                            if (resumeAfterTransientFocusLoss) {
                                resumeAfterTransientFocusLoss = false
                                player.play()
                            }
                        }
                    }
                }
            }
            .build()
            .also { focusRequest = it }
        systemAudioManager.requestAudioFocus(request)
    }

    /** Detection only: keep the USB DAC presence info fresh for the UI. */
    private fun refreshUsbDeviceDetection() {
        val device = UsbOutputPreferences.connectedDevice(this)
        BitPerfectStatus.deviceName = device?.productName?.toString().orEmpty()
        if (device == null) {
            BitPerfectStatus.isActive = false
            BitPerfectStatus.mode = "SYSTEM MIXER"
            BitPerfectStatus.usbDiagnostic = ""
        }
        USSBAPPlayerBridge.get(applicationContext).onUsbStateChanged()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH_USB_DETECTION) refreshUsbDeviceDetection()
        super.onStartCommand(intent, flags, startId)
        // Keep the MediaSession owner around if the OEM temporarily detaches
        // every controller while showing Recents or the lock screen.
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        val isRemotePlayback = player?.currentMediaItem?.mediaId == "YT_STREAM"
        if (isRemotePlayback && (player.playWhenReady || player.playbackState == Player.STATE_BUFFERING)) {
            AppLogger.i("PLAYER", "Task removed while streaming; MediaSession retained")
            return
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun pauseAlacPlayback() {
        if (alacState == AlacPlaybackState.PLAYING || alacState == AlacPlaybackState.PREPARING) {
            val preparing = alacState == AlacPlaybackState.PREPARING
            AppLogger.i("ALAC_SYNC", "Action: PAUSE")
            alacPaused = true
            if (!preparing) alacState = AlacPlaybackState.PAUSED
            // MediaSessionへ状態変更を通知（isPlayingの結果が変わる）
            invalidatePlayerState()
        }
    }

    private fun resumeAlacPlayback() {
        when (alacState) {
            AlacPlaybackState.PAUSED -> {
                alacPaused = false
                alacState = AlacPlaybackState.PLAYING
                invalidatePlayerState()
            }
            AlacPlaybackState.PREPARING -> alacPaused = false
            AlacPlaybackState.IDLE, AlacPlaybackState.STOPPING, AlacPlaybackState.ERROR ->
                currentAlacItem?.let { configurePlaybackItem(it) }
            else -> Unit
        }
    }

    private fun seekAlacPlayback(positionMs: Long) {
        val item = currentAlacItem ?: return
        val clamped = positionMs.coerceAtLeast(0L).let { pos ->
            if (ffmpegDurationMs > 0L) pos.coerceAtMost(ffmpegDurationMs) else pos
        }
        val keepPaused = alacPaused || alacState == AlacPlaybackState.PAUSED
        AppLogger.i("ALAC_SYNC", "Action: SEEK to ${clamped}ms keepPaused=$keepPaused")
        // DSD is PCM-conversion only (176.4kHz), same as the initial playback.
        val dsdRate = if (item.mediaId == "DSD_FILE") 176_400 else null
        startBypassPlayback(item, startPositionMs = clamped, startPaused = keepPaused, forcePcmRate = dsdRate, allowUsb = bypassAllowsUsb)
    }

    private fun invalidatePlayerState(
        seekDiscontinuity: Boolean = false,
        forcedState: Int? = null,
        forcedIsPlaying: Boolean? = null
    ) {
        // ExoPlayer state must be read on the main thread. The ALAC/bypass
        // thread calls this during cleanup, so do both the read and listener
        // delivery in one main-thread runnable.
        val notify = Runnable {
            val player = mediaSession?.player
            val capturedState = forcedState ?: player?.playbackState ?: Player.STATE_IDLE
            val capturedPlaying = forcedIsPlaying ?: (player?.isPlaying ?: false)
            if (currentBackend == PlaybackBackend.FFMPEG) updateQueueTicker(capturedPlaying)
            if (capturedPlaying && player != null) {
                recordPlayback(player)
                if (currentBackend == PlaybackBackend.FFMPEG && ownsExoTransport) requestStandardAudioFocus(player)
            }
            AppLogger.i(
                "ALAC_SYNC",
                "invalidatePlayerState playing=$capturedPlaying state=$capturedState " +
                    "pos=$ffmpegPositionMs seek=$seekDiscontinuity listeners=${forwardingListeners.size}"
            )
            for (listener in forwardingListeners) {
                if (seekDiscontinuity) {
                    @Suppress("DEPRECATION")
                    listener.onPositionDiscontinuity(Player.DISCONTINUITY_REASON_SEEK)
                }
                listener.onPlayWhenReadyChanged(
                    capturedPlaying,
                    Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
                )
                listener.onPlaybackStateChanged(capturedState)
                listener.onIsPlayingChanged(capturedPlaying)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            notify.run()
        } else {
            mainHandler.post(notify)
        }
    }

    private fun scaleUsbPcm(buffer: ByteArray, offset: Int, end: Int, bits: Int, gain: Float) {
        val width = bits / 8
        for (index in offset until end step width) {
            var sample = buffer[index + width - 1].toInt()
            for (byte in width - 2 downTo 0) {
                sample = (sample shl 8) or (buffer[index + byte].toInt() and 0xff)
            }
            val scaled = (sample.toDouble() * gain).toInt()
            for (byte in 0 until width) buffer[index + byte] = (scaled shr (byte * 8)).toByte()
        }
    }

    private fun startBypassPlayback(
        item: MediaItem,
        startPositionMs: Long = 0L,
        startPaused: Boolean = false,
        forcePcmRate: Int? = null,
        allowUsb: Boolean = false,
        usbFallbackReason: String? = null,
        usbStartupRetry: Boolean = true,
        systemOutputRetry: Boolean = true
    ) {
        // 1. 以前のセッションを停止
        stopBypass()
        
        // 2. 新しいセッションの初期化
        currentAlacItem = item
        bypassAllowsUsb = allowUsb
        currentAlacSessionId += 1
        val localSessionId = currentAlacSessionId
        val startOffsetMs = startPositionMs.coerceAtLeast(0L)
        alacStopRequested = false
        alacPaused = startPaused
        alacState = AlacPlaybackState.PREPARING
        ffmpegPositionMs = startOffsetMs
        invalidatePlayerState(seekDiscontinuity = startOffsetMs > 0L || startPaused)
        
        alacPlaybackThread = Thread {
            var audioTrack: AudioTrack? = null
            var pipePath: String? = null
            var directUsb: DirectUsbPcmOutput? = null
            var usbWakeLock: PowerManager.WakeLock? = null
            val mediaAttributes = PlatformAudioAttributes.Builder()
                .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            var pfd: ParcelFileDescriptor? = null
            var tempInput: File? = null
            var ffSession: FFmpegSession? = null
            var writeCount = 0
            var totalWritten = 0L
            var exitReason = "unknown"
            var loopError: Throwable? = null
            var playedPositionMs = startOffsetMs
            var usbConfirmed = false
            var outputFrameBytes = 4

            try {
                AppLogger.i(
                    "ALAC_START",
                    "localSessionId=$localSessionId, currentAlacSessionId=$currentAlacSessionId, " +
                        "alacState=$alacState, alacPaused=$alacPaused, " +
                        "alacStopRequested=$alacStopRequested, currentBackend=$currentBackend, " +
                        "startOffsetMs=$startOffsetMs"
                )
                
                // 3. FFmpeg Pipe
                pipePath = FFmpegKitConfig.registerNewFFmpegPipe(applicationContext)
                val uri = item.localConfiguration?.uri!!
                // FFmpegKit's SAF pseudo path is unreliable for FFmpeg input.
                // Copy the document to a real cache file first; it is removed
                // in cleanupAlac after the session ends.
                val localInput = File(cacheDir, "bypass_input_${localSessionId}.audio")
                tempInput = localInput
                contentResolver.openInputStream(uri)?.use { input ->
                    localInput.outputStream().use { output ->
                        val copyBuffer = ByteArray(128 * 1024)
                        while (!alacStopRequested && localSessionId == currentAlacSessionId) {
                            val count = input.read(copyBuffer)
                            if (count < 0) break
                            output.write(copyBuffer, 0, count)
                        }
                    }
                } ?: error("Cannot open audio file")
                if (alacStopRequested || localSessionId != currentAlacSessionId) return@Thread
                val inputPath = localInput.absolutePath
                val ssArg = if (startOffsetMs > 0L) {
                    "-ss ${startOffsetMs / 1000.0} "
                } else {
                    ""
                }
                
                val sourceSpec = if (forcePcmRate != null) PcmSpec(forcePcmRate, 24, 2) else probePcmSpec(inputPath)
                val sr = sourceSpec.sampleRate
                val usb = if (allowUsb) UsbOutputPreferences.connectedDevice(this) else null
                var diagnostic = usbFallbackReason ?: BitPerfectStatus.usbDiagnostic
                if (allowUsb) {
                    diagnostic = when {
                        usb == null || !UsbOutputPreferences.hasPermission(this, usb) ->
                            "USB DACにアクセスできないため、標準出力を使います。"
                        !sourceSpec.exact || sourceSpec.channels != 2 ->
                            "ステレオ整数PCMの形式を確定できなかったため、標準出力を使います。"
                        else -> {
                            if (alacStopRequested || localSessionId != currentAlacSessionId) return@Thread
                            val result = runCatching { DirectUsbPcmOutput.open(this, usb, sr, sourceSpec.bitDepth) }
                            directUsb = result.getOrNull()
                            result.exceptionOrNull()?.let {
                                AppLogger.w("USB", "Could not start direct USB playback", it)
                                it.message ?: "USB直接出力を開始できませんでした。標準出力を使います。"
                            } ?: "USB DACへのPCM転送を開始しています。"
                        }
                    }
                }
                val direct = directUsb
                if (direct != null) {
                    usbWakeLock = getSystemService(PowerManager::class.java)
                        ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:UsbPcm")
                    if (!alacPaused) usbWakeLock?.acquire()
                }
                val bitDepth = if (direct != null) sourceSpec.bitDepth else 16
                outputFrameBytes = 2 * (bitDepth / 8)
                if (direct == null) {
                    val ch = AudioFormat.CHANNEL_OUT_STEREO
                    val encoding = AudioFormat.ENCODING_PCM_16BIT
                    val format = AudioFormat.Builder().setSampleRate(sr).setChannelMask(ch).setEncoding(encoding).build()
                    val bufferBytes = AudioTrack.getMinBufferSize(sr, ch, encoding)
                    check(bufferBytes > 0) { "Unsupported AudioTrack format: $format" }
                    audioTrack = AudioTrack.Builder().setAudioAttributes(mediaAttributes)
                        .setAudioFormat(format).setBufferSizeInBytes(bufferBytes.coerceAtLeast(4096) * 8)
                        .setTransferMode(AudioTrack.MODE_STREAM).build()
                    check(audioTrack.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack initialization failed" }
                }
                val rawFormat = when (bitDepth) { 24 -> "s24le"; 32 -> "s32le"; else -> "s16le" }
                val rateArg = if (forcePcmRate != null) "-ar $forcePcmRate " else ""
                if (alacStopRequested || localSessionId != currentAlacSessionId) {
                    exitReason = "stop_requested"
                    return@Thread
                }
                // Open the read side before launching FFmpeg. A blocking FIFO open
                // would never return if decoding failed before opening the writer.
                val pcmInput = Os.open(pipePath, OsConstants.O_RDONLY or OsConstants.O_NONBLOCK, 0)
                try {
                    ffSession = FFmpegKit.executeAsync("-y ${ssArg}-i $inputPath -map 0:a:0 -vn -map_metadata -1 -f $rawFormat ${rateArg}-ac 2 $pipePath") { session ->
                        AppLogger.i("FFMPEG", "PCM ${sourceSpec.sampleRate}Hz/${sourceSpec.bitDepth}bit -> ${sr}Hz/${bitDepth}bit result=${session.returnCode}")
                    }

                    val outputTrack = audioTrack
                    BitPerfectStatus.sampleRate = sr
                    BitPerfectStatus.bitDepth = bitDepth
                    BitPerfectStatus.isActive = false
                    BitPerfectStatus.mode = "SYSTEM MIXER"
                    BitPerfectStatus.usbDiagnostic = diagnostic

                    // 6. 再生開始（シーク時に一時停止維持も可）
                    if (alacPaused) {
                        alacState = AlacPlaybackState.PAUSED
                    } else {
                        outputTrack?.play()
                        if (direct == null) alacState = AlacPlaybackState.PLAYING
                    }
                    invalidatePlayerState(seekDiscontinuity = startOffsetMs > 0L)
                    AppLogger.i(
                        "ALAC_LOOP_ENTER",
                        "localSessionId=$localSessionId, currentAlacSessionId=$currentAlacSessionId, " +
                            "alacPaused=$alacPaused, alacStopRequested=$alacStopRequested, startOffsetMs=$startOffsetMs, " +
                            "directUsb=${direct != null}"
                    )

                    run {
                        // PCM frames must stay byte-aligned. 8192-byte reads are
                        // not a multiple of a 6-byte 24-bit stereo frame, which
                        // made every buffer start mid-sample and produced constant
                        // crackle. Read into a frame-aligned accumulator and only
                        // hand complete frames to AudioTrack.
                        val frameBytes = ((bitDepth + 7) / 8) * 2
                        val buffer = ByteArray(frameBytes * 4096)
                        val pcm = if (direct == null) ByteBuffer.allocateDirect(buffer.size) else null
                        var lastProgressAt = android.os.SystemClock.elapsedRealtime()
                        var lastPcmAt = lastProgressAt
                        var lastPlayedFrames = 0L
                        val writeThreshold = if (direct == null) frameBytes else
                            (sr / 50).coerceIn(1, 4096) * frameBytes
                        val playbackPrefs = getSharedPreferences("BitPerfectPrefs", MODE_PRIVATE)
                        var volumeCheckAt = 0L
                        var usbGain = 1f
                        var filled = 0
                        var writeFailed = false
                        while (!alacStopRequested && localSessionId == currentAlacSessionId) {
                            if (alacPaused) {
                                if (usbWakeLock?.isHeld == true) usbWakeLock?.release()
                                if (outputTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) outputTrack.pause()
                                lastProgressAt = android.os.SystemClock.elapsedRealtime()
                                lastPcmAt = lastProgressAt
                                Thread.sleep(10)
                                continue
                            }
                            if (usbWakeLock?.isHeld == false) usbWakeLock?.acquire()
                            if (outputTrack?.playState == AudioTrack.PLAYSTATE_PAUSED) outputTrack.play()

                            val read = if (filled >= writeThreshold) 0 else try {
                                Os.read(pcmInput, buffer, filled, buffer.size - filled)
                            } catch (e: ErrnoException) {
                                if (e.errno == OsConstants.EAGAIN) 0 else throw e
                            }
                            if (read > 0) {
                                filled += read
                                lastPcmAt = android.os.SystemClock.elapsedRealtime()
                            }
                            if (filled < writeThreshold) {
                                val session = checkNotNull(ffSession)
                                if (read <= 0 && session.state.name in setOf("COMPLETED", "FAILED")) {
                                    if (filled < frameBytes) {
                                        exitReason = if (session.returnCode?.value == 0) "pcm_eof" else "pcm_decoder_failed"
                                        break
                                    }
                                } else {
                                    if (android.os.SystemClock.elapsedRealtime() - lastPcmAt >= 5_000L) {
                                        exitReason = "pcm_decoder_stalled"
                                        break
                                    }
                                    if (read <= 0) Thread.sleep(2)
                                    continue
                                }
                            }
                            val frames = filled / frameBytes
                            if (frames <= 0) continue
                            val chunkBytes = frames * frameBytes

                            if (writeCount == 0) {
                                analyzeBytes(buffer, chunkBytes, "ALAC_FIRST_PCM")
                            }
                            feedBypassSpectrum(buffer, chunkBytes, sr, bitDepth)

                            pcm?.clear()
                            pcm?.put(buffer, 0, chunkBytes)?.flip()
                            var offset = 0
                            while (offset < chunkBytes && !alacStopRequested &&
                                localSessionId == currentAlacSessionId && !alacPaused
                            ) {
                                val res = if (direct != null) {
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (now >= volumeCheckAt) {
                                        volumeCheckAt = now + 100
                                        usbGain = if (playbackPrefs.getBoolean("usb_hardware_volume_only", true)) 1f
                                        else if (systemAudioManager.isStreamMute(AudioManager.STREAM_MUSIC)) 0f
                                        else {
                                            val volume = systemAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            val max = systemAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                            (volume.toFloat() / max).coerceIn(0f, 1f)
                                        }
                                    }
                                    if (usbGain < 1f) scaleUsbPcm(buffer, offset, chunkBytes, bitDepth, usbGain)
                                    direct.write(buffer, offset, chunkBytes - offset)
                                } else {
                                    checkNotNull(outputTrack).write(checkNotNull(pcm), pcm.remaining(), AudioTrack.WRITE_NON_BLOCKING)
                                }
                                if (res < 0) {
                                    exitReason = "audiowrite_error(res=$res)"
                                    writeFailed = true
                                    break
                                }
                                offset += res
                                totalWritten += res
                                val now = android.os.SystemClock.elapsedRealtime()
                                val playedFrames = direct?.framesCompleted
                                    ?: (checkNotNull(outputTrack).playbackHeadPosition.toLong() and 0xffffffffL)
                                if (playedFrames > lastPlayedFrames) {
                                    lastPlayedFrames = playedFrames
                                    playedPositionMs = startOffsetMs + playedFrames * 1000L / sr
                                    ffmpegPositionMs = playedPositionMs
                                    lastProgressAt = now
                                    if (direct != null) {
                                        val bitPerfect = usbGain == 1f
                                        if (alacState == AlacPlaybackState.PREPARING && !alacPaused &&
                                            localSessionId == currentAlacSessionId) {
                                            alacState = AlacPlaybackState.PLAYING
                                            invalidatePlayerState()
                                        }
                                        if (!usbConfirmed || BitPerfectStatus.isActive != bitPerfect) {
                                            usbConfirmed = true
                                            BitPerfectStatus.isActive = bitPerfect
                                            BitPerfectStatus.mode = if (bitPerfect) "USB DIRECT · BIT-PERFECT" else "USB DIRECT · SOFTWARE VOLUME"
                                            BitPerfectStatus.usbDiagnostic = if (bitPerfect)
                                                "アプリがUSB DACを占有し、整数PCMを直接送信しています。"
                                            else "Androidのメディア音量に合わせてUSB PCMを減衰しています。"
                                        }
                                    }
                                }
                                if (now - lastProgressAt >= 2_500L) {
                                    BitPerfectStatus.isActive = false
                                    exitReason = "audio_output_stalled_or_disconnected"
                                    writeFailed = true
                                    break
                                }
                                if (res == 0) Thread.sleep(5)
                            }
                            if (writeCount == 0) {
                                AppLogger.i(
                                    "ALAC_FIRST_WRITE",
                                    "requested=$chunkBytes, writeResult=$offset, playState=${outputTrack?.playState}"
                                )
                            }
                            if (writeFailed) break

                            val leftover = filled - offset
                            if (leftover > 0) System.arraycopy(buffer, offset, buffer, 0, leftover)
                            filled = leftover
                            writeCount++
                        }
                        if (outputTrack != null && exitReason.startsWith("pcm_eof") && totalWritten > 0) {
                            val writtenFrames = totalWritten / frameBytes
                            val pendingFrames = (writtenFrames - lastPlayedFrames).coerceAtLeast(0)
                            val drainDeadline = android.os.SystemClock.elapsedRealtime() +
                                (pendingFrames * 1000L / sr + 500L).coerceIn(500L, 2_500L)
                            while (!alacStopRequested && localSessionId == currentAlacSessionId && !alacPaused) {
                                val playedFrames = outputTrack.playbackHeadPosition.toLong() and 0xffffffffL
                                playedPositionMs = startOffsetMs + playedFrames * 1000L / sr
                                if (playedFrames >= writtenFrames ||
                                    android.os.SystemClock.elapsedRealtime() >= drainDeadline) break
                                Thread.sleep(10)
                            }
                        }
                        if (exitReason == "unknown") {
                            exitReason = when {
                                alacStopRequested -> "stop_requested"
                                localSessionId != currentAlacSessionId -> "session_mismatch"
                                else -> "loop_condition_false"
                            }
                        }
                    }
                } finally {
                    runCatching { Os.close(pcmInput) }
                }
            } catch (e: Exception) {
                exitReason = "exception"
                loopError = e
                AppLogger.e("ALAC_LOOP", "Thread Error", e)
                if (localSessionId == currentAlacSessionId) alacState = AlacPlaybackState.ERROR
            } finally {
                var reachedEnd = exitReason.startsWith("pcm_eof") && totalWritten > 0
                val closeError = runCatching { directUsb?.close(if (reachedEnd && !alacStopRequested && localSessionId == currentAlacSessionId) totalWritten / outputFrameBytes else null) }.exceptionOrNull()
                if (usbWakeLock?.isHeld == true) usbWakeLock?.release()
                if (closeError != null) {
                    AppLogger.w("USB", "USB teardown failed", closeError)
                    reachedEnd = false
                    exitReason = "usb_drain_failed"
                }
                val retrySystem = audioTrack != null && systemOutputRetry &&
                    (exitReason.startsWith("audiowrite_error") || exitReason == "audio_output_stalled_or_disconnected")
                val retry = (directUsb != null || retrySystem) && !reachedEnd && !alacStopRequested &&
                    localSessionId == currentAlacSessionId
                val paused = alacPaused
                cleanupAlac(
                    localSessionId,
                    audioTrack,
                    pipePath,
                    pfd,
                    tempInput,
                    ffSession,
                    writeCount,
                    totalWritten,
                    exitReason,
                    loopError,
                    recovering = retry,
                )
                if (retry) {
                    mainHandler.post {
                        if (localSessionId == currentAlacSessionId && !alacStopRequested) {
                            val retryDirect = directUsb != null && usbStartupRetry && !usbConfirmed
                            AppLogger.w("BITPERFECT", "USB playback failed ($exitReason); retryDirect=$retryDirect")
                            startBypassPlayback(item, playedPositionMs, paused, forcePcmRate, allowUsb = retryDirect,
                                usbFallbackReason = if (directUsb != null && !retryDirect)
                                    "USB直接転送が中断されたため、再生位置付近から標準出力に切り替えます。"
                                else usbFallbackReason,
                                usbStartupRetry = false, systemOutputRetry = !retrySystem)
                        }
                    }
                }
            }
        }.apply { name = "AlacThread"; start() }
    }

    /**
     * Remove temp files left behind when a previous process was force-stopped
     * while decoding high-res audio. These files are regenerable and can each
     * be over a hundred megabytes (a 24/96 FLAC copy).
     */
    private fun cleanupTransientCache() {
        val dir = cacheDir ?: return
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) return@forEach
            val name = file.name
            val transient = name.startsWith("bypass_input_") ||
                name.startsWith("analyzer_input_") ||
                name.startsWith("ffmpeg-pipe") ||
                name.startsWith("slm_migrate_") ||
                name.startsWith("secure_playback_") ||
                name.startsWith("yt_dlp_update_") ||
                name == "player_response.json" ||
                name == "ytm_search_response.json" ||
                name == "ytdlp_test.log"
            if (transient) {
                val size = file.length()
                if (file.delete()) freed += size
            }
        }
        if (freed > 0) AppLogger.i("CACHE", "Removed ${freed / 1024 / 1024}MB of stale audio cache")
    }

    private fun stopHighResAnalyzer() {
        highResAnalyzerStop = true
        highResAnalyzerThread?.join(800)
        highResAnalyzerThread = null
    }

    /**
     * DIRECT USB uses the native FLAC engine and therefore never passes PCM
     * through Media3's audio processors. Decode the same file a second time
     * (analysis only, no audio output) so 24/96 local playback still has a
     * live spectrum. This path is best-effort and never affects audio.
     */
    private fun startHighResAnalyzer(item: MediaItem) {
        val uri = item.localConfiguration?.uri ?: return
        val session = System.currentTimeMillis()
        highResAnalyzerSession = session
        highResAnalyzerStop = false
        highResAnalyzerThread = Thread {
            var pipe: String? = null
            var temp: File? = null
            var ff: FFmpegSession? = null
            try {
                val local = File(cacheDir, "analyzer_input_$session.audio")
                contentResolver.openInputStream(uri)?.use { input ->
                    local.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
                } ?: return@Thread
                temp = local
                val spec = probePcmSpec(local.absolutePath)
                pipe = FFmpegKitConfig.registerNewFFmpegPipe(applicationContext)
                ff = FFmpegKit.executeAsync("-y -i ${local.absolutePath} -vn -map_metadata -1 -f s16le -ac 2 $pipe") { }
                FileInputStream(pipe).use { stream ->
                    val buffer = ByteArray(8192)
                    while (!highResAnalyzerStop && session == highResAnalyzerSession) {
                        if (!mainIsPlaying) { Thread.sleep(60); continue }
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        val frames = read / 4
                        if (frames <= 0) continue
                        val source = ByteBuffer.wrap(buffer, 0, read).order(java.nio.ByteOrder.nativeOrder())
                        val left = FloatArray(frames)
                        val right = FloatArray(frames)
                        for (i in 0 until frames) {
                            left[i] = source.short.toFloat() / 32768f
                            right[i] = source.short.toFloat() / 32768f
                        }
                        SpectrumRuntime.offer(left, right, 0, frames, spec.sampleRate)
                    }
                }
            } catch (t: Throwable) {
                AppLogger.w("SPECTRUM", "Direct USB analyzer failed", t)
            } finally {
                ff?.cancel()
                try { pipe?.let { FFmpegKitConfig.closeFFmpegPipe(it) } } catch (_: Throwable) {}
                try { temp?.delete() } catch (_: Throwable) {}
            }
        }.apply { name = "DirectUsbSpectrum"; priority = Thread.MIN_PRIORITY; start() }
    }

    private fun isHighResLocal(uri: Uri?): Boolean {
        if (uri == null) return false
        val retriever = MediaMetadataRetriever()
        return try {
            contentResolver.openFileDescriptor(uri, "r")?.use { retriever.setDataSource(it.fileDescriptor) }
            val rate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
            val bits = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() ?: 0
            rate > 48_000 || bits > 16
        } catch (_: Throwable) {
            false
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    /** The FFmpeg bypass path writes straight to AudioTrack; mirror its PCM
     *  into the shared analyzer so hi-res local playback keeps a live spectrum. */
    private fun feedBypassSpectrum(buffer: ByteArray, size: Int, sampleRate: Int, bitDepth: Int) {
        val bytesPerSample = when (bitDepth) { 16 -> 2; 24 -> 3; 32 -> 4; else -> return }
        val frameBytes = bytesPerSample * 2
        val frames = size / frameBytes
        if (frames <= 0) return
        val source = ByteBuffer.wrap(buffer, 0, size).order(java.nio.ByteOrder.nativeOrder())
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        for (i in 0 until frames) {
            left[i] = readPcmSample(source, bitDepth)
            right[i] = readPcmSample(source, bitDepth)
        }
        SpectrumRuntime.offer(left, right, 0, frames, sampleRate)
    }

    private fun readPcmSample(buffer: ByteBuffer, bitDepth: Int): Float = when (bitDepth) {
        16 -> buffer.short.toFloat() / 32768f
        24 -> {
            val b0 = buffer.get().toInt() and 0xff
            val b1 = buffer.get().toInt() and 0xff
            val b2 = buffer.get().toInt() and 0xff
            val unsigned = b0 or (b1 shl 8) or (b2 shl 16)
            val signed = if (unsigned and 0x800000 != 0) unsigned or -0x1000000 else unsigned
            signed / 8388608f
        }
        32 -> buffer.int.toFloat() / 2147483648f
        else -> 0f
    }

    private fun analyzeBytes(buffer: ByteArray, size: Int, tag: String) {
        var nz = 0; var peak = 0
        for (i in 0 until Math.min(size, 1024)) {
            val v = Math.abs(buffer[i].toInt())
            if (v != 0) nz++
            if (v > peak) peak = v
        }
        AppLogger.i(tag, "Size: $size, NonZero: $nz, Peak: $peak")
    }

    private fun cleanupAlac(
        sessionId: Long,
        track: AudioTrack?,
        pipe: String?,
        pfd: ParcelFileDescriptor?,
        tempInput: File?,
        ffSession: FFmpegSession?,
        writes: Int,
        bytes: Long,
        exitReason: String,
        error: Throwable?,
        recovering: Boolean,
    ) {
        val sessionMismatch = sessionId != currentAlacSessionId
        AppLogger.i(
            "ALAC_LOOP_EXIT",
            "reason=$exitReason, writeCount=$writes, totalWritten=$bytes, " +
                "stopRequested=$alacStopRequested, sessionMismatch=$sessionMismatch, " +
                "localSessionId=$sessionId, currentAlacSessionId=$currentAlacSessionId"
        )
        if (error != null) {
            AppLogger.e("ALAC_LOOP_EXIT", "exception detail", error)
        }
        
        // ローカルリソースの解放
        ffSession?.cancel()
        pipe?.let { FFmpegKitConfig.closeFFmpegPipe(it) }
        try { pfd?.close() } catch (_: Exception) {}
        try { tempInput?.delete() } catch (_: Exception) {}
        try { track?.stop(); track?.release() } catch (_: Exception) {}

        // セッションが一致する場合のみ、共有状態を戻す
        if (sessionId == currentAlacSessionId) {
            val naturalEnd = !alacStopRequested && exitReason.startsWith("pcm_eof") && bytes > 0
            if (naturalEnd) {
                mainHandler.post {
                    if (sessionId != currentAlacSessionId || alacStopRequested) return@post
                    val stopAfterTrack = PlaybackSleepTimer.onTrackEnded()
                    if (ownsExoTransport && !stopAfterTrack) {
                        val player = exoPlayer
                        if (player != null && (player.repeatMode == Player.REPEAT_MODE_ONE ||
                            player.nextMediaItemIndex == player.currentMediaItemIndex)) {
                            configurePlaybackItem(player.currentMediaItem)
                            return@post
                        }
                        if (player != null && player.hasNextMediaItem()) {
                            player.seekToNextMediaItem()
                            return@post
                        }
                    }
                    if (ownsExoTransport) alacState = AlacPlaybackState.STOPPING
                    invalidatePlayerState(forcedState = Player.STATE_ENDED, forcedIsPlaying = false)
                }
            }
            alacState = if (recovering) AlacPlaybackState.PREPARING else AlacPlaybackState.IDLE
            BitPerfectStatus.isActive = false
            BitPerfectStatus.mode = "SYSTEM MIXER"
            BitPerfectStatus.sampleRate = 0
            BitPerfectStatus.bitDepth = 0
            invalidatePlayerState()
        }
    }

    private fun stopBypass() {
        if (alacState != AlacPlaybackState.IDLE) {
            AppLogger.i("ALAC_SYNC", "Requesting Stop Bypass")
            alacStopRequested = true
            alacPlaybackThread?.join(1000)
            alacPlaybackThread = null
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession
    override fun onDestroy() { UsbOutputPreferences.resumeOnSystemOutput = null; mainHandler.removeCallbacks(queueTicker); mainHandler.removeCallbacks(queueSaveRunnable); saveQueue(); queueFileWorker.shutdown(); PlaybackSleepTimer.set(0); PlaybackSleepTimer.pausePlayback = null; stopHighResAnalyzer(); systemAudioManager.unregisterAudioDeviceCallback(usbAudioCallback); DauControl.streamingActive.set(false); streamingDsp.release(); StreamingDspRuntime.controller=null; stopBypass(); exoPlayer?.release(); dauProcessor?.release(); mediaSession?.release(); super.onDestroy() }
}
