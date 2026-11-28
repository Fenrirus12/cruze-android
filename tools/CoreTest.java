import ru.moykruz.app.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Проверка логики без Android: java -cp json.jar:out CoreTest kb.json */
public class CoreTest {
    static int fails = 0;
    static void check(boolean c, String what) { System.out.println((c ? "OK   " : "FAIL ") + what); if (!c) fails++; }

    public static void main(String[] a) throws Exception {
        Kb kb = new Kb(new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8));
        check(kb.parts.size() >= 46 && kb.codes.size() == 85 && kb.diy.size() == 14 && kb.cities.size() == 10, "kb sizes " + kb.parts.size() + "/" + kb.codes.size() + "/" + kb.diy.size());
        check(kb.diyFor(Kb.ENG_18_141).size() == 12, "diy for 1.8 = " + kb.diyFor(0).size());
        check(kb.searchCodes("89", 0).get(0).code.equals("Code 89"), "search 89 -> " + kb.searchCodes("89", 0).get(0).code);
        check(kb.searchCodes("p0171", 0).get(0).code.equals("P0171"), "search p0171");
        check(!kb.searchCodes("термостат", 0).isEmpty(), "search by word: " + kb.searchCodes("термостат", 0).size());

        Calendar today = Calendar.getInstance();
        today.set(2026, Calendar.NOVEMBER, 27, 12, 0, 0);

        // пример журнала: 2025–2026, заправки каждые ~2 недели
        OwnerBook b = new OwnerBook();
        b.realOdometerKm = 142424;
        b.lastOilKm = 135524; b.lastAtfKm = 120424; b.lastPlugsKm = 130424; b.lastCoolantKm = 92424; b.lastGrmKm = 102424;
        b.osagoDate = "05.12.2026";
        b.ownerName = "Иван \"Круз\" Петров\\тест";
        int odo = 120000;
        Calendar c = Calendar.getInstance(); c.set(2025, Calendar.JANUARY, 3);
        while (c.before(today)) {
            OwnerBook.Expense e = new OwnerBook.Expense();
            e.date = Fmt.dmy(c); e.category = 0; e.liters = 42.5; e.amountRub = (int) Math.round(42.5 * 58.9); odo += 450; e.odometerKm = odo; e.note = "АИ-95";
            b.expenses.add(e);
            c.add(Calendar.DAY_OF_MONTH, 14);
        }
        OwnerBook.Expense os = new OwnerBook.Expense(); os.date = "10.12.2025"; os.category = 3; os.amountRub = 9400; os.note = "ОСАГО продление"; b.expenses.add(os);
        OwnerBook.Expense to = new OwnerBook.Expense(); to.date = "15.03.2026"; to.category = 1; to.amountRub = 5200; to.odometerKm = 135524; to.note = "Масло + фильтр"; b.expenses.add(to);
        OwnerBook.CustomPart cp = new OwnerBook.CustomPart(); cp.name = "Щётка \"зима\""; cp.oemCode = "123"; b.customParts.add(cp);

        String js = b.toJson();
        OwnerBook b2 = OwnerBook.fromJson(js);
        check(b2.toJson().equals(js), "json round-trip stable");
        check(b2.ownerName.equals("Иван \"Круз\" Петров\\тест"), "escape: " + b2.ownerName);
        check(b2.expenses.size() == b.expenses.size(), "expenses " + b2.expenses.size());

