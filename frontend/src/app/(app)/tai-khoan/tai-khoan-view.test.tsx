import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TaiKhoanTomTat } from "@/lib/tai-khoan";
import { expectNoA11yViolations } from "@/test/axe";
import { mockPathname, mockPush, mockReplace, mockSearchParams } from "@/test/next-navigation";
import { TaiKhoanView } from "./tai-khoan-view";

const get = vi.hoisted(() => vi.fn());
// vaiTro null giả lập lúc hồ sơ chưa tải xong
const hoSo = vi.hoisted(() => ({ vaiTro: ["QUAN_TRI_VIEN"] as string[] | null, maNguoiDung: "ND00000001" }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: hoSo.vaiTro ? { vaiTro: hoSo.vaiTro, maNguoiDung: hoSo.maNguoiDung } : undefined }),
}));

const DONG: TaiKhoanTomTat[] = [
  {
    maNguoiDung: "ND00000020",
    hoTen: "Nguyễn Văn An",
    soDienThoai: "0912345678",
    email: "an@chungcu.test",
    trangThaiTaiKhoan: "Tạm khóa",
    phaiDoiMatKhau: true,
    vaiTro: ["BAN_QUAN_LY", "CU_DAN"],
    taoLuc: "2026-11-16T01:00:00Z",
    toaNha: [
      { maToaNha: "A", tenToaNha: "Tòa A" },
      { maToaNha: "B", tenToaNha: "Tòa B" },
    ],
    // Server sắp theo tên (spec 0044, AC-4), khác thứ tự mã
    toaNhaPhuTrach: [
      { maToaNha: "C", tenToaNha: "Tòa Ánh Dương" },
      { maToaNha: "A", tenToaNha: "Tòa Bình Minh" },
    ],
    chuaGanToa: false,
  },
  {
    maNguoiDung: "ND00000021",
    hoTen: "Trần Thị Bình",
    soDienThoai: "0912345679",
    email: "binh@chungcu.test",
    trangThaiTaiKhoan: "Hoạt động",
    phaiDoiMatKhau: false,
    vaiTro: ["KY_THUAT"],
    taoLuc: "2026-11-15T01:00:00Z",
    toaNha: [],
    toaNhaPhuTrach: [],
    chuaGanToa: true,
  },
  {
    maNguoiDung: "ND00000022",
    hoTen: "Lê Văn Cường",
    soDienThoai: "0912345680",
    email: "cuong@chungcu.test",
    trangThaiTaiKhoan: "Hoạt động",
    phaiDoiMatKhau: false,
    vaiTro: ["KE_TOAN"],
    taoLuc: "2026-11-14T01:00:00Z",
    toaNha: [],
    toaNhaPhuTrach: [],
    chuaGanToa: false,
  },
];

const TOA = {
  items: [
    { maToaNha: "A", tenToaNha: "Tòa A" },
    { maToaNha: "B", tenToaNha: "Tòa B" },
  ],
  page: 1,
  size: 100,
  totalItems: 2,
  totalPages: 1,
};

// Server trả theo tên tiếng Việt, khác thứ tự mã (spec 0043, AC-1)
const TOA_ADMIN = [
  { maToaNha: "C", tenToaNha: "Tòa Ánh Dương" },
  { maToaNha: "A", tenToaNha: "Tòa Bình Minh" },
];

function hienThi(url = "", toaAdmin: () => Promise<unknown> = () => Promise.resolve(TOA_ADMIN)) {
  mockSearchParams.mockReturnValue(new URLSearchParams(url));
  get.mockImplementation((duongDan: string) => {
    if (duongDan === "/api/v1/buildings") return Promise.resolve(TOA);
    if (duongDan === "/api/v1/accounts/building-options") return toaAdmin();
    return Promise.resolve({ items: DONG, page: 1, size: 20, totalItems: 3, totalPages: 1 });
  });
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <TaiKhoanView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  mockPush.mockClear();
  mockReplace.mockClear();
  mockPathname.mockReturnValue("/tai-khoan");
  hoSo.vaiTro = ["QUAN_TRI_VIEN"];
  hoSo.maNguoiDung = "ND00000001";
  window.localStorage.clear();
});

