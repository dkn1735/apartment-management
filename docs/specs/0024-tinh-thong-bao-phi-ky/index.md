# 0024. Tính thông báo phí kỳ: bản nháp lưu đủ dòng, chờ xác minh thì bỏ căn, bậc tính trên tổng lượng của căn, xe theo lịch sử trạng thái, khóa chỉ số từ bản nháp

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Spec này cho kế toán bấm một nút để lập thông báo phí của một kỳ đã kết thúc cho mọi căn trong khu (trừ căn `'Trống'`). Mỗi thông báo là một bản nháp lưu đủ từng dòng: phí quản lý theo diện tích, phí gửi xe theo loại xe, và điện, nước tính lũy tiến mỗi bậc một dòng. Căn còn số chờ BQL xác minh thì bị bỏ qua và được chỉ rõ. Căn thiếu số của kỳ cũ (kỹ thuật chỉ ghi được kỳ hiện tại nên không ghi bù được) thì tính phần hợp lệ kèm ghi chú, phần thiếu sẽ dồn sang kỳ sau. Chạy lại cùng kỳ thì tính lại mọi bản nháp mà không tạo trùng. Mỗi đoạn tiêu thụ đã tính được ghi vào bảng nối `doan_tinh_phi`, nên BQL không duyệt hay ngừng đồng hồ làm lệch số đã lập phí được nữa. Phí xe đọc từ bảng lịch sử trạng thái thẻ xe mới, nên kỳ đã qua vẫn tính đúng.

## Requirements

**User stories**:
- Là kế toán, tôi muốn chạy tính phí cho một kỳ đã kết thúc và nhận bản nháp của mọi căn, để không phải cộng tay phí quản lý, gửi xe, điện và nước.
- Là kế toán, tôi muốn biết trước và sau khi chạy căn nào bị bỏ qua và vì sao, khoản nào còn thiếu giá, để nhờ BQL xử lý rồi chạy lại.
- Là kế toán, tôi muốn chạy lại cùng kỳ sau khi BQL xác minh xong mà không tạo thông báo trùng, và bản nháp cũ được cập nhật theo số mới.
- Là kế toán, tôi muốn xem từng dòng của một bản nháp (số lượng, đơn giá, thành tiền, ghi chú), để kiểm tra trước khi phát hành.
- Là kế toán, tôi muốn số chỉ số đã dùng để lập phí không bị đổi về sau, để thông báo luôn khớp với tổng hợp chỉ số.

**Thuật ngữ** (dùng lại `homNay`, `bayGio`, `kyHienTai` của 0017 và 0023; `DongTongHop`, `DoanTieuThu`, tình trạng dòng và đoạn, `coTheTinhLai` của 0020; `KhoanBieuPhi`, `BangGiaThang`, `PhienBanApDung`, `BacGia` của 0023):
- *Kỳ K*: chuỗi `YYYY-MM`. `dauKy` là ngày 1, `cuoiKy` là ngày cuối của tháng K. In ra giao diện và câu lỗi dạng `MM/yyyy`.
- *Kỳ đã kết thúc*: `K < kyHienTai`.
- *Phạm vi tòa*: `PhamViTruyCap.maToaNha` của người gọi (kế toán có mọi tòa, spec 0006 AC-6).
- *Căn cần lập phí của K*: mọi `can_ho` thuộc phạm vi tòa có `trang_thai_su_dung` khác `'Trống'`, đọc lúc chạy.
- *Dòng chỉ số của căn*: các `DongTongHop` của căn trong `TongHopKyService.theoKy(K, phạm vi tòa)` (tối đa một dòng `'Điện'`, một dòng `'Nước'`).
- *Lý do bỏ qua* (`lyDo`), xét theo đúng thứ tự này, lấy lý do đầu tiên khớp:
  1. `DA_PHAT_HANH`: căn đã có thông báo kỳ K với `trang_thai_phat_hanh` khác `'Bản nháp'`.
  2. `CHO_XAC_MINH`: có dòng chỉ số với `tinhTrang = 'Chờ xác minh'`.
  3. `CO_THE_TINH_LAI`: có dòng chỉ số với `coTheTinhLai = true`.
- *Căn được tính*: căn cần lập phí không có lý do bỏ qua.
- *Trạng thái thẻ xe vào ngày d*: cột `trang_thai` (bảng `lich_su_trang_thai_phuong_tien`, cùng miền giá trị với `phuong_tien.trang_thai_dang_ky`) của dòng lịch sử của xe có `tu_ngay <= d`, lớn nhất theo `(tu_ngay, ghi_luc, ma_lich_su)`; không có dòng nào thì xe chưa tồn tại vào ngày đó.
- *Xe tính phí của K*: xe có ít nhất một ngày d trong `[dauKy, cuoiKy]` mà trạng thái vào ngày d là `'Đang hoạt động'`. Tương đương: trạng thái vào `dauKy` là `'Đang hoạt động'`, hoặc có một dòng lịch sử `'Đang hoạt động'` với `tu_ngay` trong kỳ và là dòng cuối của ngày đó.
- *Khoản cần giá*: `PHI_QUAN_LY` khi có ít nhất một căn được tính; `DIEN` (hoặc `NUOC`) khi có căn được tính có dòng chỉ số loại đó; `GUI_XE_*` khi có căn được tính có xe tính phí loại đó.
- *Làm tròn tiền*: `BigDecimal.setScale(0, RoundingMode.HALF_UP)` (nửa lên, tới đồng), áp cho từng dòng.

**Acceptance criteria**:

*Chạy tính phí (API-UC04-03)*

- **AC-1**: `POST /api/v1/billing-notices/calculate`, `@ChoPhep(KE_TOAN)`, body `{ kyTinhPhi, hanThanhToan }`. Thứ tự kiểm cố định, như `BanHanhBieuPhiService` của 0023: 403 (không có dòng `ke_toan`), rồi 400, rồi 422 kỳ, rồi (sau khi giữ khóa) 422 thiếu giá của AC-4. Kiểm 400 `VALIDATION_FAILED` gộp một lần:
  - `kyTinhPhi` vắng hoặc rỗng sau khi cắt: `"Vui lòng chọn kỳ tính phí"`; không khớp `^[0-9]{4}-(0[1-9]|1[0-2])$`: `"Kỳ tính phí không hợp lệ"`.
  - `hanThanhToan` vắng: `"Vui lòng chọn hạn thanh toán"`; không phải ngày ISO: `"Hạn thanh toán không hợp lệ"`; `<= homNay`: `"Hạn thanh toán phải sau hôm nay"`; sau `homNay + 90 ngày`: `"Hạn thanh toán không quá 90 ngày kể từ hôm nay"`.
  - Body hợp lệ nhưng `K >= kyHienTai`: 422 `THONGBAOPHI_KY_CHUA_KET_THUC`, câu `"Chỉ tính phí cho kỳ đã kết thúc (trước {MM/yyyy của kyHienTai})"`.
  - Người gọi không có dòng `ke_toan` (`CuTruDinhDanhService.maKeToanCua` rỗng): 403 `FORBIDDEN`, như `BanHanhBieuPhiService`.
  - Thành công trả 200 `ApiResponse.ok`, `message` `"Chạy tính toán tự động thông báo phí kỳ thành công"`, `data` là `KetQuaTinhPhiResponse { kyTinhPhi, hanThanhToan, tinhLuc, soTao, soCapNhat, soXoa, soBoQua, soCoGhiChu, tongTienPhaiThu, canBoQua: CanBoQua[] }`, `CanBoQua { maCanHo, maToaNha, lyDo }` sắp theo `maCanHo`. `tongTienPhaiThu` là tổng của các bản nháp vừa tạo hoặc cập nhật; `soCoGhiChu` là số bản nháp đó có ít nhất một dòng có `ghi_chu`.
