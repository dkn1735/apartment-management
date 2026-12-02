# 0027. Thu tiền mặt, đối soát & gạch nợ: phiếu PT nhiều dòng chờ đối soát, phân loại từng giao dịch theo dư nợ, xác nhận dưới khóa thông báo, số đã thu luôn tính lại từ tổng giao dịch thành công

**Date**: 2026-12-02
**Status**: In Progress

## Summary

Spec này cho kế toán thu tiền mặt tại quầy rồi gạch nợ qua ba bước. Bước một, kế toán lập một phiếu thu số `PT` cho một căn, gồm một hay nhiều kỳ, mỗi kỳ một giao dịch ở trạng thái chờ; tiền thừa bị chặn ngay ở quầy. Bước hai, kế toán chạy đối soát để hệ thống so từng giao dịch với dư nợ của thông báo và xếp vào Khớp, Chênh lệch hoặc Không tìm thấy hóa đơn. Bước ba, kế toán xác nhận từng giao dịch (Chênh lệch phải có ghi chú); lúc đó hệ thống khóa thông báo, kiểm lại, rồi tính lại số đã thu bằng tổng các giao dịch thành công, nên xác nhận hai lần hay đồng thời không bao giờ gạch nợ hai lần. Phiếu sai thì hủy kèm lý do, kể cả sau khi đã gạch (dư nợ tăng lại). Bảng `giao_dich_thanh_toan` để sẵn chỗ cho giao dịch trực tuyến của UC05.

## Requirements

**User stories**:
- Là kế toán, tôi muốn lập một phiếu thu tiền mặt cho nhiều kỳ còn nợ của một căn trong một lần, để cư dân nộp một lần tại quầy và nhận một số phiếu.
- Là kế toán, tôi muốn chạy đối soát để biết giao dịch nào khớp dư nợ, giao dịch nào lệch, giao dịch nào không gắn được với thông báo nào, trước khi gạch nợ.
- Là kế toán, tôi muốn xác nhận từng giao dịch để số đã thu và dư nợ cập nhật đúng, và hủy được phiếu lập sai kèm lý do.
- Là cư dân, tôi muốn thấy khoản vừa nộp trong lịch sử nộp của thông báo, với trạng thái đang xác minh hoặc thành công.

**Thuật ngữ** (dùng lại `homNay`, `bayGio` theo `Clock` và `app.timezone` của 0024; *Đã phát hành rộng* của 0025 là `trang_thai_phat_hanh IN ('Đã phát hành', 'Gửi thông báo thất bại')`):
- *Phiếu thu*: tập giao dịch tiền mặt cùng `ma_tham_chieu_hoa_don` dạng `PT` + 8 số. Cùng căn, cùng người nộp, cùng người thu, cùng lúc thu. Trong API, `soPhieu` bằng `ma_tham_chieu_hoa_don` khi phương thức là `'Tiền mặt'`, ngược lại `null`; `thamChieu` luôn bằng `ma_tham_chieu_hoa_don` (tham chiếu chuyển khoản hay cổng).
- *Thông báo thu được*: thông báo Đã phát hành rộng có `tong_tien_phai_thu > 0`.
- *Giao dịch chờ*: `trang_thai_giao_dich = 'Đang xác minh'`, mọi phương thức.
- *Số đang chờ* của một thông báo: tổng `so_tien_giao_dich` của các giao dịch chờ của nó.
- *Có thể thu* của một thông báo: `du_no_con_lai` trừ số đang chờ (không âm vì luật AC-4).
- *Phân loại* một giao dịch chờ (một hàm dùng chung cho chạy đối soát và xác nhận): `'Không tìm thấy hóa đơn'` khi `ma_thong_bao_phi` null hoặc thông báo không thu được; ngược lại `'Khớp'` khi `so_tien_giao_dich = du_no_con_lai`, còn lại `'Chênh lệch'`.
- *Số đã thu đúng* của một thông báo: tổng `so_tien_giao_dich` của các giao dịch `'Thành công'` của nó (0 nếu không có).
- *Trạng thái thanh toán theo số*, xét theo đúng thứ tự này, điều kiện đầu tiên đúng thì dừng: số đã thu bằng `tong_tien_phai_thu` thì `'Đã thanh toán'`; số đã thu lớn hơn 0 thì `'Đã thanh toán một phần'`; còn lại `'Chưa thanh toán'`. Không bao giờ ghi `'Nợ đọng'` (0025 suy ra lúc đọc).

**Acceptance criteria**:

*Lập phiếu thu (API-UC04-07)*

- **AC-1**: `POST /api/v1/payments/cash-collection`, `@ChoPhep(KE_TOAN)`, body `{ khoaYeuCau: UUID, maCanHo: string, maCuDan: string, dong: [{ maThongBaoPhi: string, soTien: number }] }`. Thành công trả 201 `"Ghi nhận thu tiền mặt tại quầy thành công"` với `PhieuThu` (AC-14). Trong một transaction, theo thứ tự ở *Thứ tự lập phiếu* (Decision): sinh một `soPhieu` từ `seq_phieu_thu` chỉ sau khi qua mọi kiểm tra (số bị bỏ do lỗi không quay lại nên dãy `PT` có thể hở, chấp nhận), chèn mỗi dòng một giao dịch `'Tiền mặt'`, `'Đang xác minh'`, `'Chờ đối soát'`, `thoi_gian_giao_dich = bayGio`, `ma_ke_toan_thu` là mã kế toán của người gọi, `ma_yeu_cau_thu = khoaYeuCau`, cùng `ma_cu_dan`. Người gọi có vai trò `KE_TOAN` mà không có dòng `ke_toan` thì 403 `FORBIDDEN` qua `ThanhToanLoi.khongCoQuyen()` (cùng response với `ThongBaoPhiLoi.khongCoQuyen()`), áp cho mọi thao tác ghi của tính năng.
- **AC-2**: Kiểm đầu vào, trả 400 `VALIDATION_FAILED` `"Dữ liệu không hợp lệ"` với một mục `errors` cho mỗi trường sai, theo thứ tự `khoaYeuCau`, `maCanHo`, `maCuDan`, `dong`, rồi `dong[i].maThongBaoPhi`, `dong[i].soTien` theo chỉ số tăng dần. Chuỗi đổi NFC và cắt khoảng trắng; mã chuẩn hóa như cách 0024 chuẩn hóa mã thông báo. `khoaYeuCau` thiếu hoặc không phải UUID; `maCanHo`, `maCuDan` rỗng; `dong` rỗng hoặc hơn 12 phần tử; `maThongBaoPhi` sai định dạng `TBP` + 8 số hoặc lặp trong cùng phiếu; `soTien` thiếu, không nguyên, nhỏ hơn 1 hoặc lớn hơn 999999999999.
- **AC-3**: Kiểm nghiệp vụ, đọc không khóa trước rồi kiểm lại dưới khóa (xem *Thứ tự lập phiếu*). Căn không tồn tại, hoặc một `maThongBaoPhi` không tồn tại: 404 `NOT_FOUND`. Thông báo thuộc căn khác `maCanHo`: 422 `THANHTOAN_KHAC_CAN_HO`. Thông báo là bản nháp, hoặc có `tong_tien_phai_thu = 0`: 422 `THANHTOAN_CHUA_PHAT_HANH`. `maCuDan` không nằm trong `CuTruService.maCuDanDangCuTru(maCanHo, homNay)`: 422 `THANHTOAN_NGUOI_NOP_KHONG_O_CAN`. Một lỗi là hủy cả phiếu, không chèn dòng nào.
- **AC-4**: Chặn nộp thừa: dòng nào có `soTien` lớn hơn *có thể thu* của thông báo (tính dưới khóa) thì 422 `THANHTOAN_VUOT_DU_NO`, `message` `"Số tiền vượt quá dư nợ còn có thể thu"`, kèm một mục `errors` `dong[i].soTien` cho mỗi dòng vượt với `message` nêu số có thể thu. Thông báo đã `'Đã thanh toán'` (có thể thu bằng 0) rơi vào luật này.
- **AC-5**: Gửi lại an toàn. Ngay sau kiểm đầu vào, service lấy `pg_advisory_xact_lock(hashtextextended(khoaYeuCau::text, 0))` (mẫu của `PhienDangNhapRepository`) rồi tra khóa, **trước** mọi kiểm tra của AC-3 và AC-4. `khoaYeuCau` đã có phiếu thì không chèn mới: nếu phiếu cũ cùng `maCanHo`, `maCuDan` và cùng tập `(maThongBaoPhi, soTien)` (so cả dòng đã `'Đã hủy'`) thì trả 200 với `PhieuThu` của phiếu cũ ở trạng thái hiện tại, `message` như AC-1, không ghi nhật ký lần hai; khác nội dung thì 409 `THANHTOAN_KHOA_TRUNG`. Hai request cùng khóa chạy đồng thời (kể cả khác tập thông báo) chỉ tạo đúng một phiếu, vì request sau chờ khóa rồi thấy phiếu của request trước. Không bắt lỗi UNIQUE để đọc lại (PostgreSQL đã hủy transaction); UNIQUE chỉ là lớp chặn cuối, đổi thành 409 qua `LoiCoSoDuLieu`.

