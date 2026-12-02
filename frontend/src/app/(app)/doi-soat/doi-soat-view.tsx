"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Banknote, CircleAlert, CircleCheck, Plus, RefreshCw, Scale } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useId, useMemo, useState } from "react";
import { DataTable } from "@/components/data/data-table";
import { StatTile } from "@/components/data/stat-tile";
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
import { messageFor } from "@/lib/api/error-messages";
import type { PageResponse } from "@/lib/api/page";
import {
  chayDoiSoat,
  danhSachGiaoDichQueryKey,
  KET_QUA_DOI_SOAT,
  lamMoiDoiSoat,
  layDanhSachGiaoDich,
  layTongHopGiaoDich,
  PHUONG_THUC_THANH_TOAN,
  SO_PHIEU_REGEX,
  tongHopGiaoDichQueryKey,
  TRANG_THAI_GIAO_DICH,
  type GiaoDichDoiSoat,
  type KetQuaChayDoiSoat,
  type ThamSoLocDoiSoat,
  type TongGiaoDichDoiSoat,
} from "@/lib/doi-soat";
import { formatNgayGio, formatSo, formatTien } from "@/lib/format";
import { KY_TINH_PHI_REGEX } from "@/lib/thong-bao-phi";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { taoCotGiaoDichDoiSoat } from "./bang-giao-dich-columns";
import { HuyGiaoDichDialog } from "./huy-giao-dich-dialog";
import { XacNhanDialog } from "./xac-nhan-dialog";

const TAT_CA = "TAT_CA";
const DEBOUNCE_MS = 300;
const LOI_DINH_DANG_KY = "Nhập kỳ dạng YYYY-MM, ví dụ 2026-11";
const LOI_DINH_DANG_SO_PHIEU = "Số phiếu có dạng PT và 8 chữ số, ví dụ PT00000001";

type BoLocUrl = {
  trangThaiGiaoDich?: string;
  ketQuaDoiSoat?: string;
  phuongThuc?: string;
  kyTinhPhi?: string;
  maToaNha?: string;
  q?: string;
  soPhieu?: string;
  tuNgay?: string;
  denNgay?: string;
};

function docBoLocUrl(searchParams: URLSearchParams): BoLocUrl {
  const lay = (ten: string) => searchParams.get(ten)?.trim() || undefined;
  const coTrangThai = searchParams.has("trangThaiGiaoDich");
  const rawTrangThai = lay("trangThaiGiaoDich");
  return {
    trangThaiGiaoDich: coTrangThai ? (rawTrangThai === TAT_CA ? undefined : rawTrangThai) : "Đang xác minh",
    ketQuaDoiSoat: lay("ketQuaDoiSoat"),
    phuongThuc: lay("phuongThuc"),
    kyTinhPhi: lay("kyTinhPhi"),
    maToaNha: lay("maToaNha"),
    q: lay("q"),
    soPhieu: lay("soPhieu"),
    tuNgay: lay("tuNgay"),
    denNgay: lay("denNgay"),
  };
}

function timLoiTruong(err: ApiError | null | undefined, field: string): string | undefined {
  if (!err || err.errorCode !== "VALIDATION_FAILED") return undefined;
  return err.errors.find((e) => e.field === field)?.message;
}

