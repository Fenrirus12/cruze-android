package ru.moykruz.app;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Выгрузка: журнал в Excel (.xlsx) и CSV, отчёт о машине в PDF. Без сторонних библиотек. */
final class Export {
    private Export() {}

    // ================================================================== XLSX

    static final class Sheet {
        final String name;
        final List<Object[]> rows = new ArrayList<>();
        final int[] widths;
        Sheet(String name, int... widths) { this.name = name; this.widths = widths; }
    }

    /** Дата для Excel: число дней от 30.12.1899. */
    static final class XDate { final long serial; XDate(long s) { serial = s; } }
    static final class XMoney { final double v; XMoney(double v) { this.v = v; } }

    static Object date(String dmy) {
        int[] p = Fmt.parseDmy(dmy);
        if (p == null) return dmy;
        return new XDate(Fmt.daysFromCivil(p[2], p[1], p[0]) - Fmt.daysFromCivil(1899, 12, 30));
    }

    static byte[] xlsx(OwnerBook b) throws Exception {
        List<Sheet> sheets = new ArrayList<>();
        Sheet j = new Sheet("Журнал", 12, 12, 12, 9, 12, 10, 40, 11);
        j.rows.add(new Object[] { "Дата", "Категория", "Сумма, ₽", "Литры", "Пробег, км", "₽ за литр", "Комментарий", "Полный бак" });
        for (int i : ScreenMoney.sortedIdx(b)) {
            OwnerBook.Expense e = b.expenses.get(i);
            boolean fuel = e.category == 0;
            j.rows.add(new Object[] { date(e.date), OwnerBook.CAT_NAMES[e.category], (long) e.amountRub,
                    e.liters > 0 ? (Object) new XMoney(e.liters) : null, e.odometerKm > 0 ? (Object) (long) e.odometerKm : null,
                    fuel && e.liters > 0 && e.amountRub > 0 ? (Object) new XMoney(e.amountRub / e.liters) : null, e.note,
                    fuel && e.liters > 0 ? (e.full ? "да" : "нет") : null });
        }
        sheets.add(j);

        Sheet h = new Sheet("Замены", 38, 12, 12, 12, 36);
        h.rows.add(new Object[] { "Пункт", "Пробег, км", "Дата", "Стоимость, ₽", "Заметка" });
        for (OwnerBook.Svc s : b.svcItems()) {
            List<OwnerBook.SvcEvent> ev = b.eventsFor(s.key);
            if (ev.isEmpty() && s.lastKm > 0) h.rows.add(new Object[] { s.name, (long) s.lastKm, null, null, "последняя отметка" });
            for (OwnerBook.SvcEvent e : ev)
                h.rows.add(new Object[] { s.name, e.km > 0 ? (Object) (long) e.km : null, e.date.isEmpty() ? null : date(e.date), e.rub > 0 ? (Object) (long) e.rub : null, e.note });
        }
        sheets.add(h);

        Sheet y = new Sheet("По годам", 8, 12, 12, 12, 12, 13, 12);
        y.rows.add(new Object[] { "Год", "Топливо", "ТО", "Запчасти", "Прочее", "Всего, ₽", "Литров" });
        int y0 = b.firstExpenseYear(Calendar.getInstance().get(Calendar.YEAR)), y1 = Calendar.getInstance().get(Calendar.YEAR);
        for (int yr = y1; yr >= y0; yr--) {
            long[] c = new long[4]; double lit = 0;
            for (OwnerBook.Expense e : b.expenses) {
                int[] p = Fmt.parseDmy(e.date);
                if (p == null || p[2] != yr) continue;
                c[e.category] += e.amountRub; if (e.category == 0) lit += e.liters;
            }
            y.rows.add(new Object[] { (long) yr, c[0], c[1], c[2], c[3], c[0] + c[1] + c[2] + c[3], new XMoney(lit) });
        }
        sheets.add(y);

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bo)) {
            StringBuilder ct = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
            for (int i = 1; i <= sheets.size(); i++)
                ct.append("<Override PartName=\"/xl/worksheets/sheet").append(i).append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            ct.append("</Types>");
            put(z, "[Content_Types].xml", ct.toString());
            put(z, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            StringBuilder wb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
            StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
            for (int i = 1; i <= sheets.size(); i++) {
                wb.append("<sheet name=\"").append(x(sheets.get(i - 1).name)).append("\" sheetId=\"").append(i).append("\" r:id=\"rId").append(i).append("\"/>");
                rels.append("<Relationship Id=\"rId").append(i).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet").append(i).append(".xml\"/>");
            }
            rels.append("<Relationship Id=\"rId").append(sheets.size() + 1).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            wb.append("</sheets></workbook>");
            put(z, "xl/workbook.xml", wb.toString());
            put(z, "xl/_rels/workbook.xml.rels", rels.toString());
            // стили: 0 обычный, 1 дата, 2 заголовок, 3 целое с разрядами, 4 два знака
            put(z, "xl/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                    + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"dd\\.mm\\.yyyy\"/></numFmts>"
                    + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
                    + "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>"
                    + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE8EAED\"/></patternFill></fill></fills>"
                    + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                    + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                    + "<cellXfs count=\"5\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                    + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
                    + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
                    + "<xf numFmtId=\"3\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
                    + "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs>"
                    + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            for (int i = 1; i <= sheets.size(); i++) put(z, "xl/worksheets/sheet" + i + ".xml", sheetXml(sheets.get(i - 1)));
        }
        return bo.toByteArray();
    }

    static String sheetXml(Sheet s) {
        StringBuilder o = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");
        for (int c = 0; c < s.widths.length; c++)
            o.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"").append(s.widths[c]).append("\" customWidth=\"1\"/>");
        o.append("</cols><sheetData>");
        for (int r = 0; r < s.rows.size(); r++) {
            Object[] row = s.rows.get(r);
            o.append("<row r=\"").append(r + 1).append("\">");
            for (int c = 0; c < row.length; c++) {
                Object v = row[c];
                if (v == null) continue;
                String ref = (char) ('A' + c) + Integer.toString(r + 1);
                if (r == 0) {
                    o.append("<c r=\"").append(ref).append("\" s=\"2\" t=\"inlineStr\"><is><t>").append(x(v.toString())).append("</t></is></c>");
                } else if (v instanceof XDate) {
                    o.append("<c r=\"").append(ref).append("\" s=\"1\"><v>").append(((XDate) v).serial).append("</v></c>");
                } else if (v instanceof XMoney) {
                    o.append("<c r=\"").append(ref).append("\" s=\"4\"><v>").append(String.format(Locale.US, "%.2f", ((XMoney) v).v)).append("</v></c>");
                } else if (v instanceof Long) {
                    boolean year = s.name.equals("По годам") && c == 0;
                    o.append("<c r=\"").append(ref).append("\"").append(year ? "" : " s=\"3\"").append("><v>").append(v).append("</v></c>");
                } else {
                    o.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(x(v.toString())).append("</t></is></c>");
                }
            }
            o.append("</row>");
        }
        o.append("</sheetData></worksheet>");
        return o.toString();
    }

    static void put(ZipOutputStream z, String name, String content) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(content.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    static String x(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default: if (c >= 32 || c == '\t' || c == '\n') b.append(c);
            }
        }
        return b.toString();
    }

    // ================================================================== CSV (для Excel с русской локалью: «;» и запятая)

    static byte[] csv(OwnerBook b) {
        StringBuilder o = new StringBuilder("\uFEFFДата;Категория;Сумма, ₽;Литры;Пробег, км;Комментарий;Полный бак\r\n");
        for (int i : ScreenMoney.sortedIdx(b)) {
            OwnerBook.Expense e = b.expenses.get(i);
            o.append(e.date).append(';').append(OwnerBook.CAT_NAMES[e.category]).append(';').append(e.amountRub).append(';')
                    .append(e.liters > 0 ? String.format(Locale.US, "%.2f", e.liters).replace('.', ',') : "").append(';')
                    .append(e.odometerKm > 0 ? Integer.toString(e.odometerKm) : "").append(';')
                    .append('"').append(e.note.replace("\"", "\"\"")).append('"').append(';')
                    .append(e.category == 0 && e.liters > 0 ? (e.full ? "да" : "нет") : "").append("\r\n");
        }
        return o.toString().getBytes(StandardCharsets.UTF_8);
    }

    // ================================================================== PDF-отчёт

    static final float W = 595, H = 842, M = 42;

    /** Для тестов: страницы рисуются в картинки вместо PdfDocument. */
    static List<android.graphics.Bitmap> testPages;

    static final class Pdf {
        final PdfDocument doc = testPages == null ? new PdfDocument() : null;
        PdfDocument.Page page;
        Canvas c;
        float y;
        int pageNo = 0;
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG), bold = new Paint(Paint.ANTI_ALIAS_FLAG), muted = new Paint(Paint.ANTI_ALIAS_FLAG),
                line = new Paint(), fill = new Paint();
        final String footer;

        Pdf(String footer) {
            this.footer = footer;
            text.setTextSize(9.5f); text.setColor(0xFF1B1D21); text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            bold.set(text); bold.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            muted.set(text); muted.setColor(0xFF6B7078);
            line.setColor(0xFFDADDE2); line.setStrokeWidth(0.6f);
            fill.setColor(0xFFF1F3F5);
            newPage();
        }

        void newPage() {
            if (c != null) finishPage();
            pageNo++;
            if (doc == null) {
                android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap((int) W * 2, (int) H * 2, android.graphics.Bitmap.Config.ARGB_8888);
                testPages.add(bm);
                c = new Canvas(bm);
                c.drawColor(Color.WHITE);
                c.scale(2, 2);
            } else {
                page = doc.startPage(new PdfDocument.PageInfo.Builder((int) W, (int) H, pageNo).create());
                c = page.getCanvas();
            }
            y = M;
        }

        void finishPage() {
            muted.setTextSize(8);
            c.drawText(footer, M, H - 24, muted);
            String pn = "стр. " + pageNo;
            c.drawText(pn, W - M - muted.measureText(pn), H - 24, muted);
            muted.setTextSize(9.5f);
            if (doc != null) doc.finishPage(page);
        }

        void need(float h) { if (y + h > H - 48) newPage(); }

        void title(String s, float size) {
            Paint p = new Paint(bold); p.setTextSize(size);
            need(size + 8);
            y += size;
            c.drawText(s, M, y, p);
            y += 6;
        }

        void section(String s) {
            need(40);
            y += 14;
            Paint p = new Paint(bold); p.setTextSize(12);
            y += 12;
            c.drawText(s, M, y, p);
            y += 5;
            c.drawLine(M, y, W - M, y, line);
            y += 6;
        }

        void para(String s, Paint p) {
            for (String ln : wrap(s, p, W - 2 * M)) { need(13); y += 12; c.drawText(ln, M, y, p); }
            y += 2;
        }

        /** Таблица: доли ширины колонок, первая строка — заголовок; выравнивание вправо для right[i]. */
        void table(float[] frac, boolean[] right, List<String[]> rows) {
            float tw = W - 2 * M;
            for (int r = 0; r < rows.size(); r++) {
                String[] row = rows.get(r);
                Paint p = r == 0 ? muted : text;
                List<List<String>> cells = new ArrayList<>();
                int lines = 1;
                for (int k = 0; k < frac.length; k++) {
                    List<String> w = wrap(k < row.length && row[k] != null ? row[k] : "", p, frac[k] * tw - 8);
                    cells.add(w);
                    lines = Math.max(lines, w.size());
                }
                float rh = lines * 12 + 7;
                if (y + rh > H - 48) {
                    newPage();
                    if (r > 0) { List<String[]> head = new ArrayList<>(); head.add(rows.get(0)); table(frac, right, head); }
                }
                if (r == 0) c.drawRect(M, y, W - M, y + rh, fill);
                float x = M;
                for (int k = 0; k < frac.length; k++) {
                    float cw = frac[k] * tw;
                    List<String> w = cells.get(k);
                    for (int li = 0; li < w.size(); li++) {
                        String s = w.get(li);
                        float tx = right != null && right[k] ? x + cw - 4 - p.measureText(s) : x + 4;
                        c.drawText(s, tx, y + 12 + li * 12, p);
                    }
                    x += cw;
                }
                y += rh;
                c.drawLine(M, y, W - M, y, line);
            }
            y += 4;
        }

        byte[] finish() throws Exception {
            finishPage();
            if (doc == null) return new byte[0];
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            doc.writeTo(bo);
            doc.close();
            return bo.toByteArray();
        }
    }

    static List<String> wrap(String s, Paint p, float w) {
        List<String> out = new ArrayList<>();
        for (String para : s.split("\n")) {
            String rest = para;
            while (!rest.isEmpty()) {
                int n = p.breakText(rest, true, w, null);
                if (n >= rest.length()) { out.add(rest); break; }
                int sp = rest.lastIndexOf(' ', n);
                if (sp <= 0) sp = n;
                out.add(rest.substring(0, sp).trim());
                rest = rest.substring(sp).trim();
            }
            if (para.isEmpty()) out.add("");
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    static byte[] pdf(OwnerBook b, Calendar today) throws Exception {
        Pdf d = new Pdf("Отчёт сформирован в приложении «Мой Круз» " + Fmt.dmy(today));
        d.title("Chevrolet Cruze J300", 20);
        d.para("Отчёт об обслуживании и расходах · " + Fmt.dmy(today), d.muted);

        d.section("Автомобиль");
        List<String[]> car = new ArrayList<>();
        car.add(new String[] { "Параметр", "Значение" });
        car.add(new String[] { "VIN", b.vinNumber.isEmpty() ? "—" : b.vinNumber });
        if (!b.plateNumber.isEmpty()) car.add(new String[] { "Госномер", b.plateNumber });
        car.add(new String[] { "Двигатель", Kb.ENGINE_FULL[b.engineType] });
        car.add(new String[] { "Коробка передач", Kb.GEARBOX_FULL[b.gearboxType] });
        car.add(new String[] { "Пробег", b.realOdometerKm > 0 ? Fmt.km(b.realOdometerKm) : "—" });
        if (!b.osagoDate.isEmpty()) car.add(new String[] { "ОСАГО действует до", b.osagoDate });
        d.table(new float[] { 0.35f, 0.65f }, null, car);

        d.section("Регламент обслуживания");
        List<String[]> sv = new ArrayList<>();
        sv.add(new String[] { "Пункт", "Интервал", "Последняя замена", "Состояние" });
        for (OwnerBook.Svc s : b.svcItems()) {
            String last = s.lastKm > 0 ? Fmt.km(s.lastKm) : "";
            if (!s.lastDate.isEmpty()) last += (last.isEmpty() ? "" : ", ") + s.lastDate;
            int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, today);
            String st = "—";
            if (rem != Integer.MIN_VALUE) st = rem > 0 ? "осталось " + Fmt.km(rem) : "пора (перекат " + Fmt.km(-rem) + ")";
            if (days != Integer.MIN_VALUE && (rem == Integer.MIN_VALUE || days <= 30)) st = days > 0 ? "по сроку через " + Fmt.days(days) : "срок вышел";
            sv.add(new String[] { s.name, OwnerBook.intervalText(s), last.isEmpty() ? "нет отметки" : last, st });
        }
        d.table(new float[] { 0.36f, 0.2f, 0.22f, 0.22f }, null, sv);

        List<String[]> hist = new ArrayList<>();
        hist.add(new String[] { "Дата", "Пробег", "Работа", "Стоимость", "Заметка" });
        List<Object[]> evs = new ArrayList<>();
        for (OwnerBook.Svc s : b.svcItems()) for (OwnerBook.SvcEvent e : b.eventsFor(s.key)) evs.add(new Object[] { e, s.name });
        evs.sort((p, q) -> {
            OwnerBook.SvcEvent x = (OwnerBook.SvcEvent) p[0], y = (OwnerBook.SvcEvent) q[0];
            if (x.km != y.km) return Integer.compare(y.km, x.km);
            return Long.compare(OwnerBook.dayOf(y.date), OwnerBook.dayOf(x.date));
        });
        for (Object[] o : evs) {
            OwnerBook.SvcEvent e = (OwnerBook.SvcEvent) o[0];
            hist.add(new String[] { e.date.isEmpty() ? "—" : e.date, e.km > 0 ? Fmt.km(e.km) : "—", (String) o[1], e.rub > 0 ? Fmt.rub(e.rub) : "", e.note });
        }
        // работы и запчасти из журнала
        List<String[]> works = new ArrayList<>();
        works.add(new String[] { "Дата", "Пробег", "Категория", "Сумма", "Что сделано" });
        for (int i : ScreenMoney.sortedIdx(b)) {
            OwnerBook.Expense e = b.expenses.get(i);
            if (e.category != 1 && e.category != 2) continue;
            works.add(new String[] { e.date, e.odometerKm > 0 ? Fmt.km(e.odometerKm) : "—", OwnerBook.CAT_NAMES[e.category], Fmt.rub(e.amountRub), e.note });
        }
        if (hist.size() > 1) {
            d.section("История замен");
            d.table(new float[] { 0.13f, 0.15f, 0.32f, 0.13f, 0.27f }, new boolean[] { false, true, false, true, false }, hist);
        }
        if (works.size() > 1) {
            d.section("ТО и запчасти по журналу");
            d.table(new float[] { 0.13f, 0.15f, 0.13f, 0.13f, 0.46f }, new boolean[] { false, true, false, true, false }, works);
        }

        OwnerBook.FuelStats fs = b.computeFuelStats();
        d.section("Расходы");
        if (fs.avgL100 > 0)
            d.para("Средний расход по журналу заправок: " + Fmt.d1(fs.avgL100) + " л/100 км (на " + Fmt.km(fs.distKm) + ").", d.text);
        List<String[]> yrs = new ArrayList<>();
        yrs.add(new String[] { "Год", "Топливо", "ТО", "Запчасти", "Прочее", "Всего" });
        int y1 = today.get(Calendar.YEAR), y0 = b.firstExpenseYear(y1);
        for (int yr = y1; yr >= y0; yr--) {
            long[] c = new long[4];
            for (OwnerBook.Expense e : b.expenses) { int[] p = Fmt.parseDmy(e.date); if (p != null && p[2] == yr) c[e.category] += e.amountRub; }
            long t = c[0] + c[1] + c[2] + c[3];
            if (t == 0) continue;
            yrs.add(new String[] { Integer.toString(yr), Fmt.rub(c[0]), Fmt.rub(c[1]), Fmt.rub(c[2]), Fmt.rub(c[3]), Fmt.rub(t) });
        }
        if (yrs.size() > 1) d.table(new float[] { 0.12f, 0.18f, 0.16f, 0.18f, 0.16f, 0.2f }, new boolean[] { false, true, true, true, true, true }, yrs);
        else d.para("Записей о расходах нет.", d.muted);

        if (!b.customParts.isEmpty()) {
            d.section("Подошедшие запчасти");
            List<String[]> cp = new ArrayList<>();
            cp.add(new String[] { "Деталь", "Оригинал", "Аналог", "Заметка" });
            for (OwnerBook.CustomPart p : b.customParts)
                cp.add(new String[] { p.name, (p.oemBrand + " " + p.oemCode).trim(), (p.altBrand + " " + p.altCode).trim(), p.note });
            d.table(new float[] { 0.28f, 0.22f, 0.22f, 0.28f }, null, cp);
        }
        return d.finish();
    }

    static String stamp(Calendar t) {
        return String.format(Locale.US, "%04d-%02d-%02d", t.get(Calendar.YEAR), t.get(Calendar.MONTH) + 1, t.get(Calendar.DAY_OF_MONTH));
    }

}
