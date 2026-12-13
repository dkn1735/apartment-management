# Verify: Email tóm tắt khi cảnh báo IP vượt trần · spec 0037 · updated 2026-12-13

_Steps derived from spec 0037 acceptance criteria and its Value sourcing table. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual (cần `docker compose up -d`, backend dev, Mailpit ở http://localhost:8025)

- [ ] Đặt `app.security.ip-alert-summary-cron` thành `0 * * * * *` khi thử tay, lấp trần `SAP_CHAN` bằng 10 dòng `canh_bao_ip_da_gui`, cho một IP sai tới lần 15 → Mailpit nhận đúng một thư "Cảnh báo: đang bị dò từ nhiều IP (1 IP chưa được báo)" trong vòng một phút → AC-4, AC-5, AC-9
- [ ] Trong thư đó bấm link `/chan-ip?che-do=dang-dem` → mở đúng tab IP đang đếm; link `/ho-so#ho-so-canh-bao-ip` ở chân thư mở đúng khối "Cảnh báo IP" → AC-8
- [ ] Tắt cả hai công tắc của mọi Quản trị viên rồi gom → không có thư, log WARN `Tóm tắt cảnh báo IP không có người nhận` → AC-6
- [ ] Bật `app.public-url` rỗng rồi gom → thư vẫn tới, không có link nào → AC-8
- [ ] Đăng nhập sai và quên mật khẩu trong lúc trần đầy → response và nhật ký kiểm toán giống hệt khi trần chưa đầy → AC-10, AC-12

## Commands

- [ ] `cd backend && mvnw.cmd test -Dtest=TomTatCanhBaoIpIntegrationTest,TomTatCanhBaoIpTest` → xanh → AC-1 đến AC-11
- [ ] `cd backend && mvnw.cmd verify` → xanh, `git diff --exit-code docs/api/openapi.json` không đổi → AC-12
- [ ] `psql` vào dev DB sau `spring-boot:run`: `\d canh_bao_ip_bi_bo`, `\d tom_tat_canh_bao_ip` → hai bảng, index một phần `uq_canh_bao_ip_bi_bo_cho`, khóa ngoại CASCADE → V35

## Value sourcing (mỗi dòng một bước, kèm biên dễ sai)

- [ ] `muc` của dòng chờ: bỏ thư sắp chặn ghi `SAP_CHAN`, bỏ thư đã chặn ghi `DA_CHAN`; không ai bật "đã bị chặn" thì không có dòng `DA_CHAN` → AC-1, AC-2
- [ ] `loai`, `khoaIp`, `now` của dòng chờ: đúng `DANG_NHAP` hoặc `QUEN_MAT_KHAU`, khóa IPv6 dạng `/64` → AC-1
- [ ] Rút: IP được báo riêng khi trần có chỗ thì dòng chờ `SAP_CHAN` của nó biến mất, dòng đã gán `ma_tom_tat` vẫn còn → AC-3
- [ ] `now` của job: cắt về đầu phút; chạy ở T+50 ms rồi T+60 phút+10 ms thì thư thứ hai vẫn được gửi → AC-4
- [ ] Đã có thư trong 60 phút: thư lúc 10:00 chặn lần gom 10:59, cho phép 11:00 đúng; hàng chờ rỗng không tạo dòng `tom_tat_canh_bao_ip` → AC-4
- [ ] Lịch chạy: đổi cron trong yml thì job chạy theo; đặt `-` thì job tắt → AC-4
- [ ] Khóa: `tomTat` song song với request bị bỏ, không dòng nào được gán mà thiếu trong số liệu → AC-5
- [ ] Các dòng được gom: số liệu trong thư bằng đúng các dòng `RETURNING` của câu `UPDATE` → AC-5
- [ ] Người nhận và phần của họ: A chỉ bật sắp chặn, B chỉ bật đã chặn, C bật cả hai; người tạm khóa hoặc email rỗng không nhận → AC-6
- [ ] `soIpKhac`: 8 dòng chờ thì thư ghi `... và 3 IP khác` → AC-7
- [ ] Số IP theo loại và tổng lần bỏ: bỏ dòng có số 0, tổng bằng tổng `so_lan_bo` → AC-7
- [ ] Khoảng thời gian: đổi `app.timezone`, giờ trong thư đổi theo; hai mốc cùng phút thì ghi `Lúc …` → AC-7
- [ ] IP tiêu biểu: 5 dòng đầu theo `so_lan_bo` giảm, `bo_cuoi_luc` giảm, khóa tăng, loại tăng; khóa IPv6 hiển thị rút gọn → AC-7
- [ ] `n` trong tiêu đề: người chỉ nhận một phần chỉ đếm IP của phần đó → AC-7
- [ ] Nhãn loại và escape: giá trị lạ như `<b>` bị escape trong HTML, thư không chứa email hay tài khoản bị dò → AC-7
- [ ] Link phần: sắp chặn trỏ `/chan-ip?che-do=dang-dem`, đã chặn trỏ `/chan-ip`, rỗng `public-url` thì bỏ link → AC-8
- [ ] Chân thư: ba tập mức cho ba câu đúng → AC-8
- [ ] Lịch sử: `so_ip_sap_chan`, `so_ip_da_chan`, `so_nguoi_nhan` khớp số dòng gom và số thư; gửi SMTP hỏng không đổi `so_nguoi_nhan` → AC-6, AC-9
- [ ] Dọn: mốc 1 ngày theo `Clock` của job; thư và dòng chờ đúng 24 giờ còn, 24 giờ 1 giây bị xóa → AC-11

## Acceptance-criteria coverage

- AC-1 · AC-2 · AC-3 … `TomTatCanhBaoIpIntegrationTest` (ghi, đã chặn, rút) · AC-4 … khoảng cách và độ lệch cron · AC-5 … gom và song song · AC-6 … theo công tắc, không người nhận · AC-7 … `TomTatCanhBaoIpTest`, thư tích hợp · AC-8 … link và chân thư · AC-9 … `TomTatCanhBaoIpTest` (gửi hỏng, hàng đợi đầy) · AC-10 … job bắt lỗi; còn thiếu test `ghiBiBo` ném lỗi · AC-11 … dọn · AC-12 … `mvnw verify`
