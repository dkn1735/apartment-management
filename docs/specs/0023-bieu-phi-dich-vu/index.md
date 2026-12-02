# 0023. Biểu phí dịch vụ: mỗi dòng là một phiên bản giá của một khoản, hiệu lực từ ngày 1 của tháng, bậc lũy tiến ở bảng con, chỉ hủy được bản từ tháng hiện tại trở đi

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Spec này chốt phần đầu của UC04: kế toán ban hành giá cho bảy khoản phí cố định (phí quản lý theo m², bốn loại xe gửi, điện, nước), mọi người có liên quan xem giá đang và sắp áp dụng. Mỗi lần ban hành là một phiên bản giá mới của đúng một khoản, luôn bắt đầu từ ngày 1 của một tháng không sớm hơn tháng hiện tại, nên mỗi kỳ tính phí có đúng một mức giá và giá của tháng đã qua không bao giờ đổi. Điện và nước tính theo bậc lũy tiến (phần nào thuộc bậc nào thì tính giá bậc đó), lưu ở bảng con `bac_gia_bieu_phi`. Phiên bản không sửa được; kế toán chỉ hủy được bản từ tháng hiện tại trở đi (kèm lý do) rồi ban hành lại, và tính năng 27 (tính phí) đọc giá qua một service công khai duy nhất.

## Requirements

**User stories**:
- Là kế toán, tôi muốn ban hành giá mới cho một khoản phí với tháng bắt đầu hiệu lực, để kỳ tính phí từ tháng đó dùng giá mới mà các kỳ cũ không đổi.
- Là kế toán, tôi muốn hủy một bản giá chưa dùng tới (từ tháng hiện tại trở đi) khi nhập nhầm, kèm lý do, rồi ban hành lại bản đúng.
- Là kế toán, BQL, thành viên BQT hoặc cư dân, tôi muốn xem giá đang áp dụng và giá sắp áp dụng của mọi khoản phí, để biết hóa đơn được tính thế nào.
- Là kế toán hoặc BQL, tôi muốn xem lại lịch sử mọi phiên bản giá (kể cả đã hết hiệu lực và đã hủy), để trả lời thắc mắc về hóa đơn kỳ cũ.

**Thuật ngữ dùng trong spec**:
- *Ngày hôm nay (`homNay`)*: `LocalDate.now(clock)` với bean `Clock` mang múi giờ `app.timezone` (`Asia/Ho_Chi_Minh`), như spec 0014, 0016. *Tháng hiện tại (`thangHienTai`)*: `YearMonth.from(homNay)`. *Thời điểm ghi (`bayGio`)*: `Instant.now(clock).truncatedTo(ChronoUnit.MICROS)`.
- *Khoản phí*: một trong bảy khoản cố định, khai trong enum công khai `bieuphi.dto.KhoanBieuPhi` (thứ tự khai báo là thứ tự hiển thị):

  | Hằng | `loai_dich_vu` | `loai_phuong_tien` | Tên khoản (`ten_bieu_phi`) | `don_vi_tinh` | Kiểu giá |
  |---|---|---|---|---|---|
  | `PHI_QUAN_LY` | `'Phí quản lý'` | `NULL` | `"Phí quản lý"` | `'m²'` | đơn giá |
  | `GUI_XE_O_TO` | `'Gửi xe'` | `'Ô tô'` | `"Phí gửi xe ô tô"` | `'xe'` | đơn giá |
  | `GUI_XE_MAY` | `'Gửi xe'` | `'Xe máy'` | `"Phí gửi xe máy"` | `'xe'` | đơn giá |
  | `GUI_XE_MAY_DIEN` | `'Gửi xe'` | `'Xe máy điện'` | `"Phí gửi xe máy điện"` | `'xe'` | đơn giá |
  | `GUI_XE_DAP` | `'Gửi xe'` | `'Xe đạp'` | `"Phí gửi xe đạp"` | `'xe'` | đơn giá |
  | `DIEN` | `'Điện'` | `NULL` | `"Điện sinh hoạt"` | `'kWh'` | bậc giá |
  | `NUOC` | `'Nước'` | `NULL` | `"Nước sinh hoạt"` | `'m³'` | bậc giá |

  Mọi chuỗi lưu ở dạng NFC. Đơn giá phí quản lý tính theo m² mỗi tháng, phí gửi xe theo xe mỗi tháng, điện theo kWh, nước theo m³. Mọi giá là giá cuối cùng đã gồm thuế và phí, đơn vị đồng, số nguyên.
- *Phiên bản*: một dòng `bieu_phi_dich_vu`. *Phiên bản còn hiệu lực pháp lý*: dòng có `trang_thai_hieu_luc = 'Đã ban hành'`.
- *Phiên bản áp dụng cho tháng `T` của khoản `K`*: trong các phiên bản `'Đã ban hành'` của `K` có `ngay_hieu_luc <= T.atDay(1)`, dòng có `ngay_hieu_luc` lớn nhất (duy nhất nhờ `uq_bieu_phi_khoan_ngay`). Không có dòng nào thì khoản *chưa cấu hình* cho tháng đó.
- *Nhãn trạng thái* (tính lúc đọc, không lưu): `'Đã hủy'` khi `trang_thai_hieu_luc = 'Đã hủy'`; `'Đang áp dụng'` khi là phiên bản áp dụng cho `thangHienTai`; `'Sắp áp dụng'` khi `'Đã ban hành'` và `ngay_hieu_luc > homNay`; còn lại `'Hết hiệu lực'`.
- *Bậc giá*: bậc `i` (đánh số từ 1) có `tuMuc` bằng 0 khi `i = 1`, ngược lại bằng `denMuc` của bậc `i - 1`; phủ phần lượng lớn hơn `tuMuc` và không vượt `denMuc` (bậc cuối có `denMuc = null`, không giới hạn trên). Ngưỡng tính theo căn hộ mỗi tháng, không nhân theo số nhân khẩu. Một bậc duy nhất với `denMuc = null` là giá phẳng.
- *Góc nhìn nhân viên tài chính*: người gọi có `KE_TOAN` hoặc `BAN_QUAN_LY`. Hai vai trò còn lại được xem danh mục (`BAN_QUAN_TRI` là ban quản trị tòa nhà, khác `QUAN_TRI_VIEN` là Admin hệ thống; và `CU_DAN`) không thấy mã, họ tên nhân viên hay lý do hủy, và không gọi được lịch sử nên không bao giờ thấy phiên bản đã hủy.
- *Một lần đọc giờ*: mỗi request đọc `Clock` đúng một lần rồi suy ra `homNay`, `thangHienTai`, `bayGio` từ cùng thời điểm đó. Riêng lệnh hủy (AC-8), lần đọc này diễn ra **sau** khi đã khóa dòng, để một lệnh phải chờ khóa qua nửa đêm ngày 1 dùng đúng tháng mới.
- *Số nguyên JSON*: chỉ nhận token số nguyên của JSON (`JsonNode.isIntegralNumber()`); `5.0`, `1e3`, chuỗi, boolean đều sai. Kiểm phạm vi trên `bigIntegerValue()` để số cực lớn không tràn. Áp cho `donGia` và `denMuc`.
- *Tiền và ngưỡng trong response*: `donGia`, `tuMuc`, `denMuc` là số nguyên JSON (`long`, `Long` hay `Integer` trong record), đổi từ `NUMERIC(15,2)` bằng `longValueExact()`, nên JSON in `8000`, không in `8000.00`. Thời điểm (`banHanhLuc`, `huyLuc`) theo đúng định dạng `Instant` đang dùng ở spec 0016 (`taoLuc`, `capNhatLuc`).
- *Body không hợp lệ*: body của `POST` không phải object JSON (rỗng, hỏng, mảng, giá trị đơn) trả 400 `VALIDATION_FAILED` `"Dữ liệu không hợp lệ"` với `errors` rỗng. Trường lạ bị bỏ qua.
- *Câu lỗi chung*: 403 `FORBIDDEN` và 404 `NOT_FOUND` dùng câu chung đang có (`"Không tìm thấy dữ liệu yêu cầu"` cho 404). Lỗi 409 và 422 có mảng `errors` rỗng trừ khi AC ghi rõ trường.

