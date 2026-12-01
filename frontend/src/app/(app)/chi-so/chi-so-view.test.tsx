import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { createQueryClient } from "@/lib/api/query-client";
import type { DongHo } from "@/lib/chi-so";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiSoView } from "./chi-so-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ success: vi.fn() }));
const routerState = vi.hoisted(() => ({ search: "" }));
const hoSo = vi.hoisted(() => ({ vaiTro: ["BAN_QUAN_LY"] as string[] }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/chi-so",
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { vaiTro: hoSo.vaiTro } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post, PUT: put }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/components/feedback/notify")>()),
  notifySuccess: notify.success,
}));

const DH_DIEN: DongHo = {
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
  ngayLapDat: "2026-01-10",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: 245.5,
  kyHienTai: "2026-11",
  tinhTrangKy: "Chưa ghi",
  hoTenNguoiCapNhat: "Nguyễn BQL",
  capNhatLuc: "2026-11-01T02:00:00Z",
};

const DH_KHU_VUC: DongHo = {
  ...DH_DIEN,
  maDongHo: "DH00000002",
  loaiDongHo: "Nước",
  maCanHo: null,
  maKhuVuc: "KV-A-01",
  tenKhuVuc: "Sảnh chính Tòa A",
  viTriLapDat: "Phòng bơm tầng 1",
  soSeri: "WT-002",
  chiSoBanDau: 0,
  chiSoGanNhat: 12,
  tinhTrangKy: "Đã ghi",
};

function setupDefaultGet(items: DongHo[] = [DH_DIEN, DH_KHU_VUC]) {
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
    if (path === "/api/v1/meters") {
      const q = opts?.params?.query ?? {};
      if (String(q.size) === "1") {
        const dem: Record<string, number> = {
          "Chưa ghi": 3,
          "Đã ghi": 5,
          "Chờ xác minh": 1,
          "Không ghi được": 0,
        };
        return Promise.resolve({
          items: [],
          page: 1,
          size: 1,
          totalItems: dem[String(q.tinhTrangKy)] ?? 0,
          totalPages: 1,
        });
      }
      return Promise.resolve({
        items,
        page: 1,
        size: 20,
        totalItems: items.length,
        totalPages: 1,
      });
    }
    return Promise.resolve({ items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 });
  });
}

function hienThi(vaiTro: string[] = ["BAN_QUAN_LY"], search = "") {
  hoSo.vaiTro = vaiTro;
  routerState.search = search;
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChiSoView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  post.mockReset();
  put.mockReset();
  push.mockReset();
  replace.mockReset();
  notify.success.mockReset();
  setupDefaultGet();
});

