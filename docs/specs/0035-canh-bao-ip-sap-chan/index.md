# 0035. Cảnh báo chủ động khi IP sắp bị chặn: email ngay khi chạm mức, một lần mỗi đợt đếm, có trần chung

**Date**: 2026-12-10
**Status**: In Progress

## Summary

Khi một IP vừa chạm mức "sắp bị chặn" của spec 0033 (15/20 lần đăng nhập sai, hoặc 8/10 yêu cầu quên mật khẩu), mọi Quản trị viên đang hoạt động nhận một email kèm link mở sẵn tab "Đang đếm" đã lọc theo IP đó. Nhờ vậy bạn kịp xóa bộ đếm (spec 0034) trước khi cả mạng tòa nhà bị chặn. Mỗi IP chỉ được cảnh báo một lần trong một đợt đếm (từ lúc bộ đếm bắt đầu tới khi nó về 0), toàn hệ thống có trần 10 cảnh báo mỗi 60 phút, và email gửi sau commit nên gửi hỏng không ảnh hưởng gì tới đăng nhập hay quên mật khẩu. Tính năng cần một migration `V33` nhỏ, không thêm endpoint và không đổi giao diện.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn nhận email ngay khi một IP sắp bị chặn, để kịp xóa bộ đếm của mạng tòa nhà tin cậy mà không phải canh tab "Đang đếm".
- Là Quản trị viên, tôi muốn mỗi IP chỉ báo một lần mỗi đợt, và tổng số email có trần khi bị dò từ nhiều IP, để hộp thư không thành spam.
- Là cư dân, tôi muốn việc gửi cảnh báo không bao giờ làm chậm hay làm hỏng lần đăng nhập hoặc yêu cầu đặt lại mật khẩu của tôi.

**Thuật ngữ dùng trong spec**:
- **Loại**, **N**, **T**, **mức sắp bị chặn**: theo spec 0033 và `GioiHanTheoLoai` (`DANG_NHAP`: N = 20, T = 15 phút, mức là `soLan >= 15`; `QUEN_MAT_KHAU`: N = 10, T = 60 phút, mức là `soLan >= 8`; điều kiện `soLan * 4 >= nguong * 3`).
- **Số đếm mới**: giá trị cột bộ đếm ngay sau câu giữ lượt (`CauGiuLuot`) của lượt hiện tại.
- **Đợt đếm**: khoảng thời gian bộ đếm hiệu lực của một dòng liên tục lớn hơn 0. Đợt mới bắt đầu khi câu giữ lượt chạy lúc bộ đếm hiệu lực cũ bằng 0 (dòng mới, hết cửa sổ T, vừa hết chặn). Đợt kết thúc khi hết cửa sổ, khi bị chặn, hoặc khi dòng bị xóa (gỡ chặn của 0032, xóa bộ đếm của 0034).
- **Cảnh báo**: một lần "xếp gửi" cho một cặp (loại, khóa IP), gồm một email riêng cho mỗi Quản trị viên nhận.
- **Trần chung**: tối đa `TRAN_MOI_GIO = 10` cảnh báo trong 60 phút trượt (đếm trên `canh_bao_ip_da_gui`), cho cả hai loại cộng lại.

**Acceptance criteria**:

- **AC-1**: Đăng nhập: sau một lần `POST /api/v1/auth/login` kết thúc thất bại mà lượt IP là lượt thường (`LuotThu.LuotThuong`, không bị hoàn), nếu số đếm mới đạt mức sắp bị chặn **và** câu giữ lượt báo đợt chưa cảnh báo (`chuaCanhBao`), thì hệ thống xét cảnh báo `DANG_NHAP` cho khóa IP đó. Áp dụng cho mọi nhánh thất bại đi qua `DangNhapService.loi(...)`: sai định dạng tài khoản, tài khoản đang khóa tạm, không có tài khoản, sai mật khẩu. Lời gọi `xet` nằm trong nhánh `LuotThuong` của `loi(...)`, không chạy ở nhánh `LuotCuoi`. Không xét cảnh báo khi mật khẩu khớp (lượt đã hoàn, kể cả nhánh 403 `TAI_KHOAN_KHOA`), khi IP đang bị chặn (429), khi lượt là lượt thứ N (`LuotCuoi`), và khi khóa IP là `KhoaIp.KHONG_RO` (`0.0.0.0`).
- **AC-2**: Quên mật khẩu: `kiemTraIp` của `QuenMatKhauService` trả về `LuotIp` của lượt thường thay vì `void`. Sau khi luồng 0010 chạy xong (ở cuối `yeuCau`, sau mọi nhánh: có tài khoản hay không, giới hạn theo tài khoản, trần chung 100 mỗi giờ), nếu số đếm mới đạt mức, đợt chưa cảnh báo, và khóa IP khác `KHONG_RO`, thì xét cảnh báo `QUEN_MAT_KHAU`. Gọi ở cuối để thời gian phản hồi không khác nhau theo việc email có tài khoản hay không. Luồng 0010 ném lỗi (ví dụ lỗi DB ra 500) thì không xét. Lỗi của `xet` không bao giờ tới các nhánh của 0010. Không xét khi đang chặn hay ở lượt thứ N.
- **AC-3**: Mỗi đợt đếm của một cặp (loại, khóa IP) có nhiều nhất một cảnh báo. Câu giữ lượt đặt `canh_bao_luc = NULL` khi mở đợt mới; hoàn lượt (`hoanLuotThuong`, `hoanLuotDatChan` của 0030) không đụng `canh_bao_luc`. Việc đánh dấu là một câu `UPDATE ... SET canh_bao_luc = :now WHERE khoa_ip = :khoa AND canh_bao_luc IS NULL AND <vẫn đang đếm và đạt mức>` (AC-4). Câu này trả 0 dòng thì không có cảnh báo (ở `READ COMMITTED`, dòng vừa bị request khác đánh dấu, chặn hay xóa thì được đánh giá lại và không khớp). Hai request song song từ cùng IP đều đạt mức thì đúng một request tạo cảnh báo. Ví dụ: sai lần 15 thì có cảnh báo; sai lần 16 đến 19 thì không; đăng nhập đúng ở lần 16 (hoàn lượt) rồi sai tiếp thì vẫn không; bị chặn ở lần 20, hết chặn rồi sai lại tới lần 15 thì có cảnh báo mới; Quản trị viên xóa bộ đếm (0034) rồi IP sai lại tới lần 15 thì có cảnh báo mới. Hoàn lượt đưa bộ đếm về 0 (ví dụ sai 15 lần có cảnh báo, rồi 15 lần đăng nhập đúng) thì lượt kế tiếp mở đợt mới, và lần chạm mức sau đó có cảnh báo thứ hai; đây là hành vi chấp nhận được. Đợt chưa đánh dấu vì trần đầy mà được `hoanLuotDatChan` trả về N − 1 thì chỉ được xét lại ở lượt thường kế tiếp.
- **AC-4**: Điều kiện "vẫn đang đếm và đạt mức" trong câu đánh dấu dùng cùng `now` của request: bộ đếm `* 4 >= N * 3`, cột mốc `> now − T`, và `khoa_tam_den IS NULL OR khoa_tam_den <= now`. Dòng vừa bị xóa hoặc vừa bị chặn bởi request khác thì không cảnh báo. Không bao giờ gửi email khi IP bị chặn (lượt thứ N), kể cả khi đợt đó chưa từng cảnh báo.
- **AC-5**: Trần chung: trong transaction xét cảnh báo, hệ thống lấy `pg_advisory_xact_lock(KHOA_CANH_BAO_IP)` rồi đếm các dòng `canh_bao_ip_da_gui` có `gui_luc > now − 60 phút`. Từ 10 trở lên thì không đánh dấu, không chèn dòng, không gửi, và log WARN `Bỏ cảnh báo IP sắp bị chặn vì vượt trần: loai={}, khoaIp={}`. Đợt đó vẫn chưa đánh dấu, nên lượt sau của cùng IP (vẫn đạt mức, chưa tới N) được xét lại khi trần có chỗ trống. Ngưỡng 10 và cửa sổ 60 phút là hằng số trong code.
- **AC-6**: Người nhận: mọi người dùng có vai trò `QUAN_TRI_VIEN`, đang hoạt động, có email khác rỗng, đọc trong cùng transaction xét cảnh báo. Mỗi người nhận một `EmailGui` riêng (không gộp nhiều địa chỉ vào một thư, để không lộ địa chỉ của nhau). Không có người nhận nào thì vẫn đánh dấu và chèn dòng lịch sử (tính vào trần), log WARN `Cảnh báo IP sắp bị chặn không có người nhận: loai={}, khoaIp={}`.
- **AC-7**: Nội dung email (bản chữ thường và HTML, mọi giá trị chèn vào HTML được escape):
  - Tiêu đề: `Cảnh báo: IP {ipHienThi} sắp bị chặn {đăng nhập | quên mật khẩu}`.
  - Thân: IP hiển thị (IPv4 giữ nguyên; khóa IPv6 hiện dạng rút gọn RFC 5952 cộng `/64` kèm chữ "cả dải /64", cùng kết quả với `hienThiKhoaIp` ở frontend), loại ("Đăng nhập sai" hoặc "Quên mật khẩu"), `"{soLan} / {nguong} lần"` (giá trị lúc đánh dấu), lúc bộ đếm tự về 0 (`hetDemLuc = cột mốc + T`, định dạng `HH:mm dd/MM/yyyy` theo `app.timezone`), một câu "Bộ đếm tự về 0 lúc này nếu IP không thử thêm; nếu đây là mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn.", và link.
  - Link: `app.public-url + "/chan-ip?che-do=dang-dem&q=" + URLEncoder.encode(khoaIp, UTF_8)`; không đọc header request. `app.public-url` rỗng (chỉ prod bắt buộc, `application.yml` để mặc định rỗng) thì bỏ hẳn dòng link, vẫn gửi email, và log WARN `Cảnh báo IP không có link vì app.public-url rỗng` một lần lúc khởi tạo bean `EmailCanhBaoIp`.
  - Bố cục bản chữ, bản HTML, formatter giờ và cách escape theo mẫu `EmailDatLaiMatKhau` (`HtmlUtils.htmlEscape`).
  - Không chứa tài khoản hay email bị dò, không chứa địa chỉ của Quản trị viên khác, không chứa số liệu của IP khác.
