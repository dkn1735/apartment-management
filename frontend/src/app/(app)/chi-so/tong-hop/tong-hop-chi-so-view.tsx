"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Calculator, CircleAlert } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useCallback, useMemo, useState } from "react";
import { DataTable } from "@/components/data/data-table";
import { parseTableParams, toSortParam, type TableSort } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import {
  formatKyHienTai,
  idDoanDong,
  khoaDongTongHop,
  layTomTatChiSo,
  layTongHopChiSo,
  TONG_HOP_CHI_SO_QUERY_KEY,
  type DongTongHop,
  type LoaiDongHo,
  type TinhTrangDong,
  type TomTatKy,
} from "@/lib/chi-so";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { BangDoanTieuThu, COT_TONG_HOP, MoRongDongContext } from "./bang-tong-hop-columns";
import {
  BoLocTongHop,
  dangLocPhu,
  docBoLocTongHop,
  THAM_SO_LOC_TONG_HOP,
  type BoLocTongHopValues,
} from "./bo-loc-tong-hop";
import { KhoiTomTatKy } from "./khoi-tom-tat-ky";

const SORT_MAC_DINH: TableSort = { field: "maCanHo", dir: "asc" };

/**
 * Màn hình tổng hợp chỉ số cho kế toán `/chi-so/tong-hop` (spec 0020, AC-10, AC-11, AC-12).
 */
