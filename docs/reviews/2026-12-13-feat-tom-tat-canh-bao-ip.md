# Review, feat/tom-tat-canh-bao-ip, 2026-12-13

**Reviewed by**: Gemini 4 Neon (Medium) (author on Claude Sonnet)
**Scope**: 27 files, branch `feat/tom-tat-canh-bao-ip` vs `337b9f1`
**Verdict**: Approve with nits

## Summary

Thay đổi cài đặt đầy đủ tính năng email tóm tắt khi cảnh báo IP vượt trần theo spec 0037: thêm migration `V35__tom_tat_canh_bao_ip.sql`, hàng chờ theo bộ `(mức, loại, khóa IP)` trong `HangChoCanhBaoIpRepository`, job gom định kỳ 15 phút với khoảng cách tối thiểu 60 phút, chia nội dung theo công tắc của từng Quản trị viên và dọn dữ liệu quá 1 ngày. Chất lượng code tốt, tách trách nhiệm rõ ràng, dùng lại khóa advisory `KHOA_CANH_BAO_IP` và `emailExecutor` đúng quy ước trong `AGENTS.md`, không có lỗi chặn merge. Có vài điểm nhỏ về biên đồng thời với job dọn và độ phủ khẳng định trong test nên bổ sung để chặt chẽ hơn.

## Minor

### 🟡 Biên đồng thời giữa `tomTat` và `CanhBaoIpCleanupJob` có thể để lại dòng tóm tắt rỗng, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/TomTatCanhBaoIpGhi.java:55`
**Problem**: `TomTatCanhBaoIpGhi.tomTat` kiểm tra `coDongCho()` ở dòng 55 rồi mới gọi `taoTomTat(now)` và `ganCho(ma)` ở dòng 58 và 59. Vì `CanhBaoIpCleanupJob` không lấy khóa trần theo thiết kế ở AC-11, nếu các dòng chờ duy nhất đều cũ hơn 24 giờ và bị `xoaChoTruoc` xóa đúng vào khoảng giữa `coDongCho()` và `ganCho(ma)`, câu `ganCho(ma)` sẽ trả về danh sách rỗng nhưng dòng `tom_tat_canh_bao_ip` với `(0, 0, 0)` vẫn được commit.
**Why it matters**: Dòng tóm tắt rỗng đó vẫn có `gui_luc = now`, nên sẽ chặn thư tóm tắt thật trong 60 phút kế tiếp dù chưa hề gom được IP nào.
**Suggested fix**: Kiểm tra `if (dong.isEmpty())` ngay sau `ganCho(ma)` để xóa dòng `ma` vừa tạo (hoặc ném ngoại lệ nội bộ để rollback nhẹ) rồi dừng sớm, không ghi log đã xếp và không tính vào mốc 60 phút.

### 🟡 Test đồng thời có nguy cơ fail ngẫu nhiên khi `tomTat` chạy trước mọi `xepGui`, `backend/src/test/java/vn/edu/hust/chungcu/auth/TomTatCanhBaoIpIntegrationTest.java:301`
**Problem**: Câu truy vấn `SELECT sum(so_ip_sap_chan) FROM tom_tat_canh_bao_ip` trả về `null` nếu bảng chưa có dòng nào. Trong `songSongKhongMatDongNaoKhoiSoLieu`, nếu luồng chạy `tomTat(now)` kịp lấy khóa trước khi bất kỳ lời gọi `xepGui` nào commit, `coDongCho()` trả về `false`, bảng `tom_tat_canh_bao_ip` rỗng, và `assertThat((Integer) null).isEqualTo(0)` sẽ báo đỏ.
**Why it matters**: Test có thể chập chờn trên CI khi tải CPU cao làm thay đổi thứ tự lập lịch luồng.
**Suggested fix**: Đổi câu truy vấn sang `SELECT COALESCE(sum(so_ip_sap_chan), 0) FROM tom_tat_canh_bao_ip`, và có thể chờ vài tác vụ `xepGui` hoàn tất trước khi nộp `tomTat` để chắc chắn nhánh gán dòng chờ thật sự được chạy song song.

### 🟡 Test rút hàng chờ chưa kiểm tra dòng đã gán vẫn được giữ nguyên, `backend/src/test/java/vn/edu/hust/chungcu/auth/TomTatCanhBaoIpIntegrationTest.java:144`
**Problem**: `canhBaoRiengRutDongCho` chỉ tạo một dòng chờ `ma_tom_tat IS NULL` rồi kiểm tra dòng đó bị xóa khi IP được cảnh báo riêng. Test chưa có sẵn một dòng đã gán (`ma_tom_tat IS NOT NULL`) của cùng `(SAP_CHAN, DANG_NHAP, IP_X)` để xác nhận câu `DELETE` trong `rutKhoi` không chạm vào lịch sử thư tóm tắt cũ như AC-3 yêu cầu.
**Why it matters**: Nếu sau này ai đó vô tình bỏ điều kiện `AND ma_tom_tat IS NULL` trong `HangChoCanhBaoIpRepository.rutKhoi`, bộ test hiện tại sẽ không phát hiện ra.
**Suggested fix**: Chèn thêm một dòng `tom_tat_canh_bao_ip` và một dòng `canh_bao_ip_bi_bo` đã gán cho cùng `IP_X` trước khi chạy `dangNhapSai()` lần thứ hai, rồi khẳng định dòng đã gán vẫn còn sau khi dòng chờ bị rút.

