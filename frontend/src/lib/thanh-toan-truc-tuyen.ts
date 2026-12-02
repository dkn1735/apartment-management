import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";

export type PhiCanTra = components["schemas"]["PhiCanTra"];
export type ThongBaoCanTra = components["schemas"]["ThongBaoCanTra"];
export type YeuCauDangMo = components["schemas"]["YeuCauDangMo"];
export type YeuCauThanhToan = components["schemas"]["YeuCauThanhToan"];
export type TrangThaiYeuCau = components["schemas"]["TrangThaiYeuCau"];
export type BienNhan = components["schemas"]["BienNhan"];
export type NoiDungBienNhan = components["schemas"]["NoiDungBienNhan"];
export type GiaLapRequest = components["schemas"]["GiaLapRequest"];
export type KetQuaGiaLap = components["schemas"]["KetQuaGiaLap"];

export const THANH_TOAN_TRUC_TUYEN_QUERY_KEY = ["thanh-toan-truc-tuyen"] as const;

export function phiCanTraQueryKey() {
  return [...THANH_TOAN_TRUC_TUYEN_QUERY_KEY, "phi-can-tra"] as const;
}

export function trangThaiYeuCauQueryKey(maYeuCau: string) {
  return [...THANH_TOAN_TRUC_TUYEN_QUERY_KEY, "trang-thai", maYeuCau] as const;
}

export function bienNhanQueryKey(maGiaoDich: string) {
  return [...THANH_TOAN_TRUC_TUYEN_QUERY_KEY, "bien-nhan", maGiaoDich] as const;
}

export function layPhiCanTra(): Promise<PhiCanTra> {
  return api<PhiCanTra>(client.GET("/api/v1/resident/billing-notices/unpaid"));
}

export function taoYeuCauThanhToan(maThongBaoPhi: string): Promise<YeuCauThanhToan> {
  return api<YeuCauThanhToan>(
    client.POST("/api/v1/payments/create-intent", {
      body: { maThongBaoPhi },
    }),
  );
}

export function moPhongGiaLap(maYeuCau: string, ketQua: GiaLapRequest["ketQua"]): Promise<KetQuaGiaLap> {
  return api<KetQuaGiaLap>(
    client.POST("/api/v1/payments/simulator/{maYeuCau}", {
      params: { path: { maYeuCau } },
      body: { ketQua },
    }),
  );
}

export function layTrangThaiYeuCau(maYeuCau: string): Promise<TrangThaiYeuCau> {
  return api<TrangThaiYeuCau>(
    client.GET("/api/v1/payments/status/{transactionId}", {
      params: { path: { transactionId: maYeuCau } },
    }),
  );
}

export function layBienNhan(maGiaoDich: string): Promise<BienNhan> {
  return api<BienNhan>(
    client.GET("/api/v1/payments/{transactionId}/receipt", {
      params: { path: { transactionId: maGiaoDich } },
    }),
  );
}

/** Chuyển hướng trình duyệt sang cổng thanh toán hoặc URL quay về. */
export function chuyenHuongTrinhDuyet(url: string): void {
  window.location.assign(url);
}