*Chạy đối soát (API-UC04-08)*

- **AC-6**: `POST /api/v1/reconciliation/run`, `@ChoPhep(KE_TOAN)`, body tùy chọn `{ kyTinhPhi?, maToaNha?, soPhieu? }` (chuẩn hóa như AC-2; `kyTinhPhi` sai định dạng `YYYY-MM`, `soPhieu` sai định dạng `PT` + 8 số thì 400; `maToaNha` không tồn tại thì không có giao dịch nào khớp, không lỗi). Xét mọi giao dịch chờ khớp bộ lọc (`kyTinhPhi`, `maToaNha` lọc theo thông báo; giao dịch không có thông báo chỉ được xét khi không lọc hai trường này). Với mỗi giao dịch, ghi *phân loại* vào `ket_qua_doi_soat` và `phan_loai_luc = bayGio` (một giá trị `bayGio` lấy lúc bắt đầu, dùng cho mọi dòng và cho `chayLuc`). Giao dịch đã phân loại mà chưa xác nhận được phân loại lại theo dư nợ mới nhất. Lọc theo `soPhieu` thì phân loại lại mọi dòng chờ của phiếu đó. Chạy đối soát không khóa dòng thông báo: đọc dư nợ trong một câu SQL, rồi `UPDATE ... WHERE ma_giao_dich = :ma AND trang_thai_giao_dich = 'Đang xác minh'` (dòng vừa được xác nhận hoặc hủy song song thì bỏ qua, không tính vào số đếm); xác nhận luôn phân loại lại dưới khóa nên kết quả hơi cũ ở đây không gây hại. Trả 200 `"Khởi chạy đối soát thanh toán tự động thành công"` với `KetQuaChayDoiSoat { soGiaoDich, khop, chenhLech, khongTimThay, chayLuc }`. Không có giao dịch nào thì trả bốn số 0, vẫn 200.
- **AC-7**: Đối soát không đổi tiền: không cập nhật `thong_bao_phi`, không đổi `trang_thai_giao_dich`. Chạy hai lần liên tiếp mà không có gì đổi thì kết quả giống nhau.

*Xác nhận và gạch nợ (API-UC04-09)*

- **AC-8**: `PUT /api/v1/reconciliation/{transactionId}/confirm`, `@ChoPhep(KE_TOAN)`, body `{ ketQuaDaXem: 'Khớp' | 'Chênh lệch', ghiChu?: string (≤ 500) }`. `transactionId` chuẩn hóa, sai định dạng `GD` + 8 số hoặc không tồn tại thì 404 `NOT_FOUND`. `ketQuaDaXem` sai giá trị, hoặc là `'Chênh lệch'` mà `ghiChu` rỗng sau cắt, hoặc `ghiChu` quá 500 ký tự: 400 `VALIDATION_FAILED`.
- **AC-9**: Luồng xác nhận: đọc giao dịch không khóa để lấy `ma_thong_bao_phi`; nếu null thì không khóa gì và trả 422 `THANHTOAN_KHONG_TIM_THAY_HOA_DON` (sau khi kiểm hai điều đầu dưới đây); nếu có thì khóa thông báo qua `khoaDeThu`, rồi **bắt buộc** đọc lại giao dịch `FOR NO KEY UPDATE` và kiểm theo thứ tự: giao dịch không còn `'Đang xác minh'` thì 409 `THANHTOAN_DA_XU_LY`; `ket_qua_doi_soat` còn `'Chờ đối soát'` thì 422 `THANHTOAN_CHUA_DOI_SOAT`; *phân loại* lại ra `'Không tìm thấy hóa đơn'` thì 422 `THANHTOAN_KHONG_TIM_THAY_HOA_DON`; `so_tien_giao_dich` lớn hơn `du_no_con_lai` thì 422 `THANHTOAN_VUOT_DU_NO`; phân loại lại là `'Chênh lệch'` mà `ghiChu` rỗng thì 409 `THANHTOAN_KET_QUA_DA_DOI` `"Kết quả đối soát đã thay đổi, hãy chạy đối soát lại"` (không ghi gì). Phân loại lại khác `ketQuaDaXem` nhưng không rơi vào trường hợp trên (thành `'Khớp'`, hoặc thành `'Chênh lệch'` mà đã có ghi chú) thì xác nhận theo phân loại lại, và nhật ký ghi cả `ketQuaDaXem` lẫn kết quả thật.
- **AC-10**: Qua hết kiểm tra: giao dịch thành `'Thành công'`, `ket_qua_doi_soat` bằng phân loại lại, `ma_ke_toan_doi_soat` là người gọi, `thoi_gian_doi_soat = bayGio`, `ghi_chu_doi_soat = ghiChu` (null nếu rỗng). Lệnh UPDATE có điều kiện `trang_thai_giao_dich = 'Đang xác minh'`; 0 dòng thì 409 `THANHTOAN_DA_XU_LY`. Sau UPDATE, `thanhtoan` tính *số đã thu đúng* bằng `SUM` trên bảng của mình, rồi mới gọi `ghiDaThu(ma, soDaThu)`; hàm này ghi `so_tien_da_thu`, `du_no_con_lai = tong_tien_phai_thu − số đã thu`, *trạng thái thanh toán theo số*, và trả ảnh chụp mới (gồm trạng thái hiển thị theo `homNay`) để dựng response mà không đọc lại. Trả 200 `"Xác nhận đối soát và gạch nợ công nợ thành công"` với `KetQuaXacNhan { giaoDich: GiaoDichDoiSoat, soTienDaThu, duNoConLai, trangThaiThanhToan }` (trạng thái hiển thị của 0025). Cùng một người kế toán được thu và xác nhận.
- **AC-11**: Xác nhận lặp hoặc đồng thời không gạch nợ hai lần: hai request xác nhận cùng giao dịch chạy song song cho đúng một 200 và một 409 `THANHTOAN_DA_XU_LY`; hai giao dịch khác nhau của cùng thông báo xác nhận song song thì số đã thu bằng tổng cả hai, không mất lần nào.

*Hủy giao dịch (ngoài 81 API)*

