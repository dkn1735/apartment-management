"use client";

import { keepPreviousData, useQueries, useQuery } from "@tanstack/react-query";
import { CircleAlert, ClipboardPen, FilePenLine, Gauge, RotateCcw } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useMemo } from "react";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { TableActionButton } from "@/components/data/table-action-button";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { useHoSo } from "@/lib/auth/use-ho-so";
import {
  DONG_HO_QUERY_KEY,
  duocGhiChiSo,
  duocQuanLyDongHo,
  formatChiSo,
  formatKyHienTai,
  TINH_TRANG_KY,
  toneLoaiDongHo,
  toneTinhTrangKy,
  toneTrangThaiDongHo,
  type DongHo,
  type LoaiDongHo,
  type NoiLap,
  type TinhTrangKy,
  type TrangThaiDongHo,
} from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgay, formatNgayGio, formatSo } from "@/lib/format";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { cn } from "cn";
import {
  BoLocDongHo,
  dangLocDongHo,
  docBoLocDongHo,
  THAM_SO_LOC_DONG_HO,
  type BoLocDongHoValues,
} from "./bo-loc-dong-ho";
import { LapDongHoDialog } from "./lap-dong-ho-dialog";
import { NgungDongHoDialog } from "./ngung-dong-ho-dialog";
import { SuaDongHoDialog } from "./sua-dong-ho-dialog";
import { ThayDongHoDialog } from "./thay-dong-ho-dialog";

const SORT_MAC_DINH: TableSort = { field: "noiLap", dir: "asc" };

const col = dataTableColumns<DongHo>();

