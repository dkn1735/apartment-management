# 0036. Tùy chọn nhận cảnh báo IP của Quản trị viên: hai công tắc trên hồ sơ, thêm thư "đã bị chặn"

**Date**: 2026-12-10
**Status**: Accepted

## Summary

Mỗi Quản trị viên tự bật hoặc tắt hai loại thư cảnh báo IP của mình trên trang `/ho-so`: thư "sắp bị chặn" đã có của spec 0035 (mặc định bật) và thư mới "đã bị chặn", gửi khi một IP thật sự bị chặn (mặc định tắt). Lựa chọn nằm trong hai cột mới của bảng `quan_tri_vien`, chỉ chính mình đổi được, mỗi lần đổi ghi nhật ký kiểm toán. Nếu bạn là người cuối cùng còn nhận thư "sắp bị chặn" mà định tắt, giao diện hỏi xác nhận trước. Thư "đã bị chặn" có trần riêng 10 thư mỗi giờ, nên mọi luật của 0035 (chống gửi lặp, trần 10 mỗi giờ) giữ nguyên.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn tắt thư "sắp bị chặn" khi tôi không trực việc này, để hộp thư của tôi không nhận thứ tôi sẽ không xử lý.
- Là Quản trị viên, tôi muốn bật thêm thư khi một IP thật sự bị chặn, để kịp gỡ chặn (spec 0032) cho mạng tin cậy mà không phải canh trang `/chan-ip`.
- Là Quản trị viên, tôi muốn được nhắc khi mình là người cuối còn nhận cảnh báo, để không vô tình làm cả hệ thống mất lớp cảnh báo này.

**Thuật ngữ dùng trong spec**:
- **Mức cảnh báo** (`MucCanhBaoIp`): `SAP_CHAN` (thư của 0035, khi IP chạm 75% ngưỡng) và `DA_CHAN` (thư mới, khi IP bị chặn ở lượt thứ N).
- **Hai công tắc**: `nhanSapChan` (cột `nhan_canh_bao_sap_chan`) và `nhanDaChan` (cột `nhan_canh_bao_da_chan`), mỗi công tắc áp cho cả hai loại `DANG_NHAP` và `QUEN_MAT_KHAU`.
- **Người nhận của một mức**: Quản trị viên đang hoạt động, email khác rỗng, và công tắc của mức đó đang bật.
- **Loại**, **N**, **T**, **khóa IP**, **đợt đếm**: theo spec 0033 và 0035.

**Acceptance criteria**:

