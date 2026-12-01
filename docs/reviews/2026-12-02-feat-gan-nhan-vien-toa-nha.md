# Review, feat/gan-nhan-vien-toa-nha, 2026-12-02

**Reviewed by**: Claude Sonnet 5.5 (author on Claude)
**Scope**: 69 files (commit 54e8184 + sửa chưa commit + file mới chưa theo dõi), branch vs main, chỉ tính năng spec 0022
**Verdict**: Changes requested

## Summary
Tính năng thêm bảng `phan_cong_toa_nha`, đổi cách tính phạm vi tòa trong `PhamViTinhToan`, thêm 3 endpoint (xem/gán tòa của tài khoản, danh sách nhân viên của tòa) và 2 thẻ giao diện. Code chính đúng spec và an toàn: phạm vi tính ở một chỗ, đường ghi đều khóa dòng tài khoản trước khi đọc vai trò, không thấy lỗ phân quyền hay leo thang quyền. Vấn đề chính nằm ở test: spec yêu cầu test chạy đồng thời và test migration/seed nhưng chưa có, nên các bất biến quan trọng (không có dòng phân công mồ côi) chưa được chứng minh.

## Major
### 🟠 Chưa có test chạy đồng thời cho AC-9, AC-10, AC-11, `PhanCongToaNhaIntegrationTest.java` (cả file), `TaoToaNhaPhanCongIntegrationTest.java`
**Problem**: Spec 0022 mục "Critical test scenarios" yêu cầu hai ca chạy đồng thời: (1) gỡ vai trò theo tòa cuối cùng cùng lúc với `PUT` tòa; (2) BQL tạo tòa cùng lúc với Admin gỡ vai trò `BAN_QUAN_LY` của chính người đó. Không có test nào dùng nhiều luồng (tìm `Thread`, `Executor`, `CompletableFuture` trong các test mới: không có).
**Why it matters**: Cả thiết kế khóa (`TaiKhoanDichService.khoa`, `taiKhoanQuery.khoa` trong `ganNguoiTaoToa`) sinh ra để giữ bất biến "chỉ tài khoản có vai trò theo tòa mới có dòng phân công". Đọc code thì khóa đúng (cùng một khóa `FOR NO KEY UPDATE`, vai trò đọc sau khi khóa), nhưng nếu ai đó sau này sửa thứ tự (đọc vai trò trước khi khóa) thì không test nào đỏ. Đây là logic nhạy cảm về phân quyền và đồng thời.
**Suggested fix**: Thêm hai test hai luồng (có thể dùng `CountDownLatch`/`ExecutorService` trên MockMvc) đúng như spec, kiểm tra sau cả hai luồng không còn dòng phân công của tài khoản không có vai trò theo tòa và không có lỗi 500.

### 🟠 Migration V25 (gán sẵn) và seed 07 chưa được test, `backend/src/test/java/vn/edu/hust/chungcu/SchemaMigrationTest.java:231-243`
**Problem**: (a) `chayLaiSeedKhongDoiSoDong` chỉ chạy lại `R__seed_01` đến `R__seed_06`, thiếu `R__seed_07_phan_cong.sql`, nên AC-14 (chạy lại không nhân đôi) chưa được chứng minh, trong khi file này có nhiều `NOT EXISTS`/`ON CONFLICT` phức tạp (hồ sơ cư trú, phương tiện, đồng hồ). (b) Không có test nào cho bước gán sẵn trong `V25__phan_cong_toa_nha.sql` (AC-13): "DB có nhân viên và tòa từ trước thì được gán đủ". Spec có ghi hai ca này ở "Migration và seed".
**Why it matters**: Bước gán sẵn quyết định ai mất quyền khi nâng cấp DB đang chạy. Nếu sai, nhân viên sẽ thấy trang trống ngay sau khi triển khai. Đọc SQL thì đúng (UNION ba bảng vai trò, CROSS JOIN `toa_nha`), nhưng chưa có bằng chứng chạy.
**Suggested fix**: Thêm `R__seed_07_phan_cong.sql` vào danh sách chạy lại (và đảm bảo `soDongMoiBang` đếm cả `phan_cong_toa_nha`). Thêm test migrate tới V24, chèn nhân viên và tòa, migrate lên V25, kiểm tra mỗi nhân viên có dòng cho mỗi tòa và DB trống thì không có dòng nào.

