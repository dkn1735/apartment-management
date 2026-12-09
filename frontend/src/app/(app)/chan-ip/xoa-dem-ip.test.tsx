import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { toast } from "sonner";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { Toaster } from "@/components/ui/sonner";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { DemIp, KetQuaXoaDemIp } from "@/lib/chan-ip";
import { mockPathname, mockPush, mockSearchParams } from "@/test/next-navigation";
import { ChanIpView } from "./chan-ip-view";

const { get, del } = vi.hoisted(() => ({ get: vi.fn(), del: vi.fn() }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, DELETE: del }, api: (p: Promise<unknown>) => p };
});

const KHOA = "2001:db8:1:2:0:0:0:0/64";

const DONG: DemIp = {
  loai: "QUEN_MAT_KHAU",
  khoaIp: KHOA,
  soLan: 8,
  nguong: 10,
  lanCuoi: "2026-11-16T01:00:00Z",
  hetDemLuc: "2026-11-16T02:00:00Z",
  conLaiGiay: 3600,
  sapBiChan: true,
};

const NUT = "Xóa bộ đếm quên mật khẩu cho 2001:db8:1:2::/64";

function hienThi() {
  mockSearchParams.mockReturnValue(new URLSearchParams("che-do=dang-dem"));
  get.mockResolvedValue({ items: [DONG], page: 1, size: 20, totalItems: 1, totalPages: 1 });
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <ChanIpView />
      <Toaster />
    </QueryClientProvider>,
  );
}

async function xacNhan(user: ReturnType<typeof userEvent.setup>) {
  await user.click(await screen.findByRole("button", { name: NUT }));
  const hopThoai = screen.getByRole("alertdialog");
  await user.click(within(hopThoai).getByRole("button", { name: "Xóa bộ đếm" }));
}

beforeEach(() => {
  get.mockReset();
  del.mockReset();
  mockPush.mockClear();
  mockPathname.mockReturnValue("/chan-ip");
});

afterEach(() => {
  toast.dismiss();
  window.history.replaceState(null, "", "/");
});

describe("Xóa bộ đếm IP (spec 0034, AC-9 đến AC-11)", () => {
  it("hộp thoại nêu IP, số lần, cảnh báo; Hủy không gọi API", async () => {
    const user = userEvent.setup();
    hienThi();
    await user.click(await screen.findByRole("button", { name: NUT }));
    const hopThoai = screen.getByRole("alertdialog");
    expect(hopThoai).toHaveTextContent("2001:db8:1:2::/64");
    expect(hopThoai).toHaveTextContent("8 / 10 lần, hết đếm lúc");
    expect(hopThoai).toHaveTextContent("Chỉ xóa khi bạn biết đây là mạng tin cậy.");
    await user.click(within(hopThoai).getByRole("button", { name: "Hủy" }));
    expect(del).not.toHaveBeenCalled();
    await waitFor(() => expect(screen.getByRole("button", { name: NUT })).toHaveFocus());
  });

  it.each<[KetQuaXoaDemIp, string]>([
    ["DA_XOA", "Đã xóa bộ đếm của 2001:db8:1:2::/64"],
    ["KHONG_CON_DEM", "IP này không còn đang đếm"],
  ])("%s: gọi DELETE bằng khóa gốc, báo, tải lại, focus về ô tìm", async (ketQua, thongBao) => {
    const user = userEvent.setup();
    del.mockResolvedValue({ ketQua });
    hienThi();
    await xacNhan(user);

    expect(del).toHaveBeenCalledWith("/api/v1/ip-counters/{loai}", {
      params: { path: { loai: "QUEN_MAT_KHAU" }, query: { khoaIp: KHOA } },
    });
    expect(await screen.findByText(thongBao)).toBeInTheDocument();
    await waitFor(() => expect(get).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.getByRole("searchbox", { name: "Tìm theo IP" })).toHaveFocus());
    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  });

  it("DANG_CHAN: một toast dù bấm hai lần; mở tab Đang chặn theo URL lúc bấm", async () => {
    const user = userEvent.setup();
    del.mockResolvedValue({ ketQua: "DANG_CHAN" });
    hienThi();
    await xacNhan(user);
    await screen.findByText("IP 2001:db8:1:2::/64 vừa bị chặn quên mật khẩu");
    await xacNhan(user);
    await waitFor(() => expect(del).toHaveBeenCalledTimes(2));
    expect(screen.getAllByText("IP 2001:db8:1:2::/64 vừa bị chặn quên mật khẩu")).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Đóng" })).toBeInTheDocument();

    window.history.replaceState(null, "", "/chan-ip?che-do=dang-dem&loai=QUEN_MAT_KHAU&page=2&sort=mucDo,asc&size=50");
    await user.click(screen.getByRole("button", { name: "Mở tab Đang chặn" }));
    const dich = new URL(String(mockPush.mock.calls.at(-1)?.[0]), "http://x");
    expect(dich.pathname).toBe("/chan-ip");
    expect([...dich.searchParams]).toEqual([
      ["loai", "QUEN_MAT_KHAU"],
      ["size", "50"],
      ["q", KHOA],
    ]);
  });

  it("lỗi giữ hộp thoại mở", async () => {
    const user = userEvent.setup();
    del.mockRejectedValue(new ApiError({ status: 403, errorCode: "FORBIDDEN", message: "" }));
    hienThi();
    await xacNhan(user);
    expect(await within(screen.getByRole("alertdialog")).findByRole("alert")).toBeInTheDocument();
  });
});
