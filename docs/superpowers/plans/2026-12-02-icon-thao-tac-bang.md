# Đổi nút cột Thao tác / Hành động sang nút icon — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Chuyển toàn bộ nút dialog và link điều hướng trong cột Thao tác / Hành động của cả 7 bảng quản lý sang nút icon tròn không viền (`ghost`) kèm màu ngữ nghĩa và Tooltip hỗ trợ chuột lẫn bàn phím.

**Architecture:** Thêm primitive `Tooltip` (`src/components/ui/tooltip.tsx`, tự dự phòng `TooltipProvider` khi render lẻ trong test và bọc chung trong `Providers`) cùng component `TableActionButton` (`src/components/data/table-action-button.tsx`) đóng gói kích thước `icon-sm`, 4 tone màu token, Tooltip, `aria-label` và khả năng làm trigger cho `Dialog` / `ConfirmDialog` hoặc `<Link>`. Sau đó thay toàn bộ trigger trong 7 bảng cư trú, phương tiện, đồng hồ và xác minh chỉ số, đồng thời giữ nguyên nút chữ của `XacMinhDialog` ngoài bảng và cập nhật `/dev/ui` cùng `frontend/design.md`.

**Tech Stack:** Next.js 16 App Router, React 19, TypeScript `strict`, Tailwind CSS v4, `radix-ui` 1.8.1 (`Tooltip`), `lucide-react` 1.73.0, Vitest + Testing Library + `axe-core`.

**Spec:** [docs/superpowers/specs/2026-12-02-icon-thao-tac-bang-design.md](../specs/2026-12-02-icon-thao-tac-bang-design.md)

## Global Constraints

- Chỉ dùng màu qua CSS token đã khai báo trong `frontend/src/app/globals.css` (`--foreground`, `--accent`, `--accent-foreground`, `--primary`, `--primary-soft`, `--success`, `--success-soft`, `--destructive`, `--destructive-soft`, `--surface-dark`, `--on-dark`); không màu thô (`src/test/no-raw-colors.test.ts` phải xanh).
- Đạt WCAG AA và quy tắc `frontend/design.md`: vùng bấm tối thiểu 24×24px (dùng `size="icon-sm"` = 32×32px), không thêm `outline-none` hay `focus-visible:ring-*`, không thêm lớp `dark:`, mọi nút icon có `aria-label` tiếng Việt có dấu rõ ngữ cảnh, mọi icon có `aria-hidden="true"`.
- Mọi chữ hiển thị cho người dùng (Tooltip, `aria-label`, tiêu đề cột `"Thao tác"`) viết tiếng Việt có dấu, UTF-8 NFC.
- Nút ngoài cột thao tác của bảng giữ nguyên: nút `Xác minh` dạng nút chữ `size="lg"` trên `ket-qua-ban-ghi-card.tsx` và cột `Đoạn tiêu thụ` trên `/chi-so/tong-hop`.
- Quy ước git của repo (`AGENTS.md`): gom toàn bộ tính năng thành **một commit duy nhất** theo Conventional Commits (`feat(ui): ...`) sau khi tất cả kiểm tra đều xanh — không commit lẻ theo từng task.

## Review Focus

1. **Tooltip dùng lẻ ngoài `Providers` (trong Vitest hoặc portal độc lập):** `Tooltip` phải tự bọc `TooltipProvider` dự phòng khi không có provider cha, tránh lỗi runtime của Radix UI. *(Ghim bằng test ở Task 1.)*
2. **Mất focus hoặc hỏng mở/đóng khi lồng `TooltipTrigger` với `DialogTrigger` / `ConfirmDialog`:** click nút icon mở hộp thoại, nhấn `Escape` phải đóng hộp thoại và trả focus về đúng nút icon. *(Ghim bằng test ở Task 1.)*
3. **Link trong cột Thao tác bị rò gạch chân hoặc màu `a:hover` từ `@layer base`:** `TableActionButton` có `href` (đặc biệt `tone="neutral"` như `Xem đồng hồ`) phải render `<a role="link">`, không gạch chân (`no-underline`), giữ đúng màu chữ khi hover theo tone. *(Ghim bằng test ở Task 1.)*
4. **Nút `Xác minh` ngoài bảng bị đổi nhầm sang nút icon:** thẻ kết quả ghi chỉ số ở `/chi-so/[maDongHo]` phải vẫn hiển thị nút chữ `Xác minh` cỡ `lg`, chỉ bảng `/chi-so/xac-minh` mới dùng icon `ShieldCheck`. *(Ghim bằng test ở Task 3.)*
5. **Trùng accessible name trên bảng nhiều dòng:** các nút icon trên bảng đồng hồ (`/chi-so`, `/can-ho/[maCanHo]`, `/chi-so/xac-minh`) phải có `aria-label` gắn `maDongHo` để trình đọc màn hình phân biệt từng dòng. *(Ghim bằng test ở Task 3.)*

