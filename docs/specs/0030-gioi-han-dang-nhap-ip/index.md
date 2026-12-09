# 0030. Giới hạn đăng nhập theo IP: Caddy ghi IP thật, backend giữ lượt theo IP trước mọi bước của đăng nhập

**Date**: 2026-12-09
**Status**: Accepted

## Summary

Spec này chặn kiểu dò mật khẩu rải trên nhiều tài khoản từ cùng một nơi: một IP sai 20 lần (giữa các lần không cách nhau quá 15 phút) thì bị chặn đăng nhập 15 phút, người ở IP khác vẫn vào bình thường. Để backend biết IP thật, bản prod thêm Caddy (một reverse proxy, máy chủ trung gian đứng trước) làm cửa duy nhất mở ra ngoài; Caddy bỏ `X-Forwarded-For` (header báo IP gốc) do trình duyệt tự gửi và tự ghi IP kết nối thật, còn backend chỉ đọc header đó khi một cờ cấu hình được bật. Bộ đếm theo IP lưu ở một bảng mới và dùng lại đúng câu "giữ lượt" của spec 0009, chạy trước cả khóa theo tài khoản. Nhờ vậy một IP đã bị chặn không còn tiêu lượt của tài khoản người khác.

## Requirements

**User stories**:
- Là cư dân, tôi muốn kẻ dò không thể thử mật khẩu rải trên hàng loạt số điện thoại từ cùng một máy.
- Là cư dân, tôi muốn kẻ dò không khóa được tài khoản của tôi mãi khi IP của họ đã bị chặn.
- Là cư dân dùng chung mạng của tòa nhà, tôi muốn biết vì sao mình không đăng nhập được và phải chờ bao lâu.
- Là Admin đọc nhật ký, tôi muốn thấy IP nào bị chặn và lúc nào, với IP thật chứ không phải IP do người dùng tự khai.

**Thuật ngữ dùng trong spec**:
- **IP người gọi**: `HttpServletRequest.getRemoteAddr()`. Khi filter tắt, đây là IP kết nối TCP (spec 0029). Khi filter bật, đây là IP do Caddy ghi (AC-14).
- **Khóa IP**: chuỗi chuẩn hóa từ IP người gọi theo AC-9, là khóa của bảng `dang_nhap_sai_ip`.
- **Đang chặn**: `dang_nhap_sai_ip.khoa_tam_den` lớn hơn giờ `Clock`.
- **Giữ lượt IP**: câu `CauGiuLuot` của spec 0009 chạy trên `dang_nhap_sai_ip`, với `N` = 20 (`GioiHanIpDangNhap.SO_LAN_SAI_TOI_DA`) và `T` = 15 phút (`GioiHanIpDangNhap.THOI_GIAN_CHAN`, vừa là thời gian chặn vừa là cửa sổ đếm).
- **Bộ đếm hiệu lực**: như 0009, `so_lan_sai` nếu `lan_sai_cuoi_luc` lớn hơn giờ `Clock` trừ `T`, ngược lại 0. Tức là bộ đếm về 0 khi 15 phút không có lượt nào được giữ mà chưa hoàn; đây không phải cửa sổ cố định "20 lần trong 15 phút bất kỳ".
- **Mật khẩu khớp**: `MatKhauService.khop` trả `true` cho tài khoản có thật (nhánh thành công và nhánh 403 `AUTH_ACCOUNT_LOCKED`).
- **Hoàn lượt IP**: trả lại lượt vừa giữ khi mật khẩu khớp (AC-3).

**Acceptance criteria**:

- **AC-1**: Mỗi lần gọi `POST /api/v1/auth/login` qua được `@Valid` của `DangNhapRequest` giữ một lượt IP trước mọi bước khác của `DangNhapService` (trước `TaiKhoanDangNhap.parse`, trước khi tìm tài khoản, trước giữ lượt của 0009, trước bcrypt). Lượt thứ 1 tới 19 trong cửa sổ không đổi response nào so với hôm nay. Lượt thứ 20 đặt `khoa_tam_den` = giờ `Clock` (cắt tới micro giây) cộng 15 phút và `so_lan_sai` = 0. Nếu lượt đó kết thúc bằng một lỗi (không phải mật khẩu khớp) thì response là 429 `AUTH_IP_RATE_LIMITED` (AC-5, AC-6). Request bị `@Valid` hoặc lỗi đọc JSON từ chối (400 `VALIDATION_ERROR` hoặc lỗi body của spec 0001) không giữ lượt và không bị chặn, kể cả khi khóa IP đang chặn; chúng không chạy bcrypt nên không giúp đoán mật khẩu.
- **AC-2**: Khi khóa IP đang chặn, mọi lần đăng nhập qua được `@Valid` từ khóa IP đó (mật khẩu đúng hay sai, định danh có thật, ảo hay sai định dạng) trả 429 `AUTH_IP_RATE_LIMITED` với `Retry-After` là số giây còn lại. Lần đó không chạy bcrypt hay `soKhopGia`, không đổi bộ đếm của tài khoản hay định danh ảo (0009), không ghi nhật ký kiểm toán, không đặt cookie, không tạo phiên. Lần thử trong lúc chặn không kéo dài thời gian chặn. Khóa IP khác không bị ảnh hưởng: cùng lúc đó, một khóa IP khác đăng nhập đúng vẫn thành công.
- **AC-3**: Mật khẩu khớp thì hoàn lượt IP trước khi đi tiếp (trước `taoPhien` ở nhánh thành công, trước khi ném 403 ở nhánh `AUTH_ACCOUNT_LOCKED`), bằng một câu tự commit. Hoàn lượt trả lại cả `so_lan_sai` lẫn `lan_sai_cuoi_luc` về giá trị trước lượt đó (`:cu`, đọc từ câu giữ lượt, xem `KetQuaGiuLuot.lanSaiCu` ở Feature design), để một lần đăng nhập đúng không kéo dài thời gian đếm của các lần sai trước:
  - lượt này là lượt thứ 20 (vừa đặt chặn tới `den`): `UPDATE dang_nhap_sai_ip SET khoa_tam_den = NULL, so_lan_sai = :n - 1, lan_sai_cuoi_luc = CAST(:cu AS timestamptz) WHERE khoa_ip = :khoa AND khoa_tam_den = CAST(:den AS timestamptz)`;
  - lượt thường: `UPDATE dang_nhap_sai_ip SET so_lan_sai = so_lan_sai - 1, lan_sai_cuoi_luc = CASE WHEN lan_sai_cuoi_luc = CAST(:now AS timestamptz) THEN CAST(:cu AS timestamptz) ELSE lan_sai_cuoi_luc END WHERE khoa_ip = :khoa AND so_lan_sai > 0 AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))` (có lượt khác chen vào sau thì giữ mốc của lượt đó).
  Đăng nhập đúng không bao giờ đưa bộ đếm về 0: sai 19 lần, đăng nhập đúng một lần, rồi sai thêm một lần thì bị chặn ngay ở lần sai đó. Đăng nhập đúng cũng không giữ bộ đếm sống: sai 1 lần, sau đó mỗi 10 phút có một lần đăng nhập đúng, thì 15 phút sau lần sai đó bộ đếm hiệu lực là 0.
