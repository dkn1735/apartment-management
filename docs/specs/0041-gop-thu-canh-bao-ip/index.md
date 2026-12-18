# 0041. Gộp thư cảnh báo IP theo đợt 5 phút: thư đầu gửi ngay, các IP sau gom vào một thư, trần tính theo số thư

**Date**: 2026-12-18
**Status**: Accepted

## Summary

Khi bị dò rải từ nhiều IP, Quản trị viên hiện chỉ nhận 10 thư riêng đầu tiên mỗi giờ. Mọi IP sau đó phải đợi thư tóm tắt, có khi muộn tới 75 phút. Spec này giữ thư riêng gửi ngay cho IP đầu tiên, rồi mở một "đợt" (khoảng gom) 5 phút. Các IP chạm mức trong đợt được gom vào một thư gộp nhiều IP, gửi khi đợt kết thúc. Trần 10 mỗi giờ của mỗi mức nay tính theo số thư chứ không theo số IP, nên 10 chỗ báo được rất nhiều IP và thư tóm tắt của 0037 gần như chỉ còn dùng khi bị dò rất nặng. Tính năng cần migration `V39` (một bảng mới, ba cột mới), một job chạy mỗi phút, và một công tắc bật tắt cấu hình được. Không có endpoint hay giao diện mới.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn được báo về các IP mới trong vài phút khi bị dò rải, thay vì đợi thư tóm tắt muộn tới cả giờ, để kịp xóa bộ đếm hay gỡ chặn cho mạng tin cậy.
- Là Quản trị viên, tôi muốn các IP chạm mức gần nhau được gom vào một thư, để hộp thư không bị dồn hàng chục thư.
- Là Quản trị viên, tôi muốn một sự cố đơn lẻ, khi hệ thống không đang bị dò, vẫn được báo ngay như hôm nay, không bị chậm vì cơ chế gộp.
- Là người vận hành, tôi muốn tắt được cơ chế gộp mà không phải build lại, để quay về cách gửi cũ khi cần.

**Thuật ngữ dùng trong spec**:
- **Mức**, **loại**, **khóa IP**, **đợt đếm**: theo spec 0035, 0036. **Dòng chờ**, **hàng chờ**, **thư tóm tắt**: theo spec 0037.
- **Đợt gộp** (gọi tắt **đợt**): một dòng `dot_gop_canh_bao_ip` của một mức, kéo dài từ `mo_luc` tới `het_luc = mo_luc + 5 phút`. Đợt khác hẳn với "đợt đếm" của 0035.
- **Đợt đang mở** của một mức: dòng có `dong_luc IS NULL` **và** `het_luc > now`. **Đợt quá hạn**: `dong_luc IS NULL` và `het_luc <= now` (job chưa đóng).
- **Thành viên** của đợt: dòng `canh_bao_ip_da_gui` có `ma_dot` trỏ tới đợt đó.
- **Thư riêng**: thư một IP của 0035 ("sắp bị chặn") hoặc 0036 ("đã bị chặn"), nội dung không đổi. **Thư gộp**: thư mới nhiều IP của spec này.
- **Chỗ trong trần**: một thư riêng, hoặc một đợt có ít nhất một thành viên, trong 60 phút gần nhất của mức đó.
- **Công tắc gộp**: thuộc tính `app.security.ip-alert-batch-enabled`.

**Acceptance criteria**:

- **AC-1**: Công tắc gộp: `CanhBaoIpGhi` và `GopCanhBaoIpGhi` đọc `app.security.ip-alert-batch-enabled` qua `@Value("${app.security.ip-alert-batch-enabled:false}")` ở constructor, **không** thêm field vào `AppProperties`. Mặc định trong code là `false`, để profile nào thiếu thuộc tính cũng không vô tình bật gộp. `application.yml` đặt `true`, `application-test.yml` đặt `false`. Khi `false`: không mở đợt nào và không IP nào vào đợt, nên hành vi giống hệt 0035, 0036, 0037 (thư riêng, trần 10, hàng chờ, thư tóm tắt). Job ở AC-7 vẫn chạy và vẫn đóng các đợt còn sót (đợt mở trước khi tắt), nhưng không mở đợt nối tiếp.
- **AC-2**: Trần tính theo thư: `CanhBaoIpRepository.demDaGuiTu(muc, tu)` đổi thành tổng của hai phần (câu SQL ở *Feature design*). Phần một: thư riêng, tức dòng `canh_bao_ip_da_gui` của mức có `ma_dot IS NULL` và `gui_luc > tu`, giống hệt câu cũ khi chưa có đợt. Phần hai: đợt của mức **có ít nhất một thành viên**, và chưa đóng (`dong_luc IS NULL`, kể cả đợt quá hạn vì thư của nó chưa đi) hoặc đã đóng với `dong_luc > tu`. Đợt được đếm theo lúc đóng (lúc thư gộp được xếp gửi), không theo lúc thành viên vào, nên trong mọi cửa sổ 60 phút thật, số thư của một mức không vượt 10. Một đợt tính đúng một chỗ, dù có bao nhiêu thành viên; đợt trống không tính. Hằng `TRAN_MOI_GIO`, `TRAN_DA_CHAN_MOI_GIO` (10) và `CUA_SO_TRAN` (60 phút) giữ nguyên.
- **AC-3**: Thư riêng mở đợt, mức "sắp bị chặn": trong `CanhBaoIpGhi.xepGui`, sau khi lấy khóa trần, khi mức `SAP_CHAN` **không có đợt đang mở**, trần còn chỗ, và `danhDau` trả về một dòng, thì hệ thống làm đúng như 0035 và 0037 (ghi `canh_bao_ip_da_gui` không có `ma_dot`, `rutKhoi`, phát `CanhBaoIpDaXep`, thư riêng không đổi chữ nào). Công tắc gộp bật thì trong cùng transaction mở thêm đợt `SAP_CHAN` với `mo_luc = now`, `het_luc = now + 5 phút`, bằng `INSERT ... ON CONFLICT DO NOTHING` trên unique index một phần (AC-6). Thư riêng gửi cả khi không ai nhận (nhánh WARN có sẵn), và đợt vẫn được mở.
- **AC-4**: Vào đợt, mức "sắp bị chặn": khi mức `SAP_CHAN` có đợt đang mở và công tắc gộp bật:
  1. Đợt chưa có thành viên thì IP này sẽ chiếm chỗ của đợt, nên phải kiểm trần. Trần đầy thì làm đúng như 0037 AC-1 (log WARN có sẵn, `ghiBiBo`, dừng). Đợt đã có thành viên thì đợt đã giữ chỗ, **không** kiểm trần nữa.
  2. Gọi `danhDau` như cũ. Không có dòng trả về thì dừng (IP đã được báo trong đợt đếm này).
  3. Có dòng thì ghi `canh_bao_ip_da_gui` với `ma_dot` của đợt, `so_lan = dong.soLan()`, `moc_luc = dong.lanCuoi() + T` (lúc bộ đếm tự về 0, đúng giá trị `hetDemLuc` của thư riêng), `gui_luc = now`. Gọi `rutKhoi(SAP_CHAN, loai, khoaIp)` như khi gửi thư riêng. **Không** phát `CanhBaoIpDaXep`, không gửi thư riêng. Log INFO `Đã thêm IP vào đợt gộp cảnh báo IP: maDot={}, muc={}, loai={}, khoaIp={}, soLan={}`.
  4. Bước vào đợt **không** đọc người nhận. Khi không ai bật công tắc "sắp bị chặn", IP vẫn vào đợt và đợt vẫn chiếm chỗ, giống đường thư riêng hôm nay (vẫn ghi lịch sử và log WARN). Người nhận chỉ đọc lúc đóng đợt (AC-7 bước 5).
  5. Đợt đang mở có thể là đợt nối tiếp (AC-7 bước 6). Một IP chạm mức lúc đó vào đợt và được báo trong khoảng 6 phút, không có thư riêng ngay. Đây là chủ ý: đợt nối tiếp chỉ có ngay sau một đợt có IP, tức là lúc đang bị dò.
