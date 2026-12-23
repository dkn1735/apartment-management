# 0044. Lý do: lọc nhân viên theo tòa phụ trách trên `/tai-khoan`

Bản ghi quyết định cho [index.md](index.md). `/develop` không cần đọc file này để build.

## Context

Từ spec 0022, nhân viên có vai trò theo tòa (BQL, kỹ thuật, bảo vệ) chỉ làm việc ở các tòa được gán trong `phan_cong_toa_nha`. Admin gán tòa ở trang chi tiết của từng tài khoản. Muốn biết tòa A hiện có những ai phụ trách, hay ai có vai trò theo tòa mà chưa được gán (nên không làm được gì), Admin phải mở lần lượt từng tài khoản nhân viên.

Trang `/tai-khoan` đã có ô "Tòa" (spec 0042 cho BQL, spec 0043 cho Admin), nhưng ô này lọc theo hồ sơ cư trú của cư dân. Spec 0043 cố ý giữ nghĩa đó và thêm dòng gợi ý "Theo hồ sơ cư trú của cư dân", vì ghép ô này với bộ lọc vai trò nhân viên dễ gây hiểu nhầm. Spec 0043 cũng để lại Follow-up: nếu Admin cần tìm nhân viên theo tòa, làm một bộ lọc riêng thay vì đổi nghĩa ô cũ.

Các ràng buộc từ hệ thống hiện có: `phan_cong_toa_nha` không có ngày kết thúc (gỡ là xóa dòng), dòng phân công chỉ tồn tại khi tài khoản còn vai trò theo tòa (spec 0022 AC-11), BQL chỉ thấy cư dân thuần nên không bao giờ thấy nhân viên, và Admin đã có endpoint danh sách tòa `GET /api/v1/accounts/building-options`. Bộ lọc tài khoản (`TaiKhoanQuery.DieuKien`) đã có khuôn cho luật "tòa cư trú" ở `ToaCuDanQuery`, gồm đoạn SQL lọc và một hàm đọc theo lô.

Nếu không làm, Admin tiếp tục rà nhân viên bằng tay, và nhân viên quên gán tòa chỉ bị phát hiện khi họ báo không làm được việc.

## Options considered

### Option 1: Ô riêng "Tòa phụ trách" với tham số riêng, kèm cột

Thêm `maToaNhaPhuTrach` và `chuaPhanCongToa` vào `GET /api/v1/accounts`, một ô lọc mới cho Admin, và trường `toaNhaPhuTrach` hiện thành cột.

**Pros**:
- Mỗi ô một nghĩa; ô "Tòa" và URL cũ không đổi.
- Ghép được với mọi bộ lọc theo cùng luật VÀ, không thêm luật đặc biệt.
- Cột cho Admin thấy ngay người gán nhiều tòa phụ trách những tòa nào.

**Cons**:
- Thêm một ô và một cột trên một trang vốn đã nhiều bộ lọc.
- `TaiKhoanTomTat` thêm trường bắt buộc, phải sửa mọi chỗ dựng record.

### Option 2: Chế độ của ô "Tòa" cũ

Một công tắc "theo cư trú / theo phụ trách" đổi nghĩa ô "Tòa" hiện có, thêm một tham số chế độ trên URL.

**Pros**:
- Không thêm ô; giao diện gọn hơn.
- Dùng lại nguyên danh sách tòa và lựa chọn tạm của ô cũ.

**Cons**:
- Một ô hai nghĩa: ai đọc URL hay ảnh chụp màn hình phải để ý chế độ mới hiểu kết quả.
- Không lọc được cả hai cùng lúc (ví dụ cư dân tòa B đồng thời phụ trách tòa A).
- Tham số `maToaNha` đổi nghĩa theo một tham số khác, làm luật kiểm và luật 404 của spec 0042 phức tạp hơn.

### Option 3: Ô "Tòa" cũ khớp cả cư trú lẫn phụ trách

