package ru.moykruz.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «Сейчас важно»: единый список дел для главной и виджета.
 * Красный — только когда действительно горит, жёлтый — «скоро», сезонные советы и первые шаги — спокойные.
 */
final class Agenda {
    private Agenda() {}

    static final int LV_OK = 0, LV_TIP = 1, LV_SOON = 2, LV_CRIT = 3;
    static final int K_OSAGO = 0, K_SVC = 1, K_TIP = 2, K_ODO = 3, K_SETUP_ODO = 4, K_SETUP_OIL = 5, K_SETUP_OSAGO = 6, K_OK = 7, K_DATE = 8, K_TIRE = 9;

    static final class Item {
        int level, kind, icon, svcIdx = -1, dateId = -1, tireId = -1;
        String title, sub = "", btn, tipKey;
        int order;
    }

    static List<Item> build(Context c, OwnerBook b, Weather wx, Calendar today) {
        List<Item> r = new ArrayList<>();
        List<OwnerBook.Svc> items = b.svcItems();

        // ---- замены и ОСАГО
        for (OwnerBook.Reminder rm : b.reminders(today)) {
            Item x = new Item();
            x.title = rm.title;
            x.sub = firstSentence(rm.text);
            if ("osago".equals(rm.key)) {
                int od = Fmt.daysUntil(b.osagoDate, today);
                x.kind = K_OSAGO; x.icon = Icons.SHIELD; x.btn = "Продлить";
                x.level = od != Integer.MIN_VALUE && od <= 7 ? LV_CRIT : LV_SOON;
            } else if (rm.svcIdx >= 0 && rm.svcIdx < items.size()) {
                OwnerBook.Svc s = items.get(rm.svcIdx);
                int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, today);
                boolean crit = (rem != Integer.MIN_VALUE && rem <= 300) || (days != Integer.MIN_VALUE && days <= 0);
                x.kind = K_SVC; x.icon = Icons.WRENCH; x.btn = "Заменено"; x.svcIdx = rm.svcIdx;
                x.level = crit ? LV_CRIT : LV_SOON;
                x.title = svcTitle(s, rem, days);
                // подзаголовок — не повторять цифру из заголовка, а сказать, от чего считаем
                String last = s.lastKm > 0 ? "прошлая замена на " + Fmt.km(s.lastKm) : (!s.lastDate.isEmpty() ? "прошлая замена " + s.lastDate : "");
                String iv = "интервал " + OwnerBook.intervalText(s);
                x.sub = last.isEmpty() ? iv : last + " · " + iv;
            } else continue;
            r.add(x);
        }

        // ---- напоминания по датам: красное — сегодня или прошло, жёлтое — за 30 дней
        for (OwnerBook.DateRem d : b.dates) {
            int dl = Fmt.daysUntil(d.date, today);
            if (dl == Integer.MIN_VALUE || dl > 30) continue;
            Item x = new Item();
            x.kind = K_DATE; x.icon = Icons.CALENDAR; x.btn = "Сделано"; x.dateId = d.id;
            x.level = dl <= 0 ? LV_CRIT : LV_SOON;
            x.title = d.title + (dl < 0 ? ": просрочено" : dl == 0 ? ": сегодня" : ": через " + Fmt.days(dl));
            x.sub = d.date + (d.repeatMonths > 0 ? " · повтор " + repeatText(d.repeatMonths) : "") + (d.note.isEmpty() ? "" : " · " + d.note);
            x.order = dl;
            r.add(x);
        }

        // ---- шины: протектор на установленном комплекте
        OwnerBook.TireSet ts = b.mountedTire();
        if (ts != null && ts.tread > 0) {
            double min = OwnerBook.tireMin(ts);
            if (ts.tread < min + 1.0) {
                Item x = new Item();
                x.kind = K_TIRE; x.icon = Icons.GAUGE; x.btn = "Замер"; x.tireId = ts.id;
                x.level = ts.tread < min ? LV_CRIT : LV_SOON;
                x.title = "Протектор " + Fmt.d1(ts.tread) + " мм" + (ts.tread < min ? " — ниже нормы" : " — пора присматривать шины");
                x.sub = (ts.name.isEmpty() ? OwnerBook.TIRE_SEASONS[ts.season] : ts.name) + " · минимум по закону " + Fmt.d1(min) + " мм";
                r.add(x);
            }
        }

