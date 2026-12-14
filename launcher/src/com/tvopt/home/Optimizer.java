package com.tvopt.home;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * The "Optimization" row: the same tweaks as the setup scripts, checked live on the TV.
 * Each check says whether it's done and how to fix it from the remote. Writing system settings
 * needs WRITE_SECURE_SETTINGS (granted over adb by install.sh); disabling other apps isn't allowed
 * to any app, so for bloatware the check opens the app's system page with its "Disable" button.
 */
final class Optimizer {
    static final float ANIM_SCALE = 0.5f;
    static final String SCREENSAVER = "com.tvopt.home/com.tvopt.home.ClockDream";
    static final String GUARD = "com.tvopt.home/com.tvopt.home.HomeGuardService";
    static final float MIN_FREE_STORAGE = 0.15f;

    static final String ANIM = "anim", BLOAT = "bloat", SAVER = "saver", HOME = "home", ADB = "adb", SPACE = "space";
    static final String[] ALL = {ANIM, BLOAT, SAVER, HOME, ADB, SPACE};

    private final Activity a;
    private final ContentResolver cr;

    Optimizer(Activity a) {
        this.a = a;
        this.cr = a.getContentResolver();
    }

    boolean done(String id) {
        switch (id) {
            case ANIM:
                for (String k : animKeys()) if (Settings.Global.getFloat(cr, k, 1f) > ANIM_SCALE) return false;
                return true;
            case BLOAT: return pendingBloat().isEmpty();
            case SAVER: return SCREENSAVER.equals(Settings.Secure.getString(cr, "screensaver_components"));
            case HOME: {
                String s = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                return s != null && s.contains(GUARD);
            }
            case ADB: return Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 0;
            case SPACE: {
                StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
                return fs.getAvailableBytes() >= fs.getTotalBytes() * MIN_FREE_STORAGE;
            }
        }
        return true;
    }

    int score() {
        int ok = 0;
        for (String id : ALL) if (done(id)) ok++;
        return Math.round(100f * ok / ALL.length);
    }

    int pendingCount() {
        int n = 0;
        for (String id : ALL) if (!done(id)) n++;
        return n;
    }

    String label(String id) {
        switch (id) {
            case ANIM: return a.getString(R.string.opt_anim);
            case BLOAT: {
                int n = pendingBloat().size();
                return n == 0 ? a.getString(R.string.opt_bloat_done) : a.getString(R.string.opt_bloat, n);
            }
            case SAVER: return a.getString(R.string.opt_saver);
            case HOME: return a.getString(R.string.opt_home, a.getString(R.string.app_name));
            case ADB: return a.getString(R.string.opt_adb);
            default: return a.getString(R.string.opt_space);
        }
    }

    /** Fixes one check. Returns a message for the user, or null. */
    String fix(String id) {
        if (done(id)) return a.getString(R.string.opt_already);
        try {
            switch (id) {
                case ANIM:
                    for (String k : animKeys()) Settings.Global.putFloat(cr, k, ANIM_SCALE);
                    return null;
                case SAVER:
                    Settings.Secure.putString(cr, "screensaver_components", SCREENSAVER);
                    Settings.Secure.putInt(cr, "screensaver_enabled", 1);
                    return null;
                case HOME: {
                    String s = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                    Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                            s == null || s.isEmpty() ? GUARD : s + ":" + GUARD);
                    Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
                    return null;
                }
                case ADB:
                    Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 0);
                    return a.getString(R.string.toast_adb_off);
                case BLOAT: {
                    // One app at a time: its system page has the "Disable" button.
                    String pkg = pendingBloat().get(0);
                    a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return a.getString(R.string.opt_press_disable);
                }
                case SPACE:
                    a.startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                            .setPackage("com.android.tv.settings").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return null;
            }
        } catch (SecurityException e) {
            return a.getString(R.string.toast_no_permission);
        } catch (Exception e) {
            return a.getString(R.string.error);
        }
        return null;
    }

    private static String[] animKeys() {
        return new String[]{Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE,
                Settings.Global.ANIMATOR_DURATION_SCALE};
    }

    /** Bloat packages (assets/debloat.txt, built from scripts/debloat.sh) still installed and enabled. */
    List<String> pendingBloat() {
        List<String> out = new ArrayList<>();
        PackageManager pm = a.getPackageManager();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(a.getAssets().open("debloat.txt")))) {
            String pkg;
            while ((pkg = in.readLine()) != null) {
                pkg = pkg.trim();
                if (pkg.isEmpty()) continue;
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                    if (ai.enabled) out.add(pkg);
                } catch (PackageManager.NameNotFoundException notInstalledOrDisabled) {
                    // Absent on this model, or already disabled: nothing to do.
                }
            }
        } catch (Exception ignored) { }
        return out;
    }
}
