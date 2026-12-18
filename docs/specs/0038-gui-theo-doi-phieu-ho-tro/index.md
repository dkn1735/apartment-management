# 0038. Gửi & theo dõi phiếu yêu cầu hỗ trợ: cư dân gửi phiếu cho căn mình, xem danh sách theo căn, chi tiết có dòng thời gian lưu ở bảng riêng, BQL và kỹ thuật xem theo tòa

**Date**: 2026-12-18
**Status**: In Progress

## Summary

Spec này là đường mỏng đầu tiên của UC06 Service Desk. Cư dân đang cư trú gửi phiếu sự cố hoặc yêu cầu hỗ trợ cho căn mình (phân loại, tiêu đề, mô tả, vị trí tùy chọn), phiếu vào trạng thái `Chờ tiếp nhận` và BQL của tòa nhận email báo. Mọi cư dân của căn xem được danh sách và chi tiết phiếu của căn; BQL và kỹ thuật xem chi tiết trong tòa được gán. Dòng thời gian (các bước xử lý theo thời gian) lưu ở bảng mới `lich_su_phieu_ho_tro`, để UC07 sau này chỉ việc ghi thêm dòng. Mức ưu tiên, kỹ thuật viên và hạn SLA để UC07 điền; lát này trả các trường đó dưới dạng trống.

## Requirements

**User stories**:
- Là cư dân, tôi muốn gửi phiếu báo sự cố cho căn mình, để BQL biết và xử lý.
- Là cư dân, tôi muốn xem danh sách phiếu của căn theo trạng thái và mở chi tiết có dòng thời gian, để theo dõi tiến độ, kể cả phiếu người nhà đã gửi.
- Là BQL hoặc kỹ thuật viên, tôi muốn mở chi tiết một phiếu trong tòa mình phụ trách (từ link trong email), để nắm nội dung sự cố.

**Thuật ngữ**:
- *Căn của tôi*: `PhamViTruyCap.maCanHo()` của người gọi, tức các căn có lượt cư trú còn hiệu lực hôm nay theo `Clock` (spec 0006). Rỗng khi người gọi không còn cư trú.
- *Tòa của tôi*: `PhamViTruyCap.maToaNha()`, tức các tòa được gán trong `phan_cong_toa_nha` cho vai trò BQL, KT.
- *Tòa của phiếu*: tòa của `ma_can_ho` của phiếu (căn → tầng → tòa). Truy vấn đọc chi tiết của `hotro` nối `can_ho`, `tang` trong cùng câu SQL; luồng email lấy qua service công khai của `canho` (xem Decision).
- *Phạm vi phiếu* của người gọi: phiếu có `ma_can_ho` thuộc *căn của tôi* (khi người gọi có vai trò `CU_DAN`), hoặc *tòa của phiếu* thuộc *tòa của tôi* (khi người gọi có vai trò `BAN_QUAN_LY` hoặc `KY_THUAT`). Người nhiều vai trò thấy hợp của hai tập.
- *Chuẩn hóa chuỗi*: đổi NFC rồi cắt khoảng trắng đầu cuối; chuỗi rỗng sau khi cắt coi như thiếu.

**Acceptance criteria**:

*Gửi phiếu (API-UC06-01)*

