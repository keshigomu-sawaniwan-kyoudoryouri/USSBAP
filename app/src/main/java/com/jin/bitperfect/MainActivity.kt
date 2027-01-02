package com.jin.bitperfect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import org.schabi.newpipe.extractor.NewPipe
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import ussbapkit.module.ArtworkCache
import ussbapkit.module.ArtworkCacheShared
import ussbapkit.module.Track
import ussbapkit.module.USSBAPRootView
import ussbapkit.module.registerPlayerBridge

/**
 * Compose host for the transpiled SwiftUI UI (USSBAPKit). All platform work
 * is delegated to [USSBAPPlayerBridge]; this activity wires intents (shared
 * links, crash reports) and the SAF folder picker into the bridge.
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_PLAY_PLAYLIST = "com.jin.bitperfect.action.PLAY_PLAYLIST"
        const val EXTRA_PLAYLIST_ID = "playlist_id"
        const val EXTRA_SHORTCUT_TOKEN = "shortcut_token"
    }

    private var pendingShortcutPlaylistId: String? = null
    private var playbackConnected = false

    private fun playPendingShortcut() {
        val id = pendingShortcutPlaylistId ?: return
        pendingShortcutPlaylistId = null
        bridge.playPinnedPlaylist(id)
    }

    private val bridge by lazy { USSBAPPlayerBridge.get(this) }

    private val appUpdates: AppUpdateController by lazy { AppUpdateController(this) { installSettingsLauncher.launch(it) } }
    private val installSettingsLauncher: androidx.activity.result.ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            appUpdates.onInstallSettingsReturned()
        }
    private val checkUpdatesFromSettings: () -> Unit = { appUpdates.check(manual = true) }

    private val addMusicLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            bridge.onFolderPicked(uri)
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) runBackup { AppBackup.write(applicationContext, uri); "バックアップを保存しました" }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runBackup(restore = true) {
                val count = bridge.restoreBackup(uri)
                "設定を復元し、プレイリストを${count}件追加しました"
            }
        }

    private fun runBackup(restore: Boolean = false, action: () -> String) {
        Thread {
            val result = runCatching(action)
            runOnUiThread {
                if (result.isSuccess && restore) {
                    StreamingDspRuntime.load(applicationContext)
                    StreamingDspRuntime.controller?.apply(StreamingDspRuntime.state)
                    DauControl.userEnabled.set(getSharedPreferences("BitPerfectPrefs", MODE_PRIVATE)
                        .getBoolean("stream_dau_enabled", true))
                    bridge.syncModelWithEngine()
                    bridge.reloadPlaylists()
                }
                Toast.makeText(this, result.getOrElse {
                    it.message ?: "バックアップを処理できませんでした"
                }, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private val usbConnectionEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            bridge.onUsbStateChanged()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        androidx.core.content.ContextCompat.registerReceiver(this, usbConnectionEvents, IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        initYouTubeStack()
        registerPlayerBridge(bridge)
        ArtworkCacheShared = USSBAPArtworkCache(this)
        USSBAPPlayerBridge.checkUpdatesHandler = checkUpdatesFromSettings
        USSBAPPlayerBridge.folderPickerHandler = { addMusicLauncher.launch(null) }
        USSBAPPlayerBridge.exportBackupHandler = { exportBackupLauncher.launch("USSBAP-backup.json") }
        USSBAPPlayerBridge.importBackupHandler = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) }

        // Seed the model with the persisted engine state.
        bridge.syncModelWithEngine()
        bridge.rescanSavedFolder()

        setContent {
            val saveableStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            saveableStateHolder.SaveableStateProvider(true) {
                SkipPresentationRoot()
                androidx.compose.runtime.SideEffect { saveableStateHolder.removeState(true) }
            }
        }

        checkForCrash()
        handleIntent(intent)
        if (savedInstanceState == null) appUpdates.check(manual = false)
    }

    /** NewPipe/yt-dlp/stream-cache bootstrap, mirroring the previous host. */
    private fun initYouTubeStack() {
        try {
            YtStreamHelper.init(this)
        } catch (e: Exception) {
            AppLogger.w("UI", "YtStreamHelper.init failed", e)
        }
        try {
            YtDlp.init(applicationContext)
        } catch (e: Exception) {
            AppLogger.w("UI", "YtDlp init failed", e)
        }
        try {
            val loc = if (Build.VERSION.SDK_INT >= 24) resources.configuration.locales[0]
            else resources.configuration.locale
            NewPipe.init(OkHttpDownloader(), org.schabi.newpipe.extractor.localization.Localization.fromLocale(loc))
        } catch (e: Exception) {
            try {
                NewPipe.init(OkHttpDownloader(), org.schabi.newpipe.extractor.localization.Localization.DEFAULT)
            } catch (e2: Exception) {
                AppLogger.w("UI", "NewPipe init failed", e2)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            appUpdates.check(manual = false)
        }
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        appUpdates.resumePendingDownload()
        bridge.onUsbStateChanged()
        bridge.attach(this) {
            playbackConnected = true
            bridge.pushPlayerState(force = true)
            playPendingShortcut()
        }
    }

    override fun onDestroy() {
        unregisterReceiver(usbConnectionEvents)
        if (USSBAPPlayerBridge.checkUpdatesHandler === checkUpdatesFromSettings) {
            USSBAPPlayerBridge.checkUpdatesHandler = null
        }
        appUpdates.close()
        if (isFinishing) {
            USSBAPPlayerBridge.exportBackupHandler = null
            USSBAPPlayerBridge.importBackupHandler = null
            bridge.detach()
        }
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_PLAY_PLAYLIST) {
            val id = intent.getStringExtra(EXTRA_PLAYLIST_ID) ?: return
            val token = getSharedPreferences("playlist_shortcuts", MODE_PRIVATE).getString(id, null)
            if (token == null || token != intent.getStringExtra(EXTRA_SHORTCUT_TOKEN)) return
            pendingShortcutPlaylistId = id
            intent.action = Intent.ACTION_MAIN
            if (playbackConnected) playPendingShortcut()
            return
        }
        if (intent?.action != Intent.ACTION_SEND) return
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val handled = bridge.handleSharedLink(sharedText)
        if (!handled) Toast.makeText(this, getString(R.string.yt_url_unsupported), Toast.LENGTH_LONG).show()
    }

    private fun checkForCrash() {
        if (!CrashReporter.hasCrash(this)) return
        val reportFile = CrashReporter.getLatestReport(this) ?: return
        try {
            CrashReporter.deleteReports(this)
        } catch (_: Exception) {}
        Toast.makeText(this, "前回のクラッシュを検出しました (ログ: AppLogger)", Toast.LENGTH_LONG).show()
    }
}

