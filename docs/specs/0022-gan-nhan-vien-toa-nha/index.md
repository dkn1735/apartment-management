# 0022. Gán nhân viên vào tòa nhà: bảng phân công theo người dùng, Admin gán trên trang tài khoản, vai trò toàn khu thắng

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Hiện mọi nhân viên đều thấy mọi tòa. Spec này thêm bảng `phan_cong_toa_nha` (mỗi dòng là một người dùng phụ trách một tòa) để BQL, Kỹ thuật và Bảo vệ chỉ thấy và thao tác trong tòa được gán, còn BQT và Kế toán vẫn thấy toàn khu. Chỉ Admin gán và gỡ, bằng một ô chọn nhiều tòa trên trang chi tiết tài khoản; BQL tạo tòa thì được tự gán ngay. Toàn bộ thay đổi phạm vi nằm trong `PhamViTinhToan` (lớp tính phạm vi dùng chung của spec 0006), nên khoảng 40 chỗ kiểm phạm vi ở các phân hệ không phải sửa. Cần migration `V25` (tạo bảng và gán sẵn mọi nhân viên hiện có vào mọi tòa hiện có để không ai mất quyền), seed tòa B với nhân viên riêng, ba endpoint mới và hai mục giao diện.

## Requirements

**User stories**:
- Là Admin, tôi muốn chọn các tòa mà một nhân viên BQL, Kỹ thuật hoặc Bảo vệ phụ trách, để mỗi người chỉ làm việc trong tòa của mình.
- Là BQL, tôi muốn tòa tôi vừa tạo hiện ngay trong danh mục của tôi, để nhập tầng và căn hộ tiếp mà không phải chờ Admin.
- Là BQL hoặc BQT, tôi muốn xem ai đang phụ trách một tòa, để biết liên hệ ai và phát hiện tòa chưa có BQL.
- Là Kỹ thuật hoặc Bảo vệ, tôi chỉ muốn thấy dữ liệu của tòa mình phụ trách, để danh sách gọn và không thao tác nhầm tòa khác.

**Thuật ngữ dùng trong spec**:
- *Vai trò theo tòa*: `BAN_QUAN_LY`, `KY_THUAT`, `BAO_VE`. Phạm vi tòa lấy từ bảng phân công.
- *Vai trò toàn khu*: `BAN_QUAN_TRI`, `KE_TOAN`. Phạm vi tòa là mọi tòa.
- *Phạm vi tòa*: `PhamViTruyCap.maToaNha()` (mỗi request, vai trò lấy từ access token) và `HoSoResponse.phamVi.maToaNha` (trang hồ sơ, vai trò lấy từ DB). Cả hai do `PhamViTinhToan` tính (spec 0006, AC-6).
- *Ngoài phạm vi*: như spec 0006 và 0011: trả 404 `NOT_FOUND` "Không tìm thấy dữ liệu yêu cầu", hoặc không có trong danh sách. Không phân biệt với dữ liệu không tồn tại.
- *Tài khoản đích*: tài khoản có `maNguoiDung` trên path. Mã sai định dạng hoặc không tồn tại trả 404 `NOT_FOUND` "Không tìm thấy tài khoản" (cùng câu của spec 0008).

**Acceptance criteria**

*Tính phạm vi*

- **AC-1**: `PhamViTinhToan.tinh` nhận thêm `maNguoiDung` và tính phạm vi tòa theo thứ tự sau:
  - Có ít nhất một vai trò toàn khu: phạm vi là mọi tòa (`ToaNhaService.danhSachMaToaNha()` như hiện nay).
  - Không có vai trò toàn khu nhưng có ít nhất một vai trò theo tòa: phạm vi là các `ma_toa_nha` trong `phan_cong_toa_nha` của `maNguoiDung`.
  - Còn lại (chỉ Admin, chỉ cư dân, không vai trò): rỗng.

  Danh sách tăng dần theo mã. Phạm vi căn hộ của cư dân giữ nguyên. Quy tắc là hợp nhất: người vừa có vai trò toàn khu vừa có vai trò theo tòa nhận mọi tòa cho mọi vai trò của mình. Đây là giới hạn đã biết (xem *Consequences*). Bảng phân công luôn đọc từ DB, nhớ trong request như hiện nay, nên gán hay gỡ tòa có hiệu lực từ request kế tiếp mà không cần đăng nhập lại.

  Trong request, một tòa nằm trong phạm vi khi **cả hai** cùng đúng: vai trò theo tòa có trong access token, và DB có dòng phân công. Hai ca token lệch DB đều an toàn:
  - Vừa bị gỡ vai trò theo tòa cuối cùng: token còn vai trò nhưng dòng phân công đã xóa (AC-11), nên phạm vi rỗng ngay.
  - Vừa được thêm vai trò: token chưa có vai trò, nên phạm vi rỗng cho tới lần làm mới phiên.

  Ca đã có từ trước, không đổi: người bị hạ từ vai trò toàn khu vẫn giữ mọi tòa cho tới khi token hết hạn.
- **AC-2**: Nhân viên có vai trò theo tòa nhưng chưa được gán tòa nào thì có phạm vi tòa rỗng:
  - `GET /buildings` trả trang rỗng.
  - Mọi API có tham số hoặc dữ liệu theo tòa trả 404 hoặc danh sách rỗng như dữ liệu ngoài phạm vi.
  - Trang hồ sơ hiện mục tòa là "Không có" như hiện tại.

  Không có mã lỗi hay thông báo riêng.
