import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { PhiCanTra, YeuCauThanhToan } from "@/lib/thanh-toan-truc-tuyen";
import { expectNoA11yViolations } from "@/test/axe";
import { KhoiCanThanhToan } from "./khoi-can-thanh-toan";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

const PHI_CAN_TRA_MAU: PhiCanTra = {
  tongDuNo: 900000,
  thongBao: [
    {
      maThongBaoPhi: "TBP00000001",
      maCanHo: "A-0101",
      kyTinhPhi: "2026-04",
      hanThanhToan: "2026-05-15",
      tongTienPhaiThu: 604000,
      soTienDaThu: 300000,
      duNoConLai: 304000,
      soGiaoDichCho: 0,
      coTheTra: 304000,
      trangThaiThanhToan: "Nợ đọng",
      yeuCauDangMo: null,
    },
    {
      maThongBaoPhi: "TBP00000002",
      maCanHo: "A-0101",
      kyTinhPhi: "2026-05",
      hanThanhToan: "2026-06-15",
      tongTienPhaiThu: 400000,
      soTienDaThu: 0,
      duNoConLai: 400000,
      soGiaoDichCho: 0,
      coTheTra: 400000,
      trangThaiThanhToan: "Chưa thanh toán",
      yeuCauDangMo: {
        maYeuCau: "TT00000001",
        soTien: 400000,
        hetHanLuc: "2026-06-01T10:15:00Z",
        urlThanhToan: "/thanh-toan/gia-lap?maYeuCau=TT00000001",
      },
    },
    {
      maThongBaoPhi: "TBP00000003",
      maCanHo: "A-0101",
      kyTinhPhi: "2026-06",
      hanThanhToan: "2026-07-15",
      tongTienPhaiThu: 196000,
      soTienDaThu: 0,
      duNoConLai: 196000,
      soGiaoDichCho: 196000,
      coTheTra: 0,
      trangThaiThanhToan: "Chưa thanh toán",
      yeuCauDangMo: null,
    },
  ],
};

function renderKhoi(onChuyenHuong = vi.fn()) {
  const queryClient = createQueryClient();
  return {
    onChuyenHuong,
    ...render(
      <QueryClientProvider client={queryClient}>
        <KhoiCanThanhToan enabled={true} onChuyenHuong={onChuyenHuong} />
      </QueryClientProvider>,
    ),
  };
}

describe("KhoiCanThanhToan (spec 0028, AC-19, AC-23)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("ẩn hoàn toàn khi danh sách thông báo cần trả rỗng", async () => {
    get.mockResolvedValue({ tongDuNo: 0, thongBao: [] });
    const { container } = renderKhoi();

    await waitFor(() => expect(container).toBeEmptyDOMElement());
    expect(screen.queryByRole("heading", { name: "Cần thanh toán" })).not.toBeInTheDocument();
  });

  it("hiển thị đủ 3 trạng thái nút và đạt chuẩn a11y", async () => {
    get.mockResolvedValue(PHI_CAN_TRA_MAU);
    const { container } = renderKhoi();

    expect(await screen.findByRole("heading", { name: "Cần thanh toán" })).toBeInTheDocument();
    const bang = screen.getByRole("table", { name: "Danh sách các kỳ phí cần thanh toán" });

    expect(within(bang).getByRole("button", { name: /Thanh toán 304\.000\s₫/ })).toBeInTheDocument();
    expect(within(bang).getByRole("button", { name: "Tiếp tục thanh toán" })).toBeInTheDocument();
    expect(within(bang).getByText("Đang chờ xác minh")).toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("bấm Thanh toán gọi create-intent và chuyển hướng sang urlThanhToan, khóa nút trong lúc chờ", async () => {
    get.mockResolvedValue(PHI_CAN_TRA_MAU);
    let resolvePost!: (v: YeuCauThanhToan) => void;
    post.mockImplementation(
      () =>
        new Promise<YeuCauThanhToan>((resolve) => {
          resolvePost = resolve;
        }),
    );

    const { onChuyenHuong } = renderKhoi();
    const user = userEvent.setup();

    const nutThanhToan = await screen.findByRole("button", { name: /Thanh toán 304\.000\s₫/ });
    const nutTiepTuc = screen.getByRole("button", { name: "Tiếp tục thanh toán" });

    await user.click(nutThanhToan);

    expect(post).toHaveBeenCalledWith("/api/v1/payments/create-intent", {
      body: { maThongBaoPhi: "TBP00000001" },
    });
    expect(nutThanhToan).toHaveAttribute("aria-busy", "true");
    expect(nutTiepTuc).toBeDisabled();

    resolvePost({
      maYeuCau: "TT00000002",
      maThongBaoPhi: "TBP00000001",
      kyTinhPhi: "2026-04",
      soTien: 304000,
      taoLuc: "2026-12-03T01:00:00Z",
      hetHanLuc: "2026-12-03T01:15:00Z",
      urlThanhToan: "/thanh-toan/gia-lap?maYeuCau=TT00000002",
      trangThai: "Chờ thanh toán",
    });

    await waitFor(() => expect(onChuyenHuong).toHaveBeenCalledWith("/thanh-toan/gia-lap?maYeuCau=TT00000002"));
  });

  it("hiển thị thông báo lỗi THANHTOAN_KHONG_CON_NO khi create-intent trả 422", async () => {
    get.mockResolvedValue(PHI_CAN_TRA_MAU);
    post.mockRejectedValue(
      new ApiError({
        status: 422,
        errorCode: "THANHTOAN_KHONG_CON_NO",
        message: "Kỳ phí này không còn khoản nào cần thanh toán",
        errors: [],
      }),
    );

    renderKhoi();
    const user = userEvent.setup();
    const nutThanhToan = await screen.findByRole("button", { name: /Thanh toán 304\.000\s₫/ });
    await user.click(nutThanhToan);

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Kỳ phí này không còn khoản nào cần thanh toán.");
  });
});
