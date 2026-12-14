package com.tvopt.home;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Locale;

/** Screensaver: the launcher's wallpaper drifting slowly, with a large thin clock. */
public class ClockDream extends DreamService {
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Config.localized(base));
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView clock, date;
    private LinearLayout block;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            clock.setText(DateFormat.format(DateFormat.is24HourFormat(ClockDream.this) ? "HH:mm" : "h:mm", now));
            date.setText(MainActivity.longDate(now));
            // Move the clock to a new spot every minute, far from the last one, so no pixel stays lit.
            if (block.getWidth() > 0) {
                FrameLayout parent = (FrameLayout) block.getParent();
                float maxX = parent.getWidth() - block.getWidth(), maxY = parent.getHeight() - block.getHeight();
                float x, y;
                int tries = 0;
                do {
                    x = (float) (maxX * Math.random());
                    y = (float) (maxY * Math.random());
                } while (Math.hypot(x - block.getX(), y - block.getY()) < Math.min(maxX, maxY) / 2 && ++tries < 20);
                // Fade out, jump, fade in: calmer than sliding across the screen.
                final float nx = x, ny = y;
                block.animate().alpha(0f).setDuration(800).withEndAction(() -> {
                    block.setX(nx);
                    block.setY(ny);
                    block.animate().alpha(1f).setDuration(800).start();
                }).start();
            }
            // Next tick on the next minute boundary, so the time shown is always current.
            handler.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000);
        }
    };

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        JSONObject cfg = Config.load(this);
        JSONObject wp = MainActivity.wallpaperConfig(cfg);

        FrameLayout root = new FrameLayout(this);
        AuroraView aurora = new AuroraView(this, Config.color(wp, "base", "#000000"), MainActivity.colors(wp));
        root.addView(aurora, new FrameLayout.LayoutParams(-1, -1));
        aurora.animateDrift(true, 0.3f, 90_000);   // wide, slow, never-ending flow

        block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setGravity(Gravity.CENTER_HORIZONTAL);
        clock = new TextView(this);
        clock.setTextColor(0xFFF5F5F7);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 110);
        date = new TextView(this);
        date.setTextColor(0xCCF5F5F7);
        date.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        block.addView(clock);
        date.setGravity(Gravity.CENTER);
        block.addView(date, new LinearLayout.LayoutParams(-1, -2));
        root.addView(block, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(root);
    }

    @Override public void onDreamingStarted() {
        super.onDreamingStarted();
        HomeGuardService.ensureEnabled(this);
        handler.post(tick);
    }

    @Override public void onDreamingStopped() {
        handler.removeCallbacks(tick);
        super.onDreamingStopped();
    }
}
