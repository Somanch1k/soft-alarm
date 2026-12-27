package ru.softalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Крупная строка узким шрифтом: занимает всю ширину, но не выше заданного предела. Без пустот сверху и снизу. */
class Big extends View {
    private static final float CAP = .655f; // высота прописных букв и цифр в долях кегля
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final String s; private final float max;

    Big(Context c, String s, float maxDp, int color) {
        super(c); this.s = s; max = Ui.dp(c, maxDp) / CAP; p.setTypeface(Ui.num(c)); p.setColor(color); setContentDescription(s);
    }

    /** Кегль, при котором строка помещается в ширину w. */
    static float fit(Paint p, String s, float w, float max) { p.setTextSize(100); return Math.min(max, 100 * w / Math.max(1, p.measureText(s))); }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws); p.setTextSize(fit(p, s, w, max)); setMeasuredDimension(w, Math.round(p.getTextSize() * (CAP + .03f)));
    }

    @Override protected void onDraw(Canvas c) { c.drawText(s, -p.getTextSize() * .02f, getHeight() - p.getTextSize() * .015f, p); }
}
