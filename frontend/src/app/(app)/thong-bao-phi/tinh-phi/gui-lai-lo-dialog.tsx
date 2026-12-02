"use client";

import { useMutation } from "@tanstack/react-query";
import { RotateCw } from "lucide-react";
import { useState } from "react";
import { useApiError } from "@/components/feedback/use-api-error";
import { FormAlert } from "@/components/form/form-alert";
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatSo } from "@/lib/format";
import { guiLaiThongBaoPhiLo, type KetQuaGuiLaiResponse } from "@/lib/thong-bao-phi";

type GuiLaiLoDialogProps = {
  kyTinhPhi: string;
  maToaNha?: string;
  soGuiLaiDuoc: number;
  onThanhCong: (ketQua: KetQuaGuiLaiResponse) => void;
};

/**
 * Hộp thoại xác nhận gửi lại các thông báo thất bại theo lô (spec 0026, AC-21, AC-23).
 */
export function GuiLaiLoDialog({ kyTinhPhi, maToaNha, soGuiLaiDuoc, onThanhCong }: GuiLaiLoDialogProps) {
  const [open, setOpen] = useState(false);
  const { error, focusKey, capture, clear } = useApiError();

  const mutation = useMutation({
    mutationFn: () =>
      guiLaiThongBaoPhiLo({
        kyTinhPhi,
        maToaNha: maToaNha || undefined,
      }),
  });

  function handleOpenChange(next: boolean) {
    if (mutation.isPending) return;
    setOpen(next);
    if (!next) clear();
  }

  async function xacNhan() {
    let ketQua: KetQuaGuiLaiResponse | undefined;
    const ok = await capture(async () => {
      ketQua = await mutation.mutateAsync();
    });
    if (ok && ketQua) {
      setOpen(false);
      onThanhCong(ketQua);
    }
  }

  const kyHienThi = formatThangNam(kyTinhPhi);

  return (
    <AlertDialog open={open} onOpenChange={handleOpenChange}>
      <AlertDialogTrigger asChild>
        <Button type="button" variant="outline" disabled={soGuiLaiDuoc === 0}>
          <RotateCw aria-hidden="true" className="size-4" />
          Gửi lại {formatSo(soGuiLaiDuoc)} thông báo thất bại
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>Gửi lại thông báo phí kỳ {kyHienThi}</AlertDialogTitle>
          <AlertDialogDescription>
            Hệ thống sẽ đưa {formatSo(soGuiLaiDuoc)} thông báo gửi thất bại
            {maToaNha ? ` tại tòa ${maToaNha}` : ""} vào hàng đợi gửi email lại cho cư dân đủ điều kiện.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <FormAlert error={error} focusKey={focusKey} />
        <AlertDialogFooter>
          <AlertDialogCancel asChild>
            <Button type="button" variant="outline" disabled={mutation.isPending}>
              Hủy
            </Button>
          </AlertDialogCancel>
          <Button
            type="button"
            variant="primary"
            loading={mutation.isPending}
            disabled={mutation.isPending}
            onClick={xacNhan}
          >
            Xác nhận gửi lại
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
