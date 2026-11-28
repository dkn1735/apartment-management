"use client";

import { useId } from "react";
import { FieldError, FieldLegend, FieldSet } from "@/components/ui/field";
import { Label } from "@/components/ui/label";
import { FIELD_NAME_ATTR } from "@/components/form/use-api-form";
import { formatChiSo, LOAI_NGOAI_LE, type KetQuaXacMinhApi, type LoaiNgoaiLe } from "@/lib/chi-so";

type NhomKetQuaProps = {
  giaTri: KetQuaXacMinhApi;
  thieuChiSo: boolean;
  loi?: string;
  onChange: (val: KetQuaXacMinhApi) => void;
  onBlur: () => void;
};

export function NhomKetQuaXacMinh({ giaTri, thieuChiSo, loi, onChange, onBlur }: NhomKetQuaProps) {
  const id = useId();
  const loiId = `${id}-loi`;
  const goiYId = `${id}-goi-y`;

  return (
    <FieldSet
      className="flex flex-col gap-2"
      aria-invalid={loi ? true : undefined}
      aria-describedby={[loi ? loiId : null, thieuChiSo ? goiYId : null].filter(Boolean).join(" ") || undefined}
      {...{ [FIELD_NAME_ATTR]: "ketQua" }}
    >
      <FieldLegend className="type-ui font-medium">
        Kết quả xác minh <span aria-hidden="true">*</span>
        <span className="sr-only"> (bắt buộc)</span>
      </FieldLegend>
      <div className="flex flex-wrap gap-4">
        <div className="flex items-center gap-2">
          <input
            id={`${id}-duyet`}
            type="radio"
            name={`${id}-ket-qua`}
            value="DUYET"
            checked={giaTri === "DUYET"}
            disabled={thieuChiSo}
            onBlur={onBlur}
            onChange={() => onChange("DUYET")}
            className="size-4 shrink-0 cursor-pointer accent-primary disabled:cursor-not-allowed disabled:opacity-50"
          />
          <Label
            htmlFor={`${id}-duyet`}
            className={thieuChiSo ? "cursor-not-allowed font-normal opacity-50" : "cursor-pointer font-normal"}
          >
            Duyệt
          </Label>
        </div>
        <div className="flex items-center gap-2">
          <input
            id={`${id}-tu-choi`}
            type="radio"
            name={`${id}-ket-qua`}
            value="TU_CHOI"
            checked={giaTri === "TU_CHOI"}
            onBlur={onBlur}
            onChange={() => onChange("TU_CHOI")}
            className="size-4 shrink-0 cursor-pointer accent-primary"
          />
          <Label htmlFor={`${id}-tu-choi`} className="cursor-pointer font-normal">
            Từ chối
          </Label>
        </div>
      </div>
      {thieuChiSo && (
        <p id={goiYId} className="type-caption text-muted-foreground">
          Bản ghi không có chỉ số nên chỉ từ chối được.
        </p>
      )}
      <FieldError id={loiId}>{loi}</FieldError>
    </FieldSet>
  );
}

type NhomLoaiNgoaiLeProps = {
  giaTri: string;
  chiSoKyTruoc: number;
  chiSoHienTai: number;
  loi?: string;
  onChange: (val: LoaiNgoaiLe) => void;
  onBlur: () => void;
};

export function NhomLoaiNgoaiLe({ giaTri, chiSoKyTruoc, chiSoHienTai, loi, onChange, onBlur }: NhomLoaiNgoaiLeProps) {
  const id = useId();
  const loiId = `${id}-loi`;
  const soGiam = Math.round(chiSoHienTai * 100) < Math.round(chiSoKyTruoc * 100);

  return (
    <FieldSet
      className="flex flex-col gap-2"
      aria-invalid={loi ? true : undefined}
      aria-describedby={loi ? loiId : undefined}
      {...{ [FIELD_NAME_ATTR]: "loaiNgoaiLe" }}
    >
      <FieldLegend className="type-ui font-medium">
        Loại ngoại lệ <span aria-hidden="true">*</span>
        <span className="sr-only"> (bắt buộc)</span>
      </FieldLegend>
      <div className="flex flex-col gap-2.5">
        {LOAI_NGOAI_LE.map((loai, viTri) => {
          // id dựng từ vị trí, không từ nhãn: nhãn có khoảng trắng làm `aria-describedby` tách thành nhiều id.
          const itemId = `${id}-loai-${viTri}`;
          const giaiThichId = `${itemId}-ly-do`;
          let lyDoTat: string | null = null;
          if (loai === "Chấp nhận số đọc" && soGiam) {
            lyDoTat = `Bị tắt vì chỉ số hiện tại (${formatChiSo(chiSoHienTai)}) nhỏ hơn chỉ số kỳ trước (${formatChiSo(chiSoKyTruoc)}).`;
          } else if (loai === "Quay vòng số" && !soGiam) {
            lyDoTat = `Bị tắt vì chỉ số hiện tại (${formatChiSo(chiSoHienTai)}) không nhỏ hơn chỉ số kỳ trước (${formatChiSo(chiSoKyTruoc)}).`;
          }
          const biTat = lyDoTat !== null;

          return (
            <div key={loai} className="flex flex-col gap-0.5">
              <div className="flex items-center gap-2">
                <input
                  id={itemId}
                  type="radio"
                  name={`${id}-loai`}
                  value={loai}
                  checked={giaTri === loai}
                  disabled={biTat}
                  aria-describedby={lyDoTat ? giaiThichId : undefined}
                  onBlur={onBlur}
                  onChange={() => onChange(loai)}
                  className="size-4 shrink-0 cursor-pointer accent-primary disabled:cursor-not-allowed disabled:opacity-50"
                />
                <Label
                  htmlFor={itemId}
                  className={biTat ? "cursor-not-allowed font-normal opacity-50" : "cursor-pointer font-normal"}
                >
                  {loai}
                </Label>
              </div>
              {lyDoTat && (
                <p id={giaiThichId} className="pl-6 type-caption text-muted-foreground">
                  {lyDoTat}
                </p>
              )}
            </div>
          );
        })}
      </div>
      <FieldError id={loiId}>{loi}</FieldError>
    </FieldSet>
  );
}
