# 0019. Đồng hồ lỗi và xác minh ngoại lệ: báo sự cố theo loại, BQL duyệt với lượng tính ở server theo loại ngoại lệ, từ chối thành đồng hồ lỗi, tính lại dây chuyền khi duyệt kỳ cũ

**Date**: 2026-11-28
**Status**: Accepted

## Summary

Spec này cho kỹ thuật viên báo đồng hồ hỏng, đứt niêm phong hoặc không tiếp cận được, và cho BQL xử lý hàng đợi bản ghi chờ xác minh trên trang mới `/chi-so/xac-minh`. Khi duyệt, BQL chọn loại ngoại lệ (chấp nhận số đọc, quay vòng số, thay đồng hồ, điều chỉnh) và server tự tính lượng tiêu thụ. Khi từ chối, bản ghi thành đồng hồ lỗi, và trong kỳ hiện tại kỹ thuật viên ghi lại được. Duyệt bản ghi của kỳ cũ thì các bản ghi kỳ sau được tính lại mốc (dây chuyền) để lượng tiêu thụ không đếm trùng. Bảng `bang_ghi_chi_so` vẫn giữ ba trạng thái và được thêm tám cột bằng migration `V23` (file đổi cấu trúc database).

## Requirements

**User stories**:
- Là kỹ thuật viên, tôi muốn báo ngay đồng hồ hỏng, đứt niêm phong hoặc không vào được kèm mô tả, để đi tiếp đồng hồ khác và BQL biết mà xử lý.
- Là kỹ thuật viên, tôi muốn ghi lại số cho đồng hồ đã báo lỗi khi đọc được trong cùng kỳ, để kỳ đó không mất số.
- Là nhân viên BQL, tôi muốn thấy mọi bản ghi chờ xác minh của mọi kỳ, duyệt với cách tính phù hợp hoặc từ chối kèm ghi chú, để số liệu tính phí đúng và có dấu vết.

**Thuật ngữ** (dùng lại `homNay`, `bayGio`, `kyHienTai`, `chiSoGanNhat`, thứ tự khóa của 0017 và `chiSoKyTruoc`, `mucSoSanh`, `PhanLoaiChiSo`, số kiểu Việt Nam của 0018):
- *Loại sự cố* (`loaiSuCo`): `'Đồng hồ hỏng'`, `'Đứt niêm phong'`, `'Không tiếp cận được'`. API dùng đúng các giá trị này.
- *Kết quả xác minh*: API gửi `ketQua` là `DUYET` hoặc `TU_CHOI`; database lưu `ket_qua_xac_minh` là `'Đã duyệt'` hoặc `'Từ chối'`.
- *Loại ngoại lệ* (`loaiNgoaiLe`) và công thức lượng, với `t` là `chi_so_ky_truoc` đang lưu, `v` là `chi_so_hien_tai`:
  - `'Chấp nhận số đọc'`: `v - t`, cần `v >= t`.
  - `'Quay vòng số'`: `giaTriQuayVong - t + v`, cần `v < t` và `giaTriQuayVong > t`.
  - `'Thay đồng hồ'`: `(chiSoCuoiCu - t) + (v - chiSoDauMoi)`, cần `chiSoCuoiCu >= t` và `chiSoDauMoi <= v`.
  - `'Điều chỉnh'`: `luongTieuThu` do BQL nhập.
  - Mọi loại: lượng tính ra phải từ 0 đến 9999999999.99.
- *Bản ghi chờ cũ hơn* của bản ghi K: bản ghi `'Chờ xác minh ngoại lệ'` cùng đồng hồ có `ky_ghi_chi_so` nhỏ hơn kỳ của K.
- *Dây chuyền* của K (khi duyệt K với số `v`): các bản ghi cùng đồng hồ có kỳ lớn hơn kỳ của K, xếp theo kỳ tăng dần, tới và gồm bản ghi `'Đã ghi nhận'` đầu tiên (gọi là N). Không có N thì là mọi bản ghi sau K.

**Acceptance criteria**:

*Schema*

- **AC-1**: `V23__xac_minh_chi_so.sql` sửa `bang_ghi_chi_so` (không sửa `V3`, `V21`, `V22`) theo mục Data model sketch: thêm tám cột, bỏ rồi tạo lại `chk_bgcs_da_ghi_nhan` và `chk_bgcs_dong_ho_loi`, thêm các CHECK mới và index một phần cho hàng đợi. Trước khi thêm CHECK, `UPDATE` mọi dòng `'Chưa ghi nhận/Đồng hồ lỗi'` chưa có `loai_su_co` thành `'Đồng hồ hỏng'`, để mọi dòng seed đang có ở database dev qua được mà không cần tạo lại database. `SchemaMigrationTest` kiểm cột, ràng buộc, index mới, và chèn dòng vi phạm từng CHECK đều bị từ chối, kiểm cả tên ràng buộc chặn dòng đó. PostgreSQL kiểm các CHECK theo thứ tự tên, nên ca nào bị một CHECK khác chặn trước (dòng có `ket_qua_xac_minh` lạ bị `chk_bgcs_ket_qua` chặn trước `chk_bgcs_ket_qua_gia_tri`) thì chỉ kiểm SQLSTATE `23514`. Một dòng đúng của mỗi loại ngoại lệ, từ chối và báo sự cố đều qua.

*Báo sự cố (API-UC03-04)*

- **AC-2**: `POST /api/v1/meter-readings/exception-report`, chỉ `KY_THUAT`, body `{ maDongHo, kyGhiChiSo, loaiSuCo, ghiChu, chiSoHienTai? }`. Thành công thì thêm một dòng với `ma_nv_ky_thuat` của người gọi, `chi_so_ky_truoc = chiSoKyTruoc` đọc dưới khóa, `thoi_gian_ghi = bayGio`, `loai_su_co = loaiSuCo`, `ghi_chu_bat_thuong = ghiChu`, `tang_bat_thuong = false`, `luong_tieu_thu = null`:
  - `'Đứt niêm phong'`: `trang_thai_ghi = 'Chờ xác minh ngoại lệ'`, `chi_so_hien_tai = chiSoHienTai`.
  - Hai loại còn lại: `trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi'`, `chi_so_hien_tai = null`.
  - Không phân loại số đọc và không cần xác nhận hai bước (đứt niêm phong luôn vào chờ). Ghi nhật ký, trả 201 `"Báo sự cố đồng hồ thành công"` với `BanGhiChiSoResponse`.
- **AC-3**: Kiểm 400 `VALIDATION_FAILED` như AC-4 của 0018 (một lỗi mỗi trường, theo thứ tự body, chuỗi đổi NFC và cắt hai đầu, sai kiểu JSON là `"Giá trị không hợp lệ"`, body không phải object thì không có `errors`):
  - `maDongHo`, `kyGhiChiSo`: đúng như AC-4 của 0018.
  - `loaiSuCo`: thiếu thì `"Vui lòng chọn loại sự cố"`; không thuộc ba giá trị thì `"Loại sự cố không hợp lệ"`.
  - `ghiChu`: bắt buộc, `"Vui lòng mô tả sự cố"`; tối đa 500 ký tự (code point), `"Tối đa 500 ký tự"`.
  - `chiSoHienTai`: với `'Đứt niêm phong'` thì bắt buộc (`"Vui lòng nhập chỉ số"`) và cùng miền giá trị, cùng câu lỗi với AC-4 của 0018; với hai loại còn lại mà vẫn gửi thì `"Chỉ nhập chỉ số khi đồng hồ đứt niêm phong"`.
- **AC-4**: Luật sau khi khóa, theo thứ tự: đồng hồ đã ngừng 409 `CHISO_DONG_HO_DA_NGUNG`; `kyGhiChiSo` khác `kyHienTai` 422 `CHISO_SAI_KY` (cùng câu của 0018); đã có bản ghi `(maDongHo, kyHienTai)` ở bất kỳ trạng thái nào 409 `CHISO_DA_GHI_KY_NAY`, kể cả khi vi phạm `uq_bgcs_dongho_ky` lọt qua khóa (đổi bằng `common.error.LoiCoSoDuLieu`, ở ngoài transaction).

