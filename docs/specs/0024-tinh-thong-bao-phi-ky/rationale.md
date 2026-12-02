# 0024. Lý do: tính thông báo phí kỳ

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này.

## Context

UC04 đã có biểu phí (spec 0023) và UC03 đã có tổng hợp chỉ số cho kế toán (spec 0020). Bước tiếp theo là gộp mọi nguồn thành thông báo phí của từng căn cho một kỳ (`API-UC04-03`): phí quản lý theo diện tích, phí gửi xe theo xe, điện và nước theo lượng tiêu thụ. Đây là chỗ đầu tiên hệ thống tạo ra số tiền cư dân phải trả, nên một sai sót nhỏ (làm tròn, bậc giá, xe đã hủy) sẽ thành hàng trăm hóa đơn sai và hàng trăm cuộc gọi thắc mắc.

Dữ liệu đầu vào không đều. Tổng hợp chỉ số của kỳ đã qua có thể còn dòng chưa ghi, không ghi được, chờ BQL xác minh, hoặc có thể bị tính lại khi một bản ghi cũ được duyệt. Kỹ thuật chỉ ghi được kỳ hiện tại, nên dòng chưa ghi của kỳ cũ không bao giờ thành đủ số; lượng của nó dồn sang kỳ ghi được sau. Bảng `phuong_tien` chỉ giữ trạng thái hiện tại, trong khi kế toán luôn tính cho kỳ đã kết thúc. Diện tích và trạng thái căn cũng không có lịch sử. Schema gốc `V3` có `chi_tiet_khoan_phi.ma_ban_ghi_chi_so UNIQUE`, không chứa được nhiều dòng bậc cho một bản ghi hay đoạn ngừng không có bản ghi, và `han_thanh_toan` bắt buộc mà không có nguồn.

Spec 0020 và 0023 đã đặt hợp đồng cho tính năng này: lấy số liệu và giá chỉ qua `TongHopKyService.theoKy` và `BieuPhiApDungService.choThang`, chỉ tính kỳ trước tháng hiện tại, và tự thêm khóa để luồng xác minh của 0019 không làm đổi số đã lập phí. Nếu không chốt những điều này, `/develop` sẽ phải đoán cách xử lý dòng thiếu số, cách tính bậc khi đồng hồ thay giữa kỳ, xe nào bị tính, chạy lại làm gì và khóa đặt ở phân hệ nào. Đoán sai ở bất kỳ chỗ nào đều thành tiền sai.

Ràng buộc kỹ thuật: modular monolith với luật phân hệ không đọc bảng của nhau và không tạo vòng bean; nhóm hai người; quy mô vài trăm tới vài nghìn căn mỗi kỳ, nên một transaction đồng bộ là đủ nhanh.

## Options considered

### Option 1: Bản nháp lưu đủ dòng, bỏ căn chờ xác minh, lịch sử xe, bảng nối đoạn, khóa từ bản nháp (chọn)

Lập một kế hoạch thuần từ dữ liệu nguồn, rồi ghi mọi bản nháp trong một transaction dưới khóa advisory. Căn có dòng chờ xác minh hoặc có thể bị tính lại thì bỏ qua và báo; dòng chưa ghi hay không ghi được thì tính phần hợp lệ kèm ghi chú. Điện, nước chia bậc trên tổng lượng của căn, mỗi bậc một dòng. Xe đọc từ bảng lịch sử trạng thái mới, tính đủ tháng nếu hoạt động ít nhất một ngày. Mỗi đoạn đã tính vào `doan_tinh_phi`; `chiso` kiểm bảng đó qua một interface để chặn xác minh và ngừng lùi ngày làm lệch số.

**Pros**:
- Không có căn nào bị kẹt mãi (chỉ chờ xác minh mới chặn, và BQL xử lý được).
- Số đã lập phí không đổi ngầm; thông báo tái lập được từ dữ liệu lưu.
- Phí xe đúng cho kỳ đã qua.
- Kiểm tra và chạy thật dùng cùng một kế hoạch.

**Cons**:
- Thêm hai bảng, sửa hai bảng, chạm ba phân hệ có sẵn (`phuongtien`, `chiso`, `canho`).
- Thêm một interface xuyên phân hệ và một khóa advisory chung.
- Lịch sử xe trước migration chỉ gần đúng.

### Option 2: Tối giản: chụp trạng thái lúc chạy, một dòng đơn giá bình quân, chặn mọi dòng không đủ số

Xe lấy theo trạng thái lúc bấm chạy, điện nước một dòng với đơn giá bình quân, giữ nguyên schema `V3` (một dòng một bản ghi), căn nào có dòng không đủ số thì bỏ, không có khóa.

**Pros**:
- Gần như không đổi schema, không chạm phân hệ khác.
- Nhanh nhất để có bản demo.

**Cons**:
- Căn có dòng chưa ghi hay không đọc được của kỳ cũ bị kẹt mãi, không bao giờ có thông báo.
- Xe hủy sau cuối kỳ mà trước lúc chạy không bị tính; xe đăng ký sau cuối kỳ bị tính.
- Đơn giá bình quân lẻ và cư dân không đối chiếu được.
- Không thực hiện hợp đồng khóa của 0020: BQL duyệt bản ghi cũ vẫn làm lệch số đã lập phí.

