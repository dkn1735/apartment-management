import type { Metadata } from "next";
import { Suspense } from "react";
import { LapPhieuView } from "./lap-phieu-view";

export const metadata: Metadata = { title: "Lập phiếu thu tiền mặt" };

/** Trang lập phiếu thu tiền mặt tại quầy (spec 0027, AC-22). Quyền vào trang do `ChanTrang` lo. */
export default function LapPhieuPage() {
  return (
    <Suspense>
      <LapPhieuView />
    </Suspense>
  );
}
