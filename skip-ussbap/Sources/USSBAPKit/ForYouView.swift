import SwiftUI

/// "For You" recommendation screen (2-layer):
/// layer 1 builds radio mixes from the local listening history,
/// layer 2 (opt-in) reads the personalized YouTube Music home feed.
/// Results stay in memory only; saving into the playlist store is an
/// explicit user action.
///
/// Performance notes:
/// - results render inside a LazyVStack so off-screen cards are never built
/// - the view is shown inline in the Search tab (no sheet/modal stack)
struct ForYouView: View {
    @ObservedObject var player: PlayerModel
    var onClose: () -> Void

    @State private var showModeDialog = false

    private let genreChips = [
        "J-Pop", "Pop", "Lofi", "Hip-Hop", "Rock", "Electronic",
        "Indie", "R&B", "Jazz", "Synthwave", "Metal", "Acoustic",
    ]

    /// Human label for the stored mode string ("myMix" / "tag:Pop" / ...).
    private func modeLabel(_ mode: String) -> String {
        switch mode {
        case "myMix": return "My Mix"
        case "songRadio": return "この曲のラジオ"
        case "neverHeard": return "まだ知らない曲"
        case "personalized": return "YTMusicからのおすすめ"
        default:
            if mode.hasPrefix("tag:") {
                return "タグ: \(mode.dropFirst(4))"
            }
            return mode
        }
    }