describe("Danh sách tài khoản (spec 0008, AC-5, AC-17)", () => {
  it("hiện dòng có link chi tiết, nhãn vai trò, trạng thái và chờ đổi mật khẩu; axe sạch", async () => {
    const { container } = hienThi();
    expect(await screen.findByRole("link", { name: "Nguyễn Văn An" })).toHaveAttribute("href", "/tai-khoan/ND00000020");
    expect(screen.getByText("Ban quản lý, Cư dân")).toBeInTheDocument();
    expect(screen.getByText("Tạm khóa")).toBeInTheDocument();
    expect(screen.getByText("Chờ đổi mật khẩu")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Tạo tài khoản" })).toHaveAttribute("href", "/tai-khoan/moi");
    await expectNoA11yViolations(container);
  });

  it("gửi bộ lọc trên URL cho API", async () => {
    hienThi("q=nguyen&trangThai=T%E1%BA%A1m+kh%C3%B3a&page=2");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(get).toHaveBeenCalledWith("/api/v1/accounts", {
      params: { query: { page: 2, size: 20, q: "nguyen", trangThai: "Tạm khóa" } },
    });
  });

  it("ô tìm nhấn Enter thì ghi q lên URL và về trang 1", async () => {
    const user = userEvent.setup();
    hienThi("page=3");
    await user.type(screen.getByRole("searchbox", { name: "Tìm tài khoản" }), "an{Enter}");
    await waitFor(() => expect(mockPush).toHaveBeenCalled());
    const url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toContain("q=an");
    expect(url).not.toContain("page=");
  });

  it("ô tìm giữ focus khi URL cập nhật theo chính nó, nhưng nhận giá trị mới khi URL đổi từ ngoài", async () => {
    const user = userEvent.setup();
    const { rerender } = hienThi();
    const o = screen.getByRole("searchbox", { name: "Tìm tài khoản" });
    await user.type(o, "an");
    await waitFor(() => expect(mockPush).toHaveBeenCalled());
    const ve = (url: string) => {
      mockSearchParams.mockReturnValue(new URLSearchParams(url));
      rerender(
        <QueryClientProvider client={createQueryClient()}>
          <TaiKhoanView />
        </QueryClientProvider>,
      );
    };
    ve("q=an");
    const sau = screen.getByRole("searchbox", { name: "Tìm tài khoản" });
    expect(sau).toBe(o);
    expect(sau).toHaveFocus();
    expect(sau).toHaveValue("an");
    // Xóa bộ lọc (URL đổi từ ngoài) thì ô trống lại
    ve("");
    expect(screen.getByRole("searchbox", { name: "Tìm tài khoản" })).toHaveValue("");
  });

  it("BQL không có ô lọc vai trò", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.queryByLabelText("Vai trò")).not.toBeInTheDocument();
    expect(screen.getByLabelText("Trạng thái")).toBeInTheDocument();
  });

  it("hiện cột Tòa theo tên tòa của cư dân (spec 0042, AC-11)", async () => {
    hienThi();
    expect(await screen.findByText("Tòa A, Tòa B")).toBeInTheDocument();
  });

  it("BQL lấy tòa từ GET /buildings, không gọi building-options, không có dòng gợi ý (spec 0043, AC-8)", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/buildings", expect.anything()));
    expect(get).not.toHaveBeenCalledWith("/api/v1/accounts/building-options");
    expect(screen.getByRole("combobox", { name: "Tòa" })).not.toHaveAttribute("aria-describedby");
    expect(screen.queryByText("Theo hồ sơ cư trú của cư dân")).not.toBeInTheDocument();
  });

  it("BQL có ô lọc Tòa gắn nhãn và gửi maToaNha trên URL cho API", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi("maToaNha=B");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.getByLabelText("Tòa")).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith("/api/v1/accounts", {
      params: { query: { page: 1, size: 20, maToaNha: "B" } },
    });
  });

  it("tòa ngoài phạm vi trả NOT_FOUND thì hiện nút Bỏ lọc tòa", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    mockSearchParams.mockReturnValue(new URLSearchParams("maToaNha=Z"));
    get.mockImplementation((duongDan: string) =>
      duongDan === "/api/v1/buildings"
        ? Promise.resolve(TOA)
        : Promise.reject(
            new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không tìm thấy dữ liệu yêu cầu" }),
          ),
    );
    render(
      <QueryClientProvider client={createQueryClient()}>
        <TaiKhoanView />
      </QueryClientProvider>,
    );
    const nut = await screen.findByRole("button", { name: "Bỏ lọc tòa" });
    await userEvent.setup().click(nut);
    expect(String(mockPush.mock.calls.at(-1)?.[0])).not.toContain("maToaNha");
  });
});

