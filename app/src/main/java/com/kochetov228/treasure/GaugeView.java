package com.kochetov228.treasure;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.Locale;

public class GaugeView extends View {
    private static final float START = 135f;
    private static final float SWEEP = 270f;
    private static final float MAX = 60f;

    private final Paint arcBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcFg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caption = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint peakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF arcRect = new RectF();

    private float cx;
    private float cy;
    private float radius;
    private float value;
    private float peak;
    private float baseline;
    private boolean ready = true;

    private SweepGradient sweepShader;
    private RadialGradient ambientShader;
    private RadialGradient discShader;

    public GaugeView(Context context) {
        super(context);
        init();
    }

    public GaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        arcBg.setStyle(Paint.Style.STROKE);
        arcBg.setStrokeCap(Paint.Cap.ROUND);
        arcBg.setStrokeWidth(dp(13));
        arcBg.setColor(0xFF16252B);

        arcFg.setStyle(Paint.Style.STROKE);
        arcFg.setStrokeCap(Paint.Cap.ROUND);
        arcFg.setStrokeWidth(dp(13));

        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);

        tick.setStyle(Paint.Style.STROKE);

        label.setStyle(Paint.Style.FILL);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(sp(9.5f));
        label.setColor(0xFF5E7A7C);

        needle.setStyle(Paint.Style.STROKE);
        needle.setStrokeCap(Paint.Cap.ROUND);
        needle.setStrokeWidth(dp(5));
        needle.setColor(0xFF35F0C0);

        disc.setStyle(Paint.Style.FILL);

        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        valuePaint.setTextSize(sp(45));
        valuePaint.setColor(0xFF35F0C0);

        caption.setTextAlign(Paint.Align.CENTER);
        caption.setTextSize(sp(9.5f));
        caption.setLetterSpacing(0.18f);
        caption.setColor(0xFF6C8B8D);

        unitPaint.setTextAlign(Paint.Align.CENTER);
        unitPaint.setTextSize(sp(12));
        unitPaint.setColor(0xFF9DBDBD);

        small.setTextAlign(Paint.Align.CENTER);
        small.setTextSize(sp(10));
        small.setColor(0xFF5E7C7E);

        peakPaint.setStyle(Paint.Style.FILL);
        peakPaint.setColor(0xFFFFC24B);
    }

    public void setValues(float signal, float peakValue, float total, float base) {
        value = Math.max(0f, Math.min(MAX, signal));
        peak = Math.max(0f, Math.min(MAX, peakValue));
        baseline = base;
        invalidate();
    }

    public void setPeak(float peakValue) {
        peak = Math.max(0f, Math.min(MAX, peakValue));
        invalidate();
    }

    public void setBaseline(float base) {
        baseline = base;
        invalidate();
    }

    public void setReady(boolean isReady) {
        ready = isReady;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w / 2f;
        cy = h / 2f;
        radius = Math.min(w * 0.355f, h * 0.395f);
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        sweepShader = new SweepGradient(cx, cy,
                new int[]{0xFF2ED9B0, 0xFF7EEB6A, 0xFFFFC24B, 0xFFFF5A5F},
                new float[]{0f, 0.32f, 0.56f, 0.72f});
        Matrix matrix = new Matrix();
        matrix.setRotate(START, cx, cy);
        sweepShader.setLocalMatrix(matrix);

        ambientShader = new RadialGradient(cx, cy, radius * 1.3f,
                new int[]{0x2435F0C0, 0x0A35F0C0, 0x0035F0C0},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP);

        discShader = new RadialGradient(cx, cy, radius * 0.56f,
                new int[]{0xFF17282D, 0xFF0A1116},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (radius <= 0f) return;

        glow.setStyle(Paint.Style.FILL);
        glow.setShader(ambientShader);
        canvas.drawCircle(cx, cy, radius * 1.3f, glow);
        glow.setShader(null);
        glow.setStyle(Paint.Style.STROKE);

        canvas.drawArc(arcRect, START, SWEEP, false, arcBg);

        float p = Math.max(0f, Math.min(1f, value / MAX));
        int color = levelColor(value);
        if (p > 0.003f) {
            float sweep = SWEEP * p;
            glow.setStrokeWidth(dp(28));
            glow.setColor(withAlpha(color, 20));
            canvas.drawArc(arcRect, START, sweep, false, glow);
            glow.setStrokeWidth(dp(19));
            glow.setColor(withAlpha(color, 46));
            canvas.drawArc(arcRect, START, sweep, false, glow);

            arcFg.setShader(sweepShader);
            canvas.drawArc(arcRect, START, sweep, false, arcFg);
            arcFg.setShader(null);
        }

        drawTicks(canvas);
        drawPeakMarker(canvas);
        drawNeedle(canvas, p, color);

        disc.setShader(discShader);
        canvas.drawCircle(cx, cy, radius * 0.56f, disc);
        disc.setShader(null);
        disc.setStyle(Paint.Style.STROKE);
        disc.setStrokeWidth(dp(1.5f));
        disc.setColor(0xFF22343A);
        canvas.drawCircle(cx, cy, radius * 0.56f, disc);
        disc.setStyle(Paint.Style.FILL);

        canvas.drawText("ОТКЛОНЕНИЕ", cx, cy - sp(37), caption);

        String main = ready ? fmt(value) : "—";
        valuePaint.setColor(ready ? color : 0xFF5A6E70);
        canvas.drawText(main, cx, cy + sp(13), valuePaint);

        canvas.drawText(ready ? "мкТл" : "нет данных", cx, cy + sp(37), unitPaint);

        if (ready && baseline > 0.5f) {
            canvas.drawText("фон " + fmt(baseline) + " мкТл", cx, cy + sp(58), small);
        }
    }

    private void drawTicks(Canvas canvas) {
        for (int i = 0; i <= 30; i++) {
            float angle = START + SWEEP * i / 30f;
            double rad = Math.toRadians(angle);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            boolean major = i % 5 == 0;
            float inner = radius + dp(7);
            float outer = radius + (major ? dp(15) : dp(11));
            tick.setStrokeWidth(major ? dp(1.6f) : dp(1f));
            tick.setColor(major ? 0xFF56737A : 0xFF2C4045);
            canvas.drawLine(cx + cos * inner, cy + sin * inner,
                    cx + cos * outer, cy + sin * outer, tick);
        }
        for (int i = 0; i <= 30; i += 5) {
            float angle = START + SWEEP * i / 30f;
            double rad = Math.toRadians(angle);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float r = radius + dp(29);
            String text = String.valueOf((int) (MAX * i / 30f));
            canvas.drawText(text, cx + cos * r, cy + sin * r + sp(3), label);
        }
    }

    private void drawPeakMarker(Canvas canvas) {
        if (peak <= 0.5f) return;
        float angle = START + SWEEP * Math.min(1f, peak / MAX);
        double rad = Math.toRadians(angle);
        float r = radius + dp(23);
        float x = cx + (float) Math.cos(rad) * r;
        float y = cy + (float) Math.sin(rad) * r;
        peakPaint.setColor(0xFFFFC24B);
        canvas.drawCircle(x, y, dp(3.6f), peakPaint);
        peakPaint.setColor(0xFF1A2428);
        canvas.drawCircle(x, y, dp(1.5f), peakPaint);
    }

    private void drawNeedle(Canvas canvas, float p, int color) {
        float angle = START + SWEEP * p;
        double rad = Math.toRadians(angle);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float inner = radius * 0.60f;
        float outer = radius * 0.93f;

        needle.setColor(withAlpha(color, 52));
        needle.setStrokeWidth(dp(14));
        canvas.drawLine(cx + cos * inner, cy + sin * inner,
                cx + cos * outer, cy + sin * outer, needle);

        needle.setColor(color);
        needle.setStrokeWidth(dp(5));
        canvas.drawLine(cx + cos * inner, cy + sin * inner,
                cx + cos * outer, cy + sin * outer, needle);

        needle.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx + cos * outer, cy + sin * outer, dp(3.4f), needle);
        needle.setStyle(Paint.Style.STROKE);
    }

    private int levelColor(float v) {
        if (!ready) return 0xFF5A6E70;
        if (v < 3f) return 0xFF35F0C0;
        if (v < 9f) return 0xFF7EEB6A;
        if (v < 18f) return 0xFFFFC24B;
        return 0xFFFF5A5F;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static String fmt(float v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                getResources().getDisplayMetrics());
    }
}
