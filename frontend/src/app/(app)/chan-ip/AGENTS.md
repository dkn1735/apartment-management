# IP bị chặn

- Trang `/chan-ip` dành cho Quản trị viên xem và gỡ sớm IP bị chặn đăng nhập hoặc quên mật khẩu theo spec [0032](../../../../../docs/specs/0032-go-chan-ip/index.md).
- Dùng `chan-ip.ts` cho các hàm gọi API, chuẩn hóa và định dạng khóa IP.
- Mọi bộ lọc và phân trang đồng bộ với URL qua các helper dùng chung của trang tài khoản.
- Dùng `formatNgayGio` cho hai cột thời gian; IPv6 hiển thị theo RFC 5952 nhưng gửi API bằng khóa IP gốc.
- Hộp xác nhận gỡ chặn phải giữ thao tác bàn phím, focus và thông báo lỗi `ApiError`.
- Trang có hai tab trên URL (`che-do`): "Đang chặn" (`dang-chan-tab.tsx`, spec 0032) và "Đang đếm" (`dang-dem-tab.tsx`, spec [0033](../../../../../docs/specs/0033-xem-ip-dang-dem/index.md)). Bộ lọc `loai`, `q` dùng chung cho cả hai tab; đổi tab thì bỏ `sort` và `page` vì hai tab sắp xếp theo trường khác nhau.
- Xóa bộ đếm IP (`xoa-dem-ip-dialog.tsx`, spec [0034](../../../../../docs/specs/0034-xoa-bo-dem-ip/index.md)) chỉ cho dòng đang đếm; kết quả `DANG_CHAN` dẫn sang tab "Đang chặn" qua `moTabDangChan`, hàm này đọc URL lúc bấm chứ không đọc lúc dựng toast.

_Drafted by /sync from the introducing change, worth a quick human pass._
