package ru.softalarm;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Весь звонок: тихая фаза, подъём, «ещё немного», выключение.
 * Состояние («session») хранится на диске, поэтому после сбоя или перезагрузки звонок продолжается.
 */
public class RingService extends Service {
    static final String START = "start", EARLY = "early", AGAIN = "again", SNOOZE = "snooze", DISMISS = "dismiss", ABORT = "abort";
    private static final long GIVE_UP = 30 * 60_000L, SNOOZE_RAMP = 45_000L;

    static volatile boolean running;
    /** Пока человек решает задание, звук тише. */
    static volatile long taskUntil;

    private final Handler h = new Handler(Looper.getMainLooper());
    private JSONObject s;
    private Alarm a;
    private Player player;
    private PowerManager.WakeLock wl;
    private AudioFocusRequest focus;
    private AudioManager am;
    private boolean loud, torchOn, shown;
    private int boosts, ticks;
    private volatile long rampStart, rampEnd;
    private volatile boolean call;

    static void send(Context c, String action) {
        c.startForegroundService(new Intent(c, RingService.class).setAction(action));
    }

    static float progress(JSONObject s) {
        long b = s.optLong("rampStart"), e = s.optLong("rampEnd"), n = System.currentTimeMillis();
        return e <= b || n >= e ? 1 : Math.max(0, (n - b) / (float) (e - b));
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() { am = getSystemService(AudioManager.class); }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (s == null) {
            s = Store.obj(this, "session");
            if (s != null) a = Alarm.from(s.optJSONObject("alarm"));
        }
        shown = false;
        String act = i == null ? null : i.getAction();
        try {
            if (START.equals(act)) start(i.getIntExtra("id", 0), i.getLongExtra("wake", 0));
            else if (EARLY.equals(act)) early(i.getIntExtra("id", 0), i.getLongExtra("wake", 0));
            else if (AGAIN.equals(act)) again();
            else if (SNOOZE.equals(act)) { if (s != null) snooze(); }
            else if (DISMISS.equals(act)) { if (s != null) finish("off"); }
            else if (ABORT.equals(act)) { if (s != null) finish(null); }
            else if (s != null && s.optLong("snoozedUntil") == 0) ring();
        } catch (JSONException e) { throw new RuntimeException(e); }
        // Система требует уведомление после каждого запуска. Пустое заранее не показываем:
        // Android не открывает экран поверх блокировки при обновлении уже показанного уведомления.
        if (!shown) foreground();
        if (player == null) quit();
        return player == null ? START_NOT_STICKY : START_STICKY;
    }

    private void start(int id, long wake) throws JSONException {
        long now = System.currentTimeMillis();
        if (s != null) {
            if (s.optInt("id") == id) {
                if (s.optLong("snoozedUntil") > now + 2000) return;
                if (player == null) { resume(now); ring(); }
                return;
            }
            boolean snoozed = s.optLong("snoozedUntil") > 0;
            // Другой будильник подождёт: Scheduler включит его, как только закончится этот
            if (!snoozed && wake >= s.optLong("wake")) return;
            if (snoozed) Store.done(this, s.optInt("id"), s.optLong("wake"));
            hush();
            s = null;
            Store.obj(this, "session", null);
        }
        Alarm n = Store.find(this, id);
        if (n == null || !n.enabled || wake <= n.doneUntil) return;
        a = n;
        s = new JSONObject().put("id", id).put("wake", wake).put("rampStart", Math.min(n.rampStart(wake), wake))
            .put("rampEnd", wake).put("snoozes", 0).put("snoozedUntil", 0).put("alarm", n.json());
        // Сработал только страховочный звонок: не бьём сразу полной громкостью
        if (now >= wake - 5000) s.put("rampStart", now).put("rampEnd", now + 15_000);
        ring();
        Scheduler.all(this);
    }

