package vn.anti.gate;

import android.app.*;
import android.content.*;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import vn.anti.gate.Contract.Rule;
import static vn.anti.gate.Contract.webLabel;
import static vn.anti.gate.Rules.*;
import static vn.anti.gate.PreferenceList.*;

public final class SettingsActivity extends Activity {
    private static final int EXPORT = 20, IMPORT = 21, PICK = 22;
    private enum Page {
        ROOT("Cài đặt"), APPS("Ứng dụng"), APP_MODE("Mức nhắc"), WEB("Trình duyệt"), BED("Giờ ngủ"),
        REPEAT("Mở liên tục"), REST("Khi dừng lướt"), ACTIONS("Việc thay thế"),
        EDIT("Sửa gợi ý"), DATA("Dữ liệu trên máy");
        final String title;
        Page(String title) { this.title = title; }
    }
    private Store store;
    private Screen screen;
    private PreferenceList list;
    private Page page = Page.ROOT;
    private boolean night, fromRest, fromApps;
    private int editing, rootScroll, detailScroll;
    private EditText action;
    private Target selected;
    private int proposed, appsScroll;
    private java.util.Map<Target,AppCatalog.Item> catalog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = Store.get(this);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        if (state != null) {
            page = Page.valueOf(state.getString("page", "ROOT"));
            if (page == Page.APP_MODE) {
                selected = Target.restore(state.getString("id",""), state.getString("label",""));
                proposed = state.getInt("proposed");
                appsScroll = state.getInt("appsScroll");
                if (selected == null) page = Page.APPS;
            }
            night = state.getBoolean("night");
            fromRest = state.getBoolean("fromRest");
            fromApps = state.getBoolean("fromApps");
            editing = state.getInt("editing");
            rootScroll = state.getInt("rootScroll");
            detailScroll = state.getInt("detailScroll");
        }
        show(state == null ? 0 : state.getInt("scroll"));
        if (state != null && page == Page.EDIT) action.setText(state.getString("draft"));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("page", page.name());
        if (page == Page.APP_MODE) {
            out.putString("id", selected.name());
            out.putString("label", selected.title);
            out.putInt("proposed", proposed);
            out.putInt("appsScroll", appsScroll);
        }
        out.putBoolean("night", night);
        out.putBoolean("fromRest", fromRest);
        out.putBoolean("fromApps", fromApps);
        out.putInt("editing", editing);
        out.putInt("rootScroll", rootScroll);
        out.putInt("detailScroll", detailScroll);
        out.putInt("scroll", screen.scroller.getScrollY());
        if (page == Page.EDIT) out.putString("draft", action.getText().toString());
    }

    @Override protected void onRestart() {
        super.onRestart();
        catalog = null;
        if (page != Page.EDIT) refresh();
    }

    @Override public void onBackPressed() { back(); }

    private void back() {
        if (page == Page.ROOT) { finish(); return; }
        if (page == Page.APP_MODE) {
            page = Page.APPS;
            show(appsScroll);
            return;
        }
        if (page == Page.EDIT) page = Page.ACTIONS;
        else if (page == Page.WEB && fromApps) { page = Page.APPS; fromApps = false; }
        else if (page == Page.WEB && fromRest) page = Page.REST;
        else page = Page.ROOT;
        fromRest = false;
        show(page == Page.ROOT ? rootScroll : detailScroll);
    }

    private void open(Page next) {
        if (page == Page.ROOT) rootScroll = screen.scroller.getScrollY();
        else detailScroll = screen.scroller.getScrollY();
        fromRest = page == Page.REST;
        page = next;
        show(0);
    }

    private void refresh() { show(screen.scroller.getScrollY()); }

    private void show(int offset) {
        action = null;
        store.settle();
        Screen ui = screen = Screen.preferences(this, page.title, this::back);
        list = new PreferenceList(ui);
        Ledger b = store.book;
        switch (page) {
            case ROOT: overview(b); break;
            case APPS: apps(b); break;
            case APP_MODE: appMode(b); break;
            case WEB: web(b); break;
            case BED: sleep(b); break;
            case REPEAT: repeat(b); break;
            case REST: rest(b); break;
            case ACTIONS: actions(b); break;
            case EDIT: edit(b); break;
            case DATA: data(); break;
        }
        if (offset > 0) ui.scroller.post(() -> ui.scroller.scrollTo(0, offset));
    }

    private void overview(Ledger b) {
        list.status(UsageMonitor.connected, () -> startActivity(new Intent(this, StatusActivity.class)));
        waiting(Rule.values());
        list.group("Bảo vệ", Screen.PEACH);
        list.link(R.drawable.nav_apps, "Ứng dụng", (b.enabled.size() - 1) + " đã chọn", () -> open(Page.APPS));
        list.link(R.drawable.nav_web, "Trình duyệt", webLabel(b.web), () -> open(Page.WEB));
        list.link(R.drawable.nav_moon, "Giờ ngủ", store.tonight() ? "Chỉ việc gấp" : b.guard ? clock(b.bed) + " – " + clock(b.wake) : "Tắt",
                () -> open(Page.BED));
        list.link(R.drawable.nav_repeat, "Mở liên tục", b.pauseSeconds == 0 ? "Không chờ" :
                "Chờ " + b.pauseSeconds + " giây", () -> open(Page.REPEAT));
        line("Tăng mức nhắc ngay. Giảm sau 24 giờ.");
        list.group("Khi muốn dừng", MINT);
        list.link(R.drawable.nav_pause, "Khi dừng lướt", b.restMinutes == 0 ? "Chỉ thoát" : b.restMinutes + " phút", () -> open(Page.REST));
        list.link(R.drawable.nav_leaf, "Việc thay thế", "Ngày và tối", () -> open(Page.ACTIONS));
        list.group("Cá nhân", LILAC);
        list.link(R.drawable.nav_chart, "Nhìn lại 7 ngày", "",
                () -> startActivity(new Intent(this, WeekActivity.class)));
        list.link(R.drawable.nav_data, "Dữ liệu trên máy", "", () -> open(Page.DATA));
    }

    // Looser rules that are waiting. Tapping one keeps the current rule instead.
    private void waiting(Rule... rules) {
        boolean first = true;
        for (Contract.Change c : new java.util.ArrayList<>(store.book.pending)) {
            if (!java.util.Arrays.asList(rules).contains(c.rule)) continue;
            if (first) list.group("Đang chờ nới · chạm để hủy", LILAC);
            first = false;
            list.detail(Contract.label(c), "Có hiệu lực lúc " + when(c.at), null, () -> {
                store.cancel(c);
                message("Đã hủy. Giữ luật hiện tại.");
                refresh();
            });
        }
    }

    private String when(long at) {
        return Ledger.local(at, ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM"));
    }

    private void change(Rule rule, Target app, int value) {
        long at = store.change(rule, app, value);
        if (at > 0) message("Đã hẹn đổi lúc " + when(at) + ".");
        // Let a switch finish its own click before the screen is rebuilt.
        screen.scroller.post(this::refresh);
    }

    private void apps(Ledger b) {
        waiting(Rule.APP);
        list.group(null, Screen.PEACH);
        list.link(R.drawable.nav_web, "Trình duyệt", webLabel(b.web), this::startWebFromApps);
        if (b.web == Web.MANUAL) line("Mở trình duyệt trực tiếp vẫn tự do, kể cả lúc nghỉ.");
        if (b.enabled.size() == 1) line("Chọn những ứng dụng bạn thường mở theo thói quen.");
        else {
            list.group("Đã chọn · " + (b.enabled.size() - 1), MINT);
            for (Target app : b.enabled) {
                if (app == Target.WEB) continue;
                AppCatalog.Item item = catalog == null ? null : catalog.get(app);
                String mode = Target.label(b.mode(app));
                if (catalog != null && item == null) mode += " · Chưa tìm thấy trên máy";
                list.app(app, mode, item == null ? null : item.icon(getPackageManager()), () -> select(app));
            }
        }
        screen.main("＋ Thêm ứng dụng", () -> startActivityForResult(new Intent(this, AppPickerActivity.class), PICK));
        if (catalog == null) {
            Screen original = screen;
            new Thread(() -> {
                try {
                    java.util.Map<Target,AppCatalog.Item> result = AppCatalog.list(getApplicationContext());
                    runOnUiThread(() -> {
                        if (original != screen || isDestroyed() || isFinishing()) return;
                        catalog = result;
                        refresh();
                    });
                } catch (RuntimeException unavailable) {
                    runOnUiThread(() -> message("Chưa tải được biểu tượng ứng dụng."));
                }
            }, "ANTI-icons").start();
        }
    }

    private void startWebFromApps() {
        fromApps = true;
        open(Page.WEB);
    }

    private void select(Target app) {
        appsScroll = screen.scroller.getScrollY();
        selected = app;
        proposed = store.book.mode(app);
        page = Page.APP_MODE;
        show(0);
    }

    private void appMode(Ledger b) {
        screen.section(selected.title);
        if (selected.name().startsWith("pkg:")) line(selected.name().substring(4));
        list.group("Khi nào nhắc?", MINT);
        int current = b.mode(selected);
        for (int mode : new int[]{Target.ALWAYS, Target.EVENING, Target.OFF}) {
            String detail = mode == Target.ALWAYS ? "Khi mở ứng dụng mà không còn thời gian."
                    : mode == Target.EVENING ? "Từ " + windDown(b) + " đến " + clock(b.wake)
                    + " và trong lúc nghỉ." : "Không gửi lời nhắc cho ứng dụng này.";
            list.detail(Target.label(mode), detail, mode == proposed, () -> { proposed = mode; refresh(); });
        }
        Contract.Change pending = Contract.find(b, Rule.APP, selected);
        if (pending != null) {
            line(Contract.label(pending) + " từ " + when(pending.at) + ".");
            screen.link("Hủy thay đổi đang chờ", () -> { store.cancel(pending); back(); });
        }
        boolean delay = Contract.loosens(b, new Contract.Change(Rule.APP,selected,proposed,0));
        line(delay ? "Mức nhắc hiện tại sẽ giữ thêm 24 giờ. Bạn có thể hủy trong lúc chờ."
                : "Tăng mức nhắc có hiệu lực ngay. Giảm mức nhắc sẽ chờ 24 giờ.");
        if (current != Target.OFF && proposed == current) shortcut(selected);
        if (proposed != current) {
            screen.main(delay ? "Đặt thay đổi sau 24 giờ" : "Áp dụng ngay", () -> {
                long at = store.change(Rule.APP, selected, proposed);
                if (at > 0) message("Có hiệu lực lúc " + when(at) + ".");
                else message("Đã lưu " + selected.title + " · " + Target.label(proposed));
                if (current == Target.OFF) appsScroll = Integer.MAX_VALUE;
                back();
            });
        }
    }

    private void shortcut(Target target) {
        screen.section("Hỏi trước khi mở");
        line("Lối tắt hỏi trước khi vào. Để ANTI tự hiện khi mở biểu tượng gốc, vào Cài đặt → Kiểm tra.");
        screen.option("Ghim lối tắt lên màn hình chính", () -> DoorActivity.pin(this, target));
        screen.link("Mở qua ANTI ngay", () -> DoorActivity.open(this, target.name()));
    }

    private void web(Ledger b) {
        waiting(Rule.WEB);
        list.group("Khi nào nhắc?", Screen.PEACH);
        webChoice(b, Web.MANUAL, "Chỉ khi mở từ ANTI. Mở trực tiếp vẫn tự do, kể cả lúc nghỉ.");
        webChoice(b, Web.REST_ONLY, "Chỉ khi bạn đang nghỉ.");
        webChoice(b, Web.EVENING, "Từ " + windDown(b) + " đến " + clock(b.wake)
                + " và khi nghỉ. Áp dụng cả khi tắt chế độ Giờ ngủ.");
        webChoice(b, Web.ALWAYS, "Mỗi lần mở trình duyệt khi hết giờ.");
        line("Tăng mức nhắc có hiệu lực ngay. Giảm mức nhắc sẽ chờ 24 giờ.");
        line("ANTI chỉ nhận biết ứng dụng trình duyệt. ANTI không đọc địa chỉ, lọc nội dung hay nhận biết trang mở bên trong ứng dụng khác.");
        shortcut(Target.WEB);
    }

    private void webChoice(Ledger b, Web mode, String summary) {
        list.detail(webLabel(mode), summary, b.web == mode, () -> change(Rule.WEB, null, mode.ordinal()));
    }

    private String windDown(Ledger b) { return clock((b.bed + 1440 - 30) % 1440); }

    private void sleep(Ledger b) {
        waiting(Rule.GUARD, Rule.BED, Rule.WAKE);
        line("Muốn ANTI tự hiện khi mở trực tiếp, chọn mức nhắc phù hợp và bật tự hiện ở Cài đặt → Kiểm tra.");
        toggle("Bảo vệ giờ ngủ", b.guard, enabled -> change(Rule.GUARD, null, enabled ? 1 : 0));
        list.group("Lịch hằng ngày", Screen.PEACH);
        list.link(R.drawable.nav_moon, "Đi ngủ", clock(b.bed), () -> pick(true));
        list.link(R.drawable.nav_ok, "Thức dậy", clock(b.wake), () -> pick(false));
        if (b.guard && !store.tonight()) {
            toggle("Chỉ việc gấp tối nay", false, checked -> {
                store.startTonight();
                screen.scroller.post(this::refresh);
            });
        }
        if (store.tonight()) {
            screen.section(windDown(b) + " – " + clock(b.wake) + " · Chỉ việc gấp tối nay");
            line("Từ 30 phút trước giờ ngủ, chỉ còn 1 phút mỗi lần cho việc gấp. Bạn đã chọn điều này lúc tỉnh táo, nên nó giữ đến " + clock(b.wake) + " rồi tự trở lại lịch thường.");
        } else if (b.guard) {
            line("Bật “Chỉ việc gấp tối nay” để giới hạn còn 1 phút mỗi lượt từ " + windDown(b) + " đến " + clock(b.wake) + " cho riêng đêm này.");
            screen.section("Từ " + windDown(b) + " · Chuẩn bị ngủ");
            line("Lượt mới tối đa 5 phút và kết thúc chậm nhất lúc " + clock(b.bed) + ".");
            screen.section("Từ " + clock(b.bed) + " · Giờ ngủ");
            line("Chỉ còn lối vào cho việc cần, tối đa 5 phút. Lần tiếp theo trong 10 phút chỉ còn 1 phút.");
        } else line("Đang tắt. Các ứng dụng vẫn dùng quy tắc ban ngày.");
        line(b.web == Web.MANUAL ? "Mở trình duyệt trực tiếp vẫn tự do cả đêm." : "Trình duyệt · " + webLabel(b.web));
        line("Đổi lịch hay chế độ sẽ kết thúc các lượt đang dùng.");
    }

    private void pick(boolean start) {
        Ledger b = store.book;
        int value = start ? b.bed : b.wake;
        new TimePickerDialog(this, (picker, hour, minute) -> {
            int time = hour * 60 + minute;
            Contract.Change other = Contract.find(b, start ? Rule.WAKE : Rule.BED, null);
            if (time == (start ? b.wake : b.bed) || (other != null && time == other.value)) {
                message("Hai giờ cần khác nhau.");
                return;
            }
            change(start ? Rule.BED : Rule.WAKE, null, time);
        }, value / 60, value % 60, true).show();
    }

    private void repeat(Ledger b) {
        waiting(Rule.PAUSE);
        list.group("Chờ trước khi giải trí", Screen.PEACH);
        for (int delay : new int[]{0, 5, 10}) {
            list.detail(delay == 0 ? "Không chờ" : delay + " giây", "", b.pauseSeconds == delay,
                    () -> change(Rule.PAUSE, null, delay));
        }
        line("Áp dụng sau 2 lần chọn vào hoặc thoát qua ANTI trong 10 phút. Bạn luôn có thể rời đi ngay.");
        line("Khi bật chờ, ANTI cũng nhắc nếu bạn đổi ứng dụng 3 lần trong 3 phút và vẫn còn giờ giải trí.");
        line("Trong 3 phút sau khi bạn chọn dừng, ANTI có thể nhắc lại một lần khi mở ứng dụng đã chọn. Việc cần vẫn vào được.");
        screen.section("Khi vào để làm việc");
        line("Trong 10 phút, từ lượt thứ 3 ban ngày hoặc thứ 2 buổi tối, mỗi lượt chỉ còn 1 phút. Quy tắc này độc lập với thời gian chờ.");
    }

    private void rest(Ledger b) {
        line("Nút “Dừng lướt ngay” hủy các hẹn giờ của ANTI và đưa bạn về màn hình chính.");
        list.group("Sau khi thoát", MINT);
        for (int minutes : new int[]{0, 5, 10, 15}) {
            list.detail(minutes == 0 ? "Chỉ thoát" : "Nghỉ " + minutes + " phút", "", b.restMinutes == minutes, () -> {
                b.restMinutes = minutes;
                store.save();
                refresh();
            });
        }
        if (b.restMinutes > 0) line(b.restScope() + " Khi đi qua ANTI, mỗi lượt việc gấp có 1 phút.");
        else line("Có thể mở lại ngay theo các quy tắc hiện tại.");
        screen.option("Trình duyệt · " + webLabel(b.web), () -> open(Page.WEB));
        screen.section("Dừng từ bảng điều khiển");
        line("Vuốt từ trên xuống, chọn Chỉnh sửa và thêm “Dừng lướt”. Nút này dùng lựa chọn ở trên.");
        if (Build.VERSION.SDK_INT >= 33) screen.option("Thêm nút Dừng lướt", this::addTile);
        line("Bạn cũng có thể nhấn giữ biểu tượng ANTI rồi chọn “Dừng lướt”.");
    }

    private void addTile() {
        String manual = "Hãy thêm Dừng lướt từ phần Chỉnh sửa bảng điều khiển.";
        try {
            getSystemService(StatusBarManager.class).requestAddTileService(
                    new ComponentName(this, RestTile.class), "Dừng lướt",
                    Icon.createWithResource(this, R.drawable.nav_pause), getMainExecutor(), result -> {
                        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
                            message("Đã thêm Dừng lướt.");
                        else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                            message("Đã có nút Dừng lướt trong bảng điều khiển.");
                        else if (result != StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)
                            message(manual);
                    });
        } catch (RuntimeException unavailable) { message(manual); }
    }

    private void actions(Ledger b) {
        LinearLayout periods = screen.row();
        for (boolean evening : new boolean[]{false, true}) {
            Button tab = screen.button(evening ? "Buổi tối" : "Ban ngày", night == evening,
                    () -> { night = evening; show(0); });
            tab.setSelected(night == evening);
            tab.setTextSize(16);
            tab.setMinHeight(screen.dp(49));
            screen.half(periods, tab);
        }
        screen.add(screen.body, periods, 8);
        line(night ? "Từ " + windDown(b) + " đến " + clock(b.wake) + ". Chạm để sửa gợi ý."
                : "Chọn một việc nhỏ cho mỗi cảm giác. Chạm để sửa.");
        list.group("Khi bạn thấy…", MINT);
        for (int i = 0; i < Ledger.NEEDS.length; i++) {
            int index = i;
            list.detail(Ledger.NEEDS[i], (night ? b.nightActions : b.actions)[i], null,
                    () -> { editing = index; open(Page.EDIT); });
        }
    }

    private void edit(Ledger b) {
        String[] choices = night ? b.nightActions : b.actions;
        screen.section(Ledger.NEEDS[editing] + (night ? " · Buổi tối" : " · Ban ngày"));
        line("Chọn một việc bạn có thể bắt đầu trong 2 phút.");
        action = screen.input("Việc bạn muốn làm", choices[editing], true);
        screen.main("Lưu gợi ý", () -> {
            String value = action.getText().toString().trim();
            if (!Ticket.hasText(value)) {
                action.setError("Hãy nhập một hành động.");
                return;
            }
            choices[editing] = value;
            store.save();
            back();
        });
    }

    private void data() {
        screen.section("Sao lưu và khôi phục");
        line("Tệp sao lưu chứa câu trả lời và ghi chú riêng tư, chưa mã hóa. Hãy chọn thư mục trên điện thoại.");
        screen.option("Xuất bản sao lưu", () -> choose(true));
        screen.option("Nhập bản sao lưu", () -> choose(false));
        screen.section("Xóa dữ liệu");
        line("Thao tác này không thể hoàn tác. Các tệp bạn đã xuất vẫn còn.");
        Button wipe = screen.button("Xóa dữ liệu trong ANTI", false, () ->
                new AlertDialog.Builder(this).setTitle("Xóa sạch dữ liệu?")
                        .setMessage("Xóa sổ, số liệu, hẹn giờ và cài đặt trong ANTI. Các tệp đã xuất vẫn còn trên máy.")
                        .setNegativeButton("Hủy", null).setPositiveButton("Xóa sạch", (d, w) -> {
                            UsageMonitor.disable(this);
                            store.wipe();
                            back();
                            message("Đã xóa dữ liệu trong ANTI.");
                        }).show());
        wipe.setTextColor(0xffffa6a1);
        screen.add(screen.body, wipe, 10);
    }

    private void toggle(String label, boolean checked, java.util.function.Consumer<Boolean> change) {
        Switch button = new Switch(this);
        button.setText(label);
        button.setChecked(checked);
        button.setTextColor(Screen.WHITE);
        button.setTextSize(17);
        button.setMinHeight(screen.dp(55));
        button.setOnCheckedChangeListener((v, value) -> change.accept(value));
        screen.add(screen.body, button, 3);
    }

    private void line(String text) {
        screen.add(screen.body, screen.text(text, 16, Screen.MUTED, false), 12);
    }

    private void choose(boolean write) {
        Intent picker = new Intent(write ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                .setType(write ? "application/octet-stream" : "*/*");
        if (write) picker.putExtra(Intent.EXTRA_TITLE, "ANTI-" + LocalDate.now() + ".anti");
        try {
            startActivityForResult(picker, write ? EXPORT : IMPORT);
        } catch (ActivityNotFoundException e) {
            message("Không tìm thấy trình chọn tệp trên máy.");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        if (request == PICK) {
            String pkg = data.getStringExtra(AppCatalog.EXTRA_PACKAGE);
            try {
                if (!AppCatalog.launchable(getPackageManager(),pkg) || AppCatalog.excluded(this).contains(pkg)) {
                    message("Ứng dụng này không còn khả dụng.");
                    return;
                }
                String title = getPackageManager().getApplicationLabel(
                        getPackageManager().getApplicationInfo(pkg,0)).toString();
                select(Target.installed(pkg,title));
            } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException gone) {
                message("Chưa thể chọn ứng dụng này.");
            }
            return;
        }
        if (data.getData() == null) return;
        Uri uri = data.getData();
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            message("Hãy chọn tệp trong bộ nhớ điện thoại.");
            return;
        }
        byte[] copy = request == EXPORT ? Backup.encode(store.book) : null;
        new Thread(() -> {
            try {
                if (request == EXPORT) {
                    try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IOException();
                        out.write(copy);
                    }
                    runOnUiThread(() -> message("Đã xuất bản sao lưu."));
                } else if (request == IMPORT) {
                    Ledger candidate;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new IOException();
                        candidate = Backup.read(in);
                    }
                    runOnUiThread(() -> confirmImport(candidate));
                }
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> message(request == IMPORT ?
                        "Bản sao lưu không hợp lệ. Dữ liệu hiện tại vẫn được giữ." : "Không thể ghi tệp."));
            }
        }, "ANTI-files").start();
    }

    private void confirmImport(Ledger candidate) {
        if (isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this).setTitle("Nhập bản sao lưu?")
                .setMessage("Thay sổ và cài đặt hiện tại bằng dữ liệu trong tệp. Luật lỏng hơn hiện tại sẽ chờ 24 giờ. Các lượt đang dùng sẽ kết thúc.")
                .setNegativeButton("Hủy", null).setPositiveButton("Nhập", (d, which) -> {
                    store.restore(candidate);
                    page = Page.ROOT;
                    show(0);
                    message("Đã khôi phục bản sao lưu.");
                }).show();
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
