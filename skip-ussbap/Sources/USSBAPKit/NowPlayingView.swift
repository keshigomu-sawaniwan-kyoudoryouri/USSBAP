import SwiftUI

struct NowPlayingView: View {
    @ObservedObject var player: PlayerModel
    @Environment(\.dismiss) private var dismiss

    @State private var seekValue: Double = 0
    @State private var isSeeking = false
    @State private var showPlaybackSettings = false
    @State private var showUpNext = false
    @State private var upNextTab: UpNextTab = .queue

    var body: some View {
        ZStack {
            Group {
                if let track = player.current {
                    content(track)
                } else {
                    emptyState
                }
            }

            if showUpNext {
                UpNextPanel(player: player, tab: $upNextTab) {
                    closeUpNext()
                }
                .transition(.move(edge: .bottom))
                .zIndex(1)
            }
        }
        .animation(.easeInOut(duration: 0.22), value: showUpNext)
        .interactiveDismissDisabled(showUpNext)
        .preferredColorScheme(.dark)
        .onAppear {
            seekValue = player.position
        }
        .onChange(of: player.position) { newValue in
            if !isSeeking {
                seekValue = newValue
            }
        }
        .sheet(isPresented: $showPlaybackSettings) {
            PlaybackSettingsView(player: player)
        }
    }


    private func openUpNext(_ tab: UpNextTab) {
        upNextTab = tab
        withAnimation(Animation.easeInOut(duration: 0.22)) {
            showUpNext = true
        }
    }

    private func closeUpNext() {
        withAnimation(Animation.easeInOut(duration: 0.22)) {
            showUpNext = false
        }
    }

