"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { CircleAlert, Wallet } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useId, useState } from "react";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns, type DataTableColumn } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { parseTableParams, toSortParam } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { FieldError } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatNgay, formatTien } from "@/lib/format";
import {
  danhSachThongBaoPhiQueryKey,
  KY_TINH_PHI_REGEX,
  layDanhSachThongBaoPhi,
  layTongHopThongBaoPhi,
  nhanTrangThaiThanhToan,
  tongHopThongBaoPhiQueryKey,
  toneTrangThaiThanhToan,
  TRANG_THAI_THANH_TOAN,
  type ThamSoLocThongBaoPhi,
  type ThongBaoPhiTomTat,
  type TongHopThongBaoPhi,
} from "@/lib/thong-bao-phi";
import { KhoiCanThanhToan } from "./khoi-can-thanh-toan";

const TAT_CA = "TAT_CA";
const LOI_DINH_DANG_KY = "Nhập kỳ dạng YYYY-MM, ví dụ 2026-11";

const col = dataTableColumns<ThongBaoPhiTomTat>();

const COT_PHI_CUA_TOI: DataTableColumn<ThongBaoPhiTomTat>[] = col.columns([
  col.accessor("maCanHo", {
    header: "Căn hộ",
    meta: { sortField: "maCanHo" },
    cell: (ctx) => (
      <Link
        href={`/phi-cua-toi/${ctx.row.original.maThongBaoPhi}`}
        className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
      >
        {ctx.getValue()}
      </Link>
    ),
  }),
  col.accessor("kyTinhPhi", {
    header: "Kỳ",
    meta: { sortField: "kyTinhPhi" },
    cell: (ctx) => (
      <Link
        href={`/phi-cua-toi/${ctx.row.original.maThongBaoPhi}`}
        className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
      >
        {formatThangNam(ctx.getValue())}
      </Link>
    ),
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
  col.accessor("trangThaiThanhToan", {
    header: "Thanh toán",
    cell: (ctx) => {
      const tt = ctx.getValue();
      const soNgay = ctx.row.original.soNgayQuaHan;
      return <StatusBadge tone={toneTrangThaiThanhToan(tt)}>{nhanTrangThaiThanhToan(tt, soNgay)}</StatusBadge>;
    },
  }),
]);

function timLoiTruong(err: ApiError | null | undefined, field: string): string | undefined {
  if (!err || err.errorCode !== "VALIDATION_FAILED") return undefined;
  return err.errors.find((e) => e.field === field)?.message;
}

/**
 * Màn hình Phí của tôi cho cư dân (spec 0025, AC-18, AC-20). Luôn gửi `cuaToi=true`.
 */
export function PhiCuaToiView() {
  const hoSo = useHoSo();
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size, sort } = parseTableParams(searchParams);

  const kyUrl = searchParams.get("ky")?.trim() || undefined;
  const trangThaiThanhToanUrl = searchParams.getAll("trangThaiThanhToan").filter((v) => v.trim() !== "");

  const [kyInput, setKyInput] = useState(kyUrl ?? "");
  const [loiKyInput, setLoiKyInput] = useState<string | undefined>(() =>
    kyUrl && !KY_TINH_PHI_REGEX.test(kyUrl) ? LOI_DINH_DANG_KY : undefined,
  );
  const [prevKyUrl, setPrevKyUrl] = useState(kyUrl);
  if (kyUrl !== prevKyUrl) {
    setPrevKyUrl(kyUrl);
    const kyMoi = kyUrl ?? "";
    setKyInput(kyMoi);
    setLoiKyInput(kyMoi && !KY_TINH_PHI_REGEX.test(kyMoi) ? LOI_DINH_DANG_KY : undefined);
  }

  const baseId = useId();
  const kyId = `${baseId}-ky`;
  const kyMoTaId = `${baseId}-ky-mo-ta`;
  const kyLoiId = `${baseId}-ky-loi`;
  const thanhToanId = `${baseId}-thanh-toan`;
  const thanhToanLoiId = `${baseId}-thanh-toan-loi`;

  const maCanHo = hoSo.data?.phamVi.maCanHo ?? [];
  const coCanHo = !hoSo.isPending && maCanHo.length > 0;
  const hopLeDeGoi = coCanHo && !loiKyInput;

  const thamSoLoc: ThamSoLocThongBaoPhi = {
    kyTinhPhi: kyUrl,
    trangThaiThanhToan: trangThaiThanhToanUrl.length ? trangThaiThanhToanUrl : undefined,
    cuaToi: true,
  };

  const listQuery = useQuery<PageResponse<ThongBaoPhiTomTat>, ApiError>({
    queryKey: danhSachThongBaoPhiQueryKey({ ...thamSoLoc, page, size, sort: toSortParam(sort) }),
    queryFn: () => layDanhSachThongBaoPhi({ ...thamSoLoc, page, size, sort: toSortParam(sort) }),
    enabled: hopLeDeGoi,
    placeholderData: keepPreviousData,
  });

  const summaryQuery = useQuery<TongHopThongBaoPhi, ApiError>({
    queryKey: tongHopThongBaoPhiQueryKey(thamSoLoc),
    queryFn: () => layTongHopThongBaoPhi(thamSoLoc),
    enabled: hopLeDeGoi,
  });

  if (hoSo.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải</span>
        <Skeleton className="h-10 w-72" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  if (maCanHo.length === 0) {
    return (
      <>
        <PageHeader title="Phí của tôi" description="Thông báo phí và dư nợ của căn hộ bạn đang cư trú." />
        <EmptyState
          icon={Wallet}
          title="Bạn chưa có căn hộ đang cư trú"
          description="Liên hệ ban quản lý để được xác minh hồ sơ cư trú."
        />
      </>
    );
  }

  function xuLyDoiKy(giaTriMoi: string) {
    setKyInput(giaTriMoi);
    const cat = giaTriMoi.trim();
    if (cat === "") {
      setLoiKyInput(undefined);
      capNhatUrl({ ky: undefined, page: undefined }, { themLichSu: true });
      return;
    }
    if (!KY_TINH_PHI_REGEX.test(cat)) {
      setLoiKyInput(LOI_DINH_DANG_KY);
      return;
    }
    setLoiKyInput(undefined);
    capNhatUrl({ ky: cat, page: undefined }, { themLichSu: true });
  }

  function xoaBoLoc() {
    setKyInput("");
    setLoiKyInput(undefined);
    capNhatUrl(
      { ky: undefined, trangThaiThanhToan: undefined, page: undefined, sort: undefined },
      { themLichSu: true },
    );
  }

  const loiApi =
    (listQuery.error?.errorCode === "VALIDATION_FAILED" ? listQuery.error : null) ??
    (summaryQuery.error?.errorCode === "VALIDATION_FAILED" ? summaryQuery.error : null);

  const loiKy = loiKyInput ?? timLoiTruong(loiApi, "kyTinhPhi");
  const loiThanhToan = timLoiTruong(loiApi, "trangThaiThanhToan");

  const truongDaGan = new Set(["kyTinhPhi", "trangThaiThanhToan"]);
  const loiKhac = loiApi ? loiApi.errors.filter((e) => !e.field || !truongDaGan.has(e.field)) : [];

  const dangCoLoc = Boolean(kyUrl || trangThaiThanhToanUrl.length > 0 || sort);
  const thanhToanHienTai = trangThaiThanhToanUrl[0] ?? TAT_CA;

  return (
    <>
      <PageHeader title="Phí của tôi" description="Thông báo phí và dư nợ của căn hộ bạn đang cư trú." />

      <div className="flex flex-col gap-6">
        <KhoiCanThanhToan enabled={coCanHo} />

        <Card>
          <CardContent className="pt-6">
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <div className="flex flex-col gap-2">
                <Label htmlFor={kyId}>Kỳ tính phí</Label>
                <Input
                  id={kyId}
                  type="month"
                  value={kyInput}
                  placeholder="YYYY-MM"
                  aria-describedby={loiKy ? `${kyMoTaId} ${kyLoiId}` : kyMoTaId}
                  aria-invalid={loiKy ? true : undefined}
                  onChange={(e) => xuLyDoiKy(e.target.value)}
                />
                <p id={kyMoTaId} className="type-caption text-muted-foreground">
                  Để trống để xem mọi kỳ
                </p>
                <FieldError id={kyLoiId}>{loiKy}</FieldError>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={thanhToanId}>Trạng thái thanh toán</Label>
                <Select
                  value={thanhToanHienTai}
                  onValueChange={(val) =>
                    capNhatUrl(
                      { trangThaiThanhToan: val === TAT_CA ? undefined : val, page: undefined },
                      { themLichSu: true },
                    )
                  }
                >
                  <SelectTrigger
                    id={thanhToanId}
                    aria-describedby={loiThanhToan ? thanhToanLoiId : undefined}
                    aria-invalid={loiThanhToan ? true : undefined}
                  >
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả</SelectItem>
                    {TRANG_THAI_THANH_TOAN.map((tt) => (
                      <SelectItem key={tt} value={tt}>
                        {tt}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <FieldError id={thanhToanLoiId}>{loiThanhToan}</FieldError>
              </div>
            </div>

            {dangCoLoc && (
              <div className="mt-4 flex justify-end">
                <Button type="button" variant="outline" size="sm" onClick={xoaBoLoc}>
                  Xóa bộ lọc
                </Button>
              </div>
            )}
          </CardContent>
        </Card>

        {loiKhac.length > 0 && (
          <Alert tone="danger" role="alert">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Tham số trên địa chỉ trang không hợp lệ</AlertTitle>
            <AlertDescription>
              <ul className="list-disc pl-5">
                {loiKhac.map((e) => (
                  <li key={`${e.field}-${e.message}`}>{e.message}</li>
                ))}
              </ul>
              <Button type="button" variant="outline" size="sm" className="mt-3" onClick={xoaBoLoc}>
                Xóa bộ lọc
              </Button>
            </AlertDescription>
          </Alert>
        )}

        <section aria-label="Tổng dư nợ">
          {summaryQuery.isLoading ? (
            <div aria-busy="true">
              <span className="sr-only">Đang tải số tổng</span>
              <Skeleton className="h-12 w-full" />
            </div>
          ) : summaryQuery.isError ? (
            summaryQuery.error.errorCode === "VALIDATION_FAILED" ? null : (
              <Card>
                <QueryErrorState
                  title="Không tải được tổng dư nợ"
                  error={summaryQuery.error}
                  onRetry={summaryQuery.refetch}
                />
              </Card>
            )
          ) : summaryQuery.data ? (
            <Card>
              <CardContent className="py-3">
                <p className="type-ui font-medium">Còn nợ {formatTien(summaryQuery.data.tongDuNo)}</p>
              </CardContent>
            </Card>
          ) : null}
        </section>

        {(hopLeDeGoi || listQuery.data) && (
          <div>
            <DataTable
              caption="Danh sách thông báo phí của tôi"
              hideCaption
              columns={COT_PHI_CUA_TOI}
              query={listQuery}
              page={page}
              size={size}
              sort={sort}
              onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
              onSizeChange={(next) => capNhatUrl({ size: next === 20 ? undefined : String(next), page: undefined })}
              onSortChange={(next) => capNhatUrl({ sort: toSortParam(next), page: undefined })}
              getRowId={(row) => row.maThongBaoPhi}
              emptyState={
                <EmptyState
                  icon={Wallet}
                  title="Chưa có thông báo phí nào"
                  description="Khi ban quản lý phát hành thông báo phí cho căn hộ của bạn, thông tin sẽ hiện tại đây."
                />
              }
            />
          </div>
        )}
      </div>
    </>
  );
}
