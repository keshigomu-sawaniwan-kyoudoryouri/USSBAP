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

// MARK: - Public entry

/// Public entry point for the host application.
class USSBAPRootView: View {
    constructor() {
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext -> RootView().Compose(composectx) }
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - Tabs

@androidx.annotation.Keep
enum class AppTab(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
    home("home"),
    search("search"),
    library("library"),
    playlists("playlists");

    override val id: String
        get() = rawValue

    internal val title: String
        get() {
            when (this) {
                AppTab.home -> return "ホーム"
                AppTab.search -> return "検索"
                AppTab.library -> return "ライブラリ"
                AppTab.playlists -> return "プレイリスト"
            }
        }

    internal val icon: String
        get() {
            when (this) {
                AppTab.home -> return "house.fill"
                AppTab.search -> return "magnifyingglass"
                AppTab.library -> return "square.stack.fill"
                AppTab.playlists -> return "music.note.list"
            }
        }

    @androidx.annotation.Keep
    companion object: CaseIterableCompanion<AppTab> {
        fun init(rawValue: String): AppTab? {
            return when (rawValue) {
                "home" -> AppTab.home
                "search" -> AppTab.search
                "library" -> AppTab.library
                "playlists" -> AppTab.playlists
                else -> null
            }
        }

        override val allCases: Array<AppTab>
            get() = arrayOf(home, search, library, playlists)
    }
}

fun AppTab(rawValue: String): AppTab? = AppTab.init(rawValue = rawValue)

// MARK: - Root

class RootView: View {
    private var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    private var _player: skip.ui.State<PlayerModel>
    private var tab: AppTab
        get() = _tab.wrappedValue
        set(newValue) {
            _tab.wrappedValue = newValue
        }
    private var _tab: skip.ui.State<AppTab>
    private var searchMode: SearchView.SearchMode
        get() = _searchMode.wrappedValue
        set(newValue) {
            _searchMode.wrappedValue = newValue
        }
    private var _searchMode: skip.ui.State<SearchView.SearchMode>
    private var showPlaybackSettings: Boolean
        get() = _showPlaybackSettings.wrappedValue
        set(newValue) {
            _showPlaybackSettings.wrappedValue = newValue
        }
    private var _showPlaybackSettings: skip.ui.State<Boolean>
    private var showSettings: Boolean
        get() = _showSettings.wrappedValue
        set(newValue) {
            _showSettings.wrappedValue = newValue
        }
    private var _showSettings: skip.ui.State<Boolean>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ZStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Theme.background.ignoresSafeArea().Compose(composectx)

                    VStack(spacing = 0.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            AppHeader(title = tab.title, route = player.routeLine, onSettings = { -> showSettings = true }, onPlaybackSettings = { -> showPlaybackSettings = true }).Compose(composectx)

                            Group { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    when (tab) {
                                        AppTab.home -> {
                                            HomeView(player = player, openLibrary = { -> tab = AppTab.library }, openStream = { ->
                                                searchMode = SearchView.SearchMode.youtube
                                                tab = AppTab.search
                                            }).Compose(composectx)
                                        }
                                        AppTab.search -> SearchView(player = player, mode = Binding({ _searchMode.wrappedValue }, { it -> _searchMode.wrappedValue = it })).Compose(composectx)
                                        AppTab.library -> LibraryView(player = player).Compose(composectx)
                                        AppTab.playlists -> PlaylistsView(player = player).Compose(composectx)
                                    }
                                    ComposeResult.ok
                                }
                            }
                            .frame(maxWidth = Double.infinity, maxHeight = Double.infinity).Compose(composectx)

