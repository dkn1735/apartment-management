# 0022. Gán nhân viên vào tòa nhà: lý do và các phương án

## Context

Spec 0004 và 0006 giả định một ban quản lý cho cả khu: mọi người có vai trò nhân viên đều có phạm vi là mọi tòa. Giả định này sai khi khu có nhiều tòa do các nhóm khác nhau phụ trách. Schema gốc không có bảng gán nhân viên vào tòa; chỉ `ke_toan.pham_vi_phu_trach` là chuỗi tự do. Bản demo hiện chỉ có một tòa nên chưa lộ vấn đề, và các lớp chặn ngoài phạm vi ở mọi phân hệ chưa từng được chạy với dữ liệu thật (ghi chú trong verify của spec 0019 và 0021).

Các lực ràng buộc:
- `PhamViTinhToan` là nơi duy nhất tính phạm vi tòa. Spec 0006 và 0008 đã hứa rằng khi có phân công thì chỉ sửa ở đó.
- `PhamViTruyCap.maToaNha` là một danh sách phẳng, dùng ở khoảng 40 chỗ kiểm, nhiều chỗ có dạng `coVaiTro(BAN_QUAN_LY) && maToaNha().contains(...)`.
- Vai trò trong request lấy từ access token, còn trang hồ sơ đọc vai trò từ DB. Gỡ vai trò chỉ có hiệu lực ở lần làm mới phiên kế tiếp.
- Gỡ vai trò xóa hẳn dòng ở bảng vai trò (`nhan_vien_bql`, ...), khóa ngoại `ON DELETE RESTRICT`.
- `auth` đã gọi `canho` (`PhamViTinhToan` gọi `ToaNhaService`), và `canho` đã gọi `auth` (`PhamViTruyCapService`).
- Admin không vào được `/toa-nha` và không có phạm vi tòa.
- Đồ án nhóm hai người, quy mô một khu chung cư, mức GA cho tính năng này.

Nếu không quyết, mọi nhân viên tiếp tục thấy mọi tòa, các phân hệ sau (phí, sự cố, bảo trì) sẽ xây thêm trên một phạm vi sai.

## Options considered

### Option 1: Bảng phân công theo người dùng, hợp nhất phạm vi, vai trò toàn khu thắng

Bảng `phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha, gan_luc)`. `PhamViTinhToan` trả mọi tòa khi có vai trò toàn khu, ngược lại trả tòa được gán khi có vai trò theo tòa.

**Pros**:
- Chỉ sửa `PhamViTinhToan` và hai nơi gọi. Mọi chỗ kiểm và hợp đồng API giữ nguyên.
- Khóa theo người nên gỡ một vai trò không bị khóa ngoại chặn, và luật "mất vai trò theo tòa cuối cùng thì xóa" đơn giản.

**Cons**:
- Người có cả hai loại vai trò nhận quyền ghi của vai trò theo tòa ở mọi tòa.

### Option 2: Phạm vi riêng theo từng vai trò

`PhamViTruyCap` mang một bản đồ từ vai trò tới danh sách tòa, mỗi chỗ kiểm hỏi phạm vi của đúng vai trò nó cần.

**Pros**:
- Đúng nhất: BQL chỉ ghi ở tòa được gán dù người đó là BQT.

**Cons**:
- Phải sửa khoảng 40 chỗ kiểm ở bốn phân hệ, đổi DTO dùng chung và nhiều test. Trái với lời hứa "chỉ sửa một chỗ" của spec 0006.
- Giải một ca chưa có trong dữ liệu thật.

### Option 3: Phân công theo mã nhân viên của từng bảng vai trò

Ba bảng nối `nhan_vien_bql_toa_nha`, `nhan_vien_ky_thuat_toa_nha`, `nhan_vien_bao_ve_toa_nha` khóa theo `ma_nv`.

**Pros**:
- Phân công gắn đúng với vai trò; gần mô hình TPT (mỗi vai trò một bảng con) của spec 0002.

**Cons**:
- Gỡ vai trò xóa dòng `nhan_vien_*` nên bị `ON DELETE RESTRICT` chặn, hoặc phải đổi sang `CASCADE` (lệch quy ước).
- Ba bảng, ba truy vấn, vẫn phải hợp nhất ở `PhamViTinhToan`.

### Option 4: Cột chữ tự do kiểu `pham_vi_phu_trach`

Thêm cột chuỗi liệt kê mã tòa vào từng bảng vai trò.

**Pros**:
- Không thêm bảng.

**Cons**:
- Không có khóa ngoại, không có index, phải tách chuỗi khi kiểm quyền. Dữ liệu sai lặng lẽ cho phạm vi sai.

## Rationale

