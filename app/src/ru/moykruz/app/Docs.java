package ru.moykruz.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Документы и фото: СТС, ПТС, ОСАГО, права, чеки, запчасти. Хранятся только на телефоне (files/docs). */
final class Docs {
    private Docs() {}

    static final String[] CATS = { "СТС", "ПТС", "ОСАГО", "Права", "Чеки", "Запчасти", "Другое" };
    static final int CAT_RECEIPT = 4;

    static final class Doc {
        String id = "", title = "", file = "", mime = "image/jpeg", date = "";
        int cat = 6;
        boolean isPdf() { return mime.contains("pdf"); }
    }

    static File dir(Context c) { File d = new File(c.getFilesDir(), "docs"); d.mkdirs(); return d; }

    static List<Doc> load(Context c) {
        List<Doc> r = new ArrayList<>();
        File f = new File(dir(c), "index.json");
        if (!f.exists()) return r;
        try {
            JSONArray a = new JSONArray(Store.readAll(new FileInputStream(f)));
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Doc d = new Doc();
                d.id = j.optString("id"); d.title = j.optString("t"); d.file = j.optString("f"); d.mime = j.optString("m", "image/jpeg");
                d.date = j.optString("d"); d.cat = Math.max(0, Math.min(CATS.length - 1, j.optInt("c", 6)));
                if (new File(dir(c), d.file).exists()) r.add(d);
            }
        } catch (Exception ignored) { }
        return r;
    }

    static void save(Context c, List<Doc> docs) {
        try {
            JSONArray a = new JSONArray();
            for (Doc d : docs) {
                JSONObject j = new JSONObject();
                j.put("id", d.id); j.put("t", d.title); j.put("f", d.file); j.put("m", d.mime); j.put("d", d.date); j.put("c", d.cat);
                a.put(j);
            }
            File tmp = new File(dir(c), "index.json.tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(a.toString(1).getBytes(StandardCharsets.UTF_8)); }
            tmp.renameTo(new File(dir(c), "index.json"));
        } catch (Exception ignored) { }
    }

    /** Добавить файл: фото уменьшается до 2400 px и поворачивается по EXIF, PDF копируется как есть. */
    static Doc add(Context c, Uri src, String mime, String title, int cat) throws Exception {
        Doc d = new Doc();
        d.id = Long.toString(System.currentTimeMillis(), 36);
        d.title = title; d.cat = cat; d.date = Fmt.dmy(java.util.Calendar.getInstance());
        boolean pdf = mime != null && mime.contains("pdf");
        d.mime = pdf ? "application/pdf" : "image/jpeg";
        d.file = d.id + (pdf ? ".pdf" : ".jpg");
        File out = new File(dir(c), d.file);
        if (pdf) {
            try (InputStream in = c.getContentResolver().openInputStream(src); OutputStream o = new FileOutputStream(out)) {
                if (in == null) throw new Exception("open");
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            }
        } else {
            Bitmap bm = decodeScaled(c, src, 2400);
            if (bm == null) throw new Exception("Не удалось открыть изображение");
            try (OutputStream o = new FileOutputStream(out)) { bm.compress(Bitmap.CompressFormat.JPEG, 85, o); }
            bm.recycle();
        }
        List<Doc> all = load(c);
        all.add(0, d);
        save(c, all);
        return d;
    }

    static void delete(Context c, Doc d) {
        List<Doc> all = load(c);
        all.removeIf(x -> x.id.equals(d.id));
        save(c, all);
        new File(dir(c), d.file).delete();
        THUMBS.remove(d.file);
    }

    static void update(Context c, Doc d) {
        List<Doc> all = load(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(d.id)) all.set(i, d);
        save(c, all);
    }

    /** Декодировать с уменьшением и поворотом по EXIF. */
    static Bitmap decodeScaled(Context c, Uri src, int maxSide) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(src)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        Bitmap bm;
        try (InputStream in = c.getContentResolver().openInputStream(src)) { bm = BitmapFactory.decodeStream(in, null, o2); }
        if (bm == null) return null;
        int rot = 0;
        try (InputStream in = c.getContentResolver().openInputStream(src)) {
            android.media.ExifInterface ex = new android.media.ExifInterface(in);
            int or = ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
            rot = or == 6 ? 90 : or == 3 ? 180 : or == 8 ? 270 : 0;
        } catch (Exception ignored) { }
        float scale = Math.min(1f, (float) maxSide / Math.max(bm.getWidth(), bm.getHeight()));
        if (rot != 0 || scale < 1f) {
            Matrix m = new Matrix();
            m.postScale(scale, scale);
            m.postRotate(rot);
            Bitmap r = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            if (r != bm) bm.recycle();
            bm = r;
        }
        return bm;
    }

    static final Map<String, Bitmap> THUMBS = new HashMap<>();

    static Bitmap thumb(Context c, Doc d) {
        Bitmap b = THUMBS.get(d.file);
        if (b != null) return b;
        File f = new File(dir(c), d.file);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 480) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        b = BitmapFactory.decodeFile(f.getPath(), o2);
        if (b != null) THUMBS.put(d.file, b);
        return b;
    }

    static Uri uri(Doc d) { return Uri.parse("content://" + ShareProvider.AUTHORITY + "/docs/" + d.file); }

    // ------------------------------------------------------------------ экран

    static int filter = -1;   // -1 — все

    static void build(MainActivity a, LinearLayout body) {
        List<Doc> all = load(a);
        LinearLayout btns = Ui.row(a);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        btns.addView(Ui.button(a, "Камера", Icons.CAMERA, Ui.BTN_PRI, v -> a.captureDoc(Math.max(filter, -1))), l1);
        btns.addView(Ui.button(a, "Из галереи", Icons.IMAGE, Ui.BTN_SEC, v -> a.pickDoc(Math.max(filter, -1))), l2);
        a.add(body, btns, 6);

        LinearLayout chips = Ui.row(a);
        int[] counts = new int[CATS.length];
        for (Doc d : all) counts[d.cat]++;
        chips.addView(Ui.chip(a, "Все · " + all.size(), filter < 0, v -> { filter = -1; a.render(false); }), Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
        for (int i = 0; i < CATS.length; i++) {
            final int k = i;
            chips.addView(Ui.chip(a, CATS[i] + (counts[i] > 0 ? " · " + counts[i] : ""), filter == i, v -> { filter = k; a.render(false); }),
                    Ui.margins(Ui.lpWrap(), 0, 0, 8, 0));
        }
        a.add(body, Ui.hscroll(a, chips), 12);

        List<Doc> list = new ArrayList<>();
        for (Doc d : all) if (filter < 0 || d.cat == filter) list.add(d);
        if (list.isEmpty()) {
            a.add(body, a.empty(Icons.IMAGE, filter < 0 ? "Документов пока нет" : "В «" + CATS[filter] + "» пусто",
                    "Сфотографируйте СТС, полис ОСАГО, чеки и коробки от запчастей — всё будет под рукой, даже без интернета. PDF-полис тоже можно добавить из файлов."), 12);
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < list.size(); i++) {
            if (i % 2 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); a.add(body, row, 10); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i % 2 == 0 ? 0 : Ui.dp(5), 0, i % 2 == 0 ? Ui.dp(5) : 0, 0);
            row.addView(tile(a, list.get(i)), lp);
        }
        if (list.size() % 2 == 1) row.addView(new android.view.View(a), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView foot = Ui.small(a, "Фото хранятся только на этом телефоне и не попадают в файл обмена с ПК. Нажмите — открыть, ⋮ — переименовать, поделиться или удалить.");
        foot.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, foot, 14);
    }

    static LinearLayout tile(MainActivity a, Doc d) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.round(Ui.CARD, Ui.BORDER, 16));
        c.setClipToOutline(true);
        FrameLayout img = new FrameLayout(a);
        img.setBackgroundColor(Ui.FIELD);
        if (d.isPdf()) {
            LinearLayout pl = Ui.col(a);
            pl.setGravity(Gravity.CENTER);
            pl.addView(Ui.icon(a, Icons.DOC, 40, Ui.TEXT2));
            pl.addView(Ui.text(a, "PDF", 13, Ui.TEXT2, true));
            img.addView(pl, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap b = thumb(a, d);
            if (b != null) iv.setImageBitmap(b);
            img.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        c.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(118)));
        LinearLayout bottom = Ui.row(a);
        bottom.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(2), Ui.dp(8));
        LinearLayout tx = Ui.col(a);
        tx.addView(Ui.oneLine(Ui.text(a, d.title.isEmpty() ? CATS[d.cat] : d.title, 14, Ui.TEXT, true)));
        tx.addView(Ui.oneLine(Ui.small(a, CATS[d.cat] + " · " + d.date)));
        bottom.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout more = Ui.iconButton(a, Icons.MORE, "Действия", v -> edit(a, d));
        more.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
        bottom.addView(more);
        c.addView(bottom);
        img.setOnClickListener(v -> open(a, d));
        return c;
    }

    static void open(MainActivity a, Doc d) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri(d), d.mime);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivity(i);
        } catch (Exception e) {
            if (d.isPdf()) { Dlg.toast(a, "Нет приложения для PDF"); return; }
            // своя простая просмотрщица
            ImageView iv = new ImageView(a);
            iv.setAdjustViewBounds(true);
            iv.setImageBitmap(BitmapFactory.decodeFile(new File(dir(a), d.file).getPath()));
            Dlg.show(Dlg.builder(a).setView(iv).setPositiveButton("Закрыть", null).create());
        }
    }

    static void share(MainActivity a, Doc d) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(d.mime);
        i.putExtra(Intent.EXTRA_STREAM, uri(d));
        i.setClipData(android.content.ClipData.newRawUri(d.title, uri(d)));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        a.startActivity(Intent.createChooser(i, "Отправить: " + d.title));
    }

    static LinearLayout catChips(MainActivity a, int[] sel) {
        LinearLayout ch = Ui.row(a);
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            ch.removeAllViews();
            for (int k = 0; k < CATS.length; k++) {
                final int kk = k;
                ch.addView(Ui.chip(a, CATS[k], sel[0] == k, v -> { sel[0] = kk; draw[0].run(); }), Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
            }
        };
        draw[0].run();
        return ch;
    }

    static void edit(MainActivity a, Doc d) {
        int[] sel = { d.cat };
        LinearLayout extra = Ui.col(a);
        extra.addView(Ui.hscroll(a, catChips(a, sel)));
        extra.addView(Ui.smallButton(a, "Поделиться", Icons.SHARE, Ui.BTN_SEC, v -> share(a, d)), Ui.margins(Ui.lpWrap(), 0, 10, 0, 0));
        Dlg.form(a, "Документ", null, new Dlg.Field[] { new Dlg.Field("Название", d.title, Dlg.TXT) }, "Сохранить", extra, v -> {
            d.title = v[0]; d.cat = sel[0];
            update(a, d);
            a.render(true);
            return true;
        }, "Удалить", () -> Dlg.confirm(a, "Удалить документ?", d.title, "Удалить", true, () -> { delete(a, d); a.render(true); }));
    }

    /** После съёмки или выбора файла: название и раздел. */
    static void askAndAdd(MainActivity a, Uri src, String mime, int presetCat) {
        int[] sel = { presetCat >= 0 ? presetCat : 0 };
        LinearLayout extra = Ui.col(a);
        extra.addView(Ui.hscroll(a, catChips(a, sel)));
        Dlg.form(a, "Новый документ", "Выберите раздел и при желании подпишите.",
                new Dlg.Field[] { new Dlg.Field("Название", "", Dlg.TXT, "например: полис до 05.12.2027") }, "Сохранить", extra, v -> {
                    try {
                        Doc d = add(a, src, mime, v[0].isEmpty() ? CATS[sel[0]] : v[0], sel[0]);
                        filter = -1;
                        Dlg.toast(a, "Сохранено: " + d.title);
                        a.render(false);
                    } catch (Exception e) {
                        Dlg.toast(a, "Не удалось сохранить: " + e.getMessage());
                    }
                    return true;
                }, null, null);
    }
}