- **AC-2**: Tập căn: chỉ căn cần lập phí của K. Gọi *tập căn phạm vi* là mọi mã căn do `CanHoCuTruService.canHoTinhPhi(phạm vi tòa)` trả về (kể cả căn `'Trống'`); mọi câu đọc và xóa thông báo kỳ K của lần chạy chỉ nhắm các căn trong tập này (`ma_can_ho = ANY(:maCanHo)`), nên không bao giờ chạm thông báo của căn ngoài phạm vi. Bản nháp kỳ K của một căn trong tập căn phạm vi không còn là căn cần lập phí (đã thành `'Trống'`) bị xóa và đếm vào `soXoa`. Căn `'Trống'` không có thông báo, không nằm trong `canBoQua`.
- **AC-3**: Căn có lý do bỏ qua không được tính và nằm trong `canBoQua`. Với `CHO_XAC_MINH` và `CO_THE_TINH_LAI`, bản nháp kỳ K đang có của căn đó bị xóa (đếm `soXoa`), vì số cũ không còn chắc. Với `DA_PHAT_HANH`, thông báo được giữ nguyên, không đọc lại, không ghi. Dòng chỉ số `'Chưa ghi'` hay `'Không ghi được'` không làm căn bị bỏ qua (xem AC-7).
- **AC-4**: Nếu một khoản cần giá vắng trong `BieuPhiApDungService.choThang(K)`: 422 `THONGBAOPHI_THIEU_BIEU_PHI`, câu `"Chưa có biểu phí kỳ {MM/yyyy} cho: {tenBieuPhi của từng khoản, nối bằng dấu phẩy, theo thứ tự KhoanBieuPhi}"`, không ghi gì (kể cả không xóa bản nháp). Khoản có giá 0 (xe đạp) là có cấu hình. Khoản không căn nào cần thì không chặn.
- **AC-5**: Phí quản lý: mỗi căn được tính có đúng một dòng `PHI_QUAN_LY`: `ten_khoan_muc = tenBieuPhi`, `so_luong_tieu_thu = can_ho.dien_tich`, `don_gia_ap_dung = donGia`, `thanh_tien` là `dien_tich × donGia` đã làm tròn.
- **AC-6**: Phí gửi xe: với mỗi `loai_phuong_tien` có ít nhất một xe tính phí của K thuộc căn, đúng một dòng của khoản `GUI_XE_*` tương ứng: `ten_khoan_muc = tenBieuPhi`, `so_luong_tieu_thu` là số xe, `don_gia_ap_dung = donGia`, `thanh_tien = số xe × donGia`. Xe đạp giá 0 vẫn có dòng thành tiền 0. Loại không có xe thì không có dòng. Trạng thái `'Tạm dừng'`, `'Chờ duyệt'`, `'Từ chối'`, `'Đã hủy'` không bao giờ được tính.
- **AC-7**: Điện, nước: với mỗi dòng chỉ số của căn, gọi `L = DongTongHop.luongTieuThu` (tổng đoạn `'Hợp lệ'` của mọi đồng hồ loại đó, có thể là 0). Bậc tính trên L, không tính riêng từng đoạn hay từng đồng hồ. Mọi phép tính dùng `BigDecimal` (đổi `tuMuc`, `denMuc`, `donGia` sang `BigDecimal` trước khi so và nhân). Phiên bản giá điện, nước luôn có từ 1 tới 10 bậc (0023), nên danh sách bậc không bao giờ rỗng:
  - Bậc i có `tuMuc` (`den_muc` của bậc trước, 0 với bậc 1) và `denMuc` (`null` ở bậc cuối là vô hạn). Phần của bậc i là `min(L, denMuc) − tuMuc` khi `L > tuMuc`. Mỗi bậc có phần lớn hơn 0 là một dòng: `bac = thuTu`, `so_luong_tieu_thu` là phần, `don_gia_ap_dung` là giá bậc, `thanh_tien` là phần × giá đã làm tròn.
  - `L = 0`: đúng một dòng `bac = 1`, `so_luong_tieu_thu = 0`, `don_gia_ap_dung` là giá bậc 1, `thanh_tien = 0`.
  - `ten_khoan_muc`: `"{tenBieuPhi} bậc {bac}"` khi phiên bản giá có từ hai bậc; `tenBieuPhi` khi chỉ có một bậc (vẫn lưu `bac = 1`).
  - Căn không có dòng chỉ số loại đó (không có đồng hồ loại đó trong kỳ) thì không có dòng nào của khoản đó.
  - `ghi_chu` chỉ ở dòng đầu tiên của khoản, đặt theo dòng chỉ số: có đoạn `'Không đọc được'`: `"Có đồng hồ đã tháo mà không đọc được chỉ số cuối, phần tiêu thụ đó không được tính."`; không thế mà `tinhTrang` là `'Chưa ghi'` hoặc `'Không ghi được'`: `"Chưa có đủ chỉ số hợp lệ của kỳ này, phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo."`; `'Đủ số'`: `null`.
- **AC-8**: Mỗi căn được tính có một thông báo kỳ K: `ma_ke_toan` là kế toán đang gọi, `han_thanh_toan` từ body, `tinh_luc = bayGio`, `trang_thai_phat_hanh = 'Bản nháp'`, `ngay_phat_hanh = null`, `trang_thai_thanh_toan = 'Chưa thanh toán'`, `so_tien_da_thu = 0`, `tong_tien_phai_thu = du_no_con_lai =` tổng `thanh_tien` các dòng. Dòng xếp `thu_tu` từ 1 theo thứ tự khai báo của `KhoanBieuPhi`, trong một khoản theo `bac` tăng dần. Mọi dòng lưu `khoan_phi` (tên hằng) và `ma_bieu_phi` của phiên bản giá đã dùng (0023, hợp đồng mục 2).
- **AC-9**: Mỗi đoạn `'Hợp lệ'` trong các dòng chỉ số của căn được tính là một dòng `doan_tinh_phi { ma_thong_bao_phi, ma_dong_ho, ky_tinh_phi = K, nguon, ma_ban_ghi_chi_so, luong_tieu_thu }` (`ma_ban_ghi_chi_so` null với `DOAN_NGUNG`). Đoạn khác không được lưu. Tổng `luong_tieu_thu` theo loại bằng tổng `so_luong_tieu_thu` các dòng của khoản đó.
- **AC-10**: Chạy lại cùng kỳ: căn được tính đã có bản nháp thì giữ `ma_thong_bao_phi`, cập nhật `ma_ke_toan`, `han_thanh_toan`, `tinh_luc`, hai cột tiền, rồi xóa hết dòng chi tiết và `doan_tinh_phi` cũ bằng hai lệnh `DELETE ... WHERE ma_thong_bao_phi = ANY(:ma)` tường minh (dòng thông báo được giữ nên `CASCADE` không chạy) trước khi chèn lại (đếm `soCapNhat`); chưa có thì tạo (đếm `soTao`). Thông báo mới chèn theo lô bằng `INSERT ... RETURNING ma_can_ho, ma_thong_bao_phi`, và bản đồ mã căn tới mã thông báo từ câu này dùng để chèn dòng và đoạn. Không bao giờ có hai thông báo cùng `(ma_can_ho, ky_tinh_phi)`. Chạy hai lần liên tiếp với cùng dữ liệu cho cùng dòng chi tiết và cùng số tiền. Xóa một bản nháp mà lỡ có giao dịch thanh toán (vi phạm bất biến, `fk_gdt_tbp` không có `CASCADE`) thì lỗi khóa ngoại đi qua `common.error.LoiCoSoDuLieu` thành 409 `CONFLICT`, cả lần chạy hoàn tác.
- **AC-11**: Cả lần chạy là một transaction ở mức cô lập mặc định READ COMMITTED (không dùng REPEATABLE READ hay SERIALIZABLE, vì ảnh chụp sẽ có từ trước khi đợi khóa): hoặc mọi thay đổi được ghi, hoặc không có gì. Câu SQL đầu tiên của transaction là `pg_advisory_xact_lock(KHOA_TINH_PHI)` (khóa độc quyền, một hằng dùng chung); hai lần chạy song song (cùng hoặc khác kỳ) chạy nối tiếp, lần sau thấy kết quả của lần trước, không lần nào lỗi vì trùng. Mọi đọc dữ liệu nguồn và việc đọc `bayGio` diễn ra sau khi đã giữ khóa.
- **AC-12**: Mỗi lần chạy thành công ghi đúng một dòng nhật ký `LoaiThaoTac.THONGBAOPHI_TINH` (`"Tính thông báo phí kỳ"`), đối tượng `DoiTuongTacDong.kyTinhPhi(K)` (loại `KyTinhPhi`, mã là K), chi tiết `{ kyTinhPhi, hanThanhToan, soTao, soCapNhat, soXoa, soBoQua, tongTienPhaiThu }`. Lần chạy bị 4xx không ghi nhật ký.
- **AC-13**: Số câu SQL của một lần chạy không tăng theo số căn: đọc bằng một số câu cố định (tổng hợp chỉ số qua `theoKy`, danh sách căn, xe tính phí, giá kỳ, thông báo kỳ K đang có), ghi bằng lệnh theo lô (mảng `String[]` với `= ANY`, insert nhiều dòng một lệnh). Test với vài nghìn căn để chắc chắn.

