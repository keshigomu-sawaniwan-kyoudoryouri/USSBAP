package ussbapkit.module

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import skip.lib.*
import skip.lib.Array

import skip.foundation.*
import skip.ui.*
import skip.model.*


// MARK: - Track

@Suppress("MUST_BE_INITIALIZED")
class Track: Identifiable<String>, MutableStruct {
    override val id: String
    var title: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var artist: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var album: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var format: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var bitDepth: Int
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var sampleRate: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var bitrate: Int
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var duration: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var trackNumber: Int? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var artworkData: Data? = null
        get() = field.sref({ this.artworkData = it })
        set(newValue) {
            @Suppress("NAME_SHADOWING") val newValue = newValue.sref()
            willmutate()
            field = newValue
            didmutate()
        }
    var isDownloaded: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    /// True when the track is a YouTube video played from its remote URL.
    var isStreaming: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    constructor(id: String, title: String, artist: String, album: String, format: String, bitDepth: Int, sampleRate: Double, bitrate: Int, duration: Double, trackNumber: Int? = null, artworkData: Data? = null, isDownloaded: Boolean = false, isStreaming: Boolean = false) {
        this.id = id
        this.title = title
        this.artist = artist
        this.album = album
        this.format = format
        this.bitDepth = bitDepth
        this.sampleRate = sampleRate
        this.bitrate = bitrate
        this.duration = duration
        this.trackNumber = trackNumber
        this.artworkData = artworkData
        this.isDownloaded = isDownloaded
        this.isStreaming = isStreaming
    }

    /// YouTube video id for streamed tracks.
    val videoID: String?
        get() {
            if (!isStreaming || !id.hasPrefix("yt:")) {
                return null
            }
            return String(id.dropFirst(3))
        }

    val initial: String
        get() = String(title.prefix(1))

    /// Deterministic fallback colour when a file has no cover art.
    val artworkHue: Double
        get() {
            var seed = 0
            for (unit in album.utf16.sref()) {
                seed += Int(unit)
            }
            return Double(seed % 100) / 100.0
        }

    /// "44.1kHz"
    val sampleRateText: String
        get() {
            if (sampleRate <= 0) {
                return "—"
            }
            val khz = sampleRate / 1000
            if (abs(khz.rounded() - khz) < 0.0001) {
                return "${Int(khz.rounded())}kHz"
            }
            return String(format = "%.1fkHz", khz)
        }

    val bitDepthText: String
        get() = if (bitDepth > 0) "${bitDepth} bit" else "—"
    val bitrateText: String
        get() = if (bitrate > 0) "${bitrate} kbps" else "—"
    val durationText: String
        get() = TimeFormat.text(duration)

    val formatLine: String
        get() {
            val bits = if (bitDepth > 0) "${bitDepth}bit" else "—"
            return "${format} / ${bits} / ${sampleRateText}   ${bitrateText}"
        }

    val searchText: String
        get() = "${title} ${artist} ${album}".lowercased()