**Acceptance criteria**:

*Schema*

- **AC-1**: Migration `V26__bieu_phi_dich_vu.sql` sửa bảng `bieu_phi_dich_vu` (không sửa `V3`). Bảng chưa có dòng nào vì chưa có code ghi; `V26` không chuyển dữ liệu và sẽ lỗi rõ ràng nếu một DB dev lỡ có dòng (khi đó tạo lại DB dev).
  - Bỏ `chk_bieuphi_dongia` và `chk_bieuphi_trangthai`. `trang_thai_hieu_luc` đổi `DEFAULT 'Đã ban hành'`, thêm `chk_bieu_phi_trang_thai CHECK (trang_thai_hieu_luc IN ('Đã ban hành', 'Đã hủy'))`.
  - Thêm `chk_bieu_phi_loai_dich_vu CHECK (loai_dich_vu IN ('Phí quản lý', 'Gửi xe', 'Điện', 'Nước'))`.
  - Thêm cột `loai_phuong_tien VARCHAR(40) NULL` và `chk_bieu_phi_loai_phuong_tien CHECK ((loai_dich_vu = 'Gửi xe') = (loai_phuong_tien IS NOT NULL) AND (loai_phuong_tien IS NULL OR loai_phuong_tien IN ('Ô tô', 'Xe máy', 'Xe máy điện', 'Xe đạp')))`.
  - `don_gia_dinh_muc` bỏ `NOT NULL`; thêm `chk_bieu_phi_don_gia CHECK ((loai_dich_vu IN ('Điện', 'Nước')) = (don_gia_dinh_muc IS NULL) AND (don_gia_dinh_muc IS NULL OR (don_gia_dinh_muc BETWEEN 0 AND 10000000 AND don_gia_dinh_muc = trunc(don_gia_dinh_muc))))`.
  - Thêm `chk_bieu_phi_don_vi_tinh CHECK (don_vi_tinh = CASE loai_dich_vu WHEN 'Phí quản lý' THEN 'm²' WHEN 'Gửi xe' THEN 'xe' WHEN 'Điện' THEN 'kWh' WHEN 'Nước' THEN 'm³' END)` và `chk_bieu_phi_ngay_dau_thang CHECK (EXTRACT(DAY FROM ngay_hieu_luc) = 1)`.
  - Thêm cột `can_cu VARCHAR(500) NULL`, `ban_hanh_luc TIMESTAMPTZ NOT NULL DEFAULT now()`, `ly_do_huy VARCHAR(500) NULL`, `huy_luc TIMESTAMPTZ NULL`, `ma_ke_toan_huy VARCHAR(30) NULL` (khóa ngoại `fk_bieu_phi_ke_toan_huy` tới `ke_toan (ma_nv)`, index `idx_bieu_phi_dich_vu_ma_ke_toan_huy`), và `chk_bieu_phi_huy CHECK ((trang_thai_hieu_luc = 'Đã ban hành' AND ly_do_huy IS NULL AND huy_luc IS NULL AND ma_ke_toan_huy IS NULL) OR (trang_thai_hieu_luc = 'Đã hủy' AND ly_do_huy IS NOT NULL AND huy_luc IS NOT NULL AND ma_ke_toan_huy IS NOT NULL))`.
  - Thêm unique index một phần `uq_bieu_phi_khoan_ngay ON bieu_phi_dich_vu (loai_dich_vu, loai_phuong_tien, ngay_hieu_luc) NULLS NOT DISTINCT WHERE trang_thai_hieu_luc = 'Đã ban hành'`.
- **AC-2**: `V26` tạo bảng `bac_gia_bieu_phi (ma_bieu_phi VARCHAR(30) NOT NULL, thu_tu SMALLINT NOT NULL, den_muc INTEGER NULL, don_gia NUMERIC(15,2) NOT NULL)` với `pk_bac_gia_bieu_phi PRIMARY KEY (ma_bieu_phi, thu_tu)` (cột đầu của khóa chính phục vụ khóa ngoại, không cần index riêng), `fk_bac_gia_bieu_phi_bieu_phi FOREIGN KEY (ma_bieu_phi) REFERENCES bieu_phi_dich_vu (ma_bieu_phi) ON DELETE RESTRICT`, `chk_bac_gia_thu_tu CHECK (thu_tu BETWEEN 1 AND 10)`, `chk_bac_gia_den_muc CHECK (den_muc IS NULL OR den_muc BETWEEN 1 AND 100000)`, `chk_bac_gia_don_gia CHECK (don_gia BETWEEN 0 AND 10000000 AND don_gia = trunc(don_gia))`. `SchemaMigrationTest` kiểm các ràng buộc của AC-1 và AC-2 (chèn SQL tay sai từng điều thì bị từ chối; hai dòng `'Đã ban hành'` cùng khoản cùng ngày bị chặn, kể cả khi `loai_phuong_tien` cùng `NULL`; một dòng `'Đã hủy'` và một dòng `'Đã ban hành'` cùng khoản cùng ngày thì được).

*Xem danh mục biểu phí (API-UC04-01)*

- **AC-3**: `GET /api/v1/service-tariffs`, `@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, CU_DAN })`, không có tham số, không giới hạn theo tòa (giá chung cả khu). Trả 200 `message` `"Tra cứu danh mục biểu phí dịch vụ thành công"`, `data` là `DanhMucBieuPhiResponse { ngayTraCuu, thangHienTai, khoan }`:
  - `ngayTraCuu` là `homNay` (`YYYY-MM-DD`), `thangHienTai` là `YYYY-MM`.
  - `khoan` luôn đủ bảy phần tử theo thứ tự của `KhoanBieuPhi`, mỗi phần tử `KhoanBieuPhiResponse { khoan, loaiDichVu, loaiPhuongTien?, tenKhoan, donViTinh, kieuGia ('DON_GIA' | 'BAC_GIA'), dangApDung?, sapApDung }`. `dangApDung` là phiên bản áp dụng cho `thangHienTai` hoặc `null` khi chưa cấu hình. `sapApDung` là mọi phiên bản `'Đã ban hành'` có `ngay_hieu_luc > homNay`, sắp `ngay_hieu_luc ASC`, không bao giờ `null`.
  - Mỗi phiên bản là `PhienBanBieuPhiResponse { maBieuPhi, khoan, tenBieuPhi, donViTinh, thangHieuLuc (YYYY-MM), ngayHieuLuc (YYYY-MM-DD), donGia?, bacGia, canCu?, trangThai, banHanhLuc, coTheHuy, maKeToanBanHanh?, hoTenNguoiBanHanh?, lyDoHuy?, huyLuc?, hoTenNguoiHuy? }`. `donGia` là số nguyên JSON với khoản kiểu đơn giá, `null` với điện và nước. `bacGia` là mảng `BacGiaResponse { thuTu, tuMuc, denMuc?, donGia }` sắp theo `thuTu`, rỗng với khoản kiểu đơn giá. `trangThai` là nhãn trạng thái.
  - `coTheHuy = true` khi và chỉ khi người gọi có `KE_TOAN`, phiên bản `'Đã ban hành'` và `ngay_hieu_luc >= thangHienTai.atDay(1)`.
  - Ở góc nhìn nhân viên tài chính, các trường người thực hiện có giá trị (họ tên đọc theo lô, một câu SQL cho cả response; mã không tìm được họ tên thì họ tên là `null`, mã vẫn trả). Ở góc nhìn khác, `maKeToanBanHanh`, `hoTenNguoiBanHanh`, `lyDoHuy`, `huyLuc`, `hoTenNguoiHuy` luôn `null` (server gán, không chỉ ẩn ở giao diện). `canCu` hiện cho mọi vai trò.
  - Toàn bộ response đọc bằng đúng ba câu SQL, không đổi theo số phiên bản: (1) một câu `BieuPhiQuery` lấy cả phiên bản áp dụng tại `thangHienTai.atDay(1)` của từng khoản (`DISTINCT ON (loai_dich_vu, loai_phuong_tien) ... ORDER BY ..., ngay_hieu_luc DESC`) lẫn mọi bản sắp áp dụng; (2) bậc của mọi mã ở (1) theo lô; (3) họ tên. Mảnh SQL "phiên bản áp dụng tại một ngày" là một hằng dùng chung với `BieuPhiApDungService` (AC-10), không viết hai lần.

