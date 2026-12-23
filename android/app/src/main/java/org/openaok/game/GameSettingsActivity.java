package org.openaok.game;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;

public class GameSettingsActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Immersive.safeWindow(this);
        ScrollView scroll=new ScrollView(this); MedievalStyle.screen(scroll); Immersive.padInsets(scroll,true);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        int d=MedievalStyle.dp(box,16); box.setPadding(d,d,d,d);
        scroll.addView(box); setContentView(scroll);
        TextView title=new TextView(this); title.setText("Game settings");
        MedievalStyle.type(title,26,MedievalStyle.GOLD,true); box.addView(title);
        CheckBox single=new CheckBox(this); single.setText("Use a single screen on dual-screen devices");
        single.setTextColor(MedievalStyle.INK);
        single.setChecked(ControlSettings.prefs(this).getBoolean("single",false));
        single.setOnCheckedChangeListener((v,on) -> ControlSettings.prefs(this).edit().putBoolean("single",on).apply());
        box.addView(single);
        TextView note=new TextView(this); note.setText("Gameplay options remain available in the original in-game menu.");
        MedievalStyle.type(note,15,MedievalStyle.MUTED,false); box.addView(note);
        Button done=new Button(this); done.setText("Done"); MedievalStyle.button(done,true);
        done.setOnClickListener(v -> finish()); box.addView(done);
    }
}
