# Review, feat/taichinh (tập trung spec 0027: thu tiền mặt, đối soát và gạch nợ), 2026-12-02

**Reviewed by**: Sonnet 5.5 (review độc lập, không sửa code)
**Scope**: khoảng 95 file (phân hệ `thanhtoan`, V29, `CongNo*` của `thongbaophi`, `CanVaCuDan`, seed R__09, `doi-soat/**`, `lib/doi-soat.ts`, các file sửa liên quan), branch vs main (MERGE_BASE 96e36ea)
**Verdict**: Changes requested

## Summary

Tính năng làm đúng thiết kế của spec 0027 ở những điểm khó nhất. Luồng xác nhận và hủy khóa thông báo trước, đọc lại giao dịch dưới khóa, UPDATE có điều kiện trạng thái, rồi tính lại số đã thu từ tổng giao dịch `Thành công`. Phiếu thu có advisory lock theo `khoaYeuCau`. Ranh giới phân hệ qua `CongNoThongBaoPhiService` được giữ. Tôi không thấy blocker về tiền hay đồng thời ở backend. Vấn đề chính nằm ở frontend: khóa yêu cầu dự phòng là hằng số, nên ở ngữ cảnh không an toàn mọi phiếu dùng chung một khóa. Ngoài ra còn rủi ro deadlock khi hai lượt chạy đối soát chồng nhau, nhật ký lập phiếu thiếu mã giao dịch, và thiếu test cho các nhánh nhạy cảm (403 khi không có dòng `ke_toan`, đua giữa hủy và xác nhận, nội dung nhật ký).

## Major

### 🟠 `khoaYeuCau` dự phòng là hằng số, `frontend/src/app/(app)/doi-soat/lap-phieu/lap-phieu-view.tsx:42-47`
**Problem**: `taoUuid()` trả `"00000000-0000-4000-8000-000000000000"` khi `crypto.randomUUID` không có. Hàm này không có trên trang HTTP không phải `localhost`, ví dụ bản demo qua `docker-compose.prod.yml` trên LAN hoặc IP máy.
**Why it matters**: Mọi phiếu của mọi kế toán dùng chung một khóa. Phiếu thứ hai khác nội dung nhận 409 `THANHTOAN_KHOA_TRUNG` vĩnh viễn. Phiếu thứ hai có cùng căn, người nộp, kỳ và số tiền (ví dụ thu lại cùng nội dung sau khi phiếu trước bị hủy) thì nhận 200 kèm phiếu cũ. Giao diện báo "đã lập phiếu" trong khi không có tiền nào được ghi. Đây là lỗi âm thầm trên đường tiền.
**Suggested fix**: Bỏ giá trị hằng. Dự phòng bằng `crypto.getRandomValues` dựng UUID v4 (có ở mọi ngữ cảnh), hoặc báo lỗi rõ và chặn nút lưu khi không sinh được khóa. Thêm test vitest với `crypto.randomUUID` bị xóa.

### 🟠 Thiếu test cho nhánh bảo mật và đồng thời của hủy, `backend/src/test/java/vn/edu/hust/chungcu/thanhtoan/`
**Problem**: Không có test nào cho: (a) người gọi có vai trò `KE_TOAN` nhưng không có dòng `ke_toan` thì 403 qua `ThanhToanLoi.khongCoQuyen()` (AC-1, áp cho mọi thao tác ghi); (b) hủy và xác nhận cùng một giao dịch chạy song song (AC-12 dựa vào UPDATE có điều kiện và khóa, `HuyGiaoDichService.java:79-92`); (c) hai lần hủy song song; (d) nội dung nhật ký (chỉ đếm số dòng, `ThuTienDoiSoatIntegrationTest.java:60-61`), trong khi AC-17 quy định các trường `sauGachNo`, số đã thu trước và sau, `ketQuaDaXem` lẫn kết quả thật.
**Why it matters**: Đây là các nhánh rẽ nhạy cảm về phân quyền, tiền và kiểm toán. Hồi quy ở đó sẽ không ai thấy.
**Suggested fix**: Thêm ba test. Một test cho 403 với kế toán không có hồ sơ `ke_toan`. Một test song song hủy cộng xác nhận, và hủy cộng hủy, kỳ vọng đúng một thành công và `tien(tbp)` nhất quán. Một test đọc `nhat_ky_he_thong.chi_tiet` của bốn loại thao tác.

## Minor

