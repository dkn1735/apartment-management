# Review, feat/go-chan-ip, 2026-12-10

**Reviewed by**: Claude Opus 5.5 (author on model khác, theo quy trình `/check review`)
**Scope**: 29 files, feat/go-chan-ip vs main (merge base `1ce684d`, gồm cả thay đổi chưa commit ở `docs/scope/scope.md` và `docs/specs/0032-go-chan-ip/index.md`)
**Verdict**: Approve with nits

## Summary
Nhánh thêm trang `/chan-ip` cho Quản trị viên xem các IP đang bị chặn đăng nhập (0030) và chặn quên mật khẩu (0031), rồi gỡ sớm từng dòng bằng một câu `DELETE ... WHERE khoa_tam_den > now RETURNING`, có nhật ký kiểm toán sau commit. Code bám spec 0032 rất sát: điều kiện "đang chặn" nằm trong chính câu `DELETE` (an toàn khi song song), đầu vào được kiểm trước mọi câu SQL, `q` được thoát đúng, phân quyền đúng một `@ChoPhep({ QUAN_TRI_VIEN })` mỗi handler. Không có lỗi chặn merge; các điểm còn lại là thiếu một số ca test mà spec liệt kê và phần ghi chú ở spec 0030, 0031 của AC-16 chưa làm.

## Minor

### 🟡 AC-16 chưa xong: chưa ghi chú ở spec 0030 AC-19 và 0031 AC-15, `docs/specs/0030-gioi-han-dang-nhap-ip/index.md:59`
**Problem**: AC-16 yêu cầu câu "Không thêm endpoint hay cấu hình nào cho việc này" ở 0030 AC-19 (dòng 59) và 0031 AC-15 (`docs/specs/0031-gioi-han-quen-mat-khau-ip/index.md:42`) được ghi chú là spec 0032 đã thêm trang. Hai file này không nằm trong diff; câu cũ vẫn nguyên. `README` thì đã cập nhật đúng.
**Why it matters**: Người đọc spec 0030, 0031 sẽ hiểu sai rằng không có cách gỡ nào ngoài SQL. Mục Follow-up của 0032 giao việc này cho `/sync`, nhưng AC-16 coi nó là tiêu chí chấp nhận, và scope đã đánh dấu "Khóa lại (AC-16)" là xong.
**Suggested fix**: Chạy `/sync` (hoặc sửa tay) để thêm ghi chú vào 0030 AC-19, Negative, Follow-up và 0031 AC-15, Follow-up trước khi merge; hoặc bỏ đánh dấu xong của bước "Khóa lại" trong scope cho tới lúc đó.

### 🟡 Test phân quyền chưa phủ đủ vai trò và ca 401 của `DELETE`, `backend/src/test/java/vn/edu/hust/chungcu/auth/ChanIpIntegrationTest.java:214`
**Problem**: Spec (Critical test scenarios, AC-7) liệt kê `BAN_QUAN_LY`, `KE_TOAN`, `CU_DAN` nhận 403 cho cả hai endpoint và không đăng nhập nhận 401. Test chỉ dùng `BQL` và `KY_THUAT`, và ca 401 chỉ có ở `GET`, không có ở `DELETE`.
**Why it matters**: Đây là endpoint tắt một lớp bảo vệ; `PhanQuyenCoverageTest` chỉ kiểm có annotation chứ không kiểm hành vi. Rủi ro thực tế thấp vì cơ chế `@ChoPhep` dùng chung, nhưng test lệch với danh sách spec.
**Suggested fix**: Thêm `KE_TOAN`, `CU_DAN` vào vòng lặp và một lần `DELETE` không cookie mong 401 `UNAUTHENTICATED`, rồi kiểm dòng chặn vẫn còn.

### 🟡 Một số ca của AC-3, AC-4, AC-8 chưa có test, `backend/src/test/java/vn/edu/hust/chungcu/auth/ChanIpIntegrationTest.java:111`
**Problem**: Các ca spec nêu tên nhưng chưa có:
- AC-3: `q=fe80::1%eth0` (nhánh bỏ zone trong `KhoaIp.phanTich`) và `q=010.1.1.1` (không trả 400).
- AC-4: sau khi gỡ `QUEN_MAT_KHAU`, yêu cầu đặt lại mật khẩu trả 200 và gửi email (test ở dòng 170 chỉ kiểm dòng bị xóa); sau khi gỡ `DANG_NHAP`, đăng nhập sai trả 401 (bộ đếm IP bắt đầu lại từ 1).
- AC-8: chi tiết nhật ký chỉ kiểm `khoaIp` (dòng 164), chưa kiểm `chanDen` lấy từ `RETURNING` hay `dia_chi_ip` là IP của Quản trị viên.
**Why it matters**: `KhoaIp.neuLaIp` là logic rẽ nhánh mới, dùng chung hàm phân tích với `KhoaIp.tu` của luồng đăng nhập; ca zone và ca IPv4 có số 0 đầu là chỗ dễ hồi quy khi đổi JDK. Ca AC-4 là lời hứa chính của tính năng ("đăng nhập hoặc yêu cầu đặt lại được ngay").
**Suggested fix**: Bổ sung các assert trên vào test có sẵn; với `fe80::1%eth0` nhớ mã hóa `%` thành `%25` trong URL. Có thể thêm unit test nhỏ cho `KhoaIp.neuLaIp` (đuôi `/64`, chuỗi chỉ có số, `999.1.1.1`, zone).

