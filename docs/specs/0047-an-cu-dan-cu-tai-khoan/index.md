# 0047. Ẩn cư dân cũ khỏi danh sách tài khoản của tòa

**Date**: 2026-12-23
**Status**: Accepted

## Summary

Người đã chuyển đi hiện nằm mãi trong danh sách `/tai-khoan` của BQL tòa cũ. Spec này mặc định ẩn cư dân đã rời tòa hơn 90 ngày, và thêm ô đánh dấu "Hiện cả cư dân cũ" để xem lại khi cần. Đây chỉ là cách lọc danh sách: BQL vẫn mở được chi tiết và thao tác như trước, còn Quản trị viên (Admin) luôn thấy đủ. Không cần migration, vì hồ sơ hết hiệu lực luôn có sẵn ngày kết thúc.

## Requirements

**User stories**:
- Là BQL, tôi muốn danh sách tài khoản mặc định chỉ có người còn liên quan tới tòa của mình, để tìm và đọc nhanh hơn.
- Là BQL, tôi muốn xem lại cư dân cũ khi còn việc phải xử lý với họ.
- Là Admin, tôi muốn danh sách luôn đủ mọi tài khoản.

**Thuật ngữ** (dùng trong mọi AC):
- *Hôm nay*: ngày hiện tại theo bean `Clock` (múi giờ `app.timezone`).
- *Hồ sơ còn tính*: hồ sơ `Hợp lệ` hoặc `Chờ xác minh` (không xét ngày, nên đề nghị còn chờ mà đã qua ngày kết thúc vẫn tính, vì BQL còn việc phải xử lý), hoặc hồ sơ `Hết hiệu lực` có `ngay_ket_thuc` từ hôm nay trừ 90 ngày trở về sau. Đúng 90 ngày thì còn tính, 91 ngày thì không.
- *Tòa đang xét*: tòa trong `maToaNha` nếu đang lọc theo tòa; nếu không thì mọi tòa của BQL (spec 0042). Người vừa là BQL vừa có `BAN_QUAN_TRI` hoặc `KE_TOAN` mà không lọc tòa thì xét mọi tòa trong khu.
- *Cư dân cũ*: cư dân có hồ sơ được tính (spec 0042) ở tòa đang xét, nhưng không có hồ sơ còn tính nào ở các tòa đó. Cư dân chưa có hồ sơ không phải cư dân cũ.

**Acceptance criteria**:
- **AC-1**: Với người gọi không có `QUAN_TRI_VIEN`, `GET /api/v1/accounts` mặc định không trả cư dân cũ. `totalElements` và mọi trang đếm theo đúng tập đang hiện. Luật ẩn ghép AND với phạm vi và mọi bộ lọc sẵn có, kể cả `q`.
- **AC-2**: Cư dân có ít nhất một hồ sơ còn tính ở tòa đang xét vẫn hiện, kể cả khi có thêm hồ sơ cũ quá mốc. Cư dân chưa có hồ sơ vẫn hiện như spec 0042.
- **AC-3**: Luật xét theo từng tòa. Người đã rời tòa A hơn 90 ngày và đang ở tòa B thì:
  - BQL chỉ phụ trách A: mặc định không thấy.
  - BQL phụ trách B: vẫn thấy.
  - BQL phụ trách cả A và B: thấy khi không lọc tòa hoặc lọc B, không thấy khi lọc A.
