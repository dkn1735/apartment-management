# 0017. Danh mục và quản lý đồng hồ: phân hệ `chiso`, trạng thái thiết bị tách khỏi tình trạng ghi theo kỳ, thay đồng hồ trong một transaction

**Date**: 2026-11-27
**Status**: Accepted

## Summary

Spec này mở đầu UC03: ban quản lý (BQL) lắp, sửa, thay và ngừng đồng hồ điện nước, còn BQL và kỹ thuật xem danh sách đồng hồ trên `/chi-so` và biết cái nào chưa ghi trong tháng này. Đồng hồ chỉ còn hai trạng thái (đang dùng hoặc đã ngừng), còn "đã ghi hay chưa" được tính ra từ bảng ghi chỉ số lúc đọc. Mỗi đồng hồ lưu chỉ số lúc lắp và lúc tháo để tính tiêu thụ về sau. Code nằm trong phân hệ mới `chiso`, bảng có sẵn được sửa bằng migration `V21` (file đổi cấu trúc database).

## Requirements

**User stories**:
- Là nhân viên BQL, tôi muốn lắp, sửa, thay và ngừng đồng hồ kèm nhật ký, để danh mục khớp với thiết bị ngoài hiện trường.
- Là kỹ thuật viên, tôi muốn lọc đồng hồ theo tòa và thấy cái nào chưa ghi trong kỳ, để biết việc còn lại.
- Là kế toán, thành viên BQT hoặc cư dân, tôi muốn xem đồng hồ của căn hộ trên trang căn hộ (chỉ xem).

**Thuật ngữ**:
- `homNay`: `LocalDate.now(clock)` (bean `Clock` mang múi giờ `Asia/Ho_Chi_Minh`). `bayGio`: `Instant.now(clock).truncatedTo(ChronoUnit.MICROS)`.
- *Kỳ hiện tại* (`kyHienTai`): `YearMonth.from(homNay).toString()`, dạng `YYYY-MM`. Truyền xuống SQL bằng chuỗi, không cần converter.
- *Nơi lắp*: đúng một trong căn hộ (`ma_can_ho`) hoặc khu vực dùng chung (`ma_khu_vuc`).
- *Trạng thái đồng hồ*: `'Đang hoạt động'` hoặc `'Ngừng sử dụng'`.
- *Tình trạng ghi của kỳ* (`tinhTrangKy`), tính lúc đọc cho đồng hồ đang hoạt động từ bản ghi `(ma_dong_ho, kyHienTai)` trong `bang_ghi_chi_so`: không có bản ghi → `'Chưa ghi'`; `'Đã ghi nhận'` → `'Đã ghi'`; `'Chờ xác minh ngoại lệ'` → `'Chờ xác minh'`; `'Chưa ghi nhận/Đồng hồ lỗi'` → `'Không ghi được'`. Đồng hồ đã ngừng: `null`.
- *Chỉ số gần nhất* (`chiSoGanNhat`): `chi_so_hien_tai` của bản ghi có kỳ lớn nhất trong số bản ghi `'Đã ghi nhận'` có `chi_so_hien_tai` khác `null`; không có thì `chi_so_ban_dau`.
- *Góc nhìn nhân viên*: có `BAN_QUAN_LY`, `BAN_QUAN_TRI` hoặc `KE_TOAN` và tòa của căn trong `PhamViTruyCap.maToaNha()`. *Góc nhìn cư dân*: không đạt góc nhìn nhân viên, có `CU_DAN` và căn trong `PhamViTruyCap.maCanHo()`.

**Acceptance criteria**:

*Schema*

- **AC-1**: `V21__dong_ho_tieu_thu.sql` sửa `dong_ho_tieu_thu` (không sửa `V3`, không đổi `bang_ghi_chi_so`): thêm cột và ràng buộc đúng theo mục Data model sketch; thay `chk_dongho_trangthai` bằng CHECK hai trạng thái; `SchemaMigrationTest` kiểm các ràng buộc và index mới.

*Danh sách đồng hồ (API-UC03-01)*