function taoCot(laBql: boolean, laKyThuat: boolean) {
  const base = [
    col.accessor("maDongHo", {
      header: "Mã đồng hồ",
      meta: { sortField: "maDongHo" },
      cell: (info) => {
        const d = info.row.original;
        return (
          <div className="flex flex-col gap-0.5">
            <span className="font-medium whitespace-nowrap text-foreground">{d.maDongHo}</span>
            <span className="type-caption text-muted-foreground">Seri: {d.soSeri ?? EMPTY_VALUE}</span>
          </div>
        );
      },
    }),
    col.accessor("loaiDongHo", {
      header: "Loại",
      meta: { sortField: "loaiDongHo" },
      cell: (info) => <StatusBadge tone={toneLoaiDongHo(info.getValue())}>{info.getValue()}</StatusBadge>,
    }),
    col.display({
      id: "noiLap",
      header: "Nơi lắp",
      meta: { sortField: "noiLap" },
      cell: (info) => {
        const d = info.row.original;
        return (
          <div className="flex min-w-44 flex-col gap-0.5">
            {d.maCanHo ? (
              laBql ? (
                <Link href={`/can-ho/${d.maCanHo}`} className="font-medium whitespace-nowrap">
                  Căn hộ {d.maCanHo}
                </Link>
              ) : (
                <span className="font-medium whitespace-nowrap text-foreground">Căn hộ {d.maCanHo}</span>
              )
            ) : (
              <span className="font-medium text-foreground">{d.tenKhuVuc ?? d.maKhuVuc ?? EMPTY_VALUE}</span>
            )}
            <span className="type-caption text-muted-foreground">
              Tòa {d.maToaNha} · {d.viTriLapDat}
            </span>
          </div>
        );
      },
    }),
    col.accessor("chiSoGanNhat", {
      header: "Chỉ số gần nhất",
      meta: { align: "right" },
      cell: (info) => {
        const d = info.row.original;
        return (
          <div className="flex flex-col items-end gap-0.5">
            <span className="font-medium whitespace-nowrap">{formatChiSo(d.chiSoGanNhat ?? d.chiSoBanDau)}</span>
            <span className="type-caption text-muted-foreground">Đầu: {formatChiSo(d.chiSoBanDau)}</span>
          </div>
        );
      },
    }),
    col.accessor("tinhTrangKy", {
      header: "Tình trạng kỳ",
      cell: (info) => {
        const val = info.getValue();
        return val ? (
          <StatusBadge tone={toneTinhTrangKy(val)}>{val}</StatusBadge>
        ) : (
          <span className="text-muted-foreground">{EMPTY_VALUE}</span>
        );
      },
    }),
    col.accessor("trangThaiDongHo", {
      header: "Trạng thái",
      cell: (info) => {
        const d = info.row.original;
        return (
          <div className="flex flex-col items-start gap-1">
            <StatusBadge tone={toneTrangThaiDongHo(d.trangThaiDongHo)}>{d.trangThaiDongHo}</StatusBadge>
            {d.maDongHoThayThe && (
              <span className="type-caption text-muted-foreground">Thay bằng: {d.maDongHoThayThe}</span>
            )}
            {d.maDongHoThayCho && (
              <span className="type-caption text-muted-foreground">Thay cho: {d.maDongHoThayCho}</span>
            )}
          </div>
        );
      },
    }),
    col.accessor("ngayLapDat", {
      header: "Ngày lắp",
      meta: { sortField: "ngayLapDat" },
      cell: (info) => {
        const d = info.row.original;
        return (
          <div className="flex flex-col gap-0.5 whitespace-nowrap">
            <span>{formatNgay(d.ngayLapDat)}</span>
            {d.capNhatLuc && (
              <span className="type-caption text-muted-foreground">Sửa: {formatNgayGio(d.capNhatLuc)}</span>
            )}
          </div>
        );
      },
    }),
  ];

  if (laBql || laKyThuat) {
    base.push(
      col.display({
        id: "thaoTac",
        header: "Thao tác",
        cell: (info) => {
          const d = info.row.original;
          if (d.trangThaiDongHo !== "Đang hoạt động") {
            return <span className="text-muted-foreground">{EMPTY_VALUE}</span>;
          }
          const coTheGhi = laKyThuat && d.tinhTrangKy === "Chưa ghi";
          const coTheSua = (laKyThuat || laBql) && (d.tinhTrangKy === "Đã ghi" || d.tinhTrangKy === "Chờ xác minh");
          const coTheGhiLai = (laKyThuat || laBql) && d.tinhTrangKy === "Không ghi được";
          const linkChiSo = coTheGhi ? (
            <TableActionButton
              href={`/chi-so/${d.maDongHo}`}
              icon={ClipboardPen}
              tone="primary"
              tooltip="Ghi chỉ số"
              ariaLabel={`Ghi chỉ số đồng hồ ${d.maDongHo}`}
            />
          ) : coTheSua ? (
            <TableActionButton
              href={`/chi-so/${d.maDongHo}`}
              icon={FilePenLine}
              tone="primary"
              tooltip="Xem, sửa chỉ số"
              ariaLabel={`Xem, sửa chỉ số đồng hồ ${d.maDongHo}`}
            />
          ) : coTheGhiLai ? (
            <TableActionButton
              href={`/chi-so/${d.maDongHo}`}
              icon={RotateCcw}
              tone="primary"
              tooltip="Xem, ghi lại chỉ số"
              ariaLabel={`Xem, ghi lại chỉ số đồng hồ ${d.maDongHo}`}
            />
          ) : null;

          if (!linkChiSo && !laBql) {
            return <span className="text-muted-foreground">{EMPTY_VALUE}</span>;
          }

          return (
            <div className="flex flex-wrap items-center gap-1">
              {linkChiSo}
              {laBql && (
                <>
                  <SuaDongHoDialog dongHo={d} />
                  <ThayDongHoDialog dongHo={d} />
                  <NgungDongHoDialog dongHo={d} />
                </>
              )}
            </div>
          );
        },
      }),
    );
  }

  return col.columns(base);
}

/**
 * Màn hình danh mục và quản lý đồng hồ điện nước `/chi-so` (spec 0017, AC-2, AC-3, AC-4, AC-17, AC-19, AC-20).
 */
