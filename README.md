# Catur

Catur is an independent Android chess-engine integration framework. It analyzes chess positions with a pinned, official Stockfish 19 engine and exposes clean Java modules for position input, validation, normalization, chess rules, UCI communication, engine lifecycle and analysis control.

Catur does **not** modify, repackage or instrument the supplied Chess.com APK (`com.chess`, v4.10.31-googleplay). The APK stays untouched; Catur is a separate project.

## Why it exists

ChessPilot-Copy (the reference project) works inside a WebView it owns and reads Chess.com's DOM. Catur targets the **installed Chess.com application** instead. Static analysis proved that this app exposes no exported content provider, service, receiver or API for a live position. Catur therefore implements the only honest external channels — explicit FEN/PGN sharing, clipboard/manual input and file import — and clearly marks automatic live extraction as blocked.

## Architecture

```
Chess.com APK (unchanged)
   |  user shares PGN / copies FEN / user enters FEN
   v
Position Provider (manual | share-intent | file)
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
| `native/android` | Android ARM64 engine strategy and NDK notes |
| `docs`, `analysis` | Reverse-engineering evidence and design documents |

## Position acquisition

The target app has `CopyFen`, `onSharePGNClicked`, `SharePgn`, `android.intent.action.SEND` and `text/plain` internally, but no exported position API. Catur accepts:

- a complete six-field FEN, preserved verbatim;
- a PGN document (headers, comments, variations ignored; mainline replayed);
- a UCI move sequence from the standard start position.

A position with unknown castling/en-passant/counters is rejected with an explicit reason, never silently completed. See `docs/POSITION_ACQUISITION.md`.

## Stockfish

Version 19 (stable tag `sf_19`) from the official repository. Source, GPL license text and NNUE network are pinned with SHA-256 and verified by `engine/stockfish/fetch-stockfish.sh`. A host x86_64 build was verified with real `uciok` / `readyok` / `bestmove`. Android ARM64 (`arm64-v8a`) is the intended target; its build requires NDK r27c+ and is documented but **not verified here**.

## Requirements and tests

JDK 17+ and a POSIX shell. No third-party Java dependencies.

```sh
tests/run-tests.sh
```

All 90 checks currently pass across four suites: chess core (43), UCI parsing (19), engine manager (17), normalization/controller (11). Real-engine UCI verification was performed separately in the Composio sandbox. See `docs/BUILDING.md` and `docs/INTEGRATION.md` for the honest capability matrix.

## Limitations

- No automatic live-position extraction (blocked by the target app's lack of an exported interface).
- No Android APK is built here: no Android SDK/NDK/Gradle in this environment.
- No physical-device or emulator test was possible.
- No full Dalvik bytecode decompilation; analysis artifacts are focused inventories, not fabricated method bodies.
- Engine assistance against live human games is out of scope; use only for training, analysis and permitted contexts.

## Licensing

Catur framework: MIT (see `LICENSE`). Stockfish 19: GPL-3.0, with attribution and pinned hashes in `THIRD_PARTY_NOTICES.md`. The target APK is not redistributed.
