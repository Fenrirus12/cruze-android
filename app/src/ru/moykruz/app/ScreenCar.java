package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Страница «Машина»: документы, комплектация, настройки. Здесь же диалоги пробега, замен и ОСАГО (их зовут и другие экраны). */
final class ScreenCar {
    private ScreenCar() {}

    static void build(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();

        // ---- шапка ----
        LinearLayout hero = Ui.card(a);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.iconBox(a, Icons.CAR, 46, Ui.ICONBOX, Ui.TEXT));
        LinearLayout ht = Ui.col(a);
        ht.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        ht.addView(Ui.text(a, "Chevrolet Cruze", 19, Ui.TEXT, true));
        ht.addView(Ui.oneLine(Ui.small(a, "J300 · " + Kb.ENGINE_SHORT[b.engineType] + " · " + Kb.GEARBOX_SHORT[b.gearboxType]
                + (b.realOdometerKm > 0 ? " · " + Fmt.km(b.realOdometerKm) : ""))));
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!b.plateNumber.isEmpty()) {
            TextView plate = Ui.text(a, b.plateNumber, 14, 0xFF111111, true);
            plate.setBackground(Ui.round(0xFFF4F4F2, 0xFF111111, 6));
            plate.setPadding(Ui.dp(9), Ui.dp(3), Ui.dp(9), Ui.dp(3));
            plate.setLetterSpacing(0.06f);
            head.addView(plate);
        }
        hero.addView(head);
        a.add(body, hero, 6);

        // ---- документы ----
        body.addView(Ui.section(a, "Документы"));
        LinearLayout docs = ScreenService.listCard(a);
        int nd = Docs.load(a).size();
        docs.addView(a.listRow(Icons.IMAGE, "Фото документов и чеков", nd == 0 ? "СТС, ОСАГО, чеки — добавить" : nd + " " + Fmt.plural(nd, "файл", "файла", "файлов"),
                nd == 0, v -> a.open(MainActivity.P_DOCS, 0)));
        docs.addView(rowDivider(a));
        String osago = "Указать дату";
        int od = Fmt.daysUntil(b.osagoDate, today);
        if (!b.osagoDate.isEmpty()) {
            osago = b.osagoDate;
            if (od != Integer.MIN_VALUE) osago += od < 0 ? "  ·  просрочен" : "  ·  " + Fmt.days(od);
        }
        LinearLayout os = a.listRow(Icons.SHIELD, "ОСАГО действует до", osago, b.osagoDate.isEmpty(), v -> editOsago(a));
        if (od != Integer.MIN_VALUE && od <= 30) {
            TextView val = (TextView) ((LinearLayout) os.getChildAt(1)).getChildAt(1);
            val.setTextColor(od <= 7 ? Ui.CRIT : Ui.WARN);
        }
        docs.addView(os);
        docs.addView(rowDivider(a));
        LinearLayout vin = a.listRow(Icons.TAG, "VIN-номер кузова", b.vinNumber.isEmpty() ? "Не указан — нужен для заказа запчастей" : b.vinNumber,
                b.vinNumber.isEmpty(), v -> editVin(a));
        if (!b.vinNumber.isEmpty()) {
            vin.addView(Ui.iconButton(a, Icons.COPY, "Копировать VIN", v -> a.copy(b.vinNumber, "VIN")), 2);   // перед шевроном
        }
        docs.addView(vin);
        docs.addView(rowDivider(a));
        docs.addView(a.listRow(Icons.PLATE, "Госномер", b.plateNumber.isEmpty() ? "Не указан" : b.plateNumber, b.plateNumber.isEmpty(), v ->
                Dlg.form(a, "Госномер", null, new Dlg.Field[] { new Dlg.Field("Номер", b.plateNumber, Dlg.CAPS, "А123ВС 73") }, "Сохранить",
                        vals -> { b.plateNumber = vals[0].toUpperCase(); a.changed(); return true; })));
        docs.addView(rowDivider(a));
        docs.addView(a.listRow(Icons.USER, "Владелец", b.ownerName.isEmpty() ? "Не указан" : b.ownerName, b.ownerName.isEmpty(), v ->
                Dlg.form(a, "Владелец", null, new Dlg.Field[] { new Dlg.Field("Имя", b.ownerName, Dlg.NAME) }, "Сохранить",
                        vals -> { b.ownerName = vals[0]; a.changed(); return true; })));
        body.addView(docs, Ui.lpW());

        // ---- хозяйство: шины, даты, покупки, чек-листы ----
        body.addView(Ui.section(a, "Хозяйство"));
        LinearLayout hh = ScreenService.listCard(a);
        OwnerBook.TireSet on = b.mountedTire();
        String tires = b.tires.isEmpty() ? "Комплекты, хранение, протектор" : (on == null ? b.tires.size() + " " + Fmt.plural(b.tires.size(), "комплект", "комплекта", "комплектов")
                : "Стоят: " + (on.name.isEmpty() ? OwnerBook.TIRE_SEASONS[on.season].toLowerCase() : on.name) + " · " + Fmt.km(b.tireKm(on)));
        hh.addView(a.listRow(Icons.TIRE, "Шины", tires, b.tires.isEmpty(), v -> a.open(MainActivity.P_TIRES, 0)));
        hh.addView(rowDivider(a));
        String dates = "Техосмотр, налог, гарантия";
        if (!b.dates.isEmpty()) {
            OwnerBook.DateRem first = null;
            for (OwnerBook.DateRem d : b.dates) if (first == null || ScreenExtra.dd(d, today) < ScreenExtra.dd(first, today)) first = d;
            int dl = ScreenExtra.dd(first, today);
            dates = first.title + (dl == Integer.MAX_VALUE ? "" : dl < 0 ? " — просрочено" : dl == 0 ? " — сегодня" : " — через " + Fmt.days(dl));
        }
        hh.addView(a.listRow(Icons.CALENDAR, "Напоминания по датам", dates, b.dates.isEmpty(), v -> a.open(MainActivity.P_DATES, 0)));
        hh.addView(rowDivider(a));
        int left = 0;
        for (OwnerBook.ShopItem it : b.shop) if (!it.done) left++;
        hh.addView(a.listRow(Icons.CART, "Список покупок", left == 0 ? "Запчасти к замене с артикулами" : "Купить: " + left + " " + Fmt.plural(left, "позиция", "позиции", "позиций"),
                left == 0, v -> a.open(MainActivity.P_SHOP, 0)));
        hh.addView(rowDivider(a));
        hh.addView(a.listRow(Icons.LIST, "Чек-листы", "Поездка, зима, лето, техосмотр", false, v -> a.open(MainActivity.P_CHECK, -1)));
        body.addView(hh, Ui.lpW());

        // ---- комплектация ----
        body.addView(Ui.section(a, "Комплектация"));
        LinearLayout spec = ScreenService.listCard(a);
        spec.addView(a.listRow(Icons.ENGINE, "Двигатель", Kb.ENGINE_FULL[b.engineType], false, v ->
                Dlg.choice(a, "Двигатель", Kb.ENGINE_FULL, b.engineType, i -> { b.engineType = i; a.changed(); })));
        spec.addView(rowDivider(a));
        spec.addView(a.listRow(Icons.GEAR, "Коробка передач", Kb.GEARBOX_FULL[b.gearboxType], false, v ->
                Dlg.choice(a, "Коробка передач", Kb.GEARBOX_FULL, b.gearboxType, i -> { b.gearboxType = i; a.changed(); })));
        body.addView(spec, Ui.lpW());
        TextView sh = Ui.small(a, "От двигателя и коробки зависят артикулы, объёмы жидкостей и интервалы ТО.");
        sh.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, sh, 6);

        // ---- настройки ----
        body.addView(Ui.section(a, "Настройки"));
        LinearLayout set = ScreenService.listCard(a);
        int tm = Ui.themeMode(a);
        set.addView(a.listRow(Icons.SUN, "Оформление", Ui.THEME_NAMES[tm], false, v ->
                Dlg.choice(a, "Оформление", Ui.availableThemes(), Math.min(tm, Ui.availableThemes().length - 1), i -> { if (i != tm) a.applyThemeChoice(i); })));
        set.addView(rowDivider(a));
        set.addView(a.listRow(Icons.PIN, "Город для погоды", a.kb.cities.get(b.cityIdx).name, false, v -> ScreenWeather.pickCity(a)));
        set.addView(rowDivider(a));
        boolean notifOn = ReminderJob.enabled(a) && a.notificationsAllowed();
        set.addView(a.listRow(Icons.BELL, "Уведомления", notifOn ? "Включены: ТО, ОСАГО, сезон, пробег" : "Выключены", !notifOn,
                v -> a.open(MainActivity.P_MORE, MainActivity.MORE_NOTIF)));
        set.addView(rowDivider(a));
        set.addView(a.listRow(Icons.GAUGE, "Виджет и ярлыки", Widget.hasWidgets(a) ? "Виджет на экране · " + Widget.THEME_NAMES[Widget.theme(a)].toLowerCase()
                : "Добавить виджет, плитка «Заправка»", false, v -> a.open(MainActivity.P_MORE, MainActivity.MORE_WIDGET)));
        set.addView(rowDivider(a));
        long bat = Backup.lastAt(a);
        set.addView(a.listRow(Icons.SYNC, "Данные и обмен с ПК", "Перенос, автокопия" + (bat > 0 ? " (" + ScreenWeather.ago(bat) + ")" : "") + ", Excel и PDF",
                false, v -> a.open(MainActivity.P_MORE, MainActivity.MORE_DATA)));
        body.addView(set, Ui.lpW());

        // ---- о программе ----
        ScreenMore.about(a, body);
    }

    static android.view.View rowDivider(MainActivity a) {
        android.view.View d = Ui.divider(a);
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) d.getLayoutParams();
        p.setMargins(Ui.dp(64), 0, Ui.dp(12), 0);
        return d;
    }

    // ------------------------------------------------------------------ карточки

    // ------------------------------------------------------------------ действия

    static void editOdometer(MainActivity a) { editOdometer(a, 0, null); }

    /**
     * Пробег: можно ввести показание одометра или сколько проехали с прошлого раза («+N км»).
     * prefill — значение из голосового ввода, intro — своё пояснение.
     */
    static void editOdometer(MainActivity a, int prefill, String intro) {
        OwnerBook b = a.book;
        int cur = b.realOdometerKm;
        long at = Store.odometerAt(a);
        String since = "";
        if (cur > 0 && at > 0) {
            int d = (int) ((System.currentTimeMillis() - at) / 86_400_000L);
            since = "Последний раз: " + Fmt.km(cur) + (d <= 0 ? ", сегодня" : ", " + Fmt.days(d) + " назад") + ".";
        }
        int est = Store.estimateOdometer(a, b, a.today());
        String text = intro != null ? intro : "Текущий пробег по одометру — от него считаются замены по регламенту."
                + (since.isEmpty() ? "" : "\n" + since) + (est > 0 ? " Сейчас примерно " + Fmt.km(est) + "." : "");
        Dlg.Field[] f = cur > 0 ? new Dlg.Field[] {
                new Dlg.Field("Пробег, км", prefill > 0 ? Integer.toString(prefill) : Integer.toString(cur), Dlg.NUM, "142 424"),
                new Dlg.Field("…или проехал с прошлого раза, км", "", Dlg.NUM, "например 350") }
                : new Dlg.Field[] { new Dlg.Field("Пробег, км", prefill > 0 ? Integer.toString(prefill) : "", Dlg.NUM, "142 424") };
        Dlg.form(a, "Пробег", text, f, "Сохранить", null, null, v -> {
            int add = v.length > 1 ? Fmt.parseInt(v[1]) : 0;
            int km = add > 0 ? cur + add : Fmt.parseInt(v[0]);
            if (add < 0 || add > 50_000) { Dlg.toast(a, "Столько не проезжают между записями — проверьте число"); return false; }
            if (km <= 0 || km > 2_000_000) { Dlg.toast(a, "Введите пробег в километрах"); return false; }
            if (cur > 0 && km < cur - 50) {
                Dlg.confirm(a, "Пробег меньше прежнего", "Было " + Fmt.km(cur) + ", вводите " + Fmt.km(km) + ". Сохранить?",
                        "Сохранить", false, () -> { b.realOdometerKm = km; a.changed(); });
                return true;
            }
            b.realOdometerKm = km;
            a.changed();
            if (add > 0) Dlg.toast(a, "Пробег: " + Fmt.km(km));
            return true;
        }, "Голосом", () -> a.startVoice(MainActivity.REQ_VOICE_ODO));
    }

    /** «Заменено»: пробег, дата, стоимость, заметка; стоимость можно сразу записать в журнал расходов. */
    static void markSvcNow(MainActivity a, int idx) { markSvcDialog(a, idx, false); }

    static void markSvcDialog(MainActivity a, int idx, boolean past) {
        OwnerBook b = a.book;
        OwnerBook.Svc s = b.svcItems().get(idx);
        final boolean[] toJournal = { true };
        LinearLayout bottom = Ui.col(a);
        bottom.addView(ScreenMoney.switchRow(a, "Добавить стоимость в журнал расходов (ТО)", !past, on -> toJournal[0] = on));
        toJournal[0] = !past;
        String costHint = s.cost > 0 ? "обычно ≈ " + Fmt.rub(s.cost) : "необязательно";
        Dlg.form(a, s.name, past ? "Прошлая замена — попадёт в историю." : null, new Dlg.Field[] {
                new Dlg.Field("Пробег, км", past ? "" : (b.realOdometerKm > 0 ? Integer.toString(b.realOdometerKm) : ""), Dlg.NUM,
                        s.intervalKm > 0 ? "" : "можно оставить пустым"),
                new Dlg.Field("Дата", Fmt.dmy(a.today()), Dlg.DATE),
                new Dlg.Field("Стоимость, ₽", "", Dlg.NUM, costHint),
                new Dlg.Field("Заметка", "", Dlg.TXT, "что ставили, где делали") }, past ? "Добавить" : "Отметить", null, bottom, v -> {
                    int km = Math.max(0, Fmt.parseInt(v[0]));
                    if (km == 0 && s.intervalKm > 0 && s.months == 0) { Dlg.toast(a, "Укажите пробег"); return false; }
                    String date = Fmt.parseDmy(v[1]) != null ? v[1] : "";
                    int rub = Math.max(0, Fmt.parseInt(v[2]));
                    b.markSvcDone(idx, km, date, rub, v[3]);
                    if (rub > 0 && toJournal[0]) {
                        OwnerBook.Expense e = new OwnerBook.Expense();
                        e.category = 1; e.amountRub = rub; e.odometerKm = km; e.date = date.isEmpty() ? Fmt.dmy(a.today()) : date;
                        e.note = "Замена: " + s.name + (v[3].isEmpty() ? "" : " — " + v[3]);
                        b.expenses.add(e);
                    }
                    a.changed();
                    Dlg.toast(a, "Записано" + (km > 0 ? " на " + Fmt.km(km) : ""));
                    return true;
                }, null, null);
    }

    static void editSvcKm(MainActivity a, OwnerBook.Svc s) {
        OwnerBook b = a.book;
        int init = s.lastKm > 0 ? s.lastKm : b.realOdometerKm;
        Dlg.form(a, s.name, "На каком пробеге делали замену?",
                new Dlg.Field[] { new Dlg.Field("Пробег замены, км", init > 0 ? Integer.toString(init) : "", Dlg.NUM) },
                "Сохранить", v -> {
                    int km = Math.max(0, Fmt.parseInt(v[0]));
                    b.setSvcLast(s.idx, km);
                    a.changed();
                    return true;
                });
    }

    static void editOsago(MainActivity a) {
        OwnerBook b = a.book;
        String init = b.osagoDate;
        if (init.isEmpty()) {
            Calendar c = a.today();
            c.add(Calendar.YEAR, 1);
            init = Fmt.dmy(c);
        }
        Dlg.pickDate(a, init, d -> { b.osagoDate = d; a.changed(); });
    }

    static void editVin(MainActivity a) {
        OwnerBook b = a.book;
        Dlg.form(a, "VIN-номер", "17 знаков: на стойке водительской двери, под лобовым стеклом слева и в СТС.",
                new Dlg.Field[] { new Dlg.Field("VIN", b.vinNumber, Dlg.CAPS, "XUFJA696JB3000000") }, "Сохранить", v -> {
                    String vin = v[0].toUpperCase().replace(" ", "");
                    b.vinNumber = vin;
                    a.changed();
                    if (!vin.isEmpty() && vin.length() != 17) Dlg.toast(a, "В VIN обычно 17 знаков — проверьте, сейчас " + vin.length());
                    return true;
                });
    }

    // ------------------------------------------------------------------ история замен и свои пункты

    static void buildHistory(MainActivity a, LinearLayout body, int idx) {
        OwnerBook b = a.book;
        List<OwnerBook.Svc> items = b.svcItems();
        if (idx < 0 || idx >= items.size()) { a.back(); return; }
        OwnerBook.Svc s = items.get(idx);
        a.add(body, Ui.text(a, s.name, 21, Ui.TEXT, true), 6);
        a.add(body, Ui.small(a, "Интервал: " + OwnerBook.intervalText(s) + (s.cost > 0 ? " · обычно ≈ " + Fmt.rub(s.cost) : "")), 4);
        LinearLayout btns = Ui.row(a);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        btns.addView(Ui.button(a, "Заменено", Icons.CHECK, Ui.BTN_PRI, v -> markSvcDialog(a, idx, false)), l1);
        btns.addView(Ui.button(a, "Прошлая замена", Icons.PLUS, Ui.BTN_SEC, v -> markSvcDialog(a, idx, true)), l2);
        a.add(body, btns, 12);
        if (!ScreenExtra.kit(a, s).isEmpty())
            a.add(body, Ui.button(a, "Запчасти к замене — в список покупок", Icons.CART, Ui.BTN_GHOST, v -> ScreenExtra.addKit(a, s)), 8);

        List<OwnerBook.SvcEvent> ev = b.eventsFor(s.key);
        body.addView(Ui.section(a, "История · " + Math.max(ev.size(), s.lastKm > 0 ? 1 : 0)));
        if (ev.isEmpty()) {
            if (s.lastKm > 0 || !s.lastDate.isEmpty()) {
                LinearLayout c = Ui.card(a);
                c.addView(Ui.text(a, (s.lastKm > 0 ? Fmt.km(s.lastKm) : s.lastDate), 15.5f, Ui.TEXT, true));
                c.addView(Ui.small(a, "Последняя отметка (дата не записана). Следующие замены будут копиться здесь списком."));
                body.addView(c, Ui.lpW());
            } else {
                body.addView(a.empty(Icons.HISTORY, "Замен пока нет", "Отмечайте «Заменено» — здесь соберётся вся история с ценами. Прошлые замены можно добавить кнопкой выше."), Ui.lpW());
            }
        } else {
            LinearLayout list = Ui.col(a);
            list.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
            list.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
            long sum = 0;
            for (int i = 0; i < ev.size(); i++) {
                OwnerBook.SvcEvent e = ev.get(i);
                sum += e.rub;
                if (i > 0) list.addView(rowDivider(a));
                LinearLayout r = Ui.row(a);
                r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
                r.setMinimumHeight(Ui.dp(58));
                r.setBackground(Ui.pressable(0x00000000, 0, 0));
                r.addView(Ui.iconBox(a, i == 0 ? Icons.CHECK : Icons.HISTORY, 38, Ui.ICONBOX, i == 0 ? Ui.TEXT : Ui.TEXT2));
                LinearLayout tx = Ui.col(a);
                tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
                String t = e.km > 0 ? Fmt.km(e.km) : (e.date.isEmpty() ? "—" : e.date);
                tx.addView(Ui.text(a, t, 15, Ui.TEXT, true));
                String sub = (e.km > 0 && !e.date.isEmpty() ? e.date : (e.km > 0 ? "дата не указана" : ""));
                if (i + 1 < ev.size() && e.km > 0 && ev.get(i + 1).km > 0) sub += (sub.isEmpty() ? "" : " · ") + "через " + Fmt.km(e.km - ev.get(i + 1).km);
                if (!e.note.isEmpty()) sub += (sub.isEmpty() ? "" : " · ") + e.note;
                if (!sub.isEmpty()) tx.addView(Ui.small(a, sub));
                r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (e.rub > 0) r.addView(Ui.text(a, Fmt.rub(e.rub), 14.5f, Ui.TEXT, true));
                r.setOnClickListener(v -> editEvent(a, idx, e));
                list.addView(r);
            }
            body.addView(list, Ui.lpW());
            if (sum > 0) a.add(body, Ui.small(a, "Всего по истории: " + Fmt.rub(sum)), 8);
        }
        if (s.custom != null) {
            body.addView(Ui.section(a, "Пункт"));
            LinearLayout r = Ui.row(a);
            LinearLayout.LayoutParams k1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            k1.setMargins(0, 0, Ui.dp(5), 0);
            LinearLayout.LayoutParams k2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            k2.setMargins(Ui.dp(5), 0, 0, 0);
            r.addView(Ui.button(a, "Изменить", Icons.PENCIL, Ui.BTN_SEC, v -> editCustomSvc(a, s.custom, null)), k1);
            r.addView(Ui.button(a, "Удалить", Icons.TRASH, Ui.BTN_DANGER, v -> Dlg.confirm(a, "Удалить пункт?", s.name + " и его история будут удалены.", "Удалить", true, () -> {
                b.removeCustomSvc(s.custom);
                Store.save(a, b);
                a.back();
            })), k2);
            body.addView(r, Ui.lpW());
        }
    }

    static void editEvent(MainActivity a, int idx, OwnerBook.SvcEvent e) {
        OwnerBook b = a.book;
        Dlg.form(a, "Запись истории", null, new Dlg.Field[] {
                new Dlg.Field("Пробег, км", e.km > 0 ? Integer.toString(e.km) : "", Dlg.NUM),
                new Dlg.Field("Дата", e.date, Dlg.DATE),
                new Dlg.Field("Стоимость, ₽", e.rub > 0 ? Integer.toString(e.rub) : "", Dlg.NUM),
                new Dlg.Field("Заметка", e.note, Dlg.TXT) }, "Сохранить", null, null, v -> {
                    e.km = Math.max(0, Fmt.parseInt(v[0]));
                    if (Fmt.parseDmy(v[1]) != null) e.date = v[1];
                    e.rub = Math.max(0, Fmt.parseInt(v[2]));
                    e.note = v[3];
                    b.recalcSvcLast(idx);
                    a.changed();
                    return true;
                }, "Удалить", () -> Dlg.confirm(a, "Удалить запись?", (e.km > 0 ? Fmt.km(e.km) + " " : "") + e.date, "Удалить", true, () -> {
                    b.deleteSvcEvent(idx, e);
                    a.changed();
                }));
    }

    static final Object[][] PRESETS = {
            { "Тормозная жидкость DOT 4", 40000, 24, 2500L },
            { "Салонный фильтр", 15000, 12, 1200L },
            { "Воздушный фильтр двигателя", 30000, 24, 1500L },
            { "Передние колодки (проверка / замена)", 30000, 0, 4000L },
            { "Задние колодки (проверка / замена)", 50000, 0, 3500L },
            { "Ремень генератора", 60000, 0, 3500L },
            { "Щётки стеклоочистителя", 0, 12, 1800L },
            { "Аккумулятор (проверка заряда)", 0, 12, 0L },
    };

    static void addCustomSvc(MainActivity a) {
        String[] names = new String[PRESETS.length + 1];
        for (int i = 0; i < PRESETS.length; i++) {
            OwnerBook.Svc t = new OwnerBook.Svc();
            t.intervalKm = (Integer) PRESETS[i][1]; t.months = (Integer) PRESETS[i][2];
            names[i] = PRESETS[i][0] + " — " + OwnerBook.intervalText(t);
        }
        names[PRESETS.length] = "Свой пункт…";
        Dlg.choice(a, "Добавить в регламент", names, -1, i -> editCustomSvc(a, null, i < PRESETS.length ? PRESETS[i] : null));
    }

    static void editCustomSvc(MainActivity a, OwnerBook.CustomSvc c, Object[] preset) {
        OwnerBook b = a.book;
        boolean isNew = c == null;
        String name = isNew ? (preset != null ? (String) preset[0] : "") : c.name;
        int km = isNew ? (preset != null ? (Integer) preset[1] : 0) : c.intervalKm;
        int mo = isNew ? (preset != null ? (Integer) preset[2] : 0) : c.months;
        long cost = isNew ? (preset != null ? (Long) preset[3] : 0) : c.cost;
        Dlg.form(a, isNew ? "Новый пункт регламента" : "Изменить пункт", "Напомню, когда наступит то, что раньше: пробег или срок. Ноль — не следить.",
                new Dlg.Field[] {
                        new Dlg.Field("Название", name, Dlg.TXT),
                        new Dlg.Field("Интервал, км", km > 0 ? Integer.toString(km) : "", Dlg.NUM, "0 — только по сроку"),
                        new Dlg.Field("Интервал, месяцев", mo > 0 ? Integer.toString(mo) : "", Dlg.NUM, "0 — только по пробегу"),
                        new Dlg.Field("Примерная стоимость, ₽", cost > 0 ? Long.toString(cost) : "", Dlg.NUM, "для прогноза расходов") },
                isNew ? "Добавить" : "Сохранить", null, null, v -> {
                    int k = Math.max(0, Fmt.parseInt(v[1])), m = Math.max(0, Fmt.parseInt(v[2]));
                    if (v[0].isEmpty()) { Dlg.toast(a, "Укажите название"); return false; }
                    if (k == 0 && m == 0) { Dlg.toast(a, "Нужен интервал: км или месяцы"); return false; }
                    if (isNew) {
                        b.addCustomSvc(v[0], k, m, Math.max(0, Fmt.parseInt(v[3])));
                        a.changed();
                        int idx = b.svcItems().size() - 1;
                        Dlg.confirm(a, "Когда меняли в последний раз?", "Отметьте прошлую замену — тогда сразу будет видно, сколько осталось.",
                                "Отметить", false, () -> markSvcDialog(a, idx, true));
                    } else {
                        c.name = v[0]; c.intervalKm = k; c.months = m; c.cost = Math.max(0, Fmt.parseInt(v[3]));
                        a.changed();
                    }
                    return true;
                }, null, null);
    }
}
