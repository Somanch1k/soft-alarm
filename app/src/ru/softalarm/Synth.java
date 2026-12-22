package ru.softalarm;

import java.util.ArrayList;
import java.util.Random;

/**
 * Живой синтез звуков. С ростом p (0..1) растёт не только громкость, но и насыщенность:
 * музыка ускоряется, птиц становится больше. Не зависит от Android, поэтому проверяется и на компьютере.
 */
public class Synth {
    public static final int SR = 44100;
    public static final String[] IDS = {"musicbox", "harp", "bowls", "dawn", "birds", "ocean", "brook", "marimba"};
    public static final String[] NAMES = {"Музыкальная шкатулка", "Арфа", "Поющие чаши", "Тёплый рассвет",
        "Птицы на рассвете", "Океан", "Лесной ручей", "Бодрая маримба"};
    public static final String[] SLEEP_IDS = {"rain", "ocean", "brook", "brown", "bowls"};
    public static final String[] SLEEP_NAMES = {"Дождь", "Океан", "Лесной ручей", "Мягкий шум", "Поющие чаши"};

    /** Синус с плавной атакой, затуханием и скольжением высоты. */
    private static class V {
        double ph, f, slide, a, env = 1, dec; int wait, t, att, life, rel;
    }

    private final String id;
    private final Random rnd = new Random();
    private final ArrayList<V> vs = new ArrayList<>();
    private double next;                 // сэмплов до следующего события
    private int step;
    private double lp1, lp2, lp3, bp1, bp2, pink0, pink1, pink2, brown, t;

    public Synth(String id) { this.id = id; next = SR * 0.2; }

    private void voice(double f, double a, double attackSec, double decaySec, double slide, int wait) {
        if (vs.size() > 90 || f > SR * 0.4) return;
        V v = new V();
        v.f = f; v.a = a; v.att = Math.max(40, (int) (attackSec * SR)); v.dec = Math.exp(-1 / (decaySec * SR));
        v.slide = slide; v.wait = wait; v.life = (int) ((attackSec + decaySec * 6.5) * SR);
        vs.add(v);
    }

    /** Короткий свист птицы: колоколообразная громкость. */
    private void chirp(double f0, double f1, double sec, double a, int wait) {
        V v = new V();
        int n = (int) (sec * SR);
        v.f = f0; v.slide = Math.pow(f1 / f0, 1.0 / n); v.a = a; v.att = n / 3; v.rel = n / 2; v.dec = 1; v.life = n; v.wait = wait;
        vs.add(v);
    }

    private static double hz(int midi) { return 440 * Math.pow(2, (midi - 69) / 12.0); }

    private static final int[] TUNE = {
        76, 0, 79, 0, 84, 0, 79, 76,  72, 0, 76, 0, 81, 0, 76, 0,
        77, 0, 81, 0, 84, 81, 77, 0,  74, 0, 79, 0, 83, 0, 79, 74,
        76, 79, 84, 0, 88, 0, 84, 79, 81, 0, 84, 0, 76, 0, 72, 0,
        77, 0, 76, 0, 74, 0, 81, 0,   79, 0, 74, 0, 79, 0, 0, 0};
    private static final int[][] CHORDS = {{60, 64, 67, 72, 76}, {57, 64, 69, 72, 76}, {53, 60, 65, 69, 76}, {55, 62, 67, 71, 74}};

