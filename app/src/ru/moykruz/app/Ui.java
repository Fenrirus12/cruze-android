package ru.moykruz.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Набор элементов интерфейса в тёмном однотонном стиле ПК-версии (всё строится кодом, без XML-разметки). */
public final class Ui {
    private Ui() {}

    // палитра: тёмная (как PAL_* в ПК-версии), светлая или из цветов обоев — переключается applyTheme()
    public static int BG, CARD, CARD2, FIELD, BORDER, BORDER_HI, TEXT, TEXT2, TEXT3, ACCENT, ON_ACCENT, ON_ACCENT_DIM,
            CRIT, CRIT_BG, CRIT_CARD, WARN, WARN_BG, ICONBOX, RIPPLE, BAR_DIM, TRACK, RAIN, OK;
    public static boolean light;

    public static final int TH_SYSTEM = 0, TH_DARK = 1, TH_LIGHT = 2, TH_WALL = 3;
    public static final String[] THEME_NAMES = { "Как в системе", "Тёмная", "Светлая", "Цвета обоев" };

    static { setDark(); }

    static void setDark() {
        light = false;
        BG = 0xFF0E0F12; CARD = 0xFF17191D; CARD2 = 0xFF1E2126; FIELD = 0xFF121418; BORDER = 0xFF262A30; BORDER_HI = 0xFF3A3F47;
        TEXT = 0xFFF1F2F4; TEXT2 = 0xFFB4B9C1; TEXT3 = 0xFF7C828C; ACCENT = 0xFFF1F2F4; ON_ACCENT = 0xFF0E0F12; ON_ACCENT_DIM = 0xFF4A4F57;
        CRIT = 0xFFFF5D5D; CRIT_BG = 0x26FF5D5D; CRIT_CARD = 0xFF231719; WARN = 0xFFF2B94B; WARN_BG = 0x24F2B94B;
        ICONBOX = 0xFF24272D; RIPPLE = 0x33FFFFFF; BAR_DIM = 0xFF5D636C; TRACK = 0xFF2A2E35; RAIN = 0xFF8FB8E8; OK = 0xFF5BD08A;
    }

    static void setLight() {
        light = true;
        BG = 0xFFF3F4F6; CARD = 0xFFFFFFFF; CARD2 = 0xFFFFFFFF; FIELD = 0xFFF6F7F9; BORDER = 0xFFE2E5E9; BORDER_HI = 0xFFC9CED5;
        TEXT = 0xFF15171A; TEXT2 = 0xFF484E57; TEXT3 = 0xFF7A808A; ACCENT = 0xFF17191D; ON_ACCENT = 0xFFFFFFFF; ON_ACCENT_DIM = 0xFFB4B9C1;
        CRIT = 0xFFD43B3B; CRIT_BG = 0x1FD43B3B; CRIT_CARD = 0xFFFDF1F1; WARN = 0xFFB0700F; WARN_BG = 0x26E0A030;
        ICONBOX = 0xFFEEF0F3; RIPPLE = 0x1F000000; BAR_DIM = 0xFFB8BDC5; TRACK = 0xFFE6E8EC; RAIN = 0xFF2F6FBF; OK = 0xFF2E9E5B;
    }

    /** «Цвета обоев» (Material You) — только с Android 12. */
    public static String[] availableThemes() {
        return android.os.Build.VERSION.SDK_INT >= 31 ? THEME_NAMES : java.util.Arrays.copyOf(THEME_NAMES, 3);
    }

    public static int themeMode(Context c) {
        int m = c.getSharedPreferences("moykruz", Context.MODE_PRIVATE).getInt("app_theme", TH_SYSTEM);
        if (m == TH_WALL && android.os.Build.VERSION.SDK_INT < 31) m = TH_SYSTEM;
        return m < 0 || m > TH_WALL ? TH_SYSTEM : m;
    }

