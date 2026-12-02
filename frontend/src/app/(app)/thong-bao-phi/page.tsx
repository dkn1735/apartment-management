import type { Metadata } from "next";
import { Suspense } from "react";
import { ThongBaoPhiView } from "./thong-bao-phi-view";

export const metadata: Metadata = { title: "Thông báo phí" };

/** Trang tra cứu thông báo phí và công nợ (spec 0025, AC-15). Quyền vào trang do `ChanTrang` lo. */
export default function ThongBaoPhiPage() {
  return (
    <Suspense>
      <ThongBaoPhiView />
    </Suspense>
  );
}
