package ru.moykruz.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Хранение: cruze_owner_data.json во внутренней памяти приложения (+ резервная копия), настройки — SharedPreferences. */
public final class Store {
    private Store() {}

    public static final String FILE = "cruze_owner_data.json";
    public static final String BACKUP = "cruze_owner_data.bak.json";

    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("moykruz", Context.MODE_PRIVATE); }

    public static String readAll(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 8 * 1024 * 1024) throw new Exception("Файл слишком большой");
            }
            String s = new String(out.toByteArray(), StandardCharsets.UTF_8);
            if (s.startsWith("\uFEFF")) s = s.substring(1);
            return s;
        } finally {
            in.close();
        }
    }

    /** Загрузка книжки; при повреждённом файле — из резервной копии; если нет ничего — пустая книжка (по умолчанию 1.8 / АКПП / Москва). */
    public static OwnerBook load(Context c) {
        flush();
        for (String name : new String[] { FILE, BACKUP }) {
            File f = new File(c.getFilesDir(), name);
            if (!f.exists()) continue;
            try {
                return OwnerBook.fromJson(readAll(new FileInputStream(f)));
            } catch (Exception ignored) { }
        }
        return new OwnerBook();
    }

    /** Атомарная запись: сначала во временный файл, прошлую версию — в резерв. */
    public static boolean save(Context c, OwnerBook b) {
        try {
            GEN.incrementAndGet();   // отменить ожидающие фоновые записи — эта свежее
            boolean ok = writeAtomic(c, b.toJson().getBytes(StandardCharsets.UTF_8));
            noteOdometer(c, b.realOdometerKm);
            try { Widget.updateAll(c, b); } catch (Throwable ignored) { }
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- фоновая запись: JSON собираем сразу (снимок данных), на диск пишем в отдельном потоке ----

    private static final java.util.concurrent.ExecutorService IO = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "store-io");
        t.setDaemon(true);
        return t;
    });
    private static final java.util.concurrent.atomic.AtomicLong GEN = new java.util.concurrent.atomic.AtomicLong();
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    /** Сохранение без задержки интерфейса. Устаревшие записи (если успели нажать ещё раз) пропускаются. */
    public static void saveAsync(Context c, OwnerBook b) {
        final Context app = c.getApplicationContext();
        final byte[] data = b.toJson().getBytes(StandardCharsets.UTF_8);
        final long gen = GEN.incrementAndGet();
        noteOdometer(app, b.realOdometerKm);
        IO.execute(() -> {
            if (gen != GEN.get()) return;          // есть более свежий снимок — запишет он
            writeAtomic(app, data);
            MAIN.post(() -> { try { Widget.updateAll(app, b); } catch (Throwable ignored) { } });
        });
    }

    /** Дождаться фоновой записи (перед чтением файла, выгрузкой, копией). */
    public static void flush() {
        try { IO.submit(() -> { }).get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) { }
    }

    static synchronized boolean writeAtomic(Context c, byte[] data) {
        try {
            File dir = c.getFilesDir();
            File tmp = new File(dir, FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
                out.getFD().sync();
            }
            File cur = new File(dir, FILE);
            if (cur.exists()) {
                File bak = new File(dir, BACKUP);
                if (bak.exists()) bak.delete();
                cur.renameTo(bak);
            }
            return tmp.renameTo(cur);
        } catch (Exception e) {
            return false;
        }
    }

    /** Запомнить, когда пробег последний раз менялся (для оценки и еженедельного вопроса «какой сейчас пробег?»). */
    static void noteOdometer(Context c, int km) {
        SharedPreferences p = prefs(c);
        int old = p.getInt("odo_val", -1);
        if (old != km) p.edit().putInt("odo_val", km).putLong("odo_at", System.currentTimeMillis())
                .putInt("odo_prev", old).putLong("odo_prev_at", p.getLong("odo_at", 0)).apply();
    }

    static long odometerAt(Context c) { return prefs(c).getLong("odo_at", 0); }

    /** Оценка текущего пробега по среднему за день. 0 — оценивать не по чему или пробег свежий. */
    static int estimateOdometer(Context c, OwnerBook b, java.util.Calendar today) {
        long at = odometerAt(c);
        if (b.realOdometerKm <= 0 || at <= 0) return 0;
        double perDay = b.kmPerDay(today);
        long days = (System.currentTimeMillis() - at) / 86_400_000L;
        if (perDay <= 0 || days < 5) return 0;
        int est = (int) (Math.round((b.realOdometerKm + perDay * days) / 100.0) * 100);
        return est - b.realOdometerKm >= 100 ? est : 0;
    }

    /** Данные сохранены не главным окном (быстрые окна, сканер, уведомление) — главное перечитает их при возврате. */
    public static void markExternal(Context c) { prefs(c).edit().putLong("ext_rev", System.nanoTime()).commit(); }
    public static long externalRev(Context c) { return prefs(c).getLong("ext_rev", 0); }

    // ---- кэш прогноза, чтобы погода показывалась и без сети ----

    public static void saveWeather(Context c, int cityIdx, String json, long at) {
        prefs(c).edit().putString("wx_json", json).putLong("wx_at", at).putInt("wx_city", cityIdx).apply();
    }

    public static Weather loadWeather(Context c, int cityIdx) {
        SharedPreferences p = prefs(c);
        if (p.getInt("wx_city", -1) != cityIdx) return null;
        String js = p.getString("wx_json", null);
        return js == null ? null : Weather.parse(js, p.getLong("wx_at", 0));
    }
}
