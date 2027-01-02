# USSBAP for Android

端末内の音源と YouTube / YouTube Music をひとつのライブラリと再生キューで扱える、Android 向けの音楽プレーヤーです。同期歌詞、AI DAU、対応 USB DAC でのビットパーフェクト出力を利用できます。

**[最新版の署名付き APK を入手](https://github.com/keshigomu-sawaniwan-kyoudoryouri/USSBAP/releases/latest)** · [iPhone・iPad 版](https://github.com/keshigomu-sawaniwan-kyoudoryouri/iOS-USSBAP)

[☕ Ko-fiで開発を応援](https://ko-fi.com/ussbapsupport) · [XでUSSBAPを紹介する](https://twitter.com/intent/tweet?text=USSBAP%E3%81%A7%E9%9F%B3%E6%A5%BD%E3%82%92%E8%81%B4%E3%81%84%E3%81%A6%E3%81%84%E3%81%BE%E3%81%99%E3%80%82%E7%AB%AF%E6%9C%AB%E5%86%85%E3%81%AE%E6%9B%B2%E3%81%A8YouTube%20Music%E3%82%92%E3%81%B2%E3%81%A8%E3%81%A4%E3%81%AE%E3%82%AD%E3%83%A5%E3%83%BC%E3%81%A7%E5%86%8D%E7%94%9F%E3%81%A7%E3%81%8D%E3%82%8BAndroid%E3%83%97%E3%83%AC%E3%83%BC%E3%83%A4%E3%83%BC%E3%81%A7%E3%81%99%E3%80%82&url=https%3A%2F%2Fgithub.com%2Fkeshigomu-sawaniwan-kyoudoryouri%2FUSSBAP%2Freleases%2Flatest)

## はじめる

v1.8.13 以降は Android 10 以降の arm64 端末向けです。v1.8.12 までのAPKは Android 14 以降向けです。GitHub Releases の Assets から `app-release.apk` をダウンロードしてインストールします。

- **端末の曲を聴く** — アプリで音楽フォルダを選択し、ライブラリから曲・アルバム・アーティストを開きます。FLAC、WAV、ALAC、MP3 などに対応します。
- **YouTube Music を探す** — 検索タブの「YouTube」からホームフィードや検索を開きます。検索結果は曲・アルバム・プレイリスト・動画で絞り込めます。アカウントのホームや高く評価した音楽を開くにはログインが必要です。
- **再生を管理する** — プレーヤーでキューと同期歌詞を開けます。キューと再生位置は起動時に停止状態で復元します。スリープタイマーと、キュー末尾で関連曲を再生する設定もあります。

## 主な機能

| 機能 | できること |
| --- | --- |
| ホーム・検索 | YouTube Music のホームを区分ごとに横スワイプ。区分の固定・非表示、「すべて見る」、アルバムやプレイリストの曲一覧に対応 |
| キュー・歌詞 | 次に再生、末尾へ追加、並べ替え、削除の取り消し。同期歌詞の行からシークし、手でスクロールしたあとに現在行へ復帰 |
| ライブラリ・プレイリスト | アルバムの続きから再生、スマートプレイリスト、複数曲のコピー・移動・削除、Android ホーム画面へのプレイリスト追加 |
| おすすめ・ダウンロード | FOR YOU のミックス、YouTube プレイリストの取り込みと更新、ダウンロードの進捗・容量・再試行 |
| バックアップ | 「設定 → バックアップ」で設定とプレイリストを JSON に保存。復元時は設定を適用し、重複しないプレイリストを追加。音源ファイルとログイン情報は含みません |

## 音質と出力

- **AI DAU・EQ** — 対応する圧縮音源の高域補正と EQ を再生設定から調整できます。AI DAU の動作中は、推論時間の平均と完了回数が表示されます。
- **USB ビットパーフェクト** — 「再生設定 → OUTPUT → USB DACを直接制御（排他）」でDACごとに設定できます。対応するステレオのFLAC・WAV・ALACでは、音源のサンプルレートと整数PCMを維持してDACに直接送信します。形式が合わない場合や転送が中断した場合は、標準出力に切り替えて理由を表示します。
- **ローカル音源優先** — プレイリストのYouTube曲に対応する端末内の音源があれば優先します。再生設定で切り替えられます。
- **ギャップレス優先** — 標準出力で対応するローカル曲が続くときに、次の曲を先読みします。USB ビットパーフェクトおよび ALAC・DSD の専用再生経路は対象外です。DSD は PCM に変換して再生します。

### USB接続時の許可と対応の確認

DACを接続して直接出力をオンにすると、AndroidのUSBアクセス許可ダイアログが開きます。許可したあとで曲を選び直してください。アプリがDACのUSBオーディオインターフェースを占有し、等時転送でPCMを送ります。転送中は「USB DIRECT · BIT-PERFECT」を表示します。「USB DIRECTでDACの音量だけを使う」がオンの間は、音量をDAC側で調整します。オフにするとAndroidのメディア音量に応じてPCMを減衰し、減衰中はソフトウェア音量を使っていることを表示します。

- [Android Developers: USB Hostのアクセス許可](https://developer.android.com/develop/connectivity/usb/host)

## アーキテクチャ

UI は SwiftUI で記述し、Skip で Jetpack Compose / Kotlin に変換します。Android の再生、ライブラリ、ダウンロードなどは Kotlin 側のブリッジが担当します。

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
- SIGNAL DECKにアプリの出力経路と再生中のサンプルレートを表示します。

## 必要環境

- Android 10（API 29）以降の端末。`minSdk` 29 / `targetSdk` 35 / `compileSdk` 36。
- ビルド環境: JDK 17、Android SDK（35・36）、NDK 26.1.10909125、CMake 3.22.1、Kotlin / Compose。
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

プロジェクトには AndroidX / Media3、NewPipe Extractor、OkHttp、FFmpegKit Maintained、yt-dlp Android、ONNX Runtime、Chaquopy、Skip（skip.tools）、Decent USB Audio（USB直接出力）などを使用しています。各ライブラリのライセンスと配布条件に従ってください。

APK やソース一式を配布する前に、`app/src/main/res/values/strings.xml` の `app_source_url`、`THIRD_PARTY_NOTICES.md`、`NOTICE` に書かれた GitHub のプレースホルダーURLを実際のリポジトリURLへ置き換えてください。
