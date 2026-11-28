"use client";

import { ChevronRight } from "lucide-react";
import Link from "next/link";
import { StatusBadge } from "@/components/data/status-badge";
import { formatChiSo, toneLoaiDongHo, toneTinhTrangKy, type DongHo } from "@/lib/chi-so";

type TheDongHoGhiProps = {
  dongHo: DongHo;
  href: string;
  hienTinhTrangKy: boolean;
};

/**
 * Thẻ đồng hồ tối ưu cho điện thoại 360px trở lên trên trang `/chi-so/ghi` (spec 0018, AC-14, AC-19).
 */
export function TheDongHoGhi({ dongHo, href, hienTinhTrangKy }: TheDongHoGhiProps) {
  const noiLap = dongHo.maCanHo ? `Căn hộ ${dongHo.maCanHo}` : (dongHo.tenKhuVuc ?? dongHo.maKhuVuc ?? "Khu vực chung");
  const chiSoGanNhat = formatChiSo(dongHo.chiSoGanNhat ?? dongHo.chiSoBanDau);

  return (
    <Link
      href={href}
      className="flex min-h-14 w-full items-center justify-between gap-3 rounded-md border bg-card p-4 text-foreground no-underline transition-colors duration-150 ease-out hover:bg-accent"
    >
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <div className="flex flex-wrap items-center gap-2">
          <span className="font-medium [overflow-wrap:anywhere] text-foreground">{noiLap}</span>
          <StatusBadge tone={toneLoaiDongHo(dongHo.loaiDongHo)}>{dongHo.loaiDongHo}</StatusBadge>
          {hienTinhTrangKy && dongHo.tinhTrangKy && (
            <StatusBadge tone={toneTinhTrangKy(dongHo.tinhTrangKy)}>{dongHo.tinhTrangKy}</StatusBadge>
          )}
        </div>
        <p className="type-caption [overflow-wrap:anywhere] text-muted-foreground">
          {dongHo.maDongHo} · {dongHo.viTriLapDat}
        </p>
        <p className="type-ui text-foreground">
          Chỉ số gần nhất: <span className="font-medium">{chiSoGanNhat}</span>
        </p>
      </div>
      <ChevronRight aria-hidden="true" className="size-5 shrink-0 text-muted-foreground" />
    </Link>
  );
}
