# 0025. Tra cứu thông báo phí: nợ đọng suy ra lúc đọc, hai trục lọc trạng thái, cư dân dùng chung endpoint với phạm vi căn mình, lịch sử nộp từ `giao_dich_thanh_toan`

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Spec này làm dày hai endpoint xem thông báo phí mà spec 0024 đã dựng cho riêng kế toán. Kế toán và BQT lọc được danh sách theo kỳ, tòa, mã căn, trạng thái phát hành và trạng thái thanh toán, kèm số tổng phải thu, đã thu và dư nợ. Cư dân dùng cùng endpoint nhưng chỉ thấy thông báo đã phát hành của căn mình đang ở. "Nợ đọng" không lưu vào cột mà được suy ra mỗi lần đọc (đã phát hành, còn dư nợ, hôm nay đã qua hạn), nên không cần job chạy nền. Trang chi tiết thêm dư nợ và lịch sử nộp đọc từ bảng giao dịch có sẵn, có seed để chạy thật trước khi có tính năng thu tiền.

## Requirements

**User stories**:
- Là kế toán, tôi muốn lọc thông báo phí theo kỳ, tòa, căn và trạng thái (kể cả nợ đọng của nhiều kỳ), sắp theo dư nợ, để biết căn nào cần đòi trước.
- Là thành viên BQT, tôi muốn xem danh sách, số tổng và chi tiết thông báo phí ở chế độ chỉ đọc, để giám sát thu chi của khu.
- Là cư dân, tôi muốn xem thông báo phí đã phát hành của căn mình, dư nợ và các lần nộp, để biết mình còn nợ bao nhiêu và đã nộp những gì.
- Là kế toán, tôi muốn trang tính phí tách khỏi trang tra cứu, để tra cứu xuyên kỳ không bị gắn với một kỳ cần tính.

**Thuật ngữ** (dùng lại *Kỳ K*, *Phạm vi tòa* của 0024; `PhamViTruyCap` của 0006):
- *homNay*: `LocalDate.now(clock)` với bean `Clock` mang `app.timezone`. Truyền vào SQL bằng tham số `:homNay`; không dùng `CURRENT_DATE` hay `now()` của database.
- *Đã phát hành rộng*: `trang_thai_phat_hanh <> 'Bản nháp'` (gồm `'Đã phát hành'` và `'Gửi thông báo thất bại'`). Viết đúng dạng `<> 'Bản nháp'`, không viết `= 'Đã phát hành'`.
- *Nợ đọng*: đã phát hành rộng, `du_no_con_lai > 0` và `han_thanh_toan < :homNay`. Đã nộp một phần mà quá hạn vẫn là nợ đọng. Ngày hạn chưa quá hạn; ngày sau hạn mới quá hạn.
- *Trạng thái thanh toán hiển thị* (`trangThaiThanhToan` trong mọi response): `'Nợ đọng'` khi nợ đọng, ngược lại giá trị cột `trang_thai_thanh_toan`.
- *soNgayQuaHan*: số ngày từ `han_thanh_toan` tới `homNay` (`homNay - han_thanh_toan`) khi nợ đọng, ngược lại `null`.
- *cuaToi*: tham số tùy chọn `cuaToi` (`true` hoặc `false`, vắng là `false`) trên cả ba endpoint, để người có vai trò nhân viên vẫn xem được góc nhìn cư dân của chính mình.
- *Góc nhìn cư dân*: (`cuaToi = true` và token có `CU_DAN`), hoặc (token có `CU_DAN` và không có `KE_TOAN`, `BAN_QUAN_TRI`). *Góc nhìn nhân viên*: token có `KE_TOAN` hoặc `BAN_QUAN_TRI` và `cuaToi = false`. `cuaToi = true` mà token không có `CU_DAN` thì tập căn xem được rỗng. Người có cả hai loại vai trò (seed `0900000006`, `BAN_QUAN_TRI` và `CU_DAN`) mặc định ở góc nhìn nhân viên, và ở góc nhìn cư dân khi gửi `cuaToi=true`. Trong các AC dưới, "người gọi nhân viên" và "người gọi cư dân" nghĩa là người gọi ở góc nhìn tương ứng.
- *Tiền*: mọi trường tiền trong response là `BigDecimal` scale 0 (như DTO của 0024), lấy thẳng giá trị cột; `soThongBao`, `soNgayQuaHan` là số nguyên.
- *Tập căn xem được*:
  - nhân viên: `CanHoCuTruService.maCanHoThuocBoLoc(phamVi.maToaNha, maToaNha, null)`;
  - cư dân: `phamVi.maCanHo` (căn đang cư trú `'Hợp lệ'` hôm nay); khi có `maToaNha`, chỉ giữ căn mà `ViTriLapService.toaNhaCuaCanHo` trả đúng tòa đó.
- *Thông báo xem được*: `ma_can_ho = ANY(tập căn xem được)`; với người gọi cư dân thêm điều kiện đã phát hành rộng.

**Acceptance criteria**:

*Danh sách và số tổng (API-UC04-04, mở rộng)*

