"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Info, TriangleAlert } from "lucide-react";
import { z } from "zod";
import { FormAlert } from "@/components/form/form-alert";
import { notifySuccess } from "@/components/feedback/notify";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Textarea } from "@/components/ui/textarea";
import { huyGiaoDich, lamMoiDoiSoat, type GiaoDichDoiSoat } from "@/lib/doi-soat";
import { formatTien } from "@/lib/format";

const schema = z.object({
  lyDo: z.string().trim().min(1, "Vui lòng nhập lý do hủy giao dịch.").max(500, "Lý do hủy tối đa 500 ký tự."),
});

type HuyGiaoDichDialogProps = {
  giaoDich: GiaoDichDoiSoat | null;
  onOpenChange: (open: boolean) => void;
};

/** Hộp thoại hủy giao dịch tiền mặt (spec 0027, AC-21). */
export function HuyGiaoDichDialog({ giaoDich, onOpenChange }: HuyGiaoDichDialogProps) {
  if (!giaoDich) return null;
  return <HuyGiaoDichDialogNoiDung key={giaoDich.maGiaoDich} giaoDich={giaoDich} onOpenChange={onOpenChange} />;
}

function HuyGiaoDichDialogNoiDung({
  giaoDich,
  onOpenChange,
}: {
  giaoDich: GiaoDichDoiSoat;
  onOpenChange: (open: boolean) => void;
}) {
  const queryClient = useQueryClient();
  const daGachNo = giaoDich.trangThaiGiaoDich === "Thành công";
  const laCongThanhToan = giaoDich.phuongThuc === "Trực tuyến (Cổng thanh toán)";

  const form = useApiForm({
    schema,
    defaultValues: { lyDo: "" },
  });

  const cancelMutation = useMutation({
    mutationFn: (values: z.infer<typeof schema>) => huyGiaoDich(giaoDich.maGiaoDich, { lyDo: values.lyDo }),
    onSuccess: () => {
      lamMoiDoiSoat(queryClient);
      notifySuccess(`Đã hủy giao dịch ${giaoDich.maGiaoDich}.`);
      onOpenChange(false);
    },
  });

  const formId = `huy-giao-dich-form-${giaoDich.maGiaoDich}`;

  return (
    <Dialog open onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Hủy giao dịch {giaoDich.maGiaoDich}</DialogTitle>
          <DialogDescription>
            Giao dịch số tiền {formatTien(giaoDich.soTien)} sẽ chuyển sang trạng thái Đã hủy và giữ lại vết kiểm toán.
          </DialogDescription>
        </DialogHeader>

        {laCongThanhToan && (
          <Alert tone="info">
            <Info aria-hidden="true" />
            <AlertTitle>Giao dịch cổng thanh toán</AlertTitle>
            <AlertDescription>
              Thao tác hủy không tự động hoàn tiền qua cổng. Vui lòng hoàn tiền thủ công trên trang merchant VNPAY và
              ghi rõ thông tin vào lý do hủy.
            </AlertDescription>
          </Alert>
        )}

        {daGachNo && (
          <Alert tone="warning">
            <TriangleAlert aria-hidden="true" />
            <AlertTitle>Giao dịch đã gạch nợ</AlertTitle>
            <AlertDescription>
              Hủy giao dịch này sẽ làm giảm số đã thu và khiến dư nợ của thông báo phí tăng trở lại tương ứng.
            </AlertDescription>
          </Alert>
        )}

        <form
          id={formId}
          onSubmit={form.submitWith((values) => cancelMutation.mutateAsync(values))}
          noValidate
          className="flex flex-col gap-4"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FormField
            control={form.control}
            name="lyDo"
            label="Lý do hủy"
            required
            description="Nhập lý do hủy giao dịch (1 đến 500 ký tự)."
            render={(field) => <Textarea {...field} rows={3} maxLength={500} />}
          />
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Đóng
            </Button>
            <SubmitButton form={form} variant="destructive">
              Xác nhận hủy
            </SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
