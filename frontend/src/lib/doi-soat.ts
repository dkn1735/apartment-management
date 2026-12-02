import type { QueryClient } from "@tanstack/react-query";
import { api, client } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import { THONG_BAO_PHI_QUERY_KEY } from "@/lib/thong-bao-phi";

export type GiaoDichDoiSoat = components["schemas"]["GiaoDichDoiSoat"];
export type TongGiaoDichDoiSoat = components["schemas"]["TongGiaoDichDoiSoat"];
export type KetQuaChayDoiSoat = components["schemas"]["KetQuaChayDoiSoat"];
export type KetQuaXacNhan = components["schemas"]["KetQuaXacNhan"];
export type PhieuThu = components["schemas"]["PhieuThu"];
export type DongPhieu = components["schemas"]["DongPhieu"];
export type ChuanBiLapPhieu = components["schemas"]["ChuanBiLapPhieu"];
export type NguoiNop = components["schemas"]["NguoiNop"];
export type ThongBaoCanThu = components["schemas"]["ThongBaoCanThu"];
export type LapPhieuRequest = components["schemas"]["LapPhieuRequest"];
export type DongPhieuRequest = components["schemas"]["DongPhieuRequest"];
export type ChayDoiSoatRequest = components["schemas"]["ChayDoiSoatRequest"];
export type XacNhanRequest = components["schemas"]["XacNhanRequest"];
export type HuyGiaoDichRequest = components["schemas"]["HuyGiaoDichRequest"];

export const TRANG_THAI_GIAO_DICH = ["Đang xác minh", "Thành công", "Thất bại", "Đã hủy"] as const;
export const KET_QUA_DOI_SOAT = ["Chờ đối soát", "Khớp", "Chênh lệch", "Không tìm thấy hóa đơn"] as const;
export const PHUONG_THUC_THANH_TOAN = ["Tiền mặt", "Trực tuyến (Cổng thanh toán)", "Chuyển khoản"] as const;

export const SO_PHIEU_REGEX = /^PT[0-9]{8}$/;

export const DOI_SOAT_QUERY_KEY = ["doi-soat"] as const;

export type ThamSoLocDoiSoat = {
  trangThaiGiaoDich?: string[];
  ketQuaDoiSoat?: string[];
  phuongThuc?: string[];
  kyTinhPhi?: string;
  maToaNha?: string;
  q?: string;
  soPhieu?: string;
  tuNgay?: string;
  denNgay?: string;
};

export type ThamSoDanhSachDoiSoat = ThamSoLocDoiSoat & {
  page?: number;
  size?: number;
  sort?: string;
};

export function danhSachGiaoDichQueryKey(params: ThamSoDanhSachDoiSoat) {
  return [
    ...DOI_SOAT_QUERY_KEY,
    "danh-sach",
    params.trangThaiGiaoDich ?? [],
    params.ketQuaDoiSoat ?? [],
    params.phuongThuc ?? [],
    params.kyTinhPhi ?? "",
    params.maToaNha ?? "",
    params.q ?? "",
    params.soPhieu ?? "",
    params.tuNgay ?? "",
    params.denNgay ?? "",
    params.page ?? 1,
    params.size ?? 20,
    params.sort ?? "",
  ] as const;
}

export function tongHopGiaoDichQueryKey(params: ThamSoLocDoiSoat) {
  return [
    ...DOI_SOAT_QUERY_KEY,
    "tong-hop",
    params.trangThaiGiaoDich ?? [],
    params.ketQuaDoiSoat ?? [],
    params.phuongThuc ?? [],
    params.kyTinhPhi ?? "",
    params.maToaNha ?? "",
    params.q ?? "",
    params.soPhieu ?? "",
    params.tuNgay ?? "",
    params.denNgay ?? "",
  ] as const;
}

export function phieuThuQueryKey(soPhieu: string) {
  return [...DOI_SOAT_QUERY_KEY, "phieu-thu", soPhieu] as const;
}

