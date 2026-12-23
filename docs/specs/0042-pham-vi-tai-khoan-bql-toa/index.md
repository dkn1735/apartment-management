# 0042. Phạm vi tài khoản của BQL theo tòa: cư dân thuộc tòa qua hồ sơ cư trú thật, cư dân chưa có hồ sơ để mọi BQL thấy

**Date**: 2026-12-18
**Status**: Accepted

## Summary

Hiện BQL thấy và thao tác được mọi tài khoản cư dân trên toàn khu, dù từ spec 0022 họ chỉ làm việc trong tòa được gán. Spec này thu hẹp phạm vi đó: BQL chỉ quản lý cư dân có hồ sơ cư trú thật (Hợp lệ, Chờ xác minh hoặc Hết hiệu lực) ở tòa mình phụ trách, cộng với cư dân chưa có hồ sơ nào để luồng "tạo tài khoản rồi thêm hồ sơ" không gãy. Luật nằm ở một chỗ trong phân hệ `auth` và áp cho danh sách, chi tiết, mọi thao tác ghi, ô chọn cư dân khi thêm hồ sơ cư trú, và cả bước thêm hồ sơ ở server (để không ai lách bằng cách gửi thẳng mã cư dân). Không cần migration. Giao diện `/tai-khoan` có thêm cột Tòa và ô lọc theo tòa.

## Requirements

**User stories**:
- Là BQL tòa A, tôi chỉ muốn thấy tài khoản cư dân tòa A, để không vô tình sửa, khóa hay đặt lại mật khẩu cho cư dân tòa khác.
- Là BQL, tôi muốn tạo tài khoản cho một cư dân mới rồi thêm hồ sơ cư trú cho họ ngay, mà không mất quyền xem tài khoản ở giữa hai bước.
- Là BQL phụ trách nhiều tòa, tôi muốn lọc danh sách tài khoản theo từng tòa và thấy mỗi cư dân thuộc tòa nào.
- Là cư dân, tôi muốn số điện thoại, email và CCCD của mình chỉ hiện với BQL tòa tôi ở.

**Thuật ngữ** (dùng trong mọi AC):
- *Hồ sơ được tính*: dòng `ho_so_cu_tru` có `trang_thai_ho_so` là `Hợp lệ`, `Chờ xác minh` hoặc `Hết hiệu lực`. Hồ sơ `Từ chối` và `Đã hủy` không tính. Không xét `ngay_bat_dau` hay `ngay_ket_thuc`.
- *Tòa của cư dân*: tập `ma_toa_nha` của mọi hồ sơ được tính của cư dân đó, lấy qua `ho_so_cu_tru.ma_can_ho → can_ho.ma_tang → tang.ma_toa_nha`. Tài khoản không có dòng `cu_dan` thì tập này rỗng.
- *Cư dân chưa có hồ sơ*: tài khoản có dòng `cu_dan` mà tòa của cư dân rỗng.
- *Tòa của BQL*: `PhamViTruyCap.maToaNha()` của người đang gọi (`PhamViTruyCapService.cuaNguoiDangGoi()`, spec 0006 và 0022). Người có thêm `BAN_QUAN_TRI` hoặc `KE_TOAN` thì nhận mọi tòa, vì vai trò toàn khu thắng (spec 0022, AC-1).
- *Trong phạm vi BQL*: tài khoản là cư dân thuần (spec 0008, không đổi) **và** (là cư dân chưa có hồ sơ **hoặc** tòa của cư dân giao với tòa của BQL khác rỗng). Người có `QUAN_TRI_VIEN` (kể cả khi có thêm `BAN_QUAN_LY`) theo luật Admin của spec 0008, không bị thu hẹp.

