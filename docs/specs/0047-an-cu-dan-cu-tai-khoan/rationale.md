# 0047. Lý do quyết định

## Context

Spec 0042 (AC-3) tính cả hồ sơ `Hết hiệu lực` vào tòa của cư dân, để BQL tòa cũ còn xử lý được việc dở. Cái giá đã ghi ở phần Consequences của spec đó: danh sách mỗi tòa dài dần theo thời gian. Ô lọc trạng thái tài khoản không giúp nhiều, vì người chuyển đi thường vẫn có tài khoản `Hoạt động`.

Các ràng buộc:
- Phạm vi truy cập (ai được xem và sửa tài khoản nào) là luật bảo mật của spec 0042 và phải giữ nguyên.
- `ToaCuDanQuery` là nơi duy nhất được viết luật trạng thái hồ sơ và đường nối từ cư dân tới tòa.
- Database đã ép hồ sơ `Hết hiệu lực` phải có `ngay_ket_thuc` (`chk_hsct_ngay_ket_thuc_bat_buoc`, V18), nên luôn tính được một người đã rời đi bao lâu.
- Một cư dân có thể có hồ sơ ở nhiều tòa, và một BQL có thể phụ trách nhiều tòa.

Nếu không quyết, BQL phải lướt qua ngày càng nhiều người không còn ở tòa mỗi lần tra cứu.

## Options considered

### Option 1: Lọc lúc đọc, tính từ `ngay_ket_thuc`

Thêm một điều kiện SQL vào câu đếm và câu lấy trang, tắt được bằng một tham số.

**Pros**:
- Không cần migration hay job; gia hạn hồ sơ là người đó hiện lại ngay.
- Tổng số và phân trang luôn khớp danh sách.

**Cons**:
- Mỗi lần mở danh sách tốn thêm một điều kiện con trên hồ sơ cư trú.

### Option 2: Thu hẹp phạm vi của spec 0042

Hồ sơ `Hết hiệu lực` quá mốc không còn tính vào tòa của cư dân.

**Pros**:
- Chỉ sửa một luật có sẵn, không cần tham số mới.

**Cons**:
- BQL tòa cũ mất quyền mở chi tiết và xử lý việc còn dở.
- Người đó không còn tòa nào nên thành "chưa có hồ sơ", và hiện với mọi BQL.

### Option 3: Đánh dấu cư dân cũ bằng cột và job hằng ngày

Lưu cờ "cư dân cũ" trong database, job cập nhật mỗi đêm.

**Pros**:
- Câu đọc danh sách đơn giản.

**Cons**:
- Cờ phải lưu theo từng cặp cư dân và tòa, cần migration, và có thể lệch khi hồ sơ đổi trong ngày.

## Rationale

Vấn đề là danh sách dài, không phải quyền quá rộng, nên chỉ danh sách cần đổi. Option 2 sửa nhầm chỗ: nó lấy mất quyền xử lý việc dở, và còn làm lộ người đã rời đi cho mọi BQL.

Ngày kết thúc luôn có sẵn, nên không có lý do lưu thêm một cờ rồi phải giữ nó khớp như Option 3. Chi phí đọc thêm nằm trên đường nối bảng mà danh sách đang dùng, và đã có sẵn test hiệu năng với 5000 cư dân để kiểm lại.

Mốc 90 ngày để đủ thời gian cho kỳ phí cuối và cho hồ sơ tạm trú gia hạn trễ. Xét theo từng tòa vì với BQL tòa A, người đang ở tòa B cũng là người đã rời đi.
