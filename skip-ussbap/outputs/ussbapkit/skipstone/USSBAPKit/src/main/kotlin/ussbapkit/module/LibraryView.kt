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

// MARK: - Scope

internal enum class LibraryScope: Identifiable<String> {
    local,
    downloads,
    recent;

    override val id: String
        get() {
            when (this) {
                LibraryScope.local -> return "local"
                LibraryScope.downloads -> return "downloads"
                LibraryScope.recent -> return "recent"
            }
        }

    internal val title: String
        get() {
            when (this) {
                LibraryScope.local -> return "ローカル"
                LibraryScope.downloads -> return "ダウンロード"
                LibraryScope.recent -> return "最近再生"
            }
        }
}

// MARK: - Library

internal class LibraryView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    private var scope: LibraryScope?
        get() = _scope.wrappedValue
        set(newValue) {
            _scope.wrappedValue = newValue
        }
    private var _scope: skip.ui.State<LibraryScope?> = skip.ui.State(null)

    /// Everything that is not a downloaded YouTube track lives in the single
    /// local list.
    private val localTracks: Array<Track>
        get() {
            return player.library.filter { it -> !it.isDownloaded }
        }
    private val downloadedTracks: Array<Track>
        get() {
            return player.library.filter({ it -> it.isDownloaded })
        }

    private fun tracks(for_: LibraryScope): Array<Track> {
        val scope = for_
        when (scope) {
            LibraryScope.local -> return localTracks.sref()
            LibraryScope.downloads -> return downloadedTracks.sref()
            LibraryScope.recent -> return player.recentTracks.sref()
        }
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Group { ->
                ComposeBuilder { composectx: ComposeContext ->
                    linvokeComposable l@{
                        val matchtarget_0 = scope
                        if (matchtarget_0 != null) {
                            val scope = matchtarget_0
                            return@l LibraryDetailView(player = player, scope = scope, tracks = tracks(for_ = scope), onBack = { -> this.scope = null })
                                .id(scope).Compose(composectx)
                        } else {
                            return@l libraryHome.Compose(composectx)
                        }
                    }
                    ComposeResult.ok
                }
            }
            .alert(LocalizedStringKey(stringLiteral = "音楽ライブラリ"), isPresented = Binding(get = { -> player.importMessage != null }, set = { it ->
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
            }).Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedscope by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<LibraryScope?>, Any>) { mutableStateOf(_scope) }
        _scope = rememberedscope

        return super.Evaluate(context, options)
    }

    private val libraryHome: View
        get() {
            return ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            if (player.library.isEmpty) {
                                emptyLibraryCard.Compose(composectx)
                            } else {
                                folderRow(title = "ローカル", count = localTracks.count, icon = "square.stack.fill", hue = 0.55) { -> scope = LibraryScope.local }.Compose(composectx)

                                folderRow(title = "ダウンロード", count = downloadedTracks.count, icon = "arrow.down.circle.fill", hue = 0.10) { -> scope = LibraryScope.downloads }.Compose(composectx)

                                if (!player.recentTracks.isEmpty) {
                                    folderRow(title = "最近再生", count = player.recentTracks.count, icon = "clock.arrow.circlepath", hue = 0.68) { -> scope = LibraryScope.recent }.Compose(composectx)
                                }

                                addMusicRow.Compose(composectx)
                            }

                            if (!player.library.isEmpty) {
                                Text(if (player.isLoadingLibrary) "ライブラリを読み込み中…" else "端末内の FLAC / WAV / ALAC / AAC / MP3 が表示されます。")
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.tertiaryText)
                                    .padding(Edge.Set.top, 8.0).Compose(composectx)
                            }
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.top, 6.0)
                    .padding(Edge.Set.bottom, 18.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val emptyLibraryCard: View
        get() {
            return ShellCard { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "音源がありません"))
                        .font(Font.system(size = 18.0, weight = Font.Weight.bold))
                        .foregroundColor(Color.white).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "FLAC / WAV / AIFF / ALAC / AAC / MP3 を追加すると、曲名・アーティスト・アルバム・ジャケットを読み取って一覧に表示します。"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal = false, vertical = true)
                        .padding(Edge.Set.top, 4.0).Compose(composectx)

                    NeonPillButton(title = "音楽を追加", height = 44.0) { -> player.requestAddMusic() }
                        .padding(Edge.Set.top, 14.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val addMusicRow: View
        get() {
            return Button(action = { -> player.requestAddMusic() }, label = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "plus")
                                .font(Font.system(size = 18.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.accent)
                                .frame(width = 56.0, height = 56.0)
                                .background(RoundedRectangle(cornerRadius = 10.0, style = RoundedCornerStyle.continuous)
                                    .fill(Theme.cardElevated)).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "音楽を追加"))
                                        .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(if (player.isLoadingLibrary) "読み込み中…" else "ファイルを選択")
                                        .font(Font.system(size = 12.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            Spacer().Compose(composectx)

                            Image(systemName = "square.and.arrow.down")
                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                .foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            })
            .buttonStyle(PlainButtonStyle.plain)
            .padding(Edge.Set.top, 8.0)
        }

    private fun folderRow(title: String, count: Int, icon: String, hue: Double, detail: String? = null, action: () -> Unit): View {
        return Button(action = action) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 12.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        ZStack { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                LinearGradient(colors = arrayOf(
                                    Color(hue = hue, saturation = 0.20, brightness = 0.92),
                                    Color(hue = hue + 0.05, saturation = 0.38, brightness = 0.52)
                                ), startPoint = UnitPoint.topLeading, endPoint = UnitPoint.bottomTrailing).Compose(composectx)
                                Image(systemName = icon)
                                    .font(Font.system(size = 22.0, weight = Font.Weight.medium))
                                    .foregroundColor(Color.white.opacity(0.85)).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .frame(width = 56.0, height = 56.0)
                        .clipShape(Rectangle()).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(title)
                                    .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.white).Compose(composectx)
                                Text(detail ?: "${count} 曲")
                                    .font(Font.system(size = 12.0))
                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer().Compose(composectx)

                        Image(systemName = "chevron.right")
                            .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
                ComposeResult.ok
            }
        }
        .buttonStyle(PlainButtonStyle.plain)
    }

    private constructor(player: PlayerModel, scope: LibraryScope? = null, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._scope = skip.ui.State(scope)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }
}

