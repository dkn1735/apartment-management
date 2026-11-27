# 0017. Lý do và phương án

## Context

Bảng `dong_ho_tieu_thu` (`V3`) mới chỉ có mã, nơi lắp, loại, vị trí và một cột trạng thái. Cột đó trộn hai thứ có vòng đời khác nhau: thiết bị còn dùng hay không (đổi vài năm một lần) và việc ghi của kỳ (đổi mỗi tháng). Bảng không có chỗ cho chỉ số lúc lắp và lúc tháo. `bang_ghi_chi_so` bắt buộc có kỹ thuật viên và chỉ cho một bản ghi mỗi đồng hồ mỗi kỳ, nên không dùng nó để chứa chỉ số đầu do BQL nhập được.

Đặc tả Excel cho `API-UC03-01` phần lớn là nội dung mẫu, nên các luật được chốt qua phỏng vấn ngày 2026-11-27. Đây là nền cho bốn tính năng sau (ghi chỉ số, ngoại lệ, tổng hợp, ảnh) và cho tính phí UC04, nên chọn sai ở đây tốn kém về sau.

## Options considered

### Option 1: Sửa bảng có sẵn, tình trạng ghi tính lúc đọc
Thêm cột vòng đời lên `dong_ho_tieu_thu`, trạng thái còn hai giá trị, `LEFT JOIN` bản ghi kỳ hiện tại khi đọc.
- Pro: một nguồn sự thật cho tình trạng ghi; không job nền.
- Con: bộ lọc theo tình trạng ghi cần join; lệch schema gốc.

### Option 2: Giữ bốn trạng thái, reset đầu tháng
- Pro: không đổi CHECK, đúng enum trong Excel, đọc không cần join.
- Con: cần job đầu tháng; trạng thái đồng hồ và bảng ghi có thể lệch nhau.

### Option 3: Thêm bảng sự kiện vòng đời đồng hồ
Lắp, thay, ngừng là các dòng sự kiện riêng.
- Pro: lịch sử đầy đủ, mở rộng được cho kiểm định hay chuyển vị trí.
- Con: thêm bảng và truy vấn cho nhu cầu chưa có; nhật ký kiểm toán đã giữ lịch sử thao tác.

## Rationale

Mỗi đồng hồ chỉ được lắp một lần và ngừng một lần, nên vài cột trên chính dòng đó là đủ (loại Option 3). Tình trạng ghi suy ra được hoàn toàn từ `bang_ghi_chi_so`, lưu thêm một bản sao chỉ tạo cơ hội lệch (loại Option 2). Đánh đổi đã chấp nhận: đồng hồ hỏng không có cờ riêng trên thiết bị; tính năng 22 chỉ cần ghi bản ghi `'Chưa ghi nhận/Đồng hồ lỗi'` cho kỳ.

Package tên `chiso` (không phải `dongho`) vì nó sẽ chứa cả bảng ghi, xác minh và tổng hợp. Số đếm nhanh dùng lại cách của `/ho-so-cu-tru` (gọi danh sách với `size=1`) thay vì thêm endpoint đếm.

Các lựa chọn do người thiết kế tự chốt (có thể đổi khi duyệt):

| Chọn | Vì sao | Phương án kế |
|---|---|---|
| Seri bỏ khoảng trắng, viết hoa, cho phép `. / -` | cùng một seri nhập hai kiểu vẫn bị bắt trùng, mà ký tự in trên mặt đồng hồ được giữ | chỉ chữ và số như biển số |
| Tham số tiếng Việt, sắp mặc định theo nơi lắp | theo quy ước các API đang có; kỹ thuật đi lần lượt theo nơi | theo đúng tên trong Excel |
| `daNgung` tối đa 50 | đồng hồ hiếm khi thay, không đáng phân trang | phân trang riêng |
| Mã lỗi riêng cho từng luật, 409 cho xung đột, 422 cho luật nghiệp vụ | giao diện xử lý theo `errorCode`, giống spec 0016 | gộp vào `VALIDATION_FAILED` |
| `PUT` không đổi gì thì không ghi, không nhật ký | gửi lại an toàn, nhật ký không có dòng rỗng | 409 như spec 0013 |
| Ngày ngừng so với ngày lắp và với tháng của kỳ mới nhất | ngừng lùi trước kỳ đã ghi làm sai phép tính tiêu thụ; so theo tháng vì `thoi_gian_ghi` là lúc nhập | so theo ngày của `thoi_gian_ghi` |
| Thay được dùng lại seri cũ | không thêm luật cho trường hợp hiếm, đồng hồ cũ đã nhả seri | 422 khi seri mới bằng seri cũ |
