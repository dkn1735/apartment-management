import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { GiaoDichDoiSoat, KetQuaChayDoiSoat, TongGiaoDichDoiSoat } from "@/lib/doi-soat";
import { expectNoA11yViolations } from "@/test/axe";
import { DoiSoatView } from "./doi-soat-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const searchParamsState = vi.hoisted(() => ({ current: new URLSearchParams() }));
const routerReplace = vi.hoisted(() => vi.fn());

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParamsState.current,
  useRouter: () => ({ replace: routerReplace }),
  usePathname: () => "/doi-soat",
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post, PUT: put }, api: (p: Promise<unknown>) => p };
});

const GD_KHOP: GiaoDichDoiSoat = {
  maGiaoDich: "GD00000001",
  soPhieu: "PT00000001",
  thamChieu: "PT00000001",
  maThongBaoPhi: "TBP00000001",
  kyTinhPhi: "2026-11",
  maCanHo: "A-0101",
  maToaNha: "A",
  phuongThuc: "Tiền mặt",
  soTien: 500000,
  thoiGianGiaoDich: "2026-12-01T03:00:00Z",
  trangThaiGiaoDich: "Đang xác minh",
  ketQuaDoiSoat: "Khớp",
  duNoHienTai: 500000,
  maCuDan: "CD00000001",
  hoTenNguoiNop: "Nguyễn Văn A",
  maKeToanThu: "KT00000001",
  hoTenKeToanThu: "Lê Kế Toán",
};

const GD_CHENH_LECH: GiaoDichDoiSoat = {
  ...GD_KHOP,
  maGiaoDich: "GD00000002",
  soPhieu: "PT00000002",
  thamChieu: "PT00000002",
  soTien: 300000,
  ketQuaDoiSoat: "Chênh lệch",
};

const GD_CHO: GiaoDichDoiSoat = {
  ...GD_KHOP,
  maGiaoDich: "GD00000003",
  soPhieu: "PT00000003",
  thamChieu: "PT00000003",
  ketQuaDoiSoat: "Chờ đối soát",
};

const GD_THANH_CONG: GiaoDichDoiSoat = {
  ...GD_KHOP,
  maGiaoDich: "GD00000004",
  soPhieu: "PT00000004",
  thamChieu: "PT00000004",
  trangThaiGiaoDich: "Thành công",
  duNoHienTai: null,
};

function mockMacDinh(items: GiaoDichDoiSoat[] = [GD_KHOP, GD_CHENH_LECH, GD_CHO]) {
  get.mockImplementation((url: string) => {
    if (url === "/api/v1/buildings") {
      return Promise.resolve({
        items: [{ maToaNha: "A", tenToaNha: "Tòa A" }],
        page: 1,
        size: 100,
        totalItems: 1,
        totalPages: 1,
      });
    }
    if (url === "/api/v1/reconciliation/transactions/summary") {
      const tong: TongGiaoDichDoiSoat = { soGiaoDich: items.length, tongTien: items.reduce((s, i) => s + i.soTien, 0) };
      return Promise.resolve(tong);
    }
    if (url === "/api/v1/reconciliation/transactions") {
      return Promise.resolve({ items, page: 1, size: 20, totalItems: items.length, totalPages: 1 });
    }
    return Promise.resolve({});
  });
}

function renderView() {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <DoiSoatView />
    </QueryClientProvider>,
  );
}

