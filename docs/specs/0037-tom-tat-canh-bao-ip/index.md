# 0037. Email tóm tắt khi cảnh báo IP vượt trần: hàng chờ theo IP, job gom mỗi 15 phút, tối đa một thư mỗi giờ

**Date**: 2026-12-13
**Status**: In Progress

## Summary

Khi trần cảnh báo IP của spec 0035 (thư "sắp bị chặn") hoặc của spec 0036 (thư "đã bị chặn") đã đầy, cảnh báo bị bỏ không còn chỉ nằm trong log WARN nữa. Nó được ghi vào một hàng chờ trong database, mỗi IP một dòng có đếm số lần. Cứ 15 phút một job gom hàng chờ thành một thư tóm tắt "đang bị dò từ nhiều IP", gửi cho từng Quản trị viên theo công tắc của họ ở spec 0036, và cả hệ thống có nhiều nhất một thư tóm tắt mỗi 60 phút. Tính năng cần migration `V35` với hai bảng mới và một thuộc tính cron mới. Không có endpoint mới, giao diện giữ nguyên, và mọi trần cùng luật chống gửi lặp cũ đều giữ nguyên.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn biết khi hệ thống đang bị dò từ nhiều IP cùng lúc, để không lầm tưởng hộp thư im lặng nghĩa là không có chuyện gì.
- Là Quản trị viên, tôi muốn thư tóm tắt có số liệu và vài IP tiêu biểu kèm link, để biết nên mở tab nào trên `/chan-ip`.
- Là Quản trị viên, tôi muốn chính thư tóm tắt cũng có trần, để đợt dò kéo dài cả ngày không biến hộp thư thành spam.

**Thuật ngữ dùng trong spec**:
- **Mức** (`MucCanhBaoIp`): `SAP_CHAN`, `DA_CHAN` theo spec 0036. **Loại** (`LoaiChanIp`): `DANG_NHAP`, `QUEN_MAT_KHAU`. **Khóa IP**, **đợt đếm**: theo spec 0035.
- **Bị bỏ**: một lần `CanhBaoIpGhi` dừng ở bước trần đầy (đúng chỗ đang log WARN `Bỏ cảnh báo IP ... vì vượt trần`).
- **Dòng chờ**: dòng `canh_bao_ip_bi_bo` có `ma_tom_tat IS NULL`. Mỗi bộ (mức, loại, khóa IP) có nhiều nhất một dòng chờ.
- **Phần**: phần nội dung của một mức trong thư tóm tắt (phần "sắp bị chặn" và phần "đã bị chặn").
- **Số IP** của một phần: số dòng (loại, khóa IP) của mức đó trong thư tóm tắt. Một IP bị bỏ ở cả hai loại được tính hai lần, mỗi loại một lần.

**Acceptance criteria**:

- **AC-1**: Ghi khi bỏ thư "sắp bị chặn": trong `CanhBaoIpGhi.xepGui`, khi số cảnh báo `SAP_CHAN` trong 60 phút đã từ 10 trở lên, ngay sau log WARN có sẵn, hệ thống upsert một dòng chờ `(SAP_CHAN, loai, khoaIp)`. Chưa có dòng chờ thì chèn mới với `so_lan_bo = 1`, `bo_dau_luc = bo_cuoi_luc = now`. Đã có thì `so_lan_bo + 1` và `bo_cuoi_luc = now`. Việc ghi nằm trong cùng transaction `REQUIRES_NEW`, dưới khóa trần `KHOA_CANH_BAO_IP`. Cùng một IP bị bỏ ở lượt 15 tới 19 thì chỉ có một dòng chờ với `so_lan_bo = 5`.
- **AC-2**: Ghi khi bỏ thư "đã bị chặn": trong `CanhBaoIpGhi.xepGuiDaChan`, khi trần `DA_CHAN` đầy, ngay sau log WARN có sẵn, upsert dòng chờ `(DA_CHAN, loai, khoaIp)` theo cùng luật ở AC-1. Nhánh "không ai nhận" có sẵn (trả về trước khi lấy khóa trần) giữ nguyên, nên dòng chờ `DA_CHAN` chỉ có khi lúc bị bỏ có ít nhất một Quản trị viên bật công tắc "đã bị chặn".
- **AC-3**: Rút khỏi hàng chờ: trong `xepGui`, khi câu đánh dấu đợt trả về một dòng (IP được cảnh báo riêng như 0035), trong cùng transaction hệ thống xóa dòng chờ `(SAP_CHAN, loai, khoaIp)` nếu có. Dòng đã gán vào một thư tóm tắt (`ma_tom_tat` khác NULL) không bị đụng tới. Dòng chờ còn lại từ một đợt cũ chưa được báo của cùng IP cũng bị xóa; điều này được chấp nhận, vì IP đó vừa được báo riêng. Mức `DA_CHAN` không có bước rút, vì thư "đã bị chặn" bị bỏ thì không được xét lại.
- **AC-4**: Lịch chạy: bean `TomTatCanhBaoIpJob` chạy theo `@Scheduled(cron = "${app.security.ip-alert-summary-cron}", zone = "${app.timezone}")`. Mặc định trong `application.yml` là `"0 */15 * * * *"`. Mỗi lần chạy lấy `now` từ `Clock` và **cắt về đầu phút** (`truncatedTo(MINUTES)`), để độ lệch vài mili giây của cron không làm trượt mốc 60 phút, rồi gọi `TomTatCanhBaoIpGhi.tomTat(now)`. Trong transaction đó, hệ thống làm theo thứ tự:
  1. Lấy khóa `KHOA_CANH_BAO_IP` qua `CanhBaoIpRepository.khoaTran()` (inject repository này, không chép hằng số khóa).
  2. Có dòng `tom_tat_canh_bao_ip` với `gui_luc > now − 60 phút` thì dừng (log DEBUG). Dòng chờ giữ nguyên cho lần chạy sau. Vì `gui_luc` cũng tròn phút, thư lúc 10:00 cho phép thư kế tiếp đúng lúc 11:00.
  3. Không có dòng chờ nào (`EXISTS`) thì dừng, không tạo dòng `tom_tat_canh_bao_ip`.
  4. Còn lại thì làm theo AC-5 tới AC-6.
  Khoảng 60 phút là hằng `KHOANG_CACH_TOM_TAT` trong `TomTatCanhBaoIpGhi`, không phải thuộc tính.
