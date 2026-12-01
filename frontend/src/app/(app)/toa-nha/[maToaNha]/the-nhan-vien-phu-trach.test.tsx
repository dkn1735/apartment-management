import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { NhanVienToaNha } from "@/lib/toa-nha";
import { expectNoA11yViolations } from "@/test/axe";
import { TheNhanVienPhuTrach } from "./the-nhan-vien-phu-trach";

const get = vi.hoisted(() => vi.fn());

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const CO_BQL: NhanVienToaNha[] = [
  {
    maNguoiDung: "ND00000002",
    hoTen: "Nguyễn Quản Lý",
    vaiTro: ["BAN_QUAN_LY", "BAO_VE"],
    trangThaiTaiKhoan: "Hoạt động",
    ganLuc: "2026-11-30T18:00:00Z", // 01/12/2026 giờ Việt Nam (UTC+7)
  },
];

const KHONG_CO_BQL: NhanVienToaNha[] = [
  {
    maNguoiDung: "ND00000003",
    hoTen: "Trần Kỹ Thuật",
    vaiTro: ["KY_THUAT"],
    trangThaiTaiKhoan: "Tạm khóa",
    ganLuc: "2026-11-16T01:00:00Z",
  },
];

function hienThi() {
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <TheNhanVienPhuTrach ma="A" />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  get.mockReset();
});

describe("Thẻ Nhân viên phụ trách (spec 0022, AC-16, AC-17)", () => {
  it("mảng rỗng chỉ hiện Chưa có nhân viên phụ trách, không hiện dòng nhắc; axe sạch", async () => {
    get.mockResolvedValue([]);
    const { container } = hienThi();
    expect(await screen.findByText("Chưa có nhân viên phụ trách")).toBeInTheDocument();
    expect(screen.queryByText("Chưa có Ban quản lý phụ trách tòa này")).not.toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("không có BAN_QUAN_LY thì hiện dòng nhắc phía trên bảng; hiện nhiều vai trò và ngày giờ Việt Nam", async () => {
    get.mockResolvedValue(KHONG_CO_BQL);
    const { container } = hienThi();
    expect(await screen.findByText("Chưa có Ban quản lý phụ trách tòa này")).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Trần Kỹ Thuật" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Kỹ thuật" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Tạm khóa" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "16/11/2026" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("có BAN_QUAN_LY thì không hiện dòng nhắc, bảng có caption và đủ cột; axe sạch", async () => {
    get.mockResolvedValue(CO_BQL);
    const { container } = hienThi();
    expect(await screen.findByRole("cell", { name: "Nguyễn Quản Lý" })).toBeInTheDocument();
    expect(screen.queryByText("Chưa có Ban quản lý phụ trách tòa này")).not.toBeInTheDocument();
    expect(screen.getByRole("table", { name: "Danh sách nhân viên phụ trách tòa nhà" })).toBeInTheDocument();
    for (const cot of ["Họ tên", "Vai trò", "Trạng thái tài khoản", "Phụ trách từ"]) {
      expect(screen.getByRole("columnheader", { name: cot })).toBeInTheDocument();
    }
    expect(screen.getByRole("cell", { name: "Ban quản lý, Bảo vệ" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Hoạt động" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "01/12/2026" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("tải lỗi hiện câu lỗi và nút Thử lại", async () => {
    get
      .mockRejectedValueOnce(new ApiError({ status: 400, errorCode: "VALIDATION_FAILED", message: "x", errors: [] }))
      .mockResolvedValueOnce(CO_BQL);
    const { user } = hienThi();
    expect(await screen.findByText("Không tải được danh sách nhân viên phụ trách")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByRole("cell", { name: "Nguyễn Quản Lý" })).toBeInTheDocument();
  });
});
