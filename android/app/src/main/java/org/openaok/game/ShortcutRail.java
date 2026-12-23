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
    private boolean collapsed, captured, blocked, active, dragging;
    private float fractionX, fractionY;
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
        fractionX=fraction(state.getFloat("positionX",1f));
        fractionY=fraction(state.getFloat("positionY",.13f));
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
        LayoutParams p=new LayoutParams(scaled(collapsed ? 76 : 112),-2,Gravity.LEFT|Gravity.TOP);
        addView(panel,p);
        LinearLayout header=new LinearLayout(activity);
        panel.addView(header,-1,scaled(30));
        TextView grip=key("⋮",true); grip.setContentDescription("Drag shortcuts");
        header.addView(grip,scaled(25),-1);
        grip.setOnTouchListener(new OnTouchListener() {
            float downX, downY, startX, startY;
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging=true; downX=e.getRawX(); downY=e.getRawY();
                    startX=panel.getX(); startY=panel.getY(); return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging) dragTo(startX+e.getRawX()-downX,startY+e.getRawY()-downY);
                    return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        dragging=false;
                        state.edit().putFloat("positionX",fractionX).putFloat("positionY",fractionY).apply();
                    }
                    return true;
                default: return true;
                }
            }
        });
        if (android.os.Build.VERSION.SDK_INT>=29) {
            grip.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) ->
                v.setSystemGestureExclusionRects(java.util.Collections.singletonList(
                    new android.graphics.Rect(0,0,r-l,b-t))));
        }
        TextView toggle=key(collapsed ? "Keys +" : "Keys −",true);
        toggle.setContentDescription(collapsed ? "Expand shortcuts" : "Collapse shortcuts");
        header.addView(toggle,new LinearLayout.LayoutParams(0,-1,1));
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
    private static float fraction(float n) {
        return Float.isFinite(n) ? Math.max(0,Math.min(1,n)) : 0;
    }
    private float travelX() { return Math.max(0,getWidth()-panel.getWidth()); }
    private float travelY() { return Math.max(0,getHeight()-panel.getHeight()); }
    private void dragTo(float x,float y) {
        if (panel.getWidth()==0 || panel.getHeight()==0) return;
        float tx=travelX(), ty=travelY();
        x=Math.max(0,Math.min(x,tx)); y=Math.max(0,Math.min(y,ty));
        fractionX=tx>0 ? x/tx : 0; fractionY=ty>0 ? y/ty : 0;
        panel.setX(x); panel.setY(y);
    }
    private void placePanel() {
        if (panel==null || dragging || panel.getWidth()==0 || panel.getHeight()==0) return;
        panel.setX(fractionX*travelX()); panel.setY(fractionY*travelY());
    }
    private void position() {
        if (panel==null) return;
        int h=getHeight();
        if (scroll!=null && h>0) {
            ViewGroup.LayoutParams sp=scroll.getLayoutParams();
            int max=Math.max(scaled(30),Math.round(h*.47f)-scaled(30));
            int count=Integer.bitCount(keys & ((1<<ControlSettings.SHORTCUTS.length)-1));
            int height=Math.min(scaled(33)*count,max);
            if (sp.height!=height) { sp.height=height; scroll.setLayoutParams(sp); }
        }
        placePanel();
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        super.onLayout(changed,l,t,r,b); placePanel();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        super.onSizeChanged(w,h,ow,oh); post(this::position);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action=e.getActionMasked();
        if (action==MotionEvent.ACTION_DOWN) {
            captured=active && panel.getVisibility()==VISIBLE &&
                    e.getX()>=panel.getX() && e.getX()<panel.getX()+panel.getWidth() &&
                    e.getY()>=panel.getY() && e.getY()<panel.getY()+panel.getHeight();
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
