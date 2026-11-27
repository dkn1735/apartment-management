"use client";

import { useEffect, useId } from "react";
import { Controller } from "react-hook-form";
import * as z from "zod";
import { SelectControl } from "@/components/form/field-controls";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { FIELD_NAME_ATTR, useApiForm } from "@/components/form/use-api-form";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { FieldError, FieldLegend, FieldSet } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { SelectItem } from "@/components/ui/select";
import type { ApiError } from "@/lib/api/api";
import { LOAI_DONG_HO, NOI_LAP_LUA_CHON, TINH_TRANG_KY, TRANG_THAI_DONG_HO, type TrangThaiDongHo } from "@/lib/chi-so";
import type { ToaNha } from "@/lib/toa-nha";

export type BoLocDongHoValues = {
  maToaNha?: string;
  loaiDongHo?: string;
  noiLap?: string;
  trangThaiDongHo: string[];
  tinhTrangKy?: string;
  q?: string;
};

export const THAM_SO_LOC_DONG_HO = ["maToaNha", "loaiDongHo", "noiLap", "trangThaiDongHo", "tinhTrangKy", "q"] as const;

const TAT_CA = "TAT_CA";
export const TRANG_THAI_DONG_HO_MAC_DINH: readonly string[] = ["Đang hoạt động"];

const schema = z.object({
  maToaNha: z.string(),
  loaiDongHo: z.string(),
  noiLap: z.string(),
  trangThaiDongHo: z.array(z.string()),
  tinhTrangKy: z.string(),
  q: z.string().refine((v) => [...v.normalize("NFC").trim()].length <= 100, "Từ khóa tối đa 100 ký tự"),
});

type Values = z.output<typeof schema>;

function laTrangThaiMacDinh(giaTri: readonly string[]): boolean {
  return giaTri.length === 1 && giaTri[0] === "Đang hoạt động";
}

/** Đọc bộ lọc từ URL; chuỗi rỗng sau cắt khoảng trắng tính như vắng (spec 0017, AC-3, AC-17). */
export function docBoLocDongHo(searchParams: URLSearchParams): BoLocDongHoValues {
  const lay = (ten: string) => searchParams.get(ten)?.normalize("NFC").trim() || undefined;
  const trangThaiUrl = searchParams
    .getAll("trangThaiDongHo")
    .map((v) => v.normalize("NFC").trim())
    .filter((v) => v !== "");
  return {
    maToaNha: lay("maToaNha"),
    loaiDongHo: lay("loaiDongHo"),
    noiLap: lay("noiLap"),
    trangThaiDongHo: trangThaiUrl.length > 0 ? trangThaiUrl : [...TRANG_THAI_DONG_HO_MAC_DINH],
    tinhTrangKy: lay("tinhTrangKy"),
    q: lay("q"),
  };
}

export function dangLocDongHo(boLoc: BoLocDongHoValues): boolean {
  return Boolean(
    boLoc.maToaNha ||
    boLoc.loaiDongHo ||
    boLoc.noiLap ||
    boLoc.tinhTrangKy ||
    boLoc.q ||
    !laTrangThaiMacDinh(boLoc.trangThaiDongHo),
  );
}

type BoLocDongHoProps = {
  boLoc: BoLocDongHoValues;
  toaNha: readonly ToaNha[];
  loiServer?: ApiError | null;
  onApDung(boLoc: BoLocDongHoValues): void;
};

/**
 * Thanh lọc danh mục đồng hồ trên `/chi-so` (spec 0017, AC-3, AC-17).
 */
