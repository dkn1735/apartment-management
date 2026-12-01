import type { StatusTone } from "@/components/data/status-badge";
import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";
import type { VaiTro } from "@/lib/vai-tro";
import { DONG_HO_QUERY_KEY, formatChiSo, type DongHo } from "./chi-so";

export type ThongTinGhiChiSo = components["schemas"]["ThongTinGhiChiSoResponse"];
export type BanGhiChiSo = components["schemas"]["BanGhiChiSoResponse"];
export type TrangThaiGhi = BanGhiChiSo["trangThaiGhi"];

export const khoaThongTinGhiChiSo = (maDongHo: string) => [...DONG_HO_QUERY_KEY, "thong-tin-ghi", maDongHo] as const;

export function duocGhiChiSo(vaiTro: readonly VaiTro[] | undefined): boolean {
  return vaiTro?.includes("KY_THUAT") ?? false;
}

export function duocSuaChiSo(vaiTro: readonly VaiTro[] | undefined): boolean {
  return Boolean(vaiTro?.some((v) => v === "KY_THUAT" || v === "BAN_QUAN_LY"));
}

const TONE_TRANG_THAI_GHI: Record<TrangThaiGhi, StatusTone> = {
  "Đã ghi nhận": "success",
  "Chờ xác minh ngoại lệ": "warning",
  "Chưa ghi nhận/Đồng hồ lỗi": "danger",
};

export function toneTrangThaiGhi(trangThai: TrangThaiGhi): StatusTone {
  return TONE_TRANG_THAI_GHI[trangThai] ?? "neutral";
}

export const CHI_SO_DOC_REGEX = /^[0-9]+([.,][0-9]{1,2})?$/;
export const CHI_SO_TOI_DA = 9_999_999_999.99;
export const GHI_CHU_TOI_DA = 500;
export const HE_SO_TANG_BAT_THUONG = 3;

/** Phân tích chuỗi chỉ số đọc từ ô nhập (spec 0018, AC-16). Chỉ nhận chữ số, tối đa 1 dấu `,` hoặc `.` và 2 chữ số thập phân. */
export function parseChiSoDoc(nhap: string): number | undefined {
  const gon = nhap.trim();
  if (!CHI_SO_DOC_REGEX.test(gon)) return undefined;
  const chuan = gon.replace(",", ".");
  const phanNguyen = chuan.split(".")[0] ?? "";
  if (phanNguyen.length > 10) return undefined;
  const so = Number(chuan);
  return Number.isFinite(so) && so >= 0 && so <= CHI_SO_TOI_DA ? so : undefined;
}

export type LoaiChiSo = "BINH_THUONG" | "TANG_VOT" | "GIAM";

export type KetQuaPhanLoaiChiSo = {
  loai: LoaiChiSo;
  batThuong: boolean;
  trangThaiGhi: "Đã ghi nhận" | "Chờ xác minh ngoại lệ";
  luongTieuThu: number | null;
  tangBatThuong: boolean;
};

/** Phân loại số đọc khớp tuyệt đối `PhanLoaiChiSo.java` (tính theo phần trăm nguyên để tránh sai số dấu phẩy động). */
export function phanLoaiChiSo(
  chiSo: number,
  chiSoKyTruoc: number,
  mucSoSanh: number | null | undefined,
): KetQuaPhanLoaiChiSo {
  const vXu = Math.round(chiSo * 100);
  const tXu = Math.round(chiSoKyTruoc * 100);
  if (vXu < tXu) {
    return {
      loai: "GIAM",
      batThuong: true,
      trangThaiGhi: "Chờ xác minh ngoại lệ",
      luongTieuThu: null,
      tangBatThuong: false,
    };
  }
  const luongXu = vXu - tXu;
  const luong = luongXu / 100;
  const mucXu = typeof mucSoSanh === "number" && Number.isFinite(mucSoSanh) ? Math.round(mucSoSanh * 100) : null;
  const tangVot = mucXu !== null && mucXu > 0 && luongXu > HE_SO_TANG_BAT_THUONG * mucXu;
  return {
    loai: tangVot ? "TANG_VOT" : "BINH_THUONG",
    batThuong: tangVot,
    trangThaiGhi: "Đã ghi nhận",
    luongTieuThu: luong,
    tangBatThuong: tangVot,
  };
}

/** Câu cảnh báo bất thường hiển thị dưới ô nhập trước khi gửi (spec 0018, AC-16). */
export function thongBaoCanhBaoChiSo(
  ketQua: KetQuaPhanLoaiChiSo,
  chiSoKyTruoc: number,
  mucSoSanh: number | null | undefined,
): string | null {
  if (ketQua.loai === "GIAM") {
    return `Chỉ số mới nhỏ hơn chỉ số kỳ trước (${formatChiSo(chiSoKyTruoc)}). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.`;
  }
  if (ketQua.loai === "TANG_VOT") {
    return `Lượng tiêu thụ ${formatChiSo(ketQua.luongTieuThu)} cao hơn 3 lần mức trung bình (${formatChiSo(mucSoSanh)}). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.`;
  }
  return null;
}

