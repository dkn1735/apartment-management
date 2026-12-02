"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { ArrowLeft, CircleAlert, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatNgayGio, formatTien } from "@/lib/format";
import {
  chuyenHuongTrinhDuyet,
  layTrangThaiYeuCau,
  moPhongGiaLap,
  trangThaiYeuCauQueryKey,
  type TrangThaiYeuCau,
} from "@/lib/thanh-toan-truc-tuyen";

type GiaLapViewProps = {
  onChuyenHuong?: (url: string) => void;
};

function toneTrangThaiYeuCau(trangThai: string) {
  switch (trangThai) {
    case "Đã thanh toán":
      return "success" as const;
    case "Thất bại":
      return "danger" as const;
    case "Hết hạn":
      return "neutral" as const;
    default:
      return "warning" as const;
  }
}

/** Màn hình cổng thanh toán giả lập (spec 0028, AC-21). */
export function GiaLapView({ onChuyenHuong = chuyenHuongTrinhDuyet }: GiaLapViewProps) {
  const searchParams = useSearchParams();
  const maYeuCau = searchParams.get("maYeuCau")?.trim() ?? "";

  const [ketQuaDangGui, setKetQuaDangGui] = useState<"THANH_CONG" | "THAT_BAI" | null>(null);
  const [loiMoPhong, setLoiMoPhong] = useState<ApiError | null>(null);

  const query = useQuery<TrangThaiYeuCau, ApiError>({
    queryKey: trangThaiYeuCauQueryKey(maYeuCau),
    queryFn: () => layTrangThaiYeuCau(maYeuCau),
    enabled: maYeuCau.length > 0,
  });

  const giaLapMutation = useMutation({
    mutationFn: (ketQua: "THANH_CONG" | "THAT_BAI") => moPhongGiaLap(maYeuCau, ketQua),
    onMutate: (ketQua) => {
      setKetQuaDangGui(ketQua);
      setLoiMoPhong(null);
    },
    onSuccess: (res) => {
      onChuyenHuong(res.urlQuayVe);
    },
    onError: (err) => {
      setKetQuaDangGui(null);
      setLoiMoPhong(err as ApiError);
    },
  });

  if (!maYeuCau) {
    return (
      <ErrorState
        headingLevel="h1"
        title="Không tìm thấy yêu cầu thanh toán"
        description="Thiếu mã yêu cầu thanh toán trên địa chỉ trang."
        actions={
          <Button asChild variant="outline">
            <Link href="/phi-cua-toi">Quay lại Phí của tôi</Link>
          </Button>
        }
      />
    );
  }

  if (query.isPending && !query.data) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải thông tin yêu cầu thanh toán</span>
        <Skeleton className="h-10 w-72" />
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-32 w-full" />
          </CardContent>
        </Card>
      </div>
    );
  }

  if (query.isError) {
    if (query.error.status === 404 || query.error.errorCode === "NOT_FOUND") {
      return (
        <ErrorState
          headingLevel="h1"
          title="Không tìm thấy yêu cầu thanh toán"
          description="Yêu cầu thanh toán không tồn tại hoặc không thuộc căn hộ của bạn."
          actions={
            <Button asChild variant="outline">
              <Link href="/phi-cua-toi">Quay lại Phí của tôi</Link>
            </Button>
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được yêu cầu thanh toán" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  if (!query.data) return null;

  const yc = query.data;
  const dangGui = giaLapMutation.isPending;

  return (
    <>
      <div className="mb-4">
        <Link
          href="/phi-cua-toi"
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại Phí của tôi
        </Link>
      </div>

      <PageHeader
        title="Cổng thanh toán giả lập"
        description={`Mô phỏng kết quả giao dịch cho yêu cầu ${yc.maYeuCau}.`}
      />

      <div className="flex flex-col gap-6">
        <Alert tone="warning">
          <TriangleAlert aria-hidden="true" />
          <AlertTitle>Cổng thanh toán giả lập (không trừ tiền thật)</AlertTitle>
          <AlertDescription>
            Đây là môi trường thử nghiệm. Chọn một kết quả bên dưới để gửi thông báo IPN giả lập về hệ thống.
          </AlertDescription>
        </Alert>

        {loiMoPhong && (
          <Alert tone="danger" role="alert">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Không thể mô phỏng kết quả thanh toán</AlertTitle>
            <AlertDescription>{messageFor(loiMoPhong)}</AlertDescription>
          </Alert>
        )}

        <Card>
          <CardContent className="flex flex-col gap-6 pt-6">
            <div>
              <SectionHeader title="Thông tin yêu cầu thanh toán" as="h2" />
              <KeyValueList
                variant="striped"
                items={[
                  { label: "Mã yêu cầu", value: yc.maYeuCau },
                  { label: "Căn hộ", value: yc.maCanHo },
                  { label: "Kỳ tính phí", value: formatThangNam(yc.kyTinhPhi) },
                  { label: "Số tiền", value: formatTien(yc.soTien) },
                  { label: "Hạn thanh toán", value: formatNgayGio(yc.hetHanLuc) },
                  {
                    label: "Trạng thái hiện tại",
                    value: <StatusBadge tone={toneTrangThaiYeuCau(yc.trangThai)}>{yc.trangThai}</StatusBadge>,
                  },
                ]}
              />
            </div>

            <div className="flex flex-wrap items-center gap-3">
              <Button
                type="button"
                variant="primary"
                loading={dangGui && ketQuaDangGui === "THANH_CONG"}
                disabled={dangGui && ketQuaDangGui !== "THANH_CONG"}
                onClick={() => giaLapMutation.mutate("THANH_CONG")}
              >
                Thanh toán thành công
              </Button>
              <Button
                type="button"
                variant="destructive"
                loading={dangGui && ketQuaDangGui === "THAT_BAI"}
                disabled={dangGui && ketQuaDangGui !== "THAT_BAI"}
                onClick={() => giaLapMutation.mutate("THAT_BAI")}
              >
                Thanh toán thất bại
              </Button>
            </div>
          </CardContent>
        </Card>
      </div>
    </>
  );
}
