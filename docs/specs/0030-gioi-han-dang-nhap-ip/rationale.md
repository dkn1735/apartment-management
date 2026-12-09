# 0030. Rationale: giới hạn đăng nhập theo IP

## Context

Spec 0009 chặn dò mật khẩu theo từng tài khoản: sai 5 lần trong 15 phút thì khóa tài khoản đó 15 phút. Cách này có hai khe. Thứ nhất, kẻ dò thử mỗi tài khoản 4 lần rồi chuyển sang số điện thoại khác thì không bao giờ chạm khóa; với vài nghìn cư dân, đó là vài nghìn lượt đoán mỗi 15 phút từ một máy. Thứ hai, ai biết số điện thoại của một cư dân có thể giữ tài khoản đó bị khóa mãi, và làm vậy với hàng loạt tài khoản cùng lúc. Cả hai khe đều cần một bộ đếm không gắn với tài khoản, mà gắn với nơi gửi request.

Nơi gửi request hiện không biết được. Spec 0029 đặt `forward-headers-strategy: none` vì thí nghiệm cho thấy `next dev` chuyển nguyên `X-Forwarded-For` của trình duyệt sang backend, nên mọi giá trị trong header đó đều giả được. Từ đó IP người gọi là IP kết nối TCP, tức IP của Next.js: `127.0.0.1` ở dev, IP container frontend ở bản prod. Một bộ đếm theo IP lúc này sẽ đếm chung cho mọi người dùng, nên 20 lần sai của bất kỳ ai chặn tất cả. Muốn đếm theo IP thì trước hết phải có IP thật mà người dùng không tự khai được.

Các lực khác: đồ án hai người, bản demo chạy bằng một lệnh `docker compose -f docker-compose.prod.yml up --build` trên máy cá nhân (thường là Docker Desktop trên Windows). Người dùng của một chung cư thường dùng chung mạng của tòa nhà, nên nhiều người có thể ra Internet qua cùng một IP (NAT). Backend có một instance, PostgreSQL đã có, và 0009 đã có câu SQL giữ lượt chạy đúng khi song song. Tính năng mang tag GA, nên luật đếm phải chặt dưới tải song song chứ không chỉ đúng khi gửi tuần tự.

Không làm thì scope mục 32 vẫn mở, khe dò rải và khe khóa hàng loạt vẫn còn, và nhật ký kiểm toán ở prod vẫn chỉ ghi IP của Next.js.

## Options considered

### Option 1: Bộ đếm IP trong PostgreSQL, Caddy ghi IP, filter riêng ở backend

Thêm bảng `dang_nhap_sai_ip` và chạy câu `CauGiuLuot` của 0009 trên đó ở đầu luồng đăng nhập, hoàn lượt khi mật khẩu khớp. Bản prod thêm Caddy làm cửa vào duy nhất; Caddy chuyển `/api` thẳng tới backend và tự ghi `X-Forwarded-For` từ IP kết nối. Backend có `IpNguoiGoiFilter` đổi `getRemoteAddr()` sang phần tử phải nhất của header khi cờ `app.proxy.tin-x-forwarded-for` bật.

**Pros**:
- Trần cứng 20 lượt kể cả khi song song, vì cùng cơ chế khóa dòng đã kiểm ở 0009 AC-6.
- Không mất trạng thái chặn khi restart; test điều khiển được bằng `Clock`.
- Không thêm thư viện Java; ba nơi đang ghi IP tự nhận IP thật mà không sửa code.
- Caddy mặc định không tin header của client, nên chống giả mà không cần cấu hình thêm.

**Cons**:
- Thêm một container và một file cấu hình; cấu hình sai (mở lại cổng, khai `trusted_proxies`) là mở lại lỗ.
- Mỗi lần đăng nhập thêm một hoặc hai câu SQL.
- Dev vẫn chỉ có IP kết nối, nên dev đếm chung một bộ.

### Option 2: Bộ đếm trong bộ nhớ (Bucket4j hoặc Caffeine)

Giữ một map IP sang bộ đếm trong JVM, kiểm ở đầu `DangNhapService` hoặc trong một filter. Phần proxy giống Option 1.

**Pros**:
- Nhanh, không migration, không câu SQL thêm.
- Bucket4j là thư viện rate limit quen thuộc trong hệ Spring.

**Cons**:
- Restart backend là mất mọi lệnh chặn; kẻ dò chỉ cần chờ lần deploy.
- Thêm một thư viện và một kiểu đồng bộ mới bên cạnh cơ chế khóa dòng đã có, hai cách cho cùng một loại bài toán.
- Bucket4j đếm theo token chứ không theo "lần sai"; muốn hoàn lượt khi mật khẩu đúng phải tự viết thêm.

