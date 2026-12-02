import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { ThongBaoPhiChiTiet } from "@/lib/thong-bao-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietThongBaoPhiView } from "./chi-tiet-thong-bao-phi-view";

const get = vi.hoisted(() => vi.fn());
const paramsState = vi.hoisted(() => ({ maThongBaoPhi: "TBP00000001" }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maThongBaoPhi: paramsState.maThongBaoPhi }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const CHI_TIET_MAU: ThongBaoPhiChiTiet = {
  maThongBaoPhi: "TBP00000001",
  maCanHo: "A-0101",
  maToaNha: "A",
  kyTinhPhi: "2026-11",
  tongTienPhaiThu: 1200000,
  hanThanhToan: "2026-12-17",
  trangThaiPhatHanh: "Bản nháp",
  trangThaiThanhToan: "Chưa thanh toán",
  coGhiChu: true,
  tinhLuc: "2026-12-02T02:00:00Z",
  hoTenKeToan: "Nguyễn Kế Toán",
  dong: [
    {
      thuTu: 1,
      khoanPhi: "PHI_QUAN_LY",
      bac: null,
      tenKhoanMuc: "Phí quản lý",
      soLuong: 70,
      donViTinh: "m²",
      donGia: 10000,
      thanhTien: 700000,
      ghiChu: null,
    },
    {
      thuTu: 2,
      khoanPhi: "DIEN",
      bac: 1,
      tenKhoanMuc: "Điện sinh hoạt bậc 1",
      soLuong: 50,
      donViTinh: "kWh",
      donGia: 10000,
      thanhTien: 500000,
      ghiChu: "Chưa có đủ chỉ số hợp lệ của kỳ này, phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo.",
    },
  ],
  doan: [
    {
      maDongHo: "DH00000001",
      loaiDongHo: "Điện",
      nguon: "BAN_GHI",
      maBanGhi: "BG00000001",
      luongTieuThu: 50,
    },
  ],
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <ChiTietThongBaoPhiView />
    </QueryClientProvider>,
  );
}

describe("ChiTietThongBaoPhiView (spec 0024, AC-23)", () => {
  beforeEach(() => {
    get.mockReset();
    paramsState.maThongBaoPhi = "TBP00000001";
  });

  it("hiển thị thông tin chung, bảng khoản phí có ghi chú dưới dòng, dòng tổng và đoạn đã tính", async () => {
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    const { container } = renderView();

    expect(await screen.findByRole("heading", { level: 1, name: "Thông báo phí TBP00000001" })).toBeInTheDocument();
    expect(screen.getByText("Nguyễn Kế Toán")).toBeInTheDocument();
    expect(screen.getByText("11/2026")).toBeInTheDocument();
    expect(screen.getByText("17/12/2026")).toBeInTheDocument();
    expect(
      screen.getByText(
        "Chưa có đủ chỉ số hợp lệ của kỳ này, phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo.",
      ),
    ).toBeInTheDocument();
    expect(screen.getByText("Tổng cộng")).toBeInTheDocument();
    expect(screen.getByText("1.200.000 ₫")).toBeInTheDocument();
    expect(screen.getByText("DH00000001")).toBeInTheDocument();
    expect(screen.getByText("Bản ghi chỉ số")).toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("hiển thị Không tìm thấy thông báo phí khi API trả 404", async () => {
    get.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không tìm thấy" }));
    renderView();

    expect(await screen.findByRole("heading", { level: 1, name: "Không tìm thấy thông báo phí" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Quay lại danh sách" })).toHaveAttribute("href", "/thong-bao-phi");
  });
});
