"use client";

import { useQuery } from "@tanstack/react-query";
import { TriangleAlert } from "lucide-react";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api, client, type ApiError } from "@/lib/api/api";
import { formatNgay } from "@/lib/format";
import { TONE_TRANG_THAI, type TrangThaiTaiKhoan } from "@/lib/tai-khoan";
import { khoaNhanVienToaNha, type NhanVienToaNha } from "@/lib/toa-nha";
import { NHAN_VAI_TRO } from "@/lib/vai-tro";

type TheNhanVienPhuTrachProps = {
  ma: string;
};

/**
 * Thẻ "Nhân viên phụ trách" trên trang chi tiết tòa nhà (spec 0022, AC-16, AC-17).
 * Chỉ hiện và chỉ gọi API khi người xem có BAN_QUAN_LY hoặc BAN_QUAN_TRI.
 */
export function TheNhanVienPhuTrach({ ma }: TheNhanVienPhuTrachProps) {
  const query = useQuery<NhanVienToaNha[], ApiError>({
    queryKey: khoaNhanVienToaNha(ma),
    queryFn: () =>
      api<NhanVienToaNha[]>(
        client.GET("/api/v1/buildings/{buildingId}/staff", {
          params: { path: { buildingId: ma } },
        }),
      ),
  });

  const danhSach = query.data ?? [];
  const coBql = danhSach.some((nv) => nv.vaiTro.includes("BAN_QUAN_LY"));

  return (
    <section className="flex flex-col gap-4">
      <SectionHeader as="h2" title="Nhân viên phụ trách" />
      {query.isPending ? (
        <Card aria-busy="true">
          <CardContent className="flex flex-col gap-3">
            <span className="sr-only">Đang tải</span>
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
          </CardContent>
        </Card>
      ) : query.isError ? (
        <Card>
          <CardContent>
            <QueryErrorState
              headingLevel="h3"
              title="Không tải được danh sách nhân viên phụ trách"
              error={query.error}
              onRetry={() => query.refetch()}
              retrying={query.isFetching}
            />
          </CardContent>
        </Card>
      ) : danhSach.length === 0 ? (
        <Card>
          <CardContent>
            <EmptyState title="Chưa có nhân viên phụ trách" />
          </CardContent>
        </Card>
      ) : (
        <div className="flex flex-col gap-4">
          {!coBql && (
            <Alert tone="warning">
              <TriangleAlert aria-hidden="true" />
              <AlertDescription>Chưa có Ban quản lý phụ trách tòa này</AlertDescription>
            </Alert>
          )}
          <div className="overflow-x-auto rounded-md border bg-card">
            <Table>
              <TableCaption className="sr-only">Danh sách nhân viên phụ trách tòa nhà</TableCaption>
              <TableHeader>
                <TableRow>
                  <TableHead scope="col">Họ tên</TableHead>
                  <TableHead scope="col">Vai trò</TableHead>
                  <TableHead scope="col">Trạng thái tài khoản</TableHead>
                  <TableHead scope="col">Phụ trách từ</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {danhSach.map((nv) => (
                  <TableRow key={nv.maNguoiDung}>
                    <TableCell className="font-medium">{nv.hoTen}</TableCell>
                    <TableCell>{nv.vaiTro.map((v) => NHAN_VAI_TRO[v]).join(", ")}</TableCell>
                    <TableCell>
                      <StatusBadge tone={TONE_TRANG_THAI[nv.trangThaiTaiKhoan as TrangThaiTaiKhoan] ?? "neutral"}>
                        {nv.trangThaiTaiKhoan}
                      </StatusBadge>
                    </TableCell>
                    <TableCell>{formatNgay(nv.ganLuc)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </div>
      )}
    </section>
  );
}
