# 0028. Thanh toán trực tuyến (UC05): lập luận

Build spec ở [index.md](index.md).

## Context

Cư dân hiện chỉ trả phí bằng tiền mặt tại quầy (spec 0027). UC05 cho họ trả qua cổng thanh toán. Năm API trong tệp đặc tả gồm: danh sách phí chưa trả, tạo giao dịch cổng, webhook nhận kết quả (IPN), tra trạng thái và biên nhận điện tử. Phần khó không nằm ở năm API mà ở chỗ nối với đường tiền đã có. Bảng `giao_dich_thanh_toan` của 0027 coi mọi dòng `'Đang xác minh'` là tiền đang chờ đối soát, và kế toán xác nhận được bất kỳ dòng nào được phân loại Khớp hoặc Chênh lệch.

Các lực đang tác động: đây là thao tác tiền với một bên ngoài gọi vào qua mạng công khai, nên phải chống giả mạo, chống nhận lặp, và chịu được việc kết quả về trễ, về hai lần, hay không về. Tiền mặt và cổng có thể cùng nhắm một kỳ trong cùng lúc, nên phải tránh thu trùng. Cổng thật (sandbox) không gọi được vào localhost, còn test tích hợp không được phụ thuộc mạng. Đồ án do hai người làm, nên số thành phần chạy nền và số tích hợp ra ngoài phải ít.

Ràng buộc của dự án: luật khóa duy nhất của 0027 (dòng thông báo theo mã tăng dần, không lấy `KHOA_TINH_PHI`), số đã thu luôn tính lại từ tổng giao dịch thành công, mọi response bọc `ApiResponse`, mọi lỗi qua `GlobalExceptionHandler`, giờ lấy qua `Clock`, email gửi sau commit trên `emailExecutor`. Bảng `bien_nhan_dien_tu` đã có từ `V5` nhưng chưa ai ghi.

Nếu không chốt trước, phần dễ sai nhất là chỗ đặt "ý định thanh toán". Đặt nhầm vào bảng giao dịch thì kế toán có thể gạch nợ một khoản chưa có tiền.

## Options considered

### Option 1: Bảng yêu cầu riêng, IPN chèn giao dịch, kế toán xác nhận (chọn)

Tạo yêu cầu ghi vào `yeu_cau_thanh_toan_cong`; yêu cầu mở giữ chỗ dư nợ 15 phút. Chỉ IPN đúng chữ ký mới chèn một giao dịch `'Đang xác minh'`, và giao dịch đó đi qua đối soát và xác nhận của 0027. Biên nhận cấp lúc xác nhận cho mọi nguồn.

**Pros**:
- Đường đối soát và gạch nợ của 0027 không đổi luật; bảng giao dịch chỉ chứa tiền thật.
- Yêu cầu có vòng đời riêng (chờ, đã thanh toán, thất bại, hết hạn) mà không phải mở rộng CHECK trạng thái giao dịch.
- Kế toán vẫn là người duy nhất làm đổi số đã thu.

**Cons**:
- Thêm một bảng và một sequence.
- Cư dân thấy "đang chờ xác minh" cho tới khi kế toán duyệt.

### Option 2: Chèn giao dịch ngay khi tạo yêu cầu

Không thêm bảng. Tạo yêu cầu chèn luôn giao dịch cổng `'Đang xác minh'`; IPN cập nhật dòng đó.

**Pros**:
- Ít bảng nhất; một mã cho cả vòng đời.

**Cons**:
- Chạy đối soát và xác nhận của 0027 thấy dòng chưa có tiền; phải sửa cả hai để bỏ qua giao dịch cổng chưa có IPN, tức thêm cột hoặc trạng thái và đổi CHECK.
- Yêu cầu thất bại hoặc hết hạn làm bẩn bảng giao dịch và danh sách đối soát.

### Option 3: Như Option 1 nhưng tự gạch nợ khi IPN khớp

IPN khớp đúng dư nợ thì gọi lõi xác nhận của 0027 với tác nhân hệ thống; Chênh lệch mới chờ kế toán.

**Pros**:
- Cư dân thấy `'Thành công'` và nhận biên nhận ngay.

**Cons**:
- Thêm một đường ghi tiền chạy không có người, cần `ma_ke_toan_doi_soat` cho tác nhân hệ thống (CHECK của 0027 đòi có).
- Đi ngược điều scope đã ghi ("đi qua đúng đường đối soát, xác nhận").

