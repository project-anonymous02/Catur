# Android Accessibility Integration

## What this is

An **optional** `AccessibilityService` in the Catur companion app that reads chessboard accessibility nodes from the installed Chess.com Android app (`com.chess`) only when the user explicitly enables it in Android Settings.

It is **not** a website monitor. No WebView, DOM, browser extension, screenshot recognition or website API is involved.

## Static evidence from the target APK

| Evidence | Source |
|---|---|
| `res/layout/page_chessboard_with_accessibility_announcer.xml` contains `com.chess.chessboard.view.ChessBoardView` plus an invisible `TextView` with `importantForAccessibility=1` and `accessibilityLiveRegion=2` | decoded layout XML |
| `ChessBoardView.getAccessibilityAnnouncementsEnabled`, DEX string `accessibilityAnnouncementsEnabled` | DEX string/method inventory |
| `com/chess/chessboard/accessibility/b.getVisibleVirtualViews`, `.../a.getLocationOnScreen`, `.../CheckState` | DEX method inventory — virtual per-square nodes are likely exposed |
| Piece vocabulary `WHITE_PAWN`, `BLACK_KING`, `white_queen`, `black_rook`, … | DEX string inventory |
| `DailyPuzzleA11yAnnouncer.kt` and `getPositionDescription` | DEX string inventory |

**Limit:** the exact text/content-description format of those nodes cannot be read without a device. No runtime capture was performed. The parser is built to accept descriptions such as `white pawn e2` or enum-style `WHITE_PAWN`, and alternatively derives squares from node bounds relative to the board bounds. This is a designed compatibility strategy, **not a verified claim** that the target app emits these exact strings.

## User consent and privacy

- The service can only run after the user enables it in Android Settings.
- `AndroidManifest.xml` declares `BIND_ACCESSIBILITY_SERVICE` and `android:packageNames="com.chess"`; the service also rejects any event whose package is not `com.chess`.
- Only board-related nodes (piece names or board class names) are read. Unrelated UI text is ignored.
- No screenshots, no audio, no network upload, no credentials, no storage outside the shared position state.
- The user can disable the service at any time; the UI then reports `DISABLED`, never "connected".

## Parsing rules

1. Node colour/type must match a known piece token. Unknown descriptions are ignored.
2. A square is taken from an explicit `[a-h][1-8]` token in the description, or derived from node bounds inside a square board view.
3. Exactly one white king and one black king are required; 2–32 pieces are accepted; pawns on rank 1/8 are rejected.
4. Conflicting pieces on the same square produce no position.
5. Board orientation is an explicit setting (`white_at_bottom`, default true). With the board flipped, file and rank are transformed accordingly.
6. The result is a **board-only FEN** with `- - 0 1`. Castling rights, en-passant target and move counters are **never invented**; the position is labelled `metadataComplete=false`.

## Synchronization

`PositionSyncController` suppresses duplicate observations by board key, records the last successful synchronization time, and reports position changes as new events. Service disconnect/disable transitions are surfaced to the UI as `DISCONNECTED`/`DISABLED`.

## Verification status

| Item | Status | Evidence |
|---|---|---|
| Static accessibility evidence in APK | VERIFIED | decoded layout + DEX inventories |
| Parser logic (square parsing, orientation, missing nodes, duplicates, lifecycle) | VERIFIED | `AccessibilityBoardParserTest` with synthetic nodes; 22 checks |
| Service code compiles with Android SDK | NOT VERIFIED | no Android SDK in this environment |
| Real node text from `com.chess` on a device | NOT VERIFIED | no device/emulator available |
| Automatic exact analysis from accessibility alone | BLOCKED | board-only FEN lacks metadata by design; exact engine analysis requires a complete share/manual FEN |

If the app does not expose sufficient node information on a given device, the service emits no position and the UI reports that board information is unavailable. Catur never fabricates a position.
