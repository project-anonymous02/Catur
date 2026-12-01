package com.catur.provider;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ShareTextPositionProvider implements PositionProvider {
    private static final Pattern FEN = Pattern.compile(
            "[rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7}\\s+[wb]\\s+[KQkq-]+\\s+(?:[a-h][36]|-)\\s+\\d+\\s+\\d+");
    private static final Pattern UCI = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");
    private static final int MAX_LENGTH = 200_000;

    private final String subject;
    private final String text;
    private final String mimeType;

    public ShareTextPositionProvider(String subject, String text, String mimeType) {
        this.subject = subject == null ? "" : subject;
        this.text = text == null ? "" : text;
        this.mimeType = mimeType == null ? "text/plain" : mimeType;
    }

    @Override public String name() { return "share-intent"; }

    @Override public RawPosition provide() {
        if (text.length() > MAX_LENGTH) throw new IllegalArgumentException("Shared text too large");
        String candidate = extract();
        if (candidate.isEmpty()) throw new IllegalArgumentException("No FEN, PGN or UCI sequence in shared text");
        return new RawPosition(candidate, name() + ":" + mimeType, true);
    }

    private String extract() {
        Matcher fen = FEN.matcher(text);
        if (fen.find()) return fen.group();
        if (text.contains("[") && text.contains("]")) return text.trim();
        List<String> uci = new ArrayList<>();
        for (String token : text.trim().split("\\s+")) {
            if (UCI.matcher(token).matches()) uci.add(token);
            else if (!token.matches("\\d+\\.{1,3}|1-0|0-1|1/2-1/2|\\*")) return "";
        }
        return uci.isEmpty() ? "" : String.join(" ", uci);
    }
}
