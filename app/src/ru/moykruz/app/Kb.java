package ru.moykruz.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Справочники Cruze J300: артикулы, коды ошибок, инструкции, города. Данные — assets/kb.json (из ПК-версии). */
public final class Kb {
    public static final int ENG_18_141 = 0, ENG_16_124 = 1, ENG_16_109 = 2;
    public static final int GBX_AT6 = 0, GBX_MT5 = 1;
    public static final String[] ENGINE_SHORT = { "1.8 · 141 л.с.", "1.6 · 124 л.с.", "1.6 · 109 л.с." };
    public static final String[] ENGINE_FULL = { "1.8 Ecotec (141 л.с., F18D4 / Z18XER)", "1.6 Ecotec (124 л.с., F16D4)",
            "1.6 (109 л.с., F16D3)" };
    public static final String[] GEARBOX_SHORT = { "АКПП 6T40", "МКПП 5-ст." };
    public static final String[] GEARBOX_FULL = { "АКПП 6-ст. (6T40 / Dexron VI)", "МКПП 5-ст." };
    public static final String[] PART_CATS = { "Расходники", "Болячки", "Жидкости", "Ходовая", "Мотор", "Свет и колёса", "Мои" };
    public static final int CAT_CUSTOM = 6;
    public static final String[] DIFFICULTY = { "Легко", "Средне", "Посложнее" };

    public static final class Part {
        public int cat, engMask, gbxMask;
        public String name, oemBrand, oem, altBrand, alt, note;
        public boolean verified;
    }

    public static final class Code {
        public boolean obd;
        public int severity;     // 0 инфо, 1 внимание, 2 срочно
        public String code, title, advice;
    }

    public static final class Diy {
        public String title, subtitle, interval, tools, parts, steps, warn;
        public int engMask, minutes, difficulty;
        public boolean reference;
        public String[] stepList() { return steps.split("\n"); }
    }

    public static final class City {
        public String name;
        public double lat, lon;
    }

    public final List<Part> parts = new ArrayList<>();
    public final List<Code> codes = new ArrayList<>();
    public final List<Diy> diy = new ArrayList<>();
    public final List<City> cities = new ArrayList<>();

    public Kb(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        JSONArray a = o.getJSONArray("parts");
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.getJSONObject(i);
            Part p = new Part();
            p.cat = j.getInt("cat"); p.engMask = j.getInt("eng"); p.gbxMask = j.getInt("gbx");
            p.name = j.getString("name"); p.oemBrand = j.getString("oemBrand"); p.oem = j.getString("oem");
            p.altBrand = j.getString("altBrand"); p.alt = j.getString("alt"); p.note = j.getString("note");
            p.verified = j.getBoolean("verified");
            parts.add(p);
        }
        a = o.getJSONArray("codes");
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.getJSONObject(i);
            Code c = new Code();
            c.obd = j.getBoolean("obd"); c.severity = j.getInt("sev"); c.code = j.getString("code");
            c.title = j.getString("title"); c.advice = j.getString("advice");
            codes.add(c);
        }
        a = o.getJSONArray("diy");
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.getJSONObject(i);
            Diy d = new Diy();
            d.title = j.getString("title"); d.subtitle = j.getString("subtitle"); d.engMask = j.getInt("eng");
            d.minutes = j.getInt("minutes"); d.difficulty = j.getInt("difficulty"); d.interval = j.getString("interval");
            d.tools = j.getString("tools"); d.parts = j.getString("parts"); d.steps = j.getString("steps");
            d.warn = j.getString("warn"); d.reference = j.getBoolean("reference");
            diy.add(d);
        }
        a = o.getJSONArray("cities");
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.getJSONObject(i);
            City c = new City();
            c.name = j.getString("name"); c.lat = j.getDouble("lat"); c.lon = j.getDouble("lon");
            cities.add(c);
        }
    }

    public static boolean fits(int engMask, int engine) { return (engMask & (1 << engine)) != 0; }

    public static boolean fitsGbx(int gbxMask, int gearbox) { return (gbxMask & (gearbox == GBX_AT6 ? 1 : 2)) != 0; }

    public List<Part> partsFor(int cat, int engine, int gearbox) {
        List<Part> r = new ArrayList<>();
        for (Part p : parts) if (p.cat == cat && fits(p.engMask, engine) && fitsGbx(p.gbxMask, gearbox)) r.add(p);
        return r;
    }

    public List<Integer> diyFor(int engine) {
        List<Integer> r = new ArrayList<>();
        for (int i = 0; i < diy.size(); i++) if (fits(diy.get(i).engMask, engine)) r.add(i);
        return r;
    }

    /** Нормализация для поиска: регистр, ё→е, без пробелов и дефисов в кодах. */
    public static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.forLanguageTag("ru")).replace('ё', 'е');
    }

    public static String normCode(String s) {
        return norm(s).replace(" ", "").replace("-", "").replace("/", "").replace(".", "");
    }

    /** Поиск кодов: «89» находит «Code 89», «p171» — «P0171» не находит, а «p0171» находит; также по словам описания. */
    public List<Code> searchCodes(String q, int filter /* 0 все, 1 приборка, 2 OBD */) {
        List<Code> r = new ArrayList<>();
        String nq = norm(q).trim();
        String cq = normCode(q);
        for (Code c : codes) {
            if (filter == 1 && c.obd) continue;
            if (filter == 2 && !c.obd) continue;
            if (nq.isEmpty()) { r.add(c); continue; }
            String cc = normCode(c.code);
            String numOnly = cc.startsWith("code") ? cc.substring(4) : cc;
            if (numOnly.equals(cq) || cc.equals(cq)) { r.add(0, c); continue; }
            if (cc.contains(cq) || norm(c.title).contains(nq) || norm(c.advice).contains(nq)) r.add(c);
        }
        return r;
    }
}
