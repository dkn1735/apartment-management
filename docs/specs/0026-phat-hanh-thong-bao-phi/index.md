# 0026. Phát hành thông báo phí hàng loạt: lô theo kỳ và tòa, khóa chung với tính phí, email qua bảng hàng đợi `thu_bao_phi`, gửi lại theo lô hoặc từng thông báo

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Spec này cho kế toán phát hành cùng lúc mọi bản nháp của một kỳ (lọc thêm theo tòa nếu muốn). Thông báo chuyển sang "Đã phát hành", cư dân thấy ngay trên `/phi-cua-toi` và nhận một email tóm tắt kèm link. Email không gửi thẳng mà ghi vào một bảng hàng đợi (outbox, bảng chờ gửi nằm trong database) trong cùng transaction với việc phát hành. Một tác vụ nền đọc bảng đó và gửi dần, nên backend khởi động lại cũng không mất thư, và lô vài nghìn căn không làm tràn hàng đợi email. Căn không ai nhận được thư bị đánh "Gửi thông báo thất bại", và kế toán gửi lại được theo lô hoặc từng thông báo. Thông báo đã phát hành thì không sửa, không thu hồi ở lát này.

## Requirements

**User stories**:
- Là kế toán, tôi muốn phát hành mọi bản nháp của một kỳ (hoặc của một tòa) bằng một lần bấm, để cư dân nhận thông báo phí cùng lúc.
- Là kế toán, tôi muốn biết trước khi bấm sẽ phát hành bao nhiêu thông báo, tổng tiền bao nhiêu, căn nào không có người nhận và hạn nào đã qua, để không phát hành nhầm.
- Là kế toán, tôi muốn bấm lại hay hai người cùng bấm mà không phát hành hay gửi thư lần hai.
- Là kế toán, tôi muốn theo dõi tiến độ gửi email và gửi lại những thông báo chưa ai nhận được.
- Là cư dân, tôi muốn nhận email khi căn mình có thông báo phí mới, kèm số tiền, hạn và link xem chi tiết.

**Thuật ngữ** (dùng lại *Kỳ K*, *Phạm vi tòa*, `homNay`, `bayGio`, `KHOA_TINH_PHI` của 0024; *Đã phát hành rộng* của 0025):
- *Kỳ K* trong body và query luôn là chuỗi `YYYY-MM` như 0024, không phải dạng `11/2026` của mẫu Excel.
- *Tập căn lô* của `(K, maToaNha)`: `CanHoCuTruService.maCanHoThuocBoLoc(phamVi.maToaNha, maToaNha, null)` (đã có). `maToaNha` vắng là mọi tòa trong phạm vi; tòa không tồn tại hay ngoài phạm vi cho tập rỗng (không 404, không 400), như 0025 AC-2.
- *Bản nháp của lô*: thông báo có `ky_tinh_phi = K`, `ma_can_ho = ANY(tập căn lô)`, `trang_thai_phat_hanh = 'Bản nháp'`.
- *Người nhận của căn vào ngày d*: cư dân có hồ sơ cư trú `'Hợp lệ'` còn hiệu lực vào ngày d (mọi `vai_tro_cu_tru`: chủ căn hộ, khách thuê, thành viên gia đình), đúng luật của `CuTruService.maCuDanDangCuTru`, và tài khoản có `trang_thai_tai_khoan = 'Hoạt động'`. Mỗi cư dân tính một lần cho mỗi căn.
- *Thư*: một dòng `thu_bao_phi`, tức một email cho một cư dân về một thông báo trong một lần gửi (`lan_gui`).
- *Thư đang chờ*: thư `'Chờ gửi'`. *Thông báo đang gửi*: có ít nhất một thư đang chờ.
- *Đã được báo*: thông báo có ít nhất một thư `'Đã gửi'` ở bất kỳ lần gửi nào.
- *Tiền* in trong email và giao diện: dạng `1.200.000 đ`; ngày in dạng `dd/MM/yyyy`; kỳ in dạng `MM/yyyy`.

**Acceptance criteria**:

*Phát hành (API-UC04-06)*

- **AC-1**: `POST /api/v1/billing-notices/publish`, `@ChoPhep(KE_TOAN)`, body `{ kyTinhPhi, maToaNha?, hanThanhToan? }`. Thứ tự kiểm cố định: 403 `FORBIDDEN` khi người gọi không có dòng `ke_toan` (`CuTruDinhDanhService.maKeToanCua` rỗng), rồi 400 `VALIDATION_FAILED` gộp một lần, rồi (sau khi giữ khóa) 422 của AC-3.
  - `kyTinhPhi`: câu lỗi và mẫu như 0024 AC-1 (`"Vui lòng chọn kỳ tính phí"`, `"Kỳ tính phí không hợp lệ"`). Không có luật kỳ đã kết thúc: kỳ không có bản nháp chỉ cho lô rỗng.
  - `maToaNha`: đổi NFC, cắt; rỗng tính như vắng; không kiểm định dạng.
  - `hanThanhToan`: vắng là không đổi hạn. Có thì kiểm như 0024 AC-1: không phải ngày ISO `"Hạn thanh toán không hợp lệ"`; `<= homNay` `"Hạn thanh toán phải sau hôm nay"`; sau `homNay + 90 ngày` `"Hạn thanh toán không quá 90 ngày kể từ hôm nay"`. Kiểm 400 đọc `homNay` riêng, trước khi giữ khóa (như 0024); kiểm 422 của AC-3 đọc lại `homNay` sau khóa. Hai lần đọc lệch nhau quanh nửa đêm là chấp nhận được.
  - Thành công trả 200 `ApiResponse.ok`, `message` `"Phát hành thông báo phí hàng loạt thành công"`, `data` là `KetQuaPhatHanhResponse { kyTinhPhi, maToaNha?, hanThanhToan?, phatHanhLuc?, soPhatHanh, soKhongNguoiNhan, soThuChoGui, tongTienPhaiThu }`. `hanThanhToan` là hạn ghi đè (null khi không gửi); `phatHanhLuc` là `bayGio` (null khi `soPhatHanh = 0`); `tongTienPhaiThu` là tổng của các thông báo vừa phát hành.
