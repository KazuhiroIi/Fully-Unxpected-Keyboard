# FUK PoC 実装メモ

`doc/FUK-dev/req-def.md` §6（PoC）の最小改修 4 項目の実装内容と、
ビルド結果を記す。方針は「最小改修」であり、既存機能（不透明度設定等）は
そのまま流用し、既定値とウィンドウ周りのみを変更している。

## 実装内容

### 1. ウィンドウ背景の透明化 + キー描画の半透明化（FR-2 / PoC-1）

- `srcs/juloo.keyboard2/Keyboard2.java`
  - `updateSoftInputWindowLayoutParams()` 内で IME ウィンドウの背景を
    `ColorDrawable(Color.TRANSPARENT)` に設定し、ナビゲーションバー色も
    透明にした。テーマに依存せずウィンドウ自体が描画しなくなるため、
    キーボードの背後のアプリ（Termux 等）が透けて見える。
- `srcs/juloo.keyboard2/Config.java` / `res/xml/settings.xml`
  - 既存の不透明度設定の既定値を変更:
    - `keyboard_opacity`（キーボード背景帯）: 100% → **30%**
    - `key_opacity`（キー描画）: 100% → **50%**
  - ラベル（`label_brightness`）は 100% のままで文字の視認性を確保。
  - 検証手順 4「透明度を段階的に変更し、可読性の閾値を観察する」は
    既存の設定スライダーで行える。
- 備考: 絵文字・クリップボードペインは PoC スコープ外のため不透明のまま。

### 2. onComputeInsets() による押し上げ防止（FR-3 / PoC-2）

- `srcs/juloo.keyboard2/Keyboard2.java` に `onComputeInsets()` を追加。
  - `contentTopInsets` / `visibleTopInsets` をウィンドウ全体の高さに設定。
    これはフレームワーク自身が fullscreen mode で「背後のウィンドウを
    リサイズしない」ために使うのと同じ仕組みであり、adjustResize /
    adjustPan のどちらのアプリもリサイズ・パンされない。
  - `visibleTopInsets` を書き換えるとタッチ可能領域が消えるため、
    `TOUCHABLE_INSETS_REGION` でキーボード領域（candidates 行の上端〜
    ウィンドウ下端）を明示的に設定し直している。キーボード以外の場所は
    背後のアプリがタッチを受け取る。

### 3. onEvaluateFullscreenMode() で false を返す（FR-4）

- 本フォークの土台（upstream commit 158a3577）で既に実装済み
  （`Keyboard2.onEvaluateFullscreenMode()` が常に `false`、
  `setExtractViewShown()` も常に `false`）。追加変更なし。

### 4. 横画面でのフル幅レイアウト（FR-1 / FR-6）

- 横画面かつ幅 600dp 以上の端末では既定で split layout（左右割り + 中央列）
  になりフル幅にならないため、既定値を変更:
  - `split_layout`: `wide` → **`never`**（`Config.get_split_layout()` と
    `res/xml/settings.xml`。設定で戻せる）
  - `horizontal_margin_landscape`（+ `_unfolded`）: 28dp → **0dp**
    （`Config.refresh()` と `res/xml/settings.xml`）
- キー幅は `Keyboard2View.onMeasure()` が画面幅から `keysWidth` 単位で
  等分するため、分割を無効化すれば既存配列が自動的にフル幅に伸びる。

## ビルド結果

```
.\gradlew.bat assembleDebug  →  BUILD SUCCESSFUL
build/outputs/apk/debug/Unexpected-Keyboard-debug.apk  (約 4.0 MB)
```

## 変更ファイル一覧

| ファイル | 変更 |
|---|---|
| `srcs/juloo.keyboard2/Keyboard2.java` | ウィンドウ背景・NavBar 透明化、`onComputeInsets()` 追加 |
| `srcs/juloo.keyboard2/Config.java` | `keyboard_opacity`/`key_opacity` 既定値、`split_layout` 既定値、横画面 horizontal_margin 既定値 |
| `res/xml/settings.xml` | 上記に対応する設定画面の既定値 |

## 実機検証時の注意（PoC-3 関連）

- 新規インストール（`.debug` suffix のため既存データと独立）前提。
  既存インストールに上書きした場合は保存済み prefs が優先されるため、
  設定から透明度・分割レイアウトを手動で合わせること。
