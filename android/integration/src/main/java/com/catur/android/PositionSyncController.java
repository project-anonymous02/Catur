package com.catur.android;

import java.util.Objects;

public final class PositionSyncController {
    public enum Event { NEW_POSITION, DUPLICATE, INVALID, DISCONNECTED }
    public enum State { DISABLED, WAITING, CONNECTED, DISCONNECTED }

    private State state = State.DISABLED;
    private String lastKey = "";
    private String lastFen = "";
    private long lastSyncMs;
    private String lastError = "";

    public synchronized Event accept(BoardObservation observation) {
        if (observation == null) {
            lastError = "No board information available";
            state = State.WAITING;
            return Event.INVALID;
        }
        String key = observation.key();
        if (key.equals(lastKey)) {
            return Event.DUPLICATE;
        }
        lastKey = key;
        lastFen = observation.toPartialFen();
        lastSyncMs = observation.timestampMs();
        lastError = "";
        state = State.CONNECTED;
        return Event.NEW_POSITION;
    }

    public synchronized void reject(String reason) {
        lastError = reason == null ? "Invalid position" : reason;
        state = State.WAITING;
    }

    public synchronized void onServiceConnected() {
        state = State.WAITING;
        lastError = "";
    }

    public synchronized Event onServiceDisconnected() {
        state = State.DISCONNECTED;
        lastError = "Accessibility service disconnected";
        return Event.DISCONNECTED;
    }

    public synchronized void onServiceDisabled() {
        state = State.DISABLED;
        lastError = "Accessibility service disabled";
    }

    public synchronized IntegrationStatus status() {
        return new IntegrationStatus(state, lastFen, !lastFen.isEmpty() ? isComplete(lastFen) : false,
                lastSyncMs, lastError, "chesscom-android");
    }

    public synchronized void reset() {
        state = State.DISABLED;
        lastKey = "";
        lastFen = "";
        lastSyncMs = 0L;
        lastError = "";
    }

    private static boolean isComplete(String fen) {
        String[] fields = fen.trim().split("\\s+");
        if (fields.length != 6) return false;
        return !fields[2].equals("-") || !fields[3].equals("-") || !fields[4].equals("0") || !fields[5].equals("1");
    }

    public record IntegrationStatus(State state, String fen, boolean metadataComplete,
                                    long lastSyncMs, String error, String channel) {
        public IntegrationStatus {
            Objects.requireNonNull(state);
            fen = fen == null ? "" : fen;
            error = error == null ? "" : error;
        }
        public boolean connected() { return state == State.CONNECTED; }
    }
}
