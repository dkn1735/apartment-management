"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Printer } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { Brand } from "@/components/layout/brand";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import type { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import { layPhieuThu, phieuThuQueryKey, type PhieuThu } from "@/lib/doi-soat";
import { EMPTY_VALUE, formatNgayGio, formatTien } from "@/lib/format";
import { toneKetQuaDoiSoat, toneTrangThaiGiaoDich } from "@/lib/thong-bao-phi";

function tenVaMa(ten: string | null | undefined, ma: string): string {
  return ten ? `${ten} (${ma})` : ma;
}

/** Màn hình chi tiết phiếu thu in được (spec 0027, AC-23). */
export function PhieuThuView() {
  const params = useParams<{ soPhieu: string }>();
  const soPhieu = decodeURIComponent(params.soPhieu ?? "");

  const query = useQuery<PhieuThu, ApiError>({
    queryKey: phieuThuQueryKey(soPhieu),
    queryFn: () => layPhieuThu(soPhieu),
    enabled: soPhieu.length > 0,
  });

  if (query.isPending && !query.data) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải phiếu thu</span>
        <Skeleton className="h-10 w-64" />
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-32 w-full" />
            <Skeleton className="h-44 w-full" />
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
          title="Không tìm thấy phiếu thu"
          description={`Không tìm thấy phiếu thu có số "${soPhieu}".`}
          actions={
            <Button asChild variant="outline">
              <Link href="/doi-soat">Quay lại đối soát</Link>
            </Button>
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được phiếu thu" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  if (!query.data) return null;

  const phieu = query.data;

  return (
    <>
      <div className="mb-4 print:hidden">
        <Link
          href="/doi-soat"
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại đối soát
        </Link>
      </div>

      <div className="print:hidden">
        <PageHeader
          title={`Phiếu thu ${phieu.soPhieu}`}
          description={`Căn hộ ${phieu.maCanHo} · Tòa ${phieu.maToaNha} · Thu lúc ${formatNgayGio(phieu.thuLuc)}`}
          actions={
            <Button type="button" variant="primary" onClick={() => window.print()}>
              <Printer aria-hidden="true" className="size-4" />
              In phiếu
            </Button>
          }
        />
      </div>

      <Card className="print:border-none">
        <CardContent className="flex flex-col gap-6 pt-6">
          <div className="hidden items-start justify-between border-b pb-4 print:flex">
            <Brand />
            <div className="text-right">
              <p className="type-section-title">PHIẾU THU TIỀN MẶT</p>
              <p className="type-ui">Số phiếu: {phieu.soPhieu}</p>
              <p className="type-caption text-muted-foreground">Ngày thu: {formatNgayGio(phieu.thuLuc)}</p>
            </div>
          </div>

          <div>
            <SectionHeader title="Thông tin phiếu thu" as="h2" />
            <KeyValueList
              variant="striped"
              items={[
                { label: "Số phiếu", value: phieu.soPhieu },
                { label: "Căn hộ", value: phieu.maCanHo },
                { label: "Tòa nhà", value: phieu.maToaNha },
                { label: "Người nộp", value: tenVaMa(phieu.hoTenNguoiNop, phieu.maCuDan) },
                { label: "Kế toán thu", value: tenVaMa(phieu.hoTenKeToanThu, phieu.maKeToanThu) },
                { label: "Thời gian thu", value: formatNgayGio(phieu.thuLuc) },
                { label: "Tổng tiền hợp lệ", value: formatTien(phieu.tongTien) },
              ]}
            />
          </div>

          <div>
            <SectionHeader title="Chi tiết các khoản thu" as="h2" />
            <div className="overflow-x-auto rounded-md border">
              <Table>
                <TableCaption className="sr-only">Chi tiết các dòng của phiếu thu {phieu.soPhieu}</TableCaption>
                <TableHeader>
                  <TableRow>
                    <TableHead scope="col">Mã giao dịch</TableHead>
                    <TableHead scope="col">Mã thông báo</TableHead>
                    <TableHead scope="col">Kỳ</TableHead>
                    <TableHead scope="col" className="text-right">
                      Số tiền
                    </TableHead>
                    <TableHead scope="col">Trạng thái</TableHead>
                    <TableHead scope="col">Đối soát</TableHead>
                    <TableHead scope="col">Lý do hủy</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {phieu.dong.map((dong) => (
                    <TableRow key={dong.maGiaoDich}>
                      <TableCell className="font-medium">{dong.maGiaoDich}</TableCell>
                      <TableCell>
                        <Link
                          href={`/thong-bao-phi/${encodeURIComponent(dong.maThongBaoPhi)}`}
                          className="text-primary underline underline-offset-4 hover:text-primary-hover print:text-foreground print:no-underline"
                        >
                          {dong.maThongBaoPhi}
                        </Link>
                      </TableCell>
                      <TableCell>{formatThangNam(dong.kyTinhPhi)}</TableCell>
                      <TableCell className="text-right font-medium">{formatTien(dong.soTien)}</TableCell>
                      <TableCell>
                        <StatusBadge tone={toneTrangThaiGiaoDich(dong.trangThaiGiaoDich)}>
                          {dong.trangThaiGiaoDich}
                        </StatusBadge>
                      </TableCell>
                      <TableCell>
                        <StatusBadge tone={toneKetQuaDoiSoat(dong.ketQuaDoiSoat)}>{dong.ketQuaDoiSoat}</StatusBadge>
                      </TableCell>
                      <TableCell>{dong.lyDoHuy ?? EMPTY_VALUE}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
                <tfoot className="border-t bg-muted font-medium">
                  <TableRow>
                    <TableCell colSpan={3} className="font-medium">
                      Tổng tiền phiếu thu
                    </TableCell>
                    <TableCell className="text-right font-medium">{formatTien(phieu.tongTien)}</TableCell>
                    <TableCell colSpan={3} />
                  </TableRow>
                </tfoot>
              </Table>
            </div>
          </div>

          <div className="hidden grid-cols-2 gap-8 pt-6 text-center print:grid">
            <div>
              <p className="font-medium">Người nộp tiền</p>
              <p className="type-caption text-muted-foreground">(Ký và ghi rõ họ tên)</p>
              <p className="mt-16">{phieu.hoTenNguoiNop ?? EMPTY_VALUE}</p>
            </div>
            <div>
              <p className="font-medium">Kế toán thu</p>
              <p className="type-caption text-muted-foreground">(Ký và ghi rõ họ tên)</p>
              <p className="mt-16">{phieu.hoTenKeToanThu ?? EMPTY_VALUE}</p>
            </div>
          </div>
        </CardContent>
      </Card>
    </>
  );
}
