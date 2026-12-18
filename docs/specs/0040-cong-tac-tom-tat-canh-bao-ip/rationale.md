# 0040. Rationale: công tắc riêng cho thư tóm tắt cảnh báo IP

## Context

Spec 0036 cho mỗi Quản trị viên hai công tắc trên bảng `quan_tri_vien`: nhận thư "sắp bị chặn" (mặc định bật) và nhận thư "đã bị chặn" (mặc định tắt). Spec 0037 thêm thư tóm tắt "đang bị dò từ nhiều IP" khi trần 10 thư mỗi 60 phút của một mức đã đầy. Thư tóm tắt chia phần theo đúng hai công tắc đó (0037 AC-6): ai bật mức nào thì nhận phần của mức đó. Hệ quả là thư tóm tắt và thư từng IP dính chặt vào nhau. Quản trị viên muốn giữ thư từng IP mà bỏ thư gộp thì chỉ có cách tắt luôn cả mức.

Hai loại thư phục vụ nhu cầu khác nhau. Thư từng IP là tín hiệu hành động ngay (xóa bộ đếm, gỡ chặn). Thư tóm tắt là tín hiệu tình hình, tới chậm tới khoảng 75 phút, và lúc tới thì IP thường đã bị chặn hoặc đã hết đếm. Có người thấy nó hữu ích, có người thấy nó là nhiễu vì họ đã theo dõi `/chan-ip` hoặc log.

Ràng buộc từ hệ thống hiện có: bảng `quan_tri_vien` chỉ có vài dòng; API tùy chọn chỉ có frontend của dự án gọi; truy vấn người nhận thư tóm tắt chạy trong transaction gom dưới khóa trần; khối `/ho-so` đã có mẫu công tắc, dòng số người và hộp xác nhận người cuối cho mức "sắp bị chặn". Không được đổi hành vi của ai lúc deploy, và trần, hàng chờ, luật chống gửi lặp của 0035 tới 0037 phải giữ nguyên.

## Options considered

### Option 1: cột thứ ba trên `quan_tri_vien`, thêm một điều kiện khi chia phần

Thêm `nhan_tom_tat_canh_bao_ip BOOLEAN NOT NULL DEFAULT true`. Người nhận phần X của thư tóm tắt phải bật cả công tắc tóm tắt lẫn công tắc mức X. Mở rộng `GET`/`PUT` có sẵn và loại nhật ký có sẵn.

**Pros**:
- Thay đổi nhỏ nhất: một cột, một điều kiện SQL, vài trường DTO, một công tắc giao diện.
- Ý nghĩa hai công tắc cũ giữ nguyên; công tắc mới chỉ thu hẹp nên không ai nhận thêm thư.
- Mặc định `true` giữ đúng hành vi hiện tại.

**Cons**:
- Có tổ hợp vô nghĩa (bật tóm tắt, tắt cả hai mức), giao diện phải nhắc.
- Mẫu một cột mỗi loại thư nặng dần nếu sau này có thêm loại thư.

### Option 2: bảng tùy chọn thông báo riêng

Bảng mới dạng `(ma_nguoi_dung, loai_thu, bat)`, chuyển hoặc song song với hai cột của 0036.

**Pros**:
- Thêm loại thư sau này không cần migration đổi cột.
- Gom mọi tùy chọn thông báo về một chỗ.

**Cons**:
- Phải chuyển hai cột cũ (migration dữ liệu, sửa truy vấn người nhận của 0035, 0036, 0037) hoặc để hai nơi lưu song song, dễ lệch.
- Cần luật mặc định khi chưa có dòng, phức tạp hơn `DEFAULT` của cột.
- Thiết kế cho nhu cầu chưa có: hiện chỉ có ba loại thư.

### Option 3: công tắc tóm tắt độc lập với hai công tắc mức

Bật tóm tắt thì nhận đủ cả hai phần dù đang tắt thư từng IP.

**Pros**:
- Hỗ trợ người chỉ muốn thư gộp, không muốn thư từng IP.

**Cons**:
- Đổi ý nghĩa 0037 AC-6, và với mặc định `true` thì người đang tắt "sắp bị chặn" bỗng nhận phần sắp chặn: đổi hành vi lúc deploy.
- Người tắt cả hai mức vẫn nhận thư, trái với kỳ vọng "tắt là hết".

### Option 4: hai công tắc tóm tắt, mỗi mức một cái

**Pros**:
- Linh hoạt nhất.

**Cons**:
- Khối có bốn công tắc, khó hiểu; nhu cầu ở scope chỉ là "không nhận thư tóm tắt". Option 1 kết hợp với hai công tắc mức đã đủ để chọn phần.

## Rationale

Nhu cầu ở scope hẹp và rõ: tách thư gộp khỏi thư từng IP. Option 1 đáp ứng đúng điều đó với ít thay đổi nhất, và vì công tắc mới chỉ thu hẹp tập người nhận, nó không thể làm ai nhận thêm thư hay đổi hành vi lúc deploy (yêu cầu cứng ở Context). Option 3 vi phạm chính yêu cầu đó. Option 2 và 4 trả giá phức tạp hôm nay cho nhu cầu chưa xuất hiện; khi có loại thư thứ tư, chuyển sang bảng riêng vẫn làm được (đã ghi ở Follow-up).

Mở rộng `GET`/`PUT` với `nhanTomTat` bắt buộc giữ `PUT` là "gửi đủ trạng thái", đúng cách khối đang lưu (gửi mọi giá trị mỗi lần gạt). Trường tùy chọn sẽ tạo hai ngữ nghĩa trong một endpoint cho một lợi ích (client cũ) không tồn tại, vì chỉ frontend của dự án gọi. Một loại nhật ký với chi tiết có thêm trường giữ quy tắc "một PUT, một dòng" của 0036.

Không hỏi xác nhận khi người cuối tắt thư tóm tắt vì đây là lớp tín hiệu phụ: thư từng IP và `/chan-ip` vẫn còn, khác với 0036 nơi tắt "sắp bị chặn" là mất lớp bảo vệ chính. WARN phía server vẫn để lại dấu vết. Công tắc tóm tắt không bị vô hiệu khi hai mức đều tắt, vì control bị vô hiệu không nhận focus nên người dùng bàn phím và trình đọc màn hình khó biết lý do (WCAG AA trong `AGENTS.md`); một câu nhắc gắn bằng `aria-describedby` truyền cùng thông tin mà vẫn giữ lựa chọn của người dùng.

Chân thư chỉ đổi ở thư tóm tắt để câu "vì đang bật ..." nói đúng lý do thật (nay cần cả công tắc tóm tắt), trong khi thư từng IP vốn không phụ thuộc công tắc mới nên giữ nguyên, và test nội dung của 0035, 0036 không phải sửa.
