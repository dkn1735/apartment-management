# 0040. Công tắc riêng cho thư tóm tắt cảnh báo IP: cột thứ ba trên `quan_tri_vien`, thêm một điều kiện khi chia phần

**Date**: 2026-12-18
**Status**: In Progress

## Summary

Quản trị viên được thêm một công tắc thứ ba trên trang `/ho-so` để tắt riêng thư tóm tắt "đang bị dò từ nhiều IP" của spec 0037, mà vẫn nhận cảnh báo từng IP theo spec 0036. Công tắc là một cột mới trên bảng `quan_tri_vien`, mặc định bật, nên lúc chưa ai đổi thì người nhận thư tóm tắt giống hệt hôm nay. Công tắc chỉ thêm một điều kiện: muốn nhận phần nào của thư tóm tắt thì phải bật cả công tắc tóm tắt lẫn công tắc của mức đó. API dùng lại `GET`/`PUT /api/v1/auth/profile/ip-alerts`, nhật ký kiểm toán dùng lại loại cũ; hàng chờ, trần và mốc 60 phút của 0037 giữ nguyên.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn vẫn nhận cảnh báo từng IP nhưng không nhận thư tóm tắt, để hộp thư bớt thư gộp mà tôi không cần.
- Là Quản trị viên, tôi muốn thấy bao nhiêu Quản trị viên khác còn nhận thư tóm tắt, để biết tắt đi thì có còn ai được báo không.
- Là Quản trị viên, tôi muốn thư tóm tắt nói rõ vì sao tôi nhận và đổi ở đâu, để tắt nhanh nếu không muốn nữa.

**Thuật ngữ dùng trong spec**:
- **Công tắc tóm tắt**: cột `quan_tri_vien.nhan_tom_tat_canh_bao_ip`, trường `nhanTomTat` trong API.
- **Người nhận tóm tắt**: Quản trị viên thỏa `DIEU_KIEN_NHAN_EMAIL` có sẵn (đang hoạt động, email khác rỗng), bật công tắc tóm tắt **và** bật ít nhất một trong hai công tắc mức của 0036. Đây đúng là điều kiện của truy vấn gửi ở AC-2, nên số đếm trên giao diện khớp với người thật sự nhận thư.
- **Mức**, **phần**, **dòng chờ**, **hàng chờ**: theo spec 0036 và 0037.

**Acceptance criteria**:

