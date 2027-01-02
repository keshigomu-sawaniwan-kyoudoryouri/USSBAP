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

// MARK: - Playlists

internal class PlaylistsView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>

    private var showNewPlaylist: Boolean
        get() = _showNewPlaylist.wrappedValue
        set(newValue) {
            _showNewPlaylist.wrappedValue = newValue
        }
    private var _showNewPlaylist: skip.ui.State<Boolean>
    private var newName: String
        get() = _newName.wrappedValue
        set(newValue) {
            _newName.wrappedValue = newValue
        }
    private var _newName: skip.ui.State<String>
    private var selected: PlaylistSummary?
        get() = _selected.wrappedValue.sref({ this.selected = it })
        set(newValue) {
            _selected.wrappedValue = newValue.sref()
        }
    private var _selected: skip.ui.State<PlaylistSummary?> = skip.ui.State(null)
    private var renameTarget: PlaylistSummary?
        get() = _renameTarget.wrappedValue.sref({ this.renameTarget = it })
        set(newValue) {
            _renameTarget.wrappedValue = newValue.sref()
        }
    private var _renameTarget: skip.ui.State<PlaylistSummary?> = skip.ui.State(null)
    private var smartRule: PlaylistsView.SmartRule?
        get() = _smartRule.wrappedValue
        set(newValue) {
            _smartRule.wrappedValue = newValue
        }
    private var _smartRule: skip.ui.State<PlaylistsView.SmartRule?> = skip.ui.State(null)

    @androidx.annotation.Keep
    internal enum class SmartRule(override val rawValue: String, @Suppress("UNUSED_PARAMETER") unusedp: Nothing? = null): CaseIterable, Identifiable<String>, RawRepresentable<String> {
        lossless("lossless"),
        unheard("unheard"),
        favoriteDownloads("favoriteDownloads"),
        recent("recent"),
        today("today"),
        yesterday("yesterday");
        override val id: String
            get() = rawValue
        internal val title: String
            get() {
                when (this) {
                    PlaylistsView.SmartRule.lossless -> return "端末内のFLAC"
                    PlaylistsView.SmartRule.unheard -> return "まだ聴いていない曲"
                    PlaylistsView.SmartRule.favoriteDownloads -> return "よく聴くダウンロード"
                    PlaylistsView.SmartRule.recent -> return "最近再生した曲"
                    PlaylistsView.SmartRule.today -> return "今日聴いた曲"
                    PlaylistsView.SmartRule.yesterday -> return "昨日聴いた曲"
                }
            }

        @androidx.annotation.Keep
        companion object: CaseIterableCompanion<PlaylistsView.SmartRule> {
            fun init(rawValue: String): PlaylistsView.SmartRule? {
                return when (rawValue) {
                    "lossless" -> SmartRule.lossless
                    "unheard" -> SmartRule.unheard
                    "favoriteDownloads" -> SmartRule.favoriteDownloads
                    "recent" -> SmartRule.recent
                    "today" -> SmartRule.today
                    "yesterday" -> SmartRule.yesterday
                    else -> null
                }
            }

            override val allCases: Array<PlaylistsView.SmartRule>
                get() = arrayOf(lossless, unheard, favoriteDownloads, recent, today, yesterday)
        }
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Group { ->
                ComposeBuilder { composectx: ComposeContext ->
                    linvokeComposable l@{
                        val matchtarget_0 = smartRule
                        if (matchtarget_0 != null) {
                            val rule = matchtarget_0
                            return@l smartDetails(rule).Compose(composectx)
                        } else {
                            val matchtarget_1 = selected
                            if (matchtarget_1 != null) {
                                val selected = matchtarget_1
                                return@l PlaylistDetailView(player = player, playlist = selected) { -> this.selected = null }.Compose(composectx)
                            } else {
                                return@l list.Compose(composectx)
                            }
                        }
                    }
                    ComposeResult.ok
                }
            }
            .alert(LocalizedStringKey(stringLiteral = "プレイリスト"), isPresented = Binding(get = { -> player.importMessage != null }, set = { it ->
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
            .sheet(item = Binding({ _renameTarget.wrappedValue }, { it -> _renameTarget.wrappedValue = it })) { playlist ->
                ComposeBuilder { composectx: ComposeContext ->
                    PlaylistNameSheet(title = "名前を変更", initialName = playlist.name) { name -> player.renamePlaylist(playlist, to = name) }.Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedshowNewPlaylist by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showNewPlaylist) }
        _showNewPlaylist = rememberedshowNewPlaylist

        val rememberednewName by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_newName) }
        _newName = rememberednewName

        val rememberedselected by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<PlaylistSummary?>, Any>) { mutableStateOf(_selected) }
        _selected = rememberedselected

        val rememberedrenameTarget by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<PlaylistSummary?>, Any>) { mutableStateOf(_renameTarget) }
        _renameTarget = rememberedrenameTarget

        val rememberedsmartRule by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<PlaylistsView.SmartRule?>, Any>) { mutableStateOf(_smartRule) }
        _smartRule = rememberedsmartRule

        return super.Evaluate(context, options)
    }

    private val list: View
        get() {
            return ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            NeonPillButton(title = "＋ 新規プレイリスト", height = 44.0) { ->
                                newName = ""
                                showNewPlaylist = true
                            }
                            .alert(LocalizedStringKey(stringLiteral = "新しいプレイリスト"), isPresented = Binding({ _showNewPlaylist.wrappedValue }, { it -> _showNewPlaylist.wrappedValue = it })) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    TextField(LocalizedStringKey(stringLiteral = "プレイリスト名"), text = Binding({ _newName.wrappedValue }, { it -> _newName.wrappedValue = it })).Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "作成")) { ->
                                        val name = newName
                                        newName = ""
                                        player.createPlaylist(named = name) { created ->
                                            if (created != null) {
                                                selected = created
                                            }
                                        }
                                    }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { -> newName = "" }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            DeckSectionTitle(text = "スマートプレイリスト").Compose(composectx)
                            ForEach(SmartRule.allCases) { rule ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(action = { ->
                                        smartRule = rule
                                        player.loadSmartPlaylist(rule.rawValue)
                                    }) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            HStack { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Text(rule.title).foregroundColor(Color.white).Compose(composectx)
                                                    Spacer().Compose(composectx)
                                                    Image(systemName = "chevron.right").foregroundColor(Theme.accent).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .padding(Edge.Set.vertical, 8.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            DeckSectionTitle(text = "マイプレイリスト").Compose(composectx)
                            if (player.playlists.isEmpty) {
                                emptyCard.Compose(composectx)
                            } else {
                                ForEach(player.playlists) { playlist ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        playlistRow(playlist).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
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
            .onAppear { -> player.reloadPlaylists() }
        }

    private fun smartDetails(rule: PlaylistsView.SmartRule): View {
        return ScrollView { ->
            ComposeBuilder { composectx: ComposeContext ->
                LazyVStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        HStack { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Button(LocalizedStringKey(stringLiteral = "戻る")) { -> smartRule = null }.foregroundColor(Theme.accent).Compose(composectx)
                                Spacer().Compose(composectx)
                                Button(LocalizedStringKey(stringLiteral = "更新")) { -> player.loadSmartPlaylist(rule.rawValue) }.foregroundColor(Theme.accent).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                        DeckSectionTitle(text = rule.title).Compose(composectx)
                        if (player.smartPlaylistLoading) {
                            ProgressView().Compose(composectx)
                        } else if (player.smartPlaylistTracks.isEmpty) {
                            Text(LocalizedStringKey(stringLiteral = "条件に合う曲がありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                        } else {
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    NeonPillButton(title = "すべて再生", height = 40.0) { -> player.play(tracks = player.smartPlaylistTracks) }.Compose(composectx)
                                    NeonPillButton(title = "シャッフル", height = 40.0) { -> player.playShuffled(tracks = player.smartPlaylistTracks) }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "この一覧をプレイリストに保存")) { -> player.saveSmartSnapshot(rule.title) }
                                .foregroundColor(Theme.accent).Compose(composectx)
                            ForEach(player.smartPlaylistTracks) { track ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    TrackRow(track = track, player = player, context = player.smartPlaylistTracks).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        }
                        ComposeResult.ok
                    }
                }
                .padding(14.0).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private val emptyCard: View
        get() {
            return ShellCard { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 14.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            PlaylistRing(hue = 0.52, size = 58.0).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "プレイリストはまだありません"))
                                        .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "「＋ 新規プレイリスト」で作成し、ライブラリの曲を長押しして追加します。"))
                                        .font(Font.system(size = 11.0))
                                        .foregroundColor(Theme.secondaryText)
                                        .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Text({
                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                        str.appendLiteral("ローカル音源は ")
                        str.appendInterpolation(player.library.count)
                        str.appendLiteral(" 曲です。")
                        LocalizedStringKey(stringInterpolation = str)
                    }())
                        .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                        .foregroundColor(Theme.tertiaryText)
                        .padding(Edge.Set.top, 12.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun playlistRow(playlist: PlaylistSummary): View {
        return Button(action = { -> selected = playlist }, label = { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 12.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        PlaylistRing(hue = hue(for_ = playlist), size = 52.0).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(playlist.name)
                                    .font(Font.system(size = 16.0, weight = Font.Weight.semibold))
                                    .foregroundColor(Color.white)
                                    .lineLimit(1).Compose(composectx)
                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(playlist.trackCount)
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
                }
                .padding(Edge.Set.vertical, 4.0).Compose(composectx)
                ComposeResult.ok
            }
        })
        .buttonStyle(PlainButtonStyle.plain)
        .contextMenu { ->
            ComposeBuilder { composectx: ComposeContext ->
                Button(action = { -> player.pinPlaylist(playlist) }, label = { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Label(LocalizedStringKey(stringLiteral = "ホーム画面に追加"), systemImage = "plus.app").Compose(composectx)
                        ComposeResult.ok
                    }
                }).Compose(composectx)
                Button(action = { -> renameTarget = playlist }, label = { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Label(LocalizedStringKey(stringLiteral = "名前を変更"), systemImage = "pencil").Compose(composectx)
                        ComposeResult.ok
                    }
                }).Compose(composectx)

                Button(role = ButtonRole.destructive, action = { -> player.deletePlaylist(playlist) }, label = { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Label(LocalizedStringKey(stringLiteral = "削除"), systemImage = "trash").Compose(composectx)
                        ComposeResult.ok
                    }
                }).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private fun hue(for_: PlaylistSummary): Double {
        val playlist = for_
        var seed = 0
        for (unit in playlist.name.utf16.sref()) {
            seed += Int(unit)
        }
        return Double(seed % 100) / 100.0
    }

    private constructor(player: PlayerModel, showNewPlaylist: Boolean = false, newName: String = "", selected: PlaylistSummary? = null, renameTarget: PlaylistSummary? = null, smartRule: PlaylistsView.SmartRule? = null, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._showNewPlaylist = skip.ui.State(showNewPlaylist)
        this._newName = skip.ui.State(newName)
        this._selected = skip.ui.State(selected.sref())
        this._renameTarget = skip.ui.State(renameTarget.sref())
        this._smartRule = skip.ui.State(smartRule)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }

    @androidx.annotation.Keep
    companion object {

        internal fun SmartRule(rawValue: String): PlaylistsView.SmartRule? = SmartRule.init(rawValue = rawValue)
    }
}

// MARK: - Detail

internal class PlaylistDetailView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal val playlist: PlaylistSummary
    internal val onBack: () -> Unit

    private var tracks: Array<Track>
        get() = _tracks.wrappedValue.sref({ this.tracks = it })
        set(newValue) {
            _tracks.wrappedValue = newValue.sref()
        }
    private var _tracks: skip.ui.State<Array<Track>>
    private var barHidden: Boolean
        get() = _barHidden.wrappedValue
        set(newValue) {
            _barHidden.wrappedValue = newValue
        }
    private var _barHidden: skip.ui.State<Boolean>
    private var isSelecting: Boolean
        get() = _isSelecting.wrappedValue
        set(newValue) {
            _isSelecting.wrappedValue = newValue
        }
    private var _isSelecting: skip.ui.State<Boolean>
    private var selectedIDs: Set<String>
        get() = _selectedIDs.wrappedValue.sref({ this.selectedIDs = it })
        set(newValue) {
            _selectedIDs.wrappedValue = newValue.sref()
        }
    private var _selectedIDs: skip.ui.State<Set<String>>
    private var showSelectionActions: Boolean
        get() = _showSelectionActions.wrappedValue
        set(newValue) {
            _showSelectionActions.wrappedValue = newValue
        }
    private var _showSelectionActions: skip.ui.State<Boolean>
    private var showTargetPlaylist: Boolean
        get() = _showTargetPlaylist.wrappedValue
        set(newValue) {
            _showTargetPlaylist.wrappedValue = newValue
        }
    private var _showTargetPlaylist: skip.ui.State<Boolean>
    private var moveSelection: Boolean
        get() = _moveSelection.wrappedValue
        set(newValue) {
            _moveSelection.wrappedValue = newValue
        }
    private var _moveSelection: skip.ui.State<Boolean>

    private fun finishSelection(target: PlaylistSummary?, move: Boolean) {
        val selection = tracks.filter { it -> selectedIDs.contains(it.id) }
        player.editPlaylistTracks(selection, source = playlist, target = target, move = move)
        selectedIDs.removeAll()
        isSelecting = false
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            if (tracks.isEmpty) {
                                emptyCard.Compose(composectx)
                            } else {
                                HStack { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text({
                                            val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                            str.appendInterpolation(tracks.count)
                                            str.appendLiteral(" 曲")
                                            LocalizedStringKey(stringInterpolation = str)
                                        }())
                                            .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                        Spacer().Compose(composectx)
                                        Button(if (isSelecting) "完了" else "複数選択") { ->
                                            isSelecting = !isSelecting
                                            selectedIDs.removeAll()
                                        }
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                if (isSelecting) {
                                    HStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(LocalizedStringKey(stringLiteral = "すべて選択")) { ->
                                                selectedIDs = Set(tracks.map { it -> it.id })
                                            }.Compose(composectx)
                                            Spacer().Compose(composectx)
                                            Button({
                                                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                                str.appendInterpolation(selectedIDs.count)
                                                str.appendLiteral(" 曲を操作")
                                                LocalizedStringKey(stringInterpolation = str)
                                            }()) { -> showSelectionActions = true }
                                                .disabled(selectedIDs.isEmpty).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .foregroundColor(Theme.accent).Compose(composectx)
                                }

                                HStack(spacing = 8.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        NeonPillButton(title = "すべて再生", height = 40.0) { -> player.play(tracks = tracks) }.Compose(composectx)
                                        NeonPillButton(title = "シャッフル再生", height = 40.0) { -> player.playShuffled(tracks = tracks) }.Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                if (playlist.sourceID != null || playlist.name == "高く評価した曲") {
                                    Button(action = { -> player.refreshPlaylist(playlist) }, label = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            HStack(spacing = 5.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Image(systemName = "arrow.clockwise.circle")
                                                        .font(Font.system(size = 12.0, weight = Font.Weight.semibold)).Compose(composectx)
                                                    Text(LocalizedStringKey(stringLiteral = "YouTubeから更新"))
                                                        .font(Font.system(size = 12.0, weight = Font.Weight.bold)).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .foregroundColor(Theme.accent)
                                            .padding(Edge.Set.horizontal, 12.0)
                                            .padding(Edge.Set.vertical, 7.0)
                                            .background(Capsule().fill(Theme.cardElevated))
                                            .overlay(Capsule().stroke(Theme.accent.opacity(0.4), lineWidth = 1.0)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    })
                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                }

                                if (isSelecting) {
                                    ForEach(Array(tracks.enumerated()), id = { it.offset }) { (_, track) ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(action = { ->
                                                if (selectedIDs.contains(track.id)) {
                                                    selectedIDs.remove(track.id)
                                                } else {
                                                    selectedIDs.insert(track.id)
                                                }
                                            }) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    HStack { ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Image(systemName = if (selectedIDs.contains(track.id)) "checkmark.circle.fill" else "circle")
                                                                .foregroundColor(Theme.accent).Compose(composectx)
                                                            Text(track.title).foregroundColor(Color.white).Compose(composectx)
                                                            Spacer().Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }
                                                    .padding(Edge.Set.vertical, 8.0).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                } else {
                                    ForEach(tracks) { track ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            HStack(spacing = 4.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    TrackRow(track = track, player = player, context = tracks).Compose(composectx)
                                                    Button(action = { ->
                                                        player.remove(track, from = playlist) { -> load() }
                                                    }, label = { ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Image(systemName = "minus.circle")
                                                                .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                                                                .foregroundColor(Theme.tertiaryText)
                                                                .padding(6.0).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    })
                                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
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
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.top, 54.0)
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
                    CollapsibleBackBar(backTitle = "プレイリスト", title = playlist.name, onBack = onBack)
                        .offset(y = if (barHidden) -56.0 else 0.0)
                        .opacity(if (barHidden) 0.0 else 1.0)
                        .allowsHitTesting(!barHidden).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .confirmationDialog(LocalizedStringKey(stringLiteral = "選択した曲の操作"), isPresented = Binding({ _showSelectionActions.wrappedValue }, { it -> _showSelectionActions.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(LocalizedStringKey(stringLiteral = "別のプレイリストにコピー")) { ->
                        moveSelection = false
                        showTargetPlaylist = true
                    }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "別のプレイリストに移動")) { ->
                        moveSelection = true
                        showTargetPlaylist = true
                    }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "このプレイリストから削除"), role = ButtonRole.destructive) { -> finishSelection(target = null, move = true) }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showTargetPlaylist.wrappedValue }, { it -> _showTargetPlaylist.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            DeckSectionTitle(text = if (moveSelection) "移動先" else "コピー先").Compose(composectx)
                            val targets = player.playlists.filter { it -> it.id != playlist.id }
                            if (targets.isEmpty) {
                                Text(LocalizedStringKey(stringLiteral = "ほかのプレイリストがありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                            }
                            ForEach(targets) { target ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(target.name) { ->
                                        finishSelection(target = target, move = moveSelection)
                                        showTargetPlaylist = false
                                    }
                                    .foregroundColor(Color.white).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "閉じる")) { -> showTargetPlaylist = false }.foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(16.0)
                    .frame(maxWidth = Double.infinity, maxHeight = Double.infinity, alignment = Alignment.topLeading)
                    .background(Theme.background).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .onAppear { -> load() }
            .onChange(of = player.playlists) { _ -> load() }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedtracks by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Array<Track>>, Any>) { mutableStateOf(_tracks) }
        _tracks = rememberedtracks

        val rememberedbarHidden by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_barHidden) }
        _barHidden = rememberedbarHidden

        val rememberedisSelecting by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_isSelecting) }
        _isSelecting = rememberedisSelecting

        val rememberedselectedIDs by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Set<String>>, Any>) { mutableStateOf(_selectedIDs) }
        _selectedIDs = rememberedselectedIDs

        val rememberedshowSelectionActions by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showSelectionActions) }
        _showSelectionActions = rememberedshowSelectionActions

        val rememberedshowTargetPlaylist by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showTargetPlaylist) }
        _showTargetPlaylist = rememberedshowTargetPlaylist

        val rememberedmoveSelection by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_moveSelection) }
        _moveSelection = rememberedmoveSelection

        return super.Evaluate(context, options)
    }

    private val emptyCard: View
        get() {
            return ShellCard { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "曲がありません"))
                        .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "ライブラリの曲を長押しして「プレイリストに追加」を選ぶと、ここに追加されます。"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.secondaryText)
                        .fixedSize(horizontal = false, vertical = true)
                        .padding(Edge.Set.top, 4.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun load() {
        player.tracks(in_ = playlist) { loaded -> tracks = loaded }
    }

    private constructor(player: PlayerModel, playlist: PlaylistSummary, onBack: () -> Unit, tracks: Array<Track> = arrayOf(), barHidden: Boolean = false, isSelecting: Boolean = false, selectedIDs: Set<String> = setOf(), showSelectionActions: Boolean = false, showTargetPlaylist: Boolean = false, moveSelection: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this.playlist = playlist.sref()
        this.onBack = onBack
        this._tracks = skip.ui.State(tracks.sref())
        this._barHidden = skip.ui.State(barHidden)
        this._isSelecting = skip.ui.State(isSelecting)
        this._selectedIDs = skip.ui.State(selectedIDs.sref())
        this._showSelectionActions = skip.ui.State(showSelectionActions)
        this._showTargetPlaylist = skip.ui.State(showTargetPlaylist)
        this._moveSelection = skip.ui.State(moveSelection)
    }

    constructor(player: PlayerModel, playlist: PlaylistSummary, onBack: () -> Unit): this(player = player, playlist = playlist, onBack = onBack, privatep = null) {
    }
}