- **AC-1**: `GET /api/v1/billing-notices?kyTinhPhi&maToaNha&q&trangThaiPhatHanh&trangThaiThanhToan&cuaToi&page&size&sort`, `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})`. Trả 200 `"Tra cứu danh sách thông báo phí thành công"`, `PageResponse<ThongBaoPhiTomTat>` chỉ gồm thông báo xem được. `ThongBaoPhiTomTat` giữ mọi trường của 0024 AC-15 và thêm `soTienDaThu`, `duNoConLai` (tiền, số nguyên đồng), `soNgayQuaHan` (`Integer`, `nullable`); `trangThaiThanhToan` là trạng thái hiển thị. Tập căn xem được rỗng thì trả trang rỗng (`totalItems` 0) mà không truy vấn `thong_bao_phi`.
- **AC-2**: Kiểm đầu vào. Mọi chuỗi đổi NFC và cắt khoảng trắng hai đầu; rỗng sau cắt tính như vắng. Tham số sai trả 400 `VALIDATION_FAILED` `"Dữ liệu không hợp lệ"`, một mục `errors` cho mỗi tham số sai, theo thứ tự `page`, `size`, `sort` (qua `TrangYeuCau.tu` dạng nhận danh sách lỗi), rồi `kyTinhPhi` (như 0024 AC-15), `trangThaiPhatHanh`, `trangThaiThanhToan`, `q`, `cuaToi`. Code hiện tại kiểm `kyTinhPhi` trước `TrangYeuCau.tu`; đảo lại cho đúng thứ tự này.
  - `trangThaiPhatHanh` lặp lại được, bỏ phần tử rỗng, có phần tử ngoài `'Bản nháp'`, `'Đã phát hành'`, `'Gửi thông báo thất bại'`: `"Trạng thái phát hành không hợp lệ"`.
  - `trangThaiThanhToan` lặp lại được, bỏ phần tử rỗng, có phần tử ngoài `'Chưa thanh toán'`, `'Đã thanh toán một phần'`, `'Đã thanh toán'`, `'Nợ đọng'`: `"Trạng thái thanh toán không hợp lệ"`.
  - `q` dài hơn 20 ký tự: `"Từ khóa mã căn tối đa 20 ký tự"`.
  - `cuaToi` khác `true`, `false` (không phân biệt hoa thường): `"Giá trị cuaToi không hợp lệ"`.
  - `maToaNha` không kiểm định dạng; tòa ngoài phạm vi hay không tồn tại cho trang rỗng (không 404, không 400).
- **AC-3**: Nghĩa của bộ lọc. Trong một tham số lặp lại, khớp một phần tử là đạt; giữa các tham số là "và". `trangThaiThanhToan` so với trạng thái hiển thị: `'Chưa thanh toán'` không gồm thông báo nợ đọng, `'Nợ đọng'` gồm cả thông báo có cột là `'Chưa thanh toán'` hay `'Đã thanh toán một phần'`. `q` viết hoa theo `Locale.ROOT` rồi khớp khi `position(:q in ma_can_ho) > 0` (không dùng `LIKE`, nên `%` và `_` là ký tự thường). Biểu thức nợ đọng và trạng thái hiển thị viết đúng một lần trong SQL (một subquery hoặc CTE (bảng tạm đặt tên trong câu SQL) có cột tính sẵn) và dùng chung cho `WHERE`, `count(*)`, `SUM` của AC-5 và cột trả về, nên `totalItems` luôn khớp với các dòng. Kiểu tham số SQL: `CAST(:homNay AS date)`; hai mảng trạng thái truyền `String[]` (đã bỏ phần tử rỗng), mảng rỗng là không lọc (`cardinality(:x) = 0 OR cot = ANY(:x)`); `kyTinhPhi`, `q` vắng là không lọc (`CAST(:q AS varchar) IS NULL OR ...`, như mẫu `:ky` của 0024).
- **AC-4**: `sort` nhận `kyTinhPhi`, `maCanHo`, `tongTienPhaiThu`, `duNoConLai`, `hanThanhToan` với `asc` hoặc `desc`; mặc định `kyTinhPhi,desc`. Tập cho `TrangYeuCau.tu` là đúng năm tên này; ánh xạ sang cột qua một bảng cố định trong `ThongBaoPhiQuery` (`kyTinhPhi` → `ky_tinh_phi`, `maCanHo` → `ma_can_ho`, `tongTienPhaiThu` → `tong_tien_phai_thu`, `duNoConLai` → `du_no_con_lai`, `hanThanhToan` → `han_thanh_toan`), không ghép chuỗi từ đầu vào. Sau khóa đã chọn luôn thêm `ky_tinh_phi DESC, ma_can_ho ASC` (bỏ khóa trùng với khóa đã chọn); cặp này là duy nhất nên phân trang ổn định. Không có `sort` thì thứ tự giống hệt 0024.
- **AC-5**: `GET /api/v1/billing-notices/summary?kyTinhPhi&maToaNha&q&trangThaiPhatHanh&trangThaiThanhToan&cuaToi`, `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})`, cùng phạm vi, cùng kiểm 400 (không có `page`, `size`, `sort`) và cùng nghĩa lọc với AC-1 đến AC-3. Trả 200 `"Tổng hợp thông báo phí thành công"`, `TongHopThongBaoPhi { soThongBao: long, tongPhaiThu, tongDaThu, tongDuNo }` (tiền số nguyên đồng, không có dòng nào thì 0) bằng một câu SQL. Tập căn rỗng thì trả bốn số 0 mà không truy vấn.
- **AC-6**: Nợ đọng đúng biên, với `Clock` cố định trong test: hạn `2026-05-15`, `homNay = 2026-05-15` thì không nợ đọng, `homNay = 2026-05-16` thì nợ đọng với `soNgayQuaHan = 1`; bản nháp quá hạn không bao giờ nợ đọng; `du_no_con_lai = 0` không bao giờ nợ đọng; `'Gửi thông báo thất bại'` quá hạn còn dư nợ là nợ đọng. Không code nào ghi giá trị `'Nợ đọng'` vào cột `trang_thai_thanh_toan`.

