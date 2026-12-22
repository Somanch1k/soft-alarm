package ru.softalarm;

import android.content.Context;
import android.media.AudioManager;

/** Временно ставит системную громкость будильника и потом возвращает как было. */
class Volume {
    static void set(Context c, int percent) {
        AudioManager am = c.getSystemService(AudioManager.class);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
        if (!Store.prefs(c).contains("savedVol"))
            Store.prefs(c).edit().putInt("savedVol", am.getStreamVolume(AudioManager.STREAM_ALARM)).commit();
        put(am, Math.max(1, (int) Math.ceil(percent / 100.0 * max)));
    }

    static void louder(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        put(am, Math.min(am.getStreamMaxVolume(AudioManager.STREAM_ALARM), am.getStreamVolume(AudioManager.STREAM_ALARM) + 1));
    }

    static void restore(Context c) {
        int v = Store.prefs(c).getInt("savedVol", -1);
        if (v < 0) return;
        put(c.getSystemService(AudioManager.class), v);
        Store.prefs(c).edit().remove("savedVol").commit();
    }

    private static void put(AudioManager am, int v) {
        try { am.setStreamVolume(AudioManager.STREAM_ALARM, v, 0); }
        catch (SecurityException e) { android.util.Log.w("SoftAlarm", "volume", e); }
    }
}
