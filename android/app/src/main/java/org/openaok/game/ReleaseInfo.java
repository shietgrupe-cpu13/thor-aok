package org.openaok.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** First-run consent and attribution. Acceptance survives in-place app updates. */
final class ReleaseInfo {
    // Change only when the terms themselves change.
    static final int TERMS_REVISION = 1;
    private static android.content.SharedPreferences preferences(Context c) {
        return c.getSharedPreferences("release-consent", Context.MODE_PRIVATE);
    }
    static boolean accepted(Context c) {
        return preferences(c).getInt("terms-revision", 0) >= TERMS_REVISION;
    }
    static boolean accept(Context c) {
        return preferences(c).edit().putInt("terms-revision", TERMS_REVISION).commit();
    }
    static void firstLaunch(Activity a, Runnable onAccepted) {
        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("Thor AoK · Terms and Conditions")
                .setMessage(R.string.release_terms)
                .setCancelable(false)
                .setPositiveButton("Accept", null)
                .setNegativeButton("Decline", (d, w) -> a.finishAndRemoveTask())
                .setNeutralButton("Credits & licenses", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> credits(a));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (accept(a)) { dialog.dismiss(); onAccepted.run(); }
            else new AlertDialog.Builder(a).setMessage("Could not save your acceptance. Please try again.")
                    .setPositiveButton("OK", null).show();
        });
    }
    static void credits(Activity a) {
        new AlertDialog.Builder(a).setTitle("About Thor AoK")
                .setMessage(R.string.release_credits)
                .setPositiveButton("Close", null)
                .setNeutralButton("Licenses", (d, w) -> licenses(a)).show();
    }
    private static void licenses(Activity a) {
        String[] names = {"LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md",
                "LICENSES/LGPL-2.1.txt", "LICENSES/GPL-3.0.txt"};
        new AlertDialog.Builder(a).setTitle("Licenses and notices")
                .setItems(names, (d, index) -> {
                    StringBuilder text = new StringBuilder();
                    try (BufferedReader in = new BufferedReader(new InputStreamReader(
                            a.getAssets().open("legal/" + names[index]), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = in.readLine()) != null) text.append(line).append('\n');
                    } catch (IOException e) { text.append("Unable to read this notice."); }
                    new AlertDialog.Builder(a).setTitle(names[index]).setMessage(text.toString())
                            .setPositiveButton("Close", null).show();
                }).setNegativeButton("Close", null).show();
    }
    private ReleaseInfo() {}
}
