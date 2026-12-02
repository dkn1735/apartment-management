import type { QueryClient } from "@tanstack/react-query";
import type { StatusTone } from "@/components/data/status-badge";
import { api, client } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import { congThang } from "@/lib/bieu-phi";
import { ngayHomNay } from "@/lib/format";

export type TinhPhiRequest = components["schemas"]["TinhPhiRequest"];
export type KetQuaTinhPhiResponse = components["schemas"]["KetQuaTinhPhiResponse"];
export type KiemTraTinhPhiResponse = components["schemas"]["KiemTraTinhPhiResponse"];
export type PhatHanhRequest = components["schemas"]["PhatHanhRequest"];
export type KetQuaPhatHanhResponse = components["schemas"]["KetQuaPhatHanhResponse"];
export type KiemTraPhatHanhResponse = components["schemas"]["KiemTraPhatHanhResponse"];
export type TienDoGuiThu = components["schemas"]["TienDoGuiThu"];
export type GuiLaiRequest = components["schemas"]["GuiLaiRequest"];
export type KetQuaGuiLaiResponse = components["schemas"]["KetQuaGuiLaiResponse"];
export type KetQuaGuiLaiMotResponse = components["schemas"]["KetQuaGuiLaiMotResponse"];
export type ThuDaGui = components["schemas"]["ThuDaGui"];
export type CanBoQua = components["schemas"]["CanBoQua"];
export type LyDoBoQua = CanBoQua["lyDo"];
export type ThongBaoPhiTomTat = components["schemas"]["ThongBaoPhiTomTat"];
export type ThongBaoPhiChiTiet = components["schemas"]["ThongBaoPhiChiTiet"];
export type TongHopThongBaoPhi = components["schemas"]["TongHopThongBaoPhi"];
export type GiaoDichDaNop = components["schemas"]["GiaoDichDaNop"];
export type DongChiTiet = components["schemas"]["DongChiTiet"];
export type DoanDaTinh = components["schemas"]["DoanDaTinh"];
export type TrangThaiPhatHanh = ThongBaoPhiTomTat["trangThaiPhatHanh"];
export type TrangThaiThanhToan = ThongBaoPhiTomTat["trangThaiThanhToan"];

export const TRANG_THAI_PHAT_HANH: readonly TrangThaiPhatHanh[] = [
  "Bản nháp",
  "Đã phát hành",
  "Gửi thông báo thất bại",
];

export const TRANG_THAI_THANH_TOAN: readonly TrangThaiThanhToan[] = [
  "Chưa thanh toán",
  "Đã thanh toán một phần",
  "Đã thanh toán",
  "Nợ đọng",
];

export const THONG_BAO_PHI_QUERY_KEY = ["thong-bao-phi"] as const;
export const KY_TINH_PHI_REGEX = /^[0-9]{4}-(0[1-9]|1[0-2])$/;
export const NGAY_ISO_REGEX = /^([0-9]{4})-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$/;

export function kiemTraTinhPhiQueryKey(kyTinhPhi: string) {
  return [...THONG_BAO_PHI_QUERY_KEY, "kiem-tra", kyTinhPhi] as const;
}

export function kiemTraPhatHanhQueryKey(kyTinhPhi: string, maToaNha?: string) {
  return [...THONG_BAO_PHI_QUERY_KEY, "kiem-tra-phat-hanh", kyTinhPhi, maToaNha ?? ""] as const;
}

export type ThamSoLocThongBaoPhi = {
  kyTinhPhi?: string;
  maToaNha?: string;
  q?: string;
  trangThaiPhatHanh?: string[];
  trangThaiThanhToan?: string[];
  cuaToi?: boolean;
};

export type ThamSoDanhSachThongBaoPhi = ThamSoLocThongBaoPhi & {
  page?: number;
  size?: number;
  sort?: string;
};

export function danhSachThongBaoPhiQueryKey(params: ThamSoDanhSachThongBaoPhi) {
  return [
    ...THONG_BAO_PHI_QUERY_KEY,
    "danh-sach",
    params.kyTinhPhi ?? "",
    params.maToaNha ?? "",
    params.q ?? "",
    params.trangThaiPhatHanh ?? [],
    params.trangThaiThanhToan ?? [],
    params.cuaToi ?? false,
    params.page ?? 1,
    params.size ?? 20,
    params.sort ?? "",
  ] as const;
}

