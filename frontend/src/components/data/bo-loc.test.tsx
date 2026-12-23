import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { expectNoA11yViolations } from "@/test/axe";
import { ChonLoc, type ChonLocProps } from "./bo-loc";

const LUA_CHON = [
  { value: "C", label: "Tòa Ánh Dương" },
  { value: "A", label: "Tòa Bình Minh" },
];

function hienThi(props: Partial<ChonLocProps> = {}) {
  const onChon = vi.fn();
  const kq = render(
    <ChonLoc nhan="Tòa" giaTri={undefined} tatCa="Tất cả" luaChon={LUA_CHON} onChon={onChon} {...props} />,
  );
  return { ...kq, onChon };
}

describe("ChonLoc", () => {
  it("có goiY thì dòng gợi ý là mô tả của ô chọn (spec 0043, AC-5)", async () => {
    const { container } = hienThi({ goiY: "Theo hồ sơ cư trú của cư dân" });
    const o = screen.getByRole("combobox", { name: "Tòa" });
    expect(o).toHaveAccessibleDescription("Theo hồ sơ cư trú của cư dân");
    await expectNoA11yViolations(container);
  });

  it("không có goiY thì không có aria-describedby và không có dòng gợi ý", () => {
    hienThi();
    expect(screen.getByRole("combobox", { name: "Tòa" })).not.toHaveAttribute("aria-describedby");
    expect(screen.queryByText("Theo hồ sơ cư trú của cư dân")).not.toBeInTheDocument();
  });

  it("thiếu giaTri thì ô hiện lựa chọn Tất cả", () => {
    hienThi();
    expect(screen.getByRole("combobox", { name: "Tòa" })).toHaveTextContent("Tất cả");
  });

  it("dùng được bằng bàn phím: Tab tới ô, Enter mở, mũi tên chọn, Enter xác nhận (spec 0043, AC-9)", async () => {
    const user = userEvent.setup();
    const { onChon } = hienThi();
    await user.tab();
    expect(screen.getByRole("combobox", { name: "Tòa" })).toHaveFocus();
    await user.keyboard("{Enter}");
    expect(await screen.findByRole("listbox")).toBeInTheDocument();
    await user.keyboard("{ArrowDown}{Enter}");
    expect(onChon).toHaveBeenCalledWith("C");
    expect(screen.queryByRole("listbox")).not.toBeInTheDocument();
  });

  it("Escape đóng danh sách mà không chọn gì (spec 0043, AC-9)", async () => {
    const user = userEvent.setup();
    const { onChon } = hienThi();
    await user.tab();
    await user.keyboard("{Enter}");
    await screen.findByRole("listbox");
    await user.keyboard("{Escape}");
    expect(screen.queryByRole("listbox")).not.toBeInTheDocument();
    expect(onChon).not.toHaveBeenCalled();
  });

  it("chọn Tất cả thì gọi onChon với undefined, không phải giá trị đặc biệt", async () => {
    const user = userEvent.setup();
    const { onChon } = hienThi({ giaTri: "A" });
    await user.click(screen.getByRole("combobox", { name: "Tòa" }));
    await user.click(await screen.findByRole("option", { name: "Tất cả" }));
    expect(onChon).toHaveBeenCalledWith(undefined);
  });
});