## Minor
### 🟡 Hai tập vai trò là `public static` và sửa được, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/PhamViTinhToan.java:25-28`
**Problem**: `TOAN_KHU` và `THEO_TOA` là `EnumSet` (có thể sửa) nhưng khai báo `public static final`, và được dùng ở `PhanCongToaNhaService`, `TaiKhoanToaNhaService`.
**Why it matters**: Quyết định phân quyền dựa vào hai tập này; một chỗ nào gọi `add`/`remove` nhầm sẽ đổi phạm vi của mọi người dùng cho tới khi khởi động lại.
**Suggested fix**: Bọc bằng `Collections.unmodifiableSet(EnumSet.of(...))`.

### 🟡 Ca bỏ qua gán người tạo tòa và ca ghi bị chặn chưa có test, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/PhanCongToaNhaService.java:56-61`
**Problem**: Nhánh `return` khi người tạo không còn vai trò theo tòa (AC-10, token chưa hết hạn sau khi bị gỡ vai trò) không có test. Ca `GO_VAI_TRO` khi còn một vai trò theo tòa khác ("gỡ `BAO_VE` thì giữ phân công") cũng chỉ thấy test gỡ cuối cùng (`PhanCongToaNhaIntegrationTest.java:313`). Test "ngoài phạm vi" của `chiso`/`cutru`/`phuongtien` (`NgoaiPhamViToaNhaIntegrationTest.java:62-97`) chỉ gọi `GET`, trong khi AC-3 nói rõ "không sửa, không ghi được".
**Why it matters**: Đây là các nhánh có điều kiện liên quan quyền; một nhánh sai vẫn xanh.
**Suggested fix**: Thêm test cho ba ca trên, và ít nhất một ca ghi (ví dụ `POST` chỉ số hoặc `PUT` căn hộ của tòa B bằng BQL/Kỹ thuật tòa A trả 404).

### 🟡 Lỗi khóa ngoại báo cả những tòa vẫn tồn tại, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/TaiKhoanToaNhaService.java:109-111`
**Problem**: Khi `INSERT` gặp lỗi khóa ngoại, code gọi `khongTimThayToa(them)` với toàn bộ danh sách `them`, kể cả tòa còn tồn tại. Câu lỗi "Không tìm thấy tòa nhà: A, B" sẽ nói sai nếu chỉ có B biến mất.
**Why it matters**: Ca hiếm (tòa bị xóa giữa lúc kiểm và lúc ghi, mà hệ thống hiện không có chức năng xóa tòa), thông báo chỉ gây hiểu nhầm nhẹ.
**Suggested fix**: Sau lỗi, đọc lại `tatCa()` và chỉ báo các mã còn thiếu, hoặc ghi chú rõ đây là câu chung.

### 🟡 Thẻ "Tòa phụ trách" mất vùng báo lỗi khi tải lại làm `apDung` thành `false`, `frontend/src/app/(app)/tai-khoan/[ma]/the-toa-phu-trach.tsx:112-141`
**Problem**: Với lỗi 409 `AUTH_ROLE_NOT_BUILDING_SCOPED`, code đặt `loiLuu` rồi tải lại thẻ. Dữ liệu mới có `apDung: false` nên nhánh hiện form (có `FormAlert`) bị thay bằng câu "không cần gán tòa". Câu lỗi 409 và `role="alert"` biến mất ngay, người dùng chỉ thấy câu giải thích tĩnh, trong khi spec AC-15 yêu cầu hiện câu của server trong vùng lỗi của thẻ.
**Why it matters**: Người dùng dùng đọc màn hình có thể không được thông báo gì. Đây chính là ca mà lỗi 409 xảy ra.
**Suggested fix**: Đặt `FormAlert` ngoài các nhánh điều kiện (luôn trong thẻ), hoặc giữ `loiLuu` hiện cho tới khi người dùng thao tác lại.

