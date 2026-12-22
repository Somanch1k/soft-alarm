package ru.softalarm;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.Looper;

/** Прослушивание: вся тихая фаза, сжатая до 20 секунд, на настоящей громкости будильника. */
class Preview {
    interface Tick { void at(float p); }
    static final long LEN = 20_000;
    private Player player; private final Handler h = new Handler(Looper.getMainLooper()); private Tick cb; private final Context c;

    Preview(Context c) { this.c = c; }
    boolean on() { return player != null; }

    void start(Alarm a, boolean full, Tick cb) {
        stop();
        if (RingService.running) return;
        this.cb = cb; long t0 = System.currentTimeMillis();
        Volume.set(c, a.volume);
        final int curve = a.curve, db = a.startDb; final long len = full ? LEN : 12_000;
        player = new Player(c, a.sound, a.uri, AudioAttributes.USAGE_ALARM, new Player.Level() {
            float t() { return Math.min(1, (System.currentTimeMillis() - t0) / (float) len); }
            @Override public float progress() { return full ? t() : 0.6f; }
            @Override public float gain() { return full ? Alarm.gain(Alarm.db(t(), curve, db)) : 0.4f; }
        });
        h.post(new Runnable() { @Override public void run() {
            float p = (System.currentTimeMillis() - t0) / (float) len;
            if (p > (full ? 1.15f : 1)) { stop(); return; }
            cb.at(Math.min(1, p)); h.postDelayed(this, 50);
        }});
    }

    void stop() {
        if (player == null) return;
        player.stop(); player = null; h.removeCallbacksAndMessages(null);
        if (!RingService.running) Volume.restore(c);
        if (cb != null) cb.at(-1);
    }
}