// MARK: - Detail

private sealed class LibraryPage {
    class AlbumsCase: LibraryPage() {
    }
    class ArtistsCase: LibraryPage() {
    }
    class SongsCase: LibraryPage() {
    }
    class AlbumCase(val associated0: String): LibraryPage() {
        override fun equals(other: Any?): Boolean {
            if (other !is AlbumCase) return false
            return associated0 == other.associated0
        }
        override fun hashCode(): Int {
            var result = 1
            result = Hasher.combine(result, associated0)
            return result
        }
    }
    class ArtistCase(val associated0: String): LibraryPage() {
        override fun equals(other: Any?): Boolean {
            if (other !is ArtistCase) return false
            return associated0 == other.associated0
        }
        override fun hashCode(): Int {
            var result = 1
            result = Hasher.combine(result, associated0)
            return result
        }
    }

    internal val title: String
        get() {
            when (this) {
                is LibraryPage.AlbumsCase -> return "アルバム"
                is LibraryPage.ArtistsCase -> return "アーティスト"
                is LibraryPage.SongsCase -> return "すべての曲"
                is LibraryPage.AlbumCase -> {
                    val name = this.associated0
                    return name
                }
                is LibraryPage.ArtistCase -> {
                    val name = this.associated0
                    return name
                }
            }
        }

    @androidx.annotation.Keep
    companion object {
        val albums: LibraryPage = AlbumsCase()
        val artists: LibraryPage = ArtistsCase()
        val songs: LibraryPage = SongsCase()
        fun album(associated0: String): LibraryPage = AlbumCase(associated0)
        fun artist(associated0: String): LibraryPage = ArtistCase(associated0)
    }
}

