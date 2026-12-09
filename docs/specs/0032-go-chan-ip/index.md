# 0032. Admin xem và gỡ sớm IP bị chặn: trang `/chan-ip` đọc thẳng hai bảng bộ đếm, gỡ là xóa dòng đang chặn

**Date**: 2026-12-09
**Status**: In Progress

## Summary

Spec này cho Quản trị viên một trang `/chan-ip` để xem các địa chỉ IP đang bị chặn đăng nhập (spec 0030) và chặn quên mật khẩu (spec 0031), kèm lúc bắt đầu chặn, lúc hết chặn và thời gian còn lại, rồi gỡ sớm từng dòng khi mạng tòa nhà bị chặn nhầm. Gỡ là xóa đúng dòng đang chặn trong bảng bộ đếm, nên người ở IP đó đăng nhập hoặc yêu cầu đặt lại mật khẩu được ngay, và mỗi lần gỡ có một dòng nhật ký kiểm toán. Không thêm bảng hay migration nào: hai endpoint mới trong phân hệ `auth` đọc và xóa trên hai bảng có sẵn. Lệnh SQL trong `README` ở lại làm đường dự phòng cho lúc chính Quản trị viên cũng bị chặn đăng nhập.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn thấy IP nào đang bị chặn, chặn loại gì và tới lúc nào, để trả lời cư dân báo "không đăng nhập được".
- Là Quản trị viên, tôi muốn gỡ sớm một IP bị chặn nhầm (mạng chung của tòa nhà) mà không cần chạy lệnh SQL.
- Là cư dân ở mạng vừa được gỡ, tôi muốn đăng nhập hoặc yêu cầu đặt lại mật khẩu được ngay, không phải chờ hết 15 hay 60 phút.
- Là người đọc nhật ký, tôi muốn biết ai đã gỡ chặn IP nào và lúc nào.

**Thuật ngữ dùng trong spec**:
- **Loại chặn**: `DANG_NHAP` (bảng `dang_nhap_sai_ip`, spec 0030, thời gian chặn 15 phút) hoặc `QUEN_MAT_KHAU` (bảng `yeu_cau_dat_lai_ip`, spec 0031, thời gian chặn 60 phút). Enum `LoaiChanIp`; cùng một chuỗi ở JSON, query `loai` và đường dẫn `{loai}`.
- **Khóa IP**: giá trị cột `khoa_ip` (spec 0030 AC-9: IPv4 nguyên dạng, IPv6 gộp `/64` viết đầy đủ như `2001:db8:1:2:0:0:0:0/64`).
- **Đang chặn**: `khoa_tam_den` lớn hơn giờ `Clock` (cùng định nghĩa với 0030, 0031).
- **Dòng chặn**: một cặp (loại chặn, khóa IP) đang chặn. Một khóa IP có thể có hai dòng chặn, mỗi loại một dòng.

**Acceptance criteria**:

