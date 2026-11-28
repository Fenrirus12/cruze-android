package ru.moykruz.app;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Раздел «Справочник»: артикулы и допуски, коды ошибок, инструкции «Сделай сам». */
final class ScreenRef {
    private ScreenRef() {}

    static void build(MainActivity a, LinearLayout body) {
        body.addView(Ui.segmented(a, new String[] { "Артикулы", "Коды", "Сделай сам" }, a.refSeg, i -> { a.refSeg = i; a.render(false); }),
                Ui.margins(Ui.lpW(), 0, 6, 0, 0));
        switch (a.refSeg) {
            case 1: buildCodes(a, body); break;
            case 2: buildDiyList(a, body); break;
            default: buildParts(a, body);
        }
    }

    // ------------------------------------------------------------------ артикулы

    static void buildParts(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        LinearLayout chips = Ui.row(a);
        for (int c = 0; c < Kb.PART_CATS.length; c++) {
            final int cc = c;
            String label = c == Kb.CAT_CUSTOM ? "Мои · " + b.customParts.size() : Kb.PART_CATS[c];
            chips.addView(Ui.chip(a, label, a.partCat == c, v -> { a.partCat = cc; a.render(false); }), Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
        }
        a.add(body, Ui.hscroll(a, chips), 12);

        if (a.partCat == Kb.CAT_CUSTOM) {
            TextView hint = Ui.small(a, "То, что реально подошло на вашу машину. Сохраняется, попадает в отчёт и переносится на ПК.");
            hint.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            a.add(body, hint, 12);
            a.add(body, Ui.button(a, "Добавить артикул", Icons.PLUS, Ui.BTN_PRI, v -> editCustom(a, -1)), 10);
            if (b.customParts.isEmpty()) {
                a.add(body, a.empty(Icons.TAG, "Пока пусто", "Название, номер оригинала, аналог и заметка — номер потом копируется одним нажатием."), 10);
                return;
            }
            for (int i = 0; i < b.customParts.size(); i++) {
                final int idx = i;
                OwnerBook.CustomPart cp = b.customParts.get(i);
                a.add(body, partCard(a, cp.name, cp.oemBrand, cp.oemCode, cp.altBrand, cp.altCode, cp.note, true, v -> editCustom(a, idx)), 10);
            }
            return;
        }
        TextView hint = Ui.small(a, "Подобрано для " + Kb.ENGINE_SHORT[b.engineType] + " · " + Kb.GEARBOX_SHORT[b.gearboxType]
                + ". Нажмите на номер — он скопируется.");
        hint.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, hint, 12);
        List<Kb.Part> list = a.kb.partsFor(a.partCat, b.engineType, b.gearboxType);
        if (list.isEmpty()) a.add(body, a.empty(Icons.TAG, "Для вашего мотора здесь пусто", null), 10);
        for (Kb.Part p : list)
            a.add(body, partCard(a, p.name, p.oemBrand, p.oem, p.altBrand, p.alt, (p.verified ? "" : "Проверьте по VIN. ") + p.note, false, null), 10);
    }

