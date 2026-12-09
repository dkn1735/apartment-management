"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useSearchParams } from "next/navigation";
import { DataTable } from "@/components/data/data-table";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { docLoaiChanIp, khoaDong, NHAN_LOAI_CHAN_IP, phutConLai, type DemIp } from "@/lib/chan-ip";
import { formatNgayGio } from "@/lib/format";
import { LoiBoLoc, OIp, useLuiTrang } from "./phan-chung";
import { SoLanDem } from "./so-lan-dem";

const SAP_XEP_MAC_DINH: TableSort = { field: "mucDo", dir: "desc" };

const TRUONG_SAP_XEP = ["mucDo", "hetDemLuc"];

const col = dataTableColumns<DemIp>();

const COT = col.columns([
  col.accessor("khoaIp", { header: "IP", cell: (info) => <OIp khoaIp={info.getValue()} /> }),
  col.accessor("loai", { header: "Loại", cell: (info) => NHAN_LOAI_CHAN_IP[info.getValue()] }),
  col.accessor("soLan", {
    header: "Số lần",
    cell: (info) => {
      const { soLan, nguong, sapBiChan } = info.row.original;
      return <SoLanDem soLan={soLan} nguong={nguong} sapBiChan={sapBiChan} />;
    },
    meta: { sortField: "mucDo" },
  }),
  col.accessor("lanCuoi", {
    header: "Lần cuối",
    cell: (info) => <span className="whitespace-nowrap">{formatNgayGio(info.getValue())}</span>,
  }),
  col.accessor("hetDemLuc", {
    header: "Hết đếm lúc",
    cell: (info) => <span className="whitespace-nowrap">{formatNgayGio(info.getValue())}</span>,
    meta: { sortField: "hetDemLuc" },
  }),
  col.accessor("conLaiGiay", { header: "Còn lại", cell: (info) => `${phutConLai(info.getValue())} phút` }),
]);

/**
 * Tab IP đang đếm (spec 0033), chỉ xem. Số liệu theo lần tải gần nhất: tải lại khi mở tab, khi quay lại cửa sổ và
 * khi bấm "Tải lại", không tự tải theo chu kỳ.
 */
export function DangDemTab() {
  const searchParams = useSearchParams();
  const { page, size, sort } = parseTableParams(searchParams);
  const loai = docLoaiChanIp(searchParams.get("loai"));
  const q = searchParams.get("q") ?? "";
  // sort của tab kia hoặc gõ tay thì gọi API bằng mặc định, không sửa URL (AC-11)
  const sapXep = sort && TRUONG_SAP_XEP.includes(sort.field) ? sort : SAP_XEP_MAC_DINH;
  const capNhatUrl = useCapNhatUrl(searchParams);

  const query = useQuery<PageResponse<DemIp>, ApiError>({
    queryKey: ["dem-ip", page, size, toSortParam(sapXep), loai ?? "", q],
    queryFn: () =>
      api<PageResponse<DemIp>>(
        client.GET("/api/v1/ip-counters", {
          params: { query: { page, size, sort: toSortParam(sapXep), ...(loai ? { loai } : {}), ...(q ? { q } : {}) } },
        }),
      ),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });
  useLuiTrang(query, page, size, capNhatUrl);

  if (query.error?.errorCode === "VALIDATION_FAILED") return <LoiBoLoc error={query.error} />;

  const dangLoc = !!loai || q !== "";
  return (
    <div className="flex flex-col gap-3">
      <p className="type-caption text-muted-foreground">
        Bộ đếm tự về 0 lúc Hết đếm nếu IP không thử thêm; mỗi lần thử mới làm mốc này lùi lại. Đăng nhập đúng không được
        tính.
      </p>
      <DataTable
        caption="Danh sách IP đang đếm"
        hideCaption
        columns={COT}
        query={query}
        page={page}
        size={size}
        sort={sapXep}
        onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
        onSizeChange={(next) => capNhatUrl({ size: String(next) })}
        onSortChange={(next) => {
          // Bỏ sắp xếp là về mặc định; đang ở đúng mặc định thì chuyển sang tăng dần để bấm vẫn có tác dụng
          const laMacDinh = sapXep.field === SAP_XEP_MAC_DINH.field && sapXep.dir === SAP_XEP_MAC_DINH.dir;
          const dich = next ?? (laMacDinh ? ({ field: "mucDo", dir: "asc" } as const) : undefined);
          capNhatUrl({ sort: dich ? toSortParam(dich) : undefined, page: undefined });
        }}
        emptyState={
          <EmptyState
            title={dangLoc ? "Không có IP nào khớp bộ lọc." : "Không có IP nào đang đếm."}
            description={dangLoc ? "Thử IP khác hoặc bỏ bớt điều kiện lọc." : undefined}
          />
        }
        getRowId={khoaDong}
      />
    </div>
  );
}
