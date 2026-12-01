import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { DongTongHop, TomTatKy } from "@/lib/chi-so";
import { expectNoA11yViolations } from "@/test/axe";
import { TongHopChiSoView } from "./tong-hop-chi-so-view";

const get = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "" }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/chi-so/tong-hop",
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const TOM_TAT_MAC_DINH: TomTatKy = {
  kyGhiChiSo: "2026-10",
  kyHienTai: "2026-11",
  tamTinh: false,
  theoLoai: [
    {
      loaiDongHo: "Điện",
      tongLuongTieuThu: 420.5,
      tongLuongDuSo: 300,
      soDong: 3,
      soDongTheoTinhTrang: { chuaGhi: 1, choXacMinh: 1, khongGhiDuoc: 0, duSo: 1 },
      soDongCoTheTinhLai: 1,
    },
    {
      loaiDongHo: "Nước",
      tongLuongTieuThu: 45,
      tongLuongDuSo: 45,
      soDong: 2,
      soDongTheoTinhTrang: { chuaGhi: 0, choXacMinh: 0, khongGhiDuoc: 1, duSo: 1 },
      soDongCoTheTinhLai: 0,
    },
  ],
};

const DONG_DAY_DU_NHAN: DongTongHop = {
  maCanHo: "A-0301",
  maToaNha: "A",
  loaiDongHo: "Điện",
  tinhTrang: "Đủ số",
  luongTieuThu: 300,
  coTheTinhLai: true,
  doan: [
    {
      nguon: "DOAN_NGUNG",
      maDongHo: "DH00000005",
      soSeri: "EL-005",
      maBanGhi: null,
      tinhTrang: "Chờ xác minh",
      chiSoDau: 100,
      chiSoCuoi: 255.5,
      luongTieuThu: null,
      ngayNgung: "2026-06-15",
      tangBatThuong: false,
      daSua: false,
      biTuChoi: false,
      loaiNgoaiLe: null,
      loaiSuCo: null,
      ghiChuXacMinh: null,
      kyChoTinhLai: "2026-10",
    },
    {
      nguon: "BAN_GHI",
      maDongHo: "DH00000009",
      soSeri: "EL-009",
      maBanGhi: "BG00000009",
      tinhTrang: "Hợp lệ",
      chiSoDau: 0,
      chiSoCuoi: 300,
      luongTieuThu: 300,
      ngayNgung: null,
      tangBatThuong: true,
      daSua: true,
      biTuChoi: false,
      loaiNgoaiLe: "Quay vòng số",
      loaiSuCo: null,
      ghiChuXacMinh: null,
      kyChoTinhLai: "2026-09",
    },
  ],
};

const DONG_LOI_TU_CHOI: DongTongHop = {
  maCanHo: "A-0103",
  maToaNha: "A",
  loaiDongHo: "Nước",
  tinhTrang: "Không ghi được",
  luongTieuThu: 0,
  coTheTinhLai: false,
  doan: [
    {
      nguon: "BAN_GHI",
      maDongHo: "DH00000006",
      soSeri: "WA-006",
      maBanGhi: "BG00000006",
      tinhTrang: "Không ghi được",
      chiSoDau: 120,
      chiSoCuoi: 118,
      luongTieuThu: null,
      ngayNgung: null,
      tangBatThuong: false,
      daSua: false,
      biTuChoi: true,
      loaiNgoaiLe: null,
      loaiSuCo: "Đứt niêm phong",
      ghiChuXacMinh: "Ảnh mờ",
      kyChoTinhLai: null,
    },
  ],
};

function setupDefaultGet(
  tomTat: TomTatKy = TOM_TAT_MAC_DINH,
  items: DongTongHop[] = [DONG_DAY_DU_NHAN, DONG_LOI_TU_CHOI],
) {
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
    if (path === "/api/v1/meter-readings/batch/summary") {
      return Promise.resolve(tomTat);
    }
    if (path === "/api/v1/meter-readings/batch") {
      return Promise.resolve({
        items,
        page: 1,
        size: 20,
        totalItems: items.length,
        totalPages: items.length > 0 ? 1 : 0,
      });
    }
    return Promise.resolve({});
  });
}

function hienThi(search = "", queryClient: QueryClient = createQueryClient()) {
  routerState.search = search;
  return render(
    <QueryClientProvider client={queryClient}>
      <TongHopChiSoView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  push.mockReset();
  replace.mockReset();
  setupDefaultGet();
});

