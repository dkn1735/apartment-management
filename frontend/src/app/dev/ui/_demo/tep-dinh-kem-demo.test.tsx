import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import { expectNoA11yViolations } from "@/test/axe";
import { TepDinhKemDemo } from "./tep-dinh-kem-demo";

describe("mục Ảnh, video đính kèm phiếu ở /dev/ui (spec 0039, AC-13)", () => {
  it("có ba mẫu, mỗi ô chọn tệp có nhãn và nhận nhiều tệp, axe sạch", async () => {
    const { container } = render(
      <QueryClientProvider client={createQueryClient()}>
        <TepDinhKemDemo />
      </QueryClientProvider>,
    );

    expect(screen.getAllByLabelText("Ảnh, video minh chứng (tùy chọn)")).toHaveLength(3);
    for (const oTep of container.querySelectorAll("input[type=file]")) {
      expect(oTep).toHaveAttribute("multiple");
    }
    await expectNoA11yViolations(container);
  });
});