- **AC-5**: Gom: chèn một dòng `tom_tat_canh_bao_ip` (`gui_luc = now`, ba số tạm bằng 0) và lấy `ma`. Sau đó gán và đọc trong **một câu**: `UPDATE canh_bao_ip_bi_bo SET ma_tom_tat = :ma WHERE ma_tom_tat IS NULL RETURNING ...`. Số liệu từng mức (AC-7) tính từ chính các dòng mà câu này trả về, nên số liệu trong thư khớp đúng các dòng đã gán. Cách này cũng không phải truyền danh sách `ma` làm tham số (không chạm giới hạn 65535 tham số của PostgreSQL khi bị dò từ rất nhiều IP). Cuối cùng cập nhật `so_ip_sap_chan`, `so_ip_da_chan`, `so_nguoi_nhan` của dòng `tom_tat_canh_bao_ip`. Khóa trần bảo đảm không có dòng chờ nào được thêm hay rút trong lúc gom.
- **AC-6**: Người nhận theo công tắc của spec 0036: một truy vấn mới `VaiTroQuery.nguoiNhanTomTat()` chạy trong transaction gom, trả `(email, nhanSapChan, nhanDaChan)` của các Quản trị viên đang hoạt động, có email khác rỗng (cùng `DIEU_KIEN_NHAN_EMAIL`), và bật ít nhất một công tắc, xếp theo `ma_nguoi_dung`. Mỗi địa chỉ nhận một thư riêng. Thư chỉ có những phần mà người đó bật công tắc **và** phần đó có ít nhất một IP. Người không còn phần nào thì không nhận thư. `so_nguoi_nhan` là số thư đã xếp gửi (số `ThuTomTat`), không đổi khi việc gửi ở AC-9 hỏng. Một mức có IP mà không có người nhận thì vẫn gán các dòng chờ của mức đó vào thư tóm tắt (để hàng chờ không phình mãi) và log WARN `Tóm tắt cảnh báo IP không có người nhận: muc={}, soIp={}`. Không ai nhận phần nào thì vẫn giữ dòng `tom_tat_canh_bao_ip` với `so_nguoi_nhan = 0` (tính vào mốc 60 phút) và không phát sự kiện.
- **AC-7**: Nội dung mỗi phần (bản chữ thường và HTML, mọi giá trị chèn vào HTML đều được escape, bố cục theo `EmailCanhBaoIp`):
  - Tiêu đề phần: "IP sắp bị chặn chưa được báo" hoặc "IP đã bị chặn chưa được báo".
  - Số IP theo loại: `"Đăng nhập sai: {a} IP"`, `"Quên mật khẩu: {b} IP"` (bỏ dòng có số 0).
  - `"Tổng số lần cảnh báo bị bỏ: {tổng so_lan_bo}"`.
  - `"Từ {HH:mm dd/MM/yyyy} tới {HH:mm dd/MM/yyyy}"`, lấy `min(bo_dau_luc)` và `max(bo_cuoi_luc)` của phần, theo `app.timezone`. Hai mốc ra cùng một phút thì ghi `"Lúc {HH:mm dd/MM/yyyy}"`.
  - Tối đa 5 IP tiêu biểu, xếp theo `so_lan_bo` giảm dần, rồi `bo_cuoi_luc` giảm dần, rồi `khoa_ip` tăng dần, rồi `loai` tăng dần. Mỗi dòng là `"{KhoaIp.hienThi(khoaIp)} ({Đăng nhập sai | Quên mật khẩu}, bị bỏ {so_lan_bo} lần)"`. Còn nhiều hơn 5 thì thêm dòng `"... và {soIpKhac} IP khác"`, với `soIpKhac` là số IP của phần trừ 5.
  - Bố cục: trong HTML, tiêu đề phần là `<h3>`, các dòng số liệu là `<p>`, danh sách IP là `<ul><li>`, câu hướng dẫn và link nằm cuối phần. Trong bản chữ thường, tiêu đề phần đứng riêng một dòng, mỗi IP là một dòng bắt đầu bằng `• `, và các phần cách nhau một dòng trống.
  - Một câu hướng dẫn. Phần sắp bị chặn: "Các IP này đã chạm 3/4 ngưỡng nhưng không có thư riêng vì trần cảnh báo đã đầy. Nếu có mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn." Phần đã bị chặn: "Các IP này đã bị chặn nhưng không có thư riêng vì trần cảnh báo đã đầy. Nếu có mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn."
  - Tiêu đề thư: `Cảnh báo: đang bị dò từ nhiều IP ({n} IP chưa được báo)`, trong đó `n` là tổng số IP của các phần có trong thư của người đó.
  - Thư có phần "sắp bị chặn" trước, phần "đã bị chặn" sau. Không chứa tài khoản hay email bị dò, không chứa địa chỉ của Quản trị viên khác.
