# 0041. Lý do và các phương án: gộp thư cảnh báo IP theo đợt

Spec build: [index.md](index.md).

## Context

Spec 0035 gửi thư riêng ngay khi một IP chạm mức "sắp bị chặn", spec 0036 thêm thư riêng "đã bị chặn". Mỗi mức có trần 10 thư mỗi 60 phút để hộp thư không thành spam khi bị dò từ nhiều IP. Spec 0037 đưa phần vượt trần vào hàng chờ và gom thành thư tóm tắt, nhiều nhất một thư mỗi 60 phút cho cả hệ thống, job gom chạy mỗi 15 phút. Spec 0040 cho phép tắt riêng thư tóm tắt.

Khi bị dò rải (mỗi IP chỉ thử vài lần để né giới hạn của 0030, 0031), trần 10 đầy rất nhanh. Từ IP thứ 11 trong giờ đó, Quản trị viên chỉ biết qua thư tóm tắt, có thể muộn tới khoảng 75 phút. Với mức "sắp bị chặn" của đăng nhập (cửa sổ 15 phút), lúc thư tóm tắt tới thì IP thường đã bị chặn hoặc đã hết đếm, nên thông tin chỉ còn giá trị thống kê. Trần 10 lại tính theo số IP, vì mỗi thư chỉ chở một IP.

Lực kéo ngược nhau: Quản trị viên cần biết sớm về IP mới, nhưng số thư mỗi giờ phải có trần cứng mà kẻ dò không đẩy lên được. Mọi thay đổi phải giữ ba thứ đã có: luật đếm của 0030, 0031, luật "mỗi IP báo một lần mỗi đợt đếm" của 0035, và việc gửi thư không bao giờ làm hỏng luồng đăng nhập hay quên mật khẩu. Hệ thống là một modular monolith chạy một instance, các bước cảnh báo đã tuần tự hóa qua khóa advisory `KHOA_CANH_BAO_IP`, và mọi job định kỳ dùng `@Scheduled` với cron cấu hình được.

Không quyết định thì thư tóm tắt vẫn là kênh chính khi bị dò rải, và Quản trị viên tiếp tục nhận tin muộn đúng lúc cần nhanh nhất.

## Options considered

### Option 1: Nâng trần (sửa tại chỗ)

Đổi `TRAN_MOI_GIO` và `TRAN_DA_CHAN_MOI_GIO` từ 10 lên, ví dụ, 30. Mọi thứ khác giữ nguyên.

**Pros**:
- Đổi hai hằng số và vài test, gần như không có rủi ro.
- 30 IP đầu mỗi giờ được báo ngay lập tức.

**Cons**:
- Số thư tăng đúng bằng số IP: 30 thư riêng một giờ mỗi mức là spam thật sự, chính điều trần được tạo ra để chặn.
- Dò rải nặng hơn 30 IP thì quay lại đúng vấn đề cũ, chỉ muộn hơn một chút.
- Không có con số nào vừa ít thư vừa phủ nhiều IP, vì mỗi thư vẫn chỉ chở một IP.

### Option 2: Gộp theo đợt, thư đầu gửi ngay, trần theo thư (đã chọn)

IP đầu tiên vẫn có thư riêng ngay và mở một đợt 5 phút. IP chạm mức trong đợt vào đợt, job mỗi phút đóng đợt đến hạn và gửi một thư nhiều IP. Đợt có IP thì nối tiếp ngay. Trần 10 đếm số thư (thư riêng cộng đợt có IP), đợt chiếm chỗ từ thành viên đầu tiên.

**Pros**:
- Sự cố đơn lẻ không chậm đi; dò rải được báo trong khoảng 6 phút.
- Trần cứng giữ nguyên 10 thư mỗi mức mỗi giờ, nhưng mỗi chỗ chở được nhiều IP, nên trần đủ cho khoảng 50 phút dò liên tục.
- Dùng lại gần hết hạ tầng của 0035 tới 0037; thành viên vẫn là dòng "đã báo" nên câu đếm trần và luật "đã báo" chung một nguồn.
- Có cờ tắt để quay về cách cũ không cần build lại.