- **AC-1**: Migration `V34` thêm vào `quan_tri_vien` hai cột `nhan_canh_bao_sap_chan BOOLEAN NOT NULL DEFAULT true` và `nhan_canh_bao_da_chan BOOLEAN NOT NULL DEFAULT false`. Mọi Quản trị viên có sẵn và mọi dòng `quan_tri_vien` tạo sau này (kể cả gán lại vai trò sau khi gỡ) nhận giá trị mặc định này. Khi chưa ai đổi tùy chọn, người nhận thư "sắp bị chặn" giống hệt 0035 và không ai nhận thư "đã bị chặn".
- **AC-2**: `GET /api/v1/auth/profile/ip-alerts`, `@ChoPhep(QUAN_TRI_VIEN)`, trả về của chính người đang đăng nhập `{ nhanSapChan, nhanDaChan, toiLaNguoiNhanSapChan, toiLaNguoiNhanDaChan, soNguoiKhacNhanSapChan, soNguoiKhacNhanDaChan }`. `toiLaNguoiNhan...` cho biết chính người gọi có đang là người nhận của mức đó không (công tắc bật, đang hoạt động, email khác rỗng; cùng điều kiện với `emailQuanTriVienNhan`). Hai số đếm là số người nhận của mức đó (định nghĩa ở Thuật ngữ) không tính chính người gọi. Chưa đăng nhập thì 401 (frontend để hàm `api` dùng chung tự làm mới phiên), vai trò khác thì 403 theo cơ chế `@ChoPhep` có sẵn. Người gọi không còn dòng `quan_tri_vien` (vai trò bị gỡ trong khi token còn hạn, vì `@ChoPhep` đọc vai trò từ token) thì 403 `FORBIDDEN`.
- **AC-3**: `PUT /api/v1/auth/profile/ip-alerts`, `@ChoPhep(QUAN_TRI_VIEN)`, body `{ nhanSapChan: boolean, nhanDaChan: boolean }`, cả hai bắt buộc (thiếu hoặc `null` thì 400 `VALIDATION_FAILED` theo spec 0001). Chỉ cập nhật dòng `quan_tri_vien` của người gọi (mã lấy từ phiên, endpoint không nhận mã người dùng nào). Trả 200 cùng dạng với AC-2 sau cập nhật. Không có dòng `quan_tri_vien` của người gọi lúc ghi (vai trò vừa bị gỡ) thì 403 `FORBIDDEN`. Gửi lại đúng giá trị đang có thì trả 200, không cập nhật, không ghi nhật ký.
- **AC-4**: Khi ít nhất một công tắc thật sự đổi, service gọi `nhatKy.ghi(...)` bên trong `@Transactional` của mình (theo mẫu `GoChanIpService`) với loại mới `AUTH_DOI_TUY_CHON_CANH_BAO_IP` (nhãn "Đổi tùy chọn nhận cảnh báo IP"): người thực hiện là người gọi, đối tượng `DoiTuongTacDong.nguoiDung(maNguoiDung)`, chi tiết `{ truoc: { nhanSapChan, nhanDaChan }, sau: { nhanSapChan, nhanDaChan } }`. Như mọi nhật ký khác, `NhatKyService` ghi dòng này sau commit trong transaction riêng và chỉ log khi ghi hỏng; thay đổi tùy chọn không bị hoàn vì nhật ký hỏng. Giá trị `truoc` đọc bằng `SELECT ... FOR UPDATE`, nên hai request song song của cùng người thấy giá trị `truoc` đúng. Log INFO `Đổi tùy chọn cảnh báo IP: maNguoiDung={}, nhanSapChan={}, nhanDaChan={}`. Thêm log WARN `Không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn sau khi {maNguoiDung} tắt` khi `nhanSapChan` đổi từ true sang false mà sau `UPDATE`, trong cùng transaction, số người nhận mức `SAP_CHAN` bằng 0 (lớp dấu vết này không phụ thuộc nhật ký kiểm toán).
- **AC-5**: Thư "sắp bị chặn" của 0035 chỉ tới người nhận của mức `SAP_CHAN`, đọc trong transaction xét cảnh báo (nên lựa chọn đã commit có hiệu lực ngay ở cảnh báo kế tiếp). Mọi luật khác của 0035 giữ nguyên: đánh dấu đợt bằng `canh_bao_luc`, trần 10 trong 60 phút (nay chỉ đếm dòng lịch sử `muc = 'SAP_CHAN'`), không có người nhận thì vẫn đánh dấu, vẫn chèn lịch sử (tính vào trần) và log WARN như 0035 AC-6.
- **AC-6**: Thư "đã bị chặn", điểm kích hoạt:
  - Đăng nhập: khi `DangNhapService.loi(...)` đi nhánh `LuotCuoi` (lượt thứ N kết thúc thất bại nên IP bị chặn thật), sau `ghiChanIp`, gọi `canhBaoIp.xet(DANG_NHAP, khoaIp, luotIp, now)` rồi trả 429 như cũ. Lượt thứ N mà mật khẩu khớp (đã `hoanLuot`, kể cả nhánh 403 `TAI_KHOAN_KHOA`) không đi qua `loi(...)` nên không có thư.
    Lời gọi `xet` hiện có (sau khối `if (LuotCuoi)`, cho lượt thường) giữ nguyên chỗ; chỉ thêm một lời gọi bên trong khối `LuotCuoi`, trước `return GioiHanIpDangNhap.biChan(...)`.
  - Quên mật khẩu: lời gọi `xet` có sẵn ở cuối `QuenMatKhauService.yeuCau` nay xử lý cả `LuotCuoi` (sau khi luồng 0010 chạy xong, như 0035 AC-2). Luồng 0010 ném lỗi (ví dụ 500) thì IP vẫn bị chặn, dòng `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` vẫn có, nhưng không có thư "đã bị chặn"; đây là hành vi chấp nhận, cùng luật với 0035 AC-2, không dùng `finally`.
  - `CanhBaoIpService.xet` kiểm theo thứ tự: (1) `khoaIp` là `KhoaIp.KHONG_RO` thì trả về; (2) lượt là `LuotCuoi` thì đi đường "đã bị chặn" với `chanDen = LuotCuoi.khoaDen()`, bỏ qua `soLanMoi` và `chuaCanhBao` (vô nghĩa ở lượt này); (3) lượt không phải `LuotThuong` (tức `DangKhoa`) thì trả về; (4) còn lại là các bộ lọc `chuaCanhBao` và `sapBiChan` của 0035, không đổi.
  - Điều này sửa hai câu của 0035: AC-1 ("không chạy ở nhánh `LuotCuoi`") và AC-2 ("không xét ở lượt thứ N") nay chỉ đúng cho mức `SAP_CHAN`.
- **AC-7**: Mỗi lần đặt chặn có nhiều nhất một thư "đã bị chặn" cho mỗi người nhận. Câu giữ lượt chỉ trả `vuaKhoa` cho đúng một request khi chuyển sang chặn, nên không cần cột dấu mới. Gỡ chặn (0032) rồi IP bị chặn lại thì có thư mới.
- **AC-8**: Đường "đã bị chặn" chạy trong `CanhBaoIpGhi.xepGuiDaChan(loai, khoaIp, chanDen, now)` mang `@Transactional(propagation = REQUIRES_NEW)`, theo thứ tự:
  1. Đọc người nhận của mức `DA_CHAN` (trước khi lấy khóa trần; một `PUT` commit ngay sau câu đọc này chỉ có hiệu lực từ cảnh báo kế tiếp, đúng bất biến "lúc transaction xét chạy"). Rỗng thì trả về: không chèn lịch sử, không tính vào trần, log DEBUG (không WARN, vì tắt là mặc định).
  2. Lấy khóa trần `pg_advisory_xact_lock(KHOA_CANH_BAO_IP)` (cùng khóa với 0035), đếm dòng `canh_bao_ip_da_gui` có `muc = 'DA_CHAN'` và `gui_luc > now − 60 phút`. Từ 10 trở lên thì log WARN `Bỏ cảnh báo IP đã bị chặn vì vượt trần: loai={}, khoaIp={}` và trả về; không xét lại sau (đã chặn chỉ xảy ra một lần mỗi đợt).
  3. Chèn dòng lịch sử `muc = 'DA_CHAN'`, phát sự kiện `CanhBaoIpDaChan(LoaiChanIp loai, String khoaIp, int nguong, Duration thoiGian, Instant chanDen, List<String> nguoiNhan)` (người nhận theo `ORDER BY ma_nguoi_dung` như 0035), log INFO `Đã xếp cảnh báo IP đã bị chặn: loai={}, khoaIp={}, soNguoiNhan={}`.
  Trần `DA_CHAN` (10 trong 60 phút) độc lập với trần `SAP_CHAN`; hằng `TRAN_DA_CHAN_MOI_GIO = 10` trong `CanhBaoIpGhi`. Job dọn của 0035 AC-12 xóa dòng cũ hơn 1 ngày ở cả hai mức, không cần sửa.
