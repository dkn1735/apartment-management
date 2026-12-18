# 0039. Tệp ảnh, video đính kèm phiếu: mục đích tệp mới 20MB nhận MP4 và MOV, tải trước rồi gắn khi gửi phiếu, `tep_dinh_kem` thành bảng nối, xem theo phạm vi phiếu

**Date**: 2026-12-18
**Status**: In Progress

## Summary

Spec này cho cư dân đính tối đa 5 ảnh hoặc video minh chứng khi gửi phiếu hỗ trợ. Mỗi tệp được tải lên ngay khi chọn (ảnh thu nhỏ trên trình duyệt, video gửi nguyên, có thanh phần trăm), nhận về một mã tệp, rồi các mã đó đi kèm JSON gửi phiếu như cách ảnh chỉ số của spec 0021 đang làm. Kho tệp dùng chung `common.tep` có thêm mục đích mới nhận JPEG, PNG, WebP, MP4, MOV tới 20MB, và bảng `tep_dinh_kem` có sẵn được đổi thành bảng nối giữa phiếu và kho tệp. Ai xem được phiếu thì xem được tệp; video chỉ tải khi người xem bấm phát.

## Requirements

**User stories**:
- Là cư dân, tôi muốn đính ảnh, video sự cố ngay khi gửi phiếu, để BQL thấy rõ hiện trạng mà không phải hỏi lại.
- Là cư dân dùng iPhone, tôi muốn gửi được video quay bằng camera mặc định (MOV) mà không phải đổi định dạng.
- Là cư dân trên mạng di động, tôi muốn thấy video đã tải được bao nhiêu phần trăm, có thể hủy hoặc thử lại, mà không mất nội dung phiếu đã nhập.
- Là cư dân cùng căn, BQL hoặc kỹ thuật viên của tòa, tôi muốn xem ảnh và phát video trong chi tiết phiếu.

**Thuật ngữ** (dùng lại *phạm vi phiếu*, *căn của tôi*, *tòa của tôi* của spec 0038 và *tệp*, *gắn*, *tệp chưa gắn* của spec 0021):
- *Tệp đính kèm*: một dòng `tep_dinh_kem` có `ma_ticket`, trỏ tới đúng một dòng `tep_luu_tru` qua `ma_tep_luu_tru`. Mã của nó (`TEP` + 8 số) là mã giao diện dùng để tải nội dung; mã `TLT` của kho chỉ dùng lúc tải lên và lúc gắn.
- *Mục đích minh chứng*: `MucDichTep.MINH_CHUNG_SU_CO`, giá trị cột `'Minh chứng sự cố'`.
- *Trần 20MB*: 20 × 1024 × 1024 = 20.971.520 byte, trùng `spring.servlet.multipart.max-file-size` đang có.
- *Tệp chưa gắn của tôi*: dòng `tep_luu_tru` có `ma_nguoi_tai` là người gọi, `muc_dich = 'Minh chứng sự cố'`, `gan_luc IS NULL` (kể cả dòng đã quá 24 giờ mà job dọn chưa chạy tới).

**Acceptance criteria**:

*Dữ liệu*

- **AC-1**: Migration `V37__tep_dinh_kem_phieu_ho_tro.sql`, theo đúng mục Data model sketch:
  - `tep_luu_tru`: thay `chk_tlt_muc_dich` thành `IN ('Ảnh chỉ số', 'Minh chứng sự cố')` và `chk_tlt_loai_noi_dung` thành `IN ('image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/quicktime')` (DROP rồi ADD cùng tên).
  - `tep_dinh_kem`: nếu bảng đang có dòng nào, migration dừng bằng `RAISE EXCEPTION` với câu rõ ràng, không xóa dữ liệu. Bỏ bốn cột `ten_tep`, `dinh_dang`, `dung_luong_mb`, `duong_dan_luu_tru` (CHECK `chk_tep_dungluong` mất theo cột). Thêm `ma_tep_luu_tru VARCHAR(30) NOT NULL`, FK `fk_tdk_tep_luu_tru` tới `tep_luu_tru (ma_tep)` (không `ON DELETE`), UNIQUE `uq_tdk_tep_luu_tru` (UNIQUE này làm luôn index của khóa ngoại). Giữ nguyên PK `TEP`, `ma_ticket`, `ma_thong_bao`, `vai_tro_tep`, `chk_tep_vaitro`, `chk_tep_xor` và hai index đã có.
  - `SchemaMigrationTest`: bỏ `tep_dinh_kem.ten_tep` khỏi danh sách cột kiểm collation; thêm một ca vi phạm cho mỗi ràng buộc mới hoặc đổi (`chk_tlt_muc_dich`, `chk_tlt_loai_noi_dung`, `fk_tdk_tep_luu_tru`, `uq_tdk_tep_luu_tru`) và một ca cho thấy hai giá trị mới được nhận.

*Kho tệp dùng chung*

- **AC-2**: `LoaiTep` thêm `MP4("video/mp4", "mp4")` và `MOV("video/quicktime", "mov")`, nhận diện từ 12 byte đầu (đủ với `SO_BYTE_NHAN_DANG` hiện tại): byte 4 tới 7 là `ftyp`, rồi xét *major brand* (4 byte 8 tới 11, tên định dạng con ghi trong hộp `ftyp`). Brand `qt  ` (hai khoảng trắng cuối) là MOV. Brand thuộc `isom`, `iso2`, `iso4`, `iso5`, `iso6`, `mp41`, `mp42`, `avc1`, `M4V ` (một khoảng trắng cuối), `dash` là MP4. Brand khác (ví dụ `heic`, `mif1`, `avif`, `3gp4`) không thuộc loại nào, nên ảnh HEIC đổi đuôi thành `.mp4` vẫn bị từ chối. Ba loại ảnh cũ nhận diện như cũ.
- **AC-3**: `MucDichTep` thêm `MINH_CHUNG_SU_CO("Minh chứng sự cố", {JPEG, PNG, WEBP, MP4, MOV}, 20.971.520 byte)` và một thuộc tính mới *tối đa chưa gắn*: 10 cho `MINH_CHUNG_SU_CO`, không giới hạn cho `ANH_CHI_SO` (hành vi của spec 0021 không đổi). Câu lỗi sai loại đi theo mục đích: `ANH_CHI_SO` giữ `"Chỉ nhận ảnh JPEG, PNG hoặc WebP."`; `MINH_CHUNG_SU_CO` là `"Chỉ nhận ảnh JPEG, PNG, WebP hoặc video MP4, MOV."`; cả hai cùng mã `TEP_LOAI_KHONG_HO_TRO`. Gửi MP4 vào `POST /meter-readings/photos` vẫn nhận `TEP_LOAI_KHONG_HO_TRO`.
- **AC-4**: `TepService` thêm bốn method công khai, các phân hệ khác vẫn không đọc bảng `tep_luu_tru`:
  - `kiemConChoTai(MucDichTep, maNguoiTai)`: nếu mục đích có *tối đa chưa gắn* và số tệp chưa gắn của người đó cùng mục đích đã bằng hoặc hơn mức đó, ném 429 `TEP_QUA_NHIEU_CHUA_GAN` với câu `"Bạn đã tải quá nhiều tệp chưa gửi kèm phiếu. Hãy bỏ bớt tệp, gửi phiếu hoặc thử lại sau."`. Chỉ phân hệ gọi nó, một lần, trước khi đọc body (AC-5); `taiLen` **không** gọi lại, để mỗi lần tải chỉ có một câu đếm.
  - `ganNeuDuoc(maTep, MucDichTep, maNguoiGoi): boolean`: cùng câu `UPDATE` có điều kiện của spec 0021 AC-4, trả `true` khi đúng một dòng được gắn. `gan` hiện có gọi lại nó và vẫn ném `TepLoi.khongGanDuoc()` (câu về ảnh) như cũ. Cũng `Propagation.MANDATORY`.
  - `thongTin(Collection<String> maTep): Map<String, ThongTinTep>` với `ThongTinTep(maTep, tenGoc, loaiNoiDung, dungLuongByte)`, đọc trong transaction của người gọi.
  - `xoaChuaGanCuaToi(maTep, MucDichTep, maNguoiTai)`: xóa dòng bằng `DELETE ... WHERE ma_tep = ? AND muc_dich = ? AND ma_nguoi_tai = ? AND gan_luc IS NULL RETURNING khoa_luu_tru` trong một transaction ngắn riêng, commit rồi xóa nội dung trên đĩa như bước 3 của job dọn (spec 0021 AC-9: tệp đã mất thì bỏ qua, lỗi thì log WARN). Không có dòng khớp thì không làm gì. Gắn và xóa cùng điều kiện `gan_luc IS NULL` trên một dòng, nên chỉ một bên thắng.

  Thêm mã `TEP_QUA_NHIEU_CHUA_GAN` vào `TepErrorCodes`.