- **AC-1**: Migration `V<n>` mới (số `V` kế tiếp còn trống lúc build; hiện dự kiến `V38` vì `V36`, `V37` của phiếu hỗ trợ đang chờ merge) chạy `ALTER TABLE quan_tri_vien ADD COLUMN nhan_tom_tat_canh_bao_ip BOOLEAN NOT NULL DEFAULT true`. Mọi Quản trị viên có sẵn và mọi dòng `quan_tri_vien` tạo sau này (kể cả gán lại vai trò sau khi gỡ) nhận `true`. Khi chưa ai đổi công tắc này, người nhận thư tóm tắt và nội dung phần của từng người giống hệt 0037 AC-6.
- **AC-2**: `VaiTroQuery.nguoiNhanTomTat()` thêm điều kiện `AND q.nhan_tom_tat_canh_bao_ip` vào `WHERE` có sẵn; record `NguoiNhanTomTat` và hàm `chiaThu` không đổi. Kết quả: một người nhận phần của mức X khi bật công tắc tóm tắt, bật công tắc mức X, và phần X có ít nhất một IP. Người tắt công tắc tóm tắt không nhận thư tóm tắt nào. Mọi luật khác của 0037 giữ nguyên: dòng chờ vẫn được gán vào thư tóm tắt (hàng chờ không phình), dòng `tom_tat_canh_bao_ip` vẫn được tạo và tính vào mốc 60 phút, một mức có IP mà không có người nhận vẫn log WARN `Tóm tắt cảnh báo IP không có người nhận: muc={}, soIp={}` (nay cũng xảy ra khi mọi người tắt công tắc tóm tắt), không ai nhận phần nào thì `so_nguoi_nhan = 0` và không phát sự kiện. Truy vấn chạy trong transaction gom như cũ, nên lựa chọn đã commit có hiệu lực ở lần gom kế tiếp.
- **AC-3**: Thư từng IP không phụ thuộc công tắc tóm tắt: người nhận thư "sắp bị chặn" và "đã bị chặn" (`emailQuanTriVienNhan`), trần, luật đánh dấu đợt và luật xét lại của 0035, 0036 giữ nguyên. Tắt công tắc tóm tắt không làm mất thư từng IP nào.
- **AC-4**: `GET /api/v1/auth/profile/ip-alerts` trả thêm ba trường bắt buộc: `nhanTomTat` (giá trị cột của người gọi), `toiLaNguoiNhanTomTat` (người gọi có đang là người nhận tóm tắt không), `soNguoiKhacNhanTomTat` (số người nhận tóm tắt không tính người gọi). Ba trường tính trong cùng câu `TONG_HOP` có sẵn (thêm hai biểu thức `FILTER`). Mọi luật khác của 0036 AC-2 giữ nguyên (401, 403, 403 `FORBIDDEN` khi vai trò vừa bị gỡ).
- **AC-5**: `PUT /api/v1/auth/profile/ip-alerts` nhận body `{ nhanSapChan, nhanDaChan, nhanTomTat }`, cả ba bắt buộc; thiếu hoặc `null` thì 400 `VALIDATION_FAILED`. Chỉ cập nhật dòng của người gọi, trả 200 cùng dạng với AC-4. Gửi lại đúng cả ba giá trị đang có thì 200, không cập nhật, không ghi nhật ký. Mọi luật khác của 0036 AC-3 giữ nguyên.
- **AC-6**: Khi ít nhất một trong ba công tắc thật sự đổi, service ghi đúng **một** dòng nhật ký loại có sẵn `AUTH_DOI_TUY_CHON_CANH_BAO_IP`, chi tiết `{ truoc: { nhanSapChan, nhanDaChan, nhanTomTat }, sau: { nhanSapChan, nhanDaChan, nhanTomTat } }`. Giá trị `truoc` đọc bằng `SELECT ... FOR UPDATE` như cũ. Dòng nhật ký cũ không có `nhanTomTat` giữ nguyên, không backfill. Log INFO thành `Đổi tùy chọn cảnh báo IP: maNguoiDung={}, nhanSapChan={}, nhanDaChan={}, nhanTomTat={}`.
- **AC-7**: Khi `nhanTomTat` đổi từ true sang false mà sau `UPDATE`, trong cùng transaction, `soNguoiKhacNhanTomTat` bằng 0 (người gọi lúc đó chắc chắn không còn là người nhận tóm tắt), log WARN. Điều kiện đọc `TONG_HOP` sau `UPDATE`, nên đúng cả khi cùng một `PUT` đổi thêm công tắc mức. Câu log: `Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP sau khi {maNguoiDung} tắt`. Server không chặn, giao diện không hỏi xác nhận khi tắt công tắc tóm tắt. WARN "sắp bị chặn" có sẵn của 0036 AC-4 giữ nguyên.
- **AC-8**: Chân thư của **thư tóm tắt** nhắc công tắc tóm tắt, theo tập mức của các phần trong thư người đó nhận:
  - Chỉ phần sắp chặn: "Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP sắp bị chặn."
  - Chỉ phần đã chặn: "Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP đã bị chặn."
  - Cả hai: "Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần, cảnh báo IP sắp bị chặn và cảnh báo IP đã bị chặn."
  - Theo sau là " Đổi tùy chọn tại trang Hồ sơ: {app.public-url}/ho-so#ho-so-canh-bao-ip" (bỏ khi `app.public-url` rỗng), bản HTML escape như cũ. Chân thư của hai loại thư từng IP giữ nguyên từng chữ.
