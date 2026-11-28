package ru.moykruz.app;

import android.content.SharedPreferences;
import android.view.HapticFeedbackConstants;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Set;

/** Чек-листы: отметки хранятся в настройках телефона (файл обмена с ПК не меняется). */
final class ScreenCheck {
    private ScreenCheck() {}

    static final class List_ {
        final String id, title, sub; final int icon; final String[][] items;   // {пункт, пояснение}
        List_(String id, String title, String sub, int icon, String[][] items) { this.id = id; this.title = title; this.sub = sub; this.icon = icon; this.items = items; }
    }

    static final List_[] LISTS = {
            new List_("trip", "Перед дальней поездкой", "за день до выезда", Icons.ROUTE, new String[][] {
                    { "Уровень масла", "на холодном моторе, между метками щупа; долить dexos2 5W-30" },
                    { "Антифриз в бачке", "между MIN и MAX на холодном; розовый Dex-Cool" },
                    { "Омывайка", "полный бачок + канистра в багажник" },
                    { "Давление в шинах", "по табличке на стойке водителя, на холодных; с полной загрузкой — повышенное" },
                    { "Запаска или ремкомплект", "давление в запаске, домкрат и баллонник на месте" },
                    { "Свет и стоп-сигналы", "попросите кого-нибудь посмотреть сзади" },
                    { "Щётки стеклоочистителя", "не оставляют полос" },
                    { "Тормозная жидкость", "уровень у MAX; если темнее чая — к замене" },
                    { "Документы", "права, СТС, ОСАГО (электронный полис — в телефоне)" },
                    { "Аптечка, знак, огнетушитель", "проверить сроки годности" },
                    { "Зарядка и держатель телефона", "навигатор, офлайн-карты" },
                    { "Полный бак", "на трассе цены выше" } }),
            new List_("winter", "Подготовка к зиме", "октябрь–ноябрь", Icons.SNOW, new String[][] {
                    { "Зимние шины", "переобуться при среднесуточной ниже +5–7 °C" },
                    { "Аккумулятор", "напряжение без нагрузки ≥ 12,5 В; клеммы чистые" },
                    { "Незамерзайка", "слить летнюю, залить −25…−30 °C" },
                    { "Антифриз: температура замерзания", "проверить ареометром, не выше −35 °C" },
                    { "Щётки", "зимние или новые каркасные" },
                    { "Уплотнители дверей", "силиконовая смазка — чтобы не примерзали" },
                    { "Щётка, скребок, лопата", "в багажник" },
                    { "Провода для прикуривания", "или пусковой бустер" },
                    { "Замки дверей", "размораживатель держать дома, не в машине" } }),
            new List_("summer", "Подготовка к лету", "апрель–май", Icons.SUN, new String[][] {
                    { "Летние шины", "когда среднесуточная стабильно выше +7 °C" },
                    { "Мойка днища и арок", "смыть реагенты" },
                    { "Кондиционер", "включить, проверить, что дует холодным; при необходимости заправка" },
                    { "Салонный фильтр", "после зимы обычно забит" },
                    { "Летняя омывайка", "или вода с антимошкой" },
                    { "Щётки", "заменить, если зимой стерлись" },
                    { "Антикор и сколы", "подкрасить, пока не поползла ржавчина" } }),
            new List_("to", "Перед техосмотром", "что проверит эксперт", Icons.SHIELD, new String[][] {
                    { "Все лампы горят", "ближний, дальний, габариты, поворотники, стоп-сигналы, подсветка номера" },
                    { "Стеклоочистители и омыватель", "работают, бачок не пустой" },
                    { "Звуковой сигнал", "" },
                    { "Ремни безопасности", "все защёлкиваются и вытягиваются" },
                    { "Лобовое стекло", "нет трещин в зоне работы дворника водителя" },
                    { "Аптечка, знак, огнетушитель", "в сроке годности" },
                    { "Остаток протектора", "лето ≥ 1,6 мм, зима ≥ 4 мм" },
                    { "Нет подтёков масла и жидкостей", "" },
                    { "Ручник держит", "на уклоне" } }),
            new List_("trunk", "Что возить в машине", "один раз собрать", Icons.BOX, new String[][] {
                    { "Аптечка, знак, огнетушитель", "обязательны по ПДД" },
                    { "Светоотражающий жилет", "обязателен при остановке на трассе вне населённого пункта" },
                    { "Домкрат, баллонник", "ключ 17 мм на колёсные болты" },
                    { "Трос", "буксировочная проушина — в комплекте запаски, вкручивается в передний бампер" },
                    { "Провода для прикуривания", "" },
                    { "Перчатки и тряпки", "" },
                    { "Литр масла dexos2", "долить в дороге" },
                    { "Предохранители", "запасные — в крышке блока под капотом" },
                    { "Фонарик", "" } }),
            new List_("used", "Осмотр перед продажей", "чтобы продать дороже", Icons.CAR, new String[][] {
                    { "Мойка и химчистка", "чистая машина продаётся быстрее" },
                    { "Сервисная история", "выгрузите PDF из «Данные и обмен с ПК»" },
                    { "Чеки на крупные работы", "раздел «Документы и фото»" },
                    { "Второй ключ", "" },
                    { "Свежее масло", "покупатели смотрят на щуп" },
                    { "Ошибки на приборке", "проверить и сбросить после ремонта" },
                    { "Комплект резины", "второй комплект — плюс к цене" } }),
    };