    /** Часы заметили лёгкий сон: начинаем тихую фазу раньше обычного, но подъём не позже назначенного. */
    private void early(int id, long wake) throws JSONException {
        Alarm n = Store.find(this, id);
        long now = System.currentTimeMillis();
        if (s != null || n == null || !n.enabled || wake <= n.doneUntil || now >= wake - 60_000) return;
        a = n;
        long len = Math.max(1, Math.min(15, n.rampMin)) * 60_000L;
        s = new JSONObject().put("id", id).put("wake", wake).put("rampStart", now).put("rampEnd", Math.min(now + len, wake))
            .put("snoozes", 0).put("snoozedUntil", 0).put("alarm", n.json()).put("smart", true);
        ring();
        Scheduler.all(this);
    }

    private void resume(long now) throws JSONException {
        if (s.optLong("snoozedUntil") == 0) return;
        s.put("snoozedUntil", 0).put("rampStart", now).put("rampEnd", now + SNOOZE_RAMP);
    }

    private void again() throws JSONException {
        JSONObject k = Store.obj(this, "check");
        if (k == null) return;
        Store.obj(this, "check", null);
        if (s != null) return;
        long now = System.currentTimeMillis();
        a = Alarm.from(k.getJSONObject("alarm"));
        s = new JSONObject().put("id", a.id).put("wake", k.optLong("wake")).put("rampStart", now).put("rampEnd", now + SNOOZE_RAMP)
            .put("snoozes", 0).put("snoozedUntil", 0).put("alarm", a.json()).put("again", true);
        ring();
    }

