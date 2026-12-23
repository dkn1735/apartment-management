import type { StatusTone } from "@/components/data/status-badge";
import { ApiError } from "@/lib/api/api";
import { EMPTY_VALUE } from "@/lib/format";
import type { components } from "@/lib/api/schema";
import type { VaiTro } from "@/lib/vai-tro";

export type TaiKhoanTomTat = components["schemas"]["TaiKhoanTomTat"];
export type TaiKhoanChiTiet = components["schemas"]["TaiKhoanChiTietResponse"];
export type VaiTroTaiKhoan = components["schemas"]["VaiTroTaiKhoan"];
export type TrangThaiTaiKhoan = TaiKhoanChiTiet["trangThaiTaiKhoan"];
export type TaiKhoanToaNha = components["schemas"]["TaiKhoanToaNhaResponse"];
export type ToaNhaPhanCong = TaiKhoanToaNha["toaNha"][number];
/** Mã và tên một tòa, cho ô lọc Tòa của Admin (spec 0043). */
export type ToaNhaTomTat = components["schemas"]["ToaNhaTomTat"];

/**
 * Số ngày sau khi rời tòa thì cư dân bị ẩn mặc định (spec 0047). Đổi thì đổi cả `SO_NGAY_AN_CU_DAN_CU` trong
 * `TaiKhoanTraCuuService` của backend.
 */
export const SO_NGAY_AN_CU_DAN_CU = 90;

/** Ba trạng thái tài khoản, đúng chuỗi backend lưu (spec 0008, State transitions). */
export const TRANG_THAI: readonly TrangThaiTaiKhoan[] = ["Hoạt động", "Tạm khóa", "Ngừng hoạt động"];

export const TONE_TRANG_THAI: Readonly<Record<TrangThaiTaiKhoan, StatusTone>> = {
  "Hoạt động": "success",
  "Tạm khóa": "warning",
  "Ngừng hoạt động": "neutral",
};

/** Tên trường riêng của vai trò, trùng tên JSON của backend. */
export type TruongVaiTro =
  "chucVu" | "boPhan" | "nhiemKy" | "vaiTroBqt" | "phamViPhuTrach" | "chuyenMonKyThuat" | "viTriTruc" | "soCccd";

export type MoTaTruong = { ten: TruongVaiTro; nhan: string; toiDa: number; goiY?: string };

const T: Readonly<Record<TruongVaiTro, MoTaTruong>> = {
  chucVu: { ten: "chucVu", nhan: "Chức vụ", toiDa: 100 },
  boPhan: { ten: "boPhan", nhan: "Bộ phận", toiDa: 100 },
  nhiemKy: { ten: "nhiemKy", nhan: "Nhiệm kỳ", toiDa: 50, goiY: "Ví dụ 2025 đến 2030" },
  vaiTroBqt: { ten: "vaiTroBqt", nhan: "Vai trò trong ban quản trị", toiDa: 100 },
  phamViPhuTrach: { ten: "phamViPhuTrach", nhan: "Phạm vi phụ trách", toiDa: 150 },
  chuyenMonKyThuat: { ten: "chuyenMonKyThuat", nhan: "Chuyên môn kỹ thuật", toiDa: 150 },
  viTriTruc: { ten: "viTriTruc", nhan: "Vị trí trực", toiDa: 150 },
  soCccd: { ten: "soCccd", nhan: "Số CCCD", toiDa: 12, goiY: "12 chữ số" },
};

/** Trường bắt buộc của từng vai trò (spec 0008, bảng VaiTroRequest). */
export const TRUONG_CUA_VAI_TRO: Readonly<Record<VaiTro, readonly MoTaTruong[]>> = {
  QUAN_TRI_VIEN: [],
  BAN_QUAN_LY: [T.chucVu, T.boPhan],
  BAN_QUAN_TRI: [T.nhiemKy, T.vaiTroBqt],
  KE_TOAN: [T.phamViPhuTrach],
  KY_THUAT: [T.chuyenMonKyThuat],
  BAO_VE: [T.viTriTruc],
  CU_DAN: [T.soCccd],
};

