# 0021. Ảnh minh chứng chỉ số: kho tệp dùng chung trên đĩa, tải ảnh trước rồi gắn bằng mã tệp, bắt buộc khi bản ghi chờ xác minh, xem qua bản ghi theo phạm vi tòa

**Date**: 2026-11-30
**Status**: In Progress

## Summary

Spec này cho kỹ thuật viên chụp đồng hồ và đính một ảnh vào bản ghi khi ghi chỉ số, báo sự cố hoặc sửa bản ghi. BQL xem ảnh khi xác minh. Ảnh được thu nhỏ ngay trên điện thoại, tải lên một endpoint riêng và nhận về một mã tệp, rồi mã đó đi kèm JSON ghi chỉ số như bình thường. Nội dung tệp nằm trong một thư mục trên đĩa (Docker volume), còn thông tin về tệp nằm trong bảng mới `tep_luu_tru` thuộc `common`, để UC06 dùng lại. Ảnh bắt buộc khi bản ghi rơi vào hàng chờ xác minh. Chỉ kỹ thuật viên và BQL có quyền trên tòa của đồng hồ mới xem được ảnh. Tệp tải lên mà không gắn vào đâu sẽ bị xóa sau 24 giờ.

## Requirements

**User stories**:
- Là kỹ thuật viên, tôi muốn chụp đồng hồ ngay trên form ghi chỉ số, để BQL có chứng cứ khi số bất thường.
- Là kỹ thuật viên ở tầng hầm sóng yếu, tôi muốn ảnh tải lên được thử lại riêng mà không mất số đã nhập.
- Là BQL, tôi muốn xem ảnh đồng hồ trong hộp thoại xác minh, để duyệt hoặc từ chối mà không phải xuống hiện trường.
- Là BQL, tôi muốn biết ngay trên hàng đợi bản ghi nào có ảnh.

**Thuật ngữ** (dùng lại `kyHienTai`, `PhanLoaiChiSo`, thứ tự khóa `KhoaDongHo`, `TraNoiLap.trongPhamVi` của 0017, 0018, 0019):
- *Tệp*: một dòng `tep_luu_tru` cùng nội dung của nó trên đĩa.
- *Tệp chưa gắn*: `gan_luc IS NULL`. *Gắn*: đặt `gan_luc` trong cùng transaction với thao tác ghi bản ghi trỏ tới tệp.
- *Thời gian chờ dọn*: tệp chưa gắn bị job dọn xóa khi `tai_luc <= bayGio - 24 giờ`, với `bayGio` lấy từ `Clock`. Trước khi bị xóa, tệp vẫn gắn được; không có hạn gắn riêng (khóa dòng giữa câu gắn và câu xóa của job đã đủ để không chạy đua).
- *Mục đích*: giá trị `muc_dich`, quyết định loại và dung lượng được nhận. Spec này chỉ có `'Ảnh chỉ số'`.
- *Kết quả chờ xác minh*: sau thao tác, `trang_thai_ghi = 'Chờ xác minh ngoại lệ'`.

**Acceptance criteria**:

*Dữ liệu*

- **AC-1**: Migration `V24__tep_luu_tru.sql` tạo sequence `seq_tep_luu_tru` và bảng `tep_luu_tru` đúng mục Data model sketch: các CHECK `chk_tep_luu_tru_ma` (`^TLT[0-9]{8}$`), `chk_tlt_muc_dich`, `chk_tlt_loai_noi_dung`, `chk_tlt_dung_luong` (`> 0`), `chk_tlt_sha256` (`^[0-9a-f]{64}$`), UNIQUE `uq_tlt_khoa_luu_tru`, FK `fk_tlt_nguoi_tai` có index, index một phần `idx_tlt_chua_gan ON tep_luu_tru (tai_luc) WHERE gan_luc IS NULL`. Cùng migration đổi `bang_ghi_chi_so.anh_minh_chung` sang `VARCHAR(30)`, thêm FK `fk_bgcs_anh_minh_chung` tới `tep_luu_tru(ma_tep)` và UNIQUE `uq_bgcs_anh_minh_chung`. UNIQUE này đồng thời làm index của khóa ngoại. Cột hiện trống ở mọi dòng (kể cả seed); nếu gặp giá trị khác `null`, migration dừng với lỗi rõ ràng thay vì xóa. `SchemaMigrationTest` có một ca vi phạm cho mỗi CHECK, UNIQUE và FK mới.

*Tải lên*

- **AC-2**: `POST /api/v1/meter-readings/photos`, `multipart/form-data` với một phần tên `tep`, `@ChoPhep({ KY_THUAT, BAN_QUAN_LY })`. Server đọc luồng một lần: tính SHA-256, đếm byte, và xác định loại từ byte đầu tệp: JPEG (`FF D8 FF`), PNG (`89 50 4E 47 0D 0A 1A 0A`), WebP (`RIFF` ở byte 0 tới 3 và `WEBP` ở byte 8 tới 11). `Content-Type` và đuôi tên do client gửi không được dùng để quyết định. Nội dung ghi vào `<app.tep.thu-muc>/<khoa_luu_tru>`, với `khoa_luu_tru = yyyy/MM/<UUID ngẫu nhiên>` (năm, tháng theo `app.timezone` của `tai_luc`), không bao giờ dựng từ tên gốc. Ghi vào một tệp tạm cùng thư mục rồi đổi tên (atomic move). `ten_goc` là tên client gửi, đã bỏ phần đường dẫn và ký tự điều khiển, chuẩn hóa NFC, cắt còn 255 ký tự, rỗng thì `null`. Thứ tự trong `TepService.taiLen` (controller không có transaction, `open-in-view` tắt): sinh `khoa_luu_tru`, ghi tệp tạm, đổi tên sang khóa cuối, rồi chèn dòng trong một transaction ngắn riêng (`RETURNING ma_tep`). Chèn lỗi thì xóa tệp vừa ghi rồi mới ném lỗi. Trả 201 `ApiResponse.created` với `data` gồm `maTep`, `loaiNoiDung`, `dungLuongByte`, `taiLuc`. Tải lên không ghi nhật ký kiểm toán, chỉ log mức INFO gồm `maTep`, `dungLuongByte` và người tải (không log tên gốc).
- **AC-3**: Lỗi tải lên, mỗi lỗi đi qua `GlobalExceptionHandler` với vỏ bọc chuẩn:
  - Thiếu phần `tep`, phần gửi sai tên, phần `tep` gửi dạng chữ thường thay vì tệp, hoặc tệp 0 byte: 400 `VALIDATION_FAILED`, `errors` có trường `tep`. `GlobalExceptionHandler` hiện chưa xử lý `MissingServletRequestPartException` (sẽ ra 500), nên thêm handler cho nó trong `common.error`.
  - Byte đầu không khớp ba loại trên: 400 `TEP_LOAI_KHONG_HO_TRO`.
  - Quá dung lượng của mục đích (10 MB = 10.485.760 byte cho `'Ảnh chỉ số'`): 413 `PAYLOAD_TOO_LARGE`, xóa tệp tạm, không tạo dòng. Spring đã ghi cả phần multipart (tới 20 MB) ra `java.io.tmpdir` trước khi tới handler, nên 413 này chỉ tới sau khi nhận đủ body; chấp nhận vì giao diện đã chặn trước (AC-12). `/tmp` của image phải ghi được bởi user `app` (mặc định là được).
  - Quá giới hạn multipart chung (20 MB, `MaxUploadSizeExceededException`): 413 `PAYLOAD_TOO_LARGE` với vỏ bọc, kiểm bằng integration test gửi 25 MB qua cổng thật (không chỉ MockMvc), để chắc Tomcat trả response thay vì cắt kết nối.
  - Body không phải multipart: 415 `UNSUPPORTED_MEDIA_TYPE`.
  - Vai trò khác Kỹ thuật, BQL: 403 `FORBIDDEN`; chưa đăng nhập: 401. Spring Security chặn hai ca này trước khi multipart được đọc; integration test kiểm điều đó.
  - Không ghi được ra đĩa: 500 `INTERNAL_ERROR`, log ERROR, tệp tạm bị xóa, không có dòng.
  - Ghi đĩa xong mà chèn dòng thất bại: tệp vừa ghi bị xóa trước khi ném lỗi.

