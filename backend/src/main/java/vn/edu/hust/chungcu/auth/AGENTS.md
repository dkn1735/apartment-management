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

## Conventions

- Mọi handler controller mang đúng một annotation ở mức method (`@ChoPhep`, `@DaDangNhap` hoặc `@CongKhai`), kèm `@ChoPhepKhiPhaiDoiMatKhau` nếu cho phép gọi trước khi đổi mật khẩu lần đầu; `PhanQuyenCoverageTest` báo lỗi khi thiếu.
- Mã lỗi đặt trong `AuthErrorCodes`; khi thêm mã mới, cập nhật thông báo tương ứng ở `frontend/src/lib/api/error-messages.ts`.
- Mọi thao tác đếm trần, mở đợt gộp, vào đợt, đóng đợt và gom hàng chờ tóm tắt cảnh báo IP đều lấy khóa advisory `KHOA_CANH_BAO_IP` qua `CanhBaoIpRepository.khoaTran()`.

## Gotchas

- `CanhBaoIpGhi.xepGui` và `xepGuiDaChan` chạy trong transaction `REQUIRES_NEW` và được `CanhBaoIpService.xet` bắt lỗi để sự cố ghi cảnh báo không làm hỏng luồng đăng nhập hoặc quên mật khẩu.
- Công tắc gộp thư `app.security.ip-alert-batch-enabled` mặc định `false` trong code (`@Value`) và `application-test.yml`, bật `true` trong `application.yml`.
- Không log danh sách email người nhận trong các sự kiện (`DotGopCanhBaoIpDaXep` ghi đè `toString()`).

## Related specs

- [0004](../../../../../../../docs/specs/0004-dang-nhap-ho-so/index.md), [0005](../../../../../../../docs/specs/0005-lam-moi-phien-dang-xuat/index.md), [0006](../../../../../../../docs/specs/0006-phan-quyen-bo-cuc-app/index.md), [0009](../../../../../../../docs/specs/0009-khoa-tam-dang-nhap-sai/index.md), [0010](../../../../../../../docs/specs/0010-quen-mat-khau-email/index.md)
- [0030](../../../../../../../docs/specs/0030-gioi-han-dang-nhap-ip/index.md) đến [0037](../../../../../../../docs/specs/0037-tom-tat-canh-bao-ip/index.md), [0040](../../../../../../../docs/specs/0040-cong-tac-tom-tat-canh-bao-ip/index.md), [0041](../../../../../../../docs/specs/0041-gop-thu-canh-bao-ip/index.md)

_Drafted by /audit from the repo, worth a quick human pass. Edit freely: once a line stops matching this draft, later runs treat it as curated and will flag rather than overwrite it._
