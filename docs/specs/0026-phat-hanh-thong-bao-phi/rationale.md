# 0026. Lý do: phát hành thông báo phí hàng loạt

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này.

## Context

Spec 0024 lập bản nháp thông báo phí cho mọi căn của một kỳ đã kết thúc; spec 0025 cho kế toán, BQT và cư dân tra cứu, trong đó cư dân chỉ thấy thông báo đã phát hành rộng (`'Đã phát hành'` hoặc `'Gửi thông báo thất bại'`). Chưa có đường nào đưa bản nháp ra khỏi trạng thái nháp, nên cư dân chưa bao giờ thấy phí và tính năng 30 (thu tiền mặt) chưa có thông báo nào để gắn giao dịch. Đây là tính năng 29 (`API-UC04-06`), nằm giữa hai lát đã xong và lát thu tiền sắp tới.

Mẫu Excel mô tả phát hành là chuyển trạng thái rồi "gửi push notification tới cư dân". Dự án không có app di động, và UC10 Thông báo (bảng `thong_bao_van_hanh`, `trang_thai_nhan_thong_bao`) nằm ở mục Deferred. Các bảng của UC10 cũng không dùng lại được: `trang_thai_nhan_thong_bao` có khóa ngoại tới `thong_bao_van_hanh`, và bảng đó bắt buộc người soạn là nhân viên BQL. Kênh có sẵn duy nhất ngoài web là email: `common.email.EmailSender`, Mailpit cho dev, và quy ước "gửi sau commit, trên `emailExecutor` có giới hạn" của spec 0010. `emailExecutor` có 2 luồng và hàng đợi 100 tác vụ, và listener của 0010 bỏ thư khi hàng đợi đầy. Một khu vài nghìn căn (0024 AC-13 thiết kế cho quy mô này), mỗi căn vài cư dân, tức vài nghìn tới hơn mười nghìn email mỗi kỳ.

Bảng `thong_bao_phi` đã có trạng thái `'Gửi thông báo thất bại'` từ `V3`, nên việc báo tới cư dân là một phần của trạng thái nghiệp vụ, không chỉ là tác dụng phụ. Việc phát hành phải an toàn với tính phí chạy song song: tính phí của 0024 giữ khóa advisory `KHOA_TINH_PHI` và có thể xóa hay viết lại bản nháp. Scope đòi: không phát hành lần hai, một thông báo lỗi không làm hỏng cả lô, cư dân thấy và được báo, có nhật ký kiểm toán.

Người dùng là một kế toán bấm một lần mỗi tháng; nhóm phát triển là hai người. Hệ thống chạy một instance backend (`SchedulingConfig`), không có hạ tầng hàng đợi tin nhắn.

## Options considered

### Option 1: Phát hành dưới khóa chung, thư ghi vào bảng hàng đợi `thu_bao_phi`, tác vụ nền gửi dần

Phát hành là một transaction giữ `KHOA_TINH_PHI`, đổi trạng thái bằng một lệnh có điều kiện `'Bản nháp'`, và chèn mỗi người nhận một dòng `'Chờ gửi'` vào bảng mới. Sau commit, một sự kiện kích một tác vụ trên `emailExecutor` đọc các dòng chờ, gửi từng thư, ghi kết quả, và suy trạng thái phát hành của từng thông báo. Một job `@Scheduled` kích lại định kỳ để gửi tiếp sau khi khởi động lại.

**Pros**:
- Không mất thư khi backend tắt hay hàng đợi đầy: thư nằm trong database, cùng transaction với phát hành.
- Chỉ chiếm một luồng gửi, không làm tràn `emailExecutor`, không chặn email đặt lại mật khẩu.
- Có dữ liệu thật để suy `'Gửi thông báo thất bại'`, để hiện tiến độ và để gửi lại.
- Dùng lại toàn bộ hạ tầng có sẵn (Postgres, `@Scheduled`, `EmailSender`), không thêm dịch vụ.

**Cons**:
- Thêm một bảng, một job và một tác vụ nền; mẫu mới với dự án.
- Giao hàng ít nhất một lần, có thể trùng thư sau sự cố.

### Option 2: Phát hành rồi một tác vụ sau commit gửi tuần tự cả lô, không có bảng

