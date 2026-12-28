package app.keyshift.local;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public final class Keys extends AccessibilityService {
    static final String[] DEFAULTS = {"No action", "Play / pause", "Camera", "Notifications"};
    static final String[] ACTIONS = {"No action", "Play / pause", "Camera", "Notifications", "Screenshot"};
    static Keys live;
    final KeyEngine engine = new KeyEngine(this::perform);
    private SharedPreferences prefs;

    @Override protected void onServiceConnected() {
        prefs = getSharedPreferences("keys", MODE_PRIVATE);
        live = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() { engine.reset(); }

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }

    private void disconnect() {
        engine.reset();
        if (live == this) live = null;
    }

    private boolean unlocked() {
        return getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    // Some Nothing builds deliver an unmapped Android key with Linux scan code 250.
    static boolean eligible(int code, int scan, boolean external) {
        return !external && scan > 0 && (code == KeyEvent.KEYCODE_UNKNOWN ||
                (scan == 250 && code > KeyEvent.getMaxKeyCode()));
    }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (live != this || event.getAction() == KeyEvent.ACTION_MULTIPLE) return false;
        int code = event.getKeyCode();
        int scan = event.getScanCode();
        if (code != KeyEvent.KEYCODE_UNKNOWN && scan != 250) return false;
        InputDevice device = event.getDevice();
        if (device == null || !eligible(code, scan, device.isExternal())) return false;
        if (!unlocked()) {
            engine.reset();
            return false;
        }
        return engine.event(code + " / " + scan, prefs.getString("key", null),
                event.getAction() == KeyEvent.ACTION_DOWN, event.getRepeatCount() != 0,
                event.isCanceled(), event.getEventTime());
    }

    private void openApp(String saved) {
        ComponentName selected = ComponentName.unflattenFromString(saved);
        if (selected == null) throw new ActivityNotFoundException();

        // App updates can replace the launcher activity or alias. Prefer the exact
        // selected entry, and only fall back within the original package.
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(selected.getPackageName());
        ComponentName target = null;
        for (ResolveInfo result : getPackageManager().queryIntentActivities(query, 0)) {
            ActivityInfo info = result.activityInfo;
            if (info == null || !info.exported || !selected.getPackageName().equals(info.packageName)) continue;
            ComponentName entry = new ComponentName(info.packageName, info.name);
            if (entry.equals(selected)) {
                target = entry;
                break;
            }
            if (target == null) target = entry;
        }
        if (target == null) throw new ActivityNotFoundException();

        // AccessibilityService is not an Activity. Android requires NEW_TASK here.
        startActivity(Intent.makeMainActivity(target).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    void perform(int index) {
        if (live != this || !unlocked()) return;
        String action = prefs.getString("a" + index, DEFAULTS[index]);
        try {
            switch (action) {
                case "No action":
                    return;
                case "Play / pause":
                    AudioManager audio = getSystemService(AudioManager.class);
                    audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
                    audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
                    return;
                case "Camera":
                    startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                case "Screenshot":
                    if (performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)) return;
                    break;
                case "Notifications":
                    if (performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)) return;
                    break;
                default:
                    openApp(action);
                    return;
            }
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(this, "App unavailable. Choose an installed app again.", Toast.LENGTH_LONG).show();
            return;
        } catch (SecurityException blocked) {
            Toast.makeText(this, "Android blocked this shortcut. Check app access.", Toast.LENGTH_LONG).show();
            return;
        } catch (RuntimeException failed) {
            Toast.makeText(this, "Shortcut failed (" + failed.getClass().getSimpleName() + ")",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "System action unavailable", Toast.LENGTH_SHORT).show();
    }
}
