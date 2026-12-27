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
    private static final int MAIN = 0, TASK = 1, MORNING = 2, NIGHT = 0xFF3B2029, BAD = 0xFFFF9C8F; // приглушённая кнопка, чтобы не светить в глаза

    private final Handler h = new Handler(Looper.getMainLooper());
    private DawnView sky; private TextView clock, status; private LinearLayout panel; private int mode = MAIN; private String shape = "";
    private Alarm a; private int step; private float shake; private long lastShake; private TextView shakeText; private boolean sensing;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout f = new FrameLayout(this); sky = new DawnView(this); f.addView(sky);
        LinearLayout l = Ui.col(this); l.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout hold = new FrameLayout(this); Ui.insets(this, hold); hold.addView(l); f.addView(hold);
        clock = Ui.big(this, "", 84, Ui.TEXT); l.addView(clock, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 56, 0, 8));
        status = Ui.text(this, "", 18, Ui.TEXT); status.setGravity(Gravity.CENTER); l.addView(status, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 24, 0, 24, 0));
        l.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        panel = Ui.col(this); panel.setGravity(Gravity.CENTER_HORIZONTAL); l.addView(panel, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 0, 20, 24));
        setContentView(f);
    }

    @Override protected void onStart() { super.onStart(); visible = true; h.post(tick); }
    @Override protected void onStop() { super.onStop(); visible = false; h.removeCallbacks(tick); sense(false); if (mode == MORNING) finish(); }

    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); h.postDelayed(this, 500); } };

    private void refresh() {
        long now = System.currentTimeMillis(); clock.setText(Scheduler.hm(now));
        if (mode == MORNING) return;
        JSONObject s = Store.obj(this, "session");
        if (s == null) { finish(); return; }
        a = Alarm.from(s.optJSONObject("alarm"));
        long until = s.optLong("snoozedUntil"); boolean snoozed = until > now;
        float p = snoozed ? 0 : RingService.progress(s); boolean loud = !snoozed && p >= 1;
        float show = a.light ? p : loud ? 0.5f : 0;
        paint(show);
        // свет растёт медленнее в начале: глаз в темноте очень чувствителен
        WindowManager.LayoutParams w = getWindow().getAttributes();
        w.screenBrightness = a.light ? 0.01f + 0.99f * p * p : loud ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : 0.05f;
        getWindow().setAttributes(w);
        String name = a.label.isEmpty() ? "" : a.label + "\n";
        status.setText(name + (snoozed ? "Ещё немного сна, до " + Scheduler.hm(until)
            : loud ? "Пора вставать" : "Подъём через " + Scheduler.until(s.optLong("rampEnd"))));
        int left = a.snoozeMax - s.optInt("snoozes");
        String want = mode + "/" + snoozed + "/" + loud + "/" + (loud ? left : 0) + "/" + (show > 0.6f);
        if (mode == MAIN && !want.equals(shape)) { shape = want; main(snoozed, loud, left, !loud && show <= 0.6f); }
    }

    private void paint(float p) {
        sky.set(p); int c = p > 0.6f ? 0xFF38200F : Ui.TEXT; clock.setTextColor(c); status.setTextColor(c);
    }

    private void add(View v, int top) { panel.addView(v, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, top, 0, 0)); }

    private void main(boolean snoozed, boolean loud, int left, boolean dark) {
        panel.removeAllViews();
        if (loud && left > 0) {
            TextView z = Ui.button(this, "Ещё " + a.snoozeMin + " минут", false, v -> { RingService.send(this, RingService.SNOOZE); shape = ""; });
            z.setBackground(Ui.tap(this, 0xFF2A1A2B, 34)); z.setTextSize(20); z.setMinHeight(Ui.dp(this, 76)); add(z, 0);
            TextView n = Ui.text(this, "Можно отложить ещё: " + left, 14, 0xFF38200F); if (!a.light) n.setTextColor(Ui.TEXT); n.setGravity(Gravity.CENTER); add(n, 8);
        }
        String t = loud ? "Я встаю" : "Я уже не сплю";
        if (a.task == Alarm.TASK_HOLD) {
            Hold b = new Hold(this, "Удерживайте: " + t.toLowerCase(java.util.Locale.ROOT), dark); panel.addView(b, Ui.lp(this, Ui.MATCH, Ui.dp(this, 68), 0, 0, 16, 0, 0));
        } else { TextView b = Ui.button(this, t, true, v -> { mode = TASK; step = 0; shake = 0; task(); }); if (dark) { b.setBackground(Ui.tap(this, NIGHT, 26)); b.setTextColor(0xFFE8C9B4); } add(b, 16); }
    }

    private void calm() { RingService.taskUntil = System.currentTimeMillis() + 20_000; }

    private void task() {
        calm(); panel.removeAllViews();
        LinearLayout c = Ui.card(this); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setLayoutParams(new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP)); panel.addView(c);
        int kind = a.task;
        if (kind == Alarm.TASK_SHAKE && getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_ACCELEROMETER) == null) kind = Alarm.TASK_MATH;
        if (kind == Alarm.TASK_MATH) math(c); else if (kind == Alarm.TASK_ORDER) order(c);
        else {
            c.addView(Ui.head(this, "Потрясите телефон")); shakeText = Ui.big(this, "0%", 56, Ui.ACC); c.addView(shakeText, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 24, 0, 24)); sense(true);
        }
        TextView back = Ui.text(this, "Назад", 15, Ui.DIM); back.setGravity(Gravity.CENTER); back.setMinHeight(Ui.dp(this, 48)); Ui.role(back);
        back.setOnClickListener(v -> { sense(false); mode = MAIN; shape = ""; RingService.taskUntil = 0; refresh(); }); c.addView(back, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
    }

    private GridLayout grid(LinearLayout c) { GridLayout g = new GridLayout(this); g.setColumnCount(3); c.addView(g, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 14, 0, 0)); return g; }

    private TextView key(GridLayout g, String s, View.OnClickListener k) {
        TextView t = Ui.button(this, s, false, k); t.setTextSize(22);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(); p.width = Ui.dp(this, 84); p.height = Ui.dp(this, 56); int m = Ui.dp(this, 4); p.setMargins(m, m, m, m); p.setGravity(Gravity.TOP); g.addView(t, p); return t;
    }

    private void math(LinearLayout c) {
        Random r = new Random(); int x = 12 + r.nextInt(37), y = 13 + r.nextInt(36); String ans = String.valueOf(x + y);
        c.addView(Ui.text(this, "Пример " + (step + 1) + " из 3", 14, Ui.DIM)); TextView q = Ui.big(this, x + " + " + y + " = ?", 36, Ui.TEXT); c.addView(q, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 8, 0, 0));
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
            if (s.length() > 1) { k.setTextSize(14); k.setPadding(0, 0, 0, 0); }
        }
    }

    private void order(LinearLayout c) {
        c.addView(Ui.head(this, "Нажмите числа от 1 до 9 по порядку")); List<Integer> n = new ArrayList<>(); for (int i = 1; i <= 9; i++) n.add(i); Collections.shuffle(n);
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
        paint(1); status.setText("Доброе утро"); panel.removeAllViews(); LinearLayout c = Ui.card(this); panel.addView(c);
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
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight(), r = hh / 2;
            q.setColor(dark ? NIGHT : 0xFFFFB27A); c.drawRoundRect(0, 0, w, hh, r, r, q);
            c.save(); c.clipRect(0, 0, w * f, hh); q.setColor(dark ? 0xFF7A4335 : 0xFFF07F45); c.drawRoundRect(0, 0, w, hh, r, r, q); c.restore();
            q.setColor(dark ? 0xFFE8C9B4 : Ui.ON_ACC); q.setTextSize(17 * d); q.setTextAlign(Paint.Align.CENTER); q.setFakeBoldText(true); c.drawText(s, w / 2, hh / 2 + 6 * d, q);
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