- **AC-2**: `GET /api/v1/meters`, `@ChoPhep({ BAN_QUAN_LY, KY_THUAT })`, trả `PageResponse<DongHoResponse>`, chỉ gồm đồng hồ có nơi lắp thuộc tòa trong phạm vi người gọi. `message` `"Lấy danh sách đồng hồ thành công"`. Phạm vi rỗng trả trang rỗng.
- **AC-3**: Tham số, đều không bắt buộc: `maToaNha`; `loaiDongHo` (`'Điện'`, `'Nước'`); `noiLap` (`CAN_HO`, `KHU_VUC`); `trangThaiDongHo` (lặp được, mặc định chỉ `'Đang hoạt động'`); `tinhTrangKy` (bốn giá trị ở Thuật ngữ; khi có thì chỉ xét đồng hồ đang hoạt động, nên đi cùng `trangThaiDongHo` chỉ gồm `'Ngừng sử dụng'` trả rỗng); `q` (tối đa 100 ký tự, chứa trong `ma_dong_ho`, `so_seri` hoặc `ma_can_ho`, không phân biệt hoa thường, ký tự đại diện được thoát); `page`, `size`, `sort`. `sort` cho phép `noiLap`, `maDongHo`, `loaiDongHo`, `ngayLapDat`; mặc định `noiLap,asc`. `noiLap` chỉ dùng cột của đồng hồ: `(ma_can_ho IS NULL)` rồi `COALESCE(ma_can_ho, ma_khu_vuc)`, cả hai theo chiều đã chọn (`asc` là căn hộ trước, khu vực chung sau); khóa phụ cố định `loai_dong_ho ASC, ma_dong_ho ASC`. Giá trị sai gộp vào một 400 `VALIDATION_FAILED`; chuỗi rỗng coi như không gửi. `maToaNha` ngoài phạm vi trả 404 `NOT_FOUND` (kiểm sau 400).
- **AC-4**: Mỗi phần tử là `DongHoResponse { maDongHo, loaiDongHo, maCanHo?, maKhuVuc?, tenKhuVuc?, maToaNha, viTriLapDat, soSeri?, trangThaiDongHo, chiSoBanDau, ngayLapDat, chiSoCuoi?, ngayNgung?, lyDoNgung?, maDongHoThayCho?, maDongHoThayThe?, chiSoGanNhat?, kyHienTai?, tinhTrangKy?, hoTenNguoiCapNhat?, capNhatLuc? }`. `tinhTrangKy` và `chiSoGanNhat` đúng định nghĩa ở Thuật ngữ. Số lần truy vấn không tăng theo số dòng.

*Đồng hồ của căn hộ*

- **AC-5**: `GET /api/v1/apartments/{apartmentId}/meters`, `@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, CU_DAN })`. `apartmentId` đổi NFC, cắt, viết hoa `Locale.ROOT`; căn không tồn tại hoặc không đạt góc nhìn nào trả 404 `NOT_FOUND`. Trả `DongHoCanHoResponse { dangDung, daNgung }`, không bao giờ `null`: `dangDung` sắp `loai_dong_ho, ma_dong_ho`; `daNgung` tối đa 50 dòng, sắp `ngay_ngung DESC, ma_dong_ho DESC`.
- **AC-6**: Góc nhìn nhân viên thấy đủ trường. Góc nhìn cư dân nhận `daNgung` rỗng và mỗi dòng `dangDung` chỉ giữ `maDongHo, loaiDongHo, maCanHo, maToaNha, viTriLapDat, soSeri, trangThaiDongHo, chiSoBanDau, ngayLapDat`; mọi trường khác server gán `null`.

*Lắp đồng hồ*

- **AC-7**: `POST /api/v1/meters`, chỉ `BAN_QUAN_LY`, body `{ maCanHo?, maKhuVuc?, loaiDongHo, viTriLapDat, soSeri?, chiSoBanDau, ngayLapDat? }`. Thành công: thêm dòng `'Đang hoạt động'` (`ngayLapDat` vắng thì lấy `homNay`), ghi nhật ký, trả 201 `"Lắp đồng hồ thành công"`. Căn ở mọi trạng thái sử dụng đều lắp được. Nơi lắp không tồn tại hoặc ngoài phạm vi trả 404.
- **AC-8**: Kiểm 400 (một lỗi mỗi trường, theo thứ tự body ở AC-7). Chuỗi đổi NFC, cắt hai đầu:
  - Đúng một trong `maCanHo`, `maKhuVuc` (viết hoa): thiếu cả hai hoặc gửi cả hai thì lỗi trên `maCanHo`: `"Vui lòng chọn đúng một nơi lắp"`.
  - `loaiDongHo` thuộc `'Điện'`, `'Nước'`: `"Loại đồng hồ không hợp lệ"`.
  - `viTriLapDat` bắt buộc, tối đa 150 ký tự (code point).
  - `soSeri`: bỏ mọi khoảng trắng, viết hoa; rỗng thành `null`; khớp `^[A-Z0-9./-]{1,50}$`.
  - `chiSoBanDau`: số JSON bắt buộc, từ 0 đến 9999999999.99, tối đa 2 chữ số thập phân.
  - `ngayLapDat`: `yyyy-MM-dd`, không sau `homNay`.
