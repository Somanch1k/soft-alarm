package ru.softalarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import org.json.JSONObject;
import java.util.Calendar;

/**
 * Ставит два системных будильника на каждое срабатывание: начало тихой фазы и сам подъём.
 * Второй страхует первый: даже если систему что-то остановит посреди фазы, в нужное время звонок будет.
 */
public class Scheduler {
    static final String RING = "ru.softalarm.RING", CHECK = "ru.softalarm.CHECK", BED = "ru.softalarm.BED", LINK = "ru.softalarm.LINK";
    private static final int RAMP = 0, WAKE = 1;

    static PendingIntent pi(Context c, String action, int code, Intent extra) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action);
        if (extra != null) i.putExtras(extra);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent open(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    }

    static void exact(Context c, long at, PendingIntent p, boolean clock) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            if (clock) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(c)), p);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException e) {
            // Android 12: точные будильники запретили вручную
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        }
    }

    static void cancel(Context c, int id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, RING, id * 2 + RAMP, null));
        am.cancel(pi(c, RING, id * 2 + WAKE, null));
        am.cancel(pi(c, LINK, id, null));
    }

    static void all(Context c) {
        long now = System.currentTimeMillis();
        JSONObject s = Store.obj(c, "session");
        int busy = s == null ? -1 : s.optInt("id");
        for (Alarm a : Store.alarms(c)) {
            cancel(c, a.id);
            if (a.id == busy) continue;
            long wake = a.nextWake(now);
            if (wake == 0) {
                if (a.enabled && a.exactAt > 0) Store.delete(c, a.id);
                else if (a.enabled && a.days == 0) { a.enabled = false; Store.save(c, a); }
                continue;
            }
            Intent x = new Intent().putExtra("id", a.id).putExtra("wake", wake);
            long ramp = a.rampStart(wake);
            // Незадолго до окна поиска начинаем слушать часы
            if (a.smart && ramp > now && s == null) exact(c, Math.max(ramp - (a.smartMin + 2) * 60_000L, now + 1000), pi(c, LINK, a.id, x), false);
            if (ramp < wake) exact(c, Math.max(ramp, now + 1000), pi(c, RING, a.id * 2 + RAMP, x), false);
            exact(c, Math.max(wake, now + 1500), pi(c, RING, a.id * 2 + WAKE, x), true);
        }
        if (s != null) {
            // Идущий или отложенный звонок: ближайшая точка, где он обязан звучать
            long at = Math.max(s.optLong("snoozedUntil"), s.optLong("rampEnd"));
            if (s.optLong("snoozedUntil") > 0) at = s.optLong("snoozedUntil");
            Intent x = new Intent().putExtra("id", busy).putExtra("wake", s.optLong("wake"));
            if (at > now || !RingService.running) exact(c, Math.max(at, now + 1000), pi(c, RING, busy * 2 + WAKE, x), true);
        }
        JSONObject k = Store.obj(c, "check");
        if (k != null) exact(c, Math.max(k.optLong("at"), now + 1000), pi(c, CHECK, 1, null), false);
        bedtime(c, now);
    }

    static void bedtime(Context c, long now) {
        PendingIntent p = pi(c, BED, 2, null);
        c.getSystemService(AlarmManager.class).cancel(p);
        if (!Store.prefs(c).getBoolean("bedOn", false)) return;
        long at = bedAt(c, now);
        if (at > now) exact(c, at, p, false);
    }

    /** Когда напомнить: до ближайшего подъёма не раньше чем за сон + полчаса на сборы. */
    static long bedAt(Context c, long now) {
        long lead = (Store.prefs(c).getInt("sleepGoal", 480) + 30) * 60_000L, best = 0;
        for (Alarm a : Store.alarms(c)) {
            if (!a.enabled || a.exactAt > 0) continue;
            long w = a.nextWake(now);
            if (w > 0 && w - lead <= now) { Alarm b = Alarm.from(a.json()); b.doneUntil = w; w = b.days == 0 ? 0 : b.nextWake(now); }
            if (w - lead > now && (best == 0 || w - lead < best)) best = w - lead;
        }
        return best;
    }

    static Alarm nearest(Context c) {
        long now = System.currentTimeMillis(), best = Long.MAX_VALUE; Alarm r = null;
        for (Alarm a : Store.alarms(c)) { long w = a.nextWake(now); if (w > now && w < best) { best = w; r = a; } }
        return r;
    }

    static String until(long at) {
        long m = Math.max(1, (at - System.currentTimeMillis() + 59_999) / 60_000), d = m / 1440, h = m / 60 % 24;
        m %= 60;
        StringBuilder b = new StringBuilder();
        if (d > 0) b.append(d).append(" д ");
        if (h > 0) b.append(h).append(" ч ");
        if (m > 0 && d == 0) b.append(m).append(" мин");
        return b.toString().trim();
    }

    static String hm(long t) {
        Calendar x = Calendar.getInstance(); x.setTimeInMillis(t);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", x.get(Calendar.HOUR_OF_DAY), x.get(Calendar.MINUTE));
    }
}
