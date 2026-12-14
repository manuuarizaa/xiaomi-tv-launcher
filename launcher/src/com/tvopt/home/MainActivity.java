package com.tvopt.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Config.localized(base));
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long loadedStamp = -1;
    private JSONObject cfg, theme;
    private TextView clock, date;
    private View firstTile;
    private Monitor monitor;
    private String weatherText;
    private final Set<String> shown = new HashSet<>();

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateClock();
            handler.postDelayed(this, 15_000);
        }
    };

    private boolean appsChanged;
    private final android.content.BroadcastReceiver pkgReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            appsChanged = true;
            syncStates(); // bloatware enabled/disabled: the optimization row updates right away
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        android.content.IntentFilter f = new android.content.IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
        build();
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override protected void onResume() {
        HomeGuardService.ensureEnabled(this);
        syncStates(); // the user may have disabled an app or changed a setting meanwhile
        watchSettings(true);
        HomeGuardService.endStockVisit();
        super.onResume();
        // Rebuild only when a new config.json was pushed or apps changed; otherwise just refocus.
        if (appsChanged || Config.stamp(this) != loadedStamp) {
            appsChanged = false;
            rebuildKeepingFocus();
        } else if (firstTile != null && getCurrentFocus() == null) {
            firstTile.requestFocus();
        }
        handler.post(tick);
        if (monitor != null) monitor.start();
    }

    @Override protected void onPause() {
        super.onPause();
        watchSettings(false);
        handler.removeCallbacks(tick);
        if (monitor != null) monitor.stop();
    }

    @Override public void onUserInteraction() {
        HomeGuardService.markUserActive(this); // keeps a late BOOT_COMPLETED from opening Live TV
    }

    @Override public void onBackPressed() {
        if (firstTile != null) firstTile.requestFocus();
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void build() {
        loadedStamp = Config.stamp(this);
        cfg = Config.load(this);
        // A new "language" only applies to a fresh activity (the base context is set on creation).
        String lang = cfg.optString("language", "auto");
        if (builtLanguage != null && !builtLanguage.equals(lang)) {
            builtLanguage = null;
            recreate();
            return;
        }
        builtLanguage = lang;
        theme = cfg.optJSONObject("theme");
        if (theme == null) theme = new JSONObject();
        firstTile = null;
        if (monitor != null) monitor.stop();
        monitor = null;
        shown.clear();

        int text = Config.color(theme, "text", "#F5F5F7");
        int sub = Config.color(theme, "subtext", "#8E8E93");
        Typeface face = Typeface.create(theme.optString("font", "sans-serif-light"), Typeface.NORMAL);

        FrameLayout root = new FrameLayout(this);
        JSONObject wp = wallpaperConfig(cfg);
        root.addView(new AuroraView(this, Config.color(wp, "base", "#000000"), colors(wp)),
                new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        int side = dp(theme.optInt("sidePadding", 56));
        col.setPadding(side, dp(36), side, dp(48));
        scroll.addView(col);
        root.addView(scroll);

        JSONObject header = cfg.optJSONObject("header");
        if (header == null) header = new JSONObject();
        if (header.optBoolean("clock", true)) {
            clock = new TextView(this);
            clock.setTextColor(text);
            clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
            clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, header.optInt("clockSize", 44));
            col.addView(clock);
            date = new TextView(this);
            date.setTextColor(sub);
            date.setTypeface(face);
            date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            date.setPadding(0, 0, 0, dp(18));
            date.setVisibility(header.optBoolean("date", true) ? View.VISIBLE : View.GONE);
            col.addView(date);
            updateClock();
            if (header.optBoolean("weather", true)) {
                Weather.get(this, header, w -> {
                    weatherText = w;
                    updateClock();
                });
            }
        } else {
            clock = null;
            date = null;
        }

        JSONArray sections = cfg.optJSONArray("sections");
        if (sections == null) sections = new JSONArray().put(new JSONObject());
        for (int i = 0; i < sections.length(); i++) {
            JSONObject s = sections.optJSONObject(i);
            if (s == null) continue;
            List<Tile> tiles;
            String type = s.optString("type", "apps");
            View above = null;
            if ("inputs".equals(type)) tiles = inputTiles(s);
            else if ("toggles".equals(type)) tiles = toggleTiles(s);
            else if ("optimize".equals(type)) {
                above = optimizeHeader(text, sub, face);
                tiles = optimizeTiles();
            }
            else if ("monitor".equals(type)) {
                monitor = new Monitor(this, this::dp, text, sub, Config.color(theme, "tile", "#26FFFFFF"),
                        dp(theme.optInt("cornerRadius", 18)), face);
                above = monitor.statsRow(dp(s.optInt("statWidth", 150)), dp(s.optInt("statHeight", 74)));
                tiles = monitorTiles(s);
            } else {
                tiles = appTiles(s);
                for (Tile tile : tiles) tile.section = i;
            }
            if (tiles.isEmpty()) continue;

            String title = title(s.optString("title", ""));
            if (!title.isEmpty()) {
                TextView t = new TextView(this);
                t.setText(title);
                t.setTextColor(sub);
                t.setTypeface(Typeface.create(face, Typeface.NORMAL));
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.optInt("sectionTitleSize", 17));
                t.setPadding(0, dp(14), 0, dp(6));
                col.addView(t);
            }
            if (above != null) {
                HorizontalScrollView ss = new HorizontalScrollView(this);
                ss.setHorizontalScrollBarEnabled(false);
                ss.setFocusable(false);
                ss.setPadding(dp(15), dp(8), dp(10), 0);
                ss.addView(above);
                col.addView(ss);
            }
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setClipChildren(false);
            hs.setClipToPadding(false);
            hs.setPadding(dp(10), dp(14), dp(10), dp(10));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            for (Tile tile : tiles) row.addView(tileView(tile, s, text, sub, face));
            hs.addView(row);
            col.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        setContentView(root);
        if (firstTile != null) firstTile.requestFocus();
    }

    private void updateClock() {
        if (clock == null) return;
        long now = System.currentTimeMillis();
        clock.setText(DateFormat.format(DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm", now));
        String d = longDate(now);
        date.setText(weatherText != null ? d + "   ·   " + weatherText : d);
        if (Config.stamp(this) != loadedStamp && moving == null) build();
    }

    /* ---------- tiles ---------- */

    static final class Tile {
        String label;
        Drawable banner, icon;
        Runnable open;
        boolean labelInside;
        boolean hero;
        String pkg;       // package (or "settings") for app tiles; null for anything not reorderable
        String key;         // stable id (package, check id or label), to keep the focus across rebuilds
        ImageView iconView; // set by tileView, to update a tile in place
        TextView labelView;
        int section = -1; // index in config "sections"
    }

    private List<Tile> appTiles(JSONObject s) {
        PackageManager pm = getPackageManager();
        Set<String> hidden = new HashSet<>();
        JSONArray h = cfg.optJSONArray("hidden");
        if (h != null) for (int i = 0; i < h.length(); i++) hidden.add(h.optString(i));
        hidden.add(getPackageName());
        JSONArray uh = cfg.optJSONArray("userHidden"); // hidden by the user from the app menu
        if (uh != null) for (int i = 0; i < uh.length(); i++) hidden.add(uh.optString(i));

        // Every launchable TV app, by package.
        Map<String, ResolveInfo> all = new LinkedHashMap<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                if (!all.containsKey(ri.activityInfo.packageName)) all.put(ri.activityInfo.packageName, ri);
            }
        }

        List<String> order = new ArrayList<>();
        JSONArray items = s.optJSONArray("items");
        if (items != null) for (int i = 0; i < items.length(); i++) order.add(items.optString(i));
        if (s.optBoolean("includeRest", items == null)) {
            List<ResolveInfo> rest = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : all.entrySet()) {
                if (!order.contains(e.getKey())) rest.add(e.getValue());
            }
            Collections.sort(rest, (a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
            for (ResolveInfo ri : rest) order.add(ri.activityInfo.packageName);
        }

        List<Tile> out = new ArrayList<>();
        for (String key : order) {
            if (hidden.contains(key)) continue;
            if (s.optBoolean("excludeShown", false) && shown.contains(key)) continue;
            if ("settings".equals(key)) {
                Tile t = new Tile();
                t.label = s.optString("settingsLabel", getString(R.string.settings));
                t.icon = getDrawable(R.drawable.ic_settings);
                t.labelInside = true;
                t.open = () -> start(new Intent(Settings.ACTION_SETTINGS));
                t.pkg = "settings";
                out.add(t);
                continue;
            }
            ResolveInfo ri = all.get(key);
            if (ri == null) continue;
            final String pkg = key;
            Tile t = new Tile();
            t.label = ri.loadLabel(pm).toString();
            try {
                t.banner = ri.activityInfo.loadBanner(pm);
                if (t.banner == null) t.banner = pm.getApplicationBanner(pkg);
            } catch (Exception ignored) { }
            t.icon = ri.loadIcon(pm);
            t.open = () -> launchPackage(pkg);
            t.pkg = pkg;
            out.add(t);
            shown.add(pkg);
        }
        if (s.optBoolean("includeRest", false)) out.add(hiddenDrawerTile());
        return out;
    }

    private List<Tile> inputTiles(JSONObject s) {
        List<Tile> out = new ArrayList<>();
        final String liveTv = cfg.optString("liveTvPackage", "com.mediatek.wwtv.tvcenter");
        if (s.optBoolean("liveTvTile", true)) {
            Tile t = new Tile();
            t.label = s.optString("liveTvLabel", "TV");
            t.icon = getDrawable(R.drawable.ic_tv);
            t.labelInside = true;
            t.hero = s.optBoolean("liveTvHero", true);
            t.open = () -> HomeGuardService.launch(this, liveTv);
            out.add(t);
        }
        TvInputManager tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        if (tim == null) return out;
        Set<String> hide = new HashSet<>();
        JSONArray h = s.optJSONArray("hide");
        if (h != null) for (int i = 0; i < h.length(); i++) hide.add(h.optString(i).toLowerCase(Locale.ROOT));
        try {
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info.isHidden(this)) continue;
                if (info.getType() == TvInputInfo.TYPE_TUNER) continue; // covered by the TV tile
                if (info.isPassthroughInput() && info.getParentId() != null) continue;
                CharSequence custom = info.loadCustomLabel(this);
                String label = (custom != null && custom.length() > 0 ? custom : info.loadLabel(this)).toString();
                if (hide.contains(label.toLowerCase(Locale.ROOT))) continue;
                final String id = info.getId();
                Tile t = new Tile();
                t.label = label;
                String low = label.toLowerCase(Locale.ROOT);
                t.icon = getDrawable(low.contains("hdmi") ? R.drawable.ic_hdmi
                        : low.equals("av") || low.contains("comp") ? R.drawable.ic_av : R.drawable.ic_input);
                t.labelInside = true;
                t.open = () -> {
                    Intent in = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id));
                    if (!start(in)) launchPackage(liveTv);
                };
                out.add(t);
            }
        } catch (Exception ignored) { }
        if (out.size() > 2) {
            List<Tile> rest = out.subList(1, out.size());
            Collections.sort(rest, (a, b) -> a.label.compareToIgnoreCase(b.label));
        }
        if (s.optBoolean("settingsTile", false)) {
            Tile t = new Tile();
            t.label = s.optString("settingsLabel", getString(R.string.settings));
            t.icon = getDrawable(R.drawable.ic_settings);
            t.labelInside = true;
            t.open = () -> start(new Intent(Settings.ACTION_SETTINGS));
            out.add(t);
        }
        return out;
    }

    private List<Tile> monitorTiles(JSONObject s) {
        List<Tile> out = new ArrayList<>();
        final String liveTv = cfg.optString("liveTvPackage", "com.mediatek.wwtv.tvcenter");
        out.add(action(getString(R.string.free_ram), R.drawable.ic_bolt, () -> monitor.freeRam(liveTv)));
        out.add(action(getString(R.string.speed_test), R.drawable.ic_speed, () -> monitor.speedTest()));
        out.add(action(getString(R.string.manage_apps), R.drawable.ic_apps, () -> start(new Intent(Settings.ACTION_APPLICATION_SETTINGS))));
        out.add(action(getString(R.string.network), R.drawable.ic_wifi, () -> start(new Intent(Settings.ACTION_WIFI_SETTINGS))));
        out.add(action(getString(R.string.storage), R.drawable.ic_storage, () -> start(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))));
        return out;
    }

    /**
     * The "Inicio" row. Items:
     *   autoStartTv     - open Live TV on power-on (config "autoStartTv")
     *   adb             - USB/network debugging (needs WRITE_SECURE_SETTINGS, granted over adb)
     *   stockLauncher   - open the Google TV home once, without changing the default
     *   defaultLauncher - shows the default home and lets the user pick this one or Google's
     */
    private List<Tile> toggleTiles(JSONObject s) {
        List<Tile> out = new ArrayList<>();
        JSONArray items = s.optJSONArray("items");
        if (items == null) items = new JSONArray().put("autoStartTv");
        for (int i = 0; i < items.length(); i++) {
            String key = items.optString(i);
            if ("autoStartTv".equals(key)) out.add(autoStartTile());
            else if ("adb".equals(key)) out.add(adbTile());
            else if ("stockLauncher".equals(key)) out.add(action(getString(R.string.google_launcher), R.drawable.ic_apps, this::openStockLauncher));
            else if ("defaultLauncher".equals(key)) out.add(defaultLauncherTile());
        }
        return out;
    }

    private Tile autoStartTile() {
        final String prefix = getString(R.string.tv_on_power) + ": ";
        return action(prefix + yesNo(cfg.optBoolean("autoStartTv", true)), R.drawable.ic_tv, () -> {
            try {
                JSONObject full = Config.load(this);
                boolean on = !full.optBoolean("autoStartTv", true);
                full.put("autoStartTv", on);
                saveConfig(full);
                // Only the text changes: no rebuild, so nothing moves on screen.
                setLabel(getCurrentFocus(), prefix, prefix + yesNo(on));
                toast(getString(on ? R.string.toast_tv_on : R.string.toast_tv_off));
            } catch (Exception ignored) { }
        });
    }

    private Tile adbTile() {
        final String prefix = getString(R.string.usb_debugging) + ": ";
        Tile t = action(prefix + yesNo(adbOn()), R.drawable.ic_code, () -> {
            boolean now = adbOn();
            try {
                Settings.Global.putInt(getContentResolver(), Settings.Global.ADB_ENABLED, now ? 0 : 1);
                syncStates(); // labels come from the real setting, never from what we assumed
                toast(getString(!adbOn() ? R.string.toast_adb_off : R.string.toast_adb_on));
            } catch (SecurityException e) {
                // Permission not granted (installed without install.sh): open the developer options.
                toast(getString(R.string.toast_no_permission));
                start(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            }
        });
        adbToggle = t;
        return t;
    }

    private Tile adbToggle;

    private boolean adbOn() {
        return Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
    }

    /**
     * Single source of truth: every tile showing a system setting re-reads it here, so the
     * "Startup" switch and the optimization row can never disagree.
     */
    private void syncStates() {
        if (adbToggle != null && adbToggle.labelView != null) {
            adbToggle.labelView.setText(getString(R.string.usb_debugging) + ": " + yesNo(adbOn()));
        }
        refreshOptimizer();
    }

    /** Calls syncStates() as soon as any watched system setting changes, whoever changes it. */
    private final android.database.ContentObserver settingsWatcher =
            new android.database.ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override public void onChange(boolean selfChange) { syncStates(); }
            };

    /** Free storage has no change notification: re-check every few seconds while on screen. */
    private final Runnable storagePoll = new Runnable() {
        @Override public void run() {
            syncStates();
            handler.postDelayed(this, 5_000);
        }
    };

    private void watchSettings(boolean on) {
        android.content.ContentResolver cr = getContentResolver();
        handler.removeCallbacks(storagePoll);
        if (!on) {
            cr.unregisterContentObserver(settingsWatcher);
            return;
        }
        handler.postDelayed(storagePoll, 5_000);
        for (android.net.Uri u : new android.net.Uri[]{
                Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
                Settings.Global.getUriFor(Settings.Global.WINDOW_ANIMATION_SCALE),
                Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE),
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                Settings.Secure.getUriFor("screensaver_components"),
                Settings.Secure.getUriFor("screensaver_enabled"),
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)}) {
            cr.registerContentObserver(u, false, settingsWatcher);
        }
    }

    private static final String STOCK_HOME = "com.google.android.tvlauncher";

    /** Opens Google's home screen once; the Home button still brings this launcher back. */
    private void openStockLauncher() {
        HomeGuardService.allowStockOnce();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(STOCK_HOME);
        if (!start(i)) toast(getString(R.string.toast_google_unavailable));
    }

    private Tile defaultLauncherTile() {
        final String prefix = getString(R.string.default_prefix) + ": ";
        final String[] names = {"Ariza Launcher", "Google TV"};
        boolean ours = cfg.optBoolean("overrideHome", true);
        return action(prefix + names[ours ? 0 : 1], R.drawable.ic_home, () -> {
            boolean cur = Config.load(this).optBoolean("overrideHome", true);
            new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(getString(R.string.default_title))
                    .setSingleChoiceItems(names, cur ? 0 : 1, (d, which) -> {
                        d.dismiss();
                        boolean pickOurs = which == 0;
                        try {
                            JSONObject full = Config.load(this);
                            full.put("overrideHome", pickOurs);
                            saveConfig(full);
                        } catch (Exception ignored) { }
                        setLabel(getCurrentFocus(), prefix, prefix + names[pickOurs ? 0 : 1]);
                        if (pickOurs) {
                            toast(getString(R.string.toast_home_ours, names[0]));
                        } else {
                            toast(getString(R.string.toast_home_google, getString(R.string.app_name)));
                            openStockLauncher();
                        }
                    })
                    .show();
        });
    }

    /* ---------- optimization row ---------- */

    private Optimizer optimizer;
    private final List<Tile> optTiles = new ArrayList<>();
    private TextView optValue, optDetail;
    private View optBar;
    private FrameLayout optBarBox;

    /** Status card: score, progress bar and what's left. */
    private View optimizeHeader(int text, int sub, Typeface face) {
        optimizer = new Optimizer(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(theme.optInt("cornerRadius", 18)));
        bg.setColor(Config.color(theme, "tile", "#26FFFFFF"));
        card.setBackground(bg);
        TextView title = new TextView(this);
        title.setText(R.string.opt_status);
        title.setTextColor(sub);
        title.setTypeface(face);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        card.addView(title);
        optValue = new TextView(this);
        optValue.setTextColor(text);
        optValue.setTypeface(face);
        optValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        card.addView(optValue);
        optBarBox = new FrameLayout(this);
        GradientDrawable track = new GradientDrawable();
        track.setCornerRadius(dp(2));
        track.setColor(0x33FFFFFF);
        optBarBox.setBackground(track);
        optBar = new View(this);
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(2));
        optBar.setBackground(fill);
        optBarBox.addView(optBar, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(4));
        blp.topMargin = dp(4);
        blp.bottomMargin = dp(4);
        card.addView(optBarBox, blp);
        optDetail = new TextView(this);
        optDetail.setTextColor(sub);
        optDetail.setTypeface(face);
        optDetail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        card.addView(optDetail);
        LinearLayout row = new LinearLayout(this);
        row.addView(card, new LinearLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private List<Tile> optimizeTiles() {
        optTiles.clear();
        for (final String id : Optimizer.ALL) {
            final Tile t = new Tile();
            t.labelInside = true;
            t.pkg = null;
            t.label = optimizer.label(id);
            t.icon = getDrawable(optimizer.done(id) ? R.drawable.ic_check : R.drawable.ic_todo);
            t.open = () -> {
                String msg = optimizer.fix(id);
                if (msg != null) toast(msg);
                syncStates();
            };
            t.key = "opt:" + id;
            optTiles.add(t);
        }
        refreshOptimizerLater();
        return new ArrayList<>(optTiles);
    }

    private void refreshOptimizerLater() {
        new Handler(Looper.getMainLooper()).post(this::refreshOptimizer);
    }

    /** Re-checks everything and updates the row in place (no rebuild, nothing moves). */
    private void refreshOptimizer() {
        if (optimizer == null || optValue == null) return;
        int score = optimizer.score(), left = optimizer.pendingCount();
        optValue.setText(score + "%");
        optDetail.setText(left == 0 ? getString(R.string.opt_all_done) : getString(R.string.opt_pending, left));
        int color = score == 100 ? 0xFF30D158 : score >= 70 ? 0xFF64D2FF : 0xFFFFD60A;
        ((GradientDrawable) optBar.getBackground()).setColor(color);
        optBarBox.post(() -> {
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) optBar.getLayoutParams();
            p.width = Math.round(optBarBox.getWidth() * score / 100f);
            optBar.setLayoutParams(p);
        });
        for (int i = 0; i < optTiles.size() && i < Optimizer.ALL.length; i++) {
            Tile t = optTiles.get(i);
            String id = Optimizer.ALL[i];
            if (t.labelView != null) t.labelView.setText(optimizer.label(id));
            if (t.iconView != null) t.iconView.setImageResource(optimizer.done(id) ? R.drawable.ic_check : R.drawable.ic_todo);
        }
    }

    /* ---------- favourites and hidden apps ---------- */

    /** The favourites row: the first apps section with a fixed list ("items", no "includeRest"). */
    static JSONObject favouritesSection(JSONObject cfg) {
        JSONArray secs = cfg.optJSONArray("sections");
        for (int i = 0; secs != null && i < secs.length(); i++) {
            JSONObject s = secs.optJSONObject(i);
            if (s != null && "apps".equals(s.optString("type", "apps")) && !s.optBoolean("includeRest", false)) {
                if (s.optJSONArray("items") == null) try { s.put("items", new JSONArray()); } catch (Exception ignored) { }
                return s;
            }
        }
        return null;
    }

    static JSONArray favourites(JSONObject cfg) {
        JSONObject s = favouritesSection(cfg);
        return s == null ? null : s.optJSONArray("items");
    }

    /** Installed apps the user hid from the app menu. */
    private List<String> userHidden() {
        List<String> out = new ArrayList<>();
        JSONArray uh = cfg.optJSONArray("userHidden");
        for (int i = 0; uh != null && i < uh.length(); i++) {
            String p = uh.optString(i);
            try {
                getPackageManager().getApplicationInfo(p, 0);
                out.add(p);
            } catch (Exception uninstalled) { }
        }
        return out;
    }

    private Tile hiddenDrawerTile() {
        Tile t = action(getString(R.string.hidden_drawer, userHidden().size()), R.drawable.ic_hidden, this::openHiddenDrawer);
        t.key = "hiddenDrawer";
        return t;
    }

    /** The drawer: every app the user hid; picking one shows it again. */
    private void openHiddenDrawer() {
        final List<String> pkgs = userHidden();
        if (pkgs.isEmpty()) {
            toast(getString(R.string.hidden_none));
            return;
        }
        PackageManager pm = getPackageManager();
        List<String> labels = new ArrayList<>();
        List<Drawable> icons = new ArrayList<>();
        for (String p : pkgs) {
            try {
                labels.add(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString());
                icons.add(pm.getApplicationIcon(p));
            } catch (Exception e) {
                labels.add(p);
                icons.add(null);
            }
        }
        int text = Config.color(theme, "text", "#F5F5F7"), sub = Config.color(theme, "subtext", "#8E8E93");
        Typeface face = Typeface.create(theme.optString("font", "sans-serif-light"), Typeface.NORMAL);
        AppMenu.pickList(this, getString(R.string.hidden_title), getString(R.string.hidden_hint), labels, icons,
                v -> dp(v), text, sub, face, index -> {
                    try {
                        JSONObject full = Config.load(this);
                        JSONArray uh = full.optJSONArray("userHidden"), next = new JSONArray();
                        for (int i = 0; uh != null && i < uh.length(); i++) {
                            if (!pkgs.get(index).equals(uh.optString(i))) next.put(uh.optString(i));
                        }
                        full.put("userHidden", next);
                        saveConfig(full);
                        rebuildKeepingFocus();
                        toast(getString(R.string.unhidden_toast, labels.get(index)));
                    } catch (Exception ignored) { }
                });
    }

    private String keepFocusKey;
    private View keepFocusView;

    /** Rebuilds the screen with the focus on the same tile as before (e.g. after disabling an app). */
    private void rebuildKeepingFocus() {
        View v = getCurrentFocus();
        while (v != null && !(v.getTag() instanceof Tile)) v = v.getParent() instanceof View ? (View) v.getParent() : null;
        keepFocusKey = v != null ? keyOf((Tile) v.getTag()) : null;
        build();
        keepFocusKey = null;
        if (keepFocusView != null) {
            keepFocusView.requestFocus();
            keepFocusView = null;
        }
    }

    private static String keyOf(Tile t) {
        return t.key != null ? t.key : t.pkg != null ? t.pkg : t.label;
    }

    private String yesNo(boolean on) {
        return getString(on ? R.string.yes : R.string.no);
    }

    /** "Monday 14 December" in the TV's language and word order, first letter capitalised. */
    static String longDate(long now) {
        Locale l = Locale.getDefault();
        String d = DateFormat.format(DateFormat.getBestDateTimePattern(l, "EEEEdMMMM"), now).toString();
        return d.isEmpty() ? d : d.substring(0, 1).toUpperCase(l) + d.substring(1);
    }

    /** Section title: "@section_apps" picks the string in the TV's language; anything else is shown as is. */
    private String title(String t) {
        if (!t.startsWith("@")) return t;
        int id = getResources().getIdentifier(t.substring(1), "string", getPackageName());
        return id != 0 ? getString(id) : t.substring(1);
    }

    private void toast(String msg) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
    }

    /** Writes the on-device config.json (pull-config.sh brings it back to the repo). */
    private void saveConfig(JSONObject full) throws Exception {
        java.io.File f = Config.externalFile(this);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            out.write(full.toString(2).getBytes("UTF-8"));
        }
        loadedStamp = Config.stamp(this);
        cfg = full;
    }

    /** Replaces the text of the TextView under v that starts with prefix. */
    private static void setLabel(View v, String prefix, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(prefix)) {
            ((TextView) v).setText(text);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setLabel(g.getChildAt(i), prefix, text);
        }
    }

    private Tile action(String label, int icon, Runnable run) {
        Tile t = new Tile();
        t.label = label;
        t.icon = getDrawable(icon);
        t.labelInside = true;
        t.open = run;
        return t;
    }

    private View tileView(Tile t, JSONObject section, int text, int sub, Typeface face) {
        int w = dp(section.optInt("tileWidth", theme.optInt("tileWidth", 208)));
        if (t.hero) w = Math.round(w * (float) section.optDouble("heroWidthFactor", 1.7));
        int hgt = dp(section.optInt("tileHeight", theme.optInt("tileHeight", 117)));
        float radius = dp(theme.optInt("cornerRadius", 18));
        float scale = (float) theme.optDouble("focusScale", 1.1);
        String labels = theme.optString("labels", "focused"); // always | focused | never

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setClipChildren(false);
        int pad = dp(5);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(w + 2 * pad, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.rightMargin = dp(theme.optInt("tileSpacing", 26));
        box.setLayoutParams(blp);

        FrameLayout card = new FrameLayout(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(radius);
        if (t.hero) {
            JSONArray hc = theme.optJSONArray("heroColors");
            int c1 = Config.color(new JSONObject(), "x", hc != null ? hc.optString(0, "#0A84FF") : "#0A84FF");
            int c2 = Config.color(new JSONObject(), "x", hc != null ? hc.optString(1, "#5E5CE6") : "#5E5CE6");
            shape.setOrientation(GradientDrawable.Orientation.TL_BR);
            shape.setColors(new int[]{c1, c2});
        } else {
            shape.setColor(Config.color(theme, "tile", "#1C1C1E"));
        }
        card.setBackground(shape);
        card.setClipToOutline(true);
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);

        // Frame = card + room for the rotating halo around it; the whole frame scales on focus.
        final FrameLayout frame = new FrameLayout(this);
        frame.setClipChildren(false);
        final HaloView halo = theme.optBoolean("halo", true) ? new HaloView(this, haloColors(),
                radius + pad, dp(theme.optInt("haloWidth", 3)), theme.optLong("haloSpeedMs", 2200)) : null;
        if (halo != null) frame.addView(halo, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(w, hgt);
        clp.setMargins(pad, pad, pad, pad);
        frame.addView(card, clp);
        box.addView(frame, new LinearLayout.LayoutParams(w + 2 * pad, hgt + 2 * pad));

        if (t.banner != null && !t.labelInside) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(t.banner);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else {
            LinearLayout inner = new LinearLayout(this);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(t.icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            t.iconView = iv;
            if (t.labelInside) iv.setColorFilter(text);
            int is = Math.round(hgt * (t.hero ? 0.4f : t.labelInside ? 0.32f : 0.5f));
            inner.addView(iv, new LinearLayout.LayoutParams(is, is));
            if (t.labelInside) {
                TextView l = new TextView(this);
                t.labelView = l;
                l.setText(t.label);
                l.setTextColor(text);
                l.setTypeface(face);
                l.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.hero ? 18 : t.label.length() > 10 ? 12 : 15);
                if (t.hero) l.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                l.setPadding(0, dp(8), 0, 0);
                l.setSingleLine(true);
                l.setGravity(Gravity.CENTER);
                inner.addView(l, new LinearLayout.LayoutParams(-1, -2));
            }
            card.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        }

        final TextView label = new TextView(this);
        label.setText(t.label);
        label.setTextColor(text);
        label.setTypeface(face);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(12), 0, 0);
        boolean showLabel = !t.labelInside && !"never".equals(labels);
        label.setVisibility(showLabel && "always".equals(labels) ? View.VISIBLE : View.INVISIBLE);
        box.addView(label, new LinearLayout.LayoutParams(-1, -2));

        card.setOnFocusChangeListener((v, has) -> {
            frame.animate().scaleX(has ? scale : 1f).scaleY(has ? scale : 1f)
                    .setDuration(160).start();
            if (halo != null) { if (has) halo.start(); else halo.stop(); }
            if (showLabel && "focused".equals(labels)) label.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
        });
        card.setOnClickListener(v -> t.open.run());
        box.setTag(t);
        card.setOnKeyListener((v, code, ev) -> {
            boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
            if (!ok) return false;
            // Holding OK on an app enters move mode; a normal press opens it.
            boolean held = ev.getRepeatCount() > 0 || ev.isLongPress()
                    || ev.getEventTime() - ev.getDownTime() > 600;
            if (ev.getAction() == KeyEvent.ACTION_DOWN && held && t.pkg != null && !longPressed) {
                longPressed = true;
                showMenu(t, box, frame);
                return true;
            }
            if (ev.getAction() == KeyEvent.ACTION_UP) {
                if (longPressed) longPressed = false;
                else if (held && t.pkg != null) showMenu(t, box, frame); // remotes that don't auto-repeat
                else t.open.run();
            }
            return true;
        });
        if (firstTile == null) firstTile = card;
        if (keepFocusKey != null && keepFocusKey.equals(keyOf(t))) keepFocusView = card;
        return box;
    }

    /* ---------- move mode (reorder apps with the remote) ---------- */

    private String builtLanguage;
    private View moving, movingFrame;
    private boolean longPressed;

    /** Long press on an app: info and actions. "settings" has no app behind it: move only. */
    private void showMenu(Tile t, View box, View frame) {
        if ("settings".equals(t.pkg)) {
            startMoving(box, frame);
            return;
        }
        int text = Config.color(theme, "text", "#F5F5F7"), sub = Config.color(theme, "subtext", "#8E8E93");
        Typeface face = Typeface.create(theme.optString("font", "sans-serif-light"), Typeface.NORMAL);
        AppMenu.show(this, t.pkg, t.label, t.icon, v -> dp(v), text, sub, face, new AppMenu.Actions() {
            @Override public void move() { startMoving(box, frame); }
            @Override public boolean isFavourite() {
                JSONArray items = favourites(cfg);
                for (int i = 0; items != null && i < items.length(); i++) if (t.pkg.equals(items.optString(i))) return true;
                return false;
            }
            @Override public void toggleFavourite() {
                try {
                    JSONObject full = Config.load(MainActivity.this);
                    JSONArray items = favourites(full);
                    if (items == null) return;
                    boolean was = false;
                    JSONArray next = new JSONArray();
                    for (int i = 0; i < items.length(); i++) {
                        if (t.pkg.equals(items.optString(i))) was = true; else next.put(items.optString(i));
                    }
                    if (!was) next.put(t.pkg);
                    favouritesSection(full).put("items", next);
                    saveConfig(full);
                    rebuildKeepingFocus();
                    toast(getString(was ? R.string.fav_removed : R.string.fav_added, t.label));
                } catch (Exception ignored) { }
            }
            @Override public void hide() {
                try {
                    JSONObject full = Config.load(MainActivity.this);
                    JSONArray h = full.optJSONArray("userHidden");
                    if (h == null) full.put("userHidden", h = new JSONArray());
                    h.put(t.pkg);
                    saveConfig(full);
                    build();
                    android.widget.Toast.makeText(MainActivity.this, getString(R.string.hidden_toast, t.label),
                            android.widget.Toast.LENGTH_LONG).show();
                } catch (Exception ignored) { }
            }
        });
    }

    private void startMoving(View box, View frame) {
        moving = box;
        movingFrame = frame;
        frame.animate().scaleX(1.2f).scaleY(1.2f).alpha(0.85f).setDuration(160).start();
        android.widget.Toast.makeText(this, getString(R.string.move_hint), android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (moving == null) return super.dispatchKeyEvent(ev);
        int code = ev.getKeyCode();
        if (ev.getAction() == KeyEvent.ACTION_DOWN && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            LinearLayout row = (LinearLayout) moving.getParent();
            int from = row.indexOfChild(moving);
            int to = from + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            if (to >= 0 && to < row.getChildCount()) {
                View focus = getCurrentFocus();
                row.removeViewAt(from);
                row.addView(moving, to);
                if (focus != null) focus.requestFocus();
                moving.post(() -> moving.requestRectangleOnScreen(new android.graphics.Rect(0, 0, moving.getWidth(), moving.getHeight())));
            }
            return true;
        }
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        if (ok && longPressed) {
            // Still the same press that started move mode: wait for its release, don't save yet.
            if (ev.getAction() == KeyEvent.ACTION_UP) longPressed = false;
            return true;
        }
        if (ev.getAction() == KeyEvent.ACTION_UP && (ok || code == KeyEvent.KEYCODE_BACK)) {
            finishMoving();
            return true;
        }
        return true; // swallow everything else while moving
    }

    private void finishMoving() {
        LinearLayout row = (LinearLayout) moving.getParent();
        int section = ((Tile) moving.getTag()).section;
        JSONArray order = new JSONArray();
        for (int i = 0; i < row.getChildCount(); i++) {
            Object tag = row.getChildAt(i).getTag();
            if (tag instanceof Tile && ((Tile) tag).pkg != null) order.put(((Tile) tag).pkg);
        }
        float scale = (float) theme.optDouble("focusScale", 1.1);
        movingFrame.animate().scaleX(scale).scaleY(scale).alpha(1f).setDuration(160).start();
        moving = null;
        movingFrame = null;
        longPressed = false;
        try {
            JSONObject full = Config.load(this);
            full.getJSONArray("sections").getJSONObject(section).put("items", order);
            saveConfig(full);
        } catch (Exception e) {
            android.widget.Toast.makeText(this, getString(R.string.save_failed), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    static JSONObject wallpaperConfig(JSONObject cfg) {
        JSONObject wp = cfg.optJSONObject("wallpaper");
        return wp != null ? wp : new JSONObject();
    }

    static int[] colors(JSONObject wp) {
        JSONArray a = wp.optJSONArray("colors");
        String[] def = {"#3A1C71", "#0B3D91", "#5E2750", "#123B4A"};
        int n = a != null && a.length() > 0 ? a.length() : def.length;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            out[i] = Config.color(new JSONObject(), "x", a != null && a.length() > 0 ? a.optString(i) : def[i]);
        }
        return out;
    }

    private int[] haloColors() {
        JSONArray a = theme.optJSONArray("haloColors");
        String[] def = {"#FFFFFF", "#64D2FF", "#BF5AF2"};
        int n = a != null && a.length() > 0 ? a.length() : def.length;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            out[i] = Config.color(new JSONObject(), "x", a != null && a.length() > 0 ? a.optString(i) : def[i]);
        }
        return out;
    }

    private void launchPackage(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i != null) start(i);
    }

    private boolean start(Intent i) {
        // Settings screens: go straight to the TV settings app (avoids the "complete action using" chooser).
        if (i.getAction() != null && i.getAction().startsWith("android.settings.") && i.getPackage() == null) {
            Intent tv = new Intent(i).setPackage("com.android.tv.settings");
            if (getPackageManager().resolveActivity(tv, 0) != null) i = tv;
        }
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
