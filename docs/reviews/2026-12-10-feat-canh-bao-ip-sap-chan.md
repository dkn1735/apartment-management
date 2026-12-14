# Review, feat/canh-bao-ip-sap-chan, 2026-12-10

**Reviewed by**: Gemini (author on Claude)
**Scope**: 33 files, branch vs `8f38808` (`origin/main`)
**Verdict**: Changes requested

## Summary

Thay đổi này cài đặt tính năng cảnh báo qua email cho Quản trị viên khi một IP chạm 75% ngưỡng chặn đăng nhập sai hoặc quên mật khẩu (spec 0035), gồm migration `V33`, mở rộng `CauGiuLuot`, khóa trần toàn cục bằng `pg_advisory_xact_lock`, gửi email sau commit trên `emailExecutor`, và job dọn lịch sử hằng ngày. Thiết kế sạch, tách rõ trách nhiệm giữa `CanhBaoIpService`, `CanhBaoIpGhi`, `EmailCanhBaoIp` và `EmailCanhBaoIpListener`, bám sát các ràng buộc trong `AGENTS.md` và spec 0035. Hai điểm chính cần sửa trước khi merge nằm ở độ ổn định của integration test bất đồng bộ trong `CanhBaoIpIntegrationTest` và thiếu unit test cho nhánh nén IPv6 của `KhoaIp.hienThi`.

## Major

### 🟠 Rủi ro flaky test do email bất đồng bộ chạy tràn sang test kế tiếp, `backend/src/test/java/vn/edu/hust/chungcu/auth/CanhBaoIpIntegrationTest.java:90`
**Problem**: Nhiều kịch bản trong `CanhBaoIpIntegrationTest` (`tranMuoiCanhBaoMoiGio` xếp 11 cảnh báo, `dotMoiThiCanhBaoLai` xếp 3 cảnh báo, `songSongCungIpChiMotCanhBao`, `canhBaoKhongDoiPhanHoiQuenMatKhau`, `donDepXoaLichSuCu`) kích hoạt gửi SMTP thật trên `emailExecutor` (2 luồng bất đồng bộ trong `AsyncConfig`) rồi kết thúc ngay mà không chờ các tác vụ gửi hoàn tất. Ở test kế tiếp, `@BeforeEach` gọi `greenMail.purgeEmailFromAllMailboxes()`, nên thư đang gửi dở của test trước có thể đáp vào GreenMail ngay giữa `rollbackKhongGuiEmail` (`assertThat(this.greenMail.getReceivedMessages()).isEmpty()`) hoặc `chamMucThiMoiQuanTriVienNhanMotThu` (`thu[0].getSubject()`).
**Why it matters**: Test tích hợp sẽ thỉnh thoảng báo đỏ ngẫu nhiên trên CI hoặc máy dev tùy thứ tự chạy của JUnit và tốc độ luồng nền, làm giảm độ tin cậy của bộ test.
**Suggested fix**: Inject bean `emailExecutor` (`ThreadPoolTaskExecutor`) trong `CanhBaoIpIntegrationTest` và chờ hàng đợi cùng các luồng đang chạy rút hết trong `@AfterEach` (hoặc trước khi dọn hộp thư ở `@BeforeEach`) để mỗi test luôn bắt đầu với trạng thái SMTP sạch tuyệt đối.

### 🟠 Thiếu unit test cho logic rẽ nhánh RFC 5952 của `KhoaIp.hienThi`, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/KhoaIp.java:62`
**Problem**: Phương thức mới `KhoaIp.hienThi` có nhiều nhánh xử lý (giữ nguyên IPv4, kiểm tra đủ 8 nhóm, không nén khi dãy số `0` dài hơn 1 nhóm không tồn tại, chọn dãy `0` dài nhất và ưu tiên dãy đầu khi bằng nhau, nén toàn bộ thành `::/64`). Spec 0035 (mục Critical test scenarios) yêu cầu kiểm thử `KhoaIp.hienThi` với cùng bộ ví dụ như `hienThiKhoaIp` ở frontend, nhưng `KhoaIpTest.java` không được cập nhật và toàn bộ bộ test hiện chỉ đi qua gián tiếp một chuỗi IPv6 duy nhất (`2001:db8:0:0:0:0:0:0/64`) trong `CanhBaoIpServiceTest`.
**Why it matters**: Sai lệch ở các ca biên (như hòa độ dài hai dãy `0`, dãy `0` đơn lẻ không được nén, hoặc dải `::/64`) sẽ làm IP hiển thị trong email sai quy chuẩn RFC 5952 hoặc lệch với trang `/chan-ip`.
**Suggested fix**: Thêm `@ParameterizedTest` trong `KhoaIpTest.java` phủ đầy đủ các ca: IPv4 giữ nguyên, `2001:db8:0:0:0:0:0:0/64` thành `2001:db8::/64`, `0:0:0:0:0:0:0:0/64` thành `::/64`, một nhóm `0` đơn lẻ không nén, hai dãy `0` cùng độ dài chọn dãy đầu, dãy `0` ở giữa, và chuỗi `/64` không đủ 8 nhóm.