*Hàng đợi (ngoài 81 API)*

- **AC-5**: `GET /api/v1/meter-readings`, `@ChoPhep(BAN_QUAN_LY)`, trả `PageResponse<BanGhiHangDoiResponse { banGhi: BanGhiChiSoResponse, dongHo: DongHoResponse }>`, `message` `"Lấy danh sách bản ghi thành công"`. Chỉ gồm bản ghi của đồng hồ có nơi lắp thuộc tòa trong phạm vi người gọi, gồm cả đồng hồ đã ngừng, ở mọi kỳ. Tham số, đều không bắt buộc:
  - `trangThaiGhi`: lặp được, chỉ nhận `'Chờ xác minh ngoại lệ'` và `'Chưa ghi nhận/Đồng hồ lỗi'`, vắng thì là `'Chờ xác minh ngoại lệ'`.
  - `maToaNha`, `loaiDongHo`, `q`: như AC-3 của 0017.
  - `kyGhiChiSo`: khớp `^[0-9]{4}-(0[1-9]|1[0-2])$`.
  - `conLoi`: boolean, vắng là `false`. Khi `true`, chỉ giữ bản ghi `'Chưa ghi nhận/Đồng hồ lỗi'` là bản ghi có kỳ lớn nhất của một đồng hồ `'Đang hoạt động'` (đồng hồ còn lỗi, chưa được thay và chưa ghi được kỳ nào sau đó); bản ghi chờ bị loại khỏi kết quả.
  - `page`, `size`, `sort`: `sort` cho phép `kyGhiChiSo` và `noiLap`, mặc định `kyGhiChiSo,asc`. Khóa phụ cố định: sắp theo `kyGhiChiSo` thì thêm thứ tự `noiLap` tăng dần của 0017 rồi `ma_ban_ghi ASC`; sắp theo `noiLap` thì thêm `ky_ghi_chi_so ASC` rồi `ma_ban_ghi ASC`.
  - Giá trị sai gộp vào một 400 `VALIDATION_FAILED`, chuỗi rỗng coi như không gửi, giá trị lặp của `trangThaiGhi` gộp làm một. `maToaNha` ngoài phạm vi trả 404 (kiểm sau 400). `dongHo` là `DongHoResponse` đủ trường (góc nhìn nhân viên). Tên người và thông tin đồng hồ lấy theo lô, số truy vấn không tăng theo số dòng.

*Xác minh (API-UC03-05)*

- **AC-6**: `PUT /api/v1/meter-readings/{readingId}/verify-exception`, chỉ `BAN_QUAN_LY`, body `{ ketQua, loaiNgoaiLe?, giaTriQuayVong?, chiSoCuoiCu?, chiSoDauMoi?, luongTieuThu?, ghiChuXacMinh }`. `readingId` và cách tìm bản ghi (một lần đọc không khóa để biết đồng hồ) như AC-7 của 0018; sai định dạng, không tồn tại hoặc ngoài phạm vi trả 404. Kiểm 400 theo thứ tự body:
  - `ketQua`: bắt buộc, thuộc `DUYET`, `TU_CHOI`: `"Vui lòng chọn kết quả xác minh"`.
  - `loaiNgoaiLe`: với `DUYET` thì bắt buộc (`"Vui lòng chọn loại ngoại lệ"`) và thuộc bốn giá trị (`"Loại ngoại lệ không hợp lệ"`); với `TU_CHOI` mà vẫn gửi thì `"Chỉ chọn loại ngoại lệ khi duyệt"`.
  - `giaTriQuayVong`: bắt buộc khi loại là `'Quay vòng số'`, số JSON lớn hơn 0, tối đa 10000000000, tối đa 2 chữ số thập phân: `"Giá trị quay vòng phải lớn hơn 0, tối đa 10000000000 và tối đa 2 chữ số thập phân"`.
  - `chiSoCuoiCu`, `chiSoDauMoi`: bắt buộc khi loại là `'Thay đồng hồ'`, cùng miền giá trị và câu lỗi của chỉ số trong 0018.
  - `luongTieuThu`: bắt buộc khi loại là `'Điều chỉnh'`, từ 0 đến 9999999999.99, tối đa 2 chữ số thập phân: `"Lượng tiêu thụ phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân"`.
  - Một trong bốn trường số trên gửi kèm khi loại không dùng nó (kể cả khi `TU_CHOI`): `"Trường này không dùng cho kết quả đã chọn"`. Thiếu một trường bắt buộc: `"Vui lòng nhập giá trị"`. Khi `ketQua` hoặc `loaiNgoaiLe` sai hay thiếu, bốn trường số chỉ được kiểm kiểu và miền giá trị, không kiểm có hay không.
  - `ghiChuXacMinh`: bắt buộc, `"Vui lòng nhập ghi chú xác minh"`; tối đa 500 ký tự, `"Tối đa 500 ký tự"`.
- **AC-7**: Khóa theo thứ tự: dòng `can_ho` (nếu có), dòng đồng hồ (dùng `KhoaDongHo` của 0017, chạy được cả với đồng hồ đã ngừng), rồi `SELECT ... FOR UPDATE` bản ghi K và mọi bản ghi sau K của đồng hồ, xếp theo kỳ tăng dần. Sau khóa, luật theo thứ tự:
  - K không còn `'Chờ xác minh ngoại lệ'`: 409 `CHISO_KHONG_CHO_XAC_MINH` (`"Bản ghi này không còn chờ xác minh"`).
  - `TU_CHOI`: hết luật (từ chối được bản ghi ở bất kỳ kỳ nào, kể cả khi còn bản ghi chờ cũ hơn).
  - `DUYET` mà có bản ghi chờ cũ hơn: 422 `CHISO_CON_BAN_GHI_CU_HON`, câu `"Còn bản ghi chờ xác minh của kỳ {MM/yyyy}. Vui lòng xử lý kỳ đó trước."` với kỳ của bản ghi chờ cũ nhất.
  - `DUYET` mà `chi_so_hien_tai` là `null` (dòng seed cũ): 422 `CHISO_THIEU_CHI_SO` (`"Bản ghi không có chỉ số, chỉ từ chối được"`).
  - Điều kiện của loại ngoại lệ (Thuật ngữ) sai: 422 `CHISO_DAU_VAO_XAC_MINH`, mỗi điều kiện sai một mục `errors`, số in kiểu Việt Nam:
    - `'Chấp nhận số đọc'` với `v < t`: mục trên `loaiNgoaiLe`, `"Chỉ số {v} nhỏ hơn chỉ số kỳ trước ({t}), không chấp nhận nguyên số được"`.
    - `'Quay vòng số'` với `v >= t`: mục trên `loaiNgoaiLe`, `"Chỉ số {v} không nhỏ hơn chỉ số kỳ trước ({t}), không phải quay vòng số"`. Với `giaTriQuayVong <= t`: mục trên `giaTriQuayVong`, `"Giá trị quay vòng phải lớn hơn chỉ số kỳ trước ({t})"`.
    - `'Thay đồng hồ'`: mục trên `chiSoCuoiCu`, `"Chỉ số cuối của đồng hồ cũ không được nhỏ hơn chỉ số kỳ trước ({t})"`; mục trên `chiSoDauMoi`, `"Chỉ số đầu của đồng hồ mới không được lớn hơn chỉ số hiện tại ({v})"`.
    - Lượng tính ra vượt 9999999999.99: mục trên `loaiNgoaiLe`, `"Lượng tiêu thụ tính ra ({luong}) vượt 9999999999,99"`.
  - Đồng hồ đã ngừng, `chi_so_cuoi` khác `null` và `v > chi_so_cuoi`: 422 `CHISO_VUOT_CHI_SO_CUOI`, câu `"Chỉ số {v} lớn hơn chỉ số cuối lúc ngừng đồng hồ ({chiSoCuoi})"`.
  - Bản ghi N của dây chuyền có `chi_so_hien_tai < v`: 422 `CHISO_TINH_LAI_AM`, câu `"Bản ghi kỳ {MM/yyyy} có chỉ số {vN} nhỏ hơn số đang duyệt ({v}). Vui lòng xem lại trước khi duyệt."`.
