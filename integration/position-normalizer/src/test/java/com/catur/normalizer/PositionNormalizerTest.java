package com.catur.normalizer;

import com.catur.chess.Fen;
import com.catur.engine.AnalysisResult;
import com.catur.engine.EngineConfig;
import com.catur.engine.EngineManager;
import com.catur.engine.EngineManagerTest;
import com.catur.controller.AnalysisController;
import com.catur.provider.ManualPositionProvider;
import com.catur.provider.ShareTextPositionProvider;
import com.catur.tests.TestSupport;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class PositionNormalizerTest {
    public static void main(String[] args) throws Exception {
        fenInput();
        pgnInput();
        uciInput();
        shareTextInput();
        incompleteMetadataRejectedByController();
        System.exit(TestSupport.summary("PositionNormalizerTest"));
    }

    private static void fenInput() {
        String fen = Fen.START.toFen();
        PositionNormalizer.Normalized normalized = PositionNormalizer.normalize(
                new com.catur.provider.RawPosition(fen, "test", true));
        TestSupport.equal(normalized.kind(), PositionNormalizer.Kind.FEN, "FEN kind detected");
        TestSupport.equal(normalized.fenText(), fen, "FEN preserved");
    }

    private static void pgnInput() {
        String pgn = "1. e4 e5 2. Nf3 Nc6 *";
        PositionNormalizer.Normalized normalized = PositionNormalizer.normalize(
                new com.catur.provider.RawPosition(pgn, "test", true));
        TestSupport.equal(normalized.kind(), PositionNormalizer.Kind.PGN, "PGN kind detected");
        TestSupport.equal(normalized.fen().fullmoveNumber(), 3, "PGN replay fullmove");
    }

    private static void uciInput() {
        PositionNormalizer.Normalized normalized = PositionNormalizer.normalize(
                new com.catur.provider.RawPosition("e2e4 e7e5 g1f3", "test", true));
        TestSupport.equal(normalized.kind(), PositionNormalizer.Kind.UCI_SEQUENCE, "UCI kind detected");
        TestSupport.equal(normalized.fen().activeColor(), "b", "UCI replay side to move");
    }

    private static void shareTextInput() {
        ShareTextPositionProvider provider = new ShareTextPositionProvider(
                "Chess.com game",
                "Check this position: " + Fen.START.toFen() + " good luck",
                "text/plain");
        TestSupport.check(provider.name().equals("share-intent"), "share provider name");
        PositionNormalizer.Normalized normalized = PositionNormalizer.normalize(provider.provide());
        TestSupport.equal(normalized.fenText(), Fen.START.toFen(), "FEN extracted from shared text");
    }

    private static void incompleteMetadataRejectedByController() throws Exception {
        EngineManager manager = new EngineManager(EngineConfig.defaults(
                () -> new EngineManagerTest.ScriptedTransport()));
        AnalysisController controller = new AnalysisController(manager);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<AnalysisResult> holder = new AtomicReference<>();
        controller.analyze(new ManualPositionProvider(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w - - 0 1", false),
                8, 0, 1, result -> { holder.set(result); latch.countDown(); });
        TestSupport.check(latch.await(5, TimeUnit.SECONDS), "controller callback delivered");
        TestSupport.check(!holder.get().success(), "incomplete metadata rejected");
        TestSupport.check(holder.get().failureReason().contains("Incomplete metadata"), "rejection reason");
        manager.close();
    }
}