### 🟡 Test frontend chưa phủ trạng thái lỗi và trả focus, `frontend/src/app/(app)/chan-ip/chan-ip-view.test.tsx:137`
**Problem**: Không có test cho: danh sách lỗi (`Alert` kèm "Thử lại"), `ApiError` khi gỡ (lỗi hiện trong hộp thoại, hộp thoại giữ mở), đóng bằng Hủy/Esc trả focus về nút đã mở, và lỗi `VALIDATION_FAILED` từ bộ lọc trên URL (nhánh `loiBoLoc` ở `chan-ip-view.tsx:161`).
**Why it matters**: AC-12, AC-13, AC-14 có các yêu cầu này; nhánh `loiBoLoc` là logic riêng của trang, không đến từ component dùng chung. Hành vi của `ConfirmDialog` có lẽ đã được test ở chỗ khác, nên mức rủi ro thấp.
**Suggested fix**: Thêm ít nhất một test `get` bị reject với `ApiError` `VALIDATION_FAILED` (hiện Alert bộ lọc), một test `del` reject (hộp thoại vẫn mở, có thông báo lỗi), và một test bấm Hủy rồi kiểm focus quay về nút "Gỡ chặn ...".

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/GoChanIpService.java:64`, log INFO "Gỡ chặn IP" ghi trước khi transaction commit; nếu commit lỗi (hiếm) thì log nói đã gỡ mà dòng vẫn còn. Có thể ghi log trong `afterCommit` hoặc chấp nhận và ghi chú.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/GioiHanIpRepository.java:69`, `goChan` lặp gần nguyên văn ở `GioiHanIpQuenMatKhauRepository.java:37` (chỉ khác tên bảng) và dùng tên đầy đủ `java.time.OffsetDateTime` thay vì import; có thể đưa vào helper dùng chung kiểu `CauGiuLuot`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/controller/ChanIpController.java:65`, gọi static `TaiKhoanController.khongLuu` tạo phụ thuộc giữa hai controller; nên tách helper `no-store` ra chỗ dùng chung.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/ChanIpQuery.java:95`, `mauChuoiCon` là helper tĩnh của repository được service gọi để dựng mẫu `ILIKE`; gọn hơn nếu `BoLocChanIp` mang `q` thô và `DieuKien` tự thoát.
- ⚪ `frontend/src/lib/chan-ip.ts:25`, `laCaDai` chỉ là bí danh của `laKhoaIpv6`; có thể gộp một hàm.

## Strengths
- Điều kiện "đang chặn" nằm trong chính câu `DELETE ... RETURNING khoa_tam_den`, nên gỡ song song cho đúng một `daGo: true`, không có khe đọc rồi xóa; có integration test song song với PostgreSQL thật.
- Kiểm đầu vào của `DELETE` đúng thứ tự spec (`loai` rồi `khoaIp`; rỗng, độ dài rồi regex trùng CHECK), nhận `String` để lỗi đi đúng vỏ `VALIDATION_FAILED`; `q` thoát `%`, `_`, `\` qua `MauTimKiem` dùng chung, có test chứng minh `_` và `%` không khớp mọi dòng.
- Thứ tự phụ `khoa_ip COLLATE "C"`, `loai` cho phân trang ổn định, test 25 dòng kiểm đúng phần tử đầu trang 2.
- Frontend: `hienThiKhoaIp` đúng RFC 5952 với đủ bốn ví dụ bắt buộc và ca bằng nhau, tên nút gỡ đọc được, axe sạch, focus về ô tìm sau khi gỡ có test.

## Test coverage
Backend: integration test với Testcontainers phủ danh sách (chỉ dòng đang chặn, hết hạn biến mất khi tăng `MutableClock`, `chanTu`, `conLaiGiay`, `Cache-Control`), lọc và tìm (loại, IPv6 cùng `/64`, dạng hiển thị, chuỗi con, ký tự đặc biệt, lỗi gộp ba field), phân trang, gỡ hai loại, gỡ không tác dụng, kiểm đầu vào, phân quyền một phần, gỡ song song, và cập nhật danh sách `action-types` của nhật ký. Thiếu: ca zone IPv6 và `010.1.1.1`, luồng quên mật khẩu chạy lại sau khi gỡ, đăng nhập sai sau khi gỡ, `chanDen`/`dia_chi_ip` trong nhật ký, `KE_TOAN`/`CU_DAN`, `DELETE` không đăng nhập. Frontend: Vitest phủ tiện ích `chan-ip.ts`, hiển thị bảng, tham số URL, sắp xếp, trạng thái rỗng, lùi trang thừa, luồng gỡ hai nhánh `daGo`, mục ma trận; thiếu trạng thái lỗi danh sách, lỗi trong hộp thoại và trả focus khi Hủy/Esc.