*Kiểm tra đủ dữ liệu (bước 4a của UC04-03)*

- **AC-14**: `GET /api/v1/billing-notices/calculate/check?kyTinhPhi=`, `@ChoPhep(KE_TOAN)`. Kiểm `kyTinhPhi` như AC-1 (400 rồi 422). Dùng đúng phép lập kế hoạch của AC-2 tới AC-9 nhưng không giữ khóa, không ghi, không ghi nhật ký; thiếu giá không ném lỗi mà trả trong response. Trả 200 `message` `"Kiểm tra dữ liệu tính phí thành công"`, `data` là `KiemTraTinhPhiResponse { kyTinhPhi, soCanCanLap, soCanDuocTinh, soCoGhiChu, soBanNhap, soDaPhatHanh, khoanThieuGia: KhoanBieuPhi[], canBoQua: CanBoQua[] }`. `soBanNhap`, `soDaPhatHanh` đếm thông báo kỳ K đang có của tập căn phạm vi (AC-2). Gọi check rồi chạy (khi dữ liệu không đổi) cho cùng `canBoQua`.

*Xem bản nháp (phần kế toán của UC04-04, UC04-05, làm mỏng; tính năng 28 làm dày)*

- **AC-15**: `GET /api/v1/billing-notices?kyTinhPhi=&page=&size=`, `@ChoPhep(KE_TOAN)`. `kyTinhPhi` không bắt buộc, có thì kiểm như AC-1 (chỉ 400, không giới hạn kỳ). `page`, `size` theo `TrangYeuCau` của 0001, thứ tự cố định `ky_tinh_phi DESC, ma_can_ho ASC` (không nhận `sort`). Trả 200 `"Tra cứu danh sách thông báo phí thành công"`, `PageResponse<ThongBaoPhiTomTat { maThongBaoPhi, maCanHo, maToaNha, kyTinhPhi, tongTienPhaiThu, hanThanhToan, trangThaiPhatHanh, trangThaiThanhToan, coGhiChu, tinhLuc }>`. `maToaNha` gom một lần qua `ViTriLapService.toaNhaCuaCanHo`; `coGhiChu` là có dòng chi tiết có `ghi_chu`. Chỉ thông báo của căn thuộc phạm vi tòa: service lấy tập mã căn qua `CanHoCuTruService.maCanHoThuocBoLoc(phạm vi tòa, null, null)` rồi truyền vào câu SQL (`ma_can_ho = ANY(:maCanHo)`, mảng `String[]`), nên lọc và phân trang (`totalItems`) cùng xảy ra trong SQL. Tập rỗng thì trả trang rỗng, không truy vấn.
- **AC-16**: `GET /api/v1/billing-notices/{billingNoticeId}`, `@ChoPhep(KE_TOAN)`. Mã đổi NFC, cắt, viết hoa `Locale.ROOT`; sai `^TBP[0-9]{8}$`, không tồn tại hoặc căn ngoài phạm vi tòa: 404 `NOT_FOUND`. Trả 200 `"Lấy chi tiết thông báo phí thành công"`, `ThongBaoPhiChiTiet` gồm mọi trường của AC-15, `hoTenKeToan`, `dong: DongChiTiet[] { thuTu, khoanPhi, bac?, tenKhoanMuc, soLuong, donViTinh, donGia, thanhTien, ghiChu? }` theo `thu_tu`, và `doan: DoanDaTinh[] { maDongHo, loaiDongHo, nguon, maBanGhi?, luongTieuThu }` theo `loaiDongHo` (`'Điện'` trước), `maDongHo`, `nguon`. `donViTinh` suy từ `khoanPhi` qua `KhoanBieuPhi`. `hoTenKeToan` qua `CuTruDinhDanhService.hoTenKeToanTheoMa`; `loaiDongHo` qua một hàm công khai của `chiso` theo lô.

*Lịch sử trạng thái thẻ xe (phân hệ `phuongtien`)*

- **AC-17**: `V27` tạo `lich_su_trang_thai_phuong_tien` và nạp cho mỗi xe đang có một dòng `{ trang_thai = trang_thai_dang_ky, tu_ngay = ngày của tao_luc theo Asia/Ho_Chi_Minh, ghi_luc = tao_luc }`. Từ nay `PhuongTienGhi.them` và `PhuongTienGhi.doiTrangThai` (điểm ghi duy nhất của đăng ký, đổi trạng thái, rút đơn) chèn thêm một dòng lịch sử trong cùng transaction, `tu_ngay = LocalDate.ofInstant(luc, clock.getZone())` (`PhuongTienGhi` được inject bean `Clock` chỉ để lấy múi giờ), `ghi_luc = luc`. Lịch sử chỉ lưu trạng thái: `loai_phuong_tien` và `ma_can_ho` của xe không đổi sau khi đăng ký (0016 không có luồng sửa hai cột này), nên đọc giá trị hiện tại là đúng cho mọi kỳ. Phần nạp của `V27` dùng cứng `Asia/Ho_Chi_Minh` (SQL không đọc được `app.timezone`); đây là chủ ý, khớp giá trị mặc định của `app.timezone`. Service công khai `phuongtien.service.XeTinhPhiService.theoKy(YearMonth ky, Collection<String> maCanHo)` trả `Map<String, Map<String, Integer>>` (mã căn tới số xe tính phí theo `loai_phuong_tien`), đọc bằng một câu SQL, tập rỗng thì không truy vấn.

*Khóa sau tính phí (hợp đồng mục 4 của 0020)*

