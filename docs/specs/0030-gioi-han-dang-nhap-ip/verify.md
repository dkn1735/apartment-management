# Verify: Giới hạn đăng nhập theo IP · spec 0030 · updated 2026-12-09
_Steps derived from spec 0030 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual
- [x] Trên `/dang-nhap`, nhập sai 20 lần từ cùng một mạng rồi thử lại → vùng `role="alert"` hiện "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau 15 phút.", nút "Đăng nhập" vẫn bật, và nếu 429 `AUTH_IP_RATE_LIMITED` tới trước lần 401 đầu tiên thì không hiện câu gợi ý khóa tài khoản  → AC-16
- [x] Trên `/dang-nhap`, giả lập phản hồi 429 `AUTH_IP_RATE_LIMITED` không có header `Retry-After` → vùng `role="alert"` hiện "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ít phút.", nút "Đăng nhập" vẫn bật  → AC-16
- [x] `/nhat-ky` lọc loại "Chặn đăng nhập từ một địa chỉ IP" → có dòng, đối tượng `DiaChiIp`, `dia_chi_ip` là IP thật  → AC-10, AC-16

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, gồm `GioiHanIpDangNhapIntegrationTest`, `IpNguoiGoiBatIntegrationTest`, `KhoaIpTest`, `IpNguoiGoiFilterTest`  → AC-1 đến AC-14
- [x] Sai 20 lần từ IP A (20 định danh khác nhau): lần 20 trả 429 `AUTH_IP_RATE_LIMITED`, `Retry-After: 900`; IP B đăng nhập đúng vẫn 200  → AC-1, AC-2, AC-6
- [x] IP A đang chặn: gửi 10 lần sai cho một tài khoản có thật → `so_lan_dang_nhap_sai` vẫn 0, không có dòng nhật ký mới  → AC-2
- [x] Sai 19, đúng 1, sai 1 → bị chặn ở lần sai; sai 19 rồi lần 20 đúng → không chặn, không có `AUTH_CHAN_IP_DANG_NHAP`  → AC-3, AC-10
- [x] Lượt 20 trùng lượt thứ 5 của tài khoản → 429 `AUTH_IP_RATE_LIMITED`, nhật ký đúng ba dòng theo thứ tự  → AC-4, AC-5, AC-10
- [x] Đổi `Clock` +15 phút và +14 phút 59 giây → bộ đếm về 0 và bị chặn tương ứng  → AC-7
- [x] 40 request song song từ một khóa IP → đúng 20 lần bcrypt, 21 response 429  → AC-8
- [x] `KhoaIp.tu` với IPv4, `::ffff:`, IPv6 đầy đủ và rút gọn, `::1`, có zone, chuỗi rác  → AC-9
- [x] Filter tắt: `remoteAddr=10.0.0.5` + `X-Forwarded-For: 9.9.9.9` ghi `10.0.0.5`; bật: `172.18.0.5` + `9.9.9.9, 203.0.113.7` ra `203.0.113.7`, `abc` ra `172.18.0.5`  → AC-13, AC-14
- [x] `docker compose -f docker-compose.prod.yml up --build`, rồi `curl -i -H "X-Forwarded-For: 9.9.9.9" -H "X-Requested-With: XMLHttpRequest" -H "Content-Type: application/json" -d '{"taiKhoan":"0900000001","matKhau":"ChungCu@2026"}' http://localhost:3000/api/v1/auth/login` → `nhat_ky_he_thong.dia_chi_ip` và `phien_dang_nhap.dia_chi_ip` khác `9.9.9.9`, bằng `request.remote_ip` trong `docker compose -f docker-compose.prod.yml logs proxy`  → AC-15
- [x] Từ máy host, `curl http://localhost:8080` và cổng của frontend → không kết nối được  → AC-15
- [x] Sau khi bị chặn, chạy `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM dang_nhap_sai_ip"` → đăng nhập lại được  → AC-19
- [x] `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts` sinh lại không còn khác biệt (`git diff --exit-code`)  → AC-17
- [x] `cd frontend && pnpm.cmd vitest run src/lib/api/error-messages.test.ts src/app/dang-nhap/login-form.test.tsx "src/app/(app)/nhat-ky/nhat-ky-view.test.tsx"` → xanh (gồm `thongBaoChanIp`, `AUTH_IP_RATE_LIMITED` có và thiếu `Retry-After`, và `AUTH_CHAN_IP_DANG_NHAP` trên `/nhat-ky`)  → AC-10, AC-16

## Acceptance-criteria coverage
- AC-1, AC-2, AC-6 … bước 2, 3 · AC-3 … bước 4 · AC-4, AC-5, AC-10 … bước 5 · AC-7 … bước 6 · AC-8 … bước 7 · AC-9 … bước 8 · AC-13, AC-14 … bước 9 · AC-15 … bước 10, 11 · AC-19 … bước 12 · AC-17 … bước 13 · AC-11, AC-12 … test tích hợp · AC-16 … bước UI 1, 2 và lệnh Vitest frontend · AC-18 … xem câu chữ ở `AuthController`, `NguCanhYeuCauWeb`, `README`, còn 0009 và 0029 do `/sync`