    private func content(_ track: Track) -> some View {
        GeometryReader { geo in
            let artSide = min(geo.size.width - 32, geo.size.height * 0.46)

            VStack(spacing: 0) {
                topBar

                Spacer(minLength: 4)

                ArtworkView(track: track, size: artSide, corner: 2)
                    .padding(.horizontal, 16)

                Spacer(minLength: 10)

                Text(track.formatLine)
                    .font(.system(size: 10, weight: .medium, design: .monospaced))
                    .tracking(0.2)
                    .foregroundColor(Theme.secondaryText)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)

                Text(track.title)
                    .font(.system(size: 25, weight: .bold))
                    .foregroundColor(.white)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .padding(.top, 8)
                    .padding(.horizontal, 20)

                Text(track.artist)
                    .font(.system(size: 14))
                    .foregroundColor(Theme.secondaryText)
                    .lineLimit(1)
                    .padding(.top, 2)

                Spacer(minLength: 8)

                seekBar

                Spacer(minLength: 6)

                HStack(spacing: 0) {
                    Spacer()
                    TransportButton(system: "backward.end.fill", size: 22) {
                        player.previous()
                        seekValue = 0
                    }
                    Spacer()
                    PlayPauseCircle(player: player, diameter: 68)
                    Spacer()
                    TransportButton(system: "forward.end.fill", size: 22) {
                        player.next()
                        seekValue = 0
                    }
                    Spacer()
                }

                Spacer(minLength: 10)

                bottomBar
                    .padding(.bottom, 4)
            }
            .padding(.top, 4)
            .simultaneousGesture(
                DragGesture(minimumDistance: 8)
                    .onChanged { value in
                        guard !showUpNext else { return }

                        let dx = value.translation.width
                        let dy = value.translation.height

                        // Swipe down anywhere closes the player, like Settings.
                        if dy > 50, abs(dy) > abs(dx) * 0.8 {
                            dismiss()
                            return
                        }

                        guard dy < -22, abs(dy) > abs(dx) * 0.7 else { return }

                        // Left half opens the queue, right half opens lyrics.
                        let target: UpNextTab = value.startLocation.x < geo.size.width / 2
                            ? .queue
                            : .lyrics
                        openUpNext(target)
                    }
            )
        }
        .background(Theme.background.ignoresSafeArea())
    }

    private var emptyState: some View {
        ZStack {
            Theme.background.ignoresSafeArea()

            VStack(spacing: 12) {
                Text("再生できる曲がありません")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)

                Button("閉じる") {
                    dismiss()
                }
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(Theme.accent)
            }
        }
    }

    // MARK: Top

    private var topBar: some View {
        HStack(spacing: 10) {
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)

            Spacer(minLength: 0)

            HStack(spacing: 16) {
                Button {
                    player.repeatEnabled.toggle()
                } label: {
                    Text("REPEAT")
                        .font(.system(size: 10, weight: .semibold, design: .monospaced))
                        .tracking(0.8)
                        .foregroundColor(player.repeatEnabled ? Theme.accent : .white)
                }
                .buttonStyle(.plain)
            }

            Spacer(minLength: 0)

            if let videoID = player.current?.videoID {
                Button {
                    player.downloadCurrentYouTube()
                } label: {
                    Image(systemName: player.downloadProgress[videoID] == nil
                          ? "arrow.down.circle"
                          : "arrow.down.circle.fill")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(player.downloadProgress[videoID] == nil ? .white : Theme.accent)
                        .frame(width: 36, height: 44)
                }
                .buttonStyle(.plain)
                .disabled(player.downloadProgress[videoID] != nil)
                .accessibilityLabel(player.downloadProgress[videoID] == nil
                                    ? "ダウンロード"
                                    : "ダウンロード中")
            }

            Menu {
                if let videoID = player.current?.videoID {
                    Button {
                        player.downloadCurrentYouTube()
                    } label: {
                        if let progress = player.downloadProgress[videoID] {
                            Label("ダウンロード中 \(Int(progress * 100))%", systemImage: "arrow.down.circle")
                        } else {
                            Label("ダウンロード", systemImage: "arrow.down.circle")
                        }
                    }
                    .disabled(player.downloadProgress[videoID] != nil)
                } else {
                    Button {} label: {
                        Label("ダウンロード", systemImage: "arrow.down.circle")
                    }
                    .disabled(true)
                }

                Button {
                    openUpNext(.lyrics)
                } label: {
                    Label("歌詞", systemImage: "text.quote")
                }

                Divider()

                Button {
                    openYouTube()
                } label: {
                    Label("YouTubeで開く", systemImage: "play.rectangle")
                }

                Button {
                    showPlaybackSettings = true
                } label: {
                    Label("再生設定", systemImage: "slider.horizontal.3")
                }

                Button {
                    openUpNext(.queue)
                } label: {
                    Label("次のコンテンツ", systemImage: "list.bullet")
                }
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 44, height: 44)
            }
        }
        .padding(.horizontal, 8)
        .frame(height: 46)
    }

    // MARK: Seek

    private var seekBar: some View {
        VStack(spacing: 6) {
            GeometryReader { geo in
                let width = max(geo.size.width, 1)
                let duration = max(player.duration, 1)
                let progress = min(max(seekValue / duration, 0), 1)

                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(Color.white.opacity(0.16))
                        .frame(height: 3)

                    Capsule()
                        .fill(Theme.accent)
                        .frame(width: width * progress, height: 3)

                    Circle()
                        .fill(Color.white)
                        .frame(width: 12, height: 12)
                        .shadow(color: .black.opacity(0.35), radius: 3)
                        .offset(x: width * progress - 6)
                }
                .frame(maxHeight: .infinity, alignment: .center)
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            isSeeking = true
                            let ratio = min(max(value.location.x / width, 0), 1)
                            seekValue = duration * Double(ratio)
                        }
                        .onEnded { _ in
                            player.seek(to: seekValue)
                            isSeeking = false
                        }
                )
            }
            .frame(height: 18)

            HStack {
                Text(TimeFormat.text(seekValue))
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundColor(Theme.secondaryText)
                Spacer()
                Text(player.playbackDurationText)
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundColor(Theme.secondaryText)
            }
        }
        .padding(.horizontal, 22)
    }

    // MARK: Bottom

    /// Pull-up handle for the "次のコンテンツ" panel. Tapping opens it too,
    /// because a hidden gesture alone is hard to discover.
    private var bottomBar: some View {
        VStack(spacing: 4) {
            Image(systemName: "chevron.up")
                .font(.system(size: 11, weight: .bold))
            Text("次のコンテンツ")
                .font(.system(size: 11, weight: .medium))
        }
        .foregroundColor(Theme.secondaryText)
        .frame(maxWidth: .infinity)
        .frame(height: 46)
        .onTapGesture { _ in
            openUpNext(.queue)
        }
    }

    private func openYouTube() {
        player.openInYouTube()
    }
}

// MARK: - Up next

enum UpNextTab: String, CaseIterable, Identifiable {
    case queue = "キュー"
    case lyrics = "歌詞"

    var id: String { rawValue }
}

/// The YouTube Music style panel that slides up over the player: a compact
/// now playing bar, the queue / lyrics tabs, and either the queue list or
/// fetched lyrics (synced LRC when available).
struct UpNextPanel: View {
    @State private var queueDragIndex: Int?
    @State private var queueDragDistance: Double = 0