- **AC-1**: `POST /api/v1/support-tickets`, `@ChoPhep(CU_DAN)`, body `{ maCanHo: string, phanLoaiSuCo: string, tieuDe: string, moTaChiTiet: string, viTri?: string }`. Thành công trả 201 `"Gửi phiếu yêu cầu hỗ trợ thành công"` với `ChiTietPhieuHoTro` (AC-8). Thứ tự: kiểm đầu vào (AC-2), rồi kiểm phạm vi (AC-3), rồi ghi. `bayGio` là `Instant.now(clock)` cắt về micro giây (`truncatedTo(ChronoUnit.MICROS)`, đúng độ chính xác của `TIMESTAMPTZ`). Trong một transaction: chèn một dòng `phieu_yeu_cau_ho_tro` với `ma_cu_dan` là mã cư dân của người gọi, `ma_can_ho`, `phan_loai_su_co`, `tieu_de`, `mo_ta_chi_tiet`, `vi_tri` đã chuẩn hóa, `thoi_gian_gui = bayGio` (từ `Clock`), `trang_thai_ticket = 'Chờ tiếp nhận'`, `muc_do_uu_tien = 'Trung bình'`; mọi cột UC07 (`ma_nvbql_dieu_phoi`, `ma_nv_ky_thuat`, `ma_sla`, `han_hoan_thanh_sla`, ...) để null. Cùng transaction chèn một dòng `lich_su_phieu_ho_tro` với `trang_thai = 'Chờ tiếp nhận'`, `thoi_diem` bằng đúng `thoi_gian_gui`, `ma_nguoi_thuc_hien` là người gọi, `ghi_chu` null. Mã `TK` + 8 số và `LSP` + 8 số do DB sinh; repository chèn bằng `JdbcClient` với `INSERT ... RETURNING` để lấy mã, không dựa vào cơ chế sinh mã của Hibernate.
- **AC-2**: Kiểm đầu vào, trả 400 `VALIDATION_FAILED` `"Dữ liệu không hợp lệ"` với một mục `errors` cho mỗi trường sai, theo thứ tự `maCanHo`, `phanLoaiSuCo`, `tieuDe`, `moTaChiTiet`, `viTri`. Sau chuẩn hóa: `maCanHo` thiếu; `phanLoaiSuCo` thiếu hoặc không thuộc `Kỹ thuật`, `An ninh`, `Vệ sinh`, `Dịch vụ`; `tieuDe` thiếu, ngắn hơn 5 hoặc dài hơn 200 ký tự; `moTaChiTiet` thiếu, ngắn hơn 10 hoặc dài hơn 4000 ký tự; `viTri` dài hơn 200 ký tự (`viTri` rỗng lưu null). Đếm ký tự theo code point sau NFC. Câu báo cố định cho từng luật (frontend dùng đúng các câu này khi kiểm phía client): `maCanHo` thiếu `"Vui lòng chọn căn hộ"`; `phanLoaiSuCo` thiếu hoặc sai `"Vui lòng chọn phân loại hợp lệ"`; `tieuDe` thiếu `"Vui lòng nhập tiêu đề"`, sai độ dài `"Tiêu đề dài từ 5 đến 200 ký tự"`; `moTaChiTiet` thiếu `"Vui lòng nhập mô tả"`, sai độ dài `"Mô tả dài từ 10 đến 4000 ký tự"`; `viTri` quá dài `"Vị trí dài tối đa 200 ký tự"`. Trường lạ trong body (ví dụ `mucDoUuTien`) bị bỏ qua, không lỗi, không lưu.
- **AC-3**: `maCanHo` hợp lệ về dạng nhưng không thuộc *căn của tôi* (không tồn tại, căn của người khác, hoặc người gọi không còn cư trú căn nào) trả 404 `NOT_FOUND` `"Không tìm thấy dữ liệu yêu cầu"` qua `PhamViTruyCap.yeuCauCanHo`, không chèn dòng nào. Người gọi có vai trò `CU_DAN` mà không có dòng `cu_dan` cũng nhận 404 này (phạm vi căn của họ rỗng theo `PhamViTruyCapService`). `ma_cu_dan` để ghi lấy qua method công khai mới của `auth` (ví dụ `maCuDanCua(maNguoiDung)` dựa trên `VaiTroQuery`), không đọc repository của `auth`.
- **AC-4**: Sau commit, gửi email báo phiếu mới tới mọi người dùng có vai trò BQL, tài khoản đang hoạt động, được gán *tòa của phiếu*. Người nhận và tòa của phiếu được tìm *trong* transaction tạo phiếu, trước khi phát sự kiện `PhieuHoTroDaGui { maTicket, maCanHo, phanLoaiSuCo, tieuDe, thoiGianGui, emailNguoiNhan[] }` (không mang mô tả); listener không đọc DB. Đang hoạt động nghĩa là `trang_thai_tai_khoan = 'Hoạt động'`. Gửi qua `common.email.EmailSender`, bằng `@TransactionalEventListener(AFTER_COMMIT)` trên bean `emailExecutor`, mỗi BQL một email riêng, theo khuôn `EmailCanhBaoIpListener`. Email gồm mã phiếu, căn, phân loại, tiêu đề, thời gian gửi (giờ Việt Nam) và link `{app.public-url}/phieu-ho-tro/{maTicket}`; không chứa mô tả chi tiết. Tòa chưa có BQL nào thì ghi log WARN (mã phiếu, mã tòa) và không gửi. Lỗi gửi email chỉ ghi log, không ảnh hưởng phiếu đã tạo, không thử lại.

