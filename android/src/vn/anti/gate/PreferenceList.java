package vn.anti.gate;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;
import static vn.anti.gate.Screen.*;

// Reuse one layout for navigation, current values, and single-choice rows.
final class PreferenceList {
    static final int MINT = 0xff9fdfcb, LILAC = 0xffcabbff;
    private final Screen ui;
    private final Context context;
    private LinearLayout group;
    private int color;

    PreferenceList(Screen screen) {
        ui = screen;
        context = ui.body.getContext();
    }

    void group(String title, int accent) {
        color = accent;
        if (title != null) {
            TextView caption = ui.text(title, 15, color, true);
            caption.setPadding(ui.dp(4), 0, 0, 0);
            if (Build.VERSION.SDK_INT >= 28) caption.setAccessibilityHeading(true);
            ui.add(ui.body, caption, ui.small ? 15 : 16);
        }
        group = ui.stack();
        group.setBackground(ui.pill(CARD, 0));
        group.setClipToOutline(true);
        ui.add(ui.body, group, title == null ? 4 : 8);
    }

    void status(boolean connected, Runnable open) {
        boolean auto = connected && UsageMonitor.automatic(context);
        boolean fallback = auto && Store.get(context).delivery() == Store.Delivery.FALLBACK;
        boolean ok = connected && !fallback;
        int tint = ok ? MINT : PEACH;
        LinearLayout row = clickable(open);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),
                ui.pill(ok ? 0xff1a2b2d : 0xff33252a, 0), null));
        icon(row, ok ? R.drawable.nav_ok : R.drawable.nav_warn, tint, 21);
        String status = !connected ? "Nhắc tự động đã tắt" : !auto ? "Chỉ gửi thông báo"
                : fallback ? "Chưa tự hiện được" : "Đã bật tự hiện";
        TextView label = ui.text(status, 15, tint, true);
        label.setPadding(ui.dp(9), 0, ui.dp(5), 0);
        row.addView(label, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        row.addView(ui.text("Kiểm tra", 14, WHITE, true));
        icon(row, R.drawable.nav_next, tint, 17);
        ui.add(ui.body, row, 3);
    }

    void link(int image, String title, String value, Runnable open) {
        LinearLayout row = item(open, true);
        icon(row, image, color, 21);
        TextView summary = ui.text(value, 14, MUTED, false);
        TextView name = ui.text(title, 16, WHITE, true);
        name.setPadding(ui.dp(12), 0, ui.dp(4), 0);
        android.content.res.Configuration config = context.getResources().getConfiguration();
        if (!value.isEmpty() && (config.fontScale > 1.12f || config.screenWidthDp < 350)) {
            LinearLayout labels = ui.stack();
            labels.addView(name);
            summary.setPadding(ui.dp(12), ui.dp(2), 0, 0);
            labels.addView(summary);
            row.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        } else {
            row.addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            row.addView(summary);
        }
        icon(row, R.drawable.nav_next, MUTED, 17);
    }

    void app(Target app, String mode, android.graphics.drawable.Drawable icon, Runnable open) {
        LinearLayout row = item(open,true);
        ImageView badge = new ImageView(context);
        if (icon != null) badge.setImageDrawable(icon);
        else { badge.setImageResource(R.drawable.nav_apps); badge.setColorFilter(MUTED); }
        row.addView(badge, ui.dp(28), ui.dp(28));
        LinearLayout labels = ui.stack();
        labels.setPadding(ui.dp(12), 0, ui.dp(8), 0);
        ui.add(labels, ui.text(app.title, 16, WHITE, true), 0);
        ui.add(labels, ui.text(mode, 14, MUTED, false), 2);
        row.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        icon(row, R.drawable.nav_next, MUTED, 17);
    }

    void detail(String title, String value, Boolean selected, Runnable open) {
        LinearLayout row = item(open, false);
        boolean chosen = Boolean.TRUE.equals(selected);
        LinearLayout labels = ui.stack();
        labels.setPadding(0, ui.dp(4), ui.dp(10), ui.dp(4));
        ui.add(labels, ui.text(title, 17, chosen ? color : WHITE, true), 0);
        if (!value.isEmpty()) ui.add(labels, ui.text(value, 15, MUTED, false), 4);
        row.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (selected == null) icon(row, R.drawable.nav_next, MUTED, 18);
        else {
            row.setSelected(chosen);
            RadioButton radio = new RadioButton(context);
            radio.setButtonTintList(ColorStateList.valueOf(chosen ? color : MUTED));
            radio.setChecked(chosen);
            radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            radio.setClickable(false);
            radio.setFocusable(false);
            row.addView(radio);
        }
    }

    private LinearLayout clickable(Runnable open) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(ui.small ? 50 : 52));
        row.setPadding(ui.dp(15), ui.dp(9), ui.dp(10), ui.dp(9));
        row.setFocusable(true);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff), null,
                new android.graphics.drawable.ColorDrawable(WHITE)));
        row.setOnClickListener(v -> open.run());
        return row;
    }

    private LinearLayout item(Runnable open, boolean indent) {
        if (group.getChildCount() > 0) {
            View line = new View(context);
            line.setBackgroundColor(0xff363346);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(MATCH_PARENT, 1);
            size.setMargins(ui.dp(indent ? 48 : 15), 0, ui.dp(15), 0);
            group.addView(line, size);
        }
        LinearLayout row = clickable(open);
        ui.add(group, row, 0);
        return row;
    }

    private void icon(LinearLayout row, int drawable, int tint, int size) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(drawable);
        icon.setColorFilter(tint);
        row.addView(icon, ui.dp(size), ui.dp(size));
    }
}