*Gắn ảnh vào bản ghi*

- **AC-4**: `POST /api/v1/meter-readings`, `POST /api/v1/meter-readings/exception-report` và `PUT /api/v1/meter-readings/{readingId}` nhận thêm trường tùy chọn `maTepAnh` (chuỗi hoặc `null`). `DocTruong` kiểm trường này là trường **cuối cùng** trong thứ tự body của cả ba request: không phải chuỗi hoặc không khớp `^TLT[0-9]{8}$` thì 400 `VALIDATION_FAILED` với câu `"Mã ảnh không hợp lệ"` ở trường `maTepAnh`. Gắn chạy sau mọi luật nghiệp vụ đã có và sau AC-5, nhưng **trước** câu INSERT (`ghi.them`, `baoSuCo`) hoặc `ghi.sua` ghi cột `anh_minh_chung`. Nhờ vậy dòng tệp đã bị khóa trước khi khóa ngoại được kiểm, và job dọn không thể xóa nó giữa chừng. Gắn bằng một câu `UPDATE tep_luu_tru SET gan_luc = :bayGio WHERE ma_tep = :ma AND muc_dich = 'Ảnh chỉ số' AND ma_nguoi_tai = :nguoiGoi AND gan_luc IS NULL`. Khác đúng một dòng thì 422 `TEP_KHONG_GAN_DUOC`; một mã cho mọi lý do (không có, đã bị dọn, của người khác, đã gắn, sai mục đích) để không lộ tệp của ai. `BanGhiLoi.dich` (qua `LoiCoSoDuLieu`) ánh xạ thêm `fk_bgcs_anh_minh_chung` và `uq_bgcs_anh_minh_chung` sang `TEP_KHONG_GAN_DUOC`, phòng ca lọt qua bước gắn. Cột mới đi qua `NhapLieuChiSo`, `NhapLieuNgoaiLe`, `BanGhiChiSoGhi` (`GiaTri`, `SuCo`), các câu SQL ghi của `BanGhiChiSoGhi`, `SqlBanGhi`, `BanGhiChiSoDong` và `BanGhiHangDoiQuery`. Thao tác thất bại ở bất kỳ bước nào thì transaction rollback và tệp trở lại chưa gắn, nên client gửi lại được với cùng `maTepAnh`. Hai request gắn cùng một tệp chạy song song: chỉ một request thành công, request kia nhận 422 `TEP_KHONG_GAN_DUOC` (khóa dòng của `UPDATE`), không bao giờ ra 500 hay 409 chung.
- **AC-5**: Nếu kết quả là chờ xác minh thì bản ghi phải có ảnh. Thiếu `maTepAnh` thì 422 `CHISO_CAN_ANH_MINH_CHUNG` với câu `"Bản ghi cần xác minh phải có ảnh chụp đồng hồ."`. Luật áp dụng cho:
  - `POST /meter-readings` có chỉ số giảm và `xacNhanBatThuong: true`.
  - `POST /exception-report` loại `'Đứt niêm phong'`.
  - Mọi `PUT` mà bản ghi sau khi sửa ở trạng thái chờ, kể cả bản ghi chờ đã có từ trước spec này.

  Kiểm sau các lỗi đã có của 0018, 0019. Chỉ số giảm mà chưa xác nhận vẫn trả `CHISO_CHI_SO_GIAM` trước, rồi mới tới luật ảnh (`PUT` vẫn đòi `xacNhanBatThuong` qua `BanGhiLoi.yeuCauXacNhan` như hiện nay). Luật được đánh giá trên trạng thái tính ra (`GiaTri.trangThaiGhi` sau `phanLoai` ở `PUT`, kết quả phân loại ở `POST` và báo sự cố), trước khi ghi. Ở `PUT`, luật chạy sau `kiemSuaDuoc` và **trước** lối trả về sớm "không đổi gì": bản ghi đang chờ mà request không có `maTepAnh` thì trả 422, dù số và ghi chú không đổi. Mọi kết quả khác (đã ghi nhận, tăng bất thường, đồng hồ hỏng, không tiếp cận được) thì ảnh tùy chọn. Luật nằm ở service, không phải CHECK của database, vì bản ghi chờ cũ không có ảnh và `PUT .../verify-exception` không đụng ảnh.
- **AC-6**: `PUT` vẫn thay toàn bộ (0018 AC-7):
  - `maTepAnh` vắng hoặc `null`: bỏ ảnh (bị AC-5 chặn khi kết quả là chờ).
  - Bằng ảnh đang gắn: giữ nguyên, không gọi gắn.
  - Mã khác: gắn tệp mới theo AC-4, cột trỏ sang tệp mới.

  Tệp cũ không bị xóa và vẫn giữ `gan_luc`, nên không bị dọn và không gắn lại được. Đổi hoặc bỏ ảnh tính là một thay đổi, nên luật "không đổi gì thì không ghi và lý do bị bỏ" chỉ đúng khi ảnh cũng không đổi. Chi tiết nhật ký kiểm toán của ghi (`ChiTietGhiChiSo`), báo sự cố (`ChiTietBaoSuCo`) và sửa có thêm `anhMinhChung` (mã tệp hoặc `null`). Ở `ChiTietSuaChiSo`, trường này là `Doi<String>(cu, moi)` và chỉ có mặt khi ảnh đổi, như các trường khác của `giua`. `PUT .../verify-exception` không nhận `maTepAnh` và không đổi ảnh; gửi trường này thì bị bỏ qua như mọi trường lạ khác.