/** Màn hình đối soát & thu tiền mặt (spec 0027, AC-20, AC-21). */
export function DoiSoatView() {
  const queryClient = useQueryClient();
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const { page, size, sort } = parseTableParams(searchParams);
  const boLoc = docBoLocUrl(searchParams);

  const [kyInput, setKyInput] = useState(boLoc.kyTinhPhi ?? "");
  const [loiKyInput, setLoiKyInput] = useState<string | undefined>(() =>
    boLoc.kyTinhPhi && !KY_TINH_PHI_REGEX.test(boLoc.kyTinhPhi) ? LOI_DINH_DANG_KY : undefined,
  );
  const [prevKyUrl, setPrevKyUrl] = useState(boLoc.kyTinhPhi);
  if (boLoc.kyTinhPhi !== prevKyUrl) {
    setPrevKyUrl(boLoc.kyTinhPhi);
    const moi = boLoc.kyTinhPhi ?? "";
    setKyInput(moi);
    setLoiKyInput(moi && !KY_TINH_PHI_REGEX.test(moi) ? LOI_DINH_DANG_KY : undefined);
  }

  const [soPhieuInput, setSoPhieuInput] = useState(boLoc.soPhieu ?? "");
  const [loiSoPhieuInput, setLoiSoPhieuInput] = useState<string | undefined>(() =>
    boLoc.soPhieu && !SO_PHIEU_REGEX.test(boLoc.soPhieu.toUpperCase()) ? LOI_DINH_DANG_SO_PHIEU : undefined,
  );
  const [prevSoPhieuUrl, setPrevSoPhieuUrl] = useState(boLoc.soPhieu);
  if (boLoc.soPhieu !== prevSoPhieuUrl) {
    setPrevSoPhieuUrl(boLoc.soPhieu);
    const moi = boLoc.soPhieu ?? "";
    setSoPhieuInput(moi);
    setLoiSoPhieuInput(moi && !SO_PHIEU_REGEX.test(moi.toUpperCase()) ? LOI_DINH_DANG_SO_PHIEU : undefined);
  }

  const [qInput, setQInput] = useState(boLoc.q ?? "");
  const [prevQUrl, setPrevQUrl] = useState(boLoc.q);
  if (boLoc.q !== prevQUrl) {
    setPrevQUrl(boLoc.q);
    setQInput(boLoc.q ?? "");
  }

  useEffect(() => {
    const cat = qInput.trim() || undefined;
    if (cat === boLoc.q) return;
    const timer = setTimeout(() => {
      capNhatUrl({ q: cat, page: undefined }, { themLichSu: true });
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [qInput, boLoc.q, capNhatUrl]);

  const [ketQuaChay, setKetQuaChay] = useState<KetQuaChayDoiSoat | null>(null);
  const [loiChay, setLoiChay] = useState<ApiError | null>(null);
  const [gdXacNhan, setGdXacNhan] = useState<GiaoDichDoiSoat | null>(null);
  const [gdHuy, setGdHuy] = useState<GiaoDichDoiSoat | null>(null);

  const baseId = useId();
  const trangThaiId = `${baseId}-trang-thai`;
  const ketQuaId = `${baseId}-ket-qua`;
  const phuongThucId = `${baseId}-phuong-thuc`;
  const kyId = `${baseId}-ky`;
  const kyLoiId = `${baseId}-ky-loi`;
  const toaId = `${baseId}-toa`;
  const qId = `${baseId}-q`;
  const soPhieuId = `${baseId}-so-phieu`;
  const soPhieuLoiId = `${baseId}-so-phieu-loi`;
  const tuNgayId = `${baseId}-tu-ngay`;
  const denNgayId = `${baseId}-den-ngay`;
  const ngayLoiId = `${baseId}-ngay-loi`;

  const toaNhaQuery = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  const loiKhoangNgay =
    boLoc.tuNgay && boLoc.denNgay && boLoc.tuNgay > boLoc.denNgay ? "Từ ngày không được lớn hơn đến ngày." : undefined;

  const thamSoLoc: ThamSoLocDoiSoat = {
    trangThaiGiaoDich: boLoc.trangThaiGiaoDich ? [boLoc.trangThaiGiaoDich] : undefined,
    ketQuaDoiSoat: boLoc.ketQuaDoiSoat ? [boLoc.ketQuaDoiSoat] : undefined,
    phuongThuc: boLoc.phuongThuc ? [boLoc.phuongThuc] : undefined,
    kyTinhPhi: boLoc.kyTinhPhi,
    maToaNha: boLoc.maToaNha,
    q: boLoc.q,
    soPhieu: boLoc.soPhieu,
    tuNgay: boLoc.tuNgay,
    denNgay: boLoc.denNgay,
  };

  const hopLeDeGoi = !loiKyInput && !loiSoPhieuInput && !loiKhoangNgay;

  const listQuery = useQuery<PageResponse<GiaoDichDoiSoat>, ApiError>({
    queryKey: danhSachGiaoDichQueryKey({ ...thamSoLoc, page, size, sort: toSortParam(sort) }),
    queryFn: () => layDanhSachGiaoDich({ ...thamSoLoc, page, size, sort: toSortParam(sort) }),
    enabled: hopLeDeGoi,
    placeholderData: keepPreviousData,
  });

  const summaryQuery = useQuery<TongGiaoDichDoiSoat, ApiError>({
    queryKey: tongHopGiaoDichQueryKey(thamSoLoc),
    queryFn: () => layTongHopGiaoDich(thamSoLoc),
    enabled: hopLeDeGoi,
  });

  const runMutation = useMutation({
    mutationFn: () =>
      chayDoiSoat({
        kyTinhPhi: boLoc.kyTinhPhi || undefined,
        maToaNha: boLoc.maToaNha || undefined,
        soPhieu: boLoc.soPhieu || undefined,
      }),
    onSuccess: (ketQua) => {
      setLoiChay(null);
      setKetQuaChay(ketQua);
      lamMoiDoiSoat(queryClient);
    },
    onError: (err) => {
      setKetQuaChay(null);
      setLoiChay(err as ApiError);
    },
  });

  const columns = useMemo(
    () =>
      taoCotGiaoDichDoiSoat({
        onXacNhan: setGdXacNhan,
        onHuy: setGdHuy,
      }),
    [setGdXacNhan, setGdHuy],
  );

  function xuLyDoiKy(giaTriMoi: string) {
    setKyInput(giaTriMoi);
    const cat = giaTriMoi.trim();
    if (cat === "") {
      setLoiKyInput(undefined);
      capNhatUrl({ kyTinhPhi: undefined, page: undefined }, { themLichSu: true });
      return;
    }
    if (!KY_TINH_PHI_REGEX.test(cat)) {
      setLoiKyInput(LOI_DINH_DANG_KY);
      return;
    }
    setLoiKyInput(undefined);
    capNhatUrl({ kyTinhPhi: cat, page: undefined }, { themLichSu: true });
  }

  function xuLyDoiSoPhieu(giaTriMoi: string) {
    setSoPhieuInput(giaTriMoi);
    const cat = giaTriMoi.trim().toUpperCase();
    if (cat === "") {
      setLoiSoPhieuInput(undefined);
      capNhatUrl({ soPhieu: undefined, page: undefined }, { themLichSu: true });
      return;
    }
    if (!SO_PHIEU_REGEX.test(cat)) {
      setLoiSoPhieuInput(LOI_DINH_DANG_SO_PHIEU);
      return;
    }
    setLoiSoPhieuInput(undefined);
    capNhatUrl({ soPhieu: cat, page: undefined }, { themLichSu: true });
  }

  function xoaBoLoc() {
    setKyInput("");
    setLoiKyInput(undefined);
    setSoPhieuInput("");
    setLoiSoPhieuInput(undefined);
    setQInput("");
    capNhatUrl(
      {
        trangThaiGiaoDich: TAT_CA,
        ketQuaDoiSoat: undefined,
        phuongThuc: undefined,
        kyTinhPhi: undefined,
        maToaNha: undefined,
        q: undefined,
        soPhieu: undefined,
        tuNgay: undefined,
        denNgay: undefined,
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
  const loiSoPhieu = loiSoPhieuInput ?? timLoiTruong(loiApi, "soPhieu");
  const loiNgay = loiKhoangNgay ?? timLoiTruong(loiApi, "tuNgay") ?? timLoiTruong(loiApi, "denNgay");

  const trangThaiSelect = boLoc.trangThaiGiaoDich ?? TAT_CA;
  const ketQuaSelect = boLoc.ketQuaDoiSoat ?? TAT_CA;
  const phuongThucSelect = boLoc.phuongThuc ?? TAT_CA;
  const toaSelect = boLoc.maToaNha ?? TAT_CA;

  return (
    <>
      <PageHeader
        title="Đối soát & thu tiền"
        description="Theo dõi giao dịch nộp tiền, chạy đối soát tự động với dư nợ thông báo phí và xác nhận gạch nợ."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              variant="secondary"
              loading={runMutation.isPending}
              disabled={!hopLeDeGoi}
              onClick={() => runMutation.mutate()}
            >
              <RefreshCw aria-hidden="true" className="size-4" />
              Chạy đối soát
            </Button>
            <Button asChild variant="primary">
              <Link href="/doi-soat/lap-phieu">
                <Plus aria-hidden="true" className="size-4" />
                Lập phiếu thu
              </Link>
            </Button>
          </div>
        }
      />

      <div className="flex flex-col gap-6">
        <div role="status" aria-live="polite">
          {ketQuaChay && (
            <Alert tone="success">
              <CircleCheck aria-hidden="true" />
              <AlertTitle>Đã chạy đối soát lúc {formatNgayGio(ketQuaChay.chayLuc)}</AlertTitle>
              <AlertDescription>
                Đã kiểm tra {formatSo(ketQuaChay.soGiaoDich)} giao dịch chờ: {formatSo(ketQuaChay.khop)} khớp,{" "}
                {formatSo(ketQuaChay.chenhLech)} chênh lệch, {formatSo(ketQuaChay.khongTimThay)} không tìm thấy hóa đơn.
              </AlertDescription>
            </Alert>
          )}
        </div>

        {loiChay && (
          <Alert tone="danger" role="alert">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Không chạy được đối soát</AlertTitle>
            <AlertDescription>{messageFor(loiChay)}</AlertDescription>
          </Alert>
        )}

        <Card>
          <CardContent className="pt-6">
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <div className="flex flex-col gap-2">
                <Label htmlFor={trangThaiId}>Trạng thái giao dịch</Label>
                <Select
                  value={trangThaiSelect}
                  onValueChange={(val) =>
                    capNhatUrl(
                      { trangThaiGiaoDich: val === TAT_CA ? TAT_CA : val, page: undefined },
                      { themLichSu: true },
                    )
                  }
                >
                  <SelectTrigger id={trangThaiId}>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả trạng thái</SelectItem>
                    {TRANG_THAI_GIAO_DICH.map((tt) => (
                      <SelectItem key={tt} value={tt}>
                        {tt}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={ketQuaId}>Kết quả đối soát</Label>
                <Select
                  value={ketQuaSelect}
                  onValueChange={(val) =>
                    capNhatUrl(
                      { ketQuaDoiSoat: val === TAT_CA ? undefined : val, page: undefined },
                      { themLichSu: true },
                    )
                  }
                >
                  <SelectTrigger id={ketQuaId}>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả kết quả</SelectItem>
                    {KET_QUA_DOI_SOAT.map((kq) => (
                      <SelectItem key={kq} value={kq}>
                        {kq}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={phuongThucId}>Phương thức</Label>
                <Select
                  value={phuongThucSelect}
                  onValueChange={(val) =>
                    capNhatUrl({ phuongThuc: val === TAT_CA ? undefined : val, page: undefined }, { themLichSu: true })
                  }
                >
                  <SelectTrigger id={phuongThucId}>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả phương thức</SelectItem>
                    {PHUONG_THUC_THANH_TOAN.map((pt) => (
                      <SelectItem key={pt} value={pt}>
                        {pt}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={toaId}>Tòa nhà</Label>
                <Select
                  value={toaSelect}
                  onValueChange={(val) =>
                    capNhatUrl({ maToaNha: val === TAT_CA ? undefined : val, page: undefined }, { themLichSu: true })
                  }
                >
                  <SelectTrigger id={toaId}>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả tòa nhà</SelectItem>
                    {(toaNhaQuery.data?.items ?? []).map((t) => (
                      <SelectItem key={t.maToaNha} value={t.maToaNha}>
                        {t.tenToaNha} ({t.maToaNha})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={kyId}>Kỳ tính phí</Label>
                <Input
                  id={kyId}
                  type="month"
                  value={kyInput}
                  placeholder="YYYY-MM"
                  aria-describedby={loiKy ? kyLoiId : undefined}
                  aria-invalid={loiKy ? true : undefined}
                  onChange={(e) => xuLyDoiKy(e.target.value)}
                />
                <FieldError id={kyLoiId}>{loiKy}</FieldError>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={qId}>Mã căn hộ</Label>
                <Input id={qId} value={qInput} placeholder="Ví dụ A-0101" onChange={(e) => setQInput(e.target.value)} />
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={soPhieuId}>Số phiếu thu</Label>
                <Input
                  id={soPhieuId}
                  value={soPhieuInput}
                  placeholder="Ví dụ PT00000001"
                  aria-describedby={loiSoPhieu ? soPhieuLoiId : undefined}
                  aria-invalid={loiSoPhieu ? true : undefined}
                  onChange={(e) => xuLyDoiSoPhieu(e.target.value)}
                />
                <FieldError id={soPhieuLoiId}>{loiSoPhieu}</FieldError>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div className="flex flex-col gap-2">
                  <Label htmlFor={tuNgayId}>Từ ngày</Label>
                  <Input
                    id={tuNgayId}
                    type="date"
                    value={boLoc.tuNgay ?? ""}
                    aria-describedby={loiNgay ? ngayLoiId : undefined}
                    aria-invalid={loiNgay ? true : undefined}
                    onChange={(e) =>
                      capNhatUrl({ tuNgay: e.target.value || undefined, page: undefined }, { themLichSu: true })
                    }
                  />
                </div>
                <div className="flex flex-col gap-2">
                  <Label htmlFor={denNgayId}>Đến ngày</Label>
                  <Input
                    id={denNgayId}
                    type="date"
                    value={boLoc.denNgay ?? ""}
                    aria-describedby={loiNgay ? ngayLoiId : undefined}
                    aria-invalid={loiNgay ? true : undefined}
                    onChange={(e) =>
                      capNhatUrl({ denNgay: e.target.value || undefined, page: undefined }, { themLichSu: true })
                    }
                  />
                </div>
                <div className="col-span-2">
                  <FieldError id={ngayLoiId}>{loiNgay}</FieldError>
                </div>
              </div>
            </div>

            <div className="mt-4 flex justify-end">
              <Button type="button" variant="outline" size="sm" onClick={xoaBoLoc}>
                Xóa bộ lọc
              </Button>
            </div>
          </CardContent>
        </Card>

        {summaryQuery.isPending && hopLeDeGoi ? (
          <div aria-busy="true" className="grid gap-4 sm:grid-cols-2">
            <span className="sr-only">Đang tải tổng hợp giao dịch</span>
            <Skeleton className="h-28 w-full rounded-md" />
            <Skeleton className="h-28 w-full rounded-md" />
          </div>
        ) : summaryQuery.isError && summaryQuery.error.errorCode !== "VALIDATION_FAILED" ? (
          <Card>
            <QueryErrorState
              title="Không tải được số tổng giao dịch"
              error={summaryQuery.error}
              onRetry={summaryQuery.refetch}
            />
          </Card>
        ) : summaryQuery.data ? (
          <div className="grid gap-4 sm:grid-cols-2">
            <StatTile label="Số giao dịch" value={formatSo(summaryQuery.data.soGiaoDich)} icon={Scale} />
            <StatTile
              label="Tổng tiền"
              value={formatTien(summaryQuery.data.tongTien)}
              icon={Banknote}
              variant="highlight"
            />
          </div>
        ) : null}

        {hopLeDeGoi ? (
          <DataTable
            caption="Danh sách giao dịch đối soát"
            hideCaption
            columns={columns}
            query={listQuery}
            page={page}
            size={size}
            sort={sort}
            onPageChange={(p) => capNhatUrl({ page: String(p) }, { themLichSu: true })}
            onSizeChange={(s) => capNhatUrl({ size: String(s), page: undefined }, { themLichSu: true })}
            onSortChange={(nextSort) =>
              capNhatUrl({ sort: toSortParam(nextSort), page: undefined }, { themLichSu: true })
            }
            emptyState={
              <EmptyState
                icon={Scale}
                title="Không có giao dịch nào khớp bộ lọc"
                description="Thử bỏ bớt điều kiện lọc hoặc lập phiếu thu tiền mặt mới."
              />
            }
          />
        ) : (
          <Card>
            <CardContent className="py-8 text-center type-ui text-muted-foreground">
              Sửa các ô lọc chưa hợp lệ ở trên để tải danh sách giao dịch.
            </CardContent>
          </Card>
        )}
      </div>

      <XacNhanDialog giaoDich={gdXacNhan} onOpenChange={(open) => !open && setGdXacNhan(null)} />
      <HuyGiaoDichDialog giaoDich={gdHuy} onOpenChange={(open) => !open && setGdHuy(null)} />
    </>
  );
}