export function ChiSoView() {
  const vaiTro = useHoSo().data?.vaiTro;
  const laBql = duocQuanLyDongHo(vaiTro);
  const laKyThuat = duocGhiChiSo(vaiTro);
  const searchParams = useSearchParams();
  const { page, size, sort } = parseTableParams(searchParams);
  const sortHieuLuc = sort ?? SORT_MAC_DINH;
  const boLoc = docBoLocDongHo(searchParams);
  const capNhatUrl = useCapNhatUrl(searchParams);

  const columns = useMemo(() => taoCot(laBql, laKyThuat), [laBql, laKyThuat]);

  const toaNha = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  // Bốn nút đếm nhanh bỏ qua `q` và `trangThaiDongHo` (AC-17)
  const demNhanhQueries = useQueries({
    queries: TINH_TRANG_KY.map((tt) => ({
      queryKey: [...DONG_HO_QUERY_KEY, "dem-nhanh", tt, boLoc.maToaNha, boLoc.loaiDongHo, boLoc.noiLap],
      queryFn: () =>
        api<PageResponse<DongHo>>(
          client.GET("/api/v1/meters", {
            params: {
              query: {
                maToaNha: boLoc.maToaNha,
                loaiDongHo: boLoc.loaiDongHo as LoaiDongHo | undefined,
                noiLap: boLoc.noiLap as NoiLap | undefined,
                tinhTrangKy: [tt],
                size: "1",
              },
            },
          }),
        ),
    })),
  });

  const query = useQuery<PageResponse<DongHo>, ApiError>({
    queryKey: [...DONG_HO_QUERY_KEY, "danh-sach", page, size, sort, boLoc],
    queryFn: () =>
      api<PageResponse<DongHo>>(
        client.GET("/api/v1/meters", {
          params: {
            query: {
              page: String(page),
              size: String(size),
              sort: toSortParam(sort),
              maToaNha: boLoc.maToaNha,
              loaiDongHo: boLoc.loaiDongHo as LoaiDongHo | undefined,
              noiLap: boLoc.noiLap as NoiLap | undefined,
              trangThaiDongHo: boLoc.trangThaiDongHo as TrangThaiDongHo[],
              tinhTrangKy: boLoc.tinhTrangKy ? [boLoc.tinhTrangKy as TinhTrangKy] : undefined,
              q: boLoc.q,
            },
          },
        }),
      ),
    placeholderData: keepPreviousData,
  });

  function apDung(moi: BoLocDongHoValues) {
    const laMacDinh = moi.trangThaiDongHo.length === 1 && moi.trangThaiDongHo[0] === "Đang hoạt động";
    capNhatUrl(
      {
        maToaNha: moi.maToaNha,
        loaiDongHo: moi.loaiDongHo,
        noiLap: moi.noiLap,
        trangThaiDongHo: laMacDinh ? undefined : moi.trangThaiDongHo,
        tinhTrangKy: moi.tinhTrangKy,
        q: moi.q,
        page: undefined,
      },
      { themLichSu: true },
    );
  }

  function chonLocNhanh(tinhTrang?: TinhTrangKy) {
    capNhatUrl(
      {
        tinhTrangKy: tinhTrang,
        trangThaiDongHo: undefined,
        page: undefined,
      },
      { themLichSu: true },
    );
  }

  function doiSapXep(next?: TableSort) {
    if (!next) {
      if (sortHieuLuc.field === SORT_MAC_DINH.field && sortHieuLuc.dir === SORT_MAC_DINH.dir) {
        capNhatUrl({ sort: "noiLap,desc" });
      } else {
        capNhatUrl({ sort: undefined });
      }
      return;
    }
    const laMacDinh = next.field === SORT_MAC_DINH.field && next.dir === SORT_MAC_DINH.dir;
    capNhatUrl({ sort: laMacDinh ? undefined : toSortParam(next) });
  }

  const xoaHet = () =>
    capNhatUrl(
      { ...Object.fromEntries(THAM_SO_LOC_DONG_HO.map((ten) => [ten, undefined])), page: undefined, sort: undefined },
      { themLichSu: true },
    );

  // Kỳ hiện tại lấy từ dòng đầu tiên trả về; danh sách rỗng thì ẩn (AC-17)
  const kyHienTai = formatKyHienTai(query.data?.items[0]?.kyHienTai);

  const loi = query.error;
  const loiBoLoc = loi?.errorCode === "VALIDATION_FAILED" ? loi : null;

  let noiDung;
  if (loi?.errorCode === "NOT_FOUND") {
    noiDung = (
      <ErrorState
        headingLevel="h2"
        title="Không tìm thấy tòa nhà"
        description="Tòa nhà trong bộ lọc không tồn tại hoặc nằm ngoài phạm vi bạn phụ trách."
        actions={
          <Button type="button" variant="outline" onClick={xoaHet}>
            Xóa bộ lọc
          </Button>
        }
      />
    );
  } else if (loiBoLoc) {
    noiDung = (
      <Alert tone="danger">
        <CircleAlert aria-hidden />
        <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
        <AlertDescription>
          <p>Sửa các ô được đánh dấu ở trên rồi bấm Lọc, hoặc xóa bộ lọc.</p>
          <ul className="list-disc pl-5">
            {loiBoLoc.errors
              .filter((e) => !e.field || !(THAM_SO_LOC_DONG_HO as readonly string[]).includes(e.field))
              .map((e) => (
                <li key={`${e.field}-${e.message}`}>{e.message}</li>
              ))}
          </ul>
          <Button type="button" variant="outline" size="sm" className="mt-3" onClick={xoaHet}>
            Xóa bộ lọc
          </Button>
        </AlertDescription>
      </Alert>
    );
  } else {
    noiDung = (
      <DataTable
        caption="Danh sách đồng hồ điện nước"
        hideCaption
        columns={columns}
        query={query}
        page={page}
        size={size}
        sort={sortHieuLuc}
        onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
        onSizeChange={(next) => capNhatUrl({ size: next === 20 ? undefined : String(next) })}
        onSortChange={doiSapXep}
        emptyState={
          dangLocDongHo(boLoc) ? (
            <EmptyState
              icon={Gauge}
              title="Không có đồng hồ nào khớp bộ lọc"
              description="Thử từ khóa khác hoặc bỏ bớt điều kiện lọc."
            />
          ) : (
            <EmptyState
              icon={Gauge}
              title="Chưa có đồng hồ nào"
              description={
                laBql
                  ? "Bấm Lắp đồng hồ ở góc trên để thêm đồng hồ điện hoặc nước."
                  : "Ban quản lý chưa ghi nhận đồng hồ nào trong phạm vi của bạn."
              }
            />
          )
        }
        getRowId={(row) => row.maDongHo}
      />
    );
  }

  const khoaBoLoc = THAM_SO_LOC_DONG_HO.map((ten) =>
    ten === "trangThaiDongHo" ? boLoc.trangThaiDongHo.join(",") : String(boLoc[ten] ?? ""),
  ).join("|");

  return (
    <>
      <PageHeader
        title="Chỉ số điện nước"
        description={
          kyHienTai
            ? `Danh mục đồng hồ điện, nước và tình trạng ghi kỳ ${kyHienTai}.`
            : "Danh mục đồng hồ điện, nước và tình trạng ghi theo kỳ."
        }
        actions={
          laBql || laKyThuat ? (
            <div className="flex flex-wrap items-center gap-2">
              {laKyThuat && (
                <Button asChild variant={laBql ? "outline" : "primary"}>
                  <Link href="/chi-so/ghi">Ghi chỉ số</Link>
                </Button>
              )}
              {laBql && (
                <Button asChild variant="outline">
                  <Link href="/chi-so/xac-minh">Xác minh chỉ số</Link>
                </Button>
              )}
              {laBql && <LapDongHoDialog toaNha={toaNha.data?.items} />}
            </div>
          ) : undefined
        }
      />
      <div className="flex flex-col gap-4">
        <div
          role="group"
          aria-label="Lọc nhanh tình trạng ghi kỳ hiện tại"
          className="inline-flex w-fit flex-wrap items-center gap-1 rounded-md border bg-card p-1"
        >
          <button
            type="button"
            aria-pressed={!boLoc.tinhTrangKy}
            onClick={() => chonLocNhanh(undefined)}
            className={cn(
              "inline-flex h-9 cursor-pointer items-center rounded-sm px-3.5 type-ui transition-colors duration-150 ease-out",
              !boLoc.tinhTrangKy ? "bg-primary font-medium text-primary-foreground" : "text-foreground hover:bg-accent",
            )}
          >
            Tất cả
          </button>
          {TINH_TRANG_KY.map((tt, idx) => {
            const soLuong = demNhanhQueries[idx]?.data?.totalItems;
            const dangChon = boLoc.tinhTrangKy === tt;
            return (
              <button
                key={tt}
                type="button"
                aria-pressed={dangChon}
                onClick={() => chonLocNhanh(tt)}
                className={cn(
                  "inline-flex h-9 cursor-pointer items-center rounded-sm px-3.5 type-ui transition-colors duration-150 ease-out",
                  dangChon ? "bg-primary font-medium text-primary-foreground" : "text-foreground hover:bg-accent",
                )}
              >
                {typeof soLuong === "number" ? `${tt} (${formatSo(soLuong)})` : tt}
              </button>
            );
          })}
        </div>
        <BoLocDongHo
          key={khoaBoLoc}
          boLoc={boLoc}
          toaNha={toaNha.data?.items ?? []}
          loiServer={loiBoLoc}
          onApDung={apDung}
        />
        {noiDung}
      </div>
    </>
  );
}