- **AC-9**: Nội dung thư "đã bị chặn" (bản chữ và HTML, giá trị chèn vào HTML được escape, bố cục theo `EmailCanhBaoIp`):
  - Tiêu đề: `Đã chặn: IP {ipHienThi} bị chặn {đăng nhập | quên mật khẩu}`.
  - Thân: IP hiển thị (`KhoaIp.hienThi`), loại ("Đăng nhập sai" hoặc "Quên mật khẩu"), `"Đã chạm {N} lần trong {T} phút"` (T là `thoiGian.toMinutes()`: 15 hoặc 60), `"Bị chặn đến {HH:mm dd/MM/yyyy}"` theo `app.timezone`, câu "Nếu đây là mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn.", và link.
  - Link: `app.public-url + "/chan-ip?q=" + URLEncoder.encode(khoaIp, UTF_8)` (không có `che-do` nên mở tab "Đang chặn", 0033 AC-8). `app.public-url` rỗng thì bỏ dòng link, vẫn gửi.
  - Không chứa tài khoản hay email bị dò, không chứa địa chỉ Quản trị viên khác.
- **AC-10**: Cả hai loại thư có thêm dòng chân thư: "Bạn nhận thư này vì đang bật {cảnh báo IP sắp bị chặn | cảnh báo IP đã bị chặn}. Đổi tùy chọn tại trang Hồ sơ: {app.public-url}/ho-so#ho-so-canh-bao-ip" (bỏ phần link khi `app.public-url` rỗng). Vì khối hiện ra sau khi hồ sơ tải xong, trình duyệt không tự cuộn tới neo: khi khối đã có dữ liệu và `window.location.hash` là `#ho-so-canh-bao-ip`, khối tự `scrollIntoView` một lần và đặt focus vào tiêu đề khối (`Khoi` nhận thêm prop tùy chọn để `h2` có `tabIndex={-1}`; các khối khác không đổi). Nếu chuyển hướng đăng nhập làm mất neo thì trang vẫn mở đúng `/ho-so`, chấp nhận được. Test nội dung có sẵn của 0035 vẫn xanh; một assert so khớp nguyên văn toàn bộ thân thư (nếu có) được sửa để thêm dòng này.
- **AC-11**: Gửi và cô lập lỗi của thư "đã bị chặn" giống 0035 AC-8, AC-9: gửi trong `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`, mỗi người nhận một `EmailGui` và một `try/catch`, lỗi gửi chỉ log ERROR (không có địa chỉ, không có thông điệp SMTP), không gửi lại. Mọi lỗi của `xepGuiDaChan` bị `CanhBaoIpService.xet` bắt và log ERROR `Xét cảnh báo IP đã bị chặn thất bại: loai={}, khoaIp={}, loi={tên lớp}`; response 429 (body, `Retry-After`), luồng 0010 và nhật ký `AUTH_CHAN_IP_*` giữ nguyên như khi không có tính năng.
- **AC-12**: Giao diện `/ho-so`: khối "Cảnh báo IP" (dùng `Khoi` có sẵn với `id="canh-bao-ip"`, nên tiêu đề `h2` mang id `ho-so-canh-bao-ip`) chỉ hiện và chỉ gọi `GET` khi hồ sơ có vai trò `QUAN_TRI_VIEN`. Khối có hai `Switch` có nhãn, mỗi công tắc một câu mô tả và một dòng số người, cả hai gắn bằng `aria-describedby`:
  - "Thư khi IP sắp bị chặn". Mô tả: "Gửi khi một địa chỉ IP đã thử sai tới 3/4 ngưỡng, để bạn kịp xóa bộ đếm nếu đó là mạng tin cậy." Dòng số người từ `soNguoiKhacNhanSapChan`.
  - "Thư khi IP đã bị chặn". Mô tả: "Gửi khi một địa chỉ IP vừa bị chặn, để bạn kịp gỡ chặn nếu đó là mạng tin cậy." Dòng số người từ `soNguoiKhacNhanDaChan`.
  - Dòng số người: n > 0 là "{n} Quản trị viên khác đang nhận"; n = 0 là "Chưa có Quản trị viên nào khác nhận".
  - Hồ sơ có email rỗng (sau `trim`) thì khối hiện thêm câu "Tài khoản của bạn chưa có email nên sẽ không nhận thư cảnh báo."
  - Đang tải: `Skeleton`. Lỗi tải: "Không tải được tùy chọn cảnh báo." kèm nút "Thử lại" (gọi `refetch`). Lỗi tải với `errorCode` `FORBIDDEN`: "Bạn không còn quyền Quản trị viên.", không có nút thử lại.
  - Truy vấn dùng `staleTime: 0`, tải lại khi khối hiện ra và khi cửa sổ được focus lại.
