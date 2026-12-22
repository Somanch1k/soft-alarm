package ru.softalarm;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Хранилище. Лежит в области, доступной до первой разблокировки: будильник сработает и после ночной перезагрузки. */
public class Store {
    static SharedPreferences prefs(Context c) {
        return c.createDeviceProtectedStorageContext().getSharedPreferences("softalarm", Context.MODE_PRIVATE);
    }

    static synchronized List<Alarm> alarms(Context c) {
        List<Alarm> r = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("alarms", "[]"));
            for (int i = 0; i < a.length(); i++) r.add(Alarm.from(a.getJSONObject(i)));
        } catch (JSONException e) { android.util.Log.e("SoftAlarm", "alarms", e); }
        r.sort((x, y) -> x.hour * 60 + x.minute - y.hour * 60 - y.minute);
        return r;
    }

    private static void write(Context c, List<Alarm> l) {
        JSONArray a = new JSONArray();
        for (Alarm x : l) a.put(x.json());
        prefs(c).edit().putString("alarms", a.toString()).commit();
    }

    static Alarm find(Context c, int id) {
        for (Alarm a : alarms(c)) if (a.id == id) return a;
        return null;
    }

    static synchronized void save(Context c, Alarm a) {
        List<Alarm> l = alarms(c);
        if (a.id == 0) {
            a.id = prefs(c).getInt("nextId", 1);
            prefs(c).edit().putInt("nextId", a.id + 1).commit();
        }
        l.removeIf(x -> x.id == a.id);
        l.add(a);
        write(c, l);
    }

    static synchronized void delete(Context c, int id) {
        List<Alarm> l = alarms(c);
        l.removeIf(x -> x.id == id);
        write(c, l);
    }

    /** Отмечает срабатывание обработанным; разовые выключает, короткий сон удаляет. */
    static void done(Context c, int id, long wakeAt) {
        Alarm a = find(c, id);
        if (a == null) return;
        if (a.exactAt > 0) { delete(c, id); return; }
        // Будильник успели изменить, пока он звонил: новое срабатывание не трогаем
        if (a.savedAt >= wakeAt) return;
        a.doneUntil = Math.max(a.doneUntil, wakeAt);
        if (a.days == 0) a.enabled = false;
        save(c, a);
    }

    static JSONObject obj(Context c, String key) {
        String s = prefs(c).getString(key, null);
        try { return s == null ? null : new JSONObject(s); } catch (JSONException e) { return null; }
    }

    static void obj(Context c, String key, JSONObject o) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (o == null) e.remove(key); else e.putString(key, o.toString());
        e.commit();
    }

    static JSONArray history(Context c) {
        try { return new JSONArray(prefs(c).getString("history", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    static void history(Context c, JSONArray a) {
        while (a.length() > 120) a.remove(0);
        prefs(c).edit().putString("history", a.toString()).commit();
    }
}