*Chi tiết (API-UC04-05, mở rộng)*

- **AC-7**: `GET /api/v1/billing-notices/{billingNoticeId}?cuaToi`, `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})`. Chuẩn hóa mã và 404 `NOT_FOUND` như 0024 AC-16; thêm 404 khi thông báo không xem được với người gọi (cư dân: căn không thuộc `phamVi.maCanHo`, hoặc thông báo là bản nháp). Mọi 404 dùng chung `ThongBaoPhiLoi.khongThay()` của 0024, nên ngoài phạm vi và không tồn tại trả cùng một response. `cuaToi` sai thì 400 như AC-2. `ThongBaoPhiChiTiet` giữ mọi trường của 0024 AC-16 và thêm `soTienDaThu`, `duNoConLai`, `ngayPhatHanh` (`LocalDate`, `nullable`), `soNgayQuaHan` (`nullable`), `lichSuNop: GiaoDichDaNop[]` (không bao giờ `null`); `trangThaiThanhToan` là trạng thái hiển thị.
- **AC-8**: `GiaoDichDaNop { maGiaoDich, thoiGianGiaoDich, soTien, phuongThucThanhToan, trangThaiGiaoDich, ketQuaDoiSoat?, maCuDan?, hoTenNguoiNop? }` đọc từ `giao_dich_thanh_toan` có `ma_thong_bao_phi` bằng mã này, sắp `thoi_gian_giao_dich ASC, ma_giao_dich ASC`, bằng một câu SQL trong `ThongBaoPhiQuery`. Người gọi nhân viên thấy mọi giao dịch, đủ trường; `hoTenNguoiNop` lấy theo lô một lần qua `CuTruDinhDanhService.chiTietCuDanTheoMa` (lấy `.hoTen()`; mã không có trong kết quả thì `null`). `soTien` là giá trị cột `so_tien_giao_dich`.
- **AC-9**: Người gọi cư dân nhận chi tiết với `hoTenKeToan = null`, mọi `doan[].maBanGhi = null`, và `lichSuNop` chỉ gồm giao dịch `'Thành công'` và `'Đang xác minh'`, mỗi phần tử có `ketQuaDoiSoat`, `maCuDan`, `hoTenNguoiNop` bằng `null`. Dòng chi tiết (kể cả `ghiChu`, vì ghi chú do lần tính phí sinh ra để báo thiếu chỉ số, không phải ghi chú nội bộ), đoạn tiêu thụ, `tinhLuc`, `coGhiChu` và các con số tiền giữ nguyên; `soTienDaThu`, `duNoConLai` lấy từ cột, không cộng lại từ các giao dịch đang hiện. Cư dân thấy mọi kỳ đã phát hành của căn đang ở, kể cả kỳ trước khi mình chuyển đến.

*Phạm vi cư dân và người hai vai trò*

- **AC-10**: Người gọi cư dân trên AC-1 và AC-5: cùng bộ tham số và cùng kiểm 400; điều kiện lọc giao với phạm vi cư dân, nên `trangThaiPhatHanh=Bản nháp` hay `maToaNha` của tòa không có căn của mình cho trang rỗng (hoặc bốn số 0), không 403. Cư dân không có căn đang cư trú hôm nay (`phamVi.maCanHo` rỗng) nhận trang rỗng mà không truy vấn. Cư dân `0900000007` (`A-0201`) không bao giờ thấy thông báo của `A-0101`, và không thấy bản nháp của `A-0201`.
- **AC-11**: Seed `0900000006` (`BAN_QUAN_TRI` và `CU_DAN`) không gửi `cuaToi` thì ở góc nhìn nhân viên: thấy mọi tòa, thấy bản nháp, chi tiết có đủ trường của AC-8. Cùng người đó gửi `cuaToi=true` thì ở góc nhìn cư dân: chỉ thấy thông báo đã phát hành của `A-0101`, chi tiết theo AC-9, chi tiết của `A-0201` trả 404. Kế toán `0900000004` (không có `CU_DAN`) gửi `cuaToi=true` nhận trang rỗng, số tổng 0, chi tiết 404.

*Dữ liệu mẫu và hợp đồng*