- **AC-8**: Email gửi qua `EmailSender` trong `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`; rollback thì không gửi. Hàng đợi đầy (`TaskRejectedException`) hoặc `EmailSender` ném lỗi thì log ERROR kèm `loai`, `khoaIp` và `loi={tên lớp lỗi}` (không log địa chỉ người nhận hay thông điệp lỗi SMTP), không gửi lại, dấu `canh_bao_luc` và dòng lịch sử giữ nguyên. Một người nhận hỏng không chặn những người nhận còn lại.
- **AC-9**: Cô lập lỗi: mọi lỗi của bước xét cảnh báo (DB, đọc người nhận, phát sự kiện) bị nơi gọi bắt, log ERROR `Xét cảnh báo IP sắp bị chặn thất bại: loai={}, khoaIp={}, loi={tên lớp}`, và luồng chính chạy tiếp như không có tính năng này: cùng mã trạng thái, body, header (kể cả `Retry-After`), cùng nhật ký kiểm toán. Transaction xét cảnh báo tách khỏi câu giữ lượt đã tự commit, nên rollback của nó không đổi bộ đếm. `xepGui` mang `@Transactional(propagation = REQUIRES_NEW)` để vẫn đúng nếu sau này nơi gọi có transaction bọc ngoài (hiện `DangNhapService.dangNhap` và `QuenMatKhauService.yeuCau` không có).
- **AC-10**: Luật đếm của 0030, 0031 giữ nguyên (ngưỡng, cửa sổ, hoàn lượt, đặt chặn, 429); hành vi của 0032 (gỡ chặn), 0033 (`GET /ip-counters`, không lộ `canh_bao_luc`) và 0034 (xóa bộ đếm) giữ nguyên; test có sẵn của năm spec đó vẫn xanh mà không phải sửa: `KetQuaGiuLuot` và `LuotIp` giữ constructor cũ dưới dạng constructor phụ (`demMoi = null`, `chuaCanhBao = false`, `soLanMoi = 0`), chỉ import của `LuotIp` đổi theo cách cơ học khi nó ra file riêng. Request chỉ mở transaction cảnh báo khi số đếm mới đạt mức **và** `chuaCanhBao` là true; lượt dưới mức và lượt 16 đến 19 của một đợt đã cảnh báo không tốn thêm câu SQL nào.
- **AC-11**: Không ghi nhật ký kiểm toán cho cảnh báo. Log INFO khi xếp cảnh báo `Đã xếp cảnh báo IP sắp bị chặn: loai={}, khoaIp={}, soLan={}, soNguoiNhan={}` và khi gửi xong mỗi thư `Đã gửi cảnh báo IP sắp bị chặn: loai={}, khoaIp={}` (không log địa chỉ).
- **AC-12**: Job dọn hằng ngày (cùng cron `app.security.session-cleanup-cron` như các job dọn của `auth`) xóa các dòng `canh_bao_ip_da_gui` có `gui_luc` cũ hơn 1 ngày; lỗi của job chỉ log ERROR.
- **AC-13**: Không thêm endpoint, không đổi `docs/api/openapi.json` hay giao diện. Link trong email mở đúng tab "Đang đếm" lọc theo IP nhờ luật `che-do` (0033 AC-8) và `q` nhận khóa IP (0032 AC-3, so khớp đúng qua `KhoaIp.neuLaIp`).

## Decision

**Chosen option**: Option 1: xét cảnh báo đồng bộ ngay sau lượt đếm, đánh dấu đợt bằng cột `canh_bao_luc` trên hai bảng đếm, trần chung đếm trên bảng lịch sử `canh_bao_ip_da_gui`, gửi email sau commit trên `emailExecutor`.

Một transaction nhỏ chỉ mở khi số đếm mới đạt mức. Nó khóa trần, đánh dấu đợt một cách nguyên tử, đọc người nhận, chèn lịch sử, rồi phát sự kiện; email đi sau commit.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch** (`V33__canh_bao_ip_sap_chan.sql`):

| Bảng | Thay đổi | Cột | Ràng buộc, index |
|---|---|---|---|
| `dang_nhap_sai_ip` (V31) | thêm cột | `canh_bao_luc TIMESTAMPTZ NULL` | NULL nghĩa là đợt hiện tại chưa cảnh báo |
| `yeu_cau_dat_lai_ip` (V32) | thêm cột | `canh_bao_luc TIMESTAMPTZ NULL` | như trên |
| `canh_bao_ip_da_gui` | bảng mới | `ma VARCHAR(12) PK DEFAULT 'CBIP' \|\| lpad(nextval('seq_canh_bao_ip_da_gui')::text, 8, '0')`, `loai VARCHAR(20) NOT NULL`, `khoa_ip VARCHAR(45) NOT NULL`, `gui_luc TIMESTAMPTZ NOT NULL` | `CHECK (loai IN ('DANG_NHAP','QUEN_MAT_KHAU'))`, CHECK `khoa_ip` cùng biểu thức với V31, V32, `CHECK (ma ~ '^CBIP[0-9]{8}$')`, index `idx_canh_bao_ip_da_gui_gui_luc (gui_luc)`; `COMMENT ON TABLE` nhắc spec 0035 |

