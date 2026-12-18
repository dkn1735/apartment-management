import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import { expectNoA11yViolations } from "@/test/axe";
import { GuiPhieuView } from "./gui-phieu-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const push = vi.hoisted(() => vi.fn());
const del = vi.hoisted(() => vi.fn());
const taiTep = vi.hoisted(() => vi.fn());

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push }),
  usePathname: () => "/yeu-cau-ho-tro/moi",
  useSearchParams: () => new URLSearchParams(),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post, DELETE: del }, api: (p: Promise<unknown>) => p };
});

function renderView(retry = true) {
  const qc = createQueryClient();
  if (!retry) {
    qc.setDefaultOptions({ queries: { retry: false } });
  }
  return render(
    <QueryClientProvider client={qc}>
      <GuiPhieuView taiTep={taiTep} />
    </QueryClientProvider>,
  );
}

const PHIEU_MOI = { maTicket: "TK00000007" };

async function dienForm(user: ReturnType<typeof userEvent.setup>) {
  await user.click(await screen.findByRole("combobox", { name: /Phân loại/ }));
  await user.click(await screen.findByRole("option", { name: "An ninh" }));
  await user.type(screen.getByLabelText(/Tiêu đề/), "Cổng chính hỏng khóa");
  await user.type(screen.getByLabelText(/Mô tả chi tiết/), "Cổng chính không khóa được từ tối qua");
}

