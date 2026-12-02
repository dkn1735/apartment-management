# Review, feat/thanhtoan (thanh toán trực tuyến UC05), 2026-12-03

**Reviewed by**: sonnet (author on opus)
**Scope**: khoảng 100 file (47 file tracked đổi + các file untracked mới; bỏ qua `openapi.json` và `schema.d.ts` vì sinh tự động), branch vs main (merge base 09e5bbf)
**Verdict**: Approve with nits

## Summary
Thay đổi thêm thanh toán trực tuyến qua cổng VNPAY và cổng giả lập: yêu cầu cổng giữ chỗ 15 phút, IPN kiểm chữ ký rồi chèn đúng một giao dịch chờ đối soát, biên nhận ký HMAC cấp lúc xác nhận, email biên nhận, cùng spec 0029 (bỏ tin `X-Forwarded-For`). Đã lần theo các điểm rủi ro cao (chữ ký, idempotency, race, số tiền, phạm vi truy cập, public endpoint, cổng giả lập ở prod) và không thấy blocker hay major. Chỉ còn một số minor về log từ dữ liệu không tin cậy, giới hạn kích thước lớp và vài chỗ nhỏ ở frontend.

## Minor
### 🟡 Log ghi giá trị do client không xác thực kiểm soát, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/XuLyIpnService.java:73,79`
**Problem**: Webhook là `@CongKhai`. Dòng 79 log `vnp_TxnRef` thô và dòng 73 log tên tham số, trước khi chữ ký được xác minh. Chuỗi có thể chứa CR/LF hoặc rất dài, nên kẻ gọi ẩn danh chèn được dòng log giả hoặc làm phình log (mỗi request sai chữ ký là một dòng WARN).
**Why it matters**: Nhiễu và giả mạo log vận hành; không ảnh hưởng tiền, nhưng IPN là nơi cần log đáng tin nhất khi đối soát sự cố.
**Suggested fix**: Chỉ log `vnp_TxnRef` khi khớp `^TT[0-9]{8}$`, nếu không thì log "không hợp lệ" và độ dài. Không log tên tham số tùy ý. Cân nhắc hạ mức hoặc giới hạn tần suất log cho IPN sai chữ ký.

### 🟡 Cổng giả lập bật được trong profile `prod`, `docker-compose.prod.yml:41-42`, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/cong/CongThanhToanConfig.java:22`
**Problem**: Profile `prod` chỉ bắt buộc `APP_THANH_TOAN_CONG` có giá trị, không cấm `gia-lap`. Bản demo compose đặt `gia-lap` có chủ đích (đã ghi trong spec). Khi đó mọi cư dân gọi được `POST /payments/simulator/{ma}` để tạo giao dịch "Đã nhận tiền" cho căn của mình mà không trả đồng nào. Rủi ro bị giới hạn vì giao dịch vẫn phải qua đối soát và xác nhận của kế toán (tối đa gây nhiễu hàng đợi đối soát).
**Why it matters**: Nếu một môi trường thật vô tình chạy `gia-lap` thì không có cảnh báo nào.
**Suggested fix**: Log WARN rõ ràng lúc khởi động khi `cong = gia-lap` và profile `prod` đang bật. Có thể thêm hiển thị nhãn "demo" trên giao diện. Không bắt buộc chặn vì demo dùng đường này.

### 🟡 Hai lớp vượt ngưỡng khoảng 200 dòng, `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/repository/GiaoDichGhi.java` (226 dòng), `.../service/NhapLieuThanhToan.java` (238 dòng)
**Problem**: `GiaoDichGhi` tăng thêm 42 dòng trong thay đổi này (thêm `tongDangCho(…, bayGio)` và `chenCong`). Cả hai vượt quy ước "dưới khoảng 200 dòng" ở AGENTS.md. `NhapLieuThanhToan` còn bị mở khả năng truy cập (`chuoi`, `docObject` thành package-private) để `NhapLieuCong` dùng lại.
**Why it matters**: Vi phạm nhẹ quy ước và khó tách về sau.
**Suggested fix**: Tách phần ghi giao dịch cổng (`chenCong`, `tongDangCho`) sang một repository riêng hoặc `YeuCauCongGhi`. Chuyển `chuoi`/`docObject` sang một lớp tiện ích nhập liệu dùng chung nhỏ.

### 🟡 `decodeURIComponent` có thể ném lỗi và làm sập trang, `frontend/src/app/(app)/bien-nhan/[maGiaoDich]/bien-nhan-view.tsx:30`
**Problem**: `decodeURIComponent(params.maGiaoDich ?? "")` ném `URIError` với đường dẫn như `/bien-nhan/%E0%A4%A`. Lỗi xảy ra trong render và tới error boundary thay vì trang "Không tìm thấy biên nhận".
**Why it matters**: Chỉ ảnh hưởng người tự gõ URL, nhưng là lỗi dễ tránh.
**Suggested fix**: Bọc bằng try/catch (coi như 404) hoặc dùng giá trị `params` Next đã giải mã sẵn.

### 🟡 Màn hình giả lập vẫn cho bấm khi yêu cầu đã chốt, `frontend/src/app/(app)/thanh-toan/gia-lap/gia-lap-view.tsx:196-213`
**Problem**: Hai nút "Thanh toán thành công/thất bại" luôn bật, kể cả khi `trangThai` là `Đã thanh toán` hoặc `Thất bại`. Backend trả `02` và chuyển sang trang kết quả nên không sai dữ liệu, nhưng người dùng thấy thao tác "thành công" vô nghĩa.
**Why it matters**: Gây hiểu nhầm khi demo.
**Suggested fix**: Khóa nút và hiện thông báo khi yêu cầu không còn ở `Chờ thanh toán`.

