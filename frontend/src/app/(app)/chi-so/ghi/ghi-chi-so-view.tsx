"use client";

import { useInfiniteQuery, useQuery, type InfiniteData, type UseInfiniteQueryResult } from "@tanstack/react-query";
import { Building2, CheckCircle2, ClipboardCheck, Info } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import {
  DONG_HO_QUERY_KEY,
  formatKyHienTai,
  LOAI_DONG_HO,
  type DongHo,
  type LoaiDongHo,
  type TinhTrangKy,
} from "@/lib/chi-so";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { TheDongHoGhi } from "./the-dong-ho-ghi";

const TAT_CA = "TAT_CA";
const KICH_THUOC_TRANG = 20;
const TINH_TRANG_DA_GHI: readonly TinhTrangKy[] = ["Đã ghi", "Chờ xác minh", "Không ghi được"];

type TabGhi = "chua-ghi" | "da-ghi";

function taoQueryGhi(maToaNha: string, loaiDongHo?: LoaiDongHo, q?: string): string {
  const params = new URLSearchParams();
  params.set("maToaNha", maToaNha);
  if (loaiDongHo) params.set("loaiDongHo", loaiDongHo);
  if (q) params.set("q", q);
  const qs = params.toString();
  return qs ? `?${qs}` : "";
}

/**
 * Trang ghi chỉ số ngoài hiện trường `/chi-so/ghi` cho kỹ thuật viên (spec 0018, AC-14, AC-19).
 */
