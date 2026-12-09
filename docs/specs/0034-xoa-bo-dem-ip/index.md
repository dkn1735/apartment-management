# 0034. Xóa bộ đếm IP đang đếm: `DELETE /api/v1/ip-counters/{loai}` xóa đúng dòng đang đếm, có nhật ký

**Date**: 2026-12-10
**Status**: Accepted

## Summary

Spec này cho Quản trị viên xóa sớm bộ đếm của một IP trong tab "Đang đếm" trên `/chan-ip` (spec 0033). Dùng khi biết đó là mạng tin cậy, ví dụ mạng chung của tòa nhà, đang dồn lần sai và sắp bị chặn. Mỗi lần xóa chỉ tác động tới một dòng (một loại cộng một IP), và chỉ khi dòng đó thật sự đang đếm. Lần thử kế tiếp từ IP đó sẽ đếm lại từ 1. Mỗi lần xóa có tác dụng ghi một dòng nhật ký kiểm toán. Nếu dòng vừa bị chặn hoặc vừa hết đếm đúng lúc bấm, API trả lý do cụ thể và không xóa gì. Không có migration, không bắt nhập lý do, không giới hạn số lần xóa (giống gỡ chặn của 0032).

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn xóa bộ đếm của một mạng tin cậy đang sắp chạm ngưỡng, để cư dân ở mạng đó không bị chặn rồi mới được gỡ.
- Là Quản trị viên, tôi muốn biết rõ khi việc xóa không có tác dụng vì IP vừa bị chặn, để chuyển ngay sang gỡ chặn.
- Là người đọc nhật ký, tôi muốn biết ai đã xóa bộ đếm của IP nào, lúc đó bộ đếm ở mức bao nhiêu.

**Thuật ngữ dùng trong spec**: dùng lại **Loại**, **Cửa sổ trượt**, **Đang đếm** của spec 0033 và **Khóa IP**, **Đang chặn** của spec 0032. Nhắc lại điều kiện "đang đếm" của một dòng: bộ đếm lớn hơn 0, cột mốc lớn hơn `now − T` (so sánh nghiêm ngặt như `CauGiuLuot`), và không đang chặn (`khoa_tam_den IS NULL OR khoa_tam_den <= now`). `now` lấy từ `Clock`.

**Acceptance criteria**:

- **AC-1**: `DELETE /api/v1/ip-counters/{loai}?khoaIp=...` khi dòng của cặp (loại, khóa IP) đang đếm: xóa đúng dòng đó trong bảng của loại đó bằng một câu `DELETE ... WHERE khoa_ip = :khoa AND <bộ đếm> > 0 AND <cột mốc> > :moc AND (khoa_tam_den IS NULL OR khoa_tam_den <= :now) RETURNING <bộ đếm>, <cột mốc>`, với `moc = now − T` của loại đó (`GioiHanTheoLoai.thoiGian`). Trả 200, `data` là `{ "ketQua": "DA_XOA" }`, `message` là "Đã xóa bộ đếm của IP". Dòng của loại còn lại (nếu có) giữ nguyên.
- **AC-2**: Sau khi xóa, lượt kế tiếp từ khóa IP đó đi theo đúng câu giữ lượt có sẵn và đếm lại từ 1. Với `DANG_NHAP`: đăng nhập sai trả 401 như cũ, và phải sai đủ N = 20 lần nữa mới bị chặn. Với `QUEN_MAT_KHAU`: phải gửi đủ N = 10 yêu cầu nữa mới bị chặn. Luật đếm, ngưỡng và cửa sổ của 0030, 0031 giữ nguyên. Khóa tạm theo tài khoản (0009) không bị đụng tới.
- **AC-3**: Khi câu `DELETE` không xóa được dòng nào, service đọc lại dòng trong cùng transaction rồi trả 200, không xóa gì, không ghi nhật ký kiểm toán, không ghi log INFO:
  - Dòng đang chặn (`khoa_tam_den > now`): `{ "ketQua": "DANG_CHAN" }`, `message` "IP này đang bị chặn, hãy gỡ ở tab Đang chặn".
  - Mọi trường hợp còn lại (không có dòng, bộ đếm 0 kể cả dòng vừa hết chặn, cột mốc `NULL` hoặc đã hết cửa sổ): `{ "ketQua": "KHONG_CON_DEM" }`, `message` "IP này không còn đang đếm".
  Dòng đã hết cửa sổ nhưng còn số trong cột thì không bị xóa; job dọn hằng ngày của 0030, 0031 vẫn lo việc đó.