---

### Task 1: Tạo `Tooltip`, tích hợp `TooltipProvider` và tạo `TableActionButton`

**Files:**
- Create: `frontend/src/components/ui/tooltip.tsx`
- Create: `frontend/src/components/ui/tooltip.test.tsx`
- Create: `frontend/src/components/data/table-action-button.tsx`
- Create: `frontend/src/components/data/table-action-button.test.tsx`
- Modify: `frontend/src/app/providers.tsx:1-18`

**Interfaces:**
- Consumes: `Tooltip` từ `radix-ui`; `Button` từ `@/components/ui/button`; `Link` từ `next/link`; `cn` từ `cn`; `type LucideIcon` từ `lucide-react`.
- Produces:
  - `frontend/src/components/ui/tooltip.tsx`:
    - `TooltipProvider(props: React.ComponentProps<typeof TooltipPrimitive.Provider>)` (mặc định `delayDuration = 200`, đặt context nhận biết đã có provider cha)
    - `Tooltip(props: React.ComponentProps<typeof TooltipPrimitive.Root>)` (nếu thiếu `TooltipProvider` cha thì tự bọc `TooltipPrimitive.Provider` với `delayDuration={200}`)
    - `TooltipTrigger(props: React.ComponentProps<typeof TooltipPrimitive.Trigger>)`
    - `TooltipContent(props: React.ComponentProps<typeof TooltipPrimitive.Content>)` (nền `bg-surface-dark`, chữ `text-on-dark`, `rounded-md`, `shadow-overlay`, `sideOffset = 6`, không dùng `outline-none` hay `dark:`)
  - `frontend/src/components/data/table-action-button.tsx`:
    - `export type TableActionTone = "neutral" | "primary" | "success" | "danger"`
    - `export type TableActionButtonProps`:
      - Trường chung: `icon: LucideIcon`, `tooltip: string`, `ariaLabel?: string` (mặc định dùng `tooltip`), `tone?: TableActionTone` (mặc định `"neutral"`).
      - Dạng nút (`href?: undefined`): kế thừa `Omit<React.ComponentProps<"button">, "children" | "aria-label">` (bao gồm `ref`, `onClick`, `disabled`, `className`, các thuộc tính `aria-*` / `data-*` do Radix `DialogTrigger` / `AlertDialogTrigger` truyền qua `asChild`).
      - Dạng link (`href: string`): kế thừa `Omit<React.ComponentProps<typeof Link>, "children" | "aria-label" | "href">`, render `<Button asChild>` bọc `<Link href={href}>`.
    - `export function TableActionButton(props: TableActionButtonProps)`

- [ ] **Step 1: Viết test thất bại cho `Tooltip`**

Tạo `frontend/src/components/ui/tooltip.test.tsx`:

```tsx
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { expectNoA11yViolations } from "@/test/axe";
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from "./tooltip";

describe("Tooltip", () => {
  it("tự hoạt động ngoài TooltipProvider, hiện khi focus bàn phím và đạt a11y", async () => {
    const user = userEvent.setup();
    const { container } = render(
      <Tooltip>
        <TooltipTrigger asChild>
          <button type="button" aria-label="Sửa đồng hồ">
            Sửa
          </button>
        </TooltipTrigger>
        <TooltipContent>Sửa đồng hồ</TooltipContent>
      </Tooltip>,
    );
    await expectNoA11yViolations(container);
    await user.tab();
    expect(await screen.findByRole("tooltip", { name: "Sửa đồng hồ" })).toBeInTheDocument();
  });

  it("hiện khi rê chuột trong TooltipProvider và ẩn khi nhấn Escape", async () => {
    const user = userEvent.setup();
    render(
      <TooltipProvider delayDuration={0}>
        <Tooltip>
          <TooltipTrigger asChild>
            <button type="button">Duyệt</button>
          </TooltipTrigger>
          <TooltipContent>Duyệt đề nghị</TooltipContent>
        </Tooltip>
      </TooltipProvider>,
    );
    await user.hover(screen.getByRole("button", { name: "Duyệt" }));
    expect(await screen.findByRole("tooltip", { name: "Duyệt đề nghị" })).toBeInTheDocument();
    await user.keyboard("{Escape}");
    expect(screen.queryByRole("tooltip")).not.toBeInTheDocument();
  });
});
```

