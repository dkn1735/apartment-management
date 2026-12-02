# Verify: Tra cứu thông báo phí · spec 0025 · updated 2026-12-02
_Steps derived from spec 0025 acceptance criteria (backend part). `/check verify` runs these; `/test` locks the durable ones. Seed: `A-0101` kỳ 2026-03 đã thanh toán, `A-0101` kỳ 2026-04 đã thu 300000, `A-0201` kỳ 2026-03 gửi thất bại chưa thu, `A-0201` kỳ 2026-04 bản nháp._

## UI / manual
- [x] Mở `/swagger-ui.html` (dev, profile `seed`), đăng nhập kế toán `0900000004`, gọi `GET /api/v1/billing-notices?trangThaiThanhToan=Nợ đọng` → `totalItems` 2 (`A-0101/2026-04`, `A-0201/2026-03`), `trangThaiThanhToan` là `Nợ đọng`, `soNgayQuaHan` là số nguyên → AC-1, AC-3, AC-6
- [x] Đăng nhập kế toán `0900000004`: thanh bên hiện `Thông báo phí` và `Tính phí kỳ`; tô sáng đúng một mục theo `href` dài nhất khớp (`/thong-bao-phi/TBP...` tô `Thông báo phí`, `/thong-bao-phi/tinh-phi` tô `Tính phí kỳ`); BQT `0900000006` thấy `Thông báo phí` và `Phí của tôi`, bị chặn ở `/thong-bao-phi/tinh-phi`; cư dân `0900000007` chỉ thấy `Phí của tôi`, bị chặn ở `/thong-bao-phi` → AC-14
- [x] `/thong-bao-phi`: kế toán thấy nút `Tính phí kỳ`, BQT không thấy; không gọi `GET .../calculate/check`; dải tổng hợp đúng 4 thông báo (`Dư nợ 1.512.000 ₫`); lọc `Nợ đọng`, sắp `duNoConLai,desc`, rỗng `?q=ZZZZ` (`Không có thông báo phí phù hợp`) ghi lên URL và cập nhật bảng; nhãn quá hạn kèm chữ (`Nợ đọng · quá 201 ngày`); `?ky=abc` báo lỗi ở ô kỳ, không gọi API và không treo skeleton → AC-15, AC-20
- [x] `/thong-bao-phi/tinh-phi`: giữ nguyên ô kỳ, khối kiểm tra dữ liệu, nút tính phí, bảng kỳ và có link `Quay lại thông báo phí`; `?ky=abc` báo lỗi ở ô kỳ, tắt nút tính phí và không treo skeleton → AC-16, AC-20
- [x] `/thong-bao-phi/[maThongBaoPhi]` (kế toán và BQT): hiện ngày phát hành, đã thu, dư nợ, `Quá hạn ... ngày`, người tính, bảng `Lịch sử nộp` đủ 7 cột (`A-0101/2026-04` có đủ giao dịch `Thất bại` và `Thành công`, `A-0201/2026-04` hiện `Chưa có giao dịch nộp tiền`, mã không tồn tại hiện `Không tìm thấy thông báo phí`) → AC-17
- [x] `/phi-cua-toi`: người hai vai trò `0900000006` và cư dân `0900000007` luôn gửi `cuaToi=true`, hiện dải `Còn nợ ...` và bảng 7 cột có link tới chi tiết; lọc kỳ không có dữ liệu hiện `Chưa có thông báo phí nào`; `?ky=abc` không treo skeleton; cư dân chưa có căn hộ (`0900000099`) hiện `Bạn chưa có căn hộ đang cư trú` và không gọi API → AC-18, AC-20
- [x] `/phi-cua-toi/[maThongBaoPhi]`: gọi với `cuaToi=true`, ẩn người tính, bảng `Lịch sử nộp` chỉ 5 cột và ẩn giao dịch `Thất bại` (`0900000006` chỉ thấy `Thành công`, `0900000007` thấy `Đang xác minh`); thông báo căn khác hoặc bản nháp trả 404 `Không tìm thấy thông báo phí` → AC-19
- [x] Lỗi 400 bộ lọc (`?q=<21 ký tự>` trên `/thong-bao-phi`, `?trangThaiThanhToan=Sai` trên `/phi-cua-toi`) gắn `aria-invalid="true"` và `aria-describedby` với thông báo lỗi của ô tương ứng, kèm `QueryErrorState` có nút `Thử lại` → AC-20

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, gồm `PhanQuyenCoverageTest` và `TraCuuThongBaoPhiIntegrationTest`; `git diff docs/api/openapi.json` chỉ còn trường mới sau khi commit → AC-13
- [x] `GET /billing-notices/summary` (kế toán, không lọc) → `soThongBao` 4, `tongDuNo` 1512000; với `trangThaiThanhToan=Nợ đọng` → `tongDuNo` 908000 → AC-5
- [x] Nợ đọng đúng biên: `Clock` ở 2026-05-15 thì `A-0101/2026-04` chưa nợ đọng, ở 2026-05-16 nợ đọng với `soNgayQuaHan` 1; bản nháp quá hạn và dư nợ 0 không bao giờ nợ đọng → AC-6
- [x] `trangThaiThanhToan=Chưa thanh toán` chỉ trả `A-0201/2026-04` (không lẫn nợ đọng); `totalItems` khớp số dòng ở mỗi tổ hợp lọc → AC-3
- [x] `sort=duNoConLai,desc&size=2` trang 1 và 2 → bốn dòng không lặp, không mất, thứ tự `A-0201/2026-04`, `A-0201/2026-03`, `A-0101/2026-04`, `A-0101/2026-03` → AC-4
- [x] `?page=0&size=500&sort=x&kyTinhPhi=abc&trangThaiPhatHanh=Sai&trangThaiThanhToan=Sai&q=<21 ký tự>&cuaToi=maybe` → 400 `VALIDATION_FAILED`, `errors[].field` đúng thứ tự `page, size, sort, kyTinhPhi, trangThaiPhatHanh, trangThaiThanhToan, q, cuaToi` → AC-2
- [x] Chi tiết `A-0101/2026-04` với kế toán → `lichSuNop` hai giao dịch theo thời gian (`Thất bại` trước, `Thành công` sau), có `hoTenNguoiNop`, `ketQuaDoiSoat`, `ngayPhatHanh` 2026-05-01 → AC-7, AC-8
- [x] Chi tiết thông báo không tồn tại, mã sai dạng, hay ngoài phạm vi → cùng một 404 `NOT_FOUND` → AC-7
- [x] Cư dân `0900000007`: danh sách chỉ có `A-0201/2026-03`; chi tiết của nó có một giao dịch `Đang xác minh`, `hoTenKeToan`, `maCuDan`, `hoTenNguoiNop`, `ketQuaDoiSoat` đều `null`; chi tiết `A-0201/2026-04` (bản nháp) và `A-0101` → 404; `trangThaiPhatHanh=Bản nháp` hay `maToaNha=B` → trang rỗng 200 → AC-9, AC-10
- [x] Cư dân không có căn đang cư trú hôm nay → trang rỗng, số tổng 0, chi tiết 404 → AC-10
- [x] `0900000006` không gửi `cuaToi` → 4 thông báo gồm bản nháp, chi tiết đủ trường; gửi `cuaToi=true` → 2 thông báo của `A-0101`, chi tiết `null` các trường nội bộ, chi tiết `A-0201` 404 → AC-11
- [x] Kế toán `0900000004` gửi `cuaToi=true` → trang rỗng, số tổng 0, chi tiết 404 → AC-11
- [x] BQL `0900000002`, kỹ thuật `0900000003`, bảo vệ `0900000005` gọi cả ba endpoint → 403; BQT gọi `.../calculate` → 403 → AC-13
- [x] Bất biến tiền của seed: `so_tien_da_thu` bằng tổng giao dịch `Thành công`, `du_no_con_lai = tong_tien_phai_thu - so_tien_da_thu`; tính phí kỳ 2026-06 của 0024 vẫn chạy → AC-12

## Acceptance-criteria coverage
- AC-1, AC-3, AC-4, AC-6 covered by steps 1, 4, 5, 6 · AC-2 · step 7 · AC-5 · step 3 · AC-7, AC-8 · steps 8, 9 · AC-9, AC-10 · steps 10, 11 · AC-11 · steps 12, 13 · AC-12 · step 15 · AC-13 · steps 2, 14
- AC-14 đến AC-20 (giao diện) đã kiểm chứng chạy thật qua Playwright ở mục UI / manual (7 bước UI phía trên).
