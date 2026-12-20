# USSBAP — Streaming & Local Audio Player (Android)

Android 向けの音楽プレーヤーです。ローカル音源（FLAC / ALAC / MP3 など）、YouTube / YouTube Music のストリーミングとダウンロード、プレイリスト管理、歌詞表示に対応します。

UI は **SwiftUI で記述し、Skip（skip.tools）で Jetpack Compose / Kotlin にトランスパイル**しています。プラットフォーム依存の処理（再生エンジン、ライブラリ DB、YouTube 解決、ダウンロード、歌詞取得、USB 検出など）は Kotlin 側の `USSBAPPlayerBridge` が受け持ち、SwiftUI 側の `PlayerModel` と Bridge プロトコルを介して接続します。

> **USB DAC について**  
> かつて実装していた raw UAC2 直接送信（DIRECT USB）と USB Audio HAL / Mixer Attributes API によるビットパーフェクト出力は、Android ポータブル版では削除しました。現在は **Android の標準システム出力（システムミキサー）経由**で、USB DAC が接続されていればそこへ、無ければスピーカーへ出力します。DAC 検出（`UsbAudioDetect`）は OUTPUT 表示のために維持しています。44.1 kHz の音源はミキサーでリサンプルされる場合があります。

## 主な機能

- **ローカルライブラリ**: SAF による音楽フォルダ選択、アルバム／アーティスト／すべての曲／ダウンロード／最近再生、フルキューは**再生した画面のコンテキスト単位**で構築（アルバムから再生すればそのアルバムだけ、など）
- **すべて再生 / シャッフル再生**: 各リスト画面に両ボタン。シャッフルは「キューを積む時にランダム順に並べ替え、あとはキューどおりに再生」する方式（ExoPlayer のシャッフルモードは使わないため、キュー表示順＝再生順）
- **YouTube 検索・ストリーミング**: 3 つの検索モード（**通常** / **アーティスト名**（チャンネルで絞り込み）/ **Presenting**（YouTube Music の厳選「Presenting ○○」プレイリスト検索・取り込み））
- **ダウンロード**: 高音質オーディオを **8 接続並列レンジダウンロード**で保存（暗号化ファイルとして端末内に保管）。設定の「**ダウンロード音源の管理**」で一覧・全選択・選択削除、ライブラリの長押しメニューからも削除可能
- **プレイリスト**: 端末内プレイリストに加え、YouTube のプレイリスト URL（通常／ミックス／Presenting など RDCLAK 系を含む）の取り込み、取り込んだプレイリストの **「YouTubeから更新」**（再取得して増えた曲のみ追記）
- **FOR YOU（おすすめ）**: 端末内の再生履歴・ライブラリをシードにした 2 層レコメンド。My Mix / この曲のラジオ / まだ知らない曲 / YTMusicからのおすすめ / ジャンルタグを選んで生成し、結果は明示操作でプレイリスト保存できます
- **YouTube ログイン / アカウント連携**: ログイン画面は WebView ログインに加え、Cookie の貼り付け（生の Cookie ヘッダー / Cookie-Editor・EditThisCookie の JSON / Netscape cookies.txt）に対応。`__Secure-3PAPISID` を優先した SAPISIDHASH、`X-Goog-AuthUser`、ブランドアカウントの `X-Goog-PageId` を送信します。保存後に YouTube Music アカウントを確認してアカウント名 / @ハンドル / メールを表示し、無効・期限切れの Cookie は警告します。FOR YOU 画面の「YT MUSIC アカウント」カードから、高く評価した曲（Liked Music）やアカウントのミックスを既存のストリーミング経路でキュー再生できます
- **曲版の自動解決**: プレイリスト取り込み時に、MV 動画版の行を YouTube Music の**曲（公式音源）版**へ自動差し替え（アルバムアート・正確なタイトル/時間）。照合できない曲は元のまま
- **歌詞**: 自動取得、現在行が画面中央で追従する**自動スクロール**、文字サイズ設定（小/中/大）
- **音質処理**: 圧縮ストリーミング向け DAU 音声補完（ONNX Runtime / Qualcomm QNN）、ストリーミング DSP / EQ
- **SIGNAL DECK**: トラックのサンプルレート／ビット深度／ビットレート表示と、出力レートとの比較による経路判定（PASSTHROUGH CANDIDATE / RESAMPLED / PROCESSED）。OUTPUT 行には実際の出力先（USB DAC 名 / スピーカー）と経路（SYSTEM MIXER）を表示
- **DSF / DFF / DSDIFF**: ネイティブ DSD / DoP ではなく FFmpeg で **176.4 kHz PCM に変換して**再生
- `dac-probe` — USB DAC の Android Mixer Attributes を調べる独立した診断アプリ