- **AC-2**: Lô gồm đúng các bản nháp của lô. Bản nháp có `ghi_chu` (thiếu chỉ số, 0024 AC-7) được phát hành như mọi bản nháp. Không xét lại trạng thái sử dụng của căn hay chỉ số: căn đã thành `'Trống'` sau khi tính vẫn được phát hành (nợ của kỳ đó vẫn còn). Thông báo khác `'Bản nháp'` không bao giờ bị đọc để ghi hay bị ghi.
- **AC-3**: Hạn thanh toán. Có `hanThanhToan` thì mọi thông báo của lô được ghi hạn đó. Không có mà lô có bản nháp với `han_thanh_toan <= homNay`: 422 `THONGBAOPHI_HAN_DA_QUA`, câu `"Có {n} thông báo đã quá hạn thanh toán (sớm nhất {dd/MM/yyyy}). Vui lòng chọn hạn thanh toán mới cho cả lô."`, không ghi gì. Hạn còn lại sau hôm nay thì giữ nguyên hạn của từng bản nháp.
- **AC-4**: Cả lần phát hành là một transaction READ COMMITTED. Câu SQL đầu tiên là `pg_advisory_xact_lock(KHOA_TINH_PHI)` (khóa độc quyền dùng chung với tính phí của 0024 AC-11), nên phát hành và tính phí chạy nối tiếp. Mọi đọc và việc đọc `homNay`, `bayGio` xảy ra sau khi giữ khóa. Chuyển trạng thái bằng một lệnh `UPDATE thong_bao_phi SET trang_thai_phat_hanh = 'Đã phát hành', ngay_phat_hanh = :homNay, phat_hanh_luc = :bayGio, ma_ke_toan_phat_hanh = :maKeToan, han_thanh_toan = COALESCE(:han, han_thanh_toan) WHERE ky_tinh_phi = :ky AND ma_can_ho = ANY(:maCanHo) AND trang_thai_phat_hanh = 'Bản nháp' RETURNING ma_thong_bao_phi, ma_can_ho, tong_tien_phai_thu`. `ma_ke_toan` (người tính) và mọi cột tiền giữ nguyên.
- **AC-5**: Trong cùng transaction, với mỗi thông báo vừa phát hành: lấy người nhận của căn vào `homNay` (AC-6). Có người nhận thì chèn mỗi người một thư `{ lan_gui = 1, trang_thai = 'Chờ gửi', tao_luc = bayGio }` (một lệnh chèn nhiều dòng), đếm vào `soThuChoGui`. Không có người nhận nào thì đổi thông báo đó sang `'Gửi thông báo thất bại'` ngay (đếm `soKhongNguoiNhan`). Sau commit, phát một sự kiện để bắt đầu gửi (AC-10).
- **AC-6**: Người nhận lấy theo lô: hàm công khai mới `cutru.service.CuTruService.maCuDanDangCuTruTheoCan(Collection<String> maCanHo, LocalDate ngay)` trả `Map<String, List<String>>` (mã căn tới mã cư dân) bằng một câu SQL, cùng điều kiện hiệu lực với `maCuDanDangCuTru`, tập rỗng thì không truy vấn. Trạng thái tài khoản lấy một lần qua `CuTruDinhDanhService.chiTietCuDanTheoMa` (trường `trangThaiTaiKhoan`). `thongbaophi` không đọc bảng của `cutru` hay `auth`. Một cư dân ở hai căn cùng phát hành nhận hai thư (mỗi thông báo một thư).
- **AC-7**: Idempotent. Lô không có bản nháp nào (kể cả lần bấm thứ hai) trả 200 với mọi số đếm 0, `phatHanhLuc = null`, không ghi gì, không phát sự kiện, không ghi nhật ký. Hai lần gọi song song chạy nối tiếp nhờ khóa; lần sau phát hành 0. Không thông báo nào có hai thư `lan_gui = 1` cho cùng cư dân (UNIQUE).
- **AC-8**: Lần phát hành có `soPhatHanh > 0` ghi đúng một dòng nhật ký `LoaiThaoTac.THONGBAOPHI_PHAT_HANH` (`"Phát hành thông báo phí kỳ"`), đối tượng `DoiTuongTacDong.kyTinhPhi(K)`, chi tiết `ChiTietPhatHanh { kyTinhPhi, maToaNha, hanThanhToan, soPhatHanh, soKhongNguoiNhan, soThuChoGui, tongTienPhaiThu }`: không có email, mã cư dân hay tiền của từng căn. 4xx không ghi nhật ký.
- **AC-9**: Số câu SQL của một lần phát hành không tăng theo số căn: một câu chuyển trạng thái, một câu người nhận, một lần gọi tài khoản, một lệnh chèn thư, một lệnh đổi các thông báo không có người nhận. Test với vài nghìn căn.

*Kiểm tra trước khi phát hành*

- **AC-10**: `GET /api/v1/billing-notices/publish/check?kyTinhPhi&maToaNha`, `@ChoPhep(KE_TOAN)`. Kiểm 400 như AC-1. Không giữ khóa, không ghi. Dùng đúng phép chọn lô (AC-2) và lấy người nhận (AC-6) của phát hành, qua cùng một lớp. Trả 200 `"Kiểm tra phát hành thông báo phí thành công"`, `KiemTraPhatHanhResponse { kyTinhPhi, maToaNha?, soBanNhap, tongTienPhaiThu, soCoGhiChu, soHanDaQua, hanSomNhat?, soKhongNguoiNhan, soNguoiNhan, soDaPhatHanh, soGuiThatBai, soThatBaiKhongNguoiNhan, soGuiLaiDuoc, soDangGui, guiThu: TienDoGuiThu { soChoGui, soDaGui, soThatBai, soBoQua } }`. Gọi *thông báo kỳ của lô* là mọi thông báo có `ky_tinh_phi = K` và `ma_can_ho = ANY(tập căn lô)`.
  - `soBanNhap` tới `soNguoiNhan` tính trên bản nháp của lô. `soCoGhiChu` đếm bản nháp có dòng `chi_tiet_khoan_phi` với `ghi_chu` khác null (EXISTS, như `coGhiChu` của 0024). `hanSomNhat` là hạn sớm nhất trong các hạn `<= homNay`, null khi không có.
  - `soDaPhatHanh`, `soGuiThatBai` đếm thông báo kỳ của lô theo cột `trang_thai_phat_hanh` (`'Đã phát hành'`, `'Gửi thông báo thất bại'`). Ba tập bản nháp, đã phát hành, gửi thất bại rời nhau.
  - `soThatBaiKhongNguoiNhan` đếm thông báo `'Gửi thông báo thất bại'` không đang gửi mà căn không có người nhận vào `homNay`; đây là các thông báo gửi lại theo lô sẽ bỏ qua (AC-15). `soGuiLaiDuoc` đếm đúng các thông báo mà `POST .../resend` lúc này sẽ gửi lại (thất bại, không đang gửi, có người nhận vào `homNay`), tính bằng cùng lớp chọn của AC-15.
  - `soDangGui` đếm thông báo kỳ của lô đang gửi (luôn nằm trong `soDaPhatHanh` cộng `soGuiThatBai`).
  - `guiThu` đếm mọi thư của mọi thông báo kỳ của lô, qua mọi lần gửi.

*Gửi thư (bảng hàng đợi)*