**Acceptance criteria**:
- **AC-1**: `GET /api/v1/accounts` của BQL (không có `QUAN_TRI_VIEN`) chỉ trả các tài khoản trong phạm vi BQL; `totalElements` và mọi trang đếm theo đúng tập đó. Mọi bộ lọc cũ (`q`, `vaiTro`, `trangThai`), phân trang và sắp xếp của spec 0008, AC-5 giữ nguyên và kết hợp bằng AND với luật phạm vi.
- **AC-2**: Với BQL, tài khoản ngoài phạm vi BQL nhận đúng phản hồi của tài khoản không tồn tại: 404 `NOT_FOUND` "Không tìm thấy tài khoản", ở cả `GET /api/v1/accounts/{maNguoiDung}`, `PUT /api/v1/accounts/{maNguoiDung}`, `PUT .../roles/{vaiTro}`, `DELETE .../roles/{vaiTro}`, `PUT .../status`, `POST .../reset-password` và `DELETE .../login-lock` (gỡ khóa đăng nhập, spec 0009). Thứ tự kiểm của spec 0008 giữ nguyên: bước 404 nằm sau khóa dòng tài khoản đích và trước mọi 403 theo vai trò. Khi trả 404 thì không ghi gì, không ghi nhật ký kiểm toán, không thu hồi phiên.
- **AC-3**: Luật tính tòa của cư dân theo đúng Thuật ngữ. Cư dân chỉ còn hồ sơ `Hết hiệu lực` ở tòa A vẫn trong phạm vi BQL tòa A. Cư dân có hồ sơ `Chờ xác minh` ở tòa B (kể cả hồ sơ có ngày bắt đầu ở tương lai) thì trong phạm vi BQL tòa B. Cư dân chỉ có hồ sơ `Từ chối` hoặc `Đã hủy` là cư dân chưa có hồ sơ.
- **AC-4**: Cư dân chưa có hồ sơ nằm trong phạm vi của mọi BQL. BQL tạo tài khoản cư dân (`POST /api/v1/accounts`, spec 0008) thì thấy ngay tài khoản đó trong danh sách và chi tiết, rồi thêm hồ sơ cư trú cho nó ở một căn thuộc tòa của mình (`/ho-so-cu-tru`, spec 0014) mà vẫn giữ quyền với tài khoản. Nếu một BQL khác thêm hồ sơ cho cư dân này ở một tòa mình không phụ trách, tài khoản rời khỏi phạm vi của mình.
- **AC-5**: BQL chưa được gán tòa nào (tòa của BQL rỗng) chỉ thấy cư dân chưa có hồ sơ, và vẫn tạo được tài khoản cư dân.
- **AC-6**: Cư dân có hồ sơ được tính ở cả tòa A lẫn tòa B nằm trong phạm vi của cả BQL tòa A và BQL tòa B. Người vừa có `BAN_QUAN_LY` vừa có `BAN_QUAN_TRI` hoặc `KE_TOAN` thấy mọi cư dân thuần. Thay đổi phân công tòa (spec 0022) có hiệu lực ở request kế tiếp, không cần đăng nhập lại.
- **AC-7**: `GET /api/v1/accounts` nhận thêm hai tham số không bắt buộc:
  - `maToaNha`: chỉ giữ tài khoản mà tòa của cư dân có chứa tòa này. Giá trị chỉ được cắt khoảng trắng hai đầu, không đổi hoa thường, không kiểm định dạng; sau khi cắt mà rỗng thì coi như không gửi. Với BQL, tòa không nằm trong tòa của BQL (kể cả tòa không tồn tại) trả 404 `NOT_FOUND` "Không tìm thấy dữ liệu yêu cầu" (`PhamViTruyCap.yeuCauToaNha`, giống `/residency-records`). Với Admin, mọi giá trị đều được nhận, tòa không tồn tại cho trang rỗng.
  - `chuaCoHoSo`: đúng chữ `true` viết thường thì chỉ giữ cư dân chưa có hồ sơ; đúng chữ `false` hoặc rỗng coi như không gửi; giá trị khác (kể cả `TRUE`, `True`) trả 400 `VALIDATION_FAILED` với lỗi ở ô `chuaCoHoSo` "Giá trị lọc không hợp lệ".
  - Gửi `maToaNha` cùng `chuaCoHoSo=true` trả 400 `VALIDATION_FAILED` với lỗi ở ô `chuaCoHoSo` "Không lọc cùng lúc theo tòa và theo chưa có hồ sơ". Lỗi 400 được gom chung với các lỗi 400 khác của AC-5 spec 0008 và trả trước bước 404 tòa.
- **AC-8**: `TaiKhoanTomTat` và `TaiKhoanChiTietResponse` có thêm trường bắt buộc `toaNha`: mảng `{ maToaNha, tenToaNha }` là tòa của cư dân, sắp tăng dần theo `maToaNha`, không lặp. Tài khoản không có `CU_DAN` và cư dân chưa có hồ sơ nhận mảng rỗng. Mảng liệt kê mọi tòa của cư dân, kể cả tòa ngoài tòa của BQL. Danh sách lấy `toaNha` cho cả trang bằng đúng một truy vấn thêm. `TaiKhoanTraCuuService.timChiTiet` điền trường này, nên phản hồi của mọi thao tác ghi (tạo, sửa, vai trò, trạng thái, gỡ khóa đăng nhập) cũng có `toaNha` đúng, với cái giá một truy vấn thêm mỗi lần ghi. Phần thứ tự được [spec 0045](../0045-sap-toa-cu-tru-theo-ten.md) thay: theo tên tòa rồi mã tòa.
- **AC-9**: `GET /api/v1/residency-records/resident-options?q=` (ô chọn cư dân khi thêm hồ sơ, spec 0014, AC-3) với người gọi là BQL:
  - Cư dân chưa có hồ sơ, hoặc có tòa giao với tòa của BQL, được tìm như hiện nay (tên, một phần số điện thoại hoặc CCCD).
  - Cư dân còn lại chỉ hiện khi `q`, sau khi bỏ dấu cách và dấu phân cách như `SoDienThoaiChuanHoa.boPhanCach`, **bằng đúng** `so_dien_thoai` hoặc `so_cccd` của họ.
  - Điều kiện trạng thái tài khoản (`Hoạt động`, `Tạm khóa`), giới hạn 20 dòng, thứ tự và hình dạng phản hồi giữ nguyên. Luật ở đây xét mọi tài khoản có `cu_dan` như ô chọn hiện nay, không chỉ cư dân thuần.
  - BQL chưa được gán tòa chỉ nhận cư dân chưa có hồ sơ và các kết quả khớp đúng số. BQL kiêm BQT hoặc kế toán tìm tự do trên mọi cư dân. Endpoint chỉ dành cho `BAN_QUAN_LY` nên Admin không gọi được (không đổi).
