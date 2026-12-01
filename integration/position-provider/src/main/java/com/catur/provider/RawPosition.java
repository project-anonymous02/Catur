package com.catur.provider;

public record RawPosition(String text, String source, boolean metadataComplete) {
    public RawPosition {
        if (text == null || source == null) throw new IllegalArgumentException("text and source are required");
    }
}
