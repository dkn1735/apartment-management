"use client";

import { useQuery } from "@tanstack/react-query";
import { Expand } from "lucide-react";
import { useState } from "react";
import { AnhTuBlob } from "@/components/data/anh-tu-blob";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Skeleton } from "@/components/ui/skeleton";
import { khoaAnhChiSo, layAnhChiSo } from "@/lib/anh-chi-so";
import type { ApiError } from "@/lib/api/api";

const nhanFocus = (nut: HTMLButtonElement | null) => nut?.focus();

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

  return (
    <div className="flex flex-col items-start gap-2">
      <AnhTuBlob blob={anh.data} alt={moTa} className="max-h-48 w-auto max-w-full rounded-md border object-contain" />
      <Dialog>
        <DialogTrigger asChild>
          <Button variant="outline" size="sm" ref={daThuLai ? nhanFocus : undefined}>
            <Expand aria-hidden="true" />
            Xem ảnh lớn
          </Button>
        </DialogTrigger>
        <DialogContent className="max-w-3xl" aria-describedby={undefined}>
          <DialogHeader>
            <DialogTitle>{moTa}</DialogTitle>
          </DialogHeader>
          <AnhTuBlob blob={anh.data} alt={moTa} className="h-auto w-full rounded-md object-contain" />
        </DialogContent>
      </Dialog>
    </div>
  );
}
