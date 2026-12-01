"use client";

import { useEffect } from "react";
import * as z from "zod";
import { SelectControl } from "@/components/form/field-controls";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { SelectItem } from "@/components/ui/select";
import type { ApiError } from "@/lib/api/api";
import { LOAI_DONG_HO } from "@/lib/chi-so";
import type { ToaNha } from "@/lib/toa-nha";

export type BoLocXacMinhValues = {
  maToaNha?: string;
  loaiDongHo?: string;
  kyGhiChiSo?: string;
  q?: string;
};

export const THAM_SO_LOC_XAC_MINH = ["maToaNha", "loaiDongHo", "kyGhiChiSo", "q"] as const;

const TAT_CA = "TAT_CA";
const KY_REGEX = /^[0-9]{4}-(0[1-9]|1[0-2])$/;

const schema = z.object({
  maToaNha: z.string(),
  loaiDongHo: z.string(),
  kyGhiChiSo: z.string().refine((v) => v.trim().length === 0 || KY_REGEX.test(v.trim()), "Kỳ ghi phải có dạng YYYY-MM"),
  q: z.string().refine((v) => [...v.normalize("NFC").trim()].length <= 100, "Từ khóa tối đa 100 ký tự"),
});

type Values = z.output<typeof schema>;

export function docBoLocXacMinh(searchParams: URLSearchParams): BoLocXacMinhValues {
  const lay = (ten: string) => searchParams.get(ten)?.normalize("NFC").trim() || undefined;
  return {
    maToaNha: lay("maToaNha"),
    loaiDongHo: lay("loaiDongHo"),
    kyGhiChiSo: lay("kyGhiChiSo"),
    q: lay("q"),
  };
}

export function dangLocXacMinh(boLoc: BoLocXacMinhValues): boolean {
  return Boolean(boLoc.maToaNha || boLoc.loaiDongHo || boLoc.kyGhiChiSo || boLoc.q);
}

type BoLocXacMinhProps = {
  boLoc: BoLocXacMinhValues;
  toaNha: readonly ToaNha[];
  loiServer?: ApiError | null;
  onApDung: (boLoc: BoLocXacMinhValues) => void;
};

/**
 * Thanh lọc hàng đợi xác minh và đồng hồ lỗi trên `/chi-so/xac-minh` (spec 0019, AC-14).
 */
export function BoLocXacMinh({ boLoc, toaNha, loiServer, onApDung }: BoLocXacMinhProps) {
  const form = useApiForm({
    schema,
    defaultValues: {
      maToaNha: boLoc.maToaNha ?? TAT_CA,
      loaiDongHo: boLoc.loaiDongHo ?? TAT_CA,
      kyGhiChiSo: boLoc.kyGhiChiSo ?? "",
      q: boLoc.q ?? "",
    },
  });
  const { setError } = form;

  useEffect(() => {
    for (const loi of loiServer?.errors ?? []) {
      if (loi.field && (THAM_SO_LOC_XAC_MINH as readonly string[]).includes(loi.field)) {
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
      aria-label="Lọc hàng đợi xác minh chỉ số"
      noValidate
      className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-4"
      onSubmit={form.submitWith(async (values) => {
        onApDung({
          maToaNha: values.maToaNha === TAT_CA ? undefined : values.maToaNha,
          loaiDongHo: values.loaiDongHo === TAT_CA ? undefined : values.loaiDongHo,
          kyGhiChiSo: values.kyGhiChiSo.trim() || undefined,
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
        name="kyGhiChiSo"
        label="Kỳ ghi"
        description="Để trống để xem mọi kỳ"
        render={(field) => <Input type="month" {...field} />}
      />
      <FormField
        control={form.control}
        name="q"
        label="Từ khóa"
        description="Mã đồng hồ, số seri hoặc mã căn hộ"
        render={(field) => <Input type="search" autoComplete="off" maxLength={100} {...field} />}
      />
      <div className="flex flex-wrap gap-2 sm:col-span-2 lg:col-span-4">
        <SubmitButton form={form}>Lọc</SubmitButton>
        {dangLocXacMinh(boLoc) && (
          <Button type="button" variant="outline" onClick={() => onApDung({})}>
            Xóa bộ lọc
          </Button>
        )}
      </div>
    </form>
  );
}
