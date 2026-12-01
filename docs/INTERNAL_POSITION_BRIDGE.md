# Chess.com internal position bridge — static findings

Input APK retrieved from the user-provided Google Drive URL:
- Package: `com.chess`
- Version: `4.10.31-googleplay` (versionCode `280140`)
- Size: `156,437,955` bytes
- SHA-256: `4e9400fe3c8309a8e8d29fe3e6988ccac761f1f53dd41984fda4e72cbc436db2`

Static inspection of all eight DEX files found:
1. `com.chess.chessboard.view.ChessBoardView` stores the move-input wrapper in field `q`, type `com.chess.chessboard.vm.movesinput.y`.
2. `ChessBoardView.setPosition(y)` assigns the new state to `q`.
3. Wrapper `y.a` contains the actual chess variant position (`com.chess.chessboard.variants.e`).
4. `com.chess.chessboard.variants.standard.StandardPosition.o()` returns the lazy six-field FEN string.
5. `RealGameActivity` holds the board view in field `c0`.

Candidate hook: after `ChessBoardView.setPosition(y)` has updated the state, read `y.a`; if it is a standard `StandardPosition`, call `o()` and forward the resulting FEN. This is a static bytecode finding, not runtime proof.

## Source organization

- `integration/injected/.../ChessComPositionBridge.java` owns the read-only boundary: receive the board view and FEN, resolve its host Activity, validate the FEN structure, and forward the snapshot.
- `integration/injected/.../ChessComInjectedPanel.java` owns panel lifecycle and presentation; it no longer resolves the Activity or parses the FEN at the DEX entry point.
- `scripts/patch_chesscom_dex.py` calls `ChessComPositionBridge.onPositionUpdated(View, String)` immediately after Chess.com stores the new position.

This separates Chess.com-specific acquisition from the panel UI. It does not prove compatibility with other Chess.com versions, and it does not establish runtime correctness. The Java bridge is read-only; it does not modify Chess.com's position model.

Do not run engine assistance during active human-vs-human online games. Analysis should be gated to permitted practice/training/bot contexts or completed games.

The supplied Drive artifact is a base APK with split requirements; the ABI and density split APKs were not included. No modified APK has been built, signed, installed, or runtime-tested.
