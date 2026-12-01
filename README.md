# Catur

Catur is an independent Android chess-engine integration framework. It analyzes chess positions with a pinned, official Stockfish 19 engine and exposes clean Java modules for position input, validation, normalization, chess rules, UCI communication, engine lifecycle and analysis control.

Catur does **not** modify, repackage or instrument the supplied Chess.com APK (`com.chess`, v4.10.31-googleplay). The APK stays untouched; Catur is a separate project.

## Why it exists

Catur targets the **installed Chess.com Android application** (`com.chess`), never its website. There is no WebView, DOM, browser extension or website API anywhere in Catur. The app exposes no exported position API, so Catur uses Android platform channels: `ACTION_SEND`/`ACTION_VIEW` sharing, an optional user-enabled Accessibility Service restricted to `com.chess`, and manual/file import. Accessibility-derived board positions are explicitly labelled incomplete because the target does not expose FEN metadata externally.

## Architecture

```
Chess.com Android APK (unchanged)
   |  ACTION_SEND / ACTION_VIEW / optional accessibility nodes / manual input
   v
ChessComAndroidProvider (share | view | file | manual | accessibility)
   |
   v
Position Normalizer  (FEN / PGN / UCI sequence -> strict Fen)
   |
   v
Chess Core  (legal moves, check/mate/stalemate, castling, EP, promotion, history)
   |
   v
Position Manager  (current Fen + per-ply snapshots)
   |
   v
Analysis Controller  (generation-based supersession)
   |
   v
Engine Manager  (UCI handshake, go/stop/restart/close, no sleeps)
   |
   v
UCI Protocol  (uciok/readyok/info/bestmove parsing)
   |
   v
Stockfish 19 (pinned source + NNUE, ARM64 Android target; host x86_64 verified)
   |
   v
Analysis Result (best move, ponder, PV, score, nodes, nps, elapsed)
```

Difference from ChessPilot-Copy:

| ChessPilot-Copy | Catur |
|---|---|
| Chess.com site inside its own WebView | Installed APK, no WebView ownership |
| Injected DOM monitor JS | User-driven share/clipboard/file input |
| Stockfish.js WASM Web Worker | Native UCI process/JNI abstraction, Stockfish 19 |
| Auto-move pointer injection | Analysis only; no move submission |
| chesslib dependency | Dependency-free Java chess core |

## Modules

| Path | Responsibility |
|---|---|
| `chess-core` | Strict FEN parse/serialize, bitboard-style board model, legal moves, SAN/PGN replay, UCI move replay, position history |
| `engine/uci` | `EngineTransport`, `ProcessEngineTransport`, `UciInfo`, `UciParser` |
| `engine/engine-manager` | `EngineManager`, `EngineConfig`, `AnalysisResult`, lifecycle/concurrency |
| `integration/position-provider` | Manual, share-text and file providers |
| `integration/position-normalizer` | Detect and validate FEN / PGN / UCI input |
| `integration/analysis-controller` | Orchestration and stale-result rejection |
| `android/integration` | Portable Chess.com Android provider, accessibility parser, sync controller, position adapter |
| `android/app` | Android companion app sources: share/view activity, optional accessibility service, integration UI, manifest; real Gradle APK build via `android/` |
| `native/android` | Android ARM64 engine strategy and NDK notes |
| `docs`, `analysis` | Reverse-engineering evidence and design documents |

## Position acquisition

The target Android app has `CopyFen`, `onSharePGNClicked`, `SharePgn`, `android.intent.action.SEND` and `text/plain` internally, but no exported position API. Catur accepts:

- a complete six-field FEN, preserved verbatim;
- a PGN document (headers, comments, variations ignored; mainline replayed);
- a UCI move sequence from the standard start position;
- an optional accessibility board observation from `com.chess` (board-only, labelled incomplete).

A position with unknown castling/en-passant/counters is never silently completed and is rejected by the analysis controller. See `docs/POSITION_ACQUISITION.md`, `docs/CHESSCOM_ANDROID_INTEGRATION.md` and `docs/ANDROID_ACCESSIBILITY.md`.

## Stockfish

Version 19 (stable tag `sf_19`) from the official repository. Source, GPL license text and NNUE network are pinned with SHA-256 and verified by `engine/stockfish/fetch-stockfish.sh`. A host x86_64 build was verified with real `uciok` / `readyok` / `bestmove`. Android ARM64 (`arm64-v8a`) is the intended target; its build requires NDK r27c+ and is documented but **not verified here**.

## Requirements and tests

JDK 17+ and a POSIX shell. No third-party Java dependencies.

```sh
tests/run-tests.sh
```

All 138 checks currently pass across seven suites: chess core (43), UCI parsing (19), engine manager (17), normalization/controller (11), Android share/file provider (13), accessibility parser/sync (22), position adapter (13). Real-engine UCI verification was performed separately in the Composio sandbox. See `docs/BUILDING.md` and `docs/INTEGRATION.md` for the honest capability matrix.

## Limitations

- Automatic exact live-position extraction is blocked by the target app's lack of an exported API; accessibility yields only board-only estimates.
- The Android companion APK is built in CI (`android/` Gradle project); no SDK/Gradle/NDK on this host.
- No physical-device or emulator test was possible; real accessibility node text from `com.chess` is unverified.
- No full Dalvik bytecode decompilation; analysis artifacts are focused inventories, not fabricated method bodies.
- Engine assistance against live human games is out of scope; use only for training, analysis and permitted contexts.

## Licensing

Catur framework: MIT (see `LICENSE`). Stockfish 19: GPL-3.0, with attribution and pinned hashes in `THIRD_PARTY_NOTICES.md`. The target APK is not redistributed.
