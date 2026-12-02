import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { BienNhan } from "@/lib/thanh-toan-truc-tuyen";
import { expectNoA11yViolations } from "@/test/axe";
import { BienNhanView } from "./bien-nhan-view";

const get = vi.hoisted(() => vi.fn());
const paramsState = vi.hoisted(() => ({ maGiaoDich: "GD00000001" }));
const hoSoState = vi.hoisted(() => ({ vaiTro: ["CU_DAN"] as string[] }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maGiaoDich: paramsState.maGiaoDich }),
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { hoTen: "Người dùng", vaiTro: hoSoState.vaiTro, phamVi: {} } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const BIEN_NHAN_MAU: BienNhan = {
  maBienNhan: "BN00000001",
  ngayCap: "2026-12-03T02:00:00Z",
  maKiemTra: "a".repeat(64),
  hopLe: true,
  trangThaiGiaoDich: "Thành công",
  noiDung: {
    maBienNhan: "BN00000001",
    maGiaoDich: "GD00000001",
    maThongBaoPhi: "TBP00000001",
    kyTinhPhi: "2026-04",
    maCanHo: "A-0101",
    maToaNha: "A",
    maCuDan: "CD00000001",
    hoTenNguoiNop: "Trần Cư Dân",
    phuongThuc: "Trực tuyến (Cổng thanh toán)",
    thamChieu: "TT00000001",
    soTien: 204000,
    soTienDaThuSau: 504000,
    duNoConLaiSau: 100000,
    maKeToanXacNhan: "KT00000001",
    hoTenKeToanXacNhan: "Lê Kế Toán",
    ngayCap: "2026-12-03T02:00:00Z",
  },
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <BienNhanView />
    </QueryClientProvider>,
  );
}

describe("BienNhanView (spec 0028, AC-22, AC-23)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    paramsState.maGiaoDich = "GD00000001";
    hoSoState.vaiTro = ["CU_DAN"];
  });

  it("hiển thị biên nhận hợp lệ, mã kiểm tra và nút In biên nhận gọi window.print()", async () => {
    get.mockResolvedValue(BIEN_NHAN_MAU);
    const printSpy = vi.spyOn(window, "print").mockImplementation(() => {});

    const { container } = renderView();
    const user = userEvent.setup();

    expect(await screen.findByRole("heading", { name: "Biên nhận BN00000001" })).toBeInTheDocument();
    expect(screen.getByText(`Mã kiểm tra: ${"a".repeat(64)}`)).toBeInTheDocument();
    expect(screen.getByText("Hợp lệ")).toBeInTheDocument();

    await expectNoA11yViolations(container);

    await user.click(screen.getByRole("button", { name: "In biên nhận" }));
    expect(printSpy).toHaveBeenCalledTimes(1);
    printSpy.mockRestore();
  });

  it("hiển thị cảnh báo khi hopLe = false và khi trangThaiGiaoDich = Đã hủy", async () => {
    get.mockResolvedValue({
      ...BIEN_NHAN_MAU,
      hopLe: false,
      trangThaiGiaoDich: "Đã hủy",
    });

    const { container } = renderView();

    expect(await screen.findByText("Giao dịch đã bị hủy")).toBeInTheDocument();
    expect(screen.getAllByText("Biên nhận không khớp mã kiểm tra").length).toBeGreaterThanOrEqual(1);
    await expectNoA11yViolations(container);
  });

  it("404 hiện Không tìm thấy biên nhận và link quay lại đúng theo vai trò", async () => {
    hoSoState.vaiTro = ["KE_TOAN"];
    get.mockRejectedValue(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không thấy", errors: [] }));

    renderView();

    expect(await screen.findByRole("heading", { name: "Không tìm thấy biên nhận" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Quay lại đối soát" })).toHaveAttribute("href", "/doi-soat");
  });
});
