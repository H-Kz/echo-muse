# echo-muse

[English README](README.en.md)

Echo Show 5 を、Alexa の代わりに **Muse（Meta のパーソナルエージェント）が住む画面**にしちゃうアプリだよ。

![ダッシュボードのイメージ](docs/dashboard.svg)

「Hey Muse」と話しかけると、そのまま声でお話しできるよ。話した内容と Muse の返事は、画面に字幕で出てくるの。

待機中は、時計・天気・予定が見えるダッシュボード画面になるよ。壁紙は Muse がその日の天気や季節に合わせて生成したイラストで、キャラクターは右側、時計などは左側に置いてあるの。

## まずはこの一行をコピーしてね

真似してみたい人は、Muse にこの一行を送るだけで大丈夫だよ。あとは全部 Muse が動かしてくれるの。

```text
https://github.com/H-Kz/echo-muse のREADMEとdocs/muse-prompts.mdを読んで、Echo Show 5にecho-museを入れて、カレンダー同期と壁紙生成の定期実行まで全部セットアップして。途中で私の作業や承認が必要なところだけ教えて。
```

PCとのUSB接続や端末側の操作、各種の承認・接続（カレンダー連携など）は、どうしても本人の作業が要るよ。それ以外の手順の確認やDashboardの設定、定期実行の登録は、Muse が進めてくれるの。

このフォークでやったことは、大きく3つあるよ。

- **待機画面を HTML にした** — アプリを作り直さなくても、Muse が画面の中身（時計・天気・予定・壁紙）を自由に書き換えられるよ
- **会話中も壁紙が残る** — 左側に字幕、右側は壁紙のまま。話しかけた瞬間に画面が全部切り替わっちゃわないの
- **Muse が裏側で世話をする** — 壁紙の生成、予定の自動同期（1時間ごと）、画面の直接更新を Muse 側の定期実行で回してるよ

つまり、アプリ側は「声と画面の土台」、Muse 側は「中身を毎日更新する係」っていう分担なの。詳しい仕組みは下の方に書いてあるよ。

なお、これは非公式の個人プロジェクトだよ。Meta や Amazon の公式製品じゃないの。端末の改造手順はここには書かないね。

## 技術概要