*Tải tệp lên (API-UC06-02)*

- **AC-5**: `POST /api/v1/support-tickets/upload-attachment`, `multipart/form-data` với một phần tên `tep`, `@ChoPhep(CU_DAN)`. Thứ tự: Spring Security và interceptor phân quyền chặn 401, 403 trước khi body được đọc (như 0021); rồi `kiemConChoTai` (AC-4) chạy **trước** khi phần `tep` được đọc: handler khai `consumes = multipart/form-data` (body khác thì 415 trước khi vào handler), nhận `MultipartHttpServletRequest` và chỉ gọi `getFile("tep")` sau bước kiểm (nhờ `resolve-lazily: true` đã bật; không filter hay interceptor nào trong chuỗi đọc tham số hay part trước đó). OpenAPI vẫn khai body multipart có phần `tep` dạng binary để `pnpm gen:api` sinh kiểu. `getFile("tep")` trả `null` (thiếu phần, sai tên, hoặc `tep` là trường chữ) thì handler ném 400 `VALIDATION_FAILED` với `errors[tep]` `"Vui lòng chọn tệp"`; tệp 0 byte do `taiLen` báo như cũ (`TepLoi.rong`). Luồng lấy bằng `getInputStream()` trong try-with-resources, tên gốc bằng `getOriginalFilename()` (có thể `null`; `TenGoc.lamSach` đã xử lý `null`, ký tự điều khiển, NFC và cắt 255 ký tự). Sau đó `TepService.taiLen(MINH_CHUNG_SU_CO, tenGoc, luồng, maNguoiGoi)` như spec 0021 AC-2 (nhận diện từ byte đầu, đếm, băm, ghi tạm rồi đổi tên, chèn dòng). Trả 201 `ApiResponse.created` với câu `"Tải tệp đính kèm thành công"` và `data` là `TepDaTaiLen` (`maTep`, `loaiNoiDung`, `dungLuongByte`, `taiLuc`).
- **AC-6**: Lỗi tải lên, mỗi lỗi đi qua `GlobalExceptionHandler` với vỏ bọc chuẩn:
  - Thiếu phần `tep`, phần sai tên, phần là chữ thường hoặc tệp 0 byte: 400 `VALIDATION_FAILED`, `errors` có trường `tep`.
  - Byte đầu không thuộc năm loại của mục đích: 400 `TEP_LOAI_KHONG_HO_TRO` với câu của AC-3.
  - Quá trần 20MB: 413 `PAYLOAD_TOO_LARGE`, không còn tệp tạm, không có dòng. Vì trần của mục đích trùng `max-file-size`, ca này thường đi qua nhánh `MaxUploadSizeExceededException` đã có.
  - Đủ 10 tệp chưa gắn: 429 `TEP_QUA_NHIEU_CHUA_GAN`, không ghi gì ra đĩa. Integration test kiểm ca này với một body 15MB qua cổng thật và nhận đúng 429 có vỏ bọc (Tomcat nuốt phần body chưa đọc nhờ `max-swallow-size: 32MB`).
  - Body không phải multipart: 415. Vai trò khác `CU_DAN`: 403. Chưa đăng nhập: 401.
  - Một integration test chứng minh body chưa bị đọc trước bước kiểm giới hạn: khi trả 429, không có tệp tạm multipart nào được tạo trong `java.io.tmpdir` cho request đó (hoặc một cách kiểm tương đương).
- **AC-6a**: `DELETE /api/v1/support-tickets/upload-attachment/{maTep}`, `@ChoPhep(CU_DAN)`, gọi `TepService.xoaChuaGanCuaToi(maTep, MINH_CHUNG_SU_CO, maNguoiGoi)`. Luôn trả 204 không body khi `maTep` khớp `^TLT[0-9]{8}$`, kể cả khi tệp không có, đã bị dọn, đã gắn, của người khác hay sai mục đích (không xóa gì, không lộ tệp của ai, gọi lại nhiều lần vẫn an toàn). Sai dạng thì 404 `NOT_FOUND`. Nhờ endpoint này, tệp cư dân bỏ hoặc hủy không còn tính vào giới hạn 10.

*Gửi phiếu kèm tệp (mở rộng API-UC06-01 của spec 0038)*

- **AC-7**: Body `POST /api/v1/support-tickets` nhận thêm trường tùy chọn `maTepDinhKem` (mảng chuỗi). Vắng, `null` hoặc `[]` thì phiếu không có tệp, hành vi như spec 0038. Kiểm sau `viTri`, cùng lượt 400 `VALIDATION_FAILED` của spec 0038 AC-2, một mục `errors` duy nhất ở trường `maTepDinhKem`, xét theo thứ tự và dừng ở luật đầu tiên sai:
  1. Không phải mảng: `"Danh sách tệp đính kèm không hợp lệ"`.
  2. Hơn 5 phần tử: `"Mỗi phiếu đính tối đa 5 tệp"`.
  3. Có phần tử không phải chuỗi hoặc không khớp `^TLT[0-9]{8}$`: `"Mã tệp không hợp lệ"`.
  4. Có hai phần tử trùng nhau: `"Tệp đính kèm bị trùng"`.
