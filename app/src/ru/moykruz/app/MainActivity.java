package ru.moykruz.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;

/** Единственный экран приложения: верхняя панель, содержимое и нижняя навигация из четырёх разделов и кнопки «+». */
public class MainActivity extends Activity {
    // разделы нижней панели
    // v2.0: четыре раздела внизу и кнопка «+» точно по центру; «Машина» (профиль, документы, настройки) — значок справа вверху
    public static final int TAB_HOME = 0, TAB_SVC = 1, TAB_MONEY = 2, TAB_REF = 3, TAB_COUNT = 4;
    static final String[] TAB_LABELS = { "Главная", "ТО", "Расходы", "Справочник" };
    static final String[] TAB_TITLES = { "Мой Круз", "Обслуживание", "Расходы", "Справочник" };
    static final int[] TAB_ICONS = { Icons.GAUGE, Icons.WRENCH, Icons.WALLET, Icons.LIBRARY };

    // вложенные страницы
    public static final int P_TAB = 0, P_DIY = 1, P_SEARCH = 2, P_MORE = 3, P_JOURNAL = 4, P_HISTORY = 5, P_DOCS = 6,
            P_CAR = 7, P_WEATHER = 8, P_TIRES = 9, P_SHOP = 10, P_DATES = 11, P_CHECK = 12;
    // разделы страницы P_MORE (аргумент)
    public static final int MORE_DATA = 0, MORE_WIDGET = 1, MORE_NOTIF = 2;

    static final int REQ_EXPORT = 11, REQ_IMPORT = 12, REQ_NOTIF = 13, REQ_CAP_DOC = 14, REQ_PICK_DOC = 15, REQ_CAP_QR = 16,
            REQ_PICK_QR = 17, REQ_SAVE_FILE = 18, REQ_STORAGE = 19, REQ_VOICE = 20, REQ_VOICE_ODO = 21;
    public static final String ACT_FUEL = "ru.moykruz.app.action.FUEL", ACT_ODO = "ru.moykruz.app.action.ODO",
            ACT_QR = "ru.moykruz.app.action.QR", ACT_SEARCH = "ru.moykruz.app.action.SEARCH",
            ACT_HISTORY = "ru.moykruz.app.action.HISTORY", ACT_SVC_DONE = "ru.moykruz.app.action.SVC_DONE",
            ACT_OSAGO = "ru.moykruz.app.action.OSAGO", ACT_WEATHER = "ru.moykruz.app.action.WEATHER", ACT_CAR = "ru.moykruz.app.action.CAR";
    int pendingDocCat = -1;
    byte[] pendingFile;

    public Kb kb;
    /** Справочник разбирается один раз на процесс (а не при каждом пересоздании экрана). */
    static Kb kbCache;
    public OwnerBook book;
    public Weather wx;
    public boolean wxLoading;
    public String wxError;

    // состояние экранов
    public int tab = TAB_HOME;
    public int refSeg = 0, partCat = 0, codeFilter = 0, yearSel = 0, moneySeg = 0, journalCat = -1, chartSeg = 0;
    public boolean homeAll;
    public String codeQuery = "", searchQuery = "";
    final ArrayList<int[]> stack = new ArrayList<>();   // {вид страницы, аргумент}

    LinearLayout topBar, nav;
    FrameLayout content, frame;
    ScrollView scroll;
    Fx.Snack snack;
    int navDir;            // направление анимации следующей перерисовки: 1 вперёд, -1 назад, 0 вкладка, 2 без анимации
    String navSig = "";    // нижняя панель перестраивается, только если что-то в ней поменялось
    boolean themeLight;
    public final Handler ui = new Handler(Looper.getMainLooper());
    boolean dirty;   // изменения, которые надо сохранить при сворачивании (калькулятор поездки)

    // ------------------------------------------------------------------ жизненный цикл

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.density = getResources().getDisplayMetrics().density;
        themeLight = Ui.applyTheme(this);
        Ui.styleWindow(this);

        kb = loadKb(this);
        book = Store.load(this);
        extRev = Store.externalRev(this);
        if (book.cityIdx >= kb.cities.size()) book.cityIdx = 0;
        wx = Store.loadWeather(this, book.cityIdx);
        yearSel = today().get(Calendar.YEAR);

