package org.openaok.game;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;

/** Styling for Android launcher and optional shortcut overlay. */
final class MobileStyle {
    static final int BACK = 0xff101822, PANEL = 0xff202d3b, EDGE = 0xff435367;
    static final int GOLD = 0xffedbf67, TEXT = 0xfff2f4f7, MUTED = 0xffaab8c8;
    static int dp(View v, float n) { return Math.round(n * v.getResources().getDisplayMetrics().density); }
    static GradientDrawable surface(View v, int color, int border, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(v, radius)); d.setStroke(dp(v, 1), border);
        return d;
    }
    static void button(Button b, boolean primary) {
        int fill = primary ? GOLD : PANEL;
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, surface(b, PANEL, EDGE, 12));
        states.addState(new int[]{}, surface(b, fill, primary ? GOLD : EDGE, 12));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),
                states, null));
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{MUTED, primary ? BACK : TEXT}));
        b.setAllCaps(false); b.setTextSize(primary ? 22 : 15);
        b.setMinHeight(dp(b, primary ? 56 : 48));
        b.setPadding(dp(b, 12), dp(b, 8), dp(b, 12), dp(b, 8));
        b.setStateListAnimator(null);
    }
    private MobileStyle() {}
}
