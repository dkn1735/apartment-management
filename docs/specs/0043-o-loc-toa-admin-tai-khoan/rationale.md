# 0043 · Rationale: Ô lọc Tòa cho Admin trên `/tai-khoan`: danh sách tòa qua một endpoint chỉ dành cho Admin trong phân hệ `auth`

_Lịch sử quyết định của spec 0043. Phần build ở [index.md](index.md)._

## Context

Từ spec 0042, `GET /api/v1/accounts` nhận hai bộ lọc `maToaNha` và `chuaCoHoSo` cho cả Admin lẫn BQL. Giao diện `/tai-khoan` chỉ hiện ô lọc Tòa cho BQL, vì danh sách lựa chọn lấy từ `GET /api/v1/buildings` (spec 0011). Endpoint đó có `@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, KY_THUAT })` và chỉ trả các tòa trong `PhamViTruyCap.maToaNha()` của người gọi. Với Admin, `PhamViTinhToan` không cấp tòa nào, vì Admin quản lý tài khoản chứ không vận hành tòa nhà.

Muốn lọc theo tòa, Admin hiện phải tự gõ `?maToaNha=...` lên URL. Admin là người quản lý tài khoản của cả khu (spec 0008), nên đây là chỗ hụt rõ nhất của tính năng 44.

Có hai ràng buộc. Một, `PhamViTruyCap.maToaNha()` được mọi phân hệ dùng qua `yeuCauToaNha` để quyết định ai đọc được gì. Cấp tòa cho Admin ở đó sẽ lan sang những chỗ không liên quan tới tài khoản. Hai, `muc-chuc-nang.ts` quyết định menu và việc chặn trang; scope ghi rõ Admin không được thêm quyền ghi nào.

Còn một điểm dễ hiểu nhầm. Ô "Tòa" lọc theo *tòa cư trú* (tòa có hồ sơ cư trú được tính, spec 0042), không theo *tòa phụ trách* của nhân viên (spec 0022). Admin thấy cả tài khoản nhân viên, nên có thể nghĩ chọn "Ban quản lý" cùng "Tòa A" sẽ ra BQL được gán tòa A. Thực tế trang sẽ rỗng.

## Options considered

### Option 1: Endpoint mới chỉ cho Admin trong `auth`

Thêm `GET /api/v1/accounts/building-options`, `@ChoPhep(QUAN_TRI_VIEN)`, trả mọi tòa qua `ToaNhaService` (dịch vụ công khai của `canho`, giống cách `TaiKhoanToaNhaService` đang dùng cho spec 0022). Giao diện chọn nguồn theo vai trò.

**Pros**:
- Không đụng `PhamViTinhToan` hay `yeuCauToaNha`, nên không phân hệ nào khác đổi hành vi.
- Endpoint nằm cạnh tài nguyên dùng nó (tài khoản), quyền rõ: chỉ Admin.
- Trả đúng hai trường cần cho ô chọn, không mang theo `soCanHo` hay phân trang.

**Cons**:
- Có hai nguồn danh sách tòa trên cùng một trang, giao diện phải rẽ nhánh theo vai trò.
- Thêm một endpoint ngoài danh mục 81 API.

### Option 2: Mở `GET /api/v1/buildings` cho Admin

Thêm `QUAN_TRI_VIEN` vào `@ChoPhep` và cho `PhamViTinhToan` cấp mọi tòa cho Admin.

**Pros**:
- Một nguồn duy nhất, giao diện không rẽ nhánh.
- Admin có thể xem thêm trang `/toa-nha` nếu sau này cần.

**Cons**:
- `PhamViTruyCap.maToaNha()` của Admin đổi từ rỗng sang mọi tòa, nên mọi chỗ gọi `yeuCauToaNha` phải được rà lại; chỉ cần một endpoint vô tình có Admin trong `@ChoPhep` là Admin đọc được dữ liệu vận hành.
- Đi ngược luật vai trò của spec 0022 (vai trò toàn khu là BQT và kế toán, không phải Admin).

