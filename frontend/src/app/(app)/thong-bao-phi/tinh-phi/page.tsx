import type { Metadata } from "next";
import { Suspense } from "react";
import { TinhPhiKyView } from "./tinh-phi-ky-view";

export const metadata: Metadata = { title: "Tính phí kỳ" };

/** Trang kiểm tra dữ liệu và tính thông báo phí kỳ (spec 0024 AC-22, spec 0025 AC-16). Quyền vào trang do `ChanTrang` lo. */
export default function TinhPhiKyPage() {
  return (
    <Suspense>
      <TinhPhiKyView />
    </Suspense>
  );
}
