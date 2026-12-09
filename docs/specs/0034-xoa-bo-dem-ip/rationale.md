# 0034. Xóa bộ đếm IP đang đếm: lý do

## Context

Spec 0033 cho Quản trị viên thấy IP nào đang dồn lần sai đăng nhập (0030) hoặc yêu cầu quên mật khẩu (0031) nhưng chưa bị chặn. Spec đó cố ý chỉ cho xem. Kết quả là khi thấy mạng chung của tòa nhà sắp chạm ngưỡng, Quản trị viên chỉ có thể chờ. Cư dân trong mạng đó sẽ bị chặn 15 hoặc 60 phút, rồi mới được gỡ bằng luồng của 0032.

Các lực chi phối:
- Xóa bộ đếm là nới lỏng một lớp bảo vệ chống dò mật khẩu. Nếu IP đó thật sự là kẻ dò, xóa là tặng thêm lượt. Thao tác phải có dấu vết.
- Gỡ chặn của 0032 là thao tác mạnh hơn (mở lại một IP đang bị chặn) mà chỉ có nhật ký, không có lý do hay giới hạn. Một lớp chống lạm dụng chặt hơn ở thao tác yếu hơn sẽ không nhất quán, và không chặn được một tài khoản Quản trị viên bị chiếm (người đó vẫn gỡ chặn được).
- Dòng bộ đếm thay đổi liên tục theo các lượt thử. Lúc Quản trị viên bấm, dòng có thể đã chuyển sang đang chặn hoặc đã hết cửa sổ. Trạng thái "đang chặn" cần đi sang luồng của 0032, không được xóa lẫn.
- Luật đếm (`CauGiuLuot`) khóa dòng bằng `FOR NO KEY UPDATE` và tự commit. Hoàn lượt (0030 AC-3) chỉ trừ khi `so_lan_sai > 0`. Thao tác mới phải sống chung với cả hai mà không đổi chúng.
- Quy mô một chung cư: hai bảng rất nhỏ, vài Quản trị viên.

## Options considered

### Option 1: Endpoint riêng `DELETE /ip-counters/{loai}`, chỉ xóa dòng đang đếm, kết quả ba giá trị

Câu `DELETE` có điều kiện "đang đếm" của 0033. Không xóa được thì đọc lại để trả `DANG_CHAN` hay `KHONG_CON_DEM`. Có nhật ký với loại riêng, không bắt lý do, không giới hạn.

**Pros**: hình dạng giống 0032 nên dễ đoán; không đụng hợp đồng của 0032; giao diện nói rõ vì sao không xóa được và dẫn sang tab "Đang chặn"; nhật ký phân biệt được gỡ chặn với xóa bộ đếm.
**Cons**: chép điều kiện cửa sổ thêm một lần; thêm một câu đọc khi không xóa được; không có lớp chống lạm dụng ngoài nhật ký.

### Option 2: Mở rộng `DELETE /ip-blocks/{loai}` của 0032 để xóa dòng ở mọi trạng thái

**Pros**: ít code nhất, một nút "xóa dòng" cho cả hai tab.
**Cons**: đổi AC-5 và hợp đồng của 0032 (gỡ dòng đang đếm hiện trả `daGo: false` và giữ bộ đếm); hai thao tác có rủi ro khác nhau chung một loại nhật ký; dễ xóa nhầm dòng đang chặn ở tab "Đang đếm".

### Option 3: Option 1 cộng bắt nhập lý do và giới hạn số lần xóa mỗi IP

**Pros**: dấu vết rõ hơn, kìm được việc xóa lặp lại cho cùng một kẻ dò.
**Cons**: cần chỗ lưu số lần xóa (bảng mới, hoặc đọc nhật ký qua service của `nhatky`); thêm bước nhập; vẫn không chặn được tài khoản Quản trị viên bị chiếm vì gỡ chặn không có giới hạn; lệch với 0032.

### Option 4: Danh sách IP tin cậy được miễn đếm

**Pros**: giải quyết tận gốc cho mạng tòa nhà, không phải xóa lặp lại.
**Cons**: là một tính năng khác: bảng mới, hạn dùng, cách gỡ khỏi danh sách, và một lỗ hổng lâu dài nếu IP đó bị lợi dụng. Vượt xa phạm vi "xóa bộ đếm".

## Rationale

Option 1 vì nó là bước nhỏ nhất đáp ứng nhu cầu (can thiệp trước khi bị chặn) mà vẫn giữ nguyên hợp đồng, luật đếm và mức chống lạm dụng mà 0032 đã chọn. Điều kiện nằm trong chính câu `DELETE`, nên đường đua với `CauGiuLuot` được PostgreSQL xử lý: `DELETE` chờ khóa dòng rồi kiểm lại điều kiện trên dòng mới (cơ chế kiểm lại của PostgreSQL ở mức `READ COMMITTED`; vì vậy service phải giữ mức cô lập mặc định). Như vậy một dòng vừa bị chặn không bao giờ bị xóa lẫn. Kết quả ba giá trị tốn thêm một câu đọc rẻ, đổi lại Quản trị viên biết ngay phải sang tab "Đang chặn" khi dòng vừa bị chặn đúng lúc bấm, đúng tình huống dễ gặp nhất với một dòng "sắp bị chặn".

Không bắt lý do và không giới hạn, vì giới hạn ở thao tác yếu hơn không bảo vệ thêm được gì khi thao tác mạnh hơn (gỡ chặn) không có giới hạn. Nhật ký ghi mức bộ đếm lúc xóa để người kiểm tra thấy được việc xóa lặp lại. Option 3 và Option 4 được để ở Follow-up, chỉ làm khi nhật ký cho thấy có nhu cầu thật.

Xóa dòng thay vì đưa bộ đếm về 0: kết quả cho lượt kế tiếp giống nhau (`INSERT ... ON CONFLICT DO NOTHING` rồi đếm từ 1), giống `goChan` và job dọn, và `RETURNING` cho sẵn giá trị cho nhật ký.

Các quyết định nhỏ mình tự chọn:
- Helper `CauXoaDem` dùng chung cho hai bảng, thay vì chép câu vào hai repository (phương án dự phòng: chép như `goChan`).
- Tách `KhoaIpThamSo` từ `GoChanIpService`, thay vì gọi một hàm tĩnh của service kia.
- Toast `DANG_CHAN` không tự tắt để đạt WCAG 2.2.1 khi có nút, thay vì toast 5 giây có nút.
