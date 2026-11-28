package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** Блок «Итоги года» во вкладке «Статистика»: сколько стоил Круз за год и прогноз бюджета на следующий. */
final class ScreenYear {
    private ScreenYear() {}

    static void build(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();
        int curYear = today.get(Calendar.YEAR);
        int minYear = Math.min(curYear, b.firstExpenseYear(curYear));
        a.yearSel = Math.max(minYear, Math.min(curYear, a.yearSel));
        int year = a.yearSel;
        OwnerBook.YearSummary ys = b.computeYearSummary(year, today);

        // ---- выбор года ----
        LinearLayout sw = Ui.row(a);
        sw.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
        sw.setPadding(Ui.dp(6), Ui.dp(6), Ui.dp(6), Ui.dp(6));
        android.widget.FrameLayout prev = Ui.iconButton(a, Icons.CHEV_L, "Предыдущий год", v -> { a.yearSel--; a.render(false); });
        android.widget.FrameLayout next = Ui.iconButton(a, Icons.CHEV_R, "Следующий год", v -> { a.yearSel++; a.render(false); });
        prev.setEnabled(year > minYear); prev.setAlpha(year > minYear ? 1f : 0.3f);
        next.setEnabled(year < curYear); next.setAlpha(year < curYear ? 1f : 0.3f);
        sw.addView(prev);
        LinearLayout mid = Ui.col(a);
        mid.setGravity(Gravity.CENTER);
        mid.addView(Ui.small(a, year == curYear ? "этот год" : (year == curYear - 1 ? "прошлый год" : " ")));
        mid.addView(Ui.text(a, Integer.toString(year), 24, Ui.TEXT, true));
        sw.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sw.addView(next);
        a.add(body, sw, 0);

        if (ys.records == 0) {
            a.add(body, a.empty(Icons.CHART, "За " + year + " год записей нет",
                    "Добавляйте заправки и траты кнопкой «+» — здесь появятся итоги и прогноз на следующий год."), 10);
            if (b.expenses.isEmpty()) return;
        } else {
            // ---- главные цифры ----
            String diff = "—", diffHint = "нет данных за " + (year - 1);
            if (ys.prevTotal > 0) {
                long pct = Math.round((ys.total - ys.prevTotal) * 100.0 / ys.prevTotal);
                diff = (pct > 0 ? "+" : (pct < 0 ? "−" : "")) + Math.abs(pct) + " %";
                diffHint = "в " + (year - 1) + ": " + Fmt.rub(ys.prevTotal);
            }
            a.add(body, a.pair(
                    a.statCard(Icons.WALLET, "Всего за год", Fmt.rub(ys.total), ys.records + " " + Fmt.plural(ys.records, "запись", "записи", "записей")
                            + (ys.fills > 0 ? " · " + ys.fills + " " + Fmt.plural(ys.fills, "заправка", "заправки", "заправок") : "")),
                    a.statCard(Icons.GAUGE, "1 км (всё вместе)", ys.rubPerKm > 0 ? Fmt.d1(ys.rubPerKm) + " ₽" : "—",
                            ys.kmDriven > 0 ? "пробег " + Fmt.km(ys.kmDriven) : "нужны записи с пробегом")), 10);
            a.add(body, a.pair(
                    a.statCard(Icons.CHART, "К прошлому году", diff, diffHint),
                    a.statCard(Icons.CALENDAR, "В среднем в месяц", Fmt.rub(ys.total / monthsCounted(year, today)),
                            ys.bestMonth >= 0 ? "дороже всего: " + Fmt.MONTHS_FULL[ys.bestMonth] : null)), 10);

            // ---- категории ----
            body.addView(Ui.section(a, "Куда ушли деньги"));
            LinearLayout cats = Ui.card(a);
            int[] icons = ScreenMoney.CAT_ICONS;
            for (int k = 0; k < 4; k++) {
                LinearLayout r = Ui.row(a);
                r.setPadding(0, Ui.dp(k == 0 ? 2 : 10), 0, Ui.dp(2));
                r.addView(Ui.icon(a, icons[k], 18, Ui.TEXT2));
                TextView n = Ui.text(a, OwnerBook.CAT_NAMES[k], 14.5f, Ui.TEXT, false);
                n.setPadding(Ui.dp(10), 0, 0, 0);
                r.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                r.addView(Ui.text(a, Fmt.rub(ys.byCat[k]), 14.5f, Ui.TEXT, true));
                long pct = ys.total > 0 ? Math.round(ys.byCat[k] * 100.0 / ys.total) : 0;
                TextView p = Ui.text(a, pct + " %", 13, Ui.TEXT3, false);
                p.setGravity(Gravity.END);
                r.addView(p, new LinearLayout.LayoutParams(Ui.dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
                cats.addView(r);
                cats.addView(Ui.bar(a, ys.total > 0 ? (float) ys.byCat[k] / ys.total : 0, k == 0 ? Ui.ACCENT : Ui.BAR_DIM, 4),
                        Ui.margins(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(4)), 28, 6, 0, 0));
            }
            body.addView(cats, Ui.lpW());

            // ---- по месяцам ----
            body.addView(Ui.section(a, "По месяцам"));
            LinearLayout mc = Ui.card(a);
            long[] other = new long[12];
            String[] lab = new String[12];
            for (int k = 0; k < 12; k++) { other[k] = ys.monthly[k] - ys.monthlyFuel[k]; lab[k] = Fmt.MONTHS_SHORT[k].substring(0, 1).toUpperCase(); }
            LinearLayout lg = Ui.row(a);
            lg.addView(ScreenMoney.legendRow(a, Ui.ACCENT, "топливо"));
            lg.addView(Ui.hspace(a, 14));
            lg.addView(ScreenMoney.legendRow(a, Ui.BAR_DIM, "остальное"));
            mc.addView(lg);
            mc.addView(Ui.bars(a, ys.monthlyFuel, other, lab, year == curYear ? today.get(Calendar.MONTH) : -1, 150),
                    Ui.margins(Ui.lpW(), 0, 12, 0, 0));
            body.addView(mc, Ui.lpW());
        }

        // ---- прогноз ----
        body.addView(Ui.section(a, "Прогноз на " + ys.fcYear + " год"));
        LinearLayout fc = Ui.card(a);
        fcRow(a, fc, Icons.GAUGE, "Пробег", ys.fcKmFromLog ? "по темпу из журнала" : "оценка — мало записей с пробегом", Fmt.km(ys.fcKm));
        fcRow(a, fc, Icons.FUEL, "Топливо", Fmt.d1(ys.fcL100) + " л/100 · " + Fmt.d1(ys.fcPrice) + " ₽/л + 7 % на рост цен", Fmt.rub(ys.fcFuel));
        fcRow(a, fc, Icons.WRENCH, "ТО по регламенту",
                (ys.fcServiceList.isEmpty() ? "по пробегу" : ys.fcServiceList) + (ys.fcServiceUnknown ? " · отметьте замены в «ТО»" : ""), Fmt.rub(ys.fcService));
        fcRow(a, fc, Icons.SHIELD, "ОСАГО", ys.fcOsagoFromLog ? "как в прошлый раз (из журнала)" : "средняя оценка", Fmt.rub(ys.fcOsago));
        fcRow(a, fc, Icons.BOX, "Запчасти и прочее", "в среднем по вашим тратам", Fmt.rub(ys.fcOther));
        fc.addView(Ui.divider(a), Ui.margins(Ui.lpW(), 0, 12, 0, 12));
        LinearLayout tot = Ui.row(a);
        tot.setGravity(Gravity.BOTTOM);
        LinearLayout tl = Ui.col(a);
        tl.addView(Ui.small(a, "Итого на год"));
        tl.addView(Ui.text(a, "≈ " + Fmt.rub(ys.fcTotal), 24, Ui.TEXT, true));
        tot.addView(tl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout tr = Ui.col(a);
        tr.setGravity(Gravity.END);
        tr.addView(Ui.small(a, "в месяц"));
        tr.addView(Ui.text(a, Fmt.rub(ys.fcTotal / 12), 17, Ui.TEXT, true));
        tot.addView(tr);
        fc.addView(tot);
        StringBuilder notes = new StringBuilder();
        if (ys.total > 0) {
            long d = ys.fcTotal - ys.total;
            notes.append("Факт ").append(year).append(": ").append(Fmt.rub(ys.total)).append(" · разница ").append(d >= 0 ? "+" : "−").append(Fmt.rub(Math.abs(d)));
        }
        if (ys.fcKm > 0) {
            if (notes.length() > 0) notes.append('\n');
            notes.append("Километр в ").append(ys.fcYear).append(": ≈ ").append(Fmt.d1((double) ys.fcTotal / ys.fcKm)).append(" ₽ (бензин — ")
                    .append(Fmt.d1((double) ys.fcFuel / ys.fcKm)).append(")");
        }
        if (year == curYear && today.get(Calendar.MONTH) < 11) notes.append("\nГод ещё идёт — итоги растут до 31 декабря.");
        if (notes.length() > 0) fc.addView(Ui.small(a, notes.toString()), Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        body.addView(fc, Ui.lpW());

        a.add(body, Ui.button(a, "Поделиться отчётом", Icons.SHARE, Ui.BTN_SEC, v -> a.shareReport()), 14);
        TextView foot = Ui.small(a, "ТО считается по пробегу от отметок в разделе «ТО» и средним ценам 2026 года. Расход и цена — из журнала заправок.");
        foot.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, foot, 10);
    }

    /** Сколько месяцев учитывать для среднего: для текущего года — прошедшие, иначе 12. */
    static int monthsCounted(int year, Calendar today) {
        if (year != today.get(Calendar.YEAR)) return 12;
        return Math.max(1, today.get(Calendar.MONTH) + 1);
    }

    static void fcRow(MainActivity a, LinearLayout card, int icon, String title, String sub, String value) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(0, card.getChildCount() == 0 ? 0 : Ui.dp(12), 0, 0);
        LinearLayout ic = Ui.row(a);
        ic.addView(Ui.icon(a, icon, 18, Ui.TEXT2));
        ic.setPadding(0, Ui.dp(2), 0, 0);
        r.addView(ic);
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(10), 0, Ui.dp(8), 0);
        tx.addView(Ui.text(a, title, 14.5f, Ui.TEXT, false));
        tx.addView(Ui.small(a, sub));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.text(a, value, 14.5f, Ui.TEXT, true));
        card.addView(r);
    }
}
