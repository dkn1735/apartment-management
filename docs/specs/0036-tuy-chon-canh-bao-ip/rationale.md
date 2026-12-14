# 0036. Lý do: tùy chọn nhận cảnh báo IP của Quản trị viên

Bản dựng ở [index.md](index.md).

## Context

Spec 0035 gửi thư "IP sắp bị chặn" tới mọi Quản trị viên đang hoạt động, không ai tắt được. Trong một ban quản lý có vài Quản trị viên, thường chỉ một hai người trực việc mạng; người còn lại nhận thư họ sẽ không xử lý, và cách duy nhất để ngừng là bỏ email hay bỏ vai trò. Ngược lại, người trực việc mạng muốn biết cả lúc IP thật sự bị chặn, vì khi đó cả mạng tòa nhà đã không đăng nhập được và cần gỡ chặn (0032) ngay; 0035 cố ý không gửi gì ở thời điểm đó.

Ràng buộc từ hệ thống có sẵn:
- Đường ống của 0035 (khóa trần advisory, bảng `canh_bao_ip_da_gui`, listener AFTER_COMMIT trên `emailExecutor`) đã được kiểm kỹ; scope đòi giữ nguyên trần 10 mỗi giờ và luật chống gửi lặp.
- Chỉ Quản trị viên có dòng trong `quan_tri_vien`; vai trò khác không được thấy hay đổi tùy chọn.
- Thời điểm IP bị chặn đã có một điểm duy nhất trong code: lượt `LuotCuoi` (câu giữ lượt trả `vuaKhoa` cho đúng một request).
- Tắt cảnh báo là nới một lớp bảo vệ, nên cần dấu vết.

Không quyết thì hoặc thư 0035 bị xem là spam và bị lọc bỏ (mất tác dụng), hoặc Quản trị viên phải canh trang `/chan-ip` để biết khi nào bị chặn.

## Options considered

### Option 1: Hai cột boolean trên `quan_tri_vien`, thư "đã bị chặn" đi chung đường ống 0035

Hai cột `NOT NULL DEFAULT` mang mặc định. Truy vấn người nhận lọc theo cột của mức. Thư mới móc vào nhánh `LuotCuoi`, ghi lịch sử vào cùng bảng với cột `muc`, trần riêng theo mức.

**Pros**:
- Migration một bước, DEFAULT tự lo tài khoản cũ và mới; vai trò khác không có cột nên không có gì để lộ.
- Truy vấn người nhận chỉ thêm một điều kiện; không cần JOIN hay xử lý "không có dòng nghĩa là mặc định".
- Dùng lại gần hết code 0035.

**Cons**:
- Mỗi loại thư mới cần một cột mới.
- Gỡ rồi gán lại vai trò làm mất tùy chọn.

### Option 2: Bảng tùy chọn riêng `tuy_chon_canh_bao(ma_nguoi_dung, muc, bat)`

Không có dòng nghĩa là dùng mặc định của mức.

**Pros**:
- Thêm loại thư không cần đổi schema.
- Tùy chọn có thể sống qua việc gỡ và gán lại vai trò.

**Cons**:
- Mặc định nằm trong code thay vì DB; truy vấn người nhận cần `LEFT JOIN` và `COALESCE` theo mặc định của từng mức, dễ sai.
- Cần khóa ngoại, index, và dọn dòng khi người dùng mất vai trò; quá nặng cho hai boolean.

### Option 3: Hai cột trên `nguoi_dung_he_thong`

**Pros**:
- Không đụng bảng vai trò; sống qua việc gỡ vai trò.

**Cons**:
- Mọi cư dân và nhân viên mang hai cột vô nghĩa; dễ lộ nhầm qua DTO hồ sơ chung.
- Vẫn phải JOIN `quan_tri_vien` để biết ai là Admin.

### Về trần của thư "đã bị chặn"

Dùng chung trần 10 của 0035 thì tổng thư thấp hơn, nhưng khi bị dò rải từ nhiều IP, thư "đã bị chặn" ăn mất chỗ của thư "sắp bị chặn", là thư còn kịp hành động. Trần riêng 10 mỗi giờ giữ trần 0035 đúng như cũ, chi phí là tổng có thể lên 20 thư mỗi giờ cho người bật cả hai.

## Rationale

Option 1 khớp với lực chính: chỉ có hai lựa chọn, đều gắn với vai trò Quản trị viên, và mặc định phải giữ đúng hành vi 0035. `DEFAULT true/false` trên `quan_tri_vien` diễn đạt đúng điều đó trong DB, không cần logic mặc định trong code, và truy vấn người nhận của 0035 chỉ thêm một điều kiện. Nhược điểm "mỗi thư một cột" là chấp nhận được vì hệ thống hiện chỉ có hai mức và mỗi mức mới vốn đã cần code gửi riêng. Option 2 chỉ đáng khi có nhiều loại thông báo cho nhiều vai trò; khi đó nên thiết kế hệ thông báo chung qua `/architect` riêng.

Thư "đã bị chặn" bám vào `LuotCuoi` vì đó là điểm duy nhất câu giữ lượt bảo đảm chỉ một request đi qua mỗi lần chặn, nên không cần cột dấu như `canh_bao_luc`. Lượt thứ N mà mật khẩu đúng đã được hoàn trước khi tới `loi(...)`, nên tự nhiên không có thư sai. Khi chưa ai bật thư này (mặc định), đường đi trả về trước khi ghi lịch sử, nên không tốn chỗ trong trần và không sinh WARN vô ích.

Không chặn ở server trường hợp mọi Admin cùng tắt: đó là lựa chọn cá nhân, một ràng buộc "người cuối không được tắt" vẫn hở khi Admin còn lại bị khóa hay mất email, và cần thêm khóa để chống hai người tắt cùng lúc. Hộp xác nhận trên giao diện, nhật ký kiểm toán và log WARN "không có người nhận" của 0035 đủ để việc tắt hết là có chủ ý và để lại dấu vết. Chỉ chính mình đổi được vì endpoint "của tôi" không nhận mã người dùng, nên không có lỗ truy cập chéo để kiểm.
