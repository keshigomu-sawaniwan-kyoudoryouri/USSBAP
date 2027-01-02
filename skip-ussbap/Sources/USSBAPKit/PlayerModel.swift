import Combine
import Foundation


/// UI-facing player state. All platform work happens through
/// `PlayerBridge`; this class holds the observable state the SwiftUI views
/// render and the callbacks the host pushes updates through.
public final class PlayerModel: ObservableObject {
    @Published private(set) var library: [Track] = []
    @Published private(set) var current: Track?
    @Published private(set) var isPlaying = false
    @Published private(set) var position: Double = 0
    @Published private(set) var duration: Double = 0
    @Published private(set) var isLoadingLibrary = false
    @Published private(set) var recentTracks: [Track] = []
    @Published private(set) var playlists: [PlaylistSummary] = []
    @Published private(set) var queueTracks: [Track] = []
    @Published private(set) var queueIndices: [Int] = []
    @Published private(set) var queueCurrentIndex = -1
    @Published private(set) var canUndoQueueRemoval = false
    @Published private(set) var sleepTimerLabel: String?
    @Published public var autoplayRelated = UserDefaults.standard.bool(forKey: "autoplayRelated") {
        didSet {
            if oldValue != autoplayRelated {
                UserDefaults.standard.set(autoplayRelated, forKey: "autoplayRelated")
                sharedPlayerBridge?.setAutoplayRelated(autoplayRelated)
            }
        }
    }

    func saveYouTubeToPlaylist(_ video: YouTubeVideo, playlist: PlaylistSummary) {
        sharedPlayerBridge?.saveYouTubeToPlaylist(video, playlist: playlist)
    }
    @Published private(set) var accountPreview: [YouTubeVideo] = []
    @Published private(set) var accountPreviewLoading = false
    @Published private(set) var accountPreviewError: String?
    private var accountPreviewID: String?

    func jumpToQueueItem(at index: Int) { sharedPlayerBridge?.jumpToQueueItem(at: index) }
    func moveQueueItem(from index: Int, to destination: Int) {
        sharedPlayerBridge?.moveQueueItem(from: index, to: destination)
    }
    func removeQueueItem(at index: Int) { sharedPlayerBridge?.removeQueueItem(at: index) }
    func undoQueueRemoval() { sharedPlayerBridge?.undoQueueRemoval() }
    func queueYouTube(_ video: YouTubeVideo, next: Bool) {
        sharedPlayerBridge?.queueYouTube(video, next: next)
    }
    func setSleepTimer(minutes: Int) { sharedPlayerBridge?.setSleepTimer(minutes: minutes) }

    public func didUpdateQueueControls(indices: [Int], currentIndex: Int, canUndo: Bool, sleepTimer: String?) {
        if queueIndices != indices { queueIndices = indices }
        if queueCurrentIndex != currentIndex { queueCurrentIndex = currentIndex }
        if canUndoQueueRemoval != canUndo { canUndoQueueRemoval = canUndo }
        if sleepTimerLabel != sleepTimer { sleepTimerLabel = sleepTimer }
    }

    @Published private(set) var catalogResults: [AccountMix] = []
    @Published private(set) var catalogQuery = ""
    @Published private(set) var catalogKind = ""
    @Published private(set) var catalogLoading = false
    @Published private(set) var catalogError: String?

    func searchCatalog(_ query: String, kind: String) {
        catalogQuery = query
        catalogKind = kind
        catalogLoading = true
        catalogResults = []
        catalogError = nil
        sharedPlayerBridge?.searchCatalog(query, kind: kind)
    }

    public func didSearchCatalog(query: String, kind: String, results: [AccountMix], error: String?) {
        guard catalogQuery == query, catalogKind == kind else { return }
        catalogLoading = false
        catalogResults = results
        catalogError = error
    }

    func loadAccountMixPreview(_ mix: AccountMix, requireLogin: Bool = true) {
        accountPreviewID = mix.id
        accountPreview = []
        accountPreviewLoading = true
        accountPreviewError = nil
        sharedPlayerBridge?.loadAccountMixPreview(mix, requireLogin: requireLogin)
    }

    public func didLoadAccountMixPreview(id: String, videos: [YouTubeVideo], error: String?) {
        guard accountPreviewID == id else { return }
        accountPreviewLoading = false
        accountPreview = videos
        accountPreviewError = error
    }

