import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { ChiTietPhieuHoTro } from "@/lib/phieu-ho-tro";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietPhieuView } from "./chi-tiet-phieu-view";

const get = vi.hoisted(() => vi.fn());
const vaiTro = vi.hoisted(() => ({ value: ["CU_DAN"] as string[] }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maTicket: "TK00000002" }),
  useRouter: () => ({ push: vi.fn() }),
  usePathname: () => "/phieu-ho-tro/TK00000002",
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { vaiTro: vaiTro.value } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const PHIEU: ChiTietPhieuHoTro = {
  maTicket: "TK00000002",
  maCanHo: "A-0101",
  maToaNha: "A",
  phanLoaiSuCo: "Kỹ thuật",
  tieuDe: "Hỏng bóng đèn hành lang",
  moTaChiTiet: "Dòng một\nDòng hai",
  viTri: null,
  trangThai: "Chờ tiếp nhận",
  mucDoUuTien: "Trung bình",
  thoiGianGui: "2026-11-16T01:00:00Z",
  nguoiGui: "Trần Cư Dân",
  kyThuatVien: null,
  hanHoanThanhSla: null,
  thoiGianHoanThanh: null,
  ketQuaTuanThuSla: null,
  lyDoTuChoiHoacTamHoan: null,
  ketQuaNghiemThu: null,
  tepDinhKem: [],
  dongThoiGian: [
    { trangThai: "Chờ tiếp nhận", thoiDiem: "2026-11-16T01:00:00Z", nguoiThucHien: "Cư dân Trần Cư Dân", ghiChu: null },
    {
      trangThai: "Đã giao việc",
      thoiDiem: "2026-11-16T02:00:00Z",
      nguoiThucHien: "Ban quản lý",
      ghiChu: "Giao ca sáng",
    },
  ],
};

function renderView(retry = true) {
  const qc = createQueryClient();
  if (!retry) {
    qc.setDefaultOptions({ queries: { retry: false } });
  }
  return render(
    <QueryClientProvider client={qc}>
      <ChiTietPhieuView />
    </QueryClientProvider>,
  );
}

describe("ChiTietPhieuView (spec 0038, AC-12, AC-13)", () => {
  beforeEach(() => {
    get.mockReset();
    vaiTro.value = ["CU_DAN"];
  });

  it("hiện thông tin, ghi chú cho trường UC07 còn trống và dòng thời gian là danh sách có thứ tự", async () => {
    get.mockResolvedValue(PHIEU);
    const { container } = renderView();
    expect(await screen.findByRole("heading", { level: 1, name: "Hỏng bóng đèn hành lang" })).toBeInTheDocument();
    expect(screen.getByText("Chưa phân công")).toBeInTheDocument();
    expect(screen.getByText("Chưa có hạn SLA")).toBeInTheDocument();
    expect(screen.getAllByText("Chưa có kết quả").length).toBeGreaterThan(0);
    const dong = screen.getByRole("list", { name: "Dòng thời gian xử lý phiếu" });
    expect(dong.tagName).toBe("OL");
    const buoc = within(dong).getAllByRole("listitem");
    expect(buoc).toHaveLength(2);
    expect(buoc[0]).toHaveTextContent("Cư dân Trần Cư Dân");
    expect(buoc[1]).toHaveTextContent("Ban quản lý");
    expect(buoc[1]).toHaveTextContent("Giao ca sáng");
    expect(screen.getByRole("link", { name: "Về danh sách phiếu" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("nhân viên không thấy link về danh sách của cư dân", async () => {
    vaiTro.value = ["BAN_QUAN_LY"];
    get.mockResolvedValue(PHIEU);
    renderView();
    await screen.findByRole("heading", { level: 1, name: "Hỏng bóng đèn hành lang" });
    expect(screen.queryByRole("link", { name: "Về danh sách phiếu" })).not.toBeInTheDocument();
  });

  it("404 hiện trang Không tìm thấy phiếu chung", async () => {
    get.mockRejectedValue(
      new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không tìm thấy dữ liệu yêu cầu" }),
    );
    renderView();
    expect(await screen.findByRole("heading", { level: 1, name: "Không tìm thấy phiếu" })).toBeInTheDocument();
  });

  it("lỗi khác 404 hiện trạng thái lỗi tải chi tiết phiếu", async () => {
    get.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi hệ thống" }));
    renderView(false);
    expect(await screen.findByText("Không tải được chi tiết phiếu")).toBeInTheDocument();
  });
});
