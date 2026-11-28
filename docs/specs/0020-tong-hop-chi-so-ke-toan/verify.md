# Verify: tổng hợp chỉ số cho kế toán · spec 0020 · cập nhật 2026-11-28
_Các bước rút từ tiêu chí chấp nhận của spec 0020. `/check verify` chạy các bước này, `/test` khóa lại các bước bền._

Đăng nhập bằng kế toán `0900000004` trên profile `dev,seed`, trừ khi bước ghi khác. `batch` là `GET /api/v1/meter-readings/batch`, `summary` là `GET /api/v1/meter-readings/batch/summary`.

## API / thủ công (backend)
- [x] `batch?kyGhiChiSo=<kỳ hiện tại>&maToaNha=A` → 200, mỗi dòng là một căn và một loại, `'Điện'` đứng trước `'Nước'`, không có đồng hồ khu vực chung → AC-1, AC-5
- [x] Mở một dòng có bản ghi `'Đã ghi nhận'`, một dòng chờ xác minh, một dòng đồng hồ lỗi, một dòng chưa ghi → chỉ đoạn `'Hợp lệ'` có `luongTieuThu`, tình trạng dòng đúng mức ưu tiên → AC-2, AC-4
- [x] `batch?kyGhiChiSo=2026-06&maToaNha=A` → dòng `A-0301` điện là `'Chưa ghi'`, lượng 155,50, có đoạn ngừng ngày 15/06/2026 → AC-2, AC-13
- [x] `batch?kyGhiChiSo=2026-07&maToaNha=A` → dòng `A-0103` nước là `'Không ghi được'`, đoạn `'Không đọc được'` → AC-4, AC-13
- [x] Bản ghi bị BQL từ chối hiện `biTuChoi` và `ghiChuXacMinh`; bản ghi đã duyệt không trả `ghiChuXacMinh` → AC-3
- [x] Kỳ 9 chờ, kỳ 10 ghi nhận → kỳ 10 có `coTheTinhLai`, `kyChoTinhLai` là kỳ 9; BQL duyệt kỳ 9 rồi đọc lại thì lượng kỳ 10 đổi và nhãn mất → AC-3, AC-4
- [x] `batch` với `tinhTrang` lặp, `loaiDongHo`, `coTheTinhLai`, `q` viết thường, `sort=maCanHo` (không kèm chiều), `size=2&page=2` → lọc trước khi phân trang, `totalItems` đếm sau lọc → AC-5
- [x] `sort=luongTieuThu,desc` với hai dòng cùng lượng → `maCanHo` vẫn tăng dần (chưa có test tự động) → AC-5
- [x] `batch` thiếu kỳ, kỳ sai, kỳ tương lai, `tinhTrang` lạ → một 400 gộp lỗi; `maToaNha` lạ cùng kỳ đúng → 404 → AC-5, AC-9
- [x] `summary` không tham số → `kyGhiChiSo` là tháng liền trước, `theoLoai` đủ `'Điện'` và `'Nước'`, số khớp với tổng các dòng của `batch` → AC-6
- [x] Gọi cả hai endpoint bằng Admin, BQL, BQT, kỹ thuật, bảo vệ, cư dân → 403 → AC-9

## Nguồn của từng giá trị
- [x] `kyHienTai`: đặt `Clock` là `2026-11-30T17:30:00Z` → `summary` trả `kyHienTai` 2026-12 và `kyGhiChiSo` 2026-11 (theo múi giờ ứng dụng, không theo UTC) → AC-6
- [x] `tamTinh`: `summary` với kỳ hiện tại → `true`, kỳ trước → `false` → AC-6
- [x] `dauKy`, `cuoiKy`: đồng hồ lắp ngày 31/10 có trong kỳ 10; ngừng ngày 01/10 có đoạn ngừng trong kỳ 10; ngừng ngày 30/09 không có trong kỳ 10 → AC-1, AC-2
- [x] Tòa được tính: bỏ `maToaNha` → có dòng của mọi tòa → AC-5
- [x] Mã căn và `maToaNha` của dòng: dòng mang đúng tòa của căn, không lẫn căn tòa khác khi lọc một tòa → AC-1, AC-8
- [x] Đoạn bản ghi: `chiSoDau`, `chiSoCuoi`, `luongTieuThu`, nhãn khớp cột của bản ghi kỳ đó → AC-2, AC-3
- [x] `ngayNgung`, `chiSoCuoi` của đoạn ngừng khớp `ngay_ngung`, `chi_so_cuoi` → AC-2
- [x] `chiSoDau` của đoạn ngừng: là số của bản ghi ghi nhận gần nhất; đồng hồ chưa ghi nhận lần nào thì là chỉ số ban đầu → AC-2
- [x] Đoạn ngừng chờ: bản ghi chờ mới hơn bản ghi ghi nhận gần nhất giữ đoạn ngừng `'Chờ xác minh'`; bản ghi chờ cũ hơn thì không → AC-2

