package ru.moykruz.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Плитка «Заправка» в шторке уведомлений. Подпись — остаток до ближайшего ТО. */
public class FuelTile extends TileService {

    @Override
    public void onStartListening() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setLabel(getString(R.string.tile_fuel));
        t.setState(Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Widget.Data d = Widget.data(this, Store.load(this));
                t.setSubtitle(d.svc == null ? "записать" : d.svcVal + " " + d.svcCap);
            } catch (Exception ignored) { }
        }
        t.updateTile();
    }

    @Override
    public void onClick() {
        // быстрая заправка поверх всего — приложение не открывается
        Intent i = new Intent(this, QuickFuelActivity.class).setAction(MainActivity.ACT_FUEL)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Runnable go = () -> {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 3401, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                startActivityAndCollapseLegacy(i);
            }
        };
        if (isLocked()) unlockAndRun(go); else go.run();
    }

    @SuppressWarnings("deprecation")
    void startActivityAndCollapseLegacy(Intent i) { startActivityAndCollapse(i); }
}
