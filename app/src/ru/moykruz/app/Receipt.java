package ru.moykruz.app;

import android.graphics.Bitmap;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** QR-код кассового чека (ФНС): t=20261127T1530&s=2500.00&fn=…&i=…&fp=…&n=1 → дата, время, сумма. */
public final class Receipt {
    private Receipt() {}

    public static final class Info {
        public String date = "", time = "";
        public double sum;
        public int opType = 1;   // 1 приход, 2 возврат прихода
        String raw = "";
    }

    /** Разбор строки из QR. null — это не кассовый чек. */
    public static Info parse(String qr) {
        if (qr == null) return null;
        String s = qr.trim();
        int q = s.indexOf('?');
        if (q >= 0 && s.indexOf("t=") > q) s = s.substring(q + 1);   // ссылки вида https://…/?t=…
        Info r = new Info();
        r.raw = qr;
        boolean hasT = false, hasS = false;
        for (String part : s.split("&")) {
            int e = part.indexOf('=');
            if (e <= 0) continue;
            String k = part.substring(0, e).trim().toLowerCase(), v = part.substring(e + 1).trim();
            try {
                switch (k) {
                    case "t":
                        // 20261127T1530 или 20261127T153000
                        if (v.length() >= 8) {
                            int y = Integer.parseInt(v.substring(0, 4)), m = Integer.parseInt(v.substring(4, 6)), d = Integer.parseInt(v.substring(6, 8));
                            if (y < 2000 || m < 1 || m > 12 || d < 1 || d > 31) return null;
                            r.date = Fmt.dmy(d, m, y);
                            int ti = v.indexOf('T');
                            if (ti < 0) ti = v.indexOf('t');
                            if (ti > 0 && v.length() >= ti + 5) r.time = v.substring(ti + 1, ti + 3) + ":" + v.substring(ti + 3, ti + 5);
                            hasT = true;
                        }
                        break;
                    case "s":
                        r.sum = Double.parseDouble(v.replace(',', '.'));
                        hasS = r.sum > 0;
                        break;
                    case "n":
                        r.opType = Integer.parseInt(v);
                        break;
                    default:
                }
            } catch (Exception ignored) {
                return null;
            }
        }
        return hasT && hasS ? r : null;
    }

    /** Найти QR на фото. Пробуем несколько масштабов и два бинаризатора — фото чеков бывают мелкие и с бликами. */
    static String decode(Bitmap src) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        int max = Math.max(src.getWidth(), src.getHeight());
        int[] sizes = { 1600, 1100, 2400, 800 };
        for (int target : sizes) {
            if (target > max && target != sizes[0]) continue;
            Bitmap bm = src;
            if (max > target) {
                float k = (float) target / max;
                bm = Bitmap.createScaledBitmap(src, Math.max(1, Math.round(src.getWidth() * k)), Math.max(1, Math.round(src.getHeight() * k)), true);
            }
            String r = tryDecode(bm, hints);
            if (bm != src) bm.recycle();
            if (r != null) return r;
        }
        return null;
    }

    static String tryDecode(Bitmap bm, Map<DecodeHintType, Object> hints) {
        int w = bm.getWidth(), h = bm.getHeight();
        int[] px = new int[w * h];
        bm.getPixels(px, 0, w, 0, 0, w, h);
        return tryDecode(w, h, px, hints);
    }

    public static String tryDecode(int w, int h, int[] px, Map<DecodeHintType, Object> hints) {
        LuminanceSource src = new RGBLuminanceSource(w, h, px);
        MultiFormatReader reader = new MultiFormatReader();
        reader.setHints(hints);
        for (int pass = 0; pass < 3; pass++) {
            try {
                BinaryBitmap bb = pass == 1 ? new BinaryBitmap(new GlobalHistogramBinarizer(src))
                        : new BinaryBitmap(new HybridBinarizer(pass == 2 ? src.invert() : src));
                Result r = reader.decodeWithState(bb);
                if (r != null && r.getText() != null) return r.getText();
            } catch (Exception ignored) {
            } finally {
                reader.reset();
            }
        }
        return null;
    }
}
