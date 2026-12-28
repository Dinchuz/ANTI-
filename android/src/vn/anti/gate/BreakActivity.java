package vn.anti.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

// Only the system-bound quick settings tile gets a PendingIntent for this entry point.
public final class BreakActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Store store = Store.get(this);
        if (state == null) {
            store.stopAll(null, -1, store.book.restMinutes);
        }
        String scope = UsageMonitor.connected ? store.book.restScope()
                : "Nhắc tự động đang tắt.";
        Toast.makeText(this, store.restLeft() == 0 ? "Đã kết thúc các lượt đang dùng." :
                "Nghỉ " + Rules.timer(store.restLeft()) + " · " + scope,
                Toast.LENGTH_LONG).show();
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }
}
