import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { DongHo, DongHoCanHo } from "@/lib/chi-so";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietCanHo } from "./chi-tiet-can-ho";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ success: vi.fn() }));
const hoSo = vi.hoisted(() => ({
  vaiTro: ["BAN_QUAN_LY"] as string[],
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

const CAN_HO = {
  maCanHo: "A-0101",
  maTang: "A-01",
  soTang: 1,
  maToaNha: "A",
  tenToaNha: "Tòa A",
  dienTich: 75.5,
  trangThaiSuDung: "Đang sử dụng",
  biTamDungTienIch: false,
  lanDoiTienIch: null,
};

const DONG_HO_DANG_DUNG: DongHo = {
  maDongHo: "DH00000001",
  loaiDongHo: "Điện",
  maCanHo: "A-0101",
  maKhuVuc: null,
  tenKhuVuc: null,
  maToaNha: "A",
  viTriLapDat: "Hộp kỹ thuật",
  soSeri: "EL-0101",
  trangThaiDongHo: "Đang hoạt động",
  chiSoBanDau: 50,
  ngayLapDat: "2026-01-15",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: 180,
  kyHienTai: "2026-11",
  tinhTrangKy: "Đã ghi",
  hoTenNguoiCapNhat: "Nguyễn BQL",
  capNhatLuc: "2026-11-02T03:00:00Z",
};

const DONG_HO_DA_NGUNG: DongHo = {
  ...DONG_HO_DANG_DUNG,
  maDongHo: "DH00000000",
  trangThaiDongHo: "Ngừng sử dụng",
  chiSoCuoi: 120,
  ngayNgung: "2026-01-15",
  lyDoNgung: "Hỏng mặt đồng hồ",
  maDongHoThayThe: "DH00000001",
  chiSoGanNhat: null,
  tinhTrangKy: null,
};

const DONG_HO_CU_DAN: DongHo = {
  maDongHo: "DH00000001",
  loaiDongHo: "Điện",
  maCanHo: "A-0101",
  maKhuVuc: null,
  tenKhuVuc: null,
  maToaNha: "A",
  viTriLapDat: "Hộp kỹ thuật",
  soSeri: "EL-0101",
  trangThaiDongHo: "Đang hoạt động",
  chiSoBanDau: 50,
  ngayLapDat: "2026-01-15",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: null,
  kyHienTai: null,
  tinhTrangKy: null,
  hoTenNguoiCapNhat: null,
  capNhatLuc: null,
};

function setupMock(metersResult: () => Promise<DongHoCanHo>) {
  get.mockImplementation((path: string) => {
    if (path === "/api/v1/apartments/{apartmentId}") return Promise.resolve(CAN_HO);
    if (path === "/api/v1/apartments/{apartmentId}/residents") {
      return Promise.resolve({ dangCuTru: [], lichSu: [], deNghiCuTru: [] });
    }
    if (path === "/api/v1/apartments/{apartmentId}/vehicles") {
      return Promise.resolve({ dangGui: [], donVaLichSu: [] });
    }
    if (path === "/api/v1/apartments/{apartmentId}/meters") return metersResult();
    return Promise.resolve({});
  });
}

function hienThi(vaiTro: string[], choPhepSua: boolean) {
  hoSo.vaiTro = vaiTro;
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChiTietCanHo maCanHo="A-0101" choPhepSua={choPhepSua} />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  post.mockReset();
  put.mockReset();
  notify.success.mockReset();
});

describe("Khối Đồng hồ điện nước trên ChiTietCanHo (spec 0017, AC-18, AC-19, AC-20)", () => {
  it("BQL thấy đủ 2 tab, thông tin kỳ hiện tại, nút thao tác và khóa sẵn maCanHo khi lắp", async () => {
    const user = userEvent.setup();
    setupMock(() => Promise.resolve({ dangDung: [DONG_HO_DANG_DUNG], daNgung: [DONG_HO_DA_NGUNG] }));
    post.mockResolvedValue({ ...DONG_HO_DANG_DUNG, maDongHo: "DH00000009", loaiDongHo: "Nước" });

    const { container } = hienThi(["BAN_QUAN_LY"], true);
    expect(await screen.findByRole("heading", { name: "Đồng hồ điện nước" })).toBeInTheDocument();
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.getByText("Đã ghi")).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "Đã ngừng sử dụng (1)" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sửa đồng hồ DH00000001" })).toHaveAttribute("data-size", "icon-sm");
    expect(screen.getByRole("button", { name: "Thay đồng hồ DH00000001" })).toHaveAttribute("data-size", "icon-sm");
    expect(screen.getByRole("button", { name: "Ngừng sử dụng đồng hồ DH00000001" })).toHaveAttribute(
      "data-size",
      "icon-sm",
    );

    await expectNoA11yViolations(container);

    // Mở hộp thoại lắp từ trang căn: không có ô chọn nơi lắp, gửi maCanHo = A-0101
    await user.click(screen.getByRole("button", { name: /Lắp đồng hồ/i }));
    const dialog = screen.getByRole("dialog", { name: /Lắp đồng hồ căn hộ A-0101/i });
    expect(within(dialog).queryByRole("combobox", { name: /Loại nơi lắp/i })).not.toBeInTheDocument();

    await user.click(within(dialog).getByRole("combobox", { name: /Loại đồng hồ/i }));
    await user.click(screen.getByRole("option", { name: "Nước" }));
    await user.type(within(dialog).getByRole("textbox", { name: /Vị trí lắp đặt/i }), "Phòng vệ sinh");
    await user.click(within(dialog).getByRole("button", { name: "Lắp đồng hồ" }));

    await waitFor(() => expect(notify.success).toHaveBeenCalledWith("Đã lắp đồng hồ DH00000009"));
    expect(post).toHaveBeenCalledWith("/api/v1/meters", {
      body: expect.objectContaining({ maCanHo: "A-0101", loaiDongHo: "Nước", viTriLapDat: "Phòng vệ sinh" }),
    });
  });

  it("Kế toán và BQT chỉ xem, không thấy nút Lắp, Sửa, Thay, Ngừng", async () => {
    setupMock(() => Promise.resolve({ dangDung: [DONG_HO_DANG_DUNG], daNgung: [] }));
    hienThi(["KE_TOAN"], true);
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Lắp đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Sửa đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Thay đồng hồ/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Ngừng sử dụng đồng hồ/i })).not.toBeInTheDocument();
  });

  it("Cư dân chỉ thấy đồng hồ đang dùng với trường rút gọn, không có tab đã ngừng", async () => {
    setupMock(() => Promise.resolve({ dangDung: [DONG_HO_CU_DAN], daNgung: [] }));
    hienThi(["CU_DAN"], false);
    expect(await screen.findByText("DH00000001")).toBeInTheDocument();
    expect(screen.queryByRole("tab", { name: /Đã ngừng sử dụng/i })).not.toBeInTheDocument();
    expect(screen.queryByText("Tình trạng kỳ")).not.toBeInTheDocument();
    expect(screen.queryByText("Chỉ số gần nhất")).not.toBeInTheDocument();
  });

  it("Lỗi API đồng hồ không che thông tin căn hộ và có nút Thử lại", async () => {
    setupMock(() =>
      Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "x", errors: [] })),
    );
    hienThi(["BAN_QUAN_LY"], true);
    expect(await screen.findByRole("heading", { name: "Căn hộ A-0101" })).toBeInTheDocument();
    expect(
      await screen.findByRole("heading", { name: "Không tải được danh sách đồng hồ" }, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });
});