- **AC-4**: Lần thử bị khóa tạm tài khoản chặn lại (0009, `LuotThu.DangKhoa`, 429 `AUTH_TOO_MANY_ATTEMPTS`) vẫn tính một lượt IP (không hoàn). Điều này thay câu "không ghi gì vào DB" ở spec 0009 AC-2: lần đó nay ghi đúng một thứ là bộ đếm của khóa IP. Mọi điều khác ở 0009 AC-2 giữ nguyên.
- **AC-5**: Khi lượt IP là lượt thứ 20 và request kết thúc bằng lỗi, response là 429 `AUTH_IP_RATE_LIMITED` thay cho lỗi của nhánh tài khoản (401 `AUTH_INVALID_CREDENTIALS`, 429 `AUTH_TOO_MANY_ATTEMPTS`). Các tác dụng khác của nhánh tài khoản vẫn xảy ra như 0009: tăng bộ đếm tài khoản hay định danh ảo, dòng nhật ký `AUTH_DANG_NHAP_THAT_BAI`, và `AUTH_KHOA_TAM_DANG_NHAP` nếu đó cũng là lượt cuối của tài khoản. Nhánh 403 `AUTH_ACCOUNT_LOCKED` không thuộc trường hợp này vì mật khẩu đã khớp và lượt đã được hoàn (AC-3). Trong khoảng một lần bcrypt (khoảng 250 ms) giữa lượt thứ 20 và lúc nó được hoàn vì mật khẩu khớp, request khác từ cùng khóa IP nhận 429 dù lệnh chặn sau đó bị gỡ; chấp nhận.
- **AC-6**: Response 429 theo vỏ bọc lỗi của spec 0001: `errorCode` `AUTH_IP_RATE_LIMITED`, `message` "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ít phút.", `errors` `[]`, có `requestId`, không có `data`. Header `Retry-After` tính bằng `KhoaTamDangNhap.retryAfter(now, khoaTamDen)` (số nguyên giây, làm tròn lên, nhỏ nhất 1). Với định danh có thật, định danh ảo và chuỗi sai định dạng ở cùng thời điểm chặn, status, body (trừ `requestId`) và tập header giống hệt nhau.
- **AC-7**: Bộ đếm về 0 sau `T` không có lượt nào (như 0009 AC-18): sai 19 lần, tăng `Clock` thêm 15 phút, sai lần nữa thì trả 401 và `so_lan_sai` là 1. Sai 19 lần, tăng `Clock` thêm 14 phút 59 giây, sai lần nữa thì bị chặn (429 `AUTH_IP_RATE_LIMITED`). Hết `khoa_tam_den` (so bằng `<=` với giờ `Clock`) thì khóa IP đăng nhập lại được và bộ đếm bắt đầu từ 1.
- **AC-8**: Gửi song song 40 request sai mật khẩu từ cùng một khóa IP đang ở bộ đếm 0, mỗi request một định danh khác nhau (lẫn có thật và ảo): bcrypt cộng `soKhopGia` chạy đúng 20 lần, đúng 21 response là 429 `AUTH_IP_RATE_LIMITED` (20 lần bị chặn cộng lượt thứ 20), 19 response còn lại là 401, và sau cùng `khoa_tam_den` khác `NULL`.
- **AC-9**: Khóa IP tính từ IP người gọi bằng `KhoaIp.tu(String)`, không tra DNS:
  - bỏ phần zone (`%...`) nếu có, rồi phân tích bằng `InetAddress.ofLiteral`;
  - IPv4 giữ nguyên dạng `getHostAddress()` (`203.0.113.7`);
  - IPv4 viết dạng IPv6 (`::ffff:203.0.113.7`) đổi về IPv4 (`ofLiteral` đã trả `Inet4Address` cho dạng này; test vẫn giữ ca này);
  - IPv6 giữ 64 bit đầu, 64 bit sau đặt 0, viết `getHostAddress()` của địa chỉ đó cộng `/64` (`2001:db8:1:2:0:0:0:0/64`; `::1` thành `0:0:0:0:0:0:0:0/64`);
  - chuỗi không phân tích được (không xảy ra với Tomcat, chỉ để an toàn) dùng khóa `0.0.0.0` và log WARN `Không đọc được IP người gọi, dùng khóa 0.0.0.0` (không kèm chuỗi gốc).
