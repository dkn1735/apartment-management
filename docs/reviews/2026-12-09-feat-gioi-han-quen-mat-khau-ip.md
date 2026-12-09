# Review, feat/gioi-han-quen-mat-khau-ip, 2026-12-09

**Reviewed by**: claude-opus-5-5 (author on model chưa rõ)
**Scope**: 29 files (28 đã commit, 1 sửa chưa commit ở `verify.md`), branch vs main (merge base 28107de, chỉ tính spec 0031)
**Verdict**: Approve with nits

## Summary
Thay đổi thêm giới hạn yêu cầu quên mật khẩu theo IP (spec 0031): bảng `yeu_cau_dat_lai_ip`, giữ lượt IP ở đầu `QuenMatKhauService.yeuCau` trước khi tra email, lượt thứ 10 đặt chặn 60 phút và ghi nhật ký, từ lượt 11 trả 429 `AUTH_RESET_IP_RATE_LIMITED` kèm `Retry-After`, job dọn có thêm khối `try` riêng, frontend hiện câu báo kèm số phút. Code bám đúng spec, dùng lại câu giữ lượt có sẵn bằng một tham số mới mà không đổi hành vi ba nơi gọi cũ, và thứ tự "kiểm IP trước khi tra email" giữ được tính chất không lộ tài khoản. Không có lỗi đúng sai hay lỗ bảo mật chặn merge. Phần còn lại là vài ca test spec có liệt kê nhưng chưa viết và vài chỗ lặp code nhỏ.

## Minor

### 🟡 Chưa test khối `try` mới của job dọn khi bảng IP lỗi, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/YeuCauDatLaiCleanupJob.java:45`
**Problem**: AC-12 yêu cầu mỗi bảng một khối `try` riêng, và mục Critical test scenarios của spec ghi rõ ca "repository bảng IP ném lỗi thì vẫn dọn được `yeu_cau_dat_lai_mat_khau`". Test hiện có (`QuenMatKhauDonDepIntegrationTest.loiTrongJobDuocLogKhongNemRa`) chỉ cho repository của 0010 ném lỗi. Test `donDepXoaDongHetTacDung` gọi thẳng `GioiHanIpQuenMatKhauService.donDep()`, không đi qua job, nên khối `try` thứ hai và câu log ERROR của nó chưa được chạy trong test nào.
**Why it matters**: Đây là nhánh xử lý lỗi. Code hiện tại đúng (chép y khối bên trên), nhưng nếu sau này ai gộp hai khối lại thì không test nào báo đỏ. Mức nhẹ vì logic chỉ là một khối `try` đơn giản, cùng khoảng trống này cũng đã được ghi ở review của 0030.
**Suggested fix**: Thêm một ca dựng job với `GioiHanIpQuenMatKhauService` giả ném `DataAccessResourceFailureException` ở `donDep`, kiểm log có "Dọn bộ đếm IP quên mật khẩu thất bại" và repository của 0010 vẫn được gọi `xoaTruoc`.

### 🟡 Chưa test `X-Forwarded-For` giả khi cờ tắt trên endpoint này, `backend/src/test/java/vn/edu/hust/chungcu/auth/QuenMatKhauGioiHanIpIntegrationTest.java:147`
**Problem**: AC-7 và Critical test scenarios nêu ba ý: hai IPv4 đếm riêng, hai IPv6 cùng `/64` đếm chung, và `X-Forwarded-For` do client gửi không đổi khóa IP khi cờ tắt. Ca `khoaIpDemRiengVaIpv6Gop64` chỉ phủ hai ý đầu.
**Why it matters**: Đây là ý liên quan chống né giới hạn. Rủi ro thấp vì `IpNguoiGoiFilter` dùng chung và đã có `IpNguoiGoiFilterTest`, `IpNguoiGoiBatIntegrationTest` của 0030, nhưng chưa có gì khẳng định endpoint quên mật khẩu đọc IP qua đúng đường đó.
**Suggested fix**: Thêm vài dòng vào ca AC-7: chặn IP A, rồi gửi từ IP A kèm header `X-Forwarded-For: 203.0.113.99` và mong vẫn 429.

