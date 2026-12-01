package com.catur.android;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AccessibilityBoardParser {
    private static final Pattern SQUARE = Pattern.compile("\\b([a-h])([1-8])\\b");
    private static final Pattern CELL_HINT = Pattern.compile("\\b([1-8])\\s*[,/]\\s*([1-8])\\b");
    private static final String[] PIECES = {"pawn", "rook", "knight", "bishop", "queen", "king"};
    private static final char[] WHITE = {'P', 'R', 'N', 'B', 'Q', 'K'};
    private static final char[] BLACK = {'p', 'r', 'n', 'b', 'q', 'k'};

    private AccessibilityBoardParser() {}

    public static BoardObservation parse(List<NodeSnapshot> nodes, boolean whiteAtBottom, long timestampMs) {
        if (nodes == null || nodes.isEmpty()) return null;
        NodeSnapshot board = findBoard(nodes);
        char[] squares = new char[64];
        int pieces = 0;
        for (NodeSnapshot node : nodes) {
            String normalized = normalize(node.combinedText());
            Character piece = pieceOf(normalized);
            if (piece == null) continue;
            Integer index = indexOfSquare(node, normalized, board, whiteAtBottom);
            if (index == null || index < 0 || index > 63) continue;
            char existing = squares[index];
            if (existing != 0 && existing != piece) return null;
            if (existing == 0) pieces++;
            squares[index] = piece;
        }
        if (pieces < 2 || pieces > 32) return null;
        int whiteKings = 0;
        int blackKings = 0;
        for (int rank = 0; rank < 8; rank++) {
            for (int file = 0; file < 8; file++) {
                char piece = squares[rank * 8 + file];
                if (piece == 'K') whiteKings++;
                if (piece == 'k') blackKings++;
                if (piece == 'P' && (rank == 0 || rank == 7)) return null;
                if (piece == 'p' && (rank == 0 || rank == 7)) return null;
            }
        }
        if (whiteKings != 1 || blackKings != 1) return null;
        return new BoardObservation(squares, whiteAtBottom, "chesscom-accessibility", timestampMs);
    }

    private static NodeSnapshot findBoard(List<NodeSnapshot> nodes) {
        NodeSnapshot best = null;
        long bestArea = 0;
        for (NodeSnapshot node : nodes) {
            if (!node.isBoardNode()) continue;
            int width = node.width();
            int height = node.height();
            if (width < 100 || height < 100) continue;
            if (Math.abs(width - height) > width * 0.15) continue;
            long area = (long) width * height;
            if (area > bestArea) { bestArea = area; best = node; }
        }
        return best;
    }

    private static Integer indexOfSquare(NodeSnapshot node, String normalized, NodeSnapshot board,
                                         boolean whiteAtBottom) {
        Matcher square = SQUARE.matcher(normalized);
        if (square.find()) {
            int file = square.group(1).charAt(0) - 'a';
            int rank = square.group(2).charAt(0) - '1';
            return (7 - rank) * 8 + file;
        }
        Matcher hint = CELL_HINT.matcher(normalized);
        if (hint.find() && board != null) {
            int file = hint.group(1).charAt(0) - '1';
            int rank = hint.group(2).charAt(0) - '1';
            if (!whiteAtBottom) { file = 7 - file; rank = 7 - rank; }
            return rank * 8 + file;
        }
        if (board == null) return null;
        int cellWidth = board.width() / 8;
        int cellHeight = board.height() / 8;
        if (cellWidth <= 0 || cellHeight <= 0) return null;
        int file = (node.centerX() - board.left()) / cellWidth;
        int rankFromTop = (node.centerY() - board.top()) / cellHeight;
        if (file < 0 || file > 7 || rankFromTop < 0 || rankFromTop > 7) return null;
        if (whiteAtBottom) {
            return rankFromTop * 8 + file;
        }
        return (7 - rankFromTop) * 8 + (7 - file);
    }

    private static String normalize(String raw) {
        return raw.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ')
                .replaceAll("\\s+", " ").trim();
    }

    private static Character pieceOf(String normalized) {
        boolean white = normalized.contains("white") || normalized.contains(" w ");
        boolean black = normalized.contains("black") || normalized.contains(" b ");
        if (white == black) return null;
        int pieceIndex = -1;
        for (int i = 0; i < PIECES.length; i++) {
            if (normalized.contains(PIECES[i])) { pieceIndex = i; break; }
        }
        if (pieceIndex < 0) return null;
        return white ? WHITE[pieceIndex] : BLACK[pieceIndex];
    }
}
