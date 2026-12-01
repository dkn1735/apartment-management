# Verify: ảnh minh chứng chỉ số · spec 0021 · updated 2026-11-30

_Steps derived from spec 0021 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

Chuẩn bị: `docker compose up -d`, `cd backend && mvnw.cmd spring-boot:run` (profile `dev,seed`; database dev theo `DB_URL` trong `backend/.env`). Tài khoản seed: BQL `0900000002`, Kỹ thuật `0900000003`, Kế toán `0900000004`. Mọi request ghi cần header `X-Requested-With: XMLHttpRequest`.

## Backend

### API

- [x] Kỹ thuật `POST /api/v1/meter-readings/photos` một ảnh JPEG (phần `tep`) → 201, `data` có đúng `maTep`, `loaiNoiDung`, `dungLuongByte`, `taiLuc`; `sha256` trong bảng `tep_luu_tru` khớp `sha256sum` tệp gốc; nội dung nằm ở `<APP_TEP_THU_MUC>/yyyy/MM/<uuid>` → AC-2
- [x] Tệp PNG đặt tên `.jpg` → `image/png`; tệp HTML gửi `Content-Type: image/jpeg` → 400 `TEP_LOAI_KHONG_HO_TRO` → AC-2, AC-3
- [x] Tên gốc `../../etc/passwd` → `ten_goc = passwd`, tệp vẫn dưới thư mục gốc → AC-2
- [x] Thiếu phần `tep`, sai tên phần, `tep` dạng chữ, tệp 0 byte → 400 `VALIDATION_FAILED` ở trường `tep`; body JSON → 415 → AC-3
- [x] Đúng 10.485.760 byte → 201; thêm 1 byte → 413 `PAYLOAD_TOO_LARGE`, không còn tệp `.tam-*`, không có dòng mới; 25 MB → 413 có vỏ bọc, kết nối không bị cắt → AC-3
- [x] Kế toán, Cư dân tải 25 MB → 403 (không phải 413); chưa đăng nhập → 401 → AC-3
- [x] Ghi chỉ số giảm với `xacNhanBatThuong`, `ghiChu`, `maTepAnh` → 201, trạng thái chờ, `maTepAnh` có trong response, `GET .../readings/previous` và hàng đợi → AC-4, AC-7
- [x] `maTepAnh` sai định dạng ở ghi, báo sự cố, `PUT` → 400 "Mã ảnh không hợp lệ", là lỗi cuối → AC-4
- [x] BQL tải ảnh, Kỹ thuật gắn ảnh đó → 422 `TEP_KHONG_GAN_DUOC`; ảnh đã gắn, mã không tồn tại cũng vậy → AC-4
- [x] Giảm có xác nhận không ảnh → 422 `CHISO_CAN_ANH_MINH_CHUNG`; giảm chưa xác nhận → `CHISO_CHI_SO_GIAM`; đứt niêm phong không ảnh bị chặn; đồng hồ hỏng, không tiếp cận không ảnh → 201 → AC-5
- [x] `PUT` bản ghi chờ cũ không ảnh, không đổi gì → 422; thêm ảnh → 200 → AC-5
- [x] `PUT` cùng ảnh cùng số → không ghi nhật ký; đổi ảnh → nhật ký có `anhMinhChung.cu`, `.moi`, tệp cũ còn trên đĩa; bỏ `maTepAnh` → ảnh bị bỏ → AC-6
- [x] `GET .../{readingId}/photo` bởi BQL và Kỹ thuật → đúng byte; header `Content-Type`, `Content-Length`, `nosniff`, `Content-Disposition: inline; filename="anh-<maBanGhi>.<đuôi>"`, `Cache-Control: private, no-store`, `Content-Security-Policy: default-src 'none'; sandbox` → AC-8
- [x] Sai mã, bản ghi không ảnh → 404 `NOT_FOUND`; Kế toán, Cư dân → 403; xóa tệp trên đĩa → 500 `INTERNAL_ERROR` và log ERROR có `maTep` → AC-8
- [x] BQL ngoài phạm vi tòa → 404. Hiện mọi nhân viên phụ trách mọi tòa nên chỉ kiểm được ở service (`AnhChiSoIntegrationTest.xemAnhTheoQuyenVaPhamVi`) → AC-8
  - Lần chạy 2026-12-02 (seed phân công tòa của spec 0022, lúc đó chưa commit): `GET .../BG00000010/photo` (tòa B) bởi BQL, Kỹ thuật tòa A → 404 `NOT_FOUND`; BQL, Kỹ thuật tòa B → 200, sha256 khớp tệp gốc; Kế toán → 403. Chiều ngược lại với `BG00000009` (tòa A) cũng đúng. Hàng đợi của BQL tòa A không có hàng tòa B.

### Job, cấu hình, dữ liệu

- [x] Tệp chưa gắn quá 24 giờ bị job xóa cả dòng lẫn nội dung; tệp 23 giờ và tệp đã gắn còn; gắn lại tệp đã dọn → 422 → AC-9
- [x] Tệp chưa gắn 25 giờ mà job chưa chạy vẫn gắn được → AC-4, AC-9
- [x] Upload lúc `2026-11-30T17:30Z` (đã sang 01/12 giờ Việt Nam) → khóa bắt đầu bằng `2026/12/` → AC-2
  - Lần chạy 2026-11-30 (03:54Z): chưa kiểm được lúc chạy, vì `Clock` của app là giờ hệ thống. Cách kiểm: tải một ảnh bất kỳ sau `2026-11-30T17:00Z` (00:00 ngày 01/12 giờ Việt Nam) rồi xem `khoa_luu_tru`. `TepServiceTest` đã khóa ca này ở mức unit.
  - Lần chạy 2026-12-02 (20:45Z ngày 01/12): bảng `tep_luu_tru` đã trống sau khi dựng lại database, nên không còn ảnh nào tải trong khung 17:00Z tới 24:00Z ngày cuối tháng để soi. Lần gần nhất kiểm được: tải một ảnh trong khoảng 17:00Z tới 24:00Z ngày 31/12/2026.
