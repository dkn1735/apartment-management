# 0027. Lý do và các phương án: thu tiền mặt, đối soát & gạch nợ

Bản ghi quyết định đi kèm [index.md](index.md). `/develop` không cần đọc file này để xây.

## Context

UC04 đã có biểu phí (0023), tính bản nháp (0024), tra cứu với dư nợ và lịch sử nộp (0025) và phát hành (0026). Còn thiếu đường để tiền đi vào: cư dân nộp tiền mặt tại quầy, kế toán đối chiếu khoản nộp với thông báo, rồi ghi số đã thu để dư nợ giảm và thông báo chuyển sang đã thanh toán. Ba API gốc là UC04-07 (lập phiếu thu), UC04-08 (chạy đối soát) và UC04-09 (xác nhận và gạch nợ). Body mẫu trong file đặc tả chỉ là khung điền sẵn, nên phần nội dung của ba API phải định nghĩa lại.

Schema đã có sẵn từ `V5` và đặt ra vài ràng buộc cứng. Bảng `giao_dich_thanh_toan` có `ma_thong_bao_phi` (một giao dịch trỏ một thông báo), `so_tien_giao_dich > 0` (không ghi được dòng âm để đảo), hai trục trạng thái (`trang_thai_giao_dich` và `ket_qua_doi_soat`), và chỉ có cột người đối soát, không có cột người thu. Bảng `thong_bao_phi` có `du_no_con_lai >= 0`, nên tiền thừa không thể nằm trong dư nợ. Spec 0025 để lại ba nghĩa vụ: giữ `so_tien_da_thu` bằng tổng giao dịch thành công (test seed kiểm điều này), không bao giờ ghi `'Nợ đọng'` vào cột, và chuyển câu đọc lịch sử nộp sang phân hệ sở hữu bảng giao dịch.

Đây là thao tác tiền. Hai lỗi đắt nhất là gạch nợ hai lần (bấm lặp, hai kế toán xác nhận cùng lúc) và số đã thu lệch khỏi các giao dịch thật (cộng dồn sót một lần hủy). Cả hai phải được chặn ở tầng dữ liệu, không trông vào giao diện. Đồng thời, thanh toán trực tuyến (UC05) sẽ cắm vào cùng bảng sau này, nên luật đối soát không được gắn chặt với tiền mặt.

Quy mô nhỏ: một khu vài nghìn căn, mỗi tháng vài nghìn giao dịch, một hai kế toán. Nhóm hai người, đồ án có hạn, stack đã cố định (Spring Boot, JdbcClient, PostgreSQL), không có hàng đợi hay hạ tầng ngoài.

## Options considered

### Option 1: Làm dày `giao_dich_thanh_toan`, phiếu là nhóm giao dịch cùng số PT, khóa dòng thông báo, tính lại số đã thu

Phân hệ `thanhtoan` mới sở hữu bảng có sẵn. Một phiếu thu là nhiều giao dịch dùng chung `ma_tham_chieu_hoa_don` dạng `PT` + 8 số. Lập phiếu tạo giao dịch chờ; chạy đối soát chỉ ghi kết quả phân loại; xác nhận và hủy khóa dòng `thong_bao_phi` rồi ghi số đã thu bằng tổng giao dịch thành công qua service công khai của `thongbaophi`.

**Pros**:
- Không bảng mới; dùng đúng cột và CHECK mà spec 0002 đã đặt cho luồng này.
- Tính lại từ tổng làm bất biến tiền tự đúng, không phụ thuộc thứ tự thao tác.
- Đối soát không đổi tiền nên chạy lặp vô hại, và giao dịch cổng của UC05 đi qua đúng đường đó.

**Cons**:
- Thông tin đầu phiếu lặp trên mọi dòng.
- Hai gói phụ thuộc lẫn nhau ở mức service.
- Khóa dòng thông báo đụng với phát hành và gửi lại, nên hai luồng đó phải sửa để cập nhật theo cùng thứ tự mã tăng dần.

