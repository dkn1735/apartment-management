import { formatGiaKhoan, type BacGiaResponse, type KhoanBieuPhi } from "@/lib/bieu-phi";
import { formatSo } from "@/lib/format";

type BangBacGiaProps = {
  khoan: KhoanBieuPhi;
  bacGia: readonly BacGiaResponse[];
  caption: string;
};

/** Bảng bậc giá lũy tiến cho Điện sinh hoạt và Nước sinh hoạt (spec 0023, AC-13). */
export function BangBacGia({ khoan, bacGia, caption }: BangBacGiaProps) {
  if (bacGia.length === 0) {
    return null;
  }

  const laGiaPhang = bacGia.length === 1 && bacGia[0]?.denMuc == null;

  return (
    <div className="overflow-x-auto rounded-md border bg-card">
      <table className="w-full border-collapse text-left type-ui">
        <caption className="sr-only">{caption}</caption>
        <thead>
          <tr className="border-b bg-muted text-foreground">
            <th scope="col" className="px-3 py-2 font-medium">
              Bậc
            </th>
            <th scope="col" className="px-3 py-2 text-right font-medium">
              Từ <span className="block type-caption font-normal text-muted-foreground">(trên mức)</span>
            </th>
            <th scope="col" className="px-3 py-2 text-right font-medium">
              Đến
            </th>
            <th scope="col" className="px-3 py-2 text-right font-medium">
              Đơn giá
            </th>
          </tr>
        </thead>
        <tbody>
          {laGiaPhang ? (
            <tr className="border-b last:border-b-0">
              <td className="px-3 py-2">Bậc 1</td>
              <td colSpan={2} className="px-3 py-2 text-right">
                Mọi mức
              </td>
              <td className="px-3 py-2 text-right font-medium">{formatGiaKhoan(bacGia[0].donGia, khoan)}</td>
            </tr>
          ) : (
            bacGia.map((bac) => (
              <tr key={bac.thuTu} className="border-b last:border-b-0">
                <td className="px-3 py-2">Bậc {bac.thuTu}</td>
                <td className="px-3 py-2 text-right">{formatSo(bac.tuMuc)}</td>
                <td className="px-3 py-2 text-right">{bac.denMuc == null ? "Trở lên" : formatSo(bac.denMuc)}</td>
                <td className="px-3 py-2 text-right font-medium">{formatGiaKhoan(bac.donGia, khoan)}</td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}