## Minor

### 🟡 Vẫn đẩy tác vụ rỗng vào `emailExecutor` khi không có người nhận, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/EmailCanhBaoIpListener.java:38`
**Problem**: Khi danh sách `suKien.nguoiNhan()` rỗng (AC-6), `CanhBaoIpGhi` vẫn phát sự kiện `CanhBaoIpDaXep` và `EmailCanhBaoIpListener.khiXep` vẫn gọi `this.executor.execute(...)` với một lambda không làm gì.
**Why it matters**: Chiếm một vị trí không cần thiết trong hàng đợi hữu hạn của `emailExecutor`, và nếu hàng đợi đang đầy sẽ ghi nhầm log ERROR `TaskRejectedException` dù thực tế không có thư nào cần gửi.
**Suggested fix**: Kiểm tra `if (suKien.nguoiNhan().isEmpty()) { return; }` ngay đầu `khiXep`.

### 🟡 Còn vài nhánh lỗi và cảnh báo nhỏ chưa có assertion trong unit test, `backend/src/test/java/vn/edu/hust/chungcu/auth/service/CanhBaoIpServiceTest.java:73`
**Problem**: Ca `emailIpv6VaKhongCoPublicUrl` kiểm tra việc bỏ link khi `app.public-url` rỗng nhưng chưa kiểm tra dòng log WARN `Cảnh báo IP không có link vì app.public-url rỗng` (AC-7). Ngoài ra, nhánh `catch (RuntimeException ex)` của `CanhBaoIpCleanupJob.chay` (AC-12) chưa có unit test xác nhận lỗi chỉ được log ERROR và không văng ra ngoài.
**Why it matters**: Nếu sau này sửa log hoặc đổi cách bắt lỗi ở hai chỗ này thì bộ test sẽ không phát hiện ra hồi quy.
**Suggested fix**: Thêm `CapturedOutput` vào `emailIpv6VaKhongCoPublicUrl` để kiểm dòng WARN lúc khởi tạo `EmailCanhBaoIp`, và bổ sung một unit test nhỏ cho nhánh lỗi của `CanhBaoIpCleanupJob`.

## Nits

- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/CanhBaoIpRepository.java:51`, dùng `switch (loai)` thay cho toán tử ba ngôi (và tương tự ở `EmailCanhBaoIp.java:44`) để trình biên dịch báo lỗi ngay nếu sau này thêm giá trị mới vào enum `LoaiChanIp`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/CanhBaoIpDaXep.java:13`, thêm compact constructor gọi `List.copyOf(nguoiNhan)` để payload sự kiện truyền sang luồng nền bất biến hoàn toàn.

## Strengths

- Kiến trúc tách lớp rất gọn và đúng `AGENTS.md`: `CanhBaoIpService` lọc nhanh không mở transaction cho lượt dưới mức hoặc đợt đã báo, tách riêng `CanhBaoIpGhi` mang `@Transactional(propagation = REQUIRES_NEW)` để proxy giao dịch hoạt động đúng và không ảnh hưởng bộ đếm đã commit.
- Xử lý đồng thời chắc chắn: câu `UPDATE ... WHERE canh_bao_luc IS NULL ... RETURNING` nguyên tử kết hợp `pg_advisory_xact_lock(800_835L)` đặt trước bước khóa dòng nên tránh được vòng chờ khóa, đồng thời bảo vệ tốt trần 10 cảnh báo mỗi 60 phút.
- Chú trọng bảo mật và quyền riêng tư: `CanhBaoIpDaXep.toString()` ẩn danh sách người nhận, log lỗi chỉ ghi tên lớp exception, mỗi Quản trị viên nhận một `EmailGui` riêng, HTML được escape bằng `HtmlUtils.htmlEscape`, và link chỉ dựng từ `app.public-url`.
- `CauGiuLuot` giữ tương thích ngược hoàn toàn qua constructor phụ của `KetQuaGiuLuot` và `LuotIp`, không làm vỡ luồng khóa tài khoản của spec 0009 hay các test cũ của spec 0030 đến 0034.

## Test coverage

Các luồng chính và cạnh tranh được phủ tốt trong `CanhBaoIpIntegrationTest` (chạm mức đăng nhập, hoàn lượt kể cả nhánh 403, đợt mới sau hết cửa sổ hoặc xóa dòng, lượt đặt chặn không gửi, tách riêng đăng nhập và quên mật khẩu, đồng thời cùng IP, trần 10 cảnh báo mỗi giờ với 12 IP song song, rollback không gửi thư, dọn lịch sử đúng ranh giới 24 giờ), `CanhBaoIpServiceTest` và `CanhBaoIpGhiTest`. Các khoảng trống đáng chú ý là unit test cho các ca biên RFC 5952 của `KhoaIp.hienThi`, việc rút hàng đợi `emailExecutor` giữa các test tích hợp, assertion dòng WARN khi `app.public-url` rỗng, và nhánh bắt lỗi của `CanhBaoIpCleanupJob`.
