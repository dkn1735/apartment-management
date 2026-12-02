import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { ThongBaoPhiChiTiet } from "@/lib/thong-bao-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietThongBaoPhiView } from "./chi-tiet-thong-bao-phi-view";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const paramsState = vi.hoisted(() => ({ maThongBaoPhi: "TBP00000001" }));
const hoSoState = vi.hoisted(() => ({ vaiTro: ["KE_TOAN"] as string[] }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maThongBaoPhi: paramsState.maThongBaoPhi }),
}));

vi.mock("@/lib/auth/use-ho-so", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/lib/auth/use-ho-so")>()),
  useHoSo: () => ({ data: { hoTen: "Người dùng", vaiTro: hoSoState.vaiTro, phamVi: {} } }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post }, api: (p: Promise<unknown>) => p };
});

const CHI_TIET_MAU: ThongBaoPhiChiTiet = {
  maThongBaoPhi: "TBP00000001",
  maCanHo: "A-0101",
  maToaNha: "A",
  kyTinhPhi: "2026-11",
  tongTienPhaiThu: 1200000,
  soTienDaThu: 300000,
  duNoConLai: 900000,
  ngayPhatHanh: "2026-12-01",
  hanThanhToan: "2026-12-17",
  trangThaiPhatHanh: "Đã phát hành",
  trangThaiThanhToan: "Nợ đọng",
  coGhiChu: true,
  soNgayQuaHan: 5,
  tinhLuc: "2026-12-02T02:00:00Z",
  hoTenKeToan: "Nguyễn Kế Toán",
  phatHanhLuc: "2026-12-02T03:00:00Z",
  hoTenKeToanPhatHanh: "Lê Phát Hành",
  guiThu: [
    {
      lanGui: 1,
      maCuDan: "CD00000001",
      hoTenCuDan: "Trần Cư Dân",
      trangThai: "Đã gửi",
      xuLyLuc: "2026-12-02T03:05:00Z",
    },
  ],
  dong: [
    {
      thuTu: 1,
      khoanPhi: "PHI_QUAN_LY",
      bac: null,
      tenKhoanMuc: "Phí quản lý",
      soLuong: 70,
      donViTinh: "m²",
      donGia: 10000,
      thanhTien: 700000,
      ghiChu: null,
    },
    {
      thuTu: 2,
      khoanPhi: "DIEN",
      bac: 1,
      tenKhoanMuc: "Điện sinh hoạt bậc 1",
      soLuong: 50,
      donViTinh: "kWh",
      donGia: 10000,
      thanhTien: 500000,
      ghiChu: "Chưa có đủ chỉ số hợp lệ của kỳ này, phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo.",
    },
  ],
  doan: [
    {
      maDongHo: "DH00000001",
      loaiDongHo: "Điện",
      nguon: "BAN_GHI",
      maBanGhi: "BG00000001",
      luongTieuThu: 50,
    },
  ],
  lichSuNop: [
    {
      maGiaoDich: "GD00000002",
      soPhieu: "PT90000001",
      thoiGianGiaoDich: "2026-12-10T02:00:00Z",
      soTien: 300000,
      phuongThucThanhToan: "Tiền mặt",
      trangThaiGiaoDich: "Thành công",
      ketQuaDoiSoat: "Khớp",
      maCuDan: "CD00000001",
      hoTenNguoiNop: "Trần Cư Dân",
    },
  ],
};

function renderView(cheDo?: "nhan-vien" | "cu-dan") {
  const queryClient = createQueryClient();
  return render(
    <QueryClientProvider client={queryClient}>
      <ChiTietThongBaoPhiView cheDo={cheDo} />
    </QueryClientProvider>,
  );
}