### 🟡 Thiếu test cho một số nhánh bảo mật, `backend/src/test/java/vn/edu/hust/chungcu/thanhtoan/ThanhToanTrucTuyenIntegrationTest.java`
**Problem**: Chưa thấy test cho: IPN thiếu `vnp_TransactionStatus` hoặc `vnp_ResponseCode=00` kèm `vnp_TransactionStatus` khác `00` (đi vào nhánh `Thất bại`), `vnp_Amount` có số 0 đầu hoặc không phải số, IPN đi qua `HuyGiaoDichService` đồng thời, và `vnp_TxnRef` chứa ký tự điều khiển. Test chữ ký của VNPAY cũng chỉ dùng vector tự dựng bằng `KyVnpay`, chưa có một vector cố định lấy từ tài liệu VNPAY để bắt lỗi cả hai đầu cùng sai.
**Why it matters**: Đây là các nhánh quyết định tiền vào hay không; một vector ngoài sẽ bảo vệ khỏi lỗi mã hóa tham số lệch với VNPAY thật.
**Suggested fix**: Thêm test tham số hóa cho các tổ hợp mã phản hồi và số tiền lệch, cùng một vector chữ ký cố định (ví dụ từ tài liệu sandbox) trong `KyVnpayTest`.

## Nits
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/EmailBienNhanListener.java:86`, `String.format("%,d", ...)` phụ thuộc locale mặc định rồi `replace(',', '.')`; dùng `Locale.ROOT` cho chắc.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/cong/VnpayCong.java:47`, `vnp_IpAddr` có thể là IPv6 dạng `0:0:0:0:0:0:0:1` hoặc IP container (theo spec 0029); nên kiểm VNPAY sandbox chấp nhận, hoặc chuẩn hóa loopback về `127.0.0.1`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/cong/ThanhToanCongProperties.java:37`, chưa kiểm `payUrl` là `https`.
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/PhiCanTraService.java:49`, gọi `conNoCuaCan` theo từng căn trong vòng lặp (N+1 nhỏ, số căn của một cư dân ít nên chấp nhận được).
- ⚪ `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/service/XuLyIpnService.java:124`, `vnp_Amount` có số 0 đầu vẫn được chấp nhận (không hại vì đã ký); có thể siết bằng `^[1-9][0-9]{0,19}$`.
- ⚪ `backend/src/main/resources/db/migration/V30__thanh_toan_truc_tuyen.sql:3-9`, khối `DO` chặn migration khi `bien_nhan_dien_tu` có dữ liệu là chủ đích theo spec; ghi chú trong tài liệu triển khai để không bất ngờ trên DB đã có dữ liệu.

## Strengths
- Chữ ký VNPAY làm đúng: HMAC SHA512, sắp theo tên, bỏ giá trị rỗng, mã hóa lại giá trị đã giải mã, so bằng `MessageDigest.isEqual`, kiểm `vnp_TmnCode`, từ chối khóa lặp, và kiểm trước khi mở transaction nên IPN sai chữ ký không chạm DB.
- Idempotency và race đúng thứ tự khóa (thông báo rồi `FOR UPDATE` yêu cầu, cùng thứ tự với tạo yêu cầu và xác nhận), có UNIQUE một phần làm lớp chặn cuối và test hai IPN song song; ca IPN trễ sau khi đã thu tiền mặt được xử lý bằng đối soát Chênh lệch rồi hủy.
- Tiền dùng `BigDecimal` và `BigInteger` cho `vnp_Amount`, ràng buộc CHECK số nguyên ở DB, `longValueExact` ở biên; số tiền sai được lưu dấu vết đúng một lần.
- Phạm vi truy cập nhất quán qua `PhamViGiaoDich` (cư dân ngoài căn nhận cùng 404), biên nhận đọc lại từ chuỗi đã lưu và kiểm lại HMAC, khóa biên nhận bắt buộc ở `prod` không có mặc định, email gửi AFTER_COMMIT trên `emailExecutor`, lỗi gửi không rollback gạch nợ.
- Endpoint giả lập chỉ tồn tại khi `cong = gia-lap` (controller và service cùng `@ConditionalOnProperty`) và có test xác nhận 404 ở `vnpay`; URL chuyển hướng ở frontend đều do backend trả, không nhận từ query nên không có open redirect; webhook chỉ mở đúng một `GET` trong `PublicPaths`.
- Spec 0029 thực hiện gọn: `forward-headers-strategy: none`, sửa chú thích, có test `vnp_IpAddr` bỏ qua `X-Forwarded-For`.

## Test coverage
Tốt. Có unit test cho `KyVnpay`, `MaHoaBienNhan`, cấu hình `prod`/properties; integration test Testcontainers cho đường thông từ tạo yêu cầu qua IPN, đối soát, xác nhận, biên nhận, email lỗi, giữ chỗ và hết hạn (dùng `Clock` giả), IPN lặp tuần tự và song song, IPN trễ, phân quyền theo vai trò và phạm vi căn, `vnp_IpAddr`; Vitest cho khối "Cần thanh toán", trang kết quả, trang giả lập, trang biên nhận và đối soát. Khoảng trống chính là các nhánh mã phản hồi và số tiền lệch, đồng thời hủy với IPN, và vector chữ ký cố định từ VNPAY (xem Minor cuối).