- [ ] **Step 2: Chạy test `tooltip.test.tsx` để xác nhận thất bại**

Run: `cd frontend && pnpm vitest run src/components/ui/tooltip.test.tsx`
Expected: FAIL vì chưa có `./tooltip`.

- [ ] **Step 3: Cài đặt `Tooltip` trong `frontend/src/components/ui/tooltip.tsx` và bọc `TooltipProvider` trong `frontend/src/app/providers.tsx`**

- Trong `frontend/src/components/ui/tooltip.tsx` (`"use client"`):
  - Import `Tooltip as TooltipPrimitive` từ `"radix-ui"`.
  - Tạo `HasTooltipProviderContext = React.createContext(false)`.
  - `TooltipProvider` đặt `delayDuration = 200`, cung cấp `HasTooltipProviderContext` = `true`.
  - `Tooltip` đọc `HasTooltipProviderContext`; nếu `false` thì tự bọc `TooltipPrimitive.Provider` với `delayDuration={200}` quanh `TooltipPrimitive.Root`.
  - `TooltipContent` dùng `TooltipPrimitive.Portal` + `TooltipPrimitive.Content` với `sideOffset = 6`, class dùng đúng token: `z-50 rounded-md bg-surface-dark px-2.5 py-1.5 text-xs font-medium text-on-dark shadow-overlay duration-150 data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=open]:animate-in data-[state=open]:fade-in-0`.
- Trong `frontend/src/app/providers.tsx`: bọc `{children}` bằng `<TooltipProvider delayDuration={200}>`.

- [ ] **Step 4: Chạy test `tooltip.test.tsx` để xác nhận xanh**

Run: `cd frontend && pnpm vitest run src/components/ui/tooltip.test.tsx`
Expected: PASS (2 tests).

- [ ] **Step 5: Viết test thất bại cho `TableActionButton`**

Tạo `frontend/src/components/data/table-action-button.test.tsx`:

```tsx
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Check, Eye, Pencil, Trash2 } from "lucide-react";
import { describe, expect, it, vi } from "vitest";
import { ConfirmDialog } from "@/components/dialogs/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { expectNoA11yViolations } from "@/test/axe";
import { TableActionButton } from "./table-action-button";

describe("TableActionButton", () => {
  it("render nút icon ghost 32px đúng aria-label, tone và đạt a11y", async () => {
    const onClick = vi.fn();
    const { container } = render(
      <TableActionButton
        icon={Check}
        tone="success"
        tooltip="Duyệt đề nghị"
        ariaLabel="Duyệt đề nghị cư trú của Nguyễn Văn A"
        onClick={onClick}
      />,
    );
    await expectNoA11yViolations(container);
    const btn = screen.getByRole("button", { name: "Duyệt đề nghị cư trú của Nguyễn Văn A" });
    expect(btn).toHaveAttribute("data-size", "icon-sm");
    expect(btn).toHaveAttribute("data-variant", "ghost");
    expect(btn.className).toContain("text-success");
    expect(btn.className).toContain("hover:bg-success-soft");
    await userEvent.click(btn);
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it("dạng href render link không gạch chân và giữ màu hover theo tone", async () => {
    const { container } = render(
      <TableActionButton icon={Eye} tone="neutral" tooltip="Xem đồng hồ" ariaLabel="Xem đồng hồ DH001" href="/chi-so/DH001" />,
    );
    await expectNoA11yViolations(container);
    const link = screen.getByRole("link", { name: "Xem đồng hồ DH001" });
    expect(link).toHaveAttribute("href", "/chi-so/DH001");
    expect(link.className).toContain("no-underline");
    expect(link.className).toContain("hover:text-accent-foreground");
  });

  it("hoạt động đúng trong DialogTrigger asChild và trả focus về nút khi nhấn Escape", async () => {
    const user = userEvent.setup();
    render(
      <Dialog>
        <DialogTrigger asChild>
          <TableActionButton icon={Pencil} tooltip="Sửa hồ sơ" ariaLabel="Sửa hồ sơ cư trú" />
        </DialogTrigger>
        <DialogContent>
          <DialogTitle>Sửa hồ sơ</DialogTitle>
          <DialogDescription>Nội dung hộp thoại</DialogDescription>
        </DialogContent>
      </Dialog>,
    );
    const btn = screen.getByRole("button", { name: "Sửa hồ sơ cư trú" });
    await user.click(btn);
    expect(screen.getByRole("dialog", { name: "Sửa hồ sơ" })).toBeInTheDocument();
    await user.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(btn).toHaveFocus();
  });

  it("hoạt động đúng khi truyền làm trigger của ConfirmDialog", async () => {
    const user = userEvent.setup();
    const onConfirm = vi.fn().mockResolvedValue(undefined);
    render(
      <ConfirmDialog
        trigger={<TableActionButton icon={Trash2} tone="danger" tooltip="Hủy đề nghị" ariaLabel="Hủy đề nghị của A" />}
        title="Hủy đề nghị?"
        description="Xác nhận hủy"
        confirmLabel="Hủy đề nghị"
        tone="destructive"
        onConfirm={onConfirm}
      />,
    );
    const btn = screen.getByRole("button", { name: "Hủy đề nghị của A" });
    await user.click(btn);
    expect(screen.getByRole("alertdialog", { name: "Hủy đề nghị?" })).toBeInTheDocument();
    await user.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument());
    expect(btn).toHaveFocus();
  });
});
```

