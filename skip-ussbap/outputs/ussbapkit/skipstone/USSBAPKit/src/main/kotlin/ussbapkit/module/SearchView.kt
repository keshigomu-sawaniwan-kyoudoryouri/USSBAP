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

    private var query: String
        get() = _query.wrappedValue
        set(newValue) {
            _query.wrappedValue = newValue
        }
    private var _query: skip.ui.State<String>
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
    private var showDestinationDialog: Boolean
        get() = _showDestinationDialog.wrappedValue
        set(newValue) {
            _showDestinationDialog.wrappedValue = newValue
        }
    private var _showDestinationDialog: skip.ui.State<Boolean>

    @androidx.annotation.Keep
    internal enum class SearchMode(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
        local("ローカル"),
        youtube("YouTube");

        override val id: String
            get() = rawValue

        @androidx.annotation.Keep
        companion object: CaseIterableCompanion<SearchView.SearchMode> {
            fun init(rawValue: String): SearchView.SearchMode? {
                return when (rawValue) {
                    "ローカル" -> SearchMode.local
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
        get() = query.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines)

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
                ScrollView(showsIndicators = false) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        ForYouView(player = player, onClose = { -> showForYou = false }).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)
            } else {
                searchContent.Compose(composectx)
            }
            ComposeResult.ok
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedquery by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_query) }
        _query = rememberedquery

        val rememberedsavedIDs by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Set<String>>, Any>) { mutableStateOf(_savedIDs) }
        _savedIDs = rememberedsavedIDs

        val rememberedytMode by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<SearchView.YouTubeSearchMode>, Any>) { mutableStateOf(_ytMode) }
        _ytMode = rememberedytMode

        val rememberedshowForYou by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showForYou) }
        _showForYou = rememberedshowForYou

        val rememberedshowDestinationDialog by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showDestinationDialog) }
        _showDestinationDialog = rememberedshowDestinationDialog

        return super.Evaluate(context, options)
    }

    private val searchContent: View
        get() {
            return ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 14.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            DeckSectionTitle(text = "SEARCH").Compose(composectx)
                            Text(if (mode == SearchView.SearchMode.local) "ローカル音源から曲名・アーティスト名で検索" else "YouTube を検索し、そのままストリーミング再生できます。保存は各曲のダウンロードから")
                                .font(Font.system(size = 11.0))
                                .foregroundColor(Theme.secondaryText).Compose(composectx)

                            // Single destination switcher: FOR YOU / ローカル / YouTube.
                            Button(action = { -> showDestinationDialog = true }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ZStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Capsule().fill(Theme.cardElevated).Compose(composectx)
                                            HStack(spacing = 6.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Text({
                                                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                                        str.appendLiteral("検索先: ")
                                                        str.appendInterpolation(if (showForYou) "FOR YOU" else mode.rawValue)
                                                        LocalizedStringKey(stringInterpolation = str)
                                                    }())
                                                        .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                                                        .foregroundColor(Color.white).Compose(composectx)
                                                    Image(systemName = "chevron.down")
                                                        .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                                        .foregroundColor(Color.white).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }.Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .frame(height = 38.0)
                                    .frame(maxWidth = Double.infinity).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .buttonStyle(PlainButtonStyle.plain)
                            .confirmationDialog(LocalizedStringKey(stringLiteral = "検索先を選択"), isPresented = Binding({ _showDestinationDialog.wrappedValue }, { it -> _showDestinationDialog.wrappedValue = it })) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(LocalizedStringKey(stringLiteral = "FOR YOU")) { -> showForYou = true }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "ローカル")) { ->
                                        mode = SearchView.SearchMode.local
                                        showForYou = false
                                    }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "YouTube")) { ->
                                        mode = SearchView.SearchMode.youtube
                                        showForYou = false
                                    }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            if (mode == SearchView.SearchMode.youtube) {
                                ytModePicker.Compose(composectx)
                            }
                            searchField.Compose(composectx)

                            if (mode == SearchView.SearchMode.local) {
                                localSection.Compose(composectx)
                            } else {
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
        }

    // MARK: Mode

    // MARK: Search field

    private val searchField: View
        get() {
            return HStack(spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Image(systemName = "magnifyingglass")
                        .font(Font.system(size = 17.0, weight = Font.Weight.medium))
                        .foregroundColor(Theme.accent).Compose(composectx)

                    TextField(if (mode == SearchView.SearchMode.local) "曲名・アーティスト名" else (if (ytMode == SearchView.YouTubeSearchMode.presenting) "アーティスト名（Presentingを検索）" else "YouTube で検索"), text = Binding({ _query.wrappedValue }, { it -> _query.wrappedValue = it }))
                        .font(Font.system(size = 15.0))
                        .foregroundColor(Color.white)
                        .tint(Theme.accent)
                        .textInputAutocapitalization(TextInputAutocapitalization.never)
                        .submitLabel(SubmitLabel.search)
                        .onSubmit { -> runSearch() }.Compose(composectx)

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
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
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
        if (mode == SearchView.SearchMode.youtube) {
            when (ytMode) {
                SearchView.YouTubeSearchMode.normal -> player.searchYouTube(trimmed, mode = "normal")
                SearchView.YouTubeSearchMode.artist -> player.searchYouTube(trimmed, mode = "artist")
                SearchView.YouTubeSearchMode.presenting -> player.searchYouTubePlaylists(trimmed)
            }
        }
    }

    // MARK: YouTube search mode

    private val ytModePicker: View
        get() {
            return HStack(spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(YouTubeSearchMode.allCases) { item ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(action = { -> ytMode = item }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ZStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Capsule().fill(if (ytMode == item) Theme.accent else Theme.cardElevated).Compose(composectx)
                                            Text(item.rawValue)
                                                .font(Font.system(size = 12.0, weight = Font.Weight.bold))
                                                .foregroundColor(if (ytMode == item) Color.black.opacity(0.9) else Color.white)
                                                .padding(Edge.Set.horizontal, 8.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .frame(height = 28.0)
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
        }

    // MARK: Local results

    private val localSection: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    youtubeNotice.Compose(composectx)

                    HStack(alignment = VerticalAlignment.firstTextBaseline) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(if (trimmed.isEmpty) "あなたへのおすすめ" else "検索結果")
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

                    if (trimmed.isEmpty) {
                        Text(LocalizedStringKey(stringLiteral = "検索・再生・保存の傾向から選択"))
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.tertiaryText)
                            .padding(Edge.Set.top, -8.0).Compose(composectx)
                    }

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

    private val youtubeNotice: View
        get() {
            return ShellCard(padding = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.top, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "play.rectangle.fill")
                                .font(Font.system(size = 20.0))
                                .foregroundColor(Theme.alert)
                                .padding(Edge.Set.top, 1.0).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    HStack(spacing = 6.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(LocalizedStringKey(stringLiteral = "YOUTUBE SEARCH"))
                                                .font(Font.system(size = 11.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                                .tracking(0.8)
                                                .foregroundColor(Color.white).Compose(composectx)
                                            Text(LocalizedStringKey(stringLiteral = "BETA"))
                                                .font(Font.system(size = 8.0, weight = Font.Weight.heavy, design = Font.Design.monospaced))
                                                .foregroundColor(Theme.alert)
                                                .padding(Edge.Set.horizontal, 5.0)
                                                .padding(Edge.Set.vertical, 2.0)
                                                .overlay(Capsule().stroke(Theme.alert.opacity(0.5), lineWidth = 1.0)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "上のタブを YouTube に切り替えると、動画を検索してそのまま再生できます。ダウンロードは各曲の「ダウンロード」から。非公式の経路なので、予告なく使えなくなることがあります。"))
                                        .font(Font.system(size = 11.0))
                                        .foregroundColor(Theme.secondaryText)
                                        .fixedSize(horizontal = false, vertical = true).Compose(composectx)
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

    // MARK: YouTube results

    private val youtubeSection: View
        get() {
            return if (ytMode == SearchView.YouTubeSearchMode.presenting) {
                presentingSection
            } else {
                youtubeVideoSection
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
                        val matchtarget_0 = playlist.thumbnailURL
                        if (matchtarget_0 != null) {
                            val text = matchtarget_0
                            val matchtarget_1 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                            if (matchtarget_1 != null) {
                                val url = matchtarget_1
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

                val matchtarget_2 = player.downloadProgress[video.id]
                if (matchtarget_2 != null) {
                    val progress = matchtarget_2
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
                            compactButton("ダウンロード") { -> player.downloadYouTube(video, autoplay = false) }.Compose(composectx)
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
                    val matchtarget_3 = video.thumbnailURL
                    if (matchtarget_3 != null) {
                        val text = matchtarget_3
                        val matchtarget_4 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                        if (matchtarget_4 != null) {
                            val url = matchtarget_4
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

    private constructor(player: PlayerModel, mode: Binding<SearchView.SearchMode>, query: String = "", savedIDs: Set<String> = setOf(), ytMode: SearchView.YouTubeSearchMode = SearchView.YouTubeSearchMode.normal, showForYou: Boolean = false, showDestinationDialog: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._mode = mode
        this._query = skip.ui.State(query)
        this._savedIDs = skip.ui.State(savedIDs.sref())
        this._ytMode = skip.ui.State(ytMode)
        this._showForYou = skip.ui.State(showForYou)
        this._showDestinationDialog = skip.ui.State(showDestinationDialog)
    }

    constructor(player: PlayerModel, mode: Binding<SearchView.SearchMode>): this(player = player, mode = mode, privatep = null) {
    }

    @androidx.annotation.Keep
    companion object {

        internal fun SearchMode(rawValue: String): SearchView.SearchMode? = SearchMode.init(rawValue = rawValue)

        internal fun YouTubeSearchMode(rawValue: String): SearchView.YouTubeSearchMode? = YouTubeSearchMode.init(rawValue = rawValue)
    }
}