- **AC-5**: Mức "đã bị chặn": `CanhBaoIpGhi.xepGuiDaChan` làm theo cùng luật ở AC-3 và AC-4, với ba khác biệt: nhánh "không ai nhận" có sẵn vẫn chạy trước tiên (không ai bật công tắc "đã bị chặn" thì không ghi gì, không mở đợt, không vào đợt); không có bước `danhDau`; thành viên ghi `so_lan = NULL`, `moc_luc = chanDen`. Không có `rutKhoi` cho mức `DA_CHAN` (như 0037 AC-3). Vì không có `danhDau`, một IP có thể bị chặn hai lần trong một đợt (bị chặn, được gỡ sớm theo 0032, rồi bị chặn lại). Lần sau **không** thêm thành viên: câu ghi thành viên dùng `ON CONFLICT DO NOTHING` trên unique index một phần `(ma_dot, loai, khoa_ip)`, nên `n` và danh sách không bị trùng. Lần sau cũng không gửi thư riêng và không log INFO "Đã thêm IP" (câu ghi trả 0 dòng thì log DEBUG).
- **AC-6**: Mỗi mức có nhiều nhất một đợt chưa đóng (unique index một phần trên `muc` khi `dong_luc IS NULL`). Khi mức có **đợt quá hạn** (job chậm, lỗi, hoặc cron đặt `"-"`), một IP mới chạm mức được xử lý như không có đợt đang mở: kiểm trần, gửi thư riêng như AC-3. Câu mở đợt chạm unique index nên không mở đợt mới, không báo lỗi, cho tới khi job đóng đợt quá hạn. Vì vậy job hỏng thì hệ thống tự lui về cách của 0035, 0036, và không IP nào kẹt trong đợt.
- **AC-7**: Job đóng đợt: bean `GopCanhBaoIpJob` chạy theo `@Scheduled(cron = "${app.security.ip-alert-batch-cron}", zone = "${app.timezone}")`. Mặc định trong `application.yml` là `"0 * * * * *"` (mỗi phút), `application-test.yml` đặt `"-"`. Mỗi lần chạy lấy `now` từ `Clock` rồi gọi `GopCanhBaoIpGhi.dongDot(now)`. Trong một transaction, hệ thống làm theo thứ tự:
  1. Lấy khóa `KHOA_CANH_BAO_IP` qua `CanhBaoIpRepository.khoaTran()`.
  2. Đọc các đợt có `dong_luc IS NULL AND het_luc <= now`, xếp theo `muc`.
  3. Với mỗi đợt, đọc thành viên theo `gui_luc` tăng dần rồi `ma` tăng dần.
  4. Không có thành viên thì cập nhật `dong_luc = now`, `so_ip = 0`, `so_nguoi_nhan = 0` và không làm gì thêm (không nối đợt).
  5. Có thành viên thì đọc người nhận `VaiTroQuery.emailQuanTriVienNhan(muc)` (công tắc mức của 0036 lúc đóng; **không** xét công tắc tóm tắt của 0040), cập nhật `dong_luc = now`, `so_ip`, `so_nguoi_nhan`. Có người nhận thì phát `DotGopCanhBaoIpDaXep` và log INFO `Đã xếp thư gộp cảnh báo IP: maDot={}, muc={}, soIp={}, soNguoiNhan={}`. Không có người nhận thì không phát sự kiện, log WARN `Thư gộp cảnh báo IP không có người nhận: maDot={}, muc={}, soIp={}`.
  6. Đợt có thành viên và công tắc gộp bật thì mở ngay đợt nối tiếp cùng mức với `mo_luc = now`, `het_luc = now + 5 phút` (cùng câu `ON CONFLICT DO NOTHING`). Đợt nối tiếp không có thư riêng mở đầu, và chưa chiếm chỗ cho tới khi có thành viên đầu tiên (AC-4 bước 1).
- **AC-8**: Nội dung thư gộp (bản chữ thường và HTML, mọi giá trị chèn vào HTML đều escape, bố cục theo `EmailCanhBaoIp`). Ở đây `n` là số thành viên, `{loai}` là "Đăng nhập sai" hoặc "Quên mật khẩu", giờ theo `app.timezone` dạng `HH:mm dd/MM/yyyy`:
  - Tiêu đề: `Cảnh báo: thêm {n} IP sắp bị chặn` hoặc `Cảnh báo: thêm {n} IP đã bị chặn`.
  - Câu mở đầu: `Từ {mo_luc} tới {het_luc}, có thêm {n} IP chạm mức sắp bị chặn.` (hoặc `... {n} IP bị chặn.`), rồi câu `Các IP này được gộp vào một thư để hộp thư của bạn không bị dồn.`
  - Danh sách tối đa 20 thành viên đầu theo thứ tự ở AC-7 bước 3. Mỗi dòng mức sắp chặn: `{KhoaIp.hienThi(khoaIp)} ({loai}, {so_lan}/{nguong} lần, bộ đếm tự về 0 lúc {moc_luc})`, với `nguong = GioiHanTheoLoai.nguong(loai)`. Mỗi dòng mức đã chặn: `{KhoaIp.hienThi(khoaIp)} ({loai}, bị chặn tới {moc_luc})`. Nhiều hơn 20 thì thêm dòng `... và {n − 20} IP khác`.
  - Câu hướng dẫn. Mức sắp chặn: "Nếu đây là mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn." Mức đã chặn: "Nếu đây là mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn."
  - Bố cục: HTML dùng `<p>` cho câu mở đầu và hướng dẫn, `<ul><li>` cho danh sách. Bản chữ thường để mỗi IP một dòng bắt đầu bằng `• `. Thư không chứa tài khoản hay email bị dò, không chứa địa chỉ của Quản trị viên khác.
