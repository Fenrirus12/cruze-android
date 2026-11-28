package ru.moykruz.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * Сканер QR-кода чека: живая камера, код распознаётся сам — без кнопки снимка и подтверждения.
 * Потом сразу панель быстрой заправки с суммой и датой из чека. Фонарик, фото из галереи и обычный снимок — запасные пути.
 */
public class ScanActivity extends Activity {
    static final int REQ_PERM = 41, REQ_PICK = 42, REQ_CAP = 43;

    FrameLayout root, ctl;
    TextureView tv;
    Frame frame;
    TextView hint, status;
    LinearLayout panel, bar;
    View torchBtn, capBtn;
    OwnerBook book;
    QuickFuel.Sheet sheet;

    // камера
    CameraDevice cam;
    CameraCaptureSession sess;
    CaptureRequest.Builder req;
    ImageReader reader;
    HandlerThread thread;
    Handler bg;
    Size size;
    boolean torch, hasFlash, asked, opening;
    volatile boolean found;
    int frames;
    byte[] yBuf;
    long lastWrong, startedAt;
    final Handler ui = new Handler(Looper.getMainLooper());
    final QRCodeReader qr = new QRCodeReader();
    final Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
    final Map<DecodeHintType, Object> hintsHard = new EnumMap<>(DecodeHintType.class);

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.density = getResources().getDisplayMetrics().density;
        Ui.applyTheme(this);
        book = Store.load(this);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, java.util.Collections.singletonList(BarcodeFormat.QR_CODE));
        hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        hintsHard.putAll(hints);
        hintsHard.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);
        getWindow().getDecorView().setBackgroundColor(0xFF000000);
        if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
            int f = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(0, f);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(0);
        }
        buildUi();
        setContentView(root);
    }

    // ------------------------------------------------------------------ экран

    void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        tv = new TextureView(this);
        root.addView(tv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame = new Frame(this);
        root.addView(frame, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitPreview());

        ctl = new FrameLayout(this);
        root.addView(ctl, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            ctl.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });

        // верх: закрыть и заголовок
        View close = roundBtn(Icons.CLOSE, "Закрыть", v -> finish());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(Ui.dp(46), Ui.dp(46), Gravity.TOP | Gravity.START);
        cl.setMargins(Ui.dp(12), Ui.dp(10), 0, 0);
        ctl.addView(close, cl);
        TextView title = Ui.text(this, "Чек по QR", 18, 0xFFFFFFFF, true);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tl.setMargins(0, Ui.dp(21), 0, 0);
        ctl.addView(title, tl);

        // подсказка под рамкой
        LinearLayout mid = Ui.col(this);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        hint = Ui.text(this, "Наведите камеру на QR-код чека", 16, 0xFFFFFFFF, true);
        hint.setGravity(Gravity.CENTER);
        status = Ui.text(this, "распознаю сам — нажимать ничего не нужно", 13, 0xCCFFFFFF, false);
        status.setGravity(Gravity.CENTER);
        mid.addView(hint);
        mid.addView(status, Ui.margins(Ui.lpWrap(), 0, 4, 0, 0));
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        ml.setMargins(Ui.dp(24), 0, Ui.dp(24), 0);
        ctl.addView(mid, ml);
        frame.onHole = side -> mid.setTranslationY(side / 2f + Ui.dp(44));

        // низ: фонарик, галерея, обычный снимок
        bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER);
        torchBtn = labeled(Icons.FLASH, "Фонарик", v -> setTorch(!torch));
        bar.addView(torchBtn);
        bar.addView(labeled(Icons.IMAGE, "Из галереи", v -> pick()));
        capBtn = labeled(Icons.CAMERA, "Снимок", v -> capture());
        bar.addView(capBtn);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bl.setMargins(0, 0, 0, Ui.dp(22));
        ctl.addView(bar, bl);

        // панель «нет доступа к камере» / «камера недоступна»
        panel = Ui.col(this);
        panel.setBackground(Ui.round(Ui.CARD2, Ui.BORDER, 20));
        panel.setPadding(Ui.dp(20), Ui.dp(18), Ui.dp(20), Ui.dp(18));
        panel.setVisibility(View.GONE);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        pl.setMargins(Ui.dp(20), 0, Ui.dp(20), 0);
        ctl.addView(panel, pl);
    }

    View roundBtn(int icon, String desc, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(btnBg(false));
        ImageView iv = Ui.icon(this, icon, 22, 0xFFFFFFFF);
        f.addView(iv, new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
        f.setContentDescription(desc);
        f.setOnClickListener(v -> { Fx.tick(v); click.onClick(v); });
        return f;
    }

    /** Полупрозрачный круг; при нажатии светлее. Без ripple — на тёмном экране он не нужен. */
    static android.graphics.drawable.Drawable btnBg(boolean on) {
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[] { android.R.attr.state_pressed }, Ui.round(on ? 0xFFFFFFFF : 0x66FFFFFF, 0, 28));
        sl.addState(new int[0], Ui.round(on ? 0xE6FFFFFF : 0x40FFFFFF, 0, 28));
        return sl;
    }

    View labeled(int icon, String label, View.OnClickListener click) {
        LinearLayout c = Ui.col(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        View b = roundBtn(icon, label, click);
        c.addView(b, new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(56)));
        c.addView(Ui.text(this, label, 12.5f, 0xFFFFFFFF, false), Ui.margins(Ui.lpWrap(), 0, 6, 0, 0));
        c.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
        return c;
    }

    void showPanel(String head, String text, String btn1, Runnable r1) {
        panel.removeAllViews();
        panel.addView(Ui.text(this, head, 18, Ui.TEXT, true));
        panel.addView(Ui.text(this, text, 14, Ui.TEXT2, false), Ui.margins(Ui.lpW(), 0, 6, 0, 14));
        if (btn1 != null) panel.addView(Ui.button(this, btn1, Icons.CAMERA, Ui.BTN_PRI, v -> r1.run()), Ui.margins(Ui.lpW(), 0, 0, 0, 8));
        panel.addView(Ui.button(this, "Выбрать фото или скриншот", Icons.IMAGE, Ui.BTN_SEC, v -> pick()), Ui.lpW());
        panel.setVisibility(View.VISIBLE);
        frame.setVisibility(View.INVISIBLE);
        hint.setVisibility(View.GONE);
        status.setVisibility(View.GONE);
        torchBtn.setVisibility(View.GONE);
    }

    void hidePanel() {
        panel.setVisibility(View.GONE);
        frame.setVisibility(View.VISIBLE);
        capBtn.setVisibility(View.VISIBLE);
        hint.setVisibility(View.VISIBLE);
        status.setVisibility(View.VISIBLE);
    }

    /** Затемнение с квадратным окном и уголками. */
    static final class Frame extends View {
        interface OnHole { void size(float side); }
        OnHole onHole;
        final Paint dim = new Paint(), corner = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final RectF hole = new RectF();
        boolean ok;

        Frame(Context c) {
            super(c);
            dim.setColor(0x99000000);
            corner.setStyle(Paint.Style.STROKE);
            corner.setStrokeWidth(Ui.dp(4));
            corner.setStrokeCap(Paint.Cap.ROUND);
            corner.setColor(0xFFFFFFFF);
        }

        void setOk(boolean v) { ok = v; corner.setColor(v ? Ui.OK | 0xFF000000 : 0xFFFFFFFF); invalidate(); }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            float side = Math.min(w, h) * 0.68f;
            float cx = w / 2f, cy = h / 2f;
            hole.set(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2);
            if (onHole != null) onHole.size(side);
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = Ui.dp(18);
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD);
            path.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            path.addRoundRect(hole, r, r, Path.Direction.CW);
            c.drawPath(path, dim);
            float L = Math.min(hole.width() * 0.16f, Ui.dp(34)), l = hole.left, t = hole.top, rr = hole.right, b = hole.bottom;
            Path k = new Path();
            k.moveTo(l, t + L); k.lineTo(l, t + r); k.quadTo(l, t, l + r, t); k.lineTo(l + L, t);
            k.moveTo(rr - L, t); k.lineTo(rr - r, t); k.quadTo(rr, t, rr, t + r); k.lineTo(rr, t + L);
            k.moveTo(rr, b - L); k.lineTo(rr, b - r); k.quadTo(rr, b, rr - r, b); k.lineTo(rr - L, b);
            k.moveTo(l + L, b); k.lineTo(l + r, b); k.quadTo(l, b, l, b - r); k.lineTo(l, b - L);
            c.drawPath(k, corner);
        }
    }

    // ------------------------------------------------------------------ жизненный цикл

    @Override
    protected void onResume() {
        super.onResume();
        resumeScan();
    }

    void resumeScan() {
        if (found || sheet != null || isFinishing()) return;
        if (Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            hidePanel();
            startCamera();
        } else if (!asked) {
            asked = true;
            requestPermissions(new String[] { Manifest.permission.CAMERA }, REQ_PERM);
        } else {
            permissionPanel();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopCamera();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_PERM) return;
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (ok) { hidePanel(); startCamera(); }
        else permissionPanel();
    }

    void permissionPanel() {
        capBtn.setVisibility(View.GONE);   // без разрешения Android не даст открыть и системную камеру
        boolean canAsk = Build.VERSION.SDK_INT >= 23 && shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
        showPanel("Нужен доступ к камере", "Камера нужна, чтобы прочитать QR-код с чека. Фото никуда не отправляются. "
                        + "Можно и без камеры — выбрать фото или скриншот чека.",
                canAsk ? "Разрешить камеру" : "Открыть настройки",
                () -> {
                    if (canAsk) requestPermissions(new String[] { Manifest.permission.CAMERA }, REQ_PERM);
                    else {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                        } catch (Exception ignored) { }
                    }
                });
    }

    // ------------------------------------------------------------------ камера (Camera2, без библиотек)

    void startCamera() {
        if (cam != null || opening) return;
        if (thread == null) {
            thread = new HandlerThread("scan");
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        startedAt = System.currentTimeMillis();
        if (tv.isAvailable()) openCamera();
        else tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { openCamera(); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fitPreview(); }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
        });
        // долго не получается — подсказать запасной путь
        ui.postDelayed(slowHint, 9000);
    }

    final Runnable slowHint = () -> {
        if (found || sheet != null || cam == null) return;
        status.setText("Не получается? Поднесите ближе, включите фонарик или нажмите «Снимок»");
    };

    void openCamera() {
        if (cam != null || opening) return;
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String id = null;
            CameraCharacteristics ch = null;
            for (String c : cm.getCameraIdList()) {
                CameraCharacteristics x = cm.getCameraCharacteristics(c);
                Integer f = x.get(CameraCharacteristics.LENS_FACING);
                if (id == null || (f != null && f == CameraCharacteristics.LENS_FACING_BACK && !isBack(ch))) { id = c; ch = x; }
            }
            if (id == null) { noCamera(); return; }
            StreamConfigurationMap map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map == null) { noCamera(); return; }
            size = chooseSize(map.getOutputSizes(ImageFormat.YUV_420_888), map.getOutputSizes(SurfaceTexture.class));
            if (size == null) { noCamera(); return; }
            Boolean fl = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            hasFlash = fl != null && fl;
            torchBtn.setVisibility(hasFlash ? View.VISIBLE : View.GONE);
            final int[] af = ch.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
            reader = ImageReader.newInstance(size.getWidth(), size.getHeight(), ImageFormat.YUV_420_888, 2);
            reader.setOnImageAvailableListener(this::onFrame, bg);
            fitPreview();
            opening = true;
            cm.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice c) { opening = false; cam = c; createSession(af); }
                @Override public void onDisconnected(CameraDevice c) { opening = false; c.close(); if (cam == c) cam = null; }
                @Override public void onError(CameraDevice c, int e) {
                    opening = false; c.close(); if (cam == c) cam = null;
                    ui.post(() -> cameraFailed());
                }
            }, bg);
        } catch (SecurityException e) {
            opening = false;
            permissionPanel();
        } catch (Exception e) {
            opening = false;
            cameraFailed();
        }
    }

    static boolean isBack(CameraCharacteristics ch) {
        if (ch == null) return false;
        Integer f = ch.get(CameraCharacteristics.LENS_FACING);
        return f != null && f == CameraCharacteristics.LENS_FACING_BACK;
    }

    /** Кадр около 1280×720: чек читается уверенно, а распознавание успевает за камерой. Размер должен подходить и превью. */
    static Size chooseSize(Size[] yuv, Size[] preview) {
        if (yuv == null || yuv.length == 0) return null;
        Size best = null;
        double bestScore = Double.MAX_VALUE;
        for (Size s : yuv) {
            int w = Math.max(s.getWidth(), s.getHeight()), h = Math.min(s.getWidth(), s.getHeight());
            if (w > 1920 || h < 480) continue;
            boolean inPreview = preview == null;
            if (preview != null) for (Size p : preview) if (p.getWidth() == s.getWidth() && p.getHeight() == s.getHeight()) { inPreview = true; break; }
            if (!inPreview) continue;
            double score = Math.abs(Math.log((double) w * h / (1280.0 * 720.0)));
            double ar = (double) w / h;
            score += Math.min(Math.abs(ar - 16.0 / 9.0), Math.abs(ar - 4.0 / 3.0)) * 0.5;
            if (score < bestScore) { bestScore = score; best = s; }
        }
        if (best == null) best = yuv[0];
        return best;
    }

    void createSession(int[] af) {
        try {
            SurfaceTexture st = tv.getSurfaceTexture();
            if (st == null || cam == null) return;
            st.setDefaultBufferSize(size.getWidth(), size.getHeight());
            Surface ps = new Surface(st);
            req = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            req.addTarget(ps);
            req.addTarget(reader.getSurface());
            int mode = CaptureRequest.CONTROL_AF_MODE_AUTO;
            if (af != null) {
                for (int m : af) if (m == CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) { mode = m; break; }
                if (mode == CaptureRequest.CONTROL_AF_MODE_AUTO) for (int m : af) if (m == CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO) mode = m;
            }
            req.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
            req.set(CaptureRequest.CONTROL_AF_MODE, mode);
            createSessionCompat(ps);
        } catch (Exception e) {
            ui.post(this::cameraFailed);
        }
    }

    @SuppressWarnings("deprecation")
    void createSessionCompat(Surface ps) throws CameraAccessException {
        cam.createCaptureSession(Arrays.asList(ps, reader.getSurface()), new CameraCaptureSession.StateCallback() {
            @Override public void onConfigured(CameraCaptureSession s) { sess = s; repeat(); }
            @Override public void onConfigureFailed(CameraCaptureSession s) { ui.post(() -> cameraFailed()); }
        }, bg);
    }

    void repeat() {
        if (sess == null || req == null) return;
        try {
            req.set(CaptureRequest.FLASH_MODE, torch ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
            sess.setRepeatingRequest(req.build(), null, bg);
        } catch (Exception ignored) { }
    }

    void setTorch(boolean on) {
        torch = on && hasFlash;
        View b = ((ViewGroup) torchBtn).getChildAt(0);
        b.setBackground(btnBg(torch));
        ((ImageView) ((ViewGroup) b).getChildAt(0)).setImageDrawable(new Icons(Icons.FLASH, torch ? 0xFF000000 : 0xFFFFFFFF));
        if (bg != null) bg.post(this::repeat);
    }

    void stopCamera() {
        ui.removeCallbacks(slowHint);
        try { if (sess != null) sess.close(); } catch (Exception ignored) { }
        sess = null;
        try { if (cam != null) cam.close(); } catch (Exception ignored) { }
        cam = null;
        try { if (reader != null) reader.close(); } catch (Exception ignored) { }
        reader = null;
        if (thread != null) { thread.quitSafely(); thread = null; bg = null; }
        torch = false;
    }

    void noCamera() {
        ui.post(() -> showPanel("Камера недоступна", "На этом устройстве не нашлось камеры. Выберите фото или скриншот чека.", null, null));
    }

    void cameraFailed() {
        if (found || sheet != null) return;
        stopCamera();
        showPanel("Камера не запустилась", "Попробуйте обычный снимок чека — я найду на нём QR-код. Или выберите готовое фото.",
                "Сфотографировать чек", this::capture);
    }

    /** Растянуть превью без искажений «по размеру экрана с обрезкой». */
    void fitPreview() {
        if (size == null || tv.getWidth() == 0) return;
        int vw = tv.getWidth(), vh = tv.getHeight();
        int pw = Math.max(size.getWidth(), size.getHeight()), ph = Math.min(size.getWidth(), size.getHeight());
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        Matrix m = new Matrix();
        float cx = vw / 2f, cy = vh / 2f;
        if (rot == Surface.ROTATION_90 || rot == Surface.ROTATION_270) {
            RectF view = new RectF(0, 0, vw, vh);
            RectF buf = new RectF(0, 0, ph, pw);
            buf.offset(cx - buf.centerX(), cy - buf.centerY());
            m.setRectToRect(view, buf, Matrix.ScaleToFit.FILL);
            float s = Math.max((float) vh / ph, (float) vw / pw);
            m.postScale(s, s, cx, cy);
            m.postRotate(90 * (rot - 2), cx, cy);
        } else {
            float cw = ph, chh = pw;   // кадр стоит вертикально
            float s = Math.max(vw / cw, vh / chh);
            m.setScale(cw * s / vw, chh * s / vh, cx, cy);
            if (rot == Surface.ROTATION_180) m.postRotate(180, cx, cy);
        }
        tv.setTransform(m);
    }

    // ------------------------------------------------------------------ распознавание

    void onFrame(ImageReader r) {
        Image img = null;
        int w, h, rs;
        try {
            img = r.acquireLatestImage();
            if (img == null) return;
            if (found) return;
            Image.Plane y = img.getPlanes()[0];
            w = img.getWidth(); h = img.getHeight(); rs = y.getRowStride();
            ByteBuffer buf = y.getBuffer();
            int need = rs * h;
            if (yBuf == null || yBuf.length < need) yBuf = new byte[need];
            buf.get(yBuf, 0, Math.min(buf.remaining(), need));
        } catch (Exception e) {
            return;
        } finally {
            if (img != null) img.close();
        }
        frames++;
        String text = decodeY(yBuf, rs, w, h, frames % 3 == 0 ? hintsHard : hints, frames % 4 == 0);
        if (text == null) return;
        Receipt.Info info = Receipt.parse(text);
        if (info == null) {
            long now = System.currentTimeMillis();
            if (now - lastWrong > 2500) {
                lastWrong = now;
                ui.post(() -> {
                    status.setText("Это не QR-код кассового чека — ищу дальше");
                    status.postDelayed(() -> { if (!found) status.setText("распознаю сам — нажимать ничего не нужно"); }, 2200);
                });
            }
            return;
        }
        found = true;
        ui.post(() -> onReceipt(info, null));
    }

    /** Найти QR в яркостном канале кадра. Окно — центр кадра (там рамка); иногда — весь кадр. QR не зависит от поворота. */
    String decodeY(byte[] y, int rowStride, int w, int h, Map<DecodeHintType, Object> hn, boolean whole) {
        return decodeLuma(qr, y, rowStride, w, h, hn, whole);
    }

    static String decodeLuma(QRCodeReader qr, byte[] y, int rowStride, int w, int h, Map<DecodeHintType, Object> hn, boolean whole) {
        try {
            int side = (int) (Math.min(w, h) * 0.85f);
            int left = whole ? 0 : (w - side) / 2, top = whole ? 0 : (h - side) / 2;
            int cw = whole ? w : side, ch = whole ? h : side;
            LuminanceSource src = new PlanarYUVLuminanceSource(y, rowStride, h, left, top, cw, ch, false);
            Result res = qr.decode(new BinaryBitmap(new HybridBinarizer(src)), hn);
            return res == null ? null : res.getText();
        } catch (Exception e) {
            return null;
        } finally {
            qr.reset();
        }
    }

    void onReceipt(Receipt.Info info, Uri photo) {
        if (isFinishing()) return;
        found = true;
        frame.setOk(true);
        Fx.confirmTick(root);
        stopCamera();
        hint.setText("Чек найден: " + Fmt.rub(Math.round(info.sum)));
        status.setText(info.date + (info.time.isEmpty() ? "" : " · " + info.time));
        QuickFuel.Init init = new QuickFuel.Init();
        init.amount = (int) Math.round(info.sum);
        init.date = info.date;
        init.time = info.time;
        init.receipt = true;
        init.photo = photo;
        sheet = QuickFuel.show(this, book, init, QuickFuel.standalone(this, book, this::rescan));
    }

    /** Панель закрыли без сохранения — сканировать дальше (например, навели не на тот чек). */
    void rescan() {
        if (isFinishing()) return;
        sheet = null;
        found = false;
        frame.setOk(false);
        hint.setText("Наведите камеру на QR-код чека");
        status.setText("распознаю сам — нажимать ничего не нужно");
        resumeScan();
    }

    // ------------------------------------------------------------------ запасные пути: галерея и обычный снимок

    void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, REQ_PICK); }
        catch (Exception e) { Dlg.toast(this, "Не найдено приложение для выбора фото"); }
    }

    File capFile() {
        File dir = new File(getCacheDir(), "cap");
        dir.mkdirs();
        return new File(dir, "receipt.jpg");
    }

    void capture() {
        stopCamera();
        try {
            capFile().delete();
            Uri out = Uri.parse("content://" + ShareProvider.AUTHORITY + "/cap/receipt.jpg");
            Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, out);
            i.setClipData(android.content.ClipData.newRawUri("receipt.jpg", out));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_CAP);
        } catch (SecurityException e) {
            Dlg.toast(this, "Нет доступа к камере — выберите фото чека из галереи");
        } catch (Exception e) {
            Dlg.toast(this, "Не найдено приложение камеры");
        }
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (res != RESULT_OK) return;
        Uri src = null;
        if (code == REQ_PICK && data != null) src = data.getData();
        if (code == REQ_CAP) src = Uri.fromFile(capFile());
        if (src == null) return;
        decodePhoto(src, code == REQ_PICK);
    }

    /** Фото чека → копия у себя (чтобы потом сохранить в «Документы») → поиск QR. */
    void decodePhoto(Uri src, boolean copy) {
        found = true;   // камеру не запускать, пока ищем
        stopCamera();
        hidePanel();
        hint.setText("Ищу QR-код на фото…");
        status.setText("");
        new Thread(() -> {
            Uri local = src;
            String text = null;
            try {
                if (copy) {
                    File f = new File(capFile().getParentFile(), "receipt_pick.jpg");
                    try (InputStream in = getContentResolver().openInputStream(src); OutputStream out = new FileOutputStream(f)) {
                        byte[] b = new byte[65536];
                        int n;
                        while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    }
                    local = Uri.fromFile(f);
                }
                android.graphics.Bitmap bm = Docs.decodeScaled(this, local, 2600);
                if (bm != null) { text = Receipt.decode(bm); bm.recycle(); }
            } catch (Throwable ignored) { }
            final String t = text;
            final Uri fl = local;
            ui.post(() -> {
                Receipt.Info info = Receipt.parse(t);
                if (info != null) { onReceipt(info, fl); return; }
                Dlg.toast(this, t == null ? "QR-код не найден. Снимите поближе, без бликов" : "Это не QR-код кассового чека");
                rescan();
            });
        }, "scan-photo").start();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
