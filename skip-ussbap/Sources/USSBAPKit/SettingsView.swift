import SwiftUI

// MARK: - Settings

struct SettingsView: View {
    @ObservedObject var player: PlayerModel
    @Environment(\.dismiss) private var dismiss

    @State private var artworkQuality = UserDefaults.standard.string(forKey: "artworkQuality") ?? "high"
    @State private var showPlaybackSettings = false
    @State private var showLicenses = false
    @State private var showDisclosure = false
    @State private var showStreamQuality = false
    @State private var showDownloadManager = false
    @State private var confirmBackupImport = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 12) {
                header

                MiniSectionLabel(text: "AUDIO")
                    .padding(.top, 4)

                NeonRowButton(title: "再生設定", detail: player.outputTitle) {
                    showPlaybackSettings = true
                }

                MiniSectionLabel(text: "アプリ")
                NeonRowButton(title: "アップデートを確認", detail: "GitHub Releases") {
                    player.checkAppUpdate()
                }

                MiniSectionLabel(text: "表示")
                Picker("ジャケット画質", selection: $artworkQuality) {
                    Text("軽量").tag("low")
                    Text("標準").tag("standard")
                    Text("高画質").tag("high")
                }
                .pickerStyle(.segmented)
                .accessibilityLabel("ジャケット画質")
                .onChange(of: artworkQuality) { value in
                    UserDefaults.standard.set(value, forKey: "artworkQuality")
                }

                MiniSectionLabel(text: "開発を応援")
                projectLink("コーヒーで開発を応援", url: "https://ko-fi.com/ussbapsupport", icon: "heart")
                projectLink("XでUSSBAPを紹介する", url: "https://twitter.com/intent/tweet?text=USSBAP%E3%81%A7%E9%9F%B3%E6%A5%BD%E3%82%92%E8%81%B4%E3%81%84%E3%81%A6%E3%81%84%E3%81%BE%E3%81%99%E3%80%82%E7%AB%AF%E6%9C%AB%E5%86%85%E3%81%AE%E6%9B%B2%E3%81%A8YouTube%20Music%E3%82%92%E3%81%B2%E3%81%A8%E3%81%A4%E3%81%AE%E3%82%AD%E3%83%A5%E3%83%BC%E3%81%A7%E5%86%8D%E7%94%9F%E3%81%A7%E3%81%8D%E3%82%8BAndroid%E3%83%97%E3%83%AC%E3%83%BC%E3%83%A4%E3%83%BC%E3%81%A7%E3%81%99%E3%80%82&url=https%3A%2F%2Fgithub.com%2Fkeshigomu-sawaniwan-kyoudoryouri%2FUSSBAP%2Freleases%2Flatest", icon: "square.and.arrow.up")

                MiniSectionLabel(text: "バックアップ")
                NeonRowButton(title: "バックアップを保存", detail: "設定とプレイリスト") {
                    player.exportBackup()
                }
                NeonRowButton(title: "バックアップを読み込む", detail: "プレイリストを追加") {
                    confirmBackupImport = true
                }
                .confirmationDialog("バックアップを復元しますか？", isPresented: $confirmBackupImport) {
                    Button("ファイルを選ぶ") { player.importBackup() }
                } message: {
                    Text("バックアップ内の設定を適用し、重複しないプレイリストを追加します。")
                }

                MiniSectionLabel(text: "YOUTUBE")
                    .padding(.top, 10)

                NeonRowButton(title: "再生音質", detail: player.streamQuality.title) {
                    showStreamQuality = true
                }

                NeonRowButton(title: "ダウンロード音源の管理", detail: "\(player.downloadList.count) 曲") {
                    showDownloadManager = true
                }

                NeonRowButton(title: "YouTubeにログイン", detail: youtubeLoginDetail) {
                    player.requestYouTubeLogin()
                }

                if let account = player.youtubeAccount, player.isYouTubeLoggedIn {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(account.name)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.white)
                        if !accountDetail(account).isEmpty {
                            Text(accountDetail(account))
                                .font(.system(size: 10))
                                .foregroundColor(Theme.secondaryText)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .padding(.horizontal, 4)
                }

                if let warning = player.youtubeAccountWarning {
                    Text(warning)
                        .font(.system(size: 10))
                        .foregroundColor(Theme.warn)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 4)
                }

                // Bound straight to the model's @Published flag so the
                // switch flips immediately on tap (no reopen needed).
                Toggle(isOn: Binding(
                    get: { player.recommendUseAccount },
                    set: { player.setRecommendationUseAccount($0) }
                )) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("おすすめにYouTubeアカウントを使用")
                            .font(.system(size: 13, weight: .medium))
                            .foregroundColor(.white)
                        Text("ログイン中のYouTube cookieをGoogleのパーソナライズフィード取得に使います。OFFのときは「YTMusicからのおすすめ」を端末内の履歴だけで生成します。")
                            .font(.system(size: 10))
                            .foregroundColor(Theme.secondaryText)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .tint(Theme.accent)
                .padding(.top, 10)

                Text("低 = 48 kbps、中 = 128 kbps、高 = その動画の最高音質（通常 130 kbps 前後）。選択は保存され、再生中のストリームにもすぐ反映されます。64 kbps は YouTube の M4A にはないため、中は 128 kbps にしています。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .fixedSize(horizontal: false, vertical: true)

                MiniSectionLabel(text: "アプリケーション情報")
                    .padding(.top, 10)

                appInfo

                NeonRowButton(title: "技術公表") {
                    showDisclosure = true
                }
                NeonRowButton(title: "ライセンス / NOTICE") {
                    showLicenses = true
                }

                Text("設定には、現在使える項目だけを表示しています。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 24)
        }
        .background(Theme.background.ignoresSafeArea())
        .preferredColorScheme(.dark)
        .sheet(isPresented: $showPlaybackSettings) {
            PlaybackSettingsView(player: player)
        }
        .sheet(isPresented: $showDownloadManager) {
            DownloadManageView(player: player)
        }
        .onAppear {
            player.fetchDownloadList()
            player.refreshYouTubeAccount(loadMixes: false)
        }
        .sheet(isPresented: $showLicenses) {
            LicensesView(mode: LicensesView.Mode.licenses)
        }
        .sheet(isPresented: $showDisclosure) {
            LicensesView(mode: LicensesView.Mode.disclosure)
        }
        .confirmationDialog("YouTube 再生音質", isPresented: $showStreamQuality, titleVisibility: .visible) {
            ForEach(StreamQuality.allCases) { quality in
                Button("\(quality == player.streamQuality ? "✓ " : "")\(quality.title) — \(quality.detail)") {
                    player.streamQuality = quality
                }
            }
            Button("キャンセル", role: .cancel) {}
        } message: {
            Text("音質はダウンロードに使います。ストリーミングは開始速度を優先して約 96 kbps で再生します。")
        }
    }

    private var youtubeLoginDetail: String {
        if !player.isYouTubeLoggedIn { return "未ログイン" }
        if let account = player.youtubeAccount { return account.name }
        return "ログイン済み"
    }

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

    private var header: some View {
        HStack {
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)

            Spacer()

            Text("設定")
                .font(.system(size: 20, weight: .semibold))
                .foregroundColor(.white)

            Spacer()

            Color.clear.frame(width: 40, height: 40)
        }
        .padding(.top, 4)
    }

    private func projectLink(_ title: String, url: String, icon: String) -> some View {
        Link(destination: URL(string: url)!) {
            HStack(spacing: 10) {
                Image(systemName: icon)
                    .foregroundColor(Theme.accent)
                    .frame(width: 24)
                Text(title)
                    .foregroundColor(.white)
                Spacer()
                Image(systemName: "arrow.up.right")
                    .foregroundColor(Theme.secondaryText)
            }
            .font(.system(size: 14, weight: .medium))
            .padding(.horizontal, 14)
            .frame(minHeight: 48)
            .background(RoundedRectangle(cornerRadius: 10).fill(Theme.card))
        }
    }

    private var appInfo: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text("USSBAP v1.8.15")
                .font(.system(size: 18, weight: .bold))
                .foregroundColor(.white)
            Text("USB Streaming BitPerfect Audio Player")
                .font(.system(size: 12))
                .foregroundColor(Theme.secondaryText)
            Text("LOCAL / YOUTUBE STREAM")
                .font(.system(size: 10, weight: .semibold, design: .monospaced))
                .foregroundColor(Theme.accent)
                .padding(.top, 2)

            VStack(alignment: .leading, spacing: 2) {
                Text("Build: 35")
                Text("Minimum: Android 10 (API 29)")
                Text("Audio Engine: ExoPlayer (Media3) / FFmpeg")
                Text("License: GPL-3.0")
            }
            .font(.system(size: 11, design: .monospaced))
            .foregroundColor(Theme.secondaryText)
            .padding(.top, 8)
        }
        .padding(.bottom, 4)
    }
}

