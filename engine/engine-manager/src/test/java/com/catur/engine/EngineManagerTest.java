package com.catur.engine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.catur.tests.TestSupport;
import com.catur.uci.EngineTransport;

public final class EngineManagerTest {
    private static final AtomicInteger TRANSPORT_COUNT = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        handshake();
        analysisResult();
        staleResultRejection();
        stopDuringSearch();
        restartAndClose();
        System.exit(TestSupport.summary("EngineManagerTest"));
    }

    private static void handshake() {
        ScriptedTransport.reset();
        EngineManager manager = new EngineManager(EngineConfig.defaults(() -> {
            TRANSPORT_COUNT.incrementAndGet();
            return new ScriptedTransport();
        }));
        manager.initialize();
        TestSupport.check(manager.isInitialized(), "UCI handshake completed");
        TestSupport.check(ScriptedTransport.COMMANDS.contains("uci"), "uci command sent");
        TestSupport.check(ScriptedTransport.COMMANDS.contains("isready"), "isready command sent");
        TestSupport.check(ScriptedTransport.COMMANDS.contains("setoption name Hash value 16"), "hash set");
        TestSupport.check(manager.diagnostics().contains("initialized=true"), "diagnostics reflect state");
        manager.close();
    }

    private static void analysisResult() throws Exception {
        ScriptedTransport.reset();
        EngineManager manager = new EngineManager(EngineConfig.defaults(ScriptedTransport::new));
        CountDownLatch latch = new CountDownLatch(1);
        AnalysisResult[] holder = new AnalysisResult[1];
        String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        manager.analyze(fen, 8, 0, 1, result -> { holder[0] = result; latch.countDown(); });
        TestSupport.check(latch.await(10, TimeUnit.SECONDS), "analysis completed");
        TestSupport.check(holder[0].success(), "analysis succeeded");
        TestSupport.equal(holder[0].bestMove(), "e2e4", "bestmove parsed");
        TestSupport.equal(holder[0].bestInfo().depth(), 8, "best info depth");
        TestSupport.check(ScriptedTransport.COMMANDS.contains("position fen " + fen), "position command sent");
        TestSupport.check(ScriptedTransport.COMMANDS.contains("go depth 8"), "go command sent");
        manager.close();
    }

    private static void staleResultRejection() throws Exception {
        ScriptedTransport.reset();
        ScriptedTransport.slowDepth8 = true;
        EngineManager manager = new EngineManager(EngineConfig.defaults(ScriptedTransport::new));
        String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        CountDownLatch latch = new CountDownLatch(1);
        List<String> delivered = Collections.synchronizedList(new ArrayList<>());
        manager.analyze(fen, 8, 0, 1, result -> { delivered.add("first"); latch.countDown(); });
        manager.analyze(fen, 9, 0, 1, result -> { delivered.add("second"); latch.countDown(); });
        latch.await(10, TimeUnit.SECONDS);
        Thread.sleep(300);
        TestSupport.check(!delivered.contains("first"), "stale first result rejected");
        TestSupport.check(delivered.contains("second"), "latest result delivered");
        manager.close();
    }

    private static void stopDuringSearch() {
        ScriptedTransport.reset();
        EngineManager manager = new EngineManager(EngineConfig.defaults(ScriptedTransport::new));
        String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        manager.analyze(fen, 20, 0, 1, result -> { });
        long start = System.nanoTime();
        manager.stop();
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        TestSupport.check(elapsedMs < 1000, "stop() returns without blocking caller");
        manager.close();
    }

    private static void restartAndClose() {
        ScriptedTransport.reset();
        EngineManager manager = new EngineManager(EngineConfig.defaults(ScriptedTransport::new));
        manager.initialize();
        manager.restart();
        TestSupport.check(manager.isInitialized(), "restart reinitializes engine");
        TestSupport.check(ScriptedTransport.COMMANDS.stream().filter("uci"::equals).count() >= 2,
                "restart performs new handshake");
        manager.close();
        TestSupport.check(manager.isClosed(), "close marks manager closed");
    }

    public static final class ScriptedTransport implements EngineTransport {
        static final List<String> COMMANDS = Collections.synchronizedList(new ArrayList<>());
        static volatile long bestmoveDelayMs;
        static volatile boolean slowDepth8;

        static void reset() { COMMANDS.clear(); bestmoveDelayMs = 0; slowDepth8 = false; }

        private final LinkedBlockingQueue<String> output = new LinkedBlockingQueue<>();
        private volatile boolean closed;

        @Override public void send(String command) {
            COMMANDS.add(command);
            if (command.equals("uci")) {
                output.offer("id name Catur Test Engine");
                output.offer("option name Hash type spin default 16");
                output.offer("uciok");
            } else if (command.equals("isready")) {
                output.offer("readyok");
            } else if (command.startsWith("go ")) {
                long delay = (slowDepth8 && command.contains("depth 8")) ? 400L : bestmoveDelayMs;
                if (delay > 0) {
                    Thread waiter = new Thread(() -> {
                        try { Thread.sleep(delay); } catch (InterruptedException ignored) { }
                        output.offer("bestmove e2e4");
                    });
                    waiter.setDaemon(true);
                    waiter.start();
                } else {
                    output.offer("info depth 8 seldepth 12 score cp 24 nodes 1000 nps 9000 pv e2e4 e7e5");
                    output.offer("bestmove e2e4 ponder e7e5");
                }
            } else if (command.equals("stop")) {
                output.offer("bestmove (none)");
            }
        }

        @Override public String readLine() throws InterruptedException {
            String line = output.poll(3, TimeUnit.SECONDS);
            if (line == null) throw new InterruptedException("no output");
            return line;
        }

        @Override public boolean isAlive() { return !closed; }
        @Override public void close() { closed = true; }
    }
}
