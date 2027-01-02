import SwiftUI

struct HomeView: View {
    @ObservedObject var player: PlayerModel
    var openLibrary: () -> Void
    var openStream: () -> Void
    @State private var outputExpanded = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            LazyVStack(alignment: .leading, spacing: 22) {
                if player.current != nil {
                    NowPlayingCard(player: player)
                }

                HStack(spacing: 10) {
                    shortcut("ライブラリ", icon: "music.note.list", action: openLibrary)
                    shortcut("YouTube Music", icon: "play.rectangle", action: openStream)
                }

                if player.library.isEmpty && !player.isLoadingLibrary {
                    ShellCard {
                        Text("端末の曲を追加")
                            .font(.system(size: 16, weight: .bold)).foregroundColor(.white)
                        Text("音楽フォルダを選ぶと、曲をライブラリから開けます。")
                            .font(.system(size: 12)).foregroundColor(Theme.secondaryText)
                            .padding(.vertical, 6)
                        Button("音楽フォルダを選ぶ") { player.requestAddMusic() }
                            .foregroundColor(Theme.accent)
                    }
                }

                if !player.recentTracks.isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        DeckSectionTitle(text: "最近再生した曲")
                        ScrollView(.horizontal, showsIndicators: false) {
                            LazyHStack(alignment: .top, spacing: 12) {
                                ForEach(Array(player.recentTracks.prefix(12))) { track in
                                    Button(action: { player.select(track) }) {
                                        VStack(alignment: .leading, spacing: 6) {
                                            ArtworkView(track: track, size: 104, corner: 8)
                                            Text(track.title)
                                                .font(.system(size: 12, weight: .semibold))
                                                .foregroundColor(.white)
                                                .lineLimit(2)
                                                .frame(height: 34, alignment: .topLeading)
                                            Text(track.artist)
                                                .font(.system(size: 12))
                                                .foregroundColor(Theme.secondaryText)
                                                .lineLimit(1)
                                        }
                                        .frame(width: 104, alignment: .leading)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                }

                VStack(alignment: .leading, spacing: 8) {
                    Button { outputExpanded.toggle() } label: {
                        HStack {
                            Text("オーディオ出力")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundColor(.white)
                            Spacer()
                            if !outputExpanded {
                                Text(player.outputDetail)
                                    .font(.system(size: 11))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1)
                            }
                            Image(systemName: outputExpanded ? "chevron.up" : "chevron.down")
                                .foregroundColor(Theme.accent)
                        }
                        .frame(minHeight: 44)
                    }
                    .buttonStyle(.plain)
                    if outputExpanded { SignalDeckCard(player: player) }
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 6)
            .padding(.bottom, 16)
        }
        .onAppear { player.reloadRecent() }
    }

    private func shortcut(_ title: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: icon).foregroundColor(Theme.accent)
                Text(title)
                    .font(.system(size: 13, weight: .semibold)).foregroundColor(.white)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .background(RoundedRectangle(cornerRadius: 10).fill(Theme.cardElevated))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Signal deck

struct SignalDeckCard: View {
    @ObservedObject var player: PlayerModel

    var body: some View {
        ShellCard {
            if let track = player.current {
                HStack {
                    FieldLabel(text: "SIGNAL PATH")
                    Spacer()
                    Text(player.isPlaying ? "PLAYING" : "PAUSED")
                        .font(.system(size: 10, weight: .bold, design: .monospaced))
                        .tracking(0.8)
                        .foregroundColor(Theme.accent)
                }

                HStack(spacing: 14) {
                    MetricCell(value: track.format, label: "FORMAT")
                    MetricCell(value: track.bitDepthText, label: "BIT DEPTH")
                }
                .padding(.top, 7)

                HStack(spacing: 14) {
                    MetricCell(value: track.sampleRateText, label: "SAMPLE RATE")
                    MetricCell(value: track.bitrateText, label: "BITRATE")
                }
                .padding(.top, 7)

                Rectangle()
                    .fill(Theme.hairline)
                    .frame(height: 1)
                    .padding(.vertical, 9)

                VStack(alignment: .leading, spacing: 2) {
                    Text(player.outputDetail)
                        .font(.system(size: 19, weight: .bold))
                        .foregroundColor(.white)
                    FieldLabel(text: "OUTPUT")
                    HStack(spacing: 8) {
                        Text(player.outputRateText)
                            .font(.system(size: 13, weight: .medium, design: .monospaced))
                            .foregroundColor(Theme.secondaryText)
                        Spacer(minLength: 6)
                        VerdictChip(source: track.sampleRate,
                                    actual: player.outputSampleRate,
                                    processed: player.dspEnabled,
                                    streaming: track.isStreaming)
                    }
                    .padding(.top, 3)
                }

                Rectangle()
                    .fill(Theme.hairline)
                    .frame(height: 1)
                    .padding(.vertical, 9)

                VStack(spacing: 5) {
                    InfoRow(label: "AI RESTORATION", value: player.aiStatusLabel,
                            valueColor: player.aiRestorationStatus == .active ? Theme.warn : .white)
                    InfoRow(label: "EQUALIZER", value: player.eqStatusLabel,
                            valueColor: player.eqApplied ? Theme.warn : .white)
                    InfoRow(label: "出力経路", value: player.activeRouteText)
                    InfoRow(label: "VOLUME", value: "SYSTEM")
                }
            } else {
                HStack {
                    FieldLabel(text: "SIGNAL PATH")
                    Spacer()
                    Text(player.isLoadingLibrary ? "SCANNING" : "NO SOURCE")
                        .font(.system(size: 10, weight: .bold, design: .monospaced))
                        .tracking(0.8)
                        .foregroundColor(Theme.secondaryText)
                }

                Text(player.isLoadingLibrary ? "ライブラリを読み込み中…" : "音源がありません")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.top, 12)

                Text("ライブラリタブの「音楽を追加」から FLAC / WAV / ALAC / AAC / MP3 を取り込めます。")
                    .font(.system(size: 11))
                    .foregroundColor(Theme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 4)

                Rectangle()
                    .fill(Theme.hairline)
                    .frame(height: 1)
                    .padding(.vertical, 9)

                VStack(alignment: .leading, spacing: 2) {
                    Text(player.outputDetail)
                        .font(.system(size: 19, weight: .bold))
                        .foregroundColor(.white)
                    FieldLabel(text: "OUTPUT")
                    Text(player.outputRateText)
                        .font(.system(size: 13, weight: .medium, design: .monospaced))
                        .foregroundColor(Theme.secondaryText)
                        .padding(.top, 3)
                }
            }
        }
    }
}

struct VerdictChip: View {
    let source: Double
    let actual: Double
    let processed: Bool
    var streaming: Bool = false