internal class LibraryDetailView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal val scope: LibraryScope
    internal val tracks: Array<Track>
    internal val onBack: () -> Unit

    /// Drill-down stack: empty = album / artist / song summary.
    private var stack: Array<LibraryPage>
        get() = _stack.wrappedValue.sref({ this.stack = it })
        set(newValue) {
            _stack.wrappedValue = newValue.sref()
        }
    private var _stack: skip.ui.State<Array<LibraryPage>>
    private var barHidden: Boolean
        get() = _barHidden.wrappedValue
        set(newValue) {
            _barHidden.wrappedValue = newValue
        }
    private var _barHidden: skip.ui.State<Boolean>

    private val albums: Array<Tuple2<String, Array<Track>>>
        get() {
            return groupedBy(key = { it -> it.album })
        }

    private val artists: Array<Tuple2<String, Array<Track>>>
        get() {
            return groupedBy(key = { it -> it.artist })
        }

    private fun groupedBy(key: (Track) -> String): Array<Tuple2<String, Array<Track>>> {
        var order: Array<String> = arrayOf()
        var groups: Dictionary<String, Array<Track>> = dictionaryOf()
        for (track in tracks.sref()) {
            val name = key(track)
            if (groups[name] == null) {
                order.append(name)
            }
            groups[name, { arrayOf() }].append(track)
        }
        return order.sorted()
            .map { it -> Tuple2(it, (groups[it] ?: arrayOf()).sref()) }
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            pageContent().Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.top, 50.0)
                    .padding(Edge.Set.bottom, 18.0)
                    .background(GeometryReader { proxy ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Color.clear.preference(key = ScrollOffsetPreferenceKey::class, value = proxy.frame(in_ = GlobalCoordinateSpace.global).minY).Compose(composectx)
                            ComposeResult.ok
                        }
                    }).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .observeScrollOffset(isHidden = Binding({ _barHidden.wrappedValue }, { it -> _barHidden.wrappedValue = it }))
            .overlay(alignment = Alignment.top) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    CollapsibleBackBar(backTitle = backTitle, title = currentTitle, onBack = ::goBack)
                        .offset(y = if (barHidden) -56.0 else 0.0)
                        .opacity(if (barHidden) 0.0 else 1.0)
                        .allowsHitTesting(!barHidden).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedstack by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Array<LibraryPage>>, Any>) { mutableStateOf(_stack) }
        _stack = rememberedstack

        val rememberedbarHidden by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_barHidden) }
        _barHidden = rememberedbarHidden

        val rememberedlistSortRefresh by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Dictionary<String, String>>, Any>) { mutableStateOf(_listSortRefresh) }
        _listSortRefresh = rememberedlistSortRefresh

        return super.Evaluate(context, options)
    }

    private val backTitle: String
        get() {
            if (stack.isEmpty) {
                return "ライブラリ"
            }
            if (stack.count == 1) {
                return scope.title
            }
            return stack[stack.count - 2].title
        }

    private val currentTitle: String
        get() {
            return stack.last?.title ?: scope.title
        }

    private fun open(page: LibraryPage): Unit = stack.append(page)

    private fun goBack() {
        if (stack.isEmpty) {
            onBack()
        } else {
            stack.removeLast()
        }
    }

    private fun pageContent(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            if (scope == LibraryScope.downloads) {
                // Downloads are a single flat list: no album / artist drill-down.
                trackList(title = "ダウンロード", tracks = tracks).Compose(composectx)
            } else {
                val matchtarget_1 = stack.last
                when {
                    matchtarget_1 == null -> librarySummary.Compose(composectx)
                    matchtarget_1 is LibraryPage.AlbumsCase -> albumList.Compose(composectx)
                    matchtarget_1 is LibraryPage.ArtistsCase -> artistList.Compose(composectx)
                    matchtarget_1 is LibraryPage.SongsCase -> songList.Compose(composectx)
                    matchtarget_1 is LibraryPage.AlbumCase -> {
                        val name = matchtarget_1.associated0
                        trackList(title = name, tracks = albums.first(where = { it -> it.name == name })?.tracks ?: arrayOf(), canResumeAlbum = true).Compose(composectx)
                    }
                    matchtarget_1 is LibraryPage.ArtistCase -> {
                        val name = matchtarget_1.associated0
                        trackList(title = name, tracks = artists.first(where = { it -> it.name == name })?.tracks ?: arrayOf()).Compose(composectx)
                    }
                }
            }
            ComposeResult.ok
        }
    }

    private val librarySummary: View
        get() {
            return VStack(spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (tracks.isEmpty) {
                        Text(LocalizedStringKey(stringLiteral = "このフォルダに音源はありません"))
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.secondaryText)
                            .frame(maxWidth = Double.infinity, alignment = Alignment.leading)
                            .padding(Edge.Set.bottom, 2.0).Compose(composectx)
                    }

                    summaryRow(title = "アルバム", detail = "${albums.count} 枚", icon = "square.stack.3d.up.fill") { -> open(LibraryPage.albums) }.Compose(composectx)

                    summaryRow(title = "アーティスト", detail = "${artists.count} 人", icon = "person.2.fill") { -> open(LibraryPage.artists) }.Compose(composectx)

                    summaryRow(title = "すべての曲", detail = "${tracks.count} 曲", icon = "music.note") { -> open(LibraryPage.songs) }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun summaryRow(title: String, detail: String, icon: String, action: () -> Unit): View {
        return Button(action = action) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 12.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Image(systemName = icon)
                            .font(Font.system(size = 18.0, weight = Font.Weight.medium))
                            .foregroundColor(Theme.accent)
                            .frame(width = 28.0).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(title)
                                    .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.white).Compose(composectx)
                                Text(detail)
                                    .font(Font.system(size = 12.0))
                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer().Compose(composectx)

                        Image(systemName = "chevron.right")
                            .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.vertical, 4.0).Compose(composectx)
                ComposeResult.ok
            }
        }
        .buttonStyle(PlainButtonStyle.plain)
    }

    private val albumList: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    listHeader("${albums.count} 枚").Compose(composectx)
                    VStack(spacing = 2.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ForEach(albums, id = { it.name }) { album ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    albumRow(name = album.name, tracks = album.tracks).Compose(composectx)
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

    private val artistList: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    listHeader("${artists.count} 人").Compose(composectx)
                    VStack(spacing = 2.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ForEach(artists, id = { it.name }) { artist ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    artistRow(name = artist.name, tracks = artist.tracks).Compose(composectx)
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

    private val songList: View
        get() = trackList(title = "すべての曲", tracks = tracks)

    private var listSortRefresh: Dictionary<String, String>
        get() = _listSortRefresh.wrappedValue.sref({ this.listSortRefresh = it })
        set(newValue) {
            _listSortRefresh.wrappedValue = newValue.sref()
        }
    private var _listSortRefresh: skip.ui.State<Dictionary<String, String>>

    private fun trackList(title: String, tracks: Array<Track>, canResumeAlbum: Boolean = false): View {
        val mode = listSortRefresh[title] ?: UserDefaults.standard.string(forKey = "librarySort." + title)
        val sortedTracks: Array<Track>
        when (mode) {
            "title" -> {
                sortedTracks = tracks.sorted { it, it_1 -> it.title.localizedCaseInsensitiveCompare(it_1.title) == ComparisonResult.orderedAscending }
            }
            "artist" -> {
                sortedTracks = tracks.sorted l@{ it, it_1 ->
                    if (it.artist == it_1.artist) {
                        return@l it.title.localizedCaseInsensitiveCompare(it_1.title) == ComparisonResult.orderedAscending
                    }
                    return@l it.artist.localizedCaseInsensitiveCompare(it_1.artist) == ComparisonResult.orderedAscending
                }
            }
            else -> sortedTracks = tracks.sref()
        }
        return VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 8.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        NeonPillButton(title = "すべて再生", height = 40.0) { -> player.play(tracks = sortedTracks) }.Compose(composectx)
                        NeonPillButton(title = "シャッフル再生", height = 40.0) { -> player.playShuffled(tracks = sortedTracks) }.Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
                if (canResumeAlbum && !sortedTracks.isEmpty) {
                    Button(LocalizedStringKey(stringLiteral = "続きから再生")) { -> player.resumeAlbum(sortedTracks) }
                        .foregroundColor(Theme.accent)
                        .padding(Edge.Set.vertical, 6.0).Compose(composectx)
                }
                HStack { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        listHeader("${tracks.count} 曲").Compose(composectx)
                        Menu(content = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Button(LocalizedStringKey(stringLiteral = "元の順序")) { -> setSort("default", for_ = title) }.Compose(composectx)
                                Button(LocalizedStringKey(stringLiteral = "曲名")) { -> setSort("title", for_ = title) }.Compose(composectx)
                                Button(LocalizedStringKey(stringLiteral = "アーティスト名")) { -> setSort("artist", for_ = title) }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }, label = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Label(LocalizedStringKey(stringLiteral = "並べ替え"), systemImage = "arrow.up.arrow.down")
                                    .font(Font.system(size = 12.0))
                                    .foregroundColor(Theme.accent).Compose(composectx)
                                ComposeResult.ok
                            }
                        }).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
                VStack(spacing = 2.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        ForEach(sortedTracks) { track ->
                            ComposeBuilder { composectx: ComposeContext ->
                                TrackRow(track = track, player = player, context = sortedTracks).Compose(composectx)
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

    private fun setSort(mode: String, for_: String) {
        val title = for_
        listSortRefresh[title] = mode
        UserDefaults.standard.set(mode, forKey = "librarySort." + title)
    }

    private fun listHeader(text: String): View {
        return Text(text)
            .font(Font.system(size = 10.0, design = Font.Design.monospaced))
            .foregroundColor(Theme.tertiaryText)
            .frame(maxWidth = Double.infinity, alignment = Alignment.leading)
            .padding(Edge.Set.bottom, 2.0)
    }

    private fun albumRow(name: String, tracks: Array<Track>): View {
        return Button(action = { -> open(LibraryPage.album(name)) }, label = { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 10.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        tracks.first.sref()?.let { first ->
                            ArtworkView(track = first, size = 44.0, corner = 2.0).Compose(composectx)
                        }
                        VStack(alignment = HorizontalAlignment.leading, spacing = 1.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(name)
                                    .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                                    .foregroundColor(Color.white)
                                    .lineLimit(1).Compose(composectx)
                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(tracks.count)
                                    str.appendLiteral(" 曲")
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                        Spacer().Compose(composectx)
                        Image(systemName = "chevron.right")
                            .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
                ComposeResult.ok
            }
        })
        .buttonStyle(PlainButtonStyle.plain)
        .padding(Edge.Set.vertical, 4.0)
    }

    private fun artistRow(name: String, tracks: Array<Track>): View {
        return Button(action = { -> open(LibraryPage.artist(name)) }, label = { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 10.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Circle()
                            .fill(LinearGradient(colors = arrayOf(
                                Color(hue = tracks.first?.artworkHue ?: 0.5, saturation = 0.35, brightness = 0.75),
                                Color(hue = (tracks.first?.artworkHue ?: 0.5) + 0.08, saturation = 0.45, brightness = 0.45)
                            ), startPoint = UnitPoint.topLeading, endPoint = UnitPoint.bottomTrailing))
                            .frame(width = 44.0, height = 44.0)
                            .overlay(Text(String(name.prefix(1)))
                                .font(Font.system(size = 16.0, weight = Font.Weight.bold))
                                .foregroundColor(Color.white.opacity(0.9))).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 1.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(name)
                                    .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                                    .foregroundColor(Color.white)
                                    .lineLimit(1).Compose(composectx)
                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(tracks.count)
                                    str.appendLiteral(" 曲")
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                        Spacer().Compose(composectx)
                        Image(systemName = "chevron.right")
                            .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
                ComposeResult.ok
            }
        })
        .buttonStyle(PlainButtonStyle.plain)
        .padding(Edge.Set.vertical, 4.0)
    }

    private constructor(player: PlayerModel, scope: LibraryScope, tracks: Array<Track>, onBack: () -> Unit, stack: Array<LibraryPage> = arrayOf(), barHidden: Boolean = false, listSortRefresh: Dictionary<String, String> = dictionaryOf(), privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this.scope = scope
        this.tracks = tracks.sref()
        this.onBack = onBack
        this._stack = skip.ui.State(stack.sref())
        this._barHidden = skip.ui.State(barHidden)
        this._listSortRefresh = skip.ui.State(listSortRefresh.sref())
    }

    constructor(player: PlayerModel, scope: LibraryScope, tracks: Array<Track>, onBack: () -> Unit): this(player = player, scope = scope, tracks = tracks, onBack = onBack, privatep = null) {
    }
}

// MARK: - Track row

internal class TrackRow: View, MutableStruct {
    internal val track: Track
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    /// Track list this row belongs to (album / artist / songs / downloads);
    /// selecting a row builds the queue from this context when set.
    internal var context: Array<Track>? = null
        get() = field.sref({ this.context = it })
        set(newValue) {
            @Suppress("NAME_SHADOWING") val newValue = newValue.sref()
            willmutate()
            field = newValue
            didmutate()
        }

    private val isCurrent: Boolean
        get() {
            return player.current?.id == track.id
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Button(action = { -> player.select(track, context = context) }, label = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ArtworkView(track = track, size = 40.0, corner = 2.0).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 1.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(track.title)
                                        .font(Font.system(size = 13.0, weight = Font.Weight.medium))
                                        .foregroundColor(if (isCurrent) Theme.accent else Color.white)
                                        .lineLimit(1).Compose(composectx)
                                    Text(if (track.isStreaming) "YouTube · ストリーミング" else "${track.artist} · ${if (track.isDownloaded) "ダウンロード済み" else "端末内"} · ${track.sampleRateText}")
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText)
                                        .lineLimit(1).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            Spacer().Compose(composectx)

                            Text(track.durationText)
                                .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                .foregroundColor(Theme.tertiaryText).Compose(composectx)

                            Image(systemName = if (isCurrent && player.isPlaying) "speaker.wave.2.fill" else "play.fill")
                                .font(Font.system(size = 10.0, weight = Font.Weight.semibold))
                                .foregroundColor(if (isCurrent) Theme.accent else Theme.tertiaryText)
                                .frame(width = 22.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            })
            .buttonStyle(PlainButtonStyle.plain)
            .padding(Edge.Set.vertical, 3.0)
            .contextMenu { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> player.select(track, context = context) }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Label(LocalizedStringKey(stringLiteral = "再生"), systemImage = "play.fill").Compose(composectx)
                            ComposeResult.ok
                        }
                    }).Compose(composectx)

                    Button(action = { -> player.playNext(track) }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Label(LocalizedStringKey(stringLiteral = "次に再生"), systemImage = "text.line.first.and.arrowtriangle.forward").Compose(composectx)
                            ComposeResult.ok
                        }
                    }).Compose(composectx)

                    Button(action = { -> player.enqueue(track) }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Label(LocalizedStringKey(stringLiteral = "キューに追加"), systemImage = "text.badge.plus").Compose(composectx)
                            ComposeResult.ok
                        }
                    }).Compose(composectx)

                    track.videoID?.let { videoID ->
                        Button(action = { -> player.downloadYouTube(YouTubeVideo(id = videoID, title = track.title, channel = track.artist, duration = Int(track.duration), thumbnailURL = null), autoplay = false) }, label = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Label(if (player.downloadProgress[videoID] == null) "ダウンロード" else "ダウンロード中…", systemImage = "arrow.down.circle").Compose(composectx)
                                ComposeResult.ok
                            }
                        })
                        .disabled(player.downloadProgress[videoID] != null).Compose(composectx)
                    }

                    if (!player.playlists.isEmpty) {
                        Menu(content = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ForEach(player.playlists) { playlist ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Button(playlist.name) { -> player.add(track, to = playlist) }.Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }, label = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Label(LocalizedStringKey(stringLiteral = "プレイリストに追加"), systemImage = "music.note.list").Compose(composectx)
                                ComposeResult.ok
                            }
                        }).Compose(composectx)
                    }

                    if (track.isDownloaded) {
                        Button(action = { -> player.deleteDownload(track) }, label = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Label(LocalizedStringKey(stringLiteral = "ダウンロードを削除"), systemImage = "trash").Compose(composectx)
                                ComposeResult.ok
                            }
                        }).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(track: Track, player: PlayerModel, context: Array<Track>? = null) {
        this.track = track.sref()
        this._player = skip.ui.Bindable(player)
        this.context = context
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = TrackRow(track, player, context)
}