- **AC-18**: `chiso` khai interface công khai `chiso.service.KhoaTinhPhi` với bốn hàm: `giuKhoaChung()` (lấy `pg_advisory_xact_lock_shared(KHOA_TINH_PHI)`), `banGhiDaTinhPhi(Collection<String> maBanGhi)`, `doanNgungDaTinhPhi(String maDongHo)`, `canHoDaCoThongBao(String maCanHo, YearMonth ky)`. `thongbaophi` cài nó (`KhoaTinhPhiThongBao`, chỉ đọc `doan_tinh_phi` và `thong_bao_phi`). Bean cài không phụ thuộc bean nào của `chiso`, nên không có vòng. Xác minh, ngừng và thay đồng hồ gọi `giuKhoaChung()` đầu transaction, trước `KhoaDongHo.khoa`.
- **AC-19**: `PUT /meter-readings/{id}/verify-exception` với `DUYET`: sau khi tính dây chuyền (`DayChuyenKyTruoc.tinh`) và trước khi ghi, gọi *dây chuyền* là danh sách `kySau` (các bản ghi cùng đồng hồ có kỳ lớn hơn bản đang duyệt, tới và gồm bản `'Đã ghi nhận'` đầu tiên, như 0019), không phải toàn bộ lịch sử đồng hồ. Nếu bản ghi đang duyệt hoặc một bản ghi có lượng đổi trong dây chuyền có trong `doan_tinh_phi`, hoặc đồng hồ đã ngừng, dây chuyền không có bản ghi `'Đã ghi nhận'` nào (bản ghi đang duyệt sẽ thành mốc mới của đoạn ngừng) và `doanNgungDaTinhPhi(maDongHo)`: 409 `CHISO_DA_TINH_PHI`, câu `"Số liệu của đồng hồ này đã được dùng để lập thông báo phí, không thể duyệt làm thay đổi lượng tiêu thụ"`. `TU_CHOI` không bị chặn (không đổi lượng nào đã tính). Đây là lớp bảo vệ cuối có chủ ý: với luật bỏ căn của AC-3, bản ghi chờ chỉ sinh ở kỳ hiện tại, nên qua API bình thường gần như không chạm tới được. Test của AC này tự chèn `doan_tinh_phi` (và bản ghi chờ kỳ cũ) bằng SQL.
- **AC-20**: `POST /meters/{id}/stop` và `POST /meters/{id}/replace`: sau các kiểm hiện có của 0017 AC-11 và AC-12, nếu đồng hồ lắp ở căn (không phải khu vực dùng chung) và `canHoDaCoThongBao(maCanHo, YearMonth.from(ngayNgung))`: 422 `CHISO_KY_DA_TINH_PHI`, câu `"Kỳ {MM/yyyy} của căn này đã lập thông báo phí. Vui lòng chọn ngày ngừng trong tháng hiện tại hoặc một kỳ chưa tính phí."`, mục `errors` trên `ngayNgung` (hoặc `ngayThay`), không đổi gì. Luôn có lối ra: kỳ hiện tại không bao giờ có thông báo (chỉ tính kỳ đã kết thúc), và luật của 0017 luôn cho chọn `homNay`; lượng của đoạn ngừng khi đó được tính ở kỳ hiện tại, không thất thu. Không có endpoint xóa bản nháp ở lát này.

*Dữ liệu mẫu và công cụ*

- **AC-21**: `R__seed_05_phuong_tien.sql` chèn một dòng lịch sử cho mỗi xe mẫu (`tu_ngay` `2026-01-01`, `ghi_luc` cố định `2026-01-01 08:00:00+07`, trạng thái hiện tại) khi xe đó chưa có dòng lịch sử nào với `tu_ngay <= '2026-01-01'` (`NOT EXISTS` theo điều kiện này, không theo riêng `ma_phuong_tien`). Nhờ vậy cả DB mới (seed chạy sau `V27`, không có dòng nạp) lẫn DB cũ (`V27` đã nạp dòng theo `tao_luc`, muộn hơn) đều tính được phí xe từ kỳ `2026-01`, và chạy lại seed không nhân đôi. `SchemaMigrationTest` cập nhật cho `V27`; `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest` xanh; `mvnw verify` sinh lại `docs/api/openapi.json`.

*Giao diện*

- **AC-22**: `muc-chuc-nang.ts`: dòng `/thong-bao-phi` đổi `vaiTro` thành `["KE_TOAN"]` (tính năng 28 thêm lại `BAN_QUAN_TRI`), bật `sanSang`, `moTa` `"Tính phí kỳ và xem thông báo phí"`, icon `ReceiptText` (lucide). Trang `/thong-bao-phi`:
  - Ô chọn kỳ (`input type="month"`, có nhãn `"Kỳ tính phí"`), giá trị nằm trên URL `?ky=`, mặc định tháng liền trước `kyHienTai` (lấy theo giờ trình duyệt chỉ để gợi ý; server vẫn kiểm). Trình duyệt không hỗ trợ `month` (Firefox desktop) sẽ hiện ô chữ: ô có `placeholder` và chú thích `"Dạng YYYY-MM"`, kiểm ở trình duyệt bằng `^[0-9]{4}-(0[1-9]|1[0-2])$`, sai thì báo dưới ô `"Nhập kỳ dạng YYYY-MM, ví dụ 2026-11"` và không gửi.
  - Khối "Kiểm tra dữ liệu" đọc `GET .../check`: các con số của AC-14; khi `soCoGhiChu > 0`, kèm câu `"{soCoGhiChu} căn thiếu chỉ số của kỳ này; phần thiếu sẽ dồn sang kỳ sau. Nên chạy sau khi kỹ thuật đã ghi xong kỳ."`; khoản thiếu giá hiện cảnh báo `"Chưa có biểu phí cho: ..."` kèm link `/bieu-phi`; bảng căn bị bỏ qua `Căn hộ | Tòa | Lý do` với nhãn `DA_PHAT_HANH` `"Đã phát hành"`, `CHO_XAC_MINH` `"Còn chỉ số chờ xác minh"`, `CO_THE_TINH_LAI` `"Chỉ số có thể bị tính lại"`.
  - Nút `"Tính phí kỳ MM/yyyy"` (tắt khi có khoản thiếu giá hoặc kỳ chưa kết thúc) mở hộp thoại có ô ngày `"Hạn thanh toán"` (mặc định hôm nay + 15 ngày) và nút xác nhận; thành công thì đóng hộp thoại, báo tóm tắt `"Đã tạo {soTao}, cập nhật {soCapNhat}, xóa {soXoa} thông báo; bỏ qua {soBoQua} căn"` qua vùng `aria-live`, và làm mới cả check lẫn danh sách.
  - Bảng thông báo của kỳ (`GET /billing-notices?kyTinhPhi=`), `page`, `size` trên URL: `Mã | Căn hộ | Tòa | Tổng tiền | Hạn thanh toán | Trạng thái | Ghi chú` (cột Ghi chú hiện chữ `"Có ghi chú"` khi `coGhiChu`, không chỉ dùng icon); mã là link tới trang chi tiết. Có `Skeleton`, `QueryErrorState` có nút Thử lại, trạng thái rỗng `"Kỳ này chưa có thông báo phí"`.
- **AC-23**: Trang `/thong-bao-phi/[maThongBaoPhi]`: thông tin chung (căn, tòa, kỳ, hạn, trạng thái, người tính, lúc tính); bảng dòng `Khoản | Số lượng | Đơn giá | Thành tiền` (số lượng kèm `donViTinh`, tiền kiểu `1.200.000 đ`), `ghiChu` hiện ngay dưới dòng của nó, dòng tổng cuối bảng; mục "Đoạn tiêu thụ đã tính" liệt kê `doan`. 404 hiện `"Không tìm thấy thông báo phí"`.
- **AC-24**: `error-messages.ts` có câu cho `THONGBAOPHI_KY_CHUA_KET_THUC`, `THONGBAOPHI_THIEU_BIEU_PHI`, `CHISO_DA_TINH_PHI`, `CHISO_KY_DA_TINH_PHI` (hiện `message` của server). Trang xác minh `/chi-so/xac-minh` và form ngừng, thay đồng hồ hiện hai lỗi `CHISO_*` mới đúng chỗ (lỗi ngày ngừng gắn với ô ngày). Mọi màn hình mới đạt WCAG AA: dùng được bằng bàn phím, hộp thoại giữ focus và trả focus về nút mở, ô nhập có nhãn, lỗi gắn với ô qua `aria-describedby`.

## Decision

**Chosen option**: Option 1: tính và lưu bản nháp đủ dòng trong phân hệ mới `thongbaophi`, bỏ căn còn chờ xác minh, bậc lũy tiến mỗi bậc một dòng trên tổng lượng của căn, xe theo bảng lịch sử trạng thái mới, nối đoạn đã tính qua `doan_tinh_phi` và khóa chỉ số từ bản nháp qua một interface của `chiso`.

Kế toán chạy một lệnh cho cả khu và một kỳ đã kết thúc, server lập kế hoạch dùng chung cho kiểm tra và chạy thật, rồi ghi mọi bản nháp trong một transaction dưới khóa advisory.

