import { api, client } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import type { VaiTro } from "@/lib/vai-tro";
import { formatChiSo, type DongHo, type LoaiDongHo } from "./chi-so";
import { CHI_SO_DOC_REGEX, type BanGhiChiSo } from "./ghi-chi-so";

export type BanGhiHangDoi = components["schemas"]["BanGhiHangDoiResponse"];
export type LoaiSuCo = NonNullable<BanGhiChiSo["loaiSuCo"]>;
export type LoaiNgoaiLe = NonNullable<BanGhiChiSo["loaiNgoaiLe"]>;
export type KetQuaXacMinhApi = "DUYET" | "TU_CHOI";

export const LOAI_SU_CO: readonly LoaiSuCo[] = ["Đồng hồ hỏng", "Đứt niêm phong", "Không tiếp cận được"];

export const LOAI_NGOAI_LE: readonly LoaiNgoaiLe[] = ["Chấp nhận số đọc", "Quay vòng số", "Thay đồng hồ", "Điều chỉnh"];

export const QUAY_VONG_TOI_DA = 10_000_000_000;
const LUONG_TOI_DA_XU = 999_999_999_999;

/** Gốc khóa query của hàng đợi xác minh; đặt dưới `"dong-ho"` để `lamMoiDongHo` làm mới đồng thời. */
export const HANG_DOI_CHI_SO_QUERY_KEY = ["dong-ho", "hang-doi"] as const;

export function duocXacMinhChiSo(vaiTro: readonly VaiTro[] | undefined): boolean {
  return vaiTro?.includes("BAN_QUAN_LY") ?? false;
}

/** Phân tích giá trị quay vòng (> 0, tối đa 10000000000, tối đa 2 chữ số thập phân). */
export function parseGiaTriQuayVong(nhap: string): number | undefined {
  const gon = nhap.trim();
  if (!CHI_SO_DOC_REGEX.test(gon)) return undefined;
  const chuan = gon.replace(",", ".");
  const so = Number(chuan);
  return Number.isFinite(so) && so > 0 && so <= QUAY_VONG_TOI_DA ? so : undefined;
}

export type DauVaoLuongNgoaiLe = {
  giaTriQuayVong?: number;
  chiSoCuoiCu?: number;
  chiSoDauMoi?: number;
  luongTieuThu?: number;
};

export type LoiLuongNgoaiLe = {
  field: "loaiNgoaiLe" | "giaTriQuayVong" | "chiSoCuoiCu" | "chiSoDauMoi";
  message: string;
};

export type KetQuaLuongNgoaiLe = {
  luong: number | null;
  loi: LoiLuongNgoaiLe[];
};

/**
 * Tính lượng tiêu thụ xem trước theo loại ngoại lệ (spec 0019, AC-7, AC-15).
 * Tính bằng số nguyên xu khớp tuyệt đối `LuongNgoaiLe.java` ở server.
 */
export function luongNgoaiLe(
  loai: LoaiNgoaiLe,
  t: number,
  v: number,
  dauVao: DauVaoLuongNgoaiLe = {},
): KetQuaLuongNgoaiLe {
  const tXu = Math.round(t * 100);
  const vXu = Math.round(v * 100);
  const loi: LoiLuongNgoaiLe[] = [];
  let luongXu: number | null = null;

  if (loai === "Chấp nhận số đọc") {
    if (vXu < tXu) {
      loi.push({
        field: "loaiNgoaiLe",
        message: `Chỉ số ${formatChiSo(v)} nhỏ hơn chỉ số kỳ trước (${formatChiSo(t)}), không chấp nhận nguyên số được`,
      });
    } else {
      luongXu = vXu - tXu;
    }
  } else if (loai === "Quay vòng số") {
    if (vXu >= tXu) {
      loi.push({
        field: "loaiNgoaiLe",
        message: `Chỉ số ${formatChiSo(v)} không nhỏ hơn chỉ số kỳ trước (${formatChiSo(t)}), không phải quay vòng số`,
      });
    }
    if (dauVao.giaTriQuayVong !== undefined) {
      const qvXu = Math.round(dauVao.giaTriQuayVong * 100);
      if (qvXu <= tXu) {
        loi.push({
          field: "giaTriQuayVong",
          message: `Giá trị quay vòng phải lớn hơn chỉ số kỳ trước (${formatChiSo(t)})`,
        });
      } else if (loi.length === 0) {
        luongXu = qvXu - tXu + vXu;
      }
    }
  } else if (loai === "Thay đồng hồ") {
    const cuoiCuXu = dauVao.chiSoCuoiCu !== undefined ? Math.round(dauVao.chiSoCuoiCu * 100) : undefined;
    const dauMoiXu = dauVao.chiSoDauMoi !== undefined ? Math.round(dauVao.chiSoDauMoi * 100) : undefined;
    if (cuoiCuXu !== undefined && cuoiCuXu < tXu) {
      loi.push({
        field: "chiSoCuoiCu",
        message: `Chỉ số cuối của đồng hồ cũ không được nhỏ hơn chỉ số kỳ trước (${formatChiSo(t)})`,
      });
    }
    if (dauMoiXu !== undefined && dauMoiXu > vXu) {
      loi.push({
        field: "chiSoDauMoi",
        message: `Chỉ số đầu của đồng hồ mới không được lớn hơn chỉ số hiện tại (${formatChiSo(v)})`,
      });
    }
    if (cuoiCuXu !== undefined && dauMoiXu !== undefined && loi.length === 0) {
      luongXu = cuoiCuXu - tXu + (vXu - dauMoiXu);
    }
  } else {
    if (dauVao.luongTieuThu !== undefined) {
      luongXu = Math.round(dauVao.luongTieuThu * 100);
    }
  }

  if (loi.length === 0 && luongXu !== null && luongXu > LUONG_TOI_DA_XU) {
    loi.push({
      field: "loaiNgoaiLe",
      message: `Lượng tiêu thụ tính ra (${formatChiSo(luongXu / 100)}) vượt 9999999999,99`,
    });
    return { luong: null, loi };
  }

  return {
    luong: loi.length === 0 && luongXu !== null ? luongXu / 100 : null,
    loi,
  };
}

