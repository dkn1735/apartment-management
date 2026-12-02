# Phân hệ thanh toán (`thanhtoan`)

Thu tiền mặt, đối soát, xác nhận gạch nợ, hủy giao dịch và tra cứu phiếu. Hợp đồng ở [spec 0027](../../../../../../../../../docs/specs/0027-thu-tien-doi-soat-gach-no/index.md).

## Quy ước

- Lập phiếu lấy advisory lock theo `khoaYeuCau`, kiểm lại dữ liệu dưới transaction và trả phiếu cũ khi gửi lại cùng nội dung.
- Xác nhận và hủy giữ khóa thông báo trong transaction, dùng điều kiện trạng thái để tránh gạch nợ hoặc hủy hai lần.
- Số đã thu là tổng các giao dịch thành công, không cộng dồn trong nghiệp vụ.
- Phân loại giao dịch dùng chung `PhanLoaiGiaoDich` cho chạy đối soát và xác nhận.
- Mã lỗi nghiệp vụ thuộc `ThanhToanLoi` và tiền dùng `BigDecimal`; giờ lấy từ `Clock`.
- Test integration dùng PostgreSQL thật qua Testcontainers và test đồng thời dùng hai request MockMvc thật.

_Drafted by /sync from the introducing change, worth a quick human pass._
