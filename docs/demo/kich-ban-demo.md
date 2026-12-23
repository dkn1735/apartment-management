# Kịch bản demo UC01 đến UC06

Một câu chuyện liền mạch quanh căn **A-0201**: ban quản lý chuẩn bị căn hộ và cư dân, kỹ thuật ghi chỉ số, kế toán tính phí, cư dân thanh toán rồi nhận biên nhận. UC06 minh họa bằng căn A-0101. Làm lần lượt từ trên xuống, vì bước sau dùng kết quả của bước trước.

Ký hiệu: **T** là tháng demo, **T-1** là tháng liền trước. Dữ liệu mẫu tự tính theo ngày nạp, ví dụ nạp trong tháng 12/2026 thì kỳ tính phí của kịch bản là 11/2026.

## Chuẩn bị

1. **Dùng bản dev** (mục "Chạy local" của [README](../../README.md)) để xem email trong Mailpit. Trong `backend/.env`:
   - `SPRING_PROFILES_ACTIVE=dev,seed`.
   - Không đặt `MAIL_HOST`. Địa chỉ mẫu có đuôi `@chungcu.test`, gửi qua Gmail sẽ không tới ai.
   - Không đặt `APP_THANH_TOAN_CONG`, `VNPAY_*` và `APP_BIEN_NHAN_KHOA`, để dùng cổng thanh toán giả lập. Để dòng trống cũng gây lỗi: hãy xóa hoặc thêm `#` ở đầu dòng.
2. **Nạp lại dữ liệu sạch** trong đúng tháng demo. Lệnh `down -v` xóa toàn bộ dữ liệu dev đang có:

   ```bash
   docker compose down -v
   docker compose up -d
   ```

   Sau đó chạy lại backend và frontend. Database cũ không nhận đủ chỉ số tháng trước, và mỗi kỳ chỉ phát hành phí được một lần, nên lần diễn nào cũng cần làm bước này.
3. Mở bốn cửa sổ trình duyệt riêng (hoặc bốn profile), vì các tab cùng một cửa sổ dùng chung phiên đăng nhập. Mở thêm Mailpit ở http://localhost:8025.
4. Chuẩn bị sẵn một ảnh JPEG hoặc PNG dưới 20MB cho UC06.

Mật khẩu chung: `ChungCu@2026`.

| Vai diễn         | Đăng nhập  | Tên            | Dùng ở           |
| ---------------- | ---------- | -------------- | ---------------- |
| Ban quản lý      | 0900000002 | Trần Ban Quản Lý | UC01, 02, 03, 06 |
| Kỹ thuật         | 0900000003 | Lê Kỹ Thuật    | UC03             |
| Kế toán          | 0900000004 | Phạm Kế Toán   | UC03, 04, 05     |
| Cư dân A-0201    | 0900000007 | Vũ Cư Dân      | UC02, 05         |
| Cư dân A-0101    | 0900000006 | Đặng Ban Quản Trị | UC06          |

## UC01. Căn hộ và tòa nhà

Vai: **Ban quản lý**.

1. **Tòa nhà** (`/toa-nha`) → **Thêm tòa nhà**: mã `C`, tên `Tòa C`, địa chỉ `Khu đô thị mẫu, Hà Nội`, số tầng `2`. Hệ thống tạo luôn tầng C-01 và C-02.
2. Mở tòa C → **Thêm tầng** → **Thêm tầng 3**. Danh sách có thêm C-03.
3. **Căn hộ** (`/can-ho`) → **Thêm căn hộ**: Tòa C, tầng 1, số căn `1`, diện tích `70`, trạng thái `Trống`. Mã `C-0101` do hệ thống ghép.
4. Mở căn `A-0204`, đang bị tạm dừng tiện ích → **Mở khóa tiện ích**, lý do `Đã nộp đủ phí` → **Mở khóa**.

## UC02. Cư trú và nhân khẩu

