package vn.anti.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.Normalizer;
import java.util.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class AppPickerActivity extends Activity {
    private final List<AppCatalog.Item> filtered = new ArrayList<>();
    private List<AppCatalog.Item> apps = Collections.emptyList();
    private Screen ui;
    private TextView hint;
    private EditText input;
    private final Rows rows = new Rows();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = Screen.preferences(this, "Thêm ứng dụng", this::finish);
        input = ui.input("Tìm ứng dụng", saved == null ? "" : saved.getString("query"), false);
        ui.body.removeView(input);
        LinearLayout area = ui.listArea();
        ui.add(area, input, 8);
        hint = ui.text("Đang tìm ứng dụng trên máy…", 14, Screen.MUTED, false);
        hint.setPadding(0, ui.dp(8), 0, ui.dp(10));
        ui.add(area, hint, 4);
        ListView list = new ListView(this);
        list.setAdapter(rows);
        list.setDivider(new android.graphics.drawable.ColorDrawable(Screen.BORDER));
        list.setDividerHeight(1);
        list.setOnItemClickListener((parent,view,position,id) -> {
            String pkg = filtered.get(position).info.packageName;
            setResult(RESULT_OK, new Intent().putExtra(AppCatalog.EXTRA_PACKAGE, pkg));
            finish();
        });
        area.addView(list, new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        input.addTextChangedListener(new TextWatcher() {
            public void afterTextChanged(Editable text) { filter(); }
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
        });
        Set<Target> selected = new HashSet<>(Store.get(this).book.enabled);
        new Thread(() -> {
            try {
                List<AppCatalog.Item> options = AppCatalog.available(getApplicationContext(), selected);
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    apps = options;
                    filter();
                });
            } catch (RuntimeException unavailable) {
                runOnUiThread(() -> hint.setText("Không tải được danh sách. Hãy mở lại mục này."));
            }
        }, "ANTI-apps").start();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("query",input.getText().toString());
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
                .replaceAll("\\p{M}+","").replace('đ','d').trim();
    }

    private void filter() {
        String q = plain(input.getText().toString());
        filtered.clear();
        for (AppCatalog.Item app : apps) {
            if (plain(app.target.title).contains(q) || plain(app.info.packageName).contains(q)) filtered.add(app);
        }
        hint.setText(filtered.isEmpty()
                ? "Không còn ứng dụng phù hợp. Trình duyệt có mục riêng."
                : "Chỉ hiện ứng dụng chưa chọn. Trình duyệt có mục riêng.");
        rows.notifyDataSetChanged();
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return filtered.size(); }
        @Override public AppCatalog.Item getItem(int i) { return filtered.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            LinearLayout row = (LinearLayout)recycled;
            if (row == null) {
                row = ui.row();
                row.setPadding(ui.dp(4),ui.dp(12),ui.dp(4),ui.dp(12));
                row.addView(new ImageView(AppPickerActivity.this),ui.dp(36),ui.dp(36));
                LinearLayout labels = ui.stack();
                labels.setPadding(ui.dp(14),0,ui.dp(8),0);
                labels.addView(ui.text("",17,Screen.WHITE,true));
                labels.addView(ui.text("",13,Screen.MUTED,false));
                row.addView(labels,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
                row.addView(ui.text("＋",20,Screen.PEACH,true));
            }
            AppCatalog.Item item = getItem(position);
            ((ImageView)row.getChildAt(0)).setImageDrawable(item.icon(getPackageManager()));
            LinearLayout labels = (LinearLayout) row.getChildAt(1);
            ((TextView)labels.getChildAt(0)).setText(item.target.title);
            ((TextView)labels.getChildAt(1)).setText(item.info.packageName);
            return row;
        }
    }
}
