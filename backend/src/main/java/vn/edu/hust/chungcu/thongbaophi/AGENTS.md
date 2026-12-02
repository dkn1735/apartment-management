# Phân hệ thông báo phí (`thongbaophi`)

Tính thông báo phí kỳ, tra cứu danh sách, số tổng, chi tiết và lịch sử nộp. Quyết định chi tiết ở [spec 0024](../../../../../../../../../docs/specs/0024-tinh-thong-bao-phi-ky/index.md) và [spec 0025](../../../../../../../../../docs/specs/0025-tra-cuu-thong-bao-phi/index.md).

## Quy ước

- Tính phí gọi `BieuPhiApDungService.choThang`, tổng hợp chỉ số qua service công khai của `chiso`, không đọc thẳng bảng biểu phí hay bảng ghi chỉ số.
- Luồng tính phí dùng advisory lock độc quyền, tính lại bản nháp theo cặp căn và kỳ, ghi đoạn tiêu thụ và khóa chỉ số đã dùng.
- `ThongBaoPhiQuery` là nơi duy nhất suy ra trạng thái hiển thị nợ đọng, số ngày quá hạn và điều kiện lọc dùng chung cho danh sách, số tổng và chi tiết.
- Mã tiền dùng `BigDecimal`, số ngày và số dòng dùng kiểu số nguyên, và `Clock` bean là nguồn ngày giờ.
- Phạm vi cư dân được gắn qua `GocNhinThongBaoPhi`; `cuaToi=true` chỉ đổi góc nhìn khi người gọi có vai trò cư dân.
- Phát hành dùng advisory lock chung với tính phí, ghi thư vào `thu_bao_phi` trong transaction rồi gửi sau commit qua `emailExecutor`; thư còn chờ được job gửi lại sau khởi động hoặc khi hàng đợi từ chối tác vụ.
- Gửi lại theo lô hoặc từng thông báo tạo lần gửi kế tiếp, không gửi lại thư đang chờ và không thay trạng thái Đã phát hành thành Thất bại.

_Drafted by /sync from the introducing change, worth a quick human pass._
