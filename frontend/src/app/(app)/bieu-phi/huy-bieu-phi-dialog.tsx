"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect } from "react";
import * as z from "zod";
import { notifyError, notifySuccess } from "@/components/feedback/notify";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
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
import { ApiError } from "@/lib/api/api";
import { BIEU_PHI_QUERY_KEY, formatThangNam, huyBieuPhi, type PhienBanBieuPhiResponse } from "@/lib/bieu-phi";

const huySchema = z.object({
  lyDo: z
    .string()
    .transform((v) => v.normalize("NFC").trim())
    .refine((v) => v.length > 0, "Vui lòng nhập lý do hủy")
    .refine((v) => [...v].length <= 500, "Lý do tối đa 500 ký tự"),
});

type HuyBieuPhiDialogProps = {
  phienBan: PhienBanBieuPhiResponse | null;
  onClose: () => void;
};

/** Hộp thoại hủy phiên bản biểu phí với lý do bắt buộc (spec 0023, AC-14). */
export function HuyBieuPhiDialog({ phienBan, onClose }: HuyBieuPhiDialogProps) {
  const queryClient = useQueryClient();
  const form = useApiForm({
    schema: huySchema,
    defaultValues: { lyDo: "" },
  });
  const { reset } = form;

  useEffect(() => {
    if (phienBan) {
      reset({ lyDo: "" });
    }
  }, [phienBan, reset]);

  const mutation = useMutation({
    mutationFn: ({ maBieuPhi, lyDo }: { maBieuPhi: string; lyDo: string }) => huyBieuPhi(maBieuPhi, lyDo),
  });

  return (
    <Dialog
      open={Boolean(phienBan)}
      onOpenChange={(open) => {
        if (!open) onClose();
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Hủy phiên bản biểu phí?</DialogTitle>
          <DialogDescription>
            {phienBan
              ? `Hủy ${phienBan.tenBieuPhi} (${phienBan.maBieuPhi}) áp dụng từ ${formatThangNam(phienBan.thangHieuLuc)}. Phiên bản đã hủy không thể khôi phục.`
              : ""}
          </DialogDescription>
        </DialogHeader>

        <form
          onSubmit={form.submitWith(async (values) => {
            if (!phienBan) return;
            try {
              await mutation.mutateAsync({ maBieuPhi: phienBan.maBieuPhi, lyDo: values.lyDo });
              await queryClient.invalidateQueries({ queryKey: BIEU_PHI_QUERY_KEY });
              notifySuccess("Đã hủy biểu phí dịch vụ");
              onClose();
            } catch (error) {
              if (
                error instanceof ApiError &&
                (error.errorCode === "BIEUPHI_DA_HUY" || error.errorCode === "BIEUPHI_DA_KHOA")
              ) {
                onClose();
                notifyError(error);
                await queryClient.invalidateQueries({ queryKey: BIEU_PHI_QUERY_KEY });
                return;
              }
              throw error;
            }
          })}
          noValidate
          className="flex flex-col gap-4"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FormField
            control={form.control}
            name="lyDo"
            label="Lý do hủy"
            required
            description="Tối đa 500 ký tự."
            render={(field) => (
              <Textarea rows={3} maxLength={500} placeholder="Ví dụ: Nhập nhầm đơn giá tháng sau" {...field} />
            )}
          />
          <DialogFooter>
            <Button type="button" variant="outline" onClick={onClose}>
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