    override fun equals(other: Any?): Boolean {
        if (other !is Track) {
            return false
        }
        val lhs = this
        val rhs = other
        return lhs.id == rhs.id && lhs.title == rhs.title && lhs.artist == rhs.artist && lhs.album == rhs.album && lhs.duration == rhs.duration && lhs.artworkData?.count == rhs.artworkData?.count
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as Track
        this.id = copy.id
        this.title = copy.title
        this.artist = copy.artist
        this.album = copy.album
        this.format = copy.format
        this.bitDepth = copy.bitDepth
        this.sampleRate = copy.sampleRate
        this.bitrate = copy.bitrate
        this.duration = copy.duration
        this.trackNumber = copy.trackNumber
        this.artworkData = copy.artworkData
        this.isDownloaded = copy.isDownloaded
        this.isStreaming = copy.isStreaming
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = Track(this as MutableStruct)

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - Lyrics state

@androidx.annotation.Keep
class LyricsLine: Codable {
    val time: Double
    val text: String

    constructor(time: Double, text: String) {
        this.time = time
        this.text = text
    }

    override fun equals(other: Any?): Boolean {
        if (other !is LyricsLine) return false
        return time == other.time && text == other.text
    }

    private enum class CodingKeys(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CodingKey, RawRepresentable<String> {
        time("time"),
        text("text");

        @androidx.annotation.Keep
        companion object {
            fun init(rawValue: String): CodingKeys? {
                return when (rawValue) {
                    "time" -> CodingKeys.time
                    "text" -> CodingKeys.text
                    else -> null
                }
            }
        }
    }

    override fun encode(to: Encoder) {
        val container = to.container(keyedBy = CodingKeys::class)
        container.encode(time, forKey = CodingKeys.time)
        container.encode(text, forKey = CodingKeys.text)
    }

    constructor(from: Decoder) {
        val container = from.container(keyedBy = CodingKeys::class)
        this.time = container.decode(Double::class, forKey = CodingKeys.time)
        this.text = container.decode(String::class, forKey = CodingKeys.text)
    }

    @androidx.annotation.Keep
    companion object: DecodableCompanion<LyricsLine> {
        override fun init(from: Decoder): LyricsLine = LyricsLine(from = from)

        private fun CodingKeys(rawValue: String): CodingKeys? = CodingKeys.init(rawValue = rawValue)
    }
}

class LyricsResult {
    val text: String
    val source: String
    val lines: Array<LyricsLine>

    val isSynced: Boolean
        get() = !lines.isEmpty

    constructor(text: String, source: String, lines: Array<LyricsLine>) {
        this.text = text
        this.source = source
        this.lines = lines.sref()
    }

    override fun equals(other: Any?): Boolean {
        if (other !is LyricsResult) return false
        return text == other.text && source == other.source && lines == other.lines
    }

    @androidx.annotation.Keep
    companion object {
    }
}

sealed class LyricsState {
    class IdleCase: LyricsState() {
    }
    class LoadingCase: LyricsState() {
    }
    class LoadedCase: LyricsState() {
    }
    class NotFoundCase: LyricsState() {
    }
    class FailedCase(val associated0: String): LyricsState() {
        override fun equals(other: Any?): Boolean {
            if (other !is FailedCase) return false
            return associated0 == other.associated0
        }
    }

    @androidx.annotation.Keep
    companion object {
        val idle: LyricsState = IdleCase()
        val loading: LyricsState = LoadingCase()
        val loaded: LyricsState = LoadedCase()
        val notFound: LyricsState = NotFoundCase()
        fun failed(associated0: String): LyricsState = FailedCase(associated0)
    }
}

// MARK: - Verdict

@androidx.annotation.Keep
enum class PathVerdict(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): Codable, RawRepresentable<String> {
    passthroughCandidate("PASSTHROUGH CANDIDATE"),
    resampled("RESAMPLED"),
    processed("PROCESSED"),
    unknown("UNKNOWN");

    val label: String
        get() = rawValue

    override fun encode(to: Encoder) {
        val container = to.singleValueContainer()
        container.encode(rawValue)
    }

    @androidx.annotation.Keep
    companion object: DecodableCompanion<PathVerdict> {

        fun evaluate(source: Double, actual: Double, processing: Boolean): PathVerdict {
            if (processing) {
                return PathVerdict.processed
            }
            if ((source <= 0) || (actual <= 0)) {
                return PathVerdict.unknown
            }
            return if (abs(source - actual) < 1.0) PathVerdict.passthroughCandidate else PathVerdict.resampled
        }

        override fun init(from: Decoder): PathVerdict = PathVerdict(from = from)

        fun init(rawValue: String): PathVerdict? {
            return when (rawValue) {
                "PASSTHROUGH CANDIDATE" -> PathVerdict.passthroughCandidate
                "RESAMPLED" -> PathVerdict.resampled
                "PROCESSED" -> PathVerdict.processed
                "UNKNOWN" -> PathVerdict.unknown
                else -> null
            }
        }
    }
}

fun PathVerdict(rawValue: String): PathVerdict? = PathVerdict.init(rawValue = rawValue)

fun PathVerdict(from: Decoder): PathVerdict {
    val container = from.singleValueContainer()
    val rawValue = container.decode(String::class)
    return PathVerdict(rawValue = rawValue) ?: throw ErrorException(cause = NullPointerException())
}

// MARK: - Time

enum class TimeFormat {
    ;

    @androidx.annotation.Keep
    companion object {
        fun text(seconds: Double): String {
            if (!seconds.isFinite || (seconds < 0)) {
                return "0:00"
            }
            val total = Int(seconds.rounded(FloatingPointRoundingRule.down))
            return String(format = "%d:%02d", total / 60, total % 60)
        }
    }
}

// MARK: - YouTube

/// YouTube metadata cleanup ported from YouTubeMetadata.swift.
enum class YouTubeMetadata {
    ;
    class Display {
        internal val title: String
        internal val artist: String

        internal constructor(title: String, artist: String) {
            this.title = title
            this.artist = artist
        }

        @androidx.annotation.Keep
        companion object {
        }
    }

    @androidx.annotation.Keep
    companion object {

        fun display(title: String, channel: String): YouTubeMetadata.Display {
            val rawTitle = title
            val rawChannel = channel
            val artist = normalizeArtist(rawChannel)
            var title = rawTitle.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
            title = stripNoise(from = title)
            if (!artist.isEmpty) {
                title = stripLeadingArtist(from = title, artist = artist)
            }
            title = stripNoise(from = title)
            title = collapseWhitespace(title)
            if (title.isEmpty) {
                title = rawTitle.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
            }
            if (title.isEmpty) {
                title = "YouTube"
            }
            return Display(title = title, artist = if (artist.isEmpty) "YouTube" else artist)
        }

        fun normalizeArtist(raw: String): String {
            var value = raw.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
            value = replacing("(?i)\\s*[-–—]\\s*topic\\s*\$", in_ = value, with = "")
            value = value.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
            return preferJapanese(value)
        }

        fun stripNoise(from: String): String {
            val title = from
            var value = title
            value = replacing("(?i)\\s*[（(\\[【].*?(?:official|mv|mv\\b|music\\s*video|lyric|audio|video|4k|hd|remaster|full|short|ver\\.?|teaser|10億回).*?[）)\\]】]", in_ = value, with = " ")
            value = replacing("(?i)\\s*[-–—]\\s*(official\\s*)?(music\\s*)?(video|audio|mv|m/v|lyric\\s*video)\\s*\$", in_ = value, with = "")
            value = value.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
            return value
        }

        fun stripLeadingArtist(from: String, artist: String): String {
            val title = from
            val candidates = arrayOf(artist)
            for (candidate in candidates.sref()) {
                val value = candidate.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)
                if (value.isEmpty || !title.lowercased().hasPrefix(value.lowercased())) {
                    continue
                }
                val rest = String(title.dropFirst(value.count)).trimmingCharacters(in_ = CharacterSet(charactersIn = " -–—:："))
                if (!rest.isEmpty) {
                    return rest
                }
            }
            return title
        }

        fun collapseWhitespace(value: String): String = replacing("\\s{2,}", in_ = value, with = " ").trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)

        fun preferJapanese(value: String): String {
            if (value.isEmpty) {
                return ""
            }
            val parts = value
                .components(separatedBy = "  ")
                .flatMap { it -> it.components(separatedBy = " / ") }
                .flatMap { it -> it.components(separatedBy = "｜") }
                .map { it -> it.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines) }
                .filter { it -> !it.isEmpty }
            if (parts.count > 1) {
                parts.first(where = { it -> containsJapanese(it) })?.let { japanese ->
                    return japanese.sref()
                }
            }
            return value
        }

        fun containsJapanese(value: String): Boolean {
            var hasJapanese = false
            for (unit in value.utf16.sref()) {
                if ((unit >= UShort(0x3040) && unit <= UShort(0x30FF)) || (unit >= UShort(0x4E00) && unit <= UShort(0x9FFF))) {
                    hasJapanese = true
                    break
                }
            }
            return hasJapanese
        }

        /// Wrapper over the SkipLib Regex for platform replacement.
        fun replacing(pattern: String, in_: String, with: String): String {
            val value = in_
            val replacement = with
            return Regex(pattern).replace(value, with = replacement)
        }
    }
}

