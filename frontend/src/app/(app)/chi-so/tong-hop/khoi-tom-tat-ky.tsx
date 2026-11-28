"use client";

import { Clock, Droplets, Zap } from "lucide-react";
import { RetryButton } from "@/components/feedback/retry-button";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatLuongTieuThu, type LoaiDongHo, type TinhTrangDong, type TomTatKy, type TomTatLoai } from "@/lib/chi-so";
import { formatSo } from "@/lib/format";
import { cn } from "cn";
import type { BoLocTongHopValues } from "./bo-loc-tong-hop";

type KhoiTomTatKyProps = {
  tomTat?: TomTatKy;
  isPending: boolean;
  error?: ApiError | null;
  boLoc: BoLocTongHopValues;
  onRetry: () => void;
  onChonTinhTrang: (loai: LoaiDongHo, tinhTrang: TinhTrangDong) => void;
  onChonTinhLai: (loai: LoaiDongHo) => void;
};

function laySoDongTinhTrang(muc: TomTatLoai, tt: TinhTrangDong): number {
  switch (tt) {
    case "Đủ số":
      return muc.soDongTheoTinhTrang.duSo;
    case "Chưa ghi":
      return muc.soDongTheoTinhTrang.chuaGhi;
    case "Chờ xác minh":
      return muc.soDongTheoTinhTrang.choXacMinh;
    case "Không ghi được":
      return muc.soDongTheoTinhTrang.khongGhiDuoc;
  }
}

const THU_TU_NUT_TINH_TRANG: readonly TinhTrangDong[] = ["Đủ số", "Chưa ghi", "Chờ xác minh", "Không ghi được"];

/**
 * Khối tóm tắt chỉ số theo loại đồng hồ (`Điện`, `Nước`) và cảnh báo kỳ tạm tính (spec 0020, AC-6, AC-11, AC-12).
 */
export function KhoiTomTatKy({
  tomTat,
  isPending,
  error,
  boLoc,
  onRetry,
  onChonTinhTrang,
  onChonTinhLai,
}: KhoiTomTatKyProps) {
  if (isPending && !tomTat) {
    return (
      <div aria-busy="true" className="grid gap-4 lg:grid-cols-2">
        <span className="sr-only">Đang tải tóm tắt kỳ</span>
        {[0, 1].map((idx) => (
          <Card key={idx}>
            <Skeleton className="h-6 w-28" />
            <div className="grid gap-3 sm:grid-cols-2">
              <Skeleton className="h-20 w-full" />
              <Skeleton className="h-20 w-full" />
            </div>
            <Skeleton className="h-9 w-full" />
          </Card>
        ))}
      </div>
    );
  }

  if (error && !tomTat) {
    if (error.errorCode === "VALIDATION_FAILED" || error.errorCode === "NOT_FOUND") {
      return null;
    }
    return (
      <Alert tone="danger" role="alert">
        <Clock aria-hidden="true" />
        <AlertTitle>Không tải được tóm tắt kỳ</AlertTitle>
        <AlertDescription>
          <p>{messageFor(error)}</p>
          <RetryButton onRetry={onRetry} className="w-fit" />
        </AlertDescription>
      </Alert>
    );
  }

  if (!tomTat) return null;

  return (
    <div className="flex flex-col gap-4">
      {tomTat.tamTinh && (
        <Alert tone="warning">
          <Clock aria-hidden="true" />
          <AlertTitle>Kỳ hiện tại, số liệu còn thay đổi</AlertTitle>
          <AlertDescription>
            Kỹ thuật viên và ban quản lý vẫn đang ghi nhận hoặc xác minh chỉ số cho kỳ này.
          </AlertDescription>
        </Alert>
      )}

      <section aria-label="Tóm tắt chỉ số theo loại đồng hồ" className="grid gap-4 lg:grid-cols-2">
        {tomTat.theoLoai.map((muc) => {
          const Icon = muc.loaiDongHo === "Điện" ? Zap : Droplets;
          const dangLocTinhLai =
            boLoc.loaiDongHo === muc.loaiDongHo && boLoc.coTheTinhLai === "true" && boLoc.tinhTrang.length === 0;

          return (
            <Card key={muc.loaiDongHo}>
              <CardHeader className="flex-row items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="flex size-8 items-center justify-center rounded-md bg-muted text-primary">
                    <Icon aria-hidden="true" className="size-4" />
                  </span>
                  <h2 className="type-card-title text-foreground">{muc.loaiDongHo}</h2>
                </div>
                <span className="type-caption text-muted-foreground">{formatSo(muc.soDong)} căn hộ</span>
              </CardHeader>

              <CardContent className="gap-4">
                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="flex flex-col gap-1 rounded-md bg-highlight p-3.5 text-highlight-foreground">
                    <span className="type-ui font-medium">Đủ số</span>
                    <span className="type-section-title font-semibold">
                      {formatLuongTieuThu(muc.tongLuongDuSo, muc.loaiDongHo)}
                    </span>
                  </div>
                  <div className="flex flex-col gap-1 rounded-md bg-muted p-3.5 text-foreground">
                    <span className="type-ui text-muted-foreground">Tổng đã ghi nhận</span>
                    <span className="type-section-title font-semibold">
                      {formatLuongTieuThu(muc.tongLuongTieuThu, muc.loaiDongHo)}
                    </span>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  {THU_TU_NUT_TINH_TRANG.map((tt) => {
                    const soLuong = laySoDongTinhTrang(muc, tt);
                    const dangChon =
                      boLoc.loaiDongHo === muc.loaiDongHo &&
                      !boLoc.coTheTinhLai &&
                      boLoc.tinhTrang.length === 1 &&
                      boLoc.tinhTrang[0] === tt;

                    return (
                      <button
                        key={tt}
                        type="button"
                        aria-pressed={dangChon}
                        onClick={() => onChonTinhTrang(muc.loaiDongHo, tt)}
                        className={cn(
                          "inline-flex min-h-9 cursor-pointer items-center rounded-md px-3 py-1.5 type-ui transition-colors duration-150 ease-out",
                          dangChon
                            ? "bg-primary font-medium text-primary-foreground"
                            : "border bg-background text-foreground hover:bg-accent",
                        )}
                      >
                        <span>
                          {tt} ({formatSo(soLuong)})
                        </span>{" "}
                        <span className="sr-only">dòng {muc.loaiDongHo}</span>
                      </button>
                    );
                  })}

                  <button
                    type="button"
                    aria-pressed={dangLocTinhLai}
                    onClick={() => onChonTinhLai(muc.loaiDongHo)}
                    className={cn(
                      "inline-flex min-h-9 cursor-pointer items-center rounded-md px-3 py-1.5 type-ui transition-colors duration-150 ease-out",
                      dangLocTinhLai
                        ? "bg-primary font-medium text-primary-foreground"
                        : "border bg-background text-foreground hover:bg-accent",
                    )}
                  >
                    <span>Có thể tính lại ({formatSo(muc.soDongCoTheTinhLai)})</span>{" "}
                    <span className="sr-only">dòng {muc.loaiDongHo}</span>
                  </button>
                </div>
              </CardContent>
            </Card>
          );
        })}
      </section>
    </div>
  );
}
