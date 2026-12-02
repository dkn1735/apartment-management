"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Gauge, Info } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import type { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import { EMPTY_VALUE, formatNgay, formatNgayGio, formatSo, formatTien } from "@/lib/format";
import {
  chiTietThongBaoPhiQueryKey,
  layChiTietThongBaoPhi,
  NHAN_NGUON_DOAN,
  toneTrangThaiPhatHanh,
  toneTrangThaiThanhToan,
  type ThongBaoPhiChiTiet,
} from "@/lib/thong-bao-phi";

/**
 * Màn hình chi tiết một thông báo phí `/thong-bao-phi/[maThongBaoPhi]` (spec 0024, AC-16, AC-23).
 */
export function ChiTietThongBaoPhiView() {
  const params = useParams<{ maThongBaoPhi: string }>();
  const maThongBaoPhi = decodeURIComponent(params.maThongBaoPhi ?? "");

  const query = useQuery<ThongBaoPhiChiTiet, ApiError>({
    queryKey: chiTietThongBaoPhiQueryKey(maThongBaoPhi),
    queryFn: () => layChiTietThongBaoPhi(maThongBaoPhi),
    enabled: maThongBaoPhi.length > 0,
  });

  if (query.isPending && !query.data) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải chi tiết thông báo phí</span>
        <Skeleton className="h-10 w-72" />
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-48" />
            <Skeleton className="h-32 w-full" />
          </CardContent>
        </Card>
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-48" />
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
          title="Không tìm thấy thông báo phí"
          description="Thông báo phí không tồn tại hoặc nằm ngoài phạm vi tòa nhà bạn phụ trách."
          actions={
            <Button asChild variant="outline">
              <Link href="/thong-bao-phi">Quay lại danh sách</Link>
            </Button>
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được chi tiết thông báo phí" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  if (!query.data) return null;

  const data = query.data;
  const kyHienThi = formatThangNam(data.kyTinhPhi);

  return (
    <>
      <div className="mb-4">
        <Link
          href={`/thong-bao-phi?ky=${encodeURIComponent(data.kyTinhPhi)}`}
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại kỳ {kyHienThi}
        </Link>
      </div>

      <PageHeader
        title={`Thông báo phí ${data.maThongBaoPhi}`}
        description={`Căn hộ ${data.maCanHo} · Tòa ${data.maToaNha} · Kỳ ${kyHienThi}`}
      />

      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Thông tin chung" as="h2" />
            <KeyValueList
              variant="striped"
              items={[
                { label: "Căn hộ", value: data.maCanHo },
                { label: "Tòa nhà", value: data.maToaNha },
                { label: "Kỳ tính phí", value: kyHienThi },
                { label: "Hạn thanh toán", value: formatNgay(data.hanThanhToan) },
                {
                  label: "Trạng thái phát hành",
                  value: (
                    <StatusBadge tone={toneTrangThaiPhatHanh(data.trangThaiPhatHanh)}>
                      {data.trangThaiPhatHanh}
                    </StatusBadge>
                  ),
                },
                {
                  label: "Trạng thái thanh toán",
                  value: (
                    <StatusBadge tone={toneTrangThaiThanhToan(data.trangThaiThanhToan)}>
                      {data.trangThaiThanhToan}
                    </StatusBadge>
                  ),
                },
                { label: "Người tính", value: data.hoTenKeToan ?? EMPTY_VALUE },
                { label: "Lúc tính", value: formatNgayGio(data.tinhLuc) },
              ]}
            />
          </CardContent>
        </Card>

        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Chi tiết các khoản phí" as="h2" />
            <div className="overflow-x-auto rounded-md border">
              <Table>
                <TableCaption className="sr-only">Chi tiết các khoản phí của {data.maThongBaoPhi}</TableCaption>
                <TableHeader>
                  <TableRow>
                    <TableHead scope="col">Khoản</TableHead>
                    <TableHead scope="col" className="text-right">
                      Số lượng
                    </TableHead>
                    <TableHead scope="col" className="text-right">
                      Đơn giá
                    </TableHead>
                    <TableHead scope="col" className="text-right">
                      Thành tiền
                    </TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {data.dong.map((dong) => (
                    <TableRow key={dong.thuTu}>
                      <TableCell>
                        <div className="flex flex-col gap-1">
                          <span className="font-medium">{dong.tenKhoanMuc}</span>
                          {dong.ghiChu && (
                            <p className="flex items-start gap-1.5 type-caption text-muted-foreground">
                              <Info aria-hidden="true" className="mt-0.5 size-3.5 shrink-0" />
                              <span>{dong.ghiChu}</span>
                            </p>
                          )}
                        </div>
                      </TableCell>
                      <TableCell className="text-right">
                        {formatSo(dong.soLuong)} {dong.donViTinh}
                      </TableCell>
                      <TableCell className="text-right">{formatTien(dong.donGia)}</TableCell>
                      <TableCell className="text-right font-medium">{formatTien(dong.thanhTien)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
                <tfoot className="border-t bg-muted font-medium">
                  <TableRow>
                    <TableCell colSpan={3} className="font-medium">
                      Tổng cộng
                    </TableCell>
                    <TableCell className="text-right font-medium">{formatTien(data.tongTienPhaiThu)}</TableCell>
                  </TableRow>
                </tfoot>
              </Table>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Đoạn tiêu thụ đã tính" as="h2" />
            {data.doan.length === 0 ? (
              <EmptyState
                icon={Gauge}
                title="Không có đoạn tiêu thụ điện, nước"
                description="Thông báo phí kỳ này không phát sinh đoạn chỉ số điện hoặc nước nào."
              />
            ) : (
              <div className="overflow-x-auto rounded-md border">
                <Table>
                  <TableCaption className="sr-only">Đoạn tiêu thụ đã tính của {data.maThongBaoPhi}</TableCaption>
                  <TableHeader>
                    <TableRow>
                      <TableHead scope="col">Mã đồng hồ</TableHead>
                      <TableHead scope="col">Loại đồng hồ</TableHead>
                      <TableHead scope="col">Nguồn</TableHead>
                      <TableHead scope="col">Mã bản ghi</TableHead>
                      <TableHead scope="col" className="text-right">
                        Lượng tiêu thụ
                      </TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.doan.map((doan, idx) => {
                      const donVi = doan.loaiDongHo === "Điện" ? "kWh" : "m³";
                      return (
                        <TableRow key={`${doan.maDongHo}-${doan.nguon}-${idx}`}>
                          <TableCell className="font-medium">{doan.maDongHo}</TableCell>
                          <TableCell>{doan.loaiDongHo}</TableCell>
                          <TableCell>{NHAN_NGUON_DOAN[doan.nguon]}</TableCell>
                          <TableCell>{doan.maBanGhi ?? EMPTY_VALUE}</TableCell>
                          <TableCell className="text-right">
                            {formatSo(doan.luongTieuThu)} {donVi}
                          </TableCell>
                        </TableRow>
                      );
                    })}
                  </TableBody>
                </Table>
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </>
  );
}
