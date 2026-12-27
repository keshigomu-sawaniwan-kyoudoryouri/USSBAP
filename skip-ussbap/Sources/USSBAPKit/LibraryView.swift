import SwiftUI

// MARK: - Scope

enum LibraryScope: Identifiable, Hashable {
    case local
    case downloads
    case recent

    var id: String {
        switch self {
        case .local: return "local"
        case .downloads: return "downloads"
        case .recent: return "recent"
        }
    }

    var title: String {
        switch self {
        case .local: return "ローカル"
        case .downloads: return "ダウンロード"
        case .recent: return "最近再生"
        }
    }
}

// MARK: - Library

struct LibraryView: View {
    @ObservedObject var player: PlayerModel
    @State private var scope: LibraryScope?
    @State private var showTiles = UserDefaults.standard.bool(forKey: "libraryShowTiles")

    /// Everything that is not a downloaded YouTube track lives in the single
    /// local list.
    private var localTracks: [Track] { player.library.filter { !$0.isDownloaded } }
    private var downloadedTracks: [Track] { player.library.filter({ $0.isDownloaded }) }

    private func tracks(for scope: LibraryScope) -> [Track] {
        switch scope {
        case .local: return localTracks
        case .downloads: return downloadedTracks
        case .recent: return player.recentTracks
        }
    }

    var body: some View {
        Group {
            if let scope {
                LibraryDetailView(
                    player: player,
                    scope: scope,
                    tracks: tracks(for: scope),
                    showTiles: $showTiles,
                    onBack: { self.scope = nil }
                )
                .id(scope)
            } else {
                libraryHome
            }
        }
        .alert("音楽ライブラリ", isPresented: Binding(
            get: { player.importMessage != nil },
            set: { if !$0 { player.importMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(player.importMessage ?? "")
        }
    }

    private var libraryHome: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 12) {
                if player.library.isEmpty {
                    emptyLibraryCard
                } else {
                    HStack {
                        Spacer()
                        Button(showTiles ? "リスト表示" : "タイル表示") {
                            showTiles.toggle()
                            UserDefaults.standard.set(showTiles, forKey: "libraryShowTiles")
                        }
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(Theme.accent)
                        .frame(height: 44)
                    }
                    if showTiles {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 138), spacing: 12)], spacing: 12) {
                            folderTile("ローカル", icon: "music.note.list", count: localTracks.count) { scope = .local }
                            folderTile("ダウンロード", icon: "arrow.down.circle", count: downloadedTracks.count) { scope = .downloads }
                            if !player.recentTracks.isEmpty {
                                folderTile("最近再生", icon: "clock.arrow.circlepath", count: player.recentTracks.count) { scope = .recent }
                            }
                        }
                    } else {
                        folderRow(
                            title: "ローカル",
                            count: localTracks.count,
                            icon: "square.stack.fill",
                            hue: 0.55
                        ) {
                            scope = .local
                        }

                        folderRow(
                            title: "ダウンロード",
                            count: downloadedTracks.count,
                            icon: "arrow.down.circle.fill",
                            hue: 0.10
                        ) {
                            scope = .downloads
                        }

                        if !player.recentTracks.isEmpty {
                            folderRow(
                                title: "最近再生",
                                count: player.recentTracks.count,
                                icon: "clock.arrow.circlepath",
                                hue: 0.68
                            ) {
                                scope = .recent
                            }
                        }

                    }

