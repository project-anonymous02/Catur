package com.catur.chess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PgnDocument {
    private static final int MAX_LENGTH = 200_000;
    private static final int MAX_PLIES = 1_000;

    private final Map<String, String> headers;
    private final Fen startFen;
    private final Fen finalFen;
    private final List<String> uciMoves;
    private final List<String> sanMoves;
    private final List<String> fenAfterPly;

    private PgnDocument(Map<String, String> headers, Fen startFen, Fen finalFen,
                        List<String> uciMoves, List<String> sanMoves, List<String> fenAfterPly) {
        this.headers = headers;
        this.startFen = startFen;
        this.finalFen = finalFen;
        this.uciMoves = uciMoves;
        this.sanMoves = sanMoves;
        this.fenAfterPly = fenAfterPly;
    }

    public Map<String, String> headers() { return headers; }
    public Fen startFen() { return startFen; }
    public Fen finalFen() { return finalFen; }
    public List<String> uciMoves() { return uciMoves; }
    public List<String> sanMoves() { return sanMoves; }
    public List<String> fenAfterPly() { return fenAfterPly; }

    public static PgnDocument parse(String pgn) {
        if (pgn == null || pgn.trim().isEmpty()) throw new IllegalArgumentException("PGN is empty");
        if (pgn.length() > MAX_LENGTH) throw new IllegalArgumentException("PGN exceeds size limit");
        Map<String, String> headers = new HashMap<>();
        StringBuilder movetext = new StringBuilder();
        for (String line : pgn.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("[")) {
                int close = trimmed.indexOf(']');
                if (close < 0) throw new IllegalArgumentException("Malformed PGN header");
                String header = trimmed.substring(1, close);
                int space = header.indexOf(' ');
                if (space < 0) throw new IllegalArgumentException("Malformed PGN header");
                String key = header.substring(0, space);
                String value = header.substring(space + 1).trim();
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                headers.put(key, value);
            } else {
                movetext.append(' ').append(trimmed);
            }
        }
        String clean = stripAnnotations(movetext.toString());
        Fen start = Fen.START;
        if ("1".equals(headers.get("SetUp")) && headers.containsKey("FEN")) {
            start = Fen.parse(headers.get("FEN"));
        }
        List<String> san = new ArrayList<>();
        for (String token : clean.split("\\s+")) {
            if (token.isEmpty()) continue;
            if (token.matches("\\d+\\.{1,3}")) continue;
            if (token.matches("1-0|0-1|1/2-1/2|\\*")) continue;
            san.add(token);
        }
        if (san.isEmpty()) throw new IllegalArgumentException("PGN contains no moves");
        if (san.size() > MAX_PLIES) throw new IllegalArgumentException("PGN exceeds ply limit");
        return replay(start, san, headers);
    }

    public static PgnDocument replayUci(String startFen, List<String> moves) {
        if (moves == null || moves.isEmpty()) throw new IllegalArgumentException("No moves supplied");
        if (moves.size() > MAX_PLIES) throw new IllegalArgumentException("Too many moves");
        Fen start = Fen.parse(startFen);
        List<String> san = new ArrayList<>();
        BoardState board = new BoardState(start);
        for (String move : moves) {
            if (!move.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
                throw new IllegalArgumentException("Invalid UCI move: " + move);
            }
            String s = toSan(move.toLowerCase(), board);
            san.add(s);
            if (!board.apply(move.toLowerCase())) {
                throw new IllegalArgumentException("Illegal UCI move: " + move);
            }
        }
        return replay(start, san, new HashMap<>());
    }

    private static PgnDocument replay(Fen start, List<String> sanMoves, Map<String, String> headers) {
        BoardState board = new BoardState(start);
        List<String> uci = new ArrayList<>();
        List<String> fens = new ArrayList<>();
        for (String san : sanMoves) {
            String move = fromSan(san, board);
            if (!board.apply(move)) throw new IllegalArgumentException("Illegal move in PGN: " + san);
            uci.add(move);
            fens.add(board.toFen().toFen());
        }
        return new PgnDocument(headers, start, board.toFen(), uci, sanMoves, fens);
    }

    private static String stripAnnotations(String input) {
        StringBuilder out = new StringBuilder();
        int variationDepth = 0;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '{') {
                int end = input.indexOf('}', i + 1);
                i = end < 0 ? input.length() - 1 : end;
            } else if (c == ';') {
                while (i < input.length() && input.charAt(i) != '\n') i++;
            } else if (c == '(') {
                variationDepth++;
            } else if (c == ')') {
                variationDepth = Math.max(0, variationDepth - 1);
            } else if (variationDepth == 0 && c == '$') {
                while (i + 1 < input.length() && Character.isDigit(input.charAt(i + 1))) i++;
            } else if (variationDepth == 0) {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static String fromSan(String san, BoardState board) {
        String normalized = san.replaceAll("[!?+#]", "").replace("e.p.", "").trim();
        String lower = normalized.toLowerCase();
        if (lower.equals("o-o") || lower.equals("0-0") || lower.equals("o-o-o") || lower.equals("0-0-0")) {
            boolean queenSide = lower.endsWith("o-o-o") || lower.endsWith("0-0-0");
            for (String move : board.legalMoves()) {
                int from = BoardState.indexOf(move.substring(0, 2));
                int to = BoardState.indexOf(move.substring(2, 4));
                if (Character.toLowerCase(board.pieceAt(move.substring(0, 2))) == 'k'
                        && Math.abs(to - from) == (queenSide ? 2 : 2)
                        && (to % 8 > from % 8) != queenSide) {
                    return move;
                }
            }
            throw new IllegalArgumentException("Castling not available: " + san);
        }
        for (String move : board.legalMoves()) {
            if (toSan(move, board).replaceAll("[+#]", "").equals(normalized)) return move;
        }
        throw new IllegalArgumentException("Unrecognized SAN: " + san);
    }

    public static String toSan(String uci, BoardState board) {
        String move = uci.toLowerCase();
        int from = BoardState.indexOf(move.substring(0, 2));
        int to = BoardState.indexOf(move.substring(2, 4));
        char promotion = move.length() == 5 ? move.charAt(4) : 0;
        char piece = board.pieceAt(move.substring(0, 2));
        char target = board.pieceAt(move.substring(2, 4));
        boolean capture = target != 0 || (Character.toLowerCase(piece) == 'p' && from % 8 != to % 8);
        if (Character.toLowerCase(piece) == 'k' && Math.abs(to - from) == 2) {
            return to % 8 > from % 8 ? "O-O" : "O-O-O";
        }
        StringBuilder san = new StringBuilder();
        char type = Character.toLowerCase(piece);
        if (type == 'p') {
            if (capture) san.append((char) ('a' + from % 8));
        } else {
            san.append(Character.toUpperCase(type));
            if (type == 'n' || type == 'b' || type == 'r' || type == 'q') {
                List<String> alternatives = new ArrayList<>();
                for (String candidate : board.legalMoves()) {
                    if (candidate.equals(move)) continue;
                    int cf = BoardState.indexOf(candidate.substring(0, 2));
                    int ct = BoardState.indexOf(candidate.substring(2, 4));
                    if (ct == to && Character.toLowerCase(board.pieceAt(candidate.substring(0, 2))) == type) {
                        alternatives.add(candidate);
                    }
                }
                if (!alternatives.isEmpty()) {
                    boolean fileNeeded = false;
                    boolean rankNeeded = false;
                    for (String alt : alternatives) {
                        int cf = BoardState.indexOf(alt.substring(0, 2));
                        if (cf % 8 == from % 8) rankNeeded = true;
                        if (cf / 8 == from / 8) fileNeeded = true;
                    }
                    if (!fileNeeded) san.append((char) ('a' + from % 8));
                    else if (!rankNeeded) san.append((char) ('1' + 7 - from / 8));
                    else san.append((char) ('a' + from % 8)).append((char) ('1' + 7 - from / 8));
                }
            }
        }
        if (capture) san.append('x');
        san.append(move.substring(2, 4));
        if (promotion != 0) san.append('=').append(Character.toUpperCase(promotion));
        BoardState next = new BoardState(board.toFen());
        next.apply(move);
        if (next.status() == BoardState.Status.CHECKMATE) san.append('#');
        else if (next.isInCheck(next.whiteToMove())) san.append('+');
        return san.toString();
    }
}
