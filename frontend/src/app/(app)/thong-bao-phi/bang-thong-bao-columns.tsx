import Link from "next/link";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { EMPTY_VALUE, formatNgay, formatTien } from "@/lib/format";
import { toneTrangThaiPhatHanh, type ThongBaoPhiTomTat } from "@/lib/thong-bao-phi";

const col = dataTableColumns<ThongBaoPhiTomTat>();

/** Cột bảng danh sách thông báo phí của kỳ (spec 0024, AC-22). */
export const COT_THONG_BAO_PHI: DataTableColumn<ThongBaoPhiTomTat>[] = col.columns([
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
  }),
  col.accessor("maToaNha", {
    header: "Tòa",
  }),
  col.accessor("tongTienPhaiThu", {
    header: "Tổng tiền",
    meta: { align: "right" },
    cell: (ctx) => formatTien(ctx.getValue()),
  }),
  col.accessor("hanThanhToan", {
    header: "Hạn thanh toán",
    cell: (ctx) => formatNgay(ctx.getValue()),
  }),
  col.accessor("trangThaiPhatHanh", {
    header: "Trạng thái",
    cell: (ctx) => {
      const tt = ctx.getValue();
      return <StatusBadge tone={toneTrangThaiPhatHanh(tt)}>{tt}</StatusBadge>;
    },
  }),
  col.accessor("coGhiChu", {
    header: "Ghi chú",
    cell: (ctx) => (ctx.getValue() ? <StatusBadge tone="warning">Có ghi chú</StatusBadge> : EMPTY_VALUE),
  }),
]);
