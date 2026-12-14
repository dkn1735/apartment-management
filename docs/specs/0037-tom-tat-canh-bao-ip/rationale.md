# 0037. Rationale: email tóm tắt khi cảnh báo IP vượt trần

## Context

Spec 0035 gửi thư "sắp bị chặn" khi một IP chạm 3/4 ngưỡng, có trần 10 thư mỗi 60 phút cho cả hệ thống. Spec 0036 thêm thư "đã bị chặn" với trần riêng 10 thư mỗi 60 phút. Khi một trần đầy, `CanhBaoIpGhi` chỉ log WARN `Bỏ cảnh báo IP ... vì vượt trần` rồi trả về. Trần đầy lại chính là lúc đáng lo nhất: hệ thống đang bị dò rải từ nhiều IP. Nhưng đó cũng là lúc Quản trị viên nhận ít tín hiệu nhất, vì sau thư thứ 10 hộp thư im lặng.

Code hiện tại có ba đặc điểm ràng buộc thiết kế. Thứ nhất, với mức "sắp bị chặn", đợt đếm bị bỏ thì không được đánh dấu, nên cùng một IP được xét lại ở mỗi lượt từ 15 tới 19 và có thể bị bỏ tới 5 lần. Nó cũng có thể được cảnh báo riêng sau đó, khi trần có chỗ trống. Thứ hai, mức "đã bị chặn" chỉ xảy ra một lần mỗi lần chặn và không bao giờ được xét lại. Thứ ba, mọi thao tác trên trần đã được tuần tự hóa (xếp lần lượt từng cái một) qua khóa advisory `KHOA_CANH_BAO_IP`, và backend chạy một instance (theo `SchedulingConfig`).

Thư tóm tắt không được biến chính nó thành nguồn spam, phải tôn trọng công tắc của spec 0036, và không được làm hỏng hay làm chậm đáng kể luồng đăng nhập và quên mật khẩu. Nếu không làm gì, Quản trị viên chỉ biết bị dò rải khi tự đọc log hoặc tự mở tab "Đang đếm".

## Options considered

### Option 1: Hàng chờ trong DB, job định kỳ gom, khoảng cách tối thiểu 60 phút

Ghi mỗi cảnh báo bị bỏ thành một dòng chờ theo (mức, loại, khóa IP), có đếm số lần. Một job chạy mỗi 15 phút gom hàng chờ thành một thư, chỉ khi thư trước đã cách ít nhất 60 phút. Thư và các dòng được gom lưu lại để truy vết.

**Pros**:
- Thư có số liệu đầy đủ: số IP theo loại, tổng lần bỏ, khoảng thời gian, IP tiêu biểu.
- Luồng đăng nhập chỉ thêm một câu upsert khi trần đã đầy. Phần đọc người nhận và dựng thư nằm ngoài request.
- Số liệu sống sót qua lần khởi động lại, và test dễ kiểm bằng DB thật.

**Cons**:
- Thư tới chậm, có thể tới khoảng 75 phút sau lần bỏ.
- Thêm hai bảng, một job và một thuộc tính cron.

### Option 2: Gửi ngay ở lần bỏ đầu tiên trong mỗi cửa sổ

Trong chính transaction `xepGui`, khi trần vừa đầy lần đầu trong cửa sổ, gửi một thư báo động "đang bị dò từ nhiều IP" rồi im lặng tới cửa sổ sau.

**Pros**:
- Tới nhanh nhất, ngay lúc trần đầy.
- Không cần job, gần như không cần bảng mới (chỉ cần một dòng lịch sử để biết đã báo trong cửa sổ).

**Cons**:
- Lúc gửi mới có một IP bị bỏ, nên thư gần như không có số liệu. Quy mô thật của đợt dò không bao giờ được báo.
- Thêm việc đọc người nhận và phát sự kiện vào đúng request đang bị dò dồn.

### Option 3: Gửi ngay một thư báo động, rồi gom định kỳ

Kết hợp Option 2 và Option 1.

**Pros**:
- Vừa nhanh vừa có số liệu.

**Cons**:
- Hai loại thư, hai đường gửi, gấp đôi phần nội dung và test.
- Mỗi đợt dò có thêm một thư, trong khi mục tiêu chính là chống spam.

### Option 4: Bộ đếm trong bộ nhớ, job định kỳ gửi

Giữ số liệu bị bỏ trong một map trong bộ nhớ của instance duy nhất, và để job đọc map đó.

**Pros**:
- Không cần migration.

