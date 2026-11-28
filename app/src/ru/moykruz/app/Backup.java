package ru.moykruz.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Автокопия файла данных в «Загрузки/MoyKruz» раз в неделю. Хранятся 5 последних копий. */
final class Backup {
    private Backup() {}

    static final String SUBDIR = "MoyKruz";
    static final int KEEP = 5;
    static final long WEEK_MS = 7L * 24 * 3600 * 1000;

    static boolean enabled(Context c) { return Store.prefs(c).getBoolean("backup_on", true); }
    static void setEnabled(Context c, boolean on) { Store.prefs(c).edit().putBoolean("backup_on", on).apply(); }
    static long lastAt(Context c) { return Store.prefs(c).getLong("backup_at", 0); }
    static String lastWhere(Context c) { return Store.prefs(c).getString("backup_where", ""); }

    /** До Android 10 для записи в общие «Загрузки» нужно разрешение. */
    static boolean needsPermission(Context c) {
        return Build.VERSION.SDK_INT < 29 && c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED;
    }

    static void weeklyIfDue(Context c) {
        if (!enabled(c)) return;
        if (System.currentTimeMillis() - lastAt(c) < WEEK_MS) return;
        OwnerBook b = Store.load(c);
        if (b.expenses.isEmpty() && b.realOdometerKm <= 0) return;   // пустую книжку не копируем
        runNow(c, b);
    }

    /** Сделать копию сейчас. Возвращает текст «куда сохранено» или null при ошибке. */
    static String runNow(Context c, OwnerBook b) {
        Calendar t = Calendar.getInstance();
        String name = String.format(Locale.US, "cruze_backup_%04d-%02d-%02d.json", t.get(Calendar.YEAR), t.get(Calendar.MONTH) + 1, t.get(Calendar.DAY_OF_MONTH));
        byte[] data = b.toJson().getBytes(StandardCharsets.UTF_8);
        String where;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                where = writeMediaStore(c, name, data);
            } else {
                File dir = needsPermission(c)
                        ? new File(c.getExternalFilesDir(null), "backup")
                        : new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIR);
                dir.mkdirs();
                try (FileOutputStream out = new FileOutputStream(new File(dir, name))) { out.write(data); }
                File[] old = dir.listFiles((d, n) -> n.startsWith("cruze_backup_") && n.endsWith(".json"));
                if (old != null && old.length > KEEP) {
                    java.util.Arrays.sort(old, (x, y) -> y.getName().compareTo(x.getName()));
                    for (int i = KEEP; i < old.length; i++) old[i].delete();
                }
                where = needsPermission(c) ? "Android/data/ru.moykruz.app/files/backup" : "Загрузки/" + SUBDIR;
            }
        } catch (Exception e) {
            return null;
        }
        Store.prefs(c).edit().putLong("backup_at", System.currentTimeMillis()).putString("backup_where", where + "/" + name).apply();
        return where + "/" + name;
    }

    static String writeMediaStore(Context c, String name, byte[] data) throws Exception {
        ContentResolver cr = c.getContentResolver();
        Uri coll = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        String rel = Environment.DIRECTORY_DOWNLOADS + "/" + SUBDIR + "/";
        // свои прежние копии: та же дата — перезаписываем, лишние старые — удаляем
        List<long[]> own = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try (Cursor cur = cr.query(coll, new String[] { MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME },
                MediaStore.MediaColumns.RELATIVE_PATH + "=?", new String[] { rel }, MediaStore.MediaColumns.DISPLAY_NAME + " DESC")) {
            while (cur != null && cur.moveToNext()) {
                String n = cur.getString(1);
                if (n == null || !n.startsWith("cruze_backup_")) continue;
                own.add(new long[] { cur.getLong(0) });
                names.add(n);
            }
        } catch (Exception ignored) { }
        int kept = 1;
        for (int i = 0; i < own.size(); i++) {
            Uri u = android.content.ContentUris.withAppendedId(coll, own.get(i)[0]);
            if (names.get(i).equals(name) || kept >= KEEP) {
                try { cr.delete(u, null, null); } catch (Exception ignored) { }
            } else kept++;
        }
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, rel);
        Uri u = cr.insert(coll, v);
        if (u == null) throw new Exception("insert");
        try (OutputStream out = cr.openOutputStream(u, "wt")) {
            if (out == null) throw new Exception("open");
            out.write(data);
        }
        return "Загрузки/" + SUBDIR;
    }
}