    /** Создаёт события и возвращает паузу до следующего (в секундах). */
    private double event(float p, int at) {
        switch (id) {
            case "musicbox": {
                int n = TUNE[step % 64], bar = step / 8 % 4;
                if (step % 8 == 0 && p > 0.15) note(CHORDS[bar][0] + 12, 0.16, 1.1, at);
                if (step % 8 == 4 && p > 0.45) note(CHORDS[bar][2] + 12, 0.12, 0.9, at);
                if (n > 0 && (step % 2 == 0 || p > 0.3)) note(n, 0.26 + rnd.nextDouble() * 0.05, 0.9, at);
                return 60 / (64 + 40 * p) / 2;
            }
            case "harp": {
                int[] c = CHORDS[step / 16 % 4];
                int k = step % 8, m = k < 5 ? c[k] : c[8 - k];
                if (step % 16 >= 8) m += 12;
                if (p > 0.25 || step % 2 == 0) for (int i = 1; i <= 5; i++)
                    voice(hz(m) * i, 0.24 / i / Math.sqrt(i), 0.004, 0.8 / Math.sqrt(i), 1, at);
                return 60 / (58 + 42 * p) / 3;
            }
            case "marimba": {
                int[] r = {79, 0, 84, 79, 0, 88, 84, 0, 81, 0, 84, 81, 0, 86, 83, 0};
                int n = r[step % 16];
                if (n > 0) { voice(hz(n), 0.34, 0.003, 0.22, 1, at); voice(hz(n) * 3.93, 0.09, 0.002, 0.06, 1, at); }
                if (step % 8 == 0) voice(hz(67), 0.25, 0.004, 0.3, 1, at);
                return 60 / (84 + 36 * p) / 2;
            }
            case "bowls": {
                double f = new double[]{293.7, 349.2, 392, 440, 523.3}[rnd.nextInt(5)];
                double[] r = {1, 1.004, 2.71, 2.72, 5.15}, a = {0.2, 0.17, 0.13, 0.1, 0.04 * p};
                for (int i = 0; i < 5; i++) voice(f * r[i], a[i], 0.05, 3.2 / Math.sqrt(r[i]), 1, at);
                return 6.0 - 3.4 * p;
            }
            case "dawn": {
                int[] c = CHORDS[step % 4];
                for (int i = 0; i < 5; i++) for (int h = 1; h <= 3; h++)
                    voice(hz(c[i] + (i < 2 ? 12 : 0)) * h * (1 + (rnd.nextDouble() - 0.5) * 0.004),
                        0.1 / (h * h) * (h == 1 ? 1 : 0.4 + p), 1.6, 1.3, 1, at);
                if (p > 0.4) note(c[3 + rnd.nextInt(2)] + 12, 0.1 * p, 1.2, at + SR * 2);
                return 4.4 - p;
            }
            case "birds": {
                int kind = rnd.nextInt(4), n = 2 + rnd.nextInt(4); double f = 2100 + rnd.nextDouble() * 1500, w = 0, a = 0.16 + rnd.nextDouble() * 0.2;
                for (int i = 0; i < n; i++) {
                    double d = 0.06 + rnd.nextDouble() * 0.09;
                    if (kind == 0) chirp(f, f * 1.35, d, a, at + (int) (w * SR));
                    else if (kind == 1) chirp(f * 1.3, f * 0.9, d * 1.6, a, at + (int) (w * SR));
                    else if (kind == 2) chirp(f * (i % 2 == 0 ? 1 : 1.19), f * (i % 2 == 0 ? 1.03 : 1.16), d * 1.8, a, at + (int) (w * SR));
                    else { chirp(f * 1.1, f * 1.25, 0.045, a, at + (int) (w * SR)); w -= 0.05; }
                    w += d + 0.07 + rnd.nextDouble() * 0.05;
                }
                return (0.35 + rnd.nextDouble() * 2.4) * (1.5 - 1.1 * p);
            }
            case "brook": {
                double f = 420 + rnd.nextDouble() * 900;
                chirp(f, f * (1.2 + rnd.nextDouble() * 0.6), 0.03 + rnd.nextDouble() * 0.05, 0.05 + rnd.nextDouble() * 0.12, at);
                return 0.02 + rnd.nextDouble() * (0.22 - 0.12 * p);
            }
            case "rain":
                chirp(1800 + rnd.nextDouble() * 2500, 1500, 0.006, rnd.nextDouble() * 0.1, at);
                return 0.01 + rnd.nextDouble() * 0.07;
            default: return 10;
        }
    }