class YouTubeVideo: Identifiable<String> {
    override val id: String
    val title: String
    val channel: String
    /// Seconds; 0 when the result did not report a length.
    val duration: Int
    val thumbnailURL: String?

    constructor(id: String, title: String, channel: String, duration: Int, thumbnailURL: String?) {
        val display = YouTubeMetadata.display(title = title, channel = channel)
        this.id = id
        this.title = display.title
        this.channel = display.artist
        this.duration = duration
        this.thumbnailURL = thumbnailURL
    }

    val durationText: String
        get() {
            if (duration <= 0) {
                return "—"
            }
            val minutes = duration / 60
            val seconds = duration % 60
            return String(format = "%d:%02d", minutes, seconds)
        }

    override fun equals(other: Any?): Boolean {
        if (other !is YouTubeVideo) return false
        return id == other.id && title == other.title && channel == other.channel && duration == other.duration && thumbnailURL == other.thumbnailURL
    }

    @androidx.annotation.Keep
    companion object {
    }
}

@androidx.annotation.Keep
enum class StreamQuality(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
    low("low"),
    medium("medium"),
    high("high");

    override val id: String
        get() = rawValue

    val title: String
        get() {
            when (this) {
                StreamQuality.low -> return "低"
                StreamQuality.medium -> return "中"
                StreamQuality.high -> return "高"
            }
        }

    val detail: String
        get() {
            when (this) {
                StreamQuality.low -> return "48 kbps · 通信量を抑える"
                StreamQuality.medium -> return "128 kbps · 標準"
                StreamQuality.high -> return "最高 · 通常 130 kbps 前後"
            }
        }

    val targetKbps: Int
        get() {
            when (this) {
                StreamQuality.low -> return 48
                StreamQuality.medium -> return 128
                StreamQuality.high -> return 256
            }
        }

    fun save(): Unit = UserDefaults.standard.set(rawValue, forKey = Companion.storageKey)

    @androidx.annotation.Keep
    companion object: CaseIterableCompanion<StreamQuality> {

        val storageKey = "youtubeStreamQuality"

        val saved: StreamQuality
            get() {
                val raw_0 = UserDefaults.standard.string(forKey = storageKey)
                if (raw_0 == null) {
                    return StreamQuality.high
                }
                val quality_0 = StreamQuality(rawValue = raw_0)
                if (quality_0 == null) {
                    return StreamQuality.high
                }
                return quality_0
            }

        fun init(rawValue: String): StreamQuality? {
            return when (rawValue) {
                "low" -> StreamQuality.low
                "medium" -> StreamQuality.medium
                "high" -> StreamQuality.high
                else -> null
            }
        }

        override val allCases: Array<StreamQuality>
            get() = arrayOf(low, medium, high)
    }
}

