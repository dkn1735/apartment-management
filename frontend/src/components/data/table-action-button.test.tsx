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
      <TableActionButton
        icon={Eye}
        tone="neutral"
        tooltip="Xem đồng hồ"
        ariaLabel="Xem đồng hồ DH001"
        href="/chi-so/DH001"
      />,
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
