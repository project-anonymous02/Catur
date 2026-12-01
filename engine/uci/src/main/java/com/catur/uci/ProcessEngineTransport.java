package com.catur.uci;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public final class ProcessEngineTransport implements EngineTransport {
    private final Process process;
    private final BufferedWriter writer;
    private final BufferedReader reader;
    private final Thread reaper;
    private volatile boolean closed;

    public ProcessEngineTransport(String command) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command.split(" "));
        builder.redirectErrorStream(false);
        this.process = builder.start();
        this.writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        this.reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        this.reaper = new Thread(() -> {
            try { process.waitFor(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "catur-engine-reaper");
        this.reaper.setDaemon(true);
        this.reaper.start();
    }

    @Override public synchronized void send(String command) throws IOException {
        if (closed) throw new IOException("Transport is closed");
        writer.write(command);
        writer.write('\n');
        writer.flush();
    }

    @Override public String readLine() throws IOException, InterruptedException {
        if (closed) throw new IOException("Transport is closed");
        String line = reader.readLine();
        if (line == null) throw new IOException("Engine closed stdout");
        return line.trim();
    }

    @Override public boolean isAlive() { return !closed && process.isAlive(); }

    @Override public void close() {
        if (closed) return;
        closed = true;
        try { send("quit"); } catch (IOException ignored) { }
        try { writer.close(); } catch (IOException ignored) { }
        try { reader.close(); } catch (IOException ignored) { }
        process.destroy();
        try {
            if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }
}
