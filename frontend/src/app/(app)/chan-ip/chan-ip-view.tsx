"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { CircleAlert, RefreshCw } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useEffect, useId, useMemo } from "react";
import { ChonLoc, OTimKiem } from "@/components/data/bo-loc";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import {
  docLoaiChanIp,
  hienThiKhoaIp,
  khoaDong,
  laCaDai,
  LOAI_CHAN_IP,
  NHAN_LOAI_CHAN_IP,
  phutConLai,
  type ChanIp,
} from "@/lib/chan-ip";
import { formatNgayGio } from "@/lib/format";
import { GoChanIpDialog } from "./go-chan-ip-dialog";

/** Chỉ cột "Hết chặn lúc" sắp xếp được (spec 0032, AC-12). */
const SAP_XEP_MAC_DINH: TableSort = { field: "chanDen", dir: "desc" };

const col = dataTableColumns<ChanIp>();

/** Khóa IP có thể có tới hai dòng, mỗi loại một dòng; cột cuối là nút gỡ của đúng dòng đó. */
function taoCot(onGoXong: () => void) {
  return col.columns([
    col.accessor("khoaIp", {
      header: "IP",
      cell: (info) => (
        <span className="flex flex-col">
          <span className="font-mono break-all">{hienThiKhoaIp(info.getValue())}</span>
          {laCaDai(info.getValue()) && <span className="text-xs text-muted-foreground">cả dải /64</span>}
        </span>
      ),
    }),
    col.accessor("loai", { header: "Loại chặn", cell: (info) => NHAN_LOAI_CHAN_IP[info.getValue()] }),
    col.accessor("chanTu", {
      header: "Bị chặn từ",
      cell: (info) => <span className="whitespace-nowrap">{formatNgayGio(info.getValue())}</span>,
    }),
    col.accessor("chanDen", {
      header: "Hết chặn lúc",
      cell: (info) => <span className="whitespace-nowrap">{formatNgayGio(info.getValue())}</span>,
      meta: { sortField: "chanDen" },
    }),
    col.accessor("conLaiGiay", {
      header: "Còn lại",
      cell: (info) => `${phutConLai(info.getValue())} phút`,
    }),
    col.display({
      id: "hanhDong",
      header: () => <span className="sr-only">Thao tác</span>,
      cell: (info) => <GoChanIpDialog dong={info.row.original} onXong={onGoXong} />,
    }),
  ]);
}

/**
 * Trang IP đang bị chặn (spec 0032, AC-12 tới AC-14). Bộ lọc loại, ô tìm, trang và sắp xếp nằm trên URL.
 * "Còn lại" tính theo lần tải gần nhất; danh sách không tự tải lại theo chu kỳ.
 */
