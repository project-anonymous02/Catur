package com.catur.chess;

import com.catur.tests.TestSupport;

public final class ChessCoreTest {
    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static void main(String[] args) {
        initialPosition();
        moveValidation();
        castling();
        enPassant();
        promotion();
        checkmateAndStalemate();
        pgnAndUciReplay();
        invalidFen();
        System.exit(TestSupport.summary("ChessCoreTest"));
    }

    private static void initialPosition() {
        Fen fen = Fen.parse(START);
        TestSupport.equal(fen.toFen(), START, "initial FEN roundtrip");
        TestSupport.equal(new BoardState(fen).legalMoves().size(), 20, "initial legal move count");
        TestSupport.check(new BoardState(fen).legalMoves().contains("e2e4"), "e2e4 is legal");
    }

    private static void moveValidation() {
        BoardState board = new BoardState(Fen.parse(START));
        TestSupport.check(!board.apply("e2e5"), "e2e5 rejected");
        TestSupport.check(!board.apply("e9e4"), "invalid square rejected");
        TestSupport.check(board.apply("e2e4"), "e2e4 applied");
        TestSupport.equal(board.toFen().activeColor(), "b", "side flips after e4");
        TestSupport.equal(board.toFen().enPassant(), "e3", "double push sets ep target");
        TestSupport.check(board.apply("e7e5"), "e7e5 applied");
        TestSupport.equal(board.toFen().fullmoveNumber(), 2, "fullmove increments after black");
    }

    private static void castling() {
        PositionManager manager = PositionManager.initial();
        for (String move : new String[]{"e2e4", "e7e5", "g1f3", "g8f6", "f1c4", "f8c5"}) {
            TestSupport.check(manager.applyUci(move), "castling setup move " + move);
        }
        TestSupport.check(manager.legalMoves().contains("e1g1"), "white O-O available");
        TestSupport.check(manager.applyUci("e1g1"), "O-O applied");
        TestSupport.equal(manager.pieceAt("g1"), 'K', "king on g1 after castle");
        TestSupport.equal(manager.pieceAt("f1"), 'R', "rook on f1 after castle");
        TestSupport.equal(manager.current().castling(), "kq", "white castling rights removed");
        TestSupport.check(manager.legalMoves().contains("e8g8"), "black O-O available");
    }

    private static void enPassant() {
        Fen fen = Fen.parse("rnbqkbnr/1pp1pppp/p7/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 3");
        BoardState board = new BoardState(fen);
        TestSupport.check(board.legalMoves().contains("e5d6"), "en passant capture is legal");
        TestSupport.check(board.apply("e5d6"), "en passant applied");
        TestSupport.equal(board.pieceAt("d5"), '\0', "captured pawn removed");
        TestSupport.equal(board.pieceAt("d6"), 'P', "capturing pawn on d6");
        TestSupport.equal(board.toFen().enPassant(), "-", "ep target cleared");
    }

    private static void promotion() {
        BoardState board = new BoardState(Fen.parse("4k3/P7/8/8/8/8/8/4K3 w - - 0 1"));
        TestSupport.check(board.legalMoves().contains("a7a8q"), "queen promotion generated");
        TestSupport.check(board.legalMoves().contains("a7a8n"), "knight promotion generated");
        TestSupport.check(board.apply("a7a8q"), "promotion applied");
        TestSupport.equal(board.pieceAt("a8"), 'Q', "promoted queen placed");
    }

    private static void checkmateAndStalemate() {
        BoardState mate = new BoardState(Fen.parse("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3"));
        TestSupport.equal(mate.status(), BoardState.Status.CHECKMATE, "fool's mate detected");
        BoardState stalemate = new BoardState(Fen.parse("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"));
        TestSupport.equal(stalemate.status(), BoardState.Status.STALEMATE, "stalemate detected");
    }

    private static void pgnAndUciReplay() {
        String pgn = "[Event \"Test\"]\n\n1. e4 e5 2. Nf3 Nc6 3. Bb5 *";
        PgnDocument document = PgnDocument.parse(pgn);
        TestSupport.equal(document.uciMoves().size(), 5, "PGN move count");
        TestSupport.equal(document.finalFen().toFen(),
                "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3",
                "PGN final FEN");
        TestSupport.equal(document.headers().get("Event"), "Test", "PGN header parsed");
        PgnDocument uci = PgnDocument.replayUci(START, java.util.List.of("e2e4", "e7e5", "g1f3"));
        TestSupport.equal(uci.finalFen().toFen(),
                "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
                "UCI replay final FEN");
        TestSupport.equal(uci.fenAfterPly().size(), 3, "per-ply FEN snapshots");
    }

    private static void invalidFen() {
        String[] invalid = {
                "8/8/8/8/8/8/8/8 w - - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KKQ - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq e3 0 1",
                "P3k3/8/8/8/8/8/8/4K3 w - - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w - - -1 1"
        };
        for (String fen : invalid) {
            try { Fen.parse(fen); TestSupport.check(false, "invalid FEN accepted: " + fen); }
            catch (IllegalArgumentException expected) { TestSupport.check(true, "invalid FEN rejected"); }
        }
    }
}
