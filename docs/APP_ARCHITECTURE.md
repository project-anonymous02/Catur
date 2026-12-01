# Target App Architecture — Chess.com APK (`com.chess`)

Scope: architectural model inferred from static evidence only (manifest, DEX indices, strings, assets). No runtime hooking, no bytecode decompilation, no APK modification.

## 1. Top-level structure

```
com.chess.MainApplication
├── Kotlin/Compose UI (182 activities; HomeActivity is the main surface)
├── React Native brownfield modules (assets/clubs/*.chunk.bundle)
│     └── chesscom_ds-react-native, react-native-webview, etc.
├── Chess domain layer
│   ├── com.chess.chessboard.*        board rendering, FEN/PGN codec, variants
│   ├── com.chess.rules.chess.*       rules + FEN parsing
│   ├── com.chess.compengine.*        engine session, binary/stateless engine, v2 engine
│   └── com.chess.analysis.enginelocal.*  local position analysis / quick analysis
├── Networking (Twirp/proto models under chesscom.*)
│   └── game_gateway, explanation_engine, home, puzzles, activity_feed, ...
├── Persistence: Room (`androidx.room.MultiInstanceInvalidationService`)
├── Background: WorkManager, FCM, widgets (Glance), live-game service
└── Third-party: Firebase, Facebook, Intercom, Amazon APS, Vungle, Prebid
```

## 2. Chessboard architecture (what is evidenced)

| Aspect | Evidence |
|---|---|
| Board representation | `com/chess/chessboard/variants/standard/bitboard/FenUtilsKt` and `.../bitboard` package name → bitboard-based standard variant; separate `chess960`, `custom`, `solo` variants each with a `fen` property. |
| Square coordinates / pieces | `com/chess/chessboard/fen/FenPiece`, `StandardCastlingInfoFenParser`, `FenParser$Chess960Detection`; Compose layouts `page_chessboard.xml`, `layout_chessboard_centered.xml`, `content_chessboard.xml`. |
| Rendering | Jetpack Compose + XML layouts (`res/layout/*chessboard*`, `res/drawable/*chessboard*`, custom chess fonts). |
| Move / selection state | `BestMove(moveLan=...)`, `BestMoveArrow(square=...)`, `ShowBestMove(playedMove=...)`, `ShareMoveRequested(positionAndMove=...)` string signatures indicate lan/UCI-style move encoding and best-move overlay state. |
| Legal validation | `com.chess.rules.chess.FenParser`, `com.chess.compengine.v2.PgnFenValidatorImpl`, CEE validation failure types (`CeeFenValidationFailed`). Exact algorithms are inside method bodies, which were not decompiled. |

No method body was read; therefore the exact selected-square state machine, rendering pipeline and legal-move generator cannot be asserted line-by-line. The class names above are reliable identifier-level evidence.

## 3. Game state

Internal game state is distributed across:
- `chesscom/game_gateway/v2/ChessGame` (`getInitial_fen`), `chesscom/gameplay/v1/GameAttributes` (`getInitial_fen`), `chesscom/home/v1/Game` (`getFen`) — server model FEN fields.
- `com/chess/chessboard/variants/*` position models — local board state with FEN serialization.
- `com/chess/features/live/archive/ArchivedLiveGameViewModel`, `com/chess/realchess/ui/game/RealGameViewModel`, `com/chess/features/daily/DailyGamePageViewModel` — game screens with PGN share handlers.
- `com/chess/analysis/enginelocal/PositionAnalysis` and `QuickAnalysisImpl` — analysis results keyed to positions.

Check/checkmate/stalemate/castling/en-passant/promotion terminology appears in strings (`getDistant_checkmate`, `getCastling_type`, `getPromotion_move`, `skill_defend_checkmate`, `en passant` bot names). The authoritative rule implementation is internal to the app and is **not exposed** externally.

## 4. Engine

- Strings contain a full UCI-style command surface: `uciok`, `readyok`, `isready`, `ucinewgame`, `setoption name …`, `WaitingForReadyOk(pendingRequest=...)`, and custom options such as `setoption name UCI_Chess960 value`, `AllowTrickyClassification`, `HandleContinuations`, `ServeCommandV2`, `SpeechV2`.
- `assets/cee_version.json`: `libcee 1.212.69`, `uci 1.130.373`.
- `com/chess/compengine/binary/StatelessBinaryEngine`, `com/chess/compengine/CeeSessionImpl$validateFen$1`, `com/chess/compengine/v2/*` implement a custom CEE engine protocol that *uses UCI vocabulary* but adds Chess.com-specific options. It is not a plain Stockfish UCI endpoint.
- Native engine binaries are absent from the supplied base APK (ABI split not supplied), so version/architecture of the actual engine executable cannot be verified.

## 5. Accessibility surface

Resource `res/layout/page_chessboard_with_accessibility_announcer.xml` exists, indicating the app announces board state for screen readers. Using an `AccessibilityService` to read those announcements would be an external, non-invasive option in principle, but it requires runtime device verification and user consent, and text content/format is unknown. Catur does **not** claim this as implemented or verified.

## 6. External surface summary

| Interface | Exists? | Usable by Catur without modifying the APK? |
|---|---|---|
| Exported content provider with FEN/PGN | No (all 12 providers non-exported) | No |
| Exported service accepting analysis/position requests | No (only permission-protected system services) | No |
| Exported broadcast of game state | No | No |
| Documented public API / SDK | None found | No |
| Deep links | Yes, inbound only (chess.com URLs) | Only to open the app, not read position |
| Outbound Android `ACTION_SEND` / share sheet with PGN | Strong string/class evidence (`onSharePGNClicked`, `SharePgn(pgn=`, `text/plain`, `createChooser`) | **Yes — user-initiated share to Catur** |
| Copy FEN to clipboard | Evidence `CopyFen(fen=)`, `CopyFenClicked` | **Yes — user-initiated paste in Catur** |
| On-screen board (visual/accessibility) | Yes | Only via user-assisted/manual entry; not verified |

Conclusion: the target app has no machine-readable outbound position API. The only clean integration channels are **explicit user actions** (share PGN / copy FEN / manual input). Catur's architecture separates these implemented channels from the unimplemented automatic live-position link.
