import SwiftUI

struct SearchView: View {
    @ObservedObject var player: PlayerModel
    @Binding var mode: SearchMode

    @State private var localQuery = ""
    @State private var youtubeQuery = ""
    @State private var recentQueries: [String] = (UserDefaults.standard.string(forKey: "recentYouTubeSearches") ?? "").split(separator: "\n").map { String($0) }
    @State private var queueVideo: YouTubeVideo?
    @State private var showVideoActions = false
    @State private var showVideoPlaylists = false
    @State private var catalogFilter: CatalogFilter = .all
    @State private var catalogPreview: AccountMix?

    enum CatalogFilter: String, CaseIterable, Identifiable {
        case all, song, album, playlist, video
        var id: String { rawValue }
        var title: String {
            switch self {
            case .all: return "すべて"
            case .song: return "曲"
            case .album: return "アルバム"
            case .playlist: return "リスト"
            case .video: return "動画"
            }
        }
    }
    @State private var savedIDs: Set<String> = []
    @State private var ytMode: YouTubeSearchMode = .normal
    @State private var showForYou = false
    @State private var showYouTubeSearch = false
    @State private var showMusicMenu = false
    @State private var musicPage: MusicPage = .home
    @FocusState private var searchFocused: Bool

    enum MusicPage {
        case home
        case liked
        case playlists
    }

    enum SearchMode: String, CaseIterable, Identifiable {
        case local = "ライブラリ"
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
        (mode == .local ? localQuery : youtubeQuery).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var results: [Track] {
        guard !trimmed.isEmpty else {
            return Array(player.library.prefix(3))
        }
        return player.library.filter { $0.searchText.contains(trimmed.lowercased()) }
    }

    var body: some View {
        if showForYou {
            ForYouView(player: player, onClose: { showForYou = false })
        } else {
            searchContent
        }
    }

    private var searchContent: some View {
        VStack(spacing: 0) {
            Picker("検索の種類", selection: $mode) {
                ForEach(SearchMode.allCases) { item in
                    Text(item.rawValue).tag(item)
                }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, 14)
            .padding(.vertical, 8)

            if mode == .youtube {
                youtubeToolbar
                if showYouTubeSearch {
                    VStack(spacing: 8) {
                        ytModePicker
                        searchField
                        if ytMode == .normal {
                            Picker("検索結果の種類", selection: $catalogFilter) {
                                ForEach(CatalogFilter.allCases) { filter in
                                    Text(filter.title).tag(filter)
                                }
                            }
                            .pickerStyle(.segmented)
                            .onChange(of: catalogFilter) { _ in
                                if !trimmed.isEmpty { runSearch() }
                            }
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.bottom, 8)
                }
            }

            if mode == .youtube && !showYouTubeSearch {
                ForYouView(player: player, onClose: { showForYou = true }, musicPage: musicPage)
            } else {
                ScrollView(showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 14) {
                        if mode == .local {
                            searchField
                            Button("FOR YOU") { showForYou = true }
                                .foregroundColor(Theme.accent)
                            localSection
                        } else {
                            if trimmed.isEmpty { recentSearches }
                            youtubeSection
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.top, 4)
                    .padding(.bottom, 18)
                }
                .id(mode.rawValue)
            }
        }
        .confirmationDialog("曲の操作", isPresented: $showVideoActions) {
            if let video = queueVideo {
                Button("次に再生") { player.queueYouTube(video, next: true) }
                Button("キューの最後に追加") { player.queueYouTube(video, next: false) }
                Button("プレイリストに追加") {
                    player.reloadPlaylists()
                    showVideoPlaylists = true
                }
                Button("ダウンロード") { player.downloadYouTube(video, autoplay: false) }
            }
        }
        .sheet(isPresented: $showVideoPlaylists) {
            VStack(alignment: .leading, spacing: 12) {
                DeckSectionTitle(text: "プレイリストに追加")
                if player.playlists.isEmpty {
                    Text("プレイリストがありません").foregroundColor(Theme.secondaryText)
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 12) {
                            ForEach(player.playlists) { playlist in
                                Button(playlist.name) {
                                    if let video = queueVideo {
                                        player.saveYouTubeToPlaylist(video, playlist: playlist)
                                    }
                                    showVideoPlaylists = false
                                }
                                .foregroundColor(.white)
                            }
                        }
                    }
                }
                Button("閉じる") { showVideoPlaylists = false }
                    .foregroundColor(Theme.accent)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.background)
        }
    }

