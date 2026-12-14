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
    static final String COMPONENT = "com.tvopt.home/com.tvopt.home.HomeGuardService";

    /**
     * Android drops an accessibility service from the enabled list whenever its app is force-stopped
     * or updated (and some firmware cleaners force-stop apps). We hold WRITE_SECURE_SETTINGS, so every
     * entry point of the app (activity, boot, update, screensaver) puts the service back.
     */
    static void ensureEnabled(Context c) {
        try {
            android.content.ContentResolver cr = c.getContentResolver();
            String s = android.provider.Settings.Secure.getString(cr, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s == null || !s.contains(COMPONENT)) {
                android.provider.Settings.Secure.putString(cr, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        s == null || s.isEmpty() ? COMPONENT : s + ":" + COMPONENT);
            }
            android.provider.Settings.Secure.putInt(cr, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1);
        } catch (SecurityException notGranted) { } // WRITE_SECURE_SETTINGS not granted: the optimizer row shows it
    }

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
        // Only the stock Home screen itself: its Inputs panel (remote's Input button) must stay usable.
        CharSequence cls = e.getClassName();
        if (cls != null && cls.toString().toLowerCase(java.util.Locale.ROOT).contains("input")) return;
        JSONObject cfg = Config.load(this);
        if (!cfg.optBoolean("overrideHome", true)) return;
        if (stockAllowed) return; // the user asked for Google's launcher from the "Inicio" row
        JSONArray keep = cfg.optJSONArray("allowStockLauncher");
        if (keep != null) for (int i = 0; i < keep.length(); i++) if (pkg.equals(keep.optString(i))) return;
        // Right after waking, the stock launcher flashes before Live TV: let Live TV win.
        if (SystemClock.elapsedRealtime() - wokeAt < 4000 && !cfg.optString("onWake", "").isEmpty()) return;
        Intent home = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
    }

    /** Catch the Home button before the system does, so the stock launcher never shows up. */
    @Override protected boolean onKeyEvent(android.view.KeyEvent ev) {
        markUserActive(this);
        // Custom buttons: "keyMap": {"192": "com.package"} opens that app (192 = Mi button).
        JSONObject map = Config.load(this).optJSONObject("keyMap");
        String target = map != null ? map.optString(String.valueOf(ev.getKeyCode()), "") : "";
        if (!target.isEmpty()) {
            if (ev.getAction() == android.view.KeyEvent.ACTION_UP) launch(this, target);
            return true;
        }
        if (ev.getKeyCode() != android.view.KeyEvent.KEYCODE_HOME) return false;
        stockAllowed = false; // Home ends a one-off visit to Google's launcher
        if (!Config.load(this).optBoolean("overrideHome", true)) return false;
        if (ev.getAction() == android.view.KeyEvent.ACTION_UP) {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        }
        return true;
    }

    @Override public void onInterrupt() { }

    /** Opens Live TV on the antenna (first tuner input). Returns false if there is no tuner. */
    static boolean launchTuner(Context c) {
        android.media.tv.TvInputManager tim = (android.media.tv.TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (tim == null) return false;
        // Several tuners may exist (main + picture-in-picture): use "tunerInputId" from config,
        // else the main one, i.e. the lowest hardware number (".../HW0").
        String id = Config.load(c).optString("tunerInputId", "");
        if (id.isEmpty()) {
            int best = Integer.MAX_VALUE;
            for (android.media.tv.TvInputInfo info : tim.getTvInputList()) {
                if (info.getType() != android.media.tv.TvInputInfo.TYPE_TUNER) continue;
                int hw = Integer.MAX_VALUE - 1;
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)$").matcher(info.getId());
                if (m.find()) hw = Integer.parseInt(m.group(1));
                if (hw < best) { best = hw; id = info.getId(); }
            }
        }
        if (id.isEmpty()) return false;
        Intent i = new Intent(Intent.ACTION_VIEW, android.media.tv.TvContract.buildChannelUriForPassthroughInput(id))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    static int bootCount(Context c) {
        return android.provider.Settings.Global.getInt(c.getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, -1);
    }

    private static boolean userActiveThisBoot;
    private static volatile boolean stockAllowed;

    /** Lets Google's launcher stay on screen until the next Home press. */
    static void allowStockOnce() {
        stockAllowed = true;
    }

    /** Back on this launcher: Google's launcher is redirected again. */
    static void endStockVisit() {
        stockAllowed = false;
    }

    /** Remembers that the user pressed a remote key since boot. */
    static void markUserActive(Context c) {
        if (userActiveThisBoot) return;
        userActiveThisBoot = true;
        c.getSharedPreferences("state", Context.MODE_PRIVATE).edit().putInt("activeInBoot", bootCount(c)).apply();
    }

    /** "autoStartTv" in config: the toggle on the home screen. */
    static boolean autoStart(Context c) {
        return Config.load(c).optBoolean("autoStartTv", true);
    }

    static void openOnWake(Context c, String key) {
        if (!autoStart(c)) return;
        String pkg = Config.load(c).optString(key, "");
        if (pkg.isEmpty()) return;
        android.content.SharedPreferences prefs = c.getSharedPreferences("state", Context.MODE_PRIVATE);
        int boot = bootCount(c);
        // BOOT_COMPLETED reaches this app up to a minute after the screen turned on. By then the
        // firmware (or SCREEN_ON) has usually opened Live TV already, and the user may be browsing:
        // only act if nothing was opened and no key was pressed since boot.
        if ("onBoot".equals(key) && boot >= 0
                && (prefs.getInt("openedInBoot", -2) == boot || prefs.getInt("activeInBoot", -2) == boot)) return;
        prefs.edit().putInt("openedInBoot", boot).apply();
        launch(c, pkg);
    }

    static void launch(Context c, String pkg) {
        // Live TV: switch the source to the antenna too, or it reopens on the last input (AV/HDMI).
        if (pkg.equals(Config.load(c).optString("liveTvPackage", "com.mediatek.wwtv.tvcenter")) && launchTuner(c)) return;
        Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Exception ignored) { }
    }
}
