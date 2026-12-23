package org.openaok.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

final class MobileSettings {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mobile", Context.MODE_PRIVATE); }
    static int value(Context c, String key, int fallback) { return prefs(c).getInt(key, fallback); }
    static boolean flag(Context c, String key, boolean fallback) { return prefs(c).getBoolean(key, fallback); }
    static void put(Context c, String key, int value) { prefs(c).edit().putInt(key, value).apply(); }
    static void put(Context c, String key, boolean value) { prefs(c).edit().putBoolean(key, value).apply(); }
    static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    static void show(Activity a, Runnable changed) {
        AlertDialog[] current = new AlertDialog[1];
        ScrollView scroll = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(a, 20);
        list.setPadding(pad, pad, pad, pad);
        scroll.addView(list);
        choice(a, list, "Display mode", "mode", 0, new String[]{"Automatic", "Mobile", "Classic"});
        choice(a, list, "Safe area", "safe", 0, new String[]{"Automatic", "Conservative", "Expanded background"});
        choice(a, list, "Frame limit", "fps", 1, new String[]{"30", "60", "Unlimited"});
        slider(a, list, "HUD size", "scale", 80, 140, 100);
        slider(a, list, "Pan sensitivity", "pan", 50, 200, 100);
        slider(a, list, "Zoom sensitivity", "zoom", 50, 200, 100);
        slider(a, list, "Render resolution", "render", 70, 100, 100);
        slider(a, list, "Rail opacity", "opacity", 40, 100, 85);
        toggle(a, list, "Edge scrolling", "edge", false);
        toggle(a, list, "Double tap selection", "double", true);
        toggle(a, list, "Show shortcut rail", "rail", true);
        toggle(a, list, "Rail on right", "right", false);
        toggle(a, list, "Performance overlay", "perf", false);
        Button reset = new Button(a);
        reset.setText("Reset mobile settings");
        reset.setOnClickListener(v -> {
            prefs(a).edit().clear().apply();
            current[0].dismiss();
            changed.run();
            show(a, changed);
        });
        list.addView(reset);
        Button diagnostics = new Button(a);
        diagnostics.setText("Copy or share diagnostics");
        diagnostics.setOnClickListener(v -> Diagnostics.actions(a));
        list.addView(diagnostics);
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("Mobile settings")
                .setView(scroll).setPositiveButton("Done", (d, w) -> changed.run()).create();
        current[0] = dialog;
        dialog.setOnCancelListener(d -> changed.run());
        dialog.show();
    }
    private static void choice(Context c, LinearLayout list, String label, String key, int def, String[] items) {
        Button button = new Button(c);
        Runnable update = () -> button.setText(label + "  " + items[Math.max(0, Math.min(items.length - 1, value(c, key, def)))]);
        update.run();
        button.setOnClickListener(v -> new AlertDialog.Builder(c).setTitle(label)
                .setSingleChoiceItems(items, value(c, key, def), (d, i) -> {
                    put(c, key, i); update.run(); d.dismiss();
                }).show());
        list.addView(button);
    }
    private static void slider(Context c, LinearLayout list, String label, String key, int min, int max, int def) {
        TextView text = new TextView(c);
        text.setText(label + "  " + value(c, key, def) + "%");
        list.addView(text);
        SeekBar bar = new SeekBar(c);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value(c, key, def) - min)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) {
                text.setText(label + "  " + (min + p) + "%");
                if (user) put(c, key, min + p);
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        list.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 40)));
    }
    private static void toggle(Context c, LinearLayout list, String label, String key, boolean def) {
        Switch sw = new Switch(c);
        sw.setText(label);
        sw.setChecked(flag(c, key, def));
        sw.setOnCheckedChangeListener((v, checked) -> put(c, key, checked));
        list.addView(sw);
    }
    private MobileSettings() {}
}
