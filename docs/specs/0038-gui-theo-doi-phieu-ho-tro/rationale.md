# 0038. Lý do: gửi & theo dõi phiếu yêu cầu hỗ trợ

## Context

UC06 Service Desk là phân hệ đầu tiên mà cư dân chủ động tạo dữ liệu nghiệp vụ. Bảng `phieu_yeu_cau_ho_tro` đã có từ V7 (spec 0002) với đủ cột cho cả vòng đời phiếu (điều phối, SLA, kỹ thuật viên, nghiệm thu, đánh giá), nhưng chưa có cột cho "vị trí xảy ra" mà đặc tả API-UC06-01 nhắc tới, và chưa có chỗ nào lưu các bước xử lý theo thời gian mà API-UC06-04 phải hiện ("toàn bộ dòng thời gian xử lý").

Phần điều phối (UC07: BQL thẩm định, gán mức ưu tiên và SLA, giao kỹ thuật viên, tạm hoãn, hoàn thành) chưa làm, và nó sở hữu danh sách phiếu cho nhân viên. Vì vậy lát này phải chốt hợp đồng chi tiết phiếu và cách lưu dòng thời gian sao cho UC07 chỉ việc làm dày thêm, không phải đổi API hay schema lần nữa.

Phạm vi dữ liệu đã có khuôn chung (spec 0006, `PhamViTruyCapService`): cư dân theo căn đang cư trú hôm nay, BQL và kỹ thuật theo tòa được gán, ngoài phạm vi trả 404. Đặc tả còn yêu cầu báo BQL khi có phiếu mới, trong khi phân hệ thông báo trong app (UC10) chưa có; email đã có hạ tầng gửi sau commit (spec 0010).

Không chốt những điểm này thì `/develop` sẽ phải tự đoán: ai trong căn được gửi và xem, mức ưu tiên do ai đặt, dòng thời gian suy từ đâu, nhân viên xem theo phạm vi nào, và trường UC07 hiện gì khi còn trống.

## Options considered

### Option 1: Bảng lịch sử riêng `lich_su_phieu_ho_tro`

Mỗi lần đổi trạng thái thêm một dòng (trạng thái, thời điểm, người thực hiện, ghi chú) trong cùng transaction với việc đổi cột `trang_thai_ticket`. Lát này ghi dòng đầu `Chờ tiếp nhận`.

**Pros**:
- Đầy đủ mọi bước, kể cả tạm hoãn nhiều lần và lý do từng bước.
- Truy vấn đơn giản, có index theo phiếu; dữ liệu chỉ thêm, dễ kiểm.
- Không ràng phân hệ hỗ trợ vào nhật ký kiểm toán.

**Cons**:
- Thêm một bảng và một nguồn trạng thái thứ hai phải giữ khớp với cột trên phiếu.

### Option 2: Suy dòng thời gian từ các cột thời gian của phiếu

Dựng các bước từ `thoi_gian_gui`, `thoi_gian_tam_hoan`, `thoi_gian_hoan_thanh` và trạng thái hiện tại.

**Pros**:
- Không đổi schema, không có nguồn trạng thái thứ hai.

**Cons**:
- Mất các bước `Đã giao việc`, `Đang xử lý`, mất lần tạm hoãn thứ hai trở đi và người thực hiện; không đạt "toàn bộ dòng thời gian" của đặc tả.

### Option 3: Suy dòng thời gian từ `nhat_ky_he_thong`

Ghi nhật ký kiểm toán cho mỗi bước rồi đọc lại theo mã phiếu.

**Pros**:
- Không thêm bảng; Quản trị viên tra cứu được ở màn nhật ký.

**Cons**:
- Nhật ký là dữ liệu quản trị (spec 0008), giờ phải phục vụ cư dân; định dạng chi tiết nhật ký trở thành hợp đồng của phân hệ khác.
- `hotro` phụ thuộc vào cách `nhatky` lưu và lọc, khó đổi về sau.

## Rationale

Option 1 thắng vì nó là cách duy nhất đạt yêu cầu "toàn bộ dòng thời gian" của API-UC06-04 mà không ép một phân hệ khác gánh vai trò không thuộc về nó. Với nhóm hai người và UC07 sắp tới, đặt nền đúng một lần rẻ hơn nhiều so với đổi schema khi UC07 đã có dữ liệu. Rủi ro hai nguồn trạng thái lệch nhau được khống chế bằng một hàm ghi duy nhất và một test bất biến, chi phí nhỏ so với lợi ích.

Các lựa chọn còn lại do bạn chốt trong buổi thiết kế đều đi theo một hướng: giữ lát mỏng, không làm trước phần của UC07. Mức ưu tiên để BQL đặt (đúng UC07-02, tránh cư dân chọn "Khẩn cấp" cho mọi phiếu); nhân viên chỉ xem chi tiết, chưa có danh sách (UC07-01 sẽ làm); trường UC07 luôn có trong DTO nhưng null, để hợp đồng không đổi. Email báo BQL dùng lại hạ tầng của spec 0010 thay vì dựng UC10 sớm. Cột `vi_tri` tùy chọn vì phiếu "Dịch vụ" thường không có vị trí cụ thể, nhưng kỹ thuật cần nó cho sự cố trong căn hay hành lang.

Phạm vi theo căn đang cư trú hôm nay (không theo người gửi) khớp với cách đặc tả gọi "phiếu của căn hộ" và cho người nhà cùng theo dõi một sự cố. Đổi lại, người chuyển đi mất quyền xem phiếu cũ; với một hệ thống quản lý vận hành đây là hành vi đúng, giống cách thông báo phí và chỉ số đang làm.
