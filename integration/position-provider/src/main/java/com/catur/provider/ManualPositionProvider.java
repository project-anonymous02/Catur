package com.catur.provider;

import java.util.Objects;

public final class ManualPositionProvider implements PositionProvider {
    private final String text;
    private final boolean metadataComplete;

    public ManualPositionProvider(String text, boolean metadataComplete) {
        this.text = Objects.requireNonNull(text, "text");
        this.metadataComplete = metadataComplete;
    }

    @Override public String name() { return "manual"; }
    @Override public RawPosition provide() { return new RawPosition(text, name(), metadataComplete); }
}
