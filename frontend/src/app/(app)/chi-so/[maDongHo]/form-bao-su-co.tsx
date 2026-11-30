"use client";

import { useState } from "react";
import { useWatch } from "react-hook-form";
import * as z from "zod";
import { notifyInfo } from "@/components/feedback/notify";
import { SelectControl } from "@/components/form/field-controls";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { useApiForm } from "@/components/form/use-api-form";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { FieldGroup } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { SelectItem } from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import {
  doDaiCodePoint,
  GHI_CHU_TOI_DA,
  guiBaoSuCo,
  LOAI_SU_CO,
  parseChiSoDoc,
  timBanGhiVuaGui,
  type BanGhiChiSo,
  type DongHo,
  type LoaiSuCo,
} from "@/lib/chi-so";
import { NutLuuChoAnh } from "./nut-luu-cho-anh";
import { CAU_CAN_ANH, OAnhDongHo } from "./o-anh-dong-ho";

const schema = z
  .object({
    loaiSuCo: z.string().refine((v) => LOAI_SU_CO.includes(v as LoaiSuCo), "Vui lòng chọn loại sự cố"),
    chiSoHienTai: z.string(),
    ghiChu: z
      .string()
      .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng mô tả sự cố")
      .refine((v) => doDaiCodePoint(v) <= GHI_CHU_TOI_DA, `Tối đa ${GHI_CHU_TOI_DA} ký tự`),
    maTepAnh: z.string().nullable(),
  })
  .superRefine((values, ctx) => {
    if (values.loaiSuCo !== "Đứt niêm phong") return;
    if (values.maTepAnh === null) {
      ctx.addIssue({ code: "custom", path: ["maTepAnh"], message: CAU_CAN_ANH });
    }
    if (values.chiSoHienTai.trim().length === 0) {
      ctx.addIssue({ code: "custom", path: ["chiSoHienTai"], message: "Vui lòng nhập chỉ số" });
    } else if (parseChiSoDoc(values.chiSoHienTai) === undefined) {
      ctx.addIssue({ code: "custom", path: ["chiSoHienTai"], message: "Chỉ nhập số, tối đa 2 chữ số thập phân" });
    }
  });

type Values = z.output<typeof schema>;

type FormBaoSuCoProps = {
  dongHo: DongHo;
  kyHienTai: string;
  onThanhCong: (banGhi: BanGhiChiSo) => void;
  onDaTonTaiHoacSaiKy: () => Promise<void>;
  onHuy: () => void;
};

/**
 * Form báo sự cố đồng hồ cho kỹ thuật viên trên `/chi-so/[maDongHo]` (spec 0019, AC-2, AC-3, AC-16; spec 0021, AC-13).
 */
export function FormBaoSuCo({ dongHo, kyHienTai, onThanhCong, onDaTonTaiHoacSaiKy, onHuy }: FormBaoSuCoProps) {
  const form = useApiForm({
    schema,
    defaultValues: {
      loaiSuCo: "",
      chiSoHienTai: "",
      ghiChu: "",
      maTepAnh: null,
    },
  });
  const [dangTaiAnh, setDangTaiAnh] = useState(false);

  const loaiSuCo = useWatch({ control: form.control, name: "loaiSuCo" });
  const laDutNiemPhong = loaiSuCo === "Đứt niêm phong";
  const coLoiMang =
    form.formError !== null && (form.formError.errorCode === "BACKEND_UNAVAILABLE" || form.formError.status >= 500);

  const onSubmit = form.submitWith(async (values: Values) => {
    const gui = {
      loaiSuCo: values.loaiSuCo as LoaiSuCo,
      ghiChu: values.ghiChu.normalize("NFC").trim(),
      chiSoHienTai: values.loaiSuCo === "Đứt niêm phong" ? parseChiSoDoc(values.chiSoHienTai) : undefined,
    };

    try {
      const ketQua = await guiBaoSuCo({
        maDongHo: dongHo.maDongHo,
        kyGhiChiSo: kyHienTai,
        loaiSuCo: gui.loaiSuCo,
        ghiChu: gui.ghiChu,
        ...(gui.chiSoHienTai !== undefined ? { chiSoHienTai: gui.chiSoHienTai } : {}),
        ...(values.maTepAnh ? { maTepAnh: values.maTepAnh } : {}),
      });
      onThanhCong(ketQua);
    } catch (error) {
      if (error instanceof ApiError && error.errorCode === "TEP_KHONG_GAN_DUOC") {
        form.setValue("maTepAnh", null);
        form.setError("maTepAnh", { type: "server", message: messageFor(error) });
        form.setFocus("maTepAnh");
        return;
      }
      if (error instanceof ApiError && error.errorCode === "CHISO_DA_GHI_KY_NAY") {
        const daLuu = await timBanGhiVuaGui(dongHo.maDongHo, {
          ...gui,
          chiSoHienTai: gui.chiSoHienTai ?? null,
          maTepAnh: values.maTepAnh,
        });
        if (daLuu) {
          onThanhCong(daLuu);
          return;
        }
      }
      if (
        error instanceof ApiError &&
        (error.errorCode === "CHISO_SAI_KY" || error.errorCode === "CHISO_DA_GHI_KY_NAY")
      ) {
        notifyInfo(messageFor(error));
        await onDaTonTaiHoacSaiKy();
        return;
      }
      throw error;
    }
  });

  return (
    <Card className="max-w-2xl">
      <CardHeader>
        <h2 className="type-card-title">Báo sự cố đồng hồ</h2>
      </CardHeader>
      <CardContent>
        <form
          onSubmit={(event) => {
            if (dangTaiAnh) event.preventDefault();
            else void onSubmit(event);
          }}
          noValidate
          aria-label="Báo sự cố đồng hồ"
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldGroup>
            <FormField
              control={form.control}
              name="loaiSuCo"
              label="Loại sự cố"
              required
              render={(field) => (
                <SelectControl
                  field={{
                    ...field,
                    onChange: (next) => {
                      field.onChange(next);
                      if (next !== "Đứt niêm phong") {
                        form.setValue("chiSoHienTai", "", { shouldValidate: false });
                        form.clearErrors("chiSoHienTai");
                      }
                    },
                  }}
                  placeholder="Chọn loại sự cố"
                >
                  {LOAI_SU_CO.map((loai) => (
                    <SelectItem key={loai} value={loai}>
                      {loai}
                    </SelectItem>
                  ))}
                </SelectControl>
              )}
            />

            {laDutNiemPhong && (
              <FormField
                control={form.control}
                name="chiSoHienTai"
                label="Chỉ số hiện tại"
                required
                description="Bắt buộc khi đồng hồ đứt niêm phong, tối đa 2 chữ số thập phân"
                render={(field) => <Input inputMode="decimal" autoComplete="off" {...field} />}
              />
            )}

            <OAnhDongHo control={form.control} name="maTepAnh" batBuoc={laDutNiemPhong} onDangTai={setDangTaiAnh} />

            <FormField
              control={form.control}
              name="ghiChu"
              label="Mô tả sự cố"
              required
              description={`Bắt buộc, tối đa ${GHI_CHU_TOI_DA} ký tự`}
              render={(field) => <Textarea rows={3} maxLength={GHI_CHU_TOI_DA} {...field} />}
            />
          </FieldGroup>

          <div className="flex flex-wrap items-center gap-3">
            <NutLuuChoAnh form={form} dangTaiAnh={dangTaiAnh}>
              {coLoiMang ? "Thử lại" : "Gửi báo sự cố"}
            </NutLuuChoAnh>
            <Button type="button" variant="outline" size="lg" onClick={onHuy}>
              Hủy
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}
