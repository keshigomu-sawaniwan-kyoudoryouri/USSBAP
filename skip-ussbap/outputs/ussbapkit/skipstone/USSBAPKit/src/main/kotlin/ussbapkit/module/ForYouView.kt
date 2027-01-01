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

/// "For You" recommendation screen (2-layer):
/// layer 1 builds radio mixes from the local listening history,
/// layer 2 (opt-in) reads the personalized YouTube Music home feed.
/// Results stay in memory only; saving into the playlist store is an
/// explicit user action.
///
/// Performance notes:
/// - results render inside a LazyVStack so off-screen cards are never built
/// - the view is shown inline in the Search tab (no sheet/modal stack)
@Suppress("MUST_BE_INITIALIZED")
internal class ForYouView: View, MutableStruct {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var onClose: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var musicPage: SearchView.MusicPage? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    private var showModeDialog: Boolean
        get() = _showModeDialog.wrappedValue
        set(newValue) {
            _showModeDialog.wrappedValue = newValue
        }
    private var _showModeDialog: skip.ui.State<Boolean>
    private var expandedShelf: String?
        get() = _expandedShelf.wrappedValue
        set(newValue) {
            _expandedShelf.wrappedValue = newValue
        }
    private var _expandedShelf: skip.ui.State<String?> = skip.ui.State(null)
    private var selectedMix: AccountMix?
        get() = _selectedMix.wrappedValue
        set(newValue) {
            _selectedMix.wrappedValue = newValue
        }
    private var _selectedMix: skip.ui.State<AccountMix?> = skip.ui.State(null)
    private var pinnedShelves: Array<String>
        get() = _pinnedShelves.wrappedValue.sref({ this.pinnedShelves = it })
        set(newValue) {
            _pinnedShelves.wrappedValue = newValue.sref()
        }
    private var _pinnedShelves: skip.ui.State<Array<String>>
    private var hiddenShelves: Array<String>
        get() = _hiddenShelves.wrappedValue.sref({ this.hiddenShelves = it })
        set(newValue) {
            _hiddenShelves.wrappedValue = newValue.sref()
        }
    private var _hiddenShelves: skip.ui.State<Array<String>>

    private val genreChips: Array<String>

