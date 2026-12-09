# 0031. Lý do: giới hạn quên mật khẩu theo IP

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này.

## Context

Spec 0010 cho trang `/quen-mat-khau` ba lớp chống lạm dụng: mỗi tài khoản cách nhau 60 giây và tối đa 5 yêu cầu mỗi giờ, cộng một trần chung 100 dòng mỗi giờ cho cả hệ thống để giữ hạn mức gửi của Gmail. Cả ba đều im lặng (trả cùng câu 200) vì chúng phụ thuộc email, và trả khác đi sẽ tiết lộ email nào có tài khoản.

Lỗ hổng còn lại: một người từ một máy có thể gửi yêu cầu cho nhiều email khác nhau. Mỗi email có thật nhận tới 5 thư mỗi giờ, và chỉ cần 100 yêu cầu cho email có thật là trần chung đầy; từ lúc đó tới hết giờ, mọi người thật trong tòa nhà nhận 200 mà không có email. Đây là cách từ chối dịch vụ rẻ nhất của hệ thống, và nó không để lại dấu vết nào ngoài một dòng log WARN `GIOI_HAN_CHUNG`.

Spec 0030 vừa giải bài toán gần giống cho đăng nhập và để lại đúng những gì cần: IP thật ở prod (Caddy cộng `IpNguoiGoiFilter`), `KhoaIp.tu` chuẩn hóa IP và gộp IPv6 theo `/64`, và câu giữ lượt `CauGiuLuot` của spec 0009 chịu được song song. Khác biệt cốt lõi: đăng nhập đếm lần **sai** và hoàn lượt khi đúng, còn ở đây không có "đúng" hay "sai"; mọi yêu cầu đều là chi phí (một email có thể được gửi), nên phải đếm mọi yêu cầu.

Ràng buộc: không được tiết lộ email nào có tài khoản (0010 AC-2), không gửi email trong transaction (đã giữ bởi 0010), lỗi đi qua `GlobalExceptionHandler`, giờ lấy từ `Clock`. Ở dev và Docker Desktop mọi người chung một IP, nên mọi ngưỡng đều phải chịu được việc test và demo bị chặn nhầm.

## Options considered

### Option 1: Bảng bộ đếm mới chạy câu giữ lượt có sẵn, trả 429

Bảng `yeu_cau_dat_lai_ip` cùng hình dạng với `dang_nhap_sai_ip`. Mỗi yêu cầu hợp lệ chạy `CauGiuLuot` trước khi tra email; lượt thứ 10 đặt chặn 60 phút; trong lúc chặn trả 429 `AUTH_RESET_IP_RATE_LIMITED` kèm `Retry-After`.

**Pros**:
- Câu SQL đã có test song song ở 0009 và 0030; một câu khóa dòng, tăng đếm và đặt chặn, nên không có khoảng hở giữa đọc và ghi.
- Bền qua khởi động lại; job dọn theo đúng mẫu có sẵn.
- 429 cho người dùng chung mạng biết lý do và thời gian chờ, mà không lộ tài khoản vì kiểm trước khi tra email.

**Cons**:
- Cửa sổ trượt theo lượt cuối, không phải "10 trong 60 phút bất kỳ"; yêu cầu rải đều vẫn cộng dồn.
- Phải sửa chữ ký `CauGiuLuot.sql` để đặt tên cột theo đúng nghĩa.
- Thêm hai câu SQL cho mỗi yêu cầu.

### Option 2: Bảng ghi từng yêu cầu, đếm cửa sổ trượt thật

Mỗi yêu cầu chèn một dòng `(khoa_ip, tao_luc)`; đếm dòng của khóa IP trong 60 phút gần nhất, đủ 10 thì từ chối.

**Pros**:
- Đúng nghĩa "10 yêu cầu trong 60 phút bất kỳ", dễ giải thích.
- Không có trạng thái chặn riêng; hết chặn tự nhiên khi dòng cũ trôi ra khỏi cửa sổ.

**Cons**:
- Đếm rồi chèn là hai bước; song song cần khóa riêng (advisory lock hoặc khóa dòng cha), tức là viết lại đúng thứ `CauGiuLuot` đã giải.
- Bảng lớn theo số yêu cầu chứ không theo số IP; khi bị spam thì dòng tăng nhanh nhất đúng lúc hệ thống đang chịu tải.
- `Retry-After` phải tính từ dòng cũ nhất trong cửa sổ, thêm một truy vấn.

### Option 3: Bộ đếm trong bộ nhớ (Bucket4j hoặc Caffeine)

Một token bucket (giỏ lượt nạp lại theo thời gian) mỗi khóa IP, giữ trong RAM của backend.

