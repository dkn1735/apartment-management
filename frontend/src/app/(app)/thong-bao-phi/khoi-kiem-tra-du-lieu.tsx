"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { AlertTriangle, Building2, CheckCircle2, FileCheck2, FileEdit, Info, StickyNote } from "lucide-react";
import Link from "next/link";
import { StatTile } from "@/components/data/stat-tile";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import type { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatThangNam, NHAN_KHOAN } from "@/lib/bieu-phi";
import { formatSo } from "@/lib/format";
import { NHAN_LY_DO_BO_QUA, type KiemTraTinhPhiResponse } from "@/lib/thong-bao-phi";

type KhoiKiemTraDuLieuProps = {
  kyTinhPhi: string;
  query: UseQueryResult<KiemTraTinhPhiResponse, ApiError>;
};

/**
 * Khối kiểm tra dữ liệu trước khi tính phí kỳ (spec 0024, AC-14, AC-22).
 */
export function KhoiKiemTraDuLieu({ kyTinhPhi, query }: KhoiKiemTraDuLieuProps) {
  const { data, isPending, isError, error, refetch } = query;

  if (isPending && !data) {
    return (
      <section aria-label="Kiểm tra dữ liệu" aria-busy="true">
        <span className="sr-only">Đang tải dữ liệu kiểm tra</span>
        <Card>
          <CardContent className="flex flex-col gap-4 pt-6">
            <Skeleton className="h-6 w-48" />
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
              {[0, 1, 2, 3, 4].map((idx) => (
                <Skeleton key={idx} className="h-28 w-full" />
              ))}
            </div>
          </CardContent>
        </Card>
      </section>
    );
  }

  if (isError && !data) {
    if (error.errorCode === "THONGBAOPHI_KY_CHUA_KET_THUC") {
      return (
        <Alert tone="warning" role="alert">
          <AlertTriangle aria-hidden="true" />
          <AlertTitle>Kỳ chưa kết thúc</AlertTitle>
          <AlertDescription>{messageFor(error)}</AlertDescription>
        </Alert>
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không kiểm tra được dữ liệu tính phí" error={error} onRetry={refetch} />
      </Card>
    );
  }

  if (!data) return null;

  const kyHienThi = formatThangNam(kyTinhPhi);
  const tenKhoanThieu = data.khoanThieuGia.map((khoan) => NHAN_KHOAN[khoan] ?? khoan).join(", ");

  return (
    <section aria-labelledby="kiem-tra-du-lieu-heading" className="flex flex-col gap-4">
      <Card>
        <CardContent className="flex flex-col gap-5 pt-6">
          <SectionHeader
            id="kiem-tra-du-lieu-heading"
            title="Kiểm tra dữ liệu"
            description={`Tổng quan dữ liệu sẵn sàng để lập thông báo phí kỳ ${kyHienThi}.`}
            className="mb-0"
          />

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
            <StatTile label="Căn cần lập phí" value={formatSo(data.soCanCanLap)} icon={Building2} />
            <StatTile
              label="Căn được tính"
              value={formatSo(data.soCanDuocTinh)}
              icon={CheckCircle2}
              variant={data.soCanDuocTinh > 0 ? "highlight" : "default"}
            />
            <StatTile label="Bản nháp hiện có" value={formatSo(data.soBanNhap)} icon={FileEdit} />
            <StatTile label="Đã phát hành" value={formatSo(data.soDaPhatHanh)} icon={FileCheck2} />
            <StatTile label="Căn có ghi chú" value={formatSo(data.soCoGhiChu)} icon={StickyNote} />
          </div>

          {data.soCoGhiChu > 0 && (
            <Alert tone="info">
              <Info aria-hidden="true" />
              <AlertTitle>Lưu ý chỉ số chưa đủ</AlertTitle>
              <AlertDescription>
                {data.soCoGhiChu} căn thiếu chỉ số của kỳ này; phần thiếu sẽ dồn sang kỳ sau. Nên chạy sau khi kỹ thuật
                đã ghi xong kỳ.
              </AlertDescription>
            </Alert>
          )}

          {data.khoanThieuGia.length > 0 && (
            <Alert tone="warning" role="alert">
              <AlertTriangle aria-hidden="true" />
              <AlertTitle>Thiếu biểu phí</AlertTitle>
              <AlertDescription className="flex flex-col gap-2">
                <p>Chưa có biểu phí cho: {tenKhoanThieu}</p>
                <Link
                  href="/bieu-phi"
                  className="w-fit font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
                >
                  Đi tới Biểu phí để ban hành giá
                </Link>
              </AlertDescription>
            </Alert>
          )}

          {data.canBoQua.length > 0 && (
            <div className="flex flex-col gap-2">
              <h3 className="type-card-title">Căn hộ bị bỏ qua ({formatSo(data.canBoQua.length)})</h3>
              <div className="overflow-x-auto rounded-md border">
                <Table>
                  <TableCaption className="sr-only">Danh sách căn bị bỏ qua</TableCaption>
                  <TableHeader>
                    <TableRow>
                      <TableHead scope="col">Căn hộ</TableHead>
                      <TableHead scope="col">Tòa</TableHead>
                      <TableHead scope="col">Lý do</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.canBoQua.map((can) => (
                      <TableRow key={can.maCanHo}>
                        <TableCell className="font-medium">{can.maCanHo}</TableCell>
                        <TableCell>{can.maToaNha}</TableCell>
                        <TableCell>{NHAN_LY_DO_BO_QUA[can.lyDo]}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </div>
          )}
        </CardContent>
      </Card>
    </section>
  );
}