                            VStack(spacing = 0.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    MiniPlayerBar(player = player).Compose(composectx)
                                    NeonTabBar(selection = Binding({ _tab.wrappedValue }, { it -> _tab.wrappedValue = it })).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .background(Theme.tabBar).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .preferredColorScheme(ColorScheme.dark)
            .sheet(isPresented = Binding({ _player.wrappedValue.showNowPlaying }, { it -> _player.wrappedValue.showNowPlaying = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    NowPlayingView(player = player).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showPlaybackSettings.wrappedValue }, { it -> _showPlaybackSettings.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    PlaybackSettingsView(player = player)
                        .onChange(of = player.searchStartsOnYouTube) { value -> searchMode = if (value) SearchView.SearchMode.youtube else SearchView.SearchMode.local }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showSettings.wrappedValue }, { it -> _showSettings.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    SettingsView(player = player).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .confirmationDialog(LocalizedStringKey(stringLiteral = "共有されたプレイリスト"), isPresented = Binding(get = { -> player.pendingPlaylistImport != null }, set = { it ->
                if (!it) {
                    player.cancelPlaylistImport()
                }
            }), presenting = player.pendingPlaylistImport, actions = { request ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(LocalizedStringKey(stringLiteral = "ストリーミングで追加")) { -> player.confirmPlaylistImport(request, download = false) }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "ダウンロードして追加")) { -> player.confirmPlaylistImport(request, download = true) }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { -> player.cancelPlaylistImport() }.Compose(composectx)
                    ComposeResult.ok
                }
            }, message = { request ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text({
                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                        str.appendLiteral("「")
                        str.appendInterpolation(request.title)
                        str.appendLiteral("」")
                        str.appendInterpolation(request.videos.count)
                        str.appendLiteral(" 曲をアプリのプレイリストに追加します。")
                        LocalizedStringKey(stringInterpolation = str)
                    }()).Compose(composectx)
                    ComposeResult.ok
                }
            })
            .overlay(alignment = Alignment.top) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    player.playlistImportProgress?.let { progress ->
                        HStack(spacing = 8.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ProgressView()
                                    .tint(Color.black)
                                    .scaleEffect(0.8).Compose(composectx)
                                Text(progress)
                                    .font(Font.system(size = 11.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.black).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .padding(Edge.Set.horizontal, 14.0)
                        .padding(Edge.Set.vertical, 8.0)
                        .background(Capsule().fill(Theme.accent))
                        .padding(Edge.Set.top, 6.0)
                        .transition(AnyTransition.move(edge = Edge.top).combined(with = AnyTransition.opacity)).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .animation(Animation.easeInOut(duration = 0.2), value = player.playlistImportProgress)
            .alert(LocalizedStringKey(stringLiteral = "USSBAP"), isPresented = Binding(get = { -> !showSettings && tab != AppTab.library && player.importMessage != null }, set = { it ->
                if (!it) {
                    player.importMessage = null
                }
            }), actions = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(LocalizedStringKey(stringLiteral = "OK"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                    ComposeResult.ok
                }
            }, message = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(player.importMessage ?: "").Compose(composectx)
                    ComposeResult.ok
                }
            })
            .onAppear { ->
                player.reloadLibrary()
                player.reloadPlaylists()
                player.reloadRecent()
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedplayer by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<PlayerModel>, Any>) { mutableStateOf(_player) }
        _player = rememberedplayer

        val rememberedtab by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<AppTab>, Any>) { mutableStateOf(_tab) }
        _tab = rememberedtab

        val rememberedsearchMode by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<SearchView.SearchMode>, Any>) { mutableStateOf(_searchMode) }
        _searchMode = rememberedsearchMode

        val rememberedshowPlaybackSettings by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showPlaybackSettings) }
        _showPlaybackSettings = rememberedshowPlaybackSettings

        val rememberedshowSettings by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showSettings) }
        _showSettings = rememberedshowSettings

        return super.Evaluate(context, options)
    }

    private constructor(player: PlayerModel = PlayerModel.shared, tab: AppTab = AppTab.home, searchMode: SearchView.SearchMode = if (PlayerModel.shared.searchStartsOnYouTube) SearchView.SearchMode.youtube else SearchView.SearchMode.local, showPlaybackSettings: Boolean = false, showSettings: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.State(player)
        this._tab = skip.ui.State(tab)
        this._searchMode = skip.ui.State(searchMode)
        this._showPlaybackSettings = skip.ui.State(showPlaybackSettings)
        this._showSettings = skip.ui.State(showSettings)
    }

    constructor(): this(privatep = null) {
    }

    @androidx.annotation.Keep
    companion object {
    }
}

