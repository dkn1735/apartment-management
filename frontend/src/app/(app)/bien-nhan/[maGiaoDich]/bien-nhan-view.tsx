"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, CircleAlert, Printer } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { Brand } from "@/components/layout/brand";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { formatThangNam } from "@/lib/bieu-phi";
import { EMPTY_VALUE, formatNgayGio, formatTien } from "@/lib/format";
import { bienNhanQueryKey, layBienNhan, type BienNhan } from "@/lib/thanh-toan-truc-tuyen";
import { toneTrangThaiGiaoDich } from "@/lib/thong-bao-phi";

function tenVaMa(ten: string | null | undefined, ma: string | null | undefined): string {
  if (ten && ma) return `${ten} (${ma})`;
  return ten ?? ma ?? EMPTY_VALUE;
}

/** Màn hình biên nhận điện tử in được (spec 0028, AC-22). */
export function BienNhanView() {
  const params = useParams<{ maGiaoDich: string }>();
  const maGiaoDich = decodeURIComponent(params.maGiaoDich ?? "");
  const hoSo = useHoSo();
  const laKeToan = hoSo.data?.vaiTro?.includes("KE_TOAN") ?? false;
  const duongDanQuayLai = laKeToan ? "/doi-soat" : "/phi-cua-toi";
  const nhanQuayLai = laKeToan ? "Quay lại đối soát" : "Quay lại Phí của tôi";

  const query = useQuery<BienNhan, ApiError>({
    queryKey: bienNhanQueryKey(maGiaoDich),
    queryFn: () => layBienNhan(maGiaoDich),
    enabled: maGiaoDich.length > 0,
  });

  if (query.isPending && !query.data) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải biên nhận</span>
        <Skeleton className="h-10 w-64" />
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-32 w-full" />
            <Skeleton className="h-24 w-full" />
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
          title="Không tìm thấy biên nhận"
          description={`Không tìm thấy biên nhận cho giao dịch "${maGiaoDich}".`}
          actions={
            <Button asChild variant="outline">
              <Link href={duongDanQuayLai}>{nhanQuayLai}</Link>
            </Button>
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được biên nhận" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  if (!query.data) return null;

  const bn = query.data;
  const nd = bn.noiDung;
  const daHuy = bn.trangThaiGiaoDich === "Đã hủy";

  return (
    <>
      <div className="mb-4 print:hidden">
        <Link
          href={duongDanQuayLai}
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          {nhanQuayLai}
        </Link>
      </div>

      <div className="print:hidden">
        <PageHeader
          title={`Biên nhận ${bn.maBienNhan}`}
          description={`Giao dịch ${nd.maGiaoDich} · Cấp lúc ${formatNgayGio(bn.ngayCap)}`}
          actions={
            <Button type="button" variant="primary" onClick={() => window.print()}>
              <Printer aria-hidden="true" className="size-4" />
              In biên nhận
            </Button>
          }
        />
      </div>

      <div className="flex flex-col gap-4">
        {daHuy && (
          <Alert tone="danger">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Giao dịch đã bị hủy</AlertTitle>
            <AlertDescription>
              Giao dịch gắn với biên nhận này đã bị hủy sau khi gạch nợ. Biên nhận chỉ còn giá trị đối chiếu lịch sử.
            </AlertDescription>
          </Alert>
        )}

        {!bn.hopLe && (
          <Alert tone="danger">
            <CircleAlert aria-hidden="true" />
            <AlertTitle>Biên nhận không khớp mã kiểm tra</AlertTitle>
            <AlertDescription>
              Dữ liệu biên nhận không khớp với chữ ký điện tử đã lưu. Vui lòng liên hệ ban quản lý hoặc kế toán để kiểm
              tra lại.
            </AlertDescription>
          </Alert>
        )}

        <Card className="print:border-none">
          <CardContent className="flex flex-col gap-6 pt-6">
            <div className="hidden items-start justify-between border-b pb-4 print:flex">
              <Brand />
              <div className="text-right">
                <p className="type-section-title">BIÊN NHẬN THANH TOÁN ĐIỆN TỬ</p>
                <p className="type-ui">Mã biên nhận: {bn.maBienNhan}</p>
                <p className="type-caption text-muted-foreground">Ngày cấp: {formatNgayGio(bn.ngayCap)}</p>
              </div>
            </div>

            <div>
              <SectionHeader title="Thông tin biên nhận" as="h2" />
              <KeyValueList
                variant="striped"
                items={[
                  { label: "Mã biên nhận", value: bn.maBienNhan },
                  { label: "Mã giao dịch", value: nd.maGiaoDich },
                  {
                    label: "Trạng thái giao dịch",
                    value: (
                      <StatusBadge tone={toneTrangThaiGiaoDich(bn.trangThaiGiaoDich)}>
                        {bn.trangThaiGiaoDich}
                      </StatusBadge>
                    ),
                  },
                  { label: "Ngày cấp", value: formatNgayGio(bn.ngayCap) },
                  { label: "Phương thức", value: nd.phuongThuc },
                  { label: "Tham chiếu", value: nd.thamChieu },
                  { label: "Căn hộ", value: nd.maCanHo ?? EMPTY_VALUE },
                  { label: "Tòa nhà", value: nd.maToaNha ?? EMPTY_VALUE },
                  { label: "Mã thông báo phí", value: nd.maThongBaoPhi ?? EMPTY_VALUE },
                  { label: "Kỳ tính phí", value: nd.kyTinhPhi ? formatThangNam(nd.kyTinhPhi) : EMPTY_VALUE },
                  { label: "Người nộp", value: tenVaMa(nd.hoTenNguoiNop, nd.maCuDan) },
                  { label: "Số tiền thanh toán", value: formatTien(nd.soTien) },
                  { label: "Đã thu sau xác nhận", value: formatTien(nd.soTienDaThuSau) },
                  { label: "Dư nợ còn lại sau xác nhận", value: formatTien(nd.duNoConLaiSau) },
                  { label: "Kế toán xác nhận", value: tenVaMa(nd.hoTenKeToanXacNhan, nd.maKeToanXacNhan) },
                ]}
              />
            </div>

            <div className="flex flex-col gap-2 rounded-md border bg-muted p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="type-ui font-medium">Xác thực điện tử</span>
                {bn.hopLe ? (
                  <StatusBadge tone="success">Hợp lệ</StatusBadge>
                ) : (
                  <StatusBadge tone="danger">Biên nhận không khớp mã kiểm tra</StatusBadge>
                )}
              </div>
              <p className="font-mono type-caption break-all text-muted-foreground">Mã kiểm tra: {bn.maKiemTra}</p>
            </div>
          </CardContent>
        </Card>
      </div>
    </>
  );
}
