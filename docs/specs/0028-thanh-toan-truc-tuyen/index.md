# 0028. Thanh toán trực tuyến (UC05): yêu cầu cổng ở bảng riêng giữ chỗ dư nợ 15 phút, IPN VNPAY kiểm chữ ký rồi chèn đúng một giao dịch chờ đối soát, biên nhận ký HMAC cấp lúc xác nhận cho mọi nguồn

**Date**: 2026-12-02
**Status**: Accepted

## Summary

Cư dân thấy các kỳ còn nợ của căn mình và bấm thanh toán một kỳ, trả đủ số còn lại. Hệ thống tạo một *yêu cầu* (bảng riêng, mã `TT`) có hạn 15 phút, giữ chỗ dư nợ trong lúc đó, rồi chuyển cư dân sang VNPAY (hoặc cổng giả lập khi dev và demo). Khi VNPAY gọi lại (IPN, tức thông báo kết quả từ máy chủ cổng gửi sang), hệ thống kiểm chữ ký rồi chèn đúng một giao dịch `'Đang xác minh'`. Giao dịch đó đi qua đúng đường đối soát, xác nhận và gạch nợ của spec 0027. Lúc kế toán xác nhận bất kỳ giao dịch nào (tiền mặt hay cổng), hệ thống cấp một biên nhận điện tử có mã kiểm tra HMAC (một chữ ký bằng khóa bí mật để phát hiện sửa đổi) và gửi email cho người nộp.

## Requirements

**User stories**:
- Là cư dân, tôi muốn thấy các kỳ phí còn nợ của căn mình và trả trực tuyến một kỳ, để khỏi ra quầy.
- Là cư dân, tôi muốn biết lần trả của mình đang ở đâu (chờ, đã nhận, thất bại, hết hạn) và nhận biên nhận khi khoản đó được gạch nợ.
- Là kế toán, tôi muốn giao dịch cổng hiện cùng chỗ với tiền mặt trên trang Đối soát, để xác nhận, hủy và xem biên nhận theo một quy trình.

**Thuật ngữ** (dùng lại mọi thuật ngữ của 0027: *thông báo thu được*, *giao dịch chờ*, *phân loại*, *số đã thu đúng*; `bayGio`, `homNay` theo `Clock` và `app.timezone`):
- *Phương thức cổng*: `phuong_thuc_thanh_toan = 'Trực tuyến (Cổng thanh toán)'`.
- *Yêu cầu*: một dòng `yeu_cau_thanh_toan_cong`, mã `TT` + 8 số, đồng thời là `vnp_TxnRef` và `ma_tham_chieu_hoa_don` của giao dịch cổng sinh ra từ nó.
- *Yêu cầu mở*: `trang_thai = 'Chờ thanh toán' AND het_han_luc > bayGio`.
- *Số giao dịch chờ* của một thông báo: tổng `so_tien_giao_dich` của giao dịch chờ (đúng câu SQL hiện tại của 0027, đổi tên thành `GiaoDichGhi.tongGiaoDichCho(ma)`).
- *Số đang chờ* của một thông báo (đổi so với 0027): số giao dịch chờ **cộng** `so_tien` của yêu cầu mở của thông báo đó (`GiaoDichGhi.tongDangCho(ma, bayGio)`).
- *Có thể thu* (0027, dùng cho tiền mặt): `du_no_con_lai` trừ số đang chờ.
- *Có thể trả* (UC05, dùng cho cư dân): `du_no_con_lai` trừ số giao dịch chờ, **không** trừ yêu cầu mở (một kỳ có yêu cầu mở thì trả lại yêu cầu đó, không tính số mới).
- *Trạng thái yêu cầu hiển thị*: `'Hết hạn'` khi cột là `'Chờ thanh toán'` mà `het_han_luc <= bayGio`, ngược lại bằng cột.
- *Cư dân xem được* một thông báo: thông báo Đã phát hành rộng (0025) có `ma_can_ho` thuộc `phamVi.maCanHo`.
- *IPN thành công*: `vnp_ResponseCode = '00'` và `vnp_TransactionStatus = '00'`; mọi tổ hợp khác là *IPN thất bại*.

**Acceptance criteria**:

*Phí cần trả (API-UC05-01)*

- **AC-1**: `GET /api/v1/resident/billing-notices/unpaid`, `@ChoPhep(CU_DAN)`. Trả 200 `"Lấy danh sách thông báo phí chưa thanh toán thành công"` với `PhiCanTra { tongDuNo, thongBao[] }`; mỗi phần tử `{ maThongBaoPhi, maCanHo, kyTinhPhi, hanThanhToan, tongTienPhaiThu, soTienDaThu, duNoConLai, soGiaoDichCho, coTheTra, trangThaiThanhToan, yeuCauDangMo? { maYeuCau, soTien, hetHanLuc, urlThanhToan } }`. Gồm mọi thông báo thu được mà cư dân xem được có `du_no_con_lai > 0`, sắp `kyTinhPhi ASC, maCanHo ASC`, không phân trang (số kỳ còn nợ của một căn nhỏ và có chặn tự nhiên). `soGiaoDichCho` là tổng giao dịch chờ; `coTheTra = duNoConLai − soGiaoDichCho` (không âm); `trangThaiThanhToan` là trạng thái hiển thị của 0025; `tongDuNo` là tổng `duNoConLai`. `phamVi.maCanHo` rỗng thì trả danh sách rỗng và `tongDuNo = 0` mà không truy vấn.

*Tạo yêu cầu (API-UC05-02)*

- **AC-2**: `POST /api/v1/payments/create-intent`, `@ChoPhep(CU_DAN)`, body `{ maThongBaoPhi: string }` (NFC, cắt khoảng trắng, chuẩn hóa như 0024; sai định dạng `TBP` + 8 số thì 400 `VALIDATION_FAILED`). Người gọi không có `maCuDan` (qua `CuTruDinhDanhService.maCuDanCua`) thì 403 `FORBIDDEN`. Thông báo không tồn tại, cư dân không xem được, hoặc là bản nháp: 404 `NOT_FOUND` (cùng response). Lỗi 422 `THANHTOAN_KHONG_CON_NO` `"Kỳ phí này không còn khoản nào cần thanh toán"` theo thứ tự ở AC-3.
- **AC-3**: Luồng trong một transaction, đúng thứ tự: (1) khóa thông báo qua `CongNoThongBaoPhiService.khoaDeThu` (thứ tự khóa của 0027) và kiểm phạm vi, bản nháp (404); (2) `tong_tien_phai_thu = 0` thì 422 `KHONG_CON_NO`; (3) `UPDATE` yêu cầu `'Chờ thanh toán'` có `het_han_luc <= bayGio` của thông báo thành `'Hết hạn'`; (4) còn yêu cầu mở thì trả 200 với yêu cầu đó, không tạo mới, không ghi nhật ký (kể cả khi người tạo là cư dân khác cùng căn), trước mọi kiểm tra 422 khác; (5) tính *có thể trả* dưới khóa, bằng 0 thì 422 `KHONG_CON_NO`; (6) lấy `nextval('seq_yeu_cau_thanh_toan_cong')`, dựng URL cổng, chèn yêu cầu `'Chờ thanh toán'` với `so_tien` bằng có thể trả, `ma_cu_dan` là người gọi, `tao_luc = bayGio`, `het_han_luc = bayGio + 15 phút`, rồi trả 201 `"Khởi tạo giao dịch thanh toán cổng điện tử thành công"`. Response `YeuCauThanhToan { maYeuCau, maThongBaoPhi, kyTinhPhi, soTien, taoLuc, hetHanLuc, urlThanhToan, trangThai }`.
- **AC-4**: Giữ chỗ: yêu cầu mở tính vào số đang chờ của 0027, nên trong 15 phút đó lập phiếu tiền mặt vượt phần còn lại bị 422 `THANHTOAN_VUOT_DU_NO` (0027 AC-4) và `GET /payments/cash-collection/prepare` trả `soDangCho` đã cộng yêu cầu mở. UNIQUE một phần bảo đảm mỗi thông báo tối đa một dòng `'Chờ thanh toán'`. Cư dân không hủy được yêu cầu; nó tự hết hạn.
- **AC-5**: URL cổng VNPAY (`app.thanh-toan.cong = vnpay`) mang `vnp_Version=2.1.0`, `vnp_Command=pay`, `vnp_TmnCode`, `vnp_Amount = soTien × 100`, `vnp_CurrCode=VND`, `vnp_TxnRef = maYeuCau`, `vnp_OrderInfo = "Thanh toan phi {maThongBaoPhi} ky {kyTinhPhi}"` (không dấu), `vnp_OrderType=other`, `vnp_Locale=vn`, `vnp_ReturnUrl = app.public-url + "/phi-cua-toi/ket-qua-thanh-toan"`, `vnp_IpAddr = request.getRemoteAddr()`, `vnp_CreateDate`, `vnp_ExpireDate` (`yyyyMMddHHmmss` theo `Asia/Ho_Chi_Minh`, lấy từ `tao_luc`, `het_han_luc`), và `vnp_SecureHash` là HMAC SHA512 (hex) bằng `VNPAY_HASH_SECRET` trên chuỗi tham số sắp theo tên, mã hóa URL. Với `gia-lap`, URL là `app.public-url + "/thanh-toan/gia-lap?maYeuCau={maYeuCau}"`. URL lưu ở `url_thanh_toan` và trả lại nguyên vẹn khi bấm lần nữa.