- [ ] **Step 6: Chạy test `table-action-button.test.tsx` để xác nhận thất bại**

Run: `cd frontend && pnpm vitest run src/components/data/table-action-button.test.tsx`
Expected: FAIL vì chưa có `./table-action-button`.

- [ ] **Step 7: Cài đặt `TableActionButton` trong `frontend/src/components/data/table-action-button.tsx`**

- Khai báo `TONE_CLASSES: Record<TableActionTone, string>`:
  - `neutral`: `"text-foreground hover:bg-accent hover:text-accent-foreground"`
  - `primary`: `"text-primary hover:bg-primary-soft hover:text-primary"`
  - `success`: `"text-success hover:bg-success-soft hover:text-success"`
  - `danger`: `"text-destructive hover:bg-destructive-soft hover:text-destructive"`
- Luôn render `<Tooltip><TooltipTrigger asChild>...</TooltipTrigger><TooltipContent>{tooltip}</TooltipContent></Tooltip>`.
- Khi có `href`: render `<Button asChild variant="ghost" size="icon-sm" className={cn(TONE_CLASSES[tone], className)}>` bọc `<Link href={href} aria-label={ariaLabel ?? tooltip} {...rest}><Icon aria-hidden="true" /></Link>`.
- Khi không có `href`: render `<Button type={type ?? "button"} variant="ghost" size="icon-sm" aria-label={ariaLabel ?? tooltip} className={cn(TONE_CLASSES[tone], className)} {...rest}><Icon aria-hidden="true" /></Button>` (giữ nguyên `ref` và mọi prop từ `DialogTrigger` / `AlertDialogTrigger` qua `...rest`).

- [ ] **Step 8: Chạy test Task 1 để xác nhận xanh**

Run: `cd frontend && pnpm vitest run src/components/ui/tooltip.test.tsx src/components/data/table-action-button.test.tsx src/test/no-raw-colors.test.ts`
Expected: PASS toàn bộ.

---

### Task 2: Chuyển các bảng Cư trú và Phương tiện sang nút icon (5 bảng)

**Files:**
- Modify: `frontend/src/app/(app)/can-ho/duyet-de-nghi-dialog.tsx:1-30`
- Modify: `frontend/src/app/(app)/can-ho/tu-choi-de-nghi-dialog.tsx:65-80`
- Modify: `frontend/src/app/(app)/can-ho/huy-de-nghi-dialog.tsx:1-30`
- Modify: `frontend/src/app/(app)/can-ho/sua-ho-so-cu-tru-dialog.tsx:100-120`
- Modify: `frontend/src/app/(app)/can-ho/ket-thuc-cu-tru-dialog.tsx:85-108`
- Modify: `frontend/src/app/(app)/can-ho/doi-trang-thai-xe-dialog.tsx:95-110`
- Modify: `frontend/src/app/(app)/can-ho/rut-don-xe-dialog.tsx:1-30`
- Modify: `frontend/src/app/(app)/can-ho/bang-ho-so-cu-tru.tsx:70-82`
- Modify: `frontend/src/app/(app)/can-ho/bang-de-nghi-cu-tru.tsx:80-96`
- Modify: `frontend/src/app/(app)/can-ho/bang-phuong-tien.tsx:88-100`
- Modify: `frontend/src/app/(app)/ho-so-cu-tru/ho-so-cu-tru-view.tsx:135-163`
- Test: `frontend/src/app/(app)/ho-so-cu-tru/ho-so-cu-tru.test.tsx`, `frontend/src/app/(app)/can-ho/ho-so-cu-tru.test.tsx`, `frontend/src/app/(app)/can-ho/khoi-phuong-tien.test.tsx`

