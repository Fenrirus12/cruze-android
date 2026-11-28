package ru.moykruz.app;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Подстраницы «Машины»: данные и обмен с ПК, виджет и ярлыки, уведомления; блок «О программе». */
final class ScreenMore {
    private ScreenMore() {}

    static void build(MainActivity a, LinearLayout body, int part) {
        if (part == MainActivity.MORE_WIDGET) widget(a, body);
        else if (part == MainActivity.MORE_NOTIF) notifications(a, body);
        else data(a, body);
    }

    static void data(MainActivity a, LinearLayout body) {
        OwnerBook b = a.book;
        // ---- обмен с ПК ----
        body.addView(Ui.section(a, "Обмен с ПК"));
        LinearLayout ex = Ui.card(a);
        ex.addView(Ui.body(a, "Файл cruze_owner_data.json — тот же, что у «Мой Круз» на компьютере (лежит рядом с .exe). "
                + "Пробег, замены, журнал, свои артикулы, ОСАГО и отметки сезона переносятся в обе стороны."));
        LinearLayout stats = Ui.row(a);
        stats.addView(Ui.small(a, "Сейчас: " + b.expenses.size() + " " + Fmt.plural(b.expenses.size(), "запись", "записи", "записей")
                + " · артикулов " + b.customParts.size() + (b.realOdometerKm > 0 ? " · " + Fmt.km(b.realOdometerKm) : "")));
        ex.addView(stats, Ui.margins(Ui.lpW(), 0, 8, 0, 12));
        ex.addView(Ui.button(a, "Отправить файл на ПК", Icons.SHARE, Ui.BTN_PRI, v -> a.shareDataFile()), Ui.lpW());
        TextView h1 = Ui.small(a, "Через Telegram «Избранное», почту или облако. На ПК положите файл рядом с Moy_Kruz.exe (с заменой).");
        ex.addView(h1, Ui.margins(Ui.lpW(), 2, 6, 2, 12));
        LinearLayout two = Ui.row(a);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        two.addView(Ui.button(a, "Сохранить", Icons.UPLOAD, Ui.BTN_SEC, v -> a.exportToFile()), l1);
        two.addView(Ui.button(a, "Загрузить", Icons.DOWNLOAD, Ui.BTN_SEC, v -> a.importFromFile()), l2);
        ex.addView(two, Ui.lpW());
        TextView h2 = Ui.small(a, "«Сохранить» — в Загрузки или на флешку. «Загрузить» — взять файл с ПК: данные на телефоне заменятся, "
                + "прежние останутся в резервной копии.");
        ex.addView(h2, Ui.margins(Ui.lpW(), 2, 6, 2, 0));
        body.addView(ex, Ui.lpW());

        // ---- автокопия ----
        body.addView(Ui.section(a, "Автокопия"));
        LinearLayout bk = Ui.card(a);
        bk.addView(ScreenMoney.switchRow(a, "Раз в неделю копировать данные в «Загрузки»", Backup.enabled(a), on -> { Backup.setEnabled(a, on); a.render(true); }));
        long at = Backup.lastAt(a);
        String bs = at > 0 ? "Последняя копия: " + ScreenWeather.ago(at) + " → " + Backup.lastWhere(a)
                : "Копий ещё не было. Папка: Загрузки/MoyKruz, хранятся 5 последних.";
        if (Backup.needsPermission(a)) bs += "\nНа этой версии Android нужно разрешение на запись в «Загрузки» — нажмите «Копия сейчас».";
        bk.addView(Ui.small(a, bs + "\nЕсли телефон сбросят — установите приложение и загрузите копию кнопкой «Загрузить» выше. Фото документов в копию не входят."),
                Ui.margins(Ui.lpW(), 0, 2, 0, 10));
        bk.addView(Ui.button(a, "Копия сейчас", Icons.DOWNLOAD, Ui.BTN_SEC, v -> a.backupNow()), Ui.lpW());
        body.addView(bk, Ui.lpW());

        // ---- выгрузка и отчёт ----
        body.addView(Ui.section(a, "Выгрузка и отчёт"));
        LinearLayout rep = Ui.card(a);
        rep.addView(Ui.body(a, "Excel — журнал, история замен и итоги по годам на отдельных листах. PDF — отчёт о машине для покупателя или мастера: VIN, регламент, история замен, работы и траты (без ФИО)."));
        rep.addView(Ui.button(a, "Журнал в Excel (.xlsx)", Icons.TABLE, Ui.BTN_SEC, v -> a.exportXlsx()), Ui.margins(Ui.lpW(), 0, 12, 0, 0));
        rep.addView(Ui.button(a, "PDF-отчёт о машине", Icons.DOC, Ui.BTN_SEC, v -> a.exportPdf()), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        LinearLayout two2 = Ui.row(a);
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        m1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        m2.setMargins(Ui.dp(5), 0, 0, 0);
        two2.addView(Ui.button(a, "CSV", Icons.TABLE, Ui.BTN_GHOST, v -> a.exportCsv()), m1);
        two2.addView(Ui.button(a, "Текстом", Icons.SHARE, Ui.BTN_GHOST, v -> a.shareReport()), m2);
        rep.addView(two2, Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        body.addView(rep, Ui.lpW());

    }

    static void widget(MainActivity a, LinearLayout body) {
        body.addView(Ui.space(a, 2));
        // ---- виджет и шторка ----
        LinearLayout wc = Ui.card(a);
        wc.addView(Ui.body(a, "Виджет сам меняет вид, когда его растягивают: от 2×1 до 4×2. Нажатия: ⛽ — быстрая заправка, QR — сканер чека, пробег — ввод пробега, ТО — история, ОСАГО — дата полиса."));
        // превью
        android.widget.FrameLayout pv = new android.widget.FrameLayout(a);
        pv.setBackground(Ui.round(0xFF4A5A6A, 0, 18));
        pv.setPadding(Ui.dp(10), Ui.dp(10), Ui.dp(10), Ui.dp(10));
        try {
            android.view.View wv = Widget.views(a, a.book, Widget.K_LARGE).apply(a, pv);
            pv.addView(wv, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(172)));
        } catch (Exception e) {
            pv.addView(Ui.small(a, "Превью недоступно"));
        }
        wc.addView(pv, Ui.margins(Ui.lpW(), 0, 12, 0, 12));
        wc.addView(Ui.small(a, "Оформление"));
        LinearLayout th = Ui.row(a);
        String[] tn = WidgetConfigActivity.themeNames();
        int curPos = WidgetConfigActivity.posOf(Widget.theme(a));
        for (int k = 0; k < tn.length; k++) {
            final int kk = k;
            th.addView(Ui.chip(a, tn[k], k == curPos, v -> { Widget.setTheme(a, WidgetConfigActivity.themeAt(kk)); a.render(true); }),
                    Ui.margins(Ui.lpWrap(), 0, 0, 6, 0));
        }
        wc.addView(Ui.hscroll(a, th), Ui.margins(Ui.lpW(), 0, 6, 0, 12));
        boolean canPin = false;
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            try { canPin = android.appwidget.AppWidgetManager.getInstance(a).isRequestPinAppWidgetSupported(); } catch (Exception ignored) { }
        }
        if (canPin) {
            wc.addView(Ui.button(a, Widget.hasWidgets(a) ? "Добавить ещё один виджет" : "Добавить виджет на рабочий стол", Icons.PLUS, Ui.BTN_SEC, v -> a.pinWidget()), Ui.lpW());
        } else {
            wc.addView(Ui.small(a, "Добавить: долгое нажатие на пустом месте рабочего стола → «Виджеты» → «Мой Круз»."));
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            wc.addView(Ui.button(a, "Плитка «Заправка» в шторку", Icons.FUEL, Ui.BTN_GHOST, v -> a.addTile()), Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        }
        body.addView(wc, Ui.lpW());

        // ---- быстрые значки на рабочий стол ----
        LinearLayout qc = Ui.card(a);
        qc.addView(Ui.title(a, "Быстрая заправка"));
        qc.addView(Ui.small(a, "Отдельные значки сразу открывают нужное: «Заправка» — сумма и «Сохранить», «Чек» — камеру со сканером QR. "
                + "Приложение при этом не открывается. В самом приложении — долгое нажатие на «+»."), Ui.margins(Ui.lpW(), 0, 4, 0, 10));
        LinearLayout pins = Ui.row(a);
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        q1.setMargins(0, 0, Ui.dp(5), 0);
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        q2.setMargins(Ui.dp(5), 0, 0, 0);
        pins.addView(Ui.button(a, "Заправка", Icons.FUEL, Ui.BTN_SEC, v -> a.pinShortcut(false)), q1);
        pins.addView(Ui.button(a, "Чек", Icons.QR, Ui.BTN_SEC, v -> a.pinShortcut(true)), q2);
        qc.addView(pins, Ui.lpW());
        qc.addView(Ui.small(a, "Ярлыки: подержите палец на значке «Мой Круз» — «Заправка», «Пробег», «Чек», «Поиск»."
                + (android.os.Build.VERSION.SDK_INT >= 33 ? "" : " Плитку «Заправка» можно добавить в шторку: откройте шторку → карандаш «Изменить» → перетащите плитку.")),
                Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        body.addView(qc, Ui.margins(Ui.lpW(), 0, 12, 0, 0));

    }

    static void notifications(MainActivity a, LinearLayout body) {
        body.addView(Ui.space(a, 2));
        // ---- уведомления ----
        LinearLayout nt = Ui.card(a);
        boolean allowed = a.notificationsAllowed();
        boolean on = ReminderJob.enabled(a);
        nt.addView(ScreenMoney.switchRow(a, "Уведомления о ТО, ОСАГО и сезонных делах", on && allowed, v -> {
            ReminderJob.setEnabled(a, v);
            if (v && !a.notificationsAllowed()) a.requestNotifications();
            a.render(true);
        }));
        String st;
        if (!allowed) st = "Android запрещает уведомления для «Мой Круз». Включите их переключателем или в настройках телефона.";
        else if (!on) st = "Выключено — напоминания видны только внутри приложения.";
        else st = "Раз в день проверяю: масло и другие замены (за 600 км или 14 дней), ОСАГО (за 14 дней), резина и омывайка по прогнозу. "
                + "Одно и то же — не чаще раза в 3 дня. Если пробег не обновлялся неделю — спрошу его прямо в уведомлении.";
        nt.addView(Ui.small(a, st), Ui.margins(Ui.lpW(), 0, 4, 0, 0));
        if (!allowed) {
            nt.addView(Ui.smallButton(a, "Открыть настройки", Icons.SETTINGS, Ui.BTN_GHOST, v -> a.openAppSettings()), Ui.margins(Ui.lpWrap(), -10, 8, 0, 0));
        } else if (on) {
            nt.addView(Ui.smallButton(a, "Проверить сейчас", Icons.BELL, Ui.BTN_GHOST, v -> {
                int n = ReminderJob.runCheck(a, true);
                Dlg.toast(a, n == 0 ? "Срочных напоминаний нет" : "Показано уведомлений: " + n);
            }), Ui.margins(Ui.lpWrap(), -10, 8, 0, 0));
        }
        body.addView(nt, Ui.lpW());

    }

    static void about(MainActivity a, LinearLayout body) {
        // ---- о программе ----
        body.addView(Ui.section(a, "О программе"));
        LinearLayout ab = Ui.card(a);
        LinearLayout head = Ui.row(a);
        android.widget.ImageView ic = new android.widget.ImageView(a);
        ic.setImageResource(R.mipmap.ic_launcher);
        head.addView(ic, new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
        LinearLayout ht = Ui.col(a);
        ht.setPadding(Ui.dp(12), 0, 0, 0);
        ht.addView(Ui.text(a, "Мой Круз", 17, Ui.TEXT, true));
        String ver = "";
        try { ver = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        ht.addView(Ui.small(a, "Версия " + ver + " · помощник владельца Chevrolet Cruze J300"));
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ab.addView(head);
        TextView info = Ui.body(a, "Справочник: " + a.kb.parts.size() + " артикулов, " + a.kb.codes.size() + " кодов ошибок, "
                + a.kb.diy.size() + " инструкций. Работает без интернета — сеть нужна только для прогноза погоды (Open-Meteo).\n\n"
                + "Номера деталей сверяйте по VIN перед заказом: у Круза бывают отличия по годам и комплектациям.");
        ab.addView(info, Ui.margins(Ui.lpW(), 0, 12, 0, 0));
        body.addView(ab, Ui.lpW());

        TextView foot = Ui.small(a, "Данные хранятся только на этом телефоне.");
        foot.setGravity(Gravity.CENTER);
        a.add(body, foot, 16);
    }
}
