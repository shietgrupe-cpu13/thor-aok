package org.openaok.game;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.util.HashMap;

/** Original textured surfaces for Android screens only. */
final class MedievalStyle {
    static final int GOLD=0xffe6bd70, INK=0xfff5e5c4, MUTED=0xffc8b48e, EDGE=0xff9b7541;
    private static final HashMap<Integer, Bitmap> images = new HashMap<>();
    static int dp(View v, float n) { return Math.round(n*v.getResources().getDisplayMetrics().density); }
    static void type(TextView v, float size, int color, boolean bold) {
        v.setTypeface(Typeface.create("serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        v.setTextSize(size); v.setTextColor(color);
    }
    static Drawable surface(Context c, int image, boolean trim) {
        Bitmap b;
        synchronized(images) {
            b=images.get(image);
            if (b==null) { b=BitmapFactory.decodeResource(c.getResources(), image); images.put(image,b); }
        }
        return new Texture(b, trim, c.getResources().getDisplayMetrics().density);
    }
    private static final class Texture extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final BitmapShader shader;
        final boolean trim;
        final float density;
        Texture(Bitmap b, boolean trim, float density) {
            shader=new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            this.trim=trim; this.density=density;
        }
        @Override public void draw(Canvas c) {
            Rect r=getBounds(); if (r.isEmpty()) return;
            p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setShader(shader);
            c.drawRect(r,p); p.setShader(null);
            if (!trim) return;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2*density); p.setColor(0xff25190f);
            c.drawRect(r.left+density,r.top+density,r.right-density,r.bottom-density,p);
            p.setStrokeWidth(density); p.setColor(EDGE);
            c.drawRect(r.left+3*density,r.top+3*density,r.right-3*density,r.bottom-3*density,p);
            p.setColor(GOLD); p.setStyle(Paint.Style.FILL);
            for (float x : new float[]{r.left+6*density,r.right-6*density})
                for (float y : new float[]{r.top+6*density,r.bottom-6*density})
                    c.drawCircle(x,y,1.6f*density,p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }
    static void button(Button b, boolean primary) {
        Context c=b.getContext();
        StateListDrawable states=new StateListDrawable();
        GradientDrawable disabled=new GradientDrawable();
        disabled.setColor(0xff40382c); disabled.setStroke(dp(b,1),0xff78664c);
        states.addState(new int[]{-android.R.attr.state_enabled},disabled);
        states.addState(new int[]{},surface(c,primary ? R.drawable.launcher_parchment : R.drawable.launcher_wood,true));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55e6bd70),states,null));
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},
                new int[]{MUTED,primary ? 0xff392510 : INK}));
        b.setTypeface(Typeface.create("serif",Typeface.BOLD)); b.setAllCaps(false);
        b.setTextSize(primary ? 24 : 15); b.setMinHeight(dp(b,primary ? 58 : 44));
        b.setPadding(dp(b,12),dp(b,6),dp(b,12),dp(b,6)); b.setStateListAnimator(null);
    }
    static void dress(android.app.AlertDialog dialog) {
        if (dialog.getWindow()!=null)
            dialog.getWindow().setBackgroundDrawable(surface(dialog.getContext(),R.drawable.launcher_wood,true));
        for (int which : new int[]{-1,-2,-3}) {
            Button b=dialog.getButton(which);
            if (b!=null) { b.setTextColor(GOLD); b.setTypeface(Typeface.create("serif",Typeface.BOLD)); }
        }
        TextView message=dialog.findViewById(android.R.id.message);
        if (message!=null) { message.setTextColor(INK); message.setTypeface(Typeface.create("serif",Typeface.NORMAL)); }
    }
    static android.app.AlertDialog show(android.app.AlertDialog.Builder builder) {
        android.app.AlertDialog dialog=builder.show(); dress(dialog); return dialog;
    }
    static void screen(View v) { v.setBackground(surface(v.getContext(),R.drawable.launcher_stone,false)); }
    static void progress(android.widget.ProgressBar b) {
        b.setProgressTintList(ColorStateList.valueOf(GOLD));
        b.setProgressBackgroundTintList(ColorStateList.valueOf(0xff53422d));
    }
    static final class Emblem extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Emblem(Context c) { super(c); setContentDescription("OpenAoK emblem"); }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(), h=getHeight(), s=Math.min(w,h);
            c.save(); c.translate((w-s)/2,(h-s)/2); c.scale(s/64,s/64);
            Path shield=new Path(); shield.moveTo(9,8); shield.lineTo(55,8);
            shield.lineTo(53,36); shield.quadTo(49,49,32,58);
            shield.quadTo(15,49,11,36); shield.close();
            p.setColor(0xff50321b); c.drawPath(shield,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(GOLD); c.drawPath(shield,p);
            p.setStyle(Paint.Style.FILL); p.setTypeface(Typeface.create("serif",Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(31); c.drawText("O",32,39,p);
            p.setStrokeWidth(1); p.setStyle(Paint.Style.STROKE); c.drawLine(21,45,43,45,p);
            p.setStyle(Paint.Style.FILL); c.restore();
        }
    }
    private MedievalStyle() {}
}