### Option 4: Chỉ cổng giả lập, không VNPAY

Cổng tự viết trong app, ký HMAC bằng khóa cấu hình.

**Pros**:
- Không cần tài khoản merchant, demo chạy offline.

**Cons**:
- Không chứng minh được tích hợp với cổng thật; giao thức tự đặt dễ lệch với thực tế.

## Rationale

Option 1 được chọn vì lực mạnh nhất ở đây là "không bao giờ gạch nợ khoản chưa có tiền" cộng với "không đổi luật của 0027 đang chạy". Bảng yêu cầu riêng cho cả hai: ý định thanh toán sống ở nơi đối soát không nhìn thấy, và chỉ chữ ký hợp lệ của cổng mới đưa tiền vào bảng giao dịch. Option 2 tiết kiệm một bảng nhưng buộc 0027 phải phân biệt "giao dịch có tiền" và "giao dịch chưa có tiền" ở mọi câu truy vấn, đúng kiểu lỗi một chỗ quên điều kiện là thành gạch nợ khống.

Giữ chỗ dư nợ trong 15 phút là cái giá nhỏ để tránh tình huống tiền mặt và cổng cùng trả một kỳ. Cửa sổ ngắn nên ít khi chặn kế toán. Phần còn lọt (IPN về sau khi hết hạn) được ghi lại chứ không bị từ chối, vì tiền của cư dân đã bị trừ thật. Xác nhận của 0027 đã chặn vượt dư nợ, và hủy kèm hoàn tay đóng vòng xử lý. Chờ kế toán xác nhận (thay vì Option 3) giữ đúng một đường ghi tiền có người chịu trách nhiệm, đổi lại cư dân chờ lâu hơn. Đó là lựa chọn của bạn, và nó khớp với scope.

VNPAY sandbox kèm cổng giả lập (thay vì Option 4) cho cả hai thứ cần: tích hợp thật để chứng minh, và một đường offline cho test và demo. Cổng giả lập dùng đúng định dạng tham số và đúng mã kiểm chữ ký của VNPAY, nên test trên giả lập vẫn chạy qua mã xử lý IPN thật. Webhook đi theo chuẩn VNPAY (GET, body `RspCode`) dù trái quy ước response của dự án, vì cổng chỉ hiểu đúng định dạng của nó và sẽ gửi lại mãi nếu không. Biên nhận ký HMAC trên đúng chuỗi đã lưu là mức "chữ ký số" vừa với đồ án: phát hiện được sửa đổi mà không phải quản lý cặp khóa.

### Sửa AC-18 (2026-12-03)

`/debug` cho thấy seed `TT90000001` không chèn gì trên DB mới. Nạp `V1` tới `V30` rồi `R__seed_01` tới `R__seed_10` vào một DB trống thì `yeu_cau_thanh_toan_cong` rỗng. Lý do: seed 09 để `A-0201` không còn kỳ nào thu được. Kỳ 2026-03 có dư nợ 604.000 nhưng `SEED-GD-004` đang chờ đủ 604.000, nên có thể thu bằng 0; kỳ 2026-04 là `'Bản nháp'`. DB dev cũ có dòng này chỉ vì kỳ 2026-04 đã được phát hành tay trước khi seed 10 chạy. Test không bắt được vì chưa test nào khẳng định dòng seed tồn tại, và `doiSoatPhanLoaiDuLieuMau` đếm 3 giao dịch chỉ đúng khi seed 10 không chèn gì.

Ba cách đã cân nhắc:

1. **Chuyển sang `A-0101` kỳ 2026-04 (được chọn).** Chỉ sửa seed 10 và vài con số trong test. Không thêm thông báo, không đụng dữ liệu mẫu của 0025 và 0027. Đối soát ra `'Chênh lệch'`, vẫn là một ca có thật (trả phần còn lại khi phiếu tiền mặt còn chờ).
2. Giữ `A-0201`, seed 10 tự tạo kỳ 2026-05 đã phát hành. Đối soát ra `'Khớp'`, nhưng thêm một thông báo mẫu làm vỡ các danh sách `containsExactly` của `TraCuuThongBaoPhiIntegrationTest` và điều kiện dọn `NGOAI_DU_LIEU_MAU`.
3. Phát hành kỳ 2026-04 của `A-0201` trong seed 09. Mất ca bản nháp của dữ liệu mẫu và vỡ nhiều test tra cứu; không chọn.