*Webhook IPN (API-UC05-03)*

- **AC-6**: `GET /api/v1/payments/webhook`, `@CongKhai`, nhận tham số `vnp_*` trên query. **Ngoại lệ có chủ đích của quy ước response**: luôn trả HTTP 200 với body `{ "RspCode": "..", "Message": ".." }`, không bọc `ApiResponse`, không qua `GlobalExceptionHandler` (controller tự bắt mọi lỗi và trả `99`). Mã: `00` `"Confirm Success"`, `01` `"Order not found"`, `02` `"Order already confirmed"`, `04` `"Invalid amount"`, `97` `"Invalid Checksum"`, `99` `"Unknown error"`.
- **AC-7**: Thứ tự kiểm: (1) chữ ký: HMAC SHA512 trên mọi tham số `vnp_*` có giá trị khác rỗng, trừ `vnp_SecureHash`, `vnp_SecureHashType` (VNPAY bỏ tham số rỗng khi ký), so bằng so sánh thời gian hằng (`MessageDigest.isEqual`); sai, thiếu, một khóa xuất hiện hai lần trên query, hoặc `vnp_TmnCode` khác cấu hình thì `97`, chỉ log WARN, không ghi DB; (2) `vnp_TxnRef` sai định dạng `^TT[0-9]{8}$` hoặc không có yêu cầu: `01`; (3) đọc yêu cầu không khóa lấy `ma_thong_bao_phi`, khóa thông báo qua `khoaDeThu`, rồi đọc lại yêu cầu `FOR UPDATE`; (4) yêu cầu đã có `ma_giao_dich`: `02`, không ghi gì; (5) `vnp_Amount` thiếu, không phải số nguyên, hoặc khác `so_tien × 100`: lưu tham số thô lên yêu cầu **chỉ khi** `phan_hoi_luc` còn null (giữ dấu vết lần đầu, lần gửi lại không ghi đè), trạng thái không đổi, ghi nhật ký `SAI_SO_TIEN`, log ERROR, trả `04`; (6) xử lý theo bảng ở AC-8.
- **AC-8**: Bảng xử lý dưới khóa (cột trạng thái yêu cầu, không phải trạng thái hiển thị):

  | Yêu cầu hiện tại | IPN thành công | IPN thất bại |
  |---|---|---|
  | `ma_giao_dich` khác null (đã chặn ở bước 4 của AC-7) | `02`, không ghi | `02`, không ghi |
  | `'Chờ thanh toán'` (kể cả đã quá hạn), `'Hết hạn'`, `'Thất bại'` | chèn giao dịch, yêu cầu thành `'Đã thanh toán'`, `00` | `'Thất bại'` thì `02`; còn lại thành `'Thất bại'`, `00` |

  Chèn giao dịch: phương thức cổng, `ma_thong_bao_phi` và `ma_cu_dan` của yêu cầu, `ma_tham_chieu_hoa_don = maYeuCau`, `so_tien_giao_dich = so_tien`, `thoi_gian_giao_dich = bayGio`, `'Đang xác minh'`, `'Chờ đối soát'`. Không kiểm có thể thu: tiền đã về thì luôn có dấu vết, kể cả khi yêu cầu đã hết hạn và dư nợ đã được trả bằng nguồn khác (đối soát sẽ xếp vào Chênh lệch và xác nhận chặn bằng 0027 AC-9). Mọi lần ghi lưu `ma_phan_hoi_cong = vnp_ResponseCode`, `ma_giao_dich_cong = vnp_TransactionNo`, `ngan_hang = vnp_BankCode`, `phan_hoi_luc = bayGio`, `tham_so_phan_hoi` (mọi tham số trừ chữ ký, JSONB).
- **AC-9**: Webhook lặp không tạo thêm: hai IPN thành công cùng `vnp_TxnRef` gửi tuần tự cho `00` rồi `02`; gửi song song cho đúng một giao dịch (khóa yêu cầu là cơ chế chính, UNIQUE một phần trên tham chiếu cổng là lớp chặn cuối, vi phạm thì `99` và VNPAY gửi lại sẽ nhận `02`). IPN thất bại không đổi `so_tien_da_thu` của thông báo nào.

*Cổng giả lập*

- **AC-10**: Chỉ khi `app.thanh-toan.cong = gia-lap`: `POST /api/v1/payments/simulator/{maYeuCau}`, `@ChoPhep(CU_DAN)`, body `{ ketQua: 'THANH_CONG' | 'THAT_BAI' }`. Yêu cầu không có hoặc cư dân không xem được thông báo của nó: 404. Backend dựng bộ tham số đúng định dạng VNPAY (`vnp_ResponseCode` và `vnp_TransactionStatus` là `00` hoặc `24`, `vnp_TransactionNo` ngẫu nhiên 8 số, `vnp_PayDate` từ `bayGio`), ký bằng khóa giả lập (sinh ngẫu nhiên lúc khởi động), rồi đưa vào **cùng** service xử lý IPN (có kiểm chữ ký), chạy trong transaction riêng của service đó và đã commit trước khi dựng response; lỗi không bị nuốt. Trả 200 `"Mô phỏng kết quả thanh toán thành công"` với `{ rspCode, urlQuayVe }`, trong đó `urlQuayVe = app.public-url + "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef={maYeuCau}&vnp_ResponseCode={00|24}"`. Với `vnpay`, bean controller không được tạo nên đường dẫn trả 404.

*Trạng thái (API-UC05-04)*

- **AC-11**: `GET /api/v1/payments/status/{transactionId}`, `@ChoPhep({CU_DAN, KE_TOAN})`, `transactionId` là `maYeuCau` (chuẩn hóa; sai định dạng `TT` hoặc không có thì 404). Người gọi có `KE_TOAN` xem mọi yêu cầu; người gọi chỉ có `CU_DAN` chỉ xem yêu cầu của thông báo mình xem được, ngoài phạm vi trả cùng 404. Chỉ đọc DB, không gọi cổng. Trả 200 `"Tra cứu trạng thái xử lý giao dịch thành công"` với `TrangThaiYeuCau { maYeuCau, maThongBaoPhi, kyTinhPhi, maCanHo, soTien, taoLuc, hetHanLuc, trangThai (hiển thị), maGiaoDich?, trangThaiGiaoDich?, coBienNhan }`. Không trả `ketQuaDoiSoat` hay tham số thô. `maCanHo`, `kyTinhPhi` đọc qua `CongNoThongBaoPhiService.doc`. **Ngoại lệ có chủ đích** so với 0025 AC-9 và 0027 AC-16 (cư dân không thấy giao dịch `'Đã hủy'`): ở đây cư dân thấy `trangThaiGiaoDich = 'Đã hủy'` của chính yêu cầu, vì họ cần biết khoản đã trả bị hủy để chờ hoàn tiền; lịch sử nộp của 0025 giữ nguyên luật cũ.

*Biên nhận (API-UC05-05)*

