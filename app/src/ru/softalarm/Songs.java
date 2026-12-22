package ru.softalarm;

import java.util.Arrays;
import java.util.List;

/** Живые записи: общественное достояние и CC0, источники перечислены в README. */
class Songs {
    static final List<String> IDS = Arrays.asList("morning", "prelude", "aria", "nocturne", "cello", "gymnopedie");
    static final String[] NAMES = {"Григ, «Утро»", "Бах, Прелюдия до мажор", "Бах, Ария", "Шопен, Ноктюрн", "Бах, Прелюдия для виолончели", "Сати, Гимнопедия № 1"};
    static final String[] WHO = {"Симфонический оркестр", "Фортепиано, Кимико Исидзака", "Фортепиано, Кимико Исидзака", "Фортепиано", "Виолончель", "Гитара, Майкл Лаук"};
    static final int[] RES = {R.raw.morning, R.raw.prelude, R.raw.aria, R.raw.nocturne, R.raw.cello, R.raw.gymnopedie};
    /** Поправка громкости в децибелах: записи сделаны на разном уровне. */
    static final int[] GAIN = {7, 15, 12, 13, 0, 4};
    /** Прежние синтезированные мелодии. Будильники с ними переходят на первую запись. */
    static final List<String> OLD = Arrays.asList("musicbox", "harp", "bowls", "dawn", "marimba");
}
