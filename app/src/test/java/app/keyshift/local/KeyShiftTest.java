package app.keyshift.local;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowToast;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowAlertDialog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@LooperMode(LooperMode.Mode.PAUSED)
public class KeyShiftTest {
    private static final String KEY = "0 / 250";
    private final List<Integer> actions = new ArrayList<>();
    private KeyEngine engine;

    @Before public void setUp() {
        engine = new KeyEngine(actions::add);
    }

    private void advance(int ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private boolean key(boolean down) {
        return engine.event(KEY, KEY, down, false, false, SystemClock.uptimeMillis());
    }

    private void tap() {
        key(true);
        advance(45);
        key(false);
    }

    @Test public void internalUnknownKeyOnly() {
        assertTrue(Keys.eligible(KeyEvent.KEYCODE_UNKNOWN, 250, false));
        assertFalse(Keys.eligible(KeyEvent.KEYCODE_UNKNOWN, 250, true));
        assertFalse(Keys.eligible(KeyEvent.KEYCODE_UNKNOWN, 0, false));
        assertFalse(Keys.eligible(KeyEvent.KEYCODE_A, 30, false));
        assertFalse(Keys.eligible(KeyEvent.KEYCODE_POWER, 116, false));
    }

    @Test public void learnRequiresMatchingReleaseAndDoesNotConsume() {
        engine.startLearning();
        assertFalse(key(true));
        assertNull(engine.candidate());
        assertFalse(engine.event("0 / 251", KEY, false, false, false, SystemClock.uptimeMillis()));
        assertNull(engine.candidate());
        assertFalse(key(false));
        assertEquals(KEY, engine.candidate());
        assertTrue(actions.isEmpty());
    }

    @Test public void timeoutLeavesPriorMappingUsable() {
        engine.startLearning();
        key(true);
        advance(10001);
        assertNull(engine.candidate());
        assertTrue(engine.status(KEY).contains("without a release"));
        key(false);
        tap();
        advance(330);
        assertEquals(Arrays.asList(0), actions);
    }

    @Test public void tapsAreExclusive() {
        tap();
        advance(319);
        assertTrue(actions.isEmpty());
        advance(1);
        assertEquals(Arrays.asList(0), actions);
        tap();
        advance(150);
        tap();
        advance(340);
        assertEquals(Arrays.asList(0, 1), actions);
        tap();
        tap();
        tap();
        assertEquals(Arrays.asList(0, 1, 2), actions);
        advance(1000);
        assertEquals(3, actions.size());
    }

    @Test public void holdSuppressesRepeatsAndPendingTaps() {
        tap();
        key(true);
        advance(549);
        assertTrue(actions.isEmpty());
        advance(1);
        assertEquals(Arrays.asList(3), actions);
        engine.event(KEY, KEY, true, true, false, SystemClock.uptimeMillis());
        advance(600);
        key(false);
        advance(350);
        assertEquals(Arrays.asList(3), actions);
    }

    @Test public void interruptionAndCancellationDiscardActions() {
        tap();
        engine.reset();
        advance(400);
        key(true);
        engine.event(KEY, KEY, false, false, true, SystemClock.uptimeMillis());
        advance(650);
        assertFalse(engine.event("0 / 251", KEY, true, false, false, SystemClock.uptimeMillis()));
        assertTrue(actions.isEmpty());
    }

    @Test public void releaseAfterDelayedCallbackStillClassifiesHold() {
        long now = SystemClock.uptimeMillis();
        engine.event(KEY, KEY, true, false, false, now - 560);
        engine.event(KEY, KEY, false, false, false, now);
        advance(500);
        assertEquals(Arrays.asList(3), actions);
    }

    private ComponentName installLauncher(Keys service, String name) {
        ShadowPackageManager pm = shadowOf(service.getPackageManager());
        ComponentName component = new ComponentName("example.player", "example.player." + name);
        ActivityInfo activity = pm.addActivityIfNotPresent(component);
        activity.exported = true;
        activity.enabled = true;
        pm.addOrUpdateActivity(activity);
        IntentFilter launcher = new IntentFilter(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addIntentFilterForActivity(component, launcher);
        return component;
    }

    private void runSavedApp(Keys service, ComponentName component) {
        service.getSharedPreferences("keys", 0).edit()
                .putString("a1", component.flattenToString()).apply();
        service.perform(KeyEngine.DOUBLE);
    }

    @Test public void serviceStartsSelectedLauncherInNewTask() {
        Keys service = Robolectric.buildService(Keys.class).create().get();
        service.onServiceConnected();
        try {
            installLauncher(service, "First");
            ComponentName chosen = installLauncher(service, "Second");
            runSavedApp(service, chosen);
            Intent started = shadowOf(service.getApplication()).getNextStartedActivity();
            assertNotNull(started);
            assertEquals(chosen, started.getComponent());
            assertEquals(Intent.ACTION_MAIN, started.getAction());
            assertTrue(started.hasCategory(Intent.CATEGORY_LAUNCHER));
            assertTrue((started.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
        } finally {
            service.onDestroy();
        }
    }

    @Test public void staleLauncherFallsBackOnlyWithinSelectedPackage() {
        Keys service = Robolectric.buildService(Keys.class).create().get();
        service.onServiceConnected();
        try {
            ComponentName updated = installLauncher(service, "NewActivity");
            runSavedApp(service, new ComponentName("example.player", "example.player.OldActivity"));
            Intent started = shadowOf(service.getApplication()).getNextStartedActivity();
            assertNotNull(started);
            assertEquals(updated, started.getComponent());
            runSavedApp(service, new ComponentName("other.app", "other.app.Gone"));
            assertNull(shadowOf(service.getApplication()).getNextStartedActivity());
            assertTrue(ShadowToast.getTextOfLatestToast().contains("App unavailable"));
        } finally {
            service.onDestroy();
        }
    }

    private TextView find(View view, String prefix) {
        if (view instanceof TextView && ((TextView) view).getText().toString().startsWith(prefix)) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView match = find(group.getChildAt(i), prefix);
                if (match != null) return match;
            }
        }
        return null;
    }

    @Test public void setupConfirmChangeShortcutAndStop() {
        Keys service = Robolectric.buildService(Keys.class).create().get();
        service.onServiceConnected();
        engine = service.engine;
        try (ActivityController<Main> activity = Robolectric.buildActivity(Main.class).setup()) {
            Main main = activity.get();
            View root = main.getWindow().getDecorView();
            find(root, "Test Essential Key").performClick();
            tap();
            advance(350);
            find(root, "Use detected key").performClick();
            assertEquals(KEY, main.getSharedPreferences("keys", 0).getString("key", null));
            find(root, "Double press").performClick();
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(dialog);
            shadowOf(dialog).clickOnItem(2);
            assertTrue(find(root, "Double press").getText().toString().contains("Camera"));
            find(root, "Stop remapping").performClick();
            assertFalse(main.getSharedPreferences("keys", 0).contains("key"));
        } finally {
            service.onDestroy();
        }
        assertNull(Keys.live);
    }
}