**Các quyết định nhỏ đã chốt khi viết** (lựa chọn, lý do, phương án thua):
- Mã thành công 200 (`ApiResponse.ok`), không 201 như mẫu Excel: một lần chạy lại có thể chỉ cập nhật hoặc xóa, không tạo gì. Thua: 201 khi `soTao > 0`, làm mã HTTP phụ thuộc dữ liệu.
- Hạn thanh toán tối đa 90 ngày: chặn gõ nhầm năm. Thua: không giới hạn.
- Một khóa advisory chung `KHOA_TINH_PHI` (độc quyền khi tính, chia sẻ khi xác minh, ngừng, thay): đơn giản, không cần thứ tự khóa dòng giữa hai phân hệ. Thua: khóa theo kỳ, phức tạp hơn mà lượng dùng không cần.
- Cổng `KhoaTinhPhi` là interface trong `chiso`, cài ở `thongbaophi`: tránh vòng bean khi `thongbaophi` đã gọi `chiso.TongHopKyService`, và thay được bằng fake trong unit test. Thua: `chiso` tự đọc bảng `doan_tinh_phi` (vi phạm luật phân hệ không đọc bảng của nhau).
- Một lớp lập kế hoạch `KeHoachTinhPhi` thuần (không chạm DB) dùng cho cả check và chạy thật: hai đường không bao giờ lệch. Thua: check tự đếm bằng SQL riêng.
- `L = 0` vẫn có một dòng bậc 1 thành tiền 0: cư dân thấy đã có đồng hồ nhưng kỳ này không tính. Thua: bỏ dòng, dễ bị hỏi "sao không có tiền điện".
- `tinh_luc` thêm vào `thong_bao_phi` thay cho bảng lần chạy (kế toán đã chọn không lưu lần chạy).

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

Một migration `V27__tinh_thong_bao_phi.sql`. Chưa có tính năng hay seed nào ghi `thong_bao_phi`, `chi_tiet_khoan_phi`. Để chắc trên DB dev từng bị chèn tay, `V27` mở đầu bằng một khối `DO $$ ... $$` ném `RAISE EXCEPTION 'V27 cần bảng chi_tiet_khoan_phi và thong_bao_phi rỗng'` khi một trong hai bảng có dòng, thay vì tự xóa dữ liệu; người chạy tự dọn rồi chạy lại.

`thong_bao_phi` (có từ `V3`, sửa)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_thong_bao_phi` | VARCHAR(30) PK | không | `TBP` + 8 số, giữ nguyên khi chạy lại |
| `ma_can_ho` | FK `can_ho` | không | `uq_tbp_canho_kytinhphi` (có sẵn) |
| `ma_ke_toan` | FK `ke_toan` | không | người chạy gần nhất |
| `ky_tinh_phi` | VARCHAR(7) | không | CHECK có sẵn; **index mới** `idx_thong_bao_phi_ky (ky_tinh_phi, ma_can_ho)` |
| `han_thanh_toan` | DATE | không | từ body |
| `tong_tien_phai_thu`, `du_no_con_lai`, `so_tien_da_thu` | NUMERIC(15,2) | không | **CHECK mới** `tong_tien_phai_thu = trunc(tong_tien_phai_thu)` và `du_no_con_lai = trunc(du_no_con_lai)` (số nguyên đồng); `so_tien_da_thu` để tính năng 30 quyết |
| `trang_thai_phat_hanh`, `trang_thai_thanh_toan`, `ngay_phat_hanh` | | | như `V3` |
| **`tinh_luc`** | TIMESTAMPTZ | không | mới; thêm với `DEFAULT now()` rồi `DROP DEFAULT` |

`chi_tiet_khoan_phi` (có từ `V3`, sửa)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_chi_tiet` | PK `CTP` + 8 số | không | |
| `ma_thong_bao_phi` | FK, `ON DELETE CASCADE` | không | |
| `ma_bieu_phi` | FK `bieu_phi_dich_vu` | không | |
| ~~`ma_ban_ghi_chi_so`~~ | | | **bỏ** (cùng `UNIQUE` và `fk_ctkp_bgcs`) |
| `ten_khoan_muc` | VARCHAR(150) `vi-VN-x-icu` | không | |
| `so_luong_tieu_thu` | NUMERIC(12,2) | không | `>= 0` |
| `don_gia_ap_dung` | NUMERIC(15,2) | không | `>= 0` |
| `thanh_tien` | NUMERIC(15,2) | không | `>= 0`, **CHECK mới** `thanh_tien = trunc(thanh_tien)` |
| **`khoan_phi`** | VARCHAR(30) | không | CHECK thuộc bảy tên hằng của `KhoanBieuPhi` |
| **`bac`** | SMALLINT | có | `chk_ctkp_bac`: `(khoan_phi IN ('DIEN','NUOC')) = (bac IS NOT NULL)` và `bac BETWEEN 1 AND 10` |
| **`thu_tu`** | SMALLINT | không | `>= 1`; `uq_ctkp_thongbao_thutu UNIQUE (ma_thong_bao_phi, thu_tu)` |
| **`ghi_chu`** | VARCHAR(500) `vi-VN-x-icu` | có | câu của AC-7 |

`doan_tinh_phi` (mới, thuộc `thongbaophi`)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_dong_ho` | FK `dong_ho_tieu_thu` | không | PK ghép `(ma_dong_ho, ky_tinh_phi, nguon)`: một đoạn chỉ tính một lần |
| `ky_tinh_phi` | VARCHAR(7) | không | CHECK định dạng kỳ |
| `nguon` | VARCHAR(20) | không | CHECK `IN ('BAN_GHI','DOAN_NGUNG')` |
| `ma_thong_bao_phi` | FK, `ON DELETE CASCADE` | không | index `idx_doan_tinh_phi_tbp` |
| `ma_ban_ghi_chi_so` | FK `bang_ghi_chi_so` | có | CHECK `(nguon = 'BAN_GHI') = (ma_ban_ghi_chi_so IS NOT NULL)`; index `idx_doan_tinh_phi_ban_ghi` |
| `luong_tieu_thu` | NUMERIC(12,2) | không | `>= 0` |

`lich_su_trang_thai_phuong_tien` (mới, thuộc `phuongtien`)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_lich_su` | VARCHAR(30) PK | không | `'LSX' \|\| lpad(nextval('seq_lich_su_trang_thai_phuong_tien')::text, 8, '0')`, CHECK `^LSX[0-9]{8}$` |
| `ma_phuong_tien` | FK `phuong_tien` | không | index `(ma_phuong_tien, tu_ngay)` (cũng phủ khóa ngoại) |
| `trang_thai` | VARCHAR(40) | không | CHECK năm trạng thái như `chk_phuongtien_trangthai` |
| `tu_ngay` | DATE | không | |
| `ghi_luc` | TIMESTAMPTZ | không | |

Quan hệ: `can_ho` 1:N `thong_bao_phi`; `thong_bao_phi` 1:N `chi_tiet_khoan_phi`, 1:N `doan_tinh_phi`; `bieu_phi_dich_vu` 1:N `chi_tiet_khoan_phi`; `dong_ho_tieu_thu` 1:N `doan_tinh_phi`; `bang_ghi_chi_so` 1:0..1 `doan_tinh_phi`; `phuong_tien` 1:N `lich_su_trang_thai_phuong_tien`. Không xóa vật lý dữ liệu đã phát hành; bản nháp là kết quả tính, xóa thật khi không còn đúng (AC-2, AC-3).

### State transitions

Thông báo phí ở lát này chỉ có `'Bản nháp'`:
- (không có) → `'Bản nháp'`: lần chạy tính được căn đó.
- `'Bản nháp'` → `'Bản nháp'` (tính lại): lần chạy sau tính được căn đó.
- `'Bản nháp'` → (xóa): lần chạy sau có lý do bỏ qua `CHO_XAC_MINH`, `CO_THE_TINH_LAI`, hoặc căn đã thành `'Trống'`.
- `'Bản nháp'` → `'Đã phát hành'`: tính năng 29. Từ đó lần chạy không bao giờ chạm thông báo đó (`DA_PHAT_HANH`).

