package com.catur.uci;

import com.catur.tests.TestSupport;

public final class UciParserTest {
    public static void main(String[] args) {
        UciInfo info = UciParser.parseInfo(
                "info depth 18 seldepth 24 multipv 2 score cp -42 nodes 123456 nps 98765 pv d2d4 d7d5 c1f4");
        TestSupport.check(info != null, "info line parsed");
        TestSupport.equal(info.depth(), 18, "depth parsed");
        TestSupport.equal(info.seldepth(), 24, "seldepth parsed");
        TestSupport.equal(info.multipv(), 2, "multipv parsed");
        TestSupport.equal(info.score(), "cp -42", "score parsed");
        TestSupport.equal(info.scoreCentipawns(), -42, "centipawn score");
        TestSupport.equal(info.nodes(), 123456L, "nodes parsed");
        TestSupport.equal(info.nps(), 98765L, "nps parsed");
        TestSupport.equal(info.principalVariation().size(), 3, "PV length");
        TestSupport.equal(info.bestMove(), "d2d4", "first PV move");
        UciInfo mate = UciParser.parseInfo("info depth 9 score mate -3 pv e2e4");
        TestSupport.equal(mate.scoreCentipawns(), -99997, "negative mate score mapped outside cp range");
        TestSupport.check(UciParser.parseInfo("info depth nope score cp x") == null, "malformed info rejected");
        TestSupport.check(UciParser.parseInfo("readyok") == null, "non-info line ignored");
        UciParser.BestMove best = UciParser.parseBestMove("bestmove e2e4 ponder e7e5");
        TestSupport.check(best != null, "bestmove parsed");
        TestSupport.equal(best.move, "e2e4", "best move");
        TestSupport.equal(best.ponder, "e7e5", "ponder move");
        TestSupport.check(UciParser.parseBestMove("bestmove not-a-move") == null, "malformed bestmove rejected");
        TestSupport.check(UciParser.isToken("uciok", "uciok"), "uciok token");
        TestSupport.check(!UciParser.isToken("info depth 1", "uciok"), "non-token rejected");
        System.exit(TestSupport.summary("UciParserTest"));
    }
}