- **AC-14**: Thêm hồ sơ cư trú (`ThemHoSoCuTruService.them`, spec 0014) ép đúng luật của AC-9 ở server. `ThemHoSoCuTruRequest` có thêm trường không bắt buộc `dinhDanhXacNhan` (chuỗi, tối đa 20 ký tự). Nếu cư dân `maCuDan` không phải cư dân chưa có hồ sơ và tòa của cư dân không giao với tòa của BQL, thì `dinhDanhXacNhan` sau `SoDienThoaiChuanHoa.boPhanCach` phải bằng đúng `so_dien_thoai` hoặc `so_cccd` của cư dân đó. Thiếu hoặc không khớp thì trả đúng lỗi của cư dân không tồn tại (`CuTruLoi.khongThayCuDan`), không ghi gì, không ghi nhật ký. Bước kiểm này nằm ngay sau bước đọc cư dân hiện có và trước bước kiểm trạng thái tài khoản `Ngừng hoạt động`, để không lộ trạng thái của cư dân ngoài phạm vi. Giao diện `/ho-so-cu-tru` gửi kèm `q` mà BQL đã gõ khi chọn cư dân. Duyệt đề nghị cư trú (`DuyetDeNghiCuTruService`) không đổi, vì cư dân của một đề nghị `Chờ xác minh` đã nằm trong phạm vi và đề nghị vốn phải khớp cả CCCD lẫn số điện thoại (spec 0015).
- **AC-10**: Admin không bị ảnh hưởng: danh sách, chi tiết và mọi thao tác ghi cho kết quả như trước spec này. Admin dùng được hai bộ lọc của AC-7 trên API và thấy trường `toaNha`.
- **AC-11**: Giao diện:
  - `/tai-khoan`: thêm cột "Tòa" cho mọi người xem. Cột hiện tên tòa trong `toaNha`, nối bằng dấu phẩy; `toaNha` rỗng mà `vaiTro` có `CU_DAN` thì hiện "Chưa có hồ sơ" (kể cả tài khoản vừa là cư dân vừa là nhân viên); `vaiTro` không có `CU_DAN` thì hiện "—".
  - BQL thấy thêm ô chọn có nhãn "Tòa" với các lựa chọn "Tất cả", từng tòa lấy từ `GET /api/v1/buildings` (đã lọc theo phạm vi), và "Chưa có hồ sơ". Lựa chọn nằm trên URL (`maToaNha` hoặc `chuaCoHoSo=true`) như các bộ lọc khác, và đổi lựa chọn thì về trang 1. Admin không thấy ô này, vì Admin không gọi được `GET /api/v1/buildings`.
  - URL mang tòa đã bị gỡ khỏi BQL (404 `NOT_FOUND` theo AC-7) thì hiện `ErrorState` với câu của server và nút "Bỏ lọc tòa" (xóa tham số khỏi URL). Xử lý theo `errorCode`, không theo `message`.
  - `/tai-khoan/[maNguoiDung]`: thẻ Thông tin chung có thêm dòng chỉ đọc "Tòa cư trú", theo cùng quy tắc hiển thị của cột.
  - Đạt WCAG AA: ô chọn dùng được bằng bàn phím, có nhãn, focus nhìn thấy được.
- **AC-12**: Dữ liệu mẫu (profile `seed`) có thêm cư dân chưa có hồ sơ `0900000015` ("Hà Chưa Hồ Sơ", cư dân thuần, `Hoạt động`, CCCD `001026000015`). Với seed: BQL tòa A `0900000002` không thấy cư dân tòa B `0900000014`; BQL tòa B `0900000011` thấy `0900000014` và `0900000015`, không thấy `0900000007`; cả hai thấy `0900000015`.
- **AC-13**: Kiểm phạm vi ở thao tác ghi đọc hồ sơ cư trú trong cùng transaction, sau khi khóa dòng tài khoản đích. Thao tác ghi hồ sơ cư trú không lấy khóa này. Khoảng hở được chấp nhận: một BQL có thể làm xong đúng một thao tác trên tài khoản vừa rời phạm vi của mình (hồ sơ vừa bị từ chối hoặc hủy) nếu hai việc chạy cùng lúc. Không thêm khóa mới.

## Decision

**Chosen option**: Option 1: mở rộng `TaiKhoanPhamViService` bằng luật tòa đọc từ một lớp truy vấn duy nhất trong `auth`

