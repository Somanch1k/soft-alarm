package ru.softalarm;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** Будильник наоборот: звук для засыпания, который постепенно стихает и выключается. */
public class SleepService extends Service {
    static volatile String playing; static volatile long until;
    private Player player; private PowerManager.WakeLock wl;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String snd = i == null ? null : i.getStringExtra("sound");
        if (snd == null) { stopSelf(); return START_NOT_STICKY; }
        long len = i.getIntExtra("min", 30) * 60_000L, from = System.currentTimeMillis();
        until = from + len; playing = snd;
        PendingIntent stop = PendingIntent.getService(this, 9, new Intent(this, SleepService.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = Notes.base(this, Notes.CH_SLEEP).setContentTitle("Звук для засыпания").setContentText("Стихнет к " + Scheduler.hm(until))
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null, "Выключить", stop).build()).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(Notes.SLEEP, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(Notes.SLEEP, n);
        if (player != null) player.stop();
        if (wl == null) wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "softalarm:sleep");
        wl.acquire(len + 5000);
        final long end = until;
        player = new Player(this, snd, null, AudioAttributes.USAGE_MEDIA, new Player.Level() {
            @Override public float progress() { return 0.2f; }
            @Override public float gain() {
                float left = Math.max(0, (end - System.currentTimeMillis()) / (float) len);
                return left <= 0 ? 0 : Alarm.gain(-6 - 44 * (1 - left) * (1 - left));
            }
        });
        h.removeCallbacksAndMessages(null);
        h.postDelayed(this::stopSelf, len);
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (player != null) player.stop();
        if (wl != null && wl.isHeld()) wl.release();
        playing = null;
        super.onDestroy();
    }
}