        OwnerBook.FuelStats fs = b.computeFuelStats();
        check(Math.abs(fs.avgL100 - 42.5 * 100 / 450) < 0.01, "avg l/100 = " + fs.avgL100);
        OwnerBook.YearSummary ys = b.computeYearSummary(2026, today);
        System.out.println("  total=" + ys.total + " prev=" + ys.prevTotal + " km=" + ys.kmDriven + " rub/km=" + ys.rubPerKm
                + " fcKm=" + ys.fcKm + " fcFuel=" + ys.fcFuel + " fcSvc=" + ys.fcService + " (" + ys.fcServiceList + ") osago=" + ys.fcOsago
                + " other=" + ys.fcOther + " fcTotal=" + ys.fcTotal);
        check(ys.fcOsagoFromLog && ys.fcOsago == 9400, "osago from log");
        check(ys.fcKmFromLog && ys.fcKm == 11500, "fc km from log = " + ys.fcKm);
        List<OwnerBook.Reminder> rem = b.reminders(today);
        for (OwnerBook.Reminder r : rem) System.out.println("  rem[" + r.severity + "] " + r.title + " — " + r.text);
        check(rem.size() >= 2 && rem.get(0).severity == 2, "reminders");
        check(Fmt.daysUntil("05.12.2026", today) == 8, "daysUntil = " + Fmt.daysUntil("05.12.2026", today));
        check(Fmt.num(152832).equals("152\u00A0832"), "num format");
        check(Fmt.parseDouble("45,7 л") == 45.7 && Fmt.parseInt("4 500") == 4500, "parse");
        check(Fmt.days(21).equals("21\u00A0день") && Fmt.days(12).equals("12\u00A0дней") && Fmt.days(3).equals("3\u00A0дня"), "plural days");

        // формат ПК: строка без \\u, ключи в ожидаемом виде
        check(js.contains("\"real_odometer\": 142424,") && js.contains("\"calc_rt\": false,") && !js.contains("\\u"), "PC format");

        b.markSeasonTipDone("washer", today);
        check(b.isSeasonTipDone("washer", today) && b.seasonDone.equals("washer@2026A;"), "season done " + b.seasonDone);

        String wjs = "{\"current\":{\"temperature_2m\":-3.4,\"weather_code\":73,\"precipitation\":0.4,\"is_day\":1},"
                + "\"daily\":{\"time\":[\"2026-11-27\",\"2026-11-28\",\"2026-11-29\",\"2026-11-30\",\"2026-12-01\",\"2026-12-02\",\"2026-12-03\"],"
                + "\"weather_code\":[73,3,0,0,1,71,73],\"temperature_2m_min\":[-6.1,-9.0,-12.3,-17.2,-15.0,-8.4,-4.0],"
                + "\"temperature_2m_max\":[-1.0,-3.2,-5.1,-8.0,-6.3,-2.1,0.4],\"precipitation_probability_max\":[80,40,10,5,20,60,70]}}";
        Weather w = Weather.parse(wjs, 0);
        check(w != null && w.numDays == 7 && w.minTempNext == -9.0, "weather parse");
        List<Weather.Tip> tips = Weather.seasonTips(w, b, today, true);
        for (Weather.Tip t : tips) System.out.println("  tip[" + t.severity + (t.done ? ",done" : "") + "] " + t.title);
        System.out.println("  advice: " + w.adviceText());
        check(tips.size() >= 3 && tips.get(tips.size() - 1).done, "tips, done last");

        String rep = b.reportText(today);
        check(rep.contains("ПРОГНОЗ НА 2027") && rep.contains("Щётка"), "report");

