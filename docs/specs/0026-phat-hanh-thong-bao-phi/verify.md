# Verify: Phát hành thông báo phí hàng loạt · spec 0026 · updated 2026-12-02
_Steps derived from spec 0026 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones. Phần backend đã có test tự động ở `PhatHanhIntegrationTest`, `PhatHanhSoCauIntegrationTest`, `GuiThuBaoPhiJobIntegrationTest`; các bước dưới là kiểm bằng tay hoặc bằng lệnh trên môi trường thật._

## UI / manual
- [x] Đăng nhập kế toán `0900000004`, mở `/thong-bao-phi/tinh-phi`, chọn kỳ và chọn một tòa ở ô `Tòa nhà` → URL cập nhật `?toa=`, số liệu kiểm tra đổi theo tòa; mở hộp thoại phát hành, nhập ngày rồi đổi kỳ hoặc tòa → hộp thoại tự đóng và xóa giá trị đã nhập → AC-20
- [x] Kỳ không có bản nháp (`soBanNhap = 0`) → nút `Phát hành 0 thông báo kỳ MM/yyyy` bị tắt kèm dòng `Không có bản nháp nào để phát hành` → AC-20
- [x] Kỳ có bản nháp quá hạn (`soHanDaQua > 0`) và căn không có người nhận (`soKhongNguoiNhan > 0`) → mở hộp thoại phát hành thấy cảnh báo căn không người nhận, ô `Hạn thanh toán mới` bắt buộc; bỏ trống hoặc nhập sai hạn → lỗi gắn vào ô qua `aria-describedby`; chọn hạn hợp lệ và bấm xác nhận → nút tắt hiện `Đang phát hành...`, xong thì đóng hộp thoại, trả focus về nút mở, báo kết quả qua `aria-live` và làm mới số liệu cùng bảng thông báo → AC-20, AC-23
- [x] Khối `Tiến độ gửi thông báo` hiện đúng chuỗi `Chờ gửi ... · Đã gửi ... · Thất bại ... · Bỏ qua ...`; khi `soDangGui > 0` tự làm mới mỗi 5 giây và dừng khi về 0; khi `soGuiThatBai > 0` có link sang `/thong-bao-phi?ky=K&trangThaiPhatHanh=Gửi thông báo thất bại`; khi `soThatBaiKhongNguoiNhan > 0` hiện câu cần báo cách khác; bấm `Gửi lại {n} thông báo thất bại` mở hộp thoại xác nhận, nút xác nhận tắt khi đang chạy và báo kết quả qua `aria-live` (khi `soGuiLaiDuoc = 0` nút bị tắt) → AC-21, AC-23
- [x] Mở `/thong-bao-phi/[maThongBaoPhi]` với Kế toán → thông tin chung có `Người phát hành`, `Lúc phát hành`; mục `Gửi thông báo` có bảng `Lần gửi | Cư dân | Trạng thái | Lúc xử lý` (rỗng hiện `Chưa gửi thông báo nào`) và nút `Gửi lại thông báo` (tắt kèm `Đang gửi, vui lòng chờ` khi có thư `Chờ gửi`; lỗi 422 `THONGBAOPHI_KHONG_NGUOI_NHAN` hiện cạnh nút gắn `aria-describedby`; thành công làm mới và báo `aria-live`) → AC-22, AC-23
- [x] Mở `/thong-bao-phi/[maThongBaoPhi]` với BQT → thấy bảng `Gửi thông báo`, không thấy nút `Gửi lại thông báo`; mở `/phi-cua-toi/[maThongBaoPhi]` với Cư dân → không thấy `Người phát hành`, `Lúc phát hành` và không thấy mục `Gửi thông báo` → AC-22
- [x] Điều hướng bằng bàn phím (Tab, Enter, Esc) qua ô chọn tòa, hộp thoại phát hành, hộp thoại gửi lại và nút gửi lại chi tiết; trạng thái thư hiện bằng chữ kèm badge; kiểm tra `Skeleton` khi tải và `QueryErrorState` có nút Thử lại khi API lỗi → AC-23

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` có bốn endpoint mới (`/publish`, `/publish/check`, `/resend`, `/{id}/resend`) → AC-19
- [x] Đăng nhập kế toán `0900000004`, `GET /api/v1/billing-notices/publish/check?kyTinhPhi=2026-04` → 200, `soBanNhap = 1` (A-0201, bản nháp mẫu), `soHanDaQua = 1` (hạn 2026-05-15 đã qua), `soNguoiNhan > 0` → AC-10
- [x] Cùng request trên với tài khoản BQL `0900000002` và cư dân → 403 → AC-1
- [x] `POST /api/v1/billing-notices/publish` body `{ "kyTinhPhi": "2026-04" }` (không có `hanThanhToan`) → 422 `THONGBAOPHI_HAN_DA_QUA`, DB không đổi → AC-3
- [x] Cùng request với `"hanThanhToan": "<ngày sau hôm nay, trong 90 ngày>"` → 200, `soPhatHanh = 1`; mở Mailpit `http://localhost:8025`, thấy email "Thông báo phí kỳ 04/2026 căn hộ A-0201" có số tiền `604.000 đ`, hạn và link `/phi-cua-toi/TBP...` → AC-4, AC-5, AC-12, AC-14. Lưu ý: bước này đổi dữ liệu mẫu của DB dev, không hoàn tác được ở lát này
- [x] Lặp lại request phát hành → 200, mọi số đếm 0, `phatHanhLuc = null`, Mailpit không có thư thứ hai → AC-7
- [x] `psql`: `SELECT count(*) FROM nhat_ky_he_thong WHERE loai_thao_tac = 'THONGBAOPHI_PHAT_HANH'` tăng đúng 1, cột `chi_tiet` không có email, mã cư dân hay tiền từng căn → AC-8
- [x] Dừng backend ngay sau khi phát hành (khi `thu_bao_phi` còn `'Chờ gửi'`), chạy lại backend → trong khoảng `chu-ky` (mặc định 1 phút) thư được gửi tiếp, không mất → AC-11, AC-12
- [x] Tắt Mailpit (`docker compose stop mailpit`), phát hành một bản nháp mới → thư thành `'Thất bại'`, `loi` là tên lớp lỗi (không có địa chỉ email), thông báo thành `'Gửi thông báo thất bại'`; bật lại Mailpit, `POST /resend` body `{ "kyTinhPhi": "2026-04" }` → `soGuiLai = 1`, thư `lan_gui = 2` thành `'Đã gửi'`, thông báo về `'Đã phát hành'` → AC-13, AC-15
- [x] `POST /api/v1/billing-notices/{id}/resend` với bản nháp → 422 `THONGBAOPHI_CHUA_PHAT_HANH`; thông báo đang có thư chờ → 409 `THONGBAOPHI_DANG_GUI`; căn không có cư dân hoạt động → 422 `THONGBAOPHI_KHONG_NGUOI_NHAN`; mã không tồn tại → 404 → AC-16
- [x] `GET /api/v1/billing-notices/{id}` bằng kế toán → có `phatHanhLuc`, `hoTenKeToanPhatHanh`, `guiThu` (không có email); bằng cư dân với `?cuaToi=true` → `guiThu = []`, `hoTenKeToanPhatHanh = null` → AC-17
- [x] `psql`: `SELECT trang_thai_phat_hanh, phat_hanh_luc, ma_ke_toan_phat_hanh FROM thong_bao_phi` → ba thông báo mẫu đã phát hành có `phat_hanh_luc` là 08:00 giờ Việt Nam (01:00 UTC) và `ma_ke_toan_phat_hanh`; bản nháp không có cả hai → AC-18
- [x] Phát hành lô vài nghìn căn (test `PhatHanhSoCauIntegrationTest`) → số câu `JdbcClient.sql` bằng lô 3 căn → AC-9
- [x] Hai request phát hành đồng thời (test `haiPhatHanhCungLucChiPhatHanhMotLan`) → tổng `soPhatHanh` bằng số bản nháp, không thư trùng → AC-4, AC-7
- [x] `cd frontend && pnpm gen:api && pnpm test && pnpm typecheck && pnpm lint && pnpm format:check && pnpm build` → xanh, không lỗi kiểu, không lỗi a11y, không dùng màu thô → AC-19, AC-23

