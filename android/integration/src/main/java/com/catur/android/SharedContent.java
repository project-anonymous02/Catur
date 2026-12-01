package com.catur.android;

import java.nio.charset.StandardCharsets;

public record SharedContent(
        String action,
        String mimeType,
        String text,
        String displayName,
        String originPackage,
        byte[] fileBytes) {

    public static final String ACTION_SEND = "android.intent.action.SEND";
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    private static final int MAX_LENGTH = 200_000;

    public SharedContent {
        if (action == null || action.isBlank()) throw new IllegalArgumentException("Missing action");
        if (mimeType == null || mimeType.isBlank()) mimeType = "text/plain";
        if (text == null) text = "";
        if (displayName == null) displayName = "";
        if (originPackage == null) originPackage = "";
        if (text.length() > MAX_LENGTH) throw new IllegalArgumentException("Shared text too large");
        if (fileBytes != null && fileBytes.length > MAX_LENGTH) {
            throw new IllegalArgumentException("Shared file too large");
        }
    }

    public static SharedContent text(String action, String mimeType, String text, String originPackage) {
        return new SharedContent(action, mimeType, text, "", originPackage, null);
    }

    public static SharedContent file(String action, String mimeType, byte[] bytes, String name, String originPackage) {
        String decoded = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        return new SharedContent(action, mimeType, decoded, name, originPackage, bytes);
    }

    public boolean isShare() { return ACTION_SEND.equals(action); }
    public boolean isView() { return ACTION_VIEW.equals(action); }
    public boolean hasContent() { return !text.isBlank() || (fileBytes != null && fileBytes.length > 0); }
    public boolean isFromChessApp() { return "com.chess".equals(originPackage); }
}
