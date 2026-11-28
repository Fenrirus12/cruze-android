package ru.moykruz.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Разбор голосовой фразы: «заправка сорок литров две тысячи пятьсот», «пробег 143 100», «мойка 600 рублей».
 * Без Android — проверяется в CoreTest.
 */
public final class Voice {
    private Voice() {}

    public static final int K_NONE = -1, K_FUEL = 0, K_EXPENSE = 1, K_ODO = 2;

    public static final class Result {
        public int kind = K_NONE, category = 3, amount, odo;
        public double liters;
        public boolean full = true;
        public String note = "", text = "";

        @Override public String toString() {
            return "kind=" + kind + " cat=" + category + " rub=" + amount + " l=" + liters + " odo=" + odo + " full=" + full + " note=" + note;
        }
    }

    static final Map<String, Integer> W = new HashMap<>();
    static {
        String[][] t = {
                { "ноль", "0" }, { "один", "1" }, { "одна", "1" }, { "одну", "1" }, { "два", "2" }, { "две", "2" }, { "три", "3" },
                { "четыре", "4" }, { "пять", "5" }, { "шесть", "6" }, { "семь", "7" }, { "восемь", "8" }, { "девять", "9" },
                { "десять", "10" }, { "одиннадцать", "11" }, { "двенадцать", "12" }, { "тринадцать", "13" }, { "четырнадцать", "14" },
                { "пятнадцать", "15" }, { "шестнадцать", "16" }, { "семнадцать", "17" }, { "восемнадцать", "18" }, { "девятнадцать", "19" },
                { "двадцать", "20" }, { "тридцать", "30" }, { "сорок", "40" }, { "пятьдесят", "50" }, { "шестьдесят", "60" },
                { "семьдесят", "70" }, { "восемьдесят", "80" }, { "девяносто", "90" }, { "сто", "100" }, { "двести", "200" },
                { "триста", "300" }, { "четыреста", "400" }, { "пятьсот", "500" }, { "шестьсот", "600" }, { "семьсот", "700" },
                { "восемьсот", "800" }, { "девятьсот", "900" },
        };
        for (String[] p : t) W.put(p[0], Integer.parseInt(p[1]));
    }

    static boolean isNum(String s) { return s.matches("\\d+(\\.\\d+)?"); }

    /** Слова-числа → цифры, «2 500» → «2500». */
    static List<String> tokens(String raw) {
        String t = raw.toLowerCase(Locale.forLanguageTag("ru")).replace('ё', 'е').replace("₽", " руб ")
                .replaceAll("(\\d),(\\d)", "$1.$2").replaceAll("[\\-–—/]", " ")
                .replaceAll("(\\d)([а-я])", "$1 $2").replaceAll("([а-я])(\\d)", "$1 $2")
                .replaceAll("[^0-9а-яa-z. ]", " ").replaceAll("(?<!\\d)\\.|\\.(?!\\d)", " ");
        String[] in = t.trim().split("\\s+");
        List<String> out = new ArrayList<>();
        double total = 0, cur = 0;
        boolean inNum = false;
        for (int i = 0; i < in.length; i++) {
            String tok = in[i];
            if (tok.isEmpty()) continue;
            boolean nextThousand = i + 1 < in.length && in[i + 1].startsWith("тысяч");
            if (tok.equals("полторы") && nextThousand) { cur += 1.5; inNum = true; continue; }
            if (tok.startsWith("тысяч")) { total += (cur == 0 ? 1 : cur) * 1000; cur = 0; inNum = true; continue; }
            if (isNum(tok) && (nextThousand || (inNum && cur == 0 && total > 0))) { cur += Double.parseDouble(tok); inNum = true; continue; }
            Integer v = W.get(tok);
            if (v != null) { cur += v; inNum = true; continue; }
            if (inNum) { out.add(fmt(total + cur)); total = 0; cur = 0; inNum = false; }
            out.add(tok);
        }
        if (inNum) out.add(fmt(total + cur));
        // «143 100» → «143100»; «2 500» → «2500»
        List<String> r = new ArrayList<>();
        for (String tok : out) {
            if (!r.isEmpty() && tok.matches("\\d{3}") && r.get(r.size() - 1).matches("\\d{1,3}")) r.set(r.size() - 1, r.get(r.size() - 1) + tok);
            else r.add(tok);
        }
        return r;
    }

