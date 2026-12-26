import Foundation
import SwiftUI


// MARK: - Track

public struct Track: Identifiable, Equatable, Sendable {
    public let id: String
    public var title: String
    public var artist: String
    public var album: String
    public var format: String
    public var bitDepth: Int
    public var sampleRate: Double
    public var bitrate: Int
    public var duration: Double
    public var trackNumber: Int?
    public var artworkData: Data?
    public var isDownloaded: Bool
    /// True when the track is a YouTube video played from its remote URL.
    public var isStreaming: Bool

    public init(
        id: String,
        title: String,
        artist: String,
        album: String,
        format: String,
        bitDepth: Int,
        sampleRate: Double,
        bitrate: Int,
        duration: Double,
        trackNumber: Int? = nil,
        artworkData: Data? = nil,
        isDownloaded: Bool = false,
        isStreaming: Bool = false
    ) {
        self.id = id
        self.title = title
        self.artist = artist
        self.album = album
        self.format = format
        self.bitDepth = bitDepth
        self.sampleRate = sampleRate
        self.bitrate = bitrate
        self.duration = duration
        self.trackNumber = trackNumber
        self.artworkData = artworkData
        self.isDownloaded = isDownloaded
        self.isStreaming = isStreaming
    }

    /// YouTube video id for streamed tracks.
    public var videoID: String? {
        guard isStreaming, id.hasPrefix("yt:") else { return nil }
        return String(id.dropFirst(3))
    }

    public var initial: String {
        String(title.prefix(1))
    }

    /// Deterministic fallback colour when a file has no cover art.
    public var artworkHue: Double {
        var seed = 0
        for unit in album.utf16 {
            seed += Int(unit)
        }
        return Double(seed % 100) / 100.0
    }

    /// "44.1kHz"
    public var sampleRateText: String {
        guard sampleRate > 0 else { return "—" }
        let khz = sampleRate / 1000
        if abs(khz.rounded() - khz) < 0.0001 {
            return "\(Int(khz.rounded()))kHz"
        }
        return String(format: "%.1fkHz", khz)
    }

    public var bitDepthText: String { bitDepth > 0 ? "\(bitDepth) bit" : "—" }
    public var bitrateText: String { bitrate > 0 ? "\(bitrate) kbps" : "—" }
    public var durationText: String { TimeFormat.text(duration) }

    public var formatLine: String {
        let bits = bitDepth > 0 ? "\(bitDepth)bit" : "—"
        return "\(format) / \(bits) / \(sampleRateText)   \(bitrateText)"
    }

    public var searchText: String {
        "\(title) \(artist) \(album)".lowercased()
    }

    static func == (lhs: Track, rhs: Track) -> Bool {
        lhs.id == rhs.id
            && lhs.title == rhs.title
            && lhs.artist == rhs.artist
            && lhs.album == rhs.album
            && lhs.duration == rhs.duration
            && lhs.artworkData?.count == rhs.artworkData?.count
    }
}

// MARK: - Lyrics state

public struct LyricsLine: Codable, Equatable, Sendable {
    public let time: Double
    public let text: String

    public init(time: Double, text: String) {
        self.time = time
        self.text = text
    }
}

public struct LyricsResult: Equatable, Sendable {
    public let text: String
    public let source: String
    public let lines: [LyricsLine]

    public var isSynced: Bool { !lines.isEmpty }

    public init(text: String, source: String, lines: [LyricsLine]) {
        self.text = text
        self.source = source
        self.lines = lines
    }
}

public enum LyricsState: Equatable {
    case idle
    case loading
    case loaded
    case notFound
    case failed(String)
}

// MARK: - Verdict

public enum PathVerdict: String, Codable {
    case passthroughCandidate = "PASSTHROUGH CANDIDATE"
    case resampled = "RESAMPLED"
    case processed = "PROCESSED"
    case unknown = "UNKNOWN"

    public var label: String { rawValue }

    public static func evaluate(source: Double, actual: Double, processing: Bool) -> PathVerdict {
        if processing { return .processed }
        guard source > 0, actual > 0 else { return .unknown }
        return abs(source - actual) < 1.0 ? .passthroughCandidate : .resampled
    }
}