- **AC-13**: Lưu ngay khi gạt: mỗi lần gạt gửi `PUT` với cả hai giá trị (giá trị mới của công tắc vừa gạt, giá trị hiện tại của công tắc kia). Trong lúc lưu, cả hai công tắc bị vô hiệu (khối có `aria-busy`), nên không có hai `PUT` chồng nhau từ cùng một trang. Thành công (mọi `PUT` 200, kể cả khi server thấy giá trị không đổi) thì cập nhật cache bằng response (`setQueryData`) và hiện toast "Đã lưu tùy chọn cảnh báo". Lỗi thì công tắc trở về giá trị cũ và hiện thông báo lỗi trong khối (`role="alert"`), xử lý theo `errorCode`: `FORBIDDEN` là "Bạn không còn quyền Quản trị viên."; còn lại là "Không lưu được tùy chọn cảnh báo. Vui lòng thử lại." Thông báo lỗi biến mất ở lần gạt kế tiếp.
- **AC-14**: Khi người dùng gạt tắt "sắp bị chặn", khối gọi `refetch` trước; nếu dữ liệu mới cho `toiLaNguoiNhanSapChan` là true và `soNguoiKhacNhanSapChan` bằng 0 thì mở `AlertDialog` trước khi gửi, ngược lại gửi `PUT` ngay (`refetch` hỏng thì cũng gửi ngay, server vẫn đúng). Hộp có tiêu đề "Tắt cảnh báo IP sắp bị chặn?" và nội dung "Sau khi tắt, không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn. Bạn vẫn xem được các IP đang đếm trên trang IP bị chặn." với hai nút "Giữ nhận thư" (mặc định focus) và "Vẫn tắt". Hủy thì không gửi gì. Server không chặn trường hợp này. Tắt "đã bị chặn" không hỏi xác nhận.
- **AC-15**: Khối dùng được hoàn toàn bằng bàn phím (Tab tới công tắc, Space để gạt, focus nhìn thấy được, hộp xác nhận giữ focus và trả focus về công tắc khi đóng), đạt WCAG AA như các trang khác.
- **AC-16**: Hồi quy: luật đếm của 0030, 0031 và hành vi của 0032, 0033, 0034 giữ nguyên; test có sẵn của 0030 tới 0035 xanh (chỉ đổi theo cách cơ học tên truy vấn người nhận và chữ ký `demDaGuiTu`, `ghiDaGui` nhận thêm `MucCanhBaoIp`). Dòng lịch sử cũ nhận `muc = 'SAP_CHAN'`. `docs/api/openapi.json` sinh lại chỉ thêm hai operation và hai schema mới. `PhanQuyenCoverageTest` xanh.

## Decision

**Chosen option**: Option 1: hai cột boolean trên `quan_tri_vien`, endpoint "của tôi" dưới `/api/v1/auth/profile/ip-alerts`, thư "đã bị chặn" đi chung đường ống của 0035 (cùng `CanhBaoIpService.xet`, cùng bảng lịch sử thêm cột `muc`, trần riêng theo mức).

Truy vấn người nhận lọc theo cột của mức; đường "đã bị chặn" bám vào nhánh `LuotCuoi` có sẵn và không cần cột dấu mới.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (`V34__tuy_chon_canh_bao_ip.sql`):

| Bảng | Thay đổi | Cột | Ràng buộc, ghi chú |
|---|---|---|---|
| `quan_tri_vien` (V1) | thêm cột | `nhan_canh_bao_sap_chan BOOLEAN NOT NULL DEFAULT true` | giữ hành vi 0035 cho mọi Admin |
| `quan_tri_vien` (V1) | thêm cột | `nhan_canh_bao_da_chan BOOLEAN NOT NULL DEFAULT false` | thư mới, ai muốn thì bật |
| `canh_bao_ip_da_gui` (V33) | thêm cột | `muc VARCHAR(10) NOT NULL DEFAULT 'SAP_CHAN'`, sau đó `ALTER COLUMN muc DROP DEFAULT` | `CONSTRAINT chk_canh_bao_ip_da_gui_muc CHECK (muc IN ('SAP_CHAN', 'DA_CHAN'))`; bỏ DEFAULT sau khi điền dòng cũ để code luôn ghi rõ mức |

- Cập nhật `COMMENT ON TABLE canh_bao_ip_da_gui` nhắc spec 0035 và 0036; thêm `COMMENT ON COLUMN` cho hai cột của `quan_tri_vien`.
- Giữ index `idx_canh_bao_ip_da_gui_gui_luc (gui_luc)`, không thêm index: bảng có nhiều nhất khoảng 480 dòng mỗi ngày (hai trần 10 mỗi giờ) và job dọn cần index theo `gui_luc`.
- Không có bảng hay khóa ngoại mới. Gỡ vai trò Quản trị viên xóa dòng `quan_tri_vien` (`VaiTroTaiKhoanService`), nên tùy chọn mất theo; gán lại thì về mặc định.

**Map theo mức** (một chỗ trong `VaiTroQuery`; tên cột không bao giờ lấy từ tham số):