export function chuanBiLapPhieuQueryKey(maCanHo: string) {
  return [...DOI_SOAT_QUERY_KEY, "chuan-bi", maCanHo] as const;
}

export function layDanhSachGiaoDich(query: ThamSoDanhSachDoiSoat): Promise<PageResponse<GiaoDichDoiSoat>> {
  return api<PageResponse<GiaoDichDoiSoat>>(
    client.GET("/api/v1/reconciliation/transactions", {
      params: {
        query: {
          trangThaiGiaoDich: query.trangThaiGiaoDich?.length ? query.trangThaiGiaoDich : undefined,
          ketQuaDoiSoat: query.ketQuaDoiSoat?.length ? query.ketQuaDoiSoat : undefined,
          phuongThuc: query.phuongThuc?.length ? query.phuongThuc : undefined,
          kyTinhPhi: query.kyTinhPhi || undefined,
          maToaNha: query.maToaNha || undefined,
          q: query.q || undefined,
          soPhieu: query.soPhieu || undefined,
          tuNgay: query.tuNgay || undefined,
          denNgay: query.denNgay || undefined,
          page: query.page != null ? String(query.page) : undefined,
          size: query.size != null ? String(query.size) : undefined,
          sort: query.sort || undefined,
        },
      },
    }),
  );
}

export function layTongHopGiaoDich(query: ThamSoLocDoiSoat): Promise<TongGiaoDichDoiSoat> {
  return api<TongGiaoDichDoiSoat>(
    client.GET("/api/v1/reconciliation/transactions/summary", {
      params: {
        query: {
          trangThaiGiaoDich: query.trangThaiGiaoDich?.length ? query.trangThaiGiaoDich : undefined,
          ketQuaDoiSoat: query.ketQuaDoiSoat?.length ? query.ketQuaDoiSoat : undefined,
          phuongThuc: query.phuongThuc?.length ? query.phuongThuc : undefined,
          kyTinhPhi: query.kyTinhPhi || undefined,
          maToaNha: query.maToaNha || undefined,
          q: query.q || undefined,
          soPhieu: query.soPhieu || undefined,
          tuNgay: query.tuNgay || undefined,
          denNgay: query.denNgay || undefined,
        },
      },
    }),
  );
}

export function chayDoiSoat(body: ChayDoiSoatRequest = {}): Promise<KetQuaChayDoiSoat> {
  return api<KetQuaChayDoiSoat>(
    client.POST("/api/v1/reconciliation/run", {
      body,
    }),
  );
}

export function xacNhanGiaoDich(transactionId: string, body: XacNhanRequest): Promise<KetQuaXacNhan> {
  return api<KetQuaXacNhan>(
    client.PUT("/api/v1/reconciliation/{transactionId}/confirm", {
      params: { path: { transactionId } },
      body,
    }),
  );
}

export function huyGiaoDich(transactionId: string, body: HuyGiaoDichRequest): Promise<KetQuaXacNhan> {
  return api<KetQuaXacNhan>(
    client.POST("/api/v1/reconciliation/{transactionId}/cancel", {
      params: { path: { transactionId } },
      body,
    }),
  );
}

export function chuanBiLapPhieu(maCanHo: string): Promise<ChuanBiLapPhieu> {
  return api<ChuanBiLapPhieu>(
    client.GET("/api/v1/payments/cash-collection/prepare", {
      params: { query: { maCanHo } },
    }),
  );
}

export function lapPhieuThu(body: LapPhieuRequest): Promise<PhieuThu> {
  return api<PhieuThu>(
    client.POST("/api/v1/payments/cash-collection", {
      body,
    }),
  );
}

export function layPhieuThu(soPhieu: string): Promise<PhieuThu> {
  return api<PhieuThu>(
    client.GET("/api/v1/payments/cash-collection/{soPhieu}", {
      params: { path: { soPhieu } },
    }),
  );
}

export function lamMoiDoiSoat(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: DOI_SOAT_QUERY_KEY });
  void queryClient.invalidateQueries({ queryKey: THONG_BAO_PHI_QUERY_KEY });
}