Amazon Echo Show 5（第2世代 / `C76N8S` / コードネーム `cronos`、LineageOS 18.1）上で Meta の [muse-gadget-sdk](https://github.com/facebookincubator/muse-gadget-sdk) プロトコルおよび「Hey Muse」ウェイクワードエンジンをネイティブ動作させ、Alexa のようにハンズフリー音声対話とリアルタイム字幕・公式アバター表示を行う Android スマートディスプレイ実装なの。

## 構成

| パス | 役割 |
| --- | --- |
| `native/wakeword/muse_wakeword_jni.c` | `muse-gadget-sdk` の ExecuTorch + ESP-NN + TFLite Microfrontend 製「Hey Muse」推論器（`hey_muse.pte` 内蔵）と 24kHz→16kHz リサンプラーを Android から呼び出す JNI ブリッジ |
| `scripts/build_wakeword.py` | SHA-256 検証済みの ESP Component Registry アーカイブを取得し、Android NDK で `armeabi-v7a` 向け `libmuse_wakeword.so` をビルドするスクリプト |
| `native/opus/muse_opus_jni.c` / `scripts/build_opus.py` | Xiph 公式 `libopus 1.5.2`（SHA-256 検証済み）を Android NDK で `armeabi-v7a` 向け `libmuse_opus.so` としてビルドし、48kHz モノラル 20ms の Opus エンコード／デコードを提供する JNI ブリッジ |
| `app/src/main/java/jp/nuits/echomuse/protocol/` | BLE Community Pairing v5（`p256-hkdf-sha256-aes-gcm-v1`）、`Noise_XX_25519_AESGCM_SHA256` 多重化トランスポート、Muse Device API（VM 選択・起床・3時間ごとのトークンローテーション）、24kHz PCM16LE リアルタイム音声通話、公式アバター同期（`AvatarSync`：`/api/gadget/identity` からの静止画・状態別 MP4 動画取得・キャッシュ） |
| `app/src/main/java/jp/nuits/echomuse/rtc/` | リアルタイム動画通話（Thrift Compact JOIN、自己署名 P-256 DTLS ID、ICE-lite STUN UDP/TCP レース、RFC 3711 SRTP/SRTCP、RTP H.264 FU-A/STAP-A 再構成、Opus 双方向音声） |
| `app/src/main/java/jp/nuits/echomuse/video/` | MediaTek ハードウェア H.264 デコーダー（`MediaCodec` / `OMX.MTK.VIDEO.DECODER.AVC`）を `TextureView` `Surface` へゼロコピー描画するデコーダー |
| `app/src/main/java/jp/nuits/echomuse/ble/` | Android `BluetoothLeAdvertiser` / `BluetoothGattServer` による `MuseGadgetXXXXXX` BLE ペアリング周辺機器実装 |
| `app/src/main/java/jp/nuits/echomuse/audio/` | 24kHz モノラル `AudioRecord` / `AudioTrack` 入出力、24kHz PCM 合成チャイム（検知・接続完了・終了）、本体上部マイク遮断ボタン検知 |
| `app/src/main/java/jp/nuits/echomuse/service/` | 常駐 ForegroundService（`EchoMuseService`）と ADB 制御用 `AdminCommandReceiver`（`android.permission.DUMP` 保護） |
| `app/src/main/java/jp/nuits/echomuse/ui/` | Echo Show 5 の 960×480 横長タッチ画面向け UI（四辺外周シグナルフレーム＋左右2カラム構成、焼き付き防止モーション、夜間減光モード） |
| `scripts/set-sdk-token.ps1` | PC から ADB 経由で SDK トークン（`mgst_...`）の登録と BLE ペアリング受付開始を行う補助スクリプト |
| `scripts/gpio-privacy-button.kl` | 本体上部マイクミュートボタン（`gpio-privacy-button` / `key 116`）が `Generic.kl` で `POWER`（画面消灯・ロック）に割り当てられるのを防ぎ、`WAKEUP` に分離するためのキーレイアウト定義（`/system/usr/keylayout/gpio-privacy-button.kl`） |

## ビルドとテスト

`armeabi-v7a` 向けのネイティブライブラリと公式プロトコル適合テストベクターはリポジトリーに同梱されているため、クローン直後に単体テストと APK ビルドを実行できるよ。

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

ネイティブライブラリ（`libmuse_wakeword.so` / `libmuse_opus.so`）をソースから再ビルドする場合は、Android NDK を導入したうえで `muse-gadget-sdk` を `.cache/muse-gadget-sdk` に取得してビルドスクリプトを実行してね（`ANDROID_NDK_HOME` / `ANDROID_SDK_ROOT` または標準の Android SDK パスを自動検出してくれるよ）。

```powershell
mise run verify-interop
python scripts/build_wakeword.py
python scripts/build_opus.py
```

## 初回セットアップ（Muse アプリとのペアリング）

1. [gadgets.muse.ai/settings/sdk-tokens](https://gadgets.muse.ai/settings/sdk-tokens) で SDK トークン（`mgst_...`、48文字）を発行してね。
2. Echo Show 5 を USB（または同一 LAN のワイヤレス ADB）で接続し、以下を実行してトークン登録と BLE ペアリング受付（10分間）を開始してね（本体画面から直接入力することもできるよ）。

```powershell
pwsh scripts/set-sdk-token.ps1 mgst_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx -OpenPairing
```

3. スマートフォンの **Muse** アプリを開き、**Settings > Devices > Developer mode** で **Allow community devices** を有効にしてね。
4. **Settings > Devices > ＋ (Add Device)** から、Echo Show 5 の画面に表示されている **`MuseGadgetXXXXXX`** を選択し、案内される現在の Wi-Fi 接続を選んで完了だよ。

ペアリングが終わると待機時計画面に移って、**「Hey Muse」** と話しかけるか画面の **「タップして話す」** を押すだけでリアルタイム音声対話が始まるよ。

## 電波法・運用上の注意

- LineageOS 導入時に `/system/vendor/build.prop` へ `ro.boot.wificountrycode=JP` を設定し、`Wifi Country Code = JP` で動作させてるよ。
- 5GHz 帯の屋外・親機制限を避けるため、端末の Wi-Fi テザリング（SoftAP）機能は使わないでね。

## このフォークでの変更と Muse 側の運用

このフォークでは、待機画面を外部 HTML のダッシュボードに置き換えてるよ。APK を再ビルドしなくても、Muse（パーソナルエージェント）側から画面の中身を自由に更新できるようにするためなの。

### コンポーネント図

Muse 側、外部サービス、端末内の各コンポーネントと、その間の流れはこんな感じだよ。更新の向きは Muse → 端末の一方向で、端末が外部の HTML を取得しに行くことはないの。

```mermaid
flowchart TB
    subgraph Muse["Muse 側"]
        Agent["Muse（対話・手動更新）"]
        CalSync["スケジュール実行<br/>カレンダー同期（毎時）"]
        WallGen["スケジュール実行<br/>壁紙生成（毎朝）"]
        Gallery["壁紙ギャラリー<br/>（生成画像の集約・閲覧用）"]
    end

    subgraph External["外部サービス"]
        Calendar["カレンダー<br/>（予定の取得元）"]
        WeatherAPI["天気 API<br/>（Open-Meteo）"]
        ImageGen["画像生成"]
    end

    subgraph Device["Echo Show 5（端末内）"]
        App["端末アプリ<br/>（音声会話・ペアリング・<br/>デバイスコマンド受付）"]
        HTML["Dashboard HTML<br/>dashboard/index.html<br/>（予定・壁紙を埋め込み済み）"]
        WebView["WebView シェル<br/>（待機画面の表示）"]
        Avatar["アバター・ボタン<br/>（アプリ側 UI）"]
    end

    CalSync -->|"予定を取得"| Calendar
    WallGen -->|"今日・昨日の天気を確認"| WeatherAPI
    WallGen -->|"イラスト生成"| ImageGen
    WallGen -->|"日付ごとに保存"| Gallery

    Agent -->|"dashboard.html.get / update"| App
    CalSync -->|"dashboard.html.get / update"| App
    WallGen -->|"dashboard.html.get / update"| App

    App -->|"所有者チェック・検証・<br/>原子的に置き換え"| HTML
    App -->|"再読み込みを通知"| WebView
    HTML -->|"表示"| WebView
    WebView -->|"天気を直接取得"| WeatherAPI
    App -->|"字幕コールバック<br/>window.onEchoCaption"| HTML
    Avatar -.->|"左下に重ねて表示"| WebView
```

### アプリ側の変更

- 待機画面は WebView シェルになり、`/sdcard/echo-muse/dashboard/index.html` を表示します。ファイルが更新されると自動で再読み込みしてくれるよ
- ペアリング済みデバイスコマンド `dashboard.html.get` / `dashboard.html.update` で、Muse がデバイス内の HTML を直接読み取り・置換できるよ（adb push 不要）
- 会話中もダッシュボード（壁紙）が残り、左半分に字幕を表示するよ。アプリは `window.onEchoCaption({userText, museText, speaking, active, status})` を呼び、HTML が未定義の場合は標準の字幕パネルを表示するの
- ダッシュボードのテンプレートは `dashboard/index.html` にあるよ（時計・天気・予定・壁紙）。実際の予定や壁紙 URL は含んでないの。APK に同梱する初期ページ（`app/src/main/assets/dashboard/index.html`）も同じ内容だよ
- 左下のアバターとボタンは、画面の下から約 29vh に重なるよ。テンプレートは CSS 変数 `--safe-top` / `--safe-right` / `--safe-bottom` / `--safe-left` で Safe Area を定義して、ウィジェットと標準の字幕パネルをその内側に収めてるの
- アプリを更新しても、デバイス内の `index.html` は上書きしないよ。テンプレートの変更を使うには、`dashboard.html.update` などで反映してね
- テンプレートの壁紙は、同じフォルダーの `config.js` に `window.DASH_CONFIG = { wallpaperUrl: "..." };` があればその画像、なければ `wallpaper.webp` を使います。どちらも `.gitignore` の対象だよ
- 照度センサーで部屋の暗さを判定し、夜間モードを自動で切り替えるよ（10 ルクス以下が 10 秒続くと夜間、30 ルクス以上が 3 秒続くと通常）。月のボタンで手動にした設定は、次に部屋の明るさが変わるまで優先されるの。夜間はボタンとアバターも暗くし、縁取りは明滅しない一定の暗い光にするよ。色は約 3 秒かけて変わるの。アバターは Muse の黒背景版を優先して受け取って、丸の背景も素材に合わせるよ（黒背景版がなければ白背景版）。待機・会話・設定などの画面は約 0.6 秒のフェードで切り替わるの。画面の明るさは、Android の自動調光がオンなら Android に任せ、オフのときだけアプリが会話中も含めて下げるよ
- 文字は、アプリに同梱した Noto Sans JP で表示するよ（オフラインでも同じ表示）。HTML からは `file:///android_asset/dashboard/fonts/NotoSansJP.ttf` を `@font-face` で読み込むの

### Muse 側でやっていること

真似したい人向けに、Muse へ渡す指示文の例を [docs/muse-prompts.md](docs/muse-prompts.md) にまとめたよ。

- **壁紙の画像生成**: その日の天気・季節に合わせたキャラクターイラストを Muse が生成して、ダッシュボードの壁紙として反映するよ。画像は960×480に縮小してダッシュボードHTMLへ直接埋め込むから、公開リンクは作らないの。生成画像そのものはリポジトリーに含めないよ
  - 構図の決まり（これを見た Muse が再現できるようにね）:
    - 横長 2:1（例: 1920×960）。画面は 960×480
    - **キャラクターは右半分に大きく描く**。左半分は時計・天気・予定のウィジェットと、会話中の字幕が重なるため、暗めで要素の少ない余白にする
    - キャラクターが左半分にはみ出さないようにしてね。左下（下から約 29vh）はアバターアイコンとボタンが重なるよ
    - その日の天気・季節・時間帯を背景と服装・小物で表現する（例: 雨なら傘、雪なら防寒着）
    - 画像内に文字・ロゴ・透かしは入れないでね
- **予定の自動同期（定期実行）**: Muse の定期実行が1時間ごとにカレンダーを確認して、今日・明日の予定が変わったときだけダッシュボード HTML の埋め込み予定を更新するよ。実際の予定はリポジトリーに含めないの
- **ダッシュボードの直接更新**: レイアウトやフォントの調整は、Muse が `dashboard.html.get` で現在の HTML を読んで、書き換えて `dashboard.html.update` で反映するよ
  - 更新のたびに `dashboard.html.get` で最新版を読んでから編集してね。手元の古い HTML をもとにすると、ほかの変更を消しちゃうよ
  - `dashboard.html.get` が返す `sha256` を `dashboard.html.update` の `expected_sha256` に渡すと、読んだあとに HTML が変わっていた場合は `conflict` で失敗して、上書きを防げるよ
  - 画面の下 29vh は空けておいてね。テンプレートを使わない HTML でも、ウィジェットを囲む要素の下余白を 29vh 以上にするの
- **メモ表示**: `display.card` で待機画面に短いメモをピン留めできるよ

天気はダッシュボード HTML が Open-Meteo から直接取得するよ（地点は東京23区に固定）。カレンダー URL やトークンなどの秘密情報は、デバイス内と Muse 側だけに置いて、リポジトリーには含めないの。

### 既知の問題：壁紙の送信が失敗することがあるよ

壁紙は分割送信コマンド（`dashboard.wallpaper.begin` / `chunk` / `commit`）でデバイスへ送るんだけど、大きな元画像（約388KB・24チャンク級）をそのまま送ろうとすると、送信側（Muse）の出力上限や、base64を手でコピーするときの誤りで失敗しちゃうことがあるの。

実際に2026年12月23日の朝も、毎日の壁紙（キャラクターイラスト）は生成できたのに端末への送信で止まってしまって、画面が前日のままになっちゃったよ。

- 回避策：960×480・品質98程度（約147KB）に縮小してから送ると、成功しやすいよ
- 根本対策（今後の課題）：APK側にURLやファイルを直接取得するコマンドがあると、分割送信に頼らず安定して届けられると思うの

## ライセンス

本リポジトリーのコードは [MIT License](LICENSE) の下で公開されてるよ。同梱のネイティブライブラリおよびプロトコル適合テストベクターに含まれるサードパーティ製オープンソースソフトウェアの著作権表示・ライセンス条件については [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を見てね。