Sequence: `CREATE SEQUENCE seq_canh_bao_ip_da_gui AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE` (cùng dạng với V30). `gui_luc` là `now` của request.

Không có khóa ngoại: khóa IP không phải thực thể, và dòng lịch sử phải sống sót khi dòng đếm bị xóa (để trần vẫn đúng).

**Map theo loại** (một chỗ, dùng cho câu giữ lượt và câu đánh dấu; tên bảng và cột không bao giờ lấy từ tham số):

| Loại | Bảng | Cột đếm | Cột mốc | Cột dấu |
|---|---|---|---|---|
| `DANG_NHAP` | `dang_nhap_sai_ip` | `so_lan_sai` | `lan_sai_cuoi_luc` | `canh_bao_luc` |
| `QUEN_MAT_KHAU` | `yeu_cau_dat_lai_ip` | `so_yeu_cau` | `lan_cuoi_luc` | `canh_bao_luc` |

**Đổi câu giữ lượt** (`CauGiuLuot`, dùng chung với `KhoaTamTaiKhoanRepository`, `KhoaTamDinhDanhRepository` của 0009, nên phần mới là tùy chọn):
- Thêm bản `sql(bang, cotKhoa, cotDem, cotMoc, cotCanhBao)`; bản bốn tham số cũ giữ nguyên chữ ký. Phần thêm được dựng thành hai đoạn chuỗi trước khi `formatted` (không thêm chỉ số `%5$s` vào đoạn dùng chung): khi có `cotCanhBao` thì `SET` của CTE `giu` thêm `, cotCanhBao = CASE WHEN cu.dem = 0 THEN NULL ELSE t.cotCanhBao END` và `RETURNING` thêm `, (t.cotCanhBao IS NULL) AS chua_canh_bao`; khi không có thì đoạn `RETURNING` là `, false AS chua_canh_bao`.
- Mọi bản đều `RETURNING` thêm `t.cotDem AS dem_moi`; `SELECT` cuối trả thêm `giu.dem_moi, giu.chua_canh_bao`. `ketQua` đọc bằng `rs.getObject("dem_moi", Integer.class)` và `rs.getObject("chua_canh_bao", Boolean.class)` (NULL khi đang khóa vì không có `UPDATE`; không dùng `getInt`, vì nó đổi NULL thành 0).
- `KetQuaGiuLuot(Instant khoaCu, Boolean vuaKhoa, Instant lanSaiCu, Integer demMoi, Boolean chuaCanhBao)`, giữ constructor ba tham số cũ.
- `GioiHanIpRepository`, `GioiHanIpQuenMatKhauRepository` dùng bản có `canh_bao_luc`; hai repository khóa tài khoản giữ bản cũ và bỏ qua hai trường mới.

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `db/migration` | `V33__canh_bao_ip_sap_chan.sql` | Hai cột, sequence, bảng, index như trên |
| `auth.repository` | `CauGiuLuot`, `KetQuaGiuLuot` | Như mục trên |
| `auth.repository` | `CanhBaoIpRepository` (JdbcClient) | `khoaTran()` (`pg_advisory_xact_lock(KHOA_CANH_BAO_IP)`, hằng `static final long KHOA_CANH_BAO_IP = 800_835L` khai báo trong chính lớp này; đã kiểm không trùng `800_811L` của `TaiKhoanGhi.KHOA_ADMIN` hay `800_824L` của `KHOA_TINH_PHI`); `demDaGuiTu(Instant tu)`; `danhDau(LoaiChanIp, khoaIp, now, GioiHanLoai)` trả `Optional<DongDanhDau(soLan, lanCuoi)>` từ `UPDATE ... RETURNING` trên đúng bảng của loại; `ghiDaGui(loai, khoaIp, now)`; `xoaTruoc(Instant)` |
| `auth.repository` | truy vấn người nhận (thêm vào query tài khoản sẵn có, ví dụ `VaiTroQuery` hoặc `TaiKhoanQuery`) | `emailQuanTriVienHoatDong()`: email của người dùng có dòng `quan_tri_vien`, đang hoạt động, email khác rỗng |
| `auth.service` | `LuotIp` (file riêng `auth.service.LuotIp`, thay record lồng `GioiHanIpDangNhapService.LuotIp`) | `LuotIp(LuotThu luot, Instant lanSaiCu, int soLanMoi, boolean chuaCanhBao)`, giữ constructor hai tham số cũ (`soLanMoi = 0`, `chuaCanhBao = false`). `soLanMoi = 0` khi không có kết quả, khi `DangKhoa`, và khi `LuotCuoi` (`dem_moi` là 0); an toàn vì `sapBiChan(0, n)` là false. `GioiHanIpQuenMatKhauService.giuLuot` trả `LuotIp` thay cho `LuotThu`; `DangNhapService` đổi import |
| `auth.service` | `CanhBaoIpService` | `xet(LoaiChanIp, khoaIp, LuotIp, now)`: trả về ngay, không mở transaction, khi lượt không phải `LuotThuong`, khi `!chuaCanhBao`, khi chưa đạt mức (`GioiHanTheoLoai.sapBiChan`), hoặc khi `khoaIp` là `KhoaIp.KHONG_RO`; còn lại gọi `CanhBaoIpGhi.xepGui` trong `try/catch (RuntimeException)` và log ERROR theo AC-9 |
| `auth.service` | `CanhBaoIpGhi` | `@Transactional(propagation = REQUIRES_NEW) xepGui(...)`: khóa trần, đếm, đánh dấu, đọc người nhận, ghi lịch sử, phát `CanhBaoIpDaXep(loai, khoaIp, soLan, nguong, hetDemLuc, List<String> nguoiNhan)` (AC-3 tới AC-6, AC-11). Tách khỏi `CanhBaoIpService` để proxy giao dịch có hiệu lực |
| `auth.service` | `EmailCanhBaoIp` | Dựng `EmailGui` theo AC-7 từ sự kiện và một người nhận; đọc `app.public-url`, `app.timezone` |
| `auth.service` | `EmailCanhBaoIpListener` | Theo mẫu `EmailDatLaiMatKhauListener`: AFTER_COMMIT, `emailExecutor`, một `try/catch` cho mỗi người nhận (AC-8) |
| `auth.service` | `CanhBaoIpCleanupJob` | Theo mẫu `YeuCauDatLaiCleanupJob` (AC-12) |
| `auth.service` | `KhoaIp` | Thêm `hienThi(String khoa)`: IPv4 giữ nguyên, khóa `.../64` rút gọn theo RFC 5952 cộng `/64` (AC-7) |
| `auth.service` | `DangNhapService` | Trong `loi(...)`, sau nhánh `LuotCuoi` (chỉ khi `luotIp.luot()` là `LuotThuong`), gọi `canhBaoIp.xet(DANG_NHAP, khoaIp, luotIp, now)` rồi trả lỗi tài khoản (AC-1) |
| `auth.service` | `QuenMatKhauService` | `kiemTraIp` trả `LuotIp`; cuối `yeuCau`, sau mọi nhánh 0010, gọi `canhBaoIp.xet(QUEN_MAT_KHAU, khoaIp, luotIp, now)` (AC-2) |

