package ru.moykruz.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Прогноз Open-Meteo (без ключей) и сезонные советы для Cruze — та же логика, что в ПК-версии. */
public final class Weather {
    public boolean loaded;
    public double curTemp, minTempNext, maxTempToday;
    public int precipProbToday, precipProbTomorrow, weatherCode, isDay = 1;
    public double precipNow;
    public int numDays;
    public double[] dayMin = new double[7], dayMax = new double[7];
    public int[] dayPrecip = new int[7], dayCode = new int[7];
    public String[] dayDate = new String[7];
    public long fetchedAtMs;   // когда получен прогноз

    public static String url(double lat, double lon) {
        return String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                + "&current=temperature_2m,weather_code,precipitation,is_day"
                + "&daily=weather_code,temperature_2m_min,temperature_2m_max,precipitation_probability_max"
                + "&timezone=auto&forecast_days=7", lat, lon);
    }

    /** Загрузка (вызывать не в главном потоке). */
    public static String download(double lat, double lon) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url(lat, lon)).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "MoyKruz-Android/1.0");
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() < 256 * 1024) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static Weather parse(String js, long fetchedAtMs) {
        try {
            JSONObject o = new JSONObject(js);
            JSONObject cur = o.getJSONObject("current");
            JSONObject d = o.getJSONObject("daily");
            Weather w = new Weather();
            w.curTemp = cur.optDouble("temperature_2m", 0);
            w.weatherCode = cur.optInt("weather_code", 0);
            w.precipNow = cur.optDouble("precipitation", 0);
            w.isDay = cur.optInt("is_day", 1);
            JSONArray mins = d.getJSONArray("temperature_2m_min"), maxs = d.getJSONArray("temperature_2m_max");
            JSONArray pr = d.optJSONArray("precipitation_probability_max"), codes = d.optJSONArray("weather_code"), times = d.optJSONArray("time");
            int n = Math.min(7, Math.min(mins.length(), maxs.length()));
            for (int i = 0; i < n; i++) {
                w.dayMin[i] = mins.optDouble(i, 0);
                w.dayMax[i] = maxs.optDouble(i, 0);
                w.dayPrecip[i] = pr == null ? 0 : pr.optInt(i, 0);
                w.dayCode[i] = codes == null ? 0 : codes.optInt(i, 0);
                w.dayDate[i] = times == null ? "" : times.optString(i, "");
            }
            w.numDays = n;
            if (n == 0) return null;
            w.minTempNext = n > 1 ? Math.min(w.dayMin[0], w.dayMin[1]) : w.dayMin[0];
            w.maxTempToday = w.dayMax[0];
            w.precipProbToday = w.dayPrecip[0];
            w.precipProbTomorrow = n > 1 ? w.dayPrecip[1] : 0;
            w.loaded = true;
            w.fetchedAtMs = fetchedAtMs;
            return w;
        } catch (Exception e) {
            return null;
        }
    }

    public double avgMeanTemp(int n) {
        int cnt = Math.min(numDays, n);
        if (cnt <= 0) return curTemp;
        double s = 0;
        for (int i = 0; i < cnt; i++) s += (dayMin[i] + dayMax[i]) * 0.5;
        return s / cnt;
    }

    public double minTempWeek() {
        double m = dayMin[0];
        for (int i = 1; i < numDays; i++) m = Math.min(m, dayMin[i]);
        return m;
    }

    public double maxTempWeek() {
        double m = dayMax[0];
        for (int i = 1; i < numDays; i++) m = Math.max(m, dayMax[i]);
        return m;
    }

    public static boolean codeIsSnow(int c) { return (c >= 71 && c <= 77) || c == 85 || c == 86; }
    public static boolean codeIsRain(int c) { return (c >= 51 && c <= 67) || (c >= 80 && c <= 82) || c >= 95; }

    /** Описание погоды по коду WMO. */
    public static String codeText(int c) {
        if (c == 0) return "Ясно";
        if (c <= 2) return "Переменная облачность";
        if (c == 3) return "Пасмурно";
        if (c == 45 || c == 48) return "Туман";
        if (c >= 51 && c <= 57) return "Морось";
        if (c >= 61 && c <= 67) return c >= 66 ? "Ледяной дождь" : "Дождь";
        if (c >= 71 && c <= 77) return "Снег";
        if (c >= 80 && c <= 82) return "Ливень";
        if (c == 85 || c == 86) return "Снегопад";
        if (c >= 95) return "Гроза";
        return "—";
    }

    public static String temp(double t) {
        long r = Math.round(t);
        return (r > 0 ? "+" : "") + r + "°";
    }

    public static String tempC(double t) { return temp(t) + "C"; }

    public String adviceText() {
        int maxRain = Math.max(precipProbToday, precipProbTomorrow);
        if (minTempNext <= -15.0)
            return "Мороз " + tempC(curTemp) + " (ночью до " + tempC(minTempNext) + ") — прогрейте АКПП пару минут в D/R на тормозе перед выездом и берегите аккумулятор.";
        if (minTempNext <= -1.0 && curTemp > -0.5)
            return "Сейчас " + tempC(curTemp) + ", но ночью заморозки до " + tempC(minTempNext) + ". Залейте незамерзайку и смажьте уплотнители силиконом, чтобы не примёрз багажник.";
        if (curTemp <= -0.5) {
            if (maxRain >= 50)
                return "На улице " + tempC(curTemp) + ", ожидается снег (" + maxRain + " %) — мойку лучше отложить, щётку держите наготове.";
            return "На улице " + tempC(curTemp) + ", осадки " + maxRain + " % — после мойки обязательно продуйте кнопку багажника и замки.";
        }
        if (maxRain >= 50)
            return "Сейчас " + tempC(curTemp) + ", вероятность дождя " + maxRain + " % — мойку белого Круза лучше отложить.";
        return "Сейчас " + tempC(curTemp) + ", вероятность осадков всего " + maxRain + " % — сухо, можно смело мыть машину.";
    }

    // ------------------------------------------------------------------ сезонные советы

    public static final class Tip {
        public String key, title, text;
        public int severity;   // 0 совет, 1 пора, 2 срочно
        public int kind;       // 0 шины, 1 омывайка, 2 АКБ, 3 кузов, 4 кондиционер, 5 антифриз, 6 жара
        public boolean done;
        Tip(String key, int sev, int kind, String title, String text) { this.key = key; severity = sev; this.kind = kind; this.title = title; this.text = text; }
    }

    public static List<Tip> seasonTips(Weather wx, OwnerBook ob, Calendar today, boolean includeDone) {
        List<Tip> out = new ArrayList<>();
        int m = today.get(Calendar.MONTH) + 1;
        boolean ld = wx != null && wx.loaded && wx.numDays > 0;
        double avg5 = ld ? wx.avgMeanTemp(5) : 0, minW = ld ? wx.minTempWeek() : 0, maxW = ld ? wx.maxTempWeek() : 0;
        if (ld) {
            if ((m >= 9 || m <= 3) && (avg5 < 5.0 || minW <= -3.0)) {
                out.add(new Tip("tires_winter", (avg5 < 2.0 || minW <= -2.0) ? 2 : 1, 0, "Пора ставить зимнюю резину",
                        "Средняя температура на 5 дней " + tempC(avg5) + ", ночью до " + tempC(minW)
                                + ". Летняя резина дубеет уже ниже +5…+7°C. После шиномонтажа: давление 2,2 бар, гайки 140 Н·м."));
            } else if (m >= 3 && m <= 6 && avg5 >= 7.0 && minW > 0.0) {
                out.add(new Tip("tires_summer", 1, 0, "Можно переходить на летнюю резину",
                        "Средняя температура на 5 дней " + tempC(avg5) + ", ночных заморозков в прогнозе нет. "
                                + "Зимние шины на тёплом асфальте быстро изнашиваются и хуже тормозят."));
            }
            if ((m >= 9 || m <= 4) && minW <= 0.0)
                out.add(new Tip("washer", minW <= -5.0 ? 2 : 1, 1, "Залейте зимнюю незамерзайку",
                        "Ночью в прогнозе до " + tempC(minW) + ". Летняя жидкость замёрзнет в бачке и трубках — "
                                + "залейте зимнюю с запасом по температуре и прогоните её через форсунки."));
            if (minW <= -15.0)
                out.add(new Tip("battery", 2, 2, "Мороз: проверьте аккумулятор",
                        "Прогноз до " + tempC(minW) + ". Проверьте заряд АКБ (в покое не ниже 12,5 В) и клеммы. "
                                + "Перед поездкой дайте мотору и АКПП прогреться 1–2 минуты, первые километры — без резких разгонов."));
            if (minW <= -20.0)
                out.add(new Tip("coolant", 1, 5, "Проверьте антифриз на мороз",
                        "Прогноз до " + tempC(minW) + ". Проверьте уровень Dex-Cool и температуру замерзания "
                                + "ареометром или рефрактометром — особенно если доливали воду."));
            if (maxW >= 30.0)
                out.add(new Tip("heat", 1, 6, "Жара: следите за температурой мотора",
                        "До " + tempC(maxW) + " в прогнозе. В пробках следите за стрелкой температуры и вентилятором, "
                                + "проверьте уровень антифриза на холодном моторе."));
        }
        if (m == 10 || m == 11)
            out.add(new Tip("anticorr", 0, 3, "Подготовьте кузов к реагентам",
                    "Мойка с защитным покрытием, обработка порогов и арок, силиконовая смазка на уплотнители дверей. "
                            + "Кнопку багажника обработайте контактным спреем — она боится соли и влаги."));
        if (m >= 3 && m <= 5 && (!ld || avg5 > 4.0))
            out.add(new Tip("spring_wash", 0, 3, "Смойте зимние реагенты",
                    "Мойка днища, арок и порогов после зимы; осмотрите сколы и антикор. Замените салонный фильтр."));
        if (m >= 5 && m <= 6 && (!ld || maxW >= 22.0))
            out.add(new Tip("ac_check", 0, 4, "Проверьте кондиционер перед жарой",
                    "Включите A/C на 10 минут и проверьте, холодит ли. Промойте радиаторы от тополиного пуха — "
                            + "иначе мотор греется и кондиционер отключается (Code 4)."));
        List<Tip> r = new ArrayList<>();
        for (Tip t : out) {
            t.done = ob.isSeasonTipDone(t.key, today);
            if (!t.done || includeDone) r.add(t);
        }
        r.sort((a, b) -> (a.done == b.done) ? b.severity - a.severity : (a.done ? 1 : -1));
        return r;
    }
}