- **AC-3**: Không đổi hợp đồng API nào đã có. Các lớp chặn phạm vi đang có ở `canho`, `cutru`, `phuongtien`, `chiso` chặn đúng dữ liệu thật của tòa khác:
  - BQL, Kỹ thuật, Bảo vệ của tòa `A` không thấy, không sửa, không ghi được dữ liệu của tòa `B` (404 hoặc không có trong danh sách).
  - BQT và Kế toán thấy cả hai tòa.

  Mỗi phân hệ có ít nhất một integration test dùng dữ liệu seed của tòa `B` để chứng minh điều này. Điều kiện đạt theo quy tắc của spec 0006: đọc hay ghi dữ liệu tòa khác đều trả 404 `NOT_FOUND` (không phải 403), danh sách thì không có dòng của tòa khác.

*Xem và gán tòa cho một tài khoản (chỉ Admin)*

- **AC-4**: `GET /api/v1/accounts/{maNguoiDung}/buildings`, chỉ `QUAN_TRI_VIEN`.
  - Trả 200 `message` "Lấy danh sách tòa phụ trách thành công".
  - `data` là `TaiKhoanToaNhaResponse { apDung: boolean, toaNha: [{ maToaNha, tenToaNha, duocGan: boolean, ganLuc: string | null }] }`.
  - `toaNha` gồm **mọi** tòa trong hệ thống, tăng dần theo `maToaNha`, không phân trang.
  - `duocGan` và `ganLuc` lấy từ `phan_cong_toa_nha`; `ganLuc` là `null` khi chưa gán, ngược lại là `Instant` dạng ISO 8601 như mọi mốc thời gian khác (spec 0001).
  - `apDung` là `true` khi tài khoản đích (theo DB, không theo token vì đây là tài khoản của người khác) có ít nhất một vai trò theo tòa. Tài khoản chỉ có vai trò toàn khu, cư dân hay Admin nhận `apDung: false` và đủ danh sách tòa với `duocGan: false`.
  - Tài khoản đích sai hoặc không tồn tại trả 404.
- **AC-5**: `PUT /api/v1/accounts/{maNguoiDung}/buildings`, chỉ `QUAN_TRI_VIEN`, body `{ maToaNha: string[] }`. Danh sách gửi lên thay toàn bộ tòa đang gán.
  - Mỗi phần tử được cắt khoảng trắng hai đầu và đổi chữ hoa (`Locale.ROOT`); phần tử trùng sau chuẩn hóa được bỏ.
  - Thành công trả 200 `message` "Cập nhật tòa phụ trách thành công", `data` như AC-4 đọc lại sau khi ghi.
  - Dòng đã có và vẫn được giữ thì giữ nguyên `gan_luc`. Dòng mới lấy `gan_luc` từ `Clock` (cắt tới micro giây).
  - Danh sách rỗng hợp lệ với mọi tài khoản và gỡ hết tòa.
- **AC-6**: Thứ tự kiểm của `PUT`:
  1. **Hình dạng body**, trả 400 `VALIDATION_FAILED` "Dữ liệu không hợp lệ", mục `maToaNha`:
     - `maToaNha` vắng, `null` hoặc không phải mảng: "Vui lòng gửi danh sách tòa nhà".
     - Có phần tử không phải chuỗi hoặc rỗng sau khi cắt khoảng trắng: "Mã tòa nhà không hợp lệ".
     - Quá 100 phần tử sau khi bỏ trùng: "Tối đa 100 tòa nhà".

     Body vắng hoặc không phải JSON đối tượng trả 400 `MALFORMED_REQUEST` như hiện có.
  2. **Khóa tài khoản đích** (404 như AC-4).
  3. **Vai trò** (409 theo AC-7).
  4. **Tòa không tồn tại**, kể cả mã sai định dạng: 400 `VALIDATION_FAILED`, một mục `maToaNha` "Không tìm thấy tòa nhà: <các mã>".
     - Các mã đã chuẩn hóa, tăng dần, cách nhau bằng dấu phẩy và khoảng trắng.
     - Tối đa 10 mã; nhiều hơn thì thêm ", …" sau mã thứ mười.
     - Mỗi mã dài quá 20 ký tự được cắt còn 20 ký tự.
     - Chuẩn hóa chữ hoa là chủ ý, vì mã tòa trong DB luôn khớp `^[A-Z0-9]{1,10}$` (V15).

  Ở bước 1, chỉ báo lỗi của luật đầu tiên bị vi phạm theo đúng thứ tự trên, nên `errors` luôn có đúng một mục. Trường lạ trong body bị bỏ qua. Có lỗi ở một bước thì không chạy các bước sau và không ghi gì. Lệnh ghi gặp lỗi khóa ngoại tới `toa_nha` (tòa mất đi giữa lúc kiểm và lúc ghi) thì đổi thành đúng lỗi 400 của bước 4, qua `LoiCoSoDuLieu`.
- **AC-7**: Danh sách sau chuẩn hóa khác rỗng mà tài khoản đích (theo DB, đọc dưới khóa) không có vai trò theo tòa nào thì trả 409 `AUTH_ROLE_NOT_BUILDING_SCOPED` "Chỉ gán tòa cho tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ." Tài khoản ở trạng thái `Tạm khóa` hay `Ngừng hoạt động` vẫn gán được nếu có vai trò theo tòa.
- **AC-8**: `PUT` có thay đổi thì ghi đúng một sự kiện nhật ký `AUTH_PHAN_CONG_TOA_NHA` ("Cập nhật tòa phụ trách"):
  - Người thực hiện là Admin, đối tượng là `DoiTuongTacDong.nguoiDung(maNguoiDung)`.
  - Chi tiết `{ them: [...], go: [...], nguon: "CAP_NHAT" }`, hai danh sách tăng dần.

  `PUT` không đổi gì vẫn trả 200 nhưng không ghi nhật ký. Mọi sự kiện `AUTH_PHAN_CONG_TOA_NHA` (cả AC-10, AC-11) ghi qua `NhatKyService` trong cùng transaction với thay đổi, như các sự kiện `auth` khác.
