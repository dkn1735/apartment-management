# 0035. Rationale: cảnh báo chủ động khi IP sắp bị chặn

## Context

Spec 0033 cho Quản trị viên thấy IP nào đang dồn lần sai, và spec 0034 cho phép xóa bộ đếm của một mạng tin cậy trước khi nó bị chặn. Nhưng cả hai đều cần Quản trị viên tự mở tab "Đang đếm" đúng lúc. Cửa sổ đăng nhập chỉ có 15 phút, và từ mức 75% tới ngưỡng chỉ còn 5 lượt, nên trên thực tế Quản trị viên thường chỉ biết khi cư dân đã báo bị chặn.

Các lực ràng buộc:
- **Câu giữ lượt tự commit và chạy ngoài transaction**, trước bcrypt (0009, 0030). Quy tắc của dự án buộc email đi sau commit qua `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`, nên phải có một transaction để gắn sự kiện vào.
- **Hoàn lượt**: đăng nhập đúng trả lại lượt IP sau bcrypt, nên số đếm có thể lên rồi xuống trong cùng một đợt.
- **Cửa sổ trượt không lưu mốc bắt đầu đợt**: không thể suy ra từ dữ liệu hiện có rằng một cảnh báo cũ có thuộc đợt hiện tại hay không.
- **Kẻ dò điều khiển số IP**: mọi cơ chế chống lặp theo IP đều vô dụng trước một đợt dò rải nếu không có trần chung.
- **Luồng đăng nhập là đường nóng và công khai**: không được chậm thêm ở lượt bình thường, và không được đổi response (0030 AC-6, 0010 AC-2).

## Options considered

### Option 1: Xét đồng bộ sau lượt đếm, dấu đợt trên bảng đếm, trần trên bảng lịch sử (chọn)

Sau lượt thường đạt mức, một transaction nhỏ khóa trần, đánh dấu `canh_bao_luc` bằng `UPDATE ... WHERE canh_bao_luc IS NULL`, chèn lịch sử, phát sự kiện; câu giữ lượt đặt lại dấu khi mở đợt.

**Pros**: email tới trong vài giây; chống lặp nguyên tử nhờ khóa dòng; dấu tự mất khi 0032, 0034 xóa dòng; không tốn gì ở lượt dưới mức.
**Cons**: phải sửa `CauGiuLuot` dùng chung với 0009; request đạt mức chậm thêm một transaction.

### Option 2: Job quét định kỳ

Một `@Scheduled` mỗi 1 đến 5 phút đọc tab "Đang đếm" (truy vấn của 0033), gửi cho dòng `sapBiChan` chưa cảnh báo.

**Pros**: không đụng luồng đăng nhập hay `CauGiuLuot`; gom được nhiều IP vào một thư.
**Cons**: trễ tới một chu kỳ trong khi chỉ còn 5 lượt tới ngưỡng; vẫn cần dấu đợt (cùng vấn đề), cần khóa khi chạy nhiều instance; chạy cả khi không có gì.

### Option 3: Bảng cảnh báo riêng lưu mốc bắt đầu đợt

Bảng `canh_bao_ip(loai, khoa_ip, dot_bat_dau_luc, canh_bao_luc)` thay cho cột trên bảng đếm.

**Pros**: không đổi schema hai bảng đếm.
**Cons**: vẫn phải sửa `CauGiuLuot` để biết lúc mở đợt; phải dọn thêm khi 0032, 0034 xóa dòng; thêm một bảng phải giữ đồng bộ với bảng đếm.

### Option 4: Đẩy cả bước xét sang `emailExecutor`

Request chỉ phát một tín hiệu trong bộ nhớ; executor tự mở transaction, đánh dấu và gửi.

**Pros**: request không chờ gì cả.
**Cons**: bước ghi DB chạy ngoài request, trái mẫu "ghi trong transaction rồi gửi sau commit" của dự án; hàng đợi đầy thì mất luôn cả dấu, khó test hơn.

## Rationale

Option 1 thắng vì lực mạnh nhất là thời gian: với 5 lượt từ mức tới ngưỡng, mọi độ trễ theo chu kỳ (Option 2) làm cảnh báo vô ích đúng lúc cần nhất. Việc mở transaction chỉ khi đạt mức giữ đường nóng không đổi cho gần như mọi request, và lượt đạt mức vốn hiếm.

Dấu trên chính dòng đếm (thay vì Option 3) là cách rẻ nhất để định nghĩa "đợt": câu giữ lượt đã biết bộ đếm hiệu lực cũ bằng 0, và 0032, 0034 xóa dòng nên dấu mất theo mà không cần thêm code. `UPDATE ... WHERE canh_bao_luc IS NULL` cho chống lặp nguyên tử nhờ khóa dòng của PostgreSQL, không cần khóa ứng dụng.

Trần đếm trên bảng lịch sử cùng khóa advisory cho trần chính xác theo cửa sổ trượt (một dòng đếm theo cửa sổ cố định có thể gửi gấp đôi ở ranh giới), và để lại dấu vết điều tra mà không cần nhật ký kiểm toán. Không đánh dấu khi bị trần chặn giữ cơ hội cảnh báo cho mạng thật khi trần có chỗ; chi phí là vài dòng WARN mỗi IP, vì từ mức tới ngưỡng chỉ còn vài lượt.

Các quyết định nhỏ mình tự chọn:
- **Một email cho mỗi Quản trị viên** thay vì một thư nhiều người nhận: `EmailGui` chỉ có một người nhận, và tránh lộ địa chỉ của nhau. Phương án đứng thứ hai là BCC, nhưng việc đó phải đổi `EmailSender`.
- **Đọc người nhận trong transaction và mang theo trong sự kiện** thay vì đọc trên executor: lỗi đọc rơi vào `try/catch` của AC-9 và test được đồng bộ. Phương án đứng thứ hai là đọc trên executor, cách này lấy được danh sách mới hơn vài mili giây nhưng không đáng.
- **Khóa trần lấy trước câu đánh dấu**: thứ tự khóa cố định, không có vòng chờ; chi phí là request đạt mức xếp hàng qua một khóa toàn cục (chấp nhận được vì hiếm).
- **`KhoaIp.hienThi` ở backend** để email hiện IPv6 giống trang `/chan-ip`; phương án đứng thứ hai là hiện khóa thô, nhưng như vậy dạng hiển thị khác với giao diện.
- **Trần đếm trên bảng lịch sử, không đếm `canh_bao_luc` trên hai bảng đếm**: cách đếm trên hai bảng đếm bỏ được một bảng và một job dọn, nhưng 0032, 0034 xóa dòng đếm thì trần tụt theo, nên kẻ dò được thêm email. Phương án này bị loại.
- **Lọc trước bằng `chua_canh_bao` từ câu giữ lượt**: để lượt 16 đến 19 của một đợt đã cảnh báo không lấy khóa toàn cục. Câu đánh dấu vẫn kiểm lại `canh_bao_luc IS NULL`, nên giá trị đọc sớm này chỉ dùng để tối ưu, không phải để bảo đảm đúng.
- **Móc quên mật khẩu ở cuối luồng 0010**, không đặt trong `kiemTraIp`: để thời gian thêm vào không phụ thuộc vào việc email có tài khoản hay không.
- **Không ghi nhật ký kiểm toán**: cảnh báo không phải thao tác của người dùng, nhất quán với email của 0010; bảng lịch sử và log đủ để điều tra.
