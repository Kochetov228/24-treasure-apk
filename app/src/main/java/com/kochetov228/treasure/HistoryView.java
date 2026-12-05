package com.kochetov228.treasure;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.Arrays;

public class HistoryView extends View {
    private static final int SLOTS = 64;

    private final float[] data = new float[SLOTS];
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int head;
    private int count;
    private float scale = 20f;

    public HistoryView(Context context) {
        super(context);
        init();
    }

    public HistoryView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        guide.setColor(0x12FFFFFF);
        guide.setStrokeWidth(dp(1));
    }

    public void push(float value) {
        data[head] = Math.max(0f, value);
        head = (head + 1) % SLOTS;
        if (count < SLOTS) count++;

        float max = 0f;
        for (float v : data) {
            if (v > max) max = v;
        }
        float target = Math.max(18f, max * 1.15f);
        scale += (target - scale) * 0.12f;
        invalidate();
    }

    public void reset() {
        Arrays.fill(data, 0f);
        head = 0;
        count = 0;
        scale = 20f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        for (int k = 1; k <= 2; k++) {
            float y = dp(3) + (h - dp(6)) * k / 3f;
            canvas.drawLine(0, y, w, y, guide);
        }

        float pad = dp(2);
        float gap = dp(1.5f);
        float barWidth = (w - pad * 2 - gap * (SLOTS - 1)) / SLOTS;
        if (barWidth < dp(1)) barWidth = dp(1);
        float baseY = h - dp(2);
        float maxHeight = h - dp(4);

        for (int i = 0; i < SLOTS; i++) {
            float value = 0f;
            if (i < count) {
                int index = (head - count + i + SLOTS) % SLOTS;
                value = data[index];
            }
            float bh = Math.min(maxHeight, value / scale * maxHeight);
            float x = pad + i * (barWidth + gap);
            float alphaFactor = 0.32f + 0.68f * i / (float) (SLOTS - 1);
            bar.setColor(withAlpha(colorFor(value), (int) (255 * alphaFactor)));
            rect.set(x, baseY - bh, x + barWidth, baseY);
            canvas.drawRoundRect(rect, dp(1.6f), dp(1.6f), bar);
        }
    }

    private int colorFor(float v) {
        if (v < 3f) return 0xFF35F0C0;
        if (v < 9f) return 0xFF7EEB6A;
        if (v < 18f) return 0xFFFFC24B;
        return 0xFFFF5A5F;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
