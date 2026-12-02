# Verify backend: tính thông báo phí kỳ (spec 0024)

Chạy sau `docker compose up -d` và `cd backend && mvnw.cmd spring-boot:run` với profile `seed`. Đăng nhập kế toán rồi gọi bằng Swagger (`/swagger-ui.html`) hoặc Postman.

1. **AC-1, AC-15**: `POST /api/v1/billing-notices/calculate` với `{"kyTinhPhi":"2026-06","hanThanhToan":"<ngày trong 90 ngày>"}` bằng tài khoản kế toán, nhận 200 và số `soTao`. Gọi bằng vai trò khác, nhận 403. Kỳ chưa kết thúc, nhận 422 `THONGBAOPHI_KY_CHUA_KET_THUC`. Thiếu hoặc sai ngày, nhận 400.
2. **AC-5, AC-8, AC-9, AC-12**: `GET /api/v1/billing-notices?kyTinhPhi=2026-06` thấy thông báo ở trạng thái `Bản nháp`. Mở một căn bằng `GET /billing-notices/{id}`: các dòng phí quản lý, xe, điện, nước đúng số lượng, đơn giá, thành tiền, tổng khớp.
3. **AC-2, AC-3, AC-7**: căn có chỉ số chờ xác minh nằm trong `canBoQua` với lý do `CHO_XAC_MINH` và không có thông báo. Căn thiếu số đọc vẫn có bản nháp kèm ghi chú.
4. **AC-10**: chạy lại cùng kỳ, mã thông báo giữ nguyên, không trùng. Đổi một thông báo sang `Đã phát hành` bằng SQL rồi chạy lại, thông báo đó không đổi.
5. **AC-14**: `GET /billing-notices/calculate/check?kyTinhPhi=2026-06` cho cùng số căn bỏ qua với lần chạy và không ghi gì.
6. **AC-4**: kỳ `2025-11` (trước ngày hiệu lực biểu phí) trả 422 `THONGBAOPHI_THIEU_BIEU_PHI`, không tạo bản nháp nào.
7. **AC-19**: sau khi kỳ đã tính phí, duyệt một ngoại lệ làm đổi lượng đã tính, nhận 409 `CHISO_DA_TINH_PHI`. Từ chối vẫn được.
8. **AC-20**: ngừng hoặc thay đồng hồ với ngày rơi vào kỳ đã có thông báo, nhận 422 `CHISO_KY_DA_TINH_PHI`. Ngày thuộc tháng hiện tại vẫn được.
9. **AC-17, AC-21**: đổi trạng thái một xe, xem thêm một dòng ở `lich_su_trang_thai_phuong_tien`. Seed tính được từ kỳ 2026-01.
10. **Nhật ký**: mỗi lần chạy có đúng một dòng `THONGBAOPHI_TINH` ở `/api/v1/system/audit-logs`.


# Verify frontend: tính thông báo phí kỳ · spec 0024 · updated 2026-12-02
_Các bước kiểm tra cho AC-22, AC-23, AC-24 và Value sourcing phía giao diện. `/check verify` chạy các bước này; `/test` khóa thành test bền vững._

