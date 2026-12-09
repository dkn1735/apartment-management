# Review, feat/gioi-han-dang-nhap-ip, 2026-12-09

**Reviewed by**: claude-sonnet-5-5 (author on model chưa rõ)
**Scope**: 46 files (33 đã theo dõi, 13 chưa theo dõi), branch vs main (merge base e29d31a)
**Verdict**: Approve with nits

## Summary
Thay đổi thêm giới hạn đăng nhập theo IP (spec 0030): bảng `dang_nhap_sai_ip`, giữ lượt IP trước mọi bước của `DangNhapService`, hoàn lượt khi mật khẩu khớp, `IpNguoiGoiFilter` đọc phần tử phải nhất của `X-Forwarded-For` khi cờ bật, Caddy làm cửa vào duy nhất ở compose prod. Code bám sát spec, tái dùng đúng câu giữ lượt của 0009, thứ tự ưu tiên lỗi và nhật ký đúng AC-5 và AC-10, không tìm thấy lỗi đúng sai hay lỗ bảo mật chặn merge. Các vấn đề còn lại là rủi ro vận hành và vài chỗ nên siết thêm.

## Minor

### 🟡 Filter tin `X-Forwarded-For` mà không kiểm tra peer, `backend/src/main/java/vn/edu/hust/chungcu/common/web/IpNguoiGoiFilter.java:46`
**Problem**: Khi `app.proxy.tin-x-forwarded-for=true`, filter lấy IP từ header bất kể kết nối TCP đến từ đâu. An toàn của cả tính năng chỉ dựa vào việc `backend` không mở cổng trong `docker-compose.prod.yml` và Caddy không khai `trusted_proxies`.
**Why it matters**: Nếu ai đó thêm `ports` cho `backend` (để debug) hoặc đặt cờ bật ở môi trường khác, kẻ tấn công đổi `X-Forwarded-For` mỗi request sẽ né toàn bộ giới hạn IP, đồng thời làm giả `dia_chi_ip` trong nhật ký và phiên. Spec đã chấp nhận và ghi lại rủi ro này, nên không chặn merge.
**Suggested fix**: Cân nhắc phòng thủ nhiều lớp: chỉ tin header khi `getRemoteAddr()` gốc nằm trong dải riêng/loopback hoặc một danh sách CIDR cấu hình, hoặc ít nhất thêm một kiểm tra CI đơn giản (ví dụ `docker compose config` rồi xác nhận `backend` không có `ports`).

### 🟡 Bảng IP có thể phình không giới hạn khi xoay IPv6 /64, `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/GioiHanIpRepository.java:25`
**Problem**: Mỗi lần đăng nhập qua `@Valid` từ một khóa IP mới đều INSERT một dòng, và job dọn chỉ chạy theo cron hằng ngày (3 giờ sáng).
**Why it matters**: Kẻ có một khối IPv6 lớn (mỗi /64 là một khóa) có thể tạo hàng triệu dòng trong một ngày trước khi job dọn kịp chạy. Tốc độ bị giới hạn bởi băng thông và tải bcrypt nên rủi ro thấp ở quy mô chung cư, nhưng không có trần.
**Suggested fix**: Ghi nhận trong spec là rủi ro đã biết, hoặc cân nhắc gộp IPv6 theo prefix rộng hơn ở bước đếm, hoặc dọn thường xuyên hơn. Không cần làm ngay.

### 🟡 Dọn dẹp chạy cùng lúc với giữ lượt làm lượt không được đếm, `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/GioiHanIpRepository.java:25`
**Problem**: `giuLuot` gồm hai câu tự commit: `INSERT ... ON CONFLICT DO NOTHING` rồi CTE giữ lượt. Nếu job dọn xóa đúng dòng đã hết hạn giữa hai câu (dòng có sẵn nên INSERT không làm gì), CTE `cu` rỗng, `Optional.empty()` và `GioiHanIpDangNhapService.giuLuot` coi đó là lượt thường không đếm.
**Why it matters**: Cửa sổ rất hẹp (job chỉ chạy một lần mỗi ngày), hậu quả chỉ là một lượt không được tính (fail open), nên không nghiêm trọng. Cùng mẫu này đã có ở 0009.
**Suggested fix**: Nếu muốn kín, thử lại một lần khi kết quả rỗng, hoặc gộp INSERT và giữ lượt vào một câu. Hoặc ghi chú rõ trong javadoc rằng đây là hành vi chấp nhận được.

### 🟡 `DangNhapService` vượt giới hạn 200 dòng, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/DangNhapService.java:1`
**Problem**: File có 203 dòng. Spec 0030 chủ ý tách `NhatKyDangNhap` để giữ lớp dưới giới hạn của `AGENTS.md`, nhưng sau khi thêm luồng IP vẫn vượt nhẹ.
**Why it matters**: Vi phạm quy ước "mỗi lớp dưới khoảng 200 dòng", và lớp này tiếp tục là nơi dồn thêm nhánh.
**Suggested fix**: Chuyển phần dựng phiên thành công (từ băm lại tới `KetQuaDangNhap`) hoặc hàm `loi` cùng việc chọn lỗi sang một lớp nhỏ.