- **AC-8**: Link và chân thư: phần sắp bị chặn có link `app.public-url + "/chan-ip?che-do=dang-dem"`, phần đã bị chặn có link `app.public-url + "/chan-ip"`. Chân thư dùng `ChanThuCanhBaoIp` với tập mức của các phần trong thư: "Bạn nhận thư này vì đang bật cảnh báo IP sắp bị chặn." hoặc "... đã bị chặn." hoặc "... sắp bị chặn và cảnh báo IP đã bị chặn.", kèm link `/ho-so#ho-so-canh-bao-ip`. `app.public-url` rỗng thì bỏ mọi link và vẫn gửi thư.
- **AC-9**: Gửi: sự kiện `TomTatCanhBaoIpDaXep` được nghe trong `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`. Mỗi người nhận một `EmailGui` và một `try/catch`. Hàng đợi đầy (`TaskRejectedException`) hoặc `EmailSender` ném lỗi thì log ERROR `Gửi tóm tắt cảnh báo IP thất bại: maTomTat={}, loi={tên lớp lỗi}` (không có địa chỉ, không có thông điệp SMTP), không gửi lại, và dòng `tom_tat_canh_bao_ip` cùng các dòng đã gán giữ nguyên. Gửi xong mỗi thư thì log INFO `Đã gửi tóm tắt cảnh báo IP: maTomTat={}`.
- **AC-10**: Cô lập lỗi: lỗi của bước upsert hay rút ở AC-1 tới AC-3 làm rollback transaction `xepGui` hoặc `xepGuiDaChan`, và `CanhBaoIpService.xet` bắt lỗi như 0035 AC-9, 0036 AC-11, nên response của đăng nhập và quên mật khẩu không đổi. Đây là đánh đổi đã biết: nếu `rutKhoi` hỏng, thư riêng của IP đó (lẽ ra gửi được) cũng bị rollback, và đợt vẫn chưa đánh dấu nên được xét lại ở lượt sau. Lỗi trong `tomTat` (DB, đọc người nhận, phát sự kiện) bị job bắt và log ERROR `Tóm tắt cảnh báo IP thất bại: loi={tên lớp}`. Transaction rollback nên dòng chờ vẫn còn, và lần chạy sau thử lại. Log INFO khi xếp xong: `Đã xếp tóm tắt cảnh báo IP: maTomTat={}, soIpSapChan={}, soIpDaChan={}, soNguoiNhan={}`.
- **AC-11**: Dọn: `CanhBaoIpCleanupJob` (cùng cron `session-cleanup-cron`) xóa thêm các dòng `tom_tat_canh_bao_ip` có `gui_luc` cũ hơn 1 ngày (các dòng `canh_bao_ip_bi_bo` đã gán bị xóa theo nhờ `ON DELETE CASCADE`). Job cũng xóa dòng chờ có `bo_cuoi_luc` cũ hơn 1 ngày, phòng khi job tóm tắt bị tắt. Bước này không cần khóa trần: câu gom ở AC-5 đọc và gán trong một câu, nên một dòng bị xóa thì đơn giản là không có trong số liệu. Mỗi bước có `try/catch` riêng và chỉ log ERROR khi hỏng.
- **AC-12**: Hồi quy: trần 10 mỗi 60 phút của `SAP_CHAN` và của `DA_CHAN`, luật đánh dấu đợt, luật xét lại khi trần có chỗ, nội dung hai loại thư cũ và luật đếm của 0030, 0031 đều giữ nguyên. Test có sẵn của 0030 tới 0036 vẫn xanh mà không phải sửa, trừ phần chữ ký thay đổi theo cách cơ học (`ChanThuCanhBaoIp` nhận thêm bản tập mức, constructor của `CanhBaoIpGhi` nhận thêm repository mới). Không thêm endpoint, `docs/api/openapi.json` sinh lại không đổi, không có nhật ký kiểm toán mới, giao diện không đổi.

