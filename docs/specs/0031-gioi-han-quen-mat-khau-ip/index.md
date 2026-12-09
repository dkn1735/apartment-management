# 0031. Giới hạn quên mật khẩu theo IP: đếm mọi yêu cầu bằng câu giữ lượt có sẵn, quá 10 thì trả 429 trong 60 phút

**Date**: 2026-12-09
**Status**: Accepted

## Summary

Spec này chặn một nơi gửi dồn yêu cầu đặt lại mật khẩu cho nhiều email khác nhau, để spam hộp thư người khác hoặc đốt hết trần chung 100 yêu cầu mỗi giờ của spec 0010. Mỗi IP được 10 yêu cầu (giữa các lần không cách nhau quá 60 phút); từ yêu cầu thứ 11, IP đó nhận 429 (mã "quá nhiều yêu cầu") trong 60 phút, còn người ở IP khác vẫn yêu cầu bình thường. Bộ đếm nằm ở một bảng mới và dùng lại đúng câu "giữ lượt" (một câu SQL vừa khóa dòng, vừa tăng bộ đếm, vừa đặt chặn) của spec 0009 và 0030. Vì backend đếm mọi yêu cầu trước khi tra email, câu 429 không tiết lộ email nào có tài khoản.

## Requirements

**User stories**:
- Là cư dân, tôi muốn không ai dùng trang quên mật khẩu để gửi hàng loạt email vào hộp thư của tôi.
- Là cư dân quên mật khẩu, tôi muốn vẫn nhận được link đặt lại khi ai đó ở mạng khác đang spam trang này.
- Là cư dân dùng chung mạng của tòa nhà, tôi muốn biết vì sao trang không gửi link và phải chờ bao lâu, thay vì chờ một email không bao giờ tới.
- Là Admin đọc nhật ký, tôi muốn thấy IP nào bị chặn yêu cầu đặt lại mật khẩu và lúc nào.

**Thuật ngữ dùng trong spec**:
- **IP người gọi**: `HttpServletRequest.getRemoteAddr()`, đã qua `IpNguoiGoiFilter` của spec 0030 (IP kết nối khi cờ tắt, IP do Caddy ghi khi cờ bật).
- **Khóa IP**: `KhoaIp.tu(IP người gọi)` (spec 0030 AC-9: IPv4 giữ nguyên, IPv6 gộp theo `/64`).
- **Lượt IP**: một lần chạy câu `CauGiuLuot` trên bảng `yeu_cau_dat_lai_ip` với `N` = 10 (`GioiHanIpQuenMatKhau.SO_YEU_CAU_TOI_DA`) và `T` = 60 phút (`GioiHanIpQuenMatKhau.THOI_GIAN_CHAN`, vừa là thời gian chặn vừa là cửa sổ đếm).
- **Bộ đếm hiệu lực**: `so_yeu_cau` nếu `lan_cuoi_luc` lớn hơn giờ `Clock` trừ `T`, ngược lại 0. Bộ đếm về 0 khi 60 phút không có lượt nào; đây không phải cửa sổ cố định "10 lần trong 60 phút bất kỳ".
- **Đang chặn**: `yeu_cau_dat_lai_ip.khoa_tam_den` lớn hơn giờ `Clock`.
- **Luồng 0010**: toàn bộ luồng yêu cầu của spec 0010 (tra email, khóa dòng tài khoản, giới hạn theo tài khoản, trần chung, tạo dòng, gửi email sau commit), không đổi gì.

**Acceptance criteria**:

- **AC-1**: Mỗi lần gọi `POST /api/v1/auth/password-reset/request` qua được `@Valid` của `YeuCauDatLaiRequest` giữ một lượt IP trước mọi bước khác của `QuenMatKhauService.yeuCau` (trước khi tra email, trước khi khóa dòng tài khoản, trước khi đếm trần chung). Lượt 1 tới 10 trong cửa sổ không đổi response nào so với hôm nay (200, câu phản hồi chung) và luồng 0010 chạy y như cũ. Lượt thứ 10 còn đặt `khoa_tam_den` = giờ `Clock` (cắt tới micro giây) cộng 60 phút và `so_yeu_cau` = 0. Request bị `@Valid` hoặc lỗi đọc JSON từ chối (400 của spec 0001 và 0010 AC-2) không giữ lượt và không bị chặn, kể cả khi khóa IP đang chặn.
- **AC-2**: Khi khóa IP đang chặn, mọi yêu cầu qua được `@Valid` từ khóa IP đó trả 429 `AUTH_RESET_IP_RATE_LIMITED`, bất kể email thuộc tài khoản `Hoạt động`, tài khoản `Tạm khóa`, hay không thuộc tài khoản nào. Lần đó không đọc bảng `nguoi_dung_he_thong` hay `yeu_cau_dat_lai_mat_khau`, không tạo dòng, không gửi email, không ghi nhật ký kiểm toán, và không kéo dài thời gian chặn. Khóa IP khác không bị ảnh hưởng: cùng lúc đó, một khóa IP khác yêu cầu cho một tài khoản có thật vẫn nhận 200 và đúng một email.
- **AC-3**: Response 429 theo vỏ bọc lỗi của spec 0001: `errorCode` `AUTH_RESET_IP_RATE_LIMITED`, `message` "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau ít phút.", `errors` `[]`, có `requestId`, không có `data`. Header `Retry-After` tính bằng `KhoaTamDangNhap.retryAfter(now, khoaTamDen)` (số nguyên giây, làm tròn lên, nhỏ nhất 1). Với email có tài khoản, email không có tài khoản và email của tài khoản `Tạm khóa` ở cùng một thời điểm chặn, status, body (trừ `requestId`) và tập header (trừ `Date`) giống hệt nhau; test chạy với `MutableClock` đứng yên nên `Retry-After` cũng bằng nhau.
- **AC-4**: Mọi yêu cầu qua được `@Valid` đều tính đúng một lượt và không bao giờ được hoàn (trừ một ca hiếm vô hại: job dọn xóa dòng đã hết tác dụng đúng giữa câu `INSERT` và câu giữ lượt, câu giữ lượt không thấy dòng, `GioiHanIpQuenMatKhauService` coi đó là `LuotThuong` và yêu cầu đó không được đếm): yêu cầu tạo được dòng, yêu cầu cho email không có tài khoản, cho tài khoản không `Hoạt động`, yêu cầu bị giới hạn theo tài khoản (`GIOI_HAN`) và yêu cầu chạm trần chung (`GIOI_HAN_CHUNG`). Ví dụ: 10 yêu cầu cho cùng một email có thật trong một phút (chỉ yêu cầu đầu tạo dòng theo 0010 AC-4) thì yêu cầu thứ 11 nhận 429.
- **AC-5**: Cửa sổ đếm trượt theo lượt gần nhất (như 0009 AC-18 và 0030 AC-7): 9 yêu cầu, tăng `Clock` thêm 60 phút, yêu cầu thứ 10 trả 200, `so_yeu_cau` là 1 và không có chặn. 9 yêu cầu, tăng `Clock` thêm 59 phút 59 giây, yêu cầu thứ 10 trả 200 và đặt chặn, yêu cầu thứ 11 trả 429 với `Retry-After` 3600. Tới `khoa_tam_den` (so bằng `<=` với giờ `Clock`) thì khóa IP yêu cầu lại được và bộ đếm bắt đầu từ 1.
- **AC-6**: Gửi song song 30 yêu cầu từ cùng một khóa IP đang ở bộ đếm 0, mỗi yêu cầu một email khác nhau (lẫn có thật và không có): đúng 10 response là 200 và 20 response là 429 `AUTH_RESET_IP_RATE_LIMITED`; `QuenMatKhauRepository.timTheoEmail` được gọi đúng 10 lần; sau cùng `khoa_tam_den` khác `NULL`.
- **AC-7**: Hai IP người gọi khác nhau đếm riêng: 10 yêu cầu từ `203.0.113.7` không làm `203.0.113.8` bị chặn. Hai địa chỉ IPv6 trong cùng một `/64` đếm chung một khóa. Khi `app.proxy.tin-x-forwarded-for` tắt, `X-Forwarded-For` do client gửi không đổi khóa IP (spec 0029, 0030 AC-13).
- **AC-8**: Luồng 0010 chạy sau bước kiểm IP và giữ nguyên: giới hạn 60 giây và 5 lần/giờ theo tài khoản, trần chung 100 dòng/giờ, phản hồi giống nhau của 0010 AC-2 cho mọi trường hợp không tạo dòng. Ngoại lệ duy nhất của 0010 AC-2 là 429 ở AC-2 và AC-3 của spec này. Yêu cầu bị chặn theo IP không tạo dòng, nên không tính vào trần chung.
- **AC-9**: Nhật ký kiểm toán (spec 0007): lượt thứ 10 (lượt đặt chặn) ghi đúng một dòng `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` (nhãn "Chặn yêu cầu đặt lại mật khẩu từ một địa chỉ IP"), `maNguoiThucHien` `null`, đối tượng `DoiTuongTacDong.diaChiIp()`, chi tiết `ChiTietChanIp { khoaIp, chanDen }`. Dòng này ghi ngay sau khi giữ lượt, trước luồng 0010, nên vẫn còn khi phần sau của request lỗi. Nếu lượt thứ 10 cũng tạo được dòng yêu cầu thì nhật ký có hai dòng theo thứ tự `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` rồi `AUTH_YEU_CAU_DAT_LAI_MAT_KHAU` (test so thứ tự theo khóa chính của dòng nhật ký, không theo giờ, vì dưới `MutableClock` hai dòng cùng thời điểm). Yêu cầu bị chặn (AC-2) không ghi nhật ký. Chi tiết không chứa email. Cột `dia_chi_ip` do `NguCanhYeuCauWeb` ghi như mọi dòng. Trang `/nhat-ky` hiện đúng nhãn và có loại mới trong bộ lọc, theo cách trang đang làm với `AUTH_CHAN_IP_DANG_NHAP`.
- **AC-10**: Log ứng dụng mức INFO: yêu cầu bị chặn ghi `Không tạo yêu cầu đặt lại mật khẩu: lyDo=CHAN_IP, khoaIp=<khoaIp>`; lượt thứ 10 ghi `Chặn IP yêu cầu đặt lại mật khẩu: khoaIp=<khoaIp>, chanDen=<instant>`. Không log nào chứa email người dùng gõ, token hay link (giữ 0010 AC-11).
- **AC-11**: Câu giữ lượt IP lỗi (mất kết nối, timeout, lỗi SQL) thì lỗi đi thẳng tới `GlobalExceptionHandler` và trả 500 theo vỏ bọc chung; không tra email, không tạo dòng, không gửi email. Response giống nhau dù email có tài khoản hay không. Không bắt lỗi để bỏ qua giới hạn.
- **AC-12**: Job `YeuCauDatLaiCleanupJob` (lịch `app.security.session-cleanup-cron`) xóa thêm các dòng `yeu_cau_dat_lai_ip` có `lan_cuoi_luc <=` giờ `Clock` trừ `T` và không đang chặn. Mỗi bảng một khối `try` riêng; lỗi được log ERROR chỉ với tên lớp lỗi (như khối có sẵn của 0010, không kèm thông điệp vì thông điệp của DB có thể chứa giá trị khóa) rồi bỏ qua, nên lỗi ở bảng này không chặn việc dọn `yeu_cau_dat_lai_mat_khau` và ngược lại.
- **AC-13**: Trang `/quen-mat-khau`: khi nhận `ApiError` `AUTH_RESET_IP_RATE_LIMITED`, vùng lỗi có sẵn của form (`FormAlert`, `role="alert"`) hiện "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau {m} phút.", với `m = ceil(retryAfter / 60)`, nhỏ nhất 1. Thiếu `retryAfter` thì hiện câu ở AC-3. Câu được chọn trong `messageFor` của `error-messages.ts` theo mã lỗi, như cách `AUTH_IP_RATE_LIMITED` đang làm. Form vẫn hiện (không chuyển sang trạng thái "đã gửi"), giữ email đã nhập, nút gửi không bị vô hiệu hóa, focus tới vùng lỗi như các lỗi khác của form.
- **AC-14**: Operation `yeuCauDatLaiMatKhauEmail` khai response 429 kèm header `Retry-After` ("Số giây còn lại tới khi hết chặn") và `description` nêu mã `AUTH_RESET_IP_RATE_LIMITED`; khai lại 200 như `AuthController.dangNhap` đang làm (springdoc bỏ 200 tự sinh khi có response khai tay). Sinh lại `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts`.
- **AC-15**: `README` (phần chạy bản demo), ngay cạnh lệnh gỡ chặn đăng nhập của 0030 AC-19, ghi rằng 10 yêu cầu quên mật khẩu chặn cả bản demo 60 phút (Docker Desktop cho mọi người chung một IP), kèm lệnh gỡ `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM yeu_cau_dat_lai_ip"` (đổi `-U`, `-d` nếu `.env` đặt `POSTGRES_USER`, `POSTGRES_DB` khác). `verify.md` của spec này ghi cùng lệnh. Không thêm endpoint hay cấu hình nào cho việc này. *(Ghi chú sau: spec [0032](../0032-go-chan-ip/index.md) đã thêm trang `/chan-ip` để Quản trị viên xem và gỡ sớm IP bị chặn; lệnh SQL ở đây nay là đường dự phòng khi không vào được trang.)*