- **AC-11**: Một lớp `GuiThuBaoPhi` gửi các thư đang chờ. Nó được gọi theo hai cách, cả hai đều đẩy cùng một tác vụ vào bean `emailExecutor`: (1) `@TransactionalEventListener(AFTER_COMMIT)` nhận sự kiện của AC-5, AC-15, AC-16; (2) `@Scheduled(fixedDelayString = "${app.thongbaophi.gui-thu.chu-ky}")` làm lưới an toàn (gửi tiếp sau khi khởi động lại hay khi hàng đợi từng đầy). Một cờ `AtomicBoolean` bảo đảm tại một lúc chỉ một tác vụ gửi chạy; tác vụ thứ hai thấy cờ đang bật thì thoát ngay. Để không bỏ sót lần kích: tác vụ tắt cờ trong `finally`. Chỉ khi tác vụ kết thúc bình thường (lần đọc cuối không còn thư đang chờ), nó kiểm lại một lần nữa sau khi tắt cờ; còn thư thì tự đẩy thêm một tác vụ (thư được thêm đúng lúc tác vụ cũ sắp dừng vẫn đi ngay, không chờ job). Tác vụ dừng vì lỗi ghi database hay vì bị ngắt (AC-12) thì chỉ tắt cờ, không tự đẩy lại, để job `@Scheduled` lo tiếp. `TaskRejectedException` khi đẩy tác vụ thì tắt cờ (nếu đã bật) và chỉ ghi log WARN; thư vẫn `'Chờ gửi'` và được lần chạy sau gửi, không mất.
- **AC-12**: Tác vụ gửi lặp: đọc tối đa `app.thongbaophi.gui-thu.lo` thư đang chờ, cũ nhất trước theo `(tao_luc, ma_thu)`; lấy theo lô thông tin cư dân (`chiTietCuDanTheoMa`) và dữ liệu email của thông báo qua hàm mới `ThongBaoPhiQuery.duLieuEmail(Collection<String> maThongBaoPhi)` (trả mã căn, kỳ, tổng tiền phải thu, hạn; không lọc theo phạm vi vì tác vụ nền không có người gọi; chỉ tác vụ gửi được dùng hàm này). Với từng thư:
  - tài khoản không còn `'Hoạt động'` hoặc cư dân không còn trong kết quả: thư thành `'Bỏ qua'`;
  - ngược lại dựng `EmailGui` và gọi `EmailSender.gui` ngoài mọi transaction; thành công thì `'Đã gửi'`; mọi `Exception` khi dựng hay gửi thì `'Thất bại'`, `loi` là `getClass().getName()` cắt còn 200 ký tự. Email luôn có giá trị (`nguoi_dung_he_thong.email` là `NOT NULL` và có CHECK); địa chỉ sai định dạng sẽ làm SMTP lỗi và thành `'Thất bại'`.
  - Mỗi thư được ghi kết quả bằng `UPDATE thu_bao_phi SET trang_thai = ..., xu_ly_luc = :bayGio, loi = ... WHERE ma_thu = :ma AND trang_thai = 'Chờ gửi'` trong transaction ngắn của riêng nó. Lệnh ghi này lỗi (database gặp sự cố) thì ghi log ERROR và dừng cả tác vụ; job lần sau làm tiếp, không lặp vô hạn trong cùng một tác vụ.

  Giữa hai thư nghỉ `app.thongbaophi.gui-thu.nghi-giua-thu`. Trước mỗi thư kiểm `Thread.currentThread().isInterrupted()`; bị ngắt (backend đang tắt) thì dừng. Hết thư đang chờ thì dừng. Giao hàng *ít nhất một lần*: backend tắt giữa lúc gửi xong và lúc ghi kết quả thì thư đó được gửi lại ở lần chạy sau (có thể trùng, không bao giờ sót).
- **AC-13**: Sau mỗi đợt, với các thông báo vừa có thư được xử lý và không còn thư đang chờ: `UPDATE thong_bao_phi SET trang_thai_phat_hanh = CASE WHEN EXISTS (thư 'Đã gửi' của thông báo) THEN 'Đã phát hành' ELSE 'Gửi thông báo thất bại' END WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_phat_hanh <> 'Bản nháp' AND NOT EXISTS (thư 'Chờ gửi' của thông báo)`. Lệnh này chỉ ghi cột `trang_thai_phat_hanh`, không bao giờ chạm cột tiền hay `trang_thai_thanh_toan` (tính năng 30 ghi các cột đó). Vì luật "đã được báo" xét mọi lần gửi, gửi lại một thông báo đã phát hành mà thất bại không kéo nó về thất bại.
- **AC-14**: Email (lớp `EmailThongBaoPhi`, dựng bằng chuỗi Java như `EmailDatLaiMatKhau` của 0010, không dùng template engine; kỳ `MM/yyyy`, ngày `dd/MM/yyyy`, tiền `1.200.000 đ` theo mẫu cố định): tiêu đề `"Thông báo phí kỳ {MM/yyyy} căn hộ {maCanHo}"`; phần chữ thường và HTML có họ tên cư dân, mã căn, kỳ, tổng tiền phải thu, hạn thanh toán, và link `{app.public-url}/phi-cua-toi/{maThongBaoPhi}` (chỉ dựng từ `app.public-url`). Mọi giá trị chèn vào HTML được escape. Số tiền và hạn đọc từ `thong_bao_phi` lúc gửi (không đổi sau phát hành). Log chỉ có `maThu`, `maThongBaoPhi`, tên lớp lỗi; không bao giờ có địa chỉ email, họ tên hay số tiền.

*Gửi lại*

- **AC-15**: `POST /api/v1/billing-notices/resend`, `@ChoPhep(KE_TOAN)`, body `{ kyTinhPhi, maToaNha? }`, kiểm 403 rồi 400 như AC-1. Transaction giữ `KHOA_TINH_PHI` trước tiên. Nhắm các thông báo kỳ K của tập căn lô có `trang_thai_phat_hanh = 'Gửi thông báo thất bại'` và không đang gửi. Với mỗi thông báo: lấy lại người nhận của căn vào `homNay`; có người nhận thì chèn thư mới với `lan_gui = max(lan_gui) + 1` của thông báo đó (1 nếu chưa có thư nào), đếm `soGuiLai`; không có thì giữ nguyên, đếm `soKhongNguoiNhan`. Trạng thái thông báo không đổi ở bước này; AC-13 quyết khi gửi xong. Trả 200 `"Gửi lại thông báo phí thành công"`, `KetQuaGuiLaiResponse { kyTinhPhi, maToaNha?, soGuiLai, soKhongNguoiNhan, soThuChoGui }`; không có gì để gửi thì mọi số 0, không ghi nhật ký. `soGuiLai > 0` thì ghi một dòng `LoaiThaoTac.THONGBAOPHI_GUI_LAI` (`"Gửi lại thông báo phí"`), đối tượng `kyTinhPhi(K)`, chi tiết `{ kyTinhPhi, maToaNha, soGuiLai, soKhongNguoiNhan, soThuChoGui }`, rồi phát sự kiện sau commit.
- **AC-16**: `POST /api/v1/billing-notices/{billingNoticeId}/resend`, `@ChoPhep(KE_TOAN)`. Chuẩn hóa mã và 404 `NOT_FOUND` (sai mẫu, không tồn tại, ngoài phạm vi tòa) như 0024 AC-16, dùng `ThongBaoPhiLoi.khongThay()`. Transaction giữ `KHOA_TINH_PHI`. Thứ tự kiểm: bản nháp: 422 `THONGBAOPHI_CHUA_PHAT_HANH`, `"Thông báo phí chưa phát hành"`; đang gửi: 409 `THONGBAOPHI_DANG_GUI`, `"Thông báo phí đang được gửi, vui lòng chờ gửi xong rồi thử lại"`; không có người nhận vào `homNay`: 422 `THONGBAOPHI_KHONG_NGUOI_NHAN`, `"Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo"`, không ghi gì. Áp dụng cho cả `'Đã phát hành'` lẫn `'Gửi thông báo thất bại'`. Thành công chèn thư với `lan_gui` mới như AC-15, trả 200 `"Gửi lại thông báo phí thành công"`, `{ maThongBaoPhi, lanGui, soThuChoGui }`, ghi một dòng `THONGBAOPHI_GUI_LAI` với đối tượng mới `DoiTuongTacDong.thongBaoPhi(ma)` (loại `ThongBaoPhi`), chi tiết `{ lanGui, soThuChoGui }`, rồi phát sự kiện sau commit.

