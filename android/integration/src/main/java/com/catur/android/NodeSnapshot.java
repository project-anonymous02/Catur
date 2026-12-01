package com.catur.android;

import java.util.Arrays;

public final class NodeSnapshot {
    private final String className;
    private final String contentDescription;
    private final String text;
    private final String packageName;
    private final int left;
    private final int top;
    private final int right;
    private final int bottom;

    public NodeSnapshot(String className, String contentDescription, String text, String packageName,
                        int left, int top, int right, int bottom) {
        this.className = className == null ? "" : className;
        this.contentDescription = contentDescription == null ? "" : contentDescription;
        this.text = text == null ? "" : text;
        this.packageName = packageName == null ? "" : packageName;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public String className() { return className; }
    public String contentDescription() { return contentDescription; }
    public String text() { return text; }
    public String packageName() { return packageName; }
    public int left() { return left; }
    public int top() { return top; }
    public int right() { return right; }
    public int bottom() { return bottom; }

    public String combinedText() { return contentDescription + " " + text; }
    public int centerX() { return (left + right) / 2; }
    public int centerY() { return (top + bottom) / 2; }
    public int width() { return right - left; }
    public int height() { return bottom - top; }
    public boolean isBoardNode() {
        return className.toLowerCase().contains("chessboard") || className.toLowerCase().contains("boardview");
    }

    @Override public String toString() {
        return "NodeSnapshot{" + className + ", desc='" + contentDescription + "', text='" + text
                + "', bounds=[" + left + "," + top + "," + right + "," + bottom + "]}";
    }
}