export function guiBaoSuCo(body: {
  maDongHo: string;
  kyGhiChiSo: string;
  loaiSuCo: LoaiSuCo;
  ghiChu: string;
  chiSoHienTai?: number;
  maTepAnh?: string;
}): Promise<BanGhiChiSo> {
  const payload =
    body.loaiSuCo === "Đứt niêm phong"
      ? {
          maDongHo: body.maDongHo,
          kyGhiChiSo: body.kyGhiChiSo,
          loaiSuCo: body.loaiSuCo,
          ghiChu: body.ghiChu,
          chiSoHienTai: body.chiSoHienTai,
        }
      : {
          maDongHo: body.maDongHo,
          kyGhiChiSo: body.kyGhiChiSo,
          loaiSuCo: body.loaiSuCo,
          ghiChu: body.ghiChu,
        };
  return api<BanGhiChiSo>(
    client.POST("/api/v1/meter-readings/exception-report", {
      body: {
        ...payload,
        ...(body.maTepAnh ? { maTepAnh: body.maTepAnh } : {}),
      } as unknown as components["schemas"]["BaoSuCoRequest"],
    }),
  );
}

export function guiXacMinhNgoaiLe(
  maBanGhi: string,
  body: {
    ketQua: KetQuaXacMinhApi;
    loaiNgoaiLe?: LoaiNgoaiLe;
    giaTriQuayVong?: number;
    chiSoCuoiCu?: number;
    chiSoDauMoi?: number;
    luongTieuThu?: number;
    ghiChuXacMinh: string;
  },
): Promise<BanGhiChiSo> {
  const payload: Record<string, unknown> = {
    ketQua: body.ketQua,
    ghiChuXacMinh: body.ghiChuXacMinh,
  };
  if (body.ketQua === "DUYET" && body.loaiNgoaiLe) {
    payload.loaiNgoaiLe = body.loaiNgoaiLe;
    if (body.loaiNgoaiLe === "Quay vòng số" && body.giaTriQuayVong !== undefined) {
      payload.giaTriQuayVong = body.giaTriQuayVong;
    } else if (body.loaiNgoaiLe === "Thay đồng hồ") {
      if (body.chiSoCuoiCu !== undefined) payload.chiSoCuoiCu = body.chiSoCuoiCu;
      if (body.chiSoDauMoi !== undefined) payload.chiSoDauMoi = body.chiSoDauMoi;
    } else if (body.loaiNgoaiLe === "Điều chỉnh" && body.luongTieuThu !== undefined) {
      payload.luongTieuThu = body.luongTieuThu;
    }
  }
  return api<BanGhiChiSo>(
    client.PUT("/api/v1/meter-readings/{readingId}/verify-exception", {
      params: { path: { readingId: maBanGhi } },
      body: payload as unknown as components["schemas"]["XacMinhNgoaiLeRequest"],
    }),
  );
}

export type ThamSoHangDoiQuery = {
  trangThaiGhi?: ("Chờ xác minh ngoại lệ" | "Chưa ghi nhận/Đồng hồ lỗi")[];
  maToaNha?: string;
  loaiDongHo?: LoaiDongHo;
  kyGhiChiSo?: string;
  conLoi?: boolean;
  q?: string;
  page?: string;
  size?: string;
  sort?: string;
};

export function layHangDoiChiSo(query: ThamSoHangDoiQuery): Promise<PageResponse<BanGhiHangDoi>> {
  return api<PageResponse<BanGhiHangDoi>>(
    client.GET("/api/v1/meter-readings", {
      params: {
        query: {
          ...query,
          conLoi: query.conLoi === undefined ? undefined : String(query.conLoi),
        },
      },
    }),
  );
}

export type { DongHo };