- **AC-4**: Kiểm đầu vào trước mọi câu SQL, theo đúng luật của 0032 AC-6 (cùng thứ tự `loai` rồi `khoaIp`, cùng câu báo, cùng regex CHECK, không cắt khoảng trắng, kiểm độ dài 45 trước regex, ném bằng `TaiKhoanLoi.duLieuKhongHopLe`). `{loai}` nhận dạng `String`. Đoạn kiểm này tách ra một chỗ dùng chung cho `GoChanIpService` và service mới, không chép lại; test có sẵn của 0032 vẫn xanh.
- **AC-5**: Endpoint mang `@ChoPhep({ QUAN_TRI_VIEN })`. Mọi vai trò khác (kể cả `BAN_QUAN_LY`) nhận 403 `FORBIDDEN`, chưa đăng nhập nhận 401 `UNAUTHENTICATED`, theo vỏ bọc lỗi của spec 0001. Request bị từ chối không xóa gì, không ghi nhật ký. `PhanQuyenCoverageTest` vẫn xanh.
- **AC-6**: Nhật ký kiểm toán (spec 0007): mỗi lần xóa có tác dụng (AC-1) ghi đúng một dòng qua `NhatKyService.ghi`, giống 0032 AC-8 (sau commit, transaction riêng, lỗi ghi chỉ được log và không làm hỏng lần xóa). Loại `AUTH_XOA_DEM_IP_DANG_NHAP` (nhãn "Xóa bộ đếm đăng nhập sai của một địa chỉ IP") hoặc `AUTH_XOA_DEM_IP_DAT_LAI_MAT_KHAU` (nhãn "Xóa bộ đếm yêu cầu đặt lại mật khẩu của một địa chỉ IP"). `maNguoiThucHien` là mã của Quản trị viên, đối tượng là `DoiTuongTacDong.diaChiIp()`, chi tiết là record mới `ChiTietXoaDemIp { khoaIp, soLan, nguong, lanCuoi }`. Trong đó `soLan` và `lanCuoi` đọc từ `RETURNING`, còn `nguong` lấy từ `GioiHanTheoLoai.nguong`. Trang `/nhat-ky` hiện đúng hai nhãn mới và có chúng trong bộ lọc (danh sách loại lấy từ endpoint `action-types`, nên frontend không phải sửa).
- **AC-7**: Log ứng dụng mức INFO khi xóa có tác dụng: `Xóa bộ đếm IP: loai=<loai>, khoaIp=<khoaIp>, soLan=<soLan>, lanCuoi=<lanCuoi>, maNguoiThucHien=<ma>`. Log mang đủ `soLan`, `lanCuoi` để vẫn còn dấu vết khi ghi nhật ký kiểm toán lỗi (AC-6).
- **AC-8**: Song song:
  - Hai `DELETE` cùng một dòng đang đếm chạy cùng lúc: đúng một request nhận `DA_XOA`, request kia nhận `KHONG_CON_DEM`, và chỉ có một dòng nhật ký.
  - Một lượt giữ lượt (đăng nhập sai hoặc yêu cầu đặt lại) chạy trước `DELETE` mà đưa dòng sang đang chặn: `DELETE` chờ khóa dòng, PostgreSQL kiểm lại điều kiện trên dòng mới, không xóa, trả `DANG_CHAN`.
  - `DELETE` chen vào đúng giữa câu `INSERT ... ON CONFLICT DO NOTHING` và câu giữ lượt của một request: request đó không được đếm. Đây là khe hở đã chấp nhận ở 0032 AC-10, không phải lỗi.
  - Hoàn lượt thường của 0030 AC-3 (đăng nhập đúng) chạy sau khi xóa: không có dòng thì câu hoàn lượt không làm gì (điều kiện `so_lan_sai > 0`). Nếu đã có dòng mới do lượt khác tạo, hoặc chính request đó bị tính là `LuotThuong` vì dòng bị xóa giữa chừng, hoàn lượt có thể trừ 1 vào dòng mới (lệch một lượt có lợi cho người thử). Chấp nhận. Hoàn lượt đặt chặn không liên quan, vì nó cần dòng đang chặn mà endpoint này không bao giờ xóa.
  - Các khẳng định trên dựa vào việc PostgreSQL ở mức `READ COMMITTED` kiểm lại điều kiện `WHERE` trên bản dòng mới sau khi chờ khóa. `XoaDemIpService` giữ mức cô lập mặc định (`READ COMMITTED`); không được gọi câu xóa trong một transaction ở mức cao hơn (ở `REPEATABLE READ` câu xóa sẽ ném lỗi tuần tự hóa thay vì trả `DANG_CHAN`).
