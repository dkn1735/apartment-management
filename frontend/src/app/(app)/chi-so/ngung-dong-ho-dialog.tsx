"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { PowerOff } from "lucide-react";
import { useState } from "react";
import { useWatch } from "react-hook-form";
import * as z from "zod";
import { TableActionButton } from "@/components/data/table-action-button";
import { notifySuccess } from "@/components/feedback/notify";
import { CheckboxControl } from "@/components/form/field-controls";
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
import { Textarea } from "@/components/ui/textarea";
import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";
import { doDaiCodePoint, formatChiSo, lamMoiDongHo, LY_DO_NGUNG_TOI_DA, parseChiSo, type DongHo } from "@/lib/chi-so";

const schema = z
  .object({
    ngayNgung: z.string(),
    khongDocDuoc: z.boolean(),
    chiSoCuoi: z.string(),
    lyDo: z
      .string()
      .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng nhập lý do ngừng sử dụng")
      .refine((v) => doDaiCodePoint(v) <= LY_DO_NGUNG_TOI_DA, `Lý do tối đa ${LY_DO_NGUNG_TOI_DA} ký tự`),
  })
  .superRefine((values, ctx) => {
    if (values.khongDocDuoc) return;
    if (values.chiSoCuoi.trim().length === 0) {
      ctx.addIssue({ code: "custom", path: ["chiSoCuoi"], message: "Vui lòng nhập chỉ số cuối" });
      return;
    }
    if (parseChiSo(values.chiSoCuoi) === undefined) {
      ctx.addIssue({
        code: "custom",
        path: ["chiSoCuoi"],
        message: "Chỉ số cuối phải là số không âm, tối đa 10 chữ số nguyên và 2 chữ số thập phân",
      });
    }
  });

type Values = z.output<typeof schema>;

const GIA_TRI_MAC_DINH: Values = {
  ngayNgung: "",
  khongDocDuoc: false,
  chiSoCuoi: "",
  lyDo: "",
};

/**
 * Hộp thoại BQL ngừng sử dụng đồng hồ (spec 0017, AC-11, AC-19).
 * Hiện chỉ số gần nhất; khi chọn "Không đọc được" thì tắt và xóa ô chỉ số cuối, không gửi trường này lên API.
 */
export function NgungDongHoDialog({ dongHo }: { dongHo: DongHo }) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const form = useApiForm({ schema, defaultValues: GIA_TRI_MAC_DINH });
  const khongDocDuoc = useWatch({ control: form.control, name: "khongDocDuoc" });

  const mutation = useMutation({
    mutationFn: (values: Values) => {
      const ngayNgung = values.ngayNgung.trim();
      const body = {
        ...(ngayNgung ? { ngayNgung } : {}),
        khongDocDuoc: values.khongDocDuoc,
        ...(values.khongDocDuoc ? {} : { chiSoCuoi: parseChiSo(values.chiSoCuoi) }),
        lyDo: values.lyDo.normalize("NFC").trim(),
      };
      return api<DongHo>(
        client.POST("/api/v1/meters/{meterId}/stop", {
          params: { path: { meterId: dongHo.maDongHo } },
          body: body as unknown as components["schemas"]["NgungDongHoRequest"],
        }),
      );
    },
  });

  const onSubmit = form.submitWith(async (values) => {
    await mutation.mutateAsync(values);
    lamMoiDongHo(queryClient);
    notifySuccess(`Đã ngừng sử dụng đồng hồ ${dongHo.maDongHo}`);
    setOpen(false);
  });

  const ganNhatText = formatChiSo(dongHo.chiSoGanNhat ?? dongHo.chiSoBanDau);

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next) form.reset(GIA_TRI_MAC_DINH);
      }}
    >
      <DialogTrigger asChild>
        <TableActionButton
          icon={PowerOff}
          tone="danger"
          tooltip="Ngừng sử dụng"
          ariaLabel={`Ngừng sử dụng đồng hồ ${dongHo.maDongHo}`}
        />
      </DialogTrigger>
      <DialogContent className="max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Ngừng sử dụng đồng hồ {dongHo.maDongHo}</DialogTitle>
          <DialogDescription>
            Đồng hồ đã ngừng không thể bật lại. Chỉ số gần nhất đã ghi nhận: <strong>{ganNhatText}</strong>.
          </DialogDescription>
        </DialogHeader>
        <form
          onSubmit={onSubmit}
          noValidate
          aria-label={`Ngừng sử dụng đồng hồ ${dongHo.maDongHo}`}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldGroup>
            <FormField
              control={form.control}
              name="khongDocDuoc"
              label="Không đọc được chỉ số cuối"
              layout="horizontal"
              description="Đánh dấu nếu mặt đồng hồ hỏng hoặc không thể đọc số lúc tháo"
              render={(field) => (
                <CheckboxControl
                  field={{
                    ...field,
                    onChange: (checked: boolean) => {
                      field.onChange(checked);
                      if (checked) {
                        form.setValue("chiSoCuoi", "", { shouldValidate: false });
                        form.clearErrors("chiSoCuoi");
                      }
                    },
                  }}
                />
              )}
            />
            <FormField
              control={form.control}
              name="chiSoCuoi"
              label="Chỉ số cuối"
              description={
                khongDocDuoc ? "Đã đánh dấu không đọc được" : `Không được nhỏ hơn chỉ số gần nhất (${ganNhatText})`
              }
              required={!khongDocDuoc}
              render={(field) => <Input inputMode="decimal" disabled={khongDocDuoc} {...field} />}
            />
            <FormField
              control={form.control}
              name="ngayNgung"
              label="Ngày ngừng sử dụng"
              description="Để trống sẽ tự động lấy ngày hôm nay theo hệ thống"
              render={(field) => <Input type="date" {...field} />}
            />
            <FormField
              control={form.control}
              name="lyDo"
              label="Lý do ngừng sử dụng"
              description={`Tối đa ${LY_DO_NGUNG_TOI_DA} ký tự`}
              required
              render={(field) => <Textarea rows={3} maxLength={LY_DO_NGUNG_TOI_DA} {...field} />}
            />
          </FieldGroup>
          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form} variant="destructive">
              Ngừng sử dụng
            </SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