*Lịch sử phiên bản*

- **AC-4**: `GET /api/v1/service-tariffs/history?khoan=&page=&size=`, `@ChoPhep({ BAN_QUAN_LY, KE_TOAN })`. `khoan` không bắt buộc (rỗng sau khi cắt thì coi như vắng), có giá trị thì phải là tên một hằng của `KhoanBieuPhi` (đổi NFC, cắt, viết hoa `Locale.ROOT`); `page`, `size` theo `TrangYeuCau` của spec 0001, thứ tự cố định `ngay_hieu_luc DESC, ban_hanh_luc DESC, ma_bieu_phi DESC` (không nhận `sort`). Tham số sai trả 400 `VALIDATION_FAILED` gộp một lần, câu cho `khoan`: `"Khoản phí không hợp lệ"`. Trả 200 `message` `"Tra cứu lịch sử biểu phí dịch vụ thành công"`, `data` là `PageResponse<PhienBanBieuPhiResponse>` gồm cả phiên bản đã hủy, đủ trường người thực hiện. Để gắn đúng nhãn `'Đang áp dụng'` và `'Hết hiệu lực'` trên một trang đã lọc, service đọc thêm đúng một câu lấy bảy mã phiên bản áp dụng tại `thangHienTai` (cùng mảnh SQL của AC-3), cộng một câu bậc theo lô và một câu họ tên cho các dòng của trang.

*Ban hành biểu phí (API-UC04-02)*

- **AC-5**: `POST /api/v1/service-tariffs`, chỉ `@ChoPhep(KE_TOAN)`, body `{ khoan, thangHieuLuc, donGia?, bacGia?, canCu? }` đọc qua `JsonNode` (record `BanHanhBieuPhiRequest` chỉ để sinh OpenAPI). Thứ tự kiểm:
  1. Người gọi không còn dòng `ke_toan` (`CuTruDinhDanhService.maKeToanCua`): 403 `FORBIDDEN`, trước kiểm 400.
  2. Kiểm 400 theo AC-6.
  3. `thangHieuLuc < thangHienTai`: 422 `BIEUPHI_THANG_DA_QUA` `"Tháng hiệu lực phải từ tháng {MM/yyyy của thangHienTai} trở đi"`, một mục `errors` trên `thangHieuLuc` cùng câu.
  4. Đã có phiên bản `'Đã ban hành'` cùng khoản cùng `ngay_hieu_luc`: 409 `BIEUPHI_TRUNG_THANG` `"Khoản phí này đã có biểu phí bắt đầu từ tháng {MM/yyyy}. Hãy hủy bản đó trước nếu muốn thay"`, một mục `errors` trên `thangHieuLuc` cùng câu.
  5. Chèn một dòng `bieu_phi_dich_vu` (`loai_dich_vu`, `loai_phuong_tien`, `ten_bieu_phi`, `don_vi_tinh` lấy từ `KhoanBieuPhi`; `ngay_hieu_luc = thangHieuLuc.atDay(1)`; `ma_ke_toan_cau_hinh` là mã kế toán của người gọi; `ban_hanh_luc = bayGio`; `trang_thai_hieu_luc = 'Đã ban hành'`) và, với điện và nước, các dòng `bac_gia_bieu_phi` theo thứ tự nhập (`thu_tu` từ 1) trong cùng một transaction. Ghi nhật ký theo AC-11. Trả 201 `message` `"Ban hành biểu phí dịch vụ thành công"`, `data` là `PhienBanBieuPhiResponse` góc nhìn nhân viên tài chính, nhãn suy không cần truy vấn thêm: `thangHieuLuc = thangHienTai` thì `'Đang áp dụng'` (không dòng `'Đã ban hành'` nào khác cùng khoản trùng ngày đó), lớn hơn thì `'Sắp áp dụng'`; `coTheHuy = true`.
- **AC-6**: Body sai trả 400 `VALIDATION_FAILED` `"Dữ liệu không hợp lệ"`, mỗi trường sai một mục `errors` theo thứ tự `khoan`, `thangHieuLuc`, `donGia`, `bacGia`, `canCu`. Mọi chuỗi đổi NFC, cắt khoảng trắng hai đầu trước khi kiểm.
  - `khoan` vắng hoặc rỗng: `"Vui lòng chọn khoản phí"`; không phải chuỗi JSON hoặc (viết hoa `Locale.ROOT`) không phải tên hằng của `KhoanBieuPhi`: `"Khoản phí không hợp lệ"`. Khi `khoan` sai, bỏ qua kiểm `donGia` và `bacGia` (vì không biết kiểu giá).
  - `thangHieuLuc` vắng hoặc rỗng: `"Vui lòng chọn tháng bắt đầu hiệu lực"`; không phải chuỗi JSON hoặc không khớp `^[0-9]{4}-(0[1-9]|1[0-2])$`: `"Tháng hiệu lực không hợp lệ"`; lớn hơn `thangHienTai.plusMonths(24)`: `"Chỉ ban hành trước tối đa 24 tháng"`.
  - Khoản kiểu đơn giá: `donGia` vắng hoặc `null`: `"Vui lòng nhập đơn giá"`; không phải số nguyên JSON (chuỗi, số có phần lẻ khác 0, boolean đều sai): `"Đơn giá phải là số nguyên đồng"`; ngoài 0 đến 10.000.000: `"Đơn giá từ 0 đến 10.000.000 đồng"`. `bacGia` có mặt và khác `null`: lỗi trên `bacGia` `"Khoản phí này không dùng bậc giá"`.
  - Khoản điện, nước: `donGia` có mặt và khác `null`: lỗi trên `donGia` `"Điện, nước nhập giá theo bậc"`. `bacGia` vắng, `null` hoặc mảng rỗng: `"Vui lòng nhập ít nhất một bậc giá"`; không phải mảng: `"Bậc giá không hợp lệ"`; nhiều hơn 10 phần tử: `"Tối đa 10 bậc giá"` (hai lỗi này dừng kiểm từng bậc). Với từng phần tử `i` (đánh số từ 0, lỗi ghi trên trường `bacGia[i].donGia` hoặc `bacGia[i].denMuc`, theo thứ tự `i` tăng dần, trong mỗi bậc `denMuc` trước `donGia`): phần tử không phải object JSON: lỗi trên `bacGia[i]` `"Bậc giá không hợp lệ"`; `denMuc` của bậc không phải bậc cuối vắng hoặc `null`: `"Vui lòng nhập ngưỡng trên của bậc"`; không phải số nguyên JSON hoặc ngoài 1 đến 100.000: `"Ngưỡng phải là số nguyên từ 1 đến 100.000"`; không lớn hơn ngưỡng của bậc trước (khi bậc trước có ngưỡng hợp lệ): `"Ngưỡng phải lớn hơn ngưỡng của bậc trước"`; `denMuc` của bậc cuối có mặt và khác `null`: `"Bậc cuối không có ngưỡng trên"`; `donGia` theo đúng ba câu của khoản kiểu đơn giá. Không bắt giá bậc sau phải cao hơn bậc trước (chủ ý: không đặt luật mà nghiệp vụ chưa yêu cầu).
  - `canCu`: có mặt, khác `null` mà không phải chuỗi JSON: `"Căn cứ không hợp lệ"`; chỉ gồm khoảng trắng thì thành `null`; dài quá 500 ký tự (code point): `"Căn cứ tối đa 500 ký tự"`.
