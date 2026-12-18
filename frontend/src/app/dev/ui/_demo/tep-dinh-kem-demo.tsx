"use client";

import { useRef } from "react";
import { ChonTepDinhKem } from "@/components/form/chon-tep-dinh-kem";
import { useHangDoiTep, type HamTaiTep } from "@/components/form/use-hang-doi-tep";
import { ApiError } from "@/lib/api/api";

const cho = (ms: number) => new Promise((xong) => setTimeout(xong, ms));

/** Tải giả có thanh phần trăm chạy trong `mat` mili giây. */
function taiGia(mat: number, ma: string): HamTaiTep {
  return async (_tep, _ten, { onTienTrinh }) => {
    for (let i = 1; i <= 10; i++) {
      await cho(mat / 10);
      onTienTrinh?.(i * 10);
    }
    return { maTep: ma };
  };
}

function Mau({ id, tieuDe, taiLen }: { id: string; tieuDe: string; taiLen: HamTaiTep }) {
  const hangDoi = useHangDoiTep({ taiLen, boTep: async () => undefined });
  return (
    <div className="flex flex-col gap-2">
      <h3 className="type-ui font-medium">{tieuDe}</h3>
      <ChonTepDinhKem id={id} hangDoi={hangDoi} />
    </div>
  );
}

/** Chọn tệp đính kèm với hàm tải giả: tải được, tải chậm, lần đầu lỗi (spec 0039, AC-13). */
export function TepDinhKemDemo() {
  const daLoi = useRef(false);
  return (
    <div className="grid gap-6 md:grid-cols-3">
      <Mau id="demo-tep-ok" tieuDe="Tải được" taiLen={taiGia(1500, "TLT00000001")} />
      <Mau id="demo-tep-cham" tieuDe="Tải chậm (thấy phần trăm)" taiLen={taiGia(10_000, "TLT00000002")} />
      <Mau
        id="demo-tep-loi"
        tieuDe="Lần đầu lỗi, thử lại thì được"
        taiLen={async (tep, ten, tuyChon) => {
          if (!daLoi.current) {
            daLoi.current = true;
            await cho(600);
            throw new ApiError({ status: 413, errorCode: "PAYLOAD_TOO_LARGE", message: "x" });
          }
          return taiGia(800, "TLT00000003")(tep, ten, tuyChon);
        }}
      />
    </div>
  );
}