## Decision

**Chosen option**: Option 1: hàng chờ theo (mức, loại, khóa IP) trong bảng `canh_bao_ip_bi_bo` được ghi ngay tại chỗ bỏ cảnh báo, cộng một job định kỳ gom hàng chờ thành thư tóm tắt lưu trong `tom_tat_canh_bao_ip`, có khoảng cách tối thiểu 60 phút giữa hai thư.

Mọi thao tác trên hàng chờ (ghi, rút, gom) đi qua cùng khóa advisory `KHOA_CANH_BAO_IP` của 0035, nên không có hai bước nào đan xen.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (`V35__tom_tat_canh_bao_ip.sql`):

| Bảng | Cột | Ràng buộc, index |
|---|---|---|
| `tom_tat_canh_bao_ip` (mới) | `ma VARCHAR(12) PK DEFAULT 'TTIP' \|\| lpad(nextval('seq_tom_tat_canh_bao_ip')::text, 8, '0')`, `gui_luc TIMESTAMPTZ NOT NULL`, `so_ip_sap_chan INTEGER NOT NULL`, `so_ip_da_chan INTEGER NOT NULL`, `so_nguoi_nhan INTEGER NOT NULL` | `CHECK (ma ~ '^TTIP[0-9]{8}$')`, `CHECK` ba số `>= 0`, index `idx_tom_tat_canh_bao_ip_gui_luc (gui_luc)` |
| `canh_bao_ip_bi_bo` (mới) | `ma VARCHAR(12) PK DEFAULT 'CBBO' \|\| lpad(nextval('seq_canh_bao_ip_bi_bo')::text, 8, '0')`, `muc VARCHAR(10) NOT NULL`, `loai VARCHAR(20) NOT NULL`, `khoa_ip VARCHAR(45) NOT NULL`, `so_lan_bo INTEGER NOT NULL DEFAULT 1`, `bo_dau_luc TIMESTAMPTZ NOT NULL`, `bo_cuoi_luc TIMESTAMPTZ NOT NULL`, `ma_tom_tat VARCHAR(12) NULL REFERENCES tom_tat_canh_bao_ip (ma) ON DELETE CASCADE` | `CHECK (ma ~ '^CBBO[0-9]{8}$')`, `CHECK (muc IN ('SAP_CHAN','DA_CHAN'))`, `CHECK (loai IN ('DANG_NHAP','QUEN_MAT_KHAU'))`, CHECK `khoa_ip` cùng biểu thức với V33, `CHECK (so_lan_bo >= 1)`, `CHECK (bo_cuoi_luc >= bo_dau_luc)`; unique index một phần `uq_canh_bao_ip_bi_bo_cho (muc, loai, khoa_ip) WHERE ma_tom_tat IS NULL`; index `idx_canh_bao_ip_bi_bo_ma_tom_tat (ma_tom_tat)` (quy ước spec 0002: mọi khóa ngoại có index) |

- Hai sequence theo dạng của V33: `AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE`.
- `COMMENT ON TABLE` cho cả hai bảng nhắc spec 0037. Không đụng bảng nào có sẵn.
- Quan hệ: một `tom_tat_canh_bao_ip` có nhiều `canh_bao_ip_bi_bo` (quan hệ 1:N). `ma_tom_tat IS NULL` nghĩa là dòng đang chờ.

**Câu upsert dòng chờ** (dùng cho cả hai mức):

