# Review, feat/thu-hep-pham-vi-tai-khoan-bql-toa, 2026-12-19

**Reviewed by**: Gemini Neon (High)
**Scope**: 42 files, feat/thu-hep-pham-vi-tai-khoan-bql-toa vs origin/main
**Verdict**: Changes requested

## Summary

Thay đổi thu hẹp phạm vi quản lý tài khoản của BQL theo tòa nhà dựa trên hồ sơ cư trú thật (spec 0042), bổ sung bộ lọc tòa và trường `toaNha` trên API cùng giao diện `/tai-khoan`, đồng thời siết ô chọn cư dân và bước thêm hồ sơ cư trú bằng `dinhDanhXacNhan`. Thiết kế cốt lõi gọn, gom luật SQL vào một chỗ duy nhất là `ToaCuDanQuery`, giữ đúng thứ tự kiểm 404 trước 403 ở tất cả bảy endpoint tài khoản và tải `toaNha` theo lô không phát sinh N+1. Tuy nhiên kiểm thử tích hợp còn hai vấn đề lớn cần sửa trước khi merge: kịch bản chạy đua AC-13 thực tế không làm cư dân rời phạm vi của BQL nên luôn qua mà không kiểm được nhánh 404, và bộ test bảo mật còn bỏ sót ba trên bảy endpoint tài khoản, thứ tự 404 trước 403, cùng trường hợp cư dân ngoài phạm vi `Ngừng hoạt động` ở AC-14.

## Major

### 🟠 Test chạy đua AC-13 không bao giờ đưa cư dân ra khỏi phạm vi BQL, `backend/src/test/java/vn/edu/hust/chungcu/auth/TaiKhoanPhamViToaIntegrationTest.java:279-304`

**Problem**: Test `datLaiMatKhauChayDuaVoiHuyHoSoHoacXongHoacNotFound` tạo một cư dân chỉ có duy nhất một hồ sơ `Chờ xác minh` ở `A-0101`, sau đó luồng thứ hai cập nhật hồ sơ đó thành `Đã hủy`. Khi hồ sơ duy nhất bị hủy, tập tòa của cư dân trở thành rỗng, biến người này thành cư dân chưa có hồ sơ và theo luật AC-4 vẫn nằm trong phạm vi của mọi BQL kể cả `bqlA`. Vì vậy `datLai(this.bqlA, cuDan)` luôn trả 200 ở mọi thứ tự chạy và không bao giờ chạm nhánh 404. Ngoài ra `DatLaiMatKhauService.datLai` băm bcrypt ngoài transaction (tốn vài chục mili giây) trong khi câu `jdbc.update` chạy rất nhanh trên đúng một vòng lặp, nên hai transaction DB hầu như không thực sự giao nhau.

**Why it matters**: Kịch bản AC-13 bị xanh giả: test vẫn vượt qua ngay cả khi khóa dòng hoặc bước kiểm phạm vi bị lỗi lúc cư dân vừa rời phạm vi đồng thời với thao tác ghi.

**Suggested fix**: Tạo sẵn thêm một hồ sơ được tính ở tòa B (ví dụ `hoSo(cuDan, "B-0101", "Hợp lệ")`) để việc hủy hồ sơ `A-0101` thực sự đẩy cư dân ra khỏi phạm vi của `bqlA`, hoặc chạy đua giữa thao tác ghi của `bqlA` với việc thêm hồ sơ tòa B cho cư dân chưa có hồ sơ. Nên dùng thao tác ghi không có bước băm bcrypt trước transaction (như `doiTrangThai` hoặc `capNhat`) và lặp vài lượt để hai transaction DB thực sự cạnh tranh.

### 🟠 Thiếu kiểm thử tích hợp cho ba trên bảy endpoint tài khoản, thứ tự 404 trước 403 và nhánh chống lộ trạng thái AC-14, `backend/src/test/java/vn/edu/hust/chungcu/auth/TaiKhoanPhamViToaIntegrationTest.java:163-192`