- **AC-8**: Trong đúng transaction tạo phiếu của spec 0038 AC-1, sau khi chèn phiếu và dòng lịch sử đầu:
  1. Gắn: duyệt các mã theo thứ tự **tăng dần của mã** (để mọi transaction khóa dòng `tep_luu_tru` cùng một thứ tự, không deadlock), gọi `TepService.ganNeuDuoc(maTep, MINH_CHUNG_SU_CO, maNguoiGoi)` cho từng mã, ghi lại mã nào hỏng cùng chỉ số của nó trong mảng gốc.
  2. Có ít nhất một mã hỏng thì ném lỗi (dưới đây), không chèn gì thêm.
  3. Không mã nào hỏng: chèn các dòng `tep_dinh_kem (ma_ticket, ma_tep_luu_tru, vai_tro_tep = 'Ảnh hiện trạng sự cố')` theo **thứ tự của mảng gốc**, để `ma_tep` tăng đúng thứ tự cư dân chọn.

  Mọi lần gắn đều chạy trước câu chèn trỏ tới tệp đó (giữ bất biến của spec 0021). Lỗi là 422 `TEP_KHONG_GAN_DUOC`, dựng bởi `PhieuHoTroLoi` của `hotro` (không dùng `TepLoi.khongGanDuoc` vì câu của nó nói về ảnh), với câu `"Tệp đính kèm đã hết hạn hoặc không dùng được, vui lòng tải lại tệp."` và một mục `errors` cho mỗi mã hỏng, `field` là `maTepDinhKem[i]` (`i` là chỉ số từ 0 trong mảng của request), `message` là câu trên. Transaction rollback: không có phiếu, không dòng lịch sử, không email, mọi tệp trở lại chưa gắn. Một mã cho mọi lý do (không có, đã dọn, của người khác, đã gắn, sai mục đích). Lỗi ràng buộc `fk_tdk_tep_luu_tru`, `uq_tdk_tep_luu_tru` lọt qua bước gắn được `LoiCoSoDuLieu` đổi sang `TEP_KHONG_GAN_DUOC` (không có `errors`). Thứ tự lỗi chung: 400 (AC-7 và 0038 AC-2), rồi 404 phạm vi căn (0038 AC-3), rồi 422 gắn tệp.
- **AC-9**: Hai request gửi phiếu dùng chung một mã tệp chạy song song: đúng một phiếu được tạo, request kia nhận 422 `TEP_KHONG_GAN_DUOC` (khóa dòng của câu `UPDATE`), không bao giờ 500 hay 409. Kể cả khi hai request mang cùng các mã theo thứ tự ngược nhau (`[X, Y]` và `[Y, X]`): nhờ gắn theo thứ tự tăng dần của mã, không có deadlock (SQLSTATE `40P01`).

*Xem tệp (API-UC06-04 mở rộng)*

- **AC-10**: `ChiTietPhieuHoTro` thêm `tepDinhKem` (luôn có mặt, mảng rỗng khi không có tệp), mỗi phần tử `{ maTep, tenGoc, loaiNoiDung, dungLuongByte }` với `maTep` là mã `TEP` của `tep_dinh_kem`, ba trường còn lại lấy từ `TepService.thongTin`. Sắp theo `tep_dinh_kem.ma_tep ASC` (đúng thứ tự cư dân chọn, vì các dòng được chèn theo thứ tự mảng). Áp dụng cho cả response 201 của gửi phiếu và `GET /support-tickets/{maTicket}`. `TomTatPhieuHoTro` của danh sách không đổi. Một `ma_tep_luu_tru` không có trong kết quả của `thongTin` là dữ liệu hỏng (khóa ngoại không cho xảy ra): ném `IllegalStateException`, ra 500 `INTERNAL_ERROR`.
- **AC-11**: `GET /api/v1/support-tickets/{maTicket}/attachments/{maTep}`, `@ChoPhep({ CU_DAN, BAN_QUAN_LY, KY_THUAT })`. Phiếu không tồn tại, ngoài *phạm vi phiếu*, `maTicket` sai dạng `TK` + 8 số, `maTep` sai dạng `^TEP[0-9]{8}$`, hoặc tệp không thuộc phiếu đó: đều 404 `NOT_FOUND` cùng câu của spec 0038 AC-3. Phạm vi và dòng `tep_dinh_kem` được đọc trong transaction chỉ đọc; luồng tệp (`TepService.moNoiDung`) mở ngoài mọi transaction. Trả 200 `ResponseEntity<Resource>` đọc dạng luồng, không bọc `ApiResponse`, với các header cuối cùng (kiểm sau khi Spring Security chạy):
  - `Content-Type` từ `loai_noi_dung`, `Content-Length` từ `dung_luong_byte`.
  - `Content-Disposition: inline; filename="tep-<maTep>.<jpg|png|webp|mp4|mov>"`.
  - `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-store`, `Content-Security-Policy: default-src 'none'; sandbox`.

  Springdoc khai năm loại nội dung cho 200. Không hỗ trợ `Range` (luôn 200 cả tệp). Dòng có mà nội dung trên đĩa mất: 500 `INTERNAL_ERROR`, log ERROR kèm mã tệp.

*Giao diện*

- **AC-12**: Hàm `taiTepPhieuHoTro(tep, tenTep, { onTienTrinh, signal })` trong `frontend/src/lib/phieu-ho-tro.ts` dùng `XMLHttpRequest` để có `upload.onprogress`. Đây là lời gọi API duy nhất không đi qua `api`, kèm comment giải thích lý do. Nó:
  - Gửi `FormData` với phần `tep` có tên tệp (`form.append("tep", blob, tenTep)`), header chống CSRF `X-Requested-With: XMLHttpRequest`.
  - Gặp 401 mà `refreshMiddleware` sẽ làm mới (cùng điều kiện kiểm `errorCode`), thì gọi `lamMoiPhien(fetch, location.origin)` có sẵn, rồi gửi lại nguyên body một lần. Làm mới thất bại thì xử lý đúng như middleware (chuyển trang hết phiên, tôn trọng `dangDangXuat`): phần xử lý này được tách thành một hàm dùng chung trong `refresh.ts` mà cả middleware lẫn XHR gọi, không chép lại.
  - Nhánh lỗi chung của `api.ts` được tách: `loiTuResponse` gọi một hàm mới nhận `(status, body đã parse hoặc undefined, đọc header)` và trả `ApiError` (giữ `requestId` từ body hoặc `X-Request-Id`, `retryAfter` từ `Retry-After`). XHR dùng đúng hàm đó với `xhr.status`, `JSON.parse(xhr.responseText)` (lỗi parse thì `undefined`) và `xhr.getResponseHeader`. Lỗi mạng (`onerror`, `ontimeout`) hoặc body không phải vỏ bọc thành `BACKEND_UNAVAILABLE`.
  - `signal` bị hủy thì gọi `xhr.abort()` và promise bị từ chối bằng một lỗi hủy riêng mà giao diện không hiện thành lỗi. Hủy trong lúc đang chờ làm mới phiên thì không gửi lại.
  - Kiểu kết quả là `components["schemas"]["TepDaTaiLen"]`.
