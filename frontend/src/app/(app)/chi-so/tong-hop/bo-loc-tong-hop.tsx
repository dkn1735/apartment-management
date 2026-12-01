"use client";

import { useEffect, useId, useMemo } from "react";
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
import { LOAI_DONG_HO, TINH_TRANG_DONG, type TinhTrangDong } from "@/lib/chi-so";
import type { ToaNha } from "@/lib/toa-nha";

export type BoLocTongHopValues = {
  kyGhiChiSo?: string;
  maToaNha?: string;
  loaiDongHo?: string;
  tinhTrang: string[];
  coTheTinhLai?: string;
  q?: string;
};

export const THAM_SO_LOC_TONG_HOP = ["kyGhiChiSo", "maToaNha", "loaiDongHo", "tinhTrang", "coTheTinhLai", "q"] as const;

const TAT_CA = "TAT_CA";
const KY_REGEX = /^[0-9]{4}-(0[1-9]|1[0-2])$/;

function taoSchema(kyHienTai?: string) {
  return z.object({
    kyGhiChiSo: z
      .string()
      .transform((v) => v.trim())
      .refine((v) => v.length > 0, "Vui lòng chọn kỳ")
      .refine((v) => KY_REGEX.test(v), "Kỳ không hợp lệ")
      .refine((v) => !kyHienTai || v <= kyHienTai, "Kỳ không được sau kỳ hiện tại"),
    maToaNha: z.string(),
    loaiDongHo: z.string(),
    tinhTrang: z.array(z.string()),
    coTheTinhLai: z.string(),
    q: z.string().refine((v) => [...v.normalize("NFC").trim()].length <= 100, "Từ khóa tối đa 100 ký tự"),
  });
}

type Values = z.output<ReturnType<typeof taoSchema>>;

/** Đọc bộ lọc từ URL; chuỗi rỗng sau cắt khoảng trắng tính như vắng (spec 0020, AC-5, AC-11). */
export function docBoLocTongHop(searchParams: URLSearchParams): BoLocTongHopValues {
  const lay = (ten: string) => searchParams.get(ten)?.normalize("NFC").trim() || undefined;
  const tinhTrangUrl = Array.from(
    new Set(
      searchParams
        .getAll("tinhTrang")
        .map((v) => v.normalize("NFC").trim())
        .filter((v) => v !== ""),
    ),
  );
  return {
    kyGhiChiSo: lay("kyGhiChiSo"),
    maToaNha: lay("maToaNha"),
    loaiDongHo: lay("loaiDongHo"),
    tinhTrang: tinhTrangUrl,
    coTheTinhLai: lay("coTheTinhLai"),
    q: lay("q"),
  };
}

export function dangLocPhu(boLoc: BoLocTongHopValues): boolean {
  return Boolean(boLoc.maToaNha || boLoc.loaiDongHo || boLoc.tinhTrang.length > 0 || boLoc.coTheTinhLai || boLoc.q);
}

type BoLocTongHopProps = {
  boLoc: BoLocTongHopValues;
  kyMacDinh?: string;
  kyHienTai?: string;
  toaNha: readonly ToaNha[];
  loiServer?: ApiError | null;
  onApDung: (boLoc: BoLocTongHopValues) => void;
  onXoaLoc: () => void;
};

/**
 * Thanh lọc tổng hợp chỉ số cho kế toán trên `/chi-so/tong-hop` (spec 0020, AC-11, AC-12).
 */