**Cons**:
- Mất số liệu khi khởi động lại, mà khởi động lại hay xảy ra đúng lúc đang có sự cố.
- Không tuần tự hóa được với khóa advisory của DB. Test khó kiểm, và sẽ hỏng ngay nếu sau này chạy nhiều instance.

## Rationale

Thư tóm tắt chỉ có giá trị khi nó nói được quy mô ("12 IP, 47 lần bị bỏ trong 40 phút"). Option 2 không làm được điều đó, vì nó gửi lúc chưa có gì để đếm. Option 3 nói được, nhưng phải trả bằng một loại thư thứ hai, trong khi mục tiêu của tính năng là bớt thư chứ không phải thêm thư. Thư "sắp bị chặn" vốn đã có thể tới sau khi IP bị chặn (0035 Consequences), và thư tóm tắt là tín hiệu về tình trạng chung, không phải về một IP cụ thể cần cứu ngay. Vì vậy chậm tối đa khoảng 75 phút là chấp nhận được. Bạn đã chọn job định kỳ ở vòng hỏi đầu tiên.

Hàng chờ nằm trong DB và gộp theo (mức, loại, khóa IP). Lý do là cả trần và đánh dấu đợt đều đã sống trong DB dưới khóa `KHOA_CANH_BAO_IP`. Ghi, rút và gom dưới cùng khóa đó cho ta tính đúng mà không phải nghĩ thêm. Option 4 phá bỏ điều này. Gộp theo IP (upsert với unique index một phần) giữ bảng nhỏ khi bị dò dồn: số dòng không vượt số IP khác nhau, dù mỗi IP bị bỏ 5 lần. Bảng `tom_tat_canh_bao_ip` có khóa ngoại cho bạn truy vết thư nào gom IP nào. Nó cũng làm nguồn duy nhất cho luật 60 phút, kể cả khi lượt đó không có ai nhận.

Rút IP khỏi hàng chờ khi nó được cảnh báo riêng giữ cho thư tóm tắt chỉ nói về những gì Quản trị viên thật sự chưa biết. Người nhận đi theo công tắc từng mức của 0036, vì một người đã tắt "sắp bị chặn" thì không nên nhận thông tin đó qua đường khác. Một công tắc thứ ba bị hoãn, vì nó cần migration, API và giao diện cho một nhu cầu chưa ai nêu. Khoảng 60 phút là hằng số trong code (như trần của 0035) để người vận hành không vô tình tắt luật chống spam. Lịch cron là thuộc tính để test tắt được và vận hành chỉnh được nhịp gom.

Các quyết định nhỏ mình tự chốt khi viết spec:
- **Repository riêng** `HangChoCanhBaoIpRepository`, thay vì thêm vào `CanhBaoIpRepository`, để mỗi lớp dưới khoảng 200 dòng theo quy ước của dự án. Phương án kia là gộp chung một repository, ít lớp hơn nhưng lớp sẽ phình to.
- **Gán và đọc trong một câu `UPDATE ... RETURNING`**, thay vì đọc hàng chờ rồi gán theo danh sách `ma`. Số liệu trong thư khớp với các dòng được gán nhờ chính cách viết, không phụ thuộc khóa, và không chạm giới hạn 65535 tham số của PostgreSQL khi bị dò từ rất nhiều IP (lượt đọc soát chỉ ra điều này). Phương án kia (đọc rồi gán theo danh sách) dễ test từng bước hơn, nhưng có thể hỏng ở mọi lần chạy khi hàng chờ quá lớn, và khi đó hàng chờ không bao giờ được xả.
- **Cắt `now` của job về đầu phút**, để độ lệch vài mili giây của cron không đẩy thư kế tiếp sang lần chạy 15 phút sau. Phương án kia là so với một khoảng dung sai, nhưng con số dung sai thì tùy ý.
- **Một truy vấn người nhận riêng `nguoiNhanTomTat()`**, thay vì ghép hai danh sách `emailQuanTriVienNhan`, để thứ tự và việc loại trùng địa chỉ được xác định rõ.
- **Không tạo dòng `tom_tat_canh_bao_ip` khi hàng chờ rỗng**, để lần bỏ đầu tiên sau một thời gian yên ổn được báo ở lần chạy kế tiếp, không bị luật 60 phút chặn.
- **`GREATEST` cho `bo_cuoi_luc`**, phòng khi hai request có `now` lệch nhau một chút.
- **Dọn cả dòng chờ cũ hơn 1 ngày**, phòng khi cron tóm tắt bị tắt (`"-"`) ở một môi trường nào đó.
