import * as z from "zod";
import type { StatusTone } from "@/components/data/status-badge";
import {
  api,
  apiTep,
  backendUnavailable,
  client,
  CSRF_HEADER,
  CSRF_HEADER_VALUE,
  taoApiError,
  type ApiError,
} from "@/lib/api/api";
import { canLamMoi, lamMoiPhien } from "@/lib/api/refresh";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";

export type GuiPhieuHoTroRequest = components["schemas"]["GuiPhieuHoTroRequest"];
export type ChiTietPhieuHoTro = components["schemas"]["ChiTietPhieuHoTro"];
export type TomTatPhieuHoTro = components["schemas"]["TomTatPhieuHoTro"];
export type BuocDongThoiGian = components["schemas"]["BuocDongThoiGian"];
export type TepDinhKemPhieu = components["schemas"]["TepDinhKemPhieu"];
export type TepDaTaiLen = components["schemas"]["TepDaTaiLen"];
export type PhanLoaiSuCo = GuiPhieuHoTroRequest["phanLoaiSuCo"];

export const PHAN_LOAI_SU_CO: readonly PhanLoaiSuCo[] = ["Kỹ thuật", "An ninh", "Vệ sinh", "Dịch vụ"];

/** Sáu giá trị của `chk_ticket_trangthai` (spec 0038, AC-5). */
export const TRANG_THAI_PHIEU = [
  "Chờ tiếp nhận",
  "Từ chối tiếp nhận",
  "Đã giao việc",
  "Đang xử lý",
  "Tạm hoãn / Chờ vật tư",
  "Đã hoàn thành",
] as const;

export type TrangThaiPhieu = (typeof TRANG_THAI_PHIEU)[number];

export const TIEU_DE_TOI_THIEU = 5;
export const TIEU_DE_TOI_DA = 200;
export const MO_TA_TOI_THIEU = 10;
export const MO_TA_TOI_DA = 4000;
export const VI_TRI_TOI_DA = 200;

export const PHIEU_HO_TRO_QUERY_KEY = ["phieu-ho-tro"] as const;

export function danhSachPhieuQueryKey(tham: ThamSoDanhSachPhieu) {
  return [...PHIEU_HO_TRO_QUERY_KEY, "danh-sach", tham] as const;
}

export function chiTietPhieuQueryKey(maTicket: string) {
  return [...PHIEU_HO_TRO_QUERY_KEY, "chi-tiet", maTicket] as const;
}

export const CAN_CUA_TOI_QUERY_KEY = [...PHIEU_HO_TRO_QUERY_KEY, "can-cua-toi"] as const;

/** Đếm theo code point sau NFC và cắt khoảng trắng, đúng cách backend đếm (spec 0038, AC-2). */
export function doDaiChu(value: string): number {
  return Array.from(value.normalize("NFC").trim()).length;
}

/**
 * Luật kiểm phía client, dùng đúng các câu báo cố định của backend (spec 0038, AC-2, AC-11).
 * Ô trống và ô sai độ dài có hai câu khác nhau.
 */
export const guiPhieuSchema = z.object({
  maCanHo: z.string().min(1, "Vui lòng chọn căn hộ"),
  phanLoaiSuCo: z.string().refine((v) => (PHAN_LOAI_SU_CO as readonly string[]).includes(v), {
    message: "Vui lòng chọn phân loại hợp lệ",
  }),
  tieuDe: z
    .string()
    .refine((v) => doDaiChu(v) > 0, "Vui lòng nhập tiêu đề")
    .refine(
      (v) => doDaiChu(v) === 0 || (doDaiChu(v) >= TIEU_DE_TOI_THIEU && doDaiChu(v) <= TIEU_DE_TOI_DA),
      "Tiêu đề dài từ 5 đến 200 ký tự",
    ),
  moTaChiTiet: z
    .string()
    .refine((v) => doDaiChu(v) > 0, "Vui lòng nhập mô tả")
    .refine(
      (v) => doDaiChu(v) === 0 || (doDaiChu(v) >= MO_TA_TOI_THIEU && doDaiChu(v) <= MO_TA_TOI_DA),
      "Mô tả dài từ 10 đến 4000 ký tự",
    ),
  viTri: z.string().refine((v) => doDaiChu(v) <= VI_TRI_TOI_DA, "Vị trí dài tối đa 200 ký tự"),
});