- **AC-12**: Trong transaction xác nhận của 0027 AC-10, sau `ghiDaThu`, mọi giao dịch vừa thành `'Thành công'` (mọi phương thức) được cấp đúng một biên nhận: lấy `nextval('seq_bien_nhan_dien_tu')`, dựng `NoiDungBienNhan` (record cố định thứ tự trường: `maBienNhan, maGiaoDich, maThongBaoPhi, kyTinhPhi, maCanHo, maToaNha, maCuDan, hoTenNguoiNop, phuongThuc, thamChieu, soTien, soTienDaThuSau, duNoConLaiSau, maKeToanXacNhan, hoTenKeToanXacNhan, ngayCap`), tuần tự hóa một lần thành JSON gọn lưu vào `noi_dung_bien_nhan`, `ma_kiem_tra` là HMAC SHA256 (hex thường) trên các byte UTF-8 của đúng chuỗi đó bằng `app.thanh-toan.bien-nhan.khoa`, `so_tien_xac_nhan = so_tien_giao_dich`. Quy tắc tuần tự hóa (một `JsonMapper` riêng của `CapBienNhanService`, không dùng mapper chung của Spring): thứ tự trường theo record; trường không có giá trị vẫn ghi `null`; tiền ghi số nguyên (`long`); chuỗi đã NFC; `ngayCap` là `bayGio` của transaction xác nhận cắt tới giây, ghi ISO 8601 UTC (`2026-12-02T03:04:05Z`), và **cùng giá trị đã cắt** lưu vào `ngay_cap`. `maKeToanXacNhan` là người gọi; `hoTenNguoiNop`, `hoTenKeToanXacNhan` không tìm thấy thì `null`, không ném lỗi (lỗi ở bước cấp biên nhận làm rollback cả xác nhận). `UNIQUE (ma_giao_dich)` có sẵn chặn cấp hai lần. Nhật ký `THANHTOAN_XAC_NHAN_GACH_NO` của 0027 thêm `maBienNhan`. Giao dịch đã `'Thành công'` trước tính năng này không có biên nhận và không được cấp bù.
- **AC-13**: `GET /api/v1/payments/{transactionId}/receipt`, `@ChoPhep({CU_DAN, KE_TOAN})`, `transactionId` là `maGiaoDich` (`GD` + 8 số). Phạm vi như AC-11 (theo thông báo của giao dịch). Không có giao dịch, ngoài phạm vi, hoặc chưa có biên nhận: 404. Trả 200 `"Lấy biên nhận điện tử thành công"` với `BienNhan { maBienNhan, ngayCap, noiDung: NoiDungBienNhan, maKiemTra, hopLe, trangThaiGiaoDich }`: `noiDung` đọc lại từ JSON đã lưu (không dựng lại từ dữ liệu hiện tại), `hopLe` là kết quả tính lại HMAC so với `ma_kiem_tra`, `trangThaiGiaoDich` lấy từ giao dịch (`'Đã hủy'` khi đã hủy sau gạch). Cư dân thấy họ tên người nộp, người xác nhận và trạng thái `'Đã hủy'` trên biên nhận: **ngoại lệ có chủ đích** so với lịch sử nộp của 0025, vì đây là chứng từ của chính khoản đó.
- **AC-14**: Sau commit của xác nhận, sự kiện `BienNhanDaCap(maGiaoDich)` được xử lý bằng `@TransactionalEventListener(AFTER_COMMIT)` trên `emailExecutor`: đọc email của người nộp qua `CuTruDinhDanhService.chiTietCuDanTheoMa`; không có email thì bỏ qua; có thì gửi qua `EmailSender` thư `"Biên nhận thanh toán {maBienNhan}"` gồm số tiền, kỳ, căn (đọc từ `noi_dung_bien_nhan` đã lưu, không đọc dữ liệu hiện tại) và link `app.public-url + "/bien-nhan/{maGiaoDich}"`. Gửi lỗi chỉ log WARN, không thử lại, không ảnh hưởng gạch nợ.

*Hủy giao dịch cổng (sửa 0027 AC-12)*

- **AC-15**: `POST /api/v1/reconciliation/{transactionId}/cancel` nhận cả giao dịch phương thức cổng, với đúng luồng và kết quả của 0027 AC-12 (từ `'Đang xác minh'`, hoặc từ `'Thành công'` thì dư nợ tăng lại). Chỉ `'Chuyển khoản'` còn trả 422 `THANHTOAN_KHONG_PHAI_TIEN_MAT`, message đổi thành `"Chỉ hủy được giao dịch tiền mặt hoặc cổng thanh toán"`. Hủy không gọi cổng; hoàn tiền làm tay trên trang merchant VNPAY và ghi trong `lyDo`. Yêu cầu giữ `'Đã thanh toán'`; biên nhận (nếu có) hiện `trangThaiGiaoDich = 'Đã hủy'`.

*Nhật ký, bất biến, dữ liệu*

- **AC-16**: Nhật ký qua `NhatKyService` sau commit: `THANHTOAN_TAO_YEU_CAU` (đối tượng `YeuCauThanhToanCong:TT...`, chi tiết thông báo, số tiền, hạn; chỉ khi tạo mới) và `THANHTOAN_NHAN_IPN` (người thực hiện `null`, cùng đối tượng, chi tiết `ketQua` là `THANH_CONG`, `THAT_BAI` hoặc `SAI_SO_TIEN`, `rspCode`, `maGiaoDich?`, `maGiaoDichCong`, `vnpResponseCode`); IPN `97`, `01`, `02`, `99` không ghi. Không ghi số thẻ hay dữ liệu nhạy cảm (VNPAY không gửi số thẻ; `vnp_CardType` được phép).
- **AC-17**: Bất biến tiền của 0027 AC-18 vẫn đúng sau mọi thao tác của tính năng này. Yêu cầu và IPN không bao giờ ghi `thong_bao_phi`; chỉ xác nhận và hủy của 0027 đổi số đã thu.
- **AC-18**: Migration `V30` theo *Data model sketch*, chạy được trên DB dev đã có seed. `R__seed_10_thanh_toan_truc_tuyen.sql` thêm `TT90000001` `'Đã thanh toán'` cho thông báo thu được mới nhất (`ky_tinh_phi` lớn nhất) của `A-0101` có *có thể thu* lớn hơn 0, tính trong SQL sau các dòng `PT` và `SEED-GD-*` đã có; `so_tien` bằng có thể thu đó, kèm giao dịch cổng `'Đang xác minh'` cùng số tiền, người nộp `0900000006` (chủ căn `A-0101`). Trên DB mới seed, dòng được chọn là kỳ `2026-04` của `A-0101`: dư nợ 304.000, `PT90000003` đang chờ 100.000, nên `so_tien = 204.000` và `vnp_Amount = 20400000`. Kỳ đó còn đúng 0 có thể thu sau khi seed; chạy đối soát cho `TT90000001` ra `'Chênh lệch'` (204.000 khác dư nợ 304.000), đúng ca cư dân trả phần còn lại trong lúc phiếu tiền mặt còn chờ. `thoi_gian_giao_dich` 2026-05-20 21:05 (+07) nằm sau `PT90000003`, nên dòng này đứng cuối lịch sử nộp của kỳ. (Bản trước chọn `A-0201`, nhưng seed 09 để kỳ 2026-03 của căn này bị `SEED-GD-004` giữ hết và kỳ 2026-04 là bản nháp, nên seed không chèn gì trên DB mới; xem `rationale.md`, mục *Sửa AC-18*.) Một câu dùng CTE: chèn giao dịch trước (`ma_tham_chieu_hoa_don = 'TT90000001'`), rồi chèn yêu cầu với `ma_giao_dich` vừa sinh; `tao_luc`, `het_han_luc`, `phan_hoi_luc` là mốc cố định trong quá khứ viết trong file. Chạy lại không chèn trùng (`NOT EXISTS` theo tham chiếu `TT90000001`). Không có thông báo nào như vậy thì không chèn gì (an toàn cho DB đã đổi tay), nhưng trên DB mới seed thì dòng này phải có, và một test khẳng định điều đó. DB nào đã có `TT90000001` từ bản seed cũ (gắn `A-0201`) giữ nguyên dòng đó vì `NOT EXISTS`; muốn có dữ liệu mới thì dựng lại DB. Test seed bất biến tiền vẫn đạt.