/**
 * Artwork cache adapter: resolves artwork URIs (album art or YT thumbnails)
 * to a downscaled bitmap and hands it to the UI as a [skip.ui.UIImage].
 */
internal fun artworkQuality(): String =
    skip.foundation.UserDefaults.standard.string(forKey = "artworkQuality") ?: "high"

class USSBAPArtworkCache(private val context: android.content.Context) : ArtworkCache() {

    private val lru = object : android.util.LruCache<String, android.graphics.Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.allocationByteCount
    }
    private val encoded = android.util.LruCache<String, skip.foundation.Data>(48)
    private val diskDir by lazy { java.io.File(context.filesDir, "artwork-cache-v2").apply { mkdirs() } }
    private val prefetchExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "ArtworkPrefetch").apply { isDaemon = true }
    }

    // Fixed decode sizes so repeated calls hit the LRU instead of decoding a
    // fresh bitmap per row size.
    private fun bucket(maxPixel: Double): Int {
        val limit = when (artworkQuality()) {
            "low" -> 384
            "standard" -> 768
            else -> 1280
        }
        val wanted = (maxPixel * context.resources.displayMetrics.density).toInt().coerceIn(1, limit)
        return listOf(96, 160, 256, 384, 512, 768, 1024, 1280).firstOrNull { it >= wanted } ?: limit
    }

    override fun image(for_: Track, maxPixel: Double): skip.ui.UIImage? {
        val side = bucket(maxPixel)
        val source = USSBAPPlayerBridge.get(context).artworkUri(forTrack = for_)
        if (source != null) {
            val key = "${source}_$side"
            lru.get(key)?.let { return toImage(it, key) }
            decode(source, side)?.let { bitmap ->
                lru.put(key, bitmap)
                return toImage(bitmap, key)
            }
        }
        // Local library files carry the cover embedded in the audio file (or
        // as a cover image beside it); the library scan does not record that,
        // so extract it here.
        val local = USSBAPPlayerBridge.get(context).localContentUri(forTrack = for_) ?: return null
        val key = "emb_${local}_$side"
        lru.get(key)?.let { return toImage(it, key) }
        decodeEmbedded(local, side)?.let { bitmap ->
            lru.put(key, bitmap)
            return toImage(bitmap, key)
        }
        return null
    }

    /** Background warm-up of the on-disk artwork cache for library rows. */
    fun prefetch(uris: List<Uri>) {
        prefetchExecutor.execute {
            for (uri in uris) {
                try {
                    if (diskFile(uri).exists()) continue
                    decodeEmbedded(uri, 512) ?: continue
                } catch (_: Throwable) {}
                if (Thread.currentThread().isInterrupted) return@execute
            }
        }
    }

    private fun diskFile(uri: Uri): java.io.File =
        java.io.File(diskDir, Integer.toHexString(uri.toString().hashCode()) + ".jpg")

    /** Embedded artwork (FLAC/MP3/M4A picture) or a cover file in the same folder. */
    private fun decodeEmbedded(uri: Uri, maxPixel: Int): android.graphics.Bitmap? = try {
        // The extracted cover is expensive to obtain (full FLAC parse), so a
        // small on-disk cache makes repeat reads (list rows, recompositions)
        // nearly free.
        val disk = diskFile(uri)
        if (disk.exists()) {
            decodeBytes(disk.readBytes(), maxPixel)
        } else {
            val retriever = android.media.MediaMetadataRetriever()
            val bytes = try {
                retriever.setDataSource(context, uri)
                retriever.embeddedPicture
            } catch (_: Throwable) {
                null
            } finally {
                try { retriever.release() } catch (_: Throwable) {}
            }
            if (bytes != null) {
                decodeBytes(bytes, maxPixel)?.also { storeDisk(disk, bytes) }
            } else {
                // Cover file beside the track (folder.jpg / cover.jpg / ...). The
                // library URIs are documents-provider paths such as
                // .../document/primary%3AMusic%2FAlbum%2F01+Song.flac, so the
                // sibling cover is the same document path without the file name.
                val segment = uri.lastPathSegment ?: return null
                if (!segment.contains("%2F")) return null
                val names = listOf("folder.jpg", "cover.jpg", "folder.png", "cover.png", "album.jpg", "art.jpg")
                for (name in names) {
                    val coverUri = Uri.parse(
                        "content://com.android.externalstorage.documents/document/" +
                            segment.substringBeforeLast("%2F") + "%2F" + name
                    )
                    val coverBytes = try {
                        context.contentResolver.openInputStream(coverUri)?.use { it.readBytes() }
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    decodeBytes(coverBytes, maxPixel)?.let { bitmap ->
                        storeDisk(disk, coverBytes)
                        return bitmap
                    }
                }
                null
            }
        }
    } catch (_: Throwable) {
        null
    }

    private fun storeDisk(disk: java.io.File, original: ByteArray) {
        if (original.size > 8 * 1024 * 1024 || disk.isFile) return
        val temp = runCatching { java.io.File.createTempFile("cover-", ".tmp", disk.parentFile) }.getOrNull() ?: return
        try {
            temp.writeBytes(original)
            temp.renameTo(disk)
        } catch (_: java.io.IOException) {
        } finally {
            temp.delete()
        }
    }

    private fun decode(uri: Uri, maxPixel: Int): android.graphics.Bitmap? = try {
        if (uri.scheme == "http" || uri.scheme == "https") {
            // Handled by the bridge's pre-downloaded artwork file; http reads
            // are not allowed on the main thread.
            null
        } else {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            decodeBytes(bytes, maxPixel)
        }
    } catch (_: Throwable) {
        null
    }

    private fun decodeBytes(bytes: ByteArray, maxPixel: Int): android.graphics.Bitmap? {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        if (largest > 0) {
            while (largest / (sample * 2) >= maxPixel) sample *= 2
        }
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val side = maxOf(bitmap.width, bitmap.height)
        if (side <= maxPixel) return bitmap
        val ratio = maxPixel.toDouble() / side
        return android.graphics.Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1), true,
        ).also { if (it !== bitmap) bitmap.recycle() }
    }

    private fun toImage(bitmap: android.graphics.Bitmap, cacheKey: String): skip.ui.UIImage? {
        encoded.get(cacheKey)?.let { return skip.ui.UIImage(it) }
        val out = java.io.ByteArrayOutputStream()
        if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 96, out)) return null
        val data = skip.foundation.Data(out.toByteArray())
        encoded.put(cacheKey, data)
        return try {
            skip.ui.UIImage(data)
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Mirrors the Skip app template's PresentationRootView: supplies the SkipUI
 * presentation environment (color scheme, safe areas, UIApplication launch)
 * around the transpiled RootView.
 */
@androidx.compose.runtime.Composable
private fun SkipPresentationRoot() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    skip.ui.PresentationRoot(
        defaultColorScheme = if (dark) skip.ui.ColorScheme.dark else skip.ui.ColorScheme.light,
        context = skip.ui.ComposeContext()
    ) { ctx ->
        val contentContext = ctx.content()
        androidx.compose.foundation.layout.Box(
            modifier = ctx.modifier.fillMaxSize(),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            ussbapkit.module.USSBAPRootView().Compose(contentContext)
        }
    }
}
