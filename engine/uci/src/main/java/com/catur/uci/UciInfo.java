package com.catur.uci;

import java.util.Collections;
import java.util.List;

public final class UciInfo {
    private final int depth;
    private final int seldepth;
    private final String score;
    private final Integer scoreCentipawns;
    private final long nodes;
    private final long nps;
    private final int multipv;
    private final List<String> principalVariation;

    public UciInfo(int depth, int seldepth, String score, Integer scoreCentipawns,
                   long nodes, long nps, int multipv, List<String> principalVariation) {
        this.depth = depth;
        this.seldepth = seldepth;
        this.score = score;
        this.scoreCentipawns = scoreCentipawns;
        this.nodes = nodes;
        this.nps = nps;
        this.multipv = multipv;
        this.principalVariation = principalVariation == null
                ? Collections.emptyList() : Collections.unmodifiableList(principalVariation);
    }

    public int depth() { return depth; }
    public int seldepth() { return seldepth; }
    public String score() { return score; }
    public Integer scoreCentipawns() { return scoreCentipawns; }
    public long nodes() { return nodes; }
    public long nps() { return nps; }
    public int multipv() { return multipv; }
    public List<String> principalVariation() { return principalVariation; }
    public String bestMove() { return principalVariation.isEmpty() ? null : principalVariation.get(0); }

    @Override public String toString() {
        return "UciInfo{depth=" + depth + ", seldepth=" + seldepth + ", score=" + score
                + ", nodes=" + nodes + ", nps=" + nps + ", multipv=" + multipv
                + ", pv=" + principalVariation + "}";
    }
}