    private var youtubeToolbar: some View {
        HStack(spacing: 12) {
            Button(action: { showMusicMenu = true }) {
                toolbarIcon("line.3.horizontal")
            }
            .buttonStyle(.plain)
            .accessibilityLabel("YouTube Musicメニュー")
            .confirmationDialog("YouTube Music", isPresented: $showMusicMenu) {
                Button("ホームフィード") { openMusicPage(.home) }
                Button("高く評価した音楽") { openMusicPage(.liked) }
                Button("プレイリスト") { openMusicPage(.playlists) }
                Button("YouTubeアカウント") { player.requestYouTubeLogin() }
            }

            Text(showYouTubeSearch ? "YouTube検索" : "YouTube Music")
                .font(.headline)
                .foregroundColor(.white)
            Spacer()
            Button(action: {
                showYouTubeSearch.toggle()
                searchFocused = showYouTubeSearch
            }) {
                toolbarIcon(showYouTubeSearch ? "xmark" : "magnifyingglass")
            }
            .buttonStyle(.plain)
            .accessibilityLabel(showYouTubeSearch ? "検索を閉じる" : "YouTubeを検索")
        }
        .padding(.horizontal, 14)
        .padding(.bottom, 8)
    }

    private func toolbarIcon(_ name: String) -> some View {
        Image(systemName: name)
            .font(.system(size: 17, weight: .semibold))
            .foregroundColor(Theme.accent)
            .frame(width: 44, height: 44)
            .background(Circle().fill(Theme.cardElevated))
    }

    private func openMusicPage(_ page: MusicPage) {
        searchFocused = false
        showYouTubeSearch = false
        musicPage = page
    }

    // MARK: Search field

