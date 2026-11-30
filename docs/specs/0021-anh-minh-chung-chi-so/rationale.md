# 0021. Ảnh minh chứng chỉ số: lý do và các phương án

## Context

Đặc tả Excel cho `API-UC03-03` muốn kỹ thuật viên "tải ảnh minh chứng đồng hồ" khi ghi chỉ số, và "yêu cầu ảnh minh chứng nếu chỉ số giảm" (6a). Body mẫu có `anhMinhChungUrl: "/uploads/meters/202611/meter_a1201.jpg"`, và cùng body mẫu đó được dán cho `API-UC03-04`, `API-UC03-05`. Không API nào trong 81 API nói ảnh được tải lên bằng cách nào. Spec 0018 và 0019 cố ý để phần ảnh sang tính năng 24. Schema gốc có `bang_ghi_chi_so.anh_minh_chung VARCHAR(255)`, hiện trống ở mọi dòng, và bảng `tep_dinh_kem` của UC06 bắt mỗi tệp thuộc đúng một ticket hoặc một thông báo (`chk_tep_xor`).

Đây là lần đầu dự án nhận tệp từ người dùng. Bản demo chạy bằng `docker-compose.prod.yml` trên máy cá nhân, chỉ frontend mở cổng. Trình duyệt gọi `/api/...` trên tên miền của Next.js, và Next.js chuyển tiếp sang Spring Boot. Chưa có volume nào cho tệp, chưa có cấu hình multipart (mặc định của Spring là 1 MB một tệp), và câu lỗi `PAYLOAD_TOO_LARGE` ở frontend ghi cứng 20 MB theo UC06. Xác thực dùng cookie `HttpOnly` có hạn ngắn, được làm mới âm thầm khi gặp 401, nhưng chỉ khi request đi qua hàm `api`. Body request của `chiso` được đọc thành `JsonNode` và kiểm từng trường bằng `DocTruong`.

Người dùng chính là kỹ thuật viên đứng ở hành lang hoặc tầng hầm với điện thoại, sóng yếu, ghi hàng trăm đồng hồ mỗi tháng (rationale của 0018). Ảnh gốc từ điện thoại thường 3 tới 8 MB và mang vị trí GPS trong EXIF. Người xem chính là BQL trên máy tính khi xác minh hàng đợi của 0019. Quyền xem bản ghi chỉ số hiện giới hạn theo tòa qua `TraNoiLap.trongPhamVi`, và chỉ `chiso` biết một bản ghi thuộc tòa nào.

Scope muốn quyết định này dùng lại được cho tệp đính kèm của UC06 (ảnh và video tới 20 MB). Chọn sai nơi lưu hoặc hình dạng bảng bây giờ thì UC06 phải làm lại, hoặc dự án có hai cách lưu tệp. Nhóm có hai người, nên mỗi dịch vụ thêm vào compose là thêm việc vận hành và thêm một thứ có thể hỏng trong buổi bảo vệ.

## Options considered

### Option 1: kho tệp dùng chung trên đĩa, tải trước rồi gắn bằng mã tệp, xem qua bản ghi

Bảng mới `tep_luu_tru` trong `common` giữ thông tin tệp mà không biết chủ là ai. Nội dung nằm trong một thư mục trên Docker volume, sau interface `LuuTruTep`. Ảnh được thu nhỏ ở trình duyệt, tải lên `POST /meter-readings/photos` và nhận `maTep`. Thao tác ghi gửi `maTepAnh` trong JSON và gắn tệp trong transaction của nó. Ảnh được xem qua `GET /meter-readings/{id}/photo` để `chiso` kiểm phạm vi. Một job dọn tệp chưa gắn sau 24 giờ.

**Pros**:
- Không thêm dịch vụ; volume là thứ compose đã dùng cho PostgreSQL.
- Endpoint ghi giữ JSON và `DocTruong`; ảnh tải lại được riêng khi mạng lỗi.
- UC06 dùng lại `TepService` với một mục đích mới; `LuuTruTep` cho phép đổi sang S3 sau này mà không sửa phân hệ.
- Quyền xem nằm ở phân hệ biết bản ghi thuộc tòa nào.

