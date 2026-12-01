package com.catur.normalizer;

import java.util.ArrayList;
import java.util.List;

import com.catur.chess.Fen;
import com.catur.chess.PgnDocument;
import com.catur.provider.RawPosition;

public final class PositionNormalizer {
    private static final int MAX_LENGTH = 200_000;
    private static final String UCI_PATTERN = "[a-h][1-8][a-h][1-8][qrbn]?";

    public enum Kind { FEN, PGN, UCI_SEQUENCE }

    public record Normalized(Fen fen, Kind kind, String source) {
        public String fenText() { return fen.toFen(); }
    }

    public static Normalized normalize(RawPosition raw) {
        String text = raw.text().trim();
        if (text.isEmpty()) throw new IllegalArgumentException("Empty position");
        if (text.length() > MAX_LENGTH) throw new IllegalArgumentException("Position exceeds size limit");
        String[] fields = text.split("\\s+");
        if (fields.length == 6 && fields[0].contains("/")) {
            return new Normalized(Fen.parse(text, raw.metadataComplete()), Kind.FEN, raw.source());
        }
        boolean allUci = true;
        for (String token : fields) {
            if (!token.matches(UCI_PATTERN)) { allUci = false; break; }
        }
        if (allUci) {
            List<String> moves = new ArrayList<>();
            for (String token : fields) moves.add(token.toLowerCase());
            PgnDocument replay = PgnDocument.replayUci(Fen.START.toFen(), moves);
            return new Normalized(replay.finalFen(), Kind.UCI_SEQUENCE, raw.source());
        }
        boolean sanLike = false;
        for (String token : fields) {
            if (token.matches("\\d+\\.{1,3}|[KQRBNkqrbn]?[a-h]?[1-8]?x?[a-h][1-8][=KQRBNkqrbn]?[+#!?]*|O-O|O-O-O|0-0|0-0-0|1-0|0-1|1/2-1/2|\\*")) {
                sanLike = true;
                break;
            }
        }
        if (text.contains("[") && text.contains("]") || sanLike) {
            PgnDocument document = PgnDocument.parse(text);
            return new Normalized(document.finalFen(), Kind.PGN, raw.source());
        }
        throw new IllegalArgumentException("Unrecognized position format");
    }
}
