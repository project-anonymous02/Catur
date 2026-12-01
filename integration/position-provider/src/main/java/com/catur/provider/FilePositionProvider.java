package com.catur.provider;

import java.nio.charset.StandardCharsets;

public final class FilePositionProvider implements PositionProvider {
    private final byte[] content;
    private final String displayName;

    public FilePositionProvider(byte[] content, String displayName) {
        if (content == null || content.length == 0) throw new IllegalArgumentException("Empty file");
        this.content = content.clone();
        this.displayName = displayName == null ? "file" : displayName;
    }

    @Override public String name() { return "file"; }

    @Override public RawPosition provide() {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.length() > 200_000) throw new IllegalArgumentException("File too large");
        return new RawPosition(text, name() + ":" + displayName, true);
    }
}
