# 0019. Lý do và phương án

## Context

Spec 0018 cho kỹ thuật viên ghi chỉ số. Số nhỏ hơn kỳ trước được lưu ở trạng thái `'Chờ xác minh ngoại lệ'` mà không có lượng tiêu thụ, nhưng chưa ai duyệt được. Vì vậy bản ghi chờ nằm yên mãi, và kỳ sau lấy mốc của bản ghi đã ghi nhận cũ hơn (lượng có thể bị gộp hoặc âm thành chờ tiếp). Trạng thái `'Chưa ghi nhận/Đồng hồ lỗi'` có sẵn trong schema nhưng chưa có đường tạo, và 0018 cố ý chặn sửa nó. Spec 0017 cho phép ngừng hay thay đồng hồ khi còn bản ghi chờ, và để lại câu hỏi số phận bản ghi đó.

Đặc tả Excel của `API-UC03-04` và `API-UC03-05` chỉ có mô tả một dòng: "đồng hồ hư hỏng, đứt niêm phong hoặc không thể tiếp cận" và "xác nhận lý do thay đồng hồ, reset số hoặc chấp thuận số liệu ngoại lệ sau giải trình". Body là bản chép của `API-UC03-03`, response là mẫu chung. Các luật được chốt qua phỏng vấn ngày 2026-11-28.

Có ba lực chính:
- Số liệu ở đây đi thẳng vào hóa đơn UC04, nên lượng của một ca ngoại lệ phải tính được và kiểm lại được.
- Schema hiện có CHECK ba trạng thái và CHECK `luong = hiện tại - kỳ trước` cho mọi bản ghi đã ghi nhận. Ca quay vòng số hay thay đồng hồ phá CHECK thứ hai.
- Một bản ghi đã ghi nhận tự động là mốc kỳ trước của mọi kỳ sau (`SqlBanGhi.ghiNhanGanNhat`), nên duyệt muộn một kỳ cũ ảnh hưởng tới các kỳ sau đã ghi.

Nhóm có hai người, quy mô vài nghìn căn, nên lời giải phải đơn giản để vận hành.

## Options considered

### Option 1: Xác minh tại chỗ, lượng do server tính theo loại, giữ ba trạng thái
BQL duyệt hoặc từ chối ngay trên dòng `bang_ghi_chi_so`. Duyệt chọn một trong bốn loại ngoại lệ, đầu vào lưu thành cột, server và CHECK cùng tính lượng. Từ chối thành đồng hồ lỗi và giữ số. Duyệt theo thứ tự kỳ, duyệt kỳ cũ thì đổi mốc dây chuyền.
- Pro: một bảng, không trạng thái mới, không đổi `tinhTrangKy`. Lượng có công thức kiểm được ở cả database.
- Con: tám cột và nhiều CHECK. Dây chuyền có thể đổi số của kỳ đã tính phí. BQL phải xử lý theo thứ tự.

### Option 2: BQL nhập thẳng lượng tiêu thụ, giao diện có máy tính gợi ý
Một ô lượng cộng ghi chú. CHECK chỉ cần `luong >= 0` khi đã xác minh.
- Pro: server đơn giản, một cột mới cho lượng là đủ.
- Con: con số do người nhập, dễ sai, nhật ký không cho thấy cách tính. Database không kiểm được gì.

### Option 3: Bảng ngoại lệ riêng và trạng thái mới
Thêm bảng `ngoai_le_chi_so` (mỗi lần báo hay xác minh là một dòng) cùng trạng thái `'Cần đọc lại'`, `'Đã xác minh'`.
- Pro: lịch sử xác minh đầy đủ trên bảng, rõ nghĩa từng trạng thái.
- Con: phải đổi CHECK trạng thái, ánh xạ `tinhTrangKy`, nút đếm và tab của 0017, 0018. Trùng dữ liệu với nhật ký kiểm toán. Tổng hợp cho kế toán phải nối thêm bảng.

## Rationale

Option 1 giữ được ý chính của 0018: server là nơi quyết định, và một bản ghi đã ghi nhận luôn có lượng đúng ở mức database. Nó cũng xử lý được cả ba ca mà Excel nêu. Quay vòng số và thay đồng hồ đều có công thức rõ, chỉ thiếu một hoặc hai con số mà BQL biết, nên lưu các con số đó thành cột rẻ hơn nhiều so với việc tin một lượng nhập tay (loại Option 2). Ca "giải trình" không có công thức nên có loại `'Điều chỉnh'` nhập tay kèm ghi chú bắt buộc. Nhật ký của spec 0007 đã giữ lịch sử, nên bảng riêng và trạng thái mới chỉ thêm chỗ phải đồng bộ mà không thêm thông tin (loại Option 3).

Duyệt một số đọc nghĩa là nhận nó làm mốc mới, vì `ghiNhanGanNhat` lấy mọi bản ghi đã ghi nhận làm mốc. Nhờ vậy ca thay đồng hồ chưa khai chỉ cần chốt mốc, không phải thay trong danh mục: tiêu thụ các kỳ sau vẫn đúng. Cái giá là danh mục có thể còn seri cũ. Duyệt kỳ cũ mà không đổi mốc kỳ sau thì lượng bị đếm trùng hoặc thiếu, nên dây chuyền là bắt buộc. Luật duyệt theo thứ tự kỳ giữ cho dây chuyền chỉ gặp bản ghi chưa xác minh, nên không phải tính lại một quyết định của BQL. Từ chối không đổi mốc của ai, nên luật này chỉ áp cho duyệt (chốt sau cross check).

