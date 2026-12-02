import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { DanhMucBieuPhiResponse } from "@/lib/bieu-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { BanHanhBieuPhiView } from "./ban-hanh-bieu-phi-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));
const notifySuccess = vi.hoisted(() => vi.fn());

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", () => ({
  notifySuccess,
}));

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
      dangApDung: {
        maBieuPhi: "BP00000001",
        khoan: "PHI_QUAN_LY",
        tenBieuPhi: "Phí quản lý",
        donViTinh: "m²",
        thangHieuLuc: "2026-01",
        ngayHieuLuc: "2026-01-01",
        donGia: 8000,
        bacGia: [],
        canCu: null,
        trangThai: "Đang áp dụng",
        banHanhLuc: "2025-12-20T02:00:00Z",
        coTheHuy: false,
      },
      sapApDung: [
        {
          maBieuPhi: "BP00000008",
          khoan: "PHI_QUAN_LY",
          tenBieuPhi: "Phí quản lý",
          donViTinh: "m²",
          thangHieuLuc: "2027-01",
          ngayHieuLuc: "2027-01-01",
          donGia: 9000,
          bacGia: [],
          canCu: null,
          trangThai: "Sắp áp dụng",
          banHanhLuc: "2026-11-20T02:00:00Z",
          coTheHuy: true,
        },
      ],
    },
    {
      khoan: "DIEN",
      loaiDichVu: "Điện",
      tenKhoan: "Điện sinh hoạt",
      donViTinh: "kWh",
      kieuGia: "BAC_GIA",
      dangApDung: {
        maBieuPhi: "BP00000006",
        khoan: "DIEN",
        tenBieuPhi: "Điện sinh hoạt",
        donViTinh: "kWh",
        thangHieuLuc: "2026-01",
        ngayHieuLuc: "2026-01-01",
        donGia: null,
        bacGia: [
          { thuTu: 1, tuMuc: 0, denMuc: 50, donGia: 1900 },
          { thuTu: 2, tuMuc: 50, denMuc: null, donGia: 2500 },
        ],
        canCu: null,
        trangThai: "Đang áp dụng",
        banHanhLuc: "2025-12-20T02:00:00Z",
        coTheHuy: false,
      },
      sapApDung: [],
    },
  ],
};

function renderView() {
  const client = createQueryClient();
  return render(
    <QueryClientProvider client={client}>
      <BanHanhBieuPhiView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  routerState.search = "";
  get.mockResolvedValue(DANH_MUC_MAU);
});

describe("BanHanhBieuPhiView (spec 0023, AC-15)", () => {
  it("lấy thangHienTai từ API cho min/max/mặc định và điền sẵn đơn giá từ bản mới nhất", async () => {
    const { container } = renderView();

    const thangInput = await screen.findByLabelText(/Tháng bắt đầu hiệu lực/);
    expect(thangInput).toHaveAttribute("min", "2026-12");
    expect(thangInput).toHaveAttribute("max", "2028-12");
    expect(thangInput).toHaveValue("2027-01");

    const donGiaInput = screen.getByLabelText(/Đơn giá/);
    expect(donGiaInput).toHaveValue("9000");

    await expectNoA11yViolations(container);
  });

  it("khi URL có ?khoan=DIEN thì mở trình nhập bậc đã điền sẵn và thêm bậc mới được", async () => {
    const user = userEvent.setup();
    routerState.search = "khoan=DIEN";
    renderView();

    expect(await screen.findByLabelText(/Ngưỡng trên bậc 1/)).toHaveValue("50");
    expect(screen.getByLabelText(/Đơn giá bậc 1/)).toHaveValue("1900");
    expect(screen.getByLabelText(/Đơn giá bậc 2/)).toHaveValue("2500");
    expect(screen.getByText("Trở lên")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Thêm bậc" }));
    expect(await screen.findByLabelText(/Ngưỡng trên bậc 2/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Đơn giá bậc 3/)).toBeInTheDocument();
  });

  it("gắn lỗi API bacGia[1].denMuc và 409 BIEUPHI_TRUNG_THANG vào đúng ô qua aria-describedby", async () => {
    const user = userEvent.setup();
    routerState.search = "khoan=DIEN";
    post.mockRejectedValueOnce(
      new ApiError({
        status: 400,
        errorCode: "VALIDATION_FAILED",
        message: "Dữ liệu không hợp lệ",
        errors: [{ field: "bacGia[1].denMuc", message: "Ngưỡng phải lớn hơn ngưỡng của bậc trước" }],
      }),
    );
    renderView();

    await screen.findByLabelText(/Ngưỡng trên bậc 1/);
    await user.click(screen.getByRole("button", { name: "Thêm bậc" }));
    await user.type(screen.getByLabelText(/Ngưỡng trên bậc 2/), "100");
    await user.type(screen.getByLabelText(/Đơn giá bậc 3/), "3000");

    await user.click(screen.getByRole("button", { name: "Ban hành biểu phí" }));

    const nguong2 = screen.getByLabelText(/Ngưỡng trên bậc 2/);
    await waitFor(() => expect(nguong2).toHaveFocus());
    expect(nguong2).toHaveAttribute("aria-invalid", "true");
    expect(nguong2).toHaveAccessibleDescription("Ngưỡng phải lớn hơn ngưỡng của bậc trước");
  });

  it("gắn lỗi 409 BIEUPHI_TRUNG_THANG vào ô tháng hiệu lực", async () => {
    const user = userEvent.setup();
    post.mockRejectedValueOnce(
      new ApiError({
        status: 409,
        errorCode: "BIEUPHI_TRUNG_THANG",
        message: "raw",
        errors: [{ field: "thangHieuLuc", message: "Khoản phí này đã có biểu phí bắt đầu từ tháng 01/2027." }],
      }),
    );
    renderView();

    await screen.findByLabelText(/Đơn giá/);
    await user.click(screen.getByRole("button", { name: "Ban hành biểu phí" }));

    const thangInput = screen.getByLabelText(/Tháng bắt đầu hiệu lực/);
    await waitFor(() => expect(thangInput).toHaveFocus());
    expect(thangInput).toHaveAttribute("aria-invalid", "true");
    expect(thangInput).toHaveAccessibleDescription(/Khoản phí này đã có biểu phí bắt đầu từ tháng 01\/2027/);
  });

  it("ban hành thành công gọi POST, báo toast và quay về /bieu-phi", async () => {
    const user = userEvent.setup();
    post.mockResolvedValueOnce({ maBieuPhi: "BP00000010" });
    renderView();

    await screen.findByLabelText(/Đơn giá/);
    await user.click(screen.getByRole("button", { name: "Ban hành biểu phí" }));

    await waitFor(() => {
      expect(post).toHaveBeenCalledWith("/api/v1/service-tariffs", {
        body: {
          khoan: "PHI_QUAN_LY",
          thangHieuLuc: "2027-01",
          donGia: 9000,
          canCu: null,
        },
      });
    });
    expect(notifySuccess).toHaveBeenCalledWith("Đã ban hành biểu phí dịch vụ");
    expect(push).toHaveBeenCalledWith("/bieu-phi");
  });

  it("lỗi tải danh mục hiện QueryErrorState và khóa form", async () => {
    get.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "raw" }));
    renderView();

    expect(
      await screen.findByText("Không tải được thông tin biểu phí hiện tại", {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Ban hành biểu phí" })).not.toBeInTheDocument();
  });
});
