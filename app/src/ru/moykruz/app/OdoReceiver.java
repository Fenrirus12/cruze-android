package ru.moykruz.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Ответ на уведомление «Какой сейчас пробег?»: число из поля ввода или согласие с оценкой. */
public class OdoReceiver extends BroadcastReceiver {
    static final String ACT_INPUT = "ru.moykruz.app.ODO_INPUT";
    static final String ACT_ACCEPT = "ru.moykruz.app.ODO_ACCEPT";
    static final String KEY_ODO = "odo";
    static final String EXTRA_EST = "est";
    static final int NOTIF_ID = 4242;

    @Override
    public void onReceive(Context c, Intent intent) {
        int km = 0;
        if (ACT_ACCEPT.equals(intent.getAction())) {
            km = intent.getIntExtra(EXTRA_EST, 0);
        } else {
            Bundle r = RemoteInput.getResultsFromIntent(intent);
            CharSequence s = r == null ? null : r.getCharSequence(KEY_ODO);
            if (s != null) km = Fmt.parseInt(s.toString());
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        OwnerBook b = Store.load(c);
        String text;
        if (km <= 0 || km > 2_000_000) {
            text = "Не понял число. Откройте приложение и введите пробег там.";
        } else if (b.realOdometerKm > 0 && km < b.realOdometerKm - 50) {
            text = "Было " + Fmt.km(b.realOdometerKm) + " — больше, чем " + Fmt.km(km) + ". Проверьте в приложении.";
        } else {
            b.realOdometerKm = Math.max(km, b.realOdometerKm);
            Store.save(c, b);
            Store.markExternal(c);
            text = "Пробег сохранён: " + Fmt.km(b.realOdometerKm);
        }
        if (nm == null) return;
        Notification.Builder nb = ReminderJob.builder(c, "Мой Круз", text);
        if (Build.VERSION.SDK_INT >= 26) nb.setTimeoutAfter(5000);
        nm.notify(NOTIF_ID, nb.build());
    }
}
