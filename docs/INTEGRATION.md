# Integration Capability Matrix

Statuses: VERIFIED (observed in this environment), PARTIAL (code and unit tests pass; runtime on Android not verified), BLOCKED (no legitimate interface available), NOT IMPLEMENTED (no code exists).

## Target

The integration target is the **installed Android application** `com.chess`. Catur contains no website, WebView, DOM, browser-extension or website-API integration.

| Capability | Status | Evidence |
|---|---|---|
| APK analysis | VERIFIED | `docs/APK_ANALYSIS.md`; original SHA-256 `4e9400fe…` unchanged |
| Manifest/component inventory | VERIFIED | `analysis/manifest/AndroidManifest.decoded.xml`: 182 activities, 23 services, 26 receivers, 12 non-exported providers |
| DEX class/method inventory | VERIFIED | `analysis/decompiled/*.txt`; custom parsers, no fabricated decompilation |
| Full bytecode decompilation | BLOCKED | JADX/APKTool unavailable; focused inventories published instead |
| Native library analysis of target | BLOCKED | No `.so` in supplied base APK; ABI split not supplied |
| Exported provider/service/API for live FEN | BLOCKED | Absent from manifest; internal FEN objects are not externally callable |
| Share Intent (`ACTION_SEND`, `text/plain`, PGN/FEN) | PARTIAL | Target has `onSharePGNClicked`, `SharePgn`, `text/plain`; Catur receiver and provider code + 13 unit checks; device share not run |
| `ACTION_VIEW` shared PGN/FEN files | PARTIAL | Provider + adapter tested with byte content; device URI test not run |
| Accessibility node integration | PARTIAL | Strong static evidence (live region, virtual views, piece vocabulary); parser + 22 unit checks with synthetic nodes; real device nodes NOT VERIFIED |
| Manual FEN/PGN input | VERIFIED | Providers and adapter tested |
| Position adapter → PositionNormalizer → PositionManager | VERIFIED | `ChessComPositionAdapterTest` (13 checks) |
| FEN / PGN / UCI / chess rules | VERIFIED | `ChessCoreTest` (43), `UciParserTest` (19), normalization suite (11) |
| Engine manager lifecycle / stale-result rejection | VERIFIED | `EngineManagerTest` (17 checks) |
| Stockfish 19 host execution | VERIFIED | Pinned official source, `uciok` / `readyok` / `bestmove a2a3` observed |
| Engine manager against real Stockfish process | PARTIAL | Java transport and real engine verified separately |
| Android ARM64 engine build | BLOCKED | No NDK/SDK in this environment |
| Android app build (companion APK) | BLOCKED | No Android SDK/Gradle; Android-only sources are documented and not compiled here |
| Device runtime verification | NOT IMPLEMENTED | No device/emulator |
| Automatic move submission to target app | BLOCKED | Out of scope; would require modifying/instrumenting the app |

## Totals

Full test run: **138 checks passed, 0 failed** across 7 suites.

## Honest conclusion

Catur is an independent analysis framework whose position source is the **Chess.com Android app** via share intents, optional user-enabled accessibility, and manual/file fallback. Purely automatic exact-position extraction with full FEN metadata is not possible without a documented external API; incomplete board-only positions are explicitly labelled and are not sent to Stockfish as exact positions.