*Chi tiết thông báo*

- **AC-17**: `ThongBaoPhiChiTiet` (0025 AC-7) thêm `phatHanhLuc` (`OffsetDateTime`, nullable), `hoTenKeToanPhatHanh` (nullable) và `guiThu: ThuDaGui[]` (không bao giờ null), `ThuDaGui { lanGui, maCuDan, hoTenCuDan?, trangThai, xuLyLuc? }`, sắp `lanGui DESC`, rồi `hoTenCuDan`, rồi `maCuDan`. Họ tên lấy theo lô qua `chiTietCuDanTheoMa` (mã không có thì null) và `hoTenKeToanTheoMa`. Không có trường email. Người gọi cư dân (góc nhìn cư dân của 0025) nhận `hoTenKeToanPhatHanh = null` và `guiThu = []`. `ThongBaoPhiTomTat` không đổi.

*Dữ liệu và hợp đồng*

- **AC-18**: `V28__phat_hanh_thong_bao_phi.sql` theo mô hình ở *Feature design*: thêm `phat_hanh_luc`, `ma_ke_toan_phat_hanh` (có index); nạp cho mọi dòng đã phát hành rộng đang có (`phat_hanh_luc = (ngay_phat_hanh + time '08:00') AT TIME ZONE 'Asia/Ho_Chi_Minh'`, `ma_ke_toan_phat_hanh = ma_ke_toan`; dòng đã phát hành rộng mà `ngay_phat_hanh` null thì `RAISE EXCEPTION`); thêm `chk_tbp_phathanh_dongbo`; tạo `seq_thu_bao_phi`, `thu_bao_phi` cùng ràng buộc và index. `R__seed_09_thong_bao_phi.sql` ghi thêm hai cột mới cho ba thông báo đã phát hành rộng (`phat_hanh_luc` là `ngay_phat_hanh` lúc 08:00 giờ Việt Nam, người phát hành là kế toán `0900000004`), giữ chạy lại an toàn. `SchemaMigrationTest` cập nhật cho `V28`. Mọi fixture test đang ghi thẳng trạng thái khác `'Bản nháp'` (ít nhất `TinhPhiIntegrationTest` dòng 159; rà thêm `TraCuuThongBaoPhiIntegrationTest` và các test chèn `thong_bao_phi`) được sửa để điền `phat_hanh_luc` và `ma_ke_toan_phat_hanh`, vì `chk_tbp_phathanh_dongbo` sẽ chặn chúng.
- **AC-19**: `nhatky` thêm `LoaiThaoTac.THONGBAOPHI_PHAT_HANH`, `THONGBAOPHI_GUI_LAI` và `DoiTuongTacDong.thongBaoPhi(String)`; `ChiTietNhatKyAnToanTest` xanh với các lớp chi tiết mới. Mỗi handler đúng một `@ChoPhep`; `PhanQuyenCoverageTest` xanh. `mvnw verify` sinh lại `docs/api/openapi.json` (trường nullable có `@Schema(nullable = true)`), `pnpm gen:api` cập nhật kiểu.

*Giao diện*

- **AC-20**: Trang `/thong-bao-phi/tinh-phi` (0025 AC-16) thêm khối "Phát hành" cho kỳ đang chọn:
  - Ô chọn tòa có nhãn `"Tòa nhà"`, lựa chọn `"Tất cả tòa"` cùng các tòa từ `GET /buildings`, giá trị trên URL `?toa=`; dùng chung cho kiểm tra, phát hành và gửi lại. Đổi kỳ hoặc tòa thì đóng mọi hộp thoại đang mở và xóa giá trị đã nhập trong đó.
  - Số liệu từ `GET .../publish/check`: số bản nháp, tổng tiền, số có ghi chú thiếu chỉ số, số căn không có người nhận, số đã quá hạn.
  - Nút `"Phát hành {soBanNhap} thông báo kỳ MM/yyyy"`, tắt khi `soBanNhap = 0` (kèm chữ `"Không có bản nháp nào để phát hành"`). Nút mở hộp thoại xác nhận. Hộp thoại nhắc lại số thông báo và tổng tiền, cảnh báo `"{soKhongNguoiNhan} căn không có cư dân nhận email, các thông báo này sẽ ở trạng thái Gửi thông báo thất bại"` khi lớn hơn 0, và có ô ngày `"Hạn thanh toán mới"`. Ô này không bắt buộc. Khi `soHanDaQua > 0`, ô thành bắt buộc, kèm câu `"{soHanDaQua} thông báo đã quá hạn thanh toán, vui lòng chọn hạn mới cho cả lô"`. Lỗi 400 hay 422 của hạn gắn vào ô qua `aria-describedby`.
  - Trong lúc request phát hành đang chạy (có thể phải chờ khóa nếu tính phí đang chạy), nút xác nhận bị tắt và hiện `"Đang phát hành..."`; không có `lock_timeout` phía server (giữ như 0024), nên nếu lỡ có request thứ hai thì nó chỉ trả `soPhatHanh = 0`.
  - Thành công thì đóng hộp thoại, báo qua vùng `aria-live`: `"Đã phát hành {soPhatHanh} thông báo, đang gửi {soThuChoGui} email; {soKhongNguoiNhan} căn không có người nhận"`, hoặc `"Không có bản nháp nào để phát hành"` khi `soPhatHanh = 0`. Sau đó làm mới kiểm tra phát hành, kiểm tra tính phí và bảng thông báo của kỳ.
