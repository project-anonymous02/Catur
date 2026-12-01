package com.catur.android;

import java.util.List;

import com.catur.chess.Fen;
import com.catur.chess.PositionManager;
import com.catur.normalizer.PositionNormalizer;
import com.catur.provider.RawPosition;

public final class ChessComPositionAdapter {
    public record AdaptedPosition(Fen fen, PositionManager manager, PositionNormalizer.Kind kind,
                                  String source, boolean metadataComplete) {}

    public static AdaptedPosition adapt(SharedContent content) {
        return adaptProvider(ChessComAndroidProvider.fromShare(content));
    }

    public static AdaptedPosition adaptBoard(BoardObservation observation, PositionSyncController sync) {
        if (observation == null) {
            if (sync != null) sync.reject("No board information available");
            throw new IllegalArgumentException("No board information available");
        }
        ChessComAndroidProvider provider = ChessComAndroidProvider.fromBoard(observation);
        AdaptedPosition adapted = adaptProvider(provider);
        if (sync != null) sync.accept(observation);
        return adapted;
    }

    public static AdaptedPosition adaptFile(byte[] bytes, String name) {
        return adaptProvider(ChessComAndroidProvider.fromFile(bytes, name));
    }

    public static AdaptedPosition adaptManual(String text) {
        return adaptProvider(ChessComAndroidProvider.fromManual(text));
    }

    private static AdaptedPosition adaptProvider(ChessComAndroidProvider provider) {
        RawPosition raw = provider.provide();
        PositionNormalizer.Normalized normalized = PositionNormalizer.normalize(raw);
        if (!normalized.metadataComplete()) {
            PositionNormalizer.validatePlacement(normalized.fen().placement());
        }
        PositionManager manager = new PositionManager(normalized.fen());
        return new AdaptedPosition(normalized.fen(), manager, normalized.kind(), raw.source(),
                normalized.metadataComplete());
    }
}
