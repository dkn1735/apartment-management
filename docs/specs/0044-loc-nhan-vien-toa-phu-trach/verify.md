# Verify: Lọc nhân viên theo tòa phụ trách trên `/tai-khoan` · spec 0044 · updated 2026-12-22
_Steps derived from spec 0044 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## Backend / API (đăng nhập Admin `0900000001`, BQL tòa A `0900000002`, profile `seed`)
- [x] `GET /api/v1/accounts?maToaNhaPhuTrach=A` → chỉ nhân viên có dòng `phan_cong_toa_nha` ở A, mỗi người một lần, không có cư dân có hồ sơ ở A → AC-1
- [x] `?maToaNhaPhuTrach=a` và `?maToaNhaPhuTrach=ZZ` → 200, `totalItems` 0; `?maToaNhaPhuTrach=%20%20` → không lọc → AC-1
- [x] Gán một kỹ thuật vào hai tòa → người đó hiện khi lọc theo từng tòa → AC-1
- [x] `?chuaPhanCongToa=true` → chỉ người có BQL, kỹ thuật hoặc bảo vệ mà không có phân công (kể cả Admin kiêm BQL chưa gán); không có cư dân, kế toán, Admin thuần → AC-2
- [x] `?chuaPhanCongToa=yes` → 400 `VALIDATION_FAILED`, lỗi trường `chuaPhanCongToa` "Giá trị lọc không hợp lệ" → AC-2
- [x] `?maToaNhaPhuTrach=A&chuaPhanCongToa=true` → 400, "Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa" → AC-2
- [x] `?chuaCoHoSo=x&chuaPhanCongToa=y` → hai lỗi theo thứ tự `chuaCoHoSo` rồi `chuaPhanCongToa`; `?vaiTro=SAI&chuaPhanCongToa=y` → lỗi `vaiTro` đứng trước → AC-2
- [x] `?chuaCoHoSo=true&chuaPhanCongToa=true` và `?maToaNha=A&maToaNhaPhuTrach=A` → 200 → AC-2
- [x] `?maToaNhaPhuTrach=A&vaiTro=KY_THUAT` → chỉ kỹ thuật ở A; người có hồ sơ ở B và là BQL gán A ra khi `maToaNha=B&maToaNhaPhuTrach=A`, không ra khi `maToaNha=A&maToaNhaPhuTrach=A` → AC-3
- [x] BQL gửi `maToaNhaPhuTrach=A` hoặc `chuaPhanCongToa=true` → 200 trang rỗng; BQL gửi `maToaNha` ngoài phạm vi → 404 như cũ → AC-3
- [x] Gỡ vai trò theo tòa cuối cùng của một nhân viên qua API → người đó không còn ra khi lọc theo tòa cũ → AC-3
- [x] Mỗi phần tử có `chuaGanToa` (boolean) và `toaNhaPhuTrach` (mảng, không `null`); hai tòa mã `P1` tên "Tòa Bình Minh…" và mã `P2` tên "Tòa Ánh Dương…" trả theo thứ tự `P2`, `P1` (theo tên, không theo mã) → AC-4
- [x] Với BQL, mọi dòng có `toaNhaPhuTrach` rỗng và `chuaGanToa` false → AC-4
- [x] Bật log SQL, gọi một trang 20 dòng → đúng một truy vấn đọc `phan_cong_toa_nha JOIN toa_nha` cho cả trang → AC-4
- [x] `GET /accounts/{ma}`, `/accounts/{ma}/buildings`, `/accounts/building-options` không đổi → AC-5

## Value sourcing
- [x] Đổi `ten_toa_nha` của một tòa sao cho thứ tự tên đảo với thứ tự mã → thứ tự `toaNhaPhuTrach` đổi theo tên → hàng "thứ tự toaNhaPhuTrach"
- [x] Thêm vai trò `KE_TOAN` (không theo tòa) cho người chưa gán → `chuaGanToa` vẫn false nếu không có vai trò theo tòa; thêm `BAO_VE` → thành true → hàng "chuaGanToa" và "lọc chưa gán"
- [x] Xóa dòng phân công trực tiếp trong DB → người đó biến khỏi lọc theo tòa và `toaNhaPhuTrach` rỗng → hàng "lọc theo tòa" và "toaNhaPhuTrach[]"
- [x] Đăng nhập BQL → tập tài khoản vẫn chỉ cư dân thuần trong phạm vi tòa (spec 0042) dù gửi tham số mới → hàng "phạm vi"

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `PhanQuyenCoverageTest` xanh → AC-5
- [x] `git diff docs/api/openapi.json` → có `maToaNhaPhuTrach`, `chuaPhanCongToa`, trường bắt buộc `chuaGanToa`, `toaNhaPhuTrach`, vẫn một schema `ToaNhaTomTat` → AC-12

