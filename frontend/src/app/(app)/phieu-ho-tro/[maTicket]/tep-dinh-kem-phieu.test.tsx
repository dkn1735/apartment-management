import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TepDinhKemPhieu } from "@/lib/phieu-ho-tro";
import { gaLapObjectUrl } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { TepDinhKemPhieuMuc } from "./tep-dinh-kem-phieu";

const layTep = vi.hoisted(() => vi.fn());

vi.mock("@/lib/phieu-ho-tro", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/phieu-ho-tro")>()),
  layTepPhieuHoTro: layTep,
}));

const ANH: TepDinhKemPhieu = {
  maTep: "TEP00000001",
  tenGoc: "a.jpg",
  loaiNoiDung: "image/jpeg",
  dungLuongByte: 2048,
};
const VIDEO: TepDinhKemPhieu = {
  maTep: "TEP00000002",
  tenGoc: "b.mov",
  loaiNoiDung: "video/quicktime",
  dungLuongByte: 5 * 1_048_576,
};

let url: ReturnType<typeof gaLapObjectUrl>;

function hienThi(tep: TepDinhKemPhieu[]) {
  const user = userEvent.setup();
  const qc = createQueryClient();
  qc.setDefaultOptions({ queries: { retry: false } });
  const view = render(
    <QueryClientProvider client={qc}>
      <TepDinhKemPhieuMuc maTicket="TK00000007" tep={tep} />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  url = gaLapObjectUrl();
  layTep.mockReset().mockResolvedValue(new Blob(["x"]));
  HTMLMediaElement.prototype.pause = vi.fn();
});

describe("TepDinhKemPhieuMuc (spec 0039, AC-15, AC-17)", () => {
  it("không có tệp thì báo rỗng", () => {
    hienThi([]);
    expect(screen.getByText("Không có tệp đính kèm")).toBeInTheDocument();
    expect(layTep).not.toHaveBeenCalled();
  });

  it("ảnh tự tải với alt theo số thứ tự và mã phiếu; video không tự tải", async () => {
    const { container } = hienThi([ANH, VIDEO]);

    expect(await screen.findByRole("img", { name: "Ảnh minh chứng 1 của phiếu TK00000007" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Xem ảnh lớn/ })).toBeInTheDocument();
    expect(screen.getByText("Video 2 (5,0 MB)")).toBeInTheDocument();
    expect(layTep).toHaveBeenCalledTimes(1);
    expect(layTep).toHaveBeenCalledWith("TK00000007", "TEP00000001");
    await expectNoA11yViolations(container);
  });

  it("bấm Phát video mới tải, hiện trạng thái rồi trình phát có focus", async () => {
    let xong: (b: Blob) => void = () => {};
    layTep.mockReturnValue(new Promise((resolve) => (xong = resolve)));
    const { user, container } = hienThi([VIDEO]);

    await user.click(screen.getByRole("button", { name: /Phát video/ }));
    expect(screen.getByRole("status")).toHaveTextContent("Đang tải video...");
    expect(layTep).toHaveBeenCalledWith("TK00000007", "TEP00000002");

    xong(new Blob(["mov"]));
    const trinhPhat = await waitFor(() => {
      const el = container.querySelector("video");
      expect(el).not.toBeNull();
      return el!;
    });
    expect(trinhPhat).toHaveAttribute("controls");
    expect(trinhPhat).toHaveAccessibleName("Video 1 (5,0 MB)");
    await waitFor(() => expect(trinhPhat).toHaveFocus());
  });

  it("trình duyệt không phát được thì báo và có nút Tải về tên tep-<mã>.<đuôi>", async () => {
    const { user, container } = hienThi([VIDEO]);
    await user.click(screen.getByRole("button", { name: /Phát video/ }));
    const trinhPhat = await waitFor(() => {
      const el = container.querySelector("video");
      expect(el).not.toBeNull();
      return el!;
    });

    trinhPhat.dispatchEvent(new Event("error"));

    expect(await screen.findByText("Trình duyệt không phát được video này.")).toBeInTheDocument();
    const taiVe = screen.getByRole("link", { name: /Tải về/ });
    expect(taiVe).toHaveAttribute("download", "tep-TEP00000002.mov");
    expect(taiVe).toHaveAttribute("href", "blob:anh-1");
    await expectNoA11yViolations(container);
  });

  it("tải lỗi (kể cả 404) hiện câu và Thử lại tải lại đúng tệp đó", async () => {
    layTep.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "x" }));
    const { user, container } = hienThi([ANH]);

    expect(await screen.findByText("Không tải được tệp")).toBeInTheDocument();
    await expectNoA11yViolations(container);
    await user.click(screen.getByRole("button", { name: "Thử lại" }));

    expect(await screen.findByRole("img", { name: /Ảnh minh chứng 1/ })).toBeInTheDocument();
    expect(layTep).toHaveBeenCalledTimes(2);
  });

  it("thu hồi object URL khi rời trang", async () => {
    const { user, unmount } = hienThi([VIDEO]);
    await user.click(screen.getByRole("button", { name: /Phát video/ }));
    await waitFor(() => expect(url.tao).toHaveBeenCalled());

    unmount();

    expect(url.thuHoi).toHaveBeenCalledTimes(url.tao.mock.calls.length);
  });
});