- **AC-9**: Tab "Đang đếm" có thêm cột thao tác cuối (tiêu đề chỉ cho trình đọc màn hình "Thao tác", như tab "Đang chặn"). Mọi dòng đều có nút "Xóa bộ đếm" với tên đọc được gồm loại và IP: "Xóa bộ đếm đăng nhập cho 203.0.113.7" hoặc "Xóa bộ đếm quên mật khẩu cho 2001:db8:1:2::/64". Bấm nút mở `ConfirmDialog` với:
  - Tiêu đề "Xóa bộ đếm?".
  - Mô tả: IP (dạng hiển thị), loại, "{soLan} / {nguong} lần", "hết đếm lúc {formatNgayGio(hetDemLuc)}", rồi câu cảnh báo "Chỉ xóa khi bạn biết đây là mạng tin cậy. Nếu IP này đang bị dò mật khẩu, xóa bộ đếm sẽ cho nó thêm lượt thử."
  - Hai nút "Xóa bộ đếm" và "Hủy".
  Xác nhận thì gọi `DELETE` với khóa IP gốc. Trong lúc gọi, nút xác nhận bị vô hiệu hóa và có spinner (hành vi sẵn có của `ConfirmDialog`). Lỗi `ApiError` hiện trong hộp thoại qua `messageFor`, hộp thoại giữ mở. Số liệu trong hộp thoại là của lần tải danh sách gần nhất nên có thể cũ; kết quả của server là quyết định. Response cố ý không trả `soLan`, `lanCuoi` (chúng nằm trong nhật ký và log).
- **AC-10**: Kết quả trên giao diện. Mọi `ketQua` đều đóng hộp thoại; toast, invalidate và điều hướng chạy bên trong `onConfirm`, vì `ConfirmDialog` chỉ đóng sau khi hàm đó xong.
  - `DA_XOA`: `notifySuccess` "Đã xóa bộ đếm của {IP}", invalidate `["dem-ip"]`.
  - `KHONG_CON_DEM`: `notifyInfo` "IP này không còn đang đếm", invalidate `["dem-ip"]`.
  - `DANG_CHAN`: invalidate cả `["dem-ip"]` lẫn `["chan-ip"]`, rồi gọi helper mới `notifyHanhDong`. Helper hiện `toast.warning` "IP {IP} vừa bị chặn {loại}" với `duration: Infinity` và `id` cố định `xoa-dem-dang-chan|{loai}|{khoaIp}` (bấm lại cho cùng dòng thì thay toast cũ, không chồng thêm). Toast có nút `action` "Mở tab Đang chặn" và nút `cancel` "Đóng". Bấm "Mở tab Đang chặn" thì đóng toast và gọi `moTabDangChan(khoaIp)`.
  - `moTabDangChan(khoaIp)` đặt ở `ChanIpView` (truyền qua `DangDemTab` xuống hộp thoại), không nằm trong dòng bảng, vì dòng có thể đã unmount khi người dùng bấm toast. Hàm đọc URL mới nhất lúc bấm (`new URLSearchParams(window.location.search)`, không dùng giá trị chụp lúc render): xóa `che-do`, `page`, `sort`; giữ `loai`, `size` và các tham số khác; đặt `q` là khóa IP gốc; rồi `router.push` (ghi lịch sử), đúng luật đổi tab của 0033 AC-8. Nếu lúc đó đã ở tab "Đang chặn" thì kết quả chỉ là đổi `q`. `KhoaIp.neuLaIp` của 0032 AC-3 đọc được khóa gốc nên tìm ra đúng dòng.
  - Focus: sau mọi `ketQua`, đưa focus về ô "Tìm theo IP" bằng hai lần `requestAnimationFrame` sau khi hộp thoại đóng, như `DangChanTab` (dòng có thể đã biến mất). `DangDemTab` nhận `idKhungTim` từ `ChanIpView`; cột chuyển từ hằng module `COT` sang `taoCot(onXong, moTabDangChan)` bọc trong `useMemo` để bảng giữ ổn định. Đóng bằng "Hủy" hoặc Esc thì focus về nút đã mở hộp thoại (hành vi của `ConfirmDialog`).