| Mức | Cột công tắc | Trần mỗi 60 phút | Đánh dấu đợt |
|---|---|---|---|
| `SAP_CHAN` | `nhan_canh_bao_sap_chan` | 10 (`TRAN_MOI_GIO`, 0035) | `canh_bao_luc` (0035) |
| `DA_CHAN` | `nhan_canh_bao_da_chan` | 10 (`TRAN_DA_CHAN_MOI_GIO`) | không cần (lượt `LuotCuoi` chỉ có một) |

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `db/migration` | `V34__tuy_chon_canh_bao_ip.sql` | Như bảng trên |
| `auth.repository` | `MucCanhBaoIp` (enum `SAP_CHAN`, `DA_CHAN`) | Dùng chung cho repository và service |
| `auth.repository` | `VaiTroQuery` | Đổi `emailQuanTriVienHoatDong()` thành `emailQuanTriVienNhan(MucCanhBaoIp muc)`: thêm `AND q.<cột của mức>` theo map; 0035 gọi với `SAP_CHAN` |
| `auth.repository` | `CanhBaoIpRepository` | `demDaGuiTu(MucCanhBaoIp, Instant)` thêm `AND muc = :muc`; `ghiDaGui(MucCanhBaoIp, loai, khoaIp, now)` ghi cột `muc` |
| `auth.repository` | `TuyChonCanhBaoIpRepository` (JdbcClient) | `khoaVaDoc(ma)`: `SELECT nhan_canh_bao_sap_chan, nhan_canh_bao_da_chan FROM quan_tri_vien WHERE ma_nguoi_dung = :ma FOR UPDATE` trả `Optional<TuyChonCanhBaoIp>`; `doc(ma)` (không khóa); `capNhat(ma, TuyChonCanhBaoIp)`; `tongHop(ma)`: một câu trả `toiLaNguoiNhanSapChan`, `toiLaNguoiNhanDaChan` (dùng `bool_or(...) FILTER (WHERE q.ma_nguoi_dung = :ma)`) và `soNguoiKhacNhanSapChan`, `soNguoiKhacNhanDaChan` (`count(*) FILTER (WHERE q.ma_nguoi_dung <> :ma AND ...)`), cùng điều kiện đang hoạt động và email khác rỗng như `emailQuanTriVienNhan` |
| `auth.dto` | `TuyChonCanhBaoIpResponse` | `boolean nhanSapChan, boolean nhanDaChan, boolean toiLaNguoiNhanSapChan, boolean toiLaNguoiNhanDaChan, long soNguoiKhacNhanSapChan, long soNguoiKhacNhanDaChan`, mọi trường `requiredMode = REQUIRED` |
| `auth.dto` | `DoiTuyChonCanhBaoIpRequest` | `@NotNull Boolean nhanSapChan, @NotNull Boolean nhanDaChan` |
| `auth.service` | `TuyChonCanhBaoIp` (record `nhanSapChan`, `nhanDaChan`), `ChiTietTuyChonCanhBaoIp(truoc, sau)` | Giá trị và chi tiết nhật ký (AC-4) |
| `auth.service` | `TuyChonCanhBaoIpService` | `xem(ma)` (`@Transactional(readOnly = true)`): `doc`, rỗng thì 403 `FORBIDDEN`, rồi `tongHop`; `doi(ma, request)` (`@Transactional`): `khoaVaDoc`, rỗng thì 403, bằng nhau thì trả kết quả `tongHop`, khác thì `capNhat`, gọi `nhatKy.ghi` (ghi sau commit), log INFO, WARN người cuối theo AC-4, trả kết quả `tongHop` |
| `auth.controller` | `TuyChonCanhBaoIpController` | `@RequestMapping("/api/v1/auth/profile/ip-alerts")`, `GET` và `PUT` mỗi handler `@ChoPhep(QUAN_TRI_VIEN)`, người gọi lấy như `DemIpController`; bọc `ApiResponse.ok` |
| `nhatky.dto` | `LoaiThaoTac` | Thêm `AUTH_DOI_TUY_CHON_CANH_BAO_IP("Đổi tùy chọn nhận cảnh báo IP")` |
| `auth.service` | `CanhBaoIpService.xet` | Thứ tự kiểm của AC-6; nhánh `LuotCuoi` gọi `ghi.xepGuiDaChan` trong `try/catch (RuntimeException)` riêng (AC-11); các bộ lọc của nhánh `LuotThuong` giữ nguyên |
| `auth.service` | `CanhBaoIpGhi` | `xepGui` dùng `SAP_CHAN` cho người nhận, đếm và ghi; thêm `xepGuiDaChan` (AC-8) |
| `auth.service` | `CanhBaoIpDaChan` (record sự kiện) | `LoaiChanIp loai, String khoaIp, int nguong, Duration thoiGian, Instant chanDen, List<String> nguoiNhan` |
| `auth.service` | `EmailCanhBaoIpDaChan` | Dựng `EmailGui` theo AC-9 |
| `auth.service` | `ChanThuCanhBaoIp` | Dòng chân thư của AC-10 (bản chữ và HTML) cho cả `EmailCanhBaoIp` và `EmailCanhBaoIpDaChan`; đọc `app.public-url` |
| `auth.service` | `EmailCanhBaoIpListener` | Thêm một method `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor` cho `CanhBaoIpDaChan`, cùng cách bắt lỗi mỗi người nhận |
| `auth.service` | `DangNhapService.loi` | Trong nhánh `LuotCuoi`, sau `ghiChanIp`, gọi `canhBaoIp.xet(DANG_NHAP, khoaIp, luotIp, now)` |
| frontend `src/lib` | `canh-bao-ip.ts` | `useTuyChonCanhBaoIp(enabled)` (TanStack Query, key `["tuy-chon-canh-bao-ip"]`), `useDoiTuyChonCanhBaoIp()` (`setQueryData` khi thành công); gọi qua `api` |
| frontend `(app)/ho-so` | `khoi-canh-bao-ip.tsx` | Khối của AC-10 (cuộn tới neo), AC-12 tới AC-15, dùng `Switch`, `Label`, `AlertDialog`, `Skeleton` có sẵn, theo `design.md`; `ho-so-view.tsx` chèn khối khi `hoSo.vaiTro` có `QUAN_TRI_VIEN` và cho `Khoi` prop tùy chọn để tiêu đề nhận focus |

`QuenMatKhauService` không đổi: lời gọi `xet` ở cuối `yeuCau` đã nhận `luotIp` của cả `LuotThuong` lẫn `LuotCuoi` (`DangKhoa` ném 429 trước đó).

