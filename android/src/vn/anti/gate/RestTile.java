package vn.anti.gate;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public final class RestTile extends TileService {
    @Override public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile == null) return;
        Store store = Store.get(this);
        boolean resting = store.restLeft() > 0;
        tile.setLabel("Dừng lướt");
        tile.setState(resting ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29)
            tile.setSubtitle(resting ? "Đang nghỉ" : store.book.restMinutes == 0 ? "Chỉ thoát" :
                    "Nghỉ " + store.book.restMinutes + " phút");
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::startRest);
        else startRest();
    }

    private void startRest() {
        Intent intent = new Intent(this, BreakActivity.class).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else startActivityAndCollapse(intent);
    }
}
