package org.openaok.game;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.os.Build;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;

// The transparent view owns only the regions it draws. A gesture starting
// outside them is delivered to SDL for its entire lifetime.
final class MobileHud extends View {
    private static final int PANEL = 0xe51b1915, LINE = 0xff796440, GOLD = 0xffedbb65,
            TEXT = 0xfff5eddb, DIM = 0xff9b9383, ACTIVE = 0xff594322;
    private static final int BUTTON = 1, MAP = 2, COMMAND = 3, QUEUE = 4, GROUP = 5,
            RAIL = 6, SCROLL = 7, BOX = 8, ADD = 9, SETTINGS = 10, MENU = 11,
            CANCEL = 12, RAIL_TOGGLE = 13, RAIL_COLLAPSE = 14, CONFIRM = 15;
    private static final class Hit {
        final RectF r; final int kind, value;
        Hit(RectF r, int kind, int value) { this.r = r; this.kind = kind; this.value = value; }
    }
    private final GameActivity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int[] snap = new int[2048], pixels = new int[512 * 256], iconPixels = new int[256 * 256], wh = new int[2];
    private final ArrayList<Hit> hits = new ArrayList<>();
    private final LruCache<Long, Bitmap> icons = new LruCache<>(64);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF safe = new RectF(), map = new RectF(), commands = new RectF(), rail = new RectF();
    private final RectF scratch = new RectF();
    private Bitmap mapBitmap;
    private int serial = -1, length, commandCount;
    private String[] labels = new String[15];
    private String selection = "", perf = "";
    private int[] lastCommands = new int[15 * ThorBridge.COMMAND];
    private boolean active, running, inGame, box, add;
    private float unit = 1, commandScroll, railScroll, downX, downY, lastX, lastY;
    private Hit pressed;
    private boolean moved, longFired, railPreviewRight;
    private long lastMap, lastPerf;

