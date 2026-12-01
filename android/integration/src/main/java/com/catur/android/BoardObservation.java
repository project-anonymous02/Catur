package com.catur.android;

import java.util.Arrays;

public final class BoardObservation {
    private final char[] squares;
    private final boolean whiteAtBottom;
    private final String source;
    private final long timestampMs;

    public BoardObservation(char[] squares, boolean whiteAtBottom, String source, long timestampMs) {
        if (squares == null || squares.length != 64) {
            throw new IllegalArgumentException("Board must contain exactly 64 squares");
        }
        this.squares = squares.clone();
        this.whiteAtBottom = whiteAtBottom;
        this.source = source == null ? "accessibility" : source;
        this.timestampMs = timestampMs;
    }

    public char pieceAt(String square) {
        if (square == null || !square.matches("[a-h][1-8]")) return 0;
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        int index = (7 - rank) * 8 + file;
        return squares[index];
    }

    public char[] squares() { return squares.clone(); }
    public boolean whiteAtBottom() { return whiteAtBottom; }
    public String source() { return source; }
    public long timestampMs() { return timestampMs; }

    public String toPartialFen() {
        StringBuilder placement = new StringBuilder();
        for (int rank = 0; rank < 8; rank++) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                char piece = squares[rank * 8 + file];
                if (piece == 0) {
                    empty++;
                } else {
                    if (empty > 0) { placement.append(empty); empty = 0; }
                    placement.append(piece);
                }
            }
            if (empty > 0) placement.append(empty);
            if (rank < 7) placement.append('/');
        }
        return placement + " w - - 0 1";
    }

    public String key() { return Arrays.toString(squares) + "|" + whiteAtBottom; }

    public int pieceCount() {
        int count = 0;
        for (char piece : squares) if (piece != 0) count++;
        return count;
    }
}
