# Review, feat/taichinh (spec 0024 thongbaophi), 2026-12-02

**Reviewed by**: Claude Sonnet 5.5 (review subagent; tác giả code không được xác định)
**Scope**: 34 file tracked đã đổi cộng khoảng 50 file untracked (backend `thongbaophi/**`, `V27`, frontend `thong-bao-phi/**`), so với 7332749 (MODE=custom: eb68beb + working tree)
**Verdict**: Approve with nits

## Summary
Thay đổi hiện thực đúng spec 0024: kế hoạch tính phí thuần (`KeHoachTinhPhi`, `DongPhiDienNuoc`) dùng chung cho check và chạy thật, ghi theo lô dưới một advisory lock độc quyền, `KhoaTinhPhi` chặn xác minh/ngừng/thay làm lệch số đã lập phí, và lịch sử trạng thái xe. Phần tiền dùng `BigDecimal` đúng chỗ, làm tròn HALF_UP từng dòng, bậc tính trên tổng lượng của căn. Tôi không tìm thấy blocker hay major. Còn một số điểm minor (rủi ro nghiệp vụ đã được spec chấp nhận nhưng nên hiện ra cho kế toán, phủ test chưa đủ ở vài biên) và nit.

## Minor
### 🟡 Căn chuyển sang `'Trống'` sau kỳ K bị lặng lẽ bỏ khỏi bản chạy và mất bản nháp, `backend/.../thongbaophi/service/KeHoachTinhPhi.java:56`
**Problem**: Trạng thái `'Trống'` đọc tại thời điểm chạy, không theo kỳ K. Căn đã có số điện nước, xe, phí quản lý của kỳ K nhưng đã trả phòng trước khi kế toán chạy thì không có thông báo; nếu đã có bản nháp thì bị xóa (`GhiBanNhap` đếm vào `soXoa`). Spec chấp nhận (mục Consequences) nhưng `canBoQua` không báo gì về trường hợp này.
**Why it matters**: Thất thu im lặng cho kỳ đã qua, đúng kịch bản "kế toán chạy trễ" mà spec đang cố hỗ trợ (phí xe theo lịch sử).
**Suggested fix**: Ít nhất cho check/chạy trả thêm một số đếm hoặc danh sách căn `'Trống'` mà vẫn có dòng chỉ số hoặc xe tính phí trong kỳ để kế toán biết; hoặc ghi rõ trong follow-up của tính năng 29.

### 🟡 Backfill lịch sử xe của V27 có thể tính dư các kỳ cũ, `backend/src/main/resources/db/migration/V27__tinh_thong_bao_phi.sql:76`
**Problem**: Mỗi xe cũ chỉ có một dòng `{trang_thai_dang_ky, tu_ngay = ngày tao_luc}`. Xe gửi đơn tháng 3, duyệt tháng 5 sẽ được coi là `'Đang hoạt động'` từ tháng 3.
**Why it matters**: Kế toán chạy các kỳ trước ngày duyệt sẽ tính dư phí xe; xe đã hủy trước V27 không bao giờ bị tính. Spec đã nêu trong Consequences nên không phải lỗi hiện thực, nhưng chưa có cách chặn.
**Suggested fix**: Cân nhắc dùng `cap_nhat_luc` cho xe đang `'Đang hoạt động'` (gần ngày duyệt hơn), hoặc ghi rõ cho vận hành rằng chỉ nên tính phí từ kỳ sau ngày triển khai V27.

### 🟡 Test AC-13 chỉ đếm lời gọi `JdbcClient.sql`, `backend/src/test/.../thongbaophi/TinhPhiXeVaSoCauIntegrationTest.java:124`
**Problem**: `demCauSql` đếm invocation `sql` trên spy `JdbcClient`; truy vấn qua JPA/Hibernate (ví dụ `maKeToanCua`, `NhatKyService` nếu dùng JPA) không được tính, nên N+1 ở tầng đó không bị phát hiện. Mẫu 5 căn so với khoảng 1.800 căn đều không có đoạn nên nhánh `themDoan` rỗng ở bên lớn.
**Why it matters**: Test tạo cảm giác an toàn cao hơn thực tế.
**Suggested fix**: Đếm bằng `StatementInspector` hoặc datasource-proxy ở mức JDBC, và cho cả hai mẫu cùng có đoạn tiêu thụ.

### 🟡 Thiếu test biên thời gian, `backend/src/test/.../thongbaophi/TinhPhiIntegrationTest.java:281`
**Problem**: Không có test cho: ngày đầu tháng (`K = kyHienTai - 1`) và ngày cuối tháng theo `Asia/Ho_Chi_Minh` quanh nửa đêm UTC; `hanThanhToan` đúng `homNay + 90` và `homNay + 91`; xe đổi trạng thái lúc 23:30 giờ địa phương ngày cuối kỳ (đổi ngày sai múi giờ sẽ lệch kỳ). Logic này nằm ở `ThoiDiem`, `NhapLieuTinhPhi.han` và `PhuongTienGhi.ghiLichSu`.
**Why it matters**: Đây là các biên dễ sai nhất của tính kỳ và tiền.
**Suggested fix**: Thêm test với `Clock` cố định ở 23:59 +07 và 00:01 +07, và biên 90/91 ngày.

