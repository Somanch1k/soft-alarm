package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

/** Рассвет: тот же клин, что на главном экране, раскрывается из точки у края, пока не зальёт светом весь экран. Цифры на границе меняют цвет. */
class DawnView extends View {
    private static final float[] AT = {0, .3f, .55f, .8f, 1};
    private static final int[] LIGHT = {0xFF3A1512, 0xFF8E3527, 0xFFE8806A, 0xFFF6DF7E, 0xFFFFF6D2};
    private static final int NIGHT = 0xFF081A1A;
    private float p; private String time = "", say = ""; private int top;
    boolean compact; // во время задания время уменьшается, чтобы не мешать панели
    private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG), small = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    DawnView(Context c) {
        super(c); big.setTypeface(Ui.num(c)); small.setTypeface(Ui.font(c, true)); small.setTextSize(21 * getResources().getDisplayMetrics().scaledDensity);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void set(float v, String time, String say) { p = v; this.time = time; this.say = say; setContentDescription(time + ". " + say); invalidate(); }

    /** Высота строки состояния, чтобы время не попало под неё. */
    void top(int px) { if (top != px) { top = px; invalidate(); } }

    static int mix(int a, int b, float t) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; r = r << 8 | Math.round(x + (y - x) * t); }
        return r;
    }

    private static int at(float p) {
        for (int i = 1; i < AT.length; i++) if (p <= AT[i]) return mix(LIGHT[i - 1], LIGHT[i], (p - AT[i - 1]) / (AT[i] - AT[i - 1]));
        return LIGHT[LIGHT.length - 1];
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density, pad = 24 * d;
        big.setTextSize(Big.fit(big, time.isEmpty() ? "00:00" : time, w - 2 * pad, compact ? h * .1f : h * .28f)); float cap = big.getTextSize() * .655f, base = top + (compact ? 20 : 48) * d + cap, mid = base - cap / 2;
        // угол раскрытия от едва заметной щели до полной плоскости
        double ang = Math.toRadians(.4 + 89.6 * Math.pow(p, .85)); float r = (w + h) * 2, x = (float) Math.cos(ang) * r, y = (float) Math.sin(ang) * r; Path k = new Path();
        k.moveTo(0, mid - d); k.lineTo(x, mid - y); k.lineTo(r, mid - y); k.lineTo(r, mid + y); k.lineTo(x, mid + y); k.lineTo(0, mid + d); k.close();
        c.drawColor(NIGHT); q.setColor(at(p)); c.drawPath(k, q);
        c.save(); c.clipOutPath(k); text(c, pad, base, Ui.TEXT, w); c.restore();
        c.save(); c.clipPath(k); text(c, pad, base, p < .42f ? Ui.TEXT : Ui.ON_ACC, w); c.restore();
    }

    private void text(Canvas c, float x, float base, int color, float w) {
        big.setColor(color); small.setColor(color); c.drawText(time, x - big.getTextSize() * .02f, base, big);
        if (compact) return;
        StaticLayout l = StaticLayout.Builder.obtain(say, 0, say.length(), small, (int) (w - 2 * x)).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0, 1.15f).build();
        c.save(); c.translate(x, base + 24 * getResources().getDisplayMetrics().density); l.draw(c); c.restore();
    }
}
