"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ArrowLeftRight } from "lucide-react";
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
import { FieldGroup, FieldLegend, FieldSet } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";
import {
  chuanHoaSoSeri,
  doDaiCodePoint,
  formatChiSo,
  lamMoiDongHo,
  LY_DO_NGUNG_TOI_DA,
  parseChiSo,
  SO_SERI_HOP_LE_REGEX,
  VI_TRI_TOI_DA,
  type DongHo,
} from "@/lib/chi-so";

const schema = z
  .object({
    ngayThay: z.string(),
    khongDocDuoc: z.boolean(),
    chiSoCuoi: z.string(),
    lyDo: z
      .string()
      .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng nhập lý do thay đồng hồ")
      .refine((v) => doDaiCodePoint(v) <= LY_DO_NGUNG_TOI_DA, `Lý do tối đa ${LY_DO_NGUNG_TOI_DA} ký tự`),
    chiSoBanDau: z
      .string()
      .refine((v) => v.trim().length > 0, "Vui lòng nhập chỉ số ban đầu của đồng hồ mới")
      .refine(
        (v) => parseChiSo(v) !== undefined,
        "Chỉ số ban đầu phải là số không âm, tối đa 10 chữ số nguyên và 2 chữ số thập phân",
      ),
    soSeri: z.string().refine((v) => {
      const chuan = chuanHoaSoSeri(v);
      return chuan.length === 0 || SO_SERI_HOP_LE_REGEX.test(chuan);
    }, "Số seri chỉ gồm chữ, số và các ký tự . / -, tối đa 50 ký tự"),
    viTriLapDat: z
      .string()
      .refine(
        (v) => v.trim().length === 0 || doDaiCodePoint(v) <= VI_TRI_TOI_DA,
        `Vị trí lắp đặt tối đa ${VI_TRI_TOI_DA} ký tự`,
      ),
  })
  .superRefine((values, ctx) => {
    if (values.khongDocDuoc) return;
    if (values.chiSoCuoi.trim().length === 0) {
      ctx.addIssue({ code: "custom", path: ["chiSoCuoi"], message: "Vui lòng nhập chỉ số cuối của đồng hồ cũ" });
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
  ngayThay: "",
  khongDocDuoc: false,
  chiSoCuoi: "",
  lyDo: "",
  chiSoBanDau: "0",
  soSeri: "",
  viTriLapDat: "",
};

/**
 * Hộp thoại BQL thay đồng hồ trong một giao dịch: ngừng đồng hồ cũ và lắp đồng hồ mới (spec 0017, AC-12, AC-19).
 */
export function ThayDongHoDialog({ dongHo }: { dongHo: DongHo }) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const form = useApiForm({ schema, defaultValues: GIA_TRI_MAC_DINH });
  const khongDocDuoc = useWatch({ control: form.control, name: "khongDocDuoc" });

  const mutation = useMutation({
    mutationFn: (values: Values) => {
      const ngayThay = values.ngayThay.trim();
      const soSeriChuan = chuanHoaSoSeri(values.soSeri);
      const viTriMoi = values.viTriLapDat.normalize("NFC").trim();
      const body = {
        ...(ngayThay ? { ngayThay } : {}),
        khongDocDuoc: values.khongDocDuoc,
        ...(values.khongDocDuoc ? {} : { chiSoCuoi: parseChiSo(values.chiSoCuoi) }),
        lyDo: values.lyDo.normalize("NFC").trim(),
        chiSoBanDau: parseChiSo(values.chiSoBanDau) ?? 0,
        soSeri: soSeriChuan.length > 0 ? soSeriChuan : null,
        ...(viTriMoi.length > 0 ? { viTriLapDat: viTriMoi } : {}),
      };
      return api<DongHo>(
        client.POST("/api/v1/meters/{meterId}/replace", {
          params: { path: { meterId: dongHo.maDongHo } },
          body: body as unknown as components["schemas"]["ThayDongHoRequest"],
        }),
      );
    },
  });

  const onSubmit = form.submitWith(async (values) => {
    const moi = await mutation.mutateAsync(values);
    lamMoiDongHo(queryClient);
    notifySuccess(`Đã thay đồng hồ ${dongHo.maDongHo} bằng ${moi.maDongHo}`);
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
          icon={ArrowLeftRight}
          tone="neutral"
          tooltip="Thay đồng hồ"
          ariaLabel={`Thay đồng hồ ${dongHo.maDongHo}`}
        />
      </DialogTrigger>
      <DialogContent className="max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Thay đồng hồ {dongHo.maDongHo}</DialogTitle>
          <DialogDescription>
            Ngừng đồng hồ cũ và tạo đồng hồ {dongHo.loaiDongHo.toLowerCase()} mới tại cùng nơi lắp. Chỉ số gần nhất của
            đồng hồ cũ: <strong>{ganNhatText}</strong>.
          </DialogDescription>
        </DialogHeader>
        <form
          onSubmit={onSubmit}
          noValidate
          aria-label={`Thay đồng hồ ${dongHo.maDongHo}`}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldSet className="flex flex-col gap-4 rounded-md border p-4">
            <FieldLegend className="type-ui font-medium">Đồng hồ cũ ({dongHo.maDongHo})</FieldLegend>
            <FieldGroup>
              <FormField
                control={form.control}
                name="khongDocDuoc"
                label="Không đọc được chỉ số cuối"
                layout="horizontal"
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
                label="Chỉ số cuối đồng hồ cũ"
                description={
                  khongDocDuoc ? "Đã đánh dấu không đọc được" : `Không được nhỏ hơn chỉ số gần nhất (${ganNhatText})`
                }
                required={!khongDocDuoc}
                render={(field) => <Input inputMode="decimal" disabled={khongDocDuoc} {...field} />}
              />
              <FormField
                control={form.control}
                name="ngayThay"
                label="Ngày thay đồng hồ"
                description="Để trống sẽ tự động lấy ngày hôm nay theo hệ thống"
                render={(field) => <Input type="date" {...field} />}
              />
              <FormField
                control={form.control}
                name="lyDo"
                label="Lý do thay đồng hồ"
                required
                render={(field) => <Textarea rows={2} maxLength={LY_DO_NGUNG_TOI_DA} {...field} />}
              />
            </FieldGroup>
          </FieldSet>

          <FieldSet className="flex flex-col gap-4 rounded-md border p-4">
            <FieldLegend className="type-ui font-medium">Đồng hồ mới</FieldLegend>
            <FieldGroup>
              <FormField
                control={form.control}
                name="chiSoBanDau"
                label="Chỉ số ban đầu đồng hồ mới"
                required
                render={(field) => <Input inputMode="decimal" {...field} />}
              />
              <FormField
                control={form.control}
                name="soSeri"
                label="Số seri mới"
                description="Không bắt buộc; không tự kế thừa từ đồng hồ cũ"
                render={(field) => <Input maxLength={50} {...field} />}
              />
              <FormField
                control={form.control}
                name="viTriLapDat"
                label="Vị trí lắp đặt mới"
                description={`Để trống để giữ nguyên vị trí: ${dongHo.viTriLapDat}`}
                render={(field) => <Input maxLength={VI_TRI_TOI_DA} {...field} />}
              />
            </FieldGroup>
          </FieldSet>
          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form}>Thay đồng hồ</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
