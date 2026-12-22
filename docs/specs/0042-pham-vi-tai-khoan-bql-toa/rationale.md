# 0042. Lý do: phạm vi tài khoản của BQL theo tòa

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này.

## Context

Spec 0008 cho BQL quản lý mọi tài khoản cư dân thuần trên toàn khu, vì lúc đó chưa có khái niệm nhân viên thuộc tòa. Spec 0022 thêm bảng `phan_cong_toa_nha`, và từ đó mọi phân hệ (căn hộ, cư trú, phương tiện, chỉ số, phí) chỉ cho BQL làm việc trong tòa được gán. Riêng `/tai-khoan` vẫn mở toàn khu, nên BQL tòa A có thể xem số điện thoại, email, CCCD và khóa hay đặt lại mật khẩu cho cư dân tòa B. Spec 0022 đã ghi rõ đây là việc để lại sau, và spec 0008 đã đặt sẵn một chỗ duy nhất để sửa (`TaiKhoanPhamViService`).

Khó ở chỗ tài khoản và hồ sơ cư trú là hai thứ tách rời. Tài khoản cư dân được tạo trước (spec 0008), rồi BQL mới thêm hồ sơ cư trú cho nó (spec 0014), và ô chọn cư dân khi thêm hồ sơ tìm trên toàn hệ thống vì người chưa có hồ sơ chưa thuộc tòa nào. Một cư dân có thể có hồ sơ ở nhiều tòa, có hồ sơ đang chờ xác minh, đã hết hiệu lực, bị từ chối hay bị hủy. Nếu "thuộc tòa" được định nghĩa hẹp quá, tài khoản vừa tạo sẽ biến mất khỏi tay người tạo, hoặc cư dân đã chuyển đi không còn ai đặt lại mật khẩu để xem nợ cũ. Nếu rộng quá, việc thu hẹp chỉ là hình thức.

Còn một đường lộ thứ hai ngoài `/tai-khoan`: ô chọn cư dân (`GET /residency-records/resident-options`) trả về số điện thoại, email và CCCD của mọi cư dân khớp từ khóa, kể cả khớp một phần tên. Thu hẹp `/tai-khoan` mà để nguyên ô này thì BQL vẫn dò được danh bạ cư dân toàn khu.

Phạm vi phải nhất quán trên ba đường (danh sách có phân trang trong SQL, kiểm một tài khoản dưới khóa dòng, ô chọn cư dân) và không được đổi thứ tự kiểm 404 rồi 403 mà spec 0008 dựa vào để không lộ sự tồn tại của tài khoản.

## Options considered

### Option 1: Mở rộng `TaiKhoanPhamViService`, luật tòa viết một lần trong `auth.repository.ToaCuDanQuery` bằng SQL chỉ đọc

Một lớp truy vấn trong `auth` giữ đoạn SQL "tòa của cư dân" (nối `ho_so_cu_tru`, `can_ho`, `tang`) và luật trạng thái được tính. Danh sách ghép đoạn đó vào `WHERE` để phân trang đúng; kiểm một tài khoản và trường `toaNha` dùng phương thức theo lô của cùng lớp; ô chọn cư dân cũng ghép cùng đoạn đó. Tòa của BQL lấy từ `PhamViTruyCapService`.

**Pros**:
- Một nơi duy nhất cho luật, nên ba đường không lệch nhau.
- Phân trang và `totalElements` đúng ngay trong SQL, không lọc trong bộ nhớ.
- Không có migration, không đụng service ghi của `cutru`.

**Cons**:
- `auth` đọc thẳng bảng của `cutru` và `canho`. Có tiền lệ ở `hotro` và `thanhtoan`, nhưng đây vẫn là một chỗ nối giữa các phân hệ cần nhớ khi đổi schema.

### Option 2: Hỏi `CuTruService` lấy tập mã cư dân theo tòa, rồi truyền vào truy vấn của `auth`

`cutru` thêm phương thức công khai trả tập `maCuDan` có hồ sơ được tính ở các tòa cho trước, và tập `maCuDan` có hồ sơ bất kỳ (để suy ra cư dân chưa có hồ sơ). `auth` truyền các tập này vào SQL dưới dạng `= ANY(:ma)`. Giống cách `/residency-records` lấy tập căn hộ từ `canho`.

**Pros**:
- Đúng luật "chỉ gọi qua service công khai" theo nghĩa chặt nhất.
- `cutru` giữ luật trạng thái hồ sơ của mình.

**Cons**:
- Cư dân chưa có hồ sơ phải tính bằng "không thuộc tập mọi cư dân có hồ sơ", tức là kéo cả tập cư dân toàn khu về bộ nhớ ở mỗi request.
- Luật bị chia đôi: trạng thái ở `cutru`, phần ghép với cư dân thuần và bộ lọc ở `auth`; ô chọn cư dân lại cần thêm một đường nữa.
- Mảng tham số lớn dần theo số cư dân.

### Option 3: Cột `ma_toa_nha` (hoặc bảng nối) trên `cu_dan`, đồng bộ khi ghi hồ sơ cư trú

Lưu sẵn tòa của cư dân vào một bảng riêng, cập nhật ở mọi service ghi hồ sơ cư trú hoặc bằng trigger, rồi `auth` chỉ đọc bảng của mình.

**Pros**:
- Truy vấn danh sách đơn giản và nhanh nhất.
- `auth` không đọc bảng của phân hệ khác.

