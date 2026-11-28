# 0018. Ghi và sửa chỉ số hằng tháng: phân loại bất thường ở server, xác nhận hai bước, sửa trong kỳ hiện tại

**Date**: 2026-11-27
**Status**: In Progress

## Summary

Spec này cho kỹ thuật viên ghi chỉ số điện nước của kỳ hiện tại trên một trang dùng tốt ở điện thoại, và cho kỹ thuật viên hoặc BQL sửa bản ghi của kỳ đó kèm lý do. Server tự so số mới với kỳ trước: số nhỏ hơn thì lưu ở trạng thái chờ xác minh (chưa tính tiêu thụ), tiêu thụ gấp hơn 3 lần mức trung bình thì vẫn ghi nhận nhưng gắn cờ; cả hai trường hợp đều phải xác nhận lại và ghi chú. Bảng `bang_ghi_chi_so` có sẵn được thêm ba cột bằng migration `V22` (file đổi cấu trúc database). Mọi lần ghi và sửa đều có nhật ký kiểm toán.

## Requirements

**User stories**:
- Là kỹ thuật viên, tôi muốn đi từng tầng, chọn đồng hồ chưa ghi trên điện thoại, xem chỉ số kỳ trước rồi nhập số mới, để ghi xong một tòa nhanh mà không nhầm.
- Là kỹ thuật viên, tôi muốn được cảnh báo ngay khi số vừa nhập nhỏ hơn kỳ trước hoặc tăng vọt, để kiểm lại trước khi lưu.
- Là kỹ thuật viên hoặc nhân viên BQL, tôi muốn sửa bản ghi của kỳ hiện tại kèm lý do, để sửa lần gõ nhầm mà vẫn để lại dấu vết.

**Thuật ngữ** (dùng lại `homNay`, `bayGio`, `kyHienTai`, `chiSoGanNhat`, góc nhìn và thứ tự khóa của spec 0017):
- *Chỉ số kỳ trước* (`chiSoKyTruoc`) của một đồng hồ, tính lúc đọc: `chi_so_hien_tai` của bản ghi có `ky_ghi_chi_so` lớn nhất trong các bản ghi `'Đã ghi nhận'`, `chi_so_hien_tai` khác `null`, `ky_ghi_chi_so < kyHienTai`; không có thì `chi_so_ban_dau`. *Kỳ trước* (`kyTruoc`): kỳ của bản ghi đó, `null` khi lấy từ `chi_so_ban_dau`. Khi đồng hồ chưa có bản ghi kỳ hiện tại, giá trị này đúng bằng `chiSoGanNhat` của 0017; hai truy vấn phải dùng chung một mảnh SQL.
- *Mức so sánh* (`mucSoSanh`): `ROUND(AVG(luong_tieu_thu), 2)` (làm tròn nửa lên, như `ROUND` của PostgreSQL với `NUMERIC`) trên tối đa 3 bản ghi `'Đã ghi nhận'` có kỳ lớn nhất của đồng hồ với `ky_ghi_chi_so < kyHienTai`; không có bản ghi nào thì `null`. Server so bằng đúng số đã làm tròn này, API trả đúng số này (số JSON, tối đa 2 chữ số thập phân) và câu lỗi in đúng số này, nên trình duyệt và server luôn cho cùng kết quả. Các tháng bị lỡ không tính là 0.
- *Hệ số tăng bất thường*: hằng số `3` trong code.
- *Phân loại* số đọc `v` so với chỉ số kỳ trước `t` đã chốt cho bản ghi:
  - `v < t`: **giảm**.
  - Ngược lại, gọi `luong = v - t`. `mucSoSanh` khác `null`, lớn hơn 0 và `luong > 3 × mucSoSanh`: **tăng vọt**.
  - Còn lại: **bình thường**.
- *Kết quả lưu theo phân loại*:
  - Bình thường: `'Đã ghi nhận'`, `luong_tieu_thu = v - t`, `tang_bat_thuong = false`.
  - Tăng vọt: `'Đã ghi nhận'`, `luong_tieu_thu = v - t`, `tang_bat_thuong = true`.
  - Giảm: `'Chờ xác minh ngoại lệ'`, `chi_so_hien_tai = v`, `luong_tieu_thu = null`, `tang_bat_thuong = false`.
- *Bất thường*: phân loại giảm hoặc tăng vọt.
- *Số kiểu Việt Nam*: định dạng như AC-11 của 0017 (`1.234,5`, tối đa 2 chữ số thập phân, bỏ số 0 thừa).

**Acceptance criteria**:

*Schema*

- **AC-1**: `V22__ghi_chi_so.sql` sửa `bang_ghi_chi_so` (không sửa `V3`, `V21`): thêm `tang_bat_thuong`, `ma_nguoi_sua`, `sua_luc` cùng FK, index và sáu CHECK theo mục Data model sketch. Mọi dòng seed đang có trong database dev phải qua các CHECK này mà không cần tạo lại database. `SchemaMigrationTest` kiểm cột, ràng buộc và index mới.

*Xem thông tin để ghi (API-UC03-02)*

- **AC-2**: `GET /api/v1/meters/{meterId}/readings/previous`, `@ChoPhep({ KY_THUAT, BAN_QUAN_LY })`. `meterId` đổi NFC, cắt, viết hoa `Locale.ROOT`; sai `^DH[0-9]{8}$`, không tồn tại hoặc nơi lắp ngoài tòa trong phạm vi trả 404 `NOT_FOUND`. Trả 200 `"Lấy thông tin ghi chỉ số thành công"` với `ThongTinGhiChiSoResponse { dongHo, kyHienTai, chiSoKyTruoc, kyTruoc?, mucSoSanh?, banGhiKyHienTai? }`:
  - `dongHo` là `DongHoResponse` của 0017 với đủ trường (góc nhìn nhân viên), kể cả khi đồng hồ đã ngừng.
  - `chiSoKyTruoc`, `kyTruoc`, `mucSoSanh` theo Thuật ngữ.
  - `banGhiKyHienTai` là bản ghi `(maDongHo, kyHienTai)` dạng `BanGhiChiSoResponse` (AC-6), `null` khi chưa có.
  - Không nhận tham số query nào (bỏ `page`, `size`, `sort`, `buildingId`, `period` dán nhầm trong Excel).

