"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Calculator, CircleAlert, ReceiptText } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useId, useState } from "react";
import { DataTable } from "@/components/data/data-table";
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
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { formatSo, formatTien } from "@/lib/format";
import {
  danhSachThongBaoPhiQueryKey,
  KY_TINH_PHI_REGEX,
  layDanhSachThongBaoPhi,
  layTongHopThongBaoPhi,
  tongHopThongBaoPhiQueryKey,
  TRANG_THAI_PHAT_HANH,
  TRANG_THAI_THANH_TOAN,
  type ThamSoLocThongBaoPhi,
  type ThongBaoPhiTomTat,
  type TongHopThongBaoPhi,
} from "@/lib/thong-bao-phi";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { COT_TRA_CUU_THONG_BAO_PHI } from "./bang-tra-cuu-columns";

const TAT_CA = "TAT_CA";
const DEBOUNCE_MS = 300;
const LOI_DINH_DANG_KY = "Nhập kỳ dạng YYYY-MM, ví dụ 2026-11";

type BoLocUrl = {
  ky?: string;
  trangThaiPhatHanh: string[];
  trangThaiThanhToan: string[];
  toa?: string;
  q?: string;
};

function docBoLocUrl(searchParams: URLSearchParams): BoLocUrl {
  const lay = (ten: string) => searchParams.get(ten)?.trim() || undefined;
  return {
    ky: lay("ky"),
    trangThaiPhatHanh: searchParams.getAll("trangThaiPhatHanh").filter((v) => v.trim() !== ""),
    trangThaiThanhToan: searchParams.getAll("trangThaiThanhToan").filter((v) => v.trim() !== ""),
    toa: lay("toa"),
    q: lay("q"),
  };
}

function timLoiTruong(err: ApiError | null | undefined, field: string): string | undefined {
  if (!err || err.errorCode !== "VALIDATION_FAILED") return undefined;
  return err.errors.find((e) => e.field === field)?.message;
}

/**
 * Màn hình tra cứu thông báo phí và công nợ (spec 0025, AC-15, AC-20).
 */