- **AC-21**: Cùng trang, khối "Tiến độ gửi thông báo" hiện `guiThu` (`"Chờ gửi {soChoGui} · Đã gửi {soDaGui} · Thất bại {soThatBai} · Bỏ qua {soBoQua}"`), và số thông báo `"Gửi thông báo thất bại"`. Khi `soDangGui > 0`, truy vấn kiểm tra tự làm mới mỗi 5 giây (TanStack Query `refetchInterval`), dừng khi về 0. Khi `soGuiThatBai > 0`, có link tới `/thong-bao-phi?ky=K&trangThaiPhatHanh=Gửi thông báo thất bại`. Nút `"Gửi lại {soGuiLaiDuoc} thông báo thất bại"` mở hộp thoại xác nhận rồi gọi `POST .../resend`; khi `soGuiLaiDuoc = 0` nút tắt. Khi `soThatBaiKhongNguoiNhan > 0` hiện câu `"{soThatBaiKhongNguoiNhan} căn không có cư dân nhận email, cần báo cách khác"`. Trong lúc request chạy, nút xác nhận bị tắt. Kết quả báo qua `aria-live`.
- **AC-22**: Trang `/thong-bao-phi/[maThongBaoPhi]` (nhân viên) thêm vào thông tin chung `"Người phát hành"` và `"Lúc phát hành"`; thêm mục `"Gửi thông báo"`: bảng `Lần gửi | Cư dân | Trạng thái | Lúc xử lý`, rỗng hiện `"Chưa gửi thông báo nào"`. Người có `KE_TOAN` thấy nút `"Gửi lại thông báo"` khi thông báo đã phát hành rộng. Nút tắt kèm chữ `"Đang gửi, vui lòng chờ"` khi có thư `'Chờ gửi'` trong `guiThu`. Lỗi 422 `THONGBAOPHI_KHONG_NGUOI_NHAN` hiện ngay cạnh nút (gắn qua `aria-describedby`). Thành công thì làm mới chi tiết và báo qua `aria-live`. BQT thấy bảng nhưng không thấy nút. Trang `/phi-cua-toi/[maThongBaoPhi]` không có mục này.
- **AC-23**: `error-messages.ts` có câu cho `THONGBAOPHI_HAN_DA_QUA`, `THONGBAOPHI_CHUA_PHAT_HANH`, `THONGBAOPHI_DANG_GUI`, `THONGBAOPHI_KHONG_NGUOI_NHAN` (hiện `message` của server). Mọi phần mới đạt WCAG AA: dùng được bằng bàn phím, hộp thoại giữ focus và trả focus về nút mở, ô có nhãn, trạng thái thư và thông báo hiện bằng chữ (không chỉ bằng màu). Có `Skeleton` khi tải và `QueryErrorState` có nút Thử lại.

## Decision

**Chosen option**: Option 1: phát hành theo lô dưới khóa chung với tính phí, ghi thư vào bảng hàng đợi `thu_bao_phi` của `thongbaophi` trong cùng transaction, một tác vụ nền trên `emailExecutor` gửi dần và suy trạng thái gửi của từng thông báo.

Việc đổi trạng thái là một lệnh SQL có điều kiện `'Bản nháp'`, nên không bao giờ phát hành hai lần. Việc gửi email tách khỏi request và bền qua lần khởi động lại.

**Các quyết định nhỏ đã chốt khi viết** (lựa chọn, lý do, phương án thua):
- Phát hành, gửi lại theo lô và gửi lại từng thông báo đều giữ `KHOA_TINH_PHI` độc quyền: một luật khóa duy nhất cho mọi thao tác ghi của `thongbaophi`, lượng dùng nhỏ nên nối tiếp không đáng kể. Thua: `SELECT ... FOR UPDATE` theo dòng cho gửi lại, phải lý luận riêng về thứ tự khóa.
- Mã 200 cho cả ba thao tác ghi, như tính phí của 0024: lần gọi có thể không làm gì. Thua: 201 khi có thông báo được phát hành.
- Thư lưu `ma_cu_dan`, email đọc lúc gửi: không nhân bản dữ liệu cá nhân; tài khoản bị khóa trong lúc chờ thì thành `'Bỏ qua'`. Thua: chụp email lúc phát hành.
- Kích tác vụ gửi bằng sự kiện sau commit, thêm `@Scheduled` làm lưới an toàn: thư đi ngay sau khi phát hành mà vẫn tự gửi tiếp sau khi khởi động lại; giữ đúng luật "sau commit, trên `emailExecutor`" của `AGENTS.md`. Thua: chỉ dùng `@Scheduled` (chậm tới một chu kỳ).
- Chỉ một tác vụ gửi tại một lúc (cờ `AtomicBoolean`): chiếm tối đa một trong hai luồng của `emailExecutor`, luồng kia vẫn gửi email đặt lại mật khẩu. Thua: tăng số luồng, dễ vượt giới hạn tốc độ của SMTP.
- Căn không có người nhận chuyển thẳng `'Gửi thông báo thất bại'` lúc phát hành: kế toán thấy ngay danh sách căn cần báo cách khác. Thua: để `'Đã phát hành'` không dấu vết.
- Không có endpoint xem riêng tiến độ gửi: gộp vào `publish/check` (một truy vấn cho cả khối giao diện). Thua: thêm `GET .../delivery`.
- Không lưu lỗi SMTP chi tiết, chỉ tên lớp lỗi: thông điệp SMTP có thể chép địa chỉ người nhận (luật của 0010). Thua: lưu thông điệp để dễ chẩn đoán.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

Một migration `V28__phat_hanh_thong_bao_phi.sql`.