- **AC-9**: Mỗi căn tối đa một đồng hồ đang hoạt động cho mỗi loại: 409 `CHISO_CAN_DA_CO_DONG_HO` (`"Căn hộ đã có đồng hồ loại này đang hoạt động"`). Khu vực dùng chung không giới hạn. `soSeri` không trùng giữa các đồng hồ đang hoạt động toàn hệ thống: 409 `CHISO_TRUNG_SO_SERI` (`"Số seri đã được dùng cho đồng hồ khác"`, một mục `errors` trên `soSeri`). Hai request chạy song song cho đúng một thành công, một 409 (index một phần cộng `common.error.LoiCoSoDuLieu`, đổi lỗi ở ngoài transaction).

*Sửa đồng hồ*

- **AC-10**: `PUT /api/v1/meters/{meterId}`, chỉ `BAN_QUAN_LY`, body `{ viTriLapDat, soSeri?, chiSoBanDau, ngayLapDat }` (thay toàn bộ bốn trường, kiểm như AC-8, `ngayLapDat` bắt buộc). Không đổi được loại và nơi lắp. Đồng hồ đã ngừng: 409 `CHISO_DONG_HO_DA_NGUNG`. `chiSoBanDau` hoặc `ngayLapDat` khác giá trị đang lưu mà đồng hồ đã có ít nhất một bản ghi chỉ số: 422 `CHISO_DA_CO_BAN_GHI`. Đồng hồ có `ma_dong_ho_thay_cho`: `ngayLapDat` mới trước `ngay_ngung` của đồng hồ cũ trả 422 `CHISO_NGAY_KHONG_HOP_LE`. Trùng seri như AC-9. Không có gì đổi (so sau khi chuẩn hóa; `soSeri` vắng bằng `null`): 200 với cùng `message` thành công, không ghi database, không ghi nhật ký. Thành công 200 `"Cập nhật đồng hồ thành công"`.

*Ngừng và thay đồng hồ*

- **AC-11**: `POST /api/v1/meters/{meterId}/stop`, chỉ `BAN_QUAN_LY`, body `{ ngayNgung?, chiSoCuoi?, khongDocDuoc?, lyDo }`. `lyDo` bắt buộc, tối đa 500 ký tự. `khongDocDuoc` vắng là `false`: khi `false` thì `chiSoCuoi` bắt buộc (miền giá trị như `chiSoBanDau`), khi `true` thì không được gửi `chiSoCuoi` (400). `ngayNgung` vắng lấy `homNay`, không sau `homNay` (400), không trước `ngay_lap_dat`, và tháng của nó không sớm hơn `ky_ghi_chi_so` lớn nhất trong mọi bản ghi của đồng hồ, ở mọi trạng thái (cả hai trường hợp: 422 `CHISO_NGAY_KHONG_HOP_LE`). `chiSoCuoi < chiSoGanNhat`: 422 `CHISO_CHI_SO_CUOI_NHO_HON`, mục `errors` trên `chiSoCuoi` với câu `"Chỉ số cuối không được nhỏ hơn chỉ số gần nhất ({chiSoGanNhat})"`, số định dạng kiểu Việt Nam, tối đa 2 chữ số thập phân, bỏ số 0 thừa (`1.234,5`). Bản ghi chờ xác minh cố ý không tính vào `chiSoGanNhat` (tính năng 22 xử lý). Đã ngừng: 409 `CHISO_DONG_HO_DA_NGUNG`. Thành công 200 `"Ngừng sử dụng đồng hồ thành công"`.
- **AC-12**: `POST /api/v1/meters/{meterId}/replace`, chỉ `BAN_QUAN_LY`, body `{ ngayThay?, chiSoCuoi?, khongDocDuoc?, lyDo, chiSoBanDau, soSeri?, viTriLapDat? }`. Trong một transaction: ngừng đồng hồ cũ (mọi luật của AC-11, `ngayThay` đóng vai `ngayNgung`) rồi thêm đồng hồ mới cùng loại và nơi lắp, `ngay_lap_dat = ngayThay`, `viTriLapDat` vắng lấy của đồng hồ cũ, `ma_dong_ho_thay_cho` là mã cũ. `chiSoBanDau`, `soSeri`, `viTriLapDat` kiểm như AC-8; 409 trùng seri như AC-9. Đồng hồ cũ được cập nhật `ma_nvbql_cap_nhat`, `cap_nhat_luc`. Đồng hồ mới được dùng lại seri của đồng hồ cũ; `soSeri` vắng nghĩa là `null`, không kế thừa (chỉ `viTriLapDat` kế thừa). Bất kỳ bước nào lỗi thì không đổi gì. Thành công 201 `"Thay đồng hồ thành công"`, `data` là đồng hồ mới.
- **AC-13**: Thay và ngừng được phép dù đồng hồ đã có bản ghi kỳ hiện tại hoặc bản ghi chờ xác minh; bản ghi cũ giữ nguyên, đồng hồ mới hiện `'Chưa ghi'`. Đồng hồ đã ngừng không bật lại được; không xóa dòng nào.

