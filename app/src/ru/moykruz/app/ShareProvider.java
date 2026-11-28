package ru.moykruz.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Минимальный провайдер: отдаёт файлы из cacheDir/share только на чтение (для «Отправить файл на ПК»). */
public class ShareProvider extends ContentProvider {
    public static final String AUTHORITY = "ru.moykruz.app.share";

    @Override public boolean onCreate() { return true; }

    /** content://…/имя — cache/share; …/docs/имя — files/docs (чтение); …/cap/имя — cache/cap (камера пишет снимок). */
    File fileFor(Uri uri, boolean create) throws FileNotFoundException {
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.isEmpty()) throw new FileNotFoundException();
        String name = seg.get(seg.size() - 1);
        if (name.contains("/") || name.contains("..")) throw new FileNotFoundException();
        String area = seg.size() > 1 ? seg.get(0) : "share";
        File dir;
        switch (area) {
            case "docs": dir = new File(getContext().getFilesDir(), "docs"); break;
            case "cap": dir = new File(getContext().getCacheDir(), "cap"); break;
            default: dir = new File(getContext().getCacheDir(), "share");
        }
        File f = new File(dir, name);
        if (create) { dir.mkdirs(); return f; }
        if (!f.isFile()) throw new FileNotFoundException(name);
        return f;
    }

    File fileFor(Uri uri) throws FileNotFoundException { return fileFor(uri, false); }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        boolean write = mode != null && mode.contains("w");
        java.util.List<String> seg = uri.getPathSegments();
        boolean cap = seg.size() > 1 && "cap".equals(seg.get(0));
        if (write && !cap) throw new SecurityException("read-only");
        if (write) return ParcelFileDescriptor.open(fileFor(uri, true), ParcelFileDescriptor.parseMode(mode));
        return ParcelFileDescriptor.open(fileFor(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String sel, String[] args, String sort) {
        File f;
        try { f = fileFor(uri); } catch (FileNotFoundException e) { return null; }
        String[] cols = projection != null ? projection : new String[] { OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE };
        MatrixCursor c = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
        }
        c.addRow(row);
        return c;
    }

    @Override public String getType(Uri uri) {
        String n = uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment().toLowerCase();
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".pdf")) return "application/pdf";
        if (n.endsWith(".xlsx")) return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        if (n.endsWith(".csv")) return "text/csv";
        return "application/json";
    }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
