# ANTI 2.6.2 cho Android

Mở mạng xã hội theo thói quen? ANTI giúp bạn dừng một nhịp để chọn quay ra, làm việc cần làm hoặc hẹn giờ giải trí. Bạn chọn ứng dụng muốn được nhắc và giờ đi ngủ của mình.

**[Tải ANTI-2.6.2.apk](https://github.com/Dinchuz/ANTI-/releases/download/android-v2.6.2/ANTI-2.6.2.apk)** · [Hướng dẫn cài đặt từng bước](HUONG-DAN-CAI-DAT.md)

Dành cho Android 8 trở lên. Bản thử nghiệm tiếng Việt, hoạt động ngoại tuyến, không cần tài khoản.

## Có gì mới trong 2.6.2?

- **Ẩn thông báo trạng thái** trong **Cài đặt → Kiểm tra**. Tắt riêng kênh **Trạng thái ANTI** trên điện thoại. Giữ bật thông báo chung và **Nhắc khi mở và hết giờ** để ANTI tiếp tục chạy nền.
- **Tôi có việc gấp** cho chọn 1, 5 hoặc 10 phút. Nếu chưa xong, bạn có thể thêm 5 phút một lần. Bạn cũng có thể nhờ ANTI nhắc lại mục đích khi mở lại trong 10 phút.
- [Tải ảnh QR để chia sẻ](https://github.com/Dinchuz/ANTI-/releases/download/android-v2.6.2/ANTI-2.6.2-QR-Facebook.png)

## Cài đặt

Phần lớn thao tác nằm trong **Cài đặt của điện thoại**, không phải trong ANTI. Mất khoảng 5 phút.

1. **Cài APK.** Mở file vừa tải. Máy chặn thì bấm **Cài đặt**, bật **Cho phép từ nguồn này** rồi cài. Đã có ANTI thì chọn **Cập nhật** để giữ dữ liệu.
2. **Mở khóa nếu công tắc bị xám.** Thường gặp từ Android 15. Trong Cài đặt điện thoại, tìm **Truy cập dữ liệu sử dụng → ANTI** và chạm thử công tắc. Sau đó vào **Cài đặt → Ứng dụng → ANTI → nút ba chấm → Cho phép các chế độ cài đặt bị hạn chế**.
3. **Bật 3 quyền** cho ANTI trong Cài đặt điện thoại: **Truy cập dữ liệu sử dụng**, **Hiện trên các ứng dụng khác** và **Thông báo**. Máy Xiaomi, Redmi, POCO cần kiểm tra thêm quyền chạy nền.
4. **Quay lại ANTI**, chọn **Thiết lập tự hiện → Bật tự hiện**. Mở thử TikTok, ANTI hiện ra hỏi là được. Sau khi khởi động lại máy, vào **Cài đặt → Kiểm tra** để bật lại.

**[Xem hướng dẫn đầy đủ, có ảnh từng bước và cách xử lý lỗi](HUONG-DAN-CAI-DAT.md)**

![Mở khóa công tắc bị xám](Huong-dan-cai-dat/2-Mo-khoa-cong-tac.png)

Không muốn cấp quyền? Chọn **Dùng thủ công**, vào **Cài đặt → Ứng dụng** trong ANTI, chọn một ứng dụng và ghim lối tắt. Dùng lối tắt có chữ ANTI để được hỏi trước khi mở.

## Quyền riêng tư và giới hạn

ANTI không dùng Trợ năng, không xin quyền Internet và không đọc nội dung màn hình. Tệp sao lưu tự xuất chưa được mã hóa, hãy giữ ở nơi riêng tư.

Tự hiện có thể bị trễ hoặc chỉ gửi được thông báo nếu điện thoại hạn chế chạy nền. Bạn có thể thu hồi quyền hiển thị trong Cài đặt Android. Nếu có cảnh báo từ ứng dụng ngân hàng, hãy làm theo hướng dẫn của ngân hàng.

Khi góp ý, vui lòng cho biết dòng máy, phiên bản Android và bước gặp lỗi. Đừng gửi dữ liệu cá nhân hay tệp sao lưu.

## Mã nguồn Android

Xem [hướng dẫn sử dụng và đóng gói](android/README.md), [mã Java](android/src/vn/anti/gate) và [bộ kiểm thử](android/tests/TicketTest.java).

Bản 2.6.2 dùng JDK 21, Android SDK Platform 36 và Build Tools 36.0.0. Trên Windows, đặt biến môi trường `JAVA_HOME` và `ANDROID_HOME`, sau đó chạy từ thư mục gốc của dự án trong PowerShell.

```powershell
.\android\test.ps1
.\android\build.ps1
```

Khi chạy lần đầu, tập lệnh tạo khóa ký riêng cho tài khoản Windows nếu chưa có. Khóa phát hành không được phân phối cùng mã nguồn. APK tự ký bằng khóa khác không cài đè được bản phát hành.