describe("Ô lọc Tòa của Admin (spec 0043)", () => {
  async function moOToa() {
    const user = userEvent.setup();
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    await user.click(o);
    await screen.findByRole("listbox");
    return { user, o };
  }

  function nhanLuaChon() {
    return screen.getAllByRole("option").map((lc) => lc.textContent);
  }

  it("ô Tòa nằm sau Vai trò, trước Tòa phụ trách và Trạng thái, lựa chọn đúng thứ tự server, chỉ gọi building-options (AC-4, AC-8)", async () => {
    const { container } = hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    const boLoc = within(screen.getByRole("search", { name: "Lọc tài khoản" }));
    const nhan = boLoc.getAllByRole("combobox").map((o) => o.id);
    const thuTu = ["Vai trò", "Tòa", "Tòa phụ trách", "Trạng thái"].map(
      (t) => screen.getByRole("combobox", { name: t }).id,
    );
    expect(nhan).toEqual(thuTu);
    await moOToa();
    expect(nhanLuaChon()).toEqual(["Tất cả", "Tòa Ánh Dương", "Tòa Bình Minh", "Chưa có hồ sơ"]);
    expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options");
    expect(get).not.toHaveBeenCalledWith("/api/v1/buildings", expect.anything());
    await userEvent.keyboard("{Escape}");
    await expectNoA11yViolations(container);
  });

  it("dòng gợi ý gắn bằng aria-describedby (AC-5)", async () => {
    hienThi();
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    expect(o).toHaveAccessibleDescription("Theo hồ sơ cư trú của cư dân");
  });

  it("chọn tòa ghi maToaNha và về trang 1, chọn Chưa có hồ sơ ghi chuaCoHoSo, Tất cả xóa cả hai (AC-4)", async () => {
    hienThi("page=3");
    const { user, o } = await moOToa();
    await user.click(screen.getByRole("option", { name: "Tòa Bình Minh" }));
    let url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toContain("maToaNha=A");
    expect(url).not.toContain("page=");

    await user.click(o);
    await user.click(await screen.findByRole("option", { name: "Chưa có hồ sơ" }));
    url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toContain("chuaCoHoSo=true");
    expect(url).not.toContain("maToaNha");
  });

  it("Tất cả và Xóa bộ lọc xóa cả maToaNha lẫn chuaCoHoSo (AC-4)", async () => {
    hienThi("maToaNha=A");
    const { user } = await moOToa();
    await user.click(screen.getByRole("option", { name: "Tất cả" }));
    let url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).not.toContain("maToaNha");
    expect(url).not.toContain("chuaCoHoSo");

    await user.click(screen.getByRole("button", { name: "Xóa bộ lọc" }));
    url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).not.toContain("maToaNha");
  });

  it("vừa Admin vừa BQL thì đi theo nhánh Admin (AC-4)", async () => {
    hoSo.vaiTro = ["QUAN_TRI_VIEN", "BAN_QUAN_LY"];
    hienThi();
    await screen.findByRole("combobox", { name: "Tòa" });
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    expect(get).not.toHaveBeenCalledWith("/api/v1/buildings", expect.anything());
  });

  it("hồ sơ chưa tải thì ô Tòa chưa hiện và không gọi nguồn tòa nào (AC-4, AC-8)", async () => {
    hoSo.vaiTro = null;
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.queryByRole("combobox", { name: "Tòa" })).not.toBeInTheDocument();
    expect(get).not.toHaveBeenCalledWith("/api/v1/accounts/building-options");
    expect(get).not.toHaveBeenCalledWith("/api/v1/buildings", expect.anything());
  });

  it("mã lạ trên URL thành lựa chọn tạm có hậu tố khi đã tải xong (AC-6)", async () => {
    hienThi("maToaNha=ZZ");
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    await waitFor(() => expect(o).toHaveTextContent("ZZ (không có trong danh sách)"));
    await moOToa();
    expect(nhanLuaChon()).toEqual([
      "Tất cả",
      "Tòa Ánh Dương",
      "Tòa Bình Minh",
      "ZZ (không có trong danh sách)",
      "Chưa có hồ sơ",
    ]);
  });

  it("phân biệt hoa thường: maToaNha=a khi có tòa A vẫn ra lựa chọn tạm (AC-6)", async () => {
    hienThi("maToaNha=a");
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    await waitFor(() => expect(o).toHaveTextContent("a (không có trong danh sách)"));
  });

  it("lúc danh sách tòa đang tải, lựa chọn tạm chỉ mang mã (AC-6)", async () => {
    hienThi("maToaNha=ZZ", () => new Promise(() => undefined));
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    expect(o).toHaveTextContent(/^ZZ$/);
  });

  it("có chuaCoHoSo=true thì ô hiện Chưa có hồ sơ, không có lựa chọn tạm (AC-6)", async () => {
    hienThi("maToaNha=ZZ&chuaCoHoSo=true");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    const { o } = await moOToa();
    expect(o).toHaveTextContent("Chưa có hồ sơ");
    expect(nhanLuaChon()).not.toContain("ZZ");
    expect(nhanLuaChon().some((n) => n?.startsWith("ZZ"))).toBe(false);
  });

  it("tải tòa lỗi thì ô vẫn có Tất cả và Chưa có hồ sơ, danh sách vẫn hiện, không báo lỗi riêng (AC-7)", async () => {
    hienThi("", () =>
      Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi máy chủ" })),
    );
    expect(await screen.findByRole("link", { name: "Nguyễn Văn An" })).toBeInTheDocument();
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    await moOToa();
    expect(nhanLuaChon()).toEqual(["Tất cả", "Chưa có hồ sơ"]);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("tải tòa lỗi thì lựa chọn tạm chỉ mang mã, không có hậu tố (AC-6, AC-7)", async () => {
    hienThi("maToaNha=ZZ", () =>
      Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi máy chủ" })),
    );
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    await moOToa();
    expect(nhanLuaChon()).toEqual(["Tất cả", "ZZ", "Chưa có hồ sơ"]);
  });

  it("Xóa bộ lọc khi đang lọc Chưa có hồ sơ thì bỏ chuaCoHoSo (AC-4)", async () => {
    const user = userEvent.setup();
    hienThi("chuaCoHoSo=true");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await user.click(screen.getByRole("button", { name: "Xóa bộ lọc" }));
    const url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).not.toContain("chuaCoHoSo");
    expect(url).not.toContain("maToaNha");
  });

  it("BQL: lúc danh sách tòa đang tải, mã trên URL hiện thành lựa chọn tạm chỉ mang mã (AC-6)", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    mockSearchParams.mockReturnValue(new URLSearchParams("maToaNha=ZZ"));
    get.mockImplementation((duongDan: string) =>
      duongDan === "/api/v1/buildings"
        ? new Promise(() => undefined)
        : Promise.resolve({ items: DONG, page: 1, size: 20, totalItems: 3, totalPages: 1 }),
    );
    render(
      <QueryClientProvider client={createQueryClient()}>
        <TaiKhoanView />
      </QueryClientProvider>,
    );
    const o = await screen.findByRole("combobox", { name: "Tòa" });
    expect(o).toHaveTextContent(/^ZZ$/);
  });
});