*Ghi chỉ số (API-UC03-03, chưa kèm ảnh)*

- **AC-3**: `POST /api/v1/meter-readings`, chỉ `KY_THUAT`, body `{ maDongHo, kyGhiChiSo, chiSoHienTai, ghiChu?, xacNhanBatThuong? }`. Thành công: thêm một dòng với `ma_nv_ky_thuat` của người gọi, `chi_so_ky_truoc = chiSoKyTruoc` tính dưới khóa, `thoi_gian_ghi = bayGio`, các cột còn lại theo *Kết quả lưu theo phân loại*. `ghi_chu_bat_thuong = ghiChu`. Ghi nhật ký, trả 201 `"Ghi nhận chỉ số thành công"` với `BanGhiChiSoResponse` (cả khi kết quả là chờ xác minh).
- **AC-4**: Kiểm 400 `VALIDATION_FAILED` (`message` `"Dữ liệu không hợp lệ"`, một lỗi mỗi trường, theo thứ tự body), dùng lại `DocTruong` của 0017. Body không phải object JSON: 400 không có `errors`. Chuỗi đổi NFC, cắt hai đầu. Trường gửi sai kiểu JSON: `"Giá trị không hợp lệ"`.
  - `maDongHo` bắt buộc: `"Vui lòng chọn đồng hồ"`. Viết hoa `Locale.ROOT`; sai định dạng không phải 400 mà là 404 ở bước tìm.
  - `kyGhiChiSo` bắt buộc, khớp `^[0-9]{4}-(0[1-9]|1[0-2])$`: `"Kỳ ghi không hợp lệ"`.
  - `chiSoHienTai`: thiếu thì `"Vui lòng nhập chỉ số"`; không phải số, ngoài 0 đến 9999999999.99 hoặc quá 2 chữ số thập phân thì `"Chỉ số phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân"` (cùng câu của 0017).
  - `ghiChu`: rỗng thành `null`, tối đa 500 ký tự (code point): `"Tối đa 500 ký tự"`. Bắt buộc khi `xacNhanBatThuong` là `true`: `"Vui lòng ghi chú lý do bất thường"`.
  - `xacNhanBatThuong`: boolean JSON, vắng là `false`.
- **AC-5**: Luật sau khi khóa, theo thứ tự:
  - Đồng hồ đã ngừng: 409 `CHISO_DONG_HO_DA_NGUNG`.
  - `kyGhiChiSo` khác `kyHienTai`: 422 `CHISO_SAI_KY`, câu `"Kỳ ghi đã chuyển sang {MM/yyyy}. Vui lòng tải lại để ghi kỳ mới."` với kỳ hiện tại của server.
  - Đã có bản ghi `(maDongHo, kyHienTai)` ở bất kỳ trạng thái nào: 409 `CHISO_DA_GHI_KY_NAY` (`"Đồng hồ này đã được ghi trong kỳ"`). Vi phạm `uq_bgcs_dongho_ky` (nếu lọt qua khóa) đổi thành cùng mã bằng `common.error.LoiCoSoDuLieu`, ở ngoài transaction.
  - Bất thường mà `xacNhanBatThuong` là `false`: 422 không ghi gì. Giảm: `CHISO_CHI_SO_GIAM`, mục `errors` trên `chiSoHienTai` với câu `"Chỉ số mới nhỏ hơn chỉ số kỳ trước ({chiSoKyTruoc}). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú."`. Tăng vọt: `CHISO_TANG_BAT_THUONG`, mục `errors` trên `chiSoHienTai` với câu `"Lượng tiêu thụ {luong} cao hơn 3 lần mức trung bình ({mucSoSanh}). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú."`. Số in kiểu Việt Nam.
  - `xacNhanBatThuong` là `true` mà phân loại bình thường: bỏ qua cờ, ghi như thường.

*Bản ghi trả về*

- **AC-6**: `BanGhiChiSoResponse { maBanGhi, maDongHo, kyGhiChiSo, chiSoKyTruoc, chiSoHienTai?, luongTieuThu?, trangThaiGhi, tangBatThuong, ghiChu?, lyDoChinhSua?, hoTenNguoiGhi, thoiGianGhi, hoTenNguoiSua?, suaLuc? }`. `trangThaiGhi` là giá trị trong database (`'Đã ghi nhận'`, `'Chờ xác minh ngoại lệ'`, `'Chưa ghi nhận/Đồng hồ lỗi'`). Tên người lấy theo lô, số truy vấn không tăng theo số bản ghi.

*Sửa chỉ số (ngoài 81 API)*

