"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { AlertTriangle, Mail } from "lucide-react";
import Link from "next/link";
import { StatusBadge } from "@/components/data/status-badge";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { formatSo } from "@/lib/format";
import type { KetQuaGuiLaiResponse, KiemTraPhatHanhResponse } from "@/lib/thong-bao-phi";
import { GuiLaiLoDialog } from "./gui-lai-lo-dialog";

type KhoiTienDoGuiProps = {
  kyTinhPhi: string;
  maToaNha?: string;
  query: UseQueryResult<KiemTraPhatHanhResponse, ApiError>;
  onGuiLaiThanhCong: (ketQua: KetQuaGuiLaiResponse) => void;
};

/**
 * Khối theo dõi tiến độ gửi email và gửi lại theo lô (spec 0026, AC-21, AC-23).
 */
export function KhoiTienDoGui({ kyTinhPhi, maToaNha, query, onGuiLaiThanhCong }: KhoiTienDoGuiProps) {
  const { data, isLoading } = query;

  if (isLoading && !data) {
    return (
      <section aria-label="Tiến độ gửi thông báo" aria-busy="true">
        <span className="sr-only">Đang tải tiến độ gửi thông báo</span>
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-52" />
            <Skeleton className="h-16 w-full" />
          </CardContent>
        </Card>
      </section>
    );
  }

  if (!data) return null;

  const { guiThu } = data;
  const linkThatBai = `/thong-bao-phi?ky=${encodeURIComponent(kyTinhPhi)}&trangThaiPhatHanh=${encodeURIComponent("Gửi thông báo thất bại")}`;

  return (
    <section aria-labelledby="tien-do-gui-heading">
      <Card>
        <CardContent className="flex flex-col gap-4 pt-6">
          <SectionHeader
            id="tien-do-gui-heading"
            title="Tiến độ gửi thông báo"
            description="Tự động cập nhật mỗi 5 giây khi còn email đang chờ gửi."
            className="mb-0"
          />

          <div className="flex flex-col gap-2 rounded-md border bg-muted px-4 py-3">
            <div className="flex items-center gap-2 type-ui font-medium">
              <Mail aria-hidden="true" className="size-4 text-muted-foreground" />
              <span>
                Chờ gửi {formatSo(guiThu.soChoGui)} · Đã gửi {formatSo(guiThu.soDaGui)} · Thất bại{" "}
                {formatSo(guiThu.soThatBai)} · Bỏ qua {formatSo(guiThu.soBoQua)}
              </span>
            </div>

            <div className="flex flex-wrap items-center gap-3 type-ui text-muted-foreground">
              <span>Đã phát hành: {formatSo(data.soDaPhatHanh)}</span>
              <span>Gửi thông báo thất bại: {formatSo(data.soGuiThatBai)}</span>
              {data.soDangGui > 0 && (
                <StatusBadge tone="warning">Đang gửi {formatSo(data.soDangGui)} thông báo</StatusBadge>
              )}
            </div>
          </div>

          {data.soThatBaiKhongNguoiNhan > 0 && (
            <Alert tone="warning">
              <AlertTriangle aria-hidden="true" />
              <AlertTitle>Cần báo bằng cách khác</AlertTitle>
              <AlertDescription>
                {data.soThatBaiKhongNguoiNhan} căn không có cư dân nhận email, cần báo cách khác
              </AlertDescription>
            </Alert>
          )}

          <div className="flex flex-wrap items-center gap-4">
            <GuiLaiLoDialog
              key={`${kyTinhPhi}-${maToaNha ?? ""}`}
              kyTinhPhi={kyTinhPhi}
              maToaNha={maToaNha}
              soGuiLaiDuoc={data.soGuiLaiDuoc}
              onThanhCong={onGuiLaiThanhCong}
            />

            {data.soGuiThatBai > 0 && (
              <Link
                href={linkThatBai}
                className="type-ui font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
              >
                Xem danh sách gửi thông báo thất bại ({formatSo(data.soGuiThatBai)})
              </Link>
            )}
          </div>
        </CardContent>
      </Card>
    </section>
  );
}