describe("Ô lọc và cột Tòa phụ trách của Admin (spec 0044)", () => {
  async function moOPhuTrach() {
    const user = userEvent.setup();
    const o = await screen.findByRole("combobox", { name: "Tòa phụ trách" });
    await user.click(o);
    await screen.findByRole("listbox");
    return { user, o };
  }

  function nhanLuaChon() {
    return screen.getAllByRole("option").map((lc) => lc.textContent);
  }

  it("ô nằm ngay sau ô Tòa, lựa chọn đúng thứ tự, dòng gợi ý gắn bằng aria-describedby; axe sạch (AC-6, AC-7)", async () => {
    const { container } = hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    const o = screen.getByRole("combobox", { name: "Tòa phụ trách" });
    expect(o).toHaveAccessibleDescription("Theo phân công của nhân viên");
    await moOPhuTrach();
    expect(nhanLuaChon()).toEqual(["Tất cả", "Tòa Ánh Dương", "Tòa Bình Minh", "Chưa được gán tòa"]);
    await userEvent.keyboard("{Escape}");
    await expectNoA11yViolations(container);
  });

  it("gửi maToaNhaPhuTrach và chuaPhanCongToa trên URL cho API (AC-6)", async () => {
    hienThi("maToaNhaPhuTrach=A");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(get).toHaveBeenCalledWith("/api/v1/accounts", {
      params: { query: { page: 1, size: 20, maToaNhaPhuTrach: "A" } },
    });
  });

  it("chọn tòa ghi maToaNhaPhuTrach và về trang 1, Chưa được gán tòa ghi chuaPhanCongToa, Tất cả xóa cả hai (AC-6)", async () => {
    hienThi("page=3&maToaNha=A");
    const { user, o } = await moOPhuTrach();
    await user.click(screen.getByRole("option", { name: "Tòa Bình Minh" }));
    let url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toContain("maToaNhaPhuTrach=A");
    expect(url).toContain("maToaNha=A");
    expect(url).not.toContain("page=");

    await user.click(o);
    await user.click(await screen.findByRole("option", { name: "Chưa được gán tòa" }));
    url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toContain("chuaPhanCongToa=true");
    expect(url).not.toContain("maToaNhaPhuTrach");
  });

  it("chọn Tất cả xóa cả maToaNhaPhuTrach lẫn chuaPhanCongToa, giữ maToaNha (AC-6)", async () => {
    hienThi("maToaNha=A&maToaNhaPhuTrach=A");
    const { user } = await moOPhuTrach();
    await user.click(screen.getByRole("option", { name: "Tất cả" }));
    const url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).not.toContain("maToaNhaPhuTrach");
    expect(url).not.toContain("chuaPhanCongToa");
    expect(url).toContain("maToaNha=A");
  });

  it("Xóa bộ lọc xóa cả hai tham số mới cùng tham số cũ (AC-6)", async () => {
    const user = userEvent.setup();
    hienThi("maToaNhaPhuTrach=A&vaiTro=KY_THUAT");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await user.click(screen.getByRole("button", { name: "Xóa bộ lọc" }));
    let url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).toBe("/tai-khoan");

    mockPush.mockClear();
    hienThi("chuaPhanCongToa=true");
    await user.click((await screen.findAllByRole("button", { name: "Xóa bộ lọc" })).at(-1)!);
    url = String(mockPush.mock.calls.at(-1)?.[0]);
    expect(url).not.toContain("chuaPhanCongToa");
  });

  it("BQL không có ô và cột Tòa phụ trách (AC-6, AC-10)", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.queryByRole("combobox", { name: "Tòa phụ trách" })).not.toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Tòa phụ trách" })).not.toBeInTheDocument();
  });

  it("hồ sơ chưa tải thì ô và cột chưa hiện (AC-6, AC-10)", async () => {
    hoSo.vaiTro = null;
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.queryByRole("combobox", { name: "Tòa phụ trách" })).not.toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Tòa phụ trách" })).not.toBeInTheDocument();
  });

  it("mã lạ thành lựa chọn tạm đặt sau các tòa, có hậu tố khi đã tải xong; phân biệt hoa thường (AC-8)", async () => {
    hienThi("maToaNhaPhuTrach=a");
    const o = await screen.findByRole("combobox", { name: "Tòa phụ trách" });
    await waitFor(() => expect(o).toHaveTextContent("a (không có trong danh sách)"));
    await moOPhuTrach();
    expect(nhanLuaChon()).toEqual([
      "Tất cả",
      "Tòa Ánh Dương",
      "Tòa Bình Minh",
      "a (không có trong danh sách)",
      "Chưa được gán tòa",
    ]);
  });

  it("lúc danh sách tòa đang tải, lựa chọn tạm chỉ mang mã (AC-8)", async () => {
    hienThi("maToaNhaPhuTrach=ZZ", () => new Promise(() => undefined));
    const o = await screen.findByRole("combobox", { name: "Tòa phụ trách" });
    expect(o).toHaveTextContent(/^ZZ$/);
  });

  it("có chuaPhanCongToa=true thì ô hiện Chưa được gán tòa, không có lựa chọn tạm (AC-8)", async () => {
    hienThi("maToaNhaPhuTrach=ZZ&chuaPhanCongToa=true");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    const { o } = await moOPhuTrach();
    expect(o).toHaveTextContent("Chưa được gán tòa");
    expect(nhanLuaChon().some((n) => n?.startsWith("ZZ"))).toBe(false);
  });

  it("hai ô dùng chung một lần gọi building-options (AC-9)", async () => {
    hienThi();
    await screen.findByRole("combobox", { name: "Tòa phụ trách" });
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    expect(get.mock.calls.filter(([duongDan]) => duongDan === "/api/v1/accounts/building-options")).toHaveLength(1);
  });

  it("tải tòa lỗi thì ô vẫn có Tất cả và Chưa được gán tòa, danh sách vẫn hiện, không báo lỗi riêng (AC-9)", async () => {
    hienThi("", () =>
      Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi máy chủ" })),
    );
    expect(await screen.findByRole("link", { name: "Nguyễn Văn An" })).toBeInTheDocument();
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    await moOPhuTrach();
    expect(nhanLuaChon()).toEqual(["Tất cả", "Chưa được gán tòa"]);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("cột Tòa phụ trách nằm ngay sau cột Tòa, hiện đủ ba trường hợp (AC-10, AC-11)", async () => {
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    const tieuDe = screen.getAllByRole("columnheader").map((th) => th.textContent);
    expect(tieuDe.indexOf("Tòa phụ trách")).toBe(tieuDe.indexOf("Tòa") + 1);
    const o = (ten: string) => {
      const dong = screen.getByRole("row", { name: new RegExp(ten) });
      return within(dong).getAllByRole("cell")[tieuDe.indexOf("Tòa phụ trách")];
    };
    expect(o("Nguyễn Văn An")).toHaveTextContent("Tòa Ánh Dương, Tòa Bình Minh");
    expect(o("Trần Thị Bình")).toHaveTextContent(/^Chưa được gán$/);
    expect(o("Lê Văn Cường")).toHaveTextContent(/^—$/);
  });
});

