package ru.moykruz.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Быстрая заправка — одна панель снизу: сумма → «Сохранить».
 * Литры считаются по прошлой цене литра, марка бензина и «полный бак» запоминаются, пробег можно не вводить или «+350».
 * Открывается в приложении («+», долгое нажатие на «+»), поверх рабочего стола (виджет, плитка, ярлык) и после сканирования чека.
 */
final class QuickFuel {
    private QuickFuel() {}

    static final String[] GRADES = { "92", "95", "100" };
    static final String[] CATS = { "Заправка", "ТО и работы", "Запчасти", "Прочее" };

    /** Что известно заранее — из QR-кода чека. */
    static final class Init {
        int amount;
        String date, time;
        boolean receipt;
        android.net.Uri photo;
    }

    /** Открытая панель: окно и его содержимое (для экрана «Записано · Отменить»). */
    static final class Sheet {
        Activity a;
        Dialog d;
        LinearLayout box;
        boolean saved, closedOnce;
        EditText sum, liters, odo, note;
        TextView warn, priceInfo, odoInfo;
        Runnable save;

        /** Вместо формы — «Записано» с кнопкой «Отменить»; само закроется через 4 секунды. */
        void done(String head, String line, String sub, Runnable undo) {
            hideKeyboard(a, box);
            box.removeAllViews();
            box.addView(grip(a), gripLp());
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.FrameLayout ic = new android.widget.FrameLayout(a);
            ic.setBackground(Ui.round(Ui.OK & 0x33FFFFFF, 0, 22));
            android.widget.FrameLayout.LayoutParams il = new android.widget.FrameLayout.LayoutParams(Ui.dp(26), Ui.dp(26), Gravity.CENTER);
            ic.addView(Ui.icon(a, Icons.CHECK, 26, Ui.OK), il);
            r.addView(ic, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
            LinearLayout tx = Ui.col(a);
            tx.setPadding(Ui.dp(14), 0, 0, 0);
            tx.addView(Ui.text(a, head, 18, Ui.TEXT, true));
            tx.addView(Ui.text(a, line, 14, Ui.TEXT2, false), Ui.margins(Ui.lpW(), 0, 2, 0, 0));
            if (sub != null && !sub.isEmpty()) tx.addView(Ui.text(a, sub, 13, Ui.TEXT3, false), Ui.margins(Ui.lpW(), 0, 2, 0, 0));
            r.addView(tx, Ui.lpWeight(1));
            box.addView(r, Ui.margins(Ui.lpW(), 4, 10, 4, 14));
            final boolean[] gone = { false };
            Runnable close = () -> { if (gone[0]) return; gone[0] = true; try { d.dismiss(); } catch (Exception ignored) { } };
            LinearLayout btns = Ui.row(a);
            LinearLayout.LayoutParams l1 = Ui.lpWeight(1); l1.setMargins(0, 0, Ui.dp(5), 0);
            LinearLayout.LayoutParams l2 = Ui.lpWeight(1); l2.setMargins(Ui.dp(5), 0, 0, 0);
            btns.addView(Ui.button(a, "Отменить", Icons.CLOSE, Ui.BTN_GHOST, v -> {
                if (gone[0]) return;
                undo.run();
                Dlg.toast(a, "Запись отменена");
                close.run();
            }), l1);
            btns.addView(Ui.button(a, "Готово", Icons.CHECK, Ui.BTN_PRI, v -> close.run()), l2);
            box.addView(btns, Ui.lpW());
            box.postDelayed(close, 4000);
        }
    }

    interface Host {
        /** Запись уже в книжке. Сохранить и показать «Отменить» (undo вернёт книжку как было). */
        void saved(Sheet s, OwnerBook.Expense e, String line, String sub, Runnable undo);
        /** «Ещё поля»: открыть полную форму с уже введённым. */
        void more(ScreenMoney.Prefill p, int cat);
        /** Панель закрылась (после сохранения или без него). */
        void closed(boolean saved);
    }

    // ------------------------------------------------------------------ подсказки из журнала

    /** Последняя по дате заправка с литрами и суммой (для цены литра). */
    static OwnerBook.Expense latestFuel(OwnerBook b) {
        OwnerBook.Expense best = null;
        long bestDay = Long.MIN_VALUE;
        for (OwnerBook.Expense e : b.expenses) {
            if (e.category != 0 || e.liters <= 0.5 || e.amountRub <= 0) continue;
            int[] p = Fmt.parseDmy(e.date);
            long day = p == null ? Long.MIN_VALUE + 1 : Fmt.daysFromCivil(p[2], p[1], p[0]);
            if (day >= bestDay) { bestDay = day; best = e; }
        }
        return best;
    }

