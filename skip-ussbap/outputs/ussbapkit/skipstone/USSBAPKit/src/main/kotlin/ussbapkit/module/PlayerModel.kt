package ussbapkit.module

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import skip.lib.*
import skip.lib.Array

import skip.model.*
import skip.foundation.*


/// UI-facing player state. All platform work happens through
/// `PlayerBridge`; this class holds the observable state the SwiftUI views
/// render and the callbacks the host pushes updates through.
@Stable
class PlayerModel: ObservableObject {
    override val objectWillChange = ObservableObjectPublisher()
    internal var library: Array<Track>
        get() = _library.wrappedValue.sref({ this.library = it })
        private set(newValue) {
            objectWillChange.send()
            _library.wrappedValue = newValue.sref()
        }
    internal var _library: skip.model.Published<Array<Track>> = skip.model.Published(arrayOf())
    internal var current: Track?
        get() = _current.wrappedValue.sref({ this.current = it })
        private set(newValue) {
            objectWillChange.send()
            _current.wrappedValue = newValue.sref()
        }
    internal var _current: skip.model.Published<Track?> = skip.model.Published(null)
    internal var isPlaying: Boolean
        get() = _isPlaying.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isPlaying.wrappedValue = newValue
        }
    internal var _isPlaying: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var position: Double
        get() = _position.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _position.wrappedValue = newValue
        }
    internal var _position: skip.model.Published<Double> = skip.model.Published(0.0)
    internal var duration: Double
        get() = _duration.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _duration.wrappedValue = newValue
        }
    internal var _duration: skip.model.Published<Double> = skip.model.Published(0.0)
    internal var isLoadingLibrary: Boolean
        get() = _isLoadingLibrary.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isLoadingLibrary.wrappedValue = newValue
        }
    internal var _isLoadingLibrary: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var recentTracks: Array<Track>
        get() = _recentTracks.wrappedValue.sref({ this.recentTracks = it })
        private set(newValue) {
            objectWillChange.send()
            _recentTracks.wrappedValue = newValue.sref()
        }
    internal var _recentTracks: skip.model.Published<Array<Track>> = skip.model.Published(arrayOf())
    internal var playlists: Array<PlaylistSummary>
        get() = _playlists.wrappedValue.sref({ this.playlists = it })
        private set(newValue) {
            objectWillChange.send()
            _playlists.wrappedValue = newValue.sref()
        }
    internal var _playlists: skip.model.Published<Array<PlaylistSummary>> = skip.model.Published(arrayOf())
    internal var queueTracks: Array<Track>
        get() = _queueTracks.wrappedValue.sref({ this.queueTracks = it })
        private set(newValue) {
            objectWillChange.send()
            _queueTracks.wrappedValue = newValue.sref()
        }
    internal var _queueTracks: skip.model.Published<Array<Track>> = skip.model.Published(arrayOf())
    internal var queueIndices: Array<Int>
        get() = _queueIndices.wrappedValue.sref({ this.queueIndices = it })
        private set(newValue) {
            objectWillChange.send()
            _queueIndices.wrappedValue = newValue.sref()
        }
    internal var _queueIndices: skip.model.Published<Array<Int>> = skip.model.Published(arrayOf())
    internal var queueCurrentIndex: Int
        get() = _queueCurrentIndex.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _queueCurrentIndex.wrappedValue = newValue
        }
    internal var _queueCurrentIndex: skip.model.Published<Int> = skip.model.Published(-1)
    internal var canUndoQueueRemoval: Boolean
        get() = _canUndoQueueRemoval.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _canUndoQueueRemoval.wrappedValue = newValue
        }
    internal var _canUndoQueueRemoval: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var sleepTimerLabel: String?
        get() = _sleepTimerLabel.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _sleepTimerLabel.wrappedValue = newValue
        }
    internal var _sleepTimerLabel: skip.model.Published<String?> = skip.model.Published(null)
    var autoplayRelated: Boolean
        get() = _autoplayRelated.wrappedValue
        set(newValue) {
            val oldValue = this.autoplayRelated
            objectWillChange.send()
            _autoplayRelated.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != autoplayRelated) {
                    UserDefaults.standard.set(autoplayRelated, forKey = "autoplayRelated")
                    sharedPlayerBridge?.setAutoplayRelated(autoplayRelated)
                }
            }
        }
    var _autoplayRelated: skip.model.Published<Boolean> = skip.model.Published(UserDefaults.standard.bool(forKey = "autoplayRelated"))

    internal fun saveYouTubeToPlaylist(video: YouTubeVideo, playlist: PlaylistSummary) {
        sharedPlayerBridge?.saveYouTubeToPlaylist(video, playlist = playlist)
    }
    internal var accountPreview: Array<YouTubeVideo>
        get() = _accountPreview.wrappedValue.sref({ this.accountPreview = it })
        private set(newValue) {
            objectWillChange.send()
            _accountPreview.wrappedValue = newValue.sref()
        }
    internal var _accountPreview: skip.model.Published<Array<YouTubeVideo>> = skip.model.Published(arrayOf())
    internal var accountPreviewLoading: Boolean
        get() = _accountPreviewLoading.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _accountPreviewLoading.wrappedValue = newValue
        }
    internal var _accountPreviewLoading: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var accountPreviewError: String?
        get() = _accountPreviewError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _accountPreviewError.wrappedValue = newValue
        }
    internal var _accountPreviewError: skip.model.Published<String?> = skip.model.Published(null)
    private var accountPreviewID: String? = null

    internal fun jumpToQueueItem(at: Int) {
        val index = at
        sharedPlayerBridge?.jumpToQueueItem(at = index)
    }
    internal fun moveQueueItem(from: Int, to: Int) {
        val index = from
        val destination = to
        sharedPlayerBridge?.moveQueueItem(from = index, to = destination)
    }
    internal fun removeQueueItem(at: Int) {
        val index = at
        sharedPlayerBridge?.removeQueueItem(at = index)
    }
    internal fun undoQueueRemoval() {
        sharedPlayerBridge?.undoQueueRemoval()
    }
    internal fun queueYouTube(video: YouTubeVideo, next: Boolean) {
        sharedPlayerBridge?.queueYouTube(video, next = next)
    }
    internal fun setSleepTimer(minutes: Int) {
        sharedPlayerBridge?.setSleepTimer(minutes = minutes)
    }

    fun didUpdateQueueControls(indices: Array<Int>, currentIndex: Int, canUndo: Boolean, sleepTimer: String?) {
        if (queueIndices != indices) {
            queueIndices = indices
        }
        if (queueCurrentIndex != currentIndex) {
            queueCurrentIndex = currentIndex
        }
        if (canUndoQueueRemoval != canUndo) {
            canUndoQueueRemoval = canUndo
        }
        if (sleepTimerLabel != sleepTimer) {
            sleepTimerLabel = sleepTimer
        }
    }

    internal var catalogResults: Array<AccountMix>
        get() = _catalogResults.wrappedValue.sref({ this.catalogResults = it })
        private set(newValue) {
            objectWillChange.send()
            _catalogResults.wrappedValue = newValue.sref()
        }
    internal var _catalogResults: skip.model.Published<Array<AccountMix>> = skip.model.Published(arrayOf())
    internal var catalogQuery: String
        get() = _catalogQuery.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _catalogQuery.wrappedValue = newValue
        }
    internal var _catalogQuery: skip.model.Published<String> = skip.model.Published("")
    internal var catalogKind: String
        get() = _catalogKind.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _catalogKind.wrappedValue = newValue
        }
    internal var _catalogKind: skip.model.Published<String> = skip.model.Published("")
    internal var catalogLoading: Boolean
        get() = _catalogLoading.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _catalogLoading.wrappedValue = newValue
        }
    internal var _catalogLoading: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var catalogError: String?
        get() = _catalogError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _catalogError.wrappedValue = newValue
        }
    internal var _catalogError: skip.model.Published<String?> = skip.model.Published(null)

    internal fun searchCatalog(query: String, kind: String) {
        catalogQuery = query
        catalogKind = kind
        catalogLoading = true
        catalogResults = arrayOf()
        catalogError = null
        sharedPlayerBridge?.searchCatalog(query, kind = kind)
    }

    fun didSearchCatalog(query: String, kind: String, results: Array<AccountMix>, error: String?) {
        if ((catalogQuery != query) || (catalogKind != kind)) {
            return
        }
        catalogLoading = false
        catalogResults = results
        catalogError = error
    }

    internal fun loadAccountMixPreview(mix: AccountMix, requireLogin: Boolean = true) {
        accountPreviewID = mix.id
        accountPreview = arrayOf()
        accountPreviewLoading = true
        accountPreviewError = null
        sharedPlayerBridge?.loadAccountMixPreview(mix, requireLogin = requireLogin)
    }

    fun didLoadAccountMixPreview(id: String, videos: Array<YouTubeVideo>, error: String?) {
        if (accountPreviewID != id) {
            return
        }
        accountPreviewLoading = false
        accountPreview = videos
        accountPreviewError = error
    }

    internal fun playAccountPreview(startingAt: Int) {
        val index = startingAt
        sharedPlayerBridge?.playAccountPreview(startingAt = index)
    }

    internal var youtubeResults: Array<YouTubeVideo>
        get() = _youtubeResults.wrappedValue.sref({ this.youtubeResults = it })
        private set(newValue) {
            objectWillChange.send()
            _youtubeResults.wrappedValue = newValue.sref()
        }
    internal var _youtubeResults: skip.model.Published<Array<YouTubeVideo>> = skip.model.Published(arrayOf())
    internal var isSearchingYouTube: Boolean
        get() = _isSearchingYouTube.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isSearchingYouTube.wrappedValue = newValue
        }
    internal var _isSearchingYouTube: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var youtubeSearchError: String?
        get() = _youtubeSearchError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _youtubeSearchError.wrappedValue = newValue
        }
    internal var _youtubeSearchError: skip.model.Published<String?> = skip.model.Published(null)

    internal var isSearchingYouTubePlaylists: Boolean
        get() = _isSearchingYouTubePlaylists.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isSearchingYouTubePlaylists.wrappedValue = newValue
        }
    internal var _isSearchingYouTubePlaylists: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var youtubePlaylists: Array<YouTubePlaylist>
        get() = _youtubePlaylists.wrappedValue.sref({ this.youtubePlaylists = it })
        private set(newValue) {
            objectWillChange.send()
            _youtubePlaylists.wrappedValue = newValue.sref()
        }
    internal var _youtubePlaylists: skip.model.Published<Array<YouTubePlaylist>> = skip.model.Published(arrayOf())
    internal var youtubePlaylistError: String?
        get() = _youtubePlaylistError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _youtubePlaylistError.wrappedValue = newValue
        }
    internal var _youtubePlaylistError: skip.model.Published<String?> = skip.model.Published(null)

    internal var recommendResults: Array<YouTubeVideo>
        get() = _recommendResults.wrappedValue.sref({ this.recommendResults = it })
        private set(newValue) {
            objectWillChange.send()
            _recommendResults.wrappedValue = newValue.sref()
        }
    internal var _recommendResults: skip.model.Published<Array<YouTubeVideo>> = skip.model.Published(arrayOf())
    internal var isGeneratingRecommendations: Boolean
        get() = _isGeneratingRecommendations.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isGeneratingRecommendations.wrappedValue = newValue
        }
    internal var _isGeneratingRecommendations: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var recommendError: String?
        get() = _recommendError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _recommendError.wrappedValue = newValue
        }
    internal var _recommendError: skip.model.Published<String?> = skip.model.Published(null)
    internal var recommendProgress: String?
        get() = _recommendProgress.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _recommendProgress.wrappedValue = newValue
        }
    internal var _recommendProgress: skip.model.Published<String?> = skip.model.Published(null)
    internal var recommendMode: String
        get() = _recommendMode.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _recommendMode.wrappedValue = newValue
        }
    internal var _recommendMode: skip.model.Published<String> = skip.model.Published("myMix")
    /// Whether personalized requests may use the logged-in cookie (persisted host-side).
    internal var recommendUseAccount: Boolean
        get() = _recommendUseAccount.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _recommendUseAccount.wrappedValue = newValue
        }
    internal var _recommendUseAccount: skip.model.Published<Boolean> = skip.model.Published(false)

    internal var likedMusic: Array<YouTubeVideo>
        get() = _likedMusic.wrappedValue.sref({ this.likedMusic = it })
        private set(newValue) {
            objectWillChange.send()
            _likedMusic.wrappedValue = newValue.sref()
        }
    internal var _likedMusic: skip.model.Published<Array<YouTubeVideo>> = skip.model.Published(arrayOf())
    internal var isLoadingLikedMusic: Boolean
        get() = _isLoadingLikedMusic.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isLoadingLikedMusic.wrappedValue = newValue
        }
    internal var _isLoadingLikedMusic: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var likedMusicError: String?
        get() = _likedMusicError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _likedMusicError.wrappedValue = newValue
        }
    internal var _likedMusicError: skip.model.Published<String?> = skip.model.Published(null)

    // MARK: YouTube account (cookie login)
    internal var isYouTubeLoggedIn: Boolean
        get() = _isYouTubeLoggedIn.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isYouTubeLoggedIn.wrappedValue = newValue
        }
    internal var _isYouTubeLoggedIn: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var youtubeAccount: YouTubeAccount?
        get() = _youtubeAccount.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _youtubeAccount.wrappedValue = newValue
        }
    internal var _youtubeAccount: skip.model.Published<YouTubeAccount?> = skip.model.Published(null)
    internal var youtubeAccountWarning: String?
        get() = _youtubeAccountWarning.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _youtubeAccountWarning.wrappedValue = newValue
        }
    internal var _youtubeAccountWarning: skip.model.Published<String?> = skip.model.Published(null)
    internal var isCheckingYouTubeAccount: Boolean
        get() = _isCheckingYouTubeAccount.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isCheckingYouTubeAccount.wrappedValue = newValue
        }
    internal var _isCheckingYouTubeAccount: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var accountMixes: Array<AccountMix>
        get() = _accountMixes.wrappedValue.sref({ this.accountMixes = it })
        private set(newValue) {
            objectWillChange.send()
            _accountMixes.wrappedValue = newValue.sref()
        }
    internal var _accountMixes: skip.model.Published<Array<AccountMix>> = skip.model.Published(arrayOf())
    internal var isLoadingAccountMixes: Boolean
        get() = _isLoadingAccountMixes.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isLoadingAccountMixes.wrappedValue = newValue
        }
    internal var _isLoadingAccountMixes: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var accountMixesError: String?
        get() = _accountMixesError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _accountMixesError.wrappedValue = newValue
        }
    internal var _accountMixesError: skip.model.Published<String?> = skip.model.Published(null)
    internal var isLoadingAccountContent: Boolean
        get() = _isLoadingAccountContent.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isLoadingAccountContent.wrappedValue = newValue
        }
    internal var _isLoadingAccountContent: skip.model.Published<Boolean> = skip.model.Published(false)
    internal var accountContentProgress: String?
        get() = _accountContentProgress.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _accountContentProgress.wrappedValue = newValue
        }
    internal var _accountContentProgress: skip.model.Published<String?> = skip.model.Published(null)
    internal var accountContentError: String?
        get() = _accountContentError.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _accountContentError.wrappedValue = newValue
        }
    internal var _accountContentError: skip.model.Published<String?> = skip.model.Published(null)
    internal var isSavingLikedMusic: Boolean
        get() = _isSavingLikedMusic.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isSavingLikedMusic.wrappedValue = newValue
        }
    internal var _isSavingLikedMusic: skip.model.Published<Boolean> = skip.model.Published(false)

    internal var downloadList: Array<DownloadInfo>
        get() = _downloadList.wrappedValue.sref({ this.downloadList = it })
        private set(newValue) {
            objectWillChange.send()
            _downloadList.wrappedValue = newValue.sref()
        }
    internal var _downloadList: skip.model.Published<Array<DownloadInfo>> = skip.model.Published(arrayOf())

    internal var downloadProgress: Dictionary<String, Double>
        get() = _downloadProgress.wrappedValue.sref({ this.downloadProgress = it })
        private set(newValue) {
            objectWillChange.send()
            _downloadProgress.wrappedValue = newValue.sref()
        }
    internal var _downloadProgress: skip.model.Published<Dictionary<String, Double>> = skip.model.Published(dictionaryOf())
    internal var downloadErrors: Dictionary<String, String>
        get() = _downloadErrors.wrappedValue.sref({ this.downloadErrors = it })
        private set(newValue) {
            objectWillChange.send()
            _downloadErrors.wrappedValue = newValue.sref()
        }
    internal var _downloadErrors: skip.model.Published<Dictionary<String, String>> = skip.model.Published(dictionaryOf())
    private var downloadRequests: Dictionary<String, YouTubeVideo> = dictionaryOf()
        get() = field.sref({ this.downloadRequests = it })
        set(newValue) {
            field = newValue.sref()
        }

    internal fun downloadTitle(id: String): String {
        return downloadRequests[id]?.title ?: id
    }
    internal fun canRetryDownload(id: String): Boolean = downloadRequests[id] != null
    internal fun retryDownload(id: String) {
        downloadRequests[id]?.let { video ->
            downloadYouTube(video, autoplay = false)
        }
    }
    internal var isBufferingStream: Boolean
        get() = _isBufferingStream.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _isBufferingStream.wrappedValue = newValue
        }
    internal var _isBufferingStream: skip.model.Published<Boolean> = skip.model.Published(false)

    internal var pendingPlaylistImport: PlaylistImportRequest?
        get() = _pendingPlaylistImport.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _pendingPlaylistImport.wrappedValue = newValue
        }
    internal var _pendingPlaylistImport: skip.model.Published<PlaylistImportRequest?> = skip.model.Published(null)
    internal var playlistImportProgress: String?
        get() = _playlistImportProgress.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _playlistImportProgress.wrappedValue = newValue
        }
    internal var _playlistImportProgress: skip.model.Published<String?> = skip.model.Published(null)

    internal var lyrics: LyricsResult?
        get() = _lyrics.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _lyrics.wrappedValue = newValue
        }
    internal var _lyrics: skip.model.Published<LyricsResult?> = skip.model.Published(null)
    internal var lyricsState: LyricsState
        get() = _lyricsState.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _lyricsState.wrappedValue = newValue
        }
    internal var _lyricsState: skip.model.Published<LyricsState> = skip.model.Published(LyricsState.idle)

    internal var importMessage: String?
        get() = _importMessage.wrappedValue
        set(newValue) {
            objectWillChange.send()
            _importMessage.wrappedValue = newValue
        }
    internal var _importMessage: skip.model.Published<String?> = skip.model.Published(null)
    internal var showNowPlaying: Boolean
        get() = _showNowPlaying.wrappedValue
        set(newValue) {
            objectWillChange.send()
            _showNowPlaying.wrappedValue = newValue
        }
    internal var _showNowPlaying: skip.model.Published<Boolean> = skip.model.Published(false)

    internal var repeatEnabled: Boolean
        get() = _repeatEnabled.wrappedValue
        set(newValue) {
            val oldValue = this.repeatEnabled
            objectWillChange.send()
            _repeatEnabled.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != repeatEnabled) {
                    UserDefaults.standard.set(repeatEnabled, forKey = "repeatEnabled")
                    sharedPlayerBridge?.setRepeat(repeatEnabled)
                }
            }
        }
    internal var _repeatEnabled: skip.model.Published<Boolean> = skip.model.Published(false)
    /// Base font size (pt) for the lyrics view; adjustable in Settings.
    internal var searchStartsOnYouTube: Boolean
        get() = _searchStartsOnYouTube.wrappedValue
        set(newValue) {
            objectWillChange.send()
            _searchStartsOnYouTube.wrappedValue = newValue
            if (!suppresssideeffects) {
                UserDefaults.standard.set(searchStartsOnYouTube, forKey = "searchStartsOnYouTube")
            }
        }
    internal var _searchStartsOnYouTube: skip.model.Published<Boolean> = skip.model.Published(UserDefaults.standard.bool(forKey = "searchStartsOnYouTube"))

    var lyricsFontSize: Double
        get() = _lyricsFontSize.wrappedValue
        set(newValue) {
            val oldValue = this.lyricsFontSize
            objectWillChange.send()
            _lyricsFontSize.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != lyricsFontSize) {
                    UserDefaults.standard.set(lyricsFontSize, forKey = "lyricsFontSize")
                }
            }
        }
    var _lyricsFontSize: skip.model.Published<Double> = skip.model.Published(15.0)

    var streamQuality: StreamQuality
        get() = _streamQuality.wrappedValue
        set(newValue) {
            val oldValue = this.streamQuality
            objectWillChange.send()
            _streamQuality.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != streamQuality) {
                    streamQuality.save()
                    sharedPlayerBridge?.setStreamQuality(streamQuality)
                }
            }
        }
    var _streamQuality: skip.model.Published<StreamQuality> = skip.model.Published(StreamQuality.saved)

    var aiRestorationEnabled: Boolean
        get() = _aiRestorationEnabled.wrappedValue
        set(newValue) {
            val oldValue = this.aiRestorationEnabled
            objectWillChange.send()
            _aiRestorationEnabled.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != aiRestorationEnabled) {
                    UserDefaults.standard.set(aiRestorationEnabled, forKey = "dauEnabled")
                    sharedPlayerBridge?.setAIEnabled(aiRestorationEnabled)
                }
            }
        }
    var _aiRestorationEnabled: skip.model.Published<Boolean>

    var aiStrength: Double
        get() = _aiStrength.wrappedValue
        set(newValue) {
            objectWillChange.send()
            _aiStrength.wrappedValue = newValue
            if (!suppresssideeffects) {
                UserDefaults.standard.set(aiStrength, forKey = "dauStrength")
                sharedPlayerBridge?.setAIStrength(aiStrength)
            }
        }
    var _aiStrength: skip.model.Published<Double>

    internal var aiRestorationStatus: AIRestorationStatus
        get() = _aiRestorationStatus.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _aiRestorationStatus.wrappedValue = newValue
        }
    internal var _aiRestorationStatus: skip.model.Published<AIRestorationStatus> = skip.model.Published(AIRestorationStatus.bypassed)
    internal var aiInferenceMs: Double
        get() = _aiInferenceMs.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _aiInferenceMs.wrappedValue = newValue
        }
    internal var _aiInferenceMs: skip.model.Published<Double> = skip.model.Published(0.0)

    var eqEnabled: Boolean
        get() = _eqEnabled.wrappedValue
        set(newValue) {
            val oldValue = this.eqEnabled
            objectWillChange.send()
            _eqEnabled.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != eqEnabled) {
                    UserDefaults.standard.set(eqEnabled, forKey = "eqEnabled")
                    sharedPlayerBridge?.setEQEnabled(eqEnabled)
                }
            }
        }
    var _eqEnabled: skip.model.Published<Boolean>

    internal var eqPreset: EQPreset
        get() = _eqPreset.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _eqPreset.wrappedValue = newValue
        }
    internal var _eqPreset: skip.model.Published<EQPreset> = skip.model.Published(EQPreset.flat)
    internal var eqGains: Array<Double>
        get() = _eqGains.wrappedValue.sref({ this.eqGains = it })
        set(newValue) {
            @Suppress("NAME_SHADOWING") val newValue = newValue.sref()
            objectWillChange.send()
            _eqGains.wrappedValue = newValue
            if (!suppresssideeffects) {
                sharedPlayerBridge?.setEQGains(eqGains)
                UserDefaults.standard.set(eqGains.map({ it -> String(format = "%.1f", it) }).joined(separator = ","), forKey = "eqGainsText")
            }
        }
    internal var _eqGains: skip.model.Published<Array<Double>> = skip.model.Published(arrayOf(0.0, 0.0, 0.0, 0.0, 0.0))

    internal fun selectEQPreset(preset: EQPreset) {
        if (preset == EQPreset.custom) {
            return
        }
        eqPreset = preset
        eqGains = preset.gains
        UserDefaults.standard.set(preset.rawValue, forKey = "eqPreset")
    }

    internal fun setEQGain(at: Int, value: Double) {
        val index = at
        if (!eqGains.indices.contains(index)) {
            return
        }
        val clamped = min(max(value, EqualizerBand.lower), EqualizerBand.upper)
        val stepped = (clamped / EqualizerBand.step).rounded() * EqualizerBand.step
        if (abs(eqGains[index] - stepped) <= 0.0001) {
            return
        }
        eqPreset = EQPreset.custom
        UserDefaults.standard.set(EQPreset.custom.rawValue, forKey = "eqPreset")
        eqGains[index] = stepped
    }

    internal val eqPreampDB: Double
        get() {
            val boost = max(0.0, eqGains.max() ?: 0.0)
            return if (boost == 0.0) 0.0 else -boost
        }

    internal val dspEnabled: Boolean
        get() = eqApplied || aiRestorationStatus == AIRestorationStatus.active

    internal var usbPermissionRequired: Boolean
        get() = _usbPermissionRequired.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _usbPermissionRequired.wrappedValue = newValue
        }
    internal var _usbPermissionRequired: skip.model.Published<Boolean> = skip.model.Published(false)

    internal fun requestUsbDirectPermission() {
        sharedPlayerBridge?.requestUsbDirectPermission()
    }
    internal var usbCapability: String
        get() = _usbCapability.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _usbCapability.wrappedValue = newValue
        }
    internal var _usbCapability: skip.model.Published<String> = skip.model.Published("")
    internal var usbDiagnostic: String
        get() = _usbDiagnostic.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _usbDiagnostic.wrappedValue = newValue
        }
    internal var _usbDiagnostic: skip.model.Published<String> = skip.model.Published("")

    fun didUpdateUSBDiagnostic(diagnostic: String) {
        if (usbDiagnostic != diagnostic) {
            usbDiagnostic = diagnostic
        }
    }
    var usbHardwareVolumeOnly: Boolean
        get() = _usbHardwareVolumeOnly.wrappedValue
        set(newValue) {
            val oldValue = this.usbHardwareVolumeOnly
            objectWillChange.send()
            _usbHardwareVolumeOnly.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != usbHardwareVolumeOnly) {
                    sharedPlayerBridge?.setUsbHardwareVolumeOnly(usbHardwareVolumeOnly)
                }
            }
        }
    var _usbHardwareVolumeOnly: skip.model.Published<Boolean> = skip.model.Published(true)
    var preferLocalPlaylistAudio: Boolean
        get() = _preferLocalPlaylistAudio.wrappedValue
        set(newValue) {
            val oldValue = this.preferLocalPlaylistAudio
            objectWillChange.send()
            _preferLocalPlaylistAudio.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != preferLocalPlaylistAudio) {
                    sharedPlayerBridge?.setPreferLocalPlaylistAudio(preferLocalPlaylistAudio)
                }
            }
        }
    var _preferLocalPlaylistAudio: skip.model.Published<Boolean> = skip.model.Published(true)
    var gaplessPreferred: Boolean
        get() = _gaplessPreferred.wrappedValue
        set(newValue) {
            val oldValue = this.gaplessPreferred
            objectWillChange.send()
            _gaplessPreferred.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != gaplessPreferred) {
                    sharedPlayerBridge?.setGaplessPreferred(gaplessPreferred)
                }
            }
        }
    var _gaplessPreferred: skip.model.Published<Boolean> = skip.model.Published(false)
    private var syncingUSBPreference = false

    fun didUpdateUSBPreference(enabled: Boolean, permissionRequired: Boolean, capability: String) {
        syncingUSBPreference = true
        if (usbBitPerfectEnabled != enabled) {
            usbBitPerfectEnabled = enabled
        }
        if (usbPermissionRequired != permissionRequired) {
            usbPermissionRequired = permissionRequired
        }
        if (usbCapability != capability) {
            usbCapability = capability
        }
        syncingUSBPreference = false
    }

    internal var smartPlaylistTracks: Array<Track>
        get() = _smartPlaylistTracks.wrappedValue.sref({ this.smartPlaylistTracks = it })
        private set(newValue) {
            objectWillChange.send()
            _smartPlaylistTracks.wrappedValue = newValue.sref()
        }
    internal var _smartPlaylistTracks: skip.model.Published<Array<Track>> = skip.model.Published(arrayOf())
    internal var smartPlaylistLoading: Boolean
        get() = _smartPlaylistLoading.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _smartPlaylistLoading.wrappedValue = newValue
        }
    internal var _smartPlaylistLoading: skip.model.Published<Boolean> = skip.model.Published(false)
    private var smartPlaylistRule = ""

    internal fun resumeAlbum(tracks: Array<Track>) {
        sharedPlayerBridge?.resumeAlbum(tracks)
    }

    internal fun pinPlaylist(playlist: PlaylistSummary) {
        sharedPlayerBridge?.pinPlaylist(playlist.id, name = playlist.name)
    }

    internal fun saveSmartSnapshot(name: String) {
        sharedPlayerBridge?.saveSmartSnapshot(name, tracks = smartPlaylistTracks)
    }

    internal fun editPlaylistTracks(tracks: Array<Track>, source: PlaylistSummary, target: PlaylistSummary?, move: Boolean) {
        sharedPlayerBridge?.editPlaylistTracks(tracks, sourceID = source.id, targetID = target?.id, move = move)
    }

    internal fun loadSmartPlaylist(rule: String) {
        smartPlaylistRule = rule
        smartPlaylistLoading = true
        smartPlaylistTracks = arrayOf()
        sharedPlayerBridge?.loadSmartPlaylist(rule)
    }

    fun didLoadSmartPlaylist(rule: String, tracks: Array<Track>) {
        if (smartPlaylistRule != rule) {
            return
        }
        smartPlaylistLoading = false
        smartPlaylistTracks = tracks
    }

    fun didRestoreEqualizer(gains: Array<Double>) {
        if (gains.count == eqGains.count && gains != eqGains) {
            eqPreset = EQPreset.custom
            UserDefaults.standard.set(EQPreset.custom.rawValue, forKey = "eqPreset")
            eqGains = gains
        }
    }

    fun didRestoreDisplaySettings(searchYouTube: Boolean, lyricsSize: Double) {
        searchStartsOnYouTube = searchYouTube
        lyricsFontSize = if (lyricsSize.isFinite) lyricsSize else 15.0
    }

    internal fun resumeOnSystemOutput() {
        sharedPlayerBridge?.resumeOnSystemOutput()
    }

    internal fun checkAppUpdate() {
        sharedPlayerBridge?.checkAppUpdate()
    }

    internal fun exportBackup() {
        sharedPlayerBridge?.exportBackup()
    }
    internal fun importBackup() {
        sharedPlayerBridge?.importBackup()
    }

    var usbBitPerfectEnabled: Boolean
        get() = _usbBitPerfectEnabled.wrappedValue
        set(newValue) {
            val oldValue = this.usbBitPerfectEnabled
            objectWillChange.send()
            _usbBitPerfectEnabled.wrappedValue = newValue
            if (!suppresssideeffects) {
                if (oldValue != usbBitPerfectEnabled && !syncingUSBPreference) {
                    sharedPlayerBridge?.setUsbBitPerfectEnabled(usbBitPerfectEnabled)
                }
            }
        }
    var _usbBitPerfectEnabled: skip.model.Published<Boolean> = skip.model.Published(false)

    internal var outputTitle: String
        get() = _outputTitle.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _outputTitle.wrappedValue = newValue
        }
    internal var _outputTitle: skip.model.Published<String> = skip.model.Published("OUTPUT")
    internal var outputDetail: String
        get() = _outputDetail.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _outputDetail.wrappedValue = newValue
        }
    internal var _outputDetail: skip.model.Published<String> = skip.model.Published("USB AUDIO")
    internal var routeLine: String
        get() = _routeLine.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _routeLine.wrappedValue = newValue
        }
    internal var _routeLine: skip.model.Published<String> = skip.model.Published("USB · READY")
    internal var outputSampleRate: Double
        get() = _outputSampleRate.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _outputSampleRate.wrappedValue = newValue
        }
    internal var _outputSampleRate: skip.model.Published<Double> = skip.model.Published(48000.0)
    internal var usesPlayerItemPlayback: Boolean
        get() = _usesPlayerItemPlayback.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _usesPlayerItemPlayback.wrappedValue = newValue
        }
    internal var _usesPlayerItemPlayback: skip.model.Published<Boolean> = skip.model.Published(false)
    var eqApplied: Boolean
        get() = _eqApplied.wrappedValue
        set(newValue) {
            objectWillChange.send()
            _eqApplied.wrappedValue = newValue
        }
    var _eqApplied: skip.model.Published<Boolean> = skip.model.Published(false)

    private var lyricsRequestKey: String? = null

    constructor() {
        suppresssideeffects = true
        try {
            val storedAI = UserDefaults.standard.bool(forKey = "dauEnabled")
            this._aiRestorationEnabled = skip.model.Published(if (storedAI) storedAI else true)
            val storedStrength = UserDefaults.standard.double(forKey = "dauStrength")
            this._aiStrength = skip.model.Published(if (storedStrength > 0) storedStrength else 0.68)
            this._eqEnabled = skip.model.Published(UserDefaults.standard.bool(forKey = "eqEnabled"))
            UserDefaults.standard.string(forKey = "eqGainsText")?.let { text ->
                val parts = text.components(separatedBy = ",")
                if (parts.count == 5) {
                    (parts.compactMap({ it -> Double(it) }) as Array<Double>?).sref()?.let { parsed ->
                        if (parsed.count == 5) {
                            this._eqGains = skip.model.Published(parsed)
                        }
                    }
                }
            }
            UserDefaults.standard.string(forKey = "streamQuality")?.let { raw ->
                this._streamQuality = skip.model.Published(StreamQuality(rawValue = raw) ?: StreamQuality.high)
            }
            UserDefaults.standard.string(forKey = "eqPreset")?.let { rawPreset ->
                EQPreset(rawValue = rawPreset)?.let { preset ->
                    this._eqPreset = skip.model.Published(preset)
                }
            }
            this._repeatEnabled = skip.model.Published(UserDefaults.standard.bool(forKey = "repeatEnabled"))
            UserDefaults.standard.set(false, forKey = "shuffleEnabled")
            val storedLyricsSize = UserDefaults.standard.double(forKey = "lyricsFontSize")
            this._lyricsFontSize = skip.model.Published(if (storedLyricsSize > 0) storedLyricsSize else 15.0)
        } finally {
            suppresssideeffects = false
        }
    }

    // MARK: Computed display values

    internal val playbackDurationText: String
        get() = TimeFormat.text(duration)

    internal val outputRateText: String
        get() {
            val rate = outputSampleRate
            if (rate <= 0) {
                return "—"
            }
            val khz = rate / 1000
            if (abs(khz.rounded() - khz) < 0.0001) {
                return "${Int(khz.rounded())}kHz"
            }
            return String(format = "%.1fkHz", khz)
        }

    internal val activeRouteText: String
        get() = routeLine

    internal val aiStatusLabel: String
        get() {
            if (!aiRestorationEnabled) {
                return "OFF"
            }
            when (aiRestorationStatus) {
                AIRestorationStatus.active -> return "処理中"
                AIRestorationStatus.bypassed -> return "待機中"
                AIRestorationStatus.unavailable -> return "利用できません"
            }
        }

    internal val eqStatusLabel: String
        get() = if (eqApplied) "ON" else "OFF"

    // MARK: Library

    internal fun reloadLibrary() {
        isLoadingLibrary = true
        sharedPlayerBridge?.reloadLibrary()
    }

    internal fun reloadPlaylists() {
        sharedPlayerBridge?.reloadPlaylists()
    }

    internal fun reloadRecent() {
        sharedPlayerBridge?.reloadRecent()
    }

    internal fun requestAddMusic() {
        sharedPlayerBridge?.requestAddMusic()
    }

    // MARK: Playback

    internal fun select(track: Track, autoplay: Boolean = true, context: Array<Track>? = null) {
        sharedPlayerBridge?.select(track, contextTracks = context, autoplay = autoplay)
        // Re-assert queue behaviors after the host rebuilds the queue.
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    internal fun enqueue(track: Track) {
        sharedPlayerBridge?.enqueue(track)
    }

    internal fun playNext(track: Track) {
        sharedPlayerBridge?.playNext(track)
    }

    internal fun play(tracks: Array<Track>, startingAt: Int = 0) {
        val index = startingAt
        sharedPlayerBridge?.play(tracks = tracks, startingAt = index)
        // Re-assert queue behaviors: the host controller may have been recreated
        // since the toggles were last pressed.
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    /// Queue the tracks in a freshly randomized order and play them
    /// sequentially (queue-shuffle style; the player's own shuffle stays off
    /// so the visible queue order is the play order).
    internal fun playShuffled(tracks: Array<Track>) {
        sharedPlayerBridge?.playShuffled(tracks = tracks)
        sharedPlayerBridge?.setRepeat(repeatEnabled)
    }

    internal fun togglePlay() {
        sharedPlayerBridge?.togglePlay()
    }

    internal fun play() {
        sharedPlayerBridge?.play()
    }

    internal fun pause() {
        sharedPlayerBridge?.pause()
    }

    internal fun next() {
        sharedPlayerBridge?.next()
    }

    internal fun previous() {
        sharedPlayerBridge?.previous()
    }

    internal fun seek(to: Double) {
        val value = to
        sharedPlayerBridge?.seek(to = value)
    }

    // MARK: YouTube

    internal fun searchYouTube(rawQuery: String, mode: String = "normal") {
        val query = rawQuery.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
        if (query.isEmpty) {
            return
        }
        isSearchingYouTube = true
        youtubeSearchError = null
        sharedPlayerBridge?.searchYouTube(query, mode = mode)
    }

    /// Search YouTube Music for curated "Presenting <artist>" playlists.
    internal fun searchYouTubePlaylists(rawQuery: String) {
        val query = rawQuery.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
        if (query.isEmpty) {
            return
        }
        isSearchingYouTubePlaylists = true
        youtubePlaylistError = null
        youtubePlaylists = arrayOf()
        sharedPlayerBridge?.searchYouTubePlaylists(query)
    }

    /// Import a found "Presenting …" playlist through the normal import flow.
    internal fun importYouTubePlaylist(playlist: YouTubePlaylist) {
        sharedPlayerBridge?.preparePlaylistImport(sourceID = playlist.id, videoID = null)
    }

    // MARK: Recommendations

    /// Generate a "For You" playlist in the given mode:
    /// "myMix" / "songRadio" / "neverHeard" / "personalized" / "tag:<genre>".
    internal fun generateRecommendations(mode: String) {
        if (isGeneratingRecommendations) {
            return
        }
        isGeneratingRecommendations = true
        recommendError = null
        recommendResults = arrayOf()
        recommendProgress = null
        recommendMode = mode
        sharedPlayerBridge?.generateRecommendations(mode)
    }

    internal fun cancelRecommendation() {
        sharedPlayerBridge?.cancelRecommendation()
    }

    /// Opt-in for sending the login cookie with personalized feed requests.
    internal fun setRecommendationUseAccount(enabled: Boolean) {
        recommendUseAccount = enabled
        sharedPlayerBridge?.setRecommendationUseAccount(enabled)
    }

    /// Save the last generated For You list into the playlist store.
    internal fun saveRecommendationPlaylist() {
        sharedPlayerBridge?.saveRecommendationPlaylist()
    }

    /// Open the YouTube cookie login screen.
    internal fun requestYouTubeLogin() {
        sharedPlayerBridge?.requestYouTubeLogin()
    }

    // MARK: YouTube account content

    /// Re-check the stored YouTube Music cookie/account. When [loadMixes] is
    /// true, the account mix list is also refreshed if the account is valid.
    internal fun refreshYouTubeAccount(loadMixes: Boolean = false) {
        isCheckingYouTubeAccount = true
        sharedPlayerBridge?.refreshYouTubeAccount(loadMixes = loadMixes)
    }

    /// Load the account's mixes from the logged-in home feed.
    internal fun loadAccountMixes() {
        if (!isYouTubeLoggedIn) {
            return
        }
        isLoadingAccountMixes = true
        accountMixesError = null
        sharedPlayerBridge?.loadAccountMixes()
    }

    internal fun loadLikedMusic() {
        if (!isYouTubeLoggedIn || isLoadingLikedMusic) {
            return
        }
        val bridge_0 = sharedPlayerBridge
        if (bridge_0 == null) {
            return
        }
        isLoadingLikedMusic = true
        likedMusicError = null
        bridge_0.loadLikedMusic()
    }

    fun didLoadLikedMusic(videos: Array<YouTubeVideo>, error: String?) {
        likedMusic = videos
        likedMusicError = error
        isLoadingLikedMusic = false
    }

    /// Queue-play the logged-in account's Liked Music playlist.
    internal fun playLikedMusic() {
        if (!isYouTubeLoggedIn || isLoadingAccountContent) {
            return
        }
        isLoadingAccountContent = true
        accountContentError = null
        accountContentProgress = "高く評価した曲を読み込み中…"
        sharedPlayerBridge?.playLikedMusic()
    }

    /// Fetch the logged-in account's Liked Music and save it as a local playlist.
    internal fun saveLikedMusicPlaylist() {
        if (!isYouTubeLoggedIn || isSavingLikedMusic) {
            return
        }
        isSavingLikedMusic = true
        sharedPlayerBridge?.saveLikedMusicPlaylist()
    }

    /// Queue-play one account mix from the personalized home feed.
    internal fun playAccountMix(mix: AccountMix) {
        if (!isYouTubeLoggedIn || isLoadingAccountContent) {
            return
        }
        isLoadingAccountContent = true
        accountContentError = null
        accountContentProgress = "「${mix.title}」を読み込み中…"
        sharedPlayerBridge?.playAccountMix(mix)
    }

    /// Re-fetch an imported YouTube playlist and append new tracks.
    internal fun refreshPlaylist(playlist: PlaylistSummary) {
        sharedPlayerBridge?.refreshPlaylist(playlist.id)
    }

    // MARK: Download management

    internal fun fetchDownloadList() {
        sharedPlayerBridge?.fetchDownloadList()
    }

    /// Delete one downloaded track (row long-press menu).
    internal fun deleteDownload(track: Track) {
        sharedPlayerBridge?.deleteDownloadIds(arrayOf(track.id))
    }

    /// Delete the selected downloads from the management screen.
    internal fun deleteDownloads(items: Array<DownloadInfo>) {
        if (items.isEmpty) {
            return
        }
        sharedPlayerBridge?.deleteDownloadIds(items.map { it -> it.id })
    }

    internal fun streamYouTube(video: YouTubeVideo) {
        sharedPlayerBridge?.streamYouTube(video)
    }

    internal fun downloadYouTube(video: YouTubeVideo, autoplay: Boolean, playlistID: String? = null) {
        if (downloadProgress[video.id] != null) {
            return
        }
        val bridge_1 = sharedPlayerBridge
        if (bridge_1 == null) {
            return
        }
        downloadRequests[video.id] = video
        didUpdateDownloadProgress(videoID = video.id, value = 0.0, error = null)
        bridge_1.downloadYouTube(video, autoplay = autoplay, playlistID = playlistID)
    }

    internal fun downloadCurrentYouTube() {
        val track_0 = current.sref()
        if (track_0 == null) {
            return
        }
        val videoID_0 = track_0.videoID
        if (videoID_0 == null) {
            return
        }
        val video = YouTubeVideo(id = videoID_0, title = track_0.title, channel = track_0.artist, duration = Int(track_0.duration), thumbnailURL = null)
        downloadYouTube(video, autoplay = false)
    }

    internal fun openInYouTube() {
        val track_1 = current.sref()
        if (track_1 == null) {
            return
        }
        sharedPlayerBridge?.openInYouTube(track_1)
    }

    // MARK: Lyrics

    internal fun loadLyrics(force: Boolean = false) {
        val track_2 = current.sref()
        if (track_2 == null) {
            return
        }
        val key = "${track_2.title}|${track_2.artist}"
        if (!force && (lyricsState == LyricsState.loaded) && (lyricsRequestKey == key)) {
            return
        }
        lyricsRequestKey = key
        lyricsState = LyricsState.loading
        sharedPlayerBridge?.loadLyrics(title = track_2.title, artist = track_2.artist, album = track_2.album, duration = track_2.duration, force = force)
    }

    // MARK: Playlists

    internal fun createPlaylist(named: String, completion: (PlaylistSummary?) -> Unit) {
        val name = named
        sharedPlayerBridge?.createPlaylist(named = name, completion = completion)
    }

    internal fun renamePlaylist(playlist: PlaylistSummary, to: String) {
        val name = to
        sharedPlayerBridge?.renamePlaylist(playlist.id, to = name)
    }

    internal fun deletePlaylist(playlist: PlaylistSummary) {
        sharedPlayerBridge?.deletePlaylist(playlist.id)
    }

    internal fun add(track: Track, to: PlaylistSummary) {
        val playlist = to
        sharedPlayerBridge?.add(track, to = playlist.id)
    }

    internal fun remove(track: Track, from: PlaylistSummary, completion: () -> Unit) {
        val playlist = from
        sharedPlayerBridge?.remove(track, from = playlist.id, completion = completion)
    }

    internal fun tracks(in_: PlaylistSummary, completion: (Array<Track>) -> Unit) {
        val playlist = in_
        sharedPlayerBridge?.tracks(in_ = playlist.id, completion = completion)
    }

    // MARK: Shared links

    internal fun handleSharedLink(url: URL): Boolean {
        return sharedPlayerBridge?.handleSharedLink(url.absoluteString) ?: false
    }

    internal fun confirmPlaylistImport(request: PlaylistImportRequest, download: Boolean) {
        pendingPlaylistImport = null
        playlistImportProgress = if (download) "ダウンロードを開始します…" else "追加しています…"
        sharedPlayerBridge?.confirmPlaylistImport(request, download = download)
    }

    internal fun cancelPlaylistImport() {
        pendingPlaylistImport = null
        sharedPlayerBridge?.cancelPlaylistImport()
    }

    // MARK: Host-pushed updates
    // The Kotlin bridge calls these when platform data changes.

    fun didLoadLibrary(tracks: Array<Track>) {
        library = tracks
        isLoadingLibrary = false
    }

    fun didLoadRecent(tracks: Array<Track>) {
        recentTracks = tracks
    }

    fun didLoadPlaylists(summaries: Array<PlaylistSummary>) {
        playlists = summaries
    }

    fun didUpdateQueue(tracks: Array<Track>) {
        queueTracks = tracks
    }

    /// Replace one track in the lists after the host probes its format
    /// specs (sample rate / bit depth / bitrate).
    fun didUpdateTrackSpec(track: Track) {
        library = library.map { it -> if (it.id == track.id) track else it }
        recentTracks = recentTracks.map { it -> if (it.id == track.id) track else it }
        queueTracks = queueTracks.map { it -> if (it.id == track.id) track else it }
        if (current?.id == track.id) {
            current = track
        }
    }

    fun didUpdatePlayback(current: Track?, isPlaying: Boolean, position: Double, duration: Double, isBuffering: Boolean) {
        val previousID = this.current?.id
        this.current = current
        this.isPlaying = isPlaying
        this.position = position
        this.duration = duration
        this.isBufferingStream = isBuffering
        if (previousID != current?.id) {
            lyricsRequestKey = null
            lyrics = null
            lyricsState = LyricsState.idle
        }
    }

    fun didReceiveYouTubeResults(results: Array<YouTubeVideo>, error: String?) {
        youtubeResults = results
        isSearchingYouTube = false
        youtubeSearchError = error
    }

    fun didUpdateRecommendationProgress(message: String?) {
        recommendProgress = message
    }

    fun didReceiveRecommendations(results: Array<YouTubeVideo>, error: String?) {
        recommendResults = results
        isGeneratingRecommendations = false
        recommendError = error
        recommendProgress = null
    }

    fun didLoadRecommendationUseAccount(enabled: Boolean) {
        recommendUseAccount = enabled
    }

    fun didUpdateAccountStatus(loggedIn: Boolean, account: YouTubeAccount?, warning: String?) {
        val changedAccount = youtubeAccount != account
        isYouTubeLoggedIn = loggedIn
        youtubeAccount = account
        youtubeAccountWarning = warning
        isCheckingYouTubeAccount = false
        if (!loggedIn || changedAccount) {
            didLoadLikedMusic(arrayOf(), error = null)
            accountMixes = arrayOf()
            accountMixesError = null
            isLoadingAccountMixes = false
            isSavingLikedMusic = false
        }
    }

    fun didUpdateAccountMixes(mixes: Array<AccountMix>, error: String?) {
        accountMixes = mixes
        accountMixesError = error
        isLoadingAccountMixes = false
    }

    fun didBeginAccountMixesLoad() {
        isLoadingAccountMixes = true
        accountMixesError = null
    }

    fun didUpdateAccountContent(progress: String?, error: String?) {
        accountContentProgress = progress
        accountContentError = error
        isLoadingAccountContent = progress != null
    }

    fun didUpdateLikedMusicSave(saving: Boolean) {
        isSavingLikedMusic = saving
    }

    fun didUpdateDownloadProgress(videoID: String, value: Double?, error: String?) {
        var updated = downloadProgress.sref()
        var errors = downloadErrors.sref()
        if (value != null) {
            updated[videoID] = value
        } else {
            updated[videoID] = null
        }
        if (error != null) {
            errors[videoID] = error
        } else {
            errors[videoID] = null
            if (value == null) {
                downloadRequests[videoID] = null
            }
        }
        downloadProgress = updated
        downloadErrors = errors
    }

    fun didReceiveLyrics(result: LyricsResult?, state: LyricsState) {
        lyrics = result
        lyricsState = state
    }

    fun didReceiveImportMessage(message: String?) {
        importMessage = message
    }

    fun didReceivePlaylistImport(request: PlaylistImportRequest?) {
        pendingPlaylistImport = request
        if (request == null) {
            playlistImportProgress = null
            isSearchingYouTubePlaylists = false
        }
    }

    fun didReceiveYouTubePlaylists(playlists: Array<YouTubePlaylist>, error: String?) {
        youtubePlaylists = playlists
        youtubePlaylistError = error
        isSearchingYouTubePlaylists = false
    }

    fun didReceiveDownloadList(items: Array<DownloadInfo>) {
        downloadList = items
    }

    fun didUpdatePlaylistImportProgress(progress: String?) {
        playlistImportProgress = progress
    }

    fun didUpdateOutput(title: String, detail: String, line: String, rate: Double, usesPlayerItem: Boolean) {
        outputTitle = title
        outputDetail = detail
        routeLine = line
        outputSampleRate = rate
        usesPlayerItemPlayback = usesPlayerItem
    }

    internal var aiInferenceCount: Long
        get() = _aiInferenceCount.wrappedValue
        private set(newValue) {
            objectWillChange.send()
            _aiInferenceCount.wrappedValue = newValue
        }
    internal var _aiInferenceCount: skip.model.Published<Long> = skip.model.Published(0)

    fun didUpdateAIRestoration(active: Boolean, inferenceMs: Double, inferenceCount: Long = 0, unavailable: Boolean = false) {
        aiRestorationStatus = if (unavailable) AIRestorationStatus.unavailable else (if (active) AIRestorationStatus.active else AIRestorationStatus.bypassed)
        aiInferenceMs = inferenceMs
        aiInferenceCount = inferenceCount
    }

    fun didUpdateEQ(applied: Boolean) {
        eqApplied = applied
    }

    private var suppresssideeffects = false

    @androidx.annotation.Keep
    companion object {

        val shared = PlayerModel()
    }
}

enum class AIRestorationStatus {
    active,
    bypassed,
    unavailable;

    @androidx.annotation.Keep
    companion object {
    }
}

@androidx.annotation.Keep
enum class EQPreset(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
    flat("flat"),
    bass("bass"),
    vocal("vocal"),
    bassVocal("bassVocal"),
    vShape("vShape"),
    clarity("clarity"),
    custom("custom");

    override val id: String
        get() = rawValue

    internal val title: String
        get() {
            when (this) {
                EQPreset.flat -> return "FLAT"
                EQPreset.bass -> return "BASS"
                EQPreset.vocal -> return "VOCAL"
                EQPreset.bassVocal -> return "BASS + VOCAL"
                EQPreset.vShape -> return "V-SHAPE"
                EQPreset.clarity -> return "CLARITY"
                EQPreset.custom -> return "CUSTOM"
            }
        }

    internal val gains: Array<Double>
        get() {
            when (this) {
                EQPreset.flat -> return arrayOf(0.0, 0.0, 0.0, 0.0, 0.0)
                EQPreset.bass -> return arrayOf(6.0, 4.0, 0.0, -1.0, -1.0)
                EQPreset.vocal -> return arrayOf(-1.0, 0.0, 4.0, 3.0, 0.0)
                EQPreset.bassVocal -> return arrayOf(5.0, 3.0, 3.0, 2.0, 0.0)
                EQPreset.vShape -> return arrayOf(5.0, 2.0, -2.0, 3.0, 5.0)
                EQPreset.clarity -> return arrayOf(-2.0, -1.0, 2.0, 4.0, 5.0)
                EQPreset.custom -> return arrayOf(0.0, 0.0, 0.0, 0.0, 0.0)
            }
        }

    @androidx.annotation.Keep
    companion object: CaseIterableCompanion<EQPreset> {

        /// CUSTOM is only produced by moving a band by hand.
        internal val selectable: Array<EQPreset>
            get() = arrayOf(EQPreset.flat, EQPreset.bass, EQPreset.vocal, EQPreset.bassVocal, EQPreset.vShape, EQPreset.clarity)

        fun init(rawValue: String): EQPreset? {
            return when (rawValue) {
                "flat" -> EQPreset.flat
                "bass" -> EQPreset.bass
                "vocal" -> EQPreset.vocal
                "bassVocal" -> EQPreset.bassVocal
                "vShape" -> EQPreset.vShape
                "clarity" -> EQPreset.clarity
                "custom" -> EQPreset.custom
                else -> null
            }
        }

        override val allCases: Array<EQPreset>
            get() = arrayOf(flat, bass, vocal, bassVocal, vShape, clarity, custom)
    }
}

fun EQPreset(rawValue: String): EQPreset? = EQPreset.init(rawValue = rawValue)

enum class EqualizerBand {
    ;

    @androidx.annotation.Keep
    companion object {
        internal val frequencies: Array<Double> = arrayOf(60.0, 250.0, 1_000.0, 4_000.0, 12_000.0)
        internal val labels = arrayOf("60", "250", "1k", "4k", "12k")
        internal val range: ClosedRange<Double> = -12.0..12.0
        internal val step: Double = 0.5
        internal val count = 5
        internal val lower = -12.0
        internal val upper = 12.0
    }
}
