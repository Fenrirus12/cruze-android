package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Раздел «ТО»: регламент, разложенный по срочности — «Пора и скоро», «В норме», «Нет отметки». */
final class ScreenService {
    private ScreenService() {}

    static final int L_NONE = -1, L_OK = 0, L_SOON = 1, L_CRIT = 2;

    /** Срочность пункта. Красный — только когда действительно пора (≤ 300 км или срок вышел). */
    static int level(OwnerBook b, OwnerBook.Svc s, Calendar today) {
        if (s.lastKm <= 0 && s.lastDate.isEmpty()) return L_NONE;
        int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, today);
        if ((rem != Integer.MIN_VALUE && rem <= 300) || (days != Integer.MIN_VALUE && days <= 0)) return L_CRIT;
        if ((rem != Integer.MIN_VALUE && rem <= 1500) || (days != Integer.MIN_VALUE && days <= 30)) return L_SOON;
        return L_OK;
    }

    static void build(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();
        List<OwnerBook.Svc> soon = new ArrayList<>(), ok = new ArrayList<>(), none = new ArrayList<>();
        for (OwnerBook.Svc s : b.svcItems()) {
            int l = level(b, s, today);
            if (l >= L_SOON) soon.add(s); else if (l == L_OK) ok.add(s); else none.add(s);
        }
        soon.sort((p, q) -> Float.compare(ratio(b, p, today), ratio(b, q, today)));
        ok.sort((p, q) -> Float.compare(ratio(b, p, today), ratio(b, q, today)));

        // ---- пробег — от него всё считается
        LinearLayout odo = Ui.row(a);
        odo.setBackground(Ui.pressable(Ui.CARD, Ui.BORDER, 16));
        odo.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(10), Ui.dp(10));
        odo.addView(Ui.icon(a, Icons.GAUGE, 20, Ui.TEXT2));
        LinearLayout ot = Ui.col(a);
        ot.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        ot.addView(Ui.small(a, "Пробег для расчёта"));
        ot.addView(Ui.text(a, b.realOdometerKm > 0 ? Fmt.km(b.realOdometerKm) : "Не указан", 17, b.realOdometerKm > 0 ? Ui.TEXT : Ui.TEXT3, true));
        odo.addView(ot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        odo.addView(Ui.smallButton(a, b.realOdometerKm > 0 ? "Обновить" : "Указать", Icons.PENCIL, b.realOdometerKm > 0 ? Ui.BTN_GHOST : Ui.BTN_PRI,
                v -> ScreenCar.editOdometer(a)));
        odo.setOnClickListener(v -> ScreenCar.editOdometer(a));
        a.add(body, odo, 6);

        // ---- пора и скоро
        if (!soon.isEmpty()) {
            body.addView(Ui.section(a, "Пора и скоро · " + soon.size()));
            LinearLayout list = listCard(a);
            for (int i = 0; i < soon.size(); i++) {
                if (i > 0) list.addView(ScreenCar.rowDivider(a));
                list.addView(svcRow(a, soon.get(i), today, true));
            }
            body.addView(list, Ui.lpW());
        } else if (!ok.isEmpty()) {
            LinearLayout c = Ui.card(a);
            LinearLayout r = Ui.row(a);
            r.addView(Ui.iconBox(a, Icons.CHECK, 38, Ui.ICONBOX, Ui.TEXT));
            LinearLayout tx = Ui.col(a);
            tx.setPadding(Ui.dp(12), 0, 0, 0);
            tx.addView(Ui.text(a, "Ближайших замен нет", 15.5f, Ui.TEXT, true));
            OwnerBook.Svc n = ok.get(0);
            tx.addView(Ui.small(a, "Следующее — " + Widget.nom(n) + ": " + remText(b, n, today)));
            r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(r);
            a.add(body, c, 10);
        }

        // ---- в норме
        if (!ok.isEmpty()) {
            body.addView(Ui.section(a, "В норме · " + ok.size()));
            LinearLayout list = listCard(a);
            for (int i = 0; i < ok.size(); i++) {
                if (i > 0) list.addView(ScreenCar.rowDivider(a));
                list.addView(svcRow(a, ok.get(i), today, false));
            }
            body.addView(list, Ui.lpW());
        }

        // ---- нет отметки
        if (!none.isEmpty()) {
            body.addView(Ui.section(a, "Нет отметки · " + none.size()));
            LinearLayout list = listCard(a);
            for (int i = 0; i < none.size(); i++) {
                if (i > 0) list.addView(ScreenCar.rowDivider(a));
                list.addView(svcRow(a, none.get(i), today, true));
            }
            body.addView(list, Ui.lpW());
            TextView h = Ui.small(a, "Отметьте, на каком пробеге или когда делали последнюю замену — и я посчитаю, сколько осталось.");
            h.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            a.add(body, h, 8);
        }

        a.add(body, Ui.button(a, "Добавить пункт: тормозная жидкость, фильтры…", Icons.PLUS, Ui.BTN_GHOST, v -> ScreenCar.addCustomSvc(a)), 12);
        TextView foot = Ui.small(a, "Нажмите на пункт — история замен с ценами, прошлые замены и правка. Напоминаю, когда наступит то, что раньше: пробег или срок.");
        foot.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, foot, 4);
    }

    static LinearLayout listCard(MainActivity a) {
        LinearLayout list = Ui.col(a);
        list.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
        list.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
        return list;
    }

    /** Доля оставшегося интервала (меньше — срочнее). */
    static float ratio(OwnerBook b, OwnerBook.Svc s, Calendar today) {
        int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, today);
        float rk = rem == Integer.MIN_VALUE || s.intervalKm <= 0 ? 2f : (float) rem / s.intervalKm;
        float rt = days == Integer.MIN_VALUE || s.months <= 0 ? 2f : days / (s.months * 30.4f);
        return Math.min(rk, rt);
    }

    /** «осталось 3 200 км» / «через 20 дн.» / «пора менять». */
    static String remText(OwnerBook b, OwnerBook.Svc s, Calendar today) {
        int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, today);
        float rk = rem == Integer.MIN_VALUE || s.intervalKm <= 0 ? 2f : (float) rem / s.intervalKm;
        float rt = days == Integer.MIN_VALUE || s.months <= 0 ? 2f : days / (s.months * 30.4f);
        if (rk >= 2f && rt >= 2f) return s.lastKm > 0 && b.realOdometerKm <= 0 ? "укажите пробег" : "менялось " + (s.lastKm > 0 ? "на " + Fmt.km(s.lastKm) : s.lastDate);
        if (rt < rk) return days > 0 ? "через " + Fmt.days(days) : "срок вышел";
        return rem > 0 ? "осталось " + Fmt.km(rem) : "пора, перекат " + Fmt.km(-rem);
    }

    static LinearLayout svcRow(MainActivity a, OwnerBook.Svc s, Calendar today, boolean action) {
        OwnerBook b = a.book;
        int lv = level(b, s, today);
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(10), Ui.dp(11));
        r.setMinimumHeight(Ui.dp(62));
        r.setBackground(Ui.pressable(0x00000000, 0, 0));
        int fg = lv == L_CRIT ? Ui.CRIT : lv == L_SOON ? Ui.WARN : Ui.TEXT;
        int bg = lv == L_CRIT ? Ui.CRIT_BG : lv == L_SOON ? Ui.WARN_BG : Ui.ICONBOX;
        r.addView(Ui.iconBox(a, svcIcon(s), 38, bg, lv == L_NONE ? Ui.TEXT3 : fg));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        LinearLayout head = Ui.row(a);
        TextView nm = Ui.oneLine(Ui.text(a, s.name, 15, Ui.TEXT, true));
        if (Ui.bigFont(a) && action) nm.setMaxLines(2);
        head.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tx.addView(head);
        String st = lv == L_NONE ? "нет отметки · " + OwnerBook.intervalText(s) : remText(b, s, today);
        tx.addView(Ui.oneLine(Ui.text(a, st, 13, lv >= L_SOON ? fg : Ui.TEXT3, lv >= L_SOON)), Ui.margins(Ui.lpW(), 0, 2, 0, 0));
        if (lv >= L_OK) {
            float rt = ratio(b, s, today);
            if (rt < 2f) {
                float ratio = Math.max(0.03f, Math.min(1f, rt));
                int barCol = lv == L_CRIT ? Ui.CRIT : lv == L_SOON ? Ui.WARN : Ui.BAR_DIM;
                tx.addView(Ui.bar(a, ratio, barCol, 4), Ui.margins(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(4)), 0, 7, 0, 1));
            }
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action && lv == L_NONE) {
            Ui.trailing(r, tx, Ui.smallButton(a, "Отметить", Icons.PLUS, Ui.BTN_GHOST, v -> ScreenCar.markSvcDialog(a, s.idx, true)));
        } else if (action) {
            Ui.trailing(r, tx, Ui.smallButton(a, "Заменено", Icons.CHECK, lv == L_CRIT ? Ui.BTN_PRI : Ui.BTN_SEC, v -> ScreenCar.markSvcNow(a, s.idx)));
        } else {
            r.addView(Ui.icon(a, Icons.CHEV_R, 18, Ui.TEXT3));
        }
        r.setOnClickListener(v -> a.open(MainActivity.P_HISTORY, s.idx));
        r.setContentDescription(s.name + ", " + st);
        return r;
    }

    static int svcIcon(OwnerBook.Svc s) {
        if (s.key == null) return Icons.WRENCH;
        switch (s.key) {
            case "oil": return Icons.DROP;
            case "atf": return Icons.GEAR;
            case "plugs": return Icons.ENGINE;
            case "coolant": return Icons.THERMO;
            case "grm": return Icons.SYNC;
            default: return Icons.WRENCH;
        }
    }
}