- **AC-10**: Nhật ký kiểm toán (spec 0007): khi lượt thứ 20 kết thúc bằng lỗi (AC-5), ghi đúng một dòng `AUTH_CHAN_IP_DANG_NHAP` (nhãn "Chặn đăng nhập từ một địa chỉ IP"), `maNguoiThucHien` `null`, đối tượng `DoiTuongTacDong.diaChiIp()` (lưu là `DiaChiIp`), chi tiết `ChiTietChanIp { khoaIp, chanDen }`. Dòng này ghi sau các dòng của nhánh tài khoản, nên lượt thứ 20 cho đúng các dòng theo thứ tự sau:
  - tài khoản có thật, mật khẩu sai: `AUTH_DANG_NHAP_THAT_BAI`, rồi `AUTH_KHOA_TAM_DANG_NHAP` (chỉ khi đó cũng là lượt cuối của tài khoản), rồi `AUTH_CHAN_IP_DANG_NHAP`;
  - tài khoản có thật đang bị khóa tạm (0009 `DangKhoa`): chỉ `AUTH_CHAN_IP_DANG_NHAP`;
  - định danh ảo hoặc chuỗi sai định dạng: `AUTH_DANG_NHAP_THAT_BAI` (người thực hiện `null`), rồi `AUTH_CHAN_IP_DANG_NHAP`. Cột `dia_chi_ip` là IP người gọi, do `NguCanhYeuCauWeb` ghi như mọi dòng. Lần thử bị chặn (AC-2) không ghi nhật ký kiểm toán. Hoàn lượt ở lượt thứ 20 (AC-3) thì không có dòng này. Chi tiết không chứa định danh, hash của định danh, hay mật khẩu. Trang `/nhat-ky` hiện đúng nhãn và có loại mới trong bộ lọc, theo cách trang đang làm với các loại có sẵn.
- **AC-11**: Log ứng dụng mức INFO: lần bị chặn ghi `Đăng nhập thất bại: lyDo=CHAN_IP, khoaIp=<khoaIp>`; lượt vừa đặt chặn mà kết thúc bằng lỗi ghi `Chặn IP đăng nhập: khoaIp=<khoaIp>, chanDen=<instant>`. Không log nào chứa định danh, hash của định danh, hay mật khẩu (giữ spec 0004 AC-16).
- **AC-12**: Job dọn chạy theo `app.security.session-cleanup-cron` (cùng lịch với `DangNhapSaiCleanupJob`) xóa dòng `dang_nhap_sai_ip` có `lan_sai_cuoi_luc <= giờ Clock trừ T` và không đang chặn. Lỗi được log ERROR (tên lỗi và thông điệp) rồi bỏ qua, như job dọn của 0009.
- **AC-13**: Khi `app.proxy.tin-x-forwarded-for` là `false` (mặc định, dev và test), hành vi của spec 0029 giữ nguyên: request có `remoteAddr = 10.0.0.5` và `X-Forwarded-For: 9.9.9.9` ghi `10.0.0.5` ở phiên, nhật ký và `vnp_IpAddr`, và đếm vào khóa IP `10.0.0.5`. Hai ca test của 0029 vẫn xanh.
- **AC-14**: Khi `app.proxy.tin-x-forwarded-for` là `true`, `IpNguoiGoiFilter` bọc request để `getRemoteAddr()` trả phần tử khác rỗng bên phải nhất của `X-Forwarded-For` (gộp mọi dòng header theo thứ tự, tách bằng dấu phẩy, bỏ khoảng trắng), nếu `InetAddress.ofLiteral` phân tích được nó. Header có mà phần tử đó không phải IP thì dùng IP kết nối và log WARN `X-Forwarded-For không hợp lệ, dùng IP kết nối` (không kèm giá trị header). Thiếu header (request nội bộ trong mạng Docker không qua Caddy) thì dùng IP kết nối và chỉ log DEBUG, để không ghi WARN cho mỗi lần gọi nội bộ. Filter chạy ngay sau `RequestIdFilter`, trước Spring Security. Ba nơi đang gọi `getRemoteAddr()` (`AuthController.thietBi`, `NguCanhYeuCauWeb`, `ThanhToanTrucTuyenController`) không đổi code mà nhận IP này. Test: `remoteAddr = 172.18.0.5`, `X-Forwarded-For: 9.9.9.9, 203.0.113.7` cho ra `203.0.113.7`; `X-Forwarded-For: abc` cho ra `172.18.0.5`.
- **AC-15**: `docker-compose.prod.yml`:
  - thêm service `proxy` (image Caddy chính thức, ghim tag phiên bản 2.x cụ thể lúc build) với `Caddyfile` ở gốc repo, mở cổng `3000:3000`;
  - service `frontend` thôi mở cổng ra ngoài;
  - `backend` có thêm `APP_PROXY_TIN_X_FORWARDED_FOR: "true"`.
  `Caddyfile` tắt HTTPS tự động, nghe `:3000`, bật access log ra stdout (directive `log`), chuyển đường `/api` và `/api/*` tới `backend:8080`, mọi đường khác tới `frontend:3000`, không khai `trusted_proxies` (nên Caddy bỏ `X-Forwarded-For` nhận từ client và ghi IP kết nối nó thấy). Kiểm trên bản prod chạy thật: đăng nhập qua `http://localhost:3000` kèm `X-Forwarded-For: 9.9.9.9` thì `nhat_ky_he_thong.dia_chi_ip` và `phien_dang_nhap.dia_chi_ip` khác `9.9.9.9` và bằng trường `request.remote_ip` của dòng log tương ứng trong `docker compose -f docker-compose.prod.yml logs proxy`. Từ máy host không gọi thẳng được `frontend` hay `backend`. Đường của backend ngoài `/api` (nếu có) đi tới `frontend` và nhận 404 của Next; Caddy trả 502 trong lúc backend chưa khởi động xong.
