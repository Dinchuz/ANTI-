package vn.anti.gate;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

// Separate voluntary stops and the time after a break. Sleep is self-reported.
public final class WeekActivity extends Activity {
    private Screen ui;
    private Store store;
    private Gate review;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = Store.get(this);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        show();
    }

    private void back() {
        if (review != null) review.back();
        else finish();
    }

    @Override public void onBackPressed() { back(); }

    private void openReview(boolean slip) {
        review = new Gate(getWindow(), Target.WEB, null, this::show, this::show);
        review.lookBack(slip);
    }

    private void show() {
        review = null;
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        store.settle();
        store.updateFade();
        store.observe(UsageMonitor.connected);
        Ledger book = store.book;
        Ledger.Stats s = book.stats(now, zone, 7);
        ui = Screen.preferences(this, "Nhìn lại 7 ngày", this::finish);

        Stops.Week stops = book.stops.week(now,zone);
        Ledger.Week week = book.week(now,zone);
        int observed = stops.observed();
        number(observed == 0 ? "–" : stops.held + "/" + observed,
                "Tự dừng", "Không vào lại giải trí trong 10 phút sau khi thoát.", PreferenceList.MINT);
        number(stops.afterRest() == 0 ? "–" : stops.afterRestHeld + "/" + stops.afterRest(),
                "Sau khi nghỉ", "Không vào lại giải trí trong 10 phút tính từ lúc hết nghỉ.", PreferenceList.MINT);
        if (stops.afterRest() > 0) line("Quay lại trong 10 phút sau nghỉ  ·  " + stops.afterRestReturned + " lần");
        if (stops.unknown > 0) line(stops.unknown + " lần thiếu dữ liệu, đã loại khỏi tỷ lệ.");
        if (stops.open > 0) line("Đang theo dõi một lần dừng.");
        if (observed + stops.afterRest() == 0 && stops.open == 0) line("Chưa có lượt dừng nào đủ dữ liệu.");
        number(week.reported == 0 ? "–" : week.onTime + "/" + week.reported,
                "đêm tự ghi ngủ đúng giờ", (7 - week.reported) + " đêm chưa ghi.", Screen.PEACH);
        number(s.clear + s.used == 0 ? "–" : String.valueOf(s.clear), "đêm không ghi nhận lượt vào",
                nights(s), PreferenceList.LILAC);

        ui.section("Thử một điều");
        line(idea(book, stops, s, week));

        LocalDate last = book.lastNight(now, zone);
        Boolean onTime = book.checkIns.get(last);
        ui.section("Đêm " + last.format(DateTimeFormatter.ofPattern("dd/MM")) + " bạn ngủ đúng giờ chứ?");
        LinearLayout row = ui.row();
        ui.half(row, choice("Đúng giờ", onTime, true, last));
        ui.half(row, choice("Ngủ muộn", onTime, false, last));
        ui.add(ui.body, row, 10);
        if (onTime != null) line("Chạm lại lựa chọn để xóa.");
        if (Fade.asksAboutSlip(book, now))
            ui.link("Nhìn lại những lần giải trí gần nhau", () -> openReview(true));
        else if (book.question(now,zone) != null)
            ui.link("Nhìn lại một lần giải trí", () -> openReview(false));
        ui.link("Cách tính", () -> new android.app.AlertDialog.Builder(this)
                .setTitle("Cách tính trong 7 ngày")
                .setMessage("Tự dừng gồm những lần quay đầu hoặc thoát mà không bật nghỉ. Khi có nghỉ, 10 phút chỉ bắt đầu lúc hết nghỉ, kể cả khi kết thúc sớm.\n\n"
                        + "Chọn giải trí hoặc dùng lại giờ giải trí còn dư tính là quay lại. Nếu mở trực tiếp mà ANTI không biết bạn làm gì, lần dừng đó được loại khi tính tỷ lệ. Các lần dừng chồng nhau không được cộng thành nhiều lần thành công.\n\n"
                        + "Sau khi tự dừng, bạn quay lại cùng ứng dụng " + stops.same + " lần, sang ứng dụng khác " + stops.other
                        + " lần, không rõ ứng dụng ban đầu " + stops.unspecified + " lần.\n\n"
                        + (stops.legacy > 0 ? stops.legacy + " lần từ bản cũ chưa phân loại, không tính vào hai tỷ lệ.\n\n" : "")
                        + "Chỉ tính những ứng dụng đang áp dụng quy tắc. Một đêm thiếu dữ liệu và không thấy lượt vào được ghi là chưa rõ. ANTI không tự đo giấc ngủ."
                        + (s.total > 0 ? "\n\nLượt chọn Tôi có việc cần  ·  " + s.work + "/" + s.total : ""))
                .setPositiveButton("Đã hiểu",null).show());
    }

    private static String nights(Ledger.Stats s) {
        String unknown = s.unknown == 0 ? "" : s.unknown + " đêm không rõ.";
        if (s.clear + s.used == 0) return unknown.isEmpty() ? "Chưa có đêm nào kết thúc." : unknown;
        return (s.used == 0 ? "" : s.used + " đêm có vào. ") + unknown;
    }

    private static String idea(Ledger book, Stops.Week stops, Ledger.Stats s, Ledger.Week week) {
        if (s.used > 0 || week.reported > week.onTime)
            return "Trước giờ ngủ, đặt máy ở chỗ sạc ngoài tầm tay của giường.";
        if (stops.afterRestReturned > 0) return "Lần tới, thử để máy ở phòng khác trước khi hết nghỉ.";
        if (stops.other > 0) return "Khi vừa dừng rồi định đổi app, thử đặt máy xuống và đứng lên.";
        if (stops.same > 0) return "Nếu định mở lại ngay, bấm Dừng lướt ngay và cất máy ngoài tầm tay.";
        if (week.switches > 0) return "Khi định chuyển ứng dụng, đứng lên và đặt máy xuống trước.";
        if (book.level > 0) return "Bạn thường quay đầu, nên cửa đang hỏi ít hơn. Không cần làm gì thêm.";
        return "Chọn sẵn một việc bạn muốn làm lúc thấy chán trong Việc thay thế.";
    }

    private void number(String value, String caption, String detail, int color) {
        LinearLayout row = ui.row();
        android.widget.TextView big = ui.text(value, ui.small ? 27 : 34, color, true);
        if (value.length() > 5) big.setTextSize(21);
        big.setMinWidth(ui.dp(ui.small ? 78 : 92));
        row.addView(big);
        LinearLayout labels = ui.stack();
        ui.add(labels, ui.text(caption, 17, Screen.WHITE, true), 0);
        if (!detail.isEmpty()) ui.add(labels, ui.text(detail, 15, Screen.MUTED, false), 3);
        row.addView(labels, new LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ui.add(ui.body, row, ui.small ? 13 : 20);
    }

    // Choosing the same answer again removes it.
    private android.widget.Button choice(String label, Boolean answer, boolean value, LocalDate night) {
        boolean chosen = Boolean.valueOf(value).equals(answer);
        android.widget.Button button = ui.button(label, chosen, () -> {
            if (chosen) store.book.checkIns.remove(night);
            else store.book.checkIns.put(night, value);
            store.save();
            show();
        });
        button.setSelected(chosen);
        button.setMinHeight(ui.dp(50));
        button.setTextSize(16);
        return button;
    }

    private void line(String text) {
        ui.add(ui.body, ui.text(text, 16, Screen.MUTED, false), 8);
    }
}
