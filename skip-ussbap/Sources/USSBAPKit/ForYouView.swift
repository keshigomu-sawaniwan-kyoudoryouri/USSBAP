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
    var musicPage: SearchView.MusicPage? = nil

    @State private var showModeDialog = false
    @State private var expandedShelf: String?
    @State private var selectedMix: AccountMix?
    @State private var pinnedShelves: [String] = (UserDefaults.standard.string(forKey: "homePinnedShelves") ?? "")
        .split(separator: "\n").map { String($0) }
    @State private var hiddenShelves: [String] = (UserDefaults.standard.string(forKey: "homeHiddenShelves") ?? "")
        .split(separator: "\n").map { String($0) }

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
        if let page = musicPage {
            musicPageContent(page)
        } else {
            recommendationsContent
        }
    }

    private func musicPageContent(_ page: SearchView.MusicPage) -> some View {
        ScrollView(showsIndicators: false) {
            LazyVStack(alignment: .leading, spacing: 12) {
                if page == .home {
                    HStack {
                        DeckSectionTitle(text: "ホームフィード")
                        Menu {
                            Button("更新") { player.refreshYouTubeAccount(loadMixes: true) }
                            if !hiddenShelves.isEmpty {
                                Button("非表示の区分を表示") {
                                    hiddenShelves = []
                                    saveShelfPreferences()
                                }
                            }
                            if !pinnedShelves.isEmpty {
                                Button("固定をすべて解除") {
                                    pinnedShelves = []
                                    saveShelfPreferences()
                                }
                            }
                        } label: {
                            Image(systemName: "ellipsis").frame(width: 44, height: 44)
                                .foregroundColor(Theme.accent)
                        }
                        .accessibilityLabel("ホームフィードの設定")
                    }
                    Button("FOR YOU", action: onClose)
                        .foregroundColor(Theme.accent)
                } else if page == .liked {
                    HStack {
                        DeckSectionTitle(text: "高く評価した音楽")
                        Spacer()
                        if player.isYouTubeLoggedIn {
                            compactButton("更新") { player.loadLikedMusic() }
                                .disabled(player.isLoadingLikedMusic)
                        }
                    }
                } else {
                    DeckSectionTitle(text: "プレイリスト")
                }

                if player.isCheckingYouTubeAccount {
                    ProgressView()
                } else if player.isYouTubeLoggedIn {
                    if page == .liked {
                        accountCard
                        if player.isLoadingLikedMusic { ProgressView() }
                        if let error = player.likedMusicError {
                            Text(error).foregroundColor(Theme.alert)
                        }
                        if player.likedMusic.isEmpty && !player.isLoadingLikedMusic && player.likedMusicError == nil {
                            Text("表示できる曲がありません").foregroundColor(Theme.secondaryText)
                        }
                        ForEach(player.likedMusic) { video in
                            recommendCard(video)
                        }
                    } else {
                        accountPlaybackStatus
                        accountMixesSection
                    }
                } else {
                    compactButton("YouTubeにログイン") {
                        player.requestYouTubeLogin()
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 12)
        }
        .id(page)
        .sheet(isPresented: Binding(
            get: { expandedShelf != nil || selectedMix != nil },
            set: { if !$0 { expandedShelf = nil; selectedMix = nil } }
        )) {
            homeDetail
        }
        .onAppear {
            player.refreshYouTubeAccount(loadMixes: true)
            if page == .liked { player.loadLikedMusic() }
        }
        .onChange(of: player.isYouTubeLoggedIn) { loggedIn in
            if loggedIn && page == .liked { player.loadLikedMusic() }
        }
        .onChange(of: page) { destination in
            if destination == .liked { player.loadLikedMusic() }
        }
    }

    private var recommendationsContent: some View {
        // One ScrollView + top-level LazyVStack owns the vertical scroll for
        // the entire screen. A nested results-only LazyVStack used to take
        // over scrolling from the outer ScrollView, leaving the account card
        // fixed and the generated results unreachable below it.
        ScrollView(showsIndicators: false) {
            LazyVStack(alignment: .leading, spacing: 10) {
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

            if let warning = player.youtubeAccountWarning {
                Text(warning)
                    .font(.system(size: 10))
                    .foregroundColor(Theme.warn)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 2)
            }

            if !player.isYouTubeLoggedIn {
                VStack(alignment: .leading, spacing: 5) {
                    Text("YouTubeにログインすると、アカウントのライブラリや高く評価した曲、Googleのパーソナライズフィードを利用できます。")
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
            } else {
                accountCard
                if !player.recommendUseAccount {
                    Text("「YTMusicからのおすすめ」でアカウントのフィードを使うには、設定の「おすすめにYouTubeアカウントを使用」をONにしてください。")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 2)
                }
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

                // Rendered directly in the top-level LazyVStack so off-screen
                // cards stay lazy and the whole screen scrolls as one list.
                ForEach(player.recommendResults) { video in
                    recommendCard(video)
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
        .onAppear {
            player.refreshYouTubeAccount(loadMixes: true)
        }
    }

    // MARK: - YT MUSIC account card

    private func accountDetail(_ account: YouTubeAccount) -> String {
        var parts: [String] = []
        if let handle = account.handle, !handle.isEmpty {
            parts.append(handle.hasPrefix("@") ? handle : "@\(handle)")
        }
        if let email = account.email, !email.isEmpty {
            parts.append(email)
        }
        return parts.joined(separator: " · ")
    }

    private var accountCard: some View {
        ShellCard(padding: 12) {
            VStack(alignment: .leading, spacing: 9) {
                HStack(spacing: 6) {
                    Text("YT MUSIC アカウント")
                        .font(.system(size: 10, weight: .bold, design: .monospaced))
                        .foregroundColor(Theme.accent)
                    Spacer(minLength: 0)
                    if player.isCheckingYouTubeAccount {
                        ProgressView()
                            .tint(Theme.accent)
                    } else {
                        Button(action: { player.refreshYouTubeAccount(loadMixes: true) }) {
                            Image(systemName: "arrow.clockwise.circle")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundColor(Theme.secondaryText)
                        }
                        .buttonStyle(.plain)
                        .disabled(player.isLoadingAccountContent)
                    }
                }

                if let account = player.youtubeAccount {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(account.name)
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.white)
                            .lineLimit(1)
                        if !accountDetail(account).isEmpty {
                            Text(accountDetail(account))
                                .font(.system(size: 10))
                                .foregroundColor(Theme.secondaryText)
                                .lineLimit(1)
                        }
                    }
                }

                Button(action: { player.playLikedMusic() }) {
                    ZStack {
                        Capsule().fill(player.isLoadingAccountContent ? Theme.cardElevated : Theme.accent)
                        HStack(spacing: 6) {
                            Image(systemName: "heart.fill")
                                .font(.system(size: 11, weight: .bold))
                            Text("高く評価した曲を再生")
                                .font(.system(size: 12, weight: .bold))
                        }
                        .foregroundColor(player.isLoadingAccountContent ? Theme.secondaryText : Color.black)
                    }
                    .frame(height: 36)
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.plain)
                .disabled(player.isLoadingAccountContent)

                compactButton(player.isSavingLikedMusic ? "保存中…" : "高く評価した曲をプレイリストに保存") {
                    player.saveLikedMusicPlaylist()
                }
                .disabled(player.isSavingLikedMusic)

                accountPlaybackStatus

                if musicPage == nil { accountMixesSection }
            }
        }
    }

    private var accountPlaybackStatus: some View {
        VStack(alignment: .leading, spacing: 6) {
            if let progress = player.accountContentProgress {
                HStack(spacing: 7) {
                    ProgressView()
                        .tint(Theme.accent)
                    Text(progress)
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)
                }
            }

            if let error = player.accountContentError {
                Text(error)
                    .font(.system(size: 10))
                    .foregroundColor(Theme.alert)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private var visibleAccountMixes: [AccountMix] {
        if musicPage == .home { return player.accountMixes.filter { $0.fromHomeFeed } }
        if musicPage == .playlists { return player.accountMixes.filter { !$0.fromHomeFeed } }
        var seen: Set<String> = []
        return player.accountMixes.filter { seen.insert($0.id).inserted }
    }

    private var accountMixesSection: some View {
        VStack(alignment: .leading, spacing: 6) {
            if musicPage != .home {
                Text("アカウントのライブラリ（プレイリスト / アルバム）")
                    .font(.system(size: 10, weight: .semibold, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)
            }

            if player.isLoadingAccountMixes {
                HStack(spacing: 7) {
                    ProgressView()
                        .tint(Theme.accent)
                    Text(musicPage == .home ? "ホームフィードを読み込み中…" : "ライブラリを読み込み中…")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
            }

            if let error = player.accountMixesError {
                Text(error)
                    .font(.system(size: 10))
                    .foregroundColor(Theme.alert)
                    .fixedSize(horizontal: false, vertical: true)
                compactButton("再読み込み") {
                    player.loadAccountMixes()
                }
            }

            if musicPage == .home && !visibleAccountMixes.isEmpty {
                homeShelves
            } else if !visibleAccountMixes.isEmpty {
                ForEach(visibleAccountMixes) { mix in
                    Button(action: { openHomeItem(mix) }) {
                        HStack(spacing: 9) {
                            accountMixThumbnail(mix)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(mix.title)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(.white)
                                    .lineLimit(1)
                                Text(mix.subtitle)
                                    .font(.system(size: 10))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1)
                            }
                            Spacer(minLength: 0)
                            Image(systemName: "play.fill")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(Theme.accent)
                        }
                        .padding(.vertical, 3)
                    }
                    .buttonStyle(.plain)
                    .disabled(player.isLoadingAccountContent)
                }
            } else if !player.isLoadingAccountMixes && player.accountMixesError == nil && !player.isCheckingYouTubeAccount {
                Text("表示できる項目がありません")
                    .foregroundColor(Theme.secondaryText)
                compactButton("再読み込み") { player.loadAccountMixes() }
            }
        }
    }

    private var homeShelves: some View {
        let items = visibleAccountMixes
        var seen: Set<String> = []
        let titles = items.compactMap { $0.shelfTitle }.filter {
            !hiddenShelves.contains($0) && seen.insert($0).inserted
        }
        let ordered = pinnedShelves.filter { titles.contains($0) } + titles.filter { !pinnedShelves.contains($0) }
        return VStack(alignment: .leading, spacing: 22) {
            if ordered.isEmpty {
                Button("非表示の区分を表示") {
                    hiddenShelves = []
                    saveShelfPreferences()
                }
                .foregroundColor(Theme.accent)
            }
            ForEach(ordered, id: \.self) { title in
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text(title)
                            .font(.system(size: 17, weight: .bold))
                            .foregroundColor(.white)
                            .accessibilityAddTraits(.isHeader)
                        Spacer(minLength: 8)
                        Button("すべて見る") { expandedShelf = title }
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(Theme.accent)
                        Menu {
                            Button(pinnedShelves.contains(title) ? "固定を解除" : "上に固定") {
                                if pinnedShelves.contains(title) {
                                    pinnedShelves.removeAll { $0 == title }
                                } else {
                                    pinnedShelves.insert(title, at: 0)
                                }
                                saveShelfPreferences()
                            }
                            Button("非表示") {
                                hiddenShelves.append(title)
                                saveShelfPreferences()
                            }
                        } label: {
                            Image(systemName: "ellipsis").frame(width: 36, height: 44)
                                .foregroundColor(Theme.accent)
                        }
                        .accessibilityLabel("区分の設定")
                    }
                    ScrollView(.horizontal, showsIndicators: false) {
                        LazyHStack(alignment: .top, spacing: 10) {
                            ForEach(items.filter { $0.shelfTitle == title }) { item in
                                Button(action: { openHomeItem(item) }) {
                                    VStack(alignment: .leading, spacing: 6) {
                                        accountMixThumbnail(item, size: 112)
                                        Text(item.title)
                                            .font(.system(size: 13, weight: .semibold))
                                            .foregroundColor(.white)
                                            .lineLimit(2)
                                        if !item.subtitle.isEmpty {
                                            Text(item.subtitle)
                                                .font(.system(size: 11))
                                                .foregroundColor(Theme.secondaryText)
                                                .lineLimit(1)
                                        }
                                    }
                                    .frame(width: 112, alignment: .leading)
                                    .padding(8)
                                    .background(RoundedRectangle(cornerRadius: 10).fill(Theme.card))
                                }
                                .buttonStyle(.plain)
                                .disabled(player.isLoadingAccountContent)
                            }
                        }
                    }
                }
            }
        }
    }

    private func saveShelfPreferences() {
        UserDefaults.standard.set(pinnedShelves.joined(separator: "\n"), forKey: "homePinnedShelves")
        UserDefaults.standard.set(hiddenShelves.joined(separator: "\n"), forKey: "homeHiddenShelves")
    }

    private func openHomeItem(_ item: AccountMix) {
        let prefix = String(item.id.dropLast(11))
        if item.id.hasPrefix("video:") || prefix == "RDAMV" || prefix == "RDAMVM" {
            player.playAccountMix(item)
        } else {
            selectedMix = item
            player.loadAccountMixPreview(item)
        }
    }

    private var homeDetail: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                if let shelf = expandedShelf, selectedMix != nil {
                    Button(shelf) { selectedMix = nil }.foregroundColor(Theme.accent)
                }
                Spacer()
                Button("閉じる") {
                    selectedMix = nil
                    expandedShelf = nil
                }
                .foregroundColor(Theme.accent)
            }
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if let item = selectedMix {
                        DeckSectionTitle(text: item.title)
                        if player.accountPreviewLoading {
                            ProgressView()
                        } else if let error = player.accountPreviewError {
                            Text(error).foregroundColor(Theme.alert)
                            Button("再読み込み") { player.loadAccountMixPreview(item) }
                        } else {
                            Button("すべて再生") { player.playAccountPreview(startingAt: 0) }
                                .foregroundColor(Theme.accent)
                            if !player.accountPreview.isEmpty {
                                Button("プレイリストに保存") {
                                    player.confirmPlaylistImport(PlaylistImportRequest(
                                        sourceID: "account:" + item.id, title: item.title, videos: player.accountPreview
                                    ), download: false)
                                }
                                .foregroundColor(Theme.accent)
                            }
                            ForEach(Array(player.accountPreview.enumerated()), id: \.offset) { index, video in
                                YouTubeCollectionTrackRow(video: video, player: player) {
                                    player.playAccountPreview(startingAt: index)
                                }
                            }
                        }
                    } else if let shelf = expandedShelf {
                        DeckSectionTitle(text: shelf)
                        ForEach(visibleAccountMixes.filter { $0.shelfTitle == shelf }) { mix in
                            Button(action: { openHomeItem(mix) }) {
                                HStack {
                                    accountMixThumbnail(mix)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(mix.title).foregroundColor(.white)
                                        Text(mix.subtitle).foregroundColor(Theme.secondaryText)
                                    }
                                    Spacer()
                                }
                                .padding(.vertical, 4)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
        .padding(16)
        .background(Theme.background.ignoresSafeArea())
    }

    private func accountMixThumbnail(_ mix: AccountMix, size: CGFloat = 42) -> some View {
        Group {
            if let text = mix.thumbnailURL, let url = URL(string: text) {
                AsyncImage(url: url, scale: 1.0, content: { image in
                    image.resizable().aspectRatio(contentMode: ContentMode.fill)
                }, placeholder: {
                    Rectangle().fill(Theme.cardElevated)
                })
            } else {
                Rectangle().fill(Theme.cardElevated)
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: 5, style: .continuous))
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


/// Shared by home shelves and search results that open a YouTube collection.
struct YouTubeCollectionTrackRow: View {
    let video: YouTubeVideo
    @ObservedObject var player: PlayerModel
    let onPlay: () -> Void
    @State private var choosingPlaylist = false

    var body: some View {
        HStack(spacing: 10) {
            Button(action: onPlay) {
                HStack(spacing: 10) {
                    if let source = video.thumbnailURL, let url = URL(string: source) {
                        AsyncImage(url: url, scale: 1.0, content: { image in
                            image.resizable().aspectRatio(contentMode: ContentMode.fill)
                        }, placeholder: { artworkPlaceholder })
                        .frame(width: 46, height: 46)
                        .clipShape(RoundedRectangle(cornerRadius: 6))
                    } else {
                        artworkPlaceholder.frame(width: 46, height: 46)
                    }
                    VStack(alignment: .leading, spacing: 3) {
                        Text(video.title).foregroundColor(.white).lineLimit(2)
                            .font(.system(size: 13, weight: .semibold))
                        Text(video.channel).foregroundColor(Theme.secondaryText).lineLimit(1)
                            .font(.system(size: 11))
                    }
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain)

            Menu {
                Button("単曲で再生") { player.streamYouTube(video) }
                Button("次に再生") { player.queueYouTube(video, next: true) }
                Button("キューの最後に追加") { player.queueYouTube(video, next: false) }
                Button("プレイリストに追加") {
                    player.reloadPlaylists()
                    choosingPlaylist = true
                }
                Button("ダウンロード") { player.downloadYouTube(video, autoplay: false) }
            } label: {
                Image(systemName: "line.3.horizontal")
                    .foregroundColor(Theme.accent).frame(width: 44, height: 44)
            }
            .accessibilityLabel("曲の操作")
        }
        .padding(.vertical, 4)
        .sheet(isPresented: $choosingPlaylist) {
            VStack(alignment: .leading, spacing: 12) {
                DeckSectionTitle(text: "プレイリストに追加")
                if player.playlists.isEmpty {
                    Text("プレイリストがありません").foregroundColor(Theme.secondaryText)
                }
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        ForEach(player.playlists) { playlist in
                            Button(playlist.name) {
                                player.saveYouTubeToPlaylist(video, playlist: playlist)
                                choosingPlaylist = false
                            }
                            .foregroundColor(.white)
                        }
                    }
                }
                Button("閉じる") { choosingPlaylist = false }.foregroundColor(Theme.accent)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.background)
        }
    }

    private var artworkPlaceholder: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 6).fill(Theme.cardElevated)
            Image(systemName: "music.note").foregroundColor(Theme.secondaryText)
        }
    }
}
