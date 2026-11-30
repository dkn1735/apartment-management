import { QueryClientProvider } from "@tanstack/react-query";
import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LoiXuLyAnh } from "@/lib/anh";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import { gaLapObjectUrl, JPEG_DA_THU_NHO, tepAnh } from "@/test/anh-gia";
import { expectNoA11yViolations } from "@/test/axe";
import { ChonAnhMinhChung } from "./chon-anh-minh-chung";
import type { HamTaiAnh, HamThuNho } from "./use-tai-anh";

const taiLen = vi.fn<HamTaiAnh>();
const thuNho = vi.fn<HamThuNho>();
const onChange = vi.fn();
const onDangTai = vi.fn();
let url: ReturnType<typeof gaLapObjectUrl>;

type Props = { banDau?: string | null };

function Khung({ banDau = null }: Props) {
  const [maTep, setMaTep] = useState(banDau);
  return (
    <>
      <label htmlFor="anh">Ảnh đồng hồ</label>
      <ChonAnhMinhChung
        id="anh"
        value={maTep}
        onChange={(moi) => {
          onChange(moi);
          setMaTep(moi);
        }}
        onDangTai={onDangTai}
        taiLen={taiLen}
        thuNho={thuNho}
        anhDaCo={banDau ? { maTep: banDau, xemTruoc: <p>Ảnh đang lưu</p> } : undefined}
      />
    </>
  );
}

function hienThi(props: Props = {}) {
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <Khung {...props} />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  url = gaLapObjectUrl();
  taiLen.mockReset().mockResolvedValue({ maTep: "TLT00000001" });
  thuNho.mockReset().mockResolvedValue(JPEG_DA_THU_NHO);
  onChange.mockReset();
  onDangTai.mockReset();
});

describe("ChonAnhMinhChung (spec 0021, AC-12, AC-16)", () => {
  it("chưa có ảnh, đang tải, đã tải; thu nhỏ rồi tải ngay với tên .jpg; axe sạch", async () => {
    let xong!: (v: { maTep: string }) => void;
    taiLen.mockReturnValue(new Promise((resolve) => (xong = resolve)));
    const { user, container } = hienThi();
    await expectNoA11yViolations(container);

    const oTep = screen.getByLabelText("Ảnh đồng hồ");
    expect(oTep).not.toHaveAttribute("capture");
    expect(oTep).toHaveAttribute("accept", "image/jpeg,image/png,image/webp,image/*");
    await user.upload(oTep, tepAnh("IMG_1.heic"));

    expect(screen.getByRole("status")).toHaveTextContent("Đang tải ảnh...");
    expect(onDangTai).toHaveBeenLastCalledWith(true);
    expect(await screen.findByRole("img", { name: "Xem trước ảnh đang chọn" })).toBeInTheDocument();
    expect(taiLen).toHaveBeenCalledWith(JPEG_DA_THU_NHO, "IMG_1.jpg");
    expect(onChange).not.toHaveBeenCalled();
    await expectNoA11yViolations(container);

    xong({ maTep: "TLT00000001" });
    expect(await screen.findByRole("img", { name: "Xem trước ảnh đã tải" })).toBeInTheDocument();
    expect(onChange).toHaveBeenLastCalledWith("TLT00000001");
    expect(onDangTai).toHaveBeenLastCalledWith(false);
    expect(screen.getByRole("button", { name: /^Đổi ảnh/ })).toBeInTheDocument();
    await expectNoA11yViolations(container);

    await user.click(screen.getByRole("button", { name: "Bỏ ảnh" }));
    expect(onChange).toHaveBeenLastCalledWith(null);
    expect(screen.queryByRole("img")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Chọn ảnh/ })).toHaveFocus();
    expect(url.thuHoi).toHaveBeenCalledTimes(url.tao.mock.calls.length);
  });

  it("tải lỗi hiện câu theo errorCode; Thử lại gửi đúng ảnh đã thu nhỏ", async () => {
    taiLen.mockRejectedValueOnce(new ApiError({ status: 400, errorCode: "TEP_LOAI_KHONG_HO_TRO", message: "x" }));
    const { user, container } = hienThi();
    await user.upload(screen.getByLabelText("Ảnh đồng hồ"), tepAnh());

    expect(await screen.findByRole("alert")).toHaveTextContent("Chỉ nhận ảnh JPEG, PNG hoặc WebP.");
    expect(screen.getByRole("button", { name: /^Chọn ảnh/ })).toHaveAccessibleDescription(/Chỉ nhận ảnh/);
    await expectNoA11yViolations(container);

    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    await screen.findByRole("button", { name: /^Đổi ảnh/ });
    expect(thuNho).toHaveBeenCalledTimes(1);
    expect(taiLen).toHaveBeenCalledTimes(2);
    expect(taiLen.mock.calls[1][0]).toBe(taiLen.mock.calls[0][0]);
  });

  it("ảnh không đọc được thì không gửi, không có Thử lại", async () => {
    thuNho.mockRejectedValue(new LoiXuLyAnh("KHONG_DOC_DUOC"));
    const { user } = hienThi();
    await user.upload(screen.getByLabelText("Ảnh đồng hồ"), tepAnh());

    expect(await screen.findByRole("alert")).toHaveTextContent("Không đọc được ảnh này.");
    expect(taiLen).not.toHaveBeenCalled();
    expect(screen.queryByRole("button", { name: "Thử lại" })).not.toBeInTheDocument();
  });

  it("đang có ảnh lưu mà đổi ảnh bị lỗi thì Bỏ ảnh chỉ bỏ lần chọn hỏng", async () => {
    taiLen.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "x" }));
    const { user } = hienThi({ banDau: "TLT00000009" });
    expect(screen.getByText("Ảnh đang lưu")).toBeInTheDocument();

    await user.upload(screen.getByLabelText("Ảnh đồng hồ"), tepAnh());
    await screen.findByRole("alert");
    await user.click(screen.getByRole("button", { name: "Bỏ ảnh" }));

    expect(onChange).not.toHaveBeenCalled();
    expect(screen.getByText("Ảnh đang lưu")).toBeInTheDocument();
  });

  it("chọn ảnh khác khi ảnh trước đang tải thì kết quả đến muộn của ảnh trước bị bỏ", async () => {
    let xongTruoc!: (v: { maTep: string }) => void;
    taiLen
      .mockReturnValueOnce(new Promise((resolve) => (xongTruoc = resolve)))
      .mockResolvedValueOnce({ maTep: "TLT00000002" });
    const { user } = hienThi();

    await user.upload(screen.getByLabelText("Ảnh đồng hồ"), tepAnh("truoc.jpg"));
    await waitFor(() => expect(taiLen).toHaveBeenCalledTimes(1));
    await user.upload(screen.getByLabelText("Ảnh đồng hồ"), tepAnh("sau.jpg"));
    await waitFor(() => expect(onChange).toHaveBeenLastCalledWith("TLT00000002"));
    await act(async () => xongTruoc({ maTep: "TLT00000001" }));

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onDangTai).toHaveBeenLastCalledWith(false);
  });
});