## Value sourcing
- [x] `homNay`/`bayGio`: đặt `Clock` sang ngày khác (test dùng `MutableClock`) → `ngay_phat_hanh` và hạn quá khứ đổi theo, không theo giờ máy → AC-3, AC-4
- [x] Người nhận: cư dân có tài khoản `'Tạm khóa'` không nhận thư; hồ sơ cư trú hết hạn trước `homNay` không nhận thư → AC-6
- [x] `lan_gui`: 1 khi phát hành, `max + 1` khi gửi lại → AC-15, AC-16
- [x] Link trong email chỉ dựng từ `APP_PUBLIC_URL`, đổi giá trị này thì link đổi theo → AC-14
- [x] Danh sách tòa ở ô chọn `Tòa nhà` trên `/thong-bao-phi/tinh-phi` lấy từ `GET /api/v1/buildings`; đổi `ky` hoặc `toa` thì `publish/check`, `publish` và `resend` đều dùng đúng bộ lọc đó → AC-20, AC-21
- [x] Bốn mã lỗi mới (`THONGBAOPHI_HAN_DA_QUA`, `THONGBAOPHI_CHUA_PHAT_HANH`, `THONGBAOPHI_DANG_GUI`, `THONGBAOPHI_KHONG_NGUOI_NHAN`) ưu tiên hiện `message` từ server (kèm số lượng và hạn sớm nhất), có câu dự phòng khi `message` rỗng → AC-23

## Acceptance-criteria coverage
- AC-1 … bước 403 và 400 · AC-2 … test happy path (bản nháp có `ghi_chu` vẫn phát hành) · AC-3 … bước 422 và hạn mới · AC-4, AC-5, AC-6 … bước phát hành và người nhận · AC-7 … bước lặp lại và đồng thời · AC-8 … bước nhật ký · AC-9 … test số câu SQL · AC-10 … bước `publish/check` · AC-11 … bước khởi động lại · AC-12, AC-13 … bước gửi thất bại và gửi lại · AC-14 … nội dung email trong Mailpit · AC-15, AC-16 … bước gửi lại · AC-17 … bước chi tiết · AC-18 … bước `psql` migration · AC-19 … `mvnw verify` và `pnpm gen:api` · AC-20 … bước chọn tòa và hộp thoại phát hành trên `/thong-bao-phi/tinh-phi` · AC-21 … bước khối tiến độ gửi và gửi lại theo lô · AC-22 … bước chi tiết nhân viên, BQT và cư dân · AC-23 … bước 4 mã lỗi mới, bàn phím, WCAG AA và bộ lệnh kiểm tra frontend
