"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useHoSo } from "@/lib/auth/use-ho-so";
import {
  danhMucBieuPhiQueryKey,
  formatThangNam,
  layDanhMucBieuPhi,
  type PhienBanBieuPhiResponse,
} from "@/lib/bieu-phi";
import { DanhMucBieuPhi } from "./danh-muc-bieu-phi";
import { HuyBieuPhiDialog } from "./huy-bieu-phi-dialog";
import { LichSuBieuPhi } from "./lich-su-bieu-phi";

function DanhMucSkeleton() {
  return (
    <div role="status" className="flex flex-col gap-6">
      <span className="sr-only">Đang tải</span>
      <Card>
        <CardContent className="flex flex-col gap-3 pt-6">
          <Skeleton className="h-5 w-48" />
          <Skeleton className="h-8 w-64" />
        </CardContent>
      </Card>
      <Card>
        <CardContent className="flex flex-col gap-3 pt-6">
          <Skeleton className="h-5 w-40" />
          <Skeleton className="h-32 w-full" />
        </CardContent>
      </Card>
      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-5 w-40" />
            <Skeleton className="h-40 w-full" />
          </CardContent>
        </Card>
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-5 w-40" />
            <Skeleton className="h-40 w-full" />
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

/** Trang chính Biểu phí dịch vụ (spec 0023, AC-13, AC-14). */
export function BieuPhiView() {
  const vaiTro = useHoSo().data?.vaiTro ?? [];
  const laKeToan = vaiTro.includes("KE_TOAN");
  const laKeToanHoacBql = laKeToan || vaiTro.includes("BAN_QUAN_LY");

  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const tabUrl = searchParams.get("tab") === "lich-su" && laKeToanHoacBql ? "lich-su" : "danh-muc";

  const [phienBanCanHuy, setPhienBanCanHuy] = useState<PhienBanBieuPhiResponse | null>(null);

  const danhMucQuery = useQuery({
    queryKey: danhMucBieuPhiQueryKey(),
    queryFn: layDanhMucBieuPhi,
  });

  function doiTab(nextTab: string) {
    const params = new URLSearchParams(searchParams.toString());
    if (nextTab === "lich-su") {
      params.set("tab", "lich-su");
    } else {
      params.delete("tab");
      params.delete("khoan");
      params.delete("page");
      params.delete("size");
    }
    const qs = params.toString();
    router.replace(qs ? `${pathname}?${qs}` : pathname, { scroll: false });
  }

  const moTa = danhMucQuery.data
    ? `Tháng hiện tại: ${formatThangNam(danhMucQuery.data.thangHienTai)}. Đơn giá các khoản phí đang và sắp áp dụng.`
    : "Đơn giá phí quản lý, gửi xe, điện, nước đang và sắp áp dụng.";

  const noiDungDanhMuc = danhMucQuery.isPending ? (
    <DanhMucSkeleton />
  ) : danhMucQuery.isError ? (
    <QueryErrorState
      title="Không tải được danh mục biểu phí"
      error={danhMucQuery.error}
      onRetry={() => danhMucQuery.refetch()}
      retrying={danhMucQuery.isRefetching}
    />
  ) : (
    <DanhMucBieuPhi danhMuc={danhMucQuery.data} laKeToan={laKeToan} onYeuCauHuy={setPhienBanCanHuy} />
  );

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Biểu phí dịch vụ"
        description={moTa}
        actions={
          laKeToan ? (
            <Button asChild>
              <Link href="/bieu-phi/ban-hanh">Ban hành biểu phí</Link>
            </Button>
          ) : undefined
        }
      />

      {laKeToanHoacBql ? (
        <Tabs value={tabUrl} onValueChange={doiTab}>
          <TabsList>
            <TabsTrigger value="danh-muc">Danh mục hiện hành</TabsTrigger>
            <TabsTrigger value="lich-su">Lịch sử ban hành</TabsTrigger>
          </TabsList>
          <TabsContent value="danh-muc">{noiDungDanhMuc}</TabsContent>
          <TabsContent value="lich-su">
            <LichSuBieuPhi laKeToan={laKeToan} onYeuCauHuy={setPhienBanCanHuy} />
          </TabsContent>
        </Tabs>
      ) : (
        noiDungDanhMuc
      )}

      <HuyBieuPhiDialog phienBan={phienBanCanHuy} onClose={() => setPhienBanCanHuy(null)} />
    </div>
  );
}