**Cons**:
- Cần migration, nạp lại dữ liệu cũ, và năm đến sáu chỗ ghi ở `cutru` (thêm, sửa, duyệt, từ chối, hủy, hết hạn tự động) phải nhớ cập nhật; quên một chỗ là phạm vi sai mà không ai thấy.
- Trigger giấu logic khỏi code Java và test đơn vị.
- Giải một vấn đề hiệu năng chưa hề đo được.

### Option 4: Thêm cột người tạo trên tài khoản, BQL thấy cư dân mình tạo cộng cư dân tòa mình

Thay vì cho mọi BQL thấy cư dân chưa có hồ sơ, chỉ người tạo thấy.

**Pros**:
- Chặt hơn với tài khoản vừa tạo.

**Cons**:
- Cần migration và nạp ngược cho tài khoản cũ (không biết ai tạo).
- BQL khác không giúp được khi người tạo vắng; Admin phải can thiệp.
- Engineer đã chọn "mọi BQL thấy cư dân chưa có hồ sơ" trong buổi thiết kế.

## Rationale

Lực quyết định là ba đường (danh sách có phân trang, kiểm một tài khoản dưới khóa, ô chọn cư dân) phải dùng **cùng một** luật, và danh sách phải đếm đúng trong SQL. Option 1 đạt cả hai với ít thay đổi nhất: một lớp truy vấn mới, không migration, không chạm vào service ghi của `cutru`. Option 2 giữ ranh giới phân hệ chặt hơn trên giấy, nhưng phải tính "cư dân chưa có hồ sơ" bằng phép trừ tập toàn khu, và chia luật ra hai nơi, nên dễ lệch hơn chính cái ranh giới nó bảo vệ. Repo đã chấp nhận kiểu SQL chỉ đọc nối bảng phân hệ khác ở `hotro` và `thanhtoan`; ghi rõ ở Consequences là đủ. Option 3 là tối ưu sớm và mở thêm nhiều chỗ quên đồng bộ. Option 4 trái với lựa chọn của engineer và cần migration.

Các luật nghiệp vụ do engineer chốt trong buổi thiết kế: tính hồ sơ `Hợp lệ`, `Chờ xác minh`, `Hết hiệu lực` (để BQL tòa cũ vẫn lo được nợ cũ, và kết thúc hồ sơ không làm mất phạm vi); cư dân chưa có hồ sơ thì mọi BQL thấy (để luồng tạo rồi thêm hồ sơ không gãy); BQL chưa gán tòa chỉ thấy cư dân chưa có hồ sơ; ngoài phạm vi trả 404 như spec 0008; ô chọn cư dân cho tìm tự do trong phạm vi, ngoài phạm vi phải khớp đúng số điện thoại hoặc CCCD (vẫn thêm được người chuyển tòa mà không dò được danh bạ); không tính người xác minh (`ma_nvbql_xac_minh`) vào phạm vi; không khóa thêm khi ghi hồ sơ cư trú; thêm cột Tòa và bộ lọc `maToaNha`, `chuaCoHoSo` dạng hai tham số riêng; trường `toaNha` ở cả danh sách và chi tiết.

Các điểm nhỏ mình tự quyết khi viết spec:
- **Tòa của BQL lấy qua `PhamViTruyCapService`**, không đọc `phan_cong_toa_nha` trực tiếp, để luật "vai trò toàn khu thắng" và việc gỡ tòa có hiệu lực ngay giống mọi phân hệ khác. Phương án thay thế là đưa tòa vào access token; bị loại vì gỡ tòa sẽ chậm tới 15 phút.
- **Trường `toaNha` liệt kê mọi tòa của cư dân, kể cả tòa ngoài phạm vi BQL**, vì nó giải thích vì sao tài khoản nằm trong danh sách và tên tòa không phải dữ liệu cá nhân. Phương án thay thế là chỉ hiện tòa trong phạm vi; bị loại vì một cư dân hai tòa sẽ trông như chỉ ở một tòa.
- **Bộ lọc `maToaNha` của Admin không trả 404**, vì Admin có `PhamViTruyCap.maToaNha` rỗng (Admin không phải vai trò theo tòa hay toàn khu), và Admin không có gì để giấu. Tòa không tồn tại cho trang rỗng.
- **Ô lọc Tòa chỉ hiện cho BQL** trên giao diện, vì Admin không gọi được `GET /api/v1/buildings`. Mở endpoint đó cho Admin là đổi ma trận RBAC, để ở Follow-up.
- **Luật khớp chính xác được ép lại ở server khi thêm hồ sơ cư trú (AC-14)**, bằng trường `dinhDanhXacNhan`. Kiểm tra chéo chỉ ra rằng `ThemHoSoCuTruService` chỉ kiểm căn hộ, nên BQL gửi thẳng một `maCuDan` đoán được (mã tăng dần) là đọc được thông tin cá nhân và kéo cư dân vào phạm vi của mình. Phương án thay thế là cấm hẳn thêm hồ sơ cho cư dân ngoài phạm vi; bị loại vì trái với lựa chọn cho phép thêm người chuyển tòa.
- **`NguoiQuanLy` giữ nguyên**, `TaiKhoanPhamViService` tự gọi `PhamViTruyCapService` (đã cache trong request), vì record này dùng ở hơn 13 chỗ, kể cả các controller IP không liên quan.
- **Ô chọn cư dân xét mọi tài khoản có `cu_dan`**, không chỉ cư dân thuần, vì ô chọn hiện nay đã như vậy (BQT kiêm cư dân vẫn được thêm hồ sơ).