### Kiến trúc phân hệ và ranh giới phụ thuộc

- Package mới `thongbaophi` (`controller`, `service`, `repository`, `dto`):
  - `controller`: `TinhPhiController` (POST calculate, GET check), `ThongBaoPhiController` (GET danh sách, GET chi tiết).
  - `service`: `TinhPhiService` (`@Transactional`: kiểm, khóa, thu dữ liệu, gọi kế hoạch, ghi, nhật ký), `KiemTraTinhPhiService` (chỉ đọc), `DuLieuTinhPhi` (gom dữ liệu nguồn từ các phân hệ khác), `KeHoachTinhPhi` (thuần: từ dữ liệu nguồn ra danh sách căn bỏ qua, khoản thiếu giá, bản nháp với dòng và đoạn), `DongPhiDienNuoc` (thuần: chia bậc, làm tròn, ghi chú), `NhapLieuTinhPhi` (kiểm 400 và 422 của AC-1), `TraCuuThongBaoPhiService` (AC-15, AC-16), `KhoaTinhPhiThongBao` (cài `chiso.service.KhoaTinhPhi`), `ThongBaoPhiErrorCodes`, `ThongBaoPhiLoi`, `ChiTietTinhPhi` (chi tiết nhật ký).
  - `repository`: `ThongBaoPhiQuery` (đọc theo kỳ, phân trang, chi tiết), `ThongBaoPhiGhi` (ghi theo lô qua `JdbcClient`), `KhoaTinhPhiRepository` (advisory lock và ba truy vấn tồn tại).
  - `KeHoachTinhPhi` và `DongPhiDienNuoc` không có transaction, không inject gì ngoài dữ liệu truyền vào; mỗi lớp dưới khoảng 200 dòng.
