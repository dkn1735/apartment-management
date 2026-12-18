"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { LifeBuoy, Plus } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useId } from "react";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { parseTableParams } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { formatNgayGio } from "@/lib/format";
import {
  CAN_CUA_TOI_QUERY_KEY,
  danhSachPhieuQueryKey,
  layCanCuaToi,
  layDanhSachPhieu,
  toneTrangThaiPhieu,
  TRANG_THAI_PHIEU,
  type TomTatPhieuHoTro,
} from "@/lib/phieu-ho-tro";
import { CAU_KHONG_CU_TRU } from "./moi/gui-phieu-view";

const TAT_CA = "TAT_CA";

const col = dataTableColumns<TomTatPhieuHoTro>();

const COT_PHIEU: DataTableColumn<TomTatPhieuHoTro>[] = col.columns([
  col.accessor("maTicket", {
    header: "Mã phiếu",
    cell: (ctx) => (
      <Link
        href={`/phieu-ho-tro/${ctx.getValue()}`}
        className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
      >
        {ctx.getValue()}
      </Link>
    ),
  }),
  col.accessor("tieuDe", { header: "Tiêu đề" }),
  col.accessor("maCanHo", { header: "Căn hộ" }),
  col.accessor("phanLoaiSuCo", { header: "Phân loại" }),
  col.accessor("trangThai", {
    header: "Trạng thái",
    cell: (ctx) => <StatusBadge tone={toneTrangThaiPhieu(ctx.getValue())}>{ctx.getValue()}</StatusBadge>,
  }),
  col.accessor("nguoiGui", { header: "Người gửi", cell: (ctx) => ctx.getValue() ?? "Không có thông tin" }),
  col.accessor("thoiGianGui", { header: "Gửi lúc", cell: (ctx) => formatNgayGio(ctx.getValue()) }),
]);

/** Danh sách phiếu của các căn tôi đang ở, kể cả phiếu người nhà đã gửi (spec 0038, AC-10). */
export function DanhSachPhieuView() {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size } = parseTableParams(searchParams);
  const baseId = useId();
  const trangThaiId = `${baseId}-trang-thai`;
  const canHoId = `${baseId}-can-ho`;

  const canQuery = useQuery<string[], ApiError>({ queryKey: CAN_CUA_TOI_QUERY_KEY, queryFn: layCanCuaToi });
  const canHo = canQuery.data ?? [];

  // Giá trị lạ trên URL bị bỏ qua thay vì gửi lên rồi nhận lỗi 400
  const trangThaiUrl = searchParams.get("trangThai") ?? "";
  const trangThai = (TRANG_THAI_PHIEU as readonly string[]).includes(trangThaiUrl) ? trangThaiUrl : undefined;
  const canHoUrl = searchParams.get("maCanHo") ?? "";
  const maCanHo = canHo.includes(canHoUrl) ? canHoUrl : undefined;

  const tham = { maCanHo, trangThai, page, size };
  const listQuery = useQuery<PageResponse<TomTatPhieuHoTro>, ApiError>({
    queryKey: danhSachPhieuQueryKey(tham),
    queryFn: () => layDanhSachPhieu(tham),
    enabled: canHo.length > 0,
    placeholderData: keepPreviousData,
  });

  const nutGui = (
    <Button asChild>
      <Link href="/yeu-cau-ho-tro/moi">
        <Plus aria-hidden="true" />
        Gửi phiếu mới
      </Link>
    </Button>
  );
  const moTa = "Phiếu báo sự cố và yêu cầu hỗ trợ của căn hộ bạn đang cư trú.";

  if (canQuery.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải</span>
        <Skeleton className="h-10 w-72" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  if (canQuery.isError) {
    return (
      <>
        <PageHeader title="Yêu cầu hỗ trợ" description={moTa} />
        <Card>
          <QueryErrorState title="Không tải được danh sách căn hộ" error={canQuery.error} onRetry={canQuery.refetch} />
        </Card>
      </>
    );
  }

  if (canHo.length === 0) {
    return (
      <>
        <PageHeader title="Yêu cầu hỗ trợ" description={moTa} />
        <EmptyState icon={LifeBuoy} title="Chưa có căn hộ đang cư trú" description={CAU_KHONG_CU_TRU} />
      </>
    );
  }

  const dangLoc = Boolean(trangThai || maCanHo);

  return (
    <>
      <PageHeader title="Yêu cầu hỗ trợ" description={moTa} actions={nutGui} />
      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <div className="flex flex-col gap-2">
                <Label htmlFor={trangThaiId}>Trạng thái</Label>
                <Select
                  value={trangThai ?? TAT_CA}
                  onValueChange={(val) =>
                    capNhatUrl({ trangThai: val === TAT_CA ? undefined : val, page: undefined }, { themLichSu: true })
                  }
                >
                  <SelectTrigger id={trangThaiId}>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả</SelectItem>
                    {TRANG_THAI_PHIEU.map((tt) => (
                      <SelectItem key={tt} value={tt}>
                        {tt}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              {canHo.length > 1 && (
                <div className="flex flex-col gap-2">
                  <Label htmlFor={canHoId}>Căn hộ</Label>
                  <Select
                    value={maCanHo ?? TAT_CA}
                    onValueChange={(val) =>
                      capNhatUrl({ maCanHo: val === TAT_CA ? undefined : val, page: undefined }, { themLichSu: true })
                    }
                  >
                    <SelectTrigger id={canHoId}>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value={TAT_CA}>Tất cả</SelectItem>
                      {canHo.map((ma) => (
                        <SelectItem key={ma} value={ma}>
                          {ma}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              )}
            </div>
            {dangLoc && (
              <div className="mt-4 flex justify-end">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() =>
                    capNhatUrl({ trangThai: undefined, maCanHo: undefined, page: undefined }, { themLichSu: true })
                  }
                >
                  Xóa bộ lọc
                </Button>
              </div>
            )}
          </CardContent>
        </Card>

        <DataTable
          caption="Danh sách phiếu yêu cầu hỗ trợ"
          hideCaption
          columns={COT_PHIEU}
          query={listQuery}
          page={page}
          size={size}
          onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
          onSizeChange={(next) => capNhatUrl({ size: next === 20 ? undefined : String(next), page: undefined })}
          onSortChange={() => undefined}
          getRowId={(row) => row.maTicket}
          emptyState={
            <EmptyState
              icon={LifeBuoy}
              title={dangLoc ? "Không có phiếu nào khớp bộ lọc" : "Chưa có phiếu nào"}
              description={
                dangLoc ? "Thử bỏ bớt bộ lọc để xem thêm." : "Khi bạn hoặc người nhà gửi phiếu, phiếu sẽ hiện tại đây."
              }
              action={dangLoc ? undefined : nutGui}
            />
          }
        />
      </div>
    </>
  );
}