Các nguồn thuộc giao diện:
- [x] Kỳ mặc định: mở `/chi-so/tong-hop` không kèm `kyGhiChiSo` → gọi `summary` không kèm kỳ, lấy `kyGhiChiSo` trả về làm kỳ mặc định và không phụ thuộc giờ máy → AC-11
- [x] Giới hạn trên của ô chọn kỳ: ô `Kỳ chỉ số` có `max` bằng `kyHienTai` từ `summary`, không chọn được tháng sau `kyHienTai` → AC-11
- [x] Danh sách tòa cho bộ lọc: lấy từ `GET /api/v1/buildings` và lọc được theo từng tòa → AC-11
- [x] Đơn vị: `'Điện'` hiển thị `kWh`, `'Nước'` hiển thị `m³` ở cả khối tóm tắt, bảng chính và bảng đoạn → AC-11

## UI / thủ công (frontend)
- [x] Đăng nhập bằng `KE_TOAN` → thấy mục `"Tổng hợp chỉ số"` trong menu và mở được `/chi-so/tong-hop`; không thấy mục `/chi-so`; vai trò khác (`BAN_QUAN_LY`, `KY_THUAT`, `CU_DAN`) không thấy mục này và bị chặn khi mở thẳng `/chi-so/tong-hop` → AC-10
- [x] Chọn kỳ hiện tại → hiện cảnh báo `"Kỳ hiện tại, số liệu còn thay đổi"` ở đầu khối tóm tắt; kỳ trước thì ẩn → AC-11
- [x] Khối tóm tắt hiện `"Đủ số"` và `"Tổng đã ghi nhận"` cho cả Điện (`kWh`) và Nước (`m³`); bấm số đếm một tình trạng lọc đúng loại và tình trạng; bấm số `"Có thể tính lại"` lọc `coTheTinhLai=true` và lưu trên URL → AC-11
- [x] Bấm nút mở rộng một dòng → `aria-expanded` đổi từ `false` sang `true`, `aria-controls` khớp `id` bảng đoạn; hiện đủ nguồn (`"Bản ghi"`, `"Đoạn ngừng ngày dd/MM/yyyy"`), nhãn dòng (`"Có thể tính lại"`, `"Nhiều đồng hồ"`) và nhãn đoạn (`"Tăng bất thường"`, `"Ngoại lệ: ..."`, `"Đã sửa"`, `"Bị từ chối: ..."`, `"Sự cố: ..."`, `"Có thể tính lại, chờ kỳ MM/yyyy"`, `"Chờ xác minh kỳ MM/yyyy"`) → AC-11, AC-12
- [x] Nhập lọc sai (ví dụ kỳ tương lai hoặc `q` quá dài) → lỗi 400 gắn đúng dưới ô lọc; kỳ không có đồng hồ → hiện `"Không có căn nào có đồng hồ trong kỳ này"`; thu nhỏ 360 px bảng cuộn ngang không tràn → AC-11
- [x] Dùng bàn phím Tab, Enter, Space thao tác toàn bộ bộ lọc, nút đếm, phân trang, sắp xếp và mở rộng dòng; kiểm tra không có lỗi tương phản hay thiếu nhãn → AC-12

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `PhanQuyenCoverageTest` xanh → AC-14
- [x] `pnpm --dir frontend format:check && pnpm --dir frontend lint && pnpm --dir frontend typecheck && pnpm --dir frontend test && pnpm --dir frontend build` → tất cả xanh (74 file test, 613 test đạt, `no-raw-colors` và `contrast` xanh) → AC-10, AC-11, AC-12
- [ ] `git diff --exit-code docs/api/openapi.json` sau khi commit → không khác, không có mã `CHISO_` mới → AC-14

## Acceptance-criteria coverage
- AC-1 đến AC-9, AC-13, AC-14: các bước API và `TongHopChiSoIntegrationTest`.
- AC-10, AC-11, AC-12: các bước UI ở trên, `menu.test.ts` và `tong-hop-chi-so.test.tsx`.