*Chung*

- **AC-14**: Thứ tự kiểm mọi API ghi: người gọi còn dòng `nhan_vien_bql` (403 `FORBIDDEN`); 400; đồng hồ hoặc nơi lắp không tồn tại, sai định dạng (`meterId` khớp `^DH[0-9]{8}$`) hoặc ngoài phạm vi tòa (404); khóa dòng; 409 trạng thái; 422; 409 trùng khi ghi.
- **AC-15**: Mỗi thao tác ghi thành công tạo đúng một dòng nhật ký: `CHISO_LAP_DONG_HO` (`"Lắp đồng hồ"`), `CHISO_SUA_DONG_HO` (`"Sửa đồng hồ"`, chỉ trường đổi dạng cũ mới), `CHISO_NGUNG_DONG_HO` (`"Ngừng đồng hồ"`), `CHISO_THAY_DONG_HO` (`"Thay đồng hồ"`, đối tượng là đồng hồ cũ, chi tiết có `maDongHoMoi`). Đối tượng `DongHo:<maDongHo>`. Request thất bại không ghi.
  - Chi tiết khi lắp: `maCanHo` hoặc `maKhuVuc`, `loaiDongHo`, `soSeri`, `chiSoBanDau`, `ngayLapDat`.
  - Khi ngừng: `ngayNgung`, `chiSoCuoi`, `khongDocDuoc`, `lyDo`.
  - Khi thay: như khi ngừng, thêm `maDongHoMoi`, `soSeriMoi`, `chiSoBanDauMoi`.
  - Trường `null` ẩn khỏi JSON.
- **AC-16**: `R__seed_06_chi_so.sql` (profile `seed`, chạy lại không nhân đôi: mỗi đồng hồ mẫu có `so_seri` cố định và duy nhất trong seed, chèn kèm `NOT EXISTS` theo `so_seri`; bản ghi và `ma_dong_ho_thay_cho` tra đồng hồ theo `so_seri`) có đồng hồ cho căn và khu vực dùng chung của tòa A, một cặp đã thay, một đồng hồ đã ngừng không đọc được, và bản ghi kỳ của tháng lúc seed đủ ba trạng thái ghi; vẫn còn đồng hồ chưa ghi. Kỳ của seed là `to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM')`, chèn kèm `NOT EXISTS` theo `(ma_dong_ho, ky_ghi_chi_so)`; test nào kiểm `tinhTrangKy` trên dòng seed phải dùng giờ thật, không dùng `Clock` cố định (chấp nhận có thể lệch nếu chạy đúng lúc giao tháng). Bản ghi mẫu lấy `ma_nv_ky_thuat` của kỹ thuật viên seed 01 (`0900000003`), `chi_so_ky_truoc = chi_so_ban_dau`; bản ghi `'Chờ xác minh ngoại lệ'` và `'Chưa ghi nhận/Đồng hồ lỗi'` để `chi_so_hien_tai`, `luong_tieu_thu` là `null`. `mvnw verify` sinh lại `docs/api/openapi.json`; `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest` xanh.

*Giao diện*

