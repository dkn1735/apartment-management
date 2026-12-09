# Verify: Xem IP đang đếm · spec 0033 · updated 2026-12-10

_Các bước rút từ tiêu chí chấp nhận của spec 0033. `/check verify` chạy chúng; `/test` khóa các bước bền._

Chuẩn bị: `docker compose up -d`, backend (có profile `seed`), `pnpm dev`, đăng nhập Quản trị viên mẫu (`0900000001`). Bản dev gần như chỉ có một IP, nên dữ liệu nhiều IP chèn thẳng vào database dev. Mở SQL bằng:

```
docker compose exec db psql -U chungcu -d chungcu
```

## Commands

- [x] Chèn dữ liệu thử (lệnh dưới) rồi mở `/chan-ip?che-do=dang-dem` → thấy đúng 3 dòng: `10.0.0.1` (16 / 20), `10.0.0.1` Quên mật khẩu (7 / 10), `10.0.0.2` (3 / 20). Không thấy `10.0.0.3` (đang chặn), `10.0.0.4` (hết cửa sổ), `10.0.0.5` (bộ đếm 0)        → AC-1, AC-2

```sql
INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, khoa_tam_den, lan_sai_cuoi_luc) VALUES
  ('10.0.0.1', 16, NULL, now()),
  ('10.0.0.2', 3, NULL, now()),
  ('10.0.0.3', 5, now() + interval '1 hour', now()),
  ('10.0.0.4', 9, NULL, now() - interval '16 minutes'),
  ('10.0.0.5', 0, NULL, now());
INSERT INTO yeu_cau_dat_lai_ip (khoa_ip, so_yeu_cau, khoa_tam_den, lan_cuoi_luc) VALUES
  ('10.0.0.1', 7, NULL, now());
```

- [x] Ghi lại hai bảng (`SELECT * FROM dang_nhap_sai_ip ORDER BY khoa_ip;` và `SELECT * FROM yeu_cau_dat_lai_ip ORDER BY khoa_ip;`), tải tab vài lần, đọc lại → không cột nào đổi, nhật ký không có dòng mới        → AC-7
- [x] `UPDATE yeu_cau_dat_lai_ip SET so_yeu_cau = 8, lan_cuoi_luc = now() WHERE khoa_ip = '10.0.0.1';` rồi "Tải lại" → dòng Quên mật khẩu có "Sắp bị chặn"; để 7 thì không        → AC-3, AC-10
- [x] `UPDATE dang_nhap_sai_ip SET so_lan_sai = 25, lan_sai_cuoi_luc = now() WHERE khoa_ip = '10.0.0.2';` → hiện "25 / 20", thanh mức đầy đúng 100%        → AC-1, AC-9
- [x] Dọn dữ liệu thử: `DELETE FROM dang_nhap_sai_ip WHERE khoa_ip LIKE '10.0.0.%'; DELETE FROM yeu_cau_dat_lai_ip WHERE khoa_ip LIKE '10.0.0.%';`
- [x] `cd backend && mvnw.cmd verify` rồi `cd frontend && pnpm gen:api`, `git diff --exit-code docs/api frontend/src/lib/api` sau khi đã commit → không lệch        → AC-13

## UI / manual

Nguồn giá trị (bảng Value sourcing của spec), kiểm bằng luồng thật:

- [x] Ở cửa sổ ẩn danh nhập sai mật khẩu 3 lần với một số điện thoại không tồn tại → tab "Đang đếm" có một dòng Đăng nhập "3 / 20", "Lần cuối" đúng giờ lần sai thứ ba (giờ Việt Nam), "Hết đếm lúc" muộn hơn đúng 15 phút, "Còn lại" 15 phút; đúng địa chỉ IP của máy gọi        → AC-1
- [x] Đăng nhập đúng từ cùng IP rồi "Tải lại" → số lần vẫn 3, "Lần cuối" và "Hết đếm lúc" không đổi        → AC-1
- [x] Gửi quên mật khẩu 2 lần → thêm dòng Quên mật khẩu "2 / 10", "Hết đếm lúc" muộn hơn 60 phút        → AC-1
- [x] Đợi một phút rồi "Tải lại" → "Còn lại" giảm        → AC-1
- [ ] Gõ IP (cả IPv6 trong cùng /64 nếu có dòng IPv6) và một đoạn IP vào ô tìm, đổi bộ lọc loại → danh sách khớp; `?loai=ABC&che-do=dang-dem` hiện khung lỗi bộ lọc        → AC-5
- [x] Bấm tiêu đề "Số lần" và "Hết đếm lúc" → thứ tự đổi, URL đổi; bấm "Hết đếm lúc" ba lần thì `sort` biến khỏi URL và mũi tên giảm dần nằm ở "Số lần"; mặc định dòng gần ngưỡng nhất ở trên        → AC-4, AC-11
- [x] Hơn 20 dòng (chèn thêm bằng `generate_series`) → hai trang không trùng dòng; ở trang 2 xóa bớt bằng SQL rồi "Tải lại" thì lùi về trang cuối        → AC-4, AC-11
- [x] Đổi tab → URL thêm hoặc bỏ `che-do`, giữ `loai`, `q`, `size`, bỏ `page`, `sort`; nút Back trả lại tab trước; `?che-do=abc` mở tab "Đang chặn"        → AC-8
- [x] Chỉ dùng bàn phím: Tab tới hai tab, mũi tên chỉ chuyển focus, Enter hoặc Space mới đổi; focus luôn thấy; trình đọc màn hình đọc "3 trên 20 lần"        → AC-12
- [x] Màn hình hẹp 375px: trang không tràn ngang, bảng cuộn trong khung        → AC-9, AC-12
- [x] Tab "Đang chặn" vẫn như cũ, gỡ chặn được và focus về ô tìm        → AC-7, AC-8
- [x] Đăng nhập Ban quản lý, Kế toán, Cư dân: menu không có mục "IP bị chặn", vào thẳng `/chan-ip?che-do=dang-dem` bị chặn; gọi `GET /api/v1/ip-counters` nhận 403, không đăng nhập nhận 401        → AC-6

## Acceptance criteria coverage

- AC-1, AC-2: chèn dữ liệu thử và luồng thật. Đúng biên `lanCuoi + T` đã khóa trong `DemIpIntegrationTest`.
- AC-3, AC-10: hai bước nâng số lần bằng SQL. AC-4, AC-11: sắp xếp, phân trang. AC-5: tìm và lọc. AC-6: phân quyền.
- AC-7: chỉ đọc. AC-8: tab trên URL. AC-9, AC-12: bảng, bàn phím, màn hẹp. AC-13: sinh lại hợp đồng.
