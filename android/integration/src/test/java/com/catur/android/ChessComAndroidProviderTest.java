package com.catur.android;

import com.catur.tests.TestSupport;

import java.nio.charset.StandardCharsets;

public final class ChessComAndroidProviderTest {
    public static void main(String[] args) {
        sharePgn();
        shareFen();
        fileImport();
        malformedInput();
        incompleteMetadata();
        System.exit(TestSupport.summary("ChessComAndroidProviderTest"));
    }

    private static void sharePgn() {
        SharedContent content = SharedContent.text(SharedContent.ACTION_SEND, "text/plain",
                "[Event \"Chess.com app\"]\n1. e4 e5 2. Nf3 Nc6 *", "com.chess");
        ChessComAndroidProvider provider = ChessComAndroidProvider.fromShare(content);
        TestSupport.check(provider.name().equals("chesscom-android"), "provider name");
        TestSupport.check(provider.provide().source().contains("com.chess"), "origin recorded");
        TestSupport.check(provider.provide().text().contains("1. e4"), "PGN preserved");
    }

    private static void shareFen() {
        String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        SharedContent content = SharedContent.text(SharedContent.ACTION_SEND, "text/plain",
                "Position from Chess.com: " + fen, "com.chess");
        ChessComAndroidProvider provider = ChessComAndroidProvider.fromShare(content);
        TestSupport.equal(provider.provide().text(), fen, "FEN extracted from shared text");
        TestSupport.check(provider.provide().metadataComplete(), "FEN marked complete");
    }

    private static void fileImport() {
        String pgn = "1. d4 d5 2. c4 *";
        byte[] bytes = pgn.getBytes(StandardCharsets.UTF_8);
        ChessComAndroidProvider provider = ChessComAndroidProvider.fromFile(bytes, "game.pgn");
        TestSupport.check(provider.provide().source().contains("file:game.pgn"), "file source recorded");
        TestSupport.check(provider.provide().text().equals(pgn), "file content preserved");
    }

    private static void malformedInput() {
        String[] bad = {"", "hello world", "not a chess position at all"};
        for (String text : bad) {
            try {
                ChessComAndroidProvider.fromShare(SharedContent.text(
                        SharedContent.ACTION_SEND, "text/plain", text, "com.chess"));
                TestSupport.check(false, "malformed share accepted: " + text);
            } catch (IllegalArgumentException expected) {
                TestSupport.check(true, "malformed share rejected");
            }
        }
        try {
            ChessComAndroidProvider.fromFile(new byte[300_001], "big.pgn");
            TestSupport.check(false, "oversized file accepted");
        } catch (IllegalArgumentException expected) {
            TestSupport.check(true, "oversized file rejected");
        }
    }

    private static void incompleteMetadata() {
        BoardObservation observation = fullBoardObservation();
        ChessComAndroidProvider provider = ChessComAndroidProvider.fromBoard(observation);
        TestSupport.check(!provider.provide().metadataComplete(), "board-only FEN marked incomplete");
        TestSupport.check(provider.provide().text().endsWith("w - - 0 1"), "no metadata fabricated");
    }

    static BoardObservation fullBoardObservation() {
        char[] squares = new char[64];
        String back = "rnbqkbnr";
        String pawns = "pppppppp";
        for (int file = 0; file < 8; file++) squares[file] = back.charAt(file);
        for (int file = 0; file < 8; file++) squares[8 + file] = pawns.charAt(file);
        for (int file = 0; file < 8; file++) squares[48 + file] = "PPPPPPPP".charAt(file);
        for (int file = 0; file < 8; file++) squares[56 + file] = "RNBQKBNR".charAt(file);
        return new BoardObservation(squares, true, "test", 1000L);
    }
}
