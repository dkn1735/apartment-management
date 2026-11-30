"use client";

import { useRef, useState } from "react";
import { ChonAnhMinhChung } from "@/components/form/chon-anh-minh-chung";
import type { HamTaiAnh } from "@/components/form/use-tai-anh";
import { ApiError } from "@/lib/api/api";

const cho = (ms: number) => new Promise((xong) => setTimeout(xong, ms));

function Mau({ id, nhan, taiLen }: { id: string; nhan: string; taiLen: HamTaiAnh }) {
  const [maTep, setMaTep] = useState<string | null>(null);
  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="type-ui font-medium">
        {nhan}
      </label>
      <ChonAnhMinhChung id={id} value={maTep} onChange={setMaTep} taiLen={taiLen} />
    </div>
  );
}

/** Ảnh minh chứng với hàm tải giả: tải được, tải chậm, lần đầu lỗi (spec 0021, AC-12). */
export function AnhDemo() {
  const daLoi = useRef(false);

  return (
    <div className="grid gap-6 md:grid-cols-3">
      <Mau
        id="demo-anh-ok"
        nhan="Tải được"
        taiLen={async () => {
          await cho(600);
          return { maTep: "TLT00000001" };
        }}
      />
      <Mau
        id="demo-anh-cham"
        nhan="Tải chậm"
        taiLen={async () => {
          await cho(8000);
          return { maTep: "TLT00000002" };
        }}
      />
      <Mau
        id="demo-anh-loi"
        nhan="Lần đầu lỗi, thử lại thì được"
        taiLen={async () => {
          await cho(600);
          if (!daLoi.current) {
            daLoi.current = true;
            throw new ApiError({ status: 0, errorCode: "BACKEND_UNAVAILABLE", message: "x" });
          }
          return { maTep: "TLT00000003" };
        }}
      />
    </div>
  );
}