- **AC-8**: Thành công, cả hai kết quả: `ket_qua_xac_minh`, `ma_nvbql_xac_minh = maNvbqlCua(phamVi.maNguoiDung())`, `xac_minh_luc = bayGio`, `ghi_chu_xac_minh = ghiChuXacMinh`. Không đổi `chi_so_hien_tai`, `chi_so_ky_truoc`, `ghi_chu_bat_thuong`, `loai_su_co`, `ma_nv_ky_thuat`, `thoi_gian_ghi`, `ma_nguoi_sua`, `sua_luc`, `ly_do_chinh_sua`. Được làm với bản ghi ở mọi kỳ và với đồng hồ đã ngừng.
  - `DUYET`: `trang_thai_ghi = 'Đã ghi nhận'`, `luong_tieu_thu` theo công thức của loại, `tang_bat_thuong = false`, `loai_ngoai_le` cùng đúng các cột đầu vào của loại đó. Rồi tính lại dây chuyền (AC-9). Trả 200 `"Duyệt ngoại lệ thành công"`.
  - `TU_CHOI`: `trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi'`, giữ `chi_so_hien_tai`, `luong_tieu_thu = null`. Không tính lại gì (các bản ghi sau K vốn đã bỏ qua K). Trả 200 `"Từ chối bản ghi thành công"`.
  - `data` là `BanGhiChiSoResponse` của K. Hai BQL cùng xác minh một bản ghi thì đúng một 200 và một 409 `CHISO_KHONG_CHO_XAC_MINH`.
- **AC-9**: Tính lại dây chuyền (chỉ khi `DUYET`, cùng transaction): mỗi bản ghi trong dây chuyền của K có `chi_so_ky_truoc = v`. Bản ghi N (nếu có) có `luong_tieu_thu = chi_so_hien_tai - v`, giữ nguyên `tang_bat_thuong`, `trang_thai_ghi` và các cột khác. Bản ghi chờ và bản ghi lỗi trong dây chuyền chỉ đổi mốc, giữ trạng thái. Nhờ luật thứ tự khi duyệt (AC-7; một bản ghi kỳ sau bị từ chối thì là bản ghi lỗi, không có `'Đã duyệt'`), không bản ghi nào trong dây chuyền có `ket_qua_xac_minh = 'Đã duyệt'`; service vẫn kiểm và ném `IllegalStateException` nếu gặp. Không bản ghi nào có `ma_nguoi_sua` hay `sua_luc` đổi vì việc tính lại.

*Đổi luồng sửa chỉ số của 0018 (AC-7, AC-8 của 0018)*

- **AC-10**: `PUT /api/v1/meter-readings/{readingId}`:
  - Bỏ 409 `CHISO_BAN_GHI_KHONG_SUA_DUOC`: bản ghi `'Chưa ghi nhận/Đồng hồ lỗi'` của kỳ hiện tại sửa được (ghi lại). Nó luôn tính là có đổi. Thành công thì gán `null` cho `ket_qua_xac_minh`, `ma_nvbql_xac_minh`, `xac_minh_luc`, `ghi_chu_xac_minh`, rồi:
    - `loai_su_co` là `'Đồng hồ hỏng'` hoặc `'Không tiếp cận được'`: gán `null` cho `loai_su_co`, phân loại so với `chi_so_ky_truoc` đang lưu như 0018.
    - `loai_su_co` là `'Đứt niêm phong'` (bản ghi đã bị từ chối): giữ `loai_su_co`, kết quả luôn là `'Chờ xác minh ngoại lệ'` theo luật đứt niêm phong ở dưới, nên BQL phải duyệt lại.
  - Gỡ mã `CHISO_BAN_GHI_KHONG_SUA_DUOC` khỏi `ChiSoErrorCodes` và `error-messages.ts`.
  - Bản ghi có `ket_qua_xac_minh = 'Đã duyệt'`: 409 `CHISO_DA_XAC_MINH` (`"Bản ghi đã được BQL xác minh, không sửa được"`).
  - Bản ghi có `loai_su_co = 'Đứt niêm phong'` (đang chờ, hoặc bị từ chối và đang ghi lại): sửa cho kết quả `'Chờ xác minh ngoại lệ'`, `luong_tieu_thu = null`, `tang_bat_thuong = false` bất kể phân loại, bỏ qua bước xác nhận bất thường. `ghiChu` gửi lên rỗng thì 422 `CHISO_CAN_GHI_CHU` với mục `errors` trên `ghiChu`, câu `"Vui lòng ghi chú lý do bất thường"`.
  - Thứ tự luật sau khóa: đồng hồ đã ngừng 409; đã xác minh 409; khác kỳ 422 `CHISO_HET_KY_SUA`; không có gì đổi 200; `CHISO_CAN_GHI_CHU`; phân loại và xác nhận như 0018.
  - `POST /api/v1/meter-readings` giữ nguyên: đồng hồ có bản ghi lỗi kỳ hiện tại vẫn nhận 409 `CHISO_DA_GHI_KY_NAY`.

*Bản ghi trả về và nhật ký*

- **AC-11**: `BanGhiChiSoResponse` (dùng ở mọi endpoint của 0018 và spec này) thêm `loaiSuCo?`, `ketQuaXacMinh?` (giá trị trong database), `loaiNgoaiLe?`, `giaTriQuayVong?`, `chiSoCuoiCu?`, `chiSoDauMoi?`, `ghiChuXacMinh?`, `hoTenNguoiXacMinh?`, `xacMinhLuc?`. `hoTenNguoiXacMinh` lấy theo lô qua `CuTruDinhDanhService.hoTenNvbqlTheoMa`.
- **AC-12**: Mỗi request thành công có thay đổi tạo đúng một dòng nhật ký, đối tượng `BanGhiChiSo:<maBanGhi>`, request thất bại không ghi, trường `null` và danh sách rỗng ẩn khỏi JSON, `ChiTietNhatKyAnToanTest` xanh:
  - `CHISO_BAO_SU_CO` (`"Báo sự cố đồng hồ"`): `maDongHo`, `kyGhiChiSo`, `loaiSuCo`, `chiSoKyTruoc`, `chiSoHienTai`, `trangThaiGhi`, `ghiChu`.
  - `CHISO_XAC_MINH_NGOAI_LE` (`"Xác minh ngoại lệ"`): `maDongHo`, `kyGhiChiSo`, `ketQua`, `loaiNgoaiLe`, `giaTriQuayVong`, `chiSoCuoiCu`, `chiSoDauMoi`, `chiSoKyTruoc`, `chiSoHienTai`, `luongTieuThu`, `ghiChuXacMinh`, và `banGhiTinhLai`: danh sách `{ maBanGhi, kyGhiChiSo, chiSoKyTruoc: {cu, moi}, luongTieuThu?: {cu, moi} }` theo kỳ tăng dần.
  - `CHISO_SUA_CHI_SO` khi ghi lại bản ghi lỗi: thêm `loaiSuCo` và `ketQuaXacMinh` dạng cũ mới vào các trường đổi, theo cách của 0018.

*Dữ liệu mẫu*

- **AC-13**: `R__seed_06_chi_so.sql` (vẫn chạy lại không nhân đôi):
  - Câu `INSERT` bản ghi lỗi của `SEED-DH-003` có `loai_su_co = 'Đồng hồ hỏng'`.
  - `SEED-DH-007` có một bản ghi `'Chờ xác minh ngoại lệ'` của tháng liền trước tháng lúc seed: `chi_so_ky_truoc = chi_so_ban_dau` (5000), `chi_so_hien_tai = 40`, ghi chú `"Mặt số đã quay về 0"`. Chỉ chèn khi đồng hồ chưa có bản ghi nào và tháng đó không sớm hơn tháng của `ngay_lap_dat`.
  - `SEED-DH-008` có bản ghi kỳ của tháng lúc seed: `'Chờ xác minh ngoại lệ'`, `loai_su_co = 'Đứt niêm phong'`, `chi_so_ky_truoc = 900`, `chi_so_hien_tai = 960`, ghi chú `"Niêm phong bị cắt, số vẫn đọc được"`. Chèn kèm `NOT EXISTS` theo `(ma_dong_ho, ky_ghi_chi_so)`.
  - Vẫn còn đồng hồ chưa ghi kỳ hiện tại (AC-16 của 0017). `mvnw verify` sinh lại `docs/api/openapi.json`; `PhanQuyenCoverageTest` xanh.