- **AC-9**: Link và chân thư: khi `app.public-url` khác rỗng, mỗi dòng IP có link riêng. Mức sắp chặn dùng `{public-url}/chan-ip?che-do=dang-dem&q={URLEncoder(khoaIp)}` (cùng `EmailCanhBaoIp.DUONG_DAN`). Mức đã chặn dùng `{public-url}/chan-ip?q={URLEncoder(khoaIp)}` (cùng `EmailCanhBaoIpDaChan.DUONG_DAN`). Trong HTML, IP là chữ của thẻ `<a>`; trong bản chữ thường, link đứng sau dòng IP. Dòng "... và n IP khác" có thêm link tới cả danh sách: `/chan-ip?che-do=dang-dem` hoặc `/chan-ip`. Chân thư dùng `ChanThuCanhBaoIp.chuThuong(muc)` và `html(muc)` bản một mức có sẵn, không đổi chữ. `app.public-url` rỗng thì bỏ mọi link và vẫn gửi thư.
- **AC-10**: Gửi: sự kiện `DotGopCanhBaoIpDaXep` được nghe trong method mới `khiGop` của `EmailCanhBaoIpListener`, `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`, theo đúng mẫu `khiXep`. Mỗi người nhận một `EmailGui` và một `try/catch`. Hàng đợi đầy (`TaskRejectedException`) hoặc `EmailSender` ném lỗi thì log ERROR `Gửi thư gộp cảnh báo IP thất bại: maDot={}, loi={tên lớp lỗi}` (không có địa chỉ, không có thông điệp SMTP), không gửi lại, dòng đợt giữ nguyên là đã đóng. Gửi xong mỗi thư thì log INFO `Đã gửi thư gộp cảnh báo IP: maDot={}`.
- **AC-11**: Cô lập lỗi: lỗi ở các bước mới trong `xepGui`, `xepGuiDaChan` (tìm đợt, mở đợt, ghi thành viên) làm rollback transaction `REQUIRES_NEW` đó, và `CanhBaoIpService.xet` bắt lỗi như 0035 AC-9, nên response của đăng nhập và quên mật khẩu không đổi. Lỗi trong `dongDot` (DB, đọc người nhận, phát sự kiện) bị job bắt, log ERROR `Đóng đợt gộp cảnh báo IP thất bại: loi={tên lớp}`. Transaction rollback nên đợt vẫn chưa đóng, và lần chạy sau (một phút sau) thử lại. Trong lúc đó đợt là đợt quá hạn theo AC-6.
- **AC-12**: Dọn: `CanhBaoIpCleanupJob` thêm một bước có `try/catch` riêng, xóa các dòng `dot_gop_canh_bao_ip` có `mo_luc` cũ hơn 1 ngày (cả đợt chưa đóng, phòng khi job đóng đợt bị tắt), log INFO `Dọn đợt gộp cảnh báo IP: daXoa={}`. Khóa ngoại `ON DELETE SET NULL` gỡ `ma_dot` khỏi thành viên còn sót. Bước dọn `canh_bao_ip_da_gui` có sẵn giữ nguyên và chạy trước bước này.
- **AC-13**: Bảo đảm sau thay đổi: mỗi mức có nhiều nhất 10 thư (thư riêng cộng thư gộp) cho mỗi người nhận trong 60 phút, cộng nhiều nhất 1 thư tóm tắt cho cả hệ thống, nên tổng trần mỗi giờ vẫn là 10 + 10 + 1 như 0037. Mỗi IP vẫn chỉ được báo một lần trong một đợt đếm (nhờ `danhDau`, ở mức sắp chặn). Khi trần còn chỗ, một IP vào đợt được báo trong khoảng 6 phút (5 phút của đợt cộng tối đa 1 phút chờ job). Khi bị dò liên tục, mỗi 5 phút chỉ tốn một chỗ, nên trần đủ cho khoảng 50 phút trước khi phần còn lại rơi về thư tóm tắt.
- **AC-14**: Hồi quy: với công tắc gộp `false` (mặc định của test), test có sẵn của 0030 tới 0040 xanh mà không đổi assert về hành vi. Chỉ sửa theo cách cơ học, và danh sách này là đầy đủ:
  - `CanhBaoIpGhiTest`: constructor `CanhBaoIpGhi` nhận thêm `DotGopCanhBaoIpRepository` và cờ gộp.
  - `CanhBaoIpServiceTest` (dòng 156) và `TomTatCanhBaoIpTest` (dòng 171): `new EmailCanhBaoIpListener(...)` nhận thêm `EmailGopCanhBaoIp`.
  - `CanhBaoIpIntegrationTest`, `TomTatCanhBaoIpIntegrationTest`: chỗ dựng `CanhBaoIpCleanupJob` nhận thêm `DotGopCanhBaoIpRepository`.
  - `SchemaMigrationTest`: số bảng 56 thành 57 (dòng 893), số sequence 45 thành 46 (dòng 929), cùng các kiểm tra khóa ngoại, index và comment có liệt kê bảng.
  - `KhoaTamTestSupport` (dòng 25): thêm `dot_gop_canh_bao_ip` vào lệnh `TRUNCATE` (đã có bảng tham chiếu trong cùng lệnh, không cần `CASCADE`). `QuenMatKhauThu` (dòng 68): thêm `DELETE FROM dot_gop_canh_bao_ip` sau câu xóa `canh_bao_ip_da_gui`. Thư riêng, thư tóm tắt, công tắc tóm tắt của 0040, luật đếm của 0030, 0031 không đổi. Không thêm endpoint, `docs/api/openapi.json` sinh lại không đổi, không có nhật ký kiểm toán mới, giao diện không đổi.

## Decision

**Chosen option**: Option 2: gộp theo đợt 5 phút cố định, thư riêng đầu tiên gửi ngay và mở đợt, đợt có IP thì nối tiếp ngay, trần 10 tính theo số thư.

