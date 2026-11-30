"use client";

import { Camera, CircleAlert, RotateCcw, Trash2 } from "lucide-react";
import { useCallback, useId, useRef, type ReactNode, type RefCallback } from "react";
import { AnhTuBlob } from "@/components/data/anh-tu-blob";
import { Button } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { thuNhoAnh } from "@/lib/anh";
import { useTaiAnh, type HamTaiAnh, type HamThuNho } from "./use-tai-anh";

type ChonAnhMinhChungProps = {
  id: string;
  /** Tên ô, đọc kèm tên nút vì nút mới là thứ nhận focus. */
  nhan?: string;
  /** Mã tệp đang chọn; `null` là không có ảnh. */
  value: string | null;
  onChange: (maTep: string | null) => void;
  onBlur?: () => void;
  ref?: RefCallback<HTMLElement>;
  "aria-invalid"?: boolean;
  "aria-describedby"?: string;
  /** Báo để form khóa nút lưu trong lúc tải. */
  onDangTai?: (dangTai: boolean) => void;
  taiLen: HamTaiAnh;
  thuNho?: HamThuNho;
  /** Ảnh đã lưu từ trước (form sửa): hiện khi `value` vẫn là mã của nó. */
  anhDaCo?: { maTep: string; xemTruoc: ReactNode };
};

const LOP_XEM_TRUOC = "max-h-48 w-auto max-w-full self-start rounded-md border object-contain";

/** Chọn hoặc chụp một ảnh, thu nhỏ rồi tải ngay (spec 0021, AC-12). Dùng bên trong `FormField`. */
export function ChonAnhMinhChung({
  id,
  nhan,
  value,
  onChange,
  onBlur,
  ref,
  "aria-invalid": invalid,
  "aria-describedby": describedBy,
  onDangTai,
  taiLen,
  thuNho = thuNhoAnh,
  anhDaCo,
}: ChonAnhMinhChungProps) {
  const loiId = useId();
  const oTep = useRef<HTMLInputElement>(null);
  const nutChon = useRef<HTMLButtonElement | null>(null);
  const { trangThai, chon, thuLai, bo } = useTaiAnh({ taiLen, thuNho, onChange, onDangTai });

  const ganNutChon = useCallback(
    (nut: HTMLButtonElement | null) => {
      nutChon.current = nut;
      ref?.(nut);
    },
    [ref],
  );

  const dangTai = trangThai.buoc === "dang-tai";
  const loi = trangThai.buoc === "loi" ? trangThai.cau : null;
  const anhVuaTai = trangThai.buoc === "da-tai" && trangThai.maTep === value ? trangThai.daThuNho : null;
  const anhDangXuLy = trangThai.buoc === "dang-tai" || trangThai.buoc === "loi" ? trangThai.daThuNho : undefined;
  const coAnh = value !== null;

  let xemTruoc: ReactNode = null;
  if (anhDangXuLy) {
    xemTruoc = <AnhTuBlob blob={anhDangXuLy.anh} alt="Xem trước ảnh đang chọn" className={LOP_XEM_TRUOC} />;
  } else if (anhVuaTai) {
    xemTruoc = <AnhTuBlob blob={anhVuaTai.anh} alt="Xem trước ảnh đã tải" className={LOP_XEM_TRUOC} />;
  } else if (coAnh && anhDaCo?.maTep === value) {
    xemTruoc = anhDaCo.xemTruoc;
  }

  /** Nút vừa bấm sẽ biến mất, nên đưa focus về nút chọn ảnh (luôn có). */
  function roiVeNutChon(thaoTac: () => void) {
    thaoTac();
    nutChon.current?.focus();
  }

  return (
    <div className="flex flex-col gap-3">
      <input
        ref={oTep}
        id={id}
        type="file"
        accept="image/jpeg,image/png,image/webp,image/*"
        className="sr-only"
        tabIndex={-1}
        aria-invalid={invalid}
        aria-describedby={describedBy}
        onChange={(event) => {
          const tep = event.target.files?.[0];
          // Cho phép chọn lại đúng tệp vừa chọn
          event.target.value = "";
          if (tep) chon(tep);
        }}
      />

      {xemTruoc}

      <div role="status" className="type-caption text-muted-foreground">
        {dangTai && (
          <span className="flex items-center gap-2">
            <Spinner />
            Đang tải ảnh...
          </span>
        )}
        {trangThai.buoc === "da-tai" && anhVuaTai && <span className="sr-only">Đã tải ảnh lên</span>}
      </div>

      {loi && (
        <p id={loiId} role="alert" className="flex items-start gap-1.5 type-ui text-destructive">
          <CircleAlert aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
          {loi}
        </p>
      )}

      <div className="flex flex-wrap gap-2">
        <Button
          ref={ganNutChon}
          variant="outline"
          aria-describedby={[describedBy, loi ? loiId : null].filter(Boolean).join(" ") || undefined}
          aria-disabled={dangTai || undefined}
          aria-invalid={invalid}
          onBlur={onBlur}
          onClick={() => oTep.current?.click()}
        >
          <Camera aria-hidden="true" />
          {coAnh ? "Đổi ảnh" : "Chọn ảnh"}
          {nhan && <span className="sr-only">: {nhan}</span>}
        </Button>
        {trangThai.buoc === "loi" && trangThai.daThuNho && (
          <Button variant="outline" onClick={() => roiVeNutChon(thuLai)}>
            <RotateCcw aria-hidden="true" />
            Thử lại
          </Button>
        )}
        {!dangTai && (coAnh || loi) && (
          <Button variant="ghost" onClick={() => roiVeNutChon(bo)}>
            <Trash2 aria-hidden="true" />
            Bỏ ảnh
          </Button>
        )}
      </div>
    </div>
  );
}