    func playAccountPreview(startingAt index: Int) {
        sharedPlayerBridge?.playAccountPreview(startingAt: index)
    }

    @Published private(set) var youtubeResults: [YouTubeVideo] = []
    @Published private(set) var isSearchingYouTube = false
    @Published private(set) var youtubeSearchError: String?

    @Published private(set) var isSearchingYouTubePlaylists = false
    @Published private(set) var youtubePlaylists: [YouTubePlaylist] = []
    @Published private(set) var youtubePlaylistError: String?

    @Published private(set) var recommendResults: [YouTubeVideo] = []
    @Published private(set) var isGeneratingRecommendations = false
    @Published private(set) var recommendError: String?
    @Published private(set) var recommendProgress: String?
    @Published private(set) var recommendMode: String = "myMix"
    /// Whether personalized requests may use the logged-in cookie (persisted host-side).
    @Published private(set) var recommendUseAccount = false

    @Published private(set) var likedMusic: [YouTubeVideo] = []
    @Published private(set) var isLoadingLikedMusic = false
    @Published private(set) var likedMusicError: String?

    // MARK: YouTube account (cookie login)
    @Published private(set) var isYouTubeLoggedIn = false
    @Published private(set) var youtubeAccount: YouTubeAccount?
    @Published private(set) var youtubeAccountWarning: String?
    @Published private(set) var isCheckingYouTubeAccount = false
    @Published private(set) var accountMixes: [AccountMix] = []
    @Published private(set) var isLoadingAccountMixes = false
    @Published private(set) var accountMixesError: String?
    @Published private(set) var isLoadingAccountContent = false
    @Published private(set) var accountContentProgress: String?
    @Published private(set) var accountContentError: String?
    @Published private(set) var isSavingLikedMusic = false

    @Published private(set) var downloadList: [DownloadInfo] = []

    @Published private(set) var downloadProgress: [String: Double] = [:]
    @Published private(set) var downloadErrors: [String: String] = [:]
    private var downloadRequests: [String: YouTubeVideo] = [:]

    func downloadTitle(_ id: String) -> String { downloadRequests[id]?.title ?? id }
    func canRetryDownload(_ id: String) -> Bool { downloadRequests[id] != nil }
    func retryDownload(_ id: String) {
        if let video = downloadRequests[id] { downloadYouTube(video, autoplay: false) }
    }
    @Published private(set) var isBufferingStream = false

    @Published private(set) var pendingPlaylistImport: PlaylistImportRequest?
    @Published private(set) var playlistImportProgress: String?

    @Published private(set) var lyrics: LyricsResult?
    @Published private(set) var lyricsState: LyricsState = .idle

    @Published var importMessage: String?
    @Published var showNowPlaying = false

    @Published var repeatEnabled: Bool = false {
        didSet {
            if oldValue != repeatEnabled {
                UserDefaults.standard.set(repeatEnabled, forKey: "repeatEnabled")
                sharedPlayerBridge?.setRepeat(repeatEnabled)
            }
        }
    }
    /// Base font size (pt) for the lyrics view; adjustable in Settings.
    @Published var searchStartsOnYouTube = UserDefaults.standard.bool(forKey: "searchStartsOnYouTube") {
        didSet { UserDefaults.standard.set(searchStartsOnYouTube, forKey: "searchStartsOnYouTube") }
    }

    @Published public var lyricsFontSize: Double = 15.0 {
        didSet {
            if oldValue != lyricsFontSize {
                UserDefaults.standard.set(lyricsFontSize, forKey: "lyricsFontSize")
            }
        }
    }

    @Published public var streamQuality: StreamQuality = .saved {
        didSet {
            if oldValue != streamQuality {
                streamQuality.save()
                sharedPlayerBridge?.setStreamQuality(streamQuality)
            }
        }
    }

    @Published public var aiRestorationEnabled: Bool {
        didSet {
            if oldValue != aiRestorationEnabled {
                UserDefaults.standard.set(aiRestorationEnabled, forKey: "dauEnabled")
                sharedPlayerBridge?.setAIEnabled(aiRestorationEnabled)
            }
        }
    }

