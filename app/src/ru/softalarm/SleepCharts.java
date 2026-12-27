package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

/** Графики сна: фазы, пульс, две недели. По касанию показывают точное значение. */
class SleepCharts {
    static final int[] COL = {0xFFEFA298, 0xFFF6DF7E, 0xFF7CC4B2, 0xFF4A8FB0, 0xFF5B8F8A};

    interface Say { void text(String s); }

    private abstract static class Base extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final float d, sp; float at = -1; final Say say;
        Base(Context c, Say say) { super(c); this.say = say; d = getResources().getDisplayMetrics().density; sp = getResources().getDisplayMetrics().scaledDensity; }
        abstract void pick(float x);
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
            getParent().requestDisallowInterceptTouchEvent(e.getActionMasked() == MotionEvent.ACTION_MOVE); at = Math.max(0, Math.min(getWidth(), e.getX())); pick(at); invalidate(); return true;
        }
        void label(Canvas c, String s, float x, float y, Paint.Align a, int col) { p.setStyle(Paint.Style.FILL); p.setColor(col); p.setTextSize(13 * sp); p.setTextAlign(a); p.setTypeface(Ui.font(getContext(), false)); c.drawText(s, x, y, p); }
        void cursor(Canvas c, float h) { if (at < 0) return; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0xCCF2EFE0); c.drawLine(at, 0, at, h, p); }
    }

    /** Гипнограмма: четыре строки, фаза видна по высоте, а не только по цвету. */
    static class Stages extends Base {
        final Health.Night n;
        Stages(Context c, Health.Night n, Say s) { super(c, s); this.n = n; StringBuilder b = new StringBuilder("Фазы сна. "); for (int i = 0; i < 4; i++) b.append(Health.NAMES[i]).append(" ").append(n.sum(i) / 60000).append(" минут. "); setContentDescription(b); }
        @Override void pick(float x) { long t = n.from + (long) ((n.to - n.from) * x / getWidth()); for (long[] s : n.stages) if (t >= s[0] && t < s[1] && s[2] < 4) { say.text(Health.NAMES[(int) s[2]] + ", " + Scheduler.hm(s[0]) + "–" + Scheduler.hm(s[1])); return; } say.text(Scheduler.hm(t)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight() - 20 * d, row = h / 4, len = n.to - n.from; float px = -1, py = 0;
            for (int i = 0; i < 4; i++) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Ui.LINE); c.drawLine(0, row * (i + 1) - 1, w, row * (i + 1) - 1, p); }
            for (long[] s : n.stages) {
                if (s[2] > 3) continue; float x0 = (s[0] - n.from) / len * w, x1 = (s[1] - n.from) / len * w, y = row * s[2] + row * .2f;
                if (px >= 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x66A3BDB5); c.drawLine(x0, Math.min(py, y) + row * .3f, x0, Math.max(py, y) + row * .3f, p); }
                p.setStyle(Paint.Style.FILL); p.setColor(COL[(int) s[2]]); c.drawRoundRect(x0 + d * .5f, y, Math.max(x1 - d * .5f, x0 + 2 * d), y + row * .6f, 2 * d, 2 * d, p); px = x1; py = y;
            }
            label(c, Scheduler.hm(n.from), 0, getHeight() - 4 * d, Paint.Align.LEFT, Ui.DIM); label(c, Scheduler.hm(n.to), w, getHeight() - 4 * d, Paint.Align.RIGHT, Ui.DIM); cursor(c, h);
        }
    }

    /** Линия значений во времени: {время, значение}. */
    static class Line extends Base {
        final List<long[]> v; final String unit; long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE; final int color;
        Line(Context c, List<long[]> v, String unit, int color, Say s) { super(c, s); this.v = v; this.unit = unit; this.color = color; for (long[] x : v) { lo = Math.min(lo, x[1]); hi = Math.max(hi, x[1]); } if (hi - lo < 4) hi = lo + 4; setContentDescription("График, от " + lo + " до " + hi + " " + unit); }
        private long t(float x) { long a = v.get(0)[0], b = v.get(v.size() - 1)[0]; return a + (long) ((b - a) * x / getWidth()); }
        @Override void pick(float x) { long t = t(x); long[] best = v.get(0); for (long[] q : v) if (Math.abs(q[0] - t) < Math.abs(best[0] - t)) best = q; say.text(Scheduler.hm(best[0]) + ", " + best[1] + " " + unit); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), top = 16 * d, h = getHeight() - 22 * d; long a = v.get(0)[0], b = Math.max(a + 1, v.get(v.size() - 1)[0]); Path q = new Path(); long last = 0; int step = Math.max(1, v.size() / 260);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Ui.LINE); c.drawLine(0, top, w, top, p); c.drawLine(0, h, w, h, p);
            for (int i = 0; i < v.size(); i += step) { long s = 0; int k = 0; for (int j = i; j < Math.min(v.size(), i + step); j++) { s += v.get(j)[1]; k++; } float x = (v.get(i)[0] - a) / (float) (b - a) * w, y = h - (s / (float) k - lo) / (hi - lo) * (h - top); if (i == 0 || v.get(i)[0] - last > 20 * 60_000L) q.moveTo(x, y); else q.lineTo(x, y); last = v.get(Math.min(v.size(), i + step) - 1)[0]; }
            p.setStrokeWidth(2 * d); p.setColor(color); p.setStrokeJoin(Paint.Join.ROUND); c.drawPath(q, p);
            label(c, hi + " " + unit, w, top - 4 * d, Paint.Align.RIGHT, Ui.DIM); label(c, String.valueOf(lo), w, h - 4 * d, Paint.Align.RIGHT, Ui.DIM); label(c, Scheduler.hm(a), 0, getHeight() - 4 * d, Paint.Align.LEFT, Ui.DIM); label(c, Scheduler.hm(b), w, getHeight() - 4 * d, Paint.Align.RIGHT, Ui.DIM); cursor(c, h);
        }
    }

    /** Длительность сна по ночам и линия цели. */
    static class Week extends Base {
        final List<Health.Night> v; final int goal, sel; final Ui.Pick pick;
        Week(Context c, List<Health.Night> v, int goal, int sel, Ui.Pick pick) { super(c, null); this.v = v; this.goal = goal; this.sel = sel; this.pick = pick; setContentDescription("Длительность сна по ночам"); }
        @Override void pick(float x) { }
        @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_UP) pick.at(Math.min(v.size() - 1, (int) (e.getX() / getWidth() * v.size()))); return true; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight() - 20 * d, slot = w / v.size(), max = goal * 1.15f; for (Health.Night n : v) max = Math.max(max, n.asleep() / 60000f); java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d", java.util.Locale.ROOT);
            for (int i = 0; i < v.size(); i++) { float bw = Math.min(22 * d, slot * .62f), x = slot * i + slot / 2, y = h - v.get(i).asleep() / 60000f / max * (h - 14 * d); p.setStyle(Paint.Style.FILL); p.setColor(i == sel ? Ui.ACC : 0xFF4F827E); c.save(); c.clipRect(0, 0, w, h); c.drawRoundRect(x - bw / 2, y, x + bw / 2, h + 6 * d, 4 * d, 4 * d, p); c.restore(); if (v.size() < 9 || i % 2 == (v.size() - 1) % 2) label(c, f.format(new java.util.Date(v.get(i).to)), x, getHeight() - 4 * d, Paint.Align.CENTER, i == sel ? Ui.TEXT : Ui.DIM); }
            float gy = h - goal / max * (h - 14 * d); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0xCCF2EFE0); c.drawLine(0, gy, w, gy, p); label(c, "цель", 0, gy - 4 * d, Paint.Align.LEFT, Ui.TEXT);
        }
    }
}