*Danh sách phiếu của căn (API-UC06-03)*

- **AC-5**: `GET /api/v1/resident/support-tickets?maCanHo&trangThai&page&size`, `@ChoPhep(CU_DAN)`. Trả 200 `PageResponse<TomTatPhieuHoTro>` gồm mọi phiếu có `ma_can_ho` thuộc *căn của tôi*, kể cả phiếu do cư dân khác cùng căn gửi. `maCanHo` có thì chỉ lấy căn đó (ngoài *căn của tôi* thì 404 như AC-3). `trangThai` có thì (sau chuẩn hóa NFC) phải là một trong 6 giá trị của `chk_ticket_trangthai`, sai thì 400 với mục `errors` `trangThai` `"Trạng thái không hợp lệ"`. Bỏ trống tham số là "Tất cả". Sắp xếp cố định `thoi_gian_gui DESC, ma_ticket DESC`, không nhận `sort`. Phân trang theo spec 0001 (`page` từ 1, `size` mặc định 20, tối đa 100). *Căn của tôi* rỗng thì trả trang rỗng, 200.
- **AC-5a**: `GET /api/v1/resident/support-tickets/apartments`, `@ChoPhep(CU_DAN)`, trả 200 `ApiResponse.ok` với `data` là mảng *căn của tôi* (mã căn tăng dần, rỗng khi không còn cư trú). Mọi endpoint GET của spec cũng bọc `ApiResponse.ok`. Giao diện dùng nó cho ô chọn căn, bộ lọc căn và câu báo không còn cư trú.
- **AC-6**: Mỗi `TomTatPhieuHoTro` gồm `maTicket`, `maCanHo`, `phanLoaiSuCo`, `tieuDe`, `trangThai`, `mucDoUuTien`, `thoiGianGui`, `nguoiGui` (họ tên người gửi; null khi phiếu không có `ma_cu_dan`, chỉ gặp ở dữ liệu cũ).

*Chi tiết phiếu (API-UC06-04)*

- **AC-7**: `GET /api/v1/support-tickets/{maTicket}`, `@ChoPhep({CU_DAN, BAN_QUAN_LY, KY_THUAT})`. Phiếu ngoài *phạm vi phiếu* của người gọi, hoặc không tồn tại, hoặc `maTicket` sai định dạng `TK` + 8 số, đều trả 404 `NOT_FOUND` cùng message như AC-3. Trong phạm vi thì 200 với `ChiTietPhieuHoTro`.
- **AC-8**: `ChiTietPhieuHoTro` gồm các trường của AC-6, thêm `moTaChiTiet`, `viTri`, `maToaNha`, `kyThuatVien` (họ tên, null khi chưa giao), `hanHoanThanhSla`, `thoiGianHoanThanh`, `ketQuaTuanThuSla`, `lyDoTuChoiHoacTamHoan`, `ketQuaNghiemThu` (mỗi trường null khi chưa có), và `dongThoiGian`: mảng các bước `{ trangThai, thoiDiem, nguoiThucHien, ghiChu }` theo `thoi_diem ASC, ma_lich_su ASC` (rỗng với phiếu cũ không có người gửi). Các trường trên là cột trực tiếp của phiếu. Không trả `diem_danh_gia_hai_long`, `nhan_xet_danh_gia` (UC07-07 thêm sau).
- **AC-9**: `nguoiThucHien` của mỗi bước suy ra lúc đọc, xét theo đúng thứ tự này: người thực hiện có dòng `cu_dan` (bất kỳ cư dân nào, không chỉ người gửi) thì `"Cư dân {họ tên}"`; có vai trò BQL thì `"Ban quản lý"`; có vai trò kỹ thuật thì `"Kỹ thuật viên"`; còn lại `"Nhân viên vận hành"`. Không trả tên nhân viên trong dòng thời gian; tên kỹ thuật viên phụ trách chỉ có ở `kyThuatVien`.

*Giao diện*

