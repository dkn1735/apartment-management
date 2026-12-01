# Verify: Danh mục & quản lý đồng hồ · spec 0017 · cập nhật 2026-11-27

_Các bước suy ra từ acceptance criteria của spec 0017. `/check verify` chạy các bước này, `/test` khóa lại những bước bền. Đã có đủ phần backend (AC-1 đến AC-16) và phần frontend (AC-17 đến AC-20)._

## API

Chạy backend với `dev,seed`. Tài khoản seed: BQL `0900000002`, kỹ thuật `0900000003`, kế toán `0900000004`, cư dân `0900000007` (căn `A-0201`).

- [x] BQL, rồi kỹ thuật gọi `GET /api/v1/meters` → 200, `"Lấy danh sách đồng hồ thành công"`, chỉ đồng hồ đang hoạt động thuộc tòa trong phạm vi, căn hộ trước khu vực chung → AC-2, AC-3
- [x] Kế toán gọi `GET /meters` → 403 `FORBIDDEN` → AC-2
- [x] Lọc `maToaNha`, `loaiDongHo`, `noiLap=CAN_HO|KHU_VUC`, `trangThaiDongHo` lặp hai giá trị, `tinhTrangKy` đủ bốn giá trị, `q` theo mã, seri, mã căn → đúng dòng, `totalItems` khớp → AC-3
- [x] `q=_` hoặc `q=%` → không khớp mọi dòng (ký tự đại diện được thoát) → AC-3
- [x] `tinhTrangKy=Chưa ghi&trangThaiDongHo=Ngừng sử dụng` → trang rỗng → AC-3
- [x] `sort=noiLap,desc` → khu vực chung trước, mã giảm dần, khóa phụ `loai_dong_ho`, `ma_dong_ho` tăng dần → AC-3
- [x] Gửi nhiều tham số sai một lần → một 400 có đủ lỗi từng tham số; chuỗi rỗng coi như không gửi; `maToaNha` lạ → 404 → AC-3
- [x] Mỗi phần tử đủ trường của `DongHoResponse`; bật log SQL, so số câu lệnh khi `size=1` và `size=20` → số câu không tăng theo số dòng (chưa có test tự động) → AC-4
- [x] BQL, BQT, kế toán gọi `GET /apartments/A-0301/meters` → `dangDung` có đồng hồ mới, `daNgung` có đồng hồ cũ kèm chỉ số cuối và `maDongHoThayThe` → AC-5
- [x] Mã căn viết thường vẫn đúng; căn không tồn tại → 404 → AC-5
- [x] Cư dân xem `A-0201` → chỉ `maDongHo, loaiDongHo, maCanHo, maToaNha, viTriLapDat, soSeri, trangThaiDongHo, chiSoBanDau, ngayLapDat` khác null, `daNgung` rỗng; xem `A-0101` → 404 → AC-6
- [x] BQL `POST /meters` cho một căn trống (không gửi `ngayLapDat`) → 201, `"Lắp đồng hồ thành công"`, ngày là hôm nay; kỹ thuật gửi → 403 → AC-7
- [x] Nơi lắp không tồn tại → 404 → AC-7
- [x] Gửi cả `maCanHo` và `maKhuVuc`, loại lạ, thiếu vị trí, seri `a_b`, chỉ số `1.001`, `"5"` hoặc âm, ngày mai → 400, lỗi theo thứ tự trường của body → AC-8
- [x] Seri `" ab 12 "` → lưu `AB12` → AC-8
- [x] Lắp đồng hồ điện thứ hai cho cùng căn → 409 `CHISO_CAN_DA_CO_DONG_HO`; seri trùng đồng hồ đang dùng → 409 `CHISO_TRUNG_SO_SERI` có `errors` trên `soSeri`; khu vực chung lắp nhiều cái cùng loại được → AC-9
- [x] `PUT` không đổi gì → 200, `capNhatLuc` giữ nguyên, không thêm nhật ký → AC-10
- [x] Đồng hồ đã có bản ghi: đổi `chiSoBanDau` hoặc `ngayLapDat` → 422 `CHISO_DA_CO_BAN_GHI`; đổi vị trí → 200 → AC-10
- [x] Đồng hồ thay thế: `PUT` ngày lắp trước ngày ngừng của đồng hồ cũ → 422 `CHISO_NGAY_KHONG_HOP_LE` → AC-10
- [x] `stop`: thiếu `chiSoCuoi` → 400; `khongDocDuoc=true` kèm số → 400; ngày trước ngày lắp hoặc trước tháng của bản ghi mới nhất → 422; số nhỏ hơn gần nhất 1234.5 → 422 `CHISO_CHI_SO_CUOI_NHO_HON`, câu chứa `(1.234,5)`; lần hai → 409 `CHISO_DONG_HO_DA_NGUNG` → AC-11
- [x] `replace` dùng lại seri cũ → 201, đồng hồ mới cùng loại, cùng nơi lắp, kế thừa vị trí, `ngayLapDat = ngayThay`; không gửi `soSeri` → `null` → AC-12
- [x] `replace` với seri của đồng hồ khác → 409, đồng hồ cũ vẫn `Đang hoạt động` → AC-12
- [x] Thay đồng hồ đã có bản ghi kỳ này hoặc chờ xác minh → được, bản ghi cũ giữ nguyên, đồng hồ mới `Chưa ghi` → AC-13
- [x] `POST /meters/SAI/stop` với body sai → 400; body đúng → 404 (400 kiểm trước 404) → AC-14
- [x] Hai request song song: lắp cùng căn cùng loại, lắp cùng seri trên hai khu vực, thay cùng một đồng hồ → mỗi cặp đúng một 201 và một 409 → AC-9, AC-14
- [x] Mỗi thao tác thành công đúng một dòng nhật ký `DongHo:<mã>` (thay gắn trên đồng hồ cũ, có `maDongHoMoi`), trường null ẩn; request thất bại không ghi → AC-15