- **AC-7**: `BanGhiChiSoResponse` có thêm `maTepAnh` (chuỗi, nullable, bắt buộc có mặt). Vì `BanGhiHangDoiResponse.banGhi` và `ThongTinGhiChiSoResponse` dùng lại record này, hàng đợi và `GET .../readings/previous` tự có trường mới, không thêm trường riêng.

*Xem ảnh*

- **AC-8**: `GET /api/v1/meter-readings/{readingId}/photo`, `@ChoPhep({ KY_THUAT, BAN_QUAN_LY })`. Service của `chiso` đọc bản ghi, rồi đồng hồ, rồi kiểm phạm vi qua `TraNoiLap.trongPhamVi` như các luồng đọc bản ghi khác. Sai mã, ngoài phạm vi tòa hoặc bản ghi không có ảnh đều trả 404 `NOT_FOUND`, giống nhau để không lộ bản ghi ngoài phạm vi. Có ảnh thì trả 200 với nội dung đọc dạng luồng (không nạp cả tệp vào bộ nhớ) và các header:
  - `Content-Type`: từ `loai_noi_dung`.
  - `Content-Length`: từ `dung_luong_byte`.
  - `X-Content-Type-Options: nosniff`.
  - `Content-Disposition: inline; filename="anh-<maBanGhi>.<jpg|png|webp>"`.
  - `Cache-Control: private, no-store`.
  - `Content-Security-Policy: default-src 'none'; sandbox`.

  Handler trả `ResponseEntity<Resource>`. Phần đọc database (bản ghi, phạm vi, dòng tệp) xong trong transaction chỉ đọc, còn luồng tệp mở ngoài mọi transaction và được Spring đóng sau khi ghi response. Springdoc khai ba loại nội dung `image/jpeg`, `image/png`, `image/webp` cho 200, để kiểu TypeScript với `parseAs: "blob"` qua được typecheck. Integration test kiểm các header *cuối cùng* (Spring Security có thể ghi đè `Cache-Control` và CSP). Không bọc `ApiResponse`; lỗi vẫn là vỏ bọc JSON. Dòng có mà tệp trên đĩa mất thì 500 `INTERNAL_ERROR`, log ERROR kèm `maTep`. Kế toán, BQT, cư dân nhận 403. Chỉ ảnh đang gắn xem được; ảnh cũ đã thay không có đường xem.

*Dọn tệp mồ côi*

- **AC-9**: Mỗi giờ (`app.tep.cron-don`, mặc định `0 17 * * * *` theo `app.timezone`), job `DonTepChuaGan` trong `common` (dùng `Clock` và `app.timezone`) lấy danh sách tối đa 500 mã tệp có `gan_luc IS NULL AND tai_luc <= bayGio - 24 giờ` (một câu SELECT thường, không khóa), rồi xử lý từng tệp:
  1. Xóa dòng trong một transaction ngắn, bằng `DELETE ... WHERE ma_tep = ? AND gan_luc IS NULL RETURNING khoa_luu_tru`, nên tệp vừa được gắn thì không bị xóa.
  2. Commit.
  3. Xóa tệp trên đĩa. Tệp đã không còn thì bỏ qua; xóa lỗi thì log WARN, đi tiếp, và không thử lại (tệp thành tệp lạc).

  Lỗi của một tệp (kể cả `DataIntegrityViolationException`) chỉ bỏ qua tệp đó, không dừng cả lượt. Job log INFO số tệp đã dọn. Tệp đã gắn, kể cả ảnh cũ đã bị thay, không bao giờ bị dọn. Câu gắn (AC-4) và câu xóa cùng điều kiện `gan_luc IS NULL` trên một dòng, nên dòng nào cũng chỉ một bên thắng: gắn trước thì xóa không thấy dòng, xóa trước thì gắn trả `TEP_KHONG_GAN_DUOC`.

*Cấu hình và hạ tầng*

- **AC-10**: Cấu hình và hạ tầng:
  - `AppProperties` có nhóm `tep` với `thuMuc` (`APP_TEP_THU_MUC`) và `cronDon`.
  - Lúc khởi động, backend tạo thư mục nếu chưa có, rồi kiểm ghi được bằng cách tạo và xóa một tệp thử. Không được thì dừng khởi động với câu `"Không ghi được vào APP_TEP_THU_MUC (<đường dẫn>)"`.
  - Dev mặc định `./data/tep` (thêm `backend/data/` vào `.gitignore`). Profile `prod` bắt buộc khai `APP_TEP_THU_MUC`: `application-prod.yml` đặt `app.tep.thu-muc: ${APP_TEP_THU_MUC:}` và `thuMuc` có `@NotBlank(message = "Thiếu APP_TEP_THU_MUC (thư mục lưu tệp)")`, theo cách `Mail` đang làm.
  - Mọi lớp gốc `@SpringBootTest` (kể cả `SeedTestcontainersConfiguration`) đặt `app.tep.thu-muc` vào một thư mục tạm, vì bước kiểm ghi được chạy lúc khởi động trong mọi context test.
  - `application.yml` đặt `spring.servlet.multipart.max-file-size: 20MB`, `max-request-size: 21MB`, `server.tomcat.max-swallow-size: 32MB`.
  - `docker-compose.prod.yml` thêm volume có tên `tep-data-prod` gắn vào `/var/lib/chungcu/tep` của backend và đặt `APP_TEP_THU_MUC` tới đó.
  - `backend/Dockerfile` tạo thư mục này thuộc user `app` trước `USER app`.
  - Test dùng thư mục tạm (`@TempDir` hoặc `DynamicPropertySource`), không ghi vào repo.
  - `mvnw verify` sinh lại `docs/api/openapi.json`; `PhanQuyenCoverageTest` xanh với hai handler mới.
