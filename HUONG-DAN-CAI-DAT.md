# Cài ANTI 2.6.2 từng bước

Mất khoảng 5 phút. **Phần lớn thao tác nằm trong Cài đặt của điện thoại, không phải trong ANTI.** Làm xong các quyền, bạn mới quay lại ANTI bấm một nút.

Tên mục dưới đây chụp từ Android 15 tiếng Việt. Mỗi hãng đặt tên hơi khác. Không thấy mục nào thì mở Cài đặt và gõ tên mục vào ô tìm kiếm.

## Bước 1. Cài file APK

1. Tải [ANTI-2.6.2.apk](https://github.com/Dinchuz/ANTI-/releases/download/android-v2.6.2/ANTI-2.6.2.apk) bằng điện thoại, rồi mở file vừa tải.
2. Máy báo không được phép cài từ nguồn này thì bấm **Cài đặt** và gạt **Cho phép từ nguồn này**.
3. Cửa sổ cài hiện ra, bấm **Cài đặt**. Nếu không thấy, quay lại chạm file APK lần nữa.

Đang dùng bản cũ thì chọn **Cập nhật**, đừng gỡ ra, dữ liệu sẽ được giữ.

**Samsung không cho cài?** Vào Cài đặt, tìm **Tự động chặn** (Auto Blocker) và tạm tắt. Cài xong nhớ bật lại.

![Mở file APK và cho phép cài](Huong-dan-cai-dat/1-Cai-APK.png)

## Bước 2. Mở khóa nếu công tắc bị xám

Từ Android 15, máy thường khóa một số quyền của app cài từ file. Công tắc bị xám, ghi **Do chế độ Cài đặt hạn chế kiểm soát**. Bấm trong ANTI bao nhiêu lần cũng không được, phải mở khóa một lần trong Cài đặt:

1. Vào **Cài đặt**, tìm **Truy cập dữ liệu sử dụng**, chọn **ANTI** và chạm vào công tắc đang xám. Máy báo bị từ chối, bấm **OK**. Nên làm bước này trước, vì có máy chỉ hiện mục mở khóa sau khi bạn đã thử.
2. Vào **Cài đặt → Ứng dụng → ANTI**. Cách nhanh hơn là nhấn giữ biểu tượng ANTI rồi chọn **Thông tin ứng dụng**.
3. Bấm **nút ba chấm** ở góc trên bên phải, chọn **Cho phép các chế độ cài đặt bị hạn chế**. Máy có thể hỏi mã PIN hoặc vân tay.

Công tắc không xám thì bỏ qua bước này. Chỉ mở khóa cho ứng dụng bạn tin tưởng.

![Mở khóa công tắc bị xám](Huong-dan-cai-dat/2-Mo-khoa-cong-tac.png)

## Bước 3. Bật 3 quyền trong Cài đặt điện thoại

| Quyền | Vào đâu | Để làm gì |
|---|---|---|
| **Truy cập dữ liệu sử dụng** | Tìm tên này trong Cài đặt → ANTI | Biết bạn vừa mở ứng dụng nào |
| **Hiện trên các ứng dụng khác** | Cài đặt → Ứng dụng → ANTI, kéo xuống cuối | Tự hiện màn hình hỏi |
| **Thông báo** | Cài đặt → Ứng dụng → ANTI → Thông báo | Nhắc dự phòng khi máy chặn tự hiện |

![Bật 3 quyền](Huong-dan-cai-dat/3-Bat-3-quyen.png)

## Bước 4. Riêng Xiaomi, Redmi, POCO

Các máy này hay chặn app chạy nền. Vào **Cài đặt → Ứng dụng → ANTI** và kiểm tra thêm:

- **Quyền khác**: cho phép **Mở cửa sổ mới khi chạy nền** và **Hiển thị cửa sổ bật lên**.
- **Tiết kiệm pin** (hoặc **Nguồn**): chọn **Không hạn chế**.
- **Tự động khởi động nền**: bật cho ANTI. Mục này có thể nằm ở **Cài đặt → Ứng dụng**.

Các mục này tổng hợp từ tài liệu, chưa được thử lại trên máy Xiaomi thật. Tên có thể khác tùy bản HyperOS hoặc MIUI. Nếu máy bạn ghi khác, nhắn mình để sửa hướng dẫn.

## Bước 5. Quay lại ANTI và thử

1. Mở ANTI, chọn **Thiết lập tự hiện → Bật tự hiện**. Nếu không thấy nút này, vào **Cài đặt → Kiểm tra**.
2. Thấy dòng **Đã bật tự hiện** là xong. Máy cài mới có sẵn TikTok, Facebook, Instagram, X và Threads. Thêm hoặc bớt ở **Cài đặt → Ứng dụng** trong ANTI.
3. Về màn hình chính, mở TikTok như bình thường. ANTI sẽ hiện ra hỏi “Bạn đang cần gì?”. TikTok có thể lóe lên một chút trước đó.

![Bật tự hiện và mở thử](Huong-dan-cai-dat/4-Bat-tu-hien.png)

## Ẩn thẻ “Đang bật nhắc tự động”

Vào **Cài đặt → Ứng dụng → ANTI → Thông báo** và tắt riêng **Trạng thái ANTI**. Giữ bật **Tất cả thông báo của ANTI** và **Nhắc khi mở và hết giờ**. ANTI vẫn chạy ngầm.

## Vẫn chưa được?

| Gặp gì | Làm gì |
|---|---|
| Công tắc quyền bị xám | Làm lại bước 2 |
| Không thấy mục mở khóa ở nút ba chấm | Chạm thử vào công tắc xám trước, rồi quay lại |
| Mở TikTok mà ANTI không hiện | Trong ANTI, vào **Cài đặt → Kiểm tra** xem có dòng **Đã bật tự hiện** không. Kiểm tra bạn còn đang hẹn giờ không |
| Kiểm tra ghi **Chỉ gửi được thông báo** | Máy chặn tự hiện. Xem lại quyền **Hiện trên các ứng dụng khác**, máy Xiaomi xem bước 4 |
| Hôm trước chạy, hôm nay không | Sau khi khởi động lại máy hoặc cập nhật ANTI, vào **Kiểm tra** và bật lại |
| Báo xung đột khi cài | Dừng lại, đừng gỡ bản cũ nếu muốn giữ dữ liệu. Xuất bản sao lưu trong ANTI trước |
| App ngân hàng cảnh báo | Tắt quyền **Hiện trên các ứng dụng khác** của ANTI và làm theo hướng dẫn của ngân hàng |

**Không muốn cấp quyền?** Trong ANTI chọn **Dùng thủ công**, vào **Cài đặt → Ứng dụng**, chọn một ứng dụng rồi **Ghim lối tắt lên màn hình chính**. Mở bằng lối tắt có chữ ANTI thì sẽ được hỏi trước. Cách này không nhắc khi hết giờ.

ANTI không dùng Trợ năng, không xin quyền Internet và không đọc nội dung màn hình. Khi báo lỗi, hãy gửi dòng máy, phiên bản Android và bước bị kẹt.