`thong_bao_phi` (có từ `V3`, sửa ở `V27`, sửa tiếp)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ngay_phat_hanh` | DATE (có sẵn) | có | `homNay` lúc phát hành |
| **`phat_hanh_luc`** | TIMESTAMPTZ | có | mới, `bayGio` lúc phát hành |
| **`ma_ke_toan_phat_hanh`** | VARCHAR(30) FK `ke_toan (ma_nv)` | có | mới; index `idx_tbp_ketoan_phathanh` |
| | | | **CHECK mới** `chk_tbp_phathanh_dongbo`: (`trang_thai_phat_hanh = 'Bản nháp'` và ba cột trên đều null) hoặc (`trang_thai_phat_hanh <> 'Bản nháp'` và ba cột đều có giá trị) |

`thu_bao_phi` (mới, thuộc `thongbaophi`)

| Cột | Kiểu | Null | Ràng buộc, ghi chú |
|---|---|---|---|
| `ma_thu` | VARCHAR(30) PK | không | `'THU' \|\| lpad(nextval('seq_thu_bao_phi')::text, 8, '0')`, CHECK `^THU[0-9]{8}$` |
| `ma_thong_bao_phi` | FK `thong_bao_phi` | không | không `CASCADE` (thông báo đã phát hành không bị xóa); index `idx_thu_bao_phi_tbp` |
| `ma_cu_dan` | FK `cu_dan` | không | index `idx_thu_bao_phi_cudan` |
| `lan_gui` | SMALLINT | không | `>= 1`; `uq_thu_bao_phi_lan UNIQUE (ma_thong_bao_phi, ma_cu_dan, lan_gui)` |
| `trang_thai` | VARCHAR(20) | không | CHECK `IN ('Chờ gửi', 'Đã gửi', 'Thất bại', 'Bỏ qua')` |
| `tao_luc` | TIMESTAMPTZ | không | |
| `xu_ly_luc` | TIMESTAMPTZ | có | CHECK `(trang_thai = 'Chờ gửi') = (xu_ly_luc IS NULL)` |
| `loi` | VARCHAR(200) | có | tên lớp lỗi, chỉ khi `'Thất bại'`; CHECK `loi IS NULL OR trang_thai = 'Thất bại'` |
| | | | index một phần `idx_thu_bao_phi_cho (tao_luc, ma_thu) WHERE trang_thai = 'Chờ gửi'` |

Quan hệ: `thong_bao_phi` 1:N `thu_bao_phi`; `cu_dan` 1:N `thu_bao_phi`; `ke_toan` 1:N `thong_bao_phi` (người phát hành, ngoài người tính). Dòng `thu_bao_phi` giữ vĩnh viễn (bằng chứng cư dân đã được báo).

### State transitions

`thong_bao_phi.trang_thai_phat_hanh`:
- `'Bản nháp'` → `'Đã phát hành'`: phát hành, căn có người nhận (AC-4, AC-5).
- `'Bản nháp'` → `'Gửi thông báo thất bại'`: phát hành, căn không có người nhận (AC-5).
- `'Đã phát hành'` → `'Gửi thông báo thất bại'`: gửi xong mọi thư mà chưa từng có thư `'Đã gửi'` (AC-13).
- `'Gửi thông báo thất bại'` → `'Đã phát hành'`: sau gửi lại, có thư `'Đã gửi'` (AC-13).
- Không có đường về `'Bản nháp'`, không sửa tiền, không xóa (bất biến ở lát này).

`thu_bao_phi.trang_thai`: `'Chờ gửi'` → `'Đã gửi'` | `'Thất bại'` | `'Bỏ qua'`. Ba trạng thái sau là cuối; gửi lại tạo dòng mới với `lan_gui` mới.

### Kiến trúc phân hệ và ranh giới phụ thuộc

- `thongbaophi`:
  - `controller`: `PhatHanhController` (POST publish, GET publish/check, POST resend, POST `{id}/resend`).
  - `service`: `PhatHanhService` (`@Transactional`: khóa, chọn lô, kiểm hạn, chuyển trạng thái, chèn thư, nhật ký, phát sự kiện), `KiemTraPhatHanhService` (chỉ đọc), `GuiLaiService` (hai đường gửi lại), `NguoiNhanThongBao` (gom người nhận từ `cutru` và `auth`, dùng chung cho cả bốn đường), `NhapLieuPhatHanh` (kiểm 400), `GuiThuBaoPhi` (tác vụ gửi, cờ chạy một), `GuiThuBaoPhiListener` (sự kiện sau commit), `GuiThuBaoPhiJob` (`@Scheduled`), `EmailThongBaoPhi` (dựng email), `ThuBaoPhiCanGui` (sự kiện), `ChiTietPhatHanh`, `ChiTietGuiLai` (chi tiết nhật ký). `TraCuuThongBaoPhiService` thêm `guiThu`, `phatHanhLuc`, `hoTenKeToanPhatHanh`.
  - `repository`: `ThongBaoPhiGhi` thêm chuyển trạng thái và đổi trạng thái gửi; `ThuBaoPhiRepository` (`JdbcClient`: chèn lô, lấy đợt chờ, ghi kết quả, đếm tiến độ, `max(lan_gui)`); `ThongBaoPhiQuery` thêm đọc lô bản nháp, số đếm kiểm tra và `duLieuEmail` (không lọc phạm vi, chỉ tác vụ gửi gọi).
  - `ThongBaoPhiProperties` (`@ConfigurationProperties("app.thongbaophi.gui-thu")`).
- `cutru`: thêm `CuTruService.maCuDanDangCuTruTheoCan` (AC-6) cùng truy vấn trong `HoSoCuTruRepository`.
- `nhatky`: hai `LoaiThaoTac`, một `DoiTuongTacDong` (AC-19).
- Phụ thuộc một chiều như 0024, 0025: `thongbaophi` gọi `cutru`, `canho`, `auth`, `nhatky`, `common.email`. Không phân hệ nào gọi vào phần mới.

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/billing-notices/publish` (UC04-06) | POST | `kyTinhPhi` (req), `maToaNha` (opt), `hanThanhToan` (opt, date) | 200 `KetQuaPhatHanhResponse` | `@ChoPhep(KE_TOAN)` | 400, 403, 422 `THONGBAOPHI_HAN_DA_QUA` |
| `/api/v1/billing-notices/publish/check` | GET | `kyTinhPhi` (req), `maToaNha` (opt) | 200 `KiemTraPhatHanhResponse` | `@ChoPhep(KE_TOAN)` | 400, 403 |
| `/api/v1/billing-notices/resend` | POST | `kyTinhPhi` (req), `maToaNha` (opt) | 200 `KetQuaGuiLaiResponse` | `@ChoPhep(KE_TOAN)` | 400, 403 |
| `/api/v1/billing-notices/{billingNoticeId}/resend` | POST | mã `TBP...` | 200 `{ maThongBaoPhi, lanGui, soThuChoGui }` | `@ChoPhep(KE_TOAN)` | 403, 404, 409 `THONGBAOPHI_DANG_GUI`, 422 `THONGBAOPHI_CHUA_PHAT_HANH`, 422 `THONGBAOPHI_KHONG_NGUOI_NHAN` |
| `/api/v1/billing-notices/{billingNoticeId}` (0025, thêm trường) | GET | như 0025 | thêm `phatHanhLuc`, `hoTenKeToanPhatHanh`, `guiThu` | như 0025 | như 0025 |
| `CuTruService.maCuDanDangCuTruTheoCan` (Java, mới) | | tập mã căn, ngày | `Map<maCanHo, List<maCuDan>>` | người gọi tự giới hạn | |

### Value sourcing

| Action | Value produced / displayed | Source |
|---|---|---|
| mọi luồng | `homNay`, `bayGio` | bean `Clock` với `app.timezone` |
| phát hành, kiểm tra, gửi lại lô | kỳ K, tòa lọc | input `kyTinhPhi`, `maToaNha` |
| phát hành, kiểm tra, gửi lại | tập căn lô | `CanHoCuTruService.maCanHoThuocBoLoc(phamVi.maToaNha, maToaNha, null)` |
| phát hành | `ma_ke_toan_phat_hanh` | `CuTruDinhDanhService.maKeToanCua(phamVi.maNguoiDung())` |
| phát hành | `ngay_phat_hanh`, `phat_hanh_luc` | `homNay`, `bayGio` |
| phát hành | `han_thanh_toan` | input `hanThanhToan`, vắng thì cột của bản nháp (0024) |
| phát hành, kiểm tra | `soHanDaQua`, `hanSomNhat` | `han_thanh_toan` của bản nháp so với `homNay` |
| phát hành, kiểm tra, gửi lại | người nhận | `CuTruService.maCuDanDangCuTruTheoCan(căn, homNay)` lọc theo `ThongTinCuDan.trangThaiTaiKhoan` |
| phát hành, gửi lại | `lan_gui` | 1 khi phát hành; `max(lan_gui) + 1` của thông báo khi gửi lại |
| tác vụ gửi | địa chỉ email, họ tên | `CuTruDinhDanhService.chiTietCuDanTheoMa` lúc gửi |
| tác vụ gửi | mã căn, kỳ, tổng tiền, hạn | `ThongBaoPhiQuery.duLieuEmail` (cột `thong_bao_phi` lúc gửi, không lọc phạm vi) |
| kiểm tra | `soThatBaiKhongNguoiNhan`, `soGuiLaiDuoc` | thông báo thất bại của lô, thư đang chờ, và `NguoiNhanThongBao` vào `homNay` (cùng lớp chọn với AC-15) |
| tác vụ gửi | link | `app.public-url` + `/phi-cua-toi/` + mã thông báo |
| tác vụ gửi | trạng thái thư, `xu_ly_luc`, `loi` | kết quả `EmailSender.gui`, `bayGio`, tên lớp lỗi |
| tác vụ gửi | trạng thái phát hành sau gửi | suy từ `thu_bao_phi` theo AC-13 |
| kiểm tra | các số đếm, `guiThu` | `thong_bao_phi` và `thu_bao_phi` của tập căn lô, kỳ K |
| chi tiết | `phatHanhLuc`, `hoTenKeToanPhatHanh` | cột mới; `CuTruDinhDanhService.hoTenKeToanTheoMa` |
| chi tiết | `guiThu[].hoTenCuDan` | `chiTietCuDanTheoMa` theo lô |
| giao diện | tòa để chọn | `GET /buildings` |
| nhật ký | chi tiết | số đếm và tổng tiền của lô, không có dữ liệu cá nhân |