    var body: some View {
        // Plain VStack for the chrome (a dozen light elements). The result
        // cards below stay in their own LazyVStack - nesting one lazy
        // container inside another renders nothing on the Compose backend.
        VStack(alignment: .leading, spacing: 10) {
            // Header: back button on the left (same pattern as the library
            // drill-down), reload on the right.
            HStack(spacing: 10) {
                Button(action: onClose) {
                    HStack(spacing: 5) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 14, weight: .bold))
                        Text("検索")
                            .font(.system(size: 13, weight: .semibold))
                            .lineLimit(1)
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(
                        Capsule().fill(Theme.cardElevated)
                    )
                    .overlay(
                        Capsule().stroke(Theme.stroke, lineWidth: 1)
                    )
                }
                .buttonStyle(.plain)

                Text("FOR YOU")
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .tracking(1.4)
                    .foregroundColor(Theme.accent)

                Spacer(minLength: 0)

                Button(action: { player.generateRecommendations(player.recommendMode) }) {
                    Image(systemName: "arrow.clockwise.circle")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 7)
                        .background(
                            Capsule().fill(Theme.cardElevated)
                        )
                        .overlay(
                            Capsule().stroke(Theme.stroke, lineWidth: 1)
                        )
                }
                .buttonStyle(.plain)
                .disabled(player.isGeneratingRecommendations)
            }
            .padding(.top, 6)

            // Single entry point: the button opens an action-style dialog
            // with all four generation modes.
            Button(action: { showModeDialog = true }) {
                ZStack {
                    Capsule().fill(player.isGeneratingRecommendations ? Theme.cardElevated : Theme.accent)
                    HStack(spacing: 6) {
                        Text(player.isGeneratingRecommendations ? "生成中…" : "生成モード: \(modeLabel(player.recommendMode))")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(player.isGeneratingRecommendations ? Color.white : Color.black)
                        if !player.isGeneratingRecommendations {
                            Image(systemName: "chevron.down")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(Color.black)
                        }
                    }
                }
                .frame(height: 40)
                .frame(maxWidth: .infinity)
            }
            .buttonStyle(.plain)
            .disabled(player.isGeneratingRecommendations)
            .confirmationDialog("生成モードを選択", isPresented: $showModeDialog) {
                Button("My Mix") { player.generateRecommendations("myMix") }
                Button("この曲のラジオ") { player.generateRecommendations("songRadio") }
                Button("まだ知らない曲") { player.generateRecommendations("neverHeard") }
                Button("YTMusicからのおすすめ") { player.generateRecommendations("personalized") }
                Button("キャンセル", role: .cancel) {}
            }

            if player.isGeneratingRecommendations {
                generationProgress
            } else {
                tagChipRow
            }

            if !player.recommendUseAccount {
                VStack(alignment: .leading, spacing: 5) {
                    Text("YouTubeにログインすると、「YTMusicからのおすすめ」でGoogleのフィードから生成できるようになります。")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                    Button(action: { player.requestYouTubeLogin() }) {
                        Text("YouTubeにログイン")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(Theme.accent)
                    }
                }
                .padding(.top, 2)
            }

            if let error = player.recommendError {
                Text(error)
                    .font(.system(size: 11))
                    .foregroundColor(Theme.alert)
                    .fixedSize(horizontal: false, vertical: true)
            }

            if !player.recommendResults.isEmpty {
                HStack {
                    Text("\(player.recommendResults.count) 曲")
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                    Spacer()
                    compactButton("プレイリストに保存", prominent: true) {
                        player.saveRecommendationPlaylist()
                    }
                    .frame(maxWidth: 160)
                }
                .padding(.top, 4)

                // LazyVStack: only visible cards are composed. A plain
                // VStack here composed all 40 cards at once and made the
                // screen unusably heavy.
                LazyVStack(alignment: .leading, spacing: 8) {
                    ForEach(player.recommendResults) { video in
                        recommendCard(video)
                    }
                }
            } else if !player.isGeneratingRecommendations,
                      player.recommendError == nil {
                Text("生成モードを選んでください。")
                    .font(.system(size: 11))
                    .foregroundColor(Theme.tertiaryText)
                    .padding(.top, 6)
            }
        }
        .padding(.horizontal, 14)
        .padding(.bottom, 10)
    }

    private var generationProgress: some View {
        ShellCard(padding: 12) {
            HStack(spacing: 8) {
                ProgressView()
                    .tint(Theme.accent)
                Text(player.recommendProgress ?? "生成中…")
                    .font(.system(size: 11))
                    .foregroundColor(Theme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer()
                Button(action: { player.cancelRecommendation() }) {
                    Text("中断")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(Theme.alert)
                }
            }
        }
    }

    private var tagChipRow: some View {
        HStack(spacing: 7) {
            Text("タグ:")
                .font(.system(size: 11))
                .foregroundColor(Theme.tertiaryText)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(genreChips, id: \.self) { chip in
                        Button(action: { player.generateRecommendations("tag:\(chip)") }) {
                            ZStack {
                                Capsule().fill(player.recommendMode == "tag:\(chip)" ? Theme.accent : Theme.cardElevated)
                                Text(chip)
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundColor(player.recommendMode == "tag:\(chip)" ? Color.black : .white)
                            }
                            .frame(height: 26)
                        }
                        .padding(.horizontal, 2)
                    }
                }
            }
            .frame(height: 30)
        }
    }

    private func recommendCard(_ video: YouTubeVideo) -> some View {
        ShellCard(padding: 12) {
            HStack(alignment: .top, spacing: 11) {
                thumbnail(video)

                VStack(alignment: .leading, spacing: 4) {
                    Text(video.title)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .lineLimit(2)

                    Text("\(video.channel) · \(video.durationText)")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)

                    Text("YOUTUBE")
                        .font(.system(size: 9, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                }

                Spacer(minLength: 0)
            }

            if let progress = player.downloadProgress[video.id] {
                ProgressView(value: progress)
                    .tint(Theme.accent)
                    .padding(.top, 10)
            } else {
                if let error = player.downloadErrors[video.id] {
                    Text(error)
                        .font(.system(size: 10))
                        .foregroundColor(Theme.alert)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 8)
                }

                HStack(spacing: 7) {
                    compactButton("再生", prominent: true) {
                        player.streamYouTube(video)
                    }
                    compactButton("ダウンロード") {
                        player.downloadYouTube(video, autoplay: false)
                    }
                }
                .padding(.top, 11)
            }
        }
    }

    private func thumbnail(_ video: YouTubeVideo) -> some View {
        Group {
            if let text = video.thumbnailURL, let url = URL(string: text) {
                AsyncImage(url: url, scale: 1.0, content: { image in
                    image.resizable().aspectRatio(contentMode: ContentMode.fill)
                }, placeholder: {
                    Rectangle().fill(Theme.cardElevated)
                })
            } else {
                Rectangle().fill(Theme.cardElevated)
            }
        }
        .frame(width: 108, height: 60)
        .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
    }

    private func compactButton(_ title: String, prominent: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            ZStack {
                Capsule().fill(prominent ? Theme.accent : Theme.cardElevated)
                Text(title)
                    .font(.system(size: 12, weight: .bold))
                    .foregroundColor(prominent ? Color.black : .white)
            }
            .frame(height: 34)
            .frame(maxWidth: .infinity)
        }
    }
}
