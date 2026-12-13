# Verify: Tùy chọn nhận cảnh báo IP của Quản trị viên · spec 0036 · cập nhật 2026-12-10

_Các bước suy từ tiêu chí chấp nhận và bảng Value sourcing của spec 0036. `/check verify` chạy; `/test` khóa các bước bền._

Ở dev, thư nằm trong Mailpit (`http://localhost:8025`). Sau khi thử, gỡ chặn IP trên `/chan-ip` và đưa hai công tắc về mặc định.

## UI / manual

- [x] Quản trị viên chưa đổi gì: `/ho-so` có khối "Cảnh báo IP", "sắp bị chặn" bật, "đã bị chặn" tắt → AC-1, AC-12
- [x] Vai trò khác mở `/ho-so`: không có khối, tab Network không có request `ip-alerts` → AC-2, AC-12
- [ ] Hai Quản trị viên: A tắt "sắp bị chặn", B tải lại thì dòng "n Quản trị viên khác đang nhận" giảm 1 → AC-2, AC-12
- [ ] Quản trị viên có email là chuỗi rỗng (chỉ đặt được bằng SQL): khối hiện câu nhắc chưa có email, không được đếm → AC-2, AC-12
- [ ] Khóa tài khoản một Quản trị viên đang bật: không còn được đếm, và không nhận thư → AC-2, AC-5
- [x] Gạt một công tắc: cả hai bị vô hiệu lúc lưu, có toast "Đã lưu tùy chọn cảnh báo", tải lại trang vẫn giữ → AC-3, AC-13
- [ ] Gỡ vai trò Quản trị viên khi người đó đang mở `/ho-so`, rồi gạt: công tắc trở về, hiện "Bạn không còn quyền Quản trị viên." → AC-3, AC-13
- [x] Mỗi lần đổi thật có một dòng nhật ký "Đổi tùy chọn nhận cảnh báo IP" với giá trị trước và sau → AC-4
- [x] Người cuối tắt "sắp bị chặn": hộp xác nhận mở, focus ở "Giữ nhận thư"; chọn giữ thì không đổi, "Vẫn tắt" thì lưu và log WARN → AC-4, AC-14
- [ ] Mở hai tab, ở tab khác làm số người nhận đổi, rồi tắt: hộp xác nhận theo số liệu mới nhất → AC-14
- [ ] A tắt "sắp bị chặn", B bật; sai tới lần 15 thì chỉ B nhận thư → AC-5
- [ ] A bật "đã bị chặn"; sai tới lần 20 thì A nhận đúng một thư "Đã chặn", lần 21 không thêm → AC-6, AC-7
- [ ] Đặt bộ đếm 19 rồi đăng nhập đúng: không có thư "đã bị chặn" → AC-6
- [x] 10 yêu cầu quên mật khẩu từ một IP: có thư "10 lần trong 60 phút" → AC-6, AC-9
- [ ] Gỡ chặn rồi để IP bị chặn lại: có thư mới → AC-7
- [ ] 11 IP khác nhau bị chặn trong một giờ: chỉ 10 thư "đã bị chặn", có log WARN; thư "sắp bị chặn" không bị ảnh hưởng → AC-8
- [ ] Chưa ai bật "đã bị chặn": IP bị chặn không tạo dòng lịch sử `DA_CHAN` → AC-8
- [x] Đọc thư "đã bị chặn": IP, loại, số lần, giờ chặn đến, link mở tab "Đang chặn" đúng IP, không có tài khoản bị dò → AC-9
- [ ] Đổi `app.timezone`: giờ "Bị chặn đến" đổi theo → AC-9
- [ ] `APP_PUBLIC_URL` rỗng: thư vẫn gửi, không có link `/chan-ip` và link Hồ sơ → AC-9, AC-10
- [x] Bấm link chân thư (đã đăng nhập): `/ho-so` cuộn tới khối, tiêu đề nhận focus → AC-10
- [ ] Tắt Mailpit rồi để IP bị chặn: vẫn 429 kèm `Retry-After`, log ERROR không có địa chỉ email → AC-11
- [ ] Làm `GET` lỗi (tắt backend): "Không tải được tùy chọn cảnh báo." và nút "Thử lại" → AC-12
- [x] Chỉ dùng bàn phím: Tab, Space, Escape trên hộp xác nhận, focus trả về công tắc → AC-15

## Commands

- [x] `cd backend && mvnw.cmd verify` → xanh, `openapi.json` chỉ thêm hai operation và hai schema → AC-16
- [x] `cd frontend && pnpm test && pnpm typecheck && pnpm lint && pnpm build` → xanh → AC-16
- [x] `curl` `GET`/`PUT /api/v1/auth/profile/ip-alerts`: không đăng nhập 401, vai trò khác 403, thiếu trường 400 `VALIDATION_FAILED` → AC-2, AC-3

## Acceptance-criteria coverage

AC-1 tới AC-16 đều có ít nhất một bước ở trên.
