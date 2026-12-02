# Verify: Biểu phí dịch vụ · spec 0023 · updated 2026-12-02
_Steps derived from spec 0023 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones. Backend và giao diện (AC-13 đến AC-15) đã chạy thật ngày 2026-12-02._

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` có bốn endpoint `/service-tariffs`, `git diff --exit-code docs/api/openapi.json` sạch sau lần chạy thứ hai → AC-12
- [x] `SchemaMigrationTest` → V26 có đủ CHECK, index `uq_bieu_phi_khoan_ngay`, bảng `bac_gia_bieu_phi`; chèn tay sai từng điều bị từ chối; hai bản `'Đã ban hành'` cùng khoản cùng ngày bị chặn kể cả `loai_phuong_tien` NULL → AC-1, AC-2
- [x] `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, `NhatKyTraCuuIntegrationTest` → xanh với hai mã nhật ký mới → AC-11, AC-12
- [x] `BieuPhiSoCauSqlIntegrationTest` → danh mục đúng 3 câu SQL, lịch sử đúng 5 câu, không đổi khi số phiên bản tăng → AC-3, AC-4

## API / manual
- [x] Đăng nhập kế toán `0900000004`, `POST /api/v1/service-tariffs` `{khoan:"GUI_XE_MAY", thangHieuLuc:<tháng sau>, donGia:120000}` → 201, `donGia` in `120000` (không `.00`), `trangThai` `Sắp áp dụng`, `coTheHuy` true → AC-5, AC-3
- [x] Ban hành `DIEN` ba bậc cho tháng hiện tại → 201 `Đang áp dụng`; `GET /service-tariffs` thấy `dangApDung.bacGia[].tuMuc` = 0, 50, 100 → AC-3, AC-6
- [x] Ban hành lại cùng khoản cùng tháng → 409 `BIEUPHI_TRUNG_THANG`, mục lỗi trên `thangHieuLuc`; tháng trước tháng hiện tại → 422 `BIEUPHI_THANG_DA_QUA` → AC-5
- [x] Gửi hai `POST` giống nhau cùng lúc → đúng một 201 và một 409, không có dòng `bac_gia_bieu_phi` mồ côi → AC-7
- [x] Body rỗng, hỏng, mảng, số → 400 `VALIDATION_FAILED` với `errors` rỗng; kế toán bị gỡ dòng `ke_toan` thì 403 trước 400 → AC-5, AC-6
- [x] `POST /{id}/cancel` bản tháng hiện tại → 200 `Đã hủy`, bản liền trước áp dụng lại; hủy lần hai → 409 `BIEUPHI_DA_HUY`; bản tháng trước → 409 `BIEUPHI_DA_KHOA`; thiếu lý do → 400; mã lạ → 404 → AC-8, AC-9
- [x] Đổi `Clock` sang tháng sau thì bản vừa hủy được trở thành 409 `BIEUPHI_DA_KHOA` → AC-8
- [x] `GET /service-tariffs` bằng BQT `0900000006` và cư dân `0900000007` → 200, các trường người thực hiện và lý do hủy là `null`, không thấy bản đã hủy; kỹ thuật, bảo vệ, Admin → 403 → AC-3
- [x] `GET /service-tariffs/history?khoan=gui_xe_may&page=1&size=10` bằng kế toán, BQL → 200, mới nhất trước, có bản đã hủy; BQT, cư dân → 403; `khoan=XE_TAI` → 400 gộp lỗi với `page`, `size` → AC-4
- [x] `BieuPhiApDungService.choThang` cho tháng trước, tháng này, tháng sau trả đúng phiên bản; xe đạp giá 0 có trong map, khoản chưa cấu hình vắng → AC-10
- [x] Mỗi lần ban hành và hủy có đúng một dòng nhật ký `BIEUPHI_BAN_HANH` hoặc `BIEUPHI_HUY` với đối tượng `BieuPhi:BP...`, chi tiết không có trường `null`; request lỗi không ghi nhật ký → AC-11
- [x] Bật profile `seed`: `choThang(2026-06)` đủ bảy khoản đúng giá mẫu, `choThang(2027-01)` phí quản lý 9.000, đúng một dòng `Đã hủy` đủ ba cột hủy, `ban_hanh_luc` cố định, chạy lại seed không thêm dòng → AC-12

