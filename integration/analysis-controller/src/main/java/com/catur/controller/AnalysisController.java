package com.catur.controller;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import com.catur.engine.AnalysisResult;
import com.catur.engine.EngineManager;
import com.catur.normalizer.PositionNormalizer;
import com.catur.provider.PositionProvider;
import com.catur.provider.RawPosition;

public final class AnalysisController {
    private final EngineManager engine;
    private final AtomicLong generation = new AtomicLong();

    public AnalysisController(EngineManager engine) {
        this.engine = Objects.requireNonNull(engine, "engine");
    }

    public void analyze(PositionProvider provider, int depth, long movetimeMs, int multipv,
                        EngineManager.Callback callback) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(callback, "callback");
        long token = generation.incrementAndGet();
        RawPosition raw;
        try {
            raw = provider.provide();
        } catch (RuntimeException e) {
            callback.onResult(AnalysisResult.failure("", "Position provider failed: " + e.getMessage()));
            return;
        }
        PositionNormalizer.Normalized normalized;
        try {
            normalized = PositionNormalizer.normalize(raw);
        } catch (RuntimeException e) {
            callback.onResult(AnalysisResult.failure("", "Position normalization failed: " + e.getMessage()));
            return;
        }
        String fen = normalized.fenText();
        if (!normalized.fen().metadataComplete()) {
            callback.onResult(AnalysisResult.failure(fen,
                    "Incomplete metadata: exact analysis requires castling, en passant and move counters"));
            return;
        }
        engine.analyze(fen, depth, movetimeMs, multipv,
                result -> { if (generation.get() == token) callback.onResult(result); });
    }

    public void cancel() {
        generation.incrementAndGet();
        engine.stop();
    }

    public long generation() { return generation.get(); }
}