        // ---------------- v1.1: история, свои пункты, неполные заправки, файл, QR
        OwnerBook h = OwnerBook.fromJson(b.toJson());
        h.realOdometerKm = 142424;
        check(h.eventsFor("oil").isEmpty(), "no history yet");
        h.markSvcDone(0, 142400, "20.11.2026", 4800, "Mobil 1 5W-30");
        List<OwnerBook.SvcEvent> oh = h.eventsFor("oil");
        check(oh.size() == 2 && oh.get(0).km == 142400 && oh.get(1).km == 135524, "oil history seeded + new: " + oh.size());
        check(h.lastOilKm == 142400, "lastOil updated");
        h.deleteSvcEvent(0, oh.get(0));
        check(h.lastOilKm == 135524, "delete -> recalc " + h.lastOilKm);
        OwnerBook.CustomSvc br = h.addCustomSvc("Тормозная жидкость", 40000, 24, 2500);
        int bi = h.svcItems().size() - 1;
        check(bi == 5 && h.svcItems().get(bi).key.equals("c" + br.id), "custom idx/key");
        h.markSvcDone(bi, 110000, "01.10.2024", 2300, "");
        OwnerBook.Svc bs = h.svcItems().get(bi);
        int dl = h.svcDaysLeft(bs, today);
        check(dl < 0 && dl > -60, "time-based overdue days " + dl);
        check(OwnerBook.intervalText(bs).replace('\u00a0', ' ').contains("40 000") && OwnerBook.intervalText(bs).contains("2 года"), "interval text: " + OwnerBook.intervalText(bs));
        boolean remind = false;
        for (OwnerBook.Reminder r : h.reminders(today)) if (r.title.toLowerCase().contains("тормозная") && r.severity == 2) remind = true;
        check(remind, "time reminder for custom item");
        OwnerBook.CustomSvc wi = h.addCustomSvc("Щётки", 0, 12, 1800);
        check(h.svcRemaining(h.svcItems().get(6)) == Integer.MIN_VALUE, "time-only item has no km");
        // JSON round-trip с Android-полями
        String hj = h.toJson();
        OwnerBook h2 = OwnerBook.fromJson(hj);
        check(h2.svcItems().size() == 7 && h2.eventsFor("c" + br.id).size() == 1 && h2.eventsFor("oil").size() == 1, "roundtrip custom+history");
        check(h2.svcItems().get(5).months == 24 && h2.svcItems().get(6).intervalKm == 0, "roundtrip intervals");
        // ПК пересохраняет файл без новых массивов → импорт сохраняет их с телефона
        String pc = hj.substring(0, hj.indexOf("\n  \"custom_svc\"")).replaceAll(",\\s*$", "") + "\n}";
        OwnerBook h3 = OwnerBook.fromJson(pc);
        check(h3.svcItems().size() == 5, "pc file has no custom");
        h3.keepAndroidOnly(h2);
        check(h3.svcItems().size() == 7 && h3.eventsFor("oil").size() == 1, "keepAndroidOnly restores");

        // неполные заправки: full-to-full
        OwnerBook f = new OwnerBook();
        String[][] fills = { { "01.11.2026", "40", "100000", "1" }, { "05.11.2026", "20", "100300", "0" }, { "10.11.2026", "25", "100600", "1" }, { "15.11.2026", "10", "100700", "0" } };
        for (String[] r : fills) {
            OwnerBook.Expense e = new OwnerBook.Expense(); e.date = r[0]; e.liters = Double.parseDouble(r[1]); e.amountRub = 3000; e.odometerKm = Integer.parseInt(r[2]); e.full = r[3].equals("1");
            f.expenses.add(e);
        }
        OwnerBook.FuelStats ffs = f.computeFuelStats();
        check(Math.abs(ffs.lastL100 - 7.5) < 0.01 && Math.abs(ffs.avgL100 - 7.5) < 0.01, "partial fill -> 45 l / 600 km = " + ffs.lastL100 + " / " + ffs.avgL100);
        check(ffs.pendingPartial, "pending partial");
        // заправка без пробега (быстрый ввод): её литры идут в следующий бак с пробегом
        OwnerBook g = new OwnerBook();
        String[][] gf = { { "01.11.2026", "40", "100000", "1" }, { "05.11.2026", "30", "0", "1" }, { "10.11.2026", "35", "100800", "1" } };
        for (String[] r : gf) {
            OwnerBook.Expense e = new OwnerBook.Expense(); e.date = r[0]; e.liters = Double.parseDouble(r[1]); e.amountRub = 3000; e.odometerKm = Integer.parseInt(r[2]); e.full = r[3].equals("1");
            g.expenses.add(e);
        }
        OwnerBook.FuelStats gfs = g.computeFuelStats();
        check(Math.abs(gfs.lastL100 - 8.125) < 0.01 && Math.abs(gfs.avgL100 - 8.125) < 0.01, "fill without odometer -> 65 l / 800 km = " + gfs.lastL100);
        check(g.fuelSeries().size() == 1 && Math.abs(g.fuelSeries().get(0).v - 8.125) < 0.01, "series counts fill without odometer");
        String fj = f.toJson();
        check(fj.contains("\"f\":0") && OwnerBook.fromJson(fj).expenses.get(1).full == false && OwnerBook.fromJson(fj).expenses.get(0).full, "full flag json");