### 🟡 Hai lượt chạy đối soát chồng nhau có thể deadlock, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/repository/GiaoDichGhi.java:140-147`
**Problem**: `ghiPhanLoai` là `UPDATE ... FROM unnest(...) JOIN` không đảm bảo thứ tự khóa dòng. Hai lần chạy có tập giao dịch giao nhau có thể khóa dòng theo thứ tự khác nhau. Spec chỉ cấm khóa dòng thông báo, không cấm khóa giao dịch theo thứ tự.
**Why it matters**: PostgreSQL hủy một transaction với SQLSTATE 40P01, người dùng thấy lỗi 500. Xác suất thấp nhưng thật khi hai kế toán chạy cùng lúc.
**Suggested fix**: Khóa trước bằng `SELECT ... WHERE ma_giao_dich = ANY(...) AND trang_thai_giao_dich = 'Đang xác minh' ORDER BY ma_giao_dich FOR NO KEY UPDATE SKIP LOCKED` hoặc không SKIP, rồi mới UPDATE. Hoặc sắp mảng đầu vào theo `ma_giao_dich` (hiện `tatCa` đã `ORDER BY` nhưng kế hoạch join không bảo đảm).

### 🟡 Nhật ký lập phiếu thiếu `maGiaoDich` của từng dòng, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/LapPhieuService.java:122-126`
**Problem**: `DongNhatKy` được tạo với `maGiaoDich = null` vì `GiaoDichGhi.chen` không trả mã vừa sinh.
**Why it matters**: Dấu vết kiểm toán của phiếu không nối được tới giao dịch cụ thể, trong khi xác nhận và hủy ghi theo `GiaoDichThanhToan:GD...`. AC-17 nói "chi tiết gồm các dòng".
**Suggested fix**: Cho `chen` trả `RETURNING ma_giao_dich, ma_thong_bao_phi` và đưa vào chi tiết nhật ký.

### 🟡 "Chạy đối soát lại" trong hộp thoại xác nhận có thể quét cả bảng, `frontend/src/app/(app)/doi-soat/xac-nhan-dialog.tsx:84-88`
**Problem**: Nút gọi `chayDoiSoat({ soPhieu: giaoDich.soPhieu ?? undefined })`. Với giao dịch không phải tiền mặt (`soPhieu = null`) thì body rỗng, nên chạy lại cho mọi giao dịch chờ của hệ thống. AC-21 chỉ yêu cầu đúng số phiếu.
**Why it matters**: Phân loại lại và ghi nhật ký diện rộng ngoài ý người dùng. Hiện chỉ giao dịch có `thongBao` và tiền mặt mới tới được 409 này nên rủi ro thấp, nhưng sẽ lộ khi UC05 thêm giao dịch cổng.
**Suggested fix**: Ẩn nút khi `soPhieu` null, hoặc truyền thêm `kyTinhPhi` và `maToaNha` của giao dịch.

### 🟡 `ThanhToanLoi.dich` chỉ đổi UNIQUE, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/ThanhToanLoi.java:90-93`
**Problem**: Chỉ `TRUNG_KHOA` thành 409. Quy ước AGENTS.md là đi qua helper chung `LoiCoSoDuLieu` cho UNIQUE và khóa ngoại, và không rõ vi phạm CHECK hay FK còn lại sẽ ra gì (trả `ex` thô, vào handler chung).
**Why it matters**: Nhỏ. Lớp chặn cuối này hầu như không chạy vì advisory lock đã chặn trước.
**Suggested fix**: Dùng cách `LoiCoSoDuLieu` đổi tên ràng buộc `uq_gdt_yeu_cau_thong_bao` và `uq_gdt_phieu_thong_bao`, không chỉ SQLSTATE, cho rõ ý.

### 🟡 `ChuanBiLapPhieuService` gọi `maCuDanDangCuTru` hai lần, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/ChuanBiLapPhieuService.java:110-113`
**Problem**: Cùng một truy vấn chạy hai lần trong một request.
**Suggested fix**: Lưu kết quả vào biến cục bộ.

### 🟡 Component quá lớn so với quy ước, `frontend/src/app/(app)/doi-soat/doi-soat-view.tsx` (569 dòng), `lap-phieu/lap-phieu-view.tsx` (539 dòng), `backend/.../thanhtoan/service/NhapLieuThanhToan.java` (238 dòng)
**Problem**: Vượt xa ngưỡng khoảng 200 dòng của AGENTS.md. `lap-phieu-view` gộp tải dữ liệu, bảng kỳ, ánh xạ lỗi và form.
**Suggested fix**: Tách bảng kỳ và hộp lỗi ra component riêng, tách `NhapLieuThanhToan` theo thao tác (phiếu, xác nhận, hủy, bộ lọc).

### 🟡 Hằng `PHUONG_THUC_THANH_TOAN` thiếu giá trị, `frontend/src/lib/doi-soat.ts:30`
**Problem**: Danh sách bộ lọc không có `"Trực tuyến (Cổng thanh toán)"`, trong khi backend và CHECK V5 chấp nhận.
**Suggested fix**: Thêm giá trị này hoặc ghi chú vì sao chưa hiện ở lát này.