**Problem**:
1. Với AC-2, `taoTaiKhoanThiThayNgayVaThaoTacGhiNgoaiPhamViLaBaMuoiBon` chỉ gọi `POST /reset-password`, `PUT /status` (trên tài khoản `Hoạt động`) và `DELETE /login-lock`; cộng với `GET /{ma}` ở test khác là bốn trên bảy endpoint. Ba endpoint `PUT /{ma}`, `PUT /{ma}/roles/{vaiTro}` và `DELETE /{ma}/roles/{vaiTro}` chưa được kiểm, thứ tự trả 404 trước 403 (gửi vai trò khác `CU_DAN` hoặc đổi trạng thái tài khoản `Ngừng hoạt động` ngoài phạm vi) chưa được kiểm, và chưa kiểm chắc rằng không có bản ghi `nhat_ky_kiem_toan` mới hay phiên bị thu hồi khi trả 404.
2. Với AC-14 (`TaiKhoanPhamViToaIntegrationTest.java:217-243` và `KiemPhamViCuDanTest.java`), chưa có test nào cho cư dân ngoài phạm vi đang ở trạng thái `Ngừng hoạt động` khi gọi `POST /api/v1/residency-records` thiếu hoặc sai `dinhDanhXacNhan` để khóa chắc kết quả là 404 `Không tìm thấy cư dân` thay vì lộ 422 `CUTRU_TAI_KHOAN_NGUNG_HOAT_DONG`.
3. Ở `bqlChuaGanToaChiThayCuDanChuaCoHoSo` (dòng 183), test đăng nhập lại để lấy token mới sau khi xóa phân công tòa thay vì dùng tiếp `this.bqlA`, nên yêu cầu AC-6 (đổi phân công có hiệu lực ngay ở request kế tiếp không cần đăng nhập lại) và yêu cầu AC-5 (BQL chưa gán tòa vẫn tạo được tài khoản cư dân) chưa được xác nhận.

**Why it matters**: Đây là các bất biến bảo mật chống dò sự tồn tại, vai trò và trạng thái tài khoản ngoài phạm vi. Dù mã hiện tại đi chung qua `TaiKhoanDichService.khoa` và đặt `kiemCuDan.kiem` đúng chỗ, mọi chỉnh sửa sau này làm đảo thứ tự kiểm ở từng service sẽ lọt qua bộ test.

**Suggested fix**: Bổ sung khẳng định cho đủ bảy endpoint ngoài phạm vi (gồm các ca 404 trước 403 và kiểm số dòng `nhat_ky_kiem_toan` không tăng), thêm ca tích hợp cư dân ngoài phạm vi `Ngừng hoạt động` ở `POST /api/v1/residency-records`, và dùng lại token `this.bqlA` sẵn có trong test gỡ phân công tòa kèm khẳng định BQL chưa gán tòa vẫn gọi được `POST /api/v1/accounts`.

## Minor

### 🟡 BQL kiêm BQT hoặc Kế toán lọc `maToaNha` không tồn tại trả 200 rỗng thay vì 404, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/TaiKhoanTraCuuService.java:101-104`

**Problem**: Điều kiện `if (locToa != null && !phamViToa.toanBo() && !phamViToa.maToaNha().contains(locToa))` bỏ qua bước kiểm 404 khi `phamViToa.toanBo()` là `true`. Với người có `BAN_QUAN_LY` kèm `BAN_QUAN_TRI` hoặc `KE_TOAN` (không phải Admin), `phamViToa` trả `TOAN_BO`, nên gửi `?maToaNha=ZZ` cho ra 200 trang rỗng thay vì 404 `Không tìm thấy dữ liệu yêu cầu`.

**Why it matters**: Spec 0042 AC-7 quy định với BQL thì tòa không nằm trong phạm vi (kể cả tòa không tồn tại) phải trả 404 qua `PhamViTruyCap.yeuCauToaNha` giống `/residency-records`, và chỉ Admin mới nhận trang rỗng cho tòa không tồn tại. Hành vi hiện tại lệch giữa `/accounts` và `/residency-records` đối với tài khoản kiêm nhiệm.

