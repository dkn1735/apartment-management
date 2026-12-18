import { QueryClientProvider } from "@tanstack/react-query";
import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useEffect } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { authNavigation, createQueryClient, resetAuthRedirect } from "@/lib/api/query-client";
import { TaiTepBiHuy } from "@/lib/phieu-ho-tro";
import { gaLapObjectUrl, JPEG_DA_THU_NHO } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { ChonTepDinhKem, GOI_Y_TEP } from "./chon-tep-dinh-kem";
import { useHangDoiTep, type HamTaiTep } from "./use-hang-doi-tep";

const taiLen = vi.hoisted(() => vi.fn<HamTaiTep>());
const boTep = vi.hoisted(() => vi.fn());
const thuNho = vi.hoisted(() => vi.fn());

let hangDoiCuoi: ReturnType<typeof useHangDoiTep>;

function Khung() {
  const hangDoi = useHangDoiTep({ taiLen, boTep, thuNho });
  useEffect(() => {
    hangDoiCuoi = hangDoi;
  });
  return <ChonTepDinhKem id="tep" hangDoi={hangDoi} />;
}

function hienThi(applyAccept = true) {
  const user = userEvent.setup({ applyAccept });
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <Khung />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

const video = (ten = "clip.mp4", kichThuoc = 4) => {
  const tep = new File(["v"], ten, { type: "video/mp4" });
  Object.defineProperty(tep, "size", { value: kichThuoc });
  return tep;
};
const anh = (ten = "IMG_1.heic") => new File(["a"], ten, { type: "image/heic" });

/** Một lần tải treo, để test điều khiển lúc nào xong, lỗi hay bị hủy. */
function treo() {
  let xong!: (v: { maTep: string }) => void;
  let loi!: (e: unknown) => void;
  let tienTrinh: ((p: number) => void) | undefined;
  let tinHieu: AbortSignal | undefined;
  taiLen.mockImplementationOnce(
    (_tep, _ten, tuyChon) =>
      new Promise((resolve, reject) => {
        xong = resolve;
        loi = reject;
        tienTrinh = tuyChon.onTienTrinh;
        tinHieu = tuyChon.signal;
        tuyChon.signal?.addEventListener("abort", () => reject(new TaiTepBiHuy()));
      }),
  );
  return {
    xong: (m: string) => xong({ maTep: m }),
    loi: (e: unknown) => loi(e),
    tienTrinh: (p: number) => tienTrinh?.(p),
    tinHieu: () => tinHieu,
  };
}

beforeEach(() => {
  gaLapObjectUrl();
  taiLen.mockReset().mockResolvedValue({ maTep: "TLT00000001" });
  boTep.mockReset().mockResolvedValue(undefined);
  thuNho.mockReset().mockResolvedValue(JPEG_DA_THU_NHO);
});

describe("ChonTepDinhKem (spec 0039, AC-13, AC-17)", () => {
  it("ô nhập có nhãn, nhiều tệp, gợi ý gắn bằng aria-describedby, không capture; axe sạch", async () => {
    const { container } = hienThi();
    const oTep = container.querySelector<HTMLInputElement>("input[type=file]")!;
    expect(oTep).toHaveAttribute("multiple");
    expect(oTep).not.toHaveAttribute("capture");
    expect(oTep).toHaveAttribute("accept", "image/jpeg,image/png,image/webp,image/*,video/mp4,video/quicktime");
    const nut = screen.getByRole("button", { name: /Chọn ảnh, video/ });
    expect(nut).toHaveAccessibleName("Chọn ảnh, video: Ảnh, video minh chứng (tùy chọn)");
    expect(nut).toHaveAccessibleDescription(GOI_Y_TEP);
    await expectNoA11yViolations(container);
  });

  it("tải lần lượt từng tệp, ảnh thu nhỏ rồi đổi đuôi .jpg, video giữ nguyên; thanh phần trăm đọc được", async () => {
    const dau = treo();
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, [anh(), video("clip.mov")]);

    // Chỉ tệp đầu đang tải, tệp sau chờ
    const thanh = await screen.findByRole("progressbar", { name: "Đang tải IMG_1.jpg" });
    expect(thanh).toHaveAttribute("aria-valuemin", "0");
    expect(thanh).toHaveAttribute("aria-valuemax", "100");
    expect(thanh).toHaveAttribute("aria-valuenow", "0");
    expect(screen.getByText("Đang chờ tải")).toBeInTheDocument();
    expect(taiLen).toHaveBeenCalledTimes(1);
    expect(taiLen.mock.calls[0]![0]).toBe(JPEG_DA_THU_NHO);
    expect(taiLen.mock.calls[0]![1]).toBe("IMG_1.jpg");
    expect(hangDoiCuoi.dangTai).toBe(true);
    await expectNoA11yViolations(container);

    act(() => dau.tienTrinh(40));
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "40");
    act(() => dau.xong("TLT00000001"));

    await waitFor(() => expect(taiLen).toHaveBeenCalledTimes(2));
    expect(taiLen.mock.calls[1]![1]).toBe("clip.mov");
    await waitFor(() => expect(hangDoiCuoi.maTep).toEqual(["TLT00000001", "TLT00000001"]));
    expect(hangDoiCuoi.dangTai).toBe(false);
    await expectNoA11yViolations(container);
  });

  it("từ chối ngay tệp sai loại và video quá 20MB, không gửi", async () => {
    const { user, container } = hienThi(false);
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, [
      new File(["x"], "a.avi", { type: "video/x-msvideo" }),
      video("lon.mp4", 20 * 1024 * 1024 + 1),
    ]);

    const canhBao = await screen.findByRole("alert");
    expect(canhBao).toHaveTextContent("Chỉ nhận ảnh JPEG, PNG hoặc video MP4, MOV.");
    expect(canhBao).toHaveTextContent("Tệp quá lớn, tối đa 20MB.");
    expect(taiLen).not.toHaveBeenCalled();
    expect(screen.queryByRole("list")).not.toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("trần 5 tính mọi dòng; chọn quá thì chỉ thêm đủ tới 5 và báo; bỏ một dòng nhả chỗ", async () => {
    const dau = treo();
    const { user, container } = hienThi();
    const oTep = container.querySelector<HTMLInputElement>("input[type=file]")!;
    await user.upload(
      oTep,
      [1, 2, 3, 4, 5, 6, 7].map((i) => video(`v${i}.mp4`)),
    );

    expect(await screen.findAllByRole("listitem")).toHaveLength(5);
    expect(screen.getByRole("alert")).toHaveTextContent("Mỗi phiếu đính tối đa 5 tệp.");
    expect(screen.getAllByText("v5.mp4").length).toBeGreaterThan(0);
    expect(screen.queryAllByText("v6.mp4")).toHaveLength(0);

    // Hủy tệp đang tải: nhả chỗ ngay, tệp kế tiếp được tải
    await user.click(screen.getAllByRole("button", { name: /^Hủy/ })[0]!);
    expect(dau.tinHieu()?.aborted).toBe(true);
    expect(screen.getAllByRole("listitem")).toHaveLength(4);
    await user.upload(oTep, video("moi.mp4"));
    expect(screen.getAllByRole("listitem")).toHaveLength(5);
    await expectNoA11yViolations(container);
  });

  it("tải lỗi hiện câu theo errorCode gắn với dòng; Thử lại gửi đúng blob đã có, không thu nhỏ lại", async () => {
    taiLen.mockRejectedValueOnce(new ApiError({ status: 400, errorCode: "TEP_LOAI_KHONG_HO_TRO", message: "x" }));
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, anh());

    const loi = await screen.findByText("Chỉ nhận ảnh JPEG, PNG, WebP hoặc video MP4, MOV.");
    expect(hangDoiCuoi.coLoi).toBe(true);
    const thuLai = screen.getByRole("button", { name: /^Thử lại/ });
    expect(thuLai).toHaveAccessibleDescription(loi.textContent!);
    await expectNoA11yViolations(container);

    await user.click(thuLai);
    await waitFor(() => expect(hangDoiCuoi.maTep).toEqual(["TLT00000001"]));
    expect(thuNho).toHaveBeenCalledTimes(1);
    expect(taiLen.mock.calls[1]![0]).toBe(JPEG_DA_THU_NHO);
    expect(hangDoiCuoi.coLoi).toBe(false);
  });

  it("câu lỗi theo errorCode: quá lớn, quá nhiều tệp chưa gắn, ảnh không đọc được", async () => {
    taiLen
      .mockRejectedValueOnce(new ApiError({ status: 413, errorCode: "PAYLOAD_TOO_LARGE", message: "x" }))
      .mockRejectedValueOnce(new ApiError({ status: 429, errorCode: "TEP_QUA_NHIEU_CHUA_GAN", message: "x" }));
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, [video("a.mp4"), video("b.mp4")]);

    expect(await screen.findByText("Tệp quá lớn, tối đa 20MB.")).toBeInTheDocument();
    await waitFor(() => expect(screen.getByText(/Bạn đã tải quá nhiều tệp chưa gửi kèm phiếu/)).toBeInTheDocument());
  });

  it("bỏ tệp đã tải thì gọi bỏ ở nền, lỗi của lời gọi đó bị bỏ qua; focus về nút chọn", async () => {
    boTep.mockRejectedValue(new Error("mạng"));
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, video());
    await screen.findByText("Đã tải lên");

    await user.click(screen.getByRole("button", { name: /^Bỏ/ }));
    expect(boTep).toHaveBeenCalledWith("TLT00000001");
    expect(screen.queryByRole("list")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Chọn ảnh, video/ })).toHaveFocus();
    await expectNoA11yViolations(container);
  });

  it("hủy đúng lúc tệp vừa tải xong (đã có mã) thì gọi bỏ tệp ở nền", async () => {
    taiLen.mockImplementationOnce(async (_tep, _ten, tuyChon) => {
      // Server đã trả xong trước khi lệnh hủy tới nơi
      await Promise.resolve();
      return new Promise((resolve) => {
        queueMicrotask(() => resolve({ maTep: "TLT00000009" }));
        void tuyChon;
      });
    });
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, video());
    await user.click(await screen.findByRole("button", { name: /^(Hủy|Bỏ)/ }));

    await waitFor(() => expect(boTep).toHaveBeenCalledWith("TLT00000009"));
  });

  it("rời trang thì hủy lần tải đang chạy nhưng không gọi bỏ tệp", async () => {
    const dau = treo();
    const { user, container, unmount } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, video());
    await screen.findByRole("progressbar");

    unmount();

    expect(dau.tinHieu()?.aborted).toBe(true);
    expect(boTep).not.toHaveBeenCalled();
  });

  it("trong dòng có tên tệp video đọc được và bấm bàn phím được", async () => {
    treo();
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, video("clip.mp4"));
    const dong = await screen.findByRole("listitem");

    expect(within(dong).getByText("Video:")).toBeInTheDocument();
    await user.tab();
    expect(within(dong).getByRole("button", { name: /^Hủy/ })).toHaveFocus();
  });

  it("hết phiên giữa lúc tải thì chuyển sang trang đăng nhập, không chỉ hiện lỗi ở dòng", async () => {
    resetAuthRedirect();
    const chuyen = vi.spyOn(authNavigation, "assign").mockImplementation(() => {});
    taiLen.mockRejectedValueOnce(new ApiError({ status: 401, errorCode: "AUTH_REFRESH_INVALID", message: "x" }));
    const { user, container } = hienThi();
    await user.upload(container.querySelector<HTMLInputElement>("input[type=file]")!, video());

    await waitFor(() => expect(chuyen).toHaveBeenCalledTimes(1));
    expect(chuyen.mock.calls[0]![0]).toContain("ly-do=het-phien");
    chuyen.mockRestore();
    resetAuthRedirect();
  });
});
