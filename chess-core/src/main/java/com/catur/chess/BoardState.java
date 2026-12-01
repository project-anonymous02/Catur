package com.catur.chess;

import java.util.ArrayList;
import java.util.List;

public final class BoardState {
    private static final char[] PROMOTIONS = {'q', 'r', 'b', 'n'};

    private final char[] squares = new char[64];
    private boolean whiteToMove;
    private String castling;
    private String enPassant;
    private int halfmoveClock;
    private int fullmoveNumber;

    public BoardState(Fen fen) {
        String[] ranks = fen.placement().split("/");
        for (int r = 0; r < 8; r++) {
            int file = 0;
            for (int i = 0; i < ranks[r].length(); i++) {
                char c = ranks[r].charAt(i);
                if (c >= '1' && c <= '8') {
                    file += c - '0';
                } else {
                    squares[r * 8 + file] = c;
                    file++;
                }
            }
        }
        this.whiteToMove = fen.activeColor().equals("w");
        this.castling = fen.castling();
        this.enPassant = fen.enPassant();
        this.halfmoveClock = fen.halfmoveClock();
        this.fullmoveNumber = fen.fullmoveNumber();
    }

    private BoardState(BoardState other) {
        System.arraycopy(other.squares, 0, squares, 0, 64);
        this.whiteToMove = other.whiteToMove;
        this.castling = other.castling;
        this.enPassant = other.enPassant;
        this.halfmoveClock = other.halfmoveClock;
        this.fullmoveNumber = other.fullmoveNumber;
    }