1. **Cư dân 0900000007**, trang **Căn hộ của tôi** → **Gửi đề nghị cư trú**: chọn **Người khác**, CCCD `001026000015`, số điện thoại `0900000015`, vai trò `Thành viên gia đình`, tình trạng `Thường trú`, giữ ngày bắt đầu là hôm nay → **Gửi đề nghị**.
2. **Ban quản lý**, trang **Hồ sơ cư trú** → tab **Chờ xác minh**. Có hai đề nghị: một có sẵn của Ngô Khách Thuê (A-0101) và một vừa gửi. Duyệt đề nghị của **Hà Chưa Hồ Sơ** → **Duyệt đề nghị**. Người này thành nhân khẩu của A-0201.
3. **Cư dân 0900000007**, trang **Căn hộ của tôi** → **Gửi đơn đăng ký xe**: loại `Xe đạp`, nhãn hiệu `Xe đạp Asama đỏ` → **Gửi đơn**.
4. **Ban quản lý**, mở `/can-ho/A-0201` → **Đơn và lịch sử** → **Đổi trạng thái thẻ xe** → `Đang hoạt động` → **Lưu trạng thái**.

## UC03. Chỉ số điện nước

1. **Kế toán**, trang **Tổng hợp chỉ số**, kỳ T-1: điện của A-0201 còn **Chờ xác minh**. Mở **Tính phí kỳ** (`/thong-bao-phi/tinh-phi`): 10 căn cần lập phí nhưng chỉ tính được 9, vì A-0201 "Còn chỉ số chờ xác minh". Chưa bấm tính phí.
2. **Kỹ thuật**, trang **Ghi chỉ số** → đồng hồ nước của A-0201 (`DH00000007`, chỉ số gần nhất 69, trung bình 9):
   - Nhập `169` → **Lưu chỉ số**. Hệ thống cảnh báo tăng bất thường, bắt ghi chú và xác nhận đã kiểm tra lại.
   - Sửa thành `80` → **Lưu chỉ số**. Lượng tiêu thụ tháng T là 11 m³.
3. **Ban quản lý**, trang **Xác minh chỉ số** → bản ghi điện kỳ T-1 của A-0201 (`DH00000004`, 640 → 790, đứt niêm phong) → **Duyệt**, **Chấp nhận số đọc**, ghi chú `Đã kiểm tra thực tế, số đọc đúng` → **Xác nhận duyệt**. Lượng điện là 150 kWh.
4. (Tùy chọn) Bản ghi điện sảnh chính (`DH00000005`, 5.000 → 40) → **Quay vòng số**, giá trị `10000`. Lượng dự kiến là 5.040 → ghi chú rồi **Xác nhận duyệt**.

## UC04. Tính phí, thu tiền và đối soát

Vai: **Kế toán**.

1. **Biểu phí** (`/bieu-phi`): xem giá đang áp dụng. Phí quản lý có sẵn giá 9.000 đ/m² áp dụng từ 01/2027.
2. **Tính phí kỳ**, tải lại trang: đủ 10 căn → **Tính phí kỳ** → giữ hạn thanh toán gợi ý → **Xác nhận tính phí**. Có 10 bản nháp, tổng 9.196.200 đ.
3. Mở bản nháp của A-0201 để giải thích cách tính:

   | Khoản                                | Thành tiền      |
   | ------------------------------------ | --------------- |
   | Phí quản lý: 75,5 m² × 8.000         | 604.000 đ       |
   | Phí gửi xe máy: 1 xe                 | 100.000 đ       |
   | Điện 150 kWh: 50 × 1.900 + 50 × 2.000 + 50 × 2.300 | 310.000 đ |
   | Nước 10 m³ × 9.000                   | 90.000 đ        |
   | **Tổng cộng**                        | **1.104.000 đ** |

   Nếu kỳ T-1 từ 01/2027 trở đi, phí quản lý theo giá 9.000 là 679.500 đ, nên A-0201 là 1.179.500 đ và các tổng tiền khác cũng tăng.
4. **Phát hành 10 thông báo** → **Xác nhận phát hành**. Năm căn không có cư dân nhận email sẽ là "Gửi thông báo thất bại"; đây là chủ ý, để thấy danh sách cần báo bằng cách khác. Mailpit nhận 6 thư (A-0201 có hai người nhận).
5. Thu tiền mặt: **Đối soát** → **Lập phiếu thu** → mã căn hộ `A-0101` → **Tải thông tin** → chọn kỳ T-1 (2.295.000 đ) → **Lưu phiếu thu**.
6. Quay lại **Đối soát** → **Chạy đối soát**. Danh sách có đủ ba kết quả:
   - **Khớp**: phiếu vừa lập, và khoản 604.000 đ kỳ 03/2026 của A-0201.
   - **Chênh lệch**: hai khoản 100.000 đ và 204.000 đ kỳ 04/2026 của A-0101. Bấm **Xác nhận** sẽ thấy bắt buộc giải trình.
   - **Không tìm thấy hóa đơn**: khoản 250.000 đ.
