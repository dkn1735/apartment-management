import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import { expectNoA11yViolations } from "@/test/axe";
import { mockPathname, mockPush, mockSearchParams } from "@/test/next-navigation";
import { TaiKhoanView } from "./tai-khoan-view";

const get = vi.hoisted(() => vi.fn());
// vaiTro null giả lập lúc hồ sơ chưa tải xong
const hoSo = vi.hoisted(() => ({ vaiTro: ["BAN_QUAN_LY"] as string[] | null }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: hoSo.vaiTro ? { vaiTro: hoSo.vaiTro, maNguoiDung: "ND00000002" } : undefined }),
}));

const TEN_O = "Hiện cả cư dân cũ";
const GOI_Y = "Cư dân đã rời tòa hơn 90 ngày";
const CAU_NHAC = "Cư dân đã rời tòa hơn 90 ngày đang được ẩn.";

function cay() {
  return (
    <QueryClientProvider client={createQueryClient()}>
      <TaiKhoanView />
    </QueryClientProvider>
  );
}

/** Danh sách luôn rỗng, đủ để thấy cả ô lọc lẫn khung rỗng. */
function hienThi(url = "") {
  mockSearchParams.mockReturnValue(new URLSearchParams(url));
  return render(cay());
}

const urlCuoi = () => new URL(String(mockPush.mock.calls.at(-1)?.[0]), "http://test");
const choKhungRong = () => screen.findByText(/^(Chưa có tài khoản nào|Không có tài khoản nào khớp bộ lọc)$/);

beforeEach(() => {
  get.mockReset();
  get.mockImplementation((duongDan: string) =>
    Promise.resolve(
      duongDan === "/api/v1/accounts/building-options"
        ? []
        : { items: [], page: 1, size: 20, totalItems: 0, totalPages: 0 },
    ),
  );
  mockPush.mockClear();
  mockPathname.mockReturnValue("/tai-khoan");
  hoSo.vaiTro = ["BAN_QUAN_LY"];
  window.localStorage.clear();
});

describe("Ô Hiện cả cư dân cũ (spec 0047)", () => {
  it("BQL thấy ô chưa đánh dấu, có nhãn và gợi ý (AC-8, AC-10)", async () => {
    hienThi();
    const o = await screen.findByRole("checkbox", { name: TEN_O });
    expect(o).not.toBeChecked();
    expect(o).toHaveAccessibleDescription(GOI_Y);
  });

  it.each([[["QUAN_TRI_VIEN"]], [["QUAN_TRI_VIEN", "BAN_QUAN_LY"]], [null]])(
    "Admin và lúc hồ sơ chưa tải không thấy ô: %j (AC-6, AC-8)",
    async (vaiTro) => {
      hoSo.vaiTro = vaiTro;
      hienThi();
      await choKhungRong();
      expect(screen.queryByRole("checkbox", { name: TEN_O })).not.toBeInTheDocument();
    },
  );

  it("đánh dấu bằng phím cách thì ghi URL, về trang 1, giữ bộ lọc khác, thêm lịch sử (AC-8, AC-10)", async () => {
    const user = userEvent.setup();
    hienThi("page=3&q=an");
    const o = await screen.findByRole("checkbox", { name: TEN_O });
    o.focus();
    await user.keyboard(" ");
    expect(urlCuoi().searchParams.get("hienCuDanCu")).toBe("true");
    expect(urlCuoi().searchParams.get("q")).toBe("an");
    expect(urlCuoi().searchParams.has("page")).toBe(false);
  });

  it("bấm vào nhãn khi đang đánh dấu thì xóa tham số (AC-8, AC-10)", async () => {
    const user = userEvent.setup();
    hienThi("hienCuDanCu=true&trangThai=T%E1%BA%A1m+kh%C3%B3a");
    expect(await screen.findByRole("checkbox", { name: TEN_O })).toBeChecked();
    await user.click(screen.getByText(TEN_O, { selector: "label" }));
    expect(urlCuoi().searchParams.has("hienCuDanCu")).toBe(false);
    expect(urlCuoi().searchParams.get("trangThai")).toBe("Tạm khóa");
  });

  it("gửi hienCuDanCu trên URL cho API, và chỉ đánh dấu khi đúng chữ true (AC-8)", async () => {
    hienThi("hienCuDanCu=TRUE");
    expect(await screen.findByRole("checkbox", { name: TEN_O })).not.toBeChecked();
    expect(get).toHaveBeenCalledWith("/api/v1/accounts", {
      params: { query: { page: 1, size: 20, hienCuDanCu: "TRUE" } },
    });
  });

  it.each([["BAN_QUAN_LY"], ["QUAN_TRI_VIEN"]])(
    "Xóa bộ lọc hiện cả khi chỉ có hienCuDanCu, với %s (AC-8)",
    async (vaiTro) => {
      hoSo.vaiTro = [vaiTro];
      const user = userEvent.setup();
      hienThi("hienCuDanCu=true");
      await user.click(await screen.findByRole("button", { name: "Xóa bộ lọc" }));
      expect(urlCuoi().searchParams.has("hienCuDanCu")).toBe(false);
      // Admin không bị giao diện tự bỏ tham số (AC-6)
      expect(mockPush).toHaveBeenCalledTimes(1);
    },
  );
});

describe("Khung rỗng khi cư dân cũ đang ẩn (spec 0047)", () => {
  it("có câu nhắc và nút; bấm nút giữ từ khóa, bộ lọc và chuyển focus về ô (AC-9, AC-10)", async () => {
    const user = userEvent.setup();
    const { container, rerender } = hienThi("q=0900000016&maToaNha=B");
    await choKhungRong();
    expect(screen.getByText(CAU_NHAC)).toBeInTheDocument();
    await expectNoA11yViolations(container);

    screen.getByRole("button", { name: TEN_O }).focus();
    await user.keyboard("{Enter}");
    expect(urlCuoi().searchParams.get("hienCuDanCu")).toBe("true");
    expect(urlCuoi().searchParams.get("q")).toBe("0900000016");
    expect(urlCuoi().searchParams.get("maToaNha")).toBe("B");
    const o = screen.getByRole("checkbox", { name: TEN_O });
    expect(o).toHaveFocus();

    mockSearchParams.mockReturnValue(urlCuoi().searchParams);
    rerender(cay());
    await waitFor(() => expect(screen.queryByText(CAU_NHAC)).not.toBeInTheDocument());
  });

  it("không lọc gì thì tiêu đề vẫn là Chưa có tài khoản nào, kèm câu nhắc (AC-9)", async () => {
    hienThi();
    expect(await screen.findByText(CAU_NHAC)).toBeInTheDocument();
    expect(screen.getByText("Chưa có tài khoản nào")).toBeInTheDocument();
  });

  it.each([
    ["đã bật hiện", ["BAN_QUAN_LY"], "hienCuDanCu=true"],
    ["lọc Chưa có hồ sơ", ["BAN_QUAN_LY"], "chuaCoHoSo=true"],
    ["Admin", ["QUAN_TRI_VIEN"], ""],
    ["hồ sơ chưa tải", null, ""],
  ])("không nhắc khi %s (AC-9)", async (_ten, vaiTro, url) => {
    hoSo.vaiTro = vaiTro;
    hienThi(url);
    await choKhungRong();
    expect(screen.queryByText(CAU_NHAC)).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: TEN_O })).not.toBeInTheDocument();
  });

  it("chỉ bật hiện thì không tính là đang lọc (AC-9)", async () => {
    hienThi("hienCuDanCu=true");
    expect(await screen.findByText("Chưa có tài khoản nào")).toBeInTheDocument();
  });
});