- **AC-13**: Component dùng chung `ChonTepDinhKem` trong `frontend/src/components/form/`, theo token và quy tắc của `frontend/design.md`:
  - Nhãn `"Ảnh, video minh chứng (tùy chọn)"`, chữ gợi ý gắn bằng `aria-describedby`: `"Tối đa 5 tệp: ảnh JPEG, PNG hoặc video MP4, MOV, mỗi tệp tới 20MB. Video có thể chứa vị trí nơi quay."`.
  - Input `type="file" multiple accept="image/jpeg,image/png,image/webp,image/*,video/mp4,video/quicktime"`, không có `capture`.
  - Phân loại mỗi tệp đã chọn, theo thứ tự: `file.type` bắt đầu bằng `image/` (kể cả HEIC, GIF) là ảnh; `file.type` là `video/mp4` hoặc `video/quicktime` là video; `file.type` rỗng thì xét đuôi viết thường: `.jpg`, `.jpeg`, `.png`, `.webp`, `.heic` là ảnh, `.mp4`, `.mov` là video. Còn lại bị từ chối ngay với `"Chỉ nhận ảnh JPEG, PNG hoặc video MP4, MOV."`.
  - Ảnh: thu nhỏ và bỏ EXIF bằng đúng hàm của `frontend/src/lib/anh.ts` (spec 0021 AC-12), xuất JPEG, nên HEIC hay GIF trình duyệt giải mã được cũng thành JPEG; không giải mã được thì câu `CAU_LOI_ANH` hiện có. Tên gửi lên là tên gốc đổi đuôi `.jpg` (`tenTepJpg` của frontend). Video: hơn 20.971.520 byte thì `"Tệp quá lớn, tối đa 20MB."` và không gửi; còn lại gửi nguyên, tên giữ như gốc.
  - Trần 5 tính mọi dòng đang có trong danh sách (chờ tải, đang tải, đã tải, lỗi). Chọn vượt quá thì chỉ thêm đủ tới 5 theo thứ tự chọn, báo `"Mỗi phiếu đính tối đa 5 tệp."`. Bỏ hoặc hủy một dòng nhả chỗ ngay.
  - Bỏ một tệp đã tải xong, hoặc hủy đúng lúc tệp vừa tải xong (đã có `maTep`), thì gọi `DELETE .../upload-attachment/{maTep}` (AC-6a) ở nền, qua `api`; lỗi của lời gọi này bị bỏ qua (job dọn sẽ xóa sau 24 giờ). Rời trang mà chưa gửi phiếu thì không gọi (để job dọn lo).
  - Tệp hợp lệ vào hàng đợi và tải **lần lượt từng tệp** ngay sau khi chọn.
  - Mỗi tệp là một dòng: ảnh có ảnh xem trước (object URL của blob đã thu nhỏ), video có biểu tượng kèm tên và dung lượng. Trạng thái: chờ tải; đang tải (thanh `role="progressbar"` có `aria-valuenow`, `aria-valuemin`, `aria-valuemax` và nhãn, nút `"Hủy"`); đã tải (nút `"Bỏ"`); lỗi (câu theo `errorCode`, nút `"Thử lại"` gửi lại đúng blob đã có, nút `"Bỏ"`). Hủy thì tệp bị bỏ khỏi danh sách.
  - Component báo ra ngoài danh sách `maTep` đã tải theo thứ tự chọn, cờ `dangTai` (còn tệp chờ hoặc đang tải) và cờ `coLoi`.
  - Thêm vào `/dev/ui` với đủ trạng thái, có test axe.
- **AC-14**: Form gửi phiếu (`yeu-cau-ho-tro/moi/gui-phieu-view.tsx`) đặt `ChonTepDinhKem` sau ô vị trí:
  - Nút gửi khóa khi `dangTai` (chữ `"Đang tải tệp, vui lòng chờ."`) hoặc `coLoi` (chữ `"Có tệp tải lỗi: hãy thử lại hoặc bỏ tệp đó."`), chữ gắn với nút bằng `aria-describedby`.
  - Body có `maTepDinhKem` khi danh sách khác rỗng.
  - Nhận 422 `TEP_KHONG_GAN_DUOC`: bỏ các tệp ở chỉ số có trong `errors[].field` (không gọi `DELETE` cho chúng), hiện câu của AC-8 dưới component, giữ nguyên mọi ô khác và các tệp còn lại (vẫn chưa gắn, gửi lại được). `errors` rỗng (ca lỗi ràng buộc của AC-8) thì bỏ mọi tệp và hiện cùng câu.
  - Lỗi khác (mạng, 5xx) giữ nguyên nội dung và các mã tệp đã tải, gửi lại không tải lại tệp.
- **AC-15**: Trang chi tiết `/phieu-ho-tro/[maTicket]` có mục `"Tệp đính kèm"` sau mô tả, rỗng thì `"Không có tệp đính kèm"`:
  - Tải nội dung bằng `apiTep` (spec 0021 AC-14) qua hàm `layTepPhieuHoTro(maTicket, maTep)`, khóa query `["tep-phieu-ho-tro", maTicket, maTep]`, object URL thu hồi khi đổi khóa hoặc unmount.
  - Ảnh tự tải: ảnh thu nhỏ có `alt` `"Ảnh minh chứng <số thứ tự> của phiếu <maTicket>"`, nút `"Xem ảnh lớn"` mở hộp thoại ảnh lớn. Ảnh thu nhỏ và ảnh lớn dùng cùng một blob; hộp thoại dùng lại hộp thoại ảnh lớn của `AnhMinhChungBanGhi` (spec 0021, tách thành component dùng chung nếu cần), cỡ ảnh thu nhỏ theo `frontend/design.md` như ảnh chỉ số.
  - Video **không** tự tải: ô giữ chỗ `"Video <số thứ tự> (<dung lượng> MB)"` với nút `"Phát video"`; bấm thì tải (`"Đang tải video..."` trong `role="status"`), xong hiện `<video controls>` từ object URL và đưa focus vào trình phát. Trình duyệt báo lỗi phát (sự kiện `error`, ví dụ video HEVC trên Chrome máy tính) thì hiện `"Trình duyệt không phát được video này."` cùng nút `"Tải về"` (liên kết `download` với object URL, tên `tep-<maTep>.<đuôi>`).
  - Tải lỗi: `"Không tải được tệp"` với nút `"Thử lại"`. 404 của tệp xử lý như lỗi tải, không đổi cả trang.
- **AC-16**: `error-messages.ts` thêm câu cho `TEP_QUA_NHIEU_CHUA_GAN` (trùng câu server). Câu chung của `TEP_LOAI_KHONG_HO_TRO`, `TEP_KHONG_GAN_DUOC` giữ nguyên cho ảnh chỉ số; `ChonTepDinhKem` và form gửi phiếu dùng câu riêng của AC-3, AC-8 theo `errorCode`, không theo `message`.
- **AC-17**: Mọi phần giao diện mới đạt WCAG AA: chọn tệp, hủy, thử lại, bỏ, xem ảnh lớn, phát video, tải về dùng được bằng bàn phím với focus nhìn thấy; input tệp có nhãn; lỗi của từng tệp đọc được bằng trình đọc màn hình và gắn với dòng của tệp; tiến trình tải có giá trị đọc được; hộp thoại ảnh lớn giữ focus và trả focus về nút mở; mọi ảnh có `alt`, biểu tượng video có chữ đi kèm.
- **AC-18**: Kiểm ở `/check verify` và ghi vào `verify.md`, qua proxy rewrite của Next.js (`pnpm build && pnpm start`, gọi `http://localhost:3000/api/...`): một video 19MB tải lên nguyên vẹn (SHA-256 trong DB khớp tệp gốc) cả khi DevTools giả lập mạng chậm (rewrite không cắt kết nối giữa chừng); một tệp 21MB nhận 413 có vỏ bọc; một tài khoản đã có 10 tệp chưa gắn gửi tệp 15MB nhận 429 có vỏ bọc (proxy không cắt kết nối khi backend trả lời trước khi nhận hết body); thanh phần trăm chạy thật. Trên điện thoại thật: iPhone gửi được video quay bằng camera mặc định (ghi lại trình duyệt gửi MOV hay tự chuyển sang MP4), Android gửi được MP4, và video phát được trên trang chi tiết ở trình duyệt điện thoại.