**State transitions**: tùy chọn không có máy trạng thái (hai boolean độc lập). Dòng lịch sử của mức `DA_CHAN` chỉ có một trạng thái (đã xếp). Dấu đợt của mức `SAP_CHAN` theo sơ đồ của 0035, không đổi.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/auth/profile/ip-alerts` | GET | không có | `nhanSapChan`, `nhanDaChan`, `soNguoiKhacNhanSapChan`, `soNguoiKhacNhanDaChan` | `@ChoPhep(QUAN_TRI_VIEN)` | 401, 403 |
| `/api/v1/auth/profile/ip-alerts` | PUT | `nhanSapChan: boolean` (req), `nhanDaChan: boolean` (req) | như GET | `@ChoPhep(QUAN_TRI_VIEN)` | 400 `VALIDATION_FAILED`, 401, 403 `FORBIDDEN` |
| `/api/v1/auth/login` | POST | như cũ | như cũ | `@CongKhai` | không thêm lỗi (AC-11) |
| `/api/v1/auth/password-reset/request` | POST | như cũ | như cũ | `@CongKhai` | không thêm lỗi (AC-11) |
| Thư "đã bị chặn" | SMTP | sự kiện `CanhBaoIpDaChan` | thư theo AC-9, AC-10 | tới người nhận mức `DA_CHAN` | lỗi chỉ log |

Không thêm mã lỗi riêng (`AUTH_...`): 403 dùng mã chung `FORBIDDEN` của `ErrorCodes`.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| GET, PUT | người gọi | mã người dùng trong phiên (principal), không từ body hay path |
| GET | `nhanSapChan`, `nhanDaChan` | hai cột của dòng `quan_tri_vien` của người gọi |
| GET, PUT | `toiLaNguoiNhanSapChan`, `toiLaNguoiNhanDaChan`, `soNguoiKhacNhanSapChan`, `soNguoiKhacNhanDaChan` | `TuyChonCanhBaoIpRepository.tongHop(ma)` |
| PUT | WARN người cuối | `tongHop(ma)` sau `UPDATE`, trong cùng transaction: `toiLaNguoiNhanSapChan` false và `soNguoiKhacNhanSapChan` bằng 0 |
| PUT | giá trị trước | `khoaVaDoc(ma)` (`FOR UPDATE`) |
| PUT | giá trị sau | body request |
| Nhật ký | loại, nhãn | `LoaiThaoTac.AUTH_DOI_TUY_CHON_CANH_BAO_IP` |
| Nhật ký | giờ ghi | `Clock` qua cơ chế ghi nhật ký có sẵn |
| Xét sắp chặn | người nhận | `emailQuanTriVienNhan(SAP_CHAN)` trong transaction xét |
| Xét đã chặn | có phải lượt chặn không | `LuotIp.luot()` là `LuotThu.LuotCuoi` |
| Xét đã chặn | `chanDen` | `LuotCuoi.khoaDen()` |
| Xét đã chặn | `now` | `now` có sẵn của request (đã cắt micro giây) |
| Xét đã chặn | người nhận | `emailQuanTriVienNhan(DA_CHAN)` trong `xepGuiDaChan` |
| Trần đã chặn | số thư trong 60 phút | `demDaGuiTu(DA_CHAN, now − 60 phút)` |
| Trần đã chặn | 10, 60 phút | hằng `TRAN_DA_CHAN_MOI_GIO`, `CUA_SO_TRAN` trong `CanhBaoIpGhi` |
| Thư đã chặn | `N`, `T` | `GioiHanTheoLoai.nguong(loai)`, `GioiHanTheoLoai.thoiGian(loai)` (T in theo phút) |
| Thư đã chặn | IP hiển thị | `KhoaIp.hienThi(khoaIp)` |
| Thư đã chặn | giờ hiển thị, múi giờ | `chanDen` theo `app.timezone`, định dạng `HH:mm dd/MM/yyyy` |
| Thư đã chặn | link | `app.public-url` + `/chan-ip?q=` + khóa IP mã hóa URL |
| Chân thư | link hồ sơ | `app.public-url` + `/ho-so#ho-so-canh-bao-ip` |
| Giao diện | có hiện khối không | `hoSo.vaiTro` của `GET /api/v1/auth/profile` |
| Giao diện | email rỗng | `hoSo.email` (sau `trim`) |
| Giao diện | có hỏi xác nhận không | gạt tắt "sắp bị chặn", rồi `refetch`: `toiLaNguoiNhanSapChan === true` và `soNguoiKhacNhanSapChan === 0` |
| Giao diện | câu chữ (nhãn, mô tả, dòng số người, lỗi, toast, hộp xác nhận) | cố định trong AC-12, AC-13, AC-14 |
| Giao diện | có cuộn tới khối không | `window.location.hash === "#ho-so-canh-bao-ip"` |

**Key invariants**:
- Người nhận của mỗi thư luôn là người có công tắc của đúng mức đang bật lúc transaction xét chạy.
- Chỉ chính chủ đổi được tùy chọn của mình; không có đường nào nhận mã người dùng khác.
- Trần `SAP_CHAN` chỉ đếm dòng `SAP_CHAN`, trần `DA_CHAN` chỉ đếm dòng `DA_CHAN`; cả hai tuần tự hóa qua cùng khóa advisory.
- Mỗi lần đặt chặn sinh nhiều nhất một dòng lịch sử `DA_CHAN`.
- Bước cảnh báo không bao giờ đổi bộ đếm, cột chặn, response hay nhật ký của luồng chính.

