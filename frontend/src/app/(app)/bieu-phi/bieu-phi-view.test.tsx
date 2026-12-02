import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { DanhMucBieuPhiResponse, PhienBanBieuPhiResponse } from "@/lib/bieu-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { BieuPhiView } from "./bieu-phi-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));
const hoSoState = vi.hoisted(() => ({ vaiTro: ["KE_TOAN"] as string[] }));
const notifySuccess = vi.hoisted(() => vi.fn());
const notifyError = vi.hoisted(() => vi.fn());

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/bieu-phi",
}));

vi.mock("@/lib/auth/use-ho-so", () => ({
  useHoSo: () => ({ data: { vaiTro: hoSoState.vaiTro } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", () => ({
  notifySuccess,
  notifyError,
}));

function phienBan(partial: Partial<PhienBanBieuPhiResponse>): PhienBanBieuPhiResponse {
  return {
    maBieuPhi: "BP00000001",
    khoan: "PHI_QUAN_LY",
    tenBieuPhi: "Phí quản lý",
    donViTinh: "m²",
    thangHieuLuc: "2026-01",
    ngayHieuLuc: "2026-01-01",
    donGia: 8000,
    bacGia: [],
    canCu: "Dữ liệu mẫu",
    trangThai: "Đang áp dụng",
    banHanhLuc: "2025-12-20T02:00:00Z",
    coTheHuy: false,
    maKeToanBanHanh: "KT00000001",
    hoTenNguoiBanHanh: "Nguyễn Kế Toán",
    lyDoHuy: null,
    huyLuc: null,
    hoTenNguoiHuy: null,
    ...partial,
  };
}

const DANH_MUC_MAU: DanhMucBieuPhiResponse = {
  ngayTraCuu: "2026-12-02",
  thangHienTai: "2026-12",
  khoan: [
    {
      khoan: "PHI_QUAN_LY",
      loaiDichVu: "Phí quản lý",
      tenKhoan: "Phí quản lý",
      donViTinh: "m²",
      kieuGia: "DON_GIA",
      dangApDung: phienBan({ maBieuPhi: "BP00000001", donGia: 8000, coTheHuy: false }),
      sapApDung: [
        phienBan({
          maBieuPhi: "BP00000008",
          thangHieuLuc: "2027-01",
          ngayHieuLuc: "2027-01-01",
          donGia: 9000,
          trangThai: "Sắp áp dụng",
          coTheHuy: true,
        }),
      ],
    },
    {
      khoan: "GUI_XE_O_TO",
      loaiDichVu: "Gửi xe",
      loaiPhuongTien: "Ô tô",
      tenKhoan: "Phí gửi xe ô tô",
      donViTinh: "xe",
      kieuGia: "DON_GIA",
      dangApDung: phienBan({
        maBieuPhi: "BP00000002",
        khoan: "GUI_XE_O_TO",
        tenBieuPhi: "Phí gửi xe ô tô",
        donViTinh: "xe",
        donGia: 1200000,
      }),
      sapApDung: [],
    },
    {
      khoan: "GUI_XE_MAY",
      loaiDichVu: "Gửi xe",
      loaiPhuongTien: "Xe máy",
      tenKhoan: "Phí gửi xe máy",
      donViTinh: "xe",
      kieuGia: "DON_GIA",
      dangApDung: phienBan({
        maBieuPhi: "BP00000003",
        khoan: "GUI_XE_MAY",
        tenBieuPhi: "Phí gửi xe máy",
        donViTinh: "xe",
        donGia: 100000,
      }),
      sapApDung: [],
    },
    {
      khoan: "GUI_XE_MAY_DIEN",
      loaiDichVu: "Gửi xe",
      loaiPhuongTien: "Xe máy điện",
      tenKhoan: "Phí gửi xe máy điện",
      donViTinh: "xe",
      kieuGia: "DON_GIA",
      dangApDung: null,
      sapApDung: [],
    },
    {
      khoan: "GUI_XE_DAP",
      loaiDichVu: "Gửi xe",
      loaiPhuongTien: "Xe đạp",
      tenKhoan: "Phí gửi xe đạp",
      donViTinh: "xe",
      kieuGia: "DON_GIA",
      dangApDung: phienBan({
        maBieuPhi: "BP00000005",
        khoan: "GUI_XE_DAP",
        tenBieuPhi: "Phí gửi xe đạp",
        donViTinh: "xe",
        donGia: 0,
      }),
      sapApDung: [],
    },
    {
      khoan: "DIEN",
      loaiDichVu: "Điện",
      tenKhoan: "Điện sinh hoạt",
      donViTinh: "kWh",
      kieuGia: "BAC_GIA",
      dangApDung: phienBan({
        maBieuPhi: "BP00000006",
        khoan: "DIEN",
        tenBieuPhi: "Điện sinh hoạt",
        donViTinh: "kWh",
        donGia: null,
        bacGia: [
          { thuTu: 1, tuMuc: 0, denMuc: 50, donGia: 1900 },
          { thuTu: 2, tuMuc: 50, denMuc: null, donGia: 2500 },
        ],
      }),
      sapApDung: [],
    },
    {
      khoan: "NUOC",
      loaiDichVu: "Nước",
      tenKhoan: "Nước sinh hoạt",
      donViTinh: "m³",
      kieuGia: "BAC_GIA",
      dangApDung: phienBan({
        maBieuPhi: "BP00000007",
        khoan: "NUOC",
        tenBieuPhi: "Nước sinh hoạt",
        donViTinh: "m³",
        donGia: null,
        bacGia: [{ thuTu: 1, tuMuc: 0, denMuc: null, donGia: 12000 }],
      }),
      sapApDung: [],
    },
  ],
};

function renderView() {
  const client = createQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <BieuPhiView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  routerState.search = "";
  hoSoState.vaiTro = ["KE_TOAN"];
  get.mockImplementation((path: string) => {
    if (path === "/api/v1/service-tariffs") return Promise.resolve(DANH_MUC_MAU);
    return Promise.resolve({
      items: [
        phienBan({
          maBieuPhi: "BP00000009",
          khoan: "GUI_XE_MAY",
          tenBieuPhi: "Phí gửi xe máy",
          thangHieuLuc: "2027-02",
          donGia: 120000,
          trangThai: "Đã hủy",
          lyDoHuy: "Nhập nhầm tháng",
          huyLuc: "2026-11-25T03:00:00Z",
          hoTenNguoiHuy: "Nguyễn Kế Toán",
          coTheHuy: false,
        }),
      ],
      page: 1,
      size: 20,
      totalItems: 1,
      totalPages: 1,
    });
  });
});

describe("BieuPhiView (spec 0023, AC-13, AC-14)", () => {
  it("hiển thị đủ ba nhóm, bảng bậc, Mọi mức, Trở lên và Chưa cấu hình cho Kế toán", async () => {
    const { container } = renderView();

    expect(await screen.findByText("8.000 đ/m²/tháng")).toBeInTheDocument();
    expect(screen.getByText("1.200.000 đ/xe/tháng")).toBeInTheDocument();
    expect(screen.getByText("Chưa cấu hình")).toBeInTheDocument();
    expect(screen.getByText("Khoản này chưa có giá, kỳ tính phí sẽ thiếu khoản này")).toBeInTheDocument();
    expect(screen.getByText("Trở lên")).toBeInTheDocument();
    expect(screen.getByText("Mọi mức")).toBeInTheDocument();

    expect(screen.getByRole("link", { name: "Ban hành biểu phí" })).toHaveAttribute("href", "/bieu-phi/ban-hanh");
    expect(screen.getByRole("link", { name: "Đổi giá Phí quản lý" })).toHaveAttribute(
      "href",
      "/bieu-phi/ban-hanh?khoan=PHI_QUAN_LY",
    );
    expect(screen.getByRole("tab", { name: "Lịch sử ban hành" })).toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: /^Hủy/ })).toHaveLength(1);

    await expectNoA11yViolations(container);
  });

  it("BQL thấy tab lịch sử nhưng không thấy nút ban hành, Đổi giá hay Hủy", async () => {
    hoSoState.vaiTro = ["BAN_QUAN_LY"];
    renderView();

    expect(await screen.findByText("8.000 đ/m²/tháng")).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "Lịch sử ban hành" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Ban hành biểu phí" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Đổi giá/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Hủy/ })).not.toBeInTheDocument();
    expect(screen.queryByText("Khoản này chưa có giá, kỳ tính phí sẽ thiếu khoản này")).not.toBeInTheDocument();
  });

  it.each([["CU_DAN"], ["BAN_QUAN_TRI"]])(
    "%s chỉ thấy danh mục, không thấy tab lịch sử và các thao tác",
    async (vaiTro) => {
      hoSoState.vaiTro = [vaiTro];
      renderView();

      expect(await screen.findByText("8.000 đ/m²/tháng")).toBeInTheDocument();
      expect(screen.queryByRole("tab", { name: "Lịch sử ban hành" })).not.toBeInTheDocument();
      expect(screen.queryByRole("link", { name: "Ban hành biểu phí" })).not.toBeInTheDocument();
      expect(screen.queryByRole("link", { name: /Đổi giá/ })).not.toBeInTheDocument();
      expect(screen.queryByRole("button", { name: /^Hủy/ })).not.toBeInTheDocument();
    },
  );

  it("hủy phiên bản thành công gọi POST cancel và báo toast", async () => {
    const user = userEvent.setup();
    post.mockResolvedValueOnce(phienBan({ maBieuPhi: "BP00000008", trangThai: "Đã hủy", coTheHuy: false }));
    renderView();

    const nutHuy = await screen.findByRole("button", { name: /Hủy biểu phí Phí quản lý/ });
    await user.click(nutHuy);

    const dialog = await screen.findByRole("dialog");
    await user.type(within(dialog).getByLabelText(/Lý do hủy/), "Nhập nhầm giá");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận hủy" }));

    await waitFor(() => {
      expect(post).toHaveBeenCalledWith("/api/v1/service-tariffs/{tariffId}/cancel", {
        params: { path: { tariffId: "BP00000008" } },
        body: { lyDo: "Nhập nhầm giá" },
      });
    });
    expect(notifySuccess).toHaveBeenCalledWith("Đã hủy biểu phí dịch vụ");
  });

  it("hộp thoại hủy nhận 409 BIEUPHI_DA_HUY thì đóng, báo toast và tải lại", async () => {
    const user = userEvent.setup();
    post.mockRejectedValueOnce(new ApiError({ status: 409, errorCode: "BIEUPHI_DA_HUY", message: "raw" }));
    renderView();

    await user.click(await screen.findByRole("button", { name: /Hủy biểu phí Phí quản lý/ }));
    const dialog = await screen.findByRole("dialog");
    await user.type(within(dialog).getByLabelText(/Lý do hủy/), "Hủy nhầm");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận hủy" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(notifyError).toHaveBeenCalled();
  });

  it("mở tab lịch sử khi URL có tab=lich-su và hiển thị bản đã hủy", async () => {
    routerState.search = "tab=lich-su";
    renderView();

    expect(await screen.findByText("Nhập nhầm tháng")).toBeInTheDocument();
    expect(screen.getByText("Đã hủy")).toBeInTheDocument();
    expect(screen.getByText(/25\/11\/2026 10:00/)).toBeInTheDocument();
  });

  it("đổi số dòng mỗi trang trên tab lịch sử vẫn giữ tham số size trên URL", async () => {
    const user = userEvent.setup();
    routerState.search = "tab=lich-su";
    renderView();

    expect(await screen.findByText("Nhập nhầm tháng")).toBeInTheDocument();

    await user.click(screen.getByRole("combobox", { name: "Số dòng mỗi trang" }));
    await user.click(await screen.findByRole("option", { name: "10" }));

    expect(replace).toHaveBeenCalled();
    const lastUrl = replace.mock.calls.at(-1)?.[0] as string;
    const params = new URLSearchParams(lastUrl.split("?")[1] ?? "");
    expect(params.get("tab")).toBe("lich-su");
    expect(params.get("size")).toBe("10");
  });

  it("lỗi tải danh mục hiện QueryErrorState có nút Thử lại", async () => {
    get.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "raw" }));
    renderView();

    expect(await screen.findByText("Không tải được danh mục biểu phí", {}, { timeout: 3000 })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });
});
