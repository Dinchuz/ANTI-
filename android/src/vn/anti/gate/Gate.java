package vn.anti.gate;

import android.view.Window;
import android.content.*;
import android.os.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import static vn.anti.gate.Ledger.*;
import static vn.anti.gate.Rules.*;

final class Gate {
    private enum Page { START, SETUP, GATE, EXIT, WORK, ONCE, REVIEW, EXPIRED,
                        RESCUE, REFLECT, SUPPORT, URGE, CANCEL, CONTINUE, SWITCH, SLIP, TIGHTEN, REMEMBER }
    private final Window window;
    private final Context context;
    private final Runnable settings, close, goHome;
    private final Target app;
    private final boolean manual;
    private final Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Page page;
    private Phase phase;
    private boolean done, atDoor, more, weekly;
    private int previousAction = -1;
    private int need;
    private Contract.Trigger trigger = Contract.Trigger.DRIFT;
    private Entry question;
    private EditText field;
    private TextView countdown, workHint;
    private Button playButton;
    private CheckBox recall;
    private String purpose;
    private long waitUntil;
    private boolean joining, repeatedNight, urgentChoice;
    private final Runnable tick = this::refresh;

    Gate(Window window, Target app, Runnable settings, Runnable close, Runnable goHome) {
        this.window = window;
        this.app = app;
        this.settings = settings;
        this.close = close;
        this.goHome = goHome;
        context = window.getContext();
        store = Store.get(context);
        manual = settings != null;
    }

    void restore(Bundle state) {
        previousAction = state.getInt("previousAction", -1);
        atDoor = state.getBoolean("door", !manual);
        more = state.getBoolean("more");
        waitUntil = state.getLong("wait");
        if (waitLeft() > 10_000L) waitUntil = 0;
        Page saved = "RECOVERY".equals(state.getString("page")) ? Page.REFLECT : Page.valueOf(state.getString("page"));
        if (saved == Page.REVIEW) {
            question = store.book.question(now(), ZoneId.systemDefault());
            if (question == null) saved = Page.START;
        }
        if (state.getString("phase", "").equals(store.phase().name())
                || (saved == Page.EXPIRED && store.urgent(app))) {
            render(saved);
            if (field != null && saved == Page.REVIEW) field.setText(state.getString("text", ""));
        } else root();
    }

    void save(Bundle state) {
        // Never persist work text or a support choice in Android's saved activity state.
        boolean sensitive = page == Page.URGE || page == Page.REFLECT || page == Page.EXIT;
        state.putString("page", sensitive ? Page.SUPPORT.name() : page.name());
        state.putString("phase", phase.name());
        state.putBoolean("door", atDoor);
        state.putBoolean("more", more);
        state.putLong("wait", waitUntil);
        state.putInt("previousAction", previousAction);
        if (page == Page.REVIEW && field != null) state.putString("text", field.getText().toString());
    }

    private long now() { return System.currentTimeMillis(); }
    private long waitLeft() { return Math.max(0, waitUntil - SystemClock.elapsedRealtime()); }

    void launch(boolean shortcut) {
        done = atDoor = more = false;
        store.settle();
        store.updateFade();
        page = UsageMonitor.connected || store.manualMode() ? Page.START : Page.SETUP;
        if (shortcut && store.phase() != Phase.REST) render(Page.RESCUE);
        else render(page);
    }

    void lookBack(boolean slip) {
        weekly = true;
        question = store.book.question(now(), ZoneId.systemDefault());
        if (slip) render(Page.SLIP);
        else if (question != null) render(Page.REVIEW);
        else root();
    }

    void begin(boolean expired) {
        done = more = false;
        atDoor = true;
        store.updateFade();
        purpose = expired && store.work(app) ? store.takePurpose(app) : null;
        repeatedNight = !manual && store.phase().night() && store.repeatNightDoor();
        long time = now();
        if (!expired && store.book.opened(app, time)) store.save();
        waitUntil = SystemClock.elapsedRealtime() +
                (recent(store.book, time) >= 2 ? store.book.pauseSeconds * 1000L : 0);
        if (!expired && store.reminderDue()) {
            previousAction = store.book.stops.consume();
            render(Page.REMEMBER);
        } else render(expired ? Page.EXPIRED : Page.GATE);
    }

