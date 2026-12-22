import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TaiKhoanChiTiet } from "@/lib/tai-khoan";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietTaiKhoanView } from "./chi-tiet-tai-khoan-view";

const get = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const del = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const hoSo = vi.hoisted(() => ({ vaiTro: ["QUAN_TRI_VIEN"] as string[], maNguoiDung: "ND00000001" }));
const notify = vi.hoisted(() => ({ info: vi.fn(), success: vi.fn() }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return {
    ...actual,
    client: { GET: get, PUT: put, DELETE: del, POST: post },
    api: (p: Promise<unknown>) => p,
  };
});

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: hoSo }),
}));

vi.mock("next/navigation", async (importOriginal) => ({
  ...(await importOriginal<typeof import("next/navigation")>()),
  useParams: () => ({ ma: "ND00000020" }),
}));

vi.mock("@/components/feedback/notify", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/components/feedback/notify")>()),
  notifyInfo: notify.info,
  notifySuccess: notify.success,
}));

const TK: TaiKhoanChiTiet = {
  maNguoiDung: "ND00000020",
  hoTen: "Nguyễn Văn An",
  soDienThoai: "0912345678",
  email: "an@chungcu.test",
  trangThaiTaiKhoan: "Hoạt động",
  phaiDoiMatKhau: false,
  taoLuc: "2026-11-16T01:00:00Z",
  capNhatLuc: "2026-11-16T01:00:00Z",
  phienBan: 3,
  vaiTro: [
    { vaiTro: "BAN_QUAN_LY", maVaiTro: "BQL00000002", chucVu: "Trưởng ca", boPhan: "Vận hành" },
    { vaiTro: "CU_DAN", maVaiTro: "CD00000009", soCccd: "001203004567" },
  ],
  toaNha: [{ maToaNha: "A", tenToaNha: "Tòa A" }],
};

const TOA_PHU_TRACH = {
  apDung: true,
  toaNha: [{ maToaNha: "A", tenToaNha: "Tòa A", duocGan: true, ganLuc: "2026-11-16T01:00:00Z" }],
};

function hienThi(tk: TaiKhoanChiTiet = TK) {
  get.mockImplementation((path: string) =>
    path.endsWith("/buildings") ? Promise.resolve(TOA_PHU_TRACH) : Promise.resolve(tk),
  );
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <ChiTietTaiKhoanView />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  for (const m of [get, put, del, post, notify.info, notify.success]) m.mockReset();
  hoSo.vaiTro = ["QUAN_TRI_VIEN"];
  hoSo.maNguoiDung = "ND00000001";
});

