# Reference Analysis — ChessPilot-Copy

Historical note: this document records what the reference project did. Catur does **not** use its website/WebView/DOM monitoring, auto-move injection or browser concepts. Only the app-neutral design rules (strict FEN validation, labelled incomplete metadata, protocol-token handshakes, generation-based supersession, pinned engine hashes) were adapted.

Repository analysed: `https://github.com/project-anonymous02/ChessPilot-Copy`
Branch: `main`, commit `1f37cf23cc577ac2989385ceddeef9b98a1641f0` ("fix(android): restore clean activity source after malformed upload").
Analysis date: 2026-12-01. Method: repository cloned and all 68 files read (5,018 lines) in the Composio sandbox, not README-only.

## 1. Existing architecture

```
Chess.com WebView (embedded, HTTPS allowlist)
      |  injected board_monitor.js  (DOM / game-state FEN)
      v  JavascriptInterface onBoardState(payload, token)
ChessComActivity (Kotlin)
      |  FenParser -> ChessRulesValidator (chesslib)
      v  StockfishEngine (Web Worker in a second, hidden WebView)
      |  UCI over evaluateJavascript + JS bridge output queue
      v  UciInfoParser -> analysis result -> native arrow / optional auto-move
```

Two local surfaces exist: `ChessComActivity` (live Chess.com container) and `MainActivity` (manual FEN training board) plus `TimedSolverActivity` (engine vs engine). The app is a single-module Gradle project, Kotlin, minSdk 26, JDK 17, AGP 8.9.2, Kotlin 2.1.10. Only one dependency of note beyond AndroidX: `com.github.bhlangonijr:chesslib:1.3.7` (Apache-2.0, JitPack).

## 2. Important source files

| File | Role |
|---|---|
| `app/src/main/assets/board_monitor.js` (318 lines) | In-page position monitor: locates `wc-chess-board`, prefers complete six-field FEN, falls back to DOM placement, MutationObserver + 1 s polling, de-dup/ack protocol, draws move arrow, optional auto-move pointer dispatch. |
| `app/src/main/java/com/chesspilot/ChessComActivity.kt` (708 lines) | WebView host, JS bridge `ChessPilotNative`, host allowlist `ChessComHostPolicy`, request generation keys, Fair Play warning, auto-move scheduling. |
| `app/src/main/java/com/chesspilot/MainActivity.kt` (289 lines) | User-supplied FEN import via `EditText`, debounced analysis, native board rendering. |
| `app/src/main/java/com/chesspilot/chess/FenParser.kt` | Strict six-field structural FEN parser; preserves castling, en passant, clocks; rejects impossible pawn/king/castling/en-passant metadata. |
| `app/src/main/java/com/chesspilot/chess/ChessBoardPosition.kt` | Immutable 64-square projection ordered a8..h1. |
| `app/src/main/java/com/chesspilot/chess/ChessRulesValidator.kt` | chesslib `Board.loadFromFen` + `legalMoves()` membership gate; `ChessRulesSnapshot(normalizedFen, legalMovesUci)`. |
| `app/src/main/java/com/chesspilot/chess/PgnReplay.kt` | SAN mainline replay with per-ply FEN snapshots; caps 200 KB / 1,000 plies; does **not** parse full PGN documents with tags/variations. |
| `app/src/main/java/com/chesspilot/engine/StockfishEngine.kt` | Persistent UCI adapter, see below. |
| `app/src/main/java/com/chesspilot/engine/UciInfoParser.kt` | Defensive `info` / `bestmove` token parser incl. MultiPV and mate-score mapping. |
| `app/src/main/assets/engine-host.html` | Hidden local page starting the Stockfish Web Worker. |
| `app/build.gradle.kts` | Downloads `stockfish@19.0.1` lite single JS+WASM+GPL text and verifies SHA-256 before packaging. |
| `.github/workflows/android-ci.yml` | JDK 17, Android SDK 35, Gradle 8.11.1, unit tests + debug APK assembly. |

## 3. Engine initialization

Gradle task `downloadStockfishLite` fetches three pinned artifacts from `unpkg.com/stockfish@19.0.1/bin/` and checks SHA-256 (JS `ccb130d7…`, WASM `ee4f115b…`, GPL `0b383d5a…`). At runtime, `StockfishEngine` (constructed on the Android main thread) creates an invisible 1×1 `WebView` using `WebViewAssetLoader` at `https://appassets.androidplatform.net/assets/engine-host.html`. That page starts a single Worker from the packaged JS and forwards messages through `@JavascriptInterface onOutput/onError`. Handshake in `ensureEngine()`: `uci` → wait for exact `uciok` → `setoption name Hash value 16` → `isready` → wait for `readyok`. All waits are latch/queue based on output lines; no `sleep()` synchronization. Worker recreation on error, `quit`/terminate on `close()`.