*Giao diện*

- **AC-14**: Trang `/chi-so/xac-minh` chỉ cho `BAN_QUAN_LY` (mục mới `"Xác minh chỉ số"` trong `muc-chuc-nang.ts`, `sanSang: true`).
  - Hai tab: `"Chờ xác minh"` (`trangThaiGhi='Chờ xác minh ngoại lệ'`, `sort=kyGhiChiSo,asc`) và `"Đồng hồ lỗi"` (`trangThaiGhi='Chưa ghi nhận/Đồng hồ lỗi'&conLoi=true`, `sort=kyGhiChiSo,desc`; lịch sử lỗi cũ xem ở trang đồng hồ và nhật ký). Mỗi tab hiện số đếm lấy từ `totalItems` của một lần gọi `size=1` với cùng bộ lọc.
  - Bộ lọc tòa, loại, kỳ, `q` và tab lưu trên URL; bảng có phân trang.
  - Mỗi dòng hiện kỳ `MM/yyyy`, nơi lắp (mã căn hoặc tên khu vực), loại, mã đồng hồ, chỉ số kỳ trước, chỉ số hiện tại, loại sự cố, ghi chú của kỹ thuật viên, người ghi, thời gian ghi, và nhãn `"Đã ngừng"` khi đồng hồ đã ngừng.
  - Dòng chờ có nút `"Xác minh"` mở hộp thoại của AC-15.
  - Dòng lỗi có link `"Xem đồng hồ"` tới `/chi-so/[maDongHo]` và nút `"Thay đồng hồ"` mở hộp thoại thay có sẵn của 0017 (đồng hồ ở tab này luôn đang hoạt động nhờ `conLoi`). Dòng bị từ chối hiện `"Bị từ chối"` kèm ghi chú xác minh.
  - Có trạng thái đang tải, rỗng, lỗi kèm Thử lại. Bảng cuộn ngang ở màn rộng 360 px.
- **AC-15**: Hộp thoại xác minh dùng chung, mở từ hàng đợi và từ trang đồng hồ.
  - Hiện đồng hồ, kỳ, chỉ số kỳ trước, chỉ số hiện tại, loại sự cố, ghi chú và người ghi. Chọn kết quả `"Duyệt"` hoặc `"Từ chối"`.
  - Khi duyệt: chọn loại ngoại lệ, rồi chỉ hiện ô của loại đó (ô số theo luật nhập của AC-16 trong 0018). `"Chấp nhận số đọc"` bị tắt kèm câu giải thích khi `v < t`; `"Quay vòng số"` bị tắt kèm câu giải thích khi `v >= t`. Bên dưới có bản xem trước lượng tiêu thụ, tính ở trình duyệt bằng hàm `luongNgoaiLe` trong `frontend/src/lib/xac-minh-chi-so.ts`, cùng công thức với server. Loại `"Thay đồng hồ"` có câu nhắc cập nhật số seri bằng Sửa đồng hồ nếu thiết bị đã đổi.
  - Ô ghi chú xác minh bắt buộc.
  - Bản ghi không có chỉ số thì chỉ chọn được `"Từ chối"`.
  - Lỗi theo trường gắn đúng ô. `CHISO_KHONG_CHO_XAC_MINH` thì đóng hộp thoại và tải lại; `CHISO_CON_BAN_GHI_CU_HON`, `CHISO_VUOT_CHI_SO_CUOI`, `CHISO_TINH_LAI_AM` hiện câu của server ở đầu hộp thoại. Thành công thì báo bằng toast và tải lại danh sách hoặc trang.
- **AC-16**: Trang `/chi-so/[maDongHo]` (đổi AC-15 và AC-17 của 0018):
  - Người có `KY_THUAT`, đồng hồ đang hoạt động, chưa có bản ghi kỳ hiện tại: cạnh form ghi có nút `"Báo sự cố"`. Nút mở form chọn loại sự cố, ô mô tả bắt buộc, và ô chỉ số chỉ hiện khi chọn `"Đứt niêm phong"`. Sau khi gửi thì hiện kết quả (`"Đã báo sự cố: {loại}"`, hoặc `"Chờ BQL xác minh"` cho đứt niêm phong) và nút `"Đồng hồ tiếp theo"` theo đúng AC-17 của 0018, kể cả xử lý `CHISO_SAI_KY` và `CHISO_DA_GHI_KY_NAY`.
  - Bản ghi lỗi kỳ hiện tại, đồng hồ đang hoạt động: hiện loại sự cố và mô tả, hoặc `"Bị từ chối"` kèm ghi chú xác minh và số bị từ chối. `KY_THUAT` và `BAN_QUAN_LY` thấy nút `"Ghi lại chỉ số"`; nút mở form sửa của 0018, có ô lý do, ô ghi chú điền sẵn ghi chú đang lưu.
  - Bản ghi chờ kỳ hiện tại: `BAN_QUAN_LY` thấy thêm nút `"Xác minh"` mở hộp thoại AC-15. Với bản ghi đứt niêm phong, trang ghi rõ `"Bản ghi đứt niêm phong luôn chờ BQL xác minh"`.
  - Bản ghi đã duyệt: hiện `"Đã duyệt: {loại ngoại lệ}"`, các số đầu vào, ghi chú xác minh, người và lúc xác minh. Không có nút Sửa.
- **AC-17**: Bảng `/chi-so` (đổi AC-18 của 0018): dòng `'Không ghi được'` của đồng hồ đang hoạt động có link `"Xem, ghi lại"` (`KY_THUAT` và `BAN_QUAN_LY`). Mọi mã `CHISO_...` mới có câu trong `error-messages.ts`.
- **AC-18**: Mọi phần giao diện mới đạt WCAG AA: dùng được bằng bàn phím, focus nhìn thấy, ô nhập có nhãn, lỗi gắn với ô (`aria-describedby`), hộp thoại giữ focus bên trong và trả focus khi đóng, bản xem trước lượng tiêu thụ đọc được bằng trình đọc màn hình (`aria-live="polite"`).

*Chung*

- **AC-19**: Thứ tự kiểm. Báo sự cố: người gọi còn dòng `nhan_vien_ky_thuat` (không thì 403 `FORBIDDEN`); 400; 404; khóa; AC-4. Xác minh: người gọi còn dòng `nhan_vien_bql` (403); 400; 404; khóa; AC-7. Danh sách: 400; 404. Đồng hồ hoặc bản ghi ngoài phạm vi tòa luôn 404 hoặc không có trong danh sách.

## Decision

**Chosen option**: Option 1: xác minh tại chỗ trên `bang_ghi_chi_so`, giữ ba trạng thái, lượng tiêu thụ do server tính theo loại ngoại lệ với đầu vào lưu thành cột, từ chối thành đồng hồ lỗi, duyệt theo thứ tự kỳ và tính lại dây chuyền.

Đặc tả Excel bị chỉnh có chủ ý:
- Body của `API-UC03-04` và `API-UC03-05` trong Excel là bản chép của `API-UC03-03`, nên được thay bằng body của AC-2 và AC-6.
- `kyGhiChiSo` dạng `YYYY-MM`, như 0018.
- Chưa có ảnh minh chứng (tính năng 24).
- Thêm endpoint danh sách `GET /meter-readings` (ngoài 81 API).

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

`bang_ghi_chi_so` sau `V23` (`*` là mới; các cột khác như 0018):