### Option 3: Rate limit ngay ở Caddy

Dùng module rate limit của Caddy để giới hạn số request tới `/api/v1/auth/login` theo IP client.

**Pros**:
- Backend không đổi gì; request bị chặn không tới được Java.
- Cấu hình tập trung một chỗ.

**Cons**:
- Caddy không biết request đó sai hay đúng, nên phải đếm mọi lần đăng nhập; cả tòa đăng nhập buổi sáng có thể chạm ngưỡng.
- Module rate limit không có trong bản Caddy chuẩn; phải build image riêng bằng `xcaddy`.
- Không có ở dev, không ghi nhật ký kiểm toán, không trả mã lỗi theo vỏ bọc của spec 0001.

### Option 4: Giữ Next.js trên đường `/api`, tin header bằng Tomcat `RemoteIpValve`

Caddy chuyển mọi đường tới Next.js; Next rewrite `/api` sang backend như hôm nay; backend bật `forward-headers-strategy: native` với danh sách proxy tin cậy là mạng Docker.

**Pros**:
- Đường đi ở prod giống dev hơn (vẫn qua rewrites).
- Dùng cơ chế có sẵn của Tomcat, không viết filter.

**Cons**:
- Phụ thuộc vào việc `next start` giữ nguyên `X-Forwarded-For` của Caddy; 0029 chỉ thử `next dev`, chưa ai kiểm bản standalone.
- Danh sách tin cậy mặc định của valve gồm cả dải mạng nội bộ, nên client trong LAN (`192.168.x`) bị xử lý khó đoán; phải viết regex riêng cho mạng Docker.
- Thêm một chặng chuyển tiếp không cần thiết.

## Rationale

Option 1 thắng vì nó giải đúng hai khe của 0009 bằng đúng công cụ đã được chứng minh trong repo. Câu giữ lượt của 0009 đã có test song song 20 request, nên dùng lại nó trên một bảng mới cho trần cứng 20 lượt gần như miễn phí. Đó là điều tag GA đòi hỏi, và Option 2 không cho được nếu không viết thêm khá nhiều. Lưu trong PostgreSQL cũng có nghĩa lệnh chặn sống qua restart, điều mà một bộ đếm trong bộ nhớ không làm được, trong khi chi phí thêm (một hoặc hai câu SQL mỗi lần đăng nhập) không đáng kể ở quy mô một chung cư.

Đếm lần sai thay vì đếm mọi request là vì mạng chung của tòa nhà. Đếm mọi request thì những người đăng nhập đúng cũng tiêu ngưỡng, nên Option 3 không dùng được dù nó gọn. Hoàn lượt khi mật khẩu khớp, thay vì đưa bộ đếm về 0, chặn được mẹo của kẻ dò có sẵn một tài khoản thật: nếu đăng nhập đúng xóa bộ đếm thì kẻ đó cứ 19 lần sai lại đăng nhập đúng một lần. Kiểm IP trước khi giữ lượt tài khoản là phần trực tiếp giảm việc khóa tài khoản người khác: khi IP đã bị chặn, request dừng trước khi chạm bộ đếm của 0009.

Về IP thật, cho Caddy chuyển `/api` thẳng tới backend loại bỏ ẩn số lớn nhất mà 0029 để lại (bản standalone của Next.js có chuyển header y nguyên không). Theo tài liệu của Caddy, khi không khai `trusted_proxies`, Caddy bỏ qua `X-Forwarded-For` nhận từ client và tự ghi IP kết nối. Vậy chỉ cần giữ Caddy là cổng duy nhất mở ra ngoài. Filter riêng, bật bằng cờ, được chọn thay cho `RemoteIpValve` vì luật của nó nằm gọn trong một lớp test được bằng MockMvc, không phụ thuộc danh sách dải mạng nội bộ. Nó cũng giữ nguyên chuẩn của 0029 ("mọi nơi đọc `getRemoteAddr()`"): ba nơi đang ghi IP không phải sửa mà tự có IP thật ở prod. Gộp IPv6 theo /64 vì một máy IPv6 thường được cấp cả dải /64 và đổi địa chỉ tùy ý; đếm từng địa chỉ thì giới hạn vô dụng với IPv6.

Cái giá được chấp nhận có ý thức: một container nữa phải cấu hình đúng, NAT của tòa nhà dùng chung 20 lượt mà không ai gỡ sớm được (15 phút là ngắn, và màn hình gỡ chặn đã được ghi vào Follow-up), và ở dev hay Docker Desktop mọi người vẫn chung một IP nên giới hạn chỉ phân biệt người dùng khi chạy trên máy chủ thật.
