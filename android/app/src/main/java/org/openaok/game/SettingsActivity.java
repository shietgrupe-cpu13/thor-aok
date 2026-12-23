package org.openaok.game;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.content.SharedPreferences;

public class SettingsActivity extends Activity {
    private LinearLayout list;
    private SharedPreferences p;
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    @Override protected void onCreate(Bundle b) { super.onCreate(b); Immersive.safeWindow(this); p = ControlSettings.prefs(this); render(); }
    private void render() {
        ScrollView scroll = new ScrollView(this);
        Immersive.padInsets(scroll, true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(12), dp(20), dp(20));
        scroll.addView(list); setContentView(scroll);
        label("Touch controls");
        RadioGroup presets = new RadioGroup(this);
        for (String name : new String[]{"Mobile", "Classic"}) {
            RadioButton r = new RadioButton(this); r.setId(View.generateViewId()); r.setText(name);
            r.setChecked(p.getBoolean("classic", false) == name.equals("Classic"));
            presets.addView(r);
            r.setOnClickListener(v -> {
                boolean classic = name.equals("Classic");
                p.edit().putBoolean("classic", classic).putInt("hold", 300).putInt("slop", 100)
                        .putBoolean("twoTap", true).apply();
                render();
            });
        }
        list.addView(presets);
        label("Mobile drags pan. Classic drags select. Hold then drag selects in Mobile.");
        check("Two-finger tap cancels or deselects", "twoTap", true);
        slider("Hold delay (ms)", "hold", 200, 700, 300);
        slider("Gesture tolerance (%)", "slop", 50, 200, 100);
        label("Shortcut rail");
        check("Show shortcut rail", "rail", false);
        label("Drag the Move header to position the rail. Scroll the shortcuts to see more.");
        slider("Opacity (%)", "opacity", 30, 100, 85);
        slider("Size (%)", "size", 75, 150, 100);
        for (int n = 0; n < ControlSettings.SHORTCUTS.length; n++) {
            final int bit = 1 << n;
            CheckBox c = new CheckBox(this); c.setText(ControlSettings.SHORTCUTS[n]);
            c.setChecked((p.getInt("keys", ControlSettings.DEFAULT_KEYS) & bit) != 0);
            c.setOnCheckedChangeListener((v, on) -> {
                int mask = p.getInt("keys", ControlSettings.DEFAULT_KEYS);
                p.edit().putInt("keys", on ? mask | bit : mask & ~bit).apply();
            });
            list.addView(c);
        }
        Button reset = new Button(this); reset.setText("Reset all controls");
        reset.setOnClickListener(v -> { p.edit().clear().apply(); getSharedPreferences("rail-position", 0).edit().clear().apply(); render(); }); list.addView(reset);
        Button done = new Button(this); done.setText("Done"); done.setOnClickListener(v -> finish()); list.addView(done);
    }
    private void label(String s) { TextView t = new TextView(this); t.setText(s); t.setTextSize(18); list.addView(t); }
    private void check(String text, String key, boolean def) {
        CheckBox c = new CheckBox(this); c.setText(text); c.setChecked(p.getBoolean(key, def));
        c.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean(key, on).apply()); list.addView(c);
    }
    private void slider(String name, String key, int min, int max, int def) {
        TextView t = new TextView(this); list.addView(t);
        SeekBar s = new SeekBar(this); s.setMax(max-min); s.setProgress(p.getInt(key, def)-min);
        t.setText(name + " " + (s.getProgress()+min)); list.addView(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int n, boolean user) {
                t.setText(name + " " + (n+min)); if (user) {
                    p.edit().putInt(key, n+min).apply();
                    if (key.equals("size")) getSharedPreferences("rail-position", 0).edit().remove("size").apply();
                }
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
    }
}