    static String fmt(double v) { return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v); }

    static boolean has(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    public static Result parse(String raw) {
        Result r = new Result();
        r.text = raw == null ? "" : raw.trim();
        List<String> tk = tokens(r.text);
        String joined = " " + String.join(" ", tk) + " ";
        boolean fuelWord = has(joined, "заправ", "бензин", "топлив", " бак", " аи ", "литр", "дизел", "солярк", "заправил");
        boolean odoWord = has(joined, "пробег", "одометр");
        String grade = "";
        List<Double> free = new ArrayList<>();
        boolean usedOdoWord = false;
        for (int i = 0; i < tk.size(); i++) {
            String s = tk.get(i);
            if (!isNum(s)) continue;
            double v = Double.parseDouble(s);
            String prev = i > 0 ? tk.get(i - 1) : "", next = i + 1 < tk.size() ? tk.get(i + 1) : "";
            if (prev.equals("аи") || ((v == 92 || v == 95 || v == 98 || v == 100) && (next.equals("й") || next.equals("ый") || next.equals("бензин") || next.equals("го")))) {
                grade = "АИ-" + fmt(v);
                continue;
            }
            if (next.equals("л") || next.startsWith("литр")) { if (r.liters == 0) r.liters = v; continue; }
            if (next.startsWith("руб") || next.equals("р") || next.equals("р.")) { if (r.amount == 0) r.amount = (int) Math.round(v); continue; }
            if (next.equals("км") || next.startsWith("километр") || prev.startsWith("пробег") || prev.startsWith("одометр")) {
                if (r.odo == 0 && v >= 100) { r.odo = (int) Math.round(v); usedOdoWord = true; continue; }
            }
            free.add(v);
        }
        if (has(joined, "дизел", "солярк", " дт ")) grade = "ДТ";
        if (has(joined, "неполн", "не полн", "не до полного", "не до конца")) r.full = false;

        if (odoWord && !fuelWord && r.amount == 0 && r.liters == 0) {
            r.kind = K_ODO;
            if (r.odo == 0) for (double v : free) r.odo = Math.max(r.odo, (int) Math.round(v));
            if (r.odo <= 0) r.kind = K_NONE;
            return r;
        }
        r.kind = fuelWord || r.liters > 0 ? K_FUEL : K_EXPENSE;
        for (double v : free) {
            if (v >= 20000 && r.odo == 0 && (odoWord || v >= 50000)) { r.odo = (int) Math.round(v); continue; }
            if (r.kind == K_FUEL && r.liters == 0 && v <= 80 && (v != Math.rint(v) || v < 100)) { r.liters = v; continue; }
            if (r.amount == 0) { r.amount = (int) Math.round(v); continue; }
            if (r.kind == K_FUEL && r.liters == 0 && v <= 80) r.liters = v;
        }
        if (r.kind == K_FUEL) {
            r.category = 0;
            r.note = grade;
            if (r.amount == 0 && r.liters == 0) r.kind = K_NONE;
            return r;
        }
        if (has(joined, "мойк", "парков", "стоянк", "штраф", "осаго", "страхов", "каско", "налог", "платн")) r.category = 3;
        else if (has(joined, "запчаст", "колодк", "фильтр", "деталь", "аккумулятор", "лампоч", "щетк", "шины", "резин", "диск", "свеч", "масло ")) r.category = 2;
        else if (has(joined, "сервис", " то ", "замен", "ремонт", "работ", "шиномонтаж", "диагност", "развал", "сто ")) r.category = 1;
        if (r.amount <= 0) { r.kind = K_NONE; return r; }
        // заметка: фраза без чисел, единиц и служебных слов
        StringBuilder note = new StringBuilder();
        for (String s : tk) {
            if (isNum(s) || s.startsWith("руб") || s.equals("р") || s.equals("км") || s.startsWith("километр")) continue;
            if (s.matches("запиши|записать|добавь|добавить|потратил|потратила|заплатил|заплатила|за|на|пробег|пробеге|в|и|рублей|это|расход|был|была|было")) continue;
            if (note.length() > 0) note.append(' ');
            note.append(s);
        }
        String n = note.toString().trim();
        r.note = n.isEmpty() ? "" : Character.toUpperCase(n.charAt(0)) + n.substring(1);
        return r;
    }
}