        // ---- пробег
        if (b.realOdometerKm <= 0) {
            Item x = new Item();
            x.kind = K_SETUP_ODO; x.level = LV_TIP; x.icon = Icons.GAUGE; x.btn = "Указать";
            x.title = "Укажите пробег"; x.sub = "От него считаются все замены";
            x.order = -3;
            r.add(x);
        } else {
            long at = Store.odometerAt(c);
            long days = at > 0 ? (System.currentTimeMillis() - at) / 86_400_000L : 0;
            if (days >= 7) {
                int est = Store.estimateOdometer(c, b, today);
                Item x = new Item();
                x.kind = K_ODO; x.level = LV_TIP; x.icon = Icons.GAUGE; x.btn = "Обновить";
                x.title = "Пробег не обновлялся " + Fmt.days((int) days);
                x.sub = est > 0 ? "Сейчас примерно " + Fmt.km(est) : "Обновите — напоминания станут точнее";
                x.order = -2;
                r.add(x);
            }
        }
        // ---- первые шаги
        if (b.lastOilKm <= 0 && b.eventsFor("oil").isEmpty()) {
            Item x = new Item();
            x.kind = K_SETUP_OIL; x.level = LV_TIP; x.icon = Icons.DROP; x.btn = "Отметить"; x.svcIdx = 0;
            x.title = "Когда меняли масло?"; x.sub = "Отметьте последнюю замену — посчитаю следующую";
            x.order = -2;
            r.add(x);
        }
        if (b.osagoDate.isEmpty()) {
            Item x = new Item();
            x.kind = K_SETUP_OSAGO; x.level = LV_TIP; x.icon = Icons.SHIELD; x.btn = "Указать";
            x.title = "Дата окончания ОСАГО"; x.sub = "Напомню заранее, чтобы не ездить без полиса";
            x.order = -1;
            r.add(x);
        }

        // ---- сезонные дела по погоде
        if (wx != null) {
            for (Weather.Tip t : Weather.seasonTips(wx, b, today, false)) {
                if (t.done || t.severity < 1) continue;
                if (tireTipAlreadyDone(b, t.key)) continue;
                Item x = new Item();
                x.kind = K_TIP; x.level = LV_TIP; x.icon = tipIcon(t); x.btn = "Сделано"; x.tipKey = t.key;
                if (isTireTip(t.key) && b.tires.size() >= 2) x.btn = "Переобуться";
                x.title = t.title; x.sub = firstSentence(t.text);
                x.order = t.severity >= 2 ? 0 : 1;
                r.add(x);
            }
        }

        // сначала по уровню, внутри — по порядку
        List<Item> sorted = new ArrayList<>(r);
        sorted.sort((p, q) -> p.level != q.level ? q.level - p.level : p.order - q.order);
        return sorted;
    }

    static boolean isTireTip(String key) { return "tires_winter".equals(key) || "tires_summer".equals(key); }

    /** Совет «пора переобуваться» не нужен, если на машине уже нужный комплект (по разделу «Шины»). */
    static boolean tireTipAlreadyDone(OwnerBook b, String key) {
        if (!isTireTip(key)) return false;
        OwnerBook.TireSet on = b.mountedTire();
        if (on == null) return false;
        boolean winter = on.season == 1 || on.season == 2;
        return "tires_winter".equals(key) ? winter || on.season == 3 : !winter;
    }

    static String repeatText(int months) {
        if (months % 12 == 0) return months == 12 ? "раз в год" : "раз в " + months / 12 + " " + Fmt.plural(months / 12, "год", "года", "лет");
        return "раз в " + months + " " + Fmt.plural(months, "месяц", "месяца", "месяцев");
    }

    static int countAtLeast(List<Item> l, int level) {
        int n = 0;
        for (Item i : l) if (i.level >= level) n++;
        return n;
    }

    static String svcTitle(OwnerBook.Svc s, int rem, int days) {
        String n = s.custom != null ? s.name : cap(Widget.nom(s));
        if (days != Integer.MIN_VALUE && days <= 0) return n + ": срок вышел";
        if (rem != Integer.MIN_VALUE && rem <= 0) return n + ": пора менять";
        if (rem != Integer.MIN_VALUE && (days == Integer.MIN_VALUE || rem <= 1500)) return n + ": осталось " + Fmt.km(rem);
        if (days != Integer.MIN_VALUE) return n + ": через " + Fmt.days(days);
        return n;
    }

    static int tipIcon(Weather.Tip t) {
        return t.kind >= 0 && t.kind < ScreenWeather.TIP_ICONS.length ? ScreenWeather.TIP_ICONS[t.kind] : Icons.SNOW;
    }

    static String cap(String s) { return s == null || s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    static String firstSentence(String s) {
        if (s == null) return "";
        int p = s.indexOf(". ");
        String r = p > 0 ? s.substring(0, p) : s;
        return r.endsWith(".") ? r.substring(0, r.length() - 1) : r;
    }
}
