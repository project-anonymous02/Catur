package com.catur.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import com.catur.android.ChessComPositionAdapter;
import com.catur.android.IntegrationStateStore;
import com.catur.android.SharedContent;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public final class ChessComShareActivity extends Activity {
    private static final int MAX_BYTES = 200_000;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        String action = intent == null || intent.getAction() == null ? "" : intent.getAction();
        String mime = intent == null || intent.getType() == null ? "text/plain" : intent.getType();
        String origin = intent == null ? "" : intent.getStringExtra("android.intent.extra.PACKAGE_NAME");
        if (origin == null) origin = "";
        try {
            SharedContent content;
            if (SharedContent.ACTION_SEND.equals(action)) {
                CharSequence extra = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                content = SharedContent.text(action, mime, extra == null ? "" : extra.toString(), origin);
            } else if (SharedContent.ACTION_VIEW.equals(action) && intent.getData() != null) {
                byte[] bytes = readUri(intent.getData());
                String name = String.valueOf(intent.getData().getLastPathSegment());
                content = SharedContent.file(action, mime, bytes, name, origin);
            } else {
                throw new IllegalArgumentException("Unsupported integration action: " + action);
            }
            ChessComPositionAdapter.AdaptedPosition position = ChessComPositionAdapter.adapt(content);
            IntegrationStateStore.instance().publish(position);
        } catch (Exception error) {
            IntegrationStateStore.instance().fail(error.getMessage());
        }
        startActivity(new Intent(this, IntegrationActivity.class));
        finish();
    }

    private byte[] readUri(Uri uri) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalArgumentException("Cannot open shared file");
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BYTES) throw new IllegalArgumentException("Shared file too large");
                output.write(buffer, 0, read);
            }
        }
        return output.toByteArray();
    }
}