    @ObservedObject var player: PlayerModel
    @Binding var tab: UpNextTab
    let onClose: () -> Void

    @State private var followsLyrics = true
    @State private var dragOffset: CGFloat = 0

    var body: some View {
        VStack(spacing: 0) {
            header
            tabBar
            content
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(Theme.background.ignoresSafeArea())
        .offset(y: dragOffset)
        .simultaneousGesture(
            DragGesture(minimumDistance: 30)
                .onEnded { value in
                    let dx = value.translation.width
                    let dy = value.translation.height
                    guard abs(dx) > 36, abs(dx) > abs(dy) * 0.8 else { return }

                    withAnimation(.easeOut(duration: 0.18)) {
                        tab = dx < 0 ? .lyrics : .queue
                    }
                }
        )
        .preferredColorScheme(.dark)
        .onAppear {
            if tab == .lyrics { player.loadLyrics() }
        }
        .onChange(of: tab) { newTab in
            if newTab == .lyrics { player.loadLyrics() }
        }
        .onChange(of: player.current?.id) { _ in
            if tab == .lyrics { player.loadLyrics() }
        }
    }

    // MARK: Header

    private var header: some View {
        VStack(spacing: 0) {
            ZStack {
                Capsule()
                    .fill(Theme.hairline)
                    .frame(width: 40, height: 4)

                HStack {
                    Spacer()
                    Button(action: onClose) {
                        Image(systemName: "chevron.down")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(Theme.secondaryText)
                            .frame(width: 34, height: 26)
                    }
                    .buttonStyle(.plain)
                    .padding(.trailing, 12)
                }
            }
            .padding(.top, 8)
            .padding(.bottom, 6)

            if let track = player.current {
                HStack(spacing: 12) {
                    ArtworkView(track: track, size: 44, corner: 4)

                    VStack(alignment: .leading, spacing: 3) {
                        Text(track.title)
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                            .lineLimit(1)
                        Text(track.artist)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                    }

                    Spacer(minLength: 4)

                    Button {
                        player.togglePlay()
                    } label: {
                        Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)

                    Button {
                        player.next()
                    } label: {
                        Image(systemName: "forward.fill")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 6)
            }
        }
        .gesture(
            DragGesture(minimumDistance: 8)
                .onChanged { value in
                    dragOffset = max(0.0, value.translation.height)
                }
                .onEnded { value in
                    if dragOffset > 44 || value.predictedEndTranslation.height > 110 {
                        dragOffset = 0
                        onClose()
                    } else {
                        withAnimation(.easeOut(duration: 0.18)) {
                            dragOffset = 0
                        }
                    }
                }
        )
    }

    // MARK: Tabs

    private var tabBar: some View {
        HStack(spacing: 8) {
            ForEach(UpNextTab.allCases) { item in
                Button {
                    withAnimation(.easeOut(duration: 0.15)) {
                        tab = item
                    }
                } label: {
                    ZStack {
                        Capsule().fill(tab == item ? Theme.tabPill : Color.clear)
                        Text(item.rawValue)
                            .font(.system(size: 13, weight: tab == item ? .semibold : .medium))
                            .foregroundColor(tab == item ? Color.white : Theme.secondaryText)
                    }
                    .frame(height: 34)
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 10)
    }

    // MARK: Content

    @ViewBuilder
    private var content: some View {
        switch tab {
        case .queue:
            queueList
        case .lyrics:
            lyricsView
        }
    }

    private var queueList: some View {
        VStack(spacing: 0) {
            HStack {
                if player.canUndoQueueRemoval {
                    Button("削除を元に戻す") { player.undoQueueRemoval() }
                        .foregroundColor(Theme.accent)
                }
                Spacer()
                Menu {
                    Button("15分") { player.setSleepTimer(minutes: 15) }
                    Button("30分") { player.setSleepTimer(minutes: 30) }
                    Button("60分") { player.setSleepTimer(minutes: 60) }
                    Button("この曲の終わり") { player.setSleepTimer(minutes: -1) }
                    if player.sleepTimerLabel != nil {
                        Button("タイマーを解除") { player.setSleepTimer(minutes: 0) }
                    }
                } label: {
                    Label(player.sleepTimerLabel ?? "スリープタイマー", systemImage: "moon")
                        .foregroundColor(Theme.accent)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)

            ScrollView(showsIndicators: false) {
                LazyVStack(spacing: 0) {
                    if player.queueTracks.isEmpty {
                        Text("キューは空です")
                            .foregroundColor(Theme.secondaryText)
                            .padding(.top, 40)
                    }
                    ForEach(Array(player.queueTracks.enumerated()), id: \.offset) { offset, track in
                        if offset < player.queueIndices.count {
                            let index = player.queueIndices[offset]
                            let dragIndex = queueDragIndex ?? -1
                            let target = dragIndex >= 0 ? queueDestination(dragIndex, distance: queueDragDistance) : -1
                            let markerAbove = target == index && dragIndex > index
                            let markerBelow = target == index && dragIndex < index
                            VStack(spacing: 0) {
                                queueRow(index: index, track: track)
                                    .background(queueDragIndex == index ? Theme.cardElevated : Color.clear)
                                    .offset(y: queueDragIndex == index ? CGFloat(queueDragDistance) : 0.0)
                                Rectangle().fill(markerBelow ? Theme.accent : Theme.hairline)
                                    .frame(height: 1).padding(.leading, markerBelow ? 16.0 : 68.0)
                            }
                            .overlay(alignment: .top) {
                                if markerAbove { Rectangle().fill(Theme.accent).frame(height: 2).padding(.horizontal, 16) }
                            }
                            .zIndex(queueDragIndex == index ? 1.0 : 0.0)
                        }
                    }
                }
                .padding(.bottom, 24)
            }
        }
    }

    private func queueRow(index: Int, track: Track) -> some View {
        let isCurrent = index == player.queueCurrentIndex
        return HStack(spacing: 10) {
            if index > player.queueCurrentIndex {
                #if SKIP
                ComposeView { _ in
                    QueueReorderHandle(onMove: { distance in
                        queueDragIndex = index
                        queueDragDistance = distance
                    }, onFinish: { dropped in
                        if dropped { moveQueueRow(index, distance: queueDragDistance) }
                        queueDragIndex = nil
                        queueDragDistance = 0
                    })
                }
                .frame(width: 44, height: 44)
                #else
                Image(systemName: "line.3.horizontal")
                    .frame(width: 44, height: 44)
                    .gesture(DragGesture().onEnded { value in
                        moveQueueRow(index, distance: Double(value.translation.height))
                    })
                #endif
            } else {
                Color.clear.frame(width: 44, height: 1)
            }
            Button(action: { player.jumpToQueueItem(at: index) }) {
                HStack(spacing: 12) {
                    ArtworkView(track: track, size: 40, corner: 3)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(track.title)
                            .font(.system(size: 14, weight: isCurrent ? .semibold : .regular))
                            .foregroundColor(isCurrent ? Theme.accent : .white)
                            .lineLimit(1)
                        Text(track.artist)
                            .font(.system(size: 11))
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 4)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain)
            if index > player.queueCurrentIndex {
                Menu {
                    if index > player.queueCurrentIndex + 1 {
                        Button("次に移動") {
                            player.moveQueueItem(from: index, to: player.queueCurrentIndex + 1)
                        }
                        Button("1つ上へ") { player.moveQueueItem(from: index, to: index - 1) }
                    }
                    if index < (player.queueIndices.last ?? index) {
                        Button("1つ下へ") { player.moveQueueItem(from: index, to: index + 1) }
                    }
                    Button("キューから削除", role: .destructive) { player.removeQueueItem(at: index) }
                } label: {
                    Image(systemName: "ellipsis").frame(width: 44, height: 44)
                        .foregroundColor(Theme.secondaryText)
                }
                .accessibilityLabel("キューの操作")
            } else if isCurrent {
                Image(systemName: "speaker.wave.2.fill").foregroundColor(Theme.accent)
            }
        }
        .padding(.horizontal, 16)
        .frame(height: 60)
    }

    private func queueDestination(_ index: Int, distance: Double) -> Int {
        let upcoming = player.queueIndices.filter { $0 > player.queueCurrentIndex }
        guard let row = upcoming.firstIndex(of: index) else { return index }
        let offset = Int((distance / 61.0).rounded())
        let destination = min(max(row + offset, 0), upcoming.count - 1)
        return upcoming[destination]
    }

    private func moveQueueRow(_ index: Int, distance: Double) {
        let destination = queueDestination(index, distance: distance)
        if destination != index { player.moveQueueItem(from: index, to: destination) }
    }

    @ViewBuilder
    private var lyricsView: some View {
        switch player.lyricsState {
        case .idle, .loading:
            lyricsLoading
        case .notFound:
            lyricsMessage(
                icon: "text.magnifyingglass",
                title: "歌詞が見つかりませんでした",
                detail: "LRCLIB / lyrics.ovh にこの曲の歌詞が登録されていないようです。",
                showsRetry: true
            )
        case .failed(let message):
            lyricsMessage(
                icon: "wifi.exclamationmark",
                title: "歌詞を取得できませんでした",
                detail: message,
                showsRetry: true
            )
        case .loaded:
            if let lyrics = player.lyrics {
                lyricsBody(lyrics)
            } else {
                lyricsLoading
            }
        }
    }

    private var lyricsLoading: some View {
        VStack(spacing: 12) {
            ProgressView()
                .tint(Theme.accent)

            Text("歌詞を検索中…")
                .font(.system(size: 12))
                .foregroundColor(Theme.secondaryText)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.bottom, 40)
    }

    private func lyricsMessage(icon: String, title: String, detail: String, showsRetry: Bool) -> some View {
        VStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 26, weight: .light))
                .foregroundColor(Theme.tertiaryText)

            Text(title)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(.white)

            Text(detail)
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)

            if showsRetry {
                Button {
                    player.loadLyrics(force: true)
                } label: {
                    ZStack {
                        Capsule().fill(Theme.accent)
                        Text("再取得")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(Color.black.opacity(0.92))
                            .padding(.horizontal, 18)
                    }
                    .frame(height: 34)
                }
                .buttonStyle(.plain)
                .padding(.top, 6)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 32)
        .padding(.bottom, 40)
    }

    private func lyricsBody(_ lyrics: LyricsResult) -> some View {
        return VStack(spacing: 0) {
            ScrollViewReader { proxy in
                VStack(spacing: 0) {
                    if lyrics.isSynced && !followsLyrics {
                        Button("現在の歌詞へ") {
                            followsLyrics = true
                            if currentLyricIndex >= 0 { proxy.scrollTo(currentLyricIndex, anchor: .center) }
                        }
                        .foregroundColor(Theme.accent)
                        .padding(.vertical, 8)
                    }
                ScrollView(showsIndicators: false) {
                    // LazyVStack (not VStack): only lazy containers register
                    // ScrollViewReader scrollTo on the Android backend.
                    LazyVStack(alignment: .leading, spacing: lyrics.isSynced ? 16.0 : 10.0) {
                        if lyrics.isSynced {
                            ForEach(Array(lyrics.lines.enumerated()), id: \.offset) { index, line in
                                lyricLine(index: index, line: line)
                                    .id(index)
                            }
                        } else {
                            Text(lyrics.text)
                                .font(.system(size: player.lyricsFontSize - 1))
                                .lineSpacing(6)
                                .foregroundColor(.white.opacity(0.92))
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }

                        Color.clear.frame(height: 72)
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 10)
                }
                .simultaneousGesture(DragGesture(minimumDistance: 12).onChanged { value in
                    if abs(value.translation.height) > abs(value.translation.width) {
                        followsLyrics = false
                    }
                })
                .onAppear {
                    guard lyrics.isSynced, currentLyricIndex >= 0 else { return }
                    proxy.scrollTo(currentLyricIndex, anchor: .center)
                }
                .onChange(of: currentLyricIndex) { index in
                    guard lyrics.isSynced, followsLyrics, index >= 0 else { return }
                    withAnimation(.easeOut(duration: 0.25)) {
                        proxy.scrollTo(index, anchor: .center)
                    }
                }
                }
                .onChange(of: player.current?.id) { _ in followsLyrics = true }
            }

            HStack(spacing: 6) {
                Text("LYRICS · \(lyrics.source.uppercased())")
                    .font(.system(size: 9, design: .monospaced))
                    .foregroundColor(Theme.tertiaryText)

                Spacer()

                if !lyrics.isSynced {
                    Text("時間同期なし")
                        .font(.system(size: 9, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 10)
        }
    }

    private func lyricLine(index: Int, line: LyricsLine) -> some View {
        let isCurrent = index == currentLyricIndex
        let base = player.lyricsFontSize

        return Button {
            followsLyrics = true
            player.seek(to: line.time)
        } label: {
            Text(line.text)
                .font(.system(size: isCurrent ? base + 2.0 : base, weight: isCurrent ? .semibold : .regular))
                .foregroundColor(isCurrent ? .white : Theme.secondaryText.opacity(0.75))
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .buttonStyle(.plain)
    }

    private var currentLyricIndex: Int {
        guard let lines = player.lyrics?.lines, !lines.isEmpty else { return -1 }
        let position = player.position
        var index = -1
        for (offset, line) in lines.enumerated() where line.time <= position + 0.15 {
            index = offset
        }
        return index
    }
}