```sql
INSERT INTO canh_bao_ip_bi_bo (muc, loai, khoa_ip, so_lan_bo, bo_dau_luc, bo_cuoi_luc)
VALUES (:muc, :loai, :khoa, 1, CAST(:now AS timestamptz), CAST(:now AS timestamptz))
ON CONFLICT (muc, loai, khoa_ip) WHERE ma_tom_tat IS NULL
DO UPDATE SET so_lan_bo = canh_bao_ip_bi_bo.so_lan_bo + 1,
              bo_cuoi_luc = GREATEST(canh_bao_ip_bi_bo.bo_cuoi_luc, EXCLUDED.bo_cuoi_luc)
```

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `db/migration` | `V35__tom_tat_canh_bao_ip.sql` | Như bảng trên |
| `auth.repository` | `HangChoCanhBaoIpRepository` (JdbcClient, lớp mới để `CanhBaoIpRepository` không vượt cỡ) | `ghiBiBo(muc, loai, khoaIp, now)` (upsert ở trên); `rutKhoi(muc, loai, khoaIp)` (`DELETE ... WHERE ma_tom_tat IS NULL`); `coTomTatSau(Instant)`; `coDongCho()`; `taoTomTat(now)` trả `ma`; `ganCho(maTomTat)` (câu `UPDATE ... RETURNING` của AC-5) trả `List<DongCho(muc, loai, khoaIp, soLanBo, boDauLuc, boCuoiLuc)>`; `capNhatTomTat(ma, soIpSapChan, soIpDaChan, soNguoiNhan)`; `xoaTomTatTruoc(Instant)`; `xoaChoTruoc(Instant)` |
| `auth.repository` | `VaiTroQuery` | Thêm `nguoiNhanTomTat()` trả `List<NguoiNhanTomTat(email, nhanSapChan, nhanDaChan)>` theo AC-6 |
| `auth.service` | `CanhBaoIpGhi` | `xepGui`: gọi `ghiBiBo(SAP_CHAN, ...)` sau WARN trần đầy; gọi `rutKhoi(SAP_CHAN, ...)` trong nhánh đánh dấu thành công. `xepGuiDaChan`: gọi `ghiBiBo(DA_CHAN, ...)` sau WARN trần đầy |
| `auth.service` | `PhanTomTatIp` (record) | `MucCanhBaoIp muc, int soIpDangNhap, int soIpQuenMatKhau, long tongLanBo, Instant tu, Instant den, List<IpTieuBieu> tieuBieu, int soIpKhac`; `IpTieuBieu(LoaiChanIp loai, String khoaIp, int soLanBo)`. Dựng từ danh sách dòng chờ của một mức (thuần Java, có unit test) |
| `auth.service` | `TomTatCanhBaoIpGhi` | Inject `CanhBaoIpRepository` (chỉ để gọi `khoaTran()`), `HangChoCanhBaoIpRepository`, `VaiTroQuery`, `ApplicationEventPublisher`. `@Transactional tomTat(Instant now)`: các bước của AC-4 tới AC-6, phát `TomTatCanhBaoIpDaXep(String maTomTat, PhanTomTatIp sapChan, PhanTomTatIp daChan, List<ThuTomTat> thu)` (phần nào không có IP thì là `null`); `ThuTomTat(String email, boolean coSapChan, boolean coDaChan)`, theo thứ tự của `nguoiNhanTomTat()` |
| `auth.service` | `TomTatCanhBaoIpJob` | `@Scheduled` theo AC-4; `try/catch (RuntimeException)` và log ERROR theo AC-10 |
| `auth.service` | `EmailTomTatCanhBaoIp` | Dựng `EmailGui` theo AC-7, AC-8 từ sự kiện và một `ThuTomTat`; đọc `app.public-url`, `app.timezone` |
| `auth.service` | `ChanThuCanhBaoIp` | Thêm `chuThuong(Set<MucCanhBaoIp>)`, `html(Set<MucCanhBaoIp>)`; bản một mức cũ gọi bản tập mức |
| `auth.service` | `EmailCanhBaoIpListener` | Thêm method `khiTomTat(TomTatCanhBaoIpDaXep)` theo cùng mẫu bắt lỗi |
| `auth.service` | `CanhBaoIpCleanupJob` | Thêm hai bước dọn của AC-11 |
| `resources` | `application.yml` | `app.security.ip-alert-summary-cron: "0 */15 * * * *"` kèm chú thích. Chỉ đọc qua placeholder của `@Scheduled`, **không** thêm field vào `AppProperties.Security` (thêm field sẽ làm hỏng các test đang dựng record này). Profile dev giữ mặc định |
| `test/resources` | `application-test.yml` | `app.security.ip-alert-summary-cron: "-"` (tắt cron), để test gọi `tomTat(now)` trực tiếp với `MutableClock` |

**State transitions** (một dòng `canh_bao_ip_bi_bo`):

```
(không có dòng) ──bị bỏ──▶ Chờ (so_lan_bo = 1)
Chờ ──bị bỏ lần nữa──▶ Chờ (so_lan_bo + 1)
Chờ ──IP được cảnh báo riêng (chỉ SAP_CHAN)──▶ (dòng bị xóa)
Chờ ──job gom (đã qua 60 phút từ thư trước)──▶ Đã gán (ma_tom_tat = mã thư)
Chờ ──job chạy nhưng chưa qua 60 phút──▶ Chờ
Đã gán ──IP lại bị bỏ──▶ Đã gán (giữ nguyên) + một dòng Chờ mới cho cùng bộ
Đã gán ──thư tóm tắt cũ hơn 1 ngày bị dọn──▶ (dòng bị xóa theo CASCADE)
Chờ ──bo_cuoi_luc cũ hơn 1 ngày──▶ (dòng bị dọn)
```

**API surface**: không có endpoint mới.

