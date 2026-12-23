package org.openaok.game;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

final class ShortcutRail extends FrameLayout {
    private final Activity activity;
    private final SharedPreferences position;
    private final int keys, opacity;
    private int size;
    private boolean collapsed;
    private LinearLayout panel;
    private ScrollView shortcutScroll;
    private float fx, fy;
    private boolean active, blocked, dragging;
    private final Runnable poll = new Runnable() {
        public void run() {
            boolean now = false;
            try { now = ThorBridge.worldActive(); } catch (UnsatisfiedLinkError ignored) {}
            if (now != active) {
                active = now; panel.setVisibility(now ? VISIBLE : GONE);
                if (now) requestLayout();
            }
            postDelayed(this, 250);
        }
    };
    ShortcutRail(Activity a, Intent i) {
        super(a); activity = a;
        position = a.getSharedPreferences("rail-position", 0);
        keys = i.getIntExtra("keys", ControlSettings.DEFAULT_KEYS);
        opacity = Math.max(30, Math.min(100, i.getIntExtra("opacity", 85)));
        size = Math.max(75, Math.min(150, position.getInt("size", i.getIntExtra("size", 100))));
        fx = fraction(position.getFloat("x", 0)); fy = fraction(position.getFloat("y", .25f));
        collapsed = position.getBoolean("collapsed", false);
        setFocusable(false); Immersive.padInsets(this, false); rebuild();
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private int scaled(float n) { return dp(n * size / 100f); }
    private GradientDrawable background() {
        return MobileStyle.surface(this, MobileStyle.BACK, MobileStyle.EDGE, 12);
    }
    private TextView text(String s) {
        TextView t = new TextView(activity); t.setText(s); t.setTextColor(MobileStyle.TEXT);
        t.setGravity(Gravity.CENTER); t.setTextSize(14 * size / 100f); return t;
    }
    private void styleKey(TextView t) {
        t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x55ffffff),
                MobileStyle.surface(this, MobileStyle.PANEL, MobileStyle.EDGE, 8), null));
    }
    private void rebuild() {
        removeAllViews();
        shortcutScroll = null;
        panel = new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(background()); panel.setAlpha(opacity / 100f);
        addView(panel, new FrameLayout.LayoutParams(scaled(collapsed ? 68 : 108), LayoutParams.WRAP_CONTENT));
        LinearLayout head = new LinearLayout(activity); panel.addView(head);
        TextView grip = text("≡ Move"); grip.setTextColor(MobileStyle.GOLD);
        grip.setContentDescription("Drag shortcut rail");
        head.addView(grip, new LinearLayout.LayoutParams(0, scaled(32), 1));
        grip.setOnTouchListener(new OnTouchListener() {
            float x, y, px, py;
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    dragging = true;
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    x = e.getRawX(); y = e.getRawY(); px = panel.getX(); py = panel.getY(); return true;
                }
                if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    move(px + e.getRawX()-x, py + e.getRawY()-y); return true;
                }
                if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    dragging = false;
                    savePosition();
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                }
                return true;
            }
        });
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            // Keep the small drag handle usable at the Android back-gesture edges.
            grip.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                    v.setSystemGestureExclusionRects(java.util.Collections.singletonList(
                            new android.graphics.Rect(0, 0, r-l, b-t))));
        }
        TextView toggle = text(collapsed ? "+" : "−"); toggle.setContentDescription("Collapse or expand shortcuts");
        toggle.setTextColor(MobileStyle.GOLD); styleKey(toggle);
        head.addView(toggle, new LinearLayout.LayoutParams(scaled(28), scaled(32)));
        toggle.setOnClickListener(v -> { collapsed = !collapsed; savePosition(); rebuild(); });
        if (!collapsed) {
            ScrollView scroll = new ScrollView(activity);
            shortcutScroll = scroll;
            scroll.setVerticalScrollBarEnabled(true);
            scroll.setScrollbarFadingEnabled(false);
            int room = getHeight() > 0 ? getHeight()-getPaddingTop()-getPaddingBottom() : dp(240);
            int count = Integer.bitCount(keys & ((1 << ControlSettings.SHORTCUTS.length)-1));
            int height = scrollHeight(room, count);
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, height));
            LinearLayout list = new LinearLayout(activity); list.setOrientation(LinearLayout.VERTICAL); scroll.addView(list);
            for (int n=0; n<ControlSettings.SHORTCUTS.length; n++) {
                if ((keys & (1 << n)) == 0) continue;
                final int key = n;
                TextView button = text(ControlSettings.SHORTCUTS[n]);
                button.setTextSize(12 * size / 100f);
                button.setSingleLine(true);
                button.setEllipsize(android.text.TextUtils.TruncateAt.END);
                button.setPadding(dp(3), 0, dp(3), 0);
                button.setContentDescription(ControlSettings.SHORTCUTS[n]);
                styleKey(button);
                LinearLayout.LayoutParams keyParams = new LinearLayout.LayoutParams(-1, scaled(30));
                keyParams.setMargins(dp(3), dp(2), dp(5), dp(2));
                list.addView(button, keyParams);
                button.setOnClickListener(v -> invoke(key, false));
                if (n >= 8) {
                    button.setContentDescription(ControlSettings.SHORTCUTS[n] + ", hold to assign");
                    button.setOnLongClickListener(v -> { invoke(key, true); return true; });
                }
            }
            TextView resize = text("Resize ↕"); resize.setTextColor(MobileStyle.MUTED);
            resize.setContentDescription("Drag to resize shortcut rail");
            panel.addView(resize, new LinearLayout.LayoutParams(-1, scaled(24)));
            resize.setOnTouchListener(new OnTouchListener() {
                float start; int original;
                public boolean onTouch(View v, MotionEvent e) {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { start=e.getRawY(); original=size; return true; }
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                        size = Math.max(75, Math.min(150, original + Math.round((e.getRawY()-start) / getResources().getDisplayMetrics().density)));
                        position.edit().putInt("size", size).apply(); rebuild(); return true;
                    }
                    return true;
                }
            });
        }
        panel.setVisibility(active ? VISIBLE : GONE);
        requestLayout();
    }
    private int scrollHeight(int room, int count) {
        return Math.max(0, Math.min((scaled(30) + dp(4)) * Math.min(count, 4),
                room - scaled(32) - scaled(24)));
    }
    private static float fraction(float n) { return Float.isFinite(n) ? Math.max(0, Math.min(1, n)) : 0; }
    private int travelX() { return Math.max(0, getWidth()-getPaddingLeft()-getPaddingRight()-panel.getWidth()); }
    private int travelY() { return Math.max(0, getHeight()-getPaddingTop()-getPaddingBottom()-panel.getHeight()); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (panel != null && panel.getVisibility() == VISIBLE) {
            if (dragging) move(panel.getX(), panel.getY());
            else move(getPaddingLeft() + fx * travelX(), getPaddingTop() + fy * travelY());
        }
    }
    private void move(float x, float y) {
        int left=getPaddingLeft(), top=getPaddingTop();
        panel.setX(Math.max(left, Math.min(x, Math.max(left, getWidth()-getPaddingRight()-panel.getWidth()))));
        panel.setY(Math.max(top, Math.min(y, Math.max(top, getHeight()-getPaddingBottom()-panel.getHeight()))));
    }
    private void savePosition() {
        fx = fraction((panel.getX()-getPaddingLeft())/Math.max(1, travelX()));
        fy = fraction((panel.getY()-getPaddingTop())/Math.max(1, travelY()));
        position.edit().putFloat("x", fx).putFloat("y", fy).putBoolean("collapsed", collapsed).apply();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (!blocked && e.getPointerCount() > 1) {
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel); cancel.recycle(); blocked = true;
        }
        if (blocked) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) blocked = false;
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w,h,oldw,oldh);
        if (shortcutScroll != null && h != oldh) {
            int count = Integer.bitCount(keys & ((1 << ControlSettings.SHORTCUTS.length)-1));
            ViewGroup.LayoutParams p = shortcutScroll.getLayoutParams();
            p.height = scrollHeight(h-getPaddingTop()-getPaddingBottom(), count);
            shortcutScroll.setLayoutParams(p);
        }
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(poll); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(poll); super.onDetachedFromWindow(); }
    static void invoke(int key, boolean assign) {
        int[] cmd = ShortcutSpec.command(key, assign);
        if (cmd != null) ThorBridge.push(cmd[0], cmd[1], cmd[2]);
    }
}
