import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import type { DemIp } from "@/lib/chan-ip";
import { expectNoA11yViolations } from "@/test/axe";
import { mockPathname, mockPush, mockReplace, mockSearchParams } from "@/test/next-navigation";
import { ChanIpView } from "./chan-ip-view";

const get = vi.hoisted(() => vi.fn());

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
});

const DONG: DemIp[] = [
  {
    loai: "DANG_NHAP",
    khoaIp: "203.0.113.7",
    soLan: 12,
    nguong: 20,
    lanCuoi: "2026-11-16T01:00:00Z",
    hetDemLuc: "2026-11-16T01:15:00Z",
    conLaiGiay: 900,
    sapBiChan: false,
  },
  {
    loai: "QUEN_MAT_KHAU",
    khoaIp: "2001:db8:1:2:0:0:0:0/64",
    soLan: 12,
    nguong: 10,
    lanCuoi: "2026-11-16T01:00:00Z",
    hetDemLuc: "2026-11-16T02:00:00Z",
    conLaiGiay: 3601,
    sapBiChan: true,
  },
];

function trang(items: DemIp[], totalItems = items.length) {
  return { items, page: 1, size: 20, totalItems, totalPages: Math.max(1, Math.ceil(totalItems / 20)) };
}

function hienThi(url = "che-do=dang-dem", du = trang(DONG)) {
  mockSearchParams.mockReturnValue(new URLSearchParams(url));
  get.mockResolvedValue(du);
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChanIpView />
    </QueryClientProvider>,
  );
}

const urlCuoi = (mock: typeof mockPush) => String(mock.mock.calls.at(-1)?.[0]);

beforeEach(() => {
  get.mockReset();
  mockPush.mockClear();
  mockReplace.mockClear();
  mockPathname.mockReturnValue("/chan-ip");
});

