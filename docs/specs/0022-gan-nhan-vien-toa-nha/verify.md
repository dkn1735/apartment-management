# Verify: Gán nhân viên vào tòa nhà · spec 0022 · updated 2026-12-02
_Steps derived from spec 0022 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual
- [x] Đăng nhập Admin, mở `/tai-khoan/[ma]` của tài khoản `KY_THUAT` (`0900000003`) → thấy thẻ Tòa phụ trách, nút Lưu tắt khi chưa đổi, dùng Tab và Space tick thêm tòa B, bấm Lưu → hiện toast "Đã cập nhật tòa phụ trách" và danh sách giữ nguyên sau khi tải lại trang → AC-15, AC-17
- [x] Đăng nhập Admin, mở `/tai-khoan/[ma]` của tài khoản chỉ có `KE_TOAN` (`0900000004`) → thẻ hiện "Tài khoản này không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ nên không cần gán tòa." và không có checkbox → AC-15
- [x] Trên cùng trang tài khoản đó, thêm vai trò `BAN_QUAN_LY` rồi gỡ lại → thẻ Tòa phụ trách tự tải lại và chuyển đổi giữa có ô chọn và không cần gán tòa → AC-15
- [x] Đăng nhập `BAN_QUAN_LY` (`0900000002`), mở `/tai-khoan/[ma]` của một cư dân → không thấy thẻ Tòa phụ trách và không có request tới `/api/v1/accounts/{ma}/buildings` → AC-15
- [x] Đăng nhập `BAN_QUAN_TRI` (`0900000006`) hoặc `BAN_QUAN_LY` (`0900000002`), mở `/toa-nha/A` → thấy thẻ Nhân viên phụ trách sau bảng tầng với 4 cột (Họ tên, Vai trò tiếng Việt, Trạng thái tài khoản, Phụ trách từ `dd/MM/yyyy` giờ Việt Nam) → AC-16, AC-17
- [x] Gỡ hết BQL khỏi một tòa chỉ còn Kỹ thuật và mở `/toa-nha/<mã>` → hiện dòng nhắc "Chưa có Ban quản lý phụ trách tòa này" phía trên bảng; khi tòa chưa có nhân viên nào thì chỉ hiện "Chưa có nhân viên phụ trách" → AC-16
- [x] Đăng nhập `KY_THUAT` (`0900000003`) hoặc `KE_TOAN` (`0900000004`), mở `/toa-nha/A` → không thấy thẻ Nhân viên phụ trách và không gọi `/api/v1/buildings/A/staff` → AC-16
- [x] Đăng nhập Kỹ thuật tòa B (`0900000012`) và Kế toán (`0900000004`), mở `/ho-so` → mục tòa phụ trách hiện `B` cho Kỹ thuật tòa B và `A, B` cho Kế toán → AC-18

## Commands
- [x] `cd frontend && pnpm test` → toàn bộ unit và component test (bao gồm `axe`, `contrast`, `no-raw-colors`) pass → AC-15, AC-16, AC-17
- [x] `cd frontend && pnpm lint && pnpm format:check && pnpm typecheck && pnpm build` → không có lỗi lint, format, kiểu TypeScript hay build Next.js → AC-15, AC-16, AC-17, AC-18

## Acceptance-criteria coverage
- AC-15 covered by UI steps 1, 2, 3, 4 and `pnpm test` · AC-16 covered by UI steps 5, 6, 7 and `pnpm test` · AC-17 covered by UI steps 1, 5 and `pnpm test` (`axe`) · AC-18 covered by UI step 8 and `pnpm build`