// MARK: - Time

public enum TimeFormat {
    public static func text(_ seconds: Double) -> String {
        guard seconds.isFinite, seconds >= 0 else { return "0:00" }
        let total = Int(seconds.rounded(.down))
        return String(format: "%d:%02d", total / 60, total % 60)
    }
}

// MARK: - YouTube

/// YouTube metadata cleanup ported from YouTubeMetadata.swift.
public enum YouTubeMetadata {
    public struct Display {
        let title: String
        let artist: String
    }

    public static func display(title rawTitle: String, channel rawChannel: String) -> Display {
        let artist = normalizeArtist(rawChannel)
        var title = rawTitle.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
        title = stripNoise(from: title)
        if !artist.isEmpty {
            title = stripLeadingArtist(from: title, artist: artist)
        }
        title = stripNoise(from: title)
        title = collapseWhitespace(title)
        if title.isEmpty {
            title = rawTitle.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
        }
        if title.isEmpty { title = "YouTube" }
        return Display(title: title, artist: artist.isEmpty ? "YouTube" : artist)
    }

    public static func normalizeArtist(_ raw: String) -> String {
        var value = raw.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
        value = replacing("(?i)\\s*[-–—]\\s*topic\\s*$", in: value, with: "")
        value = value.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
        return preferJapanese(value)
    }

    public static func stripNoise(from title: String) -> String {
        var value = title
        value = replacing("(?i)\\s*[（(\\[【].*?(?:official|mv|mv\\b|music\\s*video|lyric|audio|video|4k|hd|remaster|full|short|ver\\.?|teaser|10億回).*?[）)\\]】]", in: value, with: " ")
        value = replacing("(?i)\\s*[-–—]\\s*(official\\s*)?(music\\s*)?(video|audio|mv|m/v|lyric\\s*video)\\s*$", in: value, with: "")
        value = value.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
        return value
    }

    public static func stripLeadingArtist(from title: String, artist: String) -> String {
        let candidates = [artist]
        for candidate in candidates {
            let value = candidate.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
            guard !value.isEmpty, title.lowercased().hasPrefix(value.lowercased()) else { continue }
            let rest = String(title.dropFirst(value.count)).trimmingCharacters(in: CharacterSet(charactersIn: " -–—:："))
            if !rest.isEmpty { return rest }
        }
        return title
    }

    public static func collapseWhitespace(_ value: String) -> String {
        replacing("\\s{2,}", in: value, with: " ").trimmingCharacters(in: CharacterSet.whitespacesAndNewlines)
    }

    public static func preferJapanese(_ value: String) -> String {
        guard !value.isEmpty else { return "" }
        let parts = value
            .components(separatedBy: "  ")
            .flatMap { $0.components(separatedBy: " / ") }
            .flatMap { $0.components(separatedBy: "｜") }
            .map { $0.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        if parts.count > 1, let japanese = parts.first(where: { containsJapanese($0) }) {
            return japanese
        }
        return value
    }

    public static func containsJapanese(_ value: String) -> Bool {
        var hasJapanese = false
        for unit in value.utf16 {
            if (unit >= UInt16(0x3040) && unit <= UInt16(0x30FF)) || (unit >= UInt16(0x4E00) && unit <= UInt16(0x9FFF)) {
                hasJapanese = true
                break
            }
        }
        return hasJapanese
    }

    /// Wrapper over the SkipLib Regex for platform replacement.
    public static func replacing(_ pattern: String, in value: String, with replacement: String) -> String {
        Regex(pattern).replace(value, with: replacement)
    }
}

public struct YouTubeVideo: Identifiable, Equatable, Sendable {
    public let id: String
    public let title: String
    public let channel: String
    /// Seconds; 0 when the result did not report a length.
    public let duration: Int
    public let thumbnailURL: String?

    public init(id: String, title: String, channel: String, duration: Int, thumbnailURL: String?) {
        let display = YouTubeMetadata.display(title: title, channel: channel)
        self.id = id
        self.title = display.title
        self.channel = display.artist
        self.duration = duration
        self.thumbnailURL = thumbnailURL
    }

