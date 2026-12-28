package app.keyshift.local;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.function.IntConsumer;

/** Main-thread state for learning a button and resolving its gestures. */
final class KeyEngine {
    static final int GAP_MS = 320;
    static final int HOLD_MS = 550;
    static final int LEARN_MS = 10000;
    static final int SINGLE = 0, DOUBLE = 1, TRIPLE = 2, HOLD = 3;

    private final Handler timer = new Handler(Looper.getMainLooper());
    private final IntConsumer perform;
    private int taps;
    private boolean held;
    private long pressedAt = -1;
    private long releasedAt;
    private long deadline;
    private String learningDown;
    private String candidate;
    private boolean attempted;

    KeyEngine(IntConsumer perform) {
        this.perform = perform;
    }

    void startLearning() {
        reset();
        attempted = true;
        deadline = SystemClock.uptimeMillis() + LEARN_MS;
    }

    long remaining() {
        return Math.max(0, deadline - SystemClock.uptimeMillis());
    }

    String candidate() {
        return candidate;
    }

    String status(String mapped) {
        if (candidate != null) return "Press and release detected. Confirm only if you used the Essential Key.";
        if (remaining() > 0) {
            String hint = learningDown == null ? "Tap the Essential Key" : "Release the key";
            return hint + "  ·  " + ((remaining() + 999) / 1000) + " s";
        }
        if (attempted) {
            String message = learningDown == null ? "No eligible signal received." : "Press detected without a release.";
            return message + (mapped == null ? " Try again." : " Previous mapping kept.");
        }
        return mapped == null ? "Ready to test" : "Mapped  ·  " + mapped;
    }

    void reset() {
        deadline = 0;
        learningDown = candidate = null;
        attempted = false;
        cancelGesture();
    }

    private void cancelGesture() {
        timer.removeCallbacksAndMessages(null);
        held = false;
        pressedAt = -1;
        taps = 0;
    }

    // Learning never consumes a key. The previous mapping is retained until confirmation.
    boolean event(String id, String mapped, boolean down, boolean repeat, boolean canceled, long time) {
        if (remaining() > 0) {
            if (down && !repeat) learningDown = id;
            if (!down && id.equals(learningDown)) {
                learningDown = null;
                if (!canceled) {
                    candidate = id;
                    deadline = 0;
                }
            }
            return false;
        }
        if (!id.equals(mapped)) return false;
        if (canceled) {
            cancelGesture();
        } else if (down) {
            if (repeat) return true;
            if (pressedAt >= 0) cancelGesture(); // Recover if Android dropped the previous up.
            if (taps > 0 && time - releasedAt > GAP_MS) finishTaps();
            timer.removeCallbacksAndMessages(null);
            pressedAt = time;
            timer.postAtTime(this::hold, time + HOLD_MS);
        } else if (pressedAt >= 0) {
            timer.removeCallbacksAndMessages(null);
            if (!held && time - pressedAt >= HOLD_MS) hold();
            if (!held) {
                releasedAt = time;
                if (++taps == 3) finishTaps();
                else timer.postAtTime(this::finishTaps, time + GAP_MS);
            }
            held = false;
            pressedAt = -1;
        }
        return true;
    }

    private void hold() {
        held = true;
        taps = 0;
        perform.accept(HOLD);
    }

    private void finishTaps() {
        int count = taps;
        taps = 0;
        if (count > 0) perform.accept(count - 1);
    }
}
