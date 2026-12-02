# Phân hệ biểu phí dịch vụ (`bieuphi`)

Quản lý biểu phí, phiên bản giá và lịch sử áp dụng cho các khoản phí cố định UC04. Quyết định chi tiết ở [spec 0023](../../../../../../../../../docs/specs/0023-bieu-phi-dich-vu/index.md).

## Quy ước

- `BieuPhiController` nhận các handler theo đúng annotation phân quyền, body thô của POST được kiểm ở service để giữ thứ tự 403 trước 400.
- `BieuPhiApDungService.choThang` là cổng duy nhất tính năng tính phí dùng để lấy giá áp dụng cho một tháng.
- Phiên bản giá bắt đầu từ ngày 1 của tháng, không chồng tháng, và chỉ hủy bản chưa áp dụng theo ranh giới tháng hiện tại.
- Điện và nước dùng bậc lũy tiến; các khoản còn lại dùng đơn giá. Mã lỗi thuộc `BieuPhiErrorCodes`, thông báo người dùng viết tiếng Việt có dấu.

_Drafted by /sync from the introducing change, worth a quick human pass._
