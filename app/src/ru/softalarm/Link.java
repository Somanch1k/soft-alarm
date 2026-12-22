package ru.softalarm;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Связь с часами. Приложение на часах через Garmin Connect обращается к адресу 127.0.0.1 на этом же телефоне,
 * поэтому данные никуда из телефона не уходят. Работает только пока кому-то нужна: открыт экран, идёт поиск фазы или звонок.
 */
class Link {
    static final int PORT = 47255;
    private static final Set<String> holders = new HashSet<>();
    private static ServerSocket srv;
    private static List<int[]> data;

    static synchronized void hold(Context c, String who) {
        holders.add(who);
        if (srv != null) return;
        final Context app = c.getApplicationContext();
        try { srv = new ServerSocket(PORT, 8, InetAddress.getByName("127.0.0.1")); }
        catch (IOException e) { Log.e("SoftAlarm", "link", e); return; }
        final ServerSocket me = srv;
        new Thread(() -> {
            while (!me.isClosed()) try (Socket s = me.accept()) { s.setSoTimeout(4000); serve(app, s); }
            catch (IOException | RuntimeException e) { if (!me.isClosed()) Log.w("SoftAlarm", "link", e); }
        }, "link").start();
    }

    static synchronized void release(String who) {
        holders.remove(who);
        if (holders.isEmpty() && srv != null) { try { srv.close(); } catch (IOException ignored) { } srv = null; }
    }

    private static void serve(Context c, Socket s) throws IOException {
        InputStream in = s.getInputStream(); ByteArrayOutputStream h = new ByteArrayOutputStream(); int last = 0, b;
        while (last != 0x0D0A0D0A && h.size() < 8192 && (b = in.read()) >= 0) { h.write(b); last = last << 8 | b; }
        String head = h.toString("UTF-8").toLowerCase(java.util.Locale.ROOT); int len = 0;
        for (String l : head.split("\r\n")) if (l.startsWith("content-length:")) len = Integer.parseInt(l.substring(15).trim());
        // Заголовок не даёт веб-страницам в браузере телефона подсовывать данные
        if (!head.contains("x-softalarm: 1") || len > 200_000) { answer(s, 403, "{}"); return; }
        byte[] body = new byte[len]; int n = 0, r;
        while (n < len && (r = in.read(body, n, len - n)) > 0) n += r;
        try { answer(s, 200, handle(c, n == 0 ? new JSONObject() : new JSONObject(new String(body, 0, n, StandardCharsets.UTF_8))).toString()); }
        catch (JSONException e) { answer(s, 400, "{}"); }
    }

    private static void answer(Socket s, int code, String t) throws IOException {
        byte[] b = t.getBytes(StandardCharsets.UTF_8);
        s.getOutputStream().write(("HTTP/1.1 " + code + " OK\r\nContent-Type: application/json\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        s.getOutputStream().write(b); s.getOutputStream().flush();
    }

    private static JSONObject handle(Context c, JSONObject q) throws JSONException {
        long now = System.currentTimeMillis();
        Store.prefs(c).edit().putLong("watchSeen", now).putInt("watchBat", q.optInt("bat", -1)).apply();
        JSONArray e = q.optJSONArray("e"); int ack = 0;
        if (e != null) {
            List<int[]> add = new ArrayList<>();
            for (int i = 0; i < e.length(); i++) { JSONArray x = e.getJSONArray(i); add.add(new int[]{x.getInt(0), x.optInt(1), x.optInt(2), x.optInt(3)}); }
            ack = append(c, add);
        }
        if ("snooze".equals(q.optString("cmd")) && RingService.running) RingService.send(c, RingService.SNOOZE);
        LinkService.check(c);
        int ring = 0; JSONObject s = Store.obj(c, "session");
        if (RingService.running && s != null) ring = Math.max(1, Math.round(RingService.progress(s) * 100));
        Alarm a = Scheduler.nearest(c); long wake = a == null ? 0 : a.nextWake(now);
        long snoozed = s == null ? 0 : s.optLong("snoozedUntil");
        if (snoozed > now) wake = snoozed;
        return new JSONObject().put("ack", ack).put("ring", ring).put("wake", wake / 1000).put("t", wake == 0 ? "" : Scheduler.hm(wake))
            .put("smart", a != null && a.smart).put("every", ring > 0 ? 15 : LinkService.wake > 0 ? 60 : 300);
    }

    // ---------- Записи за ночь
    private static File file(Context c) { return new File(c.createDeviceProtectedStorageContext().getFilesDir(), "watch.csv"); }

    static synchronized List<int[]> data(Context c) {
        if (data == null) {
            data = new ArrayList<>(); File f = file(c); int from = (int) (System.currentTimeMillis() / 60_000) - 14 * 1440; boolean old = false;
            if (f.exists()) try {
                for (String l : Files.readAllLines(f.toPath())) {
                    String[] p = l.split(","); if (p.length < 4) continue;
                    int[] x = {Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])};
                    if (x[0] >= from) data.add(x); else old = true;
                }
                if (old) write(c, data, false);
            } catch (IOException | NumberFormatException e) { Log.w("SoftAlarm", "watch.csv", e); }
        }
        return new ArrayList<>(data);
    }

    private static synchronized int append(Context c, List<int[]> add) {
        data(c); int last = data.isEmpty() ? 0 : data.get(data.size() - 1)[0], max = 0, limit = (int) (System.currentTimeMillis() / 60_000) + 2; List<int[]> fresh = new ArrayList<>();
        for (int[] x : add) { max = Math.max(max, x[0]); if (x[0] > last && x[0] <= limit) { fresh.add(x); last = x[0]; } }
        data.addAll(fresh); if (!fresh.isEmpty()) write(c, fresh, true);
        return max;
    }

    private static void write(Context c, List<int[]> l, boolean more) {
        StringBuilder b = new StringBuilder(); for (int[] x : l) b.append(x[0]).append(',').append(x[1]).append(',').append(x[2]).append(',').append(x[3]).append('\n');
        try (FileOutputStream o = new FileOutputStream(file(c), more)) { o.write(b.toString().getBytes(StandardCharsets.UTF_8)); } catch (IOException e) { Log.e("SoftAlarm", "watch.csv", e); }
    }

    /** Последняя непрерывная ночь: записи без разрыва больше часа. */
    static List<int[]> night(Context c) {
        List<int[]> d = data(c); int i = d.size() - 1;
        while (i > 0 && d.get(i)[0] - d.get(i - 1)[0] <= 60) i--;
        return i < 0 ? d : d.subList(i, d.size());
    }
}
