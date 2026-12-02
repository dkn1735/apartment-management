import { QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import type { PageResponse } from "@/lib/api/page";
import {
  hanThanhToanMacDinh,
  type KetQuaTinhPhiResponse,
  type KiemTraTinhPhiResponse,
  type ThongBaoPhiTomTat,
} from "@/lib/thong-bao-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { TinhPhiKyView } from "./tinh-phi-ky-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const replace = vi.hoisted(() => vi.fn());
const routerState = vi.hoisted(() => ({ search: "ky=2025-01" }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => new URLSearchParams(routerState.search),
  useRouter: () => ({ push, replace }),
  usePathname: () => "/thong-bao-phi/tinh-phi",
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

const KIEM_TRA_MAU: KiemTraTinhPhiResponse = {
  kyTinhPhi: "2025-01",
  soCanCanLap: 13,
  soCanDuocTinh: 12,
  soCoGhiChu: 2,
  soBanNhap: 10,
  soDaPhatHanh: 1,
  khoanThieuGia: [],
  canBoQua: [
    { maCanHo: "A-0101", maToaNha: "A", lyDo: "DA_PHAT_HANH" },
    { maCanHo: "A-0102", maToaNha: "A", lyDo: "CHO_XAC_MINH" },
    { maCanHo: "B-0201", maToaNha: "B", lyDo: "CO_THE_TINH_LAI" },
  ],
};

const DANH_SACH_MAU: PageResponse<ThongBaoPhiTomTat> = {
  items: [
    {
      maThongBaoPhi: "TBP00000001",
      maCanHo: "A-0201",
      maToaNha: "A",
      kyTinhPhi: "2025-01",
      tongTienPhaiThu: 1250000,
      soTienDaThu: 0,
      duNoConLai: 1250000,
      hanThanhToan: "2025-02-15",
      trangThaiPhatHanh: "Bản nháp",
      trangThaiThanhToan: "Chưa thanh toán",
      coGhiChu: true,
      tinhLuc: "2025-02-01T02:00:00Z",
    },
  ],
  page: 1,
  size: 20,
  totalItems: 1,
  totalPages: 1,
};

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <TinhPhiKyView />
    </QueryClientProvider>,
  );
}

describe("TinhPhiKyView (spec 0024 AC-22, spec 0025 AC-16)", () => {
  beforeEach(() => {
    get.mockReset();
    post.mockReset();
    push.mockReset();
    replace.mockReset();
    routerState.search = "ky=2025-01";
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/billing-notices/calculate/check") return Promise.resolve(KIEM_TRA_MAU);
      if (url === "/api/v1/billing-notices") return Promise.resolve(DANH_SACH_MAU);
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });
  });

  it("hiển thị link quay về tra cứu, khối kiểm tra dữ liệu, bảng thông báo và đạt WCAG AA", async () => {
    const { container } = renderView();

    expect(screen.getByRole("link", { name: /Quay lại thông báo phí/ })).toHaveAttribute("href", "/thong-bao-phi");
    expect(await screen.findByText(/2 căn thiếu chỉ số của kỳ này/)).toBeInTheDocument();
    const bangBoQua = screen.getByRole("table", { name: "Danh sách căn bị bỏ qua" });
    expect(within(bangBoQua).getByText("Đã phát hành")).toBeInTheDocument();
    expect(within(bangBoQua).getByText("Còn chỉ số chờ xác minh")).toBeInTheDocument();
    expect(within(bangBoQua).getByText("Chỉ số có thể bị tính lại")).toBeInTheDocument();

    const linkMa = screen.getByRole("link", { name: "TBP00000001" });
    expect(linkMa).toHaveAttribute("href", "/thong-bao-phi/TBP00000001");
    expect(screen.getByText("Có ghi chú")).toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("chọn kỳ hợp lệ cập nhật URL; nhập sai định dạng báo lỗi và không gọi API", async () => {
    renderView();
    await screen.findByText("TBP00000001");

    const inputKy = screen.getByLabelText("Kỳ tính phí");
    const callsBefore = get.mock.calls.length;

    fireEvent.change(inputKy, { target: { value: "2025-13" } });
    expect(screen.getByText("Nhập kỳ dạng YYYY-MM, ví dụ 2026-11")).toBeInTheDocument();
    expect(inputKy).toHaveAttribute("aria-invalid", "true");
    expect(push).not.toHaveBeenCalled();
    expect(get.mock.calls.length).toBe(callsBefore);

    fireEvent.change(inputKy, { target: { value: "2025-02" } });
    expect(push).toHaveBeenCalledWith("/thong-bao-phi/tinh-phi?ky=2025-02", { scroll: false });
  });

  it("tắt nút tính phí và hiện link /bieu-phi khi thiếu biểu phí", async () => {
    get.mockImplementation((url: string) => {
      if (url === "/api/v1/billing-notices/calculate/check") {
        return Promise.resolve({
          ...KIEM_TRA_MAU,
          khoanThieuGia: ["PHI_QUAN_LY", "DIEN"],
        });
      }
      if (url === "/api/v1/billing-notices")
        return Promise.resolve({ ...DANH_SACH_MAU, items: [], totalItems: 0, totalPages: 0 });
      return Promise.reject(new Error(`Unexpected GET ${url}`));
    });

    renderView();

    expect(await screen.findByText("Chưa có biểu phí cho: Phí quản lý, Điện sinh hoạt")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Đi tới Biểu phí/ })).toHaveAttribute("href", "/bieu-phi");
    expect(screen.getByRole("button", { name: /Tính phí kỳ 01\/2025/ })).toBeDisabled();
    expect(screen.getByText("Kỳ này chưa có thông báo phí")).toBeInTheDocument();
  });

  it("hộp thoại tính phí kiểm hạn, gửi API, đóng, trả focus và báo tóm tắt qua aria-live", async () => {
    const user = userEvent.setup();
    const ketQua: KetQuaTinhPhiResponse = {
      kyTinhPhi: "2025-01",
      hanThanhToan: hanThanhToanMacDinh(),
      tinhLuc: "2026-12-02T02:00:00Z",
      soTao: 10,
      soCapNhat: 2,
      soXoa: 1,
      soBoQua: 1,
      soCoGhiChu: 0,
      tongTienPhaiThu: 15000000,
      canBoQua: [],
    };
    post.mockResolvedValueOnce(ketQua);

    renderView();
    const triggerBtn = await screen.findByRole("button", { name: /Tính phí kỳ 01\/2025/ });
    await waitFor(() => expect(triggerBtn).toBeEnabled());

    await user.click(triggerBtn);
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByLabelText(/Hạn thanh toán/)).toHaveValue(hanThanhToanMacDinh());

    const inputHan = within(dialog).getByLabelText(/Hạn thanh toán/);
    fireEvent.change(inputHan, { target: { value: "2020-01-01" } });
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận tính phí" }));
    expect(await within(dialog).findByText("Hạn thanh toán phải sau hôm nay")).toBeInTheDocument();
    expect(post).not.toHaveBeenCalled();

    const hanHopLe = hanThanhToanMacDinh();
    fireEvent.change(inputHan, { target: { value: hanHopLe } });
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận tính phí" }));

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/billing-notices/calculate", {
        body: { kyTinhPhi: "2025-01", hanThanhToan: hanHopLe },
      }),
    );

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(await screen.findByText("Đã tạo 10, cập nhật 2, xóa 1 thông báo; bỏ qua 1 căn")).toBeInTheDocument();
    await waitFor(() => expect(triggerBtn).toHaveFocus());
  });

  it("mở trực tiếp URL có kỳ sai định dạng báo lỗi ô kỳ, không gọi API và không treo skeleton", () => {
    routerState.search = "ky=abc";
    const { container } = renderView();

    const kyInput = screen.getByLabelText("Kỳ tính phí");
    expect(screen.getByText("Nhập kỳ dạng YYYY-MM, ví dụ 2026-11")).toBeInTheDocument();
    expect(kyInput).toHaveAttribute("aria-invalid", "true");
    expect(get).not.toHaveBeenCalled();
    expect(screen.queryByText("Đang tải dữ liệu kiểm tra")).not.toBeInTheDocument();
    expect(screen.queryByText("Đang tải")).not.toBeInTheDocument();
    expect(container.querySelector('[aria-busy="true"]')).toBeNull();
  });
});