- **AC-9**: Giao diện `/ho-so`, khối "Cảnh báo IP": thêm công tắc thứ ba đặt dưới hai công tắc cũ, cùng dạng `Switch` có nhãn, câu mô tả và dòng số người gắn bằng `aria-describedby`:
  - Nhãn "Thư tóm tắt khi cảnh báo vượt trần". Mô tả: "Gửi tối đa mỗi giờ một thư khi có nhiều IP không được báo riêng vì đã đủ 10 thư cảnh báo trong 60 phút. Chỉ gồm các loại cảnh báo bạn bật ở trên." Dòng số người từ `soNguoiKhacNhanTomTat`, cùng câu chữ với hai công tắc cũ.
  - Khi giá trị đang hiển thị của cả "sắp bị chặn" và "đã bị chặn" đều tắt, công tắc tóm tắt **vẫn gạt được** và hiện thêm câu "Thư tóm tắt chỉ gửi khi bạn bật ít nhất một cảnh báo ở trên.". "Giá trị đang hiển thị" là biến `hien` có sẵn của khối (giá trị lạc quan từ `dangGui` khi đang lưu, còn khi `dangGui` là `null` hoặc `"kiem-tra"` thì lấy từ `data`). Câu nhắc có `id` riêng (`useId`) và chỉ được thêm vào `aria-describedby` của công tắc tóm tắt khi nó đang hiện.
  - Trạng thái tải, lỗi tải và câu nhắc email rỗng của 0036 AC-12 áp cho cả khối, không đổi.
- **AC-10**: Lưu ngay khi gạt bất kỳ công tắc nào: gửi `PUT` với cả ba giá trị (giá trị mới của công tắc vừa gạt, giá trị hiện tại của hai công tắc kia). Trong lúc lưu cả ba công tắc bị vô hiệu (`aria-busy` trên khối). Toast thành công, trả về giá trị cũ khi lỗi và câu lỗi theo `errorCode` giống 0036 AC-13. Tắt công tắc tóm tắt không hỏi xác nhận. Hộp xác nhận "người cuối cùng tắt sắp bị chặn" của 0036 AC-14 giữ nguyên. Trong nhánh đó, sau `refetch` thành công, `gat()` lấy cả `nhanDaChan` **và** `nhanTomTat` từ `moi.data` (dữ liệu vừa tải lại), để không ghi đè thay đổi từ tab khác; `refetch` hỏng thì dùng giá trị đang có. Kiểu khóa của `gat()` là `keyof DoiTuyChonCanhBaoIp` (ba trường sau `pnpm gen:api`), và giá trị gửi đi dựng đủ ba trường. Focus trả về theo ánh xạ rõ: `nhanSapChan` với `refSapChan`, `nhanDaChan` với `refDaChan`, `nhanTomTat` với `refTomTat` (mới), không dùng nhánh mặc định.
- **AC-11**: Công tắc mới dùng được hoàn toàn bằng bàn phím (Tab, Space, focus nhìn thấy được), đạt WCAG AA như phần còn lại của khối.
- **AC-12**: Phân quyền không đổi: `GET` và `PUT` giữ `@ChoPhep(QUAN_TRI_VIEN)`, chỉ đọc và ghi dòng của người gọi (không nhận mã người dùng). Vai trò khác nhận 403 và không thấy khối; chưa đăng nhập nhận 401; vai trò bị gỡ khi token còn hạn nhận 403 `FORBIDDEN`. Không thêm endpoint.
- **AC-13**: Hồi quy: hàng chờ, gom, rút, dọn, khoảng cách 60 phút của 0037; trần và luật chống gửi lặp của 0035, 0036; luật đếm của 0030, 0031 giữ nguyên. Test có sẵn xanh, chỉ sửa theo cách cơ học: body `PUT` trong test thêm `nhanTomTat`, constructor của `TuyChonCanhBaoIp`, `TuyChonCanhBaoIpResponse`, `DoiTuyChonCanhBaoIpRequest` có thêm tham số, assert chân thư của thư tóm tắt (0037) đổi theo AC-8. Các tệp dự kiến phải sửa: `TuyChonCanhBaoIpIntegrationTest`, `TomTatCanhBaoIpTest`, `CanhBaoIpServiceTest`, `NhatKyTraCuuIntegrationTest`, test nội dung thư tóm tắt, và `khoi-canh-bao-ip.test.tsx`. Assert chân thư của thư "sắp bị chặn" và "đã bị chặn" không được đổi. `docs/api/openapi.json` sinh lại chỉ thêm ba trường trong `TuyChonCanhBaoIpResponse` và một trường trong `DoiTuyChonCanhBaoIpRequest`. `PhanQuyenCoverageTest` xanh.

