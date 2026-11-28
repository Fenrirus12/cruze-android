package ru.moykruz.app;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Поиск по всему: артикулы, свои запчасти, коды ошибок, инструкции, справочные цифры, журнал расходов. */
final class ScreenSearch {
    private ScreenSearch() {}

    static final int LIMIT = 8;
    static final String[][] EXAMPLES = { { "масло", "свечи", "89", "P0171" }, { "фильтр салона", "момент колёс" }, { "ГРМ", "лампа", "антифриз" } };

    static void build(MainActivity a, FrameLayout content) {
        LinearLayout root = Ui.col(a);
        EditText q = Ui.field(a, "Масло, 93185674, код 89, свечи…", a.searchQuery,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        Icons si = new Icons(Icons.SEARCH, Ui.TEXT3);
        si.setBounds(0, 0, Ui.dp(20), Ui.dp(20));
        q.setCompoundDrawablesRelative(si, null, null, null);
        q.setCompoundDrawablePadding(Ui.dp(10));
        q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        q.setOnEditorActionListener((v, id, ev) -> { a.hideKeyboard(); return true; });
        root.addView(q, Ui.margins(Ui.lpW(), 16, 4, 16, 6));

        ScrollView sv = new ScrollView(a);
        LinearLayout res = Ui.col(a);
        res.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(28));
        sv.addView(res);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(root);

        Runnable fill = () -> { res.removeAllViews(); results(a, res, a.searchQuery, q); };
        fill.run();
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int bf, int c) { }
            public void afterTextChanged(Editable s) { a.searchQuery = s.toString(); fill.run(); sv.scrollTo(0, 0); }
        });
        q.requestFocus();
        q.setSelection(q.getText().length());
        q.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(q, InputMethodManager.SHOW_IMPLICIT);
        }, 150);
    }

    static boolean has(String hay, String nq, String cq) {
        if (hay == null || hay.isEmpty()) return false;
        if (Kb.norm(hay).contains(nq)) return true;
        return cq.length() >= 3 && Kb.normCode(hay).contains(cq);
    }

    static void results(MainActivity a, LinearLayout res, String query, EditText field) {
        String nq = Kb.norm(query).trim();
        String cq = Kb.normCode(query);
        OwnerBook b = a.book;
        if (nq.length() < 2 && !(nq.length() == 1 && Character.isDigit(nq.charAt(0)))) {
            res.addView(Ui.section(a, "Например"));
            LinearLayout wrap = Ui.col(a);
            for (int i = 0; i < EXAMPLES.length; i++) {
                LinearLayout row = Ui.row(a);
                wrap.addView(row, Ui.margins(Ui.lpW(), 0, i == 0 ? 0 : 8, 0, 0));
                for (String ex : EXAMPLES[i])
                    row.addView(Ui.chip(a, ex, false, v -> { field.setText(ex); field.setSelection(ex.length()); }), Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
            }
            res.addView(wrap);
            TextView t = Ui.small(a, "Ищет по артикулам и аналогам, вашим запчастям, кодам ошибок, инструкциям «Сделай сам», моментам затяжки и журналу расходов.");
            t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
            res.addView(t, Ui.margins(Ui.lpW(), 0, 16, 0, 0));
            return;
        }
        int total = 0;
        int eng = b.engineType, gbx = b.gearboxType;

        // артикулы
        LinearLayout box = null;
        int n = 0, more = 0;
        for (Kb.Part p : a.kb.parts) {
            if (!Kb.fits(p.engMask, eng) || !Kb.fitsGbx(p.gbxMask, gbx)) continue;
            if (!(has(p.name, nq, cq) || has(p.oem, nq, cq) || has(p.alt, nq, cq) || has(p.note, nq, cq) || has(p.altBrand, nq, cq))) continue;
            if (n >= LIMIT) { more++; continue; }
            if (box == null) box = group(a, res, "Артикулы");
            else box.addView(ScreenCar.rowDivider(a));
            String sub = (p.oem.isEmpty() ? "" : p.oemBrand + " " + p.oem) + (p.alt.isEmpty() ? "" : (p.oem.isEmpty() ? "" : " · ") + p.altBrand + " " + p.alt);
            final Kb.Part fp = p;
            box.addView(item(a, Icons.TAG, p.name, Kb.PART_CATS[p.cat] + (sub.isEmpty() ? "" : " · " + sub), Icons.COPY, v -> {
                if (!fp.oem.isEmpty()) a.copy(ScreenRef.firstCode(fp.oem), fp.name);
                else { a.refSeg = 0; a.partCat = fp.cat; a.setTab(MainActivity.TAB_REF); }
            }));
            n++;
        }
        for (int i = 0; i < b.customParts.size(); i++) {
            OwnerBook.CustomPart p = b.customParts.get(i);
            if (!(has(p.name, nq, cq) || has(p.oemCode, nq, cq) || has(p.altCode, nq, cq) || has(p.note, nq, cq))) continue;
            if (n >= LIMIT + 4) { more++; continue; }
            if (box == null) box = group(a, res, "Артикулы");
            else box.addView(ScreenCar.rowDivider(a));
            final OwnerBook.CustomPart fp = p;
            box.addView(item(a, Icons.TAG, p.name.isEmpty() ? p.oemCode : p.name, "Мои · " + p.oemBrand + " " + p.oemCode, Icons.COPY, v -> {
                if (!fp.oemCode.isEmpty()) a.copy(fp.oemCode, fp.name);
                else { a.refSeg = 0; a.partCat = Kb.CAT_CUSTOM; a.setTab(MainActivity.TAB_REF); }
            }));
            n++;
        }
        total += n;
        if (more > 0) moreLine(a, box, "и ещё " + more + " — в «Справочник → Артикулы»");

        // коды
        List<Kb.Code> codes = a.kb.searchCodes(query, 0);
        box = null;
        n = 0;
        for (Kb.Code c : codes) {
            if (n >= LIMIT) break;
            if (box == null) box = group(a, res, "Коды ошибок");
            else box.addView(ScreenCar.rowDivider(a));
            final String cqv = c.code;
            LinearLayout it = item(a, Icons.ALERT, c.code + " · " + c.title, c.advice, 0, v -> {
                a.refSeg = 1; a.codeFilter = 0; a.codeQuery = cqv; a.setTab(MainActivity.TAB_REF);
            });
            twoLines(it);
            if (c.severity >= 1) {
                android.widget.FrameLayout ib = (android.widget.FrameLayout) it.getChildAt(0);
                ib.setBackground(Ui.round(ScreenRef.sevBg(c.severity), 0, 12));
                ((android.widget.ImageView) ib.getChildAt(0)).setImageDrawable(new Icons(Icons.ALERT, ScreenRef.sevColor(c.severity)));
            }
            box.addView(it);
            n++;
        }
        total += n;
        if (codes.size() > LIMIT) moreLine(a, box, "и ещё " + (codes.size() - LIMIT) + " — в «Справочник → Коды»");

        // инструкции и справочные цифры
        box = null;
        n = 0;
        for (int i : a.kb.diyFor(eng)) {
            Kb.Diy d = a.kb.diy.get(i);
            if (d.reference) {
                for (String line : d.stepList()) {
                    if (!has(line, nq, cq)) continue;
                    if (box == null) box = group(a, res, "Инструкции и цифры");
                    else box.addView(ScreenCar.rowDivider(a));
                    String[] pv = line.split("\\|", 2);
                    final int gi = i;
                    box.addView(item(a, Icons.DOC, pv.length > 1 ? pv[1] : pv[0], pv[0], 0, v -> a.open(MainActivity.P_DIY, gi)));
                    if (++n >= LIMIT + 4) break;
                }
                continue;
            }
            boolean hit = has(d.title, nq, cq) || has(d.subtitle, nq, cq) || has(d.parts, nq, cq) || has(d.tools, nq, cq);
            String sub = d.subtitle;
            if (!hit) {
                for (String st : d.stepList()) if (has(st, nq, cq)) { hit = true; sub = st; break; }
            }
            if (!hit && has(d.warn, nq, cq)) { hit = true; sub = d.warn; }
            if (!hit) continue;
            if (box == null) box = group(a, res, "Инструкции и цифры");
            else box.addView(ScreenCar.rowDivider(a));
            final int gi = i;
            LinearLayout it = item(a, Icons.TOOLS, d.title, sub, 0, v -> a.open(MainActivity.P_DIY, gi));
            twoLines(it);
            box.addView(it);
            n++;
        }
        total += n;

        // журнал
        box = null;
        n = 0;
        more = 0;
        for (int i : ScreenMoney.sortedIdx(b)) {
            OwnerBook.Expense e = b.expenses.get(i);
            if (!(has(e.note, nq, cq) || has(OwnerBook.CAT_NAMES[e.category], nq, cq) || e.date.contains(nq))) continue;
            if (n >= LIMIT) { more++; continue; }
            if (box == null) box = group(a, res, "Журнал расходов");
            else box.addView(ScreenCar.rowDivider(a));
            final int idx = i;
            box.addView(item(a, ScreenMoney.CAT_ICONS[e.category], (e.note.isEmpty() ? OwnerBook.CAT_NAMES[e.category] : e.note) + " · " + Fmt.rub(e.amountRub),
                    e.date + (e.odometerKm > 0 ? " · " + Fmt.km(e.odometerKm) : ""), 0, v -> ScreenMoney.editExpense(a, idx, e.category)));
            n++;
        }
        total += n;
        if (more > 0) moreLine(a, box, "и ещё " + more);

        if (total == 0) {
            LinearLayout e = a.empty(Icons.SEARCH, "Ничего не нашлось", "Попробуйте короче: «фильтр», «колодки», номер без пробелов или код вроде 89.");
            res.addView(e, Ui.margins(Ui.lpW(), 0, 14, 0, 0));
        }
    }

    static void twoLines(LinearLayout item) {
        TextView t = (TextView) ((LinearLayout) item.getChildAt(1)).getChildAt(1);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    }

    static LinearLayout group(MainActivity a, LinearLayout res, String title) {
        res.addView(Ui.section(a, title));
        LinearLayout box = Ui.col(a);
        box.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
        box.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
        res.addView(box, Ui.lpW());
        return box;
    }

    static void moreLine(MainActivity a, LinearLayout box, String s) {
        if (box == null) return;
        TextView t = Ui.small(a, s);
        t.setPadding(Ui.dp(64), Ui.dp(6), Ui.dp(14), Ui.dp(8));
        box.addView(t);
    }

    static LinearLayout item(MainActivity a, int icon, String title, String sub, int trailIcon, android.view.View.OnClickListener click) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        r.setBackground(Ui.pressable(0x00000000, 0, 0));
        r.setMinimumHeight(Ui.dp(58));
        r.addView(Ui.iconBox(a, icon, 38, Ui.ICONBOX, Ui.TEXT));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        TextView t = Ui.text(a, title, 15, Ui.TEXT, true);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tx.addView(t);
        tx.addView(Ui.oneLine(Ui.small(a, sub == null ? "" : sub)));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.icon(a, trailIcon != 0 ? trailIcon : Icons.CHEV_R, 17, Ui.TEXT3));
        r.setOnClickListener(click);
        return r;
    }
}
