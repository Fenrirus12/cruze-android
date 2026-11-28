package ru.moykruz.app;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Векторные иконки в стиле ПК-версии: тонкие линии на сетке 24×24, рисуются кодом (никаких файлов). */
public final class Icons extends Drawable {
    public static final int BOOK = 1, WALLET = 2, CHART = 3, LIBRARY = 4, CLOUD = 5, SEARCH = 6, SETTINGS = 7, BACK = 8,
            PLUS = 9, CHECK = 10, PENCIL = 11, TRASH = 12, COPY = 13, SHARE = 14, FUEL = 15, WRENCH = 16, BOX = 17,
            GAUGE = 18, SHIELD = 19, CAR = 20, USER = 21, ALERT = 22, SNOW = 23, SUN = 24, RAIN = 25, TOOLS = 26, TAG = 27,
            CHEV_R = 28, CHEV_L = 29, CLOSE = 30, BELL = 31, SYNC = 32, INFO = 33, BATTERY = 34, DROP = 35, THERMO = 36,
            CALENDAR = 37, ENGINE = 38, GEAR = 39, DOC = 40, PIN = 41, PARTLY = 42, FOG = 43, STORM = 44, CLOCK = 45,
            REFRESH = 46, DOWNLOAD = 47, UPLOAD = 48, PLATE = 49, FAN = 50, MORE = 51,
            QR = 52, CAMERA = 53, IMAGE = 54, TABLE = 55, HISTORY = 56, MIC = 57, ROUTE = 58, CART = 59, LIST = 60, TIRE = 61, FLASH = 62;