    void continuing() {
        atDoor = true;
        render(Page.CONTINUE);
    }

    void stop() { handler.removeCallbacks(tick); }

    void switching() {
        atDoor = true;
        render(Page.SWITCH);
    }

    void resumed() {
        if (page == Page.SETUP && (UsageMonitor.connected || store.manualMode())) render(Page.START);
        else if (page == Page.START) render(Page.START);
        else refresh();
    }

    void settingsClosed() { launch(false); }

    private void root() {
        if (weekly) { done = true; stop(); close.run(); }
        else render(atDoor ? Page.GATE : Page.START);
    }

    private void refresh() {
        stop();
        if (done || weekly) return;
        if ((page == Page.SWITCH || page == Page.CONTINUE) && store.left(app) == 0) {
            begin(true);
            return;
        }
        if (phase != store.phase() && page != Page.SETUP && page != Page.REVIEW) {
            if (page == Page.EXPIRED && store.urgent(app)) render(Page.EXPIRED);
            else root();
            return;
        }
        if (countdown != null) countdown.setText("Còn lại  ·  " + timer(store.restLeft()));
        if (playButton != null) {
            long wait = waitLeft();
            long shared = store.playLeft();
            if (joining && shared == 0) {
                render(Page.ONCE);
                return;
            }
            playButton.setEnabled(wait == 0);
            playButton.setAlpha(wait > 0 ? .65f : 1f);
            playButton.setText(wait > 0 ? "Dừng một chút  ·  " + timer(wait) :
                    joining ? "Dùng " + timer(shared) + " còn lại" : "Giải trí có hẹn giờ");
        }
        if (page != Page.SETUP && page != Page.REVIEW) {
            handler.postDelayed(tick, countdown != null || joining || waitLeft() > 0 ? 500 : 1000);
        }
    }

