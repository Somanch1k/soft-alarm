package ru.softalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

/** Каналы и номера уведомлений. */
class Notes {
    static final int SOFT = 1, RING = 2, CHECK = 3, BED = 4, SLEEP = 5, MISSED = 6, LINK = 7;
    static final String CH_RING = "ring", CH_SOFT = "soft", CH_CHECK = "check", CH_BED = "bed", CH_SLEEP = "sleep";

    static Notification.Builder base(Context c, String ch) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        make(nm, CH_RING, "Звонок будильника", NotificationManager.IMPORTANCE_HIGH, false);
        make(nm, CH_SOFT, "Плавное начало", NotificationManager.IMPORTANCE_LOW, false);
        make(nm, CH_CHECK, "Проверка после подъёма", NotificationManager.IMPORTANCE_HIGH, true);
        make(nm, CH_BED, "Напоминание о сне", NotificationManager.IMPORTANCE_DEFAULT, true);
        make(nm, CH_SLEEP, "Звуки для засыпания", NotificationManager.IMPORTANCE_LOW, false);
        return new Notification.Builder(c, ch).setSmallIcon(R.drawable.ic_alarm).setColor(0xFFFFB27A);
    }

    private static void make(NotificationManager nm, String id, String name, int imp, boolean sound) {
        NotificationChannel ch = new NotificationChannel(id, name, imp);
        if (!sound) { ch.setSound(null, null); ch.enableVibration(false); }
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }
}
