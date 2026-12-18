# Review, feat/gop-thu-canh-bao-ip, 2026-12-18

**Reviewed by**: Gemini 4 Neon (author on Claude Opus/Sonnet)
**Scope**: 28 files, feat/gop-thu-canh-bao-ip vs origin/main
**Verdict**: Changes requested

## Summary
Thay đổi cài đặt cơ chế gộp thư cảnh báo IP theo đợt 5 phút theo spec 0041, bao gồm migration `V39`, repository JDBC, luồng mở và vào đợt trong `CanhBaoIpGhi`, job đóng đợt `GopCanhBaoIpJob`, mẫu thư gộp `EmailGopCanhBaoIp`, bước dọn đợt cũ và bộ test đơn vị, tích hợp. Thiết kế bám sát spec, giữ gọn từng lớp dưới 200 dòng, tuần tự hóa tốt dưới khóa advisory `KHOA_CANH_BAO_IP` và tôn trọng các quy ước của `AGENTS.md`. Tuy nhiên cần sửa hai điểm Major trước khi merge: một lỗi ghi log sai trạng thái gửi thành công trong `EmailCanhBaoIpListener.khiGop` khi SMTP lỗi, và một integration test kiểm tra quy tắc đếm trần theo `dong_luc` nhưng chưa thật sự kiểm chứng `demDaGuiTu` hay ngưỡng trần.

## Major

### 🟠 Ghi log "Đã gửi" sai sự thật khi gửi thư gộp thất bại, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/EmailCanhBaoIpListener.java:83-100`
**Problem**: Trong `khiGop`, lệnh `log.info("Đã gửi thư gộp cảnh báo IP: maDot={}", suKien.maDot())` đặt ngoài hàm `guiGop` và sau vòng lặp `forEach`, khác với ba method anh em (`gui`, `guiDaChan`, `guiTomTat`) vốn đặt `log.info` ngay sau `this.sender.gui(...)` bên trong khối `try`.
**Why it matters**: Khi `EmailSender` ném lỗi cho mọi người nhận (ví dụ máy chủ SMTP gián đoạn), `guiGop` bắt `RuntimeException` và ghi `ERROR`, nhưng ngay sau đó `khiGop` vẫn ghi `INFO Đã gửi thư gộp cảnh báo IP: maDot=...`. Log vận hành sẽ báo nhầm là thư đã gửi xong dù không có thư nào đi được, đồng thời sai với spec 0041 AC-10 ("Gửi xong mỗi thư thì log INFO `Đã gửi thư gộp cảnh báo IP: maDot={}`").
**Suggested fix**: Chuyển `log.info("Đã gửi thư gộp cảnh báo IP: maDot={}", suKien.maDot())` vào trong khối `try` của `guiGop`, ngay sau lời gọi `this.sender.gui(...)`, giống `gui`, `guiDaChan` và `guiTomTat`. Bổ sung thêm một test trong `EmailGopCanhBaoIpTest` cho trường hợp mọi người nhận đều lỗi để xác nhận không phát sinh dòng log `INFO` này.

### 🟠 Test đếm trần theo `dong_luc` không thật sự kiểm chứng trần hay `demDaGuiTu`, `backend/src/test/java/vn/edu/hust/chungcu/auth/GopCanhBaoIpIntegrationTest.java:336-371`
**Problem**: Ở đoạn cuối của `tranDayRoiCoChoVaDotDongTinhTheoDongLuc` (dòng 363-370), câu assert chỉ chạy `SELECT count(*) FROM dot_gop_canh_bao_ip WHERE muc = 'SAP_CHAN' AND dong_luc > ?` (`>= 2`) thay vì kiểm tra `CanhBaoIpRepository.demDaGuiTu` hoặc kiểm tra việc bị chặn bởi trần 10 thư tại mốc `t0 + 74'` (59 phút sau `dong_luc`, nhưng đã quá 60 phút sau `gui_luc` của thành viên). Ngoài ra, tại dòng 355-359, test tua đồng hồ thêm 45 phút nên đợt 2 nối tiếp đã quá hạn và bị đóng trước khi `IP_D` chạm mức, vì vậy `IP_D` đi đường thư riêng chứ không vào đợt nối tiếp như chú thích ở dòng 332-334 mô tả.
**Why it matters**: Quy tắc tính chỗ trong trần theo `dong_luc` (AC-2) là nhánh logic cốt lõi để bảo đảm không vượt quá 10 thư trong bất kỳ cửa sổ 60 phút nào. Với câu assert hiện tại, kể cả khi câu SQL `demDaGuiTu` bị sửa sai sang đếm theo `gui_luc` của thành viên thì test vẫn xanh.
**Suggested fix**: Tại mốc `t0 + 74'`, lấp đủ 9 chỗ còn lại (hoặc kiểm tra trực tiếp `CanhBaoIpRepository.demDaGuiTu`) để chứng minh đợt 1 vẫn chiếm 1 chỗ trong trần dù thành viên vào sớm hơn 60 phút, rồi tua qua mốc 60 phút sau `dong_luc` để chứng minh chỗ đó được nhả. Với kịch bản "trần đầy rồi có chỗ thì IP vào đợt nối tiếp", đặt mốc thời gian của 8 thư riêng cũ sao cho chúng hết hạn khi đợt nối tiếp vẫn đang mở (trước `het_luc`).

## Minor