- **AC-11**: Qua proxy rewrite của Next.js (`pnpm build && pnpm start`, gọi `http://localhost:3000/api/...`):
  - Một ảnh 9 MB tải lên thành công nguyên vẹn (SHA-256 trả về khớp tệp gốc).
  - Một tệp 15 MB nhận 413 có vỏ bọc `PAYLOAD_TOO_LARGE`, không phải lỗi proxy hay kết nối bị cắt.
  - Matcher của `proxy.ts` đã loại `/api/`, nên `experimental.proxyClientMaxBodySize` (mặc định 10mb) có lẽ không đụng tới upload. Thiết lập này không trả 413: nó chỉ đệm body tới giới hạn rồi cắt phần còn lại, nên triệu chứng là body multipart hỏng (backend trả 400 hoặc 500), không phải một 413 sạch. Nếu gặp triệu chứng đó, đặt `experimental.proxyClientMaxBodySize: "21mb"` trong `next.config.ts` và kiểm lại hai ca trên.

  Kiểm ở `/check verify`, và ghi kết quả vào `verify.md`.

*Giao diện*

- **AC-12**: Component dùng chung `ChonAnhMinhChung` trong `frontend/src/components/form/`, làm theo token và quy tắc của `frontend/design.md`:
  - Input `type="file" accept="image/jpeg,image/png,image/webp,image/*"`, không có `capture`, để điện thoại cho chọn giữa chụp và thư viện.
  - Chọn xong, trình duyệt giải mã bằng `createImageBitmap(file, { imageOrientation: "from-image" })`, vẽ lên canvas với cạnh dài tối đa 2000 px (ảnh nhỏ hơn giữ nguyên cỡ), rồi xuất `toBlob("image/jpeg", 0.85)`. Vẽ lại như vậy bỏ hết EXIF, kể cả vị trí GPS.
  - Không giải mã được ảnh (ví dụ HEIC trên trình duyệt không hỗ trợ): báo `"Không đọc được ảnh này. Hãy chụp lại hoặc chọn ảnh JPEG, PNG."` ngay dưới ô.
  - Ảnh sau khi thu nhỏ vẫn hơn 10 MB: báo `"Ảnh quá lớn, tối đa 10MB."` và không gửi.
  - Hợp lệ thì tải ngay lên AC-2. Phần `tep` gửi kèm tên: `formData.append("tep", blob, tenTep)`, với `tenTep` là tên gốc của tệp đã chọn, đổi đuôi thành `.jpg` (thiếu tham số thứ ba thì trình duyệt gửi tên `"blob"`). openapi-fetch 0.17 tự bỏ `Content-Type: application/json` khi body là `FormData`, để trình duyệt đặt `multipart/form-data; boundary=...`. Kiểu sinh từ OpenAPI cho phần tệp (`format: binary`) là `string`, nên hàm tải (một hàm duy nhất trong `frontend/src/lib/anh-chi-so.ts`) truyền `body: { tep: blob as unknown as string }` và dựng `FormData` trong `bodySerializer`. Đây là chỗ ép kiểu duy nhất được phép, kèm comment giải thích.
  - Các trạng thái: chưa có ảnh; đang tải (xem trước, chữ `"Đang tải ảnh..."` trong `role="status"`); đã tải (xem trước, nút `"Đổi ảnh"`, `"Bỏ ảnh"`); lỗi (câu lỗi theo `errorCode`, nút `"Thử lại"` gửi lại đúng blob đã thu nhỏ, và `"Bỏ ảnh"`).
  - Component báo ra ngoài `maTep` khi tải xong và `dangTai` khi đang tải.
  - Thêm vào `/dev/ui` với đủ các trạng thái, có test axe (spec 0003, Follow-up về tải tệp).
- **AC-13**: Form ghi, form sửa (`form-ghi-sua-chi-so.tsx`) và form báo sự cố (`form-bao-su-co.tsx`) có `ChonAnhMinhChung` với nhãn `"Ảnh đồng hồ"`:
  - Khi phân loại ở trình duyệt cho ra chỉ số giảm, hoặc loại sự cố là `'Đứt niêm phong'`, nhãn thành `"Ảnh đồng hồ (bắt buộc)"`. Gửi mà chưa có ảnh thì form báo `"Cần ảnh chụp đồng hồ cho bản ghi cần xác minh."` gắn với ô (`aria-describedby`) và không gửi.
  - Nút lưu bị khóa khi `dangTai`, kèm chữ giải thích.
  - Form sửa điền sẵn ảnh hiện tại (xem trước qua AC-14) và gửi lại `maTepAnh` hiện tại nếu người dùng không đổi.
  - Lưu bản ghi lỗi (mạng, 5xx, 409) thì giữ số đã nhập và `maTep` đã tải, gửi lại không tải lại ảnh.
  - Gửi lại sau khi mất response (lần đầu thực ra đã lưu) nhận `CHISO_DA_GHI_KY_NAY`: form tải lại `GET .../readings/previous` và hiện bản ghi đã lưu như kết quả thành công, không báo lỗi về ảnh.
  - Server trả `CHISO_CAN_ANH_MINH_CHUNG` thì hiện câu dưới ô ảnh.
  - Server trả `TEP_KHONG_GAN_DUOC` (thường là quá 24 giờ) thì xóa ảnh khỏi ô và báo `"Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh."`.
- **AC-14**: Xem ảnh:
  - Hàm `apiTep` mới trong `frontend/src/lib/api/api.ts` gọi `client.GET(..., { parseAs: "blob" })`, trả `Blob` khi thành công (nhánh thành công riêng, vì `data` là `Blob` chứ không phải vỏ bọc) và ném `ApiError` theo đúng nhánh lỗi của `api`. Nhánh lỗi được tách thành hàm dùng chung, không chép lại. openapi-fetch đọc body lỗi dạng text rồi `JSON.parse`, nên `isErrorEnvelope` dùng lại được. Nhờ vậy ảnh đi qua làm mới phiên khi gặp 401, không dùng `<img src="/api/...">` trực tiếp.
  - Component `AnhMinhChungBanGhi` nhận `maBanGhi`, `maTepAnh`, `moTa`. Nó tải bằng `useQuery` với khóa `["anh-chi-so", maBanGhi, maTepAnh]`, hiện ảnh thu nhỏ từ object URL (thu hồi khi đổi khóa hoặc unmount), và có nút `"Xem ảnh lớn"` mở hộp thoại ảnh cỡ lớn.
  - Ảnh có `alt` dạng `"Ảnh đồng hồ <maDongHo> kỳ <MM/YYYY>"`. Đang tải thì hiện khung giữ chỗ; lỗi thì hiện `"Không tải được ảnh"` với nút `"Thử lại"`.
  - Ảnh hiện ở hộp thoại xác minh (`xac-minh-dialog.tsx`) và ở bản ghi kỳ hiện tại trên `/chi-so/[maDongHo]` (`ket-qua-ban-ghi-card.tsx`).
  - Hàng đợi `/chi-so/xac-minh` có cột `"Ảnh"`: biểu tượng kèm chữ `"Có ảnh"`, hoặc `"Không"`. Cột không tải ảnh.
