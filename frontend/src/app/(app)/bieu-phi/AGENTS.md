# Giao diện biểu phí (`bieu-phi`)

Trang danh mục, ban hành, hủy và xem lịch sử biểu phí dịch vụ. Hợp đồng ở [spec 0023](../../../../../docs/specs/0023-bieu-phi-dich-vu/index.md).

## Quy ước

- Gọi API qua hàm `api` và xử lý lỗi qua `ApiError.errorCode`, không theo `message`.
- Mọi biểu mẫu đều có nhãn, liên kết lỗi bằng `aria-describedby`, trạng thái tải bằng Skeleton và lỗi truy vấn bằng QueryErrorState.
- Trang ban hành hỗ trợ nhập bậc điện nước và câu xác nhận hủy bản giá.

_Drafted by /sync from the introducing change, worth a quick human pass._