## Acceptance-criteria coverage
- AC-1 … bước 1 đến 3 · AC-2 … bước 4 đến 8 · AC-3 … bước 9 đến 11 · AC-4 … bước 12 đến 14 · AC-5 … bước 15 và lệnh `verify` · AC-12 … lệnh `git diff`
- AC-6 đến AC-11 (giao diện): xem mục Giao diện bên dưới.

## Giao diện (thêm ở lượt frontend, 2026-12-22; đăng nhập Admin `0900000001`, BQL `0900000002`, profile `seed`)
- [x] Admin mở `/tai-khoan` → ô "Tòa phụ trách" nằm ngay sau ô "Tòa", trước ô "Trạng thái"; dòng gợi ý "Theo phân công của nhân viên" là mô tả của ô (`aria-describedby`) → AC-6, AC-7
- [x] Mở ô → "Tất cả", các tòa theo đúng thứ tự `building-options`, cuối cùng "Chưa được gán tòa" → AC-6
- [x] Chọn "Tòa A" khi đang ở trang 2 → URL có `maToaNhaPhuTrach=A`, mất `page`, bảng chỉ còn nhân viên gán A; nút Back trả lại URL cũ → AC-6
- [x] Chọn "Chưa được gán tòa" → URL có `chuaPhanCongToa=true`, không còn `maToaNhaPhuTrach`; gán vai trò `KY_THUAT` cho một tài khoản mà không gán tòa → người đó hiện ở đây → AC-6
- [x] Chọn "Tất cả" → URL mất cả hai tham số, `maToaNha` (nếu có) giữ nguyên; "Xóa bộ lọc" xóa mọi tham số lọc → AC-6
- [x] Mở `?maToaNhaPhuTrach=ZZ` và `?maToaNhaPhuTrach=a` → ô hiện "ZZ (không có trong danh sách)", "a (không có trong danh sách)", đặt sau các tòa; bảng rỗng → AC-8
- [x] Mở `?maToaNhaPhuTrach=ZZ&chuaPhanCongToa=true` → ô hiện "Chưa được gán tòa", không có lựa chọn "ZZ" → AC-8
- [x] Tab Network khi mở trang → `GET /api/v1/accounts/building-options` chỉ một lần cho cả hai ô; chặn request đó → hai ô vẫn có "Tất cả" và lựa chọn đặc biệt, bảng vẫn hiện, không có thông báo lỗi → AC-9
- [x] Bảng của Admin có cột "Tòa phụ trách" ngay sau cột "Tòa": BQL `0900000002` hiện tên các tòa nối ", " theo tên; nhân viên có vai trò theo tòa mà chưa gán hiện "Chưa được gán"; cư dân và kế toán hiện "—" → AC-10
- [x] Đăng nhập BQL `0900000002` → không có ô và cột "Tòa phụ trách" → AC-6, AC-10
- [x] Chỉ dùng bàn phím: Tab tới ô (thấy viền focus), Enter mở, mũi tên chọn, Enter chọn, Escape đóng, focus quay về ô; dòng gợi ý đạt tương phản AA → AC-11
- [x] `cd frontend && pnpm gen:api && pnpm typecheck && pnpm lint && pnpm format:check && pnpm test` → xanh → AC-12

## Value sourcing (giao diện)
- [x] Đổi `ten_toa_nha` của một tòa → thứ tự lựa chọn trong ô và thứ tự tên trong cột đổi theo tên, không theo mã → hàng "lựa chọn tòa" và "ô của cột"
- [x] Xóa dòng phân công cuối cùng của một nhân viên còn vai trò theo tòa → cột đổi từ tên tòa thành "Chưa được gán" (cờ do server tính, frontend không tự suy) → hàng "ô của cột"
- [x] Lúc hồ sơ chưa tải (làm chậm mạng `/api/v1/auth/profile`) → ô và cột chưa hiện, rồi hiện đúng theo vai trò → hàng "có ô và cột mới không"

