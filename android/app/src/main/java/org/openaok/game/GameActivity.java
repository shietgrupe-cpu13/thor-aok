package org.openaok.game;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.window.OnBackInvokedDispatcher;

import org.libsdl.app.SDLActivity;

/**
 * The game: SDL's activity, running the engine in libmain.so (built by
 * android/app/jni/CMakeLists.txt) on top of libSDL2.so. It also tells the
 * engine whether a mouse is plugged in, whenever a device comes or goes: with
 * one the map scrolls at the screen's edges, as on a desktop (src/hal/Touch).
 *
 * The back gesture is the game's Escape (src/hal/Window), never the end of the
 * game: since Android 13 the system takes it before any key event, so it is
 * caught here and handed to the engine as the back key. When the game ends,
 * the process ends with it, so the next start loads everything afresh rather
 * than finding the last game's art in memory, made for a renderer since gone.
 */
public class GameActivity extends SDLActivity implements InputManager.InputDeviceListener {
    private static native void nativeMouseAttached(boolean attached);
    /** Intent extra: true keeps the whole interface on the top screen, as upstream. */
    public static final String EXTRA_SINGLE = "single";
    private ThorScreens screens;
    private MobileHud hud;

    @Override
    protected String[] getLibraries() {
        return new String[] { "SDL2", "main" };
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The AYN Thor: the interface goes to the deck on the second screen
        // and the map takes the whole top screen (src/thor/Thor.cpp).
        Immersive.apply(this);
        Diagnostics.stage(this, "Game activity started");
        hud = new MobileHud(this);
        if (mLayout != null) mLayout.addView(hud, new ViewGroup.LayoutParams(-1, -1));
        screens = new ThorScreens(this);
        screens.start();
        updateDisplayMode();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {
                    onNativeKeyDown(KeyEvent.KEYCODE_BACK);
                    onNativeKeyUp(KeyEvent.KEYCODE_BACK);
                });
        }
    }

    @Override
    protected void onDestroy() {
        if (hud != null) hud.stop();
        if (screens != null) {
            screens.stop();
            screens = null;
        }
        super.onDestroy();
        System.exit(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Immersive.apply(this);
        if (hud != null) hud.start();
        if (screens != null) screens.resume();
        inputs().registerInputDeviceListener(this, null);
        reportMouse();
    }

    @Override
    protected void onPause() {
        if (hud != null) hud.stop();
        try { ThorBridge.cancelTouch(); } catch (UnsatisfiedLinkError ignored) {}
        inputs().unregisterInputDeviceListener(this);
        if (screens != null) screens.pause();
        super.onPause();
    }

    boolean useSecondary() {
        return !getIntent().getBooleanExtra(EXTRA_SINGLE, false) && MobileSettings.value(this, "mode", 0) == 0;
    }

    void updateDisplayMode() {
        boolean dual = screens != null && screens.deck() != null;
        boolean mobile = !dual && MobileSettings.value(this, "mode", 0) != 2;
        try {
            ThorBridge.setDualScreen(dual);
            int fps = MobileSettings.value(this, "fps", 1);
            ThorBridge.configureMobile(mobile, getResources().getDisplayMetrics().density,
                    MobileSettings.value(this, "pan", 100), MobileSettings.value(this, "zoom", 100),
                    MobileSettings.flag(this, "edge", false), hud != null && hud.box(),
                    hud != null && hud.additive(), MobileSettings.flag(this, "double", true),
                    fps == 0 ? 30 : fps == 1 ? 60 : 0, MobileSettings.value(this, "render", 100),
                    MobileSettings.flag(this, "perf", false));
        } catch (UnsatisfiedLinkError ignored) {}
        if (hud != null) { hud.setActive(mobile); hud.refreshInsets(); }
    }

    void mobileSettings() {
        MobileSettings.show(this, () -> {
            if (screens != null) screens.refresh();
            updateDisplayMode();
            Immersive.apply(this);
        });
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) Immersive.apply(this);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            try { ThorBridge.cancelTouch(); } catch (UnsatisfiedLinkError ignored) {}
        }
        return super.dispatchTouchEvent(e);
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Diagnostics.stage(this, "Memory pressure level " + level);
    }

    @Override public void onInputDeviceAdded(int id) { reportMouse(); }
    @Override public void onInputDeviceRemoved(int id) { reportMouse(); }
    @Override public void onInputDeviceChanged(int id) { reportMouse(); }

    private InputManager inputs() {
        return (InputManager) getSystemService(Context.INPUT_SERVICE);
    }

    private void reportMouse() {
        boolean mouse = false;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device != null && !device.isVirtual() && device.supportsSource(InputDevice.SOURCE_MOUSE)) {
                mouse = true;
            }
        }
        try {
            nativeMouseAttached(mouse);
        } catch (UnsatisfiedLinkError e) {
            // The engine's library did not load; SDLActivity says so itself.
        }
    }
}