**Suggested fix**: Nếu `!nguoi.laAdmin()` và `locToa != null`, kiểm `phamViTruyCap.cuaNguoiDangGoi().yeuCauToaNha(locToa)` (tập tòa của BQT/Kế toán từ `PhamViTinhToan` chứa đúng các tòa có thật nên tòa không tồn tại vẫn ra 404).

### 🟡 Chuẩn hóa từ khóa ở `CuTruDinhDanhService.tuKhoa` chưa khớp với `SoDienThoaiChuanHoa.boPhanCach`, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/CuTruDinhDanhService.java:76-78`

**Problem**: Trong `CuTruDinhDanhQuery.timLuaChon` (dòng 82 đến 89), điều kiện `khopTuKhoa(tuKhoa, thamSo)` được ghép `AND` với điều kiện khớp chính xác `n.so_dien_thoai = :chinhXac OR c.so_cccd = :chinhXac`. Tuy nhiên `tuKhoa(q)` (dòng 137 đến 146) dùng `BO_CCCD = Pattern.compile("[\\s\\-]")` (không bỏ dấu chấm `.` và khoảng trắng Unicode `\p{Z}` như NBSP `\u00A0`) và `BO_SDT = Pattern.compile("[\\s.\\-]")` (không bỏ `\p{Z}`), trong khi `chinhXac` dùng `SoDienThoaiChuanHoa.boPhanCach` có bỏ `[\\s\\p{Z}.\\-]`. Nếu BQL gõ CCCD có dấu chấm (như `001.026.000.014`) hoặc dán số chứa dấu cách không ngắt dòng `\u00A0`, nhánh `chinhXac` khớp nhưng `khopTuKhoa` trả sai nên cư dân ngoài phạm vi vẫn không hiện ra, trái với AC-9 và lệch với `KiemPhamViCuDan` khi gửi form.

**Why it matters**: Người dùng dán số điện thoại hoặc CCCD từ văn bản hoặc gõ dấu chấm ngăn cách vào ô tìm cư dân sẽ không tìm thấy cư dân tòa khác dù nhập đúng toàn bộ số.

**Suggested fix**: Dùng cùng tập ký tự phân cách `[\\s\\p{Z}.\\-]` (hoặc tái dùng logic bỏ phân cách của `SoDienThoaiChuanHoa`) khi tính `sdt` và `cccd` trong `tuKhoa`, hoặc cho nhánh khớp chính xác theo `chinhXac` không bị chặn bởi `khopTuKhoa`.

### 🟡 Chưa kiểm kiểu dữ liệu và độ dài tối đa 20 của `dinhDanhXacNhan` ở server, `backend/src/main/java/vn/edu/hust/chungcu/cutru/service/ThemHoSoCuTruService.java:111-130`

**Problem**: `ThemHoSoCuTruRequest` khai báo `dinhDanhXacNhan` là `JsonNode` kèm `@Schema(type = "string", maxLength = 20)` và spec 0042 AC-14 nêu rõ "(chuỗi, tối đa 20 ký tự)", nhưng `ThemHoSoCuTruService.kiem` không kiểm trường này. Giá trị sai kiểu (như số hoặc object) hoặc chuỗi dài hàng trăm KB không bị trả 400 `VALIDATION_FAILED`: nếu cư dân trong phạm vi thì yêu cầu vẫn thành công 201, còn ngoài phạm vi thì chạy regex `SoDienThoaiChuanHoa.boPhanCach` trên chuỗi không giới hạn rồi trả 404. Ở giao diện (`frontend/src/app/(app)/can-ho/them-ho-so-cu-tru-dialog.tsx:183`), điều kiện `tuKhoaLucChon.trim().length <= 20` cũng âm thầm bỏ qua `dinhDanhXacNhan` nếu BQL gõ nhiều dấu cách làm tổng độ dài vượt 20 ký tự dù ô tìm `resident-options` vẫn nhận và trả kết quả.

**Why it matters**: Hợp đồng OpenAPI và thực thi server không khớp, đồng thời bỏ qua giới hạn kích thước đầu vào trước khi xử lý regex.