## アーキテクチャ

```
skip-ussbap/                     SwiftUI ソースとトランスパイル成果物
  Sources/USSBAPKit/             UI・モデル・PlayerModel の Swift ソース
  outputs/ussbapkit/skipstone/   skipstone が生成した USSBAPKit (Kotlin) モジュール
  outputs/runtime/patches 相当    SkipUI ランタイムへのパッチ済みファイル（Image.kt ほか）
app/                             Android ホスト
  USSBAPPlayerBridge.kt          PlayerBridge 実装（再生・ライブラリ・検索・DL・歌詞を接続）
  AudioPlaybackService.kt        Media3 再生サービス（ストリーミング解決、DSD 変換、DSP チェーン）
  SecureDownloadManager.kt       暗号化ダウンロード（並列レンジ DL、管理 API）
  LyricsFetcher.kt               歌詞取得
  dac-probe/                     Mixer Attributes 診断アプリ
```

- UI 変更は `skip-ussbap/Sources/USSBAPKit` の Swift を編集し、Skip で再トランスパイルして `USSBAPKit` を mavenLocal に公開 → アプリをビルドします。
- SkipUI ランタイムには動作パッチを適用しています（SF Symbol → Material アイコンのマップ、`ScrollView`/`LazyVStack` の scrollTo anchor 対応など）。パッチ済みファイルは `skip-ussbap/outputs/` に同梱しています。
- 旧実装（DIRECT USB / USB Audio HAL / DSD ネイティブ出力 / USB 音量）のコードは削除済みです。`UsbAudioDetect` による検出と、出力情報の表示のみが残っています。

## 必要環境

- Android 14（API 34）以降の端末。`minSdk` 34 / `targetSdk` 35 / `compileSdk` 36。
- ビルド環境: JDK 17、Android SDK（36）、Kotlin / Compose。
- UI をソースから再トランスパイルする場合: [Skip](https://skip.tools)（skip.tools / skip-lib / skip-ui / skip-foundation / skip-model）の環境。UI の変更が不要であれば、同梱のトランスパイル済み `USSBAPKit` をそのまま mavenLocal に公開してビルドできます（下記参照）。

## ビルド

UI モジュールを mavenLocal に公開してからアプリをビルドします。

```bash
# 1) トランスパイル済み UI モジュールを mavenLocal に公開
cd skip-ussbap/outputs/ussbapkit/skipstone
gradle :USSBAPKit:publishToMavenLocal
# ※ SkipUI ランタイム（SkipLib / SkipModel / SkipFoundation / SkipUI / SkipUnit）
#   をプロジェクト依存として参照するため、Skip 環境で生成・配置しておく必要があります。
#   Swift ソースから再生成する場合は skip-ussbap/run-skipstone.sh を参照してください。

# 2) アプリをビルド
cd ../..
./gradlew :app:assembleDebug      # デバッグ版 (com.jin.bitperfect.debug)
./gradlew :app:assembleRelease    # リリース版 (com.jin.bitperfect)
```

リリース署名は `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`）が存在する場合に使用します。

Mixer Attributes の検査用アプリは別モジュールです。

```bash
./gradlew :dac-probe:assembleDebug
```

## ダウンロード音源の保存形式

YouTube からダウンロードした音源は `files/protected_media/` 配下に暗号化ファイル（`.slm`）として保存され、再生時に `ProtectedMediaDataSource` 経由で復号されます。削除はアプリ内（長押しメニューまたは管理画面）から行ってください。

## 使用ライブラリとライセンス

USSBAP 本体は **GNU General Public License v3.0 (GPL-3.0)** で公開します。ソースコードは [GitHub](https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP) にあります。ライセンス全文は `LICENSE`、第三者ソフトウェアの一覧と著作権表示は `THIRD_PARTY_NOTICES.md`、各ライセンス全文は `licenses/` にあります。アプリ内では **設定 → ライセンス / NOTICE** からも確認できます。

プロジェクトには AndroidX / Media3、NewPipe Extractor、OkHttp、FFmpegKit Maintained、yt-dlp Android、ONNX Runtime、Chaquopy、Skip（skip.tools）、Decent USB Audio（ dac-probe / 履歴コード）などを使用しています。各ライブラリのライセンスと配布条件に従ってください。

APK やソース一式を配布する前に、`app/src/main/res/values/strings.xml` の `app_source_url`、`THIRD_PARTY_NOTICES.md`、`NOTICE` に書かれた GitHub のプレースホルダーURLを実際のリポジトリURLへ置き換えてください。
