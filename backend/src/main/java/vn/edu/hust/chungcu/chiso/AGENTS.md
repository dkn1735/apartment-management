# Phân hệ chỉ số (`chiso`)

Đồng hồ tiêu thụ, ghi và sửa chỉ số hằng tháng, báo sự cố, xác minh ngoại lệ và tổng hợp lượng cho kế toán. Quyết định chi tiết ở [spec 0017](../../../../../../../../../docs/specs/0017-quan-ly-dong-ho/index.md), [spec 0018](../../../../../../../../../docs/specs/0018-ghi-sua-chi-so/index.md), [spec 0019](../../../../../../../../../docs/specs/0019-dong-ho-loi-xac-minh/index.md) và [spec 0020](../../../../../../../../../docs/specs/0020-tong-hop-chi-so-ke-toan/index.md); spec 0019 đổi một số điểm của 0018.

## Quy ước

- Khóa: luồng sửa đồng hồ đã có hoặc ghi bản ghi chỉ số gọi `KhoaDongHo.khoa` trước (khóa dòng căn, rồi dòng đồng hồ), sau đó mới khóa bản ghi, theo kỳ tăng dần. Xác minh đọc các bản ghi kỳ cũ hơn mà không khóa, chỉ an toàn khi mọi luồng ghi giữ đúng thứ tự này.
- Body request được đọc thành `JsonNode` và kiểm ở service bằng `DocTruong` (mỗi trường một lỗi, theo thứ tự body). Record request trong `dto` dùng để sinh OpenAPI.
- Công thức lượng của ngoại lệ có ba bản: CHECK `chk_bgcs_da_ghi_nhan` (`V23`), `LuongNgoaiLe.java`, và `luongNgoaiLe` trong `frontend/src/lib/xac-minh-chi-so.ts`. Đổi thì đổi cả ba, kèm test ở cả hai phía.
- `chi_so_ky_truoc` của bản ghi đã có chỉ đổi qua `DayChuyenKyTruoc` khi duyệt kỳ cũ hơn; `PUT` sửa không đổi cột này.
- Mã lỗi ở `ChiSoErrorCodes`. Mã mới cần thêm câu trong `frontend/src/lib/api/error-messages.ts`.
- Số trong câu thông báo in kiểu Việt Nam qua `SoKieuViet`.
- Lượng tiêu thụ theo kỳ chỉ tính ở `TongHopKyService.theoKy`: API tổng hợp và UC04 (tính phí) đều gọi hàm này, không dựng đường tính thứ hai, không đọc thẳng `bang_ghi_chi_so`. Hàm không tự giới hạn phạm vi; người gọi truyền tập tòa đã được phép.
- `TongHopKyQuery` đọc đồng hồ, bản ghi kỳ và số tổng hợp bằng một câu SQL để có một ảnh chụp dữ liệu. Tập mã căn truyền vào `ANY(:maCanHo)` phải là `String[]`: `JdbcClient` bung `Collection` thành danh sách cách dấu phẩy và làm hỏng `ANY`.
- Mốc "bản ghi ghi nhận gần nhất" (`R`, `R(M)`, `chiSoGanNhat`) dùng chung mảnh `SqlBanGhi.ghiNhanGanNhat`; đổi điều kiện thì cả quản lý đồng hồ, ghi chỉ số và tổng hợp cùng đổi.

_Drafted by /sync from the introducing change, worth a quick human pass._
