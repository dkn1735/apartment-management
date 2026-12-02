"use client";

import { ArrowLeft, CircleAlert, CircleCheck, Clock, Info, RefreshCw, XCircle } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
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
import { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import { EMPTY_VALUE, formatNgayGio, formatTien } from "@/lib/format";
import { layTrangThaiYeuCau, type TrangThaiYeuCau } from "@/lib/thanh-toan-truc-tuyen";

export const MAX_LAN_HOI = 15;
export const KHOANG_HOI_MS = 2000;

function laTrangThaiCuoi(trangThai: string): boolean {
  return trangThai === "Đã thanh toán" || trangThai === "Thất bại";
}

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

/**
 * Trang kết quả thanh toán (spec 0028, AC-20).
 * Chỉ đọc `vnp_TxnRef` trên URL, hỏi lại AC-11 mỗi 2 giây tối đa 15 lần, không bao giờ dựa vào `vnp_ResponseCode`.
 */
export function KetQuaThanhToanView() {
  const searchParams = useSearchParams();
  const vnpTxnRef = searchParams.get("vnp_TxnRef")?.trim() ?? "";

  if (!vnpTxnRef) {
    return (
      <ErrorState
        headingLevel="h1"
        title="Không tìm thấy yêu cầu thanh toán"
        description="Thiếu mã tham chiếu giao dịch trên địa chỉ trang."
        actions={
          <Button asChild variant="outline">
            <Link href="/phi-cua-toi">Quay lại Phí của tôi</Link>
          </Button>
        }
      />
    );
  }

  return <KetQuaThanhToanNoiDung key={vnpTxnRef} vnpTxnRef={vnpTxnRef} />;
}

function KetQuaThanhToanNoiDung({ vnpTxnRef }: { vnpTxnRef: string }) {
  const [dotHoi, setDotHoi] = useState(0);
  const [data, setData] = useState<TrangThaiYeuCau | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [dangHoi, setDangHoi] = useState<boolean>(true);
  const [daHetLuot, setDaHetLuot] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    async function hoiLan(lan: number) {
      try {
        const res = await layTrangThaiYeuCau(vnpTxnRef);
        if (cancelled) return;
        setData(res);
        setError(null);

        if (laTrangThaiCuoi(res.trangThai)) {
          setDangHoi(false);
          setDaHetLuot(false);
          return;
        }

        if (lan >= MAX_LAN_HOI) {
          setDangHoi(false);
          setDaHetLuot(true);
          return;
        }

        timer = setTimeout(() => {
          if (!cancelled) {
            void hoiLan(lan + 1);
          }
        }, KHOANG_HOI_MS);
      } catch (err) {
        if (cancelled) return;
        const apiErr =
          err instanceof ApiError
            ? err
            : new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "Không kiểm tra được trạng thái" });
        setError(apiErr);
        setDangHoi(false);
      }
    }

    void hoiLan(1);

    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, [vnpTxnRef, dotHoi]);

  function thuLai() {
    setError(null);
    setDangHoi(true);
    setDaHetLuot(false);
    setDotHoi((d) => d + 1);
  }

  if (error && (error.status === 404 || error.errorCode === "NOT_FOUND")) {
    return (
      <ErrorState
        headingLevel="h1"
        title="Không tìm thấy yêu cầu thanh toán"
        description={`Yêu cầu thanh toán "${vnpTxnRef}" không tồn tại hoặc không thuộc căn hộ của bạn.`}
        actions={
          <Button asChild variant="outline">
            <Link href="/phi-cua-toi">Quay lại Phí của tôi</Link>
          </Button>
        }
      />
    );
  }

  if (error && !data) {
    return (
      <div className="flex flex-col gap-6">
        <PageHeader title="Kết quả thanh toán" description={`Mã yêu cầu ${vnpTxnRef}.`} />
        <Card>
          <QueryErrorState title="Không kiểm tra được kết quả thanh toán" error={error} onRetry={thuLai} />
        </Card>
        <div>
          <Button asChild variant="outline">
            <Link href="/phi-cua-toi">Quay lại Phí của tôi</Link>
          </Button>
        </div>
      </div>
    );
  }

  if (!data && dangHoi) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <PageHeader title="Kết quả thanh toán" description={`Đang kiểm tra yêu cầu ${vnpTxnRef}.`} />
        <div role="status" aria-live="polite">
          <Alert tone="info">
            <Info aria-hidden="true" />
            <AlertTitle>Đang kiểm tra kết quả thanh toán...</AlertTitle>
            <AlertDescription>Hệ thống đang chờ xác nhận từ cổng thanh toán.</AlertDescription>
          </Alert>
        </div>
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-48" />
            <Skeleton className="h-32 w-full" />
          </CardContent>
        </Card>
      </div>
    );
  }

  function renderThongBaoTrangThai() {
    if (error) {
      return (
        <Alert tone="danger" role="alert">
          <CircleAlert aria-hidden="true" />
          <AlertTitle>Không kiểm tra được kết quả thanh toán</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>Đã xảy ra lỗi khi hỏi trạng thái yêu cầu. Vui lòng thử lại.</span>
            <div>
              <Button type="button" variant="outline" size="sm" onClick={thuLai}>
                <RefreshCw aria-hidden="true" className="size-4" />
                Thử lại
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      );
    }

    if (!data) return null;

    if (data.trangThai === "Đã thanh toán") {
      if (data.trangThaiGiaoDich === "Thành công") {
        return (
          <Alert tone="success">
            <CircleCheck aria-hidden="true" />
            <AlertTitle>Thanh toán đã được xác nhận</AlertTitle>
            <AlertDescription className="flex flex-wrap items-center gap-3">
              <span>Khoản thanh toán đã được kế toán xác nhận và gạch nợ.</span>
              {data.maGiaoDich && data.coBienNhan && (
                <Link
                  href={`/bien-nhan/${encodeURIComponent(data.maGiaoDich)}`}
                  className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
                >
                  Xem biên nhận
                </Link>
              )}
            </AlertDescription>
          </Alert>
        );
      }

      if (data.trangThaiGiaoDich === "Đã hủy") {
        return (
          <Alert tone="warning">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Khoản thanh toán đã bị hủy, kế toán sẽ liên hệ hoàn tiền</AlertTitle>
            <AlertDescription>Vui lòng liên hệ bộ phận kế toán hoặc ban quản lý nếu cần hỗ trợ thêm.</AlertDescription>
          </Alert>
        );
      }

      return (
        <Alert tone="info">
          <Clock aria-hidden="true" />
          <AlertTitle>Đã nhận tiền, đang chờ kế toán xác minh</AlertTitle>
          <AlertDescription>
            Cổng thanh toán đã ghi nhận giao dịch. Biên nhận sẽ được cấp sau khi kế toán đối soát và xác nhận.
          </AlertDescription>
        </Alert>
      );
    }

    if (data.trangThai === "Thất bại") {
      return (
        <Alert tone="danger">
          <XCircle aria-hidden="true" />
          <AlertTitle>Thanh toán không thành công</AlertTitle>
          <AlertDescription>
            Giao dịch qua cổng thanh toán không thành công. Bạn có thể quay lại Phí của tôi để thực hiện lại.
          </AlertDescription>
        </Alert>
      );
    }

    if (daHetLuot) {
      const thongDiep =
        data.trangThai === "Hết hạn"
          ? "Yêu cầu đã hết hạn. Nếu tài khoản đã bị trừ tiền, kế toán sẽ xác minh, vui lòng kiểm tra lại sau"
          : "Chưa nhận được kết quả từ cổng, vui lòng kiểm tra lại sau";

      return (
        <Alert tone="warning">
          <Clock aria-hidden="true" />
          <AlertTitle>{thongDiep}</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>Bạn có thể bấm Thử lại hoặc kiểm tra lại sau tại trang Phí của tôi.</span>
            <div>
              <Button type="button" variant="outline" size="sm" onClick={thuLai}>
                <RefreshCw aria-hidden="true" className="size-4" />
                Thử lại
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      );
    }

    return (
      <Alert tone="info">
        <Info aria-hidden="true" />
        <AlertTitle>Đang kiểm tra kết quả thanh toán...</AlertTitle>
        <AlertDescription>Hệ thống đang chờ phản hồi xác nhận từ cổng thanh toán.</AlertDescription>
      </Alert>
    );
  }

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

      <PageHeader title="Kết quả thanh toán" description={`Thông tin yêu cầu thanh toán ${vnpTxnRef}.`} />

      <div className="flex flex-col gap-6">
        <div role="status" aria-live="polite">
          {renderThongBaoTrangThai()}
        </div>

        {data && (
          <Card>
            <CardContent className="pt-6">
              <SectionHeader title="Chi tiết yêu cầu thanh toán" as="h2" />
              <KeyValueList
                variant="striped"
                items={[
                  { label: "Mã yêu cầu", value: data.maYeuCau },
                  {
                    label: "Mã thông báo phí",
                    value: (
                      <Link
                        href={`/phi-cua-toi/${encodeURIComponent(data.maThongBaoPhi)}`}
                        className="text-primary underline underline-offset-4 hover:text-primary-hover"
                      >
                        {data.maThongBaoPhi}
                      </Link>
                    ),
                  },
                  { label: "Căn hộ", value: data.maCanHo },
                  { label: "Kỳ tính phí", value: formatThangNam(data.kyTinhPhi) },
                  { label: "Số tiền", value: formatTien(data.soTien) },
                  { label: "Thời gian tạo", value: formatNgayGio(data.taoLuc) },
                  { label: "Hạn thanh toán", value: formatNgayGio(data.hetHanLuc) },
                  {
                    label: "Trạng thái yêu cầu",
                    value: <StatusBadge tone={toneTrangThaiYeuCau(data.trangThai)}>{data.trangThai}</StatusBadge>,
                  },
                  { label: "Mã giao dịch", value: data.maGiaoDich ?? EMPTY_VALUE },
                  { label: "Trạng thái giao dịch", value: data.trangThaiGiaoDich ?? EMPTY_VALUE },
                ]}
              />
            </CardContent>
          </Card>
        )}
      </div>
    </>
  );
}