## UI / manual
- [x] Mở `/bieu-phi` với tài khoản Kế toán, BQL, BQT, Cư dân → đủ 3 nhóm (Phí quản lý, Phí gửi xe 4 loại, Điện và Nước kèm bảng bậc có cột `Từ` chú thích `trên mức`, `Đến` hoặc `Trở lên`, giá phẳng 1 bậc hiện `Mọi mức`), đơn vị suy từ `khoan` (`đ/m²/tháng`, `đ/xe/tháng`, `đ/kWh`, `đ/m³`), khoản chưa cấu hình hiện `Chưa cấu hình` (riêng Kế toán có thêm cảnh báo thiếu giá) → AC-13
- [x] Mở `/bieu-phi` với Kế toán → thấy nút `Ban hành biểu phí`, liên kết `Đổi giá`, nút `Hủy` theo `coTheHuy`, tab `Lịch sử ban hành`; BQL chỉ thấy thêm tab lịch sử; BQT và Cư dân chỉ thấy danh mục và không thấy nút hay tab thao tác; Kỹ thuật, Bảo vệ, Admin bị chặn → AC-13, AC-14
- [x] Trên `/bieu-phi`, bấm `Hủy` một phiên bản còn hiệu lực hủy, nhập lý do và xác nhận → gọi `POST /cancel`, hiện toast thành công và tải lại; nếu nhận 409 `BIEUPHI_DA_HUY` hoặc `BIEUPHI_DA_KHOA` thì hộp thoại đóng, hiện toast lỗi và tải lại → AC-14
- [x] Chuyển tab `Lịch sử ban hành` trên `/bieu-phi`, lọc theo khoản và chuyển trang → URL cập nhật `tab=lich-su`, `khoan`, `page`, hiển thị nhãn trạng thái `StatusBadge`, người ban hành, thời điểm giờ Việt Nam (`dd/MM/yyyy HH:mm`) và lý do hủy → AC-14
- [x] Mở `/bieu-phi/ban-hanh` (và từ liên kết `Đổi giá` có `?khoan=...`) → ô tháng lấy `min`, `max` và giá trị mặc định từ `thangHienTai` của `GET /service-tariffs`; đổi khoản tự động đổi giữa ô đơn giá và trình nhập bậc (1 đến 10 bậc, tự điền từ bản mới nhất); lỗi `bacGia[i].denMuc`, 409 `BIEUPHI_TRUNG_THANG`, 422 `BIEUPHI_THANG_DA_QUA` gắn đúng ô qua `aria-describedby`; gửi thành công báo toast và quay về `/bieu-phi` → AC-15

## Value sourcing (mỗi dòng của bảng spec)
- [x] `homNay`, `thangHienTai`, `bayGio` lấy từ `Clock`: đặt giờ 2040-07-01 00:30 giờ Việt Nam thì tháng hiện tại là 2040-07 (không phải 2040-06 theo UTC) → Value sourcing: Clock
- [x] `ma_bieu_phi` do sequence sinh qua `RETURNING`; mã trả về dạng `BP` cộng 8 chữ số → Value sourcing: ban hành
- [x] `loai_dich_vu`, `loai_phuong_tien`, `ten_bieu_phi`, `don_vi_tinh` suy từ `khoan`: gửi `gui_xe_may` (chữ thường, có khoảng trắng) vẫn ra `Xe máy`, `xe` → Value sourcing: ban hành
- [x] `ngay_hieu_luc` = ngày 1 của `thangHieuLuc` → Value sourcing: ban hành
- [x] `thu_tu` của bậc = vị trí trong mảng cộng 1; `tuMuc` = `denMuc` của bậc liền trước, 0 ở bậc 1 → Value sourcing: ban hành, xem
- [x] `ma_ke_toan_cau_hinh`, `ma_ke_toan_huy` là mã `KT...` của người gọi, không nhận từ body → Value sourcing: ban hành, hủy
- [x] `hoTenNguoiBanHanh`, `hoTenNguoiHuy` đọc theo lô; mã không tìm được họ tên thì họ tên `null`, mã vẫn trả; ngoài góc nhìn kế toán, BQL thì luôn `null` → Value sourcing: xem
- [x] `dangApDung` và `choThang` thấy cùng một giá cho cùng tháng → Value sourcing: xem danh mục, tính năng 27
- [x] `thangHienTai` của `GET /service-tariffs` là nguồn cho `min`, `max` và mặc định ô tháng trên `/bieu-phi/ban-hanh` (không dùng giờ máy trình duyệt) → Value sourcing: UI ban hành
- [x] Giá trị điền sẵn trên `/bieu-phi/ban-hanh` lấy từ bản cuối `sapApDung` hoặc `dangApDung` của khoản đã chọn → Value sourcing: UI ban hành
- [x] Nhãn tiền và hậu tố đơn vị (`đ/m²/tháng`, `đ/xe/tháng`, `đ/kWh`, `đ/m³`) định dạng kiểu Việt Nam và suy từ `khoan` → Value sourcing: UI

## Acceptance-criteria coverage
- AC-1, AC-2 covered by `SchemaMigrationTest` · AC-3 by `BieuPhiIntegrationTest`, `BieuPhiSoCauSqlIntegrationTest`, `HienThiBieuPhiTest` · AC-4 by `BieuPhiIntegrationTest.lichSu...`
- AC-5, AC-6 by `BieuPhiIntegrationTest`, `NhapLieuBieuPhiTest`, `BanHanhBieuPhiServiceTest` · AC-7 by `haiRequestCungKhoanCungThang...`
- AC-8, AC-9 by `huyTheoRanhGioiThangHienTai`, `doiClockSangThangSau...` · AC-10 by `choThangTraDungPhienBan...`
- AC-11 by `BieuPhiIntegrationTest`, `NhatKyTraCuuIntegrationTest` · AC-12 by `BieuPhiSeedIntegrationTest`, `SchemaMigrationTest`
- AC-13, AC-14 covered by `bieu-phi-view.test.tsx`, `menu.test.ts` · AC-15 by `ban-hanh-bieu-phi-view.test.tsx`, `use-api-form.test.tsx`, `error-messages.test.ts`, `bieu-phi.test.ts`