- **AC-19**: Gỡ chặn khi demo: `README` (phần chạy bản demo) và `verify.md` ghi rằng ở Docker Desktop mọi người dùng chung một IP, nên 20 lần sai chặn cả bản demo 15 phút, kèm lệnh gỡ `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM dang_nhap_sai_ip"` (đổi `-U`, `-d` nếu `.env` đặt `POSTGRES_USER`, `POSTGRES_DB` khác). Không thêm endpoint hay cấu hình nào cho việc này. *(Ghi chú sau: spec [0032](../0032-go-chan-ip/index.md) đã thêm trang `/chan-ip` để Quản trị viên xem và gỡ sớm IP bị chặn; lệnh SQL ở đây nay là đường dự phòng khi chính Quản trị viên bị chặn đăng nhập.)*
- **AC-16**: Trang `/dang-nhap`: khi nhận `ApiError` `AUTH_IP_RATE_LIMITED`, vùng lỗi có sẵn (`role="alert"`) hiện "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau {m} phút.", với `m = ceil(retryAfter / 60)`, nhỏ nhất 1. Thiếu `retryAfter` thì hiện câu ở AC-6. Câu được chọn trong `messageFor` của `error-messages.ts`, theo mã lỗi, như cách `AUTH_TOO_MANY_ATTEMPTS` đang làm. Nút đăng nhập không bị vô hiệu hóa. Câu gợi ý của 0009 AC-13 giữ nguyên hành vi: nó chỉ hiện sau lần 401 đầu tiên, nên nếu 429 `AUTH_IP_RATE_LIMITED` tới trước thì không có câu gợi ý. Đây là chủ ý, vì câu đó nói về khóa theo tài khoản.
- **AC-17**: Response 429 (header `Retry-After`) đã được khai ở `AuthController.dangNhap`; chỉ sửa `description` để ghi rõ hai mã `AUTH_TOO_MANY_ATTEMPTS` (khóa theo tài khoản) và `AUTH_IP_RATE_LIMITED` (chặn theo IP), và câu của header thành "Số giây còn lại tới khi mở khóa hoặc hết chặn". Sinh lại `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts`.
- **AC-18**: Câu chữ khớp hành vi mới: chú thích trong `AuthController.thietBi` và javadoc của `NguCanhYeuCauWeb` nói IP là "IP kết nối, hoặc IP do proxy ghi khi `app.proxy.tin-x-forwarded-for` bật (spec 0030)". Mục Security model của 0009 (câu "giới hạn theo IP để ngoài phạm vi") và Follow-up của 0029 (dòng Option 2) được đánh dấu là spec 0030 đã làm. `README` (phần chạy bản demo) nêu Caddy là cửa vào duy nhất ở cổng 3000.

## Decision

**Chosen option**: Option 1: bộ đếm IP trong PostgreSQL dùng lại câu giữ lượt của 0009, Caddy ghi IP thật ở bản prod, filter riêng của backend đọc IP đó khi cờ bật.

Mỗi lần đăng nhập giữ một lượt theo khóa IP trước mọi bước, hoàn lượt khi mật khẩu khớp; 20 lần sai, giữa các lần không cách nhau quá 15 phút, thì chặn khóa IP đó 15 phút với 429 `AUTH_IP_RATE_LIMITED`. Ở bản prod, Caddy là cửa vào duy nhất và chuyển `/api` thẳng tới backend.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (một migration `V31__gioi_han_dang_nhap_ip.sql`):

| Bảng | Cột | Kiểu | Ràng buộc |
|---|---|---|---|
| `dang_nhap_sai_ip` (mới) | `khoa_ip` | VARCHAR(45) | PRIMARY KEY; CHECK `khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}\|[0-9a-f:]+/64)$'` |
| | `so_lan_sai` | INTEGER | NOT NULL DEFAULT 0, CHECK `so_lan_sai >= 0` |
| | `khoa_tam_den` | TIMESTAMPTZ | NULL |
| | `lan_sai_cuoi_luc` | TIMESTAMPTZ | NULL |