- **AC-12**: `POST /api/v1/reconciliation/{transactionId}/cancel`, `@ChoPhep(KE_TOAN)`, body `{ lyDo: string }` (bắt buộc, NFC, cắt khoảng trắng, 1 tới 500 ký tự, sai thì 400). 404 như AC-8. Giao dịch không phải `'Tiền mặt'`: 422 `THANHTOAN_KHONG_PHAI_TIEN_MAT`. Trạng thái `'Đã hủy'` hoặc `'Thất bại'`: 409 `THANHTOAN_DA_XU_LY`. Luồng như AC-9: dòng `'Thành công'` thì khóa thông báo qua `khoaDeThu` rồi đọc lại giao dịch dưới khóa; dòng `'Đang xác minh'` không đổi tiền nên chỉ cần UPDATE có điều kiện trạng thái, không khóa thông báo (0 dòng thì 409 `THANHTOAN_DA_XU_LY`). Trạng thái `'Đang xác minh'` hoặc `'Thành công'`: thành `'Đã hủy'` với `ly_do_huy`, `ma_ke_toan_huy` là người gọi, `huy_luc = bayGio`, giữ nguyên `ket_qua_doi_soat` và các cột xác nhận. Nếu trước đó là `'Thành công'` thì tính lại thông báo như AC-10 (dư nợ tăng lại). Trả 200 `"Hủy giao dịch thanh toán thành công"` với `KetQuaXacNhan`. Hủy dòng nào chỉ ảnh hưởng dòng đó, không hủy cả phiếu.

*Tra cứu và phiếu (ngoài 81 API)*

- **AC-13**: `GET /api/v1/reconciliation/transactions?trangThaiGiaoDich&ketQuaDoiSoat&phuongThuc&kyTinhPhi&maToaNha&q&soPhieu&tuNgay&denNgay&page&size&sort`, `@ChoPhep(KE_TOAN)`. Ba tham số đầu lặp lại được, vắng là không lọc. `q` là mã căn, khớp `position` như 0025 AC-3. `soPhieu` chỉ khớp giao dịch tiền mặt (định dạng `PT` + 8 số, sai thì 400). `tuNgay`, `denNgay` (`LocalDate`): điều kiện là `thoi_gian_giao_dich >= đầu ngày tuNgay` và `thoi_gian_giao_dich < đầu ngày (denNgay + 1)`, đầu ngày tính ở `app.timezone`; `tuNgay > denNgay` thì 400. `duNoHienTai` chỉ có giá trị khi giao dịch `'Đang xác minh'` và có thông báo, ngược lại `null`; họ tên không tìm thấy thì `null` như 0025. `sort` nhận `thoiGianGiaoDich`, `soTien`, `maGiaoDich`, mặc định `thoiGianGiaoDich,desc`, tiêu chí phụ `ma_giao_dich DESC`. Trả 200 `"Tra cứu giao dịch đối soát thành công"`, `PageResponse<GiaoDichDoiSoat>`. Kèm `GET /api/v1/reconciliation/transactions/summary` cùng bộ lọc (không có `page`, `size`, `sort`) trả `{ soGiaoDich, tongTien }` bằng một câu SQL dùng chung điều kiện lọc với danh sách.
- **AC-14**: `GET /api/v1/payments/cash-collection/{soPhieu}`, `@ChoPhep(KE_TOAN)`, sai định dạng hoặc không có thì 404. Route cố định `/prepare` (AC-15) khai riêng và thắng biến đường dẫn; chuỗi `prepare` không qua được định dạng `PT` nên không lẫn. Trả `PhieuThu { soPhieu, maCanHo, maToaNha, maCuDan, hoTenNguoiNop, maKeToanThu, hoTenKeToanThu, thuLuc, tongTien, dong[] }`, mỗi dòng `{ maGiaoDich, maThongBaoPhi, kyTinhPhi, soTien, trangThaiGiaoDich, ketQuaDoiSoat, lyDoHuy? }` sắp theo `kyTinhPhi`. `tongTien` là tổng các dòng không `'Đã hủy'`.
- **AC-15**: `GET /api/v1/payments/cash-collection/prepare?maCanHo`, `@ChoPhep(KE_TOAN)`, căn không có thì 404. Trả `{ maCanHo, nguoiNop: [{ maCuDan, hoTen }], thongBao: [{ maThongBaoPhi, kyTinhPhi, hanThanhToan, duNoConLai, soDangCho, coTheThu, trangThaiThanhToan }] }`: người nộp là cư dân đang ở căn hôm nay (sắp theo họ tên, `hoTen` không tìm thấy thì `null`), thông báo là mọi thông báo thu được của căn có `du_no_con_lai > 0`, sắp `kyTinhPhi ASC`, không giới hạn số lượng (giới hạn 12 dòng chỉ áp cho một phiếu; giao diện báo khi chọn quá 12).

*Lịch sử nộp, nhật ký, dữ liệu*

- **AC-16**: Lịch sử nộp ở chi tiết thông báo (0025 AC-8, AC-9) giữ nguyên hành vi nhưng đọc qua service công khai `LichSuNopService` của `thanhtoan`; `thongbaophi` không còn câu SQL nào đọc `giao_dich_thanh_toan`. `GiaoDichDaNop` thêm `soPhieu` (theo định nghĩa ở Thuật ngữ, `null` với giao dịch không phải tiền mặt, cư dân cũng thấy). Giao dịch `'Đã hủy'` và `'Thất bại'` vẫn hiện với nhân viên, không hiện với cư dân. Hủy một giao dịch đã gạch thì dòng đó biến khỏi lịch sử của cư dân và dư nợ tăng lại; đây là hành vi đúng.
- **AC-17**: Mỗi thao tác ghi một dòng nhật ký kiểm toán qua `NhatKyService` sau commit: `THANHTOAN_THU_TIEN_MAT` (đối tượng `PhieuThu:PT...` qua `DoiTuongTacDong` mới, chi tiết gồm các dòng và người nộp; xác nhận và hủy dùng đối tượng `GiaoDichThanhToan:GD...`), `THANHTOAN_CHAY_DOI_SOAT` (bộ lọc và bốn số đếm), `THANHTOAN_XAC_NHAN_GACH_NO` (giao dịch, kết quả, số đã thu trước và sau, ghi chú), `THANHTOAN_HUY_GIAO_DICH` (giao dịch, lý do, `sauGachNo` true khi trước đó là `'Thành công'`, số đã thu trước và sau). Thao tác lỗi không ghi.
- **AC-18**: Bất biến tiền luôn đúng sau mọi thao tác: với mọi thông báo, `so_tien_da_thu` bằng số đã thu đúng, `du_no_con_lai = tong_tien_phai_thu − so_tien_da_thu`, `trang_thai_thanh_toan` bằng trạng thái theo số. Test seed hiện có của 0025 vẫn đạt.
- **AC-19**: Migration `V29` theo mô hình ở *Feature design*, chạy được trên DB dev đã có seed (nạp lại dữ liệu cũ, xem *Data model sketch*). `R__seed_09` sửa đúng như sau: `SEED-GD-001` thành `PT90000001`, `SEED-GD-003` thành `PT90000002` (khớp ánh xạ của `V29`, nên chạy lại seed không chèn trùng); hai dòng tiền mặt này có `ma_ke_toan_thu` là kế toán `0900000004` và `ma_yeu_cau_thu` là UUID cố định viết trong file; `NOT EXISTS` kiểm theo cặp `(ma_tham_chieu_hoa_don, ma_thong_bao_phi)`. Thêm đúng hai dòng: `PT90000003` tiền mặt `'Đang xác minh'` `'Chờ đối soát'` 100000 cho `A-0101` kỳ `2026-04` (dư nợ 304000 nên còn chỗ), và `SEED-GD-005` chuyển khoản `'Đang xác minh'` 250000 có `ma_thong_bao_phi` null, người nộp `0900000007` (câu INSERT riêng vì không join được `thong_bao_phi`). Test seed kiểm thêm: không có `ma_tham_chieu_hoa_don` nào lặp trên cùng thông báo.

