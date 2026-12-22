package ru.softalarm;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import org.json.JSONException;
import org.json.JSONObject;

public class AlarmReceiver extends BroadcastReceiver {
    static final String AWAKE = "ru.softalarm.AWAKE";
    static final long CHECK_WAIT = 3 * 60_000L;

    @Override public void onReceive(Context c, Intent i) {
        String act = String.valueOf(i.getAction());
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        switch (act) {
            case Scheduler.RING:
                c.startForegroundService(new Intent(c, RingService.class).setAction(RingService.START).putExtras(i));
                break;
            case Scheduler.LINK:
                if (LinkService.wake != i.getLongExtra("wake", 0)) c.startForegroundService(new Intent(c, LinkService.class).putExtras(i));
                break;
            case AWAKE:
                Store.obj(c, "check", null);
                nm.cancel(Notes.CHECK);
                Scheduler.all(c);
                break;
            case Scheduler.CHECK:
                JSONObject k = Store.obj(c, "check");
                if (k == null) return;
                if (k.optBoolean("asked")) {
                    // Не ответили: будим ещё раз
                    nm.cancel(Notes.CHECK);
                    c.startForegroundService(new Intent(c, RingService.class).setAction(RingService.AGAIN));
                    return;
                }
                try { k.put("asked", true).put("at", System.currentTimeMillis() + CHECK_WAIT); } catch (JSONException e) { return; }
                Store.obj(c, "check", k);
                PendingIntent yes = Scheduler.pi(c, AWAKE, 3, null);
                nm.notify(Notes.CHECK, Notes.base(c, Notes.CH_CHECK).setContentTitle("Вы уже встали?")
                    .setContentText("Если не ответить за 3 минуты, будильник зазвонит снова")
                    .setContentIntent(yes).setAutoCancel(true)
                    .addAction(new Notification.Action.Builder(null, "Да, я не сплю", yes).build()).build());
                Scheduler.exact(c, k.optLong("at"), Scheduler.pi(c, Scheduler.CHECK, 1, null), false);
                break;
            case Scheduler.BED:
                Alarm a = Scheduler.nearest(c);
                if (a != null) nm.notify(Notes.BED, Notes.base(c, Notes.CH_BED).setContentTitle("Пора готовиться ко сну")
                    .setContentText("Подъём в " + a.time() + ", через " + Scheduler.until(a.nextWake(System.currentTimeMillis())))
                    .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                    .setAutoCancel(true).build());
                Scheduler.bedtime(c, System.currentTimeMillis() + 60_000);
                break;
        }
    }
}