## UI / manual
- [x] Đăng nhập kế toán → mở menu thấy mục "Thông báo phí" (`/thong-bao-phi`); đăng nhập BQT, BQL hoặc cư dân → không thấy mục này và truy cập `/thong-bao-phi` bị chặn (`KhongCoQuyen`). → AC-22
- [x] Truy cập `/thong-bao-phi` không có `?ky=` → ô "Kỳ tính phí" gợi ý tháng liền trước tháng hiện tại theo giờ trình duyệt, bảng tải danh sách kỳ đó. → AC-22 (Value sourcing: kỳ mặc định)
- [x] Nhập sai định dạng kỳ (ví dụ `2026-13`) → hiện lỗi `"Nhập kỳ dạng YYYY-MM, ví dụ 2026-11"` dưới ô, `aria-invalid="true"`, không đổi URL và không gọi API. → AC-22
- [x] Đổi kỳ hợp lệ (ví dụ `2025-11` thiếu giá) → URL cập nhật `?ky=2025-11`, khối "Kiểm tra dữ liệu" hiện cảnh báo `"Chưa có biểu phí cho: ..."` kèm link `/bieu-phi`, nút `"Tính phí kỳ 11/2025"` bị tắt. → AC-22
- [x] Chọn kỳ đã kết thúc có đủ giá (ví dụ `2026-06`) và có căn thiếu chỉ số / căn bị bỏ qua → khối "Kiểm tra dữ liệu" hiện đủ 5 chỉ số (`soCanCanLap`, `soCanDuocTinh`, `soBanNhap`, `soDaPhatHanh`, `soCoGhiChu`), câu nhắc chỉ số thiếu, và bảng `Căn hộ | Tòa | Lý do` với nhãn tiếng Việt đúng cho `DA_PHAT_HANH`, `CHO_XAC_MINH`, `CO_THE_TINH_LAI`. → AC-22
- [x] Bấm `"Tính phí kỳ MM/yyyy"` → hộp thoại mở, focus nằm trong hộp thoại, ô "Hạn thanh toán" điền sẵn hôm nay + 15 ngày; nhập ngày quá khứ hoặc quá 90 ngày → hiện lỗi dưới ô; nhập ngày hợp lệ và xác nhận → hộp thoại đóng, focus trả về nút mở, vùng `aria-live` báo `"Đã tạo ..., cập nhật ..., xóa ... thông báo; bỏ qua ... căn"`, khối kiểm tra và bảng danh sách tự làm mới; cột Ghi chú hiện chữ `"Có ghi chú"` khi `coGhiChu = true`. → AC-22, AC-24 (Value sourcing: hạn mặc định)
- [x] Bấm vào mã `TBP...` trong bảng → mở `/thong-bao-phi/[maThongBaoPhi]`, thấy đủ thông tin chung (căn, tòa, kỳ `MM/yyyy`, hạn `dd/MM/yyyy`, trạng thái, người tính, lúc tính), bảng dòng `Khoản | Số lượng | Đơn giá | Thành tiền` (số/tiền căn phải), `ghiChu` hiện ngay dưới dòng tương ứng, dòng tổng khớp `tongTienPhaiThu`, và mục "Đoạn tiêu thụ đã tính" liệt kê `doan`. → AC-23
- [x] Mở `/thong-bao-phi/TBP99999999` không tồn tại → hiện `"Không tìm thấy thông báo phí"` cùng nút quay lại danh sách. → AC-23
- [x] Trên `/chi-so/xac-minh` (duyệt bản ghi đã tính phí nhận 409 `CHISO_DA_TINH_PHI`) và trên form ngừng/thay đồng hồ (nhận 422 `CHISO_KY_DA_TINH_PHI`) → thông báo từ server hiển thị đúng chỗ (đầu hộp thoại hoặc gắn với ô ngày qua `aria-describedby`). → AC-24

## Commands
- [x] `cd frontend && pnpm typecheck && pnpm lint && pnpm format:check && pnpm test && pnpm build` → exit 0 trên mọi lệnh, 88 file test / 722 test xanh. → AC-22, AC-23, AC-24

## Acceptance-criteria coverage
- AC-22: phân quyền menu, chọn kỳ trên URL, khối kiểm tra dữ liệu, hộp thoại tính phí, `aria-live`, bảng thông báo của kỳ.
- AC-23: trang chi tiết `/thong-bao-phi/[maThongBaoPhi]`, dòng phí, ghi chú, tổng cộng, đoạn tiêu thụ, trạng thái 404.
- AC-24: `error-messages.ts` cho 4 mã mới, hiển thị lỗi ở xác minh/ngừng/thay đồng hồ, WCAG AA.