// MARK: - Playback settings

struct PlaybackSettingsView: View {
    @State private var confirmHardwareVolume = false
    @ObservedObject var player: PlayerModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 18) {
                header

                DeckSectionTitle(text: "出力")
                outputCard

                DeckSectionTitle(text: "再生")
                playbackCard

                DeckSectionTitle(text: "歌詞")
                lyricsSizeCard

                DeckSectionTitle(text: "AI DAU")
                aiRestorationCard

                DeckSectionTitle(text: "イコライザー")
                equalizerCard

                DeckSectionTitle(text: "Androidの再生経路")
                limitationCard

                Text("EQ オン中は SIGNAL DECK が PROCESSED になり、ビットパーフェクト表示は行いません。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.tertiaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .background(Theme.background.ignoresSafeArea())
        .preferredColorScheme(.dark)
    }

    private var header: some View {
        HStack {
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)

            Spacer()

            Text("再生設定")
                .font(.system(size: 20, weight: .semibold))
                .foregroundColor(.white)

            Spacer()

            Color.clear.frame(width: 40, height: 40)
        }
        .padding(.top, 4)
    }

    private var outputCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            Text(player.usbBitPerfectEnabled ? "USB DIRECT 優先" : "Androidの標準出力")
                .font(.system(size: 18, weight: .bold, design: .monospaced))
                .foregroundColor(.white)
                .padding(.top, 2)

            Text("対応するステレオのFLAC・WAV・ALACを直接出力します。許可後に曲を選び直してください。")
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .padding(.top, 2)

            Toggle("USB DACを直接制御（排他）", isOn: $player.usbBitPerfectEnabled)
                .tint(Theme.accent)
            Toggle("USB DIRECTでDACの音量だけを使う", isOn: Binding(
                get: { player.usbHardwareVolumeOnly },
                set: { enabled in
                    if enabled { confirmHardwareVolume = true }
                    else { player.usbHardwareVolumeOnly = false }
                }
            ))
            .tint(Theme.accent)
            .confirmationDialog("USB DACの音量を下げてください", isPresented: $confirmHardwareVolume) {
                Button("DACの音量だけを使う") { player.usbHardwareVolumeOnly = true }
                Button("キャンセル", role: .cancel) {}
            } message: {
                Text("USB直接出力ではAndroidの音量調整が無効になります。音量が急に上がる場合があります。DACやアンプ側で先に音量を下げてください。")
            }
            infoRow("デバイス", player.outputDetail)
            if !player.usbCapability.isEmpty {
                Text(player.usbCapability)
                    .font(.system(size: 11))
                    .foregroundColor(Theme.secondaryText)
                    .padding(.vertical, 4)
            }
            if player.usbPermissionRequired {
                Button("USB DACへのアクセスを許可") { player.requestUsbDirectPermission() }
                    .foregroundColor(Theme.accent)
            }
            infoRow("現在の出力", player.activeRouteText)
            if player.current != nil && player.routeLine.contains("USB DIRECT") {
                Button("この曲を標準出力で続ける") { player.resumeOnSystemOutput() }
                    .foregroundColor(Theme.accent)
            }
            if let track = player.current {
                infoRow("音源", "\(track.sampleRateText) / \(track.bitDepthText)")
            }
            infoRow("出力レート", player.outputRateText)
            if !player.usbDiagnostic.isEmpty {
                Text(player.usbDiagnostic)
                    .font(.system(size: 10))
                    .foregroundColor(Theme.secondaryText)
            }
        }
    }

    private var playbackCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            Toggle("プレイリストでは端末内の音源を優先", isOn: $player.preferLocalPlaylistAudio)
                .tint(Theme.accent)
            Toggle("標準出力でギャップレス再生を優先", isOn: $player.gaplessPreferred)
                .tint(Theme.accent)
            Text("対応する連続トラックで有効です。USBビットパーフェクト、ALAC・DSDの専用経路は対象外です。")
                .font(.system(size: 10))
                .foregroundColor(Theme.secondaryText)

            Toggle("キューの最後に似た曲を再生", isOn: $player.autoplayRelated)
                .tint(Theme.accent)
            Text("YouTubeの曲を聴き終えたときに関連曲を追加します。")
                .font(.system(size: 10))
                .foregroundColor(Theme.secondaryText)

            Toggle(isOn: $player.repeatEnabled) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("リピート")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(.white)
                    Text("キューの最後まで再生したら先頭へ戻る")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
            }
            .tint(Theme.accent)

            Rectangle()
                .fill(Theme.hairline)
                .frame(height: 1)
                .padding(.vertical, 8)
        }
    }

    private var lyricsSizeCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            Text("表示")
                .font(.headline)
                .foregroundColor(.white)
            Toggle("検索タブをYouTubeで開く", isOn: $player.searchStartsOnYouTube)
            Text("歌詞の文字サイズ · \(Int(player.lyricsFontSize)) pt")
                .foregroundColor(.white)
            Slider(value: $player.lyricsFontSize, in: 13.0...54.0, step: 1.0)
            Text("歌詞のプレビュー")
                .font(.system(size: player.lyricsFontSize))
                .foregroundColor(.white)
        }
    }

    private var aiRestorationCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("AI DAU · TEMPORAL")
                        .font(.system(size: 13, weight: .bold, design: .monospaced))
                        .foregroundColor(.white)
                    Text("高域レストレーション DSP")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
                Spacer()
                Text(player.aiStatusLabel)
                    .font(.system(size: 10, weight: .bold, design: .monospaced))
                    .tracking(0.6)
                    .foregroundColor(player.aiRestorationStatus == .active ? Theme.warn : Theme.secondaryText)
            }

            Toggle(isOn: $player.aiRestorationEnabled) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("圧縮音源の高域を補正")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(.white)
                    Text("AAC / MP3 / YouTube のみ。FLAC / WAV / ALAC は原音のまま")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
            }
            .tint(Theme.accent)
            .padding(.top, 10)

            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text("STRENGTH")
                        .font(.system(size: 10, weight: .medium, design: .monospaced))
                        .tracking(0.8)
                        .foregroundColor(Theme.secondaryText)
                    Spacer()
                    Text(String(format: "%.0f%%", player.aiStrength * 100))
                        .font(.system(size: 11, weight: .medium, design: .monospaced))
                        .foregroundColor(.white)
                }
                Slider(value: $player.aiStrength, in: 0.0...1.0)
                    .tint(Theme.accent)
                    .disabled(!player.aiRestorationEnabled)
                    .opacity(player.aiRestorationEnabled ? 1.0 : 0.45)
            }
            .padding(.top, 10)

            Rectangle()
                .fill(Theme.hairline)
                .frame(height: 1)
                .padding(.vertical, 9)

            infoRow("MODEL", "DAU TEMPORAL")
            infoRow("PROCESSOR", player.aiStatusLabel)
            if player.aiRestorationStatus == .active {
                infoRow("推論時間（平均）", String(format: "%.1f ms", player.aiInferenceMs))
                if player.aiInferenceCount > 0 {
                    infoRow("完了した推論", "\(player.aiInferenceCount) 回")
                }
            } else if player.aiRestorationEnabled {
                Text("対応する圧縮音源を再生し、処理が始まると数値が表示されます。")
                    .font(.system(size: 10))
                    .foregroundColor(Theme.secondaryText)
            }

            Text("AI 補正または EQ オン中は SIGNAL DECK が PROCESSED になります。ビットパーフェクト表示は行いません。")
                .font(.system(size: 10))
                .foregroundColor(Theme.tertiaryText)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 8)
        }
    }

    private var equalizerCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("5 BAND EQ")
                        .font(.system(size: 13, weight: .bold, design: .monospaced))
                        .foregroundColor(.white)
                    Text("60 / 250 / 1k / 4k / 12k Hz")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
                Spacer()
                Text(player.eqStatusLabel)
                    .font(.system(size: 10, weight: .bold, design: .monospaced))
                    .tracking(0.6)
                    .foregroundColor(player.eqApplied ? Theme.warn : Theme.secondaryText)
            }

            Toggle(isOn: $player.eqEnabled) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("イコライザーを有効化")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(.white)
                    Text("ストリーミング / 圧縮音源に適用されます")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.secondaryText)
                }
            }
            .tint(Theme.accent)
            .padding(.top, 10)

            HStack {
                Text("PRESET")
                    .font(.system(size: 10, weight: .medium, design: .monospaced))
                    .tracking(0.8)
                    .foregroundColor(Theme.secondaryText)
                Spacer()
                Menu {
                    ForEach(EQPreset.selectable) { preset in
                        Button {
                            player.selectEQPreset(preset)
                        } label: {
                            if player.eqPreset == preset {
                                Label(preset.title, systemImage: "checkmark")
                            } else {
                                Text(preset.title)
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 6) {
                        Text(player.eqPreset.title)
                            .font(.system(size: 11, weight: .bold, design: .monospaced))
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 9, weight: .semibold))
                    }
                    .foregroundColor(Theme.accent)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 7)
                    .background(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(Theme.accent.opacity(0.13))
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .stroke(Theme.accent.opacity(0.35), lineWidth: 1)
                    )
                }
            }
            .padding(.top, 12)

            Rectangle()
                .fill(Theme.hairline)
                .frame(height: 1)
                .padding(.vertical, 9)

            ForEach(0..<EqualizerBand.count, id: \.self) { index in
                eqBandRow(index)
            }

            Rectangle()
                .fill(Theme.hairline)
                .frame(height: 1)
                .padding(.vertical, 8)

            infoRow("AUTO PREAMP", String(format: "%+.1f dB", player.eqPreampDB))
            infoRow("適用", player.eqApplied ? "DSP ACTIVE" : (player.eqEnabled ? "READY" : "BYPASS"))

            Text("EQ オン中は SIGNAL DECK が PROCESSED になり、ビットパーフェクト表示は行いません。")
                .font(.system(size: 10))
                .foregroundColor(Theme.tertiaryText)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 8)
        }
    }

    private func eqBandRow(_ index: Int) -> some View {
        let gain = player.eqGains.indices.contains(index) ? player.eqGains[index] : 0
        return HStack(spacing: 9) {
            Text(EqualizerBand.labels[index])
                .font(.system(size: 10, weight: .semibold, design: .monospaced))
                .foregroundColor(Theme.secondaryText)
                .frame(width: 28, alignment: .leading)

            Slider(
                value: Binding(
                    get: { player.eqGains.indices.contains(index) ? player.eqGains[index] : 0.0 },
                    set: { player.setEQGain(at: index, value: $0) }
                ),
                in: EqualizerBand.range,
                step: EqualizerBand.step
            )
            .tint(Theme.accent)

            Text(String(format: "%+.1f", gain))
                .font(.system(size: 10, weight: .medium, design: .monospaced))
                .foregroundColor(gain == 0 ? Theme.tertiaryText : .white)
                .frame(width: 40, alignment: .trailing)
        }
        .padding(.vertical, 2)
    }

    private var limitationCard: some View {
        ShellCard(spacing: 9, bordered: false) {
            Text("この端末での動作")
                .font(.system(size: 12, weight: .semibold, design: .monospaced))
                .foregroundColor(Theme.warn)

            limitationRow("USB DAC はシステムのオーディオ経路で接続されます。ジャック / USB Audio に対応した DAC を挿すと自動で切り替わります。")
            limitationRow("DAC のハードウェア音量はアプリから変更できません。音量はシステム側で操作してください。")
            limitationRow("サンプルレートは「希望値」しか指定できず、実際の出力レートは端末・OS・DAC が決めます。")
            limitationRow("そのため設定には、実際に使える経路と実測レートだけを表示しています。")
        }
    }

    private func infoRow(_ title: String, _ value: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(Theme.secondaryText)
            Spacer(minLength: 10)
            Text(value)
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(.white)
                .multilineTextAlignment(.trailing)
        }
        .padding(.top, 6)
    }

    private func limitationRow(_ text: String) -> some View {
        HStack(alignment: .top, spacing: 7) {
            Text("・")
                .font(.system(size: 11))
                .foregroundColor(Theme.tertiaryText)
            Text(text)
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.top, 7)
    }
}

