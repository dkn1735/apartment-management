import { act, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import type { TrangThaiYeuCau } from "@/lib/thanh-toan-truc-tuyen";
import { expectNoA11yViolations } from "@/test/axe";
import { KetQuaThanhToanView, KHOANG_HOI_MS, MAX_LAN_HOI } from "./ket-qua-thanh-toan-view";

const get = vi.hoisted(() => vi.fn());
const searchParamsState = vi.hoisted(() => ({ current: new URLSearchParams("vnp_TxnRef=TT00000001") }));

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParamsState.current,
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

function taoTrangThai(overrides: Partial<TrangThaiYeuCau> = {}): TrangThaiYeuCau {
  return {
    maYeuCau: "TT00000001",
    maThongBaoPhi: "TBP00000001",
    kyTinhPhi: "2026-04",
    maCanHo: "A-0101",
    soTien: 204000,
    taoLuc: "2026-12-03T01:00:00Z",
    hetHanLuc: "2026-12-03T01:15:00Z",
    trangThai: "Chờ thanh toán",
    maGiaoDich: null,
    trangThaiGiaoDich: null,
    coBienNhan: false,
    ...overrides,
  };
}

describe("KetQuaThanhToanView (spec 0028, AC-20, AC-23)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchParamsState.current = new URLSearchParams("vnp_TxnRef=TT00000001");
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("không dựa vào vnp_ResponseCode trên URL và hiện đúng theo API", async () => {
    searchParamsState.current = new URLSearchParams("vnp_TxnRef=TT00000001&vnp_ResponseCode=00");
    get.mockResolvedValue(taoTrangThai({ trangThai: "Thất bại" }));

    const { container } = render(<KetQuaThanhToanView />);

    expect(await screen.findByText("Thanh toán không thành công")).toBeInTheDocument();
    const statusRegion = screen.getByRole("status");
    expect(statusRegion).toHaveAttribute("aria-live", "polite");
    expect(get).toHaveBeenCalledTimes(1);

    await expectNoA11yViolations(container);
  });

  it("hiện đúng 3 trạng thái giao dịch khi Đã thanh toán và dừng hỏi", async () => {
    get.mockResolvedValueOnce(
      taoTrangThai({
        trangThai: "Đã thanh toán",
        maGiaoDich: "GD00000001",
        trangThaiGiaoDich: "Đang xác minh",
        coBienNhan: false,
      }),
    );
    const { unmount } = render(<KetQuaThanhToanView />);
    expect(await screen.findByText("Đã nhận tiền, đang chờ kế toán xác minh")).toBeInTheDocument();
    expect(get).toHaveBeenCalledTimes(1);
    unmount();

    get.mockResolvedValueOnce(
      taoTrangThai({
        trangThai: "Đã thanh toán",
        maGiaoDich: "GD00000001",
        trangThaiGiaoDich: "Thành công",
        coBienNhan: true,
      }),
    );
    const r2 = render(<KetQuaThanhToanView />);
    expect(await screen.findByText("Thanh toán đã được xác nhận")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Xem biên nhận" })).toHaveAttribute("href", "/bien-nhan/GD00000001");
    r2.unmount();

    get.mockResolvedValueOnce(
      taoTrangThai({
        trangThai: "Đã thanh toán",
        maGiaoDich: "GD00000001",
        trangThaiGiaoDich: "Đã hủy",
        coBienNhan: true,
      }),
    );
    render(<KetQuaThanhToanView />);
    expect(await screen.findByText("Khoản thanh toán đã bị hủy, kế toán sẽ liên hệ hoàn tiền")).toBeInTheDocument();
  });

  it("hỏi tối đa 15 lần khi Chờ thanh toán rồi dừng và hiện nút Thử lại", async () => {
    vi.useFakeTimers();
    get.mockResolvedValue(taoTrangThai({ trangThai: "Chờ thanh toán" }));

    render(<KetQuaThanhToanView />);

    await act(async () => {
      await Promise.resolve();
    });
    expect(get).toHaveBeenCalledTimes(1);

    for (let i = 1; i < MAX_LAN_HOI; i++) {
      await act(async () => {
        await vi.advanceTimersByTimeAsync(KHOANG_HOI_MS);
      });
    }

    expect(get).toHaveBeenCalledTimes(MAX_LAN_HOI);
    expect(screen.getByText("Chưa nhận được kết quả từ cổng, vui lòng kiểm tra lại sau")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();

    // Không hỏi thêm sau khi hết 15 lần
    await act(async () => {
      await vi.advanceTimersByTimeAsync(KHOANG_HOI_MS * 3);
    });
    expect(get).toHaveBeenCalledTimes(MAX_LAN_HOI);
  });

  it("hết 15 lần mà vẫn Hết hạn thì hiện thông báo hết hạn kèm nút Thử lại", async () => {
    vi.useFakeTimers();
    get.mockResolvedValue(taoTrangThai({ trangThai: "Hết hạn" }));

    render(<KetQuaThanhToanView />);

    await act(async () => {
      await Promise.resolve();
    });
    for (let i = 1; i < MAX_LAN_HOI; i++) {
      await act(async () => {
        await vi.advanceTimersByTimeAsync(KHOANG_HOI_MS);
      });
    }

    expect(
      screen.getByText(
        "Yêu cầu đã hết hạn. Nếu tài khoản đã bị trừ tiền, kế toán sẽ xác minh, vui lòng kiểm tra lại sau",
      ),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });

  it("thiếu vnp_TxnRef hoặc 404 hiện Không tìm thấy yêu cầu thanh toán", async () => {
    searchParamsState.current = new URLSearchParams();
    render(<KetQuaThanhToanView />);
    expect(screen.getByRole("heading", { name: "Không tìm thấy yêu cầu thanh toán" })).toBeInTheDocument();

    searchParamsState.current = new URLSearchParams("vnp_TxnRef=TT99999999");
    get.mockRejectedValue(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không thấy", errors: [] }));
    render(<KetQuaThanhToanView />);
    expect(await screen.findByRole("heading", { name: "Không tìm thấy yêu cầu thanh toán" })).toBeInTheDocument();
  });
});
