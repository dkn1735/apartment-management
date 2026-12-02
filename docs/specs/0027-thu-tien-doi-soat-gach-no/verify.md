# Verify: Thu tiền mặt, đối soát & gạch nợ (frontend) · spec 0027 · updated 2026-12-02
_Steps derived from spec 0027 acceptance criteria (AC-20 to AC-24). `/check verify` runs these; `/test` locks the durable ones._

## UI / manual
- [x] Đăng nhập tài khoản Kế toán (`KE_TOAN`), mở menu thấy mục "Đối soát" (`/doi-soat`), mở trang thấy mặc định lọc `Đang xác minh`, ô tổng (Số giao dịch, Tổng tiền) khớp bộ lọc và bảng đủ cột (số phiếu là link tới `/doi-soat/phieu/[soPhieu]`, tham chiếu chuyển khoản không phải link) → AC-20
- [x] Thay đổi các bộ lọc trên `/doi-soat` (trạng thái, kết quả, phương thức, tòa nhà, kỳ, mã căn, số phiếu, khoảng ngày) và tải lại trang: bộ lọc vẫn giữ trên URL; bấm "Chạy đối soát" thấy vùng `aria-live` báo 4 số đếm và bảng tải lại → AC-20
- [x] Trên `/doi-soat`, kiểm tra dòng `Chờ đối soát` và `Không tìm thấy hóa đơn` không có nút Xác nhận; mở hộp thoại Xác nhận của dòng `Chênh lệch` và bấm lưu khi để trống ghi chú: báo lỗi bắt buộc; nhập ghi chú và xác nhận thành công thì bảng và ô tổng cập nhật → AC-21
- [x] Mở hộp thoại Xác nhận cho giao dịch có kết quả thay đổi so với dư nợ mới (gây lỗi 409 `THANHTOAN_KET_QUA_DA_DOI`): hộp thoại hiện cảnh báo và nút "Chạy đối soát lại" cho đúng số phiếu đó, bấm chạy lại thì bảng tải lại → AC-21
- [x] Mở hộp thoại Hủy trên dòng `Thành công` (tiền mặt): hiện cảnh báo dư nợ của thông báo phí sẽ tăng lại, bắt buộc nhập lý do trước khi hủy → AC-21
- [x] Mở `/thong-bao-phi/[maThongBaoPhi]` bằng tài khoản Kế toán cho thông báo thu được còn dư nợ > 0: thấy nút "Thu tiền mặt" dẫn sang `/doi-soat/lap-phieu?maCanHo=...&maThongBaoPhi=...` và chọn sẵn kỳ đó; tài khoản Cư dân không thấy nút này nhưng vẫn thấy `soPhieu` (không phải link) trong lịch sử nộp → AC-22, AC-23
- [x] Trên `/doi-soat/lap-phieu`, tải căn hộ, chọn người nộp, kiểm tra dòng có thể thu bằng 0 bị khóa; nhập số tiền vượt quá có thể thu hoặc để API trả lỗi `dong[i].soTien`: lỗi gắn đúng ô số tiền và `khoaYeuCau` giữ nguyên khi bấm lưu lại; lưu thành công chuyển sang `/doi-soat/phieu/[soPhieu]` → AC-22, AC-24
- [x] Trên `/doi-soat/phieu/[soPhieu]`, bấm "In phiếu" gọi `window.print()`, giao diện in ẩn khung app, menu và nút → AC-23
- [x] Thử điều hướng bằng bàn phím (Tab, Enter, Esc) và kiểm tra tài khoản không phải `KE_TOAN` (BQL, BQT, Cư dân) vào `/doi-soat`, `/doi-soat/lap-phieu`, `/doi-soat/phieu/PT00000001` bị chặn không có quyền → AC-24

## Commands
- [x] `cd frontend && pnpm format:check && pnpm lint` → thoát 0, không lỗi định dạng hay ESLint → AC-24
- [x] `cd frontend && pnpm typecheck && pnpm build` → thoát 0, build đủ route `/doi-soat`, `/doi-soat/lap-phieu`, `/doi-soat/phieu/[soPhieu]` → AC-20, AC-22, AC-23
- [x] `cd frontend && pnpm test -- --run` → toàn bộ 93 file test (bao gồm `no-raw-colors.test.ts`, `contrast.test.ts`, `error-messages.test.ts`, `menu.test.ts` và các test của `doi-soat`) đều đạt → AC-20, AC-21, AC-22, AC-23, AC-24

## Acceptance-criteria coverage
- AC-20: menu `/doi-soat`, bảng danh sách, bộ lọc URL, ô tổng, nút Chạy đối soát (`aria-live`)
- AC-21: hộp thoại Xác nhận (bắt ghi chú khi Chênh lệch, xử lý 409 chạy đối soát lại), hộp thoại Hủy (cảnh báo khi `Thành công`, lý do bắt buộc)
- AC-22: `/doi-soat/lap-phieu`, tải căn hộ, chọn người nộp, khóa kỳ có thể thu 0, tổng tiền, giữ `khoaYeuCau`, gắn lỗi `dong[i].soTien`
- AC-23: `/doi-soat/phieu/[soPhieu]` in được (`window.print()`, ẩn khung app khi in), lối tắt "Thu tiền mặt" và cột `Số phiếu` ở chi tiết thông báo phí
- AC-24: WCAG AA (bàn phím, nhãn, `aria-describedby`, không màu thô), 10 mã lỗi `THANHTOAN_*` trong `error-messages.ts`