- **AC-11**: WCAG AA: nút xóa và hộp thoại dùng hết được bằng bàn phím, hộp thoại giữ focus bên trong, focus nhìn thấy được. Hai nút trong toast `DANG_CHAN` dùng được bằng bàn phím (vùng toast của sonner tới được bằng phím tắt có sẵn), và toast không tự tắt nên không ép thời gian đọc. Câu cảnh báo trong hộp thoại là văn bản thường, không chỉ dựa vào màu.
- **AC-12**: Ma trận `muc-chuc-nang.ts`: mục `/chan-ip` giữ `href`, `label`, `vaiTro`, `icon`; `moTa` đổi thành "Xem IP bị chặn và IP sắp bị chặn đăng nhập hoặc quên mật khẩu, gỡ chặn hoặc xóa bộ đếm cho mạng chung tin cậy". Mô tả của `PageHeader` trên `/chan-ip` cũng nhắc tới việc xóa bộ đếm.
- **AC-13**: OpenAPI: `operationId` `xoaDemIp`, tag "IP bị chặn". Mô tả nói rằng endpoint chỉ xóa dòng đang đếm và trả 200 với `ketQua` trong mọi trường hợp không lỗi. `loai` ở path mang `@Schema(implementation = LoaiChanIp.class)`; `khoaIp` mô tả là khóa IP gốc; `ketQua` là enum `KetQuaXoaDemIp` (`DA_XOA`, `DANG_CHAN`, `KHONG_CON_DEM`). Sinh lại `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts`.

## Decision

**Chosen option**: Option 1: endpoint riêng `DELETE /api/v1/ip-counters/{loai}` xóa đúng một dòng đang đếm, điều kiện nằm trong chính câu `DELETE`, trả kết quả ba giá trị, có nhật ký kiểm toán; không bắt lý do, không giới hạn số lần.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch**: không đổi schema, không có migration, không thêm index. Chỉ xóa trên hai bảng có sẵn:

| Bảng (có sẵn) | Cột dùng | Loại, N, T |
|---|---|---|
| `dang_nhap_sai_ip` (V31) | `khoa_ip`, `so_lan_sai`, `lan_sai_cuoi_luc`, `khoa_tam_den` | `DANG_NHAP`, 20, 15 phút |
| `yeu_cau_dat_lai_ip` (V32) | `khoa_ip`, `so_yeu_cau`, `lan_cuoi_luc`, `khoa_tam_den` | `QUEN_MAT_KHAU`, 10, 60 phút |

Ai xóa, lúc nào và bộ đếm ở mức nào nằm ở `nhat_ky_he_thong`, không nằm trên dòng (vì dòng bị xóa). Hai loại nhật ký mới không cần migration (như 0030, 0031, 0032).

**Câu xóa** (hình dạng; dựng một lần cho mỗi bảng bằng helper package private `CauXoaDem.sql(bang, cotDem, cotMoc)` trong `auth.repository`, theo cách `CauGiuLuot` đang làm):

```sql
DELETE FROM <bang>
WHERE khoa_ip = :khoa
  AND <cotDem> > 0
  AND <cotMoc> > CAST(:moc AS timestamptz)                    -- moc = now − T, đúng phép so của CauGiuLuot
  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))
RETURNING <cotDem> AS so_lan, <cotMoc> AS lan_cuoi
```

