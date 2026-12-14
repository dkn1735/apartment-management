import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import type { DoiTuyChonCanhBaoIp, TuyChonCanhBaoIp } from "@/lib/canh-bao-ip";
import { expectNoA11yViolations } from "@/test/axe";
import { KhoiCanhBaoIp } from "./khoi-canh-bao-ip";

const gia = vi.hoisted(() => ({
  get: vi.fn(),
  put: vi.fn(),
}));

vi.mock("@/lib/api/api", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/api/api")>()),
  // `client` giả trả lại body của PUT, để `api` giả biết đang gọi gì
  client: { GET: () => null, PUT: (_: string, o: { body: unknown }) => o.body },
  api: (goi: unknown) => (goi === null ? gia.get() : gia.put(goi)),
}));

const MAC_DINH: TuyChonCanhBaoIp = {
  nhanSapChan: true,
  nhanDaChan: false,
  toiLaNguoiNhanSapChan: true,
  toiLaNguoiNhanDaChan: false,
  soNguoiKhacNhanSapChan: 2,
  soNguoiKhacNhanDaChan: 0,
};

const SAP = "Thư khi IP sắp bị chặn";
const DA = "Thư khi IP đã bị chặn";

function dung(email = "admin@chungcu.test") {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <h2 id="ho-so-canh-bao-ip" tabIndex={-1}>
        Cảnh báo IP
      </h2>
      <KhoiCanhBaoIp email={email} />
    </QueryClientProvider>,
  );
}

const congTac = (ten: string) => screen.findByRole("switch", { name: ten });

beforeEach(() => {
  window.location.hash = "";
  gia.get.mockReset().mockResolvedValue(MAC_DINH);
  gia.put.mockReset().mockImplementation((body: DoiTuyChonCanhBaoIp) => Promise.resolve({ ...MAC_DINH, ...body }));
});

describe("Khối cảnh báo IP (spec 0036)", () => {
  it("hiện hai công tắc, mô tả và số người nhận khác", async () => {
    const { container } = dung();
    expect(await congTac(SAP)).toBeChecked();
    expect(await congTac(DA)).not.toBeChecked();
    expect(await congTac(SAP)).toHaveAccessibleDescription(/3\/4 ngưỡng.*2 Quản trị viên khác đang nhận/);
    expect(await congTac(DA)).toHaveAccessibleDescription(/Chưa có Quản trị viên nào khác nhận/);
    expect(screen.queryByText(/chưa có email/)).not.toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("email rỗng thì nhắc không nhận được thư", async () => {
    dung("  ");
    expect(await screen.findByText(/chưa có email/)).toBeInTheDocument();
  });

  it("gạt thì gửi cả hai giá trị, vô hiệu cả hai lúc lưu rồi trả focus", async () => {
    let xong: (v: TuyChonCanhBaoIp) => void = () => {};
    gia.put.mockImplementation(() => new Promise((resolve) => (xong = resolve)));
    dung();
    (await congTac(DA)).focus();
    await userEvent.keyboard(" ");
    expect(gia.put).toHaveBeenCalledWith({ nhanSapChan: true, nhanDaChan: true });
    expect(await congTac(SAP)).toBeDisabled();
    expect(await congTac(DA)).toBeDisabled();
    expect(await congTac(DA)).toBeChecked();
    // Trình duyệt thật bỏ focus khỏi phần tử vừa bị vô hiệu; jsdom thì không
    (document.activeElement as HTMLElement).blur();
    xong({ ...MAC_DINH, nhanDaChan: true });
    await waitFor(() => expect(screen.getByRole("switch", { name: DA })).toHaveFocus());
  });

  it("lỗi lưu thì công tắc trở về và hiện câu lỗi theo errorCode", async () => {
    gia.put.mockRejectedValue(new ApiError({ status: 403, errorCode: "FORBIDDEN", message: "x" }));
    dung();
    await userEvent.click(await congTac(DA));
    expect(await screen.findByRole("alert")).toHaveTextContent("Bạn không còn quyền Quản trị viên.");
    expect(await congTac(DA)).not.toBeChecked();
  });

  it("người cuối tắt thì hỏi xác nhận; Giữ nhận thư không gửi gì", async () => {
    gia.get.mockResolvedValue({ ...MAC_DINH, soNguoiKhacNhanSapChan: 0 });
    dung();
    await userEvent.click(await congTac(SAP));
    expect(await screen.findByRole("alertdialog")).toHaveAccessibleName("Tắt cảnh báo IP sắp bị chặn?");
    expect(screen.getByRole("button", { name: "Giữ nhận thư" })).toHaveFocus();
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
    expect(gia.put).not.toHaveBeenCalled();
    expect(await congTac(SAP)).toHaveFocus();

    await userEvent.click(await congTac(SAP));
    await userEvent.click(await screen.findByRole("button", { name: "Vẫn tắt" }));
    expect(gia.put).toHaveBeenCalledWith({ nhanSapChan: false, nhanDaChan: false });
  });

  it.each([
    ["còn người khác nhận", { soNguoiKhacNhanSapChan: 1 }],
    ["mình không là người nhận", { toiLaNguoiNhanSapChan: false, soNguoiKhacNhanSapChan: 0 }],
  ])("không hỏi khi %s", async (_, khac) => {
    gia.get.mockResolvedValue({ ...MAC_DINH, ...khac });
    dung();
    await userEvent.click(await congTac(SAP));
    await waitFor(() => expect(gia.put).toHaveBeenCalledWith({ nhanSapChan: false, nhanDaChan: false }));
    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  });

  it("lỗi tải có nút Thử lại; FORBIDDEN thì không", async () => {
    gia.get.mockRejectedValueOnce(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "x" }));
    const lan = dung();
    expect(await screen.findByText("Không tải được tùy chọn cảnh báo.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await congTac(SAP)).toBeInTheDocument();
    lan.unmount();

    gia.get.mockRejectedValue(new ApiError({ status: 403, errorCode: "FORBIDDEN", message: "x" }));
    dung();
    expect(await screen.findByText("Bạn không còn quyền Quản trị viên.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Thử lại" })).not.toBeInTheDocument();
  });

  it("mở theo neo thì focus tiêu đề khi tải xong", async () => {
    window.location.hash = "#ho-so-canh-bao-ip";
    dung();
    await congTac(SAP);
    expect(screen.getByRole("heading", { name: "Cảnh báo IP" })).toHaveFocus();
  });
});