## Decision

**Chosen option**: Option 1: bảng bộ đếm `yeu_cau_dat_lai_ip` chạy câu giữ lượt có sẵn, kiểm trước mọi bước của luồng 0010, trả 429 mã riêng.

Mỗi yêu cầu quên mật khẩu hợp lệ giữ một lượt theo khóa IP trước khi tra email; lượt thứ 10 vẫn được xử lý và đặt chặn 60 phút; trong lúc chặn, khóa IP đó nhận 429 `AUTH_RESET_IP_RATE_LIMITED` kèm `Retry-After`.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (một migration `V32__gioi_han_quen_mat_khau_ip.sql`):

| Bảng | Cột | Kiểu | Ràng buộc |
|---|---|---|---|
| `yeu_cau_dat_lai_ip` (mới) | `khoa_ip` | VARCHAR(45) | PRIMARY KEY; CHECK `khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}\|[0-9a-f:]+/64)$'` (cùng regex với `dang_nhap_sai_ip`) |
| | `so_yeu_cau` | INTEGER | NOT NULL DEFAULT 0, CHECK `so_yeu_cau >= 0` |
| | `khoa_tam_den` | TIMESTAMPTZ | NULL |
| | `lan_cuoi_luc` | TIMESTAMPTZ | NULL |

