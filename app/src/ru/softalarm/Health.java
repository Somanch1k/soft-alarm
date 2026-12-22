package ru.softalarm;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.HeartRateVariabilityRmssdRecord;
import android.health.connect.datatypes.OxygenSaturationRecord;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.RespiratoryRateRecord;
import android.health.connect.datatypes.RestingHeartRateRecord;
import android.health.connect.datatypes.SleepSessionRecord;
import android.os.Build;
import android.os.OutcomeReceiver;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Данные сна из Health Connect: туда их утром передаёт Garmin Connect. Только чтение. */
@TargetApi(34)
class Health {
    static final String GARMIN = "com.garmin.android.apps.connectmobile";
    static final int AWAKE = 0, REM = 1, LIGHT = 2, DEEP = 3, OTHER = 4;
    static final String[] NAMES = {"Бодрствование", "Быстрый сон", "Лёгкий сон", "Глубокий сон"};
    static final String[] PERMS = {"android.permission.health.READ_SLEEP", "android.permission.health.READ_HEART_RATE", "android.permission.health.READ_HEART_RATE_VARIABILITY",
        "android.permission.health.READ_RESTING_HEART_RATE", "android.permission.health.READ_OXYGEN_SATURATION", "android.permission.health.READ_RESPIRATORY_RATE"};

    static class Night {
        long from, to; String pkg = ""; List<long[]> stages = new ArrayList<>(); // {начало, конец, вид}
        List<long[]> hr = new ArrayList<>(); double hrv, spo2, breath, rest; boolean loaded;
        boolean phases() { for (long[] s : stages) if (s[2] == REM || s[2] == DEEP || s[2] == LIGHT) return true; return false; }
        long sum(int kind) { long r = 0; for (long[] s : stages) if (s[2] == kind) r += s[1] - s[0]; return r; }
        long asleep() { return phases() ? sum(REM) + sum(LIGHT) + sum(DEEP) : to - from - sum(AWAKE); }
    }

    static boolean supported() { return Build.VERSION.SDK_INT >= 34; }
    static boolean allowed(Context c) { return supported() && c.checkSelfPermission(PERMS[0]) == PackageManager.PERMISSION_GRANTED; }
    static void ask(Activity a) { a.requestPermissions(PERMS, 2); }

    private static <T extends Record> void read(Context c, Class<T> k, long from, long to, Consumer<List<T>> done) {
        HealthConnectManager m = c.getSystemService(HealthConnectManager.class);
        if (m == null) { done.accept(new ArrayList<>()); return; }
        try {
            m.readRecords(new ReadRecordsRequestUsingFilters.Builder<>(k).setTimeRangeFilter(new TimeInstantRangeFilter.Builder()
                .setStartTime(Instant.ofEpochMilli(from)).setEndTime(Instant.ofEpochMilli(to)).build()).setPageSize(5000).build(), c.getMainExecutor(),
                new OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException>() {
                    @Override public void onResult(ReadRecordsResponse<T> r) { done.accept(r.getRecords()); }
                    @Override public void onError(HealthConnectException e) { android.util.Log.w("SoftAlarm", "health " + k.getSimpleName(), e); done.accept(new ArrayList<>()); }
                });
        } catch (RuntimeException e) { android.util.Log.w("SoftAlarm", "health", e); done.accept(new ArrayList<>()); }
    }

    private static int kind(int t) {
        switch (t) {
            case SleepSessionRecord.StageType.STAGE_TYPE_AWAKE: case SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED: case SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED: return AWAKE;
            case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_REM: return REM;
            case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_LIGHT: return LIGHT;
            case SleepSessionRecord.StageType.STAGE_TYPE_SLEEPING_DEEP: return DEEP;
            default: return OTHER;
        }
    }

    /** Ночи за две недели, новые в конце. Если есть записи Garmin, остальные источники не смешиваем. */
    static void nights(Context c, Consumer<List<Night>> done) {
        long now = System.currentTimeMillis();
        read(c, SleepSessionRecord.class, now - 14 * 86_400_000L, now, l -> {
            List<Night> r = new ArrayList<>(); boolean g = false;
            for (SleepSessionRecord s : l) {
                Night n = new Night(); n.from = s.getStartTime().toEpochMilli(); n.to = s.getEndTime().toEpochMilli(); String p = s.getMetadata().getDataOrigin().getPackageName(); n.pkg = p == null ? "" : p;
                for (SleepSessionRecord.Stage x : s.getStages()) n.stages.add(new long[]{x.getStartTime().toEpochMilli(), x.getEndTime().toEpochMilli(), kind(x.getType())});
                n.stages.sort((x, y) -> Long.compare(x[0], y[0])); g |= n.pkg.equals(GARMIN); r.add(n);
            }
            if (g) r.removeIf(n -> !n.pkg.equals(GARMIN));
            r.sort((x, y) -> Long.compare(x.to, y.to)); done.accept(r);
        });
    }

    private static <T extends Record> void avg(Context c, Class<T> k, Night n, long pad, java.util.function.ToDoubleFunction<T> f, java.util.function.DoubleConsumer set, Runnable next) {
        read(c, k, n.from - pad, n.to + pad, l -> { set.accept(l.stream().mapToDouble(f).average().orElse(0)); next.run(); });
    }

    static void details(Context c, Night n, Runnable done) {
        if (n.loaded) { done.run(); return; }
        read(c, HeartRateRecord.class, n.from, n.to, l -> {
            for (HeartRateRecord r : l) for (HeartRateRecord.HeartRateSample s : r.getSamples()) { long t = s.getTime().toEpochMilli(); if (t >= n.from && t <= n.to) n.hr.add(new long[]{t, s.getBeatsPerMinute()}); }
            n.hr.sort((x, y) -> Long.compare(x[0], y[0]));
            avg(c, HeartRateVariabilityRmssdRecord.class, n, 0, HeartRateVariabilityRmssdRecord::getHeartRateVariabilityMillis, v -> n.hrv = v, () ->
            avg(c, OxygenSaturationRecord.class, n, 0, x -> x.getPercentage().getValue(), v -> n.spo2 = v, () ->
            avg(c, RespiratoryRateRecord.class, n, 0, RespiratoryRateRecord::getRate, v -> n.breath = v, () ->
            avg(c, RestingHeartRateRecord.class, n, 6 * 3600_000L, x -> x.getBeatsPerMinute(), v -> n.rest = v, () -> { n.loaded = true; done.run(); }))));
        });
    }
}
