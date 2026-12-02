import type { Metadata } from "next";
import { Suspense } from "react";
import { DoiSoatView } from "./doi-soat-view";

export const metadata: Metadata = { title: "Đối soát" };

/** Trang đối soát và thu tiền mặt tại quầy (spec 0027, AC-20). Quyền vào trang do `ChanTrang` lo. */
export default function DoiSoatPage() {
  return (
    <Suspense>
      <DoiSoatView />
    </Suspense>
  );
}
