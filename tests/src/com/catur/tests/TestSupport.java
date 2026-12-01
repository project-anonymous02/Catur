package com.catur.tests;

import java.util.ArrayList;
import java.util.List;

public final class TestSupport {
    private static final List<String> FAILURES = new ArrayList<>();
    private static int passed;

    public static void check(boolean condition, String message) {
        if (condition) { passed++; return; }
        FAILURES.add(message);
        System.out.println("FAIL: " + message);
    }

    public static void equal(Object actual, Object expected, String message) {
        check(expected == null ? actual == null : expected.equals(actual),
                message + " (expected=" + expected + ", actual=" + actual + ")");
    }

    public static int summary(String suite) {
        System.out.println(suite + ": " + passed + " checks passed, " + FAILURES.size() + " failed");
        if (!FAILURES.isEmpty()) {
            FAILURES.forEach(f -> System.out.println("  - " + f));
            return 1;
        }
        return 0;
    }
}
