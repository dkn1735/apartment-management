"use client";

import { useId, type ReactNode } from "react";
import type { FieldValues, UseFormReturn } from "react-hook-form";
import { SubmitButton } from "@/components/form/submit-button";

type NutLuuChoAnhProps<T extends FieldValues> = {
  form: Pick<UseFormReturn<T>, "control">;
  dangTaiAnh: boolean;
  children: ReactNode;
};

/**
 * Nút gửi bị khóa trong lúc ảnh đang tải (spec 0021, AC-13). Dùng `aria-disabled` để focus không mất;
 * form phải bỏ qua sự kiện gửi khi `dangTaiAnh` (Enter trong ô nhập).
 */
export function NutLuuChoAnh<T extends FieldValues>({ form, dangTaiAnh, children }: NutLuuChoAnhProps<T>) {
  const giaiThichId = useId();
  return (
    <>
      <SubmitButton
        form={form}
        size="lg"
        aria-disabled={dangTaiAnh || undefined}
        aria-describedby={dangTaiAnh ? giaiThichId : undefined}
        className={dangTaiAnh ? "opacity-50" : undefined}
      >
        {children}
      </SubmitButton>
      {dangTaiAnh && (
        <p id={giaiThichId} className="w-full type-caption text-muted-foreground">
          Chờ ảnh tải xong rồi mới lưu được.
        </p>
      )}
    </>
  );
}
