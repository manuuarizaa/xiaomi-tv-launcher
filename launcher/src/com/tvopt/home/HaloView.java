package com.tvopt.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A glowing light that runs around the focused card's border. Only animates while shown. */
final class HaloView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final int[] colors;
    private final float radius, stroke;
    private SweepGradient shader;
    private float angle;
    private ValueAnimator anim;
    private final long periodMs;

    HaloView(Context c, int[] colors, float radius, float stroke, long periodMs) {
        super(c);
        this.colors = colors;
        this.radius = radius;
        this.stroke = stroke;
        this.periodMs = periodMs;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        setVisibility(INVISIBLE);
    }

    void start() {
        setVisibility(VISIBLE);
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 360f);
        anim.setDuration(periodMs);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            angle = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    void stop() {
        if (anim != null) anim.cancel();
        anim = null;
        setVisibility(INVISIBLE);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        // Bright head fading into a transparent tail, so it reads as a moving light.
        int n = colors.length;
        int[] c = new int[n + 2];
        float[] pos = new float[n + 2];
        c[0] = 0x00000000;
        pos[0] = 0f;
        for (int i = 0; i < n; i++) {
            c[i + 1] = colors[i];
            pos[i + 1] = 0.45f + 0.5f * i / Math.max(1, n - 1);
        }
        c[n + 1] = 0x00000000;
        pos[n + 1] = 1f;
        shader = new SweepGradient(w / 2f, h / 2f, c, pos);
        paint.setShader(shader);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (shader == null) return;
        matrix.setRotate(angle, getWidth() / 2f, getHeight() / 2f);
        shader.setLocalMatrix(matrix);
        float h = stroke / 2f;
        rect.set(h, h, getWidth() - h, getHeight() - h);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