## Decision

**Chosen option**: Option 1: Tải trước từng tệp qua `upload-attachment`, gắn danh sách `maTepDinhKem` trong transaction gửi phiếu, `tep_dinh_kem` đổi thành bảng nối tới `tep_luu_tru`.

Kho `common.tep` có thêm mục đích `'Minh chứng sự cố'` (năm loại, 20MB, tối đa 10 tệp chưa gắn mỗi người); `hotro` sở hữu endpoint tải lên, endpoint xem tệp và việc gắn, và chỉ gọi kho qua `TepService`.

**Quyết định kỹ thuật chốt khi viết spec** (mỗi mục: lựa chọn, lý do, phương án thứ hai):
- **Đường dẫn tải lên**: giữ `/api/v1/support-tickets/upload-attachment` của đặc tả Excel; chỉ đổi request (multipart thay cho JSON phiếu chép nhầm) và response (`TepDaTaiLen` thay cho `maDinhDanh`, `trangThai`). Ít lệch đặc tả nhất. Phương án hai: `/support-tickets/attachments` theo kiểu REST.
- **Mã tệp hiện ra ngoài**: chi tiết phiếu và đường xem dùng mã `TEP` của `tep_dinh_kem`; mã `TLT` chỉ sống giữa tải lên và gắn. Đường xem nằm dưới phiếu nên phạm vi kiểm một lần qua phiếu. Phương án hai: trả mã `TLT` (lộ cách lưu bên trong, và UC09 sau này có hai loại mã cho cùng một khái niệm).
- **Giá trị mục đích**: `'Minh chứng sự cố'`, tách khỏi `vai_tro_tep = 'Ảnh hiện trạng sự cố'` của bảng nối. Mục đích nói kho nhận gì (có cả video); vai trò nói tệp đứng ở đâu trong nghiệp vụ, giữ đúng giá trị gốc để UC07 thêm `'Ảnh nghiệm thu sau xử lý'`. Phương án hai: dùng chung chữ `'Ảnh hiện trạng sự cố'` cho cả hai (sai nghĩa khi tệp là video).
- **Nhận diện video**: danh sách *major brand* cố định (AC-2) thay vì nhận mọi hộp `ftyp`. Chặn được HEIC, AVIF, 3GP vốn cũng mở đầu bằng `ftyp`. Phương án hai: nhận mọi `ftyp` trừ `qt  ` là MP4 (nhận nhầm ảnh HEIC thành video).
- **Kiểm giới hạn chưa gắn trước khi đọc body**: handler lấy `MultipartHttpServletRequest` và chỉ đọc phần `tep` sau bước kiểm, để tài khoản đã chạm giới hạn không ghi thêm 20MB nào ra thư mục tạm. Phương án hai: `@RequestPart MultipartFile` như spec 0021 (body đã ghi ra `java.io.tmpdir` trước khi tới service).
- **Báo tệp hỏng bằng chỉ số**: `errors[].field = "maTepDinhKem[i]"`, theo cách đặt tên trường lồng phổ biến; giao diện biết ngay bỏ tệp nào. Phương án hai: dừng ở mã đầu tiên hỏng (cư dân phải gửi lại nhiều lần).
- **Tải lần lượt từng tệp**: một tệp một lúc trong hàng đợi, để video đầu tiên không chia băng thông di động với bốn tệp khác và thanh phần trăm có nghĩa. Phương án hai: tải song song (nhanh hơn trên wifi, nhưng năm thanh cùng bò chậm trên 4G).
- **XHR là ngoại lệ có chủ đích của luật "chỉ gọi API qua `api`"**: `fetch` chưa cho biết tiến trình gửi, nên tiến trình (engineer chọn) buộc dùng XHR. Ngoại lệ gói trong một hàm, dùng lại logic làm mới phiên và tạo `ApiError` đã có. Phương án hai: chỉ chữ `"Đang tải..."` qua `api`.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Phân chia trách nhiệm**:
- `common.tep`: `LoaiTep` thêm hai loại video; `MucDichTep` thêm mục đích và *tối đa chưa gắn*; `TepService` thêm `kiemConChoTai`, `ganNeuDuoc`, `thongTin`, `xoaChuaGanCuaToi`; `TepRepository` thêm câu đếm tệp chưa gắn theo người và mục đích, câu đọc thông tin theo danh sách mã, câu xóa tệp chưa gắn của một người. Vẫn không biết gì về phiếu, vẫn không có controller.
- `hotro`: controller mới (ví dụ `TepPhieuHoTroController`) cho hai endpoint tệp; `NhapLieuPhieuHoTro` đọc `maTepDinhKem`; `GuiPhieuHoTroService` gắn và chèn bảng nối; một lớp nhỏ (ví dụ `TepPhieuHoTroService`) lo tải lên và mở tệp sau khi kiểm phạm vi; `PhieuHoTroGhi` chèn `tep_dinh_kem`; `PhieuHoTroQuery` đọc danh sách tệp của phiếu và tìm `ma_tep_luu_tru` theo `(ma_ticket, ma_tep)`. Giữ mỗi lớp dưới khoảng 200 dòng.
- Giao diện: `ChonTepDinhKem` và hook tải hàng đợi trong `components/form/`, hàm tải XHR và hàm lấy tệp trong `lib/phieu-ho-tro.ts`, mục tệp đính kèm của trang chi tiết trong `phieu-ho-tro/[maTicket]/`.

**Data model sketch** (đích của `V37`):

`tep_luu_tru` (spec 0021), chỉ đổi hai CHECK:

| Ràng buộc | Sau `V37` |
|---|---|
| `chk_tlt_muc_dich` | `muc_dich IN ('Ảnh chỉ số', 'Minh chứng sự cố')` |
| `chk_tlt_loai_noi_dung` | `loai_noi_dung IN ('image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/quicktime')` |