Khi không xóa được, đọc lại: `SELECT EXISTS (SELECT 1 FROM <bang> WHERE khoa_ip = :khoa AND khoa_tam_den > CAST(:now AS timestamptz))`. Có thì `DANG_CHAN`, không thì `KHONG_CON_DEM`. Câu đọc lại chỉ để chọn câu báo; nếu trạng thái đổi giữa hai câu thì câu báo có thể cũ một nhịp, chấp nhận.

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `auth.repository` | `CauXoaDem` (package private, mới) | Dựng câu xóa ở trên và câu đọc lại cho một bảng; chạy với `khoa`, `now`, `moc`; trả `Optional<DemDaXoa>` |
| `auth.repository` | `DemDaXoa(int soLan, Instant lanCuoi)` (record, mới) | Giá trị `RETURNING`; cả hai khác `null` vì điều kiện `<cotMoc> > :moc` loại cột mốc `NULL` |
| `auth.repository` | `GioiHanIpRepository`, `GioiHanIpQuenMatKhauRepository` | Thêm `xoaDem(String khoaIp, Instant now, Instant moc) -> Optional<DemDaXoa>` và `dangChan(String khoaIp, Instant now) -> boolean`, đều qua `CauXoaDem` |
| `auth.service` | `KhoaIpThamSo` (package private, tách từ `GoChanIpService`) | `static LoaiChanIp kiem(String loai, String khoaIp)`: luật AC-4 (hằng `KHOA_IP_TOI_DA`, regex), trả loại đã đọc hoặc ném lỗi gom. `GoChanIpService` chuyển sang dùng |
| `auth.service` | `ChiTietXoaDemIp(String khoaIp, int soLan, int nguong, Instant lanCuoi)` | `implements ChiTietNhatKy` (AC-6) |
| `auth.dto` | `KetQuaXoaDemIp` (enum `DA_XOA`, `DANG_CHAN`, `KHONG_CON_DEM`), `XoaDemIpResponse(KetQuaXoaDemIp ketQua)` | Kết quả (AC-1, AC-3) |
| `auth.service` | `XoaDemIpService` | `xoa(NguoiQuanLy, String loai, String khoaIp)`, `@Transactional` (mức cô lập mặc định, AC-8), inject cùng bean `Clock` như các service giới hạn IP: `KhoaIpThamSo.kiem`, lấy `now` một lần, `moc = now − GioiHanTheoLoai.thoiGian(loai)`, gọi `xoaDem` của đúng repository. Có dòng thì log INFO và ghi nhật ký qua `NhatKyService.ghi` đúng như `GoChanIpService` (nhật ký tự ghi sau commit); không có thì gọi `dangChan` để chọn kết quả (AC-1 tới AC-8) |
| `auth.controller` | `DemIpController` | Thêm `@DeleteMapping("/{loai}")` với `@ChoPhep({ QUAN_TRI_VIEN })`, nhận `Authentication`; `{loai}` và `khoaIp` khai báo giống hệt `ChanIpController.goChan` (path `String` với `@Schema(implementation = LoaiChanIp.class)`, `@RequestParam(required = false) String khoaIp` với `@Schema(type = "string", maxLength = 45)`, để thiếu `khoaIp` đi vào lỗi `VALIDATION_FAILED` của AC-4). Câu `message` lấy từ một map cố định `KetQuaXoaDemIp → message` trong controller (AC-1, AC-3). Không cần `Cache-Control: no-store` (không trả dữ liệu cá nhân). Controller vẫn dưới khoảng 200 dòng |
| `nhatky.dto` | `LoaiThaoTac` | `AUTH_XOA_DEM_IP_DANG_NHAP`, `AUTH_XOA_DEM_IP_DAT_LAI_MAT_KHAU` (AC-6) |
| frontend | `src/components/feedback/notify.tsx` | Thêm `notifyHanhDong(message, { id, label, onClick })`: `toast.warning` với `id` cho trước, `duration: Infinity`, `action` là nút hành động (bấm thì gọi `onClick` và đóng toast), `cancel` là nút "Đóng" (AC-10, AC-11) |
| frontend | `src/lib/chan-ip.ts` | Kiểu `KetQuaXoaDemIp` lấy từ `schema.d.ts` |
| frontend | `src/app/(app)/chan-ip/xoa-dem-ip-dialog.tsx` (mới) | Hộp thoại AC-9, xử lý kết quả AC-10; nhận `dong`, `onXong`, `moTabDangChan` |
| frontend | `dang-dem-tab.tsx` | Nhận `idKhungTim` và `moTabDangChan`; cột thành `taoCot(onXong, moTabDangChan)` trong `useMemo`, thêm cột thao tác dùng `XoaDemIpDialog` (AC-10) |
| frontend | `chan-ip-view.tsx`, `muc-chuc-nang.ts` | Định nghĩa `moTabDangChan` (đọc URL mới lúc bấm, AC-10), truyền nó và `idKhungTim` cho tab "Đang đếm"; mô tả `PageHeader` và `moTa` (AC-12) |

