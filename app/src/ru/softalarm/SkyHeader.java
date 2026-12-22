package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Ночной пейзаж главного экрана: дуга от «сейчас» до подъёма, тёплая часть дуги показывает тихую фазу. */
class SkyHeader extends View {
    long now, ramp, wake; // wake = 0: будильника нет
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float[] st = new float[150]; private final long t0 = System.currentTimeMillis();

    SkyHeader(Context c) { super(c); java.util.Random r = new java.util.Random(11); for (int i = 0; i < st.length; i++) st[i] = r.nextFloat(); }

    static void hills(Canvas c, Paint p, float w, float h, float base, int[] col, float amp) {
        for (int k = 0; k < col.length; k++) {
            Path q = new Path(); float y0 = base + (h - base) * k / col.length * .75f; q.moveTo(0, h);
            for (int i = 0; i <= 48; i++) { float x = i / 48f; double y = Math.sin(x * (4.1 + k * 1.7) + k * 2.3) * .6 + Math.sin(x * (9.3 + k * 2.1) + k) * .28 + Math.sin(x * 21 + k * 4) * .08; q.lineTo(x * w, y0 - (float) y * amp * (1 - k * .18f)); }
            q.lineTo(w, h); q.close(); p.setStyle(Paint.Style.FILL); p.setColor(col[k]); c.drawPath(q, p);
        }
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density; p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{Ui.BG, 0xFF20244A, 0xFF56386B, 0xFFB9636B}, new float[]{0, .45f, .74f, 1}, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
        double tm = (System.currentTimeMillis() - t0) / 1000.0;
        for (int i = 0; i + 2 < st.length; i += 3) { double tw = .65 + .35 * Math.sin(tm * (.5 + st[i + 2]) + i); p.setColor(0xFFF6EFE2); p.setAlpha((int) (tw * (60 + 150 * st[i + 2]) * (1 - st[i + 1] * .7))); c.drawCircle(st[i] * w, st[i + 1] * h * .68f, (.5f + st[i + 2] * 1.1f) * d, p); }
        p.setAlpha(255);
        float cx = w / 2, base = h * .80f, rx = w * .40f, ry = h * .56f; RectF o = new RectF(cx - rx, base - ry, cx + rx, base + ry);
        if (wake > 0) {
            float warm = Math.max(.05f, Math.min(1, (wake - ramp) / (float) Math.max(1, wake - now))), sw = 180 * warm;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(2 * d); p.setColor(0x66F3EEE6); c.drawArc(o, 180, 180 - sw, false, p);
            p.setStrokeWidth(5 * d); p.setColor(Ui.ACC); c.drawArc(o, 360 - sw, sw, false, p); p.setStyle(Paint.Style.FILL);
            float sx = cx + rx; p.setShader(new RadialGradient(sx, base, 46 * d, new int[]{0xCCFFC58F, 0x00FFC58F}, null, Shader.TileMode.CLAMP)); c.drawCircle(sx, base, 46 * d, p); p.setShader(null);
            p.setColor(0xFFFFE0BC); c.drawCircle(sx, base, 11 * d, p);
            p.setColor(0xFFE9E6F5); c.drawCircle(cx - rx, base, 8 * d, p); p.setColor(0xFF453461); c.drawCircle(cx - rx + 4 * d, base - 2 * d, 7 * d, p);
        }
        hills(c, p, w, h, h * .84f, new int[]{0xFF35284F, 0xFF211E3A, Ui.BG}, 15 * d);
        postInvalidateDelayed(66);
    }
}