export function GhiChiSoView() {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);

  const toaNhaQuery = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  const toaNhaItems = toaNhaQuery.data?.items ?? [];
  const urlMaToaNha = searchParams.get("maToaNha")?.normalize("NFC").trim() || undefined;
  const maToaNhaHieuLuc = urlMaToaNha ?? toaNhaItems[0]?.maToaNha;

  const urlLoai = searchParams.get("loaiDongHo")?.normalize("NFC").trim() || undefined;
  const loaiDongHo: LoaiDongHo | undefined = LOAI_DONG_HO.includes(urlLoai as LoaiDongHo)
    ? (urlLoai as LoaiDongHo)
    : undefined;
  const q = searchParams.get("q")?.normalize("NFC").trim() || undefined;
  const tab: TabGhi = searchParams.get("tab") === "da-ghi" ? "da-ghi" : "chua-ghi";
  const hetDanhSach = searchParams.get("hetDanhSach") === "1";

  const danhSachQuery = useInfiniteQuery<PageResponse<DongHo>, ApiError>({
    queryKey: [...DONG_HO_QUERY_KEY, "ghi-hien-truong", maToaNhaHieuLuc, loaiDongHo, q, tab],
    enabled: Boolean(maToaNhaHieuLuc),
    initialPageParam: 1,
    queryFn: ({ pageParam }) =>
      api<PageResponse<DongHo>>(
        client.GET("/api/v1/meters", {
          params: {
            query: {
              maToaNha: maToaNhaHieuLuc,
              loaiDongHo,
              q,
              tinhTrangKy: tab === "chua-ghi" ? ["Chưa ghi"] : [...TINH_TRANG_DA_GHI],
              trangThaiDongHo: ["Đang hoạt động"],
              page: String(pageParam),
              size: String(KICH_THUOC_TRANG),
              sort: "noiLap,asc",
            },
          },
        }),
      ),
    getNextPageParam: (lastPage) => (lastPage.page < lastPage.totalPages ? lastPage.page + 1 : undefined),
  });

  const items = danhSachQuery.data?.pages.flatMap((p) => p.items) ?? [];
  const kyHienTai = formatKyHienTai(items[0]?.kyHienTai);

  if (toaNhaQuery.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <span className="sr-only">Đang tải</span>
        <Skeleton className="h-10 w-60" />
        <Skeleton className="h-32 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    );
  }

  if (toaNhaQuery.isError) {
    return (
      <QueryErrorState
        headingLevel="h1"
        title="Không tải được danh sách tòa nhà"
        error={toaNhaQuery.error}
        onRetry={() => toaNhaQuery.refetch()}
        retrying={toaNhaQuery.isFetching}
      />
    );
  }

  if (toaNhaItems.length === 0 || !maToaNhaHieuLuc) {
    return (
      <>
        <PageHeader title="Ghi chỉ số" description="Chọn đồng hồ chưa ghi theo từng tòa để nhập chỉ số hằng tháng." />
        <EmptyState
          icon={Building2}
          title="Chưa có tòa nhà nào"
          description="Hiện chưa có tòa nhà nào trong phạm vi phụ trách của bạn."
        />
      </>
    );
  }

  const luaChonToa = toaNhaItems.map((t) => ({ value: t.maToaNha, label: t.tenToaNha }));
  if (!luaChonToa.some((t) => t.value === maToaNhaHieuLuc)) {
    luaChonToa.push({ value: maToaNhaHieuLuc, label: maToaNhaHieuLuc });
  }

  const qsGhi = taoQueryGhi(maToaNhaHieuLuc, loaiDongHo, q);

  function datLaiBoLoc() {
    capNhatUrl(
      { maToaNha: undefined, loaiDongHo: undefined, q: undefined, hetDanhSach: undefined },
      { themLichSu: true },
    );
  }

  return (
    <>
      <PageHeader
        title="Ghi chỉ số"
        description={
          kyHienTai
            ? `Ghi chỉ số điện, nước kỳ ${kyHienTai} theo thứ tự căn hộ và khu vực chung.`
            : "Ghi chỉ số điện, nước hằng tháng theo thứ tự căn hộ và khu vực chung."
        }
      />

      <div className="flex flex-col gap-4">
        {hetDanhSach && (
          <Alert tone="info" role="status">
            <Info aria-hidden="true" />
            <AlertDescription>Đã đi hết danh sách đồng hồ chưa ghi theo bộ lọc này.</AlertDescription>
          </Alert>
        )}

        <BoLocGhiChiSo
          key={`${maToaNhaHieuLuc}|${loaiDongHo ?? ""}|${q ?? ""}`}
          maToaNha={maToaNhaHieuLuc}
          luaChonToa={luaChonToa}
          loaiDongHo={loaiDongHo}
          q={q}
          onDoiToa={(maMoi) => capNhatUrl({ maToaNha: maMoi, hetDanhSach: undefined }, { themLichSu: true })}
          onDoiLoai={(loaiMoi) => capNhatUrl({ loaiDongHo: loaiMoi, hetDanhSach: undefined }, { themLichSu: true })}
          onTim={(tuKhoa) => capNhatUrl({ q: tuKhoa, hetDanhSach: undefined }, { themLichSu: true })}
          onXoaLoc={() =>
            capNhatUrl({ loaiDongHo: undefined, q: undefined, hetDanhSach: undefined }, { themLichSu: true })
          }
        />

        <Tabs
          value={tab}
          onValueChange={(next) =>
            capNhatUrl({ tab: next === "da-ghi" ? "da-ghi" : undefined, hetDanhSach: undefined }, { themLichSu: true })
          }
        >
          <TabsList>
            <TabsTrigger value="chua-ghi">Chưa ghi</TabsTrigger>
            <TabsTrigger value="da-ghi">Đã ghi</TabsTrigger>
          </TabsList>

          <TabsContent value={tab}>
            <NoiDungTabGhi tab={tab} items={items} qsGhi={qsGhi} query={danhSachQuery} onDatLaiBoLoc={datLaiBoLoc} />
          </TabsContent>
        </Tabs>
      </div>
    </>
  );
}