**State transitions** (một dòng bộ đếm, chỉ phần tính năng này thêm vào; các chuyển khác giữ như 0033):

```
Đang đếm ──Quản trị viên xóa──▶ Không có dòng (lượt kế tiếp tạo dòng mới, bộ đếm 1)   [DA_XOA]
Đang chặn ──Quản trị viên xóa──▶ không đổi                                           [DANG_CHAN]
Hết cửa sổ / bộ đếm 0 / không có dòng ──Quản trị viên xóa──▶ không đổi               [KHONG_CON_DEM]
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/ip-counters/{loai}` | DELETE | `loai` (path, req, `DANG_NHAP\|QUEN_MAT_KHAU`), `khoaIp` (query, req, khóa IP gốc) | `XoaDemIpResponse { ketQua }` | `@ChoPhep({ QUAN_TRI_VIEN })` | 400 `VALIDATION_FAILED`, 401 `UNAUTHENTICATED`, 403 `FORBIDDEN` |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Xóa | `now` | `Instant.now(clock)`, lấy một lần trong `XoaDemIpService.xoa` |
| Xóa | `moc` (mốc cửa sổ) | `now − GioiHanTheoLoai.thoiGian(loai)` |
| Xóa | bảng cần xóa | `{loai}` qua `LoaiChanIp.tu` |
| Xóa | `ketQua` | có dòng `RETURNING` thì `DA_XOA`; không có thì `dangChan` true cho `DANG_CHAN`, false cho `KHONG_CON_DEM` |
| Xóa | `soLan`, `lanCuoi` trong nhật ký và log | `RETURNING` của câu xóa |
| Xóa | `nguong` trong nhật ký | `GioiHanTheoLoai.nguong(loai)` |
| Xóa | `maNguoiThucHien` | `NguoiQuanLy.tu(authentication).maNguoiDung()` |
| Xóa | `dia_chi_ip` của dòng nhật ký | `NguCanhYeuCauWeb` (IP của Quản trị viên, spec 0030) |
| Xóa | `message` | hằng theo `ketQua` trong controller (AC-1, AC-3) |
| Trang | IP, loại, "{soLan} / {nguong}", giờ hết đếm trong hộp thoại | dòng `DemIp` đang hiện (`hienThiKhoaIp`, `NHAN_LOAI_CHAN_IP`, `formatNgayGio`) |
| Trang | khóa IP gửi API và đặt vào `q` khi mở tab Đang chặn | `khoaIp` gốc của dòng |
| Trang | toast theo kết quả | `ketQua` của response |

**Key invariants**:
- Chỉ xóa dòng đang đếm, và chỉ trong bảng của loại được chỉ định. Điều kiện nằm trong chính câu `DELETE`, không đọc rồi mới xóa.
- Điều kiện "đang đếm" của câu xóa khớp đúng định nghĩa của 0033 (và phép so của `CauGiuLuot`). Dòng nào hiện ở tab "Đang đếm" với cùng `now` thì xóa được; dòng đang chặn không bao giờ bị endpoint này xóa.
- Mỗi lần xóa có tác dụng ghi đúng một dòng nhật ký (sau commit); lần không có tác dụng không ghi dòng nào.
- Ngưỡng và cửa sổ chỉ có một nguồn: `GioiHanTheoLoai`.

**Security model**:
- Chỉ `QUAN_TRI_VIEN`, như 0032, 0033. Khóa IP không gắn với tòa nhà nên không đi qua `PhamViTruyCapService`.
- Xóa bộ đếm là nới lỏng một lớp bảo vệ, nên luôn có nhật ký ghi người thực hiện, IP của họ và mức bộ đếm lúc xóa. Không bắt lý do, không giới hạn số lần (xem rationale). Hộp thoại cảnh báo rủi ro bằng chữ.
- Rủi ro chấp nhận: Quản trị viên xóa nhầm bộ đếm của kẻ dò thì kẻ đó có thêm tối đa N − 1 lượt trước khi bị chặn. Khóa theo tài khoản của 0009 vẫn còn nguyên.
- Dòng nhật ký xóa bộ đếm hiện cho mọi vai trò xem được `/nhat-ky`, giống dòng gỡ chặn của 0032; chấp nhận.

**Configuration required**: không có biến môi trường hay cấu hình mới.