Từ chối thành đồng hồ lỗi thay vì trạng thái mới, vì ý nghĩa với tính phí là giống nhau: kỳ đó không có số hợp lệ. Trong kỳ hiện tại, kỹ thuật viên ghi lại qua form sửa có sẵn; ở kỳ cũ, tiêu thụ dồn sang kỳ ghi kế tiếp như một tháng bị lỡ. Đứt niêm phong khác hai loại sự cố còn lại vì số vẫn đọc được nhưng có thể đã bị can thiệp. Vì vậy nó vào chờ xác minh, và CHECK chặn nó thành ghi nhận khi chưa duyệt.

Các lựa chọn do người thiết kế tự chốt (có thể đổi khi duyệt):

| Chọn | Vì sao | Phương án kế |
|---|---|---|
| `ketQua` gửi `DUYET`, `TU_CHOI`; loại sự cố và loại ngoại lệ gửi đúng giá trị tiếng Việt trong database | kết quả là hành động, không phải giá trị lưu (như `noiLap` của 0017); hai loại là giá trị lưu (như `loaiDongHo`) | gửi `'Đã duyệt'`, `'Từ chối'` |
| `gia_tri_quay_vong` là NUMERIC(13,2), tối đa 10000000000 | mặt số lớn nhất của 0017 là 9999999999.99, quay vòng ngay sau đó là 10000000000 | NUMERIC(12,2) và giới hạn thấp hơn |
| Lượng tính ra quá 9999999999.99 thì 422 | cột `luong_tieu_thu` là NUMERIC(12,2) | đổi cột lượng |
| Xác minh khóa K và mọi bản ghi sau K bằng `FOR UPDATE` theo kỳ tăng dần | đúng thứ tự khóa của 0018, tránh deadlock với sửa và ghi | chỉ khóa K và N |
| Giữ `tang_bat_thuong` của N khi tính lại | cờ là xác nhận của con người lúc ghi, ghi chú đi kèm vẫn còn | tính lại cờ với `mucSoSanh` lúc duyệt |
| Bản ghi duyệt có `tang_bat_thuong = false` | ngoại lệ đã có loại riêng, cờ tăng vọt chỉ dành cho ghi thường | giữ cờ theo phân loại |
| Một dòng nhật ký cho mỗi lần xác minh, kèm `banGhiTinhLai` | đúng luật một request một dòng của 0018; tra theo bản ghi K vẫn thấy hết | một dòng cho mỗi bản ghi bị tính lại |
| `GET /meter-readings` chỉ cho BQL, trả cả `DongHoResponse` | hàng đợi chỉ BQL dùng; hộp thoại thay của 0017 cần đủ dữ liệu đồng hồ | trả bản rút gọn của đồng hồ |
| Tab lỗi xếp kỳ mới trước, tab chờ xếp kỳ cũ trước | chờ phải xử lý theo thứ tự kỳ; lỗi mới nhất là cái cần thay | cùng một thứ tự |
| Danh sách gồm cả đồng hồ đã ngừng | bản ghi chờ của đồng hồ đã ngừng vẫn phải được xử lý | chỉ đồng hồ đang hoạt động |
| Sửa bản ghi đứt niêm phong thiếu ghi chú là 422 `CHISO_CAN_GHI_CHU` | luật phụ thuộc bản ghi đang lưu, nên không thuộc bước 400 chạy trước khi đọc | 400 sau khi đọc |
| Ghi lại bản ghi lỗi xóa cột xác minh, và xóa loại sự cố trừ đứt niêm phong | bản ghi thành một lần ghi mới; đứt niêm phong vẫn phải qua BQL, không lách được bằng từ chối rồi ghi lại (chốt sau cross check) | xóa cả loại đứt niêm phong |
| Tab lỗi chỉ lấy đồng hồ còn lỗi (`conLoi`) | bản ghi lỗi không bao giờ tự mất, nên tab mọi kỳ sẽ đầy việc đã xong (chốt sau cross check) | mọi kỳ kèm bộ lọc kỳ |
| `'Quay vòng số'` cần `v < t` | quay vòng chỉ có nghĩa khi số đọc giảm; tránh lượng vô lý (chốt sau cross check) | không thêm luật |
| `mucSoSanh` tính cả bản ghi đã duyệt ngoại lệ | lượng đã duyệt là tiêu thụ thật do BQL chốt; không đổi code của 0018 (engineer chọn) | loại trừ bản ghi ngoại lệ |
| Nút `"Thay đồng hồ"` ở tab lỗi mở hộp thoại thay có sẵn | nối với tính năng 20 mà không có endpoint mới | link sang `/chi-so` |
| Hàm `LuongNgoaiLe` và `DayChuyenKyTruoc` là hàm thuần | test được không cần database, giống `PhanLoaiChiSo` | tính trong SQL |