- **AC-1**: `GET /api/v1/ip-blocks` trả mọi dòng chặn của cả hai bảng, mỗi phần tử có `loai`, `khoaIp`, `chanTu`, `chanDen`, `conLaiGiay`. `chanDen` là `khoa_tam_den`; `chanTu` là `chanDen` trừ thời gian chặn của loại đó (`GioiHanIpDangNhap.THOI_GIAN_CHAN` hoặc `GioiHanIpQuenMatKhau.THOI_GIAN_CHAN`); `conLaiGiay` là `KhoaTamDangNhap.retryAfter(now, chanDen)` (số nguyên giây làm tròn lên, nhỏ nhất 1). Dòng chỉ đang đếm (`khoa_tam_den` `NULL`) hoặc đã hết chặn (`khoa_tam_den <= now`) không xuất hiện. Một khóa IP bị chặn cả hai loại cho hai phần tử.
- **AC-2**: Danh sách phân trang theo spec 0001 (`page` từ 1, `size` mặc định 20, tối đa 100, `data` là `PageResponse`), dựng bằng `TrangYeuCau` như `TaiKhoanTraCuuService`. Danh sách trắng của `sort` chỉ có `chanDen`; mặc định `chanDen,desc`. Thứ tự phụ cố định để phân trang ổn định (nằm trong `ChanIpQuery`, `TrangYeuCau` không làm việc này): `khoa_ip` tăng dần theo thứ tự chữ (nên `10.0.0.10` đứng trước `10.0.0.2`; chỉ cần ổn định, không sắp theo số), rồi `loai` (`DANG_NHAP` trước `QUEN_MAT_KHAU`). Tham số phân trang hoặc `sort` sai trả 400 `VALIDATION_FAILED`. Response có `Cache-Control: no-store` (dữ liệu cá nhân, như `TaiKhoanController.khongLuu`).
- **AC-3**: Lọc và tìm (lỗi của `page`, `size`, `sort`, `loai`, `q` gom chung vào một 400):
  - `loai` (tùy chọn) là `DANG_NHAP` hoặc `QUEN_MAT_KHAU` thì chỉ trả dòng của loại đó; giá trị khác trả 400 `VALIDATION_FAILED` (field `loai`).
  - `q` (tùy chọn, bỏ khoảng trắng hai đầu, tối đa 100 ký tự, dài hơn trả 400 field `q`). `KhoaIp.neuLaIp(q)` bỏ một đuôi `/64` nếu có (để dán đúng giá trị đang hiện trên bảng, như `2001:db8:1:2::/64`, vẫn tìm ra), rồi coi chuỗi là IP đầy đủ khi nó có dấu `:` hoặc khớp `^\d{1,3}(\.\d{1,3}){3}$`, và đọc bằng cùng hàm phân tích của `KhoaIp.tu` (bỏ zone `%...`, `InetAddress.ofLiteral`). Đọc được thì đổi thành khóa IP và so khớp đúng `khoa_ip`; nhờ vậy dán `2001:db8:1:2::abcd` tìm ra dòng `2001:db8:1:2:0:0:0:0/64`. Đọc không được (kể cả `999.1.1.1`, hay `010.1.1.1` nếu JDK từ chối) thì tìm chuỗi con không phân biệt hoa thường trong `khoa_ip`, không bao giờ trả 400 vì nội dung `q`. Chuỗi chỉ có số như `203` là tìm chuỗi con, không bị coi là IP rút gọn. Mẫu tìm thoát `%`, `_`, `\` bằng hàm `thoat` của `TaiKhoanQuery` (đưa ra dùng chung trong `auth.repository`), câu SQL viết `ESCAPE '\\'` trong chuỗi Java như `TaiKhoanQuery`.
- **AC-4**: `DELETE /api/v1/ip-blocks/{loai}?khoaIp=...` khi dòng đang chặn: xóa đúng dòng đó trong bảng của loại đó bằng một câu `DELETE ... WHERE khoa_ip = :khoa AND khoa_tam_den > :now RETURNING khoa_tam_den`, trả 200 với `data` `{ "daGo": true }` và `message` "Gỡ chặn IP thành công". Ngay sau đó, từ khóa IP đó: với `DANG_NHAP`, đăng nhập đúng thì thành công và đăng nhập sai trả 401 (bộ đếm IP bắt đầu lại từ 1); với `QUEN_MAT_KHAU`, yêu cầu đặt lại mật khẩu trả 200 và luồng 0010 chạy. Dòng của loại còn lại (nếu có) không đổi.
- **AC-5**: `DELETE` khi không có dòng đang chặn cho cặp đó (không có dòng, dòng chỉ đang đếm, hoặc đã hết chặn): trả 200 với `data` `{ "daGo": false }` và `message` "IP này không còn bị chặn". Không xóa gì (dòng đang đếm giữ nguyên bộ đếm), không ghi nhật ký kiểm toán, không ghi log INFO.
- **AC-6**: `DELETE` kiểm đầu vào trước mọi câu SQL, gom lỗi theo thứ tự `loai` rồi `khoaIp` và ném bằng `TaiKhoanLoi.duLieuKhongHopLe`: `{loai}` (nhận dạng `String` để lỗi đi đúng vỏ `VALIDATION_FAILED`, không phải lỗi đổi kiểu của Spring) khác `DANG_NHAP`, `QUEN_MAT_KHAU` trả 400 `VALIDATION_FAILED` (field `loai`). `khoaIp` không được cắt khoảng trắng; thiếu hoặc rỗng, rồi dài quá 45 ký tự (kiểm trước regex), rồi không khớp trọn chuỗi regex của CHECK `^([0-9]{1,3}(\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$` (nên chữ hex viết hoa hay có khoảng trắng là sai) trả 400 `VALIDATION_FAILED` (field `khoaIp`, mỗi field một lỗi). Hai field cùng sai thì `errors` có cả hai theo thứ tự trên.
- **AC-7**: Cả hai endpoint mang `@ChoPhep({ QUAN_TRI_VIEN })`. Mọi vai trò khác (kể cả `BAN_QUAN_LY`) nhận 403 `FORBIDDEN`, chưa đăng nhập nhận 401 `UNAUTHENTICATED`, theo vỏ bọc lỗi của spec 0001; `DELETE` bị từ chối không xóa gì và không ghi nhật ký. `PhanQuyenCoverageTest` vẫn xanh.
- **AC-8**: Nhật ký kiểm toán (spec 0007): mỗi lần gỡ có tác dụng (AC-4) ghi đúng một dòng qua `NhatKyService.ghi`, tức là sau khi transaction của câu `DELETE` commit, trong transaction riêng; ghi nhật ký lỗi thì chỉ được log (hành vi sẵn có của `NhatKyService`, như `MoKhoaDangNhapService`), không làm hỏng lần gỡ. Loại `AUTH_GO_CHAN_IP_DANG_NHAP` (nhãn "Gỡ chặn đăng nhập cho một địa chỉ IP") hoặc `AUTH_GO_CHAN_IP_DAT_LAI_MAT_KHAU` (nhãn "Gỡ chặn yêu cầu đặt lại mật khẩu cho một địa chỉ IP"), `maNguoiThucHien` là mã của Quản trị viên, đối tượng `DoiTuongTacDong.diaChiIp()`, chi tiết `ChiTietChanIp { khoaIp, chanDen }` với `chanDen` là `khoa_tam_den` vừa bị xóa (đọc từ `RETURNING`). Cột `dia_chi_ip` là IP của Quản trị viên, do `NguCanhYeuCauWeb` ghi như mọi dòng. Khóa IP đã gỡ chỉ nằm trong chi tiết, vì mã đối tượng (`^[A-Za-z0-9-]+$`) không chứa được `:`, `.`, `/`; nên không lọc được nhật ký theo IP đã gỡ (giới hạn đã biết, như dòng chặn của 0030). Trang `/nhat-ky` hiện đúng hai nhãn mới và có chúng trong bộ lọc; danh sách loại lấy từ endpoint `action-types`, nên frontend không cần sửa.
- **AC-9**: Log ứng dụng mức INFO khi gỡ có tác dụng: `Gỡ chặn IP: loai=<loai>, khoaIp=<khoaIp>, maNguoiThucHien=<ma>`. Giá trị `q` của danh sách không được log.
- **AC-10**: Gỡ song song: hai request `DELETE` cùng một dòng đang chặn chạy đồng thời thì đúng một request nhận `daGo: true`, request kia nhận `daGo: false`, và có đúng một dòng nhật ký. `DELETE` chờ khóa dòng của câu giữ lượt (`FOR NO KEY UPDATE`) rồi kiểm lại điều kiện đang chặn. Gỡ đúng lúc luồng đăng nhập đang hoàn lượt đặt chặn (0030 AC-3) thì câu hoàn lượt không tìm thấy dòng và không làm gì; lần giữ lượt kế tiếp tạo dòng mới với bộ đếm 1. Ca hiếm chấp nhận được, không phải lỗi: `DELETE` chen đúng giữa câu `INSERT ... ON CONFLICT DO NOTHING` và câu giữ lượt của một request thì câu giữ lượt không thấy dòng, request đó được coi là `LuotThuong` và không được đếm (cùng khe hở với job dọn, đã chấp nhận ở 0031 AC-4).
- **AC-11**: Ma trận `frontend/src/lib/phan-quyen/muc-chuc-nang.ts` có mục `{ href: "/chan-ip", label: "IP bị chặn", vaiTro: ["QUAN_TRI_VIEN"], sanSang: true, moTa: "Xem và gỡ sớm địa chỉ IP bị chặn đăng nhập hoặc quên mật khẩu", icon: ShieldBan }`, đặt ngay sau mục `/tai-khoan`. Quản trị viên thấy mục ở menu và trang Tổng quan; vai trò khác không thấy mục và mở thẳng `/chan-ip` thì bị chặn trang theo spec 0006.
- **AC-12**: Trang `/chan-ip` hiện bảng với các cột: IP, Loại chặn ("Đăng nhập" hoặc "Quên mật khẩu"), Bị chặn từ, Hết chặn lúc (hai cột giờ qua `formatNgayGio`), Còn lại ("{m} phút", `m = ceil(conLaiGiay / 60)`, nhỏ nhất 1), và nút Gỡ chặn. Cột IP hiện IPv4 nguyên dạng và IPv6 rút gọn theo RFC 5952 (`2001:db8:1:2:0:0:0:0/64` thành `2001:db8:1:2::/64`, `0:0:0:0:0:0:0:0/64` thành `::/64`) kèm chữ phụ "cả dải /64"; API vẫn gửi và nhận khóa IP gốc. Luật rút gọn (`hienThiKhoaIp`): khóa lưu là 8 nhóm chữ thường không số 0 đầu, cộng `/64`; thay dãy nhóm `0` liên tiếp dài nhất (ít nhất 2 nhóm, bằng nhau thì lấy dãy đầu) bằng `::`, không rút một nhóm đơn. Ví dụ bắt buộc có trong test: `0:0:0:0:0:0:0:0/64` thành `::/64`; `1:0:0:0:0:0:0:0/64` thành `1::/64`; `2001:0:0:2:0:0:0:0/64` thành `2001:0:0:2::/64`; `2001:db8:1:2:0:0:0:0/64` thành `2001:db8:1:2::/64`. Bộ lọc loại (Tất cả, Đăng nhập, Quên mật khẩu) và ô tìm "Tìm theo IP" nằm trên bảng, ghi vào URL như trang `/tai-khoan` (`useCapNhatUrl`, `parseTableParams`); giá trị `loai` lạ trên URL bị bỏ qua (coi như Tất cả). Tiêu đề cột "Hết chặn lúc" bấm được để đổi `sort=chanDen,asc|desc` trên URL; các cột khác không sắp xếp. Có phân trang; trang hiện tại trả `items` rỗng mà `totalItems` lớn hơn 0 (ví dụ vừa gỡ dòng cuối của trang cuối) thì chuyển về trang cuối hợp lệ. "Còn lại" tính theo lần tải gần nhất nên có thể cũ vài phút tới lần tải sau; chấp nhận. Trạng thái: đang tải (skeleton), rỗng ("Không có IP nào đang bị chặn." hoặc, khi có bộ lọc, "Không có IP nào khớp bộ lọc."), lỗi (`Alert` kèm nút "Thử lại").
- **AC-13**: Bấm Gỡ chặn mở `AlertDialog` "Gỡ chặn IP?" nêu IP (dạng hiển thị), loại chặn và giờ hết chặn, với hai nút "Gỡ chặn" và "Hủy". Xác nhận thì gọi `DELETE` với khóa IP gốc; trong lúc gọi, nút xác nhận vô hiệu hóa và có spinner. `daGo: true` thì toast "Đã gỡ chặn {IP}"; `daGo: false` thì toast "IP này không còn bị chặn". Cả hai trường hợp đóng hộp thoại và invalidate query danh sách. Lỗi (`ApiError`) hiện trong hộp thoại qua `messageFor`, hộp thoại giữ mở. Danh sách tải lại khi quay lại tab (mặc định của TanStack Query) và có nút "Tải lại"; không tự tải lại theo chu kỳ.
- **AC-14**: Trang đạt WCAG AA: dùng hết bằng bàn phím; nút Gỡ chặn của mỗi dòng có tên đọc được gồm IP và loại ("Gỡ chặn đăng nhập cho 203.0.113.7"); ô tìm và bộ lọc có nhãn; hộp thoại giữ focus bên trong; đóng bằng Hủy hoặc Esc thì trả focus về nút đã mở nó, gỡ xong (dòng có thể đã biến mất) thì đưa focus về ô "Tìm theo IP"; focus nhìn thấy được. Khóa React của mỗi dòng là `loai|khoaIp`.
- **AC-15**: OpenAPI: `operationId` `danhSachChanIp` và `goChanIp`, mô tả tham số (`khoaIp` là khóa IP gốc; `loai` ở cả query lẫn path mang `@Schema(implementation = LoaiChanIp.class)` để `schema.d.ts` có kiểu enum dù controller nhận `String`), mô tả rằng `DELETE` trả 200 cả khi không còn chặn. Sinh lại `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts`.
- **AC-16**: `README` (phần chạy bản demo, chỗ lệnh gỡ của 0030 AC-19 và 0031 AC-15) ghi trang `/chan-ip` là cách gỡ chính, và giữ hai lệnh SQL làm đường dự phòng cho lúc chính Quản trị viên bị chặn đăng nhập (ở Docker Desktop mọi người chung một IP). Câu "Không thêm endpoint hay cấu hình nào cho việc này" ở 0030 AC-19 và 0031 AC-15 được ghi chú là spec 0032 đã thêm trang.

## Decision

**Chosen option**: Option 1: hai endpoint trong `auth` đọc và xóa trực tiếp trên hai bảng bộ đếm có sẵn, trang riêng `/chan-ip` chỉ cho Quản trị viên.

Danh sách gộp hai bảng bằng `UNION ALL`, chỉ lấy dòng đang chặn; gỡ là một câu `DELETE ... RETURNING` có điều kiện "đang chặn" cho đúng một loại, ghi nhật ký kiểm toán qua `NhatKyService` sau khi commit.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch**: không đổi schema, không có migration. Tính năng chỉ đọc và xóa trên hai bảng có sẵn:

| Bảng (có sẵn) | Cột dùng | Ghi chú |
|---|---|---|
| `dang_nhap_sai_ip` (V31, spec 0030) | `khoa_ip` (PK, VARCHAR(45)), `khoa_tam_den` (TIMESTAMPTZ NULL) | Loại `DANG_NHAP`, T = 15 phút |
| `yeu_cau_dat_lai_ip` (V32, spec 0031) | `khoa_ip` (PK, VARCHAR(45)), `khoa_tam_den` (TIMESTAMPTZ NULL) | Loại `QUEN_MAT_KHAU`, T = 60 phút |

Không thêm index: hai bảng được job dọn hằng ngày, số dòng đang chặn rất nhỏ, quét cả bảng vẫn rẻ. Ai gỡ và lúc nào nằm ở `nhat_ky_he_thong`, không lưu trên dòng (dòng bị xóa). Hai loại nhật ký mới không cần migration (giống 0030, 0031).

**Truy vấn danh sách** (hình dạng; `ChanIpQuery`, JdbcClient):

```sql
SELECT loai, khoa_ip, khoa_tam_den FROM (
  SELECT 'DANG_NHAP' AS loai, khoa_ip, khoa_tam_den FROM dang_nhap_sai_ip
  UNION ALL
  SELECT 'QUEN_MAT_KHAU', khoa_ip, khoa_tam_den FROM yeu_cau_dat_lai_ip
) c
WHERE c.khoa_tam_den > CAST(:now AS timestamptz)
  [AND c.loai = :loai] [AND c.khoa_ip = :khoaChinhXac | AND c.khoa_ip ILIKE :mau ESCAPE '\']
ORDER BY c.khoa_tam_den {DESC|ASC}, c.khoa_ip ASC, c.loai ASC   -- khoa_ip theo thứ tự chữ
LIMIT :size OFFSET :offset
```

Câu đếm dùng cùng phần `FROM` và `WHERE`. Giống `TaiKhoanTraCuuService`: chỉ chạy câu trang khi `offset < tong`.

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `auth.dto` | `LoaiChanIp` (enum `DANG_NHAP`, `QUEN_MAT_KHAU`) | Đọc từ chuỗi, trả `null` nếu sai để service gom lỗi field |
| `auth.dto` | `ChanIpResponse(LoaiChanIp loai, String khoaIp, Instant chanTu, Instant chanDen, long conLaiGiay)` | Phần tử danh sách (AC-1) |
| `auth.dto` | `GoChanIpResponse(boolean daGo)` | Kết quả gỡ (AC-4, AC-5) |
| `auth.repository` | `ChanIpQuery` | `dem(BoLocChanIp, now)`, `danhSach(BoLocChanIp, TrangYeuCau, now)` (câu ở trên) |
| `auth.repository` | `GioiHanIpRepository`, `GioiHanIpQuenMatKhauRepository` | Thêm `goChan(String khoaIp, Instant now) -> Optional<Instant>`: `DELETE FROM <bảng> WHERE khoa_ip = :khoa AND khoa_tam_den > :now RETURNING khoa_tam_den` |
| `auth.service` | `KhoaIp` | Thêm `Optional<String> neuLaIp(String)`: bỏ đuôi `/64`, trả khóa IP khi chuỗi là IP đầy đủ theo AC-3, rỗng nếu không (không log WARN); dùng chung hàm phân tích với `tu`. `tu` giữ hành vi cũ |
| `auth.repository` | hàm `thoat` của `TaiKhoanQuery` | Đưa ra thành hàm dùng chung (ví dụ `MauTimKiem.thoat`) để `ChanIpQuery` dùng lại |
| `auth.service` | `ChanIpTraCuuService` | `danhSach(page, size, sort, loai, q)`: kiểm tham số, dựng bộ lọc, tính `chanTu`, `conLaiGiay` (AC-1 tới AC-3) |
| `auth.service` | `GoChanIpService` | `go(NguoiQuanLy, String loai, String khoaIp)`, `@Transactional`: kiểm đầu vào (AC-6), lấy `now` một lần từ `Clock`, gọi `goChan` của đúng repository, có tác dụng thì ghi nhật ký (sau commit, qua `NhatKyService`) và log (AC-4, AC-5, AC-8, AC-9) |
| `auth.controller` | `ChanIpController` (`/api/v1/ip-blocks`) | `GET` (kèm `Cache-Control: no-store`) và `DELETE /{loai}`, `@ChoPhep({ QUAN_TRI_VIEN })` (AC-2, AC-7, AC-15) |
| `nhatky.dto` | `LoaiThaoTac` | `AUTH_GO_CHAN_IP_DANG_NHAP`, `AUTH_GO_CHAN_IP_DAT_LAI_MAT_KHAU` (AC-8) |
| frontend | `src/lib/chan-ip.ts` | Nhãn loại, `hienThiKhoaIp(khoaIp)` rút gọn IPv6 (AC-12) |
| frontend | `src/app/(app)/chan-ip/page.tsx`, `chan-ip-view.tsx`, `go-chan-ip-dialog.tsx` | Trang, bảng, bộ lọc, hộp thoại (AC-12 tới AC-14) |
| frontend | `muc-chuc-nang.ts` | Mục `/chan-ip` (AC-11) |
| gốc repo | `README` | AC-16 |

`ChiTietChanIp` có sẵn (spec 0030) được dùng lại cho chi tiết nhật ký gỡ.

**State transitions** (một dòng chặn, nhìn từ tính năng này; các chuyển khác thuộc 0030, 0031):

```
Đang chặn  ──Quản trị viên gỡ──▶ Không có dòng (lượt kế tiếp tạo dòng mới, bộ đếm 1)
Đang chặn  ──tới khoa_tam_den──▶ Hết chặn (không còn trong danh sách; gỡ trả daGo false)
Đang đếm / Hết chặn / Không có dòng  ──Quản trị viên gỡ──▶ không đổi (daGo false)
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/ip-blocks` | GET | `page`, `size`, `sort` (`chanDen,asc\|desc`), `loai` (opt, `DANG_NHAP\|QUEN_MAT_KHAU`), `q` (opt, tối đa 100) | `PageResponse<ChanIpResponse>` | `@ChoPhep({ QUAN_TRI_VIEN })` | 400 `VALIDATION_FAILED`, 401 `UNAUTHENTICATED`, 403 `FORBIDDEN` |
| `/api/v1/ip-blocks/{loai}` | DELETE | `loai` (path, req), `khoaIp` (query, req, khóa IP gốc) | `GoChanIpResponse { daGo }` | `@ChoPhep({ QUAN_TRI_VIEN })` | 400 `VALIDATION_FAILED`, 401, 403 |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Danh sách | giờ hiện tại `now` | bean `Clock`, lấy một lần mỗi request |
| Danh sách | `loai` | hằng chuỗi trong nhánh `UNION ALL` của bảng tương ứng |
| Danh sách | `khoaIp` | cột `khoa_ip` |
| Danh sách | `chanDen` | cột `khoa_tam_den` |
| Danh sách | `chanTu` | `chanDen` trừ `GioiHanIpDangNhap.THOI_GIAN_CHAN` hoặc `GioiHanIpQuenMatKhau.THOI_GIAN_CHAN` (lượt đặt chặn luôn đặt `khoa_tam_den = now + T`, 0030 AC-1, 0031 AC-1) |
| Danh sách | `conLaiGiay` | `KhoaTamDangNhap.retryAfter(now, chanDen)` |
| Danh sách | khóa so khớp đúng khi `q` là IP | `KhoaIp.neuLaIp(q)` (AC-3) |
| Gỡ | giờ hiện tại `now` | `Instant.now(clock)`, lấy một lần trong `GoChanIpService.go` và truyền vào `goChan` |
| Gỡ | bảng cần xóa | `{loai}` qua `LoaiChanIp` |
| Gỡ | `daGo` | `RETURNING khoa_tam_den` có dòng hay không |
| Gỡ | `chanDen` trong chi tiết nhật ký | `RETURNING khoa_tam_den` |
| Gỡ | `maNguoiThucHien` | `NguoiQuanLy.tu(authentication).maNguoiDung()` |
| Gỡ | `dia_chi_ip` của dòng nhật ký | `NguCanhYeuCauWeb` (IP người gọi, spec 0030) |
| Trang | "Còn lại" theo phút | `ceil(conLaiGiay / 60)`, nhỏ nhất 1 |
| Trang | IP hiển thị | `hienThiKhoaIp(khoaIp)`; API nhận lại `khoaIp` gốc, không nhận dạng hiển thị |
| Trang | nhãn loại | `chan-ip.ts` (frontend), theo `loai` |
| Trang `/nhat-ky` | nhãn hai loại mới | `LoaiThaoTac.nhan()`, theo đường trang đang lấy nhãn |

**Key invariants**:
- Gỡ chỉ xóa dòng đang chặn, và chỉ ở bảng của loại được chỉ định; điều kiện "đang chặn" nằm trong chính câu `DELETE`, không đọc rồi mới xóa.
- Mỗi lần gỡ có tác dụng ghi đúng một dòng nhật ký (sau commit; nếu chính việc ghi lỗi thì chỉ còn log ERROR của `NhatKyService`); lần không có tác dụng không có dòng nào.
- Danh sách không bao giờ trả dòng đang đếm hoặc đã hết chặn.
- Không đổi luật đếm của 0030, 0031: sau khi gỡ, lượt kế tiếp đi theo đúng câu giữ lượt có sẵn.

**Security model**:
- Chỉ `QUAN_TRI_VIEN`. Khóa IP không gắn với tòa nhà nên không đi qua `PhamViTruyCapService`; Ban quản lý (giới hạn theo tòa) không được dùng.
- Gỡ chặn là tắt một lớp bảo vệ cho một mạng, nên luôn có nhật ký với người thực hiện và IP của họ.
- Khóa IP là dữ liệu cá nhân ở mức nhẹ. Trang và API `/chan-ip` chỉ Quản trị viên thấy, response không được lưu cache. Riêng dòng nhật ký gỡ chặn (khóa IP, mã và IP của Quản trị viên) hiện cho mọi vai trò xem được `/nhat-ky` (Quản trị viên, Ban quản lý, Ban quản trị), giống dòng chặn IP của 0030, 0031; chấp nhận, không lọc riêng hai loại này. `q` không được log; `khoaIp` được log vì regex của AC-6 giới hạn ký tự.
- Rủi ro chấp nhận: Quản trị viên gỡ nhầm IP của kẻ dò thì kẻ đó có thêm một lượt 20 (hoặc 10) lần; khóa theo tài khoản của 0009 vẫn còn nguyên.

**Configuration required**: không có biến môi trường hay cấu hình mới.

**Critical test scenarios**:
- Happy path đăng nhập: IP A sai 20 lần (bị chặn), Quản trị viên thấy dòng `DANG_NHAP` với `chanTu`, `chanDen`, `conLaiGiay` 900, gỡ nhận `daGo: true`, IP A đăng nhập đúng thành công ngay, có một dòng `AUTH_GO_CHAN_IP_DANG_NHAP` đúng người và chi tiết. Verifies **AC-1**, **AC-4**, **AC-8**
- Happy path quên mật khẩu: IP A gửi 10 yêu cầu (bị chặn), gỡ loại `QUEN_MAT_KHAU`, yêu cầu tiếp theo trả 200 và gửi email; dòng `DANG_NHAP` của cùng IP (nếu có) vẫn còn. Verifies **AC-4**
- Lọc danh sách: dòng đang đếm và dòng hết chặn (tăng `MutableClock`) không hiện; lọc `loai`; `q` là IPv6 trong cùng `/64` tìm ra dòng; `q=2001:db8:1:2::/64` (dạng hiển thị) tìm ra dòng; `q=fe80::1%eth0` so khớp đúng; `q=203`, `q=999.1.1.1`, `q=010.1.1.1` không trả 400 (tìm chuỗi con nếu không đọc được); `q` chứa `%` hoặc `_` được thoát; `sort=khoaIp` trả 400; 25 dòng chia 2 trang ổn định; response có `Cache-Control: no-store`. Verifies **AC-1**, **AC-2**, **AC-3**
- Không có tác dụng: gỡ dòng đang đếm (bộ đếm giữ nguyên), gỡ dòng hết chặn, gỡ khóa không có: đều 200 `daGo: false`, không có dòng nhật ký. Verifies **AC-5**
- Đầu vào sai: `loai=ABC`, `khoaIp` thiếu, `khoaIp` 46 ký tự, `khoaIp` có hex viết hoa, `khoaIp` có khoảng trắng hai đầu: 400 đúng field; `loai` và `khoaIp` cùng sai cho hai lỗi theo thứ tự `loai`, `khoaIp`. Lưu ý: `2001:db8::/64` khớp regex (chỉ kiểm ký tự) nên không bị 400 mà trả `daGo: false`. Verifies **AC-5**, **AC-6**
- Phân quyền: `BAN_QUAN_LY`, `KE_TOAN`, `CU_DAN` nhận 403 cho cả hai endpoint, không đăng nhập nhận 401, dòng chặn vẫn còn sau `DELETE` bị từ chối. Verifies **AC-7**
- Song song: hai `DELETE` đồng thời cùng một dòng cho đúng một `daGo: true` và một dòng nhật ký. Verifies **AC-10**
- Frontend: Vitest cho `hienThiKhoaIp` (IPv4 và bốn ví dụ IPv6 của AC-12); view hiện bảng, trạng thái rỗng, lỗi; `loai` lạ trên URL bị bỏ qua; bấm tiêu đề "Hết chặn lúc" đổi `sort`; trang rỗng sau khi gỡ dòng cuối chuyển về trang cuối hợp lệ; hộp thoại xác nhận gọi `DELETE` với khóa gốc, toast theo `daGo`, focus về ô tìm sau khi gỡ; tên nút gỡ có IP và loại; mục ma trận chỉ cho `QUAN_TRI_VIEN`. Verifies **AC-11**, **AC-12**, **AC-13**, **AC-14**

## Build plan

Tracer Bullet: đường mỏng chạy thật từ hai bảng tới màn hình trước (xem danh sách), rồi nối đường gỡ xuyên suốt, rồi làm dày bộ lọc và các ca biên, cuối cùng khóa lại tài liệu.

1. Đường mỏng xem: `LoaiChanIp`, `ChanIpResponse`, `ChanIpQuery` (chỉ điều kiện đang chặn, sắp xếp mặc định, phân trang), `ChanIpTraCuuService`, `GET /api/v1/ip-blocks` với `@ChoPhep({ QUAN_TRI_VIEN })`, sinh lại kiểu API, mục ma trận `/chan-ip`, trang với bảng (IP hiện khóa gốc trước), trạng thái tải, rỗng, lỗi. Integration test: IP bị chặn hiện ra, dòng đang đếm không hiện, vai trò khác 403. Satisfies **AC-1**, **AC-2**, **AC-7**, **AC-11**
2. Đường gỡ xuyên suốt: `goChan` ở hai repository, `GoChanIpService` (transaction, nhật ký, log), `DELETE /api/v1/ip-blocks/{loai}`, hai `LoaiThaoTac` mới (nhãn và bộ lọc ở `/nhat-ky`), `GoChanIpResponse`, hộp thoại xác nhận, toast, invalidate. Integration test: gỡ rồi đăng nhập hoặc yêu cầu đặt lại được ngay; gỡ không tác dụng trả `daGo: false` không ghi nhật ký. Satisfies **AC-4**, **AC-5**, **AC-8**, **AC-9**, **AC-13**
3. Làm dày: bộ lọc `loai`, `q` với `KhoaIp.neuLaIp` và tìm chuỗi con có thoát ký tự, danh sách trắng `sort`, kiểm đầu vào của `DELETE`, ca song song, `hienThiKhoaIp` và cột "cả dải /64", bộ lọc và ô tìm trên URL, phân trang ở giao diện. Satisfies **AC-2**, **AC-3**, **AC-6**, **AC-10**, **AC-12**
4. Khóa lại: mô tả OpenAPI, sinh lại `openapi.json` và `schema.d.ts`, kiểm bàn phím và tên đọc được của nút, `README` (trang là cách chính, SQL dự phòng), ghi chú ở 0030 AC-19 và 0031 AC-15. Satisfies **AC-14**, **AC-15**, **AC-16**

## Consequences

**Positive**:
- Gỡ chặn nhầm cho một mạng tòa nhà mất vài giây, không cần quyền vào database hay biết SQL.
- Mỗi lần gỡ có người chịu trách nhiệm trong nhật ký (trừ khi chính việc ghi nhật ký lỗi, khi đó còn log ERROR); lệnh SQL trong `README` không để lại dấu vết nào.
- Gỡ từng loại riêng và chỉ dòng đang chặn, nên không xóa nhầm bộ đếm của IP khác hay loại chặn khác (lệnh SQL cũ xóa cả bảng).
- Không có migration, không thư viện mới; dùng lại `TrangYeuCau`, `KhoaIp`, `ChiTietChanIp`, `KhoaTamDangNhap.retryAfter` và bộ thành phần bảng của `/tai-khoan`.

**Negative / tradeoffs**:
- Khi chính IP của Quản trị viên bị chặn đăng nhập (thường gặp ở bản demo Docker Desktop, nơi mọi người chung một IP) mà Quản trị viên chưa đăng nhập sẵn, họ không vào được trang; phải chờ 15 phút hoặc chạy lệnh SQL dự phòng. Quản trị viên đang có phiên thì vẫn dùng trang và tự gỡ được IP của mình, vì chỉ đăng nhập bị giới hạn.
- Nhật ký không ghi cùng transaction với lần gỡ (`NhatKyService` ghi sau commit và nuốt lỗi); muốn bảo đảm chặt hơn phải đổi `NhatKyService` cho cả hệ thống, ngoài phạm vi spec này.
- Không lọc được nhật ký theo IP đã gỡ (IP chỉ nằm trong chi tiết), và dòng nhật ký gỡ hiện cho cả Ban quản lý, Ban quản trị.
- Danh sách không cho thấy mạng nào sắp bị chặn (chỉ dòng đang chặn), nên Quản trị viên chỉ phản ứng sau khi đã chặn.
- Hai bảng gộp bằng `UNION ALL` trong một query riêng: nếu sau này thêm loại chặn thứ ba theo IP, phải sửa query, enum và frontend.
- `chanTu` là giá trị suy ra từ hằng thời gian chặn; nếu sau này đổi `THOI_GIAN_CHAN` khi đang có dòng chặn, `chanTu` của các dòng cũ sẽ lệch tới khi chúng hết hạn.
- Gỡ nhầm IP của kẻ dò cho họ thêm một lượt; không có nút hoàn tác.

**Neutral**:
- `DELETE` trả 200 cả khi không còn gì để gỡ, theo mẫu `DELETE /accounts/{ma}/login-lock` của 0009.
- Loại chặn dùng cùng mã `DANG_NHAP`, `QUEN_MAT_KHAU` ở JSON, query và đường dẫn, giống cách `/roles/{vaiTro}` đặt mã vai trò trong đường dẫn.

## Follow-up

- [ ] Sau `/develop`: `/sync` ghi chú ở 0030 (AC-19, Negative về gỡ bằng SQL, dòng Follow-up "Admin xem và gỡ sớm IP") và 0031 (AC-15, dòng Follow-up về mục Deferred) rằng spec 0032 đã làm.
- [ ] Nếu Quản trị viên cần biết mạng nào sắp bị chặn, cân nhắc thêm chế độ xem IP đang đếm (đã cân nhắc và để ngoài phạm vi ở spec này).
- [ ] Nếu bản demo Docker Desktop hay tự chặn chính Quản trị viên, cân nhắc một cách gỡ không cần đăng nhập (ví dụ lệnh quản trị chạy trong container); cần qua `/architect`.
