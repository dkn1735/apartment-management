import { CheckCircle2, ReceiptText, XCircle } from "lucide-react";
import Link from "next/link";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { TableActionButton } from "@/components/data/table-action-button";
import { formatThangNam } from "@/lib/bieu-phi";
import type { GiaoDichDoiSoat } from "@/lib/doi-soat";
import { EMPTY_VALUE, formatNgayGio, formatTien } from "@/lib/format";
import { toneKetQuaDoiSoat, toneTrangThaiGiaoDich } from "@/lib/thong-bao-phi";

const col = dataTableColumns<GiaoDichDoiSoat>();

type TaoCotProps = {
  onXacNhan: (gd: GiaoDichDoiSoat) => void;
  onHuy: (gd: GiaoDichDoiSoat) => void;
};

/** Cột bảng giao dịch đối soát (spec 0027, AC-20, AC-21). */
export function taoCotGiaoDichDoiSoat({ onXacNhan, onHuy }: TaoCotProps): DataTableColumn<GiaoDichDoiSoat>[] {
  return col.columns([
    col.accessor("thoiGianGiaoDich", {
      header: "Thời gian thu",
      meta: { sortField: "thoiGianGiaoDich" },
      cell: (ctx) => formatNgayGio(ctx.getValue()),
    }),
    col.accessor("thamChieu", {
      header: "Số phiếu / Tham chiếu",
      cell: (ctx) => {
        const gd = ctx.row.original;
        if (gd.soPhieu) {
          return (
            <Link
              href={`/doi-soat/phieu/${encodeURIComponent(gd.soPhieu)}`}
              className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
            >
              {gd.soPhieu}
            </Link>
          );
        }
        return <span>{gd.thamChieu}</span>;
      },
    }),
    col.accessor("maCanHo", {
      header: "Căn hộ",
      cell: (ctx) => ctx.getValue() ?? EMPTY_VALUE,
    }),
    col.accessor("kyTinhPhi", {
      header: "Kỳ",
      cell: (ctx) => {
        const ky = ctx.getValue();
        return ky ? formatThangNam(ky) : EMPTY_VALUE;
      },
    }),
    col.accessor("soTien", {
      header: "Số tiền",
      meta: { align: "right", sortField: "soTien" },
      cell: (ctx) => formatTien(ctx.getValue()),
    }),
    col.accessor("duNoHienTai", {
      header: "Dư nợ hiện tại",
      meta: { align: "right" },
      cell: (ctx) => {
        const val = ctx.getValue();
        return val != null ? formatTien(val) : EMPTY_VALUE;
      },
    }),
    col.accessor("ketQuaDoiSoat", {
      header: "Kết quả đối soát",
      cell: (ctx) => {
        const kq = ctx.getValue();
        return <StatusBadge tone={toneKetQuaDoiSoat(kq)}>{kq}</StatusBadge>;
      },
    }),
    col.accessor("trangThaiGiaoDich", {
      header: "Trạng thái",
      cell: (ctx) => {
        const tt = ctx.getValue();
        return <StatusBadge tone={toneTrangThaiGiaoDich(tt)}>{tt}</StatusBadge>;
      },
    }),
    col.accessor("hoTenKeToanThu", {
      header: "Người thu",
      cell: (ctx) => ctx.getValue() ?? EMPTY_VALUE,
    }),
    col.display({
      id: "thaoTac",
      header: "Thao tác",
      cell: (ctx) => {
        const gd = ctx.row.original;
        const choXacMinh = gd.trangThaiGiaoDich === "Đang xác minh";
        const coTheXacNhan = choXacMinh && (gd.ketQuaDoiSoat === "Khớp" || gd.ketQuaDoiSoat === "Chênh lệch");
        const coTheHuy =
          (gd.phuongThuc === "Tiền mặt" || gd.phuongThuc === "Trực tuyến (Cổng thanh toán)") &&
          (choXacMinh || gd.trangThaiGiaoDich === "Thành công");
        const coBienNhan = gd.trangThaiGiaoDich === "Thành công";

        if (!coTheXacNhan && !coTheHuy && !coBienNhan) {
          return EMPTY_VALUE;
        }

        return (
          <div className="flex items-center gap-1">
            {coTheXacNhan && (
              <TableActionButton
                icon={CheckCircle2}
                tooltip="Xác nhận"
                ariaLabel={`Xác nhận ${gd.maGiaoDich}`}
                tone="success"
                onClick={() => onXacNhan(gd)}
              />
            )}
            {coBienNhan && (
              <TableActionButton
                icon={ReceiptText}
                tooltip="Biên nhận"
                ariaLabel={`Biên nhận ${gd.maGiaoDich}`}
                tone="primary"
                href={`/bien-nhan/${encodeURIComponent(gd.maGiaoDich)}`}
              />
            )}
            {coTheHuy && (
              <TableActionButton
                icon={XCircle}
                tooltip="Hủy"
                ariaLabel={`Hủy ${gd.maGiaoDich}`}
                tone="danger"
                onClick={() => onHuy(gd)}
              />
            )}
          </div>
        );
      },
    }),
  ]);
}