- **AC-7**: Hai request ban hành cùng khoản cùng tháng chạy song song cho đúng một 201 và một 409 `BIEUPHI_TRUNG_THANG`: khi bước 4 của AC-5 lọt, `uq_bieu_phi_khoan_ngay` chặn lúc ghi và lỗi SQLSTATE `23505` mang tên index đó được đổi sang đúng mã 409 này qua `common.error.LoiCoSoDuLieu`, bắt ngoài phương thức `@Transactional` (theo mẫu `GuiDeNghiCuTruService`) để transaction rollback sạch, kể cả các dòng bậc đã chèn.

*Hủy phiên bản*

- **AC-8**: `POST /api/v1/service-tariffs/{tariffId}/cancel`, chỉ `@ChoPhep(KE_TOAN)`, body `{ lyDo }` đọc qua `JsonNode`. Thứ tự kiểm trong một transaction:
  1. Người gọi không còn dòng `ke_toan`: 403 `FORBIDDEN`, trước kiểm 400.
  2. `lyDo` vắng, `null` hoặc rỗng sau khi đổi NFC và cắt: 400 `"Vui lòng nhập lý do hủy"`; không phải chuỗi JSON: `"Lý do không hợp lệ"`; dài quá 500 ký tự (code point): `"Lý do tối đa 500 ký tự"`.
  3. `tariffId` đổi NFC, cắt, viết hoa `Locale.ROOT` không khớp `^BP[0-9]{8}$` hoặc không có dòng: 404 `NOT_FOUND`.
  4. Khóa dòng (`SELECT ... FOR UPDATE`), rồi mới đọc `Clock` (thuật ngữ *Một lần đọc giờ*). Đã `'Đã hủy'`: 409 `BIEUPHI_DA_HUY` `"Biểu phí này đã bị hủy trước đó"`. `ngay_hieu_luc < thangHienTai.atDay(1)`: 409 `BIEUPHI_DA_KHOA` `"Biểu phí đã áp dụng cho tháng đã qua nên không thể hủy"`.
  5. Cập nhật `trang_thai_hieu_luc = 'Đã hủy'`, `ly_do_huy = lyDo`, `huy_luc = bayGio`, `ma_ke_toan_huy` là mã kế toán của người gọi. Dòng `bac_gia_bieu_phi` giữ nguyên. Ghi nhật ký theo AC-11. Trả 200 `message` `"Hủy biểu phí dịch vụ thành công"`, `data` là `PhienBanBieuPhiResponse` góc nhìn nhân viên tài chính.
  Hủy phiên bản đang áp dụng của tháng hiện tại làm phiên bản liền trước (nếu có) áp dụng lại cho tháng hiện tại, hoặc khoản trở về chưa cấu hình; đây là chủ ý vì tháng hiện tại chưa bao giờ được tính phí.
- **AC-9**: Ngoài cập nhật của AC-8 bước 5, không có đường ghi nào sửa một dòng `bieu_phi_dich_vu` hay `bac_gia_bieu_phi` đã có; không xóa vật lý dòng nào. Không có endpoint `PUT` hay `DELETE`.

*Service cho tính năng 27*

- **AC-10**: Service công khai `BieuPhiApDungService.choThang(YearMonth thang)` trả `BangGiaThang { thang, Map<KhoanBieuPhi, PhienBanApDung> giaTheoKhoan }`, trong đó `PhienBanApDung { maBieuPhi, khoan, tenBieuPhi, donViTinh, ngayHieuLuc, Long donGia, List<BacGia> bacGia }` và `BacGia { thuTu, long tuMuc, Integer denMuc, long donGia }`. Map chỉ chứa khoản đã cấu hình cho `thang` (phiên bản áp dụng cho tháng đó); khoản chưa cấu hình vắng mặt. Đọc bằng tối đa hai câu SQL. Không nhận `PhamViTruyCap` (giá chung cả khu), không giới hạn `thang`. `GET /service-tariffs` dựng `dangApDung` bằng cùng truy vấn phiên bản áp dụng, nên API và tính năng 27 thấy cùng một giá.

*Nhật ký, dữ liệu mẫu, hợp đồng API*

- **AC-11**: Mỗi thao tác ghi thành công ghi đúng một dòng nhật ký qua `NhatKyService.ghi` với `maNguoiThucHien = PhamViTruyCap.maNguoiDung()` và đối tượng `DoiTuongTacDong.bieuPhi(maBieuPhi)` (`"BieuPhi:BP..."`): `BIEUPHI_BAN_HANH` (`"Ban hành biểu phí dịch vụ"`) cho AC-5, `BIEUPHI_HUY` (`"Hủy biểu phí dịch vụ"`) cho AC-8. Chi tiết là record `ChiTietBieuPhi { khoan, thangHieuLuc, donGia, bacGia, canCu, lyDo }` (trường `null` ẩn khỏi JSON; `bacGia` là danh sách `{ denMuc, donGia }`): khi ban hành ghi `khoan`, `thangHieuLuc`, `donGia` hoặc `bacGia`, `canCu`; khi hủy chỉ ghi `khoan`, `thangHieuLuc`, `lyDo`. `canCu` và `lyDo` là văn bản nghiệp vụ, được phép vào nhật ký như `lyDo` của spec 0016. Nhật ký ghi trong cùng transaction với thao tác. Request thất bại không ghi nhật ký.
- **AC-12**: `R__seed_08_bieu_phi.sql` (chỉ nạp khi bật profile `seed`, chạy lại an toàn bằng `NOT EXISTS` trên khóa (`loai_dich_vu`, `loai_phuong_tien IS NOT DISTINCT FROM`, `ngay_hieu_luc`, `trang_thai_hieu_luc`) vì `ma_bieu_phi` sinh từ sequence; dòng bậc tra mã phiên bản theo cùng khóa đó và cũng chèn kèm `NOT EXISTS` trên (`ma_bieu_phi`, `thu_tu`), nên chạy lại không thêm bậc), người ban hành là kế toán seed (`0900000004`), `can_cu` của mọi dòng ghi rõ `"Dữ liệu mẫu"`, giá là số mô phỏng, không phải giá chính thức:
  - Hiệu lực `2026-01-01` (không muộn hơn kỳ chỉ số mẫu sớm nhất), đủ bảy khoản: phí quản lý 8.000 đ/m²; ô tô 1.200.000; xe máy 100.000; xe máy điện 100.000; xe đạp 0; điện sáu bậc (ngưỡng 50, 100, 200, 300, 400, không giới hạn; giá 1.900, 2.000, 2.300, 2.900, 3.250, 3.350); nước bốn bậc (ngưỡng 10, 20, 30, không giới hạn; giá 9.000, 11.000, 17.000, 29.000).
  - Hiệu lực `2027-01-01`: phí quản lý 9.000 đ/m² `'Đã ban hành'` (để demo giá sắp áp dụng).
  - Hiệu lực `2027-02-01`: phí gửi xe máy 120.000 `'Đã hủy'`, `ly_do_huy` `"Nhập nhầm tháng (dữ liệu mẫu)"`, `huy_luc` `2026-11-25 10:00:00+07`, `ma_ke_toan_huy` là kế toán seed (để demo lịch sử; `huy_luc` trước ngày hiệu lực là chủ ý, vì bản bị hủy trước khi tới hiệu lực).
  - Mọi dòng ghi `ban_hanh_luc` cố định, không dựa vào `DEFAULT now()`: `2025-12-20 09:00:00+07` cho các bản `2026-01-01`, `2026-11-20 09:00:00+07` cho hai bản `2027`.
  - `mvnw verify` sinh lại `docs/api/openapi.json` có bốn endpoint của spec này; `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest` xanh.

