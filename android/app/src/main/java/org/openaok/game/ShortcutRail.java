package org.openaok.game;

import android.app.Activity;
import android.content.Intent;
import android.view.*;
import android.widget.*;

/** A fixed in-activity overlay above SDL's SurfaceView. Only the panel consumes input. */
final class ShortcutRail extends FrameLayout {
    private final Activity activity;
    private final int keys, opacity, size;
    private final android.content.SharedPreferences state;
    private LinearLayout panel;
    private ScrollView scroll;
    private boolean collapsed, captured, blocked, active;
    private final Runnable poll = new Runnable() {
        public void run() {
            boolean now=false;
            try { now=ThorBridge.worldActive(); } catch (UnsatisfiedLinkError ignored) {}
            setWorldVisible(now);
            postDelayed(this,250);
        }
    };
    ShortcutRail(Activity a, Intent i) {
        super(a); activity=a;
        state=a.getSharedPreferences("rail-position",0);
        keys=i.getIntExtra("keys",ControlSettings.DEFAULT_KEYS);
        opacity=Math.max(30,Math.min(100,i.getIntExtra("opacity",85)));
        size=Math.max(75,Math.min(150,i.getIntExtra("size",90)));
        collapsed=state.getBoolean("collapsed",false);
        setElevation(dp(12)); setFocusable(false); rebuild();
    }
    void setWorldVisible(boolean now) {
        if (now == active) return;
        active=now; panel.setVisibility(now ? VISIBLE : GONE);
        if (now) { position(); bringToFront(); }
        Diagnostics.stage(activity, now ? "Shortcut rail visible" : "Shortcut rail hidden");
    }
    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private int scaled(float n) { return dp(n*size/100f); }
    private TextView key(String s, boolean header) {
        TextView t=new TextView(activity); t.setText(s); t.setGravity(Gravity.CENTER);
        MedievalStyle.type(t,header ? 13 : 12,header ? MedievalStyle.GOLD : MedievalStyle.INK,header);
        t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setBackground(MedievalStyle.surface(activity,R.drawable.launcher_wood,true)); return t;
    }
    private String shortName(int n) {
        String[] names={"Cancel","Villager","Army","Town Ctr","Find","Menu","Objectives","Tech tree",
                "Group 1","Group 2","Group 3","Group 4"};
        return names[n];
    }
    private void rebuild() {
        removeAllViews(); scroll=null;
        panel=new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(MedievalStyle.surface(activity,R.drawable.launcher_stone,true));
        panel.setAlpha(opacity/100f); panel.setPadding(dp(3),dp(3),dp(3),dp(3));
        LayoutParams p=new LayoutParams(scaled(collapsed ? 62 : 104),-2,Gravity.RIGHT|Gravity.TOP);
        addView(panel,p);
        TextView toggle=key(collapsed ? "Keys +" : "Keys −",true);
        toggle.setContentDescription(collapsed ? "Expand shortcuts" : "Collapse shortcuts");
        panel.addView(toggle,-1,scaled(30));
        toggle.setOnClickListener(v -> {
            collapsed=!collapsed; state.edit().putBoolean("collapsed",collapsed).apply(); rebuild();
        });
        if (!collapsed) {
            scroll=new ScrollView(activity); scroll.setScrollbarFadingEnabled(false);
            panel.addView(scroll,-1,scaled(33)*4);
            LinearLayout list=new LinearLayout(activity); list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            for (int n=0;n<ControlSettings.SHORTCUTS.length;n++) {
                if ((keys & (1<<n))==0) continue;
                final int k=n; TextView button=key(shortName(n),false);
                button.setContentDescription(ControlSettings.SHORTCUTS[n]);
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,scaled(30));
                bp.setMargins(dp(2),dp(1),dp(2),dp(1)); list.addView(button,bp);
                button.setOnClickListener(v -> invoke(k,false));
                if (n>=8) {
                    button.setContentDescription(ControlSettings.SHORTCUTS[n]+", hold to assign");
                    button.setOnLongClickListener(v -> { invoke(k,true); return true; });
                }
            }
            if (list.getChildCount()<4) {
                ViewGroup.LayoutParams sp=scroll.getLayoutParams();
                sp.height=scaled(33)*list.getChildCount(); scroll.setLayoutParams(sp);
            }
        }
        panel.setVisibility(active ? VISIBLE : GONE); position();
    }
    private void position() {
        if (panel==null) return;
        LayoutParams p=(LayoutParams)panel.getLayoutParams();
        if (p==null) return;
        // Keep the keys above the bottom command panel and away from the top bar.
        int h=getHeight();
        p.rightMargin=dp(5); p.topMargin=Math.max(dp(22),Math.round(h*.13f));
        if (scroll!=null && h>0) {
            ViewGroup.LayoutParams sp=scroll.getLayoutParams();
            int max=Math.max(scaled(30),Math.round(h*.47f)-scaled(30));
            int count=Integer.bitCount(keys & ((1<<ControlSettings.SHORTCUTS.length)-1));
            int height=Math.min(scaled(33)*count,max);
            if (sp.height!=height) { sp.height=height; scroll.setLayoutParams(sp); }
        }
        panel.setLayoutParams(p);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) { super.onSizeChanged(w,h,ow,oh); post(this::position); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action=e.getActionMasked();
        if (action==MotionEvent.ACTION_DOWN) {
            captured=active && panel.getVisibility()==VISIBLE &&
                    e.getX()>=panel.getLeft() && e.getX()<panel.getRight() &&
                    e.getY()>=panel.getTop() && e.getY()<panel.getBottom();
            blocked=false;
            if (!captured) return false;
        }
        if (!captured) return false;
        if (!blocked && e.getPointerCount()>1) {
            MotionEvent cancel=MotionEvent.obtain(e); cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel); cancel.recycle(); blocked=true;
        }
        if (!blocked) super.dispatchTouchEvent(e);
        if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) { captured=false; blocked=false; }
        return true;
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(poll); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(poll); super.onDetachedFromWindow(); }
    static void invoke(int key, boolean assign) {
        int[] cmd=ShortcutSpec.command(key,assign);
        if (cmd!=null) ThorBridge.push(cmd[0],cmd[1],cmd[2]);
    }
}