    static SharedPreferences prefs(MainActivity a) { return Store.prefs(a); }

    static Set<Integer> done(MainActivity a, List_ l) {
        Set<Integer> r = new HashSet<>();
        for (String s : prefs(a).getString("chk_" + l.id, "").split(",")) {
            try { if (!s.isEmpty()) r.add(Integer.parseInt(s)); } catch (NumberFormatException ignored) { }
        }
        return r;
    }

    static void saveDone(MainActivity a, List_ l, Set<Integer> d) {
        StringBuilder sb = new StringBuilder();
        for (int i : d) { if (sb.length() > 0) sb.append(','); sb.append(i); }
        prefs(a).edit().putString("chk_" + l.id, sb.toString()).apply();
    }

    /** Список чек-листов. */
    static void buildList(MainActivity a, LinearLayout body) {
        LinearLayout card = ScreenService.listCard(a);
        for (int i = 0; i < LISTS.length; i++) {
            List_ l = LISTS[i];
            final int idx = i;
            if (i > 0) card.addView(ScreenCar.rowDivider(a));
            int n = done(a, l).size();
            String val = n == 0 ? l.sub : n >= l.items.length ? "всё готово" : n + " из " + l.items.length;
            LinearLayout r = a.listRow(l.icon, val, l.title, false, v -> a.open(MainActivity.P_CHECK, idx));
            ScreenExtra.swapLabel(r);
            card.addView(r);
        }
        a.add(body, card, 6);
        TextView t = Ui.small(a, "Отметки сохраняются, пока вы их не сбросите — удобно собираться в несколько заходов.");
        t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        a.add(body, t, 10);
    }

    static void build(MainActivity a, LinearLayout body, int idx) {
        if (idx < 0 || idx >= LISTS.length) { buildList(a, body); return; }
        List_ l = LISTS[idx];
        Set<Integer> d = done(a, l);
        TextView progress = Ui.text(a, "", 13.5f, Ui.TEXT2, true);
        Ui.Bar bar = Ui.bar(a, 0, Ui.ACCENT, 5);
        Runnable upd = () -> {
            progress.setText(d.size() >= l.items.length ? "Всё готово" : "Готово " + d.size() + " из " + l.items.length);
            bar.set((float) d.size() / l.items.length, d.size() >= l.items.length ? Ui.OK : Ui.ACCENT);
        };
        upd.run();
        LinearLayout head = Ui.col(a);
        head.addView(progress);
        head.addView(bar, Ui.margins(Ui.lpW(), 0, 8, 0, 0));
        a.add(body, head, 8);
        LinearLayout card = ScreenService.listCard(a);
        for (int i = 0; i < l.items.length; i++) {
            final int k = i;
            if (i > 0) card.addView(ScreenCar.rowDivider(a));
            final LinearLayout[] row = new LinearLayout[1];
            row[0] = Ui.checkRow(a, d.contains(k), l.items[k][0], l.items[k][1], v -> {
                // частичная перерисовка: меняем только эту строку и прогресс
                if (!d.remove(k)) d.add(k);
                saveDone(a, l, d);
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Ui.setChecked(row[0], d.contains(k));
                upd.run();
            });
            card.addView(row[0]);
        }
        a.add(body, card, 14);
        a.add(body, Ui.button(a, "Сбросить отметки", Icons.SYNC, Ui.BTN_GHOST, v -> {
            if (d.isEmpty()) return;
            Set<Integer> old = new HashSet<>(d);
            saveDone(a, l, new HashSet<>());
            a.render(true);
            a.showUndo("Отметки сброшены", () -> { saveDone(a, l, old); a.render(true); });
        }), 10);
    }

    static String title(int idx) { return idx >= 0 && idx < LISTS.length ? LISTS[idx].title : "Чек-листы"; }
}