    private final int id;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    public Icons(int id, int color) {
        this.id = id;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    private void line(Canvas c, float x1, float y1, float x2, float y2) { c.drawLine(x1, y1, x2, y2, p); }
    private void rr(Canvas c, float l, float t, float rt, float b, float rad) { r.set(l, t, rt, b); c.drawRoundRect(r, rad, rad, p); }
    private void circle(Canvas c, float x, float y, float rad) { c.drawCircle(x, y, rad, p); }
    private void dot(Canvas c, float x, float y, float rad) {
        Paint.Style st = p.getStyle(); p.setStyle(Paint.Style.FILL); c.drawCircle(x, y, rad, p); p.setStyle(st);
    }
    private void arc(Canvas c, float cx, float cy, float rad, float start, float sweep) {
        r.set(cx - rad, cy - rad, cx + rad, cy + rad); c.drawArc(r, start, sweep, false, p);
    }
    private Path poly(float... xy) {
        path.reset(); path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        return path;
    }
    private void cloud(Canvas c, float dy) {
        path.reset();
        path.moveTo(7f, 17f + dy);
        path.cubicTo(4.2f, 17f + dy, 3f, 15.2f, 3.3f, 13.4f + dy);
        path.cubicTo(3.6f, 11.6f + dy, 5.2f, 10.6f + dy, 6.7f, 10.8f + dy);
        path.cubicTo(7.3f, 7.9f + dy, 9.6f, 6.4f + dy, 12f, 6.5f + dy);
        path.cubicTo(14.9f, 6.6f + dy, 16.8f, 8.6f + dy, 17.2f, 10.9f + dy);
        path.cubicTo(19.4f, 10.9f + dy, 21f, 12.5f + dy, 21f, 14.2f + dy);
        path.cubicTo(21f, 15.9f + dy, 19.6f, 17f + dy, 17.8f, 17f + dy);
        path.close();
        c.drawPath(path, p);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        int save = c.save();
        c.translate(b.left + (b.width() - 24 * s) / 2f, b.top + (b.height() - 24 * s) / 2f);
        c.scale(s, s);
        p.setStrokeWidth(1.7f);
        switch (id) {
            case BOOK:
                rr(c, 5, 3, 19, 21, 2); line(c, 9, 3, 9, 21); line(c, 12, 8, 16, 8); line(c, 12, 11.5f, 16, 11.5f); break;
            case WALLET:
                rr(c, 3, 6, 21, 19, 2.5f); line(c, 3, 9.5f, 17, 9.5f); dot(c, 16.5f, 13.5f, 1.2f);
                c.drawPath(poly(6, 6, 15, 3.5f, 16.5f, 6), p); break;
            case CHART:
                line(c, 4, 20, 20, 20); rr(c, 5.5f, 12, 8.5f, 20, 0.8f); rr(c, 10.5f, 6, 13.5f, 20, 0.8f); rr(c, 15.5f, 9, 18.5f, 20, 0.8f); break;
            case LIBRARY:
                rr(c, 4, 4, 9, 20, 1.2f); rr(c, 10, 4, 14, 20, 1.2f);
                c.drawPath(poly(15.2f, 5.2f, 19, 4.2f, 21.6f, 18.6f, 17.8f, 19.6f, 15.2f, 5.2f), p); break;
            case CLOUD: cloud(c, 0); break;
            case SEARCH: circle(c, 10.5f, 10.5f, 6.5f); line(c, 15.3f, 15.3f, 20.5f, 20.5f); break;
            case SETTINGS:
                line(c, 4, 7, 20, 7); line(c, 4, 12, 20, 12); line(c, 4, 17, 20, 17);
                dot(c, 9, 7, 2.2f); dot(c, 15, 12, 2.2f); dot(c, 8, 17, 2.2f); break;
            case QR:
                rr(c, 3.5f, 3.5f, 10, 10, 1.2f); rr(c, 14, 3.5f, 20.5f, 10, 1.2f); rr(c, 3.5f, 14, 10, 20.5f, 1.2f);
                dot(c, 6.75f, 6.75f, 1.1f); dot(c, 17.25f, 6.75f, 1.1f); dot(c, 6.75f, 17.25f, 1.1f);
                line(c, 14, 14, 14, 16.5f); line(c, 17, 14, 20.5f, 14); line(c, 17, 17.2f, 17, 20.5f); line(c, 20.5f, 17.5f, 20.5f, 20.5f); line(c, 14, 20.5f, 14, 20.4f); break;
            case CAMERA:
                c.drawPath(poly(3, 8, 3, 19, 21, 19, 21, 8, 16.5f, 8, 15, 5, 9, 5, 7.5f, 8, 3, 8), p); circle(c, 12, 13, 3.6f); break;
            case IMAGE:
                rr(c, 3, 4.5f, 21, 19.5f, 2); circle(c, 8.5f, 9.5f, 1.6f); c.drawPath(poly(3.5f, 17.5f, 9, 12.5f, 13, 16, 16, 13, 20.5f, 17), p); break;
            case TABLE:
                rr(c, 3.5f, 4, 20.5f, 20, 2); line(c, 3.5f, 9, 20.5f, 9); line(c, 3.5f, 14.5f, 20.5f, 14.5f); line(c, 10, 4, 10, 20); break;
            case HISTORY:
                arc(c, 12, 12, 8.5f, 200, 300); c.drawPath(poly(3, 7.5f, 4.3f, 11.4f, 8, 10), p); c.drawPath(poly(12, 7.5f, 12, 12, 15, 14), p); break;
            case MORE: dot(c, 12, 5.5f, 1.6f); dot(c, 12, 12, 1.6f); dot(c, 12, 18.5f, 1.6f); break;
            case BACK: line(c, 20, 12, 4.5f, 12); c.drawPath(poly(10.5f, 6, 4.5f, 12, 10.5f, 18), p); break;
            case PLUS: line(c, 12, 5, 12, 19); line(c, 5, 12, 19, 12); break;
            case CHECK: p.setStrokeWidth(2f); c.drawPath(poly(5, 12.5f, 10, 17.5f, 19.5f, 7), p); break;
            case PENCIL:
                c.drawPath(poly(4, 20, 5, 15.5f, 15.5f, 5, 19, 8.5f, 8.5f, 19, 4, 20), p); line(c, 13, 7.5f, 16.5f, 11); break;
            case TRASH:
                line(c, 4, 6.5f, 20, 6.5f); c.drawPath(poly(9, 6.5f, 9.8f, 3.8f, 14.2f, 3.8f, 15, 6.5f), p);
                c.drawPath(poly(6, 6.5f, 7, 20, 17, 20, 18, 6.5f), p); line(c, 10, 10, 10, 16.5f); line(c, 14, 10, 14, 16.5f); break;
            case COPY: rr(c, 8.5f, 8.5f, 20, 20, 2); c.drawPath(poly(15.5f, 8.5f, 15.5f, 5.5f, 14, 4, 5.5f, 4, 4, 5.5f, 4, 14, 5.5f, 15.5f, 8.5f, 15.5f), p); break;
            case SHARE:
                circle(c, 18, 5.5f, 2.5f); circle(c, 6, 12, 2.5f); circle(c, 18, 18.5f, 2.5f);
                line(c, 8.3f, 10.8f, 15.7f, 6.8f); line(c, 8.3f, 13.2f, 15.7f, 17.2f); break;
            case FUEL:
                rr(c, 4, 4, 13, 20, 1.5f); line(c, 4, 10, 13, 10); line(c, 2.5f, 20, 14.5f, 20);
                c.drawPath(poly(13, 8, 16, 8, 17.5f, 9.5f, 17.5f, 16, 18.5f, 17, 19.5f, 16, 19.5f, 7.5f, 17, 5), p); break;
            case WRENCH:
                path.reset();
                path.moveTo(14.5f, 3.6f); path.cubicTo(12f, 4.4f, 10.8f, 7.2f, 11.9f, 9.6f);
                path.lineTo(4.2f, 17.3f); path.cubicTo(3.5f, 18.0f, 3.5f, 19.4f, 4.2f, 19.9f);
                path.cubicTo(4.9f, 20.6f, 6.0f, 20.6f, 6.7f, 19.9f); path.lineTo(14.4f, 12.1f);
                path.cubicTo(16.8f, 13.2f, 19.6f, 12.0f, 20.4f, 9.5f); path.lineTo(17.6f, 10.0f);
                path.lineTo(15.4f, 8.6f); path.lineTo(14.0f, 6.4f); path.close();
                c.drawPath(path, p); break;
            case TOOLS:
                c.drawPath(poly(4, 20, 4, 17, 13, 8), p); circle(c, 15.5f, 6.5f, 3); line(c, 14, 14, 20, 20);
                c.drawPath(poly(11.5f, 16.5f, 9.5f, 18.5f, 5.5f, 14.5f, 7.5f, 12.5f), p); break;
            case BOX:
                c.drawPath(poly(12, 3, 20, 7, 20, 17, 12, 21, 4, 17, 4, 7, 12, 3), p); c.drawPath(poly(4, 7, 12, 11, 20, 7), p); line(c, 12, 11, 12, 21); break;
            case GAUGE:
                arc(c, 12, 14, 8.5f, 160, 220); line(c, 12, 14, 16, 9.5f); dot(c, 12, 14, 1.6f); break;
            case SHIELD:
                path.reset(); path.moveTo(12, 3); path.lineTo(19.5f, 6); path.lineTo(19.5f, 11.5f);
                path.cubicTo(19.5f, 16, 16.2f, 19.4f, 12, 21); path.cubicTo(7.8f, 19.4f, 4.5f, 16, 4.5f, 11.5f);
                path.lineTo(4.5f, 6); path.close(); c.drawPath(path, p);
                c.drawPath(poly(8.5f, 12, 11, 14.5f, 15.5f, 9.5f), p); break;
            case CAR:
                c.drawPath(poly(3, 16, 3, 12.5f, 5, 11.5f, 7.5f, 7.5f, 16.5f, 7.5f, 19, 11.5f, 21, 12.5f, 21, 16), p);
                line(c, 3, 16, 5, 16); line(c, 9, 16, 15, 16); line(c, 19, 16, 21, 16); line(c, 5, 11.5f, 19, 11.5f);
                circle(c, 7, 16.5f, 2); circle(c, 17, 16.5f, 2); break;
            case USER: circle(c, 12, 8, 4); path.reset(); path.moveTo(4.5f, 20.5f); path.cubicTo(5.5f, 15.5f, 18.5f, 15.5f, 19.5f, 20.5f); c.drawPath(path, p); break;
            case ALERT:
                c.drawPath(poly(12, 3.5f, 21.5f, 20, 2.5f, 20, 12, 3.5f), p); line(c, 12, 9.5f, 12, 14); dot(c, 12, 17, 1.1f); break;
            case INFO: circle(c, 12, 12, 9); line(c, 12, 11, 12, 16.5f); dot(c, 12, 7.8f, 1.1f); break;
            case SNOW:
                for (int k = 0; k < 3; k++) {
                    double a = Math.PI / 3 * k;
                    float dx = (float) (Math.cos(a) * 8.5), dy = (float) (Math.sin(a) * 8.5);
                    line(c, 12 - dx, 12 - dy, 12 + dx, 12 + dy);
                }
                circle(c, 12, 12, 2.2f); break;
            case SUN:
                circle(c, 12, 12, 4);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI / 4 * k;
                    line(c, 12 + (float) Math.cos(a) * 7, 12 + (float) Math.sin(a) * 7, 12 + (float) Math.cos(a) * 9.3f, 12 + (float) Math.sin(a) * 9.3f);
                }
                break;
            case PARTLY:
                circle(c, 9, 8.5f, 3.3f); line(c, 9, 2.5f, 9, 3.4f); line(c, 3, 8.5f, 3.9f, 8.5f); line(c, 4.8f, 4.3f, 5.4f, 4.9f); line(c, 13.2f, 4.3f, 12.6f, 4.9f);
                c.save(); c.translate(2.5f, 3.5f); c.scale(0.85f, 0.85f); cloud(c, 0); c.restore(); break;
            case RAIN:
                c.save(); c.translate(0, -3); cloud(c, 0); c.restore();
                line(c, 8, 17, 7, 20); line(c, 12, 17, 11, 20); line(c, 16, 17, 15, 20); break;
            case STORM:
                c.save(); c.translate(0, -3); cloud(c, 0); c.restore(); c.drawPath(poly(12.5f, 15, 10.5f, 18.5f, 13.5f, 18.5f, 11.5f, 22), p); break;
            case FOG: line(c, 4, 9, 20, 9); line(c, 3, 13, 18, 13); line(c, 6, 17, 21, 17); break;
            case TAG:
                c.drawPath(poly(3.5f, 3.5f, 11.5f, 3.5f, 20.5f, 12.5f, 12.5f, 20.5f, 3.5f, 11.5f, 3.5f, 3.5f), p); dot(c, 8, 8, 1.4f); break;
            case CHEV_R: c.drawPath(poly(9, 5, 16, 12, 9, 19), p); break;
            case CHEV_L: c.drawPath(poly(15, 5, 8, 12, 15, 19), p); break;
            case CLOSE: line(c, 6, 6, 18, 18); line(c, 18, 6, 6, 18); break;
            case BELL:
                path.reset(); path.moveTo(6, 16.5f); path.lineTo(6, 11); path.cubicTo(6, 7.5f, 8.6f, 5, 12, 5);
                path.cubicTo(15.4f, 5, 18, 7.5f, 18, 11); path.lineTo(18, 16.5f); path.lineTo(19.5f, 18); path.lineTo(4.5f, 18); path.close();
                c.drawPath(path, p); line(c, 10, 20.5f, 14, 20.5f); line(c, 12, 3, 12, 5); break;
            case SYNC:
                arc(c, 12, 12, 7.5f, 200, 140); arc(c, 12, 12, 7.5f, 20, 140);
                c.drawPath(poly(18.6f, 4.8f, 19.2f, 8.6f, 15.4f, 8.6f), p); c.drawPath(poly(5.4f, 19.2f, 4.8f, 15.4f, 8.6f, 15.4f), p); break;
            case REFRESH:
                arc(c, 12, 12, 7.5f, -60, 300); c.drawPath(poly(15.5f, 3.5f, 16.2f, 6.9f, 12.8f, 7.6f), p); break;
            case BATTERY:
                rr(c, 3, 7, 21, 19, 1.8f); line(c, 7, 4.5f, 7, 7); line(c, 17, 4.5f, 17, 7); line(c, 6, 13, 9, 13); line(c, 15, 13, 18, 13); line(c, 16.5f, 11.5f, 16.5f, 14.5f); break;
            case DROP:
                path.reset(); path.moveTo(12, 3); path.cubicTo(15, 7, 18.5f, 10.5f, 18.5f, 14.5f);
                path.cubicTo(18.5f, 18.2f, 15.5f, 21, 12, 21); path.cubicTo(8.5f, 21, 5.5f, 18.2f, 5.5f, 14.5f);
                path.cubicTo(5.5f, 10.5f, 9, 7, 12, 3); path.close(); c.drawPath(path, p); break;
            case THERMO:
                path.reset(); path.moveTo(10, 14); path.lineTo(10, 5); path.cubicTo(10, 2.4f, 14, 2.4f, 14, 5); path.lineTo(14, 14); c.drawPath(path, p);
                arc(c, 12, 17, 3.6f, -56, 292); line(c, 12, 9, 12, 15.5f); dot(c, 12, 17, 1.8f); break;
            case CALENDAR:
                rr(c, 3.5f, 5, 20.5f, 20.5f, 2); line(c, 3.5f, 10, 20.5f, 10); line(c, 8, 3, 8, 7); line(c, 16, 3, 16, 7); dot(c, 8.5f, 14.5f, 1.1f); dot(c, 12, 14.5f, 1.1f); break;
            case ENGINE:
                c.drawPath(poly(5, 9, 5, 17, 8, 17, 10, 19, 17, 19, 17, 15, 19.5f, 15, 19.5f, 10.5f, 17, 10.5f, 17, 8, 13.5f, 8, 13.5f, 6, 9, 6, 9, 8, 7, 9, 5, 9), p);
                line(c, 3, 11, 3, 15); line(c, 3, 13, 5, 13); line(c, 21.5f, 11, 21.5f, 14.5f); break;
            case GEAR:
                circle(c, 6, 6, 2); circle(c, 12, 6, 2); circle(c, 18, 6, 2); circle(c, 6, 18, 2); circle(c, 12, 18, 2);
                line(c, 6, 8, 6, 16); line(c, 12, 8, 12, 16); line(c, 18, 8, 18, 12); line(c, 6, 12, 18, 12); break;
            case DOC:
                c.drawPath(poly(6, 3, 14, 3, 19, 8, 19, 21, 6, 21, 6, 3), p); c.drawPath(poly(14, 3, 14, 8, 19, 8), p); line(c, 9, 13, 16, 13); line(c, 9, 16.5f, 14, 16.5f); break;
            case PIN:
                path.reset(); path.moveTo(12, 21); path.cubicTo(8, 16.5f, 5.5f, 13, 5.5f, 9.5f); path.cubicTo(5.5f, 5.8f, 8.5f, 3, 12, 3);
                path.cubicTo(15.5f, 3, 18.5f, 5.8f, 18.5f, 9.5f); path.cubicTo(18.5f, 13, 16, 16.5f, 12, 21); c.drawPath(path, p); circle(c, 12, 9.5f, 2.5f); break;
            case CLOCK: circle(c, 12, 12, 8.5f); c.drawPath(poly(12, 7, 12, 12, 15.5f, 14), p); break;
            case DOWNLOAD: line(c, 12, 4, 12, 15); c.drawPath(poly(7, 10.5f, 12, 15.5f, 17, 10.5f), p); line(c, 4.5f, 20, 19.5f, 20); break;
            case UPLOAD: line(c, 12, 15.5f, 12, 4.5f); c.drawPath(poly(7, 9, 12, 4, 17, 9), p); line(c, 4.5f, 20, 19.5f, 20); break;
            case PLATE: rr(c, 2.5f, 7, 21.5f, 17, 2); line(c, 17, 7, 17, 17); dot(c, 6.5f, 12, 1); dot(c, 10, 12, 1); dot(c, 13.5f, 12, 1); break;
            case FAN:
                circle(c, 12, 12, 1.8f);
                for (int k = 0; k < 3; k++) {
                    c.save(); c.rotate(120 * k, 12, 12);
                    path.reset(); path.moveTo(12, 10.2f); path.cubicTo(9.5f, 7, 10.5f, 3.5f, 13.5f, 3.6f); path.cubicTo(15.5f, 4, 15, 8, 13.4f, 10.6f);
                    c.drawPath(path, p); c.restore();
                }
                break;
            case MIC:
                rr(c, 9, 3, 15, 14, 3); arc(c, 12, 11, 6, 0, 180); line(c, 12, 17, 12, 20.5f); line(c, 8.5f, 20.5f, 15.5f, 20.5f); break;
            case ROUTE:
                circle(c, 6, 18, 2.2f); circle(c, 18, 6, 2.2f);
                path.reset(); path.moveTo(8.2f, 18); path.lineTo(15, 18); path.cubicTo(18, 18, 18, 12.5f, 15, 12.5f); path.lineTo(9, 12.5f);
                path.cubicTo(6, 12.5f, 6, 6, 9, 6); path.lineTo(15.8f, 6); c.drawPath(path, p); break;
            case CART:
                path.reset(); path.moveTo(3, 4.5f); path.lineTo(5.5f, 4.5f); path.lineTo(7.8f, 15); path.lineTo(18, 15); path.lineTo(20, 8); path.lineTo(6.6f, 8);
                c.drawPath(path, p); circle(c, 9, 19, 1.4f); circle(c, 17, 19, 1.4f); break;
            case LIST:
                c.drawPath(poly(3.5f, 6.5f, 5, 8, 7.5f, 5), p); c.drawPath(poly(3.5f, 12.5f, 5, 14, 7.5f, 11), p);
                line(c, 10.5f, 6.5f, 20.5f, 6.5f); line(c, 10.5f, 12.5f, 20.5f, 12.5f); line(c, 10.5f, 18.5f, 20.5f, 18.5f); dot(c, 5.2f, 18.5f, 1.1f); break;
            case TIRE:
                circle(c, 12, 12, 8.5f); circle(c, 12, 12, 3.5f);
                for (int k = 0; k < 8; k++) { c.save(); c.rotate(45 * k, 12, 12); line(c, 12, 3.5f, 12, 5.8f); c.restore(); }
                break;
            case FLASH: {
                Path f = poly(13.5f, 3, 6, 13.5f, 11.5f, 13.5f, 10.5f, 21, 18, 10.5f, 12.5f, 10.5f);
                f.close(); c.drawPath(f, p); break;
            }
            default: circle(c, 12, 12, 8);
        }
        c.restoreToCount(save);
    }

    /** Иконка погоды по коду WMO. */
    public static int forWeather(int code) {
        if (code == 0) return SUN;
        if (code <= 2) return PARTLY;
        if (code == 3) return CLOUD;
        if (code == 45 || code == 48) return FOG;
        if (Weather.codeIsSnow(code)) return SNOW;
        if (code >= 95) return STORM;
        if (Weather.codeIsRain(code)) return RAIN;
        return CLOUD;
    }
}
