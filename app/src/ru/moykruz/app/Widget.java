package ru.moykruz.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «Умный» виджет: сам подстраивается под размер (2×1, 2×2, 4×1, 4×2).
 * Пробег, ближайшее ТО, ОСАГО, «самое важное сейчас» с кнопкой, погода с советом, быстрые кнопки.
 */
public class Widget extends AppWidgetProvider {

    static final String ACT_TIP_DONE = "ru.moykruz.app.W_TIP_DONE";
    static final int K_SMALL = 0, K_SQUARE = 1, K_WIDE = 2, K_LARGE = 3;
    static final int T_SYSTEM = 0, T_WALL = 1, T_DARK = 2, T_LIGHT = 3, T_CLEAR = 4;
    static final String[] THEME_NAMES = { "Как в системе", "Цвета обоев", "Тёмная", "Светлая", "Прозрачная" };

    // ------------------------------------------------------------------ события

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        OwnerBook b = Store.load(c);
        updateAll(c, b);
        refreshWeatherAsync(c, b, goAsync());
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle opts) {
        try { m.updateAppWidget(id, build(c, Store.load(c), opts)); } catch (Exception ignored) { }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (ACT_TIP_DONE.equals(i.getAction())) {
            String key = i.getStringExtra("key");
            OwnerBook b = Store.load(c);
            if (key != null) {
                b.markSeasonTipDone(key, Calendar.getInstance());
                Store.save(c, b);   // сохранит и обновит виджеты
            }
            return;
        }
        super.onReceive(c, i);
    }

    static void updateAll(Context c, OwnerBook b) {
        AppWidgetManager m;
        try { m = AppWidgetManager.getInstance(c); } catch (Exception e) { return; }
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            try { m.updateAppWidget(id, build(c, b, m.getAppWidgetOptions(id))); } catch (Exception ignored) { }
        }
    }

    static boolean hasWidgets(Context c) {
        try {
            int[] ids = AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Widget.class));
            return ids != null && ids.length > 0;
        } catch (Exception e) { return false; }
    }

    /** Прогноз старше 2 часов — тихо обновить в фоне (не чаще раза в 30 минут). */
    static void refreshWeatherAsync(Context c, OwnerBook b, PendingResult pr) {
        long now = System.currentTimeMillis();
        Weather w = Store.loadWeather(c, b.cityIdx);
        long lastTry = Store.prefs(c).getLong("w_wx_try", 0);
        if ((w != null && now - w.fetchedAtMs < 2 * 3600_000L) || now - lastTry < 30 * 60_000L) {
            if (pr != null) pr.finish();
            return;
        }
        Store.prefs(c).edit().putLong("w_wx_try", now).apply();
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                Kb kb = new Kb(Store.readAll(app.getAssets().open("kb.json")));
                Kb.City cc = kb.cities.get(Math.max(0, Math.min(kb.cities.size() - 1, b.cityIdx)));
                String js = Weather.download(cc.lat, cc.lon);
                long at = System.currentTimeMillis();
                if (Weather.parse(js, at) != null) {
                    Store.saveWeather(app, b.cityIdx, js, at);
                    updateAll(app, b);
                }
            } catch (Throwable ignored) {
            } finally {
                if (pr != null) pr.finish();
            }
        }, "widget-weather").start();
    }

    // ------------------------------------------------------------------ тема

    static int theme(Context c) {
        int t = Store.prefs(c).getInt("w_theme", T_SYSTEM);
        if (t == T_WALL && Build.VERSION.SDK_INT < 31) t = T_SYSTEM;
        return t < 0 || t > T_CLEAR ? T_SYSTEM : t;
    }

    static void setTheme(Context c, int t) {
        Store.prefs(c).edit().putInt("w_theme", t).apply();
        updateAll(c, Store.load(c));
    }

    /** Цвета темы. Для «как в системе» и «цвета обоев» цвета берутся из ресурсов — сами меняются днём и ночью. */
    static final class Pal {
        final Context c;
        final int theme;
        final boolean night;
        int text1, text2, icon, actText, crit, warn, ok, barOk, track;
        int bgRes, btnRes, actRes;

        Pal(Context c, int theme) {
            this.c = c;
            this.theme = theme;
            night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            boolean dark = theme == T_DARK || theme == T_CLEAR || ((theme == T_SYSTEM || theme == T_WALL) && night);
            if (dark) {
                text1 = 0xFFF1F2F4; text2 = 0xFF9AA0A8; icon = 0xFFE6E8EB; actText = 0xFF111316;
                crit = 0xFFFF6B6B; warn = 0xFFF2B94B; ok = 0xFF5BD08A; barOk = 0xFFB8BDC4; track = 0xFF2C3036;
            } else {
                text1 = 0xFF15171A; text2 = 0xFF5F656D; icon = 0xFF2A2E33; actText = 0xFFFFFFFF;
                crit = 0xFFD93636; warn = 0xFFB7791F; ok = 0xFF2E9E5B; barOk = 0xFF4A5058; track = 0xFFE3E5E8;
            }
            switch (theme) {
                case T_DARK: bgRes = R.drawable.w_bg_dark; btnRes = R.drawable.w_btn_dark; actRes = R.drawable.w_act_dark; break;
                case T_LIGHT: bgRes = R.drawable.w_bg_light; btnRes = R.drawable.w_btn_light; actRes = R.drawable.w_act_light; break;
                case T_CLEAR:
                    bgRes = R.drawable.w_bg_clear; btnRes = R.drawable.w_btn_clear; actRes = R.drawable.w_act_clear;
                    text1 = 0xFFFFFFFF; text2 = 0xD9FFFFFF; icon = 0xFFFFFFFF; actText = 0xFF111111;
                    crit = 0xFFFF8A80; warn = 0xFFFFD27A; ok = 0xFF7EE2A8; barOk = 0xFFFFFFFF; track = 0x40FFFFFF;
                    break;
                case T_WALL:
                    bgRes = R.drawable.wy_bg; btnRes = R.drawable.wy_btn; actRes = R.drawable.wy_act;
                    try { barOk = c.getColor(R.color.wy_icon); track = c.getColor(R.color.wy_div); } catch (Exception ignored) { }
                    break;
                default: bgRes = R.drawable.w_bg; btnRes = R.drawable.w_btn; actRes = R.drawable.w_act;
                    track = night ? 0xFF2C3036 : 0xFFE3E5E8;
            }
        }

        boolean fromRes() { return theme == T_SYSTEM || theme == T_WALL; }

        void text(RemoteViews v, int id, int role) {
            if (theme == T_SYSTEM) return;   // цвета уже в разметке
            if (theme == T_WALL) {
                v.setColorStateList(id, "setTextColor", role == 1 ? R.color.wy_text1 : role == 2 ? R.color.wy_text2 : R.color.wy_act_text);
                return;
            }
            v.setTextColor(id, role == 1 ? text1 : role == 2 ? text2 : actText);
        }

        void icon(RemoteViews v, int id) {
            if (theme == T_SYSTEM) return;
            if (theme == T_WALL) { v.setColorStateList(id, "setImageTintList", R.color.wy_icon); return; }
            v.setInt(id, "setColorFilter", icon);
        }

        /** level: 2 срочно, 1 скоро, -1 «всё хорошо» (зелёный), 0 — обычный цвет. */
        void status(RemoteViews v, int id, int level, boolean isIcon) {
            if (level == 0) return;
            if (fromRes() && Build.VERSION.SDK_INT >= 31) {
                int res;
                if (theme == T_WALL) res = level == 2 ? R.color.wy_crit : level == 1 ? R.color.wy_warn : R.color.wy_ok;
                else res = level == 2 ? R.color.w_crit : level == 1 ? R.color.w_warn : R.color.w_ok;
                v.setColorStateList(id, isIcon ? "setImageTintList" : "setTextColor", res);
                return;
            }
            int col = level == 2 ? crit : level == 1 ? warn : ok;
            if (isIcon) v.setInt(id, "setColorFilter", col); else v.setTextColor(id, col);
        }

        int statusInt(int level) { return level == 2 ? crit : level == 1 ? warn : level < 0 ? ok : barOk; }

        void bg(RemoteViews v, int id, int kind) {
            if (theme == T_SYSTEM) return;
            v.setInt(id, "setBackgroundResource", kind == 0 ? bgRes : kind == 1 ? btnRes : actRes);
        }
    }

    // ------------------------------------------------------------------ данные

    /** Что показать: всё считается один раз на обновление и раскладывается по размерам. */
    static final class Data {
        Calendar today;
        int odo, est;
        long odoDays = -1;
        // ближайшее ТО
        OwnerBook.Svc svc;
        String svcVal = "—", svcUnit = "", svcCap = "ТО: нет отметок", svcNext = "";
        int svcLevel;
        float svcFill = -1;
        // ОСАГО
        String osVal = "—", osCap = "ОСАГО: дата?";
        int osLevel;
        float osFill = -1;
        // главное
        List<Top> tops = new ArrayList<>();
        // погода
        boolean wxOk;
        String wxTemp = "Погода", wxText = "нажмите — прогноз";
        int wxIcon = R.drawable.wi_cloud;
    }

    static final class Top {
        int sev, icon, svcIdx = -1;
        String text, sub = "", btn;
        PendingIntent act;
    }

    static String gen(OwnerBook.Svc s) {
        switch (s.key) {
            case "oil": return "масла";
            case "atf": return s.shortName.contains("АКПП") ? "ATF" : "масла КПП";
            case "plugs": return "свечей";
            case "coolant": return "антифриза";
            case "grm": return "ГРМ";
            default: return null;
        }
    }

    /** Именительный падеж для «Дальше: масло через 6 500 км». */
    static String nom(OwnerBook.Svc s) {
        switch (s.key) {
            case "oil": return "масло";
            case "atf": return s.shortName.contains("АКПП") ? "ATF" : "масло КПП";
            case "plugs": return "свечи";
            case "coolant": return "антифриз";
            case "grm": return "ремень ГРМ";
            default: return s.name;
        }
    }

    static String firstSentence(String s) {
        if (s == null) return "";
        int p = s.indexOf(". ");
        String r = p > 0 ? s.substring(0, p) : s;
        return r.endsWith(".") ? r.substring(0, r.length() - 1) : r;
    }

    static Data data(Context c, OwnerBook b) {
        Data d = new Data();
        d.today = Calendar.getInstance();
        d.odo = b.realOdometerKm;
        d.est = Store.estimateOdometer(c, b, d.today);
        long at = Store.odometerAt(c);
        if (at > 0) d.odoDays = (System.currentTimeMillis() - at) / 86_400_000L;

        // ---- ближайшее ТО: пункт с наименьшей долей остатка (по км или по сроку)
        float best = Float.MAX_VALUE;
        boolean bestByDays = false;
        int bestRem = 0, bestDays = 0;
        for (OwnerBook.Svc s : b.svcItems()) {
            int rem = b.svcRemaining(s), days = b.svcDaysLeft(s, d.today);
            if (s.lastKm <= 0 && s.lastDate.isEmpty()) continue;
            float rk = rem == Integer.MIN_VALUE || s.intervalKm <= 0 ? Float.MAX_VALUE : (float) rem / s.intervalKm;
            float rt = days == Integer.MIN_VALUE || s.months <= 0 ? Float.MAX_VALUE : days / (s.months * 30.4f);
            float r = Math.min(rk, rt);
            if (r == Float.MAX_VALUE) continue;
            if (r < best) { best = r; d.svc = s; bestByDays = rt < rk; bestRem = rem; bestDays = days; }
        }
        if (d.svc != null) {
            OwnerBook.Svc s = d.svc;
            String g = gen(s);
            String nameShort = nom(s);
            if (bestByDays) {
                if (bestDays <= 0) { d.svcVal = "пора"; d.svcUnit = "срок"; d.svcCap = g != null ? "замена " + g : s.name; d.svcLevel = 2; d.svcFill = 1; }
                else {
                    d.svcVal = Fmt.num(bestDays); d.svcUnit = "дн.";
                    d.svcCap = g != null ? "дн. до " + g : "дн. · " + s.name;
                    d.svcLevel = bestDays <= 30 ? 1 : 0;
                    d.svcFill = Math.max(0.04f, Math.min(1f, best));
                }
                d.svcNext = nameShort + (bestDays > 0 ? " через " + Fmt.days(bestDays) : " — срок вышел");
            } else {
                if (bestRem <= 0) { d.svcVal = "пора"; d.svcUnit = "+" + Fmt.num(-bestRem); d.svcCap = g != null ? "замена " + g : s.name; d.svcLevel = 2; d.svcFill = 1; }
                else {
                    d.svcVal = Fmt.num(bestRem); d.svcUnit = "км";
                    d.svcCap = g != null ? "км до " + g : "км · " + s.name;
                    d.svcLevel = bestRem <= 300 ? 2 : bestRem <= 1500 ? 1 : 0;
                    d.svcFill = Math.max(0.04f, Math.min(1f, best));
                }
                d.svcNext = nameShort + (bestRem > 0 ? " через " + Fmt.km(bestRem) : " — пора менять");
            }
        } else if (d.odo <= 0) {
            d.svcCap = "укажите пробег";
        }

        // ---- ОСАГО
        int od = Fmt.daysUntil(b.osagoDate, d.today);
        if (od != Integer.MIN_VALUE) {
            if (od < 0) { d.osVal = "истёк"; d.osCap = "полис ОСАГО"; d.osLevel = 2; d.osFill = 1; }
            else {
                d.osVal = Integer.toString(od); d.osCap = "дн. до ОСАГО";
                d.osLevel = od <= 7 ? 2 : od <= 30 ? 1 : 0;
                d.osFill = Math.max(0.04f, Math.min(1f, od / 365f));
            }
        }

        // ---- погода
        Weather wx = Store.loadWeather(c, b.cityIdx);
        if (wx != null && wx.numDays > 0) {
            String iso = String.format(java.util.Locale.US, "%04d-%02d-%02d", d.today.get(Calendar.YEAR), d.today.get(Calendar.MONTH) + 1, d.today.get(Calendar.DAY_OF_MONTH));
            int idx = -1;
            for (int i = 0; i < wx.numDays; i++) if (iso.equals(wx.dayDate[i])) idx = i;
            long age = System.currentTimeMillis() - wx.fetchedAtMs;
            boolean fresh = age >= 0 && age < 3 * 3600_000L && idx == 0;
            if (fresh || idx >= 0) {
                d.wxOk = true;
                int code = fresh ? wx.weatherCode : wx.dayCode[idx];
                boolean day = !fresh || wx.isDay == 1;
                d.wxIcon = Weather.codeIsSnow(code) ? R.drawable.wi_snow : Weather.codeIsRain(code) ? R.drawable.wi_rain
                        : code <= 1 ? (day ? R.drawable.wi_sun : R.drawable.wi_moon) : R.drawable.wi_cloud;
                String ct = Weather.codeText(code);
                ct = ct.isEmpty() ? "" : Character.toLowerCase(ct.charAt(0)) + ct.substring(1);
                d.wxTemp = (fresh ? Weather.temp(wx.curTemp) : Weather.temp(wx.dayMin[idx]) + "…" + Weather.temp(wx.dayMax[idx]))
                        + (ct.isEmpty() ? "" : "  " + ct);
                d.wxText = wxTip(wx, fresh ? wx.curTemp : (wx.dayMin[idx] + wx.dayMax[idx]) / 2);
            }
        }

        // ---- самое важное — тот же список, что «Сейчас важно» на главной
        List<Top> t = d.tops;
        for (Agenda.Item it : Agenda.build(c, b, wx, d.today)) t.add(agendaTop(c, it));
        if (t.isEmpty()) {
            Top x = new Top(); x.sev = 0; x.icon = R.drawable.wi_ok; x.text = "Всё в порядке";
            x.sub = d.svcNext.isEmpty() ? "срочных дел нет" : "Дальше: " + d.svcNext;
            t.add(x);
        }
        return d;
    }

    static Top agendaTop(Context c, Agenda.Item it) {
        Top x = new Top();
        x.sev = it.level == Agenda.LV_CRIT ? 2 : 1;
        x.text = it.title;
        x.sub = it.sub;
        x.btn = it.btn;
        x.svcIdx = it.svcIdx;
        switch (it.kind) {
            case Agenda.K_OSAGO: case Agenda.K_SETUP_OSAGO:
                x.icon = R.drawable.wi_shield; x.act = app(c, MainActivity.ACT_OSAGO, "osago", -1); break;
            case Agenda.K_SVC: case Agenda.K_SETUP_OIL:
                x.icon = R.drawable.wi_wrench; x.act = app(c, MainActivity.ACT_SVC_DONE, "done/" + it.svcIdx, it.svcIdx); break;
            case Agenda.K_ODO: case Agenda.K_SETUP_ODO:
                x.icon = R.drawable.wi_odo; x.act = quickOdo(c); break;
            case Agenda.K_DATE: case Agenda.K_TIRE:
                x.icon = R.drawable.wi_alert; x.act = app(c, MainActivity.ACT_CAR, "agenda", -1); break;
            default: {
                x.icon = R.drawable.wi_alert;
                Intent i = new Intent(c, Widget.class).setAction(ACT_TIP_DONE).putExtra("key", it.tipKey).setData(Uri.parse("moykruz://tip/" + it.tipKey));
                x.act = PendingIntent.getBroadcast(c, ("tip" + it.tipKey).hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            }
        }
        return x;
    }

    static Top reminderTop(Context c, OwnerBook.Reminder r, int sev) {
        Top x = new Top();
        x.sev = sev;
        x.text = r.title;
        x.sub = firstSentence(r.text);
        if ("osago".equals(r.key)) {
            x.icon = R.drawable.wi_shield; x.btn = "Продлить"; x.act = app(c, MainActivity.ACT_OSAGO, "osago", -1);
        } else {
            x.icon = R.drawable.wi_wrench; x.btn = "Заменено"; x.act = app(c, MainActivity.ACT_SVC_DONE, "done/" + r.svcIdx, r.svcIdx);
        }
        return x;
    }

    static Top tipTop(Context c, Weather.Tip tp, int sev) {
        Top x = new Top();
        x.sev = sev;
        x.icon = tp.kind == 6 ? R.drawable.wi_sun : (tp.kind == 0 || tp.kind == 1 || tp.kind == 2 || tp.kind == 5) ? R.drawable.wi_snow : R.drawable.wi_alert;
        x.text = tp.title;
        x.sub = firstSentence(tp.text);
        x.btn = "Сделано";
        Intent i = new Intent(c, Widget.class).setAction(ACT_TIP_DONE).putExtra("key", tp.key).setData(Uri.parse("moykruz://tip/" + tp.key));
        x.act = PendingIntent.getBroadcast(c, ("tip" + tp.key).hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return x;
    }

    static String wxTip(Weather w, double t) {
        int rain = Math.max(w.precipProbToday, w.precipProbTomorrow);
        if (w.minTempNext <= -15) return "Ночью до " + Weather.temp(w.minTempNext) + " — прогрейте подольше";
        if (rain >= 50) return (t <= 0.5 ? "Снег " : "Дождь ") + rain + " % — мойку отложите";
        if (w.minTempNext <= -1 && t > 0.5) return "Ночью заморозки до " + Weather.temp(w.minTempNext);
        if (t >= 28) return "Жара — не оставляйте машину на солнце";
        if (rain < 30) return "Сухо — можно на мойку";
        return "Осадки " + rain + " %";
    }

    // ------------------------------------------------------------------ нажатия

    static PendingIntent app(Context c, String action, String tag, int svc) {
        Intent i = new Intent(c, MainActivity.class).setAction(action).setData(Uri.parse("moykruz://w/" + tag))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (svc >= 0) i.putExtra("svc", svc);
        return PendingIntent.getActivity(c, ("w" + tag).hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent quickOdo(Context c) {
        Intent i = new Intent(c, QuickOdoActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return PendingIntent.getActivity(c, 3301, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** ⛽ — быстрая заправка поверх рабочего стола. */
    static PendingIntent quickFuel(Context c) {
        Intent i = new Intent(c, QuickFuelActivity.class).setAction(MainActivity.ACT_FUEL)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return PendingIntent.getActivity(c, 3302, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** QR — сразу живой сканер чека. */
    static PendingIntent scan(Context c) {
        Intent i = new Intent(c, ScanActivity.class).setAction(MainActivity.ACT_QR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(c, 3303, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Кнопки ⛽ и QR — на всех размерах виджета. */
    static void quickButtons(RemoteViews v, Context c, Pal pal) {
        for (int id : new int[] { R.id.b_fuel, R.id.b_qr }) { pal.icon(v, id); pal.bg(v, id, 1); }
        v.setOnClickPendingIntent(R.id.b_fuel, quickFuel(c));
        v.setOnClickPendingIntent(R.id.b_qr, scan(c));
    }

    // ------------------------------------------------------------------ картинки: полоски и кольцо

    static Bitmap bar(float fill, int color, int track) {
        int w = 300, h = 12;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(track);
        cv.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p);
        if (fill > 0) {
            p.setColor(color);
            cv.drawRoundRect(new RectF(0, 0, Math.max(h, w * Math.min(1f, fill)), h), h / 2f, h / 2f, p);
        }
        return bm;
    }

    static Bitmap ring(float fill, int color, int track) {
        int s = 228;
        float sw = 18;
        Bitmap bm = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sw);
        p.setStrokeCap(Paint.Cap.ROUND);
        RectF r = new RectF(sw / 2 + 2, sw / 2 + 2, s - sw / 2 - 2, s - sw / 2 - 2);
        p.setColor(track);
        cv.drawArc(r, 0, 360, false, p);
        if (fill > 0) {
            p.setColor(color);
            cv.drawArc(r, -90, 360 * Math.min(1f, fill), false, p);
        }
        return bm;
    }

    // ------------------------------------------------------------------ сборка

    static RemoteViews build(Context c, OwnerBook b, Bundle opts) {
        Data d = data(c, b);
        Pal pal = new Pal(c, theme(c));
        if (Build.VERSION.SDK_INT >= 31) {
            Map<SizeF, RemoteViews> m = new HashMap<>();
            m.put(new SizeF(110f, 40f), views(c, d, pal, K_SMALL));
            m.put(new SizeF(110f, 100f), views(c, d, pal, K_SQUARE));
            m.put(new SizeF(200f, 40f), views(c, d, pal, K_WIDE));
            m.put(new SizeF(200f, 115f), views(c, d, pal, K_LARGE));
            return new RemoteViews(m);
        }
        return views(c, d, pal, kindFor(opts));
    }

    static int kindFor(Bundle opts) {
        int w = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (w <= 0 || h <= 0) return K_LARGE;
        if (w < 200) return h < 100 ? K_SMALL : K_SQUARE;
        return h < 115 ? K_WIDE : K_LARGE;
    }

    /** Для превью в приложении и тестов. */
    static RemoteViews views(Context c, OwnerBook b, int kind) { return views(c, data(c, b), new Pal(c, theme(c)), kind); }

    static RemoteViews views(Context c, Data d, Pal pal, int kind) {
        int layout = kind == K_SMALL ? R.layout.widget_s : kind == K_SQUARE ? R.layout.widget_q : kind == K_WIDE ? R.layout.widget : R.layout.widget_l;
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        pal.bg(v, R.id.w_root, 0);
        PendingIntent openCar = app(c, MainActivity.ACT_CAR, "car", -1);
        PendingIntent svcHist = d.svc != null ? app(c, MainActivity.ACT_HISTORY, "hist/" + d.svc.idx, d.svc.idx) : openCar;
        Top top = d.tops.get(0);

        if (kind == K_SMALL) {
            // 2×1: самое срочное, а если всё спокойно — ближайшее ТО
            if (top.sev >= 2) {
                v.setImageViewResource(R.id.s_icon, top.icon);
                pal.status(v, R.id.s_icon, 2, true);
                v.setTextViewText(R.id.s_val, top.btn != null && top.btn.equals("Сделано") ? "Совет" : "Срочно");
                pal.status(v, R.id.s_val, 2, false);
                v.setTextViewText(R.id.s_cap, top.text);
                pal.text(v, R.id.s_cap, 1);
                v.setViewVisibility(R.id.s_bar, View.GONE);
                v.setOnClickPendingIntent(R.id.w_root, top.act != null ? top.act : openCar);
            } else {
                v.setImageViewResource(R.id.s_icon, R.drawable.wi_wrench);
                pal.icon(v, R.id.s_icon);
                pal.status(v, R.id.s_icon, d.svcLevel, true);
                v.setTextViewText(R.id.s_val, d.svcVal);
                pal.text(v, R.id.s_val, 1);
                pal.status(v, R.id.s_val, d.svcLevel, false);
                v.setTextViewText(R.id.s_cap, d.svcCap);
                pal.text(v, R.id.s_cap, 2);
                if (d.svcFill >= 0) v.setImageViewBitmap(R.id.s_bar, bar(d.svcFill, pal.statusInt(d.svcLevel), pal.track));
                else v.setViewVisibility(R.id.s_bar, View.GONE);
                v.setOnClickPendingIntent(R.id.w_root, svcHist);
            }
            quickButtons(v, c, pal);
            return v;
        }

        if (kind == K_SQUARE) {
            v.setImageViewBitmap(R.id.q_ring, ring(d.svcFill < 0 ? 0 : d.svcFill, pal.statusInt(d.svcLevel), pal.track));
            v.setTextViewText(R.id.q_val, d.svcVal);
            pal.text(v, R.id.q_val, 1);
            pal.status(v, R.id.q_val, d.svcLevel, false);
            v.setTextViewText(R.id.q_unit, d.svcUnit);
            pal.text(v, R.id.q_unit, 2);
            String cap = d.svc == null ? d.svcCap : (gen(d.svc) != null ? "до замены " + gen(d.svc) : d.svc.name);
            v.setTextViewText(R.id.q_cap, cap);
            pal.text(v, R.id.q_cap, 1);
            if (top.sev >= 1 && !(d.svc != null && top.svcIdx == d.svc.idx)) {
                v.setTextViewText(R.id.q_line, top.text);
                pal.status(v, R.id.q_line, top.sev, false);
                v.setOnClickPendingIntent(R.id.q_line, top.act != null ? top.act : openCar);
            } else {
                v.setTextViewText(R.id.q_line, d.wxOk ? d.wxTemp : "Пробег " + (d.odo > 0 ? Fmt.km(d.odo) : "—"));
                pal.text(v, R.id.q_line, 2);
                v.setOnClickPendingIntent(R.id.q_line, d.wxOk ? app(c, MainActivity.ACT_WEATHER, "wx", -1) : quickOdo(c));
            }
            v.setOnClickPendingIntent(R.id.w_root, svcHist);
            quickButtons(v, c, pal);
            return v;
        }

        // ---- 4×1 и 4×2: три цифры с полосками
        v.setTextViewText(R.id.m1_val, d.odo > 0 ? Fmt.num(d.odo) : "—");
        pal.text(v, R.id.m1_val, 1);
        if (d.odo <= 0) { v.setTextViewText(R.id.m1_cap, "укажите пробег"); pal.text(v, R.id.m1_cap, 2); }
        else if (d.est > 0) { v.setTextViewText(R.id.m1_cap, "≈ " + Fmt.num(d.est) + " сейчас"); pal.status(v, R.id.m1_cap, 1, false); }
        else { v.setTextViewText(R.id.m1_cap, "пробег, км"); pal.text(v, R.id.m1_cap, 2); }
        v.setViewVisibility(R.id.m1_bar, View.INVISIBLE);
        v.setOnClickPendingIntent(R.id.m1_box, quickOdo(c));

        v.setTextViewText(R.id.m2_val, d.svcVal);
        pal.text(v, R.id.m2_val, 1);
        pal.status(v, R.id.m2_val, d.svcLevel, false);
        v.setTextViewText(R.id.m2_cap, d.svcCap);
        pal.text(v, R.id.m2_cap, 2);
        if (d.svcFill >= 0) v.setImageViewBitmap(R.id.m2_bar, bar(d.svcFill, pal.statusInt(d.svcLevel), pal.track));
        else v.setViewVisibility(R.id.m2_bar, View.INVISIBLE);
        v.setOnClickPendingIntent(R.id.m2_box, svcHist);

        v.setTextViewText(R.id.m3_val, d.osVal);
        pal.text(v, R.id.m3_val, 1);
        pal.status(v, R.id.m3_val, d.osLevel, false);
        v.setTextViewText(R.id.m3_cap, d.osCap);
        pal.text(v, R.id.m3_cap, 2);
        if (d.osFill >= 0) v.setImageViewBitmap(R.id.m3_bar, bar(d.osFill, pal.statusInt(d.osLevel), pal.track));
        else v.setViewVisibility(R.id.m3_bar, View.INVISIBLE);
        v.setOnClickPendingIntent(R.id.m3_box, app(c, MainActivity.ACT_OSAGO, "osago", -1));

        quickButtons(v, c, pal);
        if (kind == K_WIDE) {
            v.setOnClickPendingIntent(R.id.w_root, openCar);
            return v;
        }

        // ---- 4×2: главное, погода, кнопки
        pal.bg(v, R.id.imp_box, 1);
        v.setImageViewResource(R.id.imp_icon, top.icon);
        pal.status(v, R.id.imp_icon, top.sev == 0 ? -1 : top.sev, true);
        v.setTextViewText(R.id.imp_text, top.text);
        pal.text(v, R.id.imp_text, 1);
        int more = 0;
        for (int i = 1; i < d.tops.size(); i++) if (d.tops.get(i).sev >= 1) more++;
        String sub = (more > 0 ? "ещё " + more + " · " : "") + top.sub;
        v.setTextViewText(R.id.imp_sub, sub);
        v.setViewVisibility(R.id.imp_sub, sub.isEmpty() ? View.GONE : View.VISIBLE);
        pal.text(v, R.id.imp_sub, 2);
        if (top.btn != null && top.act != null) {
            v.setTextViewText(R.id.imp_btn, top.btn);
            pal.bg(v, R.id.imp_btn, 2);
            pal.text(v, R.id.imp_btn, 3);
            v.setOnClickPendingIntent(R.id.imp_btn, top.act);
        } else {
            v.setViewVisibility(R.id.imp_btn, View.GONE);
        }
        v.setOnClickPendingIntent(R.id.imp_box, openCar);

        v.setImageViewResource(R.id.wx_icon, d.wxIcon);
        pal.icon(v, R.id.wx_icon);
        v.setTextViewText(R.id.wx_temp, d.wxTemp);
        pal.text(v, R.id.wx_temp, 1);
        v.setTextViewText(R.id.wx_text, d.wxText);
        pal.text(v, R.id.wx_text, 2);
        v.setOnClickPendingIntent(R.id.wx_box, app(c, MainActivity.ACT_WEATHER, "wx", -1));

        pal.icon(v, R.id.b_odo); pal.bg(v, R.id.b_odo, 1);
        v.setOnClickPendingIntent(R.id.b_odo, quickOdo(c));
        return v;
    }
}