    @Published public var aiStrength: Double {
        didSet {
            UserDefaults.standard.set(aiStrength, forKey: "dauStrength")
            sharedPlayerBridge?.setAIStrength(aiStrength)
        }
    }

    @Published private(set) var aiRestorationStatus: AIRestorationStatus = .bypassed
    @Published private(set) var aiInferenceMs: Double = 0

    @Published public var eqEnabled: Bool {
        didSet {
            if oldValue != eqEnabled {
                UserDefaults.standard.set(eqEnabled, forKey: "eqEnabled")
                sharedPlayerBridge?.setEQEnabled(eqEnabled)
            }
        }
    }

    @Published private(set) var eqPreset: EQPreset = .flat
    @Published var eqGains: [Double] = [0.0, 0.0, 0.0, 0.0, 0.0] {
        didSet {
            sharedPlayerBridge?.setEQGains(eqGains)
            UserDefaults.standard.set(eqGains.map({ String(format: "%.1f", $0) }).joined(separator: ","), forKey: "eqGainsText")
        }
    }

    func selectEQPreset(_ preset: EQPreset) {
        guard preset != .custom else { return }
        eqPreset = preset
        eqGains = preset.gains
        UserDefaults.standard.set(preset.rawValue, forKey: "eqPreset")
    }

    func setEQGain(at index: Int, value: Double) {
        guard eqGains.indices.contains(index) else { return }
        let clamped = min(max(value, EqualizerBand.lower),
                           EqualizerBand.upper)
        let stepped = (clamped / EqualizerBand.step).rounded() * EqualizerBand.step
        guard abs(eqGains[index] - stepped) > 0.0001 else { return }
        eqPreset = .custom
        UserDefaults.standard.set(EQPreset.custom.rawValue, forKey: "eqPreset")
        eqGains[index] = stepped
    }

    var eqPreampDB: Double {
        let boost = max(0.0, eqGains.max() ?? 0.0)
        return boost == 0.0 ? 0.0 : -boost
    }

    var dspEnabled: Bool {
        eqApplied || aiRestorationStatus == .active
    }

    @Published private(set) var usbPermissionRequired = false

    func requestUsbDirectPermission() { sharedPlayerBridge?.requestUsbDirectPermission() }
    @Published private(set) var usbCapability = ""
    @Published private(set) var usbDiagnostic = ""

    public func didUpdateUSBDiagnostic(_ diagnostic: String) {
        if usbDiagnostic != diagnostic { usbDiagnostic = diagnostic }
    }
    @Published public var usbHardwareVolumeOnly = true {
        didSet { if oldValue != usbHardwareVolumeOnly { sharedPlayerBridge?.setUsbHardwareVolumeOnly(usbHardwareVolumeOnly) } }
    }
    @Published public var preferLocalPlaylistAudio = true {
        didSet { if oldValue != preferLocalPlaylistAudio { sharedPlayerBridge?.setPreferLocalPlaylistAudio(preferLocalPlaylistAudio) } }
    }
    @Published public var gaplessPreferred = false {
        didSet {
            if oldValue != gaplessPreferred { sharedPlayerBridge?.setGaplessPreferred(gaplessPreferred) }
        }
    }
    private var syncingUSBPreference = false

    public func didUpdateUSBPreference(enabled: Bool, permissionRequired: Bool, capability: String) {
        syncingUSBPreference = true
        if usbBitPerfectEnabled != enabled { usbBitPerfectEnabled = enabled }
        if usbPermissionRequired != permissionRequired { usbPermissionRequired = permissionRequired }
        if usbCapability != capability { usbCapability = capability }
        syncingUSBPreference = false
    }

    @Published private(set) var smartPlaylistTracks: [Track] = []
    @Published private(set) var smartPlaylistLoading = false
    private var smartPlaylistRule = ""

    func resumeAlbum(_ tracks: [Track]) { sharedPlayerBridge?.resumeAlbum(tracks) }

    func pinPlaylist(_ playlist: PlaylistSummary) {
        sharedPlayerBridge?.pinPlaylist(playlist.id, name: playlist.name)
    }

    func saveSmartSnapshot(_ name: String) {
        sharedPlayerBridge?.saveSmartSnapshot(name, tracks: smartPlaylistTracks)
    }