export function BoLocTongHop({
  boLoc,
  kyMacDinh,
  kyHienTai,
  toaNha,
  loiServer,
  onApDung,
  onXoaLoc,
}: BoLocTongHopProps) {
  const schema = useMemo(() => taoSchema(kyHienTai), [kyHienTai]);
  const form = useApiForm({
    schema,
    defaultValues: {
      kyGhiChiSo: boLoc.kyGhiChiSo ?? kyMacDinh ?? "",
      maToaNha: boLoc.maToaNha ?? TAT_CA,
      loaiDongHo: boLoc.loaiDongHo ?? TAT_CA,
      tinhTrang: boLoc.tinhTrang,
      coTheTinhLai: boLoc.coTheTinhLai ?? TAT_CA,
      q: boLoc.q ?? "",
    },
  });
  const { setError } = form;

  useEffect(() => {
    for (const loi of loiServer?.errors ?? []) {
      if (loi.field && (THAM_SO_LOC_TONG_HOP as readonly string[]).includes(loi.field)) {
        setError(loi.field as keyof Values, { type: "server", message: loi.message });
      }
    }
  }, [loiServer, setError]);

  const luaChonToa = toaNha.map((t) => ({ value: t.maToaNha, label: t.tenToaNha }));
  if (boLoc.maToaNha && !luaChonToa.some((lc) => lc.value === boLoc.maToaNha)) {
    luaChonToa.push({ value: boLoc.maToaNha, label: boLoc.maToaNha });
  }

  const luaChonLoai: string[] = [...LOAI_DONG_HO];
  if (boLoc.loaiDongHo && !luaChonLoai.includes(boLoc.loaiDongHo)) {
    luaChonLoai.push(boLoc.loaiDongHo);
  }

  const luaChonTinhLai = [
    { value: "true", label: "Có thể tính lại" },
    { value: "false", label: "Không chờ tính lại" },
  ];
  if (boLoc.coTheTinhLai && !luaChonTinhLai.some((lc) => lc.value === boLoc.coTheTinhLai)) {
    luaChonTinhLai.push({ value: boLoc.coTheTinhLai, label: boLoc.coTheTinhLai });
  }

  return (
    <form
      role="search"
      aria-label="Lọc tổng hợp chỉ số"
      noValidate
      className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-5"
      onSubmit={form.submitWith(async (values) => {
        onApDung({
          kyGhiChiSo: values.kyGhiChiSo.trim() || undefined,
          maToaNha: values.maToaNha === TAT_CA ? undefined : values.maToaNha,
          loaiDongHo: values.loaiDongHo === TAT_CA ? undefined : values.loaiDongHo,
          tinhTrang: values.tinhTrang,
          coTheTinhLai: values.coTheTinhLai === TAT_CA ? undefined : values.coTheTinhLai,
          q: values.q.normalize("NFC").trim() || undefined,
        });
      })}
    >
      <FormField
        control={form.control}
        name="kyGhiChiSo"
        label="Kỳ chỉ số"
        required
        render={(field) => <Input type="month" max={kyHienTai} {...field} />}
      />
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
            {luaChonLoai.map((loai) => (
              <SelectItem key={loai} value={loai}>
                {loai}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <FormField
        control={form.control}
        name="coTheTinhLai"
        label="Biến động kỳ trước"
        render={(field) => (
          <SelectControl field={field}>
            <SelectItem value={TAT_CA}>Tất cả</SelectItem>
            {luaChonTinhLai.map((lc) => (
              <SelectItem key={lc.value} value={lc.value}>
                {lc.label}
              </SelectItem>
            ))}
          </SelectControl>
        )}
      />
      <FormField
        control={form.control}
        name="q"
        label="Mã căn hộ"
        description="Tìm theo mã căn hộ (ví dụ: A-0101)"
        render={(field) => <Input type="search" autoComplete="off" maxLength={100} {...field} />}
      />

      <div className="sm:col-span-2 lg:col-span-5">
        <Controller
          control={form.control}
          name="tinhTrang"
          render={({ field, fieldState }) => (
            <NhomTinhTrangDong
              giaTri={field.value}
              loi={fieldState.error?.message}
              onChange={field.onChange}
              onBlur={field.onBlur}
            />
          )}
        />
      </div>

      <div className="flex flex-wrap gap-2 sm:col-span-2 lg:col-span-5">
        <SubmitButton form={form}>Lọc</SubmitButton>
        {(dangLocPhu(boLoc) || Boolean(boLoc.kyGhiChiSo)) && (
          <Button type="button" variant="outline" onClick={onXoaLoc}>
            Xóa bộ lọc
          </Button>
        )}
      </div>
    </form>
  );
}

function NhomTinhTrangDong({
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
      {...{ [FIELD_NAME_ATTR]: "tinhTrang" }}
    >
      <FieldLegend className="type-ui font-medium">Tình trạng dòng</FieldLegend>
      <div className="flex flex-wrap gap-x-4 gap-y-2">
        {TINH_TRANG_DONG.map((tt: TinhTrangDong) => {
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
