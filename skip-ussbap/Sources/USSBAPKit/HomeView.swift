import SwiftUI

struct HomeView: View {
    @ObservedObject var player: PlayerModel
    var openLibrary: () -> Void
    var openStream: () -> Void

    private var isStreaming: Bool {
        player.current?.isStreaming == true
    }

    @State private var showForYou = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 8) {
                DeckSectionTitle(text: "SIGNAL // DECK")
                SignalDeckCard(player: player)

                NowPlayingCard(player: player)

                DeckSectionTitle(text: "SOURCE")
                    .padding(.top, 0)

                HStack(spacing: 10) {
                    sourcePill(title: "STREAM", active: isStreaming) {
                        openStream()
                    }
                    sourcePill(title: "LIBRARY", active: !isStreaming) {
                        openLibrary()
                    }
                }

                Text("STREAM は検索タブの YouTube、LIBRARY はローカルの音源を開きます。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .fixedSize(horizontal: false, vertical: true)

                sourcePill(title: "FOR YOU", active: true) {
                    showForYou = true
                }

                Text("再生履歴からおすすめプレイリストを生成します。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, 14)
            .padding(.top, 0)
            .padding(.bottom, 10)
            .fixedSize(horizontal: false, vertical: true)
        }
        .sheet(isPresented: $showForYou) {
            ForYouView(player: player, onClose: { showForYou = false })
        }
    }

    private func sourcePill(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        // ZStack composition: Text.frame(...).background(Capsule) does not
        // render the capsule in SkipUI's Compose backend, while shapes filled
        // inside a ZStack do.
        ZStack {
            Capsule().fill(Theme.accent.opacity(active ? 1.0 : 0.55))
            Text(title)
                .font(.system(size: 15, weight: .bold))
                .foregroundColor(Color.black.opacity(active ? 0.92 : 0.55))
        }
        .frame(height: 46)
        .frame(maxWidth: .infinity)
        .onTapGesture { _ in action() }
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
                    Text(player.outputTitle)
                        .font(.system(size: 24, weight: .bold))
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
                    InfoRow(label: "AUDIO ENGINE",
                            value: player.usesPlayerItemPlayback ? "AVPLAYER" : (player.eqApplied ? "EQ" : "DIRECT"))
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
                    Text(player.outputTitle)
                        .font(.system(size: 24, weight: .bold))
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
                FieldLabel(text: "NOW PLAYING")

                Text(track.title)
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(.white)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .padding(.top, 8)

                Text(track.artist)
                    .font(.system(size: 15))
                    .foregroundColor(Theme.secondaryText)
                    .lineLimit(1)
                    .padding(.top, 1)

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
