import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { BanGhiChiSo, DongHo, ThongTinGhiChiSo } from "@/lib/chi-so";
import { gaLapObjectUrl, JPEG_DA_THU_NHO, tepAnh } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietGhiChiSoView } from "./chi-tiet-ghi-chi-so-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ success: vi.fn(), info: vi.fn() }));
const routeState = vi.hoisted(() => ({ maDongHo: "DH00000001", search: "" }));
const hoSo = vi.hoisted(() => ({ vaiTro: ["KY_THUAT"] as string[] }));

// jsdom không giải mã được ảnh nên bỏ qua bước thu nhỏ
vi.mock("@/lib/anh", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/anh")>()),
  thuNhoAnh: () => Promise.resolve(JPEG_DA_THU_NHO),
}));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maDongHo: routeState.maDongHo }),
  useSearchParams: () => new URLSearchParams(routeState.search),
  useRouter: () => ({ push }),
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
  notifyInfo: notify.info,
}));

const DH_A0101: DongHo = {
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
  chiSoGanNhat: 999,
  kyHienTai: "2026-11",
  tinhTrangKy: "Chưa ghi",
  hoTenNguoiCapNhat: null,
  capNhatLuc: null,
};

const THONG_TIN_CHUA_GHI: ThongTinGhiChiSo = {
  dongHo: DH_A0101,
  kyHienTai: "2026-11",
  chiSoKyTruoc: 1200,
  kyTruoc: "2026-10",
  mucSoSanh: 15,
  banGhiKyHienTai: null,
};

const BAN_GHI_MAU: BanGhiChiSo = {
  maBanGhi: "BG00000001",
  maDongHo: "DH00000001",
  kyGhiChiSo: "2026-11",
  chiSoKyTruoc: 1200,
  chiSoHienTai: 1234.5,
  luongTieuThu: 34.5,
  trangThaiGhi: "Đã ghi nhận",
  tangBatThuong: false,
  ghiChu: null,
  lyDoChinhSua: null,
  hoTenNguoiGhi: "Lê Kỹ Thuật",
  thoiGianGhi: "2026-11-28T02:00:00Z",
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
};

const TAI_ANH = "/api/v1/meter-readings/photos";

/** POST tải ảnh trả mã tệp; POST ghi bản ghi trả `banGhi`. */
function traLoiPost(banGhi: unknown) {
  post.mockImplementation((path: string) => Promise.resolve(path === TAI_ANH ? { maTep: "TLT00000001" } : banGhi));
}

/** Kết quả lưu phải nằm trong vùng `role="status"`; trang còn vùng status của ô ảnh. */
async function expectVungTrangThai(cau: string) {
  await waitFor(() => expect(screen.getAllByRole("status").some((vung) => vung.textContent?.includes(cau))).toBe(true));
}

async function dinhAnh(user: ReturnType<typeof userEvent.setup>) {
  await user.upload(screen.getByLabelText(/^Ảnh đồng hồ/), tepAnh());
  await screen.findByRole("button", { name: /^Đổi ảnh/ });
}

function hienThi(vaiTro: string[] = ["KY_THUAT"], search = "") {
  hoSo.vaiTro = vaiTro;
  routeState.search = search;
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChiTietGhiChiSoView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  gaLapObjectUrl();
  get.mockReset();
  post.mockReset();
  put.mockReset();
  push.mockReset();
  notify.success.mockReset();
  notify.info.mockReset();
  routeState.maDongHo = "DH00000001";
  get.mockImplementation((path: string) => {
    if (path === "/api/v1/meters/{meterId}/readings/previous") {
      return Promise.resolve(THONG_TIN_CHUA_GHI);
    }
    if (path === "/api/v1/meters") {
      return Promise.resolve({
        items: [DH_A0101, { ...DH_A0101, maDongHo: "DH00000002", maCanHo: "A-0102" }],
        page: 1,
        size: 100,
        totalItems: 2,
        totalPages: 1,
      });
    }
    return Promise.resolve({});
  });
});

