import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { BanGhiHangDoi, DongHo } from "@/lib/chi-so";
import { expectNoA11yViolations } from "@/test/axe";
import { gaLapObjectUrl, JPEG_DA_THU_NHO } from "@/test/anh-gia";
import { XacMinhChiSoView } from "./xac-minh-chi-so-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ success: vi.fn(), info: vi.fn() }));
const routerState = vi.hoisted(() => ({ search: "" }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/chi-so/xac-minh",
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post, PUT: put }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/components/feedback/notify")>()),
  notifySuccess: notify.success,
  notifyInfo: notify.info,
}));

const DH_QUAY_VONG: DongHo = {
  maDongHo: "DH00000007",
  loaiDongHo: "Điện",
  maCanHo: "A-0201",
  maKhuVuc: null,
  tenKhuVuc: null,
  maToaNha: "A",
  viTriLapDat: "Hộp kỹ thuật tầng 2",
  soSeri: "EL-007",
  trangThaiDongHo: "Đang hoạt động",
  chiSoBanDau: 5000,
  ngayLapDat: "2026-01-01",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: 5000,
  kyHienTai: "2026-11",
  tinhTrangKy: "Chờ xác minh",
  hoTenNguoiCapNhat: null,
  capNhatLuc: null,
};

const DONG_CHO: BanGhiHangDoi = {
  dongHo: DH_QUAY_VONG,
  banGhi: {
    maBanGhi: "BG00000007",
    maDongHo: "DH00000007",
    kyGhiChiSo: "2026-10",
    chiSoKyTruoc: 5000,
    chiSoHienTai: 40,
    luongTieuThu: null,
    trangThaiGhi: "Chờ xác minh ngoại lệ",
    tangBatThuong: false,
    ghiChu: "Mặt số đã quay về 0",
    lyDoChinhSua: null,
    hoTenNguoiGhi: "Lê Kỹ Thuật",
    thoiGianGhi: "2026-10-28T02:00:00Z",
    hoTenNguoiSua: null,
    suaLuc: null,
    loaiSuCo: null,
    ketQuaXacMinh: null,
    loaiNgoaiLe: null,
    giaTriQuayVong: null,
    chiSoCuoiCu: null,
    chiSoDauMoi: null,
    ghiChuXacMinh: null,
    hoTenNguoiXacMinh: null,
    xacMinhLuc: null,
    maTepAnh: null,
  },
};

const DONG_THIEU_SO: BanGhiHangDoi = {
  dongHo: { ...DH_QUAY_VONG, maDongHo: "DH00000002", trangThaiDongHo: "Ngừng sử dụng" },
  banGhi: {
    ...DONG_CHO.banGhi,
    maBanGhi: "BG00000002",
    maDongHo: "DH00000002",
    chiSoHienTai: null,
    ghiChu: "Bản ghi seed cũ",
  },
};

const DONG_LOI: BanGhiHangDoi = {
  dongHo: { ...DH_QUAY_VONG, maDongHo: "DH00000003", tinhTrangKy: "Không ghi được" },
  banGhi: {
    ...DONG_CHO.banGhi,
    maBanGhi: "BG00000003",
    maDongHo: "DH00000003",
    chiSoHienTai: 4990,
    trangThaiGhi: "Chưa ghi nhận/Đồng hồ lỗi",
    loaiSuCo: "Đứt niêm phong",
    ketQuaXacMinh: "Từ chối",
    ghiChuXacMinh: "Ảnh mờ không đọc được số",
    hoTenNguoiXacMinh: "Nguyễn BQL",
    xacMinhLuc: "2026-10-29T02:00:00Z",
  },
};

