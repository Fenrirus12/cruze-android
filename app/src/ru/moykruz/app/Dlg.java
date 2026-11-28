package ru.moykruz.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

/** Диалоги: формы, выбор из списка, подтверждение, выбор даты. */
public final class Dlg {
    private Dlg() {}

    public static final int NUM = InputType.TYPE_CLASS_NUMBER;
    public static final int DEC = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    public static final int TXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    public static final int CAPS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    public static final int NAME = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
    public static final int DATE = -1;   // поле даты: по нажатию открывается календарь

    public static final class Field {
        public final String label, value, hint;
        public final int type;
        public Field(String label, String value, int type) { this(label, value, type, ""); }
        public Field(String label, String value, int type, String hint) { this.label = label; this.value = value; this.type = type; this.hint = hint; }
    }

    public interface OnValues { boolean ok(String[] v); }   // false — оставить диалог открытым

    public static AlertDialog.Builder builder(Context c) { return new AlertDialog.Builder(c, Ui.dialogTheme()); }

    public static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }

    /** Форма из нескольких полей. extra — дополнительный блок над полями (например, выбор категории). */
    public static AlertDialog form(Activity a, String title, String intro, Field[] fields, String okLabel, View extra,
                                   OnValues onOk, String neutral, Runnable onNeutral) {
        return form(a, title, intro, fields, okLabel, extra, null, onOk, neutral, onNeutral);
    }

    public static AlertDialog form(Activity a, String title, String intro, Field[] fields, String okLabel, View extra, View extraBottom,
                                   OnValues onOk, String neutral, Runnable onNeutral) {
        LinearLayout box = Ui.col(a);
        box.setPadding(Ui.dp(22), Ui.dp(6), Ui.dp(22), Ui.dp(4));
        if (intro != null && !intro.isEmpty()) {
            TextView t = Ui.text(a, intro, 14, Ui.TEXT2, false);
            box.addView(t, Ui.margins(Ui.lpW(), 0, 0, 0, 10));
        }
        if (extra != null) box.addView(extra, Ui.margins(Ui.lpW(), 0, 0, 0, 8));
        final EditText[] eds = new EditText[fields.length];
        for (int i = 0; i < fields.length; i++) {
            Field f = fields[i];
            TextView l = Ui.text(a, f.label, 13, Ui.TEXT3, true);
            box.addView(l, Ui.margins(Ui.lpW(), 0, i == 0 ? 2 : 12, 0, 6));
            EditText e;
            if (f.type == DATE) {
                e = Ui.field(a, f.hint, f.value, InputType.TYPE_NULL);
                e.setFocusable(false);
                e.setCursorVisible(false);
                final EditText target = e;
                e.setOnClickListener(v -> pickDate(a, target.getText().toString(), d -> target.setText(d)));
            } else {
                e = Ui.field(a, f.hint, f.value, f.type);
            }
            eds[i] = e;
            box.addView(e, Ui.lpW());
        }
        if (extraBottom != null) box.addView(extraBottom, Ui.margins(Ui.lpW(), 0, 10, 0, 0));
        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        AlertDialog.Builder b = builder(a).setTitle(title).setView(sv)
                .setPositiveButton(okLabel, null).setNegativeButton("Отмена", null);
        if (neutral != null) b.setNeutralButton(neutral, null);
        AlertDialog d = b.create();
        Ui.styleDialog(d);
        d.setOnShowListener(x -> {
            tint(d);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String[] vals = new String[eds.length];
                for (int i = 0; i < eds.length; i++) vals[i] = eds[i].getText().toString().trim();
                if (onOk.ok(vals)) d.dismiss();
            });
            if (neutral != null) {
                // красным — только удаление; «Голосом» и прочие — обычным цветом
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(neutral.startsWith("Удал") ? Ui.CRIT : Ui.ACCENT);
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> { d.dismiss(); onNeutral.run(); });
            }
            // клавиатура сразу на первом текстовом поле
            for (int i = 0; i < eds.length; i++) {
                if (fields[i].type != DATE) {
                    eds[i].requestFocus();
                    eds[i].setSelection(eds[i].getText().length());
                    break;
                }
            }
        });
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.show();
        return d;
    }

    public static AlertDialog form(Activity a, String title, String intro, Field[] fields, String okLabel, OnValues onOk) {
        return form(a, title, intro, fields, okLabel, null, onOk, null, null);
    }

    public interface OnPick { void pick(int idx); }

    public static void choice(Activity a, String title, String[] items, int checked, OnPick pick) {
        show(builder(a).setTitle(title)
                .setSingleChoiceItems(items, checked, (d, w) -> { d.dismiss(); pick.pick(w); })
                .setNegativeButton("Отмена", null).create());
    }

    /** Показать диалог в цветах палитры. */
    public static AlertDialog show(AlertDialog d) {
        Ui.styleDialog(d);
        d.setOnShowListener(x -> tint(d));
        d.show();
        return d;
    }

    static void tint(AlertDialog d) {
        int[] ids = { AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL };
        for (int id : ids) {
            android.widget.Button bt = d.getButton(id);
            if (bt != null) bt.setTextColor(id == AlertDialog.BUTTON_POSITIVE ? Ui.ACCENT : Ui.TEXT2);
        }
    }

    public static void confirm(Activity a, String title, String msg, String ok, boolean danger, Runnable run) {
        AlertDialog d = builder(a).setTitle(title).setMessage(msg)
                .setPositiveButton(ok, (x, w) -> run.run()).setNegativeButton("Отмена", null).create();
        Ui.styleDialog(d);
        d.setOnShowListener(x -> {
            tint(d);
            if (danger) d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Ui.CRIT);
        });
        d.show();
    }

    public static void info(Activity a, String title, CharSequence msg) {
        show(builder(a).setTitle(title).setMessage(msg).setPositiveButton("Понятно", null).create());
    }

    public interface OnDate { void date(String dmy); }

    public static void pickDate(Activity a, String initial, OnDate cb) {
        Calendar c = Calendar.getInstance();
        int[] p = Fmt.parseDmy(initial);
        if (p != null) c.set(p[2], p[1] - 1, p[0]);
        DatePickerDialog d = new DatePickerDialog(a, Ui.dialogTheme(),
                (v, y, m, day) -> cb.date(Fmt.dmy(day, m + 1, y)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.show();
    }
}
