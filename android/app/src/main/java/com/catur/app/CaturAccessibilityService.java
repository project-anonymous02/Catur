package com.catur.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.catur.android.AccessibilityBoardParser;
import com.catur.android.BoardObservation;
import com.catur.android.ChessComPositionAdapter;
import com.catur.android.IntegrationStateStore;
import com.catur.android.NodeSnapshot;
import com.catur.android.PositionSyncController;

import java.util.ArrayList;
import java.util.List;

public final class CaturAccessibilityService extends AccessibilityService {
    private static final String TARGET_PACKAGE = "com.chess";
    private static final int MAX_NODES = 2000;
    private static final long MIN_INTERVAL_MS = 250L;

    private final PositionSyncController sync = new PositionSyncController();
    private long lastEventMs;

    @Override protected void onServiceConnected() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) info = new AccessibilityServiceInfo();
        info.packageNames = new String[]{TARGET_PACKAGE};
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.notificationTimeout = MIN_INTERVAL_MS;
        info.flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        setServiceInfo(info);
        sync.onServiceConnected();
        IntegrationStateStore.instance().publishStatus(sync.status());
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || !TARGET_PACKAGE.equals(String.valueOf(event.getPackageName()))) return;
        long now = System.currentTimeMillis();
        if (now - lastEventMs < MIN_INTERVAL_MS) return;
        lastEventMs = now;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            sync.reject("No window content available");
            IntegrationStateStore.instance().publishStatus(sync.status());
            return;
        }
        List<NodeSnapshot> nodes = new ArrayList<>();
        collect(root, nodes, 0);
        root.recycle();
        boolean whiteAtBottom = whiteAtBottom();
        BoardObservation observation = AccessibilityBoardParser.parse(nodes, whiteAtBottom, now);
        if (observation == null) {
            sync.reject("Board nodes unavailable or incomplete");
            IntegrationStateStore.instance().publishStatus(sync.status());
            return;
        }
        PositionSyncController.Event result = sync.accept(observation);
        IntegrationStateStore.instance().publishStatus(sync.status());
        if (result == PositionSyncController.Event.DUPLICATE) return;
        try {
            ChessComPositionAdapter.AdaptedPosition position =
                    ChessComPositionAdapter.adaptBoard(observation, sync);
            IntegrationStateStore.instance().publish(position);
        } catch (Exception error) {
            IntegrationStateStore.instance().fail(error.getMessage());
        }
    }

    private boolean whiteAtBottom() {
        SharedPreferences prefs = getSharedPreferences("catur", MODE_PRIVATE);
        return prefs.getBoolean("white_at_bottom", true);
    }

    private void collect(AccessibilityNodeInfo node, List<NodeSnapshot> out, int depth) {
        if (node == null || depth > 12 || out.size() >= MAX_NODES) return;
        CharSequence description = node.getContentDescription();
        CharSequence text = node.getText();
        String combined = (description == null ? "" : description.toString()) + " "
                + (text == null ? "" : text.toString());
        String className = String.valueOf(node.getClassName());
        if (!combined.trim().isEmpty()
                && (className.toLowerCase().contains("board") || looksLikePiece(combined))) {
            android.graphics.Rect bounds = new android.graphics.Rect();
            node.getBoundsInScreen(bounds);
            out.add(new NodeSnapshot(className,
                    description == null ? "" : description.toString(),
                    text == null ? "" : text.toString(),
                    String.valueOf(node.getPackageName()),
                    bounds.left, bounds.top, bounds.right, bounds.bottom));
        }
        for (int i = 0; i < node.getChildCount() && out.size() < MAX_NODES; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            collect(child, out, depth + 1);
        }
    }

    private static boolean looksLikePiece(String value) {
        String lower = value.toLowerCase();
        return lower.contains("pawn") || lower.contains("rook") || lower.contains("knight")
                || lower.contains("bishop") || lower.contains("queen") || lower.contains("king");
    }

    @Override public void onInterrupt() {
        sync.onServiceDisconnected();
        IntegrationStateStore.instance().publishStatus(sync.status());
    }

    @Override public boolean onUnbind(Intent intent) {
        sync.onServiceDisabled();
        IntegrationStateStore.instance().publishStatus(sync.status());
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        sync.onServiceDisconnected();
        IntegrationStateStore.instance().publishStatus(sync.status());
        super.onDestroy();
    }
}
