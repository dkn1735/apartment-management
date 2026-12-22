import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TaiKhoanTomTat } from "@/lib/tai-khoan";
import { expectNoA11yViolations } from "@/test/axe";
import { mockPathname, mockPush, mockReplace, mockSearchParams } from "@/test/next-navigation";
import { TaiKhoanView } from "./tai-khoan-view";

const get = vi.hoisted(() => vi.fn());
const hoSo = vi.hoisted(() => ({ vaiTro: ["QUAN_TRI_VIEN"] as string[] }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { vaiTro: hoSo.vaiTro } }),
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

function hienThi(url = "") {
  mockSearchParams.mockReturnValue(new URLSearchParams(url));
  get.mockImplementation((duongDan: string) =>
    duongDan === "/api/v1/buildings"
      ? Promise.resolve(TOA)
      : Promise.resolve({ items: DONG, page: 1, size: 20, totalItems: 1, totalPages: 1 }),
  );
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

  it("Admin không có ô lọc Tòa (spec 0042, AC-11)", async () => {
    hienThi();
    await screen.findByRole("link", { name: "Nguyễn Văn An" });
    expect(screen.queryByLabelText("Tòa")).not.toBeInTheDocument();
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
