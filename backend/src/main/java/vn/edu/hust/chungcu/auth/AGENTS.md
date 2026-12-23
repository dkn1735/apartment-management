# Phân hệ xác thực và bảo mật (`auth`)

Quản lý đăng nhập, làm mới phiên, đổi và quên mật khẩu, tài khoản, phân công tòa nhà, phân quyền method level, khóa tạm, giới hạn IP và cảnh báo IP cho Quản trị viên.

## Key files

| File | Owns |
|---|---|
| `controller/AuthController.java` | Đăng nhập, làm mới phiên, đăng xuất, hồ sơ, đổi mật khẩu |
| `controller/ChanIpController.java`, `DemIpController.java` | Quản trị viên xem, gỡ chặn IP và xóa bộ đếm IP đang đếm |
| `controller/TuyChonCanhBaoIpController.java` | Bật tắt ba công tắc nhận cảnh báo IP của Quản trị viên |
| `service/AuthErrorCodes.java` | Mã lỗi `AUTH_*` và thông báo dùng chung |
| `service/PhamViTruyCapService.java` | Giới hạn phạm vi dữ liệu theo tòa nhà và căn hộ |
| `service/CanhBaoIpGhi.java`, `GopCanhBaoIpGhi.java`, `TomTatCanhBaoIpGhi.java` | Xếp thư riêng, gộp đợt 5 phút và gom thư tóm tắt vượt trần |
| `service/EmailCanhBaoIpListener.java` | Gửi email cảnh báo IP sau commit trên `emailExecutor` |
| `phanquyen/PhanQuyenConfig.java` | Interceptor kiểm tra `@ChoPhep`, `@DaDangNhap`, `@CongKhai` |
| `service/TaiKhoanPhamViService.java` | Phạm vi tài khoản của người gọi: BQL chỉ thấy cư dân thuần ở tòa được gán, Admin thấy toàn bộ (`PhamViToaTaiKhoan`) |
| `repository/ToaCuDanQuery.java`, `ToaPhuTrachQuery.java` | Nơi duy nhất viết luật "tòa cư trú" (hồ sơ cư trú) và "tòa phụ trách" (`phan_cong_toa_nha`), dùng trong bộ lọc và đọc theo lô của `GET /accounts` |

## Conventions

- Mọi handler controller mang đúng một annotation ở mức method (`@ChoPhep`, `@DaDangNhap` hoặc `@CongKhai`), kèm `@ChoPhepKhiPhaiDoiMatKhau` nếu cho phép gọi trước khi đổi mật khẩu lần đầu; `PhanQuyenCoverageTest` báo lỗi khi thiếu.
- Mã lỗi đặt trong `AuthErrorCodes`; khi thêm mã mới, cập nhật thông báo tương ứng ở `frontend/src/lib/api/error-messages.ts`.
- Mọi thao tác đếm trần, mở đợt gộp, vào đợt, đóng đợt và gom hàng chờ tóm tắt cảnh báo IP đều lấy khóa advisory `KHOA_CANH_BAO_IP` qua `CanhBaoIpRepository.khoaTran()`.

## Gotchas

- `CanhBaoIpGhi.xepGui` và `xepGuiDaChan` chạy trong transaction `REQUIRES_NEW` và được `CanhBaoIpService.xet` bắt lỗi để sự cố ghi cảnh báo không làm hỏng luồng đăng nhập hoặc quên mật khẩu.
- Công tắc gộp thư `app.security.ip-alert-batch-enabled` mặc định `false` trong code (`@Value`) và `application-test.yml`, bật `true` trong `application.yml`.
- Không log danh sách email người nhận trong các sự kiện (`DotGopCanhBaoIpDaXep` ghi đè `toString()`).
- Lọc theo tòa phụ trách không kiểm vai trò, nó dựa vào việc gỡ vai trò theo tòa cuối cùng thì xóa hết phân công. Đường gỡ vai trò mới nào cũng phải gọi `PhanCongToaNhaService.goHetKhiMatVaiTro` trong cùng transaction (spec 0044).
- Không trộn hai nghĩa "tòa": `maToaNha`, `chuaCoHoSo` theo hồ sơ cư trú; `maToaNhaPhuTrach`, `chuaPhanCongToa` theo phân công. Luật "chưa được gán tòa" chỉ ở backend (`PhamViTinhToan.THEO_TOA`), frontend đọc cờ `chuaGanToa`.

## Related specs

- [0004](../../../../../../../docs/specs/0004-dang-nhap-ho-so/index.md), [0005](../../../../../../../docs/specs/0005-lam-moi-phien-dang-xuat/index.md), [0006](../../../../../../../docs/specs/0006-phan-quyen-bo-cuc-app/index.md), [0009](../../../../../../../docs/specs/0009-khoa-tam-dang-nhap-sai/index.md), [0010](../../../../../../../docs/specs/0010-quen-mat-khau-email/index.md)
- [0042](../../../../../../../docs/specs/0042-pham-vi-tai-khoan-bql-toa/index.md), [0043](../../../../../../../docs/specs/0043-o-loc-toa-admin-tai-khoan/index.md), [0044](../../../../../../../docs/specs/0044-loc-nhan-vien-toa-phu-trach/index.md): phạm vi và bộ lọc tòa của danh sách tài khoản
- [0030](../../../../../../../docs/specs/0030-gioi-han-dang-nhap-ip/index.md) đến [0037](../../../../../../../docs/specs/0037-tom-tat-canh-bao-ip/index.md), [0040](../../../../../../../docs/specs/0040-cong-tac-tom-tat-canh-bao-ip/index.md), [0041](../../../../../../../docs/specs/0041-gop-thu-canh-bao-ip/index.md)

_Drafted by /audit from the repo, worth a quick human pass. Edit freely: once a line stops matching this draft, later runs treat it as curated and will flag rather than overwrite it._