**Interfaces:**
- Consumes: `TableActionButton` từ `@/components/data/table-action-button`; các icon `Check`, `X`, `CircleX`, `Pencil`, `UserMinus`, `UserX`, `RefreshCw`, `Undo2` từ `lucide-react`.
- Produces: Các dialog `DuyetDeNghiDialog`, `TuChoiDeNghiDialog`, `HuyDeNghiDialog`, `SuaHoSoCuTruDialog`, `KetThucCuTruDialog`, `DoiTrangThaiXeDialog`, `RutDonXeDialog` giữ nguyên props ngoài, chỉ đổi trigger bên trong sang `TableActionButton`; cột cuối của `ho-so-cu-tru-view.tsx` mang tiêu đề `"Thao tác"`.

- [ ] **Step 1: Thêm assertion trong `frontend/src/app/(app)/ho-so-cu-tru/ho-so-cu-tru.test.tsx` kiểm tra tiêu đề cột `"Thao tác"` và nút dạng `icon-sm`**

Trong bài test kiểm tra hiển thị danh sách `/ho-so-cu-tru`:
- `expect(screen.getByRole("columnheader", { name: "Thao tác" })).toBeInTheDocument();`
- `expect(screen.getByRole("button", { name: "Duyệt đề nghị cư trú của Đặng Tạm Trú" })).toHaveAttribute("data-size", "icon-sm");`

- [ ] **Step 2: Chạy test để xác nhận assertion mới thất bại**

Run: `cd frontend && pnpm vitest run src/app/\(app\)/ho-so-cu-tru/ho-so-cu-tru.test.tsx`
Expected: FAIL vì tiêu đề cột vẫn là `"Hành động"` và nút vẫn là `size="sm"`.

- [ ] **Step 3: Thay trigger của 7 dialog Cư trú & Phương tiện sang `TableActionButton` theo đúng bảng ánh xạ spec**

| File | Icon | Tone | `tooltip` | `ariaLabel` |
| --- | --- | --- | --- | --- |
| `duyet-de-nghi-dialog.tsx` | `Check` | `success` | `"Duyệt đề nghị"` | `` `Duyệt đề nghị cư trú của ${tenCuDan}` `` |
| `tu-choi-de-nghi-dialog.tsx` | `X` | `danger` | `"Từ chối đề nghị"` | `` `Từ chối đề nghị cư trú của ${tenCuDan}` `` |
| `huy-de-nghi-dialog.tsx` | `CircleX` | `danger` | `"Hủy đề nghị"` | `` `Hủy đề nghị cư trú của ${tenCuDan}` `` |
| `sua-ho-so-cu-tru-dialog.tsx` | `Pencil` | `neutral` | `"Sửa hồ sơ"` | `` `Sửa hồ sơ cư trú của ${tenCuDan}` `` |
| `ket-thuc-cu-tru-dialog.tsx` | `laHuySom ? UserX : UserMinus` | `danger` | `laHuySom ? "Hủy hồ sơ" : "Kết thúc cư trú"` | giữ nguyên biểu thức `aria-label` hiện tại |
| `doi-trang-thai-xe-dialog.tsx` | `RefreshCw` | `neutral` | `"Đổi trạng thái"` | `` `Đổi trạng thái thẻ xe ${nhanXe}` `` |
| `rut-don-xe-dialog.tsx` | `Undo2` | `danger` | `"Rút đơn"` | `` `Rút đơn đăng ký xe ${nhanXe}` `` |

(Nhớ xóa import `Button` không còn dùng nếu có ở `duyet-de-nghi-dialog.tsx`, `huy-de-nghi-dialog.tsx`, `rut-don-xe-dialog.tsx`.)

