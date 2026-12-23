# Verify: Ẩn cư dân cũ khỏi danh sách tài khoản của tòa · spec 0047 · updated 2026-12-23
_Steps derived from spec 0047 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

Chuẩn bị: database dev có seed (profile `seed`), mật khẩu chung `ChungCu@2026`. Admin là tài khoản Quản trị viên trong seed, BQL tòa A `0900000002`, BQL tòa B `0900000011`, cư dân cũ `0900000016`.

## API (backend)
- [x] BQL tòa B gọi `GET /api/v1/accounts?q=0900000016` → `totalItems` 0 → AC-1, AC-11
- [x] Cùng lệnh thêm `hienCuDanCu=true` → 1 dòng "Đinh Cư Dân Cũ" → AC-5, AC-11
- [x] BQL tòa B gọi danh sách không lọc với `size=1`, có và không có `hienCuDanCu=true` → `totalItems` và `totalPages` chênh đúng số người bị ẩn → AC-1
- [x] Thêm `hienCuDanCu=false` hoặc để rỗng → giống không gửi → AC-5
- [x] `hienCuDanCu=TRUE` với BQL và Admin → 400 `VALIDATION_FAILED`, lỗi ở ô `hienCuDanCu` → AC-5, AC-6
- [x] Gửi thêm `chuaPhanCongToa=x` cùng `hienCuDanCu=1` → hai lỗi, `hienCuDanCu` đứng cuối → AC-5
- [x] Admin gọi `q=0900000016` không có và có `hienCuDanCu=true` → đều 1 dòng → AC-6
- [x] BQL tòa A gọi `q=0900000016` cả hai kiểu → 0 dòng → AC-11
- [x] BQL tòa B mở chi tiết cư dân cũ → 200; BQL tòa A → 404 → AC-7
- [x] BQL tòa B tìm "Đinh Cư Dân Cũ" ở ô chọn cư dân (`/api/v1/residency-records/resident-options`) → vẫn ra → AC-7

## Nguồn giá trị
- [x] Đổi `ngay_ket_thuc` của hồ sơ cư dân cũ trong database thành hôm nay trừ 90 ngày → BQL tòa B thấy; trừ 91 ngày → không thấy (hôm nay theo `app.timezone`) → AC-1
- [x] Thêm cho người đó hồ sơ `Hợp lệ` hoặc `Chờ xác minh` ở tòa B → hiện lại → AC-2
- [x] Gán BQL tòa A thêm tòa B → thấy khi không lọc hoặc lọc B, không thấy khi lọc A (với người đã rời A, đang ở B) → AC-3
- [x] BQL kiêm kế toán, không lọc tòa → chỉ ẩn người không còn hồ sơ còn tính ở mọi tòa → AC-4
- [x] BQL bị gỡ hết tòa → danh sách chỉ còn cư dân chưa có hồ sơ, không lỗi → AC-1, AC-2

## Commands
- [x] `cd backend && mvnw.cmd verify` (không để `MAIL_*` thật trong `backend/.env`) → 0 test đỏ → AC-1 đến AC-7, AC-11

## UI / manual (frontend)
Chạy bản mới của cả backend lẫn frontend (container cũ cần build lại), database có seed.

- [x] BQL tòa B mở `/tai-khoan` → thấy ô "Hiện cả cư dân cũ" chưa đánh dấu, kèm dòng "Cư dân đã rời tòa hơn 90 ngày" → AC-8
- [x] Mở `/tai-khoan?page=2&trangThai=Hoạt động`, đánh dấu ô → URL có `hienCuDanCu=true`, về trang 1, giữ `trangThai`; bỏ đánh dấu thì tham số mất; Back của trình duyệt đưa về trạng thái trước → AC-8
- [x] URL chỉ có `hienCuDanCu=true` → có nút "Xóa bộ lọc", bấm thì ô về chưa đánh dấu (thử cả với Admin) → AC-8
- [x] Admin mở `/tai-khoan?hienCuDanCu=true` → không thấy ô, tham số vẫn còn trên URL → AC-6, AC-8
- [x] Tải lại trang khi mạng chậm → ô chỉ hiện sau khi hồ sơ người dùng tải xong → AC-8
- [x] BQL tòa B tìm `0900000016` → khung rỗng có câu "Cư dân đã rời tòa hơn 90 ngày đang được ẩn." và nút "Hiện cả cư dân cũ"; bấm nút → giữ từ khóa, thấy "Đinh Cư Dân Cũ" → AC-9, AC-11
- [x] Lọc "Chưa có hồ sơ" mà rỗng, hoặc đã bật hiện mà rỗng, hoặc là Admin → không có câu nhắc và nút → AC-9
- [x] Chỉ dùng bàn phím: Tab tới ô, Space để đánh dấu, focus nhìn thấy; ở khung rỗng nhấn Enter trên nút → focus về ô đánh dấu → AC-10
- [x] Thu cửa sổ còn 375px → ô và nhãn không tràn khung lọc → AC-10

## Commands (frontend)
- [x] `cd frontend && pnpm test && pnpm lint && pnpm typecheck && pnpm build` → không lỗi → AC-8, AC-9, AC-10

## Acceptance-criteria coverage
- AC-1 đến AC-7 và AC-11: các bước trên. AC-8, AC-9, AC-10: các bước phần UI / manual (frontend).
