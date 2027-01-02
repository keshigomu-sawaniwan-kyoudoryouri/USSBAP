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

// MARK: - Settings

internal class SettingsView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    private lateinit var dismiss: DismissAction

    private var artworkQuality: String
        get() = _artworkQuality.wrappedValue
        set(newValue) {
            _artworkQuality.wrappedValue = newValue
        }
    private var _artworkQuality: skip.ui.State<String>
    private var showPlaybackSettings: Boolean
        get() = _showPlaybackSettings.wrappedValue
        set(newValue) {
            _showPlaybackSettings.wrappedValue = newValue
        }
    private var _showPlaybackSettings: skip.ui.State<Boolean>
    private var showLicenses: Boolean
        get() = _showLicenses.wrappedValue
        set(newValue) {
            _showLicenses.wrappedValue = newValue
        }
    private var _showLicenses: skip.ui.State<Boolean>
    private var showDisclosure: Boolean
        get() = _showDisclosure.wrappedValue
        set(newValue) {
            _showDisclosure.wrappedValue = newValue
        }
    private var _showDisclosure: skip.ui.State<Boolean>
    private var showStreamQuality: Boolean
        get() = _showStreamQuality.wrappedValue
        set(newValue) {
            _showStreamQuality.wrappedValue = newValue
        }
    private var _showStreamQuality: skip.ui.State<Boolean>
    private var showDownloadManager: Boolean
        get() = _showDownloadManager.wrappedValue
        set(newValue) {
            _showDownloadManager.wrappedValue = newValue
        }
    private var _showDownloadManager: skip.ui.State<Boolean>
    private var confirmBackupImport: Boolean
        get() = _confirmBackupImport.wrappedValue
        set(newValue) {
            _confirmBackupImport.wrappedValue = newValue
        }
    private var _confirmBackupImport: skip.ui.State<Boolean>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            header.Compose(composectx)

                            MiniSectionLabel(text = "AUDIO")
                                .padding(Edge.Set.top, 4.0).Compose(composectx)

                            NeonRowButton(title = "再生設定", detail = player.outputTitle) { -> showPlaybackSettings = true }.Compose(composectx)

                            MiniSectionLabel(text = "アプリ").Compose(composectx)
                            NeonRowButton(title = "アップデートを確認", detail = "GitHub Releases") { -> player.checkAppUpdate() }.Compose(composectx)

                            MiniSectionLabel(text = "表示").Compose(composectx)
                            Picker(LocalizedStringKey(stringLiteral = "ジャケット画質"), selection = Binding({ _artworkQuality.wrappedValue }, { it -> _artworkQuality.wrappedValue = it })) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "軽量")).tag("low").Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "標準")).tag("standard").Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "高画質")).tag("high").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .pickerStyle(PickerStyle.segmented)
                            .accessibilityLabel(LocalizedStringKey(stringLiteral = "ジャケット画質"))
                            .onChange(of = artworkQuality) { value -> UserDefaults.standard.set(value, forKey = "artworkQuality") }.Compose(composectx)

                            MiniSectionLabel(text = "開発を応援").Compose(composectx)
                            projectLink("コーヒーで開発を応援", url = "https://ko-fi.com/ussbapsupport", icon = "heart").Compose(composectx)
                            projectLink("XでUSSBAPを紹介する", url = "https://twitter.com/intent/tweet?text=USSBAP%E3%81%A7%E9%9F%B3%E6%A5%BD%E3%82%92%E8%81%B4%E3%81%84%E3%81%A6%E3%81%84%E3%81%BE%E3%81%99%E3%80%82%E7%AB%AF%E6%9C%AB%E5%86%85%E3%81%AE%E6%9B%B2%E3%81%A8YouTube%20Music%E3%82%92%E3%81%B2%E3%81%A8%E3%81%A4%E3%81%AE%E3%82%AD%E3%83%A5%E3%83%BC%E3%81%A7%E5%86%8D%E7%94%9F%E3%81%A7%E3%81%8D%E3%82%8BAndroid%E3%83%97%E3%83%AC%E3%83%BC%E3%83%A4%E3%83%BC%E3%81%A7%E3%81%99%E3%80%82&url=https%3A%2F%2Fgithub.com%2Fkeshigomu-sawaniwan-kyoudoryouri%2FUSSBAP%2Freleases%2Flatest", icon = "square.and.arrow.up").Compose(composectx)

                            MiniSectionLabel(text = "バックアップ").Compose(composectx)
                            NeonRowButton(title = "バックアップを保存", detail = "設定とプレイリスト") { -> player.exportBackup() }.Compose(composectx)
                            NeonRowButton(title = "バックアップを読み込む", detail = "プレイリストを追加") { -> confirmBackupImport = true }
                                .confirmationDialog(LocalizedStringKey(stringLiteral = "バックアップを復元しますか？"), isPresented = Binding({ _confirmBackupImport.wrappedValue }, { it -> _confirmBackupImport.wrappedValue = it }), actions = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Button(LocalizedStringKey(stringLiteral = "ファイルを選ぶ")) { -> player.importBackup() }.Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }, message = { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(LocalizedStringKey(stringLiteral = "バックアップ内の設定を適用し、重複しないプレイリストを追加します。")).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }).Compose(composectx)

                            MiniSectionLabel(text = "YOUTUBE")
                                .padding(Edge.Set.top, 10.0).Compose(composectx)

                            NeonRowButton(title = "再生音質", detail = player.streamQuality.title) { -> showStreamQuality = true }.Compose(composectx)

                            NeonRowButton(title = "ダウンロード音源の管理", detail = "${player.downloadList.count} 曲") { -> showDownloadManager = true }.Compose(composectx)

                            NeonRowButton(title = "YouTubeにログイン", detail = youtubeLoginDetail) { -> player.requestYouTubeLogin() }.Compose(composectx)

                            player.youtubeAccount?.let { account ->
                                if (player.isYouTubeLoggedIn) {
                                    VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(account.name)
                                                .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                                                .foregroundColor(Color.white).Compose(composectx)
                                            if (!accountDetail(account).isEmpty) {
                                                Text(accountDetail(account))
                                                    .font(Font.system(size = 10.0))
                                                    .foregroundColor(Theme.secondaryText)
                                                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                                            }
                                            ComposeResult.ok
                                        }
                                    }
                                    .padding(Edge.Set.horizontal, 4.0).Compose(composectx)
                                }
                            }

                            player.youtubeAccountWarning?.let { warning ->
                                Text(warning)
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.warn)
                                    .fixedSize(horizontal = false, vertical = true)
                                    .padding(Edge.Set.horizontal, 4.0).Compose(composectx)
                            }

                            // Bound straight to the model's @Published flag so the
                            // switch flips immediately on tap (no reopen needed).
                            Toggle(isOn = Binding(get = { -> player.recommendUseAccount }, set = { it -> player.setRecommendationUseAccount(it) })) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(LocalizedStringKey(stringLiteral = "おすすめにYouTubeアカウントを使用"))
                                                .font(Font.system(size = 13.0, weight = Font.Weight.medium))
                                                .foregroundColor(Color.white).Compose(composectx)
                                            Text(LocalizedStringKey(stringLiteral = "ログイン中のYouTube cookieをGoogleのパーソナライズフィード取得に使います。OFFのときは「YTMusicからのおすすめ」を端末内の履歴だけで生成します。"))
                                                .font(Font.system(size = 10.0))
                                                .foregroundColor(Theme.secondaryText)
                                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .tint(Theme.accent)
                            .padding(Edge.Set.top, 10.0).Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "低 = 48 kbps、中 = 128 kbps、高 = その動画の最高音質（通常 130 kbps 前後）。選択は保存され、再生中のストリームにもすぐ反映されます。64 kbps は YouTube の M4A にはないため、中は 128 kbps にしています。"))
                                .font(Font.system(size = 10.0))
                                .foregroundColor(Theme.tertiaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)

                            MiniSectionLabel(text = "アプリケーション情報")
                                .padding(Edge.Set.top, 10.0).Compose(composectx)

                            appInfo.Compose(composectx)

                            NeonRowButton(title = "技術公表") { -> showDisclosure = true }.Compose(composectx)
                            NeonRowButton(title = "ライセンス / NOTICE") { -> showLicenses = true }.Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "設定には、現在使える項目だけを表示しています。"))
                                .font(Font.system(size = 10.0))
                                .foregroundColor(Theme.tertiaryText)
                                .fixedSize(horizontal = false, vertical = true)
                                .padding(Edge.Set.top, 10.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.bottom, 24.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .background(Theme.background.ignoresSafeArea())
            .preferredColorScheme(ColorScheme.dark)
            .sheet(isPresented = Binding({ _showPlaybackSettings.wrappedValue }, { it -> _showPlaybackSettings.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    PlaybackSettingsView(player = player).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showDownloadManager.wrappedValue }, { it -> _showDownloadManager.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    DownloadManageView(player = player).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .onAppear { ->
                player.fetchDownloadList()
                player.refreshYouTubeAccount(loadMixes = false)
            }
            .sheet(isPresented = Binding({ _showLicenses.wrappedValue }, { it -> _showLicenses.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    LicensesView(mode = LicensesView.Mode.licenses).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showDisclosure.wrappedValue }, { it -> _showDisclosure.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    LicensesView(mode = LicensesView.Mode.disclosure).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .confirmationDialog(LocalizedStringKey(stringLiteral = "YouTube 再生音質"), isPresented = Binding({ _showStreamQuality.wrappedValue }, { it -> _showStreamQuality.wrappedValue = it }), titleVisibility = Visibility.visible, actions = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForEach(StreamQuality.allCases) { quality ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Button({
                                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                str.appendInterpolation(if (quality == player.streamQuality) "✓ " else "")
                                str.appendInterpolation(quality.title)
                                str.appendLiteral(" — ")
                                str.appendInterpolation(quality.detail)
                                LocalizedStringKey(stringInterpolation = str)
                            }()) { -> player.streamQuality = quality }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                    ComposeResult.ok
                }
            }, message = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "音質はダウンロードに使います。ストリーミングは開始速度を優先して約 96 kbps で再生します。")).Compose(composectx)
                    ComposeResult.ok
                }
            }).Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedartworkQuality by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<String>, Any>) { mutableStateOf(_artworkQuality) }
        _artworkQuality = rememberedartworkQuality

        val rememberedshowPlaybackSettings by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showPlaybackSettings) }
        _showPlaybackSettings = rememberedshowPlaybackSettings

        val rememberedshowLicenses by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showLicenses) }
        _showLicenses = rememberedshowLicenses

        val rememberedshowDisclosure by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showDisclosure) }
        _showDisclosure = rememberedshowDisclosure

        val rememberedshowStreamQuality by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showStreamQuality) }
        _showStreamQuality = rememberedshowStreamQuality

        val rememberedshowDownloadManager by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showDownloadManager) }
        _showDownloadManager = rememberedshowDownloadManager

        val rememberedconfirmBackupImport by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_confirmBackupImport) }
        _confirmBackupImport = rememberedconfirmBackupImport

        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }

    private val youtubeLoginDetail: String
        get() {
            if (!player.isYouTubeLoggedIn) {
                return "未ログイン"
            }
            player.youtubeAccount?.let { account ->
                return account.name
            }
            return "ログイン済み"
        }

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

    private val header: View
        get() {
            return HStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> dismiss() }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "xmark")
                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer().Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "設定"))
                        .font(Font.system(size = 20.0, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white).Compose(composectx)

                    Spacer().Compose(composectx)

                    Color.clear.frame(width = 40.0, height = 40.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.top, 4.0)
        }

    private fun projectLink(title: String, url: String, icon: String): View {
        return Link(destination = URL(string = url)) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 10.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Image(systemName = icon)
                            .foregroundColor(Theme.accent)
                            .frame(width = 24.0).Compose(composectx)
                        Text(title)
                            .foregroundColor(Color.white).Compose(composectx)
                        Spacer().Compose(composectx)
                        Image(systemName = "arrow.up.right")
                            .foregroundColor(Theme.secondaryText).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                .padding(Edge.Set.horizontal, 14.0)
                .frame(minHeight = 48.0)
                .background(RoundedRectangle(cornerRadius = 10.0).fill(Theme.card)).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private val appInfo: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "USSBAP v1.8.15"))
                        .font(Font.system(size = 18.0, weight = Font.Weight.bold))
                        .foregroundColor(Color.white).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "USB Streaming BitPerfect Audio Player"))
                        .font(Font.system(size = 12.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "LOCAL / YOUTUBE STREAM"))
                        .font(Font.system(size = 10.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                        .foregroundColor(Theme.accent)
                        .padding(Edge.Set.top, 2.0).Compose(composectx)

                    VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(LocalizedStringKey(stringLiteral = "Build: 35")).Compose(composectx)
                            Text(LocalizedStringKey(stringLiteral = "Minimum: Android 10 (API 29)")).Compose(composectx)
                            Text(LocalizedStringKey(stringLiteral = "Audio Engine: ExoPlayer (Media3) / FFmpeg")).Compose(composectx)
                            Text(LocalizedStringKey(stringLiteral = "License: GPL-3.0")).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .font(Font.system(size = 11.0, design = Font.Design.monospaced))
                    .foregroundColor(Theme.secondaryText)
                    .padding(Edge.Set.top, 8.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.bottom, 4.0)
        }

    private constructor(player: PlayerModel, artworkQuality: String = UserDefaults.standard.string(forKey = "artworkQuality") ?: "high", showPlaybackSettings: Boolean = false, showLicenses: Boolean = false, showDisclosure: Boolean = false, showStreamQuality: Boolean = false, showDownloadManager: Boolean = false, confirmBackupImport: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._artworkQuality = skip.ui.State(artworkQuality)
        this._showPlaybackSettings = skip.ui.State(showPlaybackSettings)
        this._showLicenses = skip.ui.State(showLicenses)
        this._showDisclosure = skip.ui.State(showDisclosure)
        this._showStreamQuality = skip.ui.State(showStreamQuality)
        this._showDownloadManager = skip.ui.State(showDownloadManager)
        this._confirmBackupImport = skip.ui.State(confirmBackupImport)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }
}