    private var searchField: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 17, weight: .medium))
                .foregroundColor(Theme.accent)

            TextField(mode == .local ? "曲名・アーティスト名"
                      : (ytMode == .presenting ? "アーティスト名（Presentingを検索）" : "YouTube で検索"),
                      text: mode == .local ? $localQuery : $youtubeQuery)
                .focused($searchFocused)
                .font(.system(size: 15))
                .foregroundColor(.white)
                .tint(Theme.accent)
                .textInputAutocapitalization(TextInputAutocapitalization.never)
                .submitLabel(SubmitLabel.search)
                .onSubmit { runSearch() }

            if mode == .youtube {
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
                .disabled(trimmed.isEmpty)
            }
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
        guard mode == .youtube, !trimmed.isEmpty else { return }
        searchFocused = false
        recentQueries = Array(([trimmed] + recentQueries.filter { $0 != trimmed }).prefix(12))
        UserDefaults.standard.set(recentQueries.joined(separator: "\n"), forKey: "recentYouTubeSearches")
        if ytMode == .normal && catalogFilter != .video {
            player.searchCatalog(trimmed, kind: catalogFilter.rawValue)
            return
        }
        switch ytMode {
        case .normal, .artist:
            player.searchYouTube(trimmed, mode: ytMode.bridgeMode)
        case .presenting:
            player.searchYouTubePlaylists(trimmed)
        }
    }

    private var recentSearches: some View {
        VStack(alignment: .leading, spacing: 8) {
            if !recentQueries.isEmpty {
                DeckSectionTitle(text: "最近の検索")
            }
            ForEach(recentQueries, id: \.self) { term in
                HStack {
                    Button(term) {
                        youtubeQuery = term
                        runSearch()
                    }
                    .foregroundColor(.white)
                    Spacer()
                    Button(action: {
                        recentQueries.removeAll { $0 == term }
                        UserDefaults.standard.set(recentQueries.joined(separator: "\n"), forKey: "recentYouTubeSearches")
                    }) {
                        Image(systemName: "xmark").foregroundColor(Theme.secondaryText)
                    }
                    .accessibilityLabel("\(term) を履歴から削除")
                }
            }
        }
    }

    // MARK: YouTube search mode

    private var ytModePicker: some View {
        Picker("YouTubeの検索方法", selection: $ytMode) {
            ForEach(YouTubeSearchMode.allCases) { item in
                Text(item.rawValue).tag(item)
            }
        }
        .pickerStyle(.segmented)
    }

    // MARK: Local results

    private var localSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Text(trimmed.isEmpty ? "ライブラリの曲" : "検索結果")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(Theme.accent)
                Spacer()
                Text("\(results.count) 曲")
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)
            }
            .padding(.top, 2)

            ForEach(results) { track in
                resultCard(track, results: results)
            }

            if results.isEmpty {
                emptyState
            }
        }
    }

    // MARK: YouTube results

    private var youtubeSection: some View {
        if ytMode == .normal && catalogFilter != .video {
            catalogSection
        } else if ytMode == .presenting {
            presentingSection
        } else {
            youtubeVideoSection
        }
    }

    private var catalogSection: some View {
        LazyVStack(alignment: .leading, spacing: 12) {
            if trimmed == player.catalogQuery && catalogFilter.rawValue == player.catalogKind {
                if player.catalogLoading {
                    ProgressView("検索中…")
                } else if let error = player.catalogError {
                    Text(error).foregroundColor(Theme.alert)
                } else if player.catalogResults.isEmpty {
                    Text("該当する結果がありません").foregroundColor(Theme.secondaryText)
                } else {
                    ForEach(player.catalogResults) { item in
                        if item.id.hasPrefix("video:") {
                            youtubeCard(YouTubeVideo(
                                id: String(item.id.dropFirst(6)), title: item.title,
                                channel: item.subtitle, duration: 0, thumbnailURL: item.thumbnailURL
                            ))
                        } else {
                            Button(action: {
                                catalogPreview = item
                                player.loadAccountMixPreview(item, requireLogin: false)
                            }) {
                                ShellCard {
                                    Text(item.title).foregroundColor(.white)
                                    Text(item.subtitle).foregroundColor(Theme.secondaryText)
                                }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
        .sheet(item: $catalogPreview) { item in
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    DeckSectionTitle(text: item.title)
                    Button("閉じる") { catalogPreview = nil }.foregroundColor(Theme.accent)
                }
                if player.accountPreviewLoading {
                    ProgressView("曲を読み込み中…")
                } else if let error = player.accountPreviewError {
                    Text(error).foregroundColor(Theme.alert)
                    Button("再読み込み") { player.loadAccountMixPreview(item, requireLogin: false) }
                } else {
                    Button("すべて再生") { player.playAccountPreview(startingAt: 0) }
                        .foregroundColor(Theme.accent)
                    if !player.accountPreview.isEmpty {
                        Button("プレイリストに保存") {
                            player.confirmPlaylistImport(PlaylistImportRequest(
                                sourceID: "catalog:" + item.id, title: item.title, videos: player.accountPreview
                            ), download: false)
                        }
                        .foregroundColor(Theme.accent)
                    }
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 12) {
                            ForEach(Array(player.accountPreview.enumerated()), id: \.offset) { index, track in
                                YouTubeCollectionTrackRow(video: track, player: player) {
                                    player.playAccountPreview(startingAt: index)
                                }
                            }
                        }
                    }
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.background)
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
                    Button(action: {
                        queueVideo = video
                        showVideoActions = true
                    }) {
                        Image(systemName: "ellipsis")
                            .frame(width: 44, height: 44)
                            .foregroundColor(Theme.accent)
                    }
                    .accessibilityLabel("曲の操作")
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