*Giao diện*

- **AC-13**: `muc-chuc-nang.ts`: dòng `/bieu-phi` đổi `vaiTro` thành `["BAN_QUAN_LY", "BAN_QUAN_TRI", "KE_TOAN", "CU_DAN"]`, bật `sanSang`, thêm `moTa` `"Đơn giá phí quản lý, gửi xe, điện, nước đang và sắp áp dụng"` và icon; thêm dòng `/bieu-phi/ban-hanh` (`"Ban hành biểu phí"`, chỉ `KE_TOAN`, `sanSang: true`, `moTa` `"Ban hành giá mới cho một khoản phí từ một tháng"`). Trang `/bieu-phi` hiện bảy khoản theo ba nhóm (Phí quản lý; Phí gửi xe dạng bảng bốn loại xe; Điện và Nước kèm bảng bậc `Bậc | Từ | Đến | Đơn giá`). Mỗi khoản hiện giá đang áp dụng với tháng bắt đầu, căn cứ khi có, và danh sách giá sắp áp dụng (nhãn `"Từ MM/yyyy"`); khoản chưa cấu hình hiện `"Chưa cấu hình"`, với kế toán kèm câu `"Khoản này chưa có giá, kỳ tính phí sẽ thiếu khoản này"`. Tiền in kiểu Việt Nam (`1.200.000 đ`) kèm hậu tố đơn vị suy từ `khoan` (không từ `donViTinh`): phí quản lý `đ/m²/tháng`, gửi xe `đ/xe/tháng`, điện `đ/kWh`, nước `đ/m³`. Bảng bậc: cột `Từ` in `tuMuc` với chú thích cột `"trên mức"`, cột `Đến` in `denMuc` hoặc `"Trở lên"` ở bậc cuối; giá phẳng (một bậc) hiện một dòng `"Mọi mức"`. Icon của mục là `Receipt` (lucide). Có `Skeleton`, `QueryErrorState` có nút Thử lại.
- **AC-14**: Với `KE_TOAN`: nút `"Ban hành biểu phí"` mở `/bieu-phi/ban-hanh`; mỗi khoản có liên kết `"Đổi giá"` mở trang đó với `?khoan=<hằng>` đã chọn sẵn; phiên bản có `coTheHuy` có nút `"Hủy"` mở hộp thoại xác nhận với ô lý do bắt buộc. Với `KE_TOAN` và `BAN_QUAN_LY`: tab `"Lịch sử ban hành"` trên `/bieu-phi` (trạng thái nằm trên URL: `tab=lich-su`, `khoan=<hằng>`, `page`; cỡ trang mặc định của `TrangYeuCau`). Hộp thoại hủy nhận 409 `BIEUPHI_DA_HUY` hoặc `BIEUPHI_DA_KHOA` thì đóng, báo câu lỗi bằng `toast` và tải lại danh mục cùng lịch sử. Tab lịch sử liệt kê kết quả của AC-4 với nhãn trạng thái dạng `Badge`, người ban hành, thời điểm (`dd/MM/yyyy HH:mm` giờ `Asia/Ho_Chi_Minh`), lý do hủy. BQT và cư dân không thấy tab, nút hay liên kết nào ở trên.
- **AC-15**: Trang `/bieu-phi/ban-hanh`: ô chọn khoản (bảy khoản), ô chọn tháng (`Input type="month"` như `bo-loc-tong-hop.tsx`; trình duyệt không có bộ chọn tháng thì vẫn gõ được `YYYY-MM` và server là nơi chặn cuối; `min` là `thangHienTai` lấy từ `GET /service-tariffs`, không từ giờ máy, `max` là 24 tháng sau, mặc định là `thangHienTai` cộng 1 tháng), ô đơn giá với khoản kiểu đơn giá, hoặc trình nhập bậc với điện và nước (thêm, bớt bậc, tối đa 10, bậc cuối không có ô ngưỡng, `Từ` của mỗi bậc hiện tự động), ô căn cứ không bắt buộc. Khi chọn khoản, đơn giá hoặc bậc được điền sẵn từ phiên bản mới nhất của khoản đó (bản cuối của `sapApDung` nếu có, không thì `dangApDung`, không có cả hai thì để trống). Khi `GET /service-tariffs` chưa tải xong hoặc lỗi, form khóa nút gửi và hiện trạng thái tải hoặc `QueryErrorState`. Mục `errors` của 400, 409 `BIEUPHI_TRUNG_THANG` và 422 `BIEUPHI_THANG_DA_QUA` gắn vào đúng ô (kể cả `bacGia[i].denMuc`, `bacGia[i].donGia`) qua `aria-describedby`; thành công thì invalidate truy vấn biểu phí, báo `toast` và quay về `/bieu-phi`. Mọi mã `BIEUPHI_...` có câu tiếng Việt trong `frontend/src/lib/api/error-messages.ts`; giao diện xử lý theo `errorCode`. Cả hai trang dùng được bằng bàn phím, focus nhìn thấy được, mọi ô có nhãn, đạt WCAG AA.

## Decision

**Chosen option**: Option 2: dòng thời gian phiên bản theo từng khoản, ngày hiệu lực đầu tháng, bậc ở bảng con, trạng thái hiển thị tính lúc đọc.

Mỗi lần ban hành chèn một phiên bản bất biến cho đúng một trong bảy khoản cố định; phiên bản áp dụng cho một tháng là bản `'Đã ban hành'` mới nhất có ngày hiệu lực không muộn hơn ngày 1 của tháng đó; ranh giới khóa là tháng hiện tại, trùng với ranh giới tính phí của spec 0020. Code nằm trong phân hệ mới `bieuphi`.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

Bảng `bieu_phi_dich_vu` sau `V26` (`*` là cột mới hoặc đổi):

| Cột | Kiểu | Null | Ràng buộc |
|---|---|---|---|
| `ma_bieu_phi` | VARCHAR(30) | không | PK, `'BP'` cộng 8 chữ số từ `seq_bieu_phi_dich_vu` |
| `ma_ke_toan_cau_hinh` | VARCHAR(30) | không | FK `ke_toan`, `idx_bieu_phi_dich_vu_ma_ke_toan_cau_hinh`; người ban hành |
| `ten_bieu_phi` | VARCHAR(150) `vi-VN-x-icu` | không | tên khoản từ `KhoanBieuPhi` |
| `loai_dich_vu` * | VARCHAR(50) | không | `chk_bieu_phi_loai_dich_vu` (4 giá trị) |
| `loai_phuong_tien` * | VARCHAR(40) | có | `chk_bieu_phi_loai_phuong_tien`; có khi và chỉ khi `'Gửi xe'` |
| `don_gia_dinh_muc` * | NUMERIC(15,2) | có | `chk_bieu_phi_don_gia`; `NULL` khi và chỉ khi điện, nước |
| `don_vi_tinh` * | VARCHAR(30) | không | `chk_bieu_phi_don_vi_tinh` theo loại |
| `ngay_hieu_luc` * | DATE | không | `chk_bieu_phi_ngay_dau_thang` |
| `trang_thai_hieu_luc` * | VARCHAR(30) | không | `chk_bieu_phi_trang_thai` (`'Đã ban hành'`, `'Đã hủy'`) |
| `can_cu` * | VARCHAR(500) | có | |
| `ban_hanh_luc` * | TIMESTAMPTZ | không | ứng dụng ghi từ `Clock` |
| `ly_do_huy` *, `huy_luc` *, `ma_ke_toan_huy` * | VARCHAR(500), TIMESTAMPTZ, VARCHAR(30) | có | `chk_bieu_phi_huy` (đủ cả ba khi và chỉ khi `'Đã hủy'`); FK `fk_bieu_phi_ke_toan_huy`, index |