export function tongHopThongBaoPhiQueryKey(params: ThamSoLocThongBaoPhi) {
  return [
    ...THONG_BAO_PHI_QUERY_KEY,
    "tong-hop",
    params.kyTinhPhi ?? "",
    params.maToaNha ?? "",
    params.q ?? "",
    params.trangThaiPhatHanh ?? [],
    params.trangThaiThanhToan ?? [],
    params.cuaToi ?? false,
  ] as const;
}

export function chiTietThongBaoPhiQueryKey(maThongBaoPhi: string, cuaToi?: boolean) {
  return [...THONG_BAO_PHI_QUERY_KEY, "chi-tiet", maThongBaoPhi, Boolean(cuaToi)] as const;
}

export function kiemTraTinhPhi(kyTinhPhi: string): Promise<KiemTraTinhPhiResponse> {
  return api<KiemTraTinhPhiResponse>(
    client.GET("/api/v1/billing-notices/calculate/check", {
      params: { query: { kyTinhPhi } },
    }),
  );
}

export function tinhThongBaoPhi(body: TinhPhiRequest): Promise<KetQuaTinhPhiResponse> {
  return api<KetQuaTinhPhiResponse>(
    client.POST("/api/v1/billing-notices/calculate", {
      body,
    }),
  );
}

export function kiemTraPhatHanh(kyTinhPhi: string, maToaNha?: string): Promise<KiemTraPhatHanhResponse> {
  return api<KiemTraPhatHanhResponse>(
    client.GET("/api/v1/billing-notices/publish/check", {
      params: { query: { kyTinhPhi, maToaNha: maToaNha || undefined } },
    }),
  );
}

export function phatHanhThongBaoPhi(body: PhatHanhRequest): Promise<KetQuaPhatHanhResponse> {
  return api<KetQuaPhatHanhResponse>(
    client.POST("/api/v1/billing-notices/publish", {
      body,
    }),
  );
}

export function guiLaiThongBaoPhiLo(body: GuiLaiRequest): Promise<KetQuaGuiLaiResponse> {
  return api<KetQuaGuiLaiResponse>(
    client.POST("/api/v1/billing-notices/resend", {
      body,
    }),
  );
}

export function guiLaiThongBaoPhiMot(billingNoticeId: string): Promise<KetQuaGuiLaiMotResponse> {
  return api<KetQuaGuiLaiMotResponse>(
    client.POST("/api/v1/billing-notices/{billingNoticeId}/resend", {
      params: { path: { billingNoticeId } },
    }),
  );
}

export function layDanhSachThongBaoPhi(query: ThamSoDanhSachThongBaoPhi): Promise<PageResponse<ThongBaoPhiTomTat>> {
  return api<PageResponse<ThongBaoPhiTomTat>>(
    client.GET("/api/v1/billing-notices", {
      params: {
        query: {
          kyTinhPhi: query.kyTinhPhi,
          maToaNha: query.maToaNha,
          q: query.q,
          trangThaiPhatHanh: query.trangThaiPhatHanh?.length
            ? (query.trangThaiPhatHanh as TrangThaiPhatHanh[])
            : undefined,
          trangThaiThanhToan: query.trangThaiThanhToan?.length
            ? (query.trangThaiThanhToan as TrangThaiThanhToan[])
            : undefined,
          cuaToi: query.cuaToi ? "true" : undefined,
          page: query.page,
          size: query.size,
          sort: query.sort,
        },
      },
    }),
  );
}

export function layTongHopThongBaoPhi(query: ThamSoLocThongBaoPhi): Promise<TongHopThongBaoPhi> {
  return api<TongHopThongBaoPhi>(
    client.GET("/api/v1/billing-notices/summary", {
      params: {
        query: {
          kyTinhPhi: query.kyTinhPhi,
          maToaNha: query.maToaNha,
          q: query.q,
          trangThaiPhatHanh: query.trangThaiPhatHanh?.length
            ? (query.trangThaiPhatHanh as TrangThaiPhatHanh[])
            : undefined,
          trangThaiThanhToan: query.trangThaiThanhToan?.length
            ? (query.trangThaiThanhToan as TrangThaiThanhToan[])
            : undefined,
          cuaToi: query.cuaToi ? "true" : undefined,
        },
      },
    }),
  );
}