| Điểm vào | Method | Thay đổi | Auth | Key errors |
|---|---|---|---|---|
| `/api/v1/auth/login` | POST | Khi trần đầy, ghi thêm dòng chờ (AC-1, AC-2); response không đổi | `@CongKhai` (như cũ) | không thêm (AC-10) |
| `/api/v1/auth/password-reset/request` | POST | Như trên | `@CongKhai` (như cũ) | không thêm (AC-10) |
| Job `TomTatCanhBaoIpJob` | cron | Mới (AC-4 tới AC-6) | không áp dụng | lỗi chỉ log |
| Thư tóm tắt | SMTP | Mới (AC-7, AC-8) | tới người nhận theo công tắc của mức | lỗi chỉ log (AC-9) |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Ghi dòng chờ | `muc` | nhánh gọi: `xepGui` là `SAP_CHAN`, `xepGuiDaChan` là `DA_CHAN` |
| Ghi dòng chờ | `loai`, `khoaIp`, `now` | tham số sẵn có của `xepGui`, `xepGuiDaChan` |
| Rút | bộ cần rút | `(SAP_CHAN, loai, khoaIp)` của `xepGui` khi `danhDau` trả dòng |
| Job | `now` | `Clock` của job, cắt về đầu phút |
| Job | đã có thư trong 60 phút chưa | `coTomTatSau(now − KHOANG_CACH_TOM_TAT)` trên `tom_tat_canh_bao_ip.gui_luc` |
| Job | 60 phút | hằng `KHOANG_CACH_TOM_TAT` trong `TomTatCanhBaoIpGhi` |
| Job | lịch chạy | `app.security.ip-alert-summary-cron` (placeholder của `@Scheduled`) |
| Job | khóa | `CanhBaoIpRepository.khoaTran()` |
| Gom | các dòng được gom | `RETURNING` của câu `UPDATE` gán `ma_tom_tat` trong transaction có khóa trần |
| Thư | người nhận và phần của họ | `VaiTroQuery.nguoiNhanTomTat()` trong transaction gom |
| Thư | `soIpKhac` | số IP của phần trừ 5 (khi lớn hơn 0) |
| Thư | số IP theo loại | số dòng chờ của mức theo `loai` |
| Thư | tổng số lần bị bỏ | tổng `so_lan_bo` của mức |
| Thư | khoảng thời gian | `min(bo_dau_luc)`, `max(bo_cuoi_luc)` của mức, theo `app.timezone`, định dạng `HH:mm dd/MM/yyyy` |
| Thư | IP tiêu biểu | 5 dòng đầu theo thứ tự ở AC-7; hiển thị bằng `KhoaIp.hienThi` |
| Thư | `n` trong tiêu đề | tổng số IP của các phần có trong thư của người đó |
| Thư | nhãn loại | map cố định "Đăng nhập sai", "Quên mật khẩu" (như `EmailCanhBaoIp`) |
| Thư | link phần | `app.public-url` + `/chan-ip?che-do=dang-dem` hoặc `/chan-ip` |
| Thư | chân thư | `ChanThuCanhBaoIp` với tập mức của các phần trong thư |
| Lịch sử | `so_ip_sap_chan`, `so_ip_da_chan`, `so_nguoi_nhan` | số dòng gom của từng mức; số `ThuTomTat` đã xếp |
| Dọn | mốc | `Clock` của `CanhBaoIpCleanupJob` trừ 1 ngày |

**Key invariants**:
- Mỗi bộ (mức, loại, khóa IP) có nhiều nhất một dòng chờ (unique index một phần).
- Hai dòng `tom_tat_canh_bao_ip` bất kỳ cách nhau ít nhất 60 phút theo `gui_luc` (kiểm và chèn dưới cùng khóa advisory).
- Mỗi dòng `canh_bao_ip_bi_bo` thuộc nhiều nhất một thư tóm tắt, và số liệu trong thư khớp đúng các dòng đã gán cho thư đó.
- Hàng chờ không bao giờ đổi trần, dấu đợt, bộ đếm, hay response của luồng chính.
- Mỗi người nhận chỉ thấy phần của mức mà mình đang bật công tắc lúc transaction gom chạy.

**Security model**:
- Không có quyền mới. Người nhận là Quản trị viên theo công tắc của 0036, khớp với quyền xem `/chan-ip`.
- Thư không chứa tài khoản hay email bị dò (hàng chờ không lưu chúng), không chứa địa chỉ người nhận khác. Link chỉ dựng từ `app.public-url`.
- Kẻ dò không điều khiển được số thư: nhiều nhất một thư tóm tắt mỗi 60 phút cho cả hệ thống, bất kể bao nhiêu IP. Kích thước hàng chờ không vượt số bộ (mức, loại, IP) khác nhau trong khoảng giữa hai lần gom.
- Thư có thể liệt kê tới 10 khóa IP (5 mỗi phần). Mức dữ liệu cá nhân này như log hiện có của 0030, 0031.

**Configuration required**:
- `app.security.ip-alert-summary-cron` (không có biến môi trường riêng; mặc định `"0 */15 * * * *"`, đặt `"-"` để tắt): lịch chạy job tóm tắt.