// MARK: - Disclosure / licenses

struct LicensesView: View {
    enum Mode {
        case licenses
        case disclosure
    }

    let mode: Mode
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)

                    Spacer()

                    Text(mode == .licenses ? "ライセンス / NOTICE" : "技術公表")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)

                    Spacer()

                    Color.clear.frame(width: 40, height: 40)
                }

                if mode == .disclosure {
                    disclosureText
                } else {
                    licenseText
                }
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 24)
        }
        .background(Theme.background.ignoresSafeArea())
        .preferredColorScheme(.dark)
    }

    private var disclosureText: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("USSBAP — 技術公表")
                .font(.system(size: 14, weight: .bold))
                .foregroundColor(Theme.accent)

            Text("Version 1.8.2 (build 22) · 2026-12-21")
                .font(.system(size: 10, weight: .medium, design: .monospaced))
                .foregroundColor(Theme.tertiaryText)

            disclosureSection("1. 音声経路", """
            ローカル音源 (FLAC / WAV / AIFF / ALAC):
            ExoPlayer (Media3) + FFmpeg 拡張でデコードし、Android のオーディオ経路へ出力します。EQ オフではソフトウェア音量・EQ・AI を挟みません。

            ストリーミング / 圧縮音源:
            YouTube ストリームも ExoPlayer で再生します。AAC / MP3 には AI DAU と EQ の DSP を適用します。
            """)

            disclosureSection("2. 5 BAND EQ", """
            60 / 250 / 1k / 4k / 12k Hz の 5 バンド、±12 dB、0.5 dB 刻みです。プリセットは FLAT / BASS / VOCAL / BASS + VOCAL / V-SHAPE / CLARITY。最大ブースト分を自動プリゲインし、コンプレッサーやバスブーストは使いません。

            EQ はサンプル値を変更するため、オンの間はビットパーフェクト再生ではありません。オフに戻すと DIRECT 経路に戻ります。
            """)

            disclosureSection("3. AI DAU", """
            DAU TEMPORAL は圧縮音源 (AAC / MP3 / YouTube) の高域を補正する DSP です。44.1 / 48 kHz のステレオだけを対象とし、FLAC / WAV / ALAC は変更しません。EQ と同時に使う場合は AI の後段に EQ を適用します。
            """)

            disclosureSection("4. ビットパーフェクト判定", """
            実際の出力レートは端末・OS・DAC が決めます。本アプリは「ビットパーフェクト」を保証せず、SOURCE / REQUESTED / ACTUAL を分離して表示します。

            判定は PASSTHROUGH CANDIDATE / RESAMPLED / PROCESSED / UNKNOWN の観測結果です。EQ または AI が動作している間は PROCESSED と表示します。
            """)

            disclosureSection("5. プライバシー", """
            音声データを開発者のサーバーへ送信しません。YouTube のストリーミング / 検索、歌詞取得 (LRCLIB / lyrics.ovh) は各サービスの通信です。EQ・AI・再生設定は端末内の SharedPreferences に保存します。

            YouTube ログイン Cookie は端末内の暗号化ストレージに保存し、YouTube Music のログイン確認・アカウント依存コンテンツ（高く評価した曲 / アカウントのミックス / パーソナライズフィード）の取得にのみ使用します。未ログイン時はアカウント向けリクエストを送信しません。
            """)

            disclosureSection("6. iOS 版との違い", """
            iOS 版の EQ はローカルとストリーミングの両方で使えますが、Android 版の DSP / EQ はストリーミング / 圧縮音源が対象です。対応USB DACでは、再生設定からUSB DACへの直接出力を優先できます。
            """)

            Text("ソースコードと NOTICE: https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP")
                .font(.system(size: 10))
                .foregroundColor(Theme.tertiaryText)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.top, 6)
    }

    private func disclosureSection(_ title: String, _ body: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.system(size: 12, weight: .bold, design: .monospaced))
                .foregroundColor(.white)
            Text(body)
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .lineSpacing(3)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var licenseText: some View {
        VStack(alignment: .leading, spacing: 12) {
            licenseBlock(
                title: "USSBAP",
                body: "GNU General Public License v3.0 (GPL-3.0-only). Copyright (C) 2026 USSBAP Project. 本アプリは USSBAP の Android 版です。"
            )
            licenseBlock(
                title: "ExoPlayer / Media3",
                body: "Apache License 2.0. Copyright (C) The Android Open Source Project. 音声の再生・デコードに使用しています。"
            )
            licenseBlock(
                title: "FFmpeg",
                body: "LGPL-2.1-or-later (選択した構成に応じ GPL)。FLAC / ALAC など各種フォーマットのデコードに使用しています。"
            )
            licenseBlock(
                title: "Chaquopy / yt-dlp",
                body: "MIT License / Unlicense. YouTube のストリーム解決に使用しています。"
            )
            licenseBlock(
                title: "OkHttp",
                body: "Apache License 2.0. Copyright (C) Square, Inc. HTTP 通信に使用しています。"
            )
            licenseBlock(
                title: "NOTICE",
                body: "本アプリは上記の第三者ソフトウェアを含みます。完全なコンポーネント一覧・著作権表示・ライセンス全文は THIRD_PARTY_NOTICES.md と licenses/ に収録しています。"
            )

            VStack(alignment: .leading, spacing: 6) {
                licenseLink("ソースコード / NOTICE", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP")
                licenseLink("THIRD_PARTY_NOTICES.md", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/THIRD_PARTY_NOTICES.md")
                licenseLink("GPL-3.0 全文", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/licenses/GPL-3.0.txt")
                licenseLink("MIT 全文", "https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/blob/main/licenses/MIT.txt")
            }
            .padding(.top, 4)
        }
        .padding(.top, 6)
    }

    private func licenseLink(_ title: String, _ url: String) -> some View {
        Link(destination: URL(string: url)!) {
            HStack(spacing: 4) {
                Text(title)
                    .font(.system(size: 11, weight: .medium))
                Image(systemName: "arrow.up.right")
                    .font(.system(size: 9, weight: .semibold))
            }
            .foregroundColor(Theme.accent)
        }
    }

    private func licenseBlock(title: String, body: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.system(size: 13, weight: .bold))
                .foregroundColor(.white)
            Text(body)
                .font(.system(size: 11))
                .foregroundColor(Theme.secondaryText)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}