### Option 3: Tính lúc đọc: thông báo chỉ là phần đầu, dòng chi tiết tính lại mỗi lần xem

Lưu `thong_bao_phi` làm mốc, dòng chi tiết dựng lúc đọc từ tổng hợp chỉ số, giá và xe; chỉ tới khi phát hành mới chép cứng dòng.

**Pros**:
- Không có bản nháp cũ; chạy lại gần như không cần.
- Theo nguyên tắc không lưu giá trị suy ra.

**Cons**:
- Bản nháp đổi ngầm khi dữ liệu nguồn đổi, kế toán duyệt một con số rồi phát hành con số khác.
- Vẫn phải có đường chép cứng ở tính năng 29, tức là hai đường tính.
- Xem danh sách bản nháp phải tính lại cả kỳ mỗi lần, nặng và khó phân trang theo tiền.
- Khóa sau tính phí vẫn cần, nhưng không có gì để khóa ở bước nháp.

## Rationale

Lực quyết định là tiền và khả năng giải trình. Thông báo phí là lời hệ thống nói với cư dân "bạn nợ chừng này", nên con số phải cố định khi kế toán đã xem và phải giải thích được từng dòng. Vì vậy bản nháp lưu đủ dòng (loại Option 3), mỗi dòng giữ phiên bản giá đã dùng, và mỗi đoạn tiêu thụ được nối lại để chứng minh lượng lấy từ đâu. Bảng nối cũng là chỗ tự nhiên để thực hiện khóa mà 0020 đã giao: thay vì một cờ trên `bang_ghi_chi_so`, khóa là "đoạn này đã nằm trong một thông báo", bao được cả đoạn ngừng không có mã bản ghi.

Cách xử lý dòng không đủ số đi theo một sự thật của UC03: kỳ cũ không ghi bù được. Chặn mọi dòng không đủ số (Option 2) nghe an toàn nhưng làm một số căn không bao giờ có thông báo. Chỉ trạng thái chờ xác minh là còn đổi được, nên chỉ nó (và dấu `coTheTinhLai`, nơi một bản ghi chờ cũ hơn sẽ đổi lượng) mới chặn. Hệ quả có lợi: với luật này, đoạn đã tính gần như không thể bị đổi qua luồng bình thường, vì bản ghi chờ mới chỉ sinh ở kỳ hiện tại và duyệt nó chỉ đổi các kỳ sau. Khóa ở xác minh vì thế là lớp bảo vệ cuối, ít khi chặn nhầm. Riêng ngừng hay thay đồng hồ lùi ngày lại là đường thật làm lệch kỳ đã tính, nên nó bị chặn với hướng dẫn chọn ngày ở kỳ chưa tính; lượng vẫn được thu ở kỳ đó, không thất thu.

Bậc lũy tiến phải tính trên tổng lượng của căn, không trên từng đồng hồ: nếu chia theo đồng hồ, một căn thay đồng hồ giữa tháng sẽ được tính lại từ bậc 1 hai lần và trả ít hơn căn bên cạnh dùng cùng lượng. Mỗi bậc một dòng theo kiểu hóa đơn điện quen thuộc, nên cư dân tự kiểm được. Làm tròn từng dòng làm tổng luôn bằng cộng các dòng nhìn thấy. Bảng lịch sử xe là phần tốn công nhất nhưng là chỗ duy nhất trả lời đúng câu "xe nào hoạt động trong kỳ đã qua"; ghi lịch sử ngay ở `PhuongTienGhi` (điểm ghi duy nhất) giữ chi phí nhỏ. Cổng `KhoaTinhPhi` đặt trong `chiso` và cài ở `thongbaophi` là cách duy nhất để `chiso` hỏi được "đã tính phí chưa" mà không đọc bảng của phân hệ khác và không tạo vòng bean, vì `thongbaophi` đã gọi `chiso`.

### Quyết định của kế toán trong buổi thiết kế

Toàn khu mỗi lần chạy; mọi căn trừ `'Trống'`; chờ xác minh thì bỏ căn, thiếu số kỳ cũ thì tính phần hợp lệ kèm ghi chú; thiếu giá thì chặn cả kỳ khi có căn cần; chạy lại tính lại mọi bản nháp và bỏ qua bản đã phát hành; mỗi bậc một dòng; làm tròn từng dòng nửa lên tới đồng; bảng lịch sử trạng thái xe; xe hoạt động ít nhất một ngày thì tính đủ tháng; mỗi loại xe một dòng; kế toán nhập hạn thanh toán khi chạy; khóa từ bản nháp; bảng nối `doan_tinh_phi`; ghi chú trên dòng chi tiết; thêm `khoan_phi`, `bac`, `thu_tu`; không lưu lần chạy, có API kiểm tra; làm mỏng danh sách và chi tiết ngay ở lát này; package `thongbaophi`; kiểm tra chỉ cho kế toán; một dòng nhật ký mỗi lần chạy; chặn ngừng lùi ngày vào kỳ đã tính; cả kỳ một transaction; giao diện ở `/thong-bao-phi` và trang con.
