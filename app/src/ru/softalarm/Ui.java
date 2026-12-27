package ru.softalarm;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Цвета и мелкие кирпичики интерфейса. */
class Ui {
    static final int BG = 0xFF0C302C, CARD = 0xFF16403B, LINE = 0xFF28554F, SEL = 0xFF356A62, TEXT = 0xFFF2EFE0, DIM = 0xFFA3BDB5,
        ACC = 0xFFF6DF7E, ON_ACC = 0xFF14302F, PINK = 0xFFEFA298;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    interface Pick { void at(int i); }
    interface Flag { void set(boolean b); }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static Typeface num(Context c) { return c.getResources().getFont(R.font.num); }
    static Typeface font(Context c, boolean bold) { return c.getResources().getFont(bold ? R.font.text_bold : R.font.text); }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(font(c, false)); t.setLineSpacing(0, 1.12f); return t;
    }

    static TextView bold(Context c, String s, float sp, int color) { TextView t = text(c, s, sp, color); t.setTypeface(font(c, true)); return t; }

    /** Узкий крупный шрифт: цифры и заголовки. */
    static TextView big(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color); t.setTypeface(num(c)); t.setIncludeFontPadding(false); t.setLineSpacing(0, 1); return t;
    }

    static TextView head(Context c, String s) { TextView t = big(c, s, 30, TEXT); if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }

    static Drawable round(Context c, int fill, float r) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c, r)); return g;
    }

    static Drawable tap(Context c, int fill, float r) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(c, fill, r), round(c, 0xFFFFFFFF, r));
    }

    /** Раздел экрана: без рамки, отделён воздухом. */
    static LinearLayout part(Context c) {
        LinearLayout l = col(c); int p = dp(c, 20); l.setPadding(p, dp(c, 20), p, dp(c, 20)); l.setClipToPadding(false);
        l.setLayoutParams(new LinearLayout.LayoutParams(MATCH, WRAP)); return l;
    }

    /** Плашка для заданий поверх рассвета. */
    static LinearLayout panel(Context c) { LinearLayout l = part(c); l.setBackground(round(c, BG, 20)); return l; }

    static View line(Context c) { View v = new View(c); v.setBackgroundColor(LINE); v.setLayoutParams(lp(c, MATCH, dp(c, 1), 0, 20, 0, 20, 0)); return v; }

    static TextView button(Context c, String s, boolean primary, View.OnClickListener k) {
        TextView t = bold(c, s, 17, primary ? ON_ACC : TEXT);
        t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 52)); t.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        t.setBackground(tap(c, primary ? ACC : CARD, 14)); t.setOnClickListener(k); role(t); return t;
    }

    /** Чтобы TalkBack называл элемент кнопкой. */
    static void role(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); i.setSelected(h.isSelected());
            }
        });
    }

    static ImageView icon(Context c, int res, int color, String label, View.OnClickListener k) {
        ImageView v = new ImageView(c); v.setImageResource(res); v.setColorFilter(color); v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(label); v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        if (k != null) { v.setOnClickListener(k); v.setBackground(tap(c, 0, 24)); role(v); }
        return v;
    }

    /** Ряд вариантов, из которых выбран один. */
    static LinearLayout chips(Context c, String[] names, int sel, Pick pick) {
        LinearLayout r = row(c);
        r.setBackground(round(c, CARD, 14)); int p = dp(c, 4); r.setPadding(p, p, p, p);
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = text(c, names[i], 15, DIM);
            t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 44)); t.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4)); role(t);
            t.setOnClickListener(v -> { paint(r, n); pick.at(n); });
            r.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1));
        }
        paint(r, sel);
        return r;
    }

    private static void paint(LinearLayout r, int sel) {
        for (int i = 0; i < r.getChildCount(); i++) {
            TextView t = (TextView) r.getChildAt(i); boolean on = i == sel;
            t.setSelected(on); t.setTextColor(on ? TEXT : DIM); t.setTypeface(font(r.getContext(), on)); t.setBackground(tap(r.getContext(), on ? SEL : 0, 10));
        }
    }

    static Switch sw(Context c, boolean on, String label, Flag f) {
        Switch s = new Switch(c);
        s.setThumbDrawable(states(c, knob(c, BG, TEXT), knob(c, DIM, LINE))); s.setTrackDrawable(states(c, track(c, TEXT), track(c, LINE)));
        s.setThumbTintList(null); s.setTrackTintList(null); s.setSwitchMinWidth(dp(c, 56)); s.setBackground(null);
        s.setChecked(on); s.setContentDescription(label); s.setMinHeight(dp(c, 48)); s.setMinWidth(dp(c, 48));
        s.setOnCheckedChangeListener((b, x) -> f.set(x));
        return s;
    }

    private static Drawable states(Context c, Drawable on, Drawable off) {
        StateListDrawable d = new StateListDrawable(); d.addState(new int[]{android.R.attr.state_checked}, on); d.addState(new int[0], off); return d;
    }
    private static Drawable knob(Context c, int col, int edge) { GradientDrawable g = (GradientDrawable) round(c, col, 14); g.setSize(dp(c, 28), dp(c, 28)); g.setStroke(dp(c, 5), edge); return g; }
    private static Drawable track(Context c, int col) { GradientDrawable g = (GradientDrawable) round(c, col, 14); g.setSize(dp(c, 48), dp(c, 28)); return g; }

    static View toggle(Context c, String title, String sub, boolean on, Flag f) {
        LinearLayout r = row(c); r.setPadding(0, dp(c, 8), 0, dp(c, 8));
        LinearLayout t = col(c); t.addView(text(c, title, 17, TEXT));
        if (sub != null) t.addView(text(c, sub, 15, DIM));
        r.addView(t, lp(c, 0, WRAP, 1, 0, 0, 12, 0));
        Switch s = sw(c, on, title, f); r.addView(s);
        r.setOnClickListener(v -> s.toggle());
        return r;
    }

    static View slider(Context c, String title, int min, int max, int step, int val, java.util.function.IntFunction<String> show, Pick pick) {
        LinearLayout l = col(c), r = row(c);
        r.addView(text(c, title, 17, TEXT), new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView v = bold(c, show.apply(val), 17, TEXT); r.addView(v); l.addView(r);
        SeekBar s = new SeekBar(c); s.setMax((max - min) / step); s.setProgress((val - min) / step); s.setContentDescription(title);
        s.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
        GradientDrawable th = (GradientDrawable) round(c, TEXT, 4); th.setSize(dp(c, 8), dp(c, 28));
        LayerDrawable bar = new LayerDrawable(new Drawable[]{round(c, SEL, 2), new ClipDrawable(round(c, TEXT, 2), Gravity.START, ClipDrawable.HORIZONTAL)});
        bar.setId(0, android.R.id.background); bar.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) { bar.setLayerHeight(i, dp(c, 4)); bar.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL); }
        s.setProgressDrawable(bar); s.setThumb(th); s.setThumbOffset(dp(c, 4)); s.setSplitTrack(false); s.setMinimumHeight(dp(c, 48));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean u) { int x = min + p * step; v.setText(show.apply(x)); pick.at(x); }
            @Override public void onStartTrackingTouch(SeekBar b) { b.getParent().requestDisallowInterceptTouchEvent(true); }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        l.addView(s, new LinearLayout.LayoutParams(MATCH, WRAP));
        return l;
    }

    /** Отступы под строку состояния и кнопки навигации (Android 15 рисует приложение на весь экран). */
    static void insets(Activity a, View root) {
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 29) a.getWindow().setNavigationBarContrastEnforced(false);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
    }
}