describe("ChiTietGhiChiSoView (spec 0018, AC-15 đến AC-19)", () => {
  it("nhập 1234,5 gửi số 1234.5, hiện kết quả role=status và đạt axe", async () => {
    const user = userEvent.setup();
    post.mockResolvedValue(BAN_GHI_MAU);
    const { container } = hienThi(["KY_THUAT"]);

    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    expect(screen.queryByText("999")).not.toBeInTheDocument();
    expect(screen.getByText(/1\.200 \(Kỳ 10\/2026\)/i)).toBeInTheDocument();

    await user.type(oChiSo, "1234,5");
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/meter-readings", {
        body: {
          maDongHo: "DH00000001",
          kyGhiChiSo: "2026-11",
          chiSoHienTai: 1234.5,
          xacNhanBatThuong: false,
        },
      }),
    );

    const status = await screen.findByRole("status");
    expect(status).toHaveTextContent(/34,5/);
    expect(screen.getByRole("button", { name: /Đồng hồ tiếp theo/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Sửa/i })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("từ chối 1.234 ngay tại ô và không gọi POST", async () => {
    const user = userEvent.setup();
    hienThi(["KY_THUAT"]);

    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.type(oChiSo, "1.234");
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByText("Chỉ nhập số, tối đa 2 chữ số thập phân")).toBeInTheDocument();
    expect(oChiSo).toHaveAttribute("aria-invalid", "true");
    expect(post).not.toHaveBeenCalled();
  });

  it("chỉ số nhỏ hơn kỳ trước hiện cảnh báo gắn aria-describedby, bắt buộc ghi chú và xác nhận", async () => {
    const user = userEvent.setup();
    traLoiPost({
      ...BAN_GHI_MAU,
      chiSoHienTai: 1100,
      luongTieuThu: null,
      trangThaiGhi: "Chờ xác minh ngoại lệ",
      ghiChu: "Đồng hồ quay vòng",
    });

    const { container } = hienThi(["KY_THUAT"]);
    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.type(oChiSo, "1100");

    expect(await screen.findByText("Cảnh báo chỉ số bất thường")).toBeInTheDocument();
    expect(oChiSo.getAttribute("aria-describedby")).toBeTruthy();

    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));
    expect(await screen.findByText("Vui lòng ghi chú lý do bất thường")).toBeInTheDocument();
    expect(screen.getByText("Vui lòng đánh dấu xác nhận đã kiểm tra lại số này")).toBeInTheDocument();
    expect(screen.getByText("Cần ảnh chụp đồng hồ cho bản ghi cần xác minh.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Chọn ảnh\s*: Ảnh đồng hồ \(bắt buộc\)$/ })).toHaveAccessibleDescription(
      /Cần ảnh chụp đồng hồ/,
    );
    expect(post).not.toHaveBeenCalled();
    await expectNoA11yViolations(container);

    await dinhAnh(user);
    await user.type(screen.getByRole("textbox", { name: /Ghi chú/i }), "Đồng hồ quay vòng");
    await user.click(screen.getByRole("checkbox", { name: /Tôi đã kiểm tra lại số này/i }));
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/meter-readings", {
        body: expect.objectContaining({ chiSoHienTai: 1100, maTepAnh: "TLT00000001" }),
      }),
    );
    await expectVungTrangThai("Chờ xác minh, chưa tính tiêu thụ");
  });

  it("Bỏ qua mở đồng hồ đứng ngay sau và không lặp lại chính nó", async () => {
    const user = userEvent.setup();
    hienThi(["KY_THUAT"], "?maToaNha=A&loaiDongHo=%C4%90i%E1%BB%87n");

    const nutBoQua = await screen.findByRole("button", { name: "Bỏ qua" });
    await user.click(nutBoQua);

    await waitFor(() =>
      expect(push).toHaveBeenCalledWith("/chi-so/DH00000002?maToaNha=A&loaiDongHo=%C4%90i%E1%BB%87n"),
    );
  });

  it("BQL xem đồng hồ chưa ghi không thấy form ghi", async () => {
    hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText(/Chỉ kỹ thuật viên mới có quyền ghi chỉ số mới/i)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Lưu chỉ số" })).not.toBeInTheDocument();
  });

  it("BQL sửa bản ghi có sẵn gọi PUT kèm lý do", async () => {
    const user = userEvent.setup();
    get.mockResolvedValue({ ...THONG_TIN_CHUA_GHI, banGhiKyHienTai: BAN_GHI_MAU });
    put.mockResolvedValue({ ...BAN_GHI_MAU, chiSoHienTai: 1240, luongTieuThu: 40, lyDoChinhSua: "Gõ nhầm số cuối" });

    hienThi(["BAN_QUAN_LY"]);
    await user.click(await screen.findByRole("button", { name: /Sửa/i }));
    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.clear(oChiSo);
    await user.type(oChiSo, "1240");
    await user.type(screen.getByRole("textbox", { name: /Lý do chỉnh sửa/i }), "Gõ nhầm số cuối");
    await user.click(screen.getByRole("button", { name: "Lưu chỉnh sửa" }));

    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/meter-readings/{readingId}", {
        params: { path: { readingId: "BG00000001" } },
        body: { chiSoHienTai: 1240, lyDo: "Gõ nhầm số cuối", xacNhanBatThuong: false },
      }),
    );
  });

  it("lỗi mạng giữ nguyên số đã nhập và cho Thử lại", async () => {
    const user = userEvent.setup();
    post.mockRejectedValueOnce(new ApiError({ status: 0, errorCode: "BACKEND_UNAVAILABLE", message: "down" }));
    hienThi(["KY_THUAT"]);

    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.type(oChiSo, "1210");
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByRole("button", { name: "Thử lại" })).toBeInTheDocument();
    expect(oChiSo).toHaveValue("1210");
  });

  it("404 hiện Không tìm thấy đồng hồ", async () => {
    get.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "missing" }));
    hienThi(["KY_THUAT"]);
    expect(await screen.findByText("Không tìm thấy đồng hồ")).toBeInTheDocument();
  });

  // covers: AC-16, AC-19
  it("tiêu thụ tăng vọt hiện cảnh báo và sau khi xác nhận hiển thị nhãn Tăng bất thường", async () => {
    const user = userEvent.setup();
    post.mockResolvedValue({
      ...BAN_GHI_MAU,
      chiSoHienTai: 1246,
      luongTieuThu: 46,
      tangBatThuong: true,
      ghiChu: "Nhà có khách",
    });

    hienThi(["KY_THUAT"]);
    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.type(oChiSo, "1246");

    expect(await screen.findByText("Cảnh báo chỉ số bất thường")).toBeInTheDocument();
    expect(oChiSo.getAttribute("aria-describedby")).toBeTruthy();

    await user.type(screen.getByRole("textbox", { name: /Ghi chú/i }), "Nhà có khách");
    await user.click(screen.getByRole("checkbox", { name: /Tôi đã kiểm tra lại số này/i }));
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByRole("status")).toHaveTextContent(/tăng bất thường/i);
    expect(screen.getByText("Tăng bất thường")).toBeInTheDocument();
  });

  // covers: AC-17
  it("Đồng hồ tiếp theo chuyển về /chi-so/ghi kèm thông báo khi đã hết đồng hồ chưa ghi", async () => {
    const user = userEvent.setup();
    post.mockResolvedValue(BAN_GHI_MAU);
    get.mockImplementation((path: string) => {
      if (path === "/api/v1/meters/{meterId}/readings/previous") {
        return Promise.resolve(THONG_TIN_CHUA_GHI);
      }
      if (path === "/api/v1/meters") {
        return Promise.resolve({ items: [DH_A0101], page: 1, size: 100, totalItems: 1, totalPages: 1 });
      }
      return Promise.resolve({});
    });

    hienThi(["KY_THUAT"], "?maToaNha=A");
    await user.type(await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i }), "1234,5");
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));
    await user.click(await screen.findByRole("button", { name: /Đồng hồ tiếp theo/i }));

    await waitFor(() => {
      expect(notify.info).toHaveBeenCalledWith("Đã ghi hết đồng hồ theo bộ lọc này");
      expect(push).toHaveBeenCalledWith("/chi-so/ghi?maToaNha=A");
    });
  });

  // covers: AC-16, AC-18 (spec 0019)
  it("bản ghi đồng hồ lỗi hiện loại sự cố và cho phép Ghi lại chỉ số bắt buộc lý do", async () => {
    const user = userEvent.setup();
    get.mockResolvedValue({
      ...THONG_TIN_CHUA_GHI,
      banGhiKyHienTai: {
        ...BAN_GHI_MAU,
        chiSoHienTai: null,
        luongTieuThu: null,
        trangThaiGhi: "Chưa ghi nhận/Đồng hồ lỗi",
        loaiSuCo: "Không tiếp cận được",
        ghiChu: "Khóa cửa căn hộ",
      },
    });
    put.mockResolvedValue({ ...BAN_GHI_MAU, chiSoHienTai: 1215, luongTieuThu: 15, lyDoChinhSua: "Chủ nhà mở cửa" });

    hienThi(["KY_THUAT"]);
    expect(await screen.findByText("Không tiếp cận được")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: /Ghi lại chỉ số/i }));

    expect(await screen.findByRole("heading", { name: "Ghi lại chỉ số kỳ hiện tại" })).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: /Ghi chú/i })).toHaveValue("Khóa cửa căn hộ");
    await user.type(screen.getByRole("textbox", { name: /Chỉ số hiện tại/i }), "1215");
    await user.type(screen.getByRole("textbox", { name: /Lý do chỉnh sửa/i }), "Chủ nhà mở cửa");
    await user.click(screen.getByRole("button", { name: "Lưu chỉnh sửa" }));

    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/meter-readings/{readingId}", {
        params: { path: { readingId: "BG00000001" } },
        body: { chiSoHienTai: 1215, ghiChu: "Khóa cửa căn hộ", lyDo: "Chủ nhà mở cửa", xacNhanBatThuong: false },
      }),
    );
  });

  // covers: AC-16, AC-18 (spec 0019)
  it("Kỹ thuật báo sự cố: chỉ hiện ô chỉ số khi chọn Đứt niêm phong và hiện nút Đồng hồ tiếp theo", async () => {
    const user = userEvent.setup();
    traLoiPost({
      ...BAN_GHI_MAU,
      chiSoHienTai: 1210,
      luongTieuThu: null,
      trangThaiGhi: "Chờ xác minh ngoại lệ",
      loaiSuCo: "Đứt niêm phong",
      ghiChu: "Đứt dây chì",
    });

    const { container } = hienThi(["KY_THUAT"]);
    await user.click(await screen.findByRole("button", { name: "Báo sự cố" }));

    expect(screen.queryByRole("textbox", { name: /Chỉ số hiện tại/i })).not.toBeInTheDocument();
    await user.click(screen.getByRole("combobox", { name: /Loại sự cố/i }));
    await user.click(await screen.findByRole("option", { name: "Đứt niêm phong" }));

    const oChiSo = await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i });
    await user.type(oChiSo, "1210");
    await user.type(screen.getByRole("textbox", { name: /Mô tả sự cố/i }), "Đứt dây chì");
    await dinhAnh(user);
    await user.click(screen.getByRole("button", { name: "Gửi báo sự cố" }));

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/meter-readings/exception-report", {
        body: {
          maDongHo: "DH00000001",
          kyGhiChiSo: "2026-11",
          loaiSuCo: "Đứt niêm phong",
          ghiChu: "Đứt dây chì",
          chiSoHienTai: 1210,
          maTepAnh: "TLT00000001",
        },
      }),
    );
    await expectVungTrangThai("Chờ BQL xác minh");
    expect(screen.getByRole("button", { name: /Đồng hồ tiếp theo/i })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  // covers: AC-16 (spec 0019)
  it("Bản ghi chờ đứt niêm phong hiện thông báo và nút Xác minh cho BQL; bản ghi đã duyệt ẩn Sửa", async () => {
    get.mockResolvedValueOnce({
      ...THONG_TIN_CHUA_GHI,
      banGhiKyHienTai: {
        ...BAN_GHI_MAU,
        chiSoHienTai: 1210,
        luongTieuThu: null,
        trangThaiGhi: "Chờ xác minh ngoại lệ",
        loaiSuCo: "Đứt niêm phong",
        ghiChu: "Đứt dây chì",
      },
    });
    const { unmount } = hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText("Bản ghi đứt niêm phong luôn chờ BQL xác minh.")).toBeInTheDocument();
    const nutXacMinh = screen.getByRole("button", { name: "Xác minh" });
    expect(nutXacMinh).toBeInTheDocument();
    expect(nutXacMinh).toHaveAttribute("data-size", "lg");
    unmount();

    get.mockResolvedValueOnce({
      ...THONG_TIN_CHUA_GHI,
      banGhiKyHienTai: {
        ...BAN_GHI_MAU,
        ketQuaXacMinh: "Đã duyệt",
        loaiNgoaiLe: "Chấp nhận số đọc",
        ghiChuXacMinh: "Đã kiểm tra thực tế",
        hoTenNguoiXacMinh: "Nguyễn BQL",
        xacMinhLuc: "2026-11-28T04:00:00Z",
      },
    });
    hienThi(["BAN_QUAN_LY"]);
    expect(await screen.findByText("Đã duyệt: Chấp nhận số đọc")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Sửa/i })).not.toBeInTheDocument();
  });
});

