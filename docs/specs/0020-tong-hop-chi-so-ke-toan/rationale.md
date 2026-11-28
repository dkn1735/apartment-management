# 0020. Lý do và các phương án

## Context

Kế toán cần lượng điện, nước của mọi căn trong một kỳ để chuyển sang tính phí (`API-UC03-06`, đầu vào của UC04). Số liệu nằm ở `bang_ghi_chi_so` và `dong_ho_tieu_thu`, nhưng một kỳ của một căn không chỉ là "một bản ghi". Spec 0017 cho thay hoặc ngừng đồng hồ giữa tháng, và lưu chỉ số lúc tháo (có thể không đọc được). Spec 0018 cho bản ghi ở ba trạng thái. Spec 0019 thêm báo sự cố, từ chối, duyệt theo loại ngoại lệ, và dây chuyền làm đổi lượng của kỳ sau khi duyệt một kỳ cũ. Đoạn tiêu thụ từ lần ghi cuối tới lúc tháo đồng hồ không có dòng nào trong `bang_ghi_chi_so`.

Ba spec trước để lại câu hỏi cho tính năng này: cộng đoạn của đồng hồ cũ thế nào (0017), chỉ cộng `'Đã ghi nhận'` và khóa sửa ra sao (0018), xử lý xác minh và dây chuyền chạm kỳ đã tính phí (0019). Bảng `chi_tiet_khoan_phi` (`V3`) đã có `ma_ban_ghi_chi_so` UNIQUE trỏ tới bản ghi, nên UC04 nối dòng phí với bản ghi; nhưng phân hệ tính phí chưa tồn tại.

Ràng buộc: modular monolith, phân hệ chỉ gọi nhau qua service công khai, không đọc bảng của nhau. Mọi nhân viên hiện phụ trách mọi tòa. Quy mô là một khu chung cư (vài trăm tới vài nghìn căn). Đặc tả Excel của API này phần lớn là mẫu chung (body trả về, luật nghiệp vụ chép từ `API-UC03-03`).

Nếu không chốt, UC04 sẽ tự đọc bảng chỉ số, tự đặt luật "bản ghi nào hợp lệ" lần thứ hai, và kế toán lập phí trên số còn chờ xác minh mà không biết.

## Options considered

### Option 1: Tính lúc đọc trong Java, dòng căn × loại kèm đoạn (chọn)

Một câu SQL lấy đồng hồ của kỳ, bản ghi của kỳ và số tổng hợp theo đồng hồ (qua `LATERAL`). Hai hàm thuần dựng đoạn và tình trạng dòng. Lọc, sắp, phân trang và tóm tắt làm trong bộ nhớ trên cùng một danh sách, qua service công khai mà UC04 cũng gọi.

**Pros**:
- Một nơi duy nhất giữ luật; API danh sách, tóm tắt và UC04 không thể lệch nhau.
- Luật khó (đoạn ngừng, ngoại lệ bản ghi lỗi, dây chuyền) nằm trong hàm thuần, unit test được không cần database.
- Không migration, không đổi luồng ghi.

**Cons**:
- Mỗi request tính cả kỳ và tòa; giới hạn ở quy mô vài nghìn căn.
- Lọc theo tình trạng không đẩy xuống SQL được.

### Option 2: Một câu SQL lớn, lọc và phân trang ở database

CTE gom đồng hồ, bản ghi và đoạn ngừng, tính tình trạng bằng `CASE`, `LIMIT/OFFSET` trên kết quả.

**Pros**:
- Chạy được ở quy mô lớn, chỉ trả đúng trang.

**Cons**:
- Luật nghiệp vụ viết bằng SQL khó đọc và khó test từng ca; tóm tắt và UC04 cần câu thứ hai hoặc thứ ba, dễ lệch.
- Chưa có vấn đề hiệu năng nào được đo để biện minh.

### Option 3: Bảng ảnh chụp khi kế toán chốt kỳ

Kế toán bấm chốt; hệ thống ghi một bảng tổng hợp theo căn và kỳ, rồi khóa các luồng làm đổi số của kỳ đó.

**Pros**:
- Số liệu tính phí đứng yên, có khóa thật ngay.

**Cons**:
- Lưu giá trị suy ra, dễ cũ; cần migration và luồng mở lại kỳ.
- Làm trước mục hoãn "Mở, chốt và ghi bù kỳ chỉ số" và một phần việc của UC04.

## Rationale

Option 1 khớp với quy mô thật (một khu, vài nghìn căn) và với luật dự án là tính lúc đọc khi chưa đo được vấn đề. Điểm khó của tính năng không nằm ở hiệu năng mà ở luật: đoạn ngừng, bản ghi lỗi của đồng hồ đã thay, dây chuyền của 0019. Hàm thuần trong Java là nơi các luật đó test được rõ nhất, và một service dùng chung loại bỏ nguy cơ UC04 đặt lại luật. Option 2 chỉ đáng khi số căn vượt mức trên và có số đo. Option 3 giải quyết khóa sau tính phí trước khi có hóa đơn nào, nên bị gác lại; khóa đúng chỗ là nơi tạo liên kết hóa đơn, tức là UC04.

