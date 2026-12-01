package com.catur.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import com.catur.uci.EngineTransport;
import com.catur.uci.UciInfo;

public record EngineConfig(
        Supplier<EngineTransport> transportFactory,
        int hashMb,
        int threads,
        long handshakeTimeoutMs,
        long searchTimeoutMs) {

    public EngineConfig {
        if (hashMb < 1 || hashMb > 4096) throw new IllegalArgumentException("Hash must be 1..4096 MB");
        if (threads < 1 || threads > 512) throw new IllegalArgumentException("Threads must be 1..512");
        if (handshakeTimeoutMs < 100 || searchTimeoutMs < 100) {
            throw new IllegalArgumentException("Timeouts must be at least 100 ms");
        }
    }

    public static EngineConfig defaults(Supplier<EngineTransport> factory) {
        return new EngineConfig(factory, 16, 1, 10_000, 30_000);
    }
}
