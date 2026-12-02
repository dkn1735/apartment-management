import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { ChuanBiLapPhieu, PhieuThu } from "@/lib/doi-soat";
import { expectNoA11yViolations } from "@/test/axe";
import { LapPhieuView } from "./lap-phieu-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const searchParamsState = vi.hoisted(() => ({
  current: new URLSearchParams("maCanHo=A-0101&maThongBaoPhi=TBP00000001"),
}));

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParamsState.current,
  useRouter: () => ({ push }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

const CHUAN_BI_MAU: ChuanBiLapPhieu = {
  maCanHo: "A-0101",
  nguoiNop: [{ maCuDan: "CD00000001", hoTen: "Nguyễn Văn A" }],
  thongBao: [
    {
      maThongBaoPhi: "TBP00000001",
      kyTinhPhi: "2026-10",
      hanThanhToan: "2026-11-15",
      duNoConLai: 500000,
      soDangCho: 100000,
      coTheThu: 400000,
      trangThaiThanhToan: "Đã thanh toán một phần",
    },
    {
      maThongBaoPhi: "TBP00000002",
      kyTinhPhi: "2026-11",
      hanThanhToan: "2026-12-15",
      duNoConLai: 200000,
      soDangCho: 200000,
      coTheThu: 0,
      trangThaiThanhToan: "Chưa thanh toán",
    },
  ],
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <LapPhieuView />
    </QueryClientProvider>,
  );
}

describe("LapPhieuView (spec 0027, AC-22, AC-24)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchParamsState.current = new URLSearchParams("maCanHo=A-0101&maThongBaoPhi=TBP00000001");
  });

  it("tự tải căn hộ từ URL, chọn sẵn kỳ và khóa dòng có thể thu bằng 0, đạt a11y", async () => {
    get.mockResolvedValueOnce(CHUAN_BI_MAU);
    const { container } = renderView();

    await waitFor(() => expect(screen.getByText("TBP00000001")).toBeInTheDocument());
    expect(screen.getByRole("checkbox", { name: /Chọn kỳ 10\/2026/i })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: /Chọn kỳ 11\/2026/i })).toBeDisabled();
    expect(screen.getByLabelText(/Số tiền thu kỳ 11\/2026/i)).toBeDisabled();

    await expectNoA11yViolations(container);
  });

  it("gắn lỗi dong[0].soTien vào đúng ô số tiền và giữ nguyên khoaYeuCau qua lần bấm lưu lại", async () => {
    get.mockResolvedValueOnce(CHUAN_BI_MAU);
    post.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        errorCode: "THANHTOAN_VUOT_DU_NO",
        message: "Số tiền vượt quá dư nợ còn có thể thu",
        errors: [{ field: "dong[0].soTien", message: "Số tiền vượt quá dư nợ còn có thể thu (300000 đ)" }],
      }),
    );
    const phieuThanhCong: PhieuThu = {
      soPhieu: "PT00000010",
      maCanHo: "A-0101",
      maToaNha: "A",
      maCuDan: "CD00000001",
      hoTenNguoiNop: "Nguyễn Văn A",
      maKeToanThu: "KT00000001",
      hoTenKeToanThu: "Lê Kế Toán",
      thuLuc: "2026-12-02T10:00:00Z",
      tongTien: 400000,
      dong: [],
    };
    post.mockResolvedValueOnce(phieuThanhCong);

    const user = userEvent.setup();
    renderView();
    await waitFor(() => expect(screen.getByText("TBP00000001")).toBeInTheDocument());

    await user.click(screen.getByRole("button", { name: "Lưu phiếu thu" }));
    expect(await screen.findByText(/Số tiền vượt quá dư nợ còn có thể thu \(300000 đ\)/i)).toBeInTheDocument();
    const input = screen.getByLabelText(/Số tiền thu kỳ 10\/2026/i);
    expect(input).toHaveAttribute("aria-invalid", "true");

    await user.click(screen.getByRole("button", { name: "Lưu phiếu thu" }));
    await waitFor(() => expect(push).toHaveBeenCalledWith("/doi-soat/phieu/PT00000010"));

    const khoa1 = post.mock.calls[0][1].body.khoaYeuCau;
    const khoa2 = post.mock.calls[1][1].body.khoaYeuCau;
    expect(khoa1).toBeTruthy();
    expect(khoa2).toBe(khoa1);
  });
});
