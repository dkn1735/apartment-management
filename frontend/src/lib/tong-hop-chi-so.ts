import type { StatusTone } from "@/components/data/status-badge";
import { api, client } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import { EMPTY_VALUE, formatNgay } from "@/lib/format";
import { formatChiSo, formatKyHienTai, type LoaiDongHo } from "./chi-so";

export type DongTongHop = components["schemas"]["DongTongHop"];
export type DoanTieuThu = components["schemas"]["DoanTieuThu"];
export type TomTatKy = components["schemas"]["TomTatKy"];
export type TomTatLoai = components["schemas"]["TomTatLoai"];
export type SoDongTheoTinhTrang = components["schemas"]["SoDongTheoTinhTrang"];
export type TinhTrangDong = DongTongHop["tinhTrang"];
export type TinhTrangDoan = DoanTieuThu["tinhTrang"];

/** Gốc khóa query của tổng hợp chỉ số cho kế toán (spec 0020). */
export const TONG_HOP_CHI_SO_QUERY_KEY = ["dong-ho", "tong-hop"] as const;

export const TINH_TRANG_DONG: readonly TinhTrangDong[] = ["Chưa ghi", "Chờ xác minh", "Không ghi được", "Đủ số"];

export const DON_VI_DONG_HO: Record<LoaiDongHo, string> = {
  Điện: "kWh",
  Nước: "m³",
};

export function donViDongHo(loai: LoaiDongHo): string {
  return DON_VI_DONG_HO[loai];
}

/** Định dạng lượng tiêu thụ kèm đơn vị (`kWh` hoặc `m³`), null/undefined trả `—`. */
export function formatLuongTieuThu(value: number | null | undefined, loai: LoaiDongHo): string {
  const so = formatChiSo(value);
  return so === EMPTY_VALUE ? EMPTY_VALUE : `${so} ${donViDongHo(loai)}`;
}

const TONE_TINH_TRANG_DONG: Record<TinhTrangDong, StatusTone> = {
  "Đủ số": "success",
  "Chưa ghi": "info",
  "Chờ xác minh": "warning",
  "Không ghi được": "danger",
};

export function toneTinhTrangDong(tinhTrang: TinhTrangDong): StatusTone {
  return TONE_TINH_TRANG_DONG[tinhTrang] ?? "neutral";
}

const TONE_TINH_TRANG_DOAN: Record<TinhTrangDoan, StatusTone> = {
  "Hợp lệ": "success",
  "Chưa ghi": "info",
  "Chờ xác minh": "warning",
  "Không ghi được": "danger",
  "Không đọc được": "danger",
};

export function toneTinhTrangDoan(tinhTrang: TinhTrangDoan): StatusTone {
  return TONE_TINH_TRANG_DOAN[tinhTrang] ?? "neutral";
}

/** Tính kỳ liền trước từ chuỗi `"YYYY-MM"` mà không dùng giờ trình duyệt. */
export function kyLienTruoc(ky: string): string | undefined {
  const match = /^(\d{4})-(0[1-9]|1[0-2])$/.exec(ky.trim());
  if (!match) return undefined;
  const nam = Number(match[1]);
  const thang = Number(match[2]);
  if (thang === 1) {
    return `${String(nam - 1).padStart(4, "0")}-12`;
  }
  return `${match[1]}-${String(thang - 1).padStart(2, "0")}`;
}

/** Đếm số đồng hồ phân biệt trong một dòng (một đồng hồ ngừng có thể có 2 đoạn). */
export function soDongHoCuaDong(dong: DongTongHop): number {
  return new Set(dong.doan.map((d) => d.maDongHo)).size;
}

export type NhanDong = {
  text: string;
  tone: "warning" | "neutral" | "danger" | "info";
};

export function nhanTomTatDong(dong: DongTongHop): NhanDong[] {
  const nhan: NhanDong[] = [];
  if (dong.coTheTinhLai) {
    nhan.push({ text: "Có thể tính lại", tone: "warning" });
  }
  if (soDongHoCuaDong(dong) > 1) {
    nhan.push({ text: "Nhiều đồng hồ", tone: "neutral" });
  }
  return nhan;
}

export function nhanNguonDoan(doan: DoanTieuThu): string {
  if (doan.nguon === "BAN_GHI") return "Bản ghi";
  return doan.ngayNgung ? `Đoạn ngừng ngày ${formatNgay(doan.ngayNgung)}` : "Đoạn ngừng";
}

/** Nhãn chữ của từng đoạn tiêu thụ khớp từng ký tự với spec 0020 (AC-3, AC-11). */
export function nhanDoanTieuThu(doan: DoanTieuThu): NhanDong[] {
  const nhan: NhanDong[] = [];
  if (doan.tangBatThuong) {
    nhan.push({ text: "Tăng bất thường", tone: "warning" });
  }
  if (doan.loaiNgoaiLe) {
    nhan.push({ text: `Ngoại lệ: ${doan.loaiNgoaiLe}`, tone: "info" });
  }
  if (doan.daSua) {
    nhan.push({ text: "Đã sửa", tone: "neutral" });
  }
  if (doan.biTuChoi) {
    nhan.push({
      text: doan.ghiChuXacMinh ? `Bị từ chối: ${doan.ghiChuXacMinh}` : "Bị từ chối",
      tone: "danger",
    });
  }
  if (doan.loaiSuCo) {
    nhan.push({ text: `Sự cố: ${doan.loaiSuCo}`, tone: "danger" });
  }
  if (doan.nguon === "BAN_GHI" && doan.tinhTrang === "Hợp lệ" && doan.kyChoTinhLai) {
    nhan.push({
      text: `Có thể tính lại, chờ kỳ ${formatKyHienTai(doan.kyChoTinhLai) ?? doan.kyChoTinhLai}`,
      tone: "warning",
    });
  }
  if (doan.nguon === "DOAN_NGUNG" && doan.tinhTrang === "Chờ xác minh" && doan.kyChoTinhLai) {
    nhan.push({
      text: `Chờ xác minh kỳ ${formatKyHienTai(doan.kyChoTinhLai) ?? doan.kyChoTinhLai}`,
      tone: "warning",
    });
  }
  return nhan;
}

export function khoaDongTongHop(dong: Pick<DongTongHop, "maCanHo" | "loaiDongHo">): string {
  return `${dong.maCanHo}__${dong.loaiDongHo === "Điện" ? "dien" : "nuoc"}`;
}

export function idDoanDong(dong: Pick<DongTongHop, "maCanHo" | "loaiDongHo">): string {
  return `doan-${dong.maCanHo}-${dong.loaiDongHo === "Điện" ? "dien" : "nuoc"}`;
}

export type ThamSoTongHopQuery = {
  kyGhiChiSo: string;
  maToaNha?: string;
  loaiDongHo?: string;
  tinhTrang?: string[];
  coTheTinhLai?: string;
  q?: string;
  page?: string;
  size?: string;
  sort?: string;
};

export function layTomTatChiSo(query: { kyGhiChiSo?: string; maToaNha?: string }): Promise<TomTatKy> {
  return api<TomTatKy>(
    client.GET("/api/v1/meter-readings/batch/summary", {
      params: { query },
    }),
  );
}

export function layTongHopChiSo(query: ThamSoTongHopQuery): Promise<PageResponse<DongTongHop>> {
  return api<PageResponse<DongTongHop>>(
    client.GET("/api/v1/meter-readings/batch", {
      params: { query },
    }),
  );
}