- **AC-15**: `frontend/src/lib/api/error-messages.ts` thêm câu cho `TEP_LOAI_KHONG_HO_TRO` (`"Chỉ nhận ảnh JPEG, PNG hoặc WebP."`), `TEP_KHONG_GAN_DUOC`, `CHISO_CAN_ANH_MINH_CHUNG`. Câu của `PAYLOAD_TOO_LARGE` đổi thành `"Tệp quá lớn so với giới hạn cho phép."` (không ghi cứng 20MB, vì mỗi mục đích một giới hạn). `ErrorCodes` hoặc lớp mã lỗi của `common.tep` khai hai mã `TEP_...`; `ChiSoErrorCodes` khai `CHISO_CAN_ANH_MINH_CHUNG`. Câu server trả trong `message` trùng câu frontend.
- **AC-16**: Mọi phần giao diện mới đạt WCAG AA:
  - Nút chọn ảnh, đổi, bỏ, thử lại, xem ảnh lớn dùng được bằng bàn phím và có focus nhìn thấy.
  - Input tệp có nhãn; lỗi gắn với ô qua `aria-describedby`; trạng thái tải đọc được bằng trình đọc màn hình.
  - Hộp thoại ảnh lớn giữ focus bên trong và trả focus về nút mở khi đóng.
  - Mọi ảnh có `alt`; biểu tượng ở cột hàng đợi có chữ đi kèm.

## Decision

**Chosen option**: Option 1: kho tệp dùng chung trong `common` (bảng `tep_luu_tru` và thư mục trên đĩa), tải ảnh trước qua endpoint của `chiso`, gắn bằng `maTepAnh` trong JSON sẵn có, xem qua bản ghi.

Ảnh được thu nhỏ ở trình duyệt, tải lên `POST /meter-readings/photos` và lưu thành tệp chưa gắn. Thao tác ghi, báo sự cố hoặc sửa gắn tệp bằng một câu `UPDATE` có điều kiện trong cùng transaction. `GET /meter-readings/{readingId}/photo` trả ảnh sau khi `chiso` kiểm phạm vi. Job mỗi giờ xóa tệp chưa gắn quá 24 giờ.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Phân chia trách nhiệm**:
- `common.tep` (mới) không biết gì về chỉ số:
  - `TepService` công khai cho các phân hệ, với `taiLen(MucDichTep, tenGoc, InputStream, maNguoiTai)`, `gan(maTep, MucDichTep, maNguoiGoi)` và `moNoiDung(maTep)` trả loại, dung lượng và luồng đọc.
  - Enum `MucDichTep` giữ giá trị CHECK, danh sách loại được nhận và giới hạn byte của từng mục đích.
  - Interface `LuuTruTep` có hai cài đặt: `ThuMucLuuTruTep` ghi lên đĩa, và một bản trong bộ nhớ cho unit test. Đủ điều kiện "hơn một cách cài" của AGENTS.md.
  - Job `DonTepChuaGan`.
  - `common.tep` không có controller.
- `chiso` sở hữu hai handler mới, quyền và phạm vi, luật AC-5, và gọi `TepService.gan` trong transaction của mình. `chiso` không đọc bảng `tep_luu_tru` trực tiếp.
- UC06 sau này: endpoint `upload-attachment` của nó gọi `TepService.taiLen` với mục đích mới (`'Ảnh hiện trạng sự cố'`, video `mp4`, 20 MB), thêm giá trị vào CHECK bằng một migration mới, và tự giữ khóa ngoại tới `tep_luu_tru` từ bảng của nó.

**Data model sketch** (đích của `V24`):

`tep_luu_tru` (mới):

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_tep` | VARCHAR(30) | không | PK, mặc định `'TLT' \|\| lpad(nextval('seq_tep_luu_tru')::text, 8, '0')`, `chk_tep_luu_tru_ma` |
| `muc_dich` | VARCHAR(40) | không | `chk_tlt_muc_dich`: `IN ('Ảnh chỉ số')` |
| `ten_goc` | VARCHAR(255) COLLATE `"vi-VN-x-icu"` | có | chỉ để hiển thị |
| `loai_noi_dung` | VARCHAR(50) | không | `chk_tlt_loai_noi_dung`: `IN ('image/jpeg', 'image/png', 'image/webp')` |
| `dung_luong_byte` | BIGINT | không | `chk_tlt_dung_luong`: `> 0` |
| `sha256` | CHAR(64) | không | `chk_tlt_sha256`: `^[0-9a-f]{64}$` |
| `khoa_luu_tru` | VARCHAR(100) | không | `uq_tlt_khoa_luu_tru` |
| `ma_nguoi_tai` | VARCHAR(30) | không | `fk_tlt_nguoi_tai` tới `nguoi_dung_he_thong (ma_nguoi_dung)`, index `idx_tep_luu_tru_ma_nguoi_tai` |
| `tai_luc` | TIMESTAMPTZ | không | từ `Clock` |
| `gan_luc` | TIMESTAMPTZ | có | `null` là chưa gắn; index `idx_tlt_chua_gan (tai_luc) WHERE gan_luc IS NULL` |

`bang_ghi_chi_so.anh_minh_chung`: `VARCHAR(30) NULL`, `fk_bgcs_anh_minh_chung` tới `tep_luu_tru (ma_tep)`, `uq_bgcs_anh_minh_chung`.

Quan hệ: một `tep_luu_tru` được nhiều nhất một bản ghi trỏ tới (1 tới 0..1). Một bản ghi có nhiều nhất một ảnh hiện tại. Không xóa dòng `tep_luu_tru` đã gắn, nên FK không cần `ON DELETE`.

**State transitions** (tệp):

```
(tải lên) ──> chưa gắn ──(gắn trong hạn 24 giờ)──> đã gắn (giữ mãi, kể cả khi bản ghi đổi sang ảnh khác)
                  └──(job dọn, khi đã quá 24 giờ)──> bị xóa (dòng và nội dung)
```

Không có chuyển từ đã gắn về chưa gắn. Bỏ ảnh khỏi bản ghi không làm tệp thành chưa gắn.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/meter-readings/photos` | POST | multipart `tep` (req) | 201 `maTep`, `loaiNoiDung`, `dungLuongByte`, `taiLuc` | `KY_THUAT`, `BAN_QUAN_LY` | 400 `VALIDATION_FAILED`, 400 `TEP_LOAI_KHONG_HO_TRO`, 413 `PAYLOAD_TOO_LARGE`, 415 |
| `/api/v1/meter-readings` | POST | như 0018 cộng `maTepAnh` (opt) | `BanGhiChiSoResponse` có `maTepAnh` | `KY_THUAT` | 422 `CHISO_CAN_ANH_MINH_CHUNG`, 422 `TEP_KHONG_GAN_DUOC`, cùng các lỗi cũ |
| `/api/v1/meter-readings/exception-report` | POST | như 0019 cộng `maTepAnh` (opt, bắt buộc khi đứt niêm phong) | như trên | `KY_THUAT` | như trên |
| `/api/v1/meter-readings/{readingId}` | PUT | như 0018, 0019 cộng `maTepAnh` (vắng là bỏ ảnh) | như trên | `KY_THUAT`, `BAN_QUAN_LY` | như trên |
| `/api/v1/meter-readings/{readingId}/photo` | GET | `readingId` | nội dung ảnh, header AC-8 | `KY_THUAT`, `BAN_QUAN_LY` | 404 `NOT_FOUND`, 403, 500 khi mất tệp |

