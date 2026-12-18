# Phân hệ hỗ trợ cư dân (`hotro`)

Tiếp nhận và theo dõi phiếu yêu cầu hỗ trợ (UC06 Service Desk), lưu dòng thời gian xử lý và gắn tệp ảnh, video minh chứng qua kho tệp dùng chung `common.tep`.

## Key files

| File | Owns |
|---|---|
| `controller/PhieuHoTroController.java`, `PhieuHoTroCuDanController.java` | API gửi phiếu, xem danh sách và chi tiết phiếu |
| `controller/TepPhieuHoTroController.java` | API tải lên, xóa tệp chưa gắn và xem tệp đính kèm của phiếu |
| `service/GuiPhieuHoTroService.java` | Kiểm đầu vào, phạm vi căn hộ, ghi phiếu, gắn tệp và phát sự kiện email |
| `service/TepDinhKemPhieuService.java`, `TepPhieuHoTroService.java` | Quản lý tệp đính kèm phiếu theo `common.tep` |
| `service/TraCuuPhieuHoTroService.java` | Tra cứu danh sách và chi tiết phiếu theo phạm vi cư dân hoặc tòa nhà |
| `service/PhieuHoTroLoi.java` | Mã lỗi riêng của phân hệ hỗ trợ |

## Conventions

- `GuiPhieuHoTroService.gui` kiểm tra theo thứ tự cố định trong một transaction: 400 đầu vào (`NhapLieuPhieuHoTro`), 404 phạm vi (`PhamViTruyCap.yeuCauCanHo`), ghi phiếu cùng dòng lịch sử đầu `lich_su_phieu_ho_tro`, và gắn tệp đính kèm (422).
- Người nhận email báo phiếu mới tìm trong transaction; email gửi sau commit qua `EmailPhieuHoTroListener`.

## Related specs

- [0038](../../../../../../../docs/specs/0038-gui-theo-doi-phieu-ho-tro/index.md), [0039](../../../../../../../docs/specs/0039-tep-dinh-kem-phieu-ho-tro/index.md)

_Drafted by /audit from the repo, worth a quick human pass. Edit freely: once a line stops matching this draft, later runs treat it as curated and will flag rather than overwrite it._
