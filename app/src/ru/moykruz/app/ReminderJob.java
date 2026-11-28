package ru.moykruz.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Раз в сутки: срочные замены по пробегу, ОСАГО и сезонные дела — уведомлением. */
public class ReminderJob extends JobService {
    static final int JOB_ID = 7301;
    static final String CHANNEL = "reminders";
    static final long REPEAT_MS = 3L * 24 * 3600 * 1000;   // одно и то же — не чаще раза в 3 дня

    static boolean enabled(Context c) { return Store.prefs(c).getBoolean("notif_on", true); }

    static void setEnabled(Context c, boolean on) {
        Store.prefs(c).edit().putBoolean("notif_on", on).apply();
        schedule(c);
    }

    static void schedule(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (!enabled(c)) { js.cancel(JOB_ID); return; }
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_ID) return;   // уже запланировано
        JobInfo.Builder b = new JobInfo.Builder(JOB_ID, new ComponentName(c, ReminderJob.class))
                .setPeriodic(24L * 3600 * 1000)
                .setPersisted(true);
        try { js.schedule(b.build()); } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                // освежить прогноз, чтобы советы про резину и омывайку были по актуальной погоде
                OwnerBook b = Store.load(app);
                try {
                    Kb kb = new Kb(Store.readAll(app.getAssets().open("kb.json")));
                    int ci = b.cityIdx < kb.cities.size() ? b.cityIdx : 0;
                    Weather old = Store.loadWeather(app, ci);
                    if (old == null || System.currentTimeMillis() - old.fetchedAtMs > 6 * 3600 * 1000L) {
                        Kb.City city = kb.cities.get(ci);
                        String js = Weather.download(city.lat, city.lon);
                        long now = System.currentTimeMillis();
                        if (Weather.parse(js, now) != null) Store.saveWeather(app, ci, js, now);
                    }
                } catch (Exception ignored) { }
                runCheck(app, false);
                try { Backup.weeklyIfDue(app); } catch (Throwable ignored) { }
                try { Widget.updateAll(app, Store.load(app)); } catch (Throwable ignored) { }
            } catch (Exception ignored) {
            } finally {
                jobFinished(params, false);
            }
        }, "reminders").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }

    /** Проверить и показать уведомления. force — игнорировать паузу «раз в 3 дня». Возвращает число показанных. */
    static int runCheck(Context c, boolean force) {
        if (!enabled(c)) return 0;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return 0;
        if (Build.VERSION.SDK_INT >= 24 && !nm.areNotificationsEnabled()) return 0;
        ensureChannel(c, nm);

        OwnerBook b = Store.load(c);
        Calendar today = Calendar.getInstance();
        List<String[]> items = new ArrayList<>();   // key, title, text
        for (OwnerBook.Reminder r : b.reminders(today))
            if (r.severity >= 2) items.add(new String[] { "r_" + r.key, r.title, r.text });
        Weather wx = Store.loadWeather(c, b.cityIdx);
        for (Weather.Tip t : Weather.seasonTips(wx, b, today, false))
            if (t.severity >= 2 && !Agenda.tireTipAlreadyDone(b, t.key)) items.add(new String[] { "t_" + t.key, t.title, t.text });
        // напоминания по датам: за месяц — один раз, с двух недель — каждые 3 дня, в день срока и после
        for (OwnerBook.DateRem d : b.dates) {
            int dl = Fmt.daysUntil(d.date, today);
            if (dl == Integer.MIN_VALUE) continue;
            String when = dl < 0 ? "срок прошёл " + Fmt.days(-dl) + " назад" : dl == 0 ? "сегодня" : "через " + Fmt.days(dl) + " (" + d.date + ")";
            String text = d.title + ": " + when + "." + (d.note.isEmpty() ? "" : " " + d.note);
            if (dl == 30) items.add(new String[] { "d30_" + d.id + "_" + d.date, d.title + " — через месяц", text });
            else if (dl <= 14) items.add(new String[] { "d_" + d.id, dl <= 0 ? d.title + (dl < 0 ? " — просрочено" : " — сегодня") : d.title, text });
        }
        // шины: протектор ниже нормы
        OwnerBook.TireSet ts = b.mountedTire();
        if (ts != null && ts.tread > 0 && ts.tread < OwnerBook.tireMin(ts))
            items.add(new String[] { "x_tread", "Протектор ниже нормы", "Остаток " + Fmt.d1(ts.tread) + " мм при минимуме " + Fmt.d1(OwnerBook.tireMin(ts))
                    + " мм. Изношенные шины хуже тормозят, особенно на мокром и снегу, — пора менять комплект." });

        SharedPreferences p = Store.prefs(c);
        SharedPreferences.Editor ed = p.edit();
        long now = System.currentTimeMillis();
        int shown = 0;
        for (String[] it : items) {
            String pk = "nshown_" + it[0];
            if (!force && now - p.getLong(pk, 0) < (it[0].startsWith("d30_") ? 400L * 86_400_000L : REPEAT_MS)) continue;
            nm.notify(it[0].hashCode(), build(c, it[1], it[2]));
            ed.putLong(pk, now);
            shown++;
        }
        ed.apply();
        if (askOdometer(c, nm, b, today, force)) shown++;
        return shown;
    }

    static final long WEEK_MS = 7L * 24 * 3600 * 1000;

    /** Раз в неделю, если пробег не обновлялся: «Какой сейчас пробег?» с полем ввода прямо в уведомлении. */
    static boolean askOdometer(Context c, NotificationManager nm, OwnerBook b, Calendar today, boolean force) {
        SharedPreferences p = Store.prefs(c);
        long now = System.currentTimeMillis();
        long at = Store.odometerAt(c);
        if (b.realOdometerKm <= 0) return false;
        if (!force && (now - at < WEEK_MS || now - p.getLong("nshown_odo", 0) < WEEK_MS)) return false;
        int est = Store.estimateOdometer(c, b, today);
        long days = at > 0 ? (now - at) / 86_400_000L : 0;
        String text = "Последний раз: " + Fmt.km(b.realOdometerKm) + (days > 0 ? ", " + Fmt.days((int) days) + " назад" : "")
                + (est > 0 ? ". По оценке сейчас ≈ " + Fmt.km(est) : "") + ". Без свежего пробега напоминания о ТО запаздывают.";
        Notification.Builder nb = builder(c, "Какой сейчас пробег?", text);
        Intent in = new Intent(c, OdoReceiver.class).setAction(OdoReceiver.ACT_INPUT);
        int mut = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        PendingIntent pi = PendingIntent.getBroadcast(c, 21, in, mut | PendingIntent.FLAG_UPDATE_CURRENT);
        android.app.RemoteInput ri = new android.app.RemoteInput.Builder(OdoReceiver.KEY_ODO).setLabel("Пробег, км").build();
        nb.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_notif), "Ввести пробег", pi)
                .addRemoteInput(ri).build());
        if (est > 0) {
            Intent acc = new Intent(c, OdoReceiver.class).setAction(OdoReceiver.ACT_ACCEPT).putExtra(OdoReceiver.EXTRA_EST, est);
            PendingIntent pa = PendingIntent.getBroadcast(c, 22, acc, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            nb.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_notif), "≈ " + Fmt.num(est) + " — верно", pa).build());
        }
        Intent open = new Intent(c, MainActivity.class).setAction(MainActivity.ACT_ODO)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        nb.setContentIntent(PendingIntent.getActivity(c, 23, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        nm.notify(OdoReceiver.NOTIF_ID, nb.build());
        p.edit().putLong("nshown_odo", now).apply();
        return true;
    }

    static void ensureChannel(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Напоминания о ТО и ОСАГО", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Замена масла и других жидкостей по пробегу, окончание ОСАГО, сезонные дела");
        nm.createNotificationChannel(ch);
    }

    static Notification build(Context c, String title, String text) { return builder(c, title, text).build(); }

    @SuppressWarnings("deprecation")
    static Notification.Builder builder(Context c, String title, String text) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) ensureChannel(c, nm);
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
        nb.setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setColor(0xFF2B2F36)
                .setContentIntent(pi)
                .setAutoCancel(true);
        return nb;
    }
}