### 🟡 Thiếu test cho vài nhánh mới, `backend/src/test/java/vn/edu/hust/chungcu/auth/service/KhoaTamDangNhapTest.java:41`
**Problem**: (1) Test của `DangNhapSaiCleanupJob` chỉ kiểm tra nhánh lỗi của bảng định danh; không có ca bảng IP ném lỗi mà bảng định danh vẫn được dọn (AC-12 nói mỗi bảng một `try` riêng). (2) Không có test cho hoàn lượt khi có lượt khác chen vào (nhánh `CASE` giữ mốc của lượt sau trong `hoanLuotThuong`) hay `hoanLuotDatChan` khi `khoa_tam_den` không còn khớp. (3) Không có test tích hợp qua `POST /login` với IPv6 để xác nhận khóa `/64` thỏa CHECK của V31 (chỉ `KhoaIpTest` thuần).
**Why it matters**: Đây là logic rẽ nhánh, liên quan bảo mật đăng nhập. Hai ca đầu là các điều kiện race mà spec mô tả rõ nhưng chưa được khóa bằng test.
**Suggested fix**: Thêm một ca job với repo IP ném lỗi, một ca integration cho hoàn lượt khi có lượt chen và khi dòng đã đổi mốc chặn, và một ca đăng nhập với `remoteAddr` IPv6.

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/DangNhapService.java:22`, import `GioiHanIpDangNhapService.LuotIp` nằm giữa nhóm `common.error` và `nhatky`, lệch thứ tự import alphabet còn lại của file.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/GioiHanIpRepository.java:42`, dùng tên đầy đủ `java.sql.Types.TIMESTAMP_WITH_TIMEZONE` hai lần, nên import. Tương tự `KhoaIp.java:35` (`java.net.UnknownHostException`) và `GioiHanIpDangNhapIntegrationTest.java:264` (`@Autowired` kèm tên đầy đủ).
- ⚪ `Caddyfile:9`, directive `log` mặc định ghi ra stderr chứ không phải stdout như spec AC-15 mô tả; `docker compose logs` vẫn thấy, nhưng nên chỉnh câu chữ spec hoặc khai `output stdout`.
- ⚪ `docker-compose.prod.yml:61`, `proxy` không có healthcheck và Caddy không chờ backend, nên vài giây đầu `/api` trả 502 (spec đã ghi là rủi ro chấp nhận).
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/KhoaTamDangNhapService.java:45`, dòng `return ketQua.map(...)` dài sát giới hạn 120 ký tự, có thể tách dòng cho dễ đọc.

## Strengths
- Thứ tự xử lý đúng spec và không lộ tài khoản: giữ lượt IP trước `parse` và trước khi tìm tài khoản, lượt thứ 20 trả cùng một response 429 bất kể nhánh tài khoản, header `Retry-After` dựng từ `KhoaTamDangNhap.retryAfter` cho mọi nhánh.
- Atomic ở mức DB: dùng lại câu CTE `FOR NO KEY UPDATE` của 0009 nên bộ đếm an toàn khi song song, thêm `lan_sai_cu` để hoàn lượt trả đúng mốc, tránh việc đăng nhập đúng giữ bộ đếm sống.
- Thời gian luôn qua `Clock` (một `now` cắt micro giây dùng xuyên suốt, `donDep` cũng qua `Clock`), `LuotThu.tu` được tách chung nên hai service không lặp logic.
- `IpNguoiGoiFilter` nhỏ, lấy đúng phần tử phải nhất, bỏ qua dòng rỗng, gộp nhiều dòng header, rơi về IP kết nối khi header rác kèm log WARN không lộ giá trị. `KhoaIp` xử lý zone, IPv4-mapped và gộp IPv6 /64 gọn, khớp CHECK của V31.
- Migration V31 mới (không sửa file cũ), có CHECK định dạng, index cho job dọn; nhật ký `AUTH_CHAN_IP_DANG_NHAP` không chứa định danh hay mật khẩu.

## Test coverage
Tốt. `GioiHanIpDangNhapIntegrationTest` (Testcontainers, 326 dòng) phủ chặn sau 20 lần và IP khác vẫn vào được, chặn không tiêu lượt tài khoản và không ghi nhật ký, body thiếu `matKhau` không đếm, hoàn lượt ở lượt thứ 20 và nhánh 403, không giữ bộ đếm sống, ưu tiên lỗi trùng lượt cuối tài khoản kèm thứ tự nhật ký, cửa sổ ±1 giây, 40 request song song, và job dọn. Có thêm `KhoaIpTest`, `IpNguoiGoiFilterTest`, `IpNguoiGoiBatIntegrationTest` (filter chạy thật qua MockMvc), `GioiHanIpDangNhapServiceTest`, và test frontend cho `thongBaoChanIp`, form đăng nhập, trang `/nhat-ky`. Chưa được phủ: các nhánh trong mục Minor cuối (cô lập lỗi của job dọn bảng IP, hoàn lượt khi có lượt chen, IPv6 qua endpoint).
