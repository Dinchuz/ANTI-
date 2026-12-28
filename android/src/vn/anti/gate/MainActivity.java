package vn.anti.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.window.OnBackInvokedDispatcher;

// External intents may open the break screen, never start a break or grant a ticket.
public final class MainActivity extends Activity {
    private Gate gate;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        gate = new Gate(getWindow(), Target.WEB, this::settings, this::finish, this::home);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, gate::back);
        }
        if (state == null) launch(getIntent());
        else gate.restore(state);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (!isFinishing()) gate.save(state);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        launch(intent);
    }

    private void launch(Intent intent) {
        if (DoorActivity.fromShortcut(this, intent)) {
            finish();
            return;
        }
        gate.launch("vn.anti.gate.PAUSE".equals(intent.getAction()));
    }

    @Override protected void onPause() {
        gate.stop();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!isFinishing()) gate.resumed();
    }

    private void settings() {
        startActivityForResult(new Intent(this, SettingsActivity.class), 2);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 2) gate.settingsClosed();
    }

    private void home() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }

    @Override public void onBackPressed() { gate.back(); }
}