Index `idx_dang_nhap_sai_ip_lan_sai_cuoi_luc` trên `lan_sai_cuoi_luc` cho job dọn. Không có khóa ngoại. Comment trên bảng: "Bộ đếm đăng nhập sai theo IP (spec 0030); IPv6 gộp theo /64". Tên cột trùng `dang_nhap_sai_dinh_danh` để `CauGiuLuot.sql("dang_nhap_sai_ip", "khoa_ip", "so_lan_sai")` chạy nguyên vẹn.

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `common.web` | `IpNguoiGoiFilter` (`OncePerRequestFilter`, `@Order(Ordered.HIGHEST_PRECEDENCE + 1)`) | Đọc `AppProperties.proxy().tinXForwardedFor()`; bật thì bọc request bằng `HttpServletRequestWrapper` ghi đè `getRemoteAddr()` (AC-14) |
| `common.config` | `AppProperties.Proxy(boolean tinXForwardedFor)` | Thuộc tính `app.proxy.tin-x-forwarded-for`, mặc định `false` trong `application.yml`, đọc từ `APP_PROXY_TIN_X_FORWARDED_FOR` |
| `auth.repository` | `GioiHanIpRepository` | `giuLuot` (INSERT ... ON CONFLICT DO NOTHING rồi `CauGiuLuot.chay`), `hoanLuot`, `xoaHetTacDung`; như `KhoaTamDinhDanhRepository` |
| `auth.service` | `KhoaIp` | Hàm thuần `tu(String) -> String` (AC-9) |
| `auth.service` | `GioiHanIpDangNhap` | Hằng `SO_LAN_SAI_TOI_DA = 20`, `THOI_GIAN_CHAN = 15 phút`, và `biChan(now, chanDen)` dựng `ApiException` 429 kèm `Retry-After` |
| `auth.repository` | `CauGiuLuot`, `KetQuaGiuLuot` | Câu SELECT cuối thêm `cu.lan_sai_cuoi_luc AS lan_sai_cu`; record thành `KetQuaGiuLuot(Instant khoaCu, Boolean vuaKhoa, Instant lanSaiCu)`. 0009 bỏ qua trường mới, hành vi không đổi |
| `auth.service` | `GioiHanIpDangNhapService` | `giuLuot(khoaIp, now) -> LuotIp(LuotThu luot, Instant lanSaiCu)`, `hoanLuot(khoaIp, LuotIp, now)`, `donDep()` |
| `auth.service` | `LuotThu` | Thêm `static LuotThu tu(KetQuaGiuLuot, Instant now, Duration t)`, chuyển từ hàm riêng trong `KhoaTamDangNhapService` để hai service dùng chung |
| `auth.service` | `DangNhapSaiCleanupJob` | Gọi thêm `GioiHanIpDangNhapService.donDep()` trong cùng lần chạy, mỗi bảng một `try` riêng |
| `auth.service` | `AuthErrorCodes` | `AUTH_IP_RATE_LIMITED` và câu của AC-6 |
| `auth.service` | `ChiTietChanIp(String khoaIp, Instant chanDen)` | Chi tiết nhật ký AC-10 |
| `nhatky.dto` | `LoaiThaoTac.AUTH_CHAN_IP_DANG_NHAP`, `DoiTuongTacDong.diaChiIp()` | Loại và đối tượng mới (`DiaChiIp`, không có mã, khớp CHECK của V11) |
| gốc repo | `Caddyfile`, `docker-compose.prod.yml` | AC-15 |
| frontend | `error-messages.ts` | Mã `AUTH_IP_RATE_LIMITED`, hàm `thongBaoChanIp(retryAfter)`, nhánh trong `messageFor` |

`DangNhapService` đang gần 200 dòng. Chuyển `ghiThatBai`, `ghiKhoaTam` và `ghiChanIp` mới sang một lớp `NhatKyDangNhap` (ghi nhật ký kèm log của luồng đăng nhập) để lớp này giữ dưới giới hạn của `AGENTS.md`.

**Luồng đăng nhập mới** (`DangNhapService.dangNhap`; `now` lấy một lần ở đầu; các bước 2 tới 7 là luồng của 0009, chỉ thêm phần in đậm):

1. **`khoaIp = KhoaIp.tu(thietBi.diaChiIp())`; `luotIp = gioiHanIp.giuLuot(khoaIp, now)`. `luotIp.luot()` là `DangKhoa` thì log `lyDo=CHAN_IP`, ném `GioiHanIpDangNhap.biChan(now, chanDen)`. Không làm gì khác (AC-2).**
2. `TaiKhoanDangNhap.parse`. Rỗng: `soKhopGia`, nhật ký `SAI_THONG_TIN`, **ném `loi(saiThongTin())`**.
3. Tìm tài khoản; giữ lượt tài khoản hoặc định danh ảo (0009).
4. Tài khoản đang khóa tạm: log như cũ, **ném `loi(KhoaTamDangNhap.quaNhieuLan(...))`** (AC-4, AC-5).
5. Không có tài khoản: `soKhopGia`, nhật ký `SAI_THONG_TIN`, **ném `loi(...)`** của lỗi 0009 (401 hoặc 429).
6. Có tài khoản, mật khẩu sai: nhật ký và khóa tạm như 0009, **ném `loi(...)`**.
7. Mật khẩu khớp: **`gioiHanIp.hoanLuot(khoaIp, luotIp, now)` trước tiên (AC-3)**, rồi nhánh 403 hoặc nhánh thành công như cũ.

`loi(ApiException loiTaiKhoan)`: nếu `luotIp.luot()` là `LuotCuoi(chanDen)` thì ghi `AUTH_CHAN_IP_DANG_NHAP`, log `Chặn IP đăng nhập`, và trả `GioiHanIpDangNhap.biChan(now, chanDen)`; ngược lại trả `loiTaiKhoan` (AC-5, AC-10, AC-11).

**State transitions** (bộ đếm hiệu lực `c` của một khóa IP):

```
Mở (c = 0..18)  ──giữ lượt──▶ Mở (c + 1, lan_sai_cuoi_luc = now)
Mở (c = 19)     ──giữ lượt thứ 20──▶ Chặn (c = 0, khoa_tam_den = now + T)
Mở (c > 0)      ──mật khẩu khớp, hoàn lượt──▶ Mở (c và lan_sai_cuoi_luc như trước lượt đó)
Chặn            ──lượt thứ 20 là mật khẩu khớp, hoàn lượt──▶ Mở (c = 19, khoa_tam_den = NULL, lan_sai_cuoi_luc như trước lượt đó)
Chặn            ──mọi lần thử──▶ Chặn (không đổi, không ghi; 429)
Chặn            ──tới khoa_tam_den──▶ Mở (c = 0)    (tính lúc đọc, không cần ghi)
Mở (c > 0)      ──T trôi qua không có lượt mới──▶ Mở (c = 0)   (tính lúc đọc)
```

