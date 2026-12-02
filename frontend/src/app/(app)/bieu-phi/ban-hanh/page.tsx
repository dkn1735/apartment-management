import type { Metadata } from "next";
import { Suspense } from "react";
import { BanHanhBieuPhiView } from "./ban-hanh-bieu-phi-view";

export const metadata: Metadata = { title: "Ban hành biểu phí" };

/** Trang ban hành phiên bản biểu phí dịch vụ mới (spec 0023, AC-15). Quyền vào trang do `ChanTrang` lo. */
export default function BanHanhBieuPhiPage() {
  return (
    <Suspense>
      <BanHanhBieuPhiView />
    </Suspense>
  );
}