Đặc tả Excel bị chỉnh có chủ ý: `anhMinhChungUrl` thành `maTepAnh` (mã do server cấp, không phải URL client tự đặt), và ảnh được tải bằng một endpoint riêng thay vì nằm trong body ghi.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Tải lên | `maTep` | sequence `seq_tep_luu_tru` |
| Tải lên | `loaiNoiDung` | byte đầu tệp (AC-2), không phải header client |
| Tải lên | `dungLuongByte`, `sha256` | đếm và băm khi đọc luồng |
| Tải lên | `ten_goc` | tên trong phần `tep` của multipart, do giao diện đặt là tên gốc của ảnh đã chọn đổi đuôi `.jpg` (AC-12), làm sạch theo AC-2 |
| Tải lên | `khoa_luu_tru` | `tai_luc` đổi sang `app.timezone` (năm, tháng) cộng `UUID.randomUUID()` |
| Tải lên | `ma_nguoi_tai` | `PhamViTruyCap.maNguoiDung` của người đang gọi (`phamViTruyCap.cuaNguoiDangGoi()`) |
| Gắn | người đang gọi | `PhamViTruyCap.maNguoiDung`, truyền từ service của `chiso` vào `TepService.gan` |
| Tải lên | `taiLuc` | `Clock` |
| Tải lên | giới hạn 10 MB, loại được nhận | `MucDichTep.ANH_CHI_SO` |
| Gắn | điều kiện người tải | `ma_nguoi_tai` so với người đang gọi |
| Gắn | `gan_luc` | `Clock` (`bayGio`) |
| Luật AC-5 | kết quả chờ xác minh | trạng thái mà `PhanLoaiChiSo` hoặc luồng báo sự cố của 0019 tính ra trước khi lưu |
| Nhật ký | `anhMinhChung` cũ, mới | `bang_ghi_chi_so.anh_minh_chung` trước và sau |
| Xem ảnh | phạm vi | đồng hồ của bản ghi, rồi `TraNoiLap.trongPhamVi` |
| Xem ảnh | `Content-Type`, `Content-Length`, đuôi tên | `loai_noi_dung`, `dung_luong_byte` |
| Xem ảnh | nội dung | `LuuTruTep` đọc `khoa_luu_tru` dưới `app.tep.thu-muc` |
| Dọn | mốc 24 giờ | `Clock` |
| Dọn | lịch | `app.tep.cron-don` theo `app.timezone` |
| UI ảnh bắt buộc | chỉ số giảm, đứt niêm phong | `PhanLoai` TypeScript của 0018 với `chiSoKyTruoc`, và loại sự cố đang chọn |
| UI alt ảnh | `maDongHo`, kỳ | bản ghi đang hiển thị (`BanGhiChiSoResponse`) |
| UI cột hàng đợi | có ảnh | `banGhi.maTepAnh !== null` |

**Key invariants**:
- Đường dẫn trên đĩa chỉ dựng từ `app.tep.thu-muc` và `khoa_luu_tru` do server sinh. `LuuTruTep` chuẩn hóa đường dẫn và từ chối mọi đường dẫn ra ngoài thư mục gốc.
- Một tệp gắn nhiều nhất một lần trong đời (`gan_luc` chỉ đặt một lần, UNIQUE trên `anh_minh_chung`).
- Chỉ người tải lên gắn được tệp của mình, khi tệp chưa bị dọn, đúng mục đích.
- Gắn chạy trước câu ghi cột `anh_minh_chung` trong cùng transaction, nên khóa ngoại không bao giờ trỏ tới một dòng đang bị job dọn xóa.
- Gắn nằm trong transaction của thao tác ghi; thất bại thì không có tệp "đã gắn mà không ai trỏ tới".
- Kết quả chờ xác minh tạo hoặc sửa từ spec này trở đi luôn có ảnh. Bản ghi chờ cũ chưa sửa có thể không có ảnh.
- Tệp đã gắn không bao giờ bị xóa bởi ứng dụng.
- Thứ tự khóa của `chiso` không đổi: gắn chạy sau khi đã khóa đồng hồ và bản ghi, và chỉ khóa thêm một dòng `tep_luu_tru` không ai khác khóa trước đồng hồ.

**Security model**:
- Tải lên: Kỹ thuật và BQL đã đăng nhập, không giới hạn số lần riêng. Đổi lại, có rủi ro đầy đĩa, ghi ở Consequences.
- Gắn: chỉ chính người tải. Đoán được mã `TLT` tuần tự cũng không gắn được ảnh của người khác.
- Xem: Kỹ thuật và BQL, giới hạn theo tòa của đồng hồ, cùng cách mà các luồng bản ghi đang dùng. Ngoài phạm vi thì 404. Không có endpoint xem tệp theo `maTep`.
- Nội dung không bao giờ được chạy như HTML: kiểm loại từ byte đầu, `nosniff`, CSP `sandbox`, `inline` với tên tệp do server đặt.
- Ảnh từ giao diện không còn EXIF vì canvas vẽ lại. Gọi thẳng API (Swagger) có thể còn EXIF; chấp nhận vì chỉ nhân viên nội bộ tải được.
- `Cache-Control: private, no-store` để ảnh không nằm lại trên máy dùng chung.
- Không có dữ liệu thuộc phạm vi tuân thủ riêng. Ảnh đồng hồ có thể lọt cảnh trong nhà cư dân, nên chỉ hai vai trò trên xem được.

**Configuration required**:
- `APP_TEP_THU_MUC`: thư mục gốc chứa nội dung tệp. Bắt buộc ở `prod`; dev mặc định `./data/tep`. Phải ghi được bởi user chạy backend.
- `app.tep.cron-don`: lịch dọn tệp chưa gắn, mặc định mỗi giờ. Không cần biến môi trường.