- **AC-7**: `PUT /api/v1/meter-readings/{readingId}`, `@ChoPhep({ KY_THUAT, BAN_QUAN_LY })`, body `{ chiSoHienTai, ghiChu?, lyDo, xacNhanBatThuong? }` (thay toàn bộ: `ghiChu` vắng nghĩa là xóa ghi chú). Kiểm 400 như AC-4 cho ba trường chung; `lyDo` bắt buộc: `"Vui lòng nhập lý do sửa"`, tối đa 500 ký tự: `"Tối đa 500 ký tự"`. `PUT` tìm bản ghi bằng một lần đọc không khóa để biết đồng hồ (mã đồng hồ của bản ghi không bao giờ đổi), rồi khóa và đọc lại. `readingId` đổi NFC, cắt, viết hoa; sai `^BG[0-9]{8}$`, không tồn tại hoặc đồng hồ ngoài phạm vi trả 404. Mọi kỹ thuật viên và mọi BQL sửa được, không cần là người ghi.
- **AC-8**: Luật sau khi khóa (căn, đồng hồ, rồi bản ghi `FOR UPDATE`), theo thứ tự:
  - Đồng hồ đã ngừng: 409 `CHISO_DONG_HO_DA_NGUNG`.
  - Bản ghi `'Chưa ghi nhận/Đồng hồ lỗi'`: 409 `CHISO_BAN_GHI_KHONG_SUA_DUOC` (`"Bản ghi đồng hồ lỗi chưa sửa được ở đây"`).
  - `ky_ghi_chi_so` khác `kyHienTai`: 422 `CHISO_HET_KY_SUA` (`"Chỉ sửa được bản ghi của kỳ hiện tại"`).
  - Không có gì đổi (`chiSoHienTai` bằng giá trị đang lưu theo `compareTo`, `ghiChu` sau chuẩn hóa bằng giá trị đang lưu): 200 cùng `message` thành công, không ghi database, không ghi nhật ký, và `lyDo` bị bỏ (không lưu). `chi_so_hien_tai` đang lưu là `null` (dòng seed cũ) luôn tính là có đổi. Bước này chạy trước phân loại, nên gửi lại đúng bản ghi bất thường đang lưu không cần xác nhận lại.
  - Phân loại lại `chiSoHienTai` so với `chi_so_ky_truoc` **đang lưu** (không tính lại), với `mucSoSanh` tính lúc sửa. Bất thường mà chưa xác nhận: 422 như AC-5.
- **AC-9**: Sửa thành công cập nhật `chi_so_hien_tai`, `luong_tieu_thu`, `trang_thai_ghi`, `tang_bat_thuong` theo phân loại mới (nên chờ xác minh có thể thành đã ghi nhận và ngược lại), `ghi_chu_bat_thuong = ghiChu`, `ly_do_chinh_sua = lyDo`, `ma_nguoi_sua = phamVi.maNguoiDung()`, `sua_luc = bayGio`. Không đổi `ma_nv_ky_thuat`, `thoi_gian_ghi`, `chi_so_ky_truoc`, `ky_ghi_chi_so`. Hai lần sửa đồng thời chạy lần lượt nhờ khóa, lần sau thắng, cả hai có nhật ký. Không giới hạn số lần sửa. Trả 200 `"Cập nhật chỉ số thành công"` với `BanGhiChiSoResponse`.

*Danh sách đồng hồ (sửa nhỏ API-UC03-01 của 0017)*

- **AC-10**: Tham số `tinhTrangKy` của `GET /api/v1/meters` lặp được (như `trangThaiDongHo`); gửi một giá trị vẫn chạy như cũ. Mọi luật khác của AC-3 trong 0017 giữ nguyên.

*Chung*

- **AC-11**: Thứ tự kiểm cho `POST` và `PUT`: người gọi còn dòng nhân viên của vai trò được phép (`POST`: `nhan_vien_ky_thuat`; `PUT`: `nhan_vien_ky_thuat` hoặc `nhan_vien_bql`), không thì 403 `FORBIDDEN`; 400; 404; khóa; các luật của AC-5 hoặc AC-8. `GET previous` chỉ có 404.
- **AC-12**: Mỗi `POST` hoặc `PUT` có thay đổi tạo đúng một dòng nhật ký, đối tượng `BanGhiChiSo:<maBanGhi>` (thêm `DoiTuongTacDong.banGhiChiSo`), request thất bại không ghi:
  - `CHISO_GHI_CHI_SO` (`"Ghi chỉ số"`): `maDongHo`, `kyGhiChiSo`, `chiSoKyTruoc`, `chiSoHienTai`, `luongTieuThu`, `trangThaiGhi`, `tangBatThuong`, `ghiChu`.
  - `CHISO_SUA_CHI_SO` (`"Sửa chỉ số"`): `maDongHo`, `kyGhiChiSo`, `lyDo`, và các trường đổi trong `chiSoHienTai`, `luongTieuThu`, `trangThaiGhi`, `tangBatThuong`, `ghiChu` dạng cũ mới, theo đúng cách `ChiTietSuaDongHo` của 0017 (một trường đổi từ `null` vẫn có cặp cũ mới, phía `null` ẩn khỏi JSON).
  - Trường `null` ẩn khỏi JSON. `ChiTietNhatKyAnToanTest` xanh.
- **AC-13**: `R__seed_06_chi_so.sql` (vẫn chạy lại không nhân đôi): bản ghi chờ xác minh của `SEED-DH-002` có `chi_so_hien_tai` nhỏ hơn `chi_so_ky_truoc` và ghi chú về chỉ số giảm (chỉ áp dụng cho database mới, dòng cũ giữ nguyên); `SEED-DH-004` có tối đa 3 bản ghi `'Đã ghi nhận'` của ba tháng liền trước tháng lúc seed (chỉ các tháng không sớm hơn tháng của `ngay_lap_dat`), chỉ số nối tiếp từ `chi_so_ban_dau`, chèn chỉ khi đồng hồ chưa có bản ghi nào, và không có bản ghi kỳ hiện tại (để thử cảnh báo tăng vọt). Câu `INSERT` của bản ghi chờ phải đổi để `chi_so_hien_tai` có giá trị thật (hiện là `chi_so_ban_dau + NULL`). `mvnw verify` sinh lại `docs/api/openapi.json`; `PhanQuyenCoverageTest` xanh.

*Giao diện*