*Giao diện*

- **AC-20**: Mục menu `/doi-soat` ("Đối soát", `KE_TOAN`) chuyển `sanSang: true`. Trang có bảng giao dịch theo mẫu *Bảng danh sách* của `frontend/design.md`; bộ lọc nằm trên URL, lần đầu mở mặc định `trangThaiGiaoDich=Đang xác minh`; ô tổng (số giao dịch, tổng tiền) theo cùng bộ lọc. Cột: thời gian thu, số phiếu (link tới trang phiếu khi `soPhieu` khác `null`, ngược lại hiện `thamChieu` không link), căn, kỳ, số tiền, dư nợ hiện tại, kết quả đối soát (badge), trạng thái giao dịch, người thu. Nút "Chạy đối soát" gửi `kyTinhPhi`, `maToaNha`, `soPhieu` đang lọc và báo bốn số đếm qua vùng `aria-live`. Nút "Lập phiếu thu" mở trang lập phiếu.
- **AC-21**: Mỗi dòng chờ có "Xác nhận" và "Hủy". Hộp thoại xác nhận hiện kết quả đang lưu, số tiền, dư nợ hiện tại, ô ghi chú (bắt buộc và có nhãn khi Chênh lệch); dòng `'Chờ đối soát'` hoặc `'Không tìm thấy hóa đơn'` không có nút xác nhận. Lỗi 409 `THANHTOAN_KET_QUA_DA_DOI` hiện thông báo và nút "Chạy đối soát lại" cho đúng số phiếu đó (phân loại lại mọi dòng chờ của phiếu), rồi tải lại bảng. Dòng `'Thành công'` có "Hủy" với cảnh báo rằng dư nợ sẽ tăng lại. Hộp thoại hủy có ô lý do bắt buộc.
- **AC-22**: Trang `/doi-soat/lap-phieu?maCanHo&maThongBaoPhi`: ô mã căn và nút tải gọi AC-15; chọn người nộp (select có nhãn); bảng các kỳ còn nợ có ô chọn và ô số tiền (mặc định bằng có thể thu, ô bị khóa khi có thể thu bằng 0); dòng tổng. `khoaYeuCau` sinh bằng `crypto.randomUUID()` khi mở form và giữ nguyên qua các lần bấm lưu lại. Lỗi `dong[i].soTien` gắn vào đúng ô. Lưu xong chuyển tới trang phiếu. `maThongBaoPhi` trên URL thì chọn sẵn kỳ đó.
- **AC-23**: Trang `/doi-soat/phieu/[soPhieu]` hiện `PhieuThu` (AC-14), có nút "In phiếu" gọi `window.print()`; CSS in ẩn khung app, menu và nút. Trang chi tiết thông báo phí (nhân viên `KE_TOAN`, thông báo thu được, dư nợ lớn hơn 0) có lối tắt "Thu tiền mặt" tới trang lập phiếu kèm `maCanHo` và `maThongBaoPhi`.
- **AC-24**: Mọi màn hình đạt WCAG AA: dùng được bằng bàn phím, focus nhìn thấy được, mọi ô có nhãn, lỗi gắn với ô qua `aria-describedby`; mười mã lỗi `THANHTOAN_` có thông báo tiếng Việt trong `error-messages.ts`; frontend xử lý theo `errorCode`.

**Ghi chú về đặc tả gốc**: body mẫu trong `docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx` cho UC04-07, 08, 09 là khung điền sẵn (mã `TBP-202611-A1201` sai định dạng, phương thức "Trực tuyến" trên endpoint tiền mặt, body `{maThamChieu, ghiChu}` chung chung). Spec này giữ method và path của ba API, định nghĩa lại body và response như trên. Scope ghi "Chưa tìm thấy hóa đơn"; giá trị đúng là `'Không tìm thấy hóa đơn'` theo CHECK của `V5`.

## Decision

**Chosen option**: Option 1: phân hệ mới `thanhtoan` làm dày bảng `giao_dich_thanh_toan` có sẵn; phiếu thu là nhóm giao dịch cùng số `PT`, đối soát là phân loại không đổi tiền, xác nhận và hủy khóa dòng thông báo rồi ghi lại số đã thu bằng tổng giao dịch thành công qua service công khai của `thongbaophi`.

**Các quyết định nhỏ đã chốt khi viết** (lựa chọn, lý do, phương án thua):
- **Khóa**: lập phiếu, xác nhận và hủy dòng đã gạch khóa dòng `thong_bao_phi` bằng `SELECT ... FOR NO KEY UPDATE` theo `ma_thong_bao_phi` tăng dần, rồi mới khóa hoặc ghi giao dịch. `FOR NO KEY UPDATE` thay vì `FOR UPDATE` để không chặn `FOR KEY SHARE` mà khóa ngoại lấy khi chèn giao dịch mới (UC05 sau này), giống lý do đã ghi ở `TaiKhoanQuery`. Khóa dòng **có** đụng phát hành và gửi lại, vì `PhatHanhGhi` UPDATE chính các dòng đó; để không deadlock, mọi UPDATE nhiều dòng `thong_bao_phi` của `PhatHanhGhi` và `GuiLaiService` phải chạy theo `ma_thong_bao_phi` tăng dần (khóa trước bằng `SELECT ... ORDER BY ma_thong_bao_phi FOR NO KEY UPDATE` nếu câu UPDATE hiện tại không đảm bảo thứ tự). Luật thứ hai: `thanhtoan` không bao giờ lấy advisory lock `KHOA_TINH_PHI` (tính phí lấy advisory lock trước rồi mới đụng dòng, nên phía này không được làm ngược lại). Chạy đối soát không khóa dòng (AC-6). Thua: advisory lock theo căn, thêm một loại khóa mà không bảo vệ thêm gì.
- **Thứ tự lập phiếu**: (1) kiểm đầu vào (AC-2); (2) lấy mã kế toán của người gọi (403); (3) advisory lock theo `khoaYeuCau` và tra phiếu cũ (AC-5), có thì trả luôn; (4) đọc căn và các thông báo **không khóa**: căn, thông báo không tồn tại thì 404, khác căn thì 422, bản nháp hoặc tổng 0 thì 422; kiểm người nộp (AC-3); (5) khóa các thông báo qua `khoaDeThu` theo mã tăng dần và kiểm lại trạng thái phát hành dưới khóa; (6) tính có thể thu và kiểm AC-4; (7) lấy `nextval('seq_phieu_thu')` và chèn. Đọc không khóa ở bước 4 để thông báo khác căn hay bản nháp bị từ chối mà không giữ khóa làm chậm tính phí.
- **Tính lại thay vì cộng dồn**: `so_tien_da_thu` luôn ghi bằng tổng giao dịch `'Thành công'`, không `+= so_tien`. Cộng dồn sai ngay khi một lần chạy lặp hoặc một lần hủy bị bỏ sót; tính lại thì tự sửa. Thua: cộng dồn nhanh hơn một chút, không đáng.
- **Ranh giới phân hệ**: `thanhtoan` sở hữu `giao_dich_thanh_toan`. Nó không ghi thẳng `thong_bao_phi`, mà gọi `CongNoThongBaoPhiService` công khai mới của `thongbaophi`, với các hàm:
  - `List<CongNo> doc(Collection<String> ma)`: đọc không khóa (bước 4 của lập phiếu, chạy đối soát).
  - `List<CongNo> khoaDeThu(Collection<String> ma)`: khóa `FOR NO KEY UPDATE` theo mã tăng dần và trả ảnh chụp.
  - `CongNo ghiDaThu(String ma, BigDecimal soTienDaThu, LocalDate homNay)`: UPDATE đúng ba cột (số đã thu, dư nợ, trạng thái thanh toán), không lưu cả entity nên không đè cột phát hành; trả ảnh chụp mới.
  - `List<CongNo> conNoCuaCan(String maCanHo, LocalDate homNay)`: cho AC-15.
  - `CongNo { maThongBaoPhi, maCanHo, kyTinhPhi, trangThaiPhatHanh, hanThanhToan, tongTienPhaiThu, soTienDaThu, duNoConLai, trangThaiThanhToan (cột), trangThaiHienThi (của 0025 theo `homNay`, null với `khoaDeThu`) }`.
  - `khoaDeThu` và `ghiDaThu` yêu cầu transaction đang mở (`Propagation.MANDATORY`). Thua: để `thanhtoan` UPDATE thẳng bảng, phá luật phân hệ của `AGENTS.md`.