Luật "trong phạm vi BQL" có một nơi quyết định (`TaiKhoanPhamViService`), một nơi giữ đoạn SQL tính tòa của cư dân (`auth.repository.ToaCuDanQuery`), và được dùng lại ở danh sách tài khoản, `TaiKhoanDichService.khoa`, chi tiết và ô chọn cư dân. Tòa của BQL lấy từ `PhamViTruyCapService` như mọi phân hệ khác.

Lý do và các phương án đã cân nhắc: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch**: không đổi schema, không có migration. Luật đọc các bảng sẵn có:

| Bảng | Cột dùng | Ghi chú |
|---|---|---|
| `cu_dan` | `ma_cu_dan`, `ma_nguoi_dung` | nối tài khoản với cư dân |
| `ho_so_cu_tru` | `ma_cu_dan`, `ma_can_ho`, `trang_thai_ho_so` | đã có `idx_ho_so_cu_tru_ma_cu_dan` |
| `can_ho` | `ma_can_ho`, `ma_tang` | |
| `tang` | `ma_tang`, `ma_toa_nha` | |
| `toa_nha` | `ma_toa_nha`, `ten_toa_nha` | chỉ cho trường `toaNha` |
| `phan_cong_toa_nha` | qua `PhamViTruyCapService` | không đọc trực tiếp |

**Thành phần**:
- `auth.repository.ToaCuDanQuery` (mới, `JdbcClient`): hằng `TRANG_THAI_TINH` (ba trạng thái), hai đoạn SQL dùng lại được theo bí danh `n` của `nguoi_dung_he_thong`: `coToaTrong(:maToaNha)` (`EXISTS` hồ sơ được tính ở một trong các tòa) và `chuaCoHoSo` (`NOT EXISTS` hồ sơ được tính), cùng phương thức `toaCua(Collection<String> maNguoiDung) → Map<String, List<ToaNhaTomTat>>` (một truy vấn cho cả lô). Đây là nơi duy nhất viết luật trạng thái và đường nối bảng.
- `auth.service.NguoiQuanLy`: **không đổi** (record này dùng ở hơn 13 chỗ, kể cả các controller IP).
- `auth.service.PhamViToaTaiKhoan` (record mới, nhỏ): `TOAN_BO` (không lọc theo tòa) hoặc `CHI_TOA(List<String> maToaNha)` (danh sách có thể rỗng).
- `TaiKhoanPhamViService`: thêm phụ thuộc `ToaCuDanQuery` và `PhamViTruyCapService`. Phương thức `phamViToa(nguoi)`: `nguoi.laAdmin()` thì `TOAN_BO`; không thì đọc `PhamViTruyCapService.cuaNguoiDangGoi()` (đã cache trong request), có `BAN_QUAN_TRI` hoặc `KE_TOAN` thì `TOAN_BO`, còn lại `CHI_TOA(maToaNha)`. Đổi chữ ký thành `kiemThay(nguoi, maNguoiDung, vaiTroDich)`: kiểm cư dân thuần như cũ, rồi nếu `phamViToa` là `CHI_TOA` thì đọc `toaCua(List.of(maNguoiDung))` và ném 404 khi tòa của cư dân khác rỗng và không giao với danh sách. Thêm `trongPhamViToa(nguoi, maNguoiDung)` trả boolean cho `cutru` dùng ở AC-14.
- `TaiKhoanQuery.BoLocTaiKhoan`: thêm `PhamViToaTaiKhoan phamViToa`, `String maToaNha`, `boolean chuaCoHoSo`. Với `TOAN_BO` không ghép điều kiện tòa nào. Với `CHI_TOA` ghép `(chuaCoHoSo OR coToaTrong(:toaPhamVi))`; danh sách rỗng thì chỉ ghép `chuaCoHoSo`, không bao giờ sinh `IN ()` hay `= ANY` với mảng rỗng. Hai bộ lọc của AC-7 ghép AND.
- `TaiKhoanDichService.khoa` (dòng gọi `kiemThay` ngay sau `query.khoa` và trước mọi `kiemSuaVaiTro`, `kiemGoVaiTro`, `kiemDoiTrangThai` của nơi gọi) và `TaiKhoanTraCuuService.chiTiet` gọi `kiemThay` mới, truyền `maNguoiDung`. `MoKhoaDangNhapService` đi qua `TaiKhoanDichService.khoa` nên tự có luật mới.
- `TaiKhoanTraCuuService.danhSach`: gom lỗi 400 của AC-7 cùng các lỗi cũ và ném trước; chỉ sau đó mới kiểm `maToaNha` thuộc phạm vi (404), không làm ở bước `TrangYeuCau`.
- `CuTruDinhDanhService.timCuDanLuaChon(q, gioiHan, phamViToa)` và `CuTruDinhDanhQuery.timLuaChon`: với `CHI_TOA`, điều kiện `(chuaCoHoSo OR coToaTrong(:toaPhamVi) OR so_dien_thoai = :chinhXac OR so_cccd = :chinhXac)` ghép AND với điều kiện từ khóa hiện có (danh sách rỗng xử lý như trên); với `TOAN_BO` không ghép gì. `TimCuDanService` lấy `phamViToa` từ `TaiKhoanPhamViService`.
- `cutru.service.ThemHoSoCuTruService.them` (AC-14): sau khi đọc `cuDan`, gọi `TaiKhoanPhamViService.trongPhamViToa`; ngoài phạm vi thì so `dinhDanhXacNhan` (đã chuẩn hóa) với `cuDan.soDienThoai()` và `cuDan.soCccd()`, không khớp thì `CuTruLoi.khongThayCuDan()`. `ThemHoSoCuTruRequest` thêm `dinhDanhXacNhan`.
- DTO: `TaiKhoanTomTat` và `TaiKhoanChiTietResponse` thêm `List<ToaNhaTomTat> toaNha` (bắt buộc trong OpenAPI); record `ToaNhaTomTat(maToaNha, tenToaNha)` trong `auth.dto` (tạo mới nếu chưa có record tương đương).

