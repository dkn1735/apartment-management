# IP bị chặn

- Trang `/chan-ip` dành cho Quản trị viên xem và gỡ sớm IP bị chặn đăng nhập hoặc quên mật khẩu theo spec [0032](../../../../../docs/specs/0032-go-chan-ip/index.md).
- Dùng `chan-ip.ts` cho các hàm gọi API, chuẩn hóa và định dạng khóa IP.
- Mọi bộ lọc và phân trang đồng bộ với URL qua các helper dùng chung của trang tài khoản.
- Dùng `formatNgayGio` cho hai cột thời gian; IPv6 hiển thị theo RFC 5952 nhưng gửi API bằng khóa IP gốc.
- Hộp xác nhận gỡ chặn phải giữ thao tác bàn phím, focus và thông báo lỗi `ApiError`.

_Drafted by /sync from the introducing change, worth a quick human pass._