Index `idx_yeu_cau_dat_lai_ip_lan_cuoi_luc` trên `lan_cuoi_luc` cho job dọn. Không có khóa ngoại. Comment trên bảng: "Bộ đếm yêu cầu đặt lại mật khẩu theo IP (spec 0031); IPv6 gộp theo /64". Tên ràng buộc theo mẫu V31: `chk_yeu_cau_dat_lai_ip_khoa_ip`, `chk_yeu_cau_dat_lai_ip_so_yeu_cau`. Loại nhật ký mới không cần migration (CHECK của V11 chỉ kiểm định dạng chữ hoa).

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `auth.repository` | `CauGiuLuot.sql(bang, cotKhoa, cotDem, cotMoc)` | Thêm tham số tên cột mốc giờ thay cho `lan_sai_cuoi_luc` đang viết cứng (cả trong CTE `cu`, câu `UPDATE` và cột `lan_sai_cu` trả về). Ba nơi gọi có sẵn (`KhoaTamTaiKhoanRepository`, `KhoaTamDinhDanhRepository`, `GioiHanIpRepository`) truyền `"lan_sai_cuoi_luc"`; test của 0009 và 0030 vẫn xanh |
| `auth.repository` | `GioiHanIpQuenMatKhauRepository` | `giuLuot(khoaIp, now, n, thoiGian)` (`INSERT ... ON CONFLICT (khoa_ip) DO NOTHING` rồi `CauGiuLuot.chay`), `xoaHetTacDung(moc, now)`; như `GioiHanIpRepository`, không có hoàn lượt |
| `auth.service` | `GioiHanIpQuenMatKhau` | Hằng `SO_YEU_CAU_TOI_DA = 10`, `THOI_GIAN_CHAN = Duration.ofMinutes(60)`, và `biChan(now, chanDen)` dựng `ApiException` 429 kèm `Retry-After` (như `GioiHanIpDangNhap.biChan`) |
| `auth.service` | `GioiHanIpQuenMatKhauService` | `giuLuot(khoaIp, now) -> LuotThu` (rỗng thì `LuotThuong`, còn lại qua `LuotThu.tu`), `donDep()` |
| `auth.service` | `QuenMatKhauService` | `yeuCau(YeuCauDatLaiRequest, String diaChiIp)`; thêm bước kiểm IP ở đầu (xem luồng dưới); inject thêm `GioiHanIpQuenMatKhauService` và `NhatKyService`. Câu log và `SuKienNhatKy` của lượt chặn viết thẳng ở đây (khoảng 4 dòng, lớp vốn đã tự log); không dùng `NhatKyDangNhap` vì lớp đó thuộc luồng đăng nhập |
| `auth.controller` | `QuenMatKhauController.yeuCau` | Nhận thêm `HttpServletRequest http`, truyền `http.getRemoteAddr()` như `AuthController.thietBi`; tham số này không đổi operation của springdoc. Trên chính method này (đã có `operationId` `yeuCauDatLaiMatKhauEmail`) chép mẫu `@ApiResponse(200, useReturnTypeSchema = true)` cộng 429 kèm `Retry-After` từ `AuthController.dangNhap` (AC-14) |
| `auth.service` | `AuthErrorCodes` | `AUTH_RESET_IP_RATE_LIMITED` và câu của AC-3 |
| `auth.service` | `YeuCauDatLaiCleanupJob` | Constructor thành `(QuenMatKhauRepository, Clock, GioiHanIpQuenMatKhauService)`, gọi `donDep()` trong khối `try` thứ hai (AC-12) |
| `nhatky.dto` | `LoaiThaoTac.AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` | Loại mới, đặt ngay sau `AUTH_CHAN_IP_DANG_NHAP` trong enum (thứ tự enum là thứ tự trong bộ lọc `/nhat-ky`, lấy từ endpoint danh sách loại nên frontend không cần sửa code), nhãn ở AC-9; dùng lại `ChiTietChanIp` và `DoiTuongTacDong.diaChiIp()` của 0030 |
| frontend | `error-messages.ts` | Mã `AUTH_RESET_IP_RATE_LIMITED` trong `ERROR_MESSAGES`, hàm `thongBaoChanIpDatLai(retryAfter)`, nhánh trong `messageFor` |
| test | `QuenMatKhauThu.datLai` | Thêm `DELETE FROM yeu_cau_dat_lai_ip` cạnh `DELETE FROM yeu_cau_dat_lai_mat_khau` (ở đây, không phải `KhoaTamTestSupport.datLai`, vì bảng thuộc luồng quên mật khẩu). Mọi test chạy chung IP `127.0.0.1` và ca `muoiYeuCauSongSongChoDungMotDongVaMotEmail` gửi đúng 10 yêu cầu, nên lượt thứ 10 đặt chặn; mọi lớp test gọi endpoint này phải chạy `datLai` ở `@BeforeEach` (như `QuenMatKhauTestBase`) |
| test | các test cần sửa | `QuenMatKhauDonDepIntegrationTest` (constructor mới của job); `SchemaMigrationTest.flywayTaoDuNamMuoiMotBang` (51 thành 52 bảng, thêm `yeu_cau_dat_lai_ip` vào danh sách `contains`; kiểm `moiBangCoTienToCoMotSequence` vẫn bỏ qua bảng không có sequence như `dang_nhap_sai_ip`); `NhatKyTraCuuIntegrationTest` (danh sách loại có thứ tự, thêm loại mới sau `AUTH_CHAN_IP_DANG_NHAP`); mọi chỗ gọi `QuenMatKhauService.yeuCau` một tham số |

