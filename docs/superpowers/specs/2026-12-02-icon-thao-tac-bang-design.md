# Thiết kế: Đổi nút cột Thao tác / Hành động sang nút icon

- **Ngày:** 2026-12-02
- **Quy mô:** Thay đổi nhỏ (chỉ frontend, không đổi API hay cơ sở dữ liệu)
- **Trạng thái:** Đã duyệt

## 1. Mục tiêu và lý do

Các màn hình quản lý hiện có mật độ chữ cao; cột Thao tác / Hành động đang hiển thị nhiều nút và link chữ dài khiến dòng bảng rối mắt. Đổi toàn bộ hành động trong cột bảng sang nút icon tượng trưng (`lucide-react`) kèm màu ngữ nghĩa và Tooltip giúp bảng gọn, thoáng mắt hơn mà người dùng vẫn hiểu ngay chức năng của từng nút.

## 2. Phạm vi, ngoài phạm vi và điều cần tránh

- **Trong phạm vi (7 bảng):**
  1. `frontend/src/app/(app)/can-ho/bang-ho-so-cu-tru.tsx`
  2. `frontend/src/app/(app)/can-ho/bang-de-nghi-cu-tru.tsx`
  3. `frontend/src/app/(app)/can-ho/bang-phuong-tien.tsx`
  4. `frontend/src/app/(app)/can-ho/bang-dong-ho-can-ho.tsx`
  5. `frontend/src/app/(app)/ho-so-cu-tru/ho-so-cu-tru-view.tsx` (đồng bộ tiêu đề cột `"Hành động"` thành `"Thao tác"`)
  6. `frontend/src/app/(app)/chi-so/chi-so-view.tsx` (đổi cả 3 link điều hướng `Ghi`, `Xem, sửa`, `Xem, ghi lại` và 3 dialog đồng hồ)
  7. `frontend/src/app/(app)/chi-so/xac-minh/bang-xac-minh-columns.tsx` (đổi `XacMinhDialog`, link `Xem đồng hồ` và `ThayDongHoDialog`)
- **Ngoài phạm vi:**
  - Nút nằm ngoài cột thao tác của bảng, đặc biệt nút `Xác minh` trên thẻ chi tiết đồng hồ (`ket-qua-ban-ghi-card.tsx`) vẫn giữ dạng nút chữ `size="lg"`.
  - Cột `Đoạn tiêu thụ` (`N đoạn`) trong `/chi-so/tong-hop` (cột dữ liệu mở rộng, không phải cột thao tác).
  - Các nút hành động trên `PageHeader` hoặc bên trong nội dung dialog/form.
- **Điều cần tránh (anti-goals):**
  - Icon gây nhầm nghĩa hoặc không có cách xem tên chức năng bằng chuột lẫn bàn phím.
  - Phá chuẩn WCAG AA (thiếu `aria-label`, mất vòng focus, thiếu tương phản, hay vùng bấm nhỏ hơn 24×24px).
  - Dùng màu thô ngoài hệ token trong `frontend/design.md` (sẽ bị `no-raw-colors.test.ts` chặn).

## 3. Ràng buộc kỹ thuật

- Tuân thủ `frontend/design.md`: chỉ dùng token CSS có sẵn (`--foreground`, `--accent`, `--primary`, `--primary-soft`, `--success`, `--success-soft`, `--destructive`, `--destructive-soft`, `--surface-dark`, `--on-dark`), không thêm `outline-none` hay `focus-visible:ring-*`, dịch chữ ẩn sang tiếng Việt, cập nhật `/dev/ui` và `frontend/design.md`, có test a11y (`expectNoA11yViolations`).
- Tương thích với bộ test Vitest hiện có (nhiều test render component không bọc `Providers` gốc): `Tooltip` / `TableActionButton` phải hoạt động ổn định cả khi có lẫn không có `TooltipProvider` ở ngoài.
- Khi lồng `TooltipTrigger` với `DialogTrigger` / `AlertDialogTrigger` (hoặc `ConfirmDialog`), focus phải trả về đúng nút icon sau khi đóng hộp thoại.

## 4. Các hướng triển khai đã cân nhắc

1. **Hướng 1 — Thêm `Tooltip` chuẩn shadcn + component dùng chung `TableActionButton` *(đã chọn)*:**
   - Thêm `src/components/ui/tooltip.tsx` (từ `radix-ui`) và `src/components/data/table-action-button.tsx` đóng gói kiểu nút `ghost` 32×32px (`size="icon-sm"`), 4 tone màu ngữ nghĩa, Tooltip, `aria-label`, hỗ trợ `<button>`, `DialogTrigger`/`ConfirmDialog` và `<Link>`.
   - *Lý do chọn:* Khớp nguyên tắc "Một nguồn" của `design.md`, đảm bảo cả 7 bảng và các bảng tương lai đồng bộ tuyệt đối về style, tooltip, a11y và tránh lặp mẫu ghép `Tooltip + DialogTrigger`.
2. **Hướng 2 — Chỉ thêm `Tooltip`, tự lắp `Tooltip + Button` ở từng dialog/cột:**
   - Ít lớp trừu tượng hơn nhưng lặp lại ~14 chỗ, dễ lệch màu hover, thiếu `aria-label` hoặc sai thứ tự lồng trigger.