function setupDefaultGet() {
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
    if (path === "/api/v1/meter-readings") {
      const q = opts?.params?.query ?? {};
      const laLoi = String(q.conLoi) === "true";
      if (String(q.size) === "1") {
        return Promise.resolve({
          items: [],
          page: 1,
          size: 1,
          totalItems: laLoi ? 1 : 2,
          totalPages: 1,
        });
      }
      const items = laLoi ? [DONG_LOI] : [DONG_CHO, DONG_THIEU_SO];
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

function hienThi(search = "") {
  routerState.search = search;
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <XacMinhChiSoView />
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
  notify.info.mockReset();
  setupDefaultGet();
});

describe("XacMinhChiSoView & XacMinhDialog (spec 0019, AC-14, AC-15, AC-18)", () => {
  it("hiện hai tab kèm số đếm, nhãn Đã ngừng, chuyển tab cập nhật URL và đạt axe", async () => {
    const user = userEvent.setup();
    const { container } = hienThi();

    expect(await screen.findByText(/DH00000007/)).toBeInTheDocument();
    expect(await screen.findByRole("tab", { name: "Chờ xác minh (2)" })).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "Đồng hồ lỗi (1)" })).toBeInTheDocument();
    expect(screen.getByText("Đã ngừng")).toBeInTheDocument();
    await expectNoA11yViolations(container);

    await user.click(screen.getByRole("tab", { name: "Đồng hồ lỗi (1)" }));
    expect(push).toHaveBeenCalledWith(expect.stringContaining("tab=dong-ho-loi"), { scroll: false });
  });

  it("tab Đồng hồ lỗi hiện Bị từ chối kèm ghi chú xác minh, link Xem đồng hồ và nút Thay đồng hồ", async () => {
    hienThi("?tab=dong-ho-loi");
    expect(await screen.findByText("Bị từ chối")).toBeInTheDocument();
    expect(screen.getByText(/Ảnh mờ không đọc được số/)).toBeInTheDocument();
    const linkXem = screen.getByRole("link", { name: "Xem đồng hồ DH00000003" });
    expect(linkXem).toHaveAttribute("href", "/chi-so/DH00000003");
    expect(linkXem).toHaveAttribute("data-size", "icon-sm");
    const nutThay = screen.getByRole("button", { name: "Thay đồng hồ DH00000003" });
    expect(nutThay).toBeInTheDocument();
    expect(nutThay).toHaveAttribute("data-size", "icon-sm");
  });

  it("hộp thoại xác minh: tắt Chấp nhận số đọc khi số giảm, xem trước lượng quay vòng aria-live và gửi PUT", async () => {
    const user = userEvent.setup();
    put.mockResolvedValue({ ...DONG_CHO.banGhi, trangThaiGhi: "Đã ghi nhận", luongTieuThu: 5040 });
    hienThi();
    await screen.findByText(/DH00000007/);

    const nutXacMinh = screen.getByRole("button", { name: "Xác minh chỉ số đồng hồ DH00000007" });
    expect(nutXacMinh).toHaveAttribute("data-size", "icon-sm");
    await user.click(nutXacMinh);
    const dialog = screen.getByRole("dialog", { name: /Xác minh bản ghi BG00000007/i });

    expect(within(dialog).getByRole("radio", { name: "Chấp nhận số đọc" })).toBeDisabled();
    expect(within(dialog).getByRole("radio", { name: "Quay vòng số" })).toBeEnabled();

    await user.click(within(dialog).getByRole("radio", { name: "Quay vòng số" }));
    const oQuayVong = within(dialog).getByRole("textbox", { name: /Giá trị quay vòng/i });
    await user.type(oQuayVong, "10000");

    expect(dialog.querySelector('[aria-live="polite"]')).toHaveTextContent("Lượng tiêu thụ dự kiến: 5.040");

    await user.type(within(dialog).getByRole("textbox", { name: /Ghi chú xác minh/i }), "Đồng hồ 4 số");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận duyệt" }));

    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/meter-readings/{readingId}/verify-exception", {
        params: { path: { readingId: "BG00000007" } },
        body: {
          ketQua: "DUYET",
          loaiNgoaiLe: "Quay vòng số",
          giaTriQuayVong: 10000,
          ghiChuXacMinh: "Đồng hồ 4 số",
        },
      }),
    );
    expect(notify.success).toHaveBeenCalledWith("Đã duyệt ngoại lệ");
  });

  it("bản ghi không có chỉ số chỉ chọn được Từ chối; lỗi CHISO_CON_BAN_GHI_CU_HON hiện ở đầu và 409 đóng hộp thoại", async () => {
    const user = userEvent.setup();
    hienThi();
    await screen.findByText(/DH00000007/);

    await user.click(screen.getByRole("button", { name: "Xác minh chỉ số đồng hồ DH00000002" }));
    const dialogThieu = screen.getByRole("dialog", { name: /Xác minh bản ghi BG00000002/i });
    expect(within(dialogThieu).getByRole("radio", { name: "Duyệt" })).toBeDisabled();
    expect(within(dialogThieu).getByRole("radio", { name: "Từ chối" })).toBeChecked();
    await user.click(within(dialogThieu).getByRole("button", { name: "Hủy" }));

    put.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        errorCode: "CHISO_CON_BAN_GHI_CU_HON",
        message: "Còn bản ghi chờ xác minh của kỳ 09/2026. Vui lòng xử lý kỳ đó trước.",
        errors: [],
      }),
    );
    await user.click(screen.getByRole("button", { name: "Xác minh chỉ số đồng hồ DH00000007" }));
    const dialogCho = screen.getByRole("dialog", { name: /Xác minh bản ghi BG00000007/i });
    await user.click(within(dialogCho).getByRole("radio", { name: "Điều chỉnh" }));
    await user.type(within(dialogCho).getByRole("textbox", { name: /Lượng tiêu thụ điều chỉnh/i }), "20");
    await user.type(within(dialogCho).getByRole("textbox", { name: /Ghi chú xác minh/i }), "Duyệt thử");
    await user.click(within(dialogCho).getByRole("button", { name: "Xác nhận duyệt" }));

    expect(
      await within(dialogCho).findByText("Còn bản ghi chờ xác minh của kỳ 09/2026. Vui lòng xử lý kỳ đó trước."),
    ).toBeInTheDocument();

    put.mockRejectedValueOnce(
      new ApiError({
        status: 409,
        errorCode: "CHISO_KHONG_CHO_XAC_MINH",
        message: "Bản ghi này không còn chờ xác minh",
        errors: [],
      }),
    );
    await user.click(within(dialogCho).getByRole("button", { name: "Xác nhận duyệt" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(notify.info).toHaveBeenCalledWith("Bản ghi này không còn chờ xác minh.");
  });
});