- **AC-17**: Trang `/chi-so` cho `BAN_QUAN_LY` và `KY_THUAT` (bỏ `KE_TOAN` khỏi mục này trong `muc-chuc-nang.ts`, `sanSang: true`). Bảng có phân trang, bộ lọc của AC-3 lưu trên URL, hiện kỳ dạng `MM/yyyy` lấy từ `kyHienTai` của dòng đầu (danh sách rỗng thì ẩn, không tự tính từ giờ trình duyệt). Bốn nút đếm nhanh (`Chưa ghi`, `Đã ghi`, `Chờ xác minh`, `Không ghi được`) tính theo bộ lọc tòa, loại, nơi lắp; bấm để lọc. Số đếm bỏ qua `q` và `trangThaiDongHo`; bấm nút thì đặt `tinhTrangKy` và đưa `trangThaiDongHo` về mặc định. Bảng cuộn ngang ở màn hẹp. Có trạng thái đang tải, rỗng, lỗi kèm Thử lại; dùng được ở màn hình rộng 360 px.
- **AC-18**: `ChiTietCanHo` thêm khối `"Đồng hồ điện nước"` trên `/can-ho/[maCanHo]` và `/can-ho-cua-toi`, hiện theo AC-6; nhân viên thấy thêm phần đã ngừng. Lỗi của khối không che thông tin căn.
- **AC-19**: Chỉ `BAN_QUAN_LY` thấy nút lắp, sửa, thay, ngừng, trên cả `/chi-so` và khối ở trang căn, dùng chung hộp thoại. Hộp thoại lắp mở từ trang căn thì khóa sẵn `maCanHo`; mở từ `/chi-so` thì chọn `"Căn hộ"` hoặc `"Khu vực chung"` trước rồi chọn nơi. Hộp thoại thay và ngừng hiện chỉ số gần nhất, có ô đánh dấu không đọc được (khi chọn thì tắt ô chỉ số cuối). Lỗi theo trường gắn đúng ô, lỗi khác hiện đầu hộp thoại theo `errorCode`; mọi mã `CHISO_...` có câu trong `error-messages.ts`.
- **AC-20**: Mọi phần giao diện mới đạt WCAG AA: bàn phím, focus nhìn thấy, ô nhập có nhãn, lỗi gắn với ô.

## Decision

**Chosen option**: Option 1: phân hệ `chiso` mới, sửa bảng có sẵn bằng `V21`, tình trạng ghi tính lúc đọc.

Đặc tả Excel của `API-UC03-01` bị chỉnh có chủ ý: tham số `maToaNha` thay `buildingId` (theo quy ước dự án), không có `period` (chỉ kỳ hiện tại), `sort` mặc định không phải `createdAt`, và luật "chỉ số hiện tại >= kỳ trước" ghi dưới API này thuộc về tính năng 21.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

`dong_ho_tieu_thu` sau `V21` (`*` là mới hoặc đổi):

| Cột | Kiểu | Null | Ràng buộc |
|---|---|---|---|
| `ma_dong_ho` | VARCHAR(30) | không | PK, `DH` cộng 8 chữ số (có sẵn) |
| `ma_can_ho` | VARCHAR(20) | có | FK `can_ho`, `idx_dongho_canho` (có sẵn) |
| `ma_khu_vuc` | VARCHAR(30) | có | FK `khu_vuc_dung_chung`, `idx_dongho_khuvuc`; `chk_dongho_xor` (có sẵn) |
| `loai_dong_ho` | VARCHAR(20) | không | `'Điện'`, `'Nước'` (có sẵn) |
| `vi_tri_lap_dat` | VARCHAR(150) | không | có sẵn |
| `trang_thai_dong_ho` * | VARCHAR(40) | không | CHECK `'Đang hoạt động'`, `'Ngừng sử dụng'` |
| `so_seri` * | VARCHAR(50) | có | `chk_dongho_so_seri`: khớp `^[A-Z0-9./-]{1,50}$` |
| `chi_so_ban_dau` * | NUMERIC(12,2) | không | `>= 0` |
| `ngay_lap_dat` * | DATE | không | |
| `chi_so_cuoi` * | NUMERIC(12,2) | có | `>= 0`; `null` ở đồng hồ đã ngừng nghĩa là không đọc được |
| `ngay_ngung` * | DATE | có | `>= ngay_lap_dat` |
| `ly_do_ngung` * | VARCHAR(500) | có | |
| `ma_dong_ho_thay_cho` * | VARCHAR(30) | có | FK chính bảng `fk_dongho_thay_cho`; `uq_dong_ho_thay_cho` UNIQUE |
| `ma_nvbql_cap_nhat` * | VARCHAR(30) | có | FK `nhan_vien_bql`, có index |
| `tao_luc` *, `cap_nhat_luc` * | TIMESTAMPTZ | không | `DEFAULT now()`; ứng dụng ghi từ `Clock` |

