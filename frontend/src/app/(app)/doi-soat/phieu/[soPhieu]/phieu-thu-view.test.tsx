import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { PhieuThu } from "@/lib/doi-soat";
import { expectNoA11yViolations } from "@/test/axe";
import { PhieuThuView } from "./phieu-thu-view";

const get = vi.hoisted(() => vi.fn());
const paramsState = vi.hoisted(() => ({ soPhieu: "PT00000001" }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ soPhieu: paramsState.soPhieu }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const PHIEU_MAU: PhieuThu = {
  soPhieu: "PT00000001",
  maCanHo: "A-0101",
  maToaNha: "A",
  maCuDan: "CD00000001",
  hoTenNguoiNop: "Nguyễn Văn A",
  maKeToanThu: "KT00000001",
  hoTenKeToanThu: "Lê Kế Toán",
  thuLuc: "2026-12-02T03:00:00Z",
  tongTien: 500000,
  dong: [
    {
      maGiaoDich: "GD00000001",
      maThongBaoPhi: "TBP00000001",
      kyTinhPhi: "2026-11",
      soTien: 500000,
      trangThaiGiaoDich: "Đang xác minh",
      ketQuaDoiSoat: "Khớp",
      lyDoHuy: null,
    },
  ],
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <PhieuThuView />
    </QueryClientProvider>,
  );
}

describe("PhieuThuView (spec 0027, AC-23)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    paramsState.soPhieu = "PT00000001";
  });

  it("hiện thông tin phiếu thu, nút In phiếu gọi window.print() và đạt chuẩn a11y", async () => {
    get.mockResolvedValueOnce(PHIEU_MAU);
    const printSpy = vi.spyOn(window, "print").mockImplementation(() => {});
    const user = userEvent.setup();
    const { container } = renderView();

    await waitFor(() => expect(screen.getByRole("heading", { name: "Phiếu thu PT00000001" })).toBeInTheDocument());
    expect(screen.getByText("TBP00000001")).toBeInTheDocument();
    expect(screen.getByText("Nguyễn Văn A (CD00000001)")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /In phiếu/i }));
    expect(printSpy).toHaveBeenCalledTimes(1);

    await expectNoA11yViolations(container);
    printSpy.mockRestore();
  });

  it("hiện ErrorState khi không tìm thấy phiếu thu (404)", async () => {
    get.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không tìm thấy" }));
    renderView();

    expect(await screen.findByRole("heading", { name: "Không tìm thấy phiếu thu" })).toBeInTheDocument();
  });
});