### Option 3: Kèm danh sách tòa trong phản hồi `GET /api/v1/accounts`

Thêm một mảng tòa vào phản hồi danh sách tài khoản khi người gọi là Admin.

**Pros**:
- Không thêm endpoint, một request lấy đủ.

**Cons**:
- Phải đổi `PageResponse` dùng chung hoặc bọc thêm một lớp riêng cho một endpoint.
- Mỗi lần đổi trang hay bộ lọc lại gửi lặp cùng một danh sách; trộn dữ liệu danh mục vào dữ liệu phân trang.

## Rationale

Ràng buộc nặng nhất là `PhamViTruyCap.maToaNha()`: nó là chốt phạm vi của mọi phân hệ, và cấp tòa cho Admin ở đó (Option 2) đổi một bất biến toàn hệ thống chỉ để điền một ô chọn. Option 1 giải đúng nhu cầu (Admin cần biết có những tòa nào) mà không trao thêm quyền đọc dữ liệu vận hành. Nó khớp tinh thần "Done when" của scope: không thêm quyền ghi, ma trận không đổi. Option 3 trộn danh mục vào dữ liệu phân trang và lặp dữ liệu mỗi trang. Cái giá rẽ nhánh của Option 1 nhỏ, vì trang đã rẽ theo `laAdmin` ở ô Vai trò.

Bạn đã chọn giữ BQL ở `GET /api/v1/buildings` thay vì cho cả hai dùng endpoint mới. Cách này giữ luật phạm vi tòa ở một chỗ (spec 0011, 0022), không viết lặp trong `auth`. Phần ngữ nghĩa ô lọc được giữ nguyên (lọc theo tòa cư trú), chỉ thêm một dòng gợi ý cho Admin. Mở rộng sang tòa phụ trách của nhân viên là một quyết định khác, lớn hơn nhiều (đổi API và spec 0042), nên để lại Follow-up.

Các chi tiết mình chốt (bạn có thể đổi):
- **Đường dẫn** `/api/v1/accounts/building-options`: đường tĩnh, Spring ưu tiên nó hơn `/{maNguoiDung}` (`TaiKhoanController`), và mã người dùng (`ND` + 8 chữ số) không bao giờ trùng chuỗi này.
- **Nơi đặt logic**: thêm mới phương thức `luaChonToa()` vào `TaiKhoanToaNhaService` (hiện khoảng 172 dòng, thêm một phương thức vẫn dưới 200), lớp vốn đã phụ thuộc `ToaNhaService` và đã trả "mọi tòa" cho Admin. Controller mới `LuaChonToaNhaController`, vì `TaiKhoanToaNhaController` gắn `@RequestMapping` theo `{maNguoiDung}`.
- **Mảng không phân trang**: một khu chung cư có vài tới vài chục tòa, thấp hơn nhiều mức 100 mà `/buildings` và `CapNhatToaNhaRequest` đang dùng làm trần, nên trả cả danh sách là chấp nhận được.
- **Thời gian giữ cache**: dùng mặc định chung `staleTime: 30_000` của `frontend/src/lib/api/query-client.ts`, không đặt riêng.
- **Thứ tự theo tên**: thêm `ToaNhaQuery.tatCaTheoTen()` và `ToaNhaService.tatCaTheoTen()`, không sửa `tatCa()`, để thứ tự của spec 0022 không đổi. Sắp ở SQL thay vì ở frontend, để dùng đúng collation tiếng Việt của cột.
- **Dùng lại `auth.dto.ToaNhaTomTat`**: cùng hình dạng, nên OpenAPI chỉ có một schema và frontend dùng chung một kiểu. Javadoc của record được nới thành "mã và tên một tòa" thay vì gắn riêng với cư dân.
- **Lựa chọn tạm của AC-6 áp cho cả hai vai trò** (chỉ là hiển thị): mã trên URL luôn hiện trong ô kể cả lúc danh sách đang tải. Với BQL, cách xử lý lỗi vẫn là 404 cùng "Bỏ lọc tòa".
