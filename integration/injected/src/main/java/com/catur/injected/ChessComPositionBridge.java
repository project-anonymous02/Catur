package com.catur.injected;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;

/**
 * Read-only adapter between Chess.com's native board callback and the Catur panel.
 * The patched callback supplies the FEN returned by Chess.com's position model.
 */
public final class ChessComPositionBridge {
    private ChessComPositionBridge() { }

    /** Called after Chess.com has stored the new board position. */
    public static void onPositionUpdated(View board, String fen) {
        if (board == null || !isValidFen(fen)) return;

        Activity activity = findActivity(board.getContext());
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        ChessComInjectedPanel.onPositionCaptured(activity, board, fen.trim());
    }

    private static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) return (Activity) current;
            Context next = ((ContextWrapper) current).getBaseContext();
            if (next == current) return null;
            current = next;
        }
        return current instanceof Activity ? (Activity) current : null;
    }

    // Structural FEN validation only; chess legality is left to Chess.com's model.
    private static boolean isValidFen(String fen) {
        if (fen == null) return false;
        String[] fields = fen.trim().split("\\s+");
        if (fields.length != 6) return false;

        String[] ranks = fields[0].split("/", -1);
        if (ranks.length != 8) return false;

        int whiteKings = 0;
        int blackKings = 0;
        for (String rank : ranks) {
            int files = 0;
            for (int i = 0; i < rank.length(); i++) {
                char symbol = rank.charAt(i);
                if (symbol >= '1' && symbol <= '8') {
                    files += symbol - '0';
                } else if ("prnbqkPRNBQK".indexOf(symbol) >= 0) {
                    files++;
                    if (symbol == 'K') whiteKings++;
                    if (symbol == 'k') blackKings++;
                } else {
                    return false;
                }
            }
            if (files != 8) return false;
        }

        return whiteKings == 1 && blackKings == 1
                && (fields[1].equals("w") || fields[1].equals("b"))
                && fields[2].matches("-|K?Q?k?q?")
                && (fields[3].equals("-") || fields[3].matches("[a-h][36]"));
    }
}
