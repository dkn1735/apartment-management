# Verify: đồng hồ lỗi & xác minh ngoại lệ · spec 0019 · updated 2026-11-28
_Steps derived from spec 0019 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

Phạm vi file này: backend (AC-1 đến AC-13, AC-19). Bước giao diện (AC-14 đến AC-18) thêm khi build frontend.

Tài khoản seed: BQL `0900000002`, kỹ thuật viên `0900000003`, kế toán `0900000004`. Gọi API qua Swagger ở `/swagger-ui.html`.

## Commands
- [x] `cd backend && mvnw.cmd verify` → mọi test xanh, `git diff docs/api/openapi.json` không đổi thêm → AC-13
- [x] `mvnw.cmd spring-boot:run` trên database dev đang ở `V22` (không tạo lại) → khởi động được, `flyway_schema_history` có `V23` → AC-1
- [x] `SELECT loai_su_co, count(*) FROM bang_ghi_chi_so WHERE trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi' GROUP BY 1` → không dòng nào `NULL` mà chưa bị từ chối → AC-1

## API
- [x] Kỹ thuật viên `POST /api/v1/meter-readings/exception-report` `Không tiếp cận được` cho `SEED-DH-004` → 201, bản ghi lỗi, `GET /meters` hiện `Không ghi được` → AC-2
- [x] Báo `Đứt niêm phong` thiếu `chiSoHienTai` → 400; báo `Đồng hồ hỏng` kèm số → 400 → AC-3
- [x] Báo lần hai cùng kỳ → 409 `CHISO_DA_GHI_KY_NAY`; sai kỳ → 422; đồng hồ ngừng → 409 → AC-4
- [x] BQL `GET /api/v1/meter-readings` → chỉ bản ghi chờ, kỳ cũ trước (có `SEED-DH-007`, `SEED-DH-008`, `SEED-DH-002`) → AC-5
- [x] Hàng đợi `conLoi=true` → bỏ đồng hồ đã ngừng và đồng hồ có bản ghi kỳ sau; `maToaNha=KHONGCO` → 404 → AC-5
- [x] Xác minh body rỗng → 400 đúng thứ tự trường; gửi trường số không dùng → 400 → AC-6
- [x] Duyệt `SEED-DH-007` loại `Quay vòng số` với `10000` → lượng `5040` → AC-7, AC-8
- [x] Duyệt sai điều kiện từng loại → 422 `CHISO_DAU_VAO_XAC_MINH` đúng ô; còn bản ghi chờ cũ hơn → 422; đồng hồ ngừng có `chi_so_cuoi` nhỏ hơn số → 422 `CHISO_VUOT_CHI_SO_CUOI` → AC-7
- [x] Từ chối một bản ghi chờ → thành đồng hồ lỗi, giữ số; xác minh lần hai → 409 → AC-8
- [x] Chờ kỳ 9 (mốc 100, số 95), ghi nhận kỳ 10 (số 110); duyệt kỳ 9 → kỳ 10 mốc 95, lượng 15 → AC-9
- [x] `PUT` ghi lại bản ghi lỗi → `loaiSuCo` và bốn trường xác minh về `null`; bản ghi đứt niêm phong vẫn chờ; bản ghi đã duyệt → 409 `CHISO_DA_XAC_MINH` → AC-10
- [x] Đọc bản ghi đã duyệt → có `loaiNgoaiLe`, đầu vào, `hoTenNguoiXacMinh`, `xacMinhLuc` → AC-11
- [x] Mỗi thao tác thành công có đúng một dòng nhật ký, thao tác thất bại không có; nhật ký xác minh có `banGhiTinhLai` → AC-12
- [x] BQL báo sự cố → 403; kỹ thuật viên gọi xác minh, hàng đợi → 403; kế toán gọi cả ba → 403; BQL mất dòng `nhan_vien_bql` → 403 → AC-19

## Nguồn giá trị (một bước cho mỗi dòng Value sourcing)
- [x] `homNay`, `bayGio`, `kyHienTai`: đặt `Clock` ở `2026-11-30T17:30Z` → kỳ là `2026-12` theo giờ Việt Nam (không chạy được trên app vì `Clock` là đồng hồ hệ thống, chưa có cấu hình đặt giờ; chấp nhận bằng `GhiChiSoIntegrationTest.kiemDuLieuQuyenVaKy`, cùng hàm `NguoiGhiChiSo.kyHienTai()` với báo sự cố)
- [x] `maBanGhi`: hai lần báo liên tiếp → mã `BG` tăng dần
- [x] `ma_nv_ky_thuat`: đúng nhân viên của người gọi; mất dòng `nhan_vien_ky_thuat` → 403
- [x] `chi_so_ky_truoc` khi báo: đồng hồ có bản ghi chờ gần nhất và bản ghi ghi nhận cũ hơn → lấy số của bản ghi ghi nhận
- [x] `trang_thai_ghi`, `chi_so_hien_tai` khi báo: đổi `loaiSuCo` qua cả ba giá trị
- [x] `ma_nvbql_xac_minh`: đúng nhân viên BQL gọi
- [x] `t`, `v`: duyệt sau khi dây chuyền đã đổi mốc → lượng tính theo mốc mới
- [x] `luong_tieu_thu` của K: đổi đầu vào từng loại → lượng đổi đúng công thức
- [x] Bản ghi chờ cũ nhất: hai bản ghi chờ cũ hơn → câu lỗi nêu kỳ nhỏ nhất
- [x] `chi_so_cuoi`, trạng thái đồng hồ: ngừng đồng hồ rồi duyệt
- [x] Dây chuyền, `vN`: bản ghi chờ, lỗi, rồi ghi nhận → dừng ở bản ghi ghi nhận đầu tiên; `vN` nhỏ hơn số duyệt → 422 `CHISO_TINH_LAI_AM`, không đổi gì
- [x] `chi_so_ky_truoc`, `luong_tieu_thu` mới của N: bằng `v` và `vN - v`
- [x] Phân loại khi ghi lại: so với `chi_so_ky_truoc` đang lưu và mức trung bình lúc sửa
- [x] `hoTenNguoiXacMinh`: đổi họ tên BQL → response hiện tên mới
- [x] `dongHo` ở danh sách: khớp `GET /meters` của cùng đồng hồ; số câu truy vấn không tăng theo số dòng
- [x] `conLoi`: thêm bản ghi kỳ sau → bản ghi lỗi rời khỏi kết quả
- [x] Phạm vi tòa: bản ghi ngoài phạm vi không có trong danh sách, xác minh trả 404 (không dựng được bản ghi có thật ngoài phạm vi vì mọi vai nhân viên xem mọi tòa, `PhamViTinhToan`; chỉ kiểm mã không tồn tại hoặc sai định dạng trả 404)
- [x] Câu 422: kỳ in `MM/yyyy`, số in kiểu Việt Nam (`1.234,5`)

## Acceptance criteria coverage
- AC-1: Commands bước 2, 3 · AC-2 đến AC-12: mục API · AC-13: Commands bước 1 và bước hàng đợi seed · AC-19: bước quyền
- AC-14 đến AC-18: chờ build frontend

## Chưa có test tự động
- Số câu truy vấn của hàng đợi không tăng theo số dòng (AC-5).
- Xác minh chạy song song với sửa cùng đồng hồ (AC-7).
- Ca hai BQL cùng duyệt chưa có chốt xuất phát, nên có thể chạy lần lượt (AC-8).
