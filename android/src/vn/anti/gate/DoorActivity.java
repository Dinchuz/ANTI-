package vn.anti.gate;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Icon;
import android.os.*;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import static vn.anti.gate.UsageTracker.Prompt;

// A private ANTI screen shared by shortcuts, notification taps and automatic prompts.
// Only an explicit decision here may open an app or start an ANTI timer.
public final class DoorActivity extends Activity {
    static final String PIN = "vn.anti.gate.PIN";
    static final String REQUEST = "request";
    private long request;
    private static final String ID = "target";
    private Gate gate;
    private Target target;
    private boolean pinned;

    static Intent intent(Context context, Target app, Prompt kind) {
        return new Intent(context, DoorActivity.class).putExtra(ID, app.name())
                .putExtra("kind", kind.name()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
    }

    static void pin(Context c, Target target) {
        try {
            ShortcutManager manager = c.getSystemService(ShortcutManager.class);
            Intent start = new Intent(c, MainActivity.class).setAction(PIN)
                    .putExtra(ID, target.name()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ShortcutInfo shortcut = new ShortcutInfo.Builder(c, "via." + target.name())
                    .setShortLabel(target.title + " · ANTI")
                    .setIcon(Icon.createWithResource(c, R.drawable.icon)).setIntent(start).build();
            if (manager != null && manager.isRequestPinShortcutSupported()
                    && manager.requestPinShortcut(shortcut, null)) return;
        } catch (RuntimeException unsupported) { /* Desktop can refuse pinning. */ }
        Toast.makeText(c, "Không thể ghim. Bạn vẫn có thể mở từ Cài đặt của ANTI.",
                Toast.LENGTH_LONG).show();
    }

    static boolean fromShortcut(Activity host, Intent launch) {
        if (!PIN.equals(launch.getAction())) return false;
        open(host, launch.getStringExtra(ID));
        return true;
    }

    static void open(Activity host, String id) {
        host.startActivity(new Intent(host, DoorActivity.class).putExtra(ID, id)
                .putExtra("pinned", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Store store = Store.get(this);
        store.settle();
        String id = getIntent().getStringExtra(ID);
        if (state == null) request = getIntent().getLongExtra(REQUEST, 0);
        pinned = getIntent().getBooleanExtra("pinned", false);
        for (Target t : store.book.enabled) {
            if (t.name().equals(id)) { target = t; break; }
        }
        if (target == null || (!pinned && !UsageMonitor.connected)) {
            if (request == 0) Toast.makeText(this, "Lời nhắc này đã hết hiệu lực.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (request == 0) setup(store, state);
    }

    private void setup(Store store, Bundle state) {
        gate = new Gate(getWindow(), target, null, this::admit, this::home);
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, gate::back);
        String kind = getIntent().getStringExtra("kind");
        if (state != null) gate.restore(state);
        else if (store.left(target) > 0) {
            if (Prompt.SWITCH.name().equals(kind)) gate.switching();
            else if (store.reminderDue() && !store.work(target)) gate.begin(false);
            else gate.continuing();
        } else gate.begin(Prompt.EXPIRED.name().equals(kind) && store.hasTicket(target));
    }

    private void admit() {
        if (pinned) {
            try {
                Intent launch;
                if (target == Target.WEB) launch = Browsers.launch(getPackageManager());
                else {
                    AppCatalog.Item item = AppCatalog.list(this).get(target);
                    launch = item == null ? null :
                            getPackageManager().getLaunchIntentForPackage(item.info.packageName);
                }
                if (launch == null) throw new ActivityNotFoundException();
                startActivity(launch);
            } catch (RuntimeException unavailable) {
                Store.get(this).revoke(target);
                Toast.makeText(this, "Không mở được ứng dụng này.", Toast.LENGTH_LONG).show();
            }
        }
        finish();
    }

    private void home() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }

    @Override public void onBackPressed() { if (gate != null) gate.back(); else finish(); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (gate != null) gate.save(state);
    }
    @Override protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (request != 0) {
            if (!UsageMonitor.confirm(request, target)) { finish(); return; }
            request = 0;
            setup(Store.get(this), null);
        }
        if (gate != null) gate.resumed();
    }
    @Override protected void onPause() {
        if (gate != null) gate.stop();
        super.onPause();
    }
    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations() && !isFinishing()) finish();
    }
}