## Decision

**Chosen option**: Option 1: cột thứ ba trên `quan_tri_vien`, làm thêm một điều kiện khi chia phần.

Thêm cột `nhan_tom_tat_canh_bao_ip BOOLEAN NOT NULL DEFAULT true` cạnh hai cột của 0036, mở rộng API, nhật ký, truy vấn người nhận và khối giao diện có sẵn thay vì tạo bảng, endpoint hay loại nhật ký mới.

Các điểm nhỏ mình đã chốt khi viết (bạn có thể đổi):
- **Tên cột** `nhan_tom_tat_canh_bao_ip`, theo mẫu `nhan_canh_bao_sap_chan`. Phương án sau: `nhan_thu_tom_tat`, ngắn hơn nhưng không nói thư về gì.
- **Lọc trong SQL** (thêm điều kiện vào `nguoiNhanTomTat()`) thay vì đọc cột rồi lọc trong `chiaThu`: người tắt không bao giờ được nạp vào danh sách, record và `chiaThu` không đổi. Phương án sau: thêm trường vào record, lọc trong Java, dễ unit test hơn nhưng đổi nhiều chỗ hơn.
- **WARN người cuối** chỉ khi chính công tắc tóm tắt đổi sang tắt, theo mẫu WARN "sắp bị chặn" của 0036. Phương án sau: WARN cả khi tắt hai công tắc mức làm số người nhận tóm tắt về 0; đúng hơn về mặt dấu vết nhưng mỗi lần tắt mức đều phải tính thêm.
- **Tách `CongTac` ra file riêng** (`frontend/src/app/(app)/ho-so/cong-tac-canh-bao-ip.tsx`), vì `khoi-canh-bao-ip.tsx` đã 236 dòng và thêm công tắc thứ ba cùng câu nhắc sẽ vượt xa ngưỡng khoảng 200 dòng của `AGENTS.md`. `CongTac` nhận thêm prop tùy chọn `nhacThem?: string` cho câu nhắc ở AC-9.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch**:

| Bảng | Cột | Kiểu | Ràng buộc | Ghi chú |
|---|---|---|---|---|
| `quan_tri_vien` | `nhan_canh_bao_sap_chan` | `BOOLEAN` | `NOT NULL DEFAULT true` | có sẵn (0036) |
| `quan_tri_vien` | `nhan_canh_bao_da_chan` | `BOOLEAN` | `NOT NULL DEFAULT false` | có sẵn (0036) |
| `quan_tri_vien` | `nhan_tom_tat_canh_bao_ip` | `BOOLEAN` | `NOT NULL DEFAULT true` | **mới** (AC-1) |

Không có khóa ngoại, index hay bảng mới. Cột thêm với `DEFAULT` hằng nên PostgreSQL không phải viết lại bảng, và bảng chỉ có vài dòng.

**Thay đổi theo lớp**:

| Package | Lớp | Thay đổi |
|---|---|---|
| `db/migration` | `V<n>__cong_tac_tom_tat_canh_bao_ip.sql` (dự kiến `V38__cong_tac_tom_tat_canh_bao_ip.sql`) | AC-1 |
| `auth.repository` | `TuyChonCanhBaoIp` | Thêm `boolean nhanTomTat` |
| `auth.repository` | `TuyChonCanhBaoIpRepository` | `DOC` đọc thêm cột; `capNhat` ghi thêm cột; `TONG_HOP` thêm `toi_tom_tat` (`coalesce(bool_or(...) FILTER (WHERE q.ma_nguoi_dung = :ma), false)`, như hai cột cũ) và `khac_tom_tat` (`count(*) FILTER`) với điều kiện `q.nhan_tom_tat_canh_bao_ip AND (q.nhan_canh_bao_sap_chan OR q.nhan_canh_bao_da_chan)`; `TongHopNguoiNhan` thêm hai trường |
| `auth.repository` | `VaiTroQuery` | `nguoiNhanTomTat()` thêm `AND q.nhan_tom_tat_canh_bao_ip` (AC-2) |
| `auth.dto` | `DoiTuyChonCanhBaoIpRequest` | Thêm `@NotNull Boolean nhanTomTat` (AC-5) |
| `auth.dto` | `TuyChonCanhBaoIpResponse` | Thêm `nhanTomTat`, `toiLaNguoiNhanTomTat`, `soNguoiKhacNhanTomTat` (AC-4) |
| `auth.service` | `TuyChonCanhBaoIpService` | Dựng `TuyChonCanhBaoIp` với ba giá trị; log INFO thêm trường; WARN của AC-7 |
| `auth.service` | `ChiTietTuyChonCanhBaoIp` | Không đổi mã; JSON có thêm `nhanTomTat` vì record `TuyChonCanhBaoIp` có thêm trường (AC-6) |
| `auth.service` | `ChanThuCanhBaoIp` | Hiện `chuThuong(MucCanhBaoIp)` và `html(MucCanhBaoIp)` (thư từng IP, gọi từ `EmailCanhBaoIp`, `EmailCanhBaoIpDaChan`) đi qua bản tập mức. Viết lại hai method một mức để dựng chân thư trực tiếp từ `link()` và một `lyDo(MucCanhBaoIp)` với đúng câu cũ (đầu ra không đổi từng byte). Đổi bản tập mức thành `chuThuongTomTat(Set<MucCanhBaoIp>)`, `htmlTomTat(Set<MucCanhBaoIp>)` dựng câu của AC-8 qua `lyDoTomTat(Set)`; `lyDo(Set)` cũ bị thay bởi `lyDoTomTat`. Phần dựng HTML (đoạn `<p>` nhỏ, escape, thẻ `<a>`) tách thành một hàm riêng dùng chung cho hai bản |
| `auth.service` | `EmailTomTatCanhBaoIp` | Gọi hai method `...TomTat` mới thay cho bản tập mức cũ |
| frontend | `frontend/src/lib/canh-bao-ip.ts` | Không đổi mã; kiểu tự cập nhật sau `pnpm gen:api` |
| frontend | `frontend/src/app/(app)/ho-so/cong-tac-canh-bao-ip.tsx` | **Mới**: `CongTac` chuyển sang, thêm prop tùy chọn `nhacThem?: string` có `id` riêng, chỉ nối vào `aria-describedby` khi có giá trị (AC-9) |
| frontend | `frontend/src/app/(app)/ho-so/khoi-canh-bao-ip.tsx` | Công tắc thứ ba; `gat` dựng ba giá trị và lấy `nhanTomTat` từ `moi.data` trong nhánh xác nhận; `refTomTat` và ánh xạ focus ba nhánh (AC-9, AC-10) |

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/auth/profile/ip-alerts` | GET | phiên | `nhanSapChan`, `nhanDaChan`, `nhanTomTat`, `toiLaNguoiNhanSapChan`, `toiLaNguoiNhanDaChan`, `toiLaNguoiNhanTomTat`, `soNguoiKhacNhanSapChan`, `soNguoiKhacNhanDaChan`, `soNguoiKhacNhanTomTat` | `@ChoPhep(QUAN_TRI_VIEN)` | 401, 403 |
| `/api/v1/auth/profile/ip-alerts` | PUT | `nhanSapChan: boolean` (req), `nhanDaChan: boolean` (req), `nhanTomTat: boolean` (req) | như GET | `@ChoPhep(QUAN_TRI_VIEN)` | 400 `VALIDATION_FAILED`, 401, 403 |
| Job `TomTatCanhBaoIpJob` | cron | không đổi | người nhận lọc thêm theo cột mới (AC-2) | không áp dụng | lỗi chỉ log |
| Thư tóm tắt | SMTP | không đổi | chân thư mới (AC-8) | tới người nhận tóm tắt | lỗi chỉ log |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| GET, PUT | `nhanTomTat` | cột `quan_tri_vien.nhan_tom_tat_canh_bao_ip` của người gọi |
| GET, PUT | `toiLaNguoiNhanTomTat` | `TONG_HOP`: `bool_or` trên dòng của người gọi với `DIEU_KIEN_NHAN_EMAIL` cộng điều kiện người nhận tóm tắt |
| GET, PUT | `soNguoiKhacNhanTomTat` | `TONG_HOP`: `count(*) FILTER` trên các dòng khác với cùng điều kiện |
| PUT | giá trị mới | body request, cả ba bắt buộc |
| PUT | mã người dùng | `authentication.getName()` (phiên), không từ body |
| PUT, nhật ký | `truoc` | `khoaVaDoc` (`SELECT ... FOR UPDATE`) |
| PUT, WARN AC-7 | "không còn ai nhận" | `TONG_HOP` đọc sau `UPDATE` trong cùng transaction |
| Gom | danh sách người nhận và phần của từng người | `nguoiNhanTomTat()` có thêm điều kiện cột mới, rồi `chiaThu` như cũ |
| Thư tóm tắt | câu chân thư | tập mức của các phần trong `ThuTomTat` của người đó (như 0037) |
| Thư tóm tắt | link hồ sơ | `app.public-url` + `/ho-so#ho-so-canh-bao-ip` |
| Giao diện | câu nhắc "chỉ gửi khi bật ít nhất một cảnh báo" | `hien.nhanSapChan` và `hien.nhanDaChan` (`hien` lấy từ `dangGui` khi đang lưu, từ `data` khi `dangGui` là `null` hoặc `"kiem-tra"`) |
| Giao diện, PUT sau "Vẫn tắt" | `nhanDaChan`, `nhanTomTat` | `moi.data` của `refetch` khi thành công, ngược lại giá trị đang có |