// MARK: - Playback settings

internal class PlaybackSettingsView: View {
    private var confirmHardwareVolume: Boolean
        get() = _confirmHardwareVolume.wrappedValue
        set(newValue) {
            _confirmHardwareVolume.wrappedValue = newValue
        }
    private var _confirmHardwareVolume: skip.ui.State<Boolean>
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    private lateinit var dismiss: DismissAction

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 18.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            header.Compose(composectx)

                            DeckSectionTitle(text = "出力").Compose(composectx)
                            outputCard.Compose(composectx)

                            DeckSectionTitle(text = "再生").Compose(composectx)
                            playbackCard.Compose(composectx)

                            DeckSectionTitle(text = "歌詞").Compose(composectx)
                            lyricsSizeCard.Compose(composectx)

                            DeckSectionTitle(text = "AI DAU").Compose(composectx)
                            aiRestorationCard.Compose(composectx)

                            DeckSectionTitle(text = "イコライザー").Compose(composectx)
                            equalizerCard.Compose(composectx)

                            DeckSectionTitle(text = "Androidの再生経路").Compose(composectx)
                            limitationCard.Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "EQ オン中は SIGNAL DECK が PROCESSED になり、ビットパーフェクト表示は行いません。"))
                                .font(Font.system(size = 10.0))
                                .foregroundColor(Theme.tertiaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.top, 4.0)
                    .padding(Edge.Set.bottom, 24.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .background(Theme.background.ignoresSafeArea())
            .preferredColorScheme(ColorScheme.dark).Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedconfirmHardwareVolume by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_confirmHardwareVolume) }
        _confirmHardwareVolume = rememberedconfirmHardwareVolume

        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }

    private val header: View
        get() {
            return HStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> dismiss() }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "xmark")
                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer().Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "再生設定"))
                        .font(Font.system(size = 20.0, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white).Compose(composectx)

                    Spacer().Compose(composectx)

                    Color.clear.frame(width = 40.0, height = 40.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.top, 4.0)
        }

    private val outputCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(if (player.usbBitPerfectEnabled) "USB DIRECT 優先" else "Androidの標準出力")
                        .font(Font.system(size = 18.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                        .foregroundColor(Color.white)
                        .padding(Edge.Set.top, 2.0).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "対応するステレオのFLAC・WAV・ALACを直接出力します。許可後に曲を選び直してください。"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.secondaryText)
                        .padding(Edge.Set.top, 2.0).Compose(composectx)

                    Toggle(LocalizedStringKey(stringLiteral = "USB DACを直接制御（排他）"), isOn = Binding({ _player.wrappedValue.usbBitPerfectEnabled }, { it -> _player.wrappedValue.usbBitPerfectEnabled = it }))
                        .tint(Theme.accent).Compose(composectx)
                    Toggle(LocalizedStringKey(stringLiteral = "USB DIRECTでDACの音量だけを使う"), isOn = Binding(get = { -> player.usbHardwareVolumeOnly }, set = { enabled ->
                        if (enabled) {
                            confirmHardwareVolume = true
                        } else {
                            player.usbHardwareVolumeOnly = false
                        }
                    }))
                        .tint(Theme.accent)
                        .confirmationDialog(LocalizedStringKey(stringLiteral = "USB DACの音量を下げてください"), isPresented = Binding({ _confirmHardwareVolume.wrappedValue }, { it -> _confirmHardwareVolume.wrappedValue = it }), actions = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Button(LocalizedStringKey(stringLiteral = "DACの音量だけを使う")) { -> player.usbHardwareVolumeOnly = true }.Compose(composectx)
                                Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }, message = { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(LocalizedStringKey(stringLiteral = "USB直接出力ではAndroidの音量調整が無効になります。音量が急に上がる場合があります。DACやアンプ側で先に音量を下げてください。")).Compose(composectx)
                                ComposeResult.ok
                            }
                        }).Compose(composectx)
                    infoRow("デバイス", player.outputDetail).Compose(composectx)
                    if (!player.usbCapability.isEmpty) {
                        Text(player.usbCapability)
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.secondaryText)
                            .padding(Edge.Set.vertical, 4.0).Compose(composectx)
                    }
                    if (player.usbPermissionRequired) {
                        Button(LocalizedStringKey(stringLiteral = "USB DACへのアクセスを許可")) { -> player.requestUsbDirectPermission() }
                            .foregroundColor(Theme.accent).Compose(composectx)
                    }
                    infoRow("現在の出力", player.activeRouteText).Compose(composectx)
                    if (player.current != null && player.routeLine.contains("USB DIRECT")) {
                        Button(LocalizedStringKey(stringLiteral = "この曲を標準出力で続ける")) { -> player.resumeOnSystemOutput() }
                            .foregroundColor(Theme.accent).Compose(composectx)
                    }
                    player.current.sref()?.let { track ->
                        infoRow("音源", "${track.sampleRateText} / ${track.bitDepthText}").Compose(composectx)
                    }
                    infoRow("出力レート", player.outputRateText).Compose(composectx)
                    if (!player.usbDiagnostic.isEmpty) {
                        Text(player.usbDiagnostic)
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.secondaryText).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private val playbackCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Toggle(LocalizedStringKey(stringLiteral = "プレイリストでは端末内の音源を優先"), isOn = Binding({ _player.wrappedValue.preferLocalPlaylistAudio }, { it -> _player.wrappedValue.preferLocalPlaylistAudio = it }))
                        .tint(Theme.accent).Compose(composectx)
                    Toggle(LocalizedStringKey(stringLiteral = "標準出力でギャップレス再生を優先"), isOn = Binding({ _player.wrappedValue.gaplessPreferred }, { it -> _player.wrappedValue.gaplessPreferred = it }))
                        .tint(Theme.accent).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "対応する連続トラックで有効です。USBビットパーフェクト、ALAC・DSDの専用経路は対象外です。"))
                        .font(Font.system(size = 10.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)

                    Toggle(LocalizedStringKey(stringLiteral = "キューの最後に似た曲を再生"), isOn = Binding({ _player.wrappedValue.autoplayRelated }, { it -> _player.wrappedValue.autoplayRelated = it }))
                        .tint(Theme.accent).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "YouTubeの曲を聴き終えたときに関連曲を追加します。"))
                        .font(Font.system(size = 10.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)

                    Toggle(isOn = Binding({ _player.wrappedValue.repeatEnabled }, { it -> _player.wrappedValue.repeatEnabled = it })) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "リピート"))
                                        .font(Font.system(size = 13.0, weight = Font.Weight.medium))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "キューの最後まで再生したら先頭へ戻る"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .tint(Theme.accent).Compose(composectx)

                    Rectangle()
                        .fill(Theme.hairline)
                        .frame(height = 1.0)
                        .padding(Edge.Set.vertical, 8.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val lyricsSizeCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "表示"))
                        .font(Font.headline)
                        .foregroundColor(Color.white).Compose(composectx)
                    Toggle(LocalizedStringKey(stringLiteral = "検索タブをYouTubeで開く"), isOn = Binding({ _player.wrappedValue.searchStartsOnYouTube }, { it -> _player.wrappedValue.searchStartsOnYouTube = it })).Compose(composectx)
                    Text({
                        val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                        str.appendLiteral("歌詞の文字サイズ · ")
                        str.appendInterpolation(Int(player.lyricsFontSize))
                        str.appendLiteral(" pt")
                        LocalizedStringKey(stringInterpolation = str)
                    }())
                        .foregroundColor(Color.white).Compose(composectx)
                    Slider(value = Binding({ _player.wrappedValue.lyricsFontSize }, { it -> _player.wrappedValue.lyricsFontSize = it }), in_ = 13.0..54.0, step = 1.0).Compose(composectx)
                    Text(LocalizedStringKey(stringLiteral = "歌詞のプレビュー"))
                        .font(Font.system(size = player.lyricsFontSize))
                        .foregroundColor(Color.white).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val aiRestorationCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.top, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "AI DAU · TEMPORAL"))
                                        .font(Font.system(size = 13.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "高域レストレーション DSP"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Spacer().Compose(composectx)
                            Text(player.aiStatusLabel)
                                .font(Font.system(size = 10.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                .tracking(0.6)
                                .foregroundColor(if (player.aiRestorationStatus == AIRestorationStatus.active) Theme.warn else Theme.secondaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Toggle(isOn = Binding({ _player.wrappedValue.aiRestorationEnabled }, { it -> _player.wrappedValue.aiRestorationEnabled = it })) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "圧縮音源の高域を補正"))
                                        .font(Font.system(size = 13.0, weight = Font.Weight.medium))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "AAC / MP3 / YouTube のみ。FLAC / WAV / ALAC は原音のまま"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .tint(Theme.accent)
                    .padding(Edge.Set.top, 10.0).Compose(composectx)

                    VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "STRENGTH"))
                                        .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                        .tracking(0.8)
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    Spacer().Compose(composectx)
                                    Text(String(format = "%.0f%%", player.aiStrength * 100))
                                        .font(Font.system(size = 11.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Slider(value = Binding({ _player.wrappedValue.aiStrength }, { it -> _player.wrappedValue.aiStrength = it }), in_ = 0.0..1.0)
                                .tint(Theme.accent)
                                .disabled(!player.aiRestorationEnabled)
                                .opacity(if (player.aiRestorationEnabled) 1.0 else 0.45).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 10.0).Compose(composectx)

                    Rectangle()
                        .fill(Theme.hairline)
                        .frame(height = 1.0)
                        .padding(Edge.Set.vertical, 9.0).Compose(composectx)

                    infoRow("MODEL", "DAU TEMPORAL").Compose(composectx)
                    infoRow("PROCESSOR", player.aiStatusLabel).Compose(composectx)
                    if (player.aiRestorationStatus == AIRestorationStatus.active) {
                        infoRow("推論時間（平均）", String(format = "%.1f ms", player.aiInferenceMs)).Compose(composectx)
                        if (player.aiInferenceCount > 0) {
                            infoRow("完了した推論", "${player.aiInferenceCount} 回").Compose(composectx)
                        }
                    } else if (player.aiRestorationEnabled) {
                        Text(LocalizedStringKey(stringLiteral = "対応する圧縮音源を再生し、処理が始まると数値が表示されます。"))
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.secondaryText).Compose(composectx)
                    }

                    Text(LocalizedStringKey(stringLiteral = "AI 補正または EQ オン中は SIGNAL DECK が PROCESSED になります。ビットパーフェクト表示は行いません。"))
                        .font(Font.system(size = 10.0))
                        .foregroundColor(Theme.tertiaryText)
                        .fixedSize(horizontal = false, vertical = true)
                        .padding(Edge.Set.top, 8.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val equalizerCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(alignment = VerticalAlignment.top, spacing = 10.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "5 BAND EQ"))
                                        .font(Font.system(size = 13.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "60 / 250 / 1k / 4k / 12k Hz"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            Spacer().Compose(composectx)
                            Text(player.eqStatusLabel)
                                .font(Font.system(size = 10.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                .tracking(0.6)
                                .foregroundColor(if (player.eqApplied) Theme.warn else Theme.secondaryText).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Toggle(isOn = Binding({ _player.wrappedValue.eqEnabled }, { it -> _player.wrappedValue.eqEnabled = it })) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "イコライザーを有効化"))
                                        .font(Font.system(size = 13.0, weight = Font.Weight.medium))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    Text(LocalizedStringKey(stringLiteral = "ストリーミング / 圧縮音源に適用されます"))
                                        .font(Font.system(size = 10.0))
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .tint(Theme.accent)
                    .padding(Edge.Set.top, 10.0).Compose(composectx)

                    HStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(LocalizedStringKey(stringLiteral = "PRESET"))
                                .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                .tracking(0.8)
                                .foregroundColor(Theme.secondaryText).Compose(composectx)
                            Spacer().Compose(composectx)
                            Menu(content = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ForEach(EQPreset.selectable) { preset ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(action = { -> player.selectEQPreset(preset) }, label = { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    if (player.eqPreset == preset) {
                                                        Label(preset.title, systemImage = "checkmark").Compose(composectx)
                                                    } else {
                                                        Text(preset.title).Compose(composectx)
                                                    }
                                                    ComposeResult.ok
                                                }
                                            }).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }, label = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    HStack(spacing = 6.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(player.eqPreset.title)
                                                .font(Font.system(size = 11.0, weight = Font.Weight.bold, design = Font.Design.monospaced)).Compose(composectx)
                                            Image(systemName = "chevron.up.chevron.down")
                                                .font(Font.system(size = 9.0, weight = Font.Weight.semibold)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .foregroundColor(Theme.accent)
                                    .padding(Edge.Set.horizontal, 10.0)
                                    .padding(Edge.Set.vertical, 7.0)
                                    .background(RoundedRectangle(cornerRadius = 8.0, style = RoundedCornerStyle.continuous)
                                        .fill(Theme.accent.opacity(0.13)))
                                    .overlay(RoundedRectangle(cornerRadius = 8.0, style = RoundedCornerStyle.continuous)
                                        .stroke(Theme.accent.opacity(0.35), lineWidth = 1.0)).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 12.0).Compose(composectx)

                    Rectangle()
                        .fill(Theme.hairline)
                        .frame(height = 1.0)
                        .padding(Edge.Set.vertical, 9.0).Compose(composectx)

                    ForEach(0..<EqualizerBand.count, id = { it }) { index ->
                        ComposeBuilder { composectx: ComposeContext ->
                            eqBandRow(index).Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    Rectangle()
                        .fill(Theme.hairline)
                        .frame(height = 1.0)
                        .padding(Edge.Set.vertical, 8.0).Compose(composectx)

                    infoRow("AUTO PREAMP", String(format = "%+.1f dB", player.eqPreampDB)).Compose(composectx)
                    infoRow("適用", if (player.eqApplied) "DSP ACTIVE" else (if (player.eqEnabled) "READY" else "BYPASS")).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "EQ オン中は SIGNAL DECK が PROCESSED になり、ビットパーフェクト表示は行いません。"))
                        .font(Font.system(size = 10.0))
                        .foregroundColor(Theme.tertiaryText)
                        .fixedSize(horizontal = false, vertical = true)
                        .padding(Edge.Set.top, 8.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun eqBandRow(index: Int): View {
        val gain = if (player.eqGains.indices.contains(index)) player.eqGains[index] else 0
        return HStack(spacing = 9.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(EqualizerBand.labels[index])
                    .font(Font.system(size = 10.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                    .foregroundColor(Theme.secondaryText)
                    .frame(width = 28.0, alignment = Alignment.leading).Compose(composectx)

                Slider(value = Binding(get = { -> if (player.eqGains.indices.contains(index)) player.eqGains[index] else 0.0 }, set = { it -> player.setEQGain(at = index, value = it) }), in_ = EqualizerBand.range, step = EqualizerBand.step)
                    .tint(Theme.accent).Compose(composectx)

                Text(String(format = "%+.1f", gain))
                    .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                    .foregroundColor(if (gain == 0) Theme.tertiaryText else Color.white)
                    .frame(width = 40.0, alignment = Alignment.trailing).Compose(composectx)
                ComposeResult.ok
            }
        }
        .padding(Edge.Set.vertical, 2.0)
    }

    private val limitationCard: View
        get() {
            return ShellCard(spacing = 9.0, bordered = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "この端末での動作"))
                        .font(Font.system(size = 12.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                        .foregroundColor(Theme.warn).Compose(composectx)

                    limitationRow("USB DAC はシステムのオーディオ経路で接続されます。ジャック / USB Audio に対応した DAC を挿すと自動で切り替わります。").Compose(composectx)
                    limitationRow("DAC のハードウェア音量はアプリから変更できません。音量はシステム側で操作してください。").Compose(composectx)
                    limitationRow("サンプルレートは「希望値」しか指定できず、実際の出力レートは端末・OS・DAC が決めます。").Compose(composectx)
                    limitationRow("そのため設定には、実際に使える経路と実測レートだけを表示しています。").Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun infoRow(title: String, value: String): View {
        return HStack(alignment = VerticalAlignment.firstTextBaseline) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(title)
                    .font(Font.system(size = 12.0, weight = Font.Weight.medium))
                    .foregroundColor(Theme.secondaryText).Compose(composectx)
                Spacer(minLength = 10.0).Compose(composectx)
                Text(value)
                    .font(Font.system(size = 12.0, weight = Font.Weight.semibold))
                    .foregroundColor(Color.white)
                    .multilineTextAlignment(TextAlignment.trailing).Compose(composectx)
                ComposeResult.ok
            }
        }
        .padding(Edge.Set.top, 6.0)
    }

    private fun limitationRow(text: String): View {
        return HStack(alignment = VerticalAlignment.top, spacing = 7.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(LocalizedStringKey(stringLiteral = "・"))
                    .font(Font.system(size = 11.0))
                    .foregroundColor(Theme.tertiaryText).Compose(composectx)
                Text(text)
                    .font(Font.system(size = 11.0))
                    .foregroundColor(Theme.secondaryText)
                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                ComposeResult.ok
            }
        }
        .padding(Edge.Set.top, 7.0)
    }

    private constructor(confirmHardwareVolume: Boolean = false, player: PlayerModel, privatep: Nothing? = null) {
        this._confirmHardwareVolume = skip.ui.State(confirmHardwareVolume)
        this._player = skip.ui.Bindable(player)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }
}

// MARK: - Disclosure / licenses

internal class LicensesView: View {
    internal enum class Mode {
        licenses,
        disclosure;
    }

    internal val mode: LicensesView.Mode
    private lateinit var dismiss: DismissAction

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(action = { -> dismiss() }, label = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Image(systemName = "xmark")
                                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                                .foregroundColor(Color.white)
                                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    })
                                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                                    Spacer().Compose(composectx)

                                    Text(if (mode == LicensesView.Mode.licenses) "ライセンス / NOTICE" else "技術公表")
                                        .font(Font.system(size = 17.0, weight = Font.Weight.semibold))
                                        .foregroundColor(Color.white).Compose(composectx)

                                    Spacer().Compose(composectx)

                                    Color.clear.frame(width = 40.0, height = 40.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            if (mode == LicensesView.Mode.disclosure) {
                                disclosureText.Compose(composectx)
                            } else {
                                licenseText.Compose(composectx)
                            }
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.bottom, 24.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .background(Theme.background.ignoresSafeArea())
            .preferredColorScheme(ColorScheme.dark).Compose(composectx)
        }
    }

    @Composable
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }

    private val disclosureText: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "USSBAP — 技術公表"))
                        .font(Font.system(size = 14.0, weight = Font.Weight.bold))
                        .foregroundColor(Theme.accent).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "Version 1.8.2 (build 22) · 2026-12-21"))
                        .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                        .foregroundColor(Theme.tertiaryText).Compose(composectx)

                    disclosureSection("1. 音声経路", """ローカル音源 (FLAC / WAV / AIFF / ALAC):
ExoPlayer (Media3) + FFmpeg 拡張でデコードし、Android のオーディオ経路へ出力します。EQ オフではソフトウェア音量・EQ・AI を挟みません。

ストリーミング / 圧縮音源:
YouTube ストリームも ExoPlayer で再生します。AAC / MP3 には AI DAU と EQ の DSP を適用します。""").Compose(composectx)

                    disclosureSection("2. 5 BAND EQ", """60 / 250 / 1k / 4k / 12k Hz の 5 バンド、±12 dB、0.5 dB 刻みです。プリセットは FLAT / BASS / VOCAL / BASS + VOCAL / V-SHAPE / CLARITY。最大ブースト分を自動プリゲインし、コンプレッサーやバスブーストは使いません。

EQ はサンプル値を変更するため、オンの間はビットパーフェクト再生ではありません。オフに戻すと DIRECT 経路に戻ります。""").Compose(composectx)

                    disclosureSection("3. AI DAU", """DAU TEMPORAL は圧縮音源 (AAC / MP3 / YouTube) の高域を補正する DSP です。44.1 / 48 kHz のステレオだけを対象とし、FLAC / WAV / ALAC は変更しません。EQ と同時に使う場合は AI の後段に EQ を適用します。""").Compose(composectx)

                    disclosureSection("4. ビットパーフェクト判定", """実際の出力レートは端末・OS・DAC が決めます。本アプリは「ビットパーフェクト」を保証せず、SOURCE / REQUESTED / ACTUAL を分離して表示します。

判定は PASSTHROUGH CANDIDATE / RESAMPLED / PROCESSED / UNKNOWN の観測結果です。EQ または AI が動作している間は PROCESSED と表示します。""").Compose(composectx)

                    disclosureSection("5. プライバシー", """音声データを開発者のサーバーへ送信しません。YouTube のストリーミング / 検索、歌詞取得 (LRCLIB / lyrics.ovh) は各サービスの通信です。EQ・AI・再生設定は端末内の SharedPreferences に保存します。

YouTube ログイン Cookie は端末内の暗号化ストレージに保存し、YouTube Music のログイン確認・アカウント依存コンテンツ（高く評価した曲 / アカウントのミックス / パーソナライズフィード）の取得にのみ使用します。未ログイン時はアカウント向けリクエストを送信しません。""").Compose(composectx)

                    disclosureSection("6. iOS 版との違い", """iOS 版の EQ はローカルとストリーミングの両方で使えますが、Android 版の DSP / EQ はストリーミング / 圧縮音源が対象です。対応USB DACでは、再生設定からUSB DACへの直接出力を優先できます。""").Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "ソースコードと NOTICE: https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP"))
                        .font(Font.system(size = 10.0))
                        .foregroundColor(Theme.tertiaryText)
                        .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.top, 6.0)
        }

    private fun disclosureSection(title: String, body: String): View {
        return VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(title)
                    .font(Font.system(size = 12.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                    .foregroundColor(Color.white).Compose(composectx)
                Text(body)
                    .font(Font.system(size = 11.0))
                    .foregroundColor(Theme.secondaryText)
                    .lineSpacing(3.0)
                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private val licenseText: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    licenseBlock(title = "USSBAP", body = "GNU General Public License v3.0 (GPL-3.0-only). Copyright (C) 2026 USSBAP Project. 本アプリは USSBAP の Android 版です。").Compose(composectx)
                    licenseBlock(title = "ExoPlayer / Media3", body = "Apache License 2.0. Copyright (C) The Android Open Source Project. 音声の再生・デコードに使用しています。").Compose(composectx)
                    licenseBlock(title = "FFmpeg", body = "LGPL-2.1-or-later (選択した構成に応じ GPL)。FLAC / ALAC など各種フォーマットのデコードに使用しています。").Compose(composectx)
                    licenseBlock(title = "Chaquopy / yt-dlp", body = "MIT License / Unlicense. YouTube のストリーム解決に使用しています。").Compose(composectx)
                    licenseBlock(title = "OkHttp", body = "Apache License 2.0. Copyright (C) Square, Inc. HTTP 通信に使用しています。").Compose(composectx)
                    licenseBlock(title = "NOTICE", body = "本アプリは上記の第三者ソフトウェアを含みます。完全なコンポーネント一覧・著作権表示・ライセンス全文は THIRD_PARTY_NOTICES.md と licenses/ に収録しています。").Compose(composectx)

                    VStack(alignment = HorizontalAlignment.leading, spacing = 6.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            licenseLink("ソースコード / NOTICE", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP").Compose(composectx)
                            licenseLink("THIRD_PARTY_NOTICES.md", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/THIRD_PARTY_NOTICES.md").Compose(composectx)
                            licenseLink("GPL-3.0 全文", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/licenses/GPL-3.0.txt").Compose(composectx)
                            licenseLink("MIT 全文", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/licenses/MIT.txt").Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 4.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.top, 6.0)
        }

    private fun licenseLink(title: String, url: String): View {
        return Link(destination = URL(string = url)) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 4.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Text(title)
                            .font(Font.system(size = 11.0, weight = Font.Weight.medium)).Compose(composectx)
                        Image(systemName = "arrow.up.right")
                            .font(Font.system(size = 9.0, weight = Font.Weight.semibold)).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .foregroundColor(Theme.accent).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private fun licenseBlock(title: String, body: String): View {
        return VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                Text(title)
                    .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                    .foregroundColor(Color.white).Compose(composectx)
                Text(body)
                    .font(Font.system(size = 11.0))
                    .foregroundColor(Theme.secondaryText)
                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    constructor(mode: LicensesView.Mode) {
        this.mode = mode
    }
}
