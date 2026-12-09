# Verify: Xóa bộ đếm IP đang đếm · spec 0034 · updated 2026-12-10

_Các bước suy ra từ acceptance criteria và bảng Value sourcing của spec 0034. `/check verify` chạy chúng; `/test` khóa lại các bước bền._

## UI / manual

- [x] Làm một IP đang đếm (sai đăng nhập 12 lần), vào `/chan-ip` tab "Đang đếm" bằng Quản trị viên → mỗi dòng có nút "Xóa bộ đếm" với tên đọc được gồm loại và IP → AC-9
- [x] Bấm nút → hộp thoại "Xóa bộ đếm?" nêu IP, loại, "12 / 20 lần", đúng giờ "Hết đếm lúc" của dòng và câu cảnh báo; "Hủy" và Esc không xóa gì, focus về nút đã mở → AC-9, AC-10
- [x] Xác nhận → toast "Đã xóa bộ đếm của {IP}", dòng biến mất, focus về ô "Tìm theo IP" → AC-1, AC-10
- [x] Sau khi xóa loại Đăng nhập, sai thêm 19 lần nhận 401, lần 20 nhận 429 → AC-2
- [x] Sau khi xóa loại Quên mật khẩu, phải gửi đủ 10 yêu cầu nữa mới bị chặn; dòng Đăng nhập của cùng IP vẫn còn nguyên → AC-1, AC-2
- [x] Mở hộp thoại, để IP bị chặn thêm rồi mới xác nhận → toast cảnh báo "IP {IP} vừa bị chặn {loại}" có nút "Mở tab Đang chặn" và "Đóng", không tự tắt → AC-3, AC-10
- [x] Đổi bộ lọc Loại chặn sau khi toast hiện, bấm "Mở tab Đang chặn" → URL bỏ `che-do`, `page`, `sort`, giữ `loai` mới và `size`, `q` là khóa IP gốc, tìm đúng dòng → AC-10
- [x] Đang ở tab "Đang chặn" thì bấm nút trên toast → chỉ `q` đổi → AC-10
- [x] Để dòng hết cửa sổ rồi xác nhận trong hộp thoại đang mở → toast "IP này không còn đang đếm", danh sách tải lại → AC-3
- [x] Xóa một dòng IPv6 → màn hình hiện dạng rút gọn RFC 5952, request gửi khóa gốc `...:0:0:0:0/64` → AC-9
- [x] Chỉ dùng bàn phím: mở hộp thoại, xác nhận, tới được hai nút của toast bằng Alt+T → AC-11
- [x] Đăng nhập `BAN_QUAN_LY`, `KE_TOAN`, `KY_THUAT`, `CU_DAN` → không thấy menu, vào `/chan-ip` bị chặn → AC-5
- [x] Menu và đầu trang `/chan-ip` nhắc tới việc xóa bộ đếm → AC-12
- [x] Vào `/nhat-ky` → có hai nhãn "Xóa bộ đếm ..." trong bộ lọc và ở dòng nhật ký → AC-6

## Commands

- [x] `DELETE /api/v1/ip-counters/DANG_NHAP?khoaIp=<IP đang đếm>` → 200, `ketQua` là `DA_XOA`, `message` "Đã xóa bộ đếm của IP" → AC-1
- [x] Gọi với dòng đang chặn → `DANG_CHAN`, dòng còn nguyên; với khóa không có dòng, bộ đếm 0, đúng biên `lanCuoi + T` → `KHONG_CON_DEM` → AC-3
- [x] `loai=ABC` và thiếu `khoaIp` → 400, hai lỗi theo thứ tự `loai`, `khoaIp` → AC-4
- [x] Gọi bằng vai trò khác → 403 `FORBIDDEN`; chưa đăng nhập → 401 `UNAUTHENTICATED`; không có dòng nhật ký → AC-5
- [x] Đọc `nhat_ky_he_thong` sau lần xóa có tác dụng → đúng một dòng; `soLan`, `lanCuoi` bằng giá trị dòng vừa xóa, `nguong` 20 hoặc 10, đúng mã và `dia_chi_ip` của Quản trị viên → AC-6
- [x] Xem log ứng dụng → một dòng INFO "Xóa bộ đếm IP: ..." đủ `soLan`, `lanCuoi`; lần không có tác dụng không có dòng nào → AC-7
- [x] `cd backend && mvnw.cmd test -Dtest=XoaDemIpIntegrationTest` → xanh (gồm hai ca song song) → AC-8
- [x] `cd frontend && pnpm gen:api && git diff --exit-code src/lib/api/schema.d.ts` sau khi commit → không lệch → AC-13

## Value sourcing

- [x] `now`: đẩy `MutableClock` quá `lanCuoi + T` → kết quả đổi thành `KHONG_CON_DEM`
- [x] `moc`: `lanCuoi + T − 1µs` → `DA_XOA`; đúng `lanCuoi + T` → `KHONG_CON_DEM`; thử cả T 15 và 60 phút
- [x] Bảng cần xóa: cùng IP ở hai loại, xóa một loại → loại kia còn nguyên
- [x] `ketQua`: ba trạng thái dòng cho đúng ba giá trị
- [x] `soLan`, `lanCuoi`: nhật ký và log khớp dòng trước khi xóa, không phải số cũ trên màn hình
- [x] `nguong`: nhật ký ghi 20 cho Đăng nhập, 10 cho Quên mật khẩu
- [x] `maNguoiThucHien`: hai Quản trị viên khác nhau → nhật ký ghi đúng người
- [x] `dia_chi_ip`: là IP của Quản trị viên, không phải khóa IP bị xóa
- [x] `message`: mỗi `ketQua` một câu như AC-1, AC-3
- [x] Số liệu trong hộp thoại: khớp dòng đang hiện
- [x] Khóa IP gửi API và đặt vào `q`: là khóa gốc, không phải dạng rút gọn
- [x] Toast: theo `ketQua` của response, không theo `message`

## Acceptance-criteria coverage

AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-7, AC-8, AC-9, AC-10, AC-11, AC-12, AC-13 đều có ít nhất một bước ở trên.
