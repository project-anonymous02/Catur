# Position Acquisition — Android Application

## 1. Target and sources

The position source is the **installed Chess.com Android application** (`com.chess`, v4.10.31-googleplay). Catur does not read the Chess.com website, any web page, DOM, browser extension or website API.

| Source | Status | Notes |
|---|---|---|
| Exported `ContentProvider`/`Service`/receiver | Absent | All 12 providers non-exported; no position API in manifest |
| Share Intent `ACTION_SEND` (`text/plain`, PGN/FEN) | Implemented, device-unverified | Target DEX has `SharePgn(pgn=`, `onSharePGNClicked`, `createChooser`; Catur receives and validates shared content |
| `ACTION_VIEW` shared files | Implemented, device-unverified | Content read via `ContentResolver`; no access to app-private storage |
| Accessibility nodes (`com.chess` only) | Implemented, device-unverified | Optional service; board-only position with explicit incompleteness flag |
| Manual FEN/PGN paste | Verified | Reliable fallback, independent of the target app |
| File import | Verified | Reliable fallback |
| Internal FEN/PGN objects in target | Inaccessible | Would require instrumentation/modification; prohibited |

## 2. Adapter pipeline

```
ChessComAndroidProvider  (share / view / file / manual / accessibility)
   -> PositionNormalizer  (board dimension + piece validation, metadata preserved)
   -> Fen                 (complete or metadataComplete=false)
   -> PositionManager     (history + per-ply snapshots)
   -> AnalysisController  -> EngineManager -> Stockfish
```

`ChessComAndroidProvider` contains no chess rules and no engine logic. `PositionNormalizer` contains no Android APIs. It validates eight ranks of eight squares, known piece symbols, six-field FEN structure, and preserves castling rights, en-passant target, halfmove clock and fullmove number verbatim.

## 3. Completeness policy

- Complete six-field FEN from a share or manual input: authoritative, sent to Stockfish.
- PGN document: replayed to derive all six fields; verified final FENs in tests.
- UCI move sequence from the standard start position: replayed to derive metadata.
- Accessibility board observation: produces `placement + " w - - 0 1"` with `metadataComplete=false`. It is shown in the UI as an **estimate** and is rejected by `AnalysisController` before any engine call. Castling/en-passant/clocks are never guessed.

## 4. Reliability and fairness

Complete shared PGN/FEN is preferred. Manual paste and file import work even when sharing or accessibility is unavailable. The framework never submits moves to the target app and does not assist live games against humans; it is for analysis, training and permitted contexts.