// MARK: - Header

@Suppress("MUST_BE_INITIALIZED")
internal class AppHeader: View, MutableStruct {
    internal val title: String
    internal val route: String
    internal var onSettings: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var onPlaybackSettings: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(spacing = 6.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = onSettings) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "gearshape.fill")
                                .font(Font.system(size = 18.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer(minLength = 2.0).Compose(composectx)

                    HStack(spacing = 8.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(title)
                                .font(Font.system(size = 20.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .lineLimit(1).Compose(composectx)

                            Text(route)
                                .font(Font.system(size = 9.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                .tracking(0.4)
                                .foregroundColor(Theme.secondaryText)
                                .lineLimit(1)
                                .minimumScaleFactor(0.55).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Spacer(minLength = 2.0).Compose(composectx)

                    Button(action = onPlaybackSettings) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "slider.horizontal.3")
                                .font(Font.system(size = 18.0, weight = Font.Weight.semibold))
                                .foregroundColor(Theme.accent)
                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 8.0)
            .frame(height = 52.0)
            .padding(Edge.Set.top, 2.0).Compose(composectx)
        }
    }

    constructor(title: String, route: String, onSettings: () -> Unit, onPlaybackSettings: () -> Unit) {
        this.title = title
        this.route = route
        this.onSettings = onSettings
        this.onPlaybackSettings = onPlaybackSettings
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = AppHeader(title, route, onSettings, onPlaybackSettings)
}

// MARK: - Tab bar

internal class NeonTabBar: View {
    internal var selection: AppTab
        get() = _selection.wrappedValue
        set(newValue) {
            _selection.wrappedValue = newValue
        }
    internal var _selection: Binding<AppTab>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(spacing = 0.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(AppTab.allCases) { tab ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(action = { -> selection = tab }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    VStack(spacing = 3.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            ZStack { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    if (selection == tab) {
                                                        Capsule()
                                                            .fill(Theme.tabPill)
                                                            .frame(width = 62.0, height = 30.0).Compose(composectx)
                                                    }
                                                    if (tab == AppTab.library) {
                                                        LibraryGlyph(color = if (selection == tab) Theme.accent else Theme.tertiaryText).Compose(composectx)
                                                    } else {
                                                        Image(systemName = tab.icon)
                                                            .font(Font.system(size = 17.0, weight = Font.Weight.semibold)).Compose(composectx)
                                                    }
                                                    ComposeResult.ok
                                                }
                                            }
                                            .frame(height = 30.0).Compose(composectx)

                                            Text(tab.title)
                                                .font(Font.system(size = 10.0, weight = Font.Weight.medium))
                                                .lineLimit(1).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .foregroundColor(if (selection == tab) Theme.accent else Theme.tertiaryText)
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
            .padding(Edge.Set.top, 6.0)
            .padding(Edge.Set.bottom, 2.0)
            .background(Theme.tabBar)
            .overlay(alignment = Alignment.top) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Rectangle()
                        .fill(Theme.stroke)
                        .frame(height = 1.0).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(selection: Binding<AppTab>) {
        this._selection = selection
    }
}

internal class LibraryGlyph: View {
    internal val color: Color

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(spacing = 3.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(0..<3) { _ ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Capsule()
                                .fill(color)
                                .frame(width = 3.5, height = 14.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(width = 18.0, height = 18.0).Compose(composectx)
        }
    }

    constructor(color: Color) {
        this.color = color
    }
}

// MARK: - Mini player

internal class MiniPlayerBar: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Group { ->
                ComposeBuilder { composectx: ComposeContext ->
                    linvokeComposable l@{
                        val matchtarget_0 = player.current
                        if (matchtarget_0 != null) {
                            val track = matchtarget_0
                            return@l HStack(spacing = 10.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ArtworkView(track = track, size = 40.0, corner = 2.0).Compose(composectx)

                                    VStack(alignment = HorizontalAlignment.leading, spacing = 1.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(track.title)
                                                .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                                .foregroundColor(Color.white)
                                                .lineLimit(1).Compose(composectx)
                                            Text(track.artist)
                                                .font(Font.system(size = 12.0))
                                                .foregroundColor(Theme.secondaryText)
                                                .lineLimit(1).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)

                                    Spacer(minLength = 6.0).Compose(composectx)

                                    Button(action = { -> player.togglePlay() }, label = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = if (player.isPlaying) "pause.fill" else "play.fill")
                                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                                .foregroundColor(Color.white)
                                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    })
                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .onTapGesture { _ -> player.showNowPlaying = true }
                            .gesture(DragGesture(minimumDistance = 24.0).onEnded l@{ value ->
                                val x = value.translation.width
                                val y = value.translation.height
                                if ((abs(x) <= 45) || (abs(x) <= abs(y))) {
                                    return@l
                                }
                                if (x < 0) {
                                    player.next()
                                } else {
                                    player.previous()
                                }
                            }).Compose(composectx)
                        } else {
                            return@l HStack(spacing = 10.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Image(systemName = "music.note")
                                        .font(Font.system(size = 16.0, weight = Font.Weight.semibold))
                                        .foregroundColor(Theme.tertiaryText)
                                        .frame(width = 40.0, height = 40.0).Compose(composectx)

                                    Text(if (player.isLoadingLibrary) "ライブラリを読み込み中…" else "音源がありません")
                                        .font(Font.system(size = 12.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)

                                    Spacer(minLength = 6.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        }
                    }
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 10.0)
            .padding(Edge.Set.vertical, 7.0)
            .background(Theme.panel)
            .clipShape(RoundedRectangle(cornerRadius = 8.0, style = RoundedCornerStyle.continuous))
            .padding(Edge.Set.horizontal, 12.0)
            .padding(Edge.Set.top, 6.0)
            .padding(Edge.Set.bottom, 4.0).Compose(composectx)
        }
    }

    constructor(player: PlayerModel) {
        this._player = skip.ui.Bindable(player)
    }
}

// MARK: - Shared building blocks

internal class DeckSectionTitle: View {
    internal val text: String

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Text(text)
                .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                .foregroundColor(Color.white)
                .accessibilityAddTraits(AccessibilityTraits.isHeader)
                .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
        }
    }

    constructor(text: String) {
        this.text = text
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class ShellCard<Content>: View, MutableStruct where Content: View {
    internal var padding: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var spacing: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var bordered: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var content: Content
        get() = field.sref({ this.content = it })
        set(newValue) {
            @Suppress("NAME_SHADOWING") val newValue = newValue.sref()
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            VStack(alignment = HorizontalAlignment.leading, spacing = spacing) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    content.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(padding)
            .frame(maxWidth = Double.infinity, alignment = Alignment.leading)
            .background(RoundedRectangle(cornerRadius = 14.0, style = RoundedCornerStyle.continuous)
                .fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius = 14.0, style = RoundedCornerStyle.continuous)
                .stroke(if (bordered) Theme.stroke else Color.clear, lineWidth = 1.0)).Compose(composectx)
        }
    }

    constructor(padding: Double = 14.0, spacing: Double = 0.0, bordered: Boolean = true, content: () -> Content) {
        this.padding = padding
        this.spacing = spacing
        this.bordered = bordered
        this.content = content()
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as ShellCard<Content>
        this.padding = copy.padding
        this.spacing = copy.spacing
        this.bordered = copy.bordered
        this.content = copy.content
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = ShellCard<Content>(this as MutableStruct)
}

internal class FieldLabel: View {
    internal val text: String

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Text(text)
                .font(Font.system(size = 9.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                .tracking(1.0)
                .foregroundColor(Theme.secondaryText).Compose(composectx)
        }
    }

    constructor(text: String) {
        this.text = text
    }
}

internal class MetricCell: View {
    internal val value: String
    internal val label: String

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            VStack(alignment = HorizontalAlignment.leading, spacing = 1.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(value)
                        .font(Font.system(size = 26.0, weight = Font.Weight.bold))
                        .foregroundColor(Color.white)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6).Compose(composectx)
                    Text(label)
                        .font(Font.system(size = 9.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                        .tracking(1.0)
                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
        }
    }

    constructor(value: String, label: String) {
        this.value = value
        this.label = label
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class NeonPillButton: View, MutableStruct {
    internal val title: String
    internal var active: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var height: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var action: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Button(action = action) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ZStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Capsule()
                                .fill(Theme.accent.opacity(if (active) 1.0 else 0.55)).Compose(composectx)
                            Text(title)
                                .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                                .foregroundColor(Color.black.opacity(if (active) 0.92 else 0.55)).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .frame(height = height)
                    .frame(maxWidth = Double.infinity).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .buttonStyle(PlainButtonStyle.plain)
            .frame(height = height).Compose(composectx)
        }
    }

    constructor(title: String, active: Boolean = true, height: Double = 46.0, action: () -> Unit) {
        this.title = title
        this.active = active
        this.height = height
        this.action = action
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = NeonPillButton(title, active, height, action)
}

@Suppress("MUST_BE_INITIALIZED")
internal class NeonRowButton: View, MutableStruct {
    internal val title: String
    internal var detail: String? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var action: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Button(action = action) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(title)
                                .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                                .foregroundColor(Color.white).Compose(composectx)
                            Spacer(minLength = 6.0).Compose(composectx)
                            detail?.let { detail ->
                                Text(detail)
                                    .font(Font.system(size = 11.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)
                            }
                            Image(systemName = "chevron.right")
                                .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.accent.opacity(0.8)).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 16.0)
                    .frame(maxWidth = Double.infinity)
                    .frame(height = 50.0)
                    .background(RoundedRectangle(cornerRadius = 11.0, style = RoundedCornerStyle.continuous)
                        .fill(Theme.card))
                    .overlay(RoundedRectangle(cornerRadius = 11.0, style = RoundedCornerStyle.continuous)
                        .stroke(Theme.stroke, lineWidth = 1.0)).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
        }
    }

    constructor(title: String, detail: String? = null, action: () -> Unit) {
        this.title = title
        this.detail = detail
        this.action = action
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = NeonRowButton(title, detail, action)
}

@Suppress("MUST_BE_INITIALIZED")
internal class InfoRow: View, MutableStruct {
    internal val label: String
    internal val value: String
    internal var valueColor: Color
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(alignment = VerticalAlignment.firstTextBaseline, spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    FieldLabel(text = label).Compose(composectx)
                    Spacer(minLength = 8.0).Compose(composectx)
                    Text(value)
                        .font(Font.system(size = 12.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                        .foregroundColor(valueColor)
                        .multilineTextAlignment(TextAlignment.trailing).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(label: String, value: String, valueColor: Color = Color.white) {
        this.label = label
        this.value = value
        this.valueColor = valueColor
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = InfoRow(label, value, valueColor)
}

internal class MiniSectionLabel: View {
    internal val text: String

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Text(text)
                .font(Font.system(size = 11.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                .tracking(1.2)
                .foregroundColor(Theme.secondaryText)
                .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
        }
    }

    constructor(text: String) {
        this.text = text
    }
}