export function TongHopChiSoView() {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size, sort } = parseTableParams(searchParams);
  const sortHieuLuc = sort ?? SORT_MAC_DINH;
  const boLoc = docBoLocTongHop(searchParams);
  const [dangMoSet, setDangMoSet] = useState<ReadonlySet<string>>(() => new Set());

  const batTatDong = useCallback((khoa: string) => {
    setDangMoSet((prev) => {
      const next = new Set(prev);
      if (next.has(khoa)) next.delete(khoa);
      else next.add(khoa);
      return next;
    });
  }, []);

  const moRongDong = useMemo(() => ({ dangMoSet, onBatTat: batTatDong }), [dangMoSet, batTatDong]);

  const toaNha = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  // Khi URL chưa có `kyGhiChiSo`, gọi tóm tắt không kèm kỳ để lấy kỳ mặc định và giới hạn `kyHienTai` từ server
  const tomTatQuery = useQuery<TomTatKy, ApiError>({
    queryKey: [...TONG_HOP_CHI_SO_QUERY_KEY, "tom-tat", boLoc.kyGhiChiSo, boLoc.maToaNha],
    queryFn: () => layTomTatChiSo({ kyGhiChiSo: boLoc.kyGhiChiSo, maToaNha: boLoc.maToaNha }),
    placeholderData: keepPreviousData,
  });

  const kyMacDinh = !boLoc.kyGhiChiSo ? tomTatQuery.data?.kyGhiChiSo : undefined;
  const kyHieuLuc = boLoc.kyGhiChiSo ?? kyMacDinh;
  const kyHienTai = tomTatQuery.data?.kyHienTai;

  const batchQuery = useQuery<PageResponse<DongTongHop>, ApiError>({
    queryKey: [...TONG_HOP_CHI_SO_QUERY_KEY, "danh-sach", kyHieuLuc, page, size, sortHieuLuc, boLoc],
    enabled: Boolean(kyHieuLuc),
    queryFn: () =>
      layTongHopChiSo({
        kyGhiChiSo: kyHieuLuc!,
        maToaNha: boLoc.maToaNha,
        loaiDongHo: boLoc.loaiDongHo,
        tinhTrang: boLoc.tinhTrang.length > 0 ? boLoc.tinhTrang : undefined,
        coTheTinhLai: boLoc.coTheTinhLai,
        q: boLoc.q,
        page: String(page),
        size: String(size),
        sort: toSortParam(sortHieuLuc),
      }),
    placeholderData: keepPreviousData,
  });

  function apDung(moi: BoLocTongHopValues) {
    capNhatUrl(
      {
        kyGhiChiSo: moi.kyGhiChiSo,
        maToaNha: moi.maToaNha,
        loaiDongHo: moi.loaiDongHo,
        tinhTrang: moi.tinhTrang.length > 0 ? moi.tinhTrang : undefined,
        coTheTinhLai: moi.coTheTinhLai,
        q: moi.q,
        page: undefined,
      },
      { themLichSu: true },
    );
  }

  function chonTinhTrang(loai: LoaiDongHo, tt: TinhTrangDong) {
    const dangChon =
      boLoc.loaiDongHo === loai && !boLoc.coTheTinhLai && boLoc.tinhTrang.length === 1 && boLoc.tinhTrang[0] === tt;
    capNhatUrl(
      dangChon
        ? { loaiDongHo: undefined, tinhTrang: undefined, page: undefined }
        : { loaiDongHo: loai, tinhTrang: [tt], coTheTinhLai: undefined, page: undefined },
      { themLichSu: true },
    );
  }

  function chonTinhLai(loai: LoaiDongHo) {
    const dangChon = boLoc.loaiDongHo === loai && boLoc.coTheTinhLai === "true" && boLoc.tinhTrang.length === 0;
    capNhatUrl(
      dangChon
        ? { loaiDongHo: undefined, coTheTinhLai: undefined, page: undefined }
        : { loaiDongHo: loai, tinhTrang: undefined, coTheTinhLai: "true", page: undefined },
      { themLichSu: true },
    );
  }

  function doiSapXep(next?: TableSort) {
    if (!next) {
      if (sortHieuLuc.field === SORT_MAC_DINH.field && sortHieuLuc.dir === SORT_MAC_DINH.dir) {
        capNhatUrl({ sort: `${SORT_MAC_DINH.field},desc` });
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
      { ...Object.fromEntries(THAM_SO_LOC_TONG_HOP.map((ten) => [ten, undefined])), page: undefined, sort: undefined },
      { themLichSu: true },
    );

  const loi = batchQuery.error ?? tomTatQuery.error;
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
        <CircleAlert aria-hidden="true" />
        <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
        <AlertDescription>
          <p>Sửa các ô được đánh dấu ở trên rồi bấm Lọc, hoặc xóa bộ lọc.</p>
          <ul className="list-disc pl-5">
            {loiBoLoc.errors
              .filter((e) => !e.field || !(THAM_SO_LOC_TONG_HOP as readonly string[]).includes(e.field))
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
  } else if (tomTatQuery.isError && !kyHieuLuc) {
    noiDungBang = (
      <div className="rounded-md border bg-card">
        <QueryErrorState title="Không tải được dữ liệu" error={tomTatQuery.error} onRetry={tomTatQuery.refetch} />
      </div>
    );
  } else {
    noiDungBang = (
      <MoRongDongContext value={moRongDong}>
        <DataTable
          caption="Tổng hợp chỉ số tiêu thụ theo căn hộ"
          hideCaption
          columns={COT_TONG_HOP}
          query={batchQuery}
          page={page}
          size={size}
          sort={sortHieuLuc}
          onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
          onSizeChange={(next) => capNhatUrl({ size: next === 20 ? undefined : String(next) })}
          onSortChange={doiSapXep}
          getRowId={(row) => khoaDongTongHop(row)}
          renderExpandedRow={(row) =>
            dangMoSet.has(khoaDongTongHop(row))
              ? { id: idDoanDong(row), content: <BangDoanTieuThu dong={row} /> }
              : null
          }
          emptyState={
            dangLocPhu(boLoc) ? (
              <EmptyState
                icon={Calculator}
                title="Không có dòng nào khớp bộ lọc"
                description="Thử từ khóa khác hoặc bỏ bớt điều kiện lọc."
              />
            ) : (
              <EmptyState
                icon={Calculator}
                title="Không có căn nào có đồng hồ trong kỳ này"
                description="Chọn kỳ khác hoặc tòa nhà khác để xem số liệu tiêu thụ."
              />
            )
          }
        />
      </MoRongDongContext>
    );
  }

  const kyHienThi = formatKyHienTai(kyHieuLuc);
  const khoaBoLoc = [
    kyHieuLuc ?? "",
    boLoc.maToaNha ?? "",
    boLoc.loaiDongHo ?? "",
    boLoc.tinhTrang.join(","),
    boLoc.coTheTinhLai ?? "",
    boLoc.q ?? "",
  ].join("|");

  return (
    <>
      <PageHeader
        title="Tổng hợp chỉ số"
        description={
          kyHienThi
            ? `Lượng điện, nước hợp lệ theo từng căn hộ của kỳ ${kyHienThi} phục vụ tính phí.`
            : "Lượng điện, nước hợp lệ theo từng căn hộ theo kỳ phục vụ tính phí."
        }
      />
      <div className="flex flex-col gap-4">
        <BoLocTongHop
          key={khoaBoLoc}
          boLoc={boLoc}
          kyMacDinh={kyMacDinh}
          kyHienTai={kyHienTai}
          toaNha={toaNha.data?.items ?? []}
          loiServer={loiBoLoc}
          onApDung={apDung}
          onXoaLoc={xoaHet}
        />

        <KhoiTomTatKy
          tomTat={tomTatQuery.data}
          isPending={tomTatQuery.isPending}
          error={tomTatQuery.error}
          boLoc={boLoc}
          onRetry={tomTatQuery.refetch}
          onChonTinhTrang={chonTinhTrang}
          onChonTinhLai={chonTinhLai}
        />

        {noiDungBang}
      </div>
    </>
  );
}