- [ ] **Step 4: Cập nhật khoảng cách `gap-1` ở 4 bảng và đổi tiêu đề cột `"Hành động"` → `"Thao tác"` ở `ho-so-cu-tru-view.tsx`**

- `bang-ho-so-cu-tru.tsx`, `bang-de-nghi-cu-tru.tsx`, `bang-phuong-tien.tsx`: đổi vùng chứa nút thao tác từ `gap-2` sang `gap-1`.
- `ho-so-cu-tru-view.tsx`: đổi `header: "Hành động"` → `header: "Thao tác"` và `gap-2` → `gap-1`.

- [ ] **Step 5: Chạy toàn bộ test Cư trú và Phương tiện để xác nhận xanh**

Run: `cd frontend && pnpm vitest run src/app/\(app\)/can-ho/ho-so-cu-tru.test.tsx src/app/\(app\)/can-ho/khoi-phuong-tien.test.tsx src/app/\(app\)/ho-so-cu-tru/ho-so-cu-tru.test.tsx`
Expected: PASS toàn bộ.

---

### Task 3: Chuyển các bảng Đồng hồ và Xác minh chỉ số sang nút icon (3 bảng)

**Files:**
- Modify: `frontend/src/app/(app)/chi-so/sua-dong-ho-dialog.tsx:108-120`
- Modify: `frontend/src/app/(app)/chi-so/thay-dong-ho-dialog.tsx:95-152`
- Modify: `frontend/src/app/(app)/chi-so/ngung-dong-ho-dialog.tsx:108-120`
- Modify: `frontend/src/app/(app)/chi-so/xac-minh-dialog.tsx:55-75, 220-232`
- Modify: `frontend/src/app/(app)/can-ho/bang-dong-ho-can-ho.tsx:128-138`
- Modify: `frontend/src/app/(app)/chi-so/chi-so-view.tsx:160-206`
- Modify: `frontend/src/app/(app)/chi-so/xac-minh/bang-xac-minh-columns.tsx:124-142`
- Test: `frontend/src/app/(app)/chi-so/chi-so-view.test.tsx`, `frontend/src/app/(app)/chi-so/xac-minh/xac-minh-chi-so.test.tsx`, `frontend/src/app/(app)/can-ho/khoi-dong-ho.test.tsx`, `frontend/src/app/(app)/chi-so/[maDongHo]/chi-tiet-ghi-chi-so-view.test.tsx`

**Interfaces:**
- Consumes: `TableActionButton` từ `@/components/data/table-action-button`; các icon `Pencil`, `ArrowLeftRight`, `PowerOff`, `ShieldCheck`, `ClipboardPen`, `FilePenLine`, `RotateCcw`, `Eye` từ `lucide-react`.
- Produces:
  - `SuaDongHoDialog({ dongHo })`: trigger `TableActionButton` (`Pencil`, `neutral`, `tooltip="Sửa đồng hồ"`, `ariaLabel={`Sửa đồng hồ ${dongHo.maDongHo}`}`).
  - `ThayDongHoDialog({ dongHo })`: bỏ prop `nhanMo` không còn cần, trigger `TableActionButton` (`ArrowLeftRight`, `neutral`, `tooltip="Thay đồng hồ"`, `ariaLabel={`Thay đồng hồ ${dongHo.maDongHo}`}`).
  - `NgungDongHoDialog({ dongHo })`: trigger `TableActionButton` (`PowerOff`, `danger`, `tooltip="Ngừng sử dụng"`, `ariaLabel={`Ngừng sử dụng đồng hồ ${dongHo.maDongHo}`}`).
  - `XacMinhDialog({ banGhi, dongHo, triggerSize = "sm", triggerVariant = "button", onThanhCong, onTaiLai })`:
    - `triggerVariant === "button"` (mặc định, giữ nguyên cho `ket-qua-ban-ghi-card.tsx`): `<Button type="button" size={triggerSize} variant="primary">Xác minh</Button>`.
    - `triggerVariant === "icon"` (dùng trong bảng `/chi-so/xac-minh`): `<TableActionButton icon={ShieldCheck} tone="success" tooltip="Xác minh chỉ số" ariaLabel={`Xác minh chỉ số đồng hồ ${dongHo.maDongHo}`} />`.

- [ ] **Step 1: Cập nhật kỳ vọng test cho accessible name gắn mã đồng hồ và kiểm tra phân tách nút chữ ngoài bảng**