describe("TongHopChiSoView (spec 0020, AC-11, AC-12)", () => {
  it("lấy kỳ mặc định và giới hạn trên từ tóm tắt, hiện đơn vị kWh/m³, không hiện câu tạm tính khi tamTinh=false", async () => {
    const { container } = hienThi();

    expect(await screen.findByRole("link", { name: "A-0301" })).toBeInTheDocument();

    expect(get).toHaveBeenCalledWith("/api/v1/meter-readings/batch/summary", {
      params: { query: { kyGhiChiSo: undefined, maToaNha: undefined } },
    });
    expect(get).toHaveBeenCalledWith(
      "/api/v1/meter-readings/batch",
      expect.objectContaining({
        params: {
          query: expect.objectContaining({ kyGhiChiSo: "2026-10", sort: "maCanHo,asc" }),
        },
      }),
    );

    const oKy = screen.getByLabelText(/Kỳ chỉ số/i);
    expect(oKy).toHaveValue("2026-10");
    expect(oKy).toHaveAttribute("max", "2026-11");

    const tomTat = screen.getByRole("region", { name: "Tóm tắt chỉ số theo loại đồng hồ" });
    expect(within(tomTat).getByText("300 kWh")).toBeInTheDocument();
    expect(within(tomTat).getByText("420,5 kWh")).toBeInTheDocument();
    expect(within(tomTat).getAllByText("45 m³").length).toBeGreaterThanOrEqual(2);
    expect(screen.queryByText("Kỳ hiện tại, số liệu còn thay đổi")).not.toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("hiện câu tạm tính khi tamTinh=true và bấm số đếm cập nhật bộ lọc trên URL", async () => {
    const user = userEvent.setup();
    setupDefaultGet({ ...TOM_TAT_MAC_DINH, kyGhiChiSo: "2026-11", tamTinh: true });
    hienThi("?kyGhiChiSo=2026-11&page=2");

    expect(await screen.findByText("Kỳ hiện tại, số liệu còn thay đổi")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /Chưa ghi \(1\)\s+dòng Điện/i }));
    expect(push).toHaveBeenLastCalledWith(expect.stringMatching(/loaiDongHo=.*tinhTrang=/), { scroll: false });

    await user.click(screen.getByRole("button", { name: /Có thể tính lại \(1\)\s+dòng Điện/i }));
    expect(push).toHaveBeenLastCalledWith(expect.stringContaining("coTheTinhLai=true"), { scroll: false });
  });

  it("mở rộng dòng đổi aria-expanded, aria-controls trỏ đúng bảng đoạn kèm đầy đủ nhãn chữ và đạt axe", async () => {
    const user = userEvent.setup();
    const { container } = hienThi();

    expect(await screen.findByRole("link", { name: "A-0301" })).toBeInTheDocument();
    const bang = screen.getByRole("table", { name: "Tổng hợp chỉ số tiêu thụ theo căn hộ" });
    expect(within(bang).getByText("Nhiều đồng hồ")).toBeInTheDocument();
    expect(within(bang).getByText("Có thể tính lại")).toBeInTheDocument();

    const nutMo = screen.getByRole("button", { name: /2 đoạn của căn A-0301 Điện/i });
    expect(nutMo).toHaveAttribute("aria-expanded", "false");
    const controlsId = nutMo.getAttribute("aria-controls");
    expect(controlsId).toBeTruthy();

    await user.click(nutMo);
    const nutSauMo = screen.getByRole("button", { name: /2 đoạn của căn A-0301 Điện/i });
    expect(nutSauMo).toHaveAttribute("aria-expanded", "true");

    const dongMo = document.getElementById(controlsId!);
    expect(dongMo).toBeInTheDocument();
    expect(within(dongMo!).getByText("Đoạn ngừng ngày 15/06/2026")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Chờ xác minh kỳ 10/2026")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Bản ghi")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Tăng bất thường")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Ngoại lệ: Quay vòng số")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Đã sửa")).toBeInTheDocument();
    expect(within(dongMo!).getByText("Có thể tính lại, chờ kỳ 09/2026")).toBeInTheDocument();

    const nutMoNuoc = screen.getByRole("button", { name: /1 đoạn của căn A-0103 Nước/i });
    await user.click(nutMoNuoc);
    const dongMoNuoc = document.getElementById(nutMoNuoc.getAttribute("aria-controls")!);
    expect(within(dongMoNuoc!).getByText("Bị từ chối: Ảnh mờ")).toBeInTheDocument();
    expect(within(dongMoNuoc!).getByText("Sự cố: Đứt niêm phong")).toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("mở rộng rồi thu gọn dòng bằng bàn phím vẫn giữ focus trên đúng nút (AC-12)", async () => {
    const user = userEvent.setup();
    hienThi();

    const nutMo = await screen.findByRole("button", { name: /2 đoạn của căn A-0301 Điện/i });
    nutMo.focus();

    await user.keyboard("{Enter}");
    expect(nutMo).toHaveAttribute("aria-expanded", "true");
    expect(nutMo).toHaveFocus();

    await user.keyboard(" ");
    expect(nutMo).toHaveAttribute("aria-expanded", "false");
    expect(nutMo).toHaveFocus();
  });

  it("hiện trạng thái rỗng theo spec khi không có dòng và gắn lỗi 400 theo trường lọc", async () => {
    setupDefaultGet(TOM_TAT_MAC_DINH, []);
    hienThi();

    expect(await screen.findByText("Không có căn nào có đồng hồ trong kỳ này")).toBeInTheDocument();

    get.mockImplementation((path: string) => {
      if (path === "/api/v1/buildings") {
        return Promise.resolve({ items: [], page: 1, size: 100, totalItems: 0, totalPages: 0 });
      }
      return Promise.reject(
        new ApiError({
          status: 400,
          errorCode: "VALIDATION_FAILED",
          message: "Dữ liệu không hợp lệ",
          errors: [{ field: "kyGhiChiSo", message: "Kỳ không được sau kỳ hiện tại" }],
        }),
      );
    });

    hienThi("?kyGhiChiSo=2027-01");
    await waitFor(() => expect(screen.getAllByText("Kỳ không được sau kỳ hiện tại").length).toBeGreaterThanOrEqual(1));
    const oKy = screen.getAllByLabelText(/Kỳ chỉ số/i).at(-1)!;
    expect(oKy).toHaveAttribute("aria-invalid", "true");
    expect(oKy).toHaveAccessibleDescription(/Kỳ không được sau kỳ hiện tại/);
  });

  it("danh sách lỗi 500 thì hiện câu lỗi, bấm Thử lại thì tải lại được (AC-11)", async () => {
    const user = userEvent.setup();
    const binhThuong = get.getMockImplementation()!;
    let hong = true;
    get.mockImplementation((path: string) =>
      hong && path === "/api/v1/meter-readings/batch"
        ? Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi", errors: [] }))
        : binhThuong(path),
    );
    hienThi("", new QueryClient({ defaultOptions: { queries: { retry: false } } }));

    expect(await screen.findByText("Không tải được dữ liệu")).toBeInTheDocument();
    hong = false;
    await user.click(screen.getByRole("button", { name: /Thử lại/ }));
    expect(await screen.findByRole("link", { name: "A-0301" })).toBeInTheDocument();
    expect(screen.queryByText("Không tải được dữ liệu")).not.toBeInTheDocument();
  });

  it("đang lọc mà không có dòng thì hiện câu theo bộ lọc (AC-11)", async () => {
    setupDefaultGet(TOM_TAT_MAC_DINH, []);
    hienThi("?q=ZZZ");

    expect(await screen.findByText("Không có dòng nào khớp bộ lọc")).toBeInTheDocument();
    expect(screen.queryByText("Không có căn nào có đồng hồ trong kỳ này")).not.toBeInTheDocument();
  });

  it("gửi đủ bộ lọc trên URL cho danh sách và bấm Lọc ghi mã căn, tình trạng lên URL (AC-11)", async () => {
    const user = userEvent.setup();
    hienThi("?kyGhiChiSo=2026-09&maToaNha=A&loaiDongHo=N%C6%B0%E1%BB%9Bc&coTheTinhLai=true&sort=luongTieuThu,desc");

    expect(await screen.findByRole("link", { name: "A-0301" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith(
      "/api/v1/meter-readings/batch",
      expect.objectContaining({
        params: {
          query: expect.objectContaining({
            kyGhiChiSo: "2026-09",
            maToaNha: "A",
            loaiDongHo: "Nước",
            coTheTinhLai: "true",
            sort: "luongTieuThu,desc",
          }),
        },
      }),
    );
    expect(get).toHaveBeenCalledWith("/api/v1/meter-readings/batch/summary", {
      params: { query: { kyGhiChiSo: "2026-09", maToaNha: "A" } },
    });

    await user.type(screen.getByRole("searchbox", { name: "Mã căn hộ" }), "a-03");
    await user.click(screen.getByRole("checkbox", { name: "Chờ xác minh" }));
    await user.click(screen.getByRole("button", { name: "Lọc" }));

    await waitFor(() => expect(push).toHaveBeenCalled());
    const url = new URL(push.mock.lastCall![0] as string, "http://localhost");
    expect(url.searchParams.get("q")).toBe("a-03");
    expect(url.searchParams.getAll("tinhTrang")).toEqual(["Chờ xác minh"]);
    expect(url.searchParams.get("kyGhiChiSo")).toBe("2026-09");
  });
});
