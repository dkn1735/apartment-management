"use client";

import { useQuery } from "@tanstack/react-query";
import { Gauge } from "lucide-react";
import { useId, useState } from "react";
import { LapDongHoDialog } from "@/app/(app)/chi-so/lap-dong-ho-dialog";
import { EmptyState } from "@/components/feedback/empty-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { api, client, type ApiError } from "@/lib/api/api";
import { khoaDongHoCanHo, type DongHoCanHo } from "@/lib/chi-so";
import { BangDongHoCanHo } from "./bang-dong-ho-can-ho";

type KhoiDongHoProps = {
  maCanHo: string;
  laBql: boolean;
  laGocNhinNhanVien: boolean;
};

/**
 * Khối "Đồng hồ điện nước" trên trang chi tiết căn hộ (spec 0017, AC-5, AC-6, AC-18, AC-19).
 * Tải độc lập để lỗi API đồng hồ không che thông tin căn hộ phía trên.
 */
export function KhoiDongHo({ maCanHo, laBql, laGocNhinNhanVien }: KhoiDongHoProps) {
  const headingId = useId();
  const [tab, setTab] = useState("dang-dung");

  const query = useQuery<DongHoCanHo, ApiError>({
    queryKey: khoaDongHoCanHo(maCanHo),
    queryFn: () =>
      api<DongHoCanHo>(
        client.GET("/api/v1/apartments/{apartmentId}/meters", { params: { path: { apartmentId: maCanHo } } }),
      ),
  });

  const dangDung = query.data?.dangDung ?? [];
  const daNgung = query.data?.daNgung ?? [];

  return (
    <section aria-labelledby={headingId} className="mt-10">
      <SectionHeader
        id={headingId}
        as="h2"
        title="Đồng hồ điện nước"
        description={
          laGocNhinNhanVien
            ? "Danh sách đồng hồ đang hoạt động, tình trạng ghi kỳ hiện tại và các đồng hồ đã ngừng sử dụng."
            : "Đồng hồ điện và nước đang lắp đặt tại căn hộ của bạn."
        }
        actions={laBql ? <LapDongHoDialog maCanHo={maCanHo} /> : undefined}
      />
      {query.isPending ? (
        <Card aria-busy="true">
          <CardContent className="flex flex-col gap-3">
            <span className="sr-only">Đang tải đồng hồ</span>
            <Skeleton className="h-9 w-56" />
            <Skeleton className="h-32 w-full" />
          </CardContent>
        </Card>
      ) : query.isError ? (
        <QueryErrorState
          headingLevel="h3"
          title="Không tải được danh sách đồng hồ"
          error={query.error}
          onRetry={() => query.refetch()}
          retrying={query.isFetching}
        />
      ) : laGocNhinNhanVien ? (
        <Tabs value={tab} onValueChange={setTab}>
          <TabsList>
            <TabsTrigger value="dang-dung">Đang hoạt động</TabsTrigger>
            <TabsTrigger value="da-ngung">
              {daNgung.length > 0 ? `Đã ngừng sử dụng (${daNgung.length})` : "Đã ngừng sử dụng"}
            </TabsTrigger>
          </TabsList>
          <TabsContent value="dang-dung">
            {dangDung.length === 0 ? (
              <EmptyState
                icon={Gauge}
                title="Chưa có đồng hồ đang hoạt động"
                description={
                  laBql
                    ? "Bấm Lắp đồng hồ để ghi nhận đồng hồ điện hoặc nước cho căn hộ."
                    : "Căn hộ hiện chưa có đồng hồ nào đang hoạt động."
                }
              />
            ) : (
              <BangDongHoCanHo
                danhSach={dangDung}
                caption="Danh sách đồng hồ đang hoạt động của căn hộ"
                laBql={laBql}
                laGocNhinNhanVien={laGocNhinNhanVien}
              />
            )}
          </TabsContent>
          <TabsContent value="da-ngung">
            {daNgung.length === 0 ? (
              <EmptyState
                icon={Gauge}
                title="Chưa có đồng hồ đã ngừng sử dụng"
                description="Các đồng hồ đã ngừng hoặc được thay thế tại căn hộ sẽ hiện tại đây."
              />
            ) : (
              <BangDongHoCanHo
                danhSach={daNgung}
                caption="Danh sách đồng hồ đã ngừng sử dụng của căn hộ"
                laBql={laBql}
                laGocNhinNhanVien={laGocNhinNhanVien}
                laDaNgung
              />
            )}
          </TabsContent>
        </Tabs>
      ) : dangDung.length === 0 ? (
        <EmptyState
          icon={Gauge}
          title="Chưa có đồng hồ đang hoạt động"
          description="Căn hộ của bạn hiện chưa có đồng hồ điện hoặc nước nào."
        />
      ) : (
        <BangDongHoCanHo
          danhSach={dangDung}
          caption="Danh sách đồng hồ điện nước của căn hộ"
          laBql={false}
          laGocNhinNhanVien={false}
        />
      )}
    </section>
  );
}