Ràng buộc thêm:
- `chk_dongho_ngung`: đang hoạt động thì `ngay_ngung`, `ly_do_ngung`, `chi_so_cuoi` đều `null`; đã ngừng thì `ngay_ngung` và `ly_do_ngung` khác `null`.
- `uq_dong_ho_can_ho_loai_hoat_dong`: unique `(ma_can_ho, loai_dong_ho) WHERE ma_can_ho IS NOT NULL AND trang_thai_dong_ho = 'Đang hoạt động'`.
- `uq_dong_ho_so_seri_hoat_dong`: unique `(so_seri) WHERE so_seri IS NOT NULL AND trang_thai_dong_ho = 'Đang hoạt động'`.

Bảng chưa có dòng nào ở mọi môi trường (không seed, không API ghi), nên cột `NOT NULL` mới thêm thẳng và không cần chuyển dữ liệu. Quan hệ: `can_ho` 1:N, `khu_vuc_dung_chung` 1:N, `dong_ho_tieu_thu` 1:N `bang_ghi_chi_so` (mỗi kỳ tối đa một), tự tham chiếu 0..1:0..1.

### State transitions

```
(lắp)           ──► Đang hoạt động
Đang hoạt động  ── ngừng ──► Ngừng sử dụng (cuối)
Đang hoạt động  ── thay  ──► Ngừng sử dụng (cuối) + dòng mới Đang hoạt động
```

### Kiến trúc phân hệ

