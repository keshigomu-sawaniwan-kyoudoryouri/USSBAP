import SwiftUI

// MARK: - Public entry

/// Public entry point for the host application.
public struct USSBAPRootView: View {
    public init() {
    }

    public var body: some View {
        RootView()
    }
}

// MARK: - Tabs

public enum AppTab: String, CaseIterable, Identifiable {
    case home
    case search
    case library
    case playlists

    var id: String { rawValue }

    var title: String {
        switch self {
        case .home: return "ホーム"
        case .search: return "検索"
        case .library: return "ライブラリ"
        case .playlists: return "プレイリスト"
        }
    }

    var icon: String {
        switch self {
        case .home: return "house.fill"
        case .search: return "magnifyingglass"
        case .library: return "square.stack.fill"
        case .playlists: return "music.note.list"
        }
    }
}

// MARK: - Root

public struct RootView: View {
    @StateObject private var player: PlayerModel = PlayerModel.shared
    @State private var tab: AppTab = .home
    @State private var searchMode: SearchView.SearchMode = PlayerModel.shared.searchStartsOnYouTube ? .youtube : .local
    @State private var showPlaybackSettings = false
    @State private var showSettings = false

    var body: some View {
        ZStack {
            Theme.background.ignoresSafeArea()

            VStack(spacing: 0) {
                AppHeader(
                    title: tab.title,
                    route: player.routeLine,
                    onSettings: { showSettings = true },
                    onPlaybackSettings: { showPlaybackSettings = true }
                )

                Group {
                    switch tab {
                    case .home:
                        HomeView(
                            player: player,
                            openLibrary: { tab = .library },
                            openStream: {
                                searchMode = .youtube
                                tab = .search
                            }
                        )
                    case .search:
                        SearchView(player: player, mode: $searchMode)
                    case .library:
                        LibraryView(player: player)
                    case .playlists:
                        PlaylistsView(player: player)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                VStack(spacing: 0) {
                    MiniPlayerBar(player: player)
                    NeonTabBar(selection: $tab)
                }
                .background(Theme.tabBar)
            }
        }
        .preferredColorScheme(.dark)
        .sheet(isPresented: $player.showNowPlaying) {
            NowPlayingView(player: player)
        }
        .sheet(isPresented: $showPlaybackSettings) {
            PlaybackSettingsView(player: player)
                .onChange(of: player.searchStartsOnYouTube) { value in
                    searchMode = value ? .youtube : .local
                }
        }
        .sheet(isPresented: $showSettings) {
            SettingsView(player: player)
        }
        .confirmationDialog(
            "共有されたプレイリスト",
            isPresented: Binding(
                get: { player.pendingPlaylistImport != nil },
                set: { if !$0 { player.cancelPlaylistImport() } }
            ),
            presenting: player.pendingPlaylistImport
        ) { request in
            Button("ストリーミングで追加") {
                player.confirmPlaylistImport(request, download: false)
            }
            Button("ダウンロードして追加") {
                player.confirmPlaylistImport(request, download: true)
            }
            Button("キャンセル", role: .cancel) {
                player.cancelPlaylistImport()
            }
        } message: { request in
            Text("「\(request.title)」\(request.videos.count) 曲をアプリのプレイリストに追加します。")
        }
        .overlay(alignment: Alignment.top) {
            if let progress = player.playlistImportProgress {
                HStack(spacing: 8) {
                    ProgressView()
                        .tint(.black)
                        .scaleEffect(0.8)
                    Text(progress)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(.black)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(Capsule().fill(Theme.accent))
                .padding(.top, 6)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(Animation.easeInOut(duration: 0.2), value: player.playlistImportProgress)
        .alert("USSBAP", isPresented: Binding(
            get: { !showSettings && tab != .library && player.importMessage != nil },
            set: { if !$0 { player.importMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(player.importMessage ?? "")
        }
        .onAppear {
            player.reloadLibrary()
            player.reloadPlaylists()
            player.reloadRecent()
        }
    }
}

// MARK: - Header

struct AppHeader: View {
    let title: String
    let route: String
    var onSettings: () -> Void
    var onPlaybackSettings: () -> Void

    var body: some View {
        HStack(spacing: 6) {
            Button(action: onSettings) {
                Image(systemName: "gearshape.fill")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)

            Spacer(minLength: 2)

            HStack(spacing: 8) {
                Text(title)
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(.white)
                    .lineLimit(1)

                Text(route)
                    .font(.system(size: 9, weight: .medium, design: .monospaced))
                    .tracking(0.4)
                    .foregroundColor(Theme.secondaryText)
                    .lineLimit(1)
                    .minimumScaleFactor(0.55)
            }

            Spacer(minLength: 2)

            Button(action: onPlaybackSettings) {
                Image(systemName: "slider.horizontal.3")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(Theme.accent)
                    .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 8)
        .frame(height: 52)
        .padding(.top, 2)
    }
}

// MARK: - Tab bar

struct NeonTabBar: View {
    @Binding var selection: AppTab

    var body: some View {
        HStack(spacing: 0) {
            ForEach(AppTab.allCases) { tab in
                Button {
                    selection = tab
                } label: {
                    VStack(spacing: 3) {
                        ZStack {
                            if selection == tab {
                                Capsule()
                                    .fill(Theme.tabPill)
                                    .frame(width: 62, height: 30)
                            }
                            if tab == .library {
                                LibraryGlyph(color: selection == tab ? Theme.accent : Theme.tertiaryText)
                            } else {
                                Image(systemName: tab.icon)
                                    .font(.system(size: 17, weight: .semibold))
                            }
                        }
                        .frame(height: 30)

                        Text(tab.title)
                            .font(.system(size: 10, weight: .medium))
                            .lineLimit(1)
                    }
                    .foregroundColor(selection == tab ? Theme.accent : Theme.tertiaryText)
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.top, 6)
        .padding(.bottom, 2)
        .background(Theme.tabBar)
        .overlay(alignment: Alignment.top) {
            Rectangle()
                .fill(Theme.stroke)
                .frame(height: 1)
        }
    }
}

struct LibraryGlyph: View {
    let color: Color

    var body: some View {
        HStack(spacing: 3) {
            ForEach(0..<3) { _ in
                Capsule()
                    .fill(color)
                    .frame(width: 3.5, height: 14)
            }
        }
        .frame(width: 18, height: 18)
    }
}

// MARK: - Mini player

struct MiniPlayerBar: View {
    @ObservedObject var player: PlayerModel

    var body: some View {
        Group {
            if let track = player.current {
                HStack(spacing: 10) {
                    ArtworkView(track: track, size: 40, corner: 2)

                    VStack(alignment: .leading, spacing: 1) {
                        Text(track.title)
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                            .lineLimit(1)
                        Text(track.artist)
                            .font(.system(size: 12))
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                    }

                    Spacer(minLength: 6)

                    Button {
                        player.togglePlay()
                    } label: {
                        Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                            .font(.system(size: 17, weight: .bold))
                            .foregroundColor(.white)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                }
                .onTapGesture { _ in
                    player.showNowPlaying = true
                }
                .gesture(DragGesture(minimumDistance: 24).onEnded { value in
                    let x = value.translation.width
                    let y = value.translation.height
                    guard abs(x) > 45, abs(x) > abs(y) else { return }
                    if x < 0 { player.next() } else { player.previous() }
                })
            } else {
                HStack(spacing: 10) {
                    Image(systemName: "music.note")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(Theme.tertiaryText)
                        .frame(width: 40, height: 40)

                    Text(player.isLoadingLibrary ? "ライブラリを読み込み中…" : "音源がありません")
                        .font(.system(size: 12))
                        .foregroundColor(Theme.secondaryText)

                    Spacer(minLength: 6)
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
        .background(Theme.panel)
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
        .padding(.horizontal, 12)
        .padding(.top, 6)
        .padding(.bottom, 4)
    }
}

// MARK: - Shared building blocks

struct DeckSectionTitle: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.system(size: 17, weight: .semibold))
            .foregroundColor(.white)
            .accessibilityAddTraits(.isHeader)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct ShellCard<Content: View>: View {
    var padding: CGFloat = 14
    var spacing: CGFloat = 0
    var bordered = true
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) {
            content
        }
        .padding(padding)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Theme.card)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(bordered ? Theme.stroke : Color.clear, lineWidth: 1)
        )
    }
}

struct FieldLabel: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.system(size: 9, weight: .medium, design: .monospaced))
            .tracking(1.0)
            .foregroundColor(Theme.secondaryText)
    }
}

struct MetricCell: View {
    let value: String
    let label: String

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(value)
                .font(.system(size: 26, weight: .bold))
                .foregroundColor(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.system(size: 9, weight: .medium, design: .monospaced))
                .tracking(1.0)
                .foregroundColor(Theme.secondaryText)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct NeonPillButton: View {
    let title: String
    var active: Bool = true
    var height: CGFloat = 46
    var action: () -> Void

    var body: some View {
        // ZStack composition: Text.frame(...).background(Capsule) does not
        // render the capsule in SkipUI's Compose backend, while shapes filled
        // inside a ZStack do.
        Button(action: action) {
            ZStack {
                Capsule()
                    .fill(Theme.accent.opacity(active ? 1.0 : 0.55))
                Text(title)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(Color.black.opacity(active ? 0.92 : 0.55))
            }
            .frame(height: height)
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.plain)
        .frame(height: height)
    }
}

struct NeonRowButton: View {
    let title: String
    var detail: String? = nil
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Text(title)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(.white)
                Spacer(minLength: 6)
                if let detail {
                    Text(detail)
                        .font(.system(size: 11, design: .monospaced))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)
                }
                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(Theme.accent.opacity(0.8))
            }
            .padding(.horizontal, 16)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(
                RoundedRectangle(cornerRadius: 11, style: .continuous)
                    .fill(Theme.card)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 11, style: .continuous)
                    .stroke(Theme.stroke, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }
}

struct InfoRow: View {
    let label: String
    let value: String
    var valueColor: Color = .white

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            FieldLabel(text: label)
            Spacer(minLength: 8)
            Text(value)
                .font(.system(size: 12, weight: .medium, design: .monospaced))
                .foregroundColor(valueColor)
                .multilineTextAlignment(.trailing)
        }
    }
}

struct MiniSectionLabel: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.system(size: 11, weight: .semibold, design: .monospaced))
            .tracking(1.2)
            .foregroundColor(Theme.secondaryText)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}
