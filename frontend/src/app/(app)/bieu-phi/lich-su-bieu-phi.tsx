"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useSearchParams } from "next/navigation";
import { useId, useMemo } from "react";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { parseTableParams } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import type { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import {
  formatGiaKhoan,
  formatThangNam,
  laKhoanHopLe,
  layLichSuBieuPhi,
  lichSuBieuPhiQueryKey,
  NHAN_KHOAN,
  THU_TU_KHOAN,
  toneTrangThaiBieuPhi,
  type PhienBanBieuPhiResponse,
} from "@/lib/bieu-phi";
import { formatNgayGio, formatSo } from "@/lib/format";

const TAT_CA = "TAT_CA";

type LichSuBieuPhiProps = {
  laKeToan: boolean;
  onYeuCauHuy: (phienBan: PhienBanBieuPhiResponse) => void;
};

function TomTatGia({ pb }: { pb: PhienBanBieuPhiResponse }) {
  if (pb.donGia != null) {
    return <span className="font-medium text-foreground">{formatGiaKhoan(pb.donGia, pb.khoan)}</span>;
  }
  if (pb.bacGia.length === 1 && pb.bacGia[0]?.denMuc == null) {
    return (
      <span className="font-medium text-foreground">Mọi mức: {formatGiaKhoan(pb.bacGia[0].donGia, pb.khoan)}</span>
    );
  }
  return (
    <ul className="flex flex-col gap-0.5 type-caption text-foreground">
      {pb.bacGia.map((bac) => (
        <li key={bac.thuTu}>
          Bậc {bac.thuTu} ({formatSo(bac.tuMuc)}
          {bac.denMuc == null ? "+" : `–${formatSo(bac.denMuc)}`}):{" "}
          <span className="font-medium">{formatGiaKhoan(bac.donGia, pb.khoan)}</span>
        </li>
      ))}
    </ul>
  );
}

const col = dataTableColumns<PhienBanBieuPhiResponse>();

/** Tab lịch sử mọi phiên bản biểu phí cho Kế toán và BQL (spec 0023, AC-4, AC-14). */
export function LichSuBieuPhi({ laKeToan, onYeuCauHuy }: LichSuBieuPhiProps) {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const selectId = useId();

  const { page, size } = parseTableParams(searchParams);
  const khoanRaw = searchParams.get("khoan")?.normalize("NFC").trim().toUpperCase();
  const khoan = laKhoanHopLe(khoanRaw) ? khoanRaw : undefined;

  const queryParams = {
    khoan,
    page: String(page),
    size: String(size),
  };

  const query = useQuery<PageResponse<PhienBanBieuPhiResponse>, ApiError>({
    queryKey: lichSuBieuPhiQueryKey(queryParams),
    queryFn: () => layLichSuBieuPhi(queryParams),
    placeholderData: keepPreviousData,
  });

  const columns = useMemo<DataTableColumn<PhienBanBieuPhiResponse>[]>(() => {
    const base: DataTableColumn<PhienBanBieuPhiResponse>[] = col.columns([
      col.accessor("tenBieuPhi", {
        header: "Khoản phí",
        cell: (c) => (
          <div className="flex flex-col">
            <span className="font-medium text-foreground">{c.getValue()}</span>
            <span className="type-caption text-muted-foreground">{c.row.original.maBieuPhi}</span>
          </div>
        ),
      }),
      col.accessor("thangHieuLuc", {
        header: "Hiệu lực",
        cell: (c) => <span>Từ {formatThangNam(c.getValue())}</span>,
      }),
      col.display({
        id: "mucGia",
        header: "Mức giá",
        cell: (c) => <TomTatGia pb={c.row.original} />,
      }),
      col.accessor("trangThai", {
        header: "Trạng thái",
        cell: (c) => <StatusBadge tone={toneTrangThaiBieuPhi(c.getValue())}>{c.getValue()}</StatusBadge>,
      }),
      col.display({
        id: "banHanh",
        header: "Ban hành",
        cell: (c) => {
          const pb = c.row.original;
          return (
            <div className="flex flex-col gap-0.5">
              <span>{pb.hoTenNguoiBanHanh ?? pb.maKeToanBanHanh ?? "—"}</span>
              <span className="type-caption text-muted-foreground">{formatNgayGio(pb.banHanhLuc)}</span>
              {pb.canCu && <span className="type-caption text-muted-foreground">Căn cứ: {pb.canCu}</span>}
            </div>
          );
        },
      }),
      col.display({
        id: "huy",
        header: "Thông tin hủy",
        cell: (c) => {
          const pb = c.row.original;
          if (pb.trangThai !== "Đã hủy") {
            return <span className="text-muted-foreground">—</span>;
          }
          return (
            <div className="flex flex-col gap-0.5">
              <span>{pb.lyDoHuy ?? "—"}</span>
              <span className="type-caption text-muted-foreground">
                {pb.hoTenNguoiHuy ?? "—"} · {formatNgayGio(pb.huyLuc)}
              </span>
            </div>
          );
        },
      }),
    ]);

    if (!laKeToan) {
      return base;
    }

    return [
      ...base,
      col.display({
        id: "thaoTac",
        header: "Thao tác",
        meta: { align: "right" },
        cell: (c) => {
          const pb = c.row.original;
          if (!pb.coTheHuy) {
            return <span className="text-muted-foreground">—</span>;
          }
          return (
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => onYeuCauHuy(pb)}
              aria-label={`Hủy biểu phí ${pb.tenBieuPhi} từ ${formatThangNam(pb.thangHieuLuc)}`}
            >
              Hủy
            </Button>
          );
        },
      }),
    ];
  }, [laKeToan, onYeuCauHuy]);

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end gap-3 rounded-md border bg-card p-4">
        <div className="flex w-full flex-col gap-1.5 sm:w-72">
          <Label htmlFor={selectId}>Lọc theo khoản phí</Label>
          <Select
            value={khoan ?? TAT_CA}
            onValueChange={(value) =>
              capNhatUrl({ tab: "lich-su", khoan: value === TAT_CA ? undefined : value, page: undefined })
            }
          >
            <SelectTrigger id={selectId}>
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={TAT_CA}>Tất cả khoản phí</SelectItem>
              {THU_TU_KHOAN.map((ma) => (
                <SelectItem key={ma} value={ma}>
                  {NHAN_KHOAN[ma]}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
      </div>

      <DataTable
        caption="Lịch sử phiên bản biểu phí dịch vụ"
        hideCaption
        columns={columns}
        query={query}
        page={page}
        size={size}
        onPageChange={(nextPage) => capNhatUrl({ tab: "lich-su", page: nextPage === 1 ? undefined : String(nextPage) })}
        onSizeChange={(nextSize) =>
          capNhatUrl({ tab: "lich-su", size: nextSize === 20 ? undefined : String(nextSize) })
        }
        onSortChange={() => {}}
        emptyState={
          <EmptyState
            title="Chưa có phiên bản biểu phí nào"
            description="Chưa có lịch sử ban hành cho bộ lọc hiện tại."
          />
        }
      />
    </div>
  );
}
