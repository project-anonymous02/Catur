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

Do not run engine assistance during active human-vs-human online games. Analysis should be gated to permitted practice/training/bot contexts or completed games.

The supplied Drive artifact is a base APK with split requirements; the ABI and density split APKs were not included. No modified APK has been built, signed, installed, or runtime-tested.