**Câu đánh dấu** (ví dụ cho `DANG_NHAP`; `QUEN_MAT_KHAU` thay bảng và cột theo map ở trên, alias `so_lan`, `lan_cuoi` giữ nguyên như `CauXoaDem` của 0034):

```sql
UPDATE dang_nhap_sai_ip
SET canh_bao_luc = CAST(:now AS timestamptz)
WHERE khoa_ip = :khoa
  AND canh_bao_luc IS NULL
  AND so_lan_sai * 4 >= CAST(:nguong AS integer) * 3
  AND lan_sai_cuoi_luc > CAST(:moc AS timestamptz)            -- moc = now − T, như CauGiuLuot
  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))
RETURNING so_lan_sai AS so_lan, lan_sai_cuoi_luc AS lan_cuoi
```

**Thứ tự trong `xepGui`**: khóa trần, đếm `gui_luc > now − 60 phút` (đủ 10 thì WARN và trả về), đánh dấu (0 dòng thì trả về), đọc người nhận, chèn `canh_bao_ip_da_gui`, phát sự kiện, log INFO. Khóa trần lấy trước dòng đếm ở mọi request, nên không có vòng chờ khóa. Câu giữ lượt tự commit và không lấy khóa advisory; `XoaDemIpService`, `GoChanIpService` khóa dòng mà không lấy khóa advisory. Vì vậy `xepGui` có thể giữ khóa trần trong lúc chờ một transaction xóa dòng ngắn; đây là chi phí đã biết, không phải vòng chờ.

**State transitions** (dấu cảnh báo của một dòng đếm):

```
Đợt mới (cu.dem = 0 lúc giữ lượt) ──▶ Chưa cảnh báo (canh_bao_luc NULL)
Chưa cảnh báo ──lượt thường, đạt mức, trần còn chỗ──▶ Đã cảnh báo (canh_bao_luc = now) + email sau commit
Chưa cảnh báo ──lượt thường, đạt mức, trần đầy──▶ Chưa cảnh báo (WARN, xét lại ở lượt sau)
Đã cảnh báo ──lượt thường hoặc hoàn lượt──▶ Đã cảnh báo
Bất kỳ ──lượt thứ N──▶ Đang chặn, dấu giữ nguyên, không email ──hết chặn, lượt mới──▶ Đợt mới
Bất kỳ ──hết cửa sổ T, lượt mới──▶ Đợt mới
Bất kỳ ──gỡ chặn (0032) hoặc xóa bộ đếm (0034), dòng bị xóa──▶ không có dòng ──lượt mới──▶ Đợt mới
```

