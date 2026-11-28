# Verify: ghi & sửa chỉ số hằng tháng (backend) · spec 0018 · updated 2026-11-28

_Steps derived from spec 0018 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

Chuẩn bị: `docker compose up -d`, chạy backend với `SPRING_PROFILES_ACTIVE=dev,seed`, đăng nhập bằng tài khoản seed (kỹ thuật `0900000003`, BQL `0900000002`, kế toán `0900000004`).

## API / manual

- [x] `GET /api/v1/meters/{SEED-DH-004}/readings/previous` trên database vừa seed → `chiSoKyTruoc` là số của tháng liền trước, `mucSoSanh` 9, `banGhiKyHienTai` null, `dongHo` đủ trường → AC-2, AC-13
- [x] Đồng hồ chưa có lịch sử → `chiSoKyTruoc` bằng `chiSoBanDau`, `kyTruoc` null, `mucSoSanh` null → AC-2
- [x] Kỳ trước còn chờ xác minh → `chiSoKyTruoc` lấy bản ghi đã ghi nhận cũ hơn → AC-2, AC-3
- [x] Đồng hồ thay thế mới → `chiSoKyTruoc` là `chiSoBanDau` của chính nó → AC-2
- [x] `POST /api/v1/meter-readings` số bình thường → 201 `'Đã ghi nhận'`, `luongTieuThu` đúng, `hoTenNguoiGhi` là kỹ thuật viên gọi → AC-3, AC-6
- [x] Gửi lại cùng đồng hồ cùng kỳ → 409 `CHISO_DA_GHI_KY_NAY` → AC-5
- [x] Số nhỏ hơn kỳ trước, không cờ → 422 `CHISO_CHI_SO_GIAM`, không có dòng mới; có cờ thiếu ghi chú → 400; có cờ và ghi chú → 201 chờ xác minh, `luongTieuThu` null → AC-4, AC-5
- [x] Đồng hồ có trung bình `10,33` ghi tiêu thụ 31 → 422 `CHISO_TANG_BAT_THUONG`, câu in `(10,33)`; tiêu thụ 30,99 → 201 bình thường; xác nhận 31 → `tangBatThuong` true → AC-5
- [x] Trung bình bằng 0 hoặc không có lịch sử, ghi số rất lớn → không cảnh báo → AC-5
- [x] Body `{}` → 400 `VALIDATION_FAILED`, lỗi theo thứ tự `maDongHo`, `kyGhiChiSo`, `chiSoHienTai`; body là mảng → 400 `MALFORMED_REQUEST` không có `errors` (đúng AC-4, mã chung của `GlobalExceptionHandler`) → AC-4
- [x] `Clock` ở `2026-11-30T17:30Z`, gửi `kyGhiChiSo` `2026-11` → 422 `CHISO_SAI_KY`, câu in `12/2026` (chỉ chạy được trong test có `MutableClock`) → AC-5
- [x] Đồng hồ đã ngừng: `POST` và `PUT` → 409 `CHISO_DONG_HO_DA_NGUNG` → AC-5, AC-8
- [x] `PUT /api/v1/meter-readings/{readingId}` bằng BQL kèm lý do → 200, `hoTenNguoiSua` là BQL, `thoiGianGhi`, người ghi, `chiSoKyTruoc` không đổi; nhật ký `CHISO_SUA_CHI_SO` có cũ mới → AC-7, AC-9, AC-12
- [x] `PUT` gửi đúng giá trị đang lưu (kể cả bản ghi bất thường) → 200, không thêm nhật ký, lý do không lưu → AC-8
- [x] `PUT` đổi bản ghi chờ thành số lớn hơn kỳ trước → đã ghi nhận; đổi ngược lại → chờ xác minh; vắng `ghiChu` → ghi chú bị xóa → AC-9
- [x] `PUT` bản ghi kỳ trước → 422 `CHISO_HET_KY_SUA`; bản ghi đồng hồ lỗi → 409 `CHISO_BAN_GHI_KHONG_SUA_DUOC`; mã sai → 404 → AC-7, AC-8
- [x] BQL gọi `POST` → 403; kế toán gọi cả ba → 403; người mất dòng `nhan_vien_ky_thuat` gọi `POST` → 403 → AC-11
- [x] `GET /api/v1/meters?tinhTrangKy=Đã ghi&tinhTrangKy=Chờ xác minh` → cả hai nhóm; một giá trị vẫn chạy → AC-10
- [x] Nhật ký `CHISO_GHI_CHI_SO` có đối tượng `BanGhiChiSo:<mã>`, trường null ẩn; request thất bại không ghi → AC-12

## Value sourcing

