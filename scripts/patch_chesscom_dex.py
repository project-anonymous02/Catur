#!/usr/bin/env python3
import pathlib
import re
import sys

board_root = pathlib.Path(sys.argv[1])
activity_root = pathlib.Path(sys.argv[2])
board = [p for p in board_root.rglob("ChessBoardView.smali")
         if p.as_posix().endswith("/com/chess/chessboard/view/ChessBoardView.smali")]
activity = [p for p in activity_root.rglob("RealGameActivity.smali")
            if p.as_posix().endswith("/com/chess/realchess/ui/game/RealGameActivity.smali")]
if len(board) != 1 or len(activity) != 1:
    raise SystemExit(f"Expected unique classic ChessBoardView and RealGameActivity; got {board}, {activity}")


def patch_method(path, signature, transform):
    source = path.read_text()
    matches = list(re.finditer(r"(?m)^\.method[^\n]*" + re.escape(signature) + r"[^\n]*\n", source))
    if len(matches) != 1:
        diagnostics = ""
        if path.name == "ChessBoardView.smali":
            headers = re.findall(r"(?m)^\.method[^\n]*", source)
            refs = [line.strip() for line in source.splitlines() if "->q:" in line]
            diagnostics = "\nMETHOD_HEADERS:\n" + "\n".join(headers) + "\nQ_FIELD_REFERENCES:\n" + "\n".join(refs)
        raise SystemExit(f"{path}: expected one method {signature}, found {len(matches)}{diagnostics}")
    start = matches[0].start()
    end = source.find("\n.end method", matches[0].end())
    if end < 0:
        raise SystemExit(f"{path}: method terminator not found")
    end += len("\n.end method")
    method = source[start:end]
    updated = transform(method)
    if updated == method:
        raise SystemExit(f"{path}: patch made no change")
    path.write_text(source[:start] + updated + source[end:])


def board_patch(method):
    if "ChessComPositionBridge;->onPositionUpdated" in method:
        raise SystemExit("board hook already present")
    anchor = "iput-object v1, v0, Lcom/chess/chessboard/view/ChessBoardView;->q:Lcom/chess/chessboard/vm/movesinput/yX;"
    if method.count(anchor) != 1:
        raise SystemExit(f"expected exact board-state assignment once, got {method.count(anchor)}")
    if ".locals 20" not in method:
        raise SystemExit("setPosition register layout changed; refusing unsafe register patch")
    method = method.replace(".locals 20", ".locals 22", 1)
    code = '''
    # Capture FEN from Chess.com internal StandardPosition after state assignment.
    move-object/from16 v20, v0
    move-object/from16 v21, v1
    move-object/from16 v0, p1
    iget-object v0, v0, Lcom/chess/chessboard/vm/movesinput/yX;->a:Lcom/chess/chessboard/variants/e;
    invoke-interface {v0}, Lcom/chess/chessboard/variants/e;->o()Ljava/lang/String;
    move-result-object v1
    move-object/from16 v0, p0
    invoke-static {v0, v1}, Lcom/catur/injected/ChessComPositionBridge;->onPositionUpdated(Landroid/view/View;Ljava/lang/String;)V
    move-object/from16 v0, v20
    move-object/from16 v1, v21'''
    return method.replace(anchor, anchor + code, 1)


def insert_after_registers(method, code):
    lines = method.splitlines()
    index = next((i for i, line in enumerate(lines)
                  if line.strip().startswith(".locals ") or line.strip().startswith(".registers ")), None)
    if index is None:
        raise SystemExit("method register declaration missing")
    lines[index + 1:index + 1] = code.splitlines()
    return "\n".join(lines)


patch_method(board[0], "setPosition(Lcom/chessboard/vm/movesinput/yX;)V", board_patch)
patch_method(activity[0], "z3(Lcom/chess/entities/GameEndData;Z)V",
             lambda method: insert_after_registers(
                 method,
                 "    invoke-static/range {p0 .. p0}, Lcom/catur/injected/ChessComInjectedPanel;->gameFinished(Landroid/app/Activity;)V"))
patch_method(activity[0], "onDestroy()V",
             lambda method: insert_after_registers(
                 method,
                 "    invoke-static/range {p0 .. p0}, Lcom/catur/injected/ChessComInjectedPanel;->activityDestroyed(Landroid/app/Activity;)V"))
print("Patched board-position, game-end and Activity lifecycle hooks.")