### 🟡 Test tích hợp chưa kiểm tra chính xác số IP trong tiêu đề thư của từng Quản trị viên và link của phần đã chặn, `backend/src/test/java/vn/edu/hust/chungcu/auth/TomTatCanhBaoIpIntegrationTest.java:240`
**Problem**: `moiNguoiNhanDungPhanTheoCongTac` chỉ kiểm tra `getReceivedMessages()[0].getSubject().startsWith("Cảnh báo: đang bị dò từ nhiều IP (")`, chưa khẳng định đúng tổng số IP trong tiêu đề cho từng người nhận (A là `8`, B là `1`, C là `9` theo AC-7), và phần kiểm tra `chuB` ở dòng 227 chỉ kiểm tra không có `che-do=dang-dem` chứ chưa khẳng định có link `http://localhost:3000/chan-ip` theo AC-8.
**Why it matters**: Lỗi cộng sai `soIp` khi ghép hai phần cho người nhận bật cả hai công tắc hoặc thiếu link phần đã chặn sẽ không bị test tích hợp bắt.
**Suggested fix**: Lưu thêm tiêu đề thư theo người nhận trong helper `thuTheoNguoiNhan` để khẳng định đúng tiêu đề của A, B và C, đồng thời khẳng định `chuB` chứa `http://localhost:3000/chan-ip`.

## Nits

- ⚪ `backend/src/test/java/vn/edu/hust/chungcu/auth/TomTatCanhBaoIpIntegrationTest.java:134`, biến `a` chỉ được dùng cho `assertThat(a).isNotNull()` ở dòng 138; gọi trực tiếp `themQuanTri(false, true);` như dòng 249 sẽ gọn hơn.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/CanhBaoIpCleanupJob.java:40`, chưa có unit test kiểm tra khi một bước dọn ném lỗi thì hai bước còn lại vẫn chạy độc lập theo AC-11.
- ⚪ `docs/specs/0037-tom-tat-canh-bao-ip/verify.md:43`, ghi chú `còn thiếu test ghiBiBo ném lỗi` đã cũ vì `CanhBaoIpGhiTest.loiGhiDongChoSapChanThiKhongPhatSuKien` đã bổ sung ca này.

## Strengths

- Thiết kế đồng bộ hóa rất chặt: dùng chung khóa advisory `CanhBaoIpRepository.khoaTran()`, gom và đọc trong một câu `UPDATE ... RETURNING` tránh giới hạn tham số của PostgreSQL và tránh lệch số liệu.
- Bảo vệ dữ liệu nhạy cảm nhất quán: các record `NguoiNhanTomTat`, `ThuTomTat`, `TomTatCanhBaoIpDaXep` đều ghi đè `toString()` để tránh lộ email ra log, mọi log lỗi chỉ ghi tên lớp ngoại lệ, và toàn bộ giá trị trong HTML đều được escape theo UTF-8.
- Tách lớp gọn gàng đúng chuẩn SOLID trong `AGENTS.md` (`HangChoCanhBaoIpRepository`, `PhanTomTatIp`, `TomTatCanhBaoIpGhi`, `TomTatCanhBaoIpJob`, `EmailTomTatCanhBaoIp`), giữ nguyên `AppProperties.Security` và hợp đồng API cũ.

## Test coverage

Bộ test mới gồm `TomTatCanhBaoIpIntegrationTest` (chạy trên PostgreSQL thật qua Testcontainers và GreenMail), `TomTatCanhBaoIpTest`, cùng các cập nhật ở `CanhBaoIpGhiTest`, `CanhBaoIpServiceTest` và `SchemaMigrationTest` đã phủ gần như trọn vẹn AC-1 đến AC-12 (ghi và gộp, nhánh đã chặn có và không có người bật, rút dòng chờ, độ lệch cron và mốc 60 phút, chia phần theo công tắc, không có người nhận, đồng thời, nội dung HTML có escape và `public-url` rỗng, gửi hỏng và hàng đợi đầy, cô lập lỗi ở job và `ghiBiBo`, dọn theo mốc 24 giờ, schema migration). Các khoảng trống nhỏ còn lại là dòng đã gán trong test rút hàng chờ, tiêu đề chính xác theo từng người nhận trong test tích hợp, và cô lập lỗi giữa các bước trong `CanhBaoIpCleanupJob`.
