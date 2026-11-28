package ru.moykruz.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Сервисная книжка и бортжурнал. Формат файла — тот же cruze_owner_data.json, что у ПК-версии «Мой Круз»,
 * поэтому файл можно переносить между телефоном и компьютером в обе стороны.
 */
public final class OwnerBook {
    public static final String[] CAT_NAMES = { "Топливо", "ТО", "Запчасти", "Прочее" };

    public int engineType = Kb.ENG_18_141;
    public int gearboxType = Kb.GBX_AT6;
    public int cityIdx = 0;

    public String ownerName = "", plateNumber = "", vinNumber = "", osagoDate = "";
    public int realOdometerKm = 0;
    public int lastOilKm = 0, lastAtfKm = 0, lastPlugsKm = 0, lastCoolantKm = 0, lastGrmKm = 0;

    public double calcDistKm = 250.0, calcFuelL100 = 9.6, calcRubPerL = 61.5;
    public boolean calcRoundTrip = false, calcUseReal = true;
    public String seasonDone = "";

    public final List<Expense> expenses = new ArrayList<>();
    public final List<CustomPart> customParts = new ArrayList<>();
    public final List<CustomSvc> customSvc = new ArrayList<>();
    public final List<SvcEvent> svcHistory = new ArrayList<>();
    // v3.0, только Android (ПК-версия эти ключи не хранит — при загрузке с ПК берутся из прежней книжки)
    public final List<TireSet> tires = new ArrayList<>();
    public final List<ShopItem> shop = new ArrayList<>();
    public final List<DateRem> dates = new ArrayList<>();
    boolean fileHadTires, fileHadShop, fileHadDates;

    /** Комплект шин. Пробег копится, пока комплект стоит на машине (mountedAt > 0). */
    public static final class TireSet {
        public int id, season, year, km, mountedAt;   // season: 0 лето, 1 зима шипы, 2 зима липучка, 3 всесезон
        public double tread;                           // остаток протектора, мм (0 — не мерили)
        public String name = "", size = "", storage = "", treadDate = "", mountDate = "";
    }
    public static final String[] TIRE_SEASONS = { "Летние", "Зимние шипованные", "Зимние нешипованные", "Всесезонные" };

    /** Строка списка покупок. */
    public static final class ShopItem {
        public String name = "", code = "", brand = "", svc = "";
        public int qty = 1, price;   // цена за штуку, ₽ (0 — не знаем)
        public boolean done;
    }

    /** Напоминание по дате: техосмотр, налог, гарантия… repeatMonths > 0 — повторять. */
    public static final class DateRem {
        public int id, repeatMonths;
        public String title = "", date = "", note = "";
    }

    // ---- кэш расчётов на время одной перерисовки экрана (данные в это время не меняются)
    private boolean cacheOn;
    private List<Svc> cSvc;
    private FuelStats cFuel;
    private List<Reminder> cRem;
    private long cRemDay = -1;

    public void setCache(boolean on) { cacheOn = on; cSvc = null; cFuel = null; cRem = null; cRemDay = -1; }
    /** Были ли в загруженном файле ключи только Android-версии (ПК-версия их не хранит). */
    public boolean fileHadHistory, fileHadCustomSvc, fileHadFullFlags;

    /** Свой пункт регламента: по пробегу, по времени или по тому, что наступит раньше. */
    public static final class CustomSvc {
        public int id;
        public String name = "";
        public int intervalKm, months, lastKm;
        public String lastDate = "";
        public long cost;
    }

    /** Запись истории замен: key — oil/atf/plugs/coolant/grm или c<id> для своих пунктов. */
    public static final class SvcEvent {
        public String key = "", date = "", note = "";
        public int km, rub;
    }

    public static final class Expense {
        public String date = "";      // «27.11.2026»
        public int category = 0;      // 0 топливо, 1 ТО, 2 запчасти, 3 прочее
        public int amountRub = 0;
        public int odometerKm = 0;
        public String note = "";
        public double liters = 0.0;
        public boolean full = true;   // заправка до полного бака (в файле ключ "f":0 только у неполных)

        public Expense copy() {
            Expense e = new Expense();
            e.date = date; e.category = category; e.amountRub = amountRub; e.odometerKm = odometerKm; e.note = note; e.liters = liters; e.full = full;
            return e;
        }
    }

    public static final class CustomPart {
        public String name = "", oemBrand = "", oemCode = "", altBrand = "", altCode = "", note = "";
    }

    // ------------------------------------------------------------------ загрузка / сохранение

