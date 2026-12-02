"use client";

import { useMutation } from "@tanstack/react-query";
import { Calculator } from "lucide-react";
import { useMemo, useState } from "react";
import * as z from "zod";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { FieldGroup } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { formatThangNam } from "@/lib/bieu-phi";
import { ngayHomNay } from "@/lib/format";
import {
  congNgayIso,
  hanThanhToanMacDinh,
  laNgayIsoHopLe,
  tinhThongBaoPhi,
  type KetQuaTinhPhiResponse,
} from "@/lib/thong-bao-phi";

type TinhPhiDialogProps = {
  kyTinhPhi: string;
  disabled: boolean;
  onThanhCong: (ketQua: KetQuaTinhPhiResponse) => void;
};

/**
 * Hộp thoại xác nhận chạy tính thông báo phí kỳ (spec 0024, AC-1, AC-22, AC-24).
 */
export function TinhPhiDialog({ kyTinhPhi, disabled, onThanhCong }: TinhPhiDialogProps) {
  const [open, setOpen] = useState(false);

  const schema = useMemo(
    () =>
      z.object({
        hanThanhToan: z
          .string()
          .transform((v) => v.trim())
          .refine((v) => v.length > 0, "Vui lòng chọn hạn thanh toán")
          .refine((v) => laNgayIsoHopLe(v), "Hạn thanh toán không hợp lệ")
          .refine((v) => v > ngayHomNay(), "Hạn thanh toán phải sau hôm nay")
          .refine((v) => v <= congNgayIso(ngayHomNay(), 90), "Hạn thanh toán không quá 90 ngày kể từ hôm nay"),
      }),
    [],
  );

  type Values = z.output<typeof schema>;
  const form = useApiForm({
    schema,
    defaultValues: { hanThanhToan: hanThanhToanMacDinh() },
  });

  const mutation = useMutation({
    mutationFn: (values: Values) =>
      tinhThongBaoPhi({
        kyTinhPhi,
        hanThanhToan: values.hanThanhToan,
      }),
  });

  const onSubmit = form.submitWith(async (values) => {
    const ketQua = await mutation.mutateAsync(values);
    setOpen(false);
    onThanhCong(ketQua);
  });

  const kyHienThi = formatThangNam(kyTinhPhi);

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next) {
          form.reset({ hanThanhToan: hanThanhToanMacDinh() });
        }
      }}
    >
      <DialogTrigger asChild>
        <Button type="button" variant="primary" disabled={disabled}>
          <Calculator aria-hidden="true" className="size-4" />
          Tính phí kỳ {kyHienThi}
        </Button>
      </DialogTrigger>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Tính thông báo phí kỳ {kyHienThi}</DialogTitle>
          <DialogDescription>
            Hệ thống sẽ tạo hoặc cập nhật bản nháp cho các căn đủ dữ liệu và bỏ qua các căn cần xác minh lại.
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={onSubmit} noValidate aria-label={`Tính phí kỳ ${kyHienThi}`} className="flex flex-col gap-5">
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />

          <FieldGroup>
            <FormField
              control={form.control}
              name="hanThanhToan"
              label="Hạn thanh toán"
              required
              description="Sau hôm nay và tối đa 90 ngày kể từ hôm nay"
              render={(field) => <Input type="date" {...field} />}
            />
          </FieldGroup>

          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form}>Xác nhận tính phí</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