**API surface**: không có endpoint mới. Bề mặt là hai luồng có sẵn và một email:

| Điểm vào | Method | Thay đổi | Auth | Key errors |
|---|---|---|---|---|
| `/api/v1/auth/login` | POST | Có thể xếp một cảnh báo `DANG_NHAP` sau lần sai (AC-1); response không đổi | `@CongKhai` (như cũ) | không thêm lỗi nào (AC-9) |
| yêu cầu đặt lại mật khẩu của spec 0010 | POST | Có thể xếp một cảnh báo `QUEN_MAT_KHAU` (AC-2); response không đổi | `@CongKhai` (như cũ) | không thêm lỗi nào (AC-9) |
| Email cảnh báo | SMTP | Mới (AC-7) | gửi tới Quản trị viên | lỗi chỉ log (AC-8) |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Xét | `now` | `now` sẵn có của request (đã cắt micro giây, từ `Clock`) |
| Xét | số đếm mới | `KetQuaGiuLuot.demMoi` (`RETURNING` của câu giữ lượt), qua `LuotIp.soLanMoi` |
| Xét | đợt đã cảnh báo chưa (trước khi mở transaction) | `KetQuaGiuLuot.chuaCanhBao` (`RETURNING` của câu giữ lượt), qua `LuotIp.chuaCanhBao` |
| Xét | khóa IP không rõ | hằng `KhoaIp.KHONG_RO` |
| Xét | mức sắp bị chặn, N, T | `GioiHanTheoLoai.sapBiChan`, `nguong`, `thoiGian` (spec 0033) |
| Xét | lượt có bị hoàn không | nhánh trong `DangNhapService`: chỉ đường `loi(...)` với `LuotThuong` (AC-1) |
| Đánh dấu | đợt hiện tại đã cảnh báo chưa | cột `canh_bao_luc` (NULL nghĩa là chưa) |
| Đánh dấu | lúc mở đợt mới | `cu.dem = 0` trong `CauGiuLuot` |
| Trần | số cảnh báo trong 60 phút | `COUNT(*)` trên `canh_bao_ip_da_gui` với `gui_luc > now − 60 phút` |
| Trần | 10, 60 phút | hằng `TRAN_MOI_GIO`, `CUA_SO_TRAN` trong `CanhBaoIpGhi` |
| Email | người nhận | `emailQuanTriVienHoatDong()` trong transaction xét |
| Email | `soLan`, `lanCuoi` | `RETURNING` của câu đánh dấu |
| Email | `nguong` | `GioiHanTheoLoai.nguong(loai)` |
| Email | `hetDemLuc` | `lanCuoi + GioiHanTheoLoai.thoiGian(loai)` |
| Email | múi giờ hiển thị | `app.timezone` |
| Email | IP hiển thị | `KhoaIp.hienThi(khoaIp)` |
| Email | nhãn loại | map cố định trong `EmailCanhBaoIp` ("Đăng nhập sai", "Quên mật khẩu"; trong tiêu đề là "đăng nhập", "quên mật khẩu") |
| Email | link | `app.public-url` + `/chan-ip?che-do=dang-dem&q=` + khóa IP đã mã hóa URL; không có dòng link khi `app.public-url` rỗng |
| Lịch sử | `gui_luc` | `now` của request |
| Dọn | mốc xóa | `Clock` của job trừ 1 ngày |

**Key invariants**:
- Mỗi đợt đếm của một cặp (loại, khóa IP) có nhiều nhất một dòng `canh_bao_ip_da_gui` và một lần phát sự kiện.
- Số dòng `canh_bao_ip_da_gui` có `gui_luc` trong bất kỳ 60 phút nào không vượt 10 (khóa advisory tuần tự hóa phần đếm và chèn).
- Bước cảnh báo không bao giờ đổi `so_lan_sai`, `so_yeu_cau`, `khoa_tam_den`, cột mốc, hay response của luồng chính.
- Mức, ngưỡng và cửa sổ chỉ có một nguồn (`GioiHanTheoLoai`); câu đánh dấu nhận chúng qua tham số.

**Security model**:
- Không có quyền mới; người nhận là Quản trị viên, khớp với quyền của trang `/chan-ip`.
- Email không chứa tài khoản hay email bị dò (hai bảng đếm không lưu chúng), không chứa địa chỉ người nhận khác. Link chỉ dựng từ `app.public-url` (spec 0010), không từ header, nên kẻ dò không chèn được link lạ.
- Người dò không điều khiển được số email: nhiều nhất một email mỗi IP mỗi đợt, và 10 mỗi giờ cho toàn hệ thống.
- Cảnh báo làm request thứ 15 (hoặc 8) chậm thêm một transaction nhỏ. Điều này chỉ cho biết IP đang gần ngưỡng, điều mà kẻ dò vốn đã biết; nó không lộ tài khoản nào tồn tại.
- Khóa IP xuất hiện trong log và email (dữ liệu cá nhân ở mức nhẹ, như log hiện có của 0030, 0031).