    public static OwnerBook fromJson(String js) throws Exception {
        JSONObject o = new JSONObject(js);
        if (!o.has("engine_type") && !o.has("expenses") && !o.has("real_odometer"))
            throw new IllegalArgumentException("Это не файл данных «Мой Круз»");
        OwnerBook b = new OwnerBook();
        b.engineType = clamp(o.optInt("engine_type", 0), 0, 2);
        b.gearboxType = clamp(o.optInt("gearbox_type", 0), 0, 1);
        b.cityIdx = Math.max(0, o.optInt("city_idx", 0));
        b.ownerName = o.optString("owner_name", "");
        b.plateNumber = o.optString("plate_number", "");
        b.vinNumber = o.optString("vin_number", "");
        b.osagoDate = o.optString("osago_date", "");
        b.realOdometerKm = Math.max(0, o.optInt("real_odometer", 0));
        b.lastOilKm = Math.max(0, o.optInt("last_oil_km", 0));
        b.lastAtfKm = Math.max(0, o.optInt("last_atf_km", 0));
        b.lastPlugsKm = Math.max(0, o.optInt("last_plugs_km", 0));
        b.lastCoolantKm = Math.max(0, o.optInt("last_coolant_km", 0));
        b.lastGrmKm = Math.max(0, o.optInt("last_grm_km", 0));
        b.calcDistKm = Math.max(1.0, o.optDouble("calc_dist", 250.0));
        b.calcFuelL100 = Math.max(3.0, o.optDouble("calc_l100", 9.6));
        b.calcRubPerL = Math.max(1.0, o.optDouble("calc_price", 61.5));
        b.calcRoundTrip = optBool(o, "calc_rt", false);
        b.calcUseReal = optBool(o, "calc_use_real", true);
        b.seasonDone = o.optString("season_done", "");
        JSONArray a = o.optJSONArray("expenses");
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            Expense e = new Expense();
            e.date = j.optString("d", "");
            e.category = clamp(j.optInt("c", 0), 0, 3);
            e.amountRub = Math.max(0, j.optInt("a", 0));
            e.odometerKm = Math.max(0, j.optInt("o", 0));
            e.note = j.optString("n", "");
            e.liters = Math.max(0.0, Math.min(500.0, j.optDouble("l", 0.0)));
            if (Double.isNaN(e.liters)) e.liters = 0;
            if (j.has("f")) { e.full = optBool(j, "f", true); b.fileHadFullFlags = true; }
            b.expenses.add(e);
        }
        a = o.optJSONArray("custom_parts");
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            CustomPart c = new CustomPart();
            c.name = j.optString("nm", ""); c.oemBrand = j.optString("ob", ""); c.oemCode = j.optString("oc", "");
            c.altBrand = j.optString("ab", ""); c.altCode = j.optString("ac", ""); c.note = j.optString("nt", "");
            if (!c.name.isEmpty() || !c.oemCode.isEmpty()) b.customParts.add(c);
        }
        a = o.optJSONArray("custom_svc");
        b.fileHadCustomSvc = a != null;
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            CustomSvc c = new CustomSvc();
            c.id = j.optInt("id", i + 1); c.name = j.optString("nm", ""); c.intervalKm = Math.max(0, j.optInt("km", 0));
            c.months = Math.max(0, j.optInt("mo", 0)); c.lastKm = Math.max(0, j.optInt("lk", 0)); c.lastDate = j.optString("ld", "");
            c.cost = Math.max(0, j.optLong("c", 0));
            if (!c.name.isEmpty()) b.customSvc.add(c);
        }
        a = o.optJSONArray("svc_history");
        b.fileHadHistory = a != null;
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            SvcEvent ev = new SvcEvent();
            ev.key = j.optString("k", ""); ev.km = Math.max(0, j.optInt("km", 0)); ev.date = j.optString("d", "");
            ev.rub = Math.max(0, j.optInt("r", 0)); ev.note = j.optString("nt", "");
            if (!ev.key.isEmpty()) b.svcHistory.add(ev);
        }
        a = o.optJSONArray("tires");
        b.fileHadTires = a != null;
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            TireSet t = new TireSet();
            t.id = j.optInt("id", i + 1); t.name = j.optString("nm", ""); t.size = j.optString("sz", "");
            t.season = Math.max(0, Math.min(3, j.optInt("se", 0))); t.storage = j.optString("st", ""); t.year = j.optInt("y", 0);
            t.tread = Math.max(0, j.optDouble("td", 0)); t.treadDate = j.optString("tdd", ""); t.km = Math.max(0, j.optInt("km", 0));
            t.mountedAt = Math.max(0, j.optInt("on", 0)); t.mountDate = j.optString("md", "");
            b.tires.add(t);
        }
        a = o.optJSONArray("shop");
        b.fileHadShop = a != null;
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            ShopItem it = new ShopItem();
            it.name = j.optString("nm", ""); it.code = j.optString("cd", ""); it.brand = j.optString("br", "");
            it.qty = Math.max(1, j.optInt("q", 1)); it.price = Math.max(0, j.optInt("p", 0)); it.done = j.optInt("dn", 0) == 1;
            it.svc = j.optString("k", "");
            if (!it.name.isEmpty()) b.shop.add(it);
        }
        a = o.optJSONArray("dates");
        b.fileHadDates = a != null;
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            DateRem r = new DateRem();
            r.id = j.optInt("id", i + 1); r.title = j.optString("t", ""); r.date = j.optString("d", "");
            r.repeatMonths = Math.max(0, j.optInt("r", 0)); r.note = j.optString("nt", "");
            if (!r.title.isEmpty()) b.dates.add(r);
        }
        return b;
    }

    private static boolean optBool(JSONObject o, String k, boolean def) {
        Object v = o.opt(k);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).doubleValue() != 0;
        return def;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    /** Экранирование ровно как в ПК-версии (её парсер не понимает \\uXXXX): только кавычка и обратная косая. */
    static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') b.append("\\\"");
            else if (c == '\\') b.append("\\\\");
            else if (c == '\n' || c == '\r' || c == '\t') b.append(' ');
            else if (c >= 32) b.append(c);
        }
        return b.toString();
    }

    private static String dot(double v, int dec) { return String.format(Locale.US, "%." + dec + "f", v); }

    public String toJson() {
        StringBuilder o = new StringBuilder("{\n");
        o.append("  \"engine_type\": ").append(engineType).append(",\n");
        o.append("  \"gearbox_type\": ").append(gearboxType).append(",\n");
        o.append("  \"city_idx\": ").append(cityIdx).append(",\n");
        o.append("  \"real_odometer\": ").append(realOdometerKm).append(",\n");
        o.append("  \"last_oil_km\": ").append(lastOilKm).append(",\n");
        o.append("  \"last_atf_km\": ").append(lastAtfKm).append(",\n");
        o.append("  \"last_plugs_km\": ").append(lastPlugsKm).append(",\n");
        o.append("  \"last_coolant_km\": ").append(lastCoolantKm).append(",\n");
        o.append("  \"last_grm_km\": ").append(lastGrmKm).append(",\n");
        o.append("  \"calc_dist\": ").append(dot(calcDistKm, 1)).append(",\n");
        o.append("  \"calc_l100\": ").append(dot(calcFuelL100, 2)).append(",\n");
        o.append("  \"calc_price\": ").append(dot(calcRubPerL, 2)).append(",\n");
        o.append("  \"calc_rt\": ").append(calcRoundTrip).append(",\n");
        o.append("  \"calc_use_real\": ").append(calcUseReal).append(",\n");
        o.append("  \"season_done\": \"").append(esc(seasonDone)).append("\",\n");
        o.append("  \"owner_name\": \"").append(esc(ownerName)).append("\",\n");
        o.append("  \"plate_number\": \"").append(esc(plateNumber)).append("\",\n");
        o.append("  \"vin_number\": \"").append(esc(vinNumber)).append("\",\n");
        o.append("  \"osago_date\": \"").append(esc(osagoDate)).append("\",\n");
        o.append("  \"expenses\": [\n");
        for (int i = 0; i < expenses.size(); i++) {
            Expense e = expenses.get(i);
            o.append("    {\"c\":").append(e.category).append(",\"a\":").append(e.amountRub).append(",\"o\":").append(e.odometerKm).append(',');
            if (e.liters > 0) o.append("\"l\":").append(dot(e.liters, 2)).append(',');
            if (!e.full) o.append("\"f\":0,");
            o.append("\"d\":\"").append(esc(e.date)).append("\",\"n\":\"").append(esc(e.note)).append("\"}");
            if (i + 1 < expenses.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ],\n  \"custom_parts\": [\n");
        for (int i = 0; i < customParts.size(); i++) {
            CustomPart c = customParts.get(i);
            o.append("    {\"nm\":\"").append(esc(c.name)).append("\",\"ob\":\"").append(esc(c.oemBrand))
             .append("\",\"oc\":\"").append(esc(c.oemCode)).append("\",\"ab\":\"").append(esc(c.altBrand))
             .append("\",\"ac\":\"").append(esc(c.altCode)).append("\",\"nt\":\"").append(esc(c.note)).append("\"}");
            if (i + 1 < customParts.size()) o.append(',');
            o.append('\n');
        }
        // ключи только Android-версии — в самом конце, чтобы простой парсер ПК-версии их не задевал
        o.append("  ],\n  \"custom_svc\": [\n");
        for (int i = 0; i < customSvc.size(); i++) {
            CustomSvc c = customSvc.get(i);
            o.append("    {\"id\":").append(c.id).append(",\"nm\":\"").append(esc(c.name)).append("\",\"km\":").append(c.intervalKm)
             .append(",\"mo\":").append(c.months).append(",\"lk\":").append(c.lastKm).append(",\"ld\":\"").append(esc(c.lastDate))
             .append("\",\"c\":").append(c.cost).append('}');
            if (i + 1 < customSvc.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ],\n  \"svc_history\": [\n");
        for (int i = 0; i < svcHistory.size(); i++) {
            SvcEvent ev = svcHistory.get(i);
            o.append("    {\"k\":\"").append(esc(ev.key)).append("\",\"km\":").append(ev.km).append(",\"d\":\"").append(esc(ev.date))
             .append("\",\"r\":").append(ev.rub).append(",\"nt\":\"").append(esc(ev.note)).append("\"}");
            if (i + 1 < svcHistory.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ],\n  \"tires\": [\n");
        for (int i = 0; i < tires.size(); i++) {
            TireSet t = tires.get(i);
            o.append("    {\"id\":").append(t.id).append(",\"nm\":\"").append(esc(t.name)).append("\",\"sz\":\"").append(esc(t.size))
             .append("\",\"se\":").append(t.season).append(",\"st\":\"").append(esc(t.storage)).append("\",\"y\":").append(t.year)
             .append(",\"td\":").append(String.format(java.util.Locale.US, "%.1f", t.tread)).append(",\"tdd\":\"").append(esc(t.treadDate))
             .append("\",\"km\":").append(t.km).append(",\"on\":").append(t.mountedAt).append(",\"md\":\"").append(esc(t.mountDate)).append("\"}");
            if (i + 1 < tires.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ],\n  \"shop\": [\n");
        for (int i = 0; i < shop.size(); i++) {
            ShopItem it = shop.get(i);
            o.append("    {\"nm\":\"").append(esc(it.name)).append("\",\"cd\":\"").append(esc(it.code)).append("\",\"br\":\"").append(esc(it.brand))
             .append("\",\"q\":").append(it.qty).append(",\"p\":").append(it.price).append(",\"dn\":").append(it.done ? 1 : 0)
             .append(",\"k\":\"").append(esc(it.svc)).append("\"}");
            if (i + 1 < shop.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ],\n  \"dates\": [\n");
        for (int i = 0; i < dates.size(); i++) {
            DateRem r = dates.get(i);
            o.append("    {\"id\":").append(r.id).append(",\"t\":\"").append(esc(r.title)).append("\",\"d\":\"").append(esc(r.date))
             .append("\",\"r\":").append(r.repeatMonths).append(",\"nt\":\"").append(esc(r.note)).append("\"}");
            if (i + 1 < dates.size()) o.append(',');
            o.append('\n');
        }
        o.append("  ]\n}\n");
        return o.toString();
    }

    // ------------------------------------------------------------------ регламент ТО

    public int grmInterval() { return engineType == Kb.ENG_16_109 ? 60000 : 85000; }

    public static final String[] SVC_KEYS = { "oil", "atf", "plugs", "coolant", "grm" };

    public static final class Svc {
        public int idx;               // позиция в svcItems(): 0–4 встроенные, дальше свои
        public String key, name, shortName;
        public int lastKm, intervalKm, months;
        public String lastDate = "";
        public long cost;
        public CustomSvc custom;      // null для встроенных
    }

    public List<Svc> svcItems() {
        if (cacheOn) { if (cSvc == null) cSvc = svcItems0(); return cSvc; }
        return svcItems0();
    }

    private List<Svc> svcItems0() {
        List<Svc> r = new ArrayList<>();
        boolean at = gearboxType == Kb.GBX_AT6;
        r.add(svc(0, "Масло ДВС 5W-30 dexos2 + фильтр", "масла ДВС", lastOilKm, 7500, 4500));
        r.add(svc(1, at ? "Частичная замена ATF Dexron VI (6T40)" : "Масло МКПП 75W-90", at ? "масла АКПП" : "масла МКПП",
                lastAtfKm, 30000, at ? 6500 : 2500));
        r.add(svc(2, "Свечи зажигания", "свечей зажигания", lastPlugsKm, 30000, engineType == Kb.ENG_16_109 ? 1800 : 2600));
        r.add(svc(3, "Прокладки теплообменника + антифриз", "теплообменника и антифриза", lastCoolantKm, 60000, 6500));
        r.add(svc(4, "Комплект ремня ГРМ и роликов", "ремня ГРМ", lastGrmKm, grmInterval(), engineType == Kb.ENG_16_109 ? 12000 : 17000));
        r.get(0).months = 12;   // масло — 7 500 км или раз в год
        for (Svc s : r) { s.key = SVC_KEYS[s.idx]; s.lastDate = lastEventDate(s.key); }
        for (int i = 0; i < customSvc.size(); i++) {
            CustomSvc c = customSvc.get(i);
            Svc s = svc(5 + i, c.name, lowerFirst(c.name), c.lastKm, c.intervalKm, c.cost);
            s.key = "c" + c.id; s.months = c.months; s.lastDate = c.lastDate; s.custom = c;
            r.add(s);
        }
        return r;
    }

    private static Svc svc(int idx, String name, String shortName, int last, int iv, long cost) {
        Svc s = new Svc();
        s.idx = idx; s.name = name; s.shortName = shortName; s.lastKm = last; s.intervalKm = iv; s.cost = cost;
        return s;
    }

    public void setSvcLast(int idx, int km) {
        if (idx >= 5) {
            if (idx - 5 < customSvc.size()) customSvc.get(idx - 5).lastKm = km;
            if (km > realOdometerKm) realOdometerKm = km;
            return;
        }
        switch (idx) {
            case 0: lastOilKm = km; break;
            case 1: lastAtfKm = km; break;
            case 2: lastPlugsKm = km; break;
            case 3: lastCoolantKm = km; break;
            default: lastGrmKm = km; break;
        }
        if (km > realOdometerKm) realOdometerKm = km;
    }

    private String lastEventDate(String key) {
        String best = ""; long bestDay = Long.MIN_VALUE;
        for (SvcEvent e : svcHistory) {
            if (!e.key.equals(key)) continue;
            int[] p = Fmt.parseDmy(e.date);
            if (p == null) continue;
            long d = Fmt.daysFromCivil(p[2], p[1], p[0]);
            if (d > bestDay) { bestDay = d; best = e.date; }
        }
        return best;
    }

    /** История замен пункта, новые сверху. */
    public List<SvcEvent> eventsFor(String key) {
        List<SvcEvent> r = new ArrayList<>();
        for (SvcEvent e : svcHistory) if (e.key.equals(key)) r.add(e);
        r.sort((x, y) -> {
            if (x.km != y.km) return Integer.compare(y.km, x.km);
            return Long.compare(dayOf(y.date), dayOf(x.date));
        });
        return r;
    }

    /** «Тормозная жидкость DOT 4» → «тормозная жидкость DOT 4» (аббревиатуры не трогаем). */
    static String lowerFirst(String s) {
        if (s.length() < 2 || Character.isUpperCase(s.charAt(1))) return s;
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    static long dayOf(String dmy) {
        int[] p = Fmt.parseDmy(dmy);
        return p == null ? 0 : Fmt.daysFromCivil(p[2], p[1], p[0]);
    }

    /** Отметить замену: запись в историю + «последняя замена». Старая отметка без истории сохраняется в истории. */
    public SvcEvent markSvcDone(int idx, int km, String date, int rub, String note) {
        Svc s = svcItems().get(idx);
        if (s.lastKm > 0 && eventsFor(s.key).isEmpty() && s.lastKm != km) {
            SvcEvent seed = new SvcEvent();
            seed.key = s.key; seed.km = s.lastKm; seed.date = s.custom != null ? s.custom.lastDate : "";
            svcHistory.add(seed);
        }
        SvcEvent ev = new SvcEvent();
        ev.key = s.key; ev.km = Math.max(0, km); ev.date = date == null ? "" : date; ev.rub = Math.max(0, rub); ev.note = note == null ? "" : note;
        svcHistory.add(ev);
        recalcSvcLast(idx);
        if (km > realOdometerKm) realOdometerKm = km;
        return ev;
    }

    public void deleteSvcEvent(int idx, SvcEvent ev) {
        svcHistory.remove(ev);
        Svc s = svcItems().get(idx);
        if (eventsFor(s.key).isEmpty()) {
            if (s.lastKm == ev.km) setSvcLast(idx, 0);
            if (s.custom != null && s.custom.lastDate.equals(ev.date)) s.custom.lastDate = "";
        } else recalcSvcLast(idx);
    }

    /** Последняя замена = наибольший пробег (и самая поздняя дата) в истории. */
    public void recalcSvcLast(int idx) {
        Svc s = svcItems().get(idx);
        int maxKm = 0;
        for (SvcEvent e : eventsFor(s.key)) maxKm = Math.max(maxKm, e.km);
        int odo = realOdometerKm;
        setSvcLast(idx, maxKm);
        realOdometerKm = Math.max(odo, maxKm);
        if (s.custom != null) s.custom.lastDate = lastEventDate(s.key);
    }

    /** Дней до замены по сроку; Integer.MIN_VALUE — срок не задан или нет даты. */
    public int svcDaysLeft(Svc s, Calendar today) {
        if (s.months <= 0) return Integer.MIN_VALUE;
        int[] p = Fmt.parseDmy(s.lastDate);
        if (p == null) return Integer.MIN_VALUE;
        Calendar due = Calendar.getInstance();
        due.clear();
        due.set(p[2], p[1] - 1, p[0]);
        due.add(Calendar.MONTH, s.months);
        return (int) (Fmt.dayNum(due) - Fmt.dayNum(today));
    }

    public static String intervalText(Svc s) {
        String km = s.intervalKm > 0 ? Fmt.km(s.intervalKm) : "";
        String mo = s.months <= 0 ? "" : (s.months % 12 == 0 ? (s.months / 12 == 1 ? "раз в год" : "раз в " + s.months / 12 + " " + Fmt.plural(s.months / 12, "год", "года", "лет"))
                : "раз в " + s.months + " " + Fmt.plural(s.months, "месяц", "месяца", "месяцев"));
        if (!km.isEmpty() && !mo.isEmpty()) return km + " или " + mo;
        return km.isEmpty() ? (mo.isEmpty() ? "без интервала" : mo) : km;
    }

    public CustomSvc addCustomSvc(String name, int km, int months, long cost) {
        CustomSvc c = new CustomSvc();
        int id = 1;
        for (CustomSvc x : customSvc) id = Math.max(id, x.id + 1);
        c.id = id; c.name = name; c.intervalKm = km; c.months = months; c.cost = cost;
        customSvc.add(c);
        return c;
    }

    public void removeCustomSvc(CustomSvc c) {
        customSvc.remove(c);
        String key = "c" + c.id;
        svcHistory.removeIf(e -> e.key.equals(key));
    }

    /** Средний пробег в день по записям журнала за последний год (0 — мало данных). */
    public double kmPerDay(Calendar today) {
        long now = Fmt.dayNum(today);
        long d0 = Long.MAX_VALUE, d1 = Long.MIN_VALUE; int k0 = 0, k1 = 0;
        for (Expense e : expenses) {
            if (e.odometerKm <= 0) continue;
            long d = dayOf(e.date);
            if (d == 0 || d > now || now - d > 400) continue;
            if (d < d0 || (d == d0 && e.odometerKm < k0)) { d0 = d; k0 = e.odometerKm; }
            if (d > d1 || (d == d1 && e.odometerKm > k1)) { d1 = d; k1 = e.odometerKm; }
        }
        if (d0 == Long.MAX_VALUE || d1 - d0 < 20 || k1 <= k0) return 0;
        double v = (k1 - k0) / (double) (d1 - d0);
        return v > 0.5 && v < 1500 ? v : 0;
    }

    /** Перенести из старой книжки то, что ПК-версия не хранит (если в загруженном файле этого нет). */
    public void keepAndroidOnly(OwnerBook old) {
        if (!fileHadCustomSvc) { customSvc.clear(); customSvc.addAll(old.customSvc); }
        if (!fileHadHistory) { svcHistory.clear(); svcHistory.addAll(old.svcHistory); }
        if (!fileHadTires) { tires.clear(); tires.addAll(old.tires); }
        if (!fileHadShop) { shop.clear(); shop.addAll(old.shop); }
        if (!fileHadDates) { dates.clear(); dates.addAll(old.dates); }
        if (!fileHadFullFlags) {
            for (Expense e : expenses) {
                if (e.category != 0) continue;
                for (Expense o : old.expenses)
                    if (!o.full && o.category == 0 && o.amountRub == e.amountRub && o.odometerKm == e.odometerKm && o.date.equals(e.date)) { e.full = false; break; }
            }
        }
    }

    /** Остаток до замены, км (отрицательный — перекат). Integer.MIN_VALUE — нет отметки, пробега или интервала. */
    public int svcRemaining(Svc s) {
        if (s.lastKm <= 0 || realOdometerKm <= 0 || s.intervalKm <= 0) return Integer.MIN_VALUE;
        return s.intervalKm - Math.max(0, realOdometerKm - s.lastKm);
    }

    // ------------------------------------------------------------------ напоминания

    public static final class Reminder {
        public String key;       // для уведомлений: не повторять одно и то же слишком часто
        public int severity;     // 0 скоро, 1 пора, 2 срочно
        public String title, text;
        public int svcIdx = -1;  // для кнопки «Заменено»
        Reminder(String key, int sev, String title, String text) { this.key = key; this.severity = sev; this.title = title; this.text = text; }
    }

    public List<Reminder> reminders(Calendar today) {
        if (cacheOn) {
            long d = Fmt.dayNum(today);
            if (cRem == null || cRemDay != d) { cRem = reminders0(today); cRemDay = d; }
            return cRem;
        }
        return reminders0(today);
    }

    private List<Reminder> reminders0(Calendar today) {
        List<Reminder> r = new ArrayList<>();
        int od = Fmt.daysUntil(osagoDate, today);
        if (od != Integer.MIN_VALUE && od <= 30) {
            if (od < 0) r.add(new Reminder("osago", 2, "ОСАГО просрочено", "Полис закончился " + Fmt.days(-od) + " назад. Ездить без полиса нельзя — оформите новый."));
            else if (od == 0) r.add(new Reminder("osago", 2, "ОСАГО заканчивается сегодня", "Продлите полис сегодня, чтобы не ездить без страховки."));
            else r.add(new Reminder("osago", od <= 14 ? 2 : 0, "ОСАГО: осталось " + Fmt.days(od),
                    "Полис действует до " + Fmt.humanDate(osagoDate, today) + ". Продлить можно онлайн заранее."));
        }
        for (Svc s : svcItems()) {
            int rem = svcRemaining(s);
            int days = svcDaysLeft(s, today);
            if (days != Integer.MIN_VALUE && days <= 30 && (rem == Integer.MIN_VALUE || rem > 600)) {
                Reminder x;
                if (days <= 0) x = new Reminder("svc" + s.key, 2, "Пора по сроку: замена " + s.shortName,
                        "Срок вышел: интервал " + intervalText(s) + ", прошлая замена " + s.lastDate + ".");
                else x = new Reminder("svc" + s.key, days <= 14 ? 2 : 0, "Скоро по сроку: замена " + s.shortName,
                        "Осталось " + Fmt.days(days) + " — интервал " + intervalText(s) + ".");
                x.svcIdx = s.idx;
                r.add(x);
                continue;
            }
            if (rem == Integer.MIN_VALUE) continue;
            Reminder x;
            if (rem <= 0) x = new Reminder("svc" + s.key, 2, "Пора: замена " + s.shortName, "Перекат " + Fmt.km(-rem) + " — интервал " + Fmt.km(s.intervalKm) + ".");
            else if (rem <= 600) x = new Reminder("svc" + s.key, 2, "Скоро: замена " + s.shortName, "Осталось " + Fmt.km(rem) + ". Запишитесь на сервис или купите расходники.");
            else if (rem <= 1500) x = new Reminder("svc" + s.key, 0, "Скоро: замена " + s.shortName, "Осталось " + Fmt.km(rem) + ".");
            else continue;
            x.svcIdx = s.idx;
            r.add(x);
        }
        r.sort((a, b) -> b.severity - a.severity);
        return r;
    }

    // ------------------------------------------------------------------ сезонные отметки «Сделано»

    public static String seasonTag(Calendar today) {
        int m = today.get(Calendar.MONTH) + 1;
        return today.get(Calendar.YEAR) + (m <= 6 ? "S" : "A");
    }

    public boolean isSeasonTipDone(String key, Calendar today) {
        return seasonDone.contains(key + "@" + seasonTag(today) + ";");
    }

    public void markSeasonTipDone(String key, Calendar today) {
        if (isSeasonTipDone(key, today)) return;
        String tag = "@" + seasonTag(today) + ";";
        StringBuilder kept = new StringBuilder();
        for (String item : seasonDone.split(";")) {
            if (item.isEmpty()) continue;
            if ((item + ";").contains(tag)) kept.append(item).append(';');
        }
        seasonDone = kept + key + tag;
    }

    // ------------------------------------------------------------------ расход топлива

    public static final class FuelStats {
        public int fills, usable, distKm;
        public double totalLiters, avgL100, lastL100, avgRubPerL, lastRubPerL, rubPerKm;
        public long fuelRub;
        public boolean pendingPartial;   // после последнего полного бака были неполные заправки
    }

    public FuelStats computeFuelStats() {
        if (cacheOn) { if (cFuel == null) cFuel = computeFuelStats0(); return cFuel; }
        return computeFuelStats0();
    }

    private FuelStats computeFuelStats0() {
        FuelStats fs = new FuelStats();
        List<Expense> fills = new ArrayList<>();
        double litersPriced = 0; long rubPriced = 0;
        for (Expense e : expenses) {
            if (e.category != 0) continue;
            fs.fuelRub += e.amountRub;
            if (e.liters <= 0) continue;
            fs.fills++;
            fs.totalLiters += e.liters;
            if (e.odometerKm > 0) fills.add(e);
            if (e.amountRub > 0) { litersPriced += e.liters; rubPriced += e.amountRub; fs.lastRubPerL = e.amountRub / e.liters; }
        }
        if (litersPriced > 0) fs.avgRubPerL = rubPriced / litersPriced;
        fills.sort((a, b) -> Integer.compare(a.odometerKm, b.odometerKm));   // устойчивая сортировка
        fs.usable = fills.size();
        double[] ex = extraLiters(fills);
        // «от полного бака до полного»: неполные заправки между ними складываются в следующий полный бак
        int firstFull = -1, prevFull = -1, distAll = 0;
        double litAll = 0, pend = 0;
        for (int i = 0; i < fills.size(); i++) {
            Expense e = fills.get(i);
            if (firstFull < 0) { if (e.full) { firstFull = i; prevFull = i; } continue; }
            pend += e.liters + ex[i];
            if (!e.full) continue;
            int dist = e.odometerKm - fills.get(prevFull).odometerKm;
            litAll += pend; distAll = e.odometerKm - fills.get(firstFull).odometerKm;
            fs.lastL100 = dist >= 30 ? pend * 100.0 / dist : 0;
            pend = 0;
            prevFull = i;
        }
        fs.pendingPartial = pend > 0;
        if (distAll >= 50) { fs.distKm = distAll; fs.avgL100 = litAll * 100.0 / distAll; }
        if (fs.avgL100 < 2.0 || fs.avgL100 > 40.0) fs.avgL100 = 0;
        if (fs.lastL100 < 2.0 || fs.lastL100 > 40.0) fs.lastL100 = 0;
        if (fs.avgL100 > 0 && fs.avgRubPerL > 0) fs.rubPerKm = fs.avgL100 / 100.0 * fs.avgRubPerL;
        return fs;
    }

    /** Траты за последние n месяцев, [0] — самый старый. Возвращает {fuel[], other[], month[], year[]}. */
    public long[][] monthlyTotals(int n, Calendar today) {
        long[] fuel = new long[n], other = new long[n], months = new long[n], years = new long[n];
        int cur = today.get(Calendar.YEAR) * 12 + today.get(Calendar.MONTH);
        for (int k = 0; k < n; k++) { int idx = cur - (n - 1 - k); years[k] = idx / 12; months[k] = idx % 12 + 1; }
        for (Expense e : expenses) {
            int[] p = Fmt.parseDmy(e.date);
            if (p == null) continue;
            int k = (p[2] * 12 + p[1] - 1) - (cur - (n - 1));
            if (k < 0 || k >= n) continue;
            if (e.category == 0) fuel[k] += e.amountRub; else other[k] += e.amountRub;
        }
        return new long[][] { fuel, other, months, years };
    }

    public long yearTotal(int year, int category) {
        long t = 0;
        for (Expense e : expenses) {
            int[] p = Fmt.parseDmy(e.date);
            if (p == null || p[2] != year) continue;
            if (category >= 0 && e.category != category) continue;
            t += e.amountRub;
        }
        return t;
    }

    public long monthTotal(int year, int month) {
        long t = 0;
        for (Expense e : expenses) {
            int[] p = Fmt.parseDmy(e.date);
            if (p != null && p[2] == year && p[1] == month) t += e.amountRub;
        }
        return t;
    }

    public int firstExpenseYear(int fallback) {
        int y = fallback;
        for (Expense e : expenses) { int[] p = Fmt.parseDmy(e.date); if (p != null) y = Math.min(y, p[2]); }
        return y;
    }

    // ------------------------------------------------------------------ итоги года и прогноз

    public static final class YearSummary {
        public int year, records, fills, kmDriven, bestMonth = -1;
        public long total, prevTotal;
        public long[] byCat = new long[4], monthly = new long[12], monthlyFuel = new long[12];
        public double liters, rubPerKm;
        public int fcYear, fcKm;
        public boolean fcKmFromLog, fcL100FromLog, fcOsagoFromLog, fcServiceUnknown;
        public double fcL100, fcPrice;
        public long fcFuel, fcService, fcOsago, fcOther, fcTotal;
        public String fcServiceList = "";
    }

    private static boolean isOsago(Expense e) {
        return e.note != null && Kb.norm(e.note).contains("осаго") && e.amountRub > 0;
    }

    public YearSummary computeYearSummary(int year, Calendar today) {
        YearSummary ys = new YearSummary();
        ys.year = year; ys.fcYear = year + 1;
        int maxIn = 0, minIn = 0, startOdo = 0;
        for (Expense e : expenses) {
            int[] p = Fmt.parseDmy(e.date);
            if (p == null) continue;
            int m = p[1], y = p[2];
            if (y == year - 1) ys.prevTotal += e.amountRub;
            if (y < year && e.odometerKm > 0) startOdo = Math.max(startOdo, e.odometerKm);
            if (y != year) continue;
            ys.records++;
            ys.total += e.amountRub;
            ys.byCat[clamp(e.category, 0, 3)] += e.amountRub;
            ys.monthly[m - 1] += e.amountRub;
            if (e.category == 0) {
                ys.monthlyFuel[m - 1] += e.amountRub;
                if (e.liters > 0) { ys.fills++; ys.liters += e.liters; }
            }
            if (e.odometerKm > 0) {
                maxIn = Math.max(maxIn, e.odometerKm);
                minIn = (minIn == 0) ? e.odometerKm : Math.min(minIn, e.odometerKm);
            }
        }
        int curYear = today.get(Calendar.YEAR), curMonth = today.get(Calendar.MONTH) + 1;
        if (year == curYear && realOdometerKm > maxIn && (maxIn > 0 || startOdo > 0)) maxIn = realOdometerKm;
        int base = startOdo > 0 ? startOdo : minIn;
        if (maxIn > 0 && base > 0 && maxIn > base && maxIn - base < 200000) ys.kmDriven = maxIn - base;
        if (ys.kmDriven >= 100) ys.rubPerKm = (double) ys.total / ys.kmDriven;
        long best = 0;
        for (int k = 0; k < 12; k++) if (ys.monthly[k] > best) { best = ys.monthly[k]; ys.bestMonth = k; }

        // прогноз пробега по журналу (первая и последняя запись с пробегом)
        long dFirst = 0, dLast = 0; int oFirst = 0, oLast = 0;
        for (Expense e : expenses) {
            int[] p = Fmt.parseDmy(e.date);
            if (e.odometerKm <= 0 || p == null) continue;
            long dn = Fmt.daysFromCivil(p[2], p[1], p[0]);
            if (oFirst == 0 || dn < dFirst) { dFirst = dn; oFirst = e.odometerKm; }
            if (oLast == 0 || dn >= dLast) { dLast = dn; oLast = e.odometerKm; }
        }
        ys.fcKm = 15000;
        if (oLast > oFirst && dLast - dFirst >= 45) {
            double perYear = (double) (oLast - oFirst) / (double) (dLast - dFirst) * 365.0;
            if (perYear >= 1000 && perYear <= 120000) { ys.fcKm = (int) (Math.round(perYear / 500.0) * 500); ys.fcKmFromLog = true; }
        }
        FuelStats fs = computeFuelStats();
        ys.fcL100FromLog = fs.avgL100 > 0;
        ys.fcL100 = ys.fcL100FromLog ? fs.avgL100 : calcFuelL100;
        ys.fcPrice = fs.lastRubPerL > 0 ? fs.lastRubPerL : calcRubPerL;
        ys.fcFuel = Math.round(ys.fcKm * ys.fcL100 / 100.0 * ys.fcPrice * 1.07);   // +7 % на рост цен

        int odo = realOdometerKm;
        for (Expense e : expenses) odo = Math.max(odo, e.odometerKm);
        String[] names = { "масло", gearboxType == Kb.GBX_AT6 ? "ATF" : "масло МКПП", "свечи", "теплообменник и антифриз", "ГРМ" };
        StringBuilder list = new StringBuilder();
        List<Svc> items = svcItems();
        for (int k = 0; k < 5; k++) {
            Svc s = items.get(k);
            int n = 0;
            if (s.lastKm > 0 && odo > 0) {
                for (long t = (long) s.lastKm + s.intervalKm; t <= (long) odo + ys.fcKm && n < 20; t += s.intervalKm) n++;
            } else if (k == 0) {
                n = Math.max(1, (int) Math.round(ys.fcKm / 7500.0));
                ys.fcServiceUnknown = true;
            } else {
                ys.fcServiceUnknown = true;
            }
            if (n <= 0) continue;
            ys.fcService += s.cost * n;
            if (list.length() > 0) list.append(", ");
            list.append(names[k]);
            if (n > 1) list.append(" ×").append(n);
        }
        for (int k = 5; k < items.size(); k++) {
            Svc s = items.get(k);
            int n = 0;
            if (s.intervalKm > 0 && s.lastKm > 0 && odo > 0)
                for (long t = (long) s.lastKm + s.intervalKm; t <= (long) odo + ys.fcKm && n < 20; t += s.intervalKm) n++;
            if (n == 0 && s.months > 0) n = Math.max(1, 12 / s.months);
            if (n <= 0 || s.cost <= 0) continue;
            ys.fcService += s.cost * n;
            if (list.length() > 0) list.append(", ");
            list.append(s.shortName);
            if (n > 1) list.append(" ×").append(n);
        }
        ys.fcServiceList = list.toString();

        ys.fcOsago = 9000;
        for (Expense e : expenses) if (isOsago(e)) { ys.fcOsago = e.amountRub; ys.fcOsagoFromLog = true; }

        long oCur = ys.byCat[2] + ys.byCat[3];
        long oPrev = yearTotal(year - 1, 2) + yearTotal(year - 1, 3);
        if (ys.fcOsagoFromLog) {
            for (Expense e : expenses) {
                int[] p = Fmt.parseDmy(e.date);
                if (p == null || e.category < 2 || !isOsago(e)) continue;
                if (p[2] == year) oCur -= e.amountRub;
                else if (p[2] == year - 1) oPrev -= e.amountRub;
            }
        }
        oCur = Math.max(0, oCur); oPrev = Math.max(0, oPrev);
        if (year == curYear && curMonth < 12 && oCur > 0) {
            int doy = (int) (Fmt.dayNum(today) - Fmt.daysFromCivil(curYear, 1, 1)) + 1;
            if (doy >= 60) oCur = oCur * 365 / doy;
        }
        ys.fcOther = (oPrev > 0 && oCur > 0) ? (oCur + oPrev) / 2 : Math.max(oCur, oPrev);
        ys.fcTotal = ys.fcFuel + ys.fcService + ys.fcOsago + ys.fcOther;
        return ys;
    }

    // ------------------------------------------------------------------ калькулятор поездки

    public double tripL100() {
        FuelStats fs = computeFuelStats();
        return (calcUseReal && fs.avgL100 > 0) ? fs.avgL100 : calcFuelL100;
    }

    public double tripPrice() {
        FuelStats fs = computeFuelStats();
        return (calcUseReal && fs.lastRubPerL > 0) ? fs.lastRubPerL : calcRubPerL;
    }

    // ------------------------------------------------------------------ текстовый отчёт

    // ------------------------------------------------------------------ v3.0: шины, графики, даты

    public TireSet mountedTire() {
        for (TireSet t : tires) if (t.mountedAt > 0) return t;
        return null;
    }

    /** Пробег комплекта с учётом того, что он сейчас стоит на машине. */
    public int tireKm(TireSet t) {
        int run = t.mountedAt > 0 && realOdometerKm > t.mountedAt ? realOdometerKm - t.mountedAt : 0;
        return t.km + run;
    }

    /** Переобуться: снять текущий комплект (пробег запоминается) и поставить другой. */
    public void swapTires(TireSet to, int odo, String date) {
        TireSet cur = mountedTire();
        if (cur != null) {
            if (odo > cur.mountedAt) cur.km += odo - cur.mountedAt;
            cur.mountedAt = 0;
        }
        if (to != null) { to.mountedAt = Math.max(1, odo); to.mountDate = date; }
    }

    public int nextId(int kind) {
        int m = 0;
        if (kind == 0) for (TireSet t : tires) m = Math.max(m, t.id);
        else for (DateRem r : dates) m = Math.max(m, r.id);
        return m + 1;
    }

    /** Минимум протектора по закону: лето 1,6 мм, зима 4 мм. */
    public static double tireMin(TireSet t) { return t.season == 1 || t.season == 2 ? 4.0 : 1.6; }

    public static final class Point {
        public String date;
        public int odo;
        public double v;
        Point(String d, int o, double v) { date = d; odo = o; this.v = v; }
    }

    /** Заправки без пробега (быстрый ввод «без пробега»): их литры добавляются к ближайшей следующей по дате
     *  заправке с пробегом. Так полный бак без пробега работает как неполный и расход не врёт. fills — по пробегу. */
    private double[] extraLiters(List<Expense> fills) {
        double[] ex = new double[fills.size()];
        if (fills.isEmpty()) return ex;
        long[] fd = new long[fills.size()];
        for (int i = 0; i < fills.size(); i++) fd[i] = dayOrMin(fills.get(i).date);
        for (Expense e : expenses) {
            if (e.category != 0 || e.liters <= 0 || e.odometerKm > 0) continue;
            long d = dayOrMin(e.date);
            if (d == Long.MIN_VALUE) continue;
            for (int i = 0; i < fills.size(); i++) if (fd[i] != Long.MIN_VALUE && fd[i] >= d) { ex[i] += e.liters; break; }
        }
        return ex;
    }

    private static long dayOrMin(String dmy) {
        int[] p = Fmt.parseDmy(dmy);
        return p == null ? Long.MIN_VALUE : Fmt.daysFromCivil(p[2], p[1], p[0]);
    }

    /** Расход по каждому полному баку (неполные складываются в следующий полный), по возрастанию пробега. */
    public List<Point> fuelSeries() {
        List<Expense> fills = new ArrayList<>();
        for (Expense e : expenses) if (e.category == 0 && e.liters > 0 && e.odometerKm > 0) fills.add(e);
        fills.sort((a, b) -> Integer.compare(a.odometerKm, b.odometerKm));
        List<Point> r = new ArrayList<>();
        double[] ex = extraLiters(fills);
        int prevFull = -1;
        double pend = 0;
        for (int i = 0; i < fills.size(); i++) {
            Expense e = fills.get(i);
            if (prevFull < 0) { if (e.full) prevFull = i; continue; }
            pend += e.liters + ex[i];
            if (!e.full) continue;
            int dist = e.odometerKm - fills.get(prevFull).odometerKm;
            double l = dist >= 30 ? pend * 100.0 / dist : 0;
            if (l >= 2 && l <= 40) r.add(new Point(e.date, e.odometerKm, l));
            pend = 0;
            prevFull = i;
        }
        return r;
    }

    /** Цена литра по заправкам за последние 12 месяцев, по дате. */
    public List<Point> priceSeries(Calendar today) {
        long from = Fmt.dayNum(today) - 366;
        List<Point> r = new ArrayList<>();
        for (Expense e : expenses) {
            if (e.category != 0 || e.liters <= 0 || e.amountRub <= 0) continue;
            int[] p = Fmt.parseDmy(e.date);
            if (p == null || Fmt.daysFromCivil(p[2], p[1], p[0]) < from) continue;
            double v = e.amountRub / e.liters;
            if (v > 10 && v < 300) r.add(new Point(e.date, e.odometerKm, v));
        }
        r.sort((a, b) -> {
            int[] x = Fmt.parseDmy(a.date), y = Fmt.parseDmy(b.date);
            return Long.compare(Fmt.daysFromCivil(x[2], x[1], x[0]), Fmt.daysFromCivil(y[2], y[1], y[0]));
        });
        return r;
    }

    /** Пробег за каждый из последних n месяцев по записям журнала (0 — нечем посчитать). [0] — самый старый. */
    public int[] monthlyKm(int n, Calendar today) {
        int y = today.get(Calendar.YEAR), m = today.get(Calendar.MONTH) + 1;
        int[] maxOdo = new int[n + 1];
        int[][] ym = new int[n + 1][2];
        for (int i = n; i >= 0; i--) { ym[i][0] = y; ym[i][1] = m; if (--m == 0) { m = 12; y--; } }
        for (Expense e : expenses) {
            if (e.odometerKm <= 0) continue;
            int[] p = Fmt.parseDmy(e.date);
            if (p == null) continue;
            for (int i = 0; i <= n; i++) if (ym[i][0] == p[2] && ym[i][1] == p[1]) maxOdo[i] = Math.max(maxOdo[i], e.odometerKm);
        }
        for (SvcEvent ev : svcHistory) {
            if (ev.km <= 0) continue;
            int[] p = Fmt.parseDmy(ev.date);
            if (p == null) continue;
            for (int i = 0; i <= n; i++) if (ym[i][0] == p[2] && ym[i][1] == p[1]) maxOdo[i] = Math.max(maxOdo[i], ev.km);
        }
        if (realOdometerKm > 0) maxOdo[n] = Math.max(maxOdo[n], realOdometerKm);
        int[] r = new int[n];
        for (int i = 1; i <= n; i++) {
            int prev = 0;
            for (int k = i - 1; k >= 0; k--) if (maxOdo[k] > 0) { prev = maxOdo[k]; break; }
            r[i - 1] = maxOdo[i] > 0 && prev > 0 && maxOdo[i] > prev ? maxOdo[i] - prev : 0;
        }
        return r;
    }

    /** Следующая дата для повторяющегося напоминания. */
    public static String addMonths(String dmy, int months) {
        int[] p = Fmt.parseDmy(dmy);
        if (p == null) return dmy;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(p[2], p[1] - 1, p[0]);
        c.add(Calendar.MONTH, months);
        return Fmt.dmy(c);
    }

    public String reportText(Calendar today) {
        StringBuilder t = new StringBuilder();
        t.append("СЕРВИСНАЯ КНИЖКА И БОРТЖУРНАЛ CHEVROLET CRUZE (J300)\n");
        t.append("Дата выгрузки: ").append(Fmt.dmy(today)).append('\n');
        if (!ownerName.isEmpty()) t.append("Владелец: ").append(ownerName).append('\n');
        if (!plateNumber.isEmpty()) t.append("Госномер: ").append(plateNumber).append('\n');
        if (!vinNumber.isEmpty()) t.append("VIN: ").append(vinNumber).append('\n');
        t.append("Двигатель: ").append(Kb.ENGINE_FULL[engineType]).append('\n');
        t.append("Коробка: ").append(Kb.GEARBOX_FULL[gearboxType]).append('\n');
        t.append("Пробег: ").append(Fmt.km(realOdometerKm)).append('\n');
        if (!osagoDate.isEmpty()) t.append("ОСАГО до: ").append(osagoDate).append('\n');

        t.append("\n— ПОСЛЕДНЕЕ ОБСЛУЖИВАНИЕ —\n");
        for (Svc s : svcItems()) {
            t.append("• ").append(s.name).append(" (").append(intervalText(s)).append("): ");
            String last = s.lastKm > 0 ? "на " + Fmt.km(s.lastKm) : "";
            if (!s.lastDate.isEmpty()) last += (last.isEmpty() ? "" : ", ") + s.lastDate;
            t.append(last.isEmpty() ? "нет отметки" : last).append('\n');
        }

        t.append("\n— ИСТОРИЯ РАСХОДОВ —\n");
        long total = 0;
        for (int i = 0; i < expenses.size(); i++) {
            Expense e = expenses.get(i);
            total += e.amountRub;
            t.append(i + 1).append(") ").append(e.date).append(" | ").append(CAT_NAMES[e.category]).append(" | ").append(Fmt.rub(e.amountRub));
            if (e.odometerKm > 0) t.append(" | ").append(Fmt.km(e.odometerKm));
            if (e.liters > 0) t.append(" | ").append(Fmt.d1(e.liters)).append(" л");
            if (!e.note.isEmpty()) t.append(" | ").append(e.note);
            t.append('\n');
        }
        t.append("Всего записей: ").append(expenses.size()).append(", сумма: ").append(Fmt.rub(total)).append('\n');

        FuelStats fs = computeFuelStats();
        t.append("\n— ТОПЛИВО —\n");
        t.append("Заправок с литрами: ").append(fs.fills).append(", залито ").append(Fmt.d1(fs.totalLiters)).append(" л, на топливо ").append(Fmt.rub(fs.fuelRub)).append('\n');
        if (fs.avgL100 > 0) t.append("Реальный расход: ").append(Fmt.d1(fs.avgL100)).append(" л/100 км (по ").append(Fmt.km(fs.distKm)).append(")\n");
        else t.append("Реальный расход: нужно минимум две заправки с литрами и пробегом.\n");
        if (fs.avgRubPerL > 0) t.append("Средняя цена литра: ").append(Fmt.d2(fs.avgRubPerL)).append(" ₽\n");
        if (fs.rubPerKm > 0) t.append("Километр (топливо): ").append(Fmt.d2(fs.rubPerKm)).append(" ₽\n");

        YearSummary ys = computeYearSummary(today.get(Calendar.YEAR), today);
        t.append("\n— ИТОГИ ").append(ys.year).append(" ГОДА —\n");
        t.append("Всего: ").append(Fmt.rub(ys.total)).append(" (записей: ").append(ys.records).append(")\n");
        t.append("Топливо ").append(Fmt.rub(ys.byCat[0])).append(" · ТО ").append(Fmt.rub(ys.byCat[1]))
         .append(" · Запчасти ").append(Fmt.rub(ys.byCat[2])).append(" · Прочее ").append(Fmt.rub(ys.byCat[3])).append('\n');
        if (ys.kmDriven > 0) t.append("Пробег за год: ").append(Fmt.km(ys.kmDriven)).append(", всё вместе ").append(Fmt.d2(ys.rubPerKm)).append(" ₽/км\n");
        if (ys.prevTotal > 0) t.append("Прошлый год: ").append(Fmt.rub(ys.prevTotal)).append('\n');
        t.append("\n— ПРОГНОЗ НА ").append(ys.fcYear).append(" ГОД —\n");
        t.append("Пробег: ").append(Fmt.km(ys.fcKm)).append(ys.fcKmFromLog ? " (по журналу)" : " (оценка)")
         .append(", расход ").append(Fmt.d1(ys.fcL100)).append(" л/100, цена ").append(Fmt.d1(ys.fcPrice)).append(" ₽/л +7 %\n");
        t.append("Топливо: ").append(Fmt.rub(ys.fcFuel)).append('\n');
        t.append("ТО по регламенту: ").append(Fmt.rub(ys.fcService)).append(ys.fcServiceList.isEmpty() ? "" : " (" + ys.fcServiceList + ")").append('\n');
        t.append("ОСАГО: ").append(Fmt.rub(ys.fcOsago)).append(ys.fcOsagoFromLog ? "" : " (оценка)").append('\n');
        t.append("Запчасти и прочее: ").append(Fmt.rub(ys.fcOther)).append('\n');
        t.append("ИТОГО: ≈ ").append(Fmt.rub(ys.fcTotal)).append(" (≈ ").append(Fmt.rub(ys.fcTotal / 12)).append(" в месяц)\n");

        if (!customParts.isEmpty()) {
            t.append("\n— МОИ АРТИКУЛЫ —\n");
            for (CustomPart c : customParts) {
                t.append("• ").append(c.name).append(": ").append(c.oemBrand.isEmpty() ? "" : c.oemBrand + " ").append(c.oemCode);
                if (!c.altCode.isEmpty()) t.append(" / ").append(c.altBrand.isEmpty() ? "" : c.altBrand + " ").append(c.altCode);
                if (!c.note.isEmpty()) t.append(" — ").append(c.note);
                t.append('\n');
            }
        }
        t.append("\nСделано в приложении «Мой Круз» для Android.\n");
        return t.toString();
    }
}