**Luồng yêu cầu mới** (`QuenMatKhauService.yeuCau`; `now` lấy một lần ở đầu, cắt tới micro giây như hiện tại; chỉ phần in đậm là mới):

1. **`khoaIp = KhoaIp.tu(diaChiIp)`; `luot = gioiHanIp.giuLuot(khoaIp, now)` (câu tự commit, ngoài transaction). Lỗi thì ném tiếp (AC-11).**
2. **`luot` là `DangKhoa(den)`: log INFO `lyDo=CHAN_IP`, ném `GioiHanIpQuenMatKhau.biChan(now, den)`. Không làm gì khác (AC-2).**
3. **`luot` là `LuotCuoi(den)`: log INFO `Chặn IP yêu cầu đặt lại mật khẩu`, ghi nhật ký `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU` với `ChiTietChanIp(khoaIp, den)` (ngoài transaction nên ghi ngay), rồi đi tiếp (AC-9, AC-10).**
4. Luồng 0010 như cũ: tra email, `GhiYeuCauDatLaiService.ghi` trong transaction, log kết quả. Controller trả 200 câu phản hồi chung.

**State transitions** (bộ đếm hiệu lực `c` của một khóa IP):

```
Mở (c = 0..8)  ──giữ lượt──▶ Mở (c + 1, lan_cuoi_luc = now)
Mở (c = 9)     ──giữ lượt thứ 10, vẫn xử lý──▶ Chặn (c = 0, khoa_tam_den = now + T)
Chặn           ──mọi yêu cầu──▶ Chặn (không đổi, không ghi; 429)
Chặn           ──tới khoa_tam_den──▶ Mở (c = 0)    (tính lúc đọc, không cần ghi)
Mở (c > 0)     ──T trôi qua không có lượt mới──▶ Mở (c = 0)   (tính lúc đọc)
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/auth/password-reset/request` (có sẵn) | POST | `email` không đổi; IP người gọi từ `getRemoteAddr()` | 200 `data` null, câu phản hồi chung (không đổi) | `@CongKhai` | 400 `VALIDATION_FAILED`, 403 `CSRF_REJECTED`, **429 `AUTH_RESET_IP_RATE_LIMITED` + `Retry-After`** |

