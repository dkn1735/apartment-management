import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import type { DongHo } from "@/lib/chi-so";
import { expectNoA11yViolations } from "@/test/axe";
import { GhiChiSoView } from "./ghi-chi-so-view";

const get = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/chi-so/ghi",
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const DH_CHUA_GHI: DongHo = {
  maDongHo: "DH00000001",
  loaiDongHo: "Điện",
  maCanHo: "A-0101",
  maKhuVuc: null,
  tenKhuVuc: null,
  maToaNha: "A",
  viTriLapDat: "Hộp kỹ thuật tầng 1",
  soSeri: "EL-001",
  trangThaiDongHo: "Đang hoạt động",
  chiSoBanDau: 100,
  ngayLapDat: "2026-01-01",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: 210,
  kyHienTai: "2026-11",
  tinhTrangKy: "Chưa ghi",
  hoTenNguoiCapNhat: null,
  capNhatLuc: null,
};

const DH_LOI: DongHo = {
  ...DH_CHUA_GHI,
  maDongHo: "DH00000009",
  maCanHo: null,
  maKhuVuc: "KV-A-01",
  tenKhuVuc: "Sảnh chính Tòa A",
  tinhTrangKy: "Không ghi được",
};

function hienThi(search = "") {
  routerState.search = search;
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <GhiChiSoView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  push.mockReset();
  replace.mockReset();
  get.mockImplementation((path: string, opts?: { params?: { query?: Record<string, unknown> } }) => {
    if (path === "/api/v1/buildings") {
      return Promise.resolve({
        items: [
          { maToaNha: "A", tenToaNha: "Tòa A", soTang: 10, soCanHo: 40 },
          { maToaNha: "B", tenToaNha: "Tòa B", soTang: 8, soCanHo: 32 },
        ],
        page: 1,
        size: 100,
        totalItems: 2,
        totalPages: 1,
      });
    }
    if (path === "/api/v1/meters") {
      const q = opts?.params?.query ?? {};
      const tt = q.tinhTrangKy as string[] | undefined;
      if (tt?.includes("Không ghi được")) {
        return Promise.resolve({
          items: [DH_LOI],
          page: 1,
          size: 20,
          totalItems: 1,
          totalPages: 1,
        });
      }
      return Promise.resolve({
        items: [DH_CHUA_GHI],
        page: 1,
        size: 20,
        totalItems: 1,
        totalPages: 1,
      });
    }
    return Promise.resolve({ items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 });
  });
});

describe("GhiChiSoView (spec 0018, AC-14, AC-19)", () => {
  it("chọn tòa đầu tiên mặc định, hiển thị thẻ đồng hồ gắn bộ lọc trên link và đạt axe", async () => {
    const { container } = hienThi();
    const link = await screen.findByRole("link", { name: /Căn hộ A-0101/i });
    expect(link).toHaveAttribute("href", "/chi-so/DH00000001?maToaNha=A");
    expect(screen.getByText(/kỳ 11\/2026/i)).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("hiện câu rỗng khi tab Chưa ghi hết đồng hồ", async () => {
    get.mockImplementation((path: string) => {
      if (path === "/api/v1/buildings") {
        return Promise.resolve({
          items: [{ maToaNha: "A", tenToaNha: "Tòa A", soTang: 10, soCanHo: 40 }],
          page: 1,
          size: 100,
          totalItems: 1,
          totalPages: 1,
        });
      }
      return Promise.resolve({ items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 });
    });
    hienThi();
    expect(await screen.findByText("Đã ghi hết đồng hồ theo bộ lọc này")).toBeInTheDocument();
  });

  it("tab Đã ghi gửi đủ 3 tình trạng và hiện nhãn tình trạng trên thẻ", async () => {
    hienThi("?tab=da-ghi&maToaNha=A");
    expect(await screen.findByText("Sảnh chính Tòa A")).toBeInTheDocument();
    expect(screen.getByText("Không ghi được")).toBeInTheDocument();
    await waitFor(() => {
      expect(get).toHaveBeenCalledWith(
        "/api/v1/meters",
        expect.objectContaining({
          params: {
            query: expect.objectContaining({
              maToaNha: "A",
              tinhTrangKy: ["Đã ghi", "Chờ xác minh", "Không ghi được"],
            }),
          },
        }),
      );
    });
  });

  it("nút Tải thêm tải trang kế tiếp và nối thêm thẻ", async () => {
    const user = userEvent.setup();
    get.mockImplementation((path: string, opts?: { params?: { query?: Record<string, unknown> } }) => {
      if (path === "/api/v1/buildings") {
        return Promise.resolve({
          items: [{ maToaNha: "A", tenToaNha: "Tòa A", soTang: 10, soCanHo: 40 }],
          page: 1,
          size: 100,
          totalItems: 1,
          totalPages: 1,
        });
      }
      const page = String(opts?.params?.query?.page ?? "1");
      return Promise.resolve({
        items: [
          page === "1"
            ? DH_CHUA_GHI
            : { ...DH_CHUA_GHI, maDongHo: "DH00000002", maCanHo: "A-0102", loaiDongHo: "Nước" },
        ],
        page: Number(page),
        size: 20,
        totalItems: 2,
        totalPages: 2,
      });
    });

    hienThi();
    expect(await screen.findByText("Căn hộ A-0101")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Tải thêm" }));
    expect(await screen.findByText("Căn hộ A-0102")).toBeInTheDocument();
  });

  // covers: AC-14, AC-19
  it("chuyển tab bằng phím mũi tên cập nhật URL với tab=da-ghi", async () => {
    const user = userEvent.setup();
    hienThi("?maToaNha=A");
    const tabChuaGhi = await screen.findByRole("tab", { name: "Chưa ghi" });
    tabChuaGhi.focus();
    await user.keyboard("{ArrowRight}");

    await waitFor(() => {
      expect(push).toHaveBeenCalledWith(expect.stringContaining("tab=da-ghi"), { scroll: false });
    });
  });
});