    static LinearLayout partCard(MainActivity a, String name, String ob, String oc, String ab, String ac, String note, boolean custom,
                                 android.view.View.OnClickListener edit) {
        LinearLayout c = Ui.card(a);
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.TOP);
        head.addView(Ui.text(a, name.isEmpty() ? "Без названия" : name, 15.5f, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (custom) {
            android.widget.FrameLayout e = Ui.iconButton(a, Icons.PENCIL, "Изменить", edit);
            e.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
            head.addView(e);
        }
        c.addView(head);
        if (oc != null && !oc.isEmpty()) c.addView(codeRow(a, ob, oc, name), Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        if (ac != null && !ac.isEmpty()) c.addView(codeRow(a, ab, ac, name), Ui.margins(Ui.lpW(), 0, 6, 0, 0));
        String sc = oc != null && !oc.isEmpty() ? oc : ac;
        if (sc != null && !sc.isEmpty()) c.addView(shopChips(a, sc, name, oc != null && !oc.isEmpty() ? ob : ab), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        if (note != null && !note.isEmpty()) {
            TextView n = Ui.text(a, note, 13.5f, Ui.TEXT2, false);
            if (note.startsWith("Проверьте по VIN.")) {
                android.text.SpannableString ss = new android.text.SpannableString(note);
                ss.setSpan(new android.text.style.ForegroundColorSpan(Ui.WARN), 0, "Проверьте по VIN.".length(), 0);
                n.setText(ss);
            }
            c.addView(n, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        }
        return c;
    }

    /** Строка с номером: «GM   93185674   ⧉» — нажатие копирует номер. */
    static LinearLayout codeRow(MainActivity a, String brand, String code, String what) {
        LinearLayout r = Ui.row(a);
        r.setBackground(Ui.pressable(Ui.FIELD, Ui.BORDER, 10));
        r.setPadding(Ui.dp(12), Ui.dp(9), Ui.dp(10), Ui.dp(9));
        TextView br = Ui.oneLine(Ui.text(a, brand == null || brand.isEmpty() ? "№" : brand, 12.5f, Ui.TEXT3, true));
        r.addView(br, new LinearLayout.LayoutParams(Ui.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView cd = Ui.text(a, code, 15.5f, Ui.TEXT, true);
        cd.setTextIsSelectable(false);
        r.addView(cd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.icon(a, Icons.COPY, 17, Ui.TEXT3));
        r.setOnClickListener(v -> a.copy(firstCode(code), what));
        r.setOnLongClickListener(v -> { Fx.tick(v); ScreenExtra.searchShops(a, code, what, brand, true); return true; });
        r.setContentDescription("Копировать " + code + ". Долгое нажатие — найти в магазинах");
        return r;
    }

    /** Кнопки поиска по номеру: Exist, Emex, Ozon и «в список покупок». */
    static android.view.View shopChips(MainActivity a, String code, String name, String brand) {
        LinearLayout r = Ui.row(a);
        r.addView(Ui.icon(a, Icons.SEARCH, 15, Ui.TEXT3), Ui.margins(Ui.lpWrap(), 2, 0, 6, 0));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            r.addView(Ui.chip(a, ScreenExtra.SHOPS[i][0], false, v -> {
                String url = ScreenExtra.SHOPS[k][1] + android.net.Uri.encode(firstCode(code).replace(" ", ""));
                try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))); }
                catch (Exception e) { Dlg.toast(a, "Не найден браузер"); }
            }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
        }
        r.addView(Ui.chip(a, "+ В покупки", false, v -> {
            OwnerBook.ShopItem it = new OwnerBook.ShopItem();
            it.name = name; it.code = firstCode(code).replace(" ", ""); it.brand = brand == null ? "" : brand.replaceAll(" \\d.*$", "");
            for (OwnerBook.ShopItem o : a.book.shop) if (!o.done && o.code.equals(it.code)) { Dlg.toast(a, "Уже в списке покупок"); return; }
            a.book.shop.add(it);
            Store.saveAsync(a, a.book);
            Fx.tick(v);
            a.showUndo("В списке покупок: " + name, () -> { a.book.shop.remove(it); Store.saveAsync(a, a.book); });
        }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
        return Ui.hscroll(a, r);
    }

    /** «13271190 / 13503677» → копируем первый номер; одиночный — целиком. */
    static String firstCode(String code) {
        String s = code.trim();
        int k = s.indexOf(" / ");
        return k > 0 ? s.substring(0, k).trim() : s;
    }

    static void editCustom(MainActivity a, int idx) {
        OwnerBook b = a.book;
        boolean isNew = idx < 0;
        OwnerBook.CustomPart cp = isNew ? new OwnerBook.CustomPart() : b.customParts.get(idx);
        Dlg.form(a, isNew ? "Свой артикул" : "Изменить артикул", null, new Dlg.Field[] {
                new Dlg.Field("Название", cp.name, Dlg.TXT, "Колодки передние"),
                new Dlg.Field("Бренд оригинала", isNew ? "GM" : cp.oemBrand, Dlg.TXT),
                new Dlg.Field("Номер оригинала", cp.oemCode, Dlg.CAPS),
                new Dlg.Field("Бренд аналога", cp.altBrand, Dlg.TXT, "необязательно"),
                new Dlg.Field("Номер аналога", cp.altCode, Dlg.CAPS, "необязательно"),
                new Dlg.Field("Заметка", cp.note, Dlg.TXT, "где купил, цена, подошло ли") },
                isNew ? "Добавить" : "Сохранить", null, v -> {
                    if (v[0].isEmpty() && v[2].isEmpty()) { Dlg.toast(a, "Укажите название или номер"); return false; }
                    cp.name = v[0]; cp.oemBrand = v[1]; cp.oemCode = v[2]; cp.altBrand = v[3]; cp.altCode = v[4]; cp.note = v[5];
                    if (isNew) b.customParts.add(cp);
                    a.changed();
                    return true;
                }, isNew ? null : "Удалить", () -> Dlg.confirm(a, "Удалить артикул?", cp.name, "Удалить", true, () -> {
                    b.customParts.remove(idx);
                    a.changed();
                }));
    }

    // ------------------------------------------------------------------ коды ошибок

    static void buildCodes(MainActivity a, LinearLayout body) {
        EditText q = Ui.field(a, "Код: 89, 84, P0171, P0597…", a.codeQuery,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        Icons si = new Icons(Icons.SEARCH, Ui.TEXT3);
        si.setBounds(0, 0, Ui.dp(20), Ui.dp(20));
        q.setCompoundDrawablesRelative(si, null, null, null);
        q.setCompoundDrawablePadding(Ui.dp(10));
        a.add(body, q, 12);

        LinearLayout chips = Ui.row(a);
        String[] f = { "Все коды", "Приборная панель", "OBD-II" };
        LinearLayout results = Ui.col(a);
        Runnable[] fill = new Runnable[1];
        Runnable drawChips = new Runnable() {
            @Override public void run() {
                chips.removeAllViews();
                for (int i = 0; i < 3; i++) {
                    final int k = i;
                    chips.addView(Ui.chip(a, f[i], a.codeFilter == i, v -> { a.codeFilter = k; run(); fill[0].run(); }), Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
                }
            }
        };
        drawChips.run();
        a.add(body, Ui.hscroll(a, chips), 10);
        body.addView(results, Ui.lpW());

        fill[0] = () -> {
            results.removeAllViews();
            List<Kb.Code> list = a.kb.searchCodes(a.codeQuery, a.codeFilter);
            TextView cnt = Ui.small(a, a.codeQuery.trim().isEmpty() ? "Частые коды Cruze: " + list.size()
                    : (list.isEmpty() ? "" : "Найдено: " + list.size()));
            cnt.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            results.addView(cnt, Ui.margins(Ui.lpW(), 0, 12, 0, 2));
            if (list.isEmpty()) {
                results.addView(a.empty(Icons.SEARCH, "Код не найден среди частых неисправностей Круза",
                        "Проверьте написание, например: 89, 24, P0597, P0420"), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
                return;
            }
            int shown = 0;
            for (Kb.Code c : list) {
                results.addView(codeCard(a, c), Ui.margins(Ui.lpW(), 0, 10, 0, 0));
                if (++shown >= 60) break;
            }
        };
        fill[0].run();
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int bf, int c) { }
            public void afterTextChanged(Editable s) { a.codeQuery = s.toString(); fill[0].run(); }
        });
    }

    static int sevColor(int sev) { return sev >= 2 ? Ui.CRIT : (sev == 1 ? Ui.WARN : Ui.TEXT2); }
    static int sevBg(int sev) { return sev >= 2 ? Ui.CRIT_BG : (sev == 1 ? Ui.WARN_BG : Ui.ICONBOX); }
    static String sevName(int sev) { return sev >= 2 ? "СРОЧНО" : (sev == 1 ? "ВНИМАНИЕ" : "ИНФО"); }

    static LinearLayout codeCard(MainActivity a, Kb.Code c) {
        LinearLayout card = Ui.card(a);
        LinearLayout head = Ui.row(a);
        TextView code = Ui.text(a, c.code, 16, Ui.TEXT, true);
        head.addView(code);
        head.addView(Ui.hspace(a, 10));
        head.addView(Ui.badge(a, sevName(c.severity), sevColor(c.severity), sevBg(c.severity)));
        head.addView(Ui.flex(a));
        head.addView(Ui.small(a, c.obd ? "OBD-II" : "приборка"));
        card.addView(head);
        card.addView(Ui.text(a, c.title, 15, Ui.TEXT, true), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        card.addView(Ui.text(a, c.advice, 13.5f, Ui.TEXT2, false), Ui.margins(Ui.lpW(), 0, 4, 0, 0));
        return card;
    }

    // ------------------------------------------------------------------ «Сделай сам»

    static void buildDiyList(MainActivity a, LinearLayout body) {
        TextView hint = Ui.small(a, "Пошаговые инструкции для " + Kb.ENGINE_SHORT[a.book.engineType] + ": фильтры, лампы, свечи, масло, моменты и объёмы.");
        hint.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, hint, 12);
        LinearLayout cl = ScreenService.listCard(a);
        LinearLayout clr = a.listRow(Icons.LIST, "Поездка, зима, лето, техосмотр, что возить", "Чек-листы", false, v -> a.open(MainActivity.P_CHECK, -1));
        ScreenExtra.swapLabel(clr);
        cl.addView(clr);
        a.add(body, cl, 10);
        LinearLayout list = Ui.col(a);
        list.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
        list.setTag(null);
        list.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
        List<Integer> idx = a.kb.diyFor(a.book.engineType);
        int n = 0;
        for (int i : idx) {
            Kb.Diy d = a.kb.diy.get(i);
            if (n > 0) list.addView(ScreenCar.rowDivider(a));
            n++;
            LinearLayout r = Ui.row(a);
            r.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(10), Ui.dp(11));
            r.setBackground(Ui.pressable(0x00000000, 0, 0));
            r.setMinimumHeight(Ui.dp(62));
            if (d.reference) {
                r.addView(Ui.iconBox(a, Icons.DOC, 38, Ui.ACCENT, Ui.ON_ACCENT));
            } else {
                TextView num = Ui.text(a, Integer.toString(n), 14, Ui.TEXT, true);
                num.setGravity(Gravity.CENTER);
                num.setBackground(Ui.round(Ui.ICONBOX, 0, 12));
                r.addView(num, new LinearLayout.LayoutParams(Ui.dp(38), Ui.dp(38)));
            }
            LinearLayout tx = Ui.col(a);
            tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
            tx.addView(Ui.text(a, d.title, 15, Ui.TEXT, true));
            tx.addView(Ui.small(a, d.subtitle + (d.minutes > 0 ? " · " + d.minutes + " мин" : "")));
            r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.icon(a, Icons.CHEV_R, 18, Ui.TEXT3));
            final int gi = i;
            r.setOnClickListener(v -> a.open(MainActivity.P_DIY, gi));
            list.addView(r);
        }
        a.add(body, list, 10);
    }

    static void buildDiyDetail(MainActivity a, LinearLayout body, int gi) {
        Kb.Diy d = a.kb.diy.get(gi);
        a.add(body, Ui.text(a, d.title, 22, Ui.TEXT, true), 6);
        if (!d.reference) {
            LinearLayout chips = Ui.row(a);
            if (d.minutes > 0) chips.addView(Ui.badge(a, "≈ " + d.minutes + " мин", Ui.TEXT, Ui.ICONBOX), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            chips.addView(Ui.badge(a, Kb.DIFFICULTY[Math.max(0, Math.min(2, d.difficulty))], Ui.TEXT, Ui.ICONBOX), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            a.add(body, chips, 10);
        }
        if (!d.interval.isEmpty()) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.TOP);
            r.addView(Ui.icon(a, Icons.REFRESH, 17, Ui.TEXT3));
            TextView t = Ui.text(a, d.interval, 14, Ui.TEXT2, false);
            t.setPadding(Ui.dp(8), 0, 0, 0);
            r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            a.add(body, r, 10);
        }

        if (!d.tools.isEmpty()) {
            body.addView(Ui.section(a, "Инструмент"));
            LinearLayout c = Ui.card(a);
            c.addView(Ui.text(a, d.tools, 14.5f, Ui.TEXT, false));
            body.addView(c, Ui.lpW());
        }
        if (d.reference) {
            body.addView(Ui.section(a, "Справочник"));
            LinearLayout t = Ui.col(a);
            t.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
            t.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
            String[] rows = d.stepList();
            for (int i = 0; i < rows.length; i++) {
                String[] pv = rows[i].split("\\|", 2);
                if (i > 0) { android.view.View dv = Ui.divider(a); ((LinearLayout.LayoutParams) dv.getLayoutParams()).setMargins(Ui.dp(14), 0, Ui.dp(14), 0); t.addView(dv); }
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.TOP);
                r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
                r.addView(Ui.text(a, pv[0], 13.5f, Ui.TEXT2, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
                TextView v = Ui.text(a, pv.length > 1 ? pv[1] : "", 14, Ui.TEXT, true);
                v.setPadding(Ui.dp(10), 0, 0, 0);
                r.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                t.addView(r);
            }
            body.addView(t, Ui.lpW());
        } else {
            if (!d.parts.isEmpty()) {
                LinearLayout sh = Ui.row(a);
                sh.addView(Ui.section(a, "Запчасти и расходники"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                body.addView(sh);
                LinearLayout c = Ui.card(a);
                c.addView(Ui.text(a, d.parts, 14.5f, Ui.TEXT, false));
                c.addView(Ui.smallButton(a, "Копировать", Icons.COPY, Ui.BTN_SEC, v -> a.copy(d.parts, d.title)), Ui.margins(Ui.lpWrap(), 0, 10, 0, 0));
                body.addView(c, Ui.lpW());
            }
            body.addView(Ui.section(a, "Пошагово"));
            LinearLayout c = Ui.card(a);
            String[] steps = d.stepList();
            for (int i = 0; i < steps.length; i++) {
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.TOP);
                r.setPadding(0, i == 0 ? 0 : Ui.dp(12), 0, 0);
                TextView num = Ui.text(a, Integer.toString(i + 1), 13, Ui.ON_ACCENT, true);
                num.setGravity(Gravity.CENTER);
                num.setBackground(Ui.round(Ui.ACCENT, 0, 12));
                r.addView(num, new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
                TextView st = Ui.text(a, steps[i], 14.5f, Ui.TEXT, false);
                st.setPadding(Ui.dp(12), Ui.dp(1), 0, 0);
                r.addView(st, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                c.addView(r);
            }
            body.addView(c, Ui.lpW());
        }
        if (!d.warn.isEmpty()) {
            LinearLayout w = Ui.row(a);
            w.setGravity(Gravity.TOP);
            w.setBackground(Ui.round(Ui.WARN_BG, Ui.alpha(Ui.WARN, 0x55), 16));
            w.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
            w.addView(Ui.icon(a, Icons.ALERT, 20, Ui.WARN));
            TextView t = Ui.text(a, d.warn, 14, Ui.TEXT, false);
            t.setPadding(Ui.dp(10), 0, 0, 0);
            w.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            a.add(body, w, 14);
        }
    }
}