Unique index một phần `uq_bieu_phi_khoan_ngay (loai_dich_vu, loai_phuong_tien, ngay_hieu_luc) NULLS NOT DISTINCT WHERE trang_thai_hieu_luc = 'Đã ban hành'`; index này cũng phục vụ truy vấn phiên bản áp dụng.

Bảng mới `bac_gia_bieu_phi`:

| Cột | Kiểu | Null | Ràng buộc |
|---|---|---|---|
| `ma_bieu_phi` | VARCHAR(30) | không | PK ghép, FK `bieu_phi_dich_vu` `ON DELETE RESTRICT` |
| `thu_tu` | SMALLINT | không | PK ghép, 1 đến 10 |
| `den_muc` | INTEGER | có | 1 đến 100.000; `NULL` chỉ ở bậc cuối (kiểm ở ứng dụng) |
| `don_gia` | NUMERIC(15,2) | không | 0 đến 10.000.000, số nguyên |

Quan hệ: `ke_toan` 1:N `bieu_phi_dich_vu` theo vai người ban hành và theo vai người hủy; `bieu_phi_dich_vu` 1:N `bac_gia_bieu_phi` (chỉ điện, nước; 1 đến 10 bậc); `bieu_phi_dich_vu` 1:N `chi_tiet_khoan_phi` (có từ `V3`, tính năng 27 dùng). Không xóa vật lý.

### State transitions

```
Ban hành (kế toán) ──► Đã ban hành
Đã ban hành ── hủy (kế toán, ngay_hieu_luc >= ngày 1 tháng hiện tại) ──► Đã hủy (cuối)
```

Nhãn hiển thị của một dòng `'Đã ban hành'` đi theo thời gian, không cần job: `Sắp áp dụng` (ngày hiệu lực sau hôm nay) rồi `Đang áp dụng` (là bản áp dụng cho tháng hiện tại) rồi `Hết hiệu lực` (mọi trường hợp còn lại, đúng như định nghĩa nhãn ở phần thuật ngữ).

### Kiến trúc phân hệ và ranh giới phụ thuộc

- `bieuphi` (mới, package `vn.edu.hust.chungcu.bieuphi`):
  - `controller`: `BieuPhiController` (bốn endpoint, mỗi handler một `@ChoPhep`).
  - `dto`: `KhoanBieuPhi` (enum công khai), `DanhMucBieuPhiResponse`, `KhoanBieuPhiResponse`, `PhienBanBieuPhiResponse`, `BacGiaResponse`, `BanHanhBieuPhiRequest`, `HuyBieuPhiRequest`, và `BangGiaThang`, `PhienBanApDung`, `BacGia` cho tính năng 27.
  - `repository`: `BieuPhiQuery` (phiên bản áp dụng cho một ngày theo khoản, phiên bản sắp áp dụng, lịch sử phân trang, bậc theo lô mã, khóa dòng), `BieuPhiGhi` (chèn phiên bản `RETURNING ma_bieu_phi`, chèn bậc, cập nhật hủy), viết bằng `JdbcClient` như `phuongtien`.
  - `service`: `TraCuuBieuPhiService` (AC-3, AC-4), `BieuPhiApDungService` (công khai, AC-10), `BanHanhBieuPhiService` (AC-5, AC-7), `HuyBieuPhiService` (AC-8), `NhapLieuBieuPhi` (kiểm 400 của AC-6 và AC-8), `HienThiBieuPhi` (nhãn trạng thái, `coTheHuy`, lọc theo góc nhìn), `BieuPhiErrorCodes`, `BieuPhiLoi`, `ChiTietBieuPhi`.