fun StreamQuality(rawValue: String): StreamQuality? = StreamQuality.init(rawValue = rawValue)

/// A playlist / mix link waiting for the user to choose stream or download.
class PlaylistImportRequest: Identifiable<UUID> {
    override val id: UUID
    val sourceID: String
    val title: String
    val videos: Array<YouTubeVideo>

    constructor(sourceID: String, title: String, videos: Array<YouTubeVideo>) {
        this.id = UUID()
        this.sourceID = sourceID
        this.title = title
        this.videos = videos.sref()
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - Download management

class DownloadInfo: Identifiable<String> {
    override val id: String
    val title: String
    val artist: String
    val bytes: Double
    val isVideo: Boolean

    constructor(id: String, title: String, artist: String, bytes: Double, isVideo: Boolean) {
        this.id = id
        this.title = title
        this.artist = artist
        this.bytes = bytes
        this.isVideo = isVideo
    }

    val sizeText: String
        get() {
            val mb = bytes / 1048576.0
            if (mb >= 1024.0) {
                return String(format = "%.2f GB", mb / 1024.0)
            }
            return String(format = "%.1f MB", mb)
        }

    override fun equals(other: Any?): Boolean {
        if (other !is DownloadInfo) return false
        return id == other.id && title == other.title && artist == other.artist && bytes == other.bytes && isVideo == other.isVideo
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - YouTube playlist (Presenting … search result)

class YouTubePlaylist: Identifiable<String> {
    override val id: String
    val title: String
    val subtitle: String
    val thumbnailURL: String?

    constructor(id: String, title: String, subtitle: String, thumbnailURL: String?) {
        this.id = id
        this.title = title
        this.subtitle = subtitle
        this.thumbnailURL = thumbnailURL
    }

    override fun equals(other: Any?): Boolean {
        if (other !is YouTubePlaylist) return false
        return id == other.id && title == other.title && subtitle == other.subtitle && thumbnailURL == other.thumbnailURL
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - YouTube account

class YouTubeAccount {
    val name: String
    val handle: String?
    val email: String?
    val photoURL: String?

    constructor(name: String, handle: String?, email: String?, photoURL: String?) {
        this.name = name
        this.handle = handle
        this.email = email
        this.photoURL = photoURL
    }

    override fun equals(other: Any?): Boolean {
        if (other !is YouTubeAccount) return false
        return name == other.name && handle == other.handle && email == other.email && photoURL == other.photoURL
    }

    @androidx.annotation.Keep
    companion object {
    }
}

/// An account-dependent mix or playlist card from the personalized home feed.
class AccountMix: Identifiable<String> {
    override val id: String
    val title: String
    val subtitle: String
    val thumbnailURL: String?

    val fromHomeFeed: Boolean
    val shelfTitle: String?

    constructor(id: String, title: String, subtitle: String, thumbnailURL: String?, fromHomeFeed: Boolean = false, shelfTitle: String? = null) {
        this.id = id
        this.title = title
        this.subtitle = subtitle
        this.thumbnailURL = thumbnailURL
        this.fromHomeFeed = fromHomeFeed
        this.shelfTitle = shelfTitle
    }

    override fun equals(other: Any?): Boolean {
        if (other !is AccountMix) return false
        return id == other.id && title == other.title && subtitle == other.subtitle && thumbnailURL == other.thumbnailURL && fromHomeFeed == other.fromHomeFeed && shelfTitle == other.shelfTitle
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - Playlist summary

@Suppress("MUST_BE_INITIALIZED")
class PlaylistSummary: Identifiable<String>, MutableStruct {
    override var id: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var name: String
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var trackCount: Int
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    var updatedAt: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    /// YouTube playlist id when the list was imported from a shared link.
    var sourceID: String? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    constructor(id: String, name: String, trackCount: Int, updatedAt: Double, sourceID: String? = null) {
        this.id = id
        this.name = name
        this.trackCount = trackCount
        this.updatedAt = updatedAt
        this.sourceID = sourceID
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as PlaylistSummary
        this.id = copy.id
        this.name = copy.name
        this.trackCount = copy.trackCount
        this.updatedAt = copy.updatedAt
        this.sourceID = copy.sourceID
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = PlaylistSummary(this as MutableStruct)

    override fun equals(other: Any?): Boolean {
        if (other !is PlaylistSummary) return false
        return id == other.id && name == other.name && trackCount == other.trackCount && updatedAt == other.updatedAt && sourceID == other.sourceID
    }

    @androidx.annotation.Keep
    companion object {
    }
}