    /** Цена литра по прошлой заправке; 0 — неизвестна. */
    static double lastPrice(OwnerBook b) {
        OwnerBook.Expense e = latestFuel(b);
        if (e == null) return 0;
        double p = e.amountRub / e.liters;
        return p > 20 && p < 300 ? p : 0;
    }

    /** До трёх недавних сумм заправок — кнопками. */
    static List<Integer> recentAmounts(OwnerBook b) {
        List<Integer> r = new ArrayList<>();
        int seen = 0;
        for (int i = b.expenses.size() - 1; i >= 0 && r.size() < 3 && seen < 15; i--) {
            OwnerBook.Expense e = b.expenses.get(i);
            if (e.category != 0 || e.amountRub <= 0) continue;
            seen++;
            if (!r.contains(e.amountRub)) r.add(e.amountRub);
        }
        Collections.sort(r);
        return r;
    }

    /** Такая же сумма в тот же день — вероятно, этот чек уже записан. */
    static OwnerBook.Expense duplicate(OwnerBook b, int amount, String date) {
        if (amount <= 0) return null;
        for (OwnerBook.Expense e : b.expenses) if (e.amountRub == amount && date.equals(e.date)) return e;
        return null;
    }

    /** «143200» → 143200; «+350» или просто «350» при известном пробеге → было + 350; пусто → 0 (не знаю); -1 — ошибка. */
    static int parseOdo(String s, int was) {
        s = s == null ? "" : s.replace(" ", "").replace("\u00a0", "").trim();
        if (s.isEmpty()) return 0;
        boolean plus = s.startsWith("+");
        int v = Fmt.parseInt(plus ? s.substring(1) : s);
        if (v <= 0) return -1;
        if (plus) return was > 0 ? was + v : -1;
        if (was > 10000 && v < 3000) return was + v;   // короткое число — сколько проехали с прошлого раза
        return v;
    }

    static String defaultGrade(Activity a, OwnerBook b) {
        String g = Store.prefs(a).getString("qf_grade", null);
        if (g != null) return g;
        OwnerBook.Expense e = latestFuel(b);
        if (e != null && e.note != null) for (String x : GRADES) if (e.note.contains(x)) return x;
        return "95";
    }

    // ------------------------------------------------------------------ панель

    static Sheet show(Activity a, OwnerBook b, Init init, Host host) {
        final Sheet s = new Sheet();
        s.a = a;
        final boolean receipt = init != null && init.receipt;
        final String date = init != null && init.date != null ? init.date : Fmt.dmy(Calendar.getInstance());
        final double known = lastPrice(b);
        final double price = known > 0 ? known : b.calcRubPerL;
        final SharedPreferences pr = Store.prefs(a);
        final String[] grade = { defaultGrade(a, b) };
        final boolean[] full = { pr.getBoolean("qf_full", true) };
        final boolean[] keepPhoto = { true };
        final int[] cat = { 0 };
        final boolean[] litersTouched = { false }, settingLiters = { false };

        final Dialog d = new Dialog(a);
        s.d = d;
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final LinearLayout box = Ui.col(a);
        s.box = box;
        box.setBackground(Ui.round(Ui.CARD2, Ui.BORDER, 22));
        box.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(16));
        box.addView(grip(a), gripLp());

        // ---- заголовок
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        final TextView title = Ui.text(a, receipt ? "Чек: заправка" : "Заправка", 20, Ui.TEXT, true);
        head.addView(title, Ui.lpWeight(1));
        String when;
        if (receipt) when = date.length() >= 5 ? date.substring(0, 5) + (init.time == null || init.time.isEmpty() ? "" : " · " + init.time) : date;
        else when = "сегодня";
        head.addView(Ui.text(a, when, 13, Ui.TEXT3, false));
        box.addView(head, Ui.margins(Ui.lpW(), 4, 6, 4, 10));

