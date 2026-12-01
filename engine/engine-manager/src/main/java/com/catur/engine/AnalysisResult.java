package com.catur.engine;

import java.util.Collections;
import java.util.List;

import com.catur.uci.UciInfo;

public final class AnalysisResult {
    private final String fen;
    private final boolean success;
    private final String bestMove;
    private final String ponder;
    private final UciInfo bestInfo;
    private final List<UciInfo> infos;
    private final long elapsedMs;
    private final String failureReason;

    private AnalysisResult(String fen, boolean success, String bestMove, String ponder,
                           UciInfo bestInfo, List<UciInfo> infos, long elapsedMs, String failureReason) {
        this.fen = fen;
        this.success = success;
        this.bestMove = bestMove;
        this.ponder = ponder;
        this.bestInfo = bestInfo;
        this.infos = infos == null ? Collections.emptyList() : Collections.unmodifiableList(infos);
        this.elapsedMs = elapsedMs;
        this.failureReason = failureReason;
    }

    public static AnalysisResult success(String fen, String bestMove, String ponder,
                                         UciInfo bestInfo, List<UciInfo> infos, long elapsedMs) {
        return new AnalysisResult(fen, true, bestMove, ponder, bestInfo, infos, elapsedMs, null);
    }

    public static AnalysisResult failure(String fen, String reason) {
        return new AnalysisResult(fen, false, null, null, null, Collections.emptyList(), 0, reason);
    }

    public String fen() { return fen; }
    public boolean success() { return success; }
    public String bestMove() { return bestMove; }
    public String ponder() { return ponder; }
    public UciInfo bestInfo() { return bestInfo; }
    public List<UciInfo> infos() { return infos; }
    public long elapsedMs() { return elapsedMs; }
    public String failureReason() { return failureReason; }

    @Override public String toString() {
        return success
                ? "AnalysisResult{best=" + bestMove + ", ponder=" + ponder + ", info=" + bestInfo
                + ", lines=" + infos.size() + ", ms=" + elapsedMs + "}"
                : "AnalysisResult{FAILED: " + failureReason + "}";
    }
}