- Phụ thuộc một chiều: `bieuphi` gọi `auth.CuTruDinhDanhService` (thêm `maKeToanCua(maNguoiDung)` và `hoTenKeToanTheoMa(Collection<String>)`, đọc bảng `ke_toan` theo mẫu `maNvbqlCua`, `hoTenNvbqlTheoMa`) và `nhatky.NhatKyService`. `bieuphi` không đọc bảng của phân hệ khác; tính năng 27 không đọc `bieu_phi_dich_vu` hay `bac_gia_bieu_phi` trực tiếp.
- `nhatky`: `LoaiThaoTac` thêm hai mã của AC-11; `DoiTuongTacDong` thêm `bieuPhi(maBieuPhi)`.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/service-tariffs` (UC04-01) | GET | không | 200, `DanhMucBieuPhiResponse` (7 khoản, đang và sắp áp dụng) | `@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, CU_DAN })` | không có lỗi nghiệp vụ |
| `/api/v1/service-tariffs/history` | GET | `khoan`, `page`, `size` (opt) | 200, `PageResponse<PhienBanBieuPhiResponse>` | `@ChoPhep({ BAN_QUAN_LY, KE_TOAN })` | 400 |
| `/api/v1/service-tariffs` (UC04-02) | POST | `khoan`, `thangHieuLuc` (req); `donGia` hoặc `bacGia[] { denMuc?, donGia }` theo kiểu giá; `canCu` (opt) | 201, `PhienBanBieuPhiResponse` | `@ChoPhep(KE_TOAN)` | 400 `VALIDATION_FAILED`, 403, 409 `BIEUPHI_TRUNG_THANG`, 422 `BIEUPHI_THANG_DA_QUA` |
| `/api/v1/service-tariffs/{tariffId}/cancel` | POST | `tariffId` path; `lyDo` (req) | 200, `PhienBanBieuPhiResponse` | `@ChoPhep(KE_TOAN)` | 400, 403, 404, 409 `BIEUPHI_DA_HUY` / `BIEUPHI_DA_KHOA` |

### Value sourcing

| Action | Value produced / displayed | Source |
|---|---|---|
| Mọi luồng | `homNay`, `thangHienTai`, `bayGio` | bean `Clock` (`app.timezone`) |
| Ban hành | `ma_bieu_phi` | `seq_bieu_phi_dich_vu` qua `INSERT ... RETURNING ma_bieu_phi` |
| Ban hành | `loai_dich_vu`, `loai_phuong_tien`, `ten_bieu_phi`, `don_vi_tinh` | `KhoanBieuPhi` từ input `khoan` |
| Ban hành | `ngay_hieu_luc` | input `thangHieuLuc`, `.atDay(1)` |
| Ban hành | `don_gia_dinh_muc`, `bac_gia_bieu_phi.*` | input `donGia`, `bacGia`; `thu_tu` là vị trí trong mảng cộng 1 |
| Ban hành | `ma_ke_toan_cau_hinh` | `CuTruDinhDanhService.maKeToanCua(phamVi.maNguoiDung())` |
| Ban hành | bản trùng cùng khoản cùng tháng | `BieuPhiQuery`, chốt chặn cuối `uq_bieu_phi_khoan_ngay` |
| Hủy | `ly_do_huy`, `huy_luc`, `ma_ke_toan_huy` | input `lyDo`; `bayGio`; `maKeToanCua` |
| Hủy | cho phép hủy | `trang_thai_hieu_luc` và `ngay_hieu_luc` đọc dưới khóa, so với `thangHienTai` |
| Xem danh mục | `dangApDung` | truy vấn phiên bản áp dụng tại `thangHienTai.atDay(1)`, dùng chung với `BieuPhiApDungService` |
| Xem danh mục | `sapApDung` | dòng `'Đã ban hành'` có `ngay_hieu_luc > homNay` |
| Xem danh mục, lịch sử | `trangThai` (nhãn), `coTheHuy` | `HienThiBieuPhi` từ `trang_thai_hieu_luc`, `ngay_hieu_luc`, mã phiên bản áp dụng của khoản, `thangHienTai`, vai trò người gọi |
| Xem danh mục, lịch sử | `tuMuc` của bậc | `den_muc` của bậc liền trước, 0 cho bậc 1 |
| Xem danh mục, lịch sử | `hoTenNguoiBanHanh`, `hoTenNguoiHuy` | `CuTruDinhDanhService.hoTenKeToanTheoMa` gom một lần; `null` ngoài góc nhìn nhân viên tài chính |
| Xem danh mục | góc nhìn | `PhamViTruyCap.vaiTro()` |
| Tính năng 27 | giá áp dụng cho kỳ | `BieuPhiApDungService.choThang(YearMonth)` |
| UI ban hành | tháng nhỏ nhất chọn được | `thangHienTai` của `GET /service-tariffs` |
| UI ban hành | bậc điền sẵn | `dangApDung.bacGia` của khoản đã chọn |
| UI | nhãn tiền, đơn vị | `donGia`, `bacGia[].donGia`, `donViTinh`; định dạng `vi-VN` ở frontend |

### Key invariants

- Mỗi khoản có tối đa một phiên bản `'Đã ban hành'` cho mỗi ngày hiệu lực (mức service và `uq_bieu_phi_khoan_ngay`), nên mỗi tháng có tối đa một phiên bản áp dụng cho mỗi khoản.
- Ngày hiệu lực luôn là ngày 1 của tháng (`chk_bieu_phi_ngay_dau_thang`); tháng hiệu lực của bản mới không sớm hơn tháng hiện tại lúc ban hành.
- Phiên bản có `ngay_hieu_luc` trước ngày 1 tháng hiện tại không bao giờ đổi hay bị hủy. Cùng với luật của spec 0020 (chỉ tính phí cho kỳ trước tháng hiện tại), giá của mọi kỳ đã hoặc có thể đã tính phí là cố định.
- Khoản kiểu đơn giá có `don_gia_dinh_muc` và không có dòng bậc; điện, nước có `don_gia_dinh_muc IS NULL` và 1 đến 10 bậc `thu_tu` liên tiếp từ 1, `den_muc` tăng ngặt, chỉ bậc cuối `NULL` (mức DB cho phần đầu, mức ứng dụng cho bậc; phiên bản và bậc ghi trong cùng một transaction).
- Mọi giá là số nguyên đồng từ 0 đến 10.000.000.
- Không xóa vật lý; chỉ đường hủy được cập nhật một dòng đã có.

### Security model

- Đọc danh mục: `BAN_QUAN_LY`, `BAN_QUAN_TRI`, `KE_TOAN`, `CU_DAN`, không giới hạn theo tòa hay căn (giá chung cả khu, không phải dữ liệu cá nhân). BQT và cư dân không thấy tên, mã nhân viên, lý do hủy hay bản đã hủy.
- Đọc lịch sử: `BAN_QUAN_LY`, `KE_TOAN`.
- Ghi (ban hành, hủy): chỉ `KE_TOAN` còn dòng `ke_toan`. Không có quyền theo tòa cho thao tác này (kế toán phụ trách toàn khu theo spec 0022).
- Nhật ký kiểm toán bắt buộc cho mọi lần ban hành và hủy vì đây là dữ liệu tiền (AC-11); chi tiết chỉ chứa trường nghiệp vụ, không có dữ liệu cá nhân.

### Configuration required

Không thêm biến môi trường hay thuộc tính cấu hình. Các giới hạn (10 bậc, 10.000.000 đồng, ngưỡng 100.000, 24 tháng, 500 ký tự) là hằng số trong `NhapLieuBieuPhi`.

### Hợp đồng cho tính năng 27 (tính thông báo phí kỳ)

Spec của tính năng 27 quyết định cách làm; spec này chỉ đặt ranh giới:
1. Lấy giá chỉ qua `BieuPhiApDungService.choThang(K)` cho kỳ `K`; chỉ tính phí cho kỳ trước tháng hiện tại (spec 0020), nên mọi phiên bản tính năng 27 dùng đều đã bị khóa hủy.
2. Mỗi dòng `chi_tiet_khoan_phi` lưu `ma_bieu_phi` của phiên bản đã dùng; `don_gia_ap_dung` và `thanh_tien` được chép lại lúc tính, không đọc lại từ biểu phí.
3. Điện, nước tính lũy tiến theo `BacGia` với lượng của căn trong kỳ. Một bậc một dòng chi tiết hay một dòng với đơn giá bình quân là quyết định của tính năng 27 (bảng `chi_tiet_khoan_phi` hiện có `ma_ban_ghi_chi_so UNIQUE`, nên nhiều dòng cho một bản ghi cần đổi schema).
4. Khoản vắng trong `BangGiaThang` (chưa cấu hình) được xử lý ra sao (chặn cả kỳ, bỏ qua, báo căn thiếu dữ liệu) là quyết định của tính năng 27. Xe đạp giá 0 là có cấu hình, khác với chưa cấu hình.
5. Phí gửi xe tra theo `loai_phuong_tien` của xe, đúng bốn giá trị của `chk_phuongtien_loai`; phí quản lý nhân với `can_ho.dien_tich`.

### Critical test scenarios

- Happy path (integration): kế toán ban hành phí xe máy tháng sau 120.000 nhận 201; ban hành điện ba bậc tháng hiện tại nhận 201 và `GET /service-tariffs` thấy bản đó là `dangApDung` của `DIEN` với `tuMuc` đúng; bản tháng sau nằm trong `sapApDung`; `choThang` cho tháng trước, tháng này, tháng sau trả đúng phiên bản; có đủ nhật ký, verifies **AC-3**, **AC-5**, **AC-10**, **AC-11**
- Failure case (kiểm nhập): mỗi câu lỗi của AC-6 có một ca (body không phải object; đơn giá chuỗi, `5.5`, `5.0`, `1e3`, `1e400`, âm, quá trần; JSON trả `8000` không phải `8000.00`; điện có `donGia`; phí quản lý có `bacGia`; ngưỡng không tăng; bậc cuối có ngưỡng; 11 bậc; tháng sai định dạng; quá 24 tháng; căn cứ 501 ký tự), thứ tự mục `errors` đúng; tháng trước nhận 422 `BIEUPHI_THANG_DA_QUA`, verifies **AC-5**, **AC-6**
- Failure case (trùng và chạy song song): ban hành trùng khoản trùng tháng nhận 409; hủy bản đó rồi ban hành lại nhận 201; hai luồng `CountDownLatch` cùng khoản cùng tháng cho đúng một 201 và một 409 và không còn dòng bậc mồ côi, verifies **AC-7**, **AC-2**
- Failure case (hủy): hủy bản tháng hiện tại nhận 200 và bản liền trước thành `dangApDung`; hủy bản tháng trước nhận 409 `BIEUPHI_DA_KHOA`; hủy lần hai nhận 409 `BIEUPHI_DA_HUY`; thiếu lý do nhận 400; mã lạ nhận 404; đổi `Clock` sang tháng sau thì bản vừa hủy được trước đó trở thành không hủy được, verifies **AC-8**, **AC-9**
- Schema: chèn SQL tay vi phạm từng CHECK của AC-1, AC-2 bị từ chối; `NULLS NOT DISTINCT` chặn hai bản phí quản lý cùng ngày, verifies **AC-1**, **AC-2**
- Auth/permission: BQT và cư dân xem danh mục được nhưng các trường người thực hiện là `null` và không thấy bản đã hủy; BQT, cư dân gọi lịch sử nhận 403; BQL, BQT, cư dân, kỹ thuật, bảo vệ, Admin gọi `POST` nhận 403; kỹ thuật, bảo vệ, Admin gọi `GET` danh mục nhận 403, verifies **AC-3**, **AC-4**, **AC-5**, **AC-8**
- Đọc: số câu SQL của `GET /service-tariffs` không đổi khi số phiên bản tăng gấp đôi; lịch sử lọc theo khoản và phân trang đúng thứ tự, verifies **AC-3**, **AC-4**
- Seed (`SeedTestcontainersConfiguration`, không so nhãn trạng thái với giờ thật): `choThang(2026-06)` có đủ bảy khoản với đúng giá mẫu; `choThang(2027-01)` cho phí quản lý 9.000; có đúng một dòng `'Đã hủy'` đủ ba cột hủy; mọi dòng có `ban_hanh_luc` cố định; chạy lại seed không thêm dòng, verifies **AC-12**
- UI (Vitest + Testing Library): trang `/bieu-phi` hiện đúng ba nhóm, bảng bậc, `"Chưa cấu hình"`; kế toán thấy nút ban hành, `"Đổi giá"`, `"Hủy"` theo `coTheHuy`, tab lịch sử; BQL thấy tab lịch sử nhưng không thấy nút; cư dân, BQT chỉ thấy danh mục; form ban hành đổi giữa ô đơn giá và trình nhập bậc theo khoản, `min` của ô tháng lấy từ API, lỗi `bacGia[1].denMuc` gắn đúng ô, verifies **AC-13**, **AC-14**, **AC-15**

## Build plan

Thứ tự theo Tracer Bullet và quy trình năm bước của scope (backend trước, frontend sau). Nhánh `feat/taichinh` (UC04), phạm vi commit `feat(bieuphi): ...`, một commit khi xong cả backend lẫn frontend.

1. **Backend đường mỏng: V26, ban hành đơn giá và xem danh mục.** Viết `V26__bieu_phi_dich_vu.sql` (cả hai bảng) và cập nhật `SchemaMigrationTest`; tạo package `bieuphi` với `KhoanBieuPhi`, `NhapLieuBieuPhi` (phần đơn giá), `BieuPhiQuery`, `BieuPhiGhi`, `HienThiBieuPhi`, `BieuPhiApDungService`, `TraCuuBieuPhiService` (danh mục), `BanHanhBieuPhiService`; `GET` và `POST /service-tariffs`; thêm `CuTruDinhDanhService.maKeToanCua`, `hoTenKeToanTheoMa`; ánh xạ `uq_bieu_phi_khoan_ngay` qua `LoiCoSoDuLieu`; nhật ký `BIEUPHI_BAN_HANH`, `DoiTuongTacDong.bieuPhi`. Unit test nhập liệu, nhãn trạng thái; integration test ban hành, trùng, chạy song song, đọc theo góc nhìn, `choThang`. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-5**, **AC-7**, **AC-10**, **AC-11**
2. **Backend làm dày: bậc giá, hủy, lịch sử.** Phần bậc của `NhapLieuBieuPhi` và chèn bậc; `HuyBieuPhiService`, `POST /{tariffId}/cancel`, nhật ký `BIEUPHI_HUY`; `GET /service-tariffs/history`. Unit test kiểm bậc; integration test hủy theo ranh giới tháng (đổi `Clock`), lịch sử, quyền. Satisfies **AC-4**, **AC-6**, **AC-8**, **AC-9**, **AC-11**
3. **Backend dữ liệu mẫu và khóa OpenAPI.** Viết `R__seed_08_bieu_phi.sql`; chạy `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, `mvnw verify` để sinh `docs/api/openapi.json`. Satisfies **AC-12**
4. **Frontend đường mỏng: trang `/bieu-phi`.** `pnpm gen:api`; `frontend/src/lib/bieu-phi.ts` (hook truy vấn, định dạng tiền và đơn vị, nhãn khoản); bật dòng `/bieu-phi` trong `muc-chuc-nang.ts`; trang danh mục ba nhóm với `Skeleton`, `QueryErrorState`; test hiển thị theo vai trò. Satisfies **AC-13**
5. **Frontend thao tác và hoàn tất.** Trang `/bieu-phi/ban-hanh` với trình nhập bậc, liên kết `"Đổi giá"`, hộp thoại hủy, tab lịch sử theo URL, câu lỗi `BIEUPHI_...` trong `error-messages.ts`; kiểm bàn phím, focus, WCAG AA; chạy `pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm test`, `pnpm build`. Satisfies **AC-14**, **AC-15**