Đợt được lưu trong bảng `dot_gop_canh_bao_ip`. Thành viên vẫn là dòng `canh_bao_ip_da_gui` (gắn thêm `ma_dot` và ảnh chụp số liệu lúc vào đợt), nên luật "đã báo" và câu đếm trần dùng chung một bảng. Mọi thao tác mở, vào, đóng đợt đi qua khóa advisory `KHOA_CANH_BAO_IP` của 0035, nên không có hai bước nào đan xen với hàng chờ của 0037.

Các điểm nhỏ mình đã chốt khi viết (bạn có thể đổi):
- **Đợt đếm vào trần theo lúc đóng** (bảng đợt), thư riêng theo `gui_luc`, để trần 10 đúng trong mọi cửa sổ 60 phút thật. Phương án sau: `count(DISTINCT COALESCE(ma_dot, ma))` trên một bảng, gọn hơn nhưng có thể lệch tới 11 thư vì thư gộp đi muộn hơn thành viên tới 6 phút.
- **Kiểm trần chỉ khi cần chỗ mới** (không có đợt đang mở, hoặc đợt chưa có thành viên). Phương án sau: kiểm trần ở mọi lượt; đơn giản hơn nhưng IP vào đợt đã giữ chỗ có thể bị đẩy sang hàng chờ vô lý.
- **Hằng `DO_DAI_DOT = Duration.ofMinutes(5)` đặt trong `GopCanhBaoIpGhi`** (`CanhBaoIpGhi` dùng lại), **`TOI_DA_IP = 20` trong `EmailGopCanhBaoIp`**. Phương án sau: một lớp hằng số riêng, chỉ đáng khi có thêm hằng dùng chung.
- **Thứ tự thành viên theo lúc vào đợt** (`gui_luc`, rồi `ma`), không theo số lần. Thư gộp kể lại diễn biến theo thời gian; thư tóm tắt của 0037 mới cần xếp theo mức nghiêm trọng.
- **Không làm tròn `now` của job về đầu phút**: 0037 cần làm tròn để mốc 60 phút không trượt, còn ở đây so `het_luc <= now` chỉ làm đợt đóng muộn nhiều nhất một lượt job.
- **Đọc thành viên đầy đủ rồi cắt 20 khi dựng thư**, không `LIMIT` trong SQL: cần `n` thật cho tiêu đề và dòng "và n IP khác", và một đợt 5 phút chỉ có cỡ vài trăm dòng ngay cả khi bị dò nặng.
- **Tên bảng `dot_gop_canh_bao_ip`, tiền tố mã `DGIP`**, theo mẫu `tom_tat_canh_bao_ip` và `TTIP`.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (`V39__gop_thu_canh_bao_ip.sql`; số `V` kế tiếp còn trống lúc build, hiện là `V39` sau `V38` của 0040):

| Bảng | Cột | Ràng buộc, index |
|---|---|---|
| `dot_gop_canh_bao_ip` (mới) | `ma VARCHAR(12) PK DEFAULT 'DGIP' \|\| lpad(nextval('seq_dot_gop_canh_bao_ip')::text, 8, '0')`, `muc VARCHAR(10) NOT NULL`, `mo_luc TIMESTAMPTZ NOT NULL`, `het_luc TIMESTAMPTZ NOT NULL`, `dong_luc TIMESTAMPTZ NULL`, `so_ip INTEGER NULL`, `so_nguoi_nhan INTEGER NULL` | `CHECK (ma ~ '^DGIP[0-9]{8}$')`, `CHECK (muc IN ('SAP_CHAN','DA_CHAN'))`, `CHECK (het_luc > mo_luc)`, `CHECK (so_ip >= 0)`, `CHECK (so_nguoi_nhan >= 0)`, `CHECK ((dong_luc IS NULL) = (so_ip IS NULL) AND (dong_luc IS NULL) = (so_nguoi_nhan IS NULL))`; unique index một phần `uq_dot_gop_canh_bao_ip_mo (muc) WHERE dong_luc IS NULL`; index `idx_dot_gop_canh_bao_ip_mo_luc (mo_luc)` cho bước dọn |
| `canh_bao_ip_da_gui` (thêm cột) | `ma_dot VARCHAR(12) NULL REFERENCES dot_gop_canh_bao_ip (ma) ON DELETE SET NULL`, `so_lan INTEGER NULL`, `moc_luc TIMESTAMPTZ NULL` | `CHECK (ma_dot IS NULL OR moc_luc IS NOT NULL)`, `CHECK (so_lan IS NULL OR so_lan >= 1)`; unique index một phần `uq_canh_bao_ip_da_gui_thanh_vien (ma_dot, loai, khoa_ip) WHERE ma_dot IS NOT NULL` (AC-5; cột đầu là `ma_dot` nên index này cũng phục vụ khóa ngoại theo quy ước spec 0002, không cần index riêng cho `ma_dot`) |

- Sequence theo dạng của V33: `AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE`.
- `COMMENT ON TABLE dot_gop_canh_bao_ip` nhắc spec 0041; cập nhật `COMMENT ON TABLE canh_bao_ip_da_gui` nhắc thêm "thành viên đợt gộp (spec 0041)".
- Ba cột thêm đều cho phép NULL, không backfill: dòng cũ là thư riêng.
- Quan hệ: một `dot_gop_canh_bao_ip` có nhiều `canh_bao_ip_da_gui` (1:N). `ma_dot IS NULL` là thư riêng.

**Câu mở đợt** (dùng ở AC-3, AC-5, AC-7 bước 6):

```sql
INSERT INTO dot_gop_canh_bao_ip (muc, mo_luc, het_luc)
VALUES (:muc, CAST(:now AS timestamptz), CAST(:het AS timestamptz))
ON CONFLICT (muc) WHERE dong_luc IS NULL DO NOTHING
```

Mỗi lần câu này đụng xung đột vẫn tốn một số của `seq_dot_gop_canh_bao_ip` (PostgreSQL tính giá trị mặc định trước khi xét `ON CONFLICT`). Việc này vô hại, vì sequence có 99.999.999 số và chỉ xảy ra khi đợt quá hạn.

**Câu đếm trần** (`demDaGuiTu`, AC-2):

```sql
SELECT
  (SELECT count(*) FROM canh_bao_ip_da_gui
   WHERE muc = :muc AND ma_dot IS NULL AND gui_luc > CAST(:tu AS timestamptz))
+ (SELECT count(*) FROM dot_gop_canh_bao_ip d
   WHERE d.muc = :muc
     AND (d.dong_luc IS NULL OR d.dong_luc > CAST(:tu AS timestamptz))
     AND EXISTS (SELECT 1 FROM canh_bao_ip_da_gui g WHERE g.ma_dot = d.ma))
```

**Câu ghi thành viên** (AC-4, AC-5; trả số dòng đã chèn):