*Giao diện*

- **AC-19**: Trang `/phi-cua-toi` thêm khối "Cần thanh toán" ở trên bảng của 0025, đọc AC-1: mỗi kỳ một dòng `Căn hộ | Kỳ | Dư nợ | Hạn thanh toán | ` nút. Nút là "Thanh toán {coTheTra}" khi `coTheTra > 0` và không có yêu cầu mở; "Tiếp tục thanh toán" (tới `urlThanhToan` cũ) khi có; khi `coTheTra = 0` hiện chữ "Đang chờ xác minh" thay nút. Bấm gọi AC-2 rồi `window.location.assign(urlThanhToan)`; nút khóa trong lúc chờ. Danh sách rỗng thì ẩn khối.
- **AC-20**: Trang `/phi-cua-toi/ket-qua-thanh-toan` đọc `vnp_TxnRef` trên URL, gọi AC-11 mỗi 2 giây tối đa 15 lần, dừng khi trạng thái là `'Đã thanh toán'` hoặc `'Thất bại'` (`'Chờ thanh toán'` và `'Hết hạn'` vẫn hỏi tiếp, vì IPN có thể về sau giờ hết hạn). Hiện qua vùng `aria-live="polite"`: `'Đã thanh toán'` với giao dịch `'Đang xác minh'` thì "Đã nhận tiền, đang chờ kế toán xác minh"; với `'Thành công'` thì "Thanh toán đã được xác nhận" kèm link biên nhận; với `'Đã hủy'` thì "Khoản thanh toán đã bị hủy, kế toán sẽ liên hệ hoàn tiền"; `'Thất bại'` thì "Thanh toán không thành công"; hết 15 lần mà vẫn `'Hết hạn'` thì "Yêu cầu đã hết hạn. Nếu tài khoản đã bị trừ tiền, kế toán sẽ xác minh, vui lòng kiểm tra lại sau"; vẫn `'Chờ thanh toán'` thì "Chưa nhận được kết quả từ cổng, vui lòng kiểm tra lại sau". Hai câu cuối kèm nút thử lại. Không bao giờ dựa vào `vnp_ResponseCode` trên URL để báo thành công. Thiếu `vnp_TxnRef` hoặc 404 thì "Không tìm thấy yêu cầu thanh toán". Có link về `/phi-cua-toi`.
- **AC-21**: Trang `/thanh-toan/gia-lap?maYeuCau` (CU_DAN) hiện nhãn rõ "Cổng thanh toán giả lập (không trừ tiền thật)", mã yêu cầu, kỳ, số tiền, hạn (từ AC-11), hai nút "Thanh toán thành công" và "Thanh toán thất bại" gọi AC-10 rồi chuyển tới `urlQuayVe`.
- **AC-22**: Trang `/bien-nhan/[maGiaoDich]` (CU_DAN và KE_TOAN, không có mục menu) hiện `BienNhan` dạng chứng từ in được, có nút "In biên nhận" (`window.print()`, CSS in ẩn khung app), dòng "Mã kiểm tra: {maKiemTra}" kèm "Hợp lệ" hoặc cảnh báo "Biên nhận không khớp mã kiểm tra" khi `hopLe = false`, và dải cảnh báo "Giao dịch đã bị hủy" khi `trangThaiGiaoDich = 'Đã hủy'`. 404 hiện "Không tìm thấy biên nhận". Lịch sử nộp ở chi tiết thông báo (0025) và bảng `/doi-soat` có link "Biên nhận" trên dòng `'Thành công'`; nút "Hủy" của `/doi-soat` hiện cả với dòng phương thức cổng.
- **AC-23**: Mọi màn hình đạt WCAG AA (bàn phím, focus thấy được, nhãn, lỗi gắn ô, `aria-live` cho trạng thái); `THANHTOAN_KHONG_CON_NO` có thông báo trong `error-messages.ts`; các trang mới khai trong `muc-chuc-nang.ts` (không thêm mục menu).

**Ghi chú về đặc tả gốc**: body mẫu của năm API UC05 trong `docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx` là khung điền sẵn (`maDinhDanh`, `trangThai`, `capNhatLuc`). Spec này giữ path của năm API, đổi method của webhook từ POST sang GET vì IPN của VNPAY gọi bằng GET, và định nghĩa lại body như trên. `{transactionId}` của UC05-04 là mã yêu cầu `TT`, của UC05-05 là mã giao dịch `GD`.

## Decision

**Chosen option**: Option 1: yêu cầu cổng ở bảng riêng `yeu_cau_thanh_toan_cong`, chỉ IPN hợp lệ mới chèn giao dịch vào bảng của 0027; VNPAY sandbox và cổng giả lập là hai cài đặt sau một interface; gạch nợ vẫn do kế toán xác nhận; biên nhận ký HMAC cấp trong transaction xác nhận cho mọi nguồn.

**Các quyết định nhỏ đã chốt khi viết** (lựa chọn, lý do, phương án thua):
- **Interface `CongThanhToan`** (`String dungUrl(YeuCauCong yc, String ipKhach)`, `boolean kiemChuKy(Map<String,String> thamSo)`, `String maMerchant()`), hai cài đặt `VnpayCong` và `GiaLapCong` chọn bằng `@ConditionalOnProperty("app.thanh-toan.cong")`. Cả hai dùng chung lớp `KyVnpay` (sắp tham số, mã hóa URL, HMAC SHA512), khác khóa và URL gốc. Đúng luật interface của `AGENTS.md` (có hai cài đặt). Thua: một lớp có cờ `if (giaLap)`, trộn hai đường.
- **Khóa của cổng giả lập sinh lúc khởi động** (32 byte `SecureRandom`): chỉ chính tiến trình ký và kiểm, nên không cần biến môi trường. Thua: biến cấu hình riêng, thêm một bí mật phải quản lý mà không đem lại gì.
- **Thứ tự khóa**: dòng `thong_bao_phi` (qua `khoaDeThu`) → dòng `yeu_cau_thanh_toan_cong` (`FOR UPDATE`) → giao dịch. Tạo yêu cầu và IPN không lấy `KHOA_TINH_PHI`. Đúng luật khóa duy nhất của 0027 nên không có deadlock với lập phiếu, xác nhận, phát hành.
- **Hết hạn ghi lười dưới khóa** (không job nền): chỉ tạo yêu cầu mới đổi `'Chờ thanh toán'` quá hạn thành `'Hết hạn'`; đọc thì suy ra. UNIQUE một phần đứng vững vì dòng quá hạn luôn được dọn trước khi chèn, dưới cùng khóa thông báo.
- **Hai hàm tổng chờ trong `GiaoDichGhi`**: `tongGiaoDichCho(String[] ma)` (câu SQL hiện tại, đổi tên) cho *có thể trả* và `soGiaoDichCho`; `tongDangCho(String[] ma, Instant bayGio)` cộng thêm `so_tien` của yêu cầu `'Chờ thanh toán' AND het_han_luc > :bayGio` (cùng ranh giới với *yêu cầu mở*), dùng cho `LapPhieuService` và `ChuanBiLapPhieuService` (lấy `bayGio` một lần mỗi request qua `ThoiDiem`). Thua: một hàm trả một bản đồ, không cho được cả hai con số; hay kiểm riêng trong lập phiếu, hai chỗ tính "có thể thu" sẽ lệch nhau.
- **Webhook là ngoại lệ duy nhất của quy ước response**: controller `WebhookController` trả `PhanHoiIpn` record, tự bắt `Exception` và trả `99` (transaction đã rollback, VNPAY gửi lại). Ghi rõ trong Javadoc và trong `thanhtoan/AGENTS.md` để không ai "sửa cho đúng quy ước". Thua: bọc `ApiResponse`, VNPAY coi mọi phản hồi là lỗi và gửi lại mãi.
- **Không giới hạn tần suất webhook, không danh sách IP**: theo lựa chọn của bạn, chữ ký HMAC là lớp chặn; sai chữ ký không ghi DB nên không bị ghi rác. Ghi ở Consequences.
- **Gói**: lớp mới nằm trong `thanhtoan` (`controller`, `service`, `repository`, `dto`, thêm gói con `thanhtoan.cong` cho `CongThanhToan`, `VnpayCong`, `GiaLapCong`, `KyVnpay`, `ThanhToanCongProperties`). Service chia theo trách nhiệm: `PhiCanTraService`, `TaoYeuCauService`, `XuLyIpnService`, `GiaLapService`, `TrangThaiYeuCauService`, `CapBienNhanService` (gọi từ `XacNhanService`), `BienNhanService` (đọc), `EmailBienNhanListener`.
- **Thời gian giao dịch cổng là lúc nhận IPN** (`bayGio`), không phải `vnp_PayDate`: đồng hồ của hệ thống là nguồn giờ duy nhất (luật `Clock`); `vnp_PayDate` còn trong `tham_so_phan_hoi`.
- **Người nộp của giao dịch cổng là người tạo yêu cầu**: cư dân khác bấm lại nhận yêu cầu cũ (AC-3) nên người nộp có thể không phải người thực sự trả. Chấp nhận, vì cả hai cùng căn và chỉ có một đơn mở mỗi kỳ.
- **Biên nhận ký trên đúng chuỗi đã lưu**, không ký lại từ đối tượng: tránh lệch do thứ tự trường hay định dạng số khi đọc lại. Khóa HMAC biên nhận cố định qua cấu hình (khác khóa VNPAY), đổi khóa làm biên nhận cũ hiện `hopLe = false`.
- **Trang kết quả hỏi lại tối đa 30 giây**, không gọi `querydr` của VNPAY (theo lựa chọn của bạn); IPN chậm hơn thì cư dân xem lại trên `/phi-cua-toi`.
- **Gán lại thông báo cho giao dịch `'Không tìm thấy hóa đơn'`**: để sau (Deferred), vì giao dịch cổng luôn có thông báo.

