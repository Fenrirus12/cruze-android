package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/** Раздел «Погода и сезон»: прогноз на неделю (Open-Meteo) и сезонные дела для Круза. */
final class ScreenWeather {
    private ScreenWeather() {}

    static final String[] DOW = { "вс", "пн", "вт", "ср", "чт", "пт", "сб" };
    static final int[] TIP_ICONS = { Icons.SNOW, Icons.DROP, Icons.BATTERY, Icons.CAR, Icons.FAN, Icons.THERMO, Icons.SUN };

    static void build(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        Calendar today = a.today();
        Weather wx = a.wx;
        String city = a.kb.cities.get(b.cityIdx).name;

        // ---- сейчас ----
        LinearLayout now = Ui.card(a);
        now.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(8), Ui.dp(16));
        LinearLayout top = Ui.row(a);
        LinearLayout cityBtn = Ui.row(a);
        cityBtn.setBackground(Ui.pressable(0x00000000, 0, 10));
        cityBtn.setPadding(0, Ui.dp(6), Ui.dp(8), Ui.dp(6));
        cityBtn.addView(Ui.icon(a, Icons.PIN, 17, Ui.TEXT2));
        TextView ct = Ui.text(a, city, 15.5f, Ui.TEXT, true);
        ct.setPadding(Ui.dp(6), 0, Ui.dp(4), 0);
        cityBtn.addView(ct);
        cityBtn.addView(Ui.icon(a, Icons.CHEV_R, 14, Ui.TEXT3));
        cityBtn.setOnClickListener(v -> pickCity(a));
        cityBtn.setContentDescription("Город: " + city + ". Сменить");
        top.addView(cityBtn);
        top.addView(Ui.flex(a));
        if (a.wxLoading) {
            ProgressBar pb = new ProgressBar(a);
            pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.TEXT2));
            top.addView(pb, new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
            top.addView(Ui.hspace(a, 12));
        } else {
            top.addView(Ui.iconButton(a, Icons.REFRESH, "Обновить прогноз", v -> { a.refreshWeather(); a.render(true); }));
        }
        now.addView(top);

        if (wx != null && wx.loaded) {
            LinearLayout cur = Ui.row(a);
            cur.setPadding(0, Ui.dp(6), Ui.dp(8), 0);
            cur.addView(Ui.icon(a, Icons.forWeather(wx.weatherCode), 54, Ui.TEXT));
            LinearLayout ctx = Ui.col(a);
            ctx.setPadding(Ui.dp(16), 0, 0, 0);
            ctx.addView(Ui.text(a, Weather.tempC(wx.curTemp), 40, Ui.TEXT, true));
            ctx.addView(Ui.text(a, Weather.codeText(wx.weatherCode), 14.5f, Ui.TEXT2, false));
            cur.addView(ctx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            now.addView(cur);
            TextView adv = Ui.text(a, wx.adviceText(), 14, Ui.TEXT, false);
            adv.setBackground(Ui.round(Ui.FIELD, Ui.BORDER, 12));
            adv.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
            now.addView(adv, Ui.margins(Ui.lpW(), 0, 12, 8, 0));
            String upd = "Обновлено " + ago(wx.fetchedAtMs) + " · Open-Meteo";
            TextView u = Ui.small(a, upd);
            now.addView(u, Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        } else {
            TextView t = Ui.body(a, a.wxLoading ? "Загружаю прогноз…" : "Прогноза пока нет.");
            now.addView(t, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        }
        if (a.wxError != null && !a.wxLoading) {
            TextView e = Ui.text(a, a.wxError + (wx != null && wx.loaded ? " Показан сохранённый прогноз." : ""), 13, Ui.WARN, false);
            now.addView(e, Ui.margins(Ui.lpW(), 0, 8, 8, 0));
        }
        a.add(body, now, 6);

        // ---- неделя ----
        if (wx != null && wx.loaded && wx.numDays > 0) {
            body.addView(Ui.section(a, "На неделю"));
            LinearLayout days = Ui.col(a);
            days.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
            days.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
            double lo = 99, hi = -99;
            for (int i = 0; i < wx.numDays; i++) { lo = Math.min(lo, wx.dayMin[i]); hi = Math.max(hi, wx.dayMax[i]); }
            double span = Math.max(1, hi - lo);
            for (int i = 0; i < wx.numDays; i++) {
                if (i > 0) { android.view.View dv = Ui.divider(a); ((LinearLayout.LayoutParams) dv.getLayoutParams()).setMargins(Ui.dp(14), 0, Ui.dp(14), 0); days.addView(dv); }
                LinearLayout r = Ui.row(a);
                r.setPadding(Ui.dp(14), Ui.dp(9), Ui.dp(14), Ui.dp(9));
                r.addView(Ui.oneLine(Ui.text(a, dayName(wx.dayDate[i], i), 14.5f, i == 0 ? Ui.TEXT : Ui.TEXT2, i == 0)),
                        new LinearLayout.LayoutParams(Ui.dp(84), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.icon(a, Icons.forWeather(wx.dayCode[i]), 22, Ui.TEXT));
                TextView pr = Ui.text(a, wx.dayPrecip[i] >= 20 ? wx.dayPrecip[i] + "%" : "", 12, Ui.RAIN, true);
                pr.setGravity(Gravity.CENTER);
                r.addView(pr, new LinearLayout.LayoutParams(Ui.dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView mn = Ui.text(a, Weather.temp(wx.dayMin[i]), 14, Ui.TEXT3, false);
                mn.setGravity(Gravity.END);
                r.addView(mn, new LinearLayout.LayoutParams(Ui.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                // полоска диапазона температур
                RangeBar rb = new RangeBar(a, (float) ((wx.dayMin[i] - lo) / span), (float) ((wx.dayMax[i] - lo) / span));
                r.addView(rb, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(6), 1f), 8, 0, 8, 0));
                TextView mx = Ui.text(a, Weather.temp(wx.dayMax[i]), 14, Ui.TEXT, true);
                r.addView(mx, new LinearLayout.LayoutParams(Ui.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                days.addView(r);
            }
            body.addView(days, Ui.lpW());
        }

        // ---- сезонные дела ----
        List<Weather.Tip> tips = Weather.seasonTips(wx, b, today, true);
        body.addView(Ui.section(a, "Сезонные дела"));
        if (tips.isEmpty()) {
            body.addView(a.empty(Icons.CHECK, "Сейчас ничего не нужно", "Советы появятся, когда погода начнёт меняться: резина, омывайка, аккумулятор, кондиционер."), Ui.lpW());
        } else {
            int done = 0;
            for (Weather.Tip t : tips) if (t.done) done++;
            for (Weather.Tip t : tips) {
                LinearLayout c = tipCard(a, t);
                body.addView(c, Ui.margins(Ui.lpW(), 0, 0, 0, 10));
            }
            if (done > 0) {
                TextView s = Ui.small(a, "Отметки «Сделано» действуют до конца сезона и переносятся на ПК вместе с файлом данных.");
                s.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
                body.addView(s);
            }
        }
    }

    static LinearLayout tipCard(MainActivity a, Weather.Tip t) {
        boolean crit = t.severity >= 2 && !t.done;
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.round(crit ? Ui.CRIT_CARD : Ui.CARD, crit ? Ui.alpha(Ui.CRIT, 0x66) : Ui.BORDER, 16));
        c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        if (t.done) c.setAlpha(0.55f);
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        int icon = t.kind >= 0 && t.kind < TIP_ICONS.length ? TIP_ICONS[t.kind] : Icons.INFO;
        row.addView(Ui.iconBox(a, t.done ? Icons.CHECK : icon, 38, crit ? Ui.CRIT_BG : Ui.ICONBOX, crit ? Ui.CRIT : Ui.TEXT));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(Ui.dp(12), 0, 0, 0);
        tx.addView(Ui.text(a, t.title, 15.5f, crit ? Ui.CRIT : Ui.TEXT, true));
        if (!t.done) tx.addView(Ui.text(a, t.text, 13.5f, Ui.TEXT2, false), Ui.margins(Ui.lpW(), 0, 3, 0, 0));
        else tx.addView(Ui.small(a, "Сделано в этом сезоне"));
        row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row);
        if (!t.done) {
            LinearLayout btns = Ui.row(a);
            btns.setGravity(Gravity.END);
            btns.addView(Ui.smallButton(a, "Сделано", Icons.CHECK, Ui.BTN_SEC, v -> {
                a.book.markSeasonTipDone(t.key, a.today());
                a.changed();
            }));
            c.addView(btns, Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        }
        return c;
    }

    static void pickCity(MainActivity a) {
        String[] names = new String[a.kb.cities.size()];
        for (int i = 0; i < names.length; i++) names[i] = a.kb.cities.get(i).name;
        Dlg.choice(a, "Город для прогноза", names, a.book.cityIdx, i -> {
            if (i == a.book.cityIdx) return;
            a.book.cityIdx = i;
            a.wx = Store.loadWeather(a, i);
            a.changed();
            a.refreshWeather();
            a.render(true);
        });
    }

    static String dayName(String iso, int i) {
        if (i == 0) return "Сегодня";
        if (i == 1) return "Завтра";
        try {
            int y = Integer.parseInt(iso.substring(0, 4)), m = Integer.parseInt(iso.substring(5, 7)), d = Integer.parseInt(iso.substring(8, 10));
            Calendar c = Calendar.getInstance();
            c.clear();
            c.set(y, m - 1, d);
            return DOW[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + d;
        } catch (Exception e) {
            return iso == null ? "" : iso;
        }
    }

    static String ago(long ms) {
        if (ms <= 0) return "давно";
        long min = (System.currentTimeMillis() - ms) / 60000;
        if (min < 1) return "только что";
        if (min < 60) return min + " мин назад";
        long h = min / 60;
        if (h < 24) return h + " ч назад";
        long d = h / 24;
        return d + " " + Fmt.plural((int) d, "день", "дня", "дней") + " назад";
    }

    /** Полоска «от минимума до максимума» относительно всей недели. */
    static final class RangeBar extends android.view.View {
        final float from, to;
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final android.graphics.RectF r = new android.graphics.RectF();

        RangeBar(android.content.Context c, float from, float to) { super(c); this.from = from; this.to = Math.max(to, from + 0.04f); }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setColor(Ui.TRACK);
            r.set(0, 0, w, h);
            cv.drawRoundRect(r, h / 2, h / 2, p);
            p.setColor(Ui.TEXT2);
            r.set(w * from, 0, w * Math.min(1f, to), h);
            cv.drawRoundRect(r, h / 2, h / 2, p);
        }
    }
}
