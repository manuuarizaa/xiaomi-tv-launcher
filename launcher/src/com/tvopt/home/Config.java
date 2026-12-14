package com.tvopt.home;

import android.content.Context;
import android.graphics.Color;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/** Loads config.json: the copy pushed by adb wins over the bundled default. */
final class Config {
    static File externalFile(Context c) {
        File dir = c.getExternalFilesDir(null);
        return dir == null ? null : new File(dir, "config.json");
    }

    static long stamp(Context c) {
        File f = externalFile(c);
        return f != null && f.exists() ? f.lastModified() : 0;
    }

    static JSONObject load(Context c) {
        try {
            File f = externalFile(c);
            if (f != null && f.exists()) return new JSONObject(read(new FileInputStream(f)));
        } catch (Exception ignored) {
            // Broken pushed config: fall back to the bundled one.
        }
        try {
            return new JSONObject(read(c.getAssets().open("config.json")));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /**
     * Context in the language set by "language" in config ("es", "en", "fr", "pt", "de", "it", "uk");
     * "auto" or absent follows the TV's language.
     */
    static Context localized(Context base) {
        String lang = load(base).optString("language", "auto");
        if (lang.isEmpty() || "auto".equals(lang)) return base;
        java.util.Locale l = java.util.Locale.forLanguageTag(lang);
        java.util.Locale.setDefault(l);
        android.content.res.Configuration conf = new android.content.res.Configuration(base.getResources().getConfiguration());
        conf.setLocale(l);
        return base.createConfigurationContext(conf);
    }

    static int color(JSONObject o, String key, String def) {
        try {
            return Color.parseColor(o.optString(key, def));
        } catch (Exception e) {
            return Color.parseColor(def);
        }
    }

    private static String read(InputStream in) throws Exception {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }
}
