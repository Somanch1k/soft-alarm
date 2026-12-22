package ru.softalarm;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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
    static final int BG = 0xFF10131F, CARD = 0xFF1A1F31, LINE = 0xFF2B314A, TEXT = 0xFFF3EEE6, DIM = 0xFFA3A9C0,
        ACC = 0xFFFFB27A, ON_ACC = 0xFF2A1608;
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

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setLineSpacing(0, 1.15f); return t;
    }

    static TextView big(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color); t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setFontFeatureSettings("tnum"); t.setIncludeFontPadding(false); return t;
    }

    static TextView head(Context c, String s) {
        TextView t = text(c, s, 17, TEXT); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t;
    }

    static Drawable round(Context c, int fill, float r) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c, r)); return g;
    }

    static Drawable tap(Context c, int fill, float r) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(c, fill, r), round(c, 0xFFFFFFFF, r));
    }

    static LinearLayout card(Context c) {
        LinearLayout l = col(c); l.setBackground(round(c, CARD, 22)); int p = dp(c, 18); l.setPadding(p, p, p, p);
        l.setLayoutParams(lp(c, MATCH, WRAP, 0, 16, 0, 16, 12)); return l;
    }

    static TextView button(Context c, String s, boolean primary, View.OnClickListener k) {
        TextView t = text(c, s, 16, primary ? ON_ACC : TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 52)); t.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        t.setBackground(tap(c, primary ? ACC : LINE, 26)); t.setOnClickListener(k); role(t); return t;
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
        r.setBackground(round(c, BG, 16)); int p = dp(c, 4); r.setPadding(p, p, p, p);
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = text(c, names[i], 13.5f, DIM);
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
            t.setSelected(on); t.setTextColor(on ? ON_ACC : DIM); t.setBackground(tap(r.getContext(), on ? ACC : 0, 13));
        }
    }

    static Switch sw(Context c, boolean on, String label, Flag f) {
        Switch s = new Switch(c);
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{ACC, 0xFF8990AB}));
        s.setTrackTintList(new ColorStateList(st, new int[]{0xFFFFB27A, 0xFF596080}));
        s.setChecked(on); s.setContentDescription(label); s.setMinHeight(dp(c, 48)); s.setMinWidth(dp(c, 48));
        s.setOnCheckedChangeListener((b, x) -> f.set(x));
        return s;
    }

    static View toggle(Context c, String title, String sub, boolean on, Flag f) {
        LinearLayout r = row(c); r.setPadding(0, dp(c, 6), 0, dp(c, 6));
        LinearLayout t = col(c); t.addView(text(c, title, 16, TEXT));
        if (sub != null) t.addView(text(c, sub, 13, DIM));
        r.addView(t, lp(c, 0, WRAP, 1, 0, 0, 12, 0));
        Switch s = sw(c, on, title, f); r.addView(s);
        r.setOnClickListener(v -> s.toggle());
        return r;
    }

    static View slider(Context c, String title, int min, int max, int step, int val, java.util.function.IntFunction<String> show, Pick pick) {
        LinearLayout l = col(c), r = row(c);
        r.addView(text(c, title, 16, TEXT), new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView v = text(c, show.apply(val), 16, ACC); r.addView(v); l.addView(r);
        SeekBar s = new SeekBar(c); s.setMax((max - min) / step); s.setProgress((val - min) / step); s.setContentDescription(title);
        s.setPadding(dp(c, 10), dp(c, 12), dp(c, 10), dp(c, 12));
        s.setProgressTintList(ColorStateList.valueOf(ACC)); s.setThumbTintList(ColorStateList.valueOf(ACC));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF7A82A3));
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
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
    }
}
