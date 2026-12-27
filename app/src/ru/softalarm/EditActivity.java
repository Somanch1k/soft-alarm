package ru.softalarm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONException;
import org.json.JSONObject;

/** Настройка одного будильника. */
public class EditActivity extends Activity {
    private Alarm a; private Preview pre; private CurveView curve; private TextView left, listen, test; private LinearLayout sounds; private EditText label;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pre = new Preview(this);
        String saved = b == null ? null : b.getString("a");
        int id = getIntent().getIntExtra("id", 0);
        try {
            if (saved != null) a = Alarm.from(new JSONObject(saved));
            else if (id > 0) a = Store.find(this, id);
            else {
                // новый будильник наследует привычные настройки
                JSONObject last = Store.obj(this, "last");
                a = last == null ? new Alarm() : Alarm.from(last);
                a.id = 0; a.label = ""; a.exactAt = 0; a.hour = 7; a.minute = 0; a.days = 0;
            }
        } catch (JSONException e) { a = new Alarm(); }
        if (a == null) { finish(); return; }
        build();
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); a.label = label.getText().toString(); o.putString("a", a.json().toString()); }

    private long wake() { Alarm t = Alarm.from(a.json()); t.enabled = true; t.exactAt = 0; t.doneUntil = 0; t.savedAt = System.currentTimeMillis(); return t.nextWake(t.savedAt); }

    private void refresh() { long w = wake(); left.setText("Подъём через " + Scheduler.until(w)); curve.wake = w; curve.invalidate(); }

    private void gap(LinearLayout l, View v, int top) { l.addView(v, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, top, 0, 0)); }

    private void build() {
        LinearLayout root = Ui.col(this); root.setBackgroundColor(Ui.BG); Ui.insets(this, root);
        LinearLayout bar = Ui.row(this); bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 16), 0);
        bar.addView(Ui.icon(this, R.drawable.ic_back, Ui.TEXT, "Назад", v -> finish()));
        left = Ui.bold(this, "", 17, Ui.TEXT); bar.addView(left, Ui.lp(this, 0, Ui.WRAP, 1, 6, 0, 0, 0));
        root.addView(bar);
        LinearLayout l = Ui.col(this);
        ScrollView sc = new ScrollView(this); sc.addView(l); root.addView(sc, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));

        LinearLayout tm = Ui.row(this); int wh = Ui.dp(this, 224);
        tm.addView(new Wheel(this, 24, a.hour, "Часы", android.graphics.Paint.Align.RIGHT, v -> { a.hour = v; refresh(); }), new LinearLayout.LayoutParams(0, wh, 1));
        TextView colon = Ui.big(this, ":", 0, Ui.TEXT); colon.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, wh * .62f); colon.setPadding(0, 0, 0, Ui.dp(this, 20)); tm.addView(colon, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 6, 0, 6, 0));
        tm.addView(new Wheel(this, 60, a.minute, "Минуты", android.graphics.Paint.Align.LEFT, v -> { a.minute = v; refresh(); }), new LinearLayout.LayoutParams(0, wh, 1));
        l.addView(tm);

        // соседние выбранные дни сливаются в одну полосу
        LinearLayout days = Ui.row(this); days.setBackground(Ui.round(this, Ui.CARD, 14)); String[] n = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
        Runnable paint = () -> { for (int i = 0; i < 7; i++) {
            TextView t = (TextView) days.getChildAt(i); boolean on = (a.days >> i & 1) == 1, lf = i > 0 && (a.days >> i - 1 & 1) == 1, rt = i < 6 && (a.days >> i + 1 & 1) == 1; float q = Ui.dp(this, 14), x = lf ? 0 : q, y = rt ? 0 : q;
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(on ? Ui.SEL : 0); g.setCornerRadii(new float[]{x, x, y, y, y, y, x, x});
            t.setBackground(g); t.setSelected(on); t.setTextColor(on ? Ui.TEXT : Ui.DIM); t.setTypeface(Ui.font(this, on)); } };
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i; TextView t = Ui.text(this, n[i], 16, Ui.DIM); t.setGravity(Gravity.CENTER); Ui.role(t);
            t.setOnClickListener(v -> { a.days ^= bit; paint.run(); refresh(); }); days.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1));
        }
        paint.run(); l.addView(days, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 16, 20, 12));

        // Плавное пробуждение
        LinearLayout k = Ui.part(this); k.addView(Ui.head(this, "Плавное пробуждение"));
        curve = new CurveView(this, a, wake(), 20);
        k.addView(curve, Ui.lp(this, Ui.MATCH, Ui.dp(this, 150), 0, -20, 16, -20, 0));
        listen = Ui.button(this, "Прослушать за 20 секунд", false, v -> {
            if (pre.on()) { pre.stop(); return; }
            pre.start(a, true, p -> { curve.mark = p; curve.invalidate(); listen.setText(p < 0 ? "Прослушать за 20 секунд" : "Остановить"); });
        });
        gap(k, listen, 14);
        gap(k, Ui.slider(this, "Начинать заранее", 0, 60, 5, a.rampMin, v -> v == 0 ? "сразу" : "за " + v + " мин", v -> { a.rampMin = v; refresh(); }), 18);
        gap(k, Ui.text(this, "Как нарастает", 17, Ui.TEXT), 8);
        gap(k, Ui.chips(this, new String[]{"Долго тихо", "Ровно", "Быстрее"}, a.curve, i -> { a.curve = i; curve.invalidate(); }), 8);
        gap(k, Ui.text(this, "С какой громкости начать", 17, Ui.TEXT), 16);
        int[] db = {-54, -44, -34};
        gap(k, Ui.chips(this, new String[]{"Едва слышно", "Очень тихо", "Тихо"}, a.startDb <= -54 ? 0 : a.startDb <= -44 ? 1 : 2, i -> { a.startDb = db[i]; curve.invalidate(); }), 8);
        gap(k, Ui.slider(this, "Громкость к подъёму", 10, 100, 5, a.volume, v -> v + "%", v -> a.volume = v), 18);
        l.addView(k);

        k = Ui.part(this); k.addView(Ui.head(this, "Звук"));
        sounds = Ui.col(this); gap(k, sounds, 6); fillSounds(); l.addView(k);

        k = Ui.part(this); k.addView(Ui.head(this, "Помощь в пробуждении"));
        gap(k, Ui.toggle(this, "Рассвет на экране", "Экран медленно светлеет от тёмно-красного до яркого. Положите телефон экраном вверх и на зарядку", a.light, x -> a.light = x), 6);
        gap(k, Ui.toggle(this, "Фонарик", "Включится в момент подъёма", a.torch, x -> a.torch = x), 0);
        gap(k, Ui.toggle(this, "Громче, если не просыпаюсь", "Через минуту после подъёма звук станет расти до максимума", a.boost, x -> a.boost = x), 0);
        l.addView(k);

        k = Ui.part(this); k.addView(Ui.head(this, "Часы Garmin"));
        gap(k, Ui.toggle(this, "Лёгкий сон по часам", "Если часы заметят движение и более частый пульс, тихий звук начнётся раньше. Подъём не позже назначенного", a.smart, x -> a.smart = x), 6);
        gap(k, Ui.slider(this, "Искать заранее", 10, 60, 5, a.smartMin, v -> "за " + v + " мин", v -> a.smartMin = v), 8);
        l.addView(k);

        k = Ui.part(this); k.addView(Ui.head(this, "Чтобы не проспать"));
        gap(k, Ui.text(this, "Как выключать", 17, Ui.TEXT), 12);
        gap(k, Ui.chips(this, new String[]{"Удержать", "Примеры", "Потрясти", "Числа"}, a.task, i -> a.task = i), 8);
        gap(k, Ui.toggle(this, "Проверка через 5 минут", "Спросит, встали ли вы. Без ответа зазвонит снова", a.check, x -> a.check = x), 10);
        gap(k, Ui.slider(this, "Отложить можно", 0, 6, 1, a.snoozeMax, v -> v == 0 ? "нельзя" : v == 1 ? "1 раз" : v < 5 ? v + " раза" : v + " раз", v -> a.snoozeMax = v), 10);
        gap(k, Ui.slider(this, "Откладывать на", 1, 20, 1, a.snoozeMin, v -> v + " мин", v -> a.snoozeMin = v), 6);
        l.addView(k);

        k = Ui.part(this); k.addView(Ui.head(this, "Название"));
        label = new EditText(this); label.setText(a.label); label.setHint("Например, Работа"); label.setTextColor(Ui.TEXT); label.setHintTextColor(Ui.DIM);
        label.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); label.setSingleLine(); label.setTypeface(Ui.font(this, false)); label.setTextSize(18); label.setMinHeight(Ui.dp(this, 48));
        gap(k, label, 4); l.addView(k);
        test = Ui.button(this, "Проверить: будильник через минуту", false, v -> testRun());
        l.addView(test, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 0, 20, 12));
        if (a.id > 0) {
            TextView del = Ui.button(this, "Удалить будильник", false, v -> new AlertDialog.Builder(this).setMessage("Удалить будильник на " + a.time() + "?")
                .setPositiveButton("Удалить", (d, w) -> { MainActivity.release(this, a.id); Scheduler.cancel(this, a.id); Store.delete(this, a.id); Scheduler.all(this); finish(); })
                .setNegativeButton("Оставить", null).show());
            del.setTextColor(Ui.PINK); l.addView(del, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 0, 20, 12));
        }
        root.addView(Ui.button(this, "Сохранить", true, v -> save()), Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 20, 12, 20, 16));
        setContentView(root); refresh();
        root.setFocusableInTouchMode(true); root.requestFocus();
    }

    private void fillSounds() {
        sounds.removeAllViews();
        for (int i = 0; i <= Songs.RES.length + Synth.IDS.length; i++) {
            final int n = i - Songs.RES.length; final boolean own = n == Synth.IDS.length; final String id = own ? "file" : n < 0 ? Songs.IDS.get(i) : Synth.IDS[n];
            if (n == 0) gap(sounds, Ui.text(this, "Звуки природы и свой файл", 15, Ui.DIM), 16);
            boolean on = a.sound.equals(id);
            LinearLayout r = Ui.row(this); r.setMinimumHeight(Ui.dp(this, 52)); r.setBackground(Ui.tap(this, 0, 12)); Ui.role(r); r.setSelected(on);
            LinearLayout t = Ui.col(this);
            t.addView(Ui.text(this, own ? "Своя мелодия" : n < 0 ? Songs.NAMES[i] : Synth.NAMES[n], 17, Ui.TEXT));
            if (n < 0) t.addView(Ui.text(this, Songs.WHO[i], 15, Ui.DIM));
            if (own && !a.uriName.isEmpty()) t.addView(Ui.text(this, a.uriName, 15, Ui.DIM));
            r.addView(t, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
            if (on) r.addView(Ui.icon(this, R.drawable.ic_check, Ui.ACC, "Выбрано", null));
            r.setOnClickListener(v -> {
                if (own) { pre.stop(); startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE), 1); return; }
                boolean same = a.sound.equals(id) && pre.on(); a.sound = id; fillSounds();
                if (same) pre.stop(); else pre.start(a, false, p -> { });
            });
            sounds.addView(r);
        }
    }

    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (r != RESULT_OK || d == null || d.getData() == null) return;
        Uri u = d.getData();
        try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (SecurityException e) { Toast.makeText(this, "Этот файл нельзя открыть надолго. Выберите файл из памяти телефона", Toast.LENGTH_LONG).show(); return; }
        a.uri = u.toString(); a.uriName = "Файл"; a.sound = "file";
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) a.uriName = c.getString(0);
        } catch (RuntimeException ignored) { }
        fillSounds(); pre.start(a, false, p -> { });
    }

    private void testRun() {
        pre.stop();
        Alarm t = Alarm.from(a.json()); long now = System.currentTimeMillis();
        t.id = 0; t.days = 0; t.exactAt = now + 60_000; t.savedAt = now - 60_000; t.doneUntil = 0; t.enabled = true; t.rampMin = 1; t.label = "Проверка"; t.check = false;
        Store.save(this, t); Scheduler.all(this);
        Toast.makeText(this, "Заблокируйте телефон: звук начнёт нарастать, а через минуту зазвонит", Toast.LENGTH_LONG).show();
    }

    private void save() {
        pre.stop();
        a.label = label.getText().toString().trim(); a.enabled = true; a.exactAt = 0; a.doneUntil = 0;
        if (a.id > 0) MainActivity.release(this, a.id);
        a.savedAt = System.currentTimeMillis();
        Store.save(this, a); Store.obj(this, "last", a.json()); Scheduler.all(this);
        Toast.makeText(this, "Подъём через " + Scheduler.until(a.nextWake(a.savedAt)), Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override protected void onStop() { super.onStop(); pre.stop(); }
}
