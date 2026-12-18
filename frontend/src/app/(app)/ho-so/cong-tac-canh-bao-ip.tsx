"use client";

import { useId, type RefObject } from "react";
import { Field, FieldContent, FieldDescription, FieldLabel } from "@/components/ui/field";
import { Switch } from "@/components/ui/switch";

type CongTacProps = {
  nutRef: RefObject<HTMLButtonElement | null>;
  nhan: string;
  moTa: string;
  soNguoiKhac: number;
  bat: boolean;
  voHieu: boolean;
  /** Câu nhắc thêm, chỉ nối vào `aria-describedby` khi có giá trị (spec 0040, AC-9). */
  nhacThem?: string;
  onDoi: (bat: boolean) => void;
};

/** Một công tắc nhận thư cảnh báo IP: nhãn, mô tả và dòng số người, gắn bằng `aria-describedby`. */
export function CongTac({ nutRef, nhan, moTa, soNguoiKhac, bat, voHieu, nhacThem, onDoi }: CongTacProps) {
  const id = useId();
  const idMoTa = `${id}-mo-ta`;
  const idSo = `${id}-so`;
  const idNhac = `${id}-nhac`;
  return (
    <Field orientation="horizontal">
      <Switch
        ref={nutRef}
        id={id}
        checked={bat}
        disabled={voHieu}
        aria-describedby={nhacThem ? `${idMoTa} ${idSo} ${idNhac}` : `${idMoTa} ${idSo}`}
        onCheckedChange={onDoi}
      />
      <FieldContent>
        <FieldLabel htmlFor={id}>{nhan}</FieldLabel>
        <FieldDescription id={idMoTa}>{moTa}</FieldDescription>
        <FieldDescription id={idSo}>
          {soNguoiKhac > 0 ? `${soNguoiKhac} Quản trị viên khác đang nhận` : "Chưa có Quản trị viên nào khác nhận"}
        </FieldDescription>
        {nhacThem && <FieldDescription id={idNhac}>{nhacThem}</FieldDescription>}
      </FieldContent>
    </Field>
  );
}
