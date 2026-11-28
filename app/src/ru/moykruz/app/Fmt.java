package ru.moykruz.app;

import java.util.Calendar;
import java.util.Locale;

/** Форматирование чисел и дат (без зависимостей от Android — проверяется и на ПК). */
public final class Fmt {
    private Fmt() {}

    public static final String[] MONTHS_SHORT = { "янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек" };
    public static final String[] MONTHS_FULL = { "январь", "февраль", "март", "апрель", "май", "июнь", "июль", "август",
            "сентябрь", "октябрь", "ноябрь", "декабрь" };
    public static final String[] MONTHS_GEN = { "января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа",
            "сентября", "октября", "ноября", "декабря" };

    /** 152832 -> «152 832» (неразрывные пробелы, чтобы число не переносилось). */
    public static String num(long v) {
        boolean neg = v < 0;
        String s = Long.toString(Math.abs(v));
        StringBuilder b = new StringBuilder();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            b.append(s.charAt(i));
            int left = n - 1 - i;
            if (left > 0 && left % 3 == 0) b.append('\u00A0');
        }
        return (neg ? "−" : "") + b;
    }

    public static String rub(long v) { return num(v) + "\u00A0₽"; }
    public static String km(long v) { return num(v) + "\u00A0км"; }

    /** Дробное с запятой: 8.43 -> «8,4». */
    public static String d1(double v) { return String.format(Locale.forLanguageTag("ru"), "%.1f", v); }
    public static String d2(double v) { return String.format(Locale.forLanguageTag("ru"), "%.2f", v); }

    /** Короткое дробное без лишнего нуля: 45.0 -> «45», 45.5 -> «45,5». */
    public static String dShort(double v) {
        if (Math.abs(v - Math.round(v)) < 0.005) return Long.toString(Math.round(v));
        return d2(v).replaceAll("0+$", "").replaceAll(",$", "");
    }

    /** Разбор чисел, введённых человеком: «4 500», «45,7», «45.7 л». */
    public static double parseDouble(String s) {
        if (s == null) return 0;
        StringBuilder b = new StringBuilder();
        boolean dot = false;
        for (char c : s.trim().toCharArray()) {
            if (c >= '0' && c <= '9') b.append(c);
            else if ((c == ',' || c == '.') && !dot) { b.append('.'); dot = true; }
            else if (c == '-' && b.length() == 0) b.append(c);
            else if (c == ' ' || c == '\u00A0' || c == '\u202F') continue;
            else if (b.length() > 0) break;
        }
        try { return b.length() == 0 ? 0 : Double.parseDouble(b.toString()); } catch (NumberFormatException e) { return 0; }
    }

    public static int parseInt(String s) { return (int) Math.round(parseDouble(s)); }

    // ---- даты в формате ПК-версии: «ДД.ММ.ГГГГ» ----

    /** {день, месяц 1..12, год} или null. */
    public static int[] parseDmy(String s) {
        if (s == null) return null;
        String[] p = s.trim().split("\\.");
        if (p.length != 3) return null;
        try {
            int d = Integer.parseInt(p[0].trim()), m = Integer.parseInt(p[1].trim()), y = Integer.parseInt(p[2].trim());
            if (y < 2000 || y > 2100 || m < 1 || m > 12 || d < 1 || d > 31) return null;
            return new int[] { d, m, y };
        } catch (NumberFormatException e) { return null; }
    }

    public static String dmy(int d, int m, int y) { return String.format(Locale.US, "%02d.%02d.%04d", d, m, y); }

    public static String dmy(Calendar c) {
        return dmy(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR));
    }

    /** Номер дня от 1970-01-01 (как DaysFromCivil в ПК-версии). */
    public static long daysFromCivil(int y, int m, int d) {
        y -= (m <= 2) ? 1 : 0;
        long era = (y >= 0 ? y : y - 399) / 400;
        long yoe = y - era * 400;
        long doy = (153L * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    public static long dayNum(Calendar c) {
        return daysFromCivil(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** Сколько дней до даты «ДД.ММ.ГГГГ» (отрицательное — просрочено). Integer.MIN_VALUE — дата не распознана. */
    public static int daysUntil(String dmy, Calendar today) {
        int[] p = parseDmy(dmy);
        if (p == null) return Integer.MIN_VALUE;
        return (int) (daysFromCivil(p[2], p[1], p[0]) - dayNum(today));
    }

    /** «27 ноября» / «27 ноября 2027», если год не текущий. */
    public static String humanDate(String dmy, Calendar today) {
        int[] p = parseDmy(dmy);
        if (p == null) return dmy == null ? "" : dmy;
        String s = p[0] + "\u00A0" + MONTHS_GEN[p[1] - 1];
        if (today == null || p[2] != today.get(Calendar.YEAR)) s += " " + p[2];
        return s;
    }

    /** «3 дня», «21 день», «5 дней». */
    public static String days(int n) {
        int a = Math.abs(n) % 100, b = a % 10;
        String w = (a >= 11 && a <= 14) ? "дней" : (b == 1 ? "день" : (b >= 2 && b <= 4 ? "дня" : "дней"));
        return n + "\u00A0" + w;
    }

    public static String plural(int n, String one, String few, String many) {
        int a = Math.abs(n) % 100, b = a % 10;
        if (a >= 11 && a <= 14) return many;
        if (b == 1) return one;
        if (b >= 2 && b <= 4) return few;
        return many;
    }
}
