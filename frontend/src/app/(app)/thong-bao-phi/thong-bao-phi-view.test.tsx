import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { createQueryClient } from "@/lib/api/query-client";
import type { ThongBaoPhiTomTat, TongHopThongBaoPhi } from "@/lib/thong-bao-phi";
import type { ToaNha } from "@/lib/toa-nha";
import { expectNoA11yViolations } from "@/test/axe";
import { ThongBaoPhiView } from "./thong-bao-phi-view";

const get = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));
const hoSoState = vi.hoisted(() => ({ vaiTro: ["KE_TOAN"] as string[] }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/thong-bao-phi",
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { hoTen: "Người dùng", vaiTro: hoSoState.vaiTro, phamVi: {} } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const TOA_NHA_MAU: PageResponse<ToaNha> = {
  items: [
    { maToaNha: "A", tenToaNha: "Tòa A", diaChiKhuVuc: "1 Đại Cồ Việt", soTang: 10, soCanHo: 50 },
    { maToaNha: "B", tenToaNha: "Tòa B", diaChiKhuVuc: "2 Đại Cồ Việt", soTang: 12, soCanHo: 60 },
  ],
  page: 1,
  size: 100,
  totalItems: 2,
  totalPages: 1,
};

const TONG_HOP_MAU: TongHopThongBaoPhi = {
  soThongBao: 2,
  tongPhaiThu: 1208000,
  tongDaThu: 300000,
  tongDuNo: 908000,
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
    {
      maThongBaoPhi: "TBP00000004",
      maCanHo: "A-0201",
      maToaNha: "A",
      kyTinhPhi: "2026-04",
      tongTienPhaiThu: 604000,
      soTienDaThu: 0,
      duNoConLai: 604000,
      hanThanhToan: "2026-05-15",
      trangThaiPhatHanh: "Bản nháp",
      trangThaiThanhToan: "Chưa thanh toán",
      coGhiChu: true,
      tinhLuc: "2026-05-01T01:00:00Z",
      soNgayQuaHan: null,
    },
  ],
  page: 1,
  size: 20,
  totalItems: 2,
  totalPages: 1,
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <ThongBaoPhiView />
    </QueryClientProvider>,
  );
}