    private void ring() {
        Store.obj(this, "session", s);
        stopService(new Intent(this, SleepService.class));
        Link.hold(this, "ring");
        running = true; loud = false; boosts = 0; ticks = 0; taskUntil = 0;
        rampStart = s.optLong("rampStart"); rampEnd = s.optLong("rampEnd");
        if (wl == null) wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "softalarm:ring");
        wl.acquire(3 * 3600_000L);
        Volume.set(this, a.volume);
        foreground();
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(at)
            .setOnAudioFocusChangeListener(x -> { }).build();
        final int curve = a.curve, db = a.startDb;
        if (player != null) player.stop();
        player = new Player(this, a.sound, a.uri, AudioAttributes.USAGE_ALARM, new Player.Level() {
            @Override public float progress() {
                long n = System.currentTimeMillis();
                return n >= rampEnd ? 1 : Math.max(0, (n - rampStart) / (float) Math.max(1, rampEnd - rampStart));
            }
            @Override public float gain() {
                float g = Alarm.gain(Alarm.db(progress(), curve, db));
                if (call) g *= 0.05f;
                return System.currentTimeMillis() < taskUntil ? g * 0.3f : g;
            }
        });
        h.removeCallbacks(tick);
        h.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (s == null || player == null) return;
            long now = System.currentTimeMillis();
            call = am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION;
            float p = progress(s);
            if (now >= rampEnd && !loud) {
                loud = true;
                am.requestAudioFocus(focus); // чужую музыку глушим только к самому подъёму
                foreground();
                if (a.torch) torch(true);
            }
            if (a.vibrate && !call && ticks % 2 == 0 && p > 0.8f && now > taskUntil) {
                int amp = loud ? 255 : (int) (20 + (p - 0.8f) * 5 * 120);
                getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(loud ? 600 : 180, amp),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            }
            if (a.boost && loud && now - rampEnd > (boosts + 2) * 30_000L) { boosts++; Volume.louder(RingService.this); }
            if (now - rampEnd > GIVE_UP) { finish("missed"); quit(); return; }
            if (ticks++ % 60 == 0) Scheduler.all(RingService.this);
            h.postDelayed(this, 1000);
        }
    };

    private void snooze() throws JSONException {
        if (s.optLong("snoozedUntil") > 0) return;
        if (s.optInt("snoozes") >= a.snoozeMax) return;
        s.put("snoozes", s.optInt("snoozes") + 1).put("snoozedUntil", System.currentTimeMillis() + a.snoozeMin * 60_000L);
        Store.obj(this, "session", s);
        hush();
        Scheduler.all(this);
    }

    /** how: off, missed или null (будильник изменили, в журнал не пишем). */
    private void finish(String how) {
        long now = System.currentTimeMillis(), wake = s.optLong("wake");
        boolean again = s.optBoolean("again");
        hush();
        Store.obj(this, "session", null);
        try {
            if (how != null && !again) {
                Store.done(this, a.id, wake);
                JSONArray hist = Store.history(this);
                hist.put(new JSONObject().put("wake", wake).put("at", now).put("snoozes", s.optInt("snoozes"))
                    .put("ramp", a.rampMin).put("smart", s.optBoolean("smart")).put("sound", a.sound).put("missed", how.equals("missed")));
                Store.history(this, hist);
            }
            if ("off".equals(how) && a.check && !again)
                Store.obj(this, "check", new JSONObject().put("at", now + 5 * 60_000L).put("wake", wake).put("alarm", a.json()));
        } catch (JSONException e) { throw new RuntimeException(e); }
        if ("missed".equals(how)) getSystemService(NotificationManager.class).notify(Notes.MISSED,
            Notes.base(this, Notes.CH_CHECK).setContentTitle("Будильник остался без ответа")
                .setContentText("Звонил полчаса после " + Scheduler.hm(wake)).setAutoCancel(true).build());
        Scheduler.cancel(this, a.id);
        s = null;
        Scheduler.all(this);
    }

    /** Останавливает звук, свет и вибрацию. */
    private void hush() {
        h.removeCallbacks(tick);
        if (player != null) { player.stop(); player = null; }
        getSystemService(Vibrator.class).cancel();
        torch(false);
        if (focus != null) am.abandonAudioFocusRequest(focus);
        Volume.restore(this);
        if (wl != null && wl.isHeld()) wl.release();
        running = false; loud = false;
        Link.release("ring");
    }

    private void quit() {
        stopForeground(STOP_FOREGROUND_REMOVE);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.cancel(Notes.RING);
        if (s != null && s.optLong("snoozedUntil") > 0) nm.notify(Notes.SOFT, note(Notes.CH_SOFT)
            .setContentTitle("Ещё немного сна").setContentText("Зазвонит в " + Scheduler.hm(s.optLong("snoozedUntil")) + ". Нажмите, чтобы выключить").build());
        else nm.cancel(Notes.SOFT);
        stopSelf();
    }

    private void torch(boolean on) {
        if (on == torchOn) return;
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            for (String id : cm.getCameraIdList())
                if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    cm.setTorchMode(id, on); torchOn = on; return;
                }
        } catch (Exception e) { android.util.Log.w("SoftAlarm", "torch", e); torchOn = false; }
    }

    private Notification.Builder note(String ch) {
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, RingActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        return Notes.base(this, ch).setContentIntent(open).setOngoing(true).setCategory(Notification.CATEGORY_ALARM).setShowWhen(false);
    }

    private void foreground() {
        shown = true;
        boolean live = s != null && s.optLong("snoozedUntil") == 0;
        boolean full = live && (loud || a.light) && !RingActivity.visible;
        Notification.Builder b = note(full ? Notes.CH_RING : Notes.CH_SOFT);
        if (!live) b.setContentTitle("Будильник");
        else {
            b.setContentTitle(loud ? "Пора вставать" : "Мягко бужу к " + Scheduler.hm(s.optLong("rampEnd")));
            if (!a.label.isEmpty()) b.setContentText(a.label);
            if (full) b.setFullScreenIntent(PendingIntent.getActivity(this, 2, new Intent(this, RingActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE), true);
            if (loud && s.optInt("snoozes") < a.snoozeMax) b.addAction(new Notification.Action.Builder(null, "Ещё " + a.snoozeMin + " мин",
                PendingIntent.getForegroundService(this, 3, new Intent(this, RingService.class).setAction(SNOOZE), PendingIntent.FLAG_IMMUTABLE)).build());
        }
        int id = loud ? Notes.RING : Notes.SOFT;
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 34) {
            try { startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED); }
            catch (RuntimeException e) { startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); }
        } else if (Build.VERSION.SDK_INT >= 29) startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(id, n);
        if (loud) getSystemService(NotificationManager.class).cancel(Notes.SOFT);
    }

    @Override public void onDestroy() { if (player != null) hush(); super.onDestroy(); }
}