    /// Human label for the stored mode string ("myMix" / "tag:Pop" / ...).
    private fun modeLabel(mode: String): String {
        when (mode) {
            "myMix" -> return "My Mix"
            "songRadio" -> return "この曲のラジオ"
            "neverHeard" -> return "まだ知らない曲"
            "personalized" -> return "YTMusicからのおすすめ"
            else -> {
                if (mode.hasPrefix("tag:")) {
                    return "タグ: ${mode.dropFirst(4)}"
                }
                return mode
            }
        }
    }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            linvokeComposable l@{
                val matchtarget_0 = musicPage
                if (matchtarget_0 != null) {
                    val page = matchtarget_0
                    return@l musicPageContent(page).Compose(composectx)
                } else {
                    return@l recommendationsContent.Compose(composectx)
                }
            }
            ComposeResult.ok
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedshowModeDialog by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showModeDialog) }
        _showModeDialog = rememberedshowModeDialog

        val rememberedexpandedShelf by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String?>, Any>) { mutableStateOf(_expandedShelf) }
        _expandedShelf = rememberedexpandedShelf

        val rememberedselectedMix by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<AccountMix?>, Any>) { mutableStateOf(_selectedMix) }
        _selectedMix = rememberedselectedMix

        val rememberedpinnedShelves by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Array<String>>, Any>) { mutableStateOf(_pinnedShelves) }
        _pinnedShelves = rememberedpinnedShelves

        val rememberedhiddenShelves by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Array<String>>, Any>) { mutableStateOf(_hiddenShelves) }
        _hiddenShelves = rememberedhiddenShelves

        return super.Evaluate(context, options)
    }

    private fun musicPageContent(page: SearchView.MusicPage): View {
        return ScrollView(showsIndicators = false) { ->
            ComposeBuilder { composectx: ComposeContext ->
                LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        if (page == SearchView.MusicPage.home) {
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    DeckSectionTitle(text = "ホームフィード").Compose(composectx)
                                    Menu(content = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(LocalizedStringKey(stringLiteral = "更新")) { -> player.refreshYouTubeAccount(loadMixes = true) }.Compose(composectx)
                                            if (!hiddenShelves.isEmpty) {
                                                Button(LocalizedStringKey(stringLiteral = "非表示の区分を表示")) { ->
                                                    hiddenShelves = arrayOf()
                                                    saveShelfPreferences()
                                                }.Compose(composectx)
                                            }
                                            if (!pinnedShelves.isEmpty) {
                                                Button(LocalizedStringKey(stringLiteral = "固定をすべて解除")) { ->
                                                    pinnedShelves = arrayOf()
                                                    saveShelfPreferences()
                                                }.Compose(composectx)
                                            }
                                            ComposeResult.ok
                                        }
                                    }, label = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = "ellipsis").frame(width = 44.0, height = 44.0)
                                                .foregroundColor(Theme.accent).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    })
                                    .accessibilityLabel(LocalizedStringKey(stringLiteral = "ホームフィードの設定")).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "FOR YOU"), action = onClose)
                                .foregroundColor(Theme.accent).Compose(composectx)
                        } else if (page == SearchView.MusicPage.liked) {
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    DeckSectionTitle(text = "高く評価した音楽").Compose(composectx)
                                    Spacer().Compose(composectx)
                                    if (player.isYouTubeLoggedIn) {
                                        compactButton("更新") { -> player.loadLikedMusic() }
                                            .disabled(player.isLoadingLikedMusic).Compose(composectx)
                                    }
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        } else {
                            DeckSectionTitle(text = "プレイリスト").Compose(composectx)
                        }

                        if (player.isCheckingYouTubeAccount) {
                            ProgressView().Compose(composectx)
                        } else if (player.isYouTubeLoggedIn) {
                            if (page == SearchView.MusicPage.liked) {
                                accountCard.Compose(composectx)
                                if (player.isLoadingLikedMusic) {
                                    ProgressView().Compose(composectx)
                                }
                                player.likedMusicError?.let { error ->
                                    Text(error).foregroundColor(Theme.alert).Compose(composectx)
                                }
                                if (player.likedMusic.isEmpty && !player.isLoadingLikedMusic && player.likedMusicError == null) {
                                    Text(LocalizedStringKey(stringLiteral = "表示できる曲がありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                                }
                                ForEach(player.likedMusic) { video ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        recommendCard(video).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                            } else {
                                accountPlaybackStatus.Compose(composectx)
                                accountMixesSection.Compose(composectx)
                            }
                        } else {
                            compactButton("YouTubeにログイン") { -> player.requestYouTubeLogin() }.Compose(composectx)
                        }
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.horizontal, 14.0)
                .padding(Edge.Set.bottom, 12.0).Compose(composectx)
                ComposeResult.ok
            }
        }
        .id(page)
        .sheet(isPresented = Binding(get = { -> expandedShelf != null || selectedMix != null }, set = { it ->
            if (!it) {
                expandedShelf = null
                selectedMix = null
            }
        })) { ->
            ComposeBuilder { composectx: ComposeContext ->
                homeDetail.Compose(composectx)
                ComposeResult.ok
            }
        }
        .onAppear { ->
            player.refreshYouTubeAccount(loadMixes = true)
            if (page == SearchView.MusicPage.liked) {
                player.loadLikedMusic()
            }
        }
        .onChange(of = player.isYouTubeLoggedIn) { loggedIn ->
            if (loggedIn && page == SearchView.MusicPage.liked) {
                player.loadLikedMusic()
            }
        }
        .onChange(of = page) { destination ->
            if (destination == SearchView.MusicPage.liked) {
                player.loadLikedMusic()
            }
        }
    }

    private val recommendationsContent: View
        get() {
            // One ScrollView + top-level LazyVStack owns the vertical scroll for
            // the entire screen. A nested results-only LazyVStack used to take
            // over scrolling from the outer ScrollView, leaving the account card
            // fixed and the generated results unreachable below it.
            return ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    LazyVStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            // Header: back button on the left (same pattern as the library
                            // drill-down), reload on the right.
                            HStack(spacing = 10.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(action = onClose) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            HStack(spacing = 5.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Image(systemName = "chevron.left")
                                                        .font(Font.system(size = 14.0, weight = Font.Weight.bold)).Compose(composectx)
                                                    Text(LocalizedStringKey(stringLiteral = "検索"))
                                                        .font(Font.system(size = 13.0, weight = Font.Weight.semibold))
                                                        .lineLimit(1).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .foregroundColor(Color.white)
                                            .padding(Edge.Set.horizontal, 12.0)
                                            .padding(Edge.Set.vertical, 7.0)
                                            .background(Capsule().fill(Theme.cardElevated))
                                            .overlay(Capsule().stroke(Theme.stroke, lineWidth = 1.0)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                                    Text(LocalizedStringKey(stringLiteral = "FOR YOU"))
                                        .font(Font.system(size = 12.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .tracking(1.4)
                                        .foregroundColor(Theme.accent).Compose(composectx)

                                    Spacer(minLength = 0.0).Compose(composectx)

                                    Button(action = { -> player.generateRecommendations(player.recommendMode) }) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = "arrow.clockwise.circle")
                                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                                .foregroundColor(Color.white)
                                                .padding(Edge.Set.horizontal, 12.0)
                                                .padding(Edge.Set.vertical, 7.0)
                                                .background(Capsule().fill(Theme.cardElevated))
                                                .overlay(Capsule().stroke(Theme.stroke, lineWidth = 1.0)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .buttonStyle(PlainButtonStyle.plain)
                                    .disabled(player.isGeneratingRecommendations).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .padding(Edge.Set.top, 6.0).Compose(composectx)

                            // Single entry point: the button opens an action-style dialog
                            // with all four generation modes.
                            Button(action = { -> showModeDialog = true }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ZStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Capsule().fill(if (player.isGeneratingRecommendations) Theme.cardElevated else Theme.accent).Compose(composectx)
                                            HStack(spacing = 6.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Text(if (player.isGeneratingRecommendations) "生成中…" else "生成モード: ${modeLabel(player.recommendMode)}")
                                                        .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                                                        .foregroundColor(if (player.isGeneratingRecommendations) Color.white else Color.black).Compose(composectx)
                                                    if (!player.isGeneratingRecommendations) {
                                                        Image(systemName = "chevron.down")
                                                            .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                                            .foregroundColor(Color.black).Compose(composectx)
                                                    }
                                                    ComposeResult.ok
                                                }
                                            }.Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .frame(height = 40.0)
                                    .frame(maxWidth = Double.infinity).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .buttonStyle(PlainButtonStyle.plain)
                            .disabled(player.isGeneratingRecommendations)
                            .confirmationDialog(LocalizedStringKey(stringLiteral = "生成モードを選択"), isPresented = Binding({ _showModeDialog.wrappedValue }, { it -> _showModeDialog.wrappedValue = it })) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(LocalizedStringKey(stringLiteral = "My Mix")) { -> player.generateRecommendations("myMix") }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "この曲のラジオ")) { -> player.generateRecommendations("songRadio") }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "まだ知らない曲")) { -> player.generateRecommendations("neverHeard") }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "YTMusicからのおすすめ")) { -> player.generateRecommendations("personalized") }.Compose(composectx)
                                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            if (player.isGeneratingRecommendations) {
                                generationProgress.Compose(composectx)
                            } else {
                                tagChipRow.Compose(composectx)
                            }

                            player.youtubeAccountWarning?.let { warning ->
                                Text(warning)
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.warn)
                                    .fixedSize(horizontal = false, vertical = true)
                                    .padding(Edge.Set.top, 2.0).Compose(composectx)
                            }

                            if (!player.isYouTubeLoggedIn) {
                                VStack(alignment = HorizontalAlignment.leading, spacing = 5.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(LocalizedStringKey(stringLiteral = "YouTubeにログインすると、アカウントのライブラリや高く評価した曲、Googleのパーソナライズフィードを利用できます。"))
                                            .font(Font.system(size = 10.0))
                                            .foregroundColor(Theme.secondaryText)
                                            .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                                        Button(action = { -> player.requestYouTubeLogin() }) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                Text(LocalizedStringKey(stringLiteral = "YouTubeにログイン"))
                                                    .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                                    .foregroundColor(Theme.accent).Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }.Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .padding(Edge.Set.top, 2.0).Compose(composectx)
                            } else {
                                accountCard.Compose(composectx)
                                if (!player.recommendUseAccount) {
                                    Text(LocalizedStringKey(stringLiteral = "「YTMusicからのおすすめ」でアカウントのフィードを使うには、設定の「おすすめにYouTubeアカウントを使用」をONにしてください。"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText)
                                        .fixedSize(horizontal = false, vertical = true)
                                        .padding(Edge.Set.top, 2.0).Compose(composectx)
                                }
                            }

                            player.recommendError?.let { error ->
                                Text(error)
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.alert)
                                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                            }

                            if (!player.recommendResults.isEmpty) {
                                HStack { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text({
                                            val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                            str.appendInterpolation(player.recommendResults.count)
                                            str.appendLiteral(" 曲")
                                            LocalizedStringKey(stringInterpolation = str)
                                        }())
                                            .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                        Spacer().Compose(composectx)
                                        compactButton("プレイリストに保存", prominent = true) { -> player.saveRecommendationPlaylist() }
                                            .frame(maxWidth = 160.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .padding(Edge.Set.top, 4.0).Compose(composectx)

                                // Rendered directly in the top-level LazyVStack so off-screen
                                // cards stay lazy and the whole screen scrolls as one list.
                                ForEach(player.recommendResults) { video ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        recommendCard(video).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                            } else if (!player.isGeneratingRecommendations && (player.recommendError == null)) {
                                Text(LocalizedStringKey(stringLiteral = "生成モードを選んでください。"))
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.tertiaryText)
                                    .padding(Edge.Set.top, 6.0).Compose(composectx)
                            }
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.bottom, 10.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .onAppear { -> player.refreshYouTubeAccount(loadMixes = true) }
        }

    // MARK: - YT MUSIC account card

    private fun accountDetail(account: YouTubeAccount): String {
        var parts: Array<String> = arrayOf()
        account.handle?.let { handle ->
            if (!handle.isEmpty) {
                parts.append(if (handle.hasPrefix("@")) handle else "@${handle}")
            }
        }
        account.email?.let { email ->
            if (!email.isEmpty) {
                parts.append(email)
            }
        }
        return parts.joined(separator = " · ")
    }

    private val accountCard: View
        get() {
            return ShellCard(padding = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 9.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack(spacing = 6.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "YT MUSIC アカウント"))
                                        .font(Font.system(size = 10.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    Spacer(minLength = 0.0).Compose(composectx)
                                    if (player.isCheckingYouTubeAccount) {
                                        ProgressView()
                                            .tint(Theme.accent).Compose(composectx)
                                    } else {
                                        Button(action = { -> player.refreshYouTubeAccount(loadMixes = true) }) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                Image(systemName = "arrow.clockwise.circle")
                                                    .font(Font.system(size = 14.0, weight = Font.Weight.bold))
                                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }
                                        .buttonStyle(PlainButtonStyle.plain)
                                        .disabled(player.isLoadingAccountContent).Compose(composectx)
                                    }
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            player.youtubeAccount?.let { account ->
                                VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(account.name)
                                            .font(Font.system(size = 14.0, weight = Font.Weight.bold))
                                            .foregroundColor(Color.white)
                                            .lineLimit(1).Compose(composectx)
                                        if (!accountDetail(account).isEmpty) {
                                            Text(accountDetail(account))
                                                .font(Font.system(size = 10.0))
                                                .foregroundColor(Theme.secondaryText)
                                                .lineLimit(1).Compose(composectx)
                                        }
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                            }

                            Button(action = { -> player.playLikedMusic() }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ZStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Capsule().fill(if (player.isLoadingAccountContent) Theme.cardElevated else Theme.accent).Compose(composectx)
                                            HStack(spacing = 6.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Image(systemName = "heart.fill")
                                                        .font(Font.system(size = 11.0, weight = Font.Weight.bold)).Compose(composectx)
                                                    Text(LocalizedStringKey(stringLiteral = "高く評価した曲を再生"))
                                                        .font(Font.system(size = 12.0, weight = Font.Weight.bold)).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .foregroundColor(if (player.isLoadingAccountContent) Theme.secondaryText else Color.black).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .frame(height = 36.0)
                                    .frame(maxWidth = Double.infinity).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .buttonStyle(PlainButtonStyle.plain)
                            .disabled(player.isLoadingAccountContent).Compose(composectx)

                            compactButton(if (player.isSavingLikedMusic) "保存中…" else "高く評価した曲をプレイリストに保存") { -> player.saveLikedMusicPlaylist() }
                                .disabled(player.isSavingLikedMusic).Compose(composectx)

                            accountPlaybackStatus.Compose(composectx)

                            if (musicPage == null) {
                                accountMixesSection.Compose(composectx)
                            }
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val accountPlaybackStatus: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 6.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    player.accountContentProgress?.let { progress ->
                        HStack(spacing = 7.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ProgressView()
                                    .tint(Theme.accent).Compose(composectx)
                                Text(progress)
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    }

                    player.accountContentError?.let { error ->
                        Text(error)
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.alert)
                            .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private val visibleAccountMixes: Array<AccountMix>
        get() {
            if (musicPage == SearchView.MusicPage.home) {
                return player.accountMixes.filter { it -> it.fromHomeFeed }
            }
            if (musicPage == SearchView.MusicPage.playlists) {
                return player.accountMixes.filter { it -> !it.fromHomeFeed }
            }
            var seen: Set<String> = setOf()
            return player.accountMixes.filter { it -> seen.insert(it.id).inserted }
        }

    private val accountMixesSection: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 6.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (musicPage != SearchView.MusicPage.home) {
                        Text(LocalizedStringKey(stringLiteral = "アカウントのライブラリ（プレイリスト / アルバム）"))
                            .font(Font.system(size = 10.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                            .foregroundColor(Theme.tertiaryText).Compose(composectx)
                    }

                    if (player.isLoadingAccountMixes) {
                        HStack(spacing = 7.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ProgressView()
                                    .tint(Theme.accent).Compose(composectx)
                                Text(if (musicPage == SearchView.MusicPage.home) "ホームフィードを読み込み中…" else "ライブラリを読み込み中…")
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    }

                    player.accountMixesError?.let { error ->
                        Text(error)
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.alert)
                            .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                        compactButton("再読み込み") { -> player.loadAccountMixes() }.Compose(composectx)
                    }

                    if (musicPage == SearchView.MusicPage.home && !visibleAccountMixes.isEmpty) {
                        homeShelves.Compose(composectx)
                    } else if (!visibleAccountMixes.isEmpty) {
                        ForEach(visibleAccountMixes) { mix ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Button(action = { -> openHomeItem(mix) }) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        HStack(spacing = 9.0) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                accountMixThumbnail(mix).Compose(composectx)
                                                VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        Text(mix.title)
                                                            .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                                                            .foregroundColor(Color.white)
                                                            .lineLimit(1).Compose(composectx)
                                                        Text(mix.subtitle)
                                                            .font(Font.system(size = 10.0))
                                                            .foregroundColor(Theme.secondaryText)
                                                            .lineLimit(1).Compose(composectx)
                                                        ComposeResult.ok
                                                    }
                                                }.Compose(composectx)
                                                Spacer(minLength = 0.0).Compose(composectx)
                                                Image(systemName = "play.fill")
                                                    .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                                    .foregroundColor(Theme.accent).Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }
                                        .padding(Edge.Set.vertical, 3.0).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .buttonStyle(PlainButtonStyle.plain)
                                .disabled(player.isLoadingAccountContent).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    } else if (!player.isLoadingAccountMixes && player.accountMixesError == null && !player.isCheckingYouTubeAccount) {
                        Text(LocalizedStringKey(stringLiteral = "表示できる項目がありません"))
                            .foregroundColor(Theme.secondaryText).Compose(composectx)
                        compactButton("再読み込み") { -> player.loadAccountMixes() }.Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private val homeShelves: View
        get() {
            val items = visibleAccountMixes.sref()
            var seen: Set<String> = setOf()
            val titles = items.compactMap { it -> it.shelfTitle }.filter { it -> !hiddenShelves.contains(it) && seen.insert(it).inserted }
            val ordered = (pinnedShelves.filter { it -> titles.contains(it) } + titles.filter { it -> !pinnedShelves.contains(it) }).sref()
            return VStack(alignment = HorizontalAlignment.leading, spacing = 22.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (ordered.isEmpty) {
                        Button(LocalizedStringKey(stringLiteral = "非表示の区分を表示")) { ->
                            hiddenShelves = arrayOf()
                            saveShelfPreferences()
                        }
                        .foregroundColor(Theme.accent).Compose(composectx)
                    }
                    ForEach(ordered, id = { it }) { title ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 8.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    HStack { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(title)
                                                .font(Font.system(size = 17.0, weight = Font.Weight.bold))
                                                .foregroundColor(Color.white)
                                                .accessibilityAddTraits(AccessibilityTraits.isHeader).Compose(composectx)
                                            Spacer(minLength = 8.0).Compose(composectx)
                                            Button(LocalizedStringKey(stringLiteral = "すべて見る")) { -> expandedShelf = title }
                                                .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                                                .foregroundColor(Theme.accent).Compose(composectx)
                                            Menu(content = { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Button(if (pinnedShelves.contains(title)) "固定を解除" else "上に固定") { ->
                                                        if (pinnedShelves.contains(title)) {
                                                            pinnedShelves.removeAll { it -> it == title }
                                                        } else {
                                                            pinnedShelves.insert(title, at = 0)
                                                        }
                                                        saveShelfPreferences()
                                                    }.Compose(composectx)
                                                    Button(LocalizedStringKey(stringLiteral = "非表示")) { ->
                                                        hiddenShelves.append(title)
                                                        saveShelfPreferences()
                                                    }.Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }, label = { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Image(systemName = "ellipsis").frame(width = 36.0, height = 44.0)
                                                        .foregroundColor(Theme.accent).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            })
                                            .accessibilityLabel(LocalizedStringKey(stringLiteral = "区分の設定")).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ScrollView(Axis.Set.horizontal, showsIndicators = false) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            LazyHStack(alignment = VerticalAlignment.top, spacing = 10.0) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    ForEach(items.filter { it -> it.shelfTitle == title }) { item ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Button(action = { -> openHomeItem(item) }) { ->
                                                                ComposeBuilder { composectx: ComposeContext ->
                                                                    VStack(alignment = HorizontalAlignment.leading, spacing = 6.0) { ->
                                                                        ComposeBuilder { composectx: ComposeContext ->
                                                                            accountMixThumbnail(item, size = 112.0).Compose(composectx)
                                                                            Text(item.title)
                                                                                .font(Font.system(size = 13.0, weight = Font.Weight.semibold))
                                                                                .foregroundColor(Color.white)
                                                                                .lineLimit(2).Compose(composectx)
                                                                            if (!item.subtitle.isEmpty) {
                                                                                Text(item.subtitle)
                                                                                    .font(Font.system(size = 11.0))
                                                                                    .foregroundColor(Theme.secondaryText)
                                                                                    .lineLimit(1).Compose(composectx)
                                                                            }
                                                                            ComposeResult.ok
                                                                        }
                                                                    }
                                                                    .frame(width = 112.0, alignment = Alignment.leading)
                                                                    .padding(8.0)
                                                                    .background(RoundedRectangle(cornerRadius = 10.0).fill(Theme.card)).Compose(composectx)
                                                                    ComposeResult.ok
                                                                }
                                                            }
                                                            .buttonStyle(PlainButtonStyle.plain)
                                                            .disabled(player.isLoadingAccountContent).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }.Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }.Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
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

    private fun saveShelfPreferences() {
        UserDefaults.standard.set(pinnedShelves.joined(separator = "\n"), forKey = "homePinnedShelves")
        UserDefaults.standard.set(hiddenShelves.joined(separator = "\n"), forKey = "homeHiddenShelves")
    }

    private fun openHomeItem(item: AccountMix) {
        val prefix = String(item.id.dropLast(11))
        if (item.id.hasPrefix("video:") || prefix == "RDAMV" || prefix == "RDAMVM") {
            player.playAccountMix(item)
        } else {
            selectedMix = item
            player.loadAccountMixPreview(item)
        }
    }

    private val homeDetail: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            expandedShelf?.let { shelf ->
                                if (selectedMix != null) {
                                    Button(shelf) { -> selectedMix = null }.foregroundColor(Theme.accent).Compose(composectx)
                                }
                            }
                            Spacer().Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "閉じる")) { ->
                                selectedMix = null
                                expandedShelf = null
                            }
                            .foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ScrollView { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    linvokeComposable l@{
                                        val matchtarget_1 = selectedMix
                                        if (matchtarget_1 != null) {
                                            val item = matchtarget_1
                                            DeckSectionTitle(text = item.title).Compose(composectx)
                                            if (player.accountPreviewLoading) {
                                                ProgressView().Compose(composectx)
                                            } else {
                                                val matchtarget_2 = player.accountPreviewError
                                                if (matchtarget_2 != null) {
                                                    val error = matchtarget_2
                                                    Text(error).foregroundColor(Theme.alert).Compose(composectx)
                                                    Button(LocalizedStringKey(stringLiteral = "再読み込み")) { -> player.loadAccountMixPreview(item) }.Compose(composectx)
                                                } else {
                                                    Button(LocalizedStringKey(stringLiteral = "すべて再生")) { -> player.playAccountPreview(startingAt = 0) }
                                                        .foregroundColor(Theme.accent).Compose(composectx)
                                                    if (!player.accountPreview.isEmpty) {
                                                        Button(LocalizedStringKey(stringLiteral = "プレイリストに保存")) { -> player.confirmPlaylistImport(PlaylistImportRequest(sourceID = "account:" + item.id, title = item.title, videos = player.accountPreview), download = false) }
                                                            .foregroundColor(Theme.accent).Compose(composectx)
                                                    }
                                                    ForEach(Array(player.accountPreview.enumerated()), id = { it.offset }) { (index, video) ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            YouTubeCollectionTrackRow(video = video, player = player) { -> player.playAccountPreview(startingAt = index) }.Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }.Compose(composectx)
                                                }
                                            }
                                        } else {
                                            expandedShelf?.let { shelf ->
                                                DeckSectionTitle(text = shelf).Compose(composectx)
                                                ForEach(visibleAccountMixes.filter { it -> it.shelfTitle == shelf }) { mix ->
                                                    ComposeBuilder { composectx: ComposeContext ->
                                                        Button(action = { -> openHomeItem(mix) }) { ->
                                                            ComposeBuilder { composectx: ComposeContext ->
                                                                HStack { ->
                                                                    ComposeBuilder { composectx: ComposeContext ->
                                                                        accountMixThumbnail(mix).Compose(composectx)
                                                                        VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                                                            ComposeBuilder { composectx: ComposeContext ->
                                                                                Text(mix.title).foregroundColor(Color.white).Compose(composectx)
                                                                                Text(mix.subtitle).foregroundColor(Theme.secondaryText).Compose(composectx)
                                                                                ComposeResult.ok
                                                                            }
                                                                        }.Compose(composectx)
                                                                        Spacer().Compose(composectx)
                                                                        ComposeResult.ok
                                                                    }
                                                                }
                                                                .padding(Edge.Set.vertical, 4.0).Compose(composectx)
                                                                ComposeResult.ok
                                                            }
                                                        }
                                                        .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
                                                        ComposeResult.ok
                                                    }
                                                }.Compose(composectx)
                                            }
                                        }
                                    }
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(16.0)
            .background(Theme.background.ignoresSafeArea())
        }

    private fun accountMixThumbnail(mix: AccountMix, size: Double = 42.0): View {
        return Group { ->
            ComposeBuilder { composectx: ComposeContext ->
                linvokeComposable l@{
                    val matchtarget_3 = mix.thumbnailURL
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
        .frame(width = size, height = size)
        .clipShape(RoundedRectangle(cornerRadius = 5.0, style = RoundedCornerStyle.continuous))
    }

    private val generationProgress: View
        get() {
            return ShellCard(padding = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 8.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ProgressView()
                                .tint(Theme.accent).Compose(composectx)
                            Text(player.recommendProgress ?: "生成中…")
                                .font(Font.system(size = 11.0))
                                .foregroundColor(Theme.secondaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                            Spacer().Compose(composectx)
                            Button(action = { -> player.cancelRecommendation() }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "中断"))
                                        .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                        .foregroundColor(Theme.alert).Compose(composectx)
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

    private val tagChipRow: View
        get() {
            return HStack(spacing = 7.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "タグ:"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.tertiaryText).Compose(composectx)
                    ScrollView(Axis.Set.horizontal, showsIndicators = false) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack(spacing = 6.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ForEach(genreChips, id = { it }) { chip ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(action = { -> player.generateRecommendations("tag:${chip}") }) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    ZStack { ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Capsule().fill(if (player.recommendMode == "tag:${chip}") Theme.accent else Theme.cardElevated).Compose(composectx)
                                                            Text(chip)
                                                                .font(Font.system(size = 11.0, weight = Font.Weight.semibold))
                                                                .foregroundColor(if (player.recommendMode == "tag:${chip}") Color.black else Color.white).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }
                                                    .frame(height = 26.0).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .padding(Edge.Set.horizontal, 2.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .frame(height = 30.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun recommendCard(video: YouTubeVideo): View {
        return ShellCard(padding = 12.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(alignment = VerticalAlignment.top, spacing = 11.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        thumbnail(video).Compose(composectx)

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

                val matchtarget_5 = player.downloadProgress[video.id]
                if (matchtarget_5 != null) {
                    val progress = matchtarget_5
                    ProgressView(value = progress)
                        .tint(Theme.accent)
                        .padding(Edge.Set.top, 10.0).Compose(composectx)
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

    private fun thumbnail(video: YouTubeVideo): View {
        return Group { ->
            ComposeBuilder { composectx: ComposeContext ->
                linvokeComposable l@{
                    val matchtarget_6 = video.thumbnailURL
                    if (matchtarget_6 != null) {
                        val text = matchtarget_6
                        val matchtarget_7 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                        if (matchtarget_7 != null) {
                            val url = matchtarget_7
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

    private fun compactButton(title: String, prominent: Boolean = false, action: () -> Unit): View {
        return Button(action = action) { ->
            ComposeBuilder { composectx: ComposeContext ->
                ZStack { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Capsule().fill(if (prominent) Theme.accent else Theme.cardElevated).Compose(composectx)
                        Text(title)
                            .font(Font.system(size = 12.0, weight = Font.Weight.bold))
                            .foregroundColor(if (prominent) Color.black else Color.white).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .frame(height = 34.0)
                .frame(maxWidth = Double.infinity).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private constructor(player: PlayerModel, onClose: () -> Unit, musicPage: SearchView.MusicPage? = null, showModeDialog: Boolean = false, expandedShelf: String? = null, selectedMix: AccountMix? = null, pinnedShelves: Array<String> = (UserDefaults.standard.string(forKey = "homePinnedShelves") ?: "")
        .split(separator = "\n").map { it -> String(it) }, hiddenShelves: Array<String> = (UserDefaults.standard.string(forKey = "homeHiddenShelves") ?: "")
        .split(separator = "\n").map { it -> String(it) }, privatep: Nothing? = null) {
        this.genreChips = arrayOf(
            "J-Pop",
            "Pop",
            "Lofi",
            "Hip-Hop",
            "Rock",
            "Electronic",
            "Indie",
            "R&B",
            "Jazz",
            "Synthwave",
            "Metal",
            "Acoustic"
        )
        this._player = skip.ui.Bindable(player)
        this.onClose = onClose
        this.musicPage = musicPage
        this._showModeDialog = skip.ui.State(showModeDialog)
        this._expandedShelf = skip.ui.State(expandedShelf)
        this._selectedMix = skip.ui.State(selectedMix)
        this._pinnedShelves = skip.ui.State(pinnedShelves.sref())
        this._hiddenShelves = skip.ui.State(hiddenShelves.sref())
    }

    constructor(player: PlayerModel, onClose: () -> Unit, musicPage: SearchView.MusicPage? = null): this(player = player, onClose = onClose, musicPage = musicPage, privatep = null) {
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as ForYouView
        this._player = skip.ui.Bindable(copy.player)
        this.onClose = copy.onClose
        this.musicPage = copy.musicPage
        this._showModeDialog = skip.ui.State(copy.showModeDialog)
        this._expandedShelf = skip.ui.State(copy.expandedShelf)
        this._selectedMix = skip.ui.State(copy.selectedMix)
        this._pinnedShelves = skip.ui.State(copy.pinnedShelves)
        this._hiddenShelves = skip.ui.State(copy.hiddenShelves)
        this.genreChips = copy.genreChips
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = ForYouView(this as MutableStruct)
}


/// Shared by home shelves and search results that open a YouTube collection.
internal class YouTubeCollectionTrackRow: View {
    internal val video: YouTubeVideo
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal val onPlay: () -> Unit
    private var choosingPlaylist: Boolean
        get() = _choosingPlaylist.wrappedValue
        set(newValue) {
            _choosingPlaylist.wrappedValue = newValue
        }
    private var _choosingPlaylist: skip.ui.State<Boolean>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = onPlay) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack(spacing = 10.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    val matchtarget_8 = video.thumbnailURL
                                    if (matchtarget_8 != null) {
                                        val source = matchtarget_8
                                        val matchtarget_9 = (try { URL(string = source) } catch (_: NullReturnException) { null })
                                        if (matchtarget_9 != null) {
                                            val url = matchtarget_9
                                            AsyncImage(url = url, scale = 1.0, content = { image ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    image.resizable().aspectRatio(contentMode = ContentMode.fill).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }, placeholder = { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    artworkPlaceholder.Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            })
                                            .frame(width = 46.0, height = 46.0)
                                            .clipShape(RoundedRectangle(cornerRadius = 6.0)).Compose(composectx)
                                        } else {
                                            artworkPlaceholder.frame(width = 46.0, height = 46.0).Compose(composectx)
                                        }
                                    } else {
                                        artworkPlaceholder.frame(width = 46.0, height = 46.0).Compose(composectx)
                                    }
                                    VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(video.title).foregroundColor(Color.white).lineLimit(2)
                                                .font(Font.system(size = 13.0, weight = Font.Weight.semibold)).Compose(composectx)
                                            Text(video.channel).foregroundColor(Theme.secondaryText).lineLimit(1)
                                                .font(Font.system(size = 11.0)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    Spacer(minLength = 0.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Menu(content = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button(LocalizedStringKey(stringLiteral = "単曲で再生")) { -> player.streamYouTube(video) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "次に再生")) { -> player.queueYouTube(video, next = true) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "キューの最後に追加")) { -> player.queueYouTube(video, next = false) }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "プレイリストに追加")) { ->
                                player.reloadPlaylists()
                                choosingPlaylist = true
                            }.Compose(composectx)
                            Button(LocalizedStringKey(stringLiteral = "ダウンロード")) { -> player.downloadYouTube(video, autoplay = false) }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "line.3.horizontal")
                                .foregroundColor(Theme.accent).frame(width = 44.0, height = 44.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .accessibilityLabel(LocalizedStringKey(stringLiteral = "曲の操作")).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.vertical, 4.0)
            .sheet(isPresented = Binding({ _choosingPlaylist.wrappedValue }, { it -> _choosingPlaylist.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            DeckSectionTitle(text = "プレイリストに追加").Compose(composectx)
                            if (player.playlists.isEmpty) {
                                Text(LocalizedStringKey(stringLiteral = "プレイリストがありません")).foregroundColor(Theme.secondaryText).Compose(composectx)
                            }
                            ScrollView { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    LazyVStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            ForEach(player.playlists) { playlist ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    Button(playlist.name) { ->
                                                        player.saveYouTubeToPlaylist(video, playlist = playlist)
                                                        choosingPlaylist = false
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
                            Button(LocalizedStringKey(stringLiteral = "閉じる")) { -> choosingPlaylist = false }.foregroundColor(Theme.accent).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(16.0)
                    .frame(maxWidth = Double.infinity, maxHeight = Double.infinity, alignment = Alignment.topLeading)
                    .background(Theme.background).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedchoosingPlaylist by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_choosingPlaylist) }
        _choosingPlaylist = rememberedchoosingPlaylist

        return super.Evaluate(context, options)
    }

    private val artworkPlaceholder: View
        get() {
            return ZStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    RoundedRectangle(cornerRadius = 6.0).fill(Theme.cardElevated).Compose(composectx)
                    Image(systemName = "music.note").foregroundColor(Theme.secondaryText).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private constructor(video: YouTubeVideo, player: PlayerModel, onPlay: () -> Unit, choosingPlaylist: Boolean = false, privatep: Nothing? = null) {
        this.video = video
        this._player = skip.ui.Bindable(player)
        this.onPlay = onPlay
        this._choosingPlaylist = skip.ui.State(choosingPlaylist)
    }

    constructor(video: YouTubeVideo, player: PlayerModel, onPlay: () -> Unit): this(video = video, player = player, onPlay = onPlay, privatep = null) {
    }
}