`tep_dinh_kem` (đã có từ `V8`, đang trống), sau `V37`:

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_tep` | VARCHAR(30) | không | PK, `'TEP' \|\| lpad(nextval('seq_tep_dinh_kem')...)`, `chk_tep_dinh_kem_ma` (giữ) |
| `ma_ticket` | VARCHAR(30) | có | `fk_tep_ticket` tới `phieu_yeu_cau_ho_tro`, `idx_tep_dinh_kem_ma_ticket` (giữ) |
| `ma_thong_bao` | VARCHAR(30) | có | `fk_tep_thongbao`, index (giữ, cho UC09) |
| `vai_tro_tep` | VARCHAR(50) | không | `chk_tep_vaitro` (giữ); lát này luôn `'Ảnh hiện trạng sự cố'` |
| `ma_tep_luu_tru` | VARCHAR(30) | không | **mới**: `fk_tdk_tep_luu_tru` tới `tep_luu_tru (ma_tep)`, `uq_tdk_tep_luu_tru` |
| `ten_tep`, `dinh_dang`, `dung_luong_mb`, `duong_dan_luu_tru` | | | **bỏ** (đã có trong `tep_luu_tru`) |

`chk_tep_xor` giữ nguyên: mỗi dòng thuộc đúng một phiếu hoặc một thông báo.

Quan hệ: một phiếu có 0 tới 5 tệp đính kèm (trần 5 do service kiểm, vì tệp chỉ được gắn lúc tạo phiếu). Một tệp đính kèm trỏ tới đúng một `tep_luu_tru`; một `tep_luu_tru` được nhiều nhất một tệp đính kèm hoặc một bản ghi chỉ số trỏ tới (1 tới 0..1, nhờ mục đích khác nhau và `gan_luc` chỉ đặt một lần).

**State transitions** (tệp minh chứng, cùng vòng đời spec 0021):

```
(tải lên) ──> chưa gắn ──(gửi phiếu thành công)──> đã gắn (giữ mãi)
                  └──(job dọn, quá 24 giờ)──> bị xóa (dòng và nội dung)
```

Gửi phiếu thất bại thì transaction rollback, tệp vẫn chưa gắn. Không có chuyển từ đã gắn về chưa gắn; lát này không có thao tác bỏ tệp khỏi phiếu.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/support-tickets/upload-attachment` | POST | multipart `tep` (req) | 201 `maTep` (`TLT`), `loaiNoiDung`, `dungLuongByte`, `taiLuc` | `CU_DAN` | 400 `VALIDATION_FAILED`, 400 `TEP_LOAI_KHONG_HO_TRO`, 413 `PAYLOAD_TOO_LARGE`, 429 `TEP_QUA_NHIEU_CHUA_GAN`, 415 |
| `/api/v1/support-tickets/upload-attachment/{maTep}` | DELETE | `maTep` (`TLT`) | 204 | `CU_DAN` | 404 khi sai dạng |
| `/api/v1/support-tickets` | POST | như 0038 cộng `maTepDinhKem: string[]` (opt, tối đa 5) | 201 `ChiTietPhieuHoTro` có `tepDinhKem` | `CU_DAN` | 400 (`maTepDinhKem`), 404, 422 `TEP_KHONG_GAN_DUOC` với `errors[].field = maTepDinhKem[i]` |
| `/api/v1/support-tickets/{maTicket}` | GET | `maTicket` | `ChiTietPhieuHoTro` có `tepDinhKem` | `CU_DAN`, `BAN_QUAN_LY`, `KY_THUAT` | 404 |
| `/api/v1/support-tickets/{maTicket}/attachments/{maTep}` | GET | `maTicket`, `maTep` (`TEP`) | nội dung tệp, header AC-11 | `CU_DAN`, `BAN_QUAN_LY`, `KY_THUAT` | 404, 500 khi mất nội dung |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Tải lên | `maTep` (`TLT`) | sequence `seq_tep_luu_tru` (spec 0021) |
| Tải lên | `loaiNoiDung` | 12 byte đầu theo AC-2, không theo header client |
| Tải lên | `dungLuongByte`, `sha256`, `khoa_luu_tru`, `taiLuc` | như spec 0021 (đếm, băm, `Clock`, UUID) |
| Tải lên | `ten_goc` | tên trong phần `tep` (`getOriginalFilename()`), do giao diện đặt: ảnh là tên gốc đổi đuôi `.jpg` (`tenTepJpg` của frontend), video là tên gốc; server chỉ làm sạch bằng `TenGoc.lamSach` có sẵn |
| Xóa tệp chưa gắn | tệp nào được xóa | `maTep` trên đường dẫn, lọc thêm `ma_nguoi_tai` là người gọi, `muc_dich`, `gan_luc IS NULL` |
| Gửi phiếu | thứ tự gắn | các mã sắp tăng dần; thứ tự chèn bảng nối theo mảng gốc |
| Tải lên | `ma_nguoi_tai`, người bị đếm giới hạn | `PhamViTruyCap.maNguoiDung()` của người gọi |
| Tải lên | trần 20MB, năm loại, mức 10 | `MucDichTep.MINH_CHUNG_SU_CO` |
| Tải lên | số tệp chưa gắn | `COUNT(*)` trên `tep_luu_tru` theo `ma_nguoi_tai`, `muc_dich`, `gan_luc IS NULL` |
| Gửi phiếu | danh sách mã cần gắn | `maTepDinhKem` của request |
| Gửi phiếu | `gan_luc` | `Clock` (trong `TepService.ganNeuDuoc`) |
| Gửi phiếu | `vai_tro_tep` | hằng `'Ảnh hiện trạng sự cố'` trong `GiaTriPhieuHoTro` |
| Gửi phiếu | chỉ số `i` trong lỗi 422 | vị trí của mã trong mảng request |
| Chi tiết | `tepDinhKem[].maTep`, thứ tự | `tep_dinh_kem.ma_tep`, sắp tăng dần |
| Chi tiết | `tenGoc`, `loaiNoiDung`, `dungLuongByte` | `TepService.thongTin` theo `ma_tep_luu_tru` |
| Xem tệp | phạm vi | phiếu theo *phạm vi phiếu* của spec 0038 (`PhamViTruyCapService`) |
| Xem tệp | `Content-Type`, `Content-Length`, đuôi tên | `NoiDungTep` từ `TepService.moNoiDung` (`loai_noi_dung`, `dung_luong_byte`, `LoaiTep.duoi`) |
| UI tiến trình | phần trăm | `upload.onprogress` của XHR (`loaded / total`) |
| UI số thứ tự, dung lượng MB | `<số thứ tự>`, `<dung lượng> MB` | vị trí trong `tepDinhKem` (bắt đầu từ 1), `dungLuongByte / 1.048.576` làm tròn một chữ số thập phân |
| UI loại để chọn ảnh hay video | ảnh hay video | `loaiNoiDung` bắt đầu bằng `image/` hay `video/` |
| UI tên tải về | `tep-<maTep>.<đuôi>` | `maTep` và `loaiNoiDung` (bảng đuôi giống `LoaiTep`) |

**Key invariants**:
- Một tệp minh chứng chỉ được gắn bởi chính người tải, một lần, khi chưa bị dọn, đúng mục đích.
- Gắn chạy trước câu chèn `tep_dinh_kem` trong cùng transaction với tạo phiếu; phiếu, lịch sử và mọi tệp đính kèm cùng commit hoặc cùng rollback.
- Mỗi phiếu có tối đa 5 tệp đính kèm, không có hai dòng trỏ cùng một tệp (`uq_tdk_tep_luu_tru`).
- Tệp đã gắn không bao giờ bị ứng dụng xóa.
- `hotro` không đọc bảng `tep_luu_tru`; mọi thông tin về tệp đi qua `TepService`.
- Đường dẫn trên đĩa chỉ dựng từ `app.tep.thu-muc` và `khoa_luu_tru` do server sinh (spec 0021).
- Hành vi của `ANH_CHI_SO` và hai endpoint ảnh chỉ số không đổi.