        // ключ "tab2": старый "tab" (v1.x) означал другие разделы — его не читаем
        tab = Math.max(0, Math.min(TAB_COUNT - 1, Store.prefs(this).getInt("tab2", TAB_HOME)));
        refSeg = Store.prefs(this).getInt("ref_seg", 0);
        moneySeg = Store.prefs(this).getInt("money_seg", 0) == 1 ? 1 : 0;
        if (saved != null) {
            tab = Math.max(0, Math.min(TAB_COUNT - 1, saved.getInt("tab", tab)));
            refSeg = saved.getInt("refSeg", refSeg);
            partCat = saved.getInt("partCat", 0);
        }
        stack.add(new int[] { P_TAB, tab });

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        topBar = Ui.row(this);
        topBar.setPadding(Ui.dp(8), 0, Ui.dp(6), 0);
        root.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(58)));
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(Ui.divider(this));
        nav = Ui.row(this);
        nav.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(66)));
        frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        snack = new Fx.Snack(frame);
        setContentView(frame);
        if (Build.VERSION.SDK_INT >= 35) {
            // Android 15+: приложение рисуется под системными панелями — отступаем сами (и от клавиатуры)
            frame.setOnApplyWindowInsetsListener((v, ins) -> {
                android.graphics.Insets bars = ins.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = ins.getInsets(android.view.WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
                return android.view.WindowInsets.CONSUMED;
            });
        }

        ReminderJob.schedule(this);
        navDir = 2;
        render(false);
        handleViewIntent(getIntent());
        if (saved == null) handleAction(getIntent());
    }

    /** Ярлыки на значке, виджет и уведомления открывают нужное действие сразу. */
    void handleAction(Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String act = intent.getAction();
        int svc = intent.getIntExtra("svc", -1);
        boolean svcOk = svc >= 0 && svc < book.svcItems().size();
        intent.setAction(null);
        while (stack.size() > 1) stack.remove(stack.size() - 1);
        switch (act) {
            case ACT_HISTORY: setTab(TAB_SVC); if (svcOk) open(P_HISTORY, svc); break;
            case ACT_SVC_DONE: setTab(TAB_SVC); if (svcOk) ScreenCar.markSvcDialog(this, svc, false); break;
            case ACT_OSAGO: setTab(TAB_HOME); ScreenCar.editOsago(this); break;
            case ACT_WEATHER: setTab(TAB_HOME); open(P_WEATHER, 0); break;
            case ACT_CAR: setTab(TAB_HOME); break;
            case ACT_FUEL:
                if (intent.hasExtra("qf_amount")) {
                    // «Ещё поля» из быстрой заправки поверх рабочего стола
                    ScreenMoney.Prefill p = new ScreenMoney.Prefill();
                    p.amount = intent.getIntExtra("qf_amount", 0);
                    p.liters = intent.getDoubleExtra("qf_liters", 0);
                    p.odo = intent.getIntExtra("qf_odo", 0);
                    p.full = intent.getBooleanExtra("qf_full", true);
                    p.note = intent.getStringExtra("qf_note");
                    p.date = intent.getStringExtra("qf_date");
                    String ph = intent.getStringExtra("qf_photo");
                    if (ph != null) p.photo = Uri.parse(ph);
                    int cat = Math.max(0, Math.min(3, intent.getIntExtra("qf_cat", 0)));
                    setTab(TAB_MONEY); moneySeg = 0; render(false);
                    ScreenMoney.editExpense(this, -1, cat, p);
                } else {
                    quickFuel();
                }
                break;
            case ACT_ODO: setTab(TAB_HOME); ScreenCar.editOdometer(this); break;
            case ACT_QR: scanReceipt(); break;
            case ACT_SEARCH: setTab(tab); open(P_SEARCH, 0); break;
            default:
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleViewIntent(intent);
        handleAction(intent);
    }

    static Kb loadKb(Context c) {
        if (kbCache == null) {
            try { kbCache = new Kb(Store.readAll(c.getAssets().open("kb.json"))); }
            catch (Exception e) { throw new RuntimeException("Не удалось прочитать справочник", e); }
        }
        return kbCache;
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        Ui.density = getResources().getDisplayMetrics().density;
        if (Ui.themeMode(this) != Ui.TH_DARK && Ui.themeMode(this) != Ui.TH_LIGHT && Ui.applyTheme(this) != themeLight) { recreate(); return; }
        navSig = "";
        navDir = 2;
        render(true);
    }

    /** Сменить тему оформления: сохраняем выбор и пересоздаём экран. */
    public void applyThemeChoice(int mode) {
        Store.prefs(this).edit().putInt("app_theme", mode).apply();
        Widget.updateAll(this, book);
        recreate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // заправку, чек или пробег могли записать быстрые окна поверх рабочего стола — перечитать
        long rev = Store.externalRev(this);
        if (rev != extRev) {
            extRev = rev;
            book = Store.load(this);
            if (book.cityIdx >= kb.cities.size()) book.cityIdx = 0;
            render(true);
        }
        if (wx == null || System.currentTimeMillis() - wx.fetchedAtMs > 60 * 60 * 1000L) refreshWeather();
        maybeAskNotifications();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> { try { Backup.weeklyIfDue(app); } catch (Throwable ignored) { } }, "backup").start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (dirty) { Store.save(this, book); dirty = false; }
        Store.prefs(this).edit().putInt("tab2", tab).putInt("ref_seg", refSeg).putInt("money_seg", moneySeg).apply();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putInt("refSeg", refSeg);
        out.putInt("partCat", partCat);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (stack.size() > 1) { back(); return; }
        if (tab != TAB_HOME) { setTab(TAB_HOME); return; }
        super.onBackPressed();
    }

    // ------------------------------------------------------------------ данные

    public Calendar today() { return Calendar.getInstance(); }

    /** Сохранить и перерисовать текущий экран, не сбрасывая прокрутку. */
    public void changed() {
        Store.saveAsync(this, book);
        dirty = false;
        navDir = 2;
        render(true);
    }

    /** Снекбар «Удалено · Отменить». */
    public void showUndo(String text, Runnable undo) {
        if (snack != null) snack.show(text, undo == null ? null : "Отменить", undo);
    }

    public void copy(String text, String what) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(what, text));
        if (Build.VERSION.SDK_INT < 33) Dlg.toast(this, "Скопировано: " + text);   // Android 13+ показывает своё уведомление
    }

    public void hideKeyboard() {
        View f = getCurrentFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (f != null && im != null) im.hideSoftInputFromWindow(f.getWindowToken(), 0);
    }

    // ------------------------------------------------------------------ навигация

    public void setTab(int t) {
        hideKeyboard();
        tab = t;
        stack.clear();
        stack.add(new int[] { P_TAB, t });
        navDir = 0;
        render(false);
    }

    public void open(int kind, int arg) {
        hideKeyboard();
        stack.add(new int[] { kind, arg });
        navDir = 1;
        render(false);
    }

    public void back() {
        hideKeyboard();
        if (stack.size() > 1) stack.remove(stack.size() - 1);
        navDir = -1;
        render(false);
    }

    int[] page() { return stack.get(stack.size() - 1); }

    /** Полная перерисовка текущей страницы. keepScroll — сохранить позицию прокрутки. */
    public void render(boolean keepScroll) {
        int oldY = (keepScroll && scroll != null) ? scroll.getScrollY() : 0;
        int[] pg = page();
        int dir = navDir;
        navDir = 2;
        book.setCache(true);   // расчёты (ТО, расход, напоминания) — один раз на перерисовку
        try {
            render0(pg, oldY, dir);
        } finally {
            book.setCache(false);
        }
    }

    boolean wide() {
        android.content.res.Configuration c = getResources().getConfiguration();
        return c.screenWidthDp >= 600;
    }

    void render0(int[] pg, int oldY, int dir) {
        buildTopBar(pg);
        content.removeAllViews();
        scroll = null;
        if (pg[0] == P_SEARCH) {
            ScreenSearch.build(this, content);
        } else {
            boolean pull = (pg[0] == P_TAB && tab == TAB_HOME) || pg[0] == P_WEATHER;
            Fx.PullScroll sv = new Fx.PullScroll(this);
            if (pull) sv.onRefresh = () -> { refreshWeather(); render(true); };
            sv.setFillViewport(true);
            sv.setClipToPadding(false);
            LinearLayout body = Ui.col(this);
            body.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(28));
            switch (pg[0]) {
                case P_DIY: ScreenRef.buildDiyDetail(this, body, pg[1]); break;
                case P_MORE: ScreenMore.build(this, body, pg[1]); break;
                case P_CAR: ScreenCar.build(this, body); break;
                case P_WEATHER: ScreenWeather.build(this, body); break;
                case P_JOURNAL: ScreenMoney.buildJournalPage(this, body); break;
                case P_HISTORY: ScreenCar.buildHistory(this, body, pg[1]); break;
                case P_DOCS: Docs.build(this, body); break;
                case P_TIRES: ScreenExtra.buildTires(this, body); break;
                case P_SHOP: ScreenExtra.buildShop(this, body); break;
                case P_DATES: ScreenExtra.buildDates(this, body); break;
                case P_CHECK: ScreenCheck.build(this, body, pg[1]); break;
                default:
                    switch (tab) {
                        case TAB_SVC: ScreenService.build(this, body); break;
                        case TAB_MONEY: ScreenMoney.build(this, body); break;
                        case TAB_REF: ScreenRef.build(this, body); break;
                        default: ScreenHome.build(this, body);
                    }
            }
            View inner = body;
            if (wide()) {
                boolean twoCol = pg[0] == P_TAB || pg[0] == P_CAR || pg[0] == P_WEATHER || pg[0] == P_TIRES;
                if (twoCol) inner = Fx.twoColumns(body);
                else {
                    // на широком экране одноколоночные страницы не растягиваем на всю ширину
                    int side = Math.max(Ui.dp(16), (getResources().getDisplayMetrics().widthPixels - Ui.dp(720)) / 2);
                    body.setPadding(side, body.getPaddingTop(), side, body.getPaddingBottom());
                }
            }
            sv.addView(inner);
            content.addView(sv);
            if (pull) sv.attachHint(content);
            scroll = sv;
            if (oldY > 0) sv.post(() -> sv.scrollTo(0, oldY));
            if (dir != 2) Fx.enter(inner, dir);
        }
        buildNav();
    }

    void buildTopBar(int[] pg) {
        topBar.removeAllViews();
        String title;
        boolean sub = stack.size() > 1;
        switch (pg[0]) {
            case P_DIY: title = kb.diy.get(pg[1]).reference ? "Справочник" : "Сделай сам"; break;
            case P_SEARCH: title = "Поиск"; break;
            case P_MORE: title = pg[1] == MORE_WIDGET ? "Виджет и ярлыки" : pg[1] == MORE_NOTIF ? "Уведомления" : "Данные и обмен с ПК"; break;
            case P_CAR: title = "Машина"; break;
            case P_WEATHER: title = "Погода и сезон"; break;
            case P_JOURNAL: title = "Все записи"; break;
            case P_HISTORY: title = "История замен"; break;
            case P_DOCS: title = "Документы и фото"; break;
            case P_TIRES: title = "Шины"; break;
            case P_SHOP: title = "Список покупок"; break;
            case P_DATES: title = "Напоминания по датам"; break;
            case P_CHECK: title = ScreenCheck.title(pg[1]); break;
            default: title = TAB_TITLES[tab];
        }
        if (sub) topBar.addView(Ui.iconButton(this, Icons.BACK, "Назад", v -> back()));
        else topBar.addView(Ui.hspace(this, 10));
        TextView t = Ui.oneLine(Ui.text(this, title, 21, Ui.TEXT, true));
        t.setPadding(Ui.dp(sub ? 4 : 0), 0, 0, 0);
        topBar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!sub) {
            topBar.addView(Ui.iconButton(this, Icons.SEARCH, "Поиск", v -> open(P_SEARCH, 0)));
            topBar.addView(Ui.iconButton(this, Icons.CAR, "Машина: документы, данные, настройки", v -> open(P_CAR, 0)));
        }
    }

    void buildNav() {
        String sig = tab + "/" + (page()[0] == P_CAR) + "/" + svcAttention() + "/" + Ui.ACCENT;
        if (sig.equals(navSig) && nav.getChildCount() > 0) return;   // ничего не поменялось — панель не трогаем
        navSig = sig;
        nav.removeAllViews();
        for (int slot = 0; slot < 5; slot++) {
            if (slot == 2) { nav.addView(plusButton(), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)); continue; }
            final int idx = slot < 2 ? slot : slot - 1;
            boolean act = (idx == tab) && page()[0] != P_CAR;
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER);
            item.setBackground(Ui.pressable(0x00000000, 0, 14));
            FrameLayout pill = new FrameLayout(this);
            pill.setBackground(act ? Ui.round(Ui.ICONBOX, 0, 14) : null);
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageDrawable(new Icons(TAB_ICONS[idx], act ? Ui.TEXT : Ui.TEXT3));
            pill.addView(iv, new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
            item.addView(pill, new LinearLayout.LayoutParams(Ui.dp(54), Ui.dp(30)));
            TextView l = Ui.oneLine(Ui.text(this, TAB_LABELS[idx], 11.5f, act ? Ui.TEXT : Ui.TEXT3, act));
            // подписи вкладок растут не больше чем на 15 %: иначе «Справочник» обрезается
            float fs = getResources().getConfiguration().fontScale;
            if (fs > 1.15f) l.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11.5f * 1.15f / fs);
            l.setGravity(Gravity.CENTER);
            item.addView(l, Ui.margins(Ui.lpWrap(), 0, 2, 0, 0));
            int badge = idx == TAB_SVC ? svcAttention() : 0;
            if (badge > 0) {
                // точка-счётчик на «ТО»: жёлтая — скоро, красная — пора
                TextView dot = Ui.text(this, "", 1, 0, false);
                dot.setBackground(Ui.round(badge >= 2 ? Ui.CRIT : Ui.WARN, Ui.BG, 6));
                FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(Ui.dp(10), Ui.dp(10), Gravity.TOP | Gravity.END);
                dl.setMargins(0, Ui.dp(3), Ui.dp(12), 0);
                pill.addView(dot, dl);
            }
            item.setOnClickListener(v -> {
                Fx.tick(v);
                if (idx == tab && stack.size() == 1 && scroll != null) scroll.smoothScrollTo(0, 0);
                else setTab(idx);
            });
            item.setContentDescription(TAB_LABELS[idx]);
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
    }

    /** 0 — всё спокойно, 1 — есть «скоро», 2 — есть «пора» (красное). */
    int svcAttention() {
        int r = 0;
        Calendar t = today();
        for (OwnerBook.Svc s : book.svcItems()) r = Math.max(r, ScreenService.level(book, s, t));
        return r;
    }

    View plusButton() {
        FrameLayout f = new FrameLayout(this);
        FrameLayout c = new FrameLayout(this);
        c.setBackground(Ui.pressable(Ui.ACCENT, 0, 20));
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageDrawable(new Icons(Icons.PLUS, Ui.ON_ACCENT));
        c.addView(iv, new FrameLayout.LayoutParams(Ui.dp(26), Ui.dp(26), Gravity.CENTER));
        c.setContentDescription("Добавить: заправку, чек, расход, замену, пробег, документ");
        c.setOnClickListener(v -> { Fx.tick(v); showAddSheet(); });
        // долгое нажатие — сразу заправка
        c.setOnLongClickListener(v -> { Fx.confirmTick(v); quickFuel(); return true; });
        f.addView(c, new FrameLayout.LayoutParams(Ui.dp(56), Ui.dp(46), Gravity.CENTER));
        return f;
    }

    /** Одна кнопка «+» на всё приложение: шесть самых частых действий. */
    public void showAddSheet() {
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.round(Ui.CARD2, Ui.BORDER, 22));
        box.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(18));
        View grip = new View(this);
        grip.setBackground(Ui.round(Ui.BORDER_HI, 0, 3));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(4));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(grip, gl);
        box.addView(Ui.text(this, "Добавить", 18, Ui.TEXT, true), Ui.margins(Ui.lpW(), 4, 12, 0, 12));
        Object[][] acts = {
                { Icons.FUEL, "Заправка", "литры и сумма" },
                { Icons.QR, "Чек по QR", "без ввода" },
                { Icons.WALLET, "Расход", "ТО, запчасти" },
                { Icons.WRENCH, "Замена", "масло, фильтры" },
                { Icons.GAUGE, "Пробег", "по одометру" },
                { Icons.IMAGE, "Документ", "фото, PDF" },
                { Icons.MIC, "Голосом", "«заправка 40 литров 2500»" },
                { Icons.CART, "В покупки", "запчасти к замене" },
        };
        LinearLayout row = null;
        for (int i = 0; i < acts.length; i++) {
            final int k = i;
            if (i % 2 == 0) { row = Ui.row(this); row.setBaselineAligned(false); box.addView(row, Ui.margins(Ui.lpW(), 0, i == 0 ? 0 : 8, 0, 0)); }
            LinearLayout t = Ui.row(this);
            t.setBackground(Ui.pressable(k == 0 ? Ui.ACCENT : Ui.CARD, k == 0 ? 0 : Ui.BORDER, 16));
            t.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(8), Ui.dp(12));
            t.addView(Ui.icon(this, (Integer) acts[i][0], 22, k == 0 ? Ui.ON_ACCENT : Ui.TEXT));
            LinearLayout tx = Ui.col(this);
            tx.setPadding(Ui.dp(10), 0, 0, 0);
            tx.addView(Ui.oneLine(Ui.text(this, (String) acts[i][1], 15, k == 0 ? Ui.ON_ACCENT : Ui.TEXT, true)));
            tx.addView(Ui.oneLine(Ui.text(this, (String) acts[i][2], 11.5f, k == 0 ? Ui.ON_ACCENT_DIM : Ui.TEXT3, false)));
            t.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            t.setContentDescription((String) acts[i][1]);
            t.setOnClickListener(v -> { d.dismiss(); addAction(k); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i % 2 == 0 ? 0 : Ui.dp(4), 0, i % 2 == 0 ? Ui.dp(4) : 0, 0);
            row.addView(t, lp);
        }
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            android.view.WindowManager.LayoutParams a = w.getAttributes();
            a.y = Ui.dp(8);
            a.horizontalMargin = 0;
            w.setAttributes(a);
            w.getDecorView().setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);   // выезжает снизу
            if (wide()) w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels, Ui.dp(560)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        lastSheet = d;
    }

    android.app.Dialog lastSheet;   // для проверок
    long extRev;                    // метка данных, записанных быстрыми окнами

    void addAction(int k) {
        switch (k) {
            case 0: quickFuel(); break;
            case 1: scanReceipt(); break;
            case 2: Dlg.choice(this, "Какой расход?", new String[] { "ТО и сервис", "Запчасти", "Прочее: мойка, штрафы, стоянка, ОСАГО" }, -1,
                    i -> ScreenMoney.editExpense(this, -1, i + 1)); break;
            case 3: {
                java.util.List<OwnerBook.Svc> items = book.svcItems();
                String[] n = new String[items.size() + 1];
                for (int i = 0; i < items.size(); i++) n[i] = items.get(i).name;
                n[items.size()] = "Другое — добавить пункт…";
                Dlg.choice(this, "Что заменили?", n, -1, i -> {
                    if (i < items.size()) ScreenCar.markSvcDialog(this, i, false);
                    else ScreenCar.addCustomSvc(this);
                });
                break;
            }
            case 4: ScreenCar.editOdometer(this); break;
            case 6: startVoice(REQ_VOICE); break;
            case 7: Dlg.choice(this, "Список покупок", new String[] { "Собрать к замене (с артикулами)", "Добавить вручную", "Открыть список" }, -1, i -> {
                if (i == 0) ScreenExtra.pickKit(this);
                else { if (page()[0] != P_SHOP) open(P_SHOP, 0); if (i == 1) ScreenExtra.editShop(this, null); }
            }); break;
            default: Dlg.choice(this, "Документ", new String[] { "Сфотографировать", "Выбрать из галереи или файлов" }, -1,
                    i -> { if (i == 0) captureDoc(-1); else pickDoc(-1); });
        }
    }

    // ------------------------------------------------------------------ погода

    public void refreshWeather() {
        if (wxLoading) return;
        wxLoading = true;
        wxError = null;
        final int city = book.cityIdx;
        final Kb.City cc = kb.cities.get(city);
        new Thread(() -> {
            String js = null;
            try { js = Weather.download(cc.lat, cc.lon); } catch (Exception ignored) { }
            final String res = js;
            ui.post(() -> {
                wxLoading = false;
                long now = System.currentTimeMillis();
                Weather w = res == null ? null : Weather.parse(res, now);
                if (w != null && city == book.cityIdx) {
                    wx = w;
                    Store.saveWeather(this, city, res, now);
                    Widget.updateAll(this, book);
                } else if (w == null) {
                    wxError = "Нет связи с сервером погоды. Проверьте интернет и нажмите «Обновить».";
                }
                if ((stack.size() == 1 && tab == TAB_HOME) || page()[0] == P_WEATHER) render(true);
            });
        }, "weather").start();
    }

    // ------------------------------------------------------------------ обмен с ПК

    public void exportToFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, Store.FILE);
        try { startActivityForResult(i, REQ_EXPORT); } catch (Exception e) { Dlg.toast(this, "Не найдено приложение «Файлы»"); }
    }

    public void importFromFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "application/json", "text/plain", "application/octet-stream", "*/*" });
        try { startActivityForResult(i, REQ_IMPORT); } catch (Exception e) { Dlg.toast(this, "Не найдено приложение «Файлы»"); }
    }

    /** Отправить файл данных (Telegram, почта, Диск) — самый простой способ перенести его на компьютер. */
    public void shareDataFile() {
        try {
            File dir = new File(getCacheDir(), "share");
            dir.mkdirs();
            File f = new File(dir, Store.FILE);
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(book.toJson().getBytes(StandardCharsets.UTF_8)); }
            Uri uri = Uri.parse("content://" + ShareProvider.AUTHORITY + "/" + Store.FILE);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, "Мой Круз — данные");
            i.setClipData(ClipData.newRawUri(Store.FILE, uri));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Отправить файл данных"));
        } catch (Exception e) {
            Dlg.toast(this, "Не получилось подготовить файл");
        }
    }

    public void shareReport() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Chevrolet Cruze — сервисная книжка и итоги");
        i.putExtra(Intent.EXTRA_TEXT, book.reportText(today()));
        startActivity(Intent.createChooser(i, "Поделиться отчётом"));
    }

    void handleViewIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null) return;
        Uri uri = intent.getData();
        intent.setData(null);
        importUri(uri);
    }

    void importUri(Uri uri) {
        try {
            String js = Store.readAll(getContentResolver().openInputStream(uri));
            OwnerBook nb = OwnerBook.fromJson(js);
            if (nb.cityIdx >= kb.cities.size()) nb.cityIdx = 0;
            String msg = "В файле: " + nb.expenses.size() + " " + Fmt.plural(nb.expenses.size(), "запись", "записи", "записей")
                    + " журнала, пробег " + (nb.realOdometerKm > 0 ? Fmt.km(nb.realOdometerKm) : "не указан")
                    + (nb.customParts.isEmpty() ? "" : ", своих артикулов: " + nb.customParts.size()) + ".\n\n"
                    + "Данные на телефоне будут заменены. Текущие сохранятся в резервную копию.";
            Dlg.confirm(this, "Загрузить данные?", msg, "Загрузить", false, () -> {
                try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "before_import.json"))) {
                    out.write(book.toJson().getBytes(StandardCharsets.UTF_8));
                } catch (Exception ignored) { }
                boolean cityChanged = nb.cityIdx != book.cityIdx;
                nb.keepAndroidOnly(book);
                book = nb;
                Store.save(this, book);
                if (cityChanged) { wx = Store.loadWeather(this, book.cityIdx); refreshWeather(); }
                Dlg.toast(this, "Данные загружены");
                setTab(TAB_HOME);
            });
        } catch (Exception e) {
            Dlg.info(this, "Не удалось прочитать файл", "Нужен файл cruze_owner_data.json из программы «Мой Круз» на компьютере.\n\n" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VOICE || req == REQ_VOICE_ODO) {
            if (res != RESULT_OK || data == null) return;
            java.util.ArrayList<String> r = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) onVoice(r, req == REQ_VOICE_ODO);
            return;
        }
        if (res == RESULT_OK && (req == REQ_CAP_DOC || req == REQ_CAP_QR)) {
            // камера записала снимок в cache/cap
            Uri cap = Uri.parse("content://" + ShareProvider.AUTHORITY + "/cap/" + (req == REQ_CAP_DOC ? "doc.jpg" : "receipt.jpg"));
            if (req == REQ_CAP_DOC) Docs.askAndAdd(this, cap, "image/jpeg", pendingDocCat);
            else decodeReceipt(cap, true);
            return;
        }
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_EXPORT) {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception();
                out.write(book.toJson().getBytes(StandardCharsets.UTF_8));
                Dlg.toast(this, "Файл сохранён");
            } catch (Exception e) {
                Dlg.toast(this, "Не удалось сохранить файл");
            }
        } else if (req == REQ_IMPORT) {
            importUri(uri);
        } else if (req == REQ_PICK_DOC) {
            Docs.askAndAdd(this, uri, getContentResolver().getType(uri), pendingDocCat);
        } else if (req == REQ_PICK_QR) {
            decodeReceipt(uri, false);
        } else if (req == REQ_SAVE_FILE && pendingFile != null) {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception();
                out.write(pendingFile);
                Dlg.toast(this, "Файл сохранён");
            } catch (Exception e) {
                Dlg.toast(this, "Не удалось сохранить файл");
            }
            pendingFile = null;
        }
    }

    // ------------------------------------------------------------------ уведомления

    public boolean notificationsAllowed() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Спрашиваем разрешение, когда появилось о чём напоминать (пробег или дата ОСАГО). */
    void maybeAskNotifications() {
        if (Build.VERSION.SDK_INT < 33 || notificationsAllowed()) return;
        if (!ReminderJob.enabled(this) || Store.prefs(this).getBoolean("asked_notif", false)) return;
        if (book.realOdometerKm <= 0 && book.osagoDate.isEmpty()) return;
        Store.prefs(this).edit().putBoolean("asked_notif", true).apply();
        requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF);
    }

    public void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !notificationsAllowed()) {
            if (Store.prefs(this).getBoolean("asked_notif2", false)) {
                openAppSettings();
            } else {
                Store.prefs(this).edit().putBoolean("asked_notif2", true).apply();
                requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF);
            }
        }
    }

    public void openAppSettings() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
        try { startActivity(i); } catch (Exception ignored) { }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == REQ_STORAGE) {
            String w = Backup.runNow(this, book);
            Dlg.toast(this, w == null ? "Не удалось сделать копию" : "Копия: " + w);
            render(true);
            return;
        }
        if (req == REQ_NOTIF && stack.size() > 1 && page()[0] == P_MORE) render(true);
    }

    // ------------------------------------------------------------------ общие куски интерфейса для экранов

    // ------------------------------------------------------------------ камера, документы, чеки, выгрузка

    void startCapture(String name, int req) {
        try {
            File dir = new File(getCacheDir(), "cap");
            dir.mkdirs();
            new File(dir, name).delete();
            Uri out = Uri.parse("content://" + ShareProvider.AUTHORITY + "/cap/" + name);
            Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, out);
            i.setClipData(ClipData.newRawUri(name, out));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, req);
        } catch (Exception e) {
            Dlg.toast(this, "Не найдено приложение камеры");
        }
    }

    void startPick(String[] mimes, int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mimes.length == 1 ? mimes[0] : "*/*");
        if (mimes.length > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
        try { startActivityForResult(i, req); } catch (Exception e) { Dlg.toast(this, "Не найдено приложение «Файлы»"); }
    }

    public void captureDoc(int cat) { pendingDocCat = cat; startCapture("doc.jpg", REQ_CAP_DOC); }

    public void pickDoc(int cat) { pendingDocCat = cat; startPick(new String[] { "image/*", "application/pdf" }, REQ_PICK_DOC); }

    /** Сканировать QR чека: снять камерой или выбрать фото / скриншот электронного чека. */
    /** Чек по QR — живой сканер. */
    public void scanReceipt() {
        try { startActivity(new Intent(this, ScanActivity.class)); }
        catch (Exception e) { scanReceiptLegacy(); }
    }

    /** Быстрая заправка — панель снизу: сумма → «Сохранить». */
    public QuickFuel.Sheet quickFuel() {
        return QuickFuel.show(this, book, null, new QuickFuel.Host() {
            @Override public void saved(QuickFuel.Sheet s, OwnerBook.Expense e, String line, String sub, Runnable undo) {
                s.d.dismiss();
                changed();
                showUndo("Записано: " + line + (sub == null || sub.isEmpty() ? "" : "\n" + sub), () -> { undo.run(); changed(); });
            }
            @Override public void more(ScreenMoney.Prefill p, int cat) { ScreenMoney.editExpense(MainActivity.this, -1, cat, p); }
            @Override public void closed(boolean saved) { }
        });
    }

    /** Значок на рабочем столе: «Заправка» — быстрая заправка, «Чек» — сканер. */
    public void pinShortcut(boolean qr) {
        if (Build.VERSION.SDK_INT < 26) { Dlg.toast(this, "Нужен Android 8 или новее. Ярлыки — долгим нажатием на значок приложения"); return; }
        try {
            android.content.pm.ShortcutManager sm = getSystemService(android.content.pm.ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported()) { Dlg.toast(this, "Рабочий стол не принимает значки от приложений"); return; }
            Intent i = new Intent(this, qr ? ScanActivity.class : QuickFuelActivity.class).setAction(qr ? ACT_QR : ACT_FUEL);
            android.content.pm.ShortcutInfo si = new android.content.pm.ShortcutInfo.Builder(this, qr ? "pin_qr" : "pin_fuel")
                    .setShortLabel(qr ? "Чек" : "Заправка")
                    .setLongLabel(qr ? "Сканировать чек" : "Записать заправку")
                    .setIcon(android.graphics.drawable.Icon.createWithResource(this, qr ? R.drawable.sc_qr : R.drawable.sc_fuel))
                    .setIntent(i).build();
            sm.requestPinShortcut(si, null);
        } catch (Exception e) {
            Dlg.toast(this, "Не получилось добавить значок");
        }
    }

    public void scanReceiptLegacy() {
        Dlg.choice(this, "QR-код чека", new String[] { "Сфотографировать чек", "Выбрать фото или скриншот" }, -1, i -> {
            if (i == 0) startCapture("receipt.jpg", REQ_CAP_QR);
            else startPick(new String[] { "image/*" }, REQ_PICK_QR);
        });
    }

    void decodeReceipt(Uri uri, boolean fromCamera) {
        android.app.ProgressDialog pd = null;
        try {
            pd = new android.app.ProgressDialog(this, Ui.dialogTheme());
            pd.setMessage("Ищу QR-код…");
            pd.setCancelable(false);
            pd.show();
        } catch (Exception ignored) { }
        final android.app.ProgressDialog fpd = pd;
        new Thread(() -> {
            String text = null;
            try {
                android.graphics.Bitmap bm = Docs.decodeScaled(this, uri, 2600);
                if (bm != null) { text = Receipt.decode(bm); bm.recycle(); }
            } catch (Throwable ignored) { }
            final String res = text;
            ui.post(() -> {
                try { if (fpd != null) fpd.dismiss(); } catch (Exception ignored) { }
                Receipt.Info info = Receipt.parse(res);
                if (info == null) {
                    String msg = res == null
                            ? "QR-код не найден. Снимите поближе, чтобы код занимал примерно треть кадра, без бликов и размытия."
                            : "Это не QR-код кассового чека:\n" + (res.length() > 120 ? res.substring(0, 120) + "…" : res);
                    Dlg.builder(this).setTitle("Не получилось").setMessage(msg)
                            .setPositiveButton("Ещё раз", (d, w) -> scanReceipt())
                            .setNeutralButton("Ввести вручную", (d, w) -> ScreenMoney.editExpense(this, -1, 0))
                            .setNegativeButton("Отмена", null).show();
                    return;
                }
                ScreenMoney.fromReceipt(this, info, fromCamera ? uri : null);
            });
        }, "qr").start();
    }

    /** Отдать готовый файл: сохранить через «Файлы» или отправить в другое приложение. */
    public void deliverFile(String name, String mime, byte[] data) {
        Dlg.choice(this, name, new String[] { "Сохранить в файл…", "Отправить (Telegram, почта, Диск…)" }, -1, i -> {
            if (i == 0) {
                pendingFile = data;
                Intent in = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.setType(mime);
                in.putExtra(Intent.EXTRA_TITLE, name);
                try { startActivityForResult(in, REQ_SAVE_FILE); } catch (Exception e) { Dlg.toast(this, "Не найдено приложение «Файлы»"); }
            } else {
                try {
                    File dir = new File(getCacheDir(), "share");
                    dir.mkdirs();
                    try (FileOutputStream out = new FileOutputStream(new File(dir, name))) { out.write(data); }
                    Uri uri = Uri.parse("content://" + ShareProvider.AUTHORITY + "/" + name);
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType(mime);
                    s.putExtra(Intent.EXTRA_STREAM, uri);
                    s.setClipData(ClipData.newRawUri(name, uri));
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, name));
                } catch (Exception e) {
                    Dlg.toast(this, "Не получилось подготовить файл");
                }
            }
        });
    }

    public void exportXlsx() {
        try { deliverFile("Мой Круз — журнал " + Export.stamp(today()) + ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", Export.xlsx(book)); }
        catch (Exception e) { Dlg.toast(this, "Ошибка выгрузки: " + e.getMessage()); }
    }

    public void exportCsv() { deliverFile("cruze_journal_" + Export.stamp(today()) + ".csv", "text/csv", Export.csv(book)); }

    public void exportPdf() {
        try { deliverFile("Chevrolet Cruze — отчёт " + Export.stamp(today()) + ".pdf", "application/pdf", Export.pdf(book, today())); }
        catch (Exception e) { Dlg.toast(this, "Ошибка PDF: " + e.getMessage()); }
    }

    public void pinWidget() {
        try {
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(this);
            if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported())
                m.requestPinAppWidget(new android.content.ComponentName(this, Widget.class), null, null);
        } catch (Exception e) {
            Dlg.toast(this, "Не получилось — добавьте через меню рабочего стола");
        }
    }

    public void addTile() {
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            android.app.StatusBarManager sb = getSystemService(android.app.StatusBarManager.class);
            sb.requestAddTileService(new android.content.ComponentName(this, FuelTile.class), getString(R.string.tile_fuel),
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.wi_fuel), getMainExecutor(), r -> {
                        if (r == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) ui.post(() -> Dlg.toast(this, "Плитка уже в шторке"));
                    });
        } catch (Exception e) {
            Dlg.toast(this, "Откройте шторку → «Изменить» и перетащите плитку «Заправка»");
        }
    }

    // ------------------------------------------------------------------ голосовой ввод

    public void startVoice(int req) {
        Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, req == REQ_VOICE_ODO ? "Скажите пробег: «сто сорок три тысячи двести»"
                : "Например: «заправка сорок литров две тысячи пятьсот» или «мойка шестьсот рублей»");
        try { startActivityForResult(i, req); }
        catch (Exception e) {
            Dlg.info(this, "Голосовой ввод недоступен", "На телефоне не найден сервис распознавания речи. Установите приложение Google "
                    + "или «Яндекс» с голосовым поиском — и кнопка микрофона заработает.");
        }
    }

    /** Разобрать варианты распознавания: берём первый, который удалось понять. */
    void onVoice(java.util.List<String> variants, boolean odoOnly) {
        Voice.Result best = null;
        for (String v : variants) {
            Voice.Result r = Voice.parse(v);
            if (odoOnly && r.kind != Voice.K_ODO) {
                // в окне пробега любое крупное число — это пробег
                Voice.Result o = Voice.parse("пробег " + v);
                if (o.kind == Voice.K_ODO) r = o;
            }
            if (r.kind != Voice.K_NONE) { best = r; break; }
        }
        if (best == null) {
            Dlg.confirm(this, "Не понял", "«" + variants.get(0) + "»\n\nСкажите сумму или пробег числом, например: «заправка 40 литров 2500 рублей», "
                    + "«мойка 600», «пробег 143 200».", "Ещё раз", false, () -> startVoice(odoOnly ? REQ_VOICE_ODO : REQ_VOICE));
            return;
        }
        if (best.kind == Voice.K_ODO) { ScreenCar.editOdometer(this, best.odo, "Распознано: «" + best.text + "»"); return; }
        ScreenMoney.Prefill p = new ScreenMoney.Prefill();
        p.amount = best.amount;
        p.liters = best.liters;
        p.odo = best.odo;
        p.full = best.kind == Voice.K_FUEL ? best.full : null;
        p.note = best.note.isEmpty() ? null : best.note;
        p.intro = "Распознано: «" + best.text + "». Проверьте и сохраните.";
        if (stack.size() == 1 && tab != TAB_MONEY) setTab(TAB_MONEY);
        ScreenMoney.editExpense(this, -1, best.category, p);
    }

    public void backupNow() {
        if (Backup.needsPermission(this)) { requestPermissions(new String[] { Manifest.permission.WRITE_EXTERNAL_STORAGE }, REQ_STORAGE); return; }
        String w = Backup.runNow(this, book);
        Dlg.toast(this, w == null ? "Не удалось сделать копию" : "Копия: " + w);
        render(true);
    }

    /** Простая строка «подпись — значение» в карточке (иконка, текст, значение справа, шеврон). */
    public LinearLayout listRow(int iconId, String label, String value, boolean placeholder, View.OnClickListener click) {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(10), Ui.dp(12));
        r.setBackground(Ui.pressable(0x00000000, 0, 0));
        r.setMinimumHeight(Ui.dp(60));
        r.addView(Ui.iconBox(this, iconId, 38, Ui.ICONBOX, Ui.TEXT));
        LinearLayout tx = Ui.col(this);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        tx.addView(Ui.oneLine(Ui.small(this, label)));
        TextView v = Ui.text(this, value, 15.5f, placeholder ? Ui.TEXT3 : Ui.TEXT, !placeholder);
        tx.addView(v);
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) {
            r.addView(Ui.icon(this, Icons.CHEV_R, 18, Ui.TEXT3));
            r.setOnClickListener(click);
        }
        return r;
    }

    /** Карточка-статистика: подпись, крупное значение, пояснение. */
    public LinearLayout statCard(int iconId, String caption, String value, String hint) {
        LinearLayout c = Ui.card(this);
        c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        LinearLayout top = Ui.row(this);
        top.addView(Ui.icon(this, iconId, 16, Ui.TEXT3));
        TextView cap = Ui.oneLine(Ui.small(this, caption));
        cap.setPadding(Ui.dp(6), 0, 0, 0);
        top.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(top);
        TextView v = Ui.oneLine(Ui.text(this, value, 20, Ui.TEXT, true));
        c.addView(v, Ui.margins(Ui.lpW(), 0, 6, 0, 0));
        if (hint != null && !hint.isEmpty()) {
            TextView h = Ui.small(this, hint);
            h.setMaxLines(2);
            c.addView(h, Ui.margins(Ui.lpW(), 0, 2, 0, 0));
        }
        return c;
    }

    /** Ряд из двух карточек одинаковой ширины. */
    public LinearLayout pair(View a, View b) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.TOP);
        r.setBaselineAligned(false);
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        la.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lb.setMargins(Ui.dp(5), 0, 0, 0);
        r.addView(a, la);
        r.addView(b, lb);
        return r;
    }

    public void add(LinearLayout body, View v, float topDp) {
        LinearLayout.LayoutParams lp = Ui.margins(Ui.lpW(), 0, topDp, 0, 0);
        // если у элемента своя фиксированная высота (отступ, график, полоска) — сохраняем её
        ViewGroup.LayoutParams old = v.getLayoutParams();
        if (old != null && old.height >= 0) lp.height = old.height;
        body.addView(v, lp);
    }

    /** Пустое состояние: иконка, заголовок, пояснение. */
    /** Пустое состояние с подсказкой и кнопкой действия. */
    public LinearLayout empty(int iconId, String title, String text, String btn, View.OnClickListener click) {
        LinearLayout c = empty(iconId, title, text);
        if (btn != null) c.addView(Ui.button(this, btn, Icons.PLUS, Ui.BTN_PRI, click), Ui.margins(Ui.lpWrap(), 0, 16, 0, 0));
        return c;
    }

    public LinearLayout empty(int iconId, String title, String text) {
        LinearLayout c = Ui.card(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(Ui.dp(20), Ui.dp(24), Ui.dp(20), Ui.dp(24));
        c.addView(Ui.icon(this, iconId, 34, Ui.TEXT3));
        TextView t = Ui.text(this, title, 16, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t, Ui.margins(Ui.lpWrap(), 0, 10, 0, 0));
        if (text != null) {
            TextView x = Ui.body(this, text);
            x.setGravity(Gravity.CENTER);
            c.addView(x, Ui.margins(Ui.lpWrap(), 0, 6, 0, 0));
        }
        return c;
    }

    static int dimmed(int color) { return Color.argb(150, Color.red(color), Color.green(color), Color.blue(color)); }
}