                    addMusicRow
                }

                if !player.library.isEmpty {
                    Text(player.isLoadingLibrary
                         ? "ライブラリを読み込み中…"
                         : "端末内の FLAC / WAV / ALAC / AAC / MP3 が表示されます。")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.tertiaryText)
                        .padding(.top, 8)
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 6)
            .padding(.bottom, 18)
        }
    }

    private func folderTile(_ title: String, icon: String, count: Int, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 8) {
                Image(systemName: icon).font(.system(size: 23)).foregroundColor(Theme.accent)
                Text(title).font(.system(size: 14, weight: .bold)).foregroundColor(.white)
                Text("\(count) 曲").font(.system(size: 11)).foregroundColor(Theme.secondaryText)
            }
            .frame(maxWidth: .infinity, minHeight: 100, alignment: .leading)
            .padding(.horizontal, 12)
            .background(RoundedRectangle(cornerRadius: 10).fill(Theme.card))
        }
        .buttonStyle(.plain)
    }

    private var emptyLibraryCard: some View {
        ShellCard {
            Text("音源がありません")
                .font(.system(size: 18, weight: .bold))
                .foregroundColor(.white)

            Text("FLAC / WAV / AIFF / ALAC / AAC / MP3 を追加すると、曲名・アーティスト・アルバム・ジャケットを読み取って一覧に表示します。")
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 4)

            NeonPillButton(title: "音楽を追加", height: 44) {
                player.requestAddMusic()
            }
            .padding(.top, 14)
        }
    }

    private var addMusicRow: some View {
        Button {
            player.requestAddMusic()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "plus")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(Theme.accent)
                    .frame(width: 56, height: 56)
                    .background(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(Theme.cardElevated)
                    )

                VStack(alignment: .leading, spacing: 2) {
                    Text("音楽を追加")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                    Text(player.isLoadingLibrary ? "読み込み中…" : "ファイルを選択")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.secondaryText)
                }

                Spacer()

                Image(systemName: "square.and.arrow.down")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(Theme.accent)
            }
        }
        .buttonStyle(.plain)
        .padding(.top, 8)
    }

    private func folderRow(title: String, count: Int, icon: String, hue: Double, detail: String? = nil, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    LinearGradient(
                        colors: [
                            Color(hue: hue, saturation: 0.20, brightness: 0.92),
                            Color(hue: hue + 0.05, saturation: 0.38, brightness: 0.52)
                        ],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                    Image(systemName: icon)
                        .font(.system(size: 22, weight: .medium))
                        .foregroundColor(.white.opacity(0.85))
                }
                .frame(width: 56, height: 56)
                .clipShape(Rectangle())

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                    Text(detail ?? "\(count) 曲")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.secondaryText)
                }

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(Theme.tertiaryText)
            }
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Detail

private enum LibraryPage: Hashable {
    case albums
    case artists
    case songs
    case album(String)
    case artist(String)

    var title: String {
        switch self {
        case .albums: return "アルバム"
        case .artists: return "アーティスト"
        case .songs: return "すべての曲"
        case .album(let name): return name
        case .artist(let name): return name
        }
    }
}

struct LibraryDetailView: View {
    @ObservedObject var player: PlayerModel
    let scope: LibraryScope
    let tracks: [Track]
    @Binding var showTiles: Bool
    let onBack: () -> Void

    /// Drill-down stack: empty = album / artist / song summary.
    @State private var stack: [LibraryPage] = []
    @State private var barHidden = false

    private var albums: [(name: String, tracks: [Track])] {
        groupedBy(key: { $0.album })
    }

    private var artists: [(name: String, tracks: [Track])] {
        groupedBy(key: { $0.artist })
    }

