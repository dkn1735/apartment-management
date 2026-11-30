import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import { gaLapObjectUrl, JPEG_DA_THU_NHO } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { AnhMinhChungBanGhi } from "./anh-minh-chung-ban-ghi";

const layAnh = vi.hoisted(() => vi.fn());

vi.mock("@/lib/anh-chi-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/anh-chi-so")>()),
  layAnhChiSo: layAnh,
}));

const MO_TA = "Ảnh đồng hồ DH00000001 kỳ 11/2026";
let url: ReturnType<typeof gaLapObjectUrl>;

function hienThi() {
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <AnhMinhChungBanGhi maBanGhi="BG00000001" maTepAnh="TLT00000001" moTa={MO_TA} />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  url = gaLapObjectUrl();
  layAnh.mockReset().mockResolvedValue(JPEG_DA_THU_NHO);
});

describe("AnhMinhChungBanGhi (spec 0021, AC-14, AC-16)", () => {
  it("hiện ảnh có alt, mở hộp thoại ảnh lớn, đóng thì trả focus, unmount thì thu hồi URL", async () => {
    const { user, container, unmount } = hienThi();
    expect(await screen.findByRole("img", { name: MO_TA })).toHaveAttribute("src", expect.stringMatching(/^blob:/));
    await expectNoA11yViolations(container);

    const nut = screen.getByRole("button", { name: "Xem ảnh lớn" });
    await user.click(nut);
    const hopThoai = await screen.findByRole("dialog", { name: MO_TA });
    expect(hopThoai).toContainElement(document.activeElement as HTMLElement);
    await expectNoA11yViolations(document.body.querySelector('[role="dialog"]')!);
    await user.keyboard("{Escape}");
    await waitFor(() => expect(nut).toHaveFocus());

    unmount();
    expect(url.thuHoi).toHaveBeenCalledTimes(url.tao.mock.calls.length);
  });

  it("lỗi thì hiện Không tải được ảnh và Thử lại", async () => {
    layAnh.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "x" }));
    const { user, container } = hienThi();
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được ảnh");
    await expectNoA11yViolations(container);
    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByRole("img", { name: MO_TA })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Xem ảnh lớn" })).toHaveFocus();
  });
});
