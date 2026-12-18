import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import { expectNoA11yViolations } from "@/test/axe";
import { DanhSachPhieuView } from "./danh-sach-phieu-view";

const get = vi.hoisted(() => vi.fn());
const search = vi.hoisted(() => ({ value: "" }));

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => "/yeu-cau-ho-tro",
  useSearchParams: () => new URLSearchParams(search.value),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const TRANG = {
  items: [
    {
      maTicket: "TK00000002",
      maCanHo: "A-0101",
      phanLoaiSuCo: "Kỹ thuật",
      tieuDe: "Hỏng bóng đèn hành lang",
      trangThai: "Đang xử lý",
      mucDoUuTien: "Trung bình",
      thoiGianGui: "2026-11-16T01:00:00Z",
      nguoiGui: "Trần Cư Dân",
    },
  ],
  page: 1,
  size: 20,
  totalItems: 1,
  totalPages: 1,
};

function tra(can: string[], trang = TRANG) {
  get.mockImplementation((url: string) => Promise.resolve(url.endsWith("/apartments") ? can : trang));
}

function renderView(retry = true) {
  const qc = createQueryClient();
  if (!retry) {
    qc.setDefaultOptions({ queries: { retry: false } });
  }
  return render(
    <QueryClientProvider client={qc}>
      <DanhSachPhieuView />
    </QueryClientProvider>,
  );
}

describe("DanhSachPhieuView (spec 0038, AC-10, AC-13)", () => {
  beforeEach(() => {
    get.mockReset();
    search.value = "";
  });

  it("hiện phiếu của căn, link tới chi tiết, nút gửi phiếu mới, không có bộ lọc căn khi chỉ một căn", async () => {
    tra(["A-0101"]);
    const { container } = renderView();
    const link = await screen.findByRole("link", { name: "TK00000002" });
    expect(link).toHaveAttribute("href", "/phieu-ho-tro/TK00000002");
    expect(screen.getByText("Hỏng bóng đèn hành lang")).toBeInTheDocument();
    expect(screen.getByText("Trần Cư Dân")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Gửi phiếu mới" })).toHaveAttribute("href", "/yeu-cau-ho-tro/moi");
    expect(screen.getByRole("combobox", { name: "Trạng thái" })).toBeInTheDocument();
    expect(screen.queryByRole("combobox", { name: "Căn hộ" })).not.toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("hiện bộ lọc căn khi có hơn một căn", async () => {
    tra(["A-0101", "B-0202"]);
    renderView();
    expect(await screen.findByRole("combobox", { name: "Căn hộ" })).toBeInTheDocument();
  });

  it("danh sách rỗng hiện trạng thái rỗng", async () => {
    tra(["A-0101"], { ...TRANG, items: [], totalItems: 0, totalPages: 0 });
    renderView();
    expect(await screen.findByText("Chưa có phiếu nào")).toBeInTheDocument();
  });

  it("người không còn cư trú thấy câu báo, không có nút gửi và không gọi danh sách", async () => {
    tra([]);
    renderView();
    expect(await screen.findByText("Bạn chưa cư trú tại căn hộ nào nên chưa gửi được phiếu.")).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Gửi phiếu mới" })).not.toBeInTheDocument();
    expect(get).toHaveBeenCalledTimes(1);
  });

  it("bỏ qua trạng thái lạ trên URL thay vì gửi lên", async () => {
    search.value = "trangThai=Linh%20tinh";
    tra(["A-0101"]);
    renderView();
    await screen.findByRole("link", { name: "TK00000002" });
    const lanGoiDanhSach = get.mock.calls.find((c) => !String(c[0]).endsWith("/apartments"));
    expect(lanGoiDanhSach?.[1].params.query.trangThai).toBeUndefined();
  });

  it("lỗi tải danh sách căn hộ hiện trạng thái lỗi và nút thử lại", async () => {
    get.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi hệ thống" }));
    renderView(false);
    expect(await screen.findByText("Không tải được danh sách căn hộ")).toBeInTheDocument();
  });
});