### 🟡 Ca "đếm mọi nhánh" chỉ thử một nhánh của luồng 0010, `backend/src/test/java/vn/edu/hust/chungcu/auth/QuenMatKhauGioiHanIpIntegrationTest.java:98`
**Problem**: AC-4 và AC-8 liệt kê các nhánh phải tính lượt: tạo dòng, email không có tài khoản, tài khoản không `Hoạt động`, `GIOI_HAN` theo tài khoản và `GIOI_HAN_CHUNG`. Spec còn ghi "trộn email không có, tài khoản `Tạm khóa` và trần chung cũng vậy". `demMoiNhanhCuaLuong0010` chỉ gửi 10 lần cùng một email có thật (nhánh tạo dòng rồi `GIOI_HAN`); các ca khác dùng email không có. Nhánh `Tạm khóa` và `GIOI_HAN_CHUNG` không có ca nào đếm tới chặn.
**Why it matters**: Về cấu trúc lượt được giữ trước khi tra email nên mọi nhánh đều đếm, rủi ro thấp. Nhưng nếu sau này ai dời bước kiểm IP xuống sau một nhánh rẽ sớm, test hiện có không bắt được.
**Suggested fix**: Trong một ca, trộn đủ năm nhánh (dựng trần chung bằng cách chèn 100 dòng như `tranChungMotTramMoiGio`) trong 10 lượt đầu, rồi kiểm lượt 11 là 429.

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/GioiHanIpQuenMatKhau.java:26`, `biChan` chép gần y `GioiHanIpDangNhap.biChan`, chỉ khác mã và câu; có thể gom thành một hàm dựng 429 kèm `Retry-After` nhận mã và câu.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/CauGiuLuot.java:45`, cột mốc nay là tham số nhưng alias trả về vẫn là `lan_sai_cu` (và `KetQuaGiuLuot.lanSaiCu`), tên không còn đúng với bảng đếm yêu cầu; nên đổi thành tên chung như `moc_cu`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/controller/QuenMatKhauController.java:63`, comment bị formatter cắt thành ba dòng lủng củng ("khi" / "app.proxy.tin-x-forwarded-for" / "bật"); viết lại cho gọn trong một hoặc hai dòng.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/GioiHanIpQuenMatKhauService.java:29`, nhánh kết quả rỗng thành `LuotThuong` (ca hiếm spec AC-4 chấp nhận) chưa có unit test; một test nhỏ với repository giả trả `Optional.empty()` là đủ.
- ⚪ `backend/src/test/java/vn/edu/hust/chungcu/auth/QuenMatKhauGioiHanIpIntegrationTest.java:77`, kiểm "không có email" bằng `Thread.sleep(300)` là kiểm phủ định dựa vào thời gian; ổn vì đã kiểm `timTheoEmail` không được gọi và không có dòng mới, nhưng có thể bỏ sleep và dựa vào hai kiểm tra đó.

## Strengths
- Thứ tự đúng chỗ quan trọng nhất: `kiemTraIp` chạy trước `timTheoEmail`, test khẳng định bằng spy (`never()` khi đang chặn, đúng `times(10)` khi 30 yêu cầu song song), và so status, body, header của ba loại email giống hệt nhau. Đây là điều giữ cho 429 không lộ tài khoản.
- Mở rộng `CauGiuLuot.sql` bằng một tham số tên cột thay vì chép câu SQL mới; ba nơi gọi cũ chỉ đổi một dòng.
- Giữ lượt và ghi nhật ký chạy ngoài transaction của luồng 0010, nên dòng `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` đứng trước `AUTH_YEU_CAU_DAT_LAI_MAT_KHAU` và còn lại khi phần sau lỗi; test so thứ tự theo `ma_log` như spec yêu cầu.
- Test cửa sổ trượt phủ đúng biên 60 phút và 59 phút 59 giây, cùng ca hết chặn đếm lại từ 1.
- Lỗi DB ở bước giữ lượt đi thẳng ra ngoài, không bị nuốt (unit test `QuenMatKhauServiceIpTest` với `verifyNoInteractions`).
- Frontend chỉ thêm một nhánh theo `errorCode` trong `messageFor`, test phủ cả `retryAfter` 0 và thiếu; test form khẳng định giữ email, nút bật và không chuyển sang trạng thái "đã gửi".

## Test coverage
Phủ tốt: AC-1 (10 lần 200, lần 11 là 429, 400 không tính lượt kể cả khi đang chặn), AC-2 và AC-3 (ba loại email cùng response, không chạm bảng tài khoản, không tạo dòng, không email, không nhật ký, không kéo dài chặn), AC-5 (cửa sổ), AC-6 (song song), AC-7 (IPv4 riêng, IPv6 `/64` chung), AC-9 và AC-10 (nhật ký đúng thứ tự, log không chứa email), AC-11 (unit test), AC-12 (repository và service dọn), AC-13 (Vitest cho câu báo và form), AC-14 (openapi sinh lại có 429 kèm `Retry-After`). Mọi lớp test gọi endpoint đều kế thừa `QuenMatKhauTestBase` nên bảng IP được xóa ở `@BeforeEach`, tránh test chặn nhau khi chạy chung `127.0.0.1`. Còn thiếu: nhánh lỗi riêng của job dọn cho bảng IP, `X-Forwarded-For` giả khi cờ tắt trên endpoint này, đếm qua nhánh `Tạm khóa` và `GIOI_HAN_CHUNG`, và nhánh kết quả rỗng của `GioiHanIpQuenMatKhauService.giuLuot`.