    func editPlaylistTracks(_ tracks: [Track], source: PlaylistSummary, target: PlaylistSummary?, move: Bool) {
        sharedPlayerBridge?.editPlaylistTracks(tracks, sourceID: source.id, targetID: target?.id, move: move)
    }

    func loadSmartPlaylist(_ rule: String) {
        smartPlaylistRule = rule
        smartPlaylistLoading = true
        smartPlaylistTracks = []
        sharedPlayerBridge?.loadSmartPlaylist(rule)
    }

    public func didLoadSmartPlaylist(rule: String, tracks: [Track]) {
        guard smartPlaylistRule == rule else { return }
        smartPlaylistLoading = false
        smartPlaylistTracks = tracks
    }

    public func didRestoreEqualizer(gains: [Double]) {
        if gains.count == eqGains.count && gains != eqGains {
            eqPreset = .custom
            UserDefaults.standard.set(EQPreset.custom.rawValue, forKey: "eqPreset")
            eqGains = gains
        }
    }

    public func didRestoreDisplaySettings(searchYouTube: Bool, lyricsSize: Double) {
        searchStartsOnYouTube = searchYouTube
        lyricsFontSize = lyricsSize.isFinite ? lyricsSize : 15.0
    }

    func resumeOnSystemOutput() { sharedPlayerBridge?.resumeOnSystemOutput() }

    func checkAppUpdate() { sharedPlayerBridge?.checkAppUpdate() }

    func exportBackup() { sharedPlayerBridge?.exportBackup() }
    func importBackup() { sharedPlayerBridge?.importBackup() }

    @Published public var usbBitPerfectEnabled = false {
        didSet {
            if oldValue != usbBitPerfectEnabled && !syncingUSBPreference {
                sharedPlayerBridge?.setUsbBitPerfectEnabled(usbBitPerfectEnabled)
            }
        }
    }

    @Published private(set) var outputTitle = "OUTPUT"
    @Published private(set) var outputDetail = "USB AUDIO"
    @Published private(set) var routeLine = "USB · READY"
    @Published private(set) var outputSampleRate: Double = 48000
    @Published private(set) var usesPlayerItemPlayback = false
    @Published public var eqApplied = false

    private var lyricsRequestKey: String?

    public static let shared = PlayerModel()

    public init() {
        let storedAI = UserDefaults.standard.bool(forKey: "dauEnabled")
        aiRestorationEnabled = storedAI ? storedAI : true
        let storedStrength = UserDefaults.standard.double(forKey: "dauStrength")
        aiStrength = storedStrength > 0 ? storedStrength : 0.68
        eqEnabled = UserDefaults.standard.bool(forKey: "eqEnabled")
        if let text = UserDefaults.standard.string(forKey: "eqGainsText") {
            let parts = text.components(separatedBy: ",")
            if parts.count == 5, let parsed = parts.compactMap({ Double($0) }) as [Double]? {
                if parsed.count == 5 {
                    eqGains = parsed
                }
            }
        }
        if let raw = UserDefaults.standard.string(forKey: "streamQuality") {
            streamQuality = StreamQuality(rawValue: raw) ?? .high
        }
        if let rawPreset = UserDefaults.standard.string(forKey: "eqPreset"),
           let preset = EQPreset(rawValue: rawPreset) {
            eqPreset = preset
        }
        repeatEnabled = UserDefaults.standard.bool(forKey: "repeatEnabled")
        UserDefaults.standard.set(false, forKey: "shuffleEnabled")
        let storedLyricsSize = UserDefaults.standard.double(forKey: "lyricsFontSize")
        lyricsFontSize = storedLyricsSize > 0 ? storedLyricsSize : 15.0
    }

    // MARK: Computed display values

    var playbackDurationText: String { TimeFormat.text(duration) }

    var outputRateText: String {
        let rate = outputSampleRate
        guard rate > 0 else { return "—" }
        let khz = rate / 1000
        if abs(khz.rounded() - khz) < 0.0001 {
            return "\(Int(khz.rounded()))kHz"
        }
        return String(format: "%.1fkHz", khz)
    }

    var activeRouteText: String {
        routeLine
    }

    var aiStatusLabel: String {
        guard aiRestorationEnabled else { return "OFF" }
        switch aiRestorationStatus {
        case .active: return "処理中"
        case .bypassed: return "待機中"
        case .unavailable: return "利用できません"
        }
    }

