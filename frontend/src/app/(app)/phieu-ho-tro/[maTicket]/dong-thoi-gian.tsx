import { formatNgayGio } from "@/lib/format";
import type { BuocDongThoiGian } from "@/lib/phieu-ho-tro";
import { StatusBadge } from "@/components/data/status-badge";
import { toneTrangThaiPhieu } from "@/lib/phieu-ho-tro";

/** Dòng thời gian xử lý của phiếu: danh sách có thứ tự, cũ nhất ở trên (spec 0038, AC-12). */
export function DongThoiGian({ cacBuoc }: { cacBuoc: BuocDongThoiGian[] }) {
  if (cacBuoc.length === 0) {
    return <p className="type-ui text-muted-foreground">Chưa có bước xử lý nào được ghi lại.</p>;
  }
  return (
    <ol className="flex flex-col gap-3" aria-label="Dòng thời gian xử lý phiếu">
      {cacBuoc.map((buoc, index) => (
        <li key={`${buoc.thoiDiem}-${index}`} className="rounded-md bg-muted px-3 py-3 type-ui">
          <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
            <StatusBadge tone={toneTrangThaiPhieu(buoc.trangThai)}>{buoc.trangThai}</StatusBadge>
            <time dateTime={buoc.thoiDiem} className="text-muted-foreground">
              {formatNgayGio(buoc.thoiDiem)}
            </time>
          </div>
          <p className="mt-1">
            <span className="text-muted-foreground">Người thực hiện: </span>
            <span className="font-medium">{buoc.nguoiThucHien}</span>
          </p>
          {buoc.ghiChu && <p className="mt-1 [overflow-wrap:anywhere] whitespace-pre-wrap">{buoc.ghiChu}</p>}
        </li>
      ))}
    </ol>
  );
}