**Security model**:
- Tải lên: chỉ `CU_DAN` đã đăng nhập. Không kiểm căn lúc tải (cư dân hết cư trú tải được nhưng không gửi được phiếu, tệp bị dọn sau 24 giờ); giới hạn 10 tệp chưa gắn chặn việc làm đầy đĩa, tối đa khoảng 200MB mỗi tài khoản cho tới khi job dọn chạy. Giới hạn là mềm: hai request song song có thể cùng qua bước đếm.
- Gắn: chỉ người đã tải. Đoán mã `TLT` tuần tự không gắn được tệp của người khác.
- Xem: đúng *phạm vi phiếu* của spec 0038; ngoài phạm vi, sai mã hay tệp không thuộc phiếu đều 404 như nhau. Không có đường xem tệp theo mã `TLT`.
- Nội dung không bao giờ chạy như HTML: loại kiểm từ byte đầu, `nosniff`, CSP `sandbox`, tên tệp do server đặt.
- Riêng tư: ảnh từ giao diện mất EXIF (kể cả GPS) nhờ canvas vẽ lại; video giữ metadata, có thể có vị trí nơi quay, nên form nhắc người gửi. Người xem đều đã biết địa chỉ căn. Gọi thẳng API vẫn lưu được ảnh còn EXIF.
- `Cache-Control: private, no-store` để tệp không nằm lại trong bộ nhớ đệm đĩa của trình duyệt trên máy dùng chung; blob đã tải chỉ sống trong bộ nhớ của tab và bị thu hồi khi rời trang.
- Xóa tệp chưa gắn: chỉ tệp của chính người gọi, chưa gắn, đúng mục đích; mọi ca khác trả cùng 204 nên không dò được tệp của ai.
- Không có dữ liệu thuộc phạm vi tuân thủ riêng; không ghi nhật ký kiểm toán cho tải lên (giống spec 0021), log INFO mã tệp, dung lượng, người tải, không log tên gốc.

**Configuration required**: không có biến môi trường mới. Dùng lại `APP_TEP_THU_MUC`, `app.tep.cron-don`, giới hạn multipart (20MB, 21MB), `max-swallow-size` 32MB và `proxyClientMaxBodySize: "21mb"` đã có từ spec 0021.

**Critical test scenarios**:
- Happy path: cư dân tải một ảnh JPEG và một video MP4, gửi phiếu với hai mã, phiếu có hai `tepDinhKem` đúng thứ tự; cư dân cùng căn và BQL của tòa tải được cả hai tệp với đúng byte và header. Verifies **AC-5**, **AC-8**, **AC-10**, **AC-11**
- Nhận diện loại: MOV (`qt  `) ghi `video/quicktime`; MP4 brand `isom` và `mp42` ghi `video/mp4`; HEIC đổi đuôi `.mp4` và HTML đặt `Content-Type: video/mp4` nhận `TEP_LOAI_KHONG_HO_TRO` với câu mới; MP4 gửi vào endpoint ảnh chỉ số vẫn bị từ chối. Verifies **AC-2**, **AC-3**, **AC-6**
- Giới hạn: tệp 20.971.520 byte qua, thêm 1 byte nhận 413; tệp chưa gắn thứ 11 nhận 429 và không có gì được ghi ra thư mục tệp; sau khi gửi phiếu gắn bớt tệp thì tải tiếp được. Verifies **AC-4**, **AC-6**
- Gắn sai: mã của người khác, đã gắn vào phiếu khác, đã bị job dọn, mục đích ảnh chỉ số, đều làm cả phiếu bị từ chối 422 với `maTepDinhKem[i]` đúng chỉ số, không có phiếu, lịch sử, email, và các tệp tốt vẫn chưa gắn. Verifies **AC-8**
- Song song: hai request gửi phiếu cùng một mã, đúng một phiếu được tạo; hai request mang `[X, Y]` và `[Y, X]` không deadlock. Verifies **AC-9**
- Xóa tệp chưa gắn: xóa tệp của mình thì dòng và nội dung mất, giới hạn có chỗ lại; tệp đã gắn, của người khác, không có đều trả 204 mà không đổi gì. Verifies **AC-6a**
- Body chưa bị đọc: request bị 429 không tạo tệp tạm multipart; thiếu phần `tep` hoặc `tep` là trường chữ nhận 400 `errors[tep]`. Verifies **AC-5**, **AC-6**
- Kiểm đầu vào: không phải mảng, 6 mã, mã sai dạng, mã trùng, mỗi ca một câu đúng; lỗi `tieuDe` và `maTepDinhKem` cùng lúc thì cả hai mục có trong `errors`. Verifies **AC-7**
- Auth/permission: BQL tòa khác, cư dân căn khác nhận 404 ở đường xem; `maTep` của phiếu khác trên đường của phiếu này nhận 404; BQL và kỹ thuật nhận 403 khi tải lên; kế toán nhận 403 ở đường xem. Verifies **AC-5**, **AC-11**
- Migration: `V37` chạy trên database trống và database seed; bảng `tep_dinh_kem` có dòng thì dừng. Verifies **AC-1**
- UI (Vitest): XHR gửi multipart có header chống CSRF và báo tiến trình; gặp 401 thì làm mới rồi gửi lại nguyên body; hủy không hiện lỗi; hàng đợi tải lần lượt; video 21MB và tệp `.avi` bị chặn trước khi gửi; nút gửi khóa khi đang tải hoặc có lỗi; 422 bỏ đúng tệp theo chỉ số; video chỉ tải khi bấm "Phát video", lỗi phát hiện "Tải về"; object URL thu hồi khi unmount; axe sạch cho `ChonTepDinhKem` và mục tệp đính kèm. Verifies **AC-12** tới **AC-17**

## Build plan

Tracer Bullet theo năm bước của scope: một đường mảnh chạy thật từ đĩa tới API cho một ảnh, rồi làm dày; frontend tương tự. Một migration `V37` ngay ở lát đầu, vì đường mảnh đã cần cả CHECK mới lẫn bảng nối.

1. **Backend đường mảnh**:
   - `V37` và các ca mới của `SchemaMigrationTest`.
   - `LoaiTep` (MP4, MOV), `MucDichTep.MINH_CHUNG_SU_CO`, `TepService.ganNeuDuoc`, `thongTin`.
   - `POST /support-tickets/upload-attachment` (chưa có giới hạn chưa gắn).
   - `maTepDinhKem` ở gửi phiếu: đọc, gắn, chèn bảng nối, 422 có chỉ số.
   - `tepDinhKem` trong `ChiTietPhieuHoTro`, `GET .../attachments/{maTep}` có kiểm phạm vi.

   Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-5**, **AC-7**, **AC-8**, **AC-10**, **AC-11**
