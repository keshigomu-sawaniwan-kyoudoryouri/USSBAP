import SwiftUI

struct SearchView: View {
    @ObservedObject var player: PlayerModel
    @Binding var mode: SearchMode

    @State private var query = ""
    @State private var savedIDs: Set<String> = []
    @State private var ytMode: YouTubeSearchMode = .normal
    @State private var showForYou = false

    enum SearchMode: String, CaseIterable, Identifiable {
        case local = "ローカル"
        case youtube = "YouTube"

        var id: String { rawValue }
    }

    enum YouTubeSearchMode: String, CaseIterable, Identifiable {
        case normal = "通常"
        case artist = "アーティスト名"
        case presenting = "Presenting"

        var id: String { rawValue }

        var bridgeMode: String {
            switch self {
            case .normal: return "normal"
            case .artist: return "artist"
            case .presenting: return "presenting"
            }
        }
    }

    private var trimmed: String {
        query.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var results: [Track] {
        guard !trimmed.isEmpty else {
            return Array(player.library.prefix(3))
        }
        return player.library.filter { $0.searchText.contains(trimmed.lowercased()) }
    }

    var body: some View {
        if showForYou {
            ScrollView(showsIndicators: false) {
                ForYouView(player: player, onClose: { showForYou = false })
            }
        } else {
            searchContent
        }
    }

    private var searchContent: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                DeckSectionTitle(text: "SEARCH")
                Text(mode == .local
                     ? "ローカル音源から曲名・アーティスト名で検索"
                     : "YouTube を検索し、そのままストリーミング再生できます。保存は各曲のダウンロードから")
                    .font(.system(size: 11))
                    .foregroundColor(Theme.secondaryText)

                HStack(spacing: 7) {
                    Button(action: { showForYou = true }) {
                        ZStack {
                            Capsule().fill(Theme.cardElevated)
                            Text("FOR YOU — おすすめを生成")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundColor(.white)
                        }
                        .frame(height: 36)
                        .frame(maxWidth: .infinity)
                    }
                }

                modePicker
                if mode == .youtube {
                    ytModePicker
                }
                searchField

                if mode == .local {
                    localSection
                } else {
                    youtubeSection
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 18)
        }
    }

    // MARK: Mode

    private var modePicker: some View {
        HStack(spacing: 8) {
            ForEach(SearchMode.allCases) { item in
                Button {
                    mode = item
                } label: {
                    ZStack {
                        Capsule().fill(mode == item ? Theme.accent : Theme.cardElevated)
                        Text(item.rawValue)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(mode == item ? Color.black.opacity(0.9) : Color.white)
                            .padding(.horizontal, 8)
                    }
                    .frame(height: 30)
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.plain)
            }
        }
    }

    // MARK: Search field

    private var searchField: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 17, weight: .medium))
                .foregroundColor(Theme.accent)

            TextField(mode == .local ? "曲名・アーティスト名"
                      : (ytMode == .presenting ? "アーティスト名（Presentingを検索）" : "YouTube で検索"),
                      text: $query)
                .font(.system(size: 15))
                .foregroundColor(.white)
                .tint(Theme.accent)
                .textInputAutocapitalization(TextInputAutocapitalization.never)
                .submitLabel(SubmitLabel.search)
                .onSubmit { runSearch() }

            Button(action: runSearch) {
                ZStack {
                    Capsule().fill(Theme.accent)
                    Text("検索")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(Color.black.opacity(0.9))
                        .padding(.horizontal, 18)
                }
                .frame(height: 34)
            }
            .buttonStyle(.plain)
        }
        .padding(.leading, 14)
        .padding(.trailing, 6)
        .frame(height: 50)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(Theme.card)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .stroke(Theme.stroke, lineWidth: 1)
        )
    }

    private func runSearch() {
        if mode == .youtube {
            switch ytMode {
            case .normal:
                player.searchYouTube(trimmed, mode: "normal")
            case .artist:
                player.searchYouTube(trimmed, mode: "artist")
            case .presenting:
                player.searchYouTubePlaylists(trimmed)
            }
        }
    }

    // MARK: YouTube search mode

    private var ytModePicker: some View {
        HStack(spacing: 8) {
            ForEach(YouTubeSearchMode.allCases) { item in
                Button {
                    ytMode = item
                } label: {
                    ZStack {
                        Capsule().fill(ytMode == item ? Theme.accent : Theme.cardElevated)
                        Text(item.rawValue)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(ytMode == item ? Color.black.opacity(0.9) : Color.white)
                            .padding(.horizontal, 8)
                    }
                    .frame(height: 28)
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.plain)
            }
        }
    }

    // MARK: Local results

    private var localSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            youtubeNotice

            HStack(alignment: .firstTextBaseline) {
                Text(trimmed.isEmpty ? "あなたへのおすすめ" : "検索結果")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(Theme.accent)
                Spacer()
                Text("\(results.count) 曲")
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)
            }
            .padding(.top, 2)

            if trimmed.isEmpty {
                Text("検索・再生・保存の傾向から選択")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .padding(.top, -8)
            }

            ForEach(results) { track in
                resultCard(track, results: results)
            }

            if results.isEmpty {
                emptyState
            }
        }
    }

    private var youtubeNotice: some View {
        ShellCard(padding: 12) {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: "play.rectangle.fill")
                    .font(.system(size: 20))
                    .foregroundColor(Theme.alert)
                    .padding(.top, 1)

                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text("YOUTUBE SEARCH")
                            .font(.system(size: 11, weight: .bold, design: .monospaced))
                            .tracking(0.8)
                            .foregroundColor(.white)
                        Text("BETA")
                            .font(.system(size: 8, weight: .heavy, design: .monospaced))
                            .foregroundColor(Theme.alert)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 2)
                            .overlay(Capsule().stroke(Theme.alert.opacity(0.5), lineWidth: 1))
                    }
                    Text("上のタブを YouTube に切り替えると、動画を検索してそのまま再生できます。ダウンロードは各曲の「ダウンロード」から。非公式の経路なので、予告なく使えなくなることがあります。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }

    // MARK: YouTube results

    private var youtubeSection: some View {
        if ytMode == .presenting {
            presentingSection
        } else {
            youtubeVideoSection
        }
    }

    private var presentingSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Text(player.isSearchingYouTubePlaylists ? "検索中…" : "Presenting プレイリスト")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(Theme.accent)
                Spacer()
                Text("\(player.youtubePlaylists.count) 件")
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)
            }
            .padding(.top, 2)

            if let error = player.youtubePlaylistError {
                Text(error)
                    .font(.system(size: 11))
                    .foregroundColor(Theme.alert)
            }

            ForEach(player.youtubePlaylists) { playlist in
                presentingCard(playlist)
            }

            if player.youtubePlaylists.isEmpty,
               !player.isSearchingYouTubePlaylists,
               player.youtubePlaylistError == nil {
                VStack(spacing: 6) {
                    Text("Presenting プレイリストを検索")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                    Text("アーティスト名を入れて検索すると、YouTube Music の『Presenting ○○』プレイリストが見つかります。見つかったプレイリストは『追加』でライブラリに取り込めます。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 40)
            }
        }
    }

    private func presentingCard(_ playlist: YouTubePlaylist) -> some View {
        ShellCard(padding: 12) {
            HStack(alignment: .top, spacing: 11) {
                if let text = playlist.thumbnailURL, let url = URL(string: text) {
                    AsyncImage(url: url, scale: 1.0, content: { image in
                        image.resizable().aspectRatio(contentMode: ContentMode.fill)
                    }, placeholder: {
                        Rectangle().fill(Theme.cardElevated)
                    })
                    .frame(width: 74, height: 74)
                    .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
                } else {
                    Rectangle().fill(Theme.cardElevated)
                        .frame(width: 74, height: 74)
                        .clipShape(RoundedRectangle(cornerRadius: 4, style: .continuous))
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(playlist.title)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .lineLimit(2)

                    if !playlist.subtitle.isEmpty {
                        Text(playlist.subtitle)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                    }

                    Text("PLAYLIST")
                        .font(.system(size: 9, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                }

                Spacer(minLength: 0)
            }

            HStack(spacing: 7) {
                compactButton("追加", prominent: true) {
                    player.importYouTubePlaylist(playlist)
                }
            }
            .padding(.top, 11)
        }
    }

    private var youtubeVideoSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Text(player.isSearchingYouTube ? "検索中…" : "YouTube の検索結果")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(Theme.accent)
                Spacer()
                Text("\(player.youtubeResults.count) 件")
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)
            }
            .padding(.top, 2)

            if let error = player.youtubeSearchError {
                Text(error)
                    .font(.system(size: 11))
                    .foregroundColor(Theme.alert)
            }

            ForEach(player.youtubeResults) { video in
                youtubeCard(video)
            }

            if player.youtubeResults.isEmpty,
               !player.isSearchingYouTube,
               player.youtubeSearchError == nil {
                VStack(spacing: 6) {
                    Text("YouTube で検索")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                    Text("曲名やアーティスト名を入れて検索してください。再生はストリーミングで、保存したい曲だけダウンロードします。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 40)
            }
        }
    }

    private func youtubeCard(_ video: YouTubeVideo) -> some View {
        ShellCard(padding: 12) {
            HStack(alignment: .top, spacing: 11) {
                youtubeThumbnail(video)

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
                Text("取得中… \(Int(progress * 100))%")
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.secondaryText)
                    .padding(.top, 4)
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

    private func youtubeThumbnail(_ video: YouTubeVideo) -> some View {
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

    // MARK: Local result card

    private func resultCard(_ track: Track, results: [Track]) -> some View {
        ShellCard(padding: 12) {
            HStack(alignment: .top, spacing: 11) {
                ArtworkView(track: track, size: 74, corner: 2)

                VStack(alignment: .leading, spacing: 4) {
                    Text(track.title)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .lineLimit(2)

                    Text("\(track.artist) · \(track.durationText)")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)

                    Text(track.formatLine)
                        .font(.system(size: 9, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }

                Spacer(minLength: 0)
            }

            HStack(spacing: 7) {
                compactButton("再生", prominent: true) {
                    player.select(track, context: results)
                }
                compactButton("次") {
                    player.playNext(track)
                }
                compactButton("キュー") {
                    player.enqueue(track)
                }
                compactButton(savedIDs.contains(track.id) ? "保存済" : "保存") {
                    if savedIDs.contains(track.id) {
                        savedIDs.remove(track.id)
                    } else {
                        savedIDs.insert(track.id)
                    }
                }
            }
            .padding(.top, 11)
        }
    }

    private func compactButton(_ title: String, prominent: Bool = false, action: @escaping () -> Void) -> some View {
        // ZStack composition: Text.frame(...).background(Capsule) does not
        // render the capsule in SkipUI's Compose backend, while shapes filled
        // inside a ZStack do.
        Button(action: action) {
            ZStack {
                Capsule().fill(Theme.accent.opacity(prominent ? 1.0 : 0.72))
                Text(title)
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(Color.black.opacity(0.9))
            }
            .frame(height: 30)
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.plain)
    }

    private var emptyState: some View {
        VStack(spacing: 6) {
            Text(player.library.isEmpty ? "音源がありません" : "見つかりません")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(.white)
            Text(player.library.isEmpty
                 ? "ライブラリタブの「音楽を追加」から取り込んでください"
                 : "曲名かアーティスト名を変えて試してください")
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 40)
    }
}
