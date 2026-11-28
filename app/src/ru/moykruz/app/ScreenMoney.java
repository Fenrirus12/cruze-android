package ru.moykruz.app;

import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Раздел «Расходы»: [Журнал | Статистика]. Статистика — топливо, итоги года с прогнозом, калькулятор поездки. */
final class ScreenMoney {
    private ScreenMoney() {}

    static final int[] CAT_ICONS = { Icons.FUEL, Icons.WRENCH, Icons.BOX, Icons.WALLET };
    static final int JOURNAL_PREVIEW = 15;

    static final int JOURNAL_LIMIT = 40;
    static final String[] FILTERS = { "Топливо", "ТО", "Запчасти", "Прочее" };

    static void build(MainActivity a, LinearLayout body) {
        a.add(body, Ui.segmented(a, new String[] { "Журнал", "Статистика" }, a.moneySeg, i -> { a.moneySeg = i; a.render(false); }), 6);
        if (a.moneySeg == 1) buildStats(a, body);
        else buildJournal(a, body);
    }

    /** Журнал: быстрые кнопки, фильтр по категориям, записи по месяцам, выгрузка. */
    static void buildJournal(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        LinearLayout add = Ui.row(a);
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        q1.setMargins(0, 0, Ui.dp(4), 0);
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        q2.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
        LinearLayout.LayoutParams q3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        q3.setMargins(Ui.dp(4), 0, 0, 0);
        add.addView(Ui.smallButton(a, "Заправка", Icons.FUEL, Ui.BTN_PRI, v -> editExpense(a, -1, 0)), q1);
        add.addView(Ui.smallButton(a, "Чек", Icons.QR, Ui.BTN_SEC, v -> a.scanReceipt()), q2);
        add.addView(Ui.smallButton(a, "Другое", Icons.PLUS, Ui.BTN_SEC, v -> a.addAction(2)), q3);
        a.add(body, add, 12);

        List<Integer> order = sortedIdx(b);
        if (order.isEmpty()) {
            a.add(body, a.empty(Icons.FUEL, "Пока пусто", "Добавьте заправку с литрами и пробегом — и я посчитаю реальный расход. "
                    + "Чек можно просто отсканировать по QR-коду."), 12);
            return;
        }
        int[] counts = new int[4];
        for (OwnerBook.Expense e : b.expenses) if (e.category >= 0 && e.category < 4) counts[e.category]++;
        LinearLayout chips = Ui.row(a);
        chips.addView(Ui.chip(a, "Все · " + b.expenses.size(), a.journalCat < 0, v -> { a.journalCat = -1; a.render(false); }), Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
        for (int i = 0; i < 4; i++) {
            if (counts[i] == 0) continue;
            final int k = i;
            chips.addView(Ui.chip(a, FILTERS[i] + " · " + counts[i], a.journalCat == i, v -> { a.journalCat = k; a.render(false); }),
                    Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
        }
        a.add(body, Ui.hscroll(a, chips), 12);

        List<Integer> shown = filtered(b, order, a.journalCat);
        if (shown.isEmpty()) {
            a.add(body, a.empty(CAT_ICONS[Math.max(0, a.journalCat)], "Здесь пусто", null), 12);
            return;
        }
        journalList(a, body, shown.subList(0, Math.min(JOURNAL_LIMIT, shown.size())));
        if (shown.size() > JOURNAL_LIMIT)
            a.add(body, Ui.button(a, "Все записи (" + shown.size() + ")", Icons.BOOK, Ui.BTN_SEC, v -> a.open(MainActivity.P_JOURNAL, 0)), 10);

        LinearLayout ex = Ui.row(a);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        ex.addView(Ui.button(a, "В Excel", Icons.TABLE, Ui.BTN_GHOST, v -> a.exportXlsx()), l1);
        ex.addView(Ui.button(a, "PDF-отчёт", Icons.DOC, Ui.BTN_GHOST, v -> a.exportPdf()), l2);
        a.add(body, ex, 12);
    }

    static List<Integer> filtered(OwnerBook b, List<Integer> order, int cat) {
        if (cat < 0) return order;
        List<Integer> r = new ArrayList<>();
        for (int i : order) if (b.expenses.get(i).category == cat) r.add(i);
        return r;
    }

    /** Статистика: топливо, итоги года с прогнозом, калькулятор поездки. */
    static void buildStats(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        OwnerBook.FuelStats fs = b.computeFuelStats();
        body.addView(Ui.section(a, "Топливо"));
        body.addView(a.pair(
                a.statCard(Icons.DROP, "Реальный расход", fs.avgL100 > 0 ? Fmt.d1(fs.avgL100) + " л/100" : "—",
                        fs.avgL100 > 0 ? "по " + Fmt.km(fs.distKm) : "нужно 2 заправки с литрами и пробегом"),
                a.statCard(Icons.FUEL, "Последний бак", fs.lastL100 > 0 ? Fmt.d1(fs.lastL100) + " л/100" : "—",
                        fs.fills > 0 ? "всего " + Fmt.dShort(Math.round(fs.totalLiters)) + " л за " + fs.fills + " " + Fmt.plural(fs.fills, "заправку", "заправки", "заправок") : "указывайте литры при заправке")));
        a.add(body, a.pair(
                a.statCard(Icons.TAG, "Цена литра", fs.lastRubPerL > 0 ? Fmt.d2(fs.lastRubPerL) + " ₽" : "—",
                        fs.avgRubPerL > 0 ? "в среднем " + Fmt.d2(fs.avgRubPerL) + " ₽" : null),
                a.statCard(Icons.GAUGE, "1 км на топливо", fs.rubPerKm > 0 ? Fmt.d2(fs.rubPerKm) + " ₽" : "—",
                        fs.rubPerKm > 0 ? "100 км ≈ " + Fmt.rub(Math.round(fs.rubPerKm * 100)) : null)), 10);
        if (fs.pendingPartial) {
            TextView pp = Ui.small(a, "Последние заправки — неполные: расход обновится после следующего полного бака.");
            pp.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            a.add(body, pp, 8);
        }

        normCard(a, body, fs);
        charts(a, body);

        body.addView(Ui.section(a, "Итоги года"));
        ScreenYear.build(a, body);

        body.addView(Ui.section(a, "Калькулятор поездки"));
        body.addView(tripCard(a), Ui.lpW());
    }

    // ------------------------------------------------------------------ норма расхода и графики

    /** Паспортный расход J300 (седан, рынок РФ): {город, трасса, смешанный}; [двигатель][коробка: 0 — АКПП, 1 — МКПП]. */
    static final double[][][] NORM = {
            { { 11.3, 5.8, 7.8 }, { 9.3, 5.3, 6.8 } },    // 1.8 141 л.с.
            { { 11.2, 5.8, 8.3 }, { 8.7, 5.2, 6.4 } },    // 1.6 124 л.с. (для АКПП — данные 1.6 АКПП)
            { { 11.2, 5.8, 8.3 }, { 9.6, 5.1, 7.3 } },    // 1.6 109 л.с.
    };

    static double[] norm(OwnerBook b) {
        int e = Math.max(0, Math.min(NORM.length - 1, b.engineType));
        return NORM[e][b.gearboxType == Kb.GBX_AT6 ? 0 : 1];
    }

    /** Сравнение реального расхода с паспортом: шкала трасса — смешанный — город и вывод одной фразой. */
    static void normCard(MainActivity a, LinearLayout body, OwnerBook.FuelStats fs) {
        OwnerBook b = a.book;
        double[] n = norm(b);
        LinearLayout c = Ui.card(a);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.text(a, "Расход и паспорт", 15.5f, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.small(a, Kb.ENGINE_SHORT[b.engineType] + " · " + Kb.GEARBOX_SHORT[b.gearboxType]));
        c.addView(head);
        LinearLayout row = Ui.row(a);
        row.setBaselineAligned(false);
        String[] cap = { "Трасса", "Смешанный", "Город" };
        double[] val = { n[1], n[2], n[0] };
        for (int i = 0; i < 3; i++) {
            LinearLayout col = Ui.col(a);
            col.addView(Ui.small(a, cap[i]));
            col.addView(Ui.text(a, Fmt.d1(val[i]), 17, Ui.TEXT2, true));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout you = Ui.col(a);
        you.addView(Ui.small(a, "У вас"));
        double r = fs.avgL100;
        int col = r <= 0 ? Ui.TEXT3 : r > n[0] * 1.2 ? Ui.CRIT : r > n[0] ? Ui.WARN : Ui.TEXT;
        you.addView(Ui.text(a, r > 0 ? Fmt.d1(r) : "—", 17, col, true));
        row.addView(you, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        if (r > 0) {
            double lo = n[1], hi = n[0] * 1.3;
            c.addView(Ui.bar(a, (float) ((r - lo) / (hi - lo)), col == Ui.TEXT ? Ui.ACCENT : col, 5), Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        }
        String verdict;
        if (r <= 0) verdict = "Добавьте две полные заправки с литрами и пробегом — сравню реальный расход с паспортом.";
        else if (r <= n[2]) verdict = "Экономно: на уровне смешанного цикла по паспорту или ниже.";
        else if (r <= n[0]) verdict = "В пределах паспорта. Чем больше города и пробок, тем ближе к городскому циклу — это нормально.";
        else if (r <= n[0] * 1.2) verdict = "Чуть выше городского цикла. Пробки, короткие поездки и зимний прогрев легко добавляют 10–20 %.";
        else verdict = "Заметно выше паспорта. Стоит проверить давление в шинах, воздушный фильтр, свечи и катушку зажигания, "
                + "термостат (мотор долго греется) и не подклинивают ли тормозные суппорты.";
        TextView vt = Ui.small(a, verdict + " Паспортные цифры получены на стенде — в реальной езде расход обычно выше.");
        c.addView(vt, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        a.add(body, c, 10);
    }

    static final String[] CHART_SEGS = { "Расход", "Цена литра", "₽ на км" };

    static void charts(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        body.addView(Ui.section(a, "Графики"));
        a.add(body, Ui.segmented(a, CHART_SEGS, a.chartSeg, i -> { a.chartSeg = i; a.render(true); }), 0);
        LinearLayout c = Ui.card(a);
        double[] v = null;
        String[] lb = null;
        String unit = "", cap = "", empty = "";
        int dec = 1;
        double ref = Double.NaN;
        String refLabel = null;
        if (a.chartSeg == 0) {
            List<OwnerBook.Point> pts = b.fuelSeries();
            if (pts.size() > 24) pts = pts.subList(pts.size() - 24, pts.size());
            if (pts.size() >= 2) {
                v = new double[pts.size()]; lb = new String[pts.size()];
                for (int i = 0; i < pts.size(); i++) { v[i] = pts.get(i).v; lb[i] = shortDate(pts.get(i).date); }
                ref = norm(b)[2];
                refLabel = "паспорт, смешанный " + Fmt.d1(ref);
            }
            unit = ""; cap = "Литров на 100 км по каждому полному баку";
            empty = "График появится после трёх полных заправок с литрами и пробегом.";
        } else if (a.chartSeg == 1) {
            List<OwnerBook.Point> pts = b.priceSeries(a.today());
            if (pts.size() > 40) pts = pts.subList(pts.size() - 40, pts.size());
            if (pts.size() >= 2) {
                v = new double[pts.size()]; lb = new String[pts.size()];
                for (int i = 0; i < pts.size(); i++) { v[i] = pts.get(i).v; lb[i] = shortDate(pts.get(i).date); }
            }
            unit = " ₽"; dec = 2; cap = "Цена литра по заправкам за год";
            empty = "Указывайте литры при заправке — и здесь будет видно, как дорожает бензин.";
        } else {
            long[][] mt = b.monthlyTotals(12, a.today());
            int[] km = b.monthlyKm(12, a.today());
            List<Double> vv = new ArrayList<>();
            List<String> ll = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                if (km[i] < 100) continue;
                vv.add((mt[0][i] + mt[1][i]) / (double) km[i]);
                ll.add(Fmt.MONTHS_SHORT[(int) mt[2][i] - 1]);
            }
            if (vv.size() >= 2) {
                v = new double[vv.size()]; lb = ll.toArray(new String[0]);
                for (int i = 0; i < v.length; i++) v[i] = vv.get(i);
            }
            unit = " ₽"; dec = 1; cap = "Все траты на километр по месяцам (топливо, ТО, запчасти, прочее)";
            empty = "Нужен пробег хотя бы в двух месяцах: указывайте его при заправках или обновляйте одометр.";
        }
        c.addView(Ui.small(a, cap));
        if (v == null) {
            TextView e = Ui.body(a, empty);
            c.addView(e, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        } else {
            Ui.Line ln = Ui.line(a, v, lb, unit, dec, 150);
            if (!Double.isNaN(ref)) ln.setRef(ref, refLabel);
            ln.setContentDescription(cap + ". Последнее значение: " + (dec == 2 ? Fmt.d2(v[v.length - 1]) : Fmt.d1(v[v.length - 1])) + unit);
            c.addView(ln, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        }
        a.add(body, c, 10);
    }

    static String shortDate(String dmy) {
        int[] p = Fmt.parseDmy(dmy);
        return p == null ? "" : p[0] + " " + Fmt.MONTHS_SHORT[p[1] - 1];
    }

    static void buildJournalPage(MainActivity a, LinearLayout body) {
        List<Integer> order = sortedIdx(a.book);
        if (!order.isEmpty()) {
            LinearLayout ex = Ui.row(a);
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l1.setMargins(0, 0, Ui.dp(5), 0);
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l2.setMargins(Ui.dp(5), 0, 0, 0);
            ex.addView(Ui.button(a, "В Excel", Icons.TABLE, Ui.BTN_SEC, v -> a.exportXlsx()), l1);
            ex.addView(Ui.button(a, "PDF-отчёт", Icons.DOC, Ui.BTN_SEC, v -> a.exportPdf()), l2);
            a.add(body, ex, 6);
        }
        if (order.isEmpty()) {
            a.add(body, a.empty(Icons.BOOK, "Журнал пуст", null), 8);
            return;
        }
        // длинный журнал подгружается порциями: первые 60 сразу, остальное — по кнопке, без перестройки экрана
        Appender ap = new Appender(a, body);
        final int[] pos = { Math.min(PAGE, order.size()) };
        ap.add(order.subList(0, pos[0]));
        if (pos[0] < order.size()) {
            final android.view.View[] more = new android.view.View[1];
            more[0] = Ui.button(a, "Показать ещё", Icons.CHEV_R, Ui.BTN_SEC, v -> {
                int to = Math.min(order.size(), pos[0] + PAGE);
                body.removeView(more[0]);
                ap.add(order.subList(pos[0], to));
                pos[0] = to;
                if (to < order.size()) { Ui.setButtonText((LinearLayout) more[0], "Показать ещё · осталось " + (order.size() - to)); body.addView(more[0]); }
            });
            Ui.setButtonText((LinearLayout) more[0], "Показать ещё · осталось " + (order.size() - pos[0]));
            a.add(body, more[0], 12);
        }
    }

    static final int PAGE = 60;

    /** Добавляет записи по месяцам в конец списка, помня текущий месяц между порциями. */
    static final class Appender {
        final MainActivity a; final LinearLayout body;
        LinearLayout card;
        String curKey;
        Appender(MainActivity a, LinearLayout body) { this.a = a; this.body = body; }

        void add(List<Integer> idx) {
            OwnerBook b = a.book;
            for (int i : idx) {
                OwnerBook.Expense e = b.expenses.get(i);
                int[] p = Fmt.parseDmy(e.date);
                String key = p == null ? "?" : (p[2] + "-" + p[1]);
                if (!key.equals(curKey) || card == null) {
                    curKey = key;
                    LinearLayout mh = Ui.row(a);
                    mh.setPadding(Ui.dp(4), Ui.dp(14), Ui.dp(4), Ui.dp(6));
                    String name = p == null ? "Без даты" : cap(Fmt.MONTHS_FULL[p[1] - 1]) + " " + p[2];
                    mh.addView(Ui.text(a, name, 14, Ui.TEXT2, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    if (p != null) mh.addView(Ui.text(a, Fmt.rub(b.monthTotal(p[2], p[1])), 13.5f, Ui.TEXT3, true));
                    body.addView(mh);
                    card = Ui.col(a);
                    card.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
                    card.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
                    card.setClipChildren(true);
                    body.addView(card, Ui.lpW());
                } else {
                    card.addView(ScreenCar.rowDivider(a));
                }
                card.addView(expenseRow(a, i));
            }
        }
    }

    static LinearLayout legendRow(MainActivity a, int color, String label) {
        LinearLayout r = Ui.row(a);
        android.view.View sw = new android.view.View(a);
        sw.setBackground(Ui.round(color, 0, 2));
        r.addView(sw, new LinearLayout.LayoutParams(Ui.dp(9), Ui.dp(9)));
        TextView t = Ui.small(a, label);
        t.setPadding(Ui.dp(6), 0, 0, 0);
        r.addView(t);
        return r;
    }

    /** Индексы записей, от новых к старым. */
    static List<Integer> sortedIdx(OwnerBook b) {
        List<Integer> r = new ArrayList<>();
        for (int i = 0; i < b.expenses.size(); i++) r.add(i);
        r.sort((x, y) -> {
            long dx = dayKey(b.expenses.get(x)), dy = dayKey(b.expenses.get(y));
            if (dx != dy) return Long.compare(dy, dx);
            return Integer.compare(y, x);
        });
        return r;
    }

    static long dayKey(OwnerBook.Expense e) {
        int[] p = Fmt.parseDmy(e.date);
        return p == null ? 0 : Fmt.daysFromCivil(p[2], p[1], p[0]);
    }

    /** Записи, сгруппированные по месяцам. */
    static void journalList(MainActivity a, LinearLayout body, List<Integer> idx) {
        new Appender(a, body).add(idx);
    }

    static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    static LinearLayout expenseRow(MainActivity a, int i) {
        OwnerBook.Expense e = a.book.expenses.get(i);
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
        r.setBackground(Ui.pressable(0x00000000, 0, 0));
        r.setMinimumHeight(Ui.dp(58));
        r.addView(Ui.iconBox(a, CAT_ICONS[e.category], 38, Ui.ICONBOX, Ui.TEXT));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        String title = e.note.isEmpty() ? OwnerBook.CAT_NAMES[e.category] : e.note;
        tx.addView(Ui.oneLine(Ui.text(a, title, 15, Ui.TEXT, true)));
        StringBuilder sub = new StringBuilder(e.date);
        if (e.liters > 0) sub.append(" · ").append(Fmt.dShort(e.liters)).append(" л").append(e.full ? "" : " (неполный)");
        if (e.odometerKm > 0) sub.append(" · ").append(Fmt.km(e.odometerKm));
        tx.addView(Ui.oneLine(Ui.small(a, sub.toString())));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.text(a, Fmt.rub(e.amountRub), 15, Ui.TEXT, true));
        r.setOnClickListener(v -> editExpense(a, i, e.category));
        Fx.swipeToDelete(r, () -> deleteExpense(a, i));   // смахнуть вбок — удалить (с отменой)
        return r;
    }

    // ------------------------------------------------------------------ калькулятор поездки

    static LinearLayout tripCard(MainActivity a) {
        OwnerBook b = a.book;
        LinearLayout c = Ui.card(a);
        LinearLayout r1 = Ui.row(a);
        EditText dist = Ui.field(a, "Расстояние", Fmt.dShort(b.calcDistKm), Dlg.NUM);
        r1.addView(dist, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView kmL = Ui.text(a, "км", 15, Ui.TEXT2, true);
        kmL.setPadding(Ui.dp(10), 0, Ui.dp(4), 0);
        r1.addView(kmL);
        c.addView(r1);

        TextView result = Ui.text(a, "", 24, Ui.TEXT, true);
        TextView detail = Ui.small(a, "");
        Runnable upd = () -> {
            double km = b.calcDistKm * (b.calcRoundTrip ? 2 : 1);
            double l100 = b.tripL100(), price = b.tripPrice();
            double lit = km * l100 / 100.0;
            result.setText("≈ " + Fmt.rub(Math.round(lit * price)) + "  ·  " + Fmt.d1(lit) + " л");
            detail.setText(Fmt.dShort(km) + " км × " + Fmt.d1(l100) + " л/100 × " + Fmt.d2(price) + " ₽/л");
        };
        dist.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c1, int a1) { }
            public void onTextChanged(CharSequence s, int st, int b1, int c1) { }
            public void afterTextChanged(Editable s) {
                double v = Fmt.parseDouble(s.toString());
                if (v > 0) { b.calcDistKm = v; a.dirty = true; upd.run(); }
            }
        });
        c.addView(switchRow(a, "Туда и обратно", b.calcRoundTrip, on -> { b.calcRoundTrip = on; a.dirty = true; upd.run(); }),
                Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        OwnerBook.FuelStats fs = b.computeFuelStats();
        boolean hasReal = fs.avgL100 > 0 || fs.lastRubPerL > 0;
        c.addView(switchRow(a, hasReal ? "Расход и цена из журнала заправок" : "Расход и цена из журнала (пока мало заправок)",
                b.calcUseReal, on -> { b.calcUseReal = on; a.changed(); }), Ui.lpW());
        c.addView(Ui.divider(a), Ui.margins(Ui.lpW(), 0, 6, 0, 12));
        c.addView(result);
        c.addView(detail, Ui.margins(Ui.lpW(), 0, 2, 0, 0));
        if (!b.calcUseReal || !hasReal) {
            c.addView(Ui.smallButton(a, "Расход " + Fmt.d1(b.calcFuelL100) + " л/100 · цена " + Fmt.d2(b.calcRubPerL) + " ₽", Icons.PENCIL, Ui.BTN_GHOST, v ->
                    Dlg.form(a, "Расход и цена", "Используются, когда в журнале мало заправок или переключатель выключен.",
                            new Dlg.Field[] { new Dlg.Field("Расход, л/100 км", Fmt.dShort(b.calcFuelL100), Dlg.DEC),
                                    new Dlg.Field("Цена литра, ₽", Fmt.dShort(b.calcRubPerL), Dlg.DEC) }, "Сохранить", vals -> {
                                double l = Fmt.parseDouble(vals[0]), p = Fmt.parseDouble(vals[1]);
                                if (l < 3 || l > 40 || p < 1) { Dlg.toast(a, "Проверьте числа"); return false; }
                                b.calcFuelL100 = l; b.calcRubPerL = p; a.changed(); return true;
                            })), Ui.margins(Ui.lpWrap(), -10, 8, 0, 0));
        }
        upd.run();
        return c;
    }

    interface OnToggle { void set(boolean on); }

    static LinearLayout switchRow(MainActivity a, String label, boolean on, OnToggle cb) {
        LinearLayout r = Ui.row(a);
        r.setMinimumHeight(Ui.dp(44));
        TextView t = Ui.text(a, label, 14.5f, Ui.TEXT2, false);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(a);
        sw.setChecked(on);
        int[][] st = { { android.R.attr.state_checked }, {} };
        sw.setThumbTintList(new ColorStateList(st, new int[] { Ui.light ? 0xFFFFFFFF : 0xFF0E0F12, Ui.light ? 0xFFFFFFFF : 0xFF8A9099 }));
        sw.setTrackTintList(new ColorStateList(st, new int[] { Ui.ACCENT, Ui.BORDER_HI }));
        sw.setOnCheckedChangeListener((v, c) -> cb.set(c));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }

    // ------------------------------------------------------------------ добавление и правка записи

    /** Предзаполнение новой записи (из QR-кода чека). */
    static final class Prefill {
        int amount, odo; double liters; Boolean full; String date, note, intro; android.net.Uri photo;
        /** выполнить после успешного сохранения (например, очистить купленное в списке покупок) */
        Runnable after;
    }

    /** idx = -1 — новая запись категории cat. */
    static void editExpense(MainActivity a, int idx, int cat) { editExpense(a, idx, cat, null); }

    static void editExpense(MainActivity a, int idx, int cat, Prefill pre) {
        OwnerBook b = a.book;
        boolean isNew = idx < 0;
        OwnerBook.Expense e = isNew ? new OwnerBook.Expense() : b.expenses.get(idx).copy();
        if (isNew) { e.category = cat; e.date = Fmt.dmy(a.today()); e.odometerKm = b.realOdometerKm; }
        if (pre != null) {
            e.amountRub = pre.amount;
            if (pre.date != null) e.date = pre.date;
            if (pre.liters > 0) e.liters = pre.liters;
            if (pre.odo > 0) e.odometerKm = pre.odo;
            if (pre.full != null) e.full = pre.full;
        }
        final int[] catSel = { e.category };
        boolean fuel = e.category == 0;
        String odo = e.odometerKm > 0 ? Integer.toString(e.odometerKm) : "";
        String preNote = pre != null && pre.note != null ? pre.note : null;
        Dlg.Field[] f;
        if (fuel) {
            String litHint = "для расчёта реального расхода";
            if (e.amountRub > 0 && b.tripPrice() > 0) litHint = "≈ " + Fmt.d1(e.amountRub / b.tripPrice()) + " л при " + Fmt.d2(b.tripPrice()) + " ₽/л";
            f = new Dlg.Field[] {
                    new Dlg.Field("Сумма, ₽", e.amountRub > 0 ? Integer.toString(e.amountRub) : "", Dlg.NUM, "2 500"),
                    new Dlg.Field("Залито литров", e.liters > 0 ? Fmt.dShort(e.liters) : "", Dlg.DEC, litHint),
                    new Dlg.Field("Пробег по одометру, км", odo, Dlg.NUM),
                    new Dlg.Field("Комментарий", preNote != null ? preNote : (isNew ? "АИ-95" : e.note), Dlg.TXT),
                    new Dlg.Field("Дата", e.date, Dlg.DATE) };
        } else {
            String def = isNew ? (cat == 1 ? "Плановое ТО / замена масла" : (cat == 2 ? "Покупка запчастей" : "")) : e.note;
            if (preNote != null) def = preNote;
            f = new Dlg.Field[] {
                    new Dlg.Field("Сумма, ₽", e.amountRub > 0 ? Integer.toString(e.amountRub) : "", Dlg.NUM),
                    new Dlg.Field("Пробег по одометру, км", odo, Dlg.NUM),
                    new Dlg.Field("Что сделали или купили", def, Dlg.TXT, cat == 3 ? "Мойка, парковка, ОСАГО…" : ""),
                    new Dlg.Field("Дата", e.date, Dlg.DATE) };
        }
        // при правке можно сменить категорию (кроме превращения в заправку — у неё другие поля)
        LinearLayout chips = null;
        if (!isNew && !fuel) {
            chips = Ui.row(a);
            final LinearLayout ch = chips;
            Runnable[] redraw = new Runnable[1];
            redraw[0] = () -> {
                ch.removeAllViews();
                for (int k = 1; k < 4; k++) {
                    final int kk = k;
                    TextView t = Ui.chip(a, OwnerBook.CAT_NAMES[k], catSel[0] == k, v -> { catSel[0] = kk; redraw[0].run(); });
                    ch.addView(t, Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
                }
            };
            redraw[0].run();
        }
        // снизу: «полный бак» для заправки и «сохранить фото чека» для записей из QR
        LinearLayout bottom = Ui.col(a);
        final boolean[] full = { e.full };
        final boolean[] keepPhoto = { true };
        if (fuel) {
            bottom.addView(switchRow(a, "Полный бак (до щелчка пистолета)", e.full, on -> full[0] = on));
            TextView h = Ui.small(a, "Неполные заправки прибавляются к следующему полному баку — так расход не скачет.");
            bottom.addView(h);
        }
        if (pre != null && pre.photo != null)
            bottom.addView(switchRow(a, "Сохранить фото чека в «Документы»", true, on -> keepPhoto[0] = on));
        String title = isNew ? (fuel ? "Заправка" : "Расход: " + OwnerBook.CAT_NAMES[cat]) : "Запись журнала";
        if (pre != null && pre.photo != null) title = "Чек: " + title.replace("Расход: ", "").toLowerCase();
        String intro = pre != null && pre.intro != null ? pre.intro : pre != null && pre.photo != null ? "Сумма и дата взяты из QR-кода. Проверьте и допишите остальное."
                : (isNew && fuel ? "Укажите литры и пробег — так приложение посчитает реальный расход." : null);
        Dlg.form(a, title, intro, f, isNew ? "Добавить" : "Сохранить", chips, bottom.getChildCount() > 0 ? bottom : null, v -> {
            int amount = Math.max(0, Fmt.parseInt(v[0]));
            if (fuel) {
                e.liters = Math.max(0, Math.min(200, Fmt.parseDouble(v[1])));
                e.odometerKm = Math.max(0, Fmt.parseInt(v[2]));
                e.note = v[3];
                if (Fmt.parseDmy(v[4]) != null) e.date = v[4];
                if (amount <= 0 && e.liters > 0) amount = (int) Math.round(e.liters * b.calcRubPerL);
                e.full = full[0];
            } else {
                e.odometerKm = Math.max(0, Fmt.parseInt(v[1]));
                e.note = v[2];
                if (Fmt.parseDmy(v[3]) != null) e.date = v[3];
                e.category = catSel[0];
            }
            if (amount <= 0) { Dlg.toast(a, "Укажите сумму"); return false; }
            e.amountRub = amount;
            if (e.odometerKm > b.realOdometerKm) b.realOdometerKm = e.odometerKm;   // пробег из чека обновляет одометр
            if (isNew) b.expenses.add(e); else b.expenses.set(idx, e);
            if (pre != null && pre.photo != null && keepPhoto[0]) {
                try { Docs.add(a, pre.photo, "image/jpeg", "Чек " + e.date + " · " + Fmt.rub(e.amountRub), Docs.CAT_RECEIPT); }
                catch (Exception ignored) { }
            }
            a.changed();
            if (pre != null && pre.after != null) pre.after.run();
            if (isNew && fuel) {
                OwnerBook.FuelStats fs = b.computeFuelStats();
                if (!e.full) Dlg.toast(a, "Неполный бак: расход посчитается после следующей полной заправки");
                else if (fs.lastL100 > 0) Dlg.toast(a, "Расход за последний бак: " + Fmt.d1(fs.lastL100) + " л/100 км");
                else if (e.liters > 0 && e.odometerKm > 0) Dlg.toast(a, "После следующей заправки появится реальный расход");
            }
            return true;
        }, isNew ? null : "Удалить", () -> deleteExpense(a, idx));
    }

    /** Удаление без лишнего вопроса — с отменой в снекбаре. */
    static void deleteExpense(MainActivity a, int idx) {
        OwnerBook b = a.book;
        if (idx < 0 || idx >= b.expenses.size()) return;
        OwnerBook.Expense e = b.expenses.remove(idx);
        a.changed();
        a.showUndo("Удалено: " + Fmt.rub(e.amountRub) + " · " + e.date, () -> {
            b.expenses.add(Math.min(idx, b.expenses.size()), e);
            a.changed();
        });
    }

    /** Чек распознан: спросить категорию и открыть запись с суммой и датой. */
    static void fromReceipt(MainActivity a, Receipt.Info info, android.net.Uri photo) {
        String head = Fmt.rub(Math.round(info.sum)) + " · " + info.date + (info.time.isEmpty() ? "" : " " + info.time);
        if (info.opType == 2 || info.opType == 4) head += " (возврат)";
        String[] cats = { "Заправка", "ТО и работы", "Запчасти", "Прочее (мойка, парковка…)" };
        Dlg.choice(a, "Чек: " + head, cats, -1, i -> {
            Prefill p = new Prefill();
            p.amount = (int) Math.round(info.sum);
            p.date = info.date;
            p.photo = photo;
            if (i != 0) p.note = i == 1 ? "ТО по чеку" : (i == 2 ? "Запчасти по чеку" : "");
            a.setTab(MainActivity.TAB_MONEY);
            editExpense(a, -1, i, p);
        });
    }
}