describe("ThongBaoPhiView (spec 0025, AC-15, AC-20)", () => {
  beforeEach(() => {
    get.mockReset();
    push.mockReset();
    replace.mockReset();
    routerState.search = "";
    hoSoState.vaiTro = ["KE_TOAN"];
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/buildings") return Promise.resolve(TOA_NHA_MAU);
      if (url === "/api/v1/billing-notices/summary") return Promise.resolve(TONG_HOP_MAU);
      if (url === "/api/v1/billing-notices") return Promise.resolve(DANH_SACH_MAU);
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });
  });

  it("BQT không gọi calculate/check, không thấy nút Tính phí kỳ; hiển thị số tổng, bảng và nợ đọng có chữ", async () => {
    hoSoState.vaiTro = ["BAN_QUAN_TRI"];
    const { container } = renderView();

    expect(
      await screen.findByText(/2 thông báo · Phải thu 1\.208\.000\s₫ · Đã thu 300\.000\s₫ · Dư nợ 908\.000\s₫/),
    ).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Tính phí kỳ/ })).not.toBeInTheDocument();
    expect(get).not.toHaveBeenCalledWith("/api/v1/billing-notices/calculate/check", expect.anything());

    const bang = screen.getByRole("table", { name: "Danh sách thông báo phí" });
    for (const cot of [
      "Mã",
      "Căn hộ",
      "Tòa",
      "Kỳ",
      "Tổng tiền",
      "Đã thu",
      "Dư nợ",
      "Hạn thanh toán",
      "Phát hành",
      "Thanh toán",
      "Ghi chú",
    ]) {
      expect(within(bang).getByRole("columnheader", { name: new RegExp(cot) })).toBeInTheDocument();
    }

    expect(screen.getByRole("link", { name: "TBP00000002" })).toHaveAttribute("href", "/thong-bao-phi/TBP00000002");
    expect(screen.getByText("Nợ đọng · quá 12 ngày")).toBeInTheDocument();
    expect(screen.getByText("Có ghi chú")).toBeInTheDocument();

    // Không gửi sort khi URL không có sort
    expect(get).toHaveBeenCalledWith(
      "/api/v1/billing-notices",
      expect.objectContaining({
        params: {
          query: expect.objectContaining({ sort: undefined }),
        },
      }),
    );

    await expectNoA11yViolations(container);
  });

  it("Kế toán thấy nút link Tính phí kỳ tới /thong-bao-phi/tinh-phi", async () => {
    renderView();
    const link = await screen.findByRole("link", { name: /Tính phí kỳ/ });
    expect(link).toHaveAttribute("href", "/thong-bao-phi/tinh-phi");
  });

  it("bộ lọc ghi lên URL và ô tìm mã căn debounce 300 ms", async () => {
    renderView();
    await screen.findByText("TBP00000002");

    fireEvent.change(screen.getByLabelText("Kỳ tính phí"), { target: { value: "2026-04" } });
    expect(push).toHaveBeenCalledWith("/thong-bao-phi?ky=2026-04", { scroll: false });

    const qInput = screen.getByLabelText("Tìm mã căn");
    fireEvent.change(qInput, { target: { value: "A-01" } });
    expect(push).not.toHaveBeenCalledWith("/thong-bao-phi?q=A-01", expect.anything());

    await waitFor(
      () => {
        expect(push).toHaveBeenCalledWith(expect.stringContaining("q=A-01"), { scroll: false });
      },
      { timeout: 1000 },
    );
  });

  it("sắp xếp theo Dư nợ cập nhật URL sort", async () => {
    const user = userEvent.setup();
    renderView();
    await screen.findByText("TBP00000002");

    await user.click(screen.getByRole("button", { name: /Dư nợ/ }));
    expect(replace).toHaveBeenCalledWith("/thong-bao-phi?sort=duNoConLai%2Casc", { scroll: false });
  });

  it("lỗi 400 gắn với ô lọc qua aria-describedby và hiện trạng thái rỗng khi không có kết quả", async () => {
    routerState.search = "q=123456789012345678901";
    const err400 = new ApiError({
      status: 400,
      errorCode: "VALIDATION_FAILED",
      message: "Dữ liệu không hợp lệ",
      errors: [{ field: "q", message: "Từ khóa mã căn tối đa 20 ký tự" }],
    });
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/buildings") return Promise.resolve(TOA_NHA_MAU);
      if (url === "/api/v1/billing-notices/summary") return Promise.reject(err400);
      if (url === "/api/v1/billing-notices") return Promise.reject(err400);
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });

    renderView();

    const qInput = screen.getByLabelText("Tìm mã căn");
    expect(await screen.findByText("Từ khóa mã căn tối đa 20 ký tự")).toBeInTheDocument();
    expect(qInput).toHaveAttribute("aria-invalid", "true");
    const descId = qInput.getAttribute("aria-describedby");
    expect(descId).toBeTruthy();
    expect(document.getElementById(descId!)).toHaveTextContent("Từ khóa mã căn tối đa 20 ký tự");

    // Trạng thái rỗng
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/buildings") return Promise.resolve(TOA_NHA_MAU);
      if (url === "/api/v1/billing-notices/summary")
        return Promise.resolve({ soThongBao: 0, tongPhaiThu: 0, tongDaThu: 0, tongDuNo: 0 });
      if (url === "/api/v1/billing-notices")
        return Promise.resolve({ items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 });
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });
    routerState.search = "";
    renderView();
    expect(await screen.findByText("Không có thông báo phí phù hợp")).toBeInTheDocument();
  });

  it("mở trực tiếp URL có kỳ sai định dạng báo lỗi ô kỳ, không gọi API và không treo skeleton", async () => {
    routerState.search = "ky=abc";
    const { container } = renderView();

    const kyInput = screen.getByLabelText("Kỳ tính phí");
    expect(screen.getByText("Nhập kỳ dạng YYYY-MM, ví dụ 2026-11")).toBeInTheDocument();
    expect(kyInput).toHaveAttribute("aria-invalid", "true");
    expect(get).not.toHaveBeenCalledWith("/api/v1/billing-notices", expect.anything());
    expect(get).not.toHaveBeenCalledWith("/api/v1/billing-notices/summary", expect.anything());
    expect(screen.queryByText("Đang tải số tổng")).not.toBeInTheDocument();
    expect(screen.queryByText("Đang tải")).not.toBeInTheDocument();
    expect(container.querySelector('[aria-busy="true"]')).toBeNull();
  });
});
