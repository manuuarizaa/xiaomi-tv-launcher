package com.tvopt.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Apple-style wallpaper: a dark base with a few large, soft colour glows.
 * Static on the home screen (zero cost); drifts slowly when animated (screensaver).
 */
final class AuroraView extends View {
    private final int base;
    private final int[] colors;
    private final float[][] spots = {{0.15f, 0.2f, 0.75f}, {0.85f, 0.35f, 0.65f}, {0.5f, 1.05f, 0.8f}, {0.05f, 0.9f, 0.5f}};
    private final Paint paint = new Paint();
    private final Matrix m = new Matrix();
    private RadialGradient[] shaders;
    private float t;
    private ValueAnimator anim;

    AuroraView(Context c, int base, int[] colors) {
        super(c);
        this.base = base;
        this.colors = colors;
    }

    private float amp = 0.08f;

    /** Moves the glows continuously. amplitude: fraction of the screen each glow wanders off its spot. */
    void animateDrift(boolean on) { animateDrift(on, 0.08f, 60_000); }

    void animateDrift(boolean on, float amplitude, long periodMs) {
        amp = amplitude;
        if (on && anim == null) {
            anim = ValueAnimator.ofFloat(0f, (float) (2 * Math.PI));
            anim.setDuration(periodMs);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        } else if (!on && anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        int n = Math.min(colors.length, spots.length);
        shaders = new RadialGradient[n];
        for (int i = 0; i < n; i++) {
            float r = Math.max(w, h) * spots[i][2];
            int c = colors[i];
            shaders[i] = new RadialGradient(0, 0, r,
                    new int[]{c, (c & 0x00FFFFFF) | 0x40000000, c & 0x00FFFFFF},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(base);
        if (shaders == null) return;
        int w = getWidth(), h = getHeight();
        for (int i = 0; i < shaders.length; i++) {
            // Each glow wanders on its own Lissajous path; the screensaver uses a wide amplitude so
            // every area of the screen keeps changing colour (no static image, no burn-in).
            float dx = (float) (Math.sin(t * (1 + i % 2) + i * 1.7) + 0.5 * Math.sin(t * 3 + i)) * amp * w;
            float dy = (float) (Math.cos(t * (2 - i % 2) + i * 2.3) + 0.5 * Math.cos(t * 2 + i * 0.7)) * amp * h;
            m.setTranslate(spots[i][0] * w + dx, spots[i][1] * h + dy);
            shaders[i].setLocalMatrix(m);
            paint.setShader(shaders[i]);
            canvas.drawRect(0, 0, w, h, paint);
        }
    }

    @Override protected void onDetachedFromWindow() {
        animateDrift(false);
        super.onDetachedFromWindow();
    }
}
