package com.catur.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.catur.android.ChessComAndroidProvider;
import com.catur.android.ChessComPositionAdapter;
import com.catur.android.IntegrationStateStore;
import com.catur.android.PositionSyncController;
import com.catur.android.SharedContent;

public final class IntegrationActivity extends Activity {
    private TextView status;
    private TextView detail;
    private EditText input;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.TOP);
        int pad = 24;
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Catur — Chess.com Android integration");
        title.setTextSize(20f);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(16f);
        root.addView(status);

        detail = new TextView(this);
        detail.setTextSize(14f);
        root.addView(detail);

        input = new EditText(this);
        input.setHint("Paste FEN or PGN from the Chess.com app");
        root.addView(input);

        Button importButton = new Button(this);
        importButton.setText("Import position");
        importButton.setOnClickListener(v -> importManual());
        root.addView(importButton);

        Button retryButton = new Button(this);
        retryButton.setText("Retry last position");
        retryButton.setOnClickListener(v -> retry());
        root.addView(retryButton);

        Button settingsButton = new Button(this);
        settingsButton.setText("Accessibility settings");
        settingsButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(settingsButton);

        Button shareButton = new Button(this);
        shareButton.setText("Share PGN from Chess.com to Catur");
        shareButton.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, "Share a FEN or PGN from the Chess.com app");
            startActivity(Intent.createChooser(send, "Choose an app"));
        });
        root.addView(shareButton);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void importManual() {
        try {
            String text = input.getText().toString();
            ChessComAndroidProvider provider = ChessComAndroidProvider.fromManual(text);
            SharedContent content = SharedContent.text(SharedContent.ACTION_SEND, "text/plain",
                    provider.provide().text(), "com.chess");
            ChessComPositionAdapter.AdaptedPosition position = ChessComPositionAdapter.adapt(content);
            IntegrationStateStore.instance().publish(position);
        } catch (Exception error) {
            IntegrationStateStore.instance().fail(error.getMessage());
        }
        render();
    }

    private void retry() {
        ChessComPositionAdapter.AdaptedPosition last = IntegrationStateStore.instance().lastPosition();
        if (last == null) {
            IntegrationStateStore.instance().fail("No previous position to retry");
        } else {
            IntegrationStateStore.instance().publish(last);
        }
        render();
    }

    private void render() {
        IntegrationStateStore store = IntegrationStateStore.instance();
        PositionSyncController.IntegrationStatus sync = store.syncStatus();
        ChessComPositionAdapter.AdaptedPosition position = store.lastPosition();
        String connected = sync == null ? "UNKNOWN" : sync.state().name();
        status.setText("Chess.com app integration: " + connected
                + "\nDetected position: " + (position == null ? "none" : position.fen().toFen())
                + "\nFEN metadata: " + (position == null ? "n/a"
                : (position.metadataComplete() ? "complete" : "INCOMPLETE — estimate only")));
        String time = store.lastUpdateMs() == 0 ? "never" : String.valueOf(store.lastUpdateMs());
        detail.setText("Last synchronization: " + time
                + "\nChannel: " + store.lastChannel()
                + "\nError: " + (store.lastError().isEmpty() ? "none" : store.lastError())
                + "\nAccessibility service must be enabled in Android settings to read board nodes."
                + "\nNo website, WebView or DOM is used.");
    }
}