**Key invariants**:
- Người nhận tóm tắt ⊆ (người nhận "sắp bị chặn" ∪ người nhận "đã bị chặn"). Công tắc tóm tắt chỉ thu hẹp, không bao giờ làm ai nhận thêm thư.
- Định nghĩa người nhận tóm tắt chỉ có một: điều kiện trong `nguoiNhanTomTat()` và trong `TONG_HOP` phải giống nhau. Test ở AC-4 so số đếm với số thư thật sự gửi.
- Một `PUT` sinh nhiều nhất một dòng nhật ký, dù đổi bao nhiêu công tắc.
- Thư từng IP không đọc cột mới.

**Security model**: Chỉ Quản trị viên, chỉ dòng của chính mình (mã lấy từ phiên). Response chỉ lộ số đếm, không lộ ai đang nhận. Không có dữ liệu cá nhân mới; thư tóm tắt vẫn không chứa tài khoản bị dò hay địa chỉ của Quản trị viên khác.

**Configuration required**: không có biến môi trường hay thuộc tính mới.

**Critical test scenarios**:
- Mặc định: sau migration, Admin cũ có `nhanTomTat = true`; lấp trần, gom thì người nhận thư tóm tắt giống hệt 0037. Verifies **AC-1**, **AC-2**
- Tắt tóm tắt: A bật "sắp bị chặn" và tắt tóm tắt, B bật cả hai; IP thứ 11 bị bỏ, gom thì chỉ B nhận thư tóm tắt; dòng chờ vẫn được gán, dòng `tom_tat_canh_bao_ip` có `so_nguoi_nhan = 1`; trong cùng đợt, A vẫn nhận 10 thư "sắp bị chặn" riêng. Verifies **AC-2**, **AC-3**
- Không ai nhận: mọi Admin tắt tóm tắt thì dòng chờ vẫn gán, có WARN `không có người nhận`, `so_nguoi_nhan = 0`, không có thư; lần gom sau trong 60 phút không tạo thư dù có dòng chờ mới. Verifies **AC-2**, **AC-13**
- Kết hợp: C bật tóm tắt và chỉ "đã bị chặn"; có dòng chờ ở cả hai mức thì C nhận thư chỉ có phần đã chặn, chân thư là câu "... vượt trần và cảnh báo IP đã bị chặn." Verifies **AC-2**, **AC-8**
- GET, PUT: A tắt tóm tắt qua PUT, nhận 200 `nhanTomTat=false`, `toiLaNguoiNhanTomTat=false`; GET của B thấy `soNguoiKhacNhanTomTat` giảm 1. Admin bật tóm tắt nhưng tắt cả hai mức không được đếm. `soNguoiKhacNhanTomTat + (toiLaNguoiNhanTomTat ? 1 : 0)` bằng số thư tóm tắt thật sự gửi khi cả hai phần có IP. Verifies **AC-4**, **AC-5**
- Kiểm tra body: thiếu `nhanTomTat` hoặc `null` thì 400 `VALIDATION_FAILED`. Verifies **AC-5**
- Nhật ký: chỉ đổi `nhanTomTat` thì có đúng một dòng `AUTH_DOI_TUY_CHON_CANH_BAO_IP` với `truoc.nhanTomTat = true`, `sau.nhanTomTat = false`; đổi cả ba trong một PUT vẫn một dòng; PUT lại cùng giá trị thì không thêm dòng. Verifies **AC-6**
- WARN: người nhận tóm tắt cuối cùng tắt thì có WARN; còn người khác nhận thì không. Verifies **AC-7**
- Chân thư: ba biến thể câu của thư tóm tắt; `app.public-url` rỗng thì không có link; thư "sắp bị chặn" và "đã bị chặn" giữ nguyên chân thư. Verifies **AC-8**
- Phân quyền: Ban quản lý GET, PUT nhận 403; chưa đăng nhập 401; vai trò bị gỡ 403 `FORBIDDEN`. Verifies **AC-12**
- Giao diện (Vitest): công tắc thứ ba có nhãn, mô tả, dòng số người; gạt gửi PUT với ba giá trị và cả ba công tắc bị vô hiệu lúc lưu; tắt tóm tắt không mở hộp xác nhận; hai công tắc mức đều tắt thì hiện câu nhắc, câu nhắc nằm trong `aria-describedby`, và công tắc tóm tắt vẫn bật được; khi câu nhắc ẩn thì `aria-describedby` không chứa id của nó; `nhanTomTat=true` mà `toiLaNguoiNhanTomTat=false` vẫn hiển thị đúng dòng số người. Verifies **AC-9**
- Xác nhận với tab khác: `refetch` trong nhánh xác nhận trả `nhanTomTat=false` (tab khác vừa tắt) trong khi state cũ là `true`; bấm "Vẫn tắt" thì PUT gửi `nhanTomTat: false`. Verifies **AC-10**
- Bàn phím: Tab tới công tắc thứ ba, Space để gạt, lưu xong focus về đúng công tắc tóm tắt (không về "đã bị chặn"). Verifies **AC-10**, **AC-11**
- Hồi quy: test 0030 tới 0037 xanh sau các sửa cơ học; `openapi.json` chỉ thêm bốn trường; `PhanQuyenCoverageTest` xanh. Verifies **AC-13**

