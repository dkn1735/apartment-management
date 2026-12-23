import type { Ref } from "react";
import { EmptyState } from "@/components/feedback/empty-state";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { SO_NGAY_AN_CU_DAN_CU } from "@/lib/tai-khoan";

const NHAN = "Hiện cả cư dân cũ";
const MO_TA = `Cư dân đã rời tòa hơn ${SO_NGAY_AN_CU_DAN_CU} ngày`;

type OHienCuDanCuProps = {
  daChon: boolean;
  onDoi(hien: boolean): void;
  /** Để khung rỗng chuyển focus về đây sau khi nút của nó biến mất (spec 0047, AC-10). */
  ref?: Ref<HTMLButtonElement>;
};

/** Ô "Hiện cả cư dân cũ" trong khung lọc (spec 0047, AC-8). */
export function OHienCuDanCu({ daChon, onDoi, ref }: OHienCuDanCuProps) {
  return (
    <div className="flex items-start gap-2 self-center">
      <Checkbox
        ref={ref}
        id="hien-cu-dan-cu"
        checked={daChon}
        aria-describedby="hien-cu-dan-cu-goi-y"
        onCheckedChange={(chon) => onDoi(chon === true)}
      />
      <div className="flex flex-col gap-1">
        <Label htmlFor="hien-cu-dan-cu">{NHAN}</Label>
        <p id="hien-cu-dan-cu-goi-y" className="type-caption text-muted-foreground">
          {MO_TA}
        </p>
      </div>
    </div>
  );
}

type KhungRongTaiKhoanProps = {
  dangLoc: boolean;
  /** Cư dân cũ có thể đang bị ẩn (spec 0047, AC-9); giao diện không biết có ai khớp hay không. */
  coTheDangAn: boolean;
  onHienCuDanCu(): void;
};

/** Khung rỗng của danh sách tài khoản, có nhắc và nút bật hiện khi cư dân cũ đang ẩn. */
export function KhungRongTaiKhoan({ dangLoc, coTheDangAn, onHienCuDanCu }: KhungRongTaiKhoanProps) {
  const goiYLoc = dangLoc ? "Thử từ khóa khác hoặc bỏ bớt điều kiện lọc." : undefined;
  return (
    <EmptyState
      title={dangLoc ? "Không có tài khoản nào khớp bộ lọc" : "Chưa có tài khoản nào"}
      description={
        coTheDangAn ? (
          <>
            {goiYLoc && <p>{goiYLoc}</p>}
            <p>{MO_TA} đang được ẩn.</p>
          </>
        ) : (
          goiYLoc
        )
      }
      action={
        coTheDangAn && (
          <Button type="button" variant="outline" onClick={onHienCuDanCu}>
            {NHAN}
          </Button>
        )
      }
    />
  );
}
