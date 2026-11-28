package ru.moykruz.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.os.Bundle;

/** Маленькое окно «Пробег» поверх рабочего стола: из виджета, ярлыка и плитки, без открытия приложения. */
public class QuickOdoActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.density = getResources().getDisplayMetrics().density;
        Ui.applyTheme(this);
        OwnerBook b = Store.load(this);
        int est = Store.estimateOdometer(this, b, java.util.Calendar.getInstance());
        String hint = est > 0 ? "≈ " + Fmt.num(est) : (b.realOdometerKm > 0 ? Fmt.num(b.realOdometerKm) : "142 424");
        String intro = b.realOdometerKm > 0
                ? "Было " + Fmt.km(b.realOdometerKm) + (est > 0 ? ", по журналу сейчас примерно " + Fmt.km(est) : "") + "."
                : "Текущий пробег по одометру — от него считаются замены.";
        AlertDialog d = Dlg.form(this, "Пробег", intro,
                new Dlg.Field[] { new Dlg.Field("Пробег, км", "", Dlg.NUM, hint) }, "Сохранить", v -> {
                    int km = Fmt.parseInt(v[0]);
                    if (km <= 0 && est > 0) km = est;   // пустое поле — согласиться с оценкой
                    if (km <= 0 || km > 2_000_000) { Dlg.toast(this, "Введите пробег в километрах"); return false; }
                    if (b.realOdometerKm > 0 && km < b.realOdometerKm - 50) {
                        Dlg.toast(this, "Меньше прежнего (" + Fmt.km(b.realOdometerKm) + "). Исправить назад можно в приложении");
                        return false;
                    }
                    b.realOdometerKm = km;
                    Store.save(this, b);
                    Store.markExternal(this);
                    try { ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(OdoReceiver.NOTIF_ID); } catch (Exception ignored) { }
                    Dlg.toast(this, "Пробег: " + Fmt.km(km));
                    return true;
                });
        d.setOnDismissListener(x -> finish());
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