**Caddyfile** (hình dạng; `/develop` ghim tag image khi viết):

```caddyfile
{
	auto_https off
}

:3000 {
	log
	@api path /api /api/*
	handle @api {
		reverse_proxy backend:8080
	}
	handle {
		reverse_proxy frontend:3000
	}
}
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/auth/login` (có sẵn) | POST | không đổi; IP người gọi từ `getRemoteAddr()` | không đổi khi thành công | `@CongKhai` | 401 `AUTH_INVALID_CREDENTIALS`, 403 `AUTH_ACCOUNT_LOCKED`, 429 `AUTH_TOO_MANY_ATTEMPTS`, **429 `AUTH_IP_RATE_LIMITED` + `Retry-After`** |

Không có endpoint mới. Mọi endpoint khác nhận IP người gọi mới qua filter nhưng không đổi hợp đồng.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Mọi request (filter bật) | IP người gọi | phần tử phải nhất của `X-Forwarded-For` do Caddy ghi; thiếu hoặc sai thì `remoteAddr` của kết nối (AC-14) |
| Mọi request (filter tắt) | IP người gọi | `remoteAddr` của kết nối (spec 0029) |
| Đăng nhập | khóa IP | `KhoaIp.tu(ThongTinThietBi.diaChiIp())` (AC-9) |
| Đăng nhập | ngưỡng 20, cửa sổ và thời gian chặn 15 phút | hằng `GioiHanIpDangNhap` |
| Đăng nhập | giờ hiện tại | `Clock`, lấy một lần, cắt tới micro giây (như 0009) |
| Đăng nhập bị chặn | `Retry-After` | `khoa_tam_den` của dòng IP (khi đang chặn) hoặc `now + T` (lượt thứ 20), qua `KhoaTamDangNhap.retryAfter` |
| Hoàn lượt | lượt này có phải lượt đặt chặn, và `den` | `LuotThu.LuotCuoi(khoaDen)` của bước 1 |
| Hoàn lượt | `lan_sai_cuoi_luc` trước lượt đó (`:cu`) | `KetQuaGiuLuot.lanSaiCu`, đọc từ CTE `cu` của câu giữ lượt (trước khi bị ghi đè) |
| Kiểm AC-15 | IP mà Caddy thấy | `request.remote_ip` trong access log của service `proxy` |
| Nhật ký chặn IP | `dia_chi_ip` | `NguCanhYeuCauWeb` đọc `getRemoteAddr()` (đã qua filter) |
| Nhật ký chặn IP | `khoaIp`, `chanDen` | khóa IP của bước 1, `khoaDen` của `LuotCuoi` |
| Trang đăng nhập | số phút | `ceil(ApiError.retryAfter / 60)`, nhỏ nhất 1 (0009 AC-15 đã đọc header) |
| Trang nhật ký | nhãn loại mới | `LoaiThaoTac.nhan()`, theo đường trang `/nhat-ky` đang lấy nhãn |
| Bản prod | IP Caddy ghi | địa chỉ kết nối mà container Caddy thấy (không có `trusted_proxies`) |

**Key invariants**:
- Không đường nào từ bên ngoài tới backend mà không qua Caddy ở bản prod: chỉ `proxy` mở cổng; `backend` và `frontend` chỉ ở mạng Docker.
- Backend chỉ tin `X-Forwarded-For` khi `app.proxy.tin-x-forwarded-for` là `true`, và chỉ lấy phần tử phải nhất. Ngoài `IpNguoiGoiFilter`, code trong `backend/src/main` không đọc `X-Forwarded-*` (giữ chuẩn của 0029).
- Giữ lượt IP luôn chạy trước giữ lượt tài khoản; khóa IP đang chặn thì không câu SQL nào chạm bảng của 0009.
- Bộ đếm theo IP chỉ giảm qua hoàn lượt của chính lượt đó, không bao giờ về 0 vì một lần đăng nhập đúng.
- Giữ lượt, hoàn lượt đều là câu tự commit ngoài transaction, như 0009.

**Security model**:
- `POST /auth/login` vẫn `@CongKhai`. Giới hạn theo IP chồng lên khóa tạm theo tài khoản của 0009, không thay nó.
- Không lộ tồn tại: kiểm IP xảy ra trước khi tìm tài khoản, và lượt thứ 20 cho cùng một response bất kể nhánh tài khoản (AC-5, AC-6).
- Chống giả IP: Caddy không tin header của client (không khai `trusted_proxies`); backend chỉ tin header khi cờ bật, và cờ chỉ bật trong compose prod, nơi backend không mở cổng.
- Giảm từ chối dịch vụ theo tài khoản: một IP đã bị chặn không còn tăng bộ đếm của tài khoản nào (AC-2). Kẻ dò vẫn khóa được một tài khoản bằng 5 lần sai mỗi 15 phút từ một IP (dưới ngưỡng 20), nên giới hạn này làm khó việc khóa hàng loạt tài khoản chứ không chặn hẳn việc khóa một tài khoản.
- IP là dữ liệu cá nhân ở mức nhẹ: bảng giữ IP thô (IPv4) hoặc tiền tố /64 tối đa khoảng một ngày (tới lần dọn kế tiếp); nhật ký đã giữ IP từ spec 0007.