- **AC-4**: Người vừa là BQL vừa có `BAN_QUAN_TRI` hoặc `KE_TOAN` cũng bị ẩn cư dân cũ mặc định: không lọc tòa thì chỉ ẩn người không còn hồ sơ còn tính ở bất kỳ tòa nào, lọc tòa thì xét tòa đó.
- **AC-5**: `GET /api/v1/accounts` nhận thêm tham số không bắt buộc `hienCuDanCu`. Đúng chữ `true` thì không ẩn, kết quả giống hệt trước spec này. Đúng chữ `false` hoặc rỗng thì như không gửi. Giá trị khác (kể cả `TRUE`) trả 400 `VALIDATION_FAILED` với lỗi ở ô `hienCuDanCu` "Giá trị lọc không hợp lệ", gom chung với các lỗi 400 khác và đứng cuối danh sách lỗi.
- **AC-6**: Với người có `QUAN_TRI_VIEN` (kể cả khi có thêm `BAN_QUAN_LY`), không bao giờ ẩn cư dân cũ. `hienCuDanCu` hợp lệ được nhận nhưng không đổi kết quả; giá trị sai vẫn trả 400. Admin mở link có `hienCuDanCu=true` thì giao diện giữ tham số trên URL.
- **AC-7**: Ẩn không đổi phạm vi. BQL tòa cũ vẫn mở được chi tiết và làm mọi thao tác ghi của spec 0042 trên cư dân cũ. Ô chọn cư dân và bước thêm hồ sơ cư trú (`/ho-so-cu-tru`) không đổi. Trường `toaNha` vẫn liệt kê mọi tòa như cũ.
- **AC-8**: Trên `/tai-khoan`, người xem không phải Admin thấy ô đánh dấu "Hiện cả cư dân cũ" trong khung lọc, kèm dòng gợi ý "Cư dân đã rời tòa hơn 90 ngày". Admin (`vaiTro` có `QUAN_TRI_VIEN`) không thấy ô này, và ô chưa hiện khi hồ sơ người dùng chưa tải xong. Đánh dấu thì URL có `hienCuDanCu=true`, bỏ đánh dấu thì xóa tham số; cả hai đều về trang 1, giữ các bộ lọc khác và thêm một mục vào lịch sử trình duyệt. Nút "Xóa bộ lọc" hiện cả khi URL chỉ có `hienCuDanCu` (với mọi vai trò), và bấm vào thì đưa ô về chưa đánh dấu.
- **AC-9**: Khi danh sách rỗng mà cư dân cũ có thể đang bị ẩn (hồ sơ người dùng đã tải xong và người xem không phải Admin, chưa bật hiện, không lọc "Chưa có hồ sơ"), khung rỗng có thêm câu "Cư dân đã rời tòa hơn 90 ngày đang được ẩn." và nút "Hiện cả cư dân cũ". Bấm nút giống đánh dấu ô, giữ nguyên từ khóa và bộ lọc. Giao diện không khẳng định có người bị ẩn khớp hay không.
- **AC-10**: Ô đánh dấu và nút dùng được bằng bàn phím, focus nhìn thấy được. Ô có nhãn bấm được, và dòng gợi ý gắn bằng `aria-describedby`. Sau khi bấm nút trong khung rỗng, focus chuyển về ô đánh dấu, vì nút biến mất. Kiểm tra axe không có lỗi.
- **AC-11**: Dữ liệu mẫu có cư dân cũ `0900000016` ("Đinh Cư Dân Cũ"), hồ sơ `Hết hiệu lực` ở B-0201 kết thúc 2025-06-30. BQL tòa B `0900000011` mặc định không thấy người này, bật hiện thì thấy, và mở được chi tiết. BQL tòa A `0900000002` không thấy trong cả hai trường hợp. Admin luôn thấy.

## Decision

**Chosen option**: Option 1: Lọc lúc đọc, tính từ `ngay_ket_thuc`.

Các quyết định nhỏ đi kèm:
- **Điều kiện ẩn đứng riêng, không trộn vào điều kiện phạm vi.** Một bên là bảo mật, một bên là cách hiển thị. Phương án sau nó là thay luôn điều kiện phạm vi, chạy nhẹ hơn chút nhưng dễ làm lệch quyền khi sửa sau này.
- **Mốc 90 ngày là hằng số**, một ở backend và một ở frontend, có chú thích trỏ sang nhau. Phương án sau nó là cấu hình, nhưng câu chữ trên giao diện sẽ dễ lệch với server.
- **Ngày mốc tính ở service** từ `Clock` rồi truyền vào SQL, không dùng `CURRENT_DATE`, để test đặt được giờ.
- **Khung rỗng nhắc chung, không đếm số người bị ẩn.** Phương án sau nó là trả số đếm, nhưng cần thêm truy vấn và trường API.