### Key invariants

- Chỉ một lệnh `UPDATE ... WHERE trang_thai_phat_hanh = 'Bản nháp'` đưa thông báo ra khỏi bản nháp; không thông báo nào được phát hành hai lần.
- Thông báo khác `'Bản nháp'` không bao giờ đổi tiền, dòng chi tiết, đoạn tiêu thụ, hạn hay quay về bản nháp (0024 tiếp tục bỏ qua chúng với lý do `DA_PHAT_HANH`).
- `trang_thai_phat_hanh <> 'Bản nháp'` khi và chỉ khi `ngay_phat_hanh`, `phat_hanh_luc`, `ma_ke_toan_phat_hanh` đều có giá trị (CHECK).
- Phát hành, gửi lại và tính phí không bao giờ chạy song song (cùng khóa `KHOA_TINH_PHI`).
- Mọi thư được tạo trong cùng transaction với thao tác sinh ra nó; không có thư cho thông báo chưa commit; rollback thì không có thư.
- Mỗi thư đi qua `'Chờ gửi'` đúng một lần; ghi kết quả có điều kiện `trang_thai = 'Chờ gửi'`, nên hai tác vụ (nếu lỡ chạy) không ghi đè kết quả của nhau.
- Lệnh đổi trạng thái sau gửi chỉ ghi `trang_thai_phat_hanh`.
- Không gửi email trong transaction hay trên executor mặc định; không có email, họ tên hay số tiền trong log hay nhật ký kiểm toán.
- `thongbaophi` không đọc bảng của `cutru`, `auth`, `canho`.

### Security model

- Mọi thao tác ghi và `publish/check` chỉ `KE_TOAN`, mỗi handler đúng một `@ChoPhep`. Phạm vi tòa qua `PhamViTruyCapService`; thông báo ngoài phạm vi trả 404 như không tồn tại.
- BQT xem `guiThu` trên chi tiết (chỉ đọc). Cư dân không thấy `guiThu` hay người phát hành; cư dân chỉ thấy thông báo đã phát hành rộng của căn mình (0025, không đổi).
- Email cư dân là dữ liệu cá nhân: không lưu vào `thu_bao_phi`, không trả qua API, không ghi log. Email chứa số tiền và link; link chỉ mở được sau khi đăng nhập với đúng cư dân của căn (0025 AC-7), nên lộ link không lộ chi tiết.
- Link chỉ dựng từ `app.public-url`, không từ header của request.
- Dữ liệu tài chính: phát hành và gửi lại có nhật ký kiểm toán (AC-8, AC-15, AC-16).

### Configuration required

Không có biến môi trường bắt buộc mới. Profile `prod` dùng lại `MAIL_*` và `APP_PUBLIC_URL` của 0010. Ba thuộc tính mới trong `application.yml`, có giá trị mặc định:
- `app.thongbaophi.gui-thu.chu-ky` (mặc định `PT1M`): khoảng nghỉ giữa hai lần job lưới an toàn chạy.
- `app.thongbaophi.gui-thu.lo` (mặc định `50`): số thư đọc mỗi đợt.
- `app.thongbaophi.gui-thu.nghi-giua-thu` (mặc định `PT0S`): nghỉ giữa hai thư, để hạ tốc độ khi nhà cung cấp SMTP giới hạn.

Test đặt `chu-ky` dài để chỉ sự kiện kích gửi, và dùng bản giả `EmailSender` ghi vào bộ nhớ.

### Critical test scenarios

- Happy path: seed có bản nháp kỳ K của ba căn (một căn hai cư dân, một căn một cư dân bị `'Tạm khóa'`, một căn không cư dân); phát hành → hai thông báo `'Đã phát hành'`, một `'Gửi thông báo thất bại'`, đúng hai thư `'Chờ gửi'`; sau khi tác vụ gửi chạy, cả hai `'Đã gửi'` và bản giả nhận đúng tiêu đề, link, số tiền; một dòng nhật ký. Verifies **AC-1**, **AC-4**, **AC-5**, **AC-6**, **AC-8**, **AC-12**, **AC-14**.
- Idempotent và đồng thời: hai luồng gọi phát hành cùng lúc → tổng `soPhatHanh` bằng số bản nháp, không thư trùng; gọi lần ba trả 0 và không ghi nhật ký. Tính phí chạy song song với phát hành → nối tiếp, tính phí sau không chạm thông báo đã phát hành. Verifies **AC-4**, **AC-7**.
- Hạn: bản nháp hạn bằng `homNay`, không gửi `hanThanhToan` → 422, không đổi gì; gửi hạn mới → mọi thông báo của lô mang hạn đó. Verifies **AC-3**.
- Gửi thất bại: bản giả ném lỗi cho mọi thư của một thông báo → thông báo thành `'Gửi thông báo thất bại'`, `loi` là tên lớp, không cột tiền nào đổi; gửi lại theo lô → `lan_gui = 2`, bản giả thành công → `'Đã phát hành'`. Verifies **AC-12**, **AC-13**, **AC-15**.
- Khởi động lại: chèn sẵn thư `'Chờ gửi'` rồi chỉ chạy job `@Scheduled` → thư được gửi. Hàng đợi `emailExecutor` đầy → thư vẫn `'Chờ gửi'`. Hai lần kích cùng lúc → chỉ một tác vụ chạy. Verifies **AC-11**.
- Gửi lại từng thông báo: bản nháp → 422; đang gửi → 409; căn không người nhận → 422; thông báo đã phát hành gửi lại mà thư thất bại → vẫn `'Đã phát hành'`. Verifies **AC-13**, **AC-16**.
- Quyền: BQT, cư dân gọi bốn endpoint mới → 403; kế toán gửi lại mã ngoài phạm vi → 404; cư dân xem chi tiết thì `guiThu = []`. Verifies **AC-1**, **AC-16**, **AC-17**.
- Quy mô: phát hành vài nghìn căn với số câu SQL cố định. Verifies **AC-9**.
- Migration: DB cũ có seed 0025 chạy `V28` → ba thông báo đã phát hành có đủ cột mới; CHECK chặn bản nháp có `phat_hanh_luc`. Verifies **AC-18**.
- Giao diện: hộp thoại bắt buộc hạn mới khi có hạn quá; khối tiến độ tự làm mới khi đang gửi; nút gửi lại tắt khi đang gửi; dùng được bằng bàn phím. Verifies **AC-20** đến **AC-23**.

