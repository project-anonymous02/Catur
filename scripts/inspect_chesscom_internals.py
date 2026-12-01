#!/usr/bin/env python3
import pathlib, re, sys
root = pathlib.Path(sys.argv[1])
out = []
def add(s):
    out.append(s)
files = list(root.rglob("*.smali"))
terms = ("GameEndData", "pgn", "movehistory", "move_history", "movelist", "move_list", "getmoves", "get_moves", "san")
add("SMALI FILE COUNT: %d" % len(files))
for p in files:
    text = p.read_text(errors="ignore")
    low = text.lower()
    if p.name == "RealGameActivity.smali":
        add("\n===== REAL GAME ACTIVITY: " + str(p) + " =====")
        for m in re.finditer(r"(?m)^\.method[^\n]*", text):
            start=m.start()
            end=text.find("\n.end method", start)
            block=text[start:end if end>=0 else len(text)]
            if any(x in block.lower() for x in terms) or re.search(r"\bz3\(", block):
                add(block[:18000])
    if "GameEndData" in text or (p.name.lower().find("gameenddata") >= 0):
        add("\n===== GAME END DATA: " + str(p) + " =====")
        add(text[:30000])
    if any(x in p.name.lower() for x in ("history","movelist","gameend","pgn","notation","moves")):
        add("\n===== CANDIDATE CLASS: " + str(p) + " =====")
        add("\n".join(text.splitlines()[:220]))
    if p.name == "ChessBoardView.smali":
        add("\n===== CHESS BOARD VIEW METHODS/REFERENCES: " + str(p) + " =====")
        for m in re.finditer(r"(?m)^\.method[^\n]*", text):
            start=m.start(); end=text.find("\n.end method",start)
            block=text[start:end if end>=0 else len(text)]
            if any(x in block.lower() for x in terms) or "setPosition(" in block:
                add(block[:14000])
for p in files:
    text=p.read_text(errors="ignore")
    if "Lcom/chess/entities/GameEndData;" in text and p.name != "RealGameActivity.smali":
        refs=[line.strip() for line in text.splitlines() if "GameEndData" in line]
        if refs:
            add("\n===== GAME END DATA REFERENCES: "+str(p)+" =====")
            add("\n".join(refs[:120]))
pathlib.Path("chesscom-internals.txt").write_text("\n".join(out))
print("\n".join(out)[:45000])
print("\nFULL REPORT WRITTEN: chesscom-internals.txt (%d bytes)" % pathlib.Path("chesscom-internals.txt").stat().st_size)
