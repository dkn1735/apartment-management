# Verify: Cảnh báo chủ động khi IP sắp bị chặn · spec 0035 · updated 2026-12-10

_Steps derived from spec 0035 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual

- [ ] Từ một IP, đăng nhập sai 14 lần thì chưa có thư; lần 15 thì mỗi Quản trị viên đang hoạt động có email nhận đúng một thư; lần 16 đến 19 không thêm thư → AC-1, AC-3, AC-6
- [ ] Gửi yêu cầu quên mật khẩu thứ 8 từ một IP thì có thư "8 / 10"; status, body, header giống hệt lần thứ 7 → AC-2, AC-9
- [ ] Đặt bộ đếm ở 14 rồi đăng nhập đúng thì không có thư; đặt ở 19 rồi đăng nhập sai (bị chặn) cũng không có thư → AC-1, AC-4
- [ ] Sau một cảnh báo, xóa bộ đếm trên `/chan-ip` rồi sai lại tới 15 thì có thư mới → AC-3
- [ ] 12 IP cùng chạm mức trong một giờ thì chỉ có 10 cảnh báo, 2 dòng WARN vượt trần → AC-5
- [ ] Tắt Mailpit rồi đăng nhập sai ở lượt đạt mức: vẫn 401, log ERROR không chứa địa chỉ email → AC-8, AC-9
- [ ] Đọc thư: tiêu đề đúng loại, IPv6 hiện dạng rút gọn kèm "cả dải /64", số lần, giờ hết đếm, không chứa tài khoản bị dò → AC-7
- [ ] Bấm link trong thư thì mở tab "Đang đếm" đã lọc đúng IP; thử cả khi chưa đăng nhập → AC-7, AC-13
- [ ] Đổi `app.timezone` thì giờ trong thư đổi theo; đổi `APP_PUBLIC_URL` thì link đổi theo → AC-7
- [ ] Không có dòng nhật ký kiểm toán mới cho cảnh báo; log INFO có `soNguoiNhan` → AC-11

## Commands

- [ ] `cd backend && mvnw.cmd verify` → xanh, test của spec 0030 đến 0034 vẫn qua → AC-10, AC-12
- [ ] `git status --short docs/api` sau verify → rỗng → AC-13

## Acceptance-criteria coverage

- AC-1: bước 1, 3 · AC-2: bước 2 · AC-3: bước 1, 4 · AC-4: bước 3 · AC-5: bước 5 · AC-6: bước 1
- AC-7: bước 7, 8, 9 · AC-8: bước 6 · AC-9: bước 2, 6 · AC-10: lệnh 1 · AC-11: bước 10
- AC-12: lệnh 1 (test job dọn) · AC-13: bước 8, lệnh 2
