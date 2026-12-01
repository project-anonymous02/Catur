package com.catur.uci;

import java.io.IOException;

public interface EngineTransport extends AutoCloseable {
    void send(String command) throws IOException;
    String readLine() throws IOException, InterruptedException;
    boolean isAlive();
    @Override void close();
}