describe("GuiPhieuView (spec 0038, AC-11, AC-13)", () => {
  beforeEach(() => {
    get.mockReset();
    post.mockReset();
    push.mockReset();
    del.mockReset().mockResolvedValue(undefined);
    taiTep.mockReset();
    get.mockResolvedValue(["A-0101"]);
  });

  it("chọn sẵn căn khi chỉ có một căn và mọi ô có nhãn", async () => {
    const { container } = renderView();
    expect(await screen.findByRole("combobox", { name: /Căn hộ/ })).toHaveTextContent("A-0101");
    expect(screen.getByLabelText(/Tiêu đề/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Mô tả chi tiết/)).toBeInTheDocument();
    expect(screen.getByLabelText("Vị trí")).toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("người không còn cư trú thấy câu báo và không có form", async () => {
    get.mockResolvedValue([]);
    renderView();
    expect(await screen.findByText("Bạn chưa cư trú tại căn hộ nào nên chưa gửi được phiếu.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Gửi phiếu" })).not.toBeInTheDocument();
  });

  it("kiểm phía client, gắn lỗi vào ô bằng aria-describedby và không gọi API", async () => {
    const user = userEvent.setup();
    renderView();
    await user.click(await screen.findByRole("button", { name: "Gửi phiếu" }));
    const tieuDe = await screen.findByLabelText(/Tiêu đề/);
    await waitFor(() => expect(tieuDe).toHaveAttribute("aria-invalid", "true"));
    const loiId = tieuDe.getAttribute("aria-describedby")?.split(" ").pop();
    expect(document.getElementById(loiId!)).toHaveTextContent("Vui lòng nhập tiêu đề");
    expect(screen.getByText("Vui lòng chọn phân loại hợp lệ")).toBeInTheDocument();
    expect(screen.getByText("Vui lòng nhập mô tả")).toBeInTheDocument();
    expect(post).not.toHaveBeenCalled();
  });

  it("lỗi 400 từ server gắn vào đúng ô và focus nhảy tới đó", async () => {
    const user = userEvent.setup();
    post.mockRejectedValue(
      new ApiError({
        status: 400,
        errorCode: "VALIDATION_FAILED",
        message: "Dữ liệu không hợp lệ",
        errors: [{ field: "tieuDe", message: "Tiêu đề dài từ 5 đến 200 ký tự" }],
      }),
    );
    renderView();
    await dienForm(user);
    await user.click(screen.getByRole("button", { name: "Gửi phiếu" }));
    const tieuDe = screen.getByLabelText(/Tiêu đề/);
    await waitFor(() => expect(tieuDe).toHaveAttribute("aria-invalid", "true"));
    expect(tieuDe).toHaveFocus();
    expect(screen.getByText("Tiêu đề dài từ 5 đến 200 ký tự")).toBeInTheDocument();
  });

  it("bấm gửi hai lần nhanh chỉ tạo một request, rồi chuyển tới chi tiết phiếu", async () => {
    const user = userEvent.setup();
    let xong: (v: unknown) => void = () => {};
    post.mockReturnValue(new Promise((resolve) => (xong = resolve)));
    renderView();
    await dienForm(user);
    const nut = screen.getByRole("button", { name: "Gửi phiếu" });
    await user.dblClick(nut);
    expect(post).toHaveBeenCalledTimes(1);
    expect(post.mock.calls[0][1].body).toMatchObject({
      maCanHo: "A-0101",
      phanLoaiSuCo: "An ninh",
      tieuDe: "Cổng chính hỏng khóa",
      viTri: null,
    });
    xong(PHIEU_MOI);
    await waitFor(() => expect(push).toHaveBeenCalledWith("/phieu-ho-tro/TK00000007"));
  });

  it("khi có nhiều căn thì không chọn sẵn căn hộ", async () => {
    get.mockResolvedValue(["A-0101", "B-0202"]);
    renderView();
    expect(await screen.findByRole("combobox", { name: /Căn hộ/ })).toHaveTextContent("Chọn căn hộ");
  });

  it("lỗi tải danh sách căn hộ hiện thông báo lỗi", async () => {
    get.mockRejectedValue(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Lỗi hệ thống" }));
    renderView(false);
    expect(await screen.findByText("Không tải được danh sách căn hộ")).toBeInTheDocument();
  });

  describe("tệp đính kèm (spec 0039, AC-14)", () => {
    const video = (ten: string) => new File(["v"], ten, { type: "video/mp4" });

    async function chonTep(user: ReturnType<typeof userEvent.setup>, ...tep: File[]) {
      await user.upload(await screen.findByLabelText("Ảnh, video minh chứng (tùy chọn)"), tep);
    }

    it("khóa nút gửi và nối chữ vào nút trong lúc tải, mở lại khi tải xong; gửi kèm maTepDinhKem", async () => {
      const user = userEvent.setup();
      let xong: (v: { maTep: string }) => void = () => {};
      taiTep.mockReturnValueOnce(new Promise((resolve) => (xong = resolve)));
      post.mockResolvedValue({ data: PHIEU_MOI });
      const { container } = renderView();
      await dienForm(user);
      await chonTep(user, video("a.mp4"));

      const nut = await screen.findByRole("button", { name: "Gửi phiếu" });
      expect(nut).toBeDisabled();
      expect(nut).toHaveAccessibleDescription("Đang tải tệp, vui lòng chờ.");
      await expectNoA11yViolations(container);

      xong({ maTep: "TLT00000005" });
      await waitFor(() => expect(nut).toBeEnabled());
      await user.click(nut);
      expect(post.mock.calls[0][1].body).toMatchObject({ maTepDinhKem: ["TLT00000005"] });
    });

    it("không có tệp thì body không có maTepDinhKem", async () => {
      const user = userEvent.setup();
      post.mockResolvedValue({ data: PHIEU_MOI });
      renderView();
      await dienForm(user);
      await user.click(await screen.findByRole("button", { name: "Gửi phiếu" }));
      expect(post.mock.calls[0][1].body).not.toHaveProperty("maTepDinhKem");
    });

    it("có tệp tải lỗi thì khóa nút với câu riêng; bỏ tệp lỗi thì mở lại", async () => {
      const user = userEvent.setup();
      taiTep.mockRejectedValueOnce(new ApiError({ status: 413, errorCode: "PAYLOAD_TOO_LARGE", message: "x" }));
      renderView();
      await chonTep(user, video("a.mp4"));

      const nut = await screen.findByRole("button", { name: "Gửi phiếu" });
      await waitFor(() => expect(nut).toHaveAccessibleDescription("Có tệp tải lỗi: hãy thử lại hoặc bỏ tệp đó."));
      expect(nut).toBeDisabled();
      await user.click(screen.getByRole("button", { name: /^Bỏ/ }));
      await waitFor(() => expect(nut).toBeEnabled());
      // Tệp chưa tải xong không có mã nên không gọi bỏ tệp
      expect(del).not.toHaveBeenCalled();
    });

    it("422 bỏ đúng các tệp ở chỉ số bị từ chối, giữ ô khác và tệp còn lại, không gọi DELETE", async () => {
      const user = userEvent.setup();
      taiTep
        .mockResolvedValueOnce({ maTep: "TLT00000001" })
        .mockResolvedValueOnce({ maTep: "TLT00000002" })
        .mockResolvedValueOnce({ maTep: "TLT00000003" });
      post.mockRejectedValueOnce(
        new ApiError({
          status: 422,
          errorCode: "TEP_KHONG_GAN_DUOC",
          message: "x",
          errors: [{ field: "maTepDinhKem[1]", message: "x" }],
        }),
      );
      renderView();
      await dienForm(user);
      await chonTep(user, video("a.mp4"), video("b.mp4"), video("c.mp4"));
      await waitFor(() => expect(screen.getAllByText("Đã tải lên")).toHaveLength(3));
      await user.click(screen.getByRole("button", { name: "Gửi phiếu" }));

      expect(
        await screen.findByText("Tệp đính kèm đã hết hạn hoặc không dùng được, vui lòng tải lại tệp."),
      ).toBeInTheDocument();
      // Câu của ảnh chỉ số và khung lỗi chung không được hiện (AC-16)
      expect(screen.queryByText(/Ảnh đã hết hạn/)).not.toBeInTheDocument();
      expect(screen.getAllByRole("alert")).toHaveLength(1);
      expect(screen.queryByText("b.mp4")).not.toBeInTheDocument();
      expect(screen.getAllByText("a.mp4").length).toBeGreaterThan(0);
      expect(screen.getAllByText("c.mp4").length).toBeGreaterThan(0);
      expect(screen.getByLabelText(/Tiêu đề/)).toHaveValue("Cổng chính hỏng khóa");
      expect(del).not.toHaveBeenCalled();

      // Gửi lại dùng các mã còn lại
      post.mockResolvedValueOnce({ data: PHIEU_MOI });
      await user.click(screen.getByRole("button", { name: "Gửi phiếu" }));
      expect(post.mock.calls[1][1].body.maTepDinhKem).toEqual(["TLT00000001", "TLT00000003"]);
    });

    it("422 không có errors thì bỏ mọi tệp; lỗi mạng giữ nguyên các mã đã tải", async () => {
      const user = userEvent.setup();
      taiTep.mockResolvedValue({ maTep: "TLT00000001" });
      post
        .mockRejectedValueOnce(new ApiError({ status: 0, errorCode: "BACKEND_UNAVAILABLE", message: "x" }))
        .mockRejectedValueOnce(new ApiError({ status: 422, errorCode: "TEP_KHONG_GAN_DUOC", message: "x" }));
      renderView();
      await dienForm(user);
      await chonTep(user, video("a.mp4"));
      await screen.findByText("Đã tải lên");

      await user.click(screen.getByRole("button", { name: "Gửi phiếu" }));
      await waitFor(() => expect(post).toHaveBeenCalledTimes(1));
      expect(screen.getByText("Đã tải lên")).toBeInTheDocument();
      expect(taiTep).toHaveBeenCalledTimes(1);

      await user.click(screen.getByRole("button", { name: "Gửi phiếu" }));
      await waitFor(() => expect(screen.queryByText("Đã tải lên")).not.toBeInTheDocument());
      expect(screen.getByText(/Tệp đính kèm đã hết hạn/)).toBeInTheDocument();
    });
  });
});