Các lựa chọn con, đều do kỹ sư chọn trong buổi thiết kế:
- **Hình dạng**: căn × loại kèm đoạn, thay vì mỗi đồng hồ một dòng (kế toán phải tự cộng khi thay giữa tháng) hay mỗi căn một dòng (khó lọc và báo tình trạng theo loại).
- **Tập căn**: chỉ căn có đồng hồ trong kỳ, không xét trạng thái sử dụng (căn trống vẫn có thể tiêu thụ thật). Bỏ khu vực dùng chung vì không gắn với phí của căn nào.
- **Kỳ**: mọi kỳ tới kỳ hiện tại, kỳ hiện tại đánh dấu tạm tính. Giao diện mặc định kỳ liền trước, là kỳ thường được tính phí.
- **Đoạn ngừng**: tính lúc đọc, không lưu. Ghi một bản ghi thật lúc ngừng sẽ vướng `ma_nv_ky_thuat NOT NULL` và `uq_bgcs_dongho_ky` khi kỳ đó đã có bản ghi, và phải sửa luồng ngừng, thay của 0017. Bỏ qua đoạn này thì thất thu.
- **Không đọc được số cuối**: báo `'Không đọc được'`, không cộng gì. Ước tính là quyết định về tiền, thuộc UC04.
- **Tình trạng dòng**: một giá trị theo mức ưu tiên, vì lọc và đếm dễ; chi tiết vẫn nằm trong đoạn.
- **Có thể tính lại**: nhãn cảnh báo, không chặn đủ số, để một bản ghi cũ treo không chặn mọi kỳ sau.
- **Số tổng**: endpoint tóm tắt riêng, giữ `PageResponse` chuẩn của spec 0001.
- **Trang**: `/chi-so/tong-hop` riêng, không chia `/chi-so` thành hai trang theo vai trò.
- **Khóa sau tính phí**: để UC04, ghi hợp đồng. Một interface chờ sẵn trong `chiso` với bản cài không làm gì là code chết; chốt kỳ (Option 3) làm trước việc của phân hệ khác.
- **Quyền**: chỉ kế toán, đúng scope và Excel.
- **Đường dẫn**: giữ `/meter-readings/batch` để truy vết với Excel, như 0018 và 0019 đã giữ đường dẫn gốc.
- **Xuất tệp**: chưa làm, vì UC04 đọc qua service.

Quyết định do người viết spec chốt (kỹ sư không cần cân nhắc):
- **Một câu SQL cho mỗi lần tính** (sau bản soát chéo). Ban đầu spec định dùng ba câu trong một transaction `REPEATABLE_READ`, nhưng mức cô lập bị bỏ qua khi UC04 gọi từ trong transaction của nó, nên ảnh chụp mất âm thầm. Một câu SQL luôn thấy một ảnh chụp, bất kể người gọi. Phương án kế: `REQUIRES_NEW` cộng `REPEATABLE_READ`, nhưng tách UC04 khỏi transaction của chính nó.
- **Kỳ mặc định và giới hạn kỳ lấy từ server** (`kyHienTai` trong tóm tắt), không tính từ giờ trình duyệt, theo cùng luật của 0018. Phương án kế: một endpoint riêng trả `kyHienTai`, thêm một lần gọi.
- **Hai tổng lượng trong tóm tắt**: `tongLuongDuSo` cho số tính phí được ngay, `tongLuongTieuThu` cho mọi lượng đã ghi nhận, để kế toán không nhầm số của dòng chưa đủ thành số tính phí.
- **Bản ghi lỗi của đồng hồ đã ngừng trong kỳ không kéo dòng xuống**, khi đoạn ngừng đọc được số, vì đoạn ngừng đã bao lượng đó. Ca thường gặp là đồng hồ báo hỏng rồi được thay. Phương án kế: luôn tính, khiến dòng đủ số bị báo thiếu.
- **Nhãn tính lại chính xác theo dây chuyền** (`R(M) < K < M`), thay vì "có bất kỳ bản ghi chờ cũ hơn", để không cảnh báo thừa khi giữa K và M đã có bản ghi ghi nhận.
- **Không index mới**: câu bản ghi theo tập mã đồng hồ dùng `uq_bgcs_dongho_ky`. Phương án kế: index trên `ky_ghi_chi_so`, chỉ cần khi truy vấn theo kỳ mà không theo đồng hồ.
- **Sắp xếp** theo `maCanHo` (mặc định) và `luongTieuThu`, vì kế toán tra theo căn hoặc tìm căn dùng nhiều nhất. Phương án kế: thêm `tinhTrang`, nhưng bộ lọc tình trạng đã đủ.
- **Không đổi seed**: seed đã có thay giữa tháng (`SEED-DH-005` sang `SEED-DH-009`) và ngừng không đọc được số (`SEED-DH-006`).
