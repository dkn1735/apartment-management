import { api, apiTep, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";
import { formatKyHienTai } from "./chi-so";

export type TepDaTaiLen = components["schemas"]["TepDaTaiLen"];

export const khoaAnhChiSo = (maBanGhi: string, maTepAnh: string) => ["anh-chi-so", maBanGhi, maTepAnh] as const;

export function moTaAnhDongHo(maDongHo: string, ky: string): string {
  return `Ảnh đồng hồ ${maDongHo} kỳ ${formatKyHienTai(ky) ?? ky}`;
}

/** Tải ảnh đồng hồ lên, nhận mã tệp để gửi kèm bản ghi (spec 0021, AC-2, AC-12). */
export function taiAnhChiSo(anh: Blob, tenTep: string, dungClient: typeof client = client): Promise<TepDaTaiLen> {
  return api<TepDaTaiLen>(
    dungClient.POST("/api/v1/meter-readings/photos", {
      // Kiểu sinh từ OpenAPI cho phần tệp (format: binary) là `string`; đây là chỗ ép kiểu duy nhất được
      // phép. Body thật là FormData dựng ở dưới, nên trình duyệt tự đặt multipart kèm boundary.
      body: { tep: anh as unknown as string },
      bodySerializer: () => {
        const form = new FormData();
        form.append("tep", anh, tenTep);
        return form;
      },
    }),
  );
}

/** Nội dung ảnh đang gắn của bản ghi; đi qua `client` nên gặp 401 thì làm mới phiên (AC-14). */
export function layAnhChiSo(maBanGhi: string, dungClient: typeof client = client): Promise<Blob> {
  return apiTep(
    dungClient.GET("/api/v1/meter-readings/{readingId}/photo", {
      params: { path: { readingId: maBanGhi } },
      parseAs: "blob",
    }),
  );
}