**Pros**:
- Nhanh, không cần migration, thư viện chín muồi.
- Token bucket cho phép dồn một ít rồi nạp dần, mềm với người dùng thật.

**Cons**:
- Mất hết khi khởi động lại; ai biết lịch deploy thì chờ là được.
- Thêm thư viện và một cách giới hạn thứ hai trong cùng phân hệ `auth`, lệch với 0009 và 0030; người đọc code phải hiểu hai mô hình.
- Không chạy được nếu sau này có hơn một instance backend.

### Option 4: Như Option 1 nhưng trả 200 câu chung khi bị chặn

Đếm và chặn y như Option 1, nhưng yêu cầu bị chặn vẫn nhận đúng câu phản hồi chung của 0010.

**Pros**:
- Giữ nguyên chữ của 0010 AC-2, không đổi hợp đồng API hay giao diện.
- Kẻ spam không biết ngưỡng.

**Cons**:
- Người thật bị chặn nhầm (chung mạng tòa nhà) chờ một email không bao giờ tới và không biết phải chờ bao lâu.
- Im lặng ở đây không bảo vệ thêm điều gì: chặn theo IP không phụ thuộc email, nên 429 không lộ tài khoản.

## Rationale

Lực chi phối là chi phí của một yêu cầu: mỗi yêu cầu có thể thành một email và một phần trăm của trần chung. Vì vậy giới hạn phải bền (không mất khi khởi động lại), chịu song song (30 request cùng lúc không lọt quá 10), và chạy trước mọi việc tốn kém. Option 1 có cả ba nhờ dùng lại đúng câu đã được kiểm ở 0009 và 0030, chỉ đổi bảng và ngưỡng. Option 2 đúng nghĩa hơn về cửa sổ, nhưng phải tự giải lại bài toán song song mà `CauGiuLuot` đã giải, và bảng phình theo đúng thứ kẻ tấn công kiểm soát. Option 3 nhẹ nhất lúc viết, nhưng mở ra mô hình giới hạn thứ hai trong `auth` và mất trạng thái mỗi lần deploy.

Chọn 429 thay vì 200 im lặng (Option 4) vì bài toán lộ tài khoản đã được giải ở chỗ khác: kiểm IP chạy trước khi tra email và đếm mọi yêu cầu, nên response của khóa IP bị chặn giống hệt nhau cho mọi email. Khi đó im lặng chỉ còn hại người dùng thật. Lượt thứ 10 vẫn được xử lý để "10 yêu cầu" đúng nghĩa đen với người dùng và test, khác 0030 (ở đó lượt thứ 20 là một lần sai nên trả 429 là tự nhiên).

Ngưỡng 10 mỗi 60 phút: một người quên mật khẩu thường gửi 1 tới 3 lần, nên 10 đủ cho vài hộ chung mạng; thời gian chặn 60 phút khớp cửa sổ của trần chung, nên một IP không thể đóng góp quá 10 vào trần trong một giờ. Muốn đốt trần, kẻ tấn công cần ít nhất 10 IP. Cách gỡ chặn sớm theo đúng 0030 (lệnh SQL trong README) vì màn hình gỡ chặn đã nằm trong Deferred của scope. Lỗi DB ở bước giữ lượt cho đi thẳng ra 500 vì luồng 0010 phía sau cũng cần DB, nên bỏ qua giới hạn không cứu được yêu cầu nào mà lại mở cửa cho spam lúc DB quá tải; cách này cũng đúng quy tắc "không bắt lỗi rồi tự dựng response" của `AGENTS.md`.

Hai quyết định nhỏ đã chốt khi viết: đặt tên cột theo nghĩa yêu cầu (`so_yeu_cau`, `lan_cuoi_luc`) và cho `CauGiuLuot.sql` nhận tên cột mốc, thay vì đặt `lan_sai_cuoi_luc` cho một bảng không có lần sai nào (phương án dự phòng: giữ tên cũ để không đụng `CauGiuLuot`, rẻ hơn một dòng nhưng tên sai nghĩa sống mãi trong schema). Dòng nhật ký chặn ghi ngay sau khi giữ lượt, trước luồng 0010, để nó còn khi phần sau lỗi (phương án dự phòng: ghi sau luồng 0010, cho thứ tự "yêu cầu rồi chặn" tự nhiên hơn nhưng mất dấu vết khi luồng đó ném lỗi). Dọn bảng mới trong `YeuCauDatLaiCleanupJob` vì cùng tính năng quên mật khẩu (phương án dự phòng: `DangNhapSaiCleanupJob`, nơi đang dọn bảng IP của đăng nhập).