**Critical test scenarios**:
- Happy path đăng nhập: IP A sai 12 lần, Quản trị viên xóa loại `DANG_NHAP`, nhận `DA_XOA`. Tab "Đang đếm" không còn dòng đó. IP A sai thêm 19 lần vẫn chưa bị chặn, lần thứ 20 thì bị chặn. Có một dòng `AUTH_XOA_DEM_IP_DANG_NHAP` với chi tiết `soLan` 12, `nguong` 20, `lanCuoi` của lần sai thứ 12. Verifies **AC-1**, **AC-2**, **AC-6**
- Quên mật khẩu: IP A gửi 8 yêu cầu và cũng sai đăng nhập 3 lần. Xóa loại `QUEN_MAT_KHAU` nhận `DA_XOA`; dòng `DANG_NHAP` của A vẫn còn `soLan` 3. Verifies **AC-1**, **AC-2**
- Không có tác dụng: dòng đang chặn trả `DANG_CHAN` và vẫn chặn; tăng `MutableClock` qua `lanCuoi + T` rồi xóa trả `KHONG_CON_DEM`, dòng vẫn còn trong bảng; đúng biên `lanCuoi + T` trả `KHONG_CON_DEM`; khóa không có dòng trả `KHONG_CON_DEM`. Không có dòng nhật ký nào. Mốc giờ tròn micro giây. Verifies **AC-3**
- Đầu vào sai: `loai=ABC`, `khoaIp` thiếu, 46 ký tự, hex viết hoa, có khoảng trắng: 400 đúng field; hai field cùng sai cho hai lỗi theo thứ tự. Test 0032 AC-6 vẫn xanh sau khi tách `KhoaIpThamSo`. Verifies **AC-4**
- Phân quyền: `BAN_QUAN_LY`, `KE_TOAN`, `CU_DAN` nhận 403, không đăng nhập nhận 401; dòng còn nguyên sau request bị từ chối. Verifies **AC-5**
- Song song: hai `DELETE` đồng thời cùng một dòng cho đúng một `DA_XOA`, một `KHONG_CON_DEM`, một dòng nhật ký. Dòng 19/20 bị lượt thứ 20 đặt chặn trong lúc xóa thì không bị xóa và trả `DANG_CHAN`: một transaction test chạy `UPDATE` đặt `khoa_tam_den`, `so_lan_sai = 0` và chưa commit, `DELETE` chạy ở luồng khác và phải chờ, rồi transaction test commit (chỉ giữ khóa mà không đổi dòng thì không kiểm được gì). Verifies **AC-8**
- Log: xóa có tác dụng ghi đúng một dòng INFO theo mẫu (có `soLan`, `lanCuoi`); không tác dụng thì không ghi. Verifies **AC-7**
- Frontend (Vitest, dùng `<Toaster />` thật như test của `notify`): mỗi dòng có nút với tên đọc được đúng loại và IP rút gọn; hộp thoại hiện "12 / 20 lần", giờ hết đếm và câu cảnh báo; xác nhận gọi `DELETE` với khóa gốc; `DA_XOA` và `KHONG_CON_DEM` hiện đúng toast và invalidate `["dem-ip"]`; `DANG_CHAN` hiện toast cảnh báo có hai nút, bấm cùng dòng hai lần chỉ có một toast; đổi bộ lọc `loai` sau khi toast hiện rồi bấm "Mở tab Đang chặn" thì URL mất `che-do`, `page`, `sort`, giữ `loai` mới và `size`, có `q` là khóa gốc; lỗi `ApiError` giữ hộp thoại mở; sau mọi `ketQua` focus về ô tìm. Verifies **AC-9**, **AC-10**, **AC-11**
- Ma trận và nhật ký: `moTa` mới; `/nhat-ky` có hai nhãn mới trong bộ lọc. Verifies **AC-6**, **AC-12**

## Build plan

Tracer Bullet: nối một đường mỏng từ nút trên tab tới câu `DELETE` trước, rồi làm dày luật và các ca biên ở backend, rồi làm dày giao diện, cuối cùng khóa hợp đồng API.