**Suggested fix**: Kiểm trong `ThemHoSoCuTruService.kiem` khi `dinhDanhXacNhan` có mặt và khác `null`: phải là chuỗi JSON và có độ dài sau cắt khoảng trắng không quá 20 ký tự, sai thì thêm `FieldError("dinhDanhXacNhan", ...)` để trả 400. Ở hộp thoại frontend, rút gọn ký tự phân cách trước khi cắt hoặc giữ đúng quy chuẩn độ dài tương ứng để tránh mất giá trị xác nhận hợp lệ.

### 🟡 `TaiKhoanPhamViToaIntegrationTest` để lại cư dân `"Cư Dân Thử"` trên DB seed dùng chung, có nguy cơ gãy ngẫu nhiên ở giới hạn `LIMIT 20`, `backend/src/test/java/vn/edu/hust/chungcu/auth/TaiKhoanPhamViToaIntegrationTest.java:60-68`

**Problem**: `donDep()` chỉ xóa `ho_so_cu_tru` của các tài khoản tạo trong test mà không xóa dòng `cu_dan` và `nguoi_dung_he_thong`, khiến tám cư dân mang tên `"Cư Dân Thử"` ở lại DB dùng chung dưới dạng cư dân chưa có hồ sơ. Cùng với các lớp test khác gọi `TaiKhoanApi.cuDanMoi()` trên cùng `SeedTestcontainersConfiguration`, hiện đã có khoảng 17 bản ghi `"Cư Dân Thử"` tích lũy. Dòng 231 gọi `luaChon(this.bqlB, "Cư Dân Thử")` vốn sắp `ORDER BY n.ho_ten ASC, c.ma_cu_dan ASC LIMIT 20`; chỉ cần thêm ba bản ghi `"Cư Dân Thử"` trước đó là `maCuDan` mới nhất bị đẩy ra ngoài top 20 và test thất bại tùy thứ tự chạy.

**Why it matters**: Test tích hợp phụ thuộc thứ tự chạy sẽ gây đỏ CI bất ngờ khi các tính năng sau bổ sung thêm vài test dùng `TaiKhoanApi.cuDanMoi()`.

**Suggested fix**: Dùng tên riêng duy nhất cho cư dân tạo trong `oChonVaThemHoSoChanCuDanNgoaiPhamViTruSoDungSo` (hoặc xóa sạch `cu_dan` và `nguoi_dung_he_thong` của `taoTrongTest` trong `donDep()`).

### 🟡 Thiếu kiểm thử lặp lại `R__seed_07_phan_cong.sql` và một số tương tác giao diện AC-11, `backend/src/test/java/vn/edu/hust/chungcu/SchemaMigrationTest.java:236-238`

**Problem**:
1. `SchemaMigrationTest.chayLaiSeedKhongDoiSoDong` chạy lại các file `R__seed_01` đến `06` và `08`, bỏ sót `R__seed_07_phan_cong.sql` vừa sửa cho AC-12 (dù SQL của file seed này có `ON CONFLICT` nên bản thân câu lệnh an toàn).
2. `frontend/src/app/(app)/tai-khoan/tai-khoan-view.test.tsx:147-175` chưa tương tác chọn giá trị trên ô `Tòa` để kiểm nhánh `chonToa` ghi `maToaNha=...` hoặc `chuaCoHoSo=true` lên URL và đưa `page` về trang 1.
3. `frontend/src/app/(app)/tai-khoan/[ma]/chi-tiet-tai-khoan-view.test.tsx:57` chỉ bổ sung trường `toaNha` vào dữ liệu mẫu mà chưa có khẳng định nào kiểm dòng `Tòa cư trú` hiển thị trên thẻ Thông tin chung.

**Why it matters**: Nhánh đổi lựa chọn ở `chonToa` và dòng `Tòa cư trú` ở trang chi tiết là logic mới của AC-11 nhưng chưa được khóa bằng test tự động.

**Suggested fix**: Thêm `"R__seed_07_phan_cong.sql"` vào danh sách trong `SchemaMigrationTest.chayLaiSeedKhongDoiSoDong`, bổ sung test chọn tòa và chọn `Chưa có hồ sơ` từ trang `page=2` trong `tai-khoan-view.test.tsx`, và kiểm hiển thị dòng `Tòa cư trú` trong `chi-tiet-tai-khoan-view.test.tsx`.

