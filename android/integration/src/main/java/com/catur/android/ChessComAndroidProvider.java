package com.catur.android;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.catur.provider.PositionProvider;
import com.catur.provider.RawPosition;

public final class ChessComAndroidProvider implements PositionProvider {
    private static final Pattern FEN = Pattern.compile(
            "[rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7}\\s+[wb]\\s+(?:KQkq|[KQkq-]+)\\s+(?:[a-h][36]|-)\\s+\\d+\\s+\\d+");
    private static final Pattern UCI = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");
    private static final Pattern SAN = Pattern.compile(
            "([KQRBN]?[a-h]?[1-8]?x?[a-h][1-8][=KQRBN]?[+#!?]*|O-O|O-O-O|0-0|0-0-0|\\d+\\.{1,3}|1-0|0-1|1/2-1/2|\\*)");

    private final RawPosition raw;

    private ChessComAndroidProvider(RawPosition raw) { this.raw = raw; }

    @Override public String name() { return "chesscom-android"; }
    @Override public RawPosition provide() { return raw; }

    public static ChessComAndroidProvider fromShare(SharedContent content) {
        if (content == null || !content.hasContent()) {
            throw new IllegalArgumentException("Shared content is empty");
        }
        String text = content.text().trim();
        String extracted = extract(text);
        if (extracted.isEmpty()) {
            throw new IllegalArgumentException("Shared content contains no FEN, PGN or UCI position");
        }
        String source = content.isShare() ? "chesscom-android:share" : "chesscom-android:view";
        if (content.isFromChessApp()) source += ":com.chess";
        return new ChessComAndroidProvider(new RawPosition(extracted, source, !isBoardOnly(extracted)));
    }

    public static ChessComAndroidProvider fromBoard(BoardObservation observation) {
        if (observation == null) throw new IllegalArgumentException("No board observation");
        return new ChessComAndroidProvider(new RawPosition(
                observation.toPartialFen(), "chesscom-android:accessibility", false));
    }

    public static ChessComAndroidProvider fromFile(byte[] bytes, String name) {
        SharedContent content = SharedContent.file(SharedContent.ACTION_VIEW, "application/x-chess-pgn",
                bytes, name, "");
        ChessComAndroidProvider provider = fromShare(content);
        return new ChessComAndroidProvider(new RawPosition(
                provider.raw.text(), "chesscom-android:file:" + name, provider.raw.metadataComplete()));
    }

    public static ChessComAndroidProvider fromManual(String text) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Manual position is empty");
        return new ChessComAndroidProvider(new RawPosition(text.trim(), "manual", !isBoardOnly(text.trim())));
    }

    private static String extract(String text) {
        Matcher fen = FEN.matcher(text);
        if (fen.find()) return fen.group();
        if (text.contains("[") && text.contains("]")) return text;
        String[] tokens = text.split("\\s+");
        StringBuilder moves = new StringBuilder();
        for (String token : tokens) {
            if (UCI.matcher(token).matches() || SAN.matcher(token).matches()) {
                if (!moves.isEmpty()) moves.append(' ');
                moves.append(token);
            }
        }
        return moves.toString();
    }

    private static boolean isBoardOnly(String text) {
        return text.matches("(?s).*\\s-\\s-\\s0\\s1\\s*");
    }
}