## Build plan

Cách làm Tracer Bullet: lát đầu đi xuyên migration, API, truy vấn gửi và giao diện với phần tối thiểu; các lát sau làm dày.

1. Đường mỏng: migration `V<n>` (AC-1); `TuyChonCanhBaoIp`, repository (`DOC`, `capNhat`), `DoiTuyChonCanhBaoIpRequest` và `TuyChonCanhBaoIpResponse` thêm `nhanTomTat`; service dựng ba giá trị; `nguoiNhanTomTat()` thêm điều kiện; `pnpm gen:api`; khối `/ho-so` có công tắc thứ ba tối thiểu (nhãn, mô tả) và `gat` gửi ba giá trị. Sửa cơ học các test có sẵn. Integration test: A tắt tóm tắt thì không nhận thư tóm tắt nhưng vẫn nhận thư "sắp bị chặn"; body thiếu `nhanTomTat` nhận 400. Thử tay bằng Mailpit. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-5**, **AC-12**
2. Làm dày backend: `TONG_HOP` và `TongHopNguoiNhan` thêm `toiLaNguoiNhanTomTat`, `soNguoiKhacNhanTomTat`; nhật ký với `nhanTomTat` và log INFO; WARN người cuối; `ChanThuCanhBaoIp` viết lại hai method một mức (đầu ra không đổi) rồi đổi bản tập mức thành bản tóm tắt, `EmailTomTatCanhBaoIp` dùng bản mới. Test số đếm khớp số thư gửi, nhật ký, WARN, ba biến thể chân thư, không ai nhận. Satisfies **AC-2**, **AC-4**, **AC-6**, **AC-7**, **AC-8**
3. Hoàn thiện giao diện và hồi quy: tách `CongTac` sang `cong-tac-canh-bao-ip.tsx` với prop `nhacThem`; dòng số người và câu nhắc khi hai mức đều tắt; focus trả về đúng công tắc; giữ hộp xác nhận 0036 với `nhanTomTat` hiện tại; test Vitest của khối; bàn phím và WCAG; chạy lại test 0030 tới 0037, kiểm `openapi.json` và `PhanQuyenCoverageTest`; cập nhật `README` (mục cảnh báo IP, nếu có nhắc thư tóm tắt) cho biết có thể tắt riêng. Satisfies **AC-9**, **AC-10**, **AC-11**, **AC-13**

