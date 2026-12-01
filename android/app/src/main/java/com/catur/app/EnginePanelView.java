package com.catur.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * In-process engine panel. It attaches to the current Activity's decor view;
 * it is not an Android system overlay and requests no special permission.
 *
 * Enable analysis only in a verified practice/training/bot context or after
 * the game has ended. Do not enable it during active human-vs-human games.
 */
public final class EnginePanelView {
    private static final int BG = Color.rgb(23, 27, 36);
    private static final int TEXT = Color.rgb(244, 246, 250);
    private static final int MUTED = Color.rgb(154, 164, 178);
    private static final int ACCENT = Color.rgb(125, 211, 167);
    private static final Map<Activity, EnginePanelView> INSTANCES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final Activity activity;
    private final LinearLayout root;
    private final LinearLayout details;
    private final TextView status;
    private final TextView evaluation;
    private final TextView depth;
    private final TextView bestMove;
    private final TextView principalVariation;
    private final TextView fen;
    private boolean expanded = true;
    private boolean analysisAllowed;

    private EnginePanelView(Activity activity, boolean analysisAllowed) {
        this.activity = activity;
        this.analysisAllowed = analysisAllowed;
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(14));
        root.setBackground(roundRect(BG, 18));
        root.setElevation(dp(10));

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = text("STOCKFISH  /  ENGINE ANALYSIS", TEXT, 14, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView toggle = text("⌄", TEXT, 22, true);
        toggle.setGravity(Gravity.CENTER);
        toggle.setContentDescription("Collapse engine panel");
        toggle.setPadding(dp(12), dp(2), dp(4), dp(2));
        header.addView(toggle);
        root.addView(header);

        status = text("Engine belum aktif", MUTED, 11, false);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(5);
        root.addView(status, statusParams);

        details = new LinearLayout(activity);
        details.setOrientation(LinearLayout.VERTICAL);
        TextView evalLabel = text("EVALUATION", MUTED, 10, true);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(12);
        details.addView(evalLabel, labelParams);

        LinearLayout metrics = new LinearLayout(activity);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        metrics.setGravity(Gravity.CENTER_VERTICAL);
        evaluation = text("--", ACCENT, 25, true);
        depth = text("DEPTH  --", TEXT, 11, true);
        bestMove = text("BEST MOVE  --", TEXT, 11, true);
        metrics.addView(evaluation, new LinearLayout.LayoutParams(0, -2, 1.2f));
        metrics.addView(depth, new LinearLayout.LayoutParams(0, -2, 1f));
        details.addView(metrics);

        LinearLayout.LayoutParams bestParams = new LinearLayout.LayoutParams(-1, -2);
        bestParams.topMargin = dp(7);
        details.addView(bestMove, bestParams);
        principalVariation = text("PV   Menunggu engine...", TEXT, 11, false);
        LinearLayout.LayoutParams pvParams = new LinearLayout.LayoutParams(-1, -2);
        pvParams.topMargin = dp(8);
        details.addView(principalVariation, pvParams);
        fen = text("FEN   Belum ada posisi yang terhubung", MUTED, 9, false);
        fen.setMaxLines(2);
        LinearLayout.LayoutParams fenParams = new LinearLayout.LayoutParams(-1, -2);
        fenParams.topMargin = dp(8);
        details.addView(fen, fenParams);
        root.addView(details);

        toggle.setOnClickListener(v -> {
            expanded = !expanded;
            details.setVisibility(expanded ? View.VISIBLE : View.GONE);
            toggle.setText(expanded ? "⌄" : "⌃");
            toggle.setContentDescription(expanded ? "Collapse engine panel" : "Expand engine panel");
        });
        setAnalysisAllowed(analysisAllowed);
    }

    public static EnginePanelView attach(Activity activity, boolean analysisAllowed) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;
        synchronized (INSTANCES) {
            EnginePanelView existing = INSTANCES.get(activity);
            if (existing != null) return existing;
            View decor = activity.getWindow().getDecorView();
            if (!(decor instanceof FrameLayout)) return null;
            EnginePanelView panel = new EnginePanelView(activity, analysisAllowed);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM);
            int margin = panel.dp(12);
            params.setMargins(margin, margin, margin, panel.dp(24));
            ((FrameLayout) decor).addView(panel.root, params);
            INSTANCES.put(activity, panel);
            return panel;
        }
    }

    public void setAnalysisAllowed(boolean allowed) {
        analysisAllowed = allowed;
        status.setText(allowed
                ? "Mode analisis aktif · menunggu posisi"
                : "Analisis hanya tersedia di latihan atau setelah permainan selesai");
        status.setTextColor(allowed ? ACCENT : MUTED);
    }

    public void updatePosition(String currentFen) {
        if (currentFen == null || currentFen.trim().isEmpty()) return;
        runOnUiThread(() -> fen.setText("FEN   " + currentFen));
    }

    public void render(EngineSnapshot snapshot) {
        if (snapshot == null || !analysisAllowed) return;
        runOnUiThread(() -> {
            evaluation.setText(snapshot.evaluation == null ? "--" : snapshot.evaluation);
            depth.setText("DEPTH  " + snapshot.depth);
            bestMove.setText("BEST MOVE  " + safe(snapshot.bestMove));
            principalVariation.setText("PV   " + safe(snapshot.principalVariation));
            status.setText(snapshot.status == null ? "Analysis updated" : snapshot.status);
        });
    }

    private void runOnUiThread(Runnable action) {
        if (!activity.isFinishing() && !activity.isDestroyed()) activity.runOnUiThread(action);
    }

    private TextView text(String value, int color, float size, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static String safe(String value) {
        return value == null || value.isEmpty() ? "--" : value;
    }

    public static final class EngineSnapshot {
        public final String evaluation;
        public final int depth;
        public final String bestMove;
        public final String principalVariation;
        public final String status;

        public EngineSnapshot(String evaluation, int depth, String bestMove,
                              String principalVariation, String status) {
            this.evaluation = evaluation;
            this.depth = depth;
            this.bestMove = bestMove;
            this.principalVariation = principalVariation;
            this.status = status;
        }
    }
}
