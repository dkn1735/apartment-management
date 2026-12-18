import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import { gaLapObjectUrl } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { AnhXemLon } from "./anh-xem-lon";

beforeEach(() => {
  gaLapObjectUrl();
});

// covers: spec 0039 AC-15, AC-17; spec 0021 AC-14
describe("AnhXemLon", () => {
  it("hiện ảnh thu nhỏ, mở hộp thoại ảnh lớn, nhấn Esc đóng và trả focus về nút mở; axe sạch", async () => {
    const user = userEvent.setup();
    const { container } = render(<AnhXemLon blob={new Blob(["img"])} moTa="Ảnh minh chứng 1 của phiếu TK00000007" />);

    expect(screen.getByRole("img", { name: "Ảnh minh chứng 1 của phiếu TK00000007" })).toBeInTheDocument();
    const nutMo = screen.getByRole("button", { name: "Xem ảnh lớn" });
    await expectNoA11yViolations(container);

    await user.click(nutMo);

    const hopThoai = await screen.findByRole("dialog", { name: "Ảnh minh chứng 1 của phiếu TK00000007" });
    expect(hopThoai).toBeInTheDocument();
    expect(within(hopThoai).getByRole("img", { name: "Ảnh minh chứng 1 của phiếu TK00000007" })).toBeInTheDocument();
    await expectNoA11yViolations(hopThoai);

    await user.keyboard("{Escape}");

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(nutMo).toHaveFocus();
  });

  it("đưa focus vào nút Xem ảnh lớn khi nhanFocusNut bật", () => {
    render(<AnhXemLon blob={new Blob(["img"])} moTa="Ảnh đồng hồ" nhanFocusNut />);

    expect(screen.getByRole("button", { name: "Xem ảnh lớn" })).toHaveFocus();
  });
});
