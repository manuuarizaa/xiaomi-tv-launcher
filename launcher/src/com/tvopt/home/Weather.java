package com.tvopt.home;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Current weather from Open-Meteo (free, no API key). Location comes from config
 * ("header.weatherLat/weatherLon") or, if absent, is approximated from the public IP.
 * Cached for 30 minutes so rebuilding the home screen never waits on the network.
 */
final class Weather {
    interface Listener { void onWeather(String text); }

    private static final long TTL_MS = 30 * 60 * 1000;
    private static int[] cached; // {temperature, WMO code}
    private static long cachedAt;
    private static boolean loading;

    static void get(android.content.Context c, JSONObject header, Listener l) {
        if (cached != null) l.onWeather(format(c, cached));
        if (loading || (cached != null && SystemClock.elapsedRealtime() - cachedAt < TTL_MS)) return;
        loading = true;
        final double lat = header.optDouble("weatherLat", Double.NaN);
        final double lon = header.optDouble("weatherLon", Double.NaN);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            int[] result = null;
            try {
                double la = lat, lo = lon;
                if (Double.isNaN(la) || Double.isNaN(lo)) {
                    JSONObject ip = new JSONObject(fetch("https://get.geojs.io/v1/ip/geo.json"));
                    la = Double.parseDouble(ip.getString("latitude"));
                    lo = Double.parseDouble(ip.getString("longitude"));
                }
                JSONObject w = new JSONObject(fetch(String.format(Locale.ROOT,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code",
                        la, lo))).getJSONObject("current");
                result = new int[]{(int) Math.round(w.getDouble("temperature_2m")), w.getInt("weather_code")};
            } catch (Exception e) {
                // No network or API down: keep showing the last known value, if any.
                android.util.Log.w("TVHome", "weather failed", e);
            }
            final int[] r = result;
            main.post(() -> {
                loading = false;
                if (r != null) {
                    cached = r;
                    cachedAt = SystemClock.elapsedRealtime();
                    l.onWeather(format(c, r));
                }
            });
        }).start();
    }

    private static String format(android.content.Context c, int[] w) {
        return w[0] + "° " + c.getResources().getStringArray(R.array.weather)[group(w[1])];
    }

    /** WMO weather code -> index in R.array.weather (clear ... thunderstorm). */
    private static int group(int code) {
        if (code == 0) return 0;
        if (code <= 2) return 1;
        if (code == 3) return 2;
        if (code <= 48) return 3;
        if (code <= 57) return 4;
        if (code <= 67) return 5;
        if (code <= 77) return 6;
        if (code <= 82) return 7;
        if (code <= 86) return 8;
        return 9;
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