export function ChanIpView() {
  const searchParams = useSearchParams();
  const { page, size, sort } = parseTableParams(searchParams);
  const loai = docLoaiChanIp(searchParams.get("loai"));
  const q = searchParams.get("q") ?? "";
  const sapXep = sort?.field === "chanDen" ? sort : SAP_XEP_MAC_DINH;
  const capNhatUrl = useCapNhatUrl(searchParams);
  const idKhungTim = useId();

  const query = useQuery<PageResponse<ChanIp>, ApiError>({
    queryKey: ["chan-ip", page, size, sapXep.dir, loai ?? "", q],
    queryFn: () =>
      api<PageResponse<ChanIp>>(
        client.GET("/api/v1/ip-blocks", {
          params: { query: { page, size, sort: toSortParam(sapXep), ...(loai ? { loai } : {}), ...(q ? { q } : {}) } },
        }),
      ),
    placeholderData: keepPreviousData,
  });

  // Vừa gỡ dòng cuối của trang cuối: trang trống mà vẫn còn dòng thì lùi về trang cuối hợp lệ (AC-12)
  const du = query.data;
  const trangCuoi = du ? Math.max(1, Math.ceil(du.totalItems / size)) : 1;
  const laTrangThua =
    !!du && !query.isPlaceholderData && du.items.length === 0 && du.totalItems > 0 && page > trangCuoi;
  useEffect(() => {
    if (laTrangThua) capNhatUrl({ page: trangCuoi === 1 ? undefined : String(trangCuoi) });
  }, [laTrangThua, trangCuoi, capNhatUrl]);

  const columns = useMemo(
    () =>
      taoCot(() => {
        // Dòng vừa gỡ có thể đã biến mất cùng nút đã mở hộp thoại, nên đưa focus về ô tìm (AC-14)
        const dat = () => document.getElementById(idKhungTim)?.querySelector("input")?.focus();
        requestAnimationFrame(() => requestAnimationFrame(dat));
      }),
    [idKhungTim],
  );

  function loc(thamSo: Record<string, string | undefined>) {
    capNhatUrl({ ...thamSo, page: undefined }, { themLichSu: true });
  }

  const dangLoc = !!loai || q !== "";
  const loiBoLoc = query.error?.errorCode === "VALIDATION_FAILED" ? query.error : null;

  return (
    <>
      <PageHeader
        title="IP bị chặn"
        description="Xem các địa chỉ IP đang bị chặn đăng nhập hoặc quên mật khẩu, và gỡ sớm khi mạng chung bị chặn nhầm."
        actions={
          <Button type="button" variant="outline" loading={query.isFetching} onClick={() => void query.refetch()}>
            <RefreshCw aria-hidden="true" />
            Tải lại
          </Button>
        }
      />
      <div className="flex flex-col gap-4">
        <div
          role="search"
          aria-label="Lọc IP bị chặn"
          className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-3"
        >
          <div id={idKhungTim}>
            <OTimKiem
              nhan="Tìm theo IP"
              goiY="Dán IP, kể cả IPv6 đầy đủ, hoặc một đoạn của IP"
              giaTri={q}
              onTim={(giaTri) => loc({ q: giaTri.trim() || undefined })}
            />
          </div>
          <ChonLoc
            nhan="Loại chặn"
            giaTri={loai}
            tatCa="Tất cả"
            luaChon={LOAI_CHAN_IP.map((l) => ({ value: l, label: NHAN_LOAI_CHAN_IP[l] }))}
            onChon={(v) => loc({ loai: v })}
          />
          {dangLoc && (
            <div className="flex items-end">
              <Button type="button" variant="outline" onClick={() => loc({ q: undefined, loai: undefined })}>
                Xóa bộ lọc
              </Button>
            </div>
          )}
        </div>
        {loiBoLoc ? (
          <Alert tone="danger">
            <CircleAlert aria-hidden />
            <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
            <AlertDescription>
              <ul className="list-disc pl-5">
                {loiBoLoc.errors.map((loi) => (
                  <li key={`${loi.field}-${loi.message}`}>{loi.message}</li>
                ))}
              </ul>
            </AlertDescription>
          </Alert>
        ) : (
          <DataTable
            caption="Danh sách IP bị chặn"
            hideCaption
            columns={columns}
            query={query}
            page={page}
            size={size}
            sort={sapXep}
            onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
            onSizeChange={(next) => capNhatUrl({ size: String(next) })}
            onSortChange={(next) => {
              // Mặc định đã là giảm dần: bỏ sắp xếp thì không đổi gì, nên chuyển sang tăng dần
              const dich = next ?? (sapXep.dir === "desc" ? ({ field: "chanDen", dir: "asc" } as const) : undefined);
              capNhatUrl({ sort: dich ? toSortParam(dich) : undefined, page: undefined });
            }}
            emptyState={
              <EmptyState
                title={dangLoc ? "Không có IP nào khớp bộ lọc." : "Không có IP nào đang bị chặn."}
                description={dangLoc ? "Thử IP khác hoặc bỏ bớt điều kiện lọc." : undefined}
              />
            }
            getRowId={khoaDong}
          />
        )}
      </div>
    </>
  );
}