- **AC-9**: `PUT` khóa dòng tài khoản đích (`TaiKhoanDichService.khoa`, `SELECT ... FOR UPDATE`) trước khi đọc vai trò và dòng phân công. Vì vậy hai `PUT` cùng lúc, hay `PUT` chạy cùng lúc với gỡ vai trò (AC-11), chạy nối tiếp. Không bao giờ còn dòng phân công của tài khoản không có vai trò theo tòa. Hai `PUT` cùng lúc thì bản sau thắng, và nhật ký của mỗi bản ghi đúng phần chênh lệch nó đã ghi.

*Phân công tự động*

- **AC-10**: Tạo tòa:
  - `POST /api/v1/buildings` thành công thì gán người tạo vào tòa mới **trong cùng transaction**.
  - Ghi nhật ký `AUTH_PHAN_CONG_TOA_NHA`: người thực hiện là người tạo, chi tiết `{ them: [maToaNha], go: [], nguon: "TAO_TOA_NHA" }`.
  - Ở request kế tiếp, người tạo thấy tòa trong `GET /buildings` và mở được `/toa-nha/<mã>`.
  - Nhân viên khác chưa thấy tòa này cho tới khi Admin gán.
  - `ganNguoiTaoToa` khóa dòng tài khoản người tạo (`SELECT ... FOR UPDATE`, cùng khóa với AC-9 và AC-11) rồi mới đọc vai trò DB, và thêm dòng bằng `ON CONFLICT DO NOTHING`. Vì vậy chạy cùng lúc với gỡ vai trò hay với `PUT` của Admin không để lại dòng mồ côi và không lỗi trùng khóa.
  - Người tạo không còn vai trò theo tòa trong DB (token chưa hết hạn sau khi bị gỡ vai trò): tòa vẫn được tạo, bỏ qua việc gán, không lỗi, không ghi nhật ký phân công.
  - Tạo tòa thất bại (400, 409) thì không có dòng phân công nào.
- **AC-11**: Gỡ vai trò:
  - `DELETE /api/v1/accounts/{maNguoiDung}/roles/{vaiTro}` gỡ vai trò theo tòa **cuối cùng** của tài khoản: xóa mọi dòng phân công của tài khoản trong cùng transaction, ghi `AUTH_PHAN_CONG_TOA_NHA` với chi tiết `{ them: [], go: [...], nguon: "GO_VAI_TRO" }` (không ghi khi tài khoản không có dòng nào).
  - Tài khoản còn một vai trò theo tòa khác: giữ nguyên phân công.
  - Thêm vai trò theo tòa cho tài khoản (spec 0008): phân công bắt đầu từ rỗng.
  - Đổi trạng thái tài khoản (`Tạm khóa`, `Ngừng hoạt động`, mở lại): không đụng tới phân công.

*Nhân viên phụ trách một tòa*

- **AC-12**: `GET /api/v1/buildings/{buildingId}/staff`, chỉ `BAN_QUAN_LY` và `BAN_QUAN_TRI`.
  - `buildingId` được đổi chữ hoa. Tòa ngoài phạm vi, kể cả mã sai định dạng, trả 404.
  - Trả 200 `message` "Lấy danh sách nhân viên phụ trách thành công".
  - `data` là mảng không phân trang `NhanVienToaNhaResponse[]`, mỗi phần tử `{ maNguoiDung, hoTen, vaiTro: VaiTro[], trangThaiTaiKhoan, ganLuc }`. Một dòng cho mỗi người có dòng phân công với tòa **và** đang có ít nhất một vai trò theo tòa (nối trong với ba bảng vai trò, nên dòng mồ côi do sửa tay DB không hiện).
  - `vaiTro` chỉ gồm vai trò theo tòa của người đó theo DB, theo thứ tự enum, không bao giờ rỗng.
  - `trangThaiTaiKhoan` là nguyên chữ tiếng Việt trong DB (`Hoạt động`, `Tạm khóa`, `Ngừng hoạt động`). `ganLuc` là `Instant` ISO 8601.
  - Sắp xếp theo `hoTen` (collation `vi-VN-x-icu`), rồi `maNguoiDung`.
  - Không trả số điện thoại, email, CCCD hay trường chi tiết của vai trò.
  - Tòa chưa có ai phụ trách thì trả mảng rỗng.

*Migration và seed*

- **AC-13**: Migration `V25__phan_cong_toa_nha.sql` tạo bảng theo *Data model sketch*, rồi gán mọi người dùng đang có dòng ở `nhan_vien_bql`, `nhan_vien_ky_thuat` hoặc `nhan_vien_bao_ve` vào mọi tòa đang có (`gan_luc` là `now()`). Sau khi nâng cấp, không nhân viên nào mất tòa họ đang thấy. Trên DB trống, bước gán sẵn không tạo dòng nào.
- **AC-14**: File seed mới `db/seed/R__seed_07_phan_cong.sql`, viết theo đúng mẫu của `R__seed_01_xac_thuc.sql`:
  - Mọi lệnh đều lũy đẳng, chạy lại không nhân đôi. Tài khoản dùng `ON CONFLICT (so_dien_thoai) DO NOTHING`. Dòng vai trò (`nhan_vien_bql`, ...) và `cu_dan` dùng `ON CONFLICT (ma_nguoi_dung) DO NOTHING`, tra `ma_nguoi_dung` qua số điện thoại. `toa_nha`, `tang`, `can_ho` dùng `ON CONFLICT` theo khóa chính. Phân công dùng `ON CONFLICT DO NOTHING` theo khóa chính. Các dòng còn lại dùng `WHERE NOT EXISTS`.
  - Mã tự sinh (`ma_nguoi_dung`, `ma_nv`, ...) để DB tạo. Mật khẩu cùng hash với các tài khoản seed khác.
  - Thứ tự lệnh: tài khoản, dòng vai trò, không gian, cư trú và phương tiện, đồng hồ, rồi phân công.

  Nội dung:
  - Tòa `B` "Tòa B", 2 tầng (`B-01`, `B-02`), căn `B-0101` và `B-0201`, khu vực dùng chung "Sảnh tòa B".
  - Một đồng hồ điện đang dùng của căn `B-0101`.
  - Ba tài khoản nhân viên mới: `0900000011` BQL, `0900000012` Kỹ thuật, `0900000013` Bảo vệ, chỉ phụ trách tòa `B`.
  - Cư dân `0900000014` có hồ sơ cư trú `Hợp lệ` ở `B-0101` và một phương tiện.
  - Gán các tài khoản seed cũ `0900000002`, `0900000003`, `0900000005` vào tòa `A`, không gán tòa `B`. Trên DB trống thì đó là tòa duy nhất của họ. Trên DB demo đã nâng cấp, họ còn giữ các tòa mà `V25` đã gán sẵn; seed không gỡ.