describe("Chi tiết tài khoản (spec 0008, AC-6 đến AC-9, AC-17)", () => {
  it("hiện thông tin chung, vai trò kèm CCCD; axe sạch", async () => {
    const { container } = hienThi();
    expect(await screen.findByRole("heading", { level: 1, name: "Nguyễn Văn An" })).toBeInTheDocument();
    expect(screen.getByText("001203004567")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gỡ vai trò Cư dân" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thêm vai trò" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("sửa thông tin chung gửi phienBan", async () => {
    put.mockResolvedValue({ ...TK, hoTen: "Tên Mới", phienBan: 4 });
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Sửa" }));
    const hoTen = screen.getByLabelText(/^Họ tên/);
    await user.clear(hoTen);
    await user.type(hoTen, "Tên Mới");
    await user.click(
      within(screen.getByRole("form", { name: "Sửa thông tin chung" })).getByRole("button", { name: "Lưu" }),
    );
    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}", {
        params: { path: { maNguoiDung: "ND00000020" } },
        body: { hoTen: "Tên Mới", soDienThoai: "0912345678", email: "an@chungcu.test", phienBan: 3 },
      }),
    );
    expect(await screen.findByRole("heading", { level: 1, name: "Tên Mới" })).toBeInTheDocument();
  });

  it("phiên bản lệch thì báo đã tải lại và gọi lại chi tiết", async () => {
    put.mockRejectedValue(new ApiError({ status: 409, errorCode: "CONCURRENT_MODIFICATION", message: "x" }));
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Sửa" }));
    await user.click(
      within(screen.getByRole("form", { name: "Sửa thông tin chung" })).getByRole("button", { name: "Lưu" }),
    );
    await waitFor(() =>
      expect(notify.info).toHaveBeenCalledWith("Tài khoản vừa được thay đổi ở nơi khác, đã tải lại dữ liệu mới nhất."),
    );
    expect(get).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}", {
      params: { path: { maNguoiDung: "ND00000020" } },
    });
    expect(get.mock.calls.filter((c) => c[0] === "/api/v1/accounts/{maNguoiDung}")).toHaveLength(2);
  });

  it("thêm vai trò Quản trị viên thì có cảnh báo và nút Cấp quyền quản trị", async () => {
    put.mockResolvedValue({ ...TK, phienBan: 4 });
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Thêm vai trò" }));
    const dialog = await screen.findByRole("dialog", { name: "Thêm vai trò" });
    await user.click(within(dialog).getByRole("combobox", { name: /Vai trò/ }));
    await user.click(await screen.findByRole("option", { name: "Quản trị viên" }));
    expect(within(dialog).getByText(/kể cả tài khoản quản trị khác/)).toBeInTheDocument();
    await user.click(within(dialog).getByRole("button", { name: "Cấp quyền quản trị" }));
    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/roles/{vaiTro}", {
        params: { path: { maNguoiDung: "ND00000020", vaiTro: "QUAN_TRI_VIEN" } },
        body: { phienBan: 3 },
      }),
    );
  });

  it("gỡ vai trò qua hộp thoại xác nhận, gửi phienBan trên query", async () => {
    del.mockResolvedValue({ ...TK, vaiTro: [TK.vaiTro[0]], phienBan: 4 });
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Gỡ vai trò Cư dân" }));
    await user.click(await screen.findByRole("button", { name: "Gỡ vai trò" }));
    await waitFor(() =>
      expect(del).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/roles/{vaiTro}", {
        params: { path: { maNguoiDung: "ND00000020", vaiTro: "CU_DAN" }, query: { phienBan: 3 } },
      }),
    );
    expect(notify.success).toHaveBeenCalledWith("Đã gỡ vai trò Cư dân");
  });

  it("vai trò duy nhất không có nút Gỡ; BQL chỉ sửa được dòng Cư dân", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi({ ...TK, vaiTro: [TK.vaiTro[1]] });
    await screen.findByRole("heading", { level: 1, name: "Nguyễn Văn An" });
    expect(screen.queryByRole("button", { name: /^Gỡ vai trò/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Thêm vai trò" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sửa vai trò Cư dân" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { level: 2, name: "Tòa phụ trách" })).not.toBeInTheDocument();
    expect(get).not.toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/buildings", expect.anything());
  });

  it("thêm và gỡ vai trò tải lại thẻ Tòa phụ trách (spec 0022, AC-15)", async () => {
    put.mockResolvedValue({ ...TK, phienBan: 4 });
    del.mockResolvedValue({ ...TK, vaiTro: [TK.vaiTro[0]], phienBan: 5 });
    const { user } = hienThi();
    await screen.findByRole("checkbox", { name: "A · Tòa A" });
    const soLanDau = get.mock.calls.filter((c) => c[0] === "/api/v1/accounts/{maNguoiDung}/buildings").length;

    await user.click(screen.getByRole("button", { name: "Thêm vai trò" }));
    const dialog = await screen.findByRole("dialog", { name: "Thêm vai trò" });
    await user.click(within(dialog).getByRole("combobox", { name: /Vai trò/ }));
    await user.click(await screen.findByRole("option", { name: "Quản trị viên" }));
    await user.click(within(dialog).getByRole("button", { name: "Cấp quyền quản trị" }));
    await waitFor(() =>
      expect(get.mock.calls.filter((c) => c[0] === "/api/v1/accounts/{maNguoiDung}/buildings").length).toBeGreaterThan(
        soLanDau,
      ),
    );

    const soLanSauThem = get.mock.calls.filter((c) => c[0] === "/api/v1/accounts/{maNguoiDung}/buildings").length;
    await user.click(screen.getByRole("button", { name: "Gỡ vai trò Cư dân" }));
    await user.click(await screen.findByRole("button", { name: "Gỡ vai trò" }));
    await waitFor(() =>
      expect(get.mock.calls.filter((c) => c[0] === "/api/v1/accounts/{maNguoiDung}/buildings").length).toBeGreaterThan(
        soLanSauThem,
      ),
    );
  });

  it("404 hiện Không tìm thấy tài khoản", async () => {
    get.mockRejectedValue(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "x" }));
    render(
      <QueryClientProvider client={createQueryClient()}>
        <ChiTietTaiKhoanView />
      </QueryClientProvider>,
    );
    expect(await screen.findByRole("heading", { level: 1, name: "Không tìm thấy tài khoản" })).toBeInTheDocument();
  });
});

