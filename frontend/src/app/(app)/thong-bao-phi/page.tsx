import type { Metadata } from "next";
import { Suspense } from "react";
import { ThongBaoPhiView } from "./thong-bao-phi-view";

export const metadata: Metadata = { title: "Thông báo phí" };

/** Trang tính phí kỳ và tra cứu thông báo phí (spec 0024, AC-22). Quyền vào trang do `ChanTrang` lo. */
export default function ThongBaoPhiPage() {
  return (
    <Suspense>
      <ThongBaoPhiView />
    </Suspense>
  );
}