*Giao diện*

- **AC-15**: Trang `/tai-khoan/[ma]` có thẻ "Tòa phụ trách", chỉ hiện và chỉ gọi API khi người xem có `QUAN_TRI_VIEN`.
  - `apDung` là `false`: hiện "Tài khoản này không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ nên không cần gán tòa." và không có ô chọn.
  - Đang tải: khung chờ (skeleton) như các thẻ khác của trang. Tải lỗi: câu lỗi của server trong vùng lỗi của thẻ, kèm nút "Thử lại".
  - `apDung` là `true`: một `fieldset` có `legend` "Tòa phụ trách", mỗi tòa một checkbox có nhãn "<maToaNha> · <tenToaNha>", theo thứ tự `maToaNha` của response. Có nút "Lưu" (tắt khi chưa đổi gì hoặc đang lưu) và nút "Hủy" (trả về trạng thái đã lưu). Không chặn rời trang khi còn thay đổi chưa lưu.
  - Không có tòa nào trong hệ thống: hiện "Chưa có tòa nhà nào".
  - Lưu thành công: toast "Đã cập nhật tòa phụ trách" và cập nhật thẻ từ response.
  - Xử lý lỗi theo `errorCode`: `AUTH_ROLE_NOT_BUILDING_SCOPED` và `VALIDATION_FAILED` hiện câu của server trong vùng lỗi của thẻ rồi tải lại thẻ. Lựa chọn chưa lưu bị bỏ, đây là chủ ý vì dữ liệu trên server đã khác. `NOT_FOUND` theo cách trang đang xử lý tài khoản không tồn tại. Lỗi khác hiện câu của server trong vùng lỗi và giữ nguyên lựa chọn.
  - Thêm, sửa hay gỡ vai trò thành công trên cùng trang thì tải lại thẻ này.
- **AC-16**: Trang `/toa-nha/[maToaNha]` có thẻ "Nhân viên phụ trách", chỉ hiện và chỉ gọi API khi người xem có `BAN_QUAN_LY` hoặc `BAN_QUAN_TRI`.
  - Bảng có các cột Họ tên, Vai trò (nhãn tiếng Việt từ `frontend/src/lib/vai-tro.ts`, nhiều vai trò cách nhau bằng dấu phẩy), Trạng thái tài khoản, Phụ trách từ (ngày `dd/MM/yyyy` theo giờ Việt Nam).
  - Thẻ đặt sau phần thông tin tòa và danh sách tầng. Đang tải: khung chờ. Tải lỗi: câu lỗi của server kèm nút "Thử lại".
  - Mảng rỗng: chỉ hiện "Chưa có nhân viên phụ trách", không hiện dòng nhắc bên dưới.
  - Mảng khác rỗng mà không ai có `BAN_QUAN_LY`: hiện thêm dòng nhắc "Chưa có Ban quản lý phụ trách tòa này" phía trên bảng.
  - Trạng thái tài khoản hiện nguyên chữ server trả.
- **AC-17**: Hai thẻ đạt WCAG AA:
  - Dùng được hoàn toàn bằng bàn phím, focus nhìn thấy được.
  - Mỗi checkbox có nhãn bấm được.
  - Vùng lỗi của thẻ "Tòa phụ trách" có `role="alert"` và được nối với `fieldset` bằng `aria-describedby`.
  - Bảng nhân viên có `caption` (có thể ẩn bằng `sr-only`) và tiêu đề cột.
- **AC-18**: Không thêm trang mới, không đổi `muc-chuc-nang.ts`. Trang hồ sơ không đổi code; mục tòa hiện đúng phạm vi mới theo AC-1, ví dụ seed `0900000012` thấy `B`, seed `0900000004` (Kế toán) thấy `A, B`.

## Decision

**Chosen option**: Option 1: Bảng phân công theo người dùng, tính trong `PhamViTinhToan`, vai trò toàn khu thắng.

Phạm vi tòa của nhân viên theo tòa lấy từ bảng `phan_cong_toa_nha` khóa theo `ma_nguoi_dung`. Phân hệ `auth` sở hữu bảng và service. Chỉ Admin gán, bằng `PUT` cả danh sách trên trang tài khoản. Mọi chỗ kiểm phạm vi hiện có giữ nguyên.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (migration `V25__phan_cong_toa_nha.sql`):

| Cột | Kiểu | Null | Ràng buộc |
|---|---|---|---|
| `ma_nguoi_dung` | `VARCHAR(30)` | không | phần đầu của `pk_phan_cong_toa_nha`; `fk_phan_cong_toa_nha_nguoi_dung` tới `nguoi_dung_he_thong (ma_nguoi_dung)` `ON DELETE RESTRICT` |
| `ma_toa_nha` | `VARCHAR(20)` (cùng kiểu `toa_nha.ma_toa_nha` ở V2) | không | phần sau của `pk_phan_cong_toa_nha`; `fk_phan_cong_toa_nha_toa_nha` tới `toa_nha (ma_toa_nha)` `ON DELETE RESTRICT`; index `idx_phan_cong_toa_nha_ma_toa_nha` |
| `gan_luc` | `TIMESTAMPTZ` | không | `DEFAULT now()` chỉ cho SQL viết tay, migration và seed; code nghiệp vụ luôn tự gán từ `Clock` |