- **Chống bấm hai lần khi lập phiếu**: khóa `khoaYeuCau` do form sinh, lưu ở cột `ma_yeu_cau_thu`; advisory lock theo khóa và tra trước khi kiểm (AC-5) là cơ chế chính, UNIQUE `(ma_yeu_cau_thu, ma_thong_bao_phi)` chỉ là lớp chặn cuối. Thua: bảng đầu phiếu với `INSERT ... ON CONFLICT DO NOTHING`, sạch hơn nhưng bạn đã chọn không thêm bảng. Đây là thao tác tiền nên cần idempotency (gửi lại không tạo bản trùng); chặn nộp thừa chỉ bắt được trường hợp phiếu đầu đã trả đủ. Thua: chỉ khóa nút trên giao diện, không đỡ được mạng chập chờn hay F5. Cột này thêm vào mô hình đã duyệt, xem Follow-up.
- **Kết quả đã xem**: xác nhận gửi kèm `ketQuaDaXem` và luôn phân loại lại dưới khóa. Chỉ trả 409 khi kết quả mới là Chênh lệch mà kế toán chưa ghi chú (thiếu giải trình); kết quả đổi theo hướng vô hại (thành Khớp, hay Chênh lệch đã có ghi chú) thì xác nhận luôn và nhật ký ghi cả hai giá trị. Tránh được 409 thừa khi một phiếu có nhiều dòng chờ cùng thông báo (xác nhận dòng đầu làm dòng sau từ Chênh lệch thành Khớp). 409 không ghi gì (ném lỗi thì transaction rollback). Thua: 409 mỗi khi khác, đúng nhưng nặng tay với kế toán.
- **Đối soát xét mọi phương thức**: chạy đối soát xét mọi giao dịch chờ, không chỉ tiền mặt, để UC05 và chuyển khoản cắm vào mà không đổi luật. Hủy thì chỉ cho tiền mặt ở lát này; hủy giao dịch cổng thanh toán là quyết định của UC05.
- **Chạy đồng bộ, không khóa**: một kỳ của khu cỡ vài trăm tới vài nghìn giao dịch chờ, phân loại là so sánh số, chạy trong một request và một transaction. Không khóa dòng thông báo vì chạy đối soát không đổi tiền và xác nhận luôn kiểm lại dưới khóa. Thua: job nền, thêm trạng thái tiến độ mà chưa đo thấy cần.
- **Thông báo hai chiều phụ thuộc**: `thongbaophi` gọi `LichSuNopService` của `thanhtoan`, `thanhtoan` gọi `CongNoThongBaoPhiService` của `thongbaophi`. Đồ thị bean vẫn không vòng (hai bean khác nhau, không bean nào phụ thuộc bean còn lại theo cả hai chiều), nhưng gói thì phụ thuộc lẫn nhau. Chấp nhận, ghi ở Consequences.
- **Phương thức `'Chuyển khoản'`**: lát này không lập được (chỉ seed có). Giữ nguyên CHECK.
- **Biên nhận điện tử**: không ghi `bien_nhan_dien_tu` ở lát này; số phiếu `PT` là chứng từ của tiền mặt.

## Rationale

Reasoning and options: see [rationale.md](rationale.md).

## Feature design

**Data model sketch** (một migration `V29__thu_tien_doi_soat.sql`, không thêm bảng):

| Bảng | Cột hoặc ràng buộc | Kiểu, null | Ghi chú |
|---|---|---|---|
| `giao_dich_thanh_toan` | `ma_ke_toan_thu` | `VARCHAR(30) NULL`, FK `ke_toan(ma_nv)`, index | người thu; bắt buộc với tiền mặt |
| | `ma_yeu_cau_thu` | `UUID NULL` | khóa chống gửi trùng; bắt buộc với tiền mặt |
| | `phan_loai_luc` | `TIMESTAMPTZ NULL` | lần phân loại gần nhất |
| | `ghi_chu_doi_soat` | `VARCHAR(500) COLLATE "vi-VN-x-icu" NULL` | bắt buộc khi xác nhận Chênh lệch (luật ứng dụng) |
| | `ly_do_huy` | `VARCHAR(500) COLLATE "vi-VN-x-icu" NULL` | |
| | `ma_ke_toan_huy` | `VARCHAR(30) NULL`, FK `ke_toan(ma_nv)`, index | |
| | `huy_luc` | `TIMESTAMPTZ NULL` | |
| | dùng lại `ma_ke_toan_doi_soat`, `thoi_gian_doi_soat` | có sẵn | người và lúc **xác nhận** |
| | `chk_gdt_sotien_nguyen` | `so_tien_giao_dich = trunc(so_tien_giao_dich)` | tiền nguyên đồng như 0024 |
| | `chk_gdt_tien_mat` | `phuong_thuc_thanh_toan <> 'Tiền mặt' OR (ma_tham_chieu_hoa_don ~ '^PT[0-9]{8}$' AND ma_ke_toan_thu IS NOT NULL AND ma_yeu_cau_thu IS NOT NULL)` | |
| | `chk_gdt_tien_mat_thong_bao` | `phuong_thuc_thanh_toan <> 'Tiền mặt' OR ma_thong_bao_phi IS NOT NULL` | tiền mặt luôn thu cho một thông báo |
| | `chk_gdt_huy` | `phuong_thuc_thanh_toan <> 'Tiền mặt' OR (trang_thai_giao_dich = 'Đã hủy') = (ly_do_huy IS NOT NULL AND ma_ke_toan_huy IS NOT NULL AND huy_luc IS NOT NULL)` | chỉ tiền mặt; UC05 tự quyết luật hủy của mình |
| | `chk_gdt_xac_nhan_tien_mat` | `phuong_thuc_thanh_toan <> 'Tiền mặt' OR trang_thai_giao_dich <> 'Thành công' OR (ma_ke_toan_doi_soat IS NOT NULL AND thoi_gian_doi_soat IS NOT NULL)` | |
| | `chk_gdt_thanh_cong_ket_qua` | `trang_thai_giao_dich <> 'Thành công' OR ket_qua_doi_soat IN ('Khớp', 'Chênh lệch')` | |
| | `uq_gdt_phieu_thong_bao` | UNIQUE index một phần `(ma_tham_chieu_hoa_don, ma_thong_bao_phi) WHERE phuong_thuc_thanh_toan = 'Tiền mặt'` | một phiếu không lặp thông báo; không chặn cổng thử lại cùng tham chiếu |
| | `uq_gdt_yeu_cau_thong_bao` | UNIQUE `(ma_yeu_cau_thu, ma_thong_bao_phi)` | lớp chặn cuối của AC-5; NULL không đụng nhau |
| | index | `idx_gdt_tham_chieu (ma_tham_chieu_hoa_don)`, `idx_gdt_trang_thai (trang_thai_giao_dich, ket_qua_doi_soat)` | |
| sequence | `seq_phieu_thu` | `bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE` | `'PT' \|\| lpad(nextval, 8, '0')`, sinh ở ứng dụng (một số cho cả phiếu) |
| `thong_bao_phi` | không đổi schema | | ba cột tiền và trạng thái được ghi lại qua `ghiDaThu` |

