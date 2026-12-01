import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { TaiKhoanToaNha } from "@/lib/tai-khoan";
import { expectNoA11yViolations } from "@/test/axe";
import { TheToaPhuTrach } from "./the-toa-phu-trach";

const get = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());
const notify = vi.hoisted(() => ({ success: vi.fn() }));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, PUT: put }, api: (p: Promise<unknown>) => p };
});

vi.mock("@/components/feedback/notify", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/components/feedback/notify")>()),
  notifySuccess: notify.success,
}));

const DU_LIEU: TaiKhoanToaNha = {
  apDung: true,
  toaNha: [
    { maToaNha: "A", tenToaNha: "Tòa A", duocGan: true, ganLuc: "2026-11-16T01:00:00Z" },
    { maToaNha: "B", tenToaNha: "Tòa B", duocGan: false, ganLuc: null },
  ],
};

function hienThi() {
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={createQueryClient()}>
      <TheToaPhuTrach maNguoiDung="ND00000020" />
    </QueryClientProvider>,
  );
  return { user, ...view };
}

beforeEach(() => {
  get.mockReset();
  put.mockReset();
  notify.success.mockReset();
});

describe("Thẻ Tòa phụ trách (spec 0022, AC-15, AC-17)", () => {
  it("apDung false hiện thông báo, không có checkbox; axe sạch", async () => {
    get.mockResolvedValue({ apDung: false, toaNha: DU_LIEU.toaNha });
    const { container } = hienThi();
    expect(
      await screen.findByText(
        "Tài khoản này không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ nên không cần gán tòa.",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Lưu" })).not.toBeInTheDocument();
    await expectNoA11yViolations(container);
  });

  it("hệ thống chưa có tòa nào thì hiện Chưa có tòa nhà nào", async () => {
    get.mockResolvedValue({ apDung: true, toaNha: [] });
    hienThi();
    expect(await screen.findByText("Chưa có tòa nhà nào")).toBeInTheDocument();
  });

  it("chọn tòa bằng bàn phím, Hủy khôi phục, Lưu gọi PUT và hiện toast; axe sạch", async () => {
    get.mockResolvedValue(DU_LIEU);
    put.mockResolvedValue({
      apDung: true,
      toaNha: [
        { maToaNha: "A", tenToaNha: "Tòa A", duocGan: true, ganLuc: "2026-11-16T01:00:00Z" },
        { maToaNha: "B", tenToaNha: "Tòa B", duocGan: true, ganLuc: "2026-12-01T01:00:00Z" },
      ],
    });
    const { user, container } = hienThi();

    const fieldset = await screen.findByRole("group", { name: "Tòa phụ trách" });
    const cbA = within(fieldset).getByRole("checkbox", { name: "A · Tòa A" });
    const cbB = within(fieldset).getByRole("checkbox", { name: "B · Tòa B" });
    expect(cbA).toBeChecked();
    expect(cbB).not.toBeChecked();
    expect(screen.getByRole("button", { name: "Lưu" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Hủy" })).toBeDisabled();

    // Thao tác hoàn toàn bằng bàn phím: Tab tới checkbox A, Tab tới B, Space để chọn
    cbA.focus();
    await user.keyboard("{Tab}");
    expect(cbB).toHaveFocus();
    await user.keyboard(" ");
    expect(cbB).toBeChecked();
    expect(screen.getByRole("button", { name: "Lưu" })).toBeEnabled();

    // Hủy trả về trạng thái đã lưu
    await user.click(screen.getByRole("button", { name: "Hủy" }));
    expect(cbB).not.toBeChecked();
    expect(screen.getByRole("button", { name: "Lưu" })).toBeDisabled();

    // Chọn lại và Lưu
    await user.click(cbB);
    await user.click(screen.getByRole("button", { name: "Lưu" }));
    await waitFor(() =>
      expect(put).toHaveBeenCalledWith("/api/v1/accounts/{maNguoiDung}/buildings", {
        params: { path: { maNguoiDung: "ND00000020" } },
        body: { maToaNha: ["A", "B"] },
      }),
    );
    expect(notify.success).toHaveBeenCalledWith("Đã cập nhật tòa phụ trách");
    expect(screen.getByRole("button", { name: "Lưu" })).toBeDisabled();
    await expectNoA11yViolations(container);
  });

  it("lỗi 409 AUTH_ROLE_NOT_BUILDING_SCOPED hiện trong role=alert nối aria-describedby và tải lại thẻ", async () => {
    get.mockResolvedValueOnce(DU_LIEU).mockResolvedValueOnce({ apDung: false, toaNha: DU_LIEU.toaNha });
    put.mockRejectedValue(
      new ApiError({
        status: 409,
        errorCode: "AUTH_ROLE_NOT_BUILDING_SCOPED",
        message: "Chỉ gán tòa cho tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ.",
        errors: [],
      }),
    );
    const { user } = hienThi();
    await user.click(await screen.findByRole("checkbox", { name: "B · Tòa B" }));
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    await waitFor(() => expect(get).toHaveBeenCalledTimes(2));
    expect(
      await screen.findByText(
        "Tài khoản này không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ nên không cần gán tòa.",
      ),
    ).toBeInTheDocument();
  });

  it("lỗi 400 VALIDATION_FAILED hiện trong role=alert nối aria-describedby và tải lại thẻ", async () => {
    get.mockResolvedValue(DU_LIEU);
    put.mockRejectedValue(
      new ApiError({
        status: 400,
        errorCode: "VALIDATION_FAILED",
        message: "Dữ liệu không hợp lệ",
        errors: [{ field: "maToaNha", message: "Không tìm thấy tòa nhà: Z" }],
      }),
    );
    const { user } = hienThi();
    const fieldset = await screen.findByRole("group", { name: "Tòa phụ trách" });
    await user.click(within(fieldset).getByRole("checkbox", { name: "B · Tòa B" }));
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Không tìm thấy tòa nhà: Z");
    expect(fieldset).toHaveAttribute("aria-describedby", alert.id);
    await waitFor(() => expect(get).toHaveBeenCalledTimes(2));
    expect(within(fieldset).getByRole("checkbox", { name: "B · Tòa B" })).not.toBeChecked();
  });

  it("lỗi 500 giữ nguyên lựa chọn chưa lưu và hiện alert", async () => {
    get.mockResolvedValue(DU_LIEU);
    put.mockRejectedValue(
      new ApiError({
        status: 500,
        errorCode: "INTERNAL_ERROR",
        message: "Lỗi hệ thống",
        errors: [],
        requestId: "req-123",
      }),
    );
    const { user } = hienThi();
    const cbB = await screen.findByRole("checkbox", { name: "B · Tòa B" });
    await user.click(cbB);
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Hệ thống đang gặp sự cố");
    expect(cbB).toBeChecked();
    expect(get).toHaveBeenCalledTimes(1);
  });

  it("tải lỗi hiện câu lỗi và nút Thử lại", async () => {
    get
      .mockRejectedValueOnce(new ApiError({ status: 400, errorCode: "VALIDATION_FAILED", message: "x", errors: [] }))
      .mockResolvedValueOnce(DU_LIEU);
    const { user } = hienThi();
    expect(await screen.findByText("Không tải được danh sách tòa phụ trách")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByRole("checkbox", { name: "A · Tòa A" })).toBeInTheDocument();
  });
});
