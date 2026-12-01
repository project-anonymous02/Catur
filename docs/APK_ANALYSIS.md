# APK Analysis — Catur.apk

Analysis date: 2026-12-01. The original APK was **never modified, repackaged, or re-signed**.

## 1. Input integrity

| Property | Value |
|---|---|
| Path | `/sdcard/Download/Catur/Catur.apk` |
| Size | 156,437,955 bytes |
| SHA-256 | `4e9400fe3c8309a8e8d29fe3e6988ccac761f1f53dd41984fda4e72cbc436db2` |
| Host architecture during analysis | `aarch64` (Android 12 kernel 5.10) |
| DEX version | `dex\n039\0` (8 DEX files) |

The APK is preserved in place; only read operations (`unzip -l`, `unzip -p`, extraction to `/tmp/opencode/catur_probe`) were performed. No copy of the APK will be committed to the Catur repository.

## 2. Tooling and method

JADX, APKTool, aapt/aapt2, Gradle, Kotlin compiler and Android NDK are **not installed** on the analysis host. Static analysis was therefore performed with purpose-built Python parsers written for this task:

- `analysis/manifest/AndroidManifest.decoded.xml` — produced by a dependency-free AXML binary-XML decoder (string pool, resource map, namespaces, typed attributes).
- `analysis/decompiled/dex_focused_inventory.txt` — class/method inventory from the DEX index sections (8 DEX files, 439,316 strings, 131,716 types, 501,849 method refs, 90,467 class defs).
- `analysis/decompiled/dex_string_evidence.txt` — filtered string constants for FEN/PGN/UCI/share/engine terms.

**Limitation:** no full Dalvik bytecode decompilation (method bodies) was available, so findings below are based on manifest, class/method signatures, string constants, resource names and asset contents. Where a method body would be needed for certainty, this document says so explicitly. JADX-style output was not fabricated.

## 3. Application identity

| Field | Value (from decoded manifest) |
|---|---|
| package | `com.chess` |
| versionName | `4.10.31-googleplay` |
| versionCode | `280140` |
| minSdk / targetSdk / compileSdk | 28 / 36 / 36 |
| Application class | `com.chess.MainApplication` |
| Split requirements | `requiredSplitTypes="base__abi,base__density"` |

The app is the Chess.com Android client: React Native brownfield modules (`assets/clubs/*.chunk.bundle`, `chesscom_ds-react-native`), Jetpack Compose resources, Firebase/Intercom/Amazon/Prebid ads integrations, and a large native chess engine subsystem (`com.chess.compengine`, `com.chess.chessboard`, `com.chess.rules.chess`).

## 4. Components (verified from decoded manifest)

| Component | Count | Notes |
|---|---|---|
| Activities | 182 | Launcher: `com.chess.splash.SplashActivity`; main: `com.chess.home.HomeActivity`. 4 exported app activities. |
| Services | 23 | `com.chess.live.service.LiveChessService` (not exported); only system-bound services exported (`BIND_JOB_SERVICE`, `BIND_REMOTEVIEWS`, Google revocation). |
| Receivers | 26 | Widgets, boot/FCM/SMS verification; exported ones are widgets or permission-protected. |
| Providers | 12 | **All `android:exported="false"`**; authorities under `com.chess*` (FileProvider, Startup, WebView, Intercom, Firebase, ads, Picasso, Compose resources). |
| Permissions | 34 | INTERNET, ACCESS_NETWORK_STATE, foreground service, billing, ads ID, biometric, Bluetooth/location (deprecated caps), READ/WRITE_EXTERNAL_STORAGE (maxSdk 28). |

Deep links: HTTPS schemes with hosts `www.chess.com`, `link.chess.com`, `links.chess.com`, `cct.com.chess`, `chesscom.onelink.me`, `tracking.chess.com`; also `market`, `fbconnect`, `sms`. These are **inbound navigation** links, not position-export endpoints.

`<queries>` declares the app's own outbound `ACTION_SEND` (image/*) and `VIEW` (https) intents. No exported activity declares `ACTION_SEND` for text. The app cannot be assumed to expose a position to another app through an intent filter.

## 5. Native code and ABI

- **No `.so` entries exist in this APK.** All 8 DEX files are pure Java/Kotlin.
- The manifest declares ABI/density splits (`base__abi`), so native libraries (if any at runtime) live in separate split APKs that were **not supplied**. Their ELF architecture, symbols and engine binary cannot be inspected from the given artifact.
- `assets/cee_version.json` declares `libcee: 1.212.69` and `uci: 1.130.373` — evidence of a versioned internal chess engine/uci component, but its binary is not present in this APK.
- `assets/*.bin` (14 files: `beginner`, `balanced`, `aggressive`, `classical`, `fischer`, `nakamura`, `gambit`, ... ) begin with `00 00 00 00 00 00 00 00 40 50 47 40 0a 31 2e 30`; they are binary opening/bot data, not ELF and not Stockfish NNUE files (no Stockfish magic/signature).

**Consequence for Catur:** the target app's engine cannot be reused or extracted from the supplied file, and no native ABI of the target can be verified. Catur must ship its own engine and document the split-APK limitation.

## 6. Assets and UI technology

- 940 asset entries; 7,227 resource entries; 205 META-INF entries (third-party licenses).
- Compose preview manifest lists 27 chess UI previews (game-over, coach nudge, etc.), confirming Compose UI.
- React Native bundles under `assets/clubs/` are bytecode-compiled (Hermes-style magic `30 1f bc 03 ...`), not plain readable JS; they were not decompiled.
- Accessibility-related resource `res/layout/page_chessboard_with_accessibility_announcer.xml` exists — an accessibility content-description surface may present board state to screen readers, but **no runtime verification** was possible here (see POSITION_ACQUISITION.md).

## 7. Chess domain classes (evidence)

- `com/chess/chessboard/fen/FenParser`, `FenPiece`, `StandardCastlingInfoFenParser`, `FenParser$Chess960Detection`
- `com/chess/rules/chess/FenParser`, `FenParser$FenParserException`
- `com/chess/chessboard/variants/standard/bitboard/FenUtilsKt` (FEN ↔ bitboard)
- `com/chess/chessboard/variants/{standard,custom,chess960,solo}` position models with `fen` properties
- `com/chess/chessboard/pgn/PgnEncoder` (+ clock encoding exception)
- `com/chess/entities/FenKt`, `com/chess/net/model/Fen`
- `com/chess/compengine/binary/StatelessBinaryEngine`, `compengine/v2/PgnFenValidatorImpl`, `compengine/v2/CeeFenValidationFailed`
- `com/chess/analysis/enginelocal/PositionAnalysis`, `analysis/enginelocal/quick/QuickAnalysisImpl`
- Twirp/proto models with `fen`/`pgn` fields: `chesscom/game_gateway/v2/ChessGame.getInitial_fen`, `chesscom/explanation_engine/v1/GetPgnResponse.getPgn`, `chesscom/home/v1/Game.getFen`, `chesscom/puzzles/v2/DailyPuzzle.getPgn`, etc.

The app clearly **possesses** FEN/PGN in multiple internal layers, but possession inside another app's process is not an external API.

## 8. Integrity and scope statement

This analysis intentionally publishes only: hashes, manifest metadata, class/method/string inventories and short asset metadata. It does **not** publish the APK, full DEX bytecode, user data, credentials, signing keys, or personal information. Decompiled artifacts committed are focused textual inventories, not a wholesale decompilation dump.
