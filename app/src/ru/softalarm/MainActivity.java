package ru.softalarm;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Главный экран: будильники, сон, журнал, настройки. */
public class MainActivity extends Activity {
    private static final String[] TABS = {"Будильники", "Сон", "Отдых", "Настройки"};
    private static final int[] ICONS = {R.drawable.ic_alarm, R.drawable.ic_stats, R.drawable.ic_moon, R.drawable.ic_gear};
    private int tab, sleepMin = 30; private LinearLayout list, bar; private ScrollView sc; private View plus; private final Handler h = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); if (b != null) tab = b.getInt("tab");
        LinearLayout root = Ui.col(this); root.setBackgroundColor(Ui.BG); Ui.insets(this, root);
        FrameLayout f = new FrameLayout(this); root.addView(f, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));
        sc = new ScrollView(this); list = Ui.col(this); sc.addView(list); f.addView(sc);
        plus = Ui.icon(this, R.drawable.ic_plus, Ui.ON_ACC, "Добавить будильник", v -> edit(0)); plus.setBackground(Ui.tap(this, Ui.ACC, 22)); plus.setElevation(Ui.dp(this, 6));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64), Gravity.BOTTOM | Gravity.END); p.setMargins(0, 0, Ui.dp(this, 20), Ui.dp(this, 16)); f.addView(plus, p);
        bar = Ui.row(this); bar.setBackgroundColor(0xFF151929); root.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 66)));
        for (int i = 0; i < 4; i++) {
            final int n = i; LinearLayout t = Ui.col(this); t.setGravity(Gravity.CENTER); Ui.role(t); t.setOnClickListener(v -> { tab = n; sc.scrollTo(0, 0); show(); });
            android.widget.ImageView ic = Ui.icon(this, ICONS[i], Ui.DIM, null, null); ic.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
            t.addView(ic); TextView nm = Ui.text(this, TABS[i], 12, Ui.DIM); nm.setGravity(Gravity.CENTER); t.addView(nm); t.setBackground(Ui.tap(this, 0, 16)); bar.addView(t, new LinearLayout.LayoutParams(0, Ui.MATCH, 1));
        }
        setContentView(root); Scheduler.all(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); o.putInt("tab", tab); }
    @Override protected void onResume() { super.onResume(); Link.hold(this, "screen"); nights = null; h.post(tick); }
    @Override protected void onPause() { super.onPause(); Link.release("screen"); h.removeCallbacks(tick); }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) { nights = null; show(); }
    private final Runnable tick = new Runnable() { @Override public void run() { if (tab != 1 || nights == null) show(); h.postDelayed(this, 20_000); } };

    /** Будильник меняют или удаляют, пока он звонит или отложен: прекращаем звонок. */
    static void release(Context c, int id) {
        JSONObject s = Store.obj(c, "session"); if (s == null || s.optInt("id") != id) return;
        if (RingService.running) RingService.send(c, RingService.ABORT);
        else { Store.obj(c, "session", null); c.getSystemService(NotificationManager.class).cancel(Notes.SOFT); }
    }

    private void edit(int id) { startActivity(new Intent(this, EditActivity.class).putExtra("id", id)); }

    private void show() {
        list.removeAllViews(); plus.setVisibility(tab == 0 && !Store.alarms(this).isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 4; i++) { LinearLayout t = (LinearLayout) bar.getChildAt(i); int c = i == tab ? Ui.ACC : Ui.DIM; t.setSelected(i == tab); ((android.widget.ImageView) t.getChildAt(0)).setColorFilter(c); ((TextView) t.getChildAt(1)).setTextColor(c); }
        if (tab == 0) alarms(); else if (tab == 1) data(); else if (tab == 2) sleep(); else settings();
        list.addView(new View(this), new LinearLayout.LayoutParams(1, Ui.dp(this, tab == 0 ? 90 : 12)));
    }

    private void title(String s, String sub) {
        TextView t = Ui.big(this, s, 32, Ui.TEXT); list.addView(t, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 26, 20, sub == null ? 18 : 6));
        if (sub != null) list.addView(Ui.text(this, sub, 15, Ui.DIM), Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 0, 20, 18));
    }

    private void in(LinearLayout k, View v, int top) { k.addView(v, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, top, 0, 0)); }

    // ---------- Будильники
    private void alarms() {
        long now = System.currentTimeMillis(); Alarm n = Scheduler.nearest(this); JSONObject s = Store.obj(this, "session");
        hero(n, now);
        if (s != null) {
            LinearLayout k = Ui.card(this); long z = s.optLong("snoozedUntil");
            k.addView(Ui.head(this, z > 0 ? "Отложено до " + Scheduler.hm(z) : "Будильник сейчас звучит"));
            in(k, Ui.button(this, "Открыть", true, v -> startActivity(new Intent(this, RingActivity.class))), 12); list.addView(k);
        }
        int miss = problems();
        if (miss > 0) {
            LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Будильник может не разбудить")); in(k, Ui.text(this, "Телефону нужно дать разрешения: " + miss, 15, Ui.DIM), 4);
            in(k, Ui.button(this, "Исправить", true, v -> { tab = 3; sc.scrollTo(0, 0); show(); }), 14); list.addView(k);
        }
        List<Alarm> all = Store.alarms(this);
        if (all.isEmpty()) { LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Заведите первый будильник")); in(k, Ui.text(this, "Звук начнётся едва слышно за полчаса до подъёма и дойдёт до полной громкости ровно в нужное время.", 15, Ui.DIM), 6); in(k, Ui.button(this, "Добавить будильник", true, v -> edit(0)), 14); list.addView(k); }
        for (Alarm a : all) card(a, now);
    }

    /** Верх главного экрана: пейзаж и крупный отсчёт. */
    private void hero(Alarm n, long now) {
        FrameLayout f = new FrameLayout(this); SkyHeader v = new SkyHeader(this); v.now = now; long w = n == null ? 0 : n.nextWake(now); v.wake = w; if (w > 0) v.ramp = n.rampStart(w);
        f.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 322)));
        LinearLayout t = Ui.col(this); t.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView up = Ui.text(this, n == null ? "Будильник не заведён" : "До подъёма", 15, 0xFFD5D3E6); up.setGravity(Gravity.CENTER); t.addView(up);
        TextView big = Ui.big(this, n == null ? "Тихая ночь" : Scheduler.until(w), n == null ? 40 : 46, Ui.TEXT); big.setGravity(Gravity.CENTER); t.addView(big, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 8));
        if (n != null) { TextView q = Ui.text(this, n.rampStart(w) < w ? "Тихо с " + Scheduler.hm(n.rampStart(w)) + ", подъём в " + Scheduler.hm(w) : "Подъём в " + Scheduler.hm(w), 15, Ui.ACC); q.setGravity(Gravity.CENTER); t.addView(q); }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP); p.topMargin = Ui.dp(this, 118); f.addView(t, p);
        list.addView(f, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 8));
    }

    private void card(Alarm a, long now) {
        LinearLayout k = Ui.card(this); k.setBackground(Ui.tap(this, Ui.CARD, 22)); long w = a.nextWake(now);
        LinearLayout r = Ui.row(this); LinearLayout t = Ui.col(this); int col = a.enabled ? Ui.TEXT : Ui.DIM;
        t.addView(Ui.big(this, a.exactAt > 0 ? Scheduler.hm(a.exactAt) : a.time(), 46, col));
        t.addView(Ui.text(this, (a.label.isEmpty() ? "" : a.label + " · ") + a.daysText() + (a.smart ? " · по часам" : ""), 15, Ui.DIM), Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        r.addView(t, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        r.addView(Ui.sw(this, a.enabled, "Будильник на " + a.time(), on -> {
            release(this, a.id);
            if (a.exactAt > 0) { Scheduler.cancel(this, a.id); Store.delete(this, a.id); }
            else { a.enabled = on; a.doneUntil = 0; a.savedAt = System.currentTimeMillis(); Store.save(this, a); }
            Scheduler.all(this); if (on) Toast.makeText(this, "Подъём через " + Scheduler.until(a.nextWake(a.savedAt)), Toast.LENGTH_SHORT).show(); h.postDelayed(this::show, 250);
        })); k.addView(r);
        if (a.enabled && a.rampMin > 0 && w > 0) { k.addView(new CurveView(this, a, w, true), Ui.lp(this, Ui.MATCH, Ui.dp(this, 34), 0, 0, 12, 0, 0)); }
        if (a.enabled && a.days != 0 && w > 0) {
            boolean skipped = a.doneUntil > now; String day = new SimpleDateFormat("EEEE, d MMMM", new Locale("ru")).format(new Date(skipped ? a.doneUntil : w));
            TextView x = Ui.text(this, skipped ? "Пропущен: " + day + ". Вернуть" : "Пропустить один раз: " + day, 14, skipped ? Ui.ACC : Ui.DIM); x.setGravity(Gravity.CENTER_VERTICAL); x.setMinHeight(Ui.dp(this, 48)); Ui.role(x);
            x.setOnClickListener(v -> { release(this, a.id); a.doneUntil = skipped ? 0 : w; Store.save(this, a); Scheduler.all(this); h.postDelayed(this::show, 250); }); in(k, x, 4);
        }
        if (a.exactAt == 0) k.setOnClickListener(v -> edit(a.id)); list.addView(k);
    }

    // ---------- Сон
    private void sleep() {
        title("Отдых", null); android.content.SharedPreferences pr = Store.prefs(this); int goal = pr.getInt("sleepGoal", 480); Alarm n = Scheduler.nearest(this);
        LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Во сколько лечь")); TextView info = Ui.text(this, "", 15, Ui.DIM); in(k, info, 6);
        Runnable upd = () -> { int g = pr.getInt("sleepGoal", 480); if (n == null) { info.setText("Заведите будильник, и здесь появится время отбоя"); return; }
            long w = n.nextWake(System.currentTimeMillis()); info.setText("Чтобы поспать " + dur(g) + " к " + Scheduler.hm(w) + ", засните к " + Scheduler.hm(w - g * 60_000L) + ". Если уснуть прямо сейчас, получится " + Scheduler.until(w) + "."); }; upd.run();
        in(k, Ui.slider(this, "Хочу спать", 300, 600, 15, goal, MainActivity::dur, v -> { pr.edit().putInt("sleepGoal", v).apply(); upd.run(); Scheduler.bedtime(this, System.currentTimeMillis()); }), 14);
        in(k, Ui.toggle(this, "Напоминать о сне", "За полчаса до времени, когда пора засыпать", pr.getBoolean("bedOn", false), x -> { pr.edit().putBoolean("bedOn", x).apply(); Scheduler.bedtime(this, System.currentTimeMillis()); }), 4); list.addView(k);

        k = Ui.card(this); k.addView(Ui.head(this, "Вздремнуть")); in(k, Ui.text(this, "Разбудит так же мягко. Короткий сон до 20–30 минут обычно оставляет меньше вялости.", 15, Ui.DIM), 6);
        LinearLayout r = Ui.row(this); for (int m : new int[]{15, 20, 30, 90}) r.addView(Ui.button(this, m + " мин", false, v -> nap(m)), Ui.lp(this, 0, Ui.WRAP, 1, 3, 0, 3, 0));
        for (int i = 0; i < 4; i++) r.getChildAt(i).setPadding(0, 0, 0, 0); in(k, r, 14); list.addView(k);

        k = Ui.card(this); k.addView(Ui.head(this, "Звук для засыпания")); in(k, Ui.text(this, SleepService.playing != null ? "Стихнет к " + Scheduler.hm(SleepService.until) : "Постепенно стихает и сам выключается", 15, Ui.DIM), 6);
        int[] mins = {15, 30, 45, 60}; int at = sleepMin == 15 ? 0 : sleepMin == 30 ? 1 : sleepMin == 45 ? 2 : 3; in(k, Ui.chips(this, new String[]{"15 мин", "30 мин", "45 мин", "60 мин"}, at, i -> sleepMin = mins[i]), 12);
        for (int i = 0; i < Synth.SLEEP_IDS.length; i++) {
            final String id = Synth.SLEEP_IDS[i]; boolean on = id.equals(SleepService.playing); LinearLayout q = Ui.row(this); q.setMinimumHeight(Ui.dp(this, 52)); q.setBackground(Ui.tap(this, 0, 12)); Ui.role(q);
            q.addView(Ui.text(this, Synth.SLEEP_NAMES[i], 16, on ? Ui.ACC : Ui.TEXT), new LinearLayout.LayoutParams(0, Ui.WRAP, 1)); q.addView(Ui.icon(this, on ? R.drawable.ic_stop : R.drawable.ic_play, on ? Ui.ACC : Ui.DIM, on ? "Остановить" : "Включить", null));
            q.setOnClickListener(v -> { Intent x = new Intent(this, SleepService.class); if (on) stopService(x); else startForegroundService(x.putExtra("sound", id).putExtra("min", sleepMin)); h.postDelayed(this::show, 300); }); k.addView(q);
        }
        list.addView(k);
    }

    private static String dur(int m) { return m < 60 ? m + " мин" : m / 60 + " ч" + (m % 60 > 0 ? " " + m % 60 + " мин" : ""); }

    private void nap(int m) {
        JSONObject last = Store.obj(this, "last"); Alarm a = last == null ? new Alarm() : Alarm.from(last); long now = System.currentTimeMillis();
        a.id = 0; a.days = 0; a.doneUntil = 0; a.savedAt = now; a.exactAt = now + m * 60_000L; a.rampMin = m >= 60 ? 15 : m / 4; a.label = ""; a.enabled = true; a.check = false;
        Store.save(this, a); Scheduler.all(this); Toast.makeText(this, "Разбужу в " + Scheduler.hm(a.exactAt), Toast.LENGTH_SHORT).show(); tab = 0; sc.scrollTo(0, 0); show();
    }

    // ---------- Данные сна
    private List<Health.Night> nights; private int sel;

    private void data() {
        if (nights == null && Health.allowed(this)) {
            nights = new java.util.ArrayList<>();
            Health.nights(this, l -> { nights = l; sel = l.size() - 1; if (sel < 0) { if (tab == 1) show(); } else choose(sel); });
        }
        if (nights == null || nights.isEmpty()) {
            title("Сон", null); LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Фазы сна с часов Garmin"));
            if (!Health.supported()) in(k, Ui.text(this, "Нужен Android 14 или новее.", 15, Ui.DIM), 6);
            else {
                in(k, Ui.text(this, "1. В Garmin Connect откройте «Ещё» → «Настройки» → «Подключённые приложения» → Health Connect и включите передачу сна и пульса.\n2. Разрешите этому приложению читать данные.\n3. Утром синхронизируйте часы, ночь появится здесь.", 15, Ui.DIM), 8);
                if (Health.allowed(this)) in(k, Ui.text(this, "Доступ есть, но записей сна за две недели пока нет.", 15, Ui.ACC), 12);
                in(k, Ui.button(this, Health.allowed(this) ? "Проверить снова" : "Разрешить чтение", true, v -> { if (Health.allowed(this)) { nights = null; show(); } else Health.ask(this); }), 14);
            }
            list.addView(k);
        } else night(nights.get(sel));
        watchNight(); journal();
    }

    private void choose(int i) { sel = i; Health.details(this, nights.get(i), () -> { if (tab == 1) show(); }); }

    private static String hours(long ms) { return dur((int) (ms / 60000)); }

    private void night(Health.Night n) {
        LinearLayout r = Ui.row(this); boolean prev = sel > 0, next = sel < nights.size() - 1;
        r.addView(Ui.icon(this, R.drawable.ic_back, prev ? Ui.TEXT : 0xFF4A5170, "Предыдущая ночь", prev ? v -> choose(sel - 1) : null));
        TextView day = Ui.text(this, "Ночь на " + new SimpleDateFormat("d MMMM", new Locale("ru")).format(new Date(n.to)), 16, Ui.TEXT); day.setGravity(Gravity.CENTER); r.addView(day, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        android.widget.ImageView fw = Ui.icon(this, R.drawable.ic_back, next ? Ui.TEXT : 0xFF4A5170, "Следующая ночь", next ? v -> choose(sel + 1) : null); fw.setRotation(180); r.addView(fw); list.addView(r, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 8, 14, 8, 0));
        TextView big = Ui.big(this, hours(n.asleep()), 52, Ui.TEXT); big.setGravity(Gravity.CENTER); list.addView(big, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 8, 0, 4));
        TextView sub = Ui.text(this, Scheduler.hm(n.from) + "–" + Scheduler.hm(n.to) + (n.pkg.equals(Health.GARMIN) ? ", данные Garmin" : ", источник: " + n.pkg), 14, Ui.DIM); sub.setGravity(Gravity.CENTER); list.addView(sub, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 0, 20, 18));

        LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Фазы сна"));
        if (!n.phases()) in(k, Ui.text(this, "Передана только длительность сна, без фаз.", 15, Ui.DIM), 6);
        else {
            TextView say = Ui.text(this, "Коснитесь графика", 14, Ui.DIM); in(k, say, 4); k.addView(new SleepCharts.Stages(this, n, say::setText), Ui.lp(this, Ui.MATCH, Ui.dp(this, 172), 0, 0, 10, 0, 8)); long all = Math.max(1, n.asleep() + n.sum(0));
            for (int i = 0; i < 4; i++) { LinearLayout q = Ui.row(this); View dot = new View(this); dot.setBackground(Ui.round(this, SleepCharts.COL[i], 4)); q.addView(dot, Ui.lp(this, Ui.dp(this, 12), Ui.dp(this, 12), 0, 0, 0, 10, 0)); q.addView(Ui.text(this, Health.NAMES[i], 15, Ui.TEXT), new LinearLayout.LayoutParams(0, Ui.WRAP, 1)); q.addView(Ui.text(this, hours(n.sum(i)), 15, Ui.TEXT)); TextView pc = Ui.text(this, Math.round(100f * n.sum(i) / all) + "%", 15, Ui.DIM); pc.setGravity(Gravity.END); q.addView(pc, Ui.lp(this, Ui.dp(this, 52), Ui.WRAP, 0, 0, 0, 0, 0)); in(k, q, 8); }
        }
        list.addView(k);
        if (n.hr.size() > 1) { k = Ui.card(this); k.addView(Ui.head(this, "Пульс ночью")); TextView say = Ui.text(this, String.format(Locale.ROOT, "В среднем %.0f, самый низкий %d", n.hr.stream().mapToLong(x -> x[1]).average().orElse(0), n.hr.stream().mapToLong(x -> x[1]).min().orElse(0)), 14, Ui.DIM); in(k, say, 4); k.addView(new SleepCharts.Line(this, n.hr, "уд/мин", 0xFFF08C8C, say::setText), Ui.lp(this, Ui.MATCH, Ui.dp(this, 140), 0, 0, 10, 0, 0)); list.addView(k); }
        String[][] m = {{"Вариабельность пульса", n.hrv > 0 ? Math.round(n.hrv) + " мс" : null}, {"Пульс в покое", n.rest > 0 ? Math.round(n.rest) + " уд/мин" : null}, {"Кислород в крови", n.spo2 > 0 ? Math.round(n.spo2) + "%" : null}, {"Дыхание", n.breath > 0 ? String.format(new Locale("ru"), "%.1f в минуту", n.breath) : null}};
        k = Ui.card(this); k.addView(Ui.head(this, "Показатели")); int c = 0; for (String[] x : m) if (x[1] != null) { c++; LinearLayout q = Ui.row(this); q.addView(Ui.text(this, x[0], 15, Ui.DIM), new LinearLayout.LayoutParams(0, Ui.WRAP, 1)); q.addView(Ui.text(this, x[1], 16, Ui.TEXT)); in(k, q, 10); } if (c > 0) list.addView(k);
        if (nights.size() > 1) { k = Ui.card(this); k.addView(Ui.head(this, "Две недели")); in(k, Ui.text(this, "В среднем " + hours((long) nights.stream().mapToLong(Health.Night::asleep).average().orElse(0)) + ". Коснитесь столбца, чтобы открыть ночь", 14, Ui.DIM), 4); k.addView(new SleepCharts.Week(this, nights, Store.prefs(this).getInt("sleepGoal", 480), sel, i -> { sc.smoothScrollTo(0, 0); choose(i); }), Ui.lp(this, Ui.MATCH, Ui.dp(this, 150), 0, 0, 10, 0, 0)); list.addView(k); }
    }

    /** То, что прислало наше приложение на часах. Фазы здесь не рисуем: их мы не знаем. */
    private void watchNight() {
        List<int[]> w = Link.night(this); if (w.size() < 10) return; List<long[]> hr = new java.util.ArrayList<>(), mv = new java.util.ArrayList<>(); for (int[] e : w) { if (e[2] > 0) hr.add(new long[]{e[0] * 60_000L, e[2]}); mv.add(new long[]{e[0] * 60_000L, e[1]}); }
        LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Запись приложения на часах")); TextView say = Ui.text(this, "По ней выбирается момент подъёма", 14, Ui.DIM); in(k, say, 4);
        if (hr.size() > 1) { in(k, Ui.text(this, "Пульс", 15, Ui.TEXT), 12); k.addView(new SleepCharts.Line(this, hr, "уд/мин", 0xFFF08C8C, say::setText), Ui.lp(this, Ui.MATCH, Ui.dp(this, 120), 0, 0, 4, 0, 0)); }
        in(k, Ui.text(this, "Движение", 15, Ui.TEXT), 12); k.addView(new SleepCharts.Line(this, mv, "ед.", 0xFF8A9BEA, say::setText), Ui.lp(this, Ui.MATCH, Ui.dp(this, 110), 0, 0, 4, 0, 0)); list.addView(k);
    }

    // ---------- Журнал
    private void journal() {
        JSONArray x = Store.history(this); if (x.length() == 0) return;
         String[] mood = {"", "Тяжело", "Так себе", "Нормально", "Легко"}; int n = 0, sn = 0; double ms = 0; int mc = 0; double[] sum = new double[2]; int[] cnt = new int[2];
        for (int i = Math.max(0, x.length() - 14); i < x.length(); i++) { JSONObject o = x.optJSONObject(i); n++; sn += o.optInt("snoozes"); int m = o.optInt("mood"); if (m > 0) { ms += m; mc++; int g = o.optInt("ramp") >= 20 ? 1 : 0; sum[g] += m; cnt[g]++; } }
        LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Последние подъёмы: " + n)); in(k, Ui.text(this, String.format(new Locale("ru"), "Откладываний в среднем: %.1f", sn / (double) n) + (mc > 0 ? String.format(new Locale("ru"), "\nОценка пробуждения: %.1f из 4", ms / mc) : ""), 15, Ui.DIM), 6);
        if (cnt[0] >= 3 && cnt[1] >= 3) { double d = sum[1] / cnt[1] - sum[0] / cnt[0]; in(k, Ui.text(this, Math.abs(d) < 0.3 ? "Длина тихой фазы пока не влияет на ваши оценки" : d > 0 ? "Вам легче вставать, когда тихая фаза от 20 минут" : "Вам легче вставать, когда тихая фаза короче 20 минут", 15, Ui.ACC), 8); }
        list.addView(k); SimpleDateFormat f = new SimpleDateFormat("EEE, d MMM", new Locale("ru"));
        for (int i = x.length() - 1; i >= Math.max(0, x.length() - 30); i--) {
            JSONObject o = x.optJSONObject(i); long w = o.optLong("wake"), d = Math.round((o.optLong("at") - w) / 60000.0); LinearLayout r = Ui.row(this); LinearLayout t = Ui.col(this);
            t.addView(Ui.text(this, f.format(new Date(w)) + ", " + Scheduler.hm(w), 16, Ui.TEXT)); int z = o.optInt("snoozes");
            t.addView(Ui.text(this, (o.optBoolean("missed") ? "Без ответа" : d < 0 ? "Встали раньше на " + -d + " мин" : d == 0 ? "Встали вовремя" : "Встали через " + d + " мин") + (z > 0 ? ", откладывали: " + z : ""), 14, Ui.DIM));
            r.addView(t, new LinearLayout.LayoutParams(0, Ui.WRAP, 1)); r.addView(Ui.text(this, mood[o.optInt("mood")], 15, Ui.ACC)); list.addView(r, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 22, 8, 22, 10));
        }
    }

    // ---------- Настройки
    private boolean notif() { return getSystemService(NotificationManager.class).areNotificationsEnabled(); }
    private boolean full() { return Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager.class).canUseFullScreenIntent(); }
    private boolean battery() { return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()); }
    private boolean exact() { return Build.VERSION.SDK_INT < 31 || getSystemService(android.app.AlarmManager.class).canScheduleExactAlarms(); }
    private int problems() { return (notif() ? 0 : 1) + (full() ? 0 : 1) + (battery() ? 0 : 1) + (exact() ? 0 : 1); }

    private void open(Intent i) { try { startActivity(i); } catch (RuntimeException e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } }

    private void perm(LinearLayout k, String name, String why, boolean ok, Intent go) {
        LinearLayout r = Ui.row(this); LinearLayout t = Ui.col(this); t.addView(Ui.text(this, name, 16, Ui.TEXT)); t.addView(Ui.text(this, why, 13, Ui.DIM)); r.addView(t, Ui.lp(this, 0, Ui.WRAP, 1, 0, 0, 10, 0));
        if (ok) r.addView(Ui.icon(this, R.drawable.ic_check, 0xFF8FD3A5, "Разрешено", null)); else r.addView(Ui.button(this, "Дать", true, v -> open(go))); in(k, r, 14);
    }

    private void settings() {
        title("Настройки", null); Uri me = Uri.parse("package:" + getPackageName()); LinearLayout k = Ui.card(this); k.addView(Ui.head(this, "Чтобы точно разбудил"));
        perm(k, "Уведомления", "Без них экран звонка не появится", notif(), new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        perm(k, "Поверх блокировки", "Рассвет и кнопки на заблокированном экране", full(), new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", me));
        perm(k, "Работа без ограничений батареи", "Чтобы телефон не усыпил будильник ночью", battery(), new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me));
        if (Build.VERSION.SDK_INT >= 31) perm(k, "Точное время", "Звонок минута в минуту", exact(), new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", me));
        in(k, Ui.text(this, "На Xiaomi, Huawei, Honor, Oppo, Vivo и Samsung дополнительно включите для приложения автозапуск и уберите его из «спящих». Режим «Полная тишина» глушит любые будильники.", 14, Ui.DIM), 16); list.addView(k);

        k = Ui.card(this); k.addView(Ui.head(this, "Часы Garmin")); long seen = Store.prefs(this).getLong("watchSeen", 0); int bat = Store.prefs(this).getInt("watchBat", -1);
        in(k, Ui.text(this, seen == 0 ? "Приложение на часах ещё не выходило на связь" : "Последняя связь: " + new SimpleDateFormat("d MMM, HH:mm", new Locale("ru")).format(new Date(seen)) + (bat >= 0 ? ", заряд часов " + bat + "%" : ""), 15, seen == 0 ? Ui.DIM : Ui.ACC), 6);
        in(k, Ui.text(this, "Перед сном откройте «Мягкий будильник» на часах и на телефоне: на часах появится время подъёма. На ночь оставьте приложение на часах открытым, а Bluetooth включённым. В будильнике включите «Лёгкий сон по часам». Если связи не будет, он зазвонит как обычно.", 14, Ui.DIM), 10);
        if (Health.supported() && !Health.allowed(this)) in(k, Ui.button(this, "Разрешить данные сна", true, v -> Health.ask(this)), 14); list.addView(k);

        k = Ui.card(this); k.addView(Ui.head(this, "Почему будим именно так"));
        String[][] q = {
            {"Громкость растёт ровно на слух", "Слух воспринимает громкость не по прямой, поэтому приложение повышает децибелы, а не проценты. Скачков не слышно."},
            {"Мелодия вместо писка", "В опросе 50 человек (2020) те, кто просыпался под мелодичный звук, реже жаловались на разбитость. Это связь, а не доказанная причина."},
            {"Свет за полчаса", "В исследованиях искусственный рассвет за 30 минут до подъёма уменьшал жалобы на сонливость. Там использовали лампы: экран телефона намного слабее, это лишь помощь."},
            {"Откладывать не страшно", "В опыте с 31 человеком полчаса откладываний не ухудшили бодрость тем, кто к этому привык, но отняли около 6 минут сна."},
            {"Чего приложение не умеет", "Момент лёгкого сна оно угадывает по пульсу и движению с часов, это приблизительно. Сам сон оно не заменяет. Если высыпаться не удаётся неделями, стоит обсудить это с врачом."}};
        for (String[] s : q) { in(k, Ui.text(this, s[0], 16, Ui.TEXT), 16); in(k, Ui.text(this, s[1], 14, Ui.DIM), 2); } list.addView(k);
    }
}
