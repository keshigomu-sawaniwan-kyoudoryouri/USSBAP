import SwiftUI

// MARK: - Playlists

struct PlaylistsView: View {
    @ObservedObject var player: PlayerModel

    @State private var showNewPlaylist = false
    @State private var newName = ""
    @State private var selected: PlaylistSummary?
    @State private var renameTarget: PlaylistSummary?
    @State private var smartRule: SmartRule?

    enum SmartRule: String, CaseIterable, Identifiable {
        case lossless, unheard, favoriteDownloads, recent, today, yesterday
        var id: String { rawValue }
        var title: String {
            switch self {
            case .lossless: return "端末内のFLAC"
            case .unheard: return "まだ聴いていない曲"
            case .favoriteDownloads: return "よく聴くダウンロード"
            case .recent: return "最近再生した曲"
            case .today: return "今日聴いた曲"
            case .yesterday: return "昨日聴いた曲"
            }
        }
    }

    var body: some View {
        Group {
            if let rule = smartRule {
                smartDetails(rule)
            } else if let selected {
                PlaylistDetailView(player: player, playlist: selected) {
                    self.selected = nil
                }
            } else {
                list
            }
        }
        .alert("プレイリスト", isPresented: Binding(
            get: { player.importMessage != nil },
            set: { if !$0 { player.importMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(player.importMessage ?? "")
        }
        .sheet(item: $renameTarget) { playlist in
            PlaylistNameSheet(title: "名前を変更", initialName: playlist.name) { name in
                player.renamePlaylist(playlist, to: name)
            }
        }
    }

    private var list: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 10) {
                NeonPillButton(title: "＋ 新規プレイリスト", height: 44) {
                    newName = ""
                    showNewPlaylist = true
                }
                .alert("新しいプレイリスト", isPresented: $showNewPlaylist) {
                    TextField("プレイリスト名", text: $newName)
                    Button("作成") {
                        let name = newName
                        newName = ""
                        player.createPlaylist(named: name) { created in
                            if let created {
                                selected = created
                            }
                        }
                    }
                    Button("キャンセル", role: .cancel) { newName = "" }
                }

                DeckSectionTitle(text: "スマートプレイリスト")
                ForEach(SmartRule.allCases) { rule in
                    Button(action: {
                        smartRule = rule
                        player.loadSmartPlaylist(rule.rawValue)
                    }) {
                        HStack {
                            Text(rule.title).foregroundColor(.white)
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(Theme.accent)
                        }
                        .padding(.vertical, 8)
                    }
                    .buttonStyle(.plain)
                }

                DeckSectionTitle(text: "マイプレイリスト")
                if player.playlists.isEmpty {
                    emptyCard
                } else {
                    ForEach(player.playlists) { playlist in
                        playlistRow(playlist)
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 6)
            .padding(.bottom, 18)
        }
        .onAppear { player.reloadPlaylists() }
    }

    private func smartDetails(_ rule: SmartRule) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("戻る") { smartRule = nil }.foregroundColor(Theme.accent)
                    Spacer()
                    Button("更新") { player.loadSmartPlaylist(rule.rawValue) }.foregroundColor(Theme.accent)
                }
                DeckSectionTitle(text: rule.title)
                if player.smartPlaylistLoading {
                    ProgressView()
                } else if player.smartPlaylistTracks.isEmpty {
                    Text("条件に合う曲がありません").foregroundColor(Theme.secondaryText)
                } else {
                    HStack {
                        NeonPillButton(title: "すべて再生", height: 40) {
                            player.play(tracks: player.smartPlaylistTracks)
                        }
                        NeonPillButton(title: "シャッフル", height: 40) {
                            player.playShuffled(tracks: player.smartPlaylistTracks)
                        }
                    }
                    Button("この一覧をプレイリストに保存") {
                        player.saveSmartSnapshot(rule.title)
                    }
                    .foregroundColor(Theme.accent)
                    ForEach(player.smartPlaylistTracks) { track in
                        TrackRow(track: track, player: player, context: player.smartPlaylistTracks)
                    }
                }
            }
            .padding(14)
        }
    }

    private var emptyCard: some View {
        ShellCard {
            HStack(spacing: 14) {
                PlaylistRing(hue: 0.52, size: 58)

                VStack(alignment: .leading, spacing: 3) {
                    Text("プレイリストはまだありません")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                    Text("「＋ 新規プレイリスト」で作成し、ライブラリの曲を長押しして追加します。")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }

            Text("ローカル音源は \(player.library.count) 曲です。")
                .font(.system(size: 10, design: .monospaced))
                .foregroundColor(Theme.tertiaryText)
                .padding(.top, 12)
        }
    }

    private func playlistRow(_ playlist: PlaylistSummary) -> some View {
        Button {
            selected = playlist
        } label: {
            HStack(spacing: 12) {
                PlaylistRing(hue: hue(for: playlist), size: 52)

                VStack(alignment: .leading, spacing: 2) {
                    Text(playlist.name)
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(.white)
                        .lineLimit(1)
                    Text("\(playlist.trackCount) 曲")
                        .font(.system(size: 11))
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
        .contextMenu {
            Button {
                player.pinPlaylist(playlist)
            } label: {
                Label("ホーム画面に追加", systemImage: "plus.app")
            }
            Button {
                renameTarget = playlist
            } label: {
                Label("名前を変更", systemImage: "pencil")
            }

            Button(role: .destructive) {
                player.deletePlaylist(playlist)
            } label: {
                Label("削除", systemImage: "trash")
            }
        }
    }

    private func hue(for playlist: PlaylistSummary) -> Double {
        var seed = 0
        for unit in playlist.name.utf16 {
            seed += Int(unit)
        }
        return Double(seed % 100) / 100.0
    }
}

// MARK: - Detail

struct PlaylistDetailView: View {
    @ObservedObject var player: PlayerModel
    let playlist: PlaylistSummary
    let onBack: () -> Void

    @State private var tracks: [Track] = []
    @State private var barHidden = false
    @State private var isSelecting = false
    @State private var selectedIDs: Set<String> = []
    @State private var showSelectionActions = false
    @State private var showTargetPlaylist = false
    @State private var moveSelection = false

    private func finishSelection(target: PlaylistSummary?, move: Bool) {
        let selection = tracks.filter { selectedIDs.contains($0.id) }
        player.editPlaylistTracks(selection, source: playlist, target: target, move: move)
        selectedIDs.removeAll()
        isSelecting = false
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 10) {
                if tracks.isEmpty {
                    emptyCard
                } else {
                    HStack {
                        Text("\(tracks.count) 曲")
                            .font(.system(size: 10, design: .monospaced))
                            .foregroundColor(Theme.tertiaryText)
                        Spacer()
                        Button(isSelecting ? "完了" : "複数選択") {
                            isSelecting.toggle()
                            selectedIDs.removeAll()
                        }
                        .foregroundColor(Theme.accent)
                    }
                    if isSelecting {
                        HStack {
                            Button("すべて選択") { selectedIDs = Set(tracks.map { $0.id }) }
                            Spacer()
                            Button("\(selectedIDs.count) 曲を操作") { showSelectionActions = true }
                                .disabled(selectedIDs.isEmpty)
                        }
                        .foregroundColor(Theme.accent)
                    }

                    HStack(spacing: 8) {
                        NeonPillButton(title: "すべて再生", height: 40.0) {
                            player.play(tracks: tracks)
                        }
                        NeonPillButton(title: "シャッフル再生", height: 40.0) {
                            player.playShuffled(tracks: tracks)
                        }
                    }
                    if playlist.sourceID != nil || playlist.name == "高く評価した曲" {
                        Button {
                            player.refreshPlaylist(playlist)
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: "arrow.clockwise.circle")
                                    .font(.system(size: 12, weight: .semibold))
                                Text("YouTubeから更新")
                                    .font(.system(size: 12, weight: .bold))
                            }
                            .foregroundColor(Theme.accent)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(Capsule().fill(Theme.cardElevated))
                            .overlay(Capsule().stroke(Theme.accent.opacity(0.4), lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }

                    if isSelecting {
                        ForEach(Array(tracks.enumerated()), id: \.offset) { _, track in
                            Button(action: {
                                if selectedIDs.contains(track.id) { selectedIDs.remove(track.id) }
                                else { selectedIDs.insert(track.id) }
                            }) {
                                HStack {
                                    Image(systemName: selectedIDs.contains(track.id) ? "checkmark.circle.fill" : "circle")
                                        .foregroundColor(Theme.accent)
                                    Text(track.title).foregroundColor(.white)
                                    Spacer()
                                }
                                .padding(.vertical, 8)
                            }
                            .buttonStyle(.plain)
                        }
                    } else {
                        ForEach(tracks) { track in
                            HStack(spacing: 4) {
                                TrackRow(track: track, player: player, context: tracks)
                                Button {
                                    player.remove(track, from: playlist) {
                                        load()
                                    }
                                } label: {
                                    Image(systemName: "minus.circle")
                                        .font(.system(size: 14, weight: .medium))
                                        .foregroundColor(Theme.tertiaryText)
                                        .padding(6)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 54)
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
                backTitle: "プレイリスト",
                title: playlist.name,
                onBack: onBack
            )
            .offset(y: barHidden ? -56.0 : 0.0)
            .opacity(barHidden ? 0.0 : 1.0)
            .allowsHitTesting(!barHidden)
        }
        .confirmationDialog("選択した曲の操作", isPresented: $showSelectionActions) {
            Button("別のプレイリストにコピー") { moveSelection = false; showTargetPlaylist = true }
            Button("別のプレイリストに移動") { moveSelection = true; showTargetPlaylist = true }
            Button("このプレイリストから削除", role: .destructive) {
                finishSelection(target: nil, move: true)
            }
        }
        .sheet(isPresented: $showTargetPlaylist) {
            VStack(alignment: .leading, spacing: 12) {
                DeckSectionTitle(text: moveSelection ? "移動先" : "コピー先")
                let targets = player.playlists.filter { $0.id != playlist.id }
                if targets.isEmpty {
                    Text("ほかのプレイリストがありません").foregroundColor(Theme.secondaryText)
                }
                ForEach(targets) { target in
                    Button(target.name) {
                        finishSelection(target: target, move: moveSelection)
                        showTargetPlaylist = false
                    }
                    .foregroundColor(.white)
                }
                Button("閉じる") { showTargetPlaylist = false }.foregroundColor(Theme.accent)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.background)
        }
        .onAppear {
            load()
        }
        .onChange(of: player.playlists) { _ in
            load()
        }
    }

    private var emptyCard: some View {
        ShellCard {
            Text("曲がありません")
                .font(.system(size: 17, weight: .semibold))
                .foregroundColor(.white)

            Text("ライブラリの曲を長押しして「プレイリストに追加」を選ぶと、ここに追加されます。")
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 4)
        }
    }

    private func load() {
        player.tracks(in: playlist) { loaded in
            tracks = loaded
        }
    }
}

// MARK: - Name sheet

private struct PlaylistNameSheet: View {
    @Environment(\.dismiss) private var dismiss

    let title: String
    let onSave: (String) -> Void
    @State private var name: String

    init(title: String, initialName: String, onSave: @escaping (String) -> Void) {
        self.title = title
        self.onSave = onSave
        _name = State(initialValue: initialName)
    }

    var body: some View {
        NavigationStack {
            Form {
                TextField("プレイリスト名", text: $name)
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("キャンセル") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        onSave(name.trimmingCharacters(in: .whitespacesAndNewlines))
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
        .presentationDetents([.height(220)])
        .preferredColorScheme(.dark)
    }
}

// MARK: - Ring

struct PlaylistRing: View {
    let hue: Double
    var size: CGFloat

    var body: some View {
        ZStack {
            Rectangle()
                .fill(Color.black.opacity(0.35))

            Circle()
                .stroke(
                    AngularGradient(
                        colors: [
                            Color(hue: hue, saturation: 0.55, brightness: 1.0),
                            Color(hue: hue + 0.12, saturation: 0.45, brightness: 0.95),
                            Color(hue: hue + 0.25, saturation: 0.55, brightness: 1.0),
                            Color(hue: hue, saturation: 0.55, brightness: 1.0)
                        ],
                        center: .center
                    ),
                    lineWidth: size * 0.10
                )
                .frame(width: size * 0.78, height: size * 0.78)

            Circle()
                .stroke(Color.white.opacity(0.18), lineWidth: size * 0.02)
                .frame(width: size * 0.56, height: size * 0.56)

            Circle()
                .fill(Color(white: 0.12))
                .frame(width: size * 0.46, height: size * 0.46)

            Circle()
                .fill(Color(white: 0.04))
                .frame(width: size * 0.12, height: size * 0.12)
        }
        .frame(width: size, height: size)
        .clipped()
    }
}