```sql
INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc, ma_dot, so_lan, moc_luc)
VALUES (:muc, :loai, :khoa, CAST(:now AS timestamptz), :maDot, :soLan, CAST(:moc AS timestamptz))
ON CONFLICT (ma_dot, loai, khoa_ip) WHERE ma_dot IS NOT NULL DO NOTHING
```

`muc` của thành viên lấy từ đợt đang mở của đúng mức đó (đọc trong cùng transaction), nên luôn khớp `muc` của đợt.

**Câu tìm đợt đang mở**:

```sql
SELECT d.ma,
       (SELECT count(*) FROM canh_bao_ip_da_gui g WHERE g.ma_dot = d.ma) AS so_thanh_vien
FROM dot_gop_canh_bao_ip d
WHERE d.muc = :muc AND d.dong_luc IS NULL AND d.het_luc > CAST(:now AS timestamptz)
```

**Luồng trong `xepGui` khi công tắc gộp bật** (dưới khóa trần, `xepGuiDaChan` tương tự theo AC-5):

```
dot = timDotMo(SAP_CHAN, now)
canChoMoi = (dot rỗng) hoặc (dot.soThanhVien == 0)
nếu canChoMoi và demDaGuiTu(SAP_CHAN, now − 60') >= 10: WARN, ghiBiBo, dừng      (0037 AC-1)
dong = danhDau(...); rỗng thì dừng
nếu dot có: ghiThanhVien(dot.ma, ...), rutKhoi, INFO                              (AC-4)
ngược lại:  ghiDaGui, rutKhoi, phát CanhBaoIpDaXep (như cũ), moDot(SAP_CHAN, now)  (AC-3)
```

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `db/migration` | `V39__gop_thu_canh_bao_ip.sql` | Như bảng trên |
| `auth.repository` | `DotGopCanhBaoIpRepository` (JdbcClient, lớp mới) | `timDotMo(MucCanhBaoIp muc, Instant now)` trả `Optional<DotMo>`; `moDot(MucCanhBaoIp muc, Instant now, Instant het)`; `int ghiThanhVien(String maDot, MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, Integer soLan, Instant mocLuc, Instant now)` (trả số dòng chèn, 0 khi trùng); `dotDenHan(Instant now)` trả `List<DotDenHan>`; `thanhVien(String maDot)` trả `List<IpTrongDot>`; `dong(String maDot, Instant now, int soIp, int soNguoiNhan)`; `int xoaTruoc(Instant moc)`. Chỉ trả dữ liệu thô, không định dạng |
| `auth.repository` | Record `DotMo(String ma, int soThanhVien)`, `DotDenHan(String ma, MucCanhBaoIp muc, Instant moLuc, Instant hetLuc)`, `IpTrongDot(LoaiChanIp loai, String khoaIp, Integer soLan, Instant mocLuc)` | Mỗi record một file trong `auth.repository`, theo mẫu `DongCho` của 0037 |
| `auth.repository` | `CanhBaoIpRepository` | Đổi SQL của `demDaGuiTu` theo câu đếm trần ở trên (AC-2) |
| `auth.service` | `CanhBaoIpGhi` | Constructor nhận thêm `DotGopCanhBaoIpRepository` và cờ gộp; luồng ở trên. Dự kiến khoảng 150 dòng; vượt 200 thì tách phần vào đợt sang một `@Component` riêng |
| `auth.service` | `GopCanhBaoIpGhi` | Inject `CanhBaoIpRepository` (chỉ để `khoaTran()`), `DotGopCanhBaoIpRepository`, `VaiTroQuery`, `ApplicationEventPublisher`, cờ gộp. `@Transactional dongDot(Instant now)` theo AC-7. Giữ hằng `DO_DAI_DOT` |
| `auth.service` | `GopCanhBaoIpJob` | `@Scheduled` theo AC-7; `try/catch (RuntimeException)` và log ERROR theo AC-11 |
| `auth.service` | `DotGopCanhBaoIpDaXep` (record) | `String maDot, MucCanhBaoIp muc, Instant moLuc, Instant hetLuc, List<IpTrongDot> ip, List<String> nguoiNhan` |
| `auth.service` | `EmailGopCanhBaoIp` | Constructor `(AppProperties properties, ChanThuCanhBaoIp chanThu)` như `EmailCanhBaoIp`, đọc `properties.publicUrl()`, `properties.timezone()`. `public EmailGui dung(DotGopCanhBaoIpDaXep suKien, String nguoiNhan)` theo AC-8, AC-9: một mẫu thư dùng chung, rẽ nhánh theo `suKien.muc()` cho tiêu đề, câu mở đầu, dạng dòng IP, câu hướng dẫn, đường dẫn và chân thư (`chanThu.chuThuong(suKien.muc())`, `chanThu.html(suKien.muc())`). Mọi định dạng (`KhoaIp.hienThi`, `GioiHanTheoLoai.nguong`, giờ) làm ở đây, vì các hàm này chỉ thấy được trong `auth.service`. Giữ hằng `TOI_DA_IP = 20` |
| `auth.service` | `EmailCanhBaoIpListener` | Constructor nhận thêm `EmailGopCanhBaoIp`; thêm `khiGop(DotGopCanhBaoIpDaXep)` theo mẫu `khiXep` (AC-10) |
| `auth.service` | `CanhBaoIpCleanupJob` | Thêm bước dọn đợt (AC-12) |
| `resources` | `application.yml` | `app.security.ip-alert-batch-enabled: true` và `app.security.ip-alert-batch-cron: "0 * * * * *"` kèm chú thích; đọc qua `@Value` và placeholder, không thêm field vào `AppProperties.Security` |
| `test/resources` | `application-test.yml` | `ip-alert-batch-enabled: false`, `ip-alert-batch-cron: "-"`. Mọi integration test bật cờ nằm trong **một** lớp `GopCanhBaoIpIntegrationTest` có `@TestPropertySource(properties = "app.security.ip-alert-batch-enabled=true")` (nếu cần tách file thì dùng chung một lớp nền mang annotation này), để chỉ thêm một Spring context, vì mỗi context giữ một pool Hikari riêng (chú thích trong `application-test.yml`). Test gọi `dongDot(now)` trực tiếp với `MutableClock` |
| `test` | `KhoaTamTestSupport`, `QuenMatKhauThu` | Dọn thêm `dot_gop_canh_bao_ip` (AC-14), để đợt đang mở không rò sang test sau |

**State transitions** (một dòng `dot_gop_canh_bao_ip`):

