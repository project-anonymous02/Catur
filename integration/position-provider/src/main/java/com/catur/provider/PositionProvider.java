package com.catur.provider;

import java.util.Objects;

public interface PositionProvider {
    String name();
    RawPosition provide();

    static PositionProvider manual(String text, boolean metadataComplete) {
        return new ManualPositionProvider(text, metadataComplete);
    }
}
