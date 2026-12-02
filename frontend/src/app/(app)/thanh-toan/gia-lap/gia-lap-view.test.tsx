import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TrangThaiYeuCau } from "@/lib/thanh-toan-truc-tuyen";
import { expectNoA11yViolations } from "@/test/axe";
import { GiaLapView } from "./gia-lap-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const searchParamsState = vi.hoisted(() => ({ current: new URLSearchParams("maYeuCau=TT00000001") }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParamsState.current,
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

const YEU_CAU_MAU: TrangThaiYeuCau = {
  maYeuCau: "TT00000001",
  maThongBaoPhi: "TBP00000001",
  kyTinhPhi: "2026-04",
  maCanHo: "A-0101",
  soTien: 204000,
  taoLuc: "2026-12-03T01:00:00Z",
  hetHanLuc: "2026-12-03T01:15:00Z",
  trangThai: "Chờ thanh toán",
  maGiaoDich: null,
  trangThaiGiaoDich: null,
  coBienNhan: false,
};

function renderView(onChuyenHuong = vi.fn()) {
  const queryClient = createQueryClient();
  return {
    onChuyenHuong,
    ...render(
      <QueryClientProvider client={queryClient}>
        <GiaLapView onChuyenHuong={onChuyenHuong} />
      </QueryClientProvider>,
    ),
  };
}

describe("GiaLapView (spec 0028, AC-21, AC-23)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchParamsState.current = new URLSearchParams("maYeuCau=TT00000001");
  });

  it("hiện nhãn giả lập, thông tin yêu cầu và gửi kết quả thành công rồi chuyển hướng", async () => {
    get.mockResolvedValue(YEU_CAU_MAU);
    post.mockResolvedValue({
      rspCode: "00",
      urlQuayVe: "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT00000001&vnp_ResponseCode=00",
    });

    const { container, onChuyenHuong } = renderView();
    const user = userEvent.setup();

    expect(await screen.findByText("Cổng thanh toán giả lập (không trừ tiền thật)")).toBeInTheDocument();
    expect(screen.getByText("TT00000001")).toBeInTheDocument();
    expect(screen.getByText("04/2026")).toBeInTheDocument();
    expect(screen.getByText(/204\.000\s₫/)).toBeInTheDocument();

    await expectNoA11yViolations(container);

    await user.click(screen.getByRole("button", { name: "Thanh toán thành công" }));
    expect(post).toHaveBeenCalledWith("/api/v1/payments/simulator/{maYeuCau}", {
      params: { path: { maYeuCau: "TT00000001" } },
      body: { ketQua: "THANH_CONG" },
    });
    await waitFor(() =>
      expect(onChuyenHuong).toHaveBeenCalledWith(
        "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT00000001&vnp_ResponseCode=00",
      ),
    );
  });

  it("bấm Thanh toán thất bại gửi THAT_BAI", async () => {
    get.mockResolvedValue(YEU_CAU_MAU);
    post.mockResolvedValue({
      rspCode: "00",
      urlQuayVe: "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT00000001&vnp_ResponseCode=24",
    });

    const { onChuyenHuong } = renderView();
    const user = userEvent.setup();

    const nutThatBai = await screen.findByRole("button", { name: "Thanh toán thất bại" });
    await user.click(nutThatBai);

    expect(post).toHaveBeenCalledWith("/api/v1/payments/simulator/{maYeuCau}", {
      params: { path: { maYeuCau: "TT00000001" } },
      body: { ketQua: "THAT_BAI" },
    });
    await waitFor(() =>
      expect(onChuyenHuong).toHaveBeenCalledWith(
        "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=TT00000001&vnp_ResponseCode=24",
      ),
    );
  });

  it("thiếu maYeuCau hoặc 404 hiện Không tìm thấy yêu cầu thanh toán", async () => {
    searchParamsState.current = new URLSearchParams();
    renderView();
    expect(screen.getByRole("heading", { name: "Không tìm thấy yêu cầu thanh toán" })).toBeInTheDocument();
    expect(get).not.toHaveBeenCalled();

    searchParamsState.current = new URLSearchParams("maYeuCau=TT99999999");
    get.mockRejectedValue(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không thấy", errors: [] }));
    renderView();
    expect(await screen.findByRole("heading", { name: "Không tìm thấy yêu cầu thanh toán" })).toBeInTheDocument();
  });
});