- **AC-12**: `R__seed_09_thong_bao_phi.sql` (chạy sau `R__seed_08`, chạy lại an toàn bằng `WHERE NOT EXISTS` theo `(ma_can_ho, ky_tinh_phi)` cho thông báo và theo `ma_tham_chieu_hoa_don` cho giao dịch) chèn bốn thông báo do kế toán `0900000004` lập (`ma_ke_toan` tra từ số điện thoại qua `nguoi_dung_he_thong` và `ke_toan`, như `R__seed_08`). Mỗi thông báo một dòng `chi_tiet_khoan_phi` `PHI_QUAN_LY` (`thu_tu` 1, `bac` null, `ten_khoan_muc` `'Phí quản lý'`, số lượng `75.50`, đơn giá 8000, thành tiền 604000, `ghi_chu` null, `ma_bieu_phi` của bản `'Phí quản lý'` hiệu lực `2026-01-01`), chèn khi chưa có dòng cùng `(ma_thong_bao_phi, thu_tu)`. `tong_tien_phai_thu = 604000`; `tinh_luc` là `2026-04-01 08:00+07` cho kỳ `2026-03` và `2026-05-01 08:00+07` cho kỳ `2026-04`:
  1. `A-0101` kỳ `2026-03`: `'Đã phát hành'`, phát hành `2026-04-01`, hạn `2026-04-15`; một giao dịch `'Thành công'` 604000 `'Tiền mặt'` lúc `2026-04-10 09:00+07`, `'Khớp'`, kế toán đối soát `0900000004`. Cột: đã thu 604000, dư nợ 0, `'Đã thanh toán'`.
  2. `A-0101` kỳ `2026-04`: `'Đã phát hành'`, phát hành `2026-05-01`, hạn `2026-05-15`; một giao dịch `'Thất bại'` 604000 `'Chuyển khoản'` lúc `2026-05-05 20:00+07` (`'Chờ đối soát'`) và một giao dịch `'Thành công'` 300000 `'Tiền mặt'` lúc `2026-05-10 09:00+07`, `'Khớp'`. Cột: đã thu 300000, dư nợ 304000, `'Đã thanh toán một phần'` (hiện là nợ đọng).
  3. `A-0201` kỳ `2026-03`: `'Gửi thông báo thất bại'`, phát hành `2026-04-01`, hạn `2026-04-15`; một giao dịch `'Đang xác minh'` 604000 `'Chuyển khoản'` lúc `2026-04-20 20:00+07` (`'Chờ đối soát'`). Cột: đã thu 0, dư nợ 604000, `'Chưa thanh toán'` (hiện là nợ đọng).
  4. `A-0201` kỳ `2026-04`: `'Bản nháp'`, `ngay_phat_hanh` null, hạn `2026-05-15`, không giao dịch. Cột: đã thu 0, dư nợ 604000, `'Chưa thanh toán'`.

  Giao dịch: `ma_giao_dich` theo sequence; `ma_cu_dan` tra từ số điện thoại (người nộp ở `A-0101` là `0900000006`, ở `A-0201` là `0900000007`); `ma_tham_chieu_hoa_don` là `SEED-GD-001` đến `SEED-GD-005` theo đúng thứ tự liệt kê ở trên. Dòng `'Khớp'` có `ma_ke_toan_doi_soat` là kế toán `0900000004` và `thoi_gian_doi_soat` bằng thời gian giao dịch cộng 1 giờ; dòng `'Chờ đối soát'` để hai cột này null. Ở mọi thông báo, `so_tien_da_thu` bằng tổng giao dịch `'Thành công'` và `du_no_con_lai = tong_tien_phai_thu - so_tien_da_thu`. Test seed (`SeedTestcontainersConfiguration`) kiểm bất biến này và vẫn chạy được tính phí kỳ `2026-06` của 0024.
- **AC-13**: Mỗi handler đúng một `@ChoPhep`; `PhanQuyenCoverageTest` xanh. `mvnw verify` sinh lại `docs/api/openapi.json` với trường mới (trường `nullable` có `@Schema(nullable = true)`), `pnpm gen:api` cập nhật kiểu. Thao tác đọc không ghi nhật ký kiểm toán.

*Giao diện*

