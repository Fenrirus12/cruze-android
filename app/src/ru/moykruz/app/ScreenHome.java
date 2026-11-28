package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/**
 * Главная: самое нужное под рукой.
 * Пробег → «Сейчас важно» (не больше трёх дел) → четыре плитки-сводки → строка погоды → последние записи.
 */
final class ScreenHome {
    private ScreenHome() {}

    static final int MAX_IMPORTANT = 3;

    static void build(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();

        // ---- пробег
        LinearLayout hero = Ui.card(a);
        hero.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(12), Ui.dp(14));
        LinearLayout head = Ui.row(a);
        head.setBackground(Ui.pressable(0x00000000, 0, 10));
        TextView car = Ui.oneLine(Ui.small(a, "Cruze J300 · " + Kb.ENGINE_SHORT[b.engineType] + " · " + Kb.GEARBOX_SHORT[b.gearboxType]));
        head.addView(car, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!b.plateNumber.isEmpty()) {
            TextView plate = Ui.text(a, b.plateNumber, 12, 0xFF111111, true);
            plate.setBackground(Ui.round(0xFFF4F4F2, 0xFF111111, 5));
            plate.setPadding(Ui.dp(7), Ui.dp(1), Ui.dp(7), Ui.dp(1));
            plate.setLetterSpacing(0.05f);
            head.addView(plate);
        }
        head.setOnClickListener(v -> a.open(MainActivity.P_CAR, 0));
        head.setContentDescription("Машина: документы и данные");
        hero.addView(head);
        LinearLayout odo = Ui.row(a);
        LinearLayout ot = Ui.col(a);
        ot.addView(Ui.text(a, b.realOdometerKm > 0 ? Fmt.km(b.realOdometerKm) : "Пробег не указан", b.realOdometerKm > 0 ? 28 : 20,
                b.realOdometerKm > 0 ? Ui.TEXT : Ui.TEXT3, true));
        long at = Store.odometerAt(a);
        long days = at > 0 ? (System.currentTimeMillis() - at) / 86_400_000L : -1;
        String sub;
        if (b.realOdometerKm <= 0) sub = "От него считаются все замены";
        else if (days < 0) sub = "по одометру";
        else if (days == 0) sub = "обновлён сегодня";
        else sub = "обновлён " + Fmt.days((int) days) + " назад";
        ot.addView(Ui.small(a, sub));
        odo.addView(ot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        odo.addView(Ui.smallButton(a, b.realOdometerKm > 0 ? "Обновить" : "Указать", Icons.PENCIL, Ui.BTN_PRI, v -> ScreenCar.editOdometer(a)));
        hero.addView(odo, Ui.margins(Ui.lpW(), 0, 6, 0, 0));
        a.add(body, hero, 6);

        // ---- сейчас важно
        List<Agenda.Item> items = Agenda.build(a, b, a.wx, today);
        items.removeIf(it -> it.kind == Agenda.K_SETUP_ODO);   // пробег и так крупно сверху с кнопкой
        int crit = Agenda.countAtLeast(items, Agenda.LV_CRIT);
        body.addView(Ui.section(a, items.isEmpty() ? "Сейчас важно" : "Сейчас важно · " + items.size()));
        LinearLayout imp = ScreenService.listCard(a);
        if (items.isEmpty()) {
            imp.addView(okRow(a, b, today));
        } else {
            int n = a.homeAll ? items.size() : Math.min(MAX_IMPORTANT, items.size());
            for (int i = 0; i < n; i++) {
                if (i > 0) imp.addView(ScreenCar.rowDivider(a));
                imp.addView(agendaRow(a, items.get(i)));
            }
            if (items.size() > MAX_IMPORTANT) {
                imp.addView(ScreenCar.rowDivider(a));
                TextView more = Ui.text(a, a.homeAll ? "Свернуть" : "Ещё " + (items.size() - MAX_IMPORTANT), 14, Ui.TEXT2, true);
                more.setGravity(Gravity.CENTER);
                more.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
                more.setBackground(Ui.pressable(0x00000000, 0, 0));
                more.setOnClickListener(v -> { a.homeAll = !a.homeAll; a.render(true); });
                imp.addView(more, Ui.lpW());
            }
        }
        body.addView(imp, Ui.lpW());
        if (crit == 0 && b.realOdometerKm <= 0 && b.expenses.isEmpty()) {
            LinearLayout pc = Ui.row(a);
            pc.setPadding(Ui.dp(4), Ui.dp(8), 0, 0);
            TextView t = Ui.small(a, "Уже ведёте «Мой Круз» на компьютере?");
            pc.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            pc.addView(Ui.smallButton(a, "Загрузить файл", Icons.DOWNLOAD, Ui.BTN_GHOST, v -> a.importFromFile()));
            body.addView(pc, Ui.lpW());
        }

        // ---- сводка: четыре плитки
        body.addView(Ui.section(a, "Сводка"));
        OwnerBook.Svc next = null;
        float best = Float.MAX_VALUE;
        for (OwnerBook.Svc s : b.svcItems()) {
            if (ScreenService.level(b, s, today) < 0) continue;
            float r = ScreenService.ratio(b, s, today);
            if (r < 2f && r < best) { best = r; next = s; }
        }
        View2 svc;
        if (next == null) svc = new View2("Ближайшее ТО", "—", "отметьте замены", Ui.TEXT);
        else {
            int lv = ScreenService.level(b, next, today);
            int rem = b.svcRemaining(next), dl = b.svcDaysLeft(next, today);
            String v = ScreenService.remText(b, next, today).replace("осталось ", "");
            String g = Widget.gen(next);
            svc = new View2("Ближайшее ТО", Agenda.cap(v), g != null ? "замена " + g : next.name,
                    lv == ScreenService.L_CRIT ? Ui.CRIT : lv == ScreenService.L_SOON ? Ui.WARN : Ui.TEXT);
            if (rem == Integer.MIN_VALUE && dl == Integer.MIN_VALUE) svc.value = "—";
        }
        int od = Fmt.daysUntil(b.osagoDate, today);
        View2 os;
        if (od == Integer.MIN_VALUE) os = new View2("ОСАГО", "Не указано", "нажмите, чтобы ввести", Ui.TEXT3);
        else if (od < 0) os = new View2("ОСАГО", "Истёк", "с " + b.osagoDate, Ui.CRIT);
        else os = new View2("ОСАГО", Fmt.days(od), "до " + b.osagoDate, od <= 7 ? Ui.CRIT : od <= 30 ? Ui.WARN : Ui.TEXT);
        OwnerBook.FuelStats fs = b.computeFuelStats();
        View2 fu = new View2("Расход", fs.avgL100 > 0 ? Fmt.d1(fs.avgL100) + " л/100" : "—",
                fs.lastL100 > 0 ? "последний бак " + Fmt.d1(fs.lastL100) : "нужно 2 полных бака", Ui.TEXT);
        long[][] mt = b.monthlyTotals(2, today);
        long thisM = mt[0][1] + mt[1][1], prevM = mt[0][0] + mt[1][0];
        View2 mo = new View2("Этот месяц", Fmt.rub(thisM),
                prevM > 0 ? "в прошлом месяце " + Fmt.rub(prevM) : "по журналу", Ui.TEXT);
        body.addView(a.pair(tile(a, Icons.WRENCH, svc, v -> a.setTab(MainActivity.TAB_SVC)),
                tile(a, Icons.SHIELD, os, v -> ScreenCar.editOsago(a))));
        a.add(body, a.pair(tile(a, Icons.DROP, fu, v -> { a.moneySeg = 1; a.setTab(MainActivity.TAB_MONEY); }),
                tile(a, Icons.WALLET, mo, v -> { a.moneySeg = 0; a.setTab(MainActivity.TAB_MONEY); })), 10);

        // ---- погода одной строкой
        a.add(body, weatherLine(a), 10);

        // ---- последние записи
        List<Integer> order = ScreenMoney.sortedIdx(b);
        if (!order.isEmpty()) {
            LinearLayout jh = Ui.row(a);
            jh.addView(Ui.section(a, "Последние записи"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView all = Ui.text(a, "Весь журнал", 13, Ui.TEXT2, true);
            all.setPadding(Ui.dp(8), Ui.dp(18), Ui.dp(4), Ui.dp(8));
            all.setOnClickListener(v -> { a.moneySeg = 0; a.setTab(MainActivity.TAB_MONEY); });
            jh.addView(all);
            body.addView(jh, Ui.lpW());
            LinearLayout list = ScreenService.listCard(a);
            for (int i = 0; i < Math.min(3, order.size()); i++) {
                if (i > 0) list.addView(ScreenCar.rowDivider(a));
                list.addView(ScreenMoney.expenseRow(a, order.get(i)));
            }
            body.addView(list, Ui.lpW());
        } else {
            TextView h = Ui.small(a, "Заправки, чеки, замены и пробег добавляются кнопкой «+» внизу.");
            h.setGravity(Gravity.CENTER);
            a.add(body, h, 16);
        }
    }

    /** Подпись, значение, пояснение и цвет значения для плитки. */
    static final class View2 {
        String caption, value, hint;
        int color;
        View2(String c, String v, String h, int col) { caption = c; value = v; hint = h; color = col; }
    }

    static LinearLayout tile(MainActivity a, int icon, View2 d, android.view.View.OnClickListener click) {
        LinearLayout c = Ui.tappableCard(a, click);
        c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        LinearLayout top = Ui.row(a);
        top.addView(Ui.icon(a, icon, 16, Ui.TEXT3));
        TextView cap = Ui.oneLine(Ui.small(a, d.caption));
        cap.setPadding(Ui.dp(6), 0, 0, 0);
        top.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(top);
        c.addView(Ui.oneLine(Ui.text(a, d.value, 19, d.color, true)), Ui.margins(Ui.lpW(), 0, 6, 0, 0));
        TextView h = Ui.oneLine(Ui.small(a, d.hint));
        c.addView(h, Ui.margins(Ui.lpW(), 0, 1, 0, 0));
        c.setContentDescription(d.caption + ": " + d.value + ", " + d.hint);
        return c;
    }

    static LinearLayout agendaRow(MainActivity a, Agenda.Item it) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(10), Ui.dp(11));
        r.setMinimumHeight(Ui.dp(62));
        r.setBackground(Ui.pressable(0x00000000, 0, 0));
        boolean crit = it.level == Agenda.LV_CRIT, soon = it.level == Agenda.LV_SOON;
        int fg = crit ? Ui.CRIT : soon ? Ui.WARN : Ui.TEXT;
        r.addView(Ui.iconBox(a, it.icon, 38, crit ? Ui.CRIT_BG : soon ? Ui.WARN_BG : Ui.ICONBOX, fg));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        TextView t = Ui.text(a, it.title, 15, crit ? Ui.CRIT : Ui.TEXT, true);
        t.setMaxLines(2);
        tx.addView(t);
        if (!it.sub.isEmpty()) {
            TextView s = Ui.small(a, it.sub);
            s.setMaxLines(2);
            tx.addView(s, Ui.margins(Ui.lpW(), 0, 1, 0, 0));
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (it.btn != null) Ui.trailing(r, tx, Ui.smallButton(a, it.btn, it.kind == Agenda.K_TIP || it.kind == Agenda.K_SVC || it.kind == Agenda.K_DATE ? Icons.CHECK : Icons.PENCIL,
                crit ? Ui.BTN_PRI : Ui.BTN_SEC, v -> act(a, it)));
        r.setOnClickListener(v -> open(a, it));
        r.setContentDescription(it.title + ". " + it.sub);
        return r;
    }

    /** Кнопка справа в строке: сразу сделать дело. */
    static void act(MainActivity a, Agenda.Item it) {
        switch (it.kind) {
            case Agenda.K_OSAGO: case Agenda.K_SETUP_OSAGO: ScreenCar.editOsago(a); break;
            case Agenda.K_SVC: ScreenCar.markSvcNow(a, it.svcIdx); break;
            case Agenda.K_SETUP_OIL: ScreenCar.markSvcDialog(a, 0, true); break;
            case Agenda.K_ODO: case Agenda.K_SETUP_ODO: ScreenCar.editOdometer(a); break;
            case Agenda.K_DATE: {
                OwnerBook.DateRem d = ScreenExtra.dateById(a.book, it.dateId);
                if (d != null) ScreenExtra.doneDate(a, d);
                break;
            }
            case Agenda.K_TIRE: {
                OwnerBook.TireSet t = ScreenExtra.tireById(a.book, it.tireId);
                if (t != null) ScreenExtra.measureTread(a, t);
                break;
            }
            case Agenda.K_TIP:
                if (Agenda.isTireTip(it.tipKey) && a.book.tires.size() >= 2) {
                    final String key = it.tipKey;
                    ScreenExtra.swap(a, () -> { a.book.markSeasonTipDone(key, a.today()); a.changed(); Widget.updateAll(a, a.book); });
                    break;
                }
                a.book.markSeasonTipDone(it.tipKey, a.today());
                a.changed();
                Widget.updateAll(a, a.book);
                Dlg.toast(a, "Отмечено — до следующего сезона");
                break;
            default:
        }
    }

    /** Нажатие на саму строку: подробности. */
    static void open(MainActivity a, Agenda.Item it) {
        switch (it.kind) {
            case Agenda.K_SVC: a.setTab(MainActivity.TAB_SVC); a.open(MainActivity.P_HISTORY, it.svcIdx); break;
            case Agenda.K_SETUP_OIL: a.setTab(MainActivity.TAB_SVC); break;
            case Agenda.K_TIP: a.open(MainActivity.P_WEATHER, 0); break;
            case Agenda.K_DATE: a.open(MainActivity.P_DATES, 0); break;
            case Agenda.K_TIRE: a.open(MainActivity.P_TIRES, 0); break;
            default: act(a, it);
        }
    }

    static LinearLayout okRow(MainActivity a, OwnerBook b, Calendar today) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        r.setMinimumHeight(Ui.dp(62));
        r.addView(Ui.iconBox(a, Icons.CHECK, 38, Ui.ICONBOX, Ui.TEXT));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, 0, 0);
        tx.addView(Ui.text(a, "Всё в порядке", 15, Ui.TEXT, true));
        tx.addView(Ui.small(a, "Срочных дел нет. Напомню о ТО, ОСАГО и сезонных делах."));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    static LinearLayout weatherLine(MainActivity a) {
        Weather wx = a.wx;
        String city = a.kb.cities.get(a.book.cityIdx).name;
        LinearLayout r = Ui.row(a);
        r.setBackground(Ui.pressable(Ui.CARD, Ui.BORDER, 16));
        r.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(10), Ui.dp(11));
        r.setMinimumHeight(Ui.dp(60));
        String t1, t2;
        int icon;
        if (wx != null && wx.loaded) {
            icon = Icons.forWeather(wx.weatherCode);
            String ct = Weather.codeText(wx.weatherCode);
            t1 = Weather.tempC(wx.curTemp) + (ct.isEmpty() ? "" : " · " + ct.toLowerCase());
            t2 = city + " · " + Widget.wxTip(wx, wx.curTemp);
        } else {
            icon = Icons.CLOUD;
            t1 = a.wxLoading ? "Загружаю прогноз…" : "Погода и сезонные дела";
            t2 = city + (a.wxError != null ? " · нет связи" : " · прогноз на неделю");
        }
        r.addView(Ui.icon(a, icon, 30, Ui.TEXT));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(14), 0, Ui.dp(8), 0);
        tx.addView(Ui.oneLine(Ui.text(a, t1, 15, Ui.TEXT, true)));
        tx.addView(Ui.oneLine(Ui.small(a, t2)));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.icon(a, Icons.CHEV_R, 18, Ui.TEXT3));
        r.setOnClickListener(v -> a.open(MainActivity.P_WEATHER, 0));
        r.setContentDescription("Погода: " + t1 + ". " + t2 + ". Открыть прогноз");
        return r;
    }
}
