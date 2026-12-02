import Link from "next/link";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { formatThangNam } from "@/lib/bieu-phi";
import { EMPTY_VALUE, formatNgay, formatTien } from "@/lib/format";
import {
  nhanTrangThaiThanhToan,
  toneTrangThaiPhatHanh,
  toneTrangThaiThanhToan,
  type ThongBaoPhiTomTat,
} from "@/lib/thong-bao-phi";

const col = dataTableColumns<ThongBaoPhiTomTat>();

/** Cột bảng tra cứu thông báo phí (spec 0025, AC-15). */
export const COT_TRA_CUU_THONG_BAO_PHI: DataTableColumn<ThongBaoPhiTomTat>[] = col.columns([
  col.accessor("maThongBaoPhi", {
    header: "Mã",
    cell: (ctx) => {
      const ma = ctx.getValue();
      return (
        <Link
          href={`/thong-bao-phi/${ma}`}
          className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          {ma}
        </Link>
      );
    },
  }),
  col.accessor("maCanHo", {
    header: "Căn hộ",
    meta: { sortField: "maCanHo" },
  }),
  col.accessor("maToaNha", {
    header: "Tòa",
  }),
  col.accessor("kyTinhPhi", {
    header: "Kỳ",
    meta: { sortField: "kyTinhPhi" },
    cell: (ctx) => formatThangNam(ctx.getValue()),
  }),
  col.accessor("tongTienPhaiThu", {
    header: "Tổng tiền",
    meta: { align: "right", sortField: "tongTienPhaiThu" },
    cell: (ctx) => formatTien(ctx.getValue()),
  }),
  col.accessor("soTienDaThu", {
    header: "Đã thu",
    meta: { align: "right" },
    cell: (ctx) => formatTien(ctx.getValue()),
  }),
  col.accessor("duNoConLai", {
    header: "Dư nợ",
    meta: { align: "right", sortField: "duNoConLai" },
    cell: (ctx) => formatTien(ctx.getValue()),
  }),
  col.accessor("hanThanhToan", {
    header: "Hạn thanh toán",
    meta: { sortField: "hanThanhToan" },
    cell: (ctx) => formatNgay(ctx.getValue()),
  }),
  col.accessor("trangThaiPhatHanh", {
    header: "Phát hành",
    cell: (ctx) => {
      const tt = ctx.getValue();
      return <StatusBadge tone={toneTrangThaiPhatHanh(tt)}>{tt}</StatusBadge>;
    },
  }),
  col.accessor("trangThaiThanhToan", {
    header: "Thanh toán",
    cell: (ctx) => {
      const tt = ctx.getValue();
      const soNgay = ctx.row.original.soNgayQuaHan;
      return <StatusBadge tone={toneTrangThaiThanhToan(tt)}>{nhanTrangThaiThanhToan(tt, soNgay)}</StatusBadge>;
    },
  }),
  col.accessor("coGhiChu", {
    header: "Ghi chú",
    cell: (ctx) => (ctx.getValue() ? <StatusBadge tone="warning">Có ghi chú</StatusBadge> : EMPTY_VALUE),
  }),
]);