    MobileHud(GameActivity a) {
        super(a);
        activity = a;
        setWillNotDraw(false);
        setContentDescription("Mobile game controls. Use the menu for settings and diagnostics.");
        setFocusable(false);
    }
    boolean box() { return box; }
    boolean additive() { return add; }
    void setActive(boolean on) {
        active = on;
        if (!on) { inGame = false; hits.clear(); pressed = null; }
        invalidate();
    }
    void start() { if (!running) { running = true; handler.post(poll); } }
    void stop() { running = false; handler.removeCallbacksAndMessages(null); pressed = null; }
    private int h(int field) { return snap[1 + field]; }
    private final Runnable poll = new Runnable() {
        public void run() {
            if (!running) return;
            if (active) refresh();
            handler.postDelayed(this, inGame ? 150 : 400);
        }
    };
    private final Runnable longPress = new Runnable() {
        public void run() {
            if (pressed == null || moved) return;
            if (pressed.kind == GROUP) {
                longFired = true;
                ThorBridge.push(ThorBridge.CMD_GROUP_ASSIGN, pressed.value, 0);
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } else if (pressed.kind == COMMAND) {
                int index = pressed.value;
                String help = ThorBridge.text(ThorBridge.TEXT_HELP, index);
                if (!help.isEmpty()) Toast.makeText(activity, help, Toast.LENGTH_LONG).show();
                longFired = true;
            } else if (pressed.kind == RAIL_COLLAPSE) {
                longFired = true;
                railPreviewRight = MobileSettings.flag(activity, "right", false);
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                Toast.makeText(activity, "Drag to either side to move shortcuts", Toast.LENGTH_SHORT).show();
            }
        }
    };
    private void refresh() {
        try {
            length = ThorBridge.snapshot(snap);
            boolean was = inGame;
            inGame = length >= ThorBridge.HEADER + 1 && snap[0] < 1500 && h(ThorBridge.H_IN_GAME) == 1;
            if (!inGame) { hits.clear(); if (was) invalidate(); return; }
            commandCount = Math.min(15, h(ThorBridge.H_COMMANDS));
            int end = 1 + ThorBridge.HEADER + commandCount * ThorBridge.COMMAND;
            if (end > length) { inGame = false; hits.clear(); invalidate(); return; }
            int[] current = Arrays.copyOfRange(snap, 1 + ThorBridge.HEADER, end);
            if (!Arrays.equals(lastCommands, current)) {
                lastCommands = current;
                for (int i = 0; i < commandCount; i++) labels[i] = ThorBridge.text(ThorBridge.TEXT_LABEL, i);
            }
            selection = ThorBridge.text(ThorBridge.TEXT_NAME, 0);
            if (h(ThorBridge.H_MAP_SERIAL) != serial) {
                serial = h(ThorBridge.H_MAP_SERIAL);
                int w = h(ThorBridge.H_MAP_W), hh = h(ThorBridge.H_MAP_H);
                if (w > 0 && hh > 0 && w * hh <= pixels.length && ThorBridge.minimap(pixels) == w * hh) {
                    if (mapBitmap == null || mapBitmap.getWidth() != w || mapBitmap.getHeight() != hh)
                        mapBitmap = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888);
                    mapBitmap.setPixels(pixels, 0, w, 0, 0, w, hh);
                }
            }
            long now = SystemClock.uptimeMillis();
            if (MobileSettings.flag(activity, "perf", false) && now - lastPerf > 1000) {
                lastPerf = now;
                String info = ThorBridge.diagnostics();
                int at = info.lastIndexOf("FPS ");
                perf = at < 0 ? "" : info.substring(at).replace((char) 10, ' ');
            }
            invalidate();
        } catch (UnsatisfiedLinkError ignored) { inGame = false; }
    }
    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        post(this::bounds);
        invalidate();
        return super.onApplyWindowInsets(in);
    }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        post(this::bounds);
    }
    void refreshInsets() { post(this::bounds); invalidate(); }
    private void bounds() {
        unit = getResources().getDisplayMetrics().density * MobileSettings.value(activity, "scale", 100) / 100f;
        float l = 0, t = 0, r = 0, b = 0;
        WindowInsets in = getRootWindowInsets();
        if (in != null) {
            if (Build.VERSION.SDK_INT >= 28 && in.getDisplayCutout() != null) {
                l = in.getDisplayCutout().getSafeInsetLeft(); t = in.getDisplayCutout().getSafeInsetTop();
                r = in.getDisplayCutout().getSafeInsetRight(); b = in.getDisplayCutout().getSafeInsetBottom();
            }
            if (MobileSettings.value(activity, "safe", 0) == 1) {
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
                    l = Math.max(l, bars.left); t = Math.max(t, bars.top);
                    r = Math.max(r, bars.right); b = Math.max(b, bars.bottom);
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                for (int i = 0; i < 4; i++) {
                    android.view.RoundedCorner c = in.getRoundedCorner(i);
                    if (c != null) {
                        float pad = c.getRadius() * .3f;
                        l = Math.max(l, pad); r = Math.max(r, pad);
                        t = Math.max(t, pad); b = Math.max(b, pad);
                    }
                }
            }
        }
        float[] bounds = MobileGeometry.safe(getWidth(), getHeight(), l, t, r, b, 4 * unit);
        safe.set(bounds[0], bounds[1], bounds[2], bounds[3]);
        if (getWidth() > 0 && getHeight() > 0) {
            try { ThorBridge.setInsets(l / getWidth(), t / getHeight(), r / getWidth(), b / getHeight()); }
            catch (UnsatisfiedLinkError ignored) {}
        }
    }
    private void panel(Canvas c, RectF r, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL); c.drawRoundRect(r, 6 * unit, 6 * unit, p);
        p.setColor(LINE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(unit);
        c.drawRoundRect(r, 6 * unit, 6 * unit, p); p.setStyle(Paint.Style.FILL);
    }
    private void label(Canvas c, String text, RectF r, float size, int color) {
        if (text == null) return;
        p.setColor(color); p.setTextSize(size * unit); p.setTextAlign(Paint.Align.CENTER);
        float max = Math.max(0, r.width() - 6 * unit);
        String value = text;
        if (p.measureText(value) > max) {
            int n = p.breakText(value, true, Math.max(0, max - p.measureText("…")), null);
            value = value.substring(0, n) + "…";
        }
        c.drawText(value, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p);
    }
    private RectF rect(float l, float t, float r, float b) { return new RectF(l, t, r, b); }
    private void hit(RectF r, int kind, int value) { hits.add(new Hit(new RectF(r), kind, value)); }
    private void button(Canvas c, RectF r, String name, int kind, int value, boolean on, boolean enabled) {
        panel(c, r, on ? ACTIVE : PANEL); label(c, name, r, name.length() > 6 ? 11 : 13, enabled ? TEXT : DIM);
        if (enabled) hit(r, kind, value);
    }
    private Bitmap icon(int slp, int frame) {
        if (slp <= 0 || frame < 0) return null;
        long key = ((long) slp << 20) | frame;
        Bitmap b = icons.get(key);
        if (b != null) return b;
        int n = ThorBridge.icon(slp, frame, iconPixels, wh);
        if (n <= 0 || wh[0] <= 0 || wh[1] <= 0) return null;
        b = Bitmap.createBitmap(wh[0], wh[1], Bitmap.Config.ARGB_8888);
        b.setPixels(iconPixels, 0, wh[0], 0, 0, wh[0], wh[1]); icons.put(key, b); return b;
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        hits.clear();
        if (!active || !inGame) return;
        if (safe.width() < 200 || safe.height() < 130) return;
        float u = unit, gap = 4 * u, top = safe.top, size = 48 * u;
        boolean right = longFired && pressed != null && pressed.kind == RAIL_COLLAPSE
                ? railPreviewRight : MobileSettings.flag(activity, "right", false);
        float controls = 5 * size + 4 * gap;
        boolean wrap = MobileGeometry.wrapHeader(safe.width(), u);
        float headerBottom = top + size;
        RectF resources = rect(safe.left, top, wrap ? safe.right : safe.right - controls - gap, headerBottom);
        panel(c, resources, PANEL);
        String[] res = {"W " + h(ThorBridge.H_WOOD), "F " + h(ThorBridge.H_FOOD),
                "G " + h(ThorBridge.H_GOLD), "S " + h(ThorBridge.H_STONE),
                h(ThorBridge.H_POP) + "/" + h(ThorBridge.H_POP_CAP), "Age " + (h(ThorBridge.H_AGE) + 1)};
        for (int i = 0; i < res.length; i++) {
            float x = resources.left + resources.width() * i / res.length;
            label(c, res[i], rect(x, top, x + resources.width() / res.length, headerBottom), 13, GOLD);
        }
        hit(resources, 0, 0);
        float cy = wrap ? headerBottom + gap : top;
        float cx = safe.right - controls;
        String[] names = {"Box", "Add", "Rail", "Settings", "Menu"};
        int[] kinds = {BOX, ADD, RAIL_TOGGLE, SETTINGS, MENU};
        for (int i = 0; i < 5; i++) {
            RectF r = rect(cx, cy, cx + size, cy + size);
            button(c, r, names[i], kinds[i], 0, i == 0 ? box : i == 1 && add, true);
            cx += size + gap;
        }
        float ceiling = wrap ? cy + size + gap : headerBottom + gap;
        float mapW = Math.min(170 * u, safe.width() * .25f), mapH = mapW / 2;
        map.set(right ? safe.left : safe.right - mapW, safe.bottom - mapH,
                right ? safe.left + mapW : safe.right, safe.bottom);
        panel(c, map, PANEL);
        if (mapBitmap != null) { p.setColor(Color.WHITE); c.drawBitmap(mapBitmap, null, map, p); }
        if (length > ThorBridge.H_VIEW + 8) {
            android.graphics.Path path = new android.graphics.Path();
            for (int i = 0; i < 4; i++) {
                float x = map.left + h(ThorBridge.H_VIEW + i * 2) * map.width() / 512f;
                float y = map.top + h(ThorBridge.H_VIEW + i * 2 + 1) * map.height() / 256f;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close(); p.setColor(GOLD); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * u);
            c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
        }
        hit(map, MAP, 0);
        boolean railOn = MobileSettings.flag(activity, "rail", true);
        boolean collapsed = MobileSettings.flag(activity, "collapsed", false);
        float railW = 48 * u;
        rail.set(right ? safe.right - railW : safe.left, ceiling,
                right ? safe.right : safe.left + railW, safe.bottom - gap);
        if (railOn && rail.height() > size) {
            int alpha = MobileSettings.value(activity, "opacity", 85) * 255 / 100;
            panel(c, rail, (alpha << 24) | (PANEL & 0xffffff)); hit(rail, RAIL, 0);
            c.save(); c.clipRect(rail);
            String[] shortcuts = collapsed ? new String[]{"+"} :
                    new String[]{"−", "Vill", "Army", "TC", "1", "2", "3", "4", "View"};
            float y = rail.top - railScroll;
            for (int i = 0; i < shortcuts.length; i++, y += size + gap) {
                RectF r = rect(rail.left + gap / 2, y + gap / 2, rail.right - gap / 2, y + size);
                if (!RectF.intersects(r, rail)) continue;
                panel(c, r, PANEL); label(c, shortcuts[i], r, 12, TEXT);
                RectF clipped = new RectF(r); clipped.intersect(rail);
                hit(clipped, i == 0 ? RAIL_COLLAPSE : i >= 4 && i <= 7 ? GROUP : BUTTON, i);
            }
            c.restore();
        }
        float left = right ? map.right + gap : safe.left + (railOn ? railW + gap : 0);
        float end = right ? safe.right - (railOn ? railW + gap : 0) : map.left - gap;
        if (h(ThorBridge.H_SELECTED) > 0 && end - left > 80 * u) {
            commands.set(left, safe.bottom - size, end, safe.bottom);
            panel(c, commands, PANEL); hit(commands, SCROLL, 0);
            float tile = 72 * u, max = Math.max(0, commandCount * (tile + gap) - commands.width());
            commandScroll = Math.min(commandScroll, max);
            c.save(); c.clipRect(commands);
            for (int i = 0; i < commandCount; i++) {
                int base = 1 + ThorBridge.HEADER + i * ThorBridge.COMMAND;
                float x = commands.left + i * (tile + gap) - commandScroll;
                RectF r = rect(x + 2, commands.top + 2, x + tile, commands.bottom - 2);
                if (!RectF.intersects(r, commands)) continue;
                panel(c, r, PANEL);
                Bitmap image = icon(snap[base + 2], snap[base + 3]);
                if (image != null) {
                    float z = Math.min(32 * u / image.getWidth(), 26 * u / image.getHeight());
                    float iw = image.getWidth() * z, ih = image.getHeight() * z;
                    p.setColor(Color.WHITE);
                    c.drawBitmap(image, null, rect(r.centerX() - iw / 2, r.top + 2 * u,
                            r.centerX() + iw / 2, r.top + 2 * u + ih), p);
                }
                RectF text = rect(r.left, r.centerY(), r.right, r.bottom);
                boolean enabled = snap[base + 4] != 0;
                label(c, labels[i], text, 11, enabled ? TEXT : DIM);
                RectF clipped = new RectF(r);
                if (enabled && clipped.intersect(commands)) hit(clipped, COMMAND, i);
            }
            c.restore();
            RectF info = rect(left, commands.top - size * .75f, end, commands.top - gap);
            panel(c, info, PANEL);
            label(c, selection + "  " + h(ThorBridge.H_HP) + "/" + h(ThorBridge.H_MAX_HP), info, 13, TEXT);
            if (h(ThorBridge.H_QUEUE_TOTAL) > 0) {
                float progress = Math.max(0, Math.min(1, (float) h(ThorBridge.H_QUEUE_DONE) / h(ThorBridge.H_QUEUE_TOTAL)));
                p.setColor(GOLD);
                c.drawRect(info.left, info.bottom - 2 * u, info.left + info.width() * progress, info.bottom, p);
            }
            hit(info, 0, 0);
            int q = Math.min(15, h(ThorBridge.H_QUEUE));
            int qb = 1 + ThorBridge.HEADER + commandCount * ThorBridge.COMMAND;
            for (int i = 0; i < q && qb + (i + 1) * ThorBridge.QUEUE <= length; i++) {
                float x = left + i * size;
                if (x + size > end) break;
                RectF r = rect(x, info.top - size, x + size - gap, info.top - gap);
                button(c, r, "×" + snap[qb + i * ThorBridge.QUEUE + 2], QUEUE,
                        snap[qb + i * ThorBridge.QUEUE], false, true);
            }
        }
        if ((h(ThorBridge.H_FLAGS) & (4 | 8 | ThorBridge.F_PLACING)) != 0) {
            RectF r = rect(safe.centerX() - 108 * u, ceiling, safe.centerX() - 4 * u, ceiling + size);
            button(c, r, "Cancel", CANCEL, 0, false, true);
            button(c, rect(safe.centerX() + 4 * u, ceiling, safe.centerX() + 108 * u, ceiling + size), "Confirm",
                    CONFIRM, 0, false, (h(ThorBridge.H_FLAGS) & 8) != 0);
        }
        if (MobileSettings.flag(activity, "perf", false)) {
            RectF r = rect(safe.centerX() - 155 * u, safe.bottom - 26 * u,
                    safe.centerX() + 155 * u, safe.bottom);
            panel(c, r, PANEL); label(c, perf, r, 12, GOLD);
        }
    }
    private Hit find(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).r.contains(x, y)) return hits.get(i);
        return null;
    }
    private void mapPush(float x, float y, boolean force) {
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastMap < 32) return;
        lastMap = now;
        int a = (int) (65535 * MobileGeometry.fraction(x, map.left, map.width()));
        int b = (int) (65535 * MobileGeometry.fraction(y, map.top, map.height()));
        ThorBridge.push(ThorBridge.CMD_MINIMAP, a, b);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
            if (!active || !inGame || (pressed = find(x, y)) == null) return false;
            downX = lastX = x; downY = lastY = y; moved = longFired = false;
            if (pressed.kind == MAP) mapPush(x, y, true);
            if (pressed.kind == GROUP || pressed.kind == COMMAND || pressed.kind == RAIL_COLLAPSE)
                handler.postDelayed(longPress, 450);
            return true;
        case MotionEvent.ACTION_POINTER_DOWN:
            moved = true; handler.removeCallbacks(longPress); return true;
        case MotionEvent.ACTION_MOVE:
            if (pressed == null) return true;
            if (longFired && pressed.kind == RAIL_COLLAPSE) {
                railPreviewRight = x > safe.centerX(); invalidate(); return true;
            }
            if (Math.hypot(x - downX, y - downY) > 8 * unit) {
                moved = true; handler.removeCallbacks(longPress);
            }
            if (pressed.kind == MAP && !moved || pressed.kind == MAP && e.getPointerCount() == 1) mapPush(x, y, false);
            if (pressed.kind == SCROLL || pressed.kind == COMMAND) {
                if (moved) commandScroll = Math.max(0, Math.min(Math.max(0, commandCount * 76 * unit - commands.width()), commandScroll + lastX - x));
            }
            if (pressed.kind == RAIL || pressed.kind == GROUP || pressed.kind == BUTTON) {
                if (moved) railScroll = Math.max(0, Math.min(Math.max(0, 9 * 52 * unit - rail.height()), railScroll + lastY - y));
            }
            lastX = x; lastY = y; invalidate(); return true;
        case MotionEvent.ACTION_UP:
            handler.removeCallbacks(longPress);
            if (pressed != null) {
                int k = pressed.kind, v = pressed.value;
                if (k == RAIL_COLLAPSE && longFired) MobileSettings.put(activity, "right", railPreviewRight);
                else if (k == MAP) mapPush(x, y, true);
                else if (!moved && !longFired && pressed.r.contains(x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    if (k == COMMAND) {
                        int base = 1 + ThorBridge.HEADER + v * ThorBridge.COMMAND;
                        ThorBridge.push(ThorBridge.CMD_COMMAND, snap[base], add ? 1 : 0);
                    } else if (k == QUEUE) ThorBridge.push(ThorBridge.CMD_CANCEL_QUEUE, v, 0);
                    else if (k == GROUP) ThorBridge.push(ThorBridge.CMD_GROUP_SELECT, v, 0);
                    else if (k == BUTTON) {
                        if (v == 1) ThorBridge.push(ThorBridge.CMD_IDLE_VILLAGER, 0, 0);
                        if (v == 2) ThorBridge.push(ThorBridge.CMD_IDLE_MILITARY, 0, 0);
                        if (v == 3) ThorBridge.push(ThorBridge.CMD_TOWN_CENTER, 0, 0);
                        if (v == 8) ThorBridge.push(ThorBridge.CMD_GAME, ThorBridge.GAME_TO_SELECTED, 0);
                    } else if (k == BOX || k == ADD) {
                        if (k == BOX) box = !box; else add = !add;
                        activity.updateDisplayMode();
                    } else if (k == SETTINGS) activity.mobileSettings();
                    else if (k == MENU) ThorBridge.push(ThorBridge.CMD_MENU, 0, 0);
                    else if (k == CANCEL) ThorBridge.push(ThorBridge.CMD_CANCEL_PLACEMENT, 0, 0);
                    else if (k == CONFIRM) ThorBridge.push(ThorBridge.CMD_CONFIRM_PLACEMENT, 0, 0);
                    else if (k == RAIL_TOGGLE) {
                        MobileSettings.put(activity, "rail", !MobileSettings.flag(activity, "rail", true));
                    } else if (k == RAIL_COLLAPSE) {
                        MobileSettings.put(activity, "collapsed", !MobileSettings.flag(activity, "collapsed", false));
                        railScroll = 0;
                    }
                }
            }
            pressed = null; invalidate(); return true;
        case MotionEvent.ACTION_CANCEL:
            handler.removeCallbacks(longPress); pressed = null; return true;
        default: return true;
        }
    }
}
