package ru.softalarm;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Locale;

/** Колесо выбора часов или минут. */
class Wheel extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int n; private final String name; private final Ui.Pick pick; private final float d;
    private float pos, downY, lastY; private int val; private boolean moved; private VelocityTracker vt; private ValueAnimator an; private final Paint.Align side;

    Wheel(Context c, int count, int val, String name, Paint.Align side, Ui.Pick pick) {
        super(c); n = count; this.val = val; pos = val; this.name = name; this.pick = pick; this.side = side; d = getResources().getDisplayMetrics().density;
        p.setTypeface(Ui.num(c)); p.setTextAlign(side); setFocusable(true); say();
    }

    private void say() { setContentDescription(name + ": " + val); }
    private float row() { return getHeight() * .5f; }

    private void at(float x) {
        pos = x; int v = Math.floorMod(Math.round(x), n); invalidate();
        if (v != val) { val = v; say(); pick.at(v); }
    }

    private void go(float to, long ms) {
        if (an != null) an.cancel();
        an = ValueAnimator.ofFloat(pos, to); an.setDuration(ms); an.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)); an.addUpdateListener(x -> at((float) x.getAnimatedValue())); an.start();
    }

    @Override protected void onDraw(Canvas c) {
        float h = getHeight(), x = side == Paint.Align.RIGHT ? getWidth() : side == Paint.Align.LEFT ? 0 : getWidth() / 2f; int near = Math.round(pos);
        for (int i = near - 2; i <= near + 2; i++) {
            float off = i - pos, far = Math.min(1, Math.abs(off)), size = h * (.62f - .34f * far), y = h / 2 + Math.signum(off) * (float) Math.pow(Math.abs(off), .92) * row() * .76f;
            p.setTextSize(size); p.setColor(DawnView.mix(Ui.TEXT, 0xFF4E7370, far)); p.setAlpha((int) (255 * Math.max(0, Math.min(1, 2 - Math.abs(off)))));
            c.drawText(String.format(Locale.ROOT, "%02d", Math.floorMod(i, n)), x, y + size * .3275f, p);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) { if (an != null) an.cancel(); getParent().requestDisallowInterceptTouchEvent(true); vt = VelocityTracker.obtain(); downY = lastY = e.getY(); moved = false; }
        if (vt == null) return true;
        vt.addMovement(e);
        if (act == MotionEvent.ACTION_MOVE) { if (Math.abs(e.getY() - downY) > 8 * d) moved = true; if (moved) at(pos - (e.getY() - lastY) / (row() * .55f)); lastY = e.getY(); }
        else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            vt.computeCurrentVelocity(1000); float v = -vt.getYVelocity() / (row() * .55f); vt.recycle(); vt = null;
            if (!moved) go(Math.round(pos) + (act == MotionEvent.ACTION_CANCEL ? 0 : e.getY() < getHeight() * .3f ? -1 : e.getY() > getHeight() * .7f ? 1 : 0), 180);
            else { int to = Math.round(pos + v * .16f); go(to, (long) Math.min(900, 160 + 60 * Math.abs(to - pos))); }
        }
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) {
        super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.SeekBar"); i.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0, n - 1, val));
        i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override public boolean performAccessibilityAction(int act, Bundle b) {
        int s = act == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : act == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
        if (s != 0) { at(Math.round(pos) + s); return true; } return super.performAccessibilityAction(act, b);
    }

    @Override public boolean onKeyDown(int k, android.view.KeyEvent e) {
        int s = k == android.view.KeyEvent.KEYCODE_DPAD_UP ? -1 : k == android.view.KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (s != 0) { at(Math.round(pos) + s); return true; } return super.onKeyDown(k, e);
    }
}
