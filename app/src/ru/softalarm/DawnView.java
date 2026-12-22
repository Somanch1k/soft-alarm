package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Небо: ночь, красная заря, рассвет, светлое утро. */
class DawnView extends View {
    private static final float[] AT = {0, .3f, .55f, .8f, 1};
    private static final int[] TOP = {0xFF05060C, 0xFF160B1C, 0xFF4B2546, 0xFFE59A6A, 0xFFFFE3B8};
    private static final int[] LOW = {0xFF0D0810, 0xFF4A1512, 0xFFC25A3A, 0xFFFFC27D, 0xFFFFF6E2};
    private float p; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private final float[] st = new float[120];

    DawnView(Context c) { super(c); java.util.Random r = new java.util.Random(4); for (int i = 0; i < st.length; i++) st[i] = r.nextFloat(); }

    void set(float v) { p = v; invalidate(); }

    static int mix(int a, int b, float t) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; r = r << 8 | Math.round(x + (y - x) * t); }
        return r;
    }

    private static int at(int[] c, float p) {
        for (int i = 1; i < AT.length; i++) if (p <= AT[i]) return mix(c[i - 1], c[i], (p - AT[i - 1]) / (AT[i] - AT[i - 1]));
        return c[c.length - 1];
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        q.setShader(new LinearGradient(0, 0, 0, h, at(TOP, p), at(LOW, p), Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, q); q.setShader(null);
        float star = Math.max(0, 1 - p / .45f);
        for (int i = 0; i + 2 < st.length && star > 0; i += 3) { q.setColor(0xFFF3EEE6); q.setAlpha((int) (star * (50 + 120 * st[i + 2]))); c.drawCircle(st[i] * w, st[i + 1] * h * .6f, (.6f + st[i + 2]) * d, q); }
        q.setAlpha(255);
        if (p > .25f) {
            float u = (p - .25f) / .75f, cy = h * (1.02f - .42f * u), r = w * .2f, glow = r * (2.2f + 2 * u);
            int a = (int) (200 * Math.min(1, u * 1.6f));
            q.setShader(new RadialGradient(w / 2, cy, glow, new int[]{a << 24 | 0xFFE2AE, 0x00FFE2AE}, null, Shader.TileMode.CLAMP)); c.drawCircle(w / 2, cy, glow, q); q.setShader(null);
            q.setColor(mix(0xFFE0603A, 0xFFFFFBEF, u)); c.drawCircle(w / 2, cy, r, q);
        }
        SkyHeader.hills(c, q, w, h, h * .8f, new int[]{mix(at(LOW, p), 0xFF1A1020, .30f - .12f * p), mix(at(LOW, p), 0xFF1A1020, .55f - .3f * p), mix(at(LOW, p), 0xFF120A16, .78f - .4f * p)}, 22 * d);
    }
}