export type GiaTriGuiPhieu = z.output<typeof guiPhieuSchema>;

/** Tông màu chip theo trạng thái phiếu. */
export function toneTrangThaiPhieu(trangThai: string): StatusTone {
  switch (trangThai) {
    case "Chờ tiếp nhận":
      return "warning";
    case "Đã giao việc":
    case "Đang xử lý":
      return "info";
    case "Đã hoàn thành":
      return "success";
    case "Từ chối tiếp nhận":
      return "danger";
    default:
      return "neutral";
  }
}

export type ThamSoDanhSachPhieu = { maCanHo?: string; trangThai?: string; page?: number; size?: number };

export function guiPhieuHoTro(values: GiaTriGuiPhieu, maTepDinhKem: string[] = []): Promise<ChiTietPhieuHoTro> {
  const viTri = values.viTri.normalize("NFC").trim();
  return api<ChiTietPhieuHoTro>(
    client.POST("/api/v1/support-tickets", {
      body: {
        maCanHo: values.maCanHo,
        phanLoaiSuCo: values.phanLoaiSuCo as PhanLoaiSuCo,
        tieuDe: values.tieuDe.normalize("NFC").trim(),
        moTaChiTiet: values.moTaChiTiet.normalize("NFC").trim(),
        viTri: viTri.length > 0 ? viTri : null,
        ...(maTepDinhKem.length > 0 ? { maTepDinhKem } : {}),
      },
    }),
  );
}

export function layChiTietPhieu(maTicket: string): Promise<ChiTietPhieuHoTro> {
  return api<ChiTietPhieuHoTro>(client.GET("/api/v1/support-tickets/{maTicket}", { params: { path: { maTicket } } }));
}

export function layDanhSachPhieu(tham: ThamSoDanhSachPhieu): Promise<PageResponse<TomTatPhieuHoTro>> {
  return api<PageResponse<TomTatPhieuHoTro>>(
    client.GET("/api/v1/resident/support-tickets", {
      params: {
        query: {
          maCanHo: tham.maCanHo,
          trangThai: tham.trangThai,
          page: tham.page !== undefined ? String(tham.page) : undefined,
          size: tham.size !== undefined ? String(tham.size) : undefined,
        },
      },
    }),
  );
}

export function layCanCuaToi(): Promise<string[]> {
  return api<string[]>(client.GET("/api/v1/resident/support-tickets/apartments"));
}

const DUONG_TAI_TEP = "/api/v1/support-tickets/upload-attachment";

/** Tải bị người dùng hủy; giao diện bỏ qua, không hiện thành lỗi. */
export class TaiTepBiHuy extends Error {
  constructor() {
    super("Đã hủy tải tệp");
    this.name = "TaiTepBiHuy";
  }
}

export type TuyChonTaiTep = { onTienTrinh?: (phanTram: number) => void; signal?: AbortSignal };

type PhanHoiXhr = { status: number; body: unknown; docHeader: (ten: string) => string | null };

function parseJson(chu: string): unknown {
  try {
    return JSON.parse(chu) as unknown;
  } catch {
    return undefined;
  }
}

function errorCodeCua(body: unknown): unknown {
  return typeof body === "object" && body !== null ? (body as { errorCode?: unknown }).errorCode : undefined;
}

