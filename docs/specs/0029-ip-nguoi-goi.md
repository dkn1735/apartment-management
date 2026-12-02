# 0029. IP người gọi lấy từ kết nối, không tin header chuyển tiếp

**Date**: 2026-12-03
**Status**: Accepted

## Summary

Backend thôi tin header `X-Forwarded-For` (header mà proxy dùng để báo IP gốc của người dùng). Lý do: header này do trình duyệt tự gửi, Next.js chuyển nguyên sang backend, nên ai cũng ghi được IP giả vào nhật ký, phiên đăng nhập và `vnp_IpAddr`. Từ nay "IP người gọi" là địa chỉ của kết nối TCP tới backend: không giả được, nhưng chỉ là IP của Next.js. Khi build, bạn đổi một dòng cấu hình, sửa các chú thích đang nói sai, và thêm một test khóa hành vi này.

## Context

Ba nơi ghi IP người gọi, cả ba qua `HttpServletRequest.getRemoteAddr()`:
- phiên đăng nhập `phien_dang_nhap.dia_chi_ip` (spec 0004, `AuthController.thietBi`)
- nhật ký kiểm toán `nhat_ky_he_thong.dia_chi_ip` (spec 0007, `NguCanhYeuCauWeb`)
- tham số `vnp_IpAddr` trong URL cổng VNPAY (spec 0028, `ThanhToanTrucTuyenController`)

`application.yml` đặt `server.forward-headers-strategy: framework` từ commit đầu. Khi đó Spring thay `getRemoteAddr()` bằng phần tử **đầu tiên** của `X-Forwarded-For`, nhận từ bất kỳ ai. Spec 0004 và 0007 ghi rằng IP chỉ giả được khi cổng 8080 lộ ra ngoài. Điều đó sai, theo thí nghiệm ngày 2026-12-03:

- Trên Next.js 16.4.6 (`next dev`, rewrites `/api/:path*`), một echo server đứng ở vị trí backend nhận được:
  - trình duyệt gửi `X-Forwarded-For: 9.9.9.9` → backend nhận đúng `9.9.9.9`, không có gì nối thêm;
  - trình duyệt gửi hai dòng header → Next gộp thành một chuỗi, giữ nguyên các giá trị;
  - không có header → backend không nhận `X-Forwarded-For`; Next chỉ thêm `x-forwarded-host`;
  - peer TCP (địa chỉ kết nối) luôn là `127.0.0.1`.
- Với backend thật và `framework`, đăng nhập qua `:3000` kèm `X-Forwarded-For: 9.9.9.9` ghi `dia_chi_ip = 9.9.9.9` vào nhật ký.
- `/check verify` của 0028 thấy `vnp_IpAddr=1.2.3.4` khi gửi header giả.

Không bước nào trong chuỗi (trình duyệt, Next.js, backend) ghi ra một giá trị IP mà backend tin được. Vì vậy mọi quy tắc đọc `X-Forwarded-For`, kể cả theo danh sách proxy tin cậy (Tomcat `RemoteIpValve`) hay theo số bước proxy, đều giả được qua đường công khai. Bạn đã chốt IP người gọi **chỉ để tham khảo**: không dùng để chặn hay cho phép, giống điều 0004 đã ghi. Không có code nào đọc scheme hay host chuyển tiếp (`getScheme`, `isSecure`, `ServletUriComponentsBuilder`); link email dựng từ `app.public-url` (spec 0010).

## Requirements

**User stories**:
- Là kế toán hoặc quản trị viên đọc nhật ký, tôi muốn cột IP không bị người dùng ghi giá trị tùy ý, để nhật ký không chứa dữ liệu bịa.