Option 1 giữ đúng ranh giới mà spec 0006 đã dựng: phạm vi là một danh sách do một lớp tính. Nhờ vậy, tính năng có tác động rộng (mọi API theo tòa) chỉ cần sửa ở một chỗ, và mức GA dồn công vào test ngoài phạm vi thật ở bốn phân hệ thay vì sửa lại khoảng 40 chỗ kiểm. Giới hạn của việc hợp nhất được ghi rõ. Nếu ca đó xuất hiện, Option 2 vẫn làm được sau, vì bảng phân công không phải đổi. Khóa theo `ma_nguoi_dung` thay vì `ma_nv` vì gỡ vai trò xóa hẳn dòng vai trò. Option 3 vì vậy hoặc chặn việc gỡ vai trò, hoặc buộc đổi quy ước khóa ngoại.

Các quyết định đi kèm, mỗi quyết định nêu lựa chọn và phương án đứng sau:

- **Chỉ Admin gán**, không cho BQL. Admin đã giữ vai trò và trạng thái tài khoản (spec 0008). Cho BQL gán thì BQL tự mở rộng được phạm vi của mình. Phương án đứng sau: Admin gán BQL, BQL gán Kỹ thuật và Bảo vệ trong tòa mình.
- **Chưa gán thì không thấy gì**, không giữ "mọi tòa" cho người chưa gán. Mặc định an toàn và khớp quy tắc ngoài phạm vi là 404. Phương án đứng sau: thêm thông báo riêng trên giao diện.
- **Gán sẵn mọi nhân viên vào mọi tòa trong `V25`**, để nâng cấp không làm ai mất quyền giữa buổi demo. Phương án đứng sau: không gán gì, Admin gán tay.
- **Phân hệ `auth` sở hữu bảng**. Đây là dữ liệu phân quyền của người dùng; tính phạm vi, gỡ vai trò và trang tài khoản đều ở `auth`. `canho` chỉ gọi một hàm khi tạo tòa. Phương án đứng sau: `canho`, nhưng khi đó `auth` phải gọi `canho` ở ba chỗ và `canho` phải gọi `auth` để kiểm vai trò.
- **`PUT` cả danh sách**, không phải `PUT` và `DELETE` từng tòa. Khớp ô chọn nhiều tòa với một nút Lưu, tự nhiên lũy đẳng (gọi lại cùng dữ liệu cho cùng kết quả), một sự kiện nhật ký cho một lần lưu. Phương án đứng sau: từng tòa như `/roles/{vaiTro}`.
- **Không dùng mã phiên bản (`phienBan`) cho `PUT`**. Khóa dòng tài khoản đã xếp hàng các lần ghi. Nếu tăng `phien_ban` của tài khoản thì form sửa thông tin trên cùng trang sẽ báo lệch phiên bản sau mỗi lần gán tòa. Phương án đứng sau: mã phiên bản riêng cho phân công, ghi ở Follow-up.
- **`GET` của Admin trả mọi tòa kèm cờ `duocGan`**, không mở `GET /buildings` cho Admin. Một request đủ vẽ ô chọn, và ma trận phân quyền của spec 0006 không đổi.
- **Mất vai trò theo tòa cuối cùng thì xóa phân công**. Tránh việc sau này thêm lại vai trò thì phạm vi cũ lặng lẽ quay về. Đổi trạng thái tài khoản thì giữ, vì người bị khóa không đăng nhập được, và mở lại thì làm việc tiếp. Phương án đứng sau: giữ dòng nhưng không có tác dụng.
- **Gán cho người không có vai trò theo tòa thì 409**. Phương án đứng sau: cho lưu sẵn.
- **Cho gỡ BQL cuối cùng của một tòa**, chỉ nhắc trên trang tòa, vì Admin có thể đang chuyển giao. Phương án đứng sau: chặn 409, phải khóa theo tòa.
- **Tạo tòa tự gán người tạo trong cùng transaction** bằng một lời gọi trực tiếp. Phương án đứng sau: sự kiện ứng dụng (application event) do `auth` nghe. Cách đó gián tiếp hơn mà không bớt phụ thuộc, vì `canho` đã gọi `auth`.
- **Không thu hẹp phạm vi tài khoản của BQL**. Tài khoản cư dân mới tạo chưa có hồ sơ cư trú nên chưa thuộc tòa nào; thu hẹp sẽ làm gãy luồng tạo tài khoản rồi thêm hồ sơ. Ghi ở Follow-up.
- **Giao diện**: gán trên `/tai-khoan/[ma]` (nơi Admin đang làm việc) bằng danh sách checkbox, xem trên `/toa-nha/[maToaNha]` cho BQL và BQT. Checkbox đạt WCAG AA dễ hơn combobox chọn nhiều và đủ cho vài chục tòa.
- **Seed thêm tòa `B` và nhân viên riêng**, không dời tài khoản seed cũ. Tài khoản cũ vẫn ở tòa `A` nên phần lớn test cũ không đổi. Tòa `B` có đủ dữ liệu để test ngoài phạm vi ở bốn phân hệ.