        // QR чека
        Receipt.Info qi = Receipt.parse("t=20261127T1530&s=2500.50&fn=9282440300682838&i=12345&fp=1234567890&n=1");
        check(qi != null && qi.date.equals("27.11.2026") && qi.time.equals("15:30") && Math.abs(qi.sum - 2500.5) < 1e-6, "qr parse");
        Receipt.Info q2 = Receipt.parse("https://check.ofd.ru/rec?t=20260301T090105&s=1800&fn=1&i=2&fp=3&n=2");
        check(q2 != null && q2.date.equals("01.03.2026") && q2.opType == 2, "qr url parse");
        check(Receipt.parse("https://example.com") == null && Receipt.parse("t=xx&s=1") == null, "qr reject");
        // ZXing: сгенерировать QR чека, «сфотографировать» (масштаб, шум, серый фон) и распознать
        String qtxt = "t=20261127T1530&s=2500.50&fn=9282440300682838&i=12345&fp=1234567890&n=1";
        com.google.zxing.common.BitMatrix bmx = new com.google.zxing.qrcode.QRCodeWriter().encode(qtxt, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0);
        int sc = 7, pad = 120, W = bmx.getWidth() * sc + pad * 2;
        int[] px = new int[W * W];
        java.util.Random rnd = new java.util.Random(1);
        for (int yy = 0; yy < W; yy++) for (int xx = 0; xx < W; xx++) {
            int mx = (xx - pad) / sc, my = (yy - pad) / sc;
            boolean dark = xx >= pad && yy >= pad && mx < bmx.getWidth() && my < bmx.getHeight() && bmx.get(mx, my);
            int v = (dark ? 40 : 205) + rnd.nextInt(30) - 15 + (xx * 30 / W);
            v = Math.max(0, Math.min(255, v));
            px[yy * W + xx] = 0xFF000000 | (v << 16) | (v << 8) | v;
        }
        java.util.Map<com.google.zxing.DecodeHintType, Object> hints = new java.util.EnumMap<>(com.google.zxing.DecodeHintType.class);
        hints.put(com.google.zxing.DecodeHintType.TRY_HARDER, Boolean.TRUE);
        String dec = Receipt.tryDecode(W, W, px, hints);
        check(qtxt.equals(dec) && Receipt.parse(dec) != null, "zxing decode synthetic receipt");

        // ---- v3.0: голосовой ввод
        Voice.Result v1 = Voice.parse("заправка сорок литров две тысячи пятьсот");
        check(v1.kind == Voice.K_FUEL && Math.abs(v1.liters - 40) < 1e-6 && v1.amount == 2500, "voice fuel words: " + v1);
        Voice.Result v2 = Voice.parse("Заправил 42,5 л на 2 800 рублей пробег 143 250");
        check(v2.kind == Voice.K_FUEL && Math.abs(v2.liters - 42.5) < 1e-6 && v2.amount == 2800 && v2.odo == 143250, "voice fuel digits: " + v2);
        Voice.Result v3 = Voice.parse("мойка 600 рублей");
        check(v3.kind == Voice.K_EXPENSE && v3.category == 3 && v3.amount == 600 && v3.note.equals("Мойка"), "voice wash: " + v3);
        Voice.Result v4 = Voice.parse("пробег сто сорок три тысячи двести");
        check(v4.kind == Voice.K_ODO && v4.odo == 143200, "voice odo words: " + v4);
        Voice.Result v5 = Voice.parse("колодки передние 3500");
        check(v5.kind == Voice.K_EXPENSE && v5.category == 2 && v5.amount == 3500, "voice parts: " + v5);
        Voice.Result v6 = Voice.parse("шиномонтаж полторы тысячи");
        check(v6.kind == Voice.K_EXPENSE && v6.category == 1 && v6.amount == 1500, "voice service 1.5k: " + v6);
        Voice.Result v7 = Voice.parse("бензин 95-й 30 литров неполный бак");
        check(v7.kind == Voice.K_FUEL && Math.abs(v7.liters - 30) < 1e-6 && !v7.full && v7.note.equals("АИ-95"), "voice grade/partial: " + v7);
        check(Voice.parse("привет как дела").kind == Voice.K_NONE, "voice nonsense");
        Voice.Result v8 = Voice.parse("заправка 2500");
        check(v8.kind == Voice.K_FUEL && v8.amount == 2500 && v8.liters == 0, "voice fuel sum only: " + v8);