Ô "Tòa" trả mọi tài khoản liên quan tới tòa đó, theo hồ sơ cư trú HOẶC theo phân công.

**Pros**:
- Không thêm gì trên giao diện.
- "Mọi người của tòa A" trong một lần chọn.

**Cons**:
- Đổi nghĩa ô đã ship ở spec 0042, 0043, trái với Follow-up của spec 0043 và với mô tả trong scope.
- Với BQL, luật phạm vi và luật 404 theo tòa đã gắn với hồ sơ cư trú; trộn phân công vào sẽ phải viết lại.
- Không tách được "chỉ nhân viên" khỏi "chỉ cư dân" bằng ô này.

## Rationale

Option 1 được chọn vì lực chính ở đây là giữ nghĩa ô "Tòa" đã ship. Spec 0043 đã phải thêm dòng gợi ý chỉ để giảm nhầm lẫn của một ô; Option 2 và 3 đều làm nhầm lẫn đó nặng hơn, và Option 3 còn phá luật phạm vi của BQL. Một tham số riêng cũng khớp với khuôn sẵn có: luật SQL nằm ở một lớp như `ToaCuDanQuery`, điều kiện ghép VÀ trong `DieuKien.tu`, không cần nhánh mới trong service.

Người dùng chọn các quyết định nhỏ đi kèm theo khuyến nghị. Không kiểm vai trò người gọi khi có tham số mới, vì BQL chỉ thấy cư dân thuần và cư dân thuần không bao giờ có phân công, nên kết quả tự nhiên luôn rỗng và không lộ gì; thêm luật 400 hay 403 chỉ tốn code mà không bảo vệ thêm. Ghép VÀ giữa hai ô tòa giữ một luật duy nhất cho mọi bộ lọc; trường hợp ra rỗng là cái giá chấp nhận được, rẻ hơn một luật loại trừ hay ô tự xóa. Lựa chọn "Chưa được gán tòa" rẻ (một `NOT EXISTS`) và giải đúng một việc Admin hay cần. Danh sách tòa dùng lại `building-options` nên trang chỉ gọi một lần cho cả hai ô. Cột riêng (thay vì gộp vào cột "Tòa") theo cùng lý do tách ô: một cột một nghĩa. Sắp theo tên để khớp thứ tự trong ô lọc.

Mình chốt hai điểm kỹ thuật. Thứ nhất, cờ "chưa gán" là tham số boolean riêng `chuaPhanCongToa`, đối xứng với `chuaCoHoSo`, thay vì một giá trị đặc biệt trong `maToaNhaPhuTrach`, vì trộn cờ với mã thật dễ đụng một mã tòa có thật và khó mô tả trong OpenAPI. Thứ hai, luật đọc nằm ở lớp mới `ToaPhuTrachQuery` thay vì thêm vào `PhanCongToaNhaRepository`, để repository đó tiếp tục chỉ lo ghi và đọc phân công của một người, còn lớp mới là nơi duy nhất viết luật lọc danh sách, giống cặp `ToaCuDanQuery` sẵn có.

### Sau cross check

Một lượt cross check độc lập (model khác) chỉ ra rằng luật "chưa được gán tòa" bị viết hai nơi: SQL ở backend và một danh sách vai trò lặp lại ở frontend. Người dùng chọn thêm trường `chuaGanToa` do server tính từ `PhamViTinhToan.THEO_TOA`, nên chỉ còn một nơi giữ luật; cái giá là một trường bắt buộc nữa trong `TaiKhoanTomTat`. Cũng sau lượt đó, spec ghi rõ dạng SQL của `chuaPhanCong`, thứ tự lỗi độc lập với `chuaCoHoSo`, nơi gọi `danhSach` phải sửa, các chỗ dựng `TaiKhoanTomTat`, và bất biến dọn phân công (đã kiểm: chỉ một đường gỡ vai trò). Không thêm join phòng thủ khi lọc theo tòa vì bất biến đó đã có test của spec 0022 giữ.