**Cons**:
- Hai bước (tải rồi gắn) nên phải có luật gắn, hạn 24 giờ và job dọn tệp mồ côi.
- Backup database không gồm ảnh; có thể có tệp lạc trên đĩa.
- Xem ảnh cần tải bằng `api` thành blob, không dùng `<img src>` đơn giản.

### Option 2: lưu nội dung ảnh trong PostgreSQL (`bytea`)

Cùng luồng tải trước rồi gắn, nhưng nội dung nằm trong một cột `bytea` của bảng tệp.

**Pros**:
- Một bản backup gồm cả ảnh; xóa dòng là xóa ảnh, không có tệp lạc.
- Không cần volume, quyền thư mục hay kiểm đường dẫn.

**Cons**:
- Database phình nhanh (vài trăm ảnh mỗi tháng, video 20 MB của UC06), backup và restore chậm dần.
- Đọc ảnh chiếm kết nối JDBC trong lúc gửi byte; JPA dễ nạp cả cột vào bộ nhớ nếu viết sơ ý.
- Không chuyển sang object storage được mà không di chuyển dữ liệu.

### Option 3: object storage tương thích S3 (MinIO trong compose)

Nội dung nằm trong một bucket; backend cấp URL ký sẵn (presigned URL) để trình duyệt tải lên và xem thẳng.

**Pros**:
- Đúng cách làm của hệ thống thật; tải lên và xem không đi qua backend.
- Có sẵn vòng đời bucket để xóa tệp cũ.

**Cons**:
- Thêm một dịch vụ, SDK, khóa truy cập, Testcontainers MinIO và một cổng phải mở ra ngoài cho trình duyệt (hiện chỉ frontend mở cổng).
- URL ký sẵn lộ được ra ngoài trong thời gian hiệu lực; phạm vi tòa phải kiểm lúc cấp URL thay vì lúc đọc.
- Nặng cho một đồ án hai người chạy demo trên máy cá nhân.

### Option 4: multipart cùng request ghi, không có bảng tệp

`POST /meter-readings` nhận `multipart/form-data` gồm các trường số và ảnh; đường dẫn tệp ghi thẳng vào `anh_minh_chung`.

**Pros**:
- Một lần gửi, không có tệp mồ côi, không cần job dọn.
- Ít code nhất cho riêng tính năng này.

**Cons**:
- Phá quy ước đọc body bằng `JsonNode` và `DocTruong`, khó sinh OpenAPI và gọi bằng openapi-fetch.
- Mạng lỗi thì gửi lại cả ảnh lẫn số; luồng 422 rồi gửi lại với `xacNhanBatThuong` của 0018 phải tải ảnh hai lần.
- Không biết ai tải, loại gì, bao lớn; UC06 không dùng lại được và đặc tả UC06 đã có endpoint tải riêng.

## Rationale

Option 1 là cách duy nhất vừa giữ được đường ghi chỉ số đang chạy (JSON, `DocTruong`, luồng 422 hai bước của 0018), vừa chịu được sóng yếu ngoài hiện trường, vừa không thêm dịch vụ cho nhóm hai người. Tải trước rồi gắn tách việc nặng (gửi ảnh) khỏi việc phải đúng (ghi số): ảnh lỗi thì thử lại riêng, số lỗi thì gửi lại cùng `maTepAnh`. Nó cũng khớp với hình dạng đặc tả đã nghĩ tới (`anhMinhChungUrl` là một tham chiếu, `upload-attachment` của UC06 là một endpoint riêng). Cái giá là luật gắn và job dọn. Luật gắn được gói vào một câu `UPDATE` có điều kiện nên không có cửa sổ chạy đua. Job dọn dùng lại `SchedulingConfig` đã có từ spec 0005.

Đĩa thắng `bytea` vì UC06 sẽ có video 20 MB và vì việc đọc ảnh không nên giữ kết nối database. Đĩa thắng S3 vì bản demo chỉ mở cổng frontend, và URL ký sẵn sẽ đẩy việc kiểm phạm vi tòa ra khỏi lúc đọc. Interface `LuuTruTep` giữ đường lui: nếu một ngày cần S3, chỉ thêm một cài đặt. Cái giá phải nhận là backup database không gồm ảnh; Consequences ghi rõ để hướng dẫn demo nhắc chép volume.