**Configuration required**: không có biến môi trường mới. Dùng lại `app.public-url` (`APP_PUBLIC_URL`, bắt buộc ở prod), `app.timezone`, cấu hình SMTP và `emailExecutor` có sẵn.

**Critical test scenarios** (integration với PostgreSQL thật và `EmailSender` giả ghi vào bộ nhớ, `MutableClock`):
- Happy path đăng nhập: hai Quản trị viên hoạt động và một bị khóa; IP A sai 14 lần thì không có thư; lần 15 thì có đúng hai thư, mỗi thư một người nhận, nội dung "15 / 20", link `.../chan-ip?che-do=dang-dem&q=...`, giờ hết đếm đúng múi giờ; lần 16 đến 19 không thêm thư. Verifies **AC-1**, **AC-3**, **AC-6**, **AC-7**
- Quên mật khẩu: 8 yêu cầu từ IP A (một email có tài khoản, một không) thì có cảnh báo `QUEN_MAT_KHAU` "8 / 10"; cùng IP sai đăng nhập 15 lần thì có thêm cảnh báo `DANG_NHAP` riêng. Verifies **AC-2**, **AC-3**
- Không cảnh báo khi lượt được hoàn: sai 14 lần, lần 15 đăng nhập đúng thì không có thư; tài khoản bị khóa trạng thái mà mật khẩu đúng thì cũng không. Verifies **AC-1**
- Đợt mới: sai tới 15 (có thư), tăng đồng hồ qua T, sai lại tới 15 thì có thư thứ hai; sai tới 20 (bị chặn, không thư mới), hết chặn, sai tới 15 thì có thư; xóa bộ đếm qua `DELETE /ip-counters/DANG_NHAP` rồi sai tới 15 thì có thư. Verifies **AC-3**, **AC-4**
- Đồng thời: hai luồng cùng ở lượt đạt mức của một IP thì có đúng một dòng lịch sử và một lần phát sự kiện; 12 IP khác nhau, mỗi IP đúng một request ở lượt chạm mức, chạy song song thì có đúng 10 dòng trong 60 phút và 2 log WARN; một IP bị bỏ được cảnh báo ở lượt sau khi đồng hồ qua 60 phút. Verifies **AC-3**, **AC-5**
- Hoàn lượt về 0: sai 15 (có thư), đăng nhập đúng 15 lần, sai lại tới 15 thì có thư thứ hai. Verifies **AC-3**
- Không mở transaction thừa: lượt 16 đến 19 của đợt đã cảnh báo không gọi `CanhBaoIpGhi` (unit test với fake); khóa `0.0.0.0` chạm mức không có thư. Verifies **AC-1**, **AC-10**
- `app.public-url` rỗng: thư vẫn gửi, không có dòng link, có đúng một WARN lúc khởi tạo. Verifies **AC-7**
- Bị chặn không gửi: dòng chèn tay `so_lan_sai` 19 với `canh_bao_luc` NULL, lượt 20 sai thì bị chặn và không có thư. Verifies **AC-4**
- Gửi hỏng: `EmailSender` giả ném lỗi cho người nhận đầu thì người thứ hai vẫn nhận, log ERROR không chứa địa chỉ; executor từ chối thì log ERROR; cả hai trường hợp `canh_bao_luc` vẫn giữ. Verifies **AC-8**
- Cô lập lỗi: thay `CanhBaoIpGhi` bằng bản ném lỗi (unit test `DangNhapService`, `QuenMatKhauService` với fake qua constructor) thì response và nhật ký kiểm toán giống hệt khi không có lỗi; integration: lỗi DB trong `xepGui` không đổi `so_lan_sai`. Verifies **AC-9**
- Không có người nhận: không có Quản trị viên hoạt động thì vẫn có dòng lịch sử và WARN. Verifies **AC-6**
- Hồi quy: toàn bộ test của 0030 đến 0034 xanh; lượt có số đếm mới dưới mức không gọi `CanhBaoIpGhi` (unit test với fake). Verifies **AC-10**
- `KhoaIp.hienThi`: `2001:db8:0:0:0:0:0:0/64` thành `2001:db8::/64`, IPv4 giữ nguyên, cùng bộ ví dụ với test `hienThiKhoaIp` của frontend. Verifies **AC-7**
- Job dọn xóa dòng cũ hơn 1 ngày, giữ dòng mới. Verifies **AC-12**
- Không có dòng nhật ký kiểm toán mới; `openapi.json` sinh lại không đổi. Verifies **AC-11**, **AC-13**

## Build plan

Tracer Bullet: một đường mỏng từ lượt đăng nhập sai tới email trong hộp thư trước, rồi làm dày luật chống lặp, trần và cô lập lỗi, cuối cùng hoàn thiện nội dung và dọn dẹp.

