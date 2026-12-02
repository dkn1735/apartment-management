import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { createQueryClient } from "@/lib/api/query-client";
import type { ThongBaoPhiTomTat, TongHopThongBaoPhi } from "@/lib/thong-bao-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { PhiCuaToiView } from "./phi-cua-toi-view";

const get = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));
const hoSoState = vi.hoisted(() => ({
  isPending: false,
  maCanHo: ["A-0101"] as string[],
}));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/phi-cua-toi",
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({
    isPending: hoSoState.isPending,
    data: hoSoState.isPending
      ? undefined
      : { hoTen: "Trần Cư Dân", vaiTro: ["CU_DAN"], phamVi: { maCanHo: hoSoState.maCanHo } },
  }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const TONG_HOP_MAU: TongHopThongBaoPhi = {
  soThongBao: 1,
  tongPhaiThu: 604000,
  tongDaThu: 300000,
  tongDuNo: 304000,
};

const DANH_SACH_MAU: PageResponse<ThongBaoPhiTomTat> = {
  items: [
    {
      maThongBaoPhi: "TBP00000002",
      maCanHo: "A-0101",
      maToaNha: "A",
      kyTinhPhi: "2026-04",
      tongTienPhaiThu: 604000,
      soTienDaThu: 300000,
      duNoConLai: 304000,
      hanThanhToan: "2026-05-15",
      trangThaiPhatHanh: "Đã phát hành",
      trangThaiThanhToan: "Nợ đọng",
      coGhiChu: false,
      tinhLuc: "2026-05-01T01:00:00Z",
      soNgayQuaHan: 12,
    },
  ],
  page: 1,
  size: 20,
  totalItems: 1,
  totalPages: 1,
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <PhiCuaToiView />
    </QueryClientProvider>,
  );
}

describe("PhiCuaToiView (spec 0025, AC-18, AC-20)", () => {
  beforeEach(() => {
    get.mockReset();
    push.mockReset();
    replace.mockReset();
    routerState.search = "";
    hoSoState.isPending = false;
    hoSoState.maCanHo = ["A-0101"];
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/resident/billing-notices/unpaid") return Promise.resolve({ tongDuNo: 0, thongBao: [] });
      if (url === "/api/v1/billing-notices/summary") return Promise.resolve(TONG_HOP_MAU);
      if (url === "/api/v1/billing-notices") return Promise.resolve(DANH_SACH_MAU);
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });
  });

  it("cư dân chưa có căn hộ hiện thông báo rỗng và không gọi API", async () => {
    hoSoState.maCanHo = [];
    const { container } = renderView();

    expect(await screen.findByText("Bạn chưa có căn hộ đang cư trú")).toBeInTheDocument();
    expect(get).not.toHaveBeenCalled();

    await expectNoA11yViolations(container);
  });

  it("cư dân có căn hộ nhưng chưa có thông báo hiện Chưa có thông báo phí nào", async () => {
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/resident/billing-notices/unpaid") return Promise.resolve({ tongDuNo: 0, thongBao: [] });
      if (url === "/api/v1/billing-notices/summary")
        return Promise.resolve({ soThongBao: 0, tongPhaiThu: 0, tongDaThu: 0, tongDuNo: 0 });
      if (url === "/api/v1/billing-notices")
        return Promise.resolve({ items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 });
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });

    renderView();
    expect(await screen.findByText("Chưa có thông báo phí nào")).toBeInTheDocument();
  });

  it("luôn gửi cuaToi=true, hiển thị Còn nợ, bảng 7 cột có link và nợ đọng có chữ", async () => {
    const { container } = renderView();

    expect(await screen.findByText(/Còn nợ 304\.000\s₫/)).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith(
      "/api/v1/billing-notices",
      expect.objectContaining({
        params: { query: expect.objectContaining({ cuaToi: "true" }) },
      }),
    );
    expect(get).toHaveBeenCalledWith(
      "/api/v1/billing-notices/summary",
      expect.objectContaining({
        params: { query: expect.objectContaining({ cuaToi: "true" }) },
      }),
    );

    const bang = screen.getByRole("table", { name: "Danh sách thông báo phí của tôi" });
    for (const cot of ["Căn hộ", "Kỳ", "Tổng tiền", "Đã thu", "Dư nợ", "Hạn thanh toán", "Thanh toán"]) {
      expect(within(bang).getByRole("columnheader", { name: new RegExp(cot) })).toBeInTheDocument();
    }

    expect(within(bang).getByRole("link", { name: "A-0101" })).toHaveAttribute("href", "/phi-cua-toi/TBP00000002");
    expect(within(bang).getByRole("link", { name: "04/2026" })).toHaveAttribute("href", "/phi-cua-toi/TBP00000002");
    expect(within(bang).getByText("Nợ đọng · quá 12 ngày")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Kỳ tính phí"), { target: { value: "2026-04" } });
    expect(push).toHaveBeenCalledWith("/phi-cua-toi?ky=2026-04", { scroll: false });

    await expectNoA11yViolations(container);
  });

  it("lỗi 400 gắn với ô lọc tương ứng qua aria-describedby", async () => {
    routerState.search = "trangThaiThanhToan=Sai";
    const err400 = new ApiError({
      status: 400,
      errorCode: "VALIDATION_FAILED",
      message: "Dữ liệu không hợp lệ",
      errors: [{ field: "trangThaiThanhToan", message: "Trạng thái thanh toán không hợp lệ" }],
    });
    get.mockImplementation(() => Promise.reject(err400));

    renderView();

    expect(await screen.findByText("Trạng thái thanh toán không hợp lệ")).toBeInTheDocument();
    const selectTrigger = screen.getByLabelText("Trạng thái thanh toán");
    expect(selectTrigger).toHaveAttribute("aria-invalid", "true");
    const descId = selectTrigger.getAttribute("aria-describedby");
    expect(descId).toBeTruthy();
    expect(document.getElementById(descId!)).toHaveTextContent("Trạng thái thanh toán không hợp lệ");
  });

  it("mở trực tiếp URL có kỳ sai định dạng báo lỗi ô kỳ, không gọi API danh sách và không treo skeleton", async () => {
    routerState.search = "ky=abc";
    const { container } = renderView();

    const kyInput = screen.getByLabelText("Kỳ tính phí");
    expect(screen.getByText("Nhập kỳ dạng YYYY-MM, ví dụ 2026-11")).toBeInTheDocument();
    expect(kyInput).toHaveAttribute("aria-invalid", "true");
    expect(get).not.toHaveBeenCalledWith("/api/v1/billing-notices", expect.anything());
    expect(get).not.toHaveBeenCalledWith("/api/v1/billing-notices/summary", expect.anything());
    expect(screen.queryByText("Đang tải số tổng")).not.toBeInTheDocument();
    expect(screen.queryByText("Đang tải")).not.toBeInTheDocument();
    await waitFor(() => expect(container.querySelector('[aria-busy="true"]')).toBeNull());
  });
});