export function BoLocDongHo({ boLoc, toaNha, loiServer, onApDung }: BoLocDongHoProps) {
  const form = useApiForm({
    schema,
    defaultValues: {
      maToaNha: boLoc.maToaNha ?? TAT_CA,
      loaiDongHo: boLoc.loaiDongHo ?? TAT_CA,
      noiLap: boLoc.noiLap ?? TAT_CA,
      trangThaiDongHo: boLoc.trangThaiDongHo,
      tinhTrangKy: boLoc.tinhTrangKy ?? TAT_CA,
      q: boLoc.q ?? "",
    },
  });
  const { setError } = form;

  useEffect(() => {
    for (const loi of loiServer?.errors ?? []) {
      if (loi.field && (THAM_SO_LOC_DONG_HO as readonly string[]).includes(loi.field)) {
        setError(loi.field as keyof Values, { type: "server", message: loi.message });
      }
    }
  }, [loiServer, setError]);

  const luaChonToa = toaNha.map((t) => ({ value: t.maToaNha, label: t.tenToaNha }));
  if (boLoc.maToaNha && !luaChonToa.some((lc) => lc.value === boLoc.maToaNha)) {
    luaChonToa.push({ value: boLoc.maToaNha, label: boLoc.maToaNha });
  }

  return (
    <form
      role="search"
      aria-label="Lọc danh sách đồng hồ"
      noValidate
      className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-4"
      onSubmit={form.submitWith(async (values) => {
        const trangThaiDaChon = TRANG_THAI_DONG_HO.filter((tt) => values.trangThaiDongHo.includes(tt));
        onApDung({
          maToaNha: values.maToaNha === TAT_CA ? undefined : values.maToaNha,
          loaiDongHo: values.loaiDongHo === TAT_CA ? undefined : values.loaiDongHo,
          noiLap: values.noiLap === TAT_CA ? undefined : values.noiLap,
          trangThaiDongHo: trangThaiDaChon.length > 0 ? trangThaiDaChon : [...TRANG_THAI_DONG_HO_MAC_DINH],
          tinhTrangKy: values.tinhTrangKy === TAT_CA ? undefined : values.tinhTrangKy,
          q: values.q.normalize("NFC").trim() || undefined,
        });
      })}
    >
      <FormField
        control={form.control}
        name="maToaNha"
        label="Tòa nhà"
        render={(field) => (
          <SelectControl field={field}>
            <SelectItem value={TAT_CA}>Tất cả tòa nhà</SelectItem>
            {luaChonToa.map((lc) => (
              <SelectItem key={lc.value} value={lc.value}>
                {lc.label}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <FormField
        control={form.control}
        name="loaiDongHo"
        label="Loại đồng hồ"
        render={(field) => (
          <SelectControl field={field}>
            <SelectItem value={TAT_CA}>Tất cả loại</SelectItem>
            {LOAI_DONG_HO.map((loai) => (
              <SelectItem key={loai} value={loai}>
                {loai}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <FormField
        control={form.control}
        name="noiLap"
        label="Nơi lắp"
        render={(field) => (
          <SelectControl field={field}>
            <SelectItem value={TAT_CA}>Tất cả nơi lắp</SelectItem>
            {NOI_LAP_LUA_CHON.map((opt) => (
              <SelectItem key={opt.value} value={opt.value}>
                {opt.label}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <FormField
        control={form.control}
        name="tinhTrangKy"
        label="Tình trạng ghi kỳ này"
        render={(field) => (
          <SelectControl field={field}>
            <SelectItem value={TAT_CA}>Tất cả tình trạng</SelectItem>
            {TINH_TRANG_KY.map((tt) => (
              <SelectItem key={tt} value={tt}>
                {tt}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <div className="sm:col-span-2 lg:col-span-2">
        <FormField
          control={form.control}
          name="q"
          label="Từ khóa"
          description="Mã đồng hồ, số seri hoặc mã căn hộ"
          render={(field) => <Input type="search" autoComplete="off" maxLength={100} {...field} />}
        />
      </div>
      <div className="sm:col-span-2 lg:col-span-2">
        <Controller
          control={form.control}
          name="trangThaiDongHo"
          render={({ field, fieldState }) => (
            <NhomTrangThaiDongHo
              giaTri={field.value}
              loi={fieldState.error?.message}
              onChange={field.onChange}
              onBlur={field.onBlur}
            />
          )}
        />
      </div>
      <div className="flex flex-wrap gap-2 sm:col-span-2 lg:col-span-4">
        <SubmitButton form={form}>Lọc</SubmitButton>
        {dangLocDongHo(boLoc) && (
          <Button
            type="button"
            variant="outline"
            onClick={() => onApDung({ trangThaiDongHo: [...TRANG_THAI_DONG_HO_MAC_DINH] })}
          >
            Xóa bộ lọc
          </Button>
        )}
      </div>
    </form>
  );
}

function NhomTrangThaiDongHo({
  giaTri,
  loi,
  onChange,
  onBlur,
}: {
  giaTri: string[];
  loi?: string;
  onChange(giaTri: string[]): void;
  onBlur(): void;
}) {
  const id = useId();
  const loiId = `${id}-loi`;
  return (
    <FieldSet
      className="flex flex-col gap-2"
      aria-describedby={loi ? loiId : undefined}
      aria-invalid={loi ? true : undefined}
      {...{ [FIELD_NAME_ATTR]: "trangThaiDongHo" }}
    >
      <FieldLegend className="type-ui font-medium">Trạng thái đồng hồ</FieldLegend>
      <div className="flex flex-wrap gap-x-4 gap-y-2">
        {TRANG_THAI_DONG_HO.map((tt: TrangThaiDongHo) => {
          const oId = `${id}-${tt}`;
          return (
            <div key={tt} className="flex items-center gap-2">
              <Checkbox
                id={oId}
                checked={giaTri.includes(tt)}
                onBlur={onBlur}
                onCheckedChange={(chon) => onChange(chon === true ? [...giaTri, tt] : giaTri.filter((v) => v !== tt))}
              />
              <Label htmlFor={oId} className="font-normal">
                {tt}
              </Label>
            </div>
          );
        })}
      </div>
      <FieldError id={loiId}>{loi}</FieldError>
    </FieldSet>
  );
}
