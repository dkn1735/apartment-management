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