const VI_COLLATOR = new Intl.Collator("vi");

type DongHoNoiLap = Pick<DongHo, "maCanHo" | "maKhuVuc" | "loaiDongHo" | "maDongHo">;

/** Thứ tự `noiLap` giống backend (spec 0017, 0018 AC-17): căn hộ trước, khu vực chung sau, rồi mã, loại, mã đồng hồ. */
export function soSanhNoiLap(a: DongHoNoiLap, b: DongHoNoiLap): number {
  const nhomA = a.maCanHo === null ? 1 : 0;
  const nhomB = b.maCanHo === null ? 1 : 0;
  if (nhomA !== nhomB) return nhomA - nhomB;
  const noiA = a.maCanHo ?? a.maKhuVuc ?? "";
  const noiB = b.maCanHo ?? b.maKhuVuc ?? "";
  const cmpNoi = VI_COLLATOR.compare(noiA, noiB);
  if (cmpNoi !== 0) return cmpNoi;
  const cmpLoai = VI_COLLATOR.compare(a.loaiDongHo, b.loaiDongHo);
  if (cmpLoai !== 0) return cmpLoai;
  return VI_COLLATOR.compare(a.maDongHo, b.maDongHo);
}

/** Chọn đồng hồ chưa ghi kế tiếp theo thứ tự `noiLap`, bỏ qua chính đồng hồ đang mở (spec 0018, AC-17). */
export function chonDongHoTiepTheo(danhSachChuaGhi: readonly DongHo[], hienTai: DongHoNoiLap): DongHo | null {
  const khac = danhSachChuaGhi.filter((d) => d.maDongHo !== hienTai.maDongHo);
  if (khac.length === 0) return null;
  const sau = khac.find((d) => soSanhNoiLap(d, hienTai) > 0);
  return sau ?? khac[0];
}

export function layThongTinGhiChiSo(maDongHo: string): Promise<ThongTinGhiChiSo> {
  return api<ThongTinGhiChiSo>(
    client.GET("/api/v1/meters/{meterId}/readings/previous", {
      params: { path: { meterId: maDongHo } },
    }),
  );
}

export function guiGhiChiSo(body: {
  maDongHo: string;
  kyGhiChiSo: string;
  chiSoHienTai: number;
  ghiChu?: string | null;
  xacNhanBatThuong?: boolean;
  maTepAnh?: string;
}): Promise<BanGhiChiSo> {
  return api<BanGhiChiSo>(
    client.POST("/api/v1/meter-readings", {
      body: body as unknown as components["schemas"]["GhiChiSoRequest"],
    }),
  );
}

export function guiSuaChiSo(
  maBanGhi: string,
  body: {
    chiSoHienTai: number;
    ghiChu?: string | null;
    lyDo: string;
    xacNhanBatThuong?: boolean;
    /** `PUT` thay toàn bộ: vắng là bỏ ảnh (spec 0021, AC-6). */
    maTepAnh?: string;
  },
): Promise<BanGhiChiSo> {
  return api<BanGhiChiSo>(
    client.PUT("/api/v1/meter-readings/{readingId}", {
      params: { path: { readingId: maBanGhi } },
      body: body as unknown as components["schemas"]["SuaChiSoRequest"],
    }),
  );
}

type NoiDungVuaGui = Pick<BanGhiChiSo, "chiSoHienTai" | "ghiChu" | "maTepAnh" | "loaiSuCo">;

/**
 * Sau `CHISO_DA_GHI_KY_NAY`: nếu bản ghi đang lưu trùng đúng nội dung vừa gửi thì lần gửi trước đã
 * thành công mà mất response (spec 0021, AC-13). Không tải được hoặc khác nội dung thì `null`.
 */
export async function timBanGhiVuaGui(maDongHo: string, gui: NoiDungVuaGui): Promise<BanGhiChiSo | null> {
  const banGhi = await layThongTinGhiChiSo(maDongHo).then(
    (thongTin) => thongTin?.banGhiKyHienTai ?? null,
    () => null,
  );
  const trung =
    banGhi !== null &&
    banGhi.chiSoHienTai === gui.chiSoHienTai &&
    banGhi.ghiChu === gui.ghiChu &&
    banGhi.maTepAnh === gui.maTepAnh &&
    banGhi.loaiSuCo === gui.loaiSuCo;
  return trung ? banGhi : null;
}