- Trong `frontend/src/app/(app)/chi-so/chi-so-view.test.tsx`:
  - Đổi các assertion link cột Thao tác sang `aria-label` gắn `maDongHo`: `"Ghi chỉ số đồng hồ DH00000001"`, `"Xem, sửa chỉ số đồng hồ DH00000002"`, `"Xem, ghi lại chỉ số đồng hồ DH00000003"` và xác nhận `data-size="icon-sm"`.
  - Đổi các nút mở dialog trong test sang `getByRole("button", { name: "Ngừng sử dụng đồng hồ DH00000001" })` và `getByRole("button", { name: "Sửa đồng hồ DH00000001" })` (không còn phải dùng `getAllByRole(...)[0]`).
- Trong `frontend/src/app/(app)/chi-so/xac-minh/xac-minh-chi-so.test.tsx`:
  - Kiểm tra tab Chờ xác minh có nút `Xác minh chỉ số đồng hồ ...` với `data-size="icon-sm"`.
  - Kiểm tra tab Đồng hồ lỗi có link `Xem đồng hồ DH00000003` và nút `Thay đồng hồ DH00000003` đều có `data-size="icon-sm"`.
- Trong `frontend/src/app/(app)/chi-so/[maDongHo]/chi-tiet-ghi-chi-so-view.test.tsx`:
  - Xác nhận nút `Xác minh` trên thẻ kết quả vẫn có `data-size="lg"` và nội dung chữ `"Xác minh"` (không bị đổi sang icon).

- [ ] **Step 2: Chạy các test phân hệ chỉ số để xác nhận bước TDD đỏ đúng chỗ**

Run: `cd frontend && pnpm vitest run src/app/\(app\)/chi-so/chi-so-view.test.tsx src/app/\(app\)/chi-so/xac-minh/xac-minh-chi-so.test.tsx`
Expected: FAIL vì các dialog và link vẫn đang render chữ cũ.

- [ ] **Step 3: Cập nhật 4 dialog phân hệ chỉ số**

- `sua-dong-ho-dialog.tsx`: thay `<Button>Sửa</Button>` bằng `<TableActionButton icon={Pencil} tone="neutral" tooltip="Sửa đồng hồ" ariaLabel={`Sửa đồng hồ ${dongHo.maDongHo}`} />`.
- `thay-dong-ho-dialog.tsx`: bỏ prop `nhanMo`, thay trigger bằng `<TableActionButton icon={ArrowLeftRight} tone="neutral" tooltip="Thay đồng hồ" ariaLabel={`Thay đồng hồ ${dongHo.maDongHo}`} />`.
- `ngung-dong-ho-dialog.tsx`: thay `<Button>Ngừng</Button>` bằng `<TableActionButton icon={PowerOff} tone="danger" tooltip="Ngừng sử dụng" ariaLabel={`Ngừng sử dụng đồng hồ ${dongHo.maDongHo}`} />`.
- `xac-minh-dialog.tsx`: thêm `triggerVariant?: "button" | "icon"` (mặc định `"button"`); khi `"icon"` dùng `<TableActionButton icon={ShieldCheck} tone="success" tooltip="Xác minh chỉ số" ariaLabel={`Xác minh chỉ số đồng hồ ${dongHo.maDongHo}`} />`.

- [ ] **Step 4: Cập nhật 3 bảng đồng hồ và xác minh**

- `bang-dong-ho-can-ho.tsx`: đổi `gap-2` → `gap-1` ở cột Thao tác.
- `chi-so-view.tsx`: thay 3 `<Link>` trong cột `thaoTac` bằng `<TableActionButton href={`/chi-so/${d.maDongHo}`} tone="primary" ...>`:
  - `coTheGhi`: `icon={ClipboardPen}`, `tooltip="Ghi chỉ số"`, `ariaLabel={`Ghi chỉ số đồng hồ ${d.maDongHo}`}`
  - `coTheSua`: `icon={FilePenLine}`, `tooltip="Xem, sửa chỉ số"`, `ariaLabel={`Xem, sửa chỉ số đồng hồ ${d.maDongHo}`}`
  - `coTheGhiLai`: `icon={RotateCcw}`, `tooltip="Xem, ghi lại chỉ số"`, `ariaLabel={`Xem, ghi lại chỉ số đồng hồ ${d.maDongHo}`}`
  - Đổi `gap-2` → `gap-1`.