## Nguồn của từng giá trị

- [x] Đặt `Clock` tại `2026-11-30T17:30Z` → `kyHienTai = 2026-12`, bản ghi tháng 11 không làm đồng hồ thành `Đã ghi` → Value sourcing: `homNay`, `bayGio`, `kyHienTai`
- [x] Lắp và thay → `maDongHo` dạng `DH` cộng 8 chữ số do database sinh → Value sourcing: `maDongHo`
- [x] Sau mỗi thao tác ghi, `hoTenNguoiCapNhat` và người thực hiện trong nhật ký là đúng người gọi (cả đồng hồ cũ khi thay) → Value sourcing: người cập nhật
- [x] Đồng hồ căn và đồng hồ khu vực đều có `maToaNha` đúng → Value sourcing: `maToaNha`
- [x] Đồng hồ khu vực có `tenKhuVuc`, đồng hồ căn thì `null` → Value sourcing: `tenKhuVuc`
- [x] Đổi `trang_thai_ghi` của bản ghi kỳ này qua ba giá trị, rồi xóa → `tinhTrangKy` đổi theo → Value sourcing: `tinhTrangKy`
- [x] Bản ghi `Chờ xác minh ngoại lệ` mới hơn không tính vào `chiSoGanNhat`; không có bản ghi `Đã ghi nhận` thì bằng `chiSoBanDau` → Value sourcing: `chiSoGanNhat`
- [x] Sau khi thay, đồng hồ cũ có `maDongHoThayThe` là mã mới → Value sourcing: `maDongHoThayThe`
- [x] Dòng chưa có người cập nhật, hoặc cư dân xem → `hoTenNguoiCapNhat = null` → Value sourcing: `hoTenNguoiCapNhat`
- [x] Chỉ cần một bản ghi ở kỳ bất kỳ là chặn sửa chỉ số đầu → Value sourcing: đã có bản ghi hay chưa
- [x] Thay đồng hồ khu vực chung → loại, nơi lắp, vị trí mặc định lấy từ dòng cũ → Value sourcing: thay
- [x] `GET /meters?tinhTrangKy=...&size=1` với cùng `maToaNha`, `loaiDongHo`, `noiLap` → `totalItems` đúng số đếm → Value sourcing: đếm nhanh
- [x] `GET /buildings`, `GET /common-areas` chạy được với BQL và kỹ thuật; `GET /apartments?q=` với BQL → Value sourcing: danh sách để lọc và lắp
- [x] Lắp, ngừng, thay không gửi ngày → server lấy hôm nay theo giờ Việt Nam → Value sourcing: ngày mặc định