- **AC-14**: Trang `/chi-so/ghi` cho `KY_THUAT` (mục mới `"Ghi chỉ số"` trong `muc-chuc-nang.ts`, `sanSang: true`). Tòa bắt buộc: chọn từ `GET /buildings`, URL chưa có `maToaNha` thì lấy tòa đầu tiên của danh sách; không có tòa nào thì hiện trạng thái rỗng. Lọc loại điện nước, tìm theo `q`; hai tab `"Chưa ghi"` (`tinhTrangKy=Chưa ghi`) và `"Đã ghi"` (`tinhTrangKy=Đã ghi&tinhTrangKy=Chờ xác minh&tinhTrangKy=Không ghi được`), sắp theo `noiLap` mặc định. Bộ lọc và tab lưu trên URL. Mỗi lần tải 20 thẻ, có nút `"Tải thêm"` (trang kế). Mỗi thẻ hiện mã căn hoặc tên khu vực, loại, vị trí, chỉ số gần nhất, và ở tab đã ghi thêm nhãn tình trạng; bấm để mở trang ghi. Tab chưa ghi rỗng thì hiện `"Đã ghi hết đồng hồ theo bộ lọc này"`. Có trạng thái đang tải, lỗi kèm Thử lại. Dùng được ở màn hình rộng 360 px không cuộn ngang. Không lọc theo tầng: sắp theo mã căn đã đi đúng thứ tự tầng, khu vực chung ở cuối.
- **AC-15**: Trang `/chi-so/[maDongHo]` (thuộc mục `/chi-so`, nên `BAN_QUAN_LY` và `KY_THUAT` vào được) đọc `GET previous` và hiện loại, vị trí, nơi lắp, seri, kỳ hiện tại dạng `MM/yyyy`, chỉ số kỳ trước kèm kỳ trước (hoặc `"Chỉ số ban đầu"`). Khi đã có bản ghi kỳ hiện tại, chỉ số kỳ trước hiển thị là `banGhiKyHienTai.chiSoKyTruoc`. Trang không hiện `dongHo.chiSoGanNhat`, để khỏi có hai con số trông lệch nhau. Chưa có bản ghi và người xem có `KY_THUAT`: form ghi. Có bản ghi `'Đã ghi nhận'` hoặc `'Chờ xác minh ngoại lệ'`: hiện bản ghi và nút Sửa (form sửa có ô lý do). Đồng hồ đã ngừng, bản ghi đồng hồ lỗi, hoặc BQL xem đồng hồ chưa ghi: chỉ xem, có câu giải thích. 404 thì hiện `"Không tìm thấy đồng hồ"`.
- **AC-16**: Ô chỉ số dùng `inputmode="decimal"`, cắt khoảng trắng hai đầu, chỉ nhận chữ số với tối đa một dấu `,` hoặc `.` làm dấu thập phân và tối đa 2 chữ số sau dấu (khớp `^[0-9]+([.,][0-9]{1,2})?$`), gửi đi là số JSON. Không khớp hoặc vượt 9999999999,99 thì báo ngay ở ô `"Chỉ nhập số, tối đa 2 chữ số thập phân"` và không gửi (nên `1.234` bị từ chối, không hiểu là một nghìn hai trăm ba mươi tư). Khi số nhập làm phân loại (tính ở trình duyệt từ `chiSoKyTruoc`, `mucSoSanh` hoặc `banGhiKyHienTai.chiSoKyTruoc`) là bất thường, form hiện cảnh báo ngay dưới ô, bắt buộc ô ghi chú và một ô đánh dấu `"Tôi đã kiểm tra lại số này"` trước khi lưu; ô đánh dấu là `xacNhanBatThuong`. Server trả 422 bất thường thì form gọi lại `GET previous`, tính lại cảnh báo từ số mới nhận và hiện câu lỗi của server dưới ô.
- **AC-17**: Lưu thành công thì hiện kết quả lấy từ `BanGhiChiSoResponse` vừa nhận: lượng tiêu thụ (hoặc `"Chờ xác minh, chưa tính tiêu thụ"`, hoặc nhãn tăng bất thường), nút `"Đồng hồ tiếp theo"` và nút Sửa (mở form sửa trên chính trang này, sau khi tải lại `GET previous`). Người dùng có `KY_THUAT` thấy thêm nút `"Bỏ qua"` khi đồng hồ chưa ghi (đi tiếp mà không lưu). Cả hai nút chọn đồng hồ kế như sau:
  - Bộ lọc: tòa, loại, `q` trên query của URL trang ghi (trang danh sách truyền sang). Vào thẳng trang không có query thì dùng `dongHo.maToaNha`, không lọc loại, không `q`.
  - Gọi `GET /meters?tinhTrangKy=Chưa ghi&size=100&sort=noiLap,asc` với bộ lọc đó. Lấy dòng đứng ngay sau đồng hồ đang mở theo thứ tự `noiLap` của 0017 (so `(maCanHo IS NULL, COALESCE(maCanHo, maKhuVuc), loaiDongHo, maDongHo)`). Không có dòng nào sau thì lấy dòng đầu tiên khác đồng hồ đang mở. Danh sách không còn dòng nào khác thì quay về `/chi-so/ghi` với câu đã ghi hết.
  - Mở đồng hồ được chọn và giữ nguyên query bộ lọc. Lỗi mạng giữ nguyên số đã nhập và cho Thử lại. `CHISO_SAI_KY` thì báo và tải lại thông tin. `CHISO_DA_GHI_KY_NAY` thì tải lại để hiện bản ghi đã có.
- **AC-18**: Bảng `/chi-so` thêm cột thao tác: dòng đồng hồ đang hoạt động có link `"Ghi"` (chỉ `KY_THUAT`, khi `'Chưa ghi'`) hoặc `"Xem, sửa"` (`KY_THUAT` và `BAN_QUAN_LY`, khi `'Đã ghi'` hoặc `'Chờ xác minh'`) tới `/chi-so/[maDongHo]`. Mọi mã `CHISO_...` mới có câu trong `error-messages.ts`; lỗi theo trường gắn đúng ô.
- **AC-19**: Mọi phần giao diện mới đạt WCAG AA: dùng được bằng bàn phím, focus nhìn thấy, ô nhập có nhãn, lỗi và cảnh báo gắn với ô (`aria-describedby`), vùng kết quả sau khi lưu được đọc bởi trình đọc màn hình (`role="status"`).

