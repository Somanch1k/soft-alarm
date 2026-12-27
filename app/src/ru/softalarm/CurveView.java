package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Клин громкости. В нотах знак «<» значит «играть всё громче». Здесь его край повторяет настоящую кривую будильника:
 * чем выше клин в этом месте, тем громче звук в эту минуту.
 */
class CurveView extends View {
    Alarm a; long from, wake; float mark = -1; // mark: какая доля тихой фазы уже прошла
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float pad;

    /** pad: отступ подписей слева и справа в dp, сам клин доходит до правого края. */
    CurveView(Context c, Alarm a, long wake, float pad) { super(c); this.a = a; this.wake = wake; this.pad = Ui.dp(c, pad); }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, w = getWidth(), bot = getHeight() - 30 * d, mid = bot / 2, end = pad + (w - pad) * .8f, thin = .8f * d;
        Path q = new Path(); float[] y = new float[61];
        for (int i = 0; i <= 60; i++) {
            float lvl = 1 - Alarm.db(i / 60f, a.curve, a.startDb) / -60f;
            y[i] = a.rampMin == 0 ? thin : Math.max(thin, (float) Math.pow(lvl, 1.6) * mid);
        }
        q.moveTo(pad, mid - y[0]);
        for (int i = 1; i <= 60; i++) q.lineTo(pad + (end - pad) * i / 60, mid - y[i]);
        q.lineTo(end, 0); q.lineTo(w, 0); q.lineTo(w, bot); q.lineTo(end, bot);
        for (int i = 60; i >= 0; i--) q.lineTo(pad + (end - pad) * i / 60, mid + y[i]);
        q.close(); p.setColor(Ui.ACC); c.drawPath(q, p);
        if (mark >= 0) { float x = pad + (end - pad) * Math.min(1, mark); p.setColor(Ui.PINK); c.drawRect(x - 1.5f * d, 0, x + 1.5f * d, bot, p); }
        if (wake == 0) return;
        p.setTypeface(Ui.font(getContext(), false)); p.setTextSize(14 * getResources().getDisplayMetrics().scaledDensity); float ty = getHeight() - 7 * d;
        p.setColor(Ui.DIM); if (a.rampMin > 0) c.drawText(Scheduler.hm(from > 0 ? from : wake - a.rampMin * 60_000L) + " едва слышно", pad, ty, p);
        p.setColor(Ui.TEXT); p.setTextAlign(Paint.Align.RIGHT); c.drawText(Scheduler.hm(wake) + " подъём", w - pad, ty, p); p.setTextAlign(Paint.Align.LEFT);
    }
}