- **AC-14**: `muc-chuc-nang.ts`: dòng `/thong-bao-phi` có `vaiTro` `["KE_TOAN", "BAN_QUAN_TRI"]`, `moTa` `"Tra cứu thông báo phí và công nợ"`; dòng mới `/thong-bao-phi/tinh-phi` nhãn `"Tính phí kỳ"`, `vaiTro` `["KE_TOAN"]`, icon `Calculator`, `moTa` `"Kiểm tra dữ liệu và tính thông báo phí của một kỳ"`; dòng `/phi-cua-toi` bật `sanSang`, icon `Wallet` (thêm import lucide), `moTa` `"Thông báo phí và dư nợ của căn hộ"`. Chặn trang và mục đang chọn trên thanh bên theo `href` dài nhất khớp (`mucCuaDuongDan`): `/thong-bao-phi/tinh-phi` thuộc dòng chỉ `KE_TOAN` và chỉ mục "Tính phí kỳ" được tô sáng; `/thong-bao-phi/TBP…` thuộc dòng `/thong-bao-phi`. BQT vào `/thong-bao-phi/tinh-phi` bị chặn trang như mọi trang không có quyền (0006). Cập nhật `menu.test.ts` và `tong-quan-view.test.tsx` cho số mục sẵn sàng mới.
- **AC-15**: Trang `/thong-bao-phi` (tra cứu) không còn gọi `GET .../calculate/check` và không có hộp thoại tính phí. Bộ lọc nằm trên URL (`ky`, `trangThaiPhatHanh`, `trangThaiThanhToan`, `toa`, `q`, cùng `page`, `size`, `sort`): ô kỳ (`month`, để trống là mọi kỳ, giữ cách xử lý trình duyệt không hỗ trợ `month` của 0024 AC-22), hai ô chọn trạng thái có lựa chọn `"Tất cả"`, ô chọn tòa từ `GET /buildings`, ô tìm mã căn (gửi sau khi ngừng gõ 300 ms). Dải số tổng trên bảng đọc `GET .../summary`: `"{soThongBao} thông báo · Phải thu … · Đã thu … · Dư nợ …"`. Bảng `Mã | Căn hộ | Tòa | Kỳ | Tổng tiền | Đã thu | Dư nợ | Hạn thanh toán | Phát hành | Thanh toán | Ghi chú`, sắp được các cột của AC-4 (URL không có `sort` thì không gửi, để server dùng mặc định); ô Thanh toán của thông báo nợ đọng hiện chữ `"Nợ đọng · quá {soNgayQuaHan} ngày"` (không chỉ dùng màu). Mã là link tới chi tiết. Người có `KE_TOAN` thấy nút link `"Tính phí kỳ"` tới `/thong-bao-phi/tinh-phi`; BQT không thấy. Rỗng: `"Không có thông báo phí phù hợp"`.
- **AC-16**: Trang `/thong-bao-phi/tinh-phi` là trang kỳ của 0024 AC-22 chuyển nguyên sang URL mới (ô kỳ, khối kiểm tra dữ liệu, hộp thoại tính phí, bảng thông báo của kỳ), có link quay về `/thong-bao-phi`. Hành vi và test của 0024 giữ nguyên, chỉ đổi đường dẫn.
- **AC-17**: Trang `/thong-bao-phi/[maThongBaoPhi]` (KE_TOAN, BQT) thêm vào thông tin chung: ngày phát hành, đã thu, dư nợ, và `"Quá hạn {soNgayQuaHan} ngày"` khi nợ đọng; thêm mục `"Lịch sử nộp"` là bảng `Mã giao dịch | Thời gian | Số tiền | Phương thức | Trạng thái | Đối soát | Người nộp`, rỗng hiện `"Chưa có giao dịch nộp tiền"`. Đang tải là `Skeleton`; 404 giữ câu `"Không tìm thấy thông báo phí"` của 0024 AC-23.
- **AC-18**: Trang `/phi-cua-toi` (CU_DAN) đọc `GET /billing-notices` và `GET .../summary`, luôn gửi `cuaToi=true` (để người có thêm vai trò nhân viên vẫn chỉ thấy phí của mình): bộ lọc kỳ và trạng thái thanh toán trên URL; dải `"Còn nợ {tongDuNo}"`; bảng `Căn hộ | Kỳ | Tổng tiền | Đã thu | Dư nợ | Hạn thanh toán | Thanh toán` có cách hiện nợ đọng như AC-15, mã căn và kỳ là link tới `/phi-cua-toi/[maThongBaoPhi]`. Hồ sơ (`phamVi.maCanHo` của spec 0004) rỗng thì hiện `"Bạn chưa có căn hộ đang cư trú"` và không gọi API; có căn nhưng không có thông báo thì `"Chưa có thông báo phí nào"`.
- **AC-19**: Trang `/phi-cua-toi/[maThongBaoPhi]` gọi chi tiết với `cuaToi=true` và dùng chung component chi tiết với AC-17 ở chế độ cư dân. Chế độ do trang truyền vào component (prop theo đường dẫn), không suy ra từ trường `null`. Chế độ cư dân: không hiện người tính, không hiện mã bản ghi trong đoạn tiêu thụ, bảng lịch sử nộp chỉ có `Mã giao dịch | Thời gian | Số tiền | Phương thức | Trạng thái`. 404 hiện `"Không tìm thấy thông báo phí"`.
- **AC-20**: Mọi trang mới hoặc sửa có `Skeleton` khi tải, `QueryErrorState` có nút Thử lại, lỗi 400 của bộ lọc gắn với ô tương ứng qua `aria-describedby`, đạt WCAG AA (bàn phím, focus nhìn thấy, ô có nhãn, đủ tương phản; trạng thái không chỉ truyền bằng màu).

## Decision

**Chosen option**: Option 1: làm dày tại chỗ hai endpoint của 0024 trong package `thongbaophi`, thêm endpoint số tổng, suy ra nợ đọng trong SQL theo `:homNay`, và cho cư dân dùng chung endpoint với phạm vi căn mình.

Một đường đọc duy nhất (`TraCuuThongBaoPhiService` cùng `ThongBaoPhiQuery`) phục vụ ba vai trò; vai trò chỉ quyết định tập căn, điều kiện bản nháp và các trường bị đặt `null`.

**Các quyết định nhỏ đã chốt khi viết** (lựa chọn, lý do, phương án thua):
- Tham số `cuaToi` cho người hai vai trò: BQT đang ở trong khu vẫn xem được phí của chính căn mình trên `/phi-cua-toi`, còn luật hợp vai trò của 0006 giữ nguyên khi không gửi tham số. Thua: ẩn `/phi-cua-toi` với người có vai trò nhân viên (cần thêm luật loại trừ vào ma trận, và người đó mất góc nhìn cư dân).
- Bộ lọc trạng thái nhận giá trị tiếng Việt lặp lại được, như `trangThaiHoSo` của 0015: một quy ước cho mọi danh sách. Thua: mã hằng viết hoa (`NO_DONG`), phải ánh xạ hai chiều.
- `q` khớp bằng `position` trên mã viết hoa: không phải thoát `%`, `_`. Thua: `ILIKE` kèm thoát ký tự.
- Khóa phụ khi sắp là `ky_tinh_phi DESC, ma_can_ho ASC`: cặp duy nhất (`uq_tbp_canho_kytinhphi`) và giữ thứ tự mặc định của 0024. Thua: `ma_thong_bao_phi`, làm đổi thứ tự mặc định.
- Nhân viên thấy `maCuDan` và họ tên người nộp, cư dân không: kế toán cần biết ai nộp để đối soát; cư dân mới không được thấy người ở trước. Thua: ẩn với mọi người, kế toán phải tra chéo.
- Cư dân không thấy `ketQuaDoiSoat`: đó là bước nội bộ của kế toán; `trangThaiGiaoDich` đã đủ cho cư dân. Thua: hiện cả hai, dễ gây hỏi đáp.
- Chọn tòa trên trang tra cứu đọc `GET /buildings` sẵn có (KE_TOAN, BQT đều được gọi): không thêm endpoint. Thua: ô nhập chữ tự do.
- Đọc giao dịch đặt trong `ThongBaoPhiQuery` của `thongbaophi`, vì hiện không phân hệ nào sở hữu `giao_dich_thanh_toan`. Khi tính năng 30 dựng phân hệ thanh toán, đọc này chuyển sang service công khai của phân hệ đó.
- Không thêm index: lọc nợ đọng chạy trên `idx_thong_bao_phi_ky`, `idx_tbp_trangthai` và vài nghìn dòng mỗi năm. Thua: index một phần theo hạn, chưa có số đo nào cần.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