    private void note(int midi, double a, double dec, int at) {
        double f = hz(midi);
        voice(f, a, 0.004, dec, 1, at); voice(f * 2, a * 0.35, 0.003, dec * 0.55, 1, at); voice(f * 4.08, a * 0.12, 0.002, 0.12, 1, at);
    }

    public void render(float[] out, int n, float p) {
        while (next < n) { double d = event(p, (int) Math.max(0, next)); step++; next += d * SR; }
        next -= n;
        double[] mix = new double[n];
        for (int k = vs.size() - 1; k >= 0; k--) {
            V v = vs.get(k);
            int i = Math.min(n, v.wait); v.wait -= i;
            for (; i < n && v.t < v.life; i++, v.t++) {
                double e = v.t < v.att ? 0.5 - 0.5 * Math.cos(Math.PI * v.t / v.att) : v.env;
                if (v.t >= v.att) v.env *= v.dec;
                if (v.rel > 0 && v.life - v.t < v.rel) e *= (v.life - v.t) / (double) v.rel;
                mix[i] += Math.sin(v.ph) * e * v.a;
                v.ph += 2 * Math.PI * v.f / SR; v.f *= v.slide;
                if (v.ph > 2 * Math.PI) v.ph -= 2 * Math.PI;
            }
            if (v.t >= v.life) vs.remove(k);
        }
        boolean ocean = id.equals("ocean"), brook = id.equals("brook"), rain = id.equals("rain"), br = id.equals("brown"), birds = id.equals("birds");
        double trim = trim();
        for (int i = 0; i < n; i++) {
            double x = mix[i];
            if (ocean || brook || rain || br || birds) {
                double w = rnd.nextDouble() * 2 - 1; t += 1.0 / SR;
                pink0 = 0.99765 * pink0 + w * 0.0990460; pink1 = 0.963 * pink1 + w * 0.2965164; pink2 = 0.57 * pink2 + w * 1.0526913;
                double pk = (pink0 + pink1 + pink2 + w * 0.1848) * 0.2;
                if (ocean) {
                    // две волны с разным периодом, чтобы не было слышно повтора
                    double a = Math.pow(0.5 + 0.5 * Math.sin(2 * Math.PI * t / 9.7), 2.2), b = Math.pow(0.5 + 0.5 * Math.sin(2 * Math.PI * t / 13.3 + 2), 3);
                    double cut = 0.05 + 0.16 * a + 0.1 * b;
                    lp1 += cut * (pk - lp1); lp2 += cut * (lp1 - lp2);
                    x += lp2 * (0.18 + 1.1 * a + 0.7 * b) + (pk - lp1) * 0.16 * a * a;
                } else if (brook) {
                    lp1 += 0.16 * (pk - lp1); lp2 += 0.035 * (lp1 - lp2);
                    x += (lp1 - lp2) * (0.62 + 0.12 * Math.sin(2 * Math.PI * t / 5.3) + 0.1 * Math.sin(2 * Math.PI * t / 1.9));
                } else if (rain) { lp1 += 0.45 * (pk - lp1); x += lp1 * 0.7; }
                else if (br) { brown = brown * 0.996 + w * 0.06; lp1 += 0.12 * (brown - lp1); x += lp1 * 0.7; }
                else { lp1 += 0.05 * (pk - lp1); x += lp1 * 0.1; }
            }
            out[i] = (float) Math.tanh(x * trim);
        }
    }

    /** Выравнивание громкости между звуками; числа подобраны измерением (tools/SynthTest). */
    private double trim() {
        switch (id) {
            case "musicbox": return 1.15; case "bowls": return 1.4; case "dawn": return 2; case "birds": return 2;
            case "ocean": return 0.85; case "brook": return 2.1; case "marimba": return 1.6; case "brown": return 0.85;
            default: return 1;
        }
    }
}