**Configuration required**:
- `APP_PROXY_TIN_X_FORWARDED_FOR`: `true` chỉ trong `docker-compose.prod.yml` (backend đứng sau Caddy). Mặc định `false`. Bật mà không có proxy ghi đè header thì ai cũng tự khai IP được.

**Critical test scenarios**:
- Happy path: từ khóa IP A sai 20 lần trên 20 định danh khác nhau thì lần 20 trả 429 `AUTH_IP_RATE_LIMITED` với `Retry-After` 900; khóa IP B đăng nhập đúng thành công; khóa IP A đăng nhập đúng vẫn 429. Verifies **AC-1**, **AC-2**, **AC-6**
- Không tiêu lượt tài khoản: khóa IP A đang chặn, gửi 10 lần sai cho một tài khoản có thật thì `so_lan_dang_nhap_sai` vẫn 0 và không có dòng nhật ký nào. Verifies **AC-2**
- Hoàn lượt: sai 19 lần, đúng 1 lần (thành công), sai 1 lần thì bị chặn; sai 19 lần, lần thứ 20 đúng thì không bị chặn và không có dòng `AUTH_CHAN_IP_DANG_NHAP`; nhánh 403 cũng hoàn lượt. Verifies **AC-3**, **AC-10**
- Hoàn lượt không giữ bộ đếm sống: sai 1 lần, đăng nhập đúng ở phút 10, sai lại ở phút 16 thì `so_lan_sai` là 1 (không phải 2). Verifies **AC-3**
- Ưu tiên lỗi: lượt thứ 20 của IP rơi đúng lần sai thứ 5 của một tài khoản thì trả 429 `AUTH_IP_RATE_LIMITED`, tài khoản vẫn bị khóa tạm, và nhật ký có đúng ba dòng theo thứ tự `AUTH_DANG_NHAP_THAT_BAI`, `AUTH_KHOA_TAM_DANG_NHAP`, `AUTH_CHAN_IP_DANG_NHAP`. Lượt thứ 20 rơi vào định danh ảo thì có đúng hai dòng. Verifies **AC-4**, **AC-5**, **AC-10**
- Ngoài phạm vi đếm: khóa IP đang chặn, gửi body thiếu `matKhau` thì nhận 400, bộ đếm IP không đổi. Verifies **AC-1**
- Song song: 40 request sai từ một khóa IP, đếm số lần bcrypt và `soKhopGia` bằng spy. Verifies **AC-8**
- Cửa sổ: hai ca `Clock` +15 phút và +14 phút 59 giây. Verifies **AC-7**
- Chuẩn hóa: bảng ca cho `KhoaIp.tu` (IPv4, `::ffff:`, IPv6 đầy đủ và rút gọn, `::1`, có zone, chuỗi rác). Verifies **AC-9**
- Filter: tắt thì ca của 0029 vẫn xanh; bật thì phần tử phải nhất, nhiều dòng header, header rác, thiếu header. Verifies **AC-13**, **AC-14**
- Prod: chạy compose prod, `curl` đăng nhập kèm `X-Forwarded-For: 9.9.9.9`, so `dia_chi_ip` với `remote_ip` trong log của `proxy`; thử gọi thẳng cổng 8080 từ host thì không kết nối được; chạy lệnh gỡ chặn của AC-19 thì đăng nhập lại được. Verifies **AC-15**, **AC-19**
- Frontend: Vitest cho `messageFor` với `AUTH_IP_RATE_LIMITED` có và không có `retryAfter`, và form đăng nhập hiện câu trong `role="alert"`. Verifies **AC-16**

## Build plan

Tracer Bullet: đường mỏng chạy thật từ DB tới màn hình trước (đếm theo IP kết nối, chạy được ở dev), rồi làm dày luật, rồi mới thêm lớp proxy cho bản prod.

1. Đường mỏng: `V31__gioi_han_dang_nhap_ip.sql`, `KhoaIp`, `GioiHanIpRepository.giuLuot`, `GioiHanIpDangNhapService.giuLuot`, `LuotThu.tu`, bước 1 và hàm `loi` trong `DangNhapService`, mã `AUTH_IP_RATE_LIMITED`, câu ở `error-messages.ts` và trang đăng nhập. Integration test: 20 lần sai thì 429, khóa IP khác vẫn vào được. Satisfies **AC-1**, **AC-2**, **AC-5**, **AC-6**, **AC-9**, **AC-16**
2. Làm dày luật: thêm `lanSaiCu` vào `CauGiuLuot` và `KetQuaGiuLuot` (test 0009 vẫn xanh), hoàn lượt ở hai nhánh mật khẩu khớp, lượt bị khóa tạm tài khoản vẫn tính, cửa sổ trượt, ca song song 40 request. Satisfies **AC-3**, **AC-4**, **AC-7**, **AC-8**
3. Nhật ký, log và dọn: tách `NhatKyDangNhap`, `LoaiThaoTac.AUTH_CHAN_IP_DANG_NHAP`, `DoiTuongTacDong.diaChiIp()`, `ChiTietChanIp`, hai dòng log, `donDep` trong `DangNhapSaiCleanupJob`, nhãn và bộ lọc trên `/nhat-ky`. Satisfies **AC-10**, **AC-11**, **AC-12**
4. IP thật: `AppProperties.Proxy`, `IpNguoiGoiFilter` với test bật và tắt (giữ hai ca của 0029). Satisfies **AC-13**, **AC-14**
5. Proxy prod: `Caddyfile` (có access log), service `proxy`, bỏ cổng của `frontend`, biến môi trường của `backend`; chạy compose prod và kiểm IP giả bằng `curl` cùng log của `proxy`. Satisfies **AC-15**
6. Khóa lại: mô tả 429 cho `/auth/login`, sinh lại `openapi.json` và `schema.d.ts`, sửa chú thích và câu chữ ở 0009, 0029, `README` (kèm lệnh gỡ chặn khi demo), viết `verify.md`. Satisfies **AC-17**, **AC-18**, **AC-19**

