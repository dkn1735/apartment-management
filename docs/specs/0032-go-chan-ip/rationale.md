# 0032. Rationale: Admin xem và gỡ sớm IP bị chặn

## Context

Spec 0030 chặn một IP 15 phút sau 20 lần đăng nhập sai, spec 0031 chặn một IP 60 phút sau 10 yêu cầu quên mật khẩu. Cả hai đếm theo khóa IP (IPv4 nguyên dạng, IPv6 gộp theo `/64`), nên mọi người sau cùng một NAT (mạng chung của tòa nhà, mạng di động) dùng chung một bộ đếm. Khi vài người gõ nhầm mật khẩu trong cùng một khoảng, cả tòa có thể bị chặn đăng nhập. Hôm nay cách gỡ sớm duy nhất là lệnh `psql` trong `README` (0030 AC-19, 0031 AC-15), xóa cả bảng và không để lại dấu vết ai đã làm.

Người gặp chuyện này là cư dân, người gọi tới là Quản trị viên. Họ cần thấy nhanh IP nào đang bị chặn, chặn loại gì, tới lúc nào, rồi gỡ đúng IP đó, không đụng các IP khác đang bị chặn đúng (có thể là kẻ dò thật). Gỡ chặn là tắt một lớp bảo vệ, nên ai gỡ và lúc nào phải nằm trong nhật ký kiểm toán (spec 0007), giống mở khóa tài khoản của 0009.

Lực ràng buộc: hai bảng bộ đếm đã có, được dọn hằng ngày, nên luôn nhỏ. Khóa IP không thuộc tòa nhà nào, trong khi Ban quản lý bị giới hạn theo tòa phụ trách. Bản demo chạy trên Docker Desktop cho mọi người chung một IP, nên chính Quản trị viên cũng có thể bị chặn. Dự án theo Tracer Bullet và mọi danh sách phải phân trang (spec 0001).

Nếu không làm, mỗi lần chặn nhầm là 15 tới 60 phút cả tòa không đăng nhập hoặc không lấy lại được mật khẩu, hoặc một người có quyền vào database chạy lệnh xóa cả bảng mà không ai biết.

## Options considered

### Option 1: Endpoint đọc và xóa trên hai bảng có sẵn, trang riêng cho Quản trị viên

`GET /api/v1/ip-blocks` gộp hai bảng bằng `UNION ALL`, chỉ trả dòng đang chặn, có phân trang, lọc loại, tìm IP. `DELETE /api/v1/ip-blocks/{loai}?khoaIp=` xóa đúng một dòng đang chặn bằng một câu `DELETE ... RETURNING`, ghi nhật ký qua `NhatKyService` sau khi commit. Trang `/chan-ip` trong ma trận, chỉ `QUAN_TRI_VIEN`.

**Pros**:
- Không migration, không thư viện mới, dùng lại toàn bộ mẫu của 0009, 0030, 0031 và trang `/tai-khoan`.
- Gỡ chính xác một cặp (loại, IP), nguyên tử, có người chịu trách nhiệm.
- Dòng đang đếm không bị đụng, nên luật đếm của 0030, 0031 giữ nguyên.

**Cons**:
- Không dùng được khi chính IP của Quản trị viên bị chặn đăng nhập.
- Thêm loại chặn thứ ba sau này phải sửa query `UNION ALL` và enum.

### Option 2: Một nút "Gỡ mọi chặn IP"

Một endpoint xóa sạch cả hai bảng, giống hệt lệnh SQL trong `README`, đặt thành một nút trên trang Tài khoản hoặc Nhật ký.

**Pros**:
- Ít code nhất: một endpoint, một nút, không danh sách, không phân trang.
- Giải quyết đúng ca bản demo bị chặn cả hệ thống.

**Cons**:
- Gỡ luôn chặn của kẻ dò thật đang bị chặn đúng, và xóa bộ đếm của mọi IP.
- Quản trị viên không thấy gì trước khi bấm, không trả lời được "IP của tôi có bị chặn không".

### Option 3: Danh sách IP tin cậy (miễn chặn) cho mạng tòa nhà

Thêm bảng hoặc cấu hình các dải IP được miễn giới hạn theo IP; Quản trị viên khai một lần cho mạng của tòa.

**Pros**:
- Mạng tòa nhà không bao giờ bị chặn nhầm nữa, không cần ai can thiệp.

**Cons**:
- Mở cửa cho chính chỗ dễ bị lợi dụng nhất: ai ở mạng tòa nhà (hoặc chiếm được một máy trong đó) dò không giới hạn, chỉ còn khóa theo tài khoản.
- IP công cộng của nhà mạng có thể đổi, danh sách sẽ sai mà không ai biết; thêm bảng, migration và màn hình quản lý.
- Không giải quyết việc xem và gỡ chặn cho mạng khác (mạng di động của cư dân).

### Option 4: Giữ nguyên, chỉ xem qua nhật ký

