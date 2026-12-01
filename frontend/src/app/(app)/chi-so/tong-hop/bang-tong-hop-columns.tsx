"use client";

import { ChevronDown, ChevronUp } from "lucide-react";
import Link from "next/link";
import { createContext, useContext } from "react";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import {
  formatChiSo,
  formatLuongTieuThu,
  idDoanDong,
  khoaDongTongHop,
  nhanDoanTieuThu,
  nhanNguonDoan,
  nhanTomTatDong,
  toneLoaiDongHo,
  toneTinhTrangDoan,
  toneTinhTrangDong,
  type DongTongHop,
} from "@/lib/chi-so";
import { EMPTY_VALUE } from "@/lib/format";

const col = dataTableColumns<DongTongHop>();

type MoRongDong = { dangMoSet: ReadonlySet<string>; onBatTat: (khoa: string) => void };

/**
 * Trạng thái mở rộng đi qua context thay vì tham số của cột: TanStack dùng hàm `cell` làm
 * loại component, nên cột tạo lại mỗi lần mở rộng sẽ dựng lại nút và làm mất focus (AC-12).
 */
export const MoRongDongContext = createContext<MoRongDong>({ dangMoSet: new Set(), onBatTat: () => {} });

function NutMoRongDong({ dong }: { dong: DongTongHop }) {
  const { dangMoSet, onBatTat } = useContext(MoRongDongContext);
  const khoa = khoaDongTongHop(dong);
  const dangMo = dangMoSet.has(khoa);
  const Icon = dangMo ? ChevronUp : ChevronDown;
  return (
    <Button
      type="button"
      variant="ghost"
      size="sm"
      aria-expanded={dangMo}
      aria-controls={idDoanDong(dong)}
      onClick={() => onBatTat(khoa)}
      className="gap-1.5 whitespace-nowrap"
    >
      <Icon aria-hidden="true" className="size-4" />
      <span>{dong.doan.length} đoạn</span>{" "}
      <span className="sr-only">
        của căn {dong.maCanHo} {dong.loaiDongHo}
      </span>
    </Button>
  );
}

/** Cột bảng tổng hợp chỉ số cho kế toán (spec 0020, AC-11, AC-12); cố định để ô không bị dựng lại. */
export const COT_TONG_HOP = col.columns([
  col.accessor("maCanHo", {
    header: "Mã căn hộ",
    meta: { sortField: "maCanHo" },
    cell: (info) => (
      <Link href={`/can-ho/${info.getValue()}`} className="font-medium whitespace-nowrap">
        {info.getValue()}
      </Link>
    ),
  }),
  col.accessor("maToaNha", {
    header: "Tòa",
    cell: (info) => <span className="whitespace-nowrap">Tòa {info.getValue()}</span>,
  }),
  col.accessor("loaiDongHo", {
    header: "Loại",
    cell: (info) => <StatusBadge tone={toneLoaiDongHo(info.getValue())}>{info.getValue()}</StatusBadge>,
  }),
  col.accessor("luongTieuThu", {
    header: "Lượng tiêu thụ",
    meta: { sortField: "luongTieuThu", align: "right" },
    cell: (info) => {
      const d = info.row.original;
      return <span className="font-medium whitespace-nowrap">{formatLuongTieuThu(d.luongTieuThu, d.loaiDongHo)}</span>;
    },
  }),
  col.accessor("tinhTrang", {
    header: "Tình trạng",
    cell: (info) => <StatusBadge tone={toneTinhTrangDong(info.getValue())}>{info.getValue()}</StatusBadge>,
  }),
  col.display({
    id: "nhan",
    header: "Nhãn",
    cell: (info) => {
      const nhan = nhanTomTatDong(info.row.original);
      if (nhan.length === 0) return <span className="text-muted-foreground">{EMPTY_VALUE}</span>;
      return (
        <div className="flex flex-wrap gap-1">
          {nhan.map((muc) => (
            <Badge key={muc.text} tone={muc.tone}>
              {muc.text}
            </Badge>
          ))}
        </div>
      );
    },
  }),
  col.display({
    id: "moRong",
    header: "Đoạn tiêu thụ",
    cell: (info) => <NutMoRongDong dong={info.row.original} />,
  }),
]);

/** Bảng chi tiết từng đoạn tiêu thụ khi mở rộng một dòng (spec 0020, AC-11). */
export function BangDoanTieuThu({ dong }: { dong: DongTongHop }) {
  return (
    <div className="overflow-x-auto rounded-md border bg-card">
      <Table>
        <TableCaption className="sr-only">
          Đoạn tiêu thụ của căn {dong.maCanHo} ({dong.loaiDongHo})
        </TableCaption>
        <TableHeader>
          <TableRow>
            <TableHead>Nguồn</TableHead>
            <TableHead>Mã đồng hồ</TableHead>
            <TableHead>Số seri</TableHead>
            <TableHead className="text-right">Chỉ số đầu</TableHead>
            <TableHead className="text-right">Chỉ số cuối</TableHead>
            <TableHead className="text-right">Lượng</TableHead>
            <TableHead>Tình trạng</TableHead>
            <TableHead>Nhãn</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {dong.doan.map((doan) => {
            const nhan = nhanDoanTieuThu(doan);
            return (
              <TableRow key={`${doan.maDongHo}-${doan.nguon}-${doan.maBanGhi ?? doan.ngayNgung ?? "0"}`}>
                <TableCell className="whitespace-nowrap">{nhanNguonDoan(doan)}</TableCell>
                <TableCell className="font-medium whitespace-nowrap">{doan.maDongHo}</TableCell>
                <TableCell className="whitespace-nowrap">{doan.soSeri ?? EMPTY_VALUE}</TableCell>
                <TableCell className="text-right whitespace-nowrap">{formatChiSo(doan.chiSoDau)}</TableCell>
                <TableCell className="text-right whitespace-nowrap">{formatChiSo(doan.chiSoCuoi)}</TableCell>
                <TableCell className="text-right font-medium whitespace-nowrap">
                  {formatLuongTieuThu(doan.luongTieuThu, dong.loaiDongHo)}
                </TableCell>
                <TableCell>
                  <StatusBadge tone={toneTinhTrangDoan(doan.tinhTrang)}>{doan.tinhTrang}</StatusBadge>
                </TableCell>
                <TableCell>
                  {nhan.length === 0 ? (
                    <span className="text-muted-foreground">{EMPTY_VALUE}</span>
                  ) : (
                    <div className="flex min-w-40 flex-wrap gap-1">
                      {nhan.map((muc) => (
                        <Badge key={muc.text} tone={muc.tone} className="h-auto py-0.5 text-left whitespace-normal">
                          {muc.text}
                        </Badge>
                      ))}
                    </div>
                  )}
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
    </div>
  );
}