- **AC-10**: Trang `/yeu-cau-ho-tro` (chỉ `CU_DAN`, bật `sanSang` trong ma trận, có ở menu): bảng phiếu của căn theo AC-5 và AC-6 với bộ lọc trạng thái (6 giá trị và "Tất cả"), bộ lọc căn chỉ hiện khi *căn của tôi* có hơn một căn, phân trang, nút "Gửi phiếu mới". Mỗi dòng mở trang chi tiết. Có trạng thái đang tải, lỗi và rỗng. Người không còn cư trú căn nào thấy câu `"Bạn chưa cư trú tại căn hộ nào nên chưa gửi được phiếu."` và không có nút gửi.
- **AC-11**: Trang `/yeu-cau-ho-tro/moi` (chỉ `CU_DAN`): form có nhãn cho mọi ô (căn hộ, phân loại, tiêu đề, mô tả, vị trí tùy chọn). Ô căn chọn sẵn khi chỉ một căn. Kiểm phía client cùng luật AC-2; lỗi 400 từ server gắn vào đúng ô theo `errors[].field` (`aria-describedby`, `aria-invalid`), focus nhảy tới ô lỗi đầu tiên. Nút gửi khóa trong lúc gửi để không tạo hai phiếu do bấm hai lần. Gửi thành công thì chuyển tới `/phieu-ho-tro/{maTicket}` và báo `"Đã gửi phiếu {maTicket}."`.
- **AC-12**: Trang `/phieu-ho-tro/[maTicket]` (cho `CU_DAN`, `BAN_QUAN_LY`, `KY_THUAT`, mục ẩn khỏi menu): hiện mọi trường của AC-8; trường UC07 còn trống hiện ghi chú (`"Chưa phân công"`, `"Chưa có hạn SLA"`, `"Chưa có kết quả"`), không ẩn. Dòng thời gian là danh sách có thứ tự (`<ol>`), mỗi bước có trạng thái, thời điểm giờ Việt Nam, người thực hiện, ghi chú. 404 hiện trang "Không tìm thấy phiếu" chung, không phân biệt không tồn tại với ngoài phạm vi.
- **AC-13**: Mọi trang mới dùng được hoàn toàn bằng bàn phím, focus nhìn thấy được, đủ tương phản (WCAG AA, theo `AGENTS.md`).

## Decision

**Chosen option**: Option 1: Phân hệ mới `hotro`, dòng thời gian ở bảng riêng `lich_su_phieu_ho_tro`, phạm vi tính lại bằng `PhamViTruyCapService`.

Thêm package `hotro` ngang hàng các phân hệ khác, migration `V36` thêm cột `vi_tri` và bảng `lich_su_phieu_ho_tro`; mọi đổi trạng thái của phiếu (lát này và UC07) đi qua một hàm ghi lịch sử duy nhất trong cùng transaction.

