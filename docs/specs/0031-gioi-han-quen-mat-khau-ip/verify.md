# Verify: Giới hạn quên mật khẩu theo IP · spec 0031 · updated 2026-12-09
_Steps derived from spec 0031 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual
- [x] Mở `/quen-mat-khau`, gửi 10 lần với email bất kỳ → cả 10 lần hiện câu phản hồi chung → AC-1
- [x] Gửi lần thứ 11 → vùng `role="alert"` hiện "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau 60 phút.", email vẫn trong ô, nút gửi bật, form không chuyển sang "đã gửi" → AC-2, AC-13
- [x] Lần thứ 11 với email có tài khoản và với email không có: câu báo giống hệt → AC-3
- [x] Từ máy khác (IP khác) yêu cầu cho tài khoản thật trong lúc IP đầu đang bị chặn → nhận email trong Mailpit → AC-2, AC-7
- [x] Gửi email sai định dạng khi đang bị chặn → vẫn báo lỗi định dạng ở ô email, không báo chặn → AC-1
- [x] Mở `/nhat-ky` với Admin → có loại "Chặn yêu cầu đặt lại mật khẩu từ một địa chỉ IP" trong bộ lọc và dòng của lượt thứ 10, không chứa email → AC-9
- [x] Bản prod (Caddy): hai trình duyệt ở hai IP khác nhau đếm riêng (cờ `APP_PROXY_TIN_X_FORWARDED_FOR` bật) → AC-7

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` có 429 kèm `Retry-After` ở `yeuCauDatLaiMatKhauEmail` → AC-14
- [x] `git diff --exit-code docs/api/openapi.json frontend/src/lib/api/schema.d.ts` sau khi sinh lại → sạch → AC-14
- [x] `cd frontend && pnpm gen:api && pnpm typecheck && pnpm lint && pnpm format:check` → xanh → AC-13, AC-14
- [x] `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM yeu_cau_dat_lai_ip"` (đổi `-U`, `-d` nếu `.env` khác) → yêu cầu lại được ngay → AC-15
- [x] Tắt DB giữa chừng rồi gửi yêu cầu → 500, không có email, không có dòng yêu cầu → AC-11

## Acceptance-criteria coverage
- AC-1, AC-2, AC-3 · AC-4, AC-5, AC-6, AC-7, AC-8 · AC-9, AC-10, AC-12 · AC-11 · AC-13 · AC-14, AC-15: các bước trên; test tự động ở `QuenMatKhauGioiHanIpIntegrationTest`, `QuenMatKhauServiceIpTest`, `error-messages.test.ts`, `quen-mat-khau-form.test.tsx`.