describe("Ẩn hiện cột (spec 0046)", () => {
  const tieuDe = () => screen.getAllByRole("columnheader").map((th) => th.textContent);
  const moMenu = async (user: ReturnType<typeof userEvent.setup>) =>
    user.click(await screen.findByRole("button", { name: /^Cột/ }));
  const mucCot = () => screen.getAllByRole("menuitemcheckbox").map((m) => m.textContent);

  it("Admin ẩn Email và Tòa, vẽ lại vẫn giữ, người khác không bị ảnh hưởng (AC-1, AC-5, AC-7, AC-8)", async () => {
    const user = userEvent.setup();
    const lan1 = hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await moMenu(user);
    expect(mucCot()).toEqual([
      "Số điện thoại",
      "Email",
      "Tòa",
      "Tòa phụ trách",
      "Vai trò",
      "Trạng thái",
      "Đăng nhập gần nhất",
    ]);
    await user.click(screen.getByRole("menuitemcheckbox", { name: "Email" }));
    await user.click(screen.getByRole("menuitemcheckbox", { name: "Tòa" }));
    await user.keyboard("{Escape}");
    expect(await screen.findByRole("button", { name: "Cột (ẩn 2)" })).toBeInTheDocument();
    expect(tieuDe()).toHaveLength(6);
    expect(mockPush).not.toHaveBeenCalled();
    lan1.unmount();

    const lan2 = hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(tieuDe()).toHaveLength(6);
    lan2.unmount();

    hoSo.maNguoiDung = "ND00000002";
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(tieuDe()).toHaveLength(8);
  });

  it("BQL có sáu mục; Tòa phụ trách đã lưu không được đếm, Họ tên đã lưu vẫn hiện (AC-1, AC-2, AC-5)", async () => {
    hoSo.vaiTro = ["BAN_QUAN_LY"];
    window.localStorage.setItem("chungcu:cot-an:tai-khoan:ND00000001", '["hoTen","toaNhaPhuTrach","email"]');
    const user = userEvent.setup();
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(tieuDe()).toContain("Họ tên");
    expect(screen.getByRole("button", { name: "Cột (ẩn 1)" })).toBeInTheDocument();
    await moMenu(user);
    expect(mucCot()).toHaveLength(6);
    expect(mucCot()).not.toContain("Tòa phụ trách");
  });

  it("ẩn cột Vai trò khi đang lọc theo vai trò không đổi URL, không gọi thêm API (AC-12)", async () => {
    const user = userEvent.setup();
    hienThi("vaiTro=KY_THUAT");
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    await waitFor(() => expect(get).toHaveBeenCalledWith("/api/v1/accounts/building-options"));
    const soLan = get.mock.calls.length;
    await moMenu(user);
    await user.click(screen.getByRole("menuitemcheckbox", { name: "Vai trò" }));
    expect(get.mock.calls).toHaveLength(soLan);
    expect(mockPush).not.toHaveBeenCalled();
    expect(mockReplace).not.toHaveBeenCalled();
  });
});

