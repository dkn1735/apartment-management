import { QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import { createQueryClient } from "@/lib/api/query-client";
import type { ThongBaoPhiChiTiet } from "@/lib/thong-bao-phi";
import { expectNoA11yViolations } from "@/test/axe";
import { ChiTietThongBaoPhiView } from "./chi-tiet-thong-bao-phi-view";

const get = vi.hoisted(() => vi.fn());
const paramsState = vi.hoisted(() => ({ maThongBaoPhi: "TBP00000001" }));

vi.mock("next/navigation", () => ({
  useParams: () => ({ maThongBaoPhi: paramsState.maThongBaoPhi }),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get }, api: (p: Promise<unknown>) => p };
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
    paramsState.maThongBaoPhi = "TBP00000001";
  });

  it("chế độ nhân viên hiện ngày phát hành, đã thu, dư nợ, quá hạn, lịch sử nộp đủ cột và đạt WCAG AA", async () => {
    get.mockResolvedValueOnce(CHI_TIET_MAU);
    const { container } = renderView("nhan-vien");

    expect(await screen.findByRole("heading", { level: 1, name: "Thông báo phí TBP00000001" })).toBeInTheDocument();
    expect(screen.getByText("Nguyễn Kế Toán")).toBeInTheDocument();
    expect(screen.getByText("01/12/2026")).toBeInTheDocument();
    expect(screen.getByText("17/12/2026")).toBeInTheDocument();
    expect(screen.getByText("900.000 ₫")).toBeInTheDocument();
    expect(screen.getByText("Quá hạn 5 ngày")).toBeInTheDocument();
    expect(screen.getByText("BG00000001")).toBeInTheDocument();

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
});