- Khóa chính `(ma_nguoi_dung, ma_toa_nha)` vừa chặn trùng vừa là index cho khóa ngoại `ma_nguoi_dung` (cột đầu của khóa chính), nên chỉ cần thêm index cho `ma_toa_nha` (spec 0002: mọi khóa ngoại có index).
- Quan hệ N:M giữa `nguoi_dung_he_thong` và `toa_nha`. Khóa theo `ma_nguoi_dung`, không theo `ma_nv` của từng bảng vai trò, vì gỡ vai trò xóa hẳn dòng `nhan_vien_*` (`TaiKhoanGhi.xoaVaiTro`), và phạm vi tính theo người.
- Không có thực thể JPA. Repository dùng `JdbcClient` như `TaiKhoanGhi`, `ToaNhaGhi`.

**Lớp và luồng** (phân hệ `auth` trừ khi ghi khác):

- `auth.repository.PhanCongToaNhaRepository`: `maToaNhaCua(maNguoiDung)`, `dongCua(maNguoiDung)` (mã tòa và `gan_luc`), `them(maNguoiDung, List<String> maToaNha, Instant ganLuc)`, `xoa(maNguoiDung, List<String> maToaNha)`, `xoaHet(maNguoiDung)` (trả các mã đã xóa), `nhanVienCuaToa(maToaNha)` (join `nguoi_dung_he_thong` và ba bảng vai trò theo tòa).
- `auth.service.PhanCongToaNhaService` (mức thấp, không phụ thuộc `canho`; phụ thuộc repository, `TaiKhoanQuery` để khóa dòng tài khoản và đọc vai trò, `NhatKyService`, `Clock`): `ganNguoiTaoToa(maNguoiDung, maToaNha)` (AC-10), `goHetKhiMatVaiTro(maNguoiThucHien, maNguoiDung, vaiTroConLai)` (AC-11, chạy dưới khóa mà `VaiTroTaiKhoanService.go` đang giữ). Ghi nhật ký cho mọi thay đổi.
- `auth.service.TaiKhoanToaNhaService`: `xem(maNguoiDung)` (AC-4), `capNhat(nguoi, maNguoiDung, request)` (AC-5 đến AC-9). Phụ thuộc `PhanCongToaNhaService`, `TaiKhoanDichService`, `TaiKhoanQuery`, `ToaNhaService` (`canho`), `NhatKyService`, `Clock`.
- `auth.service.NhanVienToaNhaService`: `cuaToa(maToaNha)` (AC-12).
- `auth.controller.TaiKhoanToaNhaController` (`/api/v1/accounts/{maNguoiDung}/buildings`, `GET` và `PUT`, mỗi handler `@ChoPhep(QUAN_TRI_VIEN)`). `auth.controller.NhanVienToaNhaController` (`/api/v1/buildings/{buildingId}/staff`, `@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI })`, gọi `PhamViTruyCap.yeuCauToaNha` trước).
- `PhamViTinhToan` đổi chữ ký thành `tinh(String maNguoiDung, Set<VaiTro> vaiTro, String maCuDanHoacNull)`, phụ thuộc thêm `PhanCongToaNhaRepository` (gọi thẳng repository cùng phân hệ, theo mẫu "chỉ phụ thuộc repository" của `CuTruDinhDanhService`). Lớp này chạy ở mọi request đã xác thực, nên không được phụ thuộc service ghi có nhật ký, để tránh vòng phụ thuộc bean. `PhanCongToaNhaService` chỉ dùng cho các đường ghi. Hai nơi gọi `PhamViTruyCapService` và `HoSoService` truyền thêm `maNguoiDung`. Bỏ hằng `NHAN_VIEN`, thay bằng hai tập `TOAN_KHU` và `THEO_TOA`.
- `canho.service.ThemToaNhaService.them` gọi `PhanCongToaNhaService.ganNguoiTaoToa` sau khi thêm tầng và trước khi ghi nhật ký tạo tòa.
- `auth.service.VaiTroTaiKhoanService.go` gọi `PhanCongToaNhaService.goHetKhiMatVaiTro` ngay sau `xoaVaiTro`, dưới cùng khóa tài khoản. Lớp này đã khoảng 200 dòng nên chỉ thêm một dòng gọi và một tham số constructor, mọi logic nằm ở service mới.
- `canho.service.ToaNhaService` thêm `tatCa()` trả `(maToaNha, tenToaNha)` của mọi tòa tăng dần theo mã, cho AC-4 và AC-6 (kiểm tồn tại).
- `nhatky.dto.LoaiThaoTac` thêm `AUTH_PHAN_CONG_TOA_NHA("Cập nhật tòa phụ trách")`. `auth.service.ChiTietTaiKhoan` thêm record `PhanCongToaNha(List<String> them, List<String> go, String nguon)`. `AuthErrorCodes` thêm `AUTH_ROLE_NOT_BUILDING_SCOPED`.
- Không có vòng phụ thuộc bean: `ThemToaNhaService` phụ thuộc `PhanCongToaNhaService`, còn `PhanCongToaNhaService` không phụ thuộc gì trong `canho`. Chỉ `TaiKhoanToaNhaService` gọi `ToaNhaService`.

**State transitions** (một cặp người dùng và tòa):