export function ThongBaoPhiView() {
  const vaiTro = useHoSo().data?.vaiTro;
  const laKeToan = vaiTro?.includes("KE_TOAN") ?? false;

  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size, sort } = parseTableParams(searchParams);
  const boLoc = docBoLocUrl(searchParams);

  const [kyInput, setKyInput] = useState(boLoc.ky ?? "");
  const [loiKyInput, setLoiKyInput] = useState<string | undefined>(() =>
    boLoc.ky && !KY_TINH_PHI_REGEX.test(boLoc.ky) ? LOI_DINH_DANG_KY : undefined,
  );
  const [prevKyUrl, setPrevKyUrl] = useState(boLoc.ky);
  if (boLoc.ky !== prevKyUrl) {
    setPrevKyUrl(boLoc.ky);
    const kyMoi = boLoc.ky ?? "";
    setKyInput(kyMoi);
    setLoiKyInput(kyMoi && !KY_TINH_PHI_REGEX.test(kyMoi) ? LOI_DINH_DANG_KY : undefined);
  }

  const [qInput, setQInput] = useState(boLoc.q ?? "");
  const [prevQUrl, setPrevQUrl] = useState(boLoc.q);
  if (boLoc.q !== prevQUrl) {
    setPrevQUrl(boLoc.q);
    setQInput(boLoc.q ?? "");
  }

  // Debounce 300 ms cho ô tìm mã căn
  useEffect(() => {
    const cat = qInput.trim() || undefined;
    if (cat === boLoc.q) return;
    const timer = setTimeout(() => {
      capNhatUrl({ q: cat, page: undefined }, { themLichSu: true });
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [qInput, boLoc.q, capNhatUrl]);

  const baseId = useId();
  const kyId = `${baseId}-ky`;
  const kyMoTaId = `${baseId}-ky-mo-ta`;
  const kyLoiId = `${baseId}-ky-loi`;
  const phatHanhId = `${baseId}-phat-hanh`;
  const phatHanhLoiId = `${baseId}-phat-hanh-loi`;
  const thanhToanId = `${baseId}-thanh-toan`;
  const thanhToanLoiId = `${baseId}-thanh-toan-loi`;
  const toaId = `${baseId}-toa`;
  const toaLoiId = `${baseId}-toa-loi`;
  const qId = `${baseId}-q`;
  const qLoiId = `${baseId}-q-loi`;

  const toaNhaQuery = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  const thamSoLoc: ThamSoLocThongBaoPhi = {
    kyTinhPhi: boLoc.ky,
    maToaNha: boLoc.toa,
    q: boLoc.q,
    trangThaiPhatHanh: boLoc.trangThaiPhatHanh.length ? boLoc.trangThaiPhatHanh : undefined,
    trangThaiThanhToan: boLoc.trangThaiThanhToan.length ? boLoc.trangThaiThanhToan : undefined,
  };

  const hopLeDeGoi = !loiKyInput;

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
    setQInput("");
    capNhatUrl(
      {
        ky: undefined,
        trangThaiPhatHanh: undefined,
        trangThaiThanhToan: undefined,
        toa: undefined,
        q: undefined,
        page: undefined,
        sort: undefined,
      },
      { themLichSu: true },
    );
  }

  const loiApi =
    (listQuery.error?.errorCode === "VALIDATION_FAILED" ? listQuery.error : null) ??
    (summaryQuery.error?.errorCode === "VALIDATION_FAILED" ? summaryQuery.error : null);

  const loiKy = loiKyInput ?? timLoiTruong(loiApi, "kyTinhPhi");
  const loiPhatHanh = timLoiTruong(loiApi, "trangThaiPhatHanh");
  const loiThanhToan = timLoiTruong(loiApi, "trangThaiThanhToan");
  const loiToa = timLoiTruong(loiApi, "maToaNha");
  const loiQ = timLoiTruong(loiApi, "q");

  const truongDaGan = new Set(["kyTinhPhi", "trangThaiPhatHanh", "trangThaiThanhToan", "maToaNha", "q"]);
  const loiKhac = loiApi ? loiApi.errors.filter((e) => !e.field || !truongDaGan.has(e.field)) : [];

  const dangCoLoc = Boolean(
    boLoc.ky ||
    boLoc.toa ||
    boLoc.q ||
    boLoc.trangThaiPhatHanh.length > 0 ||
    boLoc.trangThaiThanhToan.length > 0 ||
    sort,
  );

  const phatHanhHienTai = boLoc.trangThaiPhatHanh[0] ?? TAT_CA;
  const thanhToanHienTai = boLoc.trangThaiThanhToan[0] ?? TAT_CA;
  const toaHienTai = boLoc.toa ?? TAT_CA;

  return (
    <>
      <PageHeader
        title="Thông báo phí"
        description="Tra cứu thông báo phí theo kỳ, tòa nhà, căn hộ và tình trạng thanh toán."
        actions={
          laKeToan ? (
            <Button asChild variant="primary">
              <Link href="/thong-bao-phi/tinh-phi">
                <Calculator aria-hidden="true" className="size-4" />
                Tính phí kỳ
              </Link>
            </Button>
          ) : undefined
        }
      />

      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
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
                <Label htmlFor={phatHanhId}>Trạng thái phát hành</Label>
                <Select
                  value={phatHanhHienTai}
                  onValueChange={(val) =>
                    capNhatUrl(
                      { trangThaiPhatHanh: val === TAT_CA ? undefined : val, page: undefined },
                      { themLichSu: true },
                    )
                  }
                >
                  <SelectTrigger
                    id={phatHanhId}
                    aria-describedby={loiPhatHanh ? phatHanhLoiId : undefined}
                    aria-invalid={loiPhatHanh ? true : undefined}
                  >
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả</SelectItem>
                    {TRANG_THAI_PHAT_HANH.map((tt) => (
                      <SelectItem key={tt} value={tt}>
                        {tt}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <FieldError id={phatHanhLoiId}>{loiPhatHanh}</FieldError>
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

              <div className="flex flex-col gap-2">
                <Label htmlFor={toaId}>Tòa nhà</Label>
                <Select
                  value={toaHienTai}
                  onValueChange={(val) =>
                    capNhatUrl({ toa: val === TAT_CA ? undefined : val, page: undefined }, { themLichSu: true })
                  }
                >
                  <SelectTrigger
                    id={toaId}
                    aria-describedby={loiToa ? toaLoiId : undefined}
                    aria-invalid={loiToa ? true : undefined}
                  >
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả</SelectItem>
                    {(toaNhaQuery.data?.items ?? []).map((t) => (
                      <SelectItem key={t.maToaNha} value={t.maToaNha}>
                        {t.tenToaNha}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <FieldError id={toaLoiId}>{loiToa}</FieldError>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={qId}>Tìm mã căn</Label>
                <Input
                  id={qId}
                  type="search"
                  value={qInput}
                  placeholder="Ví dụ A-0101"
                  aria-describedby={loiQ ? qLoiId : undefined}
                  aria-invalid={loiQ ? true : undefined}
                  onChange={(e) => setQInput(e.target.value)}
                />
                <FieldError id={qLoiId}>{loiQ}</FieldError>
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

        <section aria-label="Tổng hợp thông báo phí">
          {summaryQuery.isLoading ? (
            <div aria-busy="true">
              <span className="sr-only">Đang tải số tổng</span>
              <Skeleton className="h-12 w-full" />
            </div>
          ) : summaryQuery.isError ? (
            summaryQuery.error.errorCode === "VALIDATION_FAILED" ? null : (
              <Card>
                <QueryErrorState
                  title="Không tải được số tổng thông báo phí"
                  error={summaryQuery.error}
                  onRetry={summaryQuery.refetch}
                />
              </Card>
            )
          ) : summaryQuery.data ? (
            <Card>
              <CardContent className="py-3">
                <p className="type-ui font-medium">
                  {formatSo(summaryQuery.data.soThongBao)} thông báo · Phải thu{" "}
                  {formatTien(summaryQuery.data.tongPhaiThu)} · Đã thu {formatTien(summaryQuery.data.tongDaThu)} · Dư nợ{" "}
                  {formatTien(summaryQuery.data.tongDuNo)}
                </p>
              </CardContent>
            </Card>
          ) : null}
        </section>

        {(hopLeDeGoi || listQuery.data) && (
          <div>
            <DataTable
              caption="Danh sách thông báo phí"
              hideCaption
              columns={COT_TRA_CUU_THONG_BAO_PHI}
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
                  icon={ReceiptText}
                  title="Không có thông báo phí phù hợp"
                  description="Thử thay đổi bộ lọc hoặc xóa bộ lọc để xem thêm thông báo phí."
                  action={
                    dangCoLoc ? (
                      <Button type="button" variant="outline" onClick={xoaBoLoc}>
                        Xóa bộ lọc
                      </Button>
                    ) : undefined
                  }
                />
              }
            />
          </div>
        )}
      </div>
    </>
  );
}