```
(không có) ──thư riêng gửi khi không có đợt chưa đóng──▶ Mở, trống
(không có) ──job đóng đợt có IP của cùng mức (nối tiếp)──▶ Mở, trống
Mở, trống ──IP đầu tiên vào (kiểm trần, chiếm chỗ)──▶ Mở, có IP
Mở, có IP ──IP tiếp theo vào (không kiểm trần)──▶ Mở, có IP
Mở ──now >= het_luc, job chưa chạy──▶ Quá hạn (IP mới đi thư riêng, không mở đợt mới)
Quá hạn, trống ──job──▶ Đã đóng (so_ip = 0), không nối
Quá hạn, có IP ──job──▶ Đã đóng (so_ip = n), thư gộp, mở đợt nối tiếp nếu cờ bật
Quá hạn ──job lỗi──▶ Quá hạn (thử lại phút sau)
Bất kỳ ──mo_luc cũ hơn 1 ngày──▶ (dòng bị dọn)
```

**API surface**: không có endpoint mới.

| Điểm vào | Method | Thay đổi | Auth | Key errors |
|---|---|---|---|---|
| `/api/v1/auth/login` | POST | Khi IP chạm mức, có thể vào đợt thay vì có thư riêng (AC-3 tới AC-6); response không đổi | `@CongKhai` (như cũ) | không thêm (AC-11) |
| `/api/v1/auth/password-reset/request` | POST | Như trên | `@CongKhai` (như cũ) | không thêm (AC-11) |
| Job `GopCanhBaoIpJob` | cron | Mới (AC-7) | không áp dụng | lỗi chỉ log |
| Thư gộp | SMTP | Mới (AC-8, AC-9) | tới người bật công tắc của mức (0036) | lỗi chỉ log (AC-10) |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Xếp cảnh báo | bật gộp hay không | `@Value("${app.security.ip-alert-batch-enabled:false}")`, `application.yml` đặt `true` |
| Xếp cảnh báo | đợt đang mở và số thành viên | `DotGopCanhBaoIpRepository.timDotMo(muc, now)` |
| Xếp cảnh báo | số chỗ đã dùng | `demDaGuiTu(muc, now − CUA_SO_TRAN)`: thư riêng theo `gui_luc`, đợt có thành viên theo `dong_luc` (chưa đóng thì luôn tính) (AC-2) |
| Vào đợt | trùng thành viên hay không | số dòng trả về của `ghiThanhVien` (unique index một phần) |
| Thư | `public-url`, múi giờ | `AppProperties.publicUrl()`, `AppProperties.timezone()` qua constructor của `EmailGopCanhBaoIp` |
| Mở đợt | `mo_luc`, `het_luc` | `now` của lượt (hoặc của job khi nối tiếp); `now + DO_DAI_DOT` |
| Vào đợt | `so_lan` | `DongDanhDau.soLan()` (mức sắp chặn); `NULL` ở mức đã chặn |
| Vào đợt | `moc_luc` | `dong.lanCuoi() + GioiHanTheoLoai.thoiGian(loai)` (mức sắp chặn); tham số `chanDen` của `xepGuiDaChan` (mức đã chặn) |
| Vào đợt | `gui_luc` | `now` của lượt |
| Job | `now` | `Clock` của job |
| Job | đợt cần đóng | `dotDenHan(now)`: `dong_luc IS NULL AND het_luc <= now` |
| Job | người nhận | `VaiTroQuery.emailQuanTriVienNhan(muc)` trong transaction đóng |
| Lịch sử | `so_ip`, `so_nguoi_nhan` | số thành viên; số người nhận đọc được |
| Thư | `n` | số thành viên của đợt |
| Thư | khoảng thời gian | `mo_luc`, `het_luc` của đợt, theo `app.timezone`, dạng `HH:mm dd/MM/yyyy` |
| Thư | dòng IP | `KhoaIp.hienThi(khoaIp)`, nhãn loại cố định, `so_lan`, `GioiHanTheoLoai.nguong(loai)`, `moc_luc` |
| Thư | link IP | `app.public-url` + `EmailCanhBaoIp.DUONG_DAN` hoặc `EmailCanhBaoIpDaChan.DUONG_DAN` + `URLEncoder.encode(khoaIp, UTF_8)` |
| Thư | link cả danh sách | `app.public-url` + `/chan-ip?che-do=dang-dem` hoặc `/chan-ip` |
| Thư | chân thư | `ChanThuCanhBaoIp` bản một mức của đợt |
| Dọn | mốc | `Clock` của `CanhBaoIpCleanupJob` trừ 1 ngày (hằng `GIU_LAI` có sẵn) |

**Key invariants**:
- Mỗi mức có nhiều nhất một đợt chưa đóng (unique index một phần).
- Một đợt chiếm đúng một chỗ trong trần, từ thành viên đầu tiên cho tới 60 phút sau lúc đóng; đợt trống không chiếm chỗ.
- Trong mọi cửa sổ 60 phút thật, số thư riêng cộng số thư gộp của một mức không vượt 10 (kiểm và ghi dưới cùng khóa advisory, đợt đếm theo lúc đóng).
- Trong một đợt, mỗi bộ (loại, khóa IP) có nhiều nhất một thành viên (unique index một phần).
- Mỗi thành viên thuộc đúng một đợt; đợt đã đóng không nhận thêm thành viên (`timDotMo` chỉ trả đợt `dong_luc IS NULL AND het_luc > now`, và job đóng dưới cùng khóa).
- Một IP được báo (bằng thư riêng hoặc thư gộp) thì không còn dòng chờ `SAP_CHAN` của 0037.
- Cơ chế gộp không bao giờ đổi bộ đếm, dấu đợt đếm, hay response của luồng chính.

**Security model**:
- Không có quyền mới. Người nhận thư gộp là Quản trị viên đang bật công tắc của mức theo 0036, giống người nhận thư riêng, khớp quyền xem `/chan-ip`.
- Thư không chứa tài khoản hay email bị dò, không chứa địa chỉ người nhận khác. Link chỉ dựng từ `app.public-url`, khóa IP được URL encode và HTML escape.
- Kẻ dò không đẩy được số thư vượt trần: mỗi mức vẫn tối đa 10 thư mỗi 60 phút. Độ dài một thư có giới hạn (20 dòng IP). Số dòng thành viên không vượt số lượt chạm mức, vốn đã bị chặn bởi `danhDau` (một lần mỗi đợt đếm) và luật chặn của 0030, 0031.
- Thư có thể liệt kê tới 20 khóa IP. Mức dữ liệu cá nhân này như log hiện có của 0030, 0031.