| Cột | Kiểu | Null | Ràng buộc, ý nghĩa |
|---|---|---|---|
| `ma_nvbql_xac_minh` | VARCHAR(30) | có | có sẵn: FK `fk_bgcs_nvbql` tới `nhan_vien_bql`, index `idx_bang_ghi_chi_so_ma_nvbql_xac_minh` |
| `loai_su_co` * | VARCHAR(30) | có | `chk_bgcs_loai_su_co`: thuộc ba loại sự cố |
| `ket_qua_xac_minh` * | VARCHAR(20) | có | `chk_bgcs_ket_qua_gia_tri`: `'Đã duyệt'`, `'Từ chối'` |
| `loai_ngoai_le` * | VARCHAR(30) | có | `chk_bgcs_loai_ngoai_le_gia_tri`: thuộc bốn loại ngoại lệ |
| `gia_tri_quay_vong` * | NUMERIC(13,2) | có | |
| `chi_so_cuoi_cu` * | NUMERIC(12,2) | có | `chk_bgcs_chi_so_cuoi_cu`: `>= 0` |
| `chi_so_dau_moi` * | NUMERIC(12,2) | có | `chk_bgcs_chi_so_dau_moi`: `>= 0` |
| `ghi_chu_xac_minh` * | TEXT | có | tối đa 500 ký tự ở service |
| `xac_minh_luc` * | TIMESTAMPTZ | có | ứng dụng ghi từ `Clock` |

Index mới `idx_bgcs_cho_xac_minh` trên `(ky_ghi_chi_so) WHERE trang_thai_ghi = 'Chờ xác minh ngoại lệ'`.

Luật viết CHECK: một CHECK chỉ chặn dòng khi biểu thức ra `false`; ra `NULL` thì dòng lặng lẽ qua. Vì vậy mọi so sánh trên cột có thể `NULL` dùng `IS NOT DISTINCT FROM` (hoặc `IS DISTINCT FROM`), hay kiểm `IS NOT NULL` trước, không dùng `=`, `<`, `<=` trần. `V23` phải viết đúng các biểu thức dưới đây.

CHECK viết lại (bỏ bản của `V22` rồi tạo lại cùng tên):
- `chk_bgcs_da_ghi_nhan`: `trang_thai_ghi <> 'Đã ghi nhận' OR (chi_so_hien_tai IS NOT NULL AND luong_tieu_thu IS NOT NULL AND COALESCE(CASE COALESCE(loai_ngoai_le, 'Chấp nhận số đọc') WHEN 'Chấp nhận số đọc' THEN luong_tieu_thu = chi_so_hien_tai - chi_so_ky_truoc WHEN 'Quay vòng số' THEN luong_tieu_thu = gia_tri_quay_vong - chi_so_ky_truoc + chi_so_hien_tai WHEN 'Thay đồng hồ' THEN luong_tieu_thu = (chi_so_cuoi_cu - chi_so_ky_truoc) + (chi_so_hien_tai - chi_so_dau_moi) WHEN 'Điều chỉnh' THEN true END, false))`. `COALESCE(..., false)` để một cột đầu vào `NULL` làm CHECK hỏng thay vì lặng lẽ qua.
- `chk_bgcs_dong_ho_loi`: `trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi' OR (luong_tieu_thu IS NULL AND (chi_so_hien_tai IS NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Từ chối'))`.

CHECK mới:
- `chk_bgcs_nguon_loi`: `trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi' OR loai_su_co IS NOT NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Từ chối'`.
- `chk_bgcs_dut_niem_phong`: `loai_su_co IS DISTINCT FROM 'Đứt niêm phong' OR (chi_so_hien_tai IS NOT NULL AND (trang_thai_ghi <> 'Đã ghi nhận' OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Đã duyệt'))`.
- `chk_bgcs_su_co_khong_so`: `loai_su_co IS NULL OR loai_su_co NOT IN ('Đồng hồ hỏng', 'Không tiếp cận được') OR (trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi' AND chi_so_hien_tai IS NULL)`. Hai loại sự cố này không bao giờ có số đọc, kể cả sau khi bị từ chối.
- `chk_bgcs_xac_minh_du`: `num_nulls(ket_qua_xac_minh, ma_nvbql_xac_minh, xac_minh_luc, ghi_chu_xac_minh) IN (0, 4)` (bốn cột cùng `NULL` hoặc cùng khác `NULL`).
- `chk_bgcs_xac_minh_khong_tang`: `NOT tang_bat_thuong OR ket_qua_xac_minh IS NULL` (bản ghi đã xác minh luôn có `tang_bat_thuong = false`, AC-8).
- `chk_bgcs_ket_qua`: `ket_qua_xac_minh IS NULL OR (ket_qua_xac_minh = 'Đã duyệt' AND trang_thai_ghi = 'Đã ghi nhận' AND loai_ngoai_le IS NOT NULL) OR (ket_qua_xac_minh = 'Từ chối' AND trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi' AND loai_ngoai_le IS NULL)`.
- `chk_bgcs_ngoai_le_dau_vao`: `(gia_tri_quay_vong IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Quay vòng số') AND (chi_so_cuoi_cu IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Thay đồng hồ') AND (chi_so_dau_moi IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Thay đồng hồ')`.
- `chk_bgcs_ngoai_le_da_duyet`: `loai_ngoai_le IS NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Đã duyệt'`.
- `chk_bgcs_quay_vong`: `gia_tri_quay_vong IS NULL OR (chi_so_hien_tai IS NOT NULL AND chi_so_hien_tai < chi_so_ky_truoc AND gia_tri_quay_vong > chi_so_ky_truoc)`.
- `chk_bgcs_chi_so_cuoi_cu`, `chk_bgcs_chi_so_dau_moi`: `>= 0`.
- `chk_bgcs_thay_dong_ho`: `chi_so_cuoi_cu IS NULL OR (chi_so_hien_tai IS NOT NULL AND chi_so_dau_moi IS NOT NULL AND chi_so_cuoi_cu >= chi_so_ky_truoc AND chi_so_dau_moi <= chi_so_hien_tai)`. Tự đứng được, không dựa vào `chk_bgcs_ngoai_le_dau_vao`.

`chk_bgcs_luongtieuthu` (`>= 0`, có sẵn ở `V3`) giữ cho lượng điều chỉnh và lượng tính ra không âm. Giới hạn trên của `gia_tri_quay_vong` (10000000000) và của các số khác chỉ kiểm ở service; `chk_bgcs_ket_qua_gia_tri` không bao giờ là ràng buộc chặn trước (`chk_bgcs_ket_qua` đã chặn mọi giá trị lạ), giữ lại để ghi rõ hai giá trị hợp lệ. Ba dòng seed cũ đều qua: dòng lỗi được `UPDATE` sang `'Đồng hồ hỏng'` trước khi thêm CHECK, các dòng khác có mọi cột mới là `null`. Quan hệ không đổi; lịch sử ghi lại, từ chối và tính lại chỉ nằm ở nhật ký kiểm toán.

### State transitions

```
(chưa có)  ── báo hỏng / không tiếp cận ──► Chưa ghi nhận/Đồng hồ lỗi
(chưa có)  ── báo đứt niêm phong ─────────► Chờ xác minh ngoại lệ
(chưa có)  ── ghi (0018) ─────────────────► Đã ghi nhận | Chờ xác minh ngoại lệ
Chờ xác minh ngoại lệ ── BQL duyệt ───────► Đã ghi nhận (đã duyệt, khóa sửa)
Chờ xác minh ngoại lệ ── BQL từ chối ─────► Chưa ghi nhận/Đồng hồ lỗi (giữ số)
Chưa ghi nhận/Đồng hồ lỗi ── ghi lại trong kỳ (PUT) ──► Đã ghi nhận | Chờ xác minh ngoại lệ
Đã ghi nhận (chưa duyệt) ◄── sửa trong kỳ (0018) ──► Chờ xác minh ngoại lệ
Chờ xác minh (đứt niêm phong) ── sửa trong kỳ ──► vẫn Chờ xác minh
```

Xác minh làm được ở mọi kỳ. Ghi lại và sửa chỉ làm được trong kỳ hiện tại, với đồng hồ đang hoạt động.

### Kiến trúc phân hệ

