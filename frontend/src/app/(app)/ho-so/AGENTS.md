# Trang hồ sơ (`/ho-so`)

Hiển thị thông tin tài khoản, đổi mật khẩu và khối tùy chọn nhận email cảnh báo IP dành riêng cho Quản trị viên.

## Key files

| File                         | Owns                                                  |
| ---------------------------- | ----------------------------------------------------- |
| `page.tsx`, `ho-so-view.tsx` | Khung trang hồ sơ và phần thông tin cá nhân           |
| `khoi-canh-bao-ip.tsx`       | Khối bật tắt 3 công tắc cảnh báo IP cho Quản trị viên |
| `cong-tac-canh-bao-ip.tsx`   | Component công tắc dùng chung trong khối cảnh báo IP  |

## Conventions

- `KhoiCanhBaoIp` chỉ hiển thị khi người dùng có quyền Quản trị viên, đọc và cập nhật qua các hook trong `frontend/src/lib/canh-bao-ip.ts`.
- Khi tắt công tắc cảnh báo cuối cùng, hiển thị hộp thoại xác nhận trước khi gửi yêu cầu cập nhật.

## Gotchas

- Tự giữ state `dangGui` thay vì dựa vào `isPending` của mutation, vì `isPending` bật trễ một nhịp và có thể làm trả focus sai lúc công tắc bị vô hiệu.
- Vì `KhoiCanhBaoIp` chỉ render sau khi tải xong dữ liệu, `useEffect` tự cuộn và đưa focus tới `#ho-so-canh-bao-ip` khi URL có hash tương ứng.

## Related specs

- [0004](../../../../../docs/specs/0004-dang-nhap-ho-so/index.md), [0036](../../../../../docs/specs/0036-tuy-chon-canh-bao-ip/index.md), [0040](../../../../../docs/specs/0040-cong-tac-tom-tat-canh-bao-ip/index.md)

_Drafted by /audit from the repo, worth a quick human pass. Edit freely: once a line stops matching this draft, later runs treat it as curated and will flag rather than overwrite it._