- `bang-xac-minh-columns.tsx`:
  - Tab `"cho-xac-minh"`: `<XacMinhDialog banGhi={banGhi} dongHo={dongHo} triggerVariant="icon" />`.
  - Tab `"dong-ho-loi"`: thay `<Link>` `Xem đồng hồ` bằng `<TableActionButton href={`/chi-so/${dongHo.maDongHo}`} icon={Eye} tone="neutral" tooltip="Xem đồng hồ" ariaLabel={`Xem đồng hồ ${dongHo.maDongHo}`} />`, gọi `<ThayDongHoDialog dongHo={dongHo} />`, đổi `gap-2` → `gap-1`.

- [ ] **Step 5: Chạy toàn bộ test đồng hồ & chi tiết ghi chỉ số để xác nhận xanh**

Run: `cd frontend && pnpm vitest run src/app/\(app\)/chi-so/chi-so-view.test.tsx src/app/\(app\)/chi-so/xac-minh/xac-minh-chi-so.test.tsx src/app/\(app\)/can-ho/khoi-dong-ho.test.tsx src/app/\(app\)/chi-so/\[maDongHo\]/chi-tiet-ghi-chi-so-view.test.tsx`
Expected: PASS toàn bộ.

---

### Task 4: Cập nhật `/dev/ui`, `frontend/design.md` và kiểm tra toàn diện

**Files:**
- Modify: `frontend/src/app/dev/ui/_demo/button-demo.tsx:1-48`
- Modify: `frontend/design.md:103-145`

**Interfaces:**
- Consumes: `TableActionButton` từ `@/components/data/table-action-button`; `Tooltip`, `TooltipContent`, `TooltipTrigger` từ `@/components/ui/tooltip`.
- Produces: Mục trưng bày `TableActionButton` (đủ 4 tone `neutral`, `primary`, `success`, `danger`, dạng `href` và trạng thái `disabled`) và `Tooltip` trong `/dev/ui`, cùng tài liệu hóa trong `frontend/design.md`.

- [ ] **Step 1: Bổ sung mẫu trưng bày `TableActionButton` và `Tooltip` vào `frontend/src/app/dev/ui/_demo/button-demo.tsx`**

- Thêm `DemoGroup` `"Nút thao tác bảng và Tooltip"` hiển thị:
  - 4 `TableActionButton` tương ứng 4 tone (`neutral` với `Pencil`, `primary` với `ClipboardPen` kèm `href="#nut"`, `success` với `Check`, `danger` với `PowerOff`),
  - 1 `TableActionButton` trạng thái `disabled`.

- [ ] **Step 2: Cập nhật danh mục component trong `frontend/design.md`**

- Thêm dòng `Tooltip` vào mục `Nút và ô nhập` (hoặc `Phản hồi`): dùng để hiện tên chức năng cho nút chỉ có icon khi rê chuột hoặc duyệt bằng bàn phím; nền `--surface-dark`, chữ `--on-dark`, `shadow-overlay`.
- Thêm dòng `TableActionButton` vào mục `Dữ liệu`: nút icon `ghost` 32×32px cho cột Thao tác trong bảng, nhận `icon`, `tooltip`, `ariaLabel`, `tone` (`neutral`, `primary`, `success`, `danger`), hỗ trợ `href` và `DialogTrigger`/`ConfirmDialog`.

- [ ] **Step 3: Chạy toàn bộ bộ kiểm tra chất lượng frontend**

Run: `cd frontend && pnpm test && pnpm lint && pnpm format:check && pnpm typecheck && pnpm build`
Expected: Tất cả PASS, không có lỗi lint, format, typecheck, build hay a11y / `no-raw-colors` / `contrast`.

- [ ] **Step 4: Gom thành một commit duy nhất theo quy ước repo (chỉ chạy sau khi người dùng xác nhận nếu muốn commit)**

```bash
git status
```
Đảm bảo không bao gồm file sửa ngoài phạm vi (như `docs/specs/0010-quen-mat-khau-email/verify.md` đang dirty trước đó). Khi commit tính năng:
```bash
git add docs/superpowers/specs/2026-12-02-icon-thao-tac-bang-design.md docs/superpowers/plans/2026-12-02-icon-thao-tac-bang.md frontend/design.md frontend/src/
git commit -m "feat(ui): đổi nút cột thao tác bảng sang nút icon kèm tooltip"
```