`check` và `confirm` không đổi và không bị giới hạn theo IP (token 256 bit, spec 0010 Security model).

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Yêu cầu đặt lại | IP người gọi | `HttpServletRequest.getRemoteAddr()` trong `QuenMatKhauController`, đã qua `IpNguoiGoiFilter` (spec 0030 AC-13, AC-14) |
| Yêu cầu đặt lại | khóa IP | `KhoaIp.tu(diaChiIp)` (spec 0030 AC-9) |
| Yêu cầu đặt lại | ngưỡng 10, cửa sổ và thời gian chặn 60 phút | hằng `GioiHanIpQuenMatKhau` |
| Yêu cầu đặt lại | giờ hiện tại | `Clock`, lấy một lần, cắt tới micro giây (đã có trong `QuenMatKhauService`) |
| Yêu cầu bị chặn | `Retry-After` | `khoa_tam_den` của dòng IP qua `LuotThu.DangKhoa.khoaDen`, tính bằng `KhoaTamDangNhap.retryAfter` |
| Lượt thứ 10 | `chanDen` trong nhật ký và log | `LuotThu.LuotCuoi.khoaDen` (= `now + T` do câu giữ lượt đặt) |
| Nhật ký chặn IP | `dia_chi_ip` | `NguCanhYeuCauWeb` đọc `getRemoteAddr()` (đã qua filter) |
| Trang quên mật khẩu | số phút | `ceil(ApiError.retryAfter / 60)`, nhỏ nhất 1 (`ApiError` đã đọc `Retry-After` từ 0009 AC-15) |
| Trang nhật ký | nhãn loại mới | `LoaiThaoTac.nhan()`, theo đường trang `/nhat-ky` đang lấy nhãn |
| Job dọn | mốc xóa | `Instant.now(clock)` trừ `GioiHanIpQuenMatKhau.THOI_GIAN_CHAN` |

**Key invariants**:
- Kiểm IP luôn chạy trước khi tra email; khóa IP đang chặn thì không câu SQL nào chạm `nguoi_dung_he_thong` hay `yeu_cau_dat_lai_mat_khau`. Đây là điều giữ cho 429 không tiết lộ tài khoản.
- Mọi yêu cầu qua `@Valid` tính đúng một lượt; không có hoàn lượt.
- Giữ lượt là câu tự commit ngoài transaction của luồng 0010, nên transaction đó rollback cũng không trả lại lượt.
- Bảng `yeu_cau_dat_lai_ip` tách khỏi `dang_nhap_sai_ip`: chặn quên mật khẩu không chặn đăng nhập và ngược lại.
- Ba nơi gọi cũ của `CauGiuLuot` có hành vi y như trước.

**Security model**:
- `POST /password-reset/request` vẫn `@CongKhai`. Giới hạn theo IP chồng lên giới hạn theo tài khoản và trần chung của 0010, không thay chúng.
- Không lộ tồn tại: kiểm IP trước khi tra email, và 429 giống hệt nhau cho mọi email (AC-3). Giới hạn theo tài khoản vẫn trả 200 im lặng vì nó phụ thuộc email.
- Chống giả IP: dựa hoàn toàn vào spec 0029 và 0030 (Caddy ghi IP thật ở prod, backend chỉ tin header khi cờ bật).
- Dữ liệu cá nhân: bảng giữ IP thô (IPv4) hoặc tiền tố `/64` tối đa khoảng một ngày (tới lần dọn kế tiếp); không lưu email.

**Configuration required**: không có biến môi trường mới. Ngưỡng nằm ở hằng số.

**Critical test scenarios**:
- Happy path: từ khóa IP A gửi 10 yêu cầu (email khác nhau) đều 200, yêu cầu 11 trả 429 `AUTH_RESET_IP_RATE_LIMITED` với `Retry-After` 3600; khóa IP B yêu cầu cho tài khoản seed nhận 200 và GreenMail nhận đúng một email. Verifies **AC-1**, **AC-2**
- Không lộ tài khoản: khóa IP đang chặn, so status, body (bỏ `requestId`) và tập header của ba email (có tài khoản, không có, `Tạm khóa`); không có dòng mới, GreenMail không nhận gì, không dòng nhật ký nào. Verifies **AC-2**, **AC-3**
- Đếm mọi nhánh: 10 yêu cầu cho cùng một email có thật trong một phút thì chỉ một dòng được tạo và yêu cầu 11 nhận 429; trộn email không có, tài khoản `Tạm khóa` và trần chung cũng vậy. Verifies **AC-4**, **AC-8**
- Ngoài phạm vi đếm: khóa IP đang chặn, gửi email sai định dạng thì nhận 400 `VALIDATION_FAILED`, `so_yeu_cau` và `khoa_tam_den` không đổi. Verifies **AC-1**
- Cửa sổ: hai ca `Clock` +60 phút và +59 phút 59 giây; hết `khoa_tam_den` thì yêu cầu lại được, bộ đếm là 1. Verifies **AC-5**
- Song song: 30 yêu cầu từ một khóa IP, spy `timTheoEmail` đếm 10 lần gọi. Verifies **AC-6**
- Khóa IP: hai IPv4 khác nhau đếm riêng, hai IPv6 cùng `/64` đếm chung, `X-Forwarded-For` giả khi cờ tắt không đổi khóa. Verifies **AC-7**
- Nhật ký và log: lượt thứ 10 cho email có thật cho hai dòng theo thứ tự `AUTH_CHAN_IP_DAT_LAI_MAT_KHAU`, `AUTH_YEU_CAU_DAT_LAI_MAT_KHAU`; lượt thứ 10 cho email không có chỉ một dòng chặn; log bắt được có hai câu của AC-10 và không chứa email. Verifies **AC-9**, **AC-10**
- Lỗi DB: unit test với repository giả ném `DataAccessException` ở `giuLuot` thì `yeuCau` ném tiếp và repository email không được gọi. Verifies **AC-11**
- Job dọn: dòng có `lan_cuoi_luc` cũ hơn 60 phút bị xóa, dòng đang chặn còn; repository bảng IP ném lỗi thì vẫn dọn được `yeu_cau_dat_lai_mat_khau`. Verifies **AC-12**
- Test 0009 và 0030 vẫn xanh sau khi `CauGiuLuot.sql` nhận tham số mới. Verifies **AC-1**
- Frontend: Vitest cho `messageFor` với `AUTH_RESET_IP_RATE_LIMITED` có và không có `retryAfter`; form `/quen-mat-khau` hiện câu trong `role="alert"`, giữ email, không chuyển sang trạng thái đã gửi; trang `/nhat-ky` có nhãn loại mới. Verifies **AC-9**, **AC-13**
- OpenAPI: `openapi.json` có response 429 kèm header `Retry-After` ở operation `yeuCauDatLaiMatKhauEmail`; CI `git diff --exit-code` sạch. Verifies **AC-14**

