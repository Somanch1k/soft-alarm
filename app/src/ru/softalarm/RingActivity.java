package ru.softalarm;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Экран звонка поверх блокировки: рассвет, кнопки, задания и «доброе утро». */
public class RingActivity extends Activity implements SensorEventListener {
    static volatile boolean visible;
    private static final int MAIN = 0, TASK = 1, MORNING = 2, NIGHT = 0xFF2B1715, GLOW = 0xFFD9A79B, CORAL = 0xFFE8806A, BAD = Ui.PINK; // приглушённая кнопка, чтобы не светить в глаза

    private final Handler h = new Handler(Looper.getMainLooper());
    private DawnView sky; private LinearLayout panel; private String say = "";  private int mode = MAIN; private String shape = "";
    private Alarm a; private int step; private float shake; private long lastShake; private TextView shakeText; private boolean sensing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout f = new FrameLayout(this); sky = new DawnView(this); f.addView(sky);
        FrameLayout hold = new FrameLayout(this); Ui.insets(this, hold); f.addView(hold);
        hold.addOnLayoutChangeListener((v, l, t, r, b2, a1, a2, a3, a4) -> sky.top(v.getPaddingTop()));
        panel = Ui.col(this); FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM); int m = Ui.dp(this, 20); at.setMargins(m, 0, m, m); hold.addView(panel, at);
        setContentView(f);
    }

    @Override protected void onStart() { super.onStart(); visible = true; h.post(tick); }
    @Override protected void onStop() { super.onStop(); visible = false; h.removeCallbacks(tick); sense(false); if (mode == MORNING) finish(); }

    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); h.postDelayed(this, 500); } };

    private void refresh() {
        long now = System.currentTimeMillis();
        if (mode == MORNING) { paint(1, say); return; }
        JSONObject s = Store.obj(this, "session");
        if (s == null) { finish(); return; }
        a = Alarm.from(s.optJSONObject("alarm"));
        long until = s.optLong("snoozedUntil"); boolean snoozed = until > now;
        float p = snoozed ? 0 : RingService.progress(s); boolean loud = !snoozed && p >= 1;
        float show = a.light ? p : loud ? 0.5f : 0;
        // свет растёт медленнее в начале: глаз в темноте очень чувствителен
        WindowManager.LayoutParams w = getWindow().getAttributes();
        w.screenBrightness = a.light ? 0.01f + 0.99f * p * p : loud ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : 0.05f;
        getWindow().setAttributes(w);
        String name = a.label.isEmpty() ? "" : a.label + "\n";
        paint(show, name + (snoozed ? "Ещё немного сна, до " + Scheduler.hm(until)
            : loud ? "Пора вставать" : "Подъём через " + Scheduler.until(s.optLong("rampEnd"))));
        int left = a.snoozeMax - s.optInt("snoozes");
        String want = mode + "/" + snoozed + "/" + loud + "/" + (loud ? left : 0) + "/" + (show > 0.6f);
        if (mode == MAIN && !want.equals(shape)) { shape = want; main(snoozed, loud, left, !loud && show <= 0.6f); }
    }

    private void paint(float p, String s) {
        View v = getWindow().getDecorView(); int was = v.getSystemUiVisibility(), now = p > .6f ? was | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : was & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR; if (was != now) v.setSystemUiVisibility(now);
        say = s; sky.compact = mode == TASK; sky.set(p, Scheduler.hm(System.currentTimeMillis()), s);
    }

    private void add(View v, int top) { panel.addView(v, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, top, 0, 0)); }

    private void main(boolean snoozed, boolean loud, int left, boolean dark) {
        panel.removeAllViews();
        if (loud && left > 0) {
            TextView z = Ui.button(this, "", false, v -> { RingService.send(this, RingService.SNOOZE); shape = ""; }); String one = "Ещё " + a.snoozeMin + " минут";
            android.text.SpannableString q = new android.text.SpannableString(one + "\nможно отложить ещё " + left + (left > 1 && left < 5 ? " раза" : " раз")); q.setSpan(new android.text.style.RelativeSizeSpan(.65f), one.length(), q.length(), 0); z.setText(q);
            z.setBackground(Ui.tap(this, 0xFF1F4543, 18)); z.setTextSize(24); z.setMinHeight(Ui.dp(this, 96)); add(z, 0);
        }
        String t = loud ? "Я встаю" : "Я уже не сплю";
        if (a.task == Alarm.TASK_HOLD) {
            Hold b = new Hold(this, "Удерживайте: " + t.toLowerCase(java.util.Locale.ROOT), dark); panel.addView(b, Ui.lp(this, Ui.MATCH, Ui.dp(this, 72), 0, 0, 12, 0, 0));
        } else { TextView b = Ui.button(this, t, true, v -> { mode = TASK; step = 0; shake = 0; task(); }); b.setMinHeight(Ui.dp(this, 72)); b.setTextSize(19); b.setBackground(Ui.tap(this, dark ? NIGHT : CORAL, 18)); if (dark) b.setTextColor(GLOW); add(b, 12); }
    }

    private void calm() { RingService.taskUntil = System.currentTimeMillis() + 20_000; }

    private void task() {
        calm(); panel.removeAllViews(); sky.compact = true; sky.invalidate();
        LinearLayout c = Ui.panel(this); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setLayoutParams(new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP)); panel.addView(c);
        int kind = a.task;
        if (kind == Alarm.TASK_SHAKE && getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_ACCELEROMETER) == null) kind = Alarm.TASK_MATH;
        if (kind == Alarm.TASK_MATH) math(c); else if (kind == Alarm.TASK_ORDER) order(c);
        else {
            TextView ask = Ui.head(this, "Потрясите телефон"); ask.setGravity(Gravity.CENTER); c.addView(ask); shakeText = Ui.big(this, "0%", 96, Ui.ACC); c.addView(shakeText, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 24, 0, 24)); sense(true);
        }
        TextView back = Ui.text(this, "Назад", 15, Ui.DIM); back.setGravity(Gravity.CENTER); back.setMinHeight(Ui.dp(this, 48)); Ui.role(back);
        back.setOnClickListener(v -> { sense(false); mode = MAIN; shape = ""; RingService.taskUntil = 0; refresh(); }); c.addView(back, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
    }

    private GridLayout grid(LinearLayout c) { GridLayout g = new GridLayout(this); g.setColumnCount(3); c.addView(g, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 14, 0, 0)); return g; }

    private TextView key(GridLayout g, String s, View.OnClickListener k) {
        TextView t = Ui.button(this, s, false, k); t.setTextSize(30); t.setTypeface(Ui.num(this)); t.setIncludeFontPadding(false);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(); p.width = Math.min(Ui.dp(this, 92), (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 80)) / 3 - Ui.dp(this, 8)); p.height = Ui.dp(this, 56); int m = Ui.dp(this, 4); p.setMargins(m, m, m, m); p.setGravity(Gravity.TOP); g.addView(t, p); return t;
    }

    private void math(LinearLayout c) {
        Random r = new Random(); int x = 12 + r.nextInt(37), y = 13 + r.nextInt(36); String ans = String.valueOf(x + y);
        TextView no = Ui.text(this, "Пример " + (step + 1) + " из 3", 16, Ui.DIM); no.setGravity(Gravity.CENTER); c.addView(no); TextView q = Ui.big(this, x + " + " + y + " = ?", 60, Ui.TEXT); c.addView(q, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 8, 0, 0));
        StringBuilder in = new StringBuilder(); GridLayout g = grid(c);
        Runnable draw = () -> q.setText(x + " + " + y + " = " + (in.length() == 0 ? "?" : in));
        for (String s : new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9", "Стереть", "0", "Готово"}) {
            TextView k = key(g, s, v -> {
                calm();
                if (s.equals("Стереть")) in.setLength(0);
                else if (s.equals("Готово")) { if (in.toString().equals(ans)) { if (++step == 3) off(); else task(); return; } in.setLength(0); draw.run(); q.setTextColor(BAD); return; }
                else if (in.length() < 3) in.append(s);
                q.setTextColor(Ui.TEXT); draw.run();
            });
            if (s.length() > 1) { k.setTextSize(16); k.setTypeface(Ui.font(this, true)); k.setPadding(0, 0, 0, 0); }
        }
    }

    private void order(LinearLayout c) {
        TextView ask = Ui.head(this, "Нажмите числа от 1 до 9 по порядку"); ask.setGravity(Gravity.CENTER); c.addView(ask); List<Integer> n = new ArrayList<>(); for (int i = 1; i <= 9; i++) n.add(i); Collections.shuffle(n);
        GridLayout g = grid(c); int[] next = {1};
        for (int v : n) key(g, String.valueOf(v), k -> {
            calm();
            if (v == next[0]) { k.setVisibility(View.INVISIBLE); if (++next[0] == 10) { if (++step == 2) off(); else task(); } }
            else { TextView t = (TextView) k; int was = t.getCurrentTextColor(); if (was != BAD) { t.setTextColor(BAD); h.postDelayed(() -> t.setTextColor(was), 500); } }
        });
    }

    private void sense(boolean on) {
        if (on == sensing) return; sensing = on; SensorManager m = getSystemService(SensorManager.class);
        if (on) m.registerListener(this, m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME); else m.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        double g = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / 9.81; long now = System.currentTimeMillis();
        if (mode != TASK || g < 1.9 || now - lastShake < 180) return;
        lastShake = now; shake += 1 / 30f; calm(); shakeText.setText(Math.min(100, Math.round(shake * 100)) + "%");
        if (shake >= 0.999f) off();
    }
    @Override public void onAccuracyChanged(Sensor s, int x) { }

    private void off() {
        if (mode == MORNING) return;
        mode = MORNING; sense(false);
        JSONObject s = Store.obj(this, "session"); boolean again = s != null && s.optBoolean("again");
        RingService.send(this, RingService.DISMISS);
        if (again) { finish(); return; }
        paint(1, "Доброе утро"); panel.removeAllViews(); LinearLayout c = Ui.panel(this); panel.addView(c);
        c.addView(Ui.head(this, "Как проснулись?")); String[] m = {"Тяжело", "Так себе", "Нормально", "Легко"};
        for (int i = 0; i < 4; i++) { final int v = i + 1; c.addView(Ui.button(this, m[i], false, x -> { mood(v); finish(); }), Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0)); }
        TextView skip = Ui.text(this, a.check ? "Пропустить. Через 5 минут спрошу, встали ли вы" : "Пропустить", 14, Ui.DIM); skip.setGravity(Gravity.CENTER); skip.setMinHeight(Ui.dp(this, 48)); Ui.role(skip); skip.setOnClickListener(v -> finish());
        c.addView(skip, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 0));
        h.postDelayed(this::finish, 90_000);
    }

    private void mood(int v) {
        JSONArray x = Store.history(this); if (x.length() == 0) return;
        try { x.getJSONObject(x.length() - 1).put("mood", v); } catch (JSONException e) { return; }
        Store.history(this, x);
    }

    // Случайное нажатие в полусне не должно ничего выключить
    @Override public boolean onKeyDown(int k, KeyEvent e) { return k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP || super.onKeyDown(k, e); }
    @Override public void onBackPressed() { if (mode == MORNING) finish(); }

    /** Кнопка, которая срабатывает только после удержания. */
    private class Hold extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private final String s; private final boolean dark; private float f; private ValueAnimator an;
        Hold(Context c, String s, boolean dark) { super(c); this.s = s; this.dark = dark; setContentDescription(s); Ui.role(this); setOnClickListener(v -> { }); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight(), r = 18 * d; android.graphics.Path k = new android.graphics.Path();
            k.addRoundRect(0, 0, w, hh, r, r, android.graphics.Path.Direction.CW); c.save(); c.clipPath(k); c.drawColor(dark ? NIGHT : CORAL);
            // пока держишь, внутри кнопки раскрывается тот же клин
            if (f > 0) { android.graphics.Path x = new android.graphics.Path(); float y = hh * 1.6f * f; x.moveTo(-w * .02f, hh / 2); x.lineTo(w * Math.min(1, f * 1.3f), hh / 2 - y); x.lineTo(w * Math.min(1, f * 1.3f), hh / 2 + y); x.close(); q.setColor(dark ? 0xFF7A3B2E : Ui.ACC); c.drawPath(x, q); if (f >= 1) c.drawColor(q.getColor()); }
            c.restore(); q.setColor(dark ? GLOW : Ui.ON_ACC); q.setTypeface(Ui.font(getContext(), true)); q.setTextSize(19 * d); q.setTextAlign(Paint.Align.CENTER); c.drawText(s, w / 2, hh / 2 + 6.5f * d, q);
        }
        private void go(float to, long ms) { if (an != null) an.cancel(); an = ValueAnimator.ofFloat(f, to); an.setDuration(ms); an.addUpdateListener(x -> { f = (float) x.getAnimatedValue(); invalidate(); if (f >= 1 && to == 1) off(); }); an.start(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { calm(); go(1, 1400); }
            else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { if (mode == MAIN) go(0, 200); }
            return true;
        }
        /** Двойное касание в TalkBack заменяет удержание. */
        @Override public boolean performAccessibilityAction(int act, Bundle b) {
            if (act == android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) { off(); return true; } return super.performAccessibilityAction(act, b);
        }
    }
}
