package ru.moykruz.app;

import android.app.Activity;
import android.os.Bundle;

/** Быстрая заправка поверх рабочего стола: из виджета, плитки в шторке и ярлыка — приложение не открывается. */
public class QuickFuelActivity extends Activity {
    QuickFuel.Sheet sheet;   // для проверок

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.density = getResources().getDisplayMetrics().density;
        Ui.applyTheme(this);
        OwnerBook b = Store.load(this);
        sheet = QuickFuel.show(this, b, null, QuickFuel.standalone(this, b, null));
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