describe("DoiSoatView (spec 0027, AC-20, AC-21, AC-24)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchParamsState.current = new URLSearchParams();
  });

  it("mở mặc định với trạng thái Đang xác minh, hiện ô tổng và đạt chuẩn a11y", async () => {
    mockMacDinh();
    const { container } = renderView();

    await waitFor(() => expect(screen.getByText("PT00000001")).toBeInTheDocument());
    expect(get).toHaveBeenCalledWith(
      "/api/v1/reconciliation/transactions",
      expect.objectContaining({
        params: {
          query: expect.objectContaining({
            trangThaiGiaoDich: ["Đang xác minh"],
          }),
        },
      }),
    );

    expect(screen.getByText("Số giao dịch")).toBeInTheDocument();
    expect(screen.getByText("Tổng tiền")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Xác nhận GD00000003" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Xác nhận GD00000001" })).toBeInTheDocument();

    await expectNoA11yViolations(container);
  });

  it("bấm Chạy đối soát cập nhật vùng aria-live với 4 số đếm", async () => {
    mockMacDinh();
    const ketQua: KetQuaChayDoiSoat = {
      soGiaoDich: 3,
      khop: 1,
      chenhLech: 1,
      khongTimThay: 1,
      chayLuc: "2026-12-02T10:00:00Z",
    };
    post.mockResolvedValueOnce(ketQua);

    const user = userEvent.setup();
    renderView();
    await waitFor(() => expect(screen.getByText("PT00000001")).toBeInTheDocument());

    await user.click(screen.getByRole("button", { name: /Chạy đối soát/i }));

    const status = await screen.findByRole("status");
    expect(
      within(status).getByText(/Đã kiểm tra 3 giao dịch chờ: 1 khớp, 1 chênh lệch, 1 không tìm thấy hóa đơn/i),
    ).toBeInTheDocument();
  });

  it("hộp thoại xác nhận bắt buộc ghi chú khi Chênh lệch và xử lý 409 chạy đối soát lại", async () => {
    mockMacDinh([GD_CHENH_LECH]);
    const user = userEvent.setup();
    renderView();

    await waitFor(() => expect(screen.getByRole("button", { name: "Xác nhận GD00000002" })).toBeInTheDocument());
    await user.click(screen.getByRole("button", { name: "Xác nhận GD00000002" }));

    const dialog = await screen.findByRole("dialog");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận gạch nợ" }));
    expect(
      await within(dialog).findByText(/Vui lòng nhập ghi chú khi kết quả đối soát bị chênh lệch/i),
    ).toBeInTheDocument();

    put.mockRejectedValueOnce(
      new ApiError({
        status: 409,
        errorCode: "THANHTOAN_KET_QUA_DA_DOI",
        message: "Kết quả đối soát đã thay đổi",
      }),
    );
    await user.type(within(dialog).getByLabelText(/Ghi chú đối soát/i), "Cư dân nộp thiếu 100k");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận gạch nợ" }));

    expect(await within(dialog).findByRole("button", { name: /Chạy đối soát lại/i })).toBeInTheDocument();

    post.mockResolvedValueOnce({
      soGiaoDich: 1,
      khop: 1,
      chenhLech: 0,
      khongTimThay: 0,
      chayLuc: "2026-12-02T10:05:00Z",
    });
    await user.click(within(dialog).getByRole("button", { name: /Chạy đối soát lại/i }));
    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/reconciliation/run", {
        body: { soPhieu: "PT00000002" },
      }),
    );
  });

  it("hộp thoại hủy hiện cảnh báo tăng lại dư nợ cho giao dịch Thành công", async () => {
    searchParamsState.current = new URLSearchParams("trangThaiGiaoDich=Thành+công");
    mockMacDinh([GD_THANH_CONG]);
    const user = userEvent.setup();
    renderView();

    await waitFor(() => expect(screen.getByRole("button", { name: "Hủy GD00000004" })).toBeInTheDocument());
    await user.click(screen.getByRole("button", { name: "Hủy GD00000004" }));

    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByText(/Giao dịch đã gạch nợ/i)).toBeInTheDocument();
    expect(within(dialog).getByText(/dư nợ của thông báo phí tăng trở lại/i)).toBeInTheDocument();

    await user.click(within(dialog).getByRole("button", { name: "Xác nhận hủy" }));
    expect(await within(dialog).findByText(/Vui lòng nhập lý do hủy giao dịch/i)).toBeInTheDocument();
    expect(post).not.toHaveBeenCalled();

    post.mockResolvedValueOnce({
      giaoDich: { ...GD_THANH_CONG, trangThaiGiaoDich: "Đã hủy" },
      duNoConLai: 500000,
    });
    await user.type(within(dialog).getByLabelText(/Lý do hủy/i), "Thu nhầm căn");
    await user.click(within(dialog).getByRole("button", { name: "Xác nhận hủy" }));

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/reconciliation/{transactionId}/cancel", {
        params: { path: { transactionId: "GD00000004" } },
        body: { lyDo: "Thu nhầm căn" },
      }),
    );
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
  });

  it("dòng cổng thanh toán có nút Hủy (nhắc hoàn tiền thủ công) và dòng Thành công có link Biên nhận (spec 0028 AC-22)", async () => {
    const gdCongThanhCong: GiaoDichDoiSoat = {
      ...GD_THANH_CONG,
      maGiaoDich: "GD00000005",
      soPhieu: null,
      thamChieu: "TT00000001",
      phuongThuc: "Trực tuyến (Cổng thanh toán)",
    };
    searchParamsState.current = new URLSearchParams("trangThaiGiaoDich=Thành+công");
    mockMacDinh([gdCongThanhCong]);
    const user = userEvent.setup();
    renderView();

    const linkBienNhan = await screen.findByRole("link", { name: "Biên nhận GD00000005" });
    expect(linkBienNhan).toHaveAttribute("href", "/bien-nhan/GD00000005");

    await user.click(screen.getByRole("button", { name: "Hủy GD00000005" }));
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByText(/Giao dịch cổng thanh toán/i)).toBeInTheDocument();
    expect(within(dialog).getByText(/hoàn tiền thủ công trên trang merchant VNPAY/i)).toBeInTheDocument();
  });
});
