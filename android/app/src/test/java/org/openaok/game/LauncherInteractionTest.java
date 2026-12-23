package org.openaok.game;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import java.io.File;
import java.io.FileWriter;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LauncherInteractionTest {
    private View find(View root, String text) {
        if (root instanceof TextView && ((TextView)root).getText().toString().equals(text)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)root;
            for (int n=0; n<group.getChildCount(); ++n) {
                View found = find(group.getChildAt(n),text); if (found != null) return found;
            }
        }
        return null;
    }
    @Test public void playRequiresDataAndButtonsOpenTheirDestinations() throws Exception {
        ReleaseInfo.accept(RuntimeEnvironment.getApplication());
        File base = RuntimeEnvironment.getApplication().getFilesDir();
        File game = new File(base,"game"); CopyActivity.removeTree(game);
        CopyActivity first = Robolectric.buildActivity(CopyActivity.class).setup().get();
        View root = first.getWindow().getDecorView();
        assertEquals(View.VISIBLE, find(root,"Play").getVisibility());
        assertFalse(find(root,"Play").isEnabled());
        View settings = find(root,"Touch and shortcut settings"); assertNotNull(settings);
        settings.performClick();
        assertNotNull(org.robolectric.Shadows.shadowOf(first).getNextStartedActivity());
        assertNotNull(find(root,"Convert game folder (HD or classic)"));
        File rules = new File(game,"assets/extracted_data/rules.json");
        assertTrue(rules.getParentFile().mkdirs());
        try (FileWriter w = new FileWriter(rules)) { w.write("{}"); }
        try (FileWriter w = new FileWriter(new File(game,".installed"))) { w.write("" + BuildConfig.DATA_VERSION); }
        CopyActivity second = Robolectric.buildActivity(CopyActivity.class).setup().get();
        View play = find(second.getWindow().getDecorView(),"Play");
        assertEquals(View.VISIBLE,play.getVisibility()); assertTrue(play.isEnabled()); play.performClick();
        assertTrue(new File(game, "build").isDirectory());
        Intent intent = org.robolectric.Shadows.shadowOf(second).getNextStartedActivity();
        assertEquals(GameActivity.class.getName(),intent.getComponent().getClassName());
        CopyActivity.removeTree(game);
    }
    @Test public void termsAreAcceptedOnceAndSetupIsOffered() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("release-consent", 0).edit().clear().commit();
        CopyActivity first = Robolectric.buildActivity(CopyActivity.class).setup().get();
        android.app.AlertDialog terms = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(terms.isShowing());
        assertFalse(ReleaseInfo.accepted(context));
        terms.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        assertTrue(ReleaseInfo.accepted(context));
        android.app.AlertDialog setup = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotSame(terms, setup);
        setup.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        first.finish();
        CopyActivity second = Robolectric.buildActivity(CopyActivity.class).setup().get();
        assertFalse(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertTrue(ReleaseInfo.accepted(context));
        second.finish();
    }
    @Test public void creditsRemainAvailableAfterAcceptance() {
        ReleaseInfo.accept(RuntimeEnvironment.getApplication());
        CopyActivity activity = Robolectric.buildActivity(CopyActivity.class).setup().get();
        View credits = find(activity.getWindow().getDecorView(), "About and credits");
        assertNotNull(credits);
        credits.performClick();
        assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
    }
    @Test public void conversionGateRejectsConcurrentOwners() {
        assertTrue(ConversionGate.acquire());
        try {
            assertTrue(ConversionGate.running());
            assertFalse(ConversionGate.acquire());
        } finally { ConversionGate.release(); }
        assertTrue(ConversionGate.acquire());
        ConversionGate.release();
    }
    @Test public void railCanCollapseAndExpand() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ShortcutRail rail = new ShortcutRail(activity, new Intent());
        View toggle = find(rail,"−"); assertNotNull(toggle); toggle.performClick();
        assertNotNull(find(rail,"+")); find(rail,"+").performClick();
        assertNotNull(find(rail,"Cancel / deselect"));
        find(rail,"Cancel / deselect").performClick();
    }
    @Test public void railCanMoveToEveryScreenEdge() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ShortcutRail rail = new ShortcutRail(activity, new Intent());
        View grip = find(rail, "≡ Move");
        View panel = (View) grip.getParent().getParent();
        panel.setVisibility(View.VISIBLE);
        int width = 1200, height = 600;
        rail.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        rail.layout(0, 0, width, height);
        android.view.MotionEvent down = android.view.MotionEvent.obtain(0, 0, 0, 10, 10, 0);
        android.view.MotionEvent move = android.view.MotionEvent.obtain(0, 10, 2, 10000, 10000, 0);
        android.view.MotionEvent up = android.view.MotionEvent.obtain(0, 20, 1, 10000, 10000, 0);
        grip.dispatchTouchEvent(down); grip.dispatchTouchEvent(move); grip.dispatchTouchEvent(up);
        down.recycle(); move.recycle(); up.recycle();
        assertEquals(width - rail.getPaddingRight(), panel.getX() + panel.getWidth(), 1);
        assertEquals(height - rail.getPaddingBottom(), panel.getY() + panel.getHeight(), 1);
        assertEquals(1f, activity.getSharedPreferences("rail-position", 0).getFloat("x", 0), .01f);
        assertEquals(1f, activity.getSharedPreferences("rail-position", 0).getFloat("y", 0), .01f);
    }
    @Test public void railKeepsPositionWhenDragIsInterruptedByLayout() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ShortcutRail rail = new ShortcutRail(activity, new Intent());
        View grip = find(rail, "≡ Move");
        View panel = (View) grip.getParent().getParent();
        panel.setVisibility(View.VISIBLE);
        rail.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        rail.layout(0, 0, 1200, 600);
        android.view.MotionEvent down = android.view.MotionEvent.obtain(0, 0, 0, 10, 10, 0);
        android.view.MotionEvent move = android.view.MotionEvent.obtain(0, 10, 2, 510, 110, 0);
        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(0, 20, 3, 510, 110, 0);
        grip.dispatchTouchEvent(down); grip.dispatchTouchEvent(move);
        float x = panel.getX(), y = panel.getY();
        rail.layout(0, 0, 1201, 600);
        assertEquals(x, panel.getX(), 1); assertEquals(y, panel.getY(), 1);
        grip.dispatchTouchEvent(cancel);
        down.recycle(); move.recycle(); cancel.recycle();
        assertTrue(activity.getSharedPreferences("rail-position", 0).getFloat("x", 0) > 0);
    }
}