- `chiso/controller`: `NgoaiLeChiSoController` mới cho ba endpoint (báo sự cố, xác minh, danh sách), mỗi handler một annotation phân quyền.
- `chiso/dto`: `BaoSuCoRequest`, `XacMinhNgoaiLeRequest` (record chỉ để sinh OpenAPI; body đọc qua `JsonNode` như 0016 đến 0018), `BanGhiHangDoiResponse`; thêm trường vào `BanGhiChiSoResponse`.
- `chiso/service`:
  - `BaoSuCoService`, `XacMinhNgoaiLeService`, `HangDoiBanGhiService`.
  - `NhapLieuNgoaiLe`: kiểm 400 cho hai body, dùng lại `DocTruong`.
  - `LuongNgoaiLe`: hàm thuần, nhận loại, `t`, `v` và đầu vào, trả lượng hoặc danh sách điều kiện sai; có unit test riêng.
  - `DayChuyenKyTruoc`: tính các thay đổi của dây chuyền từ danh sách bản ghi đã khóa, là hàm thuần có unit test.
  - `ChiTietBaoSuCo`, `ChiTietXacMinh`.
  - Thêm mã vào `ChiSoErrorCodes`, lỗi mới vào `BanGhiLoi`.
  - Sửa `SuaChiSoService` theo AC-10, `HienThiBanGhi` theo AC-11.
  - `NguoiGhiChiSo` thêm phiên cho BQL xác minh.
- `chiso/repository`:
  - `BanGhiChiSoQuery` thêm `khoaTuKy(maDongHo, ky)`, `choCuNhat(maDongHo, ky)` và đọc các cột mới.
  - `BanGhiChiSoGhi` thêm `baoSuCo`, `xacMinh`, `doiMoc`.
  - `BanGhiHangDoiQuery` mới cho danh sách. Lọc tòa theo cách của 0017: lấy mã căn và mã khu vực từ `canho` rồi `IN`.