export function layChiTietThongBaoPhi(
  billingNoticeId: string,
  options?: { cuaToi?: boolean },
): Promise<ThongBaoPhiChiTiet> {
  return api<ThongBaoPhiChiTiet>(
    client.GET("/api/v1/billing-notices/{billingNoticeId}", {
      params: {
        path: { billingNoticeId },
        query: options?.cuaToi ? { cuaToi: "true" } : undefined,
      },
    }),
  );
}

export function lamMoiThongBaoPhi(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: THONG_BAO_PHI_QUERY_KEY });
}

/** Kỳ hiện tại `YYYY-MM` theo giờ trình duyệt, chỉ dùng để gợi ý mặc định (AC-22). */
export function kyHienTaiTrinhDuyet(now: Date = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  return `${year}-${month}`;
}

/** Tháng liền trước `kyHienTaiTrinhDuyet` (AC-22). */
export function kyMacDinh(now: Date = new Date()): string {
  return congThang(kyHienTaiTrinhDuyet(now), -1);
}

/** Cộng `soNgay` vào ngày ISO `YYYY-MM-DD` (không lệch múi giờ). */
export function congNgayIso(ngayIso: string, soNgay: number): string {
  const match = NGAY_ISO_REGEX.exec(ngayIso.trim());
  if (!match) return "";
  const date = new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3]) + soNgay));
  const y = date.getUTCFullYear();
  const m = String(date.getUTCMonth() + 1).padStart(2, "0");
  const d = String(date.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

/** Kiểm tra chuỗi `YYYY-MM-DD` có phải ngày lịch hợp lệ không. */
export function laNgayIsoHopLe(ngayIso: string): boolean {
  const match = NGAY_ISO_REGEX.exec(ngayIso.trim());
  if (!match) return false;
  const y = Number(match[1]);
  const m = Number(match[2]);
  const d = Number(match[3]);
  const check = new Date(Date.UTC(y, m - 1, d));
  return check.getUTCFullYear() === y && check.getUTCMonth() === m - 1 && check.getUTCDate() === d;
}

/** Hạn thanh toán mặc định: hôm nay + 15 ngày (AC-22). */
export function hanThanhToanMacDinh(now: Date = new Date()): string {
  return congNgayIso(ngayHomNay(now), 15);
}

export const NHAN_LY_DO_BO_QUA: Record<LyDoBoQua, string> = {
  DA_PHAT_HANH: "Đã phát hành",
  CHO_XAC_MINH: "Còn chỉ số chờ xác minh",
  CO_THE_TINH_LAI: "Chỉ số có thể bị tính lại",
};

export const NHAN_NGUON_DOAN: Record<DoanDaTinh["nguon"], string> = {
  BAN_GHI: "Bản ghi chỉ số",
  DOAN_NGUNG: "Đoạn ngừng đồng hồ",
};

export function toneTrangThaiPhatHanh(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Đã phát hành":
      return "info";
    case "Gửi thông báo thất bại":
      return "danger";
    case "Bản nháp":
    default:
      return "neutral";
  }
}

export function toneTrangThaiThu(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Chờ gửi":
      return "warning";
    case "Đã gửi":
      return "success";
    case "Thất bại":
      return "danger";
    case "Bỏ qua":
    default:
      return "neutral";
  }
}

export function toneTrangThaiThanhToan(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Đã thanh toán":
      return "success";
    case "Đã thanh toán một phần":
      return "info";
    case "Chưa thanh toán":
      return "warning";
    case "Nợ đọng":
      return "danger";
    default:
      return "neutral";
  }
}

export function nhanTrangThaiThanhToan(trangThai: string, soNgayQuaHan?: number | null): string {
  if (trangThai === "Nợ đọng" && soNgayQuaHan != null) {
    return `Nợ đọng · quá ${soNgayQuaHan} ngày`;
  }
  return trangThai;
}

export function toneTrangThaiGiaoDich(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Thành công":
      return "success";
    case "Đang xác minh":
      return "warning";
    case "Thất bại":
      return "danger";
    case "Đã hủy":
    default:
      return "neutral";
  }
}

export function toneKetQuaDoiSoat(ketQua: string): StatusTone {
  switch (ketQua) {
    case "Khớp":
      return "success";
    case "Chờ đối soát":
      return "warning";
    case "Chênh lệch":
    case "Không tìm thấy hóa đơn":
      return "danger";
    default:
      return "neutral";
  }
}