7. Ở dòng phiếu vừa lập → **Xác nhận** → **Xác nhận gạch nợ**.

## UC05. Thanh toán trực tuyến

1. **Cư dân 0900000007**, trang **Phí của tôi**: nợ 1.708.000 đ, gồm kỳ 03/2026 đang chờ xác minh và kỳ T-1. Bấm **Thanh toán** ở kỳ T-1.
2. Trang **Cổng thanh toán giả lập** (không trừ tiền thật) → **Thanh toán thành công**. Kết quả: "Đã nhận tiền, đang chờ kế toán xác minh". Yêu cầu hết hạn sau 15 phút.
3. **Kế toán**, trang **Đối soát** → **Chạy đối soát** → dòng 1.104.000 đ của A-0201 là **Khớp** → **Xác nhận** → **Xác nhận gạch nợ**.
4. **Cư dân** tải lại trang kết quả: "Thanh toán đã được xác nhận" → **Xem biên nhận**. Biên nhận ghi dư nợ còn lại 0 đ và xác thực điện tử **Hợp lệ**. Mailpit cũng có thư biên nhận.

## UC06. Yêu cầu hỗ trợ

1. **Cư dân 0900000006**, trang **Yêu cầu hỗ trợ**. Có sẵn bốn phiếu:

   | Phiếu      | Tiêu đề                         | Trạng thái            |
   | ---------- | ------------------------------- | --------------------- |
   | TK00000001 | Đèn hành lang tầng 1 không sáng | Đã hoàn thành         |
   | TK00000002 | Vòi nước bếp bị rò rỉ           | Đang xử lý            |
   | TK00000003 | Chuông cửa không kêu            | Tạm hoãn / Chờ vật tư |
   | TK00000004 | Nhờ sơn lại phòng khách         | Từ chối tiếp nhận     |

   Mở `TK00000001` để xem tiến độ đủ bốn bước và kết quả đúng hạn SLA.
2. **Gửi phiếu mới**: phân loại `Kỹ thuật`, tiêu đề `Trần nhà vệ sinh bị thấm nước`, mô tả `Vết thấm lan rộng sau trận mưa tối qua, có nước nhỏ giọt.`, vị trí `Nhà vệ sinh`, đính kèm ảnh đã chuẩn bị → **Gửi phiếu**. Phiếu `TK00000005` ở trạng thái **Chờ tiếp nhận**.
3. Mailpit: thư "Phiếu hỗ trợ mới TK00000005" gửi tới `bql@chungcu.test`. Mở link trong thư ở cửa sổ của **Ban quản lý** để xem phiếu và ảnh.

Kịch bản dừng ở đây: màn hình điều phối và xử lý phiếu (UC07) chưa có, nên phiếu mới chưa chuyển trạng thái được trên giao diện.

## Khi gặp trục trặc

| Hiện tượng                                 | Cách xử lý                                                                       |
| ------------------------------------------ | -------------------------------------------------------------------------------- |
| Kỳ T-1 không có chỉ số, hoặc số tiền khác  | Dữ liệu nạp từ tháng khác hoặc từ bản seed cũ: làm lại bước 2 phần Chuẩn bị       |
| A-0201 bị bỏ qua khi tính phí              | Chưa duyệt bản ghi điện kỳ T-1 ở UC03 bước 3                                     |
| Mailpit không có thư                       | Bỏ `MAIL_HOST` trong `backend/.env` rồi chạy lại backend                         |
| Backend dừng, báo thiếu `VNPAY_TMN_CODE`    | Bỏ `APP_THANH_TOAN_CONG=vnpay` và các dòng `VNPAY_*`, `APP_BIEN_NHAN_KHOA` trống   |
| Không đăng nhập được vì sai nhiều lần      | Quản trị viên (0900000001) gỡ ở `/chan-ip` hoặc `/tai-khoan`                     |
