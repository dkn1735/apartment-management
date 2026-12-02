"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { CircleAlert } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import type { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatNgay, formatTien } from "@/lib/format";
import {
  chuyenHuongTrinhDuyet,
  layPhiCanTra,
  phiCanTraQueryKey,
  taoYeuCauThanhToan,
  type PhiCanTra,
} from "@/lib/thanh-toan-truc-tuyen";

type KhoiCanThanhToanProps = {
  enabled: boolean;
  onChuyenHuong?: (url: string) => void;
};

/**
 * Khối "Cần thanh toán" trên trang Phí của tôi (spec 0028, AC-19).
 * Ẩn hoàn toàn khi danh sách thông báo cần trả rỗng.
 */
export function KhoiCanThanhToan({ enabled, onChuyenHuong = chuyenHuongTrinhDuyet }: KhoiCanThanhToanProps) {
  const [maDangGui, setMaDangGui] = useState<string | null>(null);
  const [loiTaoYeuCau, setLoiTaoYeuCau] = useState<ApiError | null>(null);

  const query = useQuery<PhiCanTra, ApiError>({
    queryKey: phiCanTraQueryKey(),
    queryFn: layPhiCanTra,
    enabled,
  });

  const taoYeuCauMutation = useMutation({
    mutationFn: (maThongBaoPhi: string) => taoYeuCauThanhToan(maThongBaoPhi),
    onMutate: (maThongBaoPhi) => {
      setMaDangGui(maThongBaoPhi);
      setLoiTaoYeuCau(null);
    },
    onSuccess: (res) => {
      onChuyenHuong(res.urlThanhToan);
    },
    onError: (err) => {
      setMaDangGui(null);
      setLoiTaoYeuCau(err as ApiError);
    },
  });

  if (!enabled) return null;

  if (query.isPending) {
    return (
      <Card aria-busy="true">
        <CardContent className="flex flex-col gap-3 pt-6">
          <span className="sr-only">Đang tải danh sách phí cần thanh toán</span>
          <Skeleton className="h-6 w-48" />
          <Skeleton className="h-24 w-full" />
        </CardContent>
      </Card>
    );
  }

  if (query.isError) {
    return (
      <Card>
        <QueryErrorState
          title="Không tải được danh sách phí cần thanh toán"
          error={query.error}
          onRetry={query.refetch}
        />
      </Card>
    );
  }

  const data = query.data;
  if (!data || data.thongBao.length === 0) {
    return null;
  }

  const dangGuiBatKy = taoYeuCauMutation.isPending;

  return (
    <Card>
      <CardContent className="flex flex-col gap-4 pt-6">
        <SectionHeader
          title="Cần thanh toán"
          as="h2"
          description={`Tổng dư nợ cần thanh toán: ${formatTien(data.tongDuNo)}.`}
        />

        {loiTaoYeuCau && (
          <Alert tone="danger" role="alert">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Không thể khởi tạo thanh toán</AlertTitle>
            <AlertDescription>{messageFor(loiTaoYeuCau)}</AlertDescription>
          </Alert>
        )}

        <div className="overflow-x-auto rounded-md border">
          <Table>
            <TableCaption className="sr-only">Danh sách các kỳ phí cần thanh toán</TableCaption>
            <TableHeader>
              <TableRow>
                <TableHead scope="col">Căn hộ</TableHead>
                <TableHead scope="col">Kỳ</TableHead>
                <TableHead scope="col" className="text-right">
                  Dư nợ
                </TableHead>
                <TableHead scope="col">Hạn thanh toán</TableHead>
                <TableHead scope="col" className="text-right">
                  Thanh toán
                </TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {data.thongBao.map((tb) => {
                const coYeuCauMo = Boolean(tb.yeuCauDangMo);
                const dangGuiDongNay = dangGuiBatKy && maDangGui === tb.maThongBaoPhi;

                return (
                  <TableRow key={tb.maThongBaoPhi}>
                    <TableCell className="font-medium">
                      <Link
                        href={`/phi-cua-toi/${encodeURIComponent(tb.maThongBaoPhi)}`}
                        className="text-primary underline underline-offset-4 hover:text-primary-hover"
                      >
                        {tb.maCanHo}
                      </Link>
                    </TableCell>
                    <TableCell>{formatThangNam(tb.kyTinhPhi)}</TableCell>
                    <TableCell className="text-right font-medium">{formatTien(tb.duNoConLai)}</TableCell>
                    <TableCell>{formatNgay(tb.hanThanhToan)}</TableCell>
                    <TableCell className="text-right">
                      {coYeuCauMo ? (
                        <Button
                          type="button"
                          variant="primary"
                          size="sm"
                          loading={dangGuiDongNay}
                          disabled={dangGuiBatKy && !dangGuiDongNay}
                          onClick={() => taoYeuCauMutation.mutate(tb.maThongBaoPhi)}
                        >
                          Tiếp tục thanh toán
                        </Button>
                      ) : tb.coTheTra > 0 ? (
                        <Button
                          type="button"
                          variant="primary"
                          size="sm"
                          loading={dangGuiDongNay}
                          disabled={dangGuiBatKy && !dangGuiDongNay}
                          onClick={() => taoYeuCauMutation.mutate(tb.maThongBaoPhi)}
                        >
                          Thanh toán {formatTien(tb.coTheTra)}
                        </Button>
                      ) : (
                        <span className="type-ui text-muted-foreground">Đang chờ xác minh</span>
                      )}
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </div>
      </CardContent>
    </Card>
  );
}
