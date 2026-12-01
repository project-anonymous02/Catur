#!/usr/bin/env python3
import pathlib,re,sys
board_root=pathlib.Path(sys.argv[1])
activity_root=pathlib.Path(sys.argv[2])
board=[p for p in board_root.rglob('ChessBoardView.smali') if p.as_posix().endswith('/com/chess/chessboard/view/ChessBoardView.smali')]
activity=[p for p in activity_root.rglob('RealGameActivity.smali') if p.as_posix().endswith('/com/chess/realchess/ui/game/RealGameActivity.smali')]
if len(board)!=1 or len(activity)!=1: raise SystemExit(f'Expected unique ChessBoardView and RealGameActivity; got {board}, {activity}')

def patch_method(path, signature, transform):
 s=path.read_text(); matches=list(re.finditer(r'(?m)^\.method[^\n]*'+re.escape(signature)+r'[^\n]*\n',s))
 if len(matches)!=1: raise SystemExit(f'{path}: expected one method {signature}, found {len(matches)}')
 start=matches[0].start(); end=s.find('\n.end method',matches[0].end())
 if end<0: raise SystemExit(f'{path}: method terminator not found')
 method=s[start:end]
 new=transform(method)
 if new==method: raise SystemExit(f'{path}: patch made no change')
 path.write_text(s[:start]+new+s[end:])

# Read the already-updated wrapper only after ChessBoardView has stored it in q.
def board_patch(m):
 if 'ChessComInjectedPanel;->capture' in m: raise SystemExit('board hook already present')
 anchor='iput-object v1, v0, Lcom/chess/chessboard/view/ChessBoardView;->q:Lcom/chess/chessboard/vm/movesinput/y;'
 if m.count(anchor)!=1: raise SystemExit(f'expected exact board-state assignment once, got {m.count(anchor)}')
 m=m.replace('.locals 20','.locals 22',1)
 code='''\n    # Catur injected panel: read the standard position directly from the updated internal board model.\n    move-object/from16 v20, p1\n    iget-object v20, v20, Lcom/chess/chessboard/vm/movesinput/y;->a:Lcom/chess/chessboard/variants/e;\n    invoke-interface {v20}, Lcom/chess/chessboard/variants/e;->o()Ljava/lang/String;\n    move-result-object v21\n    move-object/from16 v20, p0\n    invoke-static {v20, v21}, Lcom/catur/injected/ChessComInjectedPanel;->capture(Landroid/view/View;Ljava/lang/String;)V'''
 return m.replace(anchor,anchor+code,1)
patch_method(board[0],'setPosition(Lcom/chess/chessboard/vm/movesinput/y;)V',board_patch)

# Completed-game callback. It never runs the engine during an active online game.
def end_patch(m):
 if 'ChessComInjectedPanel;->gameFinished' in m: raise SystemExit('game-end hook already present')
 m=m.replace('.locals 16','.locals 16',1)
 return m.replace('\n', '\n    ',1) if False else m.replace('\n', '\n',1).replace('\n', '\n',1)[:]
# inject after register declaration, before method body instructions

def insert_at_body(m, code):
 lines=m.splitlines(); idx=next((i for i,x in enumerate(lines) if x.strip().startswith('.locals ') or x.strip().startswith('.registers ')),None)
 if idx is None: raise SystemExit('method register declaration missing')
 lines[idx+1:idx+1]=code.splitlines(); return '\n'.join(lines)
patch_method(activity[0],'z3(Lcom/chess/entities/GameEndData;Z)V',lambda m: insert_at_body(m,'''    invoke-static/range {p0 .. p0}, Lcom/catur/injected/ChessComInjectedPanel;->gameFinished(Landroid/app/Activity;)V'''))
# Clean the per-Activity panel on destruction to avoid retaining Chess.com activities.
patch_method(activity[0],'onDestroy()V',lambda m: insert_at_body(m,'''    invoke-static/range {p0 .. p0}, Lcom/catur/injected/ChessComInjectedPanel;->activityDestroyed(Landroid/app/Activity;)V'''))
print('Patched board position, game-end and Activity lifecycle hooks.')
