import type { Metadata } from "next";
import { Suspense } from "react";
import { GiaLapView } from "./gia-lap-view";

export const metadata: Metadata = { title: "Cổng thanh toán giả lập" };

/** Trang cổng thanh toán giả lập cho môi trường dev và demo (spec 0028, AC-21). */
export default function GiaLapPage() {
  return (
    <Suspense>
      <GiaLapView />
    </Suspense>
  );
}