Không có migration. Tính năng đọc bảng sẵn có; seed mới `R__seed_09_thong_bao_phi.sql` (AC-12).

| Bảng | Khóa | Cột tính năng này đọc | Ghi chú |
|---|---|---|---|
| `thong_bao_phi` (`V3`, `V27`) | PK `ma_thong_bao_phi`; UNIQUE `(ma_can_ho, ky_tinh_phi)` | `so_tien_da_thu`, `du_no_con_lai`, `ngay_phat_hanh`, `han_thanh_toan`, `trang_thai_phat_hanh`, `trang_thai_thanh_toan`, cùng các cột của 0024 | Cột `trang_thai_thanh_toan` chỉ mang `'Chưa thanh toán'`, `'Đã thanh toán một phần'`, `'Đã thanh toán'`; `'Nợ đọng'` chỉ là giá trị hiển thị |
| `chi_tiet_khoan_phi`, `doan_tinh_phi` | như 0024 | như 0024 | không đổi |
| `giao_dich_thanh_toan` (`V5`) | PK `ma_giao_dich`; FK `ma_thong_bao_phi` (index `idx_gdt_tbp`), FK `ma_cu_dan` | `ma_giao_dich`, `thoi_gian_giao_dich`, `so_tien_giao_dich`, `phuong_thuc_thanh_toan`, `trang_thai_giao_dich`, `ket_qua_doi_soat`, `ma_cu_dan` | Tính năng này chỉ đọc; tính năng 30 ghi |

Quan hệ: `can_ho` 1:N `thong_bao_phi`; `thong_bao_phi` 1:N `chi_tiet_khoan_phi`, 1:N `doan_tinh_phi`, 1:N `giao_dich_thanh_toan`; `cu_dan` 1:N `giao_dich_thanh_toan`.

### State transitions

Không thêm chuyển trạng thái ghi. Trạng thái thanh toán hiển thị là hàm của dữ liệu và `homNay`:

```
cột 'Chưa thanh toán' | 'Đã thanh toán một phần'
   ── đã phát hành rộng, dư nợ > 0, hạn < homNay ──▶ hiện 'Nợ đọng'
   ── ngược lại ──▶ hiện đúng giá trị cột
cột 'Đã thanh toán' (dư nợ 0) ──▶ hiện 'Đã thanh toán'
```

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/billing-notices` | GET | `kyTinhPhi?`, `maToaNha?`, `q?`, `trangThaiPhatHanh?[]`, `trangThaiThanhToan?[]`, `cuaToi?`, `page?`, `size?`, `sort?` | `PageResponse<ThongBaoPhiTomTat>` (thêm `soTienDaThu`, `duNoConLai`, `soNgayQuaHan?`) | `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})` | 400 `VALIDATION_FAILED`, 401, 403 |
| `/api/v1/billing-notices/summary` | GET | như trên, trừ `page`, `size`, `sort` | `TongHopThongBaoPhi { soThongBao, tongPhaiThu, tongDaThu, tongDuNo }` | `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})` | 400, 401, 403 |
| `/api/v1/billing-notices/{billingNoticeId}` | GET | mã `TBP` + 8 số, `cuaToi?` | `ThongBaoPhiChiTiet` (thêm `soTienDaThu`, `duNoConLai`, `ngayPhatHanh?`, `soNgayQuaHan?`, `lichSuNop[]`) | `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})` | 401, 403, 404 `NOT_FOUND` |

Không có mã lỗi riêng mới.

### Value sourcing

| Action | Value produced / displayed | Source |
|---|---|---|
| Mọi đọc | `homNay` | bean `Clock` (`app.timezone`), tham số `:homNay` |
| Mọi đọc | góc nhìn nhân viên hay cư dân | `PhamViTruyCap.vaiTro` cùng tham số `cuaToi` |
| Mọi đọc | tập căn xem được | nhân viên: `maCanHoThuocBoLoc(phamVi.maToaNha, maToaNha, null)`; cư dân: `phamVi.maCanHo` lọc theo tòa qua `ViTriLapService.toaNhaCuaCanHo` |
| Danh sách, chi tiết | `soTienDaThu`, `duNoConLai`, `tongTienPhaiThu` | cột `so_tien_da_thu`, `du_no_con_lai`, `tong_tien_phai_thu` |
| Danh sách, chi tiết | `trangThaiThanhToan` | suy ra: biểu thức nợ đọng trên `trang_thai_phat_hanh`, `du_no_con_lai`, `han_thanh_toan`, `:homNay`; ngược lại cột `trang_thai_thanh_toan` |
| Danh sách, chi tiết | `soNgayQuaHan` | `:homNay - han_thanh_toan` khi nợ đọng, ngược lại `null` |
| Danh sách | `maToaNha` | `ViTriLapService.toaNhaCuaCanHo` (như 0024) |
| Số tổng | `soThongBao`, `tongPhaiThu`, `tongDaThu`, `tongDuNo` | `count(*)`, `SUM` của ba cột tiền trên cùng điều kiện với danh sách; `COALESCE(..., 0)` |
| Chi tiết | `ngayPhatHanh` | cột `ngay_phat_hanh` |
| Chi tiết | `lichSuNop[*]` | `giao_dich_thanh_toan` theo `ma_thong_bao_phi` |
| Chi tiết | `hoTenNguoiNop` | `CuTruDinhDanhService.chiTietCuDanTheoMa(maCuDan)` theo lô; cư dân nhận `null` |
| Chi tiết | `hoTenKeToan` | `CuTruDinhDanhService.hoTenKeToanTheoMa` (như 0024); cư dân nhận `null` |
| Trang cư dân | căn đang ở (để chọn câu rỗng) | `phamVi.maCanHo` của `GET /me` (spec 0004 AC-8) |
| Trang tra cứu | danh sách tòa cho ô chọn | `GET /api/v1/buildings` |

### Key invariants

- Không code nào ghi `'Nợ đọng'` vào `trang_thai_thanh_toan`; tính năng 30 chỉ ghi ba giá trị còn lại.
- Biểu thức nợ đọng chỉ có một bản trong SQL, dùng chung cho lọc, đếm, cộng và cột trả về.
- Người gọi cư dân không bao giờ nhận bản nháp, thông báo của căn mình không ở, tên kế toán, mã bản ghi chỉ số, kết quả đối soát hay danh tính người nộp.
- `so_tien_da_thu` bằng tổng giao dịch `'Thành công'` của thông báo và `du_no_con_lai = tong_tien_phai_thu - so_tien_da_thu` (seed giữ đúng; tính năng 30 giữ tiếp).
- Thông báo ngoài phạm vi trả 404 giống hệt thông báo không tồn tại.

### Security model

- `KE_TOAN`, `BAN_QUAN_TRI`: mọi tòa (`TOAN_KHU`), mọi trạng thái phát hành, chỉ đọc. Không ai ngoài `KE_TOAN` gọi được `.../calculate` (không đổi).
- `CU_DAN` (không kèm vai trò nhân viên, hoặc gửi `cuaToi=true`): chỉ căn đang cư trú `'Hợp lệ'` hôm nay, chỉ thông báo đã phát hành rộng, các trường nội bộ đặt `null` (AC-9). Cư dân chuyển đi thì mất quyền xem căn cũ.
- Vai trò khác: 403 `FORBIDDEN`.
- Dữ liệu cá nhân: họ tên và mã người nộp chỉ trả cho nhân viên. Không có phạm vi tuân thủ riêng (không xử lý thẻ hay cổng thanh toán).

### Configuration required

Không có biến môi trường hay cấu hình mới.

### Critical test scenarios

- Happy path (integration, seed): kế toán lọc `trangThaiThanhToan=Nợ đọng` nhận đúng thông báo 2 và 3 của seed, `totalItems` 2, `summary.tongDuNo` 908000, verifies **AC-1**, **AC-3**, **AC-5**, **AC-12**
- Biên nợ đọng với `Clock` cố định (hạn đúng ngày, ngày sau hạn, bản nháp quá hạn, dư nợ 0, gửi thất bại), verifies **AC-6**
- Lọc `'Chưa thanh toán'` không lẫn thông báo nợ đọng; `totalItems` khớp số dòng ở mọi tổ hợp bộ lọc, verifies **AC-3**
- Sắp theo `duNoConLai,desc` qua hai trang không lặp, không mất dòng, verifies **AC-4**
- 400 với nhiều tham số sai, đúng thứ tự `errors`, verifies **AC-2**
- Chi tiết thông báo 2 với kế toán: hai giao dịch theo thời gian (kể cả `'Thất bại'`), có `hoTenNguoiNop`; với `0900000006` (BQT kèm cư dân) cũng đủ trường, và danh sách của người này có bản nháp của `A-0201`; cùng người đó với `cuaToi=true` chỉ thấy hai thông báo đã phát hành của `A-0101`; kế toán với `cuaToi=true` nhận trang rỗng, verifies **AC-8**, **AC-11**
- Cư dân `0900000007`: danh sách chỉ có thông báo 3; chi tiết thông báo 3 có một giao dịch `'Đang xác minh'` không người nộp, không đối soát; chi tiết thông báo 4 (bản nháp) và thông báo của `A-0101` trả 404; `trangThaiPhatHanh=Bản nháp` cho trang rỗng, verifies **AC-7**, **AC-9**, **AC-10**
- Cư dân không có căn đang ở nhận trang rỗng và số tổng 0, verifies **AC-10**
- Phân quyền: BQL, kỹ thuật, bảo vệ nhận 403 ở cả ba endpoint; BQT gọi `.../calculate` nhận 403, verifies **AC-1**, **AC-5**, **AC-7**, **AC-13**
- Frontend (Vitest): BQT trên `/thong-bao-phi` không gọi check, không thấy nút tính phí; bộ lọc ghi lên URL; nhãn nợ đọng có chữ; `/phi-cua-toi` hiện đúng hai câu rỗng; chi tiết chế độ cư dân ẩn cột đối soát và người nộp, verifies **AC-14**, **AC-15**, **AC-17**, **AC-18**, **AC-19**, **AC-20**

## Build plan

Theo Tracer Bullet: lát đầu chạy thật từ SQL tới giao diện cho kế toán và BQT, các lát sau làm dày (số tổng, lịch sử nộp, cư dân).

**Backend**

1. **Đường mỏng.** Mở `@ChoPhep({KE_TOAN, BAN_QUAN_TRI, CU_DAN})` trên danh sách và chi tiết (cư dân tạm thời trả trang rỗng hoặc 404 cho tới bước 3); viết biểu thức nợ đọng một lần trong `ThongBaoPhiQuery` với `:homNay` từ `Clock`; thêm `soTienDaThu`, `duNoConLai`, `soNgayQuaHan`, trạng thái hiển thị vào `ThongBaoPhiTomTat` và `ThongBaoPhiChiTiet` (thêm `ngayPhatHanh`); bộ lọc `maToaNha`, `q`, hai trục trạng thái, `sort`, kiểm 400. Integration test biên nợ đọng với `Clock` cố định. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-6**
2. **Số tổng, lịch sử nộp, seed.** `GET /billing-notices/summary` và `TongHopThongBaoPhi`; `lichSuNop` cùng họ tên người nộp theo lô; `R__seed_09_thong_bao_phi.sql` và test seed kiểm bất biến tiền. Satisfies **AC-5**, **AC-7**, **AC-8**, **AC-12**
3. **Phạm vi cư dân.** Phân nhánh góc nhìn nhân viên và cư dân trong `TraCuuThongBaoPhiService` theo vai trò và `cuaToi` (tập căn, điều kiện bản nháp, đặt `null` các trường nội bộ, lọc giao dịch); test người hai vai trò có và không có `cuaToi`. Satisfies **AC-9**, **AC-10**, **AC-11**
4. **Đóng backend.** `PhanQuyenCoverageTest`, sinh lại `openapi.json`, rồi `/check verify` phần backend. Satisfies **AC-13**

**Frontend**

5. **Tách trang và tra cứu.** Chuyển view kỳ của 0024 sang `/thong-bao-phi/tinh-phi` (giữ test, đổi đường dẫn); trang `/thong-bao-phi` mới với bộ lọc trên URL, dải số tổng, bảng sắp được; cập nhật `muc-chuc-nang.ts`. Satisfies **AC-14**, **AC-15**, **AC-16**
6. **Chi tiết và trang cư dân.** Thêm dư nợ, quá hạn, lịch sử nộp vào chi tiết với chế độ nhân viên và cư dân; trang `/phi-cua-toi` và `/phi-cua-toi/[maThongBaoPhi]`; trạng thái tải, lỗi, rỗng, WCAG AA. Rồi `/check verify` toàn tính năng. Satisfies **AC-17**, **AC-18**, **AC-19**, **AC-20**

## Consequences

**Positive**:
- Nợ đọng luôn đúng theo ngày, không job, không độ trễ, không lệch giữa cột và thực tế.
- Một đường đọc cho ba vai trò: luật phạm vi nằm ở một chỗ, test một lần.
- Tính năng 30 chỉ cần ghi giao dịch và cập nhật hai cột tiền cùng ba giá trị trạng thái; danh sách, số tổng và chi tiết tự đúng.

**Negative / tradeoffs**:
- Lọc theo nợ đọng không dùng được index trên cột trạng thái; ổn ở quy mô một khu, cần đo lại nếu dữ liệu lên hàng trăm nghìn dòng.
- Cột `trang_thai_thanh_toan` và `CHECK` của nó vẫn cho phép `'Nợ đọng'`; chỉ có quy ước giữ cho cột không mang giá trị đó. Báo cáo đọc thẳng bảng (UC12) phải dùng cùng biểu thức.
- Cư dân mới thấy nợ kỳ cũ của căn (do người trước để lại) mà không biết ai nộp; đó là chủ ý nhưng có thể gây thắc mắc.
- Seed có ngày cố định, nên trên bản demo mọi thông báo đã phát hành đều quá hạn; muốn thấy thông báo đã phát hành còn trong hạn phải chờ tính năng 29.
- `GET /billing-notices` lệch tài liệu môn học: thêm `CU_DAN`; chi tiết thêm `BAN_QUAN_TRI`.

**Neutral**:
- `/thong-bao-phi` đổi nghĩa từ "trang kỳ" sang "trang tra cứu"; link cũ có `?ky=` vẫn mở trang tra cứu lọc theo kỳ đó.
- Đọc `giao_dich_thanh_toan` tạm nằm trong `thongbaophi` cho tới khi có phân hệ thanh toán.

## Follow-up

- [ ] Tính năng 29: đổi `'Bản nháp'` sang `'Đã phát hành'` phải ghi `ngay_phat_hanh`; cư dân thấy thông báo ngay khi trạng thái khác `'Bản nháp'`.
- [ ] Tính năng 30: không bao giờ ghi `'Nợ đọng'` vào `trang_thai_thanh_toan`; giữ bất biến `so_tien_da_thu` bằng tổng giao dịch `'Thành công'`; khi dựng phân hệ thanh toán, chuyển câu đọc `lichSuNop` sang service công khai của phân hệ đó.
- [ ] UC12 Báo cáo công nợ (đang hoãn): dùng lại biểu thức nợ đọng của spec này, không tự định nghĩa lại.
- [ ] `/sync`: ghi vào `AGENTS.md` (hoặc một `thongbaophi/AGENTS.md`) quy ước "nợ đọng suy ra lúc đọc từ `:homNay`, không lưu".
