"use client";

import type { ReactNode } from "react";
import type { Control, FieldPath, FieldValues } from "react-hook-form";
import { ChonAnhMinhChung } from "@/components/form/chon-anh-minh-chung";
import { FormField } from "@/components/form/form-field";
import { taiAnhChiSo } from "@/lib/anh-chi-so";

export const CAU_CAN_ANH = "Cần ảnh chụp đồng hồ cho bản ghi cần xác minh.";

type OAnhDongHoProps<T extends FieldValues, TOut> = {
  control: Control<T, unknown, TOut>;
  /** Ô giữ `maTepAnh` (`string | null`) của form. */
  name: FieldPath<T>;
  batBuoc: boolean;
  onDangTai: (dangTai: boolean) => void;
  anhDaCo?: { maTep: string; xemTruoc: ReactNode };
};

/** Ô "Ảnh đồng hồ" dùng chung cho form ghi, sửa và báo sự cố (spec 0021, AC-13). */
export function OAnhDongHo<T extends FieldValues, TOut>({
  control,
  name,
  batBuoc,
  onDangTai,
  anhDaCo,
}: OAnhDongHoProps<T, TOut>) {
  const nhan = batBuoc ? "Ảnh đồng hồ (bắt buộc)" : "Ảnh đồng hồ";
  return (
    <FormField
      control={control}
      name={name}
      label={nhan}
      description="Chụp rõ mặt số đồng hồ, chụp mới hoặc chọn từ thư viện."
      render={({ id, value, onChange, onBlur, ref, ...aria }) => (
        <ChonAnhMinhChung
          id={id}
          nhan={nhan}
          value={(value as string | null) ?? null}
          onChange={onChange}
          onBlur={onBlur}
          ref={ref}
          aria-invalid={aria["aria-invalid"]}
          aria-describedby={aria["aria-describedby"]}
          onDangTai={onDangTai}
          taiLen={taiAnhChiSo}
          anhDaCo={anhDaCo}
        />
      )}
    />
  );
}