    private void render(Page next) {
        stop();
        phase = store.phase();
        if ((next == Page.ONCE || next == Page.REMEMBER) && (phase == Phase.REST || phase.night())) next = Page.GATE;
        if (next == Page.EXPIRED && (!store.hasTicket(app) || (phase.urgentOnly() && !store.work(app)))) next = Page.GATE;
        if (next != Page.EXPIRED) purpose = null;
        int secure = android.view.WindowManager.LayoutParams.FLAG_SECURE;
        if (next == Page.WORK || purpose != null || next == Page.URGE) window.addFlags(secure);
        else window.clearFlags(secure);
        page = next;
        field = null;
        recall = null;
        workHint = null;
        countdown = null;
        playButton = null;
        joining = false;
        urgentChoice = page == Page.WORK && Rules.urgentWork(phase, workCount(store.book, now()));
        boolean menu = manual && (page == Page.START || page == Page.SETUP);
        Screen ui = new Screen(window, atDoor ? app.title : "", menu ? settings : null);
        switch (page) {
            case SETUP:
                ui.scene(false);
                ui.title("Dừng một nhịp");
                ui.detail("Khi bạn mở ứng dụng đã chọn, ANTI có thể tự hiện để hỏi bạn cần gì.");
                ui.detail("Bạn cũng có thể dùng lối tắt mà không cần cấp quyền.");
                ui.main("Thiết lập tự hiện", () -> context.startActivity(new Intent(context, StatusActivity.class)));
                ui.minor("Dùng thủ công", () -> { UsageMonitor.disable(context); render(Page.START); });
                break;
            case START:
                start(ui);
                break;
            case GATE:
                door(ui);
                break;
            case REMEMBER:
                ui.scene(false, 35);
                ui.accent("Bạn vừa chọn dừng lướt");
                boolean nightPlan = scheduled(store.book, now(), ZoneId.systemDefault()) != Phase.DAY;
                String plan = previousAction >= 0
                        ? (nightPlan ? store.book.nightActions : store.book.actions)[previousAction]
                        : nightPlan ? "Mang máy đến chỗ sạc nhé?" : "Thử đứng lên và để máy xa tầm tay.";
                ui.title(plan);
                workOption(ui);
                ui.main("Đặt máy xuống", () -> home(true));
                entertainment(ui);
                break;
            case CONTINUE:
                ui.scene(true, 55);
                ui.title("Bạn vẫn còn thời gian");
                ui.detail(stopSummary());
                ui.main("Dừng lướt ngay", this::finishSession);
                ui.minor("Tiếp tục lượt đang dùng", () -> {
                    if (store.left(app) == 0) { begin(true); return; }
                    if (!store.work(app)) store.resumedPlay(app);
                    store.recordReturn(app);
                    done = true;
                    stop();
                    close.run();
                });
                break;
            case SWITCH:
                ui.scene(true, 65);
                ui.title("Bạn vừa đổi ứng dụng 3 lần");
                ui.detail("Trong vòng 3 phút. " + stopSummary());
                ui.main("Dừng lướt ngay", this::finishSession);
                ui.minor("Dùng tiếp thời gian còn lại", () -> {
                    if (store.left(app) == 0) begin(true);
                    else { store.resumedPlay(app); store.recordReturn(app); done = true; stop(); close.run(); }
                });
                break;
            case RESCUE:
                ui.scene(true, 55);
                ui.title("Dừng lướt ngay?");
                ui.detail(stopSummary());
                scope(ui, store.book.restMinutes > 0);
                ui.main("Dừng lướt ngay", this::finishSession);
                ui.minor("Quay lại", this::back);
                break;
            case SUPPORT:
                ui.scene(true, 85);
                ui.title("Bạn cần hỗ trợ gì?");
                ui.detail("ANTI không ghi lại lựa chọn này.");
                ui.option("Tôi đang bị cuốn theo", () -> render(Page.REFLECT));
                ui.option("Tôi đang có thôi thúc", () -> render(Page.URGE));
                ui.minor("Quay lại", this::root);
                break;
            case URGE:
                ui.scene(true, 112);
                ui.title("Cứ từ từ");
                ui.detail("Bạn chưa cần quyết định ngay lúc này.");
                ui.accent("Đứng dậy");
                ui.accent("Đặt điện thoại xuống");
                ui.accent("Đi sang chỗ khác");
                int rescue = Math.max(10, store.book.restMinutes);
                scope(ui, true);
                ui.main("Dừng và nghỉ " + rescue + " phút", () -> stopAll(rescue));
                ui.minor("Quay lại", this::back);
                break;
            case CANCEL:
                ui.scene(false);
                ui.title("Kết thúc nghỉ sớm?");
                ui.detail("ANTI sẽ nhắc theo lịch bạn đã đặt.");
                ui.main("Tiếp tục nghỉ", () -> home(false));
                ui.minor("Kết thúc nghỉ", () -> { store.cancelRest(); root(); });
                break;
            case REFLECT:
                ui.scene(false, 65);
                ui.title("Bạn thấy thế nào?");
                ui.detail("Chọn một cảm giác để xem gợi ý.");
                needs(ui);
                ui.main("Dừng lướt ngay", this::finishSession);
                ui.minor("Quay lại", this::back);
                break;
            case SLIP:
                ui.title("Điều gì đã kích hoạt?");
                ui.detail("Có ít nhất 3 phiên giải trí trong 30 phút. Chọn nếu bạn muốn. ANTI không lưu lý do.");
                ui.option("Lướt rồi bị cuốn theo", () -> tighten(Contract.Trigger.DRIFT));
                ui.option("Có thôi thúc từ trước", () -> tighten(Contract.Trigger.URGE));
                ui.option("Nằm mãi chưa ngủ", () -> tighten(Contract.Trigger.AWAKE));
                ui.option("Muốn giải tỏa", () -> tighten(Contract.Trigger.STRESS));
                ui.option("Thấy cô đơn", () -> tighten(Contract.Trigger.LONELY));
                ui.main("Bỏ qua", () -> { store.closeSlip(); root(); });
                break;
            case TIGHTEN:
                if (trigger == Contract.Trigger.STRESS || trigger == Contract.Trigger.LONELY) {
                    int index = trigger == Contract.Trigger.STRESS ? 2 : 3;
                    ui.detail("Một việc bạn đã chọn");
                    ui.title((scheduled(store.book,now(),ZoneId.systemDefault()) == Phase.DAY
                            ? store.book.actions : store.book.nightActions)[index]);
                    ui.main("Xong", () -> { store.closeSlip(); root(); });
                    ui.minor("Chọn lại", () -> render(Page.SLIP));
                    break;
                }
                Contract.Change idea = Contract.suggest(store.book, trigger);
                ui.scene(true, 40);
                if (idea == null) {
                    ui.title("Thử một việc khác");
                    ui.detail("Thử đổi một việc thay thế trong Cài đặt cho dễ làm hơn.");
                    ui.main("Xong", () -> { store.closeSlip(); root(); });
                    break;
                }
                ui.detail("Thử siết một luật");
                ui.title(Contract.label(idea));
                ui.detail("Có hiệu lực ngay. Nếu muốn nới lại, thay đổi sẽ chờ 24 giờ.");
                ui.main("Áp dụng", () -> {
                    store.change(idea.rule, idea.app, idea.value);
                    store.closeSlip();
                    root();
                });
                ui.minor("Giữ như cũ", () -> { store.closeSlip(); root(); });
                break;
            case EXIT:
                ui.scene(true, 70);
                ui.detail("Một việc nhỏ ngay bây giờ");
                boolean evening = scheduled(store.book, now(), ZoneId.systemDefault()) != Phase.DAY;
                ui.title((evening ? store.book.nightActions : store.book.actions)[need]);
                ui.detail(stopSummary());
                ui.main("Đặt máy xuống", this::finishSession);
                ui.minor("Chọn lại", () -> render(atDoor ? Page.GATE : Page.REFLECT));
                break;
            case WORK:
                if (urgentChoice) {
                    urgentWork(ui);
                    break;
                }
                ui.title(manual ? "Bạn mở trình duyệt để làm gì?" : "Bạn mở để làm gì?");
                ui.collapseLastWhileTyping();
                field = ui.input("Nhập mục đích", "", false);
                field.setSaveEnabled(false);
                if (UsageMonitor.connected) addRecall(ui, "Nhắc lại mục đích khi hết giờ");
                ui.section("Chọn thời gian");
                ui.collapseLastWhileTyping();
                durations(ui, true);
                workHint = ui.text("Mục đích chỉ dùng cho lượt này.", 15, Screen.MUTED, false);
                workHint.setGravity(android.view.Gravity.CENTER);
                workHint.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
                ui.add(ui.body, workHint, 0);
                if (!UsageMonitor.connected) ui.detail("Đang dùng thủ công. ANTI sẽ không gửi nhắc hết giờ.");
                ui.main("Thôi, không mở nữa", () -> home(true));
                field.requestFocus();
                EditText work = field;
                work.post(() -> context.getSystemService(InputMethodManager.class)
                        .showSoftInput(work, InputMethodManager.SHOW_IMPLICIT));
                break;
            case ONCE:
                ui.scene(false);
                ui.title("Giải trí bao lâu?");
                Entry last = store.book.lastReply(app);
                if (last != null) ui.detail("Hôm " + date(last.answered) + " bạn chọn “" + last.reply.label + "”.");
                ui.detail("Các ứng dụng giải trí dùng chung một đồng hồ. Đổi ứng dụng không cộng thêm giờ.");
                if (!UsageMonitor.connected) ui.detail("Đang dùng thủ công. ANTI sẽ không gửi nhắc hết giờ.");
                if (store.playLeft() > 0) {
                    joining = true;
                    playButton = ui.button("", false, () -> enter(false, 5, false));
                    ui.add(ui.body, playButton, 12);
                } else durations(ui, false);
                ui.main("Thôi, không mở nữa", () -> home(true));
                ui.minor("Quay lại", this::root);
                break;
            case REVIEW:
                ui.detail("Lần mở " + question.app.title + " hôm " + date(question.time));
                ui.title("Có đáng không?");
                field = ui.input("Ghi một dòng nếu muốn", "", false);
                for (Reply reply : new Reply[]{Reply.WORTH, Reply.NOT_WORTH, Reply.UNSURE})
                    ui.option(reply.label, () -> answer(reply));
                ui.main("Bỏ qua", () -> answer(Reply.SKIP));
                break;
            case EXPIRED:
                ui.scene(true, 60);
                boolean working = store.work(app);
                if (purpose != null) ui.detail("“" + purpose + "”");
                boolean extend = store.canExtend(app);
                ui.title(working ? "Việc của bạn xong chưa?" : "Đã hết giờ giải trí");
                if (store.urgent(app)) {
                    ui.detail(extend ? "Bạn có thể gia hạn một lần." : "Đã hết 5 phút gia hạn.");
                } else if (!extend) ui.detail("Đến lúc đặt máy xuống.");
                ui.main(working ? "Xong rồi, thoát" : "Dừng lướt ngay", () -> {
                    if (working) home(false);
                    else finishSession();
                });
                if (!working) ui.detail(stopSummary());
                if (extend) ui.minor("Tôi cần thêm 5 phút", () -> enter(working, 5, true));
                break;
        }
        refresh();
    }