describe("ChiSoView (spec 0017, AC-17, AC-19, AC-20)", () => {
  it("hiện kỳ MM/yyyy từ dòng đầu, bốn nút đếm nhanh và axe sạch", async () => {
    const { container } = hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.getByText(/kỳ 11\/2026/i)).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Chưa ghi (3)" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đã ghi (5)" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Chờ xác minh (1)" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Không ghi được (0)" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("ẩn kỳ hiện tại khi danh sách rỗng", async () => {
    setupDefaultGet([]);
    hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText("Chưa có đồng hồ nào")).toBeInTheDocument();
    expect(screen.queryByText(/kỳ \d{2}\/\d{4}/i)).not.toBeInTheDocument();
  });

  it("bấm nút đếm nhanh đặt tinhTrangKy và xóa trangThaiDongHo về mặc định", async () => {
    const user = userEvent.setup();
    hienThi(["BAN_QUAN_LY"], "?trangThaiDongHo=Ng%E1%BB%ABng%20s%E1%BB%AD%20d%E1%BB%A5ng&page=2");
    const nut = await screen.findByRole("button", { name: "Chưa ghi (3)" });
    await user.click(nut);
    expect(push).toHaveBeenCalledTimes(1);
    const url = push.mock.calls[0][0] as string;
    expect(url).toContain("tinhTrangKy=Ch%C6%B0a+ghi");
    expect(url).not.toContain("trangThaiDongHo");
    expect(url).not.toContain("page=");
  });

  it("Kỹ thuật không thấy nút Lắp, Sửa, Thay, Ngừng và không gắn link tới trang căn hộ", async () => {
    hienThi(["KY_THUAT"]);
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Ghi chỉ số" })).toHaveAttribute("href", "/chi-so/ghi");
    const linkGhi = screen.getByRole("link", { name: "Ghi chỉ số đồng hồ DH00000001" });
    expect(linkGhi).toHaveAttribute("href", "/chi-so/DH00000001");
    expect(linkGhi).toHaveAttribute("data-size", "icon-sm");
    const linkSua = screen.getByRole("link", { name: "Xem, sửa chỉ số đồng hồ DH00000002" });
    expect(linkSua).toHaveAttribute("href", "/chi-so/DH00000002");
    expect(linkSua).toHaveAttribute("data-size", "icon-sm");
    expect(screen.queryByRole("button", { name: /Lắp đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Sửa đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Thay đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Ngừng sử dụng đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Căn hộ A-0101/i })).not.toBeInTheDocument();
    expect(screen.getByText("Căn hộ A-0101")).toBeInTheDocument();
  });

  it("BQL thấy Xem, sửa ở đồng hồ đã ghi và Xem, ghi lại ở đồng hồ Không ghi được (spec 0018, AC-18; spec 0019, AC-17)", async () => {
    setupDefaultGet([DH_DIEN, DH_KHU_VUC, { ...DH_DIEN, maDongHo: "DH00000003", tinhTrangKy: "Không ghi được" }]);
    hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Ghi chỉ số đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Xem, sửa chỉ số đồng hồ DH00000002" })).toHaveAttribute(
      "href",
      "/chi-so/DH00000002",
    );
    expect(screen.getByRole("link", { name: "Xem, ghi lại chỉ số đồng hồ DH00000003" })).toHaveAttribute(
      "href",
      "/chi-so/DH00000003",
    );
    expect(screen.getByRole("link", { name: "Xác minh chỉ số" })).toHaveAttribute("href", "/chi-so/xac-minh");
    expect(messageFor(new ApiError({ status: 422, errorCode: "CHISO_HET_KY_SUA", message: "", errors: [] }))).toBe(
      "Chỉ sửa được bản ghi chỉ số của kỳ hiện tại.",
    );
  });

  it("NgungDongHoDialog: tắt ô chỉ số cuối khi chọn không đọc được và không gửi chiSoCuoi", async () => {
    const user = userEvent.setup();
    post.mockResolvedValue({ ...DH_DIEN, trangThaiDongHo: "Ngừng sử dụng" });
    hienThi(["BAN_QUAN_LY"]);
    await screen.findByText("DH00000001");

    const nutNgung = screen.getByRole("button", { name: "Ngừng sử dụng đồng hồ DH00000001" });
    expect(nutNgung).toHaveAttribute("data-size", "icon-sm");
    await user.click(nutNgung);

    const dialog = screen.getByRole("dialog", { name: /Ngừng sử dụng đồng hồ DH00000001/i });
    const oChiSoCuoi = within(dialog).getByRole("textbox", { name: /Chỉ số cuối/i });
    expect(oChiSoCuoi).toBeEnabled();

    await user.click(within(dialog).getByRole("checkbox", { name: /Không đọc được chỉ số cuối/i }));
    expect(oChiSoCuoi).toBeDisabled();

    await user.type(within(dialog).getByRole("textbox", { name: /Lý do ngừng sử dụng/i }), "Hỏng mặt kính");
    await user.click(within(dialog).getByRole("button", { name: "Ngừng sử dụng" }));

    await waitFor(() => expect(notify.success).toHaveBeenCalledWith("Đã ngừng sử dụng đồng hồ DH00000001"));
    expect(post).toHaveBeenCalledWith("/api/v1/meters/{meterId}/stop", {
      params: { path: { meterId: "DH00000001" } },
      body: { khongDocDuoc: true, lyDo: "Hỏng mặt kính" },
    });
  });

  it("NgungDongHoDialog: lỗi 422 CHISO_CHI_SO_CUOI_NHO_HON gắn đúng ô chiSoCuoi", async () => {
    const user = userEvent.setup();
    post.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        errorCode: "CHISO_CHI_SO_CUOI_NHO_HON",
        message: "Chỉ số cuối không được nhỏ hơn chỉ số gần nhất (245,5)",
        errors: [{ field: "chiSoCuoi", message: "Chỉ số cuối không được nhỏ hơn chỉ số gần nhất (245,5)" }],
      }),
    );
    hienThi(["BAN_QUAN_LY"]);
    await screen.findByText("DH00000001");

    await user.click(screen.getByRole("button", { name: "Ngừng sử dụng đồng hồ DH00000001" }));
    const dialog = screen.getByRole("dialog", { name: /Ngừng sử dụng đồng hồ DH00000001/i });
    await user.type(within(dialog).getByRole("textbox", { name: /Chỉ số cuối/i }), "200");
    await user.type(within(dialog).getByRole("textbox", { name: /Lý do ngừng sử dụng/i }), "Tháo kiểm tra");
    await user.click(within(dialog).getByRole("button", { name: "Ngừng sử dụng" }));

    expect(
      await within(dialog).findByText("Chỉ số cuối không được nhỏ hơn chỉ số gần nhất (245,5)"),
    ).toBeInTheDocument();
    expect(within(dialog).getByRole("textbox", { name: /Chỉ số cuối/i })).toHaveAttribute("aria-invalid", "true");
  });

  it("SuaDongHoDialog: lỗi 409 CHISO_TRUNG_SO_SERI gắn ô soSeri và lỗi 422 CHISO_DA_CO_BAN_GHI hiện câu từ điển", async () => {
    const user = userEvent.setup();
    put.mockRejectedValueOnce(
      new ApiError({
        status: 409,
        errorCode: "CHISO_TRUNG_SO_SERI",
        message: "Số seri đã được dùng cho đồng hồ khác",
        errors: [{ field: "soSeri", message: "Số seri đã được dùng cho đồng hồ khác" }],
      }),
    );
    hienThi(["BAN_QUAN_LY"]);
    await screen.findByText("DH00000001");

    await user.click(screen.getByRole("button", { name: "Sửa đồng hồ DH00000001" }));
    const dialog = screen.getByRole("dialog", { name: /Sửa đồng hồ DH00000001/i });
    await user.click(within(dialog).getByRole("button", { name: "Lưu thay đổi" }));

    expect(await within(dialog).findByText("Số seri đã được dùng cho đồng hồ khác")).toBeInTheDocument();

    put.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        errorCode: "CHISO_DA_CO_BAN_GHI",
        message: "server msg",
        errors: [],
      }),
    );
    await user.click(within(dialog).getByRole("button", { name: "Lưu thay đổi" }));
    expect(
      await within(dialog).findByText(
        messageFor(new ApiError({ status: 422, errorCode: "CHISO_DA_CO_BAN_GHI", message: "", errors: [] })),
      ),
    ).toBeInTheDocument();
  });
});
