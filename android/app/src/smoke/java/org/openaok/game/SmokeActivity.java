package org.openaok.game;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Isolated CI device testing only. This activity is absent from release APKs. */
public final class SmokeActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if ("sync".equals(getIntent().getStringExtra("test"))) {
            new Thread(() -> {
                SmokeSyncTest.run(this);
                runOnUiThread(this::finish);
            }, "Document sync smoke test").start();
            return;
        }
        startActivity(new Intent(this, ConvertActivity.class).putExtra("smokeSource", true));
        finish();
    }
}
