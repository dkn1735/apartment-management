import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "@/lib/api/query-client";
import type { ChanIp } from "@/lib/chan-ip";
import { expectNoA11yViolations } from "@/test/axe";
import { mockPathname, mockPush, mockReplace, mockSearchParams } from "@/test/next-navigation";
import { ChanIpView } from "./chan-ip-view";

const get = vi.hoisted(() => vi.fn());
const del = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ ok: vi.fn() }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, DELETE: del }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/components/feedback/notify")>()),
  notifySuccess: notify.ok,
}));

const DONG: ChanIp[] = [
  {
    loai: "DANG_NHAP",
    khoaIp: "203.0.113.7",
    chanTu: "2026-11-16T01:00:00Z",
    chanDen: "2026-11-16T01:15:00Z",
    conLaiGiay: 900,
  },
  {
    loai: "QUEN_MAT_KHAU",
    khoaIp: "2001:db8:1:2:0:0:0:0/64",
    chanTu: "2026-11-16T01:00:00Z",
    chanDen: "2026-11-16T02:00:00Z",
    conLaiGiay: 3601,
  },
];

function trang(items: ChanIp[], totalItems = items.length) {
  return { items, page: 1, size: 20, totalItems, totalPages: Math.max(1, Math.ceil(totalItems / 20)) };
}

function hienThi(url = "", du = trang(DONG)) {
  mockSearchParams.mockReturnValue(new URLSearchParams(url));
  get.mockResolvedValue(du);
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChanIpView />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  get.mockReset();
  del.mockReset();
  notify.ok.mockReset();
  mockPush.mockClear();
  mockReplace.mockClear();
  mockPathname.mockReturnValue("/chan-ip");
});

describe("Trang IP bị chặn (spec 0032, AC-12 đến AC-14)", () => {
  it("hiện IP rút gọn, loại, còn lại theo phút, nút gỡ có tên đọc được; axe sạch", async () => {
    const { container } = hienThi();
    expect(await screen.findByText("203.0.113.7")).toBeInTheDocument();
    expect(screen.getByText("2001:db8:1:2::/64")).toBeInTheDocument();
    expect(screen.getByText("cả dải /64")).toBeInTheDocument();
    expect(screen.getByText("15 phút")).toBeInTheDocument();
    expect(screen.getByText("61 phút")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gỡ chặn đăng nhập cho 203.0.113.7" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gỡ chặn quên mật khẩu cho 2001:db8:1:2::/64" })).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("gửi bộ lọc trên URL, sort mặc định chanDen,desc, và bỏ qua loai lạ", async () => {
    hienThi("loai=ABC&q=203&page=2");
    await screen.findByText("203.0.113.7");
    expect(get).toHaveBeenCalledWith("/api/v1/ip-blocks", {
      params: { query: { page: 2, size: 20, sort: "chanDen,desc", q: "203" } },
    });
  });

  it("gửi loai hợp lệ", async () => {
    hienThi("loai=QUEN_MAT_KHAU");
    await screen.findByText("203.0.113.7");
    expect(get).toHaveBeenCalledWith("/api/v1/ip-blocks", {
      params: { query: { page: 1, size: 20, sort: "chanDen,desc", loai: "QUEN_MAT_KHAU" } },
    });
  });

  it("bấm tiêu đề Hết chặn lúc đổi sort trên URL", async () => {
    const user = userEvent.setup();
    hienThi();
    await screen.findByText("203.0.113.7");
    await user.click(screen.getByRole("button", { name: /Hết chặn lúc/ }));
    await waitFor(() => expect(mockReplace).toHaveBeenCalled());
    expect(String(mockReplace.mock.calls.at(-1)?.[0])).toContain("sort=chanDen%2Casc");
  });

  it("trống thì báo đúng câu, có lọc thì câu khác", async () => {
    hienThi("", trang([]));
    expect(await screen.findByText("Không có IP nào đang bị chặn.")).toBeInTheDocument();
  });

  it("trống khi có bộ lọc", async () => {
    hienThi("q=1.1.1.1", trang([]));
    expect(await screen.findByText("Không có IP nào khớp bộ lọc.")).toBeInTheDocument();
  });

  it("trang quá cuối thì lùi về trang cuối hợp lệ", async () => {
    hienThi("page=3", trang([], 25));
    await waitFor(() => expect(mockReplace).toHaveBeenCalled());
    expect(String(mockReplace.mock.calls.at(-1)?.[0])).toContain("page=2");
  });

  it("gỡ chặn: xác nhận gọi DELETE với khóa gốc, toast, tải lại, focus về ô tìm", async () => {
    const user = userEvent.setup();
    del.mockResolvedValue({ daGo: true });
    hienThi();
    await user.click(await screen.findByRole("button", { name: "Gỡ chặn quên mật khẩu cho 2001:db8:1:2::/64" }));
    const hop = await screen.findByRole("alertdialog", { name: "Gỡ chặn IP?" });
    expect(within(hop).getByText("2001:db8:1:2::/64")).toBeInTheDocument();
    await user.click(within(hop).getByRole("button", { name: "Gỡ chặn" }));
    await waitFor(() =>
      expect(del).toHaveBeenCalledWith("/api/v1/ip-blocks/{loai}", {
        params: { path: { loai: "QUEN_MAT_KHAU" }, query: { khoaIp: "2001:db8:1:2:0:0:0:0/64" } },
      }),
    );
    await waitFor(() => expect(notify.ok).toHaveBeenCalledWith("Đã gỡ chặn 2001:db8:1:2::/64"));
    await waitFor(() => expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument());
    await waitFor(() => expect(screen.getByRole("searchbox", { name: "Tìm theo IP" })).toHaveFocus());
    expect(get.mock.calls.length).toBeGreaterThan(1);
  });

  it("daGo false vẫn đóng hộp thoại và báo không còn bị chặn", async () => {
    const user = userEvent.setup();
    del.mockResolvedValue({ daGo: false });
    hienThi();
    await user.click(await screen.findByRole("button", { name: "Gỡ chặn đăng nhập cho 203.0.113.7" }));
    await user.click(within(await screen.findByRole("alertdialog")).getByRole("button", { name: "Gỡ chặn" }));
    await waitFor(() => expect(notify.ok).toHaveBeenCalledWith("IP này không còn bị chặn"));
    await waitFor(() => expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument());
  });
});
