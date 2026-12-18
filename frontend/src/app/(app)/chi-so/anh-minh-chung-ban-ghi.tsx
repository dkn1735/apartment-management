"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { AnhXemLon } from "@/components/data/anh-xem-lon";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { khoaAnhChiSo, layAnhChiSo } from "@/lib/anh-chi-so";
import type { ApiError } from "@/lib/api/api";

type AnhMinhChungBanGhiProps = { maBanGhi: string; maTepAnh: string; moTa: string };

/** Ảnh đang gắn của một bản ghi chỉ số: ảnh thu nhỏ và hộp thoại ảnh lớn (spec 0021, AC-14). */
export function AnhMinhChungBanGhi({ maBanGhi, maTepAnh, moTa }: AnhMinhChungBanGhiProps) {
  const anh = useQuery<Blob, ApiError>({
    queryKey: khoaAnhChiSo(maBanGhi, maTepAnh),
    queryFn: () => layAnhChiSo(maBanGhi),
    // Một mã tệp luôn là cùng một nội dung
    staleTime: Infinity,
  });
  // Nút "Thử lại" biến mất khi tải được, nên đưa focus sang nút xem ảnh
  const [daThuLai, setDaThuLai] = useState(false);

  if (anh.isPending) {
    return (
      <div aria-busy="true">
        <span className="sr-only">Đang tải ảnh</span>
        <Skeleton className="h-32 w-44" />
      </div>
    );
  }

  if (anh.isError) {
    return (
      <div className="flex flex-wrap items-center gap-3">
        <p role="alert" className="type-ui text-destructive">
          Không tải được ảnh
        </p>
        <Button
          variant="outline"
          size="sm"
          loading={anh.isFetching}
          onClick={() => {
            setDaThuLai(true);
            void anh.refetch();
          }}
        >
          Thử lại
        </Button>
      </div>
    );
  }

  return <AnhXemLon blob={anh.data} moTa={moTa} nhanFocusNut={daThuLai} />;
}