**Security model**:
- Đọc và đổi tùy chọn: chỉ `QUAN_TRI_VIEN`, chỉ của chính mình (mã từ phiên). Vai trò khác bị `@ChoPhep` chặn 403 và không thấy khối trên `/ho-so`.
- Số Quản trị viên khác đang nhận chỉ là con số, không lộ ai; Quản trị viên vốn đã xem được danh sách tài khoản.
- Tắt cảnh báo là nới một lớp bảo vệ, nên mỗi lần đổi có dòng nhật ký kiểm toán (ai, lúc nào, trước và sau). Dòng này ghi sau commit và không bảo đảm như mọi nhật ký của hệ thống; trường hợp nặng nhất (không còn ai nhận thư sắp bị chặn) có thêm log WARN ghi trong chính transaction đổi.
- Thư "đã bị chặn" giữ các bảo đảm của 0035: không lộ tài khoản bị dò, mỗi thư một người nhận, link chỉ dựng từ `app.public-url`, kẻ dò không điều khiển được số thư (một thư mỗi lần chặn, trần 10 mỗi giờ).

**Configuration required**: không có biến môi trường mới.

**Critical test scenarios** (integration với PostgreSQL thật, `EmailSender` giả ghi vào bộ nhớ, `MutableClock`; frontend với Vitest và Testing Library):
- Mặc định: sau `V34`, Admin cũ có `true/false`; IP sai tới lần 15 thì mọi Admin hoạt động nhận thư như 0035; IP bị chặn ở lần 20 thì không ai nhận thư "đã bị chặn". Verifies **AC-1**, **AC-5**
- GET, PUT: Admin A tắt "sắp bị chặn" qua PUT, nhận 200 với `nhanSapChan=false`; GET của Admin B thấy `soNguoiKhacNhanSapChan` giảm 1; Admin bị khóa và Admin email rỗng không được đếm. Verifies **AC-2**, **AC-3**
- Phân quyền: Ban quản lý gọi GET, PUT nhận 403; chưa đăng nhập nhận 401; body thiếu `nhanDaChan` nhận 400 `VALIDATION_FAILED`; Admin bị gỡ vai trò (dòng `quan_tri_vien` bị xóa) mà token còn hạn thì GET và PUT đều nhận 403 `FORBIDDEN`. Verifies **AC-2**, **AC-3**
- `toiLaNguoiNhan`: Admin email rỗng có `nhanSapChan = true` nhưng `toiLaNguoiNhanSapChan = false`. Verifies **AC-2**
- Nhật ký: đổi một công tắc thì sau commit có đúng một dòng `AUTH_DOI_TUY_CHON_CANH_BAO_IP` với `truoc`, `sau` đúng; PUT lại cùng giá trị thì không thêm dòng; người nhận cuối tắt "sắp bị chặn" thì có log WARN. Verifies **AC-4**
- Lọc người nhận: A tắt "sắp bị chặn", B bật; IP chạm lần 15 thì chỉ B nhận thư; tất cả tắt thì vẫn có dòng lịch sử `SAP_CHAN` và WARN. Verifies **AC-5**
- Đã chặn, đăng nhập: A bật "đã bị chặn"; IP sai tới lần 20 thì A nhận đúng một thư với "Đã chạm 20 lần trong 15 phút", giờ chặn đến đúng múi giờ, link `/chan-ip?q=...`; lần 20 mà mật khẩu đúng thì không có thư. Verifies **AC-6**, **AC-7**, **AC-9**
- Đã chặn, quên mật khẩu: 10 yêu cầu từ IP A thì A nhận thư "quên mật khẩu" với "10 lần trong 60 phút"; response của yêu cầu thứ 10 giống hệt khi không có tính năng. Verifies **AC-6**, **AC-11**
- Gỡ chặn rồi chặn lại: có thư thứ hai. Verifies **AC-7**
- Trần riêng: 12 IP khác nhau bị chặn trong 60 phút thì có đúng 10 dòng `DA_CHAN` và 2 WARN; trần `SAP_CHAN` đang đầy không ảnh hưởng thư `DA_CHAN` và ngược lại. Verifies **AC-8**
- Không người nhận: chưa ai bật "đã bị chặn" thì IP bị chặn không tạo dòng lịch sử. Verifies **AC-8**
- Quên mật khẩu, luồng 0010 ném lỗi ở yêu cầu thứ 10: IP vẫn bị chặn, có dòng `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU`, không có thư "đã bị chặn". Verifies **AC-6**
- Cô lập lỗi: `CanhBaoIpService` thật bọc một `CanhBaoIpGhi` giả có `xepGuiDaChan` ném lỗi, đưa vào `DangNhapService` qua constructor (unit test), thì 429, `Retry-After`, nhật ký `AUTH_CHAN_IP_DANG_NHAP` giống hệt; `EmailSender` ném lỗi với người nhận đầu thì người thứ hai vẫn nhận. Verifies **AC-11**
- Chân thư: cả hai loại thư có dòng chân thư và link `/ho-so#ho-so-canh-bao-ip`; `app.public-url` rỗng thì không có link nhưng thư vẫn gửi. Verifies **AC-9**, **AC-10**
- Giao diện: hồ sơ không phải Admin thì không có khối và không gọi GET; gạt công tắc gọi PUT với cả hai giá trị và hai công tắc bị vô hiệu trong lúc lưu; lỗi 403 thì công tắc trở về và hiện câu lỗi trong `role="alert"`; email rỗng thì có câu nhắc. Verifies **AC-12**, **AC-13**
- Xác nhận người cuối: sau `refetch` có `toiLaNguoiNhanSapChan = true` và `soNguoiKhacNhanSapChan = 0`, tắt "sắp bị chặn" thì mở hộp xác nhận, "Giữ nhận thư" không gọi PUT; `soNguoiKhacNhanSapChan = 1` thì không có hộp; `toiLaNguoiNhanSapChan = false` (email rỗng) thì không có hộp; tắt "đã bị chặn" không có hộp. Verifies **AC-14**
- Neo: mở `/ho-so#ho-so-canh-bao-ip` thì khi dữ liệu tải xong, khối được cuộn tới và tiêu đề nhận focus. Verifies **AC-10**
- Bàn phím: Tab, Space, Escape trên hộp xác nhận, focus trả về công tắc. Verifies **AC-15**
- Hồi quy: toàn bộ test 0030 tới 0035 xanh; `openapi.json` sinh lại chỉ thêm phần mới; `PhanQuyenCoverageTest` xanh. Verifies **AC-16**