## Rationale

Reasoning and options: see [rationale.md](rationale.md).

## Feature design

**Data model sketch** (một migration `V30__thanh_toan_truc_tuyen.sql`):

| Bảng | Cột hoặc ràng buộc | Kiểu, null | Ghi chú |
|---|---|---|---|
| `yeu_cau_thanh_toan_cong` (mới) | `ma_yeu_cau` | PK `VARCHAR(30)`, `DEFAULT 'TT' \|\| lpad(nextval('seq_yeu_cau_thanh_toan_cong')::text, 8, '0')`, CHECK `^TT[0-9]{8}$` | ứng dụng lấy `nextval` trước để dựng URL rồi chèn tường minh |
| | `ma_thong_bao_phi` | `VARCHAR(30) NOT NULL`, FK `thong_bao_phi`, index | |
| | `ma_cu_dan` | `VARCHAR(30) NOT NULL`, FK `cu_dan`, index | người tạo, thành người nộp |
| | `so_tien` | `NUMERIC(15,2) NOT NULL`, CHECK `> 0` và `= trunc(so_tien)` | |
| | `tao_luc`, `het_han_luc` | `TIMESTAMPTZ NOT NULL`, CHECK `het_han_luc > tao_luc` | |
| | `trang_thai` | `VARCHAR(30) NOT NULL`, CHECK `IN ('Chờ thanh toán', 'Đã thanh toán', 'Thất bại', 'Hết hạn')` | |
| | `url_thanh_toan` | `TEXT NOT NULL` | không chứa bí mật (chỉ chữ ký) |
| | `ma_giao_dich` | `VARCHAR(30) NULL UNIQUE`, FK `giao_dich_thanh_toan` | |
| | `ma_phan_hoi_cong` | `VARCHAR(10) NULL` | `vnp_ResponseCode` |
| | `ma_giao_dich_cong` | `VARCHAR(30) NULL` | `vnp_TransactionNo` |
| | `ngan_hang` | `VARCHAR(30) NULL` | `vnp_BankCode` |
| | `phan_hoi_luc` | `TIMESTAMPTZ NULL` | |
| | `tham_so_phan_hoi` | `JSONB NULL` | tham số IPN trừ chữ ký |
| | `chk_yctt_da_thanh_toan` | `(trang_thai = 'Đã thanh toán') = (ma_giao_dich IS NOT NULL)` | |
| | `uq_yctt_dang_mo` | UNIQUE index một phần `(ma_thong_bao_phi) WHERE trang_thai = 'Chờ thanh toán'` | |
| sequence | `seq_yeu_cau_thanh_toan_cong` | `bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE` | seed dùng vùng `TT9xxxxxxx` |
| `giao_dich_thanh_toan` | `chk_gdt_cong` | `phuong_thuc_thanh_toan <> 'Trực tuyến (Cổng thanh toán)' OR (ma_tham_chieu_hoa_don ~ '^TT[0-9]{8}$' AND ma_thong_bao_phi IS NOT NULL)` | |
| | `uq_gdt_tham_chieu_cong` | UNIQUE index một phần `(ma_tham_chieu_hoa_don) WHERE phuong_thuc_thanh_toan = 'Trực tuyến (Cổng thanh toán)'` | lớp chặn cuối của AC-9 |
| | thay `chk_gdt_huy` | `DROP CONSTRAINT chk_gdt_huy`, rồi `ADD` cùng tên: `phuong_thuc_thanh_toan = 'Chuyển khoản' OR (trang_thai_giao_dich = 'Đã hủy') = (ly_do_huy IS NOT NULL AND ma_ke_toan_huy IS NOT NULL AND huy_luc IS NOT NULL)` | áp cho tiền mặt và cổng |
| | thay `chk_gdt_xac_nhan_tien_mat` | `DROP CONSTRAINT chk_gdt_xac_nhan_tien_mat`, `ADD CONSTRAINT chk_gdt_xac_nhan CHECK (phuong_thuc_thanh_toan = 'Chuyển khoản' OR trang_thai_giao_dich <> 'Thành công' OR (ma_ke_toan_doi_soat IS NOT NULL AND thoi_gian_doi_soat IS NOT NULL))` | áp cho tiền mặt và cổng |
| `bien_nhan_dien_tu` | `ma_kiem_tra` | `VARCHAR(64) NOT NULL`, CHECK `^[0-9a-f]{64}$` | trước khi thêm, `RAISE EXCEPTION` nếu bảng có dòng (như V29 làm); hiện bảng rỗng |
| | `chk_bien_nhan_sotien_nguyen` | `so_tien_xac_nhan = trunc(so_tien_xac_nhan)` | |

Quan hệ: `thong_bao_phi` 1:N yêu cầu; `cu_dan` 1:N yêu cầu; yêu cầu 1:0..1 giao dịch (qua `ma_giao_dich` UNIQUE, và ngược lại qua tham chiếu `TT`); giao dịch 1:0..1 biên nhận (UNIQUE có sẵn).

**State transitions**:

```
Yêu cầu:  (tạo) → Chờ thanh toán
          Chờ thanh toán ── IPN thành công ──→ Đã thanh toán   (chèn giao dịch)
          Chờ thanh toán ── IPN thất bại ───→ Thất bại
          Chờ thanh toán ── quá hạn, khi tạo yêu cầu mới ──→ Hết hạn
          Hết hạn | Thất bại ── IPN thành công trễ ──→ Đã thanh toán  (tiền đã về)
          Hết hạn ── IPN thất bại ──→ Thất bại
          Đã thanh toán: cuối
Giao dịch cổng: Đang xác minh → (0027) Thành công | Đã hủy;  Thành công → Đã hủy (hoàn tay)
Biên nhận: cấp một lần khi giao dịch vào Thành công; không đổi sau đó
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/resident/billing-notices/unpaid` | GET | (không) | `PhiCanTra` | `CU_DAN` | 401, 403 |
| `/api/v1/payments/create-intent` | POST | `maThongBaoPhi` | 201 hoặc 200 `YeuCauThanhToan` | `CU_DAN` | 400, 403, 404, 422 `KHONG_CON_NO` |
| `/api/v1/payments/webhook` | GET | `vnp_*` | 200 `{RspCode, Message}` | `@CongKhai`, chữ ký HMAC | `97`, `01`, `02`, `04`, `99` trong body |
| `/api/v1/payments/simulator/{maYeuCau}` | POST | `ketQua` | `{ rspCode, urlQuayVe }` | `CU_DAN`, chỉ khi `gia-lap` | 400, 404 |
| `/api/v1/payments/status/{transactionId}` | GET | `maYeuCau` | `TrangThaiYeuCau` | `CU_DAN` (phạm vi), `KE_TOAN` | 404 |
| `/api/v1/payments/{transactionId}/receipt` | GET | `maGiaoDich` | `BienNhan` | `CU_DAN` (phạm vi), `KE_TOAN` | 404 |
| `/api/v1/reconciliation/{transactionId}/cancel` (sửa) | POST | `lyDo` | `KetQuaXacNhan` | `KE_TOAN` | 422 `KHONG_PHAI_TIEN_MAT` chỉ với chuyển khoản |
| `/api/v1/reconciliation/{transactionId}/confirm` (sửa) | PUT | như 0027 | như 0027, thêm cấp biên nhận | `KE_TOAN` | như 0027 |