function BoLocGhiChiSo({
  maToaNha,
  luaChonToa,
  loaiDongHo,
  q,
  onDoiToa,
  onDoiLoai,
  onTim,
  onXoaLoc,
}: {
  maToaNha: string;
  luaChonToa: ReadonlyArray<{ value: string; label: string }>;
  loaiDongHo?: LoaiDongHo;
  q?: string;
  onDoiToa: (maToaNha: string) => void;
  onDoiLoai: (loaiDongHo?: LoaiDongHo) => void;
  onTim: (q?: string) => void;
  onXoaLoc: () => void;
}) {
  const toaId = useId();
  const loaiId = useId();
  const tuKhoaId = useId();
  const [tuKhoa, setTuKhoa] = useState(q ?? "");

  function xuLyTim(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const gon = tuKhoa.normalize("NFC").trim();
    onTim(gon || undefined);
  }

  return (
    <Card>
      <CardContent>
        <form
          role="search"
          aria-label="Lọc đồng hồ cần ghi chỉ số"
          onSubmit={xuLyTim}
          className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3"
        >
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={toaId}>Tòa nhà</Label>
            <Select value={maToaNha} onValueChange={onDoiToa}>
              <SelectTrigger id={toaId}>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {luaChonToa.map((t) => (
                  <SelectItem key={t.value} value={t.value}>
                    {t.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="flex flex-col gap-1.5">
            <Label htmlFor={loaiId}>Loại đồng hồ</Label>
            <Select
              value={loaiDongHo ?? TAT_CA}
              onValueChange={(val) => onDoiLoai(val === TAT_CA ? undefined : (val as LoaiDongHo))}
            >
              <SelectTrigger id={loaiId}>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={TAT_CA}>Tất cả loại</SelectItem>
                {LOAI_DONG_HO.map((loai) => (
                  <SelectItem key={loai} value={loai}>
                    {loai}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="flex flex-col gap-1.5 sm:col-span-2 lg:col-span-1">
            <Label htmlFor={tuKhoaId}>Tìm nhanh</Label>
            <div className="flex flex-wrap gap-2">
              <Input
                id={tuKhoaId}
                type="search"
                value={tuKhoa}
                onChange={(e) => setTuKhoa(e.target.value)}
                maxLength={100}
                placeholder="Mã căn, mã đồng hồ hoặc số seri"
                className="min-w-0 flex-1"
              />
              <Button type="submit" variant="secondary">
                Tìm
              </Button>
              {(loaiDongHo || q) && (
                <Button type="button" variant="outline" onClick={onXoaLoc}>
                  Xóa lọc
                </Button>
              )}
            </div>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

function NoiDungTabGhi({
  tab,
  items,
  qsGhi,
  query,
  onDatLaiBoLoc,
}: {
  tab: TabGhi;
  items: readonly DongHo[];
  qsGhi: string;
  query: UseInfiniteQueryResult<InfiniteData<PageResponse<DongHo>>, ApiError>;
  onDatLaiBoLoc: () => void;
}) {
  const { hasNextPage, isFetchingNextPage, isFetchNextPageError, fetchNextPage } = query;
  if (query.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-3">
        <span className="sr-only">Đang tải</span>
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    );
  }

  if (query.isError) {
    if (query.error.errorCode === "NOT_FOUND") {
      return (
        <ErrorState
          headingLevel="h2"
          title="Không tìm thấy tòa nhà"
          description="Tòa nhà đang chọn không tồn tại hoặc nằm ngoài phạm vi phụ trách."
          actions={
            <Button type="button" variant="outline" onClick={onDatLaiBoLoc}>
              Về tòa mặc định
            </Button>
          }
        />
      );
    }
    return (
      <QueryErrorState
        headingLevel="h2"
        title="Không tải được danh sách đồng hồ"
        error={query.error}
        onRetry={() => query.refetch()}
        retrying={query.isFetching}
      />
    );
  }

  if (items.length === 0) {
    return tab === "chua-ghi" ? (
      <EmptyState
        icon={CheckCircle2}
        title="Đã ghi hết đồng hồ theo bộ lọc này"
        description="Bạn có thể đổi tòa nhà, loại đồng hồ hoặc chuyển sang tab Đã ghi để xem lại."
      />
    ) : (
      <EmptyState
        icon={ClipboardCheck}
        title="Chưa có đồng hồ nào đã ghi theo bộ lọc này"
        description="Các đồng hồ đã ghi, chờ xác minh hoặc báo lỗi trong kỳ sẽ xuất hiện ở đây."
      />
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <ul className="flex flex-col gap-3">
        {items.map((dongHo) => (
          <li key={dongHo.maDongHo}>
            <TheDongHoGhi
              dongHo={dongHo}
              href={`/chi-so/${dongHo.maDongHo}${qsGhi}`}
              hienTinhTrangKy={tab === "da-ghi"}
            />
          </li>
        ))}
      </ul>

      {isFetchNextPageError && (
        <Alert tone="danger" role="alert">
          <AlertDescription className="flex flex-wrap items-center justify-between gap-2">
            <span>Không tải thêm được danh sách đồng hồ.</span>
            <Button
              type="button"
              size="sm"
              variant="outline"
              loading={isFetchingNextPage}
              onClick={() => fetchNextPage()}
            >
              Thử lại
            </Button>
          </AlertDescription>
        </Alert>
      )}

      {hasNextPage && (
        <div className="flex justify-center">
          <Button
            type="button"
            variant="outline"
            size="lg"
            loading={isFetchingNextPage}
            onClick={() => fetchNextPage()}
          >
            Tải thêm
          </Button>
        </div>
      )}
    </div>
  );
}
