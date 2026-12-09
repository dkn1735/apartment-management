# 0033. Xem IP đang đếm: lý do

## Context

Spec 0030 chặn một khóa IP 15 phút sau 20 lần đăng nhập sai, spec 0031 chặn 60 phút sau 10 yêu cầu quên mật khẩu. Spec 0032 cho Quản trị viên xem và gỡ các dòng **đang chặn**, nhưng cố ý không hiện dòng đang đếm. Vì vậy Quản trị viên chỉ biết một mạng tòa nhà có vấn đề sau khi cả mạng đã bị chặn và cư dân gọi lên.

Dữ liệu cần đã có sẵn trong hai bảng bộ đếm: số lần, cột mốc lần cuối và `khoa_tam_den`. Điểm khó là "đang đếm" không phải một cột: theo `CauGiuLuot`, bộ đếm chỉ có hiệu lực khi lần cuối còn trong cửa sổ T, và cửa sổ trượt theo mỗi lượt mới. Bảng cũng giữ dòng có số lần cũ đã hết hiệu lực tới khi job dọn chạy. Nếu định nghĩa ở màn hình lệch với luật đếm, Quản trị viên sẽ thấy số sai đúng lúc cần tin nó.

Hai loại có ngưỡng khác nhau (20 và 10) và cửa sổ khác nhau (15 và 60 phút), nên so "gần ngưỡng" bằng số tuyệt đối sẽ đánh giá sai. Trang `/chan-ip` đã có bộ lọc, ô tìm IP có chuẩn hóa, quy ước URL và bộ thành phần bảng; một chế độ xem mới nên dùng lại chúng thay vì dựng lại.

## Options considered

### Option 1: Endpoint riêng `GET /api/v1/ip-counters`, tab "Đang đếm" trên `/chan-ip` (chọn)

Một endpoint chỉ đọc với phần tử riêng (`soLan`, `nguong`, `lanCuoi`, `hetDemLuc`, `sapBiChan`), hiện trong tab thứ hai của trang có sẵn.

**Pros**:
- Hợp đồng của `GET /ip-blocks` giữ nguyên; mỗi endpoint có một hình dạng phần tử, OpenAPI và `schema.d.ts` rõ ràng.
- Một mục menu, một chỗ phân quyền; bộ lọc và ô tìm dùng chung giữa hai tab.

**Cons**:
- Thêm một controller, service, query; phải tách phần đọc bộ lọc ra dùng chung để không chép.
- `/chan-ip` thành trang có hai tab, view cần tách file.

### Option 2: Thêm `trangThai` vào `GET /api/v1/ip-blocks`

Một endpoint, tham số `trangThai=DANG_CHAN|DANG_DEM` chọn tập dòng.

**Pros**:
- Không thêm đường dẫn mới; dùng thẳng `ChanIpQuery` với một điều kiện khác.

**Cons**:
- Một endpoint trả hai hình dạng phần tử (hoặc một hình dạng nhiều field `null`), kiểu sinh ra ở frontend phải phân nhánh.
- Danh sách trắng `sort` phụ thuộc giá trị của tham số khác; đổi hợp đồng của endpoint đã ship.

### Option 3: Trang riêng `/chan-ip/dang-dem`

Trang thứ hai với mục ma trận riêng.

**Pros**:
- Tách hẳn mã giao diện, không đụng view của 0032.

**Cons**:
- Thêm mục menu cho một khái niệm gần như trùng; Quản trị viên phải đi lại giữa hai trang khi tra một IP.
- Bộ lọc và ô tìm phải dựng lại hoặc đồng bộ giữa hai trang.

## Rationale

Option 1 giữ ổn định hợp đồng đã ship của 0032 mà vẫn cho Quản trị viên một chỗ duy nhất để tra một IP ở cả hai trạng thái: giữ `q` khi đổi tab là đúng việc "tra một IP" mà Context nêu. Hình dạng phần tử khác nhau là lý do chính để tách endpoint thay vì Option 2.

Định nghĩa "đang đếm" chép đúng phép so sánh của `CauGiuLuot` (lớn hơn nghiêm ngặt với `now − T`, bộ đếm lớn hơn 0, không đang chặn) và có test ở biên, vì lệch với luật đếm là rủi ro lớn nhất của tính năng. Sắp xếp theo tỷ lệ `soLan / nguong` giải quyết việc hai ngưỡng khác nhau; luật 75% đặt ở backend cạnh ngưỡng để đổi ngưỡng không cần sửa frontend.

Không cho xóa bộ đếm: bộ đếm tự hết sau tối đa 60 phút, và xóa bộ đếm của IP đang bị dò là tặng thêm lượt cho kẻ dò; một thao tác ghi sẽ kéo theo nhật ký, xác nhận và luật chống lạm dụng, gấp mấy lần phạm vi của việc xem. Không tự tải theo chu kỳ để nhất quán với 0032 và không thêm tải cho database; nút "Tải lại" và tải khi quay lại cửa sổ là đủ ở quy mô một chung cư.

Các quyết định nhỏ đã chốt khi viết: thứ tự phụ của `mucDo` là `hetDemLuc` giảm dần (IP vừa hoạt động gần đây lên trước; phương án kia là `khoa_ip`, kém hữu ích); `GioiHanTheoLoai` package private thay vì thêm hằng vào enum `LoaiChanIp` (enum ở `dto` không nên phụ thuộc hằng nghiệp vụ trong `service`); thanh mức là `div` trang trí kèm chữ đọc được thay vì `role="meter"` (chữ đã mang đủ thông tin, ít rủi ro đọc trùng); đổi tab giữ `size` vì đó là lựa chọn hiển thị của người dùng, không phải trạng thái của một danh sách.