## Feature design

**Data model sketch**: không đổi schema, không có migration. Luật ẩn đọc thêm cột `ho_so_cu_tru.ngay_ket_thuc` (DATE, luôn có khi `Hết hiệu lực`), cùng các bảng spec 0042 đang nối.

**Thành phần backend** (phân hệ `auth`):
- `ToaCuDanQuery`: thêm hai đoạn SQL dùng lại `HO_SO_TINH`: có hồ sơ còn tính ở bất kỳ tòa nào, và có hồ sơ còn tính trong các tòa của một tham số. Điều kiện thêm là `(h.trang_thai_ho_so <> 'Hết hiệu lực' OR h.ngay_ket_thuc >= :<mốc>)`. `coToaTrong`, `chuaCoHoSo` và `toaCua` không đổi.
- `TaiKhoanQuery.BoLocTaiKhoan`: thêm `LocalDate mocCuDanCu`; `null` là không ẩn.
- `TaiKhoanQuery.DieuKien`: khi `mocCuDanCu` khác `null`, ghép thêm AND `(chuaCoHoSo OR <có hồ sơ còn tính ở tòa đang xét>)`. Tòa đang xét chọn theo bảng dưới.
- `TaiKhoanTraCuuService`: hằng `SO_NGAY_AN_CU_DAN_CU = 90`; đọc và kiểm `hienCuDanCu` sau `chuaPhanCongToa`; tính mốc. File đang 187 dòng và đã đọc hai cờ `true`/`false` giống nhau, nên gom phần đọc cờ vào một hàm riêng để còn dưới khoảng 200 dòng.
- `TaiKhoanController`: thêm tham số `hienCuDanCu` kiểu `String`, có mô tả OpenAPI.

Xét các dòng từ trên xuống, dừng ở dòng khớp đầu tiên. "Phạm vi toàn khu" là `phamViToa.toanBo()`, gồm cả BQL kiêm BQT hoặc kế toán chưa được gán tòa nào.

| Trường hợp (người gọi không phải Admin) | Điều kiện ẩn ghép thêm |
|---|---|
| `hienCuDanCu=true` hoặc `chuaCoHoSo=true` | không ghép |
| Có `maToaNha` | có hồ sơ còn tính ở tòa đó |
| Không lọc tòa, phạm vi toàn khu | có hồ sơ còn tính ở bất kỳ tòa nào |
| Không lọc tòa, BQL có tòa được gán | có hồ sơ còn tính ở các tòa của BQL |
| Không lọc tòa, BQL chưa được gán tòa | không ghép (phạm vi chỉ còn cư dân chưa có hồ sơ) |

**Thành phần frontend** (`frontend/src/app/(app)/tai-khoan/`):
- `lib/tai-khoan.ts`: hằng `SO_NGAY_AN_CU_DAN_CU = 90`, dùng cho mọi câu chữ có con số này.
- `bo-loc-tai-khoan.tsx`: thêm `hienCuDanCu` vào `THAM_SO_LOC`; ô `Checkbox` với `Label` có sẵn, hiện khi `laAdmin === false`. Ô được đánh dấu chỉ khi URL đúng là `true`.
- `tai-khoan-view.tsx`: khung rỗng theo AC-9. Tiêu đề "Không có tài khoản nào khớp bộ lọc" không tính riêng `hienCuDanCu` là một bộ lọc, vì nó chỉ làm danh sách rộng ra.

