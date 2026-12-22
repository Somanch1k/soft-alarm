package ru.softalarm;

import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** Работает только в окне поиска: слушает часы и ждёт лёгкий сон. Обычный будильник от неё не зависит. */
public class LinkService extends Service {
    static volatile long wake, from; static volatile int id;
    private PowerManager.WakeLock wl; private final Handler h = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int sid) {
        android.app.Notification n = Notes.base(this, Notes.CH_SOFT).setContentTitle("Ищу лёгкий сон").setContentText("Слушаю часы, чтобы разбудить в удобный момент")
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 34) {
            try { startForeground(Notes.LINK, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED); }
            catch (RuntimeException e) { startForeground(Notes.LINK, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); }
        } else if (Build.VERSION.SDK_INT >= 29) startForeground(Notes.LINK, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(Notes.LINK, n);
        long w = i == null ? 0 : i.getLongExtra("wake", 0); Alarm a = i == null ? null : Store.find(this, i.getIntExtra("id", 0));
        if (a == null || !valid(a, w)) { stopSelf(); return START_NOT_STICKY; }
        id = a.id; wake = w; from = a.rampStart(w) - a.smartMin * 60_000L;
        if (wl == null) wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "softalarm:link");
        wl.acquire(3 * 3600_000L); Link.hold(this, "night"); h.removeCallbacks(tick); h.post(tick);
        return START_REDELIVER_INTENT;
    }

    private static boolean valid(Alarm a, long w) {
        long now = System.currentTimeMillis();
        return a.enabled && a.smart && a.nextWake(now) == w && now < a.rampStart(w) && !RingService.running;
    }

    private final Runnable tick = new Runnable() { @Override public void run() {
        Alarm a = Store.find(LinkService.this, id); if (a == null || !valid(a, wake)) { stopSelf(); return; }
        check(LinkService.this); h.postDelayed(this, 20_000);
    }};

    /** Вызывается и по таймеру, и сразу после новых данных с часов. */
    static synchronized void check(Context c) {
        long now = System.currentTimeMillis(); if (wake == 0 || now < from || RingService.running) return;
        if (!Phase.light(Link.night(c), (int) (now / 60_000))) return;
        Intent x = new Intent(c, RingService.class).setAction(RingService.EARLY).putExtra("id", id).putExtra("wake", wake);
        wake = 0; c.startForegroundService(x);
    }

    @Override public void onDestroy() { wake = 0; h.removeCallbacks(tick); if (wl != null && wl.isHeld()) wl.release(); Link.release("night"); super.onDestroy(); }
}