## Decision

**Chosen option**: Option 1: server phân loại số đọc, bất thường cần xác nhận hai bước, sửa tại chỗ chỉ trong kỳ hiện tại, lịch sử sửa nằm ở nhật ký kiểm toán.

Đặc tả Excel bị chỉnh có chủ ý: `API-UC03-02` bỏ các tham số phân trang và lọc dán nhầm, mở thêm cho BQL; `API-UC03-03` dùng `kyGhiChiSo` dạng `YYYY-MM` thay `MM/YYYY`, chưa nhận `anhMinhChungUrl` (tính năng 24); chỉ số giảm không trả 400 mà thành bản ghi chờ xác minh sau khi kỹ thuật viên xác nhận.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

`bang_ghi_chi_so` sau `V22` (`*` là mới):

| Cột | Kiểu | Null | Ràng buộc, ý nghĩa |
|---|---|---|---|
| `ma_ban_ghi` | VARCHAR(30) | không | PK, `BG` cộng 8 chữ số |
| `ma_dong_ho` | VARCHAR(30) | không | FK `dong_ho_tieu_thu`; index qua `uq_bgcs_dongho_ky` |
| `ma_nv_ky_thuat` | VARCHAR(30) | không | FK `nhan_vien_ky_thuat`, có index; người ghi, không đổi khi sửa |
| `ma_nvbql_xac_minh` | VARCHAR(30) | có | để dành cho tính năng 22 |
| `ky_ghi_chi_so` | VARCHAR(7) | không | `YYYY-MM`; `uq_bgcs_dongho_ky` UNIQUE `(ma_dong_ho, ky_ghi_chi_so)` |
| `chi_so_ky_truoc` | NUMERIC(12,2) | không | ảnh chụp chỉ số kỳ trước lúc ghi; giữ nguyên khi sửa |
| `chi_so_hien_tai` | NUMERIC(12,2) | có | số đọc; luôn có với bản ghi do tính năng này tạo |
| `luong_tieu_thu` | NUMERIC(12,2) | có | `chi_so_hien_tai - chi_so_ky_truoc` khi đã ghi nhận |
| `ghi_chu_bat_thuong` | TEXT | có | ghi chú, tối đa 500 ký tự ở service |
| `ly_do_chinh_sua` | TEXT | có | lý do lần sửa gần nhất, tối đa 500 ký tự ở service |
| `thoi_gian_ghi` | TIMESTAMPTZ | không | lúc tạo, ứng dụng ghi từ `Clock` |
| `trang_thai_ghi` | VARCHAR(40) | không | ba giá trị có sẵn |
| `tang_bat_thuong` * | BOOLEAN | không | `DEFAULT false` |
| `ma_nguoi_sua` * | VARCHAR(30) | có | FK `fk_bgcs_nguoi_sua` tới `nguoi_dung_he_thong (ma_nguoi_dung)`, index `idx_bang_ghi_chi_so_ma_nguoi_sua` |
| `sua_luc` * | TIMESTAMPTZ | có | |

CHECK mới:
- `chk_bgcs_da_ghi_nhan`: `trang_thai_ghi <> 'Đã ghi nhận' OR (chi_so_hien_tai IS NOT NULL AND luong_tieu_thu = chi_so_hien_tai - chi_so_ky_truoc)`.
- `chk_bgcs_cho_xac_minh`: `trang_thai_ghi <> 'Chờ xác minh ngoại lệ' OR luong_tieu_thu IS NULL`.
- `chk_bgcs_dong_ho_loi`: `trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi' OR (chi_so_hien_tai IS NULL AND luong_tieu_thu IS NULL)`.
- `chk_bgcs_tang_bat_thuong`: `NOT tang_bat_thuong OR trang_thai_ghi = 'Đã ghi nhận'`.
- `chk_bgcs_ghi_chu`: `(trang_thai_ghi <> 'Chờ xác minh ngoại lệ' AND NOT tang_bat_thuong) OR ghi_chu_bat_thuong IS NOT NULL`.
- `chk_bgcs_sua`: `(ma_nguoi_sua IS NULL) = (sua_luc IS NULL)`.

Ba dòng seed hiện có đều qua: dòng đã ghi nhận có `luong = hien_tai - ky_truoc`, dòng chờ có `luong` null và ghi chú, dòng đồng hồ lỗi có hai cột số null. Bảng ở môi trường không seed vẫn rỗng. Quan hệ: `dong_ho_tieu_thu` 1:N (mỗi kỳ tối đa một), `nhan_vien_ky_thuat` 1:N (người ghi), `nguoi_dung_he_thong` 1:N (người sửa cuối). Lịch sử sửa chỉ ở nhật ký kiểm toán.

### State transitions

```
(chưa có bản ghi)  ── ghi, bình thường hoặc tăng vọt ──► Đã ghi nhận
(chưa có bản ghi)  ── ghi, giảm (đã xác nhận) ────────► Chờ xác minh ngoại lệ
Đã ghi nhận        ◄── sửa (phân loại lại) ──►         Chờ xác minh ngoại lệ
Chưa ghi nhận/Đồng hồ lỗi: do tính năng 22 tạo, không sửa ở đây
Mọi trạng thái: khóa sửa khi sang kỳ sau hoặc khi đồng hồ ngừng
```

### Kiến trúc phân hệ