Route cố định `/api/v1/payments/create-intent`, `/webhook`, `/status/...`, `/simulator/...`, `/cash-collection/...` không lẫn với `/{transactionId}/receipt` vì biến đường dẫn chỉ ở đoạn đầu và đoạn sau cố định là `receipt`. Mã lỗi mới trong `ThanhToanErrorCodes`: `THANHTOAN_KHONG_CON_NO` (422).

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Phí cần trả | tập căn | `PhamViTruyCap.maCanHo` của người gọi |
| Phí cần trả | thông báo, dư nợ, hạn, trạng thái hiển thị | `CongNoThongBaoPhiService.conNoCuaCan(maCanHo, homNay)` cho từng căn |
| Phí cần trả | lọc `du_no_con_lai > 0` | trong `PhiCanTraService` trên kết quả của `conNoCuaCan` |
| Phí cần trả | `soGiaoDichCho` | `GiaoDichGhi.tongGiaoDichCho` (không gồm yêu cầu) |
| Phí cần trả | `yeuCauDangMo` | `yeu_cau_thanh_toan_cong` mở theo `bayGio`, đọc theo lô mã thông báo |
| Tạo yêu cầu | người nộp | `CuTruDinhDanhService.maCuDanCua(phamVi.maNguoiDung())` |
| Tạo yêu cầu | thông báo xem được, trạng thái phát hành | ảnh chụp `khoaDeThu` (gồm `maCanHo`, `trangThaiPhatHanh`) so với `phamVi.maCanHo` |
| Tạo yêu cầu | `so_tien` | `du_no_con_lai` từ `khoaDeThu` trừ giao dịch chờ (yêu cầu mở khác đã bị loại vì luật một đơn mở) |
| Tạo yêu cầu | `maYeuCau` | `nextval('seq_yeu_cau_thanh_toan_cong')` |
| Tạo yêu cầu | `tao_luc`, `het_han_luc` | `Clock` (`bayGio`), cộng hằng `Duration.ofMinutes(15)` |
| Tạo yêu cầu | `vnp_CreateDate`, `vnp_ExpireDate` | `tao_luc`, `het_han_luc` đổi sang `Asia/Ho_Chi_Minh` (VNPAY đòi GMT+7, không theo `app.timezone`) |
| Tạo yêu cầu | `vnp_IpAddr` | `HttpServletRequest.getRemoteAddr()` (IP kết nối, không tin `X-Forwarded-For`, theo spec 0029) |
| Tạo yêu cầu | `vnp_ReturnUrl`, URL giả lập | `app.public-url` |
| Tạo yêu cầu | `vnp_TmnCode`, khóa, URL cổng | `ThanhToanCongProperties` từ biến môi trường |
| IPN | yêu cầu, thông báo | `vnp_TxnRef` → `yeu_cau_thanh_toan_cong` |
| IPN | thành công hay thất bại | `vnp_ResponseCode`, `vnp_TransactionStatus` |
| IPN | số tiền đúng | `so_tien × 100` so với `vnp_Amount` |
| IPN | `thoi_gian_giao_dich`, `phan_hoi_luc` | `Clock` |
| Giả lập | tham số IPN | dựng trong `GiaLapService` từ yêu cầu, `bayGio` và `ketQua` |
| Trạng thái | `trangThai` hiển thị | cột trạng thái và `het_han_luc` so với `bayGio` |
| Trạng thái | `maGiaoDich`, `trangThaiGiaoDich`, `coBienNhan` | `ma_giao_dich` của yêu cầu, join giao dịch và biên nhận |
| Cấp biên nhận | `soTienDaThuSau`, `duNoConLaiSau` | ảnh chụp do `ghiDaThu` trả trong xác nhận |
| Cấp biên nhận | `hoTenNguoiNop` | `chiTietCuDanTheoMa`; không thấy thì `null` |
| Cấp biên nhận | `maKeToanXacNhan`, `hoTenKeToanXacNhan` | người gọi xác nhận; họ tên qua `hoTenKeToanTheoMa`, không thấy thì `null` |
| Cấp biên nhận | `ngayCap`, `ngay_cap` | `bayGio` của transaction xác nhận, cắt tới giây |
| Cấp biên nhận | `kyTinhPhi`, `maCanHo` | ảnh chụp `CongNo` của xác nhận |
| Cấp biên nhận | `maToaNha` | câu đọc mới `GiaoDichQuery.toaNhaCuaGiaoDich(maGiaoDich)` trong `thanhtoan`: join chỉ đọc thông báo, căn, tầng hoặc khu theo cách `GiaoDichQuery` đang lọc tòa |
| Cấp biên nhận | `thamChieu` | `ma_tham_chieu_hoa_don` (`PT` hay `TT` hay tham chiếu chuyển khoản) |
| Cấp biên nhận | `ma_kiem_tra` | HMAC SHA256 bằng `app.thanh-toan.bien-nhan.khoa` |
| Xem biên nhận | `hopLe` | tính lại HMAC trên `noi_dung_bien_nhan` |
| Xem biên nhận | `trangThaiGiaoDich` | giao dịch hiện tại |
| Email | địa chỉ | `ThongTinCuDan.email` của `ma_cu_dan` trên giao dịch |
| Email | số tiền, kỳ, căn | `noi_dung_bien_nhan` đã lưu |
| Email | link | `app.public-url + "/bien-nhan/{maGiaoDich}"` |
| Trang kết quả | mã yêu cầu | `vnp_TxnRef` trên URL quay về |

**Key invariants**:
- Mỗi thông báo có tối đa một yêu cầu `'Chờ thanh toán'` (UNIQUE một phần, dọn dòng quá hạn dưới khóa thông báo).
- Mỗi yêu cầu sinh tối đa một giao dịch; mỗi tham chiếu `TT` xuất hiện tối đa một lần trong giao dịch cổng (UNIQUE một phần).
- Chỉ IPN đúng chữ ký mới chèn giao dịch cổng hoặc đổi trạng thái yêu cầu. Return URL và trang kết quả không ghi gì.
- Tổng số đang chờ (giao dịch chờ và yêu cầu mở) cộng số đã thu không vượt `tong_tien_phai_thu` khi mọi nguồn đi qua tạo yêu cầu hoặc lập phiếu; chỉ IPN thành công trễ có thể làm vượt, và xác nhận chặn nó (0027 AC-9).
- Mỗi giao dịch `'Thành công'` được xác nhận từ khi có tính năng này có đúng một biên nhận; `noi_dung_bien_nhan` không bao giờ bị sửa.
- Thứ tự khóa: `thong_bao_phi` theo mã tăng dần → yêu cầu → giao dịch; không lấy `KHOA_TINH_PHI`.
- Bất biến tiền của 0027 AC-18.

