"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Pencil } from "lucide-react";
import { useState } from "react";
import * as z from "zod";
import { TableActionButton } from "@/components/data/table-action-button";
import { notifySuccess } from "@/components/feedback/notify";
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
import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";
import {
  chiSoNhap,
  chuanHoaSoSeri,
  doDaiCodePoint,
  lamMoiDongHo,
  parseChiSo,
  SO_SERI_HOP_LE_REGEX,
  VI_TRI_TOI_DA,
  type DongHo,
} from "@/lib/chi-so";

const schema = z.object({
  viTriLapDat: z
    .string()
    .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng nhập vị trí lắp đặt")
    .refine((v) => doDaiCodePoint(v) <= VI_TRI_TOI_DA, `Vị trí lắp đặt tối đa ${VI_TRI_TOI_DA} ký tự`),
  soSeri: z.string().refine((v) => {
    const chuan = chuanHoaSoSeri(v);
    return chuan.length === 0 || SO_SERI_HOP_LE_REGEX.test(chuan);
  }, "Số seri chỉ gồm chữ, số và các ký tự . / -, tối đa 50 ký tự"),
  chiSoBanDau: z
    .string()
    .refine((v) => v.trim().length > 0, "Vui lòng nhập chỉ số ban đầu")
    .refine(
      (v) => parseChiSo(v) !== undefined,
      "Chỉ số ban đầu phải là số không âm, tối đa 10 chữ số nguyên và 2 chữ số thập phân",
    ),
  ngayLapDat: z.string().min(1, "Vui lòng chọn ngày lắp đặt"),
});

type Values = z.output<typeof schema>;

function giaTriMacDinh(dongHo: DongHo): Values {
  return {
    viTriLapDat: dongHo.viTriLapDat,
    soSeri: dongHo.soSeri ?? "",
    chiSoBanDau: chiSoNhap(dongHo.chiSoBanDau),
    ngayLapDat: dongHo.ngayLapDat,
  };
}

/**
 * Hộp thoại BQL sửa thông tin đồng hồ đang hoạt động (spec 0017, AC-10, AC-19).
 */
export function SuaDongHoDialog({ dongHo }: { dongHo: DongHo }) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const form = useApiForm({ schema, defaultValues: giaTriMacDinh(dongHo) });

  const mutation = useMutation({
    mutationFn: (values: Values) => {
      const soSeriChuan = chuanHoaSoSeri(values.soSeri);
      const chiSoBanDau = parseChiSo(values.chiSoBanDau) ?? 0;
      const body = {
        viTriLapDat: values.viTriLapDat.normalize("NFC").trim(),
        soSeri: soSeriChuan.length > 0 ? soSeriChuan : null,
        chiSoBanDau,
        ngayLapDat: values.ngayLapDat,
      };
      return api<DongHo>(
        client.PUT("/api/v1/meters/{meterId}", {
          params: { path: { meterId: dongHo.maDongHo } },
          body: body as unknown as components["schemas"]["SuaDongHoRequest"],
        }),
      );
    },
  });

  const onSubmit = form.submitWith(async (values) => {
    await mutation.mutateAsync(values);
    lamMoiDongHo(queryClient);
    notifySuccess(`Đã cập nhật đồng hồ ${dongHo.maDongHo}`);
    setOpen(false);
  });

  const noiLapLabel = dongHo.maCanHo ? `Căn hộ ${dongHo.maCanHo}` : (dongHo.tenKhuVuc ?? dongHo.maKhuVuc ?? "");

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next) form.reset(giaTriMacDinh(dongHo));
      }}
    >
      <DialogTrigger asChild>
        <TableActionButton
          icon={Pencil}
          tone="neutral"
          tooltip="Sửa đồng hồ"
          ariaLabel={`Sửa đồng hồ ${dongHo.maDongHo}`}
        />
      </DialogTrigger>
      <DialogContent className="max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Sửa đồng hồ {dongHo.maDongHo}</DialogTitle>
          <DialogDescription>
            Đồng hồ {dongHo.loaiDongHo.toLowerCase()} tại {noiLapLabel}. Loại đồng hồ và nơi lắp không thể thay đổi.
          </DialogDescription>
        </DialogHeader>
        <form
          onSubmit={onSubmit}
          noValidate
          aria-label={`Sửa đồng hồ ${dongHo.maDongHo}`}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldGroup>
            <FormField
              control={form.control}
              name="viTriLapDat"
              label="Vị trí lắp đặt"
              required
              render={(field) => <Input maxLength={VI_TRI_TOI_DA} {...field} />}
            />
            <FormField
              control={form.control}
              name="soSeri"
              label="Số seri"
              description="Để trống nếu không có số seri"
              render={(field) => <Input maxLength={50} {...field} />}
            />
            <FormField
              control={form.control}
              name="chiSoBanDau"
              label="Chỉ số ban đầu"
              description="Không thể sửa nếu đồng hồ đã có bản ghi chỉ số"
              required
              render={(field) => <Input inputMode="decimal" {...field} />}
            />
            <FormField
              control={form.control}
              name="ngayLapDat"
              label="Ngày lắp đặt"
              required
              render={(field) => <Input type="date" {...field} />}
            />
          </FieldGroup>
          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form}>Lưu thay đổi</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