## Build plan

Tracer Bullet: lát đầu chạy thật một đường mảnh từ DB tới thông báo trên trang `/quen-mat-khau` (đếm, chặn, 429, câu báo), các lát sau làm dày luật, thêm dấu vết, rồi khóa hợp đồng và tài liệu.

1. **Đường mảnh**: `V32__gioi_han_quen_mat_khau_ip.sql`; thêm tham số `cotMoc` cho `CauGiuLuot.sql` và sửa ba nơi gọi; `GioiHanIpQuenMatKhauRepository.giuLuot`, `GioiHanIpQuenMatKhau`, `GioiHanIpQuenMatKhauService.giuLuot`; bước 1 và 2 của luồng mới trong `QuenMatKhauService`; `QuenMatKhauController` truyền IP; mã `AUTH_RESET_IP_RATE_LIMITED`; `DELETE FROM yeu_cau_dat_lai_ip` trong `QuenMatKhauThu.datLai`; sửa `SchemaMigrationTest` và các chỗ gọi `yeuCau` một tham số; câu ở `error-messages.ts` và trên form. Integration test: 10 lần 200, lần 11 là 429, khóa IP khác vẫn nhận email; test 0009 và 0030 vẫn xanh. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-13**
2. **Làm dày luật**: test đếm mọi nhánh của 0010, cửa sổ trượt bằng `Clock`, 30 yêu cầu song song, hai khóa IP và IPv6 `/64`, 400 không bị đếm, lỗi DB đi thẳng ra 500. Satisfies **AC-4**, **AC-5**, **AC-6**, **AC-7**, **AC-8**, **AC-11**
3. **Nhật ký, log và dọn**: `LoaiThaoTac.AUTH_CHAN_IP_DAT_LAI_MAT_KHAU`, bước 3 của luồng mới, hai câu log, `xoaHetTacDung` và `donDep`, constructor mới và khối `try` thứ hai trong `YeuCauDatLaiCleanupJob` (sửa `QuenMatKhauDonDepIntegrationTest`), nhãn và bộ lọc trên `/nhat-ky` (sửa `NhatKyTraCuuIntegrationTest`). Satisfies **AC-9**, **AC-10**, **AC-12**
4. **Khóa lại**: khai 429 cho `yeuCauDatLaiMatKhauEmail`, sinh lại `openapi.json` và `schema.d.ts`; lệnh gỡ chặn trong `README`; viết `verify.md`. Satisfies **AC-14**, **AC-15**

## Consequences

**Positive**:
- Một nơi không còn gửi được quá 10 email đặt lại mỗi giờ tới hộp thư người khác; muốn đốt trần chung 100 mỗi giờ phải có ít nhất 10 IP.
- Người dùng chung mạng bị chặn nhầm thấy câu báo rõ kèm số phút, thay vì chờ một email không bao giờ tới.
- Không thêm thư viện; bảng, câu SQL, job dọn và câu báo trên giao diện đều theo mẫu đã chạy của 0009 và 0030.