**Acceptance criteria**:
- **AC-1**: `server.forward-headers-strategy` là `none`. Khóa này chỉ có một chỗ, `application.yml:65`; `application-dev.yml`, `application-prod.yml`, `src/test/resources` và `docker-compose.prod.yml` không ghi đè (đã kiểm 2026-12-03), nên "mọi profile" nghĩa là sửa đúng dòng đó. Không code nào trong `backend/src/main` đọc `X-Forwarded-*`, `X-Real-IP` hay `Forwarded`.
- **AC-2**: Request có `remoteAddr = 10.0.0.5` và `X-Forwarded-For: 9.9.9.9` ghi `10.0.0.5` (không phải `9.9.9.9`) ở cả ba nơi: `phien_dang_nhap.dia_chi_ip` sau đăng nhập, `nhat_ky_he_thong.dia_chi_ip` của `AUTH_DANG_NHAP_THANH_CONG`, và `vnp_IpAddr` trong `url_thanh_toan` của yêu cầu tạo bằng `POST /api/v1/payments/create-intent` (cổng `vnpay`).
- **AC-3**: Tìm `forward-headers|X-Forwarded|getRemoteAddr` trong `backend/src/main`, `docs/specs` và `docs/scope` không còn câu nào trái với spec này (ví dụ "IP trình duyệt mà Next.js chuyển tiếp", "chỉ giả được khi gọi thẳng cổng 8080"). Những chỗ đã biết lúc viết spec:
  - code: chú thích trong `AuthController.thietBi`, javadoc của `NguCanhYeuCauWeb`;
  - 0004: `index.md` (bảng Value sourcing dòng 183, Consequences dòng 278), `verify.md:46`;
  - 0007: `index.md` (AC-1 dòng 21, bảng dòng 146, Consequences dòng 165), `verify.md:32` (bước gửi `X-Forwarded-For` qua Next viết lại thành: gửi header giả qua Next, `dia_chi_ip` vẫn là IP kết nối);
  - 0028: `index.md:188`, `verify.md` dòng `vnp_IpAddr` (viết lại thành "bằng IP kết nối, bỏ qua `X-Forwarded-For` theo 0029");
  - 0009 `index.md:248` và `scope.md` mục "Giới hạn đăng nhập theo IP": thêm "xem 0029, cần reverse proxy (Option 2)".
  Các câu sửa thành "IP kết nối theo spec 0029". `docs/reviews/` là ghi chép lịch sử, giữ nguyên.

## Options considered

### Option 1: Không tin header (`none`)
Bỏ xử lý header chuyển tiếp; `getRemoteAddr()` là IP kết nối TCP.
**Pros**: không giả được ở mọi môi trường; một dòng cấu hình, không thêm code.
**Cons**: mọi nơi ghi IP của Next.js (`127.0.0.1` ở dev, IP container frontend ở Docker), nên cột IP không phân biệt được người dùng.

### Option 2: Reverse proxy trước Next.js
Thêm Caddy hoặc nginx ở bản prod, ghi `X-Forwarded-For` từ địa chỉ kết nối (ghi đè, không nối); backend đọc phần tử bên phải nhất khi một biến số bước proxy bật.
**Pros**: cách duy nhất có IP thật; mở đường cho giới hạn theo IP của 0009.
**Cons**: thêm một container và cấu hình phải giữ đúng; dev vẫn chỉ có IP kết nối; cần kiểm thêm `next start` chuyển header y nguyên như `next dev`.

### Option 3: Giữ `framework`, ghi rõ là giả được
Không đổi code, chỉ sửa câu chữ trong spec.
**Pros**: không công sửa; giữ IP thật khi không ai cố giả.
**Cons**: nhật ký kiểm toán chứa giá trị người dùng tự khai; `vnp_IpAddr` gửi VNPAY một IP bịa.

### Option 4: Tin theo danh sách proxy hoặc số bước proxy
`native` với `RemoteIpValve`, hoặc filter lấy phần tử thứ N từ phải.
**Pros**: quen thuộc, có sẵn trong Tomcat.
**Cons**: chỉ đúng khi proxy nối IP nó thấy; Next.js không làm vậy, nên vẫn giả được qua `:3000`. Ở dev, proxy và người dùng cùng là `127.0.0.1`, danh sách tin cậy không phân biệt được.

## Decision

**Chosen option**: Option 1: Không tin header (`none`).

IP người gọi trong toàn backend là `HttpServletRequest.getRemoteAddr()` với `server.forward-headers-strategy: none`, tức địa chỉ kết nối TCP; IP này chỉ để tham khảo.

## Rationale

IP chỉ để tham khảo, nên giá trị ít thông tin mà đúng tốt hơn giá trị chi tiết mà bịa được, nhất là trong nhật ký kiểm toán của thao tác tiền (0027, 0028). Thí nghiệm cho thấy không có hop nào đáng tin, nên Option 4 không cứu được, còn Option 3 để nguyên lỗi. Option 2 là đường đúng khi cần IP thật, nhưng đồ án hai người chưa có yêu cầu nào dùng IP để quyết định; thêm hạ tầng lúc này là trả chi phí cho nhu cầu chưa có. Option 1 đóng lỗ ngay bằng một dòng, và khi 0009 làm giới hạn theo IP, Option 2 vẫn chồng lên được. Nó cũng không phụ thuộc cách Next.js xử lý header: thí nghiệm chỉ chạy `next dev`, nhưng `none` vẫn đúng với `next start` ở bản prod, nên việc kiểm `next start` trong Follow-up không chặn việc gì.

## Standard definition

**Canonical pattern**:
```yaml
# application.yml
server:
  # IP người gọi là địa chỉ kết nối TCP (spec 0029). Không tin X-Forwarded-For: Next.js
  # chuyển nguyên header của trình duyệt nên giá trị đó giả được.
  forward-headers-strategy: none
```
```java
// Mọi nơi cần IP người gọi: đọc thẳng getRemoteAddr(). Cột dia_chi_ip giữ quy tắc cắt
// 45 ký tự hiện có; vnp_IpAddr giữ nguyên không cắt (IP của Tomcat dài tối đa 39 ký tự).
String ip = request.getRemoteAddr(); // IP kết nối (spec 0029), thường là IP của Next.js
```

