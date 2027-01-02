package ussbapkit.module

import skip.lib.*
import skip.lib.Array

import skip.foundation.*


/// Seam between the transpiled UI and the host platform. On Android the app
/// registers a Kotlin subclass at startup; the UI never touches platform APIs
/// directly.
open class PlayerBridge {
    constructor() {
    }

    // MARK: Library data

    open fun reloadLibrary() = Unit

    open fun reloadPlaylists() = Unit

    open fun reloadRecent() = Unit

    // MARK: Playback actions

    open fun select(track: Track, contextTracks: Array<Track>?, autoplay: Boolean) = Unit

    open fun select(track: Track, autoplay: Boolean) = Unit

    open fun enqueue(track: Track) = Unit

    open fun playNext(track: Track) = Unit

    open fun jumpToQueueItem(at: Int) = Unit
    open fun moveQueueItem(from: Int, to: Int) = Unit
    open fun removeQueueItem(at: Int) = Unit
    open fun undoQueueRemoval() = Unit
    open fun queueYouTube(video: YouTubeVideo, next: Boolean) = Unit
    open fun saveYouTubeToPlaylist(video: YouTubeVideo, playlist: PlaylistSummary) = Unit
    open fun setAutoplayRelated(enabled: Boolean) = Unit
    open fun setSleepTimer(minutes: Int) = Unit

    open fun play(tracks: Array<Track>, startingAt: Int) = Unit

    open fun playShuffled(tracks: Array<Track>) = Unit

    open fun togglePlay() = Unit

    open fun play() = Unit

    open fun pause() = Unit

    open fun next() = Unit

    open fun previous() = Unit

    open fun seek(to: Double) = Unit

    open fun setRepeat(enabled: Boolean) = Unit

    // MARK: YouTube

    open fun searchYouTube(query: String) = Unit

    open fun searchYouTube(query: String, mode: String) = Unit

    open fun searchYouTubePlaylists(query: String) = Unit

    open fun refreshPlaylist(id: String) = Unit

    open fun fetchDownloadList() = Unit

    open fun deleteDownloadIds(ids: Array<String>) = Unit

    open fun streamYouTube(video: YouTubeVideo) = Unit

    // MARK: Recommendations

    open fun generateRecommendations(mode: String) = Unit

    open fun saveRecommendationPlaylist() = Unit

    open fun cancelRecommendation() = Unit

    open fun setRecommendationUseAccount(enabled: Boolean) = Unit

    open fun requestYouTubeLogin() = Unit

    // MARK: YouTube account content

    open fun refreshYouTubeAccount(loadMixes: Boolean) = Unit

    open fun loadAccountMixes() = Unit

    open fun loadLikedMusic() = Unit

    open fun playLikedMusic() = Unit

    open fun searchCatalog(query: String, kind: String) = Unit
    open fun loadAccountMixPreview(mix: AccountMix, requireLogin: Boolean = true) = Unit
    open fun setGaplessPreferred(enabled: Boolean) = Unit
    open fun resumeOnSystemOutput() = Unit
    open fun loadSmartPlaylist(rule: String) = Unit
    open fun resumeAlbum(tracks: Array<Track>) = Unit
    open fun pinPlaylist(id: String, name: String) = Unit
    open fun saveSmartSnapshot(name: String, tracks: Array<Track>) = Unit
    open fun editPlaylistTracks(tracks: Array<Track>, sourceID: String, targetID: String?, move: Boolean) = Unit
    open fun checkAppUpdate() = Unit
    open fun exportBackup() = Unit
    open fun importBackup() = Unit
    open fun playAccountPreview(startingAt: Int) = Unit

    open fun playAccountMix(mix: AccountMix) = Unit

    open fun saveLikedMusicPlaylist() = Unit

    open fun downloadYouTube(video: YouTubeVideo, autoplay: Boolean, playlistID: String?) = Unit

    open fun openInYouTube(track: Track) = Unit

    // MARK: Lyrics

    open fun loadLyrics(title: String, artist: String, album: String, duration: Double, force: Boolean) = Unit

    // MARK: Playlists

    open fun createPlaylist(named: String, completion: (PlaylistSummary?) -> Unit) {
        val name = named
        completion(null)
    }

    open fun renamePlaylist(id: String, to: String) = Unit

    open fun deletePlaylist(id: String) = Unit

    open fun add(track: Track, to: String) = Unit

    open fun remove(track: Track, from: String, completion: () -> Unit) {
        val playlistID = from
        completion()
    }

    open fun tracks(in_: String, completion: (Array<Track>) -> Unit) {
        val playlistID = in_
        completion(arrayOf())
    }

    // MARK: Shared links and import

    open fun handleSharedLink(url: String): Boolean = false

    open fun preparePlaylistImport(sourceID: String, videoID: String?) = Unit

    open fun confirmPlaylistImport(request: PlaylistImportRequest, download: Boolean) = Unit

    open fun cancelPlaylistImport() = Unit

    open fun requestAddMusic() = Unit

    // MARK: Audio settings

    open fun setUsbHardwareVolumeOnly(enabled: Boolean) = Unit
    open fun setPreferLocalPlaylistAudio(enabled: Boolean) = Unit

    open fun setUsbBitPerfectEnabled(enabled: Boolean) = Unit

    open fun requestUsbDirectPermission() = Unit

    open fun setAIEnabled(enabled: Boolean) = Unit

    open fun setAIStrength(strength: Double) = Unit

    open fun setEQEnabled(enabled: Boolean) = Unit

    open fun setEQPreset(preset: String) = Unit

    open fun setEQGains(gains: Array<Double>) = Unit

    open fun setStreamQuality(quality: StreamQuality) = Unit

    open fun logDebug(message: String) = Unit

    @androidx.annotation.Keep
    companion object: CompanionClass() {
    }
    open class CompanionClass {
    }
}

/// Registered by the host application at startup.
var sharedPlayerBridge: PlayerBridge? = null

fun registerPlayerBridge(bridge: PlayerBridge?) {
    sharedPlayerBridge = bridge
}