Nạp dữ liệu cũ trong `V29`, trước khi thêm CHECK:
1. Có giao dịch tiền mặt với `ma_thong_bao_phi` null thì `RAISE EXCEPTION` với thông báo rõ (như V27, V28 làm với dữ liệu không nạp được); seed hiện có không có dòng nào như vậy.
2. Giao dịch tiền mặt có tham chiếu sai định dạng được đổi thành `'PT9' || lpad(row_number, 7, '0')` theo thứ tự `ma_tham_chieu_hoa_don`. Seed hiện có cho ra đúng `SEED-GD-001` thành `PT90000001`, `SEED-GD-003` thành `PT90000002`, và `R__seed_09` mới dùng đúng hai số này (AC-19).
3. `ma_ke_toan_thu = COALESCE(ma_ke_toan_doi_soat, thong_bao_phi.ma_ke_toan)` (join chắc chắn có vì bước 1); `ma_yeu_cau_thu = gen_random_uuid()`.
Số `PT9xxxxxxx` nằm xa vùng sequence nên không đụng nhau.

Quan hệ: `thong_bao_phi` 1:N `giao_dich_thanh_toan`; phiếu `PT` 1:N giao dịch (cùng căn qua thông báo, cùng `ma_cu_dan`, `ma_ke_toan_thu`, `ma_yeu_cau_thu`, `thoi_gian_giao_dich`); `ke_toan` 1:N giao dịch qua ba vai (thu, xác nhận, hủy); `cu_dan` 1:N giao dịch.

**State transitions** (giao dịch tiền mặt):

