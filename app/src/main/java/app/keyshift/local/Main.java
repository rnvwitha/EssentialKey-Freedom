package app.keyshift.local;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Main extends Activity {
    private static final String[] GESTURES = {"Single press", "Double press", "Triple press", "Hold for 550 ms"};
    private final TextView[] rows = new TextView[GESTURES.length];
    private SharedPreferences prefs;
    private LinearLayout list;
    private TextView status, setup, test, confirm, stop;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            status.postDelayed(this, 300);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("keys", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff101010);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(18), dp(16), dp(30));
        scroll.addView(list);
        setContentView(scroll);

        add("KeyShift", 40, null);
        status = add("", 17, null);
        status.setTextColor(0xffff766a);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add("Android sends hardware key events to KeyShift through Accessibility. KeyShift checks for your "
                + "button while unlocked and saves the mapping on this phone. No screen reading or network access.", 14, null);
        setup = add("Open accessibility settings  ↗", 16, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        test = add("Test Essential Key", 17, v -> {
            if (Keys.live != null) Keys.live.engine.startLearning();
            refresh();
        });
        test.setBackground(card(0xffc82e24));
        confirm = add("", 16, v -> {
            if (Keys.live == null) return;
            KeyEngine engine = Keys.live.engine;
            String id = engine.candidate();
            if (id != null) prefs.edit().putString("key", id).apply();
            engine.reset();
            refresh();
        });
        add("If Essential Space opens during the test, return here for the result. Nothing OS may still run its own action.", 14, null);
        add("GESTURES   /   UNLOCKED", 13, null).setTypeface(Typeface.MONOSPACE);
        for (int i = 0; i < rows.length; i++) {
            int index = i;
            rows[i] = add("", 17, v -> choose(index));
        }
        stop = add("Stop remapping", 16, v -> {
            prefs.edit().remove("key").apply();
            if (Keys.live != null) Keys.live.engine.reset();
            refresh();
        });
        add("Stop remapping keeps your shortcuts. Turn off KeyShift in Accessibility to stop receiving hardware key events.", 14, null);
        labels();
        refresh();
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private RippleDrawable card(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(20));
        shape.setColor(color);
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff), shape, null);
    }

    private TextView add(String label, int size, View.OnClickListener click) {
        TextView t = click == null ? new TextView(this) : new Button(this);
        t.setAllCaps(false);
        t.setText(label);
        t.setTextSize(size);
        t.setTextColor(size <= 14 ? 0xffc8c8c8 : 0xfffafafa);
        t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16), dp(13), dp(16), dp(13));
        if (click != null) {
            t.setBackground(card(0xff272727));
            t.setOnClickListener(click);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(7);
        list.addView(t, lp);
        return t;
    }

    private void labels() {
        for (int i = 0; i < rows.length; i++) {
            rows[i].setText(GESTURES[i] + "\n" + prefs.getString("label" + i, Keys.DEFAULTS[i]));
        }
    }

    private void choose(int index) {
        List<String> ids = new ArrayList<>(Arrays.asList(Keys.ACTIONS));
        List<String> names = new ArrayList<>(ids);
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = new ArrayList<>(pm.queryIntentActivities(launcher, 0));
        apps.sort(new ResolveInfo.DisplayNameComparator(pm));
        for (ResolveInfo result : apps) {
            ActivityInfo info = result.activityInfo;
            if (!info.exported || info.packageName.equals(getPackageName())) continue;
            ids.add(new ComponentName(info.packageName, info.name).flattenToString());
            names.add("Open " + result.loadLabel(pm));
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(GESTURES[index])
                .setItems(names.toArray(new String[0]), (d, i) -> {
                    prefs.edit().putString("a" + index, ids.get(i))
                            .putString("label" + index, names.get(i)).apply();
                    labels();
                });
        if (Keys.live != null && !"No action".equals(prefs.getString("a" + index, Keys.DEFAULTS[index]))) {
            dialog.setNeutralButton("Run current action", (d, i) -> {
                if (Keys.live != null) Keys.live.perform(index);
            });
        }
        dialog.setNegativeButton("Cancel", null).show();
    }

    private void refresh() {
        KeyEngine engine = Keys.live == null ? null : Keys.live.engine;
        String id = prefs.getString("key", null);
        String candidate = engine == null ? null : engine.candidate();
        String message = engine == null ? "Enable KeyShift in Accessibility" : engine.status(id);
        if (!message.contentEquals(status.getText())) status.setText(message);
        test.setVisibility(engine == null ? View.GONE : View.VISIBLE);
        confirm.setVisibility(candidate == null ? View.GONE : View.VISIBLE);
        if (candidate != null) confirm.setText("Use detected key   " + candidate);
        stop.setVisibility(id == null && candidate == null ? View.GONE : View.VISIBLE);
    }

    @Override protected void onResume() {
        super.onResume();
        tick.run();
    }

    @Override protected void onPause() {
        status.removeCallbacks(tick);
        super.onPause();
    }
}