    public Fen toFen() {
        StringBuilder placement = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                char p = squares[r * 8 + f];
                if (p == 0) {
                    empty++;
                } else {
                    if (empty > 0) { placement.append(empty); empty = 0; }
                    placement.append(p);
                }
            }
            if (empty > 0) placement.append(empty);
            if (r < 7) placement.append('/');
        }
        return new Fen(placement.toString(), whiteToMove ? "w" : "b", castling, enPassant,
                halfmoveClock, fullmoveNumber, true);
    }

    public char pieceAt(String square) {
        int idx = indexOf(square);
        return idx < 0 ? 0 : squares[idx];
    }

    public boolean whiteToMove() { return whiteToMove; }
    public String castling() { return castling; }
    public String enPassant() { return enPassant; }

    public static int indexOf(String square) {
        if (square == null || square.length() != 2) return -1;
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        if (file < 0 || file > 7 || rank < 0 || rank > 7) return -1;
        return (7 - rank) * 8 + file;
    }

    public static String squareName(int index) {
        int file = index % 8;
        int rank = 8 - index / 8;
        return "" + (char) ('a' + file) + (char) ('0' + rank);
    }

    private static boolean isWhite(char piece) { return piece >= 'A' && piece <= 'Z'; }

    private static boolean own(char piece, boolean white) {
        return piece != 0 && isWhite(piece) == white;
    }

    private static final class Move {
        final int from;
        final int to;
        final char promotion;
        final boolean castle;
        final boolean enPassantCapture;

        Move(int from, int to, char promotion, boolean castle, boolean enPassantCapture) {
            this.from = from;
            this.to = to;
            this.promotion = promotion;
            this.castle = castle;
            this.enPassantCapture = enPassantCapture;
        }

        String uci() {
            return squareName(from) + squareName(to) + (promotion == 0 ? "" : promotion);
        }
    }

    public List<String> legalMoves() {
        List<String> result = new ArrayList<>();
        for (Move move : pseudoLegalMoves()) {
            BoardState next = new BoardState(this);
            next.applyInternal(move);
            if (!next.isInCheck(whiteToMove)) result.add(move.uci());
        }
        return result;
    }

    public boolean isLegalMove(String uci) {
        return uci != null && legalMoves().contains(uci.toLowerCase());
    }

    public boolean apply(String uci) {
        if (uci == null || !uci.matches("[a-h][1-8][a-h][1-8][qrbn]?")) return false;
        String lower = uci.toLowerCase();
        for (Move move : pseudoLegalMoves()) {
            if (move.uci().equals(lower)) {
                BoardState next = new BoardState(this);
                next.applyInternal(move);
                if (next.isInCheck(whiteToMove)) return false;
                copyFrom(next);
                return true;
            }
        }
        return false;
    }

    private void copyFrom(BoardState other) {
        System.arraycopy(other.squares, 0, squares, 0, 64);
        whiteToMove = other.whiteToMove;
        castling = other.castling;
        enPassant = other.enPassant;
        halfmoveClock = other.halfmoveClock;
        fullmoveNumber = other.fullmoveNumber;
    }

    private void applyInternal(Move move) {
        char piece = squares[move.from];
        char captured = squares[move.to];
        boolean pawnMove = Character.toLowerCase(piece) == 'p';
        squares[move.from] = 0;
        if (move.enPassantCapture) {
            int capturedSquare = whiteToMove ? move.to + 8 : move.to - 8;
            squares[capturedSquare] = 0;
        }
        squares[move.to] = move.promotion == 0 ? piece
                : (whiteToMove ? Character.toUpperCase(move.promotion) : move.promotion);
        if (move.castle) {
            if (move.to == 6) { squares[5] = squares[7]; squares[7] = 0; }
            else if (move.to == 2) { squares[3] = squares[0]; squares[0] = 0; }
            else if (move.to == 62) { squares[61] = squares[63]; squares[63] = 0; }
            else if (move.to == 58) { squares[59] = squares[56]; squares[56] = 0; }
        }
        StringBuilder rights = new StringBuilder();
        for (char right : castling.toCharArray()) {
            boolean keep = true;
            if (right == 'K' && (piece == 'K' || move.from == 63 || move.to == 63)) keep = false;
            if (right == 'Q' && (piece == 'K' || move.from == 56 || move.to == 56)) keep = false;
            if (right == 'k' && (piece == 'k' || move.from == 7 || move.to == 7)) keep = false;
            if (right == 'q' && (piece == 'k' || move.from == 0 || move.to == 0)) keep = false;
            if (keep) rights.append(right);
        }
        castling = rights.length() == 0 ? "-" : rights.toString();
        enPassant = "-";
        int originRank = 8 - move.from / 8;
        boolean doublePush = pawnMove && Math.abs(move.to - move.from) == 16
                && ((whiteToMove && originRank == 2) || (!whiteToMove && originRank == 7));
        if (doublePush) {
            enPassant = squareName((move.from + move.to) / 2);
        }
        if (pawnMove || captured != 0 || move.enPassantCapture) halfmoveClock = 0;
        else halfmoveClock++;
        if (!whiteToMove) fullmoveNumber++;
        whiteToMove = !whiteToMove;
    }

    private List<Move> pseudoLegalMoves() {
        List<Move> moves = new ArrayList<>();
        for (int from = 0; from < 64; from++) {
            char piece = squares[from];
            if (!own(piece, whiteToMove)) continue;
            int file = from % 8;
            int rank = 8 - from / 8;
            char type = Character.toLowerCase(piece);
            if (type == 'p') {
                int direction = whiteToMove ? -8 : 8;
                int startRank = whiteToMove ? 2 : 7;
                int promotionRank = whiteToMove ? 8 : 1;
                int one = from + direction;
                if (one >= 0 && one < 64 && squares[one] == 0) {
                    addPawnMove(moves, from, one, rank + (whiteToMove ? 1 : -1), promotionRank);
                    int two = from + 2 * direction;
                    if (rank == startRank && two >= 0 && two < 64 && squares[two] == 0) {
                        moves.add(new Move(from, two, (char) 0, false, false));
                    }
                }
                for (int df : new int[]{-1, 1}) {
                    int targetFile = file + df;
                    int targetRank = rank + (whiteToMove ? 1 : -1);
                    if (targetFile < 0 || targetFile > 7 || targetRank < 1 || targetRank > 8) continue;
                    int to = from + direction + df;
                    if (to < 0 || to >= 64) continue;
                    char target = squares[to];
                    if (target != 0 && !own(target, whiteToMove)) {
                        addPawnMove(moves, from, to, targetRank, promotionRank);
                    } else if (enPassant.equals(squareName(to)) && target == 0) {
                        moves.add(new Move(from, to, (char) 0, false, true));
                    }
                }
            } else if (type == 'n') {
                int[][] deltas = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
                for (int[] d : deltas) addStep(moves, from, file + d[0], rank + d[1]);
            } else if (type == 'k') {
                for (int df = -1; df <= 1; df++) {
                    for (int dr = -1; dr <= 1; dr++) {
                        if (df == 0 && dr == 0) continue;
                        addStep(moves, from, file + df, rank + dr);
                    }
                }
                addCastles(moves);
            } else {
                int[][] directions;
                if (type == 'b') directions = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
                else if (type == 'r') directions = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                else directions = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : directions) {
                    int f = file + d[0];
                    int r = rank + d[1];
                    while (f >= 0 && f <= 7 && r >= 0 && r <= 8) {
                        if (r == 0 || r == 9) break;
                        int to = (8 - r) * 8 + f;
                        char target = squares[to];
                        if (target == 0) {
                            moves.add(new Move(from, to, (char) 0, false, false));
                        } else {
                            if (!own(target, whiteToMove)) moves.add(new Move(from, to, (char) 0, false, false));
                            break;
                        }
                        f += d[0];
                        r += d[1];
                    }
                }
            }
        }
        return moves;
    }

    private void addPawnMove(List<Move> moves, int from, int to, int targetRank, int promotionRank) {
        if (targetRank == promotionRank) {
            for (char p : PROMOTIONS) moves.add(new Move(from, to, p, false, false));
        } else {
            moves.add(new Move(from, to, (char) 0, false, false));
        }
    }

    private void addStep(List<Move> moves, int from, int file, int rank) {
        if (file < 0 || file > 7 || rank < 1 || rank > 8) return;
        int to = (8 - rank) * 8 + file;
        char target = squares[to];
        if (!own(target, whiteToMove)) moves.add(new Move(from, to, (char) 0, false, false));
    }

    private void addCastles(List<Move> moves) {
        if (whiteToMove) {
            if (castling.indexOf('K') >= 0 && squares[61] == 0 && squares[62] == 0
                    && squares[60] == 'K' && squares[63] == 'R'
                    && !isSquareAttacked(60, false) && !isSquareAttacked(61, false)
                    && !isSquareAttacked(62, false)) {
                moves.add(new Move(60, 62, (char) 0, true, false));
            }
            if (castling.indexOf('Q') >= 0 && squares[57] == 0 && squares[58] == 0 && squares[59] == 0
                    && squares[60] == 'K' && squares[56] == 'R'
                    && !isSquareAttacked(60, false) && !isSquareAttacked(59, false)
                    && !isSquareAttacked(58, false)) {
                moves.add(new Move(60, 58, (char) 0, true, false));
            }
        } else {
            if (castling.indexOf('k') >= 0 && squares[5] == 0 && squares[6] == 0
                    && squares[4] == 'k' && squares[7] == 'r'
                    && !isSquareAttacked(4, true) && !isSquareAttacked(5, true)
                    && !isSquareAttacked(6, true)) {
                moves.add(new Move(4, 6, (char) 0, true, false));
            }
            if (castling.indexOf('q') >= 0 && squares[1] == 0 && squares[2] == 0 && squares[3] == 0
                    && squares[4] == 'k' && squares[0] == 'r'
                    && !isSquareAttacked(4, true) && !isSquareAttacked(3, true)
                    && !isSquareAttacked(2, true)) {
                moves.add(new Move(4, 2, (char) 0, true, false));
            }
        }
    }

    public boolean isInCheck(boolean white) {
        int king = -1;
        char target = white ? 'K' : 'k';
        for (int i = 0; i < 64; i++) {
            if (squares[i] == target) { king = i; break; }
        }
        return king >= 0 && isSquareAttacked(king, !white);
    }

    public boolean isSquareAttacked(int target, boolean byWhite) {
        int tf = target % 8;
        int tr = 8 - target / 8;
        for (int from = 0; from < 64; from++) {
            char piece = squares[from];
            if (!own(piece, byWhite)) continue;
            int file = from % 8;
            int rank = 8 - from / 8;
            char type = Character.toLowerCase(piece);
            int df = Math.abs(file - tf);
            int dr = Math.abs(rank - tr);
            if (type == 'p') {
                int direction = byWhite ? 1 : -1;
                if (rank + direction == tr && df == 1) return true;
            } else if (type == 'n') {
                if ((df == 1 && dr == 2) || (df == 2 && dr == 1)) return true;
            } else if (type == 'k') {
                if (df <= 1 && dr <= 1 && (df > 0 || dr > 0)) return true;
            } else {
                int stepF = Integer.signum(tf - file);
                int stepR = Integer.signum(tr - rank);
                if ((type == 'b' || type == 'q') && df == dr && df > 0) {
                    if (clearDiagonal(from, target, stepF, stepR)) return true;
                }
                if ((type == 'r' || type == 'q') && ((df == 0) != (dr == 0))) {
                    if (clearDiagonal(from, target, stepF, stepR)) return true;
                }
            }
        }
        return false;
    }

    private boolean clearDiagonal(int from, int target, int stepF, int stepR) {
        int f = from % 8 + stepF;
        int r = 8 - from / 8 + stepR;
        int tf = target % 8;
        int tr = 8 - target / 8;
        while (f == tf && r == tr) return true;
        while (f >= 0 && f <= 7 && r >= 1 && r <= 8) {
            if (f == tf && r == tr) return true;
            if (squares[(8 - r) * 8 + f] != 0) return false;
            f += stepF;
            r += stepR;
        }
        return false;
    }

    public Status status() {
        List<String> moves = legalMoves();
        boolean check = isInCheck(whiteToMove);
        if (moves.isEmpty()) return check ? Status.CHECKMATE : Status.STALEMATE;
        if (halfmoveClock >= 100) return Status.FIFTY_MOVE_DRAW;
        if (insufficientMaterial()) return Status.INSUFFICIENT_MATERIAL;
        return Status.ONGOING;
    }

    public enum Status { ONGOING, CHECKMATE, STALEMATE, FIFTY_MOVE_DRAW, INSUFFICIENT_MATERIAL }

    private boolean insufficientMaterial() {
        int pieces = 0;
        int bishops = 0;
        int knights = 0;
        char bishopColor = 0;
        for (char p : squares) {
            if (p == 0 || Character.toLowerCase(p) == 'k') continue;
            pieces++;
            char t = Character.toLowerCase(p);
            if (t == 'b') {
                bishops++;
                int idx = -1;
                for (int i = 0; i < 64; i++) if (squares[i] == p) { idx = i; break; }
                boolean light = ((idx / 8) + (idx % 8)) % 2 == 0;
                char color = light ? 'l' : 'd';
                if (bishopColor == 0) bishopColor = color;
                else if (bishopColor != color) return false;
            } else if (t == 'n') knights++;
            else return false;
        }
        if (pieces == 0) return true;
        if (pieces == 1 && (bishops == 1 || knights == 1)) return true;
        return bishops == pieces && bishops <= 2;
    }
}