describe("Tab Đang đếm (spec 0033, AC-8 đến AC-12)", () => {
  it("hiện số lần, nhãn cảnh báo chỉ khi có cờ, thanh mức kẹp 100%; axe sạch", async () => {
    const { container } = hienThi();
    expect(await screen.findByText("12 / 20")).toBeInTheDocument();
    expect(screen.getByText("12 trên 20 lần")).toBeInTheDocument();
    expect(screen.getByText("12 trên 10 lần, sắp bị chặn")).toBeInTheDocument();
    expect(screen.getAllByText("Sắp bị chặn")).toHaveLength(1);
    expect(screen.getAllByTestId("thanh-muc").map((t) => t.style.width)).toEqual(["60%", "100%"]);
    expect(screen.getByText("15 phút")).toBeInTheDocument();
    expect(screen.getByText("61 phút")).toBeInTheDocument();
    expect(screen.getByText(/Đăng nhập đúng không được tính/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Gỡ chặn/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Xóa bộ đếm đăng nhập cho 203.0.113.7" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Xóa bộ đếm quên mật khẩu cho 2001:db8:1:2::/64" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledTimes(1);
    await expectNoA11yViolations(container);
  });

  it("che-do lạ rơi về Đang chặn", async () => {
    hienThi("che-do=abc", trang([]));
    expect(await screen.findByRole("tab", { name: "Đang chặn" })).toHaveAttribute("aria-selected", "true");
    expect(get).toHaveBeenCalledWith("/api/v1/ip-blocks", expect.anything());
    expect(get).not.toHaveBeenCalledWith("/api/v1/ip-counters", expect.anything());
  });

  it("sort lạ trên URL gọi API bằng mặc định và không sửa URL", async () => {
    hienThi("che-do=dang-dem&sort=chanDen,desc&loai=DANG_NHAP&q=203");
    await screen.findByText("12 / 20");
    expect(get).toHaveBeenCalledWith("/api/v1/ip-counters", {
      params: { query: { page: 1, size: 20, sort: "mucDo,desc", loai: "DANG_NHAP", q: "203" } },
    });
    expect(mockReplace).not.toHaveBeenCalled();
  });

  it("đổi tab giữ loai, q, size, bỏ page và sort", async () => {
    const user = userEvent.setup();
    hienThi("loai=DANG_NHAP&q=203&size=50&page=2&sort=chanDen,asc", trang([]));
    await user.click(await screen.findByRole("tab", { name: "Đang đếm" }));
    expect(urlCuoi(mockPush)).toBe("/chan-ip?loai=DANG_NHAP&q=203&size=50&che-do=dang-dem");
  });

  it("về tab Đang chặn thì URL không còn che-do", async () => {
    const user = userEvent.setup();
    hienThi("che-do=dang-dem&q=203");
    await user.click(await screen.findByRole("tab", { name: "Đang chặn" }));
    expect(urlCuoi(mockPush)).toBe("/chan-ip?q=203");
  });

  it("mũi tên chỉ chuyển focus, Enter mới đổi tab", async () => {
    const user = userEvent.setup();
    hienThi("", trang([]));
    const dangChan = await screen.findByRole("tab", { name: "Đang chặn" });
    dangChan.focus();
    await user.keyboard("{ArrowRight}");
    expect(screen.getByRole("tab", { name: "Đang đếm" })).toHaveFocus();
    expect(mockPush).not.toHaveBeenCalled();
    await user.keyboard("{Enter}");
    expect(urlCuoi(mockPush)).toBe("/chan-ip?che-do=dang-dem");
  });

  it.each([
    ["che-do=dang-dem", /Số lần/, "sort=mucDo%2Casc"],
    ["che-do=dang-dem&sort=mucDo,asc", /Số lần/, "sort=mucDo%2Cdesc"],
    ["che-do=dang-dem", /Hết đếm lúc/, "sort=hetDemLuc%2Casc"],
    ["che-do=dang-dem&sort=hetDemLuc,asc", /Hết đếm lúc/, "sort=hetDemLuc%2Cdesc"],
  ])("từ %s bấm tiêu đề %s ghi %s", async (url, ten, mong) => {
    const user = userEvent.setup();
    hienThi(url);
    await screen.findByText("12 / 20");
    await user.click(screen.getByRole("button", { name: ten }));
    await waitFor(() => expect(mockReplace).toHaveBeenCalled());
    expect(urlCuoi(mockReplace)).toContain(mong);
  });

  it("bấm lần ba trên Hết đếm lúc thì bỏ sort khỏi URL", async () => {
    const user = userEvent.setup();
    hienThi("che-do=dang-dem&sort=hetDemLuc,desc");
    await screen.findByText("12 / 20");
    await user.click(screen.getByRole("button", { name: /Hết đếm lúc/ }));
    await waitFor(() => expect(mockReplace).toHaveBeenCalled());
    expect(urlCuoi(mockReplace)).toBe("/chan-ip?che-do=dang-dem");
  });

  it("mặc định thì aria-sort giảm dần ở cột Số lần", async () => {
    hienThi();
    await screen.findByText("12 / 20");
    expect(screen.getByRole("columnheader", { name: /Số lần/ })).toHaveAttribute("aria-sort", "descending");
    expect(screen.getByRole("columnheader", { name: /Hết đếm lúc/ })).not.toHaveAttribute("aria-sort");
  });

  it("trang quá cuối thì lùi về trang cuối hợp lệ", async () => {
    hienThi("che-do=dang-dem&page=3", trang([], 25));
    await waitFor(() => expect(mockReplace).toHaveBeenCalled());
    expect(urlCuoi(mockReplace)).toContain("page=2");
  });

  it("rỗng", async () => {
    hienThi("che-do=dang-dem", trang([]));
    expect(await screen.findByText("Không có IP nào đang đếm.")).toBeInTheDocument();
  });

  it("rỗng khi có bộ lọc", async () => {
    hienThi("che-do=dang-dem&q=1.1.1.1", trang([]));
    expect(await screen.findByText("Không có IP nào khớp bộ lọc.")).toBeInTheDocument();
  });

  it("Tải lại gọi lại API của tab đang mở", async () => {
    const user = userEvent.setup();
    hienThi();
    await screen.findByText("12 / 20");
    await user.click(screen.getByRole("button", { name: "Tải lại" }));
    await waitFor(() => expect(get).toHaveBeenCalledTimes(2));
    expect(get.mock.calls.at(-1)?.[0]).toBe("/api/v1/ip-counters");
  });
});