## Consequences

**Positive**:
- Dò rải trên nhiều tài khoản từ một nơi bị chặn sau 20 lần sai, thay vì mỗi tài khoản 5 lần không giới hạn số tài khoản.
- Kẻ dò không còn khóa hàng loạt tài khoản người khác từ một IP.
- Ở bản prod, phiên đăng nhập, nhật ký và `vnp_IpAddr` có IP thật, gỡ phần Negative chính của 0029.
- Không thêm thư viện Java nào; bảng, câu SQL và job dọn đều theo mẫu đã chạy của 0009.

**Negative / tradeoffs**:
- Thêm một container (Caddy) và một file cấu hình phải giữ đúng. Ai đó khai `trusted_proxies` hoặc mở lại cổng của `frontend` hay `backend` là mở lại lỗ giả IP.
- Nhiều người sau một NAT (mạng tòa nhà) dùng chung 20 lượt sai; khi bị chặn nhầm thì phải chờ 15 phút, chỉ gỡ sớm được bằng lệnh SQL (AC-19), chưa có màn hình. *(Spec [0032](../0032-go-chan-ip/index.md) đã thêm màn hình gỡ chặn `/chan-ip`.)*
- Bộ đếm chỉ về 0 sau 15 phút không có lần sai nào (như 0009), nên ở một mạng đông người mà lỗi gõ nhầm rải đều cả ngày thì vẫn có thể cộng dồn tới 20.
- Request bị `@Valid` từ chối không bị đếm và không bị chặn; chúng không chạy bcrypt nên không giúp đoán mật khẩu, nhưng vẫn là tải tới backend.
- Ở dev và ở bản demo chạy bằng Docker Desktop, mọi người dùng chung một IP (`127.0.0.1` ở dev; ở bản demo thường là IP cổng nối của Docker như `172.17.0.1` hoặc `192.168.65.1`, vì Docker Desktop chuyển cổng qua một proxy riêng). Giới hạn vẫn đúng về logic, nhưng chỉ phân biệt được người dùng khi chạy trên máy chủ Linux nhận kết nối trực tiếp.
- Mỗi lần đăng nhập thêm hai câu SQL (giữ lượt IP, và hoàn lượt khi đúng) và khóa dòng IP trong thời gian một câu; ở quy mô một chung cư không đáng kể.
- Kẻ có nhiều IP (botnet, đổi IPv4 liên tục) vẫn né được; IPv6 gộp /64 chỉ chặn việc đổi địa chỉ trong một mạng.
- Ngưỡng nằm ở hằng số, đổi phải build lại (giống 0009).

**Neutral**:
- Ở prod, `/api` không còn đi qua rewrites của Next.js; rewrites vẫn dùng ở dev. Giới hạn body 21MB của backend vẫn là trần, Caddy không đặt trần riêng.
- `X-Forwarded-Proto` và `X-Forwarded-Host` do Caddy ghi vẫn không được backend dùng (0029).
- Bỏ cổng của `frontend` nên trước đây ai mở thẳng `:3000` của Next thì nay mở `:3000` của Caddy, cùng địa chỉ; `APP_PUBLIC_URL` không đổi.

## Migration plan

**Strategy**: no migration needed (một lần triển khai).
**Phases**:
1. `V31` tạo bảng rỗng; code mới đếm từ 0.
2. Compose prod mới thay cổng của `frontend` bằng `proxy` trong cùng một lần `up --build`.
**Rollback**: revert commit. Bảng `dang_nhap_sai_ip` ở lại vô hại (Flyway không xóa); nếu cần sạch thì thêm một `V<n>` xóa bảng.
**Risks**: Caddy khởi động không chờ backend (compose `depends_on` không có healthcheck), nên vài giây đầu `/api` trả 502. Quên đặt `APP_PROXY_TIN_X_FORWARDED_FOR` thì mọi request ở prod mang IP của Caddy, cả hệ thống chung một bộ đếm và 20 lần sai của bất kỳ ai chặn tất cả. Bước verify của AC-15 bắt được lỗi này.

## Follow-up

- [ ] Giới hạn theo IP cho `POST /api/v1/auth/password-reset/request` (spec 0010) để chặn spam email đặt lại; cần luật đếm khác (đếm mọi yêu cầu, không phải lần sai). Nên qua `/architect`.
- [x] Admin xem và gỡ sớm IP đang bị chặn (endpoint cộng màn hình), nếu mạng tòa nhà bị chặn nhầm thường xuyên. Đã làm ở spec [0032](../0032-go-chan-ip/index.md).
- [ ] HTTPS ở Caddy (cổng 443, tên miền thật, `COOKIE_SECURE=true`) khi triển khai ra Internet.
- [ ] `/sync`: đánh dấu 0009 (AC-2 và Security model) và 0029 (Follow-up Option 2, Negative về IP của Next.js) là đã được spec này làm mới một phần.
- [ ] Root `AGENTS.md`: ghi Caddy đã bị từ chối Agent Skill và MCP (dòng `Declined:`), và lệnh compose prod nay có service `proxy`.
- [ ] Spec 0029 Follow-up về `vnp_IpAddr` IPv6: ở prod nay là IP thật của người trả, có thể là IPv6; kiểm trên VNPAY sandbox như đã ghi.
