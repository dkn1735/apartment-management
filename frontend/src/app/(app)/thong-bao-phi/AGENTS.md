# Giao diện thông báo phí (`thong-bao-phi`)

Tra cứu và tính thông báo phí kỳ, xem chi tiết cho nhân viên, cùng trang phí của cư dân. Hợp đồng ở [spec 0024](../../../../../docs/specs/0024-tinh-thong-bao-phi-ky/index.md) và [spec 0025](../../../../../docs/specs/0025-tra-cuu-thong-bao-phi/index.md).

## Quy ước

- Lọc danh sách qua tham số URL, dùng API `billing-notices` và `billing-notices/summary`.
- Trang cư dân luôn gửi `cuaToi=true`; chi tiết cư dân ẩn dữ liệu nội bộ theo prop chế độ trang, không suy ra từ trường có giá trị null.
- Dùng Skeleton khi tải, QueryErrorState cho lỗi truy vấn và aria link lỗi vào ô lọc không hợp lệ.
- Luồng phát hành tách theo kỳ và tòa, khóa thao tác khi đang chạy, hiện tiến độ gửi và cho phép gửi lại theo lô hoặc từng thông báo.

_Drafted by /sync from the introducing change, worth a quick human pass._
