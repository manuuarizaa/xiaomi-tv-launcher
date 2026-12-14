package com.tvopt.home;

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
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView clock, date;
    private LinearLayout block;
    private int step;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            clock.setText(DateFormat.format(DateFormat.is24HourFormat(ClockDream.this) ? "HH:mm" : "h:mm", now));
            String d = DateFormat.format("EEEE d 'de' MMMM", now).toString();
            date.setText(d.substring(0, 1).toUpperCase(Locale.getDefault()) + d.substring(1));
            // Shift the clock a little every few minutes so it never sits in one spot.
            if (step++ % 20 == 0 && block.getWidth() > 0) {
                FrameLayout parent = (FrameLayout) block.getParent();
                float maxX = parent.getWidth() - block.getWidth(), maxY = parent.getHeight() - block.getHeight();
                block.animate().x((float) (maxX * (0.1 + 0.8 * Math.random())))
                        .y((float) (maxY * (0.15 + 0.7 * Math.random()))).setDuration(3000).start();
            }
            handler.postDelayed(this, 15_000);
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
        aurora.animateDrift(true);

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
        handler.post(tick);
    }

    @Override public void onDreamingStopped() {
        handler.removeCallbacks(tick);
        super.onDreamingStopped();
    }
}
