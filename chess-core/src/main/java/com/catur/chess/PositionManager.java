package com.catur.chess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PositionManager {
    private final Fen start;
    private BoardState board;
    private final List<String> moveHistory = new ArrayList<>();
    private final List<String> fenHistory = new ArrayList<>();

    public PositionManager(Fen start) {
        this.start = start;
        this.board = new BoardState(start);
        this.fenHistory.add(start.toFen());
    }

    public static PositionManager initial() {
        return new PositionManager(Fen.START);
    }

    public Fen current() { return board.toFen(); }
    public char pieceAt(String square) { return board.pieceAt(square); }
    public List<String> moveHistory() { return Collections.unmodifiableList(moveHistory); }
    public List<String> fenHistory() { return Collections.unmodifiableList(fenHistory); }
    public List<String> legalMoves() { return board.legalMoves(); }
    public BoardState.Status status() { return board.status(); }

    public boolean applyUci(String uci) {
        if (!board.apply(uci)) return false;
        moveHistory.add(uci.toLowerCase());
        fenHistory.add(board.toFen().toFen());
        return true;
    }

    public void load(PgnDocument document) {
        PositionManager next = new PositionManager(document.startFen());
        for (String move : document.uciMoves()) {
            if (!next.applyUci(move)) throw new IllegalArgumentException("Invalid replay move: " + move);
        }
        this.board = next.board;
        this.moveHistory.clear();
        this.moveHistory.addAll(next.moveHistory);
        this.fenHistory.clear();
        this.fenHistory.addAll(next.fenHistory);
    }

    public void reset() {
        board = new BoardState(start);
        moveHistory.clear();
        fenHistory.clear();
        fenHistory.add(start.toFen());
    }

    public boolean isThreefoldRepetition() {
        String current = current().toFen();
        int count = 0;
        for (String fen : fenHistory) if (fen.equals(current)) count++;
        return count >= 3;
    }
}
