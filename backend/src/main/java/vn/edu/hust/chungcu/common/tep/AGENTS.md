# Kho tệp dùng chung (`common.tep`)

Tàng trữ tệp đính kèm trên đĩa, dùng chung cho ảnh chỉ số và các phân hệ sau này.

## Quy ước

- `TepService` sinh khóa lưu trữ theo năm, tháng, đọc byte một lần để đếm, băm SHA 256 và xác định loại nội dung.
- Ghi tệp tạm trong cùng thư mục rồi đổi tên atomically, sau đó tạo dòng cơ sở dữ liệu trong transaction ngắn.
- Tệp chưa gắn có job dọn sau 24 giờ; câu gắn và câu xóa đều kiểm `gan_luc IS NULL`.
- Ghi, đọc và dọn tệp phải không nạp toàn bộ tệp lớn vào bộ nhớ.
- Cấu hình thư mục bắt buộc trong profile `prod` và tạo thư mục với kiểm ghi khi khởi động.
- Quyết định chi tiết ở [spec 0021](../../../../../../../../../docs/specs/0021-anh-minh-chung-chi-so/index.md).

_Drafted by /sync from the introducing change, worth a quick human pass._