**Negative / tradeoffs**:
- Nhiều người sau một NAT (mạng tòa nhà) dùng chung 10 yêu cầu; bị chặn thì chờ tới 60 phút, chỉ gỡ sớm được bằng lệnh SQL (AC-15). *(Spec [0032](../0032-go-chan-ip/index.md) đã thêm màn hình gỡ chặn `/chan-ip`.)*
- Bộ đếm chỉ về 0 sau 60 phút không có yêu cầu nào, nên ở một mạng đông người mà yêu cầu rải đều (mỗi lần cách nhau dưới 60 phút) thì vẫn cộng dồn tới 10.
- Ở dev và bản demo trên Docker Desktop mọi người chung một IP, nên 10 yêu cầu chặn tất cả; giới hạn chỉ phân biệt được người dùng khi chạy trên máy chủ Linux nhận kết nối trực tiếp (như 0030).
- Kẻ có từ 10 IP trở lên (botnet, đổi IPv4 liên tục) vẫn đốt được trần chung 100 mỗi giờ, và khi đó mọi người thật đều nhận 200 mà không có email. Giới hạn theo IP nâng giá của cuộc tấn công, không loại bỏ nó.
- Kẻ xấu có thể giữ một IP dùng chung (mạng tòa nhà) bị chặn gần như liên tục với chi phí rất thấp: 10 yêu cầu mỗi giờ. Cách gỡ duy nhất là lệnh SQL của AC-15; màn hình gỡ chặn nằm ở Deferred của scope. *(Spec [0032](../0032-go-chan-ip/index.md) đã làm màn hình đó: Quản trị viên gỡ được ở `/chan-ip`, còn việc kẻ xấu chặn lại liên tục với chi phí thấp thì vẫn như cũ.)*
- Người thật bấm "Gửi lại" cho cùng một email mỗi 61 giây sẽ chạm giới hạn IP sau khoảng 10 phút. Câu "gửi lại sau một phút" trên form giữ nguyên; khi đó họ thấy câu 429 kèm số phút.
- Mọi yêu cầu từ một IP xếp hàng trên một dòng (`FOR NO KEY UPDATE`) trước khi tra email, và mỗi yêu cầu dùng thêm một kết nối DB cho câu tự commit; chấp nhận ở quy mô một chung cư.
- 429 cho kẻ spam biết ngưỡng và thời gian chặn. Chấp nhận, vì nó không nói gì về tài khoản.
- Mỗi yêu cầu thêm hai câu SQL tự commit (chèn dòng nếu thiếu, giữ lượt); ở quy mô một chung cư không đáng kể.
- DB lỗi ở bước giữ lượt thì yêu cầu trả 500 thay vì đi tiếp; đúng chủ ý (AC-11) nhưng là một chỗ hỏng mới của trang này.
- Ngưỡng nằm ở hằng số, đổi phải build lại.

**Neutral**:
- `CauGiuLuot.sql` có thêm một tham số; ba nơi gọi cũ đổi một dòng.
- Hợp đồng của `POST /password-reset/request` có thêm 429; client cũ không biết mã này vẫn hiện câu chung theo status của `messageFor`.
- 0010 AC-2 ("mọi trường hợp bị giới hạn trả như AC-1") nay có một ngoại lệ được ghi rõ ở AC-8.

## Migration plan

**Strategy**: no migration needed (một lần triển khai).
**Phases**:
1. `V32` tạo bảng rỗng; code mới đếm từ 0.
**Rollback**: revert commit. Bảng `yeu_cau_dat_lai_ip` ở lại vô hại; cần sạch thì thêm một `V<n>` xóa bảng.
**Risks**: quên đặt `APP_PROXY_TIN_X_FORWARDED_FOR` ở prod thì mọi yêu cầu mang IP của Caddy và 10 yêu cầu của bất kỳ ai chặn tất cả; bước verify của 0030 AC-15 đã bắt lỗi này.

## Follow-up

- [ ] `/sync`: ghi chú ở spec 0010 (AC-2, AC-4 và Security model, câu "Chống spam hộp thư: AC-4") rằng spec 0031 thêm giới hạn theo IP và ngoại lệ 429; đánh dấu dòng Follow-up đầu tiên của spec 0030 là đã làm.
- [x] Mục Deferred "Admin xem và gỡ sớm IP bị chặn đăng nhập" trong scope nên gộp cả bảng `yeu_cau_dat_lai_ip` khi tới lượt làm. Đã làm ở spec [0032](../0032-go-chan-ip/index.md) (loại chặn `QUEN_MAT_KHAU`).
- [ ] Nếu trần chung 100 mỗi giờ thực sự bị đốt (log WARN `GIOI_HAN_CHUNG` xuất hiện), cân nhắc CAPTCHA trên `/quen-mat-khau`; cần qua `/architect`.