describe("Ẩn hết cột trên /tai-khoan (spec 0046)", () => {
  const khoa = "chungcu:cot-an:tai-khoan:ND00000001";
  const tieuDe = () => screen.getAllByRole("columnheader").map((th) => th.textContent);
  const cho = () => screen.findByRole("link", { name: "Nguyễn Văn An" });

  it("mặc định đủ cột, ẩn hết thì còn Họ tên, giữ qua trang và bộ lọc, Hiện tất cả đưa về đủ (AC-2, AC-3, AC-6, AC-7)", async () => {
    const user = userEvent.setup();
    const lan1 = hienThi();
    await cho();
    expect(tieuDe()).toHaveLength(8);
    await user.click(screen.getByRole("button", { name: "Cột" }));
    for (const muc of screen.getAllByRole("menuitemcheckbox")) await user.click(muc);
    await user.keyboard("{Escape}");
    expect(tieuDe()).toEqual(["Họ tên"]);
    const dong = screen.getByRole("row", { name: /Nguyễn Văn An/ });
    expect(within(dong).getAllByRole("cell")).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Cột (ẩn 7)" })).toBeInTheDocument();
    lan1.unmount();

    hienThi("page=2&size=10&trangThai=Ho%E1%BA%A1t+%C4%91%E1%BB%99ng");
    await cho();
    expect(tieuDe()).toEqual(["Họ tên"]);
    await user.click(screen.getByRole("button", { name: "Cột (ẩn 7)" }));
    await user.click(screen.getByRole("menuitem", { name: "Hiện tất cả cột" }));
    await user.keyboard("{Escape}");
    expect(tieuDe()).toHaveLength(8);
    expect(window.localStorage.getItem(khoa)).toBeNull();
    expect(mockPush).not.toHaveBeenCalled();
  });
});