## Nits

- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/TaiKhoanPhamViService.java:93`, phương thức riêng `tenToa` thực chất trả về danh sách `maToaNha`; nên đổi tên thành `maToa` cho khớp nghĩa.
- ⚪ `frontend/src/app/(app)/can-ho/them-ho-so-cu-tru-dialog.tsx:242-250`, nhánh `if (next)` của `onOpenChange` đặt lại mọi state tìm kiếm khi mở lại hộp thoại nhưng thiếu `setTuKhoaLucChon("")`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/TaiKhoanTraCuuService.java:63` và `backend/src/main/java/vn/edu/hust/chungcu/cutru/service/TimCuDanService.java:13-14`, hai Javadoc đã cũ so với hành vi mới ("Tối đa ba truy vấn" nay lên tới bốn truy vấn; "Tìm trên toàn hệ thống" nay đã giới hạn theo phạm vi tòa).
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/ToaCuDanQuery.java:53-73`, các danh sách trả về trong map đang là `ArrayList` có thể sửa được, khác với `TaiKhoanQuery.vaiTroCua` bọc bằng `List.copyOf`.
- ⚪ `docs/specs/0042-pham-vi-tai-khoan-bql-toa/verify.md:18`, ghi "bảy endpoint ngoài phạm vi" trong khi `TaiKhoanPhamViToaIntegrationTest` hiện mới gọi bốn endpoint.

## Strengths

- `ToaCuDanQuery` gom trọn luật ba trạng thái hồ sơ được tính và đường nối bảng vào một lớp duy nhất, dùng lại đồng bộ ở danh sách tài khoản, chi tiết, thao tác ghi và ô chọn cư dân nên tránh lệch luật giữa các đường gọi.
- Không sinh câu SQL `IN ()` rỗng cho BQL chưa được gán tòa; nạp `toaNha` theo lô một truy vấn cho cả trang và tái dùng danh sách tòa đã đọc sẵn trong `chiTiet` để không truy vấn lặp.
- Đã có kiểm thử hiệu năng thật trên 5000 cư dân (`TaiKhoanPhamViToaHieuNangIntegrationTest`) xác nhận kế hoạch thực thi dùng hashed SubPlan, tổng thời gian đếm và lấy trang dưới 100 ms.
- Tách `KiemPhamViCuDan` gọn gàng trong `cutru`, đặt đúng sau bước đọc cư dân và trước bước kiểm `Ngừng hoạt động`; giao diện `/tai-khoan` chặn gọi `GET /api/v1/buildings` khi chưa có `hoSo` hoặc là Admin và xử lý lỗi 404 lọc tòa theo `errorCode`.

## Test coverage

Dự án đã cấu hình đủ bộ kiểm thử (`junit5+testcontainers`, `assertj`, `vitest`, `@testing-library/react`). Phần lớn luồng chính được bao phủ tốt: unit test `TaiKhoanPhamViServiceTest`, `TaiKhoanTraCuuToaTest`, `KiemPhamViCuDanTest`, `tai-khoan.test.ts`; integration test `TaiKhoanPhamViToaIntegrationTest` (hai tòa, năm trạng thái hồ sơ, bộ lọc 400/404, ô chọn và thêm hồ sơ) và `TaiKhoanPhamViToaHieuNangIntegrationTest`. Tuy vậy còn các khoảng trống quan trọng đã nêu ở mục Major và Minor: test chạy đua AC-13 không tạo được tình huống rời phạm vi, thiếu ba trên bảy endpoint AC-2 cùng thứ tự 404 trước 403 và kiểm nhật ký/phiên, thiếu ca cư dân ngoài phạm vi `Ngừng hoạt động` ở AC-14, thiếu kiểm hiệu lực tức thì không cần đăng nhập lại ở AC-6, thiếu chạy lại `R__seed_07_phan_cong.sql`, và thiếu test tương tác ô chọn `Tòa` cũng như dòng `Tòa cư trú` trên giao diện.
