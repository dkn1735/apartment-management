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
export type CanBoQua = components["schemas"]["CanBoQua"];
export type LyDoBoQua = CanBoQua["lyDo"];
export type ThongBaoPhiTomTat = components["schemas"]["ThongBaoPhiTomTat"];
export type ThongBaoPhiChiTiet = components["schemas"]["ThongBaoPhiChiTiet"];
export type DongChiTiet = components["schemas"]["DongChiTiet"];
export type DoanDaTinh = components["schemas"]["DoanDaTinh"];

export const THONG_BAO_PHI_QUERY_KEY = ["thong-bao-phi"] as const;
export const KY_TINH_PHI_REGEX = /^[0-9]{4}-(0[1-9]|1[0-2])$/;
export const NGAY_ISO_REGEX = /^([0-9]{4})-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$/;

export function kiemTraTinhPhiQueryKey(kyTinhPhi: string) {
  return [...THONG_BAO_PHI_QUERY_KEY, "kiem-tra", kyTinhPhi] as const;
}

export type ThamSoDanhSachThongBaoPhi = {
  kyTinhPhi?: string;
  page?: number;
  size?: number;
};

export function danhSachThongBaoPhiQueryKey(params: ThamSoDanhSachThongBaoPhi) {
  return [
    ...THONG_BAO_PHI_QUERY_KEY,
    "danh-sach",
    params.kyTinhPhi ?? "",
    params.page ?? 1,
    params.size ?? 20,
  ] as const;
}

export function chiTietThongBaoPhiQueryKey(maThongBaoPhi: string) {
  return [...THONG_BAO_PHI_QUERY_KEY, "chi-tiet", maThongBaoPhi] as const;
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

export function layDanhSachThongBaoPhi(query: ThamSoDanhSachThongBaoPhi): Promise<PageResponse<ThongBaoPhiTomTat>> {
  return api<PageResponse<ThongBaoPhiTomTat>>(
    client.GET("/api/v1/billing-notices", {
      params: {
        query: {
          kyTinhPhi: query.kyTinhPhi,
          page: query.page !== undefined ? String(query.page) : undefined,
          size: query.size !== undefined ? String(query.size) : undefined,
        },
      },
    }),
  );
}

export function layChiTietThongBaoPhi(billingNoticeId: string): Promise<ThongBaoPhiChiTiet> {
  return api<ThongBaoPhiChiTiet>(
    client.GET("/api/v1/billing-notices/{billingNoticeId}", {
      params: { path: { billingNoticeId } },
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
    case "Bản nháp":
    default:
      return "neutral";
  }
}

export function toneTrangThaiThanhToan(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Đã thanh toán":
      return "success";
    case "Chưa thanh toán":
      return "warning";
    default:
      return "neutral";
  }
}