**Configuration required**:
- `app.security.ip-alert-batch-enabled` (`application.yml` đặt `true`, mặc định trong code là `false`; `false` thì quay về cách gửi của 0035 tới 0037): công tắc gộp.
- `app.security.ip-alert-batch-cron` (mặc định `"0 * * * * *"`, đặt `"-"` để tắt): lịch chạy job đóng đợt. Không có biến môi trường bắt buộc mới.

**Critical test scenarios** (integration với PostgreSQL thật, `EmailSender` giả ghi vào bộ nhớ hoặc GreenMail như test có sẵn, `MutableClock`, cờ gộp bật bằng `@TestPropertySource`, cron tắt và test gọi `dongDot(now)` trực tiếp):
- Happy path: IP A chạm mức sắp chặn thì có thư riêng và một đợt mở; 2 phút sau IP B và C chạm mức thì không có thư riêng, có hai thành viên với `so_lan` và `moc_luc` đúng; tua tới `het_luc`, `dongDot` thì mỗi Admin bật "sắp bị chặn" nhận một thư có tiêu đề `thêm 2 IP sắp bị chặn`, hai dòng IP có link đúng, khoảng thời gian đúng múi giờ. Verifies **AC-3**, **AC-4**, **AC-7**, **AC-8**, **AC-9**
- Trần theo thư: chèn 9 dòng thư riêng trong 60 phút; IP A gửi thư riêng thứ 10 và mở đợt; IP B chạm mức thì trần đầy nên B vào hàng chờ 0037, không vào đợt. Trường hợp khác: 8 thư riêng, A là thư thứ 9, B vào đợt (chỗ thứ 10), C, D vẫn vào đợt dù trần đã đủ 10. Verifies **AC-2**, **AC-4**
- Đợt nối tiếp: đóng đợt có IP thì có đợt mới mở ngay; IP kế tiếp vào thẳng đợt mới, không có thư riêng; đợt trống khi đóng thì không nối, và IP kế tiếp sau đó có thư riêng. Verifies **AC-7**
- Đợt quá hạn: đợt qua `het_luc` mà chưa gọi `dongDot`; IP mới có thư riêng, không mở thêm đợt, không lỗi; sau `dongDot` thì đợt quá hạn đóng và IP tiếp theo mở đợt bình thường. Verifies **AC-6**
- Đã bị chặn: một Admin bật "đã bị chặn", hai IP bị chặn cách nhau 1 phút thì có một thư riêng và một thành viên `so_lan = NULL`, `moc_luc = chanDen`; thư gộp có dòng `bị chặn tới`. IP thứ hai được gỡ chặn sớm rồi bị chặn lại trong cùng đợt thì vẫn chỉ một thành viên, `n = 1`. Không ai bật thì không có đợt nào. Verifies **AC-5**
- Trần đầy rồi có chỗ: 10 chỗ đã dùng thì IP vào hàng chờ 0037 dù có đợt nối tiếp trống; tua đồng hồ để thư riêng cũ nhất ra khỏi 60 phút thì IP kế tiếp vào đợt nối tiếp và chiếm chỗ vừa trống. Một đợt đã đóng vẫn tính vào trần tới đúng 60 phút sau `dong_luc`, dù thành viên của nó vào sớm hơn. Verifies **AC-2**, **AC-13**
- Không ai bật "sắp bị chặn": IP vẫn vào đợt và đợt vẫn chiếm chỗ; lúc đóng có WARN, `so_nguoi_nhan = 0`. Verifies **AC-4**, **AC-7**
- Rút khỏi hàng chờ: IP X có dòng chờ `SAP_CHAN` từ lần bị bỏ trước; X vào đợt thì dòng chờ biến mất. Verifies **AC-4**
- Một lần mỗi đợt đếm: cùng IP sai thêm trong đợt sau khi đã vào thì không có thành viên thứ hai. Verifies **AC-4**, **AC-13**
- Công tắc mức lúc đóng: A tắt "sắp bị chặn" giữa đợt thì A không nhận thư gộp; mọi người tắt thì đợt vẫn đóng với `so_nguoi_nhan = 0` và có WARN. Công tắc tóm tắt của 0040 tắt không làm mất thư gộp. Verifies **AC-7**
- Hơn 20 IP: 23 thành viên thì thư có 20 dòng đúng thứ tự vào đợt, dòng `... và 3 IP khác` có link tới cả danh sách, tiêu đề `thêm 23 IP`. Verifies **AC-8**, **AC-9**
- `app.public-url` rỗng: thư vẫn gửi, không có link. HTML escape đúng với khóa IPv6 `/64`. Verifies **AC-8**, **AC-9**
- Đồng thời: nhiều request chạm mức song song với `dongDot`; mọi thành viên hoặc thuộc đợt vừa đóng (và có trong thư) hoặc thuộc đợt nối tiếp; không thành viên nào ở trong đợt đã đóng mà không có trong thư. Verifies **AC-7**, invariants
- Gửi hỏng: `EmailSender` ném lỗi với người nhận đầu thì người thứ hai vẫn nhận, log ERROR không có địa chỉ; executor từ chối thì log ERROR. Verifies **AC-10**
- Cô lập lỗi: `DotGopCanhBaoIpRepository` giả ném lỗi ở `ghiThanhVien` thì response đăng nhập và nhật ký kiểm toán giống hệt; `dongDot` ném lỗi thì job log ERROR, đợt vẫn chưa đóng và lần sau đóng được. Verifies **AC-11**
- Công tắc gộp tắt: cùng kịch bản happy path với cờ `false` thì có ba thư riêng, không có dòng đợt; đợt mở từ trước khi tắt vẫn được job đóng và gửi, nhưng không nối. Verifies **AC-1**
- Dọn: đợt có `mo_luc` cũ hơn 1 ngày bị xóa (kể cả chưa đóng); đợt mới giữ nguyên. Verifies **AC-12**
- `EmailGopCanhBaoIp` (unit test): tiêu đề, câu mở đầu, dòng hai mức, cắt 20, link, escape. Verifies **AC-8**, **AC-9**
- Hồi quy: toàn bộ test 0030 tới 0040 xanh với cờ mặc định `false`; `openapi.json` sinh lại không đổi. Verifies **AC-14**

## Build plan

Tracer Bullet: một đường mỏng từ IP thứ hai chạm mức tới thư gộp trong Mailpit trước (mức sắp chặn), rồi làm dày bằng trần theo thư, đợt nối tiếp, đợt quá hạn và mức đã chặn, cuối cùng hoàn thiện nội dung, lỗi và dọn.

