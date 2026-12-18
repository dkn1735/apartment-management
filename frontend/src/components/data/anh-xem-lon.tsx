"use client";

import { Expand } from "lucide-react";
import { AnhTuBlob } from "@/components/data/anh-tu-blob";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";

const nhanFocus = (nut: HTMLButtonElement | null) => nut?.focus();

type AnhXemLonProps = {
  blob: Blob;
  moTa: string;
  /** Đưa focus vào nút "Xem ảnh lớn" khi hiện ra (sau khi bấm "Thử lại" ở nơi gọi). */
  nhanFocusNut?: boolean;
};

/** Ảnh thu nhỏ kèm nút mở hộp thoại ảnh lớn, cùng một blob (spec 0021, AC-14; spec 0039, AC-15). */
export function AnhXemLon({ blob, moTa, nhanFocusNut }: AnhXemLonProps) {
  return (
    <div className="flex flex-col items-start gap-2">
      <AnhTuBlob blob={blob} alt={moTa} className="max-h-48 w-auto max-w-full rounded-md border object-contain" />
      <Dialog>
        <DialogTrigger asChild>
          <Button variant="outline" size="sm" ref={nhanFocusNut ? nhanFocus : undefined}>
            <Expand aria-hidden="true" />
            Xem ảnh lớn
          </Button>
        </DialogTrigger>
        <DialogContent className="max-w-3xl" aria-describedby={undefined}>
          <DialogHeader>
            <DialogTitle>{moTa}</DialogTitle>
          </DialogHeader>
          <AnhTuBlob blob={blob} alt={moTa} className="h-auto w-full rounded-md object-contain" />
        </DialogContent>
      </Dialog>
    </div>
  );
}
