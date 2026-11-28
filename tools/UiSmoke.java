package ru.moykruz.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Calendar;

/** Дымовой тест интерфейса под Robolectric: все экраны, диалоги, поиск, уведомления + скриншоты. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w400dp-h860dp-xhdpi")
public class UiSmoke {
    static final String OUT = System.getProperty("shots", "/tmp/shots");

    static OwnerBook sample() {
        OwnerBook b = new OwnerBook();
        b.realOdometerKm = 142424;
        b.lastOilKm = 135524; b.lastAtfKm = 120424; b.lastPlugsKm = 130424; b.lastCoolantKm = 92424; b.lastGrmKm = 102424;
        Calendar t = Calendar.getInstance(); t.add(Calendar.DAY_OF_MONTH, 8);
        b.osagoDate = Fmt.dmy(t);
        b.plateNumber = "А777МР 73";
        int odo = 120000;
        Calendar c = Calendar.getInstance(); c.add(Calendar.MONTH, -22);
        Calendar now = Calendar.getInstance();
        int k = 0;
        while (c.before(now)) {
            OwnerBook.Expense e = new OwnerBook.Expense();
            e.date = Fmt.dmy(c); e.category = 0; e.liters = 40 + (k % 5); e.amountRub = (int) Math.round(e.liters * (57.9 + k * 0.08)); odo += 430 + (k % 3) * 20;
            e.odometerKm = odo; e.note = "АИ-95";
            b.expenses.add(e);
            c.add(Calendar.DAY_OF_MONTH, 13);
            k++;
        }
        String[][] other = { { "1", "5200", "Масло + фильтр" }, { "2", "3400", "Колодки передние" }, { "3", "9400", "ОСАГО продление" }, { "3", "600", "Мойка" } };
        int m = 1;
        for (String[] o : other) {
            OwnerBook.Expense e = new OwnerBook.Expense();
            Calendar d = Calendar.getInstance(); d.add(Calendar.MONTH, -m); m += 2;
            e.date = Fmt.dmy(d); e.category = Integer.parseInt(o[0]); e.amountRub = Integer.parseInt(o[1]); e.note = o[2];
            b.expenses.add(e);
        }
        OwnerBook.CustomPart cp = new OwnerBook.CustomPart();
        cp.name = "Колодки передние"; cp.oemBrand = "GM"; cp.oemCode = "13301234"; cp.altBrand = "TRW"; cp.altCode = "GDB1843"; cp.note = "Подошли, 3400 ₽";
        b.customParts.add(cp);
        return b;
    }

    static final String WX = "{\"current\":{\"temperature_2m\":-3.4,\"weather_code\":73,\"precipitation\":0.4,\"is_day\":1},"
            + "\"daily\":{\"time\":[\"2026-11-27\",\"2026-11-28\",\"2026-11-29\",\"2026-11-30\",\"2026-12-01\",\"2026-12-02\",\"2026-12-03\"],"
            + "\"weather_code\":[73,3,0,0,1,71,73],\"temperature_2m_min\":[-6.1,-9.0,-12.3,-17.2,-15.0,-8.4,-4.0],"
            + "\"temperature_2m_max\":[-1.0,-3.2,-5.1,-8.0,-6.3,-2.1,0.4],\"precipitation_probability_max\":[80,40,10,5,20,60,70]}}";

    static void shot(MainActivity a, String name) throws Exception {
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        new File(OUT).mkdirs();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(400), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(860), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bm));
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        assertVisibleContent(a, name);
        // вся страница целиком
        if (a.scroll != null) {
            View body = a.scroll.getChildAt(0);
            body.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(400), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(body.getMeasuredHeight(), 9000);
            body.layout(0, 0, body.getMeasuredWidth(), h);
            Bitmap full = Bitmap.createBitmap(body.getWidth(), Math.max(1, h), Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(full);
            cv.drawColor(Ui.BG);
            body.draw(cv);
            try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + "_full.png")) { full.compress(Bitmap.CompressFormat.PNG, 100, f); }
            a.render(false);
        }
        System.out.println("shot " + name);
    }

    /** Страница не должна быть пустой: в первом экране есть хотя бы один текст или карточка заметной высоты. */
    static void assertVisibleContent(MainActivity a, String name) {
        if (a.scroll == null) return;
        ViewGroup body = (ViewGroup) a.scroll.getChildAt(0);
        int vh = a.scroll.getHeight(), seen = 0;
        for (int i = 0; i < body.getChildCount(); i++) {
            View c = body.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE || c.getHeight() < Ui.dp(12)) continue;
            if (!(c instanceof ViewGroup) && !(c instanceof android.widget.TextView)) {
                if (c.getHeight() > vh / 2) throw new AssertionError("EMPTY PAGE " + name + ": пустой View занял " + c.getHeight() + " px");
                continue;
            }
            if (c.getTop() - a.scroll.getScrollY() < vh) seen++;
        }
        if (seen == 0 && body.getChildCount() > 0) throw new AssertionError("EMPTY PAGE " + name);
    }

    static void widgetShot(MainActivity a, android.widget.RemoteViews rv, int wdp, int hdp, String name, int bg) throws Exception {
        android.widget.FrameLayout host = new android.widget.FrameLayout(a);
        View wv = rv.apply(a, host);
        wv.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(wdp), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(hdp), View.MeasureSpec.EXACTLY));
        wv.layout(0, 0, wv.getMeasuredWidth(), wv.getMeasuredHeight());
        Bitmap wb = Bitmap.createBitmap(wv.getWidth(), wv.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas wc = new Canvas(wb); wc.drawColor(bg); wv.draw(wc);
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { wb.compress(Bitmap.CompressFormat.PNG, 100, f); }
        System.out.println("widget " + name);
    }

    static void dialogShotKeep(MainActivity a, String name) throws Exception {
        Dialog d = ShadowDialog.getLatestDialog();
        if (d == null || !d.isShowing()) { System.out.println("NO DIALOG for " + name); return; }
        View root = d.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(360), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(800), View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(0xFF000000);
        root.draw(cv);
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        System.out.println("dialog " + name);
    }

    static void dialogShot(MainActivity a, String name) throws Exception {
        Dialog d = ShadowDialog.getLatestDialog();
        if (d == null || !d.isShowing()) { System.out.println("NO DIALOG for " + name); return; }
        View root = d.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(360), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(800), View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(0xFF000000);
        root.draw(cv);
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        d.dismiss();
        System.out.println("dialog " + name);
    }

    @Test
    public void everything() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        try (FileOutputStream f = new FileOutputStream(new File(ctx.getFilesDir(), Store.FILE))) { f.write(sample().toJson().getBytes("UTF-8")); }
        Store.saveWeather(ctx, 0, WX, System.currentTimeMillis() - 20 * 60000);

        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        System.out.println("expenses loaded: " + a.book.expenses.size());
        shot(a, "01_home");
        a.homeAll = true; a.render(false); shot(a, "01a_home_all"); a.homeAll = false;
        a.setTab(MainActivity.TAB_SVC); shot(a, "01b_service");
        a.moneySeg = 0; a.setTab(MainActivity.TAB_MONEY); shot(a, "02_money");
        a.journalCat = 0; a.render(false); shot(a, "02b_money_fuel"); a.journalCat = -1;
        a.moneySeg = 1; a.render(false); shot(a, "03_stats");
        a.yearSel--; a.render(false); shot(a, "03b_year_prev"); a.moneySeg = 0;
        // кнопка «+»
        a.setTab(MainActivity.TAB_HOME);
        a.showAddSheet(); dialogShot(a, "d20_add_sheet");
        for (int k = 0; k < 6; k++) {
            if (k == 1) continue;   // QR — системный выбор, проверен ярлыком
            a.addAction(k);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Dialog sd = ShadowDialog.getLatestDialog();
            System.out.println("add " + k + " -> dialog=" + (sd != null && sd.isShowing()));
            if (k == 2 || k == 3) dialogShotKeep(a, "d21_add_" + k);
            if (sd != null && sd.isShowing()) sd.dismiss();
        }
        a.setTab(MainActivity.TAB_REF);
        for (int s = 0; s < 3; s++) { a.refSeg = s; a.render(false); shot(a, "04_ref" + s); }
        a.refSeg = 0;
        for (int c = 1; c <= Kb.CAT_CUSTOM; c++) { a.partCat = c; a.render(false); }
        shot(a, "04_ref_custom");
        a.refSeg = 1; a.codeQuery = "p0171"; a.render(false); a.codeFilter = 2; a.render(false); a.codeQuery = "zzzz"; a.render(false);
        a.codeQuery = ""; a.codeFilter = 0;
        for (int i = 0; i < a.kb.diy.size(); i++) { a.open(MainActivity.P_DIY, i); if (i == 0 || i == 13) shot(a, "05_diy" + i); a.back(); }
        a.setTab(MainActivity.TAB_HOME); a.open(MainActivity.P_WEATHER, 0); shot(a, "06_weather"); a.back();
        a.open(MainActivity.P_CAR, 0); shot(a, "07_car");
        a.open(MainActivity.P_MORE, MainActivity.MORE_DATA); shot(a, "07a_data"); a.back();
        a.open(MainActivity.P_MORE, MainActivity.MORE_WIDGET); shot(a, "07b_widget"); a.back();
        a.open(MainActivity.P_MORE, MainActivity.MORE_NOTIF); shot(a, "07c_notif"); a.back();
        a.back();
        a.open(MainActivity.P_JOURNAL, 0); shot(a, "08_journal"); a.back();
        a.open(MainActivity.P_SEARCH, 0);
        shot(a, "09_search_empty");
        for (String q : new String[] { "масло", "93185674", "89", "колодки", "момент", "АИ", "свеч", "1" }) {
            EditText e = findEdit(a.content);
            e.setText(q);
        }
        EditText e = findEdit(a.content);
        e.setText("масло");
        shot(a, "09_search");
        a.back();

        // диалоги
        a.setTab(MainActivity.TAB_MONEY);
        ScreenMoney.editExpense(a, -1, 0); dialogShot(a, "d1_fuel");
        ScreenMoney.editExpense(a, -1, 2); dialogShot(a, "d2_parts");
        int other = a.book.expenses.size() - 1;
        ScreenMoney.editExpense(a, other, a.book.expenses.get(other).category); dialogShot(a, "d3_edit");
        ScreenMoney.editExpense(a, 0, 0); dialogShot(a, "d3b_editfuel");
        ScreenRef.editCustom(a, -1); dialogShot(a, "d4_custom");
        ScreenRef.editCustom(a, 0); dialogShot(a, "d4b_custom_edit");
        ScreenCar.editOdometer(a); dialogShot(a, "d5_odo");
        ScreenCar.editVin(a); dialogShot(a, "d6_vin");
        ScreenCar.editSvcKm(a, a.book.svcItems().get(0)); dialogShot(a, "d7_svc");
        ScreenCar.editOsago(a); System.out.println("date dialog: " + ShadowDialog.getLatestDialog().isShowing()); ShadowDialog.getLatestDialog().dismiss();
        ScreenWeather.pickCity(a); dialogShot(a, "d9_city");

        // добавление заправки через диалог
        int before = a.book.expenses.size();
        ScreenMoney.editExpense(a, -1, 0);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        AlertDialog ad = (AlertDialog) ShadowDialog.getLatestDialog();
        java.util.List<EditText> eds = new java.util.ArrayList<>();
        collectEdits(ad.getWindow().getDecorView(), eds);
        System.out.println("fuel dialog fields: " + eds.size());
        eds.get(0).setText("2 600");
        eds.get(1).setText("43,5");
        eds.get(2).setText(Integer.toString(a.book.realOdometerKm + 480));
        ad.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        System.out.println("added: " + (a.book.expenses.size() - before) + ", dialog showing=" + ad.isShowing() + ", odo=" + a.book.realOdometerKm);
        if (a.book.expenses.size() != before + 1) throw new AssertionError("expense not added");

        // «Заменено»: диалог с датой и ценой
        a.setTab(MainActivity.TAB_SVC);
        ScreenCar.markSvcNow(a, 0);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        AlertDialog md = (AlertDialog) ShadowDialog.getLatestDialog();
        eds = new java.util.ArrayList<>();
        collectEdits(md.getWindow().getDecorView(), eds);
        eds.get(2).setText("4 700"); eds.get(3).setText("Mobil 1 5W-30, сервис на Ленина");
        dialogShotKeep(a, "d10_svc_done");
        int exBefore = a.book.expenses.size();
        md.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        System.out.println("oil last=" + a.book.lastOilKm + " history=" + a.book.eventsFor("oil").size() + " expense+" + (a.book.expenses.size() - exBefore));
        if (a.book.eventsFor("oil").isEmpty()) throw new AssertionError("no history");

        // ---------------- v1.1
        // свой пункт + история
        a.book.addCustomSvc("Тормозная жидкость DOT 4", 40000, 24, 2500);
        int ci = a.book.svcItems().size() - 1;
        a.book.markSvcDone(ci, 112000, "10.10.2024", 2300, "ATE SL.6");
        a.book.markSvcDone(1, 120424, "02.06.2024", 6800, "частичная замена, Dexron VI");
        Store.save(a, a.book);
        a.setTab(MainActivity.TAB_SVC);
        shot(a, "11_service_v11");
        a.open(MainActivity.P_HISTORY, 0); shot(a, "12_history_oil"); a.back();
        a.open(MainActivity.P_HISTORY, ci); shot(a, "12b_history_custom"); a.back();
        ScreenCar.addCustomSvc(a); dialogShot(a, "d11_presets");
        ScreenCar.editCustomSvc(a, null, ScreenCar.PRESETS[1]); dialogShot(a, "d12_custom_svc");
        ScreenCar.markSvcDialog(a, ci, true); dialogShot(a, "d13_past");

        // оценка пробега: пробег не менялся 12 дней
        Store.prefs(a).edit().putLong("odo_at", System.currentTimeMillis() - 12 * 86_400_000L).putInt("odo_val", a.book.realOdometerKm).commit();
        System.out.println("estimate: " + Store.estimateOdometer(a, a.book, a.today()) + " kmPerDay=" + a.book.kmPerDay(a.today()));
        a.setTab(MainActivity.TAB_HOME); shot(a, "13_home_estimate");

        // документы
        File img = new File(a.getCacheDir(), "cap/doc.jpg");
        img.getParentFile().mkdirs();
        Bitmap db = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888);
        Canvas dc = new Canvas(db); dc.drawColor(0xFFDCE8F0);
        android.graphics.Paint dp = new android.graphics.Paint(); dp.setColor(0xFF203040); dp.setTextSize(90);
        dc.drawText("СТС 77 12 345678", 80, 300, dp);
        try (FileOutputStream f = new FileOutputStream(img)) { db.compress(Bitmap.CompressFormat.JPEG, 90, f); }
        android.net.Uri cap = android.net.Uri.fromFile(img);
        Docs.add(a, cap, "image/jpeg", "СТС", 0);
        Docs.add(a, cap, "image/jpeg", "Чек АЗС 27.11", Docs.CAT_RECEIPT);
        System.out.println("docs: " + Docs.load(a).size());
        a.open(MainActivity.P_DOCS, 0); shot(a, "14_docs");
        Docs.askAndAdd(a, cap, "image/jpeg", -1); dialogShot(a, "d14_doc_add");
        a.back();
        a.book.realOdometerKm += 0; a.render(false);

        // чек по QR: распознанный → выбор категории → форма
        Receipt.Info qi = Receipt.parse("t=20261127T1530&s=2500.00&fn=9282440300682838&i=12345&fp=1234567890&n=1");
        ScreenMoney.fromReceipt(a, qi, cap);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        dialogShotKeep(a, "d15_qr_choice");
        AlertDialog qc = (AlertDialog) ShadowDialog.getLatestDialog();
        Shadows.shadowOf(qc).clickOnItem(0);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        dialogShotKeep(a, "d16_qr_fuel");
        AlertDialog qf = (AlertDialog) ShadowDialog.getLatestDialog();
        eds = new java.util.ArrayList<>();
        collectEdits(qf.getWindow().getDecorView(), eds);
        System.out.println("qr form amount=" + eds.get(0).getText() + " date=" + eds.get(4).getText());
        int docsBefore = Docs.load(a).size();
        qf.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        OwnerBook.Expense last = a.book.expenses.get(a.book.expenses.size() - 1);
        System.out.println("qr expense: " + last.date + " " + last.amountRub + " docs+" + (Docs.load(a).size() - docsBefore));
        if (last.amountRub != 2500) throw new AssertionError("qr expense");

        // неполный бак
        a.setTab(MainActivity.TAB_MONEY);
        OwnerBook.Expense pe = new OwnerBook.Expense(); pe.date = "27.11.2026"; pe.liters = 15; pe.amountRub = 900; int mx = 0; for (OwnerBook.Expense x : a.book.expenses) mx = Math.max(mx, x.odometerKm); pe.odometerKm = mx + 200; pe.full = false;
        a.book.expenses.add(pe); a.book.realOdometerKm = pe.odometerKm; Store.save(a, a.book); a.render(false);
        System.out.println("partial: pending=" + a.book.computeFuelStats().pendingPartial + " n=" + a.book.expenses.size() + " full=" + a.book.expenses.get(a.book.expenses.size() - 1).full);
        shot(a, "15_money_partial");
        a.open(MainActivity.P_JOURNAL, 0); shot(a, "16_journal_v11"); a.back();

        // выгрузки
        Export.testPages = new java.util.ArrayList<>();
        byte[] xl = Export.xlsx(a.book), pdf = Export.pdf(a.book, a.today()), csv = Export.csv(a.book);
        for (int pi = 0; pi < Export.testPages.size(); pi++)
            try (FileOutputStream f = new FileOutputStream(OUT + "/19_pdf_p" + (pi + 1) + ".png")) { Export.testPages.get(pi).compress(Bitmap.CompressFormat.PNG, 100, f); }
        System.out.println("pdf pages: " + Export.testPages.size());
        Export.testPages = null;
        try (FileOutputStream f = new FileOutputStream(OUT + "/export.xlsx")) { f.write(xl); }
        try (FileOutputStream f = new FileOutputStream(OUT + "/export.pdf")) { f.write(pdf); }
        try (FileOutputStream f = new FileOutputStream(OUT + "/export.csv")) { f.write(csv); }
        System.out.println("export xlsx=" + xl.length + " pdf=" + pdf.length + " csv=" + csv.length);
        a.deliverFile("test.xlsx", "application/octet-stream", xl); dialogShot(a, "d17_deliver");

        // автокопия
        String bw = Backup.runNow(a, a.book);
        System.out.println("backup: " + bw);
        a.open(MainActivity.P_MORE, 0); shot(a, "17_more_v11"); a.back();

        // виджет: все размеры × все темы
        int[][] wsz = { { 150, 64 }, { 150, 150 }, { 330, 70 }, { 330, 170 } };
        String[] kn = { "s", "q", "w", "l" };
        int[] ths = { Widget.T_SYSTEM, Widget.T_WALL, Widget.T_DARK, Widget.T_LIGHT, Widget.T_CLEAR };
        for (int th : ths) {
            Store.prefs(a).edit().putInt("w_theme", th).commit();
            for (int k = 0; k < 4; k++) {
                if (th != Widget.T_SYSTEM && th != Widget.T_DARK && k < 3 && th != Widget.T_LIGHT) continue;
                widgetShot(a, Widget.views(a, a.book, k), wsz[k][0], wsz[k][1], "18_widget_" + kn[k] + "_t" + th, th == Widget.T_LIGHT ? 0xFF7A8FA6 : 0xFF3D4B5A);
            }
        }
        Store.prefs(a).edit().putInt("w_theme", Widget.T_SYSTEM).commit();
        // сборка с картой размеров (Android 12+) и выбор по размеру для старых
        android.widget.RemoteViews rmap = Widget.build(a, a.book, null);
        widgetShot(a, rmap, 330, 170, "18_widget_map", 0xFF3D4B5A);
        android.os.Bundle ob = new android.os.Bundle();
        ob.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150); ob.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70);
        System.out.println("kindFor 2x1=" + Widget.kindFor(ob) + " none=" + Widget.kindFor(null));
        // «всё в порядке» и «срочно» на маленьком
        OwnerBook calm = OwnerBook.fromJson(a.book.toJson());
        calm.osagoDate = "01.10.2027"; calm.customSvc.clear(); calm.svcHistory.clear(); calm.lastOilKm = calm.realOdometerKm - 1000;
        calm.lastAtfKm = calm.lastPlugsKm = calm.lastCoolantKm = calm.lastGrmKm = calm.realOdometerKm - 1000;
        String tg = "@" + OwnerBook.seasonTag(a.today()) + ";";
        calm.seasonDone = "tires_winter" + tg + "washer" + tg + "battery" + tg + "anticorr" + tg + "coolant" + tg;
        Store.prefs(a).edit().putLong("odo_at", System.currentTimeMillis()).commit();
        Widget.Data cd = Widget.data(a, calm);
        System.out.println("calm top: " + cd.tops.get(0).text + " / " + cd.tops.get(0).sub);
        widgetShot(a, Widget.views(a, cd, new Widget.Pal(a, Widget.T_SYSTEM), Widget.K_LARGE), 330, 170, "18_widget_calm", 0xFF3D4B5A);
        widgetShot(a, Widget.views(a, a.book, Widget.K_SMALL), 150, 64, "18_widget_s_urgent", 0xFF3D4B5A);
        // превью для списка виджетов
        widgetShot(a, Widget.views(a, a.book, Widget.K_LARGE), 330, 170, "widget_preview", 0x00000000);
        // «Сделано» по совету прямо с виджета
        Widget.Data wd = Widget.data(a, a.book);
        for (Widget.Top tp : wd.tops) System.out.println("  top[" + tp.sev + "] " + tp.text + " | " + tp.sub + " | " + tp.btn);
        String tipKey = null;
        for (Weather.Tip tp : Weather.seasonTips(a.wx, a.book, a.today(), false)) if (!tp.done) { tipKey = tp.key; break; }
        if (tipKey != null) {
            new Widget().onReceive(a, new android.content.Intent(Widget.ACT_TIP_DONE).putExtra("key", tipKey));
            System.out.println("tip done via widget: " + tipKey + " -> " + Store.load(a).isSeasonTipDone(tipKey, a.today()));
        }
        a.book = Store.load(a);
        // переходы из виджета
        for (String act : new String[] { MainActivity.ACT_HISTORY, MainActivity.ACT_SVC_DONE, MainActivity.ACT_OSAGO, MainActivity.ACT_WEATHER, MainActivity.ACT_CAR }) {
            a.handleAction(new android.content.Intent(act).putExtra("svc", 0));
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Dialog sd = ShadowDialog.getLatestDialog();
            System.out.println("widget " + act + " -> dialog=" + (sd != null && sd.isShowing()) + " tab=" + a.tab + " page=" + a.stack.get(a.stack.size() - 1)[0]);
            if (sd != null) sd.dismiss();
        }
        // окно «Пробег» поверх рабочего стола и настройка виджета
        QuickOdoActivity qa = Robolectric.buildActivity(QuickOdoActivity.class).setup().get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        dialogShotKeep(a, "d18_quick_odo");
        AlertDialog qd = (AlertDialog) ShadowDialog.getLatestDialog();
        eds = new java.util.ArrayList<>();
        collectEdits(qd.getWindow().getDecorView(), eds);
        int newOdo = Store.load(a).realOdometerKm + 650;
        eds.get(0).setText(Integer.toString(newOdo));
        qd.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        System.out.println("quick odo saved: " + (Store.load(a).realOdometerKm == newOdo) + " finishing=" + qa.isFinishing());
        a.book = Store.load(a);
        WidgetConfigActivity wca = Robolectric.buildActivity(WidgetConfigActivity.class).setup().get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        dialogShotKeep(a, "d19_widget_theme");
        ShadowDialog.getLatestDialog().dismiss();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        System.out.println("config finishing=" + wca.isFinishing());
        FuelTile ft = Robolectric.buildService(FuelTile.class).create().get();
        ft.onStartListening();
        System.out.println("widget ok");

        // ярлыки
        for (String act : new String[] { MainActivity.ACT_FUEL, MainActivity.ACT_ODO, MainActivity.ACT_QR, MainActivity.ACT_SEARCH }) {
            a.handleAction(new android.content.Intent(act));
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Dialog sd = ShadowDialog.getLatestDialog();
            System.out.println("shortcut " + act + " -> dialog=" + (sd != null && sd.isShowing()) + " page=" + a.stack.get(a.stack.size() - 1)[0]);
            if (sd != null) sd.dismiss();
            while (a.stack.size() > 1) a.back();
        }

        // уведомление «какой пробег?»
        NotificationManager nm0 = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
        ReminderJob.askOdometer(a, nm0, a.book, a.today(), true);
        System.out.println("odo notif: " + Shadows.shadowOf(nm0).getNotification(OdoReceiver.NOTIF_ID));
        android.content.Intent oi = new android.content.Intent(OdoReceiver.ACT_ACCEPT).putExtra("est", a.book.realOdometerKm + 300);
        new OdoReceiver().onReceive(a, oi);
        System.out.println("odo after accept: " + Store.load(a).realOdometerKm);

        // уведомления
        int n = ReminderJob.runCheck(a, true);
        NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
        System.out.println("notifications posted: " + n + " / active " + Shadows.shadowOf(nm).getAllNotifications().size());
        a.shareReport();
        a.shareDataFile();
        System.out.println("share intent: " + Shadows.shadowOf(a).getNextStartedActivity());

        v3(a);
        v31(a);

        // пустое состояние
        a.book = new OwnerBook();
        a.wx = null;
        for (int t = 0; t < MainActivity.TAB_COUNT; t++) { a.setTab(t); if (t <= 2) shot(a, "10_empty" + t); }
        a.moneySeg = 1; a.setTab(MainActivity.TAB_MONEY); shot(a, "10_empty_stats"); a.moneySeg = 0;
        a.open(MainActivity.P_CAR, 0); shot(a, "10_empty_car"); a.back();
        a.open(MainActivity.P_WEATHER, 0); a.back();
        a.open(MainActivity.P_JOURNAL, 0); a.back();
        a.open(MainActivity.P_SEARCH, 0); findEdit(a.content).setText("масло"); a.back();
        System.out.println("ALL SCREENS OK");
    }


    static void idle() { Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); }

    /** Снимок произвольного размера (планшет, альбомная). */
    static void shotW(MainActivity a, String name, int wdp, int hdp) throws Exception {
        idle();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(wdp), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(hdp), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bm));
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        System.out.println("shot " + name);
    }

    static void fullW(MainActivity a, String name, int wdp) throws Exception {
        idle();
        View body = a.scroll.getChildAt(0);
        body.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(wdp), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.min(body.getMeasuredHeight(), 9000);
        body.layout(0, 0, body.getMeasuredWidth(), h);
        Bitmap full = Bitmap.createBitmap(body.getWidth(), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(full);
        cv.drawColor(Ui.BG);
        body.draw(cv);
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { full.compress(Bitmap.CompressFormat.PNG, 100, f); }
        a.render(false);
        System.out.println("shot " + name);
    }

    static View findText(View v, String text) {
        if (v instanceof android.widget.TextView && ((android.widget.TextView) v).getText().toString().equals(text)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View r = findText(((ViewGroup) v).getChildAt(i), text);
            if (r != null) return r;
        }
        return null;
    }

    static View clickableParent(View v) {
        while (v != null && !v.isClickable()) v = (View) v.getParent();
        return v;
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "V3 OK   " : "V3 FAIL ") + what);
        if (!ok) throw new AssertionError(what);
    }

    static void sendTouch(View v, int action, float x, float y, long down) {
        android.view.MotionEvent e = android.view.MotionEvent.obtain(down, android.os.SystemClock.uptimeMillis(), action, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }

    /** v3.0: шины, покупки, даты, чек-листы, графики, отмена, голос, «+N км», темы, крупный шрифт, планшет. */
    static void v3(MainActivity a) throws Exception {
        System.out.println("---- v3");
        a.book = Store.load(a);
        OwnerBook b = a.book;
        java.util.Calendar today = a.today();
        // шины
        OwnerBook.TireSet w = new OwnerBook.TireSet(); w.id = b.nextId(0); w.name = "Nokian Hakkapeliitta 10"; w.size = "205/60 R16"; w.season = 1;
        w.year = 2022; w.km = 18000; w.tread = 4.6; w.treadDate = "02.11.2026"; w.storage = "Гараж"; b.tires.add(w);
        OwnerBook.TireSet su = new OwnerBook.TireSet(); su.id = b.nextId(0); su.name = "Michelin Primacy 4"; su.size = "205/60 R16"; su.season = 0;
        su.year = 2023; su.km = 21500; su.tread = 6.2; su.storage = "Шиномонтаж на Гончарова, до 15.04"; b.tires.add(su);
        b.swapTires(w, b.realOdometerKm - 900, "05.11.2026");
        // даты
        OwnerBook.DateRem d1 = new OwnerBook.DateRem(); d1.id = b.nextId(1); d1.title = "Транспортный налог"; d1.date = "01.12.2026"; d1.repeatMonths = 12; b.dates.add(d1);
        OwnerBook.DateRem d2 = new OwnerBook.DateRem(); d2.id = b.nextId(1); d2.title = "КАСКО"; d2.date = "14.03.2027"; d2.repeatMonths = 12; b.dates.add(d2);
        OwnerBook.DateRem d3 = new OwnerBook.DateRem(); d3.id = b.nextId(1); d3.title = "Гарантия на аккумулятор"; d3.date = "20.08.2028"; d3.note = "Varta, Автомир, чек в документах"; b.dates.add(d3);
        a.changed();
        check(b.tires.size() == 2 && b.mountedTire() == w, "tires mounted");
        a.setTab(MainActivity.TAB_HOME); shot(a, "v3_01_home");
        a.homeAll = true; a.render(false);
        boolean dateOnHome = findText(a.content, "Транспортный налог: через " + Fmt.days(Fmt.daysUntil("01.12.2026", today))) != null;
        check(dateOnHome, "date reminder on home agenda");
        a.homeAll = false; a.render(false);
        check(a.scroll instanceof Fx.PullScroll && ((Fx.PullScroll) a.scroll).onRefresh != null, "pull-to-refresh on home");
        a.open(MainActivity.P_CAR, 0); shot(a, "v3_02_car"); a.back();
        a.open(MainActivity.P_TIRES, 0); shot(a, "v3_03_tires");
        ScreenExtra.swap(a); idle(); dialogShot(a, "v3_d03_swap_pick");
        ScreenExtra.editTire(a, null); idle(); dialogShot(a, "v3_d03_tire_new");
        ScreenExtra.measureTread(a, w); idle(); dialogShot(a, "v3_d03_tread");
        a.back();
        // покупки: комплект к замене масла с артикулами
        ScreenExtra.addKit(a, b.svcItems().get(0)); idle();
        check(b.shop.size() >= 2, "oil kit -> shopping list: " + b.shop.size());
        for (OwnerBook.ShopItem it : b.shop) System.out.println("  shop: " + it.qty + " × " + it.brand + " " + it.code + " " + it.name);
        b.shop.get(0).price = 690; b.shop.get(1).price = 2150; b.shop.get(1).done = true; a.changed();
        shot(a, "v3_04_shop");
        a.back();
        a.open(MainActivity.P_DATES, 0); shot(a, "v3_05_dates");
        ScreenExtra.addDate(a); idle(); dialogShot(a, "v3_d05_presets");
        ScreenExtra.doneDate(a, d1); idle();
        check(d1.date.equals("01.12.2027") && a.snack.visible(), "repeat date moves +12 months, undo shown");
        View undo = findText(a.frame, "Отменить");
        undo.performClick(); idle();
        check(d1.date.equals("01.12.2026"), "undo restores date");
        a.back();
        // чек-листы
        a.open(MainActivity.P_CHECK, -1); shot(a, "v3_06_checklists");
        a.open(MainActivity.P_CHECK, 0);
        View first = clickableParent(findText(a.content, ScreenCheck.LISTS[0].items[0][0]));
        View second = clickableParent(findText(a.content, ScreenCheck.LISTS[0].items[1][0]));
        first.performClick(); second.performClick(); idle();
        check(ScreenCheck.done(a, ScreenCheck.LISTS[0]).size() == 2, "checklist toggles saved without re-render");
        shot(a, "v3_07_checklist_trip");
        a.back(); a.back();
        // справочник: кнопки магазинов
        a.setTab(MainActivity.TAB_REF); a.refSeg = 0; a.partCat = 0; a.render(false);
        check(findText(a.content, "Exist") != null && findText(a.content, "Ozon") != null, "shop search chips on part cards");
        shot(a, "v3_08_ref_shops");
        clickableParent(findText(a.content, "Exist")).performClick();
        android.content.Intent web = Shadows.shadowOf(a).getNextStartedActivity();
        System.out.println("  exist url: " + (web == null ? null : web.getData()));
        check(web != null && web.getData().toString().startsWith("https://www.exist.ru/Price/?pcode="), "exist search url");
        // статистика: норма и графики
        a.moneySeg = 1; a.setTab(MainActivity.TAB_MONEY);
        for (int c = 0; c < 3; c++) { a.chartSeg = c; a.render(false); if (c == 0) shot(a, "v3_09_stats"); else shotW(a, "v3_09_stats_chart" + c, 400, 860); }
        a.chartSeg = 0; a.moneySeg = 0; a.render(false);
        // отмена удаления расхода и свайп
        int cnt = b.expenses.size();
        ScreenMoney.deleteExpense(a, 0); idle();
        check(b.expenses.size() == cnt - 1 && a.snack.visible(), "delete expense -> snackbar");
        shot(a, "v3_10_undo");
        clickableParent(findText(a.frame, "Отменить")).performClick(); idle();
        check(b.expenses.size() == cnt, "undo restores expense");
        // свайп по первой строке журнала
        a.render(false); idle();
        shotW(a, "v3_tmp", 400, 860);   // разметка
        View row = null;
        java.util.ArrayDeque<View> q = new java.util.ArrayDeque<>(); q.add(a.content);
        while (!q.isEmpty() && row == null) {
            View v = q.poll();
            if (v instanceof android.widget.LinearLayout && v.isClickable() && v.getMinimumHeight() == Ui.dp(58)) row = v;
            if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) q.add(((ViewGroup) v).getChildAt(i));
        }
        check(row != null, "journal row found");
        long dn = android.os.SystemClock.uptimeMillis();
        float y0 = row.getHeight() / 2f;
        sendTouch(row, android.view.MotionEvent.ACTION_DOWN, 20, y0, dn);
        for (int k = 1; k <= 8; k++) sendTouch(row, android.view.MotionEvent.ACTION_MOVE, 20 + k * 40, y0, dn);
        sendTouch(row, android.view.MotionEvent.ACTION_UP, 340, y0, dn);
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); idle();
        check(b.expenses.size() == cnt - 1 && a.snack.visible(), "swipe deletes with undo");
        clickableParent(findText(a.frame, "Отменить")).performClick(); idle();
        check(b.expenses.size() == cnt, "undo after swipe");
        // голосовой ввод
        a.onVoice(java.util.Arrays.asList("заправка сорок литров две тысячи пятьсот"), false); idle();
        dialogShot(a, "v3_d11_voice_fuel");
        a.onVoice(java.util.Arrays.asList("мойка шестьсот рублей"), false); idle();
        dialogShot(a, "v3_d11_voice_wash");
        a.onVoice(java.util.Arrays.asList("ну и погодка"), false); idle();
        dialogShot(a, "v3_d11_voice_fail");
        // пробег «+N км»
        int odo = b.realOdometerKm;
        ScreenCar.editOdometer(a); idle();
        dialogShotKeep(a, "v3_d12_odo_plus");
        AlertDialog od = (AlertDialog) ShadowDialog.getLatestDialog();
        java.util.List<EditText> oe = new java.util.ArrayList<>();
        collectEdits(od.getWindow().getDecorView(), oe);
        oe.get(1).setText("350");
        od.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); idle();
        check(a.book.realOdometerKm == odo + 350, "odometer +350 km");
        // «+» с новыми действиями
        a.showAddSheet(); idle(); dialogShot(a, "v3_d13_add_sheet");
        Store.flush();
        check(Store.load(a).tires.size() == 2 && Store.load(a).dates.size() == 3, "async save persisted");

        // темы: тёмная и светлая
        for (int th : new int[] { Ui.TH_DARK, Ui.TH_LIGHT }) {
            Store.prefs(a).edit().putInt("app_theme", th).commit();
            MainActivity t = Robolectric.buildActivity(MainActivity.class).setup().get();
            idle();
            String nm = th == Ui.TH_DARK ? "dark" : "light";
            check(Ui.light == (th == Ui.TH_LIGHT), "theme " + nm);
            shot(t, "v3_20_home_" + nm);
            t.setTab(MainActivity.TAB_SVC); shot(t, "v3_21_service_" + nm);
            t.moneySeg = 1; t.setTab(MainActivity.TAB_MONEY); shotW(t, "v3_22_stats_" + nm, 400, 860); t.moneySeg = 0;
            t.open(MainActivity.P_CAR, 0); shot(t, "v3_23_car_" + nm);
            ScreenCar.editOsago(t); idle(); dialogShot(t, "v3_d24_dialog_" + nm);
            t.setTab(MainActivity.TAB_HOME);
            ScreenMoney.deleteExpense(t, 0); idle(); shotW(t, "v3_25_snack_" + nm, 400, 860);
            clickableParent(findText(t.frame, "Отменить")).performClick(); idle();
            t.finish();
        }
        // крупный шрифт 150 %
        Store.prefs(a).edit().putInt("app_theme", Ui.TH_DARK).commit();
        RuntimeEnvironment.setFontScale(1.5f);
        MainActivity big = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        shot(big, "v3_30_font150_home");
        big.setTab(MainActivity.TAB_SVC); shotW(big, "v3_31_font150_service", 400, 860);
        big.moneySeg = 0; big.setTab(MainActivity.TAB_MONEY); shotW(big, "v3_32_font150_money", 400, 860);
        big.showAddSheet(); idle(); dialogShot(big, "v3_d33_font150_sheet");
        big.finish();
        RuntimeEnvironment.setFontScale(1.0f);
        // планшет / альбомная: две колонки
        RuntimeEnvironment.setQualifiers("w900dp-h600dp-land");
        MainActivity tab = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        check(tab.wide() && tab.scroll.getChildAt(0) instanceof Fx.Masonry, "two columns on wide screen");
        shotW(tab, "v3_40_tablet_home", 900, 600);
        fullW(tab, "v3_40_tablet_home_full", 900);
        tab.setTab(MainActivity.TAB_SVC); fullW(tab, "v3_41_tablet_service_full", 900);
        tab.open(MainActivity.P_CAR, 0); fullW(tab, "v3_42_tablet_car_full", 900);
        tab.finish();
        RuntimeEnvironment.setQualifiers("w400dp-h860dp-port-xhdpi");
        Store.prefs(a).edit().putInt("app_theme", Ui.TH_SYSTEM).commit();
        Ui.applyTheme(a);
        a.book = Store.load(a);
        a.render(false);
        System.out.println("V3 ALL OK");
    }

    // ------------------------------------------------------------------ v3.1: быстрая заправка и сканер

    static void actShot(android.app.Activity act, String name, int wdp, int hdp) throws Exception {
        View root = act.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(wdp), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Ui.dp(hdp), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(0xFF202428);
        root.draw(cv);
        try (FileOutputStream f = new FileOutputStream(OUT + "/" + name + ".png")) { bm.compress(Bitmap.CompressFormat.PNG, 100, f); }
        System.out.println("activity " + name);
    }

    /** Яркостный канал кадра камеры (с «хвостом» строки rowStride) с QR-кодом в центре; rot — повёрнутый на 90°. */
    static byte[] lumaWithQr(String text, int w, int h, int rs, boolean rot) throws Exception {
        com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 380, 380);
        byte[] y = new byte[rs * h];
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < y.length; i++) y[i] = (byte) (150 + rnd.nextInt(40));
        int ox = (w - m.getWidth()) / 2, oy = (h - m.getHeight()) / 2;
        for (int yy = 0; yy < m.getHeight(); yy++) for (int xx = 0; xx < m.getWidth(); xx++) {
            boolean dark = rot ? m.get(yy, m.getWidth() - 1 - xx) : m.get(xx, yy);
            y[(oy + yy) * rs + ox + xx] = (byte) (dark ? 35 + rnd.nextInt(20) : 215 + rnd.nextInt(25));
        }
        return y;
    }

    static View findDesc(View v, String prefix) {
        if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith(prefix)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View r = findDesc(((ViewGroup) v).getChildAt(i), prefix);
            if (r != null) return r;
        }
        return null;
    }

    static void v31(MainActivity a) throws Exception {
        System.out.println("---- v3.1 quick fuel");
        Ui.density = a.getResources().getDisplayMetrics().density;   // после проверки планшета
        a.book = Store.load(a);
        a.render(false);
        OwnerBook b = a.book;
        java.util.Calendar today = a.today();
        // разбор пробега
        check(QuickFuel.parseOdo("+350", 143000) == 143350, "odo +350");
        check(QuickFuel.parseOdo("350", 143000) == 143350, "odo short number = since last time");
        check(QuickFuel.parseOdo("143 500", 143000) == 143500, "odo full number");
        check(QuickFuel.parseOdo("", 143000) == 0, "odo empty = unknown");
        check(QuickFuel.parseOdo("+5", 0) == -1, "odo plus without base");

        // в приложении: «+» → Заправка
        a.setTab(MainActivity.TAB_HOME);
        int before = b.expenses.size();
        double price = QuickFuel.lastPrice(b);
        check(price > 20 && price < 300, "last price " + price);
        a.showAddSheet(); idle();
        a.lastSheet.dismiss();
        a.addAction(0); idle();
        Dialog qd = ShadowDialog.getLatestDialog();
        check(qd != null && qd.isShowing() && findText(qd.getWindow().getDecorView(), "Сохранить") != null, "plus -> quick fuel sheet");
        qd.dismiss(); idle();
        QuickFuel.Sheet s = a.quickFuel(); idle();
        check(s.d.isShowing(), "quick fuel sheet shown");
        dialogShotKeep(a, "q1_quick_fuel_empty");
        s.sum.setText("2500"); idle();
        double lit = Fmt.parseDouble(s.liters.getText().toString());
        check(Math.abs(lit - 2500 / price) < 0.01, "liters auto " + lit);
        s.liters.setText("40"); idle();
        check(s.priceInfo.getText().toString().contains("62,50"), "price from liters " + s.priceInfo.getText());
        s.liters.setText(""); idle();
        check(Math.abs(Fmt.parseDouble(s.liters.getText().toString()) - 2500 / price) < 0.01, "liters auto again after clearing");
        s.odo.setText("420"); idle();
        check(s.odoInfo.getText().toString().startsWith("="), "odo info " + s.odoInfo.getText());
        dialogShotKeep(a, "q2_quick_fuel_filled");
        int odoBefore = b.realOdometerKm;
        s.save.run(); idle();
        check(a.book.expenses.size() == before + 1, "saved in app");
        OwnerBook.Expense e = a.book.expenses.get(a.book.expenses.size() - 1);
        check(e.amountRub == 2500 && e.odometerKm == odoBefore + 420 && e.note.startsWith("АИ-") && e.liters > 0 && e.date.equals(Fmt.dmy(today)),
                "expense fields " + e.note + " " + e.liters + " " + e.odometerKm);
        check(a.book.realOdometerKm == odoBefore + 420, "odometer updated");
        check(!s.d.isShowing(), "sheet closed after save");
        shot(a, "q3_after_save_snack");
        // дубль
        QuickFuel.Sheet s2 = a.quickFuel(); idle();
        s2.sum.setText("2500"); idle();
        check(s2.warn.getVisibility() == View.VISIBLE, "duplicate warning: " + s2.warn.getText());
        s2.d.dismiss(); idle();
        // долгое нажатие на «+»
        View plus = findDesc(a.getWindow().getDecorView(), "Добавить:");
        check(plus != null && plus.performLongClick(), "long press on plus");
        idle();
        Dialog lp = ShadowDialog.getLatestDialog();
        check(lp.isShowing() && findText(lp.getWindow().getDecorView(), "Ещё поля") != null, "long press -> quick fuel");
        // «Ещё поля» → полная форма с уже введённым
        EditText lsum = findEdit(lp.getWindow().getDecorView());
        lsum.setText("1999"); idle();
        clickableParent(findText(lp.getWindow().getDecorView(), "Ещё поля")).performClick(); idle();
        AlertDialog full = (AlertDialog) ShadowDialog.getLatestDialog();
        check(full.isShowing() && "1999".equals(findEdit(full.getWindow().getDecorView()).getText().toString()), "more fields -> full form with amount");
        full.dismiss(); idle();
        // то же из окна поверх рабочего стола (через интент)
        a.handleAction(new android.content.Intent(MainActivity.ACT_FUEL).putExtra("qf_amount", 1800).putExtra("qf_liters", 30.0)
                .putExtra("qf_cat", 0).putExtra("qf_note", "АИ-92").putExtra("qf_date", Fmt.dmy(today)));
        idle();
        AlertDialog fd = (AlertDialog) ShadowDialog.getLatestDialog();
        check(fd.isShowing() && "1800".equals(findEdit(fd.getWindow().getDecorView()).getText().toString()), "intent extras -> full form");
        fd.dismiss(); idle();
        while (a.stack.size() > 1) a.back();

        // ---- поверх рабочего стола
        org.robolectric.android.controller.ActivityController<MainActivity> mc = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        int n0 = mc.get().book.expenses.size();
        mc.pause();
        QuickFuelActivity qa = Robolectric.buildActivity(QuickFuelActivity.class).setup().get(); idle();
        check(qa.sheet != null && qa.sheet.d.isShowing(), "standalone sheet");
        qa.sheet.sum.setText("3100"); idle();
        dialogShotKeep(a, "q4_standalone");
        qa.sheet.save.run(); idle();
        check(Store.load(a).expenses.size() == n0 + 1, "standalone saved to file");
        OwnerBook.Expense se = Store.load(a).expenses.get(n0);
        check(se.odometerKm == 0 && se.liters > 0, "no odometer -> 0, liters estimated");
        dialogShotKeep(a, "q5_done_undo");
        View undo = findText(qa.sheet.box, "Отменить");
        check(undo != null, "undo button");
        clickableParent(undo).performClick(); idle();
        check(Store.load(a).expenses.size() == n0, "undo removes from file");
        check(qa.isFinishing(), "closes after undo");
        QuickFuelActivity qb = Robolectric.buildActivity(QuickFuelActivity.class).setup().get(); idle();
        qb.sheet.sum.setText("3200"); qb.sheet.save.run(); idle();
        mc.resume(); idle();
        check(mc.get().book.expenses.size() == n0 + 1, "main window reloads after external save");
        mc.pause().stop().destroy();
        a.book = Store.load(a);

        // ---- сканер: распознавание кадра камеры
        java.util.Map<com.google.zxing.DecodeHintType, Object> hn = new java.util.EnumMap<>(com.google.zxing.DecodeHintType.class);
        hn.put(com.google.zxing.DecodeHintType.POSSIBLE_FORMATS, java.util.Collections.singletonList(com.google.zxing.BarcodeFormat.QR_CODE));
        String rq = "t=20261127T0815&s=3150.00&fn=9282440300682838&i=4321&fp=1234567890&n=1";
        com.google.zxing.qrcode.QRCodeReader qrr = new com.google.zxing.qrcode.QRCodeReader();
        check(rq.equals(ScanActivity.decodeLuma(qrr, lumaWithQr(rq, 1280, 720, 1344, false), 1344, 1280, 720, hn, false)), "camera frame decode (center)");
        check(rq.equals(ScanActivity.decodeLuma(qrr, lumaWithQr(rq, 1280, 720, 1280, true), 1280, 1280, 720, hn, true)), "camera frame decode (rotated, whole)");
        check(ScanActivity.decodeLuma(qrr, new byte[1280 * 720], 1280, 1280, 720, hn, false) == null, "empty frame -> null");
        android.util.Size cs = ScanActivity.chooseSize(new android.util.Size[] { new android.util.Size(4000, 3000), new android.util.Size(1920, 1080),
                new android.util.Size(1280, 720), new android.util.Size(640, 480) }, null);
        check(cs.getWidth() == 1280, "camera size " + cs);

        // ---- сканер: экран
        org.robolectric.shadows.ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.grantPermissions(android.Manifest.permission.CAMERA);
        ScanActivity sa = Robolectric.buildActivity(ScanActivity.class).setup().get(); idle();
        check(sa.panel.getVisibility() != View.VISIBLE, "scanner without panel when permitted");
        actShot(sa, "q6_scanner", 400, 860);
        sa.onReceipt(Receipt.parse(rq), null); idle();
        check(sa.sheet != null && sa.sheet.d.isShowing() && "3150".equals(sa.sheet.sum.getText().toString()), "receipt -> quick sheet with sum");
        check(findText(sa.sheet.box, "Заправка") != null && findText(sa.sheet.box, "Прочее") != null, "receipt category chips");
        actShot(sa, "q7_scan_found", 400, 860);
        dialogShotKeep(a, "q8_receipt_sheet");
        sa.sheet.d.dismiss(); idle();
        check(sa.sheet == null && !sa.found && !sa.isFinishing(), "cancel -> scanning again");
        sa.onReceipt(Receipt.parse(rq), null); idle();
        int n1 = Store.load(a).expenses.size();
        sa.sheet.save.run(); idle();
        check(Store.load(a).expenses.size() == n1 + 1 && Store.load(a).expenses.get(n1).amountRub == 3150, "receipt saved");
        sa.sheet.d.dismiss(); idle();
        check(sa.isFinishing(), "scanner closes after save");
        // нет разрешения на камеру
        app.denyPermissions(android.Manifest.permission.CAMERA);
        ScanActivity sd = Robolectric.buildActivity(ScanActivity.class).setup().get(); idle();
        sd.onRequestPermissionsResult(ScanActivity.REQ_PERM, new String[] { android.Manifest.permission.CAMERA }, new int[] { android.content.pm.PackageManager.PERMISSION_DENIED });
        idle();
        check(sd.panel.getVisibility() == View.VISIBLE && findText(sd.panel, "Выбрать фото или скриншот") != null, "no permission -> gallery fallback");
        actShot(sd, "q9_scan_noperm", 400, 860);

        // ---- виджеты: ⛽ и QR на всех размерах
        a.book = Store.load(a);
        widgetShot(a, Widget.views(a, a.book, Widget.K_SMALL), 150, 64, "q10_widget_s", 0xFF3D4B5A);
        widgetShot(a, Widget.views(a, a.book, Widget.K_SMALL), 180, 64, "q10b_widget_s180", 0xFF3D4B5A);
        widgetShot(a, Widget.views(a, a.book, Widget.K_SQUARE), 150, 150, "q11_widget_q", 0xFF3D4B5A);
        widgetShot(a, Widget.views(a, a.book, Widget.K_WIDE), 330, 64, "q12_widget_wide", 0xFF3D4B5A);
        for (int k : new int[] { Widget.K_SMALL, Widget.K_SQUARE, Widget.K_WIDE, Widget.K_LARGE }) {
            FrameLayout host = new FrameLayout(a);
            View wv = Widget.views(a, a.book, k).apply(a, host);
            check(wv.findViewById(R.id.b_fuel) != null && wv.findViewById(R.id.b_qr) != null, "widget kind " + k + " has fuel+qr");
        }
        // страница настроек
        a.open(MainActivity.P_MORE, MainActivity.MORE_WIDGET); idle();
        check(findText(a.content, "Быстрая заправка") != null, "settings: quick shortcuts card");
        shot(a, "q13_more_widget");
        a.pinShortcut(false);
        a.back();
        a.render(false);
        System.out.println("V31 ALL OK");
    }

    static EditText findEdit(View v) {
        if (v instanceof EditText) return (EditText) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            EditText e = findEdit(((ViewGroup) v).getChildAt(i));
            if (e != null) return e;
        }
        return null;
    }

    static void collectEdits(View v, java.util.List<EditText> out) {
        if (v instanceof EditText) out.add((EditText) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collectEdits(((ViewGroup) v).getChildAt(i), out);
    }
}