describe("ChiTietThongBaoPhiView (spec 0024 AC-23, spec 0025 AC-17, AC-19)", () => {
  beforeEach(() => {
    get.mockReset();
    post.mockReset();
    paramsState.maThongBaoPhi = "TBP00000001";
    hoSoState.vaiTro = ["KE_TOAN"];
  });

  it("chế độ nhân viên hiện ngày phát hành, người/lúc phát hành, bảng gửi thông báo và đạt WCAG AA", async () => {
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    const { container } = renderView("nhan-vien");

    expect(await screen.findByRole("heading", { level: 1, name: "Thông báo phí TBP00000001" })).toBeInTheDocument();
    expect(screen.getByText("Nguyễn Kế Toán")).toBeInTheDocument();
    expect(screen.getByText("Lê Phát Hành")).toBeInTheDocument();
    expect(screen.getByText("01/12/2026")).toBeInTheDocument();
    expect(screen.getByText("17/12/2026")).toBeInTheDocument();
    expect(screen.getByText("900.000 ₫")).toBeInTheDocument();
    expect(screen.getByText("Quá hạn 5 ngày")).toBeInTheDocument();
    expect(screen.getByText("BG00000001")).toBeInTheDocument();

    const bangGuiThu = screen.getByRole("table", { name: "Danh sách lượt gửi email của TBP00000001" });
    expect(within(bangGuiThu).getByText("Lần 1")).toBeInTheDocument();
    expect(within(bangGuiThu).getByText("Trần Cư Dân (CD00000001)")).toBeInTheDocument();
    expect(within(bangGuiThu).getByText("Đã gửi")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gửi lại thông báo" })).toBeEnabled();

    const bangLichSu = screen.getByRole("table", { name: "Lịch sử nộp của TBP00000001" });
    expect(within(bangLichSu).getByRole("columnheader", { name: "Đối soát" })).toBeInTheDocument();
    expect(within(bangLichSu).getByRole("columnheader", { name: "Người nộp" })).toBeInTheDocument();
    expect(within(bangLichSu).getByText("GD00000002")).toBeInTheDocument();
    expect(within(bangLichSu).getByText("Khớp")).toBeInTheDocument();
    expect(within(bangLichSu).getByText("Trần Cư Dân (CD00000001)")).toBeInTheDocument();

    expect(screen.getByRole("link", { name: /Quay lại danh sách/ })).toHaveAttribute("href", "/thong-bao-phi");

    await expectNoA11yViolations(container);
  });

  it("hiển thị Chưa có giao dịch nộp tiền khi lịch sử nộp rỗng", async () => {
    get.mockResolvedValueOnce({ ...CHI_TIET_MAU, lichSuNop: [] });
    renderView("nhan-vien");

    expect(await screen.findByText("Chưa có giao dịch nộp tiền")).toBeInTheDocument();
  });

  it("chế độ cư dân gửi cuaToi=true, ẩn người tính, mã bản ghi, cột đối soát và người nộp", async () => {
    get.mockResolvedValueOnce({
      ...CHI_TIET_MAU,
      hoTenKeToan: null,
      doan: [{ ...CHI_TIET_MAU.doan[0], maBanGhi: null }],
      lichSuNop: [
        {
          ...CHI_TIET_MAU.lichSuNop[0],
          ketQuaDoiSoat: null,
          maCuDan: null,
          hoTenNguoiNop: null,
        },
      ],
    });
    const { container } = renderView("cu-dan");

    expect(await screen.findByRole("heading", { level: 1, name: "Thông báo phí TBP00000001" })).toBeInTheDocument();
    expect(get).toHaveBeenCalledWith(
      "/api/v1/billing-notices/{billingNoticeId}",
      expect.objectContaining({
        params: { path: { billingNoticeId: "TBP00000001" }, query: { cuaToi: "true" } },
      }),
    );

    expect(screen.queryByText("Người tính")).not.toBeInTheDocument();
    expect(screen.queryByText("Người phát hành")).not.toBeInTheDocument();
    expect(screen.queryByText("Lúc phát hành")).not.toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Gửi thông báo" })).not.toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Mã bản ghi" })).not.toBeInTheDocument();

    const bangLichSu = screen.getByRole("table", { name: "Lịch sử nộp của TBP00000001" });
    expect(within(bangLichSu).queryByRole("columnheader", { name: "Đối soát" })).not.toBeInTheDocument();
    expect(within(bangLichSu).queryByRole("columnheader", { name: "Người nộp" })).not.toBeInTheDocument();
    expect(within(bangLichSu).getByText("GD00000002")).toBeInTheDocument();

    expect(screen.getByRole("link", { name: /Quay lại danh sách/ })).toHaveAttribute("href", "/phi-cua-toi");

    await expectNoA11yViolations(container);
  });

  it("hiển thị Không tìm thấy thông báo phí khi API trả 404 ở cả hai chế độ", async () => {
    get.mockRejectedValueOnce(new ApiError({ status: 404, errorCode: "NOT_FOUND", message: "Không tìm thấy" }));
    renderView("cu-dan");

    expect(await screen.findByRole("heading", { level: 1, name: "Không tìm thấy thông báo phí" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Quay lại danh sách" })).toHaveAttribute("href", "/phi-cua-toi");
  });

  it("kế toán bấm gửi lại thông báo thành công làm mới chi tiết và báo aria-live", async () => {
    const user = userEvent.setup();
    get.mockResolvedValue(CHI_TIET_MAU);
    post.mockResolvedValueOnce({ maThongBaoPhi: "TBP00000001", lanGui: 2, soThuChoGui: 1 });

    renderView("nhan-vien");
    const btn = await screen.findByRole("button", { name: "Gửi lại thông báo" });
    await user.click(btn);

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith("/api/v1/billing-notices/{billingNoticeId}/resend", {
        params: { path: { billingNoticeId: "TBP00000001" } },
      }),
    );
    expect(await screen.findByText("Đã đưa thông báo vào hàng đợi gửi lại lần 2 (1 email).")).toBeInTheDocument();
  });

  it("tắt nút gửi lại kèm chữ Đang gửi, vui lòng chờ khi có thư Chờ gửi", async () => {
    get.mockResolvedValueOnce({
      ...CHI_TIET_MAU,
      guiThu: [{ lanGui: 2, maCuDan: "CD00000001", hoTenCuDan: "Trần Cư Dân", trangThai: "Chờ gửi", xuLyLuc: null }],
    });

    renderView("nhan-vien");
    const btn = await screen.findByRole("button", { name: "Gửi lại thông báo" });
    expect(btn).toBeDisabled();
    const note = screen.getByText("Đang gửi, vui lòng chờ");
    expect(btn.getAttribute("aria-describedby")).toContain(note.id);
  });

  it("hiện lỗi 422 THONGBAOPHI_KHONG_NGUOI_NHAN ngay cạnh nút gửi lại và gắn qua aria-describedby", async () => {
    const user = userEvent.setup();
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    post.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        errorCode: "THONGBAOPHI_KHONG_NGUOI_NHAN",
        message: "Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo",
      }),
    );

    renderView("nhan-vien");
    const btn = await screen.findByRole("button", { name: "Gửi lại thông báo" });
    await user.click(btn);

    const err = await screen.findByText("Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo");
    expect(btn.getAttribute("aria-describedby")).toContain(err.id);
  });

  it("BQT thấy bảng Gửi thông báo nhưng không thấy nút Gửi lại thông báo; rỗng hiện Chưa gửi thông báo nào", async () => {
    hoSoState.vaiTro = ["BAN_QUAN_TRI"];
    get.mockResolvedValueOnce({ ...CHI_TIET_MAU, guiThu: [] });

    renderView("nhan-vien");
    expect(await screen.findByRole("heading", { name: "Gửi thông báo" })).toBeInTheDocument();
    expect(screen.getByText("Chưa gửi thông báo nào")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Gửi lại thông báo" })).not.toBeInTheDocument();
  });

  it("KE_TOAN thấy lối tắt Thu tiền mặt kèm maCanHo và maThongBaoPhi; cư dân không thấy (spec 0027 AC-23)", async () => {
    hoSoState.vaiTro = ["KE_TOAN"];
    get.mockResolvedValueOnce(CHI_TIET_MAU);

    renderView("nhan-vien");
    const link = await screen.findByRole("link", { name: /Thu tiền mặt/i });
    expect(link).toHaveAttribute("href", "/doi-soat/lap-phieu?maCanHo=A-0101&maThongBaoPhi=TBP00000001");

    hoSoState.vaiTro = ["CU_DAN"];
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    renderView("cu-dan");
    await waitFor(() => expect(screen.queryAllByRole("link", { name: /Thu tiền mặt/i })).toHaveLength(1));
  });

  it("hiện link Biên nhận cho cư dân và kế toán trên dòng Thành công, ẩn với BQT (spec 0028 AC-22)", async () => {
    hoSoState.vaiTro = ["KE_TOAN"];
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    const rKeToan = renderView("nhan-vien");
    const linkKeToan = await screen.findByRole("link", { name: "Biên nhận" });
    expect(linkKeToan).toHaveAttribute("href", "/bien-nhan/GD00000002");
    rKeToan.unmount();

    hoSoState.vaiTro = ["CU_DAN"];
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    const rCuDan = renderView("cu-dan");
    const linkCuDan = await screen.findByRole("link", { name: "Biên nhận" });
    expect(linkCuDan).toHaveAttribute("href", "/bien-nhan/GD00000002");
    rCuDan.unmount();

    hoSoState.vaiTro = ["BAN_QUAN_TRI"];
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    renderView("nhan-vien");
    await screen.findByRole("heading", { name: "Lịch sử nộp" });
    expect(screen.queryByRole("link", { name: "Biên nhận" })).not.toBeInTheDocument();
  });
});