**Cons**:
- Thêm một bảng, ba cột, một job mỗi phút và một loại thư; nhiều trường hợp phải test hơn (đợt trống, quá hạn, nối tiếp).
- IP vào đợt chậm tới khoảng 6 phút so với thư riêng.
- Job đóng đợt là một phụ thuộc mới; hỏng thì mất tác dụng gộp (dù hệ thống tự lui về thư riêng).

### Option 3: Rút ngắn khoảng cách thư tóm tắt của 0037

Giảm mốc 60 phút của thư tóm tắt xuống, ví dụ, 15 phút, và chạy job gom thường hơn.

**Pros**:
- Đổi một hằng số và một cron; không có bảng mới.
- Mọi IP vượt trần được báo trong khoảng 15 tới 30 phút.

**Cons**:
- Tổng thư mỗi giờ tăng từ 21 lên 24, và thư tóm tắt chỉ có 5 IP tiêu biểu, không đủ để xử lý từng IP.
- Vẫn chậm hơn cửa sổ 15 phút của đăng nhập trong nhiều trường hợp.
- Scope của tính năng 43 đã ghi rõ muốn tránh hướng này.

### Option 4: Gộp thuần (mọi thư đều chờ hết đợt)

Không còn thư riêng tức thì: IP chạm mức luôn vào đợt, đợt mở khi có IP đầu tiên, thư gửi khi hết đợt.

**Pros**:
- Một đường gửi duy nhất, code đơn giản hơn Option 2.
- Ít thư nhất trong mọi kịch bản.

**Cons**:
- Sự cố đơn lẻ (trường hợp thường gặp nhất) chậm thêm tới 6 phút mà không được gì.
- Đổi hành vi và nội dung thư của 0035, 0036 mà mọi người đang quen, và làm hỏng nhiều test có sẵn.

## Rationale

Vấn đề gốc không phải trần quá thấp, mà là mỗi chỗ trong trần chỉ chở được một IP. Option 1 và Option 3 đổi con số nhưng giữ nguyên tỉ lệ một thư một IP (hay một thư cho rất ít IP có ích), nên phải đánh đổi trực tiếp giữa spam và độ trễ. Option 2 phá vỡ tỉ lệ đó: một chỗ trong trần chở được mọi IP của 5 phút, nên vừa giữ trần cứng 10 thư, vừa báo kịp hầu hết các IP trong một đợt dò.

Giữa Option 2 và Option 4, điểm quyết định là trường hợp thường gặp. Phần lớn thời gian, cảnh báo đến lẻ tẻ, và thư riêng tức thì của 0035 là đúng; gộp chỉ có lợi khi có nhiều IP gần nhau. Option 2 chỉ bắt đầu gộp sau thư đầu, nên trường hợp thường gặp không đổi gì, và test có sẵn giữ nguyên khi cờ tắt. Đợt nối tiếp là phần quan trọng của lựa chọn này: không có nó, dò liên tục tốn hai chỗ mỗi chu kỳ và trần đầy sau khoảng 30 phút.

Các chi tiết còn lại theo cùng nguyên tắc "lui về cách cũ khi có sự cố": đợt quá hạn không chặn ai mà để IP đi thư riêng, chỗ trong trần được giữ ngay khi IP vào đợt nên đã vào là chắc có thư, trần đầy thì vẫn rơi về hàng chờ 0037 như hôm nay. Cờ gộp vừa giải quyết việc test cũ không bị đổi, vừa là nút tắt khẩn cho prod; đánh đổi là đường prod chỉ được phủ bởi test mới, nên spec yêu cầu test mới đủ rộng (trần, nối tiếp, quá hạn, đồng thời, công tắc).