2. **Backend làm dày**:
   - `kiemConChoTai`, đọc phần `tep` sau bước kiểm, mã `TEP_QUA_NHIEU_CHUA_GAN`, test 429 với body 15MB qua cổng thật.
   - `xoaChuaGanCuaToi` và `DELETE .../upload-attachment/{maTep}`.
   - Gắn theo thứ tự tăng dần của mã, test hai thứ tự ngược nhau.
   - Đủ lỗi tải lên, câu sai loại theo mục đích, ánh xạ `fk_tdk_tep_luu_tru`, `uq_tdk_tep_luu_tru` qua `LoiCoSoDuLieu`, test song song.
   - Sinh lại `docs/api/openapi.json`, `PhanQuyenCoverageTest` xanh với hai handler mới.

   Satisfies **AC-4**, **AC-6**, **AC-6a**, **AC-8**, **AC-9**
3. **Verify backend**: `/check verify tệp ảnh, video đính kèm phiếu backend`.
4. **Frontend đường mảnh**:
   - `pnpm gen:api`, tách hàm làm mới phiên dùng chung và hàm tạo `ApiError` dùng chung, `taiTepPhieuHoTro` bằng XHR, `layTepPhieuHoTro`.
   - `ChonTepDinhKem` với hàng đợi lần lượt, thu nhỏ ảnh, thanh tiến trình, hủy, thử lại, bỏ.
   - Gắn vào form gửi phiếu, khóa nút, `maTepDinhKem` trong body.
   - Mục tệp đính kèm trên trang chi tiết với ảnh tự tải.

   Satisfies **AC-12**, **AC-13**, **AC-14**, **AC-15**
5. **Frontend hoàn tất**:
   - Video chỉ tải khi bấm, lỗi phát và nút tải về, hộp thoại ảnh lớn.
   - Bỏ hoặc hủy tệp đã tải gọi `DELETE` ở nền.
   - Xử lý 422 theo chỉ số, câu lỗi mới, mục `/dev/ui` và test axe, rà WCAG AA.
   - Kiểm qua proxy Next.js với video 19MB (cả mạng chậm) và tệp 21MB.

   Satisfies **AC-6a**, **AC-13**, **AC-14**, **AC-15**, **AC-16**, **AC-17**, **AC-18**
6. **Verify và test**: `/check verify tệp ảnh, video đính kèm phiếu`, kèm thử trên iPhone và điện thoại Android thật (mở bản demo qua http trong LAN cần `COOKIE_SECURE=false` trong `.env`, như spec 0021). Sau đó `/test tệp ảnh, video đính kèm phiếu`. Satisfies **AC-18**

## Consequences

**Positive**:
- Cư dân gửi được chứng cứ ngay trong phiếu, kể cả video iPhone, nên BQL ít phải hỏi lại hay xuống hiện trường chỉ để xem.
- Endpoint gửi phiếu vẫn là JSON, `NhapLieuPhieuHoTro` và kiểu OpenAPI như cũ; tệp lỗi thử lại riêng mà không mất nội dung phiếu.
- `tep_dinh_kem` thành bảng nối dùng chung: UC07 (ảnh nghiệm thu) và UC09 (tệp thông báo) chỉ cần thêm `vai_tro_tep`, không thêm bảng, không chép thông tin tệp.
- Kho tệp có giới hạn tệp chưa gắn cho mục đích mở cho cư dân, cấu hình theo từng mục đích.

**Negative / tradeoffs**:
- Đĩa: mỗi phiếu tới 100MB khi toàn video 20MB, giữ vô thời hạn và không nằm trong backup database. Volume `tep-data-prod` phải được sao lưu riêng.
- Video giữ metadata, có thể lộ vị trí nơi quay cho người trong phạm vi phiếu; chỉ có lời nhắc trên form.
- Video HEVC (MOV của iPhone, và nhiều MP4 mới) có thể không phát được trên Chrome, Firefox máy tính; BQL phải tải về để xem bằng ứng dụng khác.
- Video tải cả tệp vào bộ nhớ trình duyệt (blob tới 20MB) trước khi phát, không tua trước khi tải xong; không hỗ trợ `Range`.
- XHR là một ngoại lệ của luật "chỉ gọi API qua `api`", với đường làm mới phiên riêng; sửa logic làm mới phiên sau này phải nhớ cả hai nơi dùng (giảm bớt nhờ tách hàm dùng chung).
- Giới hạn 10 tệp chưa gắn là mềm (song song có thể vượt chút) và vẫn để 413 hoặc 429 tới sau khi client đã gửi xong body trong vài ca.
- Mất response sau khi phiếu đã commit rồi bấm gửi lại sẽ nhận 422 `TEP_KHONG_GAN_DUOC` (tệp đã gắn vào phiếu vừa tạo) thay vì thành công; cư dân thấy phiếu trong danh sách nhưng có thể bối rối.
- Không bổ sung tệp sau khi gửi, không bỏ tệp đã gắn khỏi phiếu.
- Ba bản của luật loại và dung lượng (TypeScript để báo trước, `LoaiTep`, `MucDichTep` để quyết định, CHECK của database); lệch thì server thắng.

**Neutral**:
- Lệch schema gốc trong `sql/`: `tep_dinh_kem` mất bốn cột lưu trữ, thêm `ma_tep_luu_tru`. Lệch đặc tả Excel ở request và response của `upload-attachment`, và thêm `DELETE .../upload-attachment/{maTep}` mà đặc tả không có.
- `ChiTietPhieuHoTro` thêm một trường, tương thích ngược với client hiện có.
- Mục đích `'Minh chứng sự cố'` khác chữ với vai trò `'Ảnh hiện trạng sự cố'`; người đọc database cần biết hai cột mang hai ý.
- Email báo phiếu mới của spec 0038 không đổi (không nhắc tệp). Gắn tệp không thêm bước vào dòng thời gian.
- Nhánh `feat/gui-theo-doi-phieu-ho-tro` hiện tại hoặc nhánh mới theo `feat/`; commit `feat(hotro): tệp ảnh, video đính kèm phiếu` gồm cả phần `common.tep`.

## Follow-up

- [ ] `/sync` cập nhật `common/tep/AGENTS.md`: mục đích thứ hai, *tối đa chưa gắn*, `ganNeuDuoc`, `thongTin`, nhận diện video theo brand.
- [ ] `/sync` ghi vào root `AGENTS.md` (luật Lỗi, phần frontend) ngoại lệ XHR của `taiTepPhieuHoTro` để agent sau không coi là vi phạm.
- [ ] `/sync` đánh dấu Follow-up "UC06: thêm mục đích mới, quyết định số phận `tep_dinh_kem`, kiểm video 20MB qua proxy" của spec 0021 là đã làm ở đây, và ghi `tepDinhKem` vào hợp đồng chi tiết phiếu của spec 0038.
- [ ] UC07: ảnh nghiệm thu dùng lại `tep_dinh_kem` với `vai_tro_tep = 'Ảnh nghiệm thu sau xử lý'` và cùng kho; khi đó quyết định kỹ thuật viên tải lên qua endpoint nào và mục đích nào.
- [ ] Cân nhắc sau: bổ sung tệp khi phiếu chưa hoàn thành (ghi dòng thời gian); hỗ trợ `Range` để tua video khi chưa tải xong; gỡ metadata video; quy định thời gian giữ tệp; hướng dẫn sao lưu volume trong tài liệu demo.
