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
        ScrollView scroll = new ScrollView(this); MedievalStyle.screen(scroll);
        Immersive.padInsets(scroll, true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(12), dp(20), dp(20));
        scroll.addView(list); setContentView(scroll);
        label("Touch controls");
        RadioGroup presets = new RadioGroup(this);
        for (String name : new String[]{"Mobile", "Classic"}) {
            RadioButton r = new RadioButton(this); r.setId(View.generateViewId()); r.setText(name); r.setTextColor(MedievalStyle.INK);
            r.setChecked(p.getBoolean("classic", false) == name.equals("Classic"));
            presets.addView(r);
            r.setOnClickListener(v -> {
                boolean classic = name.equals("Classic");
                p.edit().putBoolean("classic", classic).putInt("hold", 300).putInt("slop", 100)
                        .putBoolean("twoTap", true).putInt("pan",100).putInt("zoom",100)
                        .putInt("velocity",100).putInt("boxDelay",170).apply();
                render();
            });
        }
        list.addView(presets);
        label("Mobile pans with quick swipes. Pause briefly to drag a selection box. Classic drags select immediately.");
        check("Two-finger tap cancels or deselects", "twoTap", true);
        slider("Box selection delay (ms)", "boxDelay", 100, 350, 170);
        slider("Box selection tolerance (%)", "slop", 50, 200, 100);
        slider("Camera panning sensitivity (%)", "pan", 50, 200, 100);
        slider("Gesture velocity threshold (%)", "velocity", 50, 200, 100);
        slider("Pinch zoom sensitivity (%)", "zoom", 50, 200, 100);
        check("Verbose touch diagnostics (logcat)", "verbose", false);
        label("Shortcut rail");
        check("Show shortcut rail", "rail", true);
        label("Drag the dotted grip to move the rail. Collapse or scroll to see more shortcuts. Hold a group shortcut to assign it.");
        slider("Opacity (%)", "opacity", 30, 100, 85);
        slider("Size (%)", "size", 75, 150, 90);
        for (int n = 0; n < ControlSettings.SHORTCUTS.length; n++) {
            final int bit = 1 << n;
            CheckBox c = new CheckBox(this); c.setText(ControlSettings.SHORTCUTS[n]); c.setTextColor(MedievalStyle.INK);
            c.setChecked((p.getInt("keys", ControlSettings.DEFAULT_KEYS) & bit) != 0);
            c.setOnCheckedChangeListener((v, on) -> {
                int mask = p.getInt("keys", ControlSettings.DEFAULT_KEYS);
                p.edit().putInt("keys", on ? mask | bit : mask & ~bit).apply();
            });
            list.addView(c);
        }
        LinearLayout sides=new LinearLayout(this);
        for (String side : new String[]{"Left","Right"}) {
            Button place=new Button(this); place.setText("Place " + side.toLowerCase(java.util.Locale.ROOT));
            MedievalStyle.button(place,false);
            place.setOnClickListener(v -> getSharedPreferences("rail-position",0).edit()
                    .putFloat("positionX",side.equals("Left") ? 0f : 1f).apply());
            sides.addView(place,new LinearLayout.LayoutParams(0,-2,1));
        }
        list.addView(sides);
        Button resetPosition=new Button(this); resetPosition.setText("Reset rail position");
        MedievalStyle.button(resetPosition,false);
        resetPosition.setOnClickListener(v -> getSharedPreferences("rail-position",0).edit()
                .remove("positionX").remove("positionY").apply());
        list.addView(resetPosition);
        Button reset = new Button(this); reset.setText("Reset all controls");
        MedievalStyle.button(reset,false); reset.setOnClickListener(v -> { boolean single=p.getBoolean("single",false); p.edit().clear().putBoolean("single",single).apply(); getSharedPreferences("rail-position", 0).edit().clear().apply(); render(); }); list.addView(reset);
        Button done = new Button(this); done.setText("Done"); MedievalStyle.button(done,true); done.setOnClickListener(v -> finish()); list.addView(done);
    }
    private void label(String s) { TextView t = new TextView(this); t.setText(s); MedievalStyle.type(t,18,MedievalStyle.GOLD,true); list.addView(t); }
    private void check(String text, String key, boolean def) {
        CheckBox c = new CheckBox(this); c.setText(text); c.setTextColor(MedievalStyle.INK); c.setChecked(p.getBoolean(key, def));
        c.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean(key, on).apply()); list.addView(c);
    }
    private void slider(String name, String key, int min, int max, int def) {
        TextView t = new TextView(this); t.setTextColor(MedievalStyle.INK); list.addView(t);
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
