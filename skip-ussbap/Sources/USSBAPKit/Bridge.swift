import Foundation


/// Seam between the transpiled UI and the host platform. On Android the app
/// registers a Kotlin subclass at startup; the UI never touches platform APIs
/// directly.
open class PlayerBridge {
    public init() {
    }

    // MARK: Library data

    open func reloadLibrary() {
    }

    open func reloadPlaylists() {
    }

    open func reloadRecent() {
    }

    // MARK: Playback actions

    open func select(_ track: Track, contextTracks: [Track]?, autoplay: Bool) {
    }

    open func select(_ track: Track, autoplay: Bool) {
    }

    open func enqueue(_ track: Track) {
    }

    open func playNext(_ track: Track) {
    }

    open func jumpToQueueItem(at index: Int) {}
    open func moveQueueItem(from index: Int, to destination: Int) {}
    open func removeQueueItem(at index: Int) {}
    open func undoQueueRemoval() {}
    open func queueYouTube(_ video: YouTubeVideo, next: Bool) {}
    open func saveYouTubeToPlaylist(_ video: YouTubeVideo, playlist: PlaylistSummary) {}
    open func setAutoplayRelated(_ enabled: Bool) {}
    open func setSleepTimer(minutes: Int) {}

    open func play(tracks: [Track], startingAt index: Int) {
    }

    open func playShuffled(_ tracks: [Track]) {
    }

    open func togglePlay() {
    }

    open func play() {
    }

    open func pause() {
    }

    open func next() {
    }

    open func previous() {
    }

    open func seek(to seconds: Double) {
    }

    open func setRepeat(_ enabled: Bool) {
    }

    // MARK: YouTube

    open func searchYouTube(_ query: String) {
    }

    open func searchYouTube(_ query: String, mode: String) {
    }

    open func searchYouTubePlaylists(_ query: String) {
    }

    open func refreshPlaylist(_ id: String) {
    }

    open func fetchDownloadList() {
    }

    open func deleteDownloadIds(_ ids: [String]) {
    }

    open func streamYouTube(_ video: YouTubeVideo) {
    }

    // MARK: Recommendations

    open func generateRecommendations(_ mode: String) {
    }

    open func saveRecommendationPlaylist() {
    }

    open func cancelRecommendation() {
    }

    open func setRecommendationUseAccount(_ enabled: Bool) {
    }

    open func requestYouTubeLogin() {
    }

    // MARK: YouTube account content

    open func refreshYouTubeAccount(loadMixes: Bool) {
    }

    open func loadAccountMixes() {
    }

    open func loadLikedMusic() {
    }

    open func playLikedMusic() {
    }

    open func searchCatalog(_ query: String, kind: String) {}
    open func loadAccountMixPreview(_ mix: AccountMix, requireLogin: Bool = true) {}
    open func setGaplessPreferred(_ enabled: Bool) {}
    open func resumeOnSystemOutput() {}
    open func loadSmartPlaylist(_ rule: String) {}
    open func resumeAlbum(_ tracks: [Track]) {}
    open func pinPlaylist(_ id: String, name: String) {}
    open func saveSmartSnapshot(_ name: String, tracks: [Track]) {}
    open func editPlaylistTracks(_ tracks: [Track], sourceID: String, targetID: String?, move: Bool) {}
    open func checkAppUpdate() {}
    open func exportBackup() {}
    open func importBackup() {}
    open func playAccountPreview(startingAt index: Int) {}

    open func playAccountMix(_ mix: AccountMix) {
    }

    open func saveLikedMusicPlaylist() {
    }

    open func downloadYouTube(_ video: YouTubeVideo, autoplay: Bool, playlistID: String?) {
    }

    open func openInYouTube(_ track: Track) {
    }

    // MARK: Lyrics

    open func loadLyrics(title: String, artist: String, album: String, duration: Double, force: Bool) {
    }

    // MARK: Playlists

    open func createPlaylist(named name: String, completion: (PlaylistSummary?) -> Void) {
        completion(nil)
    }

    open func renamePlaylist(_ id: String, to name: String) {
    }

    open func deletePlaylist(_ id: String) {
    }

    open func add(_ track: Track, to playlistID: String) {
    }

    open func remove(_ track: Track, from playlistID: String, completion: () -> Void) {
        completion()
    }

    open func tracks(in playlistID: String, completion: ([Track]) -> Void) {
        completion([])
    }

    // MARK: Shared links and import

    open func handleSharedLink(_ url: String) -> Bool {
        false
    }

    open func preparePlaylistImport(sourceID: String, videoID: String?) {
    }

    open func confirmPlaylistImport(_ request: PlaylistImportRequest, download: Bool) {
    }

    open func cancelPlaylistImport() {
    }

    open func requestAddMusic() {
    }

    // MARK: Audio settings

    open func setUsbHardwareVolumeOnly(_ enabled: Bool) {}
    open func setPreferLocalPlaylistAudio(_ enabled: Bool) {}

    open func setUsbBitPerfectEnabled(_ enabled: Bool) {
    }

    open func requestUsbDirectPermission() {
    }

    open func setAIEnabled(_ enabled: Bool) {
    }

    open func setAIStrength(_ strength: Double) {
    }

    open func setEQEnabled(_ enabled: Bool) {
    }

    open func setEQPreset(_ preset: String) {
    }

    open func setEQGains(_ gains: [Double]) {
    }

    open func setStreamQuality(_ quality: StreamQuality) {
    }

    open func logDebug(_ message: String) {
    }
}

/// Registered by the host application at startup.
public var sharedPlayerBridge: PlayerBridge? = nil

public func registerPlayerBridge(_ bridge: PlayerBridge?) {
    sharedPlayerBridge = bridge
}