## Consequences

**Positive**:
- Giá của một kỳ đã qua không bao giờ đổi, nên thông báo phí của tính năng 27 luôn tái lập được từ `ma_bieu_phi` đã lưu.
- Ngày hiệu lực đầu tháng bỏ hẳn bài toán chia tỷ lệ theo ngày ở tính năng 27.
- Nhãn trạng thái tính lúc đọc nên không bao giờ cũ và không cần job lật trạng thái.
- Một service công khai duy nhất cho giá áp dụng; API và tính phí không thể lệch nhau.

**Negative / tradeoffs**:
- Không đổi được giá giữa tháng; giá mới luôn đợi tới ngày 1.
- Nhập nhầm một bản cũ hơn tháng hiện tại thì không sửa được; chỉ ban hành bản đúng từ tháng hiện tại trở đi.
- Kế toán đổi nhiều khoản phải ban hành nhiều lần (mỗi lần một dòng nhật ký); không có khái niệm "đợt" để xem chung.
- Thứ tự và tính liên tục của bậc chỉ kiểm ở ứng dụng; chèn SQL tay vẫn có thể tạo bậc sai.
- Ngưỡng theo căn không công bằng với căn đông người (chấp nhận theo quyết định của nhóm).
- Khi đưa vào dùng thật ở tháng M mà chưa có giá, không ban hành được giá cho tháng trước M; kế toán phải ban hành giá trước khi kỳ tính phí đầu tiên bắt đầu, và kỳ tính phí đầu tiên là M. Không thêm luật ngoại lệ cho việc khởi tạo.

**Neutral**:
- `V26` đổi nghĩa `trang_thai_hieu_luc` của bảng `V3` (chỉ còn `'Đã ban hành'`, `'Đã hủy'`); `'Đang áp dụng'` từ nay chỉ là nhãn hiển thị.
- Thêm hai endpoint ngoài danh sách 80 API (`history`, `cancel`); đặc tả Excel của UC04-01, 02 vẫn là payload mẫu.
- Ma trận chức năng spec 0006 cần cập nhật dòng `/bieu-phi` (thêm BQT, cư dân) và thêm `/bieu-phi/ban-hanh`.

## Follow-up

- [ ] Cập nhật bảng ma trận chức năng trong spec 0006 cho dòng `/bieu-phi` và dòng mới `/bieu-phi/ban-hanh` khi tính năng xong (`/sync`).
- [ ] Tính năng 27 quyết định một bậc một dòng hay đơn giá bình quân, và xử lý khoản chưa cấu hình (xem *Hợp đồng cho tính năng 27*).
- [ ] Báo cư dân khi có giá mới: để tính năng 29 hoặc UC10 quyết định kênh báo.
- [ ] Đặc tả Excel của `API-UC04-01`, `02` dùng payload mẫu chung; cập nhật nếu nhóm cần nộp tài liệu khớp code (thêm `history`, `cancel`).
