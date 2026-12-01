package com.catur.android;

public final class IntegrationStateStore {
    private static final IntegrationStateStore INSTANCE = new IntegrationStateStore();

    private volatile ChessComPositionAdapter.AdaptedPosition lastPosition;
    private volatile String lastError = "";
    private volatile long lastUpdateMs;
    private volatile String lastChannel = "";
    private volatile PositionSyncController.IntegrationStatus syncStatus;

    private IntegrationStateStore() {}

    public static IntegrationStateStore instance() { return INSTANCE; }

    public synchronized void publish(ChessComPositionAdapter.AdaptedPosition position) {
        lastPosition = position;
        lastError = "";
        lastUpdateMs = System.currentTimeMillis();
        lastChannel = position == null ? "" : position.source();
    }

    public synchronized void fail(String message) {
        lastError = message == null ? "" : message;
        lastUpdateMs = System.currentTimeMillis();
    }

    public synchronized void publishStatus(PositionSyncController.IntegrationStatus status) {
        syncStatus = status;
        lastUpdateMs = System.currentTimeMillis();
    }

    public PositionSyncController.IntegrationStatus syncStatus() { return syncStatus; }

    public ChessComPositionAdapter.AdaptedPosition lastPosition() { return lastPosition; }
    public String lastError() { return lastError; }
    public long lastUpdateMs() { return lastUpdateMs; }
    public String lastChannel() { return lastChannel; }

    public synchronized void clear() {
        lastPosition = null;
        lastError = "";
        lastUpdateMs = 0L;
        lastChannel = "";
        syncStatus = null;
    }
}