function guiXhr(tep: Blob, tenTep: string, { onTienTrinh, signal }: TuyChonTaiTep): Promise<PhanHoiXhr> {
  return new Promise<PhanHoiXhr>((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    const huy = () => xhr.abort();
    const xong = () => signal?.removeEventListener("abort", huy);
    xhr.open("POST", DUONG_TAI_TEP);
    xhr.setRequestHeader(CSRF_HEADER, CSRF_HEADER_VALUE);
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) onTienTrinh?.(Math.round((event.loaded / event.total) * 100));
    };
    xhr.onload = () => {
      xong();
      resolve({
        status: xhr.status,
        body: parseJson(xhr.responseText),
        docHeader: (ten) => xhr.getResponseHeader(ten),
      });
    };
    xhr.onerror = xhr.ontimeout = () => {
      xong();
      reject(backendUnavailable(0));
    };
    xhr.onabort = () => {
      xong();
      reject(new TaiTepBiHuy());
    };
    signal?.addEventListener("abort", huy, { once: true });
    const form = new FormData();
    form.append("tep", tep, tenTep);
    xhr.send(form);
  });
}

/**
 * Tải một tệp đính kèm lên với phần trăm tiến trình (spec 0039, AC-12). Đây là lời gọi API duy nhất không
 * đi qua `api`: `fetch` chưa cho biết tiến trình gửi, nên phải dùng XMLHttpRequest. Lỗi và làm mới phiên
 * dùng chung hàm với `api` ({@link taoApiError}, {@link canLamMoi}).
 */
export async function taiTepPhieuHoTro(tep: Blob, tenTep: string, tuyChon: TuyChonTaiTep = {}): Promise<TepDaTaiLen> {
  const { signal } = tuyChon;
  let phanHoi = await guiXhr(tep, tenTep, tuyChon);
  if (canLamMoi(phanHoi.status, errorCodeCua(phanHoi.body))) {
    if (signal?.aborted) throw new TaiTepBiHuy();
    let lamMoi: Awaited<ReturnType<typeof lamMoiPhien>>;
    try {
      lamMoi = await lamMoiPhien((request) => fetch(request), location.origin);
    } catch {
      throw backendUnavailable(0);
    }
    // Hủy trong lúc chờ làm mới thì không gửi lại
    if (signal?.aborted) throw new TaiTepBiHuy();
    if (!lamMoi.ok) {
      const loi = lamMoi.response.clone();
      const body = await loi.json().catch((): undefined => undefined);
      throw taoApiError(loi.status, body, (ten) => loi.headers.get(ten));
    }
    phanHoi = await guiXhr(tep, tenTep, tuyChon);
  }
  if (phanHoi.status >= 200 && phanHoi.status < 300) {
    const data = (phanHoi.body as { data?: TepDaTaiLen } | undefined)?.data;
    if (data) return data;
  }
  throw taoApiError(phanHoi.status, phanHoi.body, phanHoi.docHeader);
}

/** Bỏ một tệp đã tải mà chưa gửi phiếu (AC-6a); luôn 204, nên lỗi của lời gọi này được bỏ qua ở chỗ gọi. */
export function boTepChuaGan(maTep: string): Promise<void> {
  return api<void>(client.DELETE("/api/v1/support-tickets/upload-attachment/{maTep}", { params: { path: { maTep } } }));
}

export const khoaTepPhieuHoTro = (maTicket: string, maTep: string) => ["tep-phieu-ho-tro", maTicket, maTep] as const;

/** Nội dung một tệp đính kèm của phiếu; đi qua `client` nên gặp 401 thì làm mới phiên (spec 0039, AC-15). */
export function layTepPhieuHoTro(maTicket: string, maTep: string): Promise<Blob> {
  return apiTep(
    client.GET("/api/v1/support-tickets/{maTicket}/attachments/{maTep}", {
      params: { path: { maTicket, maTep } },
      parseAs: "blob",
    }),
  );
}

/** Lỗi 422 gắn tệp: chỉ số trong mảng gửi đi của từng mã hỏng; rỗng khi không chỉ rõ (AC-14). */
export function chiSoTepHong(error: ApiError): number[] {
  return error.errors
    .map((loi) => /^maTepDinhKem\[(\d+)\]$/.exec(loi.field ?? "")?.[1])
    .filter((chiSo): chiSo is string => chiSo !== undefined)
    .map(Number);
}