```
lập phiếu      → Đang xác minh / Chờ đối soát
chạy đối soát  → Đang xác minh / {Khớp | Chênh lệch | Không tìm thấy hóa đơn}   (lặp lại được)
xác nhận       → Thành công / {Khớp | Chênh lệch}                                (chỉ từ Khớp hoặc Chênh lệch)
hủy            → Đã hủy (từ Đang xác minh, hoặc từ Thành công thì hoàn dư nợ)
```
`'Thất bại'` chỉ dành cho giao dịch cổng (UC05). `'Đã hủy'` và `'Thất bại'` là trạng thái cuối.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/payments/cash-collection` | POST | `khoaYeuCau`, `maCanHo`, `maCuDan`, `dong[{maThongBaoPhi, soTien}]` | 201 hoặc 200 (gửi lại) `PhieuThu` | `KE_TOAN` | 400, 403, 404, 409 `KHOA_TRUNG`, 422 `KHAC_CAN_HO`, `CHUA_PHAT_HANH`, `NGUOI_NOP_KHONG_O_CAN`, `VUOT_DU_NO` |
| `/api/v1/payments/cash-collection/prepare` | GET | `maCanHo` | người nộp, thông báo còn nợ với `coTheThu` | `KE_TOAN` | 400, 404 |
| `/api/v1/payments/cash-collection/{soPhieu}` | GET | `soPhieu` | `PhieuThu` | `KE_TOAN` | 404 |
| `/api/v1/reconciliation/run` | POST | `kyTinhPhi?`, `maToaNha?`, `soPhieu?` | `KetQuaChayDoiSoat` | `KE_TOAN` | 400 |
| `/api/v1/reconciliation/{transactionId}/confirm` | PUT | `ketQuaDaXem`, `ghiChu?` | `KetQuaXacNhan` | `KE_TOAN` | 400, 403, 404, 409 `DA_XU_LY`, `KET_QUA_DA_DOI`, 422 `CHUA_DOI_SOAT`, `KHONG_TIM_THAY_HOA_DON`, `VUOT_DU_NO` |
| `/api/v1/reconciliation/{transactionId}/cancel` | POST | `lyDo` | `KetQuaXacNhan` | `KE_TOAN` | 400, 403, 404, 409 `DA_XU_LY`, 422 `KHONG_PHAI_TIEN_MAT` |
| `/api/v1/reconciliation/transactions` | GET | bộ lọc AC-13, `page`, `size`, `sort` | `PageResponse<GiaoDichDoiSoat>` | `KE_TOAN` | 400 |
| `/api/v1/reconciliation/transactions/summary` | GET | bộ lọc AC-13 | `{ soGiaoDich, tongTien }` | `KE_TOAN` | 400 |

`GiaoDichDoiSoat { maGiaoDich, soPhieu?, thamChieu, maThongBaoPhi?, kyTinhPhi?, maCanHo?, maToaNha?, phuongThuc, soTien, thoiGianGiaoDich, trangThaiGiaoDich, ketQuaDoiSoat, phanLoaiLuc?, duNoHienTai?, maCuDan, hoTenNguoiNop?, maKeToanThu?, hoTenKeToanThu?, maKeToanDoiSoat?, hoTenKeToanDoiSoat?, thoiGianDoiSoat?, ghiChuDoiSoat?, lyDoHuy?, hoTenKeToanHuy?, huyLuc? }`. Mọi số tiền là số nguyên đồng (`BigDecimal` scale 0 khi trả ra).

Mã lỗi mới, lớp `ThanhToanErrorCodes`: `THANHTOAN_KHAC_CAN_HO`, `THANHTOAN_CHUA_PHAT_HANH`, `THANHTOAN_NGUOI_NOP_KHONG_O_CAN`, `THANHTOAN_VUOT_DU_NO`, `THANHTOAN_KHOA_TRUNG`, `THANHTOAN_DA_XU_LY`, `THANHTOAN_CHUA_DOI_SOAT`, `THANHTOAN_KET_QUA_DA_DOI`, `THANHTOAN_KHONG_TIM_THAY_HOA_DON`, `THANHTOAN_KHONG_PHAI_TIEN_MAT`. 409 cho xung đột trạng thái, 422 cho luật nghiệp vụ, theo bảng mã lỗi của spec 0001.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Lập phiếu | `soPhieu` | `seq_phieu_thu`, một lần mỗi phiếu, chỉ sau mọi kiểm tra |
| Lập phiếu | phiếu cũ của cùng khóa | tra `ma_yeu_cau_thu` dưới advisory lock theo `khoaYeuCau` |
| Lập phiếu | căn tồn tại, căn của thông báo, trạng thái phát hành (kiểm sơ bộ) | `CongNoThongBaoPhiService.doc` và service công khai tra căn của `canho`, không khóa |
| Lập phiếu | `thoi_gian_giao_dich` | `Clock` (`bayGio`), cùng giá trị cho mọi dòng |
| Lập phiếu | `ma_ke_toan_thu` | `CuTruDinhDanhService.maKeToanCua(phamVi.maNguoiDung())` |
| Lập phiếu | người nộp hợp lệ | `CuTruService.maCuDanDangCuTru(maCanHo, homNay)` |
| Lập phiếu | có thể thu | `CongNoThongBaoPhiService.khoaDeThu` (`du_no_con_lai`) trừ tổng giao dịch chờ của `thanhtoan` |
| Lập phiếu | trạng thái phát hành (kiểm lại) | ảnh chụp từ `khoaDeThu` |
| Chuẩn bị | `nguoiNop[].hoTen` | `CuTruDinhDanhService.chiTietCuDanTheoMa` theo lô |
| Chuẩn bị | `thongBao[]`, `trangThaiThanhToan` | service công khai mới `CongNoThongBaoPhiService.conNoCuaCan(maCanHo, homNay)` (trạng thái hiển thị của `ThongBaoPhiQuery`) |
| Chạy đối soát | `kyTinhPhi`, `maToaNha` để lọc, dư nợ | `CongNoThongBaoPhiService.doc` (không khóa) cho mã thông báo của các giao dịch chờ; tòa lọc trong SQL của `thanhtoan` theo cách `ThongBaoPhiQuery` lọc tòa |
| Chạy đối soát | `phan_loai_luc`, `chayLuc` | `Clock`, một `bayGio` lấy lúc bắt đầu |
| Xác nhận | phân loại lại | hàm *phân loại* trên ảnh chụp `khoaDeThu` |
| Xác nhận, hủy | số đã thu đúng | `SUM` giao dịch `'Thành công'` của thông báo, tính trong `thanhtoan` sau UPDATE giao dịch và trước khi gọi `ghiDaThu` |
| Xác nhận, hủy | `du_no_con_lai`, `trang_thai_thanh_toan` | suy ra trong `ghiDaThu` từ số đã thu và `tong_tien_phai_thu` |
| Xác nhận, hủy | `soTienDaThu`, `duNoConLai`, `trangThaiThanhToan` trả về | ảnh chụp do `ghiDaThu` trả (`trangThaiHienThi` theo `homNay`, của 0025) |
| Danh sách | `duNoHienTai` | cột `du_no_con_lai` của thông báo, join trong câu đọc; `null` nếu giao dịch không `'Đang xác minh'` hoặc không có thông báo |
| Danh sách, phiếu | `soPhieu`, `thamChieu` | `ma_tham_chieu_hoa_don`; `soPhieu` chỉ khi `'Tiền mặt'` |
| Danh sách, phiếu | `hoTenNguoiNop` | `chiTietCuDanTheoMa` theo lô |
| Danh sách, phiếu | `hoTenKeToanThu`, `hoTenKeToanDoiSoat`, `hoTenKeToanHuy` | `CuTruDinhDanhService.hoTenKeToanTheoMa` theo lô |
| Danh sách | mốc của `tuNgay`, `denNgay` | đầu ngày `tuNgay` và đầu ngày `denNgay + 1` ở `app.timezone`, đổi sang `Instant` trong Java rồi so với `thoi_gian_giao_dich` |
| Phiếu | `maToaNha` | tòa của căn, đọc như danh sách |
| Nhật ký | số đã thu trước và sau | ảnh chụp `khoaDeThu` (trước) và tổng mới (sau) |

**Key invariants**:
- AC-18 (bất biến tiền) sau mọi transaction; `ghiDaThu` ném `IllegalStateException` nếu số đã thu âm hoặc vượt `tong_tien_phai_thu` (CHECK của DB là lớp chặn thứ hai).
- Tổng giao dịch chờ cộng số đã thu của một thông báo không vượt `tong_tien_phai_thu` khi chỉ có tiền mặt (AC-4); giao dịch cổng sau này có thể làm vượt, khi đó xác nhận chặn bằng AC-9. UC05 nên chạy cùng phép kiểm có thể thu lúc chèn.
- Một giao dịch chỉ đi vào `'Thành công'` một lần (UPDATE có điều kiện trạng thái, dưới khóa thông báo).
- Thứ tự khóa duy nhất: advisory lock theo `khoaYeuCau` (chỉ lập phiếu), rồi dòng `thong_bao_phi` theo mã tăng dần, rồi giao dịch. `thanhtoan` không lấy `KHOA_TINH_PHI`. Phát hành và gửi lại cập nhật dòng `thong_bao_phi` theo mã tăng dần.
- `thanhtoan` không đọc hay ghi bảng của phân hệ khác bằng repository riêng, trừ join chỉ đọc để lọc tòa và lấy dư nợ cho danh sách (cùng kiểu `ThongBaoPhiQuery` đang join bảng căn hộ).
- Giao dịch không bao giờ bị xóa; sửa sai bằng hủy.

**Security model**:
- Mọi endpoint ghi và đọc của tính năng chỉ `KE_TOAN` (`@ChoPhep(KE_TOAN)` ở mức method), khớp ma trận `/doi-soat` của spec 0006. Kế toán có phạm vi mọi tòa nên không lọc thêm theo tòa.
- BQT và cư dân không gọi được endpoint nào ở đây (403); họ thấy lịch sử nộp qua chi tiết thông báo phí như 0025, cư dân không thấy giao dịch đã hủy, kết quả đối soát hay danh tính người nộp.
- Tài khoản có vai trò `KE_TOAN` nhưng không có dòng `ke_toan`: 403 trên mọi thao tác ghi (cần mã kế toán để ghi vết).
- Dữ liệu tiền và danh tính người nộp là dữ liệu tài chính cá nhân: mọi thao tác ghi có nhật ký kiểm toán (AC-17), không bắt buộc theo chuẩn tuân thủ nào ngoài đồ án.

**Configuration required**: không có biến môi trường mới.

**Critical test scenarios**:
- Happy path (dữ liệu tự dựng qua `TinhPhiTestBase` trên DB trống, không dùng seed): lập phiếu hai kỳ đã phát hành (một đủ, một thiếu) cho một căn, chạy đối soát ra một Khớp một Chênh lệch, xác nhận cả hai (Chênh lệch có ghi chú), thông báo thứ nhất `'Đã thanh toán'` dư nợ 0, thông báo thứ hai `'Đã thanh toán một phần'`, nhật ký có bốn dòng, verifies **AC-1**, **AC-6**, **AC-10**, **AC-17**, **AC-18**
- Nộp thừa: phiếu chờ 300000 trên dư nợ 604000, phiếu thứ hai 400000 bị 422 với lỗi ở `dong[0].soTien`, verifies **AC-4**
- Gửi lại: cùng `khoaYeuCau` hai lần tuần tự trả 201 rồi 200 cùng `soPhieu`, kể cả khi phiếu đầu đã dùng hết có thể thu (không bị 422); khác số tiền thì 409; hai request song song cùng khóa, khác tập thông báo, ra đúng một phiếu và một 409, verifies **AC-5**
- Đồng thời (Testcontainers, hai luồng thật): hai xác nhận cùng giao dịch cho một 200 một 409 và số đã thu cộng đúng một lần; hai giao dịch khác nhau của cùng thông báo xác nhận song song cho tổng đúng, verifies **AC-11**, **AC-18**
- Kết quả cũ: hai dòng chờ 300000 và 304000 trên dư nợ 604000 (cả hai Chênh lệch); xác nhận dòng 300000, rồi xác nhận dòng 304000 với `ketQuaDaXem = 'Chênh lệch'` thì thành công với kết quả `'Khớp'`. Dòng Khớp trở thành Chênh lệch mà không có ghi chú thì 409 `KET_QUA_DA_DOI`; số tiền lớn hơn dư nợ thì 422 `VUOT_DU_NO`; xác nhận giao dịch có `ma_thong_bao_phi` null thì 422 `KHONG_TIM_THAY_HOA_DON`, verifies **AC-9**
- Chạy đối soát song song với xác nhận: dòng vừa được xác nhận không bị ghi đè kết quả và không tính vào số đếm, verifies **AC-6**, **AC-7**
- Phát hành song song với lập phiếu trên các thông báo khác của cùng kỳ: không deadlock (UPDATE của phát hành theo mã tăng dần), verifies **AC-11**
- Hủy sau gạch: hủy giao dịch `'Thành công'` làm dư nợ tăng lại và trạng thái về `'Đã thanh toán một phần'` hoặc `'Chưa thanh toán'`; hủy lần hai 409; hủy giao dịch chuyển khoản 422, verifies **AC-12**, **AC-18**
- Không tìm thấy: với `SeedTestcontainersConfiguration`, chạy đối soát xếp `SEED-GD-005` (không gắn thông báo) vào `'Không tìm thấy hóa đơn'` và `PT90000003` vào `'Chênh lệch'`; `SEED-GD-004` (gắn thông báo `'Gửi thông báo thất bại'`, bằng dư nợ) ra `'Khớp'`; thông báo tổng 0 không thu được, verifies **AC-3**, **AC-6**, **AC-9**, **AC-19**
- Phân quyền: BQT, cư dân, BQL gọi mọi endpoint nhận 403; `PhanQuyenCoverageTest` đạt, verifies **AC-1**, **AC-13**
- Lịch sử nộp: chi tiết thông báo của cư dân không có giao dịch đã hủy hay thất bại, có `soPhieu` với tiền mặt và `null` với chuyển khoản; `thongbaophi` không còn SQL đọc `giao_dich_thanh_toan`, verifies **AC-16**
- Migration: `V29` chạy trên DB có seed cũ, các CHECK mới đạt, test seed bất biến tiền đạt, verifies **AC-19**
- Giao diện (Vitest): hộp thoại xác nhận bắt ghi chú khi Chênh lệch; 409 hiện nút chạy lại; form lập phiếu gắn lỗi vào ô số tiền và giữ `khoaYeuCau` qua lần lưu lại, verifies **AC-21**, **AC-22**, **AC-24**

## Build plan

Theo Tracer Bullet và quy trình của scope (backend, verify backend, frontend, verify cả hai): đường mỏng chạy thật trước là lập phiếu một dòng, chạy đối soát, xác nhận, thấy dư nợ đổi; sau đó làm dày bằng nhiều dòng, gửi lại, hủy, danh sách và giao diện.

*Backend*

1. `V29__thu_tien_doi_soat.sql` (kiểm `RAISE`, cột, nạp dữ liệu cũ, CHECK, UNIQUE, index một phần, `seq_phieu_thu`); sửa `R__seed_09` đúng như AC-19; cập nhật `SchemaMigrationTest` và test seed (không lặp tham chiếu), satisfies **AC-19**
2. `thongbaophi`: `CongNoThongBaoPhiService` công khai (`doc`, `khoaDeThu`, `ghiDaThu`, `conNoCuaCan`, record `CongNo`) với UPDATE đúng cột; sửa `PhatHanhGhi` và `GuiLaiService` để mọi UPDATE nhiều dòng `thong_bao_phi` chạy theo mã tăng dần; integration test, satisfies **AC-10**, **AC-11**, **AC-18**
3. Gói `thanhtoan` (controller, service, repository, dto), `ThanhToanErrorCodes`, `ThanhToanLoi`; `nhatky`: bốn `LoaiThaoTac` mới và `DoiTuongTacDong` cho giao dịch và phiếu, satisfies **AC-17**
4. Đường mỏng: lập phiếu một dòng, chạy đối soát, xác nhận, với khóa thông báo và tính lại số đã thu, satisfies **AC-1**, **AC-3**, **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-10**
5. Làm dày lập phiếu: nhiều dòng, kiểm đầu vào đủ, chặn nộp thừa, `khoaYeuCau` và đường gửi lại, satisfies **AC-2**, **AC-4**, **AC-5**
6. Test đồng thời Testcontainers cho xác nhận và lập phiếu cùng khóa, satisfies **AC-5**, **AC-11**
7. Hủy giao dịch, kể cả sau gạch nợ, satisfies **AC-12**
8. Danh sách, số tổng, phiếu và chuẩn bị lập phiếu, satisfies **AC-13**, **AC-14**, **AC-15**
9. Chuyển đọc lịch sử nộp sang `LichSuNopService` của `thanhtoan`, thêm `soPhieu`, ẩn giao dịch đã hủy với cư dân; xóa câu đọc trong `ThongBaoPhiQuery`, satisfies **AC-16**
10. `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, `mvnw verify` sinh lại `openapi.json`, satisfies **AC-17**, **AC-18**

