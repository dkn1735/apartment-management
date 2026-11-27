"use client";

import { NgungDongHoDialog } from "@/app/(app)/chi-so/ngung-dong-ho-dialog";
import { SuaDongHoDialog } from "@/app/(app)/chi-so/sua-dong-ho-dialog";
import { ThayDongHoDialog } from "@/app/(app)/chi-so/thay-dong-ho-dialog";
import { StatusBadge } from "@/components/data/status-badge";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { formatChiSo, toneLoaiDongHo, toneTinhTrangKy, type DongHo } from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgay, formatNgayGio } from "@/lib/format";

type BangDongHoCanHoProps = {
  danhSach: readonly DongHo[];
  caption: string;
  laBql: boolean;
  laGocNhinNhanVien: boolean;
  laDaNgung?: boolean;
};

/**
 * Bảng đồng hồ điện nước của một căn hộ (spec 0017, AC-6, AC-18, AC-19).
 * Cư dân chỉ thấy trường rút gọn; nhân viên thấy đủ chỉ số gần nhất, tình trạng kỳ và lịch sử ngừng.
 */
export function BangDongHoCanHo({
  danhSach,
  caption,
  laBql,
  laGocNhinNhanVien,
  laDaNgung = false,
}: BangDongHoCanHoProps) {
  const hienThaoTac = laBql && !laDaNgung;

  return (
    <div className="overflow-x-auto rounded-md border bg-card">
      <Table>
        <TableCaption className="sr-only">{caption}</TableCaption>
        <TableHeader>
          <TableRow>
            <TableHead scope="col">Mã đồng hồ và seri</TableHead>
            <TableHead scope="col">Loại</TableHead>
            <TableHead scope="col">Vị trí lắp đặt</TableHead>
            <TableHead scope="col" className="text-right">
              Chỉ số ban đầu
            </TableHead>
            {laGocNhinNhanVien && !laDaNgung && (
              <>
                <TableHead scope="col" className="text-right">
                  Chỉ số gần nhất
                </TableHead>
                <TableHead scope="col">Tình trạng kỳ</TableHead>
              </>
            )}
            {laGocNhinNhanVien && laDaNgung && (
              <>
                <TableHead scope="col" className="text-right">
                  Chỉ số cuối
                </TableHead>
                <TableHead scope="col">Ngày và lý do ngừng</TableHead>
              </>
            )}
            <TableHead scope="col">Ngày lắp</TableHead>
            {laGocNhinNhanVien && <TableHead scope="col">Cập nhật</TableHead>}
            {hienThaoTac && <TableHead scope="col">Thao tác</TableHead>}
          </TableRow>
        </TableHeader>
        <TableBody>
          {danhSach.map((d) => (
            <TableRow key={d.maDongHo}>
              <TableCell>
                <div className="flex flex-col gap-0.5">
                  <span className="font-medium whitespace-nowrap text-foreground">{d.maDongHo}</span>
                  <span className="type-caption text-muted-foreground">Seri: {d.soSeri ?? EMPTY_VALUE}</span>
                </div>
              </TableCell>
              <TableCell>
                <StatusBadge tone={toneLoaiDongHo(d.loaiDongHo)}>{d.loaiDongHo}</StatusBadge>
              </TableCell>
              <TableCell>{d.viTriLapDat}</TableCell>
              <TableCell className="text-right whitespace-nowrap">{formatChiSo(d.chiSoBanDau)}</TableCell>
              {laGocNhinNhanVien && !laDaNgung && (
                <>
                  <TableCell className="text-right font-medium whitespace-nowrap">
                    {formatChiSo(d.chiSoGanNhat ?? d.chiSoBanDau)}
                  </TableCell>
                  <TableCell>
                    {d.tinhTrangKy ? (
                      <StatusBadge tone={toneTinhTrangKy(d.tinhTrangKy)}>{d.tinhTrangKy}</StatusBadge>
                    ) : (
                      <span className="text-muted-foreground">{EMPTY_VALUE}</span>
                    )}
                  </TableCell>
                </>
              )}
              {laGocNhinNhanVien && laDaNgung && (
                <>
                  <TableCell className="text-right whitespace-nowrap">
                    {d.chiSoCuoi != null ? (
                      formatChiSo(d.chiSoCuoi)
                    ) : (
                      <span className="text-muted-foreground">Không đọc được</span>
                    )}
                  </TableCell>
                  <TableCell>
                    <div className="flex min-w-44 flex-col gap-0.5">
                      <span className="whitespace-nowrap">{formatNgay(d.ngayNgung)}</span>
                      {d.lyDoNgung && <span className="type-caption text-muted-foreground">{d.lyDoNgung}</span>}
                      {d.maDongHoThayThe && (
                        <span className="type-caption text-muted-foreground">Thay bằng: {d.maDongHoThayThe}</span>
                      )}
                    </div>
                  </TableCell>
                </>
              )}
              <TableCell className="whitespace-nowrap">{formatNgay(d.ngayLapDat)}</TableCell>
              {laGocNhinNhanVien && (
                <TableCell>
                  {d.capNhatLuc ? (
                    <div className="flex flex-col gap-0.5">
                      <span className="whitespace-nowrap">{formatNgayGio(d.capNhatLuc)}</span>
                      {d.hoTenNguoiCapNhat && (
                        <span className="type-caption text-muted-foreground">Bởi: {d.hoTenNguoiCapNhat}</span>
                      )}
                    </div>
                  ) : (
                    <span className="text-muted-foreground">{EMPTY_VALUE}</span>
                  )}
                </TableCell>
              )}
              {hienThaoTac && (
                <TableCell>
                  <div className="flex flex-wrap items-center gap-2">
                    <SuaDongHoDialog dongHo={d} />
                    <ThayDongHoDialog dongHo={d} />
                    <NgungDongHoDialog dongHo={d} />
                  </div>
                </TableCell>
              )}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}
