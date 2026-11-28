package ru.moykruz.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Оформление виджета: открывается при добавлении и по долгому нажатию → «Настроить» (Android 12+). */
public class WidgetConfigActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.density = getResources().getDisplayMetrics().density;
        Ui.applyTheme(this);
        int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        // даже если окно просто закроют — виджет добавится с текущей темой
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        String[] names = themeNames();
        int cur = Widget.theme(this);
        AlertDialog d = Dlg.builder(this).setTitle("Оформление виджета")
                .setSingleChoiceItems(names, posOf(cur), (dlg, which) -> {
                    Widget.setTheme(this, themeAt(which));
                    dlg.dismiss();
                })
                .setNegativeButton("Готово", null)
                .show();
        d.setOnDismissListener(x -> {
            Widget.updateAll(this, Store.load(this));
            finish();
        });
    }

    /** «Цвета обоев» есть только на Android 12+. */
    static String[] themeNames() {
        if (Build.VERSION.SDK_INT >= 31) return Widget.THEME_NAMES;
        return new String[] { Widget.THEME_NAMES[0], Widget.THEME_NAMES[2], Widget.THEME_NAMES[3], Widget.THEME_NAMES[4] };
    }

    static int themeAt(int pos) {
        if (Build.VERSION.SDK_INT >= 31) return pos;
        return pos == 0 ? Widget.T_SYSTEM : pos + 1;
    }

    static int posOf(int theme) {
        if (Build.VERSION.SDK_INT >= 31) return theme;
        return theme == Widget.T_SYSTEM ? 0 : theme - 1;
    }
}