- 端末表示カットアウト（ノッチ）のある横画面では、端のキーがカットアウト
  避けで数 px 届かない可能性がある（Android 10 の既定動作、今回は対応外）。

## 1 回目実機テストの結果と分析（2026-11-04）

- 結果: PoC-3 は合格。PoC-1（透過）・PoC-2（押し上げ防止）は「不成立」と判定された。
- ただし検証条件に不備があり、失敗の原因確定には至っていない:
  - 上書きインストールのため保存済み prefs が優先され、変更した既定値
    （透明度 30%/50%、横画面分割なし）が反映されていなかった可能性が高い。
    横画面スクリーンショットで split（左右割り）が表示されていることが証拠。
  - 判定に使用した画面（IME 自前のテスト画面）ではキーボードの裏に
    「透けて見える対象」がほぼ存在せず、PoC-1 は成功していても視認できない
    条件だった。
  - スクリーンショット上、キーボードより上の領域にアプリ画面が見えており、
    ウィンドウ背景の透明化自体は機能していた可能性が高い。
- 対応: コード変更なしで「アンインストール → 新規インストール」により既定値を
  反映させて再確認するステージ 1 を追加した。
  押し上げについては、IME 側の insets 未反映と Termux 自前フォールバック
  （下部隠れの自前検知 → margin 注入）の区別を dumpsys で行う。
- 切り分け結果に応じて、保険 fix の適用や OEM カスタム OS 向け実験ビルド等の
  対応を行う。

## ステージ 1 再検証結果（2026-11-12）: PoC-1 / PoC-2 合格

初回 PoC 実装コミットの APK を**アンインストール → 新規インストール**し、
コード変更なしで再テストした結果:

- **PoC-1（透過）: 合格**
  - 明るい背景（Chrome の白ページ）の上で、キーボード帯・キー越しに下の
    画面とテキストが透けて見える（帯 30% / キー 50% の既定値のまま）。
  - Termux を白背景（`~/.termux/colors.properties` で `background=#ffffff`）
    にした状態で、ターミナルのテキストがキー越しに読め、カーソル（緑ブロック）
    もキーボード帯越しに識別できる。
  - 初回に「不透明に見えた」原因は、上書きインストールによる prefs 残留
    （透明度 100%）だったと確定。
- **PoC-2（押し上げ防止）: 合格**
  - Termux 表示中にキーボードを出しても、ビューポートはリサイズ・パン
    されない。スクロールせずとも端末表示は全画面のまま。
  - 証拠: Termux の extra keys 行（ESC / HOME / END / PGUP / CTRL / ALT…）
    が画面最下端に留まり、**キーボードの裏に透けて見えている**
    （リサイズされていれば extra keys はキーボード上端まで押し上げられる）。
    Termux 自前のフォールバック（センタイ検知 → margin 注入）も発火していない。
- **PoC-3（実機安定性）: 合格**（1 回目テストで確認済み）

→ 透過・非リサイズともに成立し、PoC 3 項目すべて合格。

### 観察された留意点（フェーズ 2 以降への入力）

- Termux の extra keys 行は視認できるが FUK 側がタッチを捕捉するため
  **操作はできない**（IME の仕様どおり）。実用では Termux 側の extra keys を
  無効化するか、FUK 配列側で同等キー（HOME/END/PGUP 等）をカバーする。
- 低解像度ディスプレイでも白背景上のテキストはキー越しに十分読める。黒背景同士では
  判別しにくいというだけだった初回の見え方と一致する。

### 次の一手（ステージ 2）

動作確認済みの現状に影響しない保険 fix を適用した修正版をビルドし、
最終判定（PoC-1 合格ラインの確認）と透明度スイープ（可読性閾値の観察）を
行う。

- 保険 fix 1: IME ウィンドウの pixel format を `PixelFormat.TRANSLUCENT` に
  明示設定、`FLAG_DIM_BEHIND` 解除・`dimAmount=0`（OEM のウィンドウ改変に
  対する透過の保証）
- 保険 fix 2: `onWindowShown()` でウィンドウパラメータ再適用と insets 再計算
  を強制（初回表示時に decor の高さが 0 で通常 insets にフォールバックする
  レースへの保険）
