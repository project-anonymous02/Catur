package com.catur.uci;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UciParser {
    private static final Pattern MOVE = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");
    private static final Pattern SPACE = Pattern.compile("\\s+");

    private UciParser() {}

    public static UciInfo parseInfo(String line) {
        if (line == null || !line.startsWith("info ")) return null;
        String[] tokens = SPACE.split(line.trim());
        if (tokens.length < 2 || !tokens[0].equals("info")) return null;
        int depth = 0;
        int seldepth = 0;
        int multipv = 1;
        String score = null;
        Integer centipawns = null;
        long nodes = 0;
        long nps = 0;
        List<String> pv = new ArrayList<>();
        for (int i = 1; i < tokens.length; i++) {
            String token = tokens[i];
            switch (token) {
                case "depth":
                    Integer d = integer(tokens, i + 1);
                    if (d == null || d <= 0) return null;
                    depth = d;
                    break;
                case "seldepth":
                    Integer sd = integer(tokens, i + 1);
                    if (sd == null || sd < 0) return null;
                    seldepth = sd;
                    break;
                case "multipv":
                    Integer mp = integer(tokens, i + 1);
                    if (mp == null || mp < 1 || mp > 256) return null;
                    multipv = mp;
                    break;
                case "score":
                    String kind = tokens.length > i + 1 ? tokens[i + 1] : null;
                    Integer value = integer(tokens, i + 2);
                    if (("cp".equals(kind) || "mate".equals(kind)) && value != null) {
                        score = kind + " " + value;
                        centipawns = "cp".equals(kind) ? value
                                : (value >= 0 ? 100_000 - Math.min(value, 99_999)
                                : -100_000 - Math.max(value, -99_999));
                    }
                    break;
                case "nodes":
                    Long parsedNodes = longValue(tokens, i + 1);
                    if (parsedNodes == null) return null;
                    nodes = parsedNodes;
                    break;
                case "nps":
                    Long parsedNps = longValue(tokens, i + 1);
                    if (parsedNps == null) return null;
                    nps = parsedNps;
                    break;
                case "pv":
                    for (int j = i + 1; j < tokens.length; j++) {
                        Matcher matcher = MOVE.matcher(tokens[j]);
                        if (!matcher.matches()) break;
                        pv.add(tokens[j].toLowerCase());
                    }
                    i = tokens.length;
                    break;
                default:
                    break;
            }
        }
        if (depth == 0 && score == null && pv.isEmpty()) return null;
        return new UciInfo(depth, seldepth, score, centipawns, nodes, nps, multipv, pv);
    }

    public static BestMove parseBestMove(String line) {
        if (line == null) return null;
        String[] tokens = SPACE.split(line.trim());
        if (tokens.length < 2 || !"bestmove".equals(tokens[0])) return null;
        String best = tokens[1];
        if (!best.equals("(none)") && !MOVE.matcher(best).matches()) return null;
        String ponder = null;
        for (int i = 2; i < tokens.length - 1; i++) {
            if ("ponder".equals(tokens[i])) {
                String candidate = tokens[i + 1];
                if (!MOVE.matcher(candidate).matches()) return null;
                ponder = candidate.toLowerCase();
            }
        }
        return new BestMove(best.toLowerCase(), ponder);
    }

    public static boolean isToken(String line, String token) {
        return line != null && line.trim().equals(token);
    }

    private static Integer integer(String[] tokens, int index) {
        if (index >= tokens.length) return null;
        try { return Integer.parseInt(tokens[index]); }
        catch (NumberFormatException e) { return null; }
    }

    private static Long longValue(String[] tokens, int index) {
        if (index >= tokens.length) return null;
        try { return Long.parseLong(tokens[index]); }
        catch (NumberFormatException e) { return null; }
    }

    public static final class BestMove {
        public final String move;
        public final String ponder;
        public BestMove(String move, String ponder) { this.move = move; this.ponder = ponder; }
    }
}