**State transitions**: không có máy trạng thái mới. Phạm vi của một tài khoản đổi theo hồ sơ cư trú:

| Sự kiện ở `cutru` | Ảnh hưởng tới phạm vi BQL tòa X |
|---|---|
| Thêm hồ sơ `Hợp lệ` hoặc nhận đề nghị `Chờ xác minh` ở tòa X | cư dân vào phạm vi |
| Duyệt đề nghị, kết thúc hồ sơ, hồ sơ tự hết hạn (`Hết hiệu lực`) | không đổi |
| Từ chối hoặc hủy hồ sơ cuối cùng được tính ở tòa X | cư dân rời phạm vi (thành cư dân chưa có hồ sơ nếu không còn tòa nào) |
| Admin gán hoặc gỡ tòa X cho BQL (spec 0022) | tập cư dân của tòa X vào hoặc rời phạm vi từ request kế tiếp |

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts` | GET | như spec 0008, thêm `maToaNha`, `chuaCoHoSo` | `PageResponse<TaiKhoanTomTat>` có `toaNha` | Admin, BQL (phạm vi) | 400 `VALIDATION_FAILED`, 404 `NOT_FOUND` (tòa ngoài phạm vi) |
| `/api/v1/accounts/{maNguoiDung}` | GET | path | `TaiKhoanChiTietResponse` có `toaNha` | Admin, BQL (phạm vi) | 404 `NOT_FOUND` |
| `/api/v1/accounts/{maNguoiDung}` và các nhánh `/roles/{vaiTro}`, `/status`, `/reset-password`, `/login-lock` | PUT, DELETE, POST | như spec 0008, 0009 | như spec 0008, 0009 | như spec 0008, phạm vi mới | như spec 0008; ngoài phạm vi là 404 |
| endpoint thêm hồ sơ cư trú (spec 0014) | POST | như spec 0014, thêm `dinhDanhXacNhan` (không bắt buộc) | như spec 0014 | BQL | như spec 0014; cư dân ngoài phạm vi mà không khớp thì lỗi cư dân không tồn tại |
| `/api/v1/accounts` | POST | như spec 0008 | như spec 0008, phản hồi có `toaNha: []` | như spec 0008 | như spec 0008 |
| `/api/v1/residency-records/resident-options` | GET | `q` | như spec 0014 | BQL | như spec 0014 |

Không có mã lỗi mới.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Mọi endpoint tài khoản | tòa của BQL | `PhamViTruyCapService.cuaNguoiDangGoi()` gọi bên trong `TaiKhoanPhamViService.phamViToa` (đọc `phan_cong_toa_nha` một lần, cache trong request) |
| Mọi endpoint tài khoản | `TOAN_BO` hay `CHI_TOA` | `laAdmin` từ token, rồi vai trò `BAN_QUAN_TRI` hoặc `KE_TOAN` trong `PhamViTruyCap.vaiTro()` |
| Thêm hồ sơ cư trú | giá trị so khớp chính xác | body `dinhDanhXacNhan` sau `SoDienThoaiChuanHoa.boPhanCach`; giao diện lấy từ `q` của ô chọn |
| Mọi endpoint tài khoản | là Admin | vai trò trong token (`NguoiQuanLy.laAdmin`, spec 0008) |
| Kiểm phạm vi một tài khoản | tòa của cư dân | `ToaCuDanQuery.toaCua`, đọc dưới khóa dòng tài khoản ở thao tác ghi |
| Danh sách | điều kiện phạm vi | đoạn SQL của `ToaCuDanQuery` với `:toaPhamVi` = tòa của BQL |
| Danh sách | lọc `maToaNha`, `chuaCoHoSo` | query param, kiểm ở `TaiKhoanTraCuuService` |
| Danh sách, chi tiết | `toaNha[].maToaNha`, `tenToaNha` | `ToaCuDanQuery.toaCua` (nối `toa_nha`) |
| Ô chọn cư dân | giá trị so khớp chính xác | `q` sau `SoDienThoaiChuanHoa.boPhanCach` |
| Giao diện, ô lọc Tòa | danh sách tòa | `GET /api/v1/buildings` (BQL, đã lọc theo phạm vi) |
| Giao diện, cột Tòa | "Chưa có hồ sơ" hay "—" | `vaiTro` có `CU_DAN` hay không, cùng với `toaNha` rỗng |

**Key invariants**:
- Luật trạng thái hồ sơ và đường nối bảng chỉ được viết trong `ToaCuDanQuery`. Danh sách, kiểm một tài khoản và ô chọn cư dân dùng chung nó, nên không thể lệch nhau.
- Mọi đường đọc hay ghi tài khoản của BQL đi qua `TaiKhoanPhamViService`; không controller hay service nào tự kiểm tòa.
- Với BQL, kiểm phạm vi luôn trả 404 cùng câu với tài khoản không tồn tại; không có nhánh nào cho biết tài khoản tồn tại ở tòa khác, trừ trường hợp đã chấp nhận ở Consequences.
- Admin đi qua đúng luồng cũ: `TOAN_BO`, không đọc hồ sơ cư trú để quyết định phạm vi.
- Không đường SQL nào nhận danh sách tòa rỗng làm tham số mảng; `CHI_TOA` rỗng chỉ còn nhánh cư dân chưa có hồ sơ (và nhánh khớp chính xác ở ô chọn).
- Một BQL chỉ có thể đưa cư dân ngoài phạm vi vào phạm vi của mình (bằng thêm hồ sơ) khi đã chứng minh biết đúng số điện thoại hoặc CCCD của người đó.

**Security model**:
- Admin: như spec 0008.
- BQL: chỉ cư dân thuần trong phạm vi BQL; các giới hạn vai trò của spec 0008 (chỉ sửa `CU_DAN`, không gỡ vai trò, không mở lại `Ngừng hoạt động`) giữ nguyên.
- Ô chọn cư dân và thêm hồ sơ cư trú: BQL chỉ dò tự do được cư dân trong phạm vi; muốn thêm cư dân ở tòa khác (người chuyển tòa) thì phải biết đúng số điện thoại hoặc CCCD của họ, và server kiểm lại điều đó khi ghi (AC-14), nên gửi thẳng một `maCuDan` đoán được không lách được.
- Dữ liệu cá nhân (số điện thoại, email, CCCD) của cư dân tòa khác không còn lộ qua `/tai-khoan` và ô chọn. Không có quy chuẩn tuân thủ nào khác được kích hoạt.

**Configuration required**: không có.

**Critical test scenarios**:
- Happy path, BQL hai tòa: trên DB trống, tạo tòa A, B, BQL A, BQL B, cư dân A, cư dân B, cư dân ở cả hai tòa, cư dân chưa có hồ sơ; kiểm danh sách, `totalElements` và chi tiết của từng BQL, verifies **AC-1**, **AC-6**.
- Từng trạng thái hồ sơ: `Hợp lệ`, `Chờ xác minh` với ngày tương lai, `Hết hiệu lực`, `Từ chối`, `Đã hủy` cho ra đúng phạm vi, verifies **AC-3**.
- Thêm hồ sơ cư trú: BQL A gửi `maCuDan` của cư dân tòa B không kèm `dinhDanhXacNhan`, hoặc kèm số sai, thì nhận lỗi cư dân không tồn tại, không có hồ sơ mới, không có nhật ký, và kể cả khi cư dân đó `Ngừng hoạt động` thì lỗi vẫn là lỗi không tồn tại; kèm đúng số điện thoại hoặc CCCD thì thêm được và cư dân vào phạm vi BQL A; cư dân chưa có hồ sơ và cư dân trong phạm vi không cần trường này, verifies **AC-14**, **AC-4**.
- Hiệu năng: dựng vài nghìn tài khoản cư dân với hồ sơ ở nhiều tòa, chạy danh sách và đếm của BQL, ghi kết quả `EXPLAIN ANALYZE` của điều kiện `chuaCoHoSo OR coToaTrong` vào `verify.md`; nếu thành subplan chậm theo từng dòng thì đổi sang `LEFT JOIN LATERAL` gom tập tòa một lần, verifies **AC-1**.
- Ngoài phạm vi ở cả bảy endpoint có `{maNguoiDung}` (kể cả `DELETE .../login-lock`): 404 cùng câu, dữ liệu không đổi, không có dòng nhật ký mới, phiên của cư dân còn nguyên, verifies **AC-2**.
- Luồng tạo rồi thêm hồ sơ: BQL A tạo cư dân, thấy nó, thêm hồ sơ ở căn tòa A, vẫn thấy; BQL B thêm hồ sơ ở tòa B cho một cư dân chưa có hồ sơ khác thì BQL A không còn thấy cư dân đó, verifies **AC-4**.
- BQL chưa gán tòa: chỉ thấy cư dân chưa có hồ sơ, tạo được tài khoản, verifies **AC-5**.
- Gỡ tòa A khỏi BQL A (spec 0022) rồi gọi lại ngay: cư dân A biến mất mà không cần đăng nhập lại, verifies **AC-6**.
- Bộ lọc: `maToaNha` trong phạm vi, ngoài phạm vi (404), không tồn tại (BQL 404, Admin trang rỗng), `chuaCoHoSo=true`, `chuaCoHoSo=abc` (400), gửi cả hai (400), verifies **AC-7**.
- Trường `toaNha` đúng thứ tự, không lặp, có cả tòa ngoài phạm vi, rỗng cho nhân viên; danh sách chỉ tốn một truy vấn thêm (đếm câu lệnh như test truy vấn theo lô của spec 0008), verifies **AC-8**.
- Ô chọn: BQL A gõ tên cư dân B thì không ra; gõ đúng số điện thoại hoặc đúng CCCD thì ra; gõ một phần số của cư dân B thì không ra; cư dân chưa có hồ sơ ra khi gõ tên, verifies **AC-9**.
- Admin: chạy lại các test tài khoản của spec 0008 không sửa assert nào ngoài trường `toaNha` mới, verifies **AC-10**.
- Giao diện (Vitest + Testing Library): cột Tòa ba trường hợp hiển thị; ô lọc chỉ hiện cho BQL, ghi lên URL, về trang 1; lỗi `NOT_FOUND` khi lọc hiện nút "Bỏ lọc tòa"; dòng "Tòa cư trú" ở trang chi tiết, verifies **AC-11**.
- Seed (`SeedTestcontainersConfiguration`): các khẳng định của AC-12 đúng, chạy seed hai lần không nhân đôi, verifies **AC-12**.
- Chạy đua (`CyclicBarrier`): BQL A đặt lại mật khẩu trong lúc hồ sơ `Chờ xác minh` duy nhất ở tòa A bị hủy; kết quả hoặc đặt lại xong, hoặc 404, không lỗi 500, không deadlock, verifies **AC-13**.

## Build plan

Theo Tracer Bullet: lát đầu chạy thật từ SQL tới API và test cho luật phạm vi, lát sau làm dày bộ lọc, trường hiển thị và giao diện, rồi bịt đường lộ ở ô chọn cư dân.

1. **Đường mỏng: luật tòa ở danh sách, chi tiết và thao tác ghi.** `ToaCuDanQuery` (đoạn SQL, `toaCua`); `PhamViToaTaiKhoan`; `TaiKhoanPhamViService.phamViToa`, `kiemThay` mới và `trongPhamViToa`; `BoLocTaiKhoan.phamViToa` với nhánh danh sách rỗng; nối vào `TaiKhoanTraCuuService` và `TaiKhoanDichService` (không sửa `NguoiQuanLy`); seed `0900000015` trong `R__seed_07_phan_cong.sql` (hoặc file seed mới đặt sau nó) và sửa các assert seed bị ảnh hưởng; test tích hợp hai tòa, từng trạng thái hồ sơ, bảy endpoint ngoài phạm vi (kể cả `login-lock`), luồng tạo rồi thêm hồ sơ, BQL chưa gán, gỡ tòa, Admin, chạy đua, satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-6**, **AC-10**, **AC-12**, **AC-13**.
2. **Bộ lọc và trường `toaNha`.** Tham số `maToaNha`, `chuaCoHoSo` cùng kiểm 400 và 404; trường `toaNha` ở hai DTO (một truy vấn theo lô); cập nhật `docs/api/openapi.json`; test bộ lọc và đếm truy vấn, satisfies **AC-7**, **AC-8**, **AC-10**.
3. **Giao diện `/tai-khoan`.** `pnpm gen:api`; cột Tòa; ô lọc Tòa cho BQL trên URL với nút "Bỏ lọc tòa" khi gặp `NOT_FOUND`; dòng "Tòa cư trú" ở trang chi tiết; test Vitest; kiểm bàn phím và tương phản, satisfies **AC-11**.
4. **Ô chọn cư dân và thêm hồ sơ cư trú.** Tham số `phamViToa` ở `CuTruDinhDanhService` và `CuTruDinhDanhQuery.timLuaChon`, so khớp chính xác cho cư dân ngoài phạm vi, `TimCuDanService` lấy phạm vi từ `TaiKhoanPhamViService`; `dinhDanhXacNhan` ở `ThemHoSoCuTruRequest` và bước kiểm trong `ThemHoSoCuTruService.them`; giao diện `/ho-so-cu-tru` gửi `q` đã chọn; xác nhận `maCuDanKhop` ở `/residency-records` (`DanhSachHoSoCuTruService`) không trả số đếm hay dấu hiệu nào cho biết có cư dân khớp ngoài phạm vi; test ô chọn, test thêm hồ sơ, kiểm lại luồng trên giao diện; OpenAPI, satisfies **AC-9**, **AC-14**, **AC-4**.
5. **Hoàn tất.** Test hiệu năng với `EXPLAIN ANALYZE`; `verify.md` liệt kê bước kiểm tay với tài khoản seed của AC-12; cập nhật Follow-up "thu hẹp theo tòa" ở spec 0008 và câu "không thu hẹp" ở spec 0022 thành liên kết tới spec này, satisfies **AC-12**.

## Consequences

**Positive**:
- BQL chỉ thao tác được trên cư dân của tòa mình, khớp với cách mọi phân hệ khác đã giới hạn theo tòa từ spec 0022.
- Số điện thoại, email và CCCD của cư dân tòa khác không còn lộ qua `/tai-khoan` và ô chọn cư dân.
- Luồng tạo tài khoản rồi thêm hồ sơ không đổi, không cần cột hay bảng mới.
- BQL phụ trách nhiều tòa lọc nhanh hơn và thấy rõ vì sao một tài khoản nằm trong danh sách.

**Negative / tradeoffs**:
- Cư dân chưa có hồ sơ hiện với mọi BQL. Một tài khoản bị tạo nhầm mà không ai thêm hồ sơ sẽ nằm trong danh sách của mọi tòa cho tới khi Admin hoặc BQL ngừng hoạt động nó.
- Cư dân đã chuyển đi vẫn nằm trong phạm vi BQL tòa cũ mãi mãi (vì hồ sơ `Hết hiệu lực` được tính). Danh sách của mỗi tòa sẽ dài dần theo thời gian; ô lọc `trangThai` giúp phần nào.
- Phân hệ `auth` đọc thẳng bảng của `cutru` và `canho` (`ho_so_cu_tru`, `can_ho`, `tang`, `toa_nha`) bằng SQL chỉ đọc. Đây là cùng kiểu đã có ở `hotro` và `thanhtoan`, nhưng đổi cấu trúc các bảng này thì phải sửa cả `ToaCuDanQuery`.
- Khoảng hở chạy đua của AC-13 được chấp nhận.
- Lộ thông tin đã chấp nhận: lỗi 409 `AUTH_IDENTITY_TAKEN` khi tạo hoặc sửa vẫn cho BQL biết một số điện thoại, email hay CCCD đã thuộc ai đó (spec 0008); ô chọn cư dân trả về cư dân tòa khác khi BQL gõ đúng số. Trường `toaNha` cho BQL biết tên tòa khác mà cư dân trong phạm vi từng ở.
- Mỗi request tài khoản của BQL tốn thêm một lần đọc `phan_cong_toa_nha` (qua `PhamViTruyCapService`, cache trong request) và một truy vấn tòa của cư dân.
- Đã chấp nhận, kế thừa từ spec 0008: `TaiKhoanDichService.khoa` khóa dòng tài khoản đích trước khi trả 404, nên BQL có thể giữ khóa dòng của một tài khoản ngoài phạm vi trong một transaction ngắn, và thời gian chờ khóa là một tín hiệu yếu về sự tồn tại của tài khoản. Spec này không làm nó tệ hơn.
- Thêm hồ sơ cư trú có thêm một trường `dinhDanhXacNhan`; giao diện phải nhớ gửi nó, nếu quên thì chỉ người chuyển tòa bị từ chối.

**Neutral**:
- Không có migration, mã lỗi hay biến môi trường mới. Hàm dựng của `TaiKhoanTomTat` và `TaiKhoanChiTietResponse` đổi, nên kiểu sinh ra ở frontend và các test dựng hai DTO này phải cập nhật.
- Các test tài khoản cũ của BQL dùng cư dân tòa A với BQL `0900000002` vẫn đúng; test nào dựng cư dân trên DB trống mà không có hồ sơ sẽ thành cư dân chưa có hồ sơ và vẫn thấy được.
- Người vừa là BQL vừa là BQT hoặc kế toán thấy mọi cư dân thuần. Đó là hệ quả của luật "vai trò toàn khu thắng"; mục Deferred "Phạm vi tòa riêng theo từng vai trò" sẽ xét lại.

## Follow-up

- [ ] Cân nhắc mở `GET /api/v1/buildings` cho Admin (hoặc trả danh sách tòa kèm trang tài khoản) để Admin cũng có ô lọc Tòa trên giao diện.
- [ ] Nếu danh sách tài khoản mỗi tòa dài quá vì cư dân cũ, cân nhắc mặc định ẩn cư dân chỉ còn hồ sơ `Hết hiệu lực` lâu hơn một mốc thời gian.
- [ ] Spec 0008 (Follow-up "thu hẹp theo tòa") và spec 0022 (câu "không thu hẹp trong spec này") nên trỏ sang spec này sau khi xây xong (bước 5 của Build plan).

## Rationale

Lý do và các phương án đã cân nhắc: xem [rationale.md](rationale.md).
