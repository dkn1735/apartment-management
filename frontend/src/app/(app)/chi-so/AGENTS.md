# Giao diện phân hệ chỉ số

Các trang quản lý đồng hồ, ghi và sửa chỉ số, xác minh ngoại lệ và tổng hợp lượng cho kế toán.

## Quy ước

- Giao diện gọi API qua hàm `api`; xử lý `ApiError` theo `errorCode`, không theo `message`.
- Component `ChonAnhMinhChung` thu nhỏ ảnh trên thiết bị, tải riêng tệp, rồi gửi `maTep` cùng bản ghi.
- Form ghi, sửa và báo sự cố giữ số đã nhập và ảnh đã tải khi lưu thất bại để người dùng gửi lại.
- Dùng component và token trong `frontend/design.md`, đảm bảo nhãn ô nhập, focus nhìn thấy và lỗi gắn bằng `aria-describedby`.
- Quyết định chi tiết ở [spec 0017](../../../../../../../docs/specs/0017-quan-ly-dong-ho/index.md), [spec 0018](../../../../../../../docs/specs/0018-ghi-sua-chi-so/index.md), [spec 0019](../../../../../../../docs/specs/0019-dong-ho-loi-xac-minh/index.md), [spec 0020](../../../../../../../docs/specs/0020-tong-hop-chi-so-ke-toan/index.md), [spec 0021](../../../../../../../docs/specs/0021-anh-minh-chung-chi-so/index.md).

_Drafted by /sync from the introducing change, worth a quick human pass._