    private void addRecall(Screen ui, String label) {
        recall = new CheckBox(context);
        recall.setText(label);
        recall.setTextColor(Screen.WHITE);
        recall.setButtonTintList(android.content.res.ColorStateList.valueOf(Screen.PEACH));
        recall.setTextSize(15);
        recall.setMinHeight(ui.dp(48));
        recall.setSaveEnabled(false);
        ui.add(ui.body, recall, 2);
    }

    private void workOption(Screen ui) {
        boolean urgent = Rules.urgentWork(phase, workCount(store.book, now()));
        ui.option(urgent ? "Tôi có việc gấp" : "Tôi có việc cần", () -> render(Page.WORK));
    }

    private void urgentWork(Screen ui) {
        ui.accent(manual ? "Việc gấp · Trình duyệt" : "Việc gấp");
        ui.title("Bạn cần bao lâu?");
        int prior = workCount(store.book, now());
        if (repeatedWork(phase, prior)) {
            String last = store.recentUrgent(app);
            ui.detail(last == null ? "Bạn đã vào làm việc " + prior + " lần trong 10 phút. Vẫn là việc lúc nãy?"
                    : "Bạn vẫn đang làm việc này?\n“" + last + "”");
        }
        if (UsageMonitor.connected) {
            addRecall(ui, "Nhắc mục đích khi hết giờ và khi mở lại trong 10 phút");
            field = ui.input("Bạn cần làm gì?", "", false);
            field.setSaveEnabled(false);
            field.setVisibility(android.view.View.GONE);
            recall.setOnCheckedChangeListener((box, checked) -> {
                field.setVisibility(checked ? android.view.View.VISIBLE : android.view.View.GONE);
                if (checked) {
                    field.requestFocus();
                    EditText input = field;
                    input.post(() -> context.getSystemService(InputMethodManager.class)
                            .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT));
                } else {
                    field.setText("");
                    field.setError(null);
                    context.getSystemService(InputMethodManager.class)
                            .hideSoftInputFromWindow(field.getWindowToken(), 0);
                }
            });
        }
        durations(ui, true);
        ui.detail(UsageMonitor.connected ? "Hết giờ, bạn được gia hạn 5 phút một lần."
                : "Đang dùng thủ công. ANTI sẽ không gửi nhắc hết giờ.");
        ui.main("Thôi, không mở nữa", () -> home(true));
    }

    private void label(Screen ui) {
        if (phase == Phase.REST) countdown = ui.accent("");
        else if (phase == Phase.TONIGHT) ui.accent("Chỉ việc gấp  ·  đến " + clock(store.book.wake));
        else if (phase.night()) ui.accent("Giờ nghỉ  ·  đến " + clock(store.book.wake));
        else if (phase == Phase.WIND_DOWN) ui.accent("Sắp đến giờ ngủ  ·  " + clock(store.book.bed));
        else if (store.book.guard) ui.accent("Giờ ngủ  ·  " + clock(store.book.bed));
    }

    private void needs(Screen ui) {
        for (int i = 0; i < 4; i += 2) {
            LinearLayout row = ui.row();
            for (int choice = i; choice < i + 2; choice++) {
                final int index = choice;
                ui.need(index, row, () -> suggest(index));
            }
            ui.add(ui.body, row, 9);
        }
    }

    private String stopSummary() {
        int m = store.book.restMinutes;
        if (m == 0) return "Thoát về màn hình chính, không đặt giờ nghỉ.";
        return "Thoát về màn hình chính và nghỉ " + m + " phút.";
    }

    private void scope(Screen ui, boolean resting) {
        String reminder;
        if (!UsageMonitor.connected) reminder = "Đang dùng thủ công. Các ứng dụng mở trực tiếp sẽ không được nhắc.";
        else if (resting) reminder = store.book.restScope()
                + (UsageMonitor.automatic(context) ? "" : " Chỉ gửi thông báo.");
        else return;
        TextView label = ui.text(reminder, 15, Screen.MUTED, false);
        label.setGravity(android.view.Gravity.CENTER);
        ui.add(ui.body, label, 4);
    }

    private void quiet(Screen ui) {
        boolean rest = phase == Phase.REST;
        ui.scene(true, 65);
        label(ui);
        ui.title(rest ? "Đang nghỉ" : "Đến giờ nghỉ rồi");
        if (rest) scope(ui, true);
        else if (!UsageMonitor.connected) scope(ui, false);
        else if (repeatedNight) ui.detail("Thử cắm sạc ở chỗ bạn phải đứng dậy mới với tới.");
        else ui.detail("Những việc còn lại có thể để ngày mai.");
        if (rest) ui.link("Kết thúc nghỉ sớm", () -> render(Page.CANCEL));
        ui.main(rest ? "Tiếp tục nghỉ" : "Đặt máy xuống",
                rest ? () -> home(atDoor) : () -> stopAll(0));
        ui.minor("Tôi có việc gấp", () -> render(Page.WORK));
    }

    private void start(Screen ui) {
        question = null;
        if (phase.night() || phase == Phase.REST) {
            quiet(ui);
            return;
        }
        ui.scene(true, 42);
        label(ui);
        ui.title("Bạn cần gì lúc này?");
        ui.detail(stopSummary());
        scope(ui, store.book.restMinutes > 0);
        ui.main("Dừng lướt ngay", this::finishSession);
        boolean compact = context.getResources().getConfiguration().screenHeightDp < 480;
        ui.add(compact ? ui.body : ui.footer, ui.button("Tôi cần hỗ trợ", false, () -> render(Page.SUPPORT)), 9);
        Button browser = ui.button("Mở trình duyệt  ›", false, () -> begin(false));
        browser.setBackground(ui.pill(Screen.INK, 0));
        browser.setTextColor(Screen.MUTED);
        browser.setTextSize(15);
        browser.setMinHeight(ui.dp(48));
        ui.add(compact ? ui.body : ui.footer, browser, 1);
    }

    private void door(Screen ui) {
        if (phase == Phase.REST || phase.night()) {
            quiet(ui);
            return;
        }
        int recent = recent(store.book, now());
        boolean evening = phase == Phase.WIND_DOWN;
        if (store.book.level > 0 && !more) {
            // Steady lately, so the door asks less. Every way in and out is still here.
            boolean quiet = store.book.level == Fade.MAX;
            ui.scene(true, evening ? 40 : 0);
            if (evening) label(ui);
            ui.title(quiet ? "Bạn có cần mở lúc này?" : "Bạn đang cần gì?");
            workOption(ui);
            ui.link("Lựa chọn khác", () -> { more = true; render(Page.GATE); });
            ui.main("Thôi, không mở nữa", () -> home(true));
            if (!quiet) entertainment(ui);
            return;
        }
        ui.scene(false, evening || recent > 0 ? 105 : 60);
        if (evening) label(ui);
        else if (recent > 0) ui.accent(recent == 1 ? "Lần thứ hai trong 10 phút" : "Nhiều lần mở trong 10 phút");
        ui.title("Bạn đang cần gì?");
        needs(ui);
        workOption(ui);
        ui.link("Tôi cần hỗ trợ", () -> render(Page.SUPPORT));
        ui.main("Thôi, không mở nữa", () -> home(true));
        entertainment(ui);
    }

    private void entertainment(Screen ui) {
        playButton = ui.button("", false, () -> render(Page.ONCE));
        ui.add(ui.footer, playButton, 9);
    }

    private void tighten(Contract.Trigger choice) {
        trigger = choice;
        render(Page.TIGHTEN);
    }

    private void suggest(int index) {
        need = index;
        render(Page.EXIT);
    }

    private String date(long time) {
        return local(time, ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM"));
    }

    private void durations(Screen ui, boolean work) {
        LinearLayout row = ui.row();
        for (int minutes : work ? Ticket.WORK : Ticket.ONCE) {
            if (!allowed(phase, work, minutes, false, urgentChoice)) continue;
            Button b = ui.button(minutes + " phút", false,
                    () -> enter(work, minutes, false));
            if (work) b.setTextSize(ui.small ? 14 : 15);
            ui.half(row, b);
        }
        ui.add(ui.body, row, 12);
        row.setPadding(0, 0, 0, ui.dp(12));
        if (phase == Phase.WIND_DOWN && !urgentChoice) ui.detail("Kết thúc chậm nhất lúc " + clock(store.book.bed) + ".");
    }

    private void answer(Reply answer) {
        question.reply = answer;
        question.note = answer == Reply.SKIP ? "" : field.getText().toString()
                .replace('\n', ' ').replace('\r', ' ').trim();
        question.answered = now();
        store.save();
        question = null;
        root();
    }

    private void enter(boolean work, int minutes, boolean extra) {
        if (done) return;
        boolean urgent = extra ? store.urgent(app) : urgentChoice;
        if (phase != store.phase() || !allowed(phase, work, minutes, extra, urgent)
                || (work && !extra && urgent != Rules.urgentWork(phase, workCount(store.book, now())))
                || (extra && !store.canExtend(app)) || (joining && store.playLeft() == 0)
                || (!work && !extra && waitLeft() > 0)) {
            root();
            return;
        }
        boolean wantsReminder = recall != null && recall.isChecked();
        if (work && !extra && (!urgentChoice || wantsReminder)
                && !Ticket.hasPurpose(field.getText().toString())) {
            if (urgentChoice) {
                field.setError("Nhập ít nhất 2 chữ cái hoặc chữ số.");
                field.requestFocus();
                return;
            }
            workHint.setTextColor(Screen.PEACH);
            workHint.setText("Nhập ít nhất 2 chữ cái hoặc chữ số.");
            TextView hint = workHint;
            hint.post(() -> hint.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, hint.getWidth(), hint.getHeight())));
            field.requestFocus();
            return;
        }
        if (manual) {
            try {
                context.startActivity(Browsers.launch(context.getPackageManager()));
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(context, "Chưa tìm thấy trình duyệt khả dụng.", Toast.LENGTH_LONG).show();
                return;
            }
        }
        String note = null;
        if (work && extra) note = purpose;
        else if (work && wantsReminder) note = field.getText().toString();
        if (!store.enter(app, work, minutes, extra, note, urgentChoice)) {
            root();
            return;
        }
        done = true;
        stop();
        close.run();
    }

    private void finishSession() { stopAll(store.book.restMinutes); }

    private void stopAll(int minutes) {
        if (done) return;
        done = true;
        stop();
        if (atDoor && page != Page.EXPIRED && !phase.night()) store.book.add(app, Kind.TURN, now());
        store.stopAll(atDoor ? app : null, page == Page.EXIT ? need : -1, minutes);
        goHome.run();
    }

    private void home(boolean turn) {
        if (done) return;
        done = true;
        stop();
        if (atDoor) store.revoke(app);
        if (turn && atDoor && phase != Phase.REST && !phase.night()) {
            store.book.add(app, Kind.TURN, now());
            store.stopped(app, -1);
        }
        goHome.run();
    }

    void back() {
        switch (page) {
            case START: case SETUP: close.run(); break;
            case GATE: case REMEMBER: home(true); break;
            case EXPIRED: home(false); break;
            case CONTINUE: case SWITCH: stopAll(0); break;
            case SUPPORT: root(); break;
            case URGE: case REFLECT: render(Page.SUPPORT); break;
            case TIGHTEN: render(Page.SLIP); break;
            case RESCUE: render(UsageMonitor.connected || store.manualMode() ? Page.START : Page.SETUP); break;
            default: root();
        }
    }
}