    var eqStatusLabel: String {
        eqApplied ? "ON" : "OFF"
    }

    // MARK: Library

    func reloadLibrary() {
        isLoadingLibrary = true
        sharedPlayerBridge?.reloadLibrary()
    }

    func reloadPlaylists() {
        sharedPlayerBridge?.reloadPlaylists()
    }

    func reloadRecent() {
        sharedPlayerBridge?.reloadRecent()
    }

    func requestAddMusic() {
        sharedPlayerBridge?.requestAddMusic()
    }

    // MARK: Playback

    func select(_ track: Track, autoplay: Bool = true, context: [Track]? = nil) {
        sharedPlayerBridge?.select(track, contextTracks: context, autoplay: autoplay)
        // Re-assert queue behaviors after the host rebuilds the queue.
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    func enqueue(_ track: Track) {
        sharedPlayerBridge?.enqueue(track)
    }

    func playNext(_ track: Track) {
        sharedPlayerBridge?.playNext(track)
    }

    func play(tracks: [Track], startingAt index: Int = 0) {
        sharedPlayerBridge?.play(tracks: tracks, startingAt: index)
        // Re-assert queue behaviors: the host controller may have been recreated
        // since the toggles were last pressed.
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    /// Queue the tracks in a freshly randomized order and play them
    /// sequentially (queue-shuffle style; the player's own shuffle stays off
    /// so the visible queue order is the play order).
    func playShuffled(tracks: [Track]) {
        sharedPlayerBridge?.playShuffled(tracks: tracks)
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    func togglePlay() {
        sharedPlayerBridge?.togglePlay()
    }

    func play() {
        sharedPlayerBridge?.play()
    }

    func pause() {
        sharedPlayerBridge?.pause()
    }

    func next() {
        sharedPlayerBridge?.next()
    }

    func previous() {
        sharedPlayerBridge?.previous()
    }

    func seek(to value: Double) {
        sharedPlayerBridge?.seek(to: value)
    }

    // MARK: YouTube

    func searchYouTube(_ rawQuery: String, mode: String = "normal") {
        let query = rawQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return }
        isSearchingYouTube = true
        youtubeSearchError = nil
        sharedPlayerBridge?.searchYouTube(query, mode: mode)
    }

    /// Search YouTube Music for curated "Presenting <artist>" playlists.
    func searchYouTubePlaylists(_ rawQuery: String) {
        let query = rawQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return }
        isSearchingYouTubePlaylists = true
        youtubePlaylistError = nil
        youtubePlaylists = []
        sharedPlayerBridge?.searchYouTubePlaylists(query)
    }

    /// Import a found "Presenting …" playlist through the normal import flow.
    func importYouTubePlaylist(_ playlist: YouTubePlaylist) {
        sharedPlayerBridge?.preparePlaylistImport(sourceID: playlist.id, videoID: nil)
    }

    // MARK: Recommendations

    /// Generate a "For You" playlist in the given mode:
    /// "myMix" / "songRadio" / "neverHeard" / "personalized" / "tag:<genre>".
    func generateRecommendations(_ mode: String) {
        guard !isGeneratingRecommendations else { return }
        isGeneratingRecommendations = true
        recommendError = nil
        recommendResults = []
        recommendProgress = nil
        recommendMode = mode
        sharedPlayerBridge?.generateRecommendations(mode)
    }

    func cancelRecommendation() {
        sharedPlayerBridge?.cancelRecommendation()
    }

    /// Opt-in for sending the login cookie with personalized feed requests.
    func setRecommendationUseAccount(_ enabled: Bool) {
        recommendUseAccount = enabled
        sharedPlayerBridge?.setRecommendationUseAccount(enabled)
    }

    /// Save the last generated For You list into the playlist store.
    func saveRecommendationPlaylist() {
        sharedPlayerBridge?.saveRecommendationPlaylist()
    }

    /// Open the YouTube cookie login screen.
    func requestYouTubeLogin() {
        sharedPlayerBridge?.requestYouTubeLogin()
    }

    // MARK: YouTube account content

    /// Re-check the stored YouTube Music cookie/account. When [loadMixes] is
    /// true, the account mix list is also refreshed if the account is valid.
    func refreshYouTubeAccount(loadMixes: Bool = false) {
        isCheckingYouTubeAccount = true
        sharedPlayerBridge?.refreshYouTubeAccount(loadMixes: loadMixes)
    }

    /// Load the account's mixes from the logged-in home feed.
    func loadAccountMixes() {
        guard isYouTubeLoggedIn else { return }
        isLoadingAccountMixes = true
        accountMixesError = nil
        sharedPlayerBridge?.loadAccountMixes()
    }

    func loadLikedMusic() {
        guard isYouTubeLoggedIn, !isLoadingLikedMusic, let bridge = sharedPlayerBridge else { return }
        isLoadingLikedMusic = true
        likedMusicError = nil
        bridge.loadLikedMusic()
    }

    public func didLoadLikedMusic(_ videos: [YouTubeVideo], error: String?) {
        likedMusic = videos
        likedMusicError = error
        isLoadingLikedMusic = false
    }

    /// Queue-play the logged-in account's Liked Music playlist.
    func playLikedMusic() {
        guard isYouTubeLoggedIn, !isLoadingAccountContent else { return }
        isLoadingAccountContent = true
        accountContentError = nil
        accountContentProgress = "高く評価した曲を読み込み中…"
        sharedPlayerBridge?.playLikedMusic()
    }

    /// Fetch the logged-in account's Liked Music and save it as a local playlist.
    func saveLikedMusicPlaylist() {
        guard isYouTubeLoggedIn, !isSavingLikedMusic else { return }
        isSavingLikedMusic = true
        sharedPlayerBridge?.saveLikedMusicPlaylist()
    }

    /// Queue-play one account mix from the personalized home feed.
    func playAccountMix(_ mix: AccountMix) {
        guard isYouTubeLoggedIn, !isLoadingAccountContent else { return }
        isLoadingAccountContent = true
        accountContentError = nil
        accountContentProgress = "「\(mix.title)」を読み込み中…"
        sharedPlayerBridge?.playAccountMix(mix)
    }

    /// Re-fetch an imported YouTube playlist and append new tracks.
    func refreshPlaylist(_ playlist: PlaylistSummary) {
        sharedPlayerBridge?.refreshPlaylist(playlist.id)
    }

    // MARK: Download management

    func fetchDownloadList() {
        sharedPlayerBridge?.fetchDownloadList()
    }

    /// Delete one downloaded track (row long-press menu).
    func deleteDownload(_ track: Track) {
        sharedPlayerBridge?.deleteDownloadIds([track.id])
    }

    /// Delete the selected downloads from the management screen.
    func deleteDownloads(_ items: [DownloadInfo]) {
        guard !items.isEmpty else { return }
        sharedPlayerBridge?.deleteDownloadIds(items.map { $0.id })
    }

    func streamYouTube(_ video: YouTubeVideo) {
        sharedPlayerBridge?.streamYouTube(video)
    }

    func downloadYouTube(_ video: YouTubeVideo, autoplay: Bool, playlistID: String? = nil) {
        guard downloadProgress[video.id] == nil, let bridge = sharedPlayerBridge else { return }
        downloadRequests[video.id] = video
        didUpdateDownloadProgress(videoID: video.id, value: 0, error: nil)
        bridge.downloadYouTube(video, autoplay: autoplay, playlistID: playlistID)
    }

    func downloadCurrentYouTube() {
        guard let track = current, let videoID = track.videoID else { return }
        let video = YouTubeVideo(id: videoID, title: track.title, channel: track.artist, duration: Int(track.duration), thumbnailURL: nil)
        downloadYouTube(video, autoplay: false)
    }

    func openInYouTube() {
        guard let track = current else { return }
        sharedPlayerBridge?.openInYouTube(track)
    }

    // MARK: Lyrics

    func loadLyrics(force: Bool = false) {
        guard let track = current else { return }
        let key = "\(track.title)|\(track.artist)"
        if !force, lyricsState == .loaded, lyricsRequestKey == key { return }
        lyricsRequestKey = key
        lyricsState = .loading
        sharedPlayerBridge?.loadLyrics(title: track.title, artist: track.artist, album: track.album, duration: track.duration, force: force)
    }

    // MARK: Playlists

    func createPlaylist(named name: String, completion: (PlaylistSummary?) -> Void) {
        sharedPlayerBridge?.createPlaylist(named: name, completion: completion)
    }

    func renamePlaylist(_ playlist: PlaylistSummary, to name: String) {
        sharedPlayerBridge?.renamePlaylist(playlist.id, to: name)
    }

    func deletePlaylist(_ playlist: PlaylistSummary) {
        sharedPlayerBridge?.deletePlaylist(playlist.id)
    }

    func add(_ track: Track, to playlist: PlaylistSummary) {
        sharedPlayerBridge?.add(track, to: playlist.id)
    }

    func remove(_ track: Track, from playlist: PlaylistSummary, completion: () -> Void) {
        sharedPlayerBridge?.remove(track, from: playlist.id, completion: completion)
    }

    func tracks(in playlist: PlaylistSummary, completion: ([Track]) -> Void) {
        sharedPlayerBridge?.tracks(in: playlist.id, completion: completion)
    }

    // MARK: Shared links

    func handleSharedLink(_ url: URL) -> Bool {
        sharedPlayerBridge?.handleSharedLink(url.absoluteString) ?? false
    }

    func confirmPlaylistImport(_ request: PlaylistImportRequest, download: Bool) {
        pendingPlaylistImport = nil
        playlistImportProgress = download ? "ダウンロードを開始します…" : "追加しています…"
        sharedPlayerBridge?.confirmPlaylistImport(request, download: download)
    }

    func cancelPlaylistImport() {
        pendingPlaylistImport = nil
        sharedPlayerBridge?.cancelPlaylistImport()
    }

    // MARK: Host-pushed updates
    // The Kotlin bridge calls these when platform data changes.

    public func didLoadLibrary(_ tracks: [Track]) {
        library = tracks
        isLoadingLibrary = false
    }

    public func didLoadRecent(_ tracks: [Track]) {
        recentTracks = tracks
    }

    public func didLoadPlaylists(_ summaries: [PlaylistSummary]) {
        playlists = summaries
    }

    public func didUpdateQueue(_ tracks: [Track]) {
        queueTracks = tracks
    }

    /// Replace one track in the lists after the host probes its format
    /// specs (sample rate / bit depth / bitrate).
    public func didUpdateTrackSpec(_ track: Track) {
        library = library.map { $0.id == track.id ? track : $0 }
        recentTracks = recentTracks.map { $0.id == track.id ? track : $0 }
        queueTracks = queueTracks.map { $0.id == track.id ? track : $0 }
        if current?.id == track.id { current = track }
    }

    public func didUpdatePlayback(current: Track?, isPlaying: Bool, position: Double, duration: Double, isBuffering: Bool) {
        let previousID = self.current?.id
        self.current = current
        self.isPlaying = isPlaying
        self.position = position
        self.duration = duration
        self.isBufferingStream = isBuffering
        if previousID != current?.id {
            lyricsRequestKey = nil
            lyrics = nil
            lyricsState = .idle
        }
    }

    public func didReceiveYouTubeResults(_ results: [YouTubeVideo], error: String?) {
        youtubeResults = results
        isSearchingYouTube = false
        youtubeSearchError = error
    }

    public func didUpdateRecommendationProgress(_ message: String?) {
        recommendProgress = message
    }

    public func didReceiveRecommendations(_ results: [YouTubeVideo], error: String?) {
        recommendResults = results
        isGeneratingRecommendations = false
        recommendError = error
        recommendProgress = nil
    }

    public func didLoadRecommendationUseAccount(_ enabled: Bool) {
        recommendUseAccount = enabled
    }

    public func didUpdateAccountStatus(loggedIn: Bool, account: YouTubeAccount?, warning: String?) {
        let changedAccount = youtubeAccount != account
        isYouTubeLoggedIn = loggedIn
        youtubeAccount = account
        youtubeAccountWarning = warning
        isCheckingYouTubeAccount = false
        if !loggedIn || changedAccount {
            didLoadLikedMusic([], error: nil)
            accountMixes = []
            accountMixesError = nil
            isLoadingAccountMixes = false
            isSavingLikedMusic = false
        }
    }

    public func didUpdateAccountMixes(_ mixes: [AccountMix], error: String?) {
        accountMixes = mixes
        accountMixesError = error
        isLoadingAccountMixes = false
    }

    public func didBeginAccountMixesLoad() {
        isLoadingAccountMixes = true
        accountMixesError = nil
    }

    public func didUpdateAccountContent(progress: String?, error: String?) {
        accountContentProgress = progress
        accountContentError = error
        isLoadingAccountContent = progress != nil
    }

    public func didUpdateLikedMusicSave(_ saving: Bool) {
        isSavingLikedMusic = saving
    }

    public func didUpdateDownloadProgress(videoID: String, value: Double?, error: String?) {
        var updated = downloadProgress
        var errors = downloadErrors
        if let value {
            updated[videoID] = value
        } else {
            updated[videoID] = nil
        }
        if let error {
            errors[videoID] = error
        } else {
            errors[videoID] = nil
            if value == nil { downloadRequests[videoID] = nil }
        }
        downloadProgress = updated
        downloadErrors = errors
    }

    public func didReceiveLyrics(_ result: LyricsResult?, state: LyricsState) {
        lyrics = result
        lyricsState = state
    }

    public func didReceiveImportMessage(_ message: String?) {
        importMessage = message
    }

    public func didReceivePlaylistImport(_ request: PlaylistImportRequest?) {
        pendingPlaylistImport = request
        if request == nil {
            playlistImportProgress = nil
            isSearchingYouTubePlaylists = false
        }
    }

    public func didReceiveYouTubePlaylists(_ playlists: [YouTubePlaylist], error: String?) {
        youtubePlaylists = playlists
        youtubePlaylistError = error
        isSearchingYouTubePlaylists = false
    }

    public func didReceiveDownloadList(_ items: [DownloadInfo]) {
        downloadList = items
    }

    public func didUpdatePlaylistImportProgress(_ progress: String?) {
        playlistImportProgress = progress
    }

    public func didUpdateOutput(title: String, detail: String, line: String, rate: Double, usesPlayerItem: Bool) {
        outputTitle = title
        outputDetail = detail
        routeLine = line
        outputSampleRate = rate
        usesPlayerItemPlayback = usesPlayerItem
    }

    @Published private(set) var aiInferenceCount: Int64 = 0

    public func didUpdateAIRestoration(active: Bool, inferenceMs: Double, inferenceCount: Int64 = 0, unavailable: Bool = false) {
        aiRestorationStatus = unavailable ? .unavailable : (active ? .active : .bypassed)
        aiInferenceMs = inferenceMs
        aiInferenceCount = inferenceCount
    }

    public func didUpdateEQ(applied: Bool) {
        eqApplied = applied
    }
}

public enum AIRestorationStatus {
    case active
    case bypassed
    case unavailable
}

public enum EQPreset: String, CaseIterable, Identifiable {
    case flat
    case bass
    case vocal
    case bassVocal
    case vShape
    case clarity
    case custom

