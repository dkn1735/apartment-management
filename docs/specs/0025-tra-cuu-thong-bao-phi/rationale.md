# 0025. Tra cứu thông báo phí: lý do và phương án

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này.

## Context

Spec 0024 đã dựng `GET /billing-notices` và `GET /billing-notices/{id}` cho riêng kế toán, lọc được mỗi kỳ, thứ tự cố định, chưa có dư nợ hay lịch sử nộp. Tài liệu môn học (`docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx`) giao UC04-04 cho Kế toán và BQT, lọc theo năm trạng thái "Bản nháp, Đã phát hành, Chưa TT, Đã TT, Nợ đọng"; UC04-05 cho Kế toán và Cư dân, có dư nợ và lịch sử nộp. Ma trận 0006 đã giữ chỗ trang `/phi-cua-toi` cho cư dân.

Các lực chính:
- **Năm trạng thái trộn hai trục.** Phát hành (bản nháp, đã phát hành, gửi thất bại) và thanh toán (chưa, một phần, đủ, nợ đọng) độc lập; "Đã phát hành" chồng lên "Chưa thanh toán".
- **Nợ đọng phụ thuộc thời gian.** Cột `trang_thai_thanh_toan` có giá trị `'Nợ đọng'` trong `CHECK`, nhưng chưa có gì ghi nó. Một thông báo thành nợ đọng chỉ vì ngày trôi qua, không vì sự kiện nào.
- **Chưa có ai ghi giao dịch.** `giao_dich_thanh_toan` có từ `V5` nhưng tính năng 30 mới ghi; không phân hệ nào sở hữu bảng. Tracer Bullet đòi lát cắt chạy thật trên dữ liệu thật.
- **Phạm vi cư dân và quyền riêng tư.** `PhamViTruyCap.maCanHo` là căn đang ở hôm nay, nên cư dân mới thấy thông báo cũ của căn; giao dịch mang `ma_cu_dan` của người nộp.
- **Trang kỳ của 0024 gắn chặt với một kỳ** (khối kiểm tra, nút tính phí). Tra cứu nợ đọng xuyên kỳ không vừa khuôn đó, và BQT không được gọi API kiểm tra.

## Options considered

### Option 1: Làm dày tại chỗ, nợ đọng suy ra lúc đọc, cư dân dùng chung endpoint (chọn)

Mở rộng hai endpoint có sẵn, thêm endpoint số tổng; nợ đọng là biểu thức SQL theo `:homNay`; vai trò quyết định tập căn và trường bị ẩn.

**Pros**:
- Không job, không độ trễ, không migration; nợ đọng luôn đúng ngày.
- Một câu SQL, một DTO cho ba vai trò.

**Cons**:
- Lọc nợ đọng là biểu thức, không dùng index cột; cột vẫn cho phép một giá trị không bao giờ được ghi.

### Option 2: Job hằng ngày ghi `'Nợ đọng'` vào cột

Một job theo lịch đổi cột sang `'Nợ đọng'` cho thông báo quá hạn còn dư nợ.

**Pros**:
- Lọc bằng cột có index; báo cáo đọc thẳng cột.

**Cons**:
- Trễ tới lần chạy sau; tính năng 30 phải biết đổi ngược khi nộp đủ; thêm job, khóa và test thời gian.

### Option 3: Endpoint riêng cho cư dân (`GET /apartments/{maCanHo}/billing-notices`)

Giữ UC04-04 đúng tài liệu, cư dân đọc qua đường lồng dưới căn như phương tiện, đồng hồ.

**Pros**:
- Đúng phân quyền của tài liệu môn học; khớp mẫu endpoint lồng dưới căn.

**Cons**:
- Hai đường đọc cùng luật lọc, nợ đọng, phân trang; dễ lệch nhau.

### Option 4: Một tham số `trangThai` năm giá trị như tài liệu

**Pros**:
- Đúng chữ của tài liệu.

**Cons**:
- Giá trị chồng nghĩa; không kết hợp được "đã phát hành và nợ đọng".

## Rationale

Nợ đọng là hàm của thời gian, nên lưu nó là lưu một bản sao sẽ cũ đi mỗi đêm. Suy ra lúc đọc từ `:homNay` (qua `Clock`, đúng luật của `AGENTS.md`) cho kết quả đúng mà không thêm thành phần chạy nền; với vài nghìn thông báo mỗi năm, chi phí lọc không đáng kể. Điều kiện bắt buộc là biểu thức chỉ có một bản trong SQL, để đếm, cộng và cột trả về không lệch.

Hai trục lọc riêng phản ánh đúng dữ liệu (hai cột độc lập) và cho kế toán hỏi "đã phát hành mà nợ đọng". Cư dân dùng chung endpoint vì luật phạm vi đã có sẵn trong `PhamViTruyCap` (cả `maCanHo` lẫn luật hợp vai trò của 0006); thêm một nhánh tập căn rẻ hơn nhiều so với giữ hai đường đọc đồng bộ. Lệch tài liệu (thêm `CU_DAN` vào danh sách, `BAN_QUAN_TRI` vào chi tiết) được ghi rõ trong Consequences.

Lịch sử nộp được định hình ngay và có seed vì Tracer Bullet cần dữ liệu thật để `/check verify` kiểm được nợ đọng, dư nợ và luật ẩn người nộp; tính năng 30 chỉ việc ghi vào cùng bảng. Tách trang tính phí ra `/thong-bao-phi/tinh-phi` giữ mỗi trang một việc và bảo đảm BQT không chạm API kiểm tra. Số tổng đi endpoint riêng để `PageResponse` giữ đúng hình của spec 0001 và `DataTable` không phải đổi.