1. Đường mỏng đăng nhập: `V33` đầy đủ; `CauGiuLuot` đặt lại `canh_bao_luc` và trả `dem_moi`, `chua_canh_bao` (giữ constructor cũ của `KetQuaGiuLuot`, test 0009, 0030 xanh không sửa); `LuotIp` ra file riêng với `soLanMoi`, `chuaCanhBao`; `CanhBaoIpRepository.danhDau`, `ghiDaGui`; truy vấn người nhận; `CanhBaoIpService` (chưa có trần), `CanhBaoIpGhi`, sự kiện, `EmailCanhBaoIpListener`, `EmailCanhBaoIp` với tiêu đề, số lần và link; móc vào `DangNhapService.loi`. Integration test: lần 15 có thư, lần 16 không, hoàn lượt không có thư. Thử tay bằng Mailpit. Satisfies **AC-1**, **AC-3**, **AC-6**, **AC-8**
2. Làm dày luật: móc cuối `yeuCau` của `QuenMatKhauService` (`kiemTraIp` trả `LuotIp`); lọc trước bằng `chuaCanhBao` và `KHONG_RO`; `REQUIRES_NEW`; điều kiện đầy đủ của câu đánh dấu theo map hai loại; trần chung với khóa advisory và WARN; không gửi khi chặn; `try/catch` cô lập lỗi ở `CanhBaoIpService`; không mở transaction khi dưới mức; test đồng thời, đợt mới, hồi quy 0030 đến 0034. Satisfies **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-9**, **AC-10**
3. Hoàn thiện: nội dung email đầy đủ (bản chữ và HTML có escape, `KhoaIp.hienThi`, giờ theo `app.timezone`, câu hướng dẫn), log INFO, `CanhBaoIpCleanupJob`, kiểm `openapi.json` không đổi, cập nhật `README` (mục giới hạn IP) nhắc tới email cảnh báo. Satisfies **AC-7**, **AC-11**, **AC-12**, **AC-13**

## Consequences

**Positive**:
- Quản trị viên biết ngay khi một mạng sắp bị chặn và có link đi thẳng tới đúng dòng để xóa bộ đếm, khép vòng giữa 0033 (thấy) và 0034 (can thiệp).
- Không có endpoint, giao diện hay biến môi trường mới; dùng lại `EmailSender`, `emailExecutor`, `GioiHanTheoLoai`, mẫu listener của 0010.
- Chỉ lượt đầu tiên chạm mức của mỗi đợt (cộng các lượt bị trần chặn) mở transaction cảnh báo; mọi lượt khác không tốn thêm câu SQL nào ngoài phần `RETURNING` của câu giữ lượt.

**Negative / tradeoffs**:
- `CauGiuLuot` (lõi của bốn bộ đếm) phải sửa; một lỗi ở đây ảnh hưởng cả khóa tài khoản của 0009. Test của 0009, 0030, 0031 là lưới an toàn.
- Trần chung đầy thì có IP thật bị bỏ cảnh báo; Quản trị viên phải tự xem tab "Đang đếm" trong lúc bị dò rải.
- Không gửi lại: SMTP lỗi đúng lúc thì mất cảnh báo của đợt đó, chỉ còn log ERROR.
- Từ mức 75% tới ngưỡng chỉ còn 5 lượt (đăng nhập) hoặc 2 lượt (quên mật khẩu); với dò nhanh, email có thể tới sau khi IP đã bị chặn. Khi đó vẫn còn gỡ chặn của 0032.
- Ở bản demo Docker Desktop mọi người chung một IP, nên bạn tự thử sai 15 lần cũng sinh cảnh báo cho chính mình.
- Request đạt mức chậm thêm một transaction nhỏ có khóa advisory toàn cục; khi bị dò dồn, các request này xếp hàng ngắn qua khóa.

**Neutral**:
- Hai bảng đếm có thêm một cột, và `KetQuaGiuLuot`, `LuotIp` có thêm một trường.
- Thêm loại giới hạn IP thứ ba sau này phải thêm cột `canh_bao_luc`, một dòng trong map bảng của câu đánh dấu và một nhãn loại trong email.

## Follow-up

- [ ] Sau `/develop`: `/sync` ghi `auth/AGENTS.md` (hoặc root) dòng về cảnh báo IP, cập nhật Follow-up "cảnh báo chủ động" của 0033 là đã làm bởi 0035.
- [ ] Kiểm khi `/check verify`: mở link trong email lúc chưa đăng nhập thì sau đăng nhập có quay về đúng `/chan-ip?che-do=dang-dem&q=...` không. Nếu không, đó là hành vi chung của trang đăng nhập; cân nhắc qua `/architect` riêng.
- [ ] Nếu Quản trị viên muốn tắt nhận cảnh báo hoặc nhận cả khi IP bị chặn, cân nhắc cờ trên tài khoản qua `/architect` (cần migration và giao diện).
- [ ] Nếu log WARN vượt trần xuất hiện thường xuyên, cân nhắc email tóm tắt "đang bị dò từ nhiều IP" thay vì bỏ im lặng.