    var id: String { rawValue }

    var title: String {
        switch self {
        case .flat: return "FLAT"
        case .bass: return "BASS"
        case .vocal: return "VOCAL"
        case .bassVocal: return "BASS + VOCAL"
        case .vShape: return "V-SHAPE"
        case .clarity: return "CLARITY"
        case .custom: return "CUSTOM"
        }
    }

    var gains: [Double] {
        switch self {
        case .flat: return [0.0, 0.0, 0.0, 0.0, 0.0]
        case .bass: return [6.0, 4.0, 0.0, -1.0, -1.0]
        case .vocal: return [-1.0, 0.0, 4.0, 3.0, 0.0]
        case .bassVocal: return [5.0, 3.0, 3.0, 2.0, 0.0]
        case .vShape: return [5.0, 2.0, -2.0, 3.0, 5.0]
        case .clarity: return [-2.0, -1.0, 2.0, 4.0, 5.0]
        case .custom: return [0.0, 0.0, 0.0, 0.0, 0.0]
        }
    }

    /// CUSTOM is only produced by moving a band by hand.
    static var selectable: [EQPreset] {
        [.flat, .bass, .vocal, .bassVocal, .vShape, .clarity]
    }
}

public enum EqualizerBand {
    static let frequencies: [Double] = [60.0, 250.0, 1_000.0, 4_000.0, 12_000.0]
    static let labels = ["60", "250", "1k", "4k", "12k"]
    static let range: ClosedRange<Double> = -12.0 ... 12.0
    static let step: Double = 0.5
    static let count = 5
    static let lower = -12.0
    static let upper = 12.0
}