**Critical test scenarios**:
- Happy path: kỹ thuật viên tải ảnh JPEG, ghi chỉ số giảm có `xacNhanBatThuong` và `maTepAnh`, bản ghi chờ có `maTepAnh`; BQL trong phạm vi `GET .../photo` nhận đúng byte và header; hàng đợi hiện `maTepAnh`. Verifies **AC-2**, **AC-4**, **AC-5**, **AC-7**, **AC-8**
- Gắn sai: tệp của người khác, đã gắn, đã bị job dọn (đặt `Clock` qua 24 giờ rồi chạy job), sai mục đích, đều nhận 422 `TEP_KHONG_GAN_DUOC`; tệp chưa gắn 25 giờ mà job chưa chạy thì vẫn gắn được; `PUT` bản ghi chờ cũ không ảnh, không đổi gì, vẫn nhận `CHISO_CAN_ANH_MINH_CHUNG`; thao tác lỗi sau khi gắn thì tệp vẫn chưa gắn và gửi lại được. Verifies **AC-4**
- Song song: hai request gắn cùng một `maTepAnh` vào hai đồng hồ khác nhau, đúng một thành công và request kia nhận 422. Verifies **AC-4**
- Bắt buộc ảnh: giảm có xác nhận mà không có ảnh nhận `CHISO_CAN_ANH_MINH_CHUNG`; giảm chưa xác nhận vẫn nhận `CHISO_CHI_SO_GIAM`; đứt niêm phong không ảnh bị chặn; đồng hồ hỏng không ảnh thì được; `PUT` bản ghi chờ cũ không ảnh bị chặn, thêm ảnh thì qua. Verifies **AC-5**, **AC-6**
- Loại và dung lượng: tệp PNG đổi đuôi thành `.jpg` vẫn ghi `image/png`; tệp HTML đặt `Content-Type: image/jpeg` nhận `TEP_LOAI_KHONG_HO_TRO`; 10 MB cộng 1 byte nhận 413 và không còn tệp tạm; 25 MB qua cổng thật nhận 413 có vỏ bọc. Verifies **AC-2**, **AC-3**
- Đường dẫn: tên gốc `../../etc/passwd` chỉ thành `ten_goc` đã làm sạch, tệp vẫn nằm dưới thư mục gốc. Verifies **AC-2**
- Sửa: đổi ảnh thì nhật ký có `Doi` cũ, mới, tệp cũ vẫn trên đĩa và `gan_luc` khác `null`; gửi lại cùng ảnh và cùng số thì không ghi gì. Verifies **AC-6**
- Dọn: tệp chưa gắn 25 giờ bị xóa cả dòng lẫn nội dung; tệp chưa gắn 23 giờ và tệp đã gắn vẫn còn; tệp trên đĩa đã mất thì job vẫn đi tiếp; một transaction đang gắn tệp (đã chạy câu gắn, chưa commit) làm câu xóa của job chờ rồi không xóa gì. Xem ảnh: các header cuối cùng đúng như AC-8 sau khi Spring Security chạy. Verifies **AC-9**
- Auth/permission: kế toán nhận 403 ở cả hai endpoint mới; BQL ngoài phạm vi tòa nhận 404 ở `GET .../photo`; cư dân nhận 403. Verifies **AC-3**, **AC-8**
- Khởi động: `APP_TEP_THU_MUC` không ghi được thì app không lên. Verifies **AC-10**
- UI (Vitest): request tải ảnh có `Content-Type: multipart/form-data; boundary=...`, header chống CSRF và tên tệp `.jpg`; gặp 401 thì làm mới phiên rồi gửi lại nguyên body multipart; chọn ảnh thì thu nhỏ và tải ngay; tải lỗi thì "Thử lại" gửi lại cùng blob; nút lưu khóa khi đang tải; số giảm làm ô ảnh bắt buộc; `TEP_KHONG_GAN_DUOC` xóa ảnh và hiện câu; `apiTep` gặp 401 thì làm mới phiên rồi gửi lại; object URL được thu hồi khi unmount; axe sạch cho `ChonAnhMinhChung` và `AnhMinhChungBanGhi`. Verifies **AC-12** tới **AC-16**

## Build plan

Tracer Bullet theo năm bước của scope: backend một đường mảnh chạy thật từ đĩa tới API, rồi làm dày; frontend tương tự. Migration là một file `V24` ngay ở lát đầu, vì đường mảnh đã cần cả bảng mới lẫn khóa ngoại.

1. **Backend đường mảnh**:
   - `V24`.
   - `common.tep` gồm `MucDichTep`, `LuuTruTep`, `ThuMucLuuTruTep`, `TepService` (`taiLen`, `gan`, `moNoiDung`), nhóm `tep` trong `AppProperties` kèm kiểm thư mục lúc khởi động, cấu hình multipart và Tomcat.
   - `POST /meter-readings/photos`.
   - `maTepAnh` ở `POST /meter-readings` với gắn trong transaction, `maTepAnh` trong `BanGhiChiSoResponse`.
   - `GET /meter-readings/{readingId}/photo` có kiểm phạm vi.

   Satisfies **AC-1**, **AC-2**, **AC-4**, **AC-7**, **AC-8**, **AC-10**
2. **Backend làm dày**:
   - Đủ lỗi tải lên, kể cả test 25 MB qua cổng thật.
   - Luật ảnh bắt buộc.
   - `maTepAnh` ở báo sự cố và `PUT` với ngữ nghĩa thay toàn bộ, `anhMinhChung` trong ba chi tiết nhật ký.
   - Job `DonTepChuaGan`.
   - Volume trong compose, `Dockerfile`, `.gitignore`, mã lỗi mới, sinh lại OpenAPI.

   Satisfies **AC-3**, **AC-5**, **AC-6**, **AC-9**, **AC-10**, **AC-15**
3. **Verify backend**: `/check verify ảnh minh chứng chỉ số backend`.
4. **Frontend đường mảnh**:
   - `pnpm gen:api`, `apiTep` cùng nhánh lỗi dùng chung, hàm tải ảnh.
   - `ChonAnhMinhChung` gồm thu nhỏ, tải ngay, xem trước, thử lại.
   - Gắn vào form ghi.
   - `AnhMinhChungBanGhi` trên `ket-qua-ban-ghi-card.tsx`.

   Satisfies **AC-12**, **AC-13**, **AC-14**
5. **Frontend hoàn tất**:
   - Form sửa và form báo sự cố.
   - Nhãn bắt buộc theo phân loại, ảnh trong hộp thoại xác minh, cột `"Ảnh"` ở hàng đợi.
   - Câu lỗi mới và câu `PAYLOAD_TOO_LARGE` chung.
   - Mục `/dev/ui` và test axe, rà WCAG AA.
   - Kiểm qua proxy Next.js với ảnh 9 MB và tệp 15 MB.

   Satisfies **AC-11**, **AC-13**, **AC-14**, **AC-15**, **AC-16**
