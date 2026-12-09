"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { CircleAlert } from "lucide-react";
import { useEffect } from "react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import type { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { hienThiKhoaIp, laCaDai } from "@/lib/chan-ip";

/** Phần hai tab của trang IP bị chặn dùng chung (spec 0032, 0033). */
export type CapNhatUrl = (doi: Record<string, string | undefined>) => void;

export function OIp({ khoaIp }: { khoaIp: string }) {
  return (
    <span className="flex flex-col">
      <span className="font-mono break-all">{hienThiKhoaIp(khoaIp)}</span>
      {laCaDai(khoaIp) && <span className="text-xs text-muted-foreground">cả dải /64</span>}
    </span>
  );
}

/** Trang hiện tại trống mà vẫn còn dòng (vừa gỡ, hoặc hết cửa sổ đếm) thì lùi về trang cuối hợp lệ. */
export function useLuiTrang<T>(
  query: UseQueryResult<PageResponse<T>, ApiError>,
  page: number,
  size: number,
  capNhatUrl: CapNhatUrl,
) {
  const du = query.data;
  const trangCuoi = du ? Math.max(1, Math.ceil(du.totalItems / size)) : 1;
  const laTrangThua =
    !!du && !query.isPlaceholderData && du.items.length === 0 && du.totalItems > 0 && page > trangCuoi;
  useEffect(() => {
    if (laTrangThua) capNhatUrl({ page: trangCuoi === 1 ? undefined : String(trangCuoi) });
  }, [laTrangThua, trangCuoi, capNhatUrl]);
}

/** Bộ lọc gõ tay trên URL bị backend từ chối. */
export function LoiBoLoc({ error }: { error: ApiError }) {
  return (
    <Alert tone="danger">
      <CircleAlert aria-hidden />
      <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
      <AlertDescription>
        <ul className="list-disc pl-5">
          {error.errors.map((loi) => (
            <li key={`${loi.field}-${loi.message}`}>{loi.message}</li>
          ))}
        </ul>
      </AlertDescription>
    </Alert>
  );
}