describe("cột Ảnh của hàng đợi (spec 0021, AC-14)", () => {
  it("ghi Có ảnh hoặc Không theo maTepAnh, không tải ảnh", async () => {
    get.mockImplementation((path: string) =>
      Promise.resolve(
        path === "/api/v1/meter-readings"
          ? {
              items: [{ ...DONG_CHO, banGhi: { ...DONG_CHO.banGhi, maTepAnh: "TLT00000001" } }, DONG_THIEU_SO],
              page: 1,
              size: 20,
              totalItems: 2,
              totalPages: 1,
            }
          : { items: [], page: 1, size: 100, totalItems: 0, totalPages: 0 },
      ),
    );
    hienThi();

    expect(await screen.findByRole("columnheader", { name: "Ảnh" })).toBeInTheDocument();
    expect(await screen.findByText("Có ảnh")).toBeInTheDocument();
    expect(screen.getByText("Không")).toBeInTheDocument();
    expect(get.mock.calls.some(([path]) => String(path).endsWith("/photo"))).toBe(false);
  });
});

describe("ảnh trong hộp thoại xác minh (spec 0021, AC-14, AC-16)", () => {
  it("hiện ảnh; Esc chỉ đóng hộp ảnh lớn và trả focus về nút mở", async () => {
    gaLapObjectUrl();
    const user = userEvent.setup();
    const macDinh = get.getMockImplementation()!;
    get.mockImplementation((path: string, opts?: { params?: { query?: Record<string, unknown> } }) => {
      if (path.endsWith("/photo")) return Promise.resolve({ data: JPEG_DA_THU_NHO, response: { ok: true } });
      if (path === "/api/v1/meter-readings") {
        const items = [{ ...DONG_CHO, banGhi: { ...DONG_CHO.banGhi, maTepAnh: "TLT00000001" } }];
        return Promise.resolve({ items, page: 1, size: 20, totalItems: 1, totalPages: 1 });
      }
      return macDinh(path, opts);
    });
    hienThi();
    await screen.findByText(/DH00000007/);
    await user.click(screen.getByRole("button", { name: "Xác minh chỉ số đồng hồ DH00000007" }));
    const hopXacMinh = screen.getByRole("dialog", { name: /Xác minh bản ghi BG00000007/i });
    const moTa = "Ảnh đồng hồ DH00000007 kỳ 10/2026";
    expect(await within(hopXacMinh).findByRole("img", { name: moTa })).toBeInTheDocument();

    const nutXemLon = within(hopXacMinh).getByRole("button", { name: "Xem ảnh lớn" });
    await user.click(nutXemLon);
    expect(await screen.findByRole("dialog", { name: moTa })).toBeInTheDocument();
    await user.keyboard("{Escape}");

    await waitFor(() => expect(screen.queryByRole("dialog", { name: moTa })).not.toBeInTheDocument());
    expect(hopXacMinh).toBeInTheDocument();
    await waitFor(() => expect(nutXemLon).toHaveFocus());
  });
});
