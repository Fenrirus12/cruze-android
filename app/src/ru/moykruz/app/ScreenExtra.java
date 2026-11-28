package ru.moykruz.app;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** v3.0: шины, список покупок, напоминания по датам и поиск запчастей в магазинах. */
final class ScreenExtra {
    private ScreenExtra() {}

    // ================================================================== шины

    static void buildTires(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        if (b.tires.isEmpty()) {
            a.add(body, a.empty(Icons.GAUGE, "Комплектов пока нет",
                    "Добавьте летние и зимние шины: я буду считать пробег каждого комплекта, помнить, где они хранятся, и подскажу, когда протектор подходит к минимуму.",
                    "Добавить комплект", v -> editTire(a, null)), 6);
            tireTips(a, body);
            return;
        }
        OwnerBook.TireSet on = b.mountedTire();
        body.addView(Ui.section(a, "На машине"));
        if (on == null) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.body(a, "Не отмечено, какой комплект стоит сейчас."));
            c.addView(Ui.button(a, "Отметить установку", Icons.CHECK, Ui.BTN_PRI, v -> swap(a)), Ui.margins(Ui.lpW(), 0, 10, 0, 0));
            body.addView(c, Ui.lpW());
        } else {
            LinearLayout c = Ui.card(a);
            LinearLayout head = Ui.row(a);
            head.addView(Ui.iconBox(a, on.season == 0 ? Icons.SUN : Icons.SNOW, 42, Ui.ICONBOX, Ui.TEXT));
            LinearLayout ht = Ui.col(a);
            ht.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
            ht.addView(Ui.text(a, on.name.isEmpty() ? OwnerBook.TIRE_SEASONS[on.season] : on.name, 16.5f, Ui.TEXT, true));
            ht.addView(Ui.small(a, OwnerBook.TIRE_SEASONS[on.season] + (on.size.isEmpty() ? "" : " · " + on.size) + (on.year > 0 ? " · " + on.year + " г." : "")));
            head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            android.widget.FrameLayout ed = Ui.iconButton(a, Icons.PENCIL, "Изменить", v -> editTire(a, on));
            head.addView(ed);
            c.addView(head);
            LinearLayout st = Ui.row(a);
            st.addView(stat(a, "Пробег комплекта", Fmt.km(b.tireKm(on))), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            st.addView(stat(a, "Стоят с", on.mountDate.isEmpty() ? (on.mountedAt > 1 ? Fmt.km(on.mountedAt) : "—") : on.mountDate),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            c.addView(st, Ui.margins(Ui.lpW(), 0, 14, 0, 0));
            treadBlock(a, c, on);
            LinearLayout btns = Ui.row(a);
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l1.setMargins(0, 0, Ui.dp(5), 0);
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            l2.setMargins(Ui.dp(5), 0, 0, 0);
            btns.addView(Ui.button(a, "Переобуться", Icons.SYNC, Ui.BTN_PRI, v -> swap(a)), l1);
            btns.addView(Ui.button(a, "Замер", Icons.PENCIL, Ui.BTN_SEC, v -> measureTread(a, on)), l2);
            c.addView(btns, Ui.margins(Ui.lpW(), 0, 14, 0, 0));
            body.addView(c, Ui.lpW());
        }
        List<OwnerBook.TireSet> rest = new ArrayList<>();
        for (OwnerBook.TireSet t : b.tires) if (t != on) rest.add(t);
        if (!rest.isEmpty()) {
            body.addView(Ui.section(a, "В хранении · " + rest.size()));
            LinearLayout list = ScreenService.listCard(a);
            for (int i = 0; i < rest.size(); i++) {
                OwnerBook.TireSet t = rest.get(i);
                if (i > 0) list.addView(ScreenCar.rowDivider(a));
                String sub = OwnerBook.TIRE_SEASONS[t.season] + " · " + Fmt.km(b.tireKm(t))
                        + (t.tread > 0 ? " · " + Fmt.d1(t.tread) + " мм" : "") + (t.storage.isEmpty() ? "" : " · " + t.storage);
                LinearLayout r = a.listRow(t.season == 0 ? Icons.SUN : Icons.SNOW, sub, t.name.isEmpty() ? OwnerBook.TIRE_SEASONS[t.season] : t.name,
                        false, v -> editTire(a, t));
                swapLabel(r);
                list.addView(r);
            }
            body.addView(list, Ui.lpW());
        }
        a.add(body, Ui.button(a, "Добавить комплект", Icons.PLUS, Ui.BTN_GHOST, v -> editTire(a, null)), 10);
        tireTips(a, body);
    }

    /** В listRow подпись идёт сверху мелко — для шин удобнее наоборот: название крупно, детали ниже. */
    static void swapLabel(LinearLayout r) {
        LinearLayout tx = (LinearLayout) r.getChildAt(1);
        android.view.View small = tx.getChildAt(0);
        tx.removeViewAt(0);
        tx.addView(small);
    }

    static LinearLayout stat(MainActivity a, String cap, String val) {
        LinearLayout l = Ui.col(a);
        l.addView(Ui.small(a, cap));
        l.addView(Ui.oneLine(Ui.text(a, val, 17, Ui.TEXT, true)));
        return l;
    }

    static void treadBlock(MainActivity a, LinearLayout c, OwnerBook.TireSet t) {
        double min = OwnerBook.tireMin(t), fresh = t.season == 0 || t.season == 3 ? 8.0 : 10.0;
        LinearLayout r = Ui.row(a);
        r.addView(Ui.small(a, "Протектор"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int col = t.tread <= 0 ? Ui.TEXT3 : t.tread < min ? Ui.CRIT : t.tread < min + 1 ? Ui.WARN : Ui.TEXT;
        r.addView(Ui.text(a, t.tread > 0 ? Fmt.d1(t.tread) + " мм" + (t.treadDate.isEmpty() ? "" : " · " + t.treadDate) : "не мерили", 13.5f, col, true));
        c.addView(r, Ui.margins(Ui.lpW(), 0, 14, 0, 6));
        float ratio = t.tread > 0 ? (float) Math.max(0.03, Math.min(1, (t.tread - min) / (fresh - min))) : 0;
        c.addView(Ui.bar(a, ratio, col == Ui.TEXT ? Ui.BAR_DIM : col, 5));
        c.addView(Ui.small(a, "Минимум по закону: " + Fmt.d1(min) + " мм" + (min == 4.0 ? " для зимних" : " для летних") + ". Новая шина — около " + Fmt.d1(fresh) + " мм."),
                Ui.margins(Ui.lpW(), 0, 6, 0, 0));
    }

    static void tireTips(MainActivity a, LinearLayout body) {
        TextView t = Ui.small(a, "Давление — по табличке на стойке водительской двери, мерить на холодных шинах. Колёса Круза: 5×105, ЦО 56,6, "
                + "болты затягивать крест-накрест моментом 140 Н·м, через 50 км проверить. Протектор удобно мерить монеткой или линейкой-глубиномером в нескольких местах.");
        t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, t, 12);
    }

    static void editTire(MainActivity a, OwnerBook.TireSet t) {
        OwnerBook b = a.book;
        boolean isNew = t == null;
        final int[] season = { isNew ? (a.today().get(Calendar.MONTH) >= 8 || a.today().get(Calendar.MONTH) <= 2 ? 1 : 0) : t.season };
        LinearLayout chips = Ui.row(a);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            chips.removeAllViews();
            String[] short_ = { "Лето", "Шипы", "Липучка", "Всесезон" };
            for (int k = 0; k < 4; k++) {
                final int kk = k;
                chips.addView(Ui.chip(a, short_[k], season[0] == k, v -> { season[0] = kk; redraw[0].run(); }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            }
        };
        redraw[0].run();
        android.widget.HorizontalScrollView hs = Ui.hscroll(a, chips);
        Dlg.form(a, isNew ? "Новый комплект" : "Комплект шин", null, new Dlg.Field[] {
                new Dlg.Field("Марка и модель", isNew ? "" : t.name, Dlg.TXT, "Nokian Hakkapeliitta 10"),
                new Dlg.Field("Размер", isNew ? "" : t.size, Dlg.TXT, "205/60 R16"),
                new Dlg.Field("Где хранятся", isNew ? "" : t.storage, Dlg.TXT, "гараж, шиномонтаж на Ленина…"),
                new Dlg.Field("Год выпуска (DOT)", isNew || t.year <= 0 ? "" : Integer.toString(t.year), Dlg.NUM, "по 4 цифрам на боковине: 3522 → 2022"),
                new Dlg.Field("Уже проехали на них, км", isNew || t.km <= 0 ? "" : Integer.toString(t.km), Dlg.NUM, "если не знаете — оставьте пустым") },
                isNew ? "Добавить" : "Сохранить", hs, v -> {
                    OwnerBook.TireSet x = isNew ? new OwnerBook.TireSet() : t;
                    x.name = v[0]; x.size = v[1]; x.storage = v[2];
                    int y = Fmt.parseInt(v[3]);
                    x.year = y >= 1990 && y <= 2100 ? y : 0;
                    x.km = Math.max(0, Fmt.parseInt(v[4]));
                    x.season = season[0];
                    if (isNew) {
                        x.id = b.nextId(0);
                        b.tires.add(x);
                        a.changed();
                        if (b.mountedTire() == null)
                            Dlg.confirm(a, "Этот комплект сейчас на машине?", "Тогда с текущего пробега начну считать его километры.", "Да, стоит",
                                    false, () -> { b.swapTires(x, Math.max(1, b.realOdometerKm), Fmt.dmy(a.today())); a.changed(); });
                    } else a.changed();
                    return true;
                }, isNew ? null : "Удалить", () -> {
                    int pos = b.tires.indexOf(t);
                    b.tires.remove(t);
                    a.changed();
                    a.showUndo("Комплект удалён", () -> { b.tires.add(Math.min(pos, b.tires.size()), t); a.changed(); });
                });
    }

    static void measureTread(MainActivity a, OwnerBook.TireSet t) {
        Dlg.form(a, "Замер протектора", "Минимальная глубина по нескольким местам, мм. Минимум по закону — " + Fmt.d1(OwnerBook.tireMin(t)) + " мм.",
                new Dlg.Field[] { new Dlg.Field("Остаток, мм", t.tread > 0 ? Fmt.d1(t.tread) : "", Dlg.DEC, "например 6,5") }, "Сохранить", v -> {
                    double d = Fmt.parseDouble(v[0]);
                    if (d <= 0 || d > 20) { Dlg.toast(a, "Введите глубину в миллиметрах"); return false; }
                    t.tread = Math.round(d * 10) / 10.0;
                    t.treadDate = Fmt.dmy(a.today());
                    a.changed();
                    return true;
                });
    }

    /** Переобуться: какой комплект ставим → пробег и дата. */
    static void swap(MainActivity a) { swap(a, null); }

    static void swap(MainActivity a, Runnable after) {
        OwnerBook b = a.book;
        OwnerBook.TireSet cur = b.mountedTire();
        List<OwnerBook.TireSet> cand = new ArrayList<>();
        for (OwnerBook.TireSet t : b.tires) if (t != cur) cand.add(t);
        if (cand.isEmpty()) {
            Dlg.confirm(a, "Нечего ставить", "Добавьте второй комплект — тогда можно будет отмечать переобувку.", "Добавить", false, () -> editTire(a, null));
            return;
        }
        String[] names = new String[cand.size()];
        for (int i = 0; i < cand.size(); i++) {
            OwnerBook.TireSet t = cand.get(i);
            names[i] = (t.name.isEmpty() ? OwnerBook.TIRE_SEASONS[t.season] : t.name + " · " + OwnerBook.TIRE_SEASONS[t.season].toLowerCase());
        }
        Dlg.choice(a, "Что ставим?", names, -1, i -> {
            OwnerBook.TireSet to = cand.get(i);
            Dlg.form(a, "Переобувка", cur == null ? null : "Снимаем: " + (cur.name.isEmpty() ? OwnerBook.TIRE_SEASONS[cur.season] : cur.name) + ". Его пробег сохранится.",
                    new Dlg.Field[] {
                            new Dlg.Field("Пробег, км", b.realOdometerKm > 0 ? Integer.toString(b.realOdometerKm) : "", Dlg.NUM),
                            new Dlg.Field("Дата", Fmt.dmy(a.today()), Dlg.DATE) }, "Переобуто", v -> {
                        int km = Math.max(0, Fmt.parseInt(v[0]));
                        if (km > b.realOdometerKm) b.realOdometerKm = km;
                        int before = cur != null ? b.tireKm(cur) : 0;
                        b.swapTires(to, km > 0 ? km : b.realOdometerKm, Fmt.parseDmy(v[1]) != null ? v[1] : Fmt.dmy(a.today()));
                        a.changed();
                        Dlg.toast(a, cur != null ? "Готово. Снятый комплект прошёл " + Fmt.km(before) : "Готово");
                        if (after != null) after.run();
                        return true;
                    });
        });
    }

    // ================================================================== список покупок

    static void buildShop(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        LinearLayout btns = Ui.row(a);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        btns.addView(Ui.button(a, "Добавить", Icons.PLUS, Ui.BTN_PRI, v -> editShop(a, null)), l1);
        btns.addView(Ui.button(a, "К замене", Icons.WRENCH, Ui.BTN_SEC, v -> pickKit(a)), l2);
        a.add(body, btns, 6);
        if (b.shop.isEmpty()) {
            a.add(body, a.empty(Icons.BOX, "Список пуст",
                    "Нажмите «К замене» — и я сам соберу всё нужное для замены масла, свечей или антифриза: с артикулами под ваш мотор. "
                            + "Или добавьте любую позицию вручную.", null, null), 12);
            return;
        }
        List<OwnerBook.ShopItem> todo = new ArrayList<>(), done = new ArrayList<>();
        for (OwnerBook.ShopItem it : b.shop) (it.done ? done : todo).add(it);
        long left = 0, bought = 0;
        boolean unknown = false;
        for (OwnerBook.ShopItem it : todo) { left += (long) it.price * it.qty; if (it.price == 0) unknown = true; }
        for (OwnerBook.ShopItem it : done) bought += (long) it.price * it.qty;
        if (!todo.isEmpty()) {
            body.addView(Ui.section(a, "Купить · " + todo.size()));
            body.addView(shopList(a, todo), Ui.lpW());
            if (left > 0 || unknown) {
                TextView t = Ui.small(a, (left > 0 ? "Примерно " + Fmt.rub(left) : "") + (unknown ? (left > 0 ? " + " : "") + "цена не у всех позиций" : "")
                        + ". Нажмите — отметить купленное, подержите — изменить, найти в магазинах или удалить.");
                t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
                a.add(body, t, 8);
            }
        }
        if (!done.isEmpty()) {
            body.addView(Ui.section(a, "Куплено · " + done.size()));
            body.addView(shopList(a, done), Ui.lpW());
            LinearLayout r = Ui.row(a);
            if (bought > 0)
                r.addView(Ui.button(a, "В журнал · " + Fmt.rub(bought), Icons.BOOK, Ui.BTN_SEC, v -> boughtToJournal(a)), l1);
            r.addView(Ui.button(a, "Убрать купленное", Icons.TRASH, Ui.BTN_GHOST, v -> {
                List<OwnerBook.ShopItem> old = new ArrayList<>(b.shop);
                b.shop.removeIf(x -> x.done);
                a.changed();
                a.showUndo("Купленное убрано", () -> { b.shop.clear(); b.shop.addAll(old); a.changed(); });
            }), bought > 0 ? l2 : Ui.lpWeight(1));
            a.add(body, r, 10);
        }
    }

    static LinearLayout shopList(MainActivity a, List<OwnerBook.ShopItem> items) {
        LinearLayout list = ScreenService.listCard(a);
        for (int i = 0; i < items.size(); i++) {
            OwnerBook.ShopItem it = items.get(i);
            if (i > 0) list.addView(ScreenCar.rowDivider(a));
            StringBuilder sub = new StringBuilder();
            if (!it.code.isEmpty()) sub.append(it.brand.isEmpty() ? "" : it.brand + " ").append(it.code);
            if (it.qty > 1) sub.append(sub.length() > 0 ? " · " : "").append(it.qty).append(" шт.");
            if (it.price > 0) sub.append(sub.length() > 0 ? " · " : "").append(Fmt.rub((long) it.price * it.qty));
            LinearLayout r = Ui.checkRow(a, it.done, it.name, sub, v -> { it.done = !it.done; a.changed(); });
            r.setOnLongClickListener(v -> { shopMenu(a, it); return true; });
            list.addView(r);
        }
        return list;
    }

    static void shopMenu(MainActivity a, OwnerBook.ShopItem it) {
        List<String> opts = new ArrayList<>();
        opts.add("Изменить");
        if (!it.code.isEmpty()) { opts.add("Найти в магазинах"); opts.add("Скопировать номер"); }
        opts.add("Удалить");
        Dlg.choice(a, it.name, opts.toArray(new String[0]), -1, i -> {
            String o = opts.get(i);
            if (o.equals("Изменить")) editShop(a, it);
            else if (o.equals("Найти в магазинах")) searchShops(a, it.code, it.name, it.brand, false);
            else if (o.equals("Скопировать номер")) a.copy(it.code, it.name);
            else removeShop(a, it);
        });
    }

    static void removeShop(MainActivity a, OwnerBook.ShopItem it) {
        OwnerBook b = a.book;
        int pos = b.shop.indexOf(it);
        b.shop.remove(it);
        a.changed();
        a.showUndo("Удалено: " + it.name, () -> { b.shop.add(Math.min(pos, b.shop.size()), it); a.changed(); });
    }

    static void editShop(MainActivity a, OwnerBook.ShopItem it) {
        OwnerBook b = a.book;
        boolean isNew = it == null;
        Dlg.form(a, isNew ? "В список покупок" : "Позиция", null, new Dlg.Field[] {
                new Dlg.Field("Что купить", isNew ? "" : it.name, Dlg.TXT, "Колодки передние"),
                new Dlg.Field("Артикул", isNew ? "" : it.code, Dlg.CAPS, "необязательно"),
                new Dlg.Field("Количество", isNew ? "1" : Integer.toString(it.qty), Dlg.NUM),
                new Dlg.Field("Цена за штуку, ₽", isNew || it.price <= 0 ? "" : Integer.toString(it.price), Dlg.NUM, "для подсчёта суммы") },
                isNew ? "Добавить" : "Сохранить", null, v -> {
                    if (v[0].isEmpty()) { Dlg.toast(a, "Напишите, что купить"); return false; }
                    OwnerBook.ShopItem x = isNew ? new OwnerBook.ShopItem() : it;
                    x.name = v[0]; x.code = v[1].replace(" ", ""); x.qty = Math.max(1, Fmt.parseInt(v[2])); x.price = Math.max(0, Fmt.parseInt(v[3]));
                    if (isNew) b.shop.add(x);
                    a.changed();
                    return true;
                }, isNew ? null : "Удалить", () -> removeShop(a, it));
    }

    static void boughtToJournal(MainActivity a) {
        OwnerBook b = a.book;
        long sum = 0;
        StringBuilder note = new StringBuilder();
        for (OwnerBook.ShopItem it : b.shop) {
            if (!it.done) continue;
            sum += (long) it.price * it.qty;
            if (note.length() > 0) note.append(", ");
            note.append(it.name.replaceAll(" \\(аналог.*\\)$", ""));
        }
        if (sum <= 0) return;
        ScreenMoney.Prefill p = new ScreenMoney.Prefill();
        p.amount = (int) Math.min(Integer.MAX_VALUE, sum);
        p.note = note.length() > 120 ? note.substring(0, 117) + "…" : note.toString();
        p.after = () -> { b.shop.removeIf(x -> x.done); a.changed(); };
        ScreenMoney.editExpense(a, -1, 2, p);
    }

    static void pickKit(MainActivity a) {
        List<OwnerBook.Svc> items = a.book.svcItems();
        String[] n = new String[items.size()];
        for (int i = 0; i < items.size(); i++) n[i] = items.get(i).name;
        Dlg.choice(a, "Собрать покупки к замене", n, -1, i -> addKit(a, items.get(i)));
    }

    /** Артикулы для замены из справочника под мотор и коробку: {код, количество}. */
    static final Object[][] KITS = {
            { "oil", new String[] { "93185674", "96879797", "90528145", "1942003" }, new int[] { 1, 1, 1, 1 } },
            { "atf", new String[] { "93165414" }, new int[] { 4 } },
            { "plugs", new String[] { "25193474" }, new int[] { 1 } },
            { "coolant", new String[] { "93170402" }, new int[] { 3 } },
            { "grm", new String[] { "24422964" }, new int[] { 1 } },
            { "тормозн", new String[] { "93160364" }, new int[] { 1 } },
            { "салон", new String[] { "13271190" }, new int[] { 1 } },
            { "воздушн", new String[] { "13272717" }, new int[] { 1 } },
            { "щётк", new String[] { "95161605" }, new int[] { 1 } },
    };

    static List<OwnerBook.ShopItem> kit(MainActivity a, OwnerBook.Svc s) {
        List<OwnerBook.ShopItem> r = new ArrayList<>();
        OwnerBook b = a.book;
        String nm = Kb.norm(s.name);
        for (Object[] k : KITS) {
            String key = (String) k[0];
            boolean match = s.custom == null ? key.equals(s.key) : nm.contains(Kb.norm(key));
            if (!match) continue;
            String[] codes = (String[]) k[1];
            int[] qty = (int[]) k[2];
            for (int i = 0; i < codes.length; i++) {
                for (Kb.Part p : a.kb.parts) {
                    if (!codes[i].equals(p.oem) || !Kb.fits(p.engMask, b.engineType) || !Kb.fitsGbx(p.gbxMask, b.gearboxType)) continue;
                    OwnerBook.ShopItem it = new OwnerBook.ShopItem();
                    it.name = p.name + (p.alt == null || p.alt.isEmpty() ? "" : " (аналог " + (p.altBrand.isEmpty() ? "" : p.altBrand + " ") + p.alt + ")");
                    it.code = p.oem;
                    it.brand = p.oemBrand.replaceAll(" \\d.*$", "");
                    it.qty = qty[i];
                    if (key.equals("oil") && p.name.toLowerCase().contains("масло")) it.name += " · нужно 4,5 л";
                    if (key.equals("atf")) it.name += " · на частичную замену ≈ 4 л";
                    it.svc = s.key == null ? "" : s.key;
                    r.add(it);
                    break;
                }
            }
        }
        return r;
    }

    static void addKit(MainActivity a, OwnerBook.Svc s) {
        OwnerBook b = a.book;
        List<OwnerBook.ShopItem> k = kit(a, s);
        if (k.isEmpty()) {
            Dlg.toast(a, "Для «" + s.name + "» артикулов в справочнике нет — добавьте вручную");
            if (a.page()[0] != MainActivity.P_SHOP) a.open(MainActivity.P_SHOP, 0);
            editShop(a, null);
            return;
        }
        int added = 0;
        for (OwnerBook.ShopItem it : k) {
            boolean dup = false;
            for (OwnerBook.ShopItem o : b.shop) if (!o.done && o.code.equals(it.code)) { dup = true; break; }
            if (!dup) { b.shop.add(it); added++; }
        }
        Store.save(a, b);
        if (a.page()[0] != MainActivity.P_SHOP) a.open(MainActivity.P_SHOP, 0); else a.render(true);
        Dlg.toast(a, added == 0 ? "Всё это уже в списке" : "Добавлено: " + added + " " + Fmt.plural(added, "позиция", "позиции", "позиций")
                + (s.cost > 0 ? ". Ориентир на замену ≈ " + Fmt.rub(s.cost) : ""));
    }

    // ================================================================== напоминания по датам

    static final String[][] DATE_PRESETS = {
            { "Транспортный налог", "12", "Оплатить до 1 декабря — уведомление придёт в Госуслуги и личный кабинет ФНС" },
            { "Техосмотр (диагностическая карта)", "12", "" },
            { "КАСКО", "12", "" },
            { "Гарантия на запчасть", "0", "что и где покупали" },
            { "Щётки стеклоочистителя", "12", "" },
            { "Аптечка: срок годности", "0", "" },
    };

    static void buildDates(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();
        a.add(body, Ui.button(a, "Добавить напоминание", Icons.PLUS, Ui.BTN_PRI, v -> addDate(a)), 6);
        if (b.dates.isEmpty()) {
            a.add(body, a.empty(Icons.CALENDAR, "Напоминаний по датам нет",
                    "Техосмотр, налог, КАСКО, гарантия на запчасти — напомню за месяц и в сам день. Повторяющиеся сами переносятся на следующий срок.", null, null), 12);
            return;
        }
        List<OwnerBook.DateRem> list = new ArrayList<>(b.dates);
        list.sort((x, y) -> Integer.compare(dd(x, today), dd(y, today)));
        LinearLayout card = ScreenService.listCard(a);
        for (int i = 0; i < list.size(); i++) {
            OwnerBook.DateRem r = list.get(i);
            if (i > 0) card.addView(ScreenCar.rowDivider(a));
            card.addView(dateRow(a, r, today));
        }
        a.add(body, card, 12);
        TextView t = Ui.small(a, "Красным — сегодня или уже прошло, жёлтым — в ближайшие 30 дней. Такие же появляются на главной в «Сейчас важно».");
        t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, t, 8);
    }

    static int dd(OwnerBook.DateRem r, Calendar today) {
        int d = Fmt.daysUntil(r.date, today);
        return d == Integer.MIN_VALUE ? Integer.MAX_VALUE : d;
    }

    static LinearLayout dateRow(MainActivity a, OwnerBook.DateRem r, Calendar today) {
        int dl = Fmt.daysUntil(r.date, today);
        boolean crit = dl != Integer.MIN_VALUE && dl <= 0, soon = dl != Integer.MIN_VALUE && dl > 0 && dl <= 30;
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(10), Ui.dp(11));
        row.setMinimumHeight(Ui.dp(62));
        row.setBackground(Ui.pressable(0x00000000, 0, 0));
        int fg = crit ? Ui.CRIT : soon ? Ui.WARN : Ui.TEXT;
        row.addView(Ui.iconBox(a, Icons.CALENDAR, 38, crit ? Ui.CRIT_BG : soon ? Ui.WARN_BG : Ui.ICONBOX, fg));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        tx.addView(Ui.text(a, r.title, 15, Ui.TEXT, true));
        String when = dl == Integer.MIN_VALUE ? r.date : dl < 0 ? "прошло " + Fmt.days(-dl) + " назад" : dl == 0 ? "сегодня" : "через " + Fmt.days(dl);
        tx.addView(Ui.text(a, when + " · " + r.date + (r.repeatMonths > 0 ? " · " + Agenda.repeatText(r.repeatMonths) : ""), 13,
                crit || soon ? fg : Ui.TEXT3, crit || soon), Ui.margins(Ui.lpW(), 0, 2, 0, 0));
        if (!r.note.isEmpty()) tx.addView(Ui.small(a, r.note));
        row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (crit || soon) Ui.trailing(row, tx, Ui.smallButton(a, "Сделано", Icons.CHECK, crit ? Ui.BTN_PRI : Ui.BTN_SEC, v -> doneDate(a, r)));
        else row.addView(Ui.icon(a, Icons.CHEV_R, 18, Ui.TEXT3));
        row.setOnClickListener(v -> editDate(a, r, null));
        return row;
    }

    static void addDate(MainActivity a) {
        String[] n = new String[DATE_PRESETS.length + 1];
        for (int i = 0; i < DATE_PRESETS.length; i++) n[i] = DATE_PRESETS[i][0];
        n[DATE_PRESETS.length] = "Своё…";
        Dlg.choice(a, "Напоминание", n, -1, i -> editDate(a, null, i < DATE_PRESETS.length ? DATE_PRESETS[i] : null));
    }

    static void editDate(MainActivity a, OwnerBook.DateRem r, String[] preset) {
        OwnerBook b = a.book;
        boolean isNew = r == null;
        String title = isNew ? (preset != null ? preset[0] : "") : r.title;
        int rep = isNew ? (preset != null ? Integer.parseInt(preset[1]) : 0) : r.repeatMonths;
        String note = isNew ? (preset != null ? preset[2] : "") : r.note;
        String date = isNew ? "" : r.date;
        if (isNew && preset != null && preset[0].startsWith("Транспортный")) {
            Calendar c = a.today();
            int y = c.get(Calendar.YEAR) + (c.get(Calendar.MONTH) == 11 ? 1 : 0);
            date = Fmt.dmy(1, 12, y);
        }
        if (date.isEmpty()) { Calendar c = a.today(); c.add(Calendar.MONTH, 1); date = Fmt.dmy(c); }
        Dlg.form(a, isNew ? "Новое напоминание" : "Напоминание", null, new Dlg.Field[] {
                new Dlg.Field("Что", title, Dlg.TXT, "Техосмотр"),
                new Dlg.Field("Дата", date, Dlg.DATE),
                new Dlg.Field("Повторять, месяцев", rep > 0 ? Integer.toString(rep) : "", Dlg.NUM, "12 — каждый год, пусто — один раз"),
                new Dlg.Field("Заметка", note, Dlg.TXT, "необязательно") }, isNew ? "Добавить" : "Сохранить", null, v -> {
                    if (v[0].isEmpty()) { Dlg.toast(a, "Напишите, о чём напомнить"); return false; }
                    if (Fmt.parseDmy(v[1]) == null) { Dlg.toast(a, "Укажите дату"); return false; }
                    OwnerBook.DateRem x = isNew ? new OwnerBook.DateRem() : r;
                    x.title = v[0]; x.date = v[1]; x.repeatMonths = Math.max(0, Math.min(120, Fmt.parseInt(v[2]))); x.note = v[3];
                    if (isNew) { x.id = b.nextId(1); b.dates.add(x); }
                    a.changed();
                    return true;
                }, isNew ? null : "Удалить", () -> removeDate(a, r));
    }

    static void removeDate(MainActivity a, OwnerBook.DateRem r) {
        OwnerBook b = a.book;
        int pos = b.dates.indexOf(r);
        b.dates.remove(r);
        a.changed();
        a.showUndo("Напоминание удалено", () -> { b.dates.add(Math.min(pos, b.dates.size()), r); a.changed(); });
    }

    static void doneDate(MainActivity a, OwnerBook.DateRem r) {
        if (r.repeatMonths > 0) {
            String old = r.date;
            Calendar today = a.today();
            String next = OwnerBook.addMonths(r.date, r.repeatMonths);
            while (Fmt.daysUntil(next, today) != Integer.MIN_VALUE && Fmt.daysUntil(next, today) <= 0) next = OwnerBook.addMonths(next, r.repeatMonths);
            r.date = next;
            a.changed();
            a.showUndo("Следующий раз — " + next, () -> { r.date = old; a.changed(); });
        } else removeDate(a, r);
    }

    static OwnerBook.DateRem dateById(OwnerBook b, int id) {
        for (OwnerBook.DateRem r : b.dates) if (r.id == id) return r;
        return null;
    }

    static OwnerBook.TireSet tireById(OwnerBook b, int id) {
        for (OwnerBook.TireSet t : b.tires) if (t.id == id) return t;
        return null;
    }

    // ================================================================== поиск в магазинах

    static final String[][] SHOPS = {
            { "Exist", "https://www.exist.ru/Price/?pcode=" },
            { "Emex", "https://emex.ru/products/" },
            { "Ozon", "https://www.ozon.ru/search/?text=" },
            { "Яндекс Маркет", "https://market.yandex.ru/search?text=" },
    };

    /** Меню по номеру детали: магазины и «в список покупок». */
    static void searchShops(MainActivity a, String code, String name, String brand, boolean offerList) {
        String c = ScreenRef.firstCode(code).replace(" ", "");
        int n = SHOPS.length + (offerList ? 1 : 0);
        String[] items = new String[n];
        for (int i = 0; i < SHOPS.length; i++) items[i] = "Найти на " + SHOPS[i][0];
        if (offerList) items[SHOPS.length] = "Добавить в список покупок";
        Dlg.choice(a, c + (name == null || name.isEmpty() ? "" : " · " + name), items, -1, i -> {
            if (i < SHOPS.length) {
                String url = SHOPS[i][1] + Uri.encode(c);
                try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                catch (Exception e) { Dlg.toast(a, "Не найден браузер"); }
            } else {
                OwnerBook.ShopItem it = new OwnerBook.ShopItem();
                it.name = name == null || name.isEmpty() ? c : name;
                it.code = c;
                it.brand = brand == null ? "" : brand.replaceAll(" \\d.*$", "");
                a.book.shop.add(it);
                Store.save(a, a.book);
                Dlg.toast(a, "В списке покупок: " + it.name);
            }
        });
    }
}