- Phụ thuộc một chiều: `thongbaophi` gọi `chiso.TongHopKyService.theoKy`, `chiso` (hàm công khai mới `loaiDongHoTheoMa(Collection<String>)` cho AC-16), `bieuphi.BieuPhiApDungService.choThang`, `canho.CanHoCuTruService` (hàm mới `canHoTinhPhi(Collection<String> maToaNha)` trả `CanHoTinhPhi { maCanHo, maToaNha, dienTich, trangThaiSuDung }` bằng một câu SQL), `canho.ViTriLapService.toaNhaCuaCanHo`, `phuongtien.XeTinhPhiService.theoKy`, `auth.CuTruDinhDanhService` (`maKeToanCua`, `hoTenKeToanTheoMa`), `auth.PhamViTruyCapService`, `nhatky.NhatKyService`. Không phân hệ nào gọi vào `thongbaophi` ngoài qua interface `chiso.service.KhoaTinhPhi`.
- `nhatky`: thêm `LoaiThaoTac.THONGBAOPHI_TINH` và `DoiTuongTacDong.kyTinhPhi(String)`.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/billing-notices/calculate` (UC04-03) | POST | `kyTinhPhi` (req, `YYYY-MM`), `hanThanhToan` (req, date) | 200 `KetQuaTinhPhiResponse` | `@ChoPhep(KE_TOAN)` | 400 `VALIDATION_FAILED`, 403, 422 `THONGBAOPHI_KY_CHUA_KET_THUC`, 422 `THONGBAOPHI_THIEU_BIEU_PHI` |
| `/api/v1/billing-notices/calculate/check` | GET | `kyTinhPhi` (req) | 200 `KiemTraTinhPhiResponse` | `@ChoPhep(KE_TOAN)` | 400, 403, 422 `THONGBAOPHI_KY_CHUA_KET_THUC` |
| `/api/v1/billing-notices` (UC04-04, mỏng) | GET | `kyTinhPhi` (opt), `page`, `size` | 200 `PageResponse<ThongBaoPhiTomTat>` | `@ChoPhep(KE_TOAN)` | 400, 403 |
| `/api/v1/billing-notices/{billingNoticeId}` (UC04-05, mỏng) | GET | mã `TBP...` | 200 `ThongBaoPhiChiTiet` | `@ChoPhep(KE_TOAN)` | 403, 404 `NOT_FOUND` |
| `/api/v1/meter-readings/{id}/verify-exception` (0019, thêm luật) | PUT | như 0019 | như 0019 | như 0019 | thêm 409 `CHISO_DA_TINH_PHI` |
| `/api/v1/meters/{id}/stop`, `/replace` (0017, thêm luật) | POST | như 0017 | như 0017 | như 0017 | thêm 422 `CHISO_KY_DA_TINH_PHI` |
| `TongHopKyService.theoKy` (Java, có sẵn) | | `YearMonth`, tập tòa | `List<DongTongHop>` | người gọi tự giới hạn | `IllegalArgumentException` khi kỳ sau `kyHienTai` |
| `XeTinhPhiService.theoKy` (Java, mới) | | `YearMonth`, tập mã căn | `Map<maCanHo, Map<loai, soXe>>` | người gọi tự giới hạn | |
| `CanHoCuTruService.canHoTinhPhi` (Java, mới) | | tập mã tòa | `List<CanHoTinhPhi>` | người gọi tự giới hạn | |
| `KhoaTinhPhi` (interface của `chiso`, cài ở `thongbaophi`) | | xem AC-18 | | | |

### Value sourcing

| Action | Value produced / displayed | Source |
|---|---|---|
| mọi luồng | `homNay`, `bayGio`, `kyHienTai` | bean `Clock` với `app.timezone` (0017, 0023) |
| chạy, check | kỳ K | input `kyTinhPhi` |
| chạy | `han_thanh_toan` | input `hanThanhToan` |
| chạy | `ma_ke_toan` | `CuTruDinhDanhService.maKeToanCua(phamVi.maNguoiDung())` |
| chạy, check | phạm vi tòa | `PhamViTruyCapService.cuaNguoiDangGoi().maToaNha()` |
| chạy, check | tập căn, `dien_tich`, trạng thái, tòa | `CanHoCuTruService.canHoTinhPhi(phạm vi tòa)`, đọc lúc chạy |
| chạy, check | dòng chỉ số, đoạn, `luongTieuThu`, `tinhTrang`, `coTheTinhLai` | `TongHopKyService.theoKy(K, phạm vi tòa)` (0020) |
| chạy, check | giá, bậc, `ma_bieu_phi`, `tenBieuPhi` | `BieuPhiApDungService.choThang(K)` (0023) |
| chạy, check | số xe tính phí theo loại | `XeTinhPhiService.theoKy(K, mã căn được tính)` từ `lich_su_trang_thai_phuong_tien` |
| chạy, check | lý do `DA_PHAT_HANH`, bản nháp đang có | `thong_bao_phi` kỳ K (một câu) |
| chạy | `thanh_tien`, tổng | tính trong `KeHoachTinhPhi`, làm tròn HALF_UP tới đồng mỗi dòng |
| chạy | `ghi_chu` | câu cố định của AC-7 theo `tinhTrang` và đoạn `'Không đọc được'` |
| chạy | `tinh_luc` | `bayGio` |
| chạy | `khoan_phi`, `bac`, `thu_tu` | `KhoanBieuPhi`, `BacGia.thuTu`, thứ tự của AC-8 |
| danh sách, chi tiết | `maToaNha` | `ViTriLapService.toaNhaCuaCanHo` theo lô |
| danh sách | `coGhiChu` | tồn tại dòng `chi_tiet_khoan_phi` có `ghi_chu` |
| chi tiết | `donViTinh` | `KhoanBieuPhi.valueOf(khoan_phi).donViTinh()` |
| chi tiết | `hoTenKeToan` | `CuTruDinhDanhService.hoTenKeToanTheoMa` |
| chi tiết | `loaiDongHo` của đoạn | hàm công khai mới của `chiso` theo lô mã đồng hồ |
| xác minh | đoạn đã tính | `KhoaTinhPhi.banGhiDaTinhPhi`, `doanNgungDaTinhPhi` |
| ngừng, thay | căn đã có thông báo kỳ của `ngayNgung` | `KhoaTinhPhi.canHoDaCoThongBao` |
| lịch sử xe | `tu_ngay`, `ghi_luc` | `luc` truyền vào `PhuongTienGhi` (từ `Clock`), đổi ngày theo `app.timezone` |
| giao diện | kỳ mặc định, hạn mặc định | tháng trước tháng hiện tại, hôm nay + 15 ngày theo giờ trình duyệt (chỉ gợi ý) |

### Key invariants

- Mỗi `(ma_can_ho, ky_tinh_phi)` có tối đa một thông báo (UNIQUE có sẵn).
- `tong_tien_phai_thu` của bản nháp bằng tổng `thanh_tien` các dòng; mọi tiền là số nguyên đồng (CHECK).
- Mỗi đoạn tiêu thụ `(ma_dong_ho, kỳ, nguon)` được tính tối đa một lần (PK của `doan_tinh_phi`).
- Chỉ kỳ `< kyHienTai` có thông báo; vì vậy `PUT` sửa của 0018 (chỉ kỳ hiện tại) không bao giờ chạm bản ghi đã tính.
- Một đoạn đã nằm trong `doan_tinh_phi` không bao giờ đổi lượng: xác minh làm đổi nó bị chặn (AC-19); ngừng lùi ngày vào kỳ đã có thông báo bị chặn (AC-20); bản nháp bị xóa hay tính lại thì nối lại theo số mới.
- Lần chạy không bao giờ đọc hay ghi thông báo khác `'Bản nháp'`.
- Bản nháp không bao giờ có giao dịch thanh toán (`giao_dich_thanh_toan.ma_thong_bao_phi` không có `CASCADE`); tính năng 30 chỉ gắn giao dịch vào thông báo đã phát hành.
- Kiểm tra và chạy thật dùng cùng `KeHoachTinhPhi`; không có đường tính thứ hai.
- `thongbaophi` không đọc bảng của phân hệ khác; `chiso` không đọc `doan_tinh_phi` hay `thong_bao_phi` ngoài qua `KhoaTinhPhi`.

### Security model

- Mọi endpoint mới chỉ `KE_TOAN`, mỗi handler đúng một `@ChoPhep`. Phạm vi tòa qua `PhamViTruyCapService`; thông báo của căn ngoài phạm vi trả 404 như không tồn tại.
- Lát này chưa mở cho `BAN_QUAN_TRI` hay `CU_DAN` (tính năng 28); cư dân không bao giờ thấy bản nháp.
- Tiền là dữ liệu tài chính: mỗi lần chạy có nhật ký kiểm toán (AC-12). Không có dữ liệu cá nhân mới; chi tiết nhật ký chỉ có số đếm và tổng tiền.
- Không có cấu hình hay bí mật mới.

### Configuration required

Không có biến môi trường mới. `KHOA_TINH_PHI` là hằng trong code.

### Critical test scenarios

- Happy path (integration): ban hành đủ giá, một căn có diện tích 70,5 m², hai xe máy và một xe đạp đang hoạt động, điện 180 kWh qua hai đồng hồ (thay giữa kỳ), nước 0; chạy kỳ trước nhận 200; bản nháp có dòng phí quản lý làm tròn đúng, một dòng xe máy 2 xe, một dòng xe đạp 0 đ, ba dòng điện (50, 50, 80 kWh theo giá mẫu) tính trên 180 kWh tổng chứ không theo từng đồng hồ, một dòng nước 0; `doan_tinh_phi` đủ ba đoạn; tổng khớp; có một dòng nhật ký, verifies **AC-1**, **AC-5**, **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-12**
- Bỏ qua và ghi chú: căn có bản ghi chờ xác minh bị bỏ (`CHO_XAC_MINH`), căn có `coTheTinhLai` bị bỏ, căn `'Chưa ghi'` vẫn có bản nháp với ghi chú, căn có đoạn `'Không đọc được'` có ghi chú riêng, căn `'Trống'` không có gì, verifies **AC-2**, **AC-3**, **AC-7**
- Thiếu giá: chưa ban hành giá ô tô mà có căn có ô tô thì 422 kèm tên khoản và không ghi gì; không căn nào có ô tô thì chạy được, verifies **AC-4**
- Chạy lại: chạy, BQL duyệt bản ghi chờ, chạy lại thì căn đó được tạo, căn cũ giữ mã và đổi hạn; một căn sang `'Trống'` thì bản nháp bị xóa; thông báo đổi tay sang `'Đã phát hành'` trong test thì không bị chạm, verifies **AC-2**, **AC-3**, **AC-10**
- Song song: hai luồng chạy cùng kỳ cùng lúc đều thành công, không trùng, kết quả bằng chạy một lần; một luồng xác minh chờ khóa chung trong lúc đang tính, verifies **AC-11**, **AC-18**
- Khóa: (dữ liệu dựng bằng SQL vì API không tạo được bản ghi chờ kỳ cũ) duyệt bản ghi kỳ cũ làm đổi bản ghi đã tính nhận 409 và không đổi gì; duyệt bản ghi mà dây chuyền không chạm đoạn đã tính vẫn được; ngừng đồng hồ lùi ngày vào kỳ đã có thông báo nhận 422; ngừng trong kỳ hiện tại vẫn được, verifies **AC-19**, **AC-20**
- Xe theo lịch sử: xe hủy ngày 1 tháng sau vẫn bị tính kỳ trước; xe tạm dừng cả kỳ không bị tính; xe kích hoạt ngày cuối kỳ bị tính; hai lần đổi trạng thái cùng ngày lấy dòng cuối, verifies **AC-6**, **AC-17**
- Unit (`DongPhiDienNuoc`, `KeHoachTinhPhi` với dữ liệu giả): L đúng bằng ngưỡng bậc, L có phần lẻ ,5 làm tròn lên, giá một bậc, L = 0, thứ tự `thu_tu`, thứ tự ưu tiên lý do bỏ qua, khoản cần giá, verifies **AC-3**, **AC-4**, **AC-7**, **AC-8**
- Kiểm tra: check trước khi chạy cho đúng `canBoQua` và `khoanThieuGia` mà chạy thật sẽ dùng, không ghi gì, verifies **AC-14**
- Hiệu năng: số câu SQL không đổi khi số căn tăng gấp đôi, chạy với vài nghìn căn, verifies **AC-13**
- Phân quyền: BQL, BQT, cư dân gọi bốn endpoint mới nhận 403; mã thông báo sai định dạng hay không tồn tại nhận 404, verifies **AC-1**, **AC-15**, **AC-16**
- Seed (`SeedTestcontainersConfiguration`): chạy tính phí kỳ `2026-06` trên seed cho bản nháp có dòng xe, không lỗi thiếu giá, verifies **AC-21**
- Frontend (Vitest + Testing Library): chọn kỳ đổi URL; nút tính tắt khi thiếu giá; hộp thoại kiểm hạn, giữ và trả focus, báo tóm tắt qua `aria-live`; bảng hiện chữ "Có ghi chú"; trang chi tiết hiện ghi chú dưới dòng và tổng, verifies **AC-22**, **AC-23**, **AC-24**

## Build plan

Thứ tự theo Tracer Bullet và quy trình của scope (backend trước, frontend sau), như spec 0023. Nhánh `feat/taichinh`, phạm vi commit `feat(thongbaophi): ...`, một commit khi xong cả backend lẫn frontend (lưu ý: tính năng 26 `bieuphi` vẫn chưa commit trên nhánh này, nên commit nó trước).

1. **Backend đường mỏng: V27, chạy tính phí chỉ với phí quản lý, xem danh sách.** Viết `V27__tinh_thong_bao_phi.sql` cho cả bốn bảng (mô hình đích) và cập nhật `SchemaMigrationTest`; tạo package `thongbaophi` với `NhapLieuTinhPhi`, `KeHoachTinhPhi` (phần căn cần lập phí, `DA_PHAT_HANH`, phí quản lý, thiếu giá phí quản lý), `ThongBaoPhiGhi` theo lô, `TinhPhiService` với khóa advisory độc quyền và một transaction, `POST /billing-notices/calculate`, `GET /billing-notices`; thêm `CanHoCuTruService.canHoTinhPhi`; nhật ký `THONGBAOPHI_TINH`, `DoiTuongTacDong.kyTinhPhi`. Unit test kế hoạch, integration test chạy và xem. Satisfies **AC-1**, **AC-2**, **AC-5**, **AC-8**, **AC-11**, **AC-12**, **AC-15**
2. **Làm dày điện, nước.** `DongPhiDienNuoc` (bậc trên tổng lượng, làm tròn, `L = 0`, tên một bậc, ghi chú); gọi `TongHopKyService.theoKy`; lý do `CHO_XAC_MINH`, `CO_THE_TINH_LAI` và xóa bản nháp của căn bị bỏ; `doan_tinh_phi`; thiếu giá điện, nước. Unit test chia bậc, integration test các tình trạng dòng. Satisfies **AC-3**, **AC-4**, **AC-7**, **AC-9**
3. **Làm dày phí gửi xe.** Ghi lịch sử trong `PhuongTienGhi.them` và `doiTrangThai`, `XeTinhPhiService.theoKy`, dòng xe theo loại, thiếu giá theo loại xe; cập nhật `R__seed_05_phuong_tien.sql`. Integration test luật "ít nhất một ngày" và dòng cuối của ngày. Satisfies **AC-6**, **AC-17**, **AC-21**
4. **Chạy lại, kiểm tra và chi tiết.** Cập nhật bản nháp giữ mã, xóa dòng và đoạn cũ, xóa bản nháp của căn thành `'Trống'`, số đếm; `GET .../calculate/check` dùng chung `KeHoachTinhPhi`; `GET /billing-notices/{id}` với dòng và đoạn (hàm `chiso` lấy loại đồng hồ theo lô). Test chạy lại, song song, số câu SQL. Satisfies **AC-2**, **AC-10**, **AC-11**, **AC-13**, **AC-14**, **AC-16**
5. **Khóa sau tính phí ở `chiso`.** Interface `KhoaTinhPhi`, cài `KhoaTinhPhiThongBao`; `giuKhoaChung()` ở xác minh, ngừng, thay; 409 `CHISO_DA_TINH_PHI` trong `XacMinhNgoaiLeService.duyet`; 422 `CHISO_KY_DA_TINH_PHI` trong `NgungDongHo.ngung`. Unit test với fake, integration test chặn và không chặn (AC-19 tự chèn `doan_tinh_phi` bằng SQL). Mọi test slice hay unit test của `chiso` đang dựng `XacMinhNgoaiLeService`, `NgungDongHoService`, `ThayDongHoService` cần thêm một `KhoaTinhPhi` giả. Satisfies **AC-18**, **AC-19**, **AC-20**
6. **Đóng backend.** `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, sinh lại `openapi.json`, test seed. Rồi `/check verify` phần backend. Satisfies **AC-21**
7. **Frontend đường mỏng.** `pnpm gen:api`; bật `/thong-bao-phi` trong `muc-chuc-nang.ts`; trang chọn kỳ trên URL và bảng thông báo của kỳ. Satisfies **AC-22**
8. **Frontend hoàn tất.** Khối kiểm tra dữ liệu, nút và hộp thoại tính phí, trang chi tiết `/thong-bao-phi/[maThongBaoPhi]`, câu lỗi trong `error-messages.ts`, hiện lỗi `CHISO_*` mới ở trang xác minh và form ngừng, thay; WCAG AA. Satisfies **AC-22**, **AC-23**, **AC-24**