*Frontend*

11. `pnpm gen:api`; `muc-chuc-nang.ts` bật `/doi-soat` và khai hai trang con `/doi-soat/lap-phieu`, `/doi-soat/phieu/[soPhieu]` cho `KE_TOAN` (nếu cơ chế chặn trang không tự phủ trang con theo tiền tố); trang danh sách với bộ lọc trên URL, ô tổng, nút chạy đối soát, satisfies **AC-20**, **AC-24**
12. Hộp thoại xác nhận và hủy, xử lý 409 chạy lại, satisfies **AC-21**, **AC-24**
13. Trang lập phiếu và trang phiếu in được; lối tắt "Thu tiền mặt" trên chi tiết thông báo phí, satisfies **AC-22**, **AC-23**, **AC-24**
14. `error-messages.ts` cho mười mã mới; test Vitest cho hộp thoại, form và trang phiếu, satisfies **AC-24**

## Consequences

**Positive**:
- Số đã thu không bao giờ lệch khỏi tổng giao dịch thành công, kể cả khi bấm lặp, chạy song song hay hủy sau gạch.
- UC05 chỉ cần chèn giao dịch `'Đang xác minh'` có `ma_thong_bao_phi` hoặc chỉ có tham chiếu; đối soát, xác nhận và lịch sử nộp dùng lại nguyên vẹn.
- Không thêm bảng, không thêm hạ tầng; khóa dòng là cơ chế PostgreSQL quen thuộc.

**Negative / tradeoffs**:
- Hai gói `thanhtoan` và `thongbaophi` phụ thuộc lẫn nhau ở mức service công khai; tách hẳn cần một sự kiện hoặc một gói công nợ chung, chưa đáng ở lát này.
- Phiếu không có bảng riêng nên thông tin đầu phiếu lặp ở mọi dòng (người nộp, người thu, lúc thu); đổi đầu phiếu sau này phải đổi nhiều dòng (hiện không có thao tác sửa nên chưa đau).
- Hủy sau gạch nợ cho phép đảo số đã thu bất kỳ lúc nào; chỉ có nhật ký kiểm toán làm chốt chặn, không có khóa sổ theo ngày.
- Thêm cột `ma_yeu_cau_thu` ngoài mô hình đã duyệt trong buổi thiết kế, và một advisory lock theo khóa yêu cầu.
- Phát hành và gửi lại phải sửa để UPDATE theo mã tăng dần; code cũ bị đụng vì một luật khóa mới.
- Dãy số phiếu `PT` có thể hở (sequence không quay lại khi lỗi); kế toán quen sổ giấy liền số cần được báo trước.

**Neutral**:
- `V29` nạp lại tham chiếu của giao dịch tiền mặt cũ; DB dev cần chạy migration trước khi seed mới chạy.
- `GiaoDichDaNop` chuyển gói nhưng giữ tên schema OpenAPI, frontend chỉ thấy thêm `soPhieu`.

## Follow-up

- [ ] Xác nhận cột `ma_yeu_cau_thu` (chống gửi trùng khi lập phiếu) được thêm vào mô hình đã duyệt.
- [ ] Mục deferred "Điều chỉnh hoặc thu hồi thông báo phí đã phát hành" vẫn để sau; luật nối khi làm: chỉ thu hồi được thông báo không có giao dịch nào ngoài `'Đã hủy'` (kiểm qua service công khai của `thanhtoan`), và đối soát xếp giao dịch của thông báo bị thu hồi vào `'Không tìm thấy hóa đơn'` (đã đúng theo hàm phân loại vì thông báo không còn thu được).
- [ ] UC05: quyết định hủy hoặc hoàn giao dịch cổng, gán lại thông báo cho giao dịch `'Không tìm thấy hóa đơn'`, và biên nhận điện tử cho cả hai nguồn.
- [ ] Cân nhắc khóa sổ theo ngày (không cho hủy giao dịch đã gạch sau khi chốt quỹ) nếu kế toán thật cần.
- [ ] `/sync` sau khi xong: thêm `backend/.../thanhtoan/AGENTS.md` (thứ tự khóa, tính lại số đã thu, ranh giới với `thongbaophi`) và cập nhật `thongbaophi/AGENTS.md` (lịch sử nộp đọc qua `thanhtoan`).