## Nits

- ⚪ `backend/.../thanhtoan/service/KetQuaGiaoDich.java:358`, dùng tên đầy đủ `java.util.List` thay vì import.
- ⚪ `backend/.../thanhtoan/service/ThanhToanLoi.java:10-11`, import `DataIntegrityViolationException` nằm sau import `vn.edu...`, lệch thứ tự import.
- ⚪ `backend/.../thanhtoan/service/ChayDoiSoatService.java:452`, đối tượng nhật ký `new DoiTuongTacDong("DoiSoat", null)` nên thành hàm tĩnh trong `DoiTuongTacDong` như `phieuThu` và `giaoDichThanhToan`.
- ⚪ `frontend/src/app/(app)/doi-soat/lap-phieu/lap-phieu-view.tsx:119-136`, cập nhật state trong lúc render (so sánh `daKhoiTaoCho`) chạy được nhưng khó đọc; cân nhắc `useEffect` hoặc `key` theo `maCanHoTai`.

## Strengths

- Đúng thứ tự khóa của spec ở cả ba luồng ghi: thông báo (theo mã tăng dần, `FOR NO KEY UPDATE`) rồi giao dịch (`docVaKhoa`), không bao giờ lấy advisory lock `KHOA_TINH_PHI`. `PhatHanhGhi` cũng khóa theo thứ tự để không deadlock với `thanhtoan`.
- Số đã thu luôn tính lại từ `SUM` giao dịch `Thành công` (`GachNo.tinhLai`) và `CongNoGhi.ghiDaThu` chỉ UPDATE ba cột kèm điều kiện `0 <= da <= tong`, nên không đè cột phát hành và không cộng dồn sai. Tiền là `BigDecimal` nguyên đồng, có CHECK `trunc` ở DB và `TienNguyen` với `RoundingMode.UNNECESSARY`.
- Lập phiếu idempotent đúng cách: advisory lock theo `khoaYeuCau` trước mọi kiểm tra, tra phiếu cũ gồm cả dòng đã hủy, so tập `(maThongBaoPhi, soTien)`, UNIQUE chỉ là lớp chặn cuối. Số có thể thu tính dưới khóa và trừ cả giao dịch chờ.
- Phân loại một hàm dùng chung (`PhanLoaiGiaoDich`) cho chạy đối soát và xác nhận, kèm test đơn vị. Xác nhận phân loại lại dưới khóa và chỉ trả 409 khi thiếu ghi chú, đúng quyết định "kết quả đã xem".
- Ranh giới phân hệ sạch: `thongbaophi` không còn SQL đọc `giao_dich_thanh_toan`, `thanhtoan` không ghi `thong_bao_phi`; `khoaDeThu` và `ghiDaThu` yêu cầu `Propagation.MANDATORY`.
- Migration V29 có kiểm dữ liệu cũ (`RAISE EXCEPTION`), đổi tham chiếu cũ sang `PT9xxxxxxx`, CHECK và chỉ mục đúng mô hình; seed khớp ánh xạ nên chạy lại không chèn trùng.
- Test tích hợp trên PostgreSQL thật, gồm ba test đồng thời bằng hai request thật cho xác nhận lặp, cộng dồn hai giao dịch và cùng khóa yêu cầu.

## Test coverage

Backend: `ThuTienDoiSoatIntegrationTest` (11 test) phủ đường chính, nộp thừa tính cả số đang chờ, gửi lại và 409 khóa trùng, kiểm đầu vào và nghiệp vụ theo thứ tự lỗi, phân loại lại dưới khóa, hủy kể cả sau gạch nợ và hủy chuyển khoản, tra cứu, chuẩn hóa mã và phân quyền theo vai trò. `DongThoiThanhToanIntegrationTest` (3 test) phủ AC-5 và AC-11. `PhanLoaiGiaoDichTest`, `CuDanTheoCanIntegrationTest`, `SchemaMigrationTest` (thêm `seq_phieu_thu`) và `TraCuuThongBaoPhiIntegrationTest` (soPhieu, cư dân không thấy giao dịch hủy) bổ sung. Chưa có: 403 khi thiếu dòng `ke_toan`, đua hủy với xác nhận hoặc hủy hai lần, nội dung nhật ký, đường nâng cấp V29 từ DB đã có dữ liệu cũ (không có test migrate dữ liệu thật ngoài seed), lập phiếu chặn 12 dòng ở backend và 13 dòng.
Frontend: có Vitest cho `doi-soat-view`, `lap-phieu-view`, `phieu-thu-view`, `menu`, `error-messages`; chưa thấy test cho `crypto.randomUUID` vắng (xem Major đầu tiên); tôi chưa kiểm sâu test của `XacNhanDialog` nhánh 409 `THANHTOAN_KET_QUA_DA_DOI`.