Quản trị viên lọc `/nhat-ky` theo `AUTH_CHAN_IP_*` để biết IP nào bị chặn, gỡ vẫn bằng SQL.

**Pros**:
- Không có code mới.

**Cons**:
- Nhật ký cho biết lúc đặt chặn, không cho biết dòng còn đang chặn không (có thể đã hoàn lượt hoặc hết hạn).
- Gỡ vẫn cần quyền vào database và không có dấu vết.

## Rationale

Option 1 trả lời đúng lực chính của Context: chặn nhầm là chuyện của một mạng cụ thể, nên Quản trị viên cần thấy và gỡ đúng mạng đó, không đụng tới những IP đang bị chặn đúng. Option 2 tiện cho bản demo nhưng biến việc gỡ thành tắt hẳn lớp bảo vệ cho cả hệ thống mỗi lần có người gọi; Option 3 chặn nhầm ít hơn nhưng đổi lại mở đường dò không giới hạn từ chính mạng đông người nhất, ngược mục tiêu của 0030. Option 4 không cho biết trạng thái hiện tại.

Đặt điều kiện "đang chặn" ngay trong câu `DELETE ... RETURNING` làm cho gỡ nguyên tử: hai Quản trị viên bấm cùng lúc thì chỉ một người gỡ được và chỉ một dòng nhật ký; gỡ dòng đã hết hạn không ghi gì. Chỉ xóa dòng đang chặn (không xóa dòng đang đếm) giữ nguyên luật đếm của 0030, 0031; sau khi gỡ, câu giữ lượt có sẵn tạo dòng mới từ 1, nên không cần code nào trong luồng đăng nhập hay quên mật khẩu.

Các lựa chọn nhỏ hơn mình đã chốt khi viết, kèm phương án thua:
- **Mã loại chặn viết hoa (`DANG_NHAP`, `QUEN_MAT_KHAU`) dùng ở cả JSON, query và đường dẫn**, giống `/roles/{vaiTro}`. Phương án thua: đường dẫn kiểu `dang-nhap` và JSON viết hoa, hai cách viết cho cùng một thứ.
- **`chanTu` và `conLaiGiay` tính ở server** từ `Clock`, để giờ máy người xem lệch không làm sai "còn lại". Phương án thua: frontend tự trừ giờ, nhanh hơn nhưng sai khi đồng hồ máy lệch.
- **`q` là IP đầy đủ (sau khi bỏ đuôi `/64`) thì đổi bằng `KhoaIp` rồi so khớp đúng, còn lại tìm chuỗi con.** Cư dân đọc IP của mình ở dạng rút gọn (`2001:db8:1:2::abcd`), và Quản trị viên có thể dán đúng giá trị đang hiện (`2001:db8:1:2::/64`), trong khi khóa lưu dạng đầy đủ; chỉ tìm chuỗi con sẽ không ra. Chuỗi chỉ có số không bị coi là IP, vì `InetAddress.ofLiteral` nhận cả dạng rút gọn như `203` (thành `0.0.0.203`). Phương án thua: chỉ tìm chuỗi con, đơn giản hơn nhưng hỏng với IPv6.
- **`DELETE` kiểm `khoaIp` bằng đúng regex của CHECK**, để giá trị rác trả 400 trước khi chạm DB. Phương án thua: để câu `DELETE` không tìm thấy và trả `daGo: false`, che mất lỗi gọi API sai.
- **Ghi nhật ký qua `NhatKyService` như mọi chỗ khác**, tức là sau commit, trong transaction riêng, lỗi chỉ được log; `GoChanIpService` vẫn mang `@Transactional` như `MoKhoaDangNhapService`, để dòng nhật ký chỉ xuất hiện khi `DELETE` đã commit. Phương án thua: ghi nhật ký cùng transaction và ném lỗi lên khi ghi hỏng, chặt hơn nhưng phải đổi `NhatKyService` cho cả hệ thống; nếu cần thì là một quyết định riêng.
- **Dùng lại `ChiTietChanIp { khoaIp, chanDen }`** cho chi tiết nhật ký gỡ. Phương án thua: một record mới cùng hai trường, trùng lặp.
- **`loai` nhận dạng `String` ở controller, kèm `@Schema(implementation = LoaiChanIp.class)`**, để lỗi đi qua vỏ `VALIDATION_FAILED` mà kiểu sinh ra vẫn là enum. Phương án thua: tham số kiểu enum, gọn hơn nhưng Spring trả lỗi đổi kiểu riêng của nó.
- **`khoaIp` ở query, không ở đường dẫn**: dấu `/` trong path bị tường lửa HTTP của Spring Security từ chối, còn `%2F` trong query thì không.
- **`Cache-Control: no-store` cho danh sách**, như response đặt lại mật khẩu, vì danh sách có IP người dùng.
- **Không tự tải lại theo chu kỳ**: danh sách thường rỗng, Quản trị viên mở trang khi có người báo; tải lại khi quay lại tab và sau khi gỡ là đủ.