## Build plan

Tracer Bullet: một đường mỏng từ cột mới tới công tắc trên `/ho-so` và thư "sắp bị chặn" đi đúng theo lựa chọn trước, rồi thêm đường thư "đã bị chặn", cuối cùng hoàn thiện giao diện và nội dung thư.

1. Đường mỏng tùy chọn: `V34` đầy đủ (cả cột `muc`); `MucCanhBaoIp`; `emailQuanTriVienNhan(SAP_CHAN)` thay truy vấn cũ, `demDaGuiTu` và `ghiDaGui` nhận mức; `TuyChonCanhBaoIpRepository`, `TuyChonCanhBaoIpService`, `TuyChonCanhBaoIpController` (GET, PUT), `LoaiThaoTac` mới và nhật ký; `pnpm gen:api`; `canh-bao-ip.ts` và khối trên `/ho-so` với hai công tắc lưu ngay khi gạt (chưa có hộp xác nhận, chưa có số người nhận). Integration test: tắt "sắp bị chặn" thì lần 15 không có thư cho mình, Admin khác vẫn có. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-5**
2. Đường thư "đã bị chặn": nhánh `LuotCuoi` trong `CanhBaoIpService.xet`, lời gọi `xet` trong nhánh `LuotCuoi` của `DangNhapService.loi`; `CanhBaoIpGhi.xepGuiDaChan` với người nhận, trần riêng, lịch sử; `CanhBaoIpDaChan`, `EmailCanhBaoIpDaChan`, method mới của listener; test đăng nhập, quên mật khẩu, gỡ chặn rồi chặn lại, trần, không người nhận, cô lập lỗi. Thử tay bằng Mailpit. Satisfies **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-11**
3. Hoàn thiện: `ChanThuCanhBaoIp` cho cả hai thư; số Quản trị viên khác đang nhận, câu nhắc email rỗng, hộp xác nhận người cuối, trạng thái tải và lỗi, bàn phím và WCAG; test Vitest của khối; chạy lại test 0030 tới 0035, kiểm `openapi.json` và `PhanQuyenCoverageTest`; cập nhật `README` (mục giới hạn IP) nhắc tới tùy chọn và thư "đã bị chặn". Satisfies **AC-10**, **AC-12**, **AC-13**, **AC-14**, **AC-15**, **AC-16**

## Consequences

**Positive**:
- Mỗi Quản trị viên tự quyết hộp thư của mình mà mặc định vẫn đúng như 0035; không cần cấu hình hệ thống.
- Thư "đã bị chặn" khép vòng với gỡ chặn (0032) giống như thư "sắp bị chặn" khép vòng với xóa bộ đếm (0034).
- Dùng lại gần hết đường ống của 0035 (khóa trần, bảng lịch sử, listener, `EmailSender`, `KhoaIp.hienThi`); không có biến môi trường mới.

**Negative / tradeoffs**:
- Mọi Quản trị viên có thể cùng tắt "sắp bị chặn"; khi đó lớp cảnh báo mất, chỉ còn log WARN và tab "Đang đếm". Hộp xác nhận tải lại số liệu ngay trước khi quyết định, nhưng hai người cùng tắt trong cùng một khoảnh khắc vẫn lọt; khi đó chỉ còn log WARN người cuối và nhật ký kiểm toán (không bảo đảm).
- Thêm cột công tắc trên `quan_tri_vien` nghĩa là thêm một loại thư sau này phải thêm một cột và một migration.
- Gỡ rồi gán lại vai trò Quản trị viên làm mất tùy chọn, về mặc định.
- Thư "đã bị chặn" có thể tới sau khi Quản trị viên khác đã gỡ chặn; thư không tự cập nhật.
- `CanhBaoIpService.xet` nay chạy cả ở lượt thứ N, làm request đặt chặn chậm thêm một transaction nhỏ khi có người bật thư "đã bị chặn".

**Neutral**:
- `canh_bao_ip_da_gui` có thêm cột `muc`; truy vấn người nhận đổi tên.
- 0035 AC-1, AC-2 có hai câu được thu hẹp lại cho mức `SAP_CHAN` (AC-6 ở đây).

## Follow-up

- [ ] Sau `/develop`: `/sync` ghi dòng về tùy chọn cảnh báo IP vào `AGENTS.md` phù hợp, và đánh dấu Follow-up "tắt nhận cảnh báo hoặc nhận cả khi IP bị chặn" của 0035 là đã làm bởi 0036.
- [ ] Nếu thư "đã bị chặn" bị bỏ vì trần thường xuyên, gộp với mục Deferred "Email tóm tắt khi cảnh báo IP vượt trần" thay vì nâng trần.
- [ ] Nút "Gửi thư thử" đã cố ý để ngoài phạm vi; nếu cần khi cài SMTP, xét qua `/architect` riêng (cần giới hạn tần suất).
