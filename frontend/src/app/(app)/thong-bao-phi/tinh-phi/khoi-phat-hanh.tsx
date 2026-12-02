"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { AlertTriangle, CalendarX2, Coins, FileEdit, StickyNote, UserX } from "lucide-react";
import { StatTile } from "@/components/data/stat-tile";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatSo, formatTien } from "@/lib/format";
import type { KetQuaPhatHanhResponse, KiemTraPhatHanhResponse } from "@/lib/thong-bao-phi";
import { PhatHanhDialog } from "./phat-hanh-dialog";

type KhoiPhatHanhProps = {
  kyTinhPhi: string;
  maToaNha?: string;
  query: UseQueryResult<KiemTraPhatHanhResponse, ApiError>;
  onPhatHanhThanhCong: (ketQua: KetQuaPhatHanhResponse) => void;
};

/**
 * Khối kiểm tra và phát hành thông báo phí hàng loạt (spec 0026, AC-20, AC-23).
 */
export function KhoiPhatHanh({ kyTinhPhi, maToaNha, query, onPhatHanhThanhCong }: KhoiPhatHanhProps) {
  const { data, isLoading, isError, error, refetch } = query;

  if (isLoading && !data) {
    return (
      <section aria-label="Phát hành thông báo phí" aria-busy="true">
        <span className="sr-only">Đang tải dữ liệu phát hành</span>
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
    return (
      <Card>
        <QueryErrorState title="Không kiểm tra được dữ liệu phát hành" error={error} onRetry={refetch} />
      </Card>
    );
  }

  if (!data) return null;

  const kyHienThi = formatThangNam(kyTinhPhi);

  return (
    <section aria-labelledby="phat-hanh-heading">
      <Card>
        <CardContent className="flex flex-col gap-5 pt-6">
          <SectionHeader
            id="phat-hanh-heading"
            title="Phát hành"
            description={`Tổng hợp bản nháp sẵn sàng phát hành của kỳ ${kyHienThi}${maToaNha ? ` · Tòa ${maToaNha}` : " · Tất cả tòa"}.`}
            className="mb-0"
          />

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
            <StatTile
              label="Bản nháp chờ phát hành"
              value={formatSo(data.soBanNhap)}
              icon={FileEdit}
              variant={data.soBanNhap > 0 ? "highlight" : "default"}
            />
            <StatTile label="Tổng tiền phải thu" value={formatTien(data.tongTienPhaiThu)} icon={Coins} />
            <StatTile label="Có ghi chú thiếu chỉ số" value={formatSo(data.soCoGhiChu)} icon={StickyNote} />
            <StatTile
              label="Không có người nhận"
              value={formatSo(data.soKhongNguoiNhan)}
              icon={data.soKhongNguoiNhan > 0 ? AlertTriangle : UserX}
            />
            <StatTile label="Đã quá hạn thanh toán" value={formatSo(data.soHanDaQua)} icon={CalendarX2} />
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <PhatHanhDialog
              key={`${kyTinhPhi}-${maToaNha ?? ""}`}
              kyTinhPhi={kyTinhPhi}
              maToaNha={maToaNha}
              kiemTra={data}
              onThanhCong={onPhatHanhThanhCong}
            />
            {data.soBanNhap === 0 && (
              <p className="type-ui text-muted-foreground">Không có bản nháp nào để phát hành</p>
            )}
          </div>
        </CardContent>
      </Card>
    </section>
  );
}
