# Verify: Thanh toán trực tuyến (UC05) · spec 0028 · updated 2026-12-02
_Các bước lấy từ acceptance criteria của spec 0028 (phần backend). `/check verify` chạy các bước này; `/test` khóa lại những bước bền. Cổng `gia-lap` trừ khi ghi khác; cư dân thử 0900000006 (`A-0101`), cư dân khác 0900000007 (`A-0201`), kế toán 0900000004, mật khẩu `ChungCu@2026`._

## API / thủ công
- [x] Cư dân 0900000006 gọi `GET /api/v1/resident/billing-notices/unpaid` → 200, mỗi kỳ có `soGiaoDichCho`, `coTheTra = duNoConLai − soGiaoDichCho`, sắp kỳ tăng dần; `tongDuNo` bằng tổng dư nợ → AC-1
- [x] Người chỉ có vai trò không phải cư dân (ví dụ kế toán) gọi `unpaid` → 403 → AC-1
- [x] Cư dân `POST /api/v1/payments/create-intent` `{ "maThongBaoPhi": "<TBP của A-0101>" }` → 201, `maYeuCau` dạng `TT` + 8 số, `soTien` bằng có thể trả, `hetHanLuc = taoLuc + 15 phút` → AC-2, AC-3
- [x] Bấm lại cùng kỳ khi còn hạn → 200 với cùng `maYeuCau` và `urlThanhToan`, nhật ký `THANHTOAN_TAO_YEU_CAU` không tăng → AC-3
- [x] `create-intent` với mã sai định dạng → 400 `VALIDATION_FAILED`; thông báo của `A-0201` hoặc bản nháp → 404; kỳ không còn có thể trả → 422 `THANHTOAN_KHONG_CON_NO` → AC-2, AC-3
- [x] Trong 15 phút giữ chỗ, kế toán lập phiếu tiền mặt 1000 cho kỳ đó → 422 `THANHTOAN_VUOT_DU_NO`; `GET /payments/cash-collection/prepare?maCanHo=A-0101` có `soDangCho` đã cộng yêu cầu mở → AC-4
- [x] Với `APP_THANH_TOAN_CONG=vnpay`, `urlThanhToan` bắt đầu bằng `VNPAY_PAY_URL` và mang đủ `vnp_*` của AC-5, `vnp_CreateDate`/`vnp_ExpireDate` theo giờ Việt Nam; với `gia-lap` là `{APP_PUBLIC_URL}/thanh-toan/gia-lap?maYeuCau=TT...` → AC-5
- [x] `GET /api/v1/payments/webhook` không đăng nhập, sai chữ ký → 200 `{"RspCode":"97","Message":"Invalid Checksum"}`, DB không đổi → AC-6, AC-7
- [x] Webhook với `vnp_TxnRef` không tồn tại (chữ ký đúng) → `01`; một tham số lặp hai lần trên query → `97` → AC-7
- [x] IPN đúng chữ ký nhưng `vnp_Amount` khác `soTien × 100` → `04`, yêu cầu giữ `'Chờ thanh toán'`, `tham_so_phan_hoi` lưu lần đầu và không bị ghi đè lần sau, nhật ký `SAI_SO_TIEN` → AC-7
- [x] Cư dân `POST /api/v1/payments/simulator/TT...` `{ "ketQua": "THANH_CONG" }` → 200 `rspCode = 00`, một giao dịch cổng `'Đang xác minh'`/`'Chờ đối soát'` tham chiếu `TT...`, yêu cầu `'Đã thanh toán'` → AC-8, AC-10
- [x] Giả lập `THAT_BAI` → yêu cầu `'Thất bại'`, không có giao dịch, `so_tien_da_thu` không đổi; gửi lại thất bại → `02` → AC-8, AC-9
- [x] Gửi IPN thành công hai lần cùng `vnp_TxnRef` (tuần tự và song song) → đúng một giao dịch, lần sau nhận `02` → AC-9
- [x] Với `vnpay`, `POST /api/v1/payments/simulator/...` → 404 → AC-10
- [x] `GET /api/v1/payments/status/TT...` của cư dân trong phạm vi → 200, `trangThai` hiển thị (`'Hết hạn'` khi quá hạn chưa có IPN), `maGiaoDich`, `trangThaiGiaoDich`, `coBienNhan`; cư dân `A-0201` → 404; kế toán → 200; BQL → 403 → AC-11
- [x] Kế toán chạy đối soát rồi xác nhận giao dịch cổng (hoặc phiếu PT) → bảng `bien_nhan_dien_tu` có đúng một dòng, `ma_kiem_tra` 64 ký tự hex, `ngay_cap` cắt tới giây; nhật ký `THANHTOAN_XAC_NHAN_GACH_NO` có `maBienNhan` → AC-12
- [x] `GET /api/v1/payments/GD.../receipt` → 200 `hopLe = true`; sửa tay `noi_dung_bien_nhan` trong DB → `hopLe = false`; giao dịch `'Thành công'` cũ của seed (`PT90000001`) → 404 → AC-13
- [x] Sau xác nhận, Mailpit (http://localhost:8025) có thư "Biên nhận thanh toán BN..." gửi tới email người nộp, link `{APP_PUBLIC_URL}/bien-nhan/GD...`; tắt Mailpit thì xác nhận vẫn 200 và gạch nợ còn nguyên → AC-14
- [x] Kế toán `POST /api/v1/reconciliation/GD.../cancel` với giao dịch cổng (đang xác minh hoặc đã gạch) → 200; giao dịch chuyển khoản → 422 `THANHTOAN_KHONG_PHAI_TIEN_MAT` với câu "Chỉ hủy được giao dịch tiền mặt hoặc cổng thanh toán"; biên nhận sau hủy hiện `trangThaiGiaoDich = 'Đã hủy'` → AC-15
- [x] Nhật ký có `THANHTOAN_TAO_YEU_CAU` (chỉ khi tạo mới) và `THANHTOAN_NHAN_IPN` (người thực hiện null, `ketQua` THANH_CONG/THAT_BAI/SAI_SO_TIEN); IPN `97`, `01`, `02` không ghi → AC-16
- [x] Sau mọi bước trên, với mỗi thông báo: `so_tien_da_thu` = tổng giao dịch `'Thành công'`, `du_no_con_lai = tong − da_thu`; tạo yêu cầu và IPN không đổi cột tiền của `thong_bao_phi` → AC-17
- [x] DB mới seed (dựng lại, không dùng DB dev cũ): `yeu_cau_thanh_toan_cong` có `TT90000001` `'Đã thanh toán'` cho kỳ `2026-04` của `A-0101`, `so_tien = 204000`, kèm giao dịch cổng `'Đang xác minh'` cùng số tiền, người nộp 0900000006; chạy đối soát nhận được dòng đó với kết quả `'Chênh lệch'` → AC-18

## Value sourcing (mỗi dòng một bước)
- [x] Phí cần trả, tập căn: cư dân ở hai căn thấy kỳ của cả hai; cư dân đã hết cư trú hôm nay thấy danh sách rỗng, `tongDuNo = 0`
- [x] Phí cần trả, dư nợ/hạn/trạng thái: so với `thong_bao_phi` và trạng thái hiển thị của 0025 (kỳ quá hạn hiện `'Quá hạn'`)
- [x] Phí cần trả, lọc `du_no_con_lai > 0`: kỳ đã trả đủ không xuất hiện
- [x] Phí cần trả, `soGiaoDichCho`: có phiếu tiền mặt chờ 100000 thì `soGiaoDichCho = 100000`, yêu cầu mở không cộng vào
- [x] Phí cần trả, `yeuCauDangMo`: chỉ hiện khi yêu cầu còn hạn theo giờ hiện tại; quá 15 phút thì vắng
- [x] Tạo yêu cầu, người nộp: `ma_cu_dan` của yêu cầu là cư dân gọi API, không phải chủ căn
- [x] Tạo yêu cầu, xem được và trạng thái phát hành: thông báo bản nháp và thông báo căn khác đều 404
- [x] Tạo yêu cầu, `so_tien`: dư nợ 604000 có phiếu chờ 4000 thì yêu cầu 600000
- [x] Tạo yêu cầu, `maYeuCau`: tăng theo `seq_yeu_cau_thanh_toan_cong`, không đụng vùng `TT9xxxxxxx` của seed
- [x] Tạo yêu cầu, `tao_luc`/`het_han_luc`: theo đồng hồ hệ thống, cách nhau đúng 15 phút
- [x] Tạo yêu cầu, `vnp_CreateDate`/`vnp_ExpireDate`: đặt `APP_TIMEZONE` khác (ví dụ `UTC`) mà giá trị vẫn theo GMT+7
- [x] Tạo yêu cầu, `vnp_IpAddr`: bằng IP kết nối, bỏ qua `X-Forwarded-For` theo 0029
- [x] Tạo yêu cầu, `vnp_ReturnUrl` và URL giả lập: đổi `APP_PUBLIC_URL` thì URL đổi theo
- [x] Tạo yêu cầu, thông số merchant: đổi `VNPAY_TMN_CODE` thì `vnp_TmnCode` đổi theo; bí mật không xuất hiện trong URL hay log
- [x] IPN, yêu cầu và thông báo: theo `vnp_TxnRef`
- [x] IPN, thành công hay thất bại: `vnp_ResponseCode = 00` nhưng `vnp_TransactionStatus = 02` → tính là thất bại
- [x] IPN, số tiền: so `vnp_Amount` với `so_tien × 100`
- [x] IPN, `thoi_gian_giao_dich`/`phan_hoi_luc`: là giờ nhận IPN, không phải `vnp_PayDate`
- [x] Giả lập, tham số IPN: `vnp_TransactionNo` 8 số, `vnp_PayDate` theo giờ hệ thống
- [x] Trạng thái, `trangThai` hiển thị: yêu cầu chờ quá hạn hiện `'Hết hạn'` dù cột vẫn `'Chờ thanh toán'`
- [x] Trạng thái, `maGiaoDich`/`trangThaiGiaoDich`/`coBienNhan`: đổi theo giao dịch và biên nhận thật
- [x] Biên nhận, `soTienDaThuSau`/`duNoConLaiSau`: bằng cột tiền ngay sau xác nhận
- [x] Biên nhận, `hoTenNguoiNop`: họ tên cư dân của giao dịch
- [x] Biên nhận, `maKeToanXacNhan`/`hoTenKeToanXacNhan`: kế toán bấm xác nhận, không phải kế toán lập phiếu
- [x] Biên nhận, `ngayCap`: giờ xác nhận cắt tới giây, chuỗi ISO UTC trùng `ngay_cap`
- [x] Biên nhận, `kyTinhPhi`/`maCanHo`/`maToaNha`: của thông báo của giao dịch
- [x] Biên nhận, `thamChieu`: `PT...` cho tiền mặt, `TT...` cho cổng
- [x] Biên nhận, `ma_kiem_tra`: đổi `APP_BIEN_NHAN_KHOA` thì biên nhận cũ hiện `hopLe = false`
- [x] Xem biên nhận, `trangThaiGiaoDich`: lấy giao dịch hiện tại (hủy sau cấp thì hiện `'Đã hủy'`)
- [x] Email, địa chỉ/số tiền/kỳ/căn/link: lấy từ người nộp và nội dung biên nhận đã lưu, đổi hồ sơ sau khi cấp không làm thư đổi
- [x] Trang kết quả (frontend): mã yêu cầu lấy từ `vnp_TxnRef` trên URL quay về

## Commands
- [x] `cd backend && mvnw.cmd verify` → BUILD SUCCESS, `docs/api/openapi.json` không đổi so với bản commit → AC-18
- [x] `cd backend && mvnw.cmd test -Dtest="ThanhToanTrucTuyenIntegrationTest,BienNhanVaQuyenTrucTuyenIntegrationTest,CongVnpayIntegrationTest,KyVnpayTest,MaHoaBienNhanTest,ThanhToanCongCauHinhProdTest"` → tất cả đạt → AC-1 tới AC-17
- [x] `cd frontend && pnpm test && pnpm typecheck && pnpm lint && pnpm format:check && pnpm build` → tất cả đạt, không có lỗi a11y hay màu thô → AC-23

## UI / thủ công (frontend)
- [x] Cư dân `0900000006` mở `/phi-cua-toi`: khối "Cần thanh toán" hiện trên bảng của 0025; kỳ có `coTheTra > 0` chưa mở yêu cầu hiện nút "Thanh toán {coTheTra}", kỳ đã có yêu cầu mở hiện "Tiếp tục thanh toán", kỳ có `coTheTra = 0` hiện "Đang chờ xác minh"; khi mọi thông báo đã trả hết thì khối ẩn đi → AC-19
- [x] Bấm "Thanh toán {coTheTra}" → nút khóa trong lúc chờ, gọi `POST /api/v1/payments/create-intent` và chuyển sang `/thanh-toan/gia-lap?maYeuCau=TT...` (cổng `gia-lap`); nếu kỳ không còn nợ thì hiện lỗi tiếng Việt `THANHTOAN_KHONG_CON_NO` → AC-19, AC-21, AC-23
- [x] Trên `/thanh-toan/gia-lap?maYeuCau=TT...`: thấy nhãn "Cổng thanh toán giả lập (không trừ tiền thật)", mã yêu cầu, kỳ, số tiền, hạn; bấm "Thanh toán thành công" hoặc "Thanh toán thất bại" → chuyển tới `/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT...` → AC-21
- [x] Trên `/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT...`: vùng `aria-live="polite"` hỏi `GET /api/v1/payments/status/TT...` mỗi 2 giây tối đa 15 lần, dừng ngay khi `'Đã thanh toán'` (hiện đúng câu cho `'Đang xác minh'`, `'Thành công'` kèm link biên nhận, `'Đã hủy'`) hoặc `'Thất bại'`; đặt `vnp_ResponseCode=00` trên URL khi API trả `'Thất bại'` vẫn báo không thành công; hết 15 lần với `'Chờ thanh toán'` hoặc `'Hết hạn'` hiện đúng câu và nút "Thử lại"; thiếu `vnp_TxnRef` hoặc ngoài phạm vi hiện "Không tìm thấy yêu cầu thanh toán" → AC-20
- [x] Kế toán `0900000004` mở `/doi-soat`: dòng cổng `'Thành công'` có nút link tới `/bien-nhan/GD...`, dòng cổng `'Đang xác minh'` hoặc `'Thành công'` có nút "Hủy" (hộp thoại nhắc hoàn tiền thủ công trên merchant VNPAY); chi tiết thông báo phí của cư dân và kế toán hiện link "Biên nhận" trên dòng `'Thành công'` → AC-22
- [x] Cư dân hoặc kế toán mở `/bien-nhan/GD...`: hiện chứng từ biên nhận, nút "In biên nhận" gọi `window.print()` (bản in ẩn khung app), dòng "Mã kiểm tra: {maKiemTra}" kèm "Hợp lệ" (hoặc cảnh báo "Biên nhận không khớp mã kiểm tra" khi `hopLe = false`), cảnh báo "Giao dịch đã bị hủy" khi bị hủy; mã không tồn tại hoặc ngoài phạm vi hiện "Không tìm thấy biên nhận" → AC-22
- [x] Kiểm tra bằng bàn phím (Tab, Enter, Esc), focus nhìn thấy được, vai trò khác cư dân/kế toán vào `/bien-nhan/...` hoặc khác cư dân vào `/phi-cua-toi/ket-qua-thanh-toan`, `/thanh-toan/gia-lap` bị chặn bởi `ChanTrang` → AC-23

## Acceptance-criteria coverage
- AC-1: bước 1, 2 và các dòng "Phí cần trả" · AC-2: bước 3, 5 · AC-3: bước 3, 4, 5 · AC-4: bước 6 · AC-5: bước 7 · AC-6: bước 8 · AC-7: bước 8, 9, 10 · AC-8: bước 11, 12 · AC-9: bước 12, 13 · AC-10: bước 11, 14 · AC-11: bước 15 · AC-12: bước 16 · AC-13: bước 17 · AC-14: bước 18 · AC-15: bước 19 · AC-16: bước 20 · AC-17: bước 21 · AC-18: bước 22 và lệnh `verify`
- AC-19: UI bước 1, 2 · AC-20: UI bước 4 và dòng "Trang kết quả" · AC-21: UI bước 2, 3 · AC-22: UI bước 5, 6 · AC-23: UI bước 2, 7 và lệnh kiểm tra frontend
