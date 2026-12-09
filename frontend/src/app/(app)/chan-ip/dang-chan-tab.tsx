"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useSearchParams } from "next/navigation";
import { useMemo } from "react";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { docLoaiChanIp, khoaDong, NHAN_LOAI_CHAN_IP, phutConLai, type ChanIp } from "@/lib/chan-ip";
import { formatNgayGio } from "@/lib/format";
import { GoChanIpDialog } from "./go-chan-ip-dialog";
import { LoiBoLoc, OIp, useLuiTrang } from "./phan-chung";

/** Chỉ cột "Hết chặn lúc" sắp xếp được (spec 0032, AC-12). */
const SAP_XEP_MAC_DINH: TableSort = { field: "chanDen", dir: "desc" };

const col = dataTableColumns<ChanIp>();

/** Khóa IP có thể có tới hai dòng, mỗi loại một dòng; cột cuối là nút gỡ của đúng dòng đó. */
function taoCot(onGoXong: () => void) {
  return col.columns([
    col.accessor("khoaIp", { header: "IP", cell: (info) => <OIp khoaIp={info.getValue()} /> }),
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
 * Tab IP đang bị chặn (spec 0032, AC-12 tới AC-14). "Còn lại" tính theo lần tải gần nhất; danh sách không tự tải
 * lại theo chu kỳ.
 */
export function DangChanTab({ idKhungTim }: { idKhungTim: string }) {
  const searchParams = useSearchParams();
  const { page, size, sort } = parseTableParams(searchParams);
  const loai = docLoaiChanIp(searchParams.get("loai"));
  const q = searchParams.get("q") ?? "";
  const sapXep = sort?.field === "chanDen" ? sort : SAP_XEP_MAC_DINH;
  const capNhatUrl = useCapNhatUrl(searchParams);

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
  useLuiTrang(query, page, size, capNhatUrl);

  const columns = useMemo(
    () =>
      taoCot(() => {
        // Dòng vừa gỡ có thể đã biến mất cùng nút đã mở hộp thoại, nên đưa focus về ô tìm (AC-14)
        const dat = () => document.getElementById(idKhungTim)?.querySelector("input")?.focus();
        requestAnimationFrame(() => requestAnimationFrame(dat));
      }),
    [idKhungTim],
  );

  if (query.error?.errorCode === "VALIDATION_FAILED") return <LoiBoLoc error={query.error} />;

  const dangLoc = !!loai || q !== "";
  return (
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
  );
}
