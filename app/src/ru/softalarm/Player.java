package ru.softalarm;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.Log;

/** Играет синтез или файл в своём потоке, постоянно спрашивая нужную громкость. */
public class Player {
    interface Level { float gain(); float progress(); }

    private volatile boolean on = true;
    private final Thread th;

    Player(Context c, String sound, String uri, int usage, Level lv) {
        AudioAttributes at = new AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        th = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            if ("file".equals(sound) && uri != null && !uri.isEmpty()) file(c, uri, at, lv);
            // Файл удалён или ещё недоступен после перезагрузки: звучит встроенная мелодия
            while (on) {
                try { synth("file".equals(sound) ? "musicbox" : sound, at, lv); }
                catch (RuntimeException e) { Log.e("SoftAlarm", "audio", e); nap(1000); }
            }
        }, "sound");
        th.start();
    }

    private static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }

    private void file(Context c, String uri, AudioAttributes at, Level lv) {
        MediaPlayer mp = new MediaPlayer();
        boolean[] bad = {false};
        try {
            mp.setAudioAttributes(at);
            mp.setDataSource(c, Uri.parse(uri));
            mp.setLooping(true);
            mp.setOnErrorListener((m, w, e) -> bad[0] = true);
            mp.setVolume(0, 0);
            mp.prepare(); mp.start();
            int quiet = 0;
            while (on && !bad[0] && quiet < 25) {
                float g = lv.gain(); mp.setVolume(g, g);
                quiet = mp.isPlaying() ? 0 : quiet + 1;
                nap(80);
            }
        } catch (Exception e) { Log.e("SoftAlarm", "file", e); }
        finally { mp.release(); }
    }

    private void synth(String id, AudioAttributes at, Level lv) {
        AudioFormat f = new AudioFormat.Builder().setSampleRate(Synth.SR).setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
        int min = AudioTrack.getMinBufferSize(Synth.SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT);
        AudioTrack tr = new AudioTrack.Builder().setAudioAttributes(at).setAudioFormat(f)
            .setBufferSizeInBytes(Math.max(min * 2, 8192 * 4)).build();
        try {
            tr.play();
            Synth s = new Synth(id);
            float[] b = new float[2048];
            float g = 0;
            while (on) {
                float to = lv.gain();
                s.render(b, b.length, lv.progress());
                for (int i = 0; i < b.length; i++) b[i] *= g + (to - g) * i / b.length;
                g = to;
                if (tr.write(b, 0, b.length, AudioTrack.WRITE_BLOCKING) < 0) throw new IllegalStateException("write");
            }
            // короткое затухание вместо щелчка
            s.render(b, b.length, 0);
            for (int i = 0; i < b.length; i++) b[i] *= g * (1 - (float) i / b.length);
            tr.write(b, 0, b.length, AudioTrack.WRITE_BLOCKING);
            tr.stop();
            nap(300);
        } finally { tr.release(); }
    }

    void stop() { on = false; }
}