    public var durationText: String {
        guard duration > 0 else { return "—" }
        let minutes = duration / 60
        let seconds = duration % 60
        return String(format: "%d:%02d", minutes, seconds)
    }
}

public enum StreamQuality: String, CaseIterable, Identifiable, Sendable {
    case low
    case medium
    case high

    public static let storageKey = "youtubeStreamQuality"

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .low: return "低"
        case .medium: return "中"
        case .high: return "高"
        }
    }

    public var detail: String {
        switch self {
        case .low: return "48 kbps · 通信量を抑える"
        case .medium: return "128 kbps · 標準"
        case .high: return "最高 · 通常 130 kbps 前後"
        }
    }

    public var targetKbps: Int {
        switch self {
        case .low: return 48
        case .medium: return 128
        case .high: return 256
        }
    }

    public static var saved: StreamQuality {
        guard let raw = UserDefaults.standard.string(forKey: storageKey),
              let quality = StreamQuality(rawValue: raw) else {
            return .high
        }
        return quality
    }

    public func save() {
        UserDefaults.standard.set(rawValue, forKey: Self.storageKey)
    }
}

/// A playlist / mix link waiting for the user to choose stream or download.
public struct PlaylistImportRequest: Identifiable {
    public let id: UUID
    public let sourceID: String
    public let title: String
    public let videos: [YouTubeVideo]

    public init(sourceID: String, title: String, videos: [YouTubeVideo]) {
        self.id = UUID()
        self.sourceID = sourceID
        self.title = title
        self.videos = videos
    }
}

// MARK: - Download management

public struct DownloadInfo: Identifiable, Equatable, Sendable {
    public let id: String
    public let title: String
    public let artist: String
    public let bytes: Double
    public let isVideo: Bool

    public init(id: String, title: String, artist: String, bytes: Double, isVideo: Bool) {
        self.id = id
        self.title = title
        self.artist = artist
        self.bytes = bytes
        self.isVideo = isVideo
    }

    public var sizeText: String {
        let mb = bytes / 1048576.0
        if mb >= 1024.0 {
            return String(format: "%.2f GB", mb / 1024.0)
        }
        return String(format: "%.1f MB", mb)
    }
}

// MARK: - YouTube playlist (Presenting … search result)

public struct YouTubePlaylist: Identifiable, Equatable {
    public let id: String
    public let title: String
    public let subtitle: String
    public let thumbnailURL: String?

    public init(id: String, title: String, subtitle: String, thumbnailURL: String?) {
        self.id = id
        self.title = title
        self.subtitle = subtitle
        self.thumbnailURL = thumbnailURL
    }
}

// MARK: - YouTube account

public struct YouTubeAccount: Equatable, Sendable {
    public let name: String
    public let handle: String?
    public let email: String?
    public let photoURL: String?

    public init(name: String, handle: String?, email: String?, photoURL: String?) {
        self.name = name
        self.handle = handle
        self.email = email
        self.photoURL = photoURL
    }
}

/// An account-dependent mix or playlist card from the personalized home feed.
public struct AccountMix: Identifiable, Equatable, Sendable {
    public let id: String
    public let title: String
    public let subtitle: String
    public let thumbnailURL: String?

    public let fromHomeFeed: Bool
    public let shelfTitle: String?

    public init(id: String, title: String, subtitle: String, thumbnailURL: String?, fromHomeFeed: Bool = false, shelfTitle: String? = nil) {
        self.id = id
        self.title = title
        self.subtitle = subtitle
        self.thumbnailURL = thumbnailURL
        self.fromHomeFeed = fromHomeFeed
        self.shelfTitle = shelfTitle
    }
}

// MARK: - Playlist summary

public public struct PlaylistSummary: Identifiable, Equatable {
    public var id: String
    public var name: String
    public var trackCount: Int
    public var updatedAt: Double
    /// YouTube playlist id when the list was imported from a shared link.
    public var sourceID: String? = nil

    public init(id: String, name: String, trackCount: Int, updatedAt: Double, sourceID: String? = nil) {
        self.id = id
        self.name = name
        self.trackCount = trackCount
        self.updatedAt = updatedAt
        self.sourceID = sourceID
    }
}
