import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import { expectNoA11yViolations } from "@/test/axe";
import { AnhDemo } from "./anh-demo";

describe("mục Ảnh minh chứng ở /dev/ui (spec 0021, AC-12, AC-16)", () => {
  it("có ba mẫu, mỗi ô tệp có nhãn, axe sạch", async () => {
    const { container } = render(
      <QueryClientProvider client={createQueryClient()}>
        <AnhDemo />
      </QueryClientProvider>,
    );

    for (const nhan of ["Tải được", "Tải chậm", "Lần đầu lỗi, thử lại thì được"]) {
      expect(screen.getByLabelText(nhan)).toHaveAttribute("type", "file");
    }
    await expectNoA11yViolations(container);
  });
});
