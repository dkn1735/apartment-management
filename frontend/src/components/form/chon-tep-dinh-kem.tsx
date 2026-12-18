"use client";

import { CircleAlert, Film, ImageIcon, Paperclip, RotateCcw, Trash2, X } from "lucide-react";
import { useId, useRef, type ReactNode } from "react";
import { AnhTuBlob } from "@/components/data/anh-tu-blob";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { dungLuongMb } from "@/lib/tep-dinh-kem";
import type { HangDoiTep, MucTep } from "./use-hang-doi-tep";

export const NHAN_TEP = "Ảnh, video minh chứng (tùy chọn)";
export const GOI_Y_TEP =
  "Tối đa 5 tệp: ảnh JPEG, PNG hoặc video MP4, MOV, mỗi tệp tới 20MB. Video có thể chứa vị trí nơi quay.";

type ChonTepDinhKemProps = {
  id: string;
  /** Hàng đợi của `useHangDoiTep`; form giữ nó để biết mã tệp, trạng thái tải và bỏ tệp khi bị server từ chối. */
  hangDoi: HangDoiTep;
  /** Lỗi chung của cả nhóm tệp (ví dụ 422 gắn tệp), hiện dưới danh sách. */
  loi?: ReactNode;
};

/** Chọn nhiều ảnh, video rồi tải lần lượt kèm phần trăm, hủy, thử lại, bỏ (spec 0039, AC-13, AC-17). */
export function ChonTepDinhKem({ id, hangDoi, loi }: ChonTepDinhKemProps) {
  const goiYId = `${id}-goi-y`;
  const thongBaoId = `${id}-thong-bao`;
  const loiId = `${id}-loi`;
  const oTep = useRef<HTMLInputElement>(null);
  const nutChon = useRef<HTMLButtonElement>(null);
  const { muc, thongBao, them, bo, thuLai } = hangDoi;

  /** Nút vừa bấm sẽ biến mất hoặc đổi chữ, nên đưa focus về nút chọn (luôn có). */
  function roiVeNutChon(thaoTac: () => void) {
    thaoTac();
    nutChon.current?.focus();
  }

  const moTa = [goiYId, thongBao ? thongBaoId : null, loi ? loiId : null].filter(Boolean).join(" ") || undefined;

  return (
    <div className="flex flex-col gap-3">
      <Label htmlFor={id}>{NHAN_TEP}</Label>
      <input
        ref={oTep}
        id={id}
        type="file"
        multiple
        accept="image/jpeg,image/png,image/webp,image/*,video/mp4,video/quicktime"
        className="sr-only"
        tabIndex={-1}
        aria-describedby={moTa}
        onChange={(event) => {
          const danhSach = Array.from(event.target.files ?? []);
          // Cho phép chọn lại đúng tệp vừa chọn
          event.target.value = "";
          them(danhSach);
        }}
      />

      <p id={goiYId} className="type-caption text-muted-foreground">
        {GOI_Y_TEP}
      </p>

      {muc.length > 0 && (
        <ul aria-label="Tệp đính kèm đã chọn" className="flex flex-col gap-2">
          {muc.map((m, chiSo) => (
            <DongTep
              key={m.id}
              muc={m}
              soThuTu={chiSo + 1}
              onBo={() => roiVeNutChon(() => bo(m.id))}
              onThuLai={() => roiVeNutChon(() => thuLai(m.id))}
            />
          ))}
        </ul>
      )}

      {thongBao && (
        <p id={thongBaoId} role="alert" className="flex items-start gap-1.5 type-ui text-destructive">
          <CircleAlert aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
          {thongBao}
        </p>
      )}
      {loi && (
        <p id={loiId} role="alert" className="flex items-start gap-1.5 type-ui text-destructive">
          <CircleAlert aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
          {loi}
        </p>
      )}

      <div>
        <Button ref={nutChon} variant="outline" aria-describedby={moTa} onClick={() => oTep.current?.click()}>
          <Paperclip aria-hidden="true" />
          {muc.length > 0 ? "Thêm tệp" : "Chọn ảnh, video"}
          <span className="sr-only">: {NHAN_TEP}</span>
        </Button>
      </div>
    </div>
  );
}

function DongTep({
  muc,
  soThuTu,
  onBo,
  onThuLai,
}: {
  muc: MucTep;
  soThuTu: number;
  onBo: () => void;
  onThuLai: () => void;
}) {
  const loiId = useId();
  const tenNut = `${muc.ten}`;
  return (
    <li className="flex flex-wrap items-center gap-3 rounded-md border p-2">
      {muc.loai === "anh" && muc.noiDung ? (
        <AnhTuBlob
          blob={muc.noiDung}
          alt={`Xem trước ảnh ${soThuTu}: ${muc.ten}`}
          className="size-14 rounded object-cover"
        />
      ) : (
        <span className="flex size-14 items-center justify-center rounded bg-muted text-muted-foreground">
          {muc.loai === "anh" ? (
            <ImageIcon aria-hidden="true" className="size-6" />
          ) : (
            <Film aria-hidden="true" className="size-6" />
          )}
        </span>
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-1">
        <span className="type-ui font-medium [overflow-wrap:anywhere]">
          {muc.loai === "video" && <span className="sr-only">Video: </span>}
          {muc.ten}
        </span>
        <span className="type-caption text-muted-foreground">{dungLuongMb(muc.dungLuongByte)} MB</span>
        {muc.trangThai === "cho" && <span className="type-caption text-muted-foreground">Đang chờ tải</span>}
        {muc.trangThai === "dang-tai" && (
          <div className="flex items-center gap-2">
            <div
              role="progressbar"
              aria-label={`Đang tải ${muc.ten}`}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={muc.phanTram}
              aria-valuetext={`${muc.phanTram}%`}
              className="h-2 w-40 max-w-full overflow-hidden rounded-full bg-muted"
            >
              <div className="h-full bg-primary transition-[width]" style={{ width: `${muc.phanTram}%` }} />
            </div>
            <span aria-hidden="true" className="type-caption text-muted-foreground">
              {muc.phanTram}%
            </span>
          </div>
        )}
        {muc.trangThai === "da-tai" && <span className="type-caption text-muted-foreground">Đã tải lên</span>}
        {muc.trangThai === "loi" && muc.cau && (
          <p id={loiId} role="alert" className="flex items-start gap-1.5 type-caption text-destructive">
            <CircleAlert aria-hidden="true" className="mt-0.5 size-3.5 shrink-0" />
            {muc.cau}
          </p>
        )}
      </div>
      <div className="flex gap-2">
        {muc.trangThai === "loi" && (
          <Button variant="outline" size="sm" aria-describedby={loiId} onClick={onThuLai}>
            <RotateCcw aria-hidden="true" />
            Thử lại
            <span className="sr-only"> {tenNut}</span>
          </Button>
        )}
        <Button variant="ghost" size="sm" onClick={onBo}>
          {muc.trangThai === "dang-tai" || muc.trangThai === "cho" ? (
            <X aria-hidden="true" />
          ) : (
            <Trash2 aria-hidden="true" />
          )}
          {muc.trangThai === "dang-tai" || muc.trangThai === "cho" ? "Hủy" : "Bỏ"}
          <span className="sr-only"> {tenNut}</span>
        </Button>
      </div>
    </li>
  );
}