## Giao diện (UI / manual)

- [x] Menu `/chi-so` hiện với BQL và kỹ thuật, ẩn và chặn truy cập với kế toán, BQT, cư dân → AC-17
- [x] Trang `/chi-so`: hiển thị kỳ `MM/yyyy` lấy từ `kyHienTai` dòng đầu (ẩn khi rỗng), bộ lọc tòa, loại, nơi lắp, trạng thái, tình trạng kỳ và `q` đồng bộ trên URL, bảng cuộn ngang và dùng tốt ở màn hình rộng 360 px → AC-17
- [x] Bốn nút đếm nhanh (`Chưa ghi`, `Đã ghi`, `Chờ xác minh`, `Không ghi được`) giữ nguyên bộ lọc tòa, loại, nơi lắp, bỏ qua `q` và `trangThaiDongHo`; bấm nút đặt `tinhTrangKy` và đưa `trangThaiDongHo` về mặc định → AC-17, Value sourcing: đếm nhanh
- [x] Trang `/can-ho/[maCanHo]` và `/can-ho-cua-toi`: khối "Đồng hồ điện nước" hiển thị độc lập (lỗi API không che thông tin căn); nhân viên (BQL, BQT, kế toán) thấy đủ hai tab Đang hoạt động và Đã ngừng sử dụng; cư dân chỉ thấy đồng hồ đang dùng với trường rút gọn → AC-18
- [x] Quyền thao tác: chỉ BQL thấy nút Lắp, Sửa, Thay, Ngừng ở cả `/chi-so` và trang căn; kỹ thuật, kế toán, BQT, cư dân không thấy → AC-19
- [x] Hộp thoại Lắp đồng hồ: mở từ trang căn khóa sẵn `maCanHo`; mở từ `/chi-so` chọn Căn hộ hoặc Khu vực chung rồi tìm qua combobox; ô ngày lắp để trống có gợi ý lấy ngày hôm nay theo hệ thống → AC-19, Value sourcing: danh sách để lọc và lắp, ngày mặc định
- [x] Hộp thoại Ngừng và Thay đồng hồ: hiện chỉ số gần nhất; đánh dấu Không đọc được thì tắt ô chỉ số cuối và không gửi trường này; lỗi theo trường (`soSeri`, `chiSoCuoi`) gắn đúng ô, lỗi `CHISO_*` hiện câu tiếng Việt từ `error-messages.ts` → AC-19
- [x] Kiểm tra WCAG AA bằng bàn phím (Tab, Enter, Esc), vòng focus rõ ràng, nhãn và lỗi gắn với ô nhập trên `/chi-so`, khối ở trang căn và cả 4 hộp thoại → AC-20

## Commands

- [x] `cd backend && mvnw.cmd verify` → xanh, gồm `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`; `docs/api/openapi.json` có 5 đường dẫn đồng hồ → AC-16
- [x] `SchemaMigrationTest` xanh: ràng buộc và index của `V21` → AC-1
- [x] Database dev có `V21`, `R__seed_06`, 9 đồng hồ seed (7 đang dùng) và 3 bản ghi của tháng lúc seed; chạy lại seed không nhân đôi → AC-1, AC-16
- [x] `cd frontend && pnpm typecheck && pnpm lint && pnpm format:check && pnpm test && pnpm build` → xanh (66 file test, 538 test xanh) → AC-17, AC-18, AC-19, AC-20

## Acceptance criteria coverage

- AC-1: Commands · AC-2, AC-3, AC-4: API đầu danh sách · AC-5, AC-6: đồng hồ của căn · AC-7, AC-8, AC-9: lắp · AC-10: sửa · AC-11: ngừng · AC-12, AC-13: thay · AC-14: thứ tự kiểm và song song · AC-15: nhật ký · AC-16: seed và Commands
- AC-17, AC-18, AC-19, AC-20: Giao diện (UI / manual) và Commands
