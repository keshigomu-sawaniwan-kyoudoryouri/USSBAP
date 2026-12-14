import SwiftUI

/// "For You" recommendation screen (2-layer):
/// layer 1 builds radio mixes from the local listening history,
/// layer 2 (opt-in) reads the personalized YouTube Music home feed.
/// Generated lists are saved into the normal playlist store, so the tracks
/// then behave like any other imported YouTube track.
struct ForYouView: View {
    @ObservedObject var player: PlayerModel
    var onClose: () -> Void

    private let genreChips = [
        "J-Pop", "Pop", "Lofi", "Hip-Hop", "Rock", "Electronic",
        "Indie", "R&B", "Jazz", "Synthwave", "Metal", "Acoustic",
    ]

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 10) {
                DeckSectionTitle(text: "FOR YOU")
                    .padding(.top, 6)

                HStack {
                    Text("再生履歴からラジオを展開しておすすめを生成します。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                    Spacer()
                    Button(action: onClose) {
                        Text("閉じる")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(Theme.accent)
                    }
                }

                HStack(spacing: 7) {
                    modePill("僕のミックス", mode: "myMix")
                    modePill("この曲のラジオ", mode: "songRadio")
                }
                HStack(spacing: 7) {
                    modePill("新曲開拓", mode: "neverHeard")
                    modePill("おすすめ(アカウント)", mode: "personalized")
                }

                if player.isGeneratingRecommendations {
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
                } else {
                    HStack(spacing: 7) {
                        Text("タグ:")
                            .font(.system(size: 11))
                            .foregroundColor(Theme.tertiaryText)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(genreChips, id: \.self) { chip in
                                    Button(action: { player.generateRecommendations("tag:\(chip)") }) {
                                        Text(chip)
                                            .font(.system(size: 11, weight: .semibold))
                                            .foregroundColor(.white)
                                            .padding(.horizontal, 9)
                                            .padding(.vertical, 5)
                                            .background(
                                                Capsule().fill(player.recommendMode == "tag:\(chip)" ? Theme.accent : Theme.cardElevated)
                                            )
                                    }
                                }
                            }
                        }
                    }
                    .padding(.vertical, 2)
                }

                if let error = player.recommendError {
                    Text(error)
                        .font(.system(size: 11))
                        .foregroundColor(Theme.alert)
                        .fixedSize(horizontal: false, vertical: true)
                }

                if !player.recommendResults.isEmpty {
                    Text("\(player.recommendResults.count) 曲 — プレイリストに保存済み")
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                        .padding(.top, 2)

                    ForEach(player.recommendResults) { video in
                        recommendCard(video)
                    }
                } else if !player.isGeneratingRecommendations,
                          player.recommendError == nil {
                    Text("モードを選んで生成を開始してください。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.tertiaryText)
                        .padding(.top, 6)
                }
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 10)
        }
    }

    private func modePill(_ title: String, mode: String) -> some View {
        // ZStack composition: SkipUI's Compose backend does not render
        // shapes attached via .background() on a Text; filled shapes inside
        // a ZStack do (same workaround as HomeView.sourcePill).
        Button(action: { player.generateRecommendations(mode) }) {
            ZStack {
                Capsule().fill(player.recommendMode == mode ? Theme.accent : Theme.cardElevated)
                Text(title)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(player.recommendMode == mode ? Color.black : .white)
            }
            .frame(height: 38)
            .frame(maxWidth: .infinity)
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
