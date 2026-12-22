package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** График: как громкость растёт от начала тихой фазы до подъёма. */
class CurveView extends View {
    Alarm a; long wake; float mark = -1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean small;

    CurveView(Context c, Alarm a, long wake, boolean small) { super(c); this.a = a; this.wake = wake; this.small = small; }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, w = getWidth(), top = 6 * d, bot = getHeight() - (small ? 2 * d : 24 * d);
        // справа оставляем место, где громкость уже полная
        float end = w * 0.86f;
        Path line = new Path();
        for (int i = 0; i <= 60; i++) {
            float q = i / 60f, lvl = 1 - Alarm.db(q, a.curve, a.startDb) / -60f;
            if (a.rampMin == 0) lvl = i == 60 ? 1 : 0;
            float x = q * end, y = bot - lvl * (bot - top);
            if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
        }
        line.lineTo(w, top);
        Path fill = new Path(line); fill.lineTo(w, bot); fill.lineTo(0, bot); fill.close();
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, w, 0, new int[]{0x223E4A86, 0x55A0527A, 0x99FFB27A}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(fill, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((small ? 1.8f : 2.6f) * d); p.setStrokeCap(Paint.Cap.ROUND);
        p.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xFF6F7DC4, 0xFFD07F9A, 0xFFFFC593}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(line, p); p.setShader(null);
        if (mark >= 0) { p.setColor(Ui.TEXT); p.setStrokeWidth(1.5f * d); c.drawLine(mark * end, top, mark * end, bot, p); }
        if (small) return;
        p.setStyle(Paint.Style.FILL); p.setColor(Ui.DIM); p.setTextSize(12.5f * getResources().getDisplayMetrics().scaledDensity);
        float ty = getHeight() - 5 * d;
        c.drawText(Scheduler.hm(wake - a.rampMin * 60_000L) + " тишина", 0, ty, p);
        p.setTextAlign(Paint.Align.RIGHT); p.setColor(Ui.ACC); c.drawText(Scheduler.hm(wake) + " подъём", w, ty, p); p.setTextAlign(Paint.Align.LEFT);
    }
}