### 🟡 Assert của test đồng thời còn lỏng và thiếu `finally` để đóng `ExecutorService`, `backend/src/test/java/vn/edu/hust/chungcu/auth/GopCanhBaoIpIntegrationTest.java:439-485`
**Problem**: `dongThoiChamMucVaDongDotKhongMatThanhVien` chỉ kiểm tra `tongSoIpDotDaDong == soThanhVienDotDaDong` và `soThanhVienTrongDb <= soIp`, chưa kiểm tra bảo toàn tổng số IP được ghi nhận (thư riêng mới cộng thành viên trong đợt đã đóng và đợt đang mở bằng đúng `soIp`) và chưa đối chiếu số IP trong thư gộp trên GreenMail. Ngoài ra, `pool.shutdown()` không đặt trong `try/finally`.
**Why it matters**: Nếu một điều kiện tranh chấp làm rơi mất một IP (không gửi thư riêng cũng không vào đợt nào), assert `<= soIp` vẫn vượt qua. Nếu một `Future.get()` ném lỗi, thread pool 9 luồng sẽ không được đóng cho tới khi kết thúc JVM.
**Suggested fix**: Kiểm tra tổng số dòng `canh_bao_ip_da_gui` sinh ra sau `IP_A` bằng đúng `soIp`, kiểm tra thư gộp trên GreenMail khớp với `tongSoIpDotDaDong` khi có thành viên trong đợt đã đóng, và bọc `pool.shutdown()` trong khối `finally`.

### 🟡 Thiếu test nhánh kiểm trần của mức `DA_CHAN` và test cô lập lỗi từ `DotGopCanhBaoIpRepository`, `backend/src/test/java/vn/edu/hust/chungcu/auth/service/CanhBaoIpGhiTest.java:470-486`
**Problem**: Nhánh `canChoMoi(dot) && demDaGuiTu(DA_CHAN, ...) >= TRAN_DA_CHAN_MOI_GIO` trong `CanhBaoIpGhi.xepGuiDaChan` (đợt trống + trần đầy đẩy sang `hangCho.ghiBiBo`; đợt đã có thành viên bỏ qua `demDaGuiTu`) chưa có test riêng. Kịch bản cô lập lỗi của AC-11 khi `DotGopCanhBaoIpRepository` ném `RuntimeException` trong đường `CanhBaoIpService.xet` cũng chưa có test tương ứng.
**Why it matters**: `xepGuiDaChan` là hàm tách biệt với `xepGui`, nên lỗi hồi quy ở điều kiện trần của mức `DA_CHAN` sẽ không bị phát hiện bởi các test hiện có trên mức `SAP_CHAN`.
**Suggested fix**: Bổ sung unit test trong `CanhBaoIpGhiTest` cho hai nhánh trần của `xepGuiDaChan` (đợt trống vượt trần và đợt đã có thành viên bỏ qua kiểm trần), cùng một test xác nhận ngoại lệ từ `DotGopCanhBaoIpRepository` được cô lập ở `CanhBaoIpService`.

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/EmailGopCanhBaoIp.java:76-79,111-118`, `KhoaIp.hienThi(ip.khoaIp())` được gọi hai lần cho mỗi IP và `chuIpHtml` cắt chuỗi bằng `dong.substring(ip.length())`; truyền tách `ip` và phần chi tiết sẽ gọn và ít phụ thuộc ngầm hơn.

## Strengths
- Migration `V39__gop_thu_canh_bao_ip.sql` thiết kế ràng buộc chặt chẽ (`uq_dot_gop_canh_bao_ip_mo`, `uq_canh_bao_ip_da_gui_thanh_vien` kiêm index cho khóa ngoại, CHECK đồng bộ trạng thái đóng đợt), dùng `ON CONFLICT ... DO NOTHING` gọn và an toàn khi đợt quá hạn hoặc IP bị chặn lại.
- Tách lớp sạch, mỗi lớp một trách nhiệm và đều dưới 200 dòng; `DotGopCanhBaoIpDaXep` ghi đè `toString()` để tránh lộ danh sách email người nhận ra log; `DotGopCanhBaoIpRepository` dùng `CAST(:soLan AS integer)` và `getObject("so_lan", Integer.class)` xử lý `NULL` chuẩn xác.
- Cấu trúc cờ bật tắt `app.security.ip-alert-batch-enabled` mặc định `false` trong code và test giữ hồi quy gọn cho toàn bộ bộ test từ spec 0030 tới 0040.

## Test coverage
Bộ test mới (`EmailGopCanhBaoIpTest`, `GopCanhBaoIpGhiTest`, `GopCanhBaoIpIntegrationTest`) và phần mở rộng của `CanhBaoIpGhiTest` phủ tốt happy path, đợt trống không nối, đợt quá hạn, chống trùng thành viên mức `DA_CHAN`, cắt 20 IP, `public-url` rỗng, HTML escape, IPv6 `/64`, công tắc mức lúc đóng, công tắc tóm tắt của 0040, dọn đợt cũ và job bắt lỗi `dongDot`. Các khoảng trống còn lại đã nêu ở mục Major và Minor: test `tranDayRoiCoChoVaDotDongTinhTheoDongLuc` chưa thật sự kiểm tra `demDaGuiTu` theo `dong_luc`, thiếu trường hợp mọi người nhận đều lỗi ở `EmailCanhBaoIpListener.khiGop`, assert bảo toàn IP ở test đồng thời còn lỏng, và thiếu nhánh trần của mức `DA_CHAN` cùng cô lập lỗi repository mới.
