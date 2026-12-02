import type { StatusTone } from "@/components/data/status-badge";
import { api, client } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import { EMPTY_VALUE, formatSo } from "@/lib/format";

export type DanhMucBieuPhiResponse = components["schemas"]["DanhMucBieuPhiResponse"];
export type KhoanBieuPhiResponse = components["schemas"]["KhoanBieuPhiResponse"];
export type PhienBanBieuPhiResponse = components["schemas"]["PhienBanBieuPhiResponse"];
export type BacGiaResponse = components["schemas"]["BacGiaResponse"];
export type BanHanhBieuPhiRequest = components["schemas"]["BanHanhBieuPhiRequest"];
export type KhoanBieuPhi = KhoanBieuPhiResponse["khoan"];
export type KieuGia = KhoanBieuPhiResponse["kieuGia"];
export type TrangThaiBieuPhi = PhienBanBieuPhiResponse["trangThai"];

export const BIEU_PHI_QUERY_KEY = ["bieu-phi"] as const;

export function danhMucBieuPhiQueryKey() {
  return [...BIEU_PHI_QUERY_KEY, "danh-muc"] as const;
}

export type ThamSoLichSuBieuPhi = {
  khoan?: string;
  page?: string;
  size?: string;
};

export function lichSuBieuPhiQueryKey(params: ThamSoLichSuBieuPhi) {
  return [...BIEU_PHI_QUERY_KEY, "lich-su", params.khoan ?? "", params.page ?? "1", params.size ?? "20"] as const;
}

export function layDanhMucBieuPhi(): Promise<DanhMucBieuPhiResponse> {
  return api<DanhMucBieuPhiResponse>(client.GET("/api/v1/service-tariffs"));
}

export function layLichSuBieuPhi(query: ThamSoLichSuBieuPhi): Promise<PageResponse<PhienBanBieuPhiResponse>> {
  return api<PageResponse<PhienBanBieuPhiResponse>>(
    client.GET("/api/v1/service-tariffs/history", {
      params: { query },
    }),
  );
}

export function banHanhBieuPhi(body: BanHanhBieuPhiRequest): Promise<PhienBanBieuPhiResponse> {
  return api<PhienBanBieuPhiResponse>(
    client.POST("/api/v1/service-tariffs", {
      body,
    }),
  );
}

export function huyBieuPhi(tariffId: string, lyDo: string): Promise<PhienBanBieuPhiResponse> {
  return api<PhienBanBieuPhiResponse>(
    client.POST("/api/v1/service-tariffs/{tariffId}/cancel", {
      params: { path: { tariffId } },
      body: { lyDo },
    }),
  );
}

export const THU_TU_KHOAN: readonly KhoanBieuPhi[] = [
  "PHI_QUAN_LY",
  "GUI_XE_O_TO",
  "GUI_XE_MAY",
  "GUI_XE_MAY_DIEN",
  "GUI_XE_DAP",
  "DIEN",
  "NUOC",
];

export const NHAN_KHOAN: Record<KhoanBieuPhi, string> = {
  PHI_QUAN_LY: "Phí quản lý",
  GUI_XE_O_TO: "Phí gửi xe ô tô",
  GUI_XE_MAY: "Phí gửi xe máy",
  GUI_XE_MAY_DIEN: "Phí gửi xe máy điện",
  GUI_XE_DAP: "Phí gửi xe đạp",
  DIEN: "Điện sinh hoạt",
  NUOC: "Nước sinh hoạt",
};

export const KHOAN_GUI_XE: readonly KhoanBieuPhi[] = ["GUI_XE_O_TO", "GUI_XE_MAY", "GUI_XE_MAY_DIEN", "GUI_XE_DAP"];

export function laKhoanHopLe(value: string | null | undefined): value is KhoanBieuPhi {
  return Boolean(value && (THU_TU_KHOAN as readonly string[]).includes(value));
}

export function laKhoanBacGia(khoan: KhoanBieuPhi): boolean {
  return khoan === "DIEN" || khoan === "NUOC";
}

/** Hậu tố đơn vị tiền suy từ `khoan`, không đọc từ `donViTinh` (spec 0023, AC-13). */
export function hauToDonVi(khoan: KhoanBieuPhi): string {
  switch (khoan) {
    case "PHI_QUAN_LY":
      return "đ/m²/tháng";
    case "GUI_XE_O_TO":
    case "GUI_XE_MAY":
    case "GUI_XE_MAY_DIEN":
    case "GUI_XE_DAP":
      return "đ/xe/tháng";
    case "DIEN":
      return "đ/kWh";
    case "NUOC":
      return "đ/m³";
  }
}

export function formatGiaKhoan(donGia: number | null | undefined, khoan: KhoanBieuPhi): string {
  const so = formatSo(donGia);
  return so === EMPTY_VALUE ? EMPTY_VALUE : `${so} ${hauToDonVi(khoan)}`;
}

const THANG_REGEX = /^(\d{4})-(0[1-9]|1[0-2])$/;

/** Chuyển `"2026-12"` thành `"12/2026"` (không dùng `Date`). */
export function formatThangNam(thangHieuLuc: string | null | undefined): string {
  if (!thangHieuLuc) return EMPTY_VALUE;
  const match = THANG_REGEX.exec(thangHieuLuc.trim());
  if (!match) return EMPTY_VALUE;
  return `${match[2]}/${match[1]}`;
}

/** Cộng `soThang` vào chuỗi `"YYYY-MM"` thuần, không qua giờ trình duyệt. */
export function congThang(thang: string, soThang: number): string {
  const match = THANG_REGEX.exec(thang.trim());
  if (!match) return "";
  const tongThang = Number(match[1]) * 12 + (Number(match[2]) - 1) + soThang;
  const namMoi = Math.floor(tongThang / 12);
  const thangMoi = (tongThang % 12) + 1;
  return `${String(namMoi).padStart(4, "0")}-${String(thangMoi).padStart(2, "0")}`;
}

const TONE_TRANG_THAI: Record<TrangThaiBieuPhi, StatusTone> = {
  "Đang áp dụng": "success",
  "Sắp áp dụng": "info",
  "Hết hiệu lực": "neutral",
  "Đã hủy": "danger",
};

export function toneTrangThaiBieuPhi(trangThai: TrangThaiBieuPhi): StatusTone {
  return TONE_TRANG_THAI[trangThai] ?? "neutral";
}

/** Phiên bản mới nhất của khoản để điền sẵn form ban hành: bản cuối `sapApDung`, không thì `dangApDung` (AC-15). */
export function phienBanMoiNhatCuaKhoan(khoanInfo?: KhoanBieuPhiResponse | null): PhienBanBieuPhiResponse | null {
  if (!khoanInfo) return null;
  if (khoanInfo.sapApDung.length > 0) {
    return khoanInfo.sapApDung[khoanInfo.sapApDung.length - 1] ?? null;
  }
  return khoanInfo.dangApDung ?? null;
}