describe("ảnh minh chứng trên form (spec 0021, AC-13)", () => {
  const loiApi = (status: number, errorCode: string) => new ApiError({ status, errorCode, message: "x" });

  async function nhapChiSo(user: ReturnType<typeof userEvent.setup>, so: string) {
    await user.type(await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i }), so);
  }

  it("đang tải ảnh thì nút lưu bị khóa kèm giải thích, Enter cũng không gửi", async () => {
    const user = userEvent.setup();
    post.mockImplementation(() => new Promise(() => {}));
    hienThi();
    await nhapChiSo(user, "1234");
    await user.upload(screen.getByLabelText(/^Ảnh đồng hồ/), tepAnh());

    const nutLuu = screen.getByRole("button", { name: "Lưu chỉ số" });
    expect(nutLuu).toHaveAttribute("aria-disabled", "true");
    expect(nutLuu).toHaveAccessibleDescription("Chờ ảnh tải xong rồi mới lưu được.");
    await user.type(screen.getByRole("textbox", { name: /Chỉ số hiện tại/i }), "{Enter}");
    await user.click(nutLuu);
    expect(post).toHaveBeenCalledTimes(1);
    expect(post).toHaveBeenCalledWith(TAI_ANH, expect.anything());
  });

  it("TEP_KHONG_GAN_DUOC xóa ảnh khỏi ô, hiện câu hết hạn và giữ số đã nhập", async () => {
    const user = userEvent.setup();
    post.mockImplementation((path: string) =>
      path === TAI_ANH ? Promise.resolve({ maTep: "TLT00000001" }) : Promise.reject(loiApi(422, "TEP_KHONG_GAN_DUOC")),
    );
    hienThi();
    await nhapChiSo(user, "1234");
    await dinhAnh(user);
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByText("Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Chọn ảnh/ })).toHaveFocus();
    expect(screen.queryByRole("img")).not.toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: /Chỉ số hiện tại/i })).toHaveValue("1234");
  });

  it("lưu lỗi mạng thì giữ maTep, gửi lại không tải lại ảnh; đã ghi từ lần trước thì coi là thành công", async () => {
    const user = userEvent.setup();
    let lan = 0;
    post.mockImplementation((path: string) => {
      if (path === TAI_ANH) return Promise.resolve({ maTep: "TLT00000001" });
      lan += 1;
      return Promise.reject(lan === 1 ? loiApi(0, "BACKEND_UNAVAILABLE") : loiApi(409, "CHISO_DA_GHI_KY_NAY"));
    });
    hienThi();
    await nhapChiSo(user, "1234,5");
    await dinhAnh(user);
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));
    await screen.findByRole("button", { name: "Thử lại" });

    get.mockResolvedValue({
      ...THONG_TIN_CHUA_GHI,
      banGhiKyHienTai: { ...BAN_GHI_MAU, maTepAnh: "TLT00000001" },
    });
    await user.click(screen.getByRole("button", { name: "Thử lại" }));

    await waitFor(() => expect(notify.success).toHaveBeenCalledWith("Đã ghi nhận chỉ số"));
    expect(notify.info).not.toHaveBeenCalled();
    expect(post.mock.calls.filter(([path]) => path === TAI_ANH)).toHaveLength(1);
  });

  it("form sửa gửi lại maTepAnh đang có; bỏ ảnh của bản ghi chờ thì bị chặn", async () => {
    const user = userEvent.setup();
    const banGhi = {
      ...BAN_GHI_MAU,
      chiSoHienTai: 1100,
      luongTieuThu: null,
      trangThaiGhi: "Chờ xác minh ngoại lệ",
      ghiChu: "Quay vòng",
      maTepAnh: "TLT00000009",
    };
    get.mockImplementation((path: string) =>
      Promise.resolve(path.endsWith("/photo") ? JPEG_DA_THU_NHO : { ...THONG_TIN_CHUA_GHI, banGhiKyHienTai: banGhi }),
    );
    put.mockResolvedValue(banGhi);
    hienThi(["KY_THUAT"]);
    await user.click(await screen.findByRole("button", { name: /Sửa/i }));
    await screen.findByRole("textbox", { name: /Lý do chỉnh sửa/i });
    await user.type(screen.getByRole("textbox", { name: /Lý do chỉnh sửa/i }), "Bổ sung");
    await user.click(screen.getByRole("button", { name: "Lưu chỉnh sửa" }));
    await waitFor(() =>
      expect(put).toHaveBeenCalledWith(
        "/api/v1/meter-readings/{readingId}",
        expect.objectContaining({ body: expect.objectContaining({ maTepAnh: "TLT00000009" }) }),
      ),
    );

    put.mockClear();
    await user.click(await screen.findByRole("button", { name: /Sửa/i }));
    await user.type(await screen.findByRole("textbox", { name: /Lý do chỉnh sửa/i }), "Bỏ ảnh");
    await user.click(screen.getByRole("button", { name: "Bỏ ảnh" }));
    await user.click(screen.getByRole("button", { name: "Lưu chỉnh sửa" }));
    expect(await screen.findByText("Cần ảnh chụp đồng hồ cho bản ghi cần xác minh.")).toBeInTheDocument();
    expect(put).not.toHaveBeenCalled();
  });

  it("CHISO_CAN_ANH_MINH_CHUNG của server hiện dưới ô ảnh", async () => {
    const user = userEvent.setup();
    const cau = "Bản ghi cần xác minh phải có ảnh chụp đồng hồ.";
    post.mockRejectedValue(
      new ApiError({
        status: 422,
        errorCode: "CHISO_CAN_ANH_MINH_CHUNG",
        message: cau,
        errors: [{ field: "maTepAnh", message: cau }],
      }),
    );
    hienThi();
    await nhapChiSo(user, "1234");
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByText(cau)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Chọn ảnh/ })).toHaveAccessibleDescription(new RegExp(cau));
  });

  const CAU_CAN_ANH_O_FORM = "Cần ảnh chụp đồng hồ cho bản ghi cần xác minh.";

  async function moBaoSuCoDutNiemPhong(user: ReturnType<typeof userEvent.setup>) {
    await user.click(await screen.findByRole("button", { name: "Báo sự cố" }));
    expect(screen.getByRole("button", { name: "Chọn ảnh: Ảnh đồng hồ" })).toBeInTheDocument();
    await user.click(screen.getByRole("combobox", { name: /Loại sự cố/i }));
    await user.click(await screen.findByRole("option", { name: "Đứt niêm phong" }));
    await user.type(await screen.findByRole("textbox", { name: /Chỉ số hiện tại/i }), "1210");
    await user.type(screen.getByRole("textbox", { name: /Mô tả sự cố/i }), "Đứt dây chì");
  }

  it("số giảm làm ô ảnh thành bắt buộc; gửi thiếu ảnh bị chặn ngay ở form", async () => {
    const user = userEvent.setup();
    hienThi();
    await nhapChiSo(user, "1100");

    const nutAnh = screen.getByRole("button", { name: "Chọn ảnh: Ảnh đồng hồ (bắt buộc)" });
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    expect(await screen.findByText(CAU_CAN_ANH_O_FORM)).toBeInTheDocument();
    expect(nutAnh).toHaveAccessibleDescription(new RegExp(CAU_CAN_ANH_O_FORM));
    expect(post).not.toHaveBeenCalled();
  });

  it("báo đứt niêm phong thiếu ảnh bị chặn ngay ở form", async () => {
    const user = userEvent.setup();
    hienThi();
    await moBaoSuCoDutNiemPhong(user);

    const nutAnh = screen.getByRole("button", { name: "Chọn ảnh: Ảnh đồng hồ (bắt buộc)" });
    await user.click(screen.getByRole("button", { name: "Gửi báo sự cố" }));

    expect(await screen.findByText(CAU_CAN_ANH_O_FORM)).toBeInTheDocument();
    expect(nutAnh).toHaveAccessibleDescription(new RegExp(CAU_CAN_ANH_O_FORM));
    expect(post).not.toHaveBeenCalled();
  });

  it("form báo sự cố gặp TEP_KHONG_GAN_DUOC thì xóa ảnh, hiện câu hết hạn và giữ mô tả", async () => {
    const user = userEvent.setup();
    post.mockImplementation((path: string) =>
      path === TAI_ANH ? Promise.resolve({ maTep: "TLT00000001" }) : Promise.reject(loiApi(422, "TEP_KHONG_GAN_DUOC")),
    );
    hienThi();
    await moBaoSuCoDutNiemPhong(user);
    await dinhAnh(user);
    await user.click(screen.getByRole("button", { name: "Gửi báo sự cố" }));

    expect(await screen.findByText("Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Chọn ảnh/ })).toHaveFocus();
    expect(screen.queryByRole("img")).not.toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: /Mô tả sự cố/i })).toHaveValue("Đứt dây chì");
  });

  it("CHISO_DA_GHI_KY_NAY mà bản ghi đang lưu khác ảnh thì không báo thành công", async () => {
    const user = userEvent.setup();
    post.mockImplementation((path: string) =>
      path === TAI_ANH ? Promise.resolve({ maTep: "TLT00000001" }) : Promise.reject(loiApi(409, "CHISO_DA_GHI_KY_NAY")),
    );
    hienThi();
    await nhapChiSo(user, "1234,5");
    await dinhAnh(user);
    get.mockResolvedValue({
      ...THONG_TIN_CHUA_GHI,
      banGhiKyHienTai: { ...BAN_GHI_MAU, maTepAnh: "TLT00000002" },
    });
    await user.click(screen.getByRole("button", { name: "Lưu chỉ số" }));

    await waitFor(() => expect(notify.info).toHaveBeenCalled());
    expect(notify.success).not.toHaveBeenCalled();
  });

  it("bỏ ảnh của bản ghi đã ghi nhận thì PUT không có maTepAnh", async () => {
    const user = userEvent.setup();
    const banGhi = { ...BAN_GHI_MAU, maTepAnh: "TLT00000009" };
    get.mockImplementation((path: string) =>
      Promise.resolve(
        path.endsWith("/photo")
          ? { data: JPEG_DA_THU_NHO, response: { ok: true } }
          : { ...THONG_TIN_CHUA_GHI, banGhiKyHienTai: banGhi },
      ),
    );
    put.mockResolvedValue({ ...banGhi, maTepAnh: null });
    hienThi();
    await user.click(await screen.findByRole("button", { name: /Sửa/i }));
    await user.type(await screen.findByRole("textbox", { name: /Lý do chỉnh sửa/i }), "Ảnh nhầm");
    await user.click(screen.getByRole("button", { name: "Bỏ ảnh" }));
    await user.click(screen.getByRole("button", { name: "Lưu chỉnh sửa" }));

    await waitFor(() => expect(put).toHaveBeenCalled());
    expect(put.mock.calls[0][1].body).not.toHaveProperty("maTepAnh");
  });

  // spec 0021, AC-8, AC-14
  it.each([
    ["KY_THUAT", true],
    ["BAN_QUAN_LY", true],
    ["KE_TOAN", false],
    ["BAN_QUAN_TRI", false],
  ])("vai trò %s xem được ảnh của bản ghi: %s", async (vaiTro, xemDuoc) => {
    get.mockImplementation((path: string) =>
      Promise.resolve(
        path.endsWith("/photo")
          ? { data: JPEG_DA_THU_NHO, response: { ok: true } }
          : { ...THONG_TIN_CHUA_GHI, banGhiKyHienTai: { ...BAN_GHI_MAU, maTepAnh: "TLT00000001" } },
      ),
    );
    hienThi([vaiTro]);
    await screen.findByRole("heading", { level: 1 });
    const goiAnh = () => get.mock.calls.some(([path]) => String(path).endsWith("/photo"));

    if (xemDuoc) {
      expect(await screen.findByRole("img", { name: "Ảnh đồng hồ DH00000001 kỳ 11/2026" })).toBeInTheDocument();
      expect(goiAnh()).toBe(true);
    } else {
      expect(screen.queryByRole("heading", { name: "Ảnh đồng hồ" })).not.toBeInTheDocument();
      expect(screen.queryByRole("img")).not.toBeInTheDocument();
      expect(goiAnh()).toBe(false);
    }
  });
});
