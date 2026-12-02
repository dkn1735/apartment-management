"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Banknote, Search, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useId, useMemo, useRef, useState } from "react";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { FormAlert } from "@/components/form/form-alert";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { notifySuccess } from "@/components/feedback/notify";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { FieldError } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import {
  chuanBiLapPhieu,
  chuanBiLapPhieuQueryKey,
  lamMoiDoiSoat,
  lapPhieuThu,
  type ChuanBiLapPhieu,
  type ThongBaoCanThu,
} from "@/lib/doi-soat";
import { formatNgay, formatTien } from "@/lib/format";
import { toneTrangThaiThanhToan } from "@/lib/thong-bao-phi";
import { taoUuid } from "@/lib/uuid";

const TOI_DA_DONG = 12;

function nguoiNopLabel(maCuDan: string, hoTen?: string | null): string {
  return hoTen ? `${hoTen} (${maCuDan})` : maCuDan;
}

/** Màn hình lập phiếu thu tiền mặt (spec 0027, AC-22, AC-24). */
export function LapPhieuView() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const searchParams = useSearchParams();

  const maCanHoUrl = searchParams.get("maCanHo")?.trim() ?? "";
  const maThongBaoPhiUrl = searchParams.get("maThongBaoPhi")?.trim() ?? "";

  const [khoaYeuCau] = useState<string>(() => taoUuid());
  const [maCanHoInput, setMaCanHoInput] = useState(maCanHoUrl);
  const [maCanHoTai, setMaCanHoTai] = useState(maCanHoUrl);
  const [loiCanHo, setLoiCanHo] = useState<string | undefined>(undefined);

  const [maCuDan, setMaCuDan] = useState("");
  const [loiCuDan, setLoiCuDan] = useState<string | undefined>(undefined);
  const [chonMap, setChonMap] = useState<Record<string, boolean>>({});
  const [soTienMap, setSoTienMap] = useState<Record<string, string>>({});
  const [loiDongMap, setLoiDongMap] = useState<Record<string, string>>({});
  const [loiChonDong, setLoiChonDong] = useState<string | undefined>(undefined);
  const [formError, setFormError] = useState<ApiError | null>(null);
  const [formErrorKey, setFormErrorKey] = useState(0);

  const inputRefs = useRef<Record<string, HTMLInputElement | null>>({});

  const baseId = useId();
  const canHoId = `${baseId}-can-ho`;
  const canHoLoiId = `${baseId}-can-ho-loi`;
  const nguoiNopId = `${baseId}-nguoi-nop`;
  const nguoiNopLoiId = `${baseId}-nguoi-nop-loi`;

  const prepareQuery = useQuery<ChuanBiLapPhieu, ApiError>({
    queryKey: chuanBiLapPhieuQueryKey(maCanHoTai),
    queryFn: () => chuanBiLapPhieu(maCanHoTai),
    enabled: maCanHoTai.length > 0,
    retry: false,
  });

  // Khởi tạo người nộp và bảng kỳ khi dữ liệu chuẩn bị tải xong
  const [daKhoiTaoCho, setDaKhoiTaoCho] = useState<ChuanBiLapPhieu | null>(null);
  if (prepareQuery.data && prepareQuery.data !== daKhoiTaoCho) {
    const data = prepareQuery.data;
    setDaKhoiTaoCho(data);
    setMaCuDan(data.nguoiNop.length === 1 ? data.nguoiNop[0].maCuDan : "");
    setLoiCuDan(undefined);
    setLoiDongMap({});
    setLoiChonDong(undefined);
    setFormError(null);

    const nextChon: Record<string, boolean> = {};
    const nextTien: Record<string, string> = {};
    for (const tb of data.thongBao) {
      nextTien[tb.maThongBaoPhi] = String(tb.coTheThu);
      nextChon[tb.maThongBaoPhi] = tb.maThongBaoPhi === maThongBaoPhiUrl && tb.coTheThu > 0;
    }
    setChonMap(nextChon);
    setSoTienMap(nextTien);
  }

  // Focus ô số tiền lỗi đầu tiên khi loiDongMap thay đổi
  useEffect(() => {
    const firstKey = Object.keys(loiDongMap)[0];
    if (firstKey && inputRefs.current[firstKey]) {
      inputRefs.current[firstKey]?.focus();
    }
  }, [loiDongMap]);

  const thongBaoList = useMemo(() => prepareQuery.data?.thongBao ?? [], [prepareQuery.data]);
  const dongDaChon = useMemo(
    () => thongBaoList.filter((tb) => chonMap[tb.maThongBaoPhi] && tb.coTheThu > 0),
    [thongBaoList, chonMap],
  );

  const tongTien = useMemo(() => {
    return dongDaChon.reduce((sum, tb) => {
      const raw = (soTienMap[tb.maThongBaoPhi] ?? "").trim();
      const val = Number(raw);
      return Number.isFinite(val) && val > 0 ? sum + Math.trunc(val) : sum;
    }, 0);
  }, [dongDaChon, soTienMap]);

  const createMutation = useMutation({
    mutationFn: (payload: { maCanHo: string; maCuDan: string; dong: { maThongBaoPhi: string; soTien: number }[] }) =>
      lapPhieuThu({
        khoaYeuCau,
        maCanHo: payload.maCanHo,
        maCuDan: payload.maCuDan,
        dong: payload.dong,
      }),
    onSuccess: (phieu) => {
      lamMoiDoiSoat(queryClient);
      notifySuccess(`Đã lập phiếu thu ${phieu.soPhieu}.`);
      router.push(`/doi-soat/phieu/${encodeURIComponent(phieu.soPhieu)}`);
    },
    onError: (err) => {
      if (!(err instanceof ApiError)) return;
      const nextDongErrors: Record<string, string> = {};
      const unmatched: typeof err.errors = [];

      for (const item of err.errors) {
        const match = /^dong\[(\d+)\]\.(soTien|maThongBaoPhi)$/.exec(item.field ?? "");
        if (match) {
          const idx = Number(match[1]);
          const targetTb = dongDaChon[idx];
          if (targetTb && item.message) {
            nextDongErrors[targetTb.maThongBaoPhi] = item.message;
            continue;
          }
        }
        if (item.field === "maCuDan") {
          setLoiCuDan(item.message);
          continue;
        }
        unmatched.push(item);
      }

      setLoiDongMap(nextDongErrors);
      if (Object.keys(nextDongErrors).length === 0 || unmatched.length > 0) {
        setFormError(
          new ApiError({
            status: err.status,
            errorCode: err.errorCode,
            message: err.message,
            errors: unmatched,
            requestId: err.requestId,
            retryAfter: err.retryAfter,
          }),
        );
        setFormErrorKey((k) => k + 1);
      } else {
        setFormError(null);
      }
    },
  });

  function xuLyTaiCanHo(e: React.FormEvent) {
    e.preventDefault();
    const cat = maCanHoInput.trim();
    if (!cat) {
      setLoiCanHo("Vui lòng nhập mã căn hộ.");
      return;
    }
    setLoiCanHo(undefined);
    setDaKhoiTaoCho(null);
    setMaCanHoTai(cat);
    if (cat === maCanHoTai) {
      void prepareQuery.refetch();
    }
  }

  function xuLyChonDong(tb: ThongBaoCanThu, checked: boolean) {
    if (checked && dongDaChon.length >= TOI_DA_DONG) {
      setLoiChonDong(`Một phiếu thu tối đa ${TOI_DA_DONG} kỳ.`);
      return;
    }
    setLoiChonDong(undefined);
    setChonMap((prev) => ({ ...prev, [tb.maThongBaoPhi]: checked }));
    if (!checked) {
      setLoiDongMap((prev) => {
        const next = { ...prev };
        delete next[tb.maThongBaoPhi];
        return next;
      });
    }
  }

  function xuLyLuuPhieu(e: React.FormEvent) {
    e.preventDefault();
    if (!prepareQuery.data) return;

    let coLoi = false;
    setFormError(null);
    setLoiCuDan(undefined);
    setLoiChonDong(undefined);

    if (!maCuDan) {
      setLoiCuDan("Vui lòng chọn người nộp tiền.");
      coLoi = true;
    }

    if (dongDaChon.length === 0) {
      setLoiChonDong("Vui lòng chọn ít nhất một kỳ để thu tiền.");
      coLoi = true;
    } else if (dongDaChon.length > TOI_DA_DONG) {
      setLoiChonDong(`Một phiếu thu tối đa ${TOI_DA_DONG} kỳ.`);
      coLoi = true;
    }

    const nextDongErrors: Record<string, string> = {};
    const dongPayload: { maThongBaoPhi: string; soTien: number }[] = [];

    for (const tb of dongDaChon) {
      const raw = (soTienMap[tb.maThongBaoPhi] ?? "").trim();
      const num = Number(raw);
      if (!raw || !Number.isInteger(num) || num < 1) {
        nextDongErrors[tb.maThongBaoPhi] = "Nhập số tiền nguyên lớn hơn 0.";
        coLoi = true;
      } else if (num > tb.coTheThu) {
        nextDongErrors[tb.maThongBaoPhi] = `Số tiền vượt quá có thể thu (${formatTien(tb.coTheThu)}).`;
        coLoi = true;
      } else {
        dongPayload.push({ maThongBaoPhi: tb.maThongBaoPhi, soTien: num });
      }
    }

    setLoiDongMap(nextDongErrors);
    if (coLoi) return;

    createMutation.mutate({
      maCanHo: prepareQuery.data.maCanHo,
      maCuDan,
      dong: dongPayload,
    });
  }

  return (
    <>
      <div className="mb-4">
        <Link
          href="/doi-soat"
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại đối soát
        </Link>
      </div>

      <PageHeader
        title="Lập phiếu thu tiền mặt"
        description="Chọn căn hộ, người nộp và các kỳ còn nợ để ghi nhận phiếu thu tiền mặt tại quầy."
      />

      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="1. Chọn căn hộ" as="h2" />
            <form onSubmit={xuLyTaiCanHo} noValidate className="flex flex-col gap-3 sm:flex-row sm:items-end">
              <div className="flex flex-1 flex-col gap-2 sm:max-w-xs">
                <Label htmlFor={canHoId}>Mã căn hộ</Label>
                <Input
                  id={canHoId}
                  value={maCanHoInput}
                  placeholder="Ví dụ A-0101"
                  aria-describedby={loiCanHo ? canHoLoiId : undefined}
                  aria-invalid={loiCanHo ? true : undefined}
                  onChange={(e) => setMaCanHoInput(e.target.value)}
                />
                <FieldError id={canHoLoiId}>{loiCanHo}</FieldError>
              </div>
              <Button type="submit" variant="secondary" loading={prepareQuery.isFetching}>
                <Search aria-hidden="true" className="size-4" />
                Tải thông tin
              </Button>
            </form>
          </CardContent>
        </Card>

        {prepareQuery.isPending && maCanHoTai.length > 0 && (
          <Card>
            <CardContent aria-busy="true" className="flex flex-col gap-3 pt-6">
              <span className="sr-only">Đang tải thông tin thu tiền của căn hộ</span>
              <Skeleton className="h-10 w-64" />
              <Skeleton className="h-44 w-full" />
            </CardContent>
          </Card>
        )}

        {prepareQuery.isError &&
          (prepareQuery.error.status === 404 || prepareQuery.error.errorCode === "NOT_FOUND" ? (
            <ErrorState
              headingLevel="h2"
              title="Không tìm thấy căn hộ"
              description={`Không có căn hộ mã "${maCanHoTai}" trong hệ thống.`}
            />
          ) : (
            <Card>
              <QueryErrorState
                title="Không tải được thông tin thu tiền"
                error={prepareQuery.error}
                onRetry={prepareQuery.refetch}
              />
            </Card>
          ))}

        {prepareQuery.data && (
          <form onSubmit={xuLyLuuPhieu} noValidate className="flex flex-col gap-6">
            <FormAlert error={formError} focusKey={formErrorKey} />

            <Card>
              <CardContent className="pt-6">
                <SectionHeader title={`2. Người nộp tiền · Căn ${prepareQuery.data.maCanHo}`} as="h2" />
                {prepareQuery.data.nguoiNop.length === 0 ? (
                  <Alert tone="warning">
                    <TriangleAlert aria-hidden="true" />
                    <AlertTitle>Chưa có cư dân đang cư trú</AlertTitle>
                    <AlertDescription>
                      Căn hộ này hiện không có cư dân đang cư trú hôm nay nên chưa lập được phiếu thu.
                    </AlertDescription>
                  </Alert>
                ) : (
                  <div className="flex max-w-md flex-col gap-2">
                    <Label htmlFor={nguoiNopId}>
                      Người nộp{" "}
                      <span aria-hidden="true" className="text-destructive">
                        *
                      </span>
                      <span className="sr-only"> (bắt buộc)</span>
                    </Label>
                    <Select
                      value={maCuDan}
                      onValueChange={(val) => {
                        setMaCuDan(val);
                        setLoiCuDan(undefined);
                      }}
                    >
                      <SelectTrigger
                        id={nguoiNopId}
                        aria-invalid={loiCuDan ? true : undefined}
                        aria-describedby={loiCuDan ? nguoiNopLoiId : undefined}
                      >
                        <SelectValue placeholder="Chọn cư dân nộp tiền" />
                      </SelectTrigger>
                      <SelectContent>
                        {prepareQuery.data.nguoiNop.map((n) => (
                          <SelectItem key={n.maCuDan} value={n.maCuDan}>
                            {nguoiNopLabel(n.maCuDan, n.hoTen)}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FieldError id={nguoiNopLoiId}>{loiCuDan}</FieldError>
                  </div>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardContent className="pt-6">
                <SectionHeader
                  title="3. Chọn các kỳ cần thu"
                  description={`Tối đa ${TOI_DA_DONG} kỳ cho một phiếu thu.`}
                  as="h2"
                />
                {loiChonDong && (
                  <div className="mb-4">
                    <Alert tone="danger" role="alert">
                      <TriangleAlert aria-hidden="true" />
                      <AlertTitle>Chưa chọn đủ thông tin</AlertTitle>
                      <AlertDescription>{loiChonDong}</AlertDescription>
                    </Alert>
                  </div>
                )}

                {thongBaoList.length === 0 ? (
                  <EmptyState
                    icon={Banknote}
                    title="Căn hộ không còn thông báo nào cần thu"
                    description="Mọi thông báo đã phát hành của căn hộ này đều đã hết dư nợ."
                  />
                ) : (
                  <div className="overflow-x-auto rounded-md border">
                    <Table>
                      <TableCaption className="sr-only">
                        Danh sách các kỳ còn nợ của căn {prepareQuery.data.maCanHo}
                      </TableCaption>
                      <TableHeader>
                        <TableRow>
                          <TableHead scope="col" className="w-12">
                            Chọn
                          </TableHead>
                          <TableHead scope="col">Kỳ</TableHead>
                          <TableHead scope="col">Mã thông báo</TableHead>
                          <TableHead scope="col">Hạn thanh toán</TableHead>
                          <TableHead scope="col">Trạng thái</TableHead>
                          <TableHead scope="col" className="text-right">
                            Dư nợ
                          </TableHead>
                          <TableHead scope="col" className="text-right">
                            Đang chờ
                          </TableHead>
                          <TableHead scope="col" className="text-right">
                            Có thể thu
                          </TableHead>
                          <TableHead scope="col" className="min-w-44 text-right">
                            Số tiền thu (đồng)
                          </TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {thongBaoList.map((tb) => {
                          const biKhoa = tb.coTheThu <= 0;
                          const daChon = Boolean(chonMap[tb.maThongBaoPhi]) && !biKhoa;
                          const loiDong = loiDongMap[tb.maThongBaoPhi];
                          const soTienId = `${baseId}-tien-${tb.maThongBaoPhi}`;
                          const soTienLoiId = `${baseId}-tien-loi-${tb.maThongBaoPhi}`;
                          const chonId = `${baseId}-chon-${tb.maThongBaoPhi}`;

                          return (
                            <TableRow key={tb.maThongBaoPhi}>
                              <TableCell>
                                <Checkbox
                                  id={chonId}
                                  checked={daChon}
                                  disabled={biKhoa}
                                  aria-label={`Chọn kỳ ${formatThangNam(tb.kyTinhPhi)}`}
                                  onCheckedChange={(checked) => xuLyChonDong(tb, checked === true)}
                                />
                              </TableCell>
                              <TableCell className="font-medium">{formatThangNam(tb.kyTinhPhi)}</TableCell>
                              <TableCell>{tb.maThongBaoPhi}</TableCell>
                              <TableCell>{formatNgay(tb.hanThanhToan)}</TableCell>
                              <TableCell>
                                <StatusBadge tone={toneTrangThaiThanhToan(tb.trangThaiThanhToan)}>
                                  {tb.trangThaiThanhToan}
                                </StatusBadge>
                              </TableCell>
                              <TableCell className="text-right">{formatTien(tb.duNoConLai)}</TableCell>
                              <TableCell className="text-right">{formatTien(tb.soDangCho)}</TableCell>
                              <TableCell className="text-right font-medium">{formatTien(tb.coTheThu)}</TableCell>
                              <TableCell className="text-right">
                                <div className="flex flex-col items-end gap-1">
                                  <Input
                                    ref={(el) => {
                                      inputRefs.current[tb.maThongBaoPhi] = el;
                                    }}
                                    id={soTienId}
                                    type="number"
                                    inputMode="numeric"
                                    min={1}
                                    step={1}
                                    disabled={biKhoa || !daChon}
                                    value={soTienMap[tb.maThongBaoPhi] ?? ""}
                                    aria-label={`Số tiền thu kỳ ${formatThangNam(tb.kyTinhPhi)}`}
                                    aria-invalid={loiDong ? true : undefined}
                                    aria-describedby={loiDong ? soTienLoiId : undefined}
                                    className="text-right"
                                    onChange={(e) => {
                                      const val = e.target.value;
                                      setSoTienMap((prev) => ({ ...prev, [tb.maThongBaoPhi]: val }));
                                      if (loiDong) {
                                        setLoiDongMap((prev) => {
                                          const next = { ...prev };
                                          delete next[tb.maThongBaoPhi];
                                          return next;
                                        });
                                      }
                                    }}
                                  />
                                  <FieldError id={soTienLoiId}>{loiDong}</FieldError>
                                </div>
                              </TableCell>
                            </TableRow>
                          );
                        })}
                      </TableBody>
                      <tfoot className="border-t bg-muted font-medium">
                        <TableRow>
                          <TableCell colSpan={8} className="font-medium">
                            Tổng tiền thu ({dongDaChon.length} kỳ)
                          </TableCell>
                          <TableCell className="text-right font-medium">{formatTien(tongTien)}</TableCell>
                        </TableRow>
                      </tfoot>
                    </Table>
                  </div>
                )}

                <div className="mt-6 flex justify-end gap-3">
                  <Button asChild variant="outline">
                    <Link href="/doi-soat">Hủy</Link>
                  </Button>
                  <Button
                    type="submit"
                    variant="primary"
                    loading={createMutation.isPending}
                    disabled={prepareQuery.data.nguoiNop.length === 0 || thongBaoList.length === 0}
                  >
                    Lưu phiếu thu
                  </Button>
                </div>
              </CardContent>
            </Card>
          </form>
        )}
      </div>
    </>
  );
}