## Consequences

**Positive**:
- Một nút lập phí cả khu, chạy lại an toàn, kiểm tra trước được; kế toán không cộng tay.
- Thông báo tái lập được: mỗi dòng giữ `ma_bieu_phi`, đơn giá, số lượng và các đoạn tiêu thụ đã dùng.
- Số đã lập phí không bị đổi ngầm: hợp đồng khóa của 0020 được thực thi ở cả xác minh lẫn ngừng, thay đồng hồ.
- Phí xe của kỳ đã qua tính đúng nhờ lịch sử trạng thái, kể cả khi kế toán chạy trễ.
- Tính năng 28, 29 làm dày trên cùng trang và cùng package, không phải dựng lại.

**Negative / tradeoffs**:
- Căn có số chờ xác minh không có bản nháp cho tới khi BQL xử lý; kế toán phải chạy lại.
- Kỹ thuật ghi trễ sang ngày đầu tháng sau thì số rơi vào kỳ sau (luật của 0018); kế toán chạy sớm sẽ thấy nhiều căn có ghi chú. Khối kiểm tra nhắc điều này (AC-22), nhưng không có luật chặn.
- BQL ngừng đồng hồ của kỳ đã có bản nháp phải ghi ngày ở tháng hiện tại thay vì ngày thật (AC-20).
- Lượng của dòng `'Chưa ghi'`, `'Không ghi được'` dồn sang kỳ sau, nên kỳ sau có thể vượt bậc cao hơn so với chia đều hai tháng (lũy tiến làm cư dân trả nhiều hơn một chút). Đoạn `'Không đọc được'` mất hẳn.
- Lịch sử xe trước `V27` chỉ là một dòng từ `tao_luc`: xe được duyệt muộn bị coi là hoạt động từ lúc gửi đơn, xe đã hủy trước `V27` không bao giờ bị tính.
- Diện tích và trạng thái căn đọc lúc chạy, không theo lịch sử; sửa diện tích sau khi chạy chỉ có hiệu lực khi chạy lại.
- Thêm một interface xuyên phân hệ (`KhoaTinhPhi`) và một khóa advisory chung: xác minh, ngừng, thay đồng hồ đợi vài giây khi đang tính phí.
- Mã 200 và payload khác mẫu Excel của `API-UC04-03`.

**Neutral**:
- Bỏ cột `chi_tiet_khoan_phi.ma_ban_ghi_chi_so` của `V3`; liên kết với chỉ số chuyển sang `doan_tinh_phi`.
- Lắp đồng hồ mới với `ngay_lap_dat` lùi vào kỳ đã tính chỉ thêm đoạn `'Chưa ghi'` (lượng 0) cho kỳ đó, không làm lệch tiền, nên không chặn.
- Endpoint ngoài danh sách 81 API của đặc tả Excel (`docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx`): `GET .../calculate/check` và phần mỏng của UC04-04, 05 (thật ra là đưa sớm hai API có sẵn).

## Follow-up

- [ ] Tính năng 28: thêm `BAN_QUAN_TRI` vào `/thong-bao-phi`, lọc theo trạng thái, góc nhìn cư dân (chỉ đã phát hành), dư nợ và lịch sử nộp trên cùng hai endpoint.
- [ ] Tính năng 29: phát hành đổi `'Bản nháp'` sang `'Đã phát hành'`, có thể cho đổi `han_thanh_toan` lúc phát hành; chặn phát hành khi check của kỳ còn căn bị bỏ qua hay không là quyết định của 29.
- [ ] Tính năng 30: chỉ gắn giao dịch vào thông báo đã phát hành (giữ bất biến bản nháp không có giao dịch).
- [ ] `/sync`: Follow-up của 0020 (khóa sau tính phí, nối đoạn ngừng, xử lý dòng không đủ số), 0023 (một bậc một dòng, khoản chưa cấu hình), 0016 (service xe cho UC04), 0018, 0019 (khóa xác minh) được giải quyết ở đây; ghi quy ước khóa `KHOA_TINH_PHI` và `KhoaTinhPhi` vào `chiso/AGENTS.md`.
- [ ] Đặc tả Excel `API-UC04-03` dùng payload mẫu; cập nhật nếu nhóm cần nộp tài liệu khớp code (200, `KetQuaTinhPhiResponse`, endpoint check).
