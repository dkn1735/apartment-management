import type { QueryClient } from "@tanstack/react-query";
import type { StatusTone } from "@/components/data/status-badge";
import type { components } from "@/lib/api/schema";
import { EMPTY_VALUE } from "@/lib/format";
import type { VaiTro } from "@/lib/vai-tro";

export type DongHo = components["schemas"]["DongHoResponse"];
export type DongHoCanHo = components["schemas"]["DongHoCanHoResponse"];
export type LoaiDongHo = DongHo["loaiDongHo"];
export type TrangThaiDongHo = DongHo["trangThaiDongHo"];
export type TinhTrangKy = NonNullable<DongHo["tinhTrangKy"]>;
export type NoiLap = "CAN_HO" | "KHU_VUC";

/** Gốc khóa query của đồng hồ; invalidate gốc này làm mới cả trang `/chi-so` và khối ở trang căn (spec 0017). */
export const DONG_HO_QUERY_KEY = ["dong-ho"] as const;

export const khoaDongHoCanHo = (maCanHo: string) => [...DONG_HO_QUERY_KEY, "can-ho", maCanHo] as const;

export function lamMoiDongHo(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: DONG_HO_QUERY_KEY });
}

export const LOAI_DONG_HO: readonly LoaiDongHo[] = ["Điện", "Nước"];

export const TRANG_THAI_DONG_HO: readonly TrangThaiDongHo[] = ["Đang hoạt động", "Ngừng sử dụng"];

export const TINH_TRANG_KY: readonly TinhTrangKy[] = ["Chưa ghi", "Đã ghi", "Chờ xác minh", "Không ghi được"];

export const NOI_LAP_LUA_CHON: ReadonlyArray<{ value: NoiLap; label: string }> = [
  { value: "CAN_HO", label: "Căn hộ" },
  { value: "KHU_VUC", label: "Khu vực chung" },
];

const TONE_TRANG_THAI_DONG_HO: Record<TrangThaiDongHo, StatusTone> = {
  "Đang hoạt động": "success",
  "Ngừng sử dụng": "neutral",
};

export function toneTrangThaiDongHo(trangThai: TrangThaiDongHo): StatusTone {
  return TONE_TRANG_THAI_DONG_HO[trangThai] ?? "neutral";
}

const TONE_TINH_TRANG_KY: Record<TinhTrangKy, StatusTone> = {
  "Đã ghi": "success",
  "Chưa ghi": "info",
  "Chờ xác minh": "warning",
  "Không ghi được": "danger",
};

export function toneTinhTrangKy(tinhTrang: TinhTrangKy): StatusTone {
  return TONE_TINH_TRANG_KY[tinhTrang] ?? "neutral";
}

const TONE_LOAI_DONG_HO: Record<LoaiDongHo, StatusTone> = {
  Điện: "warning",
  Nước: "info",
};

export function toneLoaiDongHo(loai: LoaiDongHo): StatusTone {
  return TONE_LOAI_DONG_HO[loai] ?? "neutral";
}

const CHI_SO_FORMAT = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });

/** Định dạng chỉ số kiểu Việt Nam (tối đa 2 chữ số thập phân, bỏ số 0 thừa). */
export function formatChiSo(value: number | null | undefined): string {
  return typeof value === "number" && Number.isFinite(value) ? CHI_SO_FORMAT.format(value) : EMPTY_VALUE;
}

/** Giá trị đặt sẵn vào ô chỉ số khi sửa: `1234.5` thành `1234,5`. */
export function chiSoNhap(value: number): string {
  return String(value).replace(".", ",");
}

/** Chuẩn hóa chuỗi chỉ số trước khi kiểm tra: cắt khoảng trắng, đổi dấu phẩy thành dấu chấm. */
export function chuanHoaChiSo(nhap: string): string {
  return nhap.trim().replace(",", ".");
}

export const CHI_SO_HOP_LE_REGEX = /^[0-9]{1,10}(\.[0-9]{1,2})?$/;

/** Phân tích chuỗi chỉ số thành số JSON hợp lệ (0 đến 9999999999.99, tối đa 2 chữ số thập phân); sai trả `undefined`. */
export function parseChiSo(nhap: string): number | undefined {
  const gon = chuanHoaChiSo(nhap);
  if (!CHI_SO_HOP_LE_REGEX.test(gon)) return undefined;
  const so = Number(gon);
  return Number.isFinite(so) && so >= 0 ? so : undefined;
}

/** Chuẩn hóa số seri theo quy tắc backend (AC-8): NFC, bỏ mọi khoảng trắng, viết hoa. */
export function chuanHoaSoSeri(nhap: string): string {
  return nhap.normalize("NFC").replace(/\s+/gu, "").toUpperCase();
}

export const SO_SERI_HOP_LE_REGEX = /^[A-Z0-9./-]{1,50}$/;

export const VI_TRI_TOI_DA = 150;
export const LY_DO_NGUNG_TOI_DA = 500;

/** Đếm độ dài theo code point sau NFC và cắt khoảng trắng hai đầu. */
export function doDaiCodePoint(chuoi: string): number {
  return [...chuoi.normalize("NFC").trim()].length;
}

/** Chuyển kỳ `"YYYY-MM"` từ server sang `"MM/yyyy"` (AC-17); không hợp lệ trả `undefined`. */
export function formatKyHienTai(ky: string | null | undefined): string | undefined {
  if (!ky) return undefined;
  const match = /^(\d{4})-(\d{2})$/.exec(ky.trim());
  return match ? `${match[2]}/${match[1]}` : undefined;
}

/** Chỉ `BAN_QUAN_LY` được lắp, sửa, ngừng, thay đồng hồ (AC-19). */
export function duocQuanLyDongHo(vaiTro: readonly VaiTro[] | undefined): boolean {
  return vaiTro?.includes("BAN_QUAN_LY") ?? false;
}

/**
 * Điều kiện hiện khối "Đồng hồ điện nước" trên `ChiTietCanHo` (spec 0017, AC-5, AC-18):
 * trang quản lý căn hộ (`choPhepSua = true`) hiện cho `BAN_QUAN_LY`, `BAN_QUAN_TRI`, `KE_TOAN`;
 * trang của cư dân (`choPhepSua = false`) hiện cho `CU_DAN`.
 */
export function hienKhoiDongHo(vaiTro: readonly VaiTro[] | undefined, choPhepSua: boolean): boolean {
  if (!vaiTro) return false;
  return choPhepSua
    ? vaiTro.some((v) => v === "BAN_QUAN_LY" || v === "BAN_QUAN_TRI" || v === "KE_TOAN")
    : vaiTro.includes("CU_DAN");
}

export * from "./ghi-chi-so";
export * from "./xac-minh-chi-so";
export * from "./tong-hop-chi-so";