**Security model**:
- Phí cần trả, tạo yêu cầu, giả lập: chỉ `CU_DAN`, giới hạn theo `phamVi.maCanHo` (căn đang cư trú hợp lệ hôm nay). Ngoài phạm vi trả 404 giống không tồn tại (không lộ mã của căn khác).
- Trạng thái, biên nhận: `KE_TOAN` xem mọi; `CU_DAN` chỉ trong phạm vi căn. Người có cả hai vai trò dùng quyền rộng hơn.
- Webhook: công khai; xác thực duy nhất là HMAC SHA512 với `VNPAY_HASH_SECRET` và `vnp_TmnCode` khớp, so sánh thời gian hằng. Sai chữ ký không ghi DB, không lộ lý do chi tiết ngoài `97`.
- Bí mật (`VNPAY_HASH_SECRET`, khóa biên nhận) chỉ ở biến môi trường, không log, không trả về. URL thanh toán chỉ chứa chữ ký nên lưu DB được.
- Dữ liệu tài chính cá nhân: mọi thao tác ghi có nhật ký kiểm toán (AC-16). VNPAY xử lý thẻ trên trang của họ nên hệ thống không chạm dữ liệu thẻ (không thuộc phạm vi PCI DSS). Không có chuẩn tuân thủ bắt buộc ngoài đồ án.

**Configuration required** (khai trong `ThanhToanCongProperties`, `@Validated`; profile `prod` không có giá trị mặc định, thiếu thì không khởi động như mẫu của spec 0010):
- `APP_THANH_TOAN_CONG` (`app.thanh-toan.cong`): `gia-lap` hoặc `vnpay`. Dev và test mặc định `gia-lap`; `docker-compose.prod.yml` đặt rõ `gia-lap`.
- `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_PAY_URL` (sandbox `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html`): bắt buộc khi `vnpay`.
- `APP_BIEN_NHAN_KHOA` (`app.thanh-toan.bien-nhan.khoa`): khóa HMAC biên nhận, ít nhất 32 ký tự, bắt buộc ở `prod`, dev có giá trị mặc định cố định ghi rõ "chỉ dùng cho dev".
- Điều kiện trước khi chạy `vnpay`: đăng ký merchant sandbox VNPAY, và khai IPN URL `{APP_PUBLIC_URL}/api/v1/payments/webhook` trên trang merchant (frontend chuyển `/api` sang backend qua rewrites); máy dev cần tunnel công khai.

**Critical test scenarios**:
- Happy path (dữ liệu tự dựng qua `TinhPhiTestBase`, cổng `gia-lap`): cư dân xem phí cần trả, tạo yêu cầu 201, giả lập thành công trả `00`, giao dịch cổng `'Đang xác minh'` xuất hiện trong danh sách đối soát, kế toán chạy đối soát ra Khớp, xác nhận, thông báo `'Đã thanh toán'`, biên nhận có `hopLe = true`, email được gửi qua `EmailSender` giả, nhật ký có các loại mới, verifies **AC-1**, **AC-2**, **AC-3**, **AC-8**, **AC-10**, **AC-12**, **AC-13**, **AC-14**, **AC-16**, **AC-17**
- Chữ ký: IPN thật (dựng bằng `KyVnpay` với khóa test của `VnpayCong`) đúng chữ ký `00`; sửa một tham số thì `97` và DB không đổi; sai `vnp_TmnCode` `97`; sai số tiền `04` và yêu cầu giữ trạng thái, verifies **AC-5**, **AC-6**, **AC-7**
- Lặp và đồng thời (Testcontainers, hai luồng thật): hai IPN thành công cùng `vnp_TxnRef` song song cho đúng một giao dịch; tuần tự cho `00` rồi `02`; IPN thất bại sau thành công trả `02`, verifies **AC-8**, **AC-9**
- Giữ chỗ: yêu cầu mở 604000 làm lập phiếu tiền mặt 1000 bị 422 `VUOT_DU_NO`; tiến `Clock` qua 15 phút thì tạo yêu cầu mới đánh dấu cũ `'Hết hạn'` và lập phiếu lại được; bấm tạo lần hai khi còn hạn trả 200 cùng `maYeuCau` và `urlThanhToan`, verifies **AC-3**, **AC-4**
- IPN trễ: yêu cầu hết hạn, kế toán đã thu đủ tiền mặt, IPN thành công về sau vẫn chèn giao dịch, đối soát ra Chênh lệch, xác nhận 422 `VUOT_DU_NO`, kế toán hủy giao dịch cổng thành công, số đã thu không đổi, verifies **AC-8**, **AC-15**, **AC-17**
- Thất bại: IPN thất bại đổi yêu cầu sang `'Thất bại'`, không có giao dịch, số đã thu không đổi; tạo yêu cầu mới sau đó được, verifies **AC-8**, **AC-9**
- Biên nhận cho tiền mặt: xác nhận phiếu PT cấp biên nhận; hủy sau gạch thì biên nhận hiện `'Đã hủy'`; sửa tay `noi_dung_bien_nhan` trong DB thì `hopLe = false`; giao dịch seed `'Thành công'` cũ trả 404, verifies **AC-12**, **AC-13**, **AC-15**
- Email: người nộp không có email thì không gửi và xác nhận vẫn 200; `EmailSender` ném lỗi thì gạch nợ vẫn còn, verifies **AC-14**
- Phân quyền: cư dân `0900000007` (`A-0201`) tạo yêu cầu cho thông báo của `A-0101` nhận 404, xem trạng thái và biên nhận của `A-0101` nhận 404; kế toán gọi create-intent nhận 403; BQT gọi status nhận 403; `PhanQuyenCoverageTest` đạt với webhook `@CongKhai`; ở cổng `vnpay` đường giả lập trả 404, verifies **AC-2**, **AC-10**, **AC-11**, **AC-13**
- Cấu hình: profile `prod` thiếu `APP_THANH_TOAN_CONG`, hoặc chọn `vnpay` thiếu `VNPAY_HASH_SECRET`, hoặc thiếu `APP_BIEN_NHAN_KHOA` thì context không khởi động, verifies **AC-5**, **AC-12**
- Migration và seed: `V30` chạy trên DB có seed, CHECK mới đạt, verifies **AC-18**
- Seed `TT90000001` (test chạy với `SeedTestcontainersConfiguration`): có đúng một yêu cầu `TT90000001` `'Đã thanh toán'` gắn kỳ `2026-04` của `A-0101`, `so_tien = 204000`, giao dịch cổng `'Đang xác minh'` 204.000 của người nộp `0900000006`, `ma_giao_dich` của yêu cầu trỏ đúng giao dịch đó. `doiSoatPhanLoaiDuLieuMau` sửa thành `soGiaoDich = 4`, `khop = 1`, `chenhLech = 2`, `khongTimThay = 1`, và `TT90000001` ra `'Chênh lệch'`; chạy lại vẫn vậy. `TraCuuThongBaoPhiIntegrationTest`: lịch sử nộp kỳ `2026-04` của `A-0101` dài thêm một dòng ở mọi góc nhìn đang đếm (nhân viên từ 3 lên 4, cư dân thêm một), dòng cuối là giao dịch cổng `'Đang xác minh'`. Mọi test khác dùng thông báo `2031-xx` tự dựng nên không đổi. Test này phải đỏ trên seed cũ trước khi sửa, verifies **AC-18**
- Giao diện (Vitest): khối "Cần thanh toán" hiện ba trạng thái nút; trang kết quả dừng hỏi khi có trạng thái cuối và báo hết lượt sau 15 lần; trang biên nhận hiện cảnh báo hủy và mã kiểm tra không khớp, verifies **AC-19**, **AC-20**, **AC-22**, **AC-23**

## Build plan

Theo Tracer Bullet và quy trình năm bước của scope: đường mỏng chạy thật trước là cư dân tạo yêu cầu, cổng giả lập gọi IPN, giao dịch hiện ở đối soát và kế toán gạch nợ được; sau đó làm dày bằng VNPAY thật, giữ chỗ, biên nhận và các trang còn lại. Tính năng 30 (spec 0027) phải xong trước, vì tính năng này sửa `tongDangCho`, `XacNhanService` và `HuyGiaoDichService` của nó.

*Backend*