        // ---- v3.0: шины, покупки, даты — сохраняются и не мешают ПК
        OwnerBook tb = new OwnerBook();
        tb.realOdometerKm = 140000;
        OwnerBook.TireSet t1 = new OwnerBook.TireSet(); t1.id = tb.nextId(0); t1.name = "Nokian"; t1.season = 1; t1.tread = 5.5; tb.tires.add(t1);
        OwnerBook.TireSet t2 = new OwnerBook.TireSet(); t2.id = tb.nextId(0); t2.name = "Michelin"; t2.season = 0; t2.km = 12000; tb.tires.add(t2);
        check(t1.id != t2.id, "tire ids unique");
        tb.swapTires(t2, 140000, "15.04.2026");
        tb.realOdometerKm = 147500;
        check(tb.mountedTire() == t2 && tb.tireKm(t2) == 19500, "tire km mounted: " + tb.tireKm(t2));
        tb.swapTires(t1, 147500, "20.10.2026");
        check(tb.mountedTire() == t1 && tb.tireKm(t2) == 19500, "tire km kept after swap: " + tb.tireKm(t2));
        check(OwnerBook.tireMin(t1) == 4.0 && OwnerBook.tireMin(t2) == 1.6, "tire legal min");
        OwnerBook.ShopItem si = new OwnerBook.ShopItem(); si.name = "Фильтр масляный"; si.code = "93185674"; si.qty = 2; si.price = 450; tb.shop.add(si);
        OwnerBook.DateRem dr = new OwnerBook.DateRem(); dr.id = tb.nextId(1); dr.title = "Техосмотр"; dr.date = "01.12.2026"; dr.repeatMonths = 12; tb.dates.add(dr);
        String tj = tb.toJson();
        OwnerBook tb2 = OwnerBook.fromJson(tj);
        check(tb2.tires.size() == 2 && tb2.mountedTire() != null && tb2.mountedTire().name.equals("Nokian") && tb2.tireKm(tb2.tires.get(1)) == 19500, "tires json roundtrip");
        check(tb2.shop.size() == 1 && tb2.shop.get(0).qty == 2 && tb2.shop.get(0).code.equals("93185674"), "shop json roundtrip");
        check(tb2.dates.size() == 1 && tb2.dates.get(0).repeatMonths == 12 && tb2.dates.get(0).title.equals("Техосмотр"), "dates json roundtrip");
        check(OwnerBook.addMonths("31.01.2026", 1).equals("28.02.2026") && OwnerBook.addMonths("01.12.2026", 12).equals("01.12.2027"), "addMonths");
        // файл с ПК (без новых ключей) не стирает шины/покупки/даты на телефоне
        OwnerBook pcf = OwnerBook.fromJson("{\"engine_type\":\"18_141\",\"real_odometer\":150000,\"expenses\":[]}");
        pcf.keepAndroidOnly(tb2);
        check(pcf.tires.size() == 2 && pcf.shop.size() == 1 && pcf.dates.size() == 1, "pc import keeps android-only v3 data");

        // ---- v3.0: кэш расчётов
        OwnerBook cb = OwnerBook.fromJson(fj);
        cb.setCache(true);
        OwnerBook.FuelStats c1 = cb.computeFuelStats(), c2 = cb.computeFuelStats();
        check(c1 == c2, "fuel stats cached within render");
        cb.setCache(false);
        check(cb.computeFuelStats() != c1, "cache dropped after render");

        System.out.println(fails == 0 ? "ALL OK" : ("FAILS: " + fails));
        System.exit(fails == 0 ? 0 : 1);
    }
}
