"use client";

import { keepPreviousData, useQueries, useQuery } from "@tanstack/react-query";
import { AlertTriangle, CircleAlert, FileCheck2 } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useMemo } from "react";
import { DataTable } from "@/components/data/data-table";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { HANG_DOI_CHI_SO_QUERY_KEY, layHangDoiChiSo, type BanGhiHangDoi, type LoaiDongHo } from "@/lib/chi-so";
import { formatSo } from "@/lib/format";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { taoCotHangDoi, type TabXacMinh } from "./bang-xac-minh-columns";
import {
  BoLocXacMinh,
  dangLocXacMinh,
  docBoLocXacMinh,
  THAM_SO_LOC_XAC_MINH,
  type BoLocXacMinhValues,
} from "./bo-loc-xac-minh";

const SORT_MAC_DINH: Record<TabXacMinh, TableSort> = {
  "cho-xac-minh": { field: "kyGhiChiSo", dir: "asc" },
  "dong-ho-loi": { field: "kyGhiChiSo", dir: "desc" },
};

/**
 * Màn hình hàng đợi xác minh ngoại lệ và đồng hồ lỗi `/chi-so/xac-minh` (spec 0019, AC-14, AC-18).
 */
export function XacMinhChiSoView() {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size, sort } = parseTableParams(searchParams);
  const tab: TabXacMinh = searchParams.get("tab") === "dong-ho-loi" ? "dong-ho-loi" : "cho-xac-minh";
  const sortMacDinh = SORT_MAC_DINH[tab];
  const sortHieuLuc = sort ?? sortMacDinh;
  const boLoc = docBoLocXacMinh(searchParams);

  const columns = useMemo(() => taoCotHangDoi(tab), [tab]);

  const toaNha = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  const demQueries = useQueries({
    queries: [
      {
        queryKey: [...HANG_DOI_CHI_SO_QUERY_KEY, "dem", "cho-xac-minh", boLoc],
        queryFn: () =>
          layHangDoiChiSo({
            trangThaiGhi: ["Chờ xác minh ngoại lệ"],
            maToaNha: boLoc.maToaNha,
            loaiDongHo: boLoc.loaiDongHo as LoaiDongHo | undefined,
            kyGhiChiSo: boLoc.kyGhiChiSo,
            q: boLoc.q,
            size: "1",
          }),
      },
      {
        queryKey: [...HANG_DOI_CHI_SO_QUERY_KEY, "dem", "dong-ho-loi", boLoc],
        queryFn: () =>
          layHangDoiChiSo({
            trangThaiGhi: ["Chưa ghi nhận/Đồng hồ lỗi"],
            conLoi: true,
            maToaNha: boLoc.maToaNha,
            loaiDongHo: boLoc.loaiDongHo as LoaiDongHo | undefined,
            kyGhiChiSo: boLoc.kyGhiChiSo,
            q: boLoc.q,
            size: "1",
          }),
      },
    ],
  });

  const query = useQuery<PageResponse<BanGhiHangDoi>, ApiError>({
    queryKey: [...HANG_DOI_CHI_SO_QUERY_KEY, "danh-sach", tab, page, size, sortHieuLuc, boLoc],
    queryFn: () =>
      layHangDoiChiSo({
        trangThaiGhi: tab === "cho-xac-minh" ? ["Chờ xác minh ngoại lệ"] : ["Chưa ghi nhận/Đồng hồ lỗi"],
        conLoi: tab === "dong-ho-loi" ? true : undefined,
        maToaNha: boLoc.maToaNha,
        loaiDongHo: boLoc.loaiDongHo as LoaiDongHo | undefined,
        kyGhiChiSo: boLoc.kyGhiChiSo,
        q: boLoc.q,
        page: String(page),
        size: String(size),
        sort: toSortParam(sortHieuLuc),
      }),
    placeholderData: keepPreviousData,
  });

  function apDung(moi: BoLocXacMinhValues) {
    capNhatUrl(
      {
        maToaNha: moi.maToaNha,
        loaiDongHo: moi.loaiDongHo,
        kyGhiChiSo: moi.kyGhiChiSo,
        q: moi.q,
        page: undefined,
      },
      { themLichSu: true },
    );
  }

  function doiTab(next: string) {
    capNhatUrl(
      {
        tab: next === "dong-ho-loi" ? "dong-ho-loi" : undefined,
        sort: undefined,
        page: undefined,
      },
      { themLichSu: true },
    );
  }

  function doiSapXep(next?: TableSort) {
    if (!next) {
      if (sortHieuLuc.field === sortMacDinh.field && sortHieuLuc.dir === sortMacDinh.dir) {
        const dao = sortMacDinh.dir === "asc" ? "desc" : "asc";
        capNhatUrl({ sort: `${sortMacDinh.field},${dao}` });
      } else {
        capNhatUrl({ sort: undefined });
      }
      return;
    }
    const laMacDinh = next.field === sortMacDinh.field && next.dir === sortMacDinh.dir;
    capNhatUrl({ sort: laMacDinh ? undefined : toSortParam(next) });
  }

  const xoaHet = () =>
    capNhatUrl(
      { ...Object.fromEntries(THAM_SO_LOC_XAC_MINH.map((ten) => [ten, undefined])), page: undefined, sort: undefined },
      { themLichSu: true },
    );

  const loi = query.error;
  const loiBoLoc = loi?.errorCode === "VALIDATION_FAILED" ? loi : null;

  let noiDungBang;
  if (loi?.errorCode === "NOT_FOUND") {
    noiDungBang = (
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
    noiDungBang = (
      <Alert tone="danger">
        <CircleAlert aria-hidden />
        <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
        <AlertDescription>
          <p>Sửa các ô được đánh dấu ở trên rồi bấm Lọc, hoặc xóa bộ lọc.</p>
          <ul className="list-disc pl-5">
            {loiBoLoc.errors
              .filter((e) => !e.field || !(THAM_SO_LOC_XAC_MINH as readonly string[]).includes(e.field))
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
    noiDungBang = (
      <DataTable
        caption={tab === "cho-xac-minh" ? "Danh sách bản ghi chờ xác minh" : "Danh sách đồng hồ đang lỗi"}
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
          dangLocXacMinh(boLoc) ? (
            <EmptyState
              icon={tab === "cho-xac-minh" ? FileCheck2 : AlertTriangle}
              title="Không có bản ghi nào khớp bộ lọc"
              description="Thử từ khóa khác hoặc bỏ bớt điều kiện lọc."
            />
          ) : tab === "cho-xac-minh" ? (
            <EmptyState
              icon={FileCheck2}
              title="Không có bản ghi chờ xác minh"
              description="Tất cả các bản ghi ngoại lệ đã được xử lý."
            />
          ) : (
            <EmptyState
              icon={AlertTriangle}
              title="Không có đồng hồ đang lỗi"
              description="Lịch sử lỗi cũ có thể xem tại từng đồng hồ hoặc Nhật ký hệ thống."
            />
          )
        }
        getRowId={(row) => row.banGhi.maBanGhi}
      />
    );
  }

  const soCho = demQueries[0]?.data?.totalItems;
  const soLoi = demQueries[1]?.data?.totalItems;
  const khoaBoLoc = THAM_SO_LOC_XAC_MINH.map((ten) => String(boLoc[ten] ?? "")).join("|");

  return (
    <>
      <PageHeader
        title="Xác minh chỉ số"
        description="Xử lý hàng đợi bản ghi chờ xác minh ngoại lệ và theo dõi đồng hồ đang báo lỗi."
      />
      <div className="flex flex-col gap-4">
        <BoLocXacMinh
          key={khoaBoLoc}
          boLoc={boLoc}
          toaNha={toaNha.data?.items ?? []}
          loiServer={loiBoLoc}
          onApDung={apDung}
        />

        <Tabs value={tab} onValueChange={doiTab}>
          <TabsList>
            <TabsTrigger value="cho-xac-minh">
              {typeof soCho === "number" ? `Chờ xác minh (${formatSo(soCho)})` : "Chờ xác minh"}
            </TabsTrigger>
            <TabsTrigger value="dong-ho-loi">
              {typeof soLoi === "number" ? `Đồng hồ lỗi (${formatSo(soLoi)})` : "Đồng hồ lỗi"}
            </TabsTrigger>
          </TabsList>

          {tab === "dong-ho-loi" && (
            <p className="type-caption text-muted-foreground">
              Chỉ hiển thị đồng hồ đang hoạt động còn lỗi ở kỳ gần nhất. Lịch sử lỗi cũ xem ở trang đồng hồ hoặc Nhật ký
              hệ thống.
            </p>
          )}

          <TabsContent value={tab}>{noiDungBang}</TabsContent>
        </Tabs>
      </div>
    </>
  );
}
