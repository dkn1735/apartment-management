import { Eye, Image as BieuTuongAnh } from "lucide-react";
import Link from "next/link";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { TableActionButton } from "@/components/data/table-action-button";
import { formatChiSo, formatKyHienTai, toneLoaiDongHo, type BanGhiHangDoi } from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgayGio } from "@/lib/format";
import { ThayDongHoDialog } from "../thay-dong-ho-dialog";
import { XacMinhDialog } from "../xac-minh-dialog";

export type TabXacMinh = "cho-xac-minh" | "dong-ho-loi";

const col = dataTableColumns<BanGhiHangDoi>();

/** Cột bảng hàng đợi `/chi-so/xac-minh` (spec 0019, AC-14; spec 0021, AC-14). */
export function taoCotHangDoi(tab: TabXacMinh) {
  return col.columns([
    col.display({
      id: "kyGhiChiSo",
      header: "Kỳ ghi",
      meta: { sortField: "kyGhiChiSo" },
      cell: (info) => {
        const { banGhi } = info.row.original;
        return (
          <span className="font-medium whitespace-nowrap">
            {formatKyHienTai(banGhi.kyGhiChiSo) ?? banGhi.kyGhiChiSo}
          </span>
        );
      },
    }),
    col.display({
      id: "noiLap",
      header: "Đồng hồ & nơi lắp",
      meta: { sortField: "noiLap" },
      cell: (info) => {
        const { dongHo } = info.row.original;
        return (
          <div className="flex min-w-48 flex-col items-start gap-1">
            <div className="flex flex-wrap items-center gap-1.5">
              {dongHo.maCanHo ? (
                <Link href={`/can-ho/${dongHo.maCanHo}`} className="font-medium whitespace-nowrap">
                  Căn hộ {dongHo.maCanHo}
                </Link>
              ) : (
                <span className="font-medium text-foreground">
                  {dongHo.tenKhuVuc ?? dongHo.maKhuVuc ?? EMPTY_VALUE}
                </span>
              )}
              <StatusBadge tone={toneLoaiDongHo(dongHo.loaiDongHo)}>{dongHo.loaiDongHo}</StatusBadge>
              {dongHo.trangThaiDongHo === "Ngừng sử dụng" && <StatusBadge tone="neutral">Đã ngừng</StatusBadge>}
            </div>
            <span className="type-caption text-muted-foreground">
              {dongHo.maDongHo} · Tòa {dongHo.maToaNha} · {dongHo.viTriLapDat}
            </span>
          </div>
        );
      },
    }),
    col.display({
      id: "chiSoKyTruoc",
      header: "Kỳ trước",
      meta: { align: "right" },
      cell: (info) => <span className="whitespace-nowrap">{formatChiSo(info.row.original.banGhi.chiSoKyTruoc)}</span>,
    }),
    col.display({
      id: "chiSoHienTai",
      header: "Hiện tại",
      meta: { align: "right" },
      cell: (info) => <span className="whitespace-nowrap">{formatChiSo(info.row.original.banGhi.chiSoHienTai)}</span>,
    }),
    col.display({
      id: "loaiSuCo",
      header: "Sự cố / Trạng thái",
      cell: (info) => {
        const { banGhi } = info.row.original;
        return (
          <div className="flex flex-col items-start gap-1">
            <span>{banGhi.loaiSuCo ?? EMPTY_VALUE}</span>
            {banGhi.ketQuaXacMinh === "Từ chối" && <StatusBadge tone="danger">Bị từ chối</StatusBadge>}
          </div>
        );
      },
    }),
    col.display({
      id: "ghiChu",
      header: "Ghi chú",
      cell: (info) => {
        const { banGhi } = info.row.original;
        return (
          <div className="flex min-w-44 flex-col gap-1">
            <span className="whitespace-pre-line">{banGhi.ghiChu ?? EMPTY_VALUE}</span>
            {banGhi.ketQuaXacMinh === "Từ chối" && banGhi.ghiChuXacMinh && (
              <span className="type-caption text-destructive">Ghi chú xác minh: {banGhi.ghiChuXacMinh}</span>
            )}
          </div>
        );
      },
    }),
    col.display({
      id: "anh",
      header: "Ảnh",
      cell: (info) =>
        info.row.original.banGhi.maTepAnh ? (
          <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
            <BieuTuongAnh aria-hidden="true" className="size-4" />
            Có ảnh
          </span>
        ) : (
          "Không"
        ),
    }),
    col.display({
      id: "nguoiGhi",
      header: "Người ghi",
      cell: (info) => {
        const { banGhi } = info.row.original;
        return (
          <div className="flex flex-col gap-0.5 whitespace-nowrap">
            <span>{banGhi.hoTenNguoiGhi}</span>
            <span className="type-caption text-muted-foreground">{formatNgayGio(banGhi.thoiGianGhi)}</span>
          </div>
        );
      },
    }),
    col.display({
      id: "thaoTac",
      header: "Thao tác",
      cell: (info) => {
        const { banGhi, dongHo } = info.row.original;
        if (tab === "cho-xac-minh") {
          return <XacMinhDialog banGhi={banGhi} dongHo={dongHo} triggerVariant="icon" />;
        }
        return (
          <div className="flex flex-wrap items-center gap-1">
            <TableActionButton
              href={`/chi-so/${dongHo.maDongHo}`}
              icon={Eye}
              tone="neutral"
              tooltip="Xem đồng hồ"
              ariaLabel={`Xem đồng hồ ${dongHo.maDongHo}`}
            />
            {dongHo.trangThaiDongHo === "Đang hoạt động" && <ThayDongHoDialog dongHo={dongHo} />}
          </div>
        );
      },
    }),
  ]);
}