1. `V30__thanh_toan_truc_tuyen.sql` (bảng, sequence, CHECK, UNIQUE một phần, thay hai CHECK của giao dịch, cột `ma_kiem_tra`); cập nhật `SchemaMigrationTest`, satisfies **AC-18**
2. Gói `thanhtoan.cong`: `ThanhToanCongProperties` (kiểm bắt buộc theo profile và theo cổng), `KyVnpay`, `CongThanhToan`, `GiaLapCong`; unit test ký và kiểm chữ ký, satisfies **AC-5**, **AC-7**
3. Đường mỏng: `TaoYeuCauService` (khóa, dọn hết hạn, trả yêu cầu mở, chèn) và controller create-intent; `XuLyIpnService` và `WebhookController` (thứ tự kiểm, bảng AC-8, phản hồi `RspCode`, bắt lỗi trả `99`); `GiaLapService` và controller giả lập; integration test đường thông tới xác nhận của 0027, satisfies **AC-2**, **AC-3**, **AC-6**, **AC-7**, **AC-8**, **AC-10**, **AC-17**
4. Làm dày: tách `tongGiaoDichCho(ma)` và `tongDangCho(ma, bayGio)` (cộng yêu cầu mở), sửa lập phiếu và chuẩn bị lập phiếu sang hàm mới; test giữ chỗ và hết hạn với `Clock` giả; test đồng thời IPN; sai số tiền, IPN trễ, IPN thất bại, satisfies **AC-4**, **AC-8**, **AC-9**
5. `VnpayCong` và test IPN với chữ ký VNPAY dựng tay, đối chiếu cách mã hóa với tài liệu sandbox hiện hành, satisfies **AC-5**, **AC-7**
6. `PhiCanTraService` và endpoint `unpaid`; `TrangThaiYeuCauService` và endpoint status, satisfies **AC-1**, **AC-11**
7. Biên nhận: `CapBienNhanService` gọi trong `XacNhanService`, `BienNhanService` và endpoint receipt, sự kiện và `EmailBienNhanListener`; thêm `maBienNhan` vào nhật ký xác nhận, satisfies **AC-12**, **AC-13**, **AC-14**
8. Hủy giao dịch cổng trong `HuyGiaoDichService`, đổi message của `KHONG_PHAI_TIEN_MAT`, satisfies **AC-15**
9. Hai `LoaiThaoTac` mới và `DoiTuongTacDong` cho yêu cầu; `R__seed_10_thanh_toan_truc_tuyen.sql`; `PhanQuyenCoverageTest`, `ChiTietNhatKyAnToanTest`, test cấu hình `prod`, `mvnw verify` sinh lại `openapi.json`, satisfies **AC-16**, **AC-18**
9a. Sửa AC-18 (2026-12-03): trong `R__seed_10_thanh_toan_truc_tuyen.sql` đổi `A-0201` thành `A-0101` và `0900000007` thành `0900000006`, sửa chú thích đầu file theo; viết test seed `TT90000001` và sửa `doiSoatPhanLoaiDuLieuMau`, `TraCuuThongBaoPhiIntegrationTest` như mục test, thấy đỏ trước khi đổi seed. Commit `fix(thanhtoan)`, satisfies **AC-18**

*Frontend*

10. `pnpm gen:api`; khai `/phi-cua-toi/ket-qua-thanh-toan`, `/thanh-toan/gia-lap`, `/bien-nhan/[maGiaoDich]` trong `muc-chuc-nang.ts`; `THANHTOAN_KHONG_CON_NO` trong `error-messages.ts`, satisfies **AC-23**
11. Khối "Cần thanh toán" trên `/phi-cua-toi` và luồng bấm thanh toán; trang giả lập, satisfies **AC-19**, **AC-21**
12. Trang kết quả thanh toán với hỏi lại có giới hạn và `aria-live`, satisfies **AC-20**
13. Trang biên nhận in được; link "Biên nhận" ở lịch sử nộp và `/doi-soat`; nút "Hủy" cho dòng cổng; test Vitest, satisfies **AC-22**, **AC-23**

## Consequences

**Positive**:
- Đường đối soát, xác nhận, gạch nợ và bất biến tiền của 0027 dùng lại nguyên vẹn; không có đường ghi tiền thứ hai.
- Bảng giao dịch chỉ chứa tiền thật đã về; kế toán không bao giờ gạch nợ một yêu cầu chưa trả.
- Demo và test chạy offline bằng cổng giả lập nhưng vẫn đi qua đúng mã kiểm chữ ký và xử lý IPN của VNPAY.
- Biên nhận là ảnh chụp có mã kiểm tra, không đổi khi hồ sơ đổi, và phát hiện được sửa tay trong DB.

**Negative / tradeoffs**:
- Webhook phá hai quy ước của `AGENTS.md` (bọc `ApiResponse`, đi qua `GlobalExceptionHandler`); phải ghi rõ để không bị "sửa lại".
- Webhook công khai không giới hạn tần suất và không lọc IP; một kẻ gửi dồn vẫn tốn CPU tính HMAC (không tốn DB).
- Cư dân chờ kế toán xác nhận mới thấy `'Thành công'` và nhận biên nhận, dù tiền đã về từ trước.
- Giữ chỗ 15 phút có thể chặn kế toán thu tiền mặt cùng kỳ; cư dân không tự hủy được.
- Hoàn tiền làm tay trên trang merchant VNPAY; hệ thống chỉ ghi lý do, không đối chiếu được việc hoàn đã xảy ra thật.
- Không gọi `querydr`, nên IPN bị mất hẳn thì giao dịch không bao giờ được ghi; kế toán phải đối chiếu sao kê VNPAY bằng tay.
- `0027` bị đụng lại ở ba chỗ (`tongDangCho`, xác nhận, hủy) trong khi tính năng 30 còn `in-progress`.
- Người nộp của giao dịch cổng là người tạo yêu cầu, có thể khác người thực sự trả khi hai người cùng căn.
- Mất hoặc đổi `APP_BIEN_NHAN_KHOA` làm mọi biên nhận cũ báo không khớp.
- Ở bản demo (`gia-lap`), cư dân nào trong căn cũng tự tạo được kết quả "thành công" qua cổng giả lập; chốt chặn duy nhất là kế toán xác nhận. Với `vnpay` đường giả lập không tồn tại.
- IPN thất bại nhả chỗ giữ ngay, trong khi trang VNPAY có thể vẫn mở tới `vnp_ExpireDate`; cư dân trả tiếp thì IPN thành công trễ vẫn được ghi (tiền không mất), chỉ là lúc đó không còn giữ chỗ.
- Lần IPN sai số tiền không tạo giao dịch; kế toán chỉ tìm thấy nó qua nhật ký `THANHTOAN_NHAN_IPN` với `ketQua = SAI_SO_TIEN` và tham số thô trên yêu cầu.
- Giao dịch cổng bị hủy để lại yêu cầu `'Đã thanh toán'`, không có cách trả lại qua chính yêu cầu đó; cư dân tạo yêu cầu mới khi dư nợ tăng lại.

**Neutral**:
- Giao dịch `'Thành công'` trước tính năng này không có biên nhận.
- Tiền tố `TT` và bảng mới thêm vào quy ước mã của spec 0002.
- Máy dev muốn thử VNPAY sandbox thật cần một tunnel công khai cho IPN.

## Follow-up

- [ ] Khi build bước 5, đối chiếu chính xác cách mã hóa tham số và danh sách `vnp_*` với tài liệu sandbox VNPAY hiện hành; spec ghi theo hiểu biết lúc viết.
- [x] Thêm vào Deferred của scope: "Gán lại thông báo cho giao dịch `'Không tìm thấy hóa đơn'`" (chuyển khoản), và "Truy vấn chủ động VNPAY `querydr` khi mất IPN".
- [ ] Cân nhắc giới hạn tần suất cho `/api/v1/payments/webhook` khi có hạ tầng proxy rõ ràng (gắn với mục deferred giới hạn theo IP của spec 0009).
- [ ] `/sync` sau khi xong: cập nhật `thanhtoan/AGENTS.md` (ngoại lệ response của webhook, thứ tự khóa có yêu cầu, giữ chỗ trong `tongDangCho`, biên nhận ký trên chuỗi đã lưu) và ghi `Declined` cho Agent Skill thanh toán chung và MCP `@theyahia/vnpay-mcp` (bạn đã từ chối trong buổi thiết kế).
- [ ] Thêm `APP_THANH_TOAN_CONG=gia-lap` và `APP_BIEN_NHAN_KHOA` vào `docker-compose.prod.yml`.