Sau commit đẩy đúng một tác vụ vào `emailExecutor`, tác vụ đó lặp qua danh sách người nhận trong bộ nhớ và gửi, cuối cùng ghi `'Gửi thông báo thất bại'` cho thông báo không ai nhận được.

**Pros**:
- Không migration, ít code nhất cho đường chạy chính.
- Không làm tràn hàng đợi (một tác vụ mỗi lô).

**Cons**:
- Backend tắt giữa chừng thì phần còn lại mất mà không để lại dấu vết; thông báo vẫn `'Đã phát hành'` dù chưa ai được báo.
- Không có dữ liệu cho tiến độ hay gửi lại chính xác; gửi lại phải đoán ai chưa nhận.

### Option 3: Chỉ hiện trên web, không gửi gì

Phát hành chỉ đổi trạng thái; cư dân tự vào `/phi-cua-toi`.

**Pros**:
- Đơn giản nhất, không có tác vụ nền, không dữ liệu cá nhân nào rời hệ thống.

**Cons**:
- Không đạt "nhận được báo theo kênh đã chốt" một cách có ý nghĩa; cư dân dễ bỏ lỡ và thành nợ đọng.
- Trạng thái `'Gửi thông báo thất bại'` không bao giờ xảy ra, cột nghiệp vụ thành vô nghĩa.

### Option 4: Mỗi thông báo một sự kiện như 0010, nới hàng đợi `emailExecutor`

Giữ nguyên mẫu listener của 0010, tăng `HANG_DOI` lên vài nghìn.

**Pros**:
- Ít code mới, cùng mẫu đã quen.

**Cons**:
- Vẫn mất thư khi khởi động lại; giữ vài nghìn tác vụ trong bộ nhớ.
- Hàng đợi lớn làm email đặt lại mật khẩu phải xếp sau cả lô phí, có thể trễ hàng chục phút.

## Rationale

Lực quyết định là hai điều trong Context: trạng thái `'Gửi thông báo thất bại'` là trạng thái nghiệp vụ phải đúng, và lô có quy mô vài nghìn tới hơn mười nghìn thư trên một executor 2 luồng. Option 2 và Option 4 đều giữ thư trong bộ nhớ, nên một lần khởi động lại (deploy, sự cố) làm trạng thái phát hành nói dối: thông báo ghi đã phát hành mà không ai được báo, và không có dữ liệu để biết ai cần gửi lại. Option 4 còn làm trễ email đặt lại mật khẩu, một luồng bảo mật. Option 3 đơn giản nhất nhưng bỏ hẳn yêu cầu báo tới cư dân và làm cột trạng thái thừa.

Option 1 đặt thư vào cùng transaction với phát hành (mẫu transactional outbox: ghi việc cần làm cùng chỗ với dữ liệu, làm việc đó sau), nên "đã phát hành" và "đã xếp thư" luôn đi cùng nhau. Chi phí là một bảng và một job trên hạ tầng sẵn có, phù hợp nhóm hai người: không có broker, không có dịch vụ mới để vận hành. Giao hàng ít nhất một lần là đánh đổi có ý thức: một email trùng hiếm gặp ít hại hơn nhiều so với một cư dân không bao giờ được báo rồi bị tính nợ đọng.

Khóa chung `KHOA_TINH_PHI` cho phát hành (thay vì khóa theo dòng) là vì tính phí có thể xóa và tạo lại bản nháp cùng kỳ: một khóa duy nhất loại bỏ mọi xen kẽ giữa hai thao tác mà không cần lý luận thứ tự khóa. Lượng dùng (vài lần mỗi tháng) làm việc nối tiếp không đáng kể. Bảng hàng đợi đặt trong `thongbaophi` thay vì `common.email` vì nó lưu tham chiếu (mã thông báo, mã cư dân) chứ không lưu nội dung đã dựng: không nhân bản email và số tiền, và việc suy trạng thái phát hành là nghiệp vụ của `thongbaophi`. UC10 sau này có kênh riêng và tự quyết bảng của nó.

Các quyết định nhỏ (người nhận, tài khoản, hạn, gửi lại, hiện thư) do kế toán chốt trong buổi thiết kế và ghi ở [index.md](index.md), mục Decision; lý do từng cái nằm cạnh lựa chọn đó.
