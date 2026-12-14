package com.tvopt.home;

import android.app.Dialog;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.function.IntUnaryOperator;

/**
 * Menu shown when OK is held on an app: icon, name, storage and current RAM use, plus actions
 * (move, app info, hide, uninstall).
 */
final class AppMenu {
    interface Actions {
        void move();
        void hide();
        boolean isFavourite();
        void toggleFavourite();
    }

    static void show(Context c, String pkg, String label, Drawable icon, IntUnaryOperator dp,
                     int text, int sub, Typeface face, Actions actions) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp.applyAsInt(28), dp.applyAsInt(24), dp.applyAsInt(28), dp.applyAsInt(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF01C1C1E);
        bg.setCornerRadius(dp.applyAsInt(22));
        box.setBackground(bg);

        // Header: icon + name + package.
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(icon);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Rounded corners, like the tiles.
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp.applyAsInt(12));
            }
        });
        iv.setClipToOutline(true);
        head.addView(iv, new LinearLayout.LayoutParams(dp.applyAsInt(48), dp.applyAsInt(48)));
        LinearLayout names = new LinearLayout(c);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp.applyAsInt(16), 0, 0, 0);
        names.addView(text(c, label, text, 20, Typeface.create("sans-serif-medium", Typeface.NORMAL)));
        names.addView(text(c, pkg, sub, 12, face));
        head.addView(names);
        box.addView(head);

        // Info lines, filled in on a background thread (RAM needs a dumpsys call).
        TextView size = text(c, c.getString(R.string.menu_size, "…"), text, 15, face);
        TextView ram = text(c, c.getString(R.string.menu_ram, "…"), text, 15, face);
        TextView version = text(c, "", sub, 13, face);
        size.setPadding(0, dp.applyAsInt(18), 0, dp.applyAsInt(4));
        ram.setPadding(0, 0, 0, dp.applyAsInt(4));
        box.addView(size);
        box.addView(ram);
        box.addView(version);

        PackageManager pm = c.getPackageManager();
        boolean system = false;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            version.setText(c.getString(R.string.menu_version, pm.getPackageInfo(pkg, 0).versionName)
                    + (system ? " · " + c.getString(R.string.system_app) : ""));
        } catch (Exception ignored) { }

        // Actions.
        LinearLayout buttons = new LinearLayout(c);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setPadding(0, dp.applyAsInt(16), 0, 0);
        View first = button(c, buttons, c.getString(R.string.move), dp, text, face, () -> { d.dismiss(); actions.move(); });
        button(c, buttons, c.getString(actions.isFavourite() ? R.string.fav_remove : R.string.fav_add), dp, text, face,
                () -> { d.dismiss(); actions.toggleFavourite(); });
        button(c, buttons, c.getString(R.string.app_info), dp, text, face, () -> {
            d.dismiss();
            start(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
        });
        button(c, buttons, c.getString(R.string.hide), dp, text, face, () -> { d.dismiss(); actions.hide(); });
        if (!system) {
            button(c, buttons, c.getString(R.string.uninstall), dp, 0xFFFF6961, face, () -> {
                d.dismiss();
                start(c, new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
            });
        }
        box.addView(buttons);

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(dp.applyAsInt(380), -2);
            w.setDimAmount(0.6f);
        }
        d.show();
        first.requestFocus();

        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String s = storage(c, pkg), r = ram(c, pkg);
            main.post(() -> {
                size.setText(c.getString(R.string.menu_size, s));
                ram.setText(c.getString(R.string.menu_ram, r));
            });
        }).start();
    }

    interface Pick { void picked(int index); }

    /** Same look as the app menu: a title, a hint and one row per app (icon + name). */
    static void pickList(Context c, String title, String hint, java.util.List<String> labels,
                         java.util.List<Drawable> icons, IntUnaryOperator dp, int text, int sub, Typeface face, Pick pick) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp.applyAsInt(28), dp.applyAsInt(24), dp.applyAsInt(28), dp.applyAsInt(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF01C1C1E);
        bg.setCornerRadius(dp.applyAsInt(22));
        box.setBackground(bg);
        box.addView(text(c, title, text, 20, Typeface.create("sans-serif-medium", Typeface.NORMAL)));
        TextView h = text(c, hint, sub, 13, face);
        h.setPadding(0, dp.applyAsInt(4), 0, dp.applyAsInt(10));
        box.addView(h);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        View first = null;
        for (int i = 0; i < labels.size(); i++) {
            final int index = i;
            View row = button(c, list, labels.get(i), dp, text, face, () -> { d.dismiss(); pick.picked(index); });
            Drawable ic = icons.get(i);
            if (ic != null) {
                ic = ic.getConstantState() != null ? ic.getConstantState().newDrawable().mutate() : ic;
                int sz = dp.applyAsInt(28);
                ic.setBounds(0, 0, sz, sz);
                ((TextView) row).setCompoundDrawables(ic, null, null, null);
                ((TextView) row).setCompoundDrawablePadding(dp.applyAsInt(14));
            }
            if (first == null) first = row;
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(dp.applyAsInt(380), -2);
            w.setDimAmount(0.6f);
        }
        d.show();
        if (first != null) first.requestFocus();
    }

    /** App + data + cache via StorageStatsManager (needs usage access); else just the APK files. */
    private static String storage(Context c, String pkg) {
        try {
            StorageStatsManager ssm = (StorageStatsManager) c.getSystemService(Context.STORAGE_STATS_SERVICE);
            StorageStats st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle());
            return c.getString(R.string.size_detail, mb(st.getAppBytes() + st.getDataBytes()), mb(st.getAppBytes()),
                    mb(st.getDataBytes() - st.getCacheBytes()), mb(st.getCacheBytes()));
        } catch (Exception e) {
            try {
                ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
                long n = new File(ai.sourceDir).length();
                if (ai.splitSourceDirs != null) for (String sp : ai.splitSourceDirs) n += new File(sp).length();
                return c.getString(R.string.size_app_only, mb(n));
            } catch (Exception e2) {
                return c.getString(R.string.unavailable);
            }
        }
    }

    /**
     * RAM of the app's processes. Android 10 doesn't let an app measure another app's memory, so
     * this reads the system's own latest measurement ("lastPss" + "lastSwapPss", taken every few
     * minutes) from "dumpsys activity processes", which needs the DUMP permission granted over adb.
     */
    private static String ram(Context c, String pkg) {
        long kb = 0, ageMs = -1;
        boolean found = false, inPkg = false;
        java.util.regex.Pattern rec = java.util.regex.Pattern.compile("^\\*APP\\* UID \\d+ ProcessRecord\\{\\w+ \\d+:([^/ ]+)");
        java.util.regex.Pattern pss = java.util.regex.Pattern.compile("\\blast(Swap)?Pss=([\\d.,]+)(KB|MB|GB)");
        java.util.regex.Pattern time = java.util.regex.Pattern.compile("lastPssTime=-((\\d+)m)?((\\d+)s)?");
        try {
            java.lang.Process p = Runtime.getRuntime().exec(new String[]{"dumpsys", "activity", "processes", pkg});
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = in.readLine()) != null) {
                    String t = line.trim();
                    java.util.regex.Matcher m = rec.matcher(t);
                    if (m.find()) {
                        inPkg = m.group(1).equals(pkg) || m.group(1).startsWith(pkg + ":");
                        found |= inPkg;
                        continue;
                    }
                    if (!inPkg) continue;
                    java.util.regex.Matcher tm = time.matcher(t);
                    if (tm.find()) {
                        long ms = (tm.group(2) != null ? Long.parseLong(tm.group(2)) * 60_000 : 0)
                                + (tm.group(4) != null ? Long.parseLong(tm.group(4)) * 1000 : 0);
                        ageMs = Math.max(ageMs, ms);
                    }
                    if (t.startsWith("adjSeq") || t.contains(" lastPss=")) {
                        java.util.regex.Matcher pm = pss.matcher(t);
                        while (pm.find()) {
                            double v = Double.parseDouble(pm.group(2).replace(',', '.'));
                            kb += (long) (v * ("GB".equals(pm.group(3)) ? 1 << 20 : "MB".equals(pm.group(3)) ? 1024 : 1));
                        }
                        inPkg = false; // one pss line per process record
                    }
                }
            }
            p.waitFor();
        } catch (Exception e) {
            return c.getString(R.string.unavailable);
        }
        if (!found) return c.getString(R.string.not_running);
        if (kb == 0) return c.getString(R.string.running_unmeasured);
        String age = ageMs < 0 ? "" : " · " + (ageMs < 60_000 ? c.getString(R.string.measured_now)
                : c.getString(R.string.measured_ago, (int) (ageMs / 60_000)));
        return "≈ " + mb(kb * 1024) + age;
    }

    private static String mb(long b) {
        return b >= 1L << 30 ? String.format(Locale.getDefault(), "%.1f GB", b / (float) (1L << 30))
                : (b >> 20) + " MB";
    }

    private static TextView text(Context c, String s, int color, int sp, Typeface face) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return t;
    }

    private static View button(Context c, LinearLayout parent, String label, IntUnaryOperator dp, int color,
                               Typeface face, Runnable run) {
        TextView b = text(c, label, color, 16, face);
        b.setPadding(dp.applyAsInt(16), dp.applyAsInt(11), dp.applyAsInt(16), dp.applyAsInt(11));
        b.setFocusable(true);
        GradientDrawable off = new GradientDrawable();
        off.setColor(Color.TRANSPARENT);
        GradientDrawable on = new GradientDrawable();
        on.setColor(0x33FFFFFF);
        on.setCornerRadius(dp.applyAsInt(12));
        b.setBackground(off);
        b.setOnFocusChangeListener((v, has) -> v.setBackground(has ? on : off));
        b.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp.applyAsInt(4);
        parent.addView(b, lp);
        return b;
    }

    private static void start(Context c, Intent i) {
        try {
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }
}
