# ANTI 2.6.2 cho Android

**Cài lần đầu hoặc bị xám công tắc quyền?** Xem [hướng dẫn cài đặt từng bước](../HUONG-DAN-CAI-DAT.md).

## Cài cập nhật

1. Dùng Android 8 trở lên. Xuất bản sao lưu từ ANTI đang dùng, rồi tải [ANTI-2.6.2.apk](https://github.com/Dinchuz/ANTI-/releases/download/android-v2.6.2/ANTI-2.6.2.apk) về điện thoại. Giữ nguyên ANTI cũ. Mở tệp và chọn **Cập nhật**. Nếu Android báo xung đột chữ ký, dừng ở đó để giữ dữ liệu. [Cài ứng dụng từ tệp APK](https://support.google.com/android/answer/9457058?hl=vi).
2. Nếu Trợ năng của bản cũ còn bật, tắt riêng ANTI trước khi thử Techcombank. Bản 2.6.2 không cung cấp dịch vụ Trợ năng, không cần MacroDroid. **Tự hiện** cần quyền hiển thị trên ứng dụng khác. Một số app ngân hàng có thể hạn chế quyền này. Nếu có cảnh báo, dừng đăng nhập và làm theo [hướng dẫn của Techcombank](https://techcombank.com/thong-tin/thong-bao/thong-bao-nang-cap-bao-mat-tren-thiet-bi-android). Chưa kiểm thử với ngân hàng trên điện thoại thật.
3. Vào **Cài đặt → Giờ ngủ**. Kiểm tra giờ đi ngủ và thức dậy. Bản mới giữ lịch cũ, máy cài mới dùng 23 giờ đến 6 giờ. Đổi lịch hay chế độ sẽ hủy các hẹn giờ của ANTI.
4. Trong **Trình duyệt**, chọn **Tối và khi nghỉ** nếu cần nhắc lúc lên giường. **Thủ công** chỉ hỏi khi mở qua ANTI. **Chỉ khi nghỉ** chỉ gửi nhắc khi đang nghỉ. **Cả ngày** nhắc cả ban ngày. Đổi mức nhắc sẽ kết thúc hẹn giờ trình duyệt.
5. Chọn **Cài đặt → Ứng dụng → ＋ Thêm ứng dụng**. Tìm tên ứng dụng, chọn mức nhắc và bấm **Áp dụng ngay**. Cài mới vẫn có sẵn TikTok, Facebook, Instagram, X và Threads. Bản cập nhật giữ các lựa chọn cũ và các thay đổi đang chờ.

## Tự hiện khi mở biểu tượng gốc

1. Sau khi cập nhật, mở lại ANTI. Nếu tính năng đã dừng, chọn **Thiết lập tự hiện → Bật tự hiện**. Bạn cũng có thể vào **Cài đặt → Kiểm tra**. Cấp quyền truy cập dữ liệu sử dụng và thông báo nếu chưa có.
2. Bấm **Mở quyền hiển thị**, chọn ANTI trong danh sách Android rồi bật **Hiển thị trên ứng dụng khác**. Quay lại ANTI, bấm **Bật tự hiện**. Tính năng mặc định tắt, kể cả khi nâng cấp từ bản chỉ gửi thông báo.
3. Mở một ứng dụng đã chọn khi không còn hẹn giờ. ANTI thử mở màn hình hỏi mục đích sau khi nhận diện lần mở. Nội dung ứng dụng có thể hiện trước trong chốc lát. Bấm **Thôi, không mở nữa** để về màn hình chính. Nếu chọn hẹn giờ và vẫn ở ứng dụng lúc hết hạn, ANTI sẽ hỏi lại.
4. Tại **Cài đặt → Kiểm tra** bạn có thể chuyển sang chỉ gửi thông báo hoặc tắt nhắc tự động ngay. Cả hai lựa chọn vẫn giữ quyền Android. Muốn thu hồi, vào **Quản lý quyền trên điện thoại → Hiển thị trên ứng dụng khác → ANTI** và tắt.

## Ẩn thẻ “Đang bật nhắc tự động”

1. Mở **Cài đặt → Kiểm tra → Ẩn thông báo trạng thái**. Nếu vừa cập nhật, mở **Thiết lập tự hiện** và chọn **Bật tự hiện** nếu cần.
2. Trên màn hình Android, tắt riêng **Trạng thái ANTI**. Giữ bật thông báo chung của ANTI và **Nhắc khi mở và hết giờ**. Nếu máy mở danh sách kênh, chọn đúng **Trạng thái ANTI**.
3. Quay lại ANTI. Khi thấy **Đã bật tự hiện** và **Hiện lại thông báo trạng thái**, thử mở ứng dụng đã chọn khi không còn hẹn giờ. Bạn có thể bật lại thẻ ở cùng chỗ.

Android quản lý [cài đặt từng kênh](https://developer.android.com/develop/ui/compose/notifications/channels). ANTI vẫn khai báo thông báo dịch vụ tiền cảnh với hệ thống. Máy có thể hiển thị ANTI trong danh sách ứng dụng đang hoạt động. Bạn luôn có thể dừng ở **Cài đặt → Kiểm tra → Tắt nhắc tự động**.

## Cách dùng khác

- **Hỏi trước khi vào**. Chọn **Cài đặt → Ứng dụng → tên ứng dụng → Ghim lối tắt lên màn hình chính** hoặc vào **Trình duyệt** để ghim trình duyệt. Dùng lối tắt có chữ ANTI ở vị trí bạn quen bấm. Khi mở bằng lối tắt, bạn đi qua màn hình chọn mục đích trước. Cách này dùng được khi chưa cấp quyền nào. Nếu trình khởi chạy không hỗ trợ ghim, dùng **Mở qua ANTI ngay**.
- **Chỉ dùng thông báo**. Khả năng này giống bản 2.5. Cấp quyền truy cập dữ liệu sử dụng và thông báo. Mỗi khi ANTI nhắc, chạm thông báo để mở màn hình quyết định hoặc chạm **Dừng lướt**.
- **Tắt nhắc tự động** ngay tại thông báo trạng thái hoặc ở **Kiểm tra**. Khi tắt, ANTI ngừng đọc sự kiện sử dụng và ngừng gửi nhắc. Hẹn giờ vẫn trôi theo thời gian. Chế độ thủ công không nhắc hết giờ.

## Chọn thêm ứng dụng

- **Cả ngày** nhắc khi hết giờ. **Tối và khi nghỉ** chỉ nhắc từ 30 phút trước giờ ngủ đến giờ dậy và trong thời gian nghỉ. **Không nhắc** đưa ứng dụng ra khỏi danh sách sau thời gian chờ.
- Trình duyệt có quy tắc riêng. Ứng dụng không có biểu tượng mở, ứng dụng trong hồ sơ khác, công cụ hệ thống và ứng dụng Android không cho phép truy vấn có thể không hiện. ANTI bỏ qua các công cụ nhận dạng được như trình gọi điện, bàn phím đang bật, trình khởi chạy và Cài đặt.
- Chỉ lưu ứng dụng bạn chọn. Nếu gỡ ứng dụng, luật đã chọn được giữ để dùng khi cài lại cùng mã gói. Với tên giống nhau, kiểm tra mã gói bên dưới. Hai biến thể TikTok hoặc Telegram đã hỗ trợ trước đây vẫn dùng chung quy tắc cho từng nhóm.
- Khi dùng máy có nhiều ứng dụng, nên bắt đầu với những app bạn thường mở ngoài dự định. Không cần chọn tất cả.

## Luật của bạn

- **Siết có hiệu lực ngay. Nới chờ 24 giờ.** Áp dụng khi tắt nhắc một ứng dụng, giảm mức nhắc trình duyệt, tắt Giờ ngủ, thu hẹp khung giờ ngủ hoặc giảm thời gian chờ.
- Thay đổi đang chờ hiện ở đầu **Cài đặt** kèm giờ có hiệu lực. Chạm vào để hủy và giữ luật hiện tại. Với ứng dụng, bạn cũng có thể mở mức nhắc và chọn **Hủy thay đổi đang chờ**.
- Bạn luôn có thể chọn 1, 5 hoặc 10 phút cho việc gấp, kết thúc nghỉ sớm, tắt nhắc và xóa sạch dữ liệu. Xóa sạch đưa luật về mặc định.
- Nhập bản sao lưu khôi phục sổ ngay. Luật trong tệp lỏng hơn luật hiện tại vẫn chờ 24 giờ. Thay đổi đang chờ trong tệp nếu còn phù hợp sẽ tính lại thời gian chờ, giữ hạn cũ khi trùng với thay đổi đang chờ trên máy.
- Mốc 24 giờ tính theo đồng hồ của máy. Chỉnh đồng hồ tới trước sẽ làm luật nới sớm hơn. ANTI không chống lại việc này.

## Khi ANTI hỏi ít dần

- Mỗi tuần, nếu có ít nhất 7 lượt ở cửa, từ 60% là quay đầu mà không mở lại, và không quá một phần tư số lần quay đầu bị mở lại trong 10 phút, cửa bớt đi một nấc câu hỏi. Có hai nấc. **Lựa chọn khác** luôn mở lại cửa đầy đủ.
- Câu **Có đáng không?** cũng thưa hơn, tối đa một câu trong 3 ngày, rồi 7 ngày. Cửa vẫn hiện và không luật nào tự nới.
- Ba phiên giải trí mới trong vòng 30 phút có thể đưa cửa về mức hỏi nhiều hơn một nấc và hiện gợi ý ở **Nhìn lại 7 ngày**. Vé làm việc và gia hạn không kích hoạt gợi ý này. Bạn có thể bỏ qua. Câu trả lời về lý do không ghi vào sổ.

## Cài đặt ở góc trên bên phải

- Chạm **Kiểm tra** ở dòng đầu để đổi chế độ, xem kết quả lần gần nhất và cách thử trên Xiaomi.
- **Bảo vệ** gồm Ứng dụng, Trình duyệt, Giờ ngủ và Mở liên tục.
- **Khi muốn dừng** gồm Khi dừng lướt và Việc thay thế.
- **Cá nhân** gồm Nhìn lại 7 ngày và Dữ liệu trên máy. Sao lưu, nhập và xóa dữ liệu ở mục cuối. Nhập và xóa cần xác nhận.

## Dùng hằng ngày

- **Khi lướt theo phản xạ**, chọn **Thôi, không mở nữa** để về màn hình chính. Mệt, Chán, Căng thẳng và Cô đơn đều dẫn đến một việc nhỏ. Sửa từng việc trong **Cài đặt → Việc thay thế**. Có thể chọn việc khác nhau cho ban ngày và buổi tối.
- **Dừng lướt ngay** xóa thời gian còn lại của mọi lượt dùng và đưa bạn về màn hình chính. Trong **Cài đặt → Khi dừng lướt** chọn **Chỉ thoát** hoặc nghỉ 5, 10, 15 phút. Mặc định trên máy mới là 5 phút. Thay đổi này có hiệu lực cho lần dừng tiếp theo. Khi nghỉ bạn vẫn có thể vào làm việc gấp hoặc kết thúc nghỉ sớm.
- Thêm **Dừng lướt** vào bảng điều khiển Android để dừng bằng một chạm. Bấm lại trong khi đang nghỉ giữ nguyên giờ kết thúc. Nhấn giữ biểu tượng ANTI → **Dừng lướt** mở màn hình xác nhận.
- **Tôi cần hỗ trợ** có hai hướng. Khi bị cuốn theo, chọn cảm giác để xem một việc thay thế. Khi có thôi thúc, bạn có thể đổi chỗ và chọn nghỉ 10 phút, hoặc 15 phút nếu đã đặt 15. Bạn có thể quay lại mà không chọn nghỉ. ANTI không ghi lý do.
- **Đến giờ nghỉ rồi** có hai nút chính. **Đặt máy xuống** kết thúc các lượt. **Tôi có việc gấp** dẫn tới hẹn giờ cho ứng dụng đang mở, hoặc trình duyệt nếu xuất phát từ ANTI.
- **Việc gấp** khi đang nghỉ, trong giờ ngủ hoặc khi vào làm việc nhiều lần liên tiếp cho phép chọn **1, 5 hoặc 10 phút** ngay, không bắt buộc nhập lý do. Khi bật nhắc và vẫn ở ứng dụng lúc hết giờ, bạn có thể chọn **Xong rồi, thoát** hoặc **Tôi cần thêm 5 phút** một lần. Thời gian nghỉ vẫn chạy. Gia hạn chỉ áp dụng cho lượt việc gấp đó, kể cả khi thời gian nghỉ đã hết.
- Nếu bạn chọn làm việc nhiều lần trong 10 phút, ANTI nhắc bạn kiểm tra lại mục đích. Khi bật nhắc mục đích cho việc gấp, nội dung chỉ ở bộ nhớ tạm, hiện khi hết giờ và khi chọn lại việc gấp trên cùng ứng dụng trong vòng 10 phút từ lúc bắt đầu. Lượt làm việc mới thay lời nhắc cũ. Thông báo không chứa mục đích. Nếu tắt nhắc, bạn vẫn có thể chọn thời gian nhưng ANTI không tự hỏi khi hết giờ.
- **Khi vừa quyết định dừng** rồi lại mở app có áp dụng cửa trong 3 phút, ANTI có thể thay cửa thường bằng một lời nhắc duy nhất. Nếu đã chọn việc thay thế, ANTI nhắc lại việc đó. Giờ ngủ, thời gian nghỉ và vé làm việc đang chạy được ưu tiên. Việc chuyển app không làm tăng giờ giải trí.
- **Tôi có việc cần** dành cho công việc thông thường. Hãy nhập mục đích có ít nhất 2 chữ cái hoặc chữ số và chọn thời gian. Bật **Nhắc lại mục đích khi hết giờ** cho từng lượt nếu muốn. Khi còn ở ứng dụng lúc hết giờ, xem lại việc đã nhập trên màn hình ANTI. Nếu chỉ nhận thông báo, chạm vào trong vòng 1 phút. Tùy chọn này tắt sẵn, chỉ có khi đang bật nhắc và ngoài giờ ngủ, ngoài lúc nghỉ. Nội dung chỉ nằm trong bộ nhớ tạm, không vào sổ, tệp hay thông báo. Nếu tiến trình bị dừng, lời nhắc sẽ mất. Ban ngày có các mức 1, 5, 10 và 15 phút. Mỗi ứng dụng có vé làm việc riêng. Trong 10 phút, từ lượt thứ 3 ban ngày hoặc thứ 2 khi chuẩn bị ngủ, ANTI chuyển sang hỏi bạn có việc gấp không. Cách đếm này gộp các ứng dụng. Gia hạn không tính là một lượt làm việc mới.
- **Khi chọn giải trí**, vé 5, 10 hoặc 15 phút dùng chung một giờ kết thúc. Khi dùng lối tắt, mở ứng dụng khác vẫn qua ANTI. Nếu chọn giải trí, bạn chỉ được dùng thời gian còn lại. Khi còn thời gian, mở biểu tượng gốc thường không nhận thêm lời nhắc. Đồng hồ tiếp tục chạy khi bạn rời ứng dụng. Đến hạn khi vẫn ở ứng dụng, bạn có thể gia hạn một lần 5 phút vào ban ngày. Bạn luôn có thể chủ động mở một phiên mới.
- **Khi mở liên tục**, sau hai quyết định vào hoặc quay ra trong 10 phút, nút giải trí ở lần hỏi tiếp theo sẽ chờ 10 giây. Chỉnh xuống 5 giây hoặc tắt trong **Cài đặt → Mở liên tục**. Khi bật chờ, đổi ứng dụng 3 lần trong 3 phút và vẫn còn vé giải trí có thể hiện lời nhắc dừng. Tiếp tục sẽ giữ nguyên giờ kết thúc. Việc cần, nghỉ và quay ra dùng được ngay.
- **Trong 30 phút trước giờ ngủ**, lượt giải trí và việc thông thường tối đa 5 phút, không gia hạn nếu nhắc nghỉ đang bật. Các lượt này kết thúc chậm nhất lúc đến giờ ngủ. Việc gấp vẫn được dùng đủ thời gian đã chọn. Trong khung giờ ngủ, chỉ có lối vào cho việc gấp. Các ứng dụng không chọn vẫn hoạt động bình thường.
- **Chỉ việc gấp tối nay** nằm trong Giờ ngủ, mặc định tắt. Khi bật, từ 30 phút trước giờ ngủ đến giờ dậy chỉ có lối vào cho việc gấp. Đã bật thì giữ đến giờ dậy, rồi lịch thường tự áp dụng trở lại. Tùy chọn này không đổi chế độ trình duyệt.

## Hiểu kết quả

- Trong **Cài đặt → Nhìn lại 7 ngày**, tỷ lệ **Tự dừng** tính 10 phút từ lúc quay đầu hoặc thoát mà không bật nghỉ. Tỷ lệ **Sau khi nghỉ** tính 10 phút từ khi hết nghỉ hoặc bạn kết thúc sớm. Ví dụ bấm dừng lúc 21h00, nghỉ 10 phút và mở giải trí lúc 21h11 được tính là quay lại sau nghỉ. Nếu đủ dữ liệu và đến 21h20 vẫn chưa quay lại, đó là một lần dừng thành công sau nghỉ.
- Chỉ nhận hoặc dùng lại thời gian giải trí mới tính là quay lại. Chỉ thấy thông báo không được tính là đã giải trí. Nếu mở trực tiếp mà không có hẹn giờ, lượt dừng thiếu căn cứ để được tính thành công. Dừng nhiều lần trong cùng khoảng không được tính thành nhiều thành công. Một lần nghỉ mới ngắt quan sát đang dở. Khi mất kết nối, khởi động lại, đổi luật liên quan, đến giờ ngủ hoặc thiếu phạm vi theo dõi, lượt không đủ dữ liệu được loại. Bản 2.3 chưa phân biệt hai kiểu dừng nên giữ riêng các lượt cũ.
- Báo cáo chỉ phản ánh những ứng dụng đã chọn và các lượt hẹn giờ, không đo thời gian lướt hay đọc nội dung. **Đúng giờ** và **Ngủ muộn** là tự ghi. Chạm lại để xóa. Số đêm không ghi nhận lượt vào chỉ tính khi nhắc tự động hoạt động trọn đêm. Nếu thấy một lần vào, ANTI ghi có vào. Thiếu dữ liệu còn lại được ghi chưa rõ.
- Mỗi lượt mới giữ thông tin đêm theo lịch đang dùng lúc ghi. Bản cũ không có thông tin này, nên các lượt cũ được phân loại theo lịch trong sổ tại thời điểm chuyển đổi.
- Các câu hỏi tùy chọn về phiên trước và gợi ý nằm ở cuối báo cáo. Mốc 3 phút và 10 phút là các quy tắc thử nghiệm.

## Kiểm tra nhắc nền

1. Vuốt thẻ ANTI khỏi đa nhiệm. Mở trực tiếp một ứng dụng đang ở mức **Cả ngày** và không còn hẹn giờ. Nếu máy cho phép, ANTI sẽ tự hiện. Thử hẹn 1 phút cho việc cần rồi ở lại ứng dụng. Khi còn thời gian, mở lại thường không bị hỏi.
2. Nếu chưa thấy màn hình, vào **Cài đặt → Kiểm tra**. Đối chiếu thời gian lần gần nhất. **Đã tự hiện** nghĩa là màn hình ANTI đã vào trạng thái hoạt động. **Chỉ gửi được thông báo** nghĩa là ANTI không xác nhận được màn hình và đã thử gửi thông báo dự phòng. Nếu thời gian không đổi, kiểm tra dịch vụ, ứng dụng đã chọn, lịch và hẹn giờ.
3. Trên Xiaomi, kiểm tra quyền mở cửa sổ khi chạy nền nếu có, [Tự khởi động trong nền](https://www.mi.com/vn/support/faq/details/KA-510908/) và tùy chọn pin của ANTI. Sau khi cập nhật, khởi động lại máy hoặc khi ứng dụng bị dừng, vào **Kiểm tra** bật lại. Chưa xác minh Dọn tất cả trên Xiaomi thực.
4. Android có thể trì hoãn hoặc chặn màn hình. ANTI có thể bỏ lỡ lần mở rất nhanh hoặc nhận biết sai khi chia đôi màn hình. Nếu muốn hỏi trước khi ứng dụng khởi chạy, dùng lối tắt.

## Dữ liệu và giới hạn

- Khi bạn bật nhắc, ANTI chạy dịch vụ tiền cảnh có thông báo trạng thái, có thể tốn thêm pin. ANTI đọc sự kiện chuyển ứng dụng từ [UsageStatsManager](https://developer.android.com/reference/android/app/usage/UsageStatsManager) khi màn hình mở khóa, thường sau khoảng 0,42 giây ở chế độ tự hiện và 1,2 giây ở chế độ thông báo. Trước khi tự hiện, ANTI kiểm tra lại sau ít nhất 0,13 giây. Đây là khoảng giữa các lần kiểm tra, thời gian hiện thực tế tùy máy. Trên Android 15 trở lên, truy vấn dùng [bộ lọc tên gói](https://developer.android.com/reference/android/app/usage/UsageEventsQuery.Builder). Trên Android cũ hơn, kết quả có thể chứa ứng dụng khác và ANTI loại chúng ngay trong bộ nhớ. Không ghi vào sổ lịch sử của các ứng dụng ngoài phạm vi. Mốc chẩn đoán chỉ lưu thời gian và loại kết quả mới nhất.
- Bản này không dùng Internet, không đọc nội dung màn hình và không lưu địa chỉ web. Thông báo không chứa tên ứng dụng hay mục đích làm việc. Quyền hiển thị là quyền nhạy cảm. ANTI dùng ngoại lệ SYSTEM_ALERT_WINDOW để mở màn hình riêng của mình khi bạn bật tính năng. Mã không tạo lớp phủ trên ứng dụng khác và không dùng thông báo toàn màn hình. Xem [giới hạn hoạt động từ nền của Android](https://developer.android.com/guide/components/activities/secure-bal).
- Lời nhắc trình duyệt áp dụng cho cả ứng dụng, kể cả khi bạn chỉ tra cứu bình thường. ANTI không phân loại nội dung, lọc website hay phát hiện hành vi cá nhân. Trình duyệt nhúng trong app, ứng dụng nhân bản, bản Lite và chia đôi màn hình có thể không kích hoạt đúng. Khởi động lại máy sẽ kết thúc vé và lần nghỉ.
- Dữ liệu lưu cục bộ gồm quyết định tại cửa, thời điểm, câu trả lời, ghi chú, cài đặt, luật đang chờ, các đêm ANTI chạy trọn và đêm tự ghi. Lựa chọn Chỉ việc gấp tối nay không đưa vào bản sao lưu. Tệp .anti không mã hóa, hãy giữ ở bộ nhớ riêng. Bản 2.6.2 đọc được các tệp từ 1.0 đến 2.6.2. Định dạng 6 bổ sung cách dừng. Các bản trước 2.4 không đọc được định dạng này. Nhập cần xác nhận, thay sổ và cài đặt, hủy vé và lần nghỉ. Xóa sạch dữ liệu trong app không xóa tệp đã xuất.

## Kiểm tra và đóng gói trên Windows

Mã Java thuần, không dùng thư viện ngoài. Dùng JDK 21, Android SDK Platform 36 và Build Tools 36.0.0. Đặt `JAVA_HOME` và `ANDROID_HOME` trỏ đến JDK và Android SDK rồi chạy hai lệnh sau từ thư mục gốc trong PowerShell.

```powershell
.\android\test.ps1
.\android\build.ps1
```

Tệp xuất ở `android\build\ANTI-2.6.2.apk`. Giữ khóa ký và mật khẩu được Windows DPAPI bảo vệ trong `%LOCALAPPDATA%\ANTI\signing` để ký tiếp các bản cập nhật. Không đưa thư mục này vào mã nguồn hay bản chia sẻ.
