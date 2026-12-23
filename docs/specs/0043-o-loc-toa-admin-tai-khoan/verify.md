# Verify: Ô lọc Tòa cho Admin trên `/tai-khoan` · spec 0043 · updated 2026-12-22
_Các bước rút từ acceptance criteria của spec 0043. `/check verify` chạy các bước này; `/test` khóa lại những bước lâu dài._

## UI / manual
- [x] Đăng nhập Admin, mở `/tai-khoan` → ô "Tòa" nằm sau "Vai trò", trước "Trạng thái"; lựa chọn là "Tất cả", các tòa theo tên tiếng Việt (tên có chữ cái đầu mang dấu như "Ánh" đứng trước "Bình"), cuối cùng "Chưa có hồ sơ" → AC-4, AC-1
- [x] Admin, mở DevTools tab Network rồi tải lại → có `GET /api/v1/accounts/building-options`, không có `GET /api/v1/buildings` → AC-8
- [x] Admin ở `?page=3`, chọn một tòa → URL có `maToaNha=<mã>`, mất `page`; nhấn Back thì về bộ lọc trước → AC-4
- [x] Admin chọn "Chưa có hồ sơ" → URL có `chuaCoHoSo=true`, không có `maToaNha`; chọn "Tất cả" thì mất cả hai; "Xóa bộ lọc" cũng xóa cả hai → AC-4
- [x] Tài khoản có cả `QUAN_TRI_VIEN` và `BAN_QUAN_LY` → thấy mọi tòa trong ô, gọi `building-options`, chọn tòa nào cũng không ra 404 → AC-4
- [x] Throttle mạng chậm rồi tải lại → ô Tòa và ô Vai trò chỉ hiện khi hồ sơ (`/api/v1/me`) đã về; trước đó không có request tòa nào → AC-4, AC-8
- [x] Admin: dưới ô Tòa có "Theo hồ sơ cư trú của cư dân"; trình đọc màn hình (hoặc Accessibility tree) đọc nó là mô tả của ô → AC-5
- [x] Admin mở `?maToaNha=ZZ` → ô hiện "ZZ (không có trong danh sách)", bảng hiện "Không có tài khoản nào khớp bộ lọc" → AC-6
- [x] Admin mở `?maToaNha=a` khi có tòa mã `A` → ô hiện "a (không có trong danh sách)" (phân biệt hoa thường) → AC-6
- [x] Admin mở `?maToaNha=ZZ&chuaCoHoSo=true` → ô hiện "Chưa có hồ sơ", không có lựa chọn "ZZ…"; trang báo bộ lọc không hợp lệ (400) như cũ → AC-6
- [x] Chặn request `building-options` trong DevTools (Block request URL) rồi tải lại → ô Tòa vẫn có "Tất cả" và "Chưa có hồ sơ", bảng tài khoản vẫn hiện, không có thông báo lỗi riêng → AC-7
- [x] Đăng nhập BQL → ô Tòa lấy từ `GET /api/v1/buildings`, không gọi `building-options`, không có dòng gợi ý; `?maToaNha=<tòa ngoài phạm vi>` vẫn ra "Không tìm thấy tòa nhà" cùng nút "Bỏ lọc tòa" → AC-8
- [x] Bàn phím: Tab tới ô Tòa (viền focus nhìn thấy được), Enter hoặc Space mở, mũi tên chọn, Enter xác nhận, Escape đóng → AC-9
- [x] Đo tương phản dòng gợi ý ở cả chế độ sáng và tối → ít nhất 4.5:1 → AC-9

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, gồm `LuaChonToaNhaIntegrationTest` và `PhanQuyenCoverageTest`; `docs/api/openapi.json` có `luaChonToaNhaTaiKhoan` và đúng một schema `ToaNhaTomTat` → AC-1, AC-2, AC-3, AC-10
- [x] `cd frontend && pnpm gen:api && git diff --exit-code src/lib/api/schema.d.ts` → không lệch → AC-10
- [x] `cd frontend && pnpm typecheck && pnpm lint && pnpm format:check` → xanh → AC-10
- [x] `cd frontend && pnpm vitest run "src/app/(app)/tai-khoan"` → xanh, gồm nhóm "Ô lọc Tòa của Admin (spec 0043)" → AC-4, AC-5, AC-6, AC-7, AC-8
- [x] `git diff main -- frontend/src/lib/phan-quyen/muc-chuc-nang.ts` → rỗng → AC-3

## Value sourcing
- [x] Tạo tòa có tên mới (ví dụ "Tòa Âu Cơ") bằng tài khoản BQL, chờ hơn 30 giây hoặc tải lại trang của Admin → tòa mới hiện đúng chỗ theo tên → nguồn `toa_nha.ten_toa_nha`, `ORDER BY ten_toa_nha`
- [x] Gọi `GET /api/v1/accounts/building-options` bằng token BQL, kế toán, cư dân → 403 `FORBIDDEN`; không token → 401 → nguồn quyền `@ChoPhep(QUAN_TRI_VIEN)`
- [x] Đổi vai trò người dùng giữa Admin và BQL → nguồn tòa đổi theo (`building-options` hoặc `/buildings`) → nguồn `useHoSo().data.vaiTro`
- [x] Đổi URL giữa `maToaNha`, `chuaCoHoSo=true` và không tham số → giá trị ô Tòa luôn khớp URL → nguồn tham số URL

## Acceptance-criteria coverage
- AC-1: Commands bước 1; UI bước 1; Value sourcing bước 1
- AC-2: Commands bước 1; Value sourcing bước 2
- AC-3: Commands bước 1 và 5
- AC-4: UI bước 1, 3, 4, 5, 6; Commands bước 4
- AC-5: UI bước 7; Commands bước 4
- AC-6: UI bước 8, 9, 10; Commands bước 4
- AC-7: UI bước 11; Commands bước 4
- AC-8: UI bước 2, 6, 12; Commands bước 4
- AC-9: UI bước 13, 14
- AC-10: Commands bước 1, 2, 3