6. **Verify và test**: `/check verify ảnh minh chứng chỉ số`, kèm thử trên một điện thoại thật: chụp, chọn từ thư viện, ảnh HEIC của iPhone, và hướng ảnh đúng sau khi thu nhỏ (`imageOrientation` của `createImageBitmap` hỗ trợ không đều trên iOS). Điện thoại mở bản demo qua http trong mạng LAN, nên đặt `COOKIE_SECURE=false` trong `.env`, nếu không thì đăng nhập thất bại trước khi kịp tải ảnh. Sau đó `/test ảnh minh chứng chỉ số`.

## Migration plan

**Strategy**: một lần triển khai `V24`; không cần chuyển dữ liệu vì `anh_minh_chung` đang trống ở mọi dòng.
**Phases**:
1. `V24` đổi kiểu cột và thêm ràng buộc; dừng nếu gặp giá trị khác `null` (AC-1).
**Rollback**: database dev thì tạo lại; chưa có môi trường thật nào có dữ liệu ngoài seed.
**Risks**: thêm volume mới cho bản demo; quên mount thì ảnh mất khi container bị tạo lại. AC-10 buộc khai `APP_TEP_THU_MUC` ở `prod`, nhưng không phát hiện được việc thư mục không phải volume.

## Consequences

**Positive**:
- UC06 và các phân hệ sau có sẵn kho tệp: chỉ cần thêm một mục đích và một endpoint tải lên của riêng mình.
- Endpoint ghi chỉ số giữ JSON, `DocTruong` và kiểu OpenAPI như cũ; ảnh tải lại được riêng khi sóng yếu mà không mất số đã nhập.
- Ảnh thu nhỏ ở trình duyệt chỉ vài trăm KB, nhanh ở tầng hầm và không còn vị trí GPS.
- BQL duyệt bản ghi chờ với chứng cứ; quyền xem bám đúng phạm vi tòa đã có.

**Negative / tradeoffs**:
- Nội dung ảnh không nằm trong backup database. Sao lưu phải chép thêm volume `tep-data-prod`, và bản sao của hai bên có thể lệch nhau về thời điểm.
- Có thể có tệp lạc trên đĩa không có dòng nào: backend chết đúng lúc giữa ghi đĩa và chèn dòng, hoặc job xóa tệp lỗi. Không có job đối chiếu đĩa với bảng.
- Không giới hạn số lần tải: một tài khoản bị chiếm có thể ghi tới 10 MB mỗi request liên tục cho tới khi job dọn sau 24 giờ.
- Ảnh cũ đã thay vẫn chiếm chỗ mãi mà không có đường xem trên giao diện; khi có tranh chấp phải tra nhật ký rồi mở tệp trên server.
- Ảnh giữ vô thời hạn; vài trăm ảnh mỗi tháng là vài GB sau vài năm.
- Gọi thẳng API vẫn lưu được ảnh còn EXIF.
- Bản ghi chờ cũ không có ảnh vẫn duyệt được, và kỹ thuật viên buộc phải thêm ảnh nếu sửa nó.
- Hai bản của luật "cần ảnh" (TypeScript để báo trước, service để quyết định); lệch thì server thắng.
- Lần đầu xem ảnh phải qua `apiTep` và object URL thay vì `<img src>` đơn giản, nên thêm một hook và việc thu hồi URL.
- HEIC chưa được kiểm trên máy thật; nếu trình duyệt không giải mã được, kỹ thuật viên phải đổi cài đặt camera hoặc chọn ảnh khác.

**Neutral**:
- Lệch schema gốc trong `sql/`: bảng mới `tep_luu_tru`, `anh_minh_chung` đổi từ đường dẫn thành mã tệp có khóa ngoại.
- `tep_dinh_kem` của UC06 không bị đụng. UC06 sẽ quyết định bỏ bảng đó hay giữ làm bảng nối tới `tep_luu_tru`.
- `BanGhiChiSoResponse` thêm một trường, tương thích ngược. `PUT` sửa có thêm một trường mà bản thiếu sẽ bị hiểu là bỏ ảnh, nên mọi client gọi `PUT` phải gửi lại `maTepAnh` hiện tại.
- Câu `PAYLOAD_TOO_LARGE` ở frontend đổi thành câu chung.
- Lần đầu `common` có job theo lịch ngoài job dọn phiên của spec 0005; dùng chung `SchedulingConfig` (một instance backend, không cần khóa phân tán).
- Nhánh `feat/chiso`, commit `feat(chiso): ảnh minh chứng chỉ số` gồm cả phần `common.tep`.

## Follow-up

- [ ] `/sync` đánh dấu các mục đã được giải quyết hoặc đã cũ:
  - Spec 0001: Follow-up "Khi tới UC06 (tệp đính kèm): chỉnh giới hạn body của proxy Next.js, `spring.servlet.multipart.max-file-size` 20MB và ánh xạ lỗi 413", nay làm ở đây. Câu "lưu tệp chốt khi tới UC06" ở bảng stack cũng đã cũ.
  - Spec 0003: Follow-up về component tải tệp, nay là `ChonAnhMinhChung`. Câu `PAYLOAD_TOO_LARGE` "giới hạn là 20MB" ở bảng lỗi đã cũ.
  - Spec 0018: Follow-up "thêm ảnh minh chứng vào `POST` và `PUT`". AC-7 của 0018 nay có thêm `maTepAnh`, và luật "không đổi gì thì không ghi" tính cả ảnh.
  - Spec 0019: Follow-up "ảnh minh chứng cho báo sự cố và xác minh".
  - Spec 0007: thêm trường `anhMinhChung` trong ba chi tiết nhật ký.
- [ ] `/sync` thêm vào `chiso/AGENTS.md` luật "cần ảnh khi kết quả là chờ xác minh" (hai bản, TypeScript và service), và tạo `common/tep/AGENTS.md` (hoặc một dòng ở root) về hợp đồng `TepService`, `MucDichTep` và volume.
- [ ] UC06: thêm mục đích mới (ảnh, video `mp4`, 20 MB), quyết định số phận `tep_dinh_kem`, và kiểm video 20 MB qua proxy Next.js, cả giới hạn body lẫn thời gian chờ của rewrite (spec 0001 đã nêu). Ảnh chỉ số sau khi thu nhỏ chỉ vài trăm KB nên chưa chạm tới.
- [ ] Cân nhắc sau: giới hạn số tệp chưa gắn mỗi người; job đối chiếu tệp lạc trên đĩa; đường xem ảnh cũ cho BQL; quy định thời gian giữ ảnh; sao lưu volume trong hướng dẫn demo.
