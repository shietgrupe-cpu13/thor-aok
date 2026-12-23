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
        View settings = find(root,"Touch & shortcuts"); assertNotNull(settings);
        settings.performClick();
        assertNotNull(org.robolectric.Shadows.shadowOf(first).getNextStartedActivity());
        assertNotNull(find(root,"Convert game files"));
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
        View credits = find(activity.getWindow().getDecorView(), "Credits & licenses");
        assertNotNull(credits);
        credits.performClick();
        Intent intent=org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(CreditsActivity.class.getName(),intent.getComponent().getClassName());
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
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        ShortcutRail rail=new ShortcutRail(activity,new Intent());
        rail.setWorldVisible(true);
        View toggle=find(rail,"Keys −"); assertNotNull(toggle); toggle.performClick();
        assertNotNull(find(rail,"Keys +")); find(rail,"Keys +").performClick();
        assertNotNull(find(rail,"Cancel"));
        find(rail,"Cancel").performClick();
    }
    @Test public void railOnlyCapturesTouchesInsideItsPanel() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        ShortcutRail rail=new ShortcutRail(activity,new Intent());
        rail.setWorldVisible(true);
        rail.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));
        rail.layout(0,0,1200,600);
        View panel=rail.getChildAt(0);
        android.view.MotionEvent outside=android.view.MotionEvent.obtain(0,0,0,10,10,0);
        assertFalse(rail.dispatchTouchEvent(outside)); outside.recycle();
        android.view.MotionEvent down=android.view.MotionEvent.obtain(0,0,0,
                panel.getLeft()+5,panel.getTop()+5,0);
        android.view.MotionEvent up=android.view.MotionEvent.obtain(0,20,1,
                panel.getLeft()+5,panel.getTop()+5,0);
        assertTrue(rail.dispatchTouchEvent(down)); assertTrue(rail.dispatchTouchEvent(up));
        down.recycle(); up.recycle();
        rail.setWorldVisible(false);
        assertEquals(View.GONE,panel.getVisibility());
    }
    @Test public void railGripMovesAndPersistsWithinScreen() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        activity.getSharedPreferences("rail-position",0).edit().clear().commit();
        ShortcutRail rail=new ShortcutRail(activity,new Intent()); rail.setWorldVisible(true);
        rail.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));
        rail.layout(0,0,1200,600);
        View panel=rail.getChildAt(0);
        float x=panel.getX()+8, y=panel.getY()+8;
        android.view.MotionEvent down=android.view.MotionEvent.obtain(0,0,0,x,y,0);
        android.view.MotionEvent move=android.view.MotionEvent.obtain(0,20,2,1,1,0);
        android.view.MotionEvent up=android.view.MotionEvent.obtain(0,40,1,1,1,0);
        assertTrue(rail.dispatchTouchEvent(down)); rail.dispatchTouchEvent(move); rail.dispatchTouchEvent(up);
        down.recycle(); move.recycle(); up.recycle();
        assertEquals(0f,panel.getX(),1f); assertEquals(0f,panel.getY(),1f);
        assertEquals(0f,activity.getSharedPreferences("rail-position",0).getFloat("positionX",1),.01f);
        ShortcutRail restored=new ShortcutRail(activity,new Intent()); restored.setWorldVisible(true);
        restored.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));
        restored.layout(0,0,1200,600);
        assertEquals(0f,restored.getChildAt(0).getX(),1f);
    }
    @Test public void controlsDefaultToVisibleRailAndPersist() {
        android.content.Context c=RuntimeEnvironment.getApplication();
        ControlSettings.prefs(c).edit().clear().commit();
        Intent i=new Intent(); ControlSettings.attach(c,i);
        assertTrue(i.getBooleanExtra("rail",false));
        ControlSettings.prefs(c).edit().putBoolean("rail",false).putInt("pan",150).commit();
        Intent updated=new Intent(); ControlSettings.attach(c,updated);
        assertFalse(updated.getBooleanExtra("rail",true));
        assertEquals(150,updated.getIntExtra("pan",0));
        ControlSettings.prefs(c).edit().clear().commit();
    }
}