Quyền xem đặt ở `chiso` chứ không ở `common`, vì chỉ `chiso` dựng được chuỗi bản ghi, đồng hồ, căn hoặc khu vực, tòa để gọi `TraNoiLap.trongPhamVi`. Một endpoint xem tệp chung theo `maTep` chỉ kiểm được vai trò, không kiểm được phạm vi. Ảnh tải bằng `api` thành blob, vì `<img src>` gặp cookie hết hạn sẽ nhận 401 mà không làm mới phiên, và AGENTS.md chỉ cho gọi backend qua `api`.

**Các lựa chọn nhỏ mình chốt khi viết spec**:
- **Một mã lỗi `TEP_KHONG_GAN_DUOC` cho mọi lý do gắn hỏng**, không tách "không có", "của người khác", "quá hạn". Như vậy mã tuần tự không thành công cụ dò tệp. Phương án kế: tách mã, có thông báo cụ thể hơn nhưng lộ việc tệp tồn tại.
- **Giới hạn multipart chung 20 MB, giới hạn theo mục đích trong `MucDichTep` (ảnh chỉ số 10 MB)**. UC06 không phải đổi cấu hình chung, và ảnh chỉ số vẫn chặt. Thêm `server.tomcat.max-swallow-size: 32MB` để Tomcat đọc hết body vượt giới hạn và trả 413 có vỏ bọc thay vì cắt kết nối (trình duyệt sẽ thấy lỗi mạng). Phương án kế: đặt multipart 10 MB, phải đổi lại khi tới UC06.
- **Luật "cần ảnh" ở service, không phải CHECK**. Bản ghi chờ cũ và seed không có ảnh, và `PUT .../verify-exception` chuyển trạng thái mà không đụng ảnh. Một CHECK sẽ làm hỏng cả hai. Phương án kế: CHECK kèm sửa seed, nhưng vẫn vướng các bản ghi đã có.
- **`PUT` vắng `maTepAnh` là bỏ ảnh**, theo ngữ nghĩa thay toàn bộ đã có (vắng `ghiChu` là xóa ghi chú). Phương án kế: vắng là giữ nguyên, an toàn hơn cho client cũ nhưng lệch với mọi trường khác của `PUT`.
- **Xóa dòng trước, xóa tệp sau khi commit** trong job dọn. Lỗi giữa chừng chỉ để lại tệp lạc vô hại, không bao giờ để lại dòng trỏ tới tệp đã mất. Phương án kế: xóa tệp trước, nhanh hơn nhưng có thể để lại dòng hỏng nếu commit lỗi.
- **`Cache-Control: private, no-store`** cho ảnh, vì BQL có thể dùng máy chung; React Query đã giữ ảnh trong bộ nhớ trong phiên. Phương án kế: `private, max-age`, tải lại nhanh hơn nhưng ảnh nằm trong cache đĩa của trình duyệt.
- **Thu nhỏ cạnh dài 2000 px, JPEG chất lượng 0,85 bằng canvas**, không dùng thư viện. Mặt số vẫn đọc rõ, ảnh còn vài trăm KB. Phương án kế: thư viện nén ảnh phía client, ít việc tự viết hơn nhưng thêm một phụ thuộc và phải chạy bước tìm Agent Skill.
- **Không có hạn gắn riêng, chỉ có thời gian chờ dọn 24 giờ** (sau lượt đọc chéo). Câu gắn và câu xóa của job cùng có điều kiện `gan_luc IS NULL` trên một dòng, nên khóa dòng đã quyết định bên nào thắng. Gắn chạy trước câu ghi khóa ngoại, nên job không xóa được dòng đang được trỏ tới. Phương án kế: thêm `tai_luc > bayGio - 24 giờ` vào câu gắn, luật rõ hơn nhưng thêm một nhánh lỗi mà người dùng gần như không gặp.
- **Tiền tố mã `TLT`**, để không trùng `TEP` của `tep_dinh_kem`, theo quy ước mã của spec 0002.
