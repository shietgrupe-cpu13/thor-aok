package org.openaok.game;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.text.util.Linkify;
import android.widget.*;
import android.view.Gravity;

public class CreditsActivity extends Activity {
    private LinearLayout list;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Immersive.safeWindow(this);
        ScrollView scroll=new ScrollView(this); MedievalStyle.screen(scroll); Immersive.padInsets(scroll,true);
        list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20),dp(12),dp(20),dp(16)); scroll.addView(list); setContentView(scroll);
        line("Credits & licenses",28,MedievalStyle.GOLD,true);
        line("OpenAoK · Unofficial community Android fork",16,MedievalStyle.MUTED,false);
        line("Original OpenAoK engine — Zaydme\nhttps://github.com/Zaydme/openaok",17,MedievalStyle.INK,false);
        line("Thor AoK and Android adaptation — harmssi\nhttps://github.com/harmssi/thor-aok",17,MedievalStyle.INK,false);
        line("Additional Android development — shietgrupe-cpu13",17,MedievalStyle.INK,false);
        line("Age of Empires franchise — Ensemble Studios and Microsoft",17,MedievalStyle.INK,false);
        line("Thanks to the upstream contributors and third-party library authors. Their notices and license terms are included below.",15,MedievalStyle.MUTED,false);
        line("This unofficial project is not affiliated with or endorsed by Microsoft. Supply your own legally obtained game files.",15,MedievalStyle.MUTED,false);
        Button legal=new Button(this); legal.setText("License and notice texts"); MedievalStyle.button(legal,false);
        legal.setOnClickListener(v -> ReleaseInfo.licenses(this)); list.addView(legal);
        Button done=new Button(this); done.setText("Back"); MedievalStyle.button(done,true);
        done.setOnClickListener(v -> finish()); list.addView(done);
    }
    private void line(String s, int size, int color, boolean bold) {
        TextView t=new TextView(this); t.setText(s); MedievalStyle.type(t,size,color,bold);
        t.setPadding(0,dp(6),0,dp(6)); t.setLinkTextColor(MedievalStyle.GOLD);
        Linkify.addLinks(t,Linkify.WEB_URLS); list.addView(t);
    }
}