**Quyết định kỹ thuật chốt khi viết spec** (mỗi mục: lựa chọn, lý do, phương án thứ hai):
- **Tên package và mã lỗi**: `vn.edu.hust.chungcu.hotro`, mã lỗi riêng tiền tố `HOTRO_` (lát này chưa cần mã riêng nào, chỉ dùng `VALIDATION_FAILED`, `NOT_FOUND`). Ngắn, UC07 dùng chung package. Phương án hai: `servicedesk` (tiếng Anh, sai quy ước đặt tên nghiệp vụ).
- **Đường dẫn giao diện**: danh sách và form ở `/yeu-cau-ho-tro` (mục đã có sẵn trong ma trận, chỉ `CU_DAN`); chi tiết ở `/phieu-ho-tro/[maTicket]`, một mục ma trận mới `sanSang: false` với `vaiTro: ["CU_DAN", "BAN_QUAN_LY", "KY_THUAT"]`. Ma trận khớp theo `href` dài nhất, nên chi tiết không thể nằm dưới `/yeu-cau-ho-tro` mà vẫn cho BQL vào; trang `/dieu-phoi` của UC07 cũng sẽ link tới cùng chi tiết này. Phương án hai: thêm BQL, KT vào mục `/yeu-cau-ho-tro` (họ sẽ thấy mục "Yêu cầu hỗ trợ" của cư dân trên menu).
- **Ngoài phạm vi khi tạo phiếu trả 404, không phải lỗi gắn ô**: theo khuôn `PhamViTruyCap.yeuCauCanHo` có sẵn, không lộ căn nào tồn tại. Giao diện chỉ cho chọn căn trong phạm vi nên người dùng thật không gặp. Phương án hai: 400 gắn ô `maCanHo` (thân thiện hơn nhưng lệch quy ước của spec 0006).
- **Người nhận email**: thêm method công khai trong `auth` (cạnh `NhanVienToaNhaService`) trả email của BQL đang hoạt động được gán một tòa; `hotro` không đọc `PhanCongToaNhaRepository`. Phương án hai: truy vấn thẳng bảng phân công từ `hotro` (vi phạm ranh giới phân hệ).
- **Tòa của căn và ranh giới đọc**: luồng ghi (tạo phiếu, tìm người nhận email) đi qua service công khai: `canho` (thêm `maToaNhaCua(maCanHo)` nếu chưa có) và `auth`. Truy vấn *đọc* danh sách và chi tiết trong repository của `hotro` được nối bảng của phân hệ khác (`can_ho`, `tang`, `nguoi_dung_he_thong`, `cu_dan`, `nhan_vien_bql`, `nhan_vien_ky_thuat`) chỉ để lấy tên hiển thị, nhãn vai trò và lọc theo tòa trong một câu SQL, tránh N+1 (gọi lặp từng dòng). Không gọi repository của phân hệ khác, không đặt luật nghiệp vụ của phân hệ khác vào câu đọc này. Phương án hai: gọi service `auth`, `canho` cho từng dòng (sạch ranh giới hơn nhưng N+1 trên danh sách).
- **Không khóa, không idempotency key cho POST**: tạo phiếu không đụng tiền, trùng lặp do người dùng thì BQL từ chối ở UC07-03, và giao diện đã khóa nút. Phương án hai: `khoaYeuCau` UUID như 0027 (thêm cột, thêm khóa advisory, không đáng cho phiếu hỗ trợ).
- **`muc_do_uu_tien` vẫn trả trong DTO** dù luôn `'Trung bình'` ở lát này, để hợp đồng API ổn định khi UC07 đổi giá trị.

## Feature design

**Data model sketch** (migration `V36__phieu_ho_tro.sql`):

| Bảng | Cột | Kiểu | Ràng buộc |
|---|---|---|---|
| `phieu_yeu_cau_ho_tro` (có sẵn, V7) | `vi_tri` **mới** | `VARCHAR(200) COLLATE "vi-VN-x-icu"` | NULL |
| `lich_su_phieu_ho_tro` **mới** | `ma_lich_su` | `VARCHAR(30)` PK | `DEFAULT 'LSP' \|\| lpad(nextval('seq_lich_su_phieu_ho_tro')::text, 8, '0')`, `CHECK (ma_lich_su ~ '^LSP[0-9]{8}$')` |
| | `ma_ticket` | `VARCHAR(30)` NOT NULL | FK `fk_lichsu_ticket` tới `phieu_yeu_cau_ho_tro (ma_ticket)` |
| | `trang_thai` | `VARCHAR(40)` NOT NULL | CHECK cùng 6 giá trị của `chk_ticket_trangthai` |
| | `thoi_diem` | `TIMESTAMPTZ` NOT NULL | không DEFAULT (luôn ghi từ `Clock`) |
| | `ma_nguoi_thuc_hien` | `VARCHAR(30)` NOT NULL | FK `fk_lichsu_nguoidung` tới `nguoi_dung_he_thong (ma_nguoi_dung)` |
| | `ghi_chu` | `TEXT` NULL | |

Bổ sung trong `V36`: mỗi phiếu đã có mà có `ma_cu_dan` được chèn một dòng `Chờ tiếp nhận` với `ma_nguoi_thuc_hien = cu_dan.ma_nguoi_dung`, `thoi_diem = thoi_gian_gui`. Dữ liệu mẫu trong `db/seed` thêm dòng lịch sử tương ứng cho phiếu mẫu (kể cả các bước sau nếu phiếu mẫu ở trạng thái sau).

Index: `idx_lich_su_phieu_ho_tro_ticket_thoidiem (ma_ticket, thoi_diem)` (phủ khóa ngoại `ma_ticket`), `idx_lich_su_phieu_ho_tro_ma_nguoi_thuc_hien (ma_nguoi_thuc_hien)`. Khóa ngoại để RESTRICT mặc định (phiếu không bị xóa). Quan hệ: phiếu 1:N lịch sử; người dùng 1:N lịch sử. Cột có sẵn `ma_cu_dan`, `ma_can_ho` vẫn nullable ở DB (dữ liệu cũ, seed) nhưng service luôn điền cho phiếu mới. Thêm entity `PhieuYeuCauHoTro` (ánh xạ các cột cần dùng, Hibernate `validate`) và `LichSuPhieuHoTro`.