    /** Выбрать палитру по настройке и системной теме. Возвращает true, если тема светлая. */
    public static boolean applyTheme(Context c) {
        int m = themeMode(c);
        boolean night = (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        boolean dark = m == TH_DARK || ((m == TH_SYSTEM || m == TH_WALL) && night);
        if (dark) setDark(); else setLight();
        if (m == TH_WALL && android.os.Build.VERSION.SDK_INT >= 31) {
            try { wallpaper(c, dark); } catch (Exception ignored) { }
        }
        return light;
    }

    @android.annotation.TargetApi(31)
    static void wallpaper(Context c, boolean dark) {
        if (dark) {
            BG = sys(c, android.R.color.system_neutral1_900); CARD = blend(BG, sys(c, android.R.color.system_neutral1_800), 0.55f);
            CARD2 = sys(c, android.R.color.system_neutral1_800); FIELD = BG;
            BORDER = blend(BG, sys(c, android.R.color.system_neutral2_700), 0.45f); BORDER_HI = sys(c, android.R.color.system_neutral2_700);
            ICONBOX = blend(CARD, sys(c, android.R.color.system_accent2_700), 0.45f);
            ACCENT = sys(c, android.R.color.system_accent1_200); ON_ACCENT = sys(c, android.R.color.system_accent1_900);
            ON_ACCENT_DIM = sys(c, android.R.color.system_accent1_700);
            TEXT = sys(c, android.R.color.system_neutral1_50); TEXT2 = sys(c, android.R.color.system_neutral2_200);
            TEXT3 = sys(c, android.R.color.system_neutral2_400); BAR_DIM = sys(c, android.R.color.system_neutral2_500);
            TRACK = blend(CARD, sys(c, android.R.color.system_neutral2_700), 0.6f);
        } else {
            BG = sys(c, android.R.color.system_neutral1_50); CARD = sys(c, android.R.color.system_neutral1_10); CARD2 = CARD;
            FIELD = blend(CARD, BG, 0.5f); BORDER = sys(c, android.R.color.system_neutral2_100); BORDER_HI = sys(c, android.R.color.system_neutral2_200);
            ICONBOX = sys(c, android.R.color.system_accent2_100);
            ACCENT = sys(c, android.R.color.system_accent1_600); ON_ACCENT = 0xFFFFFFFF; ON_ACCENT_DIM = sys(c, android.R.color.system_accent1_100);
            TEXT = sys(c, android.R.color.system_neutral1_900); TEXT2 = sys(c, android.R.color.system_neutral2_700);
            TEXT3 = sys(c, android.R.color.system_neutral2_500); BAR_DIM = sys(c, android.R.color.system_neutral2_300);
            TRACK = sys(c, android.R.color.system_neutral2_100);
        }
    }

    static int sys(Context c, int id) { return c.getColor(id); }

    static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static int dialogTheme() { return light ? R.style.DialogThemeLight : R.style.DialogTheme; }

    /** Цвета системных панелей и значков на них под текущую палитру. */
    @SuppressWarnings("deprecation")
    public static void styleWindow(android.app.Activity a) {
        android.view.Window w = a.getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        w.getDecorView().setBackgroundColor(BG);
        if (android.os.Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
            int f = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            w.getInsetsController().setSystemBarsAppearance(light ? f : 0, f);
        } else {
            int fl = 0;
            if (light) fl |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (light && android.os.Build.VERSION.SDK_INT >= 26) fl |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(fl);
        }
    }

    /** Фон окна диалога в цветах палитры (важно для «цветов обоев»). */
    public static void styleDialog(android.app.Dialog d) {
        if (d == null || d.getWindow() == null) return;
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(round(CARD2, BORDER_HI, 20), dp(16)));
    }

    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);

    public static float density = 3f;

    public static int dp(float v) { return Math.round(v * density); }

    // ------------------------------------------------------------------ фоны

    public static GradientDrawable round(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    public static Drawable pressable(int fill, int stroke, float radiusDp) {
        GradientDrawable base = round(fill, stroke, radiusDp);
        GradientDrawable mask = round(0xFFFFFFFF, 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), base, mask);
    }

    // ------------------------------------------------------------------ раскладка

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    public static LinearLayout.LayoutParams lpW() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    public static LinearLayout.LayoutParams lpWrap() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); }

    public static LinearLayout.LayoutParams lpWeight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, float l, float t, float r, float b) {
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    /** Отступ фиксированной высоты. Пустой View с WRAP_CONTENT занимает всё свободное место — поэтому высота задана жёстко. */
    public static View space(Context c, float hDp) {
        final int h = dp(hDp);
        View v = new View(c) {
            @Override protected void onMeasure(int w, int hs) { setMeasuredDimension(View.MeasureSpec.getSize(w) > 0 ? 1 : 0, h); }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(1, h));
        return v;
    }

    public static View hspace(Context c, float wDp) {
        final int w = dp(wDp);
        View v = new View(c) {
            @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(w, 1); }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(wDp), 1));
        return v;
    }

    public static View flex(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        v.setLayoutParams(p);
        return v;
    }

    /** Карточка — основной блок экрана. */
    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(round(CARD, BORDER, 16));
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        return l;
    }

    public static LinearLayout tappableCard(Context c, View.OnClickListener click) {
        LinearLayout l = col(c);
        l.setBackground(pressable(CARD, BORDER, 16));
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.setOnClickListener(click);
        return l;
    }

    // ------------------------------------------------------------------ текст

    public static TextView text(Context c, CharSequence s, float sp, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(medium ? MEDIUM : REGULAR);
        t.setIncludeFontPadding(true);
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    public static TextView title(Context c, CharSequence s) { return text(c, s, 17, TEXT, true); }
    public static TextView body(Context c, CharSequence s) { return text(c, s, 14.5f, TEXT2, false); }
    public static TextView small(Context c, CharSequence s) { return text(c, s, 12.5f, TEXT3, false); }

    public static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** Заголовок раздела: «РЕГЛАМЕНТ ТО». */
    public static TextView section(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 12, TEXT3, true);
        t.setTag(Fx.BLOCK);   // начало блока для двухколоночной раскладки
        if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(4), dp(18), dp(4), dp(8));
        return t;
    }

    // ------------------------------------------------------------------ иконки

    public static ImageView icon(Context c, int id, float sizeDp, int color) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(new Icons(id, color));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        v.setLayoutParams(p);
        return v;
    }

    /** Иконка в скруглённом квадрате, как UiIconBox. */
    public static FrameLayout iconBox(Context c, int id, float boxDp, int fill, int color) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(round(fill, 0, 12));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new Icons(id, color));
        int s = dp(boxDp * 0.52f);
        f.addView(iv, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(boxDp), dp(boxDp)));
        return f;
    }

    // ------------------------------------------------------------------ кнопки

    public static final int BTN_PRI = 0, BTN_SEC = 1, BTN_GHOST = 2, BTN_DANGER = 3;

    public static void setButtonText(LinearLayout b, String label) {
        View v = b.getChildAt(b.getChildCount() - 1);
        if (v instanceof TextView) ((TextView) v).setText(label);
        b.setContentDescription(label);
    }

    public static LinearLayout button(Context c, String label, int iconId, int style, View.OnClickListener click) {
        LinearLayout b = row(c);
        b.setGravity(Gravity.CENTER);
        int fill = style == BTN_PRI ? ACCENT : (style == BTN_GHOST ? 0x00000000 : CARD2);
        int stroke = style == BTN_SEC ? BORDER_HI : (style == BTN_DANGER ? alpha(CRIT, 0x66) : 0);
        if (style == BTN_DANGER) fill = alpha(CRIT, 0x14);
        int fg = style == BTN_PRI ? ON_ACCENT : (style == BTN_DANGER ? CRIT : TEXT);
        b.setBackground(pressable(fill, stroke, 12));
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setMinimumHeight(dp(44));
        if (iconId != 0) {
            b.addView(icon(c, iconId, 18, fg));
            if (label != null && !label.isEmpty()) b.addView(hspace(c, 8));
        }
        if (label != null && !label.isEmpty()) {
            TextView t = oneLine(text(c, label, 14.5f, fg, true));
            b.addView(t);
        }
        b.setOnClickListener(click);
        b.setClickable(true);
        b.setFocusable(true);
        if (label != null) b.setContentDescription(label);
        return b;
    }

    /** Крупный шрифт в системе (130 % и больше): кнопки переносим под текст, у маленьких кнопок убираем значки. */
    public static boolean bigFont(Context c) { return c.getResources().getConfiguration().fontScale >= 1.3f; }

    /** Кнопка справа от текста, а при крупном шрифте — под текстом. */
    public static void trailing(LinearLayout row, LinearLayout text, View btn) {
        if (bigFont(row.getContext())) {
            row.setGravity(Gravity.TOP);
            text.addView(btn, margins(lpWrap(), 0, 8, 0, 0));
        } else row.addView(btn);
    }

    public static LinearLayout smallButton(Context c, String label, int iconId, int style, View.OnClickListener click) {
        LinearLayout b = button(c, label, bigFont(c) && label != null && !label.isEmpty() ? 0 : iconId, style, click);
        b.setMinimumHeight(dp(36));
        b.setPadding(dp(11), 0, dp(12), 0);
        return b;
    }

    /** Круглая кнопка-иконка (верхняя панель). */
    public static FrameLayout iconButton(Context c, int id, String desc, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, round(0xFFFFFFFF, 0, 24)));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new Icons(id, TEXT));
        f.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        f.setOnClickListener(click);
        f.setContentDescription(desc);
        return f;
    }

    /** Чип-переключатель (категории, фильтры). */
    public static TextView chip(Context c, String label, boolean active, View.OnClickListener click) {
        TextView t = text(c, label, 13.5f, active ? ON_ACCENT : TEXT2, true);
        t.setBackground(pressable(active ? ACCENT : CARD, active ? 0 : BORDER, 18));
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setOnClickListener(click);
        t.setSingleLine(true);
        return t;
    }

    /** Небольшая метка: «≈ 15 мин», «СРОЧНО». */
    public static TextView badge(Context c, String label, int fg, int bg) {
        TextView t = text(c, label, 11.5f, fg, true);
        t.setBackground(round(bg, 0, 8));
        t.setPadding(dp(8), dp(3), dp(8), dp(3));
        t.setSingleLine(true);
        return t;
    }

    public static HorizontalScrollView hscroll(Context c, LinearLayout inner) {
        HorizontalScrollView h = new HorizontalScrollView(c);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipToPadding(false);
        h.addView(inner);
        return h;
    }

    /** Сегментированный переключатель на всю ширину. */
    public static LinearLayout segmented(Context c, String[] items, int active, java.util.function.IntConsumer pick) {
        LinearLayout l = row(c);
        l.setBackground(round(FIELD, BORDER, 14));
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView t = oneLine(text(c, items[i], 14, i == active ? ON_ACCENT : TEXT2, true));
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6), dp(9), dp(6), dp(9));
            t.setBackground(i == active ? round(ACCENT, 0, 11) : pressable(0x00000000, 0, 11));
            t.setOnClickListener(v -> pick.accept(idx));
            l.addView(t, lpWeight(1));
        }
        return l;
    }

    // ------------------------------------------------------------------ поля ввода

    public static EditText field(Context c, String hint, String value, int inputType) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextColor(TEXT);
        e.setHintTextColor(TEXT3);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setBackground(round(FIELD, BORDER_HI, 12));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setInputType(inputType);
        e.setSingleLine(inputType != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        return e;
    }

    // ------------------------------------------------------------------ шкала и графики

    /** Полоса прогресса ресурса. */
    public static final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float ratio;
        private int color;

        /** Обновить без перестройки экрана. */
        public void set(float ratio, int color) { this.ratio = Math.max(0f, Math.min(1f, ratio)); this.color = color; invalidate(); }

        public Bar(Context c, float ratio, int color) {
            super(c);
            this.ratio = Math.max(0f, Math.min(1f, ratio));
            this.color = color;
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(View.MeasureSpec.getSize(w), measureFixed(this, w, h));
        }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth();
            p.setColor(TRACK);
            r.set(0, 0, w, h); c.drawRoundRect(r, h / 2, h / 2, p);
            if (ratio > 0) {
                p.setColor(color);
                r.set(0, 0, Math.max(h, w * ratio), h); c.drawRoundRect(r, h / 2, h / 2, p);
            }
        }
    }

    /** Фиксированная высота, даже если родитель передал WRAP_CONTENT. */
    static void fixedHeight(View v, int hPx) { v.setMinimumHeight(hPx); v.setTag(hPx); }

    static int measureFixed(View v, int wSpec, int hSpec) {
        int h = v.getTag() instanceof Integer ? (Integer) v.getTag() : 0;
        if (View.MeasureSpec.getMode(hSpec) == View.MeasureSpec.EXACTLY) h = View.MeasureSpec.getSize(hSpec);
        return h;
    }

    public static Bar bar(Context c, float ratio, int color, float hDp) {
        Bar b = new Bar(c, ratio, color);
        fixedHeight(b, dp(hDp));
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp)));
        return b;
    }

    /** Столбики по месяцам: нижняя часть — топливо (белая), верхняя — остальное (серая). */
    public static final class Bars extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final long[] a, b;
        private final String[] labels;
        private final int highlight;

        public Bars(Context c, long[] fuel, long[] other, String[] labels, int highlight) {
            super(c);
            this.a = fuel; this.b = other; this.labels = labels; this.highlight = highlight;
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(MEDIUM);
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(View.MeasureSpec.getSize(w), measureFixed(this, w, h));
        }

        @Override protected void onDraw(Canvas c) {
            int n = a.length;
            float w = getWidth(), h = getHeight();
            float labelH = dp(20);
            float chartH = h - labelH - dp(4);
            long max = 1;
            for (int i = 0; i < n; i++) max = Math.max(max, a[i] + b[i]);
            float slot = w / n;
            float bw = Math.min(dp(26), slot * 0.62f);
            float rad = Math.min(dp(5), bw / 3);
            p.setTextSize(dp(11));
            for (int i = 0; i < n; i++) {
                float cx = slot * i + slot / 2;
                float ha = chartH * a[i] / max, hb = chartH * b[i] / max;
                float base = chartH;
                if (a[i] + b[i] == 0) {
                    p.setColor(TRACK);
                    r.set(cx - bw / 2, base - dp(3), cx + bw / 2, base); c.drawRoundRect(r, dp(1.5f), dp(1.5f), p);
                } else {
                    if (hb > 0) {
                        p.setColor(BAR_DIM);
                        r.set(cx - bw / 2, base - ha - hb, cx + bw / 2, base - ha + rad); c.drawRoundRect(r, rad, rad, p);
                    }
                    if (ha > 0) {
                        p.setColor(ACCENT);
                        r.set(cx - bw / 2, base - ha, cx + bw / 2, base); c.drawRoundRect(r, rad, rad, p);
                        if (hb > 0) { p.setColor(CARD); c.drawRect(cx - bw / 2, base - ha - dp(1), cx + bw / 2, base - ha, p); }
                    }
                }
                p.setColor(i == highlight ? TEXT : TEXT3);
                p.setTypeface(i == highlight ? MEDIUM : REGULAR);
                c.drawText(labels[i], cx, h - dp(5), p);
            }
        }
    }

    public static View bars(Context c, long[] fuel, long[] other, String[] labels, int highlight, float hDp) {
        Bars v = new Bars(c, fuel, other, labels, highlight);
        fixedHeight(v, dp(hDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp)));
        return v;
    }

    /** Линия по точкам: значения, подписи под осью (пустые — не подписывать), пунктир — среднее. */
    public static final class Line extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final double[] v;
        private final String[] labels;
        private final String unit;
        private final int decimals;
        double ref = Double.NaN;   // опорная линия (норма расхода)
        String refLabel;

        public Line setRef(double value, String label) { ref = value; refLabel = label; invalidate(); return this; }

        public Line(Context c, double[] values, String[] labels, String unit, int decimals) {
            super(c);
            this.v = values; this.labels = labels; this.unit = unit; this.decimals = decimals;
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(View.MeasureSpec.getSize(w), measureFixed(this, w, h));
        }

        String fmt(double x) { return (decimals == 0 ? Fmt.num(Math.round(x)) : (decimals == 1 ? Fmt.d1(x) : Fmt.d2(x))) + unit; }

        @Override protected void onDraw(Canvas c) {
            int n = v.length;
            if (n == 0) return;
            float w = getWidth(), h = getHeight();
            float top = dp(18), bottom = h - dp(22), left = dp(6), right = w - dp(6);
            double mn = Double.MAX_VALUE, mx = -Double.MAX_VALUE, sum = 0;
            int iMin = 0, iMax = 0;
            for (int i = 0; i < n; i++) {
                if (v[i] < mn) { mn = v[i]; iMin = i; }
                if (v[i] > mx) { mx = v[i]; iMax = i; }
                sum += v[i];
            }
            double avg = sum / n;
            double dataMn = mn, dataMx = mx;
            if (!Double.isNaN(ref)) { mn = Math.min(mn, ref); mx = Math.max(mx, ref); }
            double pad = Math.max((mx - mn) * 0.15, Math.abs(mx) * 0.03 + 1e-6);
            double lo = mn - pad, hi = mx + pad;
            float step = n > 1 ? (right - left) / (n - 1) : 0;
            // среднее — пунктир
            float ya = (float) (bottom - (avg - lo) / (hi - lo) * (bottom - top));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(BAR_DIM);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[] { dp(4), dp(4) }, 0));
            c.drawLine(left, ya, right, ya, p);
            if (!Double.isNaN(ref)) {
                float yr = (float) (bottom - (ref - lo) / (hi - lo) * (bottom - top));
                p.setColor(WARN);
                p.setPathEffect(new android.graphics.DashPathEffect(new float[] { dp(2), dp(3) }, 0));
                c.drawLine(left, yr, right, yr, p);
                p.setPathEffect(null);
                if (refLabel != null) {
                    p.setStyle(Paint.Style.FILL);
                    p.setTextSize(dp(10.5f));
                    p.setTextAlign(Paint.Align.LEFT);
                    c.drawText(refLabel, left + dp(2), yr - dp(4), p);
                    p.setStyle(Paint.Style.STROKE);
                }
            }
            p.setPathEffect(null);
            // линия
            path.reset();
            for (int i = 0; i < n; i++) {
                float x = n > 1 ? left + step * i : (left + right) / 2;
                float y = (float) (bottom - (v[i] - lo) / (hi - lo) * (bottom - top));
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            p.setColor(ACCENT);
            p.setStrokeWidth(dp(2.2f));
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawPath(path, p);
            // точки и подписи
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(11));
            // подписи по оси X не налезают друг на друга: показываем каждую stride-ю
            float lw = 0;
            if (labels != null) for (String l : labels) if (l != null) lw = Math.max(lw, p.measureText(l));
            int slots = Math.max(2, (int) ((right - left) / (lw + dp(14))));
            int stride = Math.max(1, (int) Math.ceil((n - 1) / (double) (slots - 1)));
            for (int i = 0; i < n; i++) {
                float x = n > 1 ? left + step * i : (left + right) / 2;
                float y = (float) (bottom - (v[i] - lo) / (hi - lo) * (bottom - top));
                boolean mark = i == iMin || i == iMax || i == n - 1;
                if (n <= 16 || mark) {
                    p.setColor(CARD);
                    c.drawCircle(x, y, dp(mark ? 4.5f : 3.2f), p);
                    p.setColor(i == n - 1 ? ACCENT : (mark ? TEXT : TEXT2));
                    c.drawCircle(x, y, dp(mark ? 3.2f : 2f), p);
                }
                if (mark && n > 1) {
                    p.setColor(i == n - 1 ? TEXT : TEXT2);
                    p.setTypeface(i == n - 1 ? MEDIUM : REGULAR);
                    float tx = Math.max(left + dp(18), Math.min(right - dp(18), x));
                    float ty = (i == iMin && i != iMax) ? y + dp(15) : y - dp(8);
                    if (ty > bottom + dp(2)) ty = y - dp(8);
                    if (ty < dp(11)) ty = y + dp(15);
                    c.drawText(fmt(v[i]), tx, ty, p);
                }
                if (labels != null && i < labels.length && labels[i] != null && !labels[i].isEmpty() && labelShown(i, n, stride)) {
                    p.setColor(TEXT3);
                    p.setTypeface(REGULAR);
                    p.setTextAlign(i == 0 ? Paint.Align.LEFT : i == n - 1 ? Paint.Align.RIGHT : Paint.Align.CENTER);
                    float tx = i == 0 ? left : i == n - 1 ? right : x;
                    c.drawText(labels[i], tx, h - dp(5), p);
                    p.setTextAlign(Paint.Align.CENTER);
                }
            }
        }
    }

    /** Первая, последняя и каждая stride-я (кроме слишком близких к последней). */
    static boolean labelShown(int i, int n, int stride) {
        if (i == 0 || i == n - 1) return true;
        return i % stride == 0 && (n - 1 - i) >= Math.max(1, stride * 0.7);
    }

    public static Line line(Context c, double[] values, String[] labels, String unit, int decimals, float hDp) {
        Line v = new Line(c, values, labels, unit, decimals);
        fixedHeight(v, dp(hDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp)));
        return v;
    }

    /** Флажок-строка: квадратик + текст + пояснение (чек-листы, список покупок). */
    public static LinearLayout checkRow(Context c, boolean on, CharSequence title, CharSequence sub, View.OnClickListener click) {
        LinearLayout r = row(c);
        r.setGravity(Gravity.TOP);
        r.setPadding(dp(14), dp(11), dp(14), dp(11));
        r.setMinimumHeight(dp(52));
        r.setBackground(pressable(0x00000000, 0, 0));
        FrameLayout box = new FrameLayout(c);
        box.setBackground(round(on ? ACCENT : 0x00000000, on ? 0 : BORDER_HI, 7));
        if (on) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(new Icons(Icons.CHECK, ON_ACCENT));
            box.addView(iv, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        }
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(24), dp(24));
        bl.setMargins(0, dp(1), 0, 0);
        r.addView(box, bl);
        LinearLayout tx = col(c);
        tx.setPadding(dp(12), 0, 0, 0);
        TextView t = text(c, title, 15, on ? TEXT3 : TEXT, !on);
        if (on) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        tx.addView(t);
        if (sub != null && sub.length() > 0) tx.addView(small(c, sub), margins(lpW(), 0, 2, 0, 0));
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setOnClickListener(click);
        r.setContentDescription((on ? "Отмечено: " : "Не отмечено: ") + title);
        return r;
    }

    /** Поменять состояние флажка на месте (без перерисовки экрана). */
    public static void setChecked(LinearLayout r, boolean on) {
        Context c = r.getContext();
        FrameLayout box = (FrameLayout) r.getChildAt(0);
        box.removeAllViews();
        box.setBackground(round(on ? ACCENT : 0x00000000, on ? 0 : BORDER_HI, 7));
        if (on) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(new Icons(Icons.CHECK, ON_ACCENT));
            box.addView(iv, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
            box.setScaleX(0.6f); box.setScaleY(0.6f);
            box.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
        }
        TextView t = (TextView) ((LinearLayout) r.getChildAt(1)).getChildAt(0);
        t.setTextColor(on ? TEXT3 : TEXT);
        t.setTypeface(on ? REGULAR : MEDIUM);
        t.setPaintFlags(on ? t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG : t.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        CharSequence title = t.getText();
        r.setContentDescription((on ? "Отмечено: " : "Не отмечено: ") + title);
    }
}
