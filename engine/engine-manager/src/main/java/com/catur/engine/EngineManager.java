package com.catur.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import com.catur.chess.Fen;
import com.catur.uci.EngineTransport;
import com.catur.uci.UciInfo;
import com.catur.uci.UciParser;

public final class EngineManager implements AutoCloseable {
    private final Supplier<EngineTransport> transportFactory;
    private final int hashMb;
    private final int threads;
    private final long handshakeTimeoutMs;
    private final long searchTimeoutMs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "catur-engine-worker");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong generation = new AtomicLong();
    private final Object lock = new Object();

    private volatile EngineTransport transport;
    private volatile boolean initialized;
    private volatile boolean searching;
    private volatile boolean closed;
    private volatile String lastError;

    public EngineManager(EngineConfig config) {
        this.transportFactory = Objects.requireNonNull(config.transportFactory());
        this.hashMb = config.hashMb();
        this.threads = config.threads();
        this.handshakeTimeoutMs = config.handshakeTimeoutMs();
        this.searchTimeoutMs = config.searchTimeoutMs();
    }

    public interface Callback { void onResult(AnalysisResult result); }

    public void initialize() {
        synchronized (lock) {
            if (closed) throw new IllegalStateException("Engine manager is closed");
            if (initialized) return;
            EngineTransport created = transportFactory.get();
            transport = created;
            try {
                waitForHandshake(created);
                created.send("setoption name Hash value " + hashMb);
                created.send("setoption name Threads value " + threads);
                created.send("isready");
                waitForToken(created, "readyok");
                initialized = true;
                lastError = null;
            } catch (Exception e) {
                lastError = e.getMessage();
                closeTransport();
                throw new IllegalStateException("UCI handshake failed: " + e.getMessage(), e);
            }
        }
    }

    private void waitForHandshake(EngineTransport t) throws Exception {
        t.send("uci");
        waitForToken(t, "uciok");
    }

    private void waitForToken(EngineTransport t, String token) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(handshakeTimeoutMs);
        int lines = 0;
        while (System.nanoTime() < deadline && lines++ < 20_000) {
            String line = readWithTimeout(t, Math.max(1, handshakeTimeoutMs));
            if (UciParser.isToken(line, token)) return;
        }
        throw new IllegalStateException("Timed out waiting for " + token);
    }

    private String readWithTimeout(EngineTransport t, long timeoutMs) throws Exception {
        LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        Thread reader = new Thread(() -> {
            try { queue.offer(t.readLine()); }
            catch (Exception e) { queue.offer("__ERROR__" + e.getMessage()); }
        }, "catur-uci-reader");
        reader.setDaemon(true);
        reader.start();
        String line = queue.poll(timeoutMs, TimeUnit.MILLISECONDS);
        if (line == null) {
            reader.interrupt();
            throw new IllegalStateException("Engine response timeout");
        }
        if (line.startsWith("__ERROR__")) throw new IllegalStateException(line.substring(9));
        return line;
    }

    public void analyze(String fen, int depth, long movetimeMs, int multipv, Callback callback) {
        if (fen == null) throw new IllegalArgumentException("FEN is required");
        Fen.parse(fen);
        if (depth < 1 || depth > 40) throw new IllegalArgumentException("Depth must be 1..40");
        if (movetimeMs < 0 || movetimeMs > 300_000) throw new IllegalArgumentException("Invalid movetime");
        if (multipv < 1 || multipv > 256) throw new IllegalArgumentException("MultiPV must be 1..256");
        Objects.requireNonNull(callback, "Callback is required");
        synchronized (lock) {
            if (closed) { callback.onResult(AnalysisResult.failure(fen, "Engine closed")); return; }
        }
        long requestId = generation.incrementAndGet();
        synchronized (lock) {
            // Stop old search without incrementing generation a second time.
            if (searching) requestStop();
        }
        executor.submit(() -> {
            // Obsolete requests must not publish a failure over the latest UI.
            if (closed || requestId != generation.get()) return;
            AnalysisResult result = runAnalysis(requestId, fen, depth, movetimeMs, multipv);
            if (!closed && requestId == generation.get()) callback.onResult(result);
        });
    }

    private AnalysisResult runAnalysis(long requestId, String fen, int depth, long movetimeMs, int multipv) {
        long started = System.nanoTime();
        try {
            initialize();
            EngineTransport t = transport;
            List<UciInfo> infos = new ArrayList<>();
            synchronized (lock) {
                if (closed || requestId != generation.get()) return AnalysisResult.failure(fen, "Superseded");
                t.send("setoption name MultiPV value " + multipv);
                t.send("position fen " + fen);
                searching = true;
                if (movetimeMs > 0) t.send("go movetime " + movetimeMs);
                else t.send("go depth " + depth);
            }
            UciInfo bestInfo = null;
            UciParser.BestMove best = null;
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(searchTimeoutMs, movetimeMs + 10_000));
            int lineCount = 0;
            while (System.nanoTime() < deadline && lineCount++ < 100_000) {
                String line = readWithTimeout(t, searchTimeoutMs);
                UciInfo info = UciParser.parseInfo(line);
                if (info != null) {
                    infos.add(info);
                    if (info.multipv() == 1 && (bestInfo == null || info.depth() >= bestInfo.depth())) bestInfo = info;
                }
                UciParser.BestMove parsed = UciParser.parseBestMove(line);
                if (parsed != null) { best = parsed; break; }
            }
            if (best == null) {
                cancelSearch();
                return AnalysisResult.failure(fen, "No bestmove received");
            }
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            if (multipv != 1) {
                synchronized (lock) { t.send("setoption name MultiPV value 1"); }
            }
            return AnalysisResult.success(fen, best.move, best.ponder, bestInfo, infos, elapsed);
        } catch (Exception e) {
            lastError = e.getMessage();
            synchronized (lock) { closeTransport(); }
            return AnalysisResult.failure(fen, e.getMessage());
        } finally {
            synchronized (lock) { searching = false; }
        }
    }

    private void requestStop() {
        EngineTransport t = transport;
        if (t != null && !closed) {
            try { t.send("stop"); }
            catch (Exception e) { lastError = e.getMessage(); }
        }
    }

    private void cancelSearch() {
        generation.incrementAndGet();
        requestStop();
    }

    public void stop() { synchronized (lock) { if (searching) cancelSearch(); } }

    public void restart() {
        synchronized (lock) {
            generation.incrementAndGet();
            closeTransport();
            initialized = false;
            searching = false;
        }
        initialize();
    }

    private void closeTransport() {
        EngineTransport t = transport;
        transport = null;
        initialized = false;
        if (t != null) t.close();
    }

    public String diagnostics() {
        return "EngineManager{initialized=" + initialized + ", searching=" + searching
                + ", closed=" + closed + ", generation=" + generation.get()
                + ", transportAlive=" + (transport != null && transport.isAlive())
                + ", lastError=" + lastError + "}";
    }

    public boolean isInitialized() { return initialized; }
    public boolean isSearching() { return searching; }
    public boolean isClosed() { return closed; }

    @Override public void close() {
        synchronized (lock) {
            if (closed) return;
            closed = true;
            generation.incrementAndGet();
            closeTransport();
        }
        executor.shutdownNow();
        try { executor.awaitTermination(2, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