### 🟡 Thay đổi không thuộc tính năng lẫn vào diff, `frontend/AGENTS.md:11`, `docs/specs/0010-quen-mat-khau-email/verify.md`
**Problem**: Dòng "Design system: build all UI to `design.md`" ở `frontend/AGENTS.md` và việc đánh dấu/sửa khoảng trắng trong verify của spec 0010 không liên quan tới gán tòa.
**Why it matters**: Khó theo dõi lịch sử; quy ước commit của dự án là mỗi feat gom đúng phần của nó.
**Suggested fix**: Tách các thay đổi này ra commit riêng hoặc bỏ khỏi branch này.

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/PhanCongToaNhaRepository.java:56-75`, `them`/`xoa` chạy từng câu `INSERT`/`DELETE` trong vòng lặp (tối đa 100); dùng batch hoặc `= ANY(:ds)` sẽ gọn hơn.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/PhanCongToaNhaRepository.java:113`, dùng `java.util.ArrayList` viết đầy đủ tên thay vì import.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/auth/service/VaiTroTaiKhoanService.java:61`, dòng gán `this.phanCong` đặt trước các dòng gán khác; và file đã 210 dòng, vượt mốc khoảng 200 của AGENTS.md (spec đã nêu trước, chấp nhận được).
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/canho/service/ThemToaNhaService.java:11`, `canho` giờ phụ thuộc `auth.service` trong khi `auth` đã phụ thuộc `canho` (vòng ở mức package, không vòng ở mức bean). Spec ghi nhận, chỉ nhắc để theo dõi.

## Strengths
- Phạm vi tòa chỉ tính ở `PhamViTinhToan`, ba đường ghi (PUT, tạo tòa, gỡ vai trò) đều khóa dòng tài khoản (`FOR NO KEY UPDATE`) trước khi đọc vai trò, và dùng `ON CONFLICT DO NOTHING`, đúng bất biến của spec. Không tìm thấy đường nào cho BQL/Kỹ thuật/Bảo vệ tự mở rộng phạm vi hay xem tòa khác.
- Trường hợp nhân viên chưa được gán tòa nào (danh sách phạm vi rỗng, trước đây chưa bao giờ xảy ra) đã được các lớp lọc (`maCanHoThuocBoLoc`, `theoKy`, `khuVucThuocToa`) xử lý bằng nhánh rỗng, không sinh `IN ()` lỗi.
- Thứ tự kiểm của `PUT` (hình dạng body, khóa, vai trò, tòa không tồn tại), chuẩn hóa mã và thông báo lỗi bám sát AC-5 đến AC-7; khóa ngoại chuyển đúng qua `LoiCoSoDuLieu`.
- Migration V25 đúng quy ước (khóa chính ghép, index cho khóa ngoại `ma_toa_nha`, kiểu cột khớp V2); test tích hợp bao phủ tốt hiệu lực ngay ở request kế tiếp, nhật ký, 403/404, `ganLuc` giữ nguyên.
- Giao diện đủ tải/lỗi/rỗng, có nhãn cho checkbox, `caption` cho bảng, test bàn phím.

## Test coverage
Có: unit `PhamViTinhToanTest` (7 ca), integration `PhanCongToaNhaIntegrationTest` (gán/gỡ, chuẩn hóa, thứ tự kiểm, 409, 101 phần tử, nhật ký, gỡ vai trò cuối, danh sách nhân viên, hồ sơ), `TaoToaNhaPhanCongIntegrationTest`, `NgoaiPhamViToaNhaIntegrationTest` (4 phân hệ, chỉ đọc), test Vitest cho hai thẻ và hai trang. Thiếu: test chạy đồng thời (AC-9/10/11), test backfill V25 (AC-13), seed 07 chạy lại (AC-14), nhánh bỏ qua gán khi người tạo mất vai trò, ca ghi ngoài phạm vi.
