# 0018. Lý do và phương án

## Context

Spec 0017 đã có danh mục đồng hồ, chỉ số ban đầu, chỉ số cuối khi ngừng và tình trạng ghi theo kỳ tính lúc đọc, nhưng chưa ai ghi được chỉ số. Bảng `bang_ghi_chi_so` (`V3`) có sẵn cột cho số kỳ trước, số hiện tại, lượng tiêu thụ, ghi chú bất thường, lý do sửa và ba trạng thái, nhưng không có chỗ cho người sửa (cột `ma_nv_ky_thuat` bắt buộc là kỹ thuật viên), không có ràng buộc nào giữa trạng thái và các cột số, và không đánh dấu được bản ghi tăng bất thường.

Đặc tả Excel cho `API-UC03-02` và `API-UC03-03` phần lớn là nội dung mẫu: tham số phân trang dán nhầm, response mẫu chung, và luật "chỉ số hiện tại >= kỳ trước" vừa ghi lỗi 400 vừa nói "cảnh báo ngoại lệ và yêu cầu ảnh minh chứng". Các luật được chốt qua phỏng vấn ngày 2026-11-27.

Đây là nguồn số liệu duy nhất cho tính phí điện nước ở UC04. Một bản ghi sai lượng tiêu thụ thành hóa đơn sai; một luật quá cứng làm kỹ thuật viên bỏ trống đồng hồ ngoài hiện trường. Người dùng chính đứng ở hành lang hoặc tầng hầm với điện thoại, sóng yếu, ghi hàng trăm đồng hồ mỗi tháng. Ba tính năng sau (22 xác minh ngoại lệ, 23 tổng hợp cho kế toán, 24 ảnh) đều dựa vào hình dạng bản ghi chốt ở đây.

## Options considered

### Option 1: Server phân loại, bất thường xác nhận hai bước, sửa tại chỗ trong kỳ
Server so số mới với kỳ trước và mức trung bình. Số giảm lưu thành chờ xác minh, tăng vọt vẫn ghi nhận kèm cờ, cả hai chỉ lưu khi body có `xacNhanBatThuong` và ghi chú. Sửa là `PUT` ghi đè bản ghi kỳ hiện tại, lịch sử ở nhật ký kiểm toán.
- Pro: không kẹt ngoài hiện trường, số lạ luôn có dấu vết và ghi chú; một bảng, một nguồn sự thật.
- Con: tới tính năng 22 thì bản ghi chờ không ai duyệt; hai người sửa cùng lúc thì người sau đè.

### Option 2: Từ chối số giảm, không phân loại tăng vọt
Số nhỏ hơn kỳ trước trả 422, không lưu gì; tính năng 22 mới mở đường ngoại lệ.
- Pro: ít luật nhất, không có bản ghi chờ treo.
- Con: quay vòng số hay thay đồng hồ chưa khai thì kỹ thuật viên không ghi được gì, đồng hồ cứ "Chưa ghi"; số gõ thừa một chữ số lọt thẳng vào hóa đơn.

### Option 3: Bản ghi bất biến, mỗi lần sửa là một dòng mới
Thêm bảng lịch sử hoặc phiên bản; bản ghi hiện hành là dòng mới nhất.
- Pro: xem lịch sử ngay trên form, BQL xác minh dễ hơn.
- Con: phá `UNIQUE (ma_dong_ho, ky_ghi_chi_so)` hoặc cần bảng thứ hai; trùng dữ liệu với nhật ký kiểm toán đã có; truy vấn tổng hợp phức tạp hơn.

## Rationale

Người ghi đứng trước đồng hồ là người duy nhất biết số đó có thật hay không, nên hệ thống nên cảnh báo rồi tin người đã xác nhận, thay vì chặn (loại Option 2). Số giảm không thể tính tiêu thụ một cách an toàn nên đi vào chờ xác minh; tiêu thụ cao vẫn là số thật (rò nước, điều hòa) nên vẫn tính, chỉ gắn cờ để kế toán và BQL thấy. Xác nhận hai bước (422 rồi gửi lại với cờ) giữ cho lần gõ nhầm không thành bản ghi ngoại lệ. Nhật ký kiểm toán của spec 0007 đã giữ cũ mới cho mọi thao tác, nên bảng lịch sử riêng chỉ là bản sao (loại Option 3).

