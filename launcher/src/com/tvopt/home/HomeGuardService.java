package com.tvopt.home;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Xiaomi's firmware ignores the chosen Home app, so this service sends the user here whenever the
 * stock launcher comes to the front, and opens the configured app (Live TV) when the TV wakes up.
 */
public class HomeGuardService extends AccessibilityService {
    private static final String[] STOCK = {"com.google.android.tvlauncher", "com.mitv.tvhome", "com.mitv.tvhome.atv"};
    private long wokeAt;

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            wokeAt = SystemClock.elapsedRealtime();
            openOnWake(c, "onWake");
        }
    };

    @Override protected void onServiceConnected() {
        registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(screenOn); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        boolean stock = false;
        for (String s : STOCK) if (s.equals(pkg)) stock = true;
        if (!stock) return;
        JSONObject cfg = Config.load(this);
        if (!cfg.optBoolean("overrideHome", true)) return;
        JSONArray keep = cfg.optJSONArray("allowStockLauncher");
        if (keep != null) for (int i = 0; i < keep.length(); i++) if (pkg.equals(keep.optString(i))) return;
        // Right after waking, the stock launcher flashes before Live TV: let Live TV win.
        if (SystemClock.elapsedRealtime() - wokeAt < 4000 && !cfg.optString("onWake", "").isEmpty()) return;
        Intent home = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
    }

    /** Catch the Home button before the system does, so the stock launcher never shows up. */
    @Override protected boolean onKeyEvent(android.view.KeyEvent ev) {
        // Custom buttons: "keyMap": {"192": "com.package"} opens that app (192 = Mi button).
        JSONObject map = Config.load(this).optJSONObject("keyMap");
        String target = map != null ? map.optString(String.valueOf(ev.getKeyCode()), "") : "";
        if (!target.isEmpty()) {
            if (ev.getAction() == android.view.KeyEvent.ACTION_UP) launch(this, target);
            return true;
        }
        if (ev.getKeyCode() != android.view.KeyEvent.KEYCODE_HOME) return false;
        if (!Config.load(this).optBoolean("overrideHome", true)) return false;
        if (ev.getAction() == android.view.KeyEvent.ACTION_UP) {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        }
        return true;
    }

    @Override public void onInterrupt() { }

    static void openOnWake(Context c, String key) {
        String pkg = Config.load(c).optString(key, "");
        if (!pkg.isEmpty()) launch(c, pkg);
    }

    static void launch(Context c, String pkg) {
        Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Exception ignored) { }
    }
}