**Replaces**:
- `forward-headers-strategy: framework` (và `native`).
- Chú thích "getRemoteAddr đã qua forward-headers-strategy, nên là IP trình duyệt mà Next.js chuyển tiếp" trong `AuthController.thietBi`.
- Javadoc "(đã qua `forward-headers-strategy`)" trong `NguCanhYeuCauWeb`.
- Câu "giả được nếu gọi thẳng cổng 8080" (0004) và "chỉ đúng khi chỉ Next.js gọi được backend" (0007): IP giả được cả qua Next.js.
- Dòng `vnp_IpAddr` "(không tin `X-Forwarded-For`, như spec 0009)" trong 0028: spec 0009 không quyết định điều đó.

**Enforcement**:
- Test integration (Testcontainers, MockMvc của Boot) với `remoteAddr = 10.0.0.5` và header `X-Forwarded-For: 9.9.9.9`:
  - ca `ipLaDiaChiKetNoiKhongPhaiXForwardedFor` trong `NhatKyDangNhapIntegrationTest` (lớp này đã đặt `setRemoteAddr` ở dòng 154): kiểm `phien_dang_nhap.dia_chi_ip` và dòng nhật ký `AUTH_DANG_NHAP_THANH_CONG`;
  - một ca trong `CongVnpayIntegrationTest` (đã chạy cổng `vnpay`): giải mã `url_thanh_toan` của yêu cầu vừa tạo, kiểm `vnp_IpAddr`. Không dùng `KyVnpayTest`, vì nó ký với IP cố định và không chứng minh nguồn IP.
  - Viết hai ca này trước, chạy với `framework` và thấy chúng **đỏ**, rồi mới đổi sang `none`. Ca không đỏ nghĩa là MockMvc không đi qua filter của Boot, và test không bảo vệ được gì.
  Không có lint rule nào kiểm được điều này, nên test là lớp chặn mạnh nhất.
- Review: code mới cần IP gọi `getRemoteAddr()`, không đọc `X-Forwarded-*` trong `backend/src/main` (dưới `none` các header này không còn bị gỡ khỏi request).
- Đã kiểm, không cần tìm lại: cookie `Secure` đọc từ `app.security.cookie-secure` (`AuthCookies`), không từ `request.isSecure()`; `backend/src/main` không gọi `getScheme`, `isSecure`, `getServerName`, `sendRedirect` hay `ServletUriComponentsBuilder`; springdoc không dựng server URL từ host chuyển tiếp.

**Rollout**: một commit riêng `fix(common): ...` trên nhánh hiện tại `feat/thanhtoan` (verify của tính năng 31 đang chờ nó), gồm cấu hình, hai chú thích, hai ca test, và sửa câu chữ theo AC-3. Không có dữ liệu cũ phải sửa: các dòng IP đã ghi giữ nguyên, có thể đã bị giả.

**Exceptions**: Không có.

## Consequences

**Positive**:
- `dia_chi_ip` và `vnp_IpAddr` không còn nhận giá trị do người dùng tự khai.
- Bớt một cơ chế (Spring `ForwardedHeaderFilter`) khỏi chuỗi xử lý request.

**Negative / tradeoffs**:
- Cột IP gần như luôn là IP của Next.js: `127.0.0.1` ở dev, IP container frontend trong mạng Docker ở prod. Nhật ký không còn phân biệt được người dùng theo IP.
- `vnp_IpAddr` gửi VNPAY là IP nội bộ. VNPAY coi trường này là thông tin, nhưng chưa kiểm trên sandbox.
- Giới hạn theo IP (0009 Follow-up) không làm được nếu chưa có Option 2.

**Neutral**:
- Gọi thẳng backend (test, Swagger ở dev) ghi đúng IP của máy gọi.
- `X-Forwarded-Host` và `X-Forwarded-Proto` cũng thôi được áp dụng; hiện không code nào dùng.

## Follow-up

- [ ] Khi làm giới hạn theo IP cho `POST /auth/login` (0009), thiết kế lại theo Option 2 qua `/architect`, và trước đó kiểm `next start` có chuyển `X-Forwarded-For` y nguyên như `next dev` không.
- [ ] Lần chạy VNPAY sandbox đầu tiên: xác nhận sandbox nhận `vnp_IpAddr` là IP nội bộ (`127.0.0.1`, `172.x`, hoặc `0:0:0:0:0:0:0:1` khi Next nối tới backend qua `::1` trên Windows). Nếu sandbox từ chối IPv6, cân nhắc chuẩn hóa loopback IPv6 thành `127.0.0.1` cho riêng trường này. Không chặn việc gì, vì cổng mặc định là `gia-lap`.
