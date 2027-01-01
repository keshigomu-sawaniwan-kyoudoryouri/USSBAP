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
import skip.lib.Set

import skip.ui.*
import skip.foundation.*
import skip.model.*

internal class SearchView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var mode: SearchView.SearchMode
        get() = _mode.wrappedValue
        set(newValue) {
            _mode.wrappedValue = newValue
        }
    internal var _mode: Binding<SearchView.SearchMode>

    private var localQuery: String
        get() = _localQuery.wrappedValue
        set(newValue) {
            _localQuery.wrappedValue = newValue
        }
    private var _localQuery: skip.ui.State<String>
    private var youtubeQuery: String
        get() = _youtubeQuery.wrappedValue
        set(newValue) {
            _youtubeQuery.wrappedValue = newValue
        }
    private var _youtubeQuery: skip.ui.State<String>
    private var recentQueries: Array<String>
        get() = _recentQueries.wrappedValue.sref({ this.recentQueries = it })
        set(newValue) {
            _recentQueries.wrappedValue = newValue.sref()
        }
    private var _recentQueries: skip.ui.State<Array<String>>
    private var queueVideo: YouTubeVideo?
        get() = _queueVideo.wrappedValue
        set(newValue) {
            _queueVideo.wrappedValue = newValue
        }
    private var _queueVideo: skip.ui.State<YouTubeVideo?> = skip.ui.State(null)
    private var showVideoActions: Boolean
        get() = _showVideoActions.wrappedValue
        set(newValue) {
            _showVideoActions.wrappedValue = newValue
        }
    private var _showVideoActions: skip.ui.State<Boolean>
    private var showVideoPlaylists: Boolean
        get() = _showVideoPlaylists.wrappedValue
        set(newValue) {
            _showVideoPlaylists.wrappedValue = newValue
        }
    private var _showVideoPlaylists: skip.ui.State<Boolean>
    private var catalogFilter: SearchView.CatalogFilter
        get() = _catalogFilter.wrappedValue
        set(newValue) {
            _catalogFilter.wrappedValue = newValue
        }
    private var _catalogFilter: skip.ui.State<SearchView.CatalogFilter>
    private var catalogPreview: AccountMix?
        get() = _catalogPreview.wrappedValue
        set(newValue) {
            _catalogPreview.wrappedValue = newValue
        }
    private var _catalogPreview: skip.ui.State<AccountMix?> = skip.ui.State(null)

    @androidx.annotation.Keep
    internal enum class CatalogFilter(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
        all("all"),
        song("song"),
        album("album"),
        playlist("playlist"),
        video("video");
        override val id: String
            get() = rawValue
        internal val title: String
            get() {
                when (this) {
                    SearchView.CatalogFilter.all -> return "すべて"
                    SearchView.CatalogFilter.song -> return "曲"
                    SearchView.CatalogFilter.album -> return "アルバム"
                    SearchView.CatalogFilter.playlist -> return "リスト"
                    SearchView.CatalogFilter.video -> return "動画"
                }
            }

        @androidx.annotation.Keep
        companion object: CaseIterableCompanion<SearchView.CatalogFilter> {
            fun init(rawValue: String): SearchView.CatalogFilter? {
                return when (rawValue) {
                    "all" -> CatalogFilter.all
                    "song" -> CatalogFilter.song
                    "album" -> CatalogFilter.album
                    "playlist" -> CatalogFilter.playlist
                    "video" -> CatalogFilter.video
                    else -> null
                }
            }

            override val allCases: Array<SearchView.CatalogFilter>
                get() = arrayOf(all, song, album, playlist, video)
        }
    }
    private var savedIDs: Set<String>
        get() = _savedIDs.wrappedValue.sref({ this.savedIDs = it })
        set(newValue) {
            _savedIDs.wrappedValue = newValue.sref()
        }
    private var _savedIDs: skip.ui.State<Set<String>>
    private var ytMode: SearchView.YouTubeSearchMode
        get() = _ytMode.wrappedValue
        set(newValue) {
            _ytMode.wrappedValue = newValue
        }
    private var _ytMode: skip.ui.State<SearchView.YouTubeSearchMode>
    private var showForYou: Boolean
        get() = _showForYou.wrappedValue
        set(newValue) {
            _showForYou.wrappedValue = newValue
        }
    private var _showForYou: skip.ui.State<Boolean>
    private var showYouTubeSearch: Boolean
        get() = _showYouTubeSearch.wrappedValue
        set(newValue) {
            _showYouTubeSearch.wrappedValue = newValue
        }
    private var _showYouTubeSearch: skip.ui.State<Boolean>
    private var showMusicMenu: Boolean
        get() = _showMusicMenu.wrappedValue
        set(newValue) {
            _showMusicMenu.wrappedValue = newValue
        }
    private var _showMusicMenu: skip.ui.State<Boolean>
    private var musicPage: SearchView.MusicPage
        get() = _musicPage.wrappedValue
        set(newValue) {
            _musicPage.wrappedValue = newValue
        }
    private var _musicPage: skip.ui.State<SearchView.MusicPage>
    private var searchFocused: Boolean
        get() = _searchFocused.wrappedValue
        set(newValue) {
            _searchFocused.wrappedValue = newValue
        }
    private var _searchFocused = skip.ui.FocusState<Boolean>(false)

    internal enum class MusicPage {
        home,
        liked,
        playlists;
    }

    @androidx.annotation.Keep
    internal enum class SearchMode(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
        local("ライブラリ"),
        youtube("YouTube");

        override val id: String
            get() = rawValue

        @androidx.annotation.Keep
        companion object: CaseIterableCompanion<SearchView.SearchMode> {
            fun init(rawValue: String): SearchView.SearchMode? {
                return when (rawValue) {
                    "ライブラリ" -> SearchMode.local
                    "YouTube" -> SearchMode.youtube
                    else -> null
                }
            }

            override val allCases: Array<SearchView.SearchMode>
                get() = arrayOf(local, youtube)
        }
    }

    @androidx.annotation.Keep
    internal enum class YouTubeSearchMode(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
        normal("通常"),
        artist("アーティスト名"),
        presenting("Presenting");

        override val id: String
            get() = rawValue

        internal val bridgeMode: String
            get() {
                when (this) {
                    SearchView.YouTubeSearchMode.normal -> return "normal"
                    SearchView.YouTubeSearchMode.artist -> return "artist"
                    SearchView.YouTubeSearchMode.presenting -> return "presenting"
                }
            }

        @androidx.annotation.Keep
        companion object: CaseIterableCompanion<SearchView.YouTubeSearchMode> {
            fun init(rawValue: String): SearchView.YouTubeSearchMode? {
                return when (rawValue) {
                    "通常" -> YouTubeSearchMode.normal
                    "アーティスト名" -> YouTubeSearchMode.artist
                    "Presenting" -> YouTubeSearchMode.presenting
                    else -> null
                }
            }

            override val allCases: Array<SearchView.YouTubeSearchMode>
                get() = arrayOf(normal, artist, presenting)
        }
    }

    private val trimmed: String
        get() = (if (mode == SearchView.SearchMode.local) localQuery else youtubeQuery).trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)

    private val results: Array<Track>
        get() {
            if (trimmed.isEmpty) {
                return Array(player.library.prefix(3))
            }
            return player.library.filter { it -> it.searchText.contains(trimmed.lowercased()) }
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            if (showForYou) {
                ForYouView(player = player, onClose = { -> showForYou = false }).Compose(composectx)
            } else {
                searchContent.Compose(composectx)
            }
            ComposeResult.ok
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedlocalQuery by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_localQuery) }
        _localQuery = rememberedlocalQuery

        val rememberedyoutubeQuery by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_youtubeQuery) }
        _youtubeQuery = rememberedyoutubeQuery

        val rememberedrecentQueries by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Array<String>>, Any>) { mutableStateOf(_recentQueries) }
        _recentQueries = rememberedrecentQueries

        val rememberedqueueVideo by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<YouTubeVideo?>, Any>) { mutableStateOf(_queueVideo) }
        _queueVideo = rememberedqueueVideo

        val rememberedshowVideoActions by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showVideoActions) }
        _showVideoActions = rememberedshowVideoActions

        val rememberedshowVideoPlaylists by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showVideoPlaylists) }
        _showVideoPlaylists = rememberedshowVideoPlaylists

        val rememberedcatalogFilter by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<SearchView.CatalogFilter>, Any>) { mutableStateOf(_catalogFilter) }
        _catalogFilter = rememberedcatalogFilter

        val rememberedcatalogPreview by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<AccountMix?>, Any>) { mutableStateOf(_catalogPreview) }
        _catalogPreview = rememberedcatalogPreview

        val rememberedsavedIDs by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Set<String>>, Any>) { mutableStateOf(_savedIDs) }
        _savedIDs = rememberedsavedIDs

        val rememberedytMode by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<SearchView.YouTubeSearchMode>, Any>) { mutableStateOf(_ytMode) }
        _ytMode = rememberedytMode

        val rememberedshowForYou by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showForYou) }
        _showForYou = rememberedshowForYou

        val rememberedshowYouTubeSearch by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showYouTubeSearch) }
        _showYouTubeSearch = rememberedshowYouTubeSearch

        val rememberedshowMusicMenu by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showMusicMenu) }
        _showMusicMenu = rememberedshowMusicMenu

        val rememberedmusicPage by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<SearchView.MusicPage>, Any>) { mutableStateOf(_musicPage) }
        _musicPage = rememberedmusicPage

        val rememberedsearchFocused by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.FocusState<Boolean>, Any>) { mutableStateOf(_searchFocused) }
        _searchFocused = rememberedsearchFocused

        return super.Evaluate(context, options)
    }

    private val searchContent: View
        get() {
            return VStack(spacing = 0.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Picker(LocalizedStringKey(stringLiteral = "検索の種類"), selection = Binding({ _mode.wrappedValue }, { it -> _mode.wrappedValue = it })) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ForEach(SearchMode.allCases) { item ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(item.rawValue).tag(item).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .pickerStyle(PickerStyle.segmented)
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.vertical, 8.0).Compose(composectx)

                    if (mode == SearchView.SearchMode.youtube) {
                        youtubeToolbar.Compose(composectx)
                        if (showYouTubeSearch) {
                            VStack(spacing = 8.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ytModePicker.Compose(composectx)
                                    searchField.Compose(composectx)
                                    if (ytMode == SearchView.YouTubeSearchMode.normal) {
                                        Picker(LocalizedStringKey(stringLiteral = "検索結果の種類"), selection = Binding({ _catalogFilter.wrappedValue }, { it -> _catalogFilter.wrappedValue = it })) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                ForEach(CatalogFilter.allCases) { filter ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        Text(filter.title).tag(filter).Compose(composectx)
                                                        ComposeResult.ok
                                                    }
                                                }.Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }
                                        .pickerStyle(PickerStyle.segmented)
                                        .onChange(of = catalogFilter) { _ ->
                                            if (!trimmed.isEmpty) {
                                                runSearch()
                                            }
                                        }.Compose(composectx)
                                    }
                                    ComposeResult.ok
                                }
                            }
                            .padding(Edge.Set.horizontal, 14.0)
                            .padding(Edge.Set.bottom, 8.0).Compose(composectx)
                        }
                    }

                    if (mode == SearchView.SearchMode.youtube && !showYouTubeSearch) {
                        ForYouView(player = player, onClose = { -> showForYou = true }, musicPage = musicPage).Compose(composectx)
                    } else {
                        ScrollView(showsIndicators = false) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                VStack(alignment = HorizontalAlignment.leading, spacing = 14.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        if (mode == SearchView.SearchMode.local) {
                                            searchField.Compose(composectx)
                                            Button(LocalizedStringKey(stringLiteral = "FOR YOU")) { -> showForYou = true }
                                                .foregroundColor(Theme.accent).Compose(composectx)
                                            localSection.Compose(composectx)
                                        } else {
                                            if (trimmed.isEmpty) {
                                                recentSearches.Compose(composectx)
                                            }
                                            youtubeSection.Compose(composectx)
                                        }
                                        ComposeResult.ok
                                    }
                                }
                                .padding(Edge.Set.horizontal, 14.0)
                                .padding(Edge.Set.top, 4.0)
                                .padding(Edge.Set.bottom, 18.0).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .id(mode.rawValue).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .confirmationDialog(LocalizedStringKey(stringLiteral = "曲の操作"), isPresented = Binding({ _showVideoActions.wrappedValue }, { it -> _showVideoActions.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    queueVideo?.let { video ->
                        Button(LocalizedStringKey(stringLiteral = "次に再生")) { -> player.queueYouTube(video, next = true) }.Compose(composectx)
                        Button(LocalizedStringKey(stringLiteral = "キューの最後に追加")) { -> player.queueYouTube(video, next = false) }.Compose(composectx)
                        Button(LocalizedStringKey(stringLiteral = "プレイリストに追加")) { ->
                            player.reloadPlaylists()
                            showVideoPlaylists = true
                        }.Compose(composectx)
                        Button(LocalizedStringKey(stringLiteral = "ダウンロード")) { -> player.downloadYouTube(video, autoplay = false) }.Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showVideoPlaylists.wrappedValue }, { it -> _showVideoPlaylists.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            DeckSectionTitle(text = "プレイリストに追加").Compose(composectx)
                            if (player.playlists.isEmpty) {
                                Text(LocalizedStringKey(stringLiteral = "プレイリストがありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                            } else {
                                ScrollView { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                ForEach(player.playlists) { playlist ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        Button(playlist.name) { ->
                                                            queueVideo?.let { video ->
                                                                player.saveYouTubeToPlaylist(video, playlist = playlist)
                                                            }
                                                            showVideoPlaylists = false
                                                        }
                                                        .foregroundColor(Color.white).Compose(composectx)
                                                        ComposeResult.ok
                                                    }
                                                }.Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }.Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                            }
                            Button(LocalizedStringKey(stringLiteral = "閉じる")) { -> showVideoPlaylists = false }
                                .foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(16.0)
                    .frame(maxWidth = Double.infinity, maxHeight = Double.infinity, alignment = Alignment.topLeading)
                    .background(Theme.background).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val youtubeToolbar: View
        get() {
            return HStack(spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> showMusicMenu = true }) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            toolbarIcon("line.3.horizontal").Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain)
                    .accessibilityLabel(LocalizedStringKey(stringLiteral = "YouTube Musicメニュー"))
                    .confirmationDialog(LocalizedStringKey(stringLiteral = "YouTube Music"), isPresented = Binding({ _showMusicMenu.wrappedValue }, { it -> _showMusicMenu.wrappedValue = it })) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(LocalizedStringKey(stringLiteral = "ホームフィード")) { -> openMusicPage(SearchView.MusicPage.home) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "高く評価した音楽")) { -> openMusicPage(SearchView.MusicPage.liked) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "プレイリスト")) { -> openMusicPage(SearchView.MusicPage.playlists) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "YouTubeアカウント")) { -> player.requestYouTubeLogin() }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Text(if (showYouTubeSearch) "YouTube検索" else "YouTube Music")
                        .font(Font.headline)
                        .foregroundColor(Color.white).Compose(composectx)
                    Spacer().Compose(composectx)
                    Button(action = { ->
                        showYouTubeSearch = !showYouTubeSearch
                        searchFocused = showYouTubeSearch
                    }) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            toolbarIcon(if (showYouTubeSearch) "xmark" else "magnifyingglass").Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain)
                    .accessibilityLabel(if (showYouTubeSearch) "検索を閉じる" else "YouTubeを検索").Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 14.0)
            .padding(Edge.Set.bottom, 8.0)
        }

    private fun toolbarIcon(name: String): View {
        return Image(systemName = name)
            .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
            .foregroundColor(Theme.accent)
            .frame(width = 44.0, height = 44.0)
            .background(Circle().fill(Theme.cardElevated))
    }

    private fun openMusicPage(page: SearchView.MusicPage) {
        searchFocused = false
        showYouTubeSearch = false
        musicPage = page
    }

    // MARK: Search field

    private val searchField: View
        get() {
            return HStack(spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Image(systemName = "magnifyingglass")
                        .font(Font.system(size = 17.0, weight = Font.Weight.medium))
                        .foregroundColor(Theme.accent).Compose(composectx)

                    TextField(if (mode == SearchView.SearchMode.local) "曲名・アーティスト名" else (if (ytMode == SearchView.YouTubeSearchMode.presenting) "アーティスト名（Presentingを検索）" else "YouTube で検索"), text = if (mode == SearchView.SearchMode.local) Binding({ _localQuery.wrappedValue }, { it -> _localQuery.wrappedValue = it }) else Binding({ _youtubeQuery.wrappedValue }, { it -> _youtubeQuery.wrappedValue = it }))
                        .focused(Binding({ _searchFocused.wrappedValue }, { it -> _searchFocused.wrappedValue = it }))
                        .font(Font.system(size = 15.0))
                        .foregroundColor(Color.white)
                        .tint(Theme.accent)
                        .textInputAutocapitalization(TextInputAutocapitalization.never)
                        .submitLabel(SubmitLabel.search)
                        .onSubmit { -> runSearch() }.Compose(composectx)

                    if (mode == SearchView.SearchMode.youtube) {
                        Button(action = ::runSearch) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ZStack { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Capsule().fill(Theme.accent).Compose(composectx)
                                        Text(LocalizedStringKey(stringLiteral = "検索"))
                                            .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                                            .foregroundColor(Color.black.opacity(0.9))
                                            .padding(Edge.Set.horizontal, 18.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .frame(height = 34.0).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .buttonStyle(PlainButtonStyle.plain)
                        .disabled(trimmed.isEmpty).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.leading, 14.0)
            .padding(Edge.Set.trailing, 6.0)
            .frame(height = 50.0)
            .background(RoundedRectangle(cornerRadius = 12.0, style = RoundedCornerStyle.continuous)
                .fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius = 12.0, style = RoundedCornerStyle.continuous)
                .stroke(Theme.stroke, lineWidth = 1.0))
        }

    private fun runSearch() {
        if ((mode != SearchView.SearchMode.youtube) || trimmed.isEmpty) {
            return
        }
        searchFocused = false
        recentQueries = Array((arrayOf(trimmed) + recentQueries.filter { it -> it != trimmed }).prefix(12))
        UserDefaults.standard.set(recentQueries.joined(separator = "\n"), forKey = "recentYouTubeSearches")
        if (ytMode == SearchView.YouTubeSearchMode.normal && catalogFilter != SearchView.CatalogFilter.video) {
            player.searchCatalog(trimmed, kind = catalogFilter.rawValue)
            return
        }
        when (ytMode) {
            SearchView.YouTubeSearchMode.normal, SearchView.YouTubeSearchMode.artist -> player.searchYouTube(trimmed, mode = ytMode.bridgeMode)
            SearchView.YouTubeSearchMode.presenting -> player.searchYouTubePlaylists(trimmed)
        }
    }

    private val recentSearches: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (!recentQueries.isEmpty) {
                        DeckSectionTitle(text = "最近の検索").Compose(composectx)
                    }
                    ForEach(recentQueries, id = { it }) { term ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(term) { ->
                                        youtubeQuery = term
                                        runSearch()
                                    }
                                    .foregroundColor(Color.white).Compose(composectx)
                                    Spacer().Compose(composectx)
                                    Button(action = { ->
                                        recentQueries.removeAll { it -> it == term }
                                        UserDefaults.standard.set(recentQueries.joined(separator = "\n"), forKey = "recentYouTubeSearches")
                                    }) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = "xmark").foregroundColor(Theme.secondaryText).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .accessibilityLabel({
                                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                        str.appendInterpolation(term)
                                        str.appendLiteral(" を履歴から削除")
                                        LocalizedStringKey(stringInterpolation = str)
                                    }()).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    // MARK: YouTube search mode

    private val ytModePicker: View
        get() {
            return Picker(LocalizedStringKey(stringLiteral = "YouTubeの検索方法"), selection = Binding({ _ytMode.wrappedValue }, { it -> _ytMode.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(YouTubeSearchMode.allCases) { item ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(item.rawValue).tag(item).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .pickerStyle(PickerStyle.segmented)
        }

    // MARK: Local results

    private val localSection: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.firstTextBaseline) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(if (trimmed.isEmpty) "ライブラリの曲" else "検索結果")
                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.accent).Compose(composectx)
                            Spacer().Compose(composectx)
                            Text({
                                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                str.appendInterpolation(results.count)
                                str.appendLiteral(" 曲")
                                LocalizedStringKey(stringInterpolation = str)
                            }())
                                .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.tertiaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 2.0).Compose(composectx)

                    ForEach(results) { track ->
                        ComposeBuilder { composectx: ComposeContext ->
                            resultCard(track, results = results).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    if (results.isEmpty) {
                        emptyState.Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    // MARK: YouTube results

    private val youtubeSection: View
        get() {
            return if (ytMode == SearchView.YouTubeSearchMode.normal && catalogFilter != SearchView.CatalogFilter.video) {
                catalogSection
            } else if (ytMode == SearchView.YouTubeSearchMode.presenting) {
                presentingSection
            } else {
                youtubeVideoSection
            }
        }

    private val catalogSection: View
        get() {
            return LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (trimmed == player.catalogQuery && catalogFilter.rawValue == player.catalogKind) {
                        if (player.catalogLoading) {
                            ProgressView(LocalizedStringKey(stringLiteral = "検索中…")).Compose(composectx)
                        } else {
                            val matchtarget_0 = player.catalogError
                            if (matchtarget_0 != null) {
                                val error = matchtarget_0
                                Text(error).foregroundColor(Theme.alert).Compose(composectx)
                            } else if (player.catalogResults.isEmpty) {
                                Text(LocalizedStringKey(stringLiteral = "該当する結果がありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                            } else {
                                ForEach(player.catalogResults) { item ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        if (item.id.hasPrefix("video:")) {
                                            youtubeCard(YouTubeVideo(id = String(item.id.dropFirst(6)), title = item.title, channel = item.subtitle, duration = 0, thumbnailURL = item.thumbnailURL)).Compose(composectx)
                                        } else {
                                            Button(action = { ->
                                                catalogPreview = item
                                                player.loadAccountMixPreview(item, requireLogin = false)
                                            }) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    ShellCard { ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Text(item.title).foregroundColor(Color.white).Compose(composectx)
                                                            Text(item.subtitle).foregroundColor(Theme.secondaryText).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }.Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                        }
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                            }
                        }
                    }
                    ComposeResult.ok
                }
            }
            .sheet(item = Binding({ _catalogPreview.wrappedValue }, { it -> _catalogPreview.wrappedValue = it })) { item ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    DeckSectionTitle(text = item.title).Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "閉じる")) { -> catalogPreview = null }.foregroundColor(Theme.accent).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            if (player.accountPreviewLoading) {
                                ProgressView(LocalizedStringKey(stringLiteral = "曲を読み込み中…")).Compose(composectx)
                            } else {
                                val matchtarget_1 = player.accountPreviewError
                                if (matchtarget_1 != null) {
                                    val error = matchtarget_1
                                    Text(error).foregroundColor(Theme.alert).Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "再読み込み")) { -> player.loadAccountMixPreview(item, requireLogin = false) }.Compose(composectx)
                                } else {
                                    Button(LocalizedStringKey(stringLiteral = "すべて再生")) { -> player.playAccountPreview(startingAt = 0) }
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    if (!player.accountPreview.isEmpty) {
                                        Button(LocalizedStringKey(stringLiteral = "プレイリストに保存")) { -> player.confirmPlaylistImport(PlaylistImportRequest(sourceID = "catalog:" + item.id, title = item.title, videos = player.accountPreview), download = false) }
                                            .foregroundColor(Theme.accent).Compose(composectx)
                                    }
                                    ScrollView { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    ForEach(Array(player.accountPreview.enumerated()), id = { it.offset }) { (index, track) ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            YouTubeCollectionTrackRow(video = track, player = player) { -> player.playAccountPreview(startingAt = index) }.Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }.Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }.Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                }
                            }
                            ComposeResult.ok
                        }
                    }
                    .padding(16.0)
                    .frame(maxWidth = Double.infinity, maxHeight = Double.infinity, alignment = Alignment.topLeading)
                    .background(Theme.background).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val presentingSection: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.firstTextBaseline) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(if (player.isSearchingYouTubePlaylists) "検索中…" else "Presenting プレイリスト")
                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.accent).Compose(composectx)
                            Spacer().Compose(composectx)
                            Text({
                                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                str.appendInterpolation(player.youtubePlaylists.count)
                                str.appendLiteral(" 件")
                                LocalizedStringKey(stringInterpolation = str)
                            }())
                                .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.tertiaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 2.0).Compose(composectx)

                    player.youtubePlaylistError?.let { error ->
                        Text(error)
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.alert).Compose(composectx)
                    }

                    ForEach(player.youtubePlaylists) { playlist ->
                        ComposeBuilder { composectx: ComposeContext ->
                            presentingCard(playlist).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    if (player.youtubePlaylists.isEmpty && !player.isSearchingYouTubePlaylists && (player.youtubePlaylistError == null)) {
                        VStack(spacing = 6.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(LocalizedStringKey(stringLiteral = "Presenting プレイリストを検索"))
                                    .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.white).Compose(composectx)
                                Text(LocalizedStringKey(stringLiteral = "アーティスト名を入れて検索すると、YouTube Music の『Presenting ○○』プレイリストが見つかります。見つかったプレイリストは『追加』でライブラリに取り込めます。"))
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .multilineTextAlignment(TextAlignment.center).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .frame(maxWidth = Double.infinity)
                        .padding(Edge.Set.vertical, 40.0).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private fun presentingCard(playlist: YouTubePlaylist): View {
        return ShellCard(padding = 12.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(alignment = VerticalAlignment.top, spacing = 11.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        val matchtarget_2 = playlist.thumbnailURL
                        if (matchtarget_2 != null) {
                            val text = matchtarget_2
                            val matchtarget_3 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                            if (matchtarget_3 != null) {
                                val url = matchtarget_3
                                AsyncImage(url = url, scale = 1.0, content = { image ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        image.resizable().aspectRatio(contentMode = ContentMode.fill).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }, placeholder = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Rectangle().fill(Theme.cardElevated).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                })
                                .frame(width = 74.0, height = 74.0)
                                .clipShape(RoundedRectangle(cornerRadius = 4.0, style = RoundedCornerStyle.continuous)).Compose(composectx)
                            } else {
                                Rectangle().fill(Theme.cardElevated)
                                    .frame(width = 74.0, height = 74.0)
                                    .clipShape(RoundedRectangle(cornerRadius = 4.0, style = RoundedCornerStyle.continuous)).Compose(composectx)
                            }
                        } else {
                            Rectangle().fill(Theme.cardElevated)
                                .frame(width = 74.0, height = 74.0)
                                .clipShape(RoundedRectangle(cornerRadius = 4.0, style = RoundedCornerStyle.continuous)).Compose(composectx)
                        }

                        VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(playlist.title)
                                    .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                                    .foregroundColor(Color.white)
                                    .lineLimit(2).Compose(composectx)

                                if (!playlist.subtitle.isEmpty) {
                                    Text(playlist.subtitle)
                                        .font(Font.system(size = 11.0))
                                        .foregroundColor(Theme.secondaryText)
                                        .lineLimit(1).Compose(composectx)
                                }

                                Text(LocalizedStringKey(stringLiteral = "PLAYLIST"))
                                    .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer(minLength = 0.0).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)

                HStack(spacing = 7.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        compactButton("追加", prominent = true) { -> player.importYouTubePlaylist(playlist) }.Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.top, 11.0).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private val youtubeVideoSection: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.firstTextBaseline) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(if (player.isSearchingYouTube) "検索中…" else "YouTube の検索結果")
                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.accent).Compose(composectx)
                            Spacer().Compose(composectx)
                            Text({
                                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                str.appendInterpolation(player.youtubeResults.count)
                                str.appendLiteral(" 件")
                                LocalizedStringKey(stringInterpolation = str)
                            }())
                                .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.tertiaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 2.0).Compose(composectx)

                    player.youtubeSearchError?.let { error ->
                        Text(error)
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.alert).Compose(composectx)
                    }

                    ForEach(player.youtubeResults) { video ->
                        ComposeBuilder { composectx: ComposeContext ->
                            youtubeCard(video).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    if (player.youtubeResults.isEmpty && !player.isSearchingYouTube && (player.youtubeSearchError == null)) {
                        VStack(spacing = 6.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(LocalizedStringKey(stringLiteral = "YouTube で検索"))
                                    .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.white).Compose(composectx)
                                Text(LocalizedStringKey(stringLiteral = "曲名やアーティスト名を入れて検索してください。再生はストリーミングで、保存したい曲だけダウンロードします。"))
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .multilineTextAlignment(TextAlignment.center).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .frame(maxWidth = Double.infinity)
                        .padding(Edge.Set.vertical, 40.0).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private fun youtubeCard(video: YouTubeVideo): View {
        return ShellCard(padding = 12.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(alignment = VerticalAlignment.top, spacing = 11.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        youtubeThumbnail(video).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(video.title)
                                    .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                                    .foregroundColor(Color.white)
                                    .lineLimit(2).Compose(composectx)

                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(video.channel)
                                    str.appendLiteral(" · ")
                                    str.appendInterpolation(video.durationText)
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)

                                Text(LocalizedStringKey(stringLiteral = "YOUTUBE"))
                                    .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer(minLength = 0.0).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)

                val matchtarget_4 = player.downloadProgress[video.id]
                if (matchtarget_4 != null) {
                    val progress = matchtarget_4
                    ProgressView(value = progress)
                        .tint(Theme.accent)
                        .padding(Edge.Set.top, 10.0).Compose(composectx)
                    Text({
                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                        str.appendLiteral("取得中… ")
                        str.appendInterpolation(Int(progress * 100))
                        str.appendLiteral("%")
                        LocalizedStringKey(stringInterpolation = str)
                    }())
                        .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                        .foregroundColor(Theme.secondaryText)
                        .padding(Edge.Set.top, 4.0).Compose(composectx)
                } else {
                    player.downloadErrors[video.id]?.let { error ->
                        Text(error)
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.alert)
                            .fixedSize(horizontal = false, vertical = true)
                            .padding(Edge.Set.top, 8.0).Compose(composectx)
                    }

                    HStack(spacing = 7.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            compactButton("再生", prominent = true) { -> player.streamYouTube(video) }.Compose(composectx)
                            Button(action = { ->
                                queueVideo = video
                                showVideoActions = true
                            }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Image(systemName = "ellipsis")
                                        .frame(width = 44.0, height = 44.0)
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .accessibilityLabel(LocalizedStringKey(stringLiteral = "曲の操作")).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 11.0).Compose(composectx)
                }
                ComposeResult.ok
            }
        }
    }

    private fun youtubeThumbnail(video: YouTubeVideo): View {
        return Group { ->
            ComposeBuilder { composectx: ComposeContext ->
                linvokeComposable l@{
                    val matchtarget_5 = video.thumbnailURL
                    if (matchtarget_5 != null) {
                        val text = matchtarget_5
                        val matchtarget_6 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                        if (matchtarget_6 != null) {
                            val url = matchtarget_6
                            return@l AsyncImage(url = url, scale = 1.0, content = { image ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    image.resizable().aspectRatio(contentMode = ContentMode.fill).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }, placeholder = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Rectangle().fill(Theme.cardElevated).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)
                        } else {
                            return@l Rectangle().fill(Theme.cardElevated).Compose(composectx)
                        }
                    } else {
                        return@l Rectangle().fill(Theme.cardElevated).Compose(composectx)
                    }
                }
                ComposeResult.ok
            }
        }
        .frame(width = 108.0, height = 60.0)
        .clipShape(RoundedRectangle(cornerRadius = 4.0, style = RoundedCornerStyle.continuous))
    }

    // MARK: Local result card

    private fun resultCard(track: Track, results: Array<Track>): View {
        return ShellCard(padding = 12.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(alignment = VerticalAlignment.top, spacing = 11.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        ArtworkView(track = track, size = 74.0, corner = 2.0).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(track.title)
                                    .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                                    .foregroundColor(Color.white)
                                    .lineLimit(2).Compose(composectx)

                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(track.artist)
                                    str.appendLiteral(" · ")
                                    str.appendInterpolation(track.durationText)
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)

                                Text(track.formatLine)
                                    .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.tertiaryText)
                                    .lineLimit(1)
                                    .minimumScaleFactor(0.7).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer(minLength = 0.0).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)

                HStack(spacing = 7.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        compactButton("再生", prominent = true) { -> player.select(track, context = results) }.Compose(composectx)
                        compactButton("次") { -> player.playNext(track) }.Compose(composectx)
                        compactButton("キュー") { -> player.enqueue(track) }.Compose(composectx)
                        compactButton(if (savedIDs.contains(track.id)) "保存済" else "保存") { ->
                            if (savedIDs.contains(track.id)) {
                                savedIDs.remove(track.id)
                            } else {
                                savedIDs.insert(track.id)
                            }
                        }.Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.top, 11.0).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private fun compactButton(title: String, prominent: Boolean = false, action: () -> Unit): View {
        // ZStack composition: Text.frame(...).background(Capsule) does not
        // render the capsule in SkipUI's Compose backend, while shapes filled
        // inside a ZStack do.
        return Button(action = action) { ->
            ComposeBuilder { composectx: ComposeContext ->
                ZStack { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Capsule().fill(Theme.accent.opacity(if (prominent) 1.0 else 0.72)).Compose(composectx)
                        Text(title)
                            .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                            .foregroundColor(Color.black.opacity(0.9)).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .frame(height = 30.0)
                .frame(maxWidth = Double.infinity).Compose(composectx)
                ComposeResult.ok
            }
        }
        .buttonStyle(PlainButtonStyle.plain)
    }

    private val emptyState: View
        get() {
            return VStack(spacing = 6.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(if (player.library.isEmpty) "音源がありません" else "見つかりません")
                        .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white).Compose(composectx)
                    Text(if (player.library.isEmpty) "ライブラリタブの「音楽を追加」から取り込んでください" else "曲名かアーティスト名を変えて試してください")
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(maxWidth = Double.infinity)
            .padding(Edge.Set.vertical, 40.0)
        }

    private constructor(player: PlayerModel, mode: Binding<SearchView.SearchMode>, localQuery: String = "", youtubeQuery: String = "", recentQueries: Array<String> = (UserDefaults.standard.string(forKey = "recentYouTubeSearches") ?: "").split(separator = "\n").map { it -> String(it) }, queueVideo: YouTubeVideo? = null, showVideoActions: Boolean = false, showVideoPlaylists: Boolean = false, catalogFilter: SearchView.CatalogFilter = SearchView.CatalogFilter.all, catalogPreview: AccountMix? = null, savedIDs: Set<String> = setOf(), ytMode: SearchView.YouTubeSearchMode = SearchView.YouTubeSearchMode.normal, showForYou: Boolean = false, showYouTubeSearch: Boolean = false, showMusicMenu: Boolean = false, musicPage: SearchView.MusicPage = SearchView.MusicPage.home, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._mode = mode
        this._localQuery = skip.ui.State(localQuery)
        this._youtubeQuery = skip.ui.State(youtubeQuery)
        this._recentQueries = skip.ui.State(recentQueries.sref())
        this._queueVideo = skip.ui.State(queueVideo)
        this._showVideoActions = skip.ui.State(showVideoActions)
        this._showVideoPlaylists = skip.ui.State(showVideoPlaylists)
        this._catalogFilter = skip.ui.State(catalogFilter)
        this._catalogPreview = skip.ui.State(catalogPreview)
        this._savedIDs = skip.ui.State(savedIDs.sref())
        this._ytMode = skip.ui.State(ytMode)
        this._showForYou = skip.ui.State(showForYou)
        this._showYouTubeSearch = skip.ui.State(showYouTubeSearch)
        this._showMusicMenu = skip.ui.State(showMusicMenu)
        this._musicPage = skip.ui.State(musicPage)
    }

    constructor(player: PlayerModel, mode: Binding<SearchView.SearchMode>): this(player = player, mode = mode, privatep = null) {
    }

    @androidx.annotation.Keep
    companion object {

        internal fun CatalogFilter(rawValue: String): SearchView.CatalogFilter? = CatalogFilter.init(rawValue = rawValue)

        internal fun SearchMode(rawValue: String): SearchView.SearchMode? = SearchMode.init(rawValue = rawValue)

        internal fun YouTubeSearchMode(rawValue: String): SearchView.YouTubeSearchMode? = YouTubeSearchMode.init(rawValue = rawValue)
    }
}