- Thêm vào `chiso`: `controller/BanGhiChiSoController` (`POST`, `PUT /meter-readings`) và một handler `GET /meters/{meterId}/readings/previous` (trong `DongHoController` hoặc controller riêng, mỗi lớp dưới 200 dòng); `dto` (`ThongTinGhiChiSoResponse`, `BanGhiChiSoResponse`, `GhiChiSoRequest`, `SuaChiSoRequest`); `repository` (`BanGhiChiSoQuery`, `BanGhiChiSoGhi`, bằng `JdbcClient`); `service` (`ThongTinGhiChiSoService`, `GhiChiSoService`, `SuaChiSoService`, `NhapLieuChiSo`, `PhanLoaiChiSo`, `ChiTietGhiChiSo`, `ChiTietSuaChiSo`, thêm mã vào `ChiSoErrorCodes`).
- `PhanLoaiChiSo` là hàm thuần (không đọc database), nhận `v`, `t`, `mucSoSanh`, trả phân loại và các giá trị cần lưu; ghi và sửa dùng chung, có unit test riêng.
- Dùng lại `KhoaDongHo.khoa` của 0017 cho thứ tự khóa; `PUT` khóa thêm dòng bản ghi sau đồng hồ. Mảnh SQL "bản ghi đã ghi nhận gần nhất" tách ra dùng chung giữa `DongHoDong` và `BanGhiChiSoQuery`.
- Body ghi đọc qua `JsonNode` như spec 0016 và 0017; record request chỉ để sinh OpenAPI.
- Gọi một chiều sang `auth`, thêm hai hàm công khai: `CuTruDinhDanhService.maNvKyThuatCua(maNguoiDung)` trả `Optional<String>` và `hoTenNvKyThuatTheoMa(Collection)` trả map mã sang họ tên (cùng kiểu `maNvbqlCua`, `hoTenNvbqlTheoMa`). Tên người sửa lấy qua `NguoiDungTraCuuService.hoTenTheoMa` có sẵn.
- `nhatky`: thêm `LoaiThaoTac.CHISO_GHI_CHI_SO`, `CHISO_SUA_CHI_SO` và `DoiTuongTacDong.banGhiChiSo`.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/meters/{meterId}/readings/previous` | GET | path | `ThongTinGhiChiSoResponse` | KT, BQL | 404 |
| `/api/v1/meter-readings` | POST | body AC-3 | 201 `BanGhiChiSoResponse` | KT | 400, 403, 404, 409 `CHISO_DONG_HO_DA_NGUNG`, `CHISO_DA_GHI_KY_NAY`, 422 `CHISO_SAI_KY`, `CHISO_CHI_SO_GIAM`, `CHISO_TANG_BAT_THUONG` |
| `/api/v1/meter-readings/{readingId}` | PUT | body AC-7 | `BanGhiChiSoResponse` | KT, BQL | 400, 403, 404, 409 `CHISO_DONG_HO_DA_NGUNG`, `CHISO_BAN_GHI_KHONG_SUA_DUOC`, 422 `CHISO_HET_KY_SUA`, `CHISO_CHI_SO_GIAM`, `CHISO_TANG_BAT_THUONG` |
| `/api/v1/meters` | GET | `tinhTrangKy` lặp được | như 0017 | như 0017 | như 0017 |

### Value sourcing

| Action | Value | Source |
|---|---|---|
| mọi luồng | `homNay`, `bayGio`, `kyHienTai` | bean `Clock` (0017) |
| ghi | `maBanGhi` | `seq_bang_ghi_chi_so` qua `INSERT ... RETURNING` |
| ghi | `ma_nv_ky_thuat` | `CuTruDinhDanhService.maNvKyThuatCua(phamVi.maNguoiDung())`; rỗng thì 403 |
| sửa | quyền nhân viên | `maNvKyThuatCua` hoặc `maNvbqlCua` của người gọi, có một là đủ |
| sửa | `ma_nguoi_sua` | `phamVi.maNguoiDung()` |
| ghi | `chi_so_ky_truoc` | `chiSoKyTruoc` đọc dưới khóa dòng đồng hồ |
| sửa | chỉ số kỳ trước để phân loại | cột `chi_so_ky_truoc` đang lưu |
| ghi, sửa, đọc | `mucSoSanh` | `AVG(luong_tieu_thu)` của tối đa 3 bản ghi `'Đã ghi nhận'` kỳ lớn nhất với `ky_ghi_chi_so < kyHienTai` |
| ghi, sửa | hệ số 3 | hằng số trong `PhanLoaiChiSo` |
| ghi, sửa | `trang_thai_ghi`, `luong_tieu_thu`, `tang_bat_thuong` | `PhanLoaiChiSo` |
| đọc | `kyTruoc` | kỳ của bản ghi cho `chiSoKyTruoc`; `null` khi lấy `chi_so_ban_dau` |
| đọc | `dongHo` | đường đọc một đồng hồ của 0017 (`DongHoQuery.cua` cộng `HienThiDongHo`) |
| đọc | `banGhiKyHienTai` | dòng `(ma_dong_ho, kyHienTai)` |
| đọc | `hoTenNguoiGhi` | `hoTenNvKyThuatTheoMa` theo `ma_nv_ky_thuat` |
| đọc | `hoTenNguoiSua` | `NguoiDungTraCuuService.hoTenTheoMa` theo `ma_nguoi_sua` |
| 422 `CHISO_SAI_KY` | kỳ trong câu | `kyHienTai` của server, in `MM/yyyy` |
| UI danh sách | đồng hồ, chỉ số gần nhất | `GET /meters` với `maToaNha`, `loaiDongHo`, `q`, `tinhTrangKy` (`chiSoGanNhat` có sẵn) |
| UI trang ghi | cảnh báo trước khi gửi | `PhanLoai` bản TypeScript trong `frontend/src/lib/chi-so.ts` với `chiSoKyTruoc` (ghi) hoặc `banGhiKyHienTai.chiSoKyTruoc` (sửa) và `mucSoSanh`, cùng hệ số 3 |
| UI `"Đồng hồ tiếp theo"`, `"Bỏ qua"` | đồng hồ kế | `GET /meters?tinhTrangKy=Chưa ghi&size=100` với tòa, loại, `q` trên query của URL (vắng thì `dongHo.maToaNha`), dòng ngay sau đồng hồ đang mở theo thứ tự `noiLap` (AC-17) |
| UI danh sách | tòa mặc định | tòa đầu tiên của `GET /buildings` khi URL chưa có `maToaNha` |
| UI sau 422 bất thường | số để tính lại cảnh báo | gọi lại `GET previous` |
| UI hiển thị kỳ | `MM/yyyy` | `kyHienTai` từ `GET previous`, không tính từ giờ trình duyệt |

### Key invariants

- Mỗi đồng hồ tối đa một bản ghi mỗi kỳ (UNIQUE có sẵn cộng kiểm dưới khóa).
- Chỉ ghi và sửa được kỳ hiện tại của server; kỳ cũ khóa cứng. Không có endpoint xóa bản ghi.
- `'Đã ghi nhận'` luôn có `luong_tieu_thu = chi_so_hien_tai - chi_so_ky_truoc` và không âm; chờ xác minh không bao giờ có lượng tiêu thụ (CHECK).
- Bản ghi bất thường luôn có ghi chú (CHECK) và chỉ được tạo khi người gửi đã xác nhận.
- `chi_so_ky_truoc` là ảnh chụp lúc ghi. Bản ghi chờ xác minh không bao giờ làm chỉ số kỳ trước của kỳ sau (khớp `chiSoGanNhat` của 0017).
- Thứ tự khóa mọi transaction ghi: dòng `can_ho` (nếu có), dòng đồng hồ, rồi dòng bản ghi. Ngừng, thay đồng hồ (0017) và ghi chỉ số vì vậy chạy lần lượt: ghi sau khi ngừng bị 409; ngừng sau khi ghi thì luật ngày ngừng và `chiSoCuoi >= chiSoGanNhat` của 0017 đã tính cả bản ghi mới.
- Đổi lỗi ràng buộc database thành `ApiException` chỉ qua `LoiCoSoDuLieu`.

### Security model

- Ghi: chỉ kỹ thuật viên còn dòng `nhan_vien_ky_thuat`. Sửa: mọi kỹ thuật viên và mọi BQL còn dòng nhân viên tương ứng, không giới hạn theo người ghi. Xem thông tin ghi: kỹ thuật và BQL.
- Phạm vi theo tòa của `PhamViTruyCapService`; đồng hồ hoặc bản ghi ngoài phạm vi luôn 404.
- Kế toán, BQT, cư dân, bảo vệ không gọi được ba endpoint mới (kế toán chờ tính năng 23, cư dân chờ mục "Cư dân xem lịch sử tiêu thụ").
- Mọi lần ghi và sửa có nhật ký kiểm toán; số liệu dùng để tính phí nên dấu vết là bắt buộc. Không có dữ liệu cá nhân mới.

### Configuration required

Không có biến môi trường mới. Hệ số 3 và số kỳ 3 của mức so sánh là hằng số trong code.

### Critical test scenarios

- Happy path: kỹ thuật ghi `SEED-DH-004` với số bình thường, nhận 201 `'Đã ghi nhận'` và lượng tiêu thụ đúng; `GET /meters` hiện `'Đã ghi'`; BQL sửa kèm lý do, nhật ký có cũ mới, verifies **AC-2**, **AC-3**, **AC-6**, **AC-7**, **AC-9**, **AC-12**
- Bất thường: số nhỏ hơn kỳ trước không cờ trả 422 `CHISO_CHI_SO_GIAM` và không có dòng; có cờ mà thiếu ghi chú 400; có cờ và ghi chú thì 201 chờ xác minh với `luong` null; tiêu thụ gấp hơn 3 lần trung bình 3 kỳ thì cần xác nhận rồi lưu `tang_bat_thuong = true`; đồng hồ không có lịch sử hoặc trung bình bằng 0 không bao giờ tăng vọt; sửa bản ghi chờ thành số lớn hơn kỳ trước thì thành đã ghi nhận, verifies **AC-5**, **AC-8**, **AC-9**
- Đồng thời và kỳ: hai luồng cùng ghi một đồng hồ cho đúng một 201 và một 409 `CHISO_DA_GHI_KY_NAY`; ghi song song với ngừng đồng hồ không để lại bản ghi sau ngày ngừng; `Clock` đặt `2026-11-30T17:30Z` (kỳ `2026-12`) mà body gửi `2026-11` thì 422 `CHISO_SAI_KY`; sửa bản ghi kỳ trước 422 `CHISO_HET_KY_SUA`, verifies **AC-5**, **AC-8**, **AC-11**
- Kỳ trước: bản ghi chờ xác minh tháng trước bị bỏ qua, `chiSoKyTruoc` lấy bản ghi đã ghi nhận cũ hơn hoặc `chi_so_ban_dau`; đồng hồ thay thế mới lấy `chi_so_ban_dau` của nó, verifies **AC-2**, **AC-3**
- Auth: BQL gọi `POST` 403; kế toán gọi cả ba 403; kỹ thuật mất dòng `nhan_vien_ky_thuat` gọi `POST` 403; mã đồng hồ sai định dạng 404, verifies **AC-2**, **AC-3**, **AC-7**, **AC-11**
- Schema: `SchemaMigrationTest` chèn dòng vi phạm từng CHECK đều bị từ chối, verifies **AC-1**
- UI (Vitest): tab và bộ lọc trên URL; nhập `1234,5` gửi `1234.5`, nhập `1.234` bị từ chối ở ô; tab đã ghi có đồng hồ không ghi được; `"Bỏ qua"` mở đồng hồ đứng sau, không quay lại cái vừa bỏ; số nhỏ hơn kỳ trước hiện cảnh báo, ô ghi chú bắt buộc và ô xác nhận; BQL không thấy form ghi; lỗi mạng giữ số đã nhập; `"Đồng hồ tiếp theo"` mở đúng đồng hồ, verifies **AC-14**, **AC-15**, **AC-16**, **AC-17**, **AC-18**

## Build plan

Theo Tracer Bullet, hai mốc backend rồi hai mốc frontend; mốc đầu chạy thật một đường ghi từ database tới API:

1. **Backend đường mỏng**: `V22` và `SchemaMigrationTest`, hai hàm mới ở `auth`, `PhanLoaiChiSo` kèm unit test, `GET previous`, `POST /meter-readings` với khóa, đủ luật của AC-5, nhật ký `CHISO_GHI_CHI_SO`, `tinhTrangKy` lặp được. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-6**, **AC-10**, **AC-11**, **AC-12**
2. **Backend sửa và seed**: `PUT /meter-readings/{readingId}`, nhật ký `CHISO_SUA_CHI_SO`, test song song, cập nhật `R__seed_06_chi_so.sql`, `mvnw verify` sinh lại OpenAPI. Satisfies **AC-7**, **AC-8**, **AC-9**, **AC-11**, **AC-12**, **AC-13**
3. **Frontend đường ghi**: `pnpm gen:api`, hàm API và `PhanLoai` trong `frontend/src/lib/chi-so.ts`, mục `"Ghi chỉ số"` trong ma trận, trang `/chi-so/ghi`, trang `/chi-so/[maDongHo]` với form ghi, cảnh báo, kết quả và `"Đồng hồ tiếp theo"`. Satisfies **AC-14**, **AC-15**, **AC-16**, **AC-17**, **AC-19**
4. **Frontend sửa và hoàn tất**: form sửa có lý do, cột thao tác trên `/chi-so`, câu lỗi mới trong `error-messages.ts`, kiểm WCAG AA, `pnpm typecheck`, `lint`, `test`, `build`. Satisfies **AC-15**, **AC-18**, **AC-19**

## Consequences

**Positive**:
- Kỹ thuật viên không bao giờ bị kẹt ngoài hiện trường: số lạ vẫn lưu được sau khi xác nhận, và sửa được lần gõ nhầm trong kỳ.
- Bản ghi đã ghi nhận luôn có lượng tiêu thụ đúng và không âm ở mức database, nên tính năng 23 chỉ cần đọc `luong_tieu_thu`.
- Luật phân loại ở một hàm thuần, server và trình duyệt cùng hệ số, test dễ.

**Negative / tradeoffs**:
- Tới khi có tính năng 22, bản ghi chờ xác minh không ai duyệt được (chỉ sửa được trong kỳ); sang kỳ sau nó nằm yên ở trạng thái chờ.
- Kỳ trước còn chờ xác minh thì kỳ này lấy chỉ số đã ghi nhận cũ hơn, nên tiêu thụ kỳ này có thể gộp cả tháng trước; tính năng 22 phải tính lại khi duyệt (Follow-up).
- Tháng bị lỡ không ghi bù được; lượng tiêu thụ của kỳ ghi kế tiếp gộp các tháng bị lỡ. Lượng gộp đó dễ vượt 3 lần mức so sánh nên hay bị cảnh báo tăng vọt; kỹ thuật viên xác nhận kèm ghi chú là xong.
- Mỗi lần ghi vẫn khóa dòng `can_ho` dù không đổi căn (để dùng lại nguyên `KhoaDongHo` và hợp đồng của 0017); tranh chấp khóa ở quy mô vài nghìn căn là không đáng kể.
- `"Đồng hồ tiếp theo"` chỉ xét 100 đồng hồ chưa ghi đầu tiên theo bộ lọc; tòa có nhiều hơn thì khi gần hết danh sách sẽ quay lại đầu.
- Người lưu sau thắng khi hai người sửa cùng lúc; chỉ nhật ký cho thấy lần sửa bị đè.
- Không có hàng đợi offline; mất mạng phải bấm Thử lại.
- Cảnh báo ở trình duyệt và ở server phải giữ cùng công thức; lệch thì server vẫn là nơi quyết định (422).

**Neutral**:
- Lệch schema gốc trong `sql/`: thêm ba cột và sáu CHECK.
- Dòng seed chờ xác minh ở database dev cũ vẫn có `chi_so_hien_tai` null cho tới khi tạo lại database.
- Nhánh `feat/chiso`, commit `feat(chiso): ...`. `GET /meters` đổi nhẹ (`tinhTrangKy` lặp được), tương thích ngược.

## Follow-up

- [ ] Tính năng 22: khi duyệt bản ghi chờ xác minh của kỳ K, tính lại `chi_so_ky_truoc` và `luong_tieu_thu` (và `tang_bat_thuong`) của bản ghi đã ghi nhận đầu tiên sau K của cùng đồng hồ; quyết định số phận bản ghi chờ đã sang kỳ khác; bản ghi chờ do tính năng này tạo luôn có `chi_so_hien_tai`.
- [ ] Tính năng 22: cho phép sửa hoặc chuyển bản ghi `'Chưa ghi nhận/Đồng hồ lỗi'`; nếu báo lỗi tạo bản ghi kỳ hiện tại thì `POST /meter-readings` sẽ trả 409 `CHISO_DA_GHI_KY_NAY` cho đồng hồ đó.
- [ ] Tính năng 23: chỉ cộng bản ghi `'Đã ghi nhận'`; quyết định khóa sửa bản ghi đã dùng tính phí (hiện khóa theo kỳ là đủ vì kỳ cũ không sửa được); cân nhắc báo `tang_bat_thuong` cho kế toán.
- [ ] Tính năng 24: thêm ảnh minh chứng vào `POST` và `PUT`; Excel muốn ảnh bắt buộc khi chỉ số giảm.
- [ ] Spec 0017 AC-3: `tinhTrangKy` nay lặp được (AC-10 ở đây), để `/sync` đánh dấu.
