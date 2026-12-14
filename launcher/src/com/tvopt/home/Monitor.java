package com.tvopt.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** Live system stats (RAM, storage, network, temperature, uptime) plus one-press optimisations. */
final class Monitor {
    interface Dp { int of(float v); }

    private final Activity a;
    private final Dp dp;
    private final int text, sub, tile;
    private final float radius;
    private final Typeface face;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ActivityManager am;

    private Card ram, storage, net, speed, uptime;
    private long lastRx = -1, lastTx, lastAt;
    private volatile boolean testing;
    private int wifiSpeed;

    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 2000);
        }
    };

    Monitor(Activity a, Dp dp, int text, int sub, int tile, float radius, Typeface face) {
        this.a = a;
        this.dp = dp;
        this.text = text;
        this.sub = sub;
        this.tile = tile;
        this.radius = radius;
        this.face = face;
        this.am = (ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE);
    }

    /* ---------- stat cards ---------- */

    private final class Card {
        final LinearLayout root;
        final TextView value, detail;
        final View barFill;
        final FrameLayout bar;

        Card(String title, boolean withBar, int w, int h) {
            root = new LinearLayout(a);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp.of(14), dp.of(8), dp.of(14), dp.of(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(radius);
            bg.setColor(tile);
            root.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
            lp.rightMargin = dp.of(14);
            root.setLayoutParams(lp);

            TextView t = label(title, sub, 11);
            root.addView(t);
            value = label("—", text, 17);
            value.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            root.addView(value);
            if (withBar) {
                bar = new FrameLayout(a);
                GradientDrawable track = new GradientDrawable();
                track.setCornerRadius(dp.of(2));
                track.setColor(0x33FFFFFF);
                bar.setBackground(track);
                barFill = new View(a);
                GradientDrawable fill = new GradientDrawable();
                fill.setCornerRadius(dp.of(2));
                fill.setColor(0xFF64D2FF);
                barFill.setBackground(fill);
                bar.addView(barFill, new FrameLayout.LayoutParams(0, -1));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp.of(4));
                blp.topMargin = dp.of(4);
                blp.bottomMargin = dp.of(2);
                root.addView(bar, blp);
            } else {
                bar = null;
                barFill = null;
            }
            detail = label("", sub, 10);
            root.addView(detail);
        }

        void set(String v, String d, float fraction) {
            value.setText(v);
            detail.setText(d);
            if (bar != null && bar.getWidth() > 0) {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) barFill.getLayoutParams();
                p.width = Math.round(bar.getWidth() * Math.max(0f, Math.min(1f, fraction)));
                ((GradientDrawable) barFill.getBackground()).setColor(fraction > 0.85f ? 0xFFFF453A : fraction > 0.7f ? 0xFFFFD60A : 0xFF64D2FF);
                barFill.setLayoutParams(p);
            }
        }
    }

    private TextView label(String s, int color, int sp) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setSingleLine(true);
        return t;
    }

    View statsRow(int w, int h) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        ram = new Card("Memoria RAM", true, w, h);
        storage = new Card("Almacenamiento", true, w, h);
        net = new Card("Red", false, w * 7 / 5, h); // wider: link speed + both rates
        speed = new Card("Velocidad internet", false, w, h);
        uptime = new Card("Encendida desde", false, w, h);
        for (Card c : new Card[]{ram, storage, net, speed, uptime}) row.addView(c.root);
        speed.set("—", "Pulsa \"Test de velocidad\"", 0);
        return row;
    }

    void start() {
        handler.removeCallbacks(refresher);
        handler.post(refresher);
    }

    void stop() {
        handler.removeCallbacks(refresher);
    }

    private void refresh() {
        if (ram == null) return;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long used = mi.totalMem - mi.availMem;
        ram.set(gb(used).replace(" GB", "") + " / " + gb(mi.totalMem), "Libre: " + mb(mi.availMem), used / (float) mi.totalMem);

        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long total = fs.getTotalBytes(), free = fs.getAvailableBytes();
        storage.set(gb(total - free).replace(" GB", "") + " / " + gb(total), "Libre: " + gb(free), (total - free) / (float) total);

        long rx = TrafficStats.getTotalRxBytes(), tx = TrafficStats.getTotalTxBytes(), now = SystemClock.elapsedRealtime();
        String rate = "";
        if (lastRx >= 0 && now > lastAt) {
            float secs = (now - lastAt) / 1000f;
            rate = (wifiSpeed > 0 ? wifiSpeed + " Mbps · " : "") + "↓ " + rateOf((rx - lastRx) / secs) + " · ↑ " + rateOf((tx - lastTx) / secs);
        }
        lastRx = rx;
        lastTx = tx;
        lastAt = now;
        net.set(link(), rate, 0);


        long up = SystemClock.elapsedRealtime() / 60000;
        uptime.set(up >= 60 ? (up / 60) + " h " + (up % 60) + " min" : up + " min", "Desde el último reinicio", 0);
    }

    private String link() {
        ConnectivityManager cm = (ConnectivityManager) a.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities nc = cm == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (nc == null) return "Sin conexión";
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            WifiManager wm = (WifiManager) a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
            if (wi != null) {
                int level = WifiManager.calculateSignalLevel(wi.getRssi(), 101);
                wifiSpeed = wi.getLinkSpeed();
                return "Wi‑Fi " + level + "%";
            }
            return "Wi‑Fi";
        }
        return "Conectada";
    }

    private static String mb(long b) {
        return (b / (1024 * 1024)) + " MB";
    }

    private static String gb(long b) {
        return String.format(Locale.ROOT, "%.1f GB", b / 1073741824f);
    }

    private static String rateOf(float bps) {
        if (bps > 1048576) return String.format(Locale.ROOT, "%.1f MB/s", bps / 1048576f);
        return String.format(Locale.ROOT, "%.0f KB/s", bps / 1024f);
    }

    /* ---------- actions ---------- */

    void freeRam(String keepPkg) {
        ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(before);
        for (ApplicationInfo ai : a.getPackageManager().getInstalledApplications(0)) {
            if (ai.packageName.equals(a.getPackageName()) || ai.packageName.equals(keepPkg)) continue;
            am.killBackgroundProcesses(ai.packageName);
        }
        handler.postDelayed(() -> {
            ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(after);
            long freed = Math.max(0, after.availMem - before.availMem);
            Toast.makeText(a, "Memoria liberada: " + mb(freed) + " · Libre: " + mb(after.availMem), Toast.LENGTH_LONG).show();
            refresh();
        }, 1500);
    }

    void speedTest() {
        if (testing) return;
        testing = true;
        speed.set("Midiendo…", "Descargando 25 MB", 0);
        new Thread(() -> {
            String v, d;
            try {
                long t0 = SystemClock.elapsedRealtime();
                HttpURLConnection c = (HttpURLConnection) new URL("https://speed.cloudflare.com/__down?bytes=25000000").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) TVHome");
                long ping = SystemClock.elapsedRealtime() - t0;
                long n = 0, start = SystemClock.elapsedRealtime();
                try (InputStream in = c.getInputStream()) {
                    ping = SystemClock.elapsedRealtime() - t0;
                    start = SystemClock.elapsedRealtime();
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = in.read(buf)) > 0) {
                        n += r;
                        if (SystemClock.elapsedRealtime() - start > 12000) break;
                    }
                }
                float secs = Math.max(0.001f, (SystemClock.elapsedRealtime() - start) / 1000f);
                v = String.format(Locale.ROOT, "%.0f Mbps", n * 8 / secs / 1_000_000f);
                d = "Respuesta: " + ping + " ms";
            } catch (Exception e) {
                android.util.Log.w("TVHome", "speed test failed", e);
                v = "Error";
                d = "Sin conexión a internet";
            }
            final String fv = v, fd = d;
            handler.post(() -> {
                speed.set(fv, fd, 0);
                testing = false;
            });
        }).start();
    }
}
