package vn.anti.gate;

import android.Manifest;
import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Process;
import static vn.anti.gate.UsageTracker.Prompt;

// Only Android renders these notices. No full-screen intent, overlay, URL,
// work purpose or package name in notification text or lock-screen actions.
final class Reminders {
    static final String RUN = "running", ASK = "reminders";
    static final int ONGOING = 25, PROMPT = 26;
    private final Context context;
    private final NotificationManager manager;

    Reminders(Context context) {
        this.context = context;
        manager = context.getSystemService(NotificationManager.class);
        NotificationChannel running = new NotificationChannel(RUN, "Trạng thái ANTI",
                NotificationManager.IMPORTANCE_LOW);
        running.setShowBadge(false);
        running.setDescription("Có thể tắt riêng mục này. ANTI vẫn nhắc khi mở ứng dụng và hết giờ.");
        NotificationChannel ask = new NotificationChannel(ASK, "Nhắc khi mở và hết giờ",
                NotificationManager.IMPORTANCE_HIGH);
        ask.setShowBadge(false);
        ask.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        manager.createNotificationChannel(running);
        manager.createNotificationChannel(ask);
    }

    static boolean usage(Context context) {
        try {
            AppOpsManager ops = context.getSystemService(AppOpsManager.class);
            int result = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
            return result == AppOpsManager.MODE_ALLOWED;
        } catch (RuntimeException unavailable) { return false; }
    }

    static boolean statusVisible(Context context) {
        NotificationChannel channel = context.getSystemService(NotificationManager.class)
                .getNotificationChannel(RUN);
        return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    // Android still receives the foreground notification. Hiding its channel
    // must not disable detection or the separate reminder fallback.
    static boolean remindersEnabled(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled() || (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED)) return false;
        NotificationChannel ask = nm.getNotificationChannel(ASK);
        return ask != null && ask.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private PendingIntent screen(int request, Intent intent) {
        return PendingIntent.getActivity(context, request, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification.Builder base(String channel) {
        return new Notification.Builder(context, channel).setSmallIcon(R.drawable.mark)
                .setColor(Screen.PEACH).setShowWhen(false).setVisibility(Notification.VISIBILITY_SECRET);
    }

    private Notification.Action action(String title, PendingIntent tap) {
        return new Notification.Action.Builder((android.graphics.drawable.Icon)null, title, tap).build();
    }

    Notification status() {
        PendingIntent settings = screen(1, new Intent(context, StatusActivity.class));
        PendingIntent off = PendingIntent.getService(context, 2,
                new Intent(context, UsageMonitor.class).setAction(UsageMonitor.STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = base(RUN).setContentTitle("Đang bật nhắc tự động")
                .setContentText("Áp dụng cho ứng dụng bạn chọn.").setContentIntent(settings)
                .setCategory(Notification.CATEGORY_SERVICE).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(action("Tắt nhắc", off));
        if (Build.VERSION.SDK_INT >= 31)
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    void show(Target app, Prompt kind, Store store) {
        String title, description = "Chạm để chọn thời gian.";
        switch (kind) {
            case EXPIRED:
                title = store.work(app) ? "Việc của bạn xong chưa?" : "Đã hết giờ giải trí";
                description = "Chạm để xem lại.";
                break;
            case SWITCH: title = "Bạn vừa đổi ứng dụng 3 lần"; break;
            case REMEMBER: title = "Bạn vừa chọn dừng lướt"; break;
            case NIGHT:
                title = "Đến giờ nghỉ rồi";
                description = "Thử đặt máy ngoài tầm tay.";
                break;
            case REST:
                title = "Bạn đang nghỉ";
                description = "Chạm để xem thời gian còn lại.";
                break;
            default: title = "Bạn mở ứng dụng để làm gì?";
        }
        Intent open = DoorActivity.intent(context, app, kind);
        PendingIntent gate = screen(3, open);
        PendingIntent stop = screen(4, new Intent(context, BreakActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
        Notification.Builder b = base(ASK).setContentTitle(title).setContentText(description)
                .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(gate).setAutoCancel(true)
                .addAction(action("Dừng lướt", stop)).addAction(action("Mở ANTI", gate));
        manager.notify(PROMPT, b.build());
    }

    void clear() { manager.cancel(PROMPT); }
}
