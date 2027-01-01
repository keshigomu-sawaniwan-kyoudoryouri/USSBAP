package ussbapkit.module

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import skip.lib.*
import skip.lib.Array

import skip.ui.*
import skip.foundation.*
import skip.model.*

internal class NowPlayingView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    private lateinit var dismiss: DismissAction

    private var seekValue: Double
        get() = _seekValue.wrappedValue
        set(newValue) {
            _seekValue.wrappedValue = newValue
        }
    private var _seekValue: skip.ui.State<Double>
    private var isSeeking: Boolean
        get() = _isSeeking.wrappedValue
        set(newValue) {
            _isSeeking.wrappedValue = newValue
        }
    private var _isSeeking: skip.ui.State<Boolean>
    private var showPlaybackSettings: Boolean
        get() = _showPlaybackSettings.wrappedValue
        set(newValue) {
            _showPlaybackSettings.wrappedValue = newValue
        }
    private var _showPlaybackSettings: skip.ui.State<Boolean>
    private var showUpNext: Boolean
        get() = _showUpNext.wrappedValue
        set(newValue) {
            _showUpNext.wrappedValue = newValue
        }
    private var _showUpNext: skip.ui.State<Boolean>
    private var upNextTab: UpNextTab
        get() = _upNextTab.wrappedValue
        set(newValue) {
            _upNextTab.wrappedValue = newValue
        }
    private var _upNextTab: skip.ui.State<UpNextTab>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ZStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Group { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            linvokeComposable l@{
                                val matchtarget_0 = player.current
                                if (matchtarget_0 != null) {
                                    val track = matchtarget_0
                                    return@l content(track).Compose(composectx)
                                } else {
                                    return@l emptyState.Compose(composectx)
                                }
                            }
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    if (showUpNext) {
                        UpNextPanel(player = player, tab = Binding({ _upNextTab.wrappedValue }, { it -> _upNextTab.wrappedValue = it })) { -> closeUpNext() }
                            .transition(AnyTransition.move(edge = Edge.bottom))
                            .zIndex(1.0).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .animation(Animation.easeInOut(duration = 0.22), value = showUpNext)
            .interactiveDismissDisabled(showUpNext)
            .preferredColorScheme(ColorScheme.dark)
            .onAppear { -> seekValue = player.position }
            .onChange(of = player.position) { newValue ->
                if (!isSeeking) {
                    seekValue = newValue
                }
            }
            .sheet(isPresented = Binding({ _showPlaybackSettings.wrappedValue }, { it -> _showPlaybackSettings.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    PlaybackSettingsView(player = player).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedseekValue by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Double>, Any>) { mutableStateOf(_seekValue) }
        _seekValue = rememberedseekValue

        val rememberedisSeeking by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_isSeeking) }
        _isSeeking = rememberedisSeeking

        val rememberedshowPlaybackSettings by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showPlaybackSettings) }
        _showPlaybackSettings = rememberedshowPlaybackSettings

        val rememberedshowUpNext by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showUpNext) }
        _showUpNext = rememberedshowUpNext

        val rememberedupNextTab by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<UpNextTab>, Any>) { mutableStateOf(_upNextTab) }
        _upNextTab = rememberedupNextTab

        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }


    private fun openUpNext(tab: UpNextTab) {
        upNextTab = tab
        withAnimation(Animation.easeInOut(duration = 0.22)) { -> showUpNext = true }
    }

    private fun closeUpNext() {
        withAnimation(Animation.easeInOut(duration = 0.22)) { -> showUpNext = false }
    }

    private fun content(track: Track): View {
        return GeometryReader { geo ->
            ComposeBuilder { composectx: ComposeContext ->
                val artSide = min(geo.size.width - 32, geo.size.height * 0.46)

                VStack(spacing = 0.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        topBar.Compose(composectx)

                        Spacer(minLength = 4.0).Compose(composectx)

                        ArtworkView(track = track, size = artSide, corner = 2.0)
                            .padding(Edge.Set.horizontal, 16.0).Compose(composectx)

                        Spacer(minLength = 10.0).Compose(composectx)

                        Text(track.formatLine)
                            .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                            .tracking(0.2)
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7).Compose(composectx)

                        Text(track.title)
                            .font(Font.system(size = 25.0, weight = Font.Weight.bold))
                            .foregroundColor(Color.white)
                            .multilineTextAlignment(TextAlignment.center)
                            .lineLimit(2)
                            .minimumScaleFactor(0.7)
                            .padding(Edge.Set.top, 8.0)
                            .padding(Edge.Set.horizontal, 20.0).Compose(composectx)

                        Text(track.artist)
                            .font(Font.system(size = 14.0))
                            .foregroundColor(Theme.secondaryText)
                            .lineLimit(1)
                            .padding(Edge.Set.top, 2.0).Compose(composectx)

                        Spacer(minLength = 8.0).Compose(composectx)

                        seekBar.Compose(composectx)

                        Spacer(minLength = 6.0).Compose(composectx)

                        HStack(spacing = 0.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Spacer().Compose(composectx)
                                TransportButton(system = "backward.end.fill", size = 22.0) { ->
                                    player.previous()
                                    seekValue = 0.0
                                }.Compose(composectx)
                                Spacer().Compose(composectx)
                                PlayPauseCircle(player = player, diameter = 68.0).Compose(composectx)
                                Spacer().Compose(composectx)
                                TransportButton(system = "forward.end.fill", size = 22.0) { ->
                                    player.next()
                                    seekValue = 0.0
                                }.Compose(composectx)
                                Spacer().Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer(minLength = 10.0).Compose(composectx)

                        bottomBar
                            .padding(Edge.Set.bottom, 4.0).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.top, 4.0)
                .simultaneousGesture(DragGesture(minimumDistance = 8.0)
                    .onChanged l@{ value ->
                        if (showUpNext) {
                            return@l
                        }

                        val dx = value.translation.width
                        val dy = value.translation.height

                        // Swipe down anywhere closes the player, like Settings.
                        if ((dy > 50) && (abs(dy) > abs(dx) * 0.8)) {
                            dismiss()
                            return@l
                        }
                        if ((dy >= -22) || (abs(dy) <= abs(dx) * 0.7)) {
                            return@l
                        }

                        // Left half opens the queue, right half opens lyrics.
                        val target: UpNextTab = if (value.startLocation.x < geo.size.width / 2) UpNextTab.queue else UpNextTab.lyrics
                        openUpNext(target)
                    }).Compose(composectx)
                ComposeResult.ok
            }
        }
        .background(Theme.background.ignoresSafeArea())
    }

    private val emptyState: View
        get() {
            return ZStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Theme.background.ignoresSafeArea().Compose(composectx)

                    VStack(spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(LocalizedStringKey(stringLiteral = "再生できる曲がありません"))
                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white).Compose(composectx)

                            Button(LocalizedStringKey(stringLiteral = "閉じる")) { -> dismiss() }
                                .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                .foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    // MARK: Top

    private val topBar: View
        get() {
            return HStack(spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> dismiss() }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "xmark")
                                .font(Font.system(size = 16.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 44.0, height = 44.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer(minLength = 0.0).Compose(composectx)

                    HStack(spacing = 16.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(action = { -> player.repeatEnabled = !player.repeatEnabled }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "REPEAT"))
                                        .font(Font.system(size = 10.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                                        .tracking(0.8)
                                        .foregroundColor(if (player.repeatEnabled) Theme.accent else Color.white).Compose(composectx)
                                    ComposeResult.ok
                                }
                            })
                            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Spacer(minLength = 0.0).Compose(composectx)

                    player.current?.videoID?.let { videoID ->
                        Button(action = { -> player.downloadCurrentYouTube() }, label = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Image(systemName = if (player.downloadProgress[videoID] == null) "arrow.down.circle" else "arrow.down.circle.fill")
                                    .font(Font.system(size = 18.0, weight = Font.Weight.semibold))
                                    .foregroundColor(if (player.downloadProgress[videoID] == null) Color.white else Theme.accent)
                                    .frame(width = 36.0, height = 44.0).Compose(composectx)
                                ComposeResult.ok
                            }
                        })
                        .buttonStyle(PlainButtonStyle.plain)
                        .disabled(player.downloadProgress[videoID] != null)
                        .accessibilityLabel(if (player.downloadProgress[videoID] == null) "ダウンロード" else "ダウンロード中").Compose(composectx)
                    }

                    Menu(content = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            val matchtarget_1 = player.current?.videoID
                            if (matchtarget_1 != null) {
                                val videoID = matchtarget_1
                                Button(action = { -> player.downloadCurrentYouTube() }, label = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        linvokeComposable l@{
                                            val matchtarget_2 = player.downloadProgress[videoID]
                                            if (matchtarget_2 != null) {
                                                val progress = matchtarget_2
                                                return@l Label({
                                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                                    str.appendLiteral("ダウンロード中 ")
                                                    str.appendInterpolation(Int(progress * 100))
                                                    str.appendLiteral("%")
                                                    LocalizedStringKey(stringInterpolation = str)
                                                }(), systemImage = "arrow.down.circle").Compose(composectx)
                                            } else {
                                                return@l Label(LocalizedStringKey(stringLiteral = "ダウンロード"), systemImage = "arrow.down.circle").Compose(composectx)
                                            }
                                        }
                                        ComposeResult.ok
                                    }
                                })
                                .disabled(player.downloadProgress[videoID] != null).Compose(composectx)
                            } else {
                                Button(action = { ->  }, label = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Label(LocalizedStringKey(stringLiteral = "ダウンロード"), systemImage = "arrow.down.circle").Compose(composectx)
                                        ComposeResult.ok
                                    }
                                })
                                .disabled(true).Compose(composectx)
                            }

                            Button(action = { -> openUpNext(UpNextTab.lyrics) }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Label(LocalizedStringKey(stringLiteral = "歌詞"), systemImage = "text.quote").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)

                            Divider().Compose(composectx)

                            Button(action = { -> openYouTube() }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Label(LocalizedStringKey(stringLiteral = "YouTubeで開く"), systemImage = "play.rectangle").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)

                            Button(action = { -> showPlaybackSettings = true }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Label(LocalizedStringKey(stringLiteral = "再生設定"), systemImage = "slider.horizontal.3").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)

                            Button(action = { -> openUpNext(UpNextTab.queue) }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Label(LocalizedStringKey(stringLiteral = "次のコンテンツ"), systemImage = "list.bullet").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)
                            ComposeResult.ok
                        }
                    }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "ellipsis")
                                .font(Font.system(size = 18.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 44.0, height = 44.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 8.0)
            .frame(height = 46.0)
        }

    // MARK: Seek

    private val seekBar: View
        get() {
            return VStack(spacing = 6.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    GeometryReader { geo ->
                        ComposeBuilder { composectx: ComposeContext ->
                            val width = max(geo.size.width, 1.0)
                            val duration = max(player.duration, 1.0)
                            val progress = min(max(seekValue / duration, 0.0), 1.0)

                            ZStack(alignment = Alignment.leading) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Capsule()
                                        .fill(Color.white.opacity(0.16))
                                        .frame(height = 3.0).Compose(composectx)

                                    Capsule()
                                        .fill(Theme.accent)
                                        .frame(width = width * progress, height = 3.0).Compose(composectx)

                                    Circle()
                                        .fill(Color.white)
                                        .frame(width = 12.0, height = 12.0)
                                        .shadow(color = Color.black.opacity(0.35), radius = 3.0)
                                        .offset(x = width * progress - 6).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .frame(maxHeight = Double.infinity, alignment = Alignment.center)
                            .gesture(DragGesture(minimumDistance = 0.0)
                                .onChanged { value ->
                                    isSeeking = true
                                    val ratio = min(max(value.location.x / width, 0.0), 1.0)
                                    seekValue = duration * Double(ratio)
                                }
                                .onEnded { _ ->
                                    player.seek(to = seekValue)
                                    isSeeking = false
                                }).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .frame(height = 18.0).Compose(composectx)

                    HStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(TimeFormat.text(seekValue))
                                .font(Font.system(size = 11.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.secondaryText).Compose(composectx)
                            Spacer().Compose(composectx)
                            Text(player.playbackDurationText)
                                .font(Font.system(size = 11.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.secondaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 22.0)
        }

    // MARK: Bottom

    /// Pull-up handle for the "次のコンテンツ" panel. Tapping opens it too,
    /// because a hidden gesture alone is hard to discover.
    private val bottomBar: View
        get() {
            return VStack(spacing = 4.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Image(systemName = "chevron.up")
                        .font(Font.system(size = 11.0, weight = Font.Weight.bold)).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "次のコンテンツ"))
                        .font(Font.system(size = 11.0, weight = Font.Weight.medium)).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .foregroundColor(Theme.secondaryText)
            .frame(maxWidth = Double.infinity)
            .frame(height = 46.0)
            .onTapGesture { _ -> openUpNext(UpNextTab.queue) }
        }

    private fun openYouTube(): Unit = player.openInYouTube()

    private constructor(player: PlayerModel, seekValue: Double = 0.0, isSeeking: Boolean = false, showPlaybackSettings: Boolean = false, showUpNext: Boolean = false, upNextTab: UpNextTab = UpNextTab.queue, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._seekValue = skip.ui.State(seekValue)
        this._isSeeking = skip.ui.State(isSeeking)
        this._showPlaybackSettings = skip.ui.State(showPlaybackSettings)
        this._showUpNext = skip.ui.State(showUpNext)
        this._upNextTab = skip.ui.State(upNextTab)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }
}

// MARK: - Up next

@androidx.annotation.Keep
internal enum class UpNextTab(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
    queue("キュー"),
    lyrics("歌詞");

    override val id: String
        get() = rawValue

    @androidx.annotation.Keep
    companion object: CaseIterableCompanion<UpNextTab> {
        fun init(rawValue: String): UpNextTab? {
            return when (rawValue) {
                "キュー" -> UpNextTab.queue
                "歌詞" -> UpNextTab.lyrics
                else -> null
            }
        }

        override val allCases: Array<UpNextTab>
            get() = arrayOf(queue, lyrics)
    }
}

internal fun UpNextTab(rawValue: String): UpNextTab? = UpNextTab.init(rawValue = rawValue)

/// The YouTube Music style panel that slides up over the player: a compact
/// now playing bar, the queue / lyrics tabs, and either the queue list or
/// fetched lyrics (synced LRC when available).
internal class UpNextPanel: View {
    private var queueDragIndex: Int?
        get() = _queueDragIndex.wrappedValue
        set(newValue) {
            _queueDragIndex.wrappedValue = newValue
        }
    private var _queueDragIndex: skip.ui.State<Int?> = skip.ui.State(null)
    private var queueDragDistance: Double
        get() = _queueDragDistance.wrappedValue
        set(newValue) {
            _queueDragDistance.wrappedValue = newValue
        }
    private var _queueDragDistance: skip.ui.State<Double>

    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var tab: UpNextTab
        get() = _tab.wrappedValue
        set(newValue) {
            _tab.wrappedValue = newValue
        }
    internal var _tab: Binding<UpNextTab>
    internal val onClose: () -> Unit

    private var followsLyrics: Boolean
        get() = _followsLyrics.wrappedValue
        set(newValue) {
            _followsLyrics.wrappedValue = newValue
        }
    private var _followsLyrics: skip.ui.State<Boolean>
    private var dragOffset: Double
        get() = _dragOffset.wrappedValue
        set(newValue) {
            _dragOffset.wrappedValue = newValue
        }
    private var _dragOffset: skip.ui.State<Double>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            VStack(spacing = 0.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    header.Compose(composectx)
                    tabBar.Compose(composectx)
                    content().Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(maxWidth = Double.infinity, maxHeight = Double.infinity, alignment = Alignment.top)
            .background(Theme.background.ignoresSafeArea())
            .offset(y = dragOffset)
            .simultaneousGesture(DragGesture(minimumDistance = 30.0)
                .onEnded l@{ value ->
                    val dx = value.translation.width
                    val dy = value.translation.height
                    if ((abs(dx) <= 36) || (abs(dx) <= abs(dy) * 0.8)) {
                        return@l
                    }

                    withAnimation(Animation.easeOut(duration = 0.18)) { -> tab = if (dx < 0) UpNextTab.lyrics else UpNextTab.queue }
                })
            .preferredColorScheme(ColorScheme.dark)
            .onAppear { ->
                if (tab == UpNextTab.lyrics) {
                    player.loadLyrics()
                }
            }
            .onChange(of = tab) { newTab ->
                if (newTab == UpNextTab.lyrics) {
                    player.loadLyrics()
                }
            }
            .onChange(of = player.current?.id) { _ ->
                if (tab == UpNextTab.lyrics) {
                    player.loadLyrics()
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedqueueDragIndex by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Int?>, Any>) { mutableStateOf(_queueDragIndex) }
        _queueDragIndex = rememberedqueueDragIndex

        val rememberedqueueDragDistance by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Double>, Any>) { mutableStateOf(_queueDragDistance) }
        _queueDragDistance = rememberedqueueDragDistance

        val rememberedfollowsLyrics by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_followsLyrics) }
        _followsLyrics = rememberedfollowsLyrics

        val remembereddragOffset by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Double>, Any>) { mutableStateOf(_dragOffset) }
        _dragOffset = remembereddragOffset

        return super.Evaluate(context, options)
    }

    // MARK: Header

    private val header: View
        get() {
            return VStack(spacing = 0.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ZStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Capsule()
                                .fill(Theme.hairline)
                                .frame(width = 40.0, height = 4.0).Compose(composectx)

                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Spacer().Compose(composectx)
                                    Button(action = onClose) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = "chevron.down")
                                                .font(Font.system(size = 12.0, weight = Font.Weight.bold))
                                                .foregroundColor(Theme.secondaryText)
                                                .frame(width = 34.0, height = 26.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .buttonStyle(PlainButtonStyle.plain)
                                    .padding(Edge.Set.trailing, 12.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 8.0)
                    .padding(Edge.Set.bottom, 6.0).Compose(composectx)

                    player.current.sref()?.let { track ->
                        HStack(spacing = 12.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ArtworkView(track = track, size = 44.0, corner = 4.0).Compose(composectx)

                                VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(track.title)
                                            .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                            .foregroundColor(Color.white)
                                            .lineLimit(1).Compose(composectx)
                                        Text(track.artist)
                                            .font(Font.system(size = 11.0))
                                            .foregroundColor(Theme.secondaryText)
                                            .lineLimit(1).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)

                                Spacer(minLength = 4.0).Compose(composectx)

                                Button(action = { -> player.togglePlay() }, label = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Image(systemName = if (player.isPlaying) "pause.fill" else "play.fill")
                                            .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                            .foregroundColor(Color.white)
                                            .frame(width = 40.0, height = 40.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                })
                                .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                                Button(action = { -> player.next() }, label = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Image(systemName = "forward.fill")
                                            .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                            .foregroundColor(Color.white)
                                            .frame(width = 40.0, height = 40.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                })
                                .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .padding(Edge.Set.horizontal, 16.0)
                        .padding(Edge.Set.bottom, 6.0).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .gesture(DragGesture(minimumDistance = 8.0)
                .onChanged { value -> dragOffset = max(0.0, value.translation.height) }
                .onEnded { value ->
                    if (dragOffset > 44 || value.predictedEndTranslation.height > 110) {
                        dragOffset = 0.0
                        onClose()
                    } else {
                        withAnimation(Animation.easeOut(duration = 0.18)) { -> dragOffset = 0.0 }
                    }
                })
        }

    // MARK: Tabs

    private val tabBar: View
        get() {
            return HStack(spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(UpNextTab.allCases) { item ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(action = { ->
                                withAnimation(Animation.easeOut(duration = 0.15)) { -> tab = item }
                            }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ZStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Capsule().fill(if (tab == item) Theme.tabPill else Color.clear).Compose(composectx)
                                            Text(item.rawValue)
                                                .font(Font.system(size = 13.0, weight = if (tab == item) Font.Weight.semibold else Font.Weight.medium))
                                                .foregroundColor(if (tab == item) Color.white else Theme.secondaryText).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .frame(height = 34.0)
                                    .frame(maxWidth = Double.infinity).Compose(composectx)
                                    ComposeResult.ok
                                }
                            })
                            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 16.0)
            .padding(Edge.Set.bottom, 10.0)
        }

    // MARK: Content

    private fun content(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            when (tab) {
                UpNextTab.queue -> queueList.Compose(composectx)
                UpNextTab.lyrics -> lyricsView().Compose(composectx)
            }
            ComposeResult.ok
        }
    }

    private val queueList: View
        get() {
            return VStack(spacing = 0.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            if (player.canUndoQueueRemoval) {
                                Button(LocalizedStringKey(stringLiteral = "削除を元に戻す")) { -> player.undoQueueRemoval() }
                                    .foregroundColor(Theme.accent).Compose(composectx)
                            }
                            Spacer().Compose(composectx)
                            Menu(content = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(LocalizedStringKey(stringLiteral = "15分")) { -> player.setSleepTimer(minutes = 15) }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "30分")) { -> player.setSleepTimer(minutes = 30) }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "60分")) { -> player.setSleepTimer(minutes = 60) }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "この曲の終わり")) { -> player.setSleepTimer(minutes = -1) }.Compose(composectx)
                                    if (player.sleepTimerLabel != null) {
                                        Button(LocalizedStringKey(stringLiteral = "タイマーを解除")) { -> player.setSleepTimer(minutes = 0) }.Compose(composectx)
                                    }
                                    ComposeResult.ok
                                }
                            }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Label(player.sleepTimerLabel ?: "スリープタイマー", systemImage = "moon")
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 16.0)
                    .padding(Edge.Set.vertical, 8.0).Compose(composectx)

                    ScrollView(showsIndicators = false) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            LazyVStack(spacing = 0.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    if (player.queueTracks.isEmpty) {
                                        Text(LocalizedStringKey(stringLiteral = "キューは空です"))
                                            .foregroundColor(Theme.secondaryText)
                                            .padding(Edge.Set.top, 40.0).Compose(composectx)
                                    }
                                    ForEach(Array(player.queueTracks.enumerated()), id = { it.offset }) { (offset, track) ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            if (offset < player.queueIndices.count) {
                                                val index = player.queueIndices[offset]
                                                val dragIndex = queueDragIndex ?: -1
                                                val target = if (dragIndex >= 0) queueDestination(dragIndex, distance = queueDragDistance) else -1
                                                val markerAbove = target == index && dragIndex > index
                                                val markerBelow = target == index && dragIndex < index
                                                VStack(spacing = 0.0) { ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        queueRow(index = index, track = track)
                                                            .background(if (queueDragIndex == index) Theme.cardElevated else Color.clear)
                                                            .offset(y = if (queueDragIndex == index) Double(queueDragDistance) else 0.0).Compose(composectx)
                                                        Rectangle().fill(if (markerBelow) Theme.accent else Theme.hairline)
                                                            .frame(height = 1.0).padding(Edge.Set.leading, if (markerBelow) 16.0 else 68.0).Compose(composectx)
                                                        ComposeResult.ok
                                                    }
                                                }
                                                .overlay(alignment = Alignment.top) { ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        if (markerAbove) {
                                                            Rectangle().fill(Theme.accent).frame(height = 2.0).padding(Edge.Set.horizontal, 16.0).Compose(composectx)
                                                        }
                                                        ComposeResult.ok
                                                    }
                                                }
                                                .zIndex(if (queueDragIndex == index) 1.0 else 0.0).Compose(composectx)
                                            }
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .padding(Edge.Set.bottom, 24.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun queueRow(index: Int, track: Track): View {
        val isCurrent = index == player.queueCurrentIndex
        return HStack(spacing = 10.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                if (index > player.queueCurrentIndex) {
                    ComposeView { _ ->
                        QueueReorderHandle(onMove = { distance ->
                            queueDragIndex = index
                            queueDragDistance = distance
                        }, onFinish = { dropped ->
                            if (dropped) {
                                moveQueueRow(index, distance = queueDragDistance)
                            }
                            queueDragIndex = null
                            queueDragDistance = 0.0
                        })
                    }
                    .frame(width = 44.0, height = 44.0).Compose(composectx)
                } else {
                    Color.clear.frame(width = 44.0, height = 1.0).Compose(composectx)
                }
                Button(action = { -> player.jumpToQueueItem(at = index) }) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        HStack(spacing = 12.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ArtworkView(track = track, size = 40.0, corner = 3.0).Compose(composectx)
                                VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(track.title)
                                            .font(Font.system(size = 14.0, weight = if (isCurrent) Font.Weight.semibold else Font.Weight.regular))
                                            .foregroundColor(if (isCurrent) Theme.accent else Color.white)
                                            .lineLimit(1).Compose(composectx)
                                        Text(track.artist)
                                            .font(Font.system(size = 11.0))
                                            .foregroundColor(Theme.secondaryText)
                                            .lineLimit(1).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                Spacer(minLength = 4.0).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                if (index > player.queueCurrentIndex) {
                    Menu(content = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            if (index > player.queueCurrentIndex + 1) {
                                Button(LocalizedStringKey(stringLiteral = "次に移動")) { -> player.moveQueueItem(from = index, to = player.queueCurrentIndex + 1) }.Compose(composectx)
                                Button(LocalizedStringKey(stringLiteral = "1つ上へ")) { -> player.moveQueueItem(from = index, to = index - 1) }.Compose(composectx)
                            }
                            if (index < (player.queueIndices.last ?: index)) {
                                Button(LocalizedStringKey(stringLiteral = "1つ下へ")) { -> player.moveQueueItem(from = index, to = index + 1) }.Compose(composectx)
                            }
                            Button(LocalizedStringKey(stringLiteral = "キューから削除"), role = ButtonRole.destructive) { -> player.removeQueueItem(at = index) }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "ellipsis").frame(width = 44.0, height = 44.0)
                                .foregroundColor(Theme.secondaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .accessibilityLabel(LocalizedStringKey(stringLiteral = "キューの操作")).Compose(composectx)
                } else if (isCurrent) {
                    Image(systemName = "speaker.wave.2.fill").foregroundColor(Theme.accent).Compose(composectx)
                }
                ComposeResult.ok
            }
        }
        .padding(Edge.Set.horizontal, 16.0)
        .frame(height = 60.0)
    }

    private fun queueDestination(index: Int, distance: Double): Int {
        val upcoming = player.queueIndices.filter { it -> it > player.queueCurrentIndex }
        val row_0 = upcoming.firstIndex(of = index)
        if (row_0 == null) {
            return index
        }
        val offset = Int((distance / 61.0).rounded())
        val destination = min(max(row_0 + offset, 0), upcoming.count - 1)
        return upcoming[destination]
    }

    private fun moveQueueRow(index: Int, distance: Double) {
        val destination = queueDestination(index, distance = distance)
        if (destination != index) {
            player.moveQueueItem(from = index, to = destination)
        }
    }

    private fun lyricsView(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            linvokeComposable l@{
                val matchtarget_3 = player.lyricsState
                when (matchtarget_3) {
                    is LyricsState.IdleCase, is LyricsState.LoadingCase -> return@l lyricsLoading.Compose(composectx)
                    is LyricsState.NotFoundCase -> return@l lyricsMessage(icon = "text.magnifyingglass", title = "歌詞が見つかりませんでした", detail = "LRCLIB / lyrics.ovh にこの曲の歌詞が登録されていないようです。", showsRetry = true).Compose(composectx)
                    is LyricsState.FailedCase -> {
                        val message = matchtarget_3.associated0
                        return@l lyricsMessage(icon = "wifi.exclamationmark", title = "歌詞を取得できませんでした", detail = message, showsRetry = true).Compose(composectx)
                    }
                    is LyricsState.LoadedCase -> {
                        val matchtarget_4 = player.lyrics
                        if (matchtarget_4 != null) {
                            val lyrics = matchtarget_4
                            return@l lyricsBody(lyrics).Compose(composectx)
                        } else {
                            return@l lyricsLoading.Compose(composectx)
                        }
                    }
                }
            }
            ComposeResult.ok
        }
    }

    private val lyricsLoading: View
        get() {
            return VStack(spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ProgressView()
                        .tint(Theme.accent).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "歌詞を検索中…"))
                        .font(Font.system(size = 12.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(maxWidth = Double.infinity, maxHeight = Double.infinity)
            .padding(Edge.Set.bottom, 40.0)
        }

    private fun lyricsMessage(icon: String, title: String, detail: String, showsRetry: Boolean): View {
        return VStack(spacing = 10.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Image(systemName = icon)
                    .font(Font.system(size = 26.0, weight = Font.Weight.light))
                    .foregroundColor(Theme.tertiaryText).Compose(composectx)

                Text(title)
                    .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                    .foregroundColor(Color.white).Compose(composectx)

                Text(detail)
                    .font(Font.system(size = 11.0))
                    .foregroundColor(Theme.secondaryText)
                    .multilineTextAlignment(TextAlignment.center)
                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)

                if (showsRetry) {
                    Button(action = { -> player.loadLyrics(force = true) }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ZStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Capsule().fill(Theme.accent).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "再取得"))
                                        .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                                        .foregroundColor(Color.black.opacity(0.92))
                                        .padding(Edge.Set.horizontal, 18.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .frame(height = 34.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain)
                    .padding(Edge.Set.top, 6.0).Compose(composectx)
                }
                ComposeResult.ok
            }
        }
        .frame(maxWidth = Double.infinity, maxHeight = Double.infinity)
        .padding(Edge.Set.horizontal, 32.0)
        .padding(Edge.Set.bottom, 40.0)
    }

    private fun lyricsBody(lyrics: LyricsResult): View {
        return VStack(spacing = 0.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                ScrollViewReader { proxy ->
                    ComposeBuilder { composectx: ComposeContext ->
                        VStack(spacing = 0.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                if (lyrics.isSynced && !followsLyrics) {
                                    Button(LocalizedStringKey(stringLiteral = "現在の歌詞へ")) { ->
                                        followsLyrics = true
                                        if (currentLyricIndex >= 0) {
                                            proxy.scrollTo(currentLyricIndex, anchor = UnitPoint.center)
                                        }
                                    }
                                    .foregroundColor(Theme.accent)
                                    .padding(Edge.Set.vertical, 8.0).Compose(composectx)
                                }
                                ScrollView(showsIndicators = false) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        // LazyVStack (not VStack): only lazy containers register
                                        // ScrollViewReader scrollTo on the Android backend.
                                        LazyVStack(alignment = HorizontalAlignment.leading, spacing = if (lyrics.isSynced) 16.0 else 10.0) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                if (lyrics.isSynced) {
                                                    ForEach(Array(lyrics.lines.enumerated()), id = { it.offset }) { (index, line) ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            lyricLine(index = index, line = line)
                                                                .id(index).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }.Compose(composectx)
                                                } else {
                                                    Text(lyrics.text)
                                                        .font(Font.system(size = player.lyricsFontSize - 1))
                                                        .lineSpacing(6.0)
                                                        .foregroundColor(Color.white.opacity(0.92))
                                                        .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
                                                }

                                                Color.clear.frame(height = 72.0).Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }
                                        .padding(Edge.Set.horizontal, 20.0)
                                        .padding(Edge.Set.top, 10.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .simultaneousGesture(DragGesture(minimumDistance = 12.0).onChanged { value ->
                                    if (abs(value.translation.height) > abs(value.translation.width)) {
                                        followsLyrics = false
                                    }
                                })
                                .onAppear l@{ ->
                                    if (!lyrics.isSynced || (currentLyricIndex < 0)) {
                                        return@l
                                    }
                                    proxy.scrollTo(currentLyricIndex, anchor = UnitPoint.center)
                                }
                                .onChange(of = currentLyricIndex) l@{ index ->
                                    if (!lyrics.isSynced || !followsLyrics || (index < 0)) {
                                        return@l
                                    }
                                    withAnimation(Animation.easeOut(duration = 0.25)) { -> proxy.scrollTo(index, anchor = UnitPoint.center) }
                                }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .onChange(of = player.current?.id) { _ -> followsLyrics = true }.Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)

                HStack(spacing = 6.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Text({
                            val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                            str.appendLiteral("LYRICS · ")
                            str.appendInterpolation(lyrics.source.uppercased())
                            LocalizedStringKey(stringInterpolation = str)
                        }())
                            .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)

                        Spacer().Compose(composectx)

                        if (!lyrics.isSynced) {
                            Text(LocalizedStringKey(stringLiteral = "時間同期なし"))
                                .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.tertiaryText).Compose(composectx)
                        }
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.horizontal, 20.0)
                .padding(Edge.Set.vertical, 10.0).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private fun lyricLine(index: Int, line: LyricsLine): View {
        val isCurrent = index == currentLyricIndex
        val base = player.lyricsFontSize

        return Button(action = { ->
            followsLyrics = true
            player.seek(to = line.time)
        }, label = { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(line.text)
                    .font(Font.system(size = if (isCurrent) base + 2.0 else base, weight = if (isCurrent) Font.Weight.semibold else Font.Weight.regular))
                    .foregroundColor(if (isCurrent) Color.white else Theme.secondaryText.opacity(0.75))
                    .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
                ComposeResult.ok
            }
        })
        .buttonStyle(PlainButtonStyle.plain)
    }

    private val currentLyricIndex: Int
        get() {
            val lines_0 = player.lyrics?.lines.sref()
            if ((lines_0 == null) || lines_0.isEmpty) {
                return -1
            }
            val position = player.position
            var index = -1
            for ((offset, line) in lines_0.enumerated()) {
                if (line.time > position + 0.15) {
                    continue
                }
                index = offset
            }
            return index
        }

    private constructor(queueDragIndex: Int? = null, queueDragDistance: Double = 0.0, player: PlayerModel, tab: Binding<UpNextTab>, onClose: () -> Unit, followsLyrics: Boolean = true, dragOffset: Double = 0.0, privatep: Nothing? = null) {
        this._queueDragIndex = skip.ui.State(queueDragIndex)
        this._queueDragDistance = skip.ui.State(queueDragDistance)
        this._player = skip.ui.Bindable(player)
        this._tab = tab
        this.onClose = onClose
        this._followsLyrics = skip.ui.State(followsLyrics)
        this._dragOffset = skip.ui.State(dragOffset)
    }

    constructor(player: PlayerModel, tab: Binding<UpNextTab>, onClose: () -> Unit): this(player = player, tab = tab, onClose = onClose, privatep = null) {
    }
}