Kỳ trong body (`kyGhiChiSo`) tồn tại để bắt đúng lúc giao tháng: số đọc lúc 23:58 không được lặng lẽ rơi vào tháng sau. Bản ghi chờ không làm kỳ trước của kỳ sau, khớp `chiSoGanNhat` của 0017, để luật ngừng đồng hồ và luật ghi không lệch nhau; cái giá là tính năng 22 phải tính lại kỳ sau khi duyệt. Sửa chỉ trong kỳ hiện tại thay cho cơ chế khóa sổ (mục Deferred), và sửa bị chặn khi đồng hồ đã ngừng vì chỉ số cuối lúc ngừng đã được kiểm với bản ghi đó.

Các lựa chọn do người thiết kế tự chốt (có thể đổi khi duyệt):

| Chọn | Vì sao | Phương án kế |
|---|---|---|
| Trang ghi ở `/chi-so/[maDongHo]`, danh sách ở `/chi-so/ghi` | ma trận khớp theo tiền tố dài nhất: trang ghi nằm dưới `/chi-so` nên BQL vào được để sửa, còn danh sách đi từng tầng chỉ cho kỹ thuật | `/chi-so/ghi/[maDongHo]`, nhưng khi đó BQL bị chặn |
| `"Đồng hồ tiếp theo"` và `"Bỏ qua"` gọi lại `GET /meters ... size=100` rồi lấy dòng đứng sau đồng hồ đang mở | không cần endpoint mới, không lệch khi người khác ghi cùng tòa, và đồng hồ cố ý bỏ qua không bị đưa lại ngay | lấy dòng đầu tiên (`size=1`), nhưng khi đó đồng hồ bị bỏ qua hiện lại mãi |
| `mucSoSanh` làm tròn 2 chữ số trước khi so | server, trình duyệt và câu lỗi dùng cùng một con số, không lệch ở sát ngưỡng | so bằng trung bình chưa làm tròn |
| `tinhTrangKy` lặp được thay vì gọi hai lần | tab "Đã ghi" gồm hai tình trạng mà vẫn phân trang đúng | hai truy vấn rồi gộp ở trình duyệt |
| Cờ bình thường mà gửi `xacNhanBatThuong = true` thì bỏ qua | trình duyệt có thể tính khác server ở biên; không nên làm hỏng một lần ghi hợp lệ | 400 |
| Ghi chú bắt buộc khi có cờ, kiểm ở bước 400 | luật tĩnh, không cần đọc database, đúng thứ tự kiểm của 0017 | 422 sau khi phân loại |
| Sửa phân loại lại so với `chi_so_ky_truoc` đang lưu | số kỳ trước của một bản ghi không đổi theo thời gian, tính năng 22 là nơi duy nhất tính lại | đọc lại chỉ số kỳ trước mỗi lần sửa |
| `mucSoSanh` tính lại lúc sửa, không lưu | chỉ dùng để quyết định cờ ngay lúc đó; cờ đã lưu là kết quả | lưu mức so sánh vào bản ghi |
| Sửa không đổi gì thì 200, không ghi | gửi lại an toàn, nhật ký không có dòng rỗng, giống 0017 | 409 |
| Đối tượng nhật ký là `BanGhiChiSo:<maBanGhi>` | sửa nhắm vào bản ghi; tra theo đồng hồ vẫn được nhờ `maDongHo` trong chi tiết | `DongHo:<maDongHo>` |
| Tên người sửa qua `NguoiDungTraCuuService.hoTenTheoMa` có sẵn | `ma_nguoi_sua` là mã người dùng, hàm này đã tra đúng khóa đó | thêm hàm mới ở `auth` |
| Mã đồng hồ sai định dạng trong body trả 404 | cùng cách xử lý `meterId` trên đường dẫn của 0017 | 400 |