        // ---- категория — только для чека: по QR не видно, что купили
        final LinearLayout fuelBox = Ui.col(a), noteBox = Ui.col(a);
        final LinearLayout amountsRow = Ui.row(a);
        if (receipt) {
            final LinearLayout cr = Ui.row(a);
            final Runnable[] redraw = new Runnable[1];
            redraw[0] = () -> {
                cr.removeAllViews();
                for (int k = 0; k < CATS.length; k++) {
                    final int kk = k;
                    cr.addView(Ui.chip(a, CATS[k], cat[0] == k, v -> {
                        Fx.tick(v);
                        cat[0] = kk;
                        redraw[0].run();
                        fuelBox.setVisibility(kk == 0 ? View.VISIBLE : View.GONE);
                        noteBox.setVisibility(kk == 0 ? View.GONE : View.VISIBLE);
                        title.setText("Чек: " + CATS[kk].toLowerCase());
                        if (s.note != null && kk != 0) s.note.setText(kk == 1 ? "ТО по чеку" : kk == 2 ? "Запчасти по чеку" : "");
                    }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
                }
            };
            redraw[0].run();
            box.addView(Ui.hscroll(a, cr), Ui.margins(Ui.lpW(), 0, 0, 0, 10));
        }

        // ---- сумма: крупно, клавиатура сразу на ней
        LinearLayout sumRow = Ui.row(a);
        sumRow.setGravity(Gravity.CENTER_VERTICAL);
        sumRow.setBackground(Ui.round(Ui.FIELD, Ui.BORDER_HI, 14));
        sumRow.setPadding(Ui.dp(16), Ui.dp(2), Ui.dp(16), Ui.dp(2));
        final EditText sum = new EditText(a);
        s.sum = sum;
        sum.setBackground(null);
        sum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        sum.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sum.setTextColor(Ui.TEXT);
        sum.setHintTextColor(Ui.TEXT3);
        sum.setHint("Сумма");
        sum.setInputType(InputType.TYPE_CLASS_NUMBER);
        sum.setSingleLine(true);
        sum.setImeOptions(EditorInfo.IME_ACTION_DONE);
        sum.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
        sum.setContentDescription("Сумма, рублей");
        if (init != null && init.amount > 0) sum.setText(Integer.toString(init.amount));
        sumRow.addView(sum, Ui.lpWeight(1));
        sumRow.addView(Ui.text(a, "₽", 26, Ui.TEXT3, true));
        box.addView(sumRow, Ui.lpW());

        final TextView warn = Ui.text(a, "", 13, Ui.WARN, true);
        s.warn = warn;
        warn.setVisibility(View.GONE);
        box.addView(warn, Ui.margins(Ui.lpW(), 4, 6, 4, 0));

        // ---- недавние суммы
        if (!receipt) {
            List<Integer> rec = recentAmounts(b);
            for (int v : rec) {
                amountsRow.addView(Ui.chip(a, Fmt.rub(v), false, x -> {
                    Fx.tick(x);
                    sum.setText(Integer.toString(v));
                    sum.setSelection(sum.getText().length());
                }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            }
            if (!rec.isEmpty()) fuelBox.addView(Ui.hscroll(a, amountsRow), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        }

        // ---- литры и пробег в одну строку
        LinearLayout two = Ui.row(a);
        two.setBaselineAligned(false);
        LinearLayout c1 = Ui.col(a), c2 = Ui.col(a);
        c1.addView(Ui.text(a, "Литров", 12.5f, Ui.TEXT3, true), Ui.margins(Ui.lpW(), 2, 0, 0, 4));
        final EditText lit = Ui.field(a, "0", "", Dlg.DEC);
        s.liters = lit;
        lit.setContentDescription("Залито литров");
        c1.addView(lit, Ui.lpW());
        final TextView priceInfo = Ui.text(a, "", 12, Ui.TEXT3, false);
        s.priceInfo = priceInfo;
        c1.addView(priceInfo, Ui.margins(Ui.lpW(), 2, 4, 0, 0));
        c2.addView(Ui.text(a, "Пробег, км", 12.5f, Ui.TEXT3, true), Ui.margins(Ui.lpW(), 2, 0, 0, 4));
        int est = b.realOdometerKm > 0 ? Store.estimateOdometer(a, b, Calendar.getInstance()) : 0;
        final EditText odo = Ui.field(a, est > 0 ? "≈ " + Fmt.num(est) : (b.realOdometerKm > 0 ? "+350" : "143 200"), "", InputType.TYPE_CLASS_PHONE);
        s.odo = odo;
        odo.setContentDescription("Пробег по одометру или плюс километры с прошлого раза");
        c2.addView(odo, Ui.lpW());
        final TextView odoInfo = Ui.text(a, "", 12, Ui.TEXT3, false);
        s.odoInfo = odoInfo;
        c2.addView(odoInfo, Ui.margins(Ui.lpW(), 2, 4, 0, 0));
        LinearLayout.LayoutParams p1 = Ui.lpWeight(1); p1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams p2 = Ui.lpWeight(1); p2.setMargins(Ui.dp(5), 0, 0, 0);
        two.addView(c1, p1);
        two.addView(c2, p2);
        fuelBox.addView(two, Ui.margins(Ui.lpW(), 0, 12, 0, 0));

        // ---- марка и «полный бак» — одной строкой, запоминаются
        final LinearLayout opts = Ui.row(a);
        opts.setGravity(Gravity.CENTER_VERTICAL);
        final Runnable[] drawOpts = new Runnable[1];
        drawOpts[0] = () -> {
            opts.removeAllViews();
            for (String g : GRADES) {
                opts.addView(Ui.chip(a, g, g.equals(grade[0]), v -> { Fx.tick(v); grade[0] = g; drawOpts[0].run(); }),
                        Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            }
            opts.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
            TextView fc = Ui.chip(a, full[0] ? "✓ Полный бак" : "Не до полного", full[0], v -> { Fx.tick(v); full[0] = !full[0]; drawOpts[0].run(); });
            fc.setContentDescription(full[0] ? "Полный бак, включено" : "Полный бак, выключено");
            opts.addView(fc, Ui.lpWrap());
        };
        drawOpts[0].run();
        fuelBox.addView(opts, Ui.margins(Ui.lpW(), 0, 12, 0, 0));
        box.addView(fuelBox, Ui.lpW());

        // ---- для чека не за бензин — что купили
        noteBox.addView(Ui.text(a, "Что купили", 12.5f, Ui.TEXT3, true), Ui.margins(Ui.lpW(), 2, 12, 0, 4));
        final EditText note = Ui.field(a, "Мойка, парковка, ОСАГО…", "", Dlg.TXT);
        s.note = note;
        noteBox.addView(note, Ui.lpW());
        noteBox.setVisibility(View.GONE);
        box.addView(noteBox, Ui.lpW());

        if (receipt && init.photo != null) {
            final LinearLayout pr0 = Ui.row(a);
            final Runnable[] dp0 = new Runnable[1];
            dp0[0] = () -> {
                pr0.removeAllViews();
                pr0.addView(Ui.chip(a, keepPhoto[0] ? "✓ Фото чека — в «Документы»" : "Фото чека не сохранять", keepPhoto[0],
                        v -> { Fx.tick(v); keepPhoto[0] = !keepPhoto[0]; dp0[0].run(); }), Ui.lpWrap());
            };
            dp0[0].run();
            box.addView(pr0, Ui.margins(Ui.lpW(), 0, 12, 0, 0));
        }

        // ---- кнопки
        LinearLayout btns = Ui.row(a);
        LinearLayout.LayoutParams b1 = Ui.lpWeight(1); b1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams b2 = Ui.lpWeight(1.35f); b2.setMargins(Ui.dp(5), 0, 0, 0);
        btns.addView(Ui.button(a, "Ещё поля", Icons.PENCIL, Ui.BTN_GHOST, v -> {
            ScreenMoney.Prefill p = new ScreenMoney.Prefill();
            p.amount = Math.max(0, Fmt.parseInt(sum.getText().toString()));
            p.date = date;
            if (init != null) p.photo = init.photo;
            if (cat[0] == 0) {
                p.liters = Math.max(0, Fmt.parseDouble(lit.getText().toString()));
                int o = parseOdo(odo.getText().toString(), b.realOdometerKm);
                if (o > 0) p.odo = o;
                p.full = full[0];
                p.note = "АИ-" + grade[0];
            } else {
                p.note = note.getText().toString().trim();
            }
            s.saved = true;   // не считать отменой: пользователь продолжает в полной форме
            host.more(p, cat[0]);
            hideKeyboard(a, box);
            d.dismiss();
        }), b1);
        btns.addView(Ui.button(a, "Сохранить", Icons.CHECK, Ui.BTN_PRI, v -> s.save.run()), b2);
        box.addView(btns, Ui.margins(Ui.lpW(), 0, 16, 0, 0));

        // ---- живые подсказки
        final Runnable refresh = () -> {
            int amount = Fmt.parseInt(sum.getText().toString());
            double l = Fmt.parseDouble(lit.getText().toString());
            if (cat[0] == 0 && !litersTouched[0]) {
                settingLiters[0] = true;
                lit.setText(amount > 0 && price > 0 ? Fmt.d2(amount / price) : "");
                settingLiters[0] = false;
            }
            if (litersTouched[0] && l > 0 && amount > 0) priceInfo.setText("выходит " + Fmt.d2(amount / l) + " ₽/л");
            else if (known > 0) priceInfo.setText("по " + Fmt.d2(price) + " ₽/л, как в прошлый раз");
            else priceInfo.setText("цена неизвестна — впишите литры");
            OwnerBook.Expense dup = duplicate(b, amount, date);
            if (dup != null) {
                warn.setText((receipt ? "Похоже, этот чек уже записан: " : "Сегодня уже есть запись на ") + Fmt.rub(dup.amountRub)
                        + (receipt ? " · " + dup.date : "") + ". Сохранить ещё раз?");
                warn.setVisibility(View.VISIBLE);
            } else {
                warn.setVisibility(View.GONE);
            }
        };
        final Runnable refreshOdo = () -> {
            String t = odo.getText().toString();
            int o = parseOdo(t, b.realOdometerKm);
            odoInfo.setTextColor(Ui.TEXT3);
            if (t.trim().isEmpty()) {
                odoInfo.setText(b.realOdometerKm > 0 ? "было " + Fmt.num(b.realOdometerKm) + " · можно +350 или пусто" : "можно оставить пустым");
            } else if (o < 0) {
                odoInfo.setText("число км или +N");
                odoInfo.setTextColor(Ui.WARN);
            } else if (b.realOdometerKm > 0 && o < b.realOdometerKm - 50) {
                odoInfo.setText("меньше прежнего (" + Fmt.num(b.realOdometerKm) + ")");
                odoInfo.setTextColor(Ui.WARN);
            } else if (o != Fmt.parseInt(t)) {
                odoInfo.setText("= " + Fmt.num(o) + " км");
            } else {
                odoInfo.setText(b.realOdometerKm > 0 ? "+" + Fmt.num(Math.max(0, o - b.realOdometerKm)) + " км с прошлого раза" : "");
            }
        };
        sum.addTextChangedListener(watcher(refresh));
        lit.addTextChangedListener(watcher(() -> {
            if (settingLiters[0]) return;   // подставили сами — не зацикливаться
            litersTouched[0] = !lit.getText().toString().trim().isEmpty();
            refresh.run();
        }));
        odo.addTextChangedListener(watcher(refreshOdo));
        refresh.run();
        refreshOdo.run();

        // ---- сохранение
        s.save = () -> {
            if (s.saved) return;
            boolean fuel = cat[0] == 0;
            int amount = Math.max(0, Fmt.parseInt(sum.getText().toString()));
            double l = fuel ? Math.max(0, Math.min(200, Fmt.parseDouble(lit.getText().toString()))) : 0;
            if (amount <= 0 && l > 0 && known > 0) amount = (int) Math.round(l * known);
            if (amount <= 0) {
                Dlg.toast(a, "Введите сумму");
                sum.requestFocus();
                showKeyboard(a, sum);
                return;
            }
            int o = fuel ? parseOdo(odo.getText().toString(), b.realOdometerKm) : b.realOdometerKm;
            if (o < 0) { Dlg.toast(a, "Пробег: число километров или «+350»"); odo.requestFocus(); return; }
            if (fuel && o > 0 && b.realOdometerKm > 0 && o < b.realOdometerKm - 50) {
                Dlg.toast(a, "Пробег меньше прежнего (" + Fmt.km(b.realOdometerKm) + "). Исправьте или оставьте пустым");
                odo.requestFocus();
                return;
            }
            if (o > 2_000_000) { Dlg.toast(a, "Слишком большой пробег"); return; }
            OwnerBook.Expense e = new OwnerBook.Expense();
            e.category = cat[0];
            e.date = date;
            e.amountRub = amount;
            e.odometerKm = Math.max(0, o);
            if (fuel) {
                e.liters = Math.round(l * 100) / 100.0;
                e.full = full[0];
                e.note = "АИ-" + grade[0];
                pr.edit().putString("qf_grade", grade[0]).putBoolean("qf_full", full[0]).apply();
            } else {
                String n = note.getText().toString().trim();
                e.note = n;
            }
            final int oldOdo = b.realOdometerKm;
            if (fuel && e.odometerKm > b.realOdometerKm) b.realOdometerKm = e.odometerKm;
            b.expenses.add(e);
            if (receipt && init.photo != null && keepPhoto[0]) {
                try { Docs.add(a, init.photo, "image/jpeg", "Чек " + e.date + " · " + Fmt.rub(e.amountRub), Docs.CAT_RECEIPT); }
                catch (Exception ignored) { }
            }
            s.saved = true;
            Fx.confirmTick(box);
            String line = Fmt.rub(e.amountRub) + (fuel && e.liters > 0 ? " · " + Fmt.dShort(e.liters) + " л · " + e.note : fuel ? " · " + e.note : e.note.isEmpty() ? "" : " · " + e.note);
            String sub = "";
            if (fuel) {
                OwnerBook.FuelStats fs = b.computeFuelStats();
                if (e.odometerKm <= 0) sub = "Без пробега — расход посчитается со следующей заправкой с пробегом";
                else if (!e.full) sub = "Неполный бак — расход посчитается после полного";
                else if (fs.lastL100 >= 4 && fs.lastL100 <= 25) sub = "Расход за бак: " + Fmt.d1(fs.lastL100) + " л/100 км";
                else if (fs.lastL100 > 0) sub = "Расход вышел " + Fmt.d1(fs.lastL100) + " л/100 — похоже, какая-то заправка не записана";
            }
            Runnable undo = () -> { b.expenses.remove(e); b.realOdometerKm = oldOdo; };
            host.saved(s, e, line, sub, undo);
        };
        sum.setOnEditorActionListener((v, id, ev) -> { if (id == EditorInfo.IME_ACTION_DONE) { s.save.run(); return true; } return false; });

        d.setContentView(box);
        d.setCanceledOnTouchOutside(true);
        d.setOnDismissListener(x -> {
            if (s.closedOnce) return;
            s.closedOnce = true;
            host.closed(s.saved);
        });
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            WindowManager.LayoutParams at = w.getAttributes();
            at.y = Ui.dp(8);
            w.setAttributes(at);
            w.getDecorView().setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
            int sw = a.getResources().getDisplayMetrics().widthPixels;
            if (sw > Ui.dp(600)) w.setLayout(Math.min(sw, Ui.dp(560)), ViewGroup.LayoutParams.WRAP_CONTENT);
            // из чека сумма уже есть — клавиатура не нужна, сразу «Сохранить»
            w.setSoftInputMode((receipt ? WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN : WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        if (!receipt) {
            sum.requestFocus();
            sum.setSelection(sum.getText().length());
        }
        d.show();
        return s;
    }

    // ------------------------------------------------------------------ мелочи

    static View grip(Activity a) {
        View g = new View(a);
        g.setBackground(Ui.round(Ui.BORDER_HI, 0, 3));
        return g;
    }

    static LinearLayout.LayoutParams gripLp() {
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(4));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        return gl;
    }

    static TextWatcher watcher(Runnable r) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { r.run(); }
        };
    }

    static void hideKeyboard(Activity a, View v) {
        try { ((InputMethodManager) a.getSystemService(Activity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0); }
        catch (Exception ignored) { }
    }

    static void showKeyboard(Activity a, View v) {
        try { ((InputMethodManager) a.getSystemService(Activity.INPUT_METHOD_SERVICE)).showSoftInput(v, InputMethodManager.SHOW_IMPLICIT); }
        catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ хозяин «поверх рабочего стола»

    /** Для окон без главного экрана (QuickFuelActivity, ScanActivity): сохранить в файл и показать «Записано · Отменить». */
    static Host standalone(Activity a, OwnerBook b, Runnable onCancel) {
        return new Host() {
            @Override public void saved(Sheet s, OwnerBook.Expense e, String line, String sub, Runnable undo) {
                Store.save(a, b);
                Store.markExternal(a);
                s.done(e.category == 0 ? "Заправка записана" : "Чек записан", line, sub, () -> {
                    undo.run();
                    Store.save(a, b);
                    Store.markExternal(a);
                });
            }
            @Override public void more(ScreenMoney.Prefill p, int cat) {
                android.content.Intent i = new android.content.Intent(a, MainActivity.class).setAction(MainActivity.ACT_FUEL)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra("qf_cat", cat).putExtra("qf_amount", p.amount).putExtra("qf_liters", p.liters)
                        .putExtra("qf_odo", p.odo).putExtra("qf_full", p.full == null || p.full)
                        .putExtra("qf_note", p.note).putExtra("qf_date", p.date);
                if (p.photo != null) i.putExtra("qf_photo", p.photo.toString());
                a.startActivity(i);
                a.finish();
            }
            @Override public void closed(boolean saved) {
                if (saved || onCancel == null) { if (!a.isFinishing()) a.finish(); }
                else onCancel.run();
            }
        };
    }
}
