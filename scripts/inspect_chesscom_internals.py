#!/usr/bin/env python3
"""Inspect Chess.com game state, PGN, move history and board APIs across all DEX files."""
import pathlib, re, sys
root = pathlib.Path(sys.argv[1])
files = list(root.rglob("*.smali"))
out = []
def emit(value=""): out.append(value)
targets = []
for path in files:
    rel = str(path).lower()
    name = path.name.lower()
    if (name in {"realgameactivity.smali", "realgameviewmodel.smali", "gameenddata.smali", "chessboardview.smali", "cbviewmodel.smali"}
        or "movehistory" in rel or "pgn" in name or "chessboardstateholder" in name
        or "/chessboard/vm/" in rel or "/chessboard/v2/" in rel
        or "/chessboard/view/" in rel):
        targets.append(path)
emit("SMALI FILE COUNT: %d" % len(files))
emit("TARGETED CLASS COUNT: %d" % len(targets))
for path in sorted(targets):
    source = path.read_text(errors="ignore")
    emit("\n===== CLASS %s =====" % path)
    lines = source.splitlines()
    emit("\n".join(lines[:100]))
    for match in re.finditer(r"(?m)^\.method[^\n]*", source):
        start = match.start()
        end = source.find("\n.end method", start)
        block = source[start:end if end >= 0 else len(source)]
        sig = match.group(0)
        if re.search(r"pgn|move|history|position|gameover|gameend|share|fen|san|notation|analysis|board|input|play", sig, re.I) or re.search(r"GameEndData|PgnDocument|ChessBoardView|MoveHistory|movesinput", block, re.I):
            emit("\n--- %s ---" % sig)
            emit(block[:10000])
    emit("[END CLASS]")
# Compact cross references to game-end data and the PGN bundle key.
for path in files:
    source = path.read_text(errors="ignore")
    if path in targets: continue
    hits = [i for i, line in enumerate(source.splitlines()) if "Lcom/chess/entities/GameEndData;" in line or '"pgn"' in line]
    if hits:
        lines = source.splitlines()
        emit("\n===== REFERENCES %s =====" % path)
        for i in hits[:12]:
            emit("\n".join("%d: %s" % (j+1, lines[j]) for j in range(max(0,i-4), min(len(lines),i+7))))
report = "\n".join(out)
pathlib.Path("chesscom-internals.txt").write_text(report)
print(report[:30000])
print("REPORT_BYTES", len(report))
