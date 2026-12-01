# Position Acquisition — Evidence and Design Decision

## 1. What the APK actually exposes

Evidence collected in `APK_ANALYSIS.md` and `APP_ARCHITECTURE.md`:

| Candidate source | Verdict | Evidence |
|---|---|---|
| Exported `ContentProvider` | **Absent** | All 12 providers in the decoded manifest have `android:exported="false"`. |
| Exported `Service` / AIDL | **Absent** | Only `BIND_JOB_SERVICE` / `BIND_REMOTEVIEWS` / Google revocation services exported; `com.chess.live.service.LiveChessService` is not exported. |
| Broadcast of board state | **Absent** | Receivers are widgets/boot/FCM/SMS; no position action found. |
| Public SDK / documented API | **Absent** | No such component in manifest, DEX strings or assets. |
| Deep link carrying a live position | **Absent** | HTTPS deep links point at chess.com resources (navigation only). |
| Internal FEN/PGN objects | **Present but inaccessible** | `com.chess.chessboard.fen.FenParser`, `PgnEncoder`, `chesscom.game_gateway.v2.ChessGame.getInitial_fen`, etc. These live in another app's process; reading them would require instrumentation/modification, which is prohibited. |
| Accessibility board announcer | **Unverified** | Layout `page_chessboard_with_accessibility_announcer.xml` exists; no runtime capture performed. |
| User share of PGN | **Present** | `onSharePGNClicked`, `SharePgn(pgn=`, `android.intent.action.SEND`, `text/plain`, `createChooser` in DEX strings; archived/daily/live/diagram view models implement handlers. |
| Copy FEN | **Present** | `CopyFen(fen=)`, `CopyFenClicked` in DEX strings. |

**Decision:** Catur's primary position sources are user-driven:
1. `ManualPositionProvider` — explicit FEN or PGN text entered/pasted by the user.
2. `ShareIntentPositionProvider` — Catur registers as a target for `ACTION_SEND` with `text/plain` (and optional `text/x-pgn`); the user shares a PGN/FEN from the Chess app's share sheet or any other app.
3. `FilePositionProvider` — user supplies a `.pgn` / `.fen` file (URI/content provider opened with `ContentResolver`, no access to the Chess app's private storage).

Automatic live-position extraction is **BLOCKED** by the absence of an exported interface and is **NOT IMPLEMENTED**. It would require modifying or instrumenting the target APK, which the project explicitly forbids. Catur does not fabricate a working "live connection".

## 2. Reliability hierarchy

1. **Complete six-field FEN** (authoritative): turn, castling rights, en-passant target, halfmove clock, fullmove number preserved verbatim.
2. **PGN document** (authoritative if parsed from the start position, or with a verified custom `SetUp`/`FEN` header): replay moves to derive all six fields.
3. **UCI move sequence** from a known start FEN: replay to derive position metadata.
4. **Board-only FEN (`... - - 0 1`)** from a screenshot or manual placement: accepted only as an **estimate**; incomplete metadata is flagged in the model (`metadataComplete=false`) and must never be silently enriched with invented castling/en-passant/clock values. This rule is adapted from the reference project's verified design (see `docs/REFERENCE_ANALYSIS.md`).

## 3. Normalization contract

`PositionNormalizer` accepts raw text and returns exactly one of:
- `PositionInput.Fen(fen, metadataComplete)` — preserves all six fields; `metadataComplete=false` when castling/en-passant/clocks are placeholders.
- `PositionInput.Pgn(pgn)` — full PGN document; engine-core replay derives FEN.
- `PositionInput.UciSequence(startFen, moves)` — replay-based derivation.
- `NormalizationFailure(reason)` — rejected before any engine call.

Every accepted position is validated by `chess-core` before it reaches Stockfish. No engine command is issued for invalid input.

## 4. Fair-play boundary

Catur is an analysis/import framework. It does not submit moves to the Chess app, does not automate play, and does not read live human games. Sharing an archived game or a training position for offline analysis is the supported workflow. Users remain responsible for platform rules.
