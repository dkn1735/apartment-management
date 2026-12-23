# Verify: Phạm vi tài khoản của BQL theo tòa · spec 0042 · updated 2026-12-18
_Steps derived from spec 0042 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones. Mật khẩu seed: `ChungCu@2026`._

## UI / manual
- [x] Đăng nhập `0900000002` (BQL tòa A), mở `/tai-khoan` → thấy `0900000007` và `0900000015`, không thấy `0900000014`; cột "Tòa" hiện "Tòa A" và "Chưa có hồ sơ"   → AC-1, AC-11, AC-12
- [x] Mở `/tai-khoan/<mã của 0900000014>` bằng BQL tòa A → "Không tìm thấy tài khoản"   → AC-2
- [x] Đăng nhập `0900000011` (BQL tòa B) → thấy `0900000014` và `0900000015`, không thấy `0900000007`   → AC-12
- [x] BQL thấy ô chọn "Tòa" (Tất cả, từng tòa, Chưa có hồ sơ); chọn "Tòa B" → URL có `maToaNha=B`, về trang 1; chọn "Chưa có hồ sơ" → URL có `chuaCoHoSo=true`   → AC-7, AC-11
- [x] Sửa URL thành `?maToaNha=ZZ` → `ErrorState` với nút "Bỏ lọc tòa"; bấm nút → tham số biến mất   → AC-7, AC-11
- [x] Admin `0900000001` mở `/tai-khoan` → không có ô "Tòa", thấy mọi tài khoản và cột "Tòa"   → AC-10, AC-11
- [x] Trang chi tiết có dòng "Tòa cư trú" (tên tòa, "Chưa có hồ sơ" hoặc "—")   → AC-11
- [x] BQL tạo cư dân mới ở `/tai-khoan/moi` → vẫn thấy nó; thêm hồ sơ ở căn tòa A tại `/ho-so-cu-tru` → vẫn thấy   → AC-4
- [x] Ở hộp thoại thêm hồ sơ, BQL tòa A gõ tên "Cao Cư Dân B" → không ra; gõ đúng `0900000014` → ra, thêm được   → AC-9, AC-14
- [x] Bàn phím: Tab tới ô "Tòa", mở bằng Enter, chọn bằng mũi tên, focus nhìn thấy được   → AC-11

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` không đổi sau khi chạy   → AC-1 đến AC-14
- [x] `mvnw.cmd test -Dtest=TaiKhoanPhamViToaIntegrationTest` → hai tòa, từng trạng thái hồ sơ, bảy endpoint ngoài phạm vi, bộ lọc, ô chọn, thêm hồ sơ, chạy đua   → AC-1 đến AC-9, AC-13, AC-14
- [x] `mvnw.cmd test -Dtest=TaiKhoanPhamViToaHieuNangIntegrationTest` → in `PHAMVITOA` kèm kế hoạch   → AC-1
- [x] `cd frontend && pnpm typecheck && pnpm lint && pnpm format:check && pnpm vitest run` → xanh   → AC-11

## Hiệu năng (đo 2026-12-18)
5000 cư dân, hai phần ba có hồ sơ `Hết hiệu lực` ở A hoặc B. Danh sách và đếm của BQL tòa A: 3338 dòng, 80 ms cả hai truy vấn. `EXPLAIN ANALYZE` của phép đếm: 21 ms, các `EXISTS` thành hashed SubPlan (không chạy từng dòng), nên không cần đổi sang `LEFT JOIN LATERAL`.

## Acceptance-criteria coverage
- AC-1, AC-3, AC-5, AC-6 · `TaiKhoanPhamViToaIntegrationTest` (tungTrangThaiHoSo, bqlChuaGanToa, seedHaiToa)
- AC-2 · taoTaiKhoanThiThayNgay…; AC-4 · cùng test và oChonVaThemHoSo…
- AC-7 · boLocToaVaChuaCoHoSo; AC-8 · `TaiKhoanTraCuuToaTest` (một truy vấn theo lô) và seedHaiToa
- AC-9, AC-14 · oChonVaThemHoSoChanCuDanNgoaiPhamVi…; `maCuDanKhop` ở `/residency-records` chỉ lọc trong căn thuộc tòa BQL, không trả số đếm ngoài phạm vi
- AC-10 · các test tài khoản của spec 0008 giữ nguyên; AC-11 · Vitest `tai-khoan-view.test.tsx`, `ho-so-cu-tru.test.tsx`
- AC-12 · seedHaiToa và `SchemaMigrationTest`; AC-13 · datLaiMatKhauChayDua…