## Build plan

Theo Tracer Bullet và quy trình năm bước của scope (backend, verify backend, frontend, verify cả hai): phần backend dựng trước một đường chạy thật từ phát hành tới email trong Mailpit, rồi làm dày bằng kiểm tra, gửi lại và chi tiết; phần frontend nối khối phát hành trước, rồi tiến độ và gửi lại.

*Backend*

1. `V28__phat_hanh_thong_bao_phi.sql` (cột mới, nạp, CHECK, `thu_bao_phi`, sequence, index), sửa `R__seed_09`, cập nhật `SchemaMigrationTest`, sửa các fixture test ghi trạng thái đã phát hành (`TinhPhiIntegrationTest`, rà `TraCuuThongBaoPhiIntegrationTest`), satisfies **AC-18**
2. `CuTruService.maCuDanDangCuTruTheoCan` và truy vấn theo lô trong `cutru`, kèm integration test, satisfies **AC-6**
3. `nhatky`: `THONGBAOPHI_PHAT_HANH`, `THONGBAOPHI_GUI_LAI`, `DoiTuongTacDong.thongBaoPhi`, satisfies **AC-19**
4. `NguoiNhanThongBao`, `NhapLieuPhatHanh`, `PhatHanhService`, `PhatHanhController` (POST publish): khóa, chọn lô, kiểm hạn, chuyển trạng thái, chèn thư, căn không người nhận, nhật ký, sự kiện sau commit, satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-7**, **AC-8**, **AC-9**
5. `EmailThongBaoPhi`, `GuiThuBaoPhi`, `GuiThuBaoPhiListener`, `GuiThuBaoPhiJob`, `ThongBaoPhiProperties`, `ThuBaoPhiRepository`, lệnh đổi trạng thái sau gửi; kiểm tra tay với Mailpit, satisfies **AC-11**, **AC-12**, **AC-13**, **AC-14**
6. `KiemTraPhatHanhService` và GET `publish/check`, satisfies **AC-10**
7. `GuiLaiService` và hai endpoint gửi lại, satisfies **AC-15**, **AC-16**
8. `ThongBaoPhiChiTiet` thêm `phatHanhLuc`, `hoTenKeToanPhatHanh`, `guiThu`, ẩn với góc nhìn cư dân, satisfies **AC-17**
9. `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, `mvnw verify` sinh lại `openapi.json`, satisfies **AC-19**

*Frontend*

10. `pnpm gen:api`; khối "Phát hành" trên `/thong-bao-phi/tinh-phi` (ô tòa trên URL, số liệu kiểm tra, hộp thoại với hạn mới, thông báo `aria-live`), satisfies **AC-20**, **AC-23**
11. Khối "Tiến độ gửi thông báo" với tự làm mới và nút gửi lại theo lô, satisfies **AC-21**, **AC-23**
12. Mục "Gửi thông báo", người và lúc phát hành, nút gửi lại trên trang chi tiết nhân viên, satisfies **AC-22**, **AC-23**
13. `error-messages.ts` cho bốn mã mới; test Vitest cho hộp thoại, khối tiến độ và nút gửi lại, satisfies **AC-23**

## Consequences

**Positive**:
- Lô vài nghìn căn phát hành trong một request ngắn; email đi dần ở nền, không làm tràn `emailExecutor`, không mất khi khởi động lại.
- Trạng thái `'Gửi thông báo thất bại'` có nghĩa thật và có đường ra (gửi lại), nên kế toán biết chính xác căn nào chưa được báo.
- `thu_bao_phi` là bằng chứng cư dân đã được báo, hữu ích khi tranh chấp nợ đọng.
- Phát hành dùng chung khóa và lớp chọn lô với tính phí, nên không có kẽ hở giữa tính và phát hành.

**Negative / tradeoffs**:
- Thêm một bảng, một job định kỳ và một luồng nền cần hiểu khi gỡ lỗi; đây là bảng hàng đợi đầu tiên của dự án.
- Giao hàng ít nhất một lần: hiếm khi cư dân nhận hai email giống nhau sau sự cố khởi động lại.
- Nhà cung cấp SMTP thật thường giới hạn số thư mỗi ngày; một khu vài nghìn căn có thể chạm giới hạn của tài khoản miễn phí. Khi đó thư thất bại hàng loạt và kế toán phải gửi lại ngày sau; `nghi-giua-thu` chỉ hạ tốc độ, không vượt được hạn mức ngày.
- `thu_bao_phi` lớn dần mãi (khoảng số cư dân nhân 12 dòng mỗi năm); chưa có job dọn.
- Thông báo đã phát hành sai không sửa được ở lát này; sai sót phải điều chỉnh ở kỳ sau.
- Một khóa toàn cục làm gửi lại phải chờ khi đang tính phí một kỳ lớn (vài giây).

**Neutral**:
- Mẫu Excel dùng `kyTinhPhi` dạng `11/2026` và nói "push notification"; spec dùng `YYYY-MM` như 0024 và email thay cho push (chưa có app di động hay UC10).
- Mẫu Excel có `hanThanhToan` bắt buộc trong body phát hành; spec cho nó tùy chọn vì hạn đã đặt lúc tính (0024).
- `ma_ke_toan` vẫn là người tính gần nhất; người phát hành nằm ở cột mới.

## Follow-up

- [ ] `/sync`: luật Email trong `AGENTS.md` gốc nên ghi thêm mẫu bảng hàng đợi (thư ghi trong transaction, gửi sau commit trên `emailExecutor`, job lưới an toàn) bên cạnh mẫu sự kiện của 0010; `thongbaophi/AGENTS.md` và `thong-bao-phi/AGENTS.md` ghi khóa chung cho phát hành và gửi lại.
- [ ] Khi UC10 Thông báo có, xem có chuyển kênh báo phí sang thông báo trong app (đã đọc, push) và giữ email làm kênh phụ hay không.
- [ ] Điều chỉnh hoặc thu hồi thông báo đã phát hành (khi chưa có giao dịch) là một tính năng riêng nếu ban quản lý cần; cần quyết định cùng tính năng 30 vì đụng tới giao dịch.
- [ ] Khi chạy thật, chọn nhà cung cấp SMTP có hạn mức đủ cho số cư dân của khu.