### Option 2: Thêm bảng `phieu_thu` làm đầu phiếu

Như Option 1 nhưng có bảng đầu phiếu (số phiếu, căn, người nộp, người thu, lúc thu, tổng) và giao dịch trỏ về nó.

**Pros**:
- Đúng hình sổ sách nhất; đầu phiếu không lặp.
- Tổng phiếu và trạng thái phiếu có chỗ lưu riêng.

**Cons**:
- Thêm bảng, khóa ngoại, sequence, entity và code ghi; UC05 không có "phiếu" nên cột trỏ phiếu sẽ null cho mọi giao dịch cổng.
- Tổng phiếu lưu sẵn sẽ lệch khi hủy một dòng, hoặc phải tính lại ở hai nơi.

### Option 3: Gạch nợ ngay khi lập phiếu, đối soát chỉ để kiểm sau

Lập phiếu ghi giao dịch `'Thành công'` và trừ dư nợ ngay; đối soát chỉ đánh dấu kết quả để rà về sau.

**Pros**:
- Ít bước nhất tại quầy; dư nợ cập nhật tức thì.
- Không có hàng chờ giao dịch.

**Cons**:
- UC04-09 gần như vô nghĩa; mất bước duyệt mà đặc tả yêu cầu.
- Sai sót tại quầy đi thẳng vào sổ, sửa phải đảo, nhiều đảo hơn.

### Option 4: Cộng dồn số đã thu thay vì tính lại

Như Option 1 nhưng xác nhận làm `so_tien_da_thu += so_tien`, hủy làm `-=`.

**Pros**:
- Một UPDATE, không cần đọc tổng.
- Dễ hiểu khi đọc code.

**Cons**:
- Một lần sót (lỗi giữa chừng, code mới quên trừ) là lệch vĩnh viễn, không tự sửa.
- Bất biến của 0025 chỉ còn đúng nhờ mọi đường code đều đúng.

## Rationale

Option 1 thắng vì nó giải hai rủi ro đắt nhất bằng cơ chế sẵn có của PostgreSQL thay vì bằng kỷ luật code. Khóa dòng thông báo theo một thứ tự duy nhất làm xác nhận đồng thời thành tuần tự; UPDATE có điều kiện trạng thái làm xác nhận lặp thành 409; tính lại số đã thu từ tổng làm bất biến của 0025 đúng dù có hủy hay lặp. Option 4 rẻ hơn một chút nhưng đổi lấy một lớp lỗi khó thấy, không đáng với dữ liệu tiền.

Phiếu là nhóm giao dịch chứ không phải bảng riêng (Option 2) vì phiếu chỉ là cách tiền mặt gom chứng từ, không phải khái niệm UC05 có. Gom bằng cột tham chiếu có sẵn cho được số phiếu in ra và tra cứu theo phiếu, đổi lại đầu phiếu lặp ở vài dòng. Khi có thao tác sửa đầu phiếu thì nâng lên bảng riêng vẫn dễ, vì dữ liệu đã gom sẵn theo số phiếu.

Tách đối soát (chỉ phân loại) khỏi xác nhận (đổi tiền) như Option 1, thay vì gạch ngay như Option 3, giữ đúng ba bước của đặc tả và cho cùng một luật phân loại dùng cho mọi nguồn giao dịch. Kế toán duyệt bằng `ketQuaDaXem` nên không bao giờ gạch theo một kết quả mình chưa thấy; giá phải trả là thêm một lần chạy lại khi dư nợ đổi giữa chừng, việc này hiếm và rẻ.

Các quyết định nhỏ còn lại (chặn nộp thừa tại quầy, cho nộp một phần với ghi chú bắt buộc khi xác nhận lệch, cho cùng kế toán thu và xác nhận nhưng ghi vết cả hai, hủy được cả sau gạch nợ) đều do bạn chọn trong buổi thiết kế, theo hướng giữ dữ liệu khớp schema hiện có và phù hợp ban quản lý chỉ có một hai kế toán.
