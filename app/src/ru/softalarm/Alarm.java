package ru.softalarm;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.Calendar;

/** Один будильник и расчёт его ближайшего срабатывания. */
public class Alarm {
    /** Насколько опоздавший будильник (телефон был выключен) ещё имеет смысл включать. */
    static final long LATE_OK = 30 * 60_000L;

    static final int TASK_HOLD = 0, TASK_MATH = 1, TASK_SHAKE = 2, TASK_ORDER = 3;

    public int id;
    public boolean enabled = true;
    public int hour = 7, minute = 0;
    public int days = 0;               // бит 0 = понедельник
    public String label = "";
    public String sound = "musicbox";
    public String uri = "", uriName = "";
    public int rampMin = 30;
    public int startDb = -54;
    public int volume = 70;            // проценты громкости к моменту подъёма
    public int curve = 1;              // 0 дольше тихо, 1 ровно, 2 раньше громче
    public boolean light = true, vibrate = true, torch = false, boost = true, check = false;
    public int snoozeMin = 9, snoozeMax = 3;
    public int task = TASK_HOLD;
    public boolean smart = false;      // искать лёгкий сон по данным часов
    public int smartMin = 30;          // за сколько минут до тихой фазы начинать поиск
    public long exactAt = 0;           // для короткого сна: точный момент подъёма
    public long savedAt = 0;           // когда будильник включили или сохранили
    public long doneUntil = 0;         // срабатывания до этого момента уже обработаны

    public JSONObject json() {
        try {
            return new JSONObject().put("id", id).put("enabled", enabled).put("hour", hour).put("minute", minute)
                .put("days", days).put("label", label).put("sound", sound).put("uri", uri).put("uriName", uriName)
                .put("rampMin", rampMin).put("startDb", startDb).put("volume", volume).put("curve", curve)
                .put("light", light).put("vibrate", vibrate).put("torch", torch).put("boost", boost).put("check", check)
                .put("snoozeMin", snoozeMin).put("snoozeMax", snoozeMax).put("task", task).put("smart", smart).put("smartMin", smartMin)
                .put("exactAt", exactAt).put("savedAt", savedAt).put("doneUntil", doneUntil);
        } catch (JSONException e) { throw new RuntimeException(e); }
    }

    public static Alarm from(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id"); a.enabled = o.optBoolean("enabled", true);
        a.hour = o.optInt("hour", 7); a.minute = o.optInt("minute"); a.days = o.optInt("days");
        a.label = o.optString("label"); a.sound = o.optString("sound", a.sound);
        a.uri = o.optString("uri"); a.uriName = o.optString("uriName");
        a.rampMin = o.optInt("rampMin", a.rampMin); a.startDb = o.optInt("startDb", a.startDb);
        a.volume = o.optInt("volume", a.volume); a.curve = o.optInt("curve", a.curve);
        a.light = o.optBoolean("light", a.light); a.vibrate = o.optBoolean("vibrate", a.vibrate);
        a.torch = o.optBoolean("torch"); a.boost = o.optBoolean("boost", true); a.check = o.optBoolean("check");
        a.snoozeMin = o.optInt("snoozeMin", a.snoozeMin); a.snoozeMax = o.optInt("snoozeMax", a.snoozeMax);
        a.task = o.optInt("task"); a.smart = o.optBoolean("smart"); a.smartMin = o.optInt("smartMin", a.smartMin); a.exactAt = o.optLong("exactAt");
        a.savedAt = o.optLong("savedAt"); a.doneUntil = o.optLong("doneUntil");
        return a;
    }

    /** Момент подъёма или 0, если срабатываний больше не будет. */
    public long nextWake(long now) {
        if (!enabled) return 0;
        long after = Math.max(savedAt, doneUntil);
        if (exactAt > 0) return exactAt > after && exactAt > now - LATE_OK ? exactAt : 0;
        if (days == 0) {
            // Разовый: первое такое время после сохранения, а не «завтра снова»
            if (doneUntil > savedAt) return 0;
            long t = occurrence(savedAt);
            return t > now - LATE_OK ? t : 0;
        }
        return occurrence(Math.max(after, now - LATE_OK));
    }

    private long occurrence(long after) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(after);
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 9; i++) {
            int bit = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if (c.getTimeInMillis() > after && (days == 0 || (days >> bit & 1) == 1)) return c.getTimeInMillis();
            c.add(Calendar.DAY_OF_MONTH, 1);
            // после перехода на летнее время час мог сдвинуться
            c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute);
        }
        return 0;
    }

    /** Начало тихой фазы. Если до подъёма мало времени, она занимает не больше половины остатка. */
    public long rampStart(long wake) {
        long want = wake - rampMin * 60_000L;
        return savedAt > 0 && savedAt < wake ? Math.max(want, savedAt + (wake - savedAt) / 2) : want;
    }

    /** Громкость в децибелах: 0 = полная выбранная громкость. Слух логарифмический, поэтому растим именно дБ. */
    public static float db(float p, int curve, int startDb) {
        p = Math.max(0, Math.min(1, p));
        double k = curve == 0 ? 1.7 : curve == 2 ? 0.6 : 1.0;
        return (float) (startDb * (1 - Math.pow(p, k)));
    }

    public static float gain(float db) { return (float) Math.pow(10, db / 20); }

    public String time() { return String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute); }

    public String daysText() {
        if (exactAt > 0) return "Короткий сон";
        if (days == 0) return "Один раз";
        if (days == 127) return "Каждый день";
        if (days == 31) return "По будням";
        if (days == 96) return "По выходным";
        String[] n = {"пн", "вт", "ср", "чт", "пт", "сб", "вс"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((days >> i & 1) == 1) b.append(b.length() > 0 ? ", " : "").append(n[i]);
        return b.toString();
    }
}
