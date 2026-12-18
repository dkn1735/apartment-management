# 0039. Lý do: tệp ảnh, video đính kèm phiếu

## Context

Spec 0038 cho cư dân gửi phiếu sự cố bằng chữ: phân loại, tiêu đề, mô tả, vị trí. Với sự cố thật (rò nước, hỏng thiết bị, vệ sinh), chữ thường không đủ để BQL đánh giá mức độ, nên họ phải hỏi lại hoặc xuống hiện trường chỉ để xem. Đặc tả `API-UC06-02` và bảng `TepDinhKem` của schema gốc đã dự tính cho cư dân đính ảnh, video tới 20MB (jpg, png, mp4).

Dự án đã có kho tệp dùng chung `common.tep` từ spec 0021 (ảnh chỉ số): bảng `tep_luu_tru`, nội dung trên Docker volume, tải trước rồi gắn bằng mã, job dọn tệp chưa gắn sau 24 giờ. Kho này hiện chỉ nhận ảnh tới 10MB, và chỉ nhân viên nội bộ (kỹ thuật, BQL) tải lên được. Song song đó, bảng `tep_dinh_kem` tạo từ `V8` tự giữ đường dẫn, định dạng và dung lượng của tệp, tức trùng với `tep_luu_tru`, và đang trống.

Các lực tác động: cư dân là nhóm tài khoản đông nhất và ít tin cậy nhất, nên tải lên tới 20MB mỗi lần mở ra rủi ro đầy đĩa. Cư dân dùng điện thoại trên mạng di động, iPhone quay video MOV (thường mã HEVC) chứ không phải MP4, và ảnh điện thoại mang tọa độ GPS của căn hộ. Người xem tệp gồm cư dân cùng căn, BQL và kỹ thuật của tòa, nhiều người dùng máy tính. Nhóm hai người, không thêm dịch vụ hạ tầng mới. Proxy rewrite của Next.js nằm giữa trình duyệt và backend, và đã được chỉnh cho body 21MB ở spec 0021.

Nếu không quyết, tính năng 41 không có cách gắn tệp vào phiếu, `tep_dinh_kem` tiếp tục là một bảng chết trùng nghĩa, và UC07 (ảnh nghiệm thu), UC09 (tệp thông báo) sẽ mỗi nơi tự nghĩ một cách lưu tệp.

## Options considered

### Option 1: Tải trước từng tệp, gắn danh sách mã khi gửi phiếu, `tep_dinh_kem` thành bảng nối

Mỗi tệp được tải lên `upload-attachment` ngay khi chọn và nhận một mã `TLT`. Gửi phiếu kèm mảng `maTepDinhKem`; trong cùng transaction, mỗi mã được gắn bằng câu `UPDATE` có điều kiện của spec 0021 rồi chèn một dòng `tep_dinh_kem` trỏ tới nó. `tep_dinh_kem` bỏ các cột lưu trữ trùng, thêm khóa ngoại tới `tep_luu_tru`.

**Pros**:
- Dùng lại nguyên cơ chế đã chạy và đã được kiểm của spec 0021 (gắn, dọn, nhận diện từ byte đầu, xem dạng luồng).
- Endpoint gửi phiếu giữ JSON; tệp lỗi thử lại riêng, phiếu không mất nội dung trên mạng yếu.
- Một nguồn sự thật cho thông tin tệp; UC07 và UC09 dùng chung bảng nối.

**Cons**:
- Có tệp chưa gắn nằm chờ tới 24 giờ, cần giới hạn để cư dân không làm đầy đĩa.
- Hai bước (tải rồi gửi) làm giao diện phức tạp hơn một form gửi một lần.
- Phải sửa một bảng có sẵn của schema gốc.

### Option 2: Gửi phiếu và tệp trong một request multipart

`POST /support-tickets` nhận `multipart/form-data` gồm phần JSON phiếu và tới 5 phần tệp; server lưu tệp rồi tạo phiếu trong một lượt.

**Pros**:
- Không có tệp chưa gắn, không cần giới hạn chưa gắn hay job dọn cho mục đích này.
- Một request, giao diện đơn giản hơn.

**Cons**:
- Body tới 100MB, vượt trần 21MB của multipart và proxy Next.js; phải nâng mọi giới hạn và chấp nhận một request rất dài trên 4G.
- Một tệp lỗi hoặc mạng rớt ở phút cuối làm mất cả lượt gửi, cư dân phải gửi lại mọi thứ.
- Bỏ đường JSON, `NhapLieuPhieuHoTro` và kiểu OpenAPI của spec 0038; ghi đĩa lẫn trong transaction tạo phiếu.

### Option 3: Như Option 1 nhưng thêm bảng nối mới riêng cho phiếu

Giữ nguyên `tep_dinh_kem`, thêm `tep_phieu_ho_tro (ma_ticket, ma_tep_luu_tru)`.

**Pros**:
- Không đụng bảng của schema gốc, migration chỉ thêm.
- Bảng nhỏ, rõ nghĩa cho riêng phiếu.

**Cons**:
- Để lại `tep_dinh_kem` trùng nghĩa và vô dụng; UC09 lại phải chọn giữa hai bảng.
- Mỗi loại đối tượng có tệp (phiếu, nghiệm thu, thông báo) sẽ có xu hướng thêm một bảng nối nữa.

## Rationale

Option 1 thắng vì nó dồn rủi ro vào chỗ đã được giải quyết. Spec 0021 đã chứng minh mô hình tải trước rồi gắn chịu được sóng yếu và không có cửa sổ chạy đua giữa gắn và dọn. Lực lớn nhất ở đây là mạng di động của cư dân với video tới 20MB: tải từng tệp riêng (có thanh phần trăm, hủy, thử lại) giữ cho một tệp hỏng không kéo theo cả phiếu, điều Option 2 không làm được nếu không nâng mọi giới hạn body lên 100MB. Cái giá của Option 1 là tệp chưa gắn, và rủi ro đó lớn hơn ở spec 0021 vì người tải giờ là cư dân; giới hạn 10 tệp chưa gắn mỗi người, kiểm trước khi đọc body, chặn mức thiệt hại ở khoảng 200MB mỗi tài khoản trong tối đa 24 giờ.

Đổi `tep_dinh_kem` thành bảng nối (thay vì Option 3) theo đúng ý schema gốc: bảng đó đã được thiết kế làm nơi gắn tệp cho cả phiếu lẫn thông báo, với `vai_tro_tep` và CHECK chỉ một chủ sở hữu. Chỉ phần lưu trữ của nó trùng với kho. Bảng đang trống trên mọi môi trường và seed không đụng tới, nên sửa bây giờ gần như không tốn gì, còn để lại thì UC07 và UC09 phải trả giá sau.

Các lựa chọn nhỏ đi theo cùng hướng: nhận MOV vì camera iPhone mặc định quay MOV, kèm nút tải về cho trình duyệt không phát được HEVC; nhận diện video theo danh sách brand cố định để không nhận nhầm HEIC (cũng mở đầu bằng `ftyp`); video chỉ tải khi bấm phát để mở một phiếu không tốn 100MB dữ liệu di động; XHR được chấp nhận làm ngoại lệ có chủ đích vì `fetch` chưa báo được tiến trình gửi, và ngoại lệ được gói trong một hàm dùng lại logic làm mới phiên và tạo lỗi đã có.