// MARK: - Name sheet

private class PlaylistNameSheet: View {
    private lateinit var dismiss: DismissAction

    internal val title: String
    internal val onSave: (String) -> Unit
    private var name: String
        get() = _name.wrappedValue
        set(newValue) {
            _name.wrappedValue = newValue
        }
    private var _name: skip.ui.State<String>

    internal constructor(title: String, initialName: String, onSave: (String) -> Unit) {
        this.title = title
        this.onSave = onSave
        _name = State(initialValue = initialName)
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            NavigationStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Form { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            TextField(LocalizedStringKey(stringLiteral = "プレイリスト名"), text = Binding({ _name.wrappedValue }, { it -> _name.wrappedValue = it })).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .navigationTitle(title)
                    .navigationBarTitleDisplayMode(NavigationBarItem.TitleDisplayMode.inline_)
                    .toolbar { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ToolbarItem(placement = ToolbarItemPlacement.cancellationAction) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(LocalizedStringKey(stringLiteral = "キャンセル")) { -> dismiss() }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ToolbarItem(placement = ToolbarItemPlacement.confirmationAction) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(LocalizedStringKey(stringLiteral = "保存")) { ->
                                        onSave(name.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines))
                                        dismiss()
                                    }
                                    .disabled(name.trimmingCharacters(in_ = CharacterSet.whitespacesAndNewlines).isEmpty).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .presentationDetents(setOf(PresentationDetent.height(220.0)))
            .preferredColorScheme(ColorScheme.dark).Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedname by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_name) }
        _name = rememberedname

        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }
}

