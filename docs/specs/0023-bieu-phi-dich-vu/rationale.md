# 0023. Biểu phí dịch vụ: lý do và các phương án

## Context

Tính năng 26 mở đầu UC04 Tài chính. Bảng `bieu_phi_dich_vu` có từ `V3` (chép từ schema gốc 38 bảng) nhưng chưa có code nào dùng, và hình dạng của nó không chứa được nhu cầu thật: chỉ có một `don_gia_dinh_muc NOT NULL`, không có chỗ cho bậc giá điện nước, không có cột loại xe dù spec 0016 đã hứa `loai_phuong_tien` là khóa tra phí gửi xe, và cột `trang_thai_hieu_luc` lưu `'Đang áp dụng'` sẽ sai ngay khi một bản mới hơn tới hiệu lực. Đặc tả Excel của `API-UC04-01`, `02` chỉ là payload mẫu, nên mọi luật được chốt qua phỏng vấn ngày 2026-12-02.

Các lực chính:
- **Tiền thật phía sau.** Tính năng 27 sẽ lập thông báo phí từ biểu phí này. Nếu giá của một tháng đã tính phí có thể đổi, thông báo phí không còn tái lập được và cư dân có thể bị tính hai mức cho cùng một kỳ. Khóa ngoại `chi_tiet_khoan_phi.ma_bieu_phi ON DELETE RESTRICT` chỉ chặn xóa, không chặn sửa.
- **Chỉ số ghi mỗi tháng một lần.** Lượng điện nước chỉ biết theo kỳ (spec 0018, 0020), nên mọi thay đổi giá giữa tháng buộc tính năng 27 chia lượng theo ngày một cách đoán mò.
- **Ranh giới tính phí đã có.** Spec 0020 quy định chỉ lập phí cho kỳ trước tháng hiện tại, nên tháng hiện tại và các tháng sau luôn chưa bị tính.
- **Nhóm hai người, đồ án.** Mô hình phải đơn giản để build và kiểm, nhưng vẫn phản ánh hóa đơn điện nước thật (bậc lũy tiến) vì đó là phần người dùng nhìn thấy.

Phạm vi đã chốt: bảy khoản cố định, một giá chung cả khu, giá đã gồm thuế và phí, ngưỡng bậc theo căn, không báo cư dân khi đổi giá.

## Options considered

### Option 1: Giữ một dòng mỗi khoản, sửa tại chỗ

Mỗi khoản có đúng một dòng; ban hành giá mới là cập nhật dòng đó (giá, ngày hiệu lực), lịch sử nằm ở nhật ký kiểm toán.

**Pros**:
- Ít bảng, ít truy vấn nhất; "đang hiệu lực" là chính dòng đó.

**Cons**:
- Không lưu được giá sắp áp dụng song song với giá hiện tại.
- Giá cũ chỉ còn trong JSON nhật ký; tính năng 27 không tái lập được giá của kỳ cũ, và `chi_tiet_khoan_phi.ma_bieu_phi` trỏ tới một dòng đã bị đổi nghĩa.

### Option 2: Dòng thời gian phiên bản theo khoản, ngày hiệu lực đầu tháng, bậc ở bảng con (chọn)

Mỗi lần ban hành chèn một phiên bản bất biến cho một khoản; phiên bản áp dụng cho tháng `T` là bản mới nhất có ngày hiệu lực không muộn hơn ngày 1 của `T`. Bậc điện nước ở bảng `bac_gia_bieu_phi`. Trạng thái lưu chỉ còn "đã ban hành" hay "đã hủy"; nhãn hiển thị tính lúc đọc.

**Pros**:
- Mỗi kỳ có đúng một giá mỗi khoản; giá kỳ cũ không đổi; `ma_bieu_phi` trong thông báo phí luôn trỏ đúng bản đã dùng.
- Không chồng lấn theo cấu trúc (không có ngày kết thúc để lệch), chỉ cần một unique index.
- Bảng con có kiểu, có CHECK, đọc theo lô dễ.

**Cons**:
- Hai bảng và một truy vấn "bản mới nhất không muộn hơn ngày X" thay vì đọc thẳng.
- Kiểm tính liên tục của bậc nằm ở ứng dụng.

### Option 3: Đợt ban hành gồm cả bộ biểu phí

Thêm bảng đợt ban hành; mỗi đợt có một ngày hiệu lực và chứa đủ (hoặc một phần) các khoản.

**Pros**:
- Xem lịch sử theo đợt tự nhiên; một lần ban hành đổi nhiều khoản.

**Cons**:
- Thêm một bảng và một tầng quan hệ; luật "đợt thiếu khoản thì lấy giá ở đâu" phức tạp.
- Form dài, hủy một khoản trong đợt khó định nghĩa.

### Option 4: Phiên bản với khoảng hiệu lực (từ ngày, đến ngày) và bậc dạng JSONB

Mỗi phiên bản lưu cả ngày bắt đầu và ngày kết thúc, chặn chồng lấn bằng `EXCLUDE USING gist`; bậc lưu một cột JSONB.

**Pros**:
- Khoảng hiệu lực tường minh; ràng buộc loại trừ đã có tiền lệ ở spec 0014.

**Cons**:
- Ban hành bản mới phải sửa ngày kết thúc của bản trước, tức là sửa dòng đã có, trái với bất biến.
- JSONB không có CHECK theo phần tử, khó kiểm và khó đọc bằng SQL thường.

## Rationale

Lực quyết định là tiền: giá của kỳ đã tính phí phải cố định, nên phiên bản phải bất biến (loại Option 1 và Option 4, vì cả hai đều sửa dòng đã có khi ban hành). Ngày hiệu lực luôn là ngày 1 vì chỉ số chỉ biết theo tháng; cho phép ngày bất kỳ sẽ đẩy sang tính năng 27 một bài toán chia tỷ lệ không có dữ liệu để làm đúng. Ranh giới khóa (ban hành và hủy chỉ từ tháng hiện tại trở đi) được chọn trùng với ranh giới tính phí của spec 0020, nên luật kiểm được ngay hôm nay mà không cần tính năng 27 tồn tại, và không có đường nào làm đổi giá của một kỳ có thể đã tính.

Ban hành từng khoản (thay vì đợt như Option 3) vì giá thực tế đổi lẻ (giá điện theo quyết định nhà nước, phí quản lý theo nghị quyết hội nghị nhà chung cư) và giữ được bảng sẵn có. Bậc nằm ở bảng con thay vì JSONB để DB kiểm được miền giá trị và tính năng 27 đọc bằng SQL thường. Trạng thái hiển thị tính lúc đọc vì giá trị lưu sẽ cũ theo thời gian.

Các quyết định nhỏ tự chốt: phân hệ mới `bieuphi` (giống `phuongtien`, giữ UC04 chia theo tính năng, tiền tố lỗi `BIEUPHI_`; phương án dự phòng là một package `taichinh` chung cho cả UC04, bị loại vì sẽ vượt nhanh giới hạn kích thước). Input `thangHieuLuc` dạng `YYYY-MM` thay vì một ngày (không có lỗi "ngày phải là ngày 1"). Hủy dùng `POST .../cancel` như `phuongtien`. Trần 10.000.000 đồng và ngưỡng 100.000 để bắt gõ thừa số 0. Lịch sử là endpoint riêng có phân trang để không làm nặng danh mục mà mọi cư dân đều gọi. Không dùng trigger chặn `UPDATE` vì chỉ có một đường ghi và ứng dụng là nơi duy nhất ghi.
