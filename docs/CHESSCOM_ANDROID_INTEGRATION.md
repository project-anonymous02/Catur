# Chess.com Android App Integration

Scope: integration with the **installed Android application** `com.chess` (v4.10.31-googleplay). No website, browser, DOM, WebView monitoring, extension or website API is used anywhere in Catur.

APK integrity: original `/sdcard/Download/Catur/Catur.apk` SHA-256 `4e9400fe3c8309a8e8d29fe3e6988ccac761f1f53dd41984fda4e72cbc436db2`, unchanged throughout. Static analysis only; no DEX injection, manifest patching, resource replacement, repackaging or re-signing.

## 1. Android app investigation (static evidence)

| Item | Finding | Evidence |
|---|---|---|
| Package / version | `com.chess`, `4.10.31-googleplay`, code 280140 | `analysis/manifest/AndroidManifest.decoded.xml` |
| Exported components | 182 activities, 23 services, 26 receivers, 12 providers; **all providers non-exported**; no exported position service/receiver | decoded manifest |
| Intent filters | App declares inbound `VIEW` deep links (chess.com hosts) and `<queries>` for outbound `SEND`/`VIEW`. No exported text share receiver | decoded manifest |
| PGN share | Present internally | DEX strings `onSharePGNClicked`, `SharePgn(pgn=`, `createChooser`, `android.intent.action.SEND`, `text/plain`; view models for archived/daily/live/diagram games |
| FEN copy | Present internally | DEX strings `CopyFen(fen=)`, `CopyFenClicked` |
| Board view | Custom Android View, not a web page | `com/chess/chessboard/view/ChessBoardView`, `com/chess/chessboard/v2/ChessBoardView`; layout `res/layout/page_chessboard.xml` |
| Board flipping | Present | `ChessBoardView.setFlipBoard`, `getFlipBoard` in DEX method inventory → orientation must be handled by the consumer |
| Accessibility live region | Present | Decoded `res/layout/page_chessboard_with_accessibility_announcer.xml`: `ChessBoardView` + invisible `TextView` (`alpha=0.0`, `importantForAccessibility=1`, `accessibilityLiveRegion=2`) |
| Accessibility switch | Present | `ChessBoardView.getAccessibilityAnnouncementsEnabled`, string `accessibilityAnnouncementsEnabled` |
| Virtual board nodes | Strong static evidence | `com/chess/chessboard/accessibility/b.getVisibleVirtualViews`, `.../accessibility/a.getLocationOnScreen`, `.../accessibility/CheckState` — typical Compose/Android virtual-node provider pattern for per-square accessibility. **Exact node text/description format is unknown.** |
| Piece vocabulary | Present | DEX constants `WHITE_PAWN`, `BLACK_KING`, `white_queen`, `black_rook`, etc. |
| Puzzle announcer | Present | `DailyPuzzleA11yAnnouncer.kt` source name and `...DailyPuzzleA11yAnnouncerKt...` classes |
| Position description | Present | DEX string `getPositionDescription` |

**Important boundary:** a class or method existing in DEX does **not** mean it is externally callable. The only externally legitimate channels are Android platform mechanisms: share intents, user-supplied files/clipboard, and an Accessibility Service that the user explicitly enables in Android Settings.

## 2. Exact integration strategy

### A. Share Intent (primary, user-driven)

Catur's companion activity registers `ACTION_SEND` (`text/plain`, `text/x-pgn`, `text/x-fen`, `application/x-chess-pgn`) and `ACTION_VIEW` for `content://` and `file://` PGN/FEN files. It extracts text or reads the supplied URI through `ContentResolver`, wraps it in `SharedContent`, and passes it to `ChessComAndroidProvider`. No access to the target app's private storage is attempted. Share events are validated before any chess-core or engine call.

### B. Accessibility Service (optional, user-enabled)

`CaturAccessibilityService` declares package filter `com.chess` only. On `WINDOW_CONTENT_CHANGED` / `WINDOW_STATE_CHANGED` it reads the node tree and converts only board-related nodes into portable `NodeSnapshot` records. `AccessibilityBoardParser` interprets piece colour/type using node content descriptions, class names and bounds, then reconstructs a 64-square board model from the occupied squares (2–32 pieces, exactly one king per colour). It handles board orientation by an explicit perspective setting and rejects conflicting squares. If no piece nodes or only unknown descriptions are seen, it emits **no position**. A board-only FEN with `- - 0 1` is emitted with `metadataComplete=false`; castling/en-passant/clocks are never invented. Duplicate observations are suppressed by FEN key; changes produce a new observation. The service can be disabled by the user at any time and reports disconnection.

Runtime evidence for node contents is **not available** in this environment, so the accessibility path is PARTIAL: the parser is unit-tested with synthetic nodes, real-device verification is NOT IMPLEMENTED.

### C. Manual / file import (reliable fallback)

Existing `ManualPositionProvider` and `FilePositionProvider` remain. They are independent of the target app and work even when neither share nor accessibility is available.

## 3. Position adapter

```
ChessComAndroidProvider (share / accessibility / file / manual)
        -> SharedContent or NodeSnapshot[]
        -> PositionNormalizer (board dimension + piece validation, metadata preservation)
        -> Fen (complete or explicitly incomplete)
        -> PositionManager (history + per-ply snapshots)
        -> AnalysisController -> EngineManager -> Stockfish
```

The provider contains no chess rules and no engine logic; the normalizer contains no Android APIs.

## 4. Status

| Channel | Status |
|---|---|
| Static APK evidence | VERIFIED |
| Share-intent receiver code | VERIFIED (portable unit tests) |
| Accessibility parser code | VERIFIED (portable unit tests with synthetic nodes) |
| Accessibility on a real device with `com.chess` | NOT IMPLEMENTED (no device/emulator) |
| Automatic live position with complete metadata | BLOCKED (app exposes no documented external API) |
| Website/DOM/WebView integration | NOT IMPLEMENTED and explicitly rejected |
