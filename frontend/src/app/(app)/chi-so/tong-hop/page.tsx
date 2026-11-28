import type { Metadata } from "next";
import { Suspense } from "react";
import { TongHopChiSoView } from "./tong-hop-chi-so-view";

export const metadata: Metadata = { title: "Tổng hợp chỉ số" };

/** Trang tổng hợp chỉ số điện, nước theo kỳ cho kế toán (spec 0020, AC-10, AC-11). Quyền vào trang do `ChanTrang` lo. */
export default function TongHopChiSoPage() {
  return (
    <Suspense>
      <TongHopChiSoView />
    </Suspense>
  );
}