- Gọi một chiều sang `auth`: `maNvKyThuatCua`, `maNvbqlCua`, `hoTenNvbqlTheoMa` đều có sẵn. Không có hàm công khai mới.
- `nhatky`: thêm `LoaiThaoTac.CHISO_BAO_SU_CO` và `CHISO_XAC_MINH_NGOAI_LE`.
- Frontend:
  - `frontend/src/lib/xac-minh-chi-so.ts`: hàm API và `luongNgoaiLe`.
  - Trang `frontend/src/app/(app)/chi-so/xac-minh/`. Thư mục tĩnh `xac-minh` thắng `[maDongHo]`, giống `ghi`.
  - `xac-minh-dialog.tsx` trong `frontend/src/app/(app)/chi-so/`.
  - `form-bao-su-co.tsx` trong `[maDongHo]/`.
  - Hộp thoại thay của 0017 được dùng lại.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/meter-readings/exception-report` | POST | body AC-2 | 201 `BanGhiChiSoResponse` | KT | 400, 403, 404, 409 `CHISO_DONG_HO_DA_NGUNG`, `CHISO_DA_GHI_KY_NAY`, 422 `CHISO_SAI_KY` |
| `/api/v1/meter-readings/{readingId}/verify-exception` | PUT | body AC-6 | `BanGhiChiSoResponse` | BQL | 400, 403, 404, 409 `CHISO_KHONG_CHO_XAC_MINH`, 422 `CHISO_CON_BAN_GHI_CU_HON`, `CHISO_THIEU_CHI_SO`, `CHISO_DAU_VAO_XAC_MINH`, `CHISO_VUOT_CHI_SO_CUOI`, `CHISO_TINH_LAI_AM` |
| `/api/v1/meter-readings` | GET | `trangThaiGhi` (lặp), `maToaNha`, `loaiDongHo`, `kyGhiChiSo`, `conLoi`, `q`, `page`, `size`, `sort` | `PageResponse<BanGhiHangDoiResponse>` | BQL | 400, 404 |
| `/api/v1/meter-readings/{readingId}` | PUT | như 0018 | như 0018 | như 0018 | bỏ `CHISO_BAN_GHI_KHONG_SUA_DUOC`; thêm 409 `CHISO_DA_XAC_MINH`, 422 `CHISO_CAN_GHI_CHU` |

### Value sourcing

| Action | Value | Source |
|---|---|---|
| mọi luồng | `homNay`, `bayGio`, `kyHienTai` | bean `Clock` (0017) |
| báo sự cố | `maBanGhi` | `seq_bang_ghi_chi_so` qua `INSERT ... RETURNING` |
| báo sự cố | `ma_nv_ky_thuat` | `maNvKyThuatCua(phamVi.maNguoiDung())`; rỗng thì 403 |
| báo sự cố | `chi_so_ky_truoc` | `chiSoKyTruoc` của 0018 đọc dưới khóa dòng đồng hồ |
| báo sự cố | `trang_thai_ghi`, `chi_so_hien_tai` | `loaiSuCo` theo AC-2 |
| xác minh | `ma_nvbql_xac_minh` | `maNvbqlCua(phamVi.maNguoiDung())`; rỗng thì 403 |
| xác minh | `t`, `v` | `chi_so_ky_truoc`, `chi_so_hien_tai` đang lưu của K, đọc dưới khóa |
| xác minh | `luong_tieu_thu` của K | `LuongNgoaiLe` từ `loaiNgoaiLe`, `t`, `v` và đầu vào trong body |
| xác minh | bản ghi chờ cũ nhất | `choCuNhat`: bản ghi chờ cùng đồng hồ có kỳ nhỏ nhất, nhỏ hơn kỳ của K |
| xác minh | `chi_so_cuoi`, trạng thái đồng hồ | dòng đồng hồ đã khóa |
| xác minh | dây chuyền, `vN` | `khoaTuKy`: các bản ghi kỳ lớn hơn K, `FOR UPDATE`, xếp kỳ tăng dần |
| xác minh | `chi_so_ky_truoc` mới, `luong_tieu_thu` mới của N | `v`, và `chi_so_hien_tai` của N trừ `v` |
| ghi lại | phân loại | `PhanLoaiChiSo` của 0018 với `chi_so_ky_truoc` đang lưu và `mucSoSanh` lúc sửa |
| đọc | `hoTenNguoiXacMinh` | `hoTenNvbqlTheoMa` theo `ma_nvbql_xac_minh`, gom một lần |
| danh sách | `dongHo` | đường đọc theo lô của 0017 (`DongHoQuery` cộng `HienThiDongHo`) theo tập `ma_dong_ho` của trang |
| danh sách | `conLoi` | `trang_thai_dong_ho = 'Đang hoạt động'` và không có bản ghi cùng đồng hồ với kỳ lớn hơn |
| danh sách | phạm vi tòa | `PhamViTruyCapService`, mã căn và khu vực qua `canho.ViTriLapService` |
| 422 các câu | `{MM/yyyy}`, số | kỳ của bản ghi liên quan; số in bằng `SoKieuViet` của 0018 |
| UI hàng đợi | số đếm tab | `totalItems` của `GET /meter-readings?size=1` với cùng bộ lọc |
| UI hộp thoại | lượng xem trước | `luongNgoaiLe` bản TypeScript với `chiSoKyTruoc`, `chiSoHienTai` của bản ghi và các ô đang nhập |
| UI hộp thoại | bật `"Chấp nhận số đọc"`, `"Quay vòng số"` | `chiSoHienTai >= chiSoKyTruoc` của bản ghi (đúng thì bật cái thứ nhất, sai thì bật cái thứ hai) |
| UI trang đồng hồ | bản ghi kỳ hiện tại và các cột mới | `banGhiKyHienTai` của `GET previous` (0018), nay có thêm trường AC-11 |
| UI `"Đồng hồ tiếp theo"` sau báo sự cố | đồng hồ kế | như AC-17 của 0018 |
| UI nút thay ở hàng đợi | dữ liệu đồng hồ cho hộp thoại thay | `dongHo` của dòng |

### Key invariants

- Bảng vẫn chỉ có ba trạng thái. Mỗi đồng hồ tối đa một bản ghi mỗi kỳ.
- `'Đã ghi nhận'` luôn có lượng không âm, đúng công thức của loại ngoại lệ (hoặc `v - t` khi chưa xác minh). Bản ghi này là mốc kỳ trước cho mọi kỳ sau, nên duyệt một ca quay vòng hay thay đồng hồ đồng thời đặt mốc mới.
- Quyết định của BQL không bị đảo ngầm: bản ghi đã duyệt không sửa được, và đứt niêm phong không thành `'Đã ghi nhận'` nếu chưa duyệt (CHECK).
- Bản ghi chờ của một đồng hồ được duyệt theo thứ tự kỳ (từ chối thì không cần). Vì vậy dây chuyền không bao giờ chạm bản ghi đã duyệt.
- Sau khi duyệt, mọi bản ghi trong dây chuyền có mốc bằng số vừa duyệt, nên `chi_so_ky_truoc` của bản ghi kế luôn khớp `chiSoKyTruoc` của 0018.
- Đồng hồ đã ngừng có chỉ số cuối luôn thỏa `chi_so_cuoi >= chiSoGanNhat`, kể cả sau khi duyệt (AC-7).
- Thứ tự khóa của mọi transaction ghi giữ như 0018: `can_ho`, đồng hồ, rồi bản ghi theo kỳ tăng dần. Xác minh, sửa, ghi, ngừng, thay của cùng đồng hồ vì vậy chạy lần lượt. Việc đọc không khóa các bản ghi cũ hơn K (`choCuNhat`) chỉ an toàn vì mọi luồng ghi bản ghi đều khóa dòng đồng hồ trước; luồng ghi mới nào cũng phải giữ điều này.
- `mucSoSanh` của 0018 giữ nguyên công thức: bản ghi đã duyệt ngoại lệ (kể cả quay vòng, điều chỉnh) được tính vào trung bình 3 kỳ, vì lượng của chúng là tiêu thụ thật đã được BQL chốt. Không đổi code phân loại của 0018.
- Dây chuyền ghi đè `chi_so_ky_truoc` của bản ghi kỳ sau. Đây là ngoại lệ duy nhất cho luật "`chi_so_ky_truoc` là ảnh chụp lúc ghi" của 0018; `PUT` sửa vẫn không bao giờ đổi cột này.
- Đổi lỗi ràng buộc database thành `ApiException` chỉ qua `LoiCoSoDuLieu`. Không có endpoint xóa bản ghi.

### Security model

- Báo sự cố: chỉ kỹ thuật viên còn dòng `nhan_vien_ky_thuat`. Xác minh và hàng đợi: chỉ BQL còn dòng `nhan_vien_bql`. Ghi lại: như sửa của 0018, kỹ thuật viên và BQL.
- Phạm vi theo tòa qua `PhamViTruyCapService`. Ngoài phạm vi là 404 khi xác minh và không có trong danh sách.
- Kế toán, BQT, cư dân, bảo vệ không gọi được ba endpoint mới.
- Mọi lần báo sự cố, xác minh, tính lại và ghi lại đều có nhật ký kiểm toán. Số liệu ở đây đi thẳng vào hóa đơn nên dấu vết là bắt buộc. Không có dữ liệu cá nhân mới.

### Configuration required

Không có biến môi trường mới.

### Critical test scenarios

- Happy path báo sự cố: kỹ thuật viên báo `'Không tiếp cận được'` cho `SEED-DH-004`, nhận 201 bản ghi lỗi, `GET /meters` hiện `'Không ghi được'`, rồi ghi lại qua `PUT` với số bình thường thì thành `'Đã ghi nhận'` và các cột sự cố về `null`, verifies **AC-2**, **AC-10**, **AC-12**
- Đứt niêm phong: báo kèm số thì thành chờ xác minh; thiếu số 400; gửi số với loại hỏng 400; sửa số trong kỳ vẫn giữ chờ; BQL duyệt `'Chấp nhận số đọc'` thì lượng là `v - t`, verifies **AC-2**, **AC-3**, **AC-8**, **AC-10**
- Duyệt từng loại: quay vòng (`t = 5000`, `v = 40`, quay vòng `10000` cho lượng `5040`), thay đồng hồ, điều chỉnh; mỗi điều kiện sai cho 422 `CHISO_DAU_VAO_XAC_MINH` đúng ô; lượng vượt giới hạn 422; sửa bản ghi đã duyệt 409 `CHISO_DA_XAC_MINH`, verifies **AC-6**, **AC-7**, **AC-8**, **AC-10**
- Dây chuyền có N: tháng 8 ghi nhận 100, tháng 9 chờ với `v = 95` (mốc 100), tháng 10 ghi nhận `vN = 110` với mốc 100 và lượng 10; duyệt tháng 9 loại `'Điều chỉnh'` thì tháng 10 có mốc 95 và lượng 15, nhật ký có `banGhiTinhLai`. Ca 422 `CHISO_TINH_LAI_AM` (chỉ xảy ra khi K có số cao hơn mốc cũ, tức đứt niêm phong): tháng 9 đứt niêm phong `v = 150` (mốc 100), tháng 10 ghi nhận `vN = 120` mốc 100; duyệt tháng 9 thì 422 và không đổi gì, verifies **AC-7**, **AC-9**, **AC-12**
- Dây chuyền toàn bản ghi chờ (ca quay vòng thật): tháng 9 chờ `v = 40` (mốc 5000), tháng 10 chờ `v = 60` (mốc 5000); duyệt tháng 9 loại `'Quay vòng số'` với `10000` thì lượng 5040, tháng 10 đổi mốc thành 40 và vẫn chờ; rồi duyệt tháng 10 `'Chấp nhận số đọc'` cho lượng 20, verifies **AC-8**, **AC-9**
- Thứ tự và đồng thời: chờ tháng 9 và 10, duyệt tháng 10 trước thì 422 `CHISO_CON_BAN_GHI_CU_HON`, từ chối tháng 10 trước thì được; quay vòng với `v >= t` thì 422; hai BQL cùng duyệt một bản ghi cho một 200 và một 409; xác minh song song với sửa cùng đồng hồ chạy lần lượt, verifies **AC-7**, **AC-8**
- Từ chối: bản ghi thành lỗi, giữ số, không tính lại; trong kỳ hiện tại kỹ thuật viên ghi lại được; ghi lại bản ghi đứt niêm phong bị từ chối với số bình thường vẫn thành chờ xác minh và giữ `loai_su_co`; bản ghi seed cũ không có số chỉ từ chối được (422 khi duyệt), verifies **AC-7**, **AC-8**, **AC-10**
- Đồng hồ ngừng: chờ trên đồng hồ đã ngừng với `chi_so_cuoi` nhỏ hơn `v` cho 422 `CHISO_VUOT_CHI_SO_CUOI`, từ chối vẫn được, verifies **AC-7**, **AC-8**
- Danh sách: mặc định chỉ chờ, xếp kỳ cũ trước; lọc kỳ, tòa, `q`; `conLoi=true` bỏ bản ghi lỗi của đồng hồ đã ngừng hoặc đã có bản ghi kỳ sau; tòa ngoài phạm vi 404; đồng hồ đã ngừng vẫn có; số truy vấn không tăng theo số dòng, verifies **AC-5**
- Auth: BQL gọi báo sự cố 403; kỹ thuật gọi xác minh và danh sách 403; kế toán gọi cả ba 403; BQL mất dòng `nhan_vien_bql` 403, verifies **AC-19**
- Schema: `SchemaMigrationTest` chèn dòng vi phạm từng CHECK mới đều bị từ chối, dòng seed cũ vẫn qua, verifies **AC-1**, **AC-13**
- UI (Vitest): tab và bộ lọc của hàng đợi trên URL; hộp thoại chỉ hiện ô của loại đã chọn, xem trước lượng đúng công thức, tắt `"Chấp nhận số đọc"` khi số giảm, chỉ cho từ chối khi không có số; form báo sự cố chỉ hiện ô số khi đứt niêm phong; trang đồng hồ hiện `"Ghi lại chỉ số"` cho bản ghi lỗi và ẩn Sửa cho bản ghi đã duyệt; kỹ thuật viên không thấy mục `"Xác minh chỉ số"`, verifies **AC-14**, **AC-15**, **AC-16**, **AC-17**, **AC-18**

## Build plan

Theo Tracer Bullet, hai mốc backend rồi hai mốc frontend như 0018. Mốc đầu chạy thật một đường báo sự cố và một đường duyệt từ database tới API:

1. **Backend đường mỏng**: `V23` và `SchemaMigrationTest`, `LuongNgoaiLe` kèm unit test, `POST exception-report`, `PUT verify-exception` với khóa, đủ luật AC-7 (chưa có dây chuyền: kiểm bằng bản ghi kỳ hiện tại), thêm trường của `BanGhiChiSoResponse`, hai mã nhật ký mới. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-6**, **AC-7**, **AC-8**, **AC-11**, **AC-12**, **AC-19**
2. **Backend dây chuyền, hàng đợi và sửa**: `DayChuyenKyTruoc` kèm unit test và test tích hợp nhiều kỳ, `GET /meter-readings`, đổi `SuaChiSoService` theo AC-10, cập nhật `R__seed_06_chi_so.sql`, `mvnw verify` sinh lại OpenAPI. Satisfies **AC-5**, **AC-9**, **AC-10**, **AC-12**, **AC-13**, **AC-19**
3. **Frontend trang đồng hồ**: `pnpm gen:api`, `frontend/src/lib/xac-minh-chi-so.ts`, form báo sự cố, ghi lại cho bản ghi lỗi, hiện bản ghi đã duyệt và bị từ chối, link `"Xem, ghi lại"` trên `/chi-so`. Satisfies **AC-16**, **AC-17**, **AC-18**
4. **Frontend hàng đợi và hoàn tất**: mục `"Xác minh chỉ số"` trong ma trận, trang `/chi-so/xac-minh`, hộp thoại xác minh dùng chung (cũng mở từ trang đồng hồ), câu lỗi mới trong `error-messages.ts`, kiểm WCAG AA, `pnpm typecheck`, `lint`, `test`, `build`. Satisfies **AC-14**, **AC-15**, **AC-16**, **AC-17**, **AC-18**

## Migration plan

**Strategy**: no migration needed beyond `V23` (một lần triển khai).
**Phases**:
1. `V23` thêm cột có thể `null`, `UPDATE` dòng lỗi chưa có `loai_su_co`, rồi bỏ và thêm CHECK, tạo index, tất cả trong transaction của Flyway.
**Rollback**: database dev thì tạo lại; chưa có môi trường thật nào có dữ liệu ngoài seed.
**Risks**: một dòng lỗi được tạo tay ngoài seed sẽ bị gán `'Đồng hồ hỏng'`; chấp nhận được vì trước spec này chưa có API nào tạo dòng lỗi.

## Consequences

**Positive**:
- Không bản ghi chờ nào bị treo mãi: BQL thấy mọi kỳ trong một hàng đợi và xử lý được cả trên đồng hồ đã ngừng.
- Lượng tiêu thụ của ca ngoại lệ có công thức và đầu vào lưu ngay trên dòng, database tự kiểm, nên kế toán ở tính năng 23 chỉ cần đọc `luong_tieu_thu` và `loai_ngoai_le`.
- Không có trạng thái thứ tư: `tinhTrangKy`, nút đếm và các tab của 0017, 0018 không đổi.
- Ca "không tiếp cận được" quay lại ghi trong kỳ được, không mất số tháng đó.

**Negative / tradeoffs**:
- Danh mục đồng hồ không ghi nhận việc thay thiết bị khi BQL duyệt loại `'Thay đồng hồ'`; seri cũ còn đó cho tới khi BQL sửa tay.
- BQL phải duyệt theo thứ tự kỳ; một bản ghi cũ khó quyết định sẽ chặn việc duyệt (không chặn từ chối) các bản ghi sau của cùng đồng hồ.
- Có hai ngõ cụt mà lối ra duy nhất là từ chối:
  - `CHISO_TINH_LAI_AM`: bản ghi N đã sang kỳ cũ nên không sửa được nữa.
  - `CHISO_VUOT_CHI_SO_CUOI`: đồng hồ đã ngừng nên không sửa được nữa.
- Dây chuyền có N chỉ chặn lượng âm, không chặn lượng lớn bất thường của N sau khi đổi mốc.
- Duyệt kỳ cũ làm đổi lượng tiêu thụ của một kỳ sau đã ghi nhận. Nếu kỳ đó đã được tính phí thì số liệu lệch với hóa đơn (tính năng 23 phải chặn hoặc điều chỉnh).
- Sau khi tính lại, `tang_bat_thuong` của bản ghi N có thể không còn đúng với lượng mới; cờ được giữ nguyên vì nó là xác nhận của con người lúc ghi.
- Không hủy được quyết định xác minh. BQL duyệt nhầm thì chỉ sửa được qua database hoặc một tính năng sau.
- Ghi lại bản ghi lỗi xóa thông tin từ chối (và loại sự cố, trừ đứt niêm phong) trên dòng; chỉ nhật ký còn giữ. Vì `PUT` thay toàn bộ, form ghi lại điền sẵn ghi chú đang lưu để mô tả sự cố không bị xóa nhầm.
- Bản ghi đứt niêm phong luôn cần BQL dù số bình thường, thêm việc cho BQL.
- Công thức lượng có ba bản: CHECK của database, `LuongNgoaiLe` và bản TypeScript; lệch thì server và database là nơi quyết định.

**Neutral**:
- Lệch schema gốc trong `sql/`: thêm tám cột và một index, viết lại hai CHECK, thêm các CHECK ở mục Data model sketch.
- `BanGhiChiSoResponse` thêm chín trường, tương thích ngược. `PUT /meter-readings/{id}` đổi hành vi với bản ghi lỗi và bản ghi đã duyệt.
- `chk_bgcs_nguon_loi` làm câu `INSERT` cũ của `SEED-DH-003` hỏng trên database mới, nên `V23` và phần sửa `R__seed_06` của AC-13 phải vào cùng một lần build.
- Dữ liệu mẫu thêm hai bản ghi chờ, nên các test đếm tình trạng ghi trên seed (`ChiSoSeedIntegrationTest`) có thể cần cập nhật.
- Nhánh `feat/chiso`, commit `feat(chiso): ...`. Tính năng 21 (spec 0018) đang chưa commit trên nhánh này và nên được commit trước khi build spec này.

## Follow-up

- [x] Sửa `V23` (chưa commit, chưa chạy ở database thật nên sửa thẳng được) cho khớp Data model sketch ngày 2026-11-28: thêm `chk_bgcs_xac_minh_khong_tang`, siết `chk_bgcs_su_co_khong_so` và `chk_bgcs_thay_dong_ho`; thêm ca vi phạm của ba ràng buộc này vào `SchemaMigrationTest` (AC-1).

- [ ] Tính năng 23: quyết định khóa xác minh và tính lại dây chuyền khi kỳ sau đã được tính phí; hiện `loai_ngoai_le` và bản ghi bị từ chối cho kế toán; tính tiêu thụ của kỳ ngừng từ `chi_so_cuoi - chiSoGanNhat` (đã đúng sau khi duyệt nhờ AC-7).
- [ ] Tính năng 24: ảnh minh chứng cho báo sự cố và xác minh; Excel muốn ảnh bắt buộc khi chỉ số giảm.
- [ ] Spec 0018 AC-8 (bỏ `CHISO_BAN_GHI_KHONG_SUA_DUOC`, thêm `CHISO_DA_XAC_MINH`, `CHISO_CAN_GHI_CHU`), AC-6 (thêm trường), AC-15, AC-17, AC-18 (giao diện) đã bị đổi bởi AC-10, AC-11, AC-16, AC-17 ở đây, để `/sync` đánh dấu. Cũng đã cũ ở 0018: Key invariant và dòng data model "`chi_so_ky_truoc` là ảnh chụp lúc ghi, giữ nguyên khi sửa" (nay dây chuyền đổi được), dòng `ma_nvbql_xac_minh` "để dành cho tính năng 22", và dòng sơ đồ trạng thái "Chưa ghi nhận/Đồng hồ lỗi: do tính năng 22 tạo, không sửa ở đây". Hai mục Follow-up của 0018 về tính năng 22 và mục Follow-up của 0017 về bản ghi chờ của đồng hồ đã ngừng được giải quyết ở đây.
- [ ] Cân nhắc sau: hủy quyết định xác minh, và đánh dấu thiết bị hỏng ở danh mục đồng hồ (0017 cố ý không làm).