- [x] `kyHienTai`, `thoiGianGhi`, `suaLuc` theo bean `Clock` và múi giờ Việt Nam (đổi giờ test, kết quả đổi theo)
- [x] `maBanGhi` dạng `BG` cộng 8 chữ số từ sequence
- [x] `ma_nv_ky_thuat` là mã của người gọi; không có dòng thì 403
- [x] Quyền sửa: chỉ cần dòng kỹ thuật hoặc dòng BQL
- [x] `ma_nguoi_sua` là mã người dùng của người gọi `PUT`
- [x] `chi_so_ky_truoc` lúc ghi đọc dưới khóa; lúc sửa phân loại bằng cột đang lưu
- [x] `mucSoSanh` là trung bình tối đa 3 kỳ đã ghi nhận trước kỳ hiện tại, không tính bản ghi đang sửa
- [x] Câu 422 in số kiểu Việt Nam (`1.234,5`)
- [x] `dongHo`, `banGhiKyHienTai`, `hoTenNguoiGhi`, `hoTenNguoiSua` đúng người và đúng đồng hồ

## Commands

- [x] `cd backend && mvnw.cmd verify` → xanh, `SchemaMigrationTest` từ chối từng dòng vi phạm CHECK, `PhanQuyenCoverageTest` xanh, `openapi.json` không đổi thêm → AC-1, AC-13
- [x] Trên database dev đã có dữ liệu, khởi động với `dev,seed` → `V22` áp được, không cần tạo lại database → AC-1
- [x] `cd frontend && pnpm gen:api && pnpm typecheck && pnpm build` → xanh → AC-10

## Acceptance-criteria coverage

- AC-1: Commands · AC-2, AC-3, AC-4, AC-5, AC-6: API · AC-7, AC-8, AC-9: các bước `PUT` · AC-10: `tinhTrangKy` · AC-11, AC-12: quyền và nhật ký · AC-13: seed và Commands
- AC-14 đến AC-19: UI / manual và Commands bên dưới.

## UI / manual

- [x] Đăng nhập kỹ thuật (`0900000003`), mở `/chi-so/ghi` ở khung 360px → tự chọn tòa đầu tiên, không cuộn ngang, tab `Chưa ghi` hiện tối đa 20 thẻ, bấm `Tải thêm` tải trang kế, chuyển tab `Đã ghi` thấy cả đồng hồ `Không ghi được` và nhãn tình trạng, bộ lọc và tab lưu trên URL → AC-14, AC-19
- [x] Bấm vào thẻ đồng hồ chưa ghi trên `/chi-so/ghi` → mở `/chi-so/[maDongHo]` kèm query bộ lọc, thấy kỳ `MM/yyyy`, chỉ số kỳ trước (hoặc `Chỉ số ban đầu`), không thấy `chiSoGanNhat`; nhập `1.234` → báo lỗi `Chỉ nhập số, tối đa 2 chữ số thập phân` ngay ở ô và không gửi → AC-15, AC-16
- [x] Nhập số nhỏ hơn kỳ trước hoặc lượng tiêu thụ > 3 lần mức trung bình → hiện cảnh báo gắn `aria-describedby`, bắt buộc ô ghi chú và ô đánh dấu `Tôi đã kiểm tra lại số này`; lưu xong hiện kết quả trong `role="status"` (`Chờ xác minh, chưa tính tiêu thụ` hoặc `Tăng bất thường`), nút `Đồng hồ tiếp theo` và nút `Sửa` → AC-16, AC-17, AC-19
- [x] Bấm `Bỏ qua` trên đồng hồ chưa ghi hoặc `Đồng hồ tiếp theo` sau khi lưu → mở đúng đồng hồ đứng ngay sau theo `noiLap` (giữ nguyên bộ lọc), không lặp lại đồng hồ vừa bỏ; khi hết danh sách thì quay về `/chi-so/ghi` với thông báo đã ghi hết → AC-17
- [x] Đăng nhập BQL (`0900000002`), mở `/chi-so` → thấy cột `Thao tác` có `Xem, sửa` ở đồng hồ đã ghi/chờ xác minh (không thấy `Ghi`), vào `/chi-so/[maDongHo]` sửa chỉ số bắt buộc lý do, lưu xong thấy người sửa và lý do mới; vào đồng hồ chưa ghi chỉ thấy thông báo giải thích, không có form ghi; mã đồng hồ sai trả `Không tìm thấy đồng hồ` → AC-15, AC-18
- [x] Chuyển toàn bộ trang `/chi-so/ghi`, `/chi-so/[maDongHo]` và cột thao tác `/chi-so` bằng bàn phím (Tab, Enter, phím mũi tên ở Tabs) → focus nhìn thấy rõ, mọi ô có nhãn, lỗi gắn đúng ô → AC-19

## UI Value sourcing & Commands

- [x] Kỳ hiển thị (`MM/yyyy`), `chiSoKyTruoc` (khi sửa lấy từ `banGhiKyHienTai.chiSoKyTruoc`), `mucSoSanh` đọc từ `GET /api/v1/meters/{meterId}/readings/previous`, không dùng giờ trình duyệt hay `dongHo.chiSoGanNhat` → AC-15, AC-16
- [x] `cd frontend && pnpm format:check && pnpm lint && pnpm typecheck && pnpm test && pnpm build` → xanh hoàn toàn (69 test files, 559 tests) → AC-14..AC-19