3. **Hướng 3 — Dùng thuộc tính HTML `title` thay cho `Tooltip`:**
   - Nhanh nhất nhưng trễ ~1 giây mới hiện và không hiện khi duyệt bằng bàn phím (Tab), vi phạm nguyên tắc "Bàn phím trước".

## 5. Quyết định thiết kế đã chốt

### Kiểu hiển thị (Phương án A)

- Hình dáng: nút tròn `size="icon-sm"` (32×32px, icon 16×16px), nền trong suốt (`ghost`), không viền, khoảng cách giữa các nút `gap-1` trong `flex items-center`.
- 4 tone màu ngữ nghĩa dùng token có sẵn:
  - `neutral`: icon `text-foreground`, hover `hover:bg-accent`
  - `primary`: icon `text-primary`, hover `hover:bg-primary-soft`
  - `success`: icon `text-success`, hover `hover:bg-success-soft`
  - `danger`: icon `text-destructive`, hover `hover:bg-destructive-soft`
- Tooltip: nền `bg-surface-dark`, chữ `text-on-dark`, `shadow-overlay`, hiện khi rê chuột và khi focus bằng bàn phím (Tab).

### Bảng ánh xạ 15 icon (`lucide-react`)

| Chức năng | Icon | Tone | Nhãn Tooltip | Phạm vi |
| --- | --- | --- | --- | --- |
| Duyệt đề nghị cư trú | `Check` | `success` | Duyệt đề nghị | `DuyetDeNghiDialog` |
| Từ chối đề nghị cư trú | `X` | `danger` | Từ chối đề nghị | `TuChoiDeNghiDialog` |
| Hủy đề nghị cư trú (cư dân) | `CircleX` | `danger` | Hủy đề nghị | `HuyDeNghiDialog` |
| Sửa hồ sơ cư trú | `Pencil` | `neutral` | Sửa hồ sơ | `SuaHoSoCuTruDialog` |
| Kết thúc cư trú | `UserMinus` | `danger` | Kết thúc cư trú | `KetThucCuTruDialog` (`!laHuySom`) |
| Hủy hồ sơ cư trú sớm | `UserX` | `danger` | Hủy hồ sơ | `KetThucCuTruDialog` (`laHuySom`) |
| Đổi trạng thái thẻ xe | `RefreshCw` | `neutral` | Đổi trạng thái | `DoiTrangThaiXeDialog` |
| Rút đơn đăng ký xe | `Undo2` | `danger` | Rút đơn | `RutDonXeDialog` |
| Ghi chỉ số (chưa ghi) | `ClipboardPen` | `primary` | Ghi chỉ số | Link `/chi-so` |
| Xem, sửa chỉ số | `FilePenLine` | `primary` | Xem, sửa chỉ số | Link `/chi-so` |
| Xem, ghi lại chỉ số | `RotateCcw` | `primary` | Xem, ghi lại chỉ số | Link `/chi-so` |
| Xác minh chỉ số | `ShieldCheck` | `success` | Xác minh chỉ số | `XacMinhDialog` (chế độ trong bảng) |
| Xem đồng hồ | `Eye` | `neutral` | Xem đồng hồ | Link `/chi-so/xac-minh` |
| Sửa đồng hồ | `Pencil` | `neutral` | Sửa đồng hồ | `SuaDongHoDialog` |
| Thay đồng hồ | `ArrowLeftRight` | `neutral` | Thay đồng hồ | `ThayDongHoDialog` |
| Ngừng sử dụng đồng hồ | `PowerOff` | `danger` | Ngừng sử dụng | `NgungDongHoDialog` |

### `XacMinhDialog` dùng ở 2 ngữ cảnh

- Trong bảng `/chi-so/xac-minh`: hiển thị nút icon (`ShieldCheck`, tone `success`).
- Ngoài bảng (`ket-qua-ban-ghi-card.tsx`): giữ nút chữ `variant="primary" size="lg"` như hiện tại.

## 6. Phần để người triển khai tự quyết

- Thời gian trễ hiển thị của `TooltipProvider` (khuyến nghị `delayDuration={200}`) và cách tổ chức provider dự phòng để test đơn vị chạy gọn mà không phải sửa toàn bộ test harness.
- Thiết kế API prop cụ thể của `TableActionButton` (hỗ trợ cả `href` hoặc `asChild`, forward `ref` cho Radix `DialogTrigger` / `AlertDialogTrigger`) và `XacMinhDialog` (prop `triggerMode` hoặc `trigger`).
- Chuẩn hóa `aria-label` chi tiết theo từng dòng (giữ nguyên các `aria-label` theo cư dân/biển số đang có; bổ sung `aria-label` rõ ngữ cảnh cho các nút đồng hồ và cập nhật test liên quan nếu tên nút đổi từ ngắn sang rõ nghĩa hơn).
- Thêm mục trưng bày `Tooltip` và `TableActionButton` ở `/dev/ui`, cập nhật bảng component trong `frontend/design.md`, và bổ sung unit/a11y test cho 2 component mới.