    private var verdict: PathVerdict {
        // AI or EQ changes samples, so PROCESSED is more specific than the
        // streaming decode path. Without processing, network audio is still
        // never bit-perfect because AVPlayer decodes and mixes it.
        if processed { return .processed }
        if streaming { return .resampled }
        return PathVerdict.evaluate(source: source, actual: actual, processing: false)
    }

    private var color: Color {
        switch verdict {
        case .passthroughCandidate: return Theme.accent
        case .resampled: return Theme.warn
        case .processed: return Color(red: 0.72, green: 0.66, blue: 1.0)
        case .unknown: return Theme.secondaryText
        }
    }

    var body: some View {
        Text(verdict.label)
            .font(.system(size: 9, weight: .heavy, design: .monospaced))
            .tracking(0.6)
            .foregroundColor(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(Capsule().fill(color.opacity(0.12)))
            .overlay(Capsule().stroke(color.opacity(0.45), lineWidth: 1))
    }
}

// MARK: - Now playing card

struct NowPlayingCard: View {
    @ObservedObject var player: PlayerModel

    var body: some View {
        ShellCard {
            if let track = player.current {
                Button(action: { player.showNowPlaying = true }) {
                    HStack(spacing: 12) {
                        ArtworkView(track: track, size: 60, corner: 8)
                        VStack(alignment: .leading, spacing: 4) {
                            FieldLabel(text: "再生中")
                            Text(track.title)
                                .font(.system(size: 18, weight: .bold)).foregroundColor(.white)
                                .lineLimit(2)
                            Text(track.artist)
                                .font(.system(size: 12)).foregroundColor(Theme.secondaryText)
                                .lineLimit(1)
                        }
                        Spacer(minLength: 4)
                        Image(systemName: "chevron.right").foregroundColor(Theme.accent)
                    }
                }
                .buttonStyle(.plain)

                Rectangle()
                    .fill(Theme.hairline)
                    .frame(height: 1)
                    .padding(.vertical, 11)

                HStack(spacing: 0) {
                    Spacer()
                    TransportButton(system: "backward.end.fill", size: 20) {
                        player.previous()
                    }
                    Spacer()
                    PlayPauseCircle(player: player, diameter: 62)
                    Spacer()
                    TransportButton(system: "forward.end.fill", size: 20) {
                        player.next()
                    }
                    Spacer()
                }
            } else {
                FieldLabel(text: "NOW PLAYING")

                Text("—")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(Theme.tertiaryText)
                    .padding(.top, 8)

                Text("再生できる曲がありません")
                    .font(.system(size: 13))
                    .foregroundColor(Theme.secondaryText)
                    .padding(.top, 1)
                    .padding(.bottom, 10)
            }
        }
    }
}

struct TransportButton: View {
    let system: String
    var size: CGFloat = 18
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: system)
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(.white)
                .frame(width: 44, height: 44)
        }
        .buttonStyle(.plain)
    }
}

struct PlayPauseCircle: View {
    @ObservedObject var player: PlayerModel
    var diameter: CGFloat = 66

    var body: some View {
        Button {
            player.togglePlay()
        } label: {
            ZStack {
                Circle()
                    .fill(Theme.accent)
                    .overlay(Circle().stroke(Color.white.opacity(0.55), lineWidth: 1))
                Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                    .font(.system(size: diameter * 0.34, weight: .bold))
                    .foregroundColor(.black)
                    .offset(x: player.isPlaying ? 0.0 : diameter * 0.02)
            }
            .frame(width: diameter, height: diameter)
        }
        .buttonStyle(.plain)
    }
}