**Critical test scenarios** (integration với PostgreSQL thật, `EmailSender` giả ghi vào bộ nhớ, `MutableClock`, cron tắt và test gọi `tomTat(now)` trực tiếp):
- Ghi và gộp: lấp đầy trần `SAP_CHAN` bằng 10 cảnh báo, IP X sai tới lần 19 thì có đúng một dòng chờ với `so_lan_bo = 5`. Verifies **AC-1**
- Đã chặn: một Admin bật "đã bị chặn", lấp đầy trần `DA_CHAN`, IP Y bị chặn thì có dòng chờ `DA_CHAN`; không ai bật thì không có dòng chờ. Verifies **AC-2**
- Rút: chèn 10 dòng `canh_bao_ip_da_gui` mức `SAP_CHAN` có `gui_luc = now − 59 phút`; IP X sai tới lần 15 thì bị bỏ và có dòng chờ; tua đồng hồ 2 phút (trần có chỗ, cửa sổ 15 phút của đăng nhập chưa hết), X sai lần 16 và được cảnh báo riêng thì dòng chờ của X biến mất. Verifies **AC-3**
- Độ lệch cron: lần gom đầu ở T + 50 ms, lần sau ở T + 60 phút + 10 ms, có dòng chờ mới thì lần sau gửi được thư. Verifies **AC-4**
- Happy path: 12 IP chạm mức trong một giờ, `tomTat(now)` thì có một dòng `tom_tat_canh_bao_ip` với `so_ip_sap_chan = 2`, hai dòng chờ được gán, mỗi Admin bật "sắp bị chặn" nhận đúng một thư có tiêu đề `(2 IP chưa được báo)`, số IP theo loại, tổng lần bỏ, khoảng thời gian đúng múi giờ, hai IP tiêu biểu và link `/chan-ip?che-do=dang-dem`. Verifies **AC-5**, **AC-7**, **AC-8**
- Khoảng cách: `tomTat` lần hai sau 15 phút với dòng chờ mới thì không có thư mới và dòng chờ còn nguyên; sau 60 phút thì có thư thứ hai chỉ chứa dòng mới. Hàng chờ rỗng thì không có dòng `tom_tat_canh_bao_ip`. Verifies **AC-4**
- Theo công tắc: A chỉ bật "sắp bị chặn", B chỉ bật "đã bị chặn", C bật cả hai; có dòng chờ ở cả hai mức thì A nhận thư chỉ có phần sắp chặn, B chỉ có phần đã chặn, C có cả hai phần, với chân thư đúng tập mức. Chỉ có dòng `SAP_CHAN` thì B không nhận thư. Verifies **AC-6**, **AC-8**
- Không người nhận: mọi Admin tắt "sắp bị chặn" thì dòng chờ vẫn được gán, có WARN, `so_nguoi_nhan = 0`, không có thư. Có dòng chờ `DA_CHAN` (lúc bị bỏ A đang bật), rồi A tắt "đã bị chặn" trước lần gom thì có WARN cho mức `DA_CHAN`. Verifies **AC-2**, **AC-6**
- Hơn 5 IP: 8 dòng chờ `SAP_CHAN` với `so_lan_bo` khác nhau thì thư có 5 IP đúng thứ tự và dòng "... và 3 IP khác". Verifies **AC-7**
- Đồng thời: `tomTat` chạy song song với các request đang bị bỏ thì mọi dòng chờ hoặc thuộc thư vừa gom (và có trong số liệu) hoặc còn chờ; không có dòng nào được gán mà không được đếm. Verifies **AC-5**
- `app.public-url` rỗng: thư vẫn gửi, không có link nào. Verifies **AC-8**
- Gửi hỏng: `EmailSender` ném lỗi với người nhận đầu thì người thứ hai vẫn nhận, log ERROR không có địa chỉ; executor từ chối thì log ERROR; dòng gán giữ nguyên. Verifies **AC-9**
- Cô lập lỗi: `HangChoCanhBaoIpRepository` giả ném lỗi ở `ghiBiBo` thì response đăng nhập và nhật ký kiểm toán giống hệt; `tomTat` ném lỗi thì job log ERROR và dòng chờ vẫn còn cho lần sau. Verifies **AC-10**
- Dọn: thư tóm tắt cũ hơn 1 ngày bị xóa cùng các dòng đã gán; dòng chờ cũ hơn 1 ngày bị xóa; dòng mới giữ nguyên. Verifies **AC-11**
- `PhanTomTatIp` (unit test): đếm theo loại, tổng, min và max thời gian, thứ tự tiêu biểu, số IP khác. Verifies **AC-7**
- Hồi quy: test 0030 tới 0036 xanh; `openapi.json` sinh lại không đổi; trần 10 của mỗi mức vẫn đúng khi có hàng chờ. Verifies **AC-12**

## Build plan

Tracer Bullet: một đường mỏng từ lần bỏ cảnh báo đầu tiên tới thư tóm tắt trong Mailpit trước, rồi làm dày theo công tắc và hai mức, cuối cùng hoàn thiện nội dung, lỗi và dọn dẹp.