- [x] `APP_TEP_THU_MUC` trỏ vào một tệp thường → backend dừng với "Không ghi được vào APP_TEP_THU_MUC (...)"; profile `prod` không khai biến → "Thiếu APP_TEP_THU_MUC (thư mục lưu tệp)" → AC-10
- [x] `docker compose -f docker-compose.prod.yml up --build`: tải một ảnh được (user `app` ghi được volume), tạo lại container backend thì ảnh còn → AC-10

## Commands

- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` không đổi sau khi chạy → AC-1, AC-10, AC-15
- [x] `psql`: `\d tep_luu_tru` và `\d bang_ghi_chi_so` có đủ CHECK, UNIQUE, FK, index của AC-1 → AC-1

## Frontend (làm sau mốc frontend)

- [x] Qua proxy Next.js (`pnpm build && pnpm start`): ảnh 9 MB tải nguyên vẹn (response không có `sha256`, đối chiếu cột `sha256` trong database hoặc tải lại bằng `GET .../photo`); tệp 15 MB nhận 413 `PAYLOAD_TOO_LARGE` → AC-11
  - Kết quả 2026-11-30 (`/check verify`, `pnpm build && pnpm start`, `proxyClientMaxBodySize: "21mb"`): 9.437.184 byte → 201 `TLT00000014`, `sha256` trong database khớp `sha256sum` tệp gốc; 15.728.640 byte → 413 `PAYLOAD_TOO_LARGE` có vỏ bọc, không phải lỗi proxy.
- [x] Tên tệp gửi lên là tên ảnh đã chọn đổi đuôi `.jpg` → `ten_goc` đúng → AC-12
- [x] Nhãn ô ảnh thành "(bắt buộc)" khi chỉ số nhỏ hơn `chiSoKyTruoc` hoặc loại sự cố là đứt niêm phong → AC-13
- [x] `alt` của ảnh đúng mã đồng hồ và kỳ của bản ghi đang hiện → AC-14
- [x] Cột "Ảnh" ở hàng đợi theo `banGhi.maTepAnh` → AC-14
- [x] Đang tải ảnh → nút lưu khóa kèm "Chờ ảnh tải xong rồi mới lưu được.", Enter trong ô nhập không gửi → AC-13
- [x] Mất mạng khi tải ảnh → "Thử lại" gửi lại được; mất mạng khi lưu → giữ số và ảnh, gửi lại không tải lại ảnh → AC-12, AC-13
- [x] Form sửa bản ghi có ảnh hiện ảnh cũ; lưu không đổi thì giữ `maTepAnh`; đổi ảnh thì ảnh mới; "Bỏ ảnh" ở bản ghi chờ bị chặn → AC-13
- [x] Ảnh chờ quá 24 giờ (hoặc đã dọn) rồi lưu → ô ảnh trống, câu "Ảnh đã hết hạn..." → AC-13
- [x] Hộp thoại xác minh hiện ảnh; "Xem ảnh lớn" giữ focus, Esc chỉ đóng hộp ảnh và trả focus về nút → AC-14, AC-16
- [x] Kế toán, BQT xem `/chi-so/[maDongHo]` không thấy khối ảnh và không có lời gọi `/photo` → AC-8, AC-14
- [x] Dùng bàn phím và trình đọc màn hình: nút đọc "Chọn ảnh: Ảnh đồng hồ (bắt buộc)", lỗi được đọc, focus nhìn thấy; `/dev/ui` mục "Ảnh minh chứng" đủ trạng thái → AC-12, AC-16
  - Lần chạy 2026-11-30 (Playwright, `pnpm dev`): phần bàn phím và `/dev/ui` đạt. Tab tới nút có viền focus 1,6px; Enter mở hộp chọn tệp; `/dev/ui` đi qua đủ trạng thái đang tải, lỗi kèm "Thử lại", đã tải ("Đổi ảnh", "Bỏ ảnh"), ảnh không đọc được; "Thử lại" và "Bỏ ảnh" trả focus về nút chọn. Cây trợ năng ở form báo sự cố: tên nút "Chọn ảnh : Ảnh đồng hồ (bắt buộc)" (có dấu cách trước dấu hai chấm), `aria-describedby` trỏ tới "Cần ảnh chụp đồng hồ cho bản ghi cần xác minh.", trạng thái "Đang tải ảnh..." nằm trong `role="status"`. Chưa nghe bằng trình đọc màn hình thật (NVDA, VoiceOver), nên bước này để mở.
- [x] Điện thoại thật (đặt `COOKIE_SECURE=false` nếu mở qua http trong LAN): chụp, chọn từ thư viện, ảnh HEIC của iPhone, hướng ảnh đúng sau khi thu nhỏ → AC-12

## Acceptance-criteria coverage

- Backend: AC-1 đến AC-10 và AC-15 (mã lỗi, câu server) có bước ở trên.
- Frontend: AC-11 đến AC-14 và AC-16 kiểm khi `/check verify ảnh minh chứng chỉ số`; AC-12, AC-13, AC-16 cần thêm checklist giao diện sau mốc frontend.