- `chiso` mới: `controller` (`DongHoController`, `DongHoCanHoController`), `dto`, `repository` (`DongHoQuery`, `DongHoGhi`, bằng `JdbcClient`), `service` (tra cứu, lắp, sửa, ngừng, thay, kiểm nhập liệu, góc nhìn, lỗi, mã lỗi, chi tiết nhật ký; mỗi lớp dưới 200 dòng). Việc ngừng dùng chung cho `stop` và `replace`.
- Gọi một chiều sang: `auth.PhamViTruyCapService`, `auth.CuTruDinhDanhService` (`maNvbqlCua`, `hoTenNvbqlTheoMa`), `canho.CanHoCuTruService` (`maToaNhaCua`, `khoaVaDocTrangThai`, `maCanHoThuocBoLoc`) và một service công khai mới `canho.ViTriLapService`: `toaNhaCuaCanHo(Collection)` trả map mã căn sang mã tòa; `khuVucThuocToa(Collection maToaNha)` và `khuVuc(maKhuVuc)` trả mã, tên, mã tòa.
- `chiso` chỉ SQL trên `dong_ho_tieu_thu` và `bang_ghi_chi_so`. Lọc tòa: lấy tập mã căn và mã khu vực từ `canho` rồi `IN` (tập rỗng thì bỏ nhánh đó, cả hai rỗng thì không truy vấn).
- `nhatky`: thêm bốn `LoaiThaoTac` và `DoiTuongTacDong.dongHo`.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/meters` | GET | bộ lọc AC-3 | `PageResponse<DongHoResponse>` | BQL, KT | 400, 404 |
| `/api/v1/apartments/{apartmentId}/meters` | GET | path | `DongHoCanHoResponse` | BQL, BQT, KE_TOAN, CU_DAN | 404 |
| `/api/v1/meters` | POST | body AC-7 | 201 `DongHoResponse` | BQL | 400, 404, 409 `CHISO_CAN_DA_CO_DONG_HO`, `CHISO_TRUNG_SO_SERI` |
| `/api/v1/meters/{meterId}` | PUT | body AC-10 | `DongHoResponse` | BQL | 400, 404, 409, 422 `CHISO_DA_CO_BAN_GHI`, `CHISO_NGAY_KHONG_HOP_LE` |
| `/api/v1/meters/{meterId}/stop` | POST | body AC-11 | `DongHoResponse` | BQL | 400, 404, 409 `CHISO_DONG_HO_DA_NGUNG`, 422 `CHISO_CHI_SO_CUOI_NHO_HON`, `CHISO_NGAY_KHONG_HOP_LE` |
| `/api/v1/meters/{meterId}/replace` | POST | body AC-12 | 201 `DongHoResponse` (mới) | BQL | như stop, thêm 409 `CHISO_TRUNG_SO_SERI` |

Body ghi đọc qua `JsonNode` như spec 0016, record request chỉ để sinh OpenAPI.

### Value sourcing

| Action | Value | Source |
|---|---|---|
| mọi luồng | `homNay`, `bayGio`, `kyHienTai` | bean `Clock` |
| lắp, thay | `maDongHo` | `seq_dong_ho_tieu_thu` qua `INSERT ... RETURNING` |
| mọi thao tác ghi | `ma_nvbql_cap_nhat`, người thực hiện | `maNvbqlCua(phamVi.maNguoiDung())`, `phamVi.maNguoiDung()` |
| đọc | `maToaNha` | căn: `ViTriLapService.toaNhaCuaCanHo`; khu vực: `ViTriLapService` |
| đọc | `tenKhuVuc` | `ViTriLapService` |
| đọc | `tinhTrangKy` | `bang_ghi_chi_so.trang_thai_ghi` của `kyHienTai`, ánh xạ ở Thuật ngữ |
| đọc, ngừng, thay | `chiSoGanNhat` | bản ghi `'Đã ghi nhận'` kỳ lớn nhất, nếu không `chi_so_ban_dau` |
| đọc | `maDongHoThayThe` | dòng có `ma_dong_ho_thay_cho` bằng mã này |
| đọc | `hoTenNguoiCapNhat` | `hoTenNvbqlTheoMa` gom một lần; `null` khi dòng chưa có người cập nhật hoặc góc nhìn cư dân |
| sửa | đã có bản ghi hay chưa | tồn tại dòng `bang_ghi_chi_so` bất kỳ kỳ nào |
| thay | loại, nơi lắp, vị trí mặc định của đồng hồ mới | dòng cũ đọc dưới khóa |
| UI đếm nhanh | bốn số đếm | `totalItems` của `GET /meters?tinhTrangKy=...&size=1` với cùng `maToaNha`, `loaiDongHo`, `noiLap` (như `/ho-so-cu-tru`) |
| UI lọc và lắp | danh sách tòa, căn, khu vực | `GET /buildings`, `GET /apartments?q=`, `GET /common-areas` |
| UI ngày mặc định | hôm nay | ô ngày để trống, server lấy `homNay`; gợi ý trên ô ghi rõ điều này |

`/buildings` đã mở cho BQL và kỹ thuật; `/apartments` chỉ cần ở hộp thoại lắp của BQL.

### Key invariants

- Mỗi căn tối đa một đồng hồ đang hoạt động mỗi loại; seri không trùng giữa đồng hồ đang hoạt động (service và index).
- Đồng hồ đã ngừng không đổi nữa. Một đồng hồ cũ được thay tối đa một lần.
- Đồng hồ thay thế cùng loại, cùng nơi lắp với đồng hồ cũ.
- Mọi transaction ghi: nếu đồng hồ gắn căn thì khóa dòng `can_ho` trước, rồi `SELECT ... FOR UPDATE` dòng đồng hồ (khu vực chung chỉ khóa dòng đồng hồ). `ma_can_ho` không đổi nên đọc không khóa để tìm căn là an toàn.
- Khi thay, `UPDATE` dòng cũ trước `INSERT` dòng mới (index một phần không hoãn được).
- Không lưu `tinhTrangKy` vào database.
- Hợp đồng cho tính năng 21: ghi chỉ số phải khóa dòng đồng hồ theo cùng thứ tự và từ chối đồng hồ đã ngừng; `chi_so_ky_truoc` của lần ghi đầu là `chi_so_ban_dau`.

### Security model

- Danh sách toàn tòa: BQL và kỹ thuật, theo `maToaNha`. Kế toán bị 403 cho tới tính năng 23.
- Theo căn: nhân viên theo tòa, cư dân theo căn đang cư trú; ngoài phạm vi luôn 404. Cư dân không thấy lịch sử, lý do, chỉ số tiêu thụ, tên nhân viên.
- Ghi: chỉ BQL, có nhật ký kiểm toán. Không có dữ liệu cá nhân mới.

### Configuration required

Không có biến môi trường mới.

### Critical test scenarios

- Happy path: BQL lắp đồng hồ điện cho `A-0102`, thấy trong `GET /meters` với `'Chưa ghi'`, thay nó, danh sách mặc định chỉ còn cái mới, `daNgung` của căn có cái cũ, verifies **AC-2**, **AC-4**, **AC-7**, **AC-12**, **AC-13**, **AC-15**
- Failure case: hai luồng cùng lắp đồng hồ điện cho một căn cho đúng một 201; hai luồng cùng seri trên hai khu vực cho đúng một 201; hai luồng cùng thay một đồng hồ cho đúng một 201 và một 409; thay với seri đã dùng thì đồng hồ cũ vẫn hoạt động, verifies **AC-9**, **AC-12**, **AC-14**
- Failure case: chỉ số cuối nhỏ hơn gần nhất 422; không đọc được kèm số 400; ngày ngừng trước ngày lắp hoặc trước tháng của bản ghi mới nhất 422; sửa chỉ số ban đầu khi đã có bản ghi 422, sửa vị trí vẫn 200, verifies **AC-10**, **AC-11**
- Kỳ: `Clock` đặt `2026-11-30T17:30Z` cho `kyHienTai = '2026-12'`; bản ghi tháng 11 không làm đồng hồ thành `'Đã ghi'`; đủ bốn giá trị `tinhTrangKy` và bộ lọc tương ứng, verifies **AC-3**, **AC-4**
- Auth: kế toán gọi `GET /meters` 403; kỹ thuật gọi `POST` 403; cư dân thấy đúng trường rút gọn của căn mình, căn khác 404, verifies **AC-2**, **AC-5**, **AC-6**, **AC-7**
- UI (Vitest): menu `/chi-so` theo vai trò; nút đếm đặt bộ lọc trên URL; kỹ thuật không thấy nút ghi; ô chỉ số cuối tắt khi chọn không đọc được; lỗi gắn đúng ô, verifies **AC-17**, **AC-18**, **AC-19**

## Build plan

Theo Tracer Bullet, ba mốc backend rồi hai mốc frontend:

1. **Backend đường mỏng**: `V21`, `SchemaMigrationTest`, package `chiso`, `canho.ViTriLapService`, `GET /meters` (đủ response, phân trang, lọc tòa), `POST /meters` kèm khóa, chống trùng, nhật ký. Satisfies **AC-1**, **AC-2**, **AC-4**, **AC-7**, **AC-8**, **AC-9**, **AC-14**, **AC-15**
2. **Backend vòng đời**: `PUT`, `stop`, `replace`, test song song, ba mã nhật ký còn lại. Satisfies **AC-10**, **AC-11**, **AC-12**, **AC-13**, **AC-14**, **AC-15**
3. **Backend đọc đủ và seed**: bộ lọc còn lại của `GET /meters`, `GET /apartments/{id}/meters` theo góc nhìn, `R__seed_06_chi_so.sql`, `mvnw verify`. Satisfies **AC-3**, **AC-5**, **AC-6**, **AC-16**
4. **Frontend hiển thị**: `pnpm gen:api`, `frontend/src/lib/chi-so.ts`, trang `/chi-so` với bộ lọc và đếm nhanh, ma trận menu, khối ở trang căn. Satisfies **AC-17**, **AC-18**, **AC-20**
5. **Frontend thao tác và hoàn tất**: bốn hộp thoại dùng chung, câu lỗi, kiểm WCAG AA, `pnpm typecheck`, `lint`, `test`, `build`. Satisfies **AC-19**, **AC-20**

## Consequences

**Positive**:
- Sang tháng mới không cần job reset; tình trạng ghi luôn khớp bảng ghi.
- Có đủ chỉ số đầu, cuối và liên kết thay thế để tính năng 21 đến 23 tính tiêu thụ qua lần thay.

**Negative / tradeoffs**:
- Đồng hồ hỏng không được đánh dấu trên thiết bị; sang kỳ sau nó hiện lại `'Chưa ghi'` cho tới khi được thay.
- Không xem được tình trạng kỳ cũ; không sửa được đồng hồ lắp nhầm loại hoặc nơi lắp (phải ngừng rồi lắp lại, để lại một dòng đã ngừng).
- Lọc theo tòa truyền danh sách mã vào `IN`; ổn với quy mô vài nghìn căn.
- Dữ liệu mẫu về tình trạng ghi cũ đi khi sang tháng (tạo lại database để làm mới).

**Neutral**:
- Khác schema gốc trong `sql/`: bảng thêm cột và bỏ hai trạng thái.
- Nhánh `feat/chiso`, commit `feat(chiso): ...`; trang `/chi-so` đã có trong ma trận, bỏ `KE_TOAN` (tính năng 23 thêm lại).

## Follow-up

- [ ] Dòng `/chi-so` trong bảng route của spec 0006 còn ghi `KE_TOAN` (đã cũ từ spec này), để `/sync` đánh dấu.
- [ ] Tính năng 21: tuân hợp đồng ở Key invariants.
- [ ] Tính năng 22: quyết định số phận bản ghi chờ xác minh của đồng hồ đã ngừng, và đồng hồ quay vòng số khi thay.
- [ ] Tính năng 23: cộng `chi_so_cuoi - chiSoGanNhat` của đồng hồ cũ vào tiêu thụ kỳ thay, xử lý trường hợp không đọc được; thêm `KE_TOAN` lại vào `/chi-so`.