1. Đường mỏng: `V39` đầy đủ; `DotGopCanhBaoIpRepository` (`timDotMo`, `moDot`, `ghiThanhVien`, `dotDenHan`, `thanhVien`, `dong`); cờ gộp và hai thuộc tính trong `application.yml`, `application-test.yml`; `xepGui` mở đợt sau thư riêng và cho IP sau vào đợt (chưa kiểm trần theo thư); `GopCanhBaoIpGhi.dongDot` không nối đợt; `GopCanhBaoIpJob`; sự kiện, `khiGop`, `EmailGopCanhBaoIp` với tiêu đề, danh sách và link. Integration test happy path; thử tay bằng Mailpit (bật cờ ở profile dev, đăng nhập sai từ hai IP). Satisfies **AC-1**, **AC-3**, **AC-4**, **AC-7**, **AC-10**
2. Làm dày luật: `demDaGuiTu` đếm theo thư (thư riêng theo `gui_luc`, đợt theo `dong_luc`); unique index thành viên và `ON CONFLICT DO NOTHING`; kiểm trần chỉ khi cần chỗ mới, trần đầy thì vào hàng chờ 0037; `rutKhoi` khi vào đợt; đợt nối tiếp; đợt quá hạn đi thư riêng; mức đã chặn trong `xepGuiDaChan`; WARN khi không có người nhận; test trần, nối tiếp, quá hạn, đồng thời, một lần mỗi đợt đếm, công tắc mức và công tắc tóm tắt. Satisfies **AC-2**, **AC-4**, **AC-5**, **AC-6**, **AC-7**, **AC-13**
3. Hoàn thiện: nội dung đầy đủ (câu mở đầu, hai dạng dòng, cắt 20 và "và n IP khác", câu hướng dẫn, link cả danh sách, chân thư, escape, `app.public-url` rỗng) cùng unit test `EmailGopCanhBaoIp`; log INFO, WARN, ERROR; cô lập lỗi; bước dọn trong `CanhBaoIpCleanupJob`; chạy lại test 0030 tới 0040 với cờ `false`, sửa cơ học đúng danh sách ở AC-14 (constructor, số bảng và sequence, dọn bảng đợt trong test); kiểm `openapi.json` không đổi; cập nhật `README` (mục giới hạn IP) về thư gộp, cờ gộp và cron mới. Satisfies **AC-8**, **AC-9**, **AC-10**, **AC-11**, **AC-12**, **AC-14**

## Migration plan

**Strategy**: feature flagged (bật tắt bằng cờ), migration chỉ thêm.
**Phases**:
1. Một lần deploy: `V39` thêm bảng và ba cột cho phép NULL (không khóa lâu, không backfill), code mới chạy với cờ `true` theo `application.yml`.
**Rollback**: đặt `app.security.ip-alert-batch-enabled: false` rồi khởi động lại. Đợt đang mở vẫn được job đóng và gửi, sau đó hệ thống chạy đúng như 0035 tới 0037. Khi không có đợt nào có thành viên, câu đếm trần mới cho kết quả giống câu cũ, nên không cần quay lại migration.
**Risks**: job đóng đợt bị tắt mà cờ vẫn bật thì mỗi mức chỉ có một đợt, đợt đó quá hạn và mọi IP sau đi thư riêng (AC-6), nên chỉ mất thư gộp của đợt đó, không mất cảnh báo nào khác.

## Consequences

**Positive**:
- Khi bị dò rải, Quản trị viên biết về IP mới trong khoảng 6 phút thay vì tới 75 phút, cho tới khoảng 50 phút dò liên tục.
- Sự cố đơn lẻ vẫn có thư riêng ngay lập tức, không chậm thêm giây nào.
- Tổng số thư mỗi giờ không tăng (10 + 10 + 1 như 0037), và hộp thư nhận ít thư hơn khi bị dò vì nhiều IP chung một thư.
- Dùng lại khóa trần, công tắc mức, `danhDau`, hàng chờ, listener, `KhoaIp.hienThi`, chân thư và `emailExecutor`. Có nút tắt khẩn không cần build lại.

**Negative / tradeoffs**:
- IP vào đợt chậm tới khoảng 6 phút. Với đăng nhập (cửa sổ 15 phút), IP "sắp bị chặn" vẫn kịp xử lý nhưng biên ngắn hơn thư riêng.
- Trong 5 phút sau một đợt có IP, kể cả một IP thật sự đơn lẻ cũng vào đợt nối tiếp và chờ tới khoảng 6 phút. Đây là cái giá để mỗi chu kỳ dò chỉ tốn một chỗ.
- Đợt có thành viên mà lúc đóng không ai bật công tắc vẫn chiếm một chỗ trong trần mà không gửi gì (có WARN).
- Câu đếm trần đọc thêm bảng đợt và một `EXISTS`; bảng đợt chỉ có vài trăm dòng mỗi ngày, nên chi phí không đáng kể.
- Thêm một job chạy mỗi phút. Khi không có đợt (gần như mọi lúc), job chỉ lấy khóa advisory và chạy một câu đọc. Job giữ khóa `KHOA_CANH_BAO_IP` trong lúc đóng đợt, nên request chạm mức trong khoảnh khắc đó phải chờ.
- Request chạm mức chậm thêm một câu đọc đợt dưới khóa advisory toàn cục.
- Không gửi lại: SMTP hỏng đúng lúc đóng đợt thì mất thư gộp của đợt đó, và đợt vẫn tính một chỗ trong trần.
- Hai đường gửi (thư riêng và thư gộp) và một cờ, nên có thêm trường hợp phải test. Test mặc định chạy với cờ `false`, tức là đường prod (cờ `true`) chỉ được phủ bởi test mới của spec này.
- Đợt quá hạn (job hỏng) làm mất tác dụng gộp của mức đó cho tới khi job chạy lại.

**Neutral**:
- Một bảng mới, ba cột mới, một sequence, hai thuộc tính. `CanhBaoIpGhi` và `CanhBaoIpCleanupJob` có thêm phụ thuộc.
- Thư tóm tắt của 0037 vẫn còn nguyên, chỉ xuất hiện hiếm hơn.
- Bảng `dot_gop_canh_bao_ip` cũng là lịch sử để xem lại tần suất bị dò sau này.

## Follow-up

- [ ] Sau `/develop`: `/sync` cập nhật `AGENTS.md` phù hợp (dòng về thư gộp, cờ gộp và cron mới), đánh dấu Follow-up "nâng trần hay gộp thư" của 0037 là đã làm bởi 0041.
- [ ] Nếu đợt dò liên tục quá 50 phút xảy ra thường xuyên (xem `dot_gop_canh_bao_ip` và `tom_tat_canh_bao_ip`), cân nhắc qua `/architect` việc đợt dài hơn khi đang nối tiếp (ví dụ 10 phút từ đợt thứ ba), thay vì nâng trần.