### 🟡 Danh sách nạp toàn bộ mã căn của phạm vi mỗi request, `backend/.../thongbaophi/service/TraCuuThongBaoPhiService.java:63`
**Problem**: `maCanHoThuocBoLoc(phamVi.maToaNha(), null, null)` đọc hết mã căn rồi truyền mảng vào `ANY(:ma)` cho cả count lẫn trang. Đúng theo spec AC-15 và chạy được với vài nghìn căn, nhưng chi phí tăng theo quy mô toàn khu cho mỗi lần đổi trang.
**Suggested fix**: Chấp nhận ở quy mô hiện tại; nếu mở rộng, đổi sang join `can_ho`/`tang` theo tập tòa.

### 🟡 Khóa chung được lấy trước kiểm quyền và kiểm đầu vào, `backend/.../chiso/service/NgungDongHoService.java:41`, `ThayDongHoService.java:62`, `XacMinhNgoaiLeService.java:55`
**Problem**: `giuKhoaChung()` chạy trước `nguoiGhi.cua(...)` và trước khi kiểm body. Mọi request 400/403 cũng phải đợi lần chạy tính phí (khóa độc quyền) kết thúc. Đúng chữ spec AC-18 ("đầu transaction") nên chỉ là minor.
**Suggested fix**: Nếu lần chạy tính phí kéo dài, cân nhắc lấy khóa sau bước kiểm quyền và kiểm input nhưng vẫn trước `KhoaDongHo.khoa`.

## Nits
- ⚪ `backend/src/test/.../thongbaophi/TinhPhiIntegrationTest.java:315`, tên method `AuthApi_forbidden` vi phạm quy ước camelCase của Java.
- ⚪ `backend/.../thongbaophi/service/DuLieuTinhPhi.java:57`, `canXe` loại căn `DA_PHAT_HANH` nhưng vẫn nạp xe cho các căn sẽ bị bỏ qua vì chờ xác minh; có thể lọc thêm theo lý do bỏ qua để bớt dữ liệu đọc.
- ⚪ `backend/.../thongbaophi/service/ThongBaoPhiLoi.java:55`, `dich` chỉ đổi lỗi khóa ngoại thành 409, lỗi `UNIQUE`/`CHECK` khác để `GlobalExceptionHandler` xử lý chung; chấp nhận được, nhưng nên ghi chú trong Javadoc vì AGENTS.md nêu `LoiCoSoDuLieu` cho mọi vi phạm ràng buộc.
- ⚪ `frontend/src/app/(app)/thong-bao-phi/tinh-phi-dialog.tsx:98`, mô tả hộp thoại chưa nói rõ chạy lại sẽ ghi đè và có thể xóa bản nháp hiện có của kỳ; nên thêm một câu cho kế toán.
- ⚪ `backend/.../thongbaophi/service/TinhPhiService.java:62`, `homNay` dùng để kiểm hạn thanh toán lấy trước khóa, `bayGio` lấy sau khóa; hai giá trị có thể lệch qua nửa đêm khi chờ khóa lâu (rất hiếm, hậu quả nhỏ).

## Strengths
- Tiền tính đúng: `BigDecimal` xuyên suốt, `setScale(0, HALF_UP)` từng dòng, bậc tính trên tổng lượng cả căn (không theo từng đồng hồ), `L = 0` có một dòng bậc 1, và `NUMERIC` cùng CHECK `trunc` ở DB chặn tiền lẻ. `DongPhiDienNuocTest` phủ các biên ngưỡng bậc và làm tròn 0,5.
- Một lớp `KeHoachTinhPhi` thuần dùng chung cho check và chạy thật nên hai đường không lệch; mỗi lớp mới dưới 200 dòng, ranh giới phân hệ qua service công khai đúng AGENTS.md.
- Chạy lại idempotent và chống đua: advisory lock độc quyền là câu SQL đầu, `bayGio` và dữ liệu nguồn đọc sau khóa, xóa tường minh bảng con khi giữ thông báo, UNIQUE `(ma_can_ho, ky_tinh_phi)` làm lưới cuối, hoàn tác sạch và 409 khi bản nháp có giao dịch; có test chạy song song và test xác minh chờ khóa.
- Khóa sau tính phí có thật: `doan_tinh_phi` PK `(dong_ho, ky, nguon)`, `KhoaTinhPhi` chặn duyệt làm đổi lượng đã tính và chặn ngừng/thay lùi vào kỳ đã lập, `SuaDongHoService` vốn đã chặn sửa chỉ số đầu khi có bản ghi.
- Phân quyền và phạm vi tòa đúng: mỗi handler đúng một `@ChoPhep(KE_TOAN)`, mọi đọc/xóa giới hạn theo tập căn phạm vi, chi tiết ngoài phạm vi trả 404; thứ tự 403 trước 400 trước 422 giữ nguyên nhờ nhận body thô.

## Test coverage
Backend: unit test cho `DongPhiDienNuoc` và `KeHoachTinhPhi`; integration test với PostgreSQL thật phủ tạo/cập nhật/xóa bản nháp, bỏ căn, thiếu giá, 403 khi thiếu dòng kế toán, rollback 409, check khớp chạy, chạy song song, khóa AC-19/AC-20, xe theo lịch sử và seed. Frontend: Vitest cho trang danh sách, chi tiết và `error-messages`. Khoảng trống: biên thời gian/múi giờ, biên 90 ngày của hạn thanh toán, và cách đếm câu SQL của AC-13 (xem Minor). `openapi.json` và `schema.d.ts` nhất quán với các endpoint `billing-notices` mới.
