package vn.anti.gate;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class StatusActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private Screen ui;
    private boolean asked, starting, stopping;
    private final Runnable update = () -> {
        if (isFinishing() || isDestroyed()) return;
        if (starting && !UsageMonitor.connected) message("Không khởi động được. Hãy kiểm tra lại quyền và thử lại.");
        starting = stopping = false;
        show();
    };

    @Override protected void onResume() {
        super.onResume();
        show();
    }

    @Override protected void onPause() {
        main.removeCallbacks(update);
        starting = stopping = false;
        super.onPause();
    }

    private void show() {
        Store store = Store.get(this);
        new Reminders(this);
        boolean usage = Reminders.usage(this);
        boolean notices = Reminders.remindersEnabled(this);
        boolean active = UsageMonitor.connected && usage && notices;
        boolean permission = UsageMonitor.permitted(this);
        boolean auto = active && store.autoDoor() && permission;
        ui = Screen.preferences(this, "Khi mở ứng dụng", this::finish);
        if (!usage || !notices) {
            ui.section("Thiết lập hai quyền cơ bản");
            line("Quyền sử dụng giúp ANTI biết khi nào bạn mở ứng dụng đã chọn. ANTI không đọc nội dung màn hình.");
            ui.option(usage ? "✓  Đã có quyền sử dụng" : "1. Cho phép truy cập sử dụng", this::usageSettings);
            if (!usage) line("Chọn ANTI, bật quyền truy cập dữ liệu sử dụng rồi quay lại.");
            ui.option(notices ? "✓  Đã cho phép thông báo" : "2. Cho phép thông báo", this::askNotifications);
            line("Giữ bật “Nhắc khi mở và hết giờ”. Bạn có thể ẩn riêng thông báo trạng thái.");
            line("Sau bước này bạn có thể bật màn hình tự hiện hoặc chỉ dùng thông báo.");
            if (permission) ui.link("Quản lý quyền hiển thị", this::overlaySettings);
            ui.minor("Dùng thủ công", this::manual);
            return;
        }
        if (auto) {
            ui.section("Đã bật tự hiện");
            line("Thử mở ứng dụng đã chọn khi không còn hẹn giờ. ANTI sẽ hỏi mục đích ngay khi phát hiện bạn mở ứng dụng.");
        } else {
            ui.section(active ? "Chỉ gửi thông báo" : "Tự hiện màn hình ANTI");
            line("Khi mở ứng dụng đã chọn hoặc hết giờ, ANTI có thể tự hiện để bạn quyết định dừng hay tiếp tục.");
            line("Cần quyền “Hiển thị trên ứng dụng khác”. ANTI mở màn hình riêng. Một số ứng dụng ngân hàng có thể cảnh báo quyền này.");
            if (!permission) line("Chọn ANTI, cho phép hiển thị rồi quay lại đây bấm Bật tự hiện.");
            if (permission) ui.main(starting ? "Đang bật…" : "Bật tự hiện", () -> enable(true));
            else ui.main("Mở quyền hiển thị", this::overlaySettings);
        }
        boolean visible = Reminders.statusVisible(this);
        ui.option(visible ? "Ẩn thông báo trạng thái" : "Hiện lại thông báo trạng thái",
                this::statusSettings);
        line(visible ? "Chỉ tắt “Trạng thái ANTI” ở màn hình tiếp theo. ANTI vẫn chạy nền."
                : "Đã ẩn “Trạng thái ANTI”. Lời nhắc khi mở ứng dụng và hết giờ vẫn được bật.");
        if (active) {
            long time = store.promptTime();
            if (time != 0) {
                String stamp = Ledger.local(time, ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm:ss · dd/MM"));
                String result = store.delivery() == Store.Delivery.SCREEN ? "Đã tự hiện"
                        : store.delivery() == Store.Delivery.FALLBACK ? "Chỉ gửi được thông báo" : "Đã gửi thông báo";
                line("Lần gần nhất  ·  " + stamp + "\n" + result);
            }
            if (auto) {
                ui.option("Chuyển sang chỉ thông báo", () -> enable(false));
                ui.section("Nếu màn hình không tự hiện");
                line("Trên Xiaomi, kiểm tra quyền mở cửa sổ khi chạy nền và giới hạn pin của ANTI. Khi máy chặn, ANTI sẽ thử gửi thông báo.");
                ui.link("Thông tin ứng dụng", () -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
            }
            ui.minor(stopping ? "Đang tắt…" : "Tắt nhắc tự động", () -> {
                if (stopping) return;
                stopping = true;
                UsageMonitor.disable(this);
                main.postDelayed(update, 500);
            });
        } else {
            ui.minor("Chỉ dùng thông báo", () -> enable(false));
            ui.link("Dùng thủ công", this::manual);
        }
        if (!active) line("Chạy nền có thể tốn thêm pin.");
        else line("Sau khi khởi động lại điện thoại, hãy vào đây để bật lại.");
        ui.link("Quản lý quyền trên điện thoại", this::permissions);
    }

    private void permissions() {
        new AlertDialog.Builder(this).setTitle("Quyền của ANTI")
                .setItems(new String[]{"Hiển thị trên ứng dụng khác", "Truy cập dữ liệu sử dụng", "Thông báo"},
                        (dialog, item) -> {
                            if (item == 0) overlaySettings();
                            else if (item == 1) usageSettings();
                            else noticeSettings();
                        })
                .setNegativeButton("Quay lại", null).show();
    }

    private void enable(boolean automatic) {
        if (starting || stopping) return;
        if (automatic && !UsageMonitor.permitted(this)) { show(); return; }
        Store store = Store.get(this);
        store.autoDoor(automatic);
        if (UsageMonitor.connected) {
            if (!automatic && UsageMonitor.permitted(this))
                message("Muốn thu hồi quyền hiển thị, hãy tắt trong Cài đặt Android.");
            show();
            return;
        }
        try {
            UsageMonitor.start(this);
            starting = true;
            main.postDelayed(update, 900);
        } catch (RuntimeException denied) {
            store.autoDoor(false);
            message("Android chưa cho phép chạy nền.");
        }
    }

    private void manual() {
        UsageMonitor.disable(this);
        finish();
    }

    private void overlaySettings() {
        Intent settings = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
        if (Build.VERSION.SDK_INT < 30) settings.setData(Uri.parse("package:" + getPackageName()));
        try { startActivity(settings); }
        catch (RuntimeException unavailable) { open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
    }

    private void usageSettings() {
        Intent detail = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        try { startActivity(detail); }
        catch (RuntimeException unavailable) { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
    }

    private void askNotifications() {
        if (!asked && Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            asked = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 25);
        } else noticeSettings();
    }

    private void statusSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, Reminders.RUN));
        } catch (RuntimeException unavailable) {
            message("Chọn riêng mục “Trạng thái ANTI” trong danh sách thông báo.");
            noticeSettings();
        }
    }

    private void noticeSettings() {
        open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        show();
    }

    private void line(String value) { ui.add(ui.body, ui.text(value, 16, Screen.MUTED, false), 9); }
    private void message(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException unavailable) { message("Hãy mở mục này trong Cài đặt của điện thoại."); }
    }
}
