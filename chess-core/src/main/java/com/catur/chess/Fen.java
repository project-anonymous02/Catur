package com.catur.chess;

import java.util.Objects;

public final class Fen {
    public static final String START_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";
    public static final Fen START = new Fen(START_PLACEMENT, "w", "KQkq", "-", 0, 1, true);

    private final String placement;
    private final String activeColor;
    private final String castling;
    private final String enPassant;
    private final int halfmoveClock;
    private final int fullmoveNumber;
    private final boolean metadataComplete;

    public Fen(String placement, String activeColor, String castling, String enPassant,
               int halfmoveClock, int fullmoveNumber, boolean metadataComplete) {
        this.placement = Objects.requireNonNull(placement);
        this.activeColor = Objects.requireNonNull(activeColor);
        this.castling = Objects.requireNonNull(castling);
        this.enPassant = Objects.requireNonNull(enPassant);
        this.halfmoveClock = halfmoveClock;
        this.fullmoveNumber = fullmoveNumber;
        this.metadataComplete = metadataComplete;
    }

    public static Fen parse(String text) {
        return parse(text, true);
    }

    public static Fen parse(String text, boolean metadataComplete) {
        if (text == null) throw new IllegalArgumentException("FEN is null");
        String[] f = text.trim().split("\\s+");
        if (f.length != 6) throw new IllegalArgumentException("FEN must contain exactly six fields");
        String[] ranks = f[0].split("/");
        if (ranks.length != 8) throw new IllegalArgumentException("FEN board must contain eight ranks");
        int[] counts = new int[2];
        int[] pawns = new int[2];
        int[] kings = new int[2];
        char[][] board = new char[8][8];
        for (int r = 0; r < 8; r++) {
            String rank = ranks[r];
            int file = 0;
            boolean previousDigit = false;
            for (int i = 0; i < rank.length(); i++) {
                char c = rank.charAt(i);
                if (c >= '1' && c <= '8') {
                    if (previousDigit) throw new IllegalArgumentException("Adjacent empty-run digits");
                    file += c - '0';
                    previousDigit = true;
                } else if ("pnbrqkPNBRQK".indexOf(c) >= 0) {
                    if (file >= 8) throw new IllegalArgumentException("Rank overflow");
                    if ((r == 0 || r == 7) && Character.toLowerCase(c) == 'p') {
                        throw new IllegalArgumentException("Pawn on first or last rank");
                    }
                    board[r][file] = c;
                    file++;
                    previousDigit = false;
                    int color = Character.isUpperCase(c) ? 0 : 1;
                    counts[color]++;
                    if (Character.toLowerCase(c) == 'p') pawns[color]++;
                    if (Character.toLowerCase(c) == 'k') kings[color]++;
                } else {
                    throw new IllegalArgumentException("Unknown piece symbol: " + c);
                }
                if (file > 8) throw new IllegalArgumentException("Rank overflow");
            }
            if (file != 8) throw new IllegalArgumentException("Rank does not contain eight squares");
        }
        if (kings[0] != 1 || kings[1] != 1) throw new IllegalArgumentException("Exactly one king per side required");
        if (counts[0] > 16 || counts[1] > 16) throw new IllegalArgumentException("More than 16 pieces for a side");
        if (pawns[0] > 8 || pawns[1] > 8) throw new IllegalArgumentException("More than eight pawns for a side");
        if (!f[1].equals("w") && !f[1].equals("b")) throw new IllegalArgumentException("Active color must be w or b");
        String castling = f[2];
        if (!castling.equals("-")) {
            if (castling.length() > 4 || castling.chars().anyMatch(c -> "KQkq".indexOf(c) < 0)) {
                throw new IllegalArgumentException("Invalid castling rights");
            }
            if (castling.chars().distinct().count() != castling.length()) {
                throw new IllegalArgumentException("Duplicate castling right");
            }
            StringBuilder canonicalBuilder = new StringBuilder();
            for (char right : "KQkq".toCharArray()) {
                if (castling.indexOf(right) >= 0) canonicalBuilder.append(right);
            }
            String canonical = canonicalBuilder.toString();
            if (!castling.equals(canonical)) throw new IllegalArgumentException("Castling rights must be ordered KQkq");
            char whiteKing = board[7][4];
            char blackKing = board[0][4];
            if (castling.indexOf('K') >= 0 && (whiteKing != 'K' || board[7][7] != 'R')) {
                throw new IllegalArgumentException("K right without white king and rook");
            }
            if (castling.indexOf('Q') >= 0 && (whiteKing != 'K' || board[7][0] != 'R')) {
                throw new IllegalArgumentException("Q right without white king and rook");
            }
            if (castling.indexOf('k') >= 0 && (blackKing != 'k' || board[0][7] != 'r')) {
                throw new IllegalArgumentException("k right without black king and rook");
            }
            if (castling.indexOf('q') >= 0 && (blackKing != 'k' || board[0][0] != 'r')) {
                throw new IllegalArgumentException("q right without black king and rook");
            }
        }
        String ep = f[3];
        if (!ep.equals("-")) {
            if (!ep.matches("[a-h][36]")) throw new IllegalArgumentException("Invalid en passant square");
            char expectedRank = f[1].equals("w") ? '6' : '3';
            if (ep.charAt(1) != expectedRank) throw new IllegalArgumentException("En passant rank disagrees with turn");
            int file = ep.charAt(0) - 'a';
            int targetRank = 8 - Character.getNumericValue(ep.charAt(1));
            if (board[targetRank][file] != 0) throw new IllegalArgumentException("En passant target must be empty");
            int pawnRank = f[1].equals("w") ? 3 : 4;
            int originRank = f[1].equals("w") ? 1 : 6;
            char pawn = f[1].equals("w") ? 'p' : 'P';
            if (board[pawnRank][file] != pawn || board[originRank][file] != 0) {
                throw new IllegalArgumentException("En passant target is not supported by pawn position");
            }
        }
        if (!f[4].matches("[0-9]+")) throw new IllegalArgumentException("Invalid halfmove clock");
        if (!f[5].matches("[0-9]+")) throw new IllegalArgumentException("Invalid fullmove number");
        int halfmove = Integer.parseInt(f[4]);
        int fullmove = Integer.parseInt(f[5]);
        if (halfmove < 0 || fullmove < 1) throw new IllegalArgumentException("Invalid move counters");
        return new Fen(f[0], f[1], castling, ep, halfmove, fullmove, metadataComplete);
    }

    public Fen withMetadataComplete(boolean value) {
        return new Fen(placement, activeColor, castling, enPassant, halfmoveClock, fullmoveNumber, value);
    }

    public String placement() { return placement; }
    public String activeColor() { return activeColor; }
    public String castling() { return castling; }
    public String enPassant() { return enPassant; }
    public int halfmoveClock() { return halfmoveClock; }
    public int fullmoveNumber() { return fullmoveNumber; }
    public boolean metadataComplete() { return metadataComplete; }

    public String toFen() {
        return String.join(" ", placement, activeColor, castling, enPassant,
                Integer.toString(halfmoveClock), Integer.toString(fullmoveNumber));
    }

    @Override public String toString() { return toFen(); }
    @Override public boolean equals(Object o) {
        if (!(o instanceof Fen)) return false;
        Fen other = (Fen) o;
        return toFen().equals(other.toFen());
    }
    @Override public int hashCode() { return toFen().hashCode(); }
}