## Consequences

**Positive**:
- Quản trị viên tắt được riêng thư gộp mà không mất cảnh báo từng IP, đúng nhu cầu ở scope.
- Không ai bị đổi hành vi khi deploy: mặc định `true` cộng luật "thêm một điều kiện" giữ nguyên người nhận của 0037.
- Dùng lại bảng, endpoint, loại nhật ký, truy vấn tổng hợp, `CongTac` và chân thư có sẵn; không có endpoint, bảng hay cấu hình mới.

**Negative / tradeoffs**:
- `PUT` bắt buộc ba trường là thay đổi phá vỡ hợp đồng: client gửi body hai trường sẽ nhận 400. Chấp nhận vì chỉ có frontend của dự án gọi và được deploy cùng lúc; tab cũ còn mở trước deploy sẽ báo "Không lưu được..." cho tới khi tải lại trang.
- Công tắc tóm tắt bật mà cả hai mức tắt thì không có tác dụng; giao diện chỉ nhắc, không ngăn. Người đọc nhật ký (qua API tra cứu nhật ký) có thể thấy `nhanTomTat = true` mà người đó không nhận thư nào.
- Mọi người có thể cùng tắt thư tóm tắt mà không bị hỏi; khi bị dò rải, chỉ còn WARN trong log, thư từng IP (tối đa 10 mỗi mức mỗi giờ) và trang `/chan-ip`.
- Dòng nhật ký cũ không có `nhanTomTat`, nên chi tiết trước và sau không đồng dạng giữa dòng cũ và mới.

**Neutral**:
- Một migration thêm cột với `DEFAULT` hằng, chạy ngay và hoàn tác bằng một migration ngược nếu cần.
- `khoi-canh-bao-ip.tsx` mất `CongTac` sang file mới.
- Nếu thêm một loại thư cảnh báo IP thứ tư, mẫu "một cột boolean mỗi loại" bắt đầu nặng; lúc đó nên cân nhắc bảng tùy chọn riêng.

## Follow-up

- [ ] Lúc build: chọn số `V` kế tiếp còn trống trên nhánh gốc (dự kiến `V38` nếu phiếu hỗ trợ merge trước), không trùng với `V36`, `V37` đang chờ.
- [ ] Sau `/develop`: `/sync` cập nhật `AGENTS.md` phù hợp và đánh dấu Follow-up "công tắc thứ ba" của 0037 là đã làm bởi 0040.
- [ ] Nếu sau này có thêm loại thư cảnh báo IP, xem lại qua `/architect` việc chuyển các cột công tắc sang bảng tùy chọn riêng.
