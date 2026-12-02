# Giao diện đối soát (`doi-soat`)

Trang thu tiền mặt, danh sách và đối soát giao dịch, xác nhận gạch nợ, hủy giao dịch và xem phiếu thu. Hợp đồng ở [spec 0027](../../../../../docs/specs/0027-thu-tien-doi-soat-gach-no/index.md).

## Quy ước

- Gọi API chỉ qua hàm `api` trong `src/lib/doi-soat.ts` và xử lý lỗi theo `ApiError.errorCode`.
- Bộ lọc danh sách đồng bộ trên URL; ô tổng và vùng trạng thái phải phản ánh bộ lọc hiện tại.
- Biểu mẫu có nhãn, lỗi gắn với ô nhập qua `aria-describedby`, và thao tác cần dùng được bằng bàn phím.
- Phiếu thu dùng trang in riêng, ẩn khung ứng dụng qua CSS khi in.
- Test component bằng Vitest và Testing Library, đặt test kế bên source với tên `*.test.tsx`.

_Drafted by /sync from the introducing change, worth a quick human pass._