**State transitions**: không có trạng thái được lưu. Một cư dân tự thành cư dân cũ của tòa vào ngày thứ 91 sau `ngay_ket_thuc`, và tự hiện lại khi có hồ sơ còn tính mới ở tòa đó.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts` | GET | như spec 0008, 0042, 0044; thêm `hienCuDanCu` (chuỗi, không bắt buộc) | `PageResponse<TaiKhoanTomTat>`, hình dạng không đổi | Admin, BQL (phạm vi spec 0042) | 400 `VALIDATION_FAILED`, 404 `NOT_FOUND` (tòa ngoài phạm vi) |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Danh sách | hôm nay | `LocalDate.now(clock)` |
| Danh sách | mốc ẩn | hôm nay trừ `SO_NGAY_AN_CU_DAN_CU` |
| Danh sách | ngày rời tòa | `ho_so_cu_tru.ngay_ket_thuc` |
| Danh sách | người gọi là Admin | `NguoiQuanLy.laAdmin` |
| Danh sách | tòa đang xét | `maToaNha` đã kiểm, hoặc `TaiKhoanPhamViService.phamViToa` |
| Danh sách | bật hiện | query param `hienCuDanCu` |
| Giao diện | hiện ô đánh dấu hay không | `vaiTro` của `useHoSo()` |
| Giao diện | trạng thái ô đánh dấu | tham số `hienCuDanCu` trên URL |
| Giao diện | số 90 trong câu chữ | hằng ở `lib/tai-khoan.ts` |

**Key invariants**:
- Điều kiện ẩn chỉ làm danh sách hẹp đi, không bao giờ cho thấy tài khoản ngoài phạm vi của spec 0042.
- Người gọi bị áp luật ẩn luôn là BQL (endpoint chỉ mở cho Admin và BQL), và phạm vi của họ chỉ có cư dân thuần. Vì vậy điều kiện ẩn không thể bỏ sót tài khoản nhân viên không có dòng `cu_dan`.
- `kiemThay`, `trongPhamViToa` và ô chọn cư dân không đọc mốc ẩn.
- Câu đếm và câu lấy trang dùng chung một `BoLocTaiKhoan`, nên cùng một mốc ngày.
- Không sinh `IN` với danh sách tòa rỗng. Số truy vấn của danh sách vẫn tối đa năm.

**Security model**: không đổi so với spec 0042. Ẩn không phải phân quyền: BQL luôn bật hiện được mọi người trong phạm vi của mình. Dữ liệu cá nhân không lộ thêm.

**Critical test scenarios**:
- Luồng chính: BQL tòa B mặc định không thấy cư dân cũ, bật `hienCuDanCu=true` thì thấy; `totalElements` khớp ở cả hai lần, kiểm **AC-1**, **AC-5**
- Biên ngày: hồ sơ kết thúc đúng 90 ngày trước thì hiện, 91 ngày thì ẩn, kiểm **AC-1**, **AC-2**
- Trạng thái: hồ sơ cũ quá mốc cộng một hồ sơ `Hợp lệ` hoặc `Chờ xác minh` cùng tòa thì hiện; chưa có hồ sơ, hoặc chỉ có `Từ chối`, `Đã hủy` thì hiện, kiểm **AC-2**
- Hai tòa: người rời A và đang ở B, với ba kiểu BQL và ô lọc tòa, kiểm **AC-3**
- Ngày đặc biệt: hồ sơ `Hết hiệu lực` có ngày kết thúc ở tương lai thì hiện; kết thúc hồ sơ với ngày lùi quá 90 ngày thì ẩn ngay; `Chờ xác minh` đã qua ngày kết thúc thì hiện, kiểm **AC-1**, **AC-2**
- Nhiều vai trò: BQL kiêm kế toán, có và chưa được gán tòa, không lọc tòa và lọc tòa A, kiểm **AC-4**
- Giá trị sai: `TRUE` trả 400 với cả BQL và Admin; gửi cùng lỗi khác thì lỗi này đứng cuối, kiểm **AC-5**, **AC-6**
- Quyền: Admin và Admin kiêm BQL luôn thấy cư dân cũ; BQL tòa cũ mở chi tiết và đặt lại mật khẩu cho cư dân cũ được; BQL tòa khác vẫn nhận 404; ô chọn cư dân vẫn tìm ra cư dân cũ, kiểm **AC-6**, **AC-7**
- BQL chưa gán tòa: danh sách không lỗi, chỉ có cư dân chưa có hồ sơ, kiểm **AC-1**, **AC-2**
- Hiệu năng: test 5000 cư dân sẵn có, thêm lần chạy với mốc ẩn, vẫn dưới 2 giây, kiểm **AC-1**
- Giao diện: ô theo từng vai trò và lúc đang tải, URL, về trang 1, "Xóa bộ lọc" khi chỉ có `hienCuDanCu`, Admin mở link có tham số, kiểm **AC-6**, **AC-8**
- Khung rỗng: có câu nhắc và nút đúng điều kiện, không có với Admin và lúc đang tải, giữ `q` khi bấm, focus về ô đánh dấu, axe sạch, kiểm **AC-9**, **AC-10**
- Seed: các khẳng định của AC-11, chạy seed hai lần không nhân đôi, kiểm **AC-11**

## Build plan

Theo Tracer Bullet: bước 1 và 2 cho luật chạy thật từ database tới API, bước 3 nối lên giao diện, bước 4 làm dày trường hợp rỗng.

1. **Đường mỏng ở backend.** Đoạn SQL trong `ToaCuDanQuery`, `mocCuDanCu` trong `BoLocTaiKhoan`, tham số `hienCuDanCu` ở service và controller; test biên ngày, trạng thái, hai tòa, nhiều vai trò, Admin và phạm vi không đổi, satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-6**, **AC-7**.
2. **Seed, hiệu năng và hợp đồng.** Thêm `0900000016` (CCCD `001026000016`, `Khách thuê`, `Tạm trú`, từ 2025-01-01 tới 2025-06-30, BQL `0900000011` xác minh) vào `R__seed_07_phan_cong.sql`; sửa các phép đếm bị ảnh hưởng trong `SchemaMigrationTest`; thêm lần chạy có mốc ẩn vào test hiệu năng; ghi lại `docs/api/openapi.json`, satisfies **AC-1**, **AC-5**, **AC-11**.
3. **Ô đánh dấu trên giao diện.** `pnpm gen:api`, hằng 90 ngày, ô "Hiện cả cư dân cũ" nối với URL và "Xóa bộ lọc"; test Vitest, satisfies **AC-8**, **AC-10**.
4. **Khung rỗng.** Câu nhắc, nút bật hiện và chuyển focus; test Vitest kèm axe, satisfies **AC-9**, **AC-10**.

## Consequences

**Positive**:
- Danh sách mặc định của BQL chỉ còn người đang liên quan tới tòa, và không dài mãi.
- Không có migration, job hay cấu hình mới.

**Negative / tradeoffs**:
- BQL có thể tưởng một người không có tài khoản vì họ đang bị ẩn. Khung rỗng có nhắc, nhưng khi tìm ra vài người khác thì chỉ còn ô đánh dấu báo hiệu.
- Người còn nợ phí mà rời tòa quá 90 ngày cũng bị ẩn. Màn hình phí không đổi, nên vẫn tra được khoản nợ ở đó.
- BQL chưa được gán tòa vẫn thấy câu nhắc ở khung rỗng dù không có ai bị ẩn. Chấp nhận, vì hiếm gặp và bấm nút không gây hại.
- Khi đã bật hiện, bảng chưa cho biết ai là cư dân cũ.
- Kết thúc hồ sơ với ngày đã qua hơn 90 ngày thì người đó bị ẩn ngay.
- Mốc 90 nằm ở hai hằng số, đổi thì phải sửa cả hai.

**Neutral**:
- Link `/tai-khoan` BQL đã lưu từ trước giờ cho danh sách ngắn hơn, vì mặc định đã đổi.
- `BoLocTaiKhoan` và `danhSach` thêm một tham số, nên các test gọi trực tiếp phải cập nhật.

## Follow-up

- [ ] Nếu BQL hay bật hiện và khó phân biệt, cân nhắc nhãn "Cư dân cũ" cạnh tên tòa (cần thêm một trường trong API).
