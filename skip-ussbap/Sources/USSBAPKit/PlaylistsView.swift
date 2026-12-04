import SwiftUI

// MARK: - Playlists

struct PlaylistsView: View {
    @ObservedObject var player: PlayerModel

    @State private var showNewPlaylist = false
    @State private var newName = ""
    @State private var selected: PlaylistSummary?
    @State private var renameTarget: PlaylistSummary?

    var body: some View {
        Group {
            if let selected {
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
                    }

                    HStack(spacing: 8) {
                        NeonPillButton(title: "すべて再生", height: 40.0) {
                            player.play(tracks: tracks)
                        }
                        NeonPillButton(title: "シャッフル再生", height: 40.0) {
                            player.playShuffled(tracks: tracks)
                        }
                    }
                    if playlist.sourceID != nil {
                        Button {
                            player.refreshPlaylist(playlist)
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: "arrow.clockwise")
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