## 4. Position acquisition

`board_monitor.js` prefers a complete FEN from `board.game.getFEN()/getFen()` or the `game-fen`/`fen` attributes; a six-field check is mandatory. If unavailable, it reconstructs only piece placement from `.piece` nodes with `square-N-M` classes plus turn from `data-turn`/`getTurn()`, producing `... w|b - - 0 1`, explicitly flagged `metadataComplete:false` and shown to the user as an *estimate*. A MutationObserver on the board (class, data-turn, game-fen, fen) plus 1 s polling drives scanning; stable-key de-duplication and an acknowledge/retry protocol prevent stale or duplicate analyses. Payload arrives in Kotlin as JSON `{fen, source, metadataComplete, key}`.

This concept (prefer authoritative state, label incomplete metadata, never invent castling/en-passant/clocks) is the single most valuable reusable idea for Catur.

## 5. Engine communication

`enqueue()` validates depth 1–20, increments an `AtomicLong` requestGeneration, clears the single-thread executor queue, sends `stop` if a search is running, then submits one runnable. Every callback checks `requestId == requestGeneration.get()` and `closed`, so stale results are dropped (including A→B→A sequences). `runAnalysis()` optionally re-validates FEN, sends `setoption name MultiPV value N`, `position fen <fen>`, then `go depth N` or `go movetime N`, reads output lines from a `LinkedBlockingQueue` with 120 s timeout, and stops at `bestmove`. `MultiPV` is reset to 1 after a ranked search. `stop()` bumps the generation and sends `stop`; `close()` shuts down the executor, terminates the Worker, destroys the WebView.

## 6. Analysis result handling

`UciInfoParser.parseInfo` extracts `depth`, `score cp|mate`, `multipv` (1..256), and a PV whose tokens must all match `^[a-h][1-8][a-h][1-8][qrbn]?$`. Mate scores are mapped outside ±100,000. Malformed recognized fields invalidate the whole line. `parseBestMove` accepts `bestmove (none)`/`bestmove <uci> [ponder <uci>]`. `EngineAnalysis` carries best move, ponder, depth, score string, PV, ranked candidates and measured search time.

## 7. Concurrency management

- One-thread `ThreadPoolExecutor` for analysis work; WebView/JS calls marshalled to the main looper.
- `AtomicLong` generation for supersession; `synchronized(requestLock)` around command submission.
- `CountDownLatch` for page-ready, `LinkedBlockingQueue<String>` for UCI output, `@Volatile` state for `searching/initialized/closed/workerError`.
- Line caps (100,000 info lines, 20,000 handshake lines) and 16 KB per JS message bound memory.

## 8. Reusable components

- Strict FEN structural validation with full metadata preservation (concept; re-implement, do not copy code).
- "Incomplete FEN must be labelled, never fabricated" rule.
- Generation-token supersession / stale-result rejection.
- Wait-for-protocol-token handshake instead of sleeps.
- Defensive UCI token parser with strict move regex and malformed-line rejection.
- SHA-256 pinned engine artifacts + license notice.
- chesslib as an appropriately licensed (Apache-2.0) chess rules dependency.
- CI with JDK 17 + Gradle unit tests.

## 9. Components that must be redesigned for Catur

| ChessPilot-Copy component | Why it cannot be reused as-is in Catur |
|---|---|
| `ChessComActivity` WebView + injected `board_monitor.js` | Catur targets the **installed Chess.com APK** (a React Native/Kotlin app), not a site Catur owns in its own WebView. Injecting JS into a third-party process is not an available external interface and would require modifying/wrapping the target app. |
| `ChessComHostPolicy` navigation allowlist | Catur does not host a browser; no navigation surface to police. |
| Auto-move pointer injection | Deliberately out of scope: it alters the target app's runtime behaviour and raises Fair Play concerns. Catur is analysis/import only. |
| Stockfish.js lite WASM in a WebView | Catur will use a native UCI engine process/library (ARM64 Android target), and may fall back to a user-provided desktop engine for host-side verification. WebView Worker packaging is ChessPilot-specific. |
| `PgnReplay` SAN-only movetext | Catur needs full PGN document handling (tags, comments) in its normalizer, plus UCI move sequences. |
| "Chess.com state" as primary position source | Catur must first determine what the installed APK actually exposes; if nothing reliable exists, use explicit user-supplied FEN/PGN import as the documented primary path. |

No source code from ChessPilot-Copy was copied into Catur; only the verified design concepts listed in section 8 are adapted.
