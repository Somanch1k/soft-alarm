package ru.softalarm;

import java.util.Arrays;
import java.util.List;

/**
 * Приблизительный признак лёгкого сна или близкого пробуждения: человек шевелится, а пульс выше недавнего.
 * Это не медицинское определение фаз: Garmin не отдаёт свои фазы приложениям на часах.
 * Запись: {минута с 1970 года, движение, пульс, вариабельность}. Нулевой пульс значит «нет данных».
 */
public class Phase {
    static final int NEED = 30;

    static int median(int[] v) { if (v.length == 0) return 0; Arrays.sort(v); return v[v.length / 2]; }

    public static boolean light(List<int[]> all, int nowMin) {
        int n = all.size();
        if (n < NEED || nowMin - all.get(n - 1)[0] > 3) return false;
        // сравниваем с последними полутора часами, а не с фиксированным порогом: у всех разная рука и посадка часов
        List<int[]> base = all.subList(Math.max(0, n - 94), n - 4);
        int quiet = median(base.stream().mapToInt(e -> e[1]).toArray());
        int limit = Math.max(quiet * 3, quiet + 8);
        int moves3 = 0, moves4 = 0;
        for (int i = n - 4; i < n; i++) if (all.get(i)[1] > limit) { moves4++; if (i > n - 4) moves3++; }
        int hr0 = median(all.subList(Math.max(0, n - 34), n - 4).stream().mapToInt(e -> e[2]).filter(x -> x > 0).toArray());
        double hr = all.subList(n - 3, n).stream().mapToInt(e -> e[2]).filter(x -> x > 0).average().orElse(0);
        double up = hr0 > 0 && hr > 0 ? hr - hr0 : 0;
        return moves4 >= 2 || moves3 >= 1 && up >= 1 || up >= 6;
    }
}
