package com.catur.android;

import com.catur.tests.TestSupport;

import java.util.ArrayList;
import java.util.List;

public final class AccessibilityBoardParserTest {
    public static void main(String[] args) {
        descriptionBasedBoard();
        orientationFlip();
        missingInformation();
        ambiguousSquare();
        duplicateAndChangeDetection();
        lifecycle();
        System.exit(TestSupport.summary("AccessibilityBoardParserTest"));
    }

    private static void descriptionBasedBoard() {
        List<NodeSnapshot> nodes = startPositionNodes();
        BoardObservation observation = AccessibilityBoardParser.parse(nodes, true, 42L);
        TestSupport.check(observation != null, "start position recognized from node descriptions");
        TestSupport.equal(observation.toPartialFen().split(" ")[0],
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR", "placement reconstructed");
        TestSupport.equal(observation.pieceCount(), 32, "all pieces placed");
    }

    private static void orientationFlip() {
        NodeSnapshot board = new NodeSnapshot("com.chess.chessboard.view.ChessBoardView",
                "", "", "com.chess", 0, 0, 800, 800);
        NodeSnapshot whiteKing = new NodeSnapshot("android.widget.TextView", "white king", "",
                "com.chess", 440, 740, 460, 760);
        NodeSnapshot blackKing = new NodeSnapshot("android.widget.TextView", "black king", "",
                "com.chess", 440, 40, 460, 60);
        List<NodeSnapshot> nodes = List.of(board, whiteKing, blackKing);
        BoardObservation normal = AccessibilityBoardParser.parse(nodes, true, 1L);
        BoardObservation flipped = AccessibilityBoardParser.parse(nodes, false, 2L);
        TestSupport.check(normal != null, "normal orientation parsed");
        TestSupport.check(flipped != null, "flipped orientation parsed");
        TestSupport.equal(normal.pieceAt("e1"), 'K', "white king on e1 with white at bottom");
        TestSupport.equal(flipped.pieceAt("d8"), 'K', "white king on d8 when flipped");
        TestSupport.equal(flipped.pieceAt("d1"), 'k', "black king on d1 when flipped");
    }

    private static void missingInformation() {
        TestSupport.check(AccessibilityBoardParser.parse(null, true, 0L) == null, "null nodes rejected");
        TestSupport.check(AccessibilityBoardParser.parse(List.of(), true, 0L) == null, "empty nodes rejected");
        List<NodeSnapshot> unrelated = List.of(
                new NodeSnapshot("android.widget.TextView", "Settings", "", "com.chess", 0, 0, 100, 100),
                new NodeSnapshot("android.widget.Button", "New game", "", "com.chess", 100, 0, 200, 100));
        TestSupport.check(AccessibilityBoardParser.parse(unrelated, true, 0L) == null,
                "unrelated nodes produce no position");
        List<NodeSnapshot> oneKing = List.of(new NodeSnapshot("android.widget.TextView",
                "white king e1", "", "com.chess", 0, 0, 10, 10));
        TestSupport.check(AccessibilityBoardParser.parse(oneKing, true, 0L) == null,
                "single king rejected");
    }

    private static void ambiguousSquare() {
        List<NodeSnapshot> nodes = new ArrayList<>(startPositionNodes());
        nodes.add(new NodeSnapshot("android.widget.TextView", "black queen e2", "", "com.chess",
                0, 0, 10, 10));
        TestSupport.check(AccessibilityBoardParser.parse(nodes, true, 0L) == null,
                "conflicting pieces on same square rejected");
    }

    private static void duplicateAndChangeDetection() {
        PositionSyncController sync = new PositionSyncController();
        BoardObservation first = ChessComAndroidProviderTest.fullBoardObservation();
        TestSupport.equal(sync.accept(first), PositionSyncController.Event.NEW_POSITION, "first position new");
        TestSupport.equal(sync.accept(first), PositionSyncController.Event.DUPLICATE, "identical position deduped");
        char[] moved = first.squares().clone();
        moved[12] = 'P';
        moved[20] = 0;
        BoardObservation second = new BoardObservation(moved, true, "test", 2000L);
        TestSupport.equal(sync.accept(second), PositionSyncController.Event.NEW_POSITION, "changed position accepted");
        TestSupport.check(sync.status().connected(), "status connected after valid position");
        TestSupport.check(sync.status().lastSyncMs() == 2000L, "last sync timestamp updated");
    }

    private static void lifecycle() {
        PositionSyncController sync = new PositionSyncController();
        sync.onServiceConnected();
        TestSupport.equal(sync.status().state(), PositionSyncController.State.WAITING, "connection waits for board");
        TestSupport.equal(sync.onServiceDisconnected(), PositionSyncController.Event.DISCONNECTED,
                "disconnect event reported");
        sync.onServiceDisabled();
        TestSupport.equal(sync.status().state(), PositionSyncController.State.DISABLED, "disabled state reported");
        TestSupport.check(!sync.status().connected(), "disabled is not reported as connected");
    }

    private static List<NodeSnapshot> startPositionNodes() {
        List<NodeSnapshot> nodes = new ArrayList<>();
        String[] back = {"r", "n", "b", "q", "k", "b", "n", "r"};
        String[] pawns = {"p", "p", "p", "p", "p", "p", "p", "p"};
        addRank(nodes, back, 8, false);
        addRank(nodes, pawns, 7, false);
        addRank(nodes, pawns, 2, true);
        addRank(nodes, back, 1, true);
        return nodes;
    }

    private static void addRank(List<NodeSnapshot> nodes, String[] pieces, int rank, boolean white) {
        for (int file = 0; file < 8; file++) {
            String name = pieceName(pieces[file]);
            String square = "" + (char) ('a' + file) + rank;
            String color = white ? "white" : "black";
            nodes.add(new NodeSnapshot("android.widget.TextView", color + " " + name + " at " + square,
                    "", "com.chess", 0, 0, 10, 10));
        }
    }

    private static String pieceName(String symbol) {
        switch (Character.toLowerCase(symbol.charAt(0))) {
            case 'p': return "pawn";
            case 'r': return "rook";
            case 'n': return "knight";
            case 'b': return "bishop";
            case 'q': return "queen";
            default: return "king";
        }
    }
}
