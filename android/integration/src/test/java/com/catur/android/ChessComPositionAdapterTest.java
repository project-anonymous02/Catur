package com.catur.android;

import com.catur.tests.TestSupport;

public final class ChessComPositionAdapterTest {
    public static void main(String[] args) {
        adaptSharedPgn();
        adaptSharedFen();
        adaptBoardObservation();
        adaptFileAndManual();
        normalizeRejectsInvalidPlacement();
        System.exit(TestSupport.summary("ChessComPositionAdapterTest"));
    }

    private static void adaptSharedPgn() {
        SharedContent content = SharedContent.text(SharedContent.ACTION_SEND, "text/plain",
                "1. e4 e5 2. Nf3 Nc6 *", "com.chess");
        ChessComPositionAdapter.AdaptedPosition adapted = ChessComPositionAdapter.adapt(content);
        TestSupport.check(adapted.metadataComplete(), "PGN replay preserves metadata");
        TestSupport.equal(adapted.fen().fullmoveNumber(), 3, "PGN adapter fullmove");
        TestSupport.equal(adapted.manager().legalMoves().size() > 0, true, "PositionManager usable");
    }

    private static void adaptSharedFen() {
        String fen = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";
        SharedContent content = SharedContent.text(SharedContent.ACTION_SEND, "text/plain", fen, "com.chess");
        ChessComPositionAdapter.AdaptedPosition adapted = ChessComPositionAdapter.adapt(content);
        TestSupport.equal(adapted.fen().toFen(), fen, "FEN preserved through adapter");
        TestSupport.check(adapted.manager().legalMoves().contains("e1g1"), "castling available in manager");
    }

    private static void adaptBoardObservation() {
        BoardObservation observation = ChessComAndroidProviderTest.fullBoardObservation();
        PositionSyncController sync = new PositionSyncController();
        ChessComPositionAdapter.AdaptedPosition adapted =
                ChessComPositionAdapter.adaptBoard(observation, sync);
        TestSupport.check(!adapted.metadataComplete(), "board observation labelled incomplete");
        TestSupport.check(sync.status().connected(), "sync controller updated");
        TestSupport.equal(adapted.manager().legalMoves().size(), 20, "starting board has 20 moves");
    }

    private static void adaptFileAndManual() {
        byte[] file = "1. d4 d5 2. c4 *".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ChessComPositionAdapter.AdaptedPosition fromFile = ChessComPositionAdapter.adaptFile(file, "game.pgn");
        TestSupport.equal(fromFile.fen().fullmoveNumber(), 2, "file import replayed");
        String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        ChessComPositionAdapter.AdaptedPosition manual = ChessComPositionAdapter.adaptManual(fen);
        TestSupport.equal(manual.fen().toFen(), fen, "manual import preserved");
    }

    private static void normalizeRejectsInvalidPlacement() {
        String[] invalid = {
                "8/8/8/8/8/8/8 w - - 0 1",
                "9/8/8/8/8/8/8/8 w - - 0 1",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0"
        };
        for (String text : invalid) {
            try {
                ChessComPositionAdapter.adaptManual(text);
                TestSupport.check(false, "invalid placement accepted: " + text);
            } catch (RuntimeException expected) {
                TestSupport.check(true, "invalid placement rejected");
            }
        }
    }
}