describe("Thẻ Trạng thái và bảo mật (spec 0008, AC-10, AC-12, AC-17)", () => {
  it("tạm khóa trống lý do thì báo lỗi dưới ô, không gửi; axe sạch", async () => {
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Tạm khóa" }));
    const dialog = await screen.findByRole("dialog", { name: "Tạm khóa tài khoản này?" });
    await user.click(within(dialog).getByRole("button", { name: "Tạm khóa" }));
    expect(await within(dialog).findByText("Vui lòng nhập lý do")).toBeInTheDocument();
    expect(within(dialog).getByLabelText(/^Lý do/)).toHaveAttribute("aria-invalid", "true");
    expect(put).not.toHaveBeenCalled();
    await expectNoA11yViolations(document.body);
  });

  it("tạm khóa gửi trạng thái và lý do, rồi đưa focus sang nút Mở lại", async () => {
    put.mockResolvedValue({ ...TK, trangThaiTaiKhoan: "Tạm khóa", phienBan: 4 });
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Tạm khóa" }));
    const dialog = await screen.findByRole("dialog", { name: "Tạm khóa tài khoản này?" });
    await user.type(within(dialog).getByLabelText(/^Lý do/), "Nợ phí");
    await user.click(within(dialog).getByRole("button", { name: "Tạm khóa" }));
    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/status", {
        params: { path: { maNguoiDung: "ND00000020" } },
        body: { trangThai: "Tạm khóa", lyDo: "Nợ phí" },
      }),
    );
    expect(notify.success).toHaveBeenCalledWith("Tài khoản đã chuyển sang Tạm khóa");
    // Nút Tạm khóa đã biến mất: focus sang nút đầu tiên còn lại (Mở lại), không rơi về body
    await waitFor(() => expect(screen.getByRole("button", { name: "Mở lại" })).toHaveFocus());
  });

  it("đặt lại mật khẩu thì hiện mật khẩu tạm một lần", async () => {
    post.mockResolvedValue({ matKhauTam: "Xy3dEf7hJk9m" });
    const { user } = hienThi();
    await user.click(await screen.findByRole("button", { name: "Đặt lại mật khẩu" }));
    const xacNhan = await screen.findByRole("alertdialog", { name: "Đặt lại mật khẩu?" });
    await user.click(within(xacNhan).getByRole("button", { name: "Đặt lại mật khẩu" }));
    const dialog = await screen.findByRole("dialog", { name: "Mật khẩu tạm của Nguyễn Văn An" });
    expect(within(dialog).getByText("Xy3dEf7hJk9m")).toBeInTheDocument();
    await user.click(within(dialog).getByRole("button", { name: "Tôi đã lưu mật khẩu" }));
    await waitFor(() => expect(screen.queryByText("Xy3dEf7hJk9m")).not.toBeInTheDocument());
  });

  it("tài khoản của chính mình không có nút khóa hay đặt lại", async () => {
    hoSo.maNguoiDung = "ND00000020";
    hienThi();
    await screen.findByRole("heading", { level: 1, name: "Nguyễn Văn An" });
    expect(screen.queryByRole("button", { name: "Tạm khóa" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Đặt lại mật khẩu" })).not.toBeInTheDocument();
    expect(screen.getByText(/Đây là tài khoản của bạn/)).toBeInTheDocument();
  });

  it("BQL với tài khoản Ngừng hoạt động: không đổi trạng thái được, vẫn đặt lại mật khẩu", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi({ ...TK, trangThaiTaiKhoan: "Ngừng hoạt động", vaiTro: [TK.vaiTro[1]] });
    await screen.findByRole("heading", { level: 1, name: "Nguyễn Văn An" });
    expect(screen.queryByRole("button", { name: "Mở lại" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Tạm khóa" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đặt lại mật khẩu" })).toBeInTheDocument();
  });
});

describe("Khóa tạm đăng nhập trên thẻ Trạng thái và bảo mật (spec 0009, AC-14)", () => {
  const KHOA = { ...TK, khoaTamDen: "2026-11-16T01:15:00Z" };

  it("không khóa thì không có dòng khóa và nút mở", async () => {
    hienThi();
    await screen.findByRole("heading", { level: 1 });
    expect(screen.queryByText(/Đang khóa đăng nhập đến/)).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Mở khóa đăng nhập" })).not.toBeInTheDocument();
  });

  it("đang khóa: bấm Enter mở khóa, toast, dòng biến mất, focus về tiêu đề thẻ", async () => {
    del.mockResolvedValue({ ...TK, khoaTamDen: undefined });
    const { user, container } = hienThi(KHOA);
    expect(await screen.findByText("Đang khóa đăng nhập đến 08:15 16/11/2026")).toBeInTheDocument();
    await expectNoA11yViolations(container);

    const nut = screen.getByRole("button", { name: "Mở khóa đăng nhập" });
    nut.focus();
    await user.keyboard("{Enter}");

    await waitFor(() => expect(screen.queryByText(/Đang khóa đăng nhập đến/)).not.toBeInTheDocument());
    expect(del).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/login-lock", {
      params: { path: { maNguoiDung: "ND00000020" } },
    });
    expect(notify.success).toHaveBeenCalledWith("Đã mở khóa đăng nhập");
    expect(screen.queryByRole("button", { name: "Mở khóa đăng nhập" })).not.toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole("heading", { level: 2, name: "Trạng thái và bảo mật" })).toHaveFocus());
  });

  it("tài khoản của chính mình cũng mở được", async () => {
    hoSo.maNguoiDung = "ND00000020";
    hienThi(KHOA);
    expect(await screen.findByRole("button", { name: "Mở khóa đăng nhập" })).toBeInTheDocument();
  });
});
