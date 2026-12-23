package org.openaok.game;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

final class Immersive {
    static void safeWindow(Activity activity) {
        activity.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = activity.getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            activity.getWindow().setAttributes(p);
        }
    }
    // Android 15+ may enforce edge-to-edge even with a cutout mode set.
    static void padInsets(View view, boolean bars) {
        final int left = view.getPaddingLeft(), top = view.getPaddingTop();
        final int right = view.getPaddingRight(), bottom = view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((v, in) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.displayCutout()
                        | (bars ? WindowInsets.Type.systemBars() : 0));
                l=i.left; t=i.top; r=i.right; b=i.bottom;
            } else {
                l=bars ? in.getSystemWindowInsetLeft() : 0;
                t=bars ? in.getSystemWindowInsetTop() : 0;
                r=bars ? in.getSystemWindowInsetRight() : 0;
                b=bars ? in.getSystemWindowInsetBottom() : 0;
                if (Build.VERSION.SDK_INT >= 28 && in.getDisplayCutout() != null) {
                    android.view.DisplayCutout c = in.getDisplayCutout();
                    l=Math.max(l,c.getSafeInsetLeft()); t=Math.max(t,c.getSafeInsetTop());
                    r=Math.max(r,c.getSafeInsetRight()); b=Math.max(b,c.getSafeInsetBottom());
                }
            }
            v.setPadding(left+l, top+t, right+r, bottom+b);
            return in;
        });
    }
    static void apply(Activity activity) {
        safeWindow(activity);
        View decor = activity.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            activity.getWindow().setDecorFitsSystemWindows(true);
            WindowInsetsController c = decor.getWindowInsetsController();
            if (c != null) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
                return;
            }
        }
        // The controller may be unavailable until the view is attached.
        // Window focus callbacks reapply the modern flags after attachment.
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    private Immersive() {}
}