**State transitions**: lát này chỉ sinh trạng thái đầu `Chờ tiếp nhận`. Máy trạng thái đầy đủ (`Chờ tiếp nhận → Từ chối tiếp nhận | Đã giao việc → Đang xử lý ⇄ Tạm hoãn / Chờ vật tư → Đã hoàn thành`) thuộc UC07; mỗi chuyển phải ghi một dòng lịch sử qua cùng hàm.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/support-tickets` | POST | `maCanHo` (req), `phanLoaiSuCo` (req), `tieuDe` (req), `moTaChiTiet` (req), `viTri` (opt) | 201 `ChiTietPhieuHoTro` | `@ChoPhep(CU_DAN)` | 400 `VALIDATION_FAILED`, 404 `NOT_FOUND` |
| `/api/v1/resident/support-tickets` | GET | `maCanHo` (opt), `trangThai` (opt), `page`, `size` | 200 `PageResponse<TomTatPhieuHoTro>` | `@ChoPhep(CU_DAN)` | 400 `VALIDATION_FAILED`, 404 `NOT_FOUND` |
| `/api/v1/resident/support-tickets/apartments` | GET | không | 200 `string[]` (mã căn tăng dần, có thể rỗng) | `@ChoPhep(CU_DAN)` | không |
| `/api/v1/support-tickets/{maTicket}` | GET | `maTicket` (path) | 200 `ChiTietPhieuHoTro` | `@ChoPhep({CU_DAN, BAN_QUAN_LY, KY_THUAT})` | 404 `NOT_FOUND` |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Gửi phiếu | `ma_cu_dan` | `VaiTroQuery` của người gọi (`chiTiet().cuDan().maCuDan()`), như `PhamViTruyCapService` |
| Gửi phiếu | `thoi_gian_gui`, `lich_su.thoi_diem` | `Instant.now(clock)`, một giá trị dùng cho cả hai |
| Gửi phiếu | `trang_thai_ticket`, `muc_do_uu_tien` | hằng `'Chờ tiếp nhận'`, `'Trung bình'` (AC-1) |
| Gửi phiếu | `ma_nguoi_thuc_hien` | claim `sub` (`PhamViTruyCap.maNguoiDung()`) |
| Gửi phiếu | kiểm căn trong phạm vi | `PhamViTruyCap.maCanHo()` |
| Email | người nhận | method mới của `auth`: BQL đang hoạt động được gán tòa của phiếu |
| Email | tòa của phiếu | service công khai của `canho` từ `ma_can_ho` |
| Email | link | `app.public-url` + `/phieu-ho-tro/{maTicket}` |
| Email | thời gian gửi giờ Việt Nam | `thoi_gian_gui` đổi theo `app.timezone` |
| Danh sách | `nguoiGui` | `cu_dan.ma_nguoi_dung` → `nguoi_dung_he_thong.ho_ten` |
| Chi tiết | `maToaNha` | nối `can_ho` → `tang` |
| Chi tiết | `kyThuatVien` | `ma_nv_ky_thuat` → `nhan_vien_ky_thuat.ma_nguoi_dung` → `ho_ten`; null khi cột null |
| Chi tiết | `nguoiThucHien` | luật AC-9, nối `nguoi_dung_he_thong`, `cu_dan`, `nhan_vien_bql`, `nhan_vien_ky_thuat` theo `ma_nguoi_thuc_hien` |
| Chi tiết | phạm vi BQL, KT | `PhamViTruyCap.maToaNha()` so với tòa của phiếu |
| Giao diện | danh sách căn cho ô chọn và bộ lọc | endpoint mới `GET /api/v1/resident/support-tickets/apartments` (AC-5a) trả `PhamViTruyCap.maCanHo()`; chưa có API nào khác trả căn của cư dân |

**Key invariants**:
- Mỗi phiếu có người gửi có ít nhất một dòng lịch sử; dòng sớm nhất là `Chờ tiếp nhận` với `thoi_diem = thoi_gian_gui`.
- `lich_su` dòng mới nhất (theo `thoi_diem, ma_lich_su`) có `trang_thai` bằng `trang_thai_ticket` của phiếu. Mọi đổi trạng thái đi qua một hàm duy nhất ghi cả hai trong một transaction.
- Không dòng lịch sử nào bị sửa hay xóa (chỉ thêm).
- Phiếu mới luôn có `ma_cu_dan`, `ma_can_ho` khác null và căn thuộc phạm vi cư trú của người gửi lúc gửi.

**Security model**:
- Cư dân: gửi cho căn đang cư trú; xem danh sách và chi tiết mọi phiếu của căn đang cư trú hôm nay. Chuyển đi thì mất quyền xem phiếu cũ của căn đó.
- BQL, kỹ thuật: chỉ xem chi tiết phiếu thuộc tòa được gán; chưa có danh sách (UC07-01).
- Mọi vai trò khác, và mọi phiếu ngoài phạm vi: 404 giống không tồn tại (spec 0006). Vai trò không có trong `@ChoPhep`: 403 theo `GlobalExceptionHandler`.
- Dữ liệu cá nhân: họ tên cư dân gửi phiếu hiện cho cư dân cùng căn và nhân viên trong phạm vi; tên nhân viên BQL không lộ cho cư dân. Email không chứa mô tả chi tiết.
- Không ghi nhật ký kiểm toán (`lich_su_phieu_ho_tro` đã ghi ai, lúc nào).

**Configuration required**: không có biến môi trường mới; dùng lại cấu hình email và `APP_PUBLIC_URL` của spec 0010.

**Critical test scenarios**:
- Happy path: cư dân gửi phiếu hợp lệ, nhận 201 trạng thái `Chờ tiếp nhận`, phiếu hiện trong danh sách của mọi cư dân cùng căn, chi tiết có một bước `"Cư dân {họ tên}"`; BQL của tòa nhận email sau commit (Mailpit), verifies **AC-1**, **AC-4**, **AC-5**, **AC-8**, **AC-9**.
- Failure case: thiếu tiêu đề và mô tả quá ngắn trả 400 với hai mục `errors` đúng thứ tự, không có dòng nào trong hai bảng; transaction rollback (ví dụ lỗi chèn lịch sử) không gửi email, verifies **AC-2**, **AC-4**.
- Failure case: tòa chưa có BQL thì phiếu vẫn tạo, log WARN, không gửi, verifies **AC-4**.
- Auth/permission: cư dân căn khác, cư dân đã chuyển đi, BQL tòa khác, kỹ thuật tòa khác đều nhận 404 ở chi tiết; kế toán nhận 403; cư dân gửi cho căn không cư trú nhận 404, verifies **AC-3**, **AC-7**.
- Giao diện: lỗi server gắn vào đúng ô, focus nhảy tới ô lỗi đầu tiên; bấm gửi hai lần nhanh chỉ tạo một request, verifies **AC-11**.

## Build plan

Theo Tracer Bullet: lát đầu dựng một đường mảnh chạy thật từ DB tới giao diện (gửi phiếu và xem chi tiết), các lát sau làm dày danh sách, email, phạm vi nhân viên. Theo quy trình của scope: backend trước, `/check verify` backend, rồi frontend.

*Backend*

1. Đường mảnh: `V36__phieu_ho_tro.sql` (cột `vi_tri`, bảng và sequence `lich_su_phieu_ho_tro`, index, bổ sung lịch sử cho phiếu cũ, cập nhật seed), entity `PhieuYeuCauHoTro`, `LichSuPhieuHoTro`, package `hotro` (controller, service, repository, dto), `POST /api/v1/support-tickets` ghi phiếu và dòng lịch sử trong một transaction, `GET /api/v1/support-tickets/{maTicket}` cho cư dân trả `ChiTietPhieuHoTro` có dòng thời gian, satisfies **AC-1**, **AC-3**, **AC-7**, **AC-8**
2. Kiểm đầu vào và thứ tự `errors`, chuẩn hóa NFC, bỏ qua trường lạ, satisfies **AC-2**
3. Luật `nguoiThucHien` và các trường UC07 trả null, satisfies **AC-8**, **AC-9**
4. Phạm vi BQL, KT ở chi tiết (tòa của phiếu so với `maToaNha()`), satisfies **AC-7**
5. Danh sách `GET /api/v1/resident/support-tickets` với lọc căn, trạng thái, phân trang, sắp xếp cố định; endpoint căn của tôi, satisfies **AC-5**, **AC-5a**, **AC-6**
6. Email BQL sau commit: sự kiện `PhieuHoTroDaGui`, listener `AFTER_COMMIT` trên `emailExecutor`, method người nhận trong `auth`, tòa của căn qua `canho`, log WARN khi không có BQL, satisfies **AC-4**
7. `PhanQuyenCoverageTest` xanh, sinh lại `docs/api/openapi.json`, integration test Testcontainers cho ba endpoint và unit test service với fake, `mvnw verify`, satisfies **AC-1** đến **AC-9**

*Frontend*

8. Đường mảnh: bật mục `/yeu-cau-ho-tro` (icon, `moTa`), thêm mục ẩn `/phieu-ho-tro`, `pnpm gen:api`, trang `/yeu-cau-ho-tro/moi` gửi phiếu rồi chuyển tới `/phieu-ho-tro/[maTicket]` hiện chi tiết và dòng thời gian, satisfies **AC-11**, **AC-12**
9. Lỗi gắn ô, focus ô lỗi đầu tiên, khóa nút khi gửi, chọn sẵn căn, satisfies **AC-11**, **AC-13**
10. Trang danh sách `/yeu-cau-ho-tro` với bộ lọc, phân trang, trạng thái tải, lỗi, rỗng, câu cho người không còn cư trú, satisfies **AC-10**, **AC-13**
11. Ghi chú cho trường UC07 trống, trang 404 chung, kiểm bằng bàn phím; Vitest cho form và danh sách; `pnpm lint`, `typecheck`, `build`, satisfies **AC-12**, **AC-13**

## Consequences

**Positive**:
- UC07 có sẵn chỗ ghi các bước xử lý và một DTO chi tiết ổn định; chỉ cần thêm endpoint đổi trạng thái gọi hàm ghi lịch sử.
- Dòng thời gian chính xác cả khi tạm hoãn nhiều lần, không phụ thuộc nhật ký kiểm toán.
- Phạm vi dùng lại hoàn toàn `PhamViTruyCapService`, không thêm luật quyền mới.

**Negative / tradeoffs**:
- Hai nguồn trạng thái (`trang_thai_ticket` và dòng lịch sử mới nhất) phải luôn khớp; một đường ghi quên gọi hàm chung sẽ làm lệch. Cần test bất biến ở UC07.
- BQL, KT chưa có danh sách nên chỉ vào chi tiết qua link email hoặc gõ đường dẫn, cho tới khi UC07-01 xong.
- Không chặn spam phía server; một cư dân có thể tạo nhiều phiếu rác (BQL từ chối ở UC07).
- Khóa nút chỉ chặn bấm hai lần; nếu mạng đứt sau khi server đã lưu và cư dân gửi lại, sẽ có phiếu trùng. Chấp nhận vì không đụng tiền, BQL từ chối phiếu trùng ở UC07-03.
- Cư dân chuyển đi mất quyền xem phiếu cũ; người gửi cũng vậy.
- Email không thử lại khi SMTP lỗi; BQL có thể bỏ lỡ phiếu cho tới khi có danh sách UC07.

**Neutral**:
- Thêm một migration `V36` và một sequence `LSP`.
- Body mẫu của đặc tả có `mucDoUuTien`; lát này bỏ qua trường đó, cần ghi trong mô tả OpenAPI.

## Follow-up

- [ ] UC07 (điều phối SLA): mọi endpoint đổi trạng thái gọi hàm ghi lịch sử chung, thêm test bất biến "dòng lịch sử mới nhất khớp trạng thái phiếu".
- [ ] Tính năng 41 (tệp đính kèm): đặt ô đính tệp trên `/yeu-cau-ho-tro/moi` và vùng tệp trên `/phieu-ho-tro/[maTicket]`.
- [ ] Cân nhắc trần số phiếu `Chờ tiếp nhận` mỗi căn nếu thực tế có spam.
- [ ] Cân nhắc cho Ban quản trị xem chi tiết phiếu toàn khu khi làm báo cáo chất lượng dịch vụ.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).