| Từ | Sự kiện | Tới | Ghi chú |
|---|---|---|---|
| chưa gán | Admin `PUT` có tòa (tài khoản có vai trò theo tòa) | đã gán | `nguon` `CAP_NHAT` |
| chưa gán | BQL tạo tòa | đã gán | `nguon` `TAO_TOA_NHA` |
| đã gán | Admin `PUT` không có tòa | chưa gán | `nguon` `CAP_NHAT` |
| đã gán | Admin gỡ vai trò theo tòa cuối cùng | chưa gán | `nguon` `GO_VAI_TRO` |
| đã gán | Đổi trạng thái tài khoản | đã gán | không đổi |

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts/{maNguoiDung}/buildings` | GET | `maNguoiDung` | `TaiKhoanToaNhaResponse` | `QUAN_TRI_VIEN` | 404 |
| `/api/v1/accounts/{maNguoiDung}/buildings` | PUT | `maNguoiDung`, body `{ maToaNha: string[] }` | `TaiKhoanToaNhaResponse` | `QUAN_TRI_VIEN` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 404, 409 `AUTH_ROLE_NOT_BUILDING_SCOPED` |
| `/api/v1/buildings/{buildingId}/staff` | GET | `buildingId` | `NhanVienToaNhaResponse[]` | `BAN_QUAN_LY`, `BAN_QUAN_TRI` | 404 |
| `/api/v1/buildings` | POST (đã có) | như spec 0011 | như spec 0011 | `BAN_QUAN_LY` | như spec 0011; thêm tác dụng AC-10 |
| `/api/v1/accounts/{maNguoiDung}/roles/{vaiTro}` | DELETE (đã có) | như spec 0008 | như spec 0008 | như spec 0008 | như spec 0008; thêm tác dụng AC-11 |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Tính phạm vi (request) | vai trò | claim vai trò trong access token (`VaiTroTrongToken`, như hiện nay) |
| Tính phạm vi (hồ sơ) | vai trò | DB (`VaiTroQuery`, như hiện nay) |
| Tính phạm vi | tòa của vai trò theo tòa | `phan_cong_toa_nha` theo `maNguoiDung` (claim `sub` hoặc người đang xem hồ sơ) |
| Tính phạm vi | tòa của vai trò toàn khu | `ToaNhaService.danhSachMaToaNha()` |
| `GET` tòa của tài khoản | `apDung` | vai trò DB của tài khoản đích (`TaiKhoanQuery.vaiTroCua`) giao với tập vai trò theo tòa |
| `GET` tòa của tài khoản | `maToaNha`, `tenToaNha` | `ToaNhaService.tatCa()` |
| `GET` tòa của tài khoản | `duocGan`, `ganLuc` | `phan_cong_toa_nha` của tài khoản đích |
| `PUT` tòa của tài khoản | tập tòa mới | body `maToaNha`, đã chuẩn hóa |
| `PUT` tòa của tài khoản | `them`, `go` | hiệu của tập mới với `phan_cong_toa_nha` đọc dưới khóa tài khoản |
| `PUT` tòa của tài khoản | `gan_luc` của dòng mới | `Clock` |
| `PUT` tòa của tài khoản | người thực hiện | `PhamViTruyCap.maNguoiDung()` (claim `sub`) |
| Tạo tòa | người được gán | tham số `maNguoiThucHien` đã có của `ThemToaNhaService.them` |
| Tạo tòa | có vai trò theo tòa không | vai trò DB của người tạo (`TaiKhoanQuery.vaiTroCua`) |
| Gỡ vai trò | vai trò còn lại | `TaiKhoanDich.vaiTro()` bỏ vai trò vừa gỡ |
| Danh sách nhân viên của tòa | `hoTen`, `trangThaiTaiKhoan` | `nguoi_dung_he_thong` |
| Danh sách nhân viên của tòa | `vaiTro` | có dòng ở `nhan_vien_bql`, `nhan_vien_ky_thuat`, `nhan_vien_bao_ve` |
| Danh sách nhân viên của tòa | `ganLuc` | `phan_cong_toa_nha.gan_luc` |
| Thẻ nhân viên phụ trách | dòng nhắc "Chưa có Ban quản lý" | suy ra ở frontend: không dòng nào có `BAN_QUAN_LY` trong `vaiTro` |
| Thẻ tòa phụ trách | hiện thẻ hay không | `HoSoResponse.vaiTro` của người đang xem chứa `QUAN_TRI_VIEN` |

**Key invariants**:
- Chỉ tài khoản đang có ít nhất một vai trò theo tòa mới có dòng phân công. Giữ ở service: mọi đường ghi (AC-7, AC-9, AC-10, AC-11) đều khóa dòng tài khoản rồi mới đọc vai trò.
- Mọi lệnh thêm phân công dùng `ON CONFLICT DO NOTHING`.
- Một cặp người dùng và tòa có tối đa một dòng (khóa chính).
- Mọi thay đổi bảng phân công qua code đều ghi đúng một sự kiện `AUTH_PHAN_CONG_TOA_NHA` có `nguon`. Gán sẵn của `V25` và seed là SQL, không ghi nhật ký. Đây là chủ ý.
- Phạm vi tòa của một người luôn tính bởi `PhamViTinhToan`, không nơi nào khác đọc `phan_cong_toa_nha` để quyết định quyền.

**Security model**:
- Chỉ Admin xem và đổi tòa phụ trách của một tài khoản. BQL không tự mở rộng phạm vi của mình được.
- Danh sách nhân viên phụ trách chỉ cho BQL và BQT, trong phạm vi tòa của họ. Chỉ trả họ tên, vai trò theo tòa, trạng thái và ngày bắt đầu phụ trách (tối thiểu hóa dữ liệu cá nhân, như spec 0014).
- Ngoài phạm vi luôn là 404, không lộ sự tồn tại của tòa (spec 0006).
- Phạm vi quản lý tài khoản của BQL (spec 0008, `TaiKhoanPhamViService`) **không** thu hẹp theo tòa trong spec này; việc đó làm ở [spec 0042](../0042-pham-vi-tai-khoan-bql-toa/index.md).
- Giới hạn đã biết: người vừa có vai trò toàn khu vừa có vai trò theo tòa có quyền ghi của vai trò theo tòa ở mọi tòa.
- Có nhật ký kiểm toán cho mọi lần gán và gỡ.

**Configuration required**: không có biến môi trường mới.

**Critical test scenarios**:
- Unit `PhamViTinhToan`: chỉ BQL có hai tòa được gán; chỉ Kỹ thuật chưa gán; BQT; Kế toán cộng Kỹ thuật; Admin; cư dân; không vai trò. Verifies **AC-1**, **AC-2**.
- Integration API gán: Admin gán `A` và `B` cho `0900000003`, gọi `GET /buildings` bằng tài khoản đó thấy hai tòa ngay ở request kế tiếp, không đăng nhập lại; Admin gỡ `B` thì `GET /buildings/B` trả 404. Verifies **AC-1**, **AC-4**, **AC-5**.
- Validation và thứ tự kiểm: body thiếu, phần tử rỗng, 101 phần tử, mã không tồn tại, tài khoản không tồn tại, tài khoản chỉ có `KE_TOAN` với danh sách khác rỗng (409) và rỗng (200). Verifies **AC-6**, **AC-7**.
- Nhật ký: `PUT` có đổi ghi một sự kiện đúng `them`, `go`; `PUT` giống hệt không ghi. Verifies **AC-8**.
- Chạy đồng thời: hai luồng cùng lúc, một luồng gỡ vai trò `KY_THUAT` cuối cùng, một luồng `PUT` tòa cho cùng tài khoản; sau cả hai, không còn dòng phân công nào mà tài khoản không có vai trò theo tòa. Cùng kiểu cho BQL tạo tòa chạy cùng lúc với Admin gỡ vai trò `BAN_QUAN_LY` của chính người đó: không dòng mồ côi, không lỗi 500. Verifies **AC-9**, **AC-10**, **AC-11**.
- Tạo tòa: BQL `0900000002` tạo tòa `C` rồi thấy `C`, Kỹ thuật `0900000003` không thấy `C`; tạo tòa trùng mã không để lại dòng phân công. Verifies **AC-10**.
- Gỡ vai trò: tài khoản có `BAN_QUAN_LY` và `BAO_VE`, gỡ `BAO_VE` thì giữ phân công, gỡ tiếp `BAN_QUAN_LY` thì xóa hết và ghi nhật ký `GO_VAI_TRO`; khóa tài khoản không đổi phân công. Verifies **AC-11**.
- Ngoài phạm vi thật, mỗi phân hệ một ca với seed tòa `B`: `canho` (BQL `A` gọi `GET /buildings/B` và tìm căn hộ lọc `B` được 404), `cutru` (BQL `A` không thấy hồ sơ cư trú của `B-0101`), `phuongtien` (BQL `A` không xem được xe của `B-0101`), `chiso` (Kỹ thuật `A` không ghi được chỉ số đồng hồ của `B-0101`); Kế toán thấy tổng hợp của cả `A` và `B`. Verifies **AC-3**.
- Phân quyền: Kỹ thuật, Kế toán gọi `/buildings/A/staff` nhận 403; BQL `B` gọi `/buildings/A/staff` nhận 404; BQL gọi `/accounts/{ma}/buildings` nhận 403. Verifies **AC-4**, **AC-12**.
- Migration và seed: DB có nhân viên và tòa từ trước được gán đủ sau `V25`; seed chạy hai lần không nhân đôi. Verifies **AC-13**, **AC-14**.
- Frontend (Vitest và Testing Library): thẻ "Tòa phụ trách" với `apDung` `false` và `true`, nút Lưu tắt khi chưa đổi, lỗi 409 hiện trong `role="alert"`, thao tác hoàn toàn bằng bàn phím; thẻ "Nhân viên phụ trách" rỗng, không có BQL, có dữ liệu; thẻ không hiện với Kế toán. Verifies **AC-15**, **AC-16**, **AC-17**.

## Build plan

Theo Tracer Bullet và năm bước của scope (backend, verify backend, frontend, verify cả hai, test): lát đầu là một đường mỏng chạy thật từ DB tới giao diện, các lát sau làm dày dần.

*Backend*

1. [x] Đường mỏng phạm vi:
   - Migration `V25` (bảng, index, gán sẵn) và `PhanCongToaNhaRepository`.
   - `PhamViTinhToan` đọc `PhanCongToaNhaRepository` theo quy tắc mới (đổi chữ ký, sửa hai nơi gọi).
   - `ToaNhaService.tatCa()`.
   - `GET` và `PUT /accounts/{ma}/buildings` với chuẩn hóa, thứ tự kiểm, khóa, mã lỗi và nhật ký.
   - Tạo `R__seed_07_phan_cong.sql` ngay ở lát này, lúc đầu chỉ gán `0900000002`, `0900000003`, `0900000005` vào tòa `A`. Lý do: Flyway chạy `V25` trước file `R__`, nên trên DB test bước gán sẵn không tạo dòng nào. Thiếu phần gán này thì mọi test cũ của BQL, Kỹ thuật, Bảo vệ đỏ vì 404.

   satisfies **AC-1**, **AC-2**, **AC-4**, **AC-5**, **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-13**, **AC-14**
2. [x] Phân công tự động: `ganNguoiTaoToa` trong `ThemToaNhaService` và `goHetKhiMatVaiTro` trong `VaiTroTaiKhoanService.go`, cùng nhật ký. satisfies **AC-10**, **AC-11**
3. [x] Danh sách nhân viên của tòa: `NhanVienToaNhaService`, `NhanVienToaNhaController`. satisfies **AC-12**
4. [x] Seed và test:
   - Mở rộng `R__seed_07_phan_cong.sql` với tòa `B`, nhân viên `B`, cư dân, phương tiện và đồng hồ.
   - Sửa các assert đếm dòng của seed trong `SchemaMigrationTest` (tài khoản, hash mật khẩu, tòa, căn hộ, hồ sơ cư trú).
   - Sửa các test cũ bị đỏ vì phạm vi hẹp lại, ví dụ test để BQL tạo tòa rồi để Kỹ thuật thao tác trên tòa đó (thêm bước gán), và test đếm tổng của BQT hay Kế toán (nay có thêm tòa `B`).
   - Thêm các ca ngoài phạm vi thật ở bốn phân hệ.

   satisfies **AC-3**, **AC-14**
5. [x] Sinh lại `docs/api/openapi.json` (`mvnw.cmd verify`). `PhanQuyenCoverageTest` xanh với ba handler mới. satisfies **AC-4**, **AC-12**

*Frontend*

6. [x] `pnpm gen:api`. Thẻ "Tòa phụ trách" (`the-toa-phu-trach.tsx`) trên `/tai-khoan/[ma]`: query, checkbox, Lưu và Hủy, xử lý `ApiError` theo `errorCode`, tải lại sau khi đổi vai trò. satisfies **AC-15**, **AC-17**
7. [x] Thẻ "Nhân viên phụ trách" trên `/toa-nha/[maToaNha]` chỉ cho BQL và BQT, dòng nhắc chưa có BQL. Kiểm trang hồ sơ với các tài khoản seed mới. satisfies **AC-16**, **AC-17**, **AC-18**
8. [x] Viết test Vitest cho hai thẻ. satisfies **AC-15**, **AC-16**, **AC-17**

## Migration plan

**Strategy**: một lần triển khai. `V25` tạo bảng và gán sẵn trong cùng một migration, code mới đọc bảng ngay. Không cần cờ tính năng: sau `V25`, mọi nhân viên hiện có thấy đúng như trước, nên khác biệt chỉ xuất hiện khi Admin bắt đầu thu hẹp.

**Phases**:
1. Triển khai bản có `V25`. Flyway chạy `V25` trước các file `R__`, nên trên DB đã có dữ liệu thì bước gán sẵn gán mọi nhân viên vào mọi tòa. Seed `R__seed_07` sau đó thêm tòa `B` và phân công riêng, lũy đẳng với dòng đã gán sẵn.
2. Admin thu hẹp phạm vi từng người trên trang tài khoản.

**Rollback**: quay về bản code trước. Code cũ không đọc `phan_cong_toa_nha`, nên bảng còn lại cũng vô hại. Không sửa `V25` đã chạy; nếu cần bỏ bảng thì viết `V26` mới.

**Risks**:
- Trên DB demo đang chạy, tài khoản nhân viên do seed tạo sau `V25` (như `0900000011` đến `0900000013`) không được gán sẵn mà theo đúng seed. Đây là chủ ý.
- Nhân viên mới tạo sau khi nâng cấp bắt đầu với không tòa nào, nên Admin cần nhớ gán.

## Consequences

**Positive**:
- Phạm vi theo tòa đổi ở một chỗ (`PhamViTinhToan`), khoảng 40 chỗ kiểm phạm vi và mọi hợp đồng API giữ nguyên, đúng như spec 0006 dự tính.
- Lần đầu các lớp chặn ngoài phạm vi ở `canho`, `cutru`, `phuongtien`, `chiso` được test bằng dữ liệu thật, lấp chỗ trống mà verify của spec 0019 và 0021 đã ghi.
- Gán hay gỡ có hiệu lực ở request kế tiếp, không phải chờ làm mới phiên.

**Negative / tradeoffs**:
- Hợp nhất phạm vi: người vừa BQT vừa BQL có quyền ghi của BQL ở mọi tòa. Muốn tách thì phải đổi `PhamViTruyCap` sang phạm vi theo từng vai trò và sửa mọi chỗ kiểm.
- Mỗi request đã xác thực của nhân viên theo tòa tốn thêm một truy vấn theo khóa chính (đã nhớ trong request).
- `PUT` thay cả danh sách theo kiểu bản sau thắng. Nếu Admin mở trang trước khi BQL tạo tòa mới rồi mới bấm Lưu, tòa mới của BQL bị gỡ. Ca này hiếm, và nhật ký ghi rõ phần đã gỡ.
- Nhân viên mới không thấy gì cho tới khi được gán, thêm một bước cho Admin.
- Nhiều test cũ cần thêm bước gán hoặc sửa số đếm. Seed lớn thêm bốn tài khoản và một tòa.

**Neutral**:
- `PhamViTinhToan.tinh` đổi chữ ký. Spec 0004 (giả định mọi tòa), 0006, 0008, 0011 có mục follow-up nay được xử lý.
- Admin vẫn không vào được `/toa-nha`. Admin lấy danh sách tòa qua `GET /accounts/{ma}/buildings`.

## Follow-up

- [ ] Thu hẹp phạm vi quản lý tài khoản của BQL theo tòa cư trú của cư dân (spec 0008, `TaiKhoanPhamViService`). Cần chốt cách xử lý cư dân chưa có hồ sơ cư trú nào. Ghi vào mục Deferred của scope.
- [ ] Phạm vi riêng theo từng vai trò, nếu thực tế có người vừa giữ vai trò toàn khu vừa giữ vai trò theo tòa.
- [ ] Nếu ca `PUT` dùng danh sách cũ gỡ mất tòa mới tạo xảy ra thật, thêm mã phiên bản cho phân công.
- [ ] `/sync` đánh dấu đã xử lý các follow-up về phân công tòa ở spec 0004, 0006, 0008, 0011, và cập nhật ghi chú "mọi nhân viên phụ trách mọi tòa" trong verify của spec 0019, 0020, 0021.