    private func groupedBy(key: (Track) -> String) -> [(name: String, tracks: [Track])] {
        var order: [String] = []
        var groups: [String: [Track]] = [:]
        for track in tracks {
            let name = key(track)
            if groups[name] == nil {
                order.append(name)
            }
            groups[name, default: []].append(track)
        }
        return order.sorted()
            .map { (name: $0, tracks: groups[$0] ?? []) }
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Spacer()
                    Button(action: {
                        showTiles.toggle()
                        UserDefaults.standard.set(showTiles, forKey: "libraryShowTiles")
                    }) {
                        Label(showTiles ? "リスト表示" : "タイル表示",
                              systemImage: showTiles ? "list.bullet" : "square.grid.2x2")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(Theme.accent)
                            .frame(height: 44)
                    }
                    .buttonStyle(.plain)
                }
                pageContent
            }
            .padding(.horizontal, 14)
            .padding(.top, 50)
            .padding(.bottom, 18)
            .background(
                GeometryReader { proxy in
                    Color.clear.preference(
                        key: ScrollOffsetPreferenceKey.self,
                        value: proxy.frame(in: .global).minY
                    )
                }
            )
        }
        .observeScrollOffset(isHidden: $barHidden)
        .overlay(alignment: Alignment.top) {
            CollapsibleBackBar(
                backTitle: backTitle,
                title: currentTitle,
                onBack: goBack
            )
            .offset(y: barHidden ? -56.0 : 0.0)
            .opacity(barHidden ? 0.0 : 1.0)
            .allowsHitTesting(!barHidden)
        }
    }

    private var backTitle: String {
        if stack.isEmpty { return "ライブラリ" }
        if stack.count == 1 { return scope.title }
        return stack[stack.count - 2].title
    }

    private var currentTitle: String {
        stack.last?.title ?? scope.title
    }

    private func open(_ page: LibraryPage) {
        stack.append(page)
    }

    private func goBack() {
        if stack.isEmpty {
            onBack()
        } else {
            stack.removeLast()
        }
    }

    @ViewBuilder
    private var pageContent: some View {
        if scope == .downloads {
            // Downloads are a single flat list: no album / artist drill-down.
            trackList(title: "ダウンロード", tracks: tracks)
        } else {
            switch stack.last {
            case nil:
                librarySummary
            case LibraryPage.albums?:
                albumList
            case LibraryPage.artists?:
                artistList
            case LibraryPage.songs?:
                songList
            case LibraryPage.album(let name)?:
                trackList(title: name, tracks: albums.first(where: { $0.name == name })?.tracks ?? [], canResumeAlbum: true)
            case LibraryPage.artist(let name)?:
                trackList(title: name, tracks: artists.first(where: { $0.name == name })?.tracks ?? [])
            }
        }
    }

    private var librarySummary: some View {
        VStack(spacing: 10) {
            if tracks.isEmpty {
                Text("このフォルダに音源はありません")
                    .font(.system(size: 11))
                    .foregroundColor(Theme.secondaryText)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.bottom, 2)
            }

            summaryRow(
                title: "アルバム",
                detail: "\(albums.count) 枚",
                icon: "square.stack.3d.up.fill"
            ) {
                open(.albums)
            }

            summaryRow(
                title: "アーティスト",
                detail: "\(artists.count) 人",
                icon: "person.2.fill"
            ) {
                open(.artists)
            }

            summaryRow(
                title: "すべての曲",
                detail: "\(tracks.count) 曲",
                icon: "music.note"
            ) {
                open(.songs)
            }
        }
    }

    private func summaryRow(title: String, detail: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .medium))
                    .foregroundColor(Theme.accent)
                    .frame(width: 28)

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                    Text(detail)
                        .font(.system(size: 12))
                        .foregroundColor(Theme.secondaryText)
                }

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(Theme.tertiaryText)
            }
            .padding(.vertical, 4)
        }
        .buttonStyle(.plain)
    }

    private var albumList: some View {
        VStack(alignment: .leading, spacing: 4) {
            listHeader("\(albums.count) 枚")
            if showTiles {
                LazyVGrid(columns: tileColumns, spacing: 12) {
                    ForEach(albums, id: \.name) { album in
                        libraryTile(title: album.name, detail: "\(album.tracks.count) 曲", track: album.tracks.first) {
                            open(.album(album.name))
                        }
                    }
                }
            } else {
                LazyVStack(spacing: 2) {
                    ForEach(albums, id: \.name) { album in
                        albumRow(name: album.name, tracks: album.tracks)
                    }
                }
            }
        }
    }

    private var artistList: some View {
        VStack(alignment: .leading, spacing: 4) {
            listHeader("\(artists.count) 人")
            if showTiles {
                LazyVGrid(columns: tileColumns, spacing: 12) {
                    ForEach(artists, id: \.name) { artist in
                        libraryTile(title: artist.name, detail: "\(artist.tracks.count) 曲", track: artist.tracks.first) {
                            open(.artist(artist.name))
                        }
                    }
                }
            } else {
                LazyVStack(spacing: 2) {
                    ForEach(artists, id: \.name) { artist in
                        artistRow(name: artist.name, tracks: artist.tracks)
                    }
                }
            }
        }
    }

    private var songList: some View {
        trackList(title: "すべての曲", tracks: tracks)
    }

    @State private var listSortRefresh: [String: String] = [:]

    private func trackList(title: String, tracks: [Track], canResumeAlbum: Bool = false) -> some View {
        let mode = listSortRefresh[title] ?? UserDefaults.standard.string(forKey: "librarySort." + title)
        let sortedTracks: [Track]
        switch mode {
        case "title":
            sortedTracks = tracks.sorted { $0.title.localizedCaseInsensitiveCompare($1.title) == .orderedAscending }
        case "artist":
            sortedTracks = tracks.sorted {
                if $0.artist == $1.artist {
                    return $0.title.localizedCaseInsensitiveCompare($1.title) == .orderedAscending
                }
                return $0.artist.localizedCaseInsensitiveCompare($1.artist) == .orderedAscending
            }
        default:
            sortedTracks = tracks
        }
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                NeonPillButton(title: "すべて再生", height: 40.0) {
                    player.play(tracks: sortedTracks)
                }
                NeonPillButton(title: "シャッフル再生", height: 40.0) {
                    player.playShuffled(tracks: sortedTracks)
                }
            }
            if canResumeAlbum && !sortedTracks.isEmpty {
                Button("続きから再生") { player.resumeAlbum(sortedTracks) }
                    .foregroundColor(Theme.accent)
                    .padding(.vertical, 6)
            }
            HStack {
                listHeader("\(tracks.count) 曲")
                Menu {
                    Button("元の順序") { setSort("default", for: title) }
                    Button("曲名") { setSort("title", for: title) }
                    Button("アーティスト名") { setSort("artist", for: title) }
                } label: {
                    Label("並べ替え", systemImage: "arrow.up.arrow.down")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.accent)
                }
            }
            if showTiles {
                LazyVGrid(columns: tileColumns, spacing: 12) {
                    ForEach(sortedTracks) { track in
                        libraryTile(title: track.title, detail: track.artist, track: track) {
                            player.select(track, context: sortedTracks)
                        }
                        .contextMenu {
                            Button("次に再生") { player.playNext(track) }
                            Button("キューに追加") { player.enqueue(track) }
                        }
                    }
                }
            } else {
                LazyVStack(spacing: 2) {
                    ForEach(sortedTracks) { track in
                        TrackRow(track: track, player: player, context: sortedTracks)
                    }
                }
            }
        }
    }

    private var tileColumns: [GridItem] {
        [GridItem(.adaptive(minimum: 138), spacing: 12)]
    }

    private func libraryTile(title: String, detail: String, track: Track?, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                if let track {
                    ArtworkView(track: track, size: 112, corner: 8)
                        .frame(maxWidth: .infinity)
                }
                Text(title)
                    .font(.system(size: 13, weight: .semibold)).foregroundColor(.white).lineLimit(2)
                Text(detail)
                    .font(.system(size: 11)).foregroundColor(Theme.secondaryText).lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(9)
            .background(RoundedRectangle(cornerRadius: 10).fill(Theme.card))
        }
        .buttonStyle(.plain)
    }

    private func setSort(_ mode: String, for title: String) {
        listSortRefresh[title] = mode
        UserDefaults.standard.set(mode, forKey: "librarySort." + title)
    }

    private func listHeader(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 10, design: .monospaced))
            .foregroundColor(Theme.tertiaryText)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.bottom, 2)
    }

    private func albumRow(name: String, tracks: [Track]) -> some View {
        Button {
            open(.album(name))
        } label: {
            HStack(spacing: 10) {
                if let first = tracks.first {
                    ArtworkView(track: first, size: 44, corner: 2)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(name)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(.white)
                        .lineLimit(1)
                    Text("\(tracks.count) 曲")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(Theme.tertiaryText)
            }
        }
        .buttonStyle(.plain)
        .padding(.vertical, 4)
    }

    private func artistRow(name: String, tracks: [Track]) -> some View {
        Button {
            open(.artist(name))
        } label: {
            HStack(spacing: 10) {
                Circle()
                    .fill(
                        LinearGradient(
                            colors: [
                                Color(hue: tracks.first?.artworkHue ?? 0.5, saturation: 0.35, brightness: 0.75),
                                Color(hue: (tracks.first?.artworkHue ?? 0.5) + 0.08, saturation: 0.45, brightness: 0.45)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 44, height: 44)
                    .overlay(
                        Text(String(name.prefix(1)))
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(.white.opacity(0.9))
                    )

                VStack(alignment: .leading, spacing: 1) {
                    Text(name)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(.white)
                        .lineLimit(1)
                    Text("\(tracks.count) 曲")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(Theme.tertiaryText)
            }
        }
        .buttonStyle(.plain)
        .padding(.vertical, 4)
    }
}

// MARK: - Track row

struct TrackRow: View {
    let track: Track
    @ObservedObject var player: PlayerModel
    /// Track list this row belongs to (album / artist / songs / downloads);
    /// selecting a row builds the queue from this context when set.
    var context: [Track]? = nil

    private var isCurrent: Bool { player.current?.id == track.id }

    var body: some View {
        Button {
            player.select(track, context: context)
        } label: {
            HStack(spacing: 10) {
                ArtworkView(track: track, size: 40, corner: 2)

                VStack(alignment: .leading, spacing: 1) {
                    Text(track.title)
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(isCurrent ? Theme.accent : .white)
                        .lineLimit(1)
                    Text(track.isStreaming
                         ? "YouTube · ストリーミング"
                         : "\(track.artist) · \(track.isDownloaded ? "ダウンロード済み" : "端末内") · \(track.sampleRateText)")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)
                }

                Spacer()

                Text(track.durationText)
                    .font(.system(size: 10, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)

                Image(systemName: isCurrent && player.isPlaying ? "speaker.wave.2.fill" : "play.fill")
                    .font(.system(size: 10, weight: .semibold))
                    .foregroundColor(isCurrent ? Theme.accent : Theme.tertiaryText)
                    .frame(width: 22)
            }
        }
        .buttonStyle(.plain)
        .padding(.vertical, 3)
        .contextMenu {
            Button {
                player.select(track, context: context)
            } label: {
                Label("再生", systemImage: "play.fill")
            }

            Button {
                player.playNext(track)
            } label: {
                Label("次に再生", systemImage: "text.line.first.and.arrowtriangle.forward")
            }

            Button {
                player.enqueue(track)
            } label: {
                Label("キューに追加", systemImage: "text.badge.plus")
            }

            if let videoID = track.videoID {
                Button {
                    player.downloadYouTube(
                        YouTubeVideo(
                            id: videoID,
                            title: track.title,
                            channel: track.artist,
                            duration: Int(track.duration),
                            thumbnailURL: nil
                        ),
                        autoplay: false
                    )
                } label: {
                    Label(
                        player.downloadProgress[videoID] == nil ? "ダウンロード" : "ダウンロード中…",
                        systemImage: "arrow.down.circle"
                    )
                }
                .disabled(player.downloadProgress[videoID] != nil)
            }

            if !player.playlists.isEmpty {
                Menu {
                    ForEach(player.playlists) { playlist in
                        Button(playlist.name) {
                            player.add(track, to: playlist)
                        }
                    }
                } label: {
                    Label("プレイリストに追加", systemImage: "music.note.list")
                }
            }

            if track.isDownloaded {
                Button {
                    player.deleteDownload(track)
                } label: {
                    Label("ダウンロードを削除", systemImage: "trash")
                }
            }
        }
    }
}