1. Đường mỏng: `CauXoaDem` và `xoaDem` ở hai repository, `KetQuaXoaDemIp`, `XoaDemIpResponse`, `XoaDemIpService` (mới chỉ có nhánh `DA_XOA`, không có dòng thì tạm trả `KHONG_CON_DEM`), `DELETE` trong `DemIpController` với `@ChoPhep({ QUAN_TRI_VIEN })`, sinh lại kiểu API; frontend có cột thao tác, `XoaDemIpDialog` với hộp thoại đầy đủ chữ, toast `DA_XOA`, invalidate. Integration test: xóa rồi đếm lại từ 1, vai trò khác 403. Satisfies **AC-1**, **AC-2**, **AC-5**, **AC-9**
2. Làm dày backend: `dangChan` và kết quả `DANG_CHAN`, tách `KhoaIpThamSo` dùng chung với `GoChanIpService` (test 0032 vẫn xanh), hai `LoaiThaoTac` mới, `ChiTietXoaDemIp` và ghi nhật ký, log INFO, các ca biên cửa sổ, ca song song. Satisfies **AC-3**, **AC-4**, **AC-6**, **AC-7**, **AC-8**
3. Làm dày giao diện: `notifyHanhDong`, ba nhánh toast, `moTabDangChan` ở `ChanIpView` (đọc URL mới lúc bấm), `taoCot` trong `useMemo` và focus về ô tìm (truyền `idKhungTim`), kiểm bàn phím, `moTa` và mô tả `PageHeader`. Satisfies **AC-10**, **AC-11**, **AC-12**
4. Khóa lại: mô tả OpenAPI, sinh lại `openapi.json` và `schema.d.ts`. Satisfies **AC-13**

## Consequences

**Positive**:
- Quản trị viên can thiệp được trước khi một mạng tòa nhà bị chặn, thay vì chờ bị chặn rồi mới gỡ.
- Không migration, không thư viện mới. Dùng lại `GioiHanTheoLoai`, `ConfirmDialog`, luật kiểm đầu vào và mẫu nhật ký của 0032.
- Luật kiểm `loai`, `khoaIp` được gom về `KhoaIpThamSo`, nên hai thao tác ghi trên `/chan-ip` không lệch nhau.

**Negative / tradeoffs**:
- Không có lý do hay giới hạn số lần: một Quản trị viên (hoặc tài khoản Quản trị viên bị chiếm) có thể xóa bộ đếm của kẻ dò nhiều lần liên tiếp. Chỉ phát hiện được qua nhật ký, sau khi việc đã xảy ra.
- Xóa một lần chứ không miễn đếm: mạng tin cậy dồn lần sai thường xuyên sẽ phải xóa lặp lại.
- Câu xóa chép điều kiện cửa sổ của `CauGiuLuot` thêm một lần nữa (sau `DemIpQuery` của 0033). Đổi cách đếm thì phải sửa ba chỗ; test biên của AC-3 sẽ báo đỏ nếu lệch.
- Hoàn lượt chạy ngay sau khi xóa có thể trừ 1 vào dòng mới, lệch một lượt có lợi cho người thử (AC-8).
- 0033 AC-7 nói "Không có nút xóa bộ đếm"; spec này thay đổi điều đó, nên tài liệu của 0033 cần ghi chú.
- Ở bản demo Docker Desktop mọi người chung một IP, nên xóa bộ đếm là xóa cho mọi người dùng thử.

**Neutral**:
- `DELETE` trả 200 cả khi không xóa gì, theo mẫu của 0009 và 0032, nhưng dùng enum ba giá trị thay cho boolean.
- Endpoint đặt dưới `/ip-counters` cạnh `GET` của 0033, cùng tag OpenAPI "IP bị chặn".

## Follow-up

- [ ] Sau `/develop`: `/sync` ghi chú ở 0033 (AC-7 "Không có nút xóa bộ đếm", dòng Negative "Chỉ xem, không can thiệp được", dòng Follow-up về xóa bộ đếm) rằng spec 0034 đã làm; cập nhật `frontend/src/app/(app)/chan-ip/AGENTS.md` và `backend/.../auth` (nếu có ghi chú phân hệ) cho thao tác mới.
- [ ] Nếu một mạng tin cậy phải xóa bộ đếm lặp lại nhiều lần, cân nhắc danh sách IP tin cậy được miễn đếm (bảng mới, hạn dùng, nhật ký) qua `/architect`.
- [ ] Nếu nhật ký cho thấy xóa bộ đếm bị lạm dụng, cân nhắc bắt nhập lý do hoặc giới hạn số lần xóa cho mỗi khóa IP qua `/architect`.