// MARK: - Ring

@Suppress("MUST_BE_INITIALIZED")
internal class PlaylistRing: View, MutableStruct {
    internal val hue: Double
    internal var size: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ZStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Rectangle()
                        .fill(Color.black.opacity(0.35)).Compose(composectx)

                    Circle()
                        .stroke(AngularGradient(colors = arrayOf(
                            Color(hue = hue, saturation = 0.55, brightness = 1.0),
                            Color(hue = hue + 0.12, saturation = 0.45, brightness = 0.95),
                            Color(hue = hue + 0.25, saturation = 0.55, brightness = 1.0),
                            Color(hue = hue, saturation = 0.55, brightness = 1.0)
                        ), center = UnitPoint.center), lineWidth = size * 0.10)
                        .frame(width = size * 0.78, height = size * 0.78).Compose(composectx)

                    Circle()
                        .stroke(Color.white.opacity(0.18), lineWidth = size * 0.02)
                        .frame(width = size * 0.56, height = size * 0.56).Compose(composectx)

                    Circle()
                        .fill(Color(white = 0.12))
                        .frame(width = size * 0.46, height = size * 0.46).Compose(composectx)

                    Circle()
                        .fill(Color(white = 0.04))
                        .frame(width = size * 0.12, height = size * 0.12).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(width = size, height = size)
            .clipped().Compose(composectx)
        }
    }

    constructor(hue: Double, size: Double) {
        this.hue = hue
        this.size = size
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = PlaylistRing(hue, size)
}