/** Kiểm một trường vai trò như backend (AC-4); hợp lệ thì `null`. */
export function loiTruong(moTa: MoTaTruong, raw: string): string | null {
  const v = raw.trim();
  if (!v) return `Vui lòng nhập ${moTa.nhan.charAt(0).toLowerCase()}${moTa.nhan.slice(1)}`;
  if (moTa.ten === "soCccd") return /^\d{12}$/.test(v) ? null : "Số CCCD phải gồm 12 chữ số";
  return v.length > moTa.toiDa ? `${moTa.nhan} tối đa ${moTa.toiDa} ký tự` : null;
}

/**
 * Backend báo lỗi vai trò theo `vaiTro[i].<trường>`; form dùng tên trường trần vì mỗi trường chỉ thuộc một vai trò.
 */
export function doiTenTruongLoi(error: unknown): unknown {
  if (!(error instanceof ApiError)) return error;
  return new ApiError({
    status: error.status,
    errorCode: error.errorCode,
    message: error.message,
    requestId: error.requestId,
    errors: error.errors.map((e) => {
      const m = /^vaiTro\[\d+\](?:\.(.+))?$/.exec(e.field ?? "");
      if (!m) return e;
      return { ...e, field: !m[1] || m[1] === "vaiTro" ? "vaiTro" : m[1] };
    }),
  });
}

/** Khóa query chi tiết một tài khoản; danh sách dùng tiền tố `["tai-khoan"]` chung. */
export function khoaChiTiet(maNguoiDung: string) {
  return ["tai-khoan", "chi-tiet", maNguoiDung] as const;
}

/** Khóa query danh sách tòa phụ trách của một tài khoản (spec 0022, AC-15). */
export function khoaToaPhuTrach(maNguoiDung: string) {
  return ["tai-khoan", "toa-phu-trach", maNguoiDung] as const;
}

/** Câu báo khi phiên bản lệch (spec 0008, AC-17); trang tải lại chi tiết ngay sau đó. */
export const CAU_LECH_PHIEN_BAN = "Tài khoản vừa được thay đổi ở nơi khác, đã tải lại dữ liệu mới nhất.";

export function laLechPhienBan(error: unknown): boolean {
  return error instanceof ApiError && error.errorCode === "CONCURRENT_MODIFICATION";
}

/**
 * Tòa cư trú của tài khoản (spec 0042, AC-11): tên các tòa nối bằng dấu phẩy, giữ đúng thứ tự server trả (theo tên
 * tòa rồi mã tòa, spec 0045), không tự sắp lại; cư dân chưa có hồ sơ thì "Chưa có hồ sơ"; tài khoản không phải cư dân
 * thì "—".
 */
export function hienToaCuTru(toaNha: TaiKhoanTomTat["toaNha"], coCuDan: boolean): string {
  if (toaNha.length > 0) return toaNha.map((t) => t.tenToaNha).join(", ");
  return coCuDan ? "Chưa có hồ sơ" : "—";
}

/** Giá trị đặc biệt của ô lọc Tòa cho "Chưa có hồ sơ", không bao giờ lên URL (URL dùng `chuaCoHoSo=true`). */
export const LOC_CHUA_CO_HO_SO = "CHUA_CO_HO_SO";

/** Query key danh sách tòa cho ô lọc Tòa của Admin (spec 0043). */
export const LUA_CHON_TOA_QUERY_KEY = ["tai-khoan", "lua-chon-toa"] as const;

/**
 * Tòa phụ trách của tài khoản (spec 0044, AC-10): tên các tòa theo thứ tự server trả, nối bằng dấu phẩy; có vai trò
 * theo tòa mà chưa được gán thì "Chưa được gán"; còn lại thì "—". Cờ `chuaGanToa` do server tính, frontend không tự suy.
 */
export function hienToaPhuTrach(toaNhaPhuTrach: TaiKhoanTomTat["toaNhaPhuTrach"], chuaGanToa: boolean): string {
  if (toaNhaPhuTrach.length > 0) return toaNhaPhuTrach.map((t) => t.tenToaNha).join(", ");
  return chuaGanToa ? "Chưa được gán" : EMPTY_VALUE;
}

/** Giá trị đặc biệt của ô lọc Tòa phụ trách cho "Chưa được gán tòa", không bao giờ lên URL (URL dùng `chuaPhanCongToa=true`). */
export const LOC_CHUA_PHAN_CONG = "CHUA_PHAN_CONG";