1. Đường mỏng: `V35` đầy đủ; `HangChoCanhBaoIpRepository` (`ghiBiBo`, `coTomTatSau`, `coDongCho`, `taoTomTat`, `ganCho`, `capNhatTomTat`); móc `ghiBiBo(SAP_CHAN, ...)` vào `xepGui`; `PhanTomTatIp`; `TomTatCanhBaoIpGhi.tomTat` chỉ với phần sắp chặn và người nhận `SAP_CHAN`; sự kiện, method `khiTomTat` của listener, `EmailTomTatCanhBaoIp` với tiêu đề, số IP và link; `TomTatCanhBaoIpJob` và thuộc tính cron (`application-test.yml` đặt `"-"`). Integration test: lấp trần, IP thứ 11 bị bỏ, `tomTat` gửi một thư. Thử tay bằng Mailpit. Satisfies **AC-1**, **AC-4**, **AC-5**, **AC-9**
2. Làm dày luật: `ghiBiBo(DA_CHAN, ...)` trong `xepGuiDaChan`; `rutKhoi` khi cảnh báo riêng thành công; phần đã chặn; `VaiTroQuery.nguoiNhanTomTat()` và chia phần theo công tắc từng người (`ThuTomTat`), bỏ người không có phần, WARN khi một mức không có người nhận, dòng `so_nguoi_nhan = 0`; khoảng cách 60 phút; test đồng thời và test công tắc. Satisfies **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-6**
3. Hoàn thiện: nội dung đầy đủ (bản chữ và HTML có escape, theo loại, tổng, khoảng thời gian, 5 IP tiêu biểu và dòng "và n IP khác", câu hướng dẫn), `ChanThuCanhBaoIp` bản tập mức, link khi `app.public-url` rỗng; log INFO và ERROR; cô lập lỗi; hai bước dọn trong `CanhBaoIpCleanupJob`; chạy lại test 0030 tới 0036, kiểm `openapi.json` không đổi; cập nhật `README` (mục giới hạn IP) nhắc tới thư tóm tắt và thuộc tính cron. Satisfies **AC-7**, **AC-8**, **AC-9**, **AC-10**, **AC-11**, **AC-12**

## Consequences

**Positive**:
- Trần cảnh báo không còn là điểm mù: Quản trị viên biết hệ thống đang bị dò rải, kể cả khi các thư riêng đã bị cắt.
- Trần cũ giữ nguyên, nên số thư tối đa mỗi giờ chỉ tăng thêm 1 (10 + 10 + 1).
- Dùng lại khóa trần, công tắc, listener, `KhoaIp.hienThi`, chân thư và `emailExecutor` có sẵn. Không có endpoint hay giao diện mới.
- Hàng chờ có ranh giới cứng theo số IP khác nhau, nên dò dồn không làm bảng phình theo số lượt.

**Negative / tradeoffs**:
- Thư tóm tắt tới chậm: thư đầu tới trong khoảng 15 phút sau lần bỏ đầu tiên, các thư sau cách nhau ít nhất 60 phút, nên một dòng chờ có thể đợi tới khoảng 75 phút. Với IP "sắp bị chặn" thì lúc thư tới, IP đó thường đã bị chặn hoặc đã hết đếm.
- Request bị bỏ ở trần chậm thêm một câu upsert dưới khóa advisory toàn cục. Khi bị dò dồn, các request này xếp hàng qua khóa lâu hơn một chút.
- Job gom cũng giữ khóa `KHOA_CANH_BAO_IP` trong lúc đọc người nhận và gom; các request đạt mức trong khoảnh khắc đó phải chờ.
- Không gửi lại: SMTP hỏng đúng lúc thì mất thư tóm tắt của lượt đó, và luật 60 phút vẫn tính lượt đó.
- Số IP đếm theo (loại, IP), nên một IP bị bỏ ở cả hai loại hiện là 2 IP.
- Thêm một job chạy mỗi 15 phút. Khi hàng chờ rỗng (gần như mọi lúc), job chỉ lấy khóa và chạy hai câu kiểm `EXISTS`.

**Neutral**:
- Hai bảng mới, hai sequence, một thuộc tính cron. `CanhBaoIpGhi` có thêm một phụ thuộc.
- Khi thêm một mức cảnh báo thứ ba, mức đó phải thêm một phần trong thư tóm tắt và một giá trị trong CHECK `muc`.

## Follow-up

- [ ] Sau `/develop`: `/sync` cập nhật `AGENTS.md` phù hợp (dòng về thư tóm tắt và thuộc tính cron), đánh dấu Follow-up "email tóm tắt" của 0035 và 0036 là đã làm bởi 0037.
- [ ] Nếu thư tóm tắt xuất hiện thường xuyên, xem xét qua `/architect` việc nâng trần hay gộp thư riêng theo đợt, thay vì giảm khoảng cách 60 phút.
- [ ] Nếu Quản trị viên muốn tắt riêng thư tóm tắt, thêm công tắc thứ ba qua `/architect` (cần migration, API và giao diện).
